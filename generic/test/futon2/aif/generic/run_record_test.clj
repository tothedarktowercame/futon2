(ns futon2.aif.generic.run-record-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.belief-reuse :as reuse]
            [futon2.aif.generic.logcert :as logcert]
            [futon2.aif.generic.logcert-reuse :as log-reuse]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.test-source :as source]
            [futon2.aif.generic.record-values :as record-values]
            [futon2.aif.generic.rollout-record :as rollout]
            [futon2.aif.generic.run-record :as run-record]
            [futon2.aif.generic.rollout-record-test :as fixture]
            [futon2.aif.generic.trial :as trial]
            [futon2.aif.generic.transition-counts :as transitions]))

(def observations
  [(model/received :said 0) (model/received :said 1) (model/received :said 0)])

(def counts-rates
  {:eta-a 1/2 :eta-c 1/3 :eta-e 1/4
   :omega-a 9/10 :omega-c 4/5 :omega-d 3/4 :omega-e 2/3})

(def counts-switching-model
  (assoc fixture/switching-model
         :D [1/2 1/2]
         :counts {:a [[9 1] [1 9]] :c [3 1] :d [1 1] :e [1 1 1 1]}
         :rates counts-rates
         :record-options {:n 64 :fuel 8}))

(defn- run-state [mdl received]
  (reduce (fn [state observation]
            (:state (trial/step 8 state observation)))
          (trial/begin (assoc mdl :record-options {:n 64 :fuel 8})) received))

(def counts-finished
  (delay (trial/finish (run-state counts-switching-model observations))))

(declare finished)

(deftest run-record-retains-the-declared-delta-beta
  (let [record (:record @counts-finished)]
    (is (= 1/8 (:delta-beta record)))
    (is (every? (fn [step]
                  (let [[a b] (get-in step [:precision :beta-bracket])]
                    (<= (- b a) (:delta-beta record))))
                (remove nil? (:step record))))))

(deftest existing-run-fixtures-have-valid-exact-tables
  (let [nothing-run [(model/received :said 0) (model/received :said 1)
                     (model/received :nothing)]
        records [(:record @counts-finished)
                 (:record (finished fixture/switching-model observations))
                 (:record (finished fixture/switching-model nothing-run))]
        steps (vec (mapcat (fn [record] (remove nil? (:step record))) records))
        exact (filterv (fn [step] (contains? step :exact-table)) steps)
        interval (filterv (fn [step] (not (contains? step :exact-table))) steps)
        interval-accepted
        (filterv (fn [step]
                   (:valid (record-values/check-exact-table
                            step (record-values/exact-table step)))) interval)]
    (is (every? (fn [step]
                  (:valid (record-values/check-exact-table step (:exact-table step))))
                exact))
    (is (= [8 0] [(count exact) (count interval-accepted)]))))

(defn- support-indices [weights values]
  (reduce (fn [indices index]
            (if (and (pos? (get weights index))
                     (not= true (:top (get values index))))
              (conj indices index) indices))
          [] (vec (range (count values)))))

(deftest reachable-record-fixtures-have-the-same-old-and-live-support
  (let [nothing-run [(model/received :said 0) (model/received :nothing nil)
                     (model/received :said 0)]
        fixtures [[fixture/arithmetic-model (subvec observations 0 2)]
                  [fixture/switching-model observations]
                  [counts-switching-model observations]
                  [fixture/switching-model nothing-run]]
        checked (reduce
                 (fn [count [mdl received]]
                   (loop [state (trial/begin mdl) rows received seen count]
                     (if (empty? rows)
                       seen
                       (let [next-state (:state (trial/step 8 state (first rows)))
                             weights (get-in next-state [:model :E :weights])]
                         (is (= (support-indices weights (:G next-state))
                                (support-indices weights (:F next-state))))
                         (recur next-state (subvec rows 1) (inc seen))))))
                 0 fixtures)]
    (is (= 11 checked))))

(defn- finished [mdl received]
  (trial/finish (run-state mdl received)))

(defn- brute-paths [length]
  (loop [left length paths [[]]]
    (if (= left 0) paths
        (recur (dec left)
               (vec (mapcat (fn [path] [(conj path 0) (conj path 1)]) paths))))))

(defn- brute-weight [mdl policy received path]
  (reduce (fn [weight t]
            (let [state (get path t)
                  observation (get received t)
                  likelihood (if (= :nothing (:kind observation)) 1
                                 (get-in mdl [:A state (:value observation)]))]
              (* weight likelihood
                 (if (= t 0) (get (:D mdl) state)
                     (get-in mdl [:B (get policy (dec t))
                                  (get path (dec t)) state])))))
          1 (range (count path))))

(defn- brute-policy-marginal [mdl policy received stop t]
  (let [paths (brute-paths (inc stop))
        weights (mapv (fn [path] (brute-weight mdl policy received path)) paths)
        total (reduce + 0 weights)]
    (mapv (fn [state]
            (/ (reduce (fn [mass index]
                         (if (= state (get (get paths index) t))
                           (+ mass (get weights index)) mass))
                       0 (range (count paths))) total)) [0 1])))

(defn- brute-smoothed [record mdl received t]
  (let [stop (:stop record)
        policies (get-in record [:step stop :policy])
        posterior (get-in record [:step stop :posterior])]
    (mapv (fn [state]
            (reduce (fn [mass policy-index]
                      (+ mass (* (get posterior policy-index)
                                 (get (brute-policy-marginal
                                       mdl (get policies policy-index)
                                       received stop t) state))))
                    0 (range (count policies)))) [0 1])))

(defn- independent-after-counts [record mdl received]
  (let [whole (:wholeCounts record)
        stop (:stop record)
        smoothed (mapv (fn [t] (brute-smoothed record mdl received t))
                       (range (inc stop)))
        qvecs (mapv (fn [rcv]
                      (if (= :said (:kind rcv))
                        (mapv (fn [o] (if (= o (:value rcv)) 1 0)) [0 1])
                        [0 0])) received)
        a-after
        (mapv (fn [s]
                (mapv (fn [o]
                        (+ (* (:omegaA record) (get-in whole [:aBefore s o]))
                           (* (:etaA record)
                              (reduce (fn [total t]
                                        (+ total (* (get-in qvecs [t o])
                                                    (get-in smoothed [t s]))))
                                      0 (range (inc stop)))))) [0 1])) [0 1])
        c-after
        (mapv (fn [o]
                (+ (* (:omegaC record) (get-in whole [:cBefore o]))
                   (* (:etaC record)
                      (reduce (fn [total t] (+ total (get-in qvecs [t o])))
                              0 (range (inc stop)))))) [0 1])
        d-after (mapv (fn [s]
                        (+ (* (:omegaD record) (get-in record [:dBefore s]))
                           (get-in smoothed [0 s]))) [0 1])
        stop-posterior (get-in record [:step stop :posterior])
        e-after (mapv (fn [p]
                        (+ (* (:omegaE record) (get-in record [:eBefore p]))
                           (* (:etaE record) (get stop-posterior p))))
                      (range 4))]
    {:aAfter a-after :cAfter c-after :dAfter d-after :eAfter e-after}))

(deftest full-run-passes-at-derived-delta-only
  (let [result (finished fixture/switching-model observations)
        record (:record result)
        below (assoc record :delta (* (:delta record) 999/1000))]
    (is (= 2 (:stop record)))
    (is (= [true true true] (mapv some? (:step record))))
    (is (= :valid (get-in result [:verdict :run])))
    (is (= :valid (:run (trial/check-record record))))
    (is (= :invalid (:run (run-record/check-run-valid below))))
    (is (every? (fn [step]
                  (let [checked (run-record/check-model step)]
                    (and (:valid checked) (= 0 (:delta checked)))))
                (filterv some? (:step record))))
    (is (= {:status :missing :reason :model-not-from-counts} (:etaA record)))
    (is (= :model-not-from-counts
           (get-in result [:verdict :counts :reason])))))

(deftest soft-run-checks-the-retained-likelihood
  (let [messages [(model/received :soft (source/point-receipt [1/2 1/4] 2)) (model/received :soft (source/point-receipt [1/10 1] 2))
                  (model/received :nothing)]
        {:keys [record verdict]} (finished fixture/switching-model messages)]
    (is (= :valid (:run verdict)))
    (is (= messages (mapv #(dissoc % :logK) (:rcv record))))
    (is (every? :logK (take 2 (:rcv record))))
    (is (= [1/2 1/4] (get-in record [:step 0 :likelihood])))
    (is (= :valid (:run (trial/check-record record))))
    (doseq [bad [(assoc-in record [:rcv 0 :likelihood] [1])
                 (assoc-in record [:rcv 0 :likelihood] [1 -1])
                 (assoc-in record [:rcv 0 :likelihood] [1 0.5])
                 (update-in record [:rcv 0] dissoc :likelihood)
                 (assoc-in record [:step 0 :likelihood] [1 1])
                 (assoc-in record [:rcv 0] (model/received :said 0))
                 (-> record (assoc-in [:rcv 0 :likelihood] [1 1])
                     (assoc-in [:step 0 :likelihood] [1 1]))]]
      (is (= :invalid (:run (trial/check-record bad)))))))

(deftest engine-stops-at-first-crossing
  (testing "certain initial state stops at step zero"
    (let [input (assoc fixture/switching-model
                       :stop-test {:statistic :estimate-uncertainty :bound 0}
                       :record-options {:n 64 :fuel 8})
          first-state (:state (trial/step 8 (trial/begin input) (first observations)))
          result (trial/finish first-state)]
      (is (= :stopped-by-test (:phase first-state)))
      (is (= 0 (:stop first-state)))
      (is (nil? (get-in result [:record :step 0 :action])))
      (is (nil? (get-in result [:record :step 0 :handedDown])))
      (is (= [true false false] (mapv some? (get-in result [:record :step]))))
      (is (= :valid (get-in result [:verdict :run])))))
  (testing "noisy stay action crosses at step one"
    (let [chi 520219853779/29254261056678 ; original declared crossing bound
          value-1 1039678527583/58467009420246 ; statistic at the width-driven beta
          mdl (assoc fixture/switching-model
                     :D [1/2 1/2]
                     :B [[[1 0] [0 1]] [[9/10 1/10] [1/10 9/10]]]
                     :stop-test {:statistic :estimate-uncertainty :bound chi}
                     :record-options {:n 64 :fuel 8})
          first-state (:state (trial/step 8 (trial/begin mdl) (first observations)))
          second-state (:state (trial/step 8 first-state (first observations)))
          result (trial/finish second-state)]
      (is (= 1/10 (first (get-in result [:record :testValue]))))
      (is (= value-1 (second (get-in result [:record :testValue]))))
      (is (= 1 (:stop second-state)))
      (is (= :stopped-by-test (:phase second-state)))
      (is (= [true true false] (mapv some? (get-in result [:record :step]))))
      (is (nil? (get-in result [:record :step 1 :action])))
      (is (= :trial-stopped (:reason (trial/step 8 second-state (first observations)))))
      (is (= :valid (get-in result [:verdict :run])))
      (let [lower (assoc-in mdl [:stop-test :bound] (- value-1 1/1000000000000000000000000000000))
            after-two (run-state lower [(first observations) (first observations)])]
        (is (= :active (:phase after-two)))))))

(deftest smoothing-is-exact-and-stop-equals-estimate
  (let [record (:record (finished fixture/switching-model observations))]
    (is (= (get-in record [:step 2 :stateEstimate]) (get-in record [:smoothed 2])))
    (is (every? #(= 1 (reduce + 0 %)) (filterv some? (:smoothed record))))
    (is (= (brute-smoothed record fixture/switching-model observations 0)
           (get-in record [:smoothed 0])))
    (is (= (brute-smoothed record fixture/switching-model observations 1)
           (get-in record [:smoothed 1])))))

(deftest indeterminate-step-prevents-a-run-record
  (let [received (model/received :said 0)
        ;; Equal habits are a certified tie since K3a (b99b97bc2), and a 1/4096
        ;; difference is resolved at step fuel 8; 2^-50 overlaps uncertified.
        input (assoc-in fixture/symmetric-action-model [:E :weights]
                        [1 1 1 (+ 1 1/1125899906842624)])
        state (:state (trial/step 8 (trial/begin input) received))
        result (trial/finish state)]
    (is (= :indeterminate (:status result)))
    (is (= :action-masses-overlap (:reason result)))
    (is (not (contains? result :record)))))

(deftest run-bad-cases-name-their-clause
  (let [record (:record (finished fixture/switching-model observations))
        delta (:delta record)]
    (testing "stop smoothing"
      (let [bad (update-in record [:smoothed 2 0] + (* 2 delta))]
        (is (some #(= :smoothed_stop (:part %))
                  (:errors (run-record/check-run-valid bad))))))
    (testing "exact F chain"
      (let [bad (update-in record [:step 1 :FBefore 0]
                           + 1/1000000000000000000000000000000)]
        (is (some #(= :chain_F (:part %))
                  (:errors (run-record/check-run-valid bad))))))
    (testing "step after stop"
      (let [bad (assoc record :stop 1)]
        (is (some #(= :step_iff (:part %))
                  (:errors (run-record/check-run-valid bad))))))
    (testing "test met before stop"
      (let [bad (assoc-in record [:testValue 0] -2)]
        (is (some #(= :test_not_before (:part %))
                  (:errors (run-record/check-run-valid bad))))))))

(deftest counts-build-the-same-model-and-pass-qcounts
  (let [direct-input (assoc fixture/switching-model :D [1/2 1/2]
                            :record-options {:n 64 :fuel 8})
        counts-state (trial/begin counts-switching-model)
        direct-state (trial/begin direct-input)
        counts-model (:model counts-state)
        direct-model (:model direct-state)
        result @counts-finished
        record (:record result)
        checked (run-record/check-counts record)]
    (is (= (:A direct-model) (:A counts-model)))
    (is (= (:C direct-model) (:C counts-model)))
    (is (= (:D direct-model) (:D counts-model)))
    (is (= (:E direct-model) (:E counts-model)))
    (is (= :valid (get-in result [:verdict :run])))
    (is (= :valid (:QCounts checked)))
    (is (= {:model_A 0 :model_C 0 :model_D 0} (:residuals checked)))
    (is (= [[9 1] [1 9]] (get-in record [:wholeCounts :aBefore])))
    (is (= [3 1] (get-in record [:wholeCounts :cBefore])))
    (is (= [1 1] (:dBefore record)))
    (is (= [1 1 1 1] (:eBefore record)))
    (is (= counts-rates
           {:eta-a (:etaA record) :eta-c (:etaC record) :eta-e (:etaE record)
            :omega-a (:omegaA record) :omega-c (:omegaC record)
            :omega-d (:omegaD record) :omega-e (:omegaE record)}))))

(deftest qlearn-after-counts-match-independent-smoothing
  (let [result @counts-finished
        record (:record result)
        direct-model (:model (trial/begin (assoc fixture/switching-model :D [1/2 1/2])))
        expected (independent-after-counts record direct-model observations)
        checked (run-record/check-learn record)
        counts-valid (run-record/check-counts-valid record)]
    (is (= (:aAfter expected) (get-in record [:wholeCounts :aAfter])))
    (is (= (:cAfter expected) (get-in record [:wholeCounts :cAfter])))
    (is (= (:dAfter expected) (:dAfter record)))
    (is (= (:eAfter expected) (:eAfter record)))
    (is (= :valid (:QLearn checked)))
    (is (= {:a_after 0 :c_after 0 :d_after 0 :e_after 0}
           (:residuals checked)))
    (is (= :valid (:QCountsValid counts-valid)))
    (is (= "TrialRecord.Valid at 3δ" (get-in result [:verdict :reads-as])))
    (is (= "DarkTower.AIF.QTrialRecord.check_sound"
           (get-in result [:verdict :soundness])))))

(deftest nothing-and-early-stop-use-lean-zero-convention
  (testing "nothing contributes zero to A and C learning"
    (let [received [(model/received :said 0) (model/received :said 1)
                    (model/received :nothing)]
          record (:record (finished counts-switching-model received))]
      (is (= [(+ (* 4/5 3) 1/3) (+ (* 4/5 1) 1/3)]
             (get-in record [:wholeCounts :cAfter])))
      (is (= :valid (:QLearn (run-record/check-learn record))))))
  (testing "a stop at zero learns only t=0 and D uses smoothed zero"
    (let [mdl (assoc counts-switching-model
                     :stop-test {:statistic :estimate-uncertainty :bound 1/10})
          state (:state (trial/step 8 (trial/begin mdl) (model/received :said 0)))
          record (:record (trial/finish state))]
      (is (= 0 (:stop record)))
      (is (= [true false false] (mapv some? (:step record))))
      (is (= (mapv (fn [before smooth] (+ (* 3/4 before) smooth))
                   [1 1] (get-in record [:smoothed 0]))
             (:dAfter record)))
      (is (= :valid (:QLearn (run-record/check-learn record)))))))

(deftest qlearn-bad-records-name-their-part
  (let [record (:record @counts-finished)
        delta (:delta record)]
    (is (= :valid (:QLearn (run-record/check-learn (assoc record :delta 0)))))
    (testing "swapping eta A and C breaks their updates"
      (let [bad (assoc record :etaA (:etaC record) :etaC (:etaA record))
            parts (set (map :part (:errors
                                   (run-record/check-learn (assoc bad :delta 0)))))]
        (is (contains? parts :a_after))
        (is (contains? parts :c_after))))
    (testing "D must not acquire an eta factor"
      (let [bad (assoc record :dAfter
                       (mapv (fn [before smooth]
                               (+ (* (:omegaD record) before)
                                  (* (:etaA record) smooth)))
                             (:dBefore record) (first (:smoothed record))))]
        (is (some #(= :d_after (:part %))
                  (:errors (run-record/check-learn (assoc bad :delta 0)))))))
    (testing "E reads the posterior at the stop"
      (let [step-zero (get-in record [:step 0 :posterior])
            bad (assoc record :eAfter
                       (mapv (fn [before mass]
                               (+ (* (:omegaE record) before) (* (:etaE record) mass)))
                             (:eBefore record) step-zero))]
        (is (some #(= :e_after (:part %))
                  (:errors (run-record/check-learn (assoc bad :delta 0)))))))
    (testing "A reads the last stored step"
      (let [bad (update-in record [:wholeCounts :aAfter]
                           (fn [rows]
                             (mapv (fn [s]
                                     (update (get rows s) 0 -
                                             (* (:etaA record)
                                                (get-in record [:smoothed 2 s]))))
                                   [0 1])))]
        (is (some #(= :a_after (:part %))
                  (:errors (run-record/check-learn (assoc bad :delta 0)))))))
    (testing "negative eta fails its named range conjunct"
      (let [bad (assoc record :etaA -1)]
        (is (some #(= :eta_nonneg (:part %))
                  (:errors (run-record/check-learn bad))))))
    (is (pos? delta))))

(deftest counts-admission-refuses-each-invalid-input
  (is (= :QCounts/a_pos
         (:reason (trial/begin (assoc-in counts-switching-model [:counts :a 0 1] 0)))))
  (is (= :QLearn/rates-required
         (:reason (trial/begin (update counts-switching-model :rates dissoc :eta-a)))))
  (is (= :QLearn/omega_rate
         (:reason (trial/begin (assoc-in counts-switching-model [:rates :omega-a] 0)))))
  (is (= :QLearn/omega_rate
         (:reason (trial/begin (assoc-in counts-switching-model [:rates :omega-a] 3/2))))))

(deftest qcounts-bad-records-name-their-part
  (let [record (:record @counts-finished)
        delta (:delta record)]
    (testing "every stored A is read"
      (let [bad (update-in record [:step 1 :A 0 0] + (* 2 delta))]
        (is (some #(= :model_A (:part %))
                  (:errors (run-record/check-counts bad))))))
    (testing "habit equality is exact"
      (let [bad (update-in record [:step 0 :E 0 :value]
                           + 1/1000000000000000000000000000000)]
        (is (some #(= :model_E (:part %))
                  (:errors (run-record/check-counts bad))))))
    (testing "dHanded disables only model_D"
      (let [bad (assoc-in record [:step 1 :D] [3/4 1/4])]
        (is (some #(= :model_D (:part %))
                  (:errors (run-record/check-counts bad))))
        (is (= :valid (:QCounts
                       (run-record/check-counts (assoc bad :dHanded [1/2 1/2])))))))))

(deftest direct-model-record-does-not-invent-counts
  (let [result (finished (assoc fixture/switching-model :D [1/2 1/2]) observations)
        record (:record result)
        fields [:wholeCounts :dBefore :dAfter :eBefore :eAfter
                :etaA :etaC :etaE :omegaA :omegaC :omegaD :omegaE]]
    (is (every? (fn [field]
                  (= {:status :missing :reason :model-not-from-counts}
                     (get record field))) fields))
    (is (= {:status :refused :reason :model-not-from-counts}
           (run-record/check-counts record)))
    (is (= :valid (:run (run-record/check-run-valid record))))))

(deftest stop-estimate-and-trust-boundary-smoothing
  (let [record (:record (finished fixture/switching-model observations))
        delta (:delta record)]
    (testing "QAtStop estimate conjunct: estimate moved off the posterior mixture
              (smoothed moved with it, so smoothed_stop alone cannot catch it)"
      (let [shift (fn [v] (-> v (update 0 + (* 2 delta)) (update 1 - (* 2 delta))))
            bad (-> record
                    (update-in [:step 2 :stateEstimate] shift)
                    (update-in [:smoothed 2] shift))
            parts (set (map :part (:errors (run-record/check-run-valid bad))))]
        (is (contains? parts :atStop/estimate))
        (is (not (contains? parts :smoothed_stop)))))
    (testing "the record checker independently rewinds the earlier belief"
      (let [filtered (get-in record [:step 1 :stateEstimate])
            bad (assoc-in record [:smoothed 1] filtered)]
        (is (not= filtered (get-in record [:smoothed 1])))
        (is (some #(= :smoothed_value (:part %))
                  (:errors (run-record/check-run-valid bad))))
        (is (not= (brute-smoothed bad fixture/switching-model observations 1)
                  (get-in bad [:smoothed 1])))))))

(deftest qcounts-reads-every-preference-row-and-refuses-empty-habit
  (let [record (:record @counts-finished)
        delta (:delta record)
        shift (fn [row] (-> row (update 0 + (* 2 delta)) (update 1 - (* 2 delta))))]
    (testing "C edited at tau 2 of step 0 only: rows 0 and 1 and step 1 untouched"
      (let [bad (update-in record [:step 0 :C 2] shift)
            errors (:errors (run-record/check-counts bad))]
        (is (= [{:part :model_C :step 0}]
               (filterv #(= :model_C (:part %)) errors)))))
    (testing "an all-zero e gives no policy any habit mass: refused at begin"
      (is (= :QCounts/e_nonneg
             (:reason (trial/begin (assoc-in counts-switching-model
                                             [:counts :e] [0 0 0 0]))))))))

(deftest run-check-reads-the-top-level-logs-field
  (let [record (:record (finished fixture/switching-model observations))
        bad (update-in record [:logs 1 :logA 0 0] + 1)]
    (testing "steps carry no second copy of the logs"
      (is (every? (fn [step] (not (contains? step :rollout)))
                  (filterv some? (:step record)))))
    (testing "claude-72's packet-5 mutation: Lean's checkRun rejects it, so must we"
      (is (= :valid (:run (run-record/check-run-valid record))))
      (is (= :invalid (:run (run-record/check-run-valid bad)))))))

(deftest learning-inherits-the-smoothing-trust-boundary
  (let [record (:record @counts-finished)
        filtered (get-in record [:step 1 :stateEstimate])
        swapped (assoc-in record [:smoothed 1] filtered)
        learned (#'run-record/learned-counts swapped)
        bad (-> swapped
                (assoc-in [:wholeCounts :aAfter] (:aAfter learned))
                (assoc :dAfter (:dAfter learned) :delta 0))
        direct-model (:model (trial/begin (assoc fixture/switching-model :D [1/2 1/2])))]
    (is (not= filtered (get-in record [:smoothed 1])))
    (testing "a filtered belief stored as smoothed, with counts learned from it,
              passes QLearn even at delta 0 (Lean reads the record's own smoothed)"
      (is (= :valid (:QLearn (run-record/check-learn bad)))))
    (testing "the independent brute-force learning rejects those counts"
      (is (not= (:aAfter (independent-after-counts bad direct-model observations))
                (get-in bad [:wholeCounts :aAfter]))))))

(deftest habit-status-follows-model-E-definition
  (testing "counts-built record: model_E defines E as eBefore, so E is computed"
    (let [record (:record @counts-finished)]
      (is (seq (remove nil? (:step record))))
      (doseq [step (remove nil? (:step record))
              habit (:E step)]
        (is (= :computed (:status habit))))
      (is (= (mapv :value (:E (first (:step record)))) (:eBefore record)))))
  (testing "direct model: no counts behind E, status stays missing"
    (let [record (:record (finished (dissoc counts-switching-model :counts :rates)
                                    observations))]
      (doseq [step (remove nil? (:step record))
              habit (:E step)]
        (is (= {:status :missing :reason :quantity-status-unavailable}
               (:status habit)))))))

(deftest counts-valid-holds-at-delta-zero
  (testing "QCountsValid at delta 0 (claude-72 packet 5b): every residual is exact"
    (let [record (assoc (:record @counts-finished) :delta 0)]
      (is (= :valid (:QCountsValid (run-record/check-counts-valid record)))))))

(defn- run-parts [record]
  (set (map :part (:errors (run-record/check-run-valid record)))))

(def collapse-model
  ;; K50 diagnostic: the second state is certain, the first is still unknown.
  {:states [:a :b] :observations [:a :b] :actions [:collapse]
   :A [[1 0] [0 1]] :B [[[1 0] [1 0]]] :D [1/2 1/2]
   :C [[1/2 1/2] [1/2 1/2] [1/2 1/2]] :preference-extension :repeat-last
   :E {:policies [[0 0]] :weights [1]} :horizon 2
   :beta-prior 1 :delta-beta 1/1000
   :stop-test {:statistic :first-state-uncertainty :bound 1/1000}})

(defn- reset-steps []
  ;; RationalPrefixSmoothing.lean:128–155 PrefixExample.reset, K50, missing, failed.
  (let [base {:B [[[1 0] [1 0]]] :policy [[0]] :D [1/2 1/2] :posterior [1]}]
    [(assoc base :step 0 :belief [[1/2 1/2]] :priorUnder [[1/2 1/2]]
            :stateEstimate [1/2 1/2])
     (assoc base :step 1 :belief [[1 0]] :priorUnder [[1 0]] :stateEstimate [1 0])]))

(deftest prefix-example-reset-missing-and-failed
  (let [[first-step last-step :as steps] (reset-steps)
        smooth #'run-record/smoothed-run
        first-value #(run-record/stopping-statistic :first-state-uncertainty %1 %2)]
    (is (= [1/2 1/2] (transitions/backward-one (get-in first-step [:B 0]) [1/2 1/2] [1 0] [1 0])))
    (is (= [[1/2 1/2]] (smooth steps 0)))
    (is (= [[1/2 1/2] [1 0]] (smooth steps 1)))
    (is (= 1/2 (first-value first-step []) (first-value last-step [first-step])))
    (is (= :missing-step-prefix (:reason (first-value last-step [nil]))))
    (is (= :missing-smoothed-policy
           (:reason (first-value (assoc last-step :priorUnder [[0 0]]) [first-step]))))))

(deftest smoothing-refuses-short-sum-and-ignores-zero-posterior-failure
  ;; Two policies with the same reset dynamics, one missing its final filter.
  (let [[a b] (reset-steps)
        twice #(assoc % :policy [[0] [0]] :posterior [1/2 1/2]
                      :belief (vec (repeat 2 (first (:belief %))))
                      :priorUnder (vec (repeat 2 (first (:priorUnder %)))))
        start (twice a)
        end (twice b)
        smooth #'run-record/smoothed-run
        missing (smooth [start (assoc-in end [:belief 1] nil)] 1)
        failed (assoc-in end [:priorUnder 1] [0 0])]
    (is (= :missing-smoothed-policy (:reason missing)) (pr-str missing))
    (is (= :missing-smoothed-policy (:reason (smooth [start failed] 1))))
    (is (= [[1/2 1/2] [1 0]]
           (smooth [start (assoc failed :posterior [1 0])] 1)))))

(defn- first-stop-input [bound]
  {:states [:a :b] :observations [:only] :actions [:stay]
   :A [[1] [1]] :B [[[1 0] [0 1]]] :D [1/2 1/2]
   :C [[1] [1]] :preference-extension :repeat-last
   :E {:policies [[0]] :weights [1]} :horizon 1
   :beta-prior 1 :delta-beta 1/1000
   :stop-test {:statistic :first-state-uncertainty :bound bound}})

(defn- soft-record [input likelihood delta n receipt]
  ;; The runtime needs H >= 1. Stop at zero to use the Lean H = 0 prefix.
  ;; K79's fixed Lean logs are replay inputs. The constructor supplies
  ;; the kernel and message, and the engine generates its own log grid.
  (let [message (model/received :soft (assoc (dissoc receipt :logK) :likelihood likelihood))]
    (-> (:record (finished input [message]))
        (dissoc :refinement-steps)
        (assoc :delta delta :n n)
        (update-in [:rcv 0] merge receipt))))

(defn- one-state-record []
  (soft-record (assoc (first-stop-input 0)
                      :states [:only] :A [[1]] :B [[[1]]] :D [1])
               [1] 1/100 4 {:K [[1]] :logK [[0]] :xi [1] :l [1]}))

(def ^:private two-state-receipt
  ;; RationalCheckTrial.lean:919–929 QSoftTwoStates.rcv.
  {:K [[1/2 1/2] [1/4 3/4]]
   :logK [[-6931/10000 -6931/10000] [-13863/10000 -2877/10000]]
   :xi [0 1] :l [1]})

(defn- counted-soft-record [input counts likelihood delta n receipt]
  ;; The engine starts with H >= 1. Transcribe the examples' H = 0 for
  ;; the checker: one time index, an empty policy and no future rollout.
  ;; Keeping a future slot would charge 2δl risk slack even for unit mass.
  (let [rates (zipmap (keys counts-rates) (repeat 1))
        record (soft-record (assoc input :counts counts :rates rates)
                            likelihood delta n receipt)
        step (assoc (first (:step record)) :policy [[]] :C [[1]]
                    :predictedNext nil :point-action-masses nil)
        logs (-> (first (:logs record))
                 (assoc :logC [[0]] :logPred [[[0]]])
                 (update :certificates
                         (fn [certs]
                           (filterv (fn [{:keys [path]}]
                                      (or (= :logA (first path))
                                          (= [:logC 0] (subvec path 0 2))))
                                    certs))))]
    (assoc record :delta-l 1/100 :step [step] :logs [logs]
           :rcv [(first (:rcv record))] :smoothed [(first (:smoothed record))]
           :testValue [(first (:testValue record))])))

(defn- counted-one-step []
  (let [input (assoc (first-stop-input 0)
                     :states [:only] :A [[1]] :B [[[1]]] :D [1]
                     :stop-test {:statistic :estimate-uncertainty :bound 0})]
    (counted-soft-record input {:a [[1]] :c [1] :d [1] :e [1]}
                         [1] 1/100 4 {:K [[1]] :logK [[0]] :xi [1] :l [1]})))

(deftest q-one-step-soft-admission
  ;; RationalCheckTrial.lean:755–784,828–840,865–869
  ;; QOneStep.check_soft and check_softWrong use the full check.
  (let [record (counted-one-step)
        wrong (assoc-in record [:rcv 0 :K] [[1/2]])
        full (trial/check-record record)
        run (run-record/check-run-valid record)
        damaged (trial/check-record (assoc-in record [:wholeCounts :aAfter 0 0] 3))]
    (is (= [0 [0]] ((juxt :stop :testValue) record)))
    (is (= [[[2]] [2] [2] [2]] [(get-in record [:wholeCounts :aAfter])
                                  (get-in record [:wholeCounts :cAfter])
                                  (:dAfter record) (:eAfter record)]))
    (is (= :valid (:run full)) (:errors full))
    (is (= :valid (get-in full [:counts :QCountsValid])))
    (is (= "TrialRecord.Valid at 3δ, soft receipts checked at δ/12" (:reads-as full)))
    (is (= "DarkTower.AIF.QTrialRecord.check_sound" (:soundness full)))
    (is (= :valid (:run run)))
    (is (= "TrialRecord.RunValid at 3δ (checkRun_sound), soft receipts checked at δ/12"
           (:reads-as run)))
    (is (= "DarkTower.AIF.QTrialRecord.checkRun_sound" (:soundness run)))
    (is (= :invalid (get-in damaged [:counts :QCountsValid])))
    (is (= (dissoc run :counts) (dissoc damaged :counts)))
    (is (= :invalid (:run (trial/check-record wrong))))
    (is (contains? (run-parts wrong) :soft-kernel-log))
    (is (nil? (:soundness (trial/check-record wrong))))))

(defn- counted-two-states []
  (-> (counted-soft-record (first-stop-input 2/5)
                           {:a [[1] [1]] :c [1] :d [1 1] :e [1]}
                           [1/2 3/4] 1/10 256 two-state-receipt)
      (assoc-in [:step 0 :logEvidence] [-47/100])
      (assoc-in [:step 0 :F 0 :value] 47/100)))

(deftest q-soft-two-states-first-stop-admission
  ;; RationalCheckTrial.lean:930–954,985 QSoftTwoStates.check_record.
  ;; RationalFirstStateStop.lean:83–94 FirstStopExample.corrected/control.
  (let [record (counted-two-states)
        full (trial/check-record record)
        run (run-record/check-run-valid record)
        damaged (trial/check-record (assoc-in record [:dAfter 0] 2))
        control (trial/check-record (assoc-in record [:testValue 0] 0))]
    (is (= [2/5] (:testValue record)))
    (is (= [[7/5] [8/5]] (get-in record [:wholeCounts :aAfter])))
    (is (= [2] (get-in record [:wholeCounts :cAfter])))
    (is (= [7/5 8/5] (:dAfter record)))
    (is (= [2] (:eAfter record)))
    (is (= :valid (:run full)) (:errors full))
    (is (= :valid (get-in full [:counts :QCountsValid])))
    (is (= "TrialRecord.Valid at 3δ, soft receipts checked at δ/12" (:reads-as full)))
    (is (= "DarkTower.AIF.QTrialRecord.checkFirst_sound" (:soundness full)))
    (is (= :invalid (get-in damaged [:counts :QCountsValid])))
    (is (= (dissoc run :counts) (dissoc damaged :counts)))
    (is (= :invalid (:run control)))
    (is (= [:test_value] (mapv :part (:errors control))))
    (is (nil? (:reads-as control)))
    (is (nil? (:soundness control)))))

(defn- finish-soft [input data n]
  (let [started (trial/begin (assoc input :record-options {:n n :fuel 8}))
        message (model/received :soft data)
        stepped (trial/step 8 started message)]
    (if (= :ok (:status stepped))
      (trial/finish (:state stepped))
      stepped)))

(deftest engine-builds-lean-soft-receipts
  ;; RationalCheckTrial.lean:828–869 and :921–990. Use the same values
  ;; for the kernel, message and likelihood, with the engine's log grid.
  (let [one (finish-soft (assoc (first-stop-input 0)
                                :states [:only] :A [[1]] :B [[[1]]] :D [1])
                         {:K [[1]] :xi [1] :likelihood [1] :l [1]} 4)
        two (finish-soft (first-stop-input 2/5)
                         (assoc (dissoc two-state-receipt :logK) :likelihood [1/2 3/4]) 256)
        receipt (get-in two [:record :rcv 0])]
    (is (= :valid (get-in one [:verdict :run])))
    (is (= [[0]] (get-in one [:record :rcv 0 :logK])))
    (is (= :valid (get-in two [:verdict :run])))
    (is (= [2/5 3/5] (get-in two [:record :step 0 :belief 0])))
    (is (= [1/2 3/4] (:likelihood receipt)))
    (is (= [0 0] (mapv first (:logK receipt))))
    (is (= (:logK receipt) (get-in two [:record :step 0 :logK])))
    (is (every? true? (map (fn [row value]
                             (:valid (logcert/log-cert? 256 1/120 (second row) value)))
                           (:logK receipt) [1/2 3/4])))
    (is (= :soft-point-mismatch
           (:reason (model/received :soft {:K [[1/2]] :xi [1] :likelihood [1] :l [1]}))))))

(deftest weighted-receipts-are-checked-before-acting
  (let [data {:K [[1/4 1] [1/4 1]] :xi [1/2 1/2] :l [0]}
        state (trial/begin (assoc (first-stop-input 1/2) :record-options {:n 256 :fuel 8}))]
    (doseq [likelihood [[1 1/2] [5/8 5/8]]]
      (let [receipt (model/received :soft (assoc data :likelihood likelihood))
            result (trial/step 8 state receipt)]
        (is (= :soft (:kind receipt)))
        (is (= :refused (:status result)))
        (is (= :soft-likelihood-log (:reason result)))
        (is (= 0 (get-in result [:detail :state])))
        (is (identical? state (:state result)))))
    (doseq [likelihood [[1/2 1/2] [500001/1000000 1/2]]]
      (let [result (trial/step 8 state (model/received :soft (assoc data :likelihood likelihood)))]
        (is (= :ok (:status result)))
        (is (= :valid (get-in (trial/finish (:state result)) [:verdict :run])))))
    (let [zero (assoc data :xi [0 0] :likelihood [1 1])
          bad (assoc zero :likelihood [1/2 1])]
      (is (= :ok (:status (trial/step 8 state (model/received :soft zero)))))
      (is (= :soft-likelihood-log (:reason (trial/step 8 state (model/received :soft bad))))))))

(deftest non-point-uses-weighted-log
  ;; sqrt(1/4 * 1) = 1/2. The arithmetic sum 5/8 is not the likelihood.
  (let [data {:K [[1/4 1] [1/4 1]] :xi [1/2 1/2] :l [0]}
        good (finish-soft (first-stop-input 1/2) (assoc data :likelihood [1/2 1/2]) 256)
        bad (finish-soft (first-stop-input 1/2) (assoc data :likelihood [5/8 5/8]) 256)]
    (is (= :valid (get-in good [:verdict :run])))
    (is (= :soft-likelihood-log (:reason bad)))
    (is (nil? (:record bad)))
    (is (contains? (run-parts (assoc-in (:record good) [:rcv 0 :logK 0 0] 0))
                   :soft-kernel-log))))

(deftest a-point-receipt-skips-early-log-search
  (let [receipt (model/received :soft {:K [[1/2] [1/2]] :xi [1] :l [0]
                                      :likelihood [1/2 1/2]})]
    (with-redefs [logcert/certify-log (fn [& _] (throw (AssertionError. "unexpected search")))]
      (is (nil? (run-record/soft-admission-error receipt {:n 64 :fuel 8}))))))

(defn- zero-row-data [value]
  {:K [[0 value] [1 1]] :xi [1 1] :likelihood [0 1] :l [0]})

(deftest weighted-zero-and-kernel-budget
  ;; The zero row has no likelihood log. Its other active kernel
  ;; entry still has a certificate. Evidence is certain on state 1.
  (let [input (assoc (first-stop-input 0) :D [0 1])
        data (zero-row-data 1/2)
        {:keys [record verdict]} (finish-soft input data 64)
        cert (logcert/certify-log 1/2 {:n 64 :fuel 8 :delta-max 64})
        dk (get-in cert [:certificate :delta])]
    (is (= :valid (:run verdict)))
    (is (= [0 (get-in cert [:certificate :l])] (get-in record [:rcv 0 :logK 0])))
    (is (pos? dk))
    (is (= (* 12 dk) (:delta record)))
    (is (= :soft-weighted-zero
           (:reason (model/received :soft (assoc data :likelihood [1 1])))))
    (let [refused (finish-soft input (zero-row-data 1/100) 64)]
      (is (= :soft-delta-exceeds-one (:reason refused)))
      (is (> (get refused :delta 0) 1))
      (is (nil? (:record refused))))))

(deftest failed-kernel-certificate-refuses
  ;; Only the kernel uses 1/2. A failed search cannot leave a log in
  ;; the record or fall back to a second, more permissive search.
  (let [input (assoc (first-stop-input 0) :D [0 1])
        certify logcert/certify-log
        calls (atom [])]
    (with-redefs [logcert/certify-log
                  (fn [value opts]
                    (if (= value 1/2)
                      (do (swap! calls conj opts) {:status :refused :reason :test-search-failed})
                      (certify value opts)))]
      (let [result (finish-soft input (zero-row-data 1/2) 64)]
        (is (= :soft-log-certification-failed (:reason result)))
        (is (= :test-search-failed (:detail result)))
        (is (nil? (:record result)))
        (is (= [64] (mapv :n @calls)))))))

(deftest q-one-step-wrong-likelihood
  ;; QOneStep.softWrongLik_kernel and check_softWrongLik, lines 847–859.
  (let [record (-> (one-state-record)
                   (assoc :delta 1/10 :n 256)
                   (assoc-in [:rcv 0 :K] [[1/2]])
                   (assoc-in [:rcv 0 :logK] [[-6931/10000]]))]
    (is (:valid (logcert/log-cert? 256 1/120 -6931/10000 1/2)))
    (is (= :invalid (:run (run-record/check-run-valid record))))
    (is (contains? (run-parts record) :soft-likelihood-log))))

(deftest q-soft-two-states
  ;; RationalCheckTrial.lean:881–990, QSoftTwoStates.check_record and
  ;; check_wrongColumn. Stop at zero with the same prior and receipt.
  (let [record (soft-record (first-stop-input 2/5) [1/2 3/4] 1/10 256 two-state-receipt)
        wrong (-> (soft-record (first-stop-input 1/2) [1/2 1/2] 1/10 256
                               {:K [[1/2] [1/2]] :xi [1] :l [1]})
                  (update-in [:rcv 0] merge two-state-receipt))]
    (is (= [2/5 3/5] (get-in record [:step 0 :belief 0])))
    (is (= :valid (:run (run-record/check-run-valid record))))
    (is (= :invalid (:run (run-record/check-run-valid wrong))))
    (is (contains? (run-parts wrong) :soft-likelihood-log))
    (is (contains? (run-parts (assoc-in record [:step 0 :belief 0] [4/5 1/5])) :bayes))))

(deftest scratch-kernel-at-exact-tolerance
  ;; Claude-67 scratch values, not a Lean fixture.
  (let [receipt {:K [[1/8 7/8] [7/8 1/8]]
                 :xi [1 0] :logK [[-20794/10000 0] [-1335/10000 0]]
                 :l [0]}
        record (soft-record (first-stop-input 1/8) [1/8 7/8] 3/50 512 receipt)]
    (is (= :valid (:run (run-record/check-run-valid record))))
    (is (contains? (run-parts (assoc record :n 64)) :soft-kernel-log))
    ;; Widening 1/200 to 3/50 would accept this first log.
    (is (:valid (logcert/log-cert? 512 3/50 -21/10 1/8)))
    (is (contains? (run-parts (assoc-in record [:rcv 0 :logK 0 0] -21/10))
                   :soft-kernel-log))))

(deftest weighted-zero-needs-no-log-certificate
  (let [receipt {:xi [1 1] :K [[0 1/2] [1 1]] :logK [[0 0] [0 0]] :l [0]}
        record (soft-record (first-stop-input 0) [0 1] 1/10 256 receipt)
        wrong (-> (soft-record (first-stop-input 1/2) [1 1] 1/10 256
                               (assoc receipt :K [[1 1] [1 1]]))
                  (assoc-in [:rcv 0 :K] (:K receipt)))]
    (is (= :valid (:run (run-record/check-run-valid record))))
    (is (= :invalid (:run (run-record/check-run-valid wrong))))
    (is (contains? (run-parts wrong) :soft-weighted-zero))))

(deftest soft-log-sum-uses-the-weights
  ;; 1/2 times log(1/4) is log(1/2). The unweighted log is wrong.
  (let [record (soft-record (first-stop-input 1/2) [1/2 1/2] 1/10 256
                            {:K [[1/4] [1/4]] :logK [[-13863/10000] [-13863/10000]]
                             :xi [1/2] :l [0]})]
    (is (= :valid (:run (run-record/check-run-valid record))))
    (is (contains? (run-parts (assoc-in record [:rcv 0 :xi] [1]))
                   :soft-likelihood-log))))

(deftest soft-receipt-required
  (let [record (one-state-record)
        bare (update-in record [:rcv 0] select-keys [:kind :likelihood])
        verdict (run-record/check-run-valid bare)]
    (is (= :invalid (:run verdict)))
    (is (= [{:part :soft-receipt-incomplete :t 0 :missing [:K :xi :logK]}]
           (:errors verdict)))
    (doseq [result [verdict (trial/check-record bare)]]
      (is (nil? (:reads-as result)))
      (is (nil? (:soundness result))))
    (doseq [field [:K :xi :logK]]
      (is (= [field] (-> (update-in record [:rcv 0] dissoc field)
                         run-record/check-run-valid :errors first :missing))))))

(deftest soft-receipt-domain
  (let [record (one-state-record)]
    (doseq [[path value part] [[[:delta] 101/100 :soft-delta-range]
                               [[:rcv 0 :xi] [-1] :soft-xi-negative]
                               [[:rcv 0 :xi] [3] :soft-xi-total]
                               [[:rcv 0 :xi] [0.5] :soft-xi-shape]
                               [[:rcv 0 :K] [[1 0]] :soft-kernel-shape]
                               [[:rcv 0 :logK] [[0.0]] :soft-logK-shape]]]
      (let [bad (assoc-in record path value)]
        (is (= :invalid (:run (run-record/check-run-valid bad))))
        (is (contains? (run-parts bad) part))))
    (is (= :valid (:run (run-record/check-run-valid
                          (assoc-in record [:rcv 0 :d-k] [[999]])))))))

(deftest soft-and-first-state-require-both
  (let [record (one-state-record)
        bad-kernel (assoc-in record [:rcv 0 :K] [[1/2]])
        bad-stop (assoc-in record [:testValue 0] 1/1000)]
    (is (= "RunValid at 3δ with FirstStop, soft receipts checked at δ/12"
           (:reads-as (trial/check-record record))))
    (is (= "DarkTower.AIF.QTrialRecord.checkFirstRun_sound"
           (:soundness (trial/check-record record))))
    (doseq [[bad expected] [[bad-kernel #{:soft-kernel-log}]
                            [bad-stop #{:test_value :test_met}]]]
      (let [verdict (trial/check-record bad)]
        (is (= :invalid (:run verdict)))
        (is (= expected (set (map :part (:errors verdict)))))
        (is (nil? (:reads-as verdict)))
        (is (nil? (:soundness verdict)))))
    (is (= #{:test_value :test_met :soft-kernel-log}
           (run-parts (assoc-in bad-kernel [:testValue 0] 1/1000))))))

(deftest first-stop-example-prefixes-and-controls
  ;; RationalFirstStateStop.lean:84–151. The engine requires H >= 1, so
  ;; corrected/control use the same zero prefix as the Lean H = 0 pair.
  (let [nothing (model/received :nothing)
        soft (model/received :soft (assoc (dissoc two-state-receipt :logK)
                                         :likelihood [1/2 3/4]))
        corrected (soft-record (first-stop-input 2/5) [1/2 3/4] 1/10 256 two-state-receipt)
        control (assoc-in corrected [:testValue 0] 0)
        two (-> (:record (finished (first-stop-input 2/5) [nothing soft]))
                (dissoc :refinement-steps)
                (assoc :delta 1/10 :n 256)
                (update-in [:rcv 1] merge two-state-receipt))
        reused (assoc-in two [:testValue 0] 2/5)
        early (:record (finished (first-stop-input 1/2) [nothing]))]
    (is (= [2/5 nil] (:testValue corrected)))
    (is (= :valid (:run (trial/check-record corrected))))
    (is (contains? (run-parts control) :test_value))
    (is (= [1/2 2/5] (:testValue two)))
    (is (= [[1/2 1/2] [2/5 3/5]]
           (mapv #(first (#'run-record/smoothed-run (:step two) %)) [0 1])))
    (is (= :valid (:run (trial/check-record two))))
    (is (= :invalid (:run (trial/check-record reused))))
    (is (contains? (run-parts reused) :test_value))
    (is (= [0 [1/2 nil]] ((juxt :stop :testValue) early)))
    (is (= :valid (:run (trial/check-record early))))
    (is (= "RunValid at 3δ with FirstStop, soft receipts checked at δ/12"
           (:reads-as (trial/check-record two))))
    (is (= "DarkTower.AIF.QTrialRecord.checkFirstRun_sound"
           (:soundness (trial/check-record two))))
    ;; Rewinding from step 1 with step 0's reset B gives [1/2 1/2].
    (let [different (assoc-in two [:step 0 :B 0] [[1 0] [1 0]])
          parts (run-parts different)]
      (is (contains? parts :same))
      (is (contains? parts :test_value)))))

(deftest first-stop-certificate-needs-exact-replay
  (let [input (first-stop-input 1/8)
        messages (vec (repeat 2 (model/received :nothing)))
        record (:record (finished input messages))
        verdict (trial/check-record record)
        changed (update-in (assoc record :delta 1/10) [:testValue 0] + 1/1000)]
    (is (= :valid (:run verdict)))
    (is (= "RunValid at 3δ with FirstStop" (:reads-as verdict)))
    (is (= "DarkTower.AIF.QTrialRecord.checkFirstRun_sound" (:soundness verdict)))
    (is (= :invalid (:run (trial/check-record changed))))
    (is (contains? (run-parts changed) :test_value))
    (is (nil? (:soundness (trial/check-record changed))))
    (is (contains? (run-parts (assoc-in record [:step 1 :belief 0] nil))
                   :missing-smoothed-policy))
    (is (contains? (run-parts (assoc-in record [:step 1 :priorUnder 0] [0 0]))
                   :missing-smoothed-policy))
    (is (contains? (run-parts (assoc-in record [:step 0 :B 0] [[1 0] [1 0]]))
                   :same))))

(deftest first-stop-count-model-needs-both-checks
  ;; RationalFirstStateStop.lean:65–68 checkFirst_sound.
  (let [mdl (assoc (first-stop-input 1/8)
                   :counts {:a [[1] [1]] :c [1] :d [1 1] :e [1]} :rates counts-rates)
        {:keys [record verdict]} (finished mdl (vec (repeat 2 (model/received :nothing))))]
    (is (= :valid (get-in verdict [:counts :QCountsValid])))
    (is (= "TrialRecord.Valid at 3δ" (:reads-as verdict)))
    (is (= "DarkTower.AIF.QTrialRecord.checkFirst_sound" (:soundness verdict)))
    (is (= :invalid (:run (trial/check-record (assoc-in record [:testValue 0] 0)))))
    (is (= "RunValid at 3δ with FirstStop"
           (:reads-as (trial/check-record (update-in record [:dAfter 0] + 1)))))))

(deftest first-state-stop-distinguishes-collapse
  (let [messages (vec (repeat 2 (model/received :soft (source/point-receipt [1 1] 2))))
        current (assoc-in collapse-model [:stop-test :statistic] :estimate-uncertainty)
        old (run-state current messages)
        prefix (run-state collapse-model messages)
        terminal (:state (trial/step 8 prefix (model/received :nothing)))
        record (:record (trial/finish terminal))]
    (is (= [:stopped-by-test 1] ((juxt :phase :stop) old)))
    (is (= [1/2 0 nil] (get-in (trial/finish old) [:record :testValue])))
    (is (= :active (:phase prefix)))
    (is (= [1/2 1/2] (:test-values prefix)))
    (is (= [:stopped-at-horizon 2] ((juxt :phase :stop) terminal)))
    (is (= [1/2 1/2 1/2] (:testValue record)))
    (is (= [1/2 1/2] (first (:smoothed record))))
    (is (= :valid (:run (run-record/check-run-valid record))))))

(defn- discriminating-state []
  (run-state (assoc collapse-model :B [[[1 0] [0 1]]]
                    :stop-test {:statistic :first-state-uncertainty :bound 1/10})
             [(model/received :nothing) (model/received :soft (source/point-receipt [1 1/9] 2))]))

(deftest second-message-discriminates-first-state
  (let [state (discriminating-state)
        record (:record (trial/finish state))]
    ;; Identity transition: (1/2, 1/18) / (1/2 + 1/18) = (9/10, 1/10).
    (is (= [9/10 1/10] (first (:smoothed record))))
    (is (= [1/2 1/10 nil] (:testValue record)))
    (is (= [1/2 1/10] (:test-values state)))
    (is (= [:stopped-by-test 1] ((juxt :phase :stop) state)))))

(deftest first-state-replay-checks-the-crossing
  (let [record (-> (:record (trial/finish (discriminating-state)))
                   (dissoc :refinement-steps)
                   (assoc :delta 1/5 :n 256)
                   (update-in [:rcv 1] merge {:K [[1] [1/9]] :logK [[0] [-21972/10000]]
                                              :xi [1] :l [0 0]}))]
    (is (= :valid (:run (run-record/check-run-valid record))))
    (is (= :missing-step-prefix
           (:reason (run-record/stopping-statistic :first-state-uncertainty
                                                   (get-in record [:step 1])))))
    (is (contains? (run-parts (assoc-in record [:testValue 1] 0)) :test_value))
    (is (contains? (run-parts (assoc record :testBound 0)) :test_met))
    (is (contains? (run-parts (assoc record :testBound 1/2)) :test_not_before))
    (is (contains? (run-parts (assoc record :stop 0)) :test_met))
    (is (contains? (run-parts (assoc record :stop 2)) :step_iff))))

(deftest first-state-mixes-at-the-current-prefix
  (let [mdl (assoc fixture/switching-model :D [1/2 1/2]
                   :stop-test {:statistic :first-state-uncertainty :bound 0})
        record (:record (finished mdl observations))
        prefix (assoc record :stop 1)
        estimate (brute-smoothed prefix mdl observations 0)
        earlier (brute-smoothed (assoc-in prefix [:step 1 :posterior]
                                         (get-in record [:step 0 :posterior]))
                                mdl observations 0)]
    ;; Stay: (9/100, 9/100) -> (1/2, 1/2). Swap: (81/100, 1/100) -> (81/82, 1/82).
    (is (= [1/2 1/2] (brute-policy-marginal mdl [0 0] observations 1 0)))
    (is (= [81/82 1/82] (brute-policy-marginal mdl [1 0] observations 1 0)))
    (is (not= estimate earlier))
    (is (not= (reduce max estimate) (reduce max earlier)))
    (is (= (- 1 (reduce max estimate)) (get-in record [:testValue 1])))
    (is (not= estimate (first (:smoothed record))))
    (is (= :valid (:run (run-record/check-run-valid record))))))

(deftest first-state-ignores-ruled-out-policies
  (let [mdl (assoc fixture/switching-model :D [1/2 1/2] :A [[1 0] [0 1]]
                   :B [[[1 0] [0 1]] [[0 1] [0 1]]]
                   :stop-test {:statistic :first-state-uncertainty :bound 0})
        record (:record (finished mdl [(model/received :nothing)
                                       (model/received :said 0)]))]
    ;; Action 1 forces state 1, so observing 0 rules out both policies starting with 1.
    (is (= [nil nil] (subvec (get-in record [:step 1 :belief]) 2)))
    (is (= [0 0] (subvec (get-in record [:step 1 :posterior]) 2)))
    (is (= [1 0] (first (:smoothed record))))
    (is (= [1/2 0 nil] (:testValue record)))
    (is (= :valid (:run (run-record/check-run-valid record))))))

(deftest run-check-conjuncts-from-codex-23-r2
  (let [record (:record @counts-finished)]
    (is (= :valid (:run (run-record/check-run-valid record))))
    (testing "QBeliefRcv .said o requires r.obs = o (RationalCheckTrial.lean:189)"
      (is (= :said (get-in record [:rcv 1 :kind])))
      (is (= 1 (get-in record [:rcv 1 :value])))
      (is (contains? (run-parts (assoc-in record [:step 1 :obs] 0)) :received_obs)))
    (testing "the belief branch is taken from rcv; an unsupported kind is refused"
      (is (contains? (run-parts (assoc-in record [:rcv 1 :kind] :unknown))
                     :received_unsupported)))
    (testing "QRunState dHanded: a distribution equal to every step's D"
      (is (= :valid (:run (run-record/check-run-valid
                           (assoc record :dHanded (get-in record [:step 0 :D]))))))
      (is (= #{:handed_D} (run-parts (assoc record :dHanded [1 0]))))
      ;; QDist is within delta (~0.17) of summing to 1; a sum of 3/4 is not.
      (is (= #{:handed_dist :handed_D} (run-parts (assoc record :dHanded [1/2 1/4])))))
    (testing "QRunValid 0 <= delta and QRolloutValid 0 <= delta-l are typed"
      (is (= #{:delta_nonneg} (run-parts (assoc record :delta -1))))
      (is (= #{:delta_l_nonneg} (run-parts (assoc record :delta-l -1)))))
    (testing "delta-l and n are held once, at the top level, and the checker reads them"
      (is (every? (fn [logs] (not (or (contains? logs :delta-l) (contains? logs :n))))
                  (remove nil? (:logs record))))
      (is (= :invalid (:run (run-record/check-run-valid (assoc record :delta-l 0))))))))

(def ^:private tightening-certificate {:l 0 :value 1 :delta 1})

(defn- tighten-for-test [certificate]
  (#'run-record/tighten-certificate 64 certificate))

(deftest tightening-distinguishes-initial-delta
  (let [certificates [tightening-certificate (assoc tightening-certificate :delta 1/3)]
        expected (mapv tighten-for-test certificates)]
    (is (not= (:delta (first expected)) (:delta (second expected))))
    (is (= expected (log-reuse/with-certificate-cache #(mapv tighten-for-test certificates))))))

(defn- count-tightening-checks [exercise]
  (let [checks (volatile! 0)
        original logcert/log-cert?]
    (with-redefs [logcert/log-cert? (fn [n delta l value]
                                     (vswap! checks inc)
                                     (original n delta l value))]
      (exercise checks))))

(deftest tightening-keeps-print-representations-distinct
  (let [certificates [tightening-certificate
                      (assoc tightening-certificate :value 1N)
                      (assoc tightening-certificate :value (biginteger 1))
                      (assoc tightening-certificate :delta 1N)]
        expected (mapv (comp pr-str tighten-for-test) certificates)]
    (count-tightening-checks
     (fn [checks]
       (log-reuse/with-certificate-cache
        #(do (is (= expected (mapv (comp pr-str tighten-for-test) certificates)))
             (is (= 80 @checks) "Each printed representation bisects separately")
             (is (= expected (mapv (comp pr-str tighten-for-test) certificates)))
             (is (= 80 @checks) "Each exact repeat hits")))))))

(deftest tightening-reuse-is-scoped-to-one-record
  (count-tightening-checks
   (fn [checks]
     (let [cert tightening-certificate]
       (tighten-for-test cert)
       (tighten-for-test cert)
       (is (= 40 @checks) "Both unscoped calls bisect")
       (log-reuse/with-certificate-cache
        #(let [first (tighten-for-test (assoc cert :path [:first]))
               second (tighten-for-test (assoc cert :path [:second]))]
           (is (identical? (:delta first) (:delta second)))
           (is (= [[:first] [:second]] (mapv :path [first second])))
           (is (= 60 @checks) "One search serves both paths")))
       (log-reuse/with-certificate-cache
        #(do (tighten-for-test cert)
             (is (= 80 @checks) "A fresh scope starts empty")))))))

(deftest tightening-cache-preserves-full-finish-bytes
  (let [state (run-state counts-switching-model observations)
        calls (volatile! 0)
        misses (volatile! 0)
        cached-tightening log-reuse/cached-tightening
        uncached (with-redefs [log-reuse/cached-tightening (fn [_fuel _n _l _value _delta bisect]
                                                          (bisect))]
                   (trial/finish state))
        cached (with-redefs [log-reuse/cached-tightening
                             (fn [fuel n l value delta bisect]
                               (vswap! calls inc)
                               (cached-tightening fuel n l value delta
                                                  #(do (vswap! misses inc) (bisect))))]
                 (trial/finish state))]
    (is (< 0 @misses @calls) "This record reaches tightening and reuses a delta")
    (is (= :valid (get-in uncached [:verdict :run]) (get-in cached [:verdict :run])))
    (is (= (pr-str (:record uncached)) (pr-str (:record cached))))
    (is (= (pr-str (:verdict uncached)) (pr-str (:verdict cached))))))

(deftest legal-nil-steps-after-stop
  (let [{:keys [record state]} (finished (first-stop-input 1/2) [(model/received :nothing)])
        intended (trial/intended-settings state)]
    (is (= [true false] (mapv some? (:step record))))
    (doseq [check [run-record/check-run-valid trial/check-record]]
      (is (= :valid (:run (check record))))
      (is (= (assoc (check record) :settings-source :supplied) (check record intended)))
      (is (= [0] (mapv :t (:errors (check record (dissoc intended :A)))))))))

(deftest unused-fields-retain-their-existing-run-verdict
  (let [record (:record @counts-finished)
        nothing (:record (finished (first-stop-input 1/2) [(model/received :nothing)]))]
    (doseq [changed [(dissoc record :dBefore) (dissoc record :eBefore)
                     (update-in nothing [:step 0] dissoc :logEvidence)]]
      (is (= :valid (:run (trial/check-record changed)))))
    ;; QPreference and QRolloutValid require C at every time, even at stop.
    (let [missing (update-in nothing [:step 0] dissoc :C)
          result (trial/check-record missing)]
      (is (= :invalid (:run result)))
      (is (= {:part :malformed-record :field :C :path [:C]
              :expected 2 :recorded nil :t 0}
             (first (:errors result)))))))

(defn- check-base-verdict [record expected]
  (let [result (trial/check-record record)]
    (is (= (first expected) (:run (run-record/check-run-valid record))))
    (is (= expected (into [(:run result)]
                          (map (:counts result) [:QCounts :QLearn :QCountsValid]))))))

(deftest terminal-belief-is-exact
  (check-base-verdict (update-in (counted-two-states) [:step 0 :belief 0 0] + 1/1000)
                      [:invalid :valid :valid :valid])
  (check-base-verdict (update-in (:record @counts-finished) [:step 2 :belief 1] conj 0)
                      [:invalid :valid :valid :valid]))

(deftest empty-handed-vectors
  (doseq [field [:handedFirst :handedDown]]
    (testing (name field)
      (check-base-verdict (assoc-in (:record @counts-finished) [:step 0 field] [])
                          [:invalid :valid :valid :valid]))))

(deftest trailing-coordinates-and-empty-counts
  (let [record (:record @counts-finished)]
    (check-base-verdict (update-in record [:wholeCounts :aAfter 0] conj 0)
                        [:valid :valid :invalid :invalid])
    (check-base-verdict (update-in record [:smoothed 0] conj 0)
                        [:invalid :valid :valid :valid])
    (check-base-verdict (assoc record :dBefore []) [:valid :invalid :invalid :invalid])
    (check-base-verdict (assoc record :dBefore [1]) [:valid :invalid :invalid :invalid])
    (check-base-verdict (assoc-in record [:wholeCounts :cBefore] [])
                        [:valid :invalid :invalid :invalid])))

(deftest soft-outcomes-belong-to-learning
  (let [record (counted-two-states)
        bad (assoc-in record [:rcv 0 :l 0] false)
        result (trial/check-record bad)]
    (check-base-verdict (update-in record [:rcv 0 :l] conj 0) [:invalid :valid :valid :valid])
    (is (= :valid (:run (run-record/check-run-valid bad))))
    (is (= :valid (:run result)))
    (is (= :invalid (get-in result [:counts :QCountsValid])))
    (is (= [:l] (mapv :field (get-in result [:counts :errors]))))
    (is (not-any? #(contains? result %) [:reads-as :soundness]))))

(deftest zero-horizon-does-not-read-bound-or-actions
  (let [record (counted-one-step)]
    (check-base-verdict (dissoc record :testBound) [:valid :valid :valid :valid])
    (let [bad (assoc-in record [:step 0 :policy] (list []))]
      (is (= [{:part :malformed-record :field :policy :t 0}]
             (:errors (run-record/check-run-valid bad)))))))

(deftest long-log-depth
  (let [record (assoc (counted-one-step) :n 2147483648)]
    (check-base-verdict (assoc record :delta 0 :delta-l 0) [:valid :valid :valid :valid])
    (doseq [changed [record (assoc record :n Long/MAX_VALUE :delta 0 :delta-l 0)]]
      (let [result (run-record/check-run-valid changed)]
        (is (= :invalid (:run result)))
        (is (= [:n] (mapv :field (:errors result))))))))

(deftest first-state-at-zero-needs-only-the-estimate
  (is (= 1/2 (run-record/stopping-statistic :first-state-uncertainty
                                            {:step 0 :stateEstimate [1/2 1/2]} []))))

(deftest malformed-run-refuses-after-arithmetic-fails
  (doseq [[record field] [[{} :delta] [{:delta 0 :delta-l 0 :stop 0 :step []} :step]]]
    (let [result (run-record/check-run-valid record)]
      (is (= :invalid (:run result)))
      (is (some #(= field (:field %)) (:errors result)))))
  (let [result (run-record/stopping-statistic :estimate-uncertainty {} [])]
    (is (= [:refused :malformed-record [:stateEstimate]]
           ((juxt :status :reason :fields) result)))))

(deftest original-statistic-results
  (doseq [kind [:estimate-uncertainty :first-state-uncertainty]]
    (is (= 1/2 (run-record/stopping-statistic kind {:step 0 :stateEstimate (list 1/2 1/2)} []))))
  ;; The second coordinate has zero predicted mass. Rewind skips its B cell.
  (let [prior [21/92 21/92 21/92 21/92 8/92]
        predicted [1 0 0 0 0]
        previous {:step 0 :policy [[0]] :belief [prior]
                  :B [(assoc-in (vec (repeat 5 predicted)) [0 1] false)]}
        step {:step 1 :policy [[0]] :D prior :posterior [1]
              :priorUnder [predicted] :belief [predicted]}]
    (is (= 71/92 (run-record/stopping-statistic :first-state-uncertainty step [previous])))
    (is (= {:status :refused :reason :missing-smoothed-policy :t 1 :policy 0}
           (run-record/stopping-statistic :first-state-uncertainty (assoc step :belief []) [previous])))))

(deftest original-inexact-residual-results
  (let [record (counted-one-step)
        run {:run :valid :delta 1/100 :delta-l 1/100 :n 4
             :settings-source :record :allowance-check :legacy-record-tolerances-only
             :reads-as "TrialRecord.RunValid at 3δ (checkRun_sound), soft receipts checked at δ/12"
             :counts :unchecked :soundness "DarkTower.AIF.QTrialRecord.checkRun_sound"}
        full {:run :valid :delta 1/100 :delta-l 1/100 :n 4
              :settings-source :record :allowance-check :legacy-record-tolerances-only
              :reads-as "TrialRecord.Valid at 3δ, soft receipts checked at δ/12"
              :counts {:QCounts :valid :QLearn :valid :QCountsValid :valid :errors []}
              :soundness "DarkTower.AIF.QTrialRecord.check_sound"}]
    (doseq [[path value] [[[:step 0 :G 0] 0.0] [[:step 0 :F 0 :value] 0.0]
                          [[:smoothed 0 0] 1.0]]]
      (let [changed (assoc-in record path value)]
        (is (= run (run-record/check-run-valid changed)) (pr-str path))
        (is (= full (trial/check-record changed)) (pr-str path))))))

(deftest indexed-count-reads-refuse-lists
  (let [record (counted-one-step)]
    (doseq [path [[:eBefore] [:wholeCounts :cBefore]]]
      (let [changed (assoc-in record path (list 1))
            field (peek path)
            checked (trial/check-record changed)]
        (is (= :valid (:run (run-record/check-run-valid changed))))
        (is (= {:run :valid :delta 1/100 :delta-l 1/100 :n 4
                :settings-source :record :allowance-check :legacy-record-tolerances-only}
               (select-keys checked [:run :delta :delta-l :n :settings-source :allowance-check])))
        (is (= {:QCounts :invalid :QLearn :invalid :QCountsValid :invalid
                :errors [{:part :malformed-record :field field :path [field]
                          :expected 1 :recorded nil}]}
               (:counts checked)))))))

(deftest successful-checks-skip-diagnostics
  (let [record (counted-one-step)
        called (atom [])]
    (with-redefs [run-record/run-fields (fn [_] (swap! called conj :run))
                  run-record/statistic-fields (fn [& _] (swap! called conj :statistic))
                  trial/count-fields (fn [_] (swap! called conj :counts))]
      (is (= :valid (:run (trial/check-record record))))
      (is (= 1/2 (run-record/stopping-statistic :estimate-uncertainty {:stateEstimate [1/2]})))
      (is (empty? @called)))))

(deftest replay-rejects-short-estimate-before-the-statistic
  (let [record (assoc-in (counted-one-step) [:step 0 :stateEstimate] [])]
    (is (= {:run :invalid :delta 1/100 :delta-l 1/100 :n 4
            :settings-source :record :allowance-check :legacy-record-tolerances-only
            :errors [{:part :malformed-record :field :stateEstimate :path [:stateEstimate]
                      :expected 1 :recorded 0 :t 0}]}
           (run-record/check-run-valid record)))))

(deftest unidentified-faults-are-refusals
  (let [result (run-record/stopping-statistic :estimate-uncertainty
                                               {:stateEstimate [Long/MIN_VALUE]} [])]
    (is (= {:status :refused :reason :malformed-record :fields [:unidentified]
            :errors [{:part :malformed-record :field :unidentified
                      :exception "java.lang.ArithmeticException"}]} result)))
  (let [result (run-record/check-run-valid (sorted-map "stop" 0))]
    (is (= :invalid (:run result)))
    (is (= [:unidentified] (mapv :field (:errors result))))))

(deftest lazy-faults-stay-inside-the-entry
  (with-redefs [run-record/check-run-valid*
                (fn [_] {:run :invalid :errors [(lazy-seq (throw (AssertionError. "late")))]})]
    (is (= [{:part :malformed-record :field :unidentified :exception "java.lang.AssertionError"}]
           (:errors (run-record/check-run-valid (counted-one-step))))))
  (with-redefs [run-record/check-run-valid* (fn [_] (throw (StackOverflowError.)))]
    (is (thrown? StackOverflowError (run-record/check-run-valid {})))))

(deftest seeded-nested-record-damage
  (let [seed 77026
        rng (java.util.Random. seed)
        records [(:record @counts-finished) (one-state-record)
                 (:record (finished (first-stop-input 1/2) [(model/received :nothing)]))]
        pick (fn [xs] (nth xs (.nextInt rng (count xs))))]
    (doseq [i (range 360)]
      (let [record (pick records)
            t (.nextInt rng (inc (:stop record)))
            path (pick [[:step t :belief 0] [:step t :priorUnder 0]
                        [:step t :policy 0] [:step t :F 0 :value]
                        [:step t :D 0] [:step t :B 0 0] [:step t :A 0]
                        [:step t :posterior 0] [:step t :stateEstimate]
                        [:step t :logE 0] [:step t :G 0] [:step t :beta]
                        [:logs t :logA 0] [:logs t :logC 0]
                        [:smoothed t] [:testValue t]])
            value (pick [nil :bad 7 [] {} 1/4 0 -1])
            changed (assoc-in record path value)
            context (pr-str {:seed seed :case i :path path :value value})]
        (testing context
          (try
            (let [run (run-record/check-run-valid changed)
                  trial (trial/check-record changed)]
              (is (#{:valid :invalid} (:run run)))
              (is (#{:valid :invalid} (:run trial)))
              (is (= (:run run) (:run trial))))
            (catch Exception e
              (throw (ex-info context {:seed seed :case i} e)))))))))

(deftest model-rows-use-the-run-delta
  ;; QDist, QModel and QPreference, RationalCheck.lean:228–251.
  (let [step {:A [[1 0]] :B [[[1]]] :D [1] :W [[0] [0]] :C [[1/2 1/2]]}
        delta 1/100]
    (doseq [path [[:A 0 0] [:B 0 0 0] [:D 0] [:C 0 0]]
            error [1/100 -1/100 99/10000 -99/10000 101/10000 -101/10000]]
      (let [changed (update-in step path + error)
            checked (run-record/check-model changed delta)]
        (is (= delta (:delta checked)))
        (is (= (<= (abs error) delta) (:valid checked)))
        (is (false? (:valid (run-record/check-model changed))))))
    (doseq [[path row part] [[[:A 0] [101/100 -1/100] :QModel/dist]
                             [[:B 0 0] [-1] :QModel/dist]
                             [[:D] [-1] :QModel/dist]
                             [[:W 0] [-1] :QModel/W]
                             [[:C 0] [1 0] :QPreference]
                             [[:C 0] [101/100 -1/100] :QPreference]]]
      (is (= [{:part part}]
             (:errors (run-record/check-model (assoc-in step path row) delta)))))
    (is (:valid (run-record/check-model (assoc-in step [:A 0] [1 1/100]) delta)))))

(deftest full-run-check-uses-delta-and-ignores-certificate-lists
  ;; QCommon and QSteps, RationalCheckTrial.lean:217–234,422–425.
  (let [record (counted-one-step)
        at-bound (assoc-in record [:step 0 :C 0 0] 101/100)
        outside (assoc-in at-bound [:step 0 :C 0 0] 10101/10000)]
    (is (= :valid (:run (run-record/check-run-valid at-bound))))
    (is (contains? (run-parts outside) :QPreference))
    (is (contains? (run-parts (assoc at-bound :delta 99/10000)) :QPreference))
    (is (contains? (run-parts (assoc-in record [:step 0 :C 0 0] 0)) :QPreference))
    (doseq [listed [nil [] [{:path [:logC 0 0] :value 0} {:path [:extra] :value -1}]]]
      (is (= (trial/check-record record)
             (trial/check-record (assoc-in record [:logs 0 :certificates] listed)))))
    (doseq [bad [nil :bad 0.1 {}]]
      (let [changed (assoc-in record [:logs 0 :logC 0 0] bad)
            result (trial/check-record changed)]
        (is (= :invalid (:run result)))
        (is (some #(and (= :LogCert (:part %)) (= [:logC 0 0] (:path %)))
                  (:errors result)))))))

(deftest run-check-owns-its-transition-tables
  (let [record (:record @counts-finished)
        step (first (:step record))
        expected (trial/check-record record)]
    (reuse/with-rollouts step false
      (fn []
        (let [scope (var-get #'reuse/*rollouts*)]
          (doseq [matrix (:B step)]
            (.put (:transitions scope) matrix
                  {:rows (vec (repeat (count matrix) []))
                   :wide (boolean-array (count matrix))}))
          (is (= expected (trial/check-record record))))))))

(defn- counted-run [input cues]
  {:pre [(map? input) (vector? cues) (every? int? cues)]}
  (let [state (reduce (fn [state cue]
                        (:state (trial/step 8 state (model/received :said cue))))
                      (trial/begin input) cues)]
    (:record (trial/finish state))))

(defn- ant-board-record []
  ;; futon2a b509356, ants/board/model.edn. Alice on board 1 sees home then open.
  (let [successors [[6 0 6 0 5 5 5 5] [1 1 1 1 5 5 5 5]
                    [0 0 0 6 5 5 5 5] [0 0 0 0 0 4 4 4]]
        a (mapv (fn [i diagonal]
                  (assoc (vec (repeat 8 (if (= i 6) 4 1))) i diagonal))
                (range 8) [32 8 28 96 32 32 32 32])
        novelty (apply mapv vector
                       (mapv (fn [row]
                               (let [total (reduce + row)]
                                 (mapv #(/ (- (/ 1 %) (/ 1 total)) 2) row))) a))]
    (counted-run
     {:states (vec (range 8)) :observations (vec (range 8)) :actions (vec (range 4))
      :B (mapv (fn [action] (mapv #(assoc (vec (repeat 8 0)) % 1) action)) successors)
      :counts {:a a :c [20 49 40 50 120 10 60 10] :d (vec (repeat 8 1)) :e [1 1 1 1]}
      :novelty novelty :horizon 1 :preference-extension :repeat-last
      :rates {:eta-a 1 :eta-c 0 :eta-e 0 :omega-a 1 :omega-c 1 :omega-d 1 :omega-e 1}
      :beta-prior 1 :delta-beta 1/4096 :record-options {:n 16 :fuel 8}}
     [0 1])))

(deftest board-count-edits-cannot-spend-the-log-budget
  (let [record (ant-board-record)]
    (is (< 1 (:delta record)))
    (is (= :valid (get-in (trial/check-record record) [:counts :QCountsValid])))
    (doseq [[path part] [[[:wholeCounts :aBefore 0 0] :model_A]
                         [[:wholeCounts :aAfter 0 0] :a_after]
                         [[:wholeCounts :cAfter 0] :c_after]
                         [[:dAfter 0] :d_after] [[:eAfter 0] :e_after]]]
      (let [counts (:counts (trial/check-record (update-in record path inc)))]
        (is (= :invalid (:QCountsValid counts)) (pr-str path))
        (is (some #(= part (:part %)) (:errors counts)) (pr-str path))))))

(deftest exact-parts-refuse-small-edits
  (let [record (:record @counts-finished)
        step (first (:step record))
        other (- 1 (:action step))
        bump 1/1000000]
    (is (< bump (:delta record)))
    (doseq [[path part] [[[:step 1 :priorUnder 0 0] :chain_some]
                         [[:step 0 :belief 0 0] :bayes]
                         [[:step 0 :belief 0 0] :belief_dist]
                         [[:step 0 :posterior 0] :posterior_dist]
                         [[:step 0 :policyPrior 0] :prior_dist]
                         [[:step 0 :stateEstimate 0] :estimate]
                         [[:step 2 :stateEstimate 0] :atStop/estimate]
                         [[:smoothed 1 0] :smoothed_value]
                         [[:testValue 0] :test_value]
                         [[:step 0 :novelty 0 :value] :novelty]
                         [[:step 0 :G 0] :sum_eq]
                         [[:step 0 :point-action-masses 0] :action-masses]
                         [[:step 0 :handedFirst 0] :handed_first]
                         [[:step 0 :handedDown 0] :handed_down]
                         [[:step 0 :predictedNext 0] :predicted-next]]]
      (is (contains? (run-parts (update-in record path + bump)) part) (pr-str path)))
    (is (contains? (run-parts (assoc-in record [:step 0 :action] other)) :most))
    (is (contains? (run-parts (assoc-in record [:step 0 :action] other)) :action-choice))
    (is (contains? (run-parts (update-in record [:step 1 :FBefore 0] + bump)) :chain_F))
    (is (contains? (run-parts (assoc-in record [:step 2 :predictedNext] [0 1]))
                   :predicted-next))))

(deftest weighted-early-stop-still-checks-the-prediction
  (let [message {:xi [1/2 1/2] :K [[1/4 1] [1/4 1]] :l [0] :likelihood [1/2 1/2]}
        record (:record (finish-soft (first-stop-input 1/2) message 256))]
    (is (= :valid (:run (trial/check-record record))))
    (is (= 0 (:stop record)))
    (is (nil? (get-in record [:step 0 :handedDown])))
    (is (= [1/2 1/2] (get-in record [:step 0 :predictedNext])))
    (is (contains? (run-parts (update-in record [:step 0] dissoc :predictedNext))
                   :predicted-next))
    (is (contains? (run-parts (update-in record [:step 0 :belief 0 0] + 1/1000000))
                   :bayes))))

(defn- ant-demo-record []
  ;; futon2a b509356, v2/model.edn, seed 42, observations 0,2,3.
  (counted-run
   {:states [0 1 2 3] :observations [0 1 2 3] :actions [0 1]
    :B [[[0 1/8 7/8 0] [0 0 1 0] [0 0 1 0] [0 1 0 0]]
        [[1 0 0 0] [1 0 0 0] [0 0 0 1] [0 0 0 1]]]
    :counts {:a [[17 1 1 1] [1 17 1 1] [1 1 17 1] [1 1 1 17]]
             :c [1 1 8 24] :d [29 1 1 1] :e [1 1 1 1]}
    :horizon 2 :preference-extension :repeat-last :beta-prior 1 :delta-beta 1/4096
    :rates {:eta-a 1/2 :eta-c 1/2 :eta-e 1/2
            :omega-a 9/10 :omega-c 9/10 :omega-d 9/10 :omega-e 9/10}
    :record-options {:n 64 :fuel 8}}
   [0 2 3]))

(defn- redirect-forage! [step]
  {:pre [(map? step) (vector? (:B step)) (some? (var-get #'reuse/*rollouts*))]}
  (let [table (:transitions (var-get #'reuse/*rollouts*))]
    (.put table (first (:B step))
          (belief/sparse-rows (vec (repeat 4 [0 0 0 1])) 4))))

(deftest ant-projection-error-cannot-raise-its-own-allowance
  ;; BELIEF-CACHE-1 prepared B as a projection. The same push now uses
  ;; :transitions. Redirect the same first action to the same last state.
  (let [original @#'rollout/attach-action-values
        record (with-redefs [rollout/attach-action-values
                             (fn [step]
                               (when (zero? (:step step)) (redirect-forage! step))
                               (original step))]
                 (ant-demo-record))]
    (is (= 347871823488/466470470395 (:delta record)))
    (is (= [1562556137129/23136935331592 0 0 21574379194463/23136935331592]
           (get-in record [:step 0 :predictedNext])))
    (is (contains? (run-parts record) :predicted-next))
    (is (contains? (run-parts record) :handed_down))
    (is (= :valid (get-in (trial/check-record record) [:counts :QCountsValid])))))

(defn- plant-entry! [model step part]
  {:pre [(map? model) (map? step) (keyword? part) (some? (var-get #'reuse/*rollouts*))]}
  (let [scope (var-get #'reuse/*rollouts*)
        a (:A model)
        b (first (:B model))
        wrong (belief/sparse-rows [[0 1] [0 1]] 2)]
    (case part
      :prefix (vswap! (:prefixes scope) assoc
                      [reuse/predicted-state (first (:belief step)) [0]] [0 1]
                      [reuse/q-predicted-state (first (:belief step)) [0]] [0 1])
      :projection (.put (:projections scope) a wrong)
      :transition (.put (:transitions scope) b wrong)
      :novelty (.put (:novelty scope) a {:w (:novelty model) :dimensions [2 2] :values [5 5]}))))

(deftest checker-is-isolated-from-all-producer-tables
  (let [input (assoc counts-switching-model :novelty [[1 2] [3 4]])
        state (run-state input observations)
        clean (:record (trial/finish state))
        model (:model state)
        step (first (:step clean))
        logs (assoc (first (:logs clean)) :n (:n clean) :delta-l (:delta-l clean))
        rollout-step (assoc step :rollout logs)
        expected (trial/check-record clean)
        attach rollout/attach-rollout]
    (is (= :valid (:run expected)))
    (doseq [[kind failure] [[:prefix :LogCert] [:projection :LogCert]
                            [:transition :predicted-next] [:novelty :novelty]]]
      (testing (name kind)
        (let [bad (with-redefs [rollout/attach-rollout
                                (fn [fuel model step beta options]
                                  (when (zero? (:step step)) (plant-entry! model step kind))
                                  (attach fuel model step beta options))]
                    (:record (trial/finish state)))]
          (is (not= clean bad))
          (is (contains? (run-parts bad) failure))
          (let [damaged (trial/check-record bad)]
            (reuse/with-rollouts model false
              (fn []
                (plant-entry! model step kind)
                (is (:valid (rollout/check-handed-valid step 0)))
                (is (:valid (rollout/check-rollout-valid model rollout-step
                                                         (:beta step) (:delta clean))))
                (is (= expected (trial/check-record clean)))
                (is (= damaged (trial/check-record bad)))))))))))

(deftest checker-ignores-planted-validation
  (let [record (:record @counts-finished)
        step (first (:step record))
        invalid (assoc-in record [:step 0 :B 0 0] [0 0])
        clean (trial/check-record record)
        damaged (trial/check-record invalid)]
    (is (= :valid (:run clean)))
    (is (not= clean damaged))
    (reuse/with-rollouts step false
      (fn []
        (let [scope (var-get #'reuse/*rollouts*)]
          (.put (:validated-transitions scope) (get-in invalid [:step 0 :B 0]) true)
          (is (= damaged (trial/check-record invalid)))
          (is (= clean (trial/check-record record))))))))

(deftest measured-allowances-follow-required-probabilities
  (let [model (assoc collapse-model
                     :B [[[1/2 1/2] [0 1]]]
                     :E {:policies [[0]] :weights [1]}
                     :horizon 1 :C [[1/2 1/2] [1/2 1/2]])
        record (:record (finished model (vec (repeat 2 (model/received :nothing)))))
        verdict (trial/check-record record)
        weighted (:record (finish-soft (first-stop-input 1/2)
                                       {:xi [1/2 1/2] :K [[1/4 1] [1/4 1]]
                                        :l [0] :likelihood [1/2 1/2]} 256))]
    (is (= 8 (:refinement-steps record)))
    (is (= :checker-derived (:allowance-check verdict)))
    (is (= :record (:settings-source verdict)))
    (is (= :valid (:run verdict)))
    (is (= 2128394321685/140737488355328 (:delta-l verdict)))
    (is (= 0 (:delta-l (trial/check-record weighted))))
    (is (= :valid (:run (trial/check-record weighted))))
    (is (= :legacy-record-tolerances-only
           (:allowance-check (trial/check-record (dissoc record :refinement-steps)))))))

(deftest self-selected-controls-cannot-buy-tolerance
  (let [record (ant-demo-record)]
    (doseq [[change parts] [[{:delta 1} [:delta]]
                            [{:delta 1 :delta-l 1/5} [:delta :delta-l]]
                            [{:delta 2 :delta-l 1/4} [:delta :delta-l]]
                            [{:n 128} [:delta :delta-l]]]]
      (let [bad (merge record change)
            verdict (trial/check-record bad)]
        (is (= :invalid (:run verdict)))
        (doseq [part parts]
          (is (some #(and (= part (:part %)) (= (get bad part) (:recorded %))
                          (= (get verdict part) (:measured %)))
                    (:errors verdict))))))
    (is (= :invalid (:run (trial/check-record (assoc record :refinement-steps nil)))))
    (is (contains? (run-parts (assoc record :n 128)) :n))
    (is (= :legacy-record-tolerances-only
           (:allowance-check (trial/check-record (dissoc record :refinement-steps)))))))

(deftest log-allowances-are-computed-once-but-each-request-is-checked
  (let [requests [{:kind :kernel :value 1/3 :path [:first]}
                  {:kind :policy :value 1/2 :stored 0 :path [:second]}
                  {:kind :policy :value 1/3 :stored 0 :path [:third]}
                  {:kind :policy :value 0 :stored 0 :path [:fourth]}
                  {:kind :policy :value 1/2 :stored 0 :path [:last]}]
        calls (volatile! [])
        allowance @#'run-record/log-allowance
        check (fn []
                (vreset! calls [])
                (let [result (#'run-record/measure-logs {:n 64 :refinement-steps 8}
                                                       {:requests requests})]
                  (is (= [1/3 1/2] @calls))
                  (is (= [[:second] [:third] [:fourth] [:last]]
                         (mapv :path (:errors result))))
                  (is (= :invalid-value (get-in result [:errors 2 :reason])))
                  result))]
    (with-redefs-fn
      {#'run-record/log-allowance (fn [n fuel value]
                                  (vswap! calls conj value)
                                  (allowance n fuel value))}
      (fn [] (is (= (check) (check)))))))

(deftest false-logarithm-cannot-set-the-allowance
  (let [ln real/ln-interval
        bad (with-redefs [real/ln-interval
                          (fn [fuel value]
                            (let [interval (ln fuel value)]
                              (if (= value 1/2) (assoc interval :lo 0 :hi 0) interval)))]
              (:record (finished counts-switching-model observations)))
        verdict (trial/check-record bad)]
    (is (> (:delta bad) 2))
    (is (= :valid (:run (trial/check-record (dissoc bad :refinement-steps)))))
    (is (= :invalid (:run verdict)))
    (is (contains? (run-parts bad) :delta-l))
    (is (contains? (run-parts bad) :LogCert))
    (is (contains? (run-parts bad) :free-energy))))

(deftest independent-settings-are-compared-before-arithmetic
  (let [{:keys [record state verdict]} @counts-finished
        intended (trial/intended-settings state)
        plain (trial/check-record record)
        run (run-record/check-run-valid record)
        fields [:A :B :D :W :C :E :beta0 :policy :horizon :dHanded
                :testBound :testStatistic :aBefore :cBefore :dBefore :eBefore
                :etaA :etaC :etaE :omegaA :omegaC :omegaD :omegaE
                :n :refinement-steps :delta-beta]]
    (is (= (set fields) (set (keys intended))))
    (is (= :record (:settings-source plain)))
    (is (= :supplied (:settings-source verdict)))
    (is (= :valid (:run verdict)))
    (is (= (assoc plain :settings-source :supplied) verdict
           (trial/check-record record intended)))
    (is (= (pr-str (assoc plain :settings-source :supplied)) (pr-str verdict)))
    (is (= (assoc run :settings-source :supplied)
           (run-record/check-run-valid record intended)))
    (doseq [field fields]
      (let [wrong (assoc intended field :different)
            result (trial/check-record record wrong)]
        (is (= :invalid (:run result)) (str field))
        (is (= #{field} (set (map :field (:errors result)))) (str field))
        (is (every? #(and (= :settings-mismatch (:part %))
                          (= (get intended field) (:recorded %))
                          (= :different (:supplied %))) (:errors result)) (str field))
        (is (= result (run-record/check-run-valid record wrong)))))
    (let [missing (dissoc intended :dHanded)
          changed (assoc intended :n 128 :omegaA 1/2 :policy (vec (reverse (:policy intended))))
          bad (assoc record :delta nil)]
      (is (= [{:part :settings-mismatch :field :dHanded :t nil
               :recorded nil :supplied :missing}]
             (:errors (trial/check-record record missing))))
      (is (= [:omegaA :n :policy :policy :policy]
             (mapv :field (:errors (trial/check-record bad changed)))))
      (is (= [nil nil 0 1 2] (mapv :t (:errors (trial/check-record bad changed)))))
      (is (= (trial/check-record bad changed) (run-record/check-run-valid bad changed))))
    (is (= [1] (mapv :t (:errors (trial/check-record
                                  (assoc-in record [:step 1 :E 0 :value] 42) intended)))))))

(deftest absent-steps-still-require-all-supplied-fields
  (let [{:keys [record state]} @counts-finished
        absent (assoc record :step [nil nil nil])
        intended (trial/intended-settings state)
        fields [:A :B :D :W :C :E :beta0 :policy]
        missing (apply dissoc intended fields)]
    (doseq [check [run-record/check-run-valid trial/check-record]]
      (is (= {:run :invalid :settings-source :supplied
              :errors [{:part :settings-mismatch :field :A :t nil
                        :recorded :missing :supplied :missing}]}
             (check absent (dissoc intended :A))))
      (let [errors (:errors (check absent (dissoc missing :n)))]
        (is (= (into [:n] fields) (mapv :field errors)))
        (is (= (mapv (fn [field] {:part :settings-mismatch :field field :t nil
                                  :recorded :missing :supplied :missing}) fields)
               (subvec errors 1))))
      (let [result (check absent intended)]
        (is (= :invalid (:run result)))
        (is (= (assoc (check absent) :settings-source :supplied) result))
        (is (not-any? #(= :settings-mismatch (:part %)) (:errors result)))))))

(deftest a-valid-run-of-another-model-is-not-the-intended-run
  (let [intended (trial/intended-settings (:state @counts-finished))
        other (finished (assoc counts-switching-model :novelty [[1 2] [3 4]]) observations)
        record (:record other)]
    (is (= :valid (:run (trial/check-record record))))
    (is (= :valid (:run (trial/check-record record (trial/intended-settings (:state other))))))
    (is (= [:W :W :W] (mapv :field (:errors (trial/check-record record intended)))))))

(deftest stored-policy-logs-use-independent-allowances
  (let [record (:record @counts-finished)]
    (doseq [column [:logEvidence :logE :logPrior :logPosterior]]
      (let [bad (update-in record [:step 0 column 0] + 1)
            verdict (trial/check-record bad)]
        (is (= :invalid (:run verdict)))
        (is (some #(and (= :LogCert (:part %)) (= [column 0] (:path %))
                        (<= (:bound %) (:delta record)))
                  (:errors verdict)))))))

(deftest policy-logs-have-exactly-one-slot-per-policy
  (let [record (:record @counts-finished)]
    (doseq [column [:logEvidence :logE :logPrior :logPosterior]
            [edit size] [[#(conj % 1) 5] [pop 3]]]
      (let [bad (update-in record [:step 1 column] edit)
            verdict (trial/check-record bad)]
        (is (= :invalid (:run verdict)))
        (is (= [{:part :malformed-record :field column :t 1 :expected 4 :recorded size}]
               (:errors verdict)))
        (let [legacy (trial/check-record (dissoc bad :refinement-steps))]
          (is (= :invalid (:run legacy)))
          (is (= column (get-in legacy [:errors 0 :field]))))))))

(deftest zero-habit-does-not-read-the-log-value
  (let [mdl (assoc-in fixture/switching-model [:E :weights] [0 1 1 1])
        record (:record (finished mdl observations))
        changed (assoc-in record [:step 0 :logE 0] 17)]
    (is (= 0 (get-in record [:step 0 :E 0 :value])))
    (is (= :valid (:run (trial/check-record record))))
    (is (= :valid (:run (trial/check-record changed))))))

(deftest derived-bounds-are-separate
  (let [record (:record @counts-finished)]
    (doseq [[part path bump] [[:risk [:step 0 :risk 0 :value] 1/1000000]
                              [:ambiguity [:step 0 :ambiguity 0 :value] 1/1000000]
                              [:free-energy [:step 0 :F 0 :value] 1/1000000]
                              [:odds [:step 0 :G 0] 1/1000]]]
      (let [verdict (trial/check-record (update-in record path + bump))]
        (is (= :invalid (:run verdict)))
        (is (some #(and (= part (:part %)) (> (:measured %) (:bound %)))
                  (:errors verdict)))))))

(deftest present-steps-need-a-precision-certificate
  (let [record (:record @counts-finished)
        walk (get-in record [:step 1])
        report (get-in (trial/check-record record) [:precision-check :bracket-report 1])
        [_ hi] (:computed report)
        stale (assoc-in record [:step 1 :precision :beta-bracket] [1 1])
        verdict (trial/check-record stale)]
    (is (= :valid (:run verdict)))
    (is (= (:computed report)
           (get-in verdict [:precision-check :bracket-report 1 :computed])))
    (is (false? (get-in verdict [:precision-check :bracket-report 1 :matches])))
    (is (contains? (run-parts (assoc-in record [:step 1 :beta] (inc hi)))
                   :beta_in_bracket))
    (is (contains? (run-parts (update-in record [:step 1 :zero-excluded-cells] pop))
                   (if (= 1 (count (:zero-excluded-cells walk))) :cells_nonempty
                       :width_le_delta_beta)))
    (is (contains? (run-parts (assoc record :delta-beta 0)) :width_le_delta_beta))
    (is (contains? (run-parts (update-in record [:step 1] dissoc :up))
                   :precision_cert_present))
    (is (contains? (run-parts (update-in record [:step 0] dissoc :exact-table))
                   :precision_cert_present))
    (is (contains? (run-parts (update-in record [:step 0 :beta0] + 1/10)) :beta_eq))
    (is (contains? (run-parts (dissoc record :delta-beta)) :delta_beta_nonneg))))

(deftest malformed-matrices-have-names
  (let [record (:record @counts-finished)]
    (doseq [field [:W :A]]
      (let [bad (assoc-in record [:step 0 field 0 0] 1.0)]
        (is (= field (get-in (trial/check-record bad) [:errors 0 :field])))))
    (doseq [field [:aBefore :aAfter]]
      (let [bad (update-in record [:wholeCounts field] conj nil)]
        (is (= field (get-in (trial/check-record bad) [:counts :errors 0 :field])))))))

(deftest measured-check-prepares-each-step-matrix-once
  (let [record (:record @counts-finished)
        control (run-record/check-run-valid record)
        calls (atom [])
        prepare belief/prepare]
    (with-redefs [belief/prepare (fn [matrix width]
                                  (swap! calls conj [matrix width])
                                  (prepare matrix width))]
      (is (= control (run-record/check-run-valid record))))
    (let [step (get-in record [:step 0])
          expected (into [[(:A step) (count (first (:A step)))]]
                         (map (fn [matrix] [matrix (count matrix)]) (:B step)))]
      (is (= (frequencies (concat expected expected)) (frequencies @calls))))))

(deftest full-run-refuses-invalid-remaining-policy-moves
  (let [model (-> counts-switching-model
                  (dissoc :counts :rates)
                  (assoc-in [:E :weights] [1 0 0 0]))
        record (:record (finished model observations))]
    (is (= :valid (:run (trial/check-record record))))
    (doseq [[move field] [[4294967297 :policy] [4294967296 :policy]
                          [0N :unidentified] [1N :unidentified] [-1 :policy]]]
      (testing (pr-str move)
        (let [damaged (update record :step
                              (fn [steps] (mapv #(assoc-in % [:policy 1 1] move) steps)))
              verdict (trial/check-record damaged)]
          (is (= :invalid (:run verdict)))
          (is (some #(and (= :malformed-record (:part %)) (= field (:field %)))
                    (:errors verdict))))))))


(deftest measured-run-check-ignores-planted-producer-certificates
  (let [record (:record @counts-finished)
        args (volatile! [])
        kernel logcert/certify-log
        expected (with-redefs [logcert/certify-log
                              (fn [v options]
                                (vswap! args conj [v options])
                                (kernel v options))]
                   (run-record/check-run-valid record))
        poison {:status :refused :reason :planted-producer-entry}]
    (is (= :valid (:run expected)))
    (is (seq @args))
    (log-reuse/with-certificate-cache
     (fn []
       (let [outer @#'log-reuse/*certificate-cache*]
         (doseq [[v options] @args]
           (vswap! outer assoc (#'log-reuse/certificate-key v options) poison))
         (is (= poison (apply log-reuse/certify-log (first @args))))
         (is (= expected (run-record/check-run-valid record))))))))

(deftest chain-rejects-moves-before-indexing-b
  (let [record (:record @counts-finished)
        [left right] (:step record)
        matrices (rollout/prepare-matrices (#'run-record/step-model left) left true)
        errors #'run-record/chain-step-errors]
    (is (empty? (errors left right 0 0 matrices)))
    (doseq [move [4294967297 -1 2]]
      (let [bad (assoc-in left [:policy 0 0] move)
            both (assoc-in bad [:F 0 :value] 42)
            expected [{:part :malformed-record :field :policy :t 0 :policy 0 :move move}]]
        (with-redefs [rollout/prepared-push (fn [& _] (throw (AssertionError. "read B")))]
          (is (= expected (errors bad right 0 0 matrices)))
          (is (= expected (errors both right 0 0 matrices))))))))

(deftest minimum-stored-log-is-a-fault-at-its-own-path
  (doseq [[kind path] [[:policy [:logPosterior 2]] [:rollout [:logA 1 0]]]]
    (let [request {:kind kind :path path :t 3 :value 1 :stored Long/MIN_VALUE}
          result (#'run-record/measure-logs {:n 1 :refinement-steps 1}
                                            {:requests [request]})]
      (is (= [{:part :LogCert :path path :t 3 :n 1 :value 1
               :stored Long/MIN_VALUE :bound 0}]
             (:errors result))))))

(deftest minimum-stored-log-precedes-a-later-fault
  (let [first-request {:kind :policy :path [:logPrior 2] :t 1 :value 1 :stored Long/MIN_VALUE}
        later {:kind :rollout :path [:logA 0 1] :t 1 :value 1/2 :stored 0}
        record {:n 1 :refinement-steps 1}]
    (doseq [requests [[first-request later] [later first-request]]]
      (let [faults (:errors (#'run-record/measure-logs record {:requests requests}))]
        (is (= (mapv :path requests) (mapv :path faults)))
        (is (= (mapv :stored requests) (mapv :stored faults)))
        (is (= (mapv :value requests) (mapv :value faults)))
        (is (= [:LogCert :LogCert] (mapv :part faults)))))))

(deftest run-chain-refuses-a-terminal-edge-and-malformed-rows
  (let [record (:record @counts-finished)
        [left right terminal] (:step record)
        matrices (rollout/prepare-matrices (#'run-record/step-model left) left true)
        errors #'run-record/chain-step-errors
        expected [{:part :malformed-record :field :step :t 2}]]
    (is (= expected (errors (assoc left :step 2) right 0 0 matrices)))
    (is (= expected (errors terminal right 0 2 matrices)))
    (doseq [[policies index] [[[7] 0] [[[0 0] 7] 1] [[[] [0 0]] 1] [[[0 0] []] 1]]]
      (let [bad (assoc left :policy policies)
            error {:part :malformed-record :field :policy :t 0 :policy index}]
        (is (= [error] (errors bad right 0 0 matrices)))
        (is (= error (first (:errors (run-record/check-run-valid
                                     (assoc-in record [:step 0] bad))))))))))

(deftest minimum-far-witness-shifts-name-the-far-check
  (let [record (:record @counts-finished)]
    (doseq [field [:s-post :s-prior]]
      (testing (name field)
        (let [damaged (assoc-in record [:step 1 :far-witness field] Long/MIN_VALUE)
              verdict (trial/check-record damaged)]
          (is (= :invalid (:run verdict)))
          (is (= [{:part :far_clear :step 1}] (:errors verdict))))))))

(deftest measured-check-names-a-wrong-step-before-reading-it
  (let [record (:record @counts-finished)
        last-index (dec' (count (:step record)))]
    (doseq [[index position] [[0 2] [0 -1] [0 4294967297] [0 nil] [0 1/2]
                              [last-index 0]]]
      (let [damaged (assoc-in record [:step index :step] position)
            verdict (trial/check-record damaged)]
        (is (= :invalid (:run verdict)))
        (is (= [{:part :malformed-record :field :step :t index :recorded position}]
               (:errors verdict)))
        (is (= :valid (get-in verdict [:counts :QCountsValid])))))
    (let [bad-index (assoc-in record [:step 0 :step] 2)]
      (doseq [field [:A :W :policy]]
        (let [damaged (assoc-in bad-index [:step 0 field] 7)]
          (is (= [{:part :malformed-record :field field :t 0}]
                 (:errors (trial/check-record damaged)))))))))

(deftest fixed-smoothing-accepts-a-lookup-matrix
  (let [previous {:step 0 :policy [[0]] :belief [[1]] :B [{0 [1]}]}
        step {:step 1 :policy [[0]] :D [1] :posterior [1] :priorUnder [[1]] :belief [[1]]}]
    (is (= 0 (run-record/stopping-statistic :first-state-uncertainty step [previous])))))

(deftest fixed-smoothing-skips-zero-prior-without-reading-b
  (let [previous {:step 0 :policy [[0]] :belief [[1]] :B [nil]}
        step {:step 1 :policy [[0]] :D [1] :posterior [1] :priorUnder [[0]] :belief [[1]]}]
    (is (= {:status :refused :reason :missing-smoothed-policy :t 1 :policy 0}
           (run-record/stopping-statistic :first-state-uncertainty step [previous])))))

(deftest fixed-smoothing-keeps-terminal-double-diagnostics
  (let [record (dissoc (:record @counts-finished) :refinement-steps)
        changed (update-in record [:step (:stop record) :belief 0] #(mapv double %))
        errors [{:part :bayes :policy 0 :state 0 :residual 0.0}
                {:part :bayes :policy 0 :state 1 :residual 0.0}
                {:part :atStop/estimate}
                {:part :smoothed_value :t 0}
                {:part :smoothed_value :t 1}]]
    (is (= errors (:errors (run-record/check-run-valid changed))))
    (is (= errors (:errors (trial/check-record changed))))))

(deftest saved-fin-tables-have-exact-sizes
  (let [record (counted-two-states)
        check run-record/check-run-valid
        paths [[:rcv] [:logs] [:smoothed] [:testValue] [:smoothed 0]
               [:rcv 0 :l]
               [:step 0 :A] [:step 0 :A 1]
               [:step 0 :B 0] [:step 0 :B 0 0]
               [:step 0 :W] [:step 0 :W 0] [:step 0 :C] [:step 0 :C 0]
               [:step 0 :E] [:step 0 :FBefore] [:step 0 :logEvidence]
               [:step 0 :priorUnder] [:step 0 :priorUnder 0] [:step 0 :belief] [:step 0 :belief 0]
               [:step 0 :F] [:step 0 :risk] [:step 0 :ambiguity] [:step 0 :novelty]
               [:step 0 :G] [:step 0 :posterior] [:step 0 :policyPrior]
               [:step 0 :logE] [:step 0 :logPosterior] [:step 0 :logPrior]
               [:step 0 :stateEstimate]
               [:logs 0 :logA] [:logs 0 :logA 0]
               [:logs 0 :logC] [:logs 0 :logC 0]
               [:logs 0 :logPred] [:logs 0 :logPred 0] [:logs 0 :logPred 0 0]]]
    (is (= :valid (:run (check record))))
    (doseq [path paths
            :let [row (get-in record path)
                  key (last (filter keyword? path))]
            new-row (if (seq row) [(pop row) (conj row (peek row))]
                        [(conj row 0)])]
      (let [bad (check (assoc-in record path new-row))
            error (first (:errors bad))]
        (is (= :invalid (:run bad)) (pr-str [path error]))
        (is (= key (:field error)) (pr-str [path error]))
        (is (= (count row) (:expected error)) (pr-str [path error]))
        (is (= (count new-row) (:recorded error)) (pr-str [path error])))))
  (let [record (counted-one-step)
        extra (assoc-in record [:step 0 :posterior] [1 0])]
    (is (= :valid (:run (run-record/check-run-valid record))))
    (is (= {:part :malformed-record :field :posterior :path [:posterior]
            :expected 1 :recorded 2 :t 0}
           (first (:errors (run-record/check-run-valid extra)))))
    (is (= :dHanded (:field (first (:errors (run-record/check-run-valid
                                             (assoc record :dHanded [1 0])))))))))


(deftest saved-count-tables-name-both-width-directions
  (let [record (:record @counts-finished)
        fields [[:wholeCounts :aBefore] [:wholeCounts :aBefore 0]
                [:wholeCounts :cBefore] [:dBefore] [:eBefore]
                [:wholeCounts :aAfter] [:wholeCounts :aAfter 0]
                [:wholeCounts :cAfter] [:dAfter] [:eAfter]]]
    (doseq [path fields edit [pop #(conj % (peek %))]
            :let [old (get-in record path)
                  changed (edit old)
                  result (run-record/check-counts-valid (assoc-in record path changed))
                  error (first (:errors result))]]
      (is (= :invalid (:QCountsValid result)))
      (is (= [(last (filter keyword? path)) (count old) (count changed)]
             ((juxt :field :expected :recorded) error)) (pr-str [path error])))))

(deftest intended-model-fixes-the-saved-axes
  (let [{:keys [record state]} @counts-finished
        intended (trial/intended-settings state)
        malformed (update record :step conj nil)
        first-error (fn [value] (first (:errors (run-record/check-run-valid value intended))))]
    (is (= [:step 3 4] ((juxt :field :expected :recorded) (first-error malformed))))
    (is (= [:policy 4 3] ((juxt :field :expected :recorded)
                          (first-error (update-in record [:step 0 :policy] pop)))))
    (is (= [:B 2 3] ((juxt :field :expected :recorded)
                     (first-error (update-in record [:step 0 :B] #(conj % (peek %)))))))))

(deftest saved-counts-require-readable-step-zero
  (let [record (:record @counts-finished)]
    (doseq [[path malformed field expected] [[[:step 0] nil :step :map]
                                             [[:step 0 :D] nil :D :vector]
                                             [[:step 0 :policy] (list [0 0]) :policy :vector]]
            count-path [nil [:eAfter] [:dBefore] [:wholeCounts :cBefore] [:eBefore]]]
      (let [bad-step (assoc-in record path malformed)
            changed (if count-path (update-in bad-step count-path conj 1) bad-step)
            error {:part :malformed-record :reason :count-dimensions
                   :field field :path [field] :t 0 :expected expected}
            label (pr-str [path count-path])
            counts (run-record/check-counts-valid changed)
            learn (run-record/check-learn changed)
            verdict (trial/check-record changed)]
        (is (= :invalid (:QCountsValid counts)) label)
        (is (= [error] (:errors counts)) label)
        (is (= :invalid (:QLearn learn)) label)
        (is (= [error] (:errors learn)) label)
        (is (= [error] (get-in verdict [:counts :errors])) label)
        (is (not-any? #(contains? verdict %) [:reads-as :soundness]) label)))))
