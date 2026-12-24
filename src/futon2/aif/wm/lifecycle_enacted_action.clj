(ns futon2.aif.wm.lifecycle-enacted-action
  "WM-P3b: validate a selected generic step-0 action index against the
  actually selected/enacted lifecycle action of independently bound exact
  held bytes.

  `decoded` is the :value of the unchanged BUILD-1
  futon2.aif.wm.lifecycle-click-record/decode-held-click over independently
  bound exact bytes; `reference` is caller-authoritative:

    {:action-order [:attempt :return-to-operator]   ; either order
     :action-index u                                ; exact integer 0 or 1
     :site {:click-id .. :run-id .. :slot ..}}

  :action-order is checked as a bijection over exactly the two supported
  slice actions; neither a production order nor the held action is inferred
  from the supplied index. The lifecycle tag expected for slice action u
  follows DarkTower/WarMachine/LifecycleClickModel.lean selectedSliceAction:
  .attemptFill -> .attempt, .returnToOperator -> .returnToOperator
  (design swap b). The decoder already enforces that selected, enacted and
  enactment actions are the same boundary action; this gate rechecks that
  compatibility on the decoded value and binds the independent site.

  Typed refusals only; no numeric coercion, default action, action finding,
  observation mapping, metering, dispatch, I/O or live-field claim."
  (:require [clojure.string :as str]))

(def ^:private supported-slice-actions #{:attempt :return-to-operator})

(def ^:private slice-action-tag
  "selectedSliceAction, read from the lifecycle side."
  {:attempt :attempt-fill
   :return-to-operator :return-to-operator})

(defn- refusal [reason detail]
  {:status :refused :reason reason :detail detail})

(defn- named? [x] (and (string? x) (not (str/blank? x))))

(defn- action-order?
  "A bijection over exactly the two supported slice actions, either order."
  [order]
  (and (vector? order)
       (= 2 (count order))
       (every? supported-slice-actions order)
       (= 2 (count (distinct order)))))

(defn- site-shape? [site]
  (and (map? site)
       (named? (:click-id site))
       (named? (:run-id site))
       (nat-int? (:slot site))))

(defn- envelope-actions
  "The lifecycle tags carried by the decoded boundary, or nil when the
  decoded value is not a compatible held boundary."
  [decoded]
  (when (map? decoded)
    (let [selected (:selected-action decoded)
          enacted (:enacted-action decoded)
          enactment (:enactment decoded)]
      (when (and (map? selected) (map? enacted) (map? enactment))
        [(get selected :tag) (get enacted :tag)
         (get (:selected enactment) :tag) (get (:enacted enactment) :tag)]))))

(defn validate-selected-action
  "Validate that reference :action-index names, under the declared
  bijection :action-order, exactly the lifecycle action the held bytes
  selected and enacted. Returns {:status :ok :action-index :action-tag
  :site} or {:status :refused :reason .. :detail ..}."
  [decoded reference]
  (let [{:keys [action-order action-index site]} reference]
    (cond
      (not (action-order? action-order))
      (refusal :unsupported-action-order {:action-order action-order})

      (not (and (integer? action-index)
                (<= 0 action-index)
                (< action-index (count action-order))))
      (refusal :missing-action-index {:action-index action-index})

      (not (site-shape? site))
      (refusal :missing-site {:site site})

      (not (and (map? decoded)
                (= site (select-keys decoded [:click-id :run-id :slot]))))
      (refusal :foreign-site
             {:expected site
              :actual (when (map? decoded)
                        (select-keys decoded [:click-id :run-id :slot]))})

      :else
      (let [tags (envelope-actions decoded)
            expected-tag (slice-action-tag (nth action-order action-index))]
        (cond
          (not (and tags (apply = tags)
                    (contains? (set (vals slice-action-tag)) (first tags))))
          (refusal :incompatible-enacted-evidence
                   {:selected-enacted-enactment tags})

          (not= expected-tag (first tags))
          (refusal :wrong-action-index
                   {:action-index action-index
                    :action-order action-order
                    :expected-tag expected-tag
                    :actual-tag (first tags)})

          :else
          {:status :ok
           :action-index action-index
           :action-tag expected-tag
           :site site})))))
