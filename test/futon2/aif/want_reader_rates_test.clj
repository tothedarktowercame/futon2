(ns futon2.aif.want-reader-rates-test
  "R8 piece 4, first half: the want reader's error rates from paired records,
  or the typed absence. Each case is built from the bad input it names."
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.observation-label-reader :as label-reader]
            [futon2.aif.want-reader-rates :as rr]))

(defn- pair [i verdict reference & [source]]
  {:run-id (str "run-" i) :row-id "M-x#r1" :pattern (str "p/" i)
   :verdict verdict :reference reference
   :reference-source (or source "reference-seat")})

(defn- pairs
  "N-STOOD pairs with reference :stood, the first FN of them read :refuted;
  N-REFUTED with reference :refuted, the first FP of them read :stood."
  [n-stood n-fn n-refuted n-fp]
  (vec (concat (for [i (range n-stood)] (pair i (if (< i n-fn) :refuted :stood) :stood))
               (for [i (range n-refuted)] (pair (+ 100 i) (if (< i n-fp) :stood :refuted) :refuted)))))

(def rate-keys [:false-neg :false-pos])

(deftest t1-measured-exact-rationals
  (let [out (rr/rates (pairs 5 1 5 2))]
    (is (= 5 label-reader/minimum))
    (is (= {:schema :wm/want-reader-rates-v1 :status :measured :false-neg 1/5 :false-pos 2/5
            :counts {:reference-stood {:pairs 5 :errors 1} :reference-refuted {:pairs 5 :errors 2}}
            :minimum 5}
           out))
    (is (ratio? (:false-neg out)))
    (is (ratio? (:false-pos out)))))

(deftest t2-no-pairs-is-unmeasured-not-zero
  (let [out (rr/rates [])]
    (is (= {:schema :wm/want-reader-rates-v1 :status :unmeasured :reason :no-pairs
            :counts {:reference-stood {:pairs 0 :errors 0} :reference-refuted {:pairs 0 :errors 0}}
            :minimum 5}
           out))
    (is (not-any? #(contains? out %) rate-keys))))

(deftest t3-one-empty-cell
  (let [out (rr/rates (pairs 6 1 0 0))]
    (is (= :unmeasured (:status out)))
    (is (= :one-cell-unobserved (:reason out)))
    (is (= {:pairs 6 :errors 1} (get-in out [:counts :reference-stood])))
    (is (not-any? #(contains? out %) rate-keys) "the measured cell is not kept as a rate")))

(deftest t3b-an-empty-cell-is-named-before-the-minimum
  ;; ChannelIdentity.exclusionReason {present 0, absent 3} = oneCellUnobserved
  (is (= :one-cell-unobserved (:reason (rr/rates (pairs 0 0 3 1))))))

(deftest t4-below-minimum
  (let [out (rr/rates (pairs 5 1 4 1))]
    (is (= :unmeasured (:status out)))
    (is (= :below-minimum (:reason out)))
    (is (not-any? #(contains? out %) rate-keys))))

(deftest t5-a-measured-zero-is-a-rate
  (let [out (rr/rates (pairs 5 0 5 0))]
    (is (= :measured (:status out)))
    (is (= 0 (:false-neg out)))
    (is (= 0 (:false-pos out)))
    (is (every? rational? ((juxt :false-neg :false-pos) out)))))

(deftest t6-refusals
  (let [good (pairs 5 1 5 2)]
    (is (= {:status :refused :reason :duplicate-pair :names [["run-0" "M-x#r1" "p/0"]]}
           (rr/rates (conj good (pair 0 :stood :stood "another-seat")))))
    (is (= {:status :refused :reason :reference-source-blank :field :reference-source :index 10}
           (rr/rates (conj good (pair 7 :stood :stood "  ")))))
    (is (= {:status :refused :reason :pair-value-not-stood-or-refuted :field :verdict
            :value :not-testable :index 10}
           (rr/rates (conj good (pair 7 :not-testable :stood)))))
    (is (= :pair-field-missing (:reason (rr/rates (conj good (dissoc (pair 7 :stood :stood) :row-id))))))
    (is (= {:status :refused :reason :pairs-not-sequential} (rr/rates (set good))))))
