(ns futon2.aif.kinds.lower
  "Checked producer for the linked lower stopped estimate.  A receipt is
  produced only when the recorded and independently recomputed estimates are
  exactly equal at the same stop and temperature."
  (:require [futon2.aif.action-identity :as identity]
            [futon2.aif.first-model-carrier :as carrier]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def schema :wm/lower-producer-receipt-v1)

(defn- refusal [reason & [detail]]
  (merge {:status :refused :reason reason} detail))

(defn- finite-nonnegative? [x]
  (and (number? x) (Double/isFinite (double x)) (not (neg? x))))

(defn produce
  "Produce a linked lower receipt from a recomputation boundary.

  SOURCE carries :run/id, pins, outcomes, stop, temperature,
  :recorded-vector and :recomputed-vector.  CHECKER-RECEIPT-PIN identifies the
  separately persisted check invocation."
  [source checker-receipt-pin]
  (let [{:keys [outcomes recorded-vector recomputed-vector stop temperature]} source]
    (cond
      (not (string? (:run/id source))) (refusal :lower/run-identity)
      (not (and (carrier/content-pin? (:model-pin source))
                (carrier/content-pin? (:record-pin source))))
      (refusal :lower/source-pins)
      (not (carrier/content-pin? checker-receipt-pin))
      (refusal :lower/checker-receipt)
      (or (not (vector? outcomes)) (empty? outcomes)
          (not= (count outcomes) (count recorded-vector))
          (not= (count outcomes) (count recomputed-vector)))
      (refusal :lower/dimension)
      (or (not-every? finite-nonnegative? recorded-vector)
          (not-every? finite-nonnegative? recomputed-vector))
      (refusal :lower/nonnegative)
      (not= recorded-vector recomputed-vector)
      (refusal :lower/recomputation-mismatch
               {:recorded recorded-vector :recomputed recomputed-vector})
      (not (nat-int? stop)) (refusal :lower/stop)
      (not (and (number? temperature) (pos? temperature)))
      (refusal :lower/temperature)
      :else
      (let [evidence {:run/id (:run/id source)
                      :model-pin (:model-pin source)
                      :record-pin (:record-pin source)
                      :outcomes outcomes :vector recorded-vector
                      :stop stop :temperature temperature}]
        {:status :ready
         :receipt (assoc evidence
                         :schema/id schema
                         :received? true
                         :estimate {:kind :smoothed-at-stop
                                    :stop stop :temperature temperature}
                         :checker-receipt-pin checker-receipt-pin
                         :evidence-digest (identity/digest evidence))}))))
