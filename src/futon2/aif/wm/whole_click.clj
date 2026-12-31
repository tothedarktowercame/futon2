(ns futon2.aif.wm.whole-click
  "WholeClick. The input supplies Raw, a mission reading function and a
   map of saved missions. The verdict enters only after the decision."
  (:require [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-run-record :as run]))

(defn lookup
  "WholeClick.lookup. Number candidates in the disposed intake."
  [{:keys [raw]} target]
  (when-let [account (:account (run/dispose raw))]
    (menu/at-target (menu/intake account) target)))

(defn- outside [reason]
  {:kind :outside-lean :lean-record? false :reason reason})

(defn row-to-start
  "WholeClick.decide's row checks in Failure order, then LifecycleStart.fromRow
   and LifecycleClick.resume. A missing target is handled before reading text."
  [{:keys [id pin kind]} text store]
  (cond
    (:refusal text) (outside (:refusal text))
    (= [:set []] kind) {:kind :error :why [:empty-set id]}
    (nil? pin) {:kind :error :why [:missing-pin id]}
    (or (not= pin (:source text)) (not= (:sha256 pin) (:content-sha256 text)))
    {:kind :error :why [:stale-reading id]}
    :else
    (let [input (start/start-input id text kind)
          before (:saved (lifecycle/resume input (get store id)))]
      (if (= id (get-in before [:mission :entry :id]))
        {:kind :work :start input :before before}
        {:kind :error :why [:wrong-saved-id id]}))))

(defn decision-for-target
  "WholeClick.Decision.work and chosen_is_layer1. Only a found row can
   request a reading. Keep the local trial beside its chosen action."
  [{:keys [text saved] :as input} result target]
  (if-let [row (lookup input target)]
    (let [handoff (row-to-start row (text (:id row)) saved)]
      (if (= :work (:kind handoff))
        (let [decision (lifecycle/choose (:before handoff))]
          (if-let [cause (:build-error decision)]
            (assoc (outside [:lifecycle-build-error cause]) :run result)
            (assoc handoff :run result :target target :row row
                   :action (:selected decision) :decision decision)))
        (assoc handoff :run result)))
    {:kind :error :run result :why [:missing-target target]}))

(defn decide
  "WholeClick.ClickInput and decide. Preserve the submitted Raw, including
   delivery flags. A reader or build failure is outside the Lean cases."
  [input]
  (let [result (run/run (:raw input))
        target (run/selected result)]
    (cond
      (not (:lean-record? result))
      (assoc (outside [:layer-1 (:stage result) (:refusal result)]) :run result)
      target (decision-for-target input result target)
      :else {:kind :no-mission :run result})))
