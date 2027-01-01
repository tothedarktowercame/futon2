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
             :review (split/proposal? (second v))
             false))))

(defn- reading?
  "Check the seven-field carrier. The judgment is checked against the
   actual part and provisional instrument only after the attempt."
  [reading]
  {:pre []}
  (let [instrument (:instrument reading)
        reliability (:reliability instrument)
        evidence (:evidence reading)]
    (and (map? reading)
         (= #{:hole-id :instrument :value :artifact-revision :author :judge :evidence}
            (set (keys reading)))
         (string? (:hole-id reading)) (string? (:artifact-revision reading))
         (string? (:author reading)) (string? (:judge reading))
         (contains? #{:passing-witness :recorded-mismatch} (:value reading))
         (map? instrument)
         (= #{:modality :revision :code-hash :reliability} (set (keys instrument)))
         (string? (:modality instrument)) (string? (:revision instrument)) (string? (:code-hash instrument))
         (or (ratio? reliability) (integer? reliability))
         (< 1/2 reliability) (<= reliability 1)
         (or (= :author-assertion evidence)
             (and (vector? evidence) (= 2 (count evidence))
                  (contains? #{:independent-replay :external-judgment} (first evidence))
                  (string? (second evidence)))))))

(defn- with-reading? [v]
  {:pre []}
  (and (vector? v) (= :with-reading (first v))))

(defn verdict? [v]
  {:pre []}
  (if (with-reading? v)
    (let [reply (get v 1) index (get v 2)]
      (and (= 4 (count v)) (integer? index) (<= 0 index) (reading? (get v 3))
           (or (plain-verdict? reply) (with-reading? reply))))
    (plain-verdict? v)))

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

(defn- no-fit [view saved id {:keys [text-hash tension fitter] :as data}]
  (if (and (= text-hash (:text-hash view)) (seq tension) (seq fitter)
           (some #(and (= id (get-in % [:hole :id])) (split/ask-now? view saved %))
                 (get-in saved [:mission :rows])))
    [:none-fits (assoc data :row id)]
    [:rejected [:ask-split id] :invalid-reading [:none-fits data]]))

(defn apply
  "Apply the split-aware replies and delegate ordinary actions to the
   click. Preserve the whole answer on a wrong action."
  [view saved action verdict]
  {:pre [(map? view) (map? saved)]}
  (let [error (click/save-error saved)]
    (cond
      (not (verdict? verdict)) {:error :invalid-verdict :saved saved}
      error {:error error :saved saved}
      :else
      (let [[kind id name] (when (vector? action) action)
            [tag data] (when (vector? verdict) verdict)
            trail (:trail saved)]
        (case [kind tag]
          [:attempt-fill :with-reading] (with-part-reading view saved action verdict)
          [:ask-split :proposals] (assoc saved :trail (conj trail (split/ask-reply view saved id data)))
          [:ask-split :none-fits] (assoc saved :trail (conj trail (no-fit view saved id data)))
          [:split-by :review] (split/review-reply view saved id name data)
          (cond
            (= :done action) saved
            (contains? #{:proposals :review :with-reading} tag)
            (assoc saved :trail (conj trail [:rejected action :wrong-action verdict]))
            :else (click/apply view saved action verdict)))))))
