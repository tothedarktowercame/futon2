(ns futon2.aif.generic.precise-record
  "Exact Clojure transcription of QTrialRecord.checkRunPrecise."
  (:require [futon2.aif.generic.precision-certificate :as certificate]
            [futon2.aif.generic.logcert :as logcert]
            [futon2.aif.generic.run-record :as run-record]))

(defn- exact-rational? [value]
  (or (integer? value) (ratio? value)))

(defn ^{:spec/lean "DarkTower.AIF.PrecisionCell"} precision-cell
  "Map an emitted cell to Lean PrecisionCell's seven fields."
  [entry]
  {:pre [(map? entry)] :post [(map? %)]}
  (certificate/precision-cell entry))

(defn ^{:spec/lean "DarkTower.AIF.PrecisionWalk"} walk-from-step
  "Map the emitted walk fields to Lean PrecisionWalk. The record's cached
  beta-bracket is deliberately not read."
  [step]
  {:pre [(map? step)] :post [(map? %)]}
  (certificate/walk-from-step step))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.walkOk"} check-walk
  "Transcribe walkOk's six named conjuncts. cellClear includes cellOk:
  positive ordered endpoints and expTaylorOk on all four Live exponent ends."
  [step walk]
  {:pre [(map? step) (map? walk)] :post [(map? %) (boolean? (:valid %))]}
  (logcert/with-exp-taylor-cache (fn [] (certificate/check-walk step walk))))

(defn ^{:spec/lean "DarkTower.AIF.QStepRecord.walkWithin"} check-walk-within
  "Add walkWithin's bracket-width conjunct to check-walk."
  [step walk delta-beta]
  {:pre [(map? step) (map? walk) (number? delta-beta)
         (exact-rational? delta-beta)]
   :post [(map? %) (boolean? (:valid %))]}
  (logcert/with-exp-taylor-cache (fn [] (certificate/check-walk-within step walk delta-beta))))

(defn ^{:spec/lean "DarkTower.AIF.QTrialRecord.checkRunPrecise"} check-run-precise
  "Transcribe QRunValidPrecise: QRunValid at the supplied δ,δl,n; nonnegative
  δβ; and certOk for every present step. :bracket-report is diagnostic only."
  [record delta delta-l n delta-beta]
  {:pre [(map? record) (number? delta) (number? delta-l) (int? n)
         (number? delta-beta) (exact-rational? delta)
         (exact-rational? delta-l) (exact-rational? delta-beta)]
   :post [(map? %) (boolean? (:valid %))]}
  (let [run-check (run-record/check-run-at record delta delta-l n)
        checks (if (= delta-beta (:delta-beta record))
                 (:precision-check run-check) nil)
        result (if checks checks
                   (logcert/with-exp-taylor-cache
                    (fn [] (certificate/check-certificates (:step record) delta-beta))))]
    (if (= :valid (:run run-check))
      (assoc result :run-check run-check)
      (assoc result :valid false :run-check run-check
             :errors (into [{:part :QRunValid}] (:errors result))))))
