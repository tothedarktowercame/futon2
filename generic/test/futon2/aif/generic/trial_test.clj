(ns futon2.aif.generic.trial-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.belief-reuse :as reuse]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.run-record-test :as run-fixture]
            [futon2.aif.generic.test-source :as source]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.generic.trial :as trial]))

(def small-model
  {:states [:s0 :s1]
   :observations [:o0 :o1]
   :actions [:u0 :u1]
   :A [[4/5 1/5] [1/10 9/10]]
   :B [[[9/10 1/10] [1/5 4/5]]
       [[1/10 9/10] [4/5 1/5]]]
   :D [3/5 2/5]
   :C [[1/2 1/2] [2/5 3/5] [1/5 4/5]]
   :preference-extension :repeat-last
   :E {:policies [[0 0] [0 1] [1 0] [1 1]]
       :weights [1 1 1 1]}
   :beta-prior 1
   :delta-beta 1/16
   :horizon 2})

(defn- choice-step
  "LifecycleHoleChoice.lean:11–49,120–149. Actions are return, four, nine."
  [fuel four nine weights]
  (let [observations (vec (for [verdict [:passing-witness :recorded-mismatch nil]
                                cost [:low :medium :high :over-budget]]
                            [verdict cost]))
        n (count observations)
        zeros (vec (repeat n 0))
        identity-rows (mapv #(assoc zeros % 1) (range n))
        returning (assoc zeros 8 1)
        attempt (fn [q] (assoc zeros 0 q 6 (- 1 q)))
        forecasts [returning (attempt four) (attempt nine)]
        pref (assoc (vec (repeat n 1/15)) 0 4/15)
        input {:states observations :observations observations
               :actions [#{} #{:four} #{:nine}]
               :A identity-rows :B (mapv #(vec (repeat n %)) forecasts)
               :D returning :C [pref pref] :preference-extension :repeat-last
               :E {:policies [[0] [1] [2]] :weights weights}
               :horizon 1 :beta-prior 1 :delta-beta 1/4096
               :novelty (vec (repeat n zeros))}
        result (trial/step fuel (trial/begin input) {:kind :nothing})]
    (is (= :ok (:status result)))
    (:state result)))

(deftest lifecycle-choice-certifies-the-exact-tie
  (let [{:keys [action precision]} (choice-step 20 3/4 3/4 [1 1 1])
        [return four nine] (:masses action)]
    (is (= [[0] [1 2]] (:g-classes precision)))
    (is (< (:hi return) (:lo four) (:hi four)))
    (is (= four nine))
    (is (= {:status :selected-tied :actions [1 2]
            :witness :certified-equal-signatures}
           (dissoc action :masses)))))

(deftest trial-tie-uses-supported-policy-multiplicity
  (let [transition (first (:B small-model))
        input (assoc small-model :B [transition transition])]
    (doseq [weights [[1 2 2 1] [1 0 0 1]]]
      (let [started (trial/begin (assoc-in input [:E :weights] weights))
            result (trial/step 20 started {:kind :nothing})
            action (get-in result [:state :action])]
        (is (= :ok (:status result)))
        (is (= {:status :selected-tied :actions [0 1]
                :witness :certified-equal-signatures}
               (dissoc action :masses)))))))

(deftest lifecycle-choice-unequal-overlaps-stay-indeterminate
  (doseq [[label nine weights classes]
          [["different habit" 3/4 [1 1 (+ 1 1/4096)] [[0] [1 2]]]
           ["different forecast" (+ 3/4 1/4096) [1 1 1] [[0] [1] [2]]]]]
    (testing label
      (let [{:keys [action precision]} (choice-step 2 3/4 nine weights)
            [_ four other] (:masses action)]
        (is (= classes (:g-classes precision)))
        (is (< (max (:lo four) (:lo other)) (min (:hi four) (:hi other))))
        (is (= {:status :indeterminate :reason :action-masses-overlap
                :candidates [1 2]}
               (dissoc action :masses)))))))

(deftest lifecycle-choice-strict-and-excluded-outcomes
  (doseq [[label four nine weights selected]
          [["chosen" 3/4 1/4 [1 1 1] 1]
           ["swapped" 1/4 3/4 [1 1 1] 2]
           ["biased" 3/4 1/4 [1 1 3] 2]
           ["excluded" 3/4 1/4 [1 1 0] 1]]]
    (testing label
      (let [action (:action (choice-step 20 four nine weights))]
        (is (= {:status :selected :action selected :witness :interval-dominance}
               (dissoc action :masses)))
        (when (zero? (last weights))
          (is (= {:lo 0 :hi 0} (last (:masses action)))))))))

(deftest first-state-step-refuses-a-failed-supported-prefix
  (let [input (assoc run-fixture/collapse-model :horizon 1
                     :E {:policies [[0]] :weights [1]} :C [[1/2 1/2] [1/2 1/2]])
        message (model/received :nothing)
        state (:state (trial/step 8 (trial/begin input) message))
        broken (assoc-in state [:record :step 0 :belief 0] nil)
        result (trial/step 8 broken message)]
    (is (= :refused (:status result)))
    (is (= :missing-smoothed-policy (:reason result)))
    (is (= [1 0] ((juxt :t :policy) result)))
    (is (identical? broken (:state result)))))

(deftest begin-constructs-finite-trial-and-record
  (let [state (trial/begin small-model)]
    (is (= :ok (:status state)))
    (is (= 4 (count (:policies state))))
    (is (= (model/enumerate-policies (:actions small-model) (:horizon small-model))
           (:policies state)))
    (is (every? #(= [3/5 2/5] %) (:beliefs state)))
    (is (= trial/required-record-keys (set (keys (:record state)))))
    (is (= 3 (count (get-in state [:record :step]))))))

(deftest begin-requires-an-exact-nonnegative-delta-beta
  (doseq [[input reason]
          [[(dissoc small-model :delta-beta) :missing-required-input]
           [(assoc small-model :delta-beta -1) :invalid-required-input]
           [(assoc small-model :delta-beta 0.125) :invalid-required-input]]]
    (let [result (trial/begin input)]
      (is (= :refused (:status result)))
      (is (= reason (:reason result)))
      (is (= :delta-beta (:field result))))))

(deftest begin-validates-optional-stop-test
  (doseq [test [{} {:statistic :estimate-uncertainty}
                {:bound 1/8} {:statistic "estimate-uncertainty" :bound 1/8}
                {:statistic :estimate-uncertainty :bound 0.125}]]
    (is (= {:status :refused :reason :invalid-required-input :field :stop-test :value test}
           (trial/begin (assoc small-model :stop-test test)))))
  (let [complete {:statistic :estimate-uncertainty :bound 1/8}
        plain (trial/begin small-model)
        started (trial/begin (assoc small-model :stop-test complete))]
    (is (= :ok (:status plain) (:status started)))
    (is (nil? (:stop-test plain)))
    (is (= complete (:stop-test started)))
    (is (= :ok (:status (trial/step 8 started {:kind :nothing}))))))

(deftest handed-d-is-used-by-direct-trials
  (let [handed [3/4 1/4]
        started (trial/begin (assoc small-model :handed-D handed))
        stepped (:state (trial/step 8 started (model/received :nothing)))
        finished (trial/finish
                  (reduce (fn [state received] (:state (trial/step 8 state received)))
                          started run-fixture/observations))]
    (is (= handed (get-in started [:record :dHanded])))
    (is (= handed (get-in stepped [:record :step 0 :D])))
    (is (= (vec (repeat 4 handed)) (get-in stepped [:record :step 0 :priorUnder])))
    (is (= handed (get-in finished [:record :dHanded])))
    (is (= (vec (repeat 3 handed)) (mapv :D (get-in finished [:record :step]))))))

(deftest invalid-handed-d-is-refused-at-begin
  (doseq [input [small-model (model/make-model small-model) run-fixture/counts-switching-model]
          handed [[1/2 49/100] [-1/4 5/4] [1] [0.75 0.25] nil]]
    (let [result (trial/begin (assoc input :handed-D handed))]
      (is (= {:status :refused :reason :invalid-handed-d
              :detail {:field :handed-D :expected 2 :value handed}}
             result)))))

(deftest handed-d-preserves-counts-and-learns-from-its-own-smoothed-estimate
  (let [input run-fixture/counts-switching-model
        handed [3/4 1/4]
        started (trial/begin (assoc input :handed-D handed))
        plain (:record @run-fixture/counts-finished)
        record (:record (trial/finish
                         (reduce (fn [state received] (:state (trial/step 8 state received)))
                                 started run-fixture/observations)))]
    (is (= (vec (repeat 3 [1/2 1/2])) (mapv :D (:step plain))))
    (is (= (vec (repeat 3 handed)) (mapv :D (:step record))))
    (is (nil? (:dHanded plain)))
    (is (= handed (:dHanded record)))
    (is (= (get-in input [:counts :d]) (get-in started [:record :dBefore])
           (:dBefore plain) (:dBefore record)))
    (doseq [r [plain record]]
      (let [checked (trial/check-record r)]
        (is (= :valid (:run checked)))
        (is (= :valid (get-in checked [:counts :QCountsValid])))
        (is (= (mapv (fn [before smooth] (+ (* (:omegaD r) before) smooth))
                     (:dBefore r) (first (:smoothed r)))
               (:dAfter r)))))
    (is (not= (:dAfter plain) (:dAfter record)))
    (let [planted (trial/check-record (assoc-in record [:step 1 :D] [1/2 1/2]))]
      (is (= :invalid (:run planted)))
      (is (some #(= :handed_D (:part %)) (:errors planted))))
    (is (= :QCounts/d_pos
           (:reason (trial/begin (-> input
                                     (assoc :handed-D handed)
                                     (assoc-in [:counts :d] [0 1]))))))))

(deftest generic-source-has-no-delta-beta-default
  (let [source-files (source/source-files)
        default-pattern #":delta-beta\s+[-0-9]+(?:/[0-9]+)?"]
    (is (not-any? (fn [file] (some? (re-find default-pattern (slurp file))))
                  source-files))))

(deftest step-advances-on-supported-observations
  (let [state (trial/begin small-model)]
    (testing "nothing does not invent an observation or action"
      (let [result (trial/step 20 state (model/received :nothing))]
        (is (= :ok (:status result)))
        (is (nil? (:reason result)))
        (is (= 1 (get-in result [:state :t])))
        (is (= 4 (count (get-in result [:state :F]))))
        (is (= 4 (count (get-in result [:state :G]))))
        (is (map? (get-in result [:state :precision])))
        (is (map? (get-in result [:state :action])))
        (is (= (model/received :nothing) (get-in result [:state :record :rcv 0])))))
    (testing "said updates perception and advances the trial"
      (let [result (trial/step 20 state (model/received :said 0))]
        (is (= :ok (:status result)))
        (is (nil? (:reason result)))
        (is (= 1 (get-in result [:state :t])))
        (is (not= (:beliefs state) (get-in result [:state :beliefs])))))
    (testing "could-not-say needs its explicit likelihood row"
      (is (= :could-not-say-unmodeled
             (:reason (trial/step 20 state (model/received :could-not-say))))))))

(defn- run-two-steps [input first-received second-received]
  (let [begun (trial/begin input)
        after-first (:state (trial/step 20 begun first-received))]
    (:state (trial/step 20 after-first second-received))))

(deftest soft-point-is-the-same-as-said
  (let [initial (trial/begin small-model)]
    (loop [hard initial soft initial indices [0 1]]
      (when-let [index (first indices)]
        (let [message (model/received :soft {:K (:A small-model)
                                             :xi (assoc [0 0] index 1)
                                             :likelihood (mapv #(get % index) (:A small-model))
                                             :l [0 0]})
              hard-step (trial/step 20 hard (model/received :said index))
              soft-step (trial/step 20 soft message)
              h (:state hard-step) s (:state soft-step)]
          (is (= :ok (:status hard-step) (:status soft-step)))
          (is (= (select-keys h [:beliefs :F :G :posterior-enclosure :action])
                 (select-keys s [:beliefs :F :G :posterior-enclosure :action])))
          (is (= message (get-in s [:record :rcv (:t soft)])))
          (is (= (:A small-model) (get-in s [:record :step (:t soft) :A])))
          (is (= (dissoc message :kind)
                 (select-keys (get-in s [:record :step (:t soft)]) [:K :xi :l :likelihood])))
          (recur h s (next indices)))))))

(deftest point-mismatch-refuses-before-stepping
  (let [state (trial/begin small-model)
        receipt {:kind :soft :K [[1 1/2] [0 1]] :xi [0 1] :likelihood [1 0] :l [0 0]}
        result (trial/step 8 state receipt)]
    (is (= :soft-point-mismatch (:reason result)))
    (is (identical? state (:state result)))))

(deftest malformed-soft-input-refuses-before-stepping
  (let [state (trial/begin small-model)]
    (doseq [[received detail] [[{:kind :soft :likelihood [1 1]} :fields]
                               [(model/received :soft (source/point-receipt [1] 2)) :length]
                               [(assoc (model/received :soft (source/point-receipt [1 1] 2)) :likelihood [1 1 1]) :length]
                               [(assoc (model/received :soft (source/point-receipt [1 1] 2)) :likelihood [1 -1]) :negative-entry]
                               [(assoc (model/received :soft (source/point-receipt [1 1] 2)) :likelihood [1 0.5]) :inexact-entry]
                               [(assoc (model/received :soft (source/point-receipt [1 1] 2)) :likelihood [1 nil]) :missing-entry]]]
      (let [result (trial/step 8 state received)]
        (is (= :invalid-soft-likelihood (:reason result)))
        (is (= detail (:detail result)))
        (is (identical? state (:state result)))))))

(deftest soft-evidence-does-not-replace-the-forecast-law
  (let [state (trial/begin small-model)
        input (model/received :soft (source/point-receipt [1 1/10] 2))
        result (trial/step 20 state input)
        step (get-in result [:state :record :step 0])]
    (is (= :ok (:status result)))
    (is (= [15/16 1/16] (first (:belief step))))
    (is (= [1 1/10] (:likelihood step)))
    (is (= (:A small-model) (:A step)))
    (is (= :invalid-record
           (:reason (trial/check-exact-chain
                     (-> result :state :record (assoc :stop 0) (assoc-in [:rcv 0 :likelihood] [1])) 0))))))

(deftest step-emits-exact-partial-qsteprecord-and-chain
  (let [state (run-two-steps small-model
                             (model/received :said 0)
                             (model/received :said 1))
        record (assoc (:record state) :stop 1)
        checked (trial/check-exact-chain record 0)
        step0 (get-in record [:step 0])
        step1 (get-in record [:step 1])]
    (is (= :record-validation-incomplete (:reason checked)))
    (is (= {:QStored :passed :QSame :passed :QChain :passed}
           (:clauses checked)))
    (is (= [0 1] (mapv :step [step0 step1])))
    (is (= (:A small-model) (:A step0)))
    (is (= (:B small-model) (:B step0)))
    (is (= (:D small-model) (:D step0)))
    (is (= (vec (repeat 2 [0 0])) (:W step0)))
    (is (= (:C small-model) (:C step0)))
    (is (= (:policies state) (:policy step0)))
    (is (= [3/5 2/5] (first (:priorUnder step0))))
    (is (every? #(= {:status :missing
                     :reason :quantity-status-unavailable}
                    (:status %))
                (:E step0)))
    (doseq [field trial/partial-step-missing-fields]
      (is (not (contains? step0 field)))
      (is (some #(= field %) (:missing-fields step0))))))

(deftest exact-chain-preserves-none-and-nothing
  (testing "a ruled-out policy keeps no next prior"
    (let [zero-evidence (assoc small-model :A [[1 0] [1 0]])
          state (run-two-steps zero-evidence
                               (model/received :said 1)
                               (model/received :nothing))
          record (assoc (:record state) :stop 1)]
      (is (every? nil? (get-in record [:step 0 :belief])))
      (is (every? nil? (get-in record [:step 1 :priorUnder])))
      (is (= :passed (get-in (trial/check-exact-chain record 0)
                             [:clauses :QChain])))))
  (testing "nothing stores the explicit unused obs index and belief equals prior"
    (let [state (:state (trial/step 20 (trial/begin small-model)
                                    (model/received :nothing)))
          step0 (get-in state [:record :step 0])]
      (is (= 0 (:obs step0)))
      (is (= (:priorUnder step0) (:belief step0))))))

(deftest exact-chain-bad-cases-name-the-lean-clause
  (let [state (run-two-steps small-model
                             (model/received :said 0)
                             (model/received :said 1))
        record (assoc (:record state) :stop 1)
        has-error? (fn [candidate clause part]
                     (some (fn [error]
                             (and (= clause (:clause error))
                                  (= part (:part error))))
                           (:errors (trial/check-exact-chain candidate 0))))]
    (is (has-error? (assoc-in record [:step 0 :step] 1) :QStored :index))
    (is (some #(= :QSame (:clause %))
              (:errors (trial/check-exact-chain
                        (assoc-in record [:step 1 :D] [1 0]) 0))))
    (let [policy-index 1
          belief0 (get-in record [:step 0 :belief policy-index])
          wrong-action (get-in record [:step 0 :policy policy-index 1])
          wrong-prior (belief/predicted-state
                       (get-in record [:step 0 :B wrong-action]) belief0)]
      (is (has-error? (assoc-in record [:step 1 :priorUnder policy-index] wrong-prior)
                      :QChain :chain_some)))
    (let [deterministic [[[1 0] [1 0]] [[1 0] [1 0]]]
          candidate (-> record
                        (assoc-in [:step 0 :B] deterministic)
                        (assoc-in [:step 1 :B] deterministic)
                        (assoc-in [:step 1 :priorUnder 0] [1 1/100]))]
      (is (has-error? candidate :QChain :zero_iff)))))

(deftest every-missing-piece-is-typed-and-cited
  (is (= #{:record-validity}
         (set (map :piece trial/missing-pieces))))
  (is (every? #(and (keyword? (:piece %)) (string? (:lean %)))
              trial/missing-pieces))
  (doseq [{:keys [piece lean]} trial/missing-pieces]
    (let [result (trial/missing-piece-refusal piece)]
      (is (= :refused (:status result)))
      (is (= :generic-kernel-unavailable (:reason result)))
      (is (= piece (:piece result)))
      (is (= lean (:lean result)))))
  (is (= :unknown-missing-piece
         (:reason (trial/missing-piece-refusal :not-declared)))))

(deftest exact-chain-does-not-use-the-callers-transition-table
  (let [record (:record @run-fixture/counts-finished)
        step (first (:step record))
        clean (trial/check-exact-chain record 0)]
    (reuse/with-rollouts step false
      (fn []
        (let [scope @#'reuse/*rollouts*]
          (doseq [matrix (:B step)]
            (.put (:transitions scope) matrix
                  {:rows (vec (repeat (count matrix) [])) :width (count matrix)}))
          (is (= clean (trial/check-exact-chain record 0))))))))

(deftest record-check-recomputes-the-logarithm-after-production
  (let [state (reduce (fn [state received] (:state (trial/step 8 state received)))
                      (trial/begin run-fixture/counts-switching-model)
                      run-fixture/observations)
        clean (trial/finish state)
        log real/ln-interval
        wrong (with-redefs [real/ln-interval
                            (fn [fuel x]
                              (let [result (log fuel x)]
                                (if (= x 1/2) (assoc result :lo 0 :hi 0) result)))]
                (trial/finish state))]
    (is (not= (:record clean) (:record wrong)))
    (is (= :valid (:run (trial/check-record (:record clean)))))
    (is (= :invalid (:run (trial/check-record (:record wrong)))))))

(deftest finish-refuses-an-incomplete-run
  (let [result (trial/finish (trial/begin small-model))]
    (is (= :run-incomplete (:reason result)))
    (is (= 2 (:required-through result)))))

(deftest finish-does-not-invent-unrun-steps
  (let [begun (trial/begin small-model)
        stepped (:state (trial/step 20 begun (model/received :nothing)))
        result (trial/finish stepped)
        reason (:reason result)]
    (is (= 1 (:t stepped)))
    (is (= :run-incomplete reason))))

(deftest check-record-separates-malformed-from-unproved
  (let [record (-> (:record (trial/begin small-model))
                   (assoc :stop 0)
                   (assoc-in [:step 0] {:step 0})
                   (assoc-in [:rcv 0] {:kind :nothing})
                   (assoc-in [:smoothed 0] [3/5 2/5])
                   (assoc-in [:testValue 0] 1))
        checked (trial/check-record record)]
    (is (= :record-validation-incomplete (:reason checked)))
    (is (= :record-validity (:piece checked)))
    (is (seq (:unchecked checked))))
  (let [bad (-> (:record (trial/begin small-model))
                (assoc :stop 0)
                (assoc-in [:step 0] {:step 0})
                (assoc-in [:rcv 0] {:kind :nothing})
                (assoc-in [:smoothed 0] [3/5 2/5])
                (assoc-in [:testValue 0] 1)
                (update :testValue pop))
        checked (trial/check-record bad)]
    (is (= :invalid-record (:reason checked)))
    (is (some #(= :test_iff (:clause %)) (:errors checked)))))

(defn- lean-structure-fields [source structure-name]
  (let [start (str "\nstructure " structure-name " (ε : ℝ)")
        start-at (str/index-of source start)
        body (subs source start-at)
        end-token (if (= structure-name "RunValid")
                    "\nstructure CountsValid"
                    "\ndef Valid.runValid")
        body (subs body 0 (str/index-of body end-token))]
    (set (map (comp keyword second)
              (re-seq #"(?m)^  ([A-Za-z][A-Za-z0-9_]*)\s*:" body)))))

(defn- run-record-lean-file
  "RunRecord.lean under FUTON_MATHLIB4_ROOT, else ~/code/mathlib4; nil when
  absent (an adopter without a mathlib4 checkout)."
  []
  (let [root (or (not-empty (System/getenv "FUTON_MATHLIB4_ROOT"))
                 (str (System/getProperty "user.home") "/code/mathlib4"))
        f (java.io.File. (str root "/DarkTower/AIF/RunRecord.lean"))]
    (when (.isFile f) f)))

(deftest checker-inventory-matches-lean-structures
  (let [record (-> (:record (trial/begin small-model))
                   (assoc :stop 0)
                   (assoc-in [:step 0] {:step 0})
                   (assoc-in [:rcv 0] {:kind :nothing})
                   (assoc-in [:smoothed 0] [3/5 2/5])
                   (assoc-in [:testValue 0] 1))
        result (trial/check-record record)]
    (testing "every clause of the shipped inventory is reported checked or unchecked"
      (is (= trial/lean-valid-clauses
             (into (:checked result) (:unchecked result)))))
    (if-let [f (run-record-lean-file)]
      (let [source (slurp f)
            lean-fields (into (lean-structure-fields source "RunValid")
                              (lean-structure-fields source "Valid"))]
        (testing "the shipped inventory equals RunValid + Valid in the Lean source"
          (is (= lean-fields trial/lean-valid-clauses))))
      (println "NOTE: RunRecord.lean not found (set FUTON_MATHLIB4_ROOT);"
               "inventory not compared with Lean in this run."))))

(deftest record-time-domain-bad-cases-name-lean-clauses
  (let [base (-> (:record (trial/begin small-model))
                 (assoc :stop 0)
                 (assoc-in [:step 0] {:step 0})
                 (assoc-in [:rcv 0] {:kind :nothing})
                 (assoc-in [:smoothed 0] [3/5 2/5])
                 (assoc-in [:testValue 0] 1))
        clause? (fn [record clause]
                  (some #(= clause (:clause %)) (:errors (trial/check-record record))))]
    (is (clause? (assoc base :stop nil) :stop))
    (is (clause? (assoc base :stop 3) :stop))
    (is (clause? (assoc-in base [:step 2] {:step 2}) :step_iff))
    (is (clause? (assoc-in base [:rcv 0] nil) :rcv_iff))
    (is (clause? (update base :testValue pop) :test_iff))))

(defn- forbidden-dependency? [sym]
  (let [s (str sym)]
    (and (.startsWith s "futon2.aif.")
         (not (.startsWith s "futon2.aif.generic.")))))

(deftest trial-requires-only-the-generic-tree
  (let [direct (map ns-name (vals (ns-aliases 'futon2.aif.generic.trial)))]
    (is (not-any? forbidden-dependency? direct))
    (is (= #{'futon2.aif.generic.model 'futon2.aif.generic.action
             'futon2.aif.generic.belief 'futon2.aif.generic.belief-reuse
             'futon2.aif.generic.posterior
             'futon2.aif.generic.efe 'futon2.aif.generic.free-energy
             'futon2.aif.generic.precision 'futon2.aif.generic.rollout-record
             'futon2.aif.generic.run-record 'futon2.aif.generic.run-settings
             'futon2.aif.generic.likelihood-precision
             'futon2.aif.generic.likelihood-precision-carry
             'futon2.aif.generic.transition-counts}
           (set direct)))))

(deftest record-w-is-observation-by-state-and-policy-reorder-fails-qsame
  ;; Reviewer case (claude-71): a nonsquare, nonzero novelty table pins the
  ;; Lean index order W : Fin nO -> Fin nS (StepRecord.lean:144, read as
  ;; `W o s` at :272); a zero or square table cannot detect a transpose.
  ;; Reordering one step's policies must fail QSame while QChain, which reads
  ;; step t's own policies, still passes.
  (let [m {:states [0 1] :observations [0 1 2] :actions [0 1]
           :A [[1/2 1/4 1/4] [1/10 1/5 7/10]]
           :B [[[4/5 1/5] [1/10 9/10]] [[1/5 4/5] [9/10 1/10]]]
           :D [3/5 2/5] :C [[1/3 1/3 1/3] [1/2 1/4 1/4] [1/5 1/5 3/5]]
           :E {:policies [[0 0] [0 1] [1 0] [1 1]] :weights [1 1 1 1]}
           :beta-prior 1 :delta-beta 1/8
           :novelty [[1 0] [0 2] [3 1]] :horizon 2
           :preference-extension :repeat-last}
        state (run-two-steps m (model/received :said 2) (model/received :said 0))
        record (assoc (:record state) :stop 1)
        reordered (update-in record [:step 1 :policy] (comp vec reverse))]
    (is (= [[1 0] [0 2] [3 1]] (get-in record [:step 0 :W])))
    (is (= {:QStored :passed :QSame :passed :QChain :passed}
           (:clauses (trial/check-exact-chain record 0))))
    (is (= {:QStored :passed :QSame :failed :QChain :passed}
           (:clauses (trial/check-exact-chain reordered 0))))))

(deftest recorded-habits-require-a-weight-vector
  (doseq [weights ["a" {:x 1} #{1}]]
    (is (thrown-with-msg? AssertionError #"vector\? weights"
                          (#'trial/recorded-habits weights true))))
  (is (= [{:value 1 :status :computed}] (#'trial/recorded-habits [1] true))))

(deftest malformed-record-names-the-field
  (doseq [[record field] [[{:delta 0 :delta-l 0} :stop]
                          [{:delta 0 :delta-l 0 :stop 0 :step []} :step]]]
    (let [result (trial/check-record record)]
      (is (= :invalid (:run result)))
      (is (some #(= field (:field %)) (:errors result)))))
  (let [result (trial/check-record (assoc (:record (trial/begin small-model)) :step 7))]
    (is (= [:refused :invalid-record] ((juxt :status :reason) result)))
    (is (some #(= :step (:field %)) (:errors result)))))

(deftest malformed-count-fields-refuse-before-learning
  (let [record (:record @run-fixture/counts-finished)]
    (doseq [[path value] [[[:wholeCounts :aBefore 0] [0 0]]
                          [[:wholeCounts :aAfter] 7]
                          [[:wholeCounts :cBefore] [0 0]]
                          [[:wholeCounts :cAfter] 7]
                          [[:dBefore] [0 0]] [[:dAfter] 7] [[:eBefore] 7] [[:eAfter] 7]
                          [[:etaA] nil] [[:etaC] nil] [[:etaE] nil]
                          [[:omegaA] nil] [[:omegaC] nil] [[:omegaD] nil] [[:omegaE] nil]]]
      (let [result (trial/check-record (assoc-in record path value))]
        (is (= :valid (:run result)) (pr-str path))
        (is (= :invalid (get-in result [:counts :QCountsValid])) (pr-str path))
        (is (not-any? #(contains? result %) [:reads-as :soundness]) (pr-str path))
        (is (some #(= (last (filter keyword? path)) (:field %)) (get-in result [:counts :errors]))
            (pr-str path))))))

(deftest absent-or-non-map-count-table-keeps-the-base-verdicts
  (let [record (:record @run-fixture/counts-finished)]
    (doseq [changed [(dissoc record :wholeCounts) (assoc record :wholeCounts 7)]]
      (let [result (trial/check-record changed)]
        (is (= :valid (:run result)))
        (is (= {:QCounts :invalid :QLearn :invalid :QCountsValid :invalid}
               (select-keys (:counts result) [:QCounts :QLearn :QCountsValid])))))))

(deftest count-check-does-not-read-a-damaged-step-after-stop
  (let [record (:record @run-fixture/counts-finished)
        result (trial/check-record (-> record
                                       (assoc :stop 0)
                                       (assoc-in [:step 1] {:A 7})))]
    (is (= :invalid (:run result)))
    (is (= :invalid (get-in result [:counts :QCountsValid])))
    (is (some #(= :step (:field %)) (get-in result [:counts :errors])))))

(deftest partial-chain-refuses-a-narrowed-move
  (let [state (run-two-steps small-model (model/received :said 0) (model/received :said 1))
        record (assoc (:record state) :stop 1)]
    (is (= :passed (get-in (trial/check-exact-chain record 0) [:clauses :QChain])))
    (doseq [move [4294967297 -1 2]]
      (let [bad (assoc-in record [:step 0 :policy 0 0] move)
            both (assoc-in bad [:step 1 :D] [1 0])
            expected {:clause :QChain :part :malformed-record :field :policy
                      :t 0 :policy 0 :move move}]
        (with-redefs [belief/predicted-state (fn [& _] (throw (AssertionError. "read B")))]
          (is (= expected (last (:errors (trial/check-exact-chain bad 0)))))
          (is (= expected (last (:errors (trial/check-exact-chain both 0))))))))))

(deftest partial-chain-refuses-a-terminal-edge-and-malformed-rows
  (let [state (run-two-steps small-model (model/received :said 0) (model/received :said 1))
        record (assoc (:record state) :stop 1)
        damaged (assoc-in record [:step 0 :step] 2)]
    (is (= {:clause :QChain :part :malformed-record :field :step :t 2}
           (last (:errors (trial/check-exact-chain damaged 0)))))
    (doseq [[policies index] [[[7] 0] [[[0 0] 7] 1] [[[] [0 0]] 1] [[[0 0] []] 1]]]
      (let [bad (assoc-in record [:step 0 :policy] policies)]
        (is (= {:clause :QChain :part :malformed-record :field :policy :t 0 :policy index}
               (last (:errors (trial/check-exact-chain bad 0)))))))))
