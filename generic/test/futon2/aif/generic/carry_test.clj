(ns futon2.aif.generic.carry-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.carry :as carry]
            [futon2.aif.generic.run-record-test :as fixture]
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
