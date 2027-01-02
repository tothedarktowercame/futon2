(ns futon2.aif.wm.plan-work-exchange
  "PlanWorkExchange. Compare one handed-off forecast and five independent
   readings. No choice or click reads this namespace.
   PatternVersion, RowVersion, Step, Forecast, Evidence, Audit, Learning,
   Readings, Settings and Exchange are maps with the Lean fields in kebab case.
   Lean lists are vectors. A Reading is [:read value], [:missing] or
   [:refused reason]. A Result is [:attempted verdict] or [:returned reason].
   Actual has :kind, :step and :at-index, with the remaining constructor
   fields stored under their names."
  (:refer-clojure :exclude [read])
  (:require [futon2.aif.wm.lifecycle-first-step :as lifecycle]))

(defn- exact-rational? [v]
  (or (integer? v) (ratio? v)))

(defn- probability? [v]
  (and (exact-rational? v) (<= 0 v) (<= v 1)))

(defn- natural? [v]
  (and (integer? v) (<= 0 v)))

(defn- observation? [v]
  (contains? #{:passing-witness :recorded-mismatch} v))

(defn- cost? [v]
  (contains? #{:low :medium :high :over-budget} v))

(defn- string-list? [v]
  (and (vector? v) (every? string? v)))

(defn- pattern-version?
  "PlanWorkExchange.PatternVersion."
  [v]
  (and (map? v) (= 2 (count v)) (string? (get v :name)) (string? (get v :version))))

(defn- row-version?
  "PlanWorkExchange.RowVersion."
  [v]
  (and (map? v) (= 4 (count v))
       (string? (get v :mission)) (string? (get v :row)) (string? (get v :statement))
       (pattern-version? (get v :pattern))))

(defn- step?
  "PlanWorkExchange.Step."
  [v]
  (and (map? v) (= 2 (count v)) (row-version? (get v :target)) (string? (get v :attempt))))

(defn- forecast?
  "PlanWorkExchange.Forecast. The chance range is tested by recordsAgree."
  [v]
  (and (map? v) (= 5 (count v))
       (step? (get v :step)) (exact-rational? (get v :chance)) (string? (get v :source))
       (natural? (get v :saved-at)) (string-list? (get v :used))))

(defn- evidence?
  "PlanWorkExchange.Evidence."
  [v]
  (and (map? v) (= 4 (count v))
       (string? (get v :id)) (row-version? (get v :target))
       (natural? (get v :saved-at)) (observation? (get v :observed))))

(defn- evidence-list? [v]
  (and (vector? v) (every? evidence? v)))

(defn- instrument? [v]
  (and (map? v) (= 4 (count v))
       (string? (get v :modality)) (string? (get v :revision)) (string? (get v :code-hash))
       (probability? (get v :reliability)) (< 1/2 (get v :reliability))))

(defn- refusal [reason field]
  {:reason reason :field field})

(defn- malformed [field]
  {:status :refused :reason :malformed :field field})

(defn- includes-id? [ids id]
  (let [n (count ids)
    index 0]
    ^{:decreases (-' n index)}
    (loop [index index]
      (cond
        (= index n) false
        (= id (get ids index)) true
        :else (recur (inc' index))))))

(defn remaining
  "PlanWorkExchange.remaining. Preserve evidence order and skip every used ID."
  [forecast evidence]
  (cond
    (not (forecast? forecast)) (malformed [:forecast])
    (not (evidence-list? evidence)) (malformed [:evidence])
    :else
    (let [used (get forecast :used)
          n (count evidence)
          index 0]
      ^{:decreases (-' n index)}
      (loop [index index result []]
        (if (= n index)
          result
          (let [entry (get evidence index)]
            (recur (inc' index)
                   (if (includes-id? used (get entry :id)) result (conj result entry)))))))))

(defn binary
  "PlanWorkExchange.binary on an exact rational."
  [p]
  (if (exact-rational? p)
    {:holds p :fails (-' 1 p)}
    (malformed [:probability])))

(defn read
  "PlanWorkExchange.read. Return nil when evidence has zero mass."
  [instrument evidence belief]
  (cond
    (not (instrument? instrument)) (malformed [:instrument])
    (not (evidence? evidence)) (malformed [:evidence])
    (not (and (map? belief) (= 2 (count belief))
              (exact-rational? (get belief :holds)) (exact-rational? (get belief :fails))))
    (malformed [:belief])
    :else
    (let [observed (get evidence :observed)
          yes (*' (get belief :holds) (lifecycle/instrument-likelihood instrument :holds observed))
          no (*' (get belief :fails) (lifecycle/instrument-likelihood instrument :fails observed))
          total (+' yes no)]
      (when (not= 0 total)
        (binary (/ yes total))))))

(defn start
  "PlanWorkExchange.start. Skip used IDs and fold each remaining point reading.
   The exchange check, rather than this calculation, requires unique IDs."
  [instrument forecast evidence]
  (cond
    (not (instrument? instrument)) (malformed [:instrument])
    (not (forecast? forecast)) (malformed [:forecast])
    (not (evidence-list? evidence)) (malformed [:evidence])
    :else
    (let [unread (remaining forecast evidence)
          n (count unread)
          index 0]
      ^{:decreases (-' n index)}
      (loop [index index belief (binary (get forecast :chance))]
        (if (or (= index n) (nil? belief))
          belief
          (recur (inc' index) (read instrument (get unread index) belief)))))))

(defn- result?
  "PlanWorkExchange.Result."
  [v]
  (and (vector? v) (= 2 (count v))
       (case (get v 0)
         :attempted (observation? (get v 1))
         :returned (string? (get v 1))
         false)))

(defn- audit?
  "PlanWorkExchange.Audit."
  [v]
  (and (map? v) (= 2 (count v))
       (string? (get v :receipt)) (boolean? (get v :agrees))))

(defn- learning?
  "PlanWorkExchange.Learning. The supplied counts need only be rational."
  [v]
  (and (map? v) (= 4 (count v))
       (string? (get v :receipt)) (string? (get v :about))
       (exact-rational? (get v :before)) (exact-rational? (get v :after))))

(defn- reading?
  "PlanWorkExchange.Reading for the specified field."
  [field v]
  (and (vector? v)
       (case (get v 0)
         :missing (= 1 (count v))
         :refused (and (= 2 (count v)) (string? (get v 1)))
         :read (and (= 2 (count v))
                    (let [value (get v 1)]
                      (case field
                        :verdict (observation? value)
                        :result (result? value)
                        :cost (cost? value)
                        :method (pattern-version? value)
                        :bookkeeping (audit? value)
                        :learned (learning? value)
                        false)))
         false)))

(defn- actual?
  "PlanWorkExchange.Actual, with opening typed as a rational."
  [a]
  (and (map? a) (step? (get a :step)) (natural? (get a :at-index))
       (reading? :cost (get a :cost)) (reading? :bookkeeping (get a :bookkeeping))
       (case (get a :kind)
         :attempted (and (= 9 (count a)) (exact-rational? (get a :opening))
                         (reading? :verdict (get a :verdict)) (reading? :method (get a :method))
                         (reading? :learned (get a :learned)))
         :returned (and (= 6 (count a)) (string? (get a :reason)))
         false)))

(defn actual-step
  "PlanWorkExchange.Actual.step."
  [a]
  (if (actual? a) (get a :step) (malformed [:actual])))

(defn actual-at-index
  "PlanWorkExchange.Actual.atIndex."
  [a]
  (if (actual? a) (get a :at-index) (malformed [:actual])))

(defn actual-readings
  "PlanWorkExchange.Actual.readings. A return supplies no method or learning."
  [a]
  (cond
    (not (actual? a)) (malformed [:actual])
    (= :returned (get a :kind))
    {:result [:read [:returned (get a :reason)]] :cost (get a :cost)
     :method [:missing] :bookkeeping (get a :bookkeeping) :learned [:missing]}
    :else
    (let [v (get a :verdict)]
      {:result (if (= :read (get v 0)) [:read [:attempted (get v 1)]] v)
       :cost (get a :cost) :method (get a :method)
       :bookkeeping (get a :bookkeeping) :learned (get a :learned)})))

(defn method-matches?
  "PlanWorkExchange.methodMatches."
  [wanted reading]
  (and (pattern-version? wanted) (reading? :method reading)
       (or (not= :read (get reading 0)) (= wanted (get reading 1)))))

(defn learning-fresh?
  "PlanWorkExchange.learningFresh."
  [seen reading]
  (and (string-list? seen) (reading? :learned reading)
       (or (not= :read (get reading 0))
           (not (includes-id? seen (get (get reading 1) :receipt))))))

(defn- readings?
  "PlanWorkExchange.Readings."
  [v]
  (and (map? v) (= 5 (count v))
       (reading? :result (get v :result)) (reading? :cost (get v :cost))
       (reading? :method (get v :method)) (reading? :bookkeeping (get v :bookkeeping))
       (reading? :learned (get v :learned))))

(defn- settings?
  "PlanWorkExchange.Settings."
  [s]
  (and (map? s) (= 4 (count s)) (forecast? (get s :expected))
       (instrument? (get s :instrument)) (evidence-list? (get s :saved))
       (string-list? (get s :learned-before))))

(defn- exchange?
  "PlanWorkExchange.Exchange."
  [x]
  (and (map? x) (= 2 (count x)) (forecast? (get x :down)) (readings? (get x :up))))

(defn- evidence-id [entry]
  (get entry :id))

(defn- difference [a b field]
  (when (not= a b) (refusal :reading-mismatch field)))

(def ^:private forecast-fields
  [[:step :target :mission] [:step :target :row] [:step :target :statement]
   [:step :target :pattern :name] [:step :target :pattern :version] [:step :attempt]
   [:chance] [:source] [:saved-at] [:used]])

(defn- forecast-disagreements [down expected]
  (let [n (count forecast-fields)
        index 0]
    ^{:decreases (-' n index)}
    (loop [index index result []]
      (if (= n index)
        result
        (let [path (get forecast-fields index)
              mismatch (difference (get-in down path) (get-in expected path) (into [:down] path))]
          (recur (inc' index) (if mismatch (conj result mismatch) result)))))))

(defn- saved-disagreements [saved target at-index]
  (let [n (count saved)
    index 0]
    ^{:decreases (-' n index)}
    (loop [index index result []]
      (if (= n index)
        result
        (let [entry (get saved index)]
          (recur (inc' index)
                 (into result
                       (filterv some?
                                [(when (not= target (get entry :target))
                                   (refusal :evidence-target [:settings :saved index :target]))
                                 (when (<= at-index (get entry :saved-at))
                                   (refusal :evidence-time [:settings :saved index :saved-at]))]))))))))

(defn- available-id? [saved id saved-at]
  (let [n (count saved)
    index 0]
    ^{:decreases (-' n index)}
    (loop [index index]
      (if (= n index)
        false
        (let [entry (get saved index)]
          (if (and (= id (get entry :id)) (<= (get entry :saved-at) saved-at))
            true
            (recur (inc' index))))))))

(defn- used-disagreements [used saved saved-at]
  (let [n (count used)
    index 0]
    ^{:decreases (-' n index)}
    (loop [index index result []]
      (if (= n index)
        result
        (recur (inc' index)
               (if (available-id? saved (get used index) saved-at)
                 result
                 (conj result (refusal :used-evidence-unavailable [:down :used index]))))))))

(defn records-agree
  "PlanWorkExchange.recordsAgree. An empty vector means the records agree.
   Each disagreement has a reason and a field path. Ill-shaped inputs
   are reported by argument or exchange half before comparing values."
  [s a x]
  (let [shape (filterv some?
                       [(when (not (settings? s)) (refusal :malformed [:settings]))
                        (when (not (actual? a)) (refusal :malformed [:actual]))
                        (when (not (and (map? x) (= 2 (count x)))) (refusal :malformed [:exchange]))
                        (when (not (forecast? (get x :down))) (refusal :malformed [:down]))
                        (when (not (readings? (get x :up))) (refusal :malformed [:up]))])]
    (if (seq shape)
      shape
      (let [down (get x :down)
            up (get x :up)
            expected (get s :expected)
            step (actual-step a)
            index (actual-at-index a)
            target (get step :target)
            saved (get s :saved)
            used (get down :used)
            at (get down :saved-at)
            actual (actual-readings a)
            differences (filterv some?
                                 [(when (not= (get down :step) step)
                                    (refusal :step-mismatch [:down :step]))
                                  (when (<= index at) (refusal :forecast-time [:down :saved-at]))
                                  (when (not (probability? (get down :chance)))
                                    (refusal :forecast-range [:down :chance]))
                                  (when (not= (count saved) (count (set (mapv evidence-id saved))))
                                    (refusal :duplicate-evidence [:settings :saved]))
                                  (when (not= (count used) (count (set used)))
                                    (refusal :duplicate-used-evidence [:down :used]))
                                  (difference (get up :result) (get actual :result) [:up :result])
                                  (difference (get up :cost) (get actual :cost) [:up :cost])
                                  (difference (get up :method) (get actual :method) [:up :method])
                                  (difference (get up :bookkeeping) (get actual :bookkeeping) [:up :bookkeeping])
                                  (difference (get up :learned) (get actual :learned) [:up :learned])
                                  (when (not (method-matches? (get target :pattern) (get up :method)))
                                    (refusal :method-mismatch [:up :method]))
                                  (when (not (learning-fresh? (get s :learned-before) (get up :learned)))
                                    (refusal :repeated-receipt [:up :learned]))])]
        (into (into (into (forecast-disagreements down expected) differences)
                    (saved-disagreements saved target index))
              (used-disagreements used saved at))))))

(defn check-readings
  "PlanWorkExchange.checkReadings, the structural check."
  [s a x]
  (empty? (records-agree s a x)))

(defn- opening-disagreement [s a]
  (cond
    (not (settings? s)) (refusal :malformed [:settings])
    (not (actual? a)) (refusal :malformed [:actual])
    (= :returned (get a :kind)) nil
    :else
    (let [opened (start (get s :instrument) (get s :expected) (get s :saved))]
      (cond
        (nil? opened) (refusal :zero-evidence [:actual :opening])
        (not= (get opened :holds) (get a :opening)) (refusal :opening-mismatch [:actual :opening])
        :else nil))))

(defn opening-agrees?
  "PlanWorkExchange.openingAgrees. For attempts, recompute the opening and
   compare exact rational probabilities. A return has no opening."
  [s a]
  (nil? (opening-disagreement s a)))

(defn check
  "PlanWorkExchange.check and Valid. Return the structural and opening
   disagreements, each with a field path."
  [s a x]
  (let [structural (records-agree s a x)
        opening (when (and (settings? s) (actual? a)) (opening-disagreement s a))
        disagreements (if opening (conj structural opening) structural)]
    {:valid? (empty? disagreements) :disagreements disagreements}))

(defn remember-learning
  "PlanWorkExchange.rememberLearning. The caller advances this list only
   after acceptance. The learning values themselves remain supplied readings."
  [s x]
  (cond
    (not (settings? s)) (malformed [:settings])
    (not (exchange? x)) (malformed [:exchange])
    :else
    (let [reading (get-in x [:up :learned])]
      (if (= :read (get reading 0))
        (assoc s :learned-before (into [(get (get reading 1) :receipt)] (get s :learned-before)))
        s))))

(defn earns-credit?
  "PlanWorkExchange.earnsCredit. This reads the result only."
  [readings]
  (= [:read [:attempted :passing-witness]] (get readings :result)))
