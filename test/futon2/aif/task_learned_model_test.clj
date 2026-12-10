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
   :a-kappa 1 :a-seed 1/10 :eta-a 1 :omega-a 1/2})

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
                                     {:replay-one stub-replay-one})]
    (println :k585-fixture {:c (:c model) :a-counts (:a-counts model)
                            :trials (:trials model) :skipped (:skipped model)})
    (is (= 4 (:trials model)) "three one-click trials + one two-epoch trial")
    (is (= expected-c (:c model)))
    (is (= expected-a (:a-counts model)))
    (is (= [] (:skipped model)))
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
                                     {:replay-one stub-replay-one})
        base (learned/learned-model fixture-makeup (fixture-state)
                                    {:replay-one stub-replay-one})]
    (is (= [{:run-id "rX" :reason :non-terminal-ending
             :ending-class :not-yet-evaluated}]
           (:skipped model)))
    (is (= (:c base) (:c model)) "identical C counts without the receipt")
    (is (= (:a-counts base) (:a-counts model)) "identical A counts without it")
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
                                     (stub-replay-one r)))})]
        (is (= [{:run-id "r9" :reason :pin-sha256-mismatch}]
               (filter #(= "r9" (:run-id %)) (:skipped model2))))
        ;; r9 is its own one-click trial: its C class still counts (C
        ;; needs no pins) and its trial still advances A once with no pair.
        (is (= (task-learning/advance-c-trial fixture-makeup expected-c [:focused])
               (:c model2)))
        (is (= (task-learning/advance-a-trial fixture-makeup expected-a [])
               (:a-counts model2)))))))

(deftest missing-a-kappa-throws-missing-rate
  (let [e (try (learned/learned-model (dissoc fixture-makeup :a-kappa)
                                      (fixture-state)
                                      {:replay-one stub-replay-one})
               nil
               (catch clojure.lang.ExceptionInfo e (ex-data e)))]
    (is (= :missing-rate (:kind e)))
    (is (= :a-kappa (:rate e)))))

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
        makeup (merge live-makeup
                      {:a-kappa 1 :a-seed 1/10 :eta-a 1 :omega-a 1})
        model (learned/learned-model makeup outer)
        normalised-a (into {}
                           (map (fn [[state _]]
                                  [state (task-learning/a-likelihood
                                          (:a-counts model) state)]))
                           (:a-counts model))]
    (println :k585-live {:c (:c model)
                         :normalised-a normalised-a
                         :trials (:trials model)
                         :skipped (:skipped model)})
    (is (map? (:c model)))
    (is (pos? (:trials model)))
    (is (every? (fn [[_ col]]
                  (< (Math/abs (- 1.0 (double (reduce + (vals col))))) 1e-9))
                normalised-a)
        "each normalised A column is a distribution")))
