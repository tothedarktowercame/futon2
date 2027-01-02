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
    (/ (+' (:lo interval) (:hi interval)) 2)))

(defn- class-index [values value]
  {:pre [(vector? values)] :post [(or (nil? %) (int? %))]}
  (first (keep-indexed (fn [index candidate]
                         (if (= value candidate) index nil)) values)))

(defn- classify [values]
  {:pre [(vector? values)] :post [(map? %)]}
  (reduce (fn [result value]
            (let [found (class-index (:values result) value)]
              (if (some? found)
                (update result :classes conj found)
                {:values (conj (:values result) value)
                 :classes (conj (:classes result) (count (:values result)))})))
          {:values [] :classes []} values))

(defn- cell-mass [weights f-values f-classes g-classes f-index g-index]
  {:pre [(vector? weights) (vector? f-values) (vector? f-classes)
         (vector? g-classes) (int? f-index) (int? g-index)]
   :post [(number? %)]}
  (reduce (fn [total policy]
            (if (and (pos? (get weights policy))
                     (some? (get f-values policy))
                     (= f-index (get f-classes policy))
                     (= g-index (get g-classes policy)))
              (+ total (get weights policy)) total))
          0 (vec (range (count weights)))))

(defn exact-table
  "Build DarkTower.AIF.ExactTable from the record's total policy-indexed
  F, G, and E values. nil is Lean Option.none for F=top; only Live policies
  enter W."
  [step]
  {:pre [(map? step) (vector? (:E step)) (vector? (:F step))
         (vector? (:G step))]
   :post [(map? %)]}
  (let [weights (mapv :value (:E step))
        fs (mapv :value (:F step))
        gs (:G step)
        f (classify fs)
        g (classify gs)
        f-indices (vec (range (count (:values f))))
        g-indices (vec (range (count (:values g))))]
    {:f-class (:classes f) :g-class (:classes g)
     :f-value (:values f) :g-value (:values g)
     :W (mapv (fn [f-index]
                (mapv (fn [g-index]
                        (cell-mass weights fs (:classes f) (:classes g)
                                   f-index g-index))
                      g-indices))
              f-indices)}))

(defn- fin-typed?
  "The Lean types of ExactTable: fClass : Fin nP -> Fin nF,
  gClass : Fin nP -> Fin nG, fValue : Fin nF -> Option Q,
  gValue : Fin nG -> Q, W : Fin nF -> Fin nG -> Q. A table outside these
  types cannot be stated in Lean, so no conjunct is evaluated on it."
  [n-policies table]
  (let [nf (count (:f-value table))
        ng (count (:g-value table))
        index-in? (fn [n i] (and (int? i) (<= 0 i) (< i n)))]
    (and (vector? (:f-class table)) (vector? (:g-class table))
         (vector? (:f-value table)) (vector? (:g-value table))
         (vector? (:W table))
         (= n-policies (count (:f-class table)))
         (= n-policies (count (:g-class table)))
         (every? (fn [i] (index-in? nf i)) (:f-class table))
         (every? (fn [i] (index-in? ng i)) (:g-class table))
         (= nf (count (:W table)))
         (every? (fn [row] (and (vector? row) (= ng (count row)))) (:W table)))))

(defn ^{:spec/lean "DarkTower.AIF.ExactRouteRecord.Valid"} check-exact-table
  "Transcribe every conjunct of ExactRouteRecord.Valid
  (RationalPrecisionExact.lean:72-79). W_cellMass recomputes cellMass
  (:66-69) from the TABLE's own fClass/gClass, as Lean does; it is not a
  comparison with exact-table's labelling, so any consistent relabelling of
  classes is accepted and a relabelling that leaves W behind is refused.
  A table outside the ExactTable types gives the single error :fin_typing."
  [step table]
  {:pre [(map? step) (map? table)] :post [(map? %) (boolean? (:valid %))]}
  (let [weights (mapv :value (:E step))
        fs (mapv :value (:F step))
        gs (:G step)
        policies (vec (range (count weights)))]
    (if-not (fin-typed? (count weights) table)
      {:valid false :parts {:fin_typing false} :errors [{:part :fin_typing}]}
      (let [f-indices (vec (range (count (:f-value table))))
            g-indices (vec (range (count (:g-value table))))
            parts {:E_nonneg (every? (fn [weight] (>= weight 0)) weights)
                   :F_class (every? (fn [policy]
                                       (= (get fs policy)
                                          (get (:f-value table)
                                               (get (:f-class table) policy)))) policies)
                   :G_class (every? (fn [policy]
                                       (= (get gs policy)
                                          (get (:g-value table)
                                               (get (:g-class table) policy)))) policies)
                   :W_cellMass (every?
                                (fn [k]
                                  (every?
                                   (fn [g]
                                     (= (get-in table [:W k g])
                                        (cell-mass weights fs (:f-class table)
                                                   (:g-class table) k g)))
                                   g-indices))
                                f-indices)
                   :minors (every?
                            (fn [k]
                              (every?
                               (fn [k-prime]
                                 (every?
                                  (fn [g]
                                    (every?
                                     (fn [g-prime]
                                       (= (* (get-in table [:W k g])
                                             (get-in table [:W k-prime g-prime]))
                                          (* (get-in table [:W k g-prime])
                                             (get-in table [:W k-prime g]))))
                                     g-indices))
                                  g-indices))
                               f-indices))
                            f-indices)
                   :finite_row (some? (first
                                        (filterv
                                         (fn [k]
                                           (and (some? (get (:f-value table) k))
                                                (some? (first (filterv
                                                               (fn [mass] (pos? mass))
                                                               (get (:W table) k))))))
                                         f-indices)))
                   :beta_eq (= (:beta step) (:beta0 step))}
            errors (reduce (fn [result part]
                             (if (get parts part) result (conj result {:part part})))
                           [] [:E_nonneg :F_class :G_class :W_cellMass :minors
                               :finite_row :beta_eq])]
        {:valid (empty? errors) :parts parts :errors errors}))))
