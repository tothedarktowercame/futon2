(ns futon2.aif.outer-state
  "Durable carrier for the learned fields of `R20Step.State`.

  This is deliberately separate from outer-learning-manifest, which pins
  completed run publications rather than mutable state between clicks."
  (:require [futon2.data-paths :as data-paths]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.outer-menu :as outer-menu]
            [futon2.aif.task-policy-free-energy :as policy-f]
            [futon2.aif.task-trial :as task-trial])
  (:import [java.nio.file Files StandardCopyOption]
           [java.security MessageDigest]
           [java.util UUID]))

(def makeup-schema :wm/outer-makeup-v1)
(def state-schema :wm/outer-state-v1)
(def terminal-ending-classes #{:focused :related :unrelated :stop-the-line})
(def pending-discharge-refusal-kinds
  #{:pending-steps-unrecoverable :terminal-ending-class-absent :run-abandoned})
;; The serving JVM runs from futon3c; live stores belong to canonical futon2.
(def default-makeup-path (data-paths/path "wm-learning" "outer-makeup.edn"))
(def default-state-path (data-paths/path "wm-learning" "outer-state.edn"))

(def ^:dynamic *before-state-move*
  "Fault-injection observer called after the temp file is complete, before rename."
  (fn [_temp _target] nil))

(defn- refuse! [kind data]
  (throw (ex-info "Outer state refused" (assoc data :kind kind))))

(defn- sha256 [^bytes bytes]
  (let [digest (.digest (doto (MessageDigest/getInstance "SHA-256")
                          (.update bytes)))]
    (apply str (map #(format "%02x" (bit-and 255 %)) digest))))

(defn- read-one [bytes kind path]
  (try
    (let [value (edn/read-string {:eof ::eof} (String. ^bytes bytes "UTF-8"))]
      (when (= ::eof value) (refuse! kind {:path path :reason :empty}))
      value)
    (catch clojure.lang.ExceptionInfo e (throw e))
    (catch Exception e
      (refuse! kind {:path path :reason :malformed :message (.getMessage e)}))))

(defn- positive-number? [x]
  (and (number? x) (pos? x)))

(defn- valid-rate? [x]
  (positive-number? x))

(defn- valid-retention? [x]
  (and (positive-number? x) (<= x 1)))

(defn- require-keys! [m expected-keys path]
  (when-not (= (set expected-keys) (set (keys m)))
    (refuse! :invalid-makeup {:path path :reason :wrong-keys
                              :expected (set expected-keys) :actual (set (keys m))})))

(defn- validate-makeup! [makeup path]
  (when-not (= makeup-schema (:schema makeup))
    (refuse! :invalid-makeup {:path path :reason :schema :value (:schema makeup)}))
  (require-keys! (:c-kit makeup)
                 [:focused :related :unrelated :stop-the-line :not-yet-evaluated]
                 [:c-kit])
  (when-not (and (every? positive-number?
                         (map (:c-kit makeup) [:focused :related :unrelated :stop-the-line]))
                 (number? (get-in makeup [:c-kit :not-yet-evaluated]))
                 (not (neg? (get-in makeup [:c-kit :not-yet-evaluated]))))
    (refuse! :invalid-makeup {:path path :reason :invalid-c-kit}))
  (when-not (positive-number? (:kappa makeup))
    (refuse! :invalid-makeup {:path path :reason :invalid-kappa}))
  (require-keys! (:state-kit makeup) [:ready :not-ready :undetermined] [:state-kit])
  (doseq [[status row] (:state-kit makeup)]
    (require-keys! row [:doable :blocked] [:state-kit status])
    (when-not (every? positive-number? (vals row))
      (refuse! :invalid-makeup {:path path :reason :invalid-state-kit :status status})))
  (require-keys! (:gain-kit makeup) [:none :one :several] [:gain-kit])
  (when-not (every? positive-number? (vals (:gain-kit makeup)))
    (refuse! :invalid-makeup {:path path :reason :invalid-gain-kit}))
  (doseq [rate [:eta-c :eta-state :eta-gain]]
    (when-not (valid-rate? (rate makeup))
      (refuse! :invalid-makeup {:path path :reason :invalid-learning-rate :rate rate})))
  (doseq [rate [:omega-c :omega-state :omega-gain]]
    (when-not (valid-retention? (rate makeup))
      (refuse! :invalid-makeup {:path path :reason :invalid-forgetting-rate :rate rate})))
  ;; The learned-A/E rate keys are optional: the current makeup lacks them,
  ;; and consumers (task-learning/initial-a etc.) throw {:kind :missing-rate}
  ;; when they need an absent key.  When present, they must be valid rates —
  ;; no default is supplied anywhere.
  (doseq [rate [:a-kappa :a-seed :eta-a :eta-e :e-seed]]
    (when (and (contains? makeup rate)
               (not (valid-rate? (get makeup rate))))
      (refuse! :invalid-makeup {:path path :reason :invalid-learning-rate :rate rate})))
  (doseq [rate [:omega-a :omega-e]]
    (when (and (contains? makeup rate)
               (not (valid-retention? (get makeup rate))))
      (refuse! :invalid-makeup {:path path :reason :invalid-forgetting-rate :rate rate})))
  (when-not (and (number? (:default-reach makeup))
                 (<= 0 (:default-reach makeup) 1))
    (refuse! :invalid-makeup {:path path :reason :invalid-default-reach}))
  (when (contains? makeup :cascades)
    (when-not (and (vector? (:cascades makeup))
                   (seq (:cascades makeup))
                   (every? #(and (keyword? (:id %))
                                 (vector? (:patterns %))
                                 (seq (:patterns %))
                                 (every? string? (:patterns %))
                                 (vector? (:steps %)))
                           (:cascades makeup))
                   (= (count (:cascades makeup))
                      (count (distinct (map :id (:cascades makeup))))))
      (refuse! :invalid-makeup {:path path :reason :invalid-cascades})))
  makeup)

(defn load-makeup
  "Load and validate Lean `R20Step.Makeup` kits and η/ω bounds.

  Returns the decoded makeup plus `:makeup/sha256`, the hash of its exact
  source bytes."
  ([] (load-makeup default-makeup-path))
  ([path]
   (let [file (io/file path)]
     (when-not (.isFile file)
       (refuse! :makeup-unavailable {:path (str path)}))
     (let [bytes (Files/readAllBytes (.toPath file))
           makeup (validate-makeup! (read-one bytes :invalid-makeup (str path)) (str path))]
       (assoc makeup :makeup/sha256 (sha256 bytes) :makeup/path (.getCanonicalPath file))))))

(defn init-state
  "The durable state's initializer. Since M-cascade-live-causal step 2b the
  state carries no counts: the selection decision runs on the shared scorer
  (futon2.aif.selection-cascade + selection-canonical-g), and the old
  :c/:state-counts/:gain-counts keys are retired (existing durable files
  that still carry them are read and the keys ignored)."
  [makeup]
  {:schema state-schema
   :makeup/sha256 (:makeup/sha256 makeup)
   :click-count 0})

(defn replayed-cascade-digest
  "The digest this namespace recomputes when replaying a pinned cascade: the
  carrier (name/readme-cascade/units/edges) hashed exactly as the selection
  side mints it (outer-menu/cascade-digest and its callers). Any digest a
  selection record pins for cascade identity must equal this, or the replay
  refuses :pending-steps-unrecoverable."
  [entry]
  (identity/sha256
   (pr-str [(name (:id entry)) (:readme-cascade entry)
            (mapv (fn [u] [(:pattern u) (:sha256 u) (:index u)]) (:units entry))
            (:edges entry)])))

(defn- chosen-cascade
  "Replay retained steps, never the current makeup menu. A modern digest
  identifies exactly one retained composition; legacy records need their own
  typed steps and cannot borrow them from today's configuration."
  [_makeup selection-result]
  (let [digest (:cascade-digest selection-result)
        rows (:cascades selection-result)
        matches (filter #(if digest (= digest (:digest %))
                             (= (:cascade-id selection-result) (:id %))) rows)
        entry (when (= 1 (count matches)) (first matches))
        actual (when (and digest entry) (replayed-cascade-digest entry))
        steps (if digest (:steps entry) (or (:steps entry) (:steps selection-result)))
        typed? (and (vector? steps)
                    (every? #(or (contains? outer-menu/step-types %)
                                 (and (map? %) (= 1 (count %))
                                      (contains? outer-menu/gate-statuses
                                                 (or (:status-gate %) (:gate-status %))))) steps))]
    (when-not (and typed? (or (nil? digest) (= digest actual)))
      (refuse! :pending-steps-unrecoverable {:cascade-digest digest
                                           :cascade-id (:cascade-id selection-result)}))
    steps))

(declare valid-state? check-pending-makeup!)

(defn next-state
  "The learned-state part of Lean `R20Step.step`, minus the retired counts
  (step 2b): the pinned cascade's steps are still replay-checked (the
  :pending-steps-unrecoverable refusal is a discharge kind), the click count
  advances, and the retired :c/:state-counts/:gain-counts keys are dropped
  from the learned state. It performs no I/O."
  [makeup state selection-result _observation _ending]
  (check-pending-makeup! makeup state selection-result)
  (let [_cascade (chosen-cascade makeup selection-result)]
    (-> state
        (dissoc :source :c :state-counts :gain-counts)
        (update :click-count inc))))

(defn consume-observation
  "Apply one pinned pending observation once. The receipt travels inside the
  durable state, so counts, consumption identity and replacement pending can
  be committed together by write-state!. R20Step.step supplies the update."
  [makeup state pending observation ending]
  (let [run-id (:run-id pending)
        input {:run-id run-id :selection (:selection pending) :ending ending
               :observation (dissoc observation :relation)}
        input-pin (identity/digest input)
        prior (get-in state [:outer/consumptions run-id])]
    (cond
      (and prior (not= (:sha256 prior) (identity/digest (dissoc prior :sha256))))
      (refuse! :consumption-receipt-tampered {:run-id run-id})
      prior
      (if (= input-pin (:input-sha256 prior))
        {:status :already-consumed :state state :receipt prior}
        (refuse! :consumed-observation-conflict {:run-id run-id}))
      (not= pending (:pending state))
      (refuse! :pending-observation-mismatch {:run-id run-id})
      (or (:classification-absence ending)
          (not (contains? terminal-ending-classes (:ending-class ending))))
      (refuse! :outer-ending-unclassified
               {:run-id run-id
                :ending-class (:ending-class ending)
                :classification-absence (:classification-absence ending)})
      (not (and (string? run-id) (= :ready (:status ending))
                (= run-id (:run-id ending)) (:record-pin ending)))
      (refuse! :outer-observation-unverified {:run-id run-id})
      :else
      (let [advanced (next-state makeup state (:selection pending) observation ending)
            receipt {:schema :wm/outer-consumption-v1 :run-id run-id
                     :makeup-sha256 (:makeup/sha256 makeup)
                     :input-sha256 input-pin
                     :selection-sha256 (identity/digest (:selection pending))
                     :observation-sha256 (identity/digest (:observation input))
                     :ending ending :selected-relation (:selected-relation (:selection pending))
                     ;; R14 step 2: F_pi for every candidate of the pinned
                     ;; selection, from the observed ending class. Recorded
                     ;; only; nothing reads it yet (R14 steps 3-5).
                     :policy-free-energy (policy-f/policy-free-energy
                                          (:selection pending) (:ending-class ending))
                     :click-count-before (:click-count state)
                     :click-count-after (:click-count advanced)}
            ;; R14 piece 3: with a trial open, this ending is the one after
            ;; the trial's current action epoch; every policy's F term for
            ;; it is appended and the epoch advances. No trial: unchanged.
            trial (when-let [tr (:outer/trial state)]
                    (try
                      (policy-f/trial-observe
                       tr {:run-id run-id :ending-class (:ending-class ending)
                           :action (get-in pending [:selection :selection :selected :target])})
                      (catch clojure.lang.ExceptionInfo e
                        (refuse! (:kind (ex-data e)) (assoc (ex-data e) :run-id run-id)))))
            ;; E-kimi-task-585: the receipt's :trial-epoch copy also carries
            ;; the open trial's :trial-id, so replayed trial grouping
            ;; (task-learned-model/trial-key-of) has a source.
            receipt (cond-> receipt
                      trial (assoc :trial-epoch (assoc (peek (:observed trial))
                                                       :trial-id (:trial-id trial))))
            receipt (assoc receipt :sha256 (identity/digest receipt))]
        {:status :applied :receipt receipt
         :state (cond-> (-> advanced (dissoc :pending)
                            (assoc-in [:outer/consumptions run-id] receipt))
                  trial (assoc :outer/trial trial))}))))

(defn attach-kinds-shadow
  "Attach the separately checked kinds-adapter receipt to an already consumed
  outer observation.  This is shadow evidence only: it changes no selection,
  count, or task state.  Identical replay is harmless; a changed attachment
  for the same run is refused."
  [state installation-result]
  (let [receipt (:receipt installation-result)
        run-id (:run/id receipt)
        outer (get-in state [:outer/consumptions run-id])
        previous (get-in state [:outer/kinds-shadow run-id])]
    (cond
      (not (contains? #{:consumed :duplicate} (:status installation-result)))
      (refuse! :kinds-shadow-installation-refused
               {:status (:status installation-result) :reason (:reason installation-result)})
      (not= :wm/adapter-installation-receipt-v1 (:schema/id receipt))
      (refuse! :kinds-shadow-receipt-schema {:run-id run-id})
      (nil? outer) (refuse! :kinds-shadow-outer-not-consumed {:run-id run-id})
      (not (and (string? (:input-digest receipt)) (string? (:output-digest receipt))))
      (refuse! :kinds-shadow-digests {:run-id run-id})
      (= previous receipt) {:status :already-attached :state state :receipt receipt}
      previous (refuse! :kinds-shadow-changed-duplicate {:run-id run-id})
      :else
      {:status :attached :receipt receipt
       :state (assoc-in state [:outer/kinds-shadow run-id] receipt)})))

(defn close-complete-trial
  "R14 piece 6: move a complete :outer/trial (task-trial/complete-reason) out
  of STATE into :outer/closed-trials {trial-id receipt}, the receipt being
  task-trial/closed-trial-receipt. Learned C, A and E are replayed from the
  consumption receipts grouped by :trial-id (task-learned-model), so closing
  updates no count. Returns {:status :closed :state :receipt}, or
  {:status :none :state STATE} when no trial is open or it is not complete.
  Refuses :trial-already-closed when the trial id is already closed. Pure;
  the caller writes the state, so the trial's removal and its receipt are
  committed in the same atomic write."
  [state]
  (let [trial (:outer/trial state)]
    (if-let [receipt (task-trial/closed-trial-receipt trial identity/digest)]
      (do
        (when (contains? (:outer/closed-trials state) (:trial-id receipt))
          (refuse! :trial-already-closed {:trial-id (:trial-id receipt)}))
        {:status :closed :receipt receipt
         :state (-> state
                    (dissoc :outer/trial)
                    (assoc-in [:outer/closed-trials (:trial-id receipt)] receipt))})
      {:status :none :state state})))

(def retired-trial-schema :wm/outer-trial-retired-v1)

(defn retire-stale-trial
  "Move an open trial built under an obsolete likelihood contract into an
  append-only retirement receipt before selection.  A missing contract is
  the pre-contract legacy case, never evidence of currency.  The trial is
  retained whole in the receipt; it is not rewritten to resemble the current
  model.  An unconsumed pending run blocks retirement because its ending still
  belongs to that trial."
  ([state] (retire-stale-trial state task-trial/likelihood-contract))
  ([state current-contract]
   (let [trial (:outer/trial state)
         pinned (:likelihood-contract trial)]
     (cond
       (nil? trial) {:status :none :state state}
       (= current-contract pinned) {:status :current :state state}
       (:pending state)
       (refuse! :trial-model-superseded-pending
                {:trial-id (:trial-id trial)
                 :pinned-likelihood-contract (or pinned :absent)
                 :current-likelihood-contract current-contract
                 :pending-run-id (get-in state [:pending :run-id])})
       :else
       (let [base {:schema retired-trial-schema
                   :trial-id (:trial-id trial)
                   :reason :likelihood-contract-superseded
                   :pinned-likelihood-contract (or pinned :absent)
                   :current-likelihood-contract current-contract
                   :retired-trial trial}
             receipt (assoc base :sha256 (identity/digest base))]
         (when (contains? (:outer/retired-trials state) (:trial-id trial))
           (refuse! :trial-already-retired {:trial-id (:trial-id trial)}))
         {:status :retired
          :receipt receipt
          :state (-> state
                     (dissoc :outer/trial)
                     (assoc-in [:outer/retired-trials (:trial-id trial)] receipt))})))))

(def absent-ending-reasons
  "R14 piece 5h (claude-11, 2026-12-10): the deferral reasons whose ending
  can never be read. Such an ending is an absent observation: no F, no
  learning, no zero (SPM learns from observed outcomes only,
  spm_MDP_VB_X.m:1134-1143). Equal to
  full-loop-runtime/trial-ending-unrecoverable-reasons."
  #{:run-abandoned :terminal-ending-class-absent})

(defn- absent-ending-evidence
  "The evidence LEARNING must carry for its REASON, as checked-discharge?
  requires of the operator receipt; nil when it is missing."
  [learning]
  (case (:reason learning)
    :run-abandoned (when (map? (:abandonment-evidence learning))
                     {:abandonment-evidence (:abandonment-evidence learning)})
    :terminal-ending-class-absent (when (map? (:classification-absence learning))
                                    {:classification-absence (:classification-absence learning)})
    nil))

(defn discharge-absent-ending
  "R14 piece 5h: discharge the pending whose ending is unrecoverable.
  LEARNING is the click's deferred learning result ({:status :deferred
  :state :reason :run-id ...}). When its :reason is in
  absent-ending-reasons, its :run-id is the pending's, and it carries that
  reason's evidence, returns
    {:status :discharged :state S' :reason r :run-id id :discharge entry
     (:abandonment-evidence | :classification-absence)}
  where ENTRY is the typed absent observation
    {:term :none :reason r :run id :action a}
  (A = the pending's enacted pick) and S' is the state with :pending
  removed and, when an :outer/trial is open with epochs left, ENTRY (with
  :epoch k) appended to its :observed and :epoch advanced by one. The
  entry names the run :run, not :run-id: no consumption receipt exists for
  it, and the closed-trial receipt's :receipt-run-ids are the keys of
  consumption receipts. Nothing is conditioned (selection-remaining-g skips
  :term :none), no F is recorded, :click-count and every learned value are
  unchanged, and :outer/consumptions gains nothing. Pure; the click's own
  state write commits S'. Any other LEARNING is returned unchanged, so
  every other deferral keeps its piece-5g outcome."
  [learning]
  (let [state (:state learning)
        pending (:pending state)
        reason (:reason learning)
        evidence (absent-ending-evidence learning)
        trial (:outer/trial state)]
    (if-not (and (= :deferred (:status learning))
                 (contains? absent-ending-reasons reason)
                 (map? pending)
                 (string? (:run-id pending))
                 (= (:run-id pending) (:run-id learning))
                 evidence
                 (or (nil? trial) (<= (:epoch trial) (:T trial))))
      learning
      (let [entry (cond-> {:term :none :reason reason :run (:run-id pending)}
                    (get-in pending [:selection :selection :selected :target])
                    (assoc :action (get-in pending [:selection :selection :selected :target])))
            trial' (when trial
                     (-> trial
                         (update :observed conj (assoc entry :epoch (:epoch trial)))
                         (update :epoch inc)))
            state' (cond-> (dissoc state :pending)
                     trial' (assoc :outer/trial trial'))]
        (merge {:status :discharged :state state' :reason reason
                :run-id (:run-id pending)
                :discharge (cond-> entry trial' (assoc :epoch (:epoch trial)
                                                       :trial-id (:trial-id trial)))}
               evidence)))))

(defn- valid-closed-trials? [closed]
  (and (map? closed)
       (every? (fn [[id r]]
                 (and (= task-trial/closed-trial-schema (:schema r))
                      (= id (:trial-id r))
                      (vector? (:choices r))
                      (vector? (:receipt-run-ids r))
                      (= (:sha256 r) (identity/digest (dissoc r :sha256)))))
               closed)))

(defn- valid-retired-trials? [retired]
  (and (map? retired)
       (every? (fn [[id r]]
                 (and (= retired-trial-schema (:schema r))
                      (= id (:trial-id r))
                      (= :likelihood-contract-superseded (:reason r))
                      (map? (:retired-trial r))
                      (= (:sha256 r) (identity/digest (dissoc r :sha256)))))
               retired)))

(defn replace-pending
  "Stage replacement in the same value as the consumed counts and receipt.
  An unconsumed different run may not be silently overwritten. A click-local
  reselection can replace its own selection before that run completes."
  [state pending]
  (when (and (:pending state)
             (not= (get-in state [:pending :run-id]) (:run-id pending))
             (not (get-in state [:outer/consumptions (get-in state [:pending :run-id])])))
    (refuse! :pending-observation-unconsumed {:run-id (get-in state [:pending :run-id])}))
  (assoc state :pending pending))

(defn- valid-state?
  "The durable state's own invariants. The retired count keys
  (:c/:state-counts/:gain-counts) are ignored either way: a pre-2b file
  still carrying them is read, a post-2b file does not have them. An
  :outer/trial key must hold a valid trial (R14 piece 2), and an
  :outer/closed-trials key well-formed closed-trial receipts (piece 6)."
  [state]
  (and (= state-schema (:schema state))
       (string? (:makeup/sha256 state))
       (boolean (re-matches #"[0-9a-f]{64}" (:makeup/sha256 state)))
       (int? (:click-count state))
       (not (neg? (:click-count state)))
       ;; R14 piece 2: the pinned trial, when present, is a valid
       ;; :wm/outer-trial-v1 value (task-trial/trial-refusal).
       (or (not (contains? state :outer/trial))
           (task-trial/valid-trial? (:outer/trial state)))
       ;; R14 piece 6: closed-trial receipts, when present, are well formed
       (or (not (contains? state :outer/closed-trials))
           (valid-closed-trials? (:outer/closed-trials state)))
       (or (not (contains? state :outer/retired-trials))
           (valid-retired-trials? (:outer/retired-trials state)))))

(defn- state-bytes [state]
  (.getBytes (str (pr-str (dissoc state :source)) "\n") "UTF-8"))

(defn- makeup-values [makeup]
  (dissoc makeup :makeup/sha256 :makeup/path))

(def ^:private learned-rate-keys
  "The seven learned-A/E rate keys a :learned-rate-extension migration may
  add (each absent from the old makeup, valid in the new — validity is
  enforced by validate-makeup! on the new makeup)."
  [:a-kappa :a-seed :eta-a :omega-a :eta-e :omega-e :e-seed])

(def ^:private learning-parameter-changes
  "The changes of an existing learning parameter a makeup pin migration may
  carry: [path permitted?]. Each is a decided restatement that no scorer
  reads differently (claude-11, 2026-12-10). Everything else about the
  learned C, readiness and gain parameters stays refused.

  [:c-kit :not-yet-evaluated] 0 -> positive (R19 piece 1): the null-outcome
  preference is the scorer's geometric-mean null preference (Smith 2022
  C{2}, smith2022.txt:476, :514), so kappa * c-kit gives the counts
  55/35/5/5/15 the scorer's literal already encodes.

  [:omega-c] -> 1 (R19, decided 2026-12-10): C follows SPM, whose c update
  has no forgetting (spm_MDP_VB_X.m:1146-1159). Only the value 1 is
  permitted; any other omega-c change still refuses."
  [[[:c-kit :not-yet-evaluated]
    (fn [old new] (and (= 0 old) (positive-number? new)))]
   [[:omega-c]
    (fn [_old new] (= 1 new))]])

(defn- learning-parameter-extension
  "The migration OLD -> NEW as learned-rate additions plus permitted
  learning-parameter changes, or nil when any other value differs (or
  nothing does). {:added [rate-key ...] :changed [path ...]}: :added are
  learned-rate-keys absent from OLD and present in NEW; :changed are the
  learning-parameter-changes paths whose value differs, each checked by its
  own predicate. Every other value must be equal."
  [old new]
  (let [old-vals (makeup-values old)
        new-vals (makeup-values new)
        added (filterv (fn [k] (and (not (contains? old-vals k)) (contains? new-vals k)))
                       learned-rate-keys)
        new-vals (apply dissoc new-vals added)
        changed (filterv (fn [[path _]] (not= (get-in old-vals path) (get-in new-vals path)))
                         learning-parameter-changes)
        rest-equal? (= old-vals (reduce (fn [m [path _]] (assoc-in m path (get-in old-vals path)))
                                        new-vals changed))]
    (when (and rest-equal?
               (or (seq added) (seq changed))
               (every? (fn [[path ok?]] (ok? (get-in old-vals path) (get-in new-vals path)))
                       changed))
      {:added added :changed (mapv first changed)})))

(defn- check-makeup-extension!
  "Refuse unless OLD -> NEW is one allowed migration shape. Returns the
  learning parameters the migration changes ([] for every shape but a
  learning-parameter change), which the receipt records and
  checked-migration? recomputes."
  [old new]
  (validate-makeup! old :old-makeup)
  (validate-makeup! new :new-makeup)
  (let [extension (learning-parameter-extension old new)]
    (when-not (or (and (not (contains? old :precision-iterations))
                       (nat-int? (:precision-iterations new))
                       (= (makeup-values old)
                          (dissoc (makeup-values new) :precision-iterations)))
                  (and (contains? old :cascades) (not (contains? new :cascades))
                       (= (dissoc (makeup-values old) :cascades) (makeup-values new)))
                  (and (not (contains? old :inner-cascade))
                       (contains? new :inner-cascade)
                       (= (makeup-values old)
                          (dissoc (makeup-values new) :inner-cascade)))
                  extension)
      (refuse! :makeup-migration-not-precision-only
               {:old (makeup-values old) :new (makeup-values new)
                :allowed [:precision-extension :menu-removal-only :inner-cascade-declaration
                          :learned-rate-extension
                          :learning-parameter-change]}))
    (or (:changed extension) [])))

(defn migrate-makeup-pin
  "A precision extension, a menu-only removal, or learned-rate additions with
  the permitted learning-parameter changes (check-makeup-extension!). All
  state values except the pin are retained unchanged. State SHAs use
  write-state!'s encoding; when the supported reader supplied exact original
  bytes, the old SHA pins those bytes. The receipt names the learning
  parameters the makeup change moves. It is stored separately, never
  inserted into the learned state."
  [state old-makeup new-makeup]
  (let [changed (check-makeup-extension! old-makeup new-makeup)]
    (when-not (and (valid-state? state)
                   (= (:makeup/sha256 state) (:makeup/sha256 old-makeup))
                   (string? (:makeup/sha256 new-makeup)))
      (refuse! :makeup-migration-state-mismatch {}))
    (let [migrated (assoc state :makeup/sha256 (:makeup/sha256 new-makeup))
          receipt {:schema :wm/makeup-pin-migration-v1
                   :old-makeup old-makeup :new-makeup new-makeup
                   :old-makeup-sha256 (:makeup/sha256 old-makeup)
                   :new-makeup-sha256 (:makeup/sha256 new-makeup)
                   :old-state-sha256 (or (::bytes-sha256 (meta state))
                                         (sha256 (state-bytes state)))
                   :new-state-sha256 (sha256 (state-bytes migrated))
                   ;; Which learning parameters the makeup change moves
                   ;; (learning-parameter-changes); equal means none.
                   :changed-learning-parameters changed
                   :learning-parameters-equal (empty? changed)}]
      {:state (with-meta migrated {::migration receipt}) :receipt receipt})))

(defn- consistent-receipt?
  "The checks a migration receipt passes for its own pair of makeups, with no
  state: its schema, its old and new makeup SHAs pinning the makeups it
  carries, and its one-shape extension (check-makeup-extension!, which
  refuses any other shape) with the changed learning parameters recomputed.
  The changed parameters are recomputed from the pinned makeups, never taken
  from the receipt: the receipt must name exactly them, and claim equality
  exactly when there are none. A receipt from before the field existed has
  none and claims equality, which is still checked."
  [receipt]
  (and (= :wm/makeup-pin-migration-v1 (:schema receipt))
       (boolean? (:learning-parameters-equal receipt))
       (= (:old-makeup-sha256 receipt) (get-in receipt [:old-makeup :makeup/sha256]))
       (= (:new-makeup-sha256 receipt) (get-in receipt [:new-makeup :makeup/sha256]))
       (let [changed (check-makeup-extension! (:old-makeup receipt) (:new-makeup receipt))]
         (and (= changed (get receipt :changed-learning-parameters []))
              (= (empty? changed) (:learning-parameters-equal receipt))))))

(defn- checked-migration? [state makeup receipt]
  (and (= :wm/makeup-pin-migration-v1 (:schema receipt))
       (= makeup (:new-makeup receipt))
       (= (:makeup/sha256 state) (:makeup/sha256 makeup)
          (:new-makeup-sha256 receipt))
       ;; A durable read pins its exact bytes.  Reprinting a hash-map in a
       ;; different JVM is not a byte-identity check: hash iteration order may
       ;; differ even when the value is equal.
       (= (:new-state-sha256 receipt)
          (or (::bytes-sha256 (meta state)) (sha256 (state-bytes state))))
       (consistent-receipt? receipt)))

(defn- chain-link
  "One followed receipt, as the refusal reports it."
  [receipt status]
  {:old-makeup-sha256 (:old-makeup-sha256 receipt)
   :new-makeup-sha256 (:new-makeup-sha256 receipt)
   :new-state-sha256 (:new-state-sha256 receipt)
   :status status})

(defn- linked-receipt?
  "OLDER is the migration immediately before NEWER: it produced exactly the
  state bytes and the makeup NEWER migrated from, and it passes its own pair's
  checks. A receipt whose shape check refuses is a broken link, not a throw."
  [older newer]
  (and (= (:new-state-sha256 older) (:old-state-sha256 newer))
       (= (:new-makeup-sha256 older) (:old-makeup-sha256 newer))
       (= (:new-makeup older) (:old-makeup newer))
       (try (consistent-receipt? older)
            (catch clojure.lang.ExceptionInfo _ false))))

(defn- migration-chain
  "Follow the migration receipts back from RECEIPT (already checked against
  the current state and makeup) until one migrated from PIN. Each step reads
  the receipt write-makeup-migration! wrote for the previous state bytes,
  <path>.makeup-migration-<old-state-sha256>.edn, beside the state file at
  PATH. Returns {:reached? :chain :end}: :chain is every receipt followed,
  newest first; :end names why the walk stopped short."
  [path receipt pin]
  (loop [chain [(chain-link receipt :checked)]
         seen #{(:new-state-sha256 receipt)}
         newer receipt]
    (let [older-sha (:old-state-sha256 newer)
          file (when (and path (string? older-sha))
                 (io/file (str path ".makeup-migration-" older-sha ".edn")))
          older (when (and file (.isFile file) (not (contains? seen older-sha)))
                 (try (read-one (Files/readAllBytes (.toPath file))
                                :invalid-migration-receipt (str file))
                      (catch clojure.lang.ExceptionInfo _ ::unreadable)))]
      (cond
        (= pin (:old-makeup-sha256 newer)) {:reached? true :chain chain}
        (nil? file) {:reached? false :chain chain :end :no-receipt-path}
        (contains? seen older-sha) {:reached? false :chain chain :end :cycle}
        (nil? older) {:reached? false :chain chain :end :receipt-absent
                      :receipt (str file)}
        (= ::unreadable older) {:reached? false :chain chain :end :receipt-unreadable
                                :receipt (str file)}
        (not (linked-receipt? older newer))
        {:reached? false :chain (conj chain (chain-link older :refused))
         :end :link-refused :receipt (str file)}
        :else (recur (conj chain (chain-link older :checked)) (conj seen older-sha) older)))))

(defn- check-pending-makeup!
  "A pending selection is consumed under the makeup it was pinned to, or
  under one reached from that pin by a chain of checked migrations, each one
  shape (claude-11, 2026-12-12): the newest receipt is checked against the
  current state and makeup (checked-migration?), every earlier one against
  its own pair and against the receipt after it (linked-receipt?). A missing
  or refused link, a cycle or a pin the chain never reaches refuses with the
  chain as far as it was followed."
  [makeup state selection]
  (when (:pending state)
    (let [pin (:makeup/sha256 selection)
          receipt (::migration (meta state))]
      (when-not (= pin (:makeup/sha256 makeup))
        (let [walk (if (and receipt (checked-migration? state makeup receipt))
                     (migration-chain (::path (meta state)) receipt pin)
                     {:reached? false :chain [] :end (if receipt :receipt-refused
                                                       :no-migration-receipt)})]
          (when-not (:reached? walk)
            (refuse! :pending-makeup-migration-required
                     (merge {:selection-makeup pin :current-makeup (:makeup/sha256 makeup)}
                            (dissoc walk :reached?)))))))))

(declare checked-discharge?)

(defn read-state
  "Read the durable `R20Step.State` carrier, or return init marked `:source :init`.

  A durable state pinned to different makeup bytes refuses `:makeup-changed`."
  ([makeup] (read-state makeup default-state-path))
  ([makeup path]
   (let [file (io/file path)]
     (if-not (.isFile file)
       (assoc (init-state makeup) :source :init)
       (let [bytes (Files/readAllBytes (.toPath file))
             state (read-one bytes :invalid-state (str path))]
         (when-not (valid-state? state)
           (refuse! :invalid-state {:path (str path)}))
         (when-not (= (:makeup/sha256 makeup) (:makeup/sha256 state))
           (refuse! :makeup-changed {:path (str path)
                                     :expected (:makeup/sha256 makeup)
                                     :actual (:makeup/sha256 state)}))
         (let [digest (sha256 bytes)
               receipt-file (io/file (str path ".makeup-migration-" digest ".edn"))
               receipt (when (.isFile receipt-file)
                         (read-one (Files/readAllBytes (.toPath receipt-file))
                                   :invalid-migration-receipt (str receipt-file)))
               result (with-meta (assoc state :source :durable)
                        {::bytes-sha256 digest ::path (str path)})
               discharge-file (io/file (str path ".pending-discharge-" digest ".edn"))
               discharge (when (.isFile discharge-file)
                           (read-one (Files/readAllBytes (.toPath discharge-file))
                                     :invalid-discharge-receipt (str discharge-file)))]
           (when (and receipt (not (checked-migration? result makeup receipt)))
             (refuse! :invalid-migration-receipt {:path (str receipt-file)}))
           (when (and discharge (not (checked-discharge? result makeup discharge path digest)))
             (refuse! :invalid-discharge-receipt {:path (str discharge-file)}))
           (with-meta result {::bytes-sha256 digest ::migration receipt ::discharge discharge
                               ::path (str path)})))))))

(defn- checked-discharge?
  "A discharge receipt named by the current state digest must pin exactly this
  state, this makeup, and a backup whose exact bytes are the pinned old state
  and whose learned values equal the current ones apart from the pending step."
  [state makeup receipt path digest]
  (let [backup (io/file (str path ".pre-discharge-" (subs (str (:old-state-sha256 receipt)) 0 8)))]
    (and (= :wm/pending-discharge-v1 (:schema receipt))
         (= digest (:new-state-sha256 receipt))
         (= (:makeup/sha256 makeup) (:makeup-sha256 receipt) (:makeup/sha256 state))
         (string? (:run-id receipt))
         (contains? pending-discharge-refusal-kinds (get-in receipt [:refusal :kind]))
         (case (get-in receipt [:refusal :kind])
           :pending-steps-unrecoverable true
           :terminal-ending-class-absent
           (map? (get-in receipt [:refusal :classification-absence]))
           :run-abandoned
           (map? (get-in receipt [:refusal :abandonment-evidence])))
         (true? (:learning-parameters-equal receipt))
         (.isFile backup)
         (let [bytes (Files/readAllBytes (.toPath backup))]
           (and (= (:old-state-sha256 receipt) (sha256 bytes))
                (= (dissoc (read-one bytes :invalid-discharge-backup (str backup)) :pending :source)
                   (dissoc state :pending :source)))))))

(defn write-state!
  "Atomically replace the durable `R20Step.State` carrier in one directory."
  ([state] (write-state! default-state-path state))
  ([path state]
   (when-not (valid-state? state)
     (refuse! :invalid-state {:path (str path)}))
   (let [target (io/file path)
         parent (.getParentFile target)
         _ (io/make-parents target)
         temp (io/file parent (str "." (.getName target) "." (UUID/randomUUID) ".tmp"))]
     (try
       (Files/write (.toPath temp) (state-bytes state) (make-array java.nio.file.OpenOption 0))
       (*before-state-move* temp target)
       (Files/move (.toPath temp) (.toPath target)
                   (into-array StandardCopyOption
                               [StandardCopyOption/ATOMIC_MOVE
                                StandardCopyOption/REPLACE_EXISTING]))
       {:status :written :path (.getCanonicalPath target)
        :click-count (:click-count state) :makeup/sha256 (:makeup/sha256 state)}
       (finally
         (when (.exists temp) (Files/deleteIfExists (.toPath temp))))))))

(defn discharge-unrecoverable-pending!
  "Remove a pending learning step that can never be consumed: either its legacy
  cascade has no recoverable steps, its verified completed-run observation
  has no terminal ending class, or its run was started and provably abandoned
  (the JVM restarted after its start, or a later run has since closed in the
  same stream). The observation is lost once and said so: the
  exact old bytes are backed up and a separate receipt names the run, cascade,
  refusal and both state SHAs. Learned counts are untouched."
  ([path makeup reason]
   (discharge-unrecoverable-pending! path makeup reason nil))
  ([path makeup reason observation]
   (let [target (io/file path)
        bytes (Files/readAllBytes (.toPath target))
        state (read-state makeup path)
        pending (:pending state)
        _ (when-not pending (refuse! :no-pending-step {:path (str path)}))
        cascade-refusal (try (chosen-cascade makeup (:selection pending)) nil
                             (catch clojure.lang.ExceptionInfo e (ex-data e)))
        terminal-ending-absent?
        (and (= :deferred (:status observation))
             (= :terminal-ending-class-absent (:reason observation))
             (= (:run-id pending) (:run-id observation))
             (map? (:classification-absence observation)))
        run-abandoned?
        (and (= :deferred (:status observation))
             (= :run-abandoned (:reason observation))
             (= (:run-id pending) (:run-id observation))
             (map? (:abandonment-evidence observation)))
        refusal (cond
                  (= :pending-steps-unrecoverable (:kind cascade-refusal)) cascade-refusal
                  terminal-ending-absent?
                  {:kind :terminal-ending-class-absent
                   :classification-absence (:classification-absence observation)}
                  run-abandoned?
                  {:kind :run-abandoned
                   :abandonment-evidence (:abandonment-evidence observation)}
                  :else nil)
        _ (when-not refusal
            (refuse! :pending-step-recoverable {:run-id (:run-id pending)}))
        old-sha (sha256 bytes)
        discharged (dissoc state :pending :source)
        receipt {:schema :wm/pending-discharge-v1
                 :run-id (:run-id pending) :giraffe/run-id (:giraffe/run-id pending)
                 :cascade-id (get-in pending [:selection :cascade-id])
                 :selection-sha256 (identity/digest (:selection pending))
                 :refusal refusal :reason reason
                 :makeup-sha256 (:makeup/sha256 makeup)
                 :old-state-sha256 old-sha
                 :new-state-sha256 (sha256 (state-bytes discharged))
                 :learning-parameters-equal true}
        backup (io/file (str path ".pre-discharge-" (subs old-sha 0 8)))
        receipt-file (io/file (str path ".pending-discharge-"
                                   (:new-state-sha256 receipt) ".edn"))]
    (when (and (.exists backup)
               (not= old-sha (sha256 (Files/readAllBytes (.toPath backup)))))
      (refuse! :pending-discharge-backup-conflict {:path (str backup)}))
    (when-not (.exists backup)
      (Files/write (.toPath backup) bytes (make-array java.nio.file.OpenOption 0)))
    (spit receipt-file (str (pr-str receipt) "\n"))
    ;; Compare-and-replace at the atomic move: a click that wrote the state
    ;; after inspection must not be overwritten (codex-5 review, 2026-11-01).
    (let [outer *before-state-move*]
      (binding [*before-state-move*
                (fn [temp target]
                  (outer temp target)
                  (when-not (= old-sha (sha256 (Files/readAllBytes (.toPath (io/file target)))))
                    (.delete receipt-file)
                    (refuse! :pending-discharge-source-changed {:path (str path)})))]
        (write-state! path discharged)))
     {:status :discharged :receipt receipt :backup (.getCanonicalPath backup)
      :receipt-path (.getCanonicalPath receipt-file)})))

(defn write-makeup-migration!
  "Apply an already computed migration, retaining exact old bytes and its
  separate receipt. Refuses a changed source file before any write."
  [path {:keys [state receipt]}]
  (let [target (io/file path)
        bytes (Files/readAllBytes (.toPath target))
        old-sha (sha256 bytes)
        backup (io/file (str path ".pre-r20-" (subs old-sha 0 8)))
        receipt-file (io/file (str path ".makeup-migration-"
                                   (:new-state-sha256 receipt) ".edn"))]
    (when-not (and (= old-sha (:old-state-sha256 receipt))
                   (checked-migration? state (:new-makeup receipt) receipt)
                   (= (dissoc (read-one bytes :invalid-state (str path)) :makeup/sha256 :source)
                      (dissoc state :makeup/sha256 :source)))
      (refuse! :makeup-migration-source-changed {:path (str path)}))
    (when (and (.exists backup)
               (not= old-sha (sha256 (Files/readAllBytes (.toPath backup)))))
      (refuse! :makeup-migration-backup-conflict {:path (str backup)}))
    (when-not (.exists backup)
      (Files/write (.toPath backup) bytes (make-array java.nio.file.OpenOption 0)))
    (spit receipt-file (str (pr-str receipt) "\n"))
    (write-state! path state)
    {:status :migrated :receipt receipt :backup (.getCanonicalPath backup)
     :receipt-path (.getCanonicalPath receipt-file)}))
