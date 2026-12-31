(ns futon2.aif.wm.plan-next-move
  "SituatedNextMove at d1795c17c3. Plan afresh at the supplied horizon.
   This agrees with the Lean for rows with no needs. The current click menu
   is used as it stands, pending the repair to waits."
  (:require [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.plan-typing-choice :as plan]))

(defn- translate [entries [move index]]
  (if (= :hand-over move)
    :hand-over
    (let [{:keys [kind row pattern]} (entries index)]
      (case kind
        :fit [:type-hole row pattern]
        :request [:fit-row row]))))

(defn- leaders [trial]
  (let [selected (:selected trial)]
    (if (set? selected) selected #{selected})))

(defn- ordered [trial menu winners]
  (let [tied (filterv winners menu)]
    (cond-> (assoc trial :tied tied)
      (< 1 (count tied)) (assoc :tie-order :listed-order))))

(defn- winners [trial menu]
  ;; winnersFor and additions. A hand-over has no corresponding click action.
  (let [translated (into #{} (map (partial translate (:entries trial))) (leaders trial))]
    (ordered trial (conj menu :hand-over) translated)))

(defn- writes [menu]
  (when-not (some #(#{:fit-row :type-hole} (first %)) (filter vector? menu))
    (filter #(and (vector? %) (= :write-pattern (first %))) menu)))

(defn- hand-over [result menu]
  (let [offered (filterv #(or (= :stop %) (= :attempt-fill (first %))) menu)
        trial (step/run-trial (click/trial-on (:saved result) offered))]
    (if (:refusal trial)
      (assoc result :refusal [:hole (:refusal trial)] :hole trial)
      (let [hole (ordered trial offered (leaders trial))
            first-move (first (:tied hole))]
        (assoc result :hole hole
               :selected (if (= :stop first-move)
                           (or (first (writes menu)) :stop)
                           first-move))))))

(defn choose
  "SituatedNextMove.choose. Keep the plan and, only on hand-over alone,
   the restricted hole trial. Each trial's :tied lists its greatest moves
   in click order, with hand-over or stop last. Ruling 43 settles ties
   by that order. A refusal names the trial and leaves the move unset."
  [view saved horizon]
  (let [result {:saved saved :horizon horizon}]
    (if (click/delivered saved)
      (assoc result :selected :done)
      (let [trial (plan/choose-mission view saved horizon)]
        (if (or (:refusal trial) (:error trial))
          (assoc result :plan trial :refusal [:plan (or (:refusal trial) (:error trial))])
          (let [menu (click/actions view saved)
                choice (winners trial menu)
                result (assoc result :plan choice)
                move (first (:tied choice))]
            (cond
              (= :hand-over move) (hand-over result menu)
              move (assoc result :selected move)
              :else (assoc result :refusal [:plan :winner-not-offered]))))))))

(defn check
  "Replay the choice and independently check the stored engine records.
   Only a complete decision with the same inputs and listed order passes."
  [view saved horizon result]
  (and (not (:refusal result))
       (= result (choose view saved horizon))
       (every? #(= :valid (:run (engine/check-record %)))
               (keep identity [(get-in result [:plan :record])
                               (get-in result [:hole :trial])]))))
