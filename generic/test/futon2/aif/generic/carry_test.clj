(ns futon2.aif.generic.carry-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.carry :as carry]
            [futon2.aif.generic.run-record-test :as fixture]
            [futon2.aif.generic.run-record :as run-record]
            [futon2.aif.generic.trial :as trial]))

(def ^:private input
  (-> fixture/counts-switching-model
      (dissoc :A :C :D :E)
      (assoc :epoch :fixture/one
             :stop-test {:statistic :estimate-uncertainty :bound -1})))

(defn- run [begin-input]
  (trial/finish
   (reduce (fn [state observation] (:state (trial/step 8 state observation)))
           (trial/begin begin-input)
           fixture/observations)))

(def ^:private finished (delay (run input)))

(defn- next-settings []
  (assoc (select-keys input [:states :observations :actions :horizon :epoch :rates :stop-test])
         :policy-order (get-in @finished [:state :policies])))

(deftest transfers-raw-learned-counts-into-the-next-valid-trial
  (let [{:keys [record verdict]} @finished
        after [(get-in record [:wholeCounts :aAfter]) (get-in record [:wholeCounts :cAfter])
               (:dAfter record) (:eAfter record)]
        before [(get-in record [:wholeCounts :aBefore]) (get-in record [:wholeCounts :cBefore])
                (:dBefore record) (:eBefore record)]
        result (carry/successor-input @finished (next-settings))
        successor (:input result)
        [a c d e] after]
    (is (= :valid (:run verdict) (get-in verdict [:counts :QCountsValid])))
    (is (every? pos? (map (:rates input) [:eta-a :eta-c :eta-e])))
    (is (every? #(< 0 % 1) (map (:rates input) [:omega-a :omega-c :omega-d :omega-e])))
    (is (= [true true true true] (mapv not= before after)))
    (is (= :ok (:status result)))
    (is (= {:a a :c c :d d :e e} (:counts successor)))
    (is (= (:B input) (:B successor)))
    (is (= :fixed-reduction (:carry/b successor)))
    (let [retained [:beta-prior :delta-beta :record-options :stop-test :rates :epoch]]
      (is (= (select-keys input retained) (select-keys successor retained))))
    (when successor
      (let [{next-record :record next-verdict :verdict} (run successor)]
        (is (= :valid (:run next-verdict) (get-in next-verdict [:counts :QCountsValid])))
        (is (= after [(get-in next-record [:wholeCounts :aBefore])
                      (get-in next-record [:wholeCounts :cBefore])
                      (:dBefore next-record) (:eBefore next-record)]))))))

(deftest refuses-a-count-reseed
  (is (= {:status :refused :reason :count-override :field :counts}
         (carry/successor-input @finished (assoc (next-settings) :counts (:counts input))))))

(deftest refuses-model-overrides-even-when-nil
  (doseq [field [:A :C :D :E]]
    (is (= {:status :refused :reason :count-override :field field}
           (carry/successor-input @finished (assoc (next-settings) field nil))))))

(deftest refuses-a-changed-rate
  (doseq [[field value] (:rates input)]
    (is (= {:status :refused :reason :rate-mismatch :field field}
           (carry/successor-input @finished (assoc-in (next-settings) [:rates field] (/ value 2)))))))

(deftest refuses-a-changed-stop-bound
  (is (= {:status :refused :reason :bound-mismatch :field :testBound}
         (carry/successor-input @finished (assoc-in (next-settings) [:stop-test :bound] 0)))))

(deftest refuses-switching-stop-rules-at-the-same-bound
  (is (= {:status :refused :reason :stopping-rule-mismatch :field :stop-test}
         (carry/successor-input @finished (assoc (next-settings) :stop-test nil)))))

(deftest refuses-changed-label-order
  (doseq [field [:states :observations :actions :policy-order]]
    (is (= {:status :refused :reason :layout-mismatch :field field}
           (carry/successor-input @finished (update (next-settings) field (comp vec reverse)))))))

(deftest refuses-changed-horizon-or-epoch
  (doseq [[field value] [[:horizon 3] [:epoch :fixture/two]]]
    (is (= {:status :refused :reason :layout-mismatch :field field}
           (carry/successor-input @finished (assoc (next-settings) field value))))))

(deftest refuses-both-kinds-of-invalid-verdict
  (doseq [[path field] [[[:verdict :run] :run]
                        [[:verdict :counts :QCountsValid] :QCountsValid]]]
    (is (= {:status :refused :reason :invalid-verdict :field field}
           (carry/successor-input (assoc-in @finished path :invalid) (next-settings))))))

(deftest refuses-a-partial-step-record
  (let [step (trial/step 8 (trial/begin input) (first fixture/observations))]
    (is (= {:status :refused :reason :not-finish-result :field :record}
           (carry/successor-input (get-in step [:state :record]) (next-settings))))))

(deftest refuses-an-actual-direct-model-finish
  (let [finished-direct (run (dissoc fixture/counts-switching-model :counts :rates))]
    (is (= :valid (get-in finished-direct [:verdict :run])))
    (is (= {:status :refused :reason :not-counted :field :wholeCounts}
           (carry/successor-input finished-direct (next-settings))))))

(deftest refuses-a-replaced-record-under-the-old-verdict
  (is (= {:status :refused :reason :not-finish-result :field :record}
         (carry/successor-input (update-in @finished [:record :dAfter 0] inc)
                                (next-settings)))))

(deftest an-upper-level-handed-d-replaces-the-prior-not-the-carried-counts
  (let [{:keys [record]} @finished
        handed [1/4 3/4]
        result (carry/successor-input @finished (assoc (next-settings) :handed-D handed))
        {next-record :record next-verdict :verdict} (run (:input result))]
    (is (= :ok (:status result)))
    (is (nil? (:handed-D (:input (carry/successor-input @finished (next-settings))))))
    (is (= :valid (:run next-verdict) (get-in next-verdict [:counts :QCountsValid])))
    (is (= handed (:dHanded next-record)))
    (is (seq (remove nil? (:step next-record))))
    (is (every? #(= handed (:D %)) (remove nil? (:step next-record))))
    (is (= (:dAfter record) (:dBefore next-record)))))

(deftest an-invalid-handed-d-is-refused-by-begin
  (let [result (carry/successor-input @finished (assoc (next-settings) :handed-D [1/2 1/3]))]
    (is (= :invalid-handed-d (:reason (trial/begin (:input result)))))))

;; Same counted switching model and budgets, with a declared t=0 crossing
;; to bound the exact-arithmetic cost of the tests. Growth is measured separately
;; using all three receipts and the CR-1 stopping config.
(defn- run-chain-fixture [begin-input]
  (let [step (trial/step 8 (trial/begin begin-input) (first fixture/observations))]
    (assert (= :stopped-by-test (get-in step [:state :phase])) step)
    (trial/finish (:state step))))

(defn- carried-input
  ([finished] (carried-input finished nil))
  ([finished extra]
   (let [state (:state finished)
         settings (merge (select-keys (:model state) [:states :observations :actions :horizon :policy-order :epoch])
                         {:rates (:rates-source state) :stop-test (:stop-test state)})
         made (carry/successor-input finished (merge settings extra))]
     (assert (= :ok (:status made)) made)
     (:input made))))

(def ^:private chain-finished
  (delay (vec (take 3 (iterate (comp run-chain-fixture carried-input)
                               (run-chain-fixture (assoc-in input [:stop-test :bound] 1)))))))

(defn- chain-entries [] (mapv carry/chain-entry @chain-finished))

(deftest each-carry-entry-is-checked
  (let [entries (chain-entries)
        original run-record/check-model
        seen (volatile! [])]
    (with-redefs [run-record/check-model
                  (fn [step delta]
                    (vswap! seen conj step)
                    (original step delta))]
      (is (= {:status :ok :seams 2} (carry/check-chain entries))))
    (is (= 3 (count (distinct @seen))))))

(defn- extend-first [f]
  (let [finished (first @chain-finished)]
    (carry/chain-entry (run-chain-fixture (f (carried-input finished))))))

(defn- refusal-at [seam kind part]
  {:status :refused :seam seam :kind kind :part part})

(deftest checks-three-actual-trials
  (is (= {:status :ok :seams 2} (carry/check-chain (chain-entries))))
  (is (= {:status :ok :seams 0} (carry/check-chain (subvec (chain-entries) 0 1))))
  (is (= (refusal-at nil :record :chain) (carry/check-chain []))))

(deftest checks-raw-d-carry-with-a-new-handed-prior
  (let [first-trial (first @chain-finished)
        handed [3/4 1/4]
        next-trial (run-chain-fixture (carried-input first-trial {:handed-D handed}))]
    (is (= handed (get-in next-trial [:record :dHanded])))
    (is (= (get-in first-trial [:record :dAfter]) (get-in next-trial [:record :dBefore])))
    (is (= {:status :ok :seams 1} (carry/check-chain (mapv carry/chain-entry [first-trial next-trial]))))))

(deftest changed-count-with-a-valid-adapter-is-refused-on-the-second-seam
  (let [entries (chain-entries)]
    (doseq [[part path] [[:a [:wholeCounts :aBefore 0 0]] [:c [:wholeCounts :cBefore 0]]
                         [:d [:dBefore 0]] [:e [:eBefore 0]]]]
      (let [planted (update-in entries (into [2 :record] path) inc)]
        (is (= (get-in entries [2 :adapter]) (get-in planted [2 :adapter])))
        (is (= (refusal-at 1 :qcarries part) (carry/check-chain planted)))))))

(deftest changed-rates-and-bound-are-exact-seam-errors
  (let [entries (subvec (chain-entries) 0 2)]
    (doseq [part [:etaA :etaC :etaE :omegaA :omegaC :omegaD :omegaE :testBound]]
      (is (= (refusal-at 0 :qcarries part)
             (carry/check-chain (update-in entries [1 :record part] / 2)))))))

(deftest label-only-permutation-is-invisible-in-records-but-not-adapters
  (let [entries (subvec (chain-entries) 0 2)
        relabeled (extend-first #(update % :states (comp vec reverse)))]
    (is (= (:record (second entries)) (:record relabeled)))
    (is (= (refusal-at 0 :adapter :states) (carry/check-chain (assoc entries 1 relabeled))))))

(deftest reseeded-successor-is-individually-valid-but-does-not-carry
  (let [entries (subvec (chain-entries) 0 2)
        first-trial (first @chain-finished)
        reseeded (run-chain-fixture (assoc (carried-input first-trial) :counts (:counts input)))]
    (is (= :valid (get-in reseeded [:verdict :run]) (get-in reseeded [:verdict :counts :QCountsValid])))
    (is (= (refusal-at 0 :qcarries :a)
           (carry/check-chain (assoc entries 1 (carry/chain-entry reseeded)))))))

(deftest whole-counts-are-required-on-either-side
  (let [entries (subvec (chain-entries) 0 2)]
    (doseq [side [0 1]]
      (is (= (refusal-at 0 :qcarries :wholeCounts)
             (carry/check-chain (update-in entries [side :record] dissoc :wholeCounts)))))))

(deftest stored-verdict-is-not-trusted
  (let [entries (subvec (chain-entries) 0 2)
        planted (-> entries
                    (assoc-in [1 :record :verdict] (:verdict (second @chain-finished)))
                    (assoc-in [1 :record :delta] -1))]
    (is (= :valid (get-in planted [1 :record :verdict :run])))
    (is (= (assoc (refusal-at 0 :record :run) :record-index 1)
           (carry/check-chain planted)))))

(deftest counts-validity-is-rechecked-even-with-an-unbroken-seam
  (let [entries (subvec (chain-entries) 0 2)]
    (is (= (assoc (refusal-at 0 :record :QCountsValid) :record-index 1)
           (carry/check-chain (update-in entries [1 :record :dAfter 0] + 100))))))

(deftest float-leaves-are-not-admitted
  (let [entries (subvec (chain-entries) 0 2)]
    (is (= (assoc (refusal-at 0 :record :inexact) :record-index 1)
           (carry/check-chain (update-in entries [1 :record :eBefore 0] double))))))

(deftest fixed-b-needs-both-the-declaration-and-the-recorded-tables
  (let [entries (subvec (chain-entries) 0 2)]
    (is (= (refusal-at 0 :adapter :B)
           (carry/check-chain (assoc-in entries [1 :adapter :carry/b] nil))))
    (is (= (refusal-at 0 :adapter :B)
           (carry/check-chain (assoc-in entries [1 :record :step 0 :B 0 0 0] 0))))))

(deftest adapter-snapshot-fields-are-required
  (let [entries (subvec (chain-entries) 0 2)]
    (doseq [[path k part] [[[1] :adapter :adapter] [[0 :adapter] :stop-test :stop-test]]]
      (is (= (assoc (refusal-at 0 :adapter part) :reason :absent :record-index (first path))
             (carry/check-chain (update-in entries path dissoc k)))))
    (is (= (refusal-at 0 :adapter :stop-test)
           (carry/check-chain (assoc-in entries [1 :adapter :stop-test] nil))))
    (is (= (assoc (refusal-at 0 :adapter :policy-order) :record-index 1)
           (carry/check-chain (update-in entries [1 :adapter :policy-order] (comp vec reverse)))))))

(deftest size-is-read-from-the-record-not-the-adapter
  (let [entries (subvec (chain-entries) 0 2)
        shorter (extend-first #(-> % (assoc :horizon 1) (update-in [:counts :e] subvec 0 2)))]
    (is (= (refusal-at 0 :size :nP)
           (carry/check-chain (assoc-in entries [1 :record] (:record shorter)))))))

(deftest snapshot-distinguishes-disabled-from-explicit-negative-bound
  (let [explicit (carry/chain-entry @finished)
        disabled (carry/chain-entry (run (dissoc input :stop-test)))]
    (is (= (select-keys (:record explicit) [:testStatistic :testBound])
           (select-keys (:record disabled) [:testStatistic :testBound])))
    (is (= (:stop-test input) (get-in explicit [:adapter :stop-test])))
    (is (contains? (:adapter disabled) :stop-test))
    (is (nil? (get-in disabled [:adapter :stop-test])))))

(def ^:private grid-exponent 3)

(defn- rounded-settings [p] {:carry {:mode :rounded :grid-exponent p}})

(defn- check-rounded [p entries]
  ;; Keep the red commit executable before the new public checker exists.
  (if-let [checker (ns-resolve 'futon2.aif.generic.carry 'check-chain-rounded)]
    (checker p entries)
    {:status :checker-not-implemented}))

(defn- rounded-input [finished p]
  (carried-input finished (rounded-settings p)))

(def ^:private rounded-finished
  (delay (vec (take 3 (iterate #(run-chain-fixture (rounded-input % grid-exponent))
                               (first @chain-finished))))))

(defn- rounded-entries [] (mapv carry/chain-entry @rounded-finished))

(deftest declared-carry-mode-is-validated
  (is (= (carry/successor-input @finished (next-settings))
         (carry/successor-input @finished (assoc (next-settings) :carry {:mode :exact}))))
  (doseq [carry-mode [nil :rounded {} {:mode :other} {:mode :rounded}
                      {:mode :rounded :grid-exponent -1} {:mode :rounded :grid-exponent 3N}
                      {:mode :rounded :grid-exponent 3/2} {:mode :rounded :grid-exponent 3.0}
                      {:mode :exact :grid-exponent 3}]]
    (is (= {:status :refused :reason :invalid-settings :field :carry}
           (carry/successor-input @finished (assoc (next-settings) :carry carry-mode)))
        (pr-str carry-mode)))
  (doseq [p [nil -1 3N 3/2 3.0]]
    (is (= (refusal-at nil :settings :grid-exponent) (check-rounded p [])) (pr-str p))))

(deftest rounded-chain-is-valid-but-not-exact
  (let [first-trial (first @chain-finished)
        original (:record first-trial)
        result (carry/successor-input first-trial
                                      (-> (next-settings)
                                          (assoc :stop-test (get-in first-trial [:state :stop-test]))
                                          (merge (rounded-settings grid-exponent))))
        {successor :input} result]
    (is (= :ok (:status result)))
    (is (= 171/20 (get-in original [:wholeCounts :aAfter 0 0])))
    (is (= [[69/8 1] [1 65/8]] (get-in successor [:counts :a])))
    (is (= [11/4 7/8] (get-in successor [:counts :c])))
    (is (= [7/4 7/8] (get-in successor [:counts :d])))
    (is (= [7/8 3/4 3/4 3/4] (get-in successor [:counts :e])))
    (is (= (:rates input) (:rates successor)))
    (is (= {:statistic :estimate-uncertainty :bound 1} (:stop-test successor)))
    (when successor
      (let [entries (rounded-entries)]
        (is (= {:status :ok :seams 2} (check-rounded grid-exponent entries)))
        (is (= {:status :ok :seams 0} (check-rounded grid-exponent (subvec entries 0 1))))
        (is (= (refusal-at 0 :qcarries :a) (carry/check-chain entries)) "exact seam 0")))))

(deftest rounded-checker-distinguishes-seam-plants
  (is (= (refusal-at 0 :qcarries :a) (check-rounded grid-exponent (chain-entries)))
      "seam 0: exact successor has an off-grid predecessor after count")
  (let [first-trial (first @chain-finished)
        settings (assoc (next-settings) :stop-test (get-in first-trial [:state :stop-test]))]
    (when (= :ok (:status (carry/successor-input first-trial (merge settings (rounded-settings grid-exponent)))))
      (let [entries (rounded-entries)
            a00 [:wholeCounts :aBefore 0 0]]
        (is (= (refusal-at 1 :qcarries :a)
               (check-rounded grid-exponent (update-in entries (into [2 :record] a00) + 1/32)))
            "seam 1: move one before entry off-grid")
        (is (= (refusal-at 0 :qcarries :d)
               (check-rounded grid-exponent (assoc-in entries [1 :record :dBefore 0] 0)))
            "seam 0: replace a positive d with zero")
        (is (= (refusal-at 0 :qcarries :a) (check-rounded (dec grid-exponent) entries)) "seam 0: p-1")
        (is (= (refusal-at 0 :qcarries :a) (check-rounded (inc grid-exponent) entries)) "seam 0: p+1")
        (is (= (refusal-at 0 :qcarries :a)
               (check-rounded grid-exponent (assoc-in entries (into [1 :record] a00) 17/2)))
            "seam 0: nearest rounds 171/20 to 17/2 rather than 69/8")
        (doseq [part [:etaA :etaC :etaE :omegaA :omegaC :omegaD :omegaE :testBound]]
          (is (= (refusal-at 1 :qcarries part)
                 (check-rounded grid-exponent (update-in entries [2 :record part] + 1/8)))
              (str "seam 1: exact " part)))
        (is (= (assoc (refusal-at 0 :record :run) :record-index 1)
               (check-rounded grid-exponent (-> entries
                                                (assoc-in [1 :record :verdict] {:run :valid})
                                                (assoc-in [1 :record :delta] -1))))
            "seam 0: rerun local run validity, ignoring stored verdict")
        (is (= (assoc (refusal-at 0 :record :QCountsValid) :record-index 1)
               (check-rounded grid-exponent (update-in entries [1 :record :dAfter 0] + 100)))
            "seam 0: rerun local count validity")))))

(defn- print-dup-form [x] (binding [*print-dup* true] (pr-str x)))

(deftest grid-keeps-zero-and-canonical-count-representations
  (let [source (run-chain-fixture (-> input (assoc-in [:stop-test :bound] 1)
                                      (assoc-in [:counts :e] [0 10000000000000000000N
                                                              10000000000000000000N 10000000000000000000N])
                                      (assoc-in [:rates :eta-e] 0)
                                      (assoc-in [:rates :omega-e] 1)))
        state (:state source)
        settings (merge (next-settings) (rounded-settings grid-exponent)
                        {:rates (:rates-source state) :stop-test (:stop-test state)
                         :handed-D [3/5 2/5]})
        {successor :input status :status} (carry/successor-input source settings)]
    (is (= :ok status))
    (is (= [3/5 2/5] (:handed-D successor)))
    (is (zero? (get-in source [:record :eAfter 0])))
    (is (= (print-dup-form [69/8 1 10000000000000000000N])
           (print-dup-form [(get-in successor [:counts :a 0 0])
                            (get-in successor [:counts :a 0 1])
                            (get-in successor [:counts :e 1])])))
    (is (= 0 (get-in successor [:counts :e 0])))
    (when successor
      (let [next (run-chain-fixture successor)
            entries (mapv carry/chain-entry [source next])]
        (is (= (print-dup-form (get-in successor [:counts :e]))
               (print-dup-form (get-in next [:record :eBefore]))))
        (is (= [3/5 2/5] (get-in next [:record :dHanded])))
        (is (= {:status :ok :seams 1} (check-rounded grid-exponent entries)))
        (is (= (refusal-at 0 :qcarries :e)
               (check-rounded grid-exponent (assoc-in entries [1 :record :eBefore 0] 1/8)))
            "seam 0: a zero habit must not acquire support")))))

(deftest grid-exponent-zero-is-an-integer-grid
  (let [first-trial (first @chain-finished)
        {successor :input} (carry/successor-input
                            first-trial (merge (next-settings) (rounded-settings 0)
                                               {:stop-test (get-in first-trial [:state :stop-test])}))]
    (is (= [[9 1] [1 9]] (get-in successor [:counts :a])))
    (when successor
      (is (= {:status :ok :seams 1}
             (check-rounded 0 (mapv carry/chain-entry [first-trial (run-chain-fixture successor)])))))))

(deftest rounded-seam-is-exact-when-all-after-counts-are-on-grid
  ;; `QTrialRecord.roundUp_of_grid` and `QCarriesRounded.e_zero`,
  ;; DarkTower/AIF/RationalCarryRounded.lean, mathlib4 darktower b4d475130f.
  (let [p 3
        predecessor (run-chain-fixture
                     (-> input
                         (assoc-in [:stop-test :bound] 1)
                         (assoc-in [:counts :a] [[3 1] [1 3]])
                         (assoc-in [:counts :e] [0 2 1 1])
                         (assoc :rates {:eta-a 1/2 :eta-c 1/2 :eta-e 0
                                        :omega-a 1/2 :omega-c 1/2 :omega-d 1/2 :omega-e 1/2})))
        after (:record predecessor)
        successor-input (rounded-input predecessor p)
        input-counts (mapv (:counts successor-input) [:a :c :d :e])
        successor (run-chain-fixture successor-input)
        before (:record successor)
        entries (mapv carry/chain-entry [predecessor successor])
        after-counts [(get-in after [:wholeCounts :aAfter]) (get-in after [:wholeCounts :cAfter])
                      (:dAfter after) (:eAfter after)]
        before-counts [(get-in before [:wholeCounts :aBefore]) (get-in before [:wholeCounts :cBefore])
                       (:dBefore before) (:eBefore before)]]
    ;; A and D include noninteger dyadics; this is not just an integer passthrough.
    (is (= [[[15/8 1/2] [5/8 3/2]] [2 1/2] [5/4 3/4] [0 1 1/2 1/2]] after-counts))
    (is (every? #(integer? (* (bit-shift-left 1 p) %)) (flatten after-counts)))
    (is (= after-counts input-counts before-counts))
    (is (= (print-dup-form after-counts) (print-dup-form input-counts) (print-dup-form before-counts)))
    (is (= [0 0] [(first (:eAfter after)) (first (:eBefore before))]))
    (is (= {:status :ok :seams 1} (carry/check-chain-rounded p entries)))
    (is (= {:status :ok :seams 1} (carry/check-chain entries)))))

(def learned-input
  {:states [:left :right] :observations [:zero :one] :actions [:step]
   :horizon 2 :beta-prior 1 :delta-beta 1/8
   :record-options {:n 64 :fuel 8}
   :counts {:a [[3 1] [1 3]] :b [[[3 1] [1 3]]] :c [1 1] :d [1 1] :e [1]}
   :rates {:eta-a 0 :eta-c 0 :eta-e 0 :omega-a 1 :omega-c 1 :omega-d 1 :omega-e 1
           :eta-b 1/2 :omega-b 1/2}})

(defn run-learned [input readings]
  (loop [state (trial/begin input) readings readings]
    (if (or (not= :active (:phase state)) (empty? readings))
      (trial/finish state)
      (let [step (trial/step 8 state (first readings))]
        (if (:state step)
          (recur (:state step) (rest readings))
          step)))))

(def zeros (vec (repeat 3 {:kind :said :value 0})))

(defn learned-settings [finished input]
  (assoc (select-keys input [:states :observations :actions :horizon :rates])
         :policy-order (get-in finished [:state :policies])
         :epoch nil :stop-test (:stop-test input)))

(defn assert-checked-learning [finished]
  (is (= :valid (get-in finished [:verdict :run])))
  (is (= :valid (get-in finished [:verdict :counts :QCountsValid])))
  (is (= {:valid true :errors []} (:transition-verdict finished)))
  (is (:valid (trial/check-with-transitions (:record finished) (:transitions finished))))
  (is (not (contains? (:record finished) :transitions))))

(deftest learned-transitions-are-checked-at-each-stop
  (doseq [[stop bound expected]
          [[0 1/4 [[[3/2 1/2] [1/2 3/2]]]]
           [1 1/5 [[[133/72 41/72] [41/72 109/72]]]]
           [2 -1 [[[888/392 239/392] [239/392 594/392]]]]]]
    (let [input (assoc learned-input :stop-test {:statistic :estimate-uncertainty :bound bound})
          finished (run-learned input zeros)]
      (assert-checked-learning finished)
      (is (= stop (get-in finished [:record :stop])))
      (is (= expected (get-in finished [:transitions :bAfter])))
      (is (= {:valid false :errors [{:part :transition-table}]}
             (:transition-verdict (trial/check-with-transitions (:record finished) nil)))))))

(deftest transition-opt-in-is-all-or-none
  (let [input learned-input
        start (trial/begin input)]
    (is (= :ok (:status start)))
    (is (= [[[3/4 1/4] [1/4 3/4]]] (get-in start [:model :B])))
    (is (= :ok (:status (trial/begin (assoc input :B (get-in start [:model :B]))))))
    (is (= :ok (:status (trial/begin (:model start)))))
    (is (= :QTransitions/group-required
           (:reason (trial/begin (dissoc (:model start) :rates-source)))))
    (doseq [bad [(update input :rates dissoc :eta-b)
                 (update input :rates dissoc :omega-b)
                 (update input :counts dissoc :b)
                 (dissoc input :counts)]]
      (is (= :QTransitions/group-required (:reason (trial/begin bad)))))
    (let [answer (trial/begin (assoc-in input [:counts :b 0 1 1] 0))]
      (is (= :QTransitions/b_pos (:reason answer)))
      (is (= {:part :bBefore_pos :move 0 :source 1 :successor 1} (:detail answer))))
    (is (= :QTransitions/model_B (:reason (trial/begin (assoc input :B [[[1 0] [0 1]]])))))
    (is (= :QTransitions/rates (:reason (trial/begin (assoc-in input [:rates :omega-b] 0)))))))

(deftest learned-transition-seams-rebuild-b
  (let [first (run-learned learned-input zeros)
        settings (learned-settings first learned-input)
        entry (carry/chain-entry first)
        raw (carry/successor-input first settings)
        grid (carry/successor-input first (assoc settings :carry {:mode :rounded :grid-exponent 8}))]
    (assert-checked-learning first)
    (is (= :ok (:status raw) (:status grid)))
    (is (= :learned (get-in raw [:input :carry/b]) (get-in grid [:input :carry/b])))
    (is (not (contains? (:input raw) :B)))
    (is (= (get-in first [:transitions :bAfter]) (get-in raw [:input :counts :b])))
    (is (= [[[145/64 157/256] [157/256 97/64]]] (get-in grid [:input :counts :b])))
    (let [exact (run-learned (:input raw) zeros)
          rounded (run-learned (:input grid) zeros)
          x (carry/chain-entry exact)
          y (carry/chain-entry rounded)]
      (assert-checked-learning exact)
      (assert-checked-learning rounded)
      (is (= [[[888/1127 239/1127] [239/833 594/833]]] (get-in exact [:record :step 0 :B])))
      (is (= [[[580/737 157/737] [157/545 388/545]]] (get-in rounded [:record :step 0 :B])))
      (is (= {:status :ok :seams 1} (carry/check-chain [entry x])))
      (is (= {:status :ok :seams 1} (carry/check-chain-rounded 8 [entry y])))
      (is (= :d (:part (carry/check-chain [entry y]))))
      (is (= :transitions (:part (carry/check-chain [(dissoc entry :transitions) x]))))
      (is (= :transitions (:part (carry/check-chain [(dissoc entry :transitions)]))))
      (is (= :transition-mode (:part (carry/check-chain [entry (-> x
                                                                  (dissoc :transitions)
                                                                  (assoc-in [:adapter :carry/b] :fixed-reduction))]))))
      (is (= :transitions (:part (carry/check-chain [entry (assoc-in x [:transitions :bAfter 0 0 0] 500)])))))
    (is (= :eta-b (:field (carry/successor-input first (assoc-in settings [:rates :eta-b] 1)))))
    (is (= :transition-mode (:reason (carry/successor-input first (update settings :rates dissoc :omega-b)))))
    (is (= :transitions (:field (carry/successor-input (dissoc first :transitions) settings))))))

(deftest constructed-choice-can-change-when-only-b-learns
  ;; Two moves start with the same destination laws in each source row.
  ;; The first move has fewer observations behind its law. The unfavorable
  ;; second reading can therefore move it past the other move.
  (let [input (-> learned-input
                  (assoc :horizon 1 :actions [:light :heavy] :handed-D [1/2 1/2])
                  (assoc-in [:counts :a] [[9 1] [1 9]])
                  (assoc-in [:counts :c] [9 1])
                  (assoc-in [:counts :e] [1 1])
                  (assoc-in [:counts :b] [[[3 1] [3 1]] [[200 100] [200 100]]])
                  (assoc-in [:rates :omega-b] 1))
        readings [{:kind :said :value 0} {:kind :said :value 1}]]
    (doseq [[eta choice] [[2 0] [5 1]]]
      (let [initial (assoc-in input [:rates :eta-b] eta)
            first (run-learned initial readings)
            settings (assoc (learned-settings first initial) :handed-D [1/2 1/2])
            carried (carry/successor-input first settings)
            second (run-learned (:input carried) readings)
            a (get-in first [:record :step 0])
            b (get-in second [:record :step 0])]
        (assert-checked-learning first)
        (assert-checked-learning second)
        (is (= {:status :ok :seams 1} (carry/check-chain (mapv carry/chain-entry [first second]))))
        (is (= (select-keys a [:A :C :D :E :W]) (select-keys b [:A :C :D :E :W])))
        (is (not= (:B a) (:B b)))
        (is (= [0 choice] [(:action a) (:action b)]))))))

(deftest nonmap-transition-rates-are-refused-by-name
  (is (= {:status :refused :reason :QTransitions/group-required
          :detail {:fields [:b :eta-b :omega-b]}}
         (trial/begin (assoc learned-input :rates 7)))))

(deftest nonmap-transition-counts-are-refused-by-name
  (is (= {:status :refused :reason :QTransitions/group-required
          :detail {:fields [:b :eta-b :omega-b]}}
         (trial/begin (assoc learned-input :counts 7)))))

(deftest chain-check-uses-caller-transition-mode
  (let [entry (carry/chain-entry (run-learned learned-input zeros))
        stripped (-> entry (dissoc :transitions) (assoc-in [:adapter :carry/b] :fixed-reduction))
        wrong-mode {:status :refused :kind :settings :part :transition-mode :seam nil :record-index 0
                    :supplied :learned :recorded :fixed-reduction}
        missing {:status :refused :kind :record :part :transitions :seam nil :record-index 0
                 :errors [{:part :transition-table}]}]
    (is (= {:status :ok :seams 0} (carry/check-chain [stripped])))
    (is (= {:status :ok :seams 0} (carry/check-chain [stripped] :fixed-reduction)))
    (is (= wrong-mode (carry/check-chain [stripped] :learned)))
    (is (= wrong-mode (carry/check-chain-rounded 8 [stripped] :learned)))
    (is (= missing (carry/check-chain [(dissoc entry :transitions)] :learned)))
    (is (= {:status :ok :seams 0} (carry/check-chain [entry] :learned)))))

(deftest every-learned-entry-must-match-the-callers-transition-mode
  (let [input (-> learned-input (assoc-in [:rates :eta-b] 0) (assoc-in [:rates :omega-b] 1))
        first-run (run-learned input zeros)
        settings (learned-settings first-run input)]
    (doseq [rounded? [false true]]
      (let [settings (if rounded? (assoc settings :carry {:mode :rounded :grid-exponent 4}) settings)
            advance (fn [run] (run-learned (:input (carry/successor-input run settings)) zeros))
            second-run (advance first-run)
            third-run (advance second-run)
            entries (mapv carry/chain-entry [first-run second-run third-run])
            check (fn [xs] (if rounded? (carry/check-chain-rounded 4 xs :learned)
                                         (carry/check-chain xs :learned)))]
        (is (= {:status :ok :seams 2} (check entries)))
        (doseq [i [1 2]]
          (let [relabelled (-> entries (assoc-in [i :adapter :carry/b] :fixed-reduction)
                               (update i dissoc :transitions))
                error (check relabelled)]
            (is (= :transition-mode (:part error)))
            (is (= i (:record-index error)))))))))
