(ns futon2.aif.wm-profile
  "Executable Clojure carrier for the War Machine application profile in
  DarkTower.WarMachine.ActiveInferenceProfile.  This namespace validates the
  adapter topology and coupling; it does not claim that a live click produced
  the carrier."
  (:require [clojure.string :as str]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def schema :wm/active-inference-profile-v1)
(def layers [:task-selection :cascade-construction :action-selection])
(def edges [[:task-selection :cascade-construction]
            [:cascade-construction :action-selection]])

(defn- pin? [x]
  (and (string? x) (not (str/blank? x))))

(declare check)

(def required-receipt-fields
  {:task-trial [:selected :counts-pin :temperature-pin :witness-pin]
   :planning-trial [:task :selected-cascade :counts-pin :temperature-pin :witness-pin]
   :action-trial [:task :cascade :selected-policy :generated-policies :process-pin]
   :authority [:lean-revision :hazel-engine-revision :hazel-rooms-revision]})

(defn receipt-gaps
  "Name every absent field that prevents assembly of the complete profile.
  This is a producer diagnostic, not a defaulting adapter: empty collections,
  blank pins and absent values remain gaps."
  [receipts]
  (vec
   (for [[section fields] required-receipt-fields
         field fields
         :let [value (get-in receipts [section field])]
         :when (or (nil? value)
                   (and (string? value) (str/blank? value))
                   (and (coll? value) (empty? value)))]
     [section field])))

(defn assemble!
  "Assemble the WM adapter carrier from three already-recorded trial receipts.
  No value is inferred or defaulted here: each layer producer must supply its
  selected identity, preserved AIF projections, and source pins.  The returned
  value has passed `check`; otherwise assembly refuses with the failed clauses."
  [{:keys [task-trial planning-trial action-trial authority provenance]}]
  (let [input {:task-trial task-trial :planning-trial planning-trial
               :action-trial action-trial :authority authority}
        gaps (receipt-gaps input)
        _ (when (seq gaps)
            (throw (ex-info "War Machine profile receipts incomplete"
                            {:kind :wm-profile/incomplete-receipts
                             :gaps gaps})))
        carrier {:schema/id schema
                 :layers layers
                 :direct-edges edges
                 :task {:selected (:selected task-trial)
                        :counts-pin (:counts-pin task-trial)
                        :temperature-pin (:temperature-pin task-trial)
                        :witness-pin (:witness-pin task-trial)}
                 :planning {:task (:task planning-trial)
                            :selected-cascade (:selected-cascade planning-trial)
                            :counts-pin (:counts-pin planning-trial)
                            :temperature-pin (:temperature-pin planning-trial)
                            :witness-pin (:witness-pin planning-trial)}
                 :action {:task (:task action-trial)
                          :cascade (:cascade action-trial)
                          :selected-policy (:selected-policy action-trial)
                          :generated-policies (:generated-policies action-trial)
                          :process-pin (:process-pin action-trial)}
                 :authority authority
                 :provenance provenance}
        result (check carrier)]
    (when-not (:valid? result)
      (throw (ex-info "War Machine profile carrier assembly refused"
                      {:kind :wm-profile/invalid-carrier
                       :check result})))
    carrier))

(defn assemble-from-layer-trials!
  "Join three `wm-layer-trial` receipts into the exact WM profile carrier.

  Coupling identities are read from the preceding trial's selected value;
  callers cannot supply parallel task/cascade identities.  The action roster
  is the action trial's finite candidate inventory, so its selected policy is
  checked against exactly that generated set by `assemble!`."
  [{:keys [task-trial planning-trial action-trial authority provenance]}]
  (doseq [[role receipt] [[:task-selection task-trial]
                          [:cascade-construction planning-trial]
                          [:action-selection action-trial]]]
    (when-not (and (= :wm/finite-layer-trial-v1 (:schema receipt))
                   (= role (:role receipt)))
      (throw (ex-info "War Machine layer trial role mismatch"
                      {:kind :wm-profile/layer-trial-role-mismatch
                       :expected role :receipt receipt}))))
  (assemble!
   {:task-trial {:selected (:selected task-trial)
                 :counts-pin (:counts-pin task-trial)
                 :temperature-pin (:temperature-pin task-trial)
                 :witness-pin (:witness-pin task-trial)}
    :planning-trial {:task (:selected task-trial)
                     :selected-cascade (:selected planning-trial)
                     :counts-pin (:counts-pin planning-trial)
                     :temperature-pin (:temperature-pin planning-trial)
                     :witness-pin (:witness-pin planning-trial)}
    :action-trial {:task (:selected task-trial)
                   :cascade (:selected planning-trial)
                   :selected-policy (:selected action-trial)
                   :generated-policies (set (:candidate-ids action-trial))
                   :process-pin (:witness-pin action-trial)}
    :authority authority
    :provenance provenance}))

(defn check
  "Return a clause tree.  `:valid?` is true only for the exact three-layer
  topology, preserved projection pins, and an action policy generated by the
  selected cascade."
  [p]
  (let [task (:task p)
        planning (:planning p)
        action (:action p)
        projection-pins [(:counts-pin task) (:temperature-pin task) (:witness-pin task)
                         (:counts-pin planning) (:temperature-pin planning)
                         (:witness-pin planning) (:process-pin action)]
        clauses
        {:schema (= schema (:schema/id p))
         :exact-layer-inventory (= layers (:layers p))
         :exact-conditioning-edges (= edges (:direct-edges p))
         :task-to-planning (= (:selected task) (:task planning))
         :planning-to-action-task (= (:task planning) (:task action))
         :selected-cascade-enacted (= (:selected-cascade planning) (:cascade action))
         :action-policy-generated (contains? (set (:generated-policies action))
                                             (:selected-policy action))
         :aif-projections-pinned (every? pin? projection-pins)
         :authority-pinned (and (pin? (get-in p [:authority :lean-revision]))
                                (pin? (get-in p [:authority :hazel-engine-revision]))
                                (pin? (get-in p [:authority :hazel-rooms-revision])))
         :provenance-pinned (boolean
                             (and (map? (:provenance p))
                                  (seq (:provenance p))
                                  (every? pin? (vals (:provenance p)))))}]
    {:schema/id :wm/active-inference-profile-check-v1
     :valid? (every? true? (vals clauses))
     :clauses clauses}))

(defn authorize-effect!
  "Run EFFECT only after PROFILE passes the complete WM adapter check.

  This is the fail-closed boundary intended for the canonical runner's first
  external effect.  Absence is distinct from an invalid carrier, and neither
  case calls EFFECT.  The caller remains responsible for producing PROFILE
  from the three real trial receipts; this function never fills missing data."
  [profile effect]
  (when-not (fn? effect)
    (throw (ex-info "War Machine effect port is not callable"
                    {:kind :wm-profile/effect-port-invalid})))
  (when-not profile
    (throw (ex-info "War Machine profile carrier absent before effect"
                    {:kind :wm-profile/carrier-absent-before-effect})))
  (let [result (check profile)]
    (when-not (:valid? result)
      (throw (ex-info "War Machine profile carrier invalid before effect"
                      {:kind :wm-profile/carrier-invalid-before-effect
                       :check result})))
    (effect)))
