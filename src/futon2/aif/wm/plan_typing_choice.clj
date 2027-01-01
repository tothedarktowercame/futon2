(ns futon2.aif.wm.plan-typing-choice
  "SituatedFitRow, SituatedMissionTrial, SituatedTypingChoice.Example and Forecast. The reader supplies :fit
   (index, fit bit) and :review (square set, hidden pair) distributions.
   The outcome pairs a situated observation with an optional adequacy verdict.
   SituatedHandOver forecasts independent successes for offered fills
   that strictly beat stopping, and for added squares. A failed fill at
   belief 1/10 loses to stop and contributes nothing.
   Mission entries come from offered notes and requests, with no supplied
   catalogue. A request stands for finding, typing and filling its goal.
   Both a request and a fit in hand use their own row's saved typing
   belief on its current text (SituatedFitRow.chanceOf).
   SituatedSmallState.sameChoice is for the initial reading only. A click
   plans afresh at each move. After an adequate reading, repeating the
   square predicts 41/50 in the full model and 1/2 with a fresh draw.
   SituatedAllowedRecord covers only allowed plans. The run check does
   not identify a mission, so replay compares the rebuilt trial. Ties use
   exact signatures from the trial, not the record. This checks the first
   decision only, not learned counts. No learning may read a short record
   until that is proved.
   The older Forecast examples use a marginal chance for a singleton.
   trialStrict compares the trial's own expected free energy over all three
   steps, for the example's two typings at the prior. typingG and handScore
   give their totals. That both beat handing over, and the masses, are
   calculations, not theorems (mathlib4 b719c835d2)."
  (:require [clojure.set :as set]
            [futon2.aif.generic.action :as action]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.model :as generic]
            [futon2.aif.generic.rollout-record :as rollout]
            [futon2.aif.generic.run-record :as run-record]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.plan-habit :as habit]
            [futon2.aif.wm.plan-observation :as observation]
            [futon2.aif.wm.plan-preference :as preference]
            [futon2.aif.wm.plan-situated-model :as situated]))

(def ^:private two-moves (get-in settings/settings [:plan :T2]))
(def ^:private three-moves (get-in settings/settings [:typing-forecast :horizon]))
(def ^:private fuel 12)
(def ^:private adequacy-values [nil :adequate :inadequate])

(def reader
  "SituatedMissionTrial.Provisional.reader. Both bits report fits."
  {:fit (fn [_ _] {:fits 1}) :review (fn [_ _] {:fits 1})})

(defn settled
  "Example.settled. The point at the all-true fit assignment."
  [bits]
  (if (every? true? (vals bits)) 1 0))

(defn uniform
  "Provisional.hidden and independent. Fair fit bits, independent of adequacy."
  [bits]
  (/ 1 (reduce *' 1 (repeat (count bits) 2))))

(defn credit
  "SituatedMissionTrial.credit. An incomplete named typing earns no facts."
  [saved entry]
  {:pre [(map? saved) (map? entry)]}
  (if (empty? (click/missing saved (:row-id entry) entry))
    (get-in entry [:square :then])
    #{}))

(defn- distinct-entry? [seen id facts i]
  {:pre [(vector? seen) (integer? i) (<= 0 i) (<= i (count seen))]
   :decreases (-' (count seen) i)}
  (if (< i (count seen))
    (let [prior (nth seen i)]
      (if (or (= id (first prior)) (= facts (get prior 1)))
        false
        (recur seen id facts (inc' i))))
    true))

(defn- allowed-entries? [saved catalogue eligibility indices i seen]
  {:pre [(vector? catalogue) (integer? i) (<= 0 i) (<= i (count catalogue))]
   :decreases (-' (count catalogue) i)}
  (if (< i (count catalogue))
    (if (contains? indices i)
      (let [entry (get catalogue i)
            id (:row-id entry)
            facts (if (and saved (or (nil? (:kind entry)) (= :fit (:kind entry))))
                    (credit saved entry)
                    (get-in entry [:square :then]))]
        (if (and (or (= :request (:kind entry)) (empty? (:failed (get eligibility i))))
                 (distinct-entry? seen id facts 0))
          (recur saved catalogue eligibility indices (inc' i) (conj seen [id facts]))
          false))
      (recur saved catalogue eligibility indices (inc' i) seen))
    true))

(defn good?
  "SituatedMissionTrial.allowed. Distinct owners and credited fact sets.
   Standalone examples without a save use their declared THEN sets."
  ([catalogue eligibility squares joinings]
   {:pre [(vector? catalogue)]}
   (good? nil catalogue eligibility squares joinings))
  ([saved catalogue eligibility squares joinings]
   {:pre [(vector? catalogue)]}
   (and (empty? joinings)
        (allowed-entries? saved catalogue eligibility squares 0 []))))

(defn- stay
  "SituatedTypingChoice.stay. The finish is the point at the start."
  [_ start]
  {start 1})

(defn- assignments [ids]
  (reduce (fn [maps i]
            (vec (for [m maps, bit [false true]] (assoc m i bit))))
          [{}] ids))

(defn- full-states
  "Example.mass and ClosedTrial.Closed. The worked examples retain every
   adequacy assignment and the fit assignments with positive prior mass."
  [{:keys [squares] :as closure} prior]
  (let [base (situated/closed-states (assoc closure :capacity Long/MAX_VALUE))
        adequate (assignments (keys squares))]
    (if (= :refused (:status base))
      base
      (vec (for [s base :when (pos? (prior (:hidden s)))
                 bits adequate]
             (assoc s :adequacy bits))))))

(defn- initial-mass
  "Provisional.independent and startsAt. Independent adequacy bits at the initial build."
  [prior {:keys [partial hidden adequacy]}]
  (if (= partial observation/partial-start)
    (* (prior hidden) (reduce * 1 (repeat (count adequacy) (:adequacy step/provisional))))
    0))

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

(defn pass
  "Forecast.pass and passing. Marginal passing witness at low cost."
  [b]
  (+ (* b (step/likelihood [:holds :probed] [:passing-witness :low]))
     (* (- 1 b) (step/likelihood [:fails :probed] [:passing-witness :low]))))

(defn adequate
  "Forecast.adequate and adequateValue. Marginal adequate judgment."
  [a]
  (let [channel #(get (adequacy {:partial {:last 0} :adequacy {0 %}}) :adequate)]
    (+ (* a (channel true)) (* (- 1 a) (channel false)))))

(defn chance
  "Forecast.chance and fresh. Multiply three independent predictions."
  [fits a b]
  (* fits (adequate a) (pass b)))

(defn- chances
  "Predict fits under the supplied prior before any verdict is observed."
  [mission squares prior reader]
  (let [bits (filter #(pos? (prior %)) (assignments (keys squares)))]
    (into {}
          (for [[i entry] squares
                :let [fits (reduce + (for [b bits]
                                       (* (prior b) (get ((:fit reader) i (b i)) :fits 0))))
                      belief (click/prior {:mission mission} [:attempt-fill (:row-id entry)])]]
            [i (chance fits (:adequacy step/provisional) belief)]))))

(defn mix
  "Forecast.mix. Combine coincident destinations, including a no-change yield."
  [q start yields]
  (merge-with + {start (- 1 q)} {(set/union start yields) q}))

(defn example-forecast
  "Forecast.forecast, noSlot, slot and timing. Only a just-handed singleton
   predicts a new finish. The next transition makes that finish visible."
  [squares probabilities {:keys [phase] selected :squares} start]
  (if (and (= :just-handed phase) (= 1 (count selected)))
    (let [i (first selected)]
      (mix (probabilities i) start (get-in squares [i :square :then])))
    (stay nil start)))

(defn attempts-for [saved menu]
  (if (:refusal menu)
    menu
    (reduce (fn [ids [kind id]]
              (if (= :attempt-fill kind)
                (let [win (click/beats saved id)]
                  (cond
                    (:refusal win) (reduced win)
                    win (conj ids id)
                    :else ids))
                ids))
            #{} (filter vector? menu))))

(defn attempts
  "SituatedHandOver.attempts and offered. Score each offered fill once
   against stop, using LifecycleClick.beats. Propagate a refused menu."
  [view saved]
  (attempts-for saved (click/actions view saved)))

(defn bound
  "SituatedHandOver.bound. Clamp a belief only for prediction."
  [b]
  (max 0 (min 1 b)))

(defn rate
  "SituatedHandOver.rate and bound. Use the click's default for an absent
   belief and clamp only the value used for the forecast."
  [saved id]
  (pass (bound (click/prior saved [:attempt-fill id]))))

(defn added
  "SituatedHandOver.added. Average over the judgment of a fresh square."
  []
  (chance 1 (:adequacy step/provisional) 1/2))

(defn- requests-for [menu]
  (if (:refusal menu)
    menu
    (into #{} (keep (fn [action]
                      (when (and (vector? action) (= :fit-row (first action)))
                        (second action))))
          menu)))

(defn requests
  "SituatedFitRow.requests and offered. A write is not a request."
  [view saved]
  (requests-for (click/actions view saved)))

(defn- typing-order [action]
  (if (vector? action) (get action 1) ""))

(defn- entries-in-hand [view saved actions i entries]
  {:pre [(vector? actions) (integer? i) (<= 0 i) (<= i (count actions))]
   :decreases (-' (count actions) i)}
  (if (< i (count actions))
    (let [action (nth actions i)]
      (if (and (vector? action) (= :type-hole (first action)))
        (let [id (get action 1)
              key (get action 2)
              row (click/find-row saved id)
              note (click/full-note view saved row key)]
          (recur view saved actions (inc' i)
                 (conj entries (assoc (click/rebuild note row)
                                     :statement (:statement note) :verdict :fits))))
        (recur view saved actions (inc' i) entries)))
    entries))

(defn- in-hand
  "SituatedFitRow.InHand. Use the first eligible covering note of each
   offered key, keeping the catalogue indexed by row id."
  [view saved actions]
  (entries-in-hand view saved (vec (sort-by typing-order actions)) 0 []))

(defn mission-entries
  "SituatedFitRow.Entry. Fit indices precede the requests, whose only
   square data is the goal they would deliver."
  [view saved actions]
  (if (:refusal actions)
    actions
    (into (in-hand view saved actions)
          (for [id (sort (requests-for actions))]
            {:kind :request :row-id id :square {:then (get-in saved [:mission :want-of id] #{})}}))))

(defn owner "SituatedFitRow.owner." [entry] (:row-id entry))

(defn yields
  "SituatedFitRow.yields. The saved THEN or the requested row's whole want."
  [entries index]
  (get-in entries [index :square :then]))

(defn request-chance
  "SituatedHandOver.requestChance. Bound the last typing belief for this
   row and use the fresh fill prior."
  [saved id]
  (chance 1 (bound (click/typing-belief saved id)) 1/2))

(defn chance-of
  "SituatedFitRow.chanceOf and SituatedSplitRow.q. Both kinds of ordinary
   entry use the typing chance of the row they belong to."
  [saved entry]
  (request-chance saved (owner entry)))

(defn- entry-names [entries]
  (mapv (fn [entry]
          (cond-> {:kind (or (:kind entry) :fit) :row (owner entry) :pattern (:pattern entry)
                   :yield (get-in entry [:square :then])}
            (= :split (:kind entry)) (assoc :proposal (:proposal entry))))
        entries))

(defn units
  "SituatedHandOver.units. Tag the two kinds of independent contributions."
  ([view saved partial]
   (let [menu (click/actions view saved)]
     (units (mission-entries view saved menu) saved partial (attempts-for saved menu))))
  ([entries saved partial ids]
   (units entries saved partial ids chance-of))
  ([entries saved partial ids entry-chance]
   (if (or (:refusal entries) (:refusal ids))
     (if (:refusal entries) entries ids)
     (into {}
           (concat (for [id ids]
                     [[:row id] {:rate (rate saved id)
                                 :goal (get-in saved [:mission :want-of id] #{})}])
                   (for [index (:squares partial)]
                     [[:square index] {:rate (entry-chance saved (get entries index))
                                       :goal (yields entries index)}]))))))

(defn weight
  "SituatedHandOver.weight. The successful units pass and all others fail."
  [units successes]
  (reduce-kv (fn [product id {:keys [rate]}]
               (*' product (if (contains? successes id) rate (- 1 rate))))
             1 units))

(defn mass
  "SituatedHandOver.mass, total and nonnegative. Sum the weights of all
   subsets yielding each destination, including coincident unions."
  [units start]
  (let [subsets (reduce (fn [sets id] (into sets (map #(conj % id) sets)))
                        [#{}] (keys units))]
    (reduce (fn [law successes]
              (let [finish (reduce set/union start (map #(get-in units [% :goal]) successes))]
                (update law finish (fnil +' 0) (weight units successes))))
            {} subsets)))

(defn hand-over
  "SituatedHandOver.predict. The caller supplies the chance of each
   ordinary entry. Only the just-handed phase can change the finish."
  [saved entries ids entry-chance partial start]
  (if (= :just-handed (:phase partial))
    (mass (units entries saved partial ids entry-chance) start)
    (stay partial start)))

(defn- forecast-for [saved entries menu]
  (let [ids (attempts-for saved menu)]
    (if (:refusal ids)
      ids
      (partial hand-over saved entries ids chance-of))))

(defn forecast
  "SituatedHandOver.forecast. Resolve the offered fills before closing the
   state space. Every build uses the same certified comparison."
  ([view saved]
   (let [menu (click/actions view saved)]
     (forecast-for saved (mission-entries view saved menu) menu)))
  ([view saved entries]
   (forecast-for saved entries (click/actions view saved))))

(defn predict
  "SituatedHandOver.predict. Only a just-handed build predicts new facts."
  [view saved partial start]
  (let [q (forecast view saved)]
    (if (:refusal q) q (q partial start))))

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

(defn- full-state [closure moves {:keys [prior reader]}]
  (let [states (full-states closure prior)]
    (if (= :refused (:status states))
      states
      {:states states :rows (mapv #(emissions reader %) states)
       :D (mapv #(initial-mass prior %) states)
       :B (situated/transitions states moves (:end-prediction closure) (:facts closure))})))

(defn- draw
  "SituatedSmallState.draw. Without a last square only false has mass.
   Agreement requires the same fair 1/2 marginal as the uniform hidden
   assignment. A 2/3 draw would give 19/30 for the first adequate reading."
  [partial]
  (if (nil? (:last partial))
    [[false 1]]
    (let [p (:adequacy step/provisional)]
      [[false (- 1 p)] [true p]])))

(defn- lift
  "SituatedSmallState.lift. Supply the original likelihood with constant
   bit functions. Only the last square's adequacy is read."
  [state]
  (assoc state :hidden (constantly false) :adequacy (constantly (:adequacy state))))

(defn- with-draw
  "SituatedSmallState.withDraw. Expand each visible destination using its
   new partial build. Keep the two likelihood rows separate for ambiguity."
  [closure moves draw-law]
  (let [visible (situated/visible-states closure)
        expand (fn [[target mass]]
                 (for [[bit probability] (draw-law (:partial target))]
                   [(assoc target :adequacy bit) (* mass probability)]))]
    (if (= :refused (:status visible))
      visible
      (let [states (vec (mapcat #(map first (expand [% 1])) visible))]
        {:states states :rows (mapv #(emissions reader (lift %)) states)
         :D (mapv #(if (= observation/partial-start (:partial %)) 1 0) states)
         :B (situated/transitions states moves (:end-prediction closure) (:facts closure) expand)}))))

(defn- small [closure moves _]
  (with-draw closure moves draw))

(defn- full-price
  "SituatedTypingChoice.preference, Example.price and Forecast.price3.
   Count the full alphabet without allocating it. The product over
   unwanted facts counts both choices of presence. Each wanted fact
   contributes one for absence and the base for presence."
  [facts squares wanted]
  (let [base (preference/fact-base)
        other (situated/space-counts (set/difference facts wanted) squares)
        wanted-total (reduce *' 1 (repeat (count wanted) (+' 1 base)))
        scale (*' (count adequacy-values) (:outcomes other) wanted-total)]
    (fn [outcome] (/ (preference/plan-preference wanted outcome) scale))))

(defn- domain
  "Include every supplied fact, also those mentioned only in THEN."
  [{:keys [mission catalogue wanted facts]}]
  (reduce set/union (set/union facts wanted (:stated mission))
          (concat (vals (:want-of mission)) (mapcat #(vals (:square %)) catalogue))))

(defn wanted
  "SituatedMissionTrial.wanted and wants. Include all in-scope goals,
   even when filled or reserved for the operator."
  [{:keys [mission]}]
  (let [{:keys [rows want-of]} mission]
    (reduce set/union #{}
            (for [row rows :when (= :in-scope (:scope row))]
              (get want-of (get-in row [:hole :id]) #{})))))

(defn initial
  "SituatedMissionTrial.initial and firstReading. Nothing is due."
  [saved]
  [{:snapshot [(click/finish saved) observation/partial-start] :fit nil :review nil} nil])

(defn- short-habit [moves horizon plans]
  (let [index (zipmap moves (range))]
    {:policies (mapv #(mapv index %) plans)
     :weights (vec (repeat (count plans) 1))
     :left-out (- (generic/policy-count moves horizon) (count plans))}))

(defn- build-model
  "SituatedMissionTrial.model, trial and lawful on the retained alphabet.
   Provisional.habit has unit weight on each allowable plan. The initial
   state is independent of the supplied end prediction."
  [{:keys [mission text trail catalogue wanted allowed] :as input}
   alphabet horizon prediction-for state-builder & [allowed-only?]]
  (let [indices (vec (range (count catalogue)))
        entries (vec catalogue)
        eligibility (mapv #(when-not (#{:request :question :split} (:kind %))
                             (fit/eligibility mission text trail %)) entries)
        base (preference/fact-base)
        error (or (first (filter :error eligibility))
                  (when (map? base) {:refusal (:reason base)}))]
    (if error
      error
      (let [facts (domain input)
            squares (zipmap indices entries)
            start (click/finish input)
            moves (conj (mapv #(vector :add-square %) indices) [:hand-over])
            good (partial (or allowed good?) entries eligibility)
            index (zipmap moves (range))
            plans (if allowed-only?
                    ;; Keep the full table's relative order. The posterior
                    ;; uses the first supported exponent as its reference.
                    (vec (sort-by #(mapv index %)
                                  (habit/orders indices horizon good)))
                    (habit/policies indices [] horizon))
            habit (if allowed-only?
                    (short-habit moves horizon plans)
                    (let [weights (habit/build-habit indices [] horizon good (zipmap plans (repeat 1)))]
                      {:policies (generic/enumerate-policies moves horizon)
                       :weights (mapv weights plans)}))
            {:keys [prediction probabilities]} (prediction-for squares)
            ;; The initial finish equals the held set, independently of Q.
            seed-or-step (fn [partial facts]
                           (if (= observation/partial-start partial)
                             (stay partial facts)
                             (prediction partial facts)))
            closure {:facts facts :squares squares :sigma0 start :end-prediction seed-or-step}
            {:keys [states rows B D status reason] :as space} (state-builder closure moves input)]
        (if (= :refused status)
          {:refusal [:model reason] :input (:input space)}
          (let [outcomes (if (= :full alphabet)
                           (vec (for [o (situated/outcomes facts squares), d adequacy-values] [o d]))
                           (vec (distinct (mapcat keys rows))))
                ;; Every full price is the kept price times retained.
                price (full-price facts squares wanted)
                prices (mapv (comp price first) outcomes)
                retained (reduce + prices)
                c (mapv #(/ % retained) prices)]
            {:states states :observations outcomes :actions moves
             :A (mapv (fn [row] (mapv #(get row % 0) outcomes)) rows)
             :B B :D D
             :C (vec (repeat (inc horizon) c)) :preference-extension :repeat-last
             :E habit
             :plans plans :chances probabilities :eligibility eligibility
             :price (price {:snapshot [start nil]}) :retained-mass retained
             :horizon horizon :beta-prior (get-in settings/settings [:plan :beta2-prior])
             :delta-beta (get-in settings/settings [:plan :delta-beta]) :record-options {:fuel fuel :n 256}}))))))

(defn model
  "Example.model and trial, Forecast.model3 and trial3. The examples
   supply their own stay or forecast prediction. :full keeps all outcomes
   for small controls."
  ([input] (model input :kept))
  ([input alphabet] (model input alphabet three-moves))
  ([{:keys [mission prior reader] :as input} alphabet horizon]
   (build-model input alphabet horizon
                (fn [squares]
                  (if (= horizon three-moves)
                    (let [probabilities (chances mission squares prior reader)]
                      {:prediction (partial example-forecast squares probabilities)
                       :probabilities probabilities})
                    {:prediction stay}))
                full-state)))

(defn trial-for
  "SituatedFitRow.buildTrial. Prepare the entries, prediction and optional
   allowed predicate against one menu. Only the small initial trial is
   exposed for a saved mission. The full action alphabet is retained;
   only the allowed orders receive columns."
  [view saved horizon prepare]
  (cond
    (contains? view :catalogue) {:refusal :unexpected-catalogue}
    (not (and (integer? horizon) (<= 2 horizon))) {:refusal :invalid-horizon}
    :else
    (let [menu (click/actions view saved)
          base (mission-entries view saved menu)]
      (if (:refusal base)
        base
        (let [{:keys [entries prediction allowed facts]} (prepare menu base)]
          (cond
            (:refusal prediction) prediction
            (not (ifn? prediction)) {:refusal :missing-prediction}
            :else
            {:entries (entry-names entries)
             :menu menu
             :model (build-model {:text (:text view) :catalogue entries :mission (:mission saved)
                                  :trail (click/judgments (:trail saved)) :wanted (wanted saved)
                                  :facts facts :allowed (or allowed (partial good? saved))}
                                 :kept horizon (constantly {:prediction prediction}) small true)}))))))

(defn- mission-trial
  "SituatedFitRow.trialFor, noRequests and expanded."
  [view saved horizon prediction]
  (trial-for view saved horizon
             (fn [menu entries]
               {:entries entries
                :prediction (if (= :forecast prediction) (forecast-for saved entries menu) prediction)})))

(defn mission-model
  "SituatedSmallState.trialCases. Only the initial decision is supported.
   The four-argument form supplies Q for trial controls."
  ([view saved horizon]
   (mission-model view saved :forecast horizon))
  ([view saved prediction horizon]
   (let [trial (mission-trial view saved horizon prediction)]
     (or (:model trial) trial))))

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
   (range 1 (inc (:horizon model)))))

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
  (let [shift (real/scale-interval (:horizon model) (real/ln-interval fuel (/ 1 (:retained-mass model))))]
    (mapv (fn [plan weight g mass]
            {:plan plan :allowable? (pos? weight) :kept-g (select-keys g [:lo :hi])
             :full-g (real/add-interval g shift) :mass (select-keys mass [:lo :hi])})
          (:plans model) (get-in model [:E :weights]) (:G state)
          (get-in state [:posterior-enclosure :posterior]))))

(defn- decide
  "Complete the engine record at the initial decision. Leave ties intact."
  [{:keys [horizon] :as model}]
  (if (or (:error model) (:refusal model))
      model
      (let [;; Record just the initial choice. Estimate uncertainty is at most
            ;; one for any distribution. Score the entire horizon.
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
               :horizon horizon :chances (:chances model)
               :price (:price model) :retained-mass (:retained-mass model)
               :states (count (:states model)) :outcomes (count (:observations model))
               :record (:record finished) :certificate (:verdict finished)}
              {:refusal [:trial (or (:reason finished) :invalid-certificate)]}))))))

(defn- example-choice
  "Keep the original examples' recorded uniform base mass. The common
   scale cancels in the posterior. Mission trials use Lean's unit weights."
  [input horizon]
  (let [trial (model input :kept horizon)]
    (decide (if (or (:error trial) (:refusal trial))
              trial
              (update-in trial [:E :weights] #(mapv (fn [w] (/ w (count %))) %))))))

(defn choose
  "Forecast.trial3. Score the three-move forecast at the initial snapshot."
  [input]
  (example-choice input three-moves))

(defn choose-two
  "Example.trial, retained for the Forecast.failComparison control."
  [input]
  (example-choice input two-moves))

(defn choose-trial
  "Score a prepared mission trial. Keep the small state's EDN names and
   the observation pairs in the model's index order, outside the engine
   record. Full states carry hidden functions and have no saved names."
  [saved {:keys [model entries] :as trial}]
  (if-not model
    trial
    (let [result (decide model)]
      (if (:certificate result)
        (cond-> (assoc result :entries entries :saved saved
                       :coverage :allowed-plans-only :left-out (get-in model [:E :left-out]))
          (boolean? (get-in model [:states 0 :adequacy]))
          (assoc :state-names (:states model) :observation-names (:observations model)))
        result))))

(defn choose-with-menu
  "Return the plan and the same click menu used to prepare its entries
   and forecast. The next-move chooser uses that order for ties."
  [view saved horizon]
  (let [trial (mission-trial view saved horizon :forecast)]
    {:menu (:menu trial) :plan (choose-trial saved trial)}))

(defn choose-mission
  "SituatedSmallState.agrees and sameTies. Score the saved mission at
   turn zero with its own hand-over forecast and the provisional reader."
  [view saved horizon]
  (:plan (choose-with-menu view saved horizon)))

(defn check-list
  "SituatedAllowedRecord.checkList. The model comes from the current
   mission, not the submitted record. Compare the list in any order.
   This checks plans and the omitted count only. check-trial compares
   state and observation names. The click menu belongs to the chooser."
  [{:keys [actions horizon plans]} result]
  (and (vector? (:plans result))
       (let [submitted (mapv :plan (:plans result))]
         (and (= (count submitted) (count (set submitted)))
              (= (set plans) (set submitted))
              (= (:left-out result) (- (generic/policy-count actions horizon) (count submitted)))))))

(defn bound-to
  "SituatedAllowedRecord.boundTo. Decode every present step using the
   rebuilt alphabet and compare each column's exact habit weight.
   This binds policy columns only, not the state or observation names."
  [{:keys [actions plans E]} result]
  (let [submitted (mapv :plan (:plans result))
        weights (zipmap plans (:weights E))
        steps (get-in result [:record :step])
        decode (fn [policy] (mapv #(get actions %) policy))]
    (and (vector? steps) (some some? steps)
         (every? (fn [{:keys [policy E]}]
                   (and (vector? policy) (every? vector? policy) (vector? E)
                        (= submitted (mapv decode policy))
                        (= (mapv weights submitted) (mapv :value E))))
                 (remove nil? steps)))))

(defn check-trial
  "Check support and binding independently, then replay in the submitted
   column order. Replay compares the state and observation names in
   model order. The run certificate alone does not bind the mission.
   The click menu is checked by plan-next-move, outside this trial."
  [saved {:keys [model] :as rebuilt} result]
  (and model (check-list model result) (bound-to model result)
       (let [plans (mapv :plan (:plans result))
             ordered (assoc model :plans plans
                            :E (short-habit (:actions model) (:horizon model) plans))]
         (= (choose-trial saved (assoc rebuilt :model ordered)) result))
       (= :valid (get-in result [:certificate :run]))
       (= :valid (:run (engine/check-record (:record result))))))

(defn check
  "Recompute the choice and full-alphabet shift before checking the
   engine certificate. Mission trials replay their original inputs."
  ([input result]
   (and (cond
          (= two-moves (:horizon result)) (= (choose-two input) result)
          (= three-moves (:horizon result)) (= (choose input) result)
          :else false)
        (= :valid (:run (engine/check-record (:record result))))))
  ([view saved horizon result]
   (check-trial saved (mission-trial view saved horizon :forecast) result)))
