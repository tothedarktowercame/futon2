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

(deftest advance-c-trial-omega-once-per-trial
  (testing "hand check: seed {55,35,5,5,0}, η=1, ω=9/10, one trial with endings\n    [:focused :not-yet-evaluated :unrelated] → 9/10·seed + focused 1 + unrelated 1\n    (ω applied ONCE, not three times; nye adds nothing)"
    ;; focused 9/10·55 + 1 = 101/2; related 63/2; unrelated 9/10·5 + 1 = 11/2;
    ;; stop-the-line 9/2; not-yet-evaluated 0.
    (let [result (tl/advance-c-trial makeup seed
                                     [:focused :not-yet-evaluated :unrelated])]
      (println "PRINTED one trial [:focused :not-yet-evaluated :unrelated]:" result)
      (is (= {:focused 101/2 :related 63/2 :unrelated 11/2
              :stop-the-line 9/2 :not-yet-evaluated 0}
             result))))
  (testing "repeated terminal endings in one trial accumulate (Σ onehot)"
    (is (= {:focused 101/2 :related 63/2 :unrelated 9/2
            :stop-the-line 11/2 :not-yet-evaluated 0}
           (tl/advance-c-trial makeup seed
                               [:focused :not-yet-evaluated :stop-the-line]))))
  (testing "an empty trial is a trial with no observed outcome: ω·c, one decay"
    (is (= {:focused 99/2 :related 63/2 :unrelated 9/2
            :stop-the-line 9/2 :not-yet-evaluated 0}
           (tl/advance-c-trial makeup seed [])))))

(deftest omega-is-per-trial-not-per-epoch
  (testing "the same three endings as three one-epoch trials give a DIFFERENT result"
    (let [one-trial (tl/replay-trials makeup
                                      [[:focused :not-yet-evaluated :unrelated]])
          three-trials (tl/replay-trials makeup
                                         [[:focused] [:not-yet-evaluated]
                                          [:unrelated]])]
      (println "PRINTED one 3-epoch trial:" one-trial)
      (println "PRINTED three one-epoch trials:" three-trials)
      ;; one trial: as advance-c-trial-omega-once-per-trial.
      (is (= {:focused 101/2 :related 63/2 :unrelated 11/2
              :stop-the-line 9/2 :not-yet-evaluated 0}
             one-trial))
      ;; three trials, hand-computed:
      ;;   t1 :focused → {101/2, 63/2, 9/2, 9/2, 0}
      ;;   t2 :nye     → 9/10·t1 = {909/20, 567/20, 81/20, 81/20, 0}
      ;;   t3 :unrelated → 9/10·t2 + unrelated 1
      ;;                 = {8181/200, 5103/200, 929/200, 729/200, 0}
      (is (= {:focused 8181/200 :related 5103/200 :unrelated 929/200
              :stop-the-line 729/200 :not-yet-evaluated 0}
             three-trials))
      (is (not= one-trial three-trials)))))

(deftest advance-c-is-the-one-epoch-trial
  (is (= (tl/advance-c-trial makeup seed [:focused])
         (tl/advance-c makeup seed :focused)))
  (is (= (tl/advance-c-trial makeup seed [:not-yet-evaluated])
         (tl/advance-c makeup seed :not-yet-evaluated))))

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
  ;; R19 C-a: c-preference is softmax(ψ(c + 1/32)) (SPM spm_MDP_VB_X.m:365,
  ;; :382), no longer c/Σc.  From seed 55/35/5/5/0, by hand:
  ;; ψ(55+1/32) = 3.998787942938902, ψ(35+1/32) = 3.5418996493455217,
  ;; ψ(5+1/32) = 1.5130102961189156 (twice), ψ(0+1/32) = -32.5269532886061;
  ;; softmax → 0.5556257378741675, 0.3518505954252985,
  ;; 0.04626183335026696 (twice), 7.618237202235509e-17.  The zero count
  ;; gets a positive, negligible weight (the 1/32 regulariser), not 0.
  (let [p (tl/c-preference seed)]
    (doseq [[cls expected] {:focused 0.5556257378741675
                            :related 0.3518505954252985
                            :unrelated 0.04626183335026696
                            :stop-the-line 0.04626183335026696}]
      (is (< (Math/abs (- expected (get p cls))) 1e-12) (str cls)))
    (is (< 0 (:not-yet-evaluated p) 1e-15))
    (is (< (Math/abs (- 1.0 (reduce + (vals p)))) 1e-12)))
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
        ;; one consumption per trial (grouped by its own click count): the
        ;; pre-trial-identity behaviour, preserved as the print baseline
        counts (tl/replay-consumptions real-makeup outer-state :click-count-before)
        preference (tl/c-preference counts)]
    (is (map? counts))
    (is (every? rational? (vals counts)))
    (let [fixed {:focused 55/100 :related 35/100 :unrelated 5/100
                 :stop-the-line 5/100}
          diff (into {}
                     (map (fn [[cls w]] [cls (- (get preference cls 0) w)]))
                     fixed)]
      (println "PRINTED replayed C counts (one consumption per trial):" counts)
      (println "PRINTED replayed C preference:" preference)
      (println "PRINTED diff from fixed 55/35/5/5:" diff))
    ;; The preference is SPM's softmax(psi(c + 1/32)) over all five classes
    ;; (R19 C-a, e256ccc8f): doubles, so it sums to 1 within 1e-12, and the
    ;; null class carries mass (makeup :c-kit nye 15/100, 83423e522).
    (is (= #{:focused :related :unrelated :stop-the-line :not-yet-evaluated}
           (set (keys preference))))
    (is (< (Math/abs (- 1.0 (reduce + 0.0 (vals preference)))) 1e-12))))

(deftest replay-omega-1-is-grouping-invariant
  (testing "ω = 1 (no forgetting): grouping does not matter —\n    real outer-state replayed with any grouping gives\n    focused 56, related 35, unrelated 19, stop-the-line 19, null 15"
    (let [data-dir (io/file "/home/joe/code/futon2/data/wm-learning")
          real-makeup (edn/read-string (slurp (io/file data-dir "outer-makeup.edn")))
          outer-state (edn/read-string (slurp (io/file data-dir "outer-state.edn")))
          makeup-1 (assoc real-makeup :omega-c 1)
          ;; seed kappa * kit = {55,35,5,5,15} (makeup :c-kit nye 15/100,
          ;; 83423e522) + observed endings {focused 1, unrelated 14,
          ;; stop-the-line 14} = {56,35,19,19,15}. The 24 nye receipts are
          ;; absences (:classification-absence), not observed nulls, so they
          ;; add nothing; every observed class has a count > 0, so the SPM
          ;; mask (e256ccc8f) removes nothing here.
          expected {:focused 56 :related 35 :unrelated 19
                    :stop-the-line 19 :not-yet-evaluated 15}
          one-trial (tl/replay-consumptions makeup-1 outer-state
                                            (constantly :all))
          per-click (tl/replay-consumptions makeup-1 outer-state
                                            :click-count-before)
          per-run (tl/replay-consumptions makeup-1 outer-state :run-id)]
      (println "PRINTED ω=1 replay, one trial:" one-trial)
      (println "PRINTED ω=1 replay, per-click trials:" per-click)
      (println "PRINTED ω=1 replay, per-run-id trials:" per-run)
      (is (= expected one-trial))
      (is (= expected per-click))
      (is (= expected per-run)))))

(deftest unknown-ending-class-refuses
  (is (= :unknown-ending-class
         (try (tl/advance-c-trial {:eta-c 1 :omega-c 1} {:focused 1} [:focussed])
              :no-refusal
              (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))))

;;; ---------------------------------------------------------------------------
;;; E: habit prior over policies (Parr 2022 B.12, e = e + π)
;;;
;;; Hand-computed reference values.  Makeup: eta-e = 1, omega-e = 1,
;;; e-seed = 1.  Counts exact rationals where inputs are rational.
;;; ---------------------------------------------------------------------------

(def e-makeup {:eta-e 1 :omega-e 1 :e-seed 1})

(deftest advance-e-trial-hand-check
  (testing "e {a 1, b 1}, one trial with π {a 3/4, b 1/4}, η 1, ω 1"
    ;; hand: ω·e + η·π = {a 1 + 3/4, b 1 + 1/4} = {a 7/4, b 5/4}.
    (let [result (tl/advance-e-trial e-makeup {:a 1 :b 1} {:a 3/4 :b 1/4})]
      (println "PRINTED E hand check: e' =" result
               "; hand: ω·{a 1, b 1} + η·{a 3/4, b 1/4} = {a 7/4, b 5/4}")
      (is (= {:a 7/4 :b 5/4} result)))))

(deftest advance-e-trial-adds-the-final-posterior-once
  (testing "SPM spm_MDP_VB_X.m:1174 e = e + eta*u(:,T): one posterior per trial, mass 1 added"
    ;; hand: 1/2·{1,1} + {1/4, 3/4} = {3/4, 5/4}; total mass 1/2·2 + 1 = 2.
    (let [m {:eta-e 1 :omega-e 1/2 :e-seed 1}
          result (tl/advance-e-trial m {:a 1 :b 1} {:a 1/4 :b 3/4})]
      (println "PRINTED E one trial, ω=1/2, π_T {a 1/4 b 3/4}: e' =" result)
      (is (= {:a 3/4 :b 5/4} result))
      (is (= 2 (reduce + (vals result)))))))

(deftest advance-e-trial-refuses-a-sequence-of-posteriors
  (testing "a vector of per-epoch posteriors is not a posterior (the summed-over-epochs plant)"
    (is (= :invalid-posterior
           (try (tl/advance-e-trial {:eta-e 1 :omega-e 1 :e-seed 1} {:a 1 :b 1}
                                    [{:a 3/4 :b 1/4} {:a 1/4 :b 3/4}])
                :no-refusal
                (catch clojure.lang.ExceptionInfo e (:kind (ex-data e))))))))

(deftest advance-e-trial-seeds-new-policy-from-e-seed
  (testing "a policy id absent from e-counts starts at :e-seed"
    ;; b unseen → seeded at 1, then + 1/2: {a 1 + 1/2, b 1 + 1/2}.
    (is (= {:a 3/2 :b 3/2}
           (tl/advance-e-trial e-makeup {:a 1} {:a 1/2 :b 1/2}))))
  (testing "missing :e-seed for an unseen id is :missing-rate"
    (is (= :missing-rate
           (try (tl/advance-e-trial {:eta-e 1 :omega-e 1} {:a 1} {:a 1/2 :b 1/2})
                :no-refusal
                (catch clojure.lang.ExceptionInfo e (:kind (ex-data e))))))))

(deftest advance-e-trial-refuses-invalid-posterior
  (let [kind (fn [posterior]
               (try (tl/advance-e-trial e-makeup {:a 1 :b 1} posterior)
                    :no-refusal
                    (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))]
    (testing "posterior not summing to 1"
      (is (= :invalid-posterior (kind {:a 1/2 :b 2/5}))))
    (testing "π outside [0,1] even when the sum is 1"
      (is (= :invalid-posterior (kind {:a 6/5 :b -1/5}))))
    (testing "non-finite π"
      (is (= :invalid-posterior (kind {:a ##Inf :b 0.0}))))
    (testing "non-numeric π"
      (is (= :invalid-posterior (kind {:a :focused :b 0.0}))))))

(deftest advance-e-trial-missing-rate-throws
  (is (= :missing-rate
         (try (tl/advance-e-trial {:omega-e 1 :e-seed 1} {:a 1 :b 1}
                                  {:a 1/2 :b 1/2})
              :no-refusal
              (catch clojure.lang.ExceptionInfo e (:kind (ex-data e))))))
  (is (= :missing-rate
         (try (tl/advance-e-trial {:eta-e 1 :e-seed 1} {:a 1 :b 1}
                                  {:a 1/2 :b 1/2})
              :no-refusal
              (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))))

(deftest digamma-known-values
  (doseq [[x expected] [[1 -0.5772156649]
                        [2 0.4227843351]
                        [1/2 -1.9635100260]]]
    (is (< (Math/abs (- expected (tl/digamma x))) 1e-9)
        (str "ψ(" x ") ≈ " expected))))

(deftest ln-e-monotone-in-count
  (testing "a policy chosen often (larger count) gets the larger ln E"
    (let [e {:a 10 :b 1}
          ln (tl/ln-e e-makeup e [:a :b])]
      (println "PRINTED ln E for e = {a 10, b 1}:" ln)
      (is (> (get ln :a) (get ln :b))))
    (let [ln (tl/ln-e e-makeup {:a 1 :b 10} [:a :b])]
      (is (< (get ln :a) (get ln :b)))))
  (testing "an unseen id scores as its :e-seed count"
    (let [ln (tl/ln-e e-makeup {:a 10} [:a :b])]
      (is (> (get ln :a) (get ln :b))))))

(deftest ln-e-normalised-hand-check
  (testing "e {a 3, b 1}: ln(a/Σ) = ln(3/4), ln(b/Σ) = ln(1/4)"
    (let [ln (tl/ln-e-normalised e-makeup {:a 3 :b 1} [:a :b])]
      (is (< (Math/abs (- (Math/log 0.75) (get ln :a))) 1e-12))
      (is (< (Math/abs (- (Math/log 0.25) (get ln :b))) 1e-12))))
  (testing "monotone in count, like the digamma form"
    (let [ln (tl/ln-e-normalised e-makeup {:a 10 :b 1} [:a :b])]
      (is (> (get ln :a) (get ln :b)))))
  (testing "counts for an id outside IDS do not enter the normalisation"
    (let [ln (tl/ln-e-normalised e-makeup {:a 3 :b 1 :gone 96} [:a :b])
          lnd (tl/ln-e e-makeup {:a 3 :b 1 :gone 96} [:a :b])
          lnd0 (tl/ln-e e-makeup {:a 3 :b 1} [:a :b])]
      (is (< (Math/abs (- (Math/log 0.75) (get ln :a))) 1e-12))
      (is (< (Math/abs (- (Math/log 0.25) (get ln :b))) 1e-12))
      (is (= lnd0 lnd)))))

;;; ---------------------------------------------------------------------------
;;; Learned A: seed, per-trial update, composed emission (E-kimi-task-578)
;;;
;;; Hand-computed reference values.  Makeup: a-kappa 1, a-seed 1, eta-a 1,
;;; omega-a 1.  Seed counts (initial-a): a0 = a-kappa·[o = ĉ] + a-seed, so
;;; each column's diagonal cell is 2 and the three off-diagonal cells are 1
;;; (diag − off = a-kappa, Lean `initialA_diag_sub_off`).
;;; Pairs (the Q4 replay table):
;;;   ĉ :focused   → o focused ×1, stop-the-line ×2
;;;   ĉ :unrelated → o unrelated ×14, stop-the-line ×12
;;; After one trial (ω=1): column :focused = {f 3, r 1, u 1, stl 3} (Σ 8),
;;; column :unrelated = {f 1, r 1, u 16, stl 13} (Σ 31).

(def a-makeup
  {:a-kappa 1 :a-seed 1 :eta-a 1 :omega-a 1})

(def q4-pairs
  (concat [{:predicted :focused :ending-class :focused}
           {:predicted :focused :ending-class :stop-the-line}
           {:predicted :focused :ending-class :stop-the-line}]
          (repeat 14 {:predicted :unrelated :ending-class :unrelated})
          (repeat 12 {:predicted :unrelated :ending-class :stop-the-line})))

(def a-after-q4
  {:focused   {:focused 3 :related 1 :unrelated 1 :stop-the-line 3}
   :related   {:focused 1 :related 2 :unrelated 1 :stop-the-line 1}
   :unrelated {:focused 1 :related 1 :unrelated 16 :stop-the-line 13}
   :stop-the-line {:focused 1 :related 1 :unrelated 1 :stop-the-line 2}})

(deftest initial-a-seeds-all-16-cells
  (is (= {:focused   {:focused 2 :related 1 :unrelated 1 :stop-the-line 1}
          :related   {:focused 1 :related 2 :unrelated 1 :stop-the-line 1}
          :unrelated {:focused 1 :related 1 :unrelated 2 :stop-the-line 1}
          :stop-the-line {:focused 1 :related 1 :unrelated 1 :stop-the-line 2}}
         (tl/initial-a a-makeup))))

(deftest initial-a-seed-shaped-by-designed-emission
  (testing "a-kappa 1, a-seed 1/10: diagonal 11/10, off-diagonal 1/10"
    (let [a (tl/initial-a {:a-kappa 1 :a-seed 1/10})]
      (println "PRINTED initial-a (a-kappa 1, a-seed 1/10):" a)
      (is (= 11/10 (get-in a [:focused :focused])))
      (is (= 1/10 (get-in a [:focused :related])))))
  (testing "the diagonal minus the off-diagonal equals a-kappa (Lean initialA_diag_sub_off)"
    (doseq [s tl/terminal-classes
            o tl/terminal-classes
            :when (not= s o)]
      (is (= 1 (- (get-in (tl/initial-a {:a-kappa 1 :a-seed 1/10}) [s s])
                  (get-in (tl/initial-a {:a-kappa 1 :a-seed 1/10}) [s o]))))))
  (testing "emit-learned of that A: P(o = ĉ | ĉ) = 1.1/1.4 = 11/14 (hand value)"
    (let [a (tl/initial-a {:a-kappa 1 :a-seed 1/10})
          emitted (tl/emit-learned a {:focused 1})]
      (println "PRINTED emit-learned of the 1/1·10 seed, {:focused 1}:" emitted
               "(hand: P(o = ĉ | ĉ) = 1.1/1.4 =" (double 11/14) ")")
      (is (= 11/14 (get emitted :focused))))))

(deftest initial-a-refuses-bad-seed
  (testing "missing :a-kappa → :missing-rate"
    (is (= :missing-rate
           (:kind (try (tl/initial-a {:a-seed 1}) (catch Exception e (ex-data e)))))))
  (testing "missing :a-seed → :missing-rate"
    (is (= :missing-rate
           (:kind (try (tl/initial-a {:a-kappa 1}) (catch Exception e (ex-data e)))))))
  (testing "missing both → :missing-rate"
    (is (= :missing-rate
           (:kind (try (tl/initial-a {}) (catch Exception e (ex-data e)))))))
  (testing "zero :a-kappa → :invalid-rate"
    (is (= :invalid-rate
           (:kind (try (tl/initial-a {:a-kappa 0 :a-seed 1}) (catch Exception e (ex-data e)))))))
  (testing "non-numeric :a-kappa → :invalid-rate"
    (is (= :invalid-rate
           (:kind (try (tl/initial-a {:a-kappa "1" :a-seed 1}) (catch Exception e (ex-data e)))))))
  (testing "zero :a-seed → :invalid-rate (a zero cell is permanent under SPM's mask)"
    (is (= :invalid-rate
           (:kind (try (tl/initial-a {:a-kappa 1 :a-seed 0}) (catch Exception e (ex-data e)))))))
  (testing "negative :a-seed → :invalid-rate"
    (is (= :invalid-rate
           (:kind (try (tl/initial-a {:a-kappa 1 :a-seed -1}) (catch Exception e (ex-data e))))))))

(deftest advance-a-trial-reproduces-q4-table
  (testing "seed 1, η 1, ω 1, Q4 pairs → exact Q4 count table"
    (let [a (tl/advance-a-trial a-makeup (tl/initial-a a-makeup) q4-pairs)]
      (println "PRINTED learned-A counts after the Q4 trial:" a)
      (is (= a-after-q4 a))))
  (testing "normalised columns are exactly the Q4 likelihood table"
    (let [a (tl/advance-a-trial a-makeup (tl/initial-a a-makeup) q4-pairs)]
      (println "PRINTED A(·|:focused):" (tl/a-likelihood a :focused))
      (println "PRINTED A(·|:unrelated):" (tl/a-likelihood a :unrelated))
      (is (= {:focused 3/8 :related 1/8 :unrelated 1/8 :stop-the-line 3/8}
             (tl/a-likelihood a :focused)))
      (is (= {:focused 1/31 :related 1/31 :unrelated 16/31 :stop-the-line 13/31}
             (tl/a-likelihood a :unrelated))))))

(deftest advance-a-trial-omega-once-per-trial
  (testing "one trial of two pairs with ω=1/2: ω applied ONCE, not per pair.
    Hand check: a-kappa 1, a-seed 1 (seed: diagonal 2, off-diagonal 1), η=1,
    pairs [{:predicted :focused :ending-class :focused}
    {:predicted :focused :ending-class :stop-the-line}].
    a' = 1/2·a + Σ pairs:
      column :focused = {f 1+1=2, r 1/2, u 1/2, stl 1/2+1=3/2},
      every other column halved: diagonal 1, off-diagonal 1/2.
    (If ω were applied per pair, the second pair would see the halved
    column and give {f 3/4+1, …} — a different table.)"
    (let [a (tl/advance-a-trial {:a-kappa 1 :a-seed 1 :eta-a 1 :omega-a 1/2}
                                (tl/initial-a {:a-kappa 1 :a-seed 1})
                                [{:predicted :focused :ending-class :focused}
                                 {:predicted :focused :ending-class :stop-the-line}])]
      (println "PRINTED one trial of two pairs, ω=1/2:" a)
      (is (= {:focused   {:focused 2 :related 1/2 :unrelated 1/2 :stop-the-line 3/2}
              :related   {:focused 1/2 :related 1 :unrelated 1/2 :stop-the-line 1/2}
              :unrelated {:focused 1/2 :related 1/2 :unrelated 1 :stop-the-line 1/2}
              :stop-the-line {:focused 1/2 :related 1/2 :unrelated 1/2 :stop-the-line 1}}
             a)))))

(deftest advance-a-trial-refuses-non-terminal-classes
  (testing ":ending/not-yet-evaluated is not a trial outcome"
    (is (= :unknown-ending-class
           (:kind (try (tl/advance-a-trial a-makeup (tl/initial-a a-makeup)
                                           [{:predicted :focused
                                             :ending-class :ending/not-yet-evaluated}])
                       (catch Exception e (ex-data e)))))))
  (testing "a :predicted outside the four terminal classes"
    (is (= :unknown-ending-class
           (:kind (try (tl/advance-a-trial a-makeup (tl/initial-a a-makeup)
                                           [{:predicted :not-yet-evaluated
                                             :ending-class :focused}])
                       (catch Exception e (ex-data e)))))))
  (testing "missing rates → :missing-rate"
    (is (= :missing-rate
           (:kind (try (tl/advance-a-trial {:a-kappa 1 :a-seed 1 :omega-a 1}
                                           (tl/initial-a {:a-kappa 1 :a-seed 1})
                                           q4-pairs)
                       (catch Exception e (ex-data e))))))))

(deftest emit-learned-on-terminal-onehot
  (let [a (tl/advance-a-trial a-makeup (tl/initial-a a-makeup) q4-pairs)
        emitted (tl/emit-learned a {:focused 1})]
    (testing "emit-learned on {:focused 1} is exactly A(·|:focused)"
      (println "PRINTED emit-learned {:focused 1}:" emitted)
      (is (= {:focused 3/8 :related 1/8 :unrelated 1/8 :stop-the-line 3/8}
             emitted)))
    (testing "the emission sums to 1 and no entry is 0 (−ln q finite everywhere)"
      (is (= 1 (reduce + 0 (vals emitted))))
      (is (every? pos? (vals emitted))))
    (testing "a mixed onehot mixes the columns and still sums to 1"
      (let [mixed (tl/emit-learned a {:focused 1/2 :unrelated 1/2})]
        (println "PRINTED emit-learned mixed {:focused 1/2 :unrelated 1/2}:" mixed)
        (is (= 1 (reduce + 0 (vals mixed))))
        (is (= {:focused (+ (* 1/2 3/8) (* 1/2 1/31))
                :related (+ (* 1/2 1/8) (* 1/2 1/31))
                :unrelated (+ (* 1/2 1/8) (* 1/2 16/31))
                :stop-the-line (+ (* 1/2 3/8) (* 1/2 13/31))}
               mixed))))))

(deftest emit-learned-passes-not-yet-evaluated-through
  (testing "the pre-horizon emission composes with nothing"
    (is (= {:ending/not-yet-evaluated 1}
           (tl/emit-learned (tl/initial-a a-makeup)
                            {:ending/not-yet-evaluated 1}))))
  (testing "any other non-terminal key is refused"
    (is (= :unknown-ending-class
           (:kind (try (tl/emit-learned (tl/initial-a a-makeup) {:something 1})
                       (catch Exception e (ex-data e))))))))

(deftest ambiguity-of-learned-column
  (testing "ambiguity of {:focused 1} under the learned A is > 0 and equals the
    hand-computed entropy −(3/8 ln 3/8 + 1/8 ln 1/8 + 1/8 ln 1/8 + 3/8 ln 3/8)"
    (let [a (tl/advance-a-trial a-makeup (tl/initial-a a-makeup) q4-pairs)
          h (tl/ambiguity a {:focused 1})
          hand (- (+ (* (/ 3.0 8.0) (Math/log (/ 3.0 8.0)))
                     (* (/ 1.0 8.0) (Math/log (/ 1.0 8.0)))
                     (* (/ 1.0 8.0) (Math/log (/ 1.0 8.0)))
                     (* (/ 3.0 8.0) (Math/log (/ 3.0 8.0)))))]
      (println "PRINTED ambiguity of {:focused 1}:" h "(hand:" hand ")")
      (is (pos? h))
      (is (< (Math/abs (- h hand)) 1e-12)))))

;;; ---------------------------------------------------------------------------
;;; Weighted pairs (E-kimi-task-579): SPM learns a from o ⊗ X, X the state
;;; posterior, so a non-point q(ĉ) contributes q(ĉ)-weighted counts.
;;; ---------------------------------------------------------------------------

(deftest advance-a-trial-weighted-pair-rises-by-eta-times-weight
  (testing "{:predicted :focused :ending-class :focused :weight 1/2} with a-kappa 1,
    a-seed 1, η 1, ω 1: the (:focused, :focused) cell rises by exactly η·w = 1/2
    → 2 + 1/2 = 5/2; every other cell stays at the seed (diagonal 2,
    off-diagonal 1).  If :weight were ignored the cell would be 3."
    (let [a (tl/advance-a-trial a-makeup (tl/initial-a a-makeup)
                                [{:predicted :focused :ending-class :focused
                                  :weight 1/2}])]
      (println "PRINTED weighted pair w=1/2, η=1:" a)
      (is (= {:focused   {:focused 5/2 :related 1 :unrelated 1 :stop-the-line 1}
              :related   {:focused 1 :related 2 :unrelated 1 :stop-the-line 1}
              :unrelated {:focused 1 :related 1 :unrelated 2 :stop-the-line 1}
              :stop-the-line {:focused 1 :related 1 :unrelated 1 :stop-the-line 2}}
             a))))
  (testing "no :weight key is exactly :weight 1"
    (is (= (tl/advance-a-trial a-makeup (tl/initial-a a-makeup)
                               [{:predicted :focused :ending-class :focused}])
           (tl/advance-a-trial a-makeup (tl/initial-a a-makeup)
                               [{:predicted :focused :ending-class :focused
                                 :weight 1}]))))
  (testing "weight 0 is allowed and adds nothing (ω=1: the table is unchanged)"
    (is (= (tl/initial-a a-makeup)
           (tl/advance-a-trial a-makeup (tl/initial-a a-makeup)
                               [{:predicted :focused :ending-class :focused
                                 :weight 0}]))))
  (testing "two weighted cells of one mixed q(ĉ) split η between the columns"
    (let [a (tl/advance-a-trial a-makeup (tl/initial-a a-makeup)
                                [{:predicted :focused :ending-class :unrelated
                                  :weight 1/2}
                                 {:predicted :unrelated :ending-class :unrelated
                                  :weight 1/2}])]
      (is (= 3/2 (get-in a [:focused :unrelated])))
      (is (= 5/2 (get-in a [:unrelated :unrelated]))))))

(deftest advance-a-trial-refuses-invalid-weight
  (let [try-weight (fn [w]
                     (:kind (try (tl/advance-a-trial
                                  a-makeup (tl/initial-a a-makeup)
                                  [{:predicted :focused :ending-class :focused
                                    :weight w}])
                                 (catch Exception e (ex-data e)))))]
    (testing "above 1"
      (is (= :invalid-weight (try-weight 2)))
      (is (= :invalid-weight (try-weight 3/2))))
    (testing "below 0"
      (is (= :invalid-weight (try-weight -1/2))))
    (testing "non-finite"
      (is (= :invalid-weight (try-weight ##NaN)))
      (is (= :invalid-weight (try-weight ##Inf))))
    (testing "non-number"
      (is (= :invalid-weight (try-weight "1/2")))
      (is (= :invalid-weight (try-weight :half))))))
