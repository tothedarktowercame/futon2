(ns futon2.aif.wm.lifecycle-step-measurement
  "A07: pure, offline token measurement for supplied Agency jobs from one step.

  This observes usage already present in records. It performs no provider I/O,
  authentication, accounting, persistence, independence inference, or cap.")

(def ^:private lanes #{:author :judge :instrument})

(defn- refusal [reason & [detail]]
  (cond-> {:status :refused :reason reason}
    detail (assoc :detail detail)))

(defn- exact-natural? [x]
  (and (integer? x) (not (neg? x))))

(defn- job-shape? [job]
  (and (map? job)
       (string? (:job/id job)) (not-empty (:job/id job))
       (string? (:step/id job)) (not-empty (:step/id job))
       (contains? lanes (:lane job))))

(defn- normalized-usage [usage]
  (cond
    (not (map? usage))
    (refusal :usage/missing)

    (contains? usage :total-tokens)
    (if (exact-natural? (:total-tokens usage))
      {:source :provider-total :total-tokens (:total-tokens usage)}
      (refusal :usage/invalid {:field :total-tokens}))

    (or (contains? usage :input-tokens) (contains? usage :output-tokens))
    (if (and (exact-natural? (:input-tokens usage))
             (exact-natural? (:output-tokens usage)))
      {:source :input+output
       :input-tokens (:input-tokens usage)
       :output-tokens (:output-tokens usage)
       :total-tokens (+ (:input-tokens usage) (:output-tokens usage))}
      (refusal :usage/invalid {:fields [:input-tokens :output-tokens]}))

    :else
    (refusal :usage/missing)))

(defn- duplicate-outcome [jobs]
  (some (fn [[job-id records]]
          (when (< 1 (count records))
            (if (= 1 (count (set (map :lane records))))
              (refusal :duplicate-lane-job {:job/id job-id :lane (:lane (first records))})
              (refusal :cross-lane-job-reuse
                       {:job/id job-id :lanes (set (map :lane records))}))))
        (group-by :job/id jobs)))

(defn- bucket [tokens]
  (cond
    (< tokens 100000) :low
    (< tokens 300000) :medium
    (< tokens 1000000) :high
    :else :overBudget))

(defn measure-step
  "Measure a nonempty supplied collection of uniquely keyed jobs for one step.

  Returns a typed refusal, or {:status :measured, :step/id, :step/tokens,
  :cost-bucket, :receipts}. Receipt groups exist only for supplied lanes."
  [jobs]
  (cond
    (or (not (sequential? jobs)) (empty? jobs) (some #(not (job-shape? %)) jobs))
    (refusal :invalid-jobs)

    :else
    (or
     (duplicate-outcome jobs)
     (when (< 1 (count (set (map :step/id jobs))))
       (refusal :mixed-steps {:step/ids (set (map :step/id jobs))}))
     (let [measured (mapv (fn [job]
                            (let [usage (normalized-usage (:usage job))]
                              (if (= :refused (:status usage))
                                usage
                                {:job/id (:job/id job)
                                 :step/id (:step/id job)
                                 :lane (:lane job)
                                 :tokens (:total-tokens usage)
                                 :usage usage})))
                          jobs)]
       (or (some #(when (= :refused (:status %)) %) measured)
           (let [tokens (reduce + 0 (map :tokens measured))
                 receipts (reduce (fn [groups receipt]
                                    (update groups (:lane receipt) (fnil conj []) receipt))
                                  (array-map) measured)]
             {:status :measured
              :step/id (:step/id (first measured))
              :step/tokens tokens
              :cost-bucket (bucket tokens)
              :receipts receipts}))))))
