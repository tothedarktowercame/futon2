(ns futon2.aif.wm.lifecycle-claim-belief-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-claim-belief :as claim]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as fixture]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-hole-observation-test :as copies]))

(defn- by-hand [q r verdict]
  (let [yes (if (= verdict :passing-witness) (* q r) (* q (- 1 r)))
        no (if (= verdict :passing-witness) (* (- 1 q) (- 1 r)) (* (- 1 q) r))]
    (when (pos? (+ yes no))
      (/ yes (+ yes no)))))

(defn value-table [table pin dispatch]
  (vec
   (for [q [0 1/4 1/2 1]
         r [3/5 9/10 1]
         verdict [:passing-witness :recorded-mismatch]
         :let [seen (-> fixture/passing
                        (assoc :value verdict)
                        (assoc-in [:instrument :reliability] r))
               checked (observation/read-observation table pin dispatch seen)]]
     {:prior q :reliability r :value verdict
      :lean (by-hand q r verdict)
      :result (claim/claim-posterior q checked)})))

(deftest exact-bayes-claim
  (copies/with-dispatch
    (fn [table pin dispatch]
      (let [rows (value-table table pin dispatch)]
        (is (= 24 (count rows)))
        (doseq [{:keys [prior reliability value lean result]} rows]
          (testing (str [prior reliability value])
            (is (= (if (nil? lean)
                     {:status :refused :reason :impossible-observation :hole-id "A9"}
                     {:status :ok :prior prior :posterior lean :hole-id "A9"})
                   result)))))
      (let [q (:belief (first (filter #(= "A9" (:id %)) (:holes table))))]
        (is (= 1/2 q))
        (is (= 9/10 (:posterior (claim/claim-posterior q
                                   (observation/read-observation table pin dispatch fixture/passing)))))
        (is (= 1/10 (:posterior (claim/claim-posterior q
                                   (observation/read-observation table pin dispatch fixture/mismatch)))))))))

(deftest cost-does-not-enter-the-claim
  (copies/with-dispatch
    (fn [table pin dispatch]
      (doseq [seen [fixture/passing fixture/mismatch]]
        (let [results (for [tokens (vals fixture/tokens-by-cost)]
                        (claim/claim-posterior
                         1/4 (observation/read-observation table pin dispatch (assoc seen :tokens tokens))))]
          (is (every? #(= :ok (:status %)) results))
          (is (apply = results)))))))

(deftest transition-changes-only-the-observed-id
  (copies/with-dispatch
    (fn [table pin dispatch]
      (let [checked (observation/read-observation table pin dispatch fixture/passing)
            before (into {} (keep (fn [{:keys [id belief]}] (when belief [id belief])) (:holes table)))
            after (assoc before "A9" 9/10)]
        (is (claim/claim-transition? before after checked))
        (is (false? (claim/claim-transition? before (assoc after "A4" 1/4) checked)))
        (is (false? (claim/claim-transition? before (dissoc after "A1") checked)))
        (is (false? (claim/claim-transition? before (assoc after "new" 0) checked)))
        (is (false? (claim/claim-transition? before (update after "A9" + 1/1000000000000) checked)))
        (is (false? (claim/claim-transition? before (assoc before "A4" 9/10) checked)))
        (is (false? (claim/claim-transition? (dissoc before "A9") (dissoc after "A9") checked)))
        (is (false? (claim/claim-transition? (assoc before "A4" 2) (assoc after "A4" 2) checked)))))))

(deftest refuses-missing-invalid-and-unchecked-inputs
  (copies/with-dispatch
    (fn [table pin dispatch]
      (let [checked (observation/read-observation table pin dispatch fixture/passing)
            missing (first (remove :belief (:holes table)))]
        (is (= :no-hole-belief (:reason (claim/claim-posterior (:belief missing) checked))))
        (doseq [q [-1/4 5/4 0.5]]
          (is (= :invalid-hole-belief (:reason (claim/claim-posterior q checked)))))
        (doseq [unchecked [fixture/passing (with-meta checked nil)
                           (assoc-in checked [:observation :instrument :reliability] 1/2)
                           (assoc checked :index 6)]]
          (is (= :unchecked-observation (:reason (claim/claim-posterior 1/2 unchecked)))))
        (doseq [[seen reason] [[(dissoc fixture/passing :instrument) :invalid-instrument]
                               [(assoc fixture/passing :hole-id "A4") :wrong-hole]]]
          (let [refused (observation/read-observation table pin dispatch seen)]
            (is (= reason (:reason refused)))
            (is (identical? refused (claim/claim-posterior 1/2 refused)))
            (is (false? (claim/claim-transition? {"A9" 1/2} {"A9" 9/10} refused)))))))))
