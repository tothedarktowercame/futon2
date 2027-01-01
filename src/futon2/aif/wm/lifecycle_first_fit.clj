(ns futon2.aif.wm.lifecycle-first-fit
  "LifecycleFirstFit and LifecyclePatternInput.FittedPattern. The square
   omits spoiledBy and inEffect, which eligibility and writing never read.
   The caller supplies the text, the fit and the independent judgment."
  (:require [clojure.set :as set]
            [futon2.aif.wm.lifecycle-first-step :as step])
  (:import [java.nio.charset StandardCharsets]))

(defn filled?
  "LifecycleHoleContext.Filled. A row that is set aside is not filled,
   whatever its typing says."
  [row]
  (and (= :in-scope (:scope row))
       (= :filled (get-in row [:hole :typing :kind]))))

(defn credit
  "LifecyclePlanBoundary.supports, creditRule and creditedRows. Start
   with no credits. A need must name a listed, settled row. Only a
   nonempty held goal can settle a row independently of its fill."
  [{:keys [stated rows want-of]}]
  (let [id #(get-in % [:hole :id])
        goal #(get want-of (id %) #{})
        filled (filterv filled? rows)]
    (loop [credited #{}]
      (let [held (reduce set/union stated (map goal credited))
            settled (into credited
                          (filter #(and (seq (goal %)) (set/subset? (goal %) held)))
                          rows)
            met (set (map id settled))
            next-credit (into credited (filter #(every? met (:needs %))) filled)]
        (if (= credited next-credit)
          {:credited credited :settled settled :met met :held held}
          (recur next-credit))))))

(defn facts
  "LifecycleFirstFit.facts. Stated facts and the goals of credited rows."
  [mission]
  (:held (credit mission)))

(defn- edn-fact? [x]
  (cond
    (record? x) false
    (map? x) (and (every? edn-fact? (keys x)) (every? edn-fact? (vals x)))
    (or (vector? x) (list? x) (set? x)) (every? edn-fact? x)
    :else (or (nil? x) (boolean? x) (number? x) (string? x) (char? x)
              (keyword? x) (symbol? x) (uuid? x) (inst? x))))

(defn- field-errors
  "Return paths to absent, unexpected or ill-typed fields."
  [path data predicates]
  (if-not (map? data)
    #{path}
    (let [fields (set/union (set (keys predicates)) (set (keys data)))]
      (into #{} (for [k fields
                      :when (not (and (contains? data k) (contains? predicates k)
                                      ((predicates k) (get data k))))]
                  (conj path k))))))

(defn- pin? [x]
  (empty? (field-errors [] x {:path string? :sha256 string?})))

(defn- reading-errors [reading]
  ;; The live hand-down uses a publication reference as its receipt.
  (field-errors [:reading] reading
                {:source pin? :content-sha256 string?
                 :receipt #(or (string? %) (pin? %))}))

(defn- fact-set? [x]
  (and (set? x) (every? edn-fact? x)))

(defn- citation-errors [square cite]
  (let [inputs (set/union (:if square) (:however square) (:because square))
        supplied (set (keys cite))
        offset? #(and (integer? %) (not (neg? %)))]
    (into (set (map #(vector :cite %) (set/union (set/difference inputs supplied)
                                                  (set/difference supplied inputs))))
          (mapcat (fn [[fact span]]
                    (field-errors [:cite fact] span {:start-byte offset? :end-byte offset?})))
          cite)))

(defn- fit-errors
  "The fitted pattern has exactly the input facts as citation keys.
   Empty and out-of-range spans are well-formed but fail Cited."
  [{:keys [reading square cite joint] :as fit}]
  (let [fields (field-errors [] fit
                             {:pattern #(and (vector? %) (= 2 (count %)) (every? string? %))
                              :reading map? :row-id string? :square map? :cite map?
                              :statement string? :fitter string? :judge string?
                              :verdict #{:fits :does-not :could-not-say} :joint map?})
        corners (when (map? square)
                  (field-errors [:square] square
                                {:if fact-set? :however fact-set? :because fact-set? :then fact-set?}))]
    (set/union fields corners
               (when (map? reading) (reading-errors reading))
               (when (map? joint)
                 (field-errors [:joint] joint {:tension boolean? :ground boolean? :result boolean?}))
               (when (and (map? square) (empty? corners) (map? cite))
                 (citation-errors square cite)))))

(defn verdict-errors
  "Check the agreed typing verdict and its fitted entry. Empty means
   well-formed, independently of whether that entry is eligible."
  [verdict]
  (if (and (vector? verdict) (= 2 (count verdict)) (= :typing (first verdict)))
    (let [{:keys [fit] :as data} (second verdict)]
      (into (field-errors [] data {:text string? :fit map? :verdict #{:adequate :inadequate}
                                   :receipt string?})
            (when (map? fit) (map #(into [:fit] %) (fit-errors fit)))))
    #{[:typing]}))

(defn question
  "LifecycleFirstFit.question. The content hash identifies the reading."
  [{:keys [row-id pattern reading]}]
  [row-id pattern (:content-sha256 reading)])

(defn asked
  "LifecycleFirstFit.asked on a typing breadcrumb."
  [{:keys [before observation]}]
  [(:id before) (:pattern observation) (get-in observation [:evidence :artifact-revision])])

(defn open-question?
  "LifecycleFirstFit.openQuestion and latest. Only the newest matching
   judgment matters. The trail here is the list of typing breadcrumbs."
  [fit trail]
  (let [key (question fit)
        latest (some #(when (= key (asked %)) %) (reverse trail))]
    (not= :inadequate (get-in latest [:observation :verdict]))))

(defn- cited-row-conditions [want-of held row]
  (cond-> #{}
    (filled? row) (conj :unfilled)
    (not= :in-scope (:scope row)) (conj :in-scope)
    (set/subset? (get want-of (get-in row [:hole :id]) #{}) held) (conj :goal-outstanding)))

(defn- row-check
  [{:keys [rows]} row-id]
  (let [matching (filter #(= row-id (get-in % [:hole :id])) rows)
        row (first matching)
        typing (get-in row [:hole :typing :kind])]
    (if-not row
      {:failed #{:listed}}
      {:row row
       :failed (cond-> #{}
                 (not-every? #(= row %) matching) (conj :unique)
                 (not= :untyped typing) (conj :untyped)
                 (not (step/can-work? rows row)) (conj :work))})))

(defn row-conditions
  "EligibleIndex.listed, unique, untyped and work, plus the row conditions
   of CitedFit. Work includes the non-operator resolver condition.
   These checks require no seat or catalogue entry."
  [mission row-id]
  (let [{:keys [row] :as result} (row-check mission row-id)]
    (if row
      (update result :failed set/union (cited-row-conditions (:want-of mission) (facts mission) row))
      result)))

(defn cited-conditions
  "Cited, CitedFit and JointFit. Check spans in bytes, not characters.
   Typing adds EligibleIndex conditions. A split can cite a typed parent."
  [mission held text row {:keys [reading cite fitter judge verdict square joint row-id]}]
  (let [length (alength (.getBytes ^String text StandardCharsets/UTF_8))]
    (cond-> (if row (cited-row-conditions (:want-of mission) held row) #{})
      (and row (not= row-id (get-in row [:hole :id]))) (conj :row-id)
      (and row (not= (:content-sha256 reading)
                     (get-in row [:hole :place :reading :content-sha256]))) (conj :reading)
      (not-every? (fn [{:keys [start-byte end-byte]}]
                    (and (< start-byte end-byte) (<= end-byte length))) (vals cite)) (conj :citation)
      (= "" fitter) (conj :fitter)
      (= "" judge) (conj :judge)
      (= judge fitter) (conj :independent)
      (not= :fits verdict) (conj :fits)
      (empty? (:however square)) (conj :however)
      (not (:tension joint)) (conj :tension)
      (not (:ground joint)) (conj :ground)
      (not (:result joint)) (conj :result))))

(defn distinct-goals?
  "LifecycleFirstFit.DistinctGoals. Equal copies of a row count once.
   Different in-scope rows must have different goals, even if they share
   a hole id. A missing goal denotes the empty set."
  [{:keys [rows want-of]}]
  (let [in-scope (distinct (filter #(= :in-scope (:scope %)) rows))
        goals (map #(get want-of (get-in % [:hole :id]) #{}) in-scope)]
    (= (count in-scope) (count (set goals)))))

(defn- distinct-then?
  "EligibleIndex.distinct compares THEN only with other in-scope holes."
  [{:keys [rows want-of]} row-id then]
  (not-any? (fn [row]
              (let [id (get-in row [:hole :id])]
                (and (= :in-scope (:scope row)) (not= id row-id)
                     (= then (get want-of id #{})))))
            rows))

(defn- check-entry [mission text trail fit]
  (let [held (facts mission)
        then (get-in fit [:square :then])
        {:keys [row failed] :as result} (row-check mission (:row-id fit))]
    (assoc result :failed
           (cond-> (set/union failed (cited-conditions mission held text row fit))
             (set/subset? then held) (conj :outstanding)
             (not (distinct-then? mission (:row-id fit) then)) (conj :distinct)
             (not (open-question? fit trail)) (conj :fresh)))))

(defn eligibility
  "LifecycleFirstFit.EligibleIndex and transfer for the entry at one index.
   An empty :failed set identifies an eligible row. Malformed input instead
   returns :error and :fields, never eligibility conditions."
  [mission text trail fit]
  (let [errors (cond-> (fit-errors fit) (not (string? text)) (conj [:text]))]
    (if (seq errors)
      {:error :malformed-entry :fields errors}
      (check-entry mission text trail fit))))

(defn no-eligible?
  "LifecycleFirstFit.NoEligibleIndex. A malformed entry is an error with
   its catalogue index, not evidence that no pattern fits."
  [mission text trail catalogue]
  (let [results (mapv #(eligibility mission text trail %) catalogue)]
    (if-let [index (first (keep-indexed #(when (:error %2) %1) results))]
      (assoc (results index) :index index)
      (every? (comp seq :failed) results))))

(defn proposal
  "LifecycleFirstFit.proposal. The judging seat supplies the receipt."
  [{:keys [pattern reading row-id statement fitter judge]} verdict receipt]
  {:proposal statement :verdict verdict :pattern pattern
   :evidence {:hole-id row-id :instrument (:instrument step/provisional)
              :value (if (= :adequate verdict) :passing-witness :recorded-mismatch)
              :cost :low :artifact-revision (:content-sha256 reading)
              :author fitter :judge judge :evidence [:external-judgment receipt]}})

(defn- replace-row [row breadcrumb other]
  (if (= (get-in row [:hole :id]) (get-in other [:hole :id]))
    (assoc row :hole (:after breadcrumb))
    other))

(defn write
  "LifecycleFirstFit.write, keepsGoals, entryFor, breadcrumb and replaceRow. The fixed
   prior, reliability and threshold make LifecycleFirstStep.entry agree with
   entryFor on either verdict. An ineligible entry writes no breadcrumb."
  [mission trail verdict]
  (let [errors (verdict-errors verdict)]
    (if (seq errors)
      {:error :malformed-verdict :fields errors}
      (let [{:keys [text fit verdict receipt]} (second verdict)
            {:keys [row failed]} (check-entry mission text trail fit)]
        (if (seq failed)
          {:mission mission :failed failed :breadcrumbs []}
          (let [breadcrumb (step/entry (:hole row) (proposal fit verdict receipt))]
            {:mission (if (= :adequate verdict)
                        (-> mission
                            (update :rows #(mapv (partial replace-row row breadcrumb) %))
                            (assoc-in [:want-of (:row-id fit)] (get-in fit [:square :then])))
                        mission)
             :breadcrumbs [breadcrumb]}))))))
