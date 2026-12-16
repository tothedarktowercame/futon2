(ns futon2.aif.task-trial
  "R14 piece 2: the trial carrier, `:outer/trial` in the outer state.

  A trial is T click epochs (SPM spm_MDP_VB_X: T outcomes, T-1 actions, o_1
  observed before action 1). T is outer-select/max-chain-depth, passed in by
  the caller; it is never the longest chain of the pinned set, since a trial
  needs at least two actions for F to differ between policies (claude-11,
  R14 piece 1/2 packets, 2026-12-10).

  The policy set is pinned at click 1 from the selection that enacted a
  task: one policy per scored benefit entry of the selection's
  :policy-posterior (the grain task-policy-free-energy keys F by), plus
  stopping. Each policy keeps
    :actions  the picks recorded at click 1, padded with :stop to T (never
              chain ids: a chain id is recomputed from the current field
              every click and may name different picks later);
    :q        the entry's :ending-predictions, already padded to T by the
              scorer (piece 1);
    :G :ln-E :pi :pi-0  click 1's terms from :policy-posterior (piece 0).
  The click-1 precision (beta prior, beta, gamma) is kept beside them.
  R14 piece 5d: every policy but stopping also pins, from its click-1
  cascade row,
    :row            the row as the click-t enactment pin and step replay
                    read it (pinned-row-keys: :id :readme-cascade :units
                    :edges :steps :digest :digest-scheme :enactment-mode);
    :enactment-mode the row's mode (:discovery | :implementation);
    :scoring-entry  the entry selection-canonical-g/score was given for it
                    (outer-select's entry->candidate shape), so
                    selection-remaining-g can rebuild the click-1 scoring
                    context with the record's facts and R1.
  :choices holds one entry per click choice of the trial, in order:
    {:epoch k :beta b :gamma g :masses {action mass} :action u
     :G-at-t {policy-id G}}
  open-trial writes click 1's from the policy posterior; choose-at-epoch
  reads :beta-previous from the last one.
  :observed starts empty: F at epoch 1 is the common term recorded by
  piece 0 (:f-source :trial-epoch-1-common); nothing is written for it here.
  Policies are never removed from a trial by what is enacted later.

  Pure functions. outer-state validates the key on read and write."
  (:require [futon2.aif.task-policy-free-energy :as policy-f]))

(def trial-schema :wm/outer-trial-v1)

(def likelihood-contract
  "The WM adapter contract under which a trial's pinned q_pi(o) was built.
  This is not the learned A's changing data revision: a trial deliberately
  freezes that data for its lifetime.  It changes only when the adapter's
  interpretation of likelihood changes, so an older open trial must be
  retired rather than silently continued under new semantics."
  :wm/learned-a-full-support-v1)

(def stop-action
  "The empty action (outer-select/stop-action)."
  :stop)

(defn- refusal [kind data]
  (merge {:status :refused :kind kind} data))

(defn- pick? [a]
  (and (string? a) (seq a)))

(defn- action? [a]
  (or (= stop-action a) (pick? a)))

(def enactment-modes #{:discovery :implementation})

(def pinned-row-keys
  "The cascade-row keys a click-t enactment pin and the step replay read
  (outer-select/validate-enactment-pin!, outer-state next-state)."
  [:id :readme-cascade :units :edges :steps :digest :digest-scheme :enactment-mode])

(defn- pin-refusal
  "Nil when a task policy (not stopping) carries a well-formed click-1 pin."
  [{:keys [id cascade-id actions row enactment-mode scoring-entry]}]
  (cond
    (not (and (map? row) (pick? (:digest row)))) (refusal :trial-row-pin-missing {:policy id})
    (not= cascade-id (:id row)) (refusal :trial-row-pin-mismatch {:policy id :cascade-id cascade-id
                                                                  :row-id (:id row)})
    (not (and (contains? enactment-modes enactment-mode)
              (= enactment-mode (:enactment-mode row))))
    (refusal :trial-enactment-mode-invalid {:policy id :enactment-mode enactment-mode
                                            :row-mode (:enactment-mode row)})
    (not (and (map? scoring-entry) (= cascade-id (:id scoring-entry))
              (= (first actions) (:pick scoring-entry))))
    (refusal :trial-scoring-entry-invalid {:policy id})))

(defn- policy-refusal [T {:keys [id actions q] :as policy}]
  (cond
    (not (map? policy)) (refusal :trial-policy-not-a-map {:policy policy})
    (not (vector? actions)) (refusal :trial-actions-not-a-vector {:policy id})
    (not= T (count actions)) (refusal :trial-actions-length {:policy id :T T :count (count actions)})
    (some (complement action?) actions)
    (refusal :trial-unknown-action {:policy id :actions (vec (remove action? actions))})
    ;; padding only: once a policy stops it takes no further pick
    (some pick? (drop-while pick? actions))
    (refusal :trial-action-after-stop {:policy id :actions actions})
    (not (vector? q)) (refusal :trial-q-not-a-vector {:policy id})
    (not= T (count q)) (refusal :trial-q-length {:policy id :T T :count (count q)})
    (some (complement map?) q) (refusal :trial-q-not-a-map {:policy id})
    (not (number? (:G policy))) (refusal :trial-g-absent {:policy id})
    (not= policy-f/stopping-id id) (pin-refusal policy)))

(defn- f-value? [x]
  (or (= :infinite x) (and (number? x) (not (neg? x)))))

(defn- observed-refusal
  "An :observed entry (R14 piece 3, policy-f/trial-epoch-term) is the K-th
  epoch and either carries F for every policy (a number or :infinite) or
  says it added no term (:term :none)."
  [ids k entry]
  (cond
    (not (map? entry)) (refusal :trial-observed-entry-invalid {:epoch k})
    (not= k (:epoch entry)) (refusal :trial-observed-entry-invalid {:epoch k :entry-epoch (:epoch entry)})
    (= :none (:term entry)) (when (contains? entry :F)
                              (refusal :trial-observed-entry-invalid {:epoch k :reason :term-none-with-F}))
    (not (and (map? (:F entry)) (= ids (set (keys (:F entry))))
              (every? f-value? (vals (:F entry)))))
    (refusal :trial-observed-entry-invalid {:epoch k :reason :F-not-per-policy})))

(defn- finite-pos? [x]
  (and (number? x) (pos? x) (Double/isFinite (double x))))

(defn- choice-refusal
  "Nil when the K-th :choices entry is well formed for policies IDS."
  [ids k entry]
  (let [{:keys [beta gamma masses action]} entry
        g-at-t (:G-at-t entry)]
    (cond
      (not (map? entry)) (refusal :trial-choice-not-a-map {:choice k})
      (not= k (:epoch entry)) (refusal :trial-choice-epoch {:choice k :entry-epoch (:epoch entry)})
      (not (finite-pos? beta)) (refusal :trial-choice-beta {:choice k :beta beta})
      ;; gamma is the precision 1/beta (Friston 2017 eq. 2.7)
      (not (and (finite-pos? gamma) (< (Math/abs (- 1.0 (* (double gamma) (double beta)))) 1e-9)))
      (refusal :trial-choice-gamma {:choice k :beta beta :gamma gamma})
      (not (and (map? masses) (seq masses)
                (every? action? (keys masses))
                (every? #(and (number? %) (<= 0 % 1)) (vals masses))
                (< (Math/abs (- 1.0 (double (reduce + 0 (vals masses))))) 1e-9)))
      (refusal :trial-choice-masses {:choice k})
      (not (and (action? action) (contains? masses action)))
      (refusal :trial-choice-action {:choice k :action action})
      (not (and (map? g-at-t) (= ids (set (keys g-at-t)))
                (every? #(and (number? %) (Double/isFinite (double %))) (vals g-at-t))))
      (refusal :trial-choice-g-at-t {:choice k}))))

(defn trial-refusal
  "Nil when TRIAL is a well-formed :outer/trial, else a typed refusal
  {:status :refused :kind k ...}. EXPECTED-T, when given, must equal the
  trial's :T (:trial-length-mismatch)."
  ([trial] (trial-refusal trial nil))
  ([trial expected-T]
   (let [{:keys [T policies opened-by observed epoch choices]} trial]
     (cond
       (not (map? trial)) (refusal :trial-not-a-map {})
       (not= trial-schema (:schema trial)) (refusal :trial-schema {:schema (:schema trial)})
       (not (pos-int? T)) (refusal :trial-length-invalid {:T T})
       (and (some? expected-T) (not= expected-T T))
       (refusal :trial-length-mismatch {:T T :expected expected-T})
       (not (and (map? opened-by) (pick? (:run-id opened-by))
                 (pick? (:selection-sha opened-by))))
       (refusal :trial-pin-missing {:opened-by opened-by})
       (not (vector? observed)) (refusal :trial-observed-not-a-vector {})
       ;; R14 piece 3: one :observed entry per enacted action epoch, so
       ;; :epoch is (count :observed) + 1, and T + 1 once all T are recorded
       (not (and (int? epoch) (<= 1 epoch (inc T)) (= epoch (inc (count observed)))))
       (refusal :trial-epoch-invalid {:epoch epoch :T T :observed (count observed)})
       (not (vector? choices)) (refusal :trial-choices-not-a-vector {})
       ;; R14 piece 5d: one choice per click; click t's choice is made at
       ;; epoch t, so there are never more than min(epoch, T)
       (< (min epoch T) (count choices))
       (refusal :trial-choices-ahead-of-epoch {:epoch epoch :choices (count choices)})
       (not (and (vector? policies) (seq policies))) (refusal :trial-policies-absent {})
       (not (apply distinct? (map :id policies)))
       (refusal :trial-policy-id-collision {:ids (mapv :id policies)})
       :else
       (or (some #(policy-refusal T %) policies)
           (some identity (map #(observed-refusal (set (map :id policies)) %1 %2)
                               (range 1 (inc (count observed))) observed))
           (let [stops (filter #(= policy-f/stopping-id (:id %)) policies)]
             (when-not (and (= 1 (count stops))
                            (every? #(= stop-action %) (:actions (first stops))))
               (refusal :trial-stopping-absent {})))
           (some identity (map #(choice-refusal (set (map :id policies)) %1 %2)
                               (range 1 (inc (count choices))) choices)))))))

(defn valid-trial?
  ([trial] (nil? (trial-refusal trial)))
  ([trial expected-T] (nil? (trial-refusal trial expected-T))))

(defn complete-reason
  "Why TRIAL is complete, or nil while it is open (R14 piece 6):
  :all-epochs-observed once all T action epochs are recorded (:epoch is
  T + 1), :stop-chosen once the last recorded choice is the empty action.
  A nil TRIAL is not complete."
  [trial]
  (when (map? trial)
    (cond
      (> (:epoch trial) (:T trial)) :all-epochs-observed
      (= stop-action (:action (peek (:choices trial)))) :stop-chosen)))

(def closed-trial-schema :wm/outer-trial-closed-v1)

(defn closed-trial-receipt
  "The record a complete TRIAL leaves when it is closed (R14 piece 6):
  {:schema :trial-id :T :epoch :reason :opened-by :choices :receipt-run-ids
  :sha256}. :receipt-run-ids are the run ids of the trial's :observed
  epochs in epoch order, i.e. the keys of the consumption receipts that
  carry this :trial-id; the receipts themselves stay in
  :outer/consumptions and are not copied. Nil when TRIAL is not complete."
  [trial digest-fn]
  (when-let [reason (complete-reason trial)]
    (let [r {:schema closed-trial-schema
             :trial-id (:trial-id trial)
             :T (:T trial)
             :epoch (:epoch trial)
             :reason reason
             :opened-by (:opened-by trial)
             :choices (:choices trial)
             :receipt-run-ids (vec (keep :run-id (:observed trial)))}]
      (assoc r :sha256 (digest-fn r)))))

(defn- refuse! [r]
  (throw (ex-info (str "Outer trial refused: " (name (:kind r))) r)))

(defn- picks-of-cascade [c]
  (vec (remove #(or (nil? %) (= :no-pick %))
               (or (get-in c [:chain :picks]) [(:pick c)]))))

(defn scoring-entry
  "The entry selection-canonical-g/score is given for CASCADE (as
  outer-select's entry->candidate builds it)."
  [cascade]
  (cond-> {:id (:id cascade) :patterns (:patterns cascade) :pick (:pick cascade)
           :relation-class (get-in cascade [:relation :class])}
    (:chain cascade) (assoc :picks (get-in cascade [:chain :picks])
                            :relation-classes (get-in cascade [:chain :relation-classes]))))

(defn- pad [T xs]
  (vec (take T (concat xs (repeat stop-action)))))

(defn open-trial
  "The :outer/trial value pinned by SELECTION (the retained outer selection
  of click 1), or nil when the selection enacted no task (an abstained
  click opens no trial). OPTS: {:T trial length (required) :run-id the
  click's run id (required)}. Refuses (ex-info, typed) when the selection
  carries no :policy-posterior, a policy's entry or cascade is missing, its
  first recorded pick is not the posterior's first task, or the result is
  not a valid trial."
  [selection {:keys [T run-id]}]
  (when-let [target (get-in selection [:selection :selected :target])]
    (let [pp (:policy-posterior selection)
          _ (when-not (map? pp) (refuse! (refusal :trial-policy-posterior-absent {})))
          entry-by-id (into {} (map (juxt :entry-id identity)) (:benefit-entries selection))
          cascade-by-id (into {} (map (juxt :id identity)) (:cascades selection))
          policy
          (fn [{:keys [id first-task]}]
            (let [terms (get-in pp [:terms id])
                  base (select-keys terms [:G :ln-E :pi :pi-0])]
              (if (= policy-f/stopping-id id)
                (assoc base :id id :cascade-id policy-f/stopping-id
                       :actions (pad T [])
                       :q (get-in selection [:abstention :prediction :trajectory :ending-predictions]))
                (let [entry (or (entry-by-id id)
                                (refuse! (refusal :trial-entry-absent {:policy id})))
                      cascade (or (cascade-by-id (:cascade-id entry))
                                  (refuse! (refusal :trial-cascade-absent
                                                    {:policy id :cascade-id (:cascade-id entry)})))
                      picks (picks-of-cascade cascade)]
                  (when-not (= first-task (first picks))
                    (refuse! (refusal :trial-first-action-mismatch
                                      {:policy id :first-task first-task :picks picks})))
                  (assoc base :id id :cascade-id (:cascade-id entry) :benefit (:benefit entry)
                         :actions (pad T picks)
                         :q (:ending-predictions entry)
                         :row (select-keys cascade pinned-row-keys)
                         :enactment-mode (:enactment-mode cascade)
                         :scoring-entry (scoring-entry cascade))))))
          policies (mapv policy (:candidates pp))
          trial {:schema trial-schema
                 :trial-id run-id
                 :likelihood-contract likelihood-contract
                 :a-counts (:likelihood-a-counts selection)
                 :T T
                 :epoch 1
                 ;; D8 (claude-11, 8ec37cb2f): the selection's id is the
                 ;; one the want path gives an outer selection,
                 ;; "outer-selection/" + its enactment sha
                 ;; (full_loop_runner.clj:3560). With no sha there is no id,
                 ;; and trial-refusal refuses the trial :trial-pin-missing.
                 :opened-by {:run-id run-id
                             :selection-id (let [sha (get-in selection [:enactment :selection-sha])]
                                             (when (pick? sha) (str "outer-selection/" sha)))
                             :selection-sha (get-in selection [:enactment :selection-sha])
                             :chosen-task target}
                 :precision (select-keys pp [:beta-prior :beta :beta-source :gamma])
                 :f-source (:f-source pp)
                 :e-source (:e-source pp)
                 :policies policies
                 ;; entries that are not policies of this trial, as the
                 ;; posterior listed them (no pick: stopping itself; G not
                 ;; a number: not scored)
                 :same-as-stopping (vec (:same-as-stopping pp))
                 :unscored (vec (:unscored pp))
                 :observed []
                 ;; click 1's choice (piece 0's posterior)
                 :choices [{:epoch 1
                            :beta (:beta pp)
                            :gamma (:gamma pp)
                            :masses (:masses pp)
                            :action (get-in pp [:action :task])
                            :G-at-t (into {} (map (fn [p] [(:id p) (:G p)])) policies)}]}]
      (when-let [r (trial-refusal trial T)] (refuse! r))
      trial)))
