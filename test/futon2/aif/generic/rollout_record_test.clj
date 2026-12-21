(ns futon2.aif.generic.rollout-record-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.logcert :as logcert]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.rollout-record :as rollout]
            [futon2.aif.generic.trial :as trial]))

(def arithmetic-model
  {:states [:s0 :s1] :observations [:o0 :o1] :actions [:u0 :u1]
   :A [[9/10 1/10] [1/5 4/5]]
   :B [[[4/5 1/5] [1/10 9/10]] [[1/5 4/5] [9/10 1/10]]]
   :D [3/4 1/4] :C [[9/10 1/10] [9/10 1/10] [9/10 1/10]]
   :E {:policies [[0 0] [0 1] [1 0] [1 1]] :weights [1 1 1 1]}
   :beta-prior 1 :novelty [[0 0] [0 0]]
   :horizon 2 :preference-extension :repeat-last})

(def nonsquare-model
  {:states [0 1] :observations [0 1 2] :actions [0 1]
   :A [[1/2 1/4 1/4] [1/10 1/5 7/10]]
   :B [[[4/5 1/5] [1/10 9/10]] [[1/5 4/5] [9/10 1/10]]]
   :D [3/5 2/5] :C [[1/3 1/3 1/3] [1/2 1/4 1/4] [1/5 1/5 3/5]]
   :E {:policies [[0 0] [0 1] [1 0] [1 1]] :weights [1 1 1 1]}
   :beta-prior 1 :novelty [[1 0] [0 2] [3 1]] :horizon 2
   :preference-extension :repeat-last})

(defn- first-step [input received]
  (let [state (:state (trial/step 8 (trial/begin input) received))]
    {:model (:model state) :step (get-in state [:record :step 0])}))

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
