(ns futon2.aif.wm.lifecycle-first-step
  "LifecycleFirstStep. One trial over
   the actions of the supplied state, with a separate judged typing step."
  (:require [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.lifecycle-start :as start]))

(def provisional
  "LifecycleFirstStep.Defaults.provisional. Both channels use lowPoint.
   Ordinary typing adequacy is independent of the claim belief.
   Defaults.proposalAdequacy is a separate provisional value for the
   whole split proposal, to be learned from reviewed splits."
  {:instrument {:modality "test" :revision "tool" :code-hash "code" :reliability 9/10}
   :cost {:low 1 :medium 0 :high 0 :over-budget 0}
   :preference (assoc (:preference settings/settings) :owner "joe")
   :threshold {:owner "joe" :value 4/5}
   :adequacy 1/2
   :proposal-adequacy 1/2
   :sources {:instrument "LifecycleTurn.Examples.instrument, LifecycleHole.Examples.firstTyping"
             :cost "LifecycleHoleAttemptCost.lowPoint"
             :preference "LifecycleHoleChoice.pref, LifecycleHoleAttemptModel.provisionalPreference"
             :threshold "LifecycleTurn.Examples.threshold"
             :adequacy "LifecycleHole.Examples.firstTyping"}})

(defn can-work?
  "LifecycleHoleWork.CanWork for typeHole. LifecycleHoleRows.Available
   tests membership and scope. The pinned definition does not inspect needs."
  [rows {:keys [scope hole] :as row}]
  (and (some #(= row %) rows)
       (= :in-scope scope)
       (not= :operator (get-in hole [:resolver :kind]))
       (= :untyped (get-in hole [:typing :kind]))))

(defn actions
  "LifecycleFirstStep.actions and first_actions. The typing proposal is
   supplied only after the decision. Keep one hand-over for all typed rows."
  [{:keys [rows]}]
  (into #{:stop}
        (mapcat (fn [{:keys [scope hole] :as row}]
                  (cond
                    (can-work? rows row) [[:type-hole (:id hole)]]
                    (and (= :in-scope scope) (= :typed (get-in hole [:typing :kind]))) [:hand-over]
                    :else [])))
        rows))

(defn channel
  "LifecycleFirstStep.channel."
  [action]
  (if (= :stop action) :return-to-operator :attempt))

(def states
  [[:holds :probed] [:holds :not-probed] [:fails :probed] [:fails :not-probed]])

(def observations
  (vec (for [value [nil :passing-witness :recorded-mismatch]
             cost [:low :medium :high :over-budget]]
         [value cost])))

(defn instrument-likelihood
  "LifecycleTurn.instrumentLikelihood."
  [instrument truth value]
  (let [p (:reliability instrument)]
    (if (= (= truth :holds) (= value :passing-witness)) p (- 1 p))))

(defn likelihood
  "LifecycleTurnModel.likelihood and LifecycleTurn.adapterLikelihood.
   The probe selects the attempt column. No probe uses the stop column."
  ([state observation]
   {:pre [(vector? state) (vector? observation)]}
   (likelihood state observation {:probed (:cost provisional) :not-probed (:cost provisional)}))
  ([state observation columns]
   {:pre [(vector? state) (vector? observation) (map? columns)]}
   (let [truth (first state)
         probe (second state)
         value (first observation)
         weight (get (get columns probe) (second observation))]
     (case probe
       :probed (if value (*' weight (instrument-likelihood (:instrument provisional) truth value)) 0)
       :not-probed (if value 0 weight)
       0))))

(defn transition
  "LifecycleTurnModel.transition. Probe status changes, truth stays fixed."
  [action [truth _] next-state]
  (if (= next-state [truth (if (= :attempt (channel action)) :probed :not-probed)]) 1 0))

(defn initial
  "LifecycleTurnModel.initial on the adequacy prior."
  [belief [truth probe]]
  (cond
    (= :probed probe) 0
    (= :holds truth) belief
    :else (- 1 belief)))

(def ^:private fuel 12)

(defn transition-matrix
  "LifecycleTurnModel.transition, one distribution per source state."
  [action]
  (mapv (fn [s] (mapv #(transition action s %) states)) states))

(defn- likelihood-row [state columns]
  {:pre [(vector? state) (map? columns)]}
  (let [i 0]
    ^{:decreases (-' (count observations) i)}
    (loop [i i row []]
      (if (= i (count observations))
        row
        (recur (inc' i) (conj row (likelihood state (get observations i) columns)))))))

(defn- likelihood-matrix [columns]
  {:pre [(map? columns)]}
  (let [i 0]
    ^{:decreases (-' (count states) i)}
    (loop [i i matrix []]
      (if (= i (count states))
        matrix
        (recur (inc' i) (conj matrix (likelihood-row (get states i) columns)))))))

(defn- policy [i]
  {:pre [(integer? i)]}
  [i])

(defn trial-model
  "LifecycleTurnModel.trial. The three-argument typing trial keeps
   lowPoint. A hole trial supplies both cost columns for the same menu
   and may supply a preference in this model’s observation order."
  ([offered transitions belief]
   {:pre [(vector? offered) (vector? transitions)]}
   (trial-model offered transitions belief {:probed (:cost provisional) :not-probed (:cost provisional)}))
  ([offered transitions belief columns]
   {:pre [(vector? offered) (vector? transitions) (map? columns)]}
   (trial-model offered transitions belief columns (settings/preference observations)))
  ([offered transitions belief columns preference]
   {:pre [(vector? offered) (vector? transitions) (map? columns) (vector? preference)]}
   {:states states :observations observations :actions offered
    :A (likelihood-matrix columns)
    :B transitions :D [(initial belief (get states 0)) (initial belief (get states 1))
                        (initial belief (get states 2)) (initial belief (get states 3))]
    :C [preference preference] :preference-extension :repeat-last
    :E {:policies (mapv policy (range (count offered))) :weights (vec (repeat (count offered) 1))}
    :horizon 1 :beta-prior 1 :delta-beta 0 :record-options {:fuel fuel :n 256}}))

(defn- recorded-settings [model]
  {:pre [(map? model)]}
  (let [masses (get (:C model) 0)
        starting (dissoc provisional :proposal-adequacy)]
    (if (= masses (settings/preference observations))
      starting
      (assoc (assoc starting :preference {:source :learned :masses masses})
             :sources (assoc (:sources starting) :preference "LifecyclePreferenceTable.Readout.preference")))))

(defn first-step
  "LifecycleFirstStep.base, firstStep and projection."
  [state]
  (let [offered (vec (sort-by pr-str (actions state)))]
    (trial-model offered (mapv transition-matrix offered) (:adequacy provisional))))

(defn run-trial
  "LifecycleFirstStep.obs, G, free, policyG, mass and selected. Read the
   no-verdict low-cost cell, then seal the horizon with the same observation.
   Selects permits equal leaders, so retain every certified maximum."
  [model]
  (let [offered (:actions model)
        obs {:kind :said :value 0}
        started (engine/begin model)
        first-turn (if (:reason started) started (engine/step fuel started obs))
        active (:state first-turn)
        last-turn (if (:reason first-turn) first-turn (engine/step fuel active obs))
        finished (if (:reason last-turn) last-turn (engine/finish (:state last-turn)))
        selection (:action active)]
    (if (= :valid (get-in finished [:verdict :run]))
      {:provisional (recorded-settings model)
       :actions (mapv (fn [action g f mass]
                        {:action action :g (select-keys g [:lo :hi]) :f (:value f) :mass mass})
                      offered (:G active) (get-in finished [:record :step 0 :F])
                      (:masses selection))
       :selected (case (:status selection)
                   :selected (offered (:action selection))
                   :selected-tied (set (map offered (:actions selection))))
       :trial (:record finished) :certificate (:verdict finished)}
      {:refusal [:trial (or (:reason finished) :invalid-certificate)]})))

(defn settings-for
  "Normalize the intended model in the same way as the run."
  [model]
  {:pre []}
  (cond
    (not (map? model)) {:refusal :invalid-model}
    (:refusal model) model
    (:error model) {:refusal (:error model)}
    :else (let [started (engine/begin model)]
            (if (= :ok (:status started))
              (engine/intended-settings started)
              {:refusal (:reason started)}))))

(defn checkable-record?
  "The engine's supplied-settings entry needs a map. These trials also
   require a present first step."
  [record]
  {:pre []}
  (and (map? record) (vector? (:step record)) (map? (get (:step record) 0))))

(defn- decide-on [state model]
  {:pre [(map? state) (map? model)]}
  (let [result (run-trial model)]
    (if (:refusal result) result (assoc result :state state))))

(defn decide
  "Run the first-step model and retain the state for replay."
  [state]
  {:pre [(map? state)]}
  (decide-on state (first-step state)))

(defn- decision-differences [expected result fields i differences]
  {:pre [(map? expected) (map? result) (vector? fields) (integer? i)
         (<= 0 i) (<= i (count fields)) (set? differences)]
   :decreases (-' (count fields) i)}
  (if (= i (count fields))
    differences
    (let [field (get fields i)]
      (recur expected result fields (inc' i)
             (if (= (get result field) (get expected field))
               differences
               (conj differences field))))))

(defn decision-failures
  "Fields differing from the independently replayed lifecycle decision."
  [expected result]
  {:pre [(map? expected) (or (map? result) (nil? result))]}
  (decision-differences expected (or result {}) (into (vec (keys expected)) (keys result)) 0 #{}))

(defn check
  "Verify the decision for the caller's starting state."
  [state result]
  {:pre [(map? state) (map? result)]}
  (let [model (first-step state)
        expected (decide-on state model)
        failures (decision-failures expected result)
        record (:trial result)
        settings (settings-for model)
        valid? (and (checkable-record? record) (nil? (:refusal settings))
                    (= :valid (:run (engine/check-record record settings)))
                    (empty? failures) (not (:refusal expected)))]
    {:valid? (boolean valid?) :failures failures}))

(defn independent?
  "LifecycleTurn.JudgeIndependent on a well-formed observation."
  [{:keys [author judge evidence]}]
  (and (not= author judge)
       (vector? evidence)
       (#{:independent-replay :external-judgment} (first evidence))))

(defn- observation-error
  "LifecycleHole.TypingObservation.ValidFor and LifecycleTurn.JudgeIndependent."
  [before {:keys [proposal verdict evidence pattern]}]
  (let [{:keys [author judge hole-id value instrument]} evidence
        provenance (:evidence evidence)
        [_ receipt] (when (vector? provenance) provenance)]
    (cond
      (and (map? evidence) (contains? evidence :cost)) :observation-cost-label
      (not (string? proposal)) :invalid-proposal
      (not (and (vector? pattern) (= 2 (count pattern)) (every? string? pattern)))
      :invalid-pattern
      (not (#{:adequate :inadequate} verdict)) :invalid-verdict
      (not (independent? evidence))
      :independent-judge-required
      (not (and (= 2 (count provenance)) (string? author) (string? judge) (string? receipt)
                (string? (:artifact-revision evidence))
                (= #{:hole-id :instrument :value :artifact-revision :author :judge :evidence}
                   (set (keys evidence)))))
      :invalid-evidence
      (not= (:id before) hole-id) :wrong-hole
      (not= value (if (= :adequate verdict) :passing-witness :recorded-mismatch)) :verdict-mismatch
      (not= instrument (:instrument provisional)) :wrong-instrument
      (= :filled (get-in before [:typing :kind])) :filled-hole)))

(defn entry
  "LifecycleFirstStep.entry and judged. Construct LifecycleHole.TypingBreadcrumb.Valid
   using TypingBeliefUpdate and LifecycleTurn.bayesClaim. The prior and instrument
   are fixed by Defaults.provisional and every permitted observation has positive mass."
  [before observation]
  (if-let [error (observation-error before observation)]
    {:refusal error}
    (let [{:keys [instrument value]} (:evidence observation)
          {:keys [adequacy threshold]} provisional
          yes (* adequacy (instrument-likelihood instrument :holds value))
          no (* (- 1 adequacy) (instrument-likelihood instrument :fails value))
          posterior (/ yes (+ yes no))
          after (if (<= (:value threshold) posterior)
                  (assoc before :typing {:kind :typed :statement (:proposal observation)})
                  before)]
      {:before before :observation observation :prior-adequate adequacy
       :posterior-adequate posterior :threshold threshold :after after})))

(defn record
  "LifecycleFirstStep.record, strict, typed_then and rejected_then.
   Only a fresh start can take this step. Return :state and :breadcrumbs.
   LifecycleClick.Saved carries :mission and :trail between clicks."
  [input state observation]
  (if (or (:refusal state) (not= state (start/start input)))
    {:refusal :not-fresh-start}
    (let [crumb (entry (get-in state [:rows 0 :hole]) observation)]
      (if (:refusal crumb)
        crumb
        {:state (assoc-in state [:rows 0 :hole] (:after crumb))
         :breadcrumbs [crumb]}))))
