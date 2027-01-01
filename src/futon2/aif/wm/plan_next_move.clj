(ns futon2.aif.wm.plan-next-move
  "SituatedNextMove at 6eb3288f90. Plan afresh at the supplied horizon.
   The click menu accounts for needs before offering an attempt."
  (:require [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.plan-split-row :as split-plan]
            [futon2.aif.wm.plan-typing-choice :as plan]))

(defn extra
  "SituatedNextMove.extra. Row order, then waiting drafts in trail order.
   An outstanding write takes precedence over either kind of split move."
  [view saved]
  (into []
        (mapcat (fn [row]
                  (let [id (get-in row [:hole :id])]
                    (cond
                      (split/ask-now? view saved row) [id]
                      (and (split/can-ask? view saved row)
                           (not (click/needs-write? id (:text-hash view) (:trail saved))))
                      (split/pending view saved id)))))
        (get-in saved [:mission :rows])))

(defn split-action [candidate]
  (if (string? candidate)
    [:ask-split candidate]
    [:split-by (split-plan/row-id candidate) (:name candidate)]))

(defn- contains-action? [actions action i]
  {:pre [(vector? actions) (integer? i) (<= 0 i) (<= i (count actions))]
   :decreases (-' (count actions) i)}
  (if (< i (count actions))
    (if (= (nth actions i) action) true (recur actions action (inc' i)))
    false))

(defn- insert-questions [menu extras i ordered]
  {:pre [(vector? menu) (integer? i) (<= 0 i) (<= i (count menu))]
   :decreases (-' (count menu) i)}
  (if (< i (count menu))
    (let [action (nth menu i)
          question (when (and (vector? action) (= :fit-row (first action)))
                     [:ask-split (get action 1)])]
      (recur menu extras (inc' i)
             (if (and question (contains-action? extras question 0))
               (conj ordered question action)
               (conj ordered action))))
    ordered))

(defn- append-unpaired [menu extras i ordered]
  {:pre [(vector? extras) (integer? i) (<= 0 i) (<= i (count extras))]
   :decreases (-' (count extras) i)}
  (if (< i (count extras))
    (let [action (nth extras i)]
      (recur menu extras (inc' i)
             (if (and (= :ask-split (first action))
                      (contains-action? menu [:fit-row (get action 1)] 0))
               ordered
               (conj ordered action))))
    ordered))

(defn before-fit
  "SituatedNextMove.beforeFit. Put a question immediately before its own
   fit request. Keep the remaining split moves in their existing order."
  [menu extras]
  {:pre [(vector? menu) (vector? extras)]}
  (append-unpaired menu extras 0 (insert-questions menu extras 0 [])))

(defn- translate [entries [move index]]
  (if (= :hand-over move)
    :hand-over
    (let [{:keys [kind row pattern proposal]} (entries index)]
      (case kind
        :fit [:type-hole row pattern]
        :request [:fit-row row]
        :question (split-action row)
        :split (split-action proposal)))))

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
        model (click/trial-on (:saved result) offered)
        trial (if (:refusal model) model (step/run-trial model))]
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
    (if (and (click/delivered saved) (nil? (click/writing-error saved)))
      (assoc result :selected :done)
      (let [candidates (extra view saved)
            {:keys [menu plan]} (if (seq candidates)
                                 (split-plan/choose-with-menu view saved candidates horizon)
                                 (plan/choose-with-menu view saved horizon))]
        (if (or (:refusal plan) (:error plan))
          (assoc result :plan plan :refusal [:plan (or (:refusal plan) (:error plan))])
          (let [offered (before-fit menu (mapv split-action candidates))
                choice (winners plan offered)
                result (cond-> (assoc result :plan choice :menu offered)
                         (seq candidates) (assoc :proposal-adequacy
                                                 {:value (:proposal-adequacy step/provisional)
                                                  :provisional? true}))
                move (first (:tied choice))]
            (cond
              (= :hand-over move) (hand-over result menu)
              move (assoc result :selected move)
              :else (assoc result :refusal [:plan :winner-not-offered]))))))))

(defn check
  "Replay the choice and independently check the stored engine records.
   Replay compares the full menu and both name vectors in index order."
  [view saved horizon result]
  (and (not (:refusal result))
       (= result (choose view saved horizon))
       (every? #(= :valid (:run (engine/check-record %)))
               (keep identity [(get-in result [:plan :record])
                               (get-in result [:hole :trial])]))))
