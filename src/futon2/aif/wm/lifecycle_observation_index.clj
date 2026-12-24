(ns futon2.aif.wm.lifecycle-observation-index
  "WM-P3c: compose the checked held receipt and counted model input into a
  generic step-1 Received value. No trial execution or live authority."
  (:require [futon2.aif.generic.model :as model]
            [futon2.aif.wm.lifecycle-lower-model-input :as lower]
            [futon2.aif.wm.lifecycle-receipt-cell :as receipt]))

(def ^:private site-keys [:click-id :run-id :slot :source-sha256])

(defn- refuse [reason detail]
  {:status :refused :reason reason :detail detail})

(defn- guarded-input [reason f]
  (try
    (f)
    (catch Exception e
      (refuse reason {:exception (.getName (class e)) :message (ex-message e)}))))

(defn- index-for-model [{:keys [observation-cell] :as projected} binding]
  (let [{:keys [status input] :as lowered} (lower/lower-model-input binding)]
    (if (not= :ok status)
      lowered
      (let [held-site (select-keys projected site-keys)
            model-site (get-in binding [:authority :site])
            expected-observations (get-in binding [:authority :order :observations])
            observations (:observations input)]
        (cond
          (not (and (map? model-site) (= (set site-keys) (set (keys model-site)))))
          (refuse :missing-model-site {:model-site model-site})

          (not= held-site model-site)
          (refuse :model-site-mismatch {:held-site held-site :model-site model-site})

          (not (and (vector? observations) (= expected-observations observations)))
          (refuse :model-observation-order-mismatch
                  {:expected expected-observations :emitted observations})

          :else
          (if-some [index (first (keep-indexed (fn [i cell] (when (= observation-cell cell) i))
                                              observations))]
            {:status :ok :received (model/received :said index)}
            (refuse :unindexed-observation-cell {:observation-cell observation-cell})))))))

(defn held-click-received
  "Return {:status :ok :received {:kind :said :value index}} or a typed refusal.

  `bytes` are the raw held click; `expected` independently pins its exact
  {:click-id :run-id :slot :source-sha256}. `binding` is the P2 envelope
  {:declaration ... :authority {:order ... :handed-prior ... :site ...}}.
  The caller supplies :authority/:site separately for the prepared model
  order and prior, with the same four keys as `expected`. It must match
  the site verified from the held bytes. This is value agreement, not
  authentication. The model's emitted observation vector must be the
  authority's declared order. The observation is indexed literally; in
  particular [nil cost] is step-1 :said, never step-0 :nothing.

  P3a and P2 refusals pass through. Input exceptions from receipt projection
  and from the model binding are contained separately."
  [bytes expected binding]
  (let [projected (guarded-input :malformed-held-click
                                 #(receipt/held-click-observation-cell bytes expected))]
    (if (not= :ok (:status projected))
      projected
      (guarded-input :malformed-model-binding #(index-for-model projected binding)))))
