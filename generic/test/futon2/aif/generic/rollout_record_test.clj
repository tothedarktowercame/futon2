(ns futon2.aif.generic.rollout-record-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.belief-reuse :as reuse]
            [futon2.aif.generic.logcert :as logcert]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.test-source :as source]
            [futon2.aif.generic.record-values :as record-values]
            [futon2.aif.generic.rollout-record :as rollout]
            [futon2.aif.generic.trial :as trial]))

(defn- ex-reason [thunk]
  (try (thunk) nil
       (catch clojure.lang.ExceptionInfo error (:reason (ex-data error)))
       (catch Throwable _ :wrong-exception)))

(deftest midpoint-guards-nonnumeric-endpoints
  (let [midpoint (var-get (ns-resolve 'futon2.aif.generic.rollout-record 'midpoint))]
    (is (= 2 (midpoint {:lo 1 :hi 3})))
    (is (= :invalid-interval
           (ex-reason #(midpoint {:lo "1" :hi 3}))))))

(deftest w-orientation-guard-preserves-typed-refusal
  (let [w-observation-by-state?
        (var-get (ns-resolve 'futon2.aif.generic.rollout-record
                             'w-observation-by-state?))
        valid-model {:observations [:o0] :states [:s0]}
        valid-input {:W [[0]]}
        malformed-model {:observations '(:o0) :states [:s0]}
        malformed-result
        (try (rollout/check-rollout-valid malformed-model {:W [[0]]} 1 0)
             (catch Throwable _ :threw))]
    (is (true? (w-observation-by-state? valid-model valid-input)))
    (is (= {:valid false
            :errors [{:part :qnovelty/W-index-order :expected [1 1]}]}
           malformed-result))))

(deftest qscore-guards-nonnumeric-fields
  (let [qscore (var-get (ns-resolve 'futon2.aif.generic.rollout-record 'qscore))
        valid {:logE [3] :G [2] :beta 2}]
    (is (= 1 (qscore valid 0 1)))
    (is (= :invalid-qscore-input
           (ex-reason #(qscore (assoc valid :beta "2") 0 1))))))

(def arithmetic-model
  {:states [:s0 :s1] :observations [:o0 :o1] :actions [:u0 :u1]
   :A [[9/10 1/10] [1/5 4/5]]
   :B [[[4/5 1/5] [1/10 9/10]] [[1/5 4/5] [9/10 1/10]]]
   :D [3/4 1/4] :C [[9/10 1/10] [9/10 1/10] [9/10 1/10]]
   :E {:policies [[0 0] [0 1] [1 0] [1 1]] :weights [1 1 1 1]}
   :beta-prior 1 :delta-beta 1/8 :novelty [[0 0] [0 0]]
   :horizon 2 :preference-extension :repeat-last})

(def nonsquare-model
  {:states [0 1] :observations [0 1 2] :actions [0 1]
   :A [[1/2 1/4 1/4] [1/10 1/5 7/10]]
   :B [[[4/5 1/5] [1/10 9/10]] [[1/5 4/5] [9/10 1/10]]]
   :D [3/5 2/5] :C [[1/3 1/3 1/3] [1/2 1/4 1/4] [1/5 1/5 3/5]]
   :E {:policies [[0 0] [0 1] [1 0] [1 1]] :weights [1 1 1 1]}
   :beta-prior 1 :delta-beta 1/8 :novelty [[1 0] [0 2] [3 1]] :horizon 2
   :preference-extension :repeat-last})

(defn- first-step [input received]
  (let [state (:state (trial/step 8 (trial/begin input) received))]
    {:model (:model state) :step (get-in state [:record :step 0])}))

(defn- attach-complete [fuel model step observations beta]
  (rollout/attach-step-values
   fuel model
   (rollout/attach-rollout fuel model step beta {:n 64 :fuel fuel})
   observations beta))

(deftest beta-representative-stays-inside-a-sub-grid-bracket
  (let [a (+ 1 (/ 1 1073741824))
        b (+ a (/ 1 1073741824))
        result (rollout/beta-representative {:beta-bracket [a b]})]
    (is (= :ok (:status result)))
    (is (<= a (:beta result) b))
    (is (<= (- b a) (/ 1 536870912)))))

(deftest arithmetic-rollout-derives-least-delta
  (let [{:keys [model step]} (first-step arithmetic-model (model/received :said 0))
        emitted (rollout/attach-rollout 8 model step 1 {:n 64 :fuel 8})
        delta (:delta-rollout emitted)]
    (is (:rollout-valid? emitted))
    (is (pos? delta))
    (is (false? (:rollout-below-valid? emitted)))
    (is (every? #(= 2 (rollout/qambiguity-slack model emitted %)) (range 4)))
    (is (every? #(= 2 (rollout/qrisk-slack model emitted %)) (range 4)))
    (is (= (get-in emitted [:rollout :logC 1])
           (get-in emitted [:rollout :logC 2])))
    (is (not-any? #{:risk :ambiguity :novelty} (:missing-fields emitted)))))

(deftest rollout-bad-cases-name-their-part
  (let [{:keys [model step]} (first-step arithmetic-model (model/received :said 0))
        emitted (rollout/attach-rollout 8 model step 1 {:n 64 :fuel 8})
        delta (:delta-rollout emitted)]
    (testing "risk residual"
      (let [bad (update-in emitted [:risk 0 :value] + (* 2 delta))
            result (rollout/check-rollout-valid model bad 1 delta)]
        (is (some #(= :risk (:part %)) (:errors result)))))
    (testing "stored logC certificate"
      (let [bad (update-in emitted [:rollout :logC 1 0] + 1)
            result (rollout/check-rollout-valid model bad 1 delta)]
        (is (some #(and (= :LogCert (:part %))
                        (= [:logC 1 0] (:path %)))
                  (:errors result))))))
  (testing "zero preference has no LogCert"
    (let [{:keys [model step]} (first-step arithmetic-model (model/received :said 0))
          zero-model (assoc model :C [[1 0] [1 0] [1 0]])
          result (rollout/rollout-logs zero-model step {:n 64 :fuel 8})]
      (is (= :zero-preference-has-no-log (:reason result)))
      (is (= :logC (:part result)))
      (is (= 0 (:tau result)))
      (is (= 1 (:outcome result))))))

(deftest shared-delta-l-certifies-smaller-individual-certificate
  (let [{:keys [model step]} (first-step arithmetic-model (model/received :said 0))
        logs (rollout/rollout-logs model step {:n 64 :fuel 8})
        smallest (reduce (fn [left right]
                           (if (< (:delta right) (:delta left)) right left))
                         (first (:certificates logs)) (rest (:certificates logs)))]
    (is (< (:delta smallest) (:delta-l logs)))
    (is (:valid (logcert/log-cert?
                 (:n logs) (:delta-l logs) (:l smallest) (:value smallest))))))

(deftest nonsquare-w-orientation-affects-qnovelty
  (let [{:keys [model step]} (first-step nonsquare-model (model/received :said 2))
        emitted (rollout/attach-rollout 8 model step 1 {:n 64 :fuel 8})
        transposed [[1 0 3] [0 2 1]]
        result (rollout/check-rollout-valid model (assoc emitted :W transposed)
                                            1 (:delta-rollout emitted))]
    (is (some #(= :qnovelty/W-index-order (:part %)) (:errors result)))))

(deftest belief-and-gsum-complete-the-step-budget
  (let [received (model/received :said 0)
        {:keys [model step]} (first-step arithmetic-model received)
        emitted (attach-complete 8 model step [received] 1)
        parts (:delta-parts emitted)
        binding (first (filterv (fn [part]
                                  (= (:delta-step emitted) (get parts part)))
                                [:rollout :belief :gsum]))]
    (is (:step-valid? emitted))
    (is (false? (:step-below-valid? emitted)))
    (is (= :rollout binding))
    (is (= 0 (:delta-gsum emitted)))
    (is (every? #(= :reducedIdenticallyZero (get-in % [:status :kind]))
                (:novelty emitted)))
    (is (every? #(zero? (:value %)) (:novelty emitted)))
    (is (every? #(= 0 %) (:FBefore emitted)))
    (is (not-any? #{:FBefore :logEvidence :F :G} (:missing-fields emitted)))))

(deftest soft-evidence-log-and-bayes-check
  (let [message (model/received :soft (source/point-receipt [1/2 1/4] 2))
        {:keys [model step]} (first-step arithmetic-model message)
        emitted (attach-complete 8 model step [message] 1)]
    (is (= [6/7 1/7] (first (:belief emitted))))
    (is (= 7/16 (get-in emitted [:logEvidenceCertificates 0 :value])))
    (is (:valid (rollout/check-belief-valid emitted (:delta-step emitted))))
    (is (false? (:valid (rollout/check-belief-valid
                         (dissoc emitted :likelihood) (:delta-step emitted)))))
    (is (false? (:valid (rollout/check-belief-valid
                         (assoc emitted :likelihood [1 1]) (:delta-step emitted)))))))

(deftest nothing-keeps-cumulative-f-and-no-log-evidence
  (let [said (model/received :said 0)
        nothing (model/received :nothing)
        begun (trial/begin arithmetic-model)
        after-first (:state (trial/step 8 begun said))
        after-second (:state (trial/step 8 after-first nothing))
        model (:model after-second)
        step (get-in after-second [:record :step 1])
        emitted (attach-complete 8 model step [said nothing] 1)]
    (is (:belief-valid? emitted))
    (is (= (:FBefore emitted) (mapv :value (:F emitted))))
    (is (every? nil? (:logEvidence emitted)))
    (let [bad (update-in emitted [:F 0 :value] + 1)
          checked (rollout/check-belief-nothing bad (:delta-step emitted))]
      (is (some #(= :F_eq (:part %)) (:errors checked))))))

(deftest belief-and-gsum-bad-cases-name-conjuncts
  (let [received (model/received :said 0)
        {:keys [model step]} (first-step arithmetic-model received)
        emitted (attach-complete 8 model step [received] 1)
        delta (:delta-step emitted)]
    (testing "F residual"
      (let [bad (update-in emitted [:F 0 :value] + (* 2 delta))]
        (is (some #(= :F_eq (:part %))
                  (:errors (rollout/check-belief-valid bad delta))))))
    (testing "G residual"
      (let [bad (update-in emitted [:G 0] + (* 2 delta))]
        (is (some #(= :sum_eq (:part %))
                  (:errors (rollout/check-gsum bad 1 delta))))))
    (testing "reduced-zero status entails zero"
      (let [bad (assoc-in emitted [:novelty 0 :value] 1)]
        (is (some #(= :novelty_zero (:part %))
                  (:errors (rollout/check-gsum bad 1 delta))))))
    (testing "step zero FBefore"
      (let [bad (assoc-in emitted [:FBefore 0] 1)]
        (is (some #(and (= :first (:part %)) (= :FBefore (:field %)))
                  (:errors (rollout/check-belief-valid bad delta)))))))
  (testing "exact zero pattern"
    (let [zero-model (assoc arithmetic-model
                            :A [[1 0] [0 1]] :D [1/2 1/2])
          received (model/received :said 0)
          {:keys [model step]} (first-step zero-model received)
          emitted (attach-complete 8 model step [received] 1)
          bad (assoc-in emitted [:belief 0] [99/100 1/100])]
      (is (some #(= :zero_iff (:part %))
                (:errors (rollout/check-belief-valid bad 1))))))
  (testing "logEvidence belongs to its own prior"
    (let [first-received (model/received :said 0)
          second-received (model/received :said 1)
          begun (trial/begin arithmetic-model)
          after-first (:state (trial/step 8 begun first-received))
          after-second (:state (trial/step 8 after-first second-received))
          model (:model after-second)
          step (get-in after-second [:record :step 1])
          emitted (attach-complete 8 model step [first-received second-received] 1)
          bad (assoc-in emitted [:logEvidence 0] (get-in emitted [:logEvidence 2]))]
      (is (not= (get-in emitted [:logEvidence 0])
                (get-in emitted [:logEvidence 2])))
      (is (some #(= :logEvidence_eq (:part %))
                (:errors (rollout/check-belief-valid bad (:delta-step emitted))))))))

(deftest zero-evidence-emits-three-lean-nones
  (let [zero-model (assoc arithmetic-model :A [[1 0] [0 1]] :D [1 0])
        received (model/received :said 1)
        {:keys [model step]} (first-step zero-model received)
        emitted (attach-complete 8 model step [received] 1)]
    (is (every? nil? (:belief emitted)))
    (is (every? nil? (mapv :value (:F emitted))))
    (is (every? nil? (:logEvidence emitted)))
    (is (:belief-valid? emitted))))

(deftest square-w-transpose-and-shifted-logpred-are-caught-by-value
  ;; A square W passes the shape check, so a transpose must be caught by the
  ;; qnovelty residual; logPred stored one time index late must fail LogCert.
  (let [w-model (assoc arithmetic-model :novelty [[1 0] [2 3]])
        {:keys [model step]} (first-step w-model (model/received :said 0))
        emitted (rollout/attach-rollout 8 model step 1 {:n 64 :fuel 8})
        delta (:delta-rollout emitted)]
    (is (:rollout-valid? emitted))
    (is (= [[1 0] [2 3]] (:W emitted)))
    (let [result (rollout/check-rollout-valid
                  model (assoc emitted :W [[1 2] [0 3]]) 1 delta)]
      (is (some #(= :novelty (:part %)) (:errors result))))
    (let [shifted (update-in emitted [:rollout :logPred]
                             (fn [by-policy]
                               (mapv (fn [rows] (assoc rows 2 (get rows 1)))
                                     by-policy)))
          result (rollout/check-rollout-valid model shifted 1 delta)]
      (is (some #(and (= :LogCert (:part %))
                      (= :logPred (first (:path %)))
                      (= 2 (nth (:path %) 2)))
                (:errors result))))))

(deftest sum-preserving-belief-shift-and-unearned-belief-are-caught
  ;; QDist alone cannot see a mass-preserving shift; the Bayes residual must.
  ;; A belief for a policy whose evidence is zero breaks belief_iff.
  (let [received (model/received :said 0)
        {:keys [model step]} (first-step arithmetic-model received)
        emitted (attach-complete 8 model step [received] 1)
        delta (:delta-belief emitted)
        shift (* 2 delta)
        bad (update-in emitted [:belief 0]
                       (fn [[b0 b1]] [(+ b0 shift) (- b1 shift)]))
        errors (:errors (rollout/check-belief-valid bad delta))]
    (is (pos? delta))
    (is (:valid (rollout/check-belief-valid emitted delta)))
    (is (= 1 (reduce + (get-in bad [:belief 0]))))
    (is (some #(= :bayes (:part %)) errors))
    (is (not-any? #(= :belief_dist (:part %)) errors)))
  (let [zero-model (assoc arithmetic-model :A [[1 0] [0 1]] :D [1 0])
        received (model/received :said 1)
        {:keys [model step]} (first-step zero-model received)
        emitted (attach-complete 8 model step [received] 1)
        bad (assoc-in emitted [:belief 0] [1 0])]
    (is (some #(= :belief_iff (:part %))
              (:errors (rollout/check-belief-valid bad 1))))))

(defn- assembled-first-step []
  (let [received (model/received :said 0)
        {:keys [model step]} (first-step arithmetic-model received)]
    (rollout/assemble-step 8 model step [received] {:n 64 :fuel 8})))

(deftest beta-representative-is-fixed-by-the-stated-grid-rule
  (is (= {:status :ok :beta 1 :beta-bracket [1 1]
          :rule :degenerate-bracket}
         (rollout/beta-representative {:beta-bracket [1 1]})))
  (let [result (rollout/beta-representative {:beta-bracket [1/3 2/3]})]
    (is (<= 1/3 (:beta result) 2/3))
    (is (= :midpoint-floored-dyadic-24 (:rule result)))))

(deftest assembled-step-has-coherent-posterior-and-prior-points
  (let [emitted (assembled-first-step)
        binding (first (filterv (fn [part]
                                  (= (:delta-step emitted)
                                     (get-in emitted [:delta-parts part])))
                                [:rollout :belief :gsum :posterior]))]
    (is (= 1 (reduce + 0 (:posterior emitted))))
    (is (= 1 (reduce + 0 (:policyPrior emitted))))
    (is (:posterior-valid? emitted))
    (is (:step-valid? emitted))
    (is (false? (:step-below-valid? emitted)))
    (is (= :rollout binding))
    (is (not-any? #{:beta :posterior :policyPrior :logE :logPosterior :logPrior}
                  (:missing-fields emitted)))))

(deftest qposterior-bad-cases-name-their-conjuncts
  (let [emitted (assembled-first-step)
        delta (:delta-step emitted)]
    (testing "precision uses stored points"
      ;; A fixed displacement: at t=0 the first-root bracket is the exact
      ;; point [1 1] (equal F across policies), so its width is 0.
      (let [displaced (assoc emitted :beta (+ (:beta emitted) 1/2))
            errors (:errors (rollout/check-posterior-valid
                             displaced (:delta-posterior emitted)))]
        (is (some #(= :precision (:part %)) errors))))
    (testing "posterior log belongs to its policy"
      (let [bad (assoc-in emitted [:logPosterior 0]
                          (get-in emitted [:logPosterior 2]))]
        (is (some #(= :posterior_exp (:part %))
                  (:errors (rollout/check-posterior-valid bad delta))))))
    (testing "score differences use the stored G"
      (let [bad (update-in emitted [:G 0] + (* 2 delta (:beta emitted)))]
        (is (some #(= :posterior_odds (:part %))
                  (:errors (rollout/check-posterior-valid bad delta))))))
    (testing "F none entails zero posterior"
      (let [bad (-> emitted
                    (assoc-in [:F 0 :value] nil)
                    (assoc-in [:logPosterior 0] nil))]
        (is (some #(= :posterior_none (:part %))
                  (:errors (rollout/check-posterior-valid bad delta))))))
    (testing "zero habit has no policy logs"
      (let [bad (assoc-in emitted [:E 0 :value] 0)
            errors (:errors (rollout/check-posterior-valid bad delta))]
        (is (some #(= :logPosterior_iff (:part %)) errors))
        (is (some #(= :logPrior_iff (:part %)) errors))))))

(def switching-model
  {:states [0 1] :observations [0 1] :actions [0 1]
   :A [[9/10 1/10] [1/10 9/10]]
   :B [[[1 0] [0 1]] [[0 1] [1 0]]]
   :D [1 0] :C [[3/4 1/4] [3/4 1/4] [3/4 1/4]]
   :E {:policies [[0 0] [0 1] [1 0] [1 1]] :weights [1 1 1 1]}
   :beta-prior 1 :delta-beta 1/8 :novelty [[0 0] [0 0]] :horizon 2
   :preference-extension :repeat-last})

(deftest exact-zero-error-without-a-signature-witness
  (let [mdl (-> switching-model
                (assoc :observations [0] :A [[1] [1]] :C [[1] [1] [1]]
                       :novelty [[0 0]] :record-options {:n 64 :fuel 8})
                (assoc-in [:E :weights] [1 2 3 4]))
        state (reduce (fn [s received] (:state (trial/step 8 s received)))
                      (trial/begin mdl) (repeat 3 (model/received :nothing)))
        {:keys [record verdict]} (trial/finish state)
        step (get-in record [:step 1])
        table (:exact-table step)
        missing (update-in record [:step 1] dissoc :exact-table)]
    (is (= :equal-prior (get-in step [:precision :convergence])))
    (is (nil? (get-in step [:precision :zero-reason])))
    (is (= [{:lo 0 :hi 0} {:lo 0 :hi 0}]
           (mapv #(select-keys % [:lo :hi]) (get-in step [:precision :error-at]))))
    (is (= {:f-class [0 0 0 0] :g-class [0 0 0 0]
            :f-value [0] :g-value [0] :W [[10]]} table))
    (is (:valid (record-values/check-exact-table step table)))
    (is (= :valid (:run verdict)))
    (is (= 47200342077659/1125899906842624 (:delta record)))
    (is (= 0 (:delta-l record)))
    (is (= [{:part :precision_cert_present :step 1}]
           (:errors (trial/check-record missing))))))

(defn- assembled-at [mdl observations t]
  (let [before (reduce (fn [state received] (:state (trial/step 8 state received)))
                       (trial/begin mdl) (subvec observations 0 t))
        state (:state (trial/step 8 before (get observations t)))]
    (rollout/assemble-step 8 (:model state) (get-in state [:record :step t])
                           (subvec observations 0 (inc t)) {:n 64 :fuel 8})))

(deftest posterior-and-prior-differ-and-ruled-out-policies-carry-zero-prior
  ;; At step 0 every policy has the same F, so posterior = prior and a swap
  ;; is invisible; at step 1 F differs and swapping them must fail.
  (let [emitted (assembled-at switching-model
                              [(model/received :said 0) (model/received :said 1)] 1)
        swapped (assoc emitted :posterior (:policyPrior emitted)
                       :policyPrior (:posterior emitted))]
    (is (:step-valid? emitted))
    (is (not= (:posterior emitted) (:policyPrior emitted)))
    (is (some #(= :posterior_exp (:part %))
              (:errors (rollout/check-posterior-valid swapped (:delta-step emitted))))))
  ;; Policies whose evidence hit zero (F none) must carry zero prior as well as
  ;; zero posterior (logPrior iff F some).
  (let [hard (assoc switching-model :A [[1 0] [0 1]])
        emitted (assembled-at hard [(model/received :said 0) (model/received :said 0)] 1)]
    (is (:step-valid? emitted))
    (is (= [false false true true] (mapv (comp nil? :value) (:F emitted))))
    (is (= [0 0] (subvec (:policyPrior emitted) 2)))
    (is (= [0 0] (subvec (:posterior emitted) 2)))))

(defn- classes-from-partition [partition n]
  (reduce (fn [classes class-index]
            (reduce (fn [result policy] (assoc result policy class-index))
                    classes (get partition class-index)))
          (vec (repeat n nil)) (vec (range (count partition)))))

(deftest exact-route-emits-a-valid-lean-table
  (let [received [(model/received :said 0) (model/received :said 1)]
        emitted (assembled-at switching-model received 1)
        table (:exact-table emitted)
        precision (:precision emitted)]
    (is (map? table))
    (is (:valid (record-values/check-exact-table emitted table)))
    ;; On this fixture the engine signature partitions and record-value
    ;; partitions coincide (relation (b)); no summing is needed.
    (is (= (:f-class table)
           (classes-from-partition (:f-classes precision) 4)))
    (is (= (:g-class table)
           (classes-from-partition (:g-classes precision) 4)))
    (is (= (:W table) (:habit-matrix precision)))))

(deftest exact-table-bad-cases-name-the-lean-conjunct
  (let [received [(model/received :said 0) (model/received :said 1)]
        step (assembled-at switching-model received 1)
        table (:exact-table step)
        parts (fn [candidate]
                (set (mapv :part
                           (:errors (record-values/check-exact-table step candidate)))))]
    (is (contains? (parts (update-in table [:W 0 0] inc)) :W_cellMass))
    (is (contains? (parts (update-in table [:g-value 0] inc)) :G_class))
    (let [top-step (assoc-in step [:F 0 :value] nil)
          wrong (assoc-in (record-values/exact-table top-step)
                          [:f-value 0] 0)]
      (is (contains? (set (mapv :part
                                (:errors (record-values/check-exact-table
                                          top-step wrong)))) :F_class)))
    (is (contains? (set (mapv :part
                              (:errors (record-values/check-exact-table
                                        (assoc step :beta (inc (:beta step))) table))))
                   :beta_eq))
    (is (contains? (parts (assoc table :W [[1 1] [1 2]])) :minors))))

(defn- relabel-f-classes
  "Reverse the F-class labels of TABLE. With W-ROWS :keep, W stays as it was
  (so W no longer equals cellMass under the table's own classes); with
  :reverse, W's rows are reversed to follow the new labels."
  [table w-rows]
  (let [n (count (:f-value table))
        flip (fn [k] (- (dec n) k))]
    (cond-> (assoc table
                   :f-class (mapv flip (:f-class table))
                   :f-value (vec (rseq (:f-value table))))
      (= w-rows :reverse) (assoc :W (vec (rseq (:W table)))))))

(def ^:private two-row-step
  ;; Rank-one W [[1 1] [2 2]] with unequal rows, built from record-shaped
  ;; values (the checker reads only E, F, G, beta, beta0).
  {:E (mapv (fn [w] {:value w}) [1 1 2 2])
   :F (mapv (fn [f] {:value f}) [3 3 5 5])
   :G [0 1 0 1]
   :beta 1 :beta0 1})

(deftest exact-table-checks-w-against-the-tables-own-classes
  ;; Lean's cellMass reads r.fClass/r.gClass, so a consistent relabelling is
  ;; valid and a relabelling that leaves W behind is not.
  (let [table (record-values/exact-table two-row-step)
        errors (fn [candidate]
                 (set (mapv :part (:errors (record-values/check-exact-table
                                            two-row-step candidate)))))]
    (is (= [[1 1] [2 2]] (:W table)))
    (is (= #{} (errors table)))
    (is (= #{} (errors (relabel-f-classes table :reverse))))
    (is (contains? (errors (relabel-f-classes table :keep)) :W_cellMass))))

(def ^:private top-f-step
  ;; Policy 0 has F = top (own class, fValue nil); W [[0] [1] [4]].
  {:E (mapv (fn [w] {:value w}) [1 1 2 2])
   :F (mapv (fn [f] {:value f}) [nil 3 5 5])
   :G [7 7 7 7]
   :beta 1 :beta0 1})

(deftest exact-table-class-indices-must-be-in-range
  ;; Lean's fClass : Fin nP -> Fin nF; an index outside the table cannot be
  ;; stated there. Planted on the F = top policy, where F_class alone would
  ;; read nil = nil and pass.
  (let [table (record-values/exact-table top-f-step)
        errors (fn [candidate]
                 (set (mapv :part (:errors (record-values/check-exact-table
                                            top-f-step candidate)))))]
    (is (= #{} (errors table)))
    (is (= #{:fin_typing} (errors (assoc-in table [:f-class 0] 99))))
    (is (contains? (errors (assoc table :W (pop (:W table)))) :fin_typing))
    (is (contains? (errors (assoc-in table [:W 0] [])) :fin_typing))
    (is (contains? (errors (update table :g-class pop)) :fin_typing))))

(deftest exact-table-remaining-conjuncts-catch-their-bad-cases
  (let [received [(model/received :said 0) (model/received :said 1)]
        step (assembled-at switching-model received 1)
        table (:exact-table step)
        zero-w (assoc table :W (mapv (fn [row] (mapv (constantly 0) row))
                                     (:W table)))]
    (is (contains? (set (mapv :part (:errors (record-values/check-exact-table
                                              (assoc-in step [:E 0 :value] -1)
                                              table))))
                   :E_nonneg))
    (is (contains? (set (mapv :part (:errors (record-values/check-exact-table
                                              step zero-w))))
                   :finite_row))))

(def symmetric-action-model
  {:states [0 1] :observations [0 1] :actions [0 1]
   :A [[1 0] [0 1]]
   :B [[[1 0] [0 1]] [[1 0] [0 1]]]
   :D [1/2 1/2] :C [[1/2 1/2] [1/2 1/2] [1/2 1/2]]
   :E {:policies [[0 0] [0 1] [1 0] [1 1]] :weights [1 1 1 1]}
   :beta-prior 1 :delta-beta 1/8 :novelty [[0 0] [0 0]] :horizon 2
   :preference-extension :repeat-last})

(defn- wrong-next-action-handoff [step]
  (let [t (:step step)
        next-t (inc t)
        predicted
        (mapv
         (fn [next-state]
           (reduce
            (fn [total policy-index]
              (let [action-index (get-in step [:policy policy-index next-t])
                    belief-value (get (:belief step) policy-index)]
                (+ total
                   (* (get (:posterior step) policy-index)
                      (reduce (fn [inner state-index]
                                (+ inner
                                   (* (get-in step [:B action-index state-index next-state])
                                      (if (nil? belief-value)
                                        0 (get belief-value state-index)))))
                              0 (range (count (:D step))))))))
            0 (range (count (:policy step)))))
         (range (count (:D step))))]
    (mapv (fn [outcome-index]
            (reduce (fn [total state-index]
                      (+ total (* (get-in step [:A state-index outcome-index])
                                  (get predicted state-index))))
                    0 (range (count (:D step)))))
          (range (count (first (:A step)))))))

(deftest action-state-estimate-and-handoff-complete-the-step
  (doseq [[mdl observations t]
          [[arithmetic-model [(model/received :said 0)] 0]
           [switching-model [(model/received :said 0)] 0]
           [switching-model [(model/received :said 0)
                             (model/received :said 1)] 1]]]
    (let [emitted (assembled-at mdl observations t)
          engine (:engine-action emitted)]
      (is (:step-valid? emitted))
      (is (:action-valid? emitted))
      (is (:handed-valid? emitted))
      (is (= 0 (get-in emitted [:delta-parts :action])))
      (is (= (:action engine) (:action emitted)))
      (is (= (:action emitted)
             (get-in emitted [:point-action-selection :action]))))))

(deftest indeterminate-engine-action-emits-no-record
  (let [received (model/received :said 0)
        ;; Equal habits are a certified tie since K3a (b99b97bc2). One
        ;; habit raised by 2^-50, below the 32-bit rounding, keeps the
        ;; masses overlapping and leaves the tie uncertified.
        before (trial/begin (assoc-in symmetric-action-model [:E :weights]
                                      [1 1 1 (+ 1 1/1125899906842624)]))
        state (:state (trial/step 8 before received))
        engine (:action state)
        result (rollout/assemble-step 8 (:model state)
                                      (get-in state [:record :step 0])
                                      [received] {:n 64 :fuel 8})]
    (is (= :indeterminate (:status engine)))
    (is (= :action-masses-overlap (:reason engine)))
    (is (= engine result))
    (is (not (contains? result :delta-step)))))

(deftest final-step-has-no-action-or-handed-down
  (let [observations [(model/received :said 0)
                      (model/received :said 1)
                      (model/received :said 0)]
        emitted (assembled-at arithmetic-model observations 2)]
    (is (:step-valid? emitted))
    (is (:valid (record-values/check-exact-table emitted (:exact-table emitted))))
    (is (nil? (:action emitted)))
    (is (nil? (:handedDown emitted)))
    (is (some #(= :action_iff (:part %))
              (:errors (rollout/check-action-valid
                        (assoc emitted :action 0) (:delta-step emitted)))))))

(deftest action-and-handoff-bad-cases-name-their-conjuncts
  (let [emitted (assembled-at switching-model [(model/received :said 0)] 0)
        delta (:delta-step emitted)]
    (testing "strictly worse action"
      (let [bad (assoc emitted :action 1)]
        (is (some #(= :most (:part %))
                  (:errors (rollout/check-action-valid bad 0))))))
    (testing "state estimate"
      (let [bad (update-in emitted [:stateEstimate 0] + (* 2 delta))]
        (is (some #(= :estimate (:part %))
                  (:errors (rollout/check-action-valid bad delta))))))
    (testing "handoff uses this step's policy action"
      (let [bad (assoc emitted :handedDown (wrong-next-action-handoff emitted))]
        (is (some #(= :handed_down (:part %))
                  (:errors (rollout/check-handed-valid bad 0)))))))
  (testing "handedFirst only exists at step zero"
    (let [emitted (assembled-at switching-model
                                [(model/received :said 0)
                                 (model/received :said 1)] 1)
          bad (assoc emitted :handedFirst [1 0])]
      (is (some #(= :handed_first_iff (:part %))
                (:errors (rollout/check-handed-valid bad (:delta-step emitted))))))))

(deftest handoff-reads-the-stored-point-not-the-enclosure
  ;; The action part of delta is 0, so check handoff at delta 0: a handoff
  ;; built from posterior-enclosure midpoints (not the emitted point) must fail.
  (let [observations [(model/received :said 0) (model/received :said 1)]
        first-state (:state (trial/step 8 (trial/begin switching-model)
                                        (get observations 0)))
        state (:state (trial/step 8 first-state (get observations 1)))
        emitted (rollout/assemble-step 8 (:model state) (get-in state [:record :step 1])
                                       observations {:n 64 :fuel 8})
        midpoints (mapv (fn [box] (/ (+ (:lo box) (:hi box)) 2))
                        (get-in state [:posterior-enclosure :posterior]))
        from-enclosure (assoc emitted :posterior midpoints)
        handed (#'rollout/handed-from-state
                from-enclosure (#'rollout/qpredicted-next from-enclosure))
        bad (assoc emitted :handedDown handed)]
    (is (= 0 (get-in emitted [:delta-parts :action])))
    (is (:valid (rollout/check-handed-valid emitted 0)))
    (is (not= (:posterior emitted) midpoints))
    (is (some #(= :handed_down (:part %))
              (:errors (rollout/check-handed-valid bad 0))))))

(deftest completed-record-check-recomputes-rollouts-and-rejects-planted-risk
  (let [observations (mapv #(model/received :said %) [0 1 0])
        state (reduce (fn [s observed] (:state (trial/step 8 s observed)))
                      (trial/begin (assoc arithmetic-model :record-options {:n 64 :fuel 8}))
                      observations)
        {:keys [record verdict]} (trial/finish state)
        model (:model state)
        step (assoc (get-in record [:step 0]) :rollout
                    (assoc (get-in record [:logs 0]) :n (:n record) :delta-l (:delta-l record)))
        beta (:beta step)
        delta (:delta record)
        ;; Larger than twice the original risk budget, so even the most
        ;; favorable original residual cannot absorb this change.
        corrupted (update-in step [:risk 0 :value] + 1 (* 2 beta delta))
        calls (volatile! [])
        original belief/q-predicted-state]
    (is (= :valid (:run verdict)))
    (with-redefs [belief/q-predicted-state (fn [matrix prior prepared]
                                            (vswap! calls conj [matrix prior])
                                            (original matrix prior prepared))]
      (let [expected (vec (for [move [0 1]
                                [action prior] [[move (first (:belief step))]
                                                [0 (original (get (:B model) move) (first (:belief step)))]
                                                [1 (original (get (:B model) move) (first (:belief step)))]]]
                            [(get (:B model) action) prior]))
            clean (rollout/check-rollout-valid model step beta delta)]
        (is (:valid clean))
        (is (= 6 (count expected)))
        (is (= expected @calls))
        (vreset! calls [])
        (let [bad (rollout/check-rollout-valid model corrupted beta delta)]
          (is (false? (:valid bad)))
          (is (= [{:part :risk :policy 0
                   :required (get-in bad [:requirements 0 :risk]) :delta delta}]
                 (:errors bad)))
          (is (> (get-in bad [:requirements 0 :risk]) delta))
          (is (= expected @calls) "A second check independently recomputes from the model"))))))

(deftest completed-record-check-rejects-planted-log-a-in-ambiguity
  (let [observations (mapv #(model/received :said %) [0 1 0])
        state (reduce (fn [s observed] (:state (trial/step 8 s observed)))
                      (trial/begin (assoc arithmetic-model :record-options {:n 64 :fuel 8}))
                      observations)
        {:keys [record verdict]} (trial/finish state)
        mdl (:model state)
        step (assoc (get-in record [:step 0]) :rollout
                    (assoc (get-in record [:logs 0]) :n (:n record) :delta-l (:delta-l record)))
        beta (:beta step)
        delta (:delta record)
        first-policy (get-in step [:policy 0])
        planning-model (assoc mdl :D (get-in step [:belief 0]))
        ;; The exact multiplier of logA[0,0] for policy 0, before dividing by β.
        mass (reduce + (map #(first (belief/rollout-state planning-model first-policy %)) [1 2]))
        coefficient (* (get-in mdl [:A 0 0]) mass)
        shift (/ (+ 1 (* 2 beta delta)) coefficient)
        path [:logA 0 0]
        plant (update-in step (into [:rollout] path) + shift)
        clean (rollout/check-rollout-valid mdl step beta delta)
        bad (rollout/check-rollout-valid mdl plant beta delta)]
    (is (= :valid (:run verdict)))
    (is (pos? coefficient))
    (is (:valid clean))
    (is (false? (:valid bad)))
    ;; The broken individual LogCert isn't enough: the same stored log must
    ;; also enter the independent rollout ambiguity residual.
    (is (some #(and (= :LogCert (:part %)) (= path (:path %))) (:errors bad)))
    (is (some #(and (= :ambiguity (:part %)) (= 0 (:policy %)) (> (:required %) delta))
              (:errors bad)))
    (is (every? #{:LogCert :ambiguity} (map :part (:errors bad))))))

(def ^:private shared-logcert-logs
  {:n 64 :delta-l 1/8 :logA [[0 0 0]]})

(def ^:private shared-entries
  (mapv (fn [o] {:path [:logA 0 o] :value 1}) [2 0 1]))

(deftest shared-logcert-tuple-only-fails-at-the-planted-path
  (let [path [:logA 0 0]
        corrupt (assoc-in shared-logcert-logs path 2)
        result (#'rollout/log-errors corrupt shared-entries)]
    (is (empty? (#'rollout/log-errors shared-logcert-logs shared-entries)))
    (is (= [path] (mapv :path result)))
    (is (= (:conjuncts (logcert/log-cert? 64 1/8 2 1)) (:conjuncts (first result))))))

(deftest failing-shared-logcert-tuple-emits-every-required-path
  (let [entries (mapv #(assoc % :value 1/2) shared-entries)
        original logcert/log-cert?
        calls (volatile! 0)]
    (with-redefs [logcert/log-cert? (fn [n delta stored value]
                                     (vswap! calls inc)
                                     (original n delta stored value))]
      (let [result (#'rollout/log-errors shared-logcert-logs entries)]
        (is (= (mapv :path entries) (mapv :path result)))
        (is (every? #(= :LogCert (:part %)) result))
        (is (= 1 @calls))))))

(deftest logcert-lookup-distinguishes-exact-representations-and-is-call-local
  (let [entries (assoc-in shared-entries [1 :value] 1N)
        original logcert/log-cert?
        calls (volatile! [])]
    (with-redefs [logcert/log-cert? (fn [n delta stored value]
                                     (vswap! calls conj (pr-str [n delta stored value]))
                                     (original n delta stored value))]
      (dotimes [_ 2]
        (vreset! calls [])
        (is (empty? (#'rollout/log-errors shared-logcert-logs entries)))
        (is (= ["[64 1/8 0 1]" "[64 1/8 0 1N]"] @calls))))))

(deftest log-value-requires-sequential-certificates
  (doseq [certificates ["abc" {:path :x :l 7} #{{:path :x :l 7}}]]
    (is (thrown-with-msg? AssertionError #"sequential\? certificates"
                          (#'rollout/log-value certificates :x))))
  (is (= 7 (#'rollout/log-value [{:path :x :l 7}] :x)))
  (is (= 7 (#'rollout/log-value '({:path :x :l 7}) :x))))

(deftest checker-owns-its-prefixes
  ;; A builder scope is deliberately active. A fresh check must still
  ;; push both first moves and all four two-move prefixes from the record.
  (let [{:keys [model step]} (first-step arithmetic-model (model/received :said 0))
        emitted (rollout/attach-rollout 8 model step 1 {:n 64 :fuel 8})
        delta (:delta-rollout emitted)
        push belief/q-predicted-state
        calls (volatile! 0)
        path [:rollout :logPred 0 1 0]]
    (reuse/with-rollouts model false
      (fn []
        (doseq [[policy prior] (map vector (:policy step) (:belief step))]
          (belief/rollout-state (assoc model :D prior) policy 2))
        (with-redefs [belief/q-predicted-state (fn [matrix p prepared]
                                              (vswap! calls inc)
                                              (push matrix p prepared))]
          (is (:valid (rollout/check-rollout-valid model emitted 1 delta)))
          (is (= 6 @calls))
          (vreset! calls 0)
          (let [bad (rollout/check-rollout-valid model (update-in emitted path + 1) 1 delta)]
            (is (false? (:valid bad)))
            (is (some #(= [:logPred 0 1 0] (:path %)) (:errors bad)))
            (is (= 6 @calls))))))))

(defn- checked-fixture []
  (let [{:keys [model step]} (first-step arithmetic-model (model/received :said 0))
        emitted (rollout/attach-rollout 8 model step 1 {:n 64 :fuel 8})]
    [model emitted]))

(defn- check-logs [model step]
  (rollout/check-rollout-valid model step 1 (:delta-rollout step)))

(defn- log-paths [result]
  (mapv :path (filter #(= :LogCert (:part %)) (:errors result))))

(deftest required-logs-come-from-the-model
  (let [[model step] (checked-fixture)
        logs (:rollout step)
        certs (:certificates logs)
        ;; Starting at [27/29 2/29], push each of 00, 01, 10, 11
        ;; through B and project through A. These are absolute times 1 and 2.
        predictions [[[1053/1450 397/1450] [2314/3625 1311/3625]]
                     [[1053/1450 397/1450] [3347/7250 3903/7250]]
                     [[271/725 454/725] [5679/14500 8821/14500]]
                     [[271/725 454/725] [10271/14500 4229/14500]]]
        expected (concat
                  (for [s [0 1] o [0 1]]
                    [[:logA s o] (get-in [[9/10 1/10] [1/5 4/5]] [s o])])
                  (for [t [0 1 2] o [0 1]]
                    [[:logC t o] (get [9/10 1/10] o)])
                  (for [p [0 1 2 3] t [1 2] o [0 1]]
                    [[:logPred p t o] (get-in predictions [p (dec t) o])]))
        zeroed (-> step
                   (assoc-in [:rollout :logC] (vec (repeat 3 [0 0])))
                   (assoc-in [:rollout :logPred] (vec (repeat 4 (vec (repeat 3 [0 0])))))
                   (assoc :risk (vec (repeat 4 {:value 0}))))
        required (mapv first (drop 4 expected))]
    (is (= 26 (count certs)))
    (is (= expected (map (juxt :path :value) certs)))
    (is (= expected
           (map (juxt :path :value)
                (#'rollout/required-logs model step (#'rollout/record-rollouts model step)))))
    (is (:valid (check-logs model step)))
    (is (= (check-logs model step) (check-logs model (update step :rollout dissoc :certificates))))
    (doseq [listed [[] (filterv #(= :logA (first (:path %))) certs)
                    (mapv #(assoc % :value 1) certs)]]
      (let [result (check-logs model (assoc-in zeroed [:rollout :certificates] listed))]
        (is (false? (:valid result)))
        (is (= required (log-paths result)))))
    (testing "Each required log is checked with no certificates"
      (doseq [[path _] expected]
        (let [bad (-> step
                      (assoc-in [:rollout :certificates] [])
                      (assoc-in (into [:rollout] path) 0))
              result (check-logs model bad)]
          (is (false? (:valid result)))
          (is (= [path] (log-paths result))))))
    (testing "A certificate for one cannot certify a false zero log"
      (doseq [path [[:logA 0 0] [:logC 0 0] [:logPred 0 1 0]]]
        (let [bad (-> step
                      (assoc-in [:rollout :certificates] [{:path path :value 1 :l 0}])
                      (assoc-in (into [:rollout] path) 0))]
          (is (= [path] (log-paths (check-logs model bad)))))))
    (testing "An extra path or a false listed value cannot veto a correct log"
      (let [listed [{:path [:logA 0 0] :value 1} {:path [:logPred 0 0 0] :value 0}]]
        (is (= (check-logs model step)
               (check-logs model (assoc-in step [:rollout :certificates] listed))))))))

(deftest missing-and-malformed-logs-name-the-required-entry
  (let [[model step] (checked-fixture)]
    (doseq [path [[:logA 0 0] [:logC 0 0] [:logPred 1 2 1]]
            bad [nil :bad 0.1 []]]
      (let [result (check-logs model (assoc-in step (into [:rollout] path) bad))]
        (is (false? (:valid result)))
        (is (= [path] (log-paths result)))))
    (doseq [key [:logA :logC :logPred] bad [nil :bad {} []]]
      (let [result (check-logs model (assoc-in step [:rollout key] bad))
            expected (count (get-in step [:rollout key]))]
        (is (false? (:valid result)))
        (is (= {:part :malformed-record :field key :path [key]
                :expected expected :recorded (when (vector? bad) (count bad))}
               (first (:errors result))))))
    (is (= [{:part :delta_l_nonneg}]
           (:errors (check-logs model (assoc-in step [:rollout :delta-l] -1)))))))

(deftest zero-and-absent-beliefs-need-no-prediction-log
  (let [input (assoc arithmetic-model :A [[1 0] [0 1]]
                     :B (vec (repeat 2 [[1 0] [0 1]])))
        {:keys [model step]} (first-step input (model/received :said 0))
        emitted (rollout/attach-rollout 8 model step 1 {:n 64 :fuel 8})
        sparse (-> emitted
                   (assoc-in [:belief 1] nil)
                   (assoc-in [:rollout :logPred 1] [[0 0] [0 0] [0 0]])
                   (assoc-in [:rollout :logA 0 1] nil)
                   (assoc-in [:rollout :logA 1 0] nil)
                   (assoc-in [:rollout :logPred 0 1 1] nil)
                   (assoc-in [:rollout :certificates] []))]
    (is (:valid (check-logs model sparse)))
    (is (:valid (check-logs model (assoc-in sparse [:rollout :logPred 0 0] [0 0]))))
    (is (= [:logPred 1] (get-in (check-logs model (assoc-in sparse [:rollout :logPred 1] :unused))
                               [:errors 0 :path])))
    (is (= [[:logC 0 1]]
           (log-paths (check-logs (assoc-in model [:C 0 1] 0) sparse))))))

(deftest direct-handoff-check-owns-its-transition-table
  (let [step (assembled-at switching-model [(model/received :said 0)] 0)
        isolated (rollout/check-handed-valid step 0)]
    (is (= {:valid true :errors []} isolated))
    (reuse/with-rollouts step false
      (fn []
        (let [table (:transitions (var-get #'reuse/*rollouts*))]
          (doseq [matrix (:B step)]
            (.put table matrix {:rows (vec (repeat (count matrix) []))
                                :wide (boolean-array (count matrix))}))
          (is (= isolated (rollout/check-handed-valid step 0))))))))

(deftest preference-logs-use-their-own-time
  ;; QRolloutValid certifies C at every time, including the current time.
  (let [input (assoc arithmetic-model :C [[1/2 1/2] [9/10 1/10] [1/10 9/10]])
        messages (mapv #(model/received :said %) [0 1 0])
        state (reduce (fn [state message] (:state (trial/step 8 state message)))
                      (trial/begin (assoc input :record-options {:n 64 :fuel 8}))
                      messages)
        {:keys [record verdict]} (trial/finish state)]
    (is (= :valid (:run verdict)))
    (is (= (:C input) (get-in record [:step 0 :C])))
    (is (= verdict (trial/check-record record (trial/intended-settings state))))
    (is (= (assoc verdict :settings-source :record) (trial/check-record record)))
    (let [bad (assoc-in record [:logs 0 :logC 0] (get-in record [:logs 0 :logC 1]))
          errors (:errors (trial/check-record bad))]
      (is (= [[:logC 0 0] [:logC 0 1]] (log-paths {:errors errors}))))))

(deftest shared-prefix-preserves-printed-number-classes
  (let [identity [[1 0] [0 1]]
        flip [[0 1] [1 0]]
        model {:horizon 2 :D [1 0] :B [identity flip]
               :A identity :observations [:zero :one]}
        policies [[0 1] [0 0]]
        priors [[1 0] [1N 0N]]]
    (doseq [indices [[0 1] [1 0]]]
      (let [inputs {:step 0 :policy (mapv policies indices) :belief (mapv priors indices)}
            fresh (mapv (fn [i]
                          (let [p (policies i)
                                m (assoc model :D (priors i))]
                            (mapv #(belief/q-rollout-state m p %) [1 2])))
                        indices)]
        (binding [*print-dup* true]
          (is (= (pr-str fresh)
                 (pr-str (mapv :state-rollouts (rollout/record-rollouts model inputs))))))))))

(deftest policy-shape-precedes-rollout-arithmetic
  (let [[model step] (checked-fixture)
        bad {:valid false :errors [{:part :malformed-record :field :policy}]}
        rejected {:status :refused :reason :malformed-record :fields [:policy]
                  :errors (:errors bad)}
        obs [(model/received :said 0)]
        options {:n 64 :fuel 8}]
    (is (:valid (check-logs model step)))
    (doseq [value [7 (apply list (:policy step))]]
      (let [damaged (assoc step :policy value)
            both (assoc-in damaged [:rollout :delta-l] -1)]
        (is (= bad (check-logs model damaged)))
        (is (= bad (check-logs model both)))
        (is (= [:qnovelty/W-index-order]
               (mapv :part (:errors (check-logs model (assoc damaged :W []))))))
        (is (= rejected (rollout/rollout-least-delta model damaged (:rollout step) [] 1)))
        (is (= rejected (rollout/attach-rollout 8 model damaged 1 options)))
        (is (= rejected (rollout/assemble-step 8 model damaged obs options)))
        (is (= rejected (rollout/attach-step-values 8 model damaged obs 1)))))))

(deftest handed-check-rejects-moves-before-indexing-b
  (let [step (assembled-first-step)]
    (is (:valid (rollout/check-handed-valid step 0)))
    (doseq [t [-1 4294967297]]
      (is (= {:valid false :errors [{:part :malformed-record :field :step :t t}]}
             (rollout/check-handed-valid (assoc step :step t) 0))))
    (doseq [move [4294967297 -1 2]]
      (let [damaged (assoc-in step [:policy 0 0] move)
            both (assoc damaged :predictedNext [])
            expected {:valid false :errors [{:part :malformed-record :field :policy
                                             :t 0 :policy 0 :move move}]}]
        (with-redefs [rollout/prepared-push (fn [& _] (throw (AssertionError. "read B")))]
          (is (= expected (rollout/check-handed-valid damaged 0)))
          (is (= expected (rollout/check-handed-valid both 0)))
          (is (= expected (rollout/check-handed-with-matrices damaged 0 {}))))))))

(deftest handover-checks-all-rows-but-needs-no-terminal-move
  (let [step (assembled-first-step)]
    (is (nil? (rollout/move-error (assoc step :step 2) 2)))
    (doseq [[policies index] [[[7] 0] [[[0 0] 7] 1] [[[] [0 0]] 1] [[[0 0] []] 1]]]
      (let [error {:part :malformed-record :field :policy :t 0 :policy index}]
        (is (= {:valid false :errors [error]}
               (rollout/check-handed-valid (assoc step :policy policies) 0)))))))

(deftest missing-distributions-retain-their-named-errors
  (let [step {:beta0 1 :beta 1 :policy [] :E [] :posterior [1] :policyPrior [1]}
        measured {:precision 0 :posterior-odds 0 :prior-odds 0}]
    (doseq [[field part] [[:posterior :posterior_dist] [:policyPrior :prior_dist]]]
      (is (= {:valid false :errors [{:part part}]}
             (rollout/check-posterior-measured (assoc step field nil) 0 measured))))
    (is (= [{:part :posterior_dist} {:part :prior_dist}]
           (:errors (rollout/check-posterior-measured
                     (assoc step :posterior nil :policyPrior []) 0 measured))))))
