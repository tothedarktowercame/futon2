(ns futon2.aif.wm.lifecycle-hole-return-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.trial :as trial]
            [futon2.aif.wm.lifecycle-claim-belief :as claim]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-hole-enaction :as enaction]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as fixture]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-hole-observation-test :as copies]
            [futon2.aif.wm.lifecycle-hole-step :as step]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]
            [futon2.aif.wm.plan-ascent :as ascent]))

(def cases [[0 :low 8] [60000 :medium 9] [300000 :high 10] [2000000 :over-budget 11]])

(defn receipt [total]
  (assoc-in fixture/return-receipt [:tokens :author] total))

(defn with-return [f]
  (copies/with-dispatch
    (fn [table pin attempt]
      (let [habit fixture/only-return
            decision (choice/choice table pin habit (:columns (choice/replay table nil)))
            record (assoc (dispatch/dispatch table pin habit decision "plan") :handed habit)]
        (f table pin attempt decision record)))))

(deftest measured-return-continues-the-kept-trial
  (with-return
    (fn [table pin _ decision record]
      (doseq [[total bucket index] cases]
        (testing (str bucket)
          (let [input (receipt total)
                checked (observation/read-return table pin record input)
                engine-step trial/step
                calls (atom [])
                result (with-redefs [trial/step (fn [fuel active received]
                                                  (swap! calls conj [active received])
                                                  (engine-step fuel active received))]
                         (step/observe-and-finish decision checked))]
            (is (= {:status :ok :receipt input :tokens (:tokens input)
                    :cell [nil bucket] :index index} checked))
            (is (= {:table table :pin pin :dispatch record} (::observation/source (meta checked))))
            (is (= 21/92 (get-in decision [:models #{} :predicted index])))
            (is (= 1 (count @calls)))
            (is (identical? (:trial decision) (ffirst @calls)))
            (is (= {:kind :said :value index} (second (first @calls))))
            (is (= #{} (:enacted result)))
            (is (= [{:kind :nothing} {:kind :said :value index}] (get-in result [:record :rcv])))
            (is (= (assoc (vec (repeat 12 0)) index 1)
                   (ascent/cell-marginal (get-in decision [:trial :model])
                                         (get-in result [:record :step 1 :stateEstimate]))))))))))

(defn refusals [table pin attempt record]
  (let [r (receipt 0)]
    (mapv (fn [[reason dispatch input]]
            [reason (observation/read-return table pin dispatch input)])
          [[:invalid-tokens record nil]
           [:invalid-tokens record {}]
           [:invalid-tokens record (update r :tokens dissoc :judge)]
           [:invalid-tokens record (assoc-in r [:tokens :author] -1)]
           [:supplied-cost record (assoc r :cost :low)]
           [:supplied-cost record {:cost :low}]
           [:not-a-return attempt r]
           [:no-handed-habit (dissoc record :handed) r]
           [:invalid-dispatch (assoc record :worker "worker") r]
           [:invalid-dispatch (assoc record :unit 42) r]
           [:invalid-dispatch (assoc record :judge "judge") r]
           [:invalid-dispatch (assoc record :recipient [:worker "worker"]) r]
           [:invalid-dispatch (assoc record :selected #{:nine}) r]
           [:return-has-verdict-fields record fixture/passing]])))

(deftest return-refusals-and-source-binding
  (with-return
    (fn [table pin attempt decision record]
      (doseq [[reason result] (refusals table pin attempt record)]
        (is (= {:status :refused :reason reason} result))
        (is (identical? result (step/observe-and-finish decision result))))
      (doseq [field [:hole-id :author :worker :verdict :value :judge :instrument :evidence :artifact-revision]]
        (is (= :return-has-verdict-fields
               (:reason (observation/read-return table pin record (assoc (receipt 0) field nil))))))
      (let [checked (observation/read-return table pin record (receipt 60000))
            attempted (choice/choice table pin fixture/nine (:columns (choice/replay table nil)))
            judged (observation/read-observation table pin attempt fixture/passing)]
        (is (= :return-has-no-observation
               (:reason (observation/read-observation table pin record fixture/passing))))
        (is (= :stale-decision (:reason (step/observe-and-finish attempted checked))))
        (is (= :stale-decision (:reason (step/observe-and-finish decision judged))))
        (doseq [bad [(receipt 60000) (with-meta checked nil) (assoc checked :index 8)
                     (assoc checked :cell [nil :low]) (assoc checked :receipt (receipt 0))
                     (assoc checked :tokens (:tokens (receipt 0)))]]
          (is (= :unchecked-observation (:reason (step/observe-and-finish decision bad)))))))))

(deftest return-preserves-every-prior
  (with-return
    (fn [table pin attempt _ record]
      (let [priors {"A4" 3/4 "A9" 1/4}]
        (doseq [[total bucket _] cases]
          (let [checked (observation/read-return table pin record (receipt total))
                mass (get-in provisional/settings [:cost-mass bucket])
                ;; LifecycleNoVerdictBelief.agrees, notProbed branch.
                expected (into {} (for [[id q] priors]
                                    [id (/ (* mass q) (+ (* mass q) (* mass (- 1 q))))]))
                result (claim/claim-unchanged priors checked)]
            (is (= {:status :ok :prior priors :posterior expected} result))
            (is (claim/claim-transition? priors expected checked))
            (is (false? (claim/claim-transition? priors (assoc expected "A9" 1/2) checked)))
            (is (false? (claim/claim-transition? priors (dissoc expected "A4") checked)))
            (is (= :invalid-hole-belief (:reason (claim/claim-unchanged {"A4" 2} checked))))
            (doseq [bad [(with-meta checked nil) (assoc checked :index 0)
                         (observation/read-observation table pin attempt fixture/passing)]]
              (is (= :unchecked-observation (:reason (claim/claim-unchanged priors bad))))
              (is (false? (claim/claim-transition? priors priors bad))))))))))

(deftest zero-cost-mass-refused-before-the-floor
  (with-return
    (fn [table pin attempt decision record]
      (let [input (receipt 60000)
            checked (observation/read-return table pin record input)
            refusal {:status :refused :reason :impossible-cost-cell}
            invalid (assoc provisional/settings :cost-mass
                           {:low 1/2 :medium 0 :high 1/4 :over-budget 1/4})]
        (with-redefs [provisional/settings invalid]
          (is (= refusal (observation/read-return table pin record input)))
          (is (= refusal (observation/read-return table pin record (receipt 0))))
          (is (= refusal (observation/read-observation table pin attempt fixture/passing)))
          (is (= refusal (step/observe-and-finish decision checked)))
          (is (= refusal (enaction/select-dispatch table pin fixture/only-return "plan" nil)))
          (is (= refusal (try (choice/choice table pin fixture/only-return (:columns decision))
                              (catch clojure.lang.ExceptionInfo e (ex-data e)))))
          (is (= refusal (try (choice/attempt {:id "A4" :belief 3/4} (get-in decision [:columns #{"A4"}]))
                              (catch clojure.lang.ExceptionInfo e (ex-data e))))))))))
