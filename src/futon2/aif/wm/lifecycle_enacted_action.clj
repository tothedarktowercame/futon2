(ns futon2.aif.wm.lifecycle-enacted-action
  "Offline checked binding of the offered step-0 action index to the action
  selected and enacted by one exact BUILD-1 held click."
  (:require [futon2.aif.wm.lifecycle-click-record :as click]))

(def ^:private slice-action-tag
  "The lifecycle tags corresponding to the two selected slice actions."
  {:attempt :attempt-fill
   :return-to-operator :return-to-operator})

(defn- refusal [reason detail]
  {:status :refused :reason reason :detail detail})

(defn- binding-map [value]
  ;; Check before lookup, and do not look up keywords through the supplied
  ;; comparator (even a sorted map whose current keys are all keywords).
  (when (and (map? value) (every? keyword? (keys value)))
    (into {} value)))

(defn- action-order? [order]
  (and (vector? order)
       (= 2 (count order))
       (= (set (keys slice-action-tag)) (set order))))

(defn- check-action [decoded offered expected-order]
  (if-let [{:keys [action-order action-index]} (binding-map offered)]
    (cond
      (not (action-order? expected-order))
      (refusal :unsupported-expected-action-order {:action-order expected-order})

      (not (action-order? action-order))
      (refusal :unsupported-action-order {:action-order action-order})

      (not= expected-order action-order)
      (refusal :foreign-action-order {:expected expected-order :offered action-order})

      (not (and (integer? action-index) (<= 0 action-index) (< action-index (count expected-order))))
      (refusal :missing-action-index {:action-index action-index})

      :else
      (let [expected-tag (slice-action-tag (nth expected-order (int action-index)))
            ;; BUILD-1 has already checked equality of the full selected,
            ;; enacted and enactment actions, not merely their tags.
            actual-tag (get-in decoded [:enacted-action :tag])]
        (if (= expected-tag actual-tag)
          {:status :ok :action-index action-index :action-tag actual-tag
           :site (select-keys decoded [:click-id :run-id :slot])}
          (refusal :wrong-action-index {:action-index action-index :action-order expected-order
                                        :expected-tag expected-tag :actual-tag actual-tag}))))
    (refusal :malformed-action-offer {:problem :expected-keyword-map})))

(defn validate-selected-action
  "`bytes` is the exact held UTF-8 string accepted by BUILD-1, not a decoded
  map. `offered` carries {:action-index :action-order} from step 0. The caller
  independently supplies `expected` {:click-id :run-id :slot :source-sha256
  :action-order}; no order, site or digest is taken from the offer. Both
  orders must be bijections and equal before the index is resolved. Returns
  BUILD-1 refusals unchanged. On success returns :status, :action-index,
  :action-tag and the checked :site. Does not acquire or authenticate a live
  authority, map observations, or enact anything."
  [bytes offered expected]
  (if-let [binding (binding-map expected)]
    (let [decoded (try
                    (click/decode-held-click
                     bytes (select-keys binding [:click-id :run-id :slot :source-sha256]))
                    (catch IllegalArgumentException _
                      (refusal :malformed-held-click {:problem :decoder-exception})))]
      (if (= :ok (:status decoded))
        (check-action (:value decoded) offered (:action-order binding))
        decoded))
    (refusal :malformed-expected-binding {:problem :expected-keyword-map})))
