(ns futon2.aif.task-learning-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.task-learning :as tl]))

;;; Hand-computed reference values.
;;;
;;; Makeup: eta-c = 1, omega-c = 9/10, kappa = 100,
;;; c-kit = {focused 55/100, related 35/100, unrelated 5/100,
;;;          stop-the-line 5/100, not-yet-evaluated 0}.
;;; Seed counts (initialC = κ · kit): {focused 55, related 35,
;;; unrelated 5, stop-the-line 5, not-yet-evaluated 0}.

(def makeup
  {:eta-c 1 :omega-c 9/10
   :kappa 100
   :c-kit {:focused 55/100 :related 35/100 :unrelated 5/100
           :stop-the-line 5/100 :not-yet-evaluated 0}})

(def seed
  {:focused 55 :related 35 :unrelated 5 :stop-the-line 5 :not-yet-evaluated 0})

(deftest initial-c-matches-lean-initialC
  (is (= seed (tl/initial-c makeup))))

(deftest advance-c-terminal-ending
  (testing "one :focused observation: ω·c + η·delta(focused)"
    ;; hand-computed: focused 9/10·55 + 1 = 99/2 + 1 = 101/2;
    ;; related 9/10·35 = 63/2; unrelated 9/10·5 = 9/2; stop-the-line 9/2;
    ;; not-yet-evaluated 9/10·0 = 0.
    (is (= {:focused 101/2 :related 63/2 :unrelated 9/2
            :stop-the-line 9/2 :not-yet-evaluated 0}
           (tl/advance-c makeup seed :focused))))
  (testing "a second terminal ending adds to its own cell only (plus decay)"
    ;; from seed, :stop-the-line: focused 99/2; related 63/2; unrelated 9/2;
    ;; stop-the-line 9/2 + 1 = 11/2; nye 0.
    (is (= {:focused 99/2 :related 63/2 :unrelated 9/2
            :stop-the-line 11/2 :not-yet-evaluated 0}
           (tl/advance-c makeup seed :stop-the-line)))))

(deftest advance-c-not-yet-evaluated-decays-only
  (testing "Lean endingDelta: notYetEvaluated is not terminal, adds nothing"
    ;; ω·c exactly; hand-computed: 9/10·{55,35,5,5,0}.
    (is (= {:focused 99/2 :related 63/2 :unrelated 9/2
            :stop-the-line 9/2 :not-yet-evaluated 0}
           (tl/advance-c makeup seed :not-yet-evaluated)))))

(deftest missing-rate-throws
  (is (thrown? clojure.lang.ExceptionInfo
               (tl/advance-c {:omega-c 9/10} seed :focused)))
  (testing "the throw carries :kind :missing-rate"
    (is (= :missing-rate
           (try (tl/advance-c {:eta-c 1} seed :focused)
                (catch clojure.lang.ExceptionInfo e
                  (:kind (ex-data e)))))))
  (is (thrown? clojure.lang.ExceptionInfo
               (tl/initial-c (dissoc makeup :kappa)))))

(deftest c-preference-normalises
  ;; from seed: total 100 → {55/100, 35/100, 5/100, 5/100, 0}.
  (is (= {:focused 55/100 :related 35/100 :unrelated 5/100
          :stop-the-line 5/100 :not-yet-evaluated 0}
         (tl/c-preference seed)))
  (is (thrown? clojure.lang.ExceptionInfo
               (tl/c-preference {:focused 0 :related 0}))))

(deftest accumulate-a-raises-own-cell-moves-no-other
  (testing "machineAppendRaisesItsOwnCell: the pair's cell gains exactly w"
    (is (= {:s1 {:focused 3} :s2 {:unrelated 7}}
           (tl/accumulate-a {:s1 {:focused 2} :s2 {:unrelated 7}}
                            [{:ending-class :focused :terminal-state :s1}]))))
  (testing "machineAppendMovesNoOtherCell: other cells untouched, order-free fold"
    (let [before {:s1 {:focused 2} :s2 {:unrelated 7}}
          after (tl/accumulate-a before
                                 [{:ending-class :focused :terminal-state :s1}
                                  {:ending-class :focused :terminal-state :s1
                                   :weight 1/2}])]
      (is (= 7/2 (get-in after [:s1 :focused])))
      (is (= {:unrelated 7} (get after :s2)))
      ;; append order does not matter (Lean accumulate_append)
      (is (= after
             (tl/accumulate-a before
                              [{:ending-class :focused :terminal-state :s1
                                :weight 1/2}
                               {:ending-class :focused :terminal-state :s1}]))))))

(deftest a-likelihood-and-ambiguity
  (testing "one-hot column has zero entropy → ambiguity 0"
    (let [counts (tl/accumulate-a {} (repeat 4 {:ending-class :focused
                                                :terminal-state :s1}))]
      (is (= {:focused 1} (tl/a-likelihood counts :s1)))
      (is (zero? (double (tl/ambiguity counts {:s1 1}))))))
  (testing "a column with two observed endings has entropy ln 2"
    (let [counts (tl/accumulate-a {}
                                  [{:ending-class :focused :terminal-state :s1}
                                   {:ending-class :unrelated :terminal-state :s1}])
          col (tl/a-likelihood counts :s1)
          h (double (tl/ambiguity counts {:s1 1}))]
      (is (= {:focused 1/2 :unrelated 1/2} col))
      (is (< 0.69 h 0.70))
      (println "PRINTED ambiguity of a {1/2, 1/2} column:" h)
      (is (pos? h))))
  (testing "state belief mixes the columns (PolicyHorizon.stepAmbiguity)"
    (let [counts (tl/accumulate-a {}
                                  [{:ending-class :focused :terminal-state :s1}
                                   {:ending-class :unrelated :terminal-state :s2}
                                   {:ending-class :focused :terminal-state :s2}])]
      ;; s1 one-hot (H=0), s2 {1/2,1/2} (H=ln2); q = {s1 1/2, s2 1/2} → ln2/2.
      (is (< 0.34 (double (tl/ambiguity counts {:s1 1/2 :s2 1/2})) 0.35)))))

(deftest replay-real-outer-state
  (let [data-dir (io/file "/home/joe/code/futon2/data/wm-learning")
        real-makeup (edn/read-string (slurp (io/file data-dir "outer-makeup.edn")))
        outer-state (edn/read-string (slurp (io/file data-dir "outer-state.edn")))
        counts (tl/replay-consumptions real-makeup outer-state)
        preference (tl/c-preference counts)]
    (is (map? counts))
    (is (every? rational? (vals counts)))
    (let [fixed {:focused 55/100 :related 35/100 :unrelated 5/100
                 :stop-the-line 5/100}
          diff (into {}
                     (map (fn [[cls w]] [cls (- (get preference cls 0) w)]))
                     fixed)]
      (println "PRINTED replayed C counts:" counts)
      (println "PRINTED replayed C preference:" preference)
      (println "PRINTED diff from fixed 55/35/5/5:" diff))
    ;; sanity: normalised preference sums to 1 over the terminal classes
    (is (= 1 (reduce + 0 (map #(get preference % 0)
                              [:focused :related :unrelated :stop-the-line]))))))
