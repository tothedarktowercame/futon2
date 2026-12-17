(ns futon2.aif.cascade-refinement
  "WM adapter loop for constructing a discerning cascade family.

  Active inference evaluates each supplied family.  This namespace owns the
  WM-specific response to an unresolved minimum: ask a construction policy for
  a source-pinned structural refinement, consume one declared budget unit, and
  evaluate the successor family.  It never invents a tie-breaker and never
  claims a global minimum.")

(def schema :wm/bounded-cascade-refinement-v1)

(defn- refusal [reason data]
  {:schema schema :status :refused :reason reason :detail data})

(defn run
  "Run bounded cascade construction.

  EVALUATE receives a candidate family and returns either
  `{:status :chosen :choice ... :G ...}` or
  `{:status :tie :G ... :tied-cascade-ids [...]}`. REFINE receives the tie,
  family, remaining budget and prior trail. It returns
  `{:status :refined :family successor :operation kw :receipt map}` or
  `{:status :no-legal-refinement :receipt map}`.

  Every accepted refinement must change the family and carry an operation and
  receipt.  BUDGET counts refinements, not evaluations."
  [{:keys [family budget evaluate refine]}]
  (cond
    (not (and (integer? budget) (<= 0 budget)))
    (refusal :invalid-refinement-budget {:budget budget})

    (not (fn? evaluate))
    (refusal :evaluate-port-absent {})

    (not (fn? refine))
    (refusal :refine-port-absent {})

    :else
    (loop [current family remaining budget trail []]
      (let [evaluation (evaluate current)
            observed (conj trail {:event :evaluated
                                  :remaining-budget remaining
                                  :family current
                                  :evaluation evaluation})]
        (case (:status evaluation)
          :chosen
          {:schema schema :status :chosen :choice (:choice evaluation)
           :G (:G evaluation) :family current
           :remaining-budget remaining :trail observed}

          :tie
          (if (zero? remaining)
            {:schema schema :status :budget-exhausted :tie evaluation
             :family current :remaining-budget 0 :trail observed}
            (let [result (refine {:tie evaluation :family current
                                  :remaining-budget remaining :trail observed})]
              (case (:status result)
                :no-legal-refinement
                {:schema schema :status :no-legal-refinement :tie evaluation
                 :family current :remaining-budget remaining
                 :receipt (:receipt result) :trail observed}

                :refined
                (let [successor (:family result)]
                  (cond
                    (nil? (:operation result))
                    (refusal :refinement-operation-absent {:result result :trail observed})

                    (not (map? (:receipt result)))
                    (refusal :refinement-receipt-absent {:result result :trail observed})

                    (= current successor)
                    (refusal :refinement-did-not-change-family
                             {:result result :trail observed})

                    :else
                    (recur successor (dec remaining)
                           (conj observed {:event :refined
                                           :operation (:operation result)
                                           :receipt (:receipt result)
                                           :remaining-budget (dec remaining)}))))

                (refusal :invalid-refinement-result {:result result :trail observed}))))

          (refusal :invalid-evaluation-result
                   {:evaluation evaluation :trail observed}))))))
