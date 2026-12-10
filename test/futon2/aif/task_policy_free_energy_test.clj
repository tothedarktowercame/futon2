(ns futon2.aif.task-policy-free-energy-test
  "R14 steps 1-2 (PLAN-R14-precision.md): every task candidate keeps its
  predicted ending-class distribution q_pi(o), and consuming an observed
  ending records F_pi = -ln q_pi(o_observed) per candidate (Parr 2022 B.4)."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-select-test :as outer-select-test]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.task-policy-free-energy :as policy-f]))

(clojure.test/use-fixtures :each menu-fixture/with-fixture-constructor)

(def makeup-sha (apply str (repeat 64 "a")))
(def run-id "2026-12-10-r14-f-test")

(def cascade-row
  (let [row {:id :c-a :readme-cascade "fixture" :units [] :edges []
             :steps [:ready-gate]}]
    (assoc row :digest (outer-state/replayed-cascade-digest row))))

(def two-candidate-selection
  "A pinned selection with two scored candidates: e-a predicts :focused at
  4/5, e-b at 1/20. Stopping predicts :stop-the-line."
  {:makeup/sha256 makeup-sha
   :cascade-id :c-a :cascade-digest (:digest cascade-row)
   :cascades [cascade-row]
   :benefit-entries [{:entry-id "e-a" :cascade-id :c-a
                      :ending-prediction {:focused 4/5 :unrelated 1/5}}
                     {:entry-id "e-b" :cascade-id :c-b
                      :ending-prediction {:focused 1/20 :unrelated 19/20}}]
   :abstention {:prediction {:trajectory {:status :ok
                                          :ending-prediction {:stop-the-line 1}}}}})

(defn- consume [ending-class]
  (let [pending {:run-id run-id :selection two-candidate-selection}
        state {:schema outer-state/state-schema :makeup/sha256 makeup-sha
               :click-count 3 :pending pending}]
    (outer-state/consume-observation
     {:makeup/sha256 makeup-sha} state pending {:observed :fixture}
     {:status :ready :run-id run-id :record-pin "pin" :ending-class ending-class})))

(defn- close? [a b] (< (Math/abs (- (double a) (double b))) 1e-12))

(deftest f-per-candidate-from-the-observed-ending
  (let [{:keys [status receipt]} (consume :focused)
        pf (:policy-free-energy receipt)
        by (:by-candidate pf)]
    (is (= :applied status))
    (is (= :computed (:status pf)))
    (is (= #{"e-a" "e-b" :stopping} (set (keys by))) "keyed by candidate id")
    (is (close? (- (Math/log 0.8)) (get-in by ["e-a" :F])))
    (is (close? (- (Math/log 0.05)) (get-in by ["e-b" :F])))
    (is (= 4/5 (get-in by ["e-a" :q-observed])))
    (is (= 1/20 (get-in by ["e-b" :q-observed])))
    (is (= :focused (get-in by ["e-a" :ending-class])))
    (testing "q = 0 is F = +inf, typed, not clipped"
      (is (= {:status :observation-impossible-under-policy :cascade-id :stopping
              :F :infinite :q-observed 0 :ending-class :focused}
             (get by :stopping))))
    (testing "the receipt digest still covers the receipt"
      (is (string? (:sha256 receipt))))))

(deftest a-different-ending-gives-different-f
  ;; The same selection, the other ending: the values follow the ending.
  (let [by (get-in (consume :unrelated) [:receipt :policy-free-energy :by-candidate])]
    (is (close? (- (Math/log 0.2)) (get-in by ["e-a" :F])))
    (is (close? (- (Math/log 0.95)) (get-in by ["e-b" :F])))))

(deftest not-yet-evaluated-writes-no-f
  (testing "the pure function writes no F term and says the ending was unevaluated"
    (let [pf (policy-f/policy-free-energy two-candidate-selection :not-yet-evaluated)]
      (is (= :ending-unevaluated (:status pf)))
      (is (= :not-yet-evaluated (:ending-class pf)))
      (is (not (contains? pf :by-candidate)))))
  (testing "consumption refuses the unevaluated ending before any receipt"
    (let [e (try (consume :not-yet-evaluated) nil
                 (catch clojure.lang.ExceptionInfo e (ex-data e)))]
      (is (= :outer-ending-unclassified (:kind e))))))

(deftest terminal-classes-agree-with-outer-state
  (is (= outer-state/terminal-ending-classes policy-f/terminal-ending-classes)))

(deftest selection-without-ending-prediction-is-typed
  (let [legacy (-> two-candidate-selection
                   (update :benefit-entries (fn [es] (mapv #(dissoc % :ending-prediction) es)))
                   (assoc-in [:abstention :prediction :trajectory]
                             {:status :ok :trajectory-digest "d" :steps 2}))
        by (:by-candidate (policy-f/policy-free-energy legacy :focused))]
    (is (every? #(= :no-ending-prediction (:status %)) (vals by)))
    (is (not-any? #(contains? % :F) (vals by)))))

(deftest selection-record-round-trips-with-q-for-every-candidate
  (let [r (outer-select/select outer-select-test/base-makeup
                               outer-select-test/base-state
                               outer-select-test/base-observation)
        dist? (fn [q] (and (map? q) (seq q)
                           (< (Math/abs (- 1.0 (double (reduce + (vals q))))) 1e-12)))
        dir (.toFile (java.nio.file.Files/createTempDirectory
                      "r14-f-round-trip" (make-array java.nio.file.attribute.FileAttribute 0)))
        makeup-file (io/file dir "makeup.edn")
        _ (spit makeup-file (pr-str {:schema :wm/outer-makeup-v1
                                     :c-kit {:focused 55/100 :related 35/100 :unrelated 5/100
                                             :stop-the-line 5/100 :not-yet-evaluated 0}
                                     :kappa 100
                                     :state-kit {:ready {:doable 3 :blocked 1}
                                                 :not-ready {:doable 1 :blocked 3}
                                                 :undetermined {:doable 1 :blocked 1}}
                                     :gain-kit {:none 1 :one 2 :several 3}
                                     :eta-c 1 :omega-c 9/10 :eta-state 1 :omega-state 9/10
                                     :eta-gain 1 :omega-gain 9/10 :default-reach 1/2}))
        makeup (outer-state/load-makeup makeup-file)
        path (io/file dir "state.edn")
        state (assoc (outer-state/init-state makeup) :pending {:run-id run-id :selection r})
        _ (outer-state/write-state! path state)
        back (get-in (outer-state/read-state makeup path) [:pending :selection])]
    (is (= {:status :chosen} (:outcome r)))
    (testing "q_pi(o) is present for every candidate, stopping included"
      (is (seq (:benefit-entries r)))
      (doseq [e (:benefit-entries r)]
        (is (dist? (:ending-prediction e)) (pr-str (:entry-id e))))
      (doseq [c (:cascades r)]
        (is (dist? (get-in c [:prediction :trajectory :ending-prediction])) (pr-str (:id c))))
      (is (dist? (get-in r [:abstention :prediction :trajectory :ending-prediction]))))
    (testing "the record reads back equal, q_pi(o) included"
      (is (= r back))
      (is (= (mapv :ending-prediction (:benefit-entries r))
             (mapv :ending-prediction (:benefit-entries back)))))
    (testing "F is computable for every candidate of the read-back record"
      (let [ending (first (keys (:ending-prediction (first (:benefit-entries back)))))
            by (:by-candidate (policy-f/policy-free-energy back ending))]
        (is (= (inc (count (:benefit-entries back))) (count by)))
        (is (every? #(contains? #{:computed :observation-impossible-under-policy} (:status %))
                    (vals by)))))))
