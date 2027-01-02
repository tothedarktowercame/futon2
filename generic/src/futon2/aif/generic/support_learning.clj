(ns futon2.aif.generic.support-learning
  "Exact count updates on declared support. A product of smoothed marginals
   can assign weight to an impossible move. The Lean example drops 1/8
   and keeps 7/8, without moving the lost weight to legal moves. No click
   or choice reads these calculations."
  (:require [futon2.aif.generic.likelihood-precision :as precision]))

(defn- refusal [reason]
  {:pre [(keyword? reason)]}
  {:status :refused :reason reason})

(defn- exact? [x]
  {:pre []}
  (or (integer? x) (ratio? x)))

(defn- positive-exact? [x]
  {:pre []}
  (and (exact? x) (pos? x)))

(defn- nonnegative-exact? [x]
  {:pre []}
  (and (exact? x) (>= x 0)))

(defn- retention? [omega]
  {:pre []}
  (and (positive-exact? omega) (<= omega 1)))

(defn- supported-count? [allowed? amount]
  {:pre []}
  (and (exact? amount) (if allowed? (pos? amount) (zero? amount))))

(defn- row-map? [row]
  {:pre []}
  (and (map? row) (not (sorted? row))))

(defn- count-error [row]
  {:pre []}
  (if-not (row-map? row)
    (refusal :row)
    (let [allowed (:allowed row)
          counts (:count row)
          width (if (vector? allowed) (count allowed) 0)
          i 0]
      (cond
        (not (and (vector? allowed) (every? boolean? allowed))) (refusal :support)
        (every? false? allowed) (refusal :empty-support)
        (not (and (vector? counts) (= width (count counts)))) (refusal :count-width)
        :else
        ^{:decreases (-' width i)}
        (loop [i i]
          (when (< i width)
            (if (supported-count? (get allowed i) (get counts i))
              (recur (inc' i))
              (assoc (refusal :count) :index i))))))))

(defn- normalise [counts]
  {:pre [(vector? counts) (seq counts) (every? nonnegative-exact? counts)
         (some positive-exact? counts)]}
  (let [total (reduce +' 0 counts)]
    (mapv (fn [amount] (/ amount total)) counts)))

(defn ^{:spec/lean "DarkTower.AIF.SupportLearning.Row.law"} law
  "Compute the law from counts. The Boolean support mask is in cell order."
  [row]
  {:pre []}
  (or (count-error row) (normalise (:count row))))

(defn ^{:spec/lean "DarkTower.AIF.SupportLearning.QRow.valid"} valid
  "Check a row and its supplied exact law."
  [row]
  {:pre []}
  (let [expected (law row)
        supplied (when (vector? expected) (:law row))]
    (cond
      (map? expected) expected
      (not (and (vector? supplied) (every? exact? supplied))) (refusal :law)
      (not= expected supplied) (refusal :law)
      :else {:status :ok})))

(defn- cell-value [allowed? omega before increment]
  {:pre [(boolean? allowed?) (retention? omega)
         (nonnegative-exact? before) (nonnegative-exact? increment)]}
  (if allowed? (+' (*' omega before) increment) 0))

(defn ^{:spec/lean "DarkTower.AIF.SupportLearning.Row.cell"} cell
  "Read one cell of a supported update."
  [allowed? omega before increment]
  {:pre []}
  (cond
    (not (boolean? allowed?)) (refusal :support)
    (not (retention? omega)) (refusal :omega)
    (not (supported-count? allowed? before)) (refusal :count)
    (not (nonnegative-exact? increment)) (refusal :increment)
    :else (cell-value allowed? omega before increment)))

(defn- increment-error [row increments]
  {:pre []}
  (cond
    (not (and (vector? increments) (= (count (:count row)) (count increments))))
    (refusal :increment-width)
    :else
    (let [width (count increments)
          i 0]
      ^{:decreases (-' width i)}
      (loop [i i]
        (when (< i width)
          (if (nonnegative-exact? (get increments i))
            (recur (inc' i))
            (assoc (refusal :increment) :index i)))))))

(defn- updated-row [row omega increments]
  {:pre [(map? row) (retention? omega) (vector? increments)]}
  (let [allowed (:allowed row)
        before (:count row)
        width (count before)
        i 0]
    ^{:decreases (-' width i)}
    (loop [i i counts []]
      (if (= i width)
        {:allowed allowed :count counts :law (normalise counts)}
        (recur (inc' i)
               (conj counts (cell-value (get allowed i) omega (get before i) (get increments i))))))))

(defn ^{:spec/lean "DarkTower.AIF.SupportLearning.Row.update"} update-row
  "Use already scaled increments. The old support is retained."
  [row omega increments]
  {:pre []}
  (let [admission (valid row)]
    (cond
      (not= :ok (:status admission)) admission
      (not (retention? omega)) (refusal :omega)
      :else (or (increment-error row increments) (updated-row row omega increments)))))

(defn ^{:spec/lean "DarkTower.AIF.SupportLearning.QRow.validStep"} valid-step
  "Check both rational endpoints and the exact update on the supplied increment."
  [before after omega increments]
  {:pre []}
  (let [next-row (update-row before omega increments)
        admission (valid after)]
    (cond
      (:reason next-row) (assoc next-row :side :before)
      (not= :ok (:status admission)) (assoc admission :side :after)
      (not= (:allowed before) (:allowed after)) (refusal :changed-support)
      (not= (:count next-row) (:count after)) (refusal :count-update)
      :else {:status :ok})))

(defn ^{:spec/lean "DarkTower.AIF.SupportLearning.QRow.check"} check
  "Return the decision and, for a refusal, its reason. Checking the provenance
   of the supplied increment belongs to the trial that produced it."
  [before after omega increments]
  {:pre []}
  (let [result (valid-step before after omega increments)]
    (assoc result :valid (= :ok (:status result)))))

(defn ^{:spec/lean "DarkTower.AIF.SupportLearning.QRow.follows"} follows
  "Check the exact seam between an ending row and the next starting row."
  [ending starting]
  {:pre []}
  (let [left (valid ending)
        right (valid starting)]
    (cond
      (not= :ok (:status left)) (assoc left :side :ending)
      (not= :ok (:status right)) (assoc right :side :starting)
      (not= (:allowed ending) (:allowed starting)) (refusal :changed-support)
      (not= (:count ending) (:count starting)) (refusal :count-seam)
      :else {:status :ok})))

(defn- dropped-count [allowed increments]
  {:pre [(vector? allowed) (vector? increments) (= (count allowed) (count increments))]}
  (let [width (count allowed)
        i 0]
    ^{:decreases (-' width i)}
    (loop [i i total 0]
      (if (= i width)
        total
        (recur (inc' i) (if (get allowed i) total (+' total (get increments i))))))))

(defn ^{:spec/lean "DarkTower.AIF.SupportLearning.Row.dropped"} dropped
  "Sum forbidden increments in count units."
  [row increments]
  {:pre []}
  (or (count-error row) (increment-error row increments)
      (dropped-count (:allowed row) increments)))

(defn ^{:spec/lean "DarkTower.AIF.SupportLearning.Row.novelty"} novelty
  "The half reciprocal difference on support and zero outside it."
  [row i]
  {:pre []}
  (let [error (count-error row)
        counts (when-not error (:count row))]
    (cond
      error error
      (not (and (integer? i) (<= 0 i) (< i (count counts)))) (refusal :index)
      (get (:allowed row) i) (/ (-' (/ 1 (get counts i)) (/ 1 (reduce +' 0 counts))) 2)
      :else 0)))

(defn- support-indices [allowed]
  {:pre [(vector? allowed)]}
  (let [width (count allowed)
        i 0]
    ^{:decreases (-' width i)}
    (loop [i i indices []]
      (if (= i width)
        indices
        (recur (inc' i) (if (get allowed i) (conj indices i) indices))))))

(defn- restore-zeros [width indices values]
  {:pre [(integer? width) (>= width 0) (vector? indices) (vector? values)]}
  (let [size (count indices)
        j 0]
    ^{:decreases (-' size j)}
    (loop [j j result (vec (repeat width 0))]
      (if (= j size)
        result
        (recur (inc' j) (assoc result (get indices j) (get values j)))))))

(defn- certified-support [row z options]
  {:pre []}
  (let [reading (law row)]
    (cond
      (map? reading) reading
      (not (row-map? options)) (refusal :options)
      :else
      (let [indices (support-indices (:allowed row))
            compact (mapv (fn [i] (get reading i)) indices)
            result (precision/temper-table [compact] z options)]
        (assoc result :indices indices)))))

(defn ^{:spec/lean "DarkTower.AIF.SupportLearning.Row.powered"} powered
  "Compute certified rational power weights. The certificate uses only the
   allowed positions, identified by :indices. The readout has the full width."
  [row z options]
  {:pre []}
  (let [result (certified-support row z options)]
    (if (= :ok (:status result))
      {:status :ok
       :weights (restore-zeros (count (:count row)) (:indices result)
                               (get-in result [:certificate :w 0]))
       :indices (:indices result) :certificate (:certificate result)}
      result)))

(defn ^{:spec/lean "DarkTower.AIF.SupportLearning.Row.temper"} temper
  "Read the certified normalized law with zeros outside the original support."
  [row z options]
  {:pre []}
  (let [result (certified-support row z options)]
    (if (= :ok (:status result))
      {:status :ok
       :law (restore-zeros (count (:count row)) (:indices result) (get-in result [:Az 0]))
       :indices (:indices result) :certificate (:certificate result)}
      result)))

(defn- dense-row [counts width]
  {:pre [(integer? width) (>= width 0)]}
  (if (and (vector? counts) (= width (count counts)) (pos? width)
           (every? positive-exact? counts))
    {:row {:allowed (vec (repeat width true)) :count counts :law (normalise counts)} :dropped 0}
    (refusal :dense-counts)))

(defn- table-row [context before raw width]
  {:pre [(map? context) (integer? width) (>= width 0)]}
  (if (:dense context)
    (dense-row before width)
    (let [admission (valid before)]
      (cond
        (not= :ok (:status admission)) admission
        (not= width (count (:count before))) (refusal :row-width)
        :else
        (or (increment-error before raw)
            (let [eta (:eta context)
                  increments (mapv (fn [amount] (*' eta amount)) raw)]
              {:row (updated-row before (:omega context) increments)
               :dropped (dropped-count (:allowed before) increments)}))))))

(defn- table-matrix [context before raw states width]
  {:pre [(map? context) (integer? states) (>= states 0) (integer? width) (>= width 0)]}
  (if-not (and (vector? before) (= states (count before))
               (or (:dense context) (and (vector? raw) (= states (count raw)))))
    (refusal :matrix-shape)
    (let [s 0]
      ^{:decreases (-' states s)}
      (loop [s s rows [] discarded []]
        (if (= s states)
          {:rows rows :dropped discarded}
          (let [result (table-row context (get before s) (get raw s) width)]
            (if (:reason result)
              (assoc result :state s)
              (recur (inc' s) (conj rows (:row result)) (conj discarded (:dropped result))))))))))

(defn- table-tensor [context before raw states]
  {:pre [(map? context) (integer? states) (>= states 0)]}
  (if-not (and (vector? before)
               (or (:dense context) (and (vector? raw) (= (count before) (count raw)))))
    (refusal :tensor-shape)
    (let [moves (count before)
          u 0]
      ^{:decreases (-' moves u)}
      (loop [u u matrices [] discarded []]
        (if (= u moves)
          {:rows matrices :dropped discarded}
          (let [result (table-matrix context (get before u) (get raw u) states states)]
            (if (:reason result)
              (assoc result :move u)
              (recur (inc' u) (conj matrices (:rows result)) (conj discarded (:dropped result))))))))))

(defn- tables? [x]
  {:pre []}
  (and (row-map? x) (= #{:a :b :d} (set (keys x)))))

(defn- table-operation [before raw eta omega dense?]
  {:pre [(tables? before) (boolean? dense?)]}
  (let [d-before (:d before)
        a-before (:a before)
        d-counts (if dense? d-before (when (row-map? d-before) (:count d-before)))
        first-a (when (vector? a-before) (first a-before))
        a-counts (if dense? first-a (when (row-map? first-a) (:count first-a)))]
    (if-not (and (vector? d-counts) (seq d-counts) (vector? a-counts) (seq a-counts))
      (refusal :table-shape)
      (let [states (count d-counts)
            outcomes (count a-counts)
            d (table-row {:dense dense? :eta 1 :omega (:d omega)} d-before (:d raw) states)
            a (table-matrix {:dense dense? :eta eta :omega (:a omega)}
                            a-before (:a raw) states outcomes)
            b (table-tensor {:dense dense? :eta eta :omega (:b omega)}
                            (:b before) (:b raw) states)]
        (cond
          (:reason d) (assoc d :table :d)
          (:reason a) (assoc a :table :a)
          (:reason b) (assoc b :table :b)
          :else {:status :ok :after {:a (:rows a) :b (:rows b) :d (:row d)}
                 :raw raw :dropped {:a (:dropped a) :b (:dropped b) :d (:dropped d)}})))))

(defn ^{:spec/lean "DarkTower.AIF.SupportLearning.Tables.dense"} dense
  "Embed positive a[state][outcome], b[move][state][next-state], and d[state]."
  [counts]
  {:pre []}
  (if (tables? counts)
    (let [result (table-operation counts nil nil nil true)]
      (if (= :ok (:status result)) (:after result) result))
    (refusal :tables)))

(defn ^{:spec/lean "DarkTower.AIF.SupportLearning.Tables.learnForgetting"} learn-forgetting
  "Apply the stopped prefix's sufficient statistics. Raw a and b are before
   eta. Raw d is the start estimate and has no eta. Dropped amounts are in
   count units after eta, by row. As in Lean, there is one learning rate,
   so callers joining it to the engine must account for separate a and b
   rates. The caller supplies and verifies the raw statistics. Preference
   c and habit e follow their existing rules."
  [before raw eta omega]
  {:pre []}
  (cond
    (not (tables? before)) (refusal :tables)
    (not (tables? raw)) (refusal :raw)
    (not (nonnegative-exact? eta)) (refusal :eta)
    (not (tables? omega)) (refusal :forget-rates)
    (not (retention? (:a omega))) (assoc (refusal :omega) :table :a)
    (not (retention? (:b omega))) (assoc (refusal :omega) :table :b)
    (not (retention? (:d omega))) (assoc (refusal :omega) :table :d)
    :else (table-operation before raw eta omega false)))
