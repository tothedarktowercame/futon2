(ns futon2.aif.wm.lifecycle-split-move
  "LifecycleClick.apply at 6eb3288f90. Handle the two split moves above
   the ordinary click. The planner still chooses from its existing menu."
  (:refer-clojure :exclude [apply])
  (:require [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-split :as split]))

(defn verdict? [v]
  (or (click/verdict? v)
      (and (vector? v) (= 2 (count v))
           (case (first v)
             :proposals (and (vector? (second v)) (every? split/proposal? (second v)))
             :review (split/proposal? (second v))
             false))))

(defn- no-fit [view saved id {:keys [text-hash tension fitter] :as data}]
  (if (and (= text-hash (:text-hash view)) (seq tension) (seq fitter)
           (some #(and (= id (get-in % [:hole :id])) (split/ask-now? view saved %))
                 (get-in saved [:mission :rows])))
    [:none-fits (assoc data :row id)]
    [:rejected [:ask-split id] :invalid-reading [:none-fits data]]))

(defn apply
  "The two split replies are already plain answers. Keep them whole in
   rejections. An ordinary reply still uses the click's own rendering."
  [view saved action verdict]
  (cond
    (not (verdict? verdict)) {:error (click/malformed-verdict-reason verdict) :saved saved}
    (click/writing-error saved) {:error (click/writing-error saved) :saved saved}
    :else
    (let [[kind id name] (when (vector? action) action)
          [tag data] (when (vector? verdict) verdict)]
      (case [kind tag]
        [:ask-split :proposals] (update saved :trail conj (split/ask-reply view saved id data))
        [:ask-split :none-fits] (update saved :trail conj (no-fit view saved id data))
        [:split-by :review] (split/review-reply view saved id name data)
        (cond
          (= :done action) saved
          (#{:proposals :review} tag) (update saved :trail conj [:rejected action :wrong-action verdict])
          :else (click/apply view saved action verdict))))))
