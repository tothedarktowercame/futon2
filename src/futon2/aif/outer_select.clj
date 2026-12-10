(ns futon2.aif.outer-select
  "Task choice with retained library evidence, corresponding to `R20Step.chosenCascadeEntry` and `step`."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.outer-argue :as outer-argue]
            [futon2.aif.outer-menu :as menu]
            [futon2.aif.outer-observation :as observation]
            [futon2.aif.selection-cascade :as selection-cascade]
            [futon2.aif.selection-canonical-g :as selection-g]
            [futon2.aif.selection-shared-prediction :as shared-prediction]))

(declare value-of)

(defn- argument-frame [input]
  (try
    (outer-argue/frame input)
    (catch Throwable error
      {:schema :cascade/argument-frame-v1
       :status :unavailable
       :reason (or (ex-data error) (ex-message error) (str error))})))

(defn source-header
  "Parse the three operator-facing header fields and compare the live bytes to PIN."
  [{:keys [path sha256]}]
  (if-not path
    {:path :absent :sha256 :absent :pin :absent
     :header {:date :absent :status :absent :timebox :absent}}
    (let [file (io/file path)]
      (if-not (.isFile file)
        ;; The pinned source is gone or unreadable at selection time: typed, so
        ;; a renamed task file cannot fail the selection it is explaining.
        {:path path :sha256 :absent :pin :unreadable
         :header {:date :absent :status :absent :timebox :absent}}
        (let [bytes (java.nio.file.Files/readAllBytes (.toPath file))
              text (String. bytes "UTF-8")
              digest (identity/sha256 text)
              lines (take 30 (str/split-lines text))
              field (fn [label]
                      (or (some #(second (re-matches
                                          (re-pattern (str "\\*\\*" label ":?\\*\\*:?\\s*(.+)")) %))
                                lines)
                          :absent))]
          {:path (.getCanonicalPath file)
           :sha256 digest
           :pin (if (= sha256 digest) :matches :drifted)
           :header {:date (field "Date") :status (field "Status") :timebox (field "Timebox")}})))))

(defn- fmt4 [x]
  (String/format java.util.Locale/ROOT "%.4f" (to-array [(double x)])))
(defn- short-header [header]
  (let [short #(if (= :absent %) "absent" (first (str/split % #" maximum| —| \(")))]
    (str "Header: dated " (short (:date header)) ", status " (short (:status header))
         ", timebox " (short (:timebox header)) ".")))

(defn- render-step [step]
  (cond
    (= :ready-gate step) "ready gate"
    (= :focus-gate step) "focus gate"
    (= :placed-gate step) "placed gate"
    (map? step) (str "status gate " (:status-gate step))
    :else (name step)))

(defn- render-order-value [step value]
  (str (case step :by-rank "rank " :by-cone "cone " :by-unblocks "unblocks " "") value))

(defn render-selection-why
  "The sole renderer for typed selection explanations."
  [kind row]
  (case kind
    :class
    (let [steps (:steps row)
          gate (first (filter #(contains? % :out) steps))
          orders (filter #(contains? % :pick-value) steps)
          order-text (str/join "; " (map (fn [{:keys [step pick-value runner-up]}]
                                            (str (render-step step) " took "
                                                 (render-order-value step pick-value)
                                                 (when runner-up
                                                   (str " (runner-up " (:target runner-up) " at "
                                                        (render-order-value step (:value runner-up)) ")")))) orders))
          rank-note (if (= :computed-before-reading (get-in row [:giraffe :rank-basis]))
                      (str " Rank was computed before the reading stage demoted it (prerequisite "
                           (first (get-in row [:giraffe :prerequisites])) " unresolved).") "")
          altitude (get-in row [:terms :altitude])
          ways (get-in row [:placement :ways])
          action (get-in row [:placement :action])]
      (str (str/join ", " (map name (:cascades row))) " picked " (:pick row)
           (when-let [bs (seq (:benefit row))]
             (str " for " (str/join ", " (map #(if (keyword? %) (name %) (str %)) bs))))
           ": "
           (when gate (str (render-step (:step gate)) " left " (:out gate) " of " (:in gate) "; "))
           order-text "." rank-note " " (short-header (get-in row [:source :header]))
           " G " (fmt4 (:G row))
           (when altitude (str " (+" altitude " altitude: predicts stopping)")) "."
           (when (seq ways)
             (str " Serves " (first ways)
                  (when-let [also (second ways)] (str ", also " also))
                  " (" action ")."))))
    :abstention
    (str "stopping: G " (fmt4 (:G row)) " = risk " (fmt4 (get-in row [:terms :risk]))
         " + altitude " (get-in row [:terms :altitude]) " ("
         (get-in row [:altitude-source :resource]) " "
         (subs (get-in row [:altitude-source :sha256]) 0 6) "…)")
    :decision
    (str "chose " (:pick row)
         (when-let [bs (seq (:benefit row))]
           (str " for " (str/join ", " (map #(if (keyword? %) (name %) (str %)) bs))))
         " (G " (fmt4 (:G row)) ") over stopping ("
         (fmt4 (:abstention-G row)) ") and " (:other-class-count row)
         " other class; margin to stopping " (fmt4 (:margin-to-abstention row)) " nats")))

(defn- why-class [class cascades traces facts entry-index]
  (let [;; Members are entry ids; cascade rows are menu-grain and carry only
        ;; their best entry's id, so match on the members' cascade ids --
        ;; otherwise a second benefit's class finds no cascade and no trace.
        member-cascades (set (keep #(:cascade-id (get entry-index %)) (:members class)))
        arrangements (filter #(member-cascades (:id %)) cascades)
        cascade (last (sort-by #(count (:steps %)) arrangements))
        fact (value-of facts (:pick class))
        prerequisites (mapv :to (get-in fact [:graph-terms :prerequisites]))
        source (source-header (get-in fact [:dependency-reading :source]))
        row {:class (:id class) :pick (:pick class)
             :cascades (vec (distinct (keep #(:cascade-id (get entry-index %))
                                            (:members class))))
             :benefit (:benefit class) :steps (get traces (:id cascade))
             :giraffe {:rank (:rank fact) :status (:status fact)
                       :reason (get-in fact [:graph-terms :reason])
                       :unblocks (:unblocks fact) :cone (:cone fact)
                       ;; GR-2 labels the Giraffe row itself once ranks are
                       ;; reassigned after reading; prefer the row's own label.
                       :rank-basis (or (:rank-basis fact)
                                       (if (and (:rank fact) (not= :ready (:status fact)))
                                         :computed-before-reading :as-ranked))
                       :prerequisites prerequisites
                       :evidence (get-in fact [:graph-terms :prerequisites 0 :evidence])}
             :placement (select-keys (:placement fact) [:ways :action :status :wing])
             :source source :terms (:terms class) :G (:G class)}]
    (assoc row :rendered (render-selection-why :class row))))

(defn selection-why [classes cascades abstention traces facts outcome chosen-class
                    entry-index]
  (let [class-rows (mapv #(why-class % cascades traces facts entry-index) classes)
        ordered (sort-by :G class-rows)
        class-rows (mapv (fn [row]
                           (let [others (remove #(= (:class row) (:class %)) ordered)]
                             (assoc row
                                    :margin-to-next (when-let [next (first others)]
                                                      (Math/abs (double (- (:G next) (:G row)))))
                                    :margin-to-abstention (- (:G abstention) (:G row)))))
                         class-rows)
        abstention (assoc abstention :altitude-source
                          (assoc (:altitude-source abstention)
                                 :resource selection-cascade/abstention-altitude-resource))
        abstention (assoc abstention :rendered (render-selection-why :abstention abstention))
        chosen (some #(when (= chosen-class (:class %)) %) class-rows)
        decision (when chosen
                   (let [row {:status (:status outcome) :pick (:pick chosen)
                              :benefit (:benefit chosen) :G (:G chosen)
                              :abstention-G (:G abstention)
                              :other-class-count (dec (count class-rows))
                              :margin-to-abstention (- (:G abstention) (:G chosen))}]
                     (assoc row :rendered (render-selection-why :decision row))))]
    {:schema :wm/selection-why-v1 :classes class-rows :abstention abstention :decision decision}))

(defn- refuse! [kind data]
  (throw (ex-info "Outer selection refused" (cond-> (assoc data :kind kind)
                     (:selection-evidence data)
                     (assoc-in [:selection-evidence :outcome] {:status :refused :kind kind})))))

(defn enactment-selection-sha
  "Digest the immutable outer-choice fields bound by an enactment pin.  Later
  runtime annotations are deliberately outside this carrier."
  [selection]
  (identity/digest {:cascade-id (:cascade-id selection)
                    :cascade-digest (:cascade-digest selection)
                    :chosen-class (:chosen-class selection)
                    :selected (get-in selection [:selection :selected])}))

(defn validate-enactment-pin!
  "Return the retained pin when it still names and hashes this outer choice."
  [selection]
  (let [pin (:enactment selection)]
    (when-not (and (map? pin)
                   (contains? #{:discovery :implementation} (:mode pin))
                   (= (:cascade-id selection) (:outer-cascade-id pin))
                   (= (enactment-selection-sha selection) (:selection-sha pin)))
      (refuse! :outer-selection/enactment-pin-invalid
               {:enactment pin
                :cascade-id (:cascade-id selection)
                :expected-selection-sha (enactment-selection-sha selection)}))
    pin))

(defn- attach-enactment-pin
  [result chosen-class construction]
  (if-not (contains? construction :enactment-modes)
    ;; Explicit legacy/unit seam. Production outer-menu/construct always emits
    ;; the map and refuses every unmapped executable cascade.
    result
    (let [mode-map (:enactment-modes construction)
          entry->cascade (into {} (map (juxt :entry-id :cascade-id))
                                 (:benefit-entries result))
          members (:members chosen-class)
          cascade-ids (vec (distinct (keep entry->cascade members)))
          missing (vec (remove #(contains? mode-map %) cascade-ids))
          modes (set (keep mode-map cascade-ids))]
      (when (seq missing)
        (refuse! :outer-selection/enactment-mode-unmapped
                 {:cascades missing :selection-evidence result}))
      (when-not (= 1 (count modes))
        (refuse! :outer-selection/enactment-mode-conflict
                 {:cascades members :modes modes :selection-evidence result}))
      (let [pin {:mode (first modes)
                 :outer-cascade-id (:cascade-id result)
                 :selection-sha (enactment-selection-sha result)}]
        (assoc result :enactment pin)))))

(defn- relation-class
  "The relation class the scorer would see for TARGET, or ::no-relation-fn
  when the observation carries no relation function at all (pure unit
  fixtures; the production scoring path always supplies one, and a nil
  function cannot be scored -- `ending-class` would throw)."
  [observation target]
  (let [relation (:relation observation)]
    (if (fn? relation)
      (relation (:focus observation) target)
      ::no-relation-fn)))

(defn- known-relation?
  [class]
  (contains? #{:focus :associated :useful-elsewhere} class))

(defn- value-of [x k] (if (fn? x) (x k) (get x k)))

(defn known-term-field
  "Keep only candidates with a Lean-recognised target relation in the scoring
  field. Unknown relations remain in the upstream enumerated census, with the
  receipt's absence reason and authority pins retained in a typed exclusion."
  [{:keys [field focus relation facts]}]
  (reduce
   (fn [partition candidate]
     (let [target (:target candidate)
           class (relation focus target)
           receipt (get-in (value-of facts target) [:relation :receipt])]
       (if (known-relation? class)
         (update partition :field conj candidate)
         (update partition :excluded conj
                 (cond-> {:target target
                          :reason :relation-unrecognised
                          :relation-class class
                          :relation-reason (or (get-in receipt [:relation :reason])
                                               :relation-receipt-unavailable)
                          :relation-receipt-digest (when receipt
                                                     (identity/sha256 (pr-str receipt)))}
                   (get-in receipt [:derived-via :corpus-sha256])
                   (assoc :corpus-sha256 (get-in receipt [:derived-via :corpus-sha256]))
                   (get-in receipt [:derived-via :focus-manifest-sha256])
                   (assoc :focus-manifest-sha256
                          (get-in receipt [:derived-via :focus-manifest-sha256])))))))
   {:field [] :excluded [] :requests []}
   field))

(defn apply-c1-exclusions [partition original-field exclusions]
  (let [targets (set (map :target original-field))]
    (when-not (and (= (count exclusions) (count (set (map :target exclusions))))
                   (every? #(and (contains? targets (:target %))
                                 (contains? #{:c1-already-satisfied
                                              :c2-legitimate-question
                                              :c3-harm-declined}
                                            (:reason %))
                                 (string? (:pin %)) (seq (:pin %))) exclusions))
      (refuse! :invalid-c1-exclusions {:c1-exclusions exclusions}))
    (let [excluded-targets (set (map :target exclusions))]
      (-> partition
          (update :field #(filterv (comp not excluded-targets :target) %))
          (update :excluded into exclusions)))))

(defn- cascade-record [observation cascade candidate]
  (let [target (:target candidate)
        class (if candidate (relation-class observation target) :no-pick)
        receipt (get-in (value-of (:facts observation) target) [:relation :receipt])]
    (when (and receipt (not= class (:class receipt)))
      (refuse! :relation-receipt-class-mismatch {:target target :class class :receipt receipt}))
    (merge (update cascade :steps #(mapv (fn [i step] (selection-cascade/typed-step step (str (name (:id cascade)) "/step-" i))) (range) %))
           {:pick (or target :no-pick)
            :pick-facts (when candidate
                          (select-keys (value-of (:facts observation) target)
                                       [:status :cone :unblocks :rank]))
            :relation (cond-> {:class class
                              :receipt-digest (when receipt (identity/sha256 (pr-str receipt)))}
                        (nil? receipt) (assoc :status :absent :reason :receipt-unavailable))
            :reach (or (:reach (value-of (:facts observation) target))
                       {:value (:reach candidate)
                        :source (if candidate (or (:reach-source candidate)
                                                  :reach-source-unavailable) :no-pick)})})))

(defn g-units
  "Same six-place HALF_EVEN quantization as the run-facts exporter. The inner
  cascade-selection namespace at this base exposes no g-units helper."
  [g]
  (-> (BigDecimal. (double g))
      (.setScale 6 java.math.RoundingMode/HALF_EVEN)
      (.movePointRight 6) .longValueExact))

(defn parameters-digest
  "Digest of the parameter posterior a cascade predicts (Requirements Q11), or nil
  for a record scored pick-only, which carries none."
  [cascade]
  (when (contains? (:prediction cascade) :parameters)
    (identity/digest (get-in cascade [:prediction :parameters]))))

(defn choice-input-digest
  "Choice-scoped Q6 inputs. Whole-field reading/graph pins remain in the
  construction, not in the equality test for repeating a choice situation."
  [selection focus]
  (let [c (:construction selection)
        covers {:classes (vec (sort-by pr-str (map #(select-keys % [:prediction-digest :g-units :pick :benefit]) (:classes selection))))
                :abstention-g-units (g-units (get-in selection [:abstention :G]))
                :forbidden (vec (sort-by pr-str (:forbidden selection)))
                :focus focus :library (get-in c [:library :sha256]) :kernel (:kernel c)}]
    {:sha256 (identity/digest covers) :covers covers
     :excludes {:reading (:reading c) :graph (:graph c)
                :reason "whole-field pins change on every click; the field enters the digest through the classes it produces"}}))

(defn valid-forbidden-evidence?
  "The exact check `select` applies to `:forbidden`/`:forbidden-evidence`:
  one entry per forbidden target, each in the field, with a keyword reason
  and a non-blank string pin."
  [forbidden forbidden-evidence field]
  (and (set? forbidden)
       (= forbidden (set (map :target forbidden-evidence)))
       (= (count forbidden) (count forbidden-evidence))
       (every? #(and (contains? (set (map :target field)) (:target %))
                     (keyword? (:reason %)) (string? (:pin %)) (seq (:pin %)))
               forbidden-evidence)))

(defn configured-task-selection-library-root
  "Resolve the task-selection pattern root without assuming Joe's zone layout.
  The dedicated root wins, followed by the general pattern-library root and
  then the installation code root. The historical home-relative path remains
  the default for an unconfigured developer checkout."
  ([] (configured-task-selection-library-root (System/getenv)))
  ([env]
   (or (some-> (get env "FUTON_TASK_SELECTION_LIBRARY_ROOT") str/trim not-empty)
       (some-> (get env "FUTON_PATTERN_LIBRARY_ROOT")
               str/trim not-empty (str/replace #"/+$" "")
               (str "/task-selection"))
       (some-> (get env "FUTON_CODE_ROOT")
               str/trim not-empty (str/replace #"/+$" "")
               (str "/futon3/library/task-selection"))
       (str (System/getProperty "user.home")
            "/code/futon3/library/task-selection"))))

(def max-chain-depth
  "Longest chain prefix built from one cascade's ordered field (bounds the
  policy space; the scorer's horizon cap is 10 epochs)."
  3)

(defn giraffe-ordered
  "The admitted field in Giraffe rank order (Joe, 2026-11-13: Giraffe, JIRA plus
  AIF, weighs in as an outer-outer loop).  Every cascade's own steps are stable
  sorts and gates, so rank decides only among what a cascade leaves tied.  A task
  without a rank keeps its place after the ranked ones."
  [facts field]
  (vec (sort-by #(let [r (:rank (value-of facts (:target %)))]
                   (if (nat-int? r) [0 r] [1 0]))
                field)))

(defn chain-variants
  "Semilattice cascades over the ordered field (Joe, 2026-11-13: a cascade \"might
  select 8 first b/c it anticipates selecting 10 next\"): for each menu cascade
  with recorded steps that leave an ordered field of two or more tasks, the chain prefixes of
  depth 2 .. max-chain-depth.  A chain enacts its first pick; its later picks'
  patterns fire once that pick can begin (selection-canonical-g/candidate).
  Ranking among depths is by novelty alone for now (Joe: accepted)."
  [menu facts field selection-context]
  (vec (for [c menu
             ;; Function steps (the unit seam) give no recorded order to chain
             ;; over, and are applied exactly once by contract.
             :when (not-any? #(and (map? %) (or (contains? % :gate) (contains? % :order)))
                             (:steps c))
             :let [order (try (mapv :target (selection-cascade/apply-selection-cascade
                                             (:steps c) facts field selection-context))
                              (catch clojure.lang.ExceptionInfo _ []))]
             k (range 2 (inc (min max-chain-depth (count order))))]
         (let [picks (subvec order 0 k)
               chained (assoc c :id (keyword (str (name (:id c)) "--chain-" k))
                               ;; R14 2a: each pick's relation class, so the
                               ;; scorer can emit pick k's ending at epoch k.
                               :chain {:base (:id c) :depth k :picks picks
                                       :relation-classes
                                       (mapv #(let [f (:relation-class selection-context)]
                                                (when f (f %)))
                                             picks)})]
           ;; The digest must be recomputable from the carrier alone
           ;; (name/readme-cascade/units/edges), exactly as
           ;; outer-state/chosen-cascade replays it. Hashing the base
           ;; digest instead pins a value no replay can reproduce.
           (assoc chained :digest (menu/cascade-digest chained))))))

(def ^:dynamic *r1-of*
  "Test seam: the r1-of for selections whose makeup carries none, as
  selection-canonical-g/*extra-interpretations* is for interpretations.
  Production leaves it nil (the futon3c item-r1 resolve below runs)."
  nil)

(defn selection-r1-of
  "The r1-of fn selection_canonical_g/score requires (SelectionR1, E4):
  futon3c.cascade.live-r1/item-r1, reached with requiring-resolve as
  full_loop_runtime already reaches futon3c fns. When futon3c is not on the
  classpath the selection refuses typed :r1-unavailable -- never a silent
  point-mass fallback. A makeup may pass :r1-of explicitly (tests bind
  *r1-of*)."
  [makeup]
  (or (:r1-of makeup) *r1-of*
      ;; requiring-resolve returns a Var; deref it (a Var is not fn?, so
      ;; testing the Var itself would refuse every live click).
      (let [f (try (some-> (requiring-resolve 'futon3c.cascade.live-r1/item-r1) deref)
                   (catch Throwable _ nil))]
        (when-not (fn? f)
          (refuse! :r1-unavailable
                   {:reason "futon3c.cascade.live-r1/item-r1 is not resolvable and no :r1-of was supplied"}))
        f)))

(defn- benefit-partition
  "Admission by benefit at the FIELD (Joe 2026-11-27, follow-up: most open
  Giraffe items are unlinked, so the pick-level backstop alone would refuse
  most real clicks). Each admitted candidate's item-r1 result:

    :linked    stays in :field
    :unlinked  moves to :excluded as {:target t :reason :no-benefit-path
                                      :why <item-r1 :why>}
    :refused   refuses the selection typed :r1-refused with the target and
               reason -- never silently dropped
    anything else  the same refusal (a malformed result is not a link)."
  [partition r1-of]
  (reduce
   (fn [partition candidate]
     (let [target (:target candidate)
           r (r1-of target)]
       (case (:status r)
         :linked partition
         :unlinked (-> partition
                       (update :field (fn [field]
                                        (vec (remove (fn [c] (= target (:target c))) field))))
                       (update :excluded conj {:target target
                                               :reason :no-benefit-path
                                               :why (:why r)}))
         (refuse! :r1-refused {:target target :detail (:reason r)}))))
   partition
   (:field partition)))

(def r1-result-keys
  "The item-r1 result keys selection keeps per pick in its :r1 receipt
  (the same set selection-canonical-g's r1-belief sanitises)."
  [:status :benefits :below :log-hash :calibration :via :why :benefit-notes])

(defn- by-benefit-figures
  "The per-benefit figures an item-r1 :linked result carries (futon3c
  e14c81f86, :by-benefit in :benefits order): {benefit below}. A linked
  result without a usable :by-benefit refuses typed -- the combined :below
  is never a fallback (Joe, 2026-12-04: no totting up across benefits;
  claude-27 PC-C2b design 4)."
  [pick r]
  (let [bb (:by-benefit r)]
    (if (and (vector? bb) (seq bb)
             (every? #(and (map? %) (contains? % :benefit)
                           (number? (:below %)) (<= 0 (:below %) 1)) bb))
      (if (apply distinct? (map :benefit bb))
        (into {} (map (fn [e] [(:benefit e) (:below e)])) bb)
        ;; A map would keep one figure of a repeated benefit and drop the
        ;; other without saying so (claude-32 review of PC-C2b, 2026-12-05).
        (refuse! :r1-refused {:pick pick :detail :by-benefit-duplicate
                              :benefits (mapv :benefit bb)}))
      (refuse! :r1-refused {:pick pick :detail :by-benefit-absent
                            :status (:status r)}))))

(defn- by-benefit-order
  "The linked benefits in :by-benefit order, after by-benefit-figures has
  validated the result. The figures map is a hash map above eight entries
  and its key order is then not the link order, so entry order and the
  first equal-G class must not be read from it (claude-32 review)."
  [pick r]
  (by-benefit-figures pick r)
  (mapv :benefit (:by-benefit r)))

(defn- first-pick-benefit-entries
  "One scored entry per linked benefit of the record's FIRST pick -- the
  item the click would work on (Joe, 2026-12-04: \"focus on one benefit at a
  time\"; co-benefits are a bonus, recorded not scored; claude-27 PC-C2b
  design 1, claude-27's choice within the ruling). An entry keeps the
  cascade's menu id under :cascade-id (enactment, replay and digest identity
  are unchanged) and takes a distinct entry :id for the per-entry scoring
  and prediction classes; :digest stays the cascade's own. A first pick that
  is not linked keeps ONE entry with no benefit focus: it stays scored and
  retained, and admission keeps it unchoosable exactly as before."
  [rec r1-of]
  (let [p (:pick rec)]
    (if-not (and p (not= :no-pick p) (= :linked (:status (r1-of p))))
      [(assoc rec :cascade-id (:id rec) :entry-id (:id rec) :benefit nil)]
      (let [r (r1-of p)
            benefits (by-benefit-order p r)]
        (mapv (fn [b]
                ;; The entry id is the menu id while the first pick has one
                ;; benefit (records and members stay byte-identical to the
                ;; pre-PC-C2b shape); a suffix names the benefit only when
                ;; one cascade really splits.
                (let [entry-id (if (= 1 (count benefits))
                                 (:id rec)
                                 (keyword (str (name (:id rec)) "--for-"
                                              (if (keyword? b) (name b) (str b)))))]
                  (assoc rec :id entry-id :cascade-id (:id rec) :entry-id entry-id
                         :benefit b
                         :co-benefits (vec (remove #(= % b) (:benefits r))))))
              benefits)))))

(defn- r1-of-one-benefit
  "The r1-of handed to selection-g/score for ONE entry (claude-27 PC-C2b
  design 2): within an entry focused on b, every pick is read against b
  only. A pick linked to b answers :linked with b's own :by-benefit figure;
  a pick linked to other benefits answers :unlinked (the token is present
  deterministically, q = 1 -- a later chain pick that does not serve b does
  not count toward b) with :linked-to-other-benefits recording the
  co-benefits; :unlinked and :refused pass through unchanged. A linked
  result whose figure for b is missing refuses typed -- the combined :below
  is never read (design 4)."
  [r1-of benefit]
  (fn [pick]
    (let [r (r1-of pick)]
      (if (not= :linked (:status r))
        r
        (if (or (nil? benefit) (not (contains? (set (:benefits r)) benefit)))
          (-> r
              (assoc :status :unlinked :linked-to-other-benefits (vec (:benefits r)))
              (dissoc :below))
          (let [figure (get (by-benefit-figures pick r) benefit)]
            (-> (select-keys r [:log-hash :calibration :via :why])
                (assoc :status :linked :benefits [benefit] :below figure
                       :co-benefits (vec (remove #(= % benefit) (:benefits r)))))))))))

(defn- one-benefit-score
  "selection-g/score once per BENEFIT: one call receives one r1-of, so the
  per-benefit reading (Joe, 2026-12-04; claude-27 PC-C2b design 2) needs
  each benefit's own call with its own focused r1-of. Entries focused on
  the SAME benefit are scored in one call, so they share one belief over
  the union of their picks read against that benefit. An entry's G does not
  depend on which other entries share its call (pinned by
  an-entrys-g-does-not-depend-on-which-other-entries-share-its-call), so G
  values from different calls are compared directly; the grouping exists
  only so that entries of one benefit share prediction digests. Merges the per-benefit results into the shape
  select already consumes (:by-id, :fired and :fired-units keyed by entry
  id). The abstention is the stopping of the first benefit group's call
  (first entry in menu order): no task-selection pattern consumes a
  benefit-below token (selection-canonical-g/benefit-below-token), so the
  stopping figure reads no pick's benefit."
  [entries facts interps r1-of]
  (let [entry->candidate (fn [entry]
                           (cond-> {:id (:id entry) :patterns (:patterns entry)
                                    :pick (:pick entry)
                                    :relation-class (get-in entry [:relation :class])}
                             (:chain entry) (assoc :picks (get-in entry [:chain :picks])
                                                   :relation-classes (get-in entry [:chain :relation-classes]))))
        call (fn [group benefit]
               (selection-g/score (mapv entry->candidate group) facts interps
                                  (r1-of-one-benefit r1-of benefit)))
        picks-of (fn [e] (filterv #(and % (not= :no-pick %))
                                  (or (get-in e [:chain :picks]) [(:pick e)])))
        focused (filterv :benefit entries)
        ;; No benefit focus AND no picks: the entry predicts stopping on
        ;; whatever scale it is scored; it adds no pick to the belief.
        pickless (filterv #(and (nil? (:benefit %)) (empty? (picks-of %))) entries)
        nil-picked (filterv #(and (nil? (:benefit %)) (seq (picks-of %))) entries)
        benefits (vec (distinct (map :benefit focused)))
        benefit-groups (mapv (fn [b] (vec (filterv #(= b (:benefit %)) focused))) benefits)
        base-groups (if (seq nil-picked) (conj benefit-groups nil-picked) benefit-groups)
        calls (if (empty? base-groups)
                [(call (vec pickless) nil)]
                ;; The pickless entries are scored with the FIRST group so
                ;; their trajectory IS that call's stopping trajectory --
                ;; stopping-equivalence survives the per-benefit split.
                (let [groups (cons (vec (concat (first base-groups) pickless))
                                   (mapv vec (rest base-groups)))]
                  (mapv (fn [group] (call group (:benefit (first group)))) groups)))]
    {:by-id (into {} (mapcat :by-id) calls)
     :stopping (:stopping (first calls))
     :named-later-items (into {} (mapcat :named-later-items) calls)
     :fired (into {} (mapcat :fired) calls)
     :fired-units (into {} (mapcat :fired-units) calls)
     :refusal (some :refusal calls)}))

(defn select
  "Score every cascade and stopping; only a unique minimum strictly below
  abstention can select. Refusals retain the same evidence as successful selection.
  STATE is the carried outer-state (step 2b retires it); since step 2a nothing
  in the decision reads it -- the signature stays for the runtime's call."
  [makeup _state observation]
  (let [library-root (.getCanonicalPath
                      (io/file (or (:task-selection-library-root makeup)
                                   (configured-task-selection-library-root))))
        construction (menu/construct library-root makeup observation)
        menu (:cascades construction)
        r1-of (selection-r1-of makeup)
        partition (benefit-partition
                   (apply-c1-exclusions
                    (known-term-field observation) (:field observation)
                    (vec (:c1-exclusions observation)))
                   r1-of)
        field-facts (:field-facts observation)
        forbidden (or (:forbidden observation) #{})
        forbidden-evidence (vec (:forbidden-evidence observation))]
    (when-not (valid-forbidden-evidence? forbidden forbidden-evidence (:field observation))
      (refuse! :invalid-forbidden-evidence {:forbidden forbidden-evidence}))
    (when field-facts
      (observation/validate-field! (:enumerated field-facts)
                                   (mapv :target (:field observation))
                                   (:excluded field-facts))
      (when-not (= (set (keys (:admitted field-facts)))
                   (set (map :target (:field observation))))
        (refuse! :task-field-facts-mismatch {})))
    (let [observation (assoc observation :field (giraffe-ordered (:facts observation) (:field partition)))
          selection-context {:relation-class #(relation-class observation %)}
          variants (chain-variants menu (:facts observation) (:field observation) selection-context)
          menu (into menu variants)
          construction (cond-> construction
                         (contains? construction :enactment-modes)
                         (update :enactment-modes into (map (juxt :id :enactment-mode)) variants))]
    (when (empty? (:field partition))
      (refuse! :outer-score/no-admitted-tasks
               {:field-facts field-facts :outer-score/admitted []
                :outer-score/excluded (:excluded partition)
                :no-benefit-path (count (filter #(= :no-benefit-path (:reason %))
                                                (:excluded partition)))}))
    (when-not (seq menu) (refuse! :empty-cascade-menu {}))
    (let [candidates (mapv (fn [cascade]
                             (try
                               ;; Apply the cascade once, including any function
                               ;; steps. The canonical scorer receives that
                               ;; exact pick.
                               (let [candidate (selection-cascade/cascade-pick (:steps cascade)
                                                                        (:facts observation)
                                                                        (:field observation)
                                                                        selection-context)]
                                 (when (and field-facts candidate (not (number? (:reach candidate))))
                                   (refuse! :outer-score/reach-unavailable
                                            {:target (:target candidate) :field-facts field-facts}))
                                 candidate)
                               (catch clojure.lang.ExceptionInfo e
                                 (throw (ex-info (ex-message e)
                                                 (cond-> (assoc (ex-data e) :construction construction) field-facts (assoc :field-facts field-facts)) e))))) menu)
          traces (into {} (map (fn [cascade]
                                 [(:id cascade)
                                  (if (some #(and (map? %)
                                                  (or (contains? % :gate) (contains? % :order)))
                                            (:steps cascade))
                                    []
                                    (:trace (selection-cascade/apply-selection-cascade-traced
                                             (:steps cascade) (:facts observation)
                                             (:field observation) selection-context)))]) menu))
          library (:library construction)
          cascades (mapv #(cascade-record observation %1 %2) menu candidates)
          ;; G over cascades (Joe, 2026-11-13; Lean SelectionGOverCascades): each
          ;; cascade's G is the canonical cascade G of its patterns on its pick, the
          ;; same scorer the work run uses, and stopping is the empty policy on that
          ;; scale. (M-cascade-live-causal step 2a, Joe 2026-11-25 19:34: the
          ;; pick-only outer-score G is gone; there is one scorer.)
          ;; One scored entry per linked benefit of the entry's FIRST pick
          ;; (Joe, 2026-12-04: "focus on one benefit at a time"; co-benefits
          ;; are recorded, not scored). The scoring grain is the entry; the
          ;; record/evidence grain below stays the cascade, so enactment,
          ;; replay and the record's cascade vectors are unchanged
          ;; (claude-27 PC-C2b design 1 and 6).
          entries (into [] (mapcat #(first-pick-benefit-entries % r1-of)) cascades)
          facts-map (into {} (for [c cascades
                                   t (or (get-in c [:chain :picks]) [(:pick c)])
                                   :when (and t (not= :no-pick t))]
                               [t (value-of (:facts observation) t)]))
          canonical (one-benefit-score entries facts-map
                                        (merge selection-g/interpretations
                                               (:task-selection-interpretations makeup))
                                        r1-of)
          canonical-terms (fn [e] (let [t (get-in e [:certificate :g-terms])]
                                    {:risk (:risk t) :ambiguity (:ambiguity t)
                                     :novelty (:expected-information-gain t)}))
          canonical-g (fn [record e]
                        (if (= :scored (:status e))
                          (assoc record :terms (canonical-terms e)
                                 :G (:G-cascade e) :g-law :selection-cascade-grain-g)
                          (assoc record :G :inadmissible
                                 :g-law :selection-cascade-grain-g
                                 :canonical-refusal (or (:refusal e) (:refusal canonical)))))
          ;; Requirements Q11: a cascade predicts the shared scorer's
          ;; trajectory AND the posterior of the patterns it fires; the
          ;; novelty term of its G is information gain about exactly those
          ;; parameters. The trajectory is the shared prediction
          ;; (selection-shared-prediction): per-step beliefs from the
          ;; certificate, or a typed absence for a refused entry.
          entries (mapv (fn [entry]
                          (let [fired (get-in canonical [:fired (:id entry)] [])]
                            (-> (canonical-g entry (get-in canonical [:by-id (:id entry)]))
                                (assoc :fired-patterns fired)
                                (assoc :prediction
                                       {:trajectory (shared-prediction/prediction-summary
                                                     (get-in canonical [:by-id (:id entry)]))
                                        :parameters (selection-g/predicted-parameters
                                                     (map first (get-in canonical [:fired-units (:id entry)])))}))))
                         entries)
          ;; The record/evidence grain stays the cascade (design 6): each
          ;; cascade row reports its best entry -- the least G among its
          ;; scored entries, first on ties -- so :cascade-scores,
          ;; :cascade-picks and :cascade-pick-relations keep one row per
          ;; menu cascade and stay replay-unique by :cascade-digest
          ;; (claude-27 PC-C2b keying choice).
          entry-index (into {} (map (juxt :id identity)) entries)
          best-entry (fn [cascade-id]
                       ;; The least G among the cascade's scored entries,
                       ;; first in menu order on ties (the representative
                       ;; rule of the prediction classes).
                       (let [mine (filterv #(= cascade-id (:cascade-id %)) entries)
                             scored (filterv #(number? (:G %)) mine)]
                         (or (when (seq scored)
                               (first (filterv #(= (reduce min (mapv :G scored)) (:G %))
                                               scored)))
                             (first mine))))
          cascades (mapv (fn [c]
                           (let [e (best-entry (:id c))]
                             (merge c (select-keys e [:G :terms :g-law :canonical-refusal
                                                      :fired-patterns :prediction :benefit
                                                      :co-benefits :entry-id]))))
                         cascades)
          benefit-entries (mapv (fn [e]
                                  (let [t (get-in e [:prediction :trajectory])]
                                    (cond-> {:entry-id (:id e) :cascade-id (:cascade-id e)
                                             :benefit (:benefit e) :co-benefits (:co-benefits e)
                                             :G (:G e) :terms (:terms e)
                                             :prediction-digest (:trajectory-digest t)}
                                      ;; R14 step 1: every entry keeps q_pi(o),
                                      ;; or its typed absence, so F_pi is
                                      ;; computable when the ending is consumed.
                                      (:ending-prediction t)
                                      (assoc :ending-prediction (:ending-prediction t))
                                      (:ending-predictions t)
                                      (assoc :ending-predictions (:ending-predictions t))
                                      (not (:ending-prediction t))
                                      (assoc :ending-prediction-absent
                                             (or (:ending-prediction-absent t)
                                                 (select-keys t [:status :reason]))))))
                                entries)
          abstention (assoc (canonical-g {} (:stopping canonical))
                            :fired-patterns []
                            ;; Retained for the why renderer's altitude pin
                            ;; (the resource, not the outer-score model).
                            :altitude-source (selection-cascade/abstention-altitude)
                            :prediction {:trajectory (shared-prediction/prediction-summary
                                                      (:stopping canonical))
                                         :parameters {}})
          legacy-relations (mapv (fn [c] {:target (:pick c) :relation (get-in c [:relation :class])
                                         :relation-known? (when-not (= :no-pick (:pick c))
                                                            (known-relation? (get-in c [:relation :class])))}) cascades)
          ;; Admission by benefit (Joe 2026-11-27: "clear assurances that
          ;; work is linked to identified benefits"): a cascade whose pick --
          ;; or any pick of its chain -- item-r1 reports :unlinked is scored
          ;; and retained but never chosen (exactly as a :forbidden pick).
          ;; What selection read for each pick, from the UNWRAPPED r1-of
          ;; (admission and this receipt keep the per-pick result; only the
          ;; scorer reads the per-benefit figures).
          r1-map-full (into {} (map (fn [p] [p (select-keys (r1-of p) r1-result-keys)]))
                            (distinct (mapcat (fn [c]
                                                (remove #(or (nil? %) (= :no-pick %))
                                                        (or (get-in c [:chain :picks]) [(:pick c)])))
                                              cascades)))
          ;; The field receipt remains small. Notes are attached below only
          ;; for the chosen target; they are inert evidence, never score input.
          r1-map (into {} (map (fn [[pick r]] [pick (dissoc r :benefit-notes)]))
                       r1-map-full)
          unlinked? (fn [pick]
                      (and pick (not= :no-pick pick)
                           (= :unlinked (:status (get r1-map pick)))))
          cascades (mapv (fn [c]
                           (let [picks (or (get-in c [:chain :picks]) [(:pick c)])
                                 bad (first (filter unlinked? picks))]
                             (if bad
                               (assoc c :inadmissible-reason
                                      {:kind :no-benefit-path
                                       :why (:why (get r1-map bad))})
                               c)))
                         cascades)
          unlinked-picks (vec (distinct
                               (for [c cascades
                                     p (or (get-in c [:chain :picks]) [(:pick c)])
                                     :when (unlinked? p)]
                                 {:pick p :why (:why (get r1-map p))})))
          scores (mapv :G cascades)
          evidence (cond-> {:outer-score/admitted (mapv :target (:field partition))
                    :outer-score/excluded (:excluded partition)
                    :knowledge-producer-requests (:requests partition)
                    :library library :construction construction :cascades cascades :abstention abstention
                    :named-later-items (:named-later-items canonical)
                    :forbidden forbidden-evidence
                    :cascade-scores scores :cascade-picks (mapv :pick cascades)
                    :cascade-pick-relations legacy-relations
                    ;; SelectionR1 (E4): what selection read for each pick, so
                    ;; it shows at [:after :selection-world] in the stepper.
                    :r1 r1-map
                    :unlinked-picks unlinked-picks
                    ;; Per-benefit scoring detail (entry grain) for review;
                    ;; the cascade rows above stay the record grain.
                    :benefit-entries benefit-entries}
                     field-facts (assoc :field-facts field-facts
                                        :giraffe/pass-sha256 (:giraffe/pass-sha256 observation)
                                        :default-reach-ignored (:default-reach-ignored observation)))
          finite? #(and (number? %) (Double/isFinite (double %)))]
      (when-let [bad (first (keep-indexed (fn [i g] (when-not (finite? g) {:index i :score g})) scores))]
        (refuse! :cascade-score-inadmissible (merge evidence bad)))
      (when-not (finite? (:G abstention))
        (refuse! :abstention-score-inadmissible evidence))
      (let [;; Classes are ENTRY-grain (claude-27 PC-C2b design 3): two
            ;; entries of one cascade whose benefits read the same figure
            ;; predict the same thing and share one class -- that is
            ;; grouping, not a tie. The class row names the benefit(s) of
            ;; its members (design 5): a vector when one class holds
            ;; several entries of the same cascade with equal predictions.
            raw-classes (shared-prediction/canonical-prediction-classes
                         entries (:by-id canonical) g-units parameters-digest)
            by-id entry-index
            all-classes (mapv (fn [c]
                                (let [member-benefits (vec (distinct
                                                            (keep (fn [m] (:benefit (by-id m)))
                                                                  (:members c))))]
                                  (merge (select-keys (by-id (:representative c))
                                                      [:pick :G :terms :prediction :relation-basis
                                                       :co-benefits])
                                         (-> c
                                             (assoc :prediction-digest (:shared-prediction-digest c))
                                             (assoc :benefit member-benefits)
                                             (dissoc :shared-prediction-digest)))))
                              raw-classes)
            stop-digest (get-in abstention [:prediction :trajectory :trajectory-digest])
            stopping (filterv #(= stop-digest (:prediction-digest %)) all-classes)
            classes (filterv #(not= stop-digest (:prediction-digest %)) all-classes)
            class-of (into {} (for [c all-classes member (:members c)] [member (:id c)]))
            ;; Construction cascades are menu-grain; members are entry ids.
            menu-entry-of (into {} (map (juxt :id :entry-id)) cascades)
            evidence (-> evidence
                         (assoc :classes classes
                                :stopping-equivalent
                                (mapv (fn [c]
                                        {:class (:id c) :members (:members c) :pick (:pick c)
                                         :g-units (:g-units c) :reason :predicts-stopping}) stopping)
                                :previous (or (:previous-selection observation)
                                              {:status :absent :reason :previous-selection-not-supplied})
                                :representative-rule :first-in-menu-order-within-one-prediction-class)
                         (assoc-in [:construction :policy-count] (count classes))
                         (update-in [:construction :cascades]
                                    #(mapv (fn [c] (assoc c :class (class-of (get menu-entry-of (:id c))))) %)))
            evidence (assoc evidence :choice-input-digest (choice-input-digest evidence (:focus observation)))
            ;; Never choose a forbidden or benefit-unlinked representative.
            ;; Every arrangement remains scored and retained; refusal cannot
            ;; disappear through grouping. A class is benefit-admissible only
            ;; when every member cascade is.
            menu-by-id (into {} (map (juxt :id identity)) cascades)
            admissible (filterv (fn [class]
                                  (and (not (contains? forbidden (:pick class)))
                                       (every? #(not (:inadmissible-reason
                                                      (get menu-by-id (:cascade-id (by-id %)))))
                                               (:members class))))
                                classes)
            _ (when (and (seq classes) (empty? admissible))
                (if (seq unlinked-picks)
                  (refuse! :no-benefit-linked-pick
                           {:unlinked-picks unlinked-picks
                            :forbidden forbidden-evidence
                            :selection-evidence evidence})
                  (refuse! :no-admissible-pick
                           {:cascades (mapv :id cascades) :forbidden forbidden-evidence
                            :selection-evidence evidence})))
            minimum (when (seq admissible) (reduce min (map :G admissible)))
            tied (filterv #(= minimum (:G %)) admissible)
            ;; Classes at the minimum that are all entries of ONE menu cascade
            ;; on ONE pick differ only in the benefit the pick is read against:
            ;; the same work would be done either way, so there is no choice of
            ;; action left open and it is not a tie. The first in menu order
            ;; (the pick's benefit-link order) is taken and the others are
            ;; recorded (claude-27 choice, 2026-12-05, not ruled by Joe; seen on
            ;; the live field: serves-a-way on T-arxana-direct-reads, B12 and
            ;; R-K7, G equal).
            one-action? (and (< 1 (count tied))
                             (= 1 (count (distinct
                                          (map (fn [c] [(:cascade-id (by-id (:representative c)))
                                                        (:pick c)])
                                               tied)))))
            equal-benefit-classes (when one-action? tied)
            tied (if one-action? [(first tied)] tied)
            prospective (when (= 1 (count tied)) (first tied))
            prospective (when (and prospective (< (:G prospective) (:G abstention))) prospective)
            why (selection-why all-classes cascades abstention traces (:facts observation)
                               (if prospective {:status :chosen} {:status :abstained})
                               (:id prospective) entry-index)
            argument (argument-frame {:why why :cascades cascades
                                      :relations legacy-relations
                                      :library-root library-root})
            evidence (assoc evidence :why why :argument argument)]
        ;; Stopping is the other side of every comparison (Joe, 2026-11-13, on a
        ;; field holding only ladder 10: \"the choice is between doing 10 and
        ;; stopping, and stopping should be worse at this stage\"). One class
        ;; is chosen when its G is strictly below the stopping G (Lean Q2
        ;; comparisonFloor 1, Q11); only a menu whose every policy predicts
        ;; stopping abstains here.
        (if (empty? classes)
          (assoc evidence
                 :outcome {:status :abstained :case :all-policies-predict-stopping}
                 :selection nil :prediction (:prediction abstention))
          (do
        (when (< 1 (count tied))
          (refuse! :tie-at-minimum {:classes (mapv :id tied) :G minimum
                                   :cascades (mapv :representative tied)
                                   :tied-cascades (mapv :representative tied)
                                   :selection-evidence evidence}))
        (let [chosen-class (first tied)
              named-benefit (let [bs (:benefit chosen-class)]
                              (if (= 1 (count bs)) (first bs) bs))
              chosen-cascade-id (:cascade-id (entry-index (:representative chosen-class)))
              index (first (keep-indexed #(when (= chosen-cascade-id (:id %2)) %1) cascades))
              chosen (nth cascades index) picked (nth candidates index)]
          (when-not (< minimum (:G abstention))
            (refuse! :pick-not-below-abstention {:cascade (:id chosen) :G minimum
                                               :abstention-G (:G abstention)
                                               :selection-evidence evidence}))
          (let [chosen-target (:target picked)
                chosen-notes (get-in r1-map-full [chosen-target :benefit-notes])
                result (cond-> (assoc evidence :outcome {:status :chosen} :chosen-class (:id chosen-class) :cascade-index index :cascade-id (:id chosen) :cascade-digest (:digest chosen)
                             :selection (when picked {:candidates (:field observation) :selected picked
                                                      :benefit named-benefit})
                             :benefit named-benefit
                             :prediction (:prediction chosen))
                         (some? chosen-notes)
                         (assoc-in [:r1 chosen-target :benefit-notes] chosen-notes)
                         equal-benefit-classes
                         (assoc :equal-G-benefit-classes
                                {:rule :one-cascade-one-pick-first-benefit-in-link-order
                                 :G minimum
                                 :classes (mapv #(select-keys % [:id :benefit])
                                                equal-benefit-classes)}))
                result (attach-enactment-pin result chosen-class construction)]
            (assert (and (= (:cascade-scores result) (mapv :G (:cascades result)))
                         (= (:cascade-picks result) (mapv :pick (:cascades result)))
                         (= (:cascade-pick-relations result) legacy-relations)
                         (= (:prediction result) (:prediction (nth (:cascades result) index)))))
            result)))))))))
