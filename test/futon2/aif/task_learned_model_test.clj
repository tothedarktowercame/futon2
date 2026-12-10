(ns futon2.aif.task-learned-model-test
  "E-kimi-task-585: the learned C and A counts replayed from an outer
  state's consumption receipts (futon2.aif.task-learned-model)."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.task-learned-model :as learned]
            [futon2.aif.task-learning :as task-learning]))

;;; ---------------------------------------------------------------------------
;;; Fixture: three one-click consumptions and one two-epoch trial
;;; ---------------------------------------------------------------------------

(def fixture-makeup
  {:kappa 1
   :c-kit {:focused 1/2 :related 1/4 :unrelated 1/8
           :stop-the-line 1/8 :not-yet-evaluated 0}
   :eta-c 1 :omega-c 1/2
   :a-kappa 1 :a-seed 1/10 :eta-a 1 :omega-a 1/2
   :eta-e 1 :omega-e 1/2 :e-seed 1})

(def no-posterior-selection-of
  "selection-of stub for the C/A fixture receipts: a selection with no
  :policy-posterior (a pre-piece-0 record), so every click is an E skip
  with :reason :no-policy-posterior."
  (constantly {}))

(def fixture-predictions
  "The point-mass q(ĉ) the stub replay-one returns per run-id."
  {"r1" {:focused 1}
   "r2" {:focused 1}
   "r3" {:related 1}
   "r4" {:focused 1}
   "r5" {:focused 1}})

(defn- receipt
  [run-id click ending-class & {:keys [trial-id epoch]}]
  (cond-> {:run-id run-id
           :click-count-before click
           :ending {:ending-class ending-class}}
    trial-id (assoc :trial-epoch {:trial-id trial-id :epoch epoch
                                  :term :none :reason :fixture})))

(def fixture-receipts
  [(receipt "r1" 0 :focused)
   (receipt "r2" 1 :unrelated)
   (receipt "r3" 2 :focused)
   (receipt "r4" 3 :focused :trial-id "t1" :epoch 1)
   (receipt "r5" 4 :stop-the-line :trial-id "t1" :epoch 2)])

(defn fixture-state
  ([] (fixture-state fixture-receipts))
  ([receipts]
   {:schema :wm/outer-state-v1
    :outer/consumptions (into {} (map (juxt :run-id identity)) receipts)}))

(defn stub-replay-one
  "replay-one stub: the receipt's own ending class with the fixture's
  point-mass prediction, or a thrown typed refusal when the fixture maps
  the run-id to an ex-info."
  [receipt]
  (let [p (get fixture-predictions (:run-id receipt))]
    (if (instance? clojure.lang.ExceptionInfo p)
      (throw p)
      {:run-id (:run-id receipt)
       :ending-class (get-in receipt [:ending :ending-class])
       :predicted p})))

(def expected-c
  "advance-c-trial applied by hand: ω = 1/2 applied once per trial, the
  two-epoch trial's endings summed in one update."
  (task-learning/replay-trials fixture-makeup
                               [[:focused] [:unrelated] [:focused]
                                [:focused :stop-the-line]]))

(def expected-a
  "advance-a-trial applied by hand, one call per trial: the two-epoch
  trial advances ONCE with both pairs."
  (reduce (fn [a pairs] (task-learning/advance-a-trial fixture-makeup a pairs))
          (task-learning/initial-a fixture-makeup)
          [[{:predicted :focused :ending-class :focused}]
           [{:predicted :focused :ending-class :unrelated}]
           [{:predicted :related :ending-class :focused}]
           [{:predicted :focused :ending-class :focused}
            {:predicted :focused :ending-class :stop-the-line}]]))

(deftest fixture-matches-hand-replay
  (let [model (learned/learned-model fixture-makeup (fixture-state)
                                     {:replay-one stub-replay-one
                                      :selection-of no-posterior-selection-of})]
    (println :k585-fixture {:c (:c model) :a-counts (:a-counts model)
                            :trials (:trials model) :skipped (:skipped model)})
    (is (= 4 (:trials model)) "three one-click trials + one two-epoch trial")
    (is (= expected-c (:c model)))
    (is (= expected-a (:a-counts model)))
    (is (= [] (remove #(= :e (:for %)) (:skipped model))) "no A-pair skips")
    (is (= 5 (count (filter #(= :e (:for %)) (:skipped model))))
        "every fixture receipt is a pre-piece-0 E skip")
    (is (every? #(= :no-policy-posterior (:reason %))
                (filter #(= :e (:for %)) (:skipped model))))
    (is (= {} (:e-counts model))
        "no pi anywhere: E never advances, omega_e never applied")
    (testing "hand-computed C cells (κ=1, η=1, ω=1/2; ω ONCE for the trial)"
      ;; c0 = c-kit; trials [:focused] [:unrelated] [:focused] [:focused :stop-the-line]
      (is (= 53/32 (get (:c model) :focused)))
      (is (= 1/64 (get (:c model) :related)))
      (is (= 33/128 (get (:c model) :unrelated)))
      (is (= 129/128 (get (:c model) :stop-the-line)))
      (is (= 0 (get (:c model) :not-yet-evaluated))))
    (testing "ω per RECEIPT instead of per trial would give 117/64, not 53/32"
      (is (not= 117/64 (get (:c model) :focused))))
    (testing "hand-computed A cells (a-kappa 1, a-seed 1/10, η_a=1, ω_a=1/2)"
      ;; a0 diag 11/10, off 1/10.  ω_a chains across trials:
      ;; t1 pair (f,f):   a1(f,f) = 11/20 + 1 = 31/20; a1(f,u) = 1/20
      ;; t2 pair (f,u):   a2(f,f) = 31/40; a2(f,u) = 1/40 + 1 = 41/40
      ;; t3 pair (r,f):   a3(f,f) = 31/80; a3(f,u) = 41/80; a3(r,f) = 1/80 + 1 = 81/80
      ;; t4 pairs (f,f),(f,stl), ω ONCE: a4(f,f) = 31/160 + 1 = 191/160,
      ;;   a4(f,u) = 41/160, a4(r,f) = 81/160, a4(f,stl) = 1/160 + 1 = 161/160
      (is (= 191/160 (get-in (:a-counts model) [:focused :focused])))
      (is (= 41/160 (get-in (:a-counts model) [:focused :unrelated])))
      (is (= 81/160 (get-in (:a-counts model) [:related :focused])))
      (is (= 161/160 (get-in (:a-counts model) [:focused :stop-the-line])))
      (testing "ω_a per receipt would give 191/320 at (:focused,:focused)"
        (is (not= 191/320 (get-in (:a-counts model) [:focused :focused])))))))

(deftest skipped-receipt-is-listed-and-changes-nothing
  (let [extra (receipt "rX" 3 :not-yet-evaluated :trial-id "t1" :epoch 0)
        ;; The skipped receipt is an extra epoch inside the two-epoch
        ;; trial: the trial still decays once either way, and the
        ;; not-yet-evaluated ending adds no delta (C) and no pair (A).
        model (learned/learned-model fixture-makeup
                                     (fixture-state (conj fixture-receipts extra))
                                     {:replay-one stub-replay-one
                                      :selection-of no-posterior-selection-of})
        base (learned/learned-model fixture-makeup (fixture-state)
                                    {:replay-one stub-replay-one
                                     :selection-of no-posterior-selection-of})]
    (is (= [{:run-id "rX" :reason :non-terminal-ending
             :ending-class :not-yet-evaluated}]
           (remove #(= :e (:for %)) (:skipped model))))
    (is (= (:c base) (:c model)) "identical C counts without the receipt")
    (is (= (:a-counts base) (:a-counts model)) "identical A counts without it")
    (is (= (:e-counts base) (:e-counts model)) "identical E counts without it")
    (is (= (:trials base) (:trials model)))
    (testing "a receipt whose pins cannot be replayed is skipped with the typed kind"
      (let [throwing (receipt "r9" 5 :focused)
            model2 (learned/learned-model
                    fixture-makeup
                    (fixture-state (conj fixture-receipts throwing))
                    {:replay-one (fn [r]
                                   (if (= "r9" (:run-id r))
                                     (throw (ex-info "pin mismatch"
                                                     {:kind :pin-sha256-mismatch
                                                      :run-id "r9"}))
                                     (stub-replay-one r)))
                     :selection-of no-posterior-selection-of})]
        (is (= [{:run-id "r9" :reason :pin-sha256-mismatch}]
               (remove #(= :e (:for %))
                       (filter #(= "r9" (:run-id %)) (:skipped model2)))))
        ;; r9 is its own one-click trial: its C class still counts (C
        ;; needs no pins) and its trial still advances A once with no pair.
        (is (= (task-learning/advance-c-trial fixture-makeup expected-c [:focused])
               (:c model2)))
        (is (= (task-learning/advance-a-trial fixture-makeup expected-a [])
               (:a-counts model2)))))))

(deftest missing-a-kappa-throws-missing-rate
  (let [e (try (learned/learned-model (dissoc fixture-makeup :a-kappa)
                                      (fixture-state)
                                      {:replay-one stub-replay-one
                                       :selection-of no-posterior-selection-of})
               nil
               (catch clojure.lang.ExceptionInfo e (ex-data e)))]
    (is (= :missing-rate (:kind e)))
    (is (= :a-kappa (:rate e)))))

;;; ---------------------------------------------------------------------------
;;; E fixture (E-kimi-task-586): two pi-bearing trials and one pre-piece-0
;;; ---------------------------------------------------------------------------

(def e-fixture-receipts
  [(receipt "e1" 0 :focused)
   (receipt "e2" 1 :focused)
   (receipt "e3" 2 :focused)])

(def e-fixture-selection-of
  "selection-of stub: e1's pinned selection has pi {a 3/4, b 1/4}, e2's
  has pi {a 1/4, stopping 3/4} (b absent; stopping newly seen), e3's is a
  pre-piece-0 record with no :policy-posterior."
  (fn [receipt]
    (case (:run-id receipt)
      "e1" {:policy-posterior {:terms {:a {:pi 3/4} :b {:pi 1/4}}}}
      "e2" {:policy-posterior {:terms {:a {:pi 1/4} :stopping {:pi 3/4}}}}
      "e3" {})))

(def e-fixture-predictions
  {"e1" {:focused 1} "e2" {:focused 1} "e3" {:focused 1}})

(defn- e-stub-replay-one [receipt]
  {:run-id (:run-id receipt)
   :ending-class (get-in receipt [:ending :ending-class])
   :predicted (get e-fixture-predictions (:run-id receipt))})

(deftest e-counts-fixture-hand-check
  (let [model (learned/learned-model fixture-makeup
                                     (fixture-state e-fixture-receipts)
                                     {:replay-one e-stub-replay-one
                                      :selection-of e-fixture-selection-of})]
    (println :k586-e-fixture {:e-counts (:e-counts model)
                              :e-skips (filter #(= :e (:for %))
                                               (:skipped model))})
    (testing "hand-applied advance-e-trial, eta 1, omega 1/2, e-seed 1"
      ;; trial e1, pi {a 3/4, b 1/4}, both seeded at 1:
      ;;   a = 1/2*1 + 3/4 = 5/4 ; b = 1/2*1 + 1/4 = 3/4
      ;; trial e2, pi {a 1/4, stopping 3/4}; stopping seeded at 1, b absent:
      ;;   a = 1/2*5/4 + 1/4 = 7/8 ; b = 1/2*3/4 + 0 = 3/8 (kept, decayed)
      ;;   stopping = 1/2*1 + 3/4 = 5/4 (new id starts at the seed)
      (is (= 7/8 (get (:e-counts model) :a)))
      (is (= 3/8 (get (:e-counts model) :b)))
      (is (= 5/4 (get (:e-counts model) :stopping)))
      (is (= {:a 7/8 :b 3/8 :stopping 5/4} (:e-counts model))))
    (testing "the pre-piece-0 click e3 is skipped, never a zero/uniform pi"
      (is (= [{:run-id "e3" :reason :no-policy-posterior :for :e}]
             (filter #(= :e (:for %)) (:skipped model)))))
    (testing "e3's trial had no pi: E unchanged, omega_e NOT applied"
      ;; Applying omega_e to the no-pi trial would give b = 1/2*3/8 = 3/16
      ;; (and a = 7/16, stopping = 5/8).  The plant check mutates exactly
      ;; this; the equality assertions above are what catches it.
      (is (not= 3/16 (get (:e-counts model) :b))))))

(deftest missing-e-rate-throws-missing-rate
  (doseq [rate-key [:eta-e :omega-e :e-seed]]
    (let [e (try (learned/learned-model (dissoc fixture-makeup rate-key)
                                        (fixture-state e-fixture-receipts)
                                        {:replay-one e-stub-replay-one
                                         :selection-of e-fixture-selection-of})
                 nil
                 (catch clojure.lang.ExceptionInfo e (ex-data e)))]
      (is (= :missing-rate (:kind e)) (str rate-key))
      (is (= rate-key (:rate e))))))

;;; ---------------------------------------------------------------------------
;;; Live outer state (read-only; the file is copied to /tmp first)
;;; ---------------------------------------------------------------------------

(deftest live-outer-state-replays
  (let [src (io/file "/home/joe/code/futon2/data/wm-learning/outer-state.edn")
        tmp (io/file "/tmp/k585-live-outer-state.edn")
        _ (io/copy src tmp)
        outer (edn/read-string (slurp tmp))
        live-makeup (edn/read-string
                     (slurp "/home/joe/code/futon2/data/wm-learning/outer-makeup.edn"))
        ;; TEST values for the A rates — the makeup file does not carry
        ;; the learned-A keys yet; the C rates are the makeup's own.
        ;; E-kimi-task-586: test values for the E rates likewise.
        makeup (merge live-makeup
                      {:a-kappa 1 :a-seed 1/10 :eta-a 1 :omega-a 1
                       :eta-e 1 :omega-e 1 :e-seed 1})
        model (learned/learned-model makeup outer)
        normalised-a (into {}
                           (map (fn [[state _]]
                                  [state (task-learning/a-likelihood
                                          (:a-counts model) state)]))
                           (:a-counts model))
        e-skips (filter #(= :e (:for %)) (:skipped model))
        no-posterior-skips (filter #(= :no-policy-posterior (:reason %)) e-skips)]
    (println :k585-live {:c (:c model)
                         :normalised-a normalised-a
                         :trials (:trials model)
                         :skipped (:skipped model)})
    (println :k586-live {:e-counts (:e-counts model)
                         :no-policy-posterior-skips (count no-posterior-skips)
                         :other-e-skips (count (remove #(= :no-policy-posterior (:reason %))
                                                       e-skips))
                         :any-pi-bearing-consumption (boolean (seq (:e-counts model)))})
    (is (map? (:c model)))
    (is (map? (:e-counts model)))
    (is (pos? (:trials model)))
    (is (every? (fn [[_ col]]
                  (< (Math/abs (- 1.0 (double (reduce + (vals col))))) 1e-9))
                normalised-a)
        "each normalised A column is a distribution")))

;;; ---------------------------------------------------------------------------
;;; learned-e (E-kimi-task-587): the E fold alone, for the task choice
;;; ---------------------------------------------------------------------------

(deftest learned-e-replays-the-e-fold
  ;; learned-e must be the same E fold learned-model runs — the choice
  ;; (outer-select/select) pays only for E, not the A re-scoring.
  (let [e (learned/learned-e fixture-makeup (fixture-state e-fixture-receipts)
                             {:selection-of e-fixture-selection-of})
        model (learned/learned-model fixture-makeup
                                     (fixture-state e-fixture-receipts)
                                     {:replay-one e-stub-replay-one
                                      :selection-of e-fixture-selection-of})]
    (println :k587-learned-e {:e-counts (:e-counts e)
                              :skipped (:skipped e) :trials (:trials e)})
    (is (= (:e-counts model) (:e-counts e))
        "one E fold: learned-model's E part is learned-e's")
    (is (= (:e-source model) (:e-source e)))
    (is (= (:trials model) (:trials e)))
    (is (= (filter #(= :e (:for %)) (:skipped model)) (:skipped e))
        "learned-e's skips are the E entries of learned-model's :skipped")
    (is (= {:a 7/8 :b 3/8 :stopping 5/4} (:e-counts e))
        "same hand check as e-counts-fixture-hand-check")))

(deftest learned-e-validates-the-rates-eagerly
  ;; The choice calls learned-e on every click; an absent E rate must throw
  ;; :missing-rate even on a state with no receipts at all — the choice
  ;; refuses a partial makeup rather than discovering the hole mid-trial.
  (doseq [rate-key [:eta-e :omega-e :e-seed]]
    (let [e (try (learned/learned-e (dissoc fixture-makeup rate-key)
                                    (fixture-state [])
                                    {:selection-of e-fixture-selection-of})
                 nil
                 (catch clojure.lang.ExceptionInfo e (ex-data e)))]
      (is (= :missing-rate (:kind e)) (str rate-key))
      (is (= rate-key (:rate e))))))

(deftest live-outer-state-learned-e-wall-time
  ;; The acceptance print: learned-e runs on every click, so print its wall
  ;; time on the live outer-state copy.  The live makeup carries no E keys
  ;; yet (claude-32's migration step); test values are merged in memory,
  ;; never written to disk.  E-kimi-task-589: cold AND warm — the
  ;; pi-read-cache (keyed [run-id record-pin-sha256], the selection being
  ;; immutable under its pin) is reset before the cold run so earlier
  ;; tests in this JVM do not pre-warm it.
  (let [src (io/file "/home/joe/code/futon2/data/wm-learning/outer-state.edn")
        tmp (io/file "/tmp/k587-live-outer-state.edn")
        _ (io/copy src tmp)
        outer (edn/read-string (slurp tmp))
        live-makeup (edn/read-string
                     (slurp "/home/joe/code/futon2/data/wm-learning/outer-makeup.edn"))
        makeup (merge live-makeup {:eta-e 1 :omega-e 1 :e-seed 1})
        _ (reset! @#'learned/pi-read-cache {})
        t0 (System/nanoTime)
        e (learned/learned-e makeup outer {})
        cold-ms (/ (double (- (System/nanoTime) t0)) 1e6)
        t1 (System/nanoTime)
        e2 (learned/learned-e makeup outer {})
        warm-ms (/ (double (- (System/nanoTime) t1)) 1e6)
        candidate-ids [:operator-focus :giraffe-order--chain-3 :stopping]
        fallbacks (count (remove #(contains? (:e-counts e) %) candidate-ids))]
    (println :k587-live {:e-counts (:e-counts e)
                         :trials (:trials e)
                         :e-skips (count (:skipped e))
                         :skip-reasons (frequencies (map :reason (:skipped e)))
                         :seed-fallbacks-of-three-candidate-ids fallbacks
                         :cold-wall-ms cold-ms
                         :warm-wall-ms warm-ms
                         :cold-cache (get-in e [:e-source :cache])
                         :warm-cache (get-in e2 [:e-source :cache])})
    (is (map? (:e-counts e)))
    (is (= (update e :e-source dissoc :cache)
           (update e2 :e-source dissoc :cache))
        "the cache changes nothing but the cache counts: warm replays cold")
    (is (zero? (get-in e [:e-source :cache :hits])) "a cold cache misses")
    (is (= (get-in e [:e-source :cache :misses])
           (get-in e2 [:e-source :cache :hits]))
        "every cold miss is a warm hit")))

;;; ---------------------------------------------------------------------------
;;; The pi read cache (E-kimi-task-589)
;;; ---------------------------------------------------------------------------

(deftest pi-cache-keyed-by-run-id-and-record-pin
  ;; The cache key is [run-id record-pin-sha256]: the same run-id under a
  ;; DIFFERENT record-pin sha is a cache MISS (the receipt was re-pinned to
  ;; another record — a different read), and a repeat of the same pair is a
  ;; hit that does not call selection-of again.
  ;;
  ;; PLANT TARGET (589 plant): a cache keyed by run-id ONLY makes the third
  ;; call below a bogus hit — @calls stays 2 instead of reaching 3 — and
  ;; this test fails.  (Caught and restored during 589; see the report.)
  (let [calls (atom 0)
        counting-selection-of (fn [_]
                                (swap! calls inc)
                                {:policy-posterior {:terms {:a {:pi 1}}}})
        rec (fn [sha] {:run-id "k589-c1" :click-count-before 0
                       :ending {:ending-class :focused
                                :record-pin {:path "/tmp/k589-no-file"
                                             :sha256 sha}}})
        run (fn [sha]
              (learned/learned-e fixture-makeup
                                 (fixture-state [(rec sha)])
                                 {:selection-of counting-selection-of}))]
    (reset! @#'learned/pi-read-cache {})
    (let [first-run (run "k589-sha-a")]
      (is (= 1 @calls) "first read calls selection-of")
      (is (= {:hits 0 :misses 1} (get-in first-run [:e-source :cache]))))
    (let [second-run (run "k589-sha-a")]
      (is (= 1 @calls) "same [run-id sha]: a hit, selection-of not called")
      (is (= {:hits 1 :misses 0} (get-in second-run [:e-source :cache]))))
    (let [third-run (run "k589-sha-b")]
      (is (= 2 @calls)
          "same run-id, different record-pin sha: a cache MISS — the pin changed")
      (is (= {:hits 0 :misses 1} (get-in third-run [:e-source :cache]))))
    (testing "a skip is cached too (the pins fix the skip)"
      (let [skip-rec {:run-id "k589-c2" :click-count-before 0
                      :ending {:ending-class :focused
                               :record-pin {:path "/tmp/k589-no-file"
                                            :sha256 "k589-sha-c"}}}
            throwing-selection-of (fn [_]
                                    (swap! calls inc)
                                    (throw (ex-info "pin gone"
                                                    {:kind :pin-missing})))
            run-skip (fn []
                       (learned/learned-e fixture-makeup
                                          (fixture-state [skip-rec])
                                          {:selection-of throwing-selection-of}))]
        (is (= [{:run-id "k589-c2" :reason :pin-missing :for :e}]
               (:skipped (run-skip))))
        (is (= (:skipped (run-skip))
               [{:run-id "k589-c2" :reason :pin-missing :for :e}])
            "second run replays the cached skip without calling selection-of")
        (is (= 3 @calls) "the skip's second read was a hit")))))
