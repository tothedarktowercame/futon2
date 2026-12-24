(ns futon2.aif.wm.lifecycle-lower-model-input-test
  "A06 / WM-P2 round-2 tests: stock counted boundary, novelty, authority, exactness."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]))

(defn- lower-model-input [arg]
  ;; Red-stage seam: assertions must run before the round-2 implementation exists.
  (if (io/resource "futon2/aif/wm/lifecycle_lower_model_input.clj")
    ((requiring-resolve 'futon2.aif.wm.lifecycle-lower-model-input/lower-model-input) arg)
    {:status :implementation-missing}))

(defn- model-from-counts [input]
  ((requiring-resolve 'futon2.aif.generic.model/model-from-counts) input))

(defn- begin [input]
  ((requiring-resolve 'futon2.aif.generic.trial/begin) input))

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
   :e {[:attempt] 3 [:return-to-operator] 1}})

(def ^:private rates
  {:eta-a 1/2 :eta-c 1/3 :eta-e 1/4
   :omega-a 1 :omega-c 1/2 :omega-d 3/4 :omega-e 1})

(def ^:private declaration
  {:counts counts
   :handed-prior 3/4
   :rates rates
   :beta-prior 1
   :order {:states states :observations observations :actions actions}})

;; Separate caller-authoritative expected value for this prepared site:
;; expected ordered supports and handed b. The declaration must agree.
(def ^:private authority
  {:order {:states states :observations observations :actions actions}
   :handed-prior 3/4})

(defn- fixture-arg []
  {:declaration declaration :authority authority})

(defn- obs-index [obs] (.indexOf observations obs))

(deftest builds-exact-model-input
  (let [{:keys [status input]} (lower-model-input (fixture-arg))]
    (is (= :ok status))
    (testing "declared supports and horizon pass through in declared order"
      (is (= states (:states input)))
      (is (= observations (:observations input)))
      (is (= actions (:actions input)))
      (is (= 1 (:horizon input))))
    (testing "stock raw counts at top level, not a provenance sidecar"
      (is (= 4 (count (get-in input [:counts :a]))))
      (is (every? #(= 12 (count %)) (get-in input [:counts :a])))
      (is (= (mapv (:preference counts) observations) (get-in input [:counts :c])))
      (is (= [5 1 2 8] (get-in input [:counts :d])))
      (is (= [3 1] (get-in input [:counts :e])))
      (is (= rates (:rates input))))
    (testing "fixed normalized B is supplied directly, never a learning field"
      (is (= [10/13 1/13 1/13 1/13] (get-in input [:B 0 0])))
      (is (= [1/13 1/13 1/13 10/13] (get-in input [:B 1 2]))))
    (testing "handed D from b on not-probed truth states, raw D distinct"
      (is (= [0 3/4 0 1/4] (:handed-D input)))
      (is (not= (get-in input [:counts :d]) (:handed-D input))))
    (testing "exact count-derived novelty in observation x state orientation"
      (is (= 12 (count (:novelty input))))
      (is (every? #(= 4 (count %)) (:novelty input)))
      (is (every? pos? (flatten (:novelty input))))
      ;; state 0 column: sum = 4/10 + 4*17 = 684/10; cell a=1/10 gives
      ;; (1/(1/10) - 1/(684/10))/2 = (10 - 5/342)/2 = 3415/684.
      (is (= 3415/684 (get-in input [:novelty (obs-index [nil :low]) 0]))))
    (testing "exact beta prior and delta-beta"
      (is (= 1 (:beta-prior input)))
      (is (= 1/4096 (:delta-beta input))))
    (testing "the unchanged emitted map enters the stock counted constructor"
      (let [result (model-from-counts input)]
        (is (= :ok (:status result)))
        (is (= [[0] [1]] (:policy-order result)))
        (is (= rates (:rates-source result)))
        (is (= [0 3/4 0 1/4] (:D result)))
        (is (= (:novelty input) (:novelty result)))
        (is (= [5 1 2 8] (get-in result [:counts-source :d])))))
    (testing "the unchanged emitted map begins a pure trial with explicit delta-beta"
      (let [result (begin input)]
        (is (= :ok (:status result)))
        (is (= [[0] [1]] (get-in result [:model :policy-order])))
        (is (= [[0 3/4 0 1/4] [0 3/4 0 1/4]] (:beliefs result)))
        (is (= (:novelty input) (get-in result [:model :novelty])))
        (is (= rates (:rates-source result)))
        (is (= 1/4096 (:delta-beta result)))
        (is (= [5 1 2 8] (get-in result [:counts-source :d])))))))

(deftest binds-declaration-to-authority
  (testing "a declaration order disagreeing with the expected authority"
    (let [arg (assoc-in (fixture-arg) [:authority :order :observations]
                        (vec (reverse observations)))]
      (is (= :declaration-mismatch (:reason (lower-model-input arg))))))
  (testing "a handed prior disagreeing with the expected authority"
    (let [arg (assoc-in (fixture-arg) [:authority :handed-prior] 2/5)]
      (is (= :declaration-mismatch (:reason (lower-model-input arg))))))
  (testing "a legitimate alternate permutation under its own expected authority"
    (let [alt-obs (vec (reverse observations))
          alt-pref (zipmap alt-obs (map (:preference counts) observations))
          decl (-> declaration
                   (assoc-in [:order :observations] alt-obs)
                   (assoc-in [:counts :preference] alt-pref))
          arg {:declaration decl
               :authority {:order {:states states :observations alt-obs :actions actions}
                           :handed-prior 3/4}}
          {:keys [status input]} (lower-model-input arg)]
      (is (= :ok status))
      (is (= alt-obs (:observations input)))
      (let [base (model-from-counts (:input (lower-model-input (fixture-arg))))
            alt (model-from-counts input)]
        (is (= :ok (:status alt)))
        (doseq [obs observations]
          (is (= (get-in base [:A 0 (obs-index obs)])
                 (get-in alt [:A 0 (.indexOf alt-obs obs)]))
              (str "cell " obs " follows the alternate declared order")))))))

(deftest refuses-unsigned-or-inexact-counts
  (testing "a double is inexact, never rounded"
    (is (= :unsigned-count
           (:reason (lower-model-input
                     (assoc-in (fixture-arg) [:declaration :counts :attempt-cost :low] 2.0))))))
  (testing "zero leak is unsigned"
    (is (= :unsigned-count
           (:reason (lower-model-input
                     (assoc-in (fixture-arg) [:declaration :counts :leak] 0))))))
  (testing "a missing preference cell is not defaulted"
    (let [result (lower-model-input
                  (update-in (fixture-arg) [:declaration :counts :preference]
                             dissoc [nil :over-budget]))]
      (is (= :unsigned-count (:reason result)))
      (is (= [nil :over-budget] (get-in result [:detail :key])))))
  (testing "a zero raw D count is unsigned even with a valid handed prior"
    (is (= :unsigned-count
           (:reason (lower-model-input
                     (assoc-in (fixture-arg) [:declaration :counts :d]
                               (zipmap states [5 0 2 8]))))))))

(deftest refuses-broken-order-bijection
  ;; Mutate declaration and authority identically, so the bijection check —
  ;; not the agreement check — is what fires.
  (doseq [[label mutate]
          [["eleven observations"
            #(-> %
                 (assoc-in [:declaration :order :observations] (vec (drop 1 observations)))
                 (assoc-in [:authority :order :observations] (vec (drop 1 observations))))]
           ["duplicate state"
            #(-> %
                 (assoc-in [:declaration :order :states] (assoc states 3 (first states)))
                 (assoc-in [:authority :order :states] (assoc states 3 (first states))))]
           ["off-domain action"
            #(-> %
                 (assoc-in [:declaration :order :actions] [:attempt :halt])
                 (assoc-in [:authority :order :actions] [:attempt :halt]))]]]
    (testing label
      (is (= :invalid-order (:reason (lower-model-input (mutate (fixture-arg)))))))))

(deftest refuses-equal-valued-non-vector-declared-supports
  ;; Lists compare equal to vectors with the same elements, but stock supports
  ;; must be vectors. Change only the offered shape; keep authority fixed.
  (doseq [field [:states :observations :actions]]
    (let [arg (update-in (fixture-arg) [:declaration :order field] #(apply list %))]
      (testing (str "equal-valued list for " field)
        (is (= {:status :refused :reason :invalid-order
                :detail {:field :declaration-order :value (get-in arg [:declaration :order])}}
               (lower-model-input arg)))))))

(deftest refuses-bad-handed-prior-rates-and-beta
  (doseq [[label bad] [["above one" 5/4] ["negative" -1/2] ["inexact" 0.75]]]
    (testing (str "handed prior " label)
      (is (= :invalid-handed-prior
             (:reason (lower-model-input
                       (assoc-in (fixture-arg) [:declaration :handed-prior] bad)))))))
  (testing "missing rate, out-of-range omega, negative eta"
    (doseq [mutate [#(update-in % [:declaration :rates] dissoc :omega-d)
                    #(assoc-in % [:declaration :rates :omega-c] 0)
                    #(assoc-in % [:declaration :rates :eta-a] -1)]]
      (is (= :invalid-rates (:reason (lower-model-input (mutate (fixture-arg))))))))
  (testing "zero or inexact beta prior"
    (doseq [bad [0 0.5]]
      (is (= :invalid-beta-prior
             (:reason (lower-model-input
                       (assoc-in (fixture-arg) [:declaration :beta-prior] bad))))))))

(deftest promotes-exact-large-integers
  (testing "Long/MAX_VALUE instrument count: exact product, no overflow, no rounding"
    (let [arg (assoc-in (fixture-arg)
                        [:declaration :counts :instrument :fails :passing-witness]
                        Long/MAX_VALUE)
          {:keys [status input]} (lower-model-input arg)]
      (is (= :ok status))
      (is (= (*' Long/MAX_VALUE 2)
             (get-in input [:counts :a 2 (obs-index [:passing-witness :low])])))))
  (testing "Long/MAX_VALUE preference count: exact row sum, stock constructor holds"
    (let [arg (assoc-in (fixture-arg) [:declaration :counts :preference [nil :high]]
                        Long/MAX_VALUE)
          {:keys [status input]} (lower-model-input arg)]
      (is (= :ok status))
      (is (= :ok (:status (model-from-counts input)))
          "promoted exact integers must not overflow the stock normaliser"))))

(deftest refuses-malformed-containers
  (doseq [[label mutate]
          [["numeric-key sorted top envelope"
            (fn [_] (sorted-map 0 :x))]
           ["numeric-key sorted declaration"
            #(assoc % :declaration (sorted-map 0 :x))]
           ["numeric-key sorted order"
            #(assoc-in % [:declaration :order] (sorted-map 0 :x))]
           ["numeric-key sorted counts"
            #(assoc-in % [:declaration :counts] (sorted-map 0 :x))]
           ["numeric-key sorted instrument row"
            #(assoc-in % [:declaration :counts :instrument :holds] (sorted-map 0 :x))]
           ["off-domain preference key (sorted map)"
            #(assoc-in % [:declaration :counts :preference] (sorted-map :nonsense 1))]]]
    (testing (str label " refuses typed, never throws")
      (let [result (lower-model-input (mutate (fixture-arg)))]
        (is (= :refused (:status result)))
        (is (= :malformed-input (:reason result)))))))
