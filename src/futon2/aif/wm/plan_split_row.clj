(ns futon2.aif.wm.plan-split-row
  "SituatedSplitRow at 0fd1e0d027. A named proposal is one plan entry.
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

(defn post [part]
  (click/update (:share part) :passing-witness))

(defn fill-chance
  "SituatedSplitRow.fillChance. A missing comparison names the part."
  [part]
  (let [b (post part)
        win (click/wins b)]
    (cond
      (= :unseparated-attempt (:refusal win)) {:refusal [:unseparated-attempt (:id part)]}
      (:refusal win) {:refusal [:part (:id part) (:refusal win)]}
      win (prob b)
      :else 0)))

(defn approval
  "One adequacy reading for the assembly, then one feasibility pass per part."
  [proposal]
  (reduce *' (:adequacy step/provisional) (map (comp prob :share) (:parts proposal))))

(defn parent [proposal]
  (get-in proposal [:parent :hole :id]))

(defn shares-match?
  "SituatedSplitRow.sharesMatch. Compare the product with the saved
   belief itself, so one outside [0,1] matches no proposal."
  [saved proposal]
  (let [parts (:parts proposal)]
    (and (seq parts)
         (every? #(<= 0 (:share %) 1) parts)
         (= (split/before proposal)
            (click/prior saved [:attempt-fill (parent proposal)])))))

(defn- accepted [proposal]
  (let [units (reduce (fn [units part]
                        (let [rate (fill-chance part)]
                          (if (:refusal rate)
                            (reduced rate)
                            (assoc units (count units) {:goal (:goal part) :rate rate}))))
                      {} (:parts proposal))]
    (if (:refusal units)
      units
      (plan/mass units #{}))))

(defn- refused [saved attempts proposal]
  (let [id (parent proposal)
        fallback (if (contains? attempts id) #{id} #{})]
    (plan/mass (plan/units [] saved {:squares #{}} fallback) #{})))

(defn- law [saved attempts proposal]
  (let [yes (accepted proposal)]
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

(defn q
  "Both ordinary entries use the saved typing belief in this trial."
  [saved entry]
  (plan/request-chance saved (plan/owner entry)))

(defn- split-entry [saved proposal]
  (let [id (parent proposal)]
    {:kind :split :row-id id :pattern (get-in proposal [:fit 0 :pattern])
     :square {:then (get-in saved [:mission :want-of id] #{})}
     :proposal proposal}))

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
        ordinary (fn [facts] (plan/hand-over saved entries remaining q projected facts))]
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
                              (if (= :split (:kind entry))
                                (let [dist (law saved ids (:proposal entry))]
                                  (if (:refusal dist) (reduced dist) (assoc laws i dist)))
                                laws))
                            {} entries)]
        (if (:refusal laws) laws (partial predict saved entries ids laws))))))

(defn- catalogue [saved base proposals]
  (into base (map #(split-entry saved %) (distinct proposals))))

(defn prediction
  "SituatedSplitRow.prediction. Prepare one law per proposal for the build."
  [view saved proposals]
  (let [menu (click/actions view saved)]
    (if (:refusal menu)
      menu
      (prediction-for saved (catalogue saved (plan/mission-entries view saved menu) proposals) menu))))

(defn allowed
  "SituatedSplitRow.allowed. The ordinary predicate checks named fits
   and distinct owners and yields. Only selected proposals need matching shares."
  [saved entries eligibility squares joinings]
  (and (plan/good? entries eligibility squares joinings)
       (every? (fn [i]
                 (let [entry (entries i)]
                   (or (not= :split (:kind entry)) (shares-match? saved (:proposal entry)))))
               squares)))

(defn- prepared [view saved proposals horizon]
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

(defn choose [view saved proposals horizon]
  (plan/choose-trial saved (prepared view saved proposals horizon)))

(defn check [view saved proposals horizon result]
  (plan/check-trial saved (prepared view saved proposals horizon) result))
