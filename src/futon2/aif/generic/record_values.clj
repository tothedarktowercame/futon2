(ns futon2.aif.generic.record-values
  "Shared exact representatives for rational trial records.")

(defn record-point
  "Return the exact midpoint used by the rational record; TOP-VALUE represents
  EReal top. Ratios represent Q embedded in R."
  [top-value interval]
  {:pre [(or (nil? top-value) (number? top-value)) (map? interval)]
   :post [(or (nil? %) (number? %))]}
  (if (= true (:top interval))
    top-value
    (/ (+ (:lo interval) (:hi interval)) 2)))
