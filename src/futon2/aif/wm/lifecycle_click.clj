(ns futon2.aif.wm.lifecycle-click
  "LifecycleClick.SavedOn carries a mission and its ordered trail as EDN.
   A click can use several facts with separate citations. Typing goes
   only through LifecycleFirstFit.write."
  (:refer-clojure :exclude [apply update])
  (:require [clojure.set :as set]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-start :as start]))

(defn fresh
  "LifecycleClick.fresh and freshGoal. The caller supplies the particular
   fact owed by the sole starting row."
  [input fact]
  (let [mission (start/start input)]
    (if (:refusal mission)
      mission
      (let [id (get-in mission [:rows 0 :hole :id])]
        {:mission (assoc mission :want-of {id #{fact}}) :trail []}))))

(defn resume
  "LifecycleClick.Saved and resume. Preserve the saved pair, reporting
   a changed digest beside it. Only a fresh start gets an empty trail."
  [input saved]
  (let [{:keys [state source-changed? refusal]} (start/initial (:mission saved) input)]
    (if refusal
      {:refusal refusal}
      {:saved (or saved {:mission state :trail []}) :source-changed? source-changed?})))

(defn finish
  "LifecycleClick.finish. Credit precisely the facts held now, including
   stated facts and shared goals of filled rows."
  [saved]
  (fit/facts (:mission saved)))

(defn- goal [saved row]
  (get-in saved [:mission :want-of (get-in row [:hole :id])] #{}))

(defn settled?
  "LifecycleClick.settled and filledDone. An unfilled row needs a nonempty
   goal covered by held facts. Scope matters to Filled and to delivery."
  ([saved row] (settled? saved row (finish saved)))
  ([saved row held]
   (let [wanted (goal saved row)]
     (or (fit/filled? row)
         (and (not (empty? wanted)) (set/subset? wanted held))))))

(defn delivered
  "LifecycleClick.delivered and agrees. Every in-scope row must be settled.
   Agreement with the plan report assumes nonempty in-scope goals."
  [saved]
  (let [held (finish saved)]
    (every? #(or (not= :in-scope (:scope %)) (settled? saved % held))
            (get-in saved [:mission :rows]))))

(defn sources
  "LifecycleClick.sources for a listed, settled row. Give each wanted fact
   its stated source first, otherwise the ids of all filled witnesses in
   row order. Return nil outside the theorem's premises. Store nothing."
  [saved row]
  (let [{:keys [rows stated]} (:mission saved)]
    (when (and (some #{row} rows) (settled? saved row))
      (let [filled (filter fit/filled? rows)]
        (into {} (for [fact (goal saved row)]
                   [fact (if (contains? stated fact)
                           :stated
                           (mapv #(get-in % [:hole :id])
                                 (filter #(contains? (goal saved %) fact) filled)))]))))))

(defn can-fill?
  "LifecycleClick.canFill. An absent scalar takes the default prior."
  [rows {:keys [scope hole] :as row} id]
  (and (some #(= row %) rows)
       (= :in-scope scope)
       (not= :operator (get-in hole [:resolver :kind]))
       (= id (:id hole))
       (= :typed (get-in hole [:typing :kind]))))

(defn actions
  "LifecycleClick.Action, actions, Work and idle. Enumerate in row order,
   including stop once. noWork excludes a settled id when row ids are
   unique. resume itself does not check uniqueness."
  [saved]
  (let [rows (get-in saved [:mission :rows])
        held (finish saved)]
    (conj (vec (distinct (keep (fn [row]
                                 (let [id (get-in row [:hole :id])]
                                   (cond
                                     (settled? saved row held) nil
                                     (step/can-work? rows row) [:type-hole id]
                                     (can-fill? rows row id) [:attempt-fill id])))
                               rows)))
          :stop)))

(defn- find-row [saved id]
  (first (filter #(= id (get-in % [:hole :id])) (get-in saved [:mission :rows]))))

(defn prior
  "LifecycleClick.prior. Only a fill reads the scalar on its own row."
  [saved action]
  (or (when (vector? action)
        (let [[kind id] action]
          (when (= :attempt-fill kind) (:belief (find-row saved id)))))
      (:adequacy step/provisional)))

(defn direct
  "LifecycleClick.direct and half. Clamp only the scoring prior."
  [b]
  (let [offered [:attempt :stop]]
    (step/trial-model offered (mapv step/transition-matrix offered) (max 0 (min 1 b)))))

(defn channel
  "LifecycleClick.channel. Both work actions use the attempt channel."
  [action]
  (if (vector? action) :attempt :return-to-operator))

(defn forecast
  "LifecycleClick.forecast and PolicyRollout.rolloutState at one step."
  [saved action]
  (let [model (direct (prior saved action))
        index (if (= :attempt (channel action)) 0 1)]
    (belief/rollout-state model [index] 1)))

(defn trial
  "LifecycleClick.trial, sameTrial and directG. Each action installs its own forecast
   from every source state. The shared initial belief is the base prior.
   sameTrial assumes equal rows and matching settlement flags."
  [saved]
  (let [offered (actions saved)
        transitions (mapv (fn [action]
                            (vec (repeat (count step/states) (forecast saved action))))
                          offered)]
    (step/trial-model offered transitions (:adequacy step/provisional))))

(defn choose
  "LifecycleClick.minimum, best, choose, selected and chooses. Common F,
   uniform habit and unit temperature equate least G with largest mass.
   Ties use this build's row order, not a Lean preference."
  [saved]
  (if (delivered saved)
    {:selected :done :actions []}
    (let [model (trial saved)
          decision (step/run-trial model)
          selected (:selected decision)]
      (cond
        (:refusal decision) {:build-error (:refusal decision) :saved saved}
        (set? selected) (assoc decision :selected (first (filter selected (:actions model)))
                               :tied selected :tie-order :build-row-order)
        :else decision))))

(defn judgments
  "LifecycleClick.judgments. Only typing entries are judgments, in trail order."
  [trail]
  (into [] (keep (fn [[kind entry]] (when (= :typing kind) entry))) trail))

(defn typing-belief
  "LifecycleClick.typingBelief. Use the newest typing for this hole only."
  [saved id]
  (or (some (fn [[kind crumb]]
              (when (and (= :typing kind) (= id (get-in crumb [:before :id])))
                (:posterior-adequate crumb)))
            (rseq (:trail saved)))
      (:adequacy step/provisional)))

(defn update
  "LifecycleClick.update and marginal. Exact binary Bayes using the
   provisional instrument and the unclamped claim prior."
  [b value]
  (let [k (step/instrument-likelihood (:instrument step/provisional) :holds value)
        yes (* k b)
        total (+ yes (* (- 1 k) (- 1 b)))]
    (if (zero? total) 0 (/ yes total))))

(defn- observation?
  "LifecycleTurn.HoleObservation and EvidenceProvenance. Check the carrier
   here. Independence, the named hole and the instrument are judged later."
  [{:keys [hole-id instrument value cost artifact-revision author judge evidence] :as o}]
  (and (map? o)
       (= #{:hole-id :instrument :value :cost :artifact-revision :author :judge :evidence}
          (set (keys o)))
       (every? string? [hole-id artifact-revision author judge])
       (#{:passing-witness :recorded-mismatch} value)
       (contains? (:cost step/provisional) cost)
       (map? instrument)
       (= #{:modality :revision :code-hash :reliability} (set (keys instrument)))
       (every? string? ((juxt :modality :revision :code-hash) instrument))
       (or (ratio? (:reliability instrument)) (integer? (:reliability instrument)))
       (< (:adequacy step/provisional) (:reliability instrument))
       (<= (:reliability instrument) 1)
       (or (= :author-assertion evidence)
           (and (vector? evidence) (= 2 (count evidence))
                (#{:independent-replay :external-judgment} (first evidence))
                (string? (second evidence))))))

(defn verdict?
  "LifecycleClick.Verdict. A malformed input is distinct from a rejected receipt."
  [v]
  (or (= :nothing v)
      (and (vector? v)
           (case (first v)
             :typing (empty? (fit/verdict-errors v))
             :fill (and (= 3 (count v)) (string? (second v)) (observation? (nth v 2)))
             false))))

(defn- write-fill
  "LifecycleClick.writeFill. Replace matching rows and append the fill,
   preserving the roster, goals and earlier trail."
  [saved row entry]
  (let [id (get-in row [:hole :id])]
    (-> saved
        (update-in [:mission :rows] (fn [rows]
                                      (mapv #(if (= id (get-in % [:hole :id])) row %) rows)))
        (update-in [:trail] conj entry))))

(defn- fill-row [saved row id statement evidence]
  (when (and (can-fill? (get-in saved [:mission :rows]) row id)
             (= statement (get-in row [:hole :typing :statement]))
             (= id (:hole-id evidence))
             (step/independent? evidence)
             (= (:instrument step/provisional) (:instrument evidence)))
    (let [b (prior saved [:attempt-fill id])
          posterior (update b (:value evidence))
          next-row (cond-> (assoc row :belief posterior)
                     (= :passing-witness (:value evidence)) (assoc-in [:hole :typing :kind] :filled))]
      (write-fill saved next-row [:fill statement evidence b posterior]))))

(defn apply
  "LifecycleClick.apply, applyTyping, refusedTyping and fillClick. A valid but inapplicable
   verdict appends a rejection. A malformed input leaves even the trail intact."
  [saved action verdict]
  (cond
    (not (verdict? verdict)) {:error :invalid-verdict :saved saved}
    (or (= :done action) (and (= :stop action) (= :nothing verdict))) saved
    :else
    (let [[kind id] (when (vector? action) action)
          tag (when (vector? verdict) (first verdict))
          result (cond
                   (and (= :type-hole kind) (= :typing tag)
                        (= id (get-in verdict [1 :fit :row-id])))
                   (let [{:keys [mission breadcrumbs]}
                         (fit/write (:mission saved) (judgments (:trail saved)) verdict)]
                     (when-let [crumb (first breadcrumbs)]
                       (-> saved
                           (assoc :mission mission)
                           (update-in [:trail] conj [:typing crumb]))))

                   (and (= :attempt-fill kind) (= :fill tag))
                   (when-let [row (find-row saved id)]
                     (fill-row saved row id (second verdict) (nth verdict 2))))]
      (or result (update-in saved [:trail] conj [:rejected action verdict])))))

(defn click
  "LifecycleClick.click, clickKeeps, clickPattern and click_total. The decision only sees Saved."
  [saved verdict]
  (if-not (verdict? verdict)
    {:error :invalid-verdict :saved saved}
    (let [decision (choose saved)]
      (if (:build-error decision)
        decision
        {:decision decision :saved (apply saved (:selected decision) verdict)}))))

(defn check
  "Rebuild the decision and the next Saved from the original pair and
   verdict. Verify the engine's stored certificate for a scored decision."
  [saved verdict result]
  (let [expected (click saved verdict)
        failures (into #{} (filter #(not= (get result %) (get expected %)))
                       (set (concat (keys result) (keys expected))))
        trial-record (get-in result [:decision :trial])]
    {:valid? (and (empty? failures) (contains? expected :decision)
                  (or (= :done (get-in expected [:decision :selected]))
                      (= :valid (:run (engine/check-record trial-record)))))
     :failures failures}))
