(ns futon2.aif.wm.lifecycle-first-fit
  "LifecycleFirstFit and LifecyclePatternInput.FittedPattern. The square
   omits spoiledBy and inEffect, which eligibility and writing never read.
   The caller supplies the text, the fit and the independent judgment."
  (:require [clojure.set :as set]
            [futon2.aif.wm.lifecycle-first-step :as step]))

(defn filled?
  "LifecycleHoleContext.Filled. A row that is set aside is not filled,
   whatever its typing says."
  [row]
  (and (= :in-scope (:scope row))
       (= :filled (get-in row [:hole :typing :kind]))))

(defn- row-id
  "LifecycleHole.HoleId of a row."
  [row]
  (get-in row [:hole :id]))

(defn- goal-of
  "LifecycleFirstFit: the mission's wantOf at the row's hole id; a missing
   goal is the empty set."
  [want-of row]
  (get want-of (row-id row) #{}))

(defn- every-contained?
  "True when s contains each element of xs, in xs's seq order."
  [xs s]
  (let [pending (seq xs)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) true
        (contains? s (first pending)) (recur (next pending))
        :else false))))

(defn- subset-of?
  "clojure.set/subset? written as a count check and a membership scan."
  [xs s]
  (and (<= (count xs) (count s)) (every-contained? xs s)))

(defn- held-facts
  "LifecycleHoleContext.contextOf: stated facts and the goals of credited rows."
  [stated want-of credited]
  (let [pending (seq credited)]
    ^{:decreases (count pending)}
    (loop [pending pending held stated]
      (if (nil? pending)
        held
        (recur (next pending) (set/union held (goal-of want-of (first pending))))))))

(defn- settled-rows
  "LifecyclePlanBoundary.supports: credited rows and rows whose nonempty
   goal is held."
  [credited rows want-of held]
  (let [pending (seq rows)]
    ^{:decreases (count pending)}
    (loop [pending pending settled credited]
      (if (nil? pending)
        settled
        (let [row (first pending)
              goal (goal-of want-of row)]
          (recur (next pending)
                 (if (and (seq goal) (subset-of? goal held)) (conj settled row) settled)))))))

(defn- needs-met?
  "LifecyclePlanBoundary.creditRule: each need is a true lookup in met."
  [met row]
  (let [pending (seq (:needs row))]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) true
        (get met (first pending)) (recur (next pending))
        :else false))))

(defn- credit-step
  "LifecyclePlanBoundary.creditRule: add each filled row whose needs are met."
  [credited filled met]
  (let [pending (seq filled)]
    ^{:decreases (count pending)}
    (loop [pending pending result credited]
      (if (nil? pending)
        result
        (recur (next pending)
               (if (needs-met? met (first pending)) (conj result (first pending)) result))))))

(defn credit
  "LifecyclePlanBoundary.supports, creditRule and creditedRows. Start
   with no credits. A need must name a listed, settled row. Only a
   nonempty held goal can settle a row independently of its fill.
   Credited rows are filled rows, so the count of rows not yet credited
   falls at each step that changes the credit."
  [{:keys [stated rows want-of]}]
  (let [filled (filterv filled? rows)
        credited #{}]
    ^{:decreases (-' (count filled) (count credited))}
    (loop [credited credited]
      (let [held (held-facts stated want-of credited)
            settled (settled-rows credited rows want-of held)
            met (set (mapv row-id settled))
            next-credit (credit-step credited filled met)]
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
  "LifecyclePatternInput.FittedPattern, as data: return paths to absent,
   unexpected or ill-typed fields."
  [path data predicates]
  (if-not (map? data)
    #{path}
    (let [pending (seq (set/union (set (keys predicates)) (set (keys data))))]
      ^{:decreases (count pending)}
      (loop [pending pending errors #{}]
        (if (nil? pending)
          errors
          (let [k (first pending)
                typed (and (contains? data k) (contains? predicates k)
                           ((get predicates k) (get data k)))]
            (recur (next pending) (if typed errors (conj errors (conj path k))))))))))

(defn- pin? [x]
  (empty? (field-errors [] x {:path string? :sha256 string?})))

(defn- receipt?
  "A reading receipt: a string or a publication reference."
  [x]
  (or (string? x) (pin? x)))

(defn- reading-errors [reading]
  ;; The live hand-down uses a publication reference as its receipt.
  (field-errors [:reading] reading
                {:source pin? :content-sha256 string?
                 :receipt receipt?}))

(defn- fact-set? [x]
  (and (set? x) (every? edn-fact? x)))

(defn- offset?
  "A UTF-8 byte offset: a nonnegative integer."
  [x]
  (and (integer? x) (not (neg? x))))

(defn- cite-path
  "The error path of a fact with no citation or no input."
  [fact]
  (vector :cite fact))

(defn- citation-errors
  "LifecycleFirstFit.Cited, as data: the citation keys are the input facts
   and each span has two byte offsets."
  [square cite]
  (let [inputs (set/union (:if square) (:however square) (:because square))
        supplied (set (keys cite))
        unmatched (set (mapv cite-path (set/union (set/difference inputs supplied)
                                                   (set/difference supplied inputs))))
        pending (seq cite)]
    ^{:decreases (count pending)}
    (loop [pending pending errors unmatched]
      (if (nil? pending)
        errors
        (let [entry (first pending)]
          (recur (next pending)
                 (into errors (field-errors [:cite (key entry)] (val entry)
                                            {:start-byte offset? :end-byte offset?}))))))))

(defn- pattern-name?
  "A pattern name: a vector of two strings."
  [x]
  (and (vector? x) (= 2 (count x)) (every? string? x)))

(defn- fit-verdict?
  "The fitter's verdict on a pattern."
  [x]
  (contains? #{:fits :does-not :could-not-say} x))

(defn- fit-errors
  "LifecyclePatternInput.FittedPattern. The fitted pattern has exactly the input facts as citation keys.
   Empty and out-of-range spans are well-formed but fail Cited."
  [{:keys [reading square cite joint] :as fit}]
  (let [fields (field-errors [] fit
                             {:pattern pattern-name?
                              :reading map? :row-id string? :square map? :cite map?
                              :statement string? :fitter string? :judge string?
                              :verdict fit-verdict? :joint map?})
        corners (when (map? square)
                  (field-errors [:square] square
                                {:if fact-set? :however fact-set? :because fact-set? :then fact-set?}))]
    (set/union fields corners
               (when (map? reading) (reading-errors reading))
               (when (map? joint)
                 (field-errors [:joint] joint {:tension boolean? :ground boolean? :result boolean?}))
               (when (and (map? square) (empty? corners) (map? cite))
                 (citation-errors square cite)))))

(defn- fit-path
  "An error path inside the fitted entry."
  [path]
  (into [:fit] path))

(defn verdict-errors
  "LifecycleFirstFit.write, its agreed verdict, as data. Check the agreed typing verdict and its fitted entry. Empty means
   well-formed, independently of whether that entry is eligible."
  [verdict]
  (if (and (vector? verdict) (= 2 (count verdict)) (= :typing (first verdict)))
    (let [{:keys [fit] :as data} (second verdict)]
      (into (field-errors [] data {:text string? :fit map? :verdict #{:adequate :inadequate}
                                   :receipt string?})
            (when (map? fit) (mapv fit-path (fit-errors fit)))))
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
  (let [subject (question fit)
        pending (seq (reverse trail))
        latest ^{:decreases (count pending)}
        (loop [pending pending]
          (cond
            (nil? pending) nil
            (= subject (asked (first pending))) (first pending)
            :else (recur (next pending))))]
    (not= :inadequate (get-in latest [:observation :verdict]))))

(defn- cited-row-conditions
  "LifecycleFirstFit.CitedFit, its row conditions."
  [want-of held row]
  (cond-> #{}
    (filled? row) (conj :unfilled)
    (not= :in-scope (:scope row)) (conj :in-scope)
    (subset-of? (goal-of want-of row) held) (conj :goal-outstanding)))

(defn- rows-with-id
  "EligibleIndex.listed: the rows whose hole id is id, in order."
  [rows id]
  (let [pending (seq rows)]
    ^{:decreases (count pending)}
    (loop [pending pending matching []]
      (if (nil? pending)
        matching
        (recur (next pending)
               (if (= id (row-id (first pending))) (conj matching (first pending)) matching))))))

(defn- all-equal?
  "EligibleIndex.unique: every matching row equals row."
  [row matching]
  (let [pending (seq matching)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) true
        (= row (first pending)) (recur (next pending))
        :else false))))

(defn- row-check
  "EligibleIndex.listed, unique, untyped and work."
  [{:keys [rows]} id]
  (let [matching (rows-with-id rows id)
        row (first matching)
        typing (get-in row [:hole :typing :kind])]
    (if-not row
      {:failed #{:listed}}
      {:row row
       :failed (cond-> #{}
                 (not (all-equal? row matching)) (conj :unique)
                 (not= :untyped typing) (conj :untyped)
                 (not (step/can-work? rows row)) (conj :work))})))

(defn row-conditions
  "EligibleIndex.listed, unique, untyped and work, plus the row conditions
   of CitedFit. Work includes the non-operator resolver condition.
   These checks require no seat or catalogue entry."
  [mission row-id]
  (let [{:keys [row] :as result} (row-check mission row-id)]
    (if row
      (assoc result :failed (set/union (get result :failed)
                                       (cited-row-conditions (:want-of mission) (facts mission) row)))
      result)))

(defn- utf8-width
  "Bytes of one code point, or of one unpaired surrogate, in Java's UTF-8
   encoding. An unpaired surrogate is encoded as one replacement byte."
  [point]
  (cond
    (< point 0x80) 1
    (< point 0x800) 2
    (<= 0xD800 point 0xDFFF) 1
    (< point 0x10000) 3
    :else 4))

(defn- utf8-length
  "LifecycleFirstFit.Cited: the length of text in UTF-8 bytes, as
   (.getBytes text UTF_8) counts it. Each step adds at most 4 to a total
   at most 4 times the length of a String, so the sum stays in Long."
  [^String text]
  (let [size (.length text)
        i 0]
    ^{:decreases (-' size i)}
    (loop [i i total 0]
      (if (>= i size)
        total
        (let [point (.codePointAt text (int i))]
          (recur (if (>= point 0x10000) (+ i 2) (inc i))
                 (+ total (utf8-width point))))))))

(defn- span-within?
  "LifecycleFirstFit.Cited: the span is nonempty and ends within length."
  [{:keys [start-byte end-byte]} length]
  (and (< start-byte end-byte) (<= end-byte length)))

(defn- spans-within?
  "LifecycleFirstFit.Cited: each span is nonempty and ends within length."
  [spans length]
  (let [pending (seq spans)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) true
        (span-within? (first pending) length) (recur (next pending))
        :else false))))

(defn cited-conditions
  "Cited, CitedFit and JointFit. Check spans in bytes, not characters.
   Typing adds EligibleIndex conditions. A split can cite a typed parent."
  [mission held text row {:keys [reading cite fitter judge verdict square joint row-id]}]
  (let [length (utf8-length text)]
    (cond-> (if row (cited-row-conditions (:want-of mission) held row) #{})
      (and row (not= row-id (get-in row [:hole :id]))) (conj :row-id)
      (and row (not= (:content-sha256 reading)
                     (get-in row [:hole :place :reading :content-sha256]))) (conj :reading)
      (not (spans-within? (vals cite) length)) (conj :citation)
      (= "" fitter) (conj :fitter)
      (= "" judge) (conj :judge)
      (= judge fitter) (conj :independent)
      (not= :fits verdict) (conj :fits)
      (empty? (:however square)) (conj :however)
      (not (:tension joint)) (conj :tension)
      (not (:ground joint)) (conj :ground)
      (not (:result joint)) (conj :result))))

(defn- seen?
  "Whether x equals an element of the vector seen."
  [seen x]
  (let [i 0]
    ^{:decreases (-' (count seen) i)}
    (loop [i i]
      (cond
        (>= i (count seen)) false
        (= x (get seen i)) true
        :else (recur (inc i))))))

(defn- distinct-in-scope
  "LifecycleFirstFit.DistinctGoals: the in-scope rows, equal copies once,
   in first-seen order."
  [rows]
  (let [pending (seq rows)]
    ^{:decreases (count pending)}
    (loop [pending pending result []]
      (if (nil? pending)
        result
        (let [row (first pending)]
          (recur (next pending)
                 (if (and (= :in-scope (:scope row)) (not (seen? result row)))
                   (conj result row)
                   result)))))))

(defn- distinct-goals
  "LifecycleFirstFit.DistinctGoals: the goals of rows, equal goals once."
  [want-of rows]
  (let [pending (seq rows)]
    ^{:decreases (count pending)}
    (loop [pending pending result []]
      (if (nil? pending)
        result
        (let [goal (goal-of want-of (first pending))]
          (recur (next pending) (if (seen? result goal) result (conj result goal))))))))

(defn distinct-goals?
  "LifecycleFirstFit.DistinctGoals. Equal copies of a row count once.
   Different in-scope rows must have different goals, even if they share
   a hole id. A missing goal denotes the empty set."
  [{:keys [rows want-of]}]
  (let [in-scope (distinct-in-scope rows)
        goals (distinct-goals want-of in-scope)]
    (= (count in-scope) (count goals))))

(defn- distinct-then?
  "EligibleIndex.distinct compares THEN only with other in-scope holes."
  [{:keys [rows want-of]} id then]
  (let [pending (seq rows)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) true
        (let [row (first pending)]
          (and (= :in-scope (:scope row)) (not= (row-id row) id)
               (= then (goal-of want-of row)))) false
        :else (recur (next pending))))))

(defn- check-entry
  "LifecycleFirstFit.EligibleIndex at one entry."
  [mission text trail fit]
  (let [held (facts mission)
        then (get-in fit [:square :then])
        {:keys [row failed] :as result} (row-check mission (:row-id fit))]
    (assoc result :failed
           (cond-> (set/union failed (cited-conditions mission held text row fit))
             (subset-of? then held) (conj :outstanding)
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

(defn- all-eligibility
  "LifecycleFirstFit.EligibleIndex at each catalogue entry, in order."
  [mission text trail catalogue]
  (let [pending (seq catalogue)]
    ^{:decreases (count pending)}
    (loop [pending pending results []]
      (if (nil? pending)
        results
        (recur (next pending) (conj results (eligibility mission text trail (first pending))))))))

(defn- first-error-index
  "The first index of a malformed entry, or nil."
  [results]
  (let [i 0]
    ^{:decreases (-' (count results) i)}
    (loop [i i]
      (cond
        (>= i (count results)) nil
        (:error (get results i)) i
        :else (recur (inc i))))))

(defn- some-failed?
  "LifecycleFirstFit.NoEligibleIndex: the entry fails a condition."
  [result]
  (boolean (seq (:failed result))))

(defn no-eligible?
  "LifecycleFirstFit.NoEligibleIndex. A malformed entry is an error with
   its catalogue index, not evidence that no pattern fits."
  [mission text trail catalogue]
  (let [results (all-eligibility mission text trail catalogue)
        index (first-error-index results)]
    (if index
      (assoc (get results index) :index index)
      (every? some-failed? results))))

(defn proposal
  "LifecycleFirstFit.proposal. The judging seat supplies the receipt."
  [{:keys [pattern reading row-id statement fitter judge]} verdict receipt]
  {:proposal statement :verdict verdict :pattern pattern
   :evidence {:hole-id row-id :instrument (:instrument step/provisional)
              :value (if (= :adequate verdict) :passing-witness :recorded-mismatch)
              :artifact-revision (:content-sha256 reading)
              :author fitter :judge judge :evidence [:external-judgment receipt]}})

(defn- replace-row
  "LifecycleFirstFit.replaceRow."
  [row breadcrumb other]
  (if (= (get-in row [:hole :id]) (get-in other [:hole :id]))
    (assoc row :hole (:after breadcrumb))
    other))

(defn- replace-rows
  "LifecycleFirstFit.replaceRow over every row, in order."
  [row breadcrumb rows]
  (let [pending (seq rows)]
    ^{:decreases (count pending)}
    (loop [pending pending result []]
      (if (nil? pending)
        result
        (recur (next pending) (conj result (replace-row row breadcrumb (first pending))))))))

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
                        (let [mission (assoc mission :rows (replace-rows row breadcrumb (:rows mission)))]
                          (assoc mission :want-of (assoc (:want-of mission) (:row-id fit)
                                                         (get-in fit [:square :then]))))
                        mission)
             :breadcrumbs [breadcrumb]}))))))
