(ns futon2.aif.want-prefix-f-test
  "R8 piece 5, first half: a want cascade's F from its observed steps and the
  reader's rates, or a typed absence. Each case is built from the bad input it
  names. Rates come from the real want-reader-rates/rates over hand-built
  pairs; t8 runs want-step-record-test's real round trip."
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.want-cascade-acceptance :as wac]
            [futon2.aif.want-prefix-f :as pf]
            [futon2.aif.want-reader-rates :as rr]
            [futon2.aif.want-step-record :as step-record]
            [futon2.aif.want-step-record-test :as step-record-test]
            [futon2.test-support.runner-fixture :as fixture]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)

(defn- pair [i verdict reference]
  {:run-id (str "run-" i) :row-id "M-x#r1" :pattern (str "p/" i)
   :verdict verdict :reference reference :reference-source "reference-seat"})

(defn- rates
  "Real rates from N-STOOD reference-stood pairs (the first N-FN read
  :refuted) and N-REFUTED reference-refuted pairs (the first N-FP read :stood)."
  [n-stood n-fn n-refuted n-fp]
  (rr/rates (vec (concat (for [i (range n-stood)] (pair i (if (< i n-fn) :refuted :stood) :stood))
                         (for [i (range n-refuted)]
                           (pair (+ 100 i) (if (< i n-fp) :stood :refuted) :refuted))))))

(def measured (rates 5 1 5 2))

(defn- step [i counts verdict]
  {:run-id (str "r" i) :row-id "M-x#r1" :pattern (str "p/" i) :counts counts
   :verdict verdict :reader-seat "猴-2" :job-id (str "invoke-" i)})

(defn- steps-result [steps & [without]]
  {:schema step-record/schema :policy-key "k" :status (if (seq without) :incomplete :complete)
   :clicks (count steps) :steps steps :without-observation (vec without) :census-digest "digest"})

(defn- scorer-theta
  "The scorer's θ for COUNTS: the acceptance chance of a one-node cascade."
  [counts]
  (:acceptance-chance (wac/score {:id "one" :nodes [{:row-id "r" :pattern "p"}]} {"p" counts})))

(defn- f-of [chance] (- (Math/log (double chance))))

(deftest t1-one-step-supplied-exact-chance
  (let [out (pf/prefix-f (steps-result [(step 1 {:stood 0 :refuted 0} :stood)]) measured)]
    (is (= :measured (:status measured)))
    (is (= {:schema :wm/want-prefix-f-v1 :policy-key "k" :status :supplied
            :F (f-of 3/5) :steps 1
            :per-step [{:run-id "r1" :row-id "M-x#r1" :pattern "p/1" :theta 1/2 :chance 3/5
                        :F (f-of 3/5)}]
            :rates {:false-neg 1/5 :false-pos 2/5} :census-digest "digest"}
           out))
    (is (ratio? (get-in out [:per-step 0 :chance])))
    (is (double? (:F out)))))

(deftest t2-two-steps-F-is-the-sum
  (let [out (pf/prefix-f (steps-result [(step 1 {:stood 0 :refuted 0} :stood)
                                        (step 2 {:stood 0 :refuted 1} :refuted)])
                         measured)]
    ;; θ = 1/3, refuted: (1/5)(1/3) + (3/5)(2/3) = 7/15
    (is (= [1/2 1/3] (map :theta (:per-step out))))
    (is (= [3/5 7/15] (map :chance (:per-step out))))
    (is (= (+ (f-of 3/5) (f-of 7/15)) (:F out)))
    (is (= 2 (:steps out)))))

(deftest t3-no-history-is-not-applicable-before-the-rates
  (let [unmeasured (rr/rates [])
        out (pf/prefix-f (steps-result []) unmeasured)]
    (is (= :unmeasured (:status unmeasured)))
    (is (= {:schema :wm/want-prefix-f-v1 :policy-key "k" :status :not-applicable :reason :no-history}
           out))))

(deftest t4-incomplete-steps-not-supplied
  (let [out (pf/prefix-f (steps-result [(step 1 {:stood 0 :refuted 0} :stood)]
                                       [{:run-id "r2" :row-id "M-x#r1" :pattern "p/2" :why :not-testable}
                                        {:run-id "r3" :row-id "M-x#r1" :pattern "p/3" :why :not-testable}
                                        {:run-id "r4" :row-id nil :pattern nil :why :no-click-test-file}])
                         measured)]
    (is (= {:schema :wm/want-prefix-f-v1 :policy-key "k" :status :not-supplied :reason :steps-incomplete
            :without-observation 3 :whys {:not-testable 2 :no-click-test-file 1}}
           out))
    (is (not (contains? out :F)))))

(deftest t5-unmeasured-rates-not-supplied
  (let [out (pf/prefix-f (steps-result [(step 1 {:stood 0 :refuted 0} :stood)]) (rr/rates []))]
    (is (= {:schema :wm/want-prefix-f-v1 :policy-key "k" :status :not-supplied
            :reason :reader-rates-unmeasured :rates-reason :no-pairs}
           out))
    (is (not (contains? out :F)))))

(deftest t6-a-verdict-with-zero-chance-is-not-supplied
  ;; Reachable: every reference-stood pair read :refuted gives fn = 1, and with
  ;; fp = 0 a :stood verdict has chance 0·θ + 0·(1-θ) = 0; the mirror case is
  ;; fn = 0, fp = 1 and a :refuted verdict.
  (let [fn1 (rates 5 5 5 0)
        fp1 (rates 5 0 5 5)
        a (pf/prefix-f (steps-result [(step 1 {:stood 0 :refuted 0} :refuted)
                                      (step 2 {:stood 2 :refuted 0} :stood)]) fn1)
        b (pf/prefix-f (steps-result [(step 1 {:stood 0 :refuted 0} :refuted)]) fp1)]
    (is (= [1 0] [(:false-neg fn1) (:false-pos fn1)]))
    (is (= [0 1] [(:false-neg fp1) (:false-pos fp1)]))
    (is (= {:schema :wm/want-prefix-f-v1 :policy-key "k" :status :not-supplied
            :reason :verdict-had-zero-chance :step ["r2" "M-x#r1" "p/2"]}
           a))
    (is (= {:schema :wm/want-prefix-f-v1 :policy-key "k" :status :not-supplied
            :reason :verdict-had-zero-chance :step ["r1" "M-x#r1" "p/1"]}
           b))
    (is (not-any? #(contains? % :F) [a b]))))

(deftest t7-refusals-pass-through-with-their-cause
  (let [steps-refusal (step-record/steps {:census {} :read-record (constantly nil)
                                          :read-click-test (constantly nil)}
                                         :not-a-string)
        rates-refusal (rr/rates #{})
        a (pf/prefix-f steps-refusal measured)
        b (pf/prefix-f (steps-result [(step 1 {:stood 0 :refuted 0} :stood)]) rates-refusal)
        both (pf/prefix-f steps-refusal rates-refusal)]
    (is (= :refused (:status steps-refusal)))
    (is (= :refused (:status rates-refusal)))
    (is (= {:schema :wm/want-prefix-f-v1 :status :refused :reason :steps-refused :cause steps-refusal} a))
    (is (= {:schema :wm/want-prefix-f-v1 :status :refused :reason :rates-refused :cause rates-refusal} b))
    (is (= :steps-refused (:reason both)) "steps are checked first")
    (is (= :steps-refused (:reason (pf/prefix-f nil measured))) "nothing throws on nil")
    (is (not-any? #(contains? % :F) [a b both]))))

(deftest t8-real-round-trip-steps-thetas-are-the-scorers
  (let [{:keys [rec out]} (step-record-test/round-trip)
        f (pf/prefix-f out measured)
        kept (get-in rec [:want-selection :scored-from :counts])]
    (println "t8 prefix-f ->" (pr-str f))
    (is (= :complete (:status out)))
    (is (= :supplied (:status f)))
    (is (= 2 (:steps f)))
    (is (= (:census-digest out) (:census-digest f)))
    (is (= (:policy-key out) (:policy-key f)))
    (doseq [{:keys [pattern theta]} (:per-step f)]
      (is (= (scorer-theta (get kept pattern)) theta) pattern))
    ;; test/one {0 1} :stood, θ = 1/3: (4/5)(1/3) + (2/5)(2/3) = 8/15;
    ;; test/two {0 0} :refuted, θ = 1/2: (1/5)(1/2) + (3/5)(1/2) = 2/5
    (is (= [["test/one" 1/3 8/15] ["test/two" 1/2 2/5]]
           (map (juxt :pattern :theta :chance) (:per-step f))))
    (is (= (+ (f-of 8/15) (f-of 2/5)) (:F f)))))

(deftest t0-theta-is-the-scorers-for-the-step-0-counts
  (doseq [[counts th] [[{:stood 0 :refuted 0} 1/2] [{:stood 0 :refuted 1} 1/3] [{:stood 3 :refuted 1} 2/3]]]
    (is (= th (scorer-theta counts)))
    (is (= th (get-in (pf/prefix-f (steps-result [(step 1 counts :stood)]) measured)
                      [:per-step 0 :theta])))))

(deftest t9-a-malformed-step-is-refused-not-scored
  (doseq [bad [(step 1 {:stood 0 :refuted 0} :not-testable)
               (step 1 {:stood -1 :refuted 0} :stood)
               (step 1 {:stood 0} :stood)]]
    (let [out (pf/prefix-f (steps-result [bad]) measured)]
      (is (= {:schema :wm/want-prefix-f-v1 :policy-key "k" :status :refused :reason :step-malformed
              :step ["r1" "M-x#r1" "p/1"]}
             out))
      (is (not (contains? out :F))))))
