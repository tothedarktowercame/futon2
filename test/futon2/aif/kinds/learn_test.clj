(ns futon2.aif.kinds.learn-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.kinds.learn :as learn]))

(def counts
  {:schema/id :wm/kind-counts-v1
   :a [[[4 2] [2 4]] [[3 3] [5 1]]]
   :c [[5 1] [2 4]]
   :d [3 1]
   :e [2 1]})
(def rates {:eta-a 1 :eta-c 1 :eta-e 1
            :omega-a 1/2 :omega-c 1/2 :omega-d 1 :omega-e 1})
(def steps
  [{:kinds [{:kind-index 0 :received? false :vector [0 0]}
            {:kind-index 1 :received? true :vector [1 0]}]
    :smoothed [3/4 1/4] :posterior [1/2 1/2]}
   {:kinds [{:kind-index 0 :received? true :vector [0 1]}
            {:kind-index 1 :received? true :vector [0 1]}]
    :smoothed [1/4 3/4] :posterior [3/4 1/4]}])

(deftest masked-learning-forgets-once-and-updates-received-cells
  (let [result (learn/advance counts steps rates)]
    (is (= :ready (:status result)))
    ;; Kind 0 received nothing at t0: its outcome 0 only forgets.
    (is (= 2 (get-in result [:after :a 0 0 0])))
    ;; Outcome 1 at t1 adds the smoothed state mass after one forgetting.
    (is (= (+ 1 1/4) (get-in result [:after :a 0 0 1])))
    (is (= [5/2 3/2] (get-in result [:after :c 0])))
    (is (= [15/4 5/4] (get-in result [:after :d])))
    (is (= [11/4 5/4] (get-in result [:after :e])))
    (is (learn/carries? result (:after result)
                        (get-in result [:receipt :after-digest])))))

(deftest replay-is-deterministic
  (is (= (learn/advance counts steps rates)
         (learn/advance counts steps rates))))

(deftest count-learning-refuses-lean-falsifiers
  (doseq [[reason c s r]
          [[:counts/schema (dissoc counts :schema/id) steps rates]
           [:counts/positivity (assoc-in counts [:a 0 0 0] 0) steps rates]
           [:counts/rates-required counts steps (dissoc rates :eta-a)]
           [:counts/rates-domain counts steps (assoc rates :omega-a 0)]
           [:counts/smoothed-dimension counts (assoc-in steps [0 :smoothed] [1]) rates]
           [:counts/posterior-dimension counts (assoc-in steps [1 :posterior] [1]) rates]
           [:counts/masked-vectors counts (assoc-in steps [0 :kinds 0 :vector] [1 0]) rates]]]
    (testing (name reason)
      (is (= reason (:reason (learn/advance c s r)))))))
