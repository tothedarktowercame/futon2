(ns futon2.aif.wm.lifecycle-claim-belief
  "Pure claim updates. No packet authorises writing Belief lines into mission
  files. K6 writes only the heading state and an appended Record line."
  (:require [futon2.aif.generic.belief :as belief]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]))

(defn- bounded? [q]
  (and (or (integer? q) (ratio? q)) (<= 0 q 1)))

(defn claim-posterior
  "Update the scalar prior for the checked observation's hole. The result
  names that hole. The instrument likelihood depends on the verdict alone."
  [prior checked]
  (let [{:keys [hole-id instrument value]} (:observation checked)]
    (cond
      (= :refused (:status checked)) checked
      (not (and (:observation checked) (observation/checked? checked)))
      {:status :refused :reason :unchecked-observation}
      (nil? prior) {:status :refused :reason :no-hole-belief :hole-id hole-id}
      (not (bounded? prior)) {:status :refused :reason :invalid-hole-belief :hole-id hole-id}
      :else
      (let [r (:reliability instrument)
            ;; Rows are holds and fails. The sole column is the observed verdict.
            likelihood (case value
                         :passing-witness [[r] [(- 1 r)]]
                         :recorded-mismatch [[(- 1 r)] [r]])
            posterior (belief/exact-belief-update likelihood [[1 0] [0 1]] 0
                                                  [prior (- 1 prior)])]
        (if posterior
          {:status :ok :prior prior :posterior (first posterior) :hole-id hole-id}
          {:status :refused :reason :impossible-observation :hole-id hole-id})))))

(defn claim-unchanged
  "Preserve written priors on a checked plan return or a failed attempt.
  The positive no-verdict likelihood is the same under both truths."
  [priors checked]
  (cond
    (= :refused (:status checked)) checked
    (not (and (:receipt checked) (observation/checked? checked)))
    {:status :refused :reason :unchecked-observation}
    (not (and (map? priors) (every? bounded? (vals priors))))
    {:status :refused :reason :invalid-hole-belief}
    :else {:status :ok :prior priors :posterior priors}))

(defn claim-transition?
  "Check ClaimBeliefTransition on bounded maps of written beliefs. The
  observed id must have a prior. A no-verdict cell preserves every entry."
  [before after checked]
  (if (contains? checked :receipt)
    (let [result (claim-unchanged before checked)]
      (and (= :ok (:status result)) (= after (:posterior result))))
    (let [id (get-in checked [:observation :hole-id])
          result (claim-posterior (get before id) checked)]
      (and (= :ok (:status result))
           (map? before)
           (every? bounded? (vals before))
           (= after (assoc before id (:posterior result)))))))
