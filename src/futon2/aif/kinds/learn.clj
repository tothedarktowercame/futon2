(ns futon2.aif.kinds.learn
  "Exact per-kind Dirichlet updates and trial-to-trial carry receipts."
  (:require [futon2.aif.action-identity :as identity]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def counts-schema :wm/kind-counts-v1)
(def carry-schema :wm/kinds-carry-v1)

(defn- refusal [reason & [detail]]
  (merge {:status :refused :reason reason} detail))
(defn- matrix-shape [m] [(count m) (mapv count m)])
(defn- positive-tree? [x]
  (if (sequential? x) (every? positive-tree? x) (and (number? x) (pos? x))))
(defn- nonnegative-tree? [x]
  (if (sequential? x) (every? nonnegative-tree? x) (and (number? x) (not (neg? x)))))
(defn- same-count-shape? [a b]
  (and (= (count a) (count b))
       (every? true? (map (fn [x y] (= (matrix-shape x) (matrix-shape y))) a b))))

(defn- kind-row [step m]
  (nth (:kinds step) m nil))

(defn advance
  "Apply KindCountsValid's learning equations once to a stopped trial.
  COUNTS stores :a [kind][state][outcome], :c [kind][outcome], :d [state],
  :e [policy]. STEPS store masked vectors, smoothed states and posterior."
  [counts steps rates]
  (let [{:keys [eta-a eta-c eta-e omega-a omega-c omega-d omega-e]} rates
        a (:a counts) c (:c counts) d (:d counts) e (:e counts)
        stop-step (last steps)
        first-step (first steps)
        rate-values [eta-a eta-c eta-e omega-a omega-c omega-d omega-e]]
    (cond
      (not= counts-schema (:schema/id counts)) (refusal :counts/schema)
      (or (empty? steps) (not-every? map? steps)) (refusal :counts/steps)
      (not (and (positive-tree? a) (positive-tree? c)
                (positive-tree? d) (nonnegative-tree? e)))
      (refusal :counts/positivity)
      (not-every? number? rate-values) (refusal :counts/rates-required)
      (or (some neg? [eta-a eta-c eta-e])
          (some #(not (<= 0 % 1)) [omega-a omega-c omega-d omega-e])
          (some zero? [omega-a omega-c omega-d omega-e]))
      (refusal :counts/rates-domain)
      (not-every? #(= (count (:smoothed %)) (count d)) steps)
      (refusal :counts/smoothed-dimension)
      (not= (count (:posterior stop-step)) (count e))
      (refusal :counts/posterior-dimension)
      :else
      (let [n-k (count a)
            rows-valid?
            (every?
             true?
             (for [step steps m (range n-k)
                   :let [row (kind-row step m)
                         expected (count (get c m))]]
               (and row (= m (:kind-index row))
                    (= expected (count (:vector row)))
                    (if (:received? row)
                      (every? #(and (number? %) (not (neg? %))) (:vector row))
                      (every? zero? (:vector row))))))]
        (if-not rows-valid?
          (refusal :counts/masked-vectors)
          (let [a-after
                (mapv (fn [m]
                        (mapv (fn [s]
                                (mapv (fn [o]
                                        (+ (* omega-a (get-in a [m s o]))
                                           (* eta-a
                                              (reduce + 0
                                                      (map (fn [step]
                                                             (* (get-in step [:kinds m :vector o])
                                                                (get-in step [:smoothed s])))
                                                           steps)))))
                                      (range (count (get-in a [m s])))))
                              (range (count (get a m)))))
                      (range n-k))
                c-after
                (mapv (fn [m]
                        (mapv (fn [o]
                                (+ (* omega-c (get-in c [m o]))
                                   (* eta-c
                                      (reduce + 0
                                              (map #(get-in % [:kinds m :vector o]) steps)))))
                              (range (count (get c m)))))
                      (range n-k))
                d-after (mapv #(+ (* omega-d %1) %2) d (:smoothed first-step))
                e-after (mapv #(+ (* omega-e %1) (* eta-e %2)) e (:posterior stop-step))
                after {:schema/id counts-schema :a a-after :c c-after
                       :d d-after :e e-after}]
            {:status :ready
             :before counts :after after
             :receipt {:schema/id carry-schema
                       :before-digest (identity/digest counts)
                       :after-digest (identity/digest after)
                       :step-count (count steps)
                       :rates rates}}))))))

(defn carries?
  "True exactly when NEXT begins with the previous after tables and names the
  predecessor digest."
  [advance-result next-counts predecessor-digest]
  (and (= :ready (:status advance-result))
       (= (:after advance-result) next-counts)
       (= (get-in advance-result [:receipt :after-digest]) predecessor-digest)
       (same-count-shape? (:a next-counts) (get-in advance-result [:after :a]))))
