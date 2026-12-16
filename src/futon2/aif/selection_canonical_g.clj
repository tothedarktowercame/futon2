(ns futon2.aif.selection-canonical-g
  "Selection-run G over cascades: the canonical cascade G the inner loop already
  uses (cascade-coapply-g/compare-at-horizon), applied to task-selection cascades.
  Lean: DarkTower.WarMachine.SelectionGOverCascades (selectionG := cascadeGrainG).

  Joe, 2026-11-13: \"it is G over policies, so a different cascade (including a
  different pattern) should have a different G even if it chooses the same
  ticket\"; class route. The pick is unchanged (selection-cascade/cascade-pick, moved from the deleted outer-score); what
  changes is that each cascade's patterns, interpreted from their @guard and
  @predicts, drive a token trajectory that the shared class-emission channel
  (cascade-shape-g/class-emission-model) observes: the pick's ending class once
  [pick :can-begin] holds, not-yet-evaluated before. Stopping is the empty
  policy: one unit whose guard never holds, so no transition and no novelty
  (Lean: a candidate with no patterns; the Clojure candidate check requires a
  unit). theta 1 and Beta(1,1) counts are documented defaults, fixed (Joe: \"We
  don't need it to self-improve\").

  Tokens are target-qualified, [target token], in one shared state, as the work
  run's family scoring does; each cascade's patterns read and write only its
  pick's tokens, which equals the Lean per-candidate initial state."
  (:require [clojure.set :as set]
            [futon2.aif.cascade-coapply-g :as canonical]
            [futon2.aif.cascade-model-manifest :as model]
            [futon2.aif.cascade-observation-scoring :as scorer]
            [futon2.aif.cascade-shape-g :as shape]
            [futon2.aif.load-identity :as load-identity]
            [futon2.aif.outcome-modalities :as om]))

(load-identity/register! *ns* *file*)

(def interpretations
  "Lean SelectionGOverCascades.interpret, from each pattern's @guard and @predicts."
  {"only-what-can-start-now"   {:consumes #{:ready} :forbids #{:unmet-need} :produces #{:can-begin}}
   "the-operator-asked"        {:consumes #{:operator-ask} :forbids #{} :produces #{:operator-recognises-delivery}}
   "what-others-wait-on-first" {:consumes #{:ready :unblocks} :forbids #{} :produces #{:ready-count-rises}}
   "prepare-the-ground"        {:consumes #{:cone :named-later-item} :forbids #{} :produces #{:later-item-reshaped}}
   "find-out-before-building"  {:consumes #{:undetermined} :forbids #{} :produces #{:design-decided}}
   "serves-a-way"              {:consumes #{:ready :placed-work} :forbids #{:non-work-placement} :produces #{:reason-names-way}}})

(def ^:dynamic *extra-interpretations*
  "Test seam: fixtures bind interpretations for their synthetic patterns here,
  stated in the test file. Production leaves it empty."
  {})

(defn- tag [target ks] (into #{} (map #(vector target %)) ks))

(defn- status-of [fact] (some-> (:status fact) name))

(defn fact-tokens
  "Lean initialTokens: the selected task's whole-task facts as tokens."
  ([target fact] (fact-tokens target fact nil))
  ([target fact relation-class]
  (let [placement (:placement fact)
        placed? (and (seq (:ways placement))
                     (= "work" (some-> (:action placement) name))
                     (not= "absent" (some-> (:status placement) name)))
        present? (and placement (not= "absent" (some-> (:status placement) name)))]
    (tag target
         (cond-> #{}
           (= "ready" (status-of fact)) (conj :ready)
           (= "undetermined" (status-of fact)) (conj :undetermined)
           (pos? (or (:unblocks fact) 0)) (conj :unblocks)
           (pos? (or (:cone fact) 0)) (conj :cone)
           (= :present (get-in fact [:named-later-item :status])) (conj :named-later-item)
           (= :focus relation-class) (conj :operator-ask)
           placed? (conj :placed-work)
           (and present? (not placed?)) (conj :non-work-placement)
           (some #(not= :met (:resolution %)) (:prerequisites fact)) (conj :unmet-need))))))

(defn- pattern-record
  ([target interp] (pattern-record target interp #{}))
  ([target {:keys [consumes forbids produces]} after]
  (let [present (into (tag target consumes) after) absent (tag target forbids) out (tag target produces)]
    {:guard {:status :interpreted :operator :and :clauses [{:present present :absent absent}]}
     :transition {:status :interpreted :operator :union :produces out}
     :produces out :forbids absent :theta 1 :theta-source :documented-default})))

(def ^:private stop-unit [::stop :inert])
(def ^:private stop-pattern
  {:guard {:status :interpreted :operator :and :clauses [{:present #{[::stop :never]} :absent #{}}]}
   :transition {:status :interpreted :operator :union :produces #{[::stop :never]}}
   :produces #{[::stop :never]} :forbids #{} :theta 1 :theta-source :documented-default})

(def class-of-relation
  {:focus :focused :associated :related :useful-elsewhere :unrelated})

(def ^:private stop-acceptance
  "The empty policy never establishes this, so at the horizon its channel emits
  the null outcome :ending/not-yet-evaluated (E-kimi-task-592: the stop model
  declares :no-acceptance-ending; Smith 2022 :514, no preference for or
  against the starting outcome)."
  [:no-pick :can-begin])

(defn- picks-of
  "The ordered picks of a menu entry: :picks for a chain, else its one :pick."
  [{:keys [pick picks]}]
  (vec (remove #(or (nil? %) (= :no-pick %)) (or picks [pick]))))

(defn candidate
  "One menu cascade (:id :patterns :pick, or :picks for a chain) as a
  co-application candidate, under INTERPS (pattern id -> {:consumes :forbids
  :produces}).  A chain is a semilattice over its picks (Joe, 2026-11-13: a
  cascade \"might select 8 first b/c it anticipates selecting 10 next\"): the
  units on pick k also require [pick k-1 :can-begin], so a later pick's patterns
  fire only once the earlier pick can begin.  The candidate's target is its
  first pick, which is what the click enacts."
  [interps {:keys [id patterns] :as entry}]
  (let [picks (picks-of entry)]
    (if (or (empty? picks) (empty? patterns))
      ;; No pick, or a cascade enacting no pattern: the empty policy (Lean: no
      ;; patterns). Nothing fires, the pick never can-begin, the channel emits
      ;; stop-the-line at the horizon.
      {:id id :kind :cascade-candidate :target (or (first picks) :no-pick)
       :patterns [stop-unit]
       :precedence {:co-apply {:units [stop-unit] :descent [] :patterns {stop-unit stop-pattern}}}}
      (do
        (when-let [missing (seq (remove interps (distinct patterns)))]
          (throw (ex-info "Task-selection pattern has no interpretation"
                          {:status :refused :reason :missing-interpretation :patterns (vec missing)})))
        (let [records (for [[k t] (map-indexed vector picks)
                            p (distinct patterns)]
                        [[p t] (pattern-record t (interps p)
                                               (if (pos? k) #{[(nth picks (dec k)) :can-begin]} #{}))])
              units (mapv first records)]
          {:id id :kind :cascade-candidate :target (first picks) :patterns units
           :precedence {:co-apply {:units units :descent [] :patterns (into {} records)}}})))))

(def ^:dynamic *epoch-start*
  "Comparison seam (tests only, as *extra-interpretations*): where epoch k >= 2
  of a chain starts. Production is :previous-epoch (Parr B.4: B_pi applied to
  the previous epoch's predicted state). :initial-belief restarts each epoch
  from D, which is what a fresh D at click k would give; tests bind it only to
  print that value beside the real one. Epoch 1 starts from D either way."
  :previous-epoch)

(defn epoch-candidate
  "R14 piece 2a: the chain's action at click epoch K (0-based), as a
  co-application candidate: the units of pick K alone (a chain is a policy
  over click epochs; pick k is its action at click k). For K >= 1 each unit
  still requires [pick K-1 :can-begin] as in `candidate`; pick 0's units
  carry no such guard, as in `candidate`. Its target is pick K, so the class
  channel emits pick K's ending. Nil when the entry has no pick K or no
  patterns."
  [interps {:keys [id patterns] :as entry} k]
  (let [picks (picks-of entry)]
    (when (and (<= 0 k) (< k (count picks)) (seq patterns))
      (let [t (nth picks k)
            records (for [p (distinct patterns)]
                      [[p t] (pattern-record t (interps p)
                                             (if (pos? k) #{[(nth picks (dec k)) :can-begin]} #{}))])
            units (mapv first records)]
        {:id [id ::epoch k] :kind :cascade-candidate :target t :patterns units
         :precedence {:co-apply {:units units :descent [] :patterns (into {} records)}}}))))

(defn fired-units
  "The units that fire along CAND's trajectory from STATE over H epochs: with theta
  1 the co-application transition is deterministic, so this is the union of the
  enabled frontiers (cascade-model-manifest/enabled-frontier, the scorer's own).
  The empty policy fires nothing."
  [cand state h]
  (let [{:keys [units descent patterns]} (get-in cand [:precedence :co-apply])]
    (loop [s state t 0 fired #{}]
      (let [frontier (when (< t h) (model/enabled-frontier units descent patterns s))]
        (if (empty? frontier)
          (vec (sort-by pr-str (remove #(= stop-unit %) fired)))
          (recur (into s (mapcat #(:produces (patterns %)) frontier)) (inc t) (into fired frontier)))))))

(defn belief-fired-units
  "The units that fire along CAND's trajectory from BELIEF ({state mass}) over
  H epochs: fired-units from every state BELIEF gives positive mass, joined.
  With theta 1 the co-application step is deterministic per state, so this is
  fired-units' rule (the union of the enabled frontiers) applied to each
  support state; nothing fires from a nil belief."
  [cand belief h]
  (vec (sort-by pr-str (into #{} (mapcat (fn [[s m]] (when (pos? m) (fired-units cand s h))))
                             belief))))

(defn units->patterns
  "The distinct pattern names of UNITS, sorted, the stop unit removed: the one
  projection from units to the task-selection patterns Requirements Q12 reads."
  [units]
  (vec (sort (distinct (map #(str (first %)) (remove #(= stop-unit %) units))))))

(defn fired-patterns
  "The task-selection patterns that fire along CAND's trajectory (Requirements Q12
  reads it): the distinct pattern names of fired-units."
  [cand state h]
  (units->patterns (fired-units cand state h)))

(defn predicted-parameters
  "The parameter posterior a cascade predicts (Requirements Q11): each task-selection
  pattern it fires, from the Beta(1,1) prior the scorer's novelty term uses, after
  one success at theta 1 per fired unit: [2 1] for one unit, [3 1] when a chain
  fires the pattern on two picks.  FIRED has one entry per fired unit.  Keyed by pattern, not by pattern and task:
  the parameter is the pattern's reliability, so two picks under the same patterns
  predict the same posterior (the click-12 facade stays visible to Q11).  The
  empty policy predicts no change: {}."
  [fired]
  (into (sorted-map) (map (fn [[p n]] [(str p) [(inc n) 1]])) (frequencies (map str fired))))

(def max-r1-joint
  "Most linked picks in one menu before the R1 joint belief refuses
  (:r1-joint-too-large). 2^10 states per candidate is the enumeration bound;
  we never truncate and never approximate (Joe 2026-11-25, E4)."
  10)

(defn benefit-below-token
  "SelectionR1's token: the pick's linked benefit is below CAPABILITY. No
  task-selection pattern consumes, forbids or produces it
  (interpret_ignores_benefitBelow), so the trajectory carries its mass
  unchanged."
  [pick]
  [pick :benefit-below])

(defn- r1-belief
  "The SelectionR1 initial belief over token sets. R1-OF maps a pick to
  futon3c.cascade.live-r1/item-r1's result:

    {:status :linked :below q ...}  -- mass q on the pick's fact tokens WITH
                                       [pick :benefit-below], 1-q without
    {:status :unlinked}             -- the token is present deterministically
                                       (q = 1: exactly today's point mass)
    {:status :refused :reason ..}   -- refuses selection, typed :r1-refused

  The joint is the product over the LINKED picks' two-point mixtures (the
  Lean states the mixture per pick; benefits are independent under R1).
  Zero-mass components are dropped, so q = 1 is byte-identical to the
  pre-E4 point mass (predEnding_class_q_one). Refuses :r1-joint-too-large
  with the count over max-r1-joint linked picks. Returns
  {:belief {state mass} :r1 {pick sanitised-item-r1-result}}."
  [picks r1-of base-state]
  (let [r1-by-pick (into {} (map (fn [p] [p (r1-of p)])) picks)
        _ (doseq [[p r] r1-by-pick]
            (when (= :refused (:status r))
              (throw (ex-info "R1 refused for a menu pick"
                              {:status :refused :kind :r1-refused :pick p
                               :detail (:reason r)})))
            (when-not (contains? #{:linked :unlinked} (:status r))
              (throw (ex-info "R1 result for a menu pick is neither linked, unlinked nor refused"
                              {:status :refused :kind :r1-refused :pick p
                               :detail (:status r)}))))
        linked (vec (sort-by pr-str (filter #(= :linked (:status (r1-by-pick %))) picks)))
        _ (when (< max-r1-joint (count linked))
            (throw (ex-info "R1 joint belief over linked picks is too large to enumerate"
                            {:status :refused :kind :r1-joint-too-large
                             :count (count linked) :bound max-r1-joint})))
        _ (doseq [p linked]
            (let [q (:below (r1-by-pick p))]
              (when-not (and (number? q) (<= 0 q 1))
                (throw (ex-info "R1 :below must be a number in [0, 1]"
                                {:status :refused :kind :r1-refused :pick p
                                 :detail q})))))
        base (into base-state (map benefit-below-token)
                   (filter #(= :unlinked (:status (r1-by-pick %))) picks))]
    {:belief
     (reduce (fn [belief p]
               (let [q (:below (r1-by-pick p))]
                 (into {}
                       (mapcat (fn [[state mass]]
                                 (cond-> []
                                   (pos? q)
                                   (conj [(conj state (benefit-below-token p)) (*' mass q)])
                                   (pos? (-' 1 q))
                                   (conj [state (*' mass (-' 1 q))]))))
                       belief)))
             {base 1}
             linked)
     :r1 (into {} (map (fn [[p r]]
                         [p (select-keys r [:status :benefits :below :log-hash
                                            :calibration :via :why :benefit-notes])]))
               r1-by-pick)}))

(defn scoring-context
  "R14 piece 5b: everything score builds once per call and every epoch of
  every policy shares, as a value: the candidates, the initial belief D
  (:belief), the shared token universe, the horizon h, the class-emission
  model of each menu entry (:model-for), the compare-at-horizon options,
  and the empty action's candidate and model. Built from the same arguments
  as score (TRIAL-LENGTH is not needed here). Pure; holds no beliefs beyond D.
  Callers outside score pass it to epoch-step."
  ([entries facts interps r1-of]
   (scoring-context entries facts interps r1-of nil))
  ([entries facts interps r1-of a-counts]
  (let [stop-id ::stopping
        all (conj (vec entries) {:id stop-id :patterns [] :pick :no-pick})
        interps (merge interps *extra-interpretations*)
        cands (mapv #(candidate interps %) all)
        picks (distinct (mapcat picks-of entries))
        relation-by-pick (into {} (mapcat (fn [entry]
                                            (map (fn [pick]
                                                   [pick (:relation-class entry)])
                                                 (picks-of entry)))
                                          entries))
        state (into #{} (mapcat #(fact-tokens % (get facts %) (get relation-by-pick %))) picks)
        ;; SelectionR1 (E4): the initial belief is the product of the linked
        ;; picks' below-CAPABILITY mixtures; unlinked picks keep the point
        ;; mass. No pattern touches the benefit token, so fired-unit
        ;; computation stays on the deterministic base state.
        {:keys [belief r1]} (r1-belief picks r1-of state)
        h (max 1 (min scorer/max-horizon
                      (reduce max 1 (map #(count (get-in % [:precedence :co-apply :units])) cands))))
        universe (set/union state #{stop-acceptance}
                            (into #{} (map benefit-below-token) picks)
                            ;; every pick's acceptance, even when no pattern of its
                            ;; cascade produces it (the channel requires acceptance in U)
                            (into #{} (map #(vector % :can-begin)) picks)
                            (into #{} (mapcat (fn [c] (mapcat (fn [p] (concat (get-in p [:guard :clauses 0 :present])
                                                                              (:produces p) (:forbids p)))
                                                              (vals (get-in c [:precedence :co-apply :patterns])))))
                                  cands))
        model-for (fn [{:keys [id pick relation-class]}]
                    (if (or (nil? pick) (= :no-pick pick))
                      [id (assoc (shape/class-emission-model :no-pick universe #{stop-acceptance} h :unrelated
                                                             {:status :synthetic :source "selection stopping: the empty policy observes the null outcome"}
                                                             shape/ruled-terminal-distribution a-counts)
                                 ;; E-kimi-task-592: the empty policy reaches no
                                 ;; acceptance; its ending is the null outcome
                                 ;; (Smith 2022 :514), not :stop-the-line.
                                 :no-acceptance-ending :ending/not-yet-evaluated)]
                      [id (assoc (shape/class-emission-model pick universe #{[pick :can-begin]} h
                                                             (get class-of-relation relation-class :unknown)
                                                             {:status :synthetic :source "selection class route: pick class once can-begin holds (Joe 2026-11-13)"}
                                                             shape/ruled-terminal-distribution a-counts)
                                 ;; SelectionR1 (E4): the pick's class counts
                                 ;; as its ending only while its linked
                                 ;; benefit is below CAPABILITY.
                                 :benefit-below-token (benefit-below-token pick))]))
        schedule (into {} (for [tau (range 1 (inc h))]
                            [tau (if (= tau h) (om/modality-entry shape/ruled-terminal-distribution) om/null-preference)]))
        fired-of (into {} (map (fn [c] [(:id c) (set (fired-units c state h))])) cands)
        picks-by-id (into {} (map (juxt :id picks-of)) all)
        ;; Parameters are per pattern (Requirements Q11): a pattern's unit on a
        ;; chain's k-th pick starts from the posterior its firings on the
        ;; earlier picks of the same chain leave, Beta(1 + n, 1), so a pattern
        ;; repeated along a chain is less novel than a second, different
        ;; pattern (Lucy 2026-11-13, wm-click-3e072695: serves-a-way on 09 and
        ;; the chain 09 then 10 under only-what-can-start-now tied at
        ;; Beta(1,1) per unit). A single-pick cascade keeps Beta(1,1).
        counts-for (fn [c]
                     (let [picks (picks-by-id (:id c)) fired (fired-of (:id c))
                           index (zipmap picks (range))]
                       (into {} (map (fn [[p t :as u]]
                                       [u [(inc (count (filter #(and (= p (first %))
                                                                     (< (get index (second %) -1)
                                                                        (get index t -1)))
                                                               fired)))
                                           1]]))
                             (get-in c [:precedence :co-apply :units]))))
        opts {:horizon-steps h
              :pattern-counts (into {} (map (fn [c] [(:id c) (counts-for c)])) cands)
              :observation-model-of (into {} (map model-for all))
              :a-counts a-counts
              :authorized-class-preference schedule
              :require-ruled-class-kernel? true
              :prediction-context {:occurrence-id [:selection-comparison (mapv :id all)] :tau h}}
        ;; R14 piece 1: the empty action's inert candidate (the candidate of
        ;; the pickless entry, the same one the stopping row is scored with).
        ;; Its guard never holds, so it fires nothing -- the SPM held state
        ;; (B identity): the state does not move and the epoch emits o = A.s
        ;; of the carried state. A padded epoch AFTER a pick overrides the
        ;; candidate's :target with the last pick and scores it under the last
        ;; pick's emission model (epoch-step's :held mode); :target is not
        ;; cosmetic -- class-of-state matches the query target against the
        ;; acceptance tokens' first element, so the :no-pick target would
        ;; emit {:stop-the-line 1} from any belief. Only the stopping policy
        ;; from D scores this candidate under the stop emission model below.
        stop-cand (candidate interps {:id [stop-id ::empty-epoch] :patterns [] :pick :no-pick})]
    {:stop-id stop-id :all all :interps interps :cands cands :picks picks
     :state state :belief belief :r1 r1 :h h :universe universe :opts opts
     :model-for model-for
     :entry-by-id (into {} (map (juxt :id identity)) all)
     :candidate-by-id (into {} (map (juxt :id identity)) cands)
     :stop-cand stop-cand
     :stop-model (second (model-for {:id (:id stop-cand) :pick :no-pick}))})))

(defn- horizon-step
  "Run CAND from belief B under MODEL with PATTERN-COUNTS through
  compare-at-horizon: [scored-row-or-nil raw-result]."
  [{:keys [opts]} b cand model pattern-counts]
  (let [res (canonical/compare-at-horizon
             {:cascade-belief b} [cand]
             (assoc opts
                    :observation-model-of {(:id cand) model}
                    :pattern-counts {(:id cand) pattern-counts}))]
    [(when (vector? res) (first res)) res]))

(defn epoch-step
  "R14 piece 5b: one click epoch of one policy from the GIVEN belief, under
  the action's model. CTX is (scoring-context ...). ACTION is
  {:policy id :epoch k}, the k-th action (1-based) of the menu entry (or
  the stopping policy) ID, or {:policy :stop :epoch k}, the empty action at
  trial epoch k. Returns {:q emitted-class-distribution :belief-after
  predicted-horizon-belief :units applied-units :G the-epoch's-G :model
  emission-model :target its-target :fired-units fired} (:G, :model and
  :target from R14 piece 5c, for selection-remaining-g; score reads only :q
  :belief-after :units). A scored step also carries :fired-units, a delay
  of the units
  that fire from BELIEF in this step (belief-fired-units: fired-units' rule
  from each state BELIEF gives mass), which Requirements Q12 reads; :units
  are the candidate's, and a chain pick whose guard
  [previous-pick :can-begin] never holds fires none of them;
  when the epoch cannot be
  scored, :q is a typed {:status :no-ending-prediction :epoch k :pick p
  :reason r} and :belief-after is nil. A nil BELIEF gives
  :previous-epoch-absent.

  The action's model, as score uses it:
  - :stop: the scorer's stop candidate under the stop emission model
    (R14 piece 1), from BELIEF. With :held {:model M :target T} (R14 held
    epoch, E-kimi-task-592): the padded epoch after a pick -- the candidate
    is the same inert stop candidate with :target overridden to T (the last
    pick), scored under M (the last real epoch's model), so the held state
    emits under the pick's own channel while its units never re-fire
    (spm_MDP_VB_X.m:520-523; the pick's information gain is not re-earned).
  - epoch 1 of a policy with fewer than two picks (a single pick, or
    stopping): that policy's own candidate under its own emission model and
    pattern counts, the row score ranks (so epoch-step from D gives the
    row's prediction).
  - epoch k of a chain (R14 piece 2a, Parr 2022 B.3/B.4): pick k's units
    alone (epoch-candidate), under pick k's class model, from BELIEF, with
    the counts ca062096f gives pick k: each pattern's Beta(1 + n, 1), n its
    firings on the chain's earlier picks, read from the chain's own
    :pattern-counts entry (one counting rule, counts-for). The stop and held
    epochs keep Beta(1,1) on the stop unit, which has no pattern. In score BELIEF is the previous epoch's predicted horizon
    belief, the policy's own B_pi applied forward, never a new D."
  [ctx belief {:keys [policy epoch] :as action}]
  (let [{:keys [interps entry-by-id candidate-by-id model-for stop-cand stop-model
                universe h]} ctx
        stop? (= :stop policy)
        entry (when-not stop? (entry-by-id policy))
        _ (when-not (or stop? entry)
            (throw (ex-info "epoch-step: no such policy in the scoring context"
                            {:status :refused :kind :unknown-policy :action action})))
        _ (when-not (and (integer? epoch) (pos? epoch))
            (throw (ex-info "epoch-step: epoch must be a positive integer"
                            {:status :refused :kind :epoch-invalid :action action})))
        k (dec epoch)
        picks (when entry (picks-of entry))
        pk (if stop? :no-pick (get picks k))
        absent (fn [reason] {:status :no-ending-prediction :epoch epoch :pick pk
                             :reason reason})
        refused (fn [reason r res units]
                  {:q (assoc (absent reason)
                             :refusal (select-keys (or (:refusal r) res) [:status :kind :reason]))
                   :belief-after nil :units units})
        ;; R14 piece 5c: a scored epoch also carries its own G (the epoch
        ;; row's :G-cascade) and the model and target that emitted :q, so a
        ;; caller can condition :belief-after on the ending observed for it
        ;; (observation-model/condition-on-class). score reads neither.
        ;; R14 H2: and the epoch's own terms, so a summed G can show where
        ;; its total comes from. Under :want-free-energy/v1 the ranked
        ;; pragmatic term is :want-term (-ln chance) and G = want-term +
        ;; ambiguity - novelty (:combination); :risk is reported, never
        ;; ranked on (cascade-observation-scoring).
        ;; Q12: :fired-units are the units that fire from BELIEF in this
        ;; step (belief-fired-units, fired-units' rule), from the same
        ;; candidate and belief as the G this step returns; :units are the
        ;; candidate's, enabled or not. A delay: score never reads it (a
        ;; live menu's belief has up to 2^10 states per epoch), and
        ;; selection-remaining-g forces it.
        scored (fn [r cand model]
                 {:q (:prediction (last (get-in r [:certificate :steps])))
                  :belief-after (get-in r [:prediction :belief])
                  :units (get-in cand [:precedence :co-apply :units])
                  :fired-units (delay (belief-fired-units cand belief h))
                  :G (:G-cascade r)
                  :terms (let [t (get-in r [:certificate :g-terms])]
                           (cond-> {:risk (:risk t) :ambiguity (:ambiguity t)
                                    :novelty (:expected-information-gain t)
                                    :combination (:combination t)}
                             (contains? t :want-term) (assoc :want-term (:want-term t))))
                  :model model
                  :target (ffirst (:target-class model))})]
    (cond
      stop?
      (let [held (:held action)
            cand (if held (assoc stop-cand :target (:target held)) stop-cand)
            model (if held (:model held) stop-model)
            units (get-in cand [:precedence :co-apply :units])]
        (if (nil? belief)
          {:q (absent :previous-epoch-absent) :belief-after nil :units units}
;; Counts (ca062096f): the stop candidate's one unit is the stop
          ;; unit, which has no pattern, so it has no chain firings to count
          ;; and keeps Beta(1,1). A held epoch is the same inert candidate
          ;; (its guard never holds, so it fires nothing and earns no
          ;; information gain); it does not re-run the held pick's units, so
          ;; the pick's counts do not apply to it.
          (let [[r res] (horizon-step ctx belief cand model
                                      (into {} (map (fn [u] [u [1 1]])) units))]
            (if (= :scored (:status r))
              (scored r cand model)
              (refused :empty-epoch-refused r res units)))))

      (and (= 1 epoch) (< (count picks) 2))
      (let [cand (candidate-by-id policy)
            units (get-in cand [:precedence :co-apply :units])]
        (if (nil? belief)
          {:q (absent :previous-epoch-absent) :belief-after nil :units units}
          (let [model (second (model-for entry))
                [r res] (horizon-step ctx belief cand model
                                      (get-in ctx [:opts :pattern-counts policy]))]
            (if (= :scored (:status r))
              (scored r cand model)
              (refused :epoch-refused r res units)))))

      :else
      (let [rel (if (zero? k)
                  (:relation-class entry)
                  (get (:relation-classes entry) k ::absent))
            cand (epoch-candidate interps entry k)]
        (cond
          (nil? belief) {:q (absent :previous-epoch-absent) :belief-after nil :units nil}
          (nil? cand) {:q (absent :no-epoch-candidate) :belief-after nil :units nil}
          (= ::absent rel) {:q (absent :pick-relation-class-absent) :belief-after nil :units nil}
          :else
          (let [model (assoc (shape/class-emission-model
                              pk universe #{[pk :can-begin]} h
                              (get class-of-relation rel :unknown)
                              {:status :synthetic :source "R14 2a: pick k's class at click epoch k"}
                              shape/ruled-terminal-distribution
                              (get-in ctx [:opts :a-counts]))
                             :benefit-below-token (benefit-below-token pk))
                units (get-in cand [:precedence :co-apply :units])
                ;; ca062096f (2026-11-13): a pattern's unit on pick k starts
                ;; from the posterior its firings on the chain's earlier
                ;; picks leave, Beta(1 + n, 1). Pick k's units [p pick-k] are
                ;; units of the whole chain's candidate, so its counts are
                ;; the chain's own :pattern-counts entry (counts-for in
                ;; scoring-context), read here, never recounted.
                chain-counts (get-in ctx [:opts :pattern-counts policy])
                counts (into {} (map (fn [u] [u (get chain-counts u)])) units)
                _ (when-let [missing (seq (remove #(get chain-counts %) units))]
                    (throw (ex-info "epoch-step: a chain epoch's unit has no pattern count"
                                    {:status :refused :kind :pattern-count-absent
                                     :action action :units (vec missing)})))
                [r res] (horizon-step ctx belief cand model counts)]
            (if (= :scored (:status r))
              (scored r cand model)
              (refused :epoch-refused r res units))))))))

(defn score
  "Canonical G for every menu cascade and for stopping.
  ENTRIES: [{:id :patterns :pick :relation-class}]; FACTS: target -> fact map.
  INTERPS defaults to the library's executable patterns; a makeup may add its own
  (fixtures state their synthetic patterns' interpretations explicitly).
  An entry may carry :picks, an ordered chain whose first element is :pick.
  R1-OF (SelectionR1, E4) maps each pick to its item-r1 result. The 1/2-arity
  forms keep the pre-E4 point mass (every pick unlinked) for direct callers;
  outer-select never uses them -- it resolves futon3c.cascade.live-r1/item-r1
  or refuses :r1-unavailable, and tests pass an explicit fn.
  TRIAL-LENGTH (R14 piece 1) is T, the number of click epochs in a trial;
  the caller passes it (outer-select passes max-chain-depth) and score does
  not compute it. Given T, every scored row's :ending-predictions has length
  exactly T: a policy with fewer than T picks is padded with the empty
  action (SPM MDP.V: spm_MDP_VB_X.m:7 -- \"MDP.V(T - 1,P,F) - P allowable
  policies (T - 1 moves) over F factors\", so every policy is a full T-1-move
  sequence and a policy with fewer moves than the trial is completed by the
  held state, whose emission is o = A.s of the carried state,
  spm_MDP_VB_X.m:520-523), so single X -> [X stop stop],
  chain [X Y] -> [X Y stop], stopping -> [stop stop stop]. Each empty epoch
  runs the scorer's own stop candidate from the previous epoch's predicted
  belief. A chain with more than T picks refuses :chain-longer-than-trial.
  The forms without TRIAL-LENGTH keep the unpadded predictions (one per
  pick) and record no :trial-length.
  Returns {:by-id {id entry} :stopping entry :horizon h :fired {id names}
  :fired-units {id units} :r1 {pick result} :refusal r :trial-length T}."
  ([entries facts] (score entries facts interpretations))
  ([entries facts interps] (score entries facts interps
                                 (constantly {:status :unlinked})))
  ([entries facts interps r1-of] (score entries facts interps r1-of nil))
  ([entries facts interps r1-of trial-length]
   (score entries facts interps r1-of trial-length nil))
  ([entries facts interps r1-of trial-length a-counts]
  (when (some? trial-length)
    (when-not (and (integer? trial-length) (pos? trial-length))
      (throw (ex-info "Trial length must be a positive integer"
                      {:status :refused :kind :trial-length-invalid :trial-length trial-length})))
    (when-let [long-chains (seq (filter #(< trial-length (count (picks-of %))) entries))]
      (throw (ex-info "A chain has more picks than the trial has epochs"
                      {:status :refused :kind :chain-longer-than-trial :trial-length trial-length
                       :entries (mapv :id long-chains)}))))
  (let [{:keys [stop-id cands picks state belief r1 h opts entry-by-id] :as ctx}
        (scoring-context entries facts interps r1-of a-counts)
        results (canonical/compare-at-horizon {:cascade-belief belief} cands opts)
        rows (if (vector? results) results (:candidates results))
        ;; R14 piece 2a (Parr 2022 B.3/B.4): a chain is a policy over click
        ;; epochs, and the state at epoch k depends only on the actions up to
        ;; k. Epoch 1 of a chain applies pick 1's units alone from D; epoch
        ;; k >= 2 starts from the predicted horizon belief of epoch k-1 -- the
        ;; policy's own B_pi applied forward, never a new D -- and applies
        ;; pick k's units. A single pick or stopping has one epoch, its own
        ;; candidate from D. Every epoch, padded ones included, is one
        ;; epoch-step (R14 piece 5b: one code path). Only the previous
        ;; epoch's horizon belief is carried between epochs, in memory;
        ;; nothing is persisted but the emitted distributions. A chain row
        ;; also carries, in memory only, :epoch-units (prediction-summary
        ;; does not copy it). G and the row stay whole-chain (R5).
        pad
        (fn [row qs us bs b m t]
          ;; qs/us/bs: the epochs so far; b: the belief after the last one;
          ;; m/t: the last real epoch's emission model and its target (the
          ;; last pick). bs holds each epoch's starting belief (in memory
          ;; only).
          (if (nil? trial-length)
            ;; No T: the pre-piece-1 rows (a chain keeps :epoch-units).
            (cond-> (assoc row :ending-predictions qs)
              (< 1 (count qs)) (assoc :epoch-units us))
            (loop [k (count qs) b b qs qs us us bs bs]
              (if (>= k trial-length)
                (assoc row :ending-predictions qs :epoch-units us :epoch-beliefs (conj bs b)
                       :trial-length trial-length)
                (let [held (when (and m t) {:model m :target t})
                      {q :q nb :belief-after units :units}
                      (epoch-step ctx b (cond-> {:policy :stop :epoch (inc k)}
                                          held (assoc :held held)))]
                  (recur (inc k) nb (conj qs q) (conj us units) (conj bs b)))))))
        epoch-predictions
        (fn [row]
          (let [id (:cascade-id row)
                n (count (picks-of (entry-by-id id)))]
            (loop [k 0 b belief qs [] us [] bs [] m nil t nil]
              (if (>= k (max 1 n))
                (pad row qs us bs b m t)
                (let [{q :q nb :belief-after units :units m' :model t' :target}
                      (epoch-step ctx b {:policy id :epoch (inc k)})]
                  (recur (inc k)
                         (when nb (if (and (< 1 n) (= :initial-belief *epoch-start*)) belief nb))
                         (conj qs q) (conj us units) (conj bs b)
                         (or m' m) (or t' t)))))))
        rows (mapv (fn [row]
                     (if (= :scored (:status row))
                       (epoch-predictions row)
                       row))
                   rows)
        by-id (into {} (map (juxt :cascade-id identity)) rows)]
    (cond->
     {:by-id (dissoc by-id stop-id) :stopping (get by-id stop-id) :horizon h
     :named-later-items (into {} (map (fn [target]
                                       [target (get-in facts [target :named-later-item])])
                                     picks))
     :fired (into {} (map (fn [c] [(:id c) (fired-patterns c state h)])) cands)
     :fired-units (into {} (map (fn [c] [(:id c) (fired-units c state h)])) cands)
     :r1 r1
     :refusal (when-not (vector? results) results)}
     (some? trial-length) (assoc :trial-length trial-length)))))
