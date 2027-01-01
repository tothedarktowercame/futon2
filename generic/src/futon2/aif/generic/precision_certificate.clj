(ns futon2.aif.generic.precision-certificate
  "Exact Clojure transcription of RationalPrecisionWalk.walkWithin and
  RationalPrecisionClause.certOk."
  (:require [futon2.aif.generic.precision :as precision]
            [futon2.aif.generic.record-values :as record-values]))

(defn- exact-rational? [value]
  {:pre []}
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

(defn- point-value [item]
  {:pre [(map? item)]}
  (:value item))

(defn- record-numbers [step]
  {:pre [(map? step) (vector? (:E step)) (vector? (:F step))]}
  {:E (mapv point-value (:E step))
   :F (mapv point-value (:F step))
   :G (:G step)
   :beta-prior (:beta0 step)})

(defn- cell-shape-valid? [cell]
  {:pre []}
  (and (map? cell)
       (exact-rational? (:a cell)) (pos? (:a cell))
       (exact-rational? (:b cell)) (<= (:a cell) (:b cell))
       (int? (:m cell)) (pos? (:m cell))
       (int? (:k cell)) (>= (:k cell) 0)
       (int? (:p cell)) (pos? (:p cell))
       (exact-rational? (:s-post cell))
       (exact-rational? (:s-prior cell))))

(defn- cell-clear? [numbers cell up]
  {:pre [(map? numbers) (boolean? up)]}
  (if (not (cell-shape-valid? cell))
    false
    (let [result (precision/record-precision-cell
                  numbers (:a cell) (:b cell)
                  {:m (:m cell) :k (:k cell) :p (:p cell)
                   :s-post (:s-post cell) :s-prior (:s-prior cell)}
                  (if up :up :down))]
      (and (not= :refused (:status result)) (:clear result)))))

(defn- walk-chain [numbers up cells i at joined clear]
  {:pre [(map? numbers) (boolean? up) (vector? cells)
         (integer? i) (<= 0 i (count cells)) (boolean? joined) (boolean? clear)]
   :decreases (-' (count cells) i)}
  (if (= i (count cells))
    {:endpoint at :joined joined :clear clear}
    (let [cell (get cells i)]
      (recur numbers up cells (inc' i) (if up (:b cell) (:a cell))
             (and joined (= at (if up (:a cell) (:b cell))))
             (and clear (cell-clear? numbers cell up))))))

(defn- failed-parts [parts names i errors]
  {:pre [(map? parts) (vector? names) (integer? i) (<= 0 i (count names))
         (vector? errors)]
   :decreases (-' (count names) i)}
  (if (= i (count names))
    errors
    (let [name (get names i)]
      (recur parts names (inc' i)
             (if (get parts name) errors (conj errors {:part name}))))))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.walkOk"} check-walk
  "Transcribe walkOk's six named conjuncts. cellClear includes cellOk:
  positive ordered endpoints and expTaylorOk on all four Live exponent ends."
  [step walk]
  {:pre [(map? step) (map? walk) (sequential? (:cells walk))]
   :post [(map? %) (boolean? (:valid %))]}
  (let [cells (vec (:cells walk))
        up (:up walk)
        numbers (record-numbers step)
        chain (when (boolean? up)
                (walk-chain numbers up cells 0 (:beta0 step) true true))
        endpoint (:endpoint chain)
        bracket (if up [endpoint (get-in walk [:far :a])]
                    [(get-in walk [:far :b]) endpoint])
        ordered (and (exact-rational? (first bracket)) (exact-rational? (second bracket))
                     (<= (first bracket) (second bracket)))
        parts {:cells_nonempty (pos? (count cells))
               :cells_clear (:clear chain)
               :far_clear (and (boolean? up) (cell-clear? numbers (:far walk) (not up)))
               :chain (:joined chain)
               :bracket_ordered ordered
               :beta_in_bracket (and ordered (<= (first bracket) (:beta step) (second bracket)))}
        errors (failed-parts parts [:cells_nonempty :cells_clear :far_clear :chain
                                    :bracket_ordered :beta_in_bracket] 0 [])]
    {:valid (empty? errors) :parts parts :errors errors :bracket bracket}))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.walkWithin"} check-walk-within
  "Add walkWithin's bracket-width conjunct to check-walk."
  [step walk delta-beta]
  {:pre [(map? step) (map? walk) (number? delta-beta)
         (exact-rational? delta-beta)]
   :post [(map? %) (boolean? (:valid %))]}
  (let [base (check-walk step walk)
        [lo hi] (:bracket base)
        width (when (and (exact-rational? lo) (exact-rational? hi)) (-' hi lo))
        width-valid (and (some? width) (<= width delta-beta))
        errors (if width-valid (:errors base)
                   (conj (:errors base) {:part :width_le_delta_beta}))]
    (assoc base :valid (empty? errors) :errors errors
           :width width :delta-beta delta-beta)))

(defn- step-certificate [step delta-beta]
  {:pre [(map? step) (exact-rational? delta-beta)]}
  (cond
    (map? (:exact-table step))
    (let [table-check (record-values/check-exact-table step (:exact-table step))
          beta-positive (pos? (:beta0 step))
          errors (if beta-positive (:errors table-check)
                     (conj (:errors table-check) {:part :beta0_pos}))]
      {:valid (empty? errors) :kind :exact :errors errors})

    (and (contains? step :up) (vector? (:zero-excluded-cells step))
         (map? (:far-witness step)))
    (assoc (check-walk-within step (walk-from-step step) delta-beta) :kind :walk)

    :else {:valid false :kind :missing
           :errors [{:part :precision_cert_present}]}))


(defn- at-step [errors index i result]
  {:pre [(vector? errors) (integer? index) (integer? i) (<= 0 i (count errors))
         (vector? result)]
   :decreases (-' (count errors) i)}
  (if (= i (count errors))
    result
    (recur errors index (inc' i) (conj result (assoc (get errors i) :step index)))))

(defn- check-steps [steps delta-beta i checks brackets errors]
  {:pre [(vector? steps) (exact-rational? delta-beta) (integer? i) (<= 0 i (count steps))
         (vector? checks) (vector? brackets) (vector? errors)]
   :decreases (-' (count steps) i)}
  (if (= i (count steps))
    {:valid (empty? errors) :errors errors :step-checks checks :bracket-report brackets}
    (let [step (get steps i)]
      (if (nil? step)
        (recur steps delta-beta (inc' i) checks brackets errors)
        (let [check (step-certificate step delta-beta)
              faults (at-step (:errors check) i 0 [])
              computed (:bracket check)
              stored (get-in step [:precision :beta-bracket])
              report (if (= :walk (:kind check))
                       {:step i :computed computed :stored stored :matches (= computed stored)}
                       {:step i :kind (:kind check)})]
          (recur steps delta-beta (inc' i)
                 (conj checks (assoc check :step i :errors faults))
                 (conj brackets report) (into errors faults)))))))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.certOk"} check-certificates
  "Check every present step at the supplied width. Cached brackets are diagnostic."
  [steps delta-beta]
  {:pre [(vector? steps)]}
  (if (and (exact-rational? delta-beta) (>= delta-beta 0))
    (check-steps steps delta-beta 0 [] [] [])
    {:valid false :errors [{:part :delta_beta_nonneg :recorded delta-beta}]
     :step-checks [] :bracket-report []}))
