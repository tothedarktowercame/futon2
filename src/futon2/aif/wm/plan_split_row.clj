(ns futon2.aif.wm.plan-split-row
  "SituatedSplitRow at 6eb3288f90. A row id asks for a split. A proposal
   names a draft for review. Each is one plan entry.
   The forecast reads only shares and goals and assumes unreviewed,
   unbuilt, independent parts. A reviewed proposal or built part would
   be priced wrongly. The caller keeps to that domain. No proposal is
   installed here. Only the initial decision is scored."
  (:require [clojure.set :as set]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.plan-typing-choice :as plan]))

(defn prob [b]
  (plan/pass (plan/bound b)))

(defn part-posterior [part]
  (click/update (:share part) :passing-witness))

(defn fill-chance
  "SituatedSplitRow.fillChance. A missing comparison names the part."
  [part current]
  {:pre [(map? part)]}
  (let [b (part-posterior part)
        win (click/wins current b)]
    (cond
      (= :unseparated-attempt (:refusal win)) {:refusal [:unseparated-attempt (:id part)]}
      (:refusal win) {:refusal [:part (:id part) (:refusal win)]}
      win (prob b)
      :else 0)))

(defn approval
  "SituatedSplitRow.approval. One adequacy forecast for the assembly and
   all statements, then one feasibility pass per part."
  [proposal]
  (reduce *' (:proposal-adequacy step/provisional) (map (comp prob :share) (:parts proposal))))

(defn parent [proposal]
  (get-in proposal [:parent :hole :id]))

(defn shares-match?
  "The forecast and the waiting draft use the same starting shares."
  [saved proposal]
  (split/shares-match? saved proposal))

(defn- accepted [proposal current]
  {:pre [(map? proposal)]}
  (let [parts (vec (:parts proposal))
        i 0]
    ^{:decreases (-' (count parts) i)}
    (loop [i i units {}]
      (if (= i (count parts))
        (plan/mass units #{})
        (let [part (get parts i)
              rate (fill-chance part current)]
          (if (:refusal rate)
            rate
            (recur (inc' i) (assoc units i {:goal (:goal part) :rate rate}))))))))

(defn- refused [saved attempts proposal]
  (let [id (parent proposal)
        fallback (if (contains? attempts id) #{id} #{})]
    (plan/mass (plan/units [] saved {:squares #{}} fallback) #{})))

(defn- law [saved attempts proposal]
  (let [yes (accepted proposal (:current saved))]
    (if (:refusal yes)
      yes
      (let [p (approval proposal)
            no (refused saved attempts proposal)]
        (into {} (filter (comp pos? val))
              (merge-with + (update-vals yes #(* p %))
                          (update-vals no #(* (- 1 p) %))))))))

(defn forecast
  "SituatedSplitRow.forecast. The distribution is over gains alone."
  [view saved proposal]
  (let [ids (plan/attempts view saved)]
    (if (:refusal ids) ids (law saved ids proposal))))

(defn row-id [candidate]
  (if (string? candidate) candidate (parent candidate)))

(defn ready-entry? [saved candidate]
  (or (string? candidate) (shares-match? saved candidate)))

(defn- chance-for [saved attempts candidate]
  (if (string? candidate)
    (plan/mass {candidate {:goal (get-in saved [:mission :want-of candidate] #{})
                           :rate (plan/added)}} #{})
    (law saved attempts candidate)))

(defn- split-entry [saved candidate]
  {:pre [(map? saved) (or (string? candidate) (map? candidate))]}
  (let [id (row-id candidate)
        goals (get-in saved [:mission :want-of])
        entry {:row-id id :square {:then (get goals id #{})}}]
    (if (string? candidate)
      (assoc entry :kind :question)
      (-> entry
          (assoc :kind :split)
          (assoc :pattern (get-in candidate [:fit 0 :pattern]))
          (assoc :proposal candidate)))))

(defn- combine [starts gains]
  (reduce-kv (fn [result start p]
               (reduce-kv (fn [result gain r]
                            (update result (set/union start gain) (fnil + 0) (* p r)))
                          result gains))
             {} starts))

(defn- predict [saved entries attempts laws partial start]
  (let [active (filterv #(contains? laws %) (:squares partial))
        remaining (reduce disj attempts (map #(plan/owner (entries %)) active))
        projected (cond-> (update partial :squares #(reduce disj % active))
                    (contains? laws (:last partial)) (assoc :last nil))
        ordinary (fn [facts] (plan/hand-over saved entries remaining plan/chance-of projected facts))]
    (if (or (empty? active) (not= :just-handed (:phase partial)))
      (ordinary start)
      (let [starts (reduce #(combine %1 (laws %2)) {start 1} active)]
        (reduce-kv (fn [result facts p]
                     (merge-with + result (update-vals (ordinary facts) #(* p %))))
                   {} starts)))))

(defn- prediction-for [saved entries menu]
  (let [ids (plan/attempts-for saved menu)]
    (if (:refusal ids)
      ids
      (let [laws (reduce-kv (fn [laws i entry]
                              (if (#{:question :split} (:kind entry))
                                (let [dist (chance-for saved ids (or (:proposal entry) (:row-id entry)))]
                                  (if (:refusal dist) (reduced dist) (assoc laws i dist)))
                                laws))
                            {} entries)]
        (if (:refusal laws) laws (partial predict saved entries ids laws))))))

(defn- catalogue [saved base candidates]
  (into base (map #(split-entry saved %) (distinct candidates))))

(defn prediction
  "SituatedSplitRow.prediction. Prepare one law per question or proposal."
  [view saved proposals]
  (let [menu (click/actions view saved)]
    (if (:refusal menu)
      menu
      (let [base (plan/mission-entries view saved menu)]
        (if (:refusal base)
          base
          (prediction-for saved (catalogue saved base proposals) menu))))))

(defn- ready-splits? [saved entries squares i]
  {:pre [(vector? entries) (integer? i) (<= 0 i) (<= i (count entries))]
   :decreases (-' (count entries) i)}
  (if (< i (count entries))
    (let [entry (nth entries i)]
      (if (and (contains? squares i) (= :split (:kind entry))
               (not (ready-entry? saved (:proposal entry))))
        false
        (recur saved entries squares (inc' i))))
    true))

(defn allowed
  "SituatedSplitRow.allowed. The ordinary predicate checks named fits
   and distinct owners and yields. Only selected proposals need matching shares."
  [saved entries eligibility squares joinings]
  {:pre [(map? saved) (vector? entries)]}
  (and (plan/good? saved entries eligibility squares joinings)
       (ready-splits? saved entries squares 0)))

(defn prepared
  "The split trial inputs shared by scoring and replay."
  [view saved proposals horizon]
  {:pre [(map? view) (map? saved)]}
  (plan/trial-for
   view saved horizon
   (fn [menu base]
     (let [entries (catalogue saved base proposals)]
       {:entries entries
        :facts (reduce set/union #{} (mapcat #(map :goal (:parts %)) proposals))
        :prediction (prediction-for saved entries menu)
        :allowed (partial allowed saved)}))))

(defn trial
  "SituatedSplitRow.trial at the initial reading."
  [view saved proposals horizon]
  (let [result (prepared view saved proposals horizon)]
    (or (:model result) result)))

(defn choose-with-menu [view saved candidates horizon]
  (let [trial (prepared view saved candidates horizon)]
    {:menu (:menu trial) :plan (plan/choose-trial saved trial)}))

(defn choose [view saved candidates horizon]
  (:plan (choose-with-menu view saved candidates horizon)))

(defn check [view saved proposals horizon result]
  (plan/check-trial saved (prepared view saved proposals horizon) result))
