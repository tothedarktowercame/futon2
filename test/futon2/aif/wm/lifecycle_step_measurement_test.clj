(ns futon2.aif.wm.lifecycle-step-measurement-test
  "A07: pure offline measurement of supplied Agency job usage for one step."
  (:require [clojure.test :refer [deftest is testing]]))

(def ^:private impl
  (delay
    (try
      (requiring-resolve 'futon2.aif.wm.lifecycle-step-measurement/measure-step)
      (catch java.io.FileNotFoundException _ nil))))

(defn- measure [jobs]
  (if-let [f @impl] (f jobs) {:status :refused :reason :unimplemented}))

(defn- job
  ([id lane total]
   {:job/id id :step/id "run-7/step-2" :lane lane :usage {:total-tokens total}})
  ([id lane input output]
   {:job/id id :step/id "run-7/step-2" :lane lane
    :usage {:input-tokens input :output-tokens output}}))

(deftest buckets-every-adjacent-boundary
  (doseq [[n bucket] [[0 :low] [99999 :low] [100000 :medium]
                      [299999 :medium] [300000 :high] [999999 :high]
                      [1000000 :overBudget] [1000001 :overBudget]]]
    (let [result (measure [(job (str "job-" n) :author n)])]
      (is (= :measured (:status result)) (str n))
      (is (= n (:step/tokens result)) (str n))
      (is (= bucket (:cost-bucket result)) (str n)))))

(deftest provider-total-is-exact-and-has-priority
  (let [j (assoc (job "job-author" :author 17)
                 :usage {:total-tokens 17 :input-tokens 1000 :output-tokens 2000
                         :cached-input-tokens 900})
        result (measure [j])
        receipt (first (get-in result [:receipts :author]))]
    (is (= 17 (:step/tokens result)))
    (is (= {:source :provider-total :total-tokens 17} (:usage receipt)))
    (is (= "job-author" (:job/id receipt)))))

(deftest derives-exact-input-plus-output-and-groups-lanes
  (let [huge 9223372036854775807N
        result (measure [(job "a" :author huge 2)
                         (job "j" :judge 3 4)
                         (job "i" :instrument 5 6)])]
    (is (= (+ huge 20) (:step/tokens result)))
    (is (= :overBudget (:cost-bucket result)))
    (is (= #{:author :judge :instrument} (set (keys (:receipts result)))))
    (is (= {:source :input+output :input-tokens huge :output-tokens 2
            :total-tokens (+ huge 2)}
           (get-in result [:receipts :author 0 :usage])))))

(deftest missing-and-malformed-usage-refuse
  (testing "missing is not zero"
    (is (= :usage/missing (:reason (measure [(dissoc (job "a" :author 1) :usage)])))))
  (doseq [usage [{:total-tokens -1}
                 {:total-tokens 1.0 :input-tokens 2 :output-tokens 3}
                 {:input-tokens 2}
                 {:input-tokens 2 :output-tokens -1}]]
    (is (= :usage/invalid
           (:reason (measure [(assoc (job "a" :author 1) :usage usage)]))))))

(deftest duplicate-and-cross-lane-job-refuse
  (is (= :duplicate-lane-job
         (:reason (measure [(job "same" :author 1) (job "same" :author 2)]))))
  (is (= :cross-lane-job-reuse
         (:reason (measure [(job "same" :author 1) (job "same" :judge 2)])))))

(deftest mixed-step-and-shape-refuse
  (is (= :mixed-steps
         (:reason (measure [(job "a" :author 1)
                            (assoc (job "j" :judge 2) :step/id "other/step")]))))
  (doseq [jobs [[] [(assoc (job "a" :author 1) :lane :other)]
                [(assoc (job "a" :author 1) :job/id "")]
                [(assoc (job "a" :author 1) :step/id nil)]]]
    (is (= :invalid-jobs (:reason (measure jobs))))))

(deftest above-boundary-is-observed-not-capped
  (let [result (measure [(job "large" :instrument 8566426)])]
    (is (= :measured (:status result)))
    (is (= 8566426 (:step/tokens result)))
    (is (= :overBudget (:cost-bucket result)))
    (is (= [:instrument] (vec (keys (:receipts result)))))))
