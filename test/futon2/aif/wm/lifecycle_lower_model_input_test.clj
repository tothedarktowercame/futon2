(ns futon2.aif.wm.lifecycle-lower-model-input-test
  "A06 / WM-P2 tests: exact counted lower model input from declared counts."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]))

(defn- lower-model-input [declarations]
  ;; Red-stage seam: assertions must run before the implementation exists.
  (if (io/resource "futon2/aif/wm/lifecycle_lower_model_input.clj")
    ((requiring-resolve 'futon2.aif.wm.lifecycle-lower-model-input/lower-model-input)
     declarations)
    {:status :implementation-missing}))

(defn- make-model [model-input]
  ((requiring-resolve 'futon2.aif.generic.model/make-model) model-input))

;; --- Prepared literal declarations (asymmetric, exact rationals only) ---

(def ^:private states
  [[:holds :probed] [:holds :not-probed] [:fails :probed] [:fails :not-probed]])

;; Deliberately not sorted: the declared order is the authority.
(def ^:private observations
  [[:passing-witness :low] [nil :over-budget] [:recorded-mismatch :medium]
   [nil :low] [:passing-witness :high] [:recorded-mismatch :over-budget]
   [:passing-witness :medium] [nil :high] [:recorded-mismatch :low]
   [:passing-witness :over-budget] [nil :medium] [:recorded-mismatch :high]])

(def ^:private actions [:attempt :return-to-operator])

(def ^:private counts
  {:instrument {:holds {:passing-witness 3 :recorded-mismatch 1}
                :fails {:passing-witness 1 :recorded-mismatch 2}}
   :attempt-cost {:low 2 :medium 3 :high 5 :over-budget 7}
   :return-cost {:low 1 :medium 2 :high 3 :over-budget 4}
   :leak 1/10
   :preference (zipmap observations [5 1 9 2 7 12 6 3 10 8 4 11])
   ;; Raw D counts differ from the handed prior on purpose.
   :d (zipmap states [5 1 2 8])
   :e {[[:attempt]] 3 [[:return-to-operator]] 1}})

(def ^:private rates
  {:eta-a 1/2 :eta-c 1/3 :eta-e 1/4
   :omega-a 1 :omega-c 1/2 :omega-d 3/4 :omega-e 1})

(def ^:private declarations
  {:counts counts
   :handed-prior 3/4
   :rates rates
   :beta-prior 1
   :order {:states states :observations observations :actions actions}})

(defn- obs-index [obs] (.indexOf observations obs))

(deftest builds-exact-model-input
  (let [{:keys [status input]} (lower-model-input declarations)]
    (is (= :ok status))
    (testing "declared supports and horizon pass through in declared order"
      (is (= states (:states input)))
      (is (= observations (:observations input)))
      (is (= actions (:actions input)))
      (is (= 1 (:horizon input))))
    (testing "A rows are per-state normalized instrument×cost / leak / return rows"
      (is (= 4 (count (:A input))))
      (is (every? #(= 12 (count %)) (:A input)))
      (is (every? #(= 1 (reduce + %)) (:A input)))
      ;; (holds,probed): [pw :low] = 3*2 = 6; row sum = 4*(1/10) + 4*(3+1)*? see control
      (let [row-sum (+ (* 4 1/10) (* 3 (+ 2 3 5 7)) (* 1 (+ 2 3 5 7)))]
        (is (= (/ 6 row-sum) (get-in input [:A 0 (obs-index [:passing-witness :low])])))
        (is (= (/ 1/10 row-sum) (get-in input [:A 0 (obs-index [nil :over-budget])]))))
      ;; (fails,not-probed): [nil :medium] = returnCost 2; [pw *] = leak
      (let [row-sum (+ (+ 1 2 3 4) (* 8 1/10))]
        (is (= (/ 2 row-sum) (get-in input [:A 3 (obs-index [nil :medium])])))
        (is (= (/ 1/10 row-sum) (get-in input [:A 3 (obs-index [:passing-witness :high])])))))
    (testing "B is the fixed intended-successor table with leak, normalized"
      (is (= 2 (count (:B input))))
      (doseq [table (:B input)]
        (is (every? #(= 4 (count %)) table))
        (is (every? #(= 1 (reduce + %)) table)))
      ;; attempt from (holds,probed): intended (holds,probed) = 10/13, leak 1/13
      (is (= [10/13 1/13 1/13 1/13] (get-in input [:B 0 0])))
      ;; return from (fails,probed): intended (fails,not-probed)
      (is (= [1/13 1/13 1/13 10/13] (get-in input [:B 1 2]))))
    (testing "C is the normalized preference row at steps 0 and 1"
      (let [total (reduce + (map (:preference counts) observations))
            expected (mapv #(/ (get (:preference counts) %) total) observations)]
        (is (= [expected expected] (:C input)))))
    (testing "handed D from b on not-probed truth states, raw D retained"
      (is (= [0 3/4 0 1/4] (:D input)))
      (is (= [0 3/4 0 1/4] (:handed-D input)))
      (is (= [5 1 2 8] (get-in input [:counts-source :d])))
      (is (not= (get-in input [:counts-source :d]) (:D input))))
    (testing "E is canonical policy order with declared weights"
      (is (= {:policies [[0] [1]] :weights [3 1]} (:E input))))
    (testing "exact beta prior and delta-beta"
      (is (= 1 (:beta-prior input)))
      (is (= 1/4096 (:delta-beta input))))
    (testing "provenance rows are kept"
      (is (= rates (:rates input)))
      (is (= :repeat-last (:preference-extension input))))
    (testing "the pure generic input contract accepts the value"
      (is (= :ok (:status (make-model (dissoc input :rates :counts-source))))))))

(deftest refuses-unsigned-or-inexact-counts
  (testing "a double is inexact, never rounded"
    (is (= :unsigned-count
           (:reason (lower-model-input (assoc-in declarations
                                                 [:counts :attempt-cost :low] 2.0))))))
  (testing "zero leak is unsigned"
    (is (= :unsigned-count
           (:reason (lower-model-input (assoc-in declarations [:counts :leak] 0))))))
  (testing "a missing preference cell is not defaulted"
    (let [result (lower-model-input
                  (update-in declarations [:counts :preference]
                             dissoc [nil :over-budget]))]
      (is (= :unsigned-count (:reason result)))
      (is (= [nil :over-budget] (get-in result [:detail :key])))))
  (testing "a zero raw D count is unsigned even with a valid handed prior"
    (is (= :unsigned-count
           (:reason (lower-model-input
                     (assoc-in declarations [:counts :d] (zipmap states [5 0 2 8]))))))))

(deftest refuses-broken-order-bijection
  (testing "eleven observations"
    (is (= :invalid-order
           (:reason (lower-model-input
                     (assoc-in declarations [:order :observations]
                               (vec (drop 1 observations))))))))
  (testing "a duplicate state is not a bijection"
    (is (= :invalid-order
           (:reason (lower-model-input
                     (assoc-in declarations [:order :states]
                               (assoc states 3 (first states))))))))
  (testing "an off-domain action"
    (is (= :invalid-order
           (:reason (lower-model-input
                     (assoc-in declarations [:order :actions] [:attempt :halt])))))))

(deftest refuses-bad-handed-prior
  (doseq [[label bad] [["absent" ::absent]
                       ["above one" 5/4]
                       ["negative" -1/2]
                       ["inexact" 0.75]]]
    (testing label
      (let [decl (if (= ::absent bad)
                   (dissoc declarations :handed-prior)
                   (assoc declarations :handed-prior bad))]
        (is (= :invalid-handed-prior (:reason (lower-model-input decl))))))))

(deftest refuses-bad-rates-and-beta
  (testing "a missing rate"
    (is (= :invalid-rates
           (:reason (lower-model-input
                     (update declarations :rates dissoc :omega-d))))))
  (testing "omega outside (0,1]"
    (is (= :invalid-rates
           (:reason (lower-model-input
                     (assoc-in declarations [:rates :omega-c] 0))))))
  (testing "negative eta"
    (is (= :invalid-rates
           (:reason (lower-model-input
                     (assoc-in declarations [:rates :eta-a] -1))))))
  (testing "inexact or zero beta prior"
    (doseq [bad [0 0.5]]
      (is (= :invalid-beta-prior
             (:reason (lower-model-input (assoc declarations :beta-prior bad))))))))
