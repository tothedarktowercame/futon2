(ns futon2.aif.want-cascade-acceptance-conformance-test
  "Readback checks from literature-led Lean, through its existing Clojure ports,
  to the record-only acceptance scorer. Recorded-departure tests intentionally
  pass while a named difference exists; bringing the scorer to the Lean must
  fail them until the conformance record is updated rather than silently erase
  the boundary."
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.cascade-coapply-g :as coapply-g]
            [futon2.aif.pattern-belief :as pattern-belief]
            [futon2.aif.pattern-reliability :as reliability]
            [futon2.aif.want-cascade-acceptance :as acceptance]
            [futon2.aif.want-free-energy :as wfe]))

(def ^:private tolerance 1.0e-12)

(defn- close? [a b]
  (< (Math/abs (- (double a) (double b))) tolerance))

(defn- cascade [& row-patterns]
  {:id "conformance"
   :nodes (mapv (fn [[row pattern]] {:row row :row-id (str "M#r" row) :pattern pattern})
                row-patterns)})

(defn- history [pattern stood refuted]
  {pattern {:stood stood :refuted refuted}})

(defn- ported-control-mean [pattern stood refuted]
  (:theta (reliability/theta
           {[:R pattern] {:realised stood :not-realised refuted :unobserved 0}}
           :R pattern)))

(defn- lean-theta-closed-form
  "PatternTheta.theta_closed_form transcribed at PatternTheta.controlReading
  (priorS = 1, priorF = 1): thetaOf r xs = (priorS + k) / (priorS + priorF + n),
  k successes in n outcomes. Review fix (claude-27): the comparison below with
  pattern-reliability/theta is a second Clojure function with the same formula,
  not a port of the Lean, so the Lean's own closed form is the reference."
  [stood refuted]
  (/ (+ 1 stood) (+ 1 1 stood refuted)))

(deftest pattern-mean-conforms-at-control-reading
  (testing "PatternTheta.theta_closed_form at the control reading"
    (doseq [stood (range 7)
            refuted (range 7)]
      (let [pattern "p"
            scored (acceptance/score (cascade [1 pattern])
                                     (history pattern stood refuted))]
        ;; For one row and one pattern, acceptance chance is exactly theta.
        (is (= (lean-theta-closed-form stood refuted)
               (:acceptance-chance scored)))
        (is (= (ported-control-mean pattern stood refuted)
               (:acceptance-chance scored))))))
  (testing "PatternThetaNovelty.balanced_fires_example: one success and one
            failure keep the mean at 1/2; novelty goes from 1/4 to 1/8"
    (let [fresh (acceptance/score (cascade [1 "p"]) {})
          tried (acceptance/score (cascade [1 "p"]) (history "p" 1 1))]
      (is (= (:acceptance-chance fresh) (:acceptance-chance tried)))
      (is (= 1/4 (:novelty fresh)))
      (is (= 1/8 (:novelty tried)))))
  (testing "PatternTheta.theta_nil: controlReading has mean 1/2"
    (is (= 1/2 (:acceptance-chance
                (acceptance/score (cascade [1 "p"]) {}))))))

(deftest chance-and-want-term-conform-through-ported-functions
  (let [weights {:accepted 11/20 :not-accepted 1/20}
        histories [{}
                   (history "p1" 3 0)
                   (history "p1" 0 3)]]
    (doseq [n (range 1 5)
            test-history histories]
      (let [patterns (mapv #(str "p" %) (range 1 (inc n)))
            scored (acceptance/score
                    (apply cascade (map #(vector 1 %) patterns))
                    test-history)
            q (:acceptance-chance scored)
            prediction {:accepted q :not-accepted (- 1 q)}]
        (is (= (:chance scored) (wfe/chance prediction weights)))
        (is (close? (:want-term scored)
                    (wfe/want-term prediction weights)))))))

(deftest independent-rows-conform-to-wantTerm-prod
  (doseq [c [(cascade [1 "a"] [2 "b"])
             (cascade [1 "a"] [1 "b"] [2 "c"] [3 "d"] [3 "e"])]
          test-history [{} (history "a" 2 1)]]
    (let [by-row (group-by :row (:nodes c))
          row-chances
          (for [[row nodes] by-row]
            (:acceptance-chance
             (acceptance/score {:id (str "row-" row) :nodes (vec nodes)}
                               test-history)))]
      (is (= (reduce * 1 row-chances)
             (:acceptance-chance (acceptance/score c test-history)))))))

(deftest shared-regularity-is-outside-wantTerm_prod
  ;; R1 conformance report row 5: WantFreeEnergy.wantTerm_prod assumes a
  ;; product kernel; one regularity shared by rows is one correlated event.
  (let [c (cascade [1 "shared"] [2 "shared"])
        row-chance (:acceptance-chance
                    (acceptance/score (cascade [1 "shared"]) {}))]
    (is (not= (* row-chance row-chance)
              (:acceptance-chance (acceptance/score c {}))))))

(deftest one-step-zero-ambiguity-score-conforms
  (let [c (cascade [1 "a"] [1 "b"])
        scored (acceptance/score c {})
        q (:acceptance-chance scored)
        counts [1 1]
        novelty (+ (coapply-g/beta-novelty counts)
                   (coapply-g/beta-novelty counts))
        expected (- (wfe/want-term
                     {:accepted q :not-accepted (- 1 q)}
                     {:accepted 11/20 :not-accepted 1/20})
                    novelty)
        candidate {:id :one-step-zero-ambiguity
                   :initial {:accepted q :not-accepted (- 1 q)}
                   :transition {:accepted {:accepted 1 :not-accepted 0}
                                :not-accepted {:accepted 0 :not-accepted 1}}
                   :observation {:accepted {:accepted 1 :not-accepted 0}
                                 :not-accepted {:accepted 0 :not-accepted 1}}
                   :horizon 1
                   :wants [{:accepted 11/20 :not-accepted 1/20}]}
        ported (wfe/score-cascade-co-n' candidate novelty)]
    (is (close? expected (:G scored)))
    (is (= :ok (:status ported)))
    (is (close? (:G scored) (:g'-novelty ported)))))

(deftest score-has-no-ambiguity-term
  ;; R1 conformance report row 7: Lean scoreCascadeCoN' keeps ambiguity;
  ;; want-cascade-acceptance/score is exactly want-term minus novelty.
  (let [scored (acceptance/score (cascade [1 "a"]) {})]
    (is (close? (:G scored) (- (:want-term scored) (:novelty scored))))))

(deftest a-reread-trial-is-outside-witnessedOutcomes
  ;; R1 conformance report row 2: PatternTheta.witnessedOutcomes would retain
  ;; two witnessed Bools, while the ruled Clojure trial keeps the newer job.
  (let [older {:target "M" :job-id "invoke-1000-old"
               :kept [{:row 7 :pattern "p" :in-effect "yes"
                       :predicted "seen"}]}
        newer {:target "M" :job-id "invoke-2000-new"
               :kept [{:row 7 :pattern "p" :in-effect "yes"
                       :predicted "not-seen"}]}
        state (pattern-belief/advance pattern-belief/empty-state [older newer])]
    (is (= 1 (count (:trials state))))
    (is (= {"p" {:stood 1 :refuted 0}}
           (pattern-belief/history state)))))
