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
  {:pre [(map? view) (map? saved)]}
  (let [rows (vec (get-in saved [:mission :rows])) i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i entries []]
      (if (= i (count rows))
        entries
        (let [row (get rows i)
              id (get-in row [:hole :id])
              now (split/ask-now? view saved row)
              can (when (and (not (:refusal now)) (not now))
                    (split/can-ask? view saved row))]
          (cond
            (:refusal now) now
            now (recur (inc' i) (conj entries id))
            (:refusal can) can
            (and can (not (click/needs-write? id (:text-hash view) (:trail saved))))
            (recur (inc' i) (into entries (split/pending view saved id)))
            :else (recur (inc' i) entries)))))))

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
               (conj (conj ordered question) action)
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

(defn- translate
  "SituatedNextMove.translate. A hand-over has no corresponding click action."
  [entries leader]
  (let [move (nth leader 0 nil) index (nth leader 1 nil)]
    (if (= :hand-over move)
      :hand-over
      (let [{:keys [kind row pattern proposal]} (nth entries index)]
        (case kind
          :fit [:type-hole row pattern]
          :request [:fit-row row]
          :question (split-action row)
          :split (split-action proposal))))))

(defn- leaders
  "SituatedNextMove.tied. The greatest moves of a trial, read only for
   membership: a tied selection arrives as a set and is kept as a vector."
  [trial]
  (let [selected (:selected trial)]
    (if (set? selected) (vec selected) [selected])))

(defn- ordered
  "SituatedNextMove.tied and Ruling 43. The chosen moves in menu order."
  [trial menu chosen]
  (let [menu (vec menu) i 0
        tied ^{:decreases (-' (count menu) i)}
             (loop [i i tied []]
               (if (< i (count menu))
                 (let [action (get menu i)]
                   (recur (inc' i) (if (contains-action? chosen action 0) (conj tied action) tied)))
                 tied))
        trial (assoc trial :tied tied)]
    (if (< 1 (count tied)) (assoc trial :tie-order :listed-order) trial)))

(defn- translate-all
  "SituatedNextMove.winnersFor. Translate each leader, in the order given."
  [entries leaders]
  (let [i 0]
    ^{:decreases (-' (count leaders) i)}
    (loop [i i actions []]
      (if (< i (count leaders))
        (recur (inc' i) (conj actions (translate entries (get leaders i))))
        actions))))

(defn- winners
  "SituatedNextMove.winnersFor and additions. A hand-over has no
   corresponding click action."
  [trial menu]
  (ordered trial (conj menu :hand-over) (translate-all (:entries trial) (leaders trial))))

(defn- work-action?
  "SituatedNextMove.noWorkEntries. A fit request or a typing in the menu."
  [action]
  (and (vector? action)
       (or (= :fit-row (first action)) (= :type-hole (first action)))))

(defn- write-action?
  "LifecycleClick.menu. A request to write a pattern."
  [action]
  (and (vector? action) (= :write-pattern (first action))))

(defn- writes
  "SituatedNextMove.closedWrite. The waiting writes, only when the menu
   offers no fit request or typing."
  [menu]
  (when-not (some work-action? menu)
    (filterv write-action? menu)))

(defn- hole-action? [action]
  {:pre []}
  (or (= :stop action) (and (vector? action) (= :attempt-fill (first action)))))

(defn hole-model
  "The restricted attempt/stop trial shared by hand-over and fuel exhaustion."
  ([saved menu]
   {:pre [(map? saved) (vector? menu)]}
   (hole-model saved menu nil))
  ([saved menu chances]
   {:pre [(map? saved) (vector? menu)]}
   (click/trial-on saved (filterv hole-action? menu) (get chances :fill))))

(defn hand-over
  "Resolve hand-over using the saved hole trial and any waiting write."
  ([result menu]
   {:pre [(map? result) (vector? menu)]}
   (hand-over result menu nil))
  ([result menu chances]
   {:pre [(map? result) (vector? menu)]}
   (let [model (hole-model (:saved result) menu chances)
         offered (:actions model)
         trial (if (:refusal model) model (step/run-trial model))]
     (if (:refusal trial)
       (assoc (assoc result :refusal [:hole (:refusal trial)]) :hole trial)
       (let [hole (ordered trial offered (leaders trial))
             first-move (first (:tied hole))]
         (assoc (assoc result :hole hole)
                :selected (if (= :stop first-move)
                            (or (first (writes menu)) :stop)
                            first-move)))))))

(defn- delivered-choice [saved chances result]
  {:pre [(map? saved) (map? result)]}
  (let [used (when (some? chances) (plan/on-save saved [] chances))]
    (if (:refusal used)
      (assoc (assoc result :plan used) :refusal [:plan (:refusal used)])
      (assoc result :selected :done))))

(defn choose
  "SituatedNextMove.choose. Keep the plan and, only on hand-over alone,
   the restricted hole trial. Each trial's :tied lists its greatest moves
   in click order, with hand-over or stop last. Ruling 43 settles ties
   by that order. A refusal names the trial and leaves the move unset."
  ([view saved horizon]
   {:pre [(map? view) (map? saved)]}
   (choose view saved horizon nil))
  ([view saved horizon chances]
   {:pre [(map? view) (map? saved)]}
   (let [result {:saved saved :horizon horizon}]
     (if (and (click/delivered saved) (nil? (click/save-error saved)))
       (delivered-choice saved chances result)
       (let [candidates (extra view saved)
             {:keys [menu plan]} (cond
                                   (:refusal candidates) {:plan candidates}
                                   (seq candidates) (split-plan/choose-with-menu view saved candidates horizon false chances)
                                   :else (plan/choose-with-menu view saved horizon chances))]
         (if (or (:refusal plan) (:error plan))
           (assoc (assoc result :plan plan) :refusal [:plan (or (:refusal plan) (:error plan))])
           (let [offered (before-fit menu (mapv split-action candidates))
                 choice (winners plan offered)
                 result (assoc (assoc result :plan choice) :menu offered)
                 result (if (seq candidates)
                          (assoc result :proposal-adequacy
                                 {:value (:proposal-adequacy step/provisional)
                                  :provisional? true})
                          result)
                 move (first (:tied choice))]
             (cond
               (= :hand-over move) (hand-over result menu chances)
               move (assoc result :selected move)
               :else (assoc result :refusal [:plan :winner-not-offered])))))))))

(defn decision-settings
  "Rebuild settings using the same ordinary or split trial and hole
   menu as choose. The caller requests a hole check only if present."
  ([view saved horizon hole?]
   {:pre [(map? view) (map? saved)]}
   (decision-settings view saved horizon hole? nil))
  ([view saved horizon hole? chances]
   {:pre [(map? view) (map? saved)]}
   (let [candidates (extra view saved)
         prepared (cond
                    (:refusal candidates) candidates
                    (seq candidates) (split-plan/prepared view saved candidates horizon false chances)
                    :else (plan/prepare view saved horizon chances))
         settings (if (:refusal prepared) prepared (plan/settings-for (get prepared :model prepared)))]
     {:plan settings
      :hole (when (and hole? (nil? (:refusal settings)))
              (step/settings-for (hole-model saved (:menu prepared) chances)))})))

(defn- record-valid? [record settings]
  {:pre []}
  (and (step/checkable-record? record) (map? settings) (nil? (:refusal settings))
       (= :valid (:run (engine/check-record record settings)))))

(defn check
  "Replay the choice and check the stored engine records against the
   intended settings. Compare the menu and names in index order."
  ([view saved horizon result]
   {:pre [(map? view) (map? saved) (map? result)]}
   (check view saved horizon result nil))
  ([view saved horizon result chances]
   {:pre [(map? view) (map? saved) (map? result)]}
   (boolean
    (and (not (:refusal result))
         (let [plan (:plan result)
               hole (:hole result)
               intended (when (or plan hole) (decision-settings view saved horizon (some? hole) chances))]
           (and (or (nil? plan) (record-valid? (:record plan) (:plan intended)))
                (or (nil? hole) (record-valid? (:trial hole) (:hole intended)))
                (= result (choose view saved horizon chances))))))))
