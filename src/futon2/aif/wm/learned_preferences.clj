(ns futon2.aif.wm.learned-preferences
  "LifecyclePreferenceTable and LifecycleGuardedPreference at 58c9dbb474.
   One book belongs to the machine. Only learned cells have counts."
  (:require [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]))

(def ^:private endings [:focused :related :unrelated :stop-the-line :not-yet-evaluated])
(def ^:private upper-start
  "LifecyclePreferenceLearning.upper at strength ten."
  {:focused 1100/223 :related 700/223 :unrelated 100/223
   :stop-the-line 30/223 :not-yet-evaluated 300/223})

(def ^:private lower-start
  "LifecyclePreferenceLearning.lower at strength ten, by verdict then cost."
  {:passing-witness {:low 80/33 :medium 80/33 :high 40/33 :over-budget 40/33}
   :recorded-mismatch {:low 10/33 :medium 10/33 :high 5/33 :over-budget 5/33}
   nil {:low 20/33 :medium 20/33 :high 10/33 :over-budget 10/33}})

(defn initial-book
  "LifecyclePreferenceTable.initial and LifecycleGuardedPreference.seed."
  []
  {:pre []}
  {:upper {:counts (dissoc upper-start :stop-the-line) :seen #{} :history []}
   :lower {:counts (:passing-witness lower-start) :seen #{} :history []}
   :unclassified 0 :unmeasured-attempts 0 :unmeasured-waits 0})

(defn- ending?
  "CTauClassPreference.EndingClass."
  [x]
  {:pre []}
  (contains? upper-start x))

(defn- verdict?
  "LifecycleTurn.ObservationValue."
  [x]
  {:pre []}
  (or (= x :passing-witness) (= x :recorded-mismatch)))

(defn- cell?
  "LifecycleTurnModel.SliceObservation."
  [x]
  {:pre []}
  (and (vector? x) (= 2 (count x))
       (contains? lower-start (first x))
       (contains? (:passing-witness lower-start) (second x))))

(defn- positive-count?
  "LifecyclePreferenceLearning.Counts.pos."
  [n]
  {:pre []}
  (and (or (integer? n) (ratio? n)) (pos? n)))

(defn- natural?
  "LifecyclePreferenceTable.Book tallies are natural numbers."
  [n]
  {:pre []}
  (and (integer? n) (<= 0 n)))

(defn- entry?
  "LifecycleGuardedPreference.Table.history, with derived drift omitted."
  [entry]
  {:pre []}
  (and (map? entry) (= 3 (count entry)) (string? (:id entry))
       (boolean? (:guarded entry))
       (contains? entry :outcome)))

(defn- upper-entry?
  "LifecycleGuardedPreference.Provisional.selection history."
  [entry]
  {:pre []}
  (and (entry? entry) (ending? (:outcome entry))))

(defn- lower-entry?
  "LifecycleGuardedPreference.Provisional.B history."
  [entry]
  {:pre []}
  (and (entry? entry) (cell? (:outcome entry))))

(defn- receipt-id?
  "LifecycleGuardedPreference.Table.seen, specialized to String."
  [id]
  {:pre []}
  (string? id))

(defn- table?
  "LifecycleGuardedPreference.Table fields shared by both layers."
  [table]
  {:pre []}
  (and (map? table) (= 3 (count table)) (map? (:counts table))
       (= 4 (count (:counts table))) (every? positive-count? (vals (:counts table)))
       (set? (:seen table)) (every? receipt-id? (:seen table))
       (vector? (:history table))))

(defn book-error
  "LifecyclePreferenceTable.Book. Return a refusal for an unknown or malformed book."
  [book]
  {:pre []}
  (let [upper (:upper book)
        lower (:lower book)
        upper-counts (:counts upper)
        lower-counts (:counts lower)]
    (when-not (and (map? book) (= 5 (count book))
                   (table? upper) (table? lower)
                   (contains? upper-counts :focused) (contains? upper-counts :related)
                   (contains? upper-counts :unrelated) (contains? upper-counts :not-yet-evaluated)
                   (contains? lower-counts :low) (contains? lower-counts :medium)
                   (contains? lower-counts :high) (contains? lower-counts :over-budget)
                   (every? upper-entry? (:history upper))
                   (every? lower-entry? (:history lower))
                   (natural? (:unclassified book))
                   (natural? (:unmeasured-attempts book))
                   (natural? (:unmeasured-waits book)))
      {:status :refused :reason :invalid-preference-book})))

(defn- record-cell
  "LifecycleGuardedPreference.update and learn, after the first-receipt test."
  [table id outcome guarded key]
  {:pre [(map? table) (string? id) (boolean? guarded)]}
  (let [counts (:counts table)
        next-counts (if guarded counts (assoc counts key (inc' (get counts key))))
        marked (assoc table :seen (conj (:seen table) id))
        observed (assoc marked :counts next-counts)]
    (assoc observed :history (conj (:history table)
                                   {:id id :outcome outcome :guarded guarded}))))

(defn- omit-measurement
  "LifecyclePreferenceTable.observe, for an absent receipt or whole level."
  [book kind]
  {:pre [(map? book)]}
  (case kind
    :attempt-fill (assoc book :unmeasured-attempts (inc' (:unmeasured-attempts book)))
    :stop (assoc book :unmeasured-waits (inc' (:unmeasured-waits book)))
    book))

(defn observe
  "MoveOn.learn and TraceOn.learnWait through LifecyclePreferenceTable.observe.
   Supply the final verdict of an accepted fill, or nil. Use :stop only for
   a return's measured or unmeasured wait. Other action kinds have no outcome."
  [book receipt kind verdict]
  {:pre []}
  (let [error (book-error book)
        lower (:lower book)
        id (:id receipt)
        level (when (some? receipt) (cost/receipt-level receipt))]
    (cond
      error error
      (map? level) level
      (or (not (contains? (set cost/kinds) kind))
          (and receipt (not= kind (:kind receipt)))
          (and (some? verdict) (not (and (= kind :attempt-fill) (verdict? verdict)))))
      {:status :refused :reason :invalid-preference-move}
      (nil? receipt) (omit-measurement book kind)
      (contains? (:seen lower) id) book
      (nil? level) (assoc (omit-measurement book kind) :lower
                          (assoc lower :seen (conj (:seen lower) id)))
      (or (some? verdict) (= kind :stop))
      (assoc book :lower (record-cell lower id [verdict level] (not= :passing-witness verdict) level))
      :else (assoc book :lower (assoc lower :seen (conj (:seen lower) id))))))

(defn close-click
  "LifecyclePreferenceTable.closeClick. Only a separate click id can teach a class."
  [book id ending]
  {:pre []}
  (let [error (book-error book)
        upper (:upper book)]
    (cond
      error error
      (or (and (some? id) (not (string? id))) (and (some? ending) (not (ending? ending))))
      {:status :refused :reason :invalid-preference-ending}
      (nil? id) (assoc book :unclassified (inc' (:unclassified book)))
      (contains? (:seen upper) id) book
      (nil? ending) (assoc (assoc book :unclassified (inc' (:unclassified book)))
                           :upper (assoc upper :seen (conj (:seen upper) id)))
      :else (assoc book :upper (record-cell upper id ending (= :stop-the-line ending) ending)))))

(defn- normalise
  "LifecyclePreferenceLearning.mass over a vector of positive weights."
  [weights]
  {:pre [(vector? weights) (seq weights) (every? positive-count? weights)]}
  (let [total (reduce +' 0 weights)
        i 0]
    ^{:decreases (-' (count weights) i)}
    (loop [i i masses []]
      (if (= i (count weights))
        masses
        (recur (inc' i) (conj masses (/ (get weights i) total)))))))

(defn- upper-weights
  "LifecycleGuardedPreference.weights in mission-choice ending order."
  [counts]
  {:pre [(map? counts)]}
  (let [i 0]
    ^{:decreases (-' (count endings) i)}
    (loop [i i weights []]
      (if (= i (count endings))
        weights
        (let [ending (get endings i)
              weight (if (= ending :stop-the-line) (get upper-start ending) (get counts ending))]
          (recur (inc' i) (conj weights weight)))))))

(defn- cost-order
  "LifecycleTurn.CostBucket in lifecycle-hole-choice observation order."
  [column]
  {:pre [(map? column)]}
  [(:low column) (:medium column) (:high column) (:over-budget column)])

(defn- lower-weights
  "LifecycleGuardedPreference.weights in lifecycle-hole-choice observation order."
  [counts]
  {:pre [(map? counts)]}
  (into (into (cost-order counts) (cost-order (:recorded-mismatch lower-start)))
        (cost-order (get lower-start nil))))

(defn upper-preference
  "LifecyclePreferenceTable.upperC."
  [book]
  {:pre []}
  (or (book-error book) (normalise (upper-weights (:counts (:upper book))))))

(defn selection-preference
  "LifecyclePreferenceTable.selectionC, including the no-history case."
  [book]
  {:pre []}
  (or (book-error book)
      (normalise (upper-weights (if (empty? (:history (:upper book)))
                                  upper-start
                                  (:counts (:upper book)))))))

(defn lower-preference
  "LifecyclePreferenceTable.lowerC."
  [book]
  {:pre []}
  (or (book-error book) (normalise (lower-weights (:counts (:lower book))))))

(defn lower-history-empty?
  "WholeClick.working. Guarded readings count as history too."
  [book]
  {:pre [(map? book)]}
  (empty? (get-in book [:lower :history])))

(defn- passing-entry? [entry]
  {:pre [(map? entry)]}
  (= :passing-witness (first (:outcome entry))))

(defn project
  "LifecyclePreferenceTable.project. Only a passing reading activates the
   learned preference. Pass counts and cost counts are working data."
  [counts book]
  {:pre [(map? counts)]}
  (or (book-error book)
      (let [lower (:lower book)]
        {:costs counts
         :learned (when (some passing-entry? (:history lower)) (:counts lower))})))

(defn- observed-weights [counts observations i weights]
  {:pre [(map? counts) (vector? observations) (integer? i)
         (<= 0 i) (<= i (count observations)) (vector? weights)]
   :decreases (-' (count observations) i)}
  (if (= i (count observations))
    weights
    (let [[verdict level] (get observations i)
          column (if (= verdict :passing-witness) counts (get lower-start verdict))]
      (recur counts observations (inc' i) (conj weights (get column level))))))

(defn readout-preference
  "Readout.preference, in the supplied model's own observation order.
   The observations list each of the twelve verdict and cost cells once."
  [readout observations]
  {:pre [(map? readout) (contains? readout :costs) (contains? readout :learned)
         (vector? observations)]}
  (if-let [counts (:learned readout)]
    (normalise (observed-weights counts observations 0 []))
    (settings/preference observations)))

(defn- changes
  "LifecyclePreferenceLearning.drift.change in the corresponding preference order."
  [mass start]
  {:pre [(vector? mass) (vector? start) (= (count mass) (count start))]}
  (let [i 0]
    ^{:decreases (-' (count mass) i)}
    (loop [i i result []]
      (if (= i (count mass))
        result
        (recur (inc' i) (conj result (-' (get mass i) (get start i))))))))

(defn drift
  "LifecyclePreferenceLearning.drift.change from both tables' counts."
  [book]
  {:pre []}
  (or (book-error book)
      {:upper (changes (upper-preference book) (upper-preference (initial-book)))
       :lower (changes (lower-preference book) (lower-preference (initial-book)))}))

(defn- read-event
  "LifecyclePreferenceTable.observe or closeClick in receipt order."
  [book event]
  {:pre [(map? book)]}
  (if (vector? event)
    (case (first event)
      :move (if (= 4 (count event))
              (observe book (get event 1) (get event 2) (get event 3))
              {:status :refused :reason :invalid-preference-event})
      :close (if (= 3 (count event))
               (close-click book (get event 1) (get event 2))
               {:status :refused :reason :invalid-preference-event})
      {:status :refused :reason :invalid-preference-event})
    {:status :refused :reason :invalid-preference-event}))

(defn carry
  "WholeClick.replayPreferences. Fold ordered [:move receipt kind verdict]
   and [:close id ending] entries into the machine book."
  [book events]
  {:pre []}
  (let [error (book-error book)]
    (cond
      error error
      (not (or (vector? events) (list? events))) {:status :refused :reason :invalid-preference-events}
      :else (let [items (vec events)
                  i 0]
              ^{:decreases (-' (count items) i)}
              (loop [i i current book]
                (if (or (= i (count items)) (= :refused (:status current)))
                  current
                  (recur (inc' i) (read-event current (get items i)))))))))
