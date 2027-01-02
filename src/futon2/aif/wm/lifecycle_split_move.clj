(ns futon2.aif.wm.lifecycle-split-move
  "LifecycleClick.apply at 6eb3288f90. Handle the two split moves above
   the ordinary click, including a reading attached to a failed attempt."
  (:refer-clojure :exclude [apply])
  (:require [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-part-refuted :as refuted]
            [futon2.aif.wm.lifecycle-split :as split]))

(defn- plain-verdict? [v]
  {:pre []}
  (or (click/verdict? v)
      (and (vector? v) (= 2 (count v))
           (case (first v)
             :proposals (and (vector? (second v)) (every? split/proposal? (second v)))
             :review (and (split/proposal? (second v)) (nil? (split/review-verdict-error v)))
             false))))

(defn- with-reading? [v]
  {:pre []}
  (and (vector? v) (= :with-reading (first v))))

(defn verdict? [v]
  {:pre []}
  (if (with-reading? v)
    (let [reply (get v 1) index (get v 2)]
      (and (= 4 (count v)) (integer? index) (<= 0 index) (click/fill-observation? (get v 3))
           (or (plain-verdict? reply) (with-reading? reply))))
    (plain-verdict? v)))

(defn malformed-verdict-reason
  "Name a cost label on a second judge's reading or on the reply it is
   attached to. Otherwise the click names the fault."
  [v]
  {:pre []}
  (if (and (with-reading? v) (= 4 (count v)))
    (let [reading (get v 3)]
      (if (and (map? reading) (contains? reading :cost))
        :observation-cost-label
        (malformed-verdict-reason (get v 1))))
    (click/malformed-verdict-reason v)))

(defn- failed-attempt? [entry id]
  {:pre []}
  (case (first entry)
    :fill (and (= id (get-in entry [2 :hole-id]))
               (= :recorded-mismatch (get-in entry [2 :value])))
    :not-done (= id (get-in entry [1 :row]))
    false))

(defn- with-part-reading [view saved action verdict]
  {:pre [(map? view) (map? saved) (vector? verdict)]}
  (let [reply (get verdict 1) id (second action)
        tag (when (vector? reply) (first reply))]
    (if (and (vector? action) (= :attempt-fill (first action))
             (contains? #{:fill :not-done} tag))
      (let [after (click/apply view saved action reply)
            trail (:trail after)]
        (if (and (< (count (:trail saved)) (count trail))
                 (failed-attempt? (peek trail) id))
          (let [{state :saved note :note} (refuted/retire after id (get verdict 2) (get verdict 3))]
            (assoc state :trail (conj trail [:part-refuted note])))
          after))
      (assoc saved :trail (conj (:trail saved) [:rejected action :wrong-action verdict])))))

(defn- open-question? [view saved id i]
  {:pre [(integer? i) (<= 0 i) (<= i (count (get-in saved [:mission :rows])))]
   :decreases (-' (count (get-in saved [:mission :rows])) i)}
  (let [rows (vec (get-in saved [:mission :rows]))]
    (if (= i (count rows))
      false
      (let [row (get rows i)
            now (and (= id (get-in row [:hole :id])) (split/ask-now? view saved row))]
        (cond
          (:refusal now) now
          now true
          :else (recur view saved id (inc' i)))))))

(defn- no-fit [view saved id {:keys [text-hash tension fitter] :as data}]
  (let [now (and (= text-hash (:text-hash view)) (seq tension) (seq fitter)
                 (open-question? view saved id 0))]
    (cond
      (:refusal now) now
      now [:none-fits (assoc data :row id)]
      :else [:rejected [:ask-split id] :invalid-reading [:none-fits data]])))

(defn- append-answer [saved entry]
  {:pre [(map? saved)]}
  (if (:refusal entry) entry (assoc saved :trail (conj (:trail saved) entry))))

(defn apply
  "Apply the split-aware replies and delegate ordinary actions to the
   click. Preserve the whole answer on a wrong action."
  [view saved action verdict]
  {:pre [(map? view) (map? saved)]}
  (let [error (click/save-error saved)]
    (cond
      (not (verdict? verdict)) {:error (or (split/review-verdict-error verdict) (malformed-verdict-reason verdict)) :saved saved}
      error {:error error :saved saved}
      :else
      (let [[kind id name] (when (vector? action) action)
            [tag data] (when (vector? verdict) verdict)
            trail (:trail saved)]
        (case [kind tag]
          [:attempt-fill :with-reading] (with-part-reading view saved action verdict)
          [:ask-split :proposals] (append-answer saved (split/ask-reply view saved id data))
          [:ask-split :none-fits] (append-answer saved (no-fit view saved id data))
          [:split-by :review] (split/review-reply view saved id name data)
          (cond
            (= :done action) saved
            (contains? #{:proposals :review :with-reading} tag)
            (assoc saved :trail (conj trail [:rejected action :wrong-action verdict]))
            :else (click/apply view saved action verdict)))))))
