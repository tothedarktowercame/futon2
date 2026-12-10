(ns futon2.aif.c-rule-spm-test
  "R19 C-a: the C update and the preference read follow SPM
  (spm_MDP_VB_X.m:1146-1159 for the mask, :365 and :382 for the read)."
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.task-learning :as tl]))

(def ^:private digamma tl/digamma)

(defn- close? [tol a b] (< (Math/abs (- (double a) (double b))) tol))

(deftest digamma-matches-known-values
  ;; psi(1) = -gamma (Euler-Mascheroni); psi(1/2) = -gamma - 2 ln 2;
  ;; psi(10) = H_9 - gamma.
  (doseq [[x expected] [[1 -0.5772156649015329]
                        [1/2 -1.9635100260214235]
                        [10 2.251752589066721]]]
    (is (close? 1e-12 expected (digamma x)) (str "psi(" x ")"))))

(def ^:private makeup-spm {:eta-c 1 :omega-c 1})

(deftest the-update-adds-only-where-the-count-is-positive
  (testing "a positive class accumulates eta per ending"
    (is (= {:focused 57 :related 35 :unrelated 5 :stop-the-line 5
            :not-yet-evaluated 0}
           (tl/advance-c-trial makeup-spm
                               {:focused 55 :related 35 :unrelated 5
                                :stop-the-line 5 :not-yet-evaluated 0}
                               [:focused :focused]))))
  (testing "a terminal class seeded at 0 stays 0 when its ending is observed"
    (is (= {:focused 56 :related 35 :unrelated 0 :stop-the-line 5
            :not-yet-evaluated 15}
           (tl/advance-c-trial makeup-spm
                               {:focused 55 :related 35 :unrelated 0
                                :stop-the-line 5 :not-yet-evaluated 15}
                               [:unrelated :focused :unrelated]))))
  (testing "the mask is read before the trial's own increments"
    (is (= 0 (:related (tl/advance-c-trial makeup-spm
                                           {:focused 1 :related 0 :unrelated 0
                                            :stop-the-line 0 :not-yet-evaluated 0}
                                           [:related :related])))))
  (testing "an unknown class still throws"
    (is (= :unknown-ending-class
           (:kind (ex-data (try (tl/advance-c-trial makeup-spm {:focused 1} [:bogus])
                                nil
                                (catch clojure.lang.ExceptionInfo e e))))))))

;; c-preference on counts 55/35/5/5/15, by hand:
;;   psi(55 + 1/32) = 3.998787942938902
;;   psi(35 + 1/32) = 3.5418996493455217
;;   psi( 5 + 1/32) = 1.5130102961189156   (unrelated and stop-the-line)
;;   psi(15 + 1/32) = 2.676498664974295
;; (computed outside this code, with the recurrence to x >= 60 and the
;; asymptotic series to the 1/240x^8 term).  softmax of these five:
;;   focused 0.4839575120336622, related 0.30646661441762363,
;;   unrelated 0.040294680833128496, stop-the-line 0.040294680833128496,
;;   not-yet-evaluated 0.1289865118824572.
;; The plain normalisation of the same counts is 11/23 7/23 1/23 1/23 3/23;
;; the differences are +0.0057 +0.0021 -0.0032 -0.0032 -0.0014.
(def ^:private kit-counts
  {:focused 55 :related 35 :unrelated 5 :stop-the-line 5 :not-yet-evaluated 15})

(deftest c-preference-is-softmax-of-digamma
  (let [p (tl/c-preference kit-counts)]
    (doseq [[cls expected] {:focused 0.4839575120336622
                            :related 0.30646661441762363
                            :unrelated 0.040294680833128496
                            :stop-the-line 0.040294680833128496
                            :not-yet-evaluated 0.1289865118824572}]
      (is (close? 1e-12 expected (get p cls)) (str cls)))
    (is (= (set (keys kit-counts)) (set (keys p))))
    (is (close? 1e-12 1.0 (reduce + (vals p))) "sums to 1")
    (is (not= {:focused 11/23 :related 7/23 :unrelated 1/23 :stop-the-line 1/23
               :not-yet-evaluated 3/23}
              p)
        "it is not the plain normalisation")
    (is (not (close? 1e-3 11/23 (:focused p))))))

(deftest c-preference-gives-a-zero-count-positive-weight
  (let [p (tl/c-preference (assoc kit-counts :not-yet-evaluated 0))]
    (is (pos? (:not-yet-evaluated p)))
    (is (< (:not-yet-evaluated p) 1e-12))))

(deftest c-preference-refuses-zero-total
  (is (= :zero-total
         (:kind (ex-data (try (tl/c-preference {:focused 0 :related 0})
                              nil
                              (catch clojure.lang.ExceptionInfo e e)))))))
