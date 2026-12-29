(ns futon2.aif.generic.precise-record
  "Exact Clojure transcription of RationalPrecisionWalk.walkWithin and
  QTrialRecord.checkRunPrecise."
  (:require [futon2.aif.generic.precision :as precision]
            [futon2.aif.generic.record-values :as record-values]
            [futon2.aif.generic.run-record :as run-record]))

(defn- exact-rational? [value]
  (or (integer? value) (ratio? value)))

(defn ^{:spec/lean "DarkTower.AIF.PrecisionCell"} precision-cell
  "Map an emitted cell to Lean PrecisionCell's seven fields."
  [entry]
  {:pre [(map? entry)] :post [(map? %)]}
  {:a (first (:cell entry)) :b (second (:cell entry))
   :m (:m entry) :k (:k entry) :p (:p entry)
   :s-post (:s-post entry) :s-prior (:s-prior entry)})

(defn ^{:spec/lean "DarkTower.AIF.PrecisionWalk"} walk-from-step
  "Map the emitted walk fields to Lean PrecisionWalk. The record's cached
  beta-bracket is deliberately not read."
  [step]
  {:pre [(map? step)] :post [(map? %)]}
  {:up (:up step)
   :cells (mapv precision-cell (:zero-excluded-cells step))
   :far (precision-cell (:far-witness step))})

(defn- record-numbers [step]
  {:E (mapv :value (:E step))
   :F (mapv :value (:F step))
   :G (:G step)
   :beta-prior (:beta0 step)})

(defn- cell-shape-valid? [cell]
  (and (map? cell)
       (exact-rational? (:a cell)) (pos? (:a cell))
       (exact-rational? (:b cell)) (<= (:a cell) (:b cell))
       (int? (:m cell)) (pos? (:m cell))
       (int? (:k cell)) (>= (:k cell) 0)
       (int? (:p cell)) (pos? (:p cell))
       (exact-rational? (:s-post cell))
       (exact-rational? (:s-prior cell))))

(defn- cell-clear? [step cell up]
  (if (not (cell-shape-valid? cell))
    false
    (let [result (precision/record-precision-cell
                  (record-numbers step) (:a cell) (:b cell)
                  {:m (:m cell) :k (:k cell) :p (:p cell)
                   :s-post (:s-post cell) :s-prior (:s-prior cell)}
                  (if up :up :down))]
      (and (not= :refused (:status result)) (:clear result)))))

(defn- walk-end [beta0 up cells]
  {:pre [(sequential? cells)]}
  (reduce (fn [_endpoint cell] (if up (:b cell) (:a cell))) beta0 cells))

(defn- walk-bracket [step walk]
  (let [endpoint (walk-end (:beta0 step) (:up walk) (:cells walk))]
    (if (:up walk)
      [endpoint (get-in walk [:far :a])]
      [(get-in walk [:far :b]) endpoint])))

(defn- chain-valid? [beta0 up cells]
  {:pre [(sequential? cells)]}
  (:valid
   (reduce (fn [result cell]
             (if (not (:valid result))
               result
               (let [joined (if up (= (:a cell) (:at result))
                                (= (:b cell) (:at result)))]
                 {:valid joined :at (if up (:b cell) (:a cell))})))
           {:valid true :at beta0} cells)))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.walkOk"} check-walk
  "Transcribe walkOk's six named conjuncts. cellClear includes cellOk:
  positive ordered endpoints and expTaylorOk on all four Live exponent ends."
  [step walk]
  {:pre [(map? step) (map? walk)] :post [(map? %) (boolean? (:valid %))]}
  (let [cells (:cells walk)
        up (:up walk)
        bracket (walk-bracket step walk)
        parts {:cells_nonempty (pos? (count cells))
               :cells_clear (and (boolean? up)
                                 (every? (fn [cell] (cell-clear? step cell up)) cells))
               :far_clear (and (boolean? up)
                               (cell-clear? step (:far walk) (not up)))
               :chain (and (boolean? up)
                           (chain-valid? (:beta0 step) up cells))
               :bracket_ordered (<= (first bracket) (second bracket))
               :beta_in_bracket (<= (first bracket) (:beta step) (second bracket))}
        errors (reduce (fn [result part]
                         (if (get parts part) result (conj result {:part part})))
                       [] [:cells_nonempty :cells_clear :far_clear :chain
                           :bracket_ordered :beta_in_bracket])]
    {:valid (empty? errors) :parts parts :errors errors :bracket bracket}))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.walkWithin"} check-walk-within
  "Add walkWithin's bracket-width conjunct to check-walk."
  [step walk delta-beta]
  {:pre [(map? step) (map? walk) (number? delta-beta)
         (exact-rational? delta-beta)]
   :post [(map? %) (boolean? (:valid %))]}
  (let [base (check-walk step walk)
        [lo hi] (:bracket base)
        width-valid (<= (- hi lo) delta-beta)
        errors (if width-valid (:errors base)
                   (conj (:errors base) {:part :width_le_delta_beta}))]
    (assoc base :valid (empty? errors) :errors errors
           :width (- hi lo) :delta-beta delta-beta)))

(defn- step-certificate [step delta-beta]
  (cond
    (contains? step :exact-table)
    (let [table-check (record-values/check-exact-table step (:exact-table step))
          beta-positive (pos? (:beta0 step))
          errors (cond-> (:errors table-check)
                   (not beta-positive) (conj {:part :beta0_pos}))]
      {:valid (empty? errors) :kind :exact :errors errors})

    (and (contains? step :up) (contains? step :zero-excluded-cells)
         (map? (:far-witness step)))
    (assoc (check-walk-within step (walk-from-step step) delta-beta) :kind :walk)

    :else {:valid false :kind :missing
           :errors [{:part :precision_cert_present}]}))

(defn ^{:spec/lean "DarkTower.AIF.QTrialRecord.checkRunPrecise"} check-run-precise
  "Transcribe QRunValidPrecise: QRunValid at the supplied δ,δl,n; nonnegative
  δβ; and certOk for every present step. :bracket-report is diagnostic only."
  [record delta delta-l n delta-beta]
  {:pre [(map? record) (number? delta) (number? delta-l) (int? n)
         (number? delta-beta) (exact-rational? delta)
         (exact-rational? delta-l) (exact-rational? delta-beta)]
   :post [(map? %) (boolean? (:valid %))]}
  (let [run-check (run-record/check-run-valid
                   (assoc record :delta delta :delta-l delta-l :n n))
        present (reduce (fn [result index]
                          (let [step (get (:step record) index)]
                            (if (nil? step) result (conj result [index step]))))
                        [] (vec (range (count (:step record)))))
        checks (mapv (fn [[index step]]
                       (let [check (step-certificate step delta-beta)]
                         (assoc check :step index
                                :errors (mapv (fn [error] (assoc error :step index))
                                              (:errors check))))) present)
        run-valid (= :valid (:run run-check))
        delta-valid (>= delta-beta 0)
        initial-errors (cond-> []
                         (not run-valid) (conj {:part :QRunValid})
                         (not delta-valid) (conj {:part :delta_beta_nonneg}))
        errors (reduce (fn [result check] (into result (:errors check)))
                       initial-errors checks)
        bracket-report
        (mapv (fn [[index step] check]
                (if (= :walk (:kind check))
                  (let [computed (:bracket (check-walk step (walk-from-step step)))
                        stored (get-in step [:precision :beta-bracket])]
                    {:step index :computed computed :stored stored
                     :matches (= computed stored)})
                  {:step index :kind (:kind check)})) present checks)]
    {:valid (and run-valid delta-valid (every? :valid checks) (empty? errors))
     :errors errors :step-checks checks :bracket-report bracket-report
     :run-check run-check}))
