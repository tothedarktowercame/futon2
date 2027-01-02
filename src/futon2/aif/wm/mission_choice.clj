(ns futon2.aif.wm.mission-choice
  "Layer 1 from SelectionCascadeScores through SelectionBoundedChoice.Bounded.run.
   Inputs include :stop-g, :temperature, :habit (weights in policy order),
   :draw (nil for none), :focus, :relation, :preference (ending order below),
   :store, :observations, :kernel and :promised. The last four are functions.
   Store, observations and promised take a mission id.
   A belief maps [availability habit? reach] to mass, with omitted entries zero.
   A stopping value can be rational or an exact KL-minus-novelty expression.

   Lean compares reals. At the final precision an unresolved comparison
   refuses with the row indices and the quantity, a refusal absent in Lean."
  (:require [clojure.set :as set]
            [futon2.aif.generic.action :as action]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.mission-menu :as menu]))

(defn order-key
  "R20Step.applySelectionStep and SelectionRankEvidence.rankStep.
   Return the candidate key for an order, or nil for a gate."
  [menu step]
  {:pre [(map? menu)]}
  (let [facts (:facts menu)
        rank-keys (:rank-keys menu)]
    (case step
      :by-cone (fn cone-key [candidate] (get-in facts [(:target candidate) :giraffe 2]))
      :by-unblocks (fn unblocks-key [candidate] (get-in facts [(:target candidate) :giraffe 1]))
      [:order :rank] (fn rank-key [candidate] (nth rank-keys (dec' (:target candidate))))
      (when (and (vector? step) (= :order (first step))) (second step)))))

(defn- gate-step?
  "R20Step.SelectionStep: the ready gate or a supplied gate."
  [step]
  (or (= step :ready-gate)
      (and (vector? step) (= :gate (get step 0)))))

(defn- gate-passes?
  "R20Step.applySelectionStep. The supplied gate is the final case."
  [facts step candidate]
  {:pre [(gate-step? step) (map? candidate)]}
  (let [t (:target candidate)]
    (if (= step :ready-gate)
      (= :ready (first (get-in facts [t :giraffe])))
      (let [arg (get step 1)]
        (case arg
          :undetermined (= :undetermined (first (get-in facts [t :giraffe])))
          :placed-work (get-in facts [t :placed-work])
          :target (= t (nth step 2))
          (arg candidate))))))

(defn apply-selection-step
  "R20Step.applySelectionStep and SelectionRankEvidence.rankStep.
   Sorts are stable. The rank vector is indexed by target minus one.
   The field represents Lean's finite list and a supplied gate depends only on its candidate."
  [menu field step]
  {:pre [(map? menu)
         (or (gate-step? step)
             (= step :by-cone)
             (= step :by-unblocks)
             (and (vector? step) (= :order (get step 0))))]}
  (case step
    (:by-cone :by-unblocks) (sort-by (order-key menu step) > field)
    (if (and (vector? step) (= :order (first step)))
      (sort-by (order-key menu step) field)
      (let [items (vec field)
            i 0]
        ^{:decreases (-' (count items) i)}
        (loop [i i kept []]
          (if (= i (count items))
            kept
            (let [candidate (get items i)]
              (recur (inc' i) (if (gate-passes? (:facts menu) step candidate)
                                (conj kept candidate)
                                kept)))))))))

(defn apply-selection-cascade
  "R20Step.applySelectionCascade."
  [menu steps]
  {:pre [(map? menu)]}
  (let [items (vec steps)
        i 0]
    ^{:decreases (-' (count items) i)}
    (loop [i i field (:field menu)]
      (if (= i (count items))
        field
        (recur (inc' i) (apply-selection-step menu field (get items i)))))))

(defn cascade-pick
  "R20Step.cascadePick."
  [menu policy]
  {:pre [(map? menu)]}
  (first (apply-selection-cascade menu (:steps policy))))

(def benefit-states
  "R1ThreeAxes.BenefitState. Habit requires capability."
  [[:none false :none]
   [:none false :witness]
   [:none false :realised]
   [:promised false :none]
   [:promised false :witness]
   [:promised false :realised]
   [:pending false :none]
   [:pending false :witness]
   [:pending false :realised]
   [:capability false :none]
   [:capability false :witness]
   [:capability false :realised]
   [:capability true :none]
   [:capability true :witness]
   [:capability true :realised]])

(def uniform
  "R1ThreeAxesWitness.uniform. Retain the printed order of the saved belief."
  {[:capability false :realised] 1/15
   [:capability false :none] 1/15
   [:promised false :none] 1/15
   [:promised false :realised] 1/15
   [:none false :realised] 1/15
   [:capability true :witness] 1/15
   [:none false :witness] 1/15
   [:capability true :realised] 1/15
   [:pending false :realised] 1/15
   [:promised false :witness] 1/15
   [:capability false :witness] 1/15
   [:none false :none] 1/15
   [:capability true :none] 1/15
   [:pending false :none] 1/15
   [:pending false :witness] 1/15})

(defn- capability-mass
  "R1ThreeAxes.availMarginal at capability, for one belief entry."
  [entry]
  {:pre [(vector? entry)]}
  (if (= :capability (get (get entry 0) 0))
    (get entry 1)
    0))

(defn below-mass
  "SelectionR1.belowMass."
  [belief]
  {:pre [(or (nil? belief) (map? belief))]}
  (-' 1 (reduce +' 0 (mapv capability-mass belief))))

(defn- weighted
  "SlowUpdate.lik and the numerator of post. Insert entries in the
   supplied belief's order to preserve the printed reading."
  [belief kernel observations]
  {:pre [(or (nil? belief) (map? belief))]}
  (let [entries (vec belief)
        reports (vec observations)
        i 0]
    ^{:decreases (-' (count entries) i)}
    (loop [i i result []]
      (if (= i (count entries))
        (into {} result)
        (let [entry (get entries i)
              state (get entry 0)
              j 0
              likelihood ^{:decreases (-' (count reports) j)}
                         (loop [j j product 1]
                           (if (= j (count reports))
                             product
                             (recur (inc' j) (*' product (kernel state (get reports j))))))]
          (recur (inc' i) (conj result [state (*' (get entry 1) likelihood)])))))))

(defn evid
  "SlowUpdate.evid."
  [belief kernel observations]
  {:pre [(or (nil? belief) (map? belief))]}
  (reduce +' 0 (vals (weighted belief kernel observations))))

(defn update-belief
  "SlowUpdate.update. A zero evidence has no posterior.
   Observations represent Lean's finite list and the kernel depends only on its state and observation."
  [belief kernel observations]
  {:pre [(or (nil? belief) (map? belief))]}
  (let [weights (weighted belief kernel observations)
        evidence (reduce +' 0 (vals weights))
        entries (vec weights)
        i 0]
    (when (pos? evidence)
      ^{:decreases (-' (count entries) i)}
      (loop [i i result []]
        (if (= i (count entries))
          (into {} result)
          (let [entry (get entries i)]
            (recur (inc' i) (conj result [(get entry 0) (/ (get entry 1) evidence)]))))))))

(defn read-q
  "SelectionMissionReading.Read.q."
  [reading]
  {:pre [(or (nil? reading) (map? reading))]}
  (let [belief (:belief reading)]
    (if belief (below-mass belief) 1)))

(defn- read-reports
  "SelectionMissionReading.readAt, after reading the finite list of reports.
   The supplied lookups and kernel are functions of their arguments."
  [{:keys [store promised kernel]} id reports set-link?]
  (if (:refusal reports)
    reports
    (let [saved (when-not set-link? (store id))
          base (or saved uniform)]
      (cond
        (and (not set-link?) (promised id) (nil? saved)) {:refusal [:unreadable id]}
        (empty? reports) {:origin (if saved :stored :prior) :belief base :members [id]}
        :else (let [belief (update-belief base kernel reports)]
                (if belief
                  {:origin [:updated (count reports)] :belief belief :members [id]}
                  {:refusal [:impossible id]}))))))

(defn read-at
  "SelectionMissionReading.readAt and Refusal. A single-link decoder can
   return a named refusal in place of its finite observation list."
  [{:keys [observations] :as inputs} kind]
  (let [form (when (vector? kind) (get kind 0))
        b (when (vector? kind) (get kind 1))]
    (cond
      (= kind :none) {:origin :unlinked :belief nil :members []}
      (= form :set) {:origin :set :belief uniform :members b}
      (= form :single) (read-reports inputs b (observations b) false)
      :else nil)))

(defn read-for
  "SelectionMissionEvidence.readFor. Each mission reads its own finite
   evidence list. A set starts from uniform and retains its full member list."
  [{:keys [observations] :as inputs} id kind]
  (if (= :none kind)
    {:origin :unlinked :belief nil :members []}
    (let [[form value] kind
          members (if (= :single form) [value] value)
          reports (observations id)
          set-link? (= :set form)]
      (if (and set-link? (empty? reports))
        {:origin :set :belief uniform :members members}
        (let [result (read-reports inputs id reports set-link?)]
          (if (:refusal result) result (assoc result :members members)))))))

(defn read-row
  "SelectionMissionEvidence.readFor. Retain the mission id on a refusal."
  [inputs row]
  (let [reading (read-for inputs (:id row) (:kind row))
        cause (:refusal reading)]
    (if cause
      {:refusal [(:id row) cause]}
      reading)))

(defn benefit-key
  "SelectionMissionReading.key. The two link tags distinguish the sum's arms."
  [kind]
  (when-not (= kind :none) kind))

(defn decode
  "SelectionMissionReading.decode."
  [key]
  key)

(def ^:private unnamed-key
  "WholeClickUnnamed.menu. A private scoring key with no benefit component."
  [::unnamed])

(defn menu-inputs
  "SelectionMissionEvidence.missionInputs and WholeClickUnnamed.prior.
   Only a picked unnamed mission gets this prior. A missing pick stays
   unlinked. The private key never reaches the mission evidence functions."
  [menu inputs]
  {:link (fn link-for-target [target]
           (when target
             (let [i (dec target)
                   kind (get (:kinds menu) i)]
               (if (= :none kind)
                 unnamed-key
                 (let [key (benefit-key kind)]
                   (when key
                     [(nth (:mission-ids menu) i) key]))))))
   :reading (fn read-lookup [[id key :as lookup]]
              (if (= unnamed-key lookup)
                {:origin :prior :belief uniform :members []}
                (read-for inputs id (decode key))))})

(def endings
  "CTauClassPreference.EndingClass, in classKernel support order."
  [:focused :related :unrelated :stop-the-line :not-yet-evaluated])

(defn outcome-class
  "R15StrategicTarget.outcomeClass and CTauClassPreference.scorerClass."
  [focus relation target]
  (if (nil? target)
    :stop-the-line
    (case (relation focus target)
      :focus :focused
      :associated :related
      :useful-elsewhere :unrelated
      nil)))

(defn pick-ending
  "SelectionGOverCascades.pickEnding."
  [focus relation pick]
  (or (outcome-class focus relation (:target pick)) :not-yet-evaluated))

(defn initial-r1
  "SelectionR1.initialR1."
  [q base]
  (let [below (conj base :benefit-below)
        rest-mass (-' 1 q)]
    (assoc {below q} base (if (= below base) (+' q rest-mass) rest-mass))))

(defn observed-class-r1
  "SelectionR1.observedClassR1."
  [ending tokens]
  (cond
    (not (tokens :can-begin)) :not-yet-evaluated
    (tokens :benefit-below) ending
    :else :unrelated))

(defn- containment-pass
  "ContainmentOrder: add direct edges, or paths through one occurrence.
   All paths in this pass read the same incoming relation."
  [patterns reach via]
  (let [n (count patterns)
        limit (*' n n)
        position 0]
    ^{:decreases (-' limit position)}
    (loop [position position result reach]
      (if (= position limit)
        result
        (let [i (quot position n)
              j (rem position n)
              edge? (if (nil? via)
                      (and (not= i j)
                           (seq (set/intersection (:produces (patterns i))
                                                  (:consumes (patterns j)))))
                      (and (contains? reach [i via]) (contains? reach [via j])))]
          (recur (inc' position) (if edge? (conj result [i j]) result)))))))

(defn- containment
  "ContainmentOrder.containmentOrder and its strict transitive reach.
   Occurrences are indexed even when a pattern appears twice."
  [patterns]
  (let [n (count patterns)
        k 0]
    ^{:decreases (-' n k)}
    (loop [k k reach (containment-pass patterns #{} nil)]
      (if (= k n)
        reach
        (recur (inc' k) (containment-pass patterns reach k))))))

(defn- reaches-enabled?
  "CoApplicationKernel.enabledFrontier. Does i reach any enabled occurrence?
   Visit them in order and stop at the first hit."
  [reach enabled i]
  (let [j 0]
    ^{:decreases (-' (count enabled) j)}
    (loop [j j]
      (if (= j (count enabled))
        false
        (if (reach [i (get enabled j)])
          true
          (recur (inc' j)))))))

(defn enabled-frontier
  "CoApplicationKernel.enabledFrontier. The guard and reach functions
   depend on their arguments over a finite list of occurrences."
  [patterns reach tokens]
  (let [enabled (filterv (fn enabled-index? [i] (menu/guard? (patterns i) tokens))
                         (range (count patterns)))]
    (filterv (fn frontier-index? [i] (not (reaches-enabled? reach enabled i))) enabled)))

(defn co-step
  "SelectionGOverChains.coStep. All five interpretations have theta one,
   so CascadeCoApplyG.coKernel puts unit mass on this successor.
   The frontier is a finite list and each occurrence supplies its fixed tokens."
  [patterns frontier tokens]
  (let [pending (seq frontier)]
    ^{:decreases (count pending)}
    (loop [pending pending held tokens]
      (if (nil? pending)
        held
        (let [held (set/union held (:produces (patterns (first pending))))]
          (recur (next pending) held))))))

(defn expected-novelty
  "CascadeCoApplyGNovelty.expectedNovelty at tau zero. benefitCandidate
   assigns (1,1) to each occurrence, with novelty_11 = 1/4."
  [patterns reach initial]
  (let [pending (seq initial)]
    ^{:decreases (count pending)}
    (loop [pending pending total 0]
      (if (nil? pending)
        total
        (let [[tokens mass] (first pending)
              amount (*' mass (count (enabled-frontier patterns reach tokens)) 1/4)]
          (recur (next pending) (+' total amount)))))))

(defn law
  "SelectionCascadeTrial.predictionOf. Push each initial state through coKernel and
   the deterministic observation, adding probabilities of shared endings."
  [patterns reach initial ending]
  (let [dist (zipmap endings (repeat 0))
        pending (seq initial)
        predicted ^{:decreases (count pending)}
                  (loop [pending pending dist dist]
                    (if (nil? pending)
                      dist
                      (let [[tokens mass] (first pending)
                            frontier (enabled-frontier patterns reach tokens)
                            successor (co-step patterns frontier tokens)
                            class (observed-class-r1 ending successor)
                            dist (assoc dist class (+' (get dist class) mass))]
                        (recur (next pending) dist))))]
    (mapv (fn ending-mass [class] (get predicted class)) endings)))

(def ^:private fuel 12)

(defn- interpret-pattern
  "SelectionBenefitScore.benefitCandidate. An unmapped pattern reads nil."
  [pattern]
  (get menu/interpret pattern))

(defn benefit-candidate
  "SelectionBenefitScore.benefitCandidate at horizon one."
  [policy base q ending]
  {:patterns (mapv interpret-pattern (:patterns policy))
   :initial (initial-r1 q base)
   :ending ending})

(defn rate
  "SelectionCascadeScores.rate. The menu is indexed by target. A missing
   target or an unspecified chance uses certainChance."
  [feasible target]
  (or (when (and target feasible) (feasible target)) 1))

(defn mix
  "SelectionFeasibility.mix and SelectionCascadeTrial.forecastOf.
   Only the ending law is mixed. Novelty is unchanged."
  [chance law]
  (let [masses (vec (take (count endings) law))]
    (mapv (fn mixed-mass [i]
            (+' (*' chance (get masses i))
                (if (= (get endings i) :stop-the-line) (-' 1 chance) 0)))
          (range (count masses)))))

(defn- g-interval
  "SelectionCascadeTrial.terms. The observation has zero ambiguity."
  [risk novelty]
  {:lo (-' (:lo risk) novelty) :hi (-' (:hi risk) novelty)})

(defn score-terms
  "SelectionCascadeTrial.terms. Risk and G for an exact law and novelty."
  [prediction novelty preference]
  (let [risk (real/kl fuel prediction preference)]
    (if (:top risk)
      {:score-refusal :inadmissible-risk}
      {:law prediction :novelty novelty :risk (select-keys risk [:lo :hi])
       :g (g-interval risk novelty)})))

(defn benefit-score
  "SelectionBenefitScore.benefitScore and CascadeCoApplyG.Refusal."
  [{:keys [patterns initial ending chance] :or {chance 1}} preference]
  (if (some nil? patterns)
    {:score-refusal :missing-interpretation}
    (let [reach (containment patterns)]
      (if (some (fn reaches-self? [i] (contains? reach [i i])) (range (count patterns)))
        {:score-refusal :cyclic-containment}
        (score-terms (mix chance (law patterns reach initial ending))
                     (expected-novelty patterns reach initial)
                     preference)))))

(defn score-policy
  "SelectionCascadeScores.scorePolicy and SelectionCascadeTrial.source, row,
   pick and score. A missing belief leaves the pick visible.
   The field is finite and the supplied reading, relation and chance are functions of their arguments."
  [menu inputs policy]
  (let [survivors (apply-selection-cascade menu (:steps policy))
        pick (first survivors)
        target (:target pick)
        {:keys [link reading]} (menu-inputs menu inputs)
        key (when target (link target))
        read (if key (reading key) (read-for inputs nil :none))
        ending (pick-ending (:focus inputs) (:relation inputs) pick)
        chance (rate (:feasible inputs) target)
        row {:policy policy :pick target :chance chance :link (second key) :reading read :ending ending
             :gates {:passing (count survivors)
                     :position target
                     :gate-position (when target
                                      (inc' (count (filterv (fn earlier-target? [row]
                                                             (< (:target row) target))
                                                           survivors))))}}]
    (if (:refusal read)
      row
      (let [q (read-q read)
            base (if target (menu/initial-tokens (get-in menu [:facts target])) #{})
            candidate (assoc (benefit-candidate policy base q ending) :chance chance)]
        (merge row {:q q} (benefit-score candidate (:preference inputs)))))))

(defn fault
  "SelectionDecision.fault. Missing readings and score refusals are distinct."
  [{:keys [index reading score-refusal]}]
  (cond
    (:refusal reading) [:missing index]
    score-refusal [:refused index score-refusal]))

(defn trial-model
  "SelectionCascadeTrial.trial. The one-step transition ignores the old
   state. A observes the ending, and W depends on the row index alone."
  [rows {:keys [preference habit temperature]}]
  (let [indices (vec (range (count rows)))
        classes (count endings)
        states (mapv (fn row-ending [i]
                       [(quot i classes) (get endings (rem i classes))])
                     (range (*' (count indices) classes)))
        width (count states)
        zeros (vec (repeat width 0))
        observation (fn ending-row [[_ ending]]
                      (mapv (fn indicator [class] (if (= class ending) 1 0)) endings))
        transition (fn trial-transition [i]
                     (let [law (:law (rows i))
                           next (reduce-kv (fn [v j p] (assoc v (+' (*' i classes) j) p))
                                           zeros law)]
                       (vec (repeat width next))))
        novelty (mapv (fn state-novelty [[i _]] (:novelty (rows i))) states)]
    {:states states :observations endings :actions indices :horizon 1
     :A (mapv observation states) :B (mapv transition indices)
     :D (assoc zeros 0 1) :C [preference preference] :preference-extension :repeat-last
     :novelty (vec (repeat (count endings) novelty))
     :E {:policies (mapv vector indices) :weights habit}
     :beta-prior temperature :delta-beta 0 :record-options {:fuel fuel :n 256}}))

(defn intended-settings
  "QTrialRecord.QSame for the SelectionCascadeTrial.trial requested by rows
   and inputs. Use the same normalized model as the run."
  [rows inputs]
  {:pre [(vector? rows) (map? inputs)]}
  (engine/intended-settings (engine/begin (trial-model rows inputs))))

(defn- mass-inputs
  "SelectionCascadeTrial.taskMass. Free energy is zero and temperature
   is shared. These exact inputs witness equality without comparing boxes."
  [row inputs]
  [(:law row) (:preference inputs) (:novelty row) (get (:habit inputs) (:index row))])

(defn- tie-signatures
  "SelectionCascadeTrial.taskMass. Read exact inputs for positive-weight rows."
  [rows]
  (let [pending (seq rows)]
    ^{:decreases (count pending)}
    (loop [pending pending signatures {}]
      (if (nil? pending)
        signatures
        (let [{:keys [index mass-inputs]} (first pending)
              [law pref novelty habit] mass-inputs
              signatures (if (pos? habit)
                           (assoc signatures index [0 [law pref novelty] habit])
                           signatures)]
          (recur (next pending) signatures))))))

(defn- certify-tie
  "SelectionCascadeTrial.exactG and taskMass. The generic state signatures
   distinguish row slots. At horizon one the pushed law, preference and
   novelty give the complete G class, with common F = 0. Supply these
   classes to the engine's tie checker before it assembles the record."
  [state scored]
  (let [selection (:action state)]
    (if (= :action-masses-overlap (:reason selection))
      (let [certified (action/certify-tie selection (:policies state) 0 (tie-signatures scored))
            result (assoc certified :masses (:masses selection))]
        (-> state
            (assoc :action result)
            (assoc-in [:record :step 0 :engine-action] result)))
      state)))

(defn- scored-rows
  "SelectionCascadeTrial.exactG and taskMass. Zip the finite rows, G and masses."
  [rows scores masses inputs]
  (let [rows (seq rows)]
    ^{:decreases (count rows)}
    (loop [rows rows scores scores masses masses result []]
      (let [scores (seq scores)
            masses (seq masses)]
        (if (and rows scores masses)
          (let [row (first rows)
                result (conj result (assoc row
                                          :g (select-keys (first scores) [:lo :hi])
                                          :mass (first masses)
                                          :mass-inputs (mass-inputs row inputs)))]
            (recur (next rows) (rest scores) (rest masses) result))
          result)))))

(defn trial
  "SelectionCascadeTrial.bel, free, exactG and mass. Received.nothing has
   the same unit likelihood and zero F as the all-ones soft observation.
   The engine's direct-model RunValid certificate checks the stored posterior."
  [rows inputs]
  (let [started (engine/begin (trial-model rows inputs))]
    (if (:reason started)
      {:refusal [:trial (:reason started)]}
      (let [first-step (engine/step fuel started {:kind :nothing})]
        (if (:reason first-step)
          {:refusal [:trial (:reason first-step)]}
          (let [state (:state first-step)
                scored (scored-rows rows (:G state) (get-in state [:action :masses]) inputs)
                last-step (engine/step fuel (certify-tie state scored) {:kind :nothing})
                finished (if (:reason last-step) last-step (engine/finish (:state last-step)))]
            (cond
              (= :action-masses-overlap (:reason finished))
              {:rows scored :refusal [:unseparated :mass (:candidates finished)]}
              (not= :valid (get-in finished [:verdict :run]))
              {:refusal [:trial (or (:reason finished) :invalid-certificate)]}
              :else {:rows scored :record (:record finished) :certificate (:verdict finished)})))))))

(def tags
  "SelectionDecision.tag."
  {:only-what-can-start-now 0 :prepare-the-ground 1 :what-others-wait-on-first 2
   :find-out-before-building 3 :serves-a-way 4})

(defn code
  "SelectionDecision.code."
  [policy]
  (mapv tags (:patterns policy)))

(defn alternative
  "SelectionDecision.Alternative and key."
  [row]
  [(:pick row) (code (:policy row))])

(defn group
  "SelectionDecision.group."
  [rows key]
  (let [pending (seq rows)]
    ^{:decreases (count pending)}
    (loop [pending pending indices #{}]
      (if (nil? pending)
        indices
        (let [row (first pending)
              indices (if (= key (alternative row)) (conj indices (:index row)) indices)]
          (recur (next pending) indices))))))

(defn stop-interval
  "SelectionDecision.eligible. A symbolic stop represents exactly
   KL(law || preference) minus novelty, for the strict equality case."
  [stop-g]
  (if (map? stop-g)
    (g-interval (real/kl fuel (:law stop-g) (:preference stop-g))
                (:novelty stop-g))
    {:lo stop-g :hi stop-g}))

(defn eligible
  "SelectionDecision.eligible, with strict comparison to the exact stop."
  [{:keys [pick g index law novelty]} {:keys [stop-g preference]}]
  (when pick
    (let [stop (stop-interval stop-g)]
      (cond
        (= stop-g {:law law :preference preference :novelty novelty}) false
        (< (:hi g) (:lo stop)) true
        (>= (:lo g) (:hi stop)) false
        :else {:refusal [:unseparated :stop-g [index :stop]]}))))

(defn named?
  "WholeClickUnnamed.named and sameTarget. Picked alternatives retain the
   actual link, including a named empty set, or nil for an unnamed row."
  [row]
  (some? (:link row)))

(defn priority?
  "WholeClickUnnamed.priority. Only an eligible named alternative suffices."
  [eligible-rows]
  (boolean (some named? eligible-rows)))

(defn weight
  "WholeClickUnnamed.habit and ordinary. With priority, unnamed alternatives
   still have scores and eligibility but no posterior mass."
  [priority row]
  (if (and priority (not (named? row))) 0 1))

(defn- compare-mass
  "SelectionDecision.best. Equal exact inputs imply the same mass.
   Otherwise only disjoint enclosures establish an order."
  [a b]
  (cond
    (= (:mass-inputs a) (:mass-inputs b)) 0
    (> (get-in a [:mass :lo]) (get-in b [:mass :hi])) 1
    (< (get-in a [:mass :hi]) (get-in b [:mass :lo])) -1
    :else {:refusal [:unseparated :mass [(:index a) (:index b)]]}))

(defn- lower-mass [row]
  (get-in row [:mass :lo]))

(defn best
  "SelectionDecision.best over eligible rows. Discard provably dominated
   rows before comparing possible leaders in the finite input's row order."
  [rows]
  (if (empty? rows)
    ;; decide handles an empty menu before best. Preserve max's empty-call error.
    (apply max [])
    (let [floor (reduce max (lower-mass (first rows)) (mapv lower-mass (rest rows)))
          leaders (filterv (fn reaches-floor? [row] (>= (get-in row [:mass :hi]) floor)) rows)
          first-leader (first leaders)]
      (or (some (fn first-unseparated [row]
                  (let [comparison (compare-mass first-leader row)]
                    (when (:refusal comparison) comparison)))
                (rest leaders))
          leaders))))

(defn tied
  "SelectionDecision.tied. Twins contribute one alternative."
  [leaders]
  (set (mapv alternative leaders)))

(defn- alternative-order
  "Lexicographic order on target then pattern tags, with shorter prefixes first."
  [[t a] [u b]]
  (let [by-target (compare t u)]
    (if (zero? by-target)
      (let [left a]
        ^{:decreases (count left)}
        (loop [left left right b]
          (let [left (seq left)
                right (seq right)]
            (if (and left right)
              (let [order (compare (first left) (first right))]
                (if (zero? order)
                  (recur (rest left) (rest right))
                  order))
              (compare (count a) (count b))))))
      by-target)))

(defn draw-at
  "SelectionDecision.drawAt. An empty set has no alternative. A singleton uses no draw."
  [keys draw]
  (let [size (count keys)]
    (cond
      (zero? size) nil
      (= 1 size) [(first keys) nil]
      (and (some? draw) (<= 0 draw) (< draw 1))
      (let [position (*' draw size)]
        [(nth (sort alternative-order keys)
              (if (integer? position) position (quot (numerator position) (denominator position))))
         draw]))))

(defn- eligibility-flags
  "SelectionDecision.eligible for every row in the finite menu."
  [rows inputs]
  (mapv (fn eligible-flag [row] (eligible row inputs)) rows))

(defn- eligible-rows
  "SelectionDecision.eligible. Only true flags enter the selected rows."
  [rows flags]
  (let [i 0]
    ^{:decreases (-' (count flags) i)}
    (loop [i i kept []]
      (if (= i (count flags))
        kept
        (recur (inc' i) (if (true? (get flags i)) (conj kept (rows i)) kept))))))

(defn- row-index
  "SelectionDecision.group. Read the row's original index."
  [row]
  (:index row))

(defn- flag-refusal
  "SelectionDecision.Refusal. Retain the whole refusal flag."
  [flag]
  (when (:refusal flag) flag))

(defn decide
  "SelectionDecision.decide and Outcome. Retain the comparison for
   SelectionExplanation.compare even when a draw is missing or invalid."
  [field rows inputs]
  (let [flags (eligibility-flags rows inputs)
        kept (eligible-rows rows flags)
        eligible (set (mapv row-index kept))
        empty-field? (empty? field)
        refusal (when-not empty-field? (some flag-refusal flags))]
    (cond
      empty-field? {:outcome :abstain-empty-field :eligible #{} :tied #{}}
      refusal refusal
      (empty? kept) {:outcome :stop-epoch :eligible #{} :tied #{}}
      :else
      (let [leaders (best kept)]
        (if (:refusal leaders)
          (assoc leaders :eligible eligible)
          (let [keys (tied leaders)]
            (if-let [[key used] (draw-at keys (:draw inputs))]
              {:outcome :chosen :alternative key :indices (group rows key)
               :eligible eligible :tied keys :used used}
              {:refusal [:draw] :eligible eligible :tied keys})))))))

(def ^:private required-inputs
  [:stop-g :temperature :habit :draw :focus :relation :preference
   :store :observations :kernel :promised])

(defn missing-input
  "Name the first missing argument of SelectionDecision.run."
  [inputs]
  (some (fn missing-argument [argument]
          (when (or (not (contains? inputs argument))
                    (and (not= :draw argument) (nil? (inputs argument))))
            [:missing-argument argument]))
        required-inputs))

(defn- trial-inputs
  "WholeClickUnnamed.weights on the expanded, ungrouped menu. Preserve
   the caller's habit for ordinary SelectionDecision trials."
  [menu inputs rows]
  (if (some (fn unnamed-kind? [kind] (= :none kind)) (:kinds menu))
    (let [flags (eligibility-flags rows inputs)]
      (or (some flag-refusal flags)
          (let [priority (priority? (keep-indexed (fn eligible-row [i flag]
                                                   (when (true? flag) (rows i))) flags))]
            (assoc inputs :habit (mapv (fn row-weight [row] (weight priority row)) rows)))))
    inputs))

(defn selection-settings
  "The SelectionDecision.run trial settings for freshly scored rows."
  [menu inputs rows]
  {:pre [(map? menu) (map? inputs) (vector? rows)]}
  (intended-settings rows (trial-inputs menu inputs rows)))

(defn- score-rows
  "SelectionDecision.run. Score the finite list once, in policy order."
  [menu inputs policies]
  (let [pending (seq policies)]
    ^{:decreases (count pending)}
    (loop [pending pending i 0 rows []]
      (if (nil? pending)
        rows
        (let [row (assoc (score-policy menu inputs (first pending)) :index i)]
          (recur (next pending) (inc' i) (conj rows row)))))))

(defn run
  "SelectionDecision.run. A fault at the least row index prevents trial
   formation. Otherwise all rows, including those without a pick, enter it."
  [{:keys [field policies] :as menu} inputs]
  (cond
    (:refusal menu) menu
    (missing-input inputs) {:refusal (missing-input inputs)}
    (empty? policies) (if (empty? field) {:outcome :abstain-empty-field :rows []}
                          {:refusal [:empty-menu] :rows []})
    :else
    (let [rows (score-rows menu inputs policies)]
      (if-let [cause (some fault rows)]
        {:rows rows :refusal cause}
        (let [scoring (trial-inputs menu inputs rows)
              result (if (:refusal scoring) (assoc scoring :rows rows) (trial rows scoring))]
          (if (:refusal result)
            result
            (merge result (decide field (:rows result) scoring))))))))

(defn bounded-run
  "SelectionBoundedChoice.Bounded.run. Check the work before any reading
   or scoring. Only a successful decision has a receipt."
  [{:keys [work budget] :as menu} inputs]
  (if-let [refusal (or (:refusal menu) (menu/budget-refusal work budget))]
    {:refusal refusal}
    (let [result (run menu inputs)]
      (if (:refusal result)
        result
        (assoc result :receipt [work budget])))))
