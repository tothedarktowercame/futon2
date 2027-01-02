(ns futon2.aif.generic.precise-record-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.logcert :as logcert]
            [futon2.aif.generic.logcert-reuse :as log-reuse]
            [futon2.aif.generic.precise-record :as precise]
            [futon2.aif.generic.record-values :as record-values]
            [futon2.aif.generic.rollout-record-test :as model-fixture]
            [futon2.aif.generic.run-record-test :as fixture]
            [futon2.aif.generic.trial :as trial]))

(defn- precise-check [record]
  (precise/check-run-precise record (:delta record) (:delta-l record)
                             (:n record) (:delta-beta record)))

(defn- run-state [mdl received fuel]
  (reduce (fn [state observation]
            (:state (trial/step fuel state observation)))
          (trial/begin mdl) received))

(defn- finish [mdl received fuel]
  (:record (trial/finish (run-state mdl received fuel))))

(def standard-observations
  [(model/received :said 0) (model/received :said 1) (model/received :said 0)])

(def fixture-records
  (delay
    [{:name :counts-switching :record (:record @fixture/counts-finished)}
     {:name :switching
      :record (finish (assoc model-fixture/switching-model
                             :record-options {:n 64 :fuel 8})
                      standard-observations 8)}
     {:name :switching-nothing
      :record (finish (assoc model-fixture/switching-model
                             :record-options {:n 64 :fuel 8})
                      [(model/received :said 0) (model/received :said 1)
                       (model/received :nothing)] 8)}
     {:name :arithmetic
      :record (finish (assoc model-fixture/arithmetic-model
                             :delta-beta 1/16
                             :record-options {:n 64 :fuel 20})
                      standard-observations 20)}]))

(defn- error-part? [check part]
  (some? (first (filterv (fn [error] (= part (:part error))) (:errors check)))))

(defn- replace-step [record index update-step]
  (update-in record [:step index] update-step))

(deftest counts-switching-record-passes-the-whole-precise-clause
  (let [record (:record @fixture/counts-finished)
        check (precise-check record)
        routes (mapv (fn [step]
                       (select-keys step [:step :up :zero-excluded-cells
                                          :far-witness :exact-table :precision]))
                     (filterv some? (:step record)))]
    (is (:valid check) (pr-str {:errors (:errors check) :routes routes}))
    (is (every? :matches (filterv (fn [item] (= :walk (:kind item)))
                                  (:bracket-report check))))))

(deftest every-run-fixture-passes-the-whole-precise-clause
  (let [summaries
        (mapv (fn [{:keys [name record]}]
                (let [check (precise-check record)]
                  (is (:valid check) (pr-str {:fixture name :errors (:errors check)}))
                  {:fixture name
                   :routes (mapv (fn [step-check]
                                   (select-keys step-check [:step :kind]))
                                 (:step-checks check))
                   :directions (mapv (fn [step]
                                       (if (contains? step :up) (:up step) nil))
                                     (filterv some? (:step record)))}))
              @fixture-records)]
    (is (= 4 (count summaries)))))

(def ^:private tight-arithmetic-record
  (delay (finish (assoc model-fixture/arithmetic-model
                        :delta-beta 1/1000 :record-options {:n 64 :fuel 20})
                 standard-observations 20)))

(deftest tight-arithmetic-walk-brackets-at-unchanged-enclosure-precision
  (let [record @tight-arithmetic-record
        step (get-in record [:step 1])
        [a b] (get-in step [:precision :beta-bracket])]
    (is (some? record) "fuel 20 must produce a record at delta-beta 1/1000")
    (is (and a b (<= (- b a) 1/1000)))
    (when record
      (let [checked (precise-check record)]
        (is (:valid checked) (pr-str (:errors checked)))))))

(deftest empty-walk-has-a-certified-degenerate-head-with-the-same-bracket
  (let [record (:record @fixture/counts-finished)
        step (get-in record [:step 1])
        head (first (:zero-excluded-cells step))
        walk (precise/walk-from-step step)
        checked (precise/check-walk step walk)]
    (is (= [(:beta0 step) (:beta0 step)] (:cell head)))
    (is (= (get-in step [:precision :beta-bracket]) (:bracket checked)))
    (is (true? (get-in checked [:parts :cells_clear])))))

(deftest final-steps-carry-valid-exact-tables
  (doseq [{:keys [name record]} @fixture-records]
    (let [stop (:stop record)
          step (get-in record [:step stop])]
      (is (contains? step :exact-table) (str name))
      (is (:valid (record-values/check-exact-table step (:exact-table step)))
          (str name)))))

(deftest no-run-fixture-leaves-an-equal-prior-step-uncertified
  (let [uncertified
        (reduce (fn [result {:keys [name record]}]
                  (reduce (fn [inner step]
                            (if (and (= :equal-prior
                                        (get-in step [:precision :convergence]))
                                     (not (contains? step :exact-table)))
                              (conj inner [name (:step step)]) inner))
                          result (filterv some? (:step record))))
                [] @fixture-records)]
    (is (= [] uncertified))))

(deftest precision-check-is-independent-of-an-enclosing-walk
  (let [record (:record @fixture/counts-finished)
        step (get-in record [:step 1])
        walk (precise/walk-from-step step)
        args (volatile! [])
        kernel logcert/exp-taylor
        expected (with-redefs [logcert/exp-taylor
                              (fn [m k p x]
                                (vswap! args conj [m k p x])
                                (kernel m k p x))]
                   (precise-check record))
        poison {:status :refused :reason :planted-producer-entry}]
    (is (:valid expected))
    (is (seq @args))
    (log-reuse/with-exp-taylor-cache
     (fn []
       (let [outer @#'log-reuse/*exp-taylor-cache*]
         (doseq [arguments @args]
           (vswap! outer assoc (apply #'log-reuse/exp-taylor-key arguments) poison))
         (is (= poison (apply log-reuse/exp-taylor (first @args))))
         (is (= expected (precise-check record)))
         (is (:valid (precise/check-walk step walk)))
         (is (:valid (precise/check-walk-within step walk (:delta-beta record)))))))))

(deftest supplied-tolerance-is-distinct-from-the-recorded-measurement
  (let [record (:record @fixture/counts-finished)
        check (fn [r delta delta-l n]
                (precise/check-run-precise r delta delta-l n (:delta-beta r)))
        wide (check record 1 (:delta-l record) (:n record))
        narrow (check record 0 (:delta-l record) (:n record))
        inflated (check (assoc record :delta 1) 1 (:delta-l record) (:n record))]
    (is (:valid wide))
    (is (= 1 (get-in wide [:run-check :delta])))
    (is (false? (:valid narrow)))
    (is (false? (:valid (check record 1 0 (:n record)))))
    (is (false? (:valid (check record 1 (:delta-l record) 1))))
    (is (false? (:valid inflated)))
    (is (some #(= :delta (:part %)) (get-in inflated [:run-check :errors])))))

(deftest precise-clause-catches-each-lean-walk-mutation
  (let [record (:record @fixture/counts-finished)
        walk-index 1
        walk-step (get-in record [:step walk-index])]
    (testing "wrong direction"
      (let [bad (assoc-in record [:step walk-index :up] (not (:up walk-step)))]
        (is (or (error-part? (precise-check bad) :cells_clear)
                (error-part? (precise-check bad) :far_clear)
                (error-part? (precise-check bad) :chain)))))
    (testing "far witness has the walk sign"
      (let [bad (assoc-in record [:step walk-index :far-witness]
                          (first (:zero-excluded-cells walk-step)))]
        (is (error-part? (precise-check bad) :far_clear))))
    (testing "delta beta is narrower than the bracket"
      (is (error-part?
           (precise/check-run-precise record (:delta record) (:delta-l record)
                                      (:n record) 0)
           :width_le_delta_beta)))
    (testing "delta beta is negative"
      (is (error-part?
           (precise/check-run-precise record (:delta record) (:delta-l record)
                                      (:n record) -1)
           :delta_beta_nonneg)))
    (testing "beta is outside Lean's bracket"
      (let [[_ hi] (get-in walk-step [:precision :beta-bracket])
            bad (assoc-in record [:step walk-index :beta] (+ hi 1))]
        (is (error-part? (precise-check bad) :beta_in_bracket))))
    (testing "a present step has no precision certificate"
      (let [bad (replace-step record walk-index
                              (fn [step]
                                (dissoc step :up :zero-excluded-cells :far-witness)))]
        (is (error-part? (precise-check bad) :precision_cert_present))))))

(deftest precise-clause-catches-chain-gap-on-a-multi-cell-walk
  (let [arithmetic @tight-arithmetic-record
        walk-index (first (keep-indexed (fn [index step]
                                         (if (> (count (:zero-excluded-cells step)) 1)
                                           index nil))
                                       (:step arithmetic)))
        bad (when walk-index
              (update-in arithmetic [:step walk-index :zero-excluded-cells 1 :cell 0]
                         + 1/1000000))]
    (is (int? walk-index))
    (when bad
      (is (error-part? (precise-check bad) :chain)))))

(deftest precise-clause-catches-exact-table-mutations
  (let [record (:record @fixture/counts-finished)
        exact-index 0]
    (testing "W cell mass"
      (let [bad (update-in record [:step exact-index :exact-table :W 0 0] inc)]
        (is (error-part? (precise-check bad) :W_cellMass))))
    (testing "G class value"
      (let [bad (update-in record [:step exact-index :exact-table :g-value 0] inc)]
        (is (error-part? (precise-check bad) :G_class))))))

(deftest cached-beta-bracket-is-diagnostic-only
  (let [record (:record @fixture/counts-finished)
        bad (assoc-in record [:step 1 :precision :beta-bracket] [1 1])
        check (precise-check bad)]
    (is (:valid check))
    (is (false? (get-in check [:bracket-report 1 :matches])))))

(deftest walk-requires-sequential-cells
  (let [step (get-in @tight-arithmetic-record [:step 1])
        walk (precise/walk-from-step step)]
    (is (thrown-with-msg? AssertionError #"sequential\?"
                          (precise/check-walk step (assoc walk :cells 42))))
    (is (= (precise/check-walk step walk)
           (precise/check-walk step (assoc walk :cells (seq (:cells walk))))))))
