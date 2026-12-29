(ns futon2.aif.wm.plan-hand-down
  "One plan prediction to one hole habit, with the hole trial's own prior."
  (:require [futon2.aif.wm.lifecycle-hole-candidates :as candidates]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.plan-habit-descent :as descent]
            [futon2.aif.wm.plan-trial :as plan]))

(defn- row-state [rows id]
  (let [row (first (filter #(= id (:id %)) rows))]
    (if row
      (assoc (select-keys row [:id :scope :typing :needs :resolver])
             :failure (candidates/workable-failure rows row))
      {:id id :failure :no-target})))

(defn- mismatch [catalogue table pin handed [unit weight]]
  (when (pos? weight)
    (let [ids (vec (sort unit))
          owners (:owner pin)
          states (mapv #(row-state (:holes table) (owners %)) ids)
          wrong-owner? (some #(not= (owners %) (get-in catalogue [:squares % :owner])) ids)]
      (when (or (candidates/handed-mismatch? table pin handed unit) wrong-owner?)
        {:unit unit :weight weight
         :fit-line (if (= 1 (count ids)) (first ids) ids)
         :row-state (cond
                      wrong-owner? (assoc (first states) :failure :owner-mismatch)
                      (= 1 (count ids)) (first states)
                      :else states)}))))

(defn- install [catalogue table descended]
  (cond
    (= :refused (:status descended)) descended
    (:support-empty? descended) {:status :refused :reason :empty-handed}
    :else
    (let [pin {:reading (:reading table) :owner (:owners catalogue)}
          handed (into {} (map (fn [[policy weight]] [(first policy) weight]))
                       (:weights descended))
          mismatches (into [] (keep (partial mismatch catalogue table pin handed)) handed)]
      (if (seq mismatches)
        {:status :refused :reason :handed-mismatch :mismatches mismatches}
        {:status :ok :handed handed :pin pin :descended descended}))))

(defn hand-down
  "Descend supplied outcome mass through K44 at T1 = 1. G17's provisional
  E1 gives the same base weight to return and each singleton square. Unwrap
  [u] to u without normalizing (LifecycleHoleStartHand.asHanded). The empty
  unit remains #{}, and each square digest stays distinct from its owner.
  No bare hole-id policy is synthesized. The positive-habit hypothesis of
  PrecisionExists.lean:354–360 is unavailable with empty support."
  [catalogue table outcome-mass settings]
  (let [pin (:pin catalogue)
        current {:reading (:reading table) :owners (:owners catalogue)
                 :commit (get table :commit (:commit pin))}
        check (plan/pin-check pin current)
        t1 (get-in settings [:plan :T1])
        base (:E1 settings)]
    (cond
      (= :refused (:status catalogue)) catalogue
      (= :refused (:status table)) table
      (= :refused (:status check)) check
      (not= 1 t1) {:status :refused :reason :invalid-horizon}
      (not (and (or (integer? base) (ratio? base)) (<= 0 base)))
      {:status :refused :reason :invalid-e1-weight}
      :else
      (let [squares (:squares catalogue)
            policies (cons [#{}] (map #(vector #{%}) (keys squares)))
            e1 (zipmap policies (repeat base))]
        (install catalogue table (descent/descend squares e1 outcome-mass t1))))))

(defn step
  "Run K3 only after a successful hand-down. The plan supplies the habit
  alone. K3 reads claim beliefs from P1 and retains its own return prior."
  [catalogue table outcome-mass settings]
  (let [{:keys [status handed pin] :as result} (hand-down catalogue table outcome-mass settings)]
    (if (= :ok status)
      (let [replay (choice/replay table catalogue)]
        (if (= :ok (:status replay))
          (assoc (choice/choice table pin handed (:columns replay)) :handed handed)
          replay))
      result)))
