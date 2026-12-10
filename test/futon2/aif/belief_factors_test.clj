(ns futon2.aif.belief-factors-test
  "E-kimi-task-603 gates for B6-1 (factor graph) and B6-2 (factored
  push-forward) on the 2026-12-04 selection run.

  The fixture belief-factors-1204-fixture.edn is the scorer input slice
  (menu entries, pick facts, R1 :below mixtures) of the untracked run
  record data/wm-runs/selection-record-2026-12-04-wm-click-bd2442a8-….edn,
  extracted with the same construction as /tmp/c8-r14-p5/base.clj.

  The joint-belief authority is cascade-model-manifest itself: one epoch of
  the joint belief is (model/rollout (constantly prec) q 1), its private
  push-forward applied once, so the comparison never reimplements the
  Lean-pinned kernel or push-forward."
  (:require [clojure.test :refer [deftest is testing]]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.set]
            [futon2.aif.belief-factors :as bf]
            [futon2.aif.cascade-model-manifest :as model]
            [futon2.aif.selection-canonical-g :as sg]))

(def fixture
  (edn/read-string
   (slurp (io/resource "futon2/aif/belief_factors_1204_fixture.edn"))))

(def r1-of (fn [p] (get (:r1 fixture) p)))

(def ctx (sg/scoring-context (:entries fixture) (:facts fixture)
                             sg/interpretations r1-of))

(def benefit-tokens (mapv sg/benefit-below-token (:picks ctx)))

(def horizon (:h ctx))

(defn belief=
  "Exact equality of two beliefs as MEASURES: same support, and every mass
   difference exactly zero (so Ratio and BigInt/BigRatio spellings of the
   same rational compare equal)."
  [a b]
  (and (map? a) (map? b)
       (= (set (keys a)) (set (keys b)))
       (every? (fn [s] (zero? (-' (get a s) (get b s)))) (keys a))))

(defn joint-rollout-beliefs
  "The joint beliefs at taus 0..n, each one cascade-model-manifest
   push-forward epoch from the last."
  [prec q0 n]
  (vec (take (inc n) (iterate #(model/rollout (constantly prec) % 1) q0))))

(defmacro timed
  "Evaluate BODY, print LABEL with the elapsed ms, return the value."
  [label & body]
  `(let [t0# (System/nanoTime)
         v# (do ~@body)]
     (println (format "TIMING %s %.0f ms" ~label (/ (- (System/nanoTime) t0#) 1e6)))
     v#))

(defn with-theta
  "CAND with every unit pattern's :theta set to T (a rational in [0,1])."
  [cand t]
  (update-in cand [:precedence :co-apply :patterns]
             (fn [ps] (into {} (map (fn [[u p]] [u (assoc p :theta t)])) ps))))

(defn candidate [id]
  (first (filter #(= id (:id %)) (:cands ctx))))

;; ---------------------------------------------------------------------
;; B6-1: the factor graph of the 12-04 candidates
;;
;; Expected values are the E-kimi-task-600 report's section 2 table
;; (/tmp/k-b6/units.log), with one correction: connected components are
;; finer than the report's per-chain grouping -- in the giraffe-order and
;; serves-a-way chains the FIRST pick's prepare-the-ground and
;; what-others-wait-on-first units produce tokens nothing reads, so they
;; are singleton factors, not members of the chain component.  The DEP
;; edge counts are the report's; the component sizes are printed by this
;; build's smoke run and cross-checked against the joint support
;; (37 x 2 x 2 x 1024 = 151552).

(def expected-structure
  {:operator-focus                      {:components [1 1] :edges 0 :inert 0}
   :only-what-can-start-now             {:components [1] :edges 0 :inert 0}
   :find-out-before-building            {:components [1] :edges 0 :inert 0}
   :giraffe-order                       {:components [1 1 1] :edges 0 :inert 0}
   :serves-a-way                        {:components [1 1 1] :edges 0 :inert 0}
   :only-what-can-start-now--chain-2    {:components [2] :edges 1 :inert 0}
   :only-what-can-start-now--chain-3    {:components [3] :edges 2 :inert 0}
   :find-out-before-building--chain-2   {:components [1 1] :edges 0 :inert 1}
   :find-out-before-building--chain-3   {:components [1 1 1] :edges 0 :inert 2}
   :giraffe-order--chain-2              {:components [4 1 1] :edges 3 :inert 0}
   :giraffe-order--chain-3              {:components [7 1 1] :edges 6 :inert 0}
   :serves-a-way--chain-2               {:components [4 1 1] :edges 3 :inert 0}
   :serves-a-way--chain-3               {:components [7 1 1] :edges 6 :inert 0}
   :futon2.aif.selection-canonical-g/stopping {:components [1] :edges 0 :inert 0}})

(deftest factor-table-matches-12-04
  (doseq [c (:cands ctx)]
    (let [table (bf/factor-table (get-in c [:precedence :co-apply]) benefit-tokens)
          expected (get expected-structure (:id c))
          comps (filter #(= :component (:kind %)) (:factors table))
          benefits (filter #(= :benefit (:kind %)) (:factors table))]
      (testing (str (:id c))
        (is (some? expected) "every candidate has an expected structure")
        (is (= (sort (:components expected))
               (sort (mapv #(count (:units %)) comps)))
            "connected-component sizes")
        (is (= (:edges expected) (count (:edges table))) "live DEP edges")
        (is (= (:inert expected) (count (:inert-edges table)))
            "inert chain reads (guard reads another unit's target, unproduced)")
        (is (= 10 (count benefits)) "one singleton factor per linked benefit token")))))

(deftest every-12-04-candidate-has-a-row
  (is (= (set (keys expected-structure)) (set (map :id (:cands ctx))))
      "13 scored candidates plus ::stopping, no more and no fewer"))

(deftest giraffe-order-chain-3-component-membership
  (testing "the 7-unit component is pick-1's only-what-can-start-now unit
    and every pick-2 and pick-3 unit; pick-1's other two units are alone"
    (let [c (candidate :giraffe-order--chain-3)
          {:keys [units]} (get-in c [:precedence :co-apply])
          [p1 & later] (:picks (first (filter #(= (:id c) (:id %)) (:entries fixture))))
          table (bf/factor-table (get-in c [:precedence :co-apply]) benefit-tokens)
          big (first (filter #(= 7 (count (:units %))) (:factors table)))]
      (is (= (set (cons ["only-what-can-start-now" p1]
                        (filter #(not= p1 (second %)) units)))
             (set (:units big))))
      (is (= 2 (count later))))))

(defn- pattern [id present absent produces]
  {:id id
   :guard {:status :interpreted :operator :and
           :clauses [{:present (set present) :absent (set absent)}]}
   :transition {:status :interpreted :operator :union :produces (set produces)}
   :produces (set produces)})

(deftest factor-table-bad-cases
  (testing "two units writing a common token are one factor (guard-holds?
    reads the unit's own produces), though neither reads the other's guard"
    (let [u [:p :a] v [:q :b]
          t (bf/factor-table {:units [u v] :descent []
                              :patterns {u (pattern "p" [[:a :x]] [] [[:z :done]])
                                         v (pattern "q" [[:b :x]] [] [[:z :done]])}}
                             [])]
      (is (= [2] (mapv (comp count :units) (:factors t))))))
  (testing "a guard that reads a benefit token refuses: the benefit factor is
    carried unchanged, so the product form would not be exact"
    (let [u [:p :a]
          t (bf/factor-table {:units [u] :descent []
                              :patterns {u (pattern "p" [[:a :benefit-below]] [] [[:a :done]])}}
                             [[:a :benefit-below]])]
      (is (= :guard-reads-benefit-token (:kind t)))
      (is (= t (bf/project-belief t {#{} 1})) "project-belief passes the refusal on")
      (is (= t (bf/push-forward t {:constants #{} :factors {}})) "push-forward passes it on"))))

;; ---------------------------------------------------------------------
;; B6-2: the factored push-forward

(defn- check-factored-equals-joint
  "Every 12-04 candidate (THETA applied to every unit), every tau 0..h: the
   factored belief expanded to the joint equals cascade-model-manifest's
   joint belief, mass by mass."
  [theta]
  (doseq [c (:cands ctx)]
    (let [prec (:precedence (with-theta c theta))
          table (bf/factor-table (:co-apply prec) benefit-tokens)
          fbs (timed (str "factored theta " theta " " (:id c))
                     (bf/rollout-beliefs table (bf/project-belief table (:belief ctx)) horizon))
          joints (timed (str "joint    theta " theta " " (:id c))
                        (joint-rollout-beliefs prec (:belief ctx) horizon))]
      (is (= (inc horizon) (count fbs) (count joints)))
      (doseq [tau (range (inc horizon))]
        (is (belief= (nth joints tau) (bf/expand-belief (nth fbs tau)))
            (str (:id c) " theta " theta " tau " tau))))))

(deftest factored-equals-joint-theta-1
  (testing "(i) theta 1, every 12-04 candidate, all taus, to the last rational"
    (timed "(i) total" (check-factored-equals-joint 1))))

(deftest factored-equals-joint-theta-4-5
  (testing "(ii) the same equality at theta 4/5 (the exactness claim)"
    (timed "(ii) total" (check-factored-equals-joint 4/5))))

(deftest giraffe-order-chain-3-saturation-support
  (testing "(iii) produced-side support at saturation is the 148 reachable
    firing subsets, factorised as 37 x 2 x 2, plus 10 benefit binaries"
    (let [c' (with-theta (candidate :giraffe-order--chain-3) 4/5)
          table (bf/factor-table (:co-apply (:precedence c')) benefit-tokens)
          fbs (timed "(iii) factored rollout"
                     (bf/rollout-beliefs
                      table (bf/project-belief table (:belief ctx)) horizon))
          fb-h (last fbs)
          comps (filter #(= :component (:kind %)) (:factors table))
          supports (sort (mapv #(count (get (:factors fb-h) (:id %))) comps))
          benefits (filter #(= :benefit (:kind %)) (:factors table))
          joint (timed "(iii) expand" (bf/expand-belief fb-h))
          produced (apply clojure.set/union (map :produces comps))]
      (is (= [2 2 37] supports))
      (is (= 148 (count (set (map #(clojure.set/intersection % produced) (keys joint)))))
          "the expanded belief holds 148 distinct produced-token states")
      (is (= 10 (count benefits)))
      (is (every? #(= 2 (count (get (:factors fb-h) (:id %)))) benefits)
          "each benefit factor is a two-point marginal")
      (is (= 151552 (count joint)) "148 x 2^10, the 596 joint saturation")
      (is (every? #(= (set (keys (get (:factors (nth fbs (dec horizon))) (:id %))))
                      (set (keys (get (:factors fb-h) (:id %)))))
                  comps)
          "saturated: the last epoch adds no state to any component's support"))))
