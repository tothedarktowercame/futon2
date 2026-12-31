(ns futon2.aif.wm.plan-typing-choice
  "SituatedTypingChoice at horizon two. The supplied reader has :fit
   (index, fit bit) and :review (square set, hidden pair) distributions.
   The fit prior is a function of the bit map. The outcome is a pair of
   a situated observation and an optional adequacy verdict."
  (:require [clojure.set :as set]
            [futon2.aif.generic.action :as action]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.model :as generic]
            [futon2.aif.generic.rollout-record :as rollout]
            [futon2.aif.generic.run-record :as run-record]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.plan-habit :as habit]
            [futon2.aif.wm.plan-observation :as observation]
            [futon2.aif.wm.plan-preference :as preference]
            [futon2.aif.wm.plan-situated-model :as situated]))

(def ^:private horizon (get-in settings/settings [:plan :T2]))
(def ^:private fuel 12)
(def ^:private adequacy-values [nil :adequate :inadequate])

(def reader
  "SituatedTypingChoice.Example.reader. Both channels always report fits."
  {:fit (fn [_ _] {:fits 1}) :review (fn [_ _] {:fits 1})})

(defn settled
  "Example.settled. The point at the all-true fit assignment."
  [bits]
  (if (every? true? (vals bits)) 1 0))

(defn uniform
  "Example.prior on all fit assignments."
  [bits]
  (/ 1 (reduce *' 1 (repeat (count bits) 2))))

(defn good?
  "LifecycleFirstFit.good. Eligible indices must have distinct rows and
   distinct THEN sets. Shared facts are allowed."
  [catalogue eligibility squares joinings]
  (let [entries (map catalogue squares)]
    (and (empty? joinings)
         (every? #(empty? (:failed (eligibility %))) squares)
         (= (count squares) (count (set (map :row-id entries)))
            (count (set (map #(get-in % [:square :then]) entries)))))))

(defn- stay
  "SituatedTypingChoice.stay. The finish is the point at the start."
  [_ start]
  {start 1})

(defn- assignments [ids]
  (reduce (fn [maps i]
            (vec (for [m maps, bit [false true]] (assoc m i bit))))
          [{}] ids))

(defn- states
  "Example.mass and ClosedTrial.Closed. Close the build under every move,
   including masked ones. Hidden bits stay fixed. Retain all adequacy
   assignments and precisely the fit assignments with positive mass."
  [facts squares start prior]
  (let [base (situated/closed-states {:facts facts :squares squares :sigma0 start
                                      :q stay :capacity Long/MAX_VALUE})
        ids (keys squares)
        adequate (assignments ids)]
    (vec (for [s base :when (pos? (prior (:hidden s)))
               bits adequate]
           (assoc s :adequacy bits)))))

(defn- mass
  "Example.mass at the initial build. Adequacy bits are independent."
  [prior {:keys [partial hidden adequacy]}]
  (if (= partial observation/partial-start)
    (* (prior hidden) (reduce * 1 (repeat (count adequacy) (:adequacy step/provisional))))
    0))

(defn- transitions
  "SituatedTypingChoice.extend. Stay fixes both fact coordinates, and the
   partial build follows CascadeBuild.step without changing either bit map."
  [states moves]
  (let [index (zipmap states (range))
        zero-row (vec (repeat (count states) 0))]
    (mapv (fn [move]
            (mapv (fn [s]
                    (let [next (update s :partial #(observation/step move %))]
                      (assoc zero-row (index next) 1)))
                  states))
          moves)))

(defn adequacy
  "SituatedTypingChoice.adequacy and channelValues. Only the last added
   square has a due judgment."
  [{:keys [partial adequacy]}]
  (if-let [i (:last partial)]
    (let [truth (if (adequacy i) :holds :fails)
          instrument (:instrument step/provisional)]
      {:adequate (step/instrument-likelihood instrument truth :passing-witness)
       :inadequate (step/instrument-likelihood instrument truth :recorded-mismatch)})
    {nil 1}))

(defn- emissions
  "SituatedTypingChoice.likelihood. Enumerate the support of the product
   of situatedOpenA and the independent adequacy channel."
  [{:keys [fit review]} {:keys [start partial hidden] :as state}]
  (let [i (:last partial)
        fits (if (observation/fit-due? partial) (fit i (hidden i)) {nil 1})
        reviews (if (observation/review-due? partial)
                  (review (:squares partial) [hidden (:adequacy state)]) {nil 1})
        readers {:fit (constantly fits) :review (constantly reviews)}]
    (into {} (for [v (keys fits), w (keys reviews), [d p] (adequacy state)
                   :let [outcome (observation/observation start partial v w)
                         probability (* (observation/situated-open-a readers state outcome) p)]
                   :when (pos? probability)]
               [[outcome d] probability]))))

(defn- full-price
  "SituatedTypingChoice.preference and Example.price. Count the full
   alphabet without allocating it. Every visible start has equal numbers
   of builds and verdict combinations. Exactly 2^(|V|-|wanted|) starts
   contain the wanted set."
  [facts squares wanted start]
  (let [total (*' (count adequacy-values) (:outcomes (situated/space-counts facts squares)))
        high-count (/ total (reduce *' 1 (repeat (count wanted) 2)))
        weight #(preference/plan-preference wanted {:snapshot [% nil]})
        low (weight #{})
        high (weight facts)]
    (/ (weight start) (+ (* high-count high) (* (- total high-count) low)))))

(defn- domain
  "Include every supplied fact, also those mentioned only in THEN."
  [{:keys [mission catalogue wanted facts]}]
  (reduce set/union (set/union facts wanted (:stated mission))
          (concat (vals (:want-of mission)) (mapcat #(vals (:square %)) catalogue))))

(defn model
  "SituatedTypingChoice.Example.model and trial, restricted by ClosedTrial.
   The optional second argument :full keeps the entire observation alphabet
   for small controls. The default retains only positive emissions."
  ([input] (model input :kept))
  ([{:keys [mission text trail catalogue wanted reader prior] :as input} alphabet]
   (let [indices (vec (range (count catalogue)))
         entries (vec catalogue)
         eligibility (mapv #(fit/eligibility mission text trail %) entries)
         error (first (filter :error eligibility))]
     (if error
       error
       (let [facts (domain input)
             squares (zipmap indices entries)
             start (fit/facts mission)
             moves (conj (mapv #(vector :add-square %) indices) [:hand-over])
             plans (habit/policies indices [] horizon)
             weights (habit/build-habit indices [] horizon (partial good? entries eligibility)
                                        (settings/uniform-e0 plans))
             states (states facts squares start prior)
             rows (mapv #(emissions reader %) states)
             outcomes (if (= :full alphabet)
                        (vec (for [o (situated/outcomes facts squares), d adequacy-values] [o d]))
                        (vec (distinct (mapcat keys rows))))
             price (full-price facts squares wanted start)
             retained (if (= :full alphabet) 1 (* price (count outcomes)))
             c (if (= :full alphabet)
                 (let [base (preference/canonical-plan wanted (situated/outcomes facts squares))]
                   (mapv #(/ (base (first %)) (count adequacy-values)) outcomes))
                 (vec (repeat (count outcomes) (/ price retained))))]
         {:states states :observations outcomes :actions moves
          :A (mapv (fn [row] (mapv #(get row % 0) outcomes)) rows)
          :B (transitions states moves) :D (mapv #(mass prior %) states)
          :C (vec (repeat (inc horizon) c)) :preference-extension :repeat-last
          :E {:policies (generic/enumerate-policies moves horizon) :weights (mapv weights plans)}
          :plans plans :eligibility eligibility :price price :retained-mass retained
          :horizon horizon :beta-prior (get-in settings/settings [:plan :beta2-prior])
          :delta-beta (get-in settings/settings [:plan :delta-beta]) :record-options {:fuel fuel :n 256}})))))

(defn- score-signature
  "Exact risk and ambiguity inputs up to permutation. The generic engine
   distinguishes state labels, whereas a permutation of equivalent outcomes
   leaves both terms unchanged. No interval overlap is used as equality."
  [model policy]
  (mapv
   (fn [n]
     (let [state (belief/rollout-state model policy n)
           predicted (belief/predicted-outcomes model state)
           pref (generic/preference-at model n)]
       [(frequencies (map vector predicted pref))
        (frequencies (map (fn [p row] [p (frequencies row)]) state (:A model)))]))
   (range 1 (inc horizon))))

(defn- certify-tie
  "Use the engine's exact signature test on supported policies. The first
   observation has likelihood one on every initially supported state, so F
   is common. All policies share the same precision and zero novelty."
  [{:keys [model policies action] :as state}]
  (if (= :action-masses-overlap (:reason action))
    (let [weights (get-in model [:E :weights])
          signatures (into {} (for [i (range (count policies)) :when (pos? (weights i))]
                                [i [0 (score-signature model (policies i)) (weights i)]]))
          selected (assoc (action/certify-tie action policies 0 signatures) :masses (:masses action))]
      (-> state
          (assoc :action selected)
          (assoc-in [:record :step 0 :engine-action] selected)))
    state))

(defn- finish-initial-tie
  "The engine needs a certified action before it can evaluate a stop test.
   For an overlap, supply the exact permutation witness to certify-tie,
   then use the engine's own step assembly and stopping statistic."
  [{:keys [model observations record-options stop-test] :as state}]
  (let [tied (certify-tie state)]
    (if (= :selected-tied (get-in tied [:action :status]))
      (let [step (rollout/assemble-step fuel model (get-in tied [:record :step 0])
                                        observations record-options)
            value (when (:stateEstimate step)
                    (run-record/stopping-statistic (:statistic stop-test) step))]
        (if (and (number? value) (<= value (:bound stop-test)))
          (assoc tied :phase :stopped-by-test :stop 0 :test-values [value])
          {:reason (or (:reason step) :initial-stop-not-certified)}))
      {:reason :action-masses-overlap})))

(defn- score-plans
  "ClosedTrialScores.hard. At time zero the full G is the kept G minus
   horizon times log of the retained preference mass. Posterior is shared."
  [model state]
  (let [shift (real/scale-interval horizon (real/ln-interval fuel (/ 1 (:retained-mass model))))]
    (mapv (fn [plan weight g mass]
            {:plan plan :allowable? (pos? weight) :kept-g (select-keys g [:lo :hi])
             :full-g (real/add-interval g shift) :mass (select-keys mass [:lo :hi])})
          (:plans model) (get-in model [:E :weights]) (:G state)
          (get-in state [:posterior-enclosure :posterior]))))

(defn choose
  "Score the horizon-two trial at the initial snapshot. Complete the engine
   record at that decision, before any future observation. Leave ties intact."
  [input]
  (let [model (model input)]
    (if (:error model)
      model
      (let [;; Record just the initial choice. Estimate uncertainty is at most
            ;; one for any distribution. The forecast still has two moves.
            started (engine/begin (assoc model :stop-test {:statistic :estimate-uncertainty :bound 1}))
            first-step (when (= :ok (:status started))
                         (engine/step fuel started {:kind :said :value 0}))]
        (cond
          (not= :ok (:status started)) started
          (and (not= :ok (:status first-step))
               (not= :action-masses-overlap (:reason first-step))) first-step
          :else
          (let [state (if (= :action-masses-overlap (:reason first-step))
                        (finish-initial-tie (:state first-step))
                        (:state first-step))
                finished (if (:reason state) state (engine/finish state))
                selection (:action state)]
            (if (= :valid (get-in finished [:verdict :run]))
              {:plans (score-plans model state)
               :selected (case (:status selection)
                           :selected (get (:actions model) (:action selection))
                           :selected-tied (set (map (:actions model) (:actions selection))))
               :price (:price model) :retained-mass (:retained-mass model)
               :states (count (:states model)) :outcomes (count (:observations model))
               :record (:record finished) :certificate (:verdict finished)}
              {:refusal [:trial (or (:reason finished) :invalid-certificate)]})))))))

(defn check
  "Check the engine record and replay the supplied choice, including the
   full-alphabet shift and the allowable plans."
  [input result]
  (and (= :valid (:run (engine/check-record (:record result))))
       (= (choose input) result)))
