(ns futon2.aif.generic.carry
  "Build a standalone counted trial input from an in-process finish receipt.")

(def ^:private rate-fields
  [[:eta-a :etaA] [:eta-c :etaC] [:eta-e :etaE]
   [:omega-a :omegaA] [:omega-c :omegaC] [:omega-d :omegaD] [:omega-e :omegaE]])

(def ^:private layout-fields
  [:states :observations :actions :horizon :policy-order :epoch])

(def ^:private setting-fields
  (into (set layout-fields) [:rates :stop-test :handed-D]))

(defn- refuse [reason field]
  {:status :refused :reason reason :field field})

(defn- same-exact? [expected actual]
  (and (or (integer? actual) (ratio? actual)) (= expected actual)))

(defn successor-input
  "Given the actual in-process trial/finish result and explicit next settings,
  return {:status :ok :input begin-input} or a typed refusal. The settings map
  must declare :states, :observations, :actions, :horizon, :policy-order, :epoch
  (nil for an unnamed epoch), :rates, and :stop-test (nil when disabled).
  Read predecessor config from the stopped state's model and trial fields.
  Trust finish's two verdicts for the record it retained by reference in the
  stopped state; this is not a verifier for external or reconstructed maps.

  DarkTower/AIF/RationalCheckLevels.lean:138–165, mathlib4 darktower 934c682279
  (QTrialRecord.QCarries, QCarries.sound):
  - record.wholeCounts.aAfter/cAfter -> input.counts.a/c -> next aBefore/cBefore;
  - record.dAfter/eAfter -> input.counts.d/e -> next dBefore/eBefore;
  - record.etaA/etaC/etaE and omegaA/omegaC/omegaD/omegaE -> input.rates
    :eta-a/:eta-c/:eta-e and :omega-a/:omega-c/:omega-d/:omega-e;
  - record.testBound -> input.stop-test.bound (disabled sentinel -1).
  - Lean's shared nP/nS/nO/nU/H are the sizes of policy-order/states/
    observations/actions and horizon. Equal ordered labels, enumeration and
    epoch are additional adapter rules, not Lean equalities.

  Likewise retaining B (:carry/b :fixed-reduction), :novelty, :beta-prior,
  numeric budgets (:delta-beta, :record-options), and the stopping-rule config
  are adapter rules, not QCarries fields. No caller-supplied :counts or A/C/D/E
  overrides. A predecessor's handed D is never inherited. An optional
  settings :handed-D is the upper level's prior for this trial (the D link
  of a level record, recorded as QTrialRecord.dHanded); it replaces only the
  step prior D, while the carried d counts remain dBefore, so QCarries is
  unaffected. Without it the successor derives D from raw d.
  trial/begin delegates count-to-model conversion to model-from-counts.
  This constructs the candidate input; it does not check a successor record."
  [{:keys [record verdict state]} settings]
  (let [model (:model state)
        whole (:wholeCounts record)
        counts {:a (:aAfter whole) :c (:cAfter whole)
                :d (:dAfter record) :e (:eAfter record)}
        rates (:rates settings)
        stop-test (:stop-test settings)
        bound (if (nil? stop-test) -1 (:bound stop-test))]
    (cond
      (not (and (= :stopped (:phase state)) (map? record)
                (identical? record (:record state)) (integer? (:stop record))))
      (refuse :not-finish-result :record)

      (not (and (map? (:counts-source state)) (every? vector? (vals counts))))
      (refuse :not-counted :wholeCounts)

      (not= :valid (:run verdict))
      (refuse :invalid-verdict :run)

      (not= :valid (get-in verdict [:counts :QCountsValid]))
      (refuse :invalid-verdict :QCountsValid)

      (not (map? settings))
      (refuse :invalid-settings :settings)

      :else
      (or (some #(when (contains? settings %) (refuse :count-override %))
                [:counts :A :C :D :E])
          (some #(when-not (contains? setting-fields %) (refuse :unsupported-setting %))
                (keys settings))
          (some #(when-not (and (contains? settings %) (= (get model %) (get settings %)))
                   (refuse :layout-mismatch %))
                layout-fields)
          (when-not (and (map? rates) (= (set (map first rate-fields)) (set (keys rates))))
            (refuse :invalid-settings :rates))
          (some (fn [[setting field]]
                  (when-not (same-exact? (get record field) (get rates setting))
                    (refuse :rate-mismatch setting)))
                rate-fields)
          (when-not (and (contains? settings :stop-test)
                         (same-exact? (:testBound record) bound))
            (refuse :bound-mismatch :testBound))
          (when-not (= (:stop-test state) stop-test)
            (refuse :stopping-rule-mismatch :stop-test))
          {:status :ok
           :input (merge (select-keys model (conj layout-fields :B :novelty :beta-prior
                                                :preference-extension))
                         (select-keys state [:delta-beta :record-options :stop-test])
                         {:counts counts
                          :epoch (:epoch settings)
                          :rates (into {} (map (fn [[setting field]] [setting (get record field)]))
                                       rate-fields)
                          :carry/b :fixed-reduction}
                         (when (contains? settings :handed-D)
                           {:handed-D (:handed-D settings)}))}))))
