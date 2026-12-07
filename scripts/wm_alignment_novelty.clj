;; Same inputs, same number: the novelty a click subtracts, in Lean and in Clojure.
;;
;;   clojure -M scripts/wm_alignment_novelty.clj          prints the table, exit 0 only if every row agrees
;;   clojure -M scripts/wm_alignment_novelty.clj --edn    the same as data
;;
;; Lean: DarkTower.WarMachine.PatternThetaNovelty.novelty is DEFINED as
;;   (a/(a+b)) * (1/(2a) - 1/(2(a+b))) + (b/(a+b)) * (1/(2b) - 1/(2(a+b)))
;; and novelty_eq proves it equals 1/(2(a+b)) for a, b > 0.
;; Clojure: futon2.aif.cascade-coapply-g/beta-novelty returns (/ 1 (+ a b) 2); a click
;; reaches it through compare-at-horizon -> expected-novelty.
;; This script writes out Lean's DEFINITION in exact rationals and compares it with what the
;; Clojure function returns, so it does not assume the theorem it is checking against.
(require '[clojure.pprint :as pp]
         '[futon2.aif.cascade-coapply-g :as coapply-g])

(defn lean-novelty-definition
  "PatternThetaNovelty.novelty, term for term, in exact rationals."
  [a b]
  (+ (* (/ a (+ a b)) (- (/ 1 (* 2 a)) (/ 1 (* 2 (+ a b)))))
     (* (/ b (+ a b)) (- (/ 1 (* 2 b)) (/ 1 (* 2 (+ a b)))))))

(def vectors
  ;; [a b]: the Jeffreys start a click uses with no trials, then counts after trials.
  [[1/2 1/2] [3/2 1/2] [1/2 3/2] [5/2 7/2] [1 1] [5 7] [21/2 1/2] [100 1]])

(def rows
  (vec (for [[a b] vectors]
         (let [lean (lean-novelty-definition a b)
               closed (/ 1 (* 2 (+ a b)))
               clojure (coapply-g/beta-novelty [a b])]
           {:a a :b b :lean-definition lean :lean-novelty-eq closed :clojure clojure
            :agree? (= lean closed clojure)}))))

(def refusals
  ;; Lean's theorem needs a, b > 0. The Clojure refuses the same inputs.
  (vec (for [counts [[0 1] [1 0] [-1 2]]]
         {:counts counts
          :clojure (try (coapply-g/beta-novelty counts)
                        (catch clojure.lang.ExceptionInfo e (:reason (ex-data e))))})))

(def result
  {:quantity "novelty of one pattern's success chance, from its counts"
   :lean "PatternThetaNovelty.novelty; each value is a theorem in DarkTower.WarMachine.ValueCheckInstances (novelty_half_half ... novelty_hundred_one), mathlib4 94544d32a3"
   :clojure "futon2.aif.cascade-coapply-g/beta-novelty"
   :rows rows
   :refusals refusals
   :all-agree? (and (every? :agree? rows)
                    (every? #(= :invalid-pattern-counts (:clojure %)) refusals))})

(if (some #{"--edn"} *command-line-args*)
  (pp/pprint result)
  (do (println "a     b     Lean definition   novelty_eq   Clojure   agree?")
      (doseq [{:keys [a b lean-definition lean-novelty-eq clojure agree?]} rows]
        (println (format "%-5s %-5s %-17s %-12s %-9s %s" a b lean-definition lean-novelty-eq clojure agree?)))
      (doseq [{:keys [counts clojure]} refusals]
        (println "counts" counts "-> Clojure" clojure "(Lean's theorem needs a, b > 0)"))
      (println (if (:all-agree? result) "all agree" "DISAGREEMENT"))))
(System/exit (if (:all-agree? result) 0 1))
