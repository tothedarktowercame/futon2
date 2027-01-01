(ns futon2.aif.wm.click-ending-class
  "Read the provisional layer 1 teaching class of a finished click."
  (:require [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.whole-click :as whole]))

(defn outcome
  "WholeClick.MoveOn.outcome. Read the fill added by this attempt, before
   any entries appended after it."
  [move]
  {:pre [(map? move)]}
  (let [action (:action move)]
    (when (and (vector? action) (= :attempt-fill (first action)))
      (let [entry (get (get-in move [:after :trail])
                       (count (get-in move [:before :trail])))]
        (when (= :fill (first entry))
          (case (get-in entry [2 :value])
            :passing-witness :passing-witness
            :recorded-mismatch :recorded-mismatch
            nil))))))

(defn- passing? [move]
  {:pre [(map? move)]}
  (= :passing-witness (outcome move)))

(defn- relation-class [relation]
  {:pre []}
  (case relation
    :focus :focused
    :associated :related
    :useful-elsewhere :unrelated
    nil))

(defn- length-grace? [trace]
  {:pre [(map? trace)]}
  (and (seq (whole/left trace))
       (not (click/previous-bare? (get-in trace [:last :trail])))))

(defn ending-class
  "WholeClick.TraceOn.endingClass. Nil means the Lean gives no class.
   The relation is for the mission that was worked."
  [trace relation]
  {:pre [(map? trace)]}
  (let [ending (:ending trace)
        tag (when (vector? ending) (first ending))
        moves (:moves trace)]
    (cond
      (or (= :outside-lean (:kind trace))
          (= :outside-lean (:kind ending))) {:refusal :outside-lean}
      (click/delivered (:last trace)) (or (relation-class relation) :not-yet-evaluated)
      (some passing? moves) nil
      (some whole/held-result? moves) :stop-the-line
      (and (= :returned tag) (not (some whole/typed? moves))) :stop-the-line
      (and (= :length-reached tag)
           (not (some whole/typed? moves))
           (not (length-grace? trace))) :stop-the-line
      :else nil)))

(defn record-class
  "WholeClick.ClickRecordOn.endingClass. The caller supplies the relation
   for the record's mission id."
  [record relation]
  {:pre [(map? record)]}
  (case (:kind record)
    :work (ending-class (:trace record) relation)
    :outside-lean {:refusal :outside-lean}
    nil))
