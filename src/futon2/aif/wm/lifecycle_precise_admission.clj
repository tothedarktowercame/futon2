(ns futon2.aif.wm.lifecycle-precise-admission
  "A08a: independent precise-record admission seam.

  Given an already assembled generic trial record and explicitly
  caller-bound exact precision controls δ, δl, n, δβ, invoke the pinned
  checker futon2.aif.generic.precise-record/check-run-precise (futon2 main
  1e97642061066f277e5934eea62add1716a86937) unchanged and admit the record
  only on an actual :valid true verdict.

  Correspondence authority: trial/finish assembles the record with :delta,
  :delta-l, :n and :delta-beta (generic/src/futon2/aif/generic/run_record.clj
  :308-309), so each caller-bound control is compared against the recorded
  value. A mismatch, or an absent recorded control, is a typed refusal —
  never a silent substitution of the recorded value for the bound one or
  vice versa.

  The record and the bound controls are passed through exactly: no derived
  caps, no unsigned defaults, no coercion of inexact numbers to exact, and
  no legacy fallback when the verdict is :valid false. Malformed inputs and
  exceptions during input lookup yield typed refusals before checking.

  Scope: record admission only. Not the driver, persistence, click
  anchoring, lifecycle certification, W1/W2, the A0 cap proof, or any
  live-wiring claim."
  (:require [futon2.aif.generic.precise-record :as precise]))

(defn- exact-rational?
  "Only exact integers and ratios are admitted as precision controls.
  Floating point and BigDecimal are refused, never coerced."
  [x]
  (or (integer? x) (ratio? x)))

(defn- refusal [reason detail]
  {:status :refused :reason reason :detail detail})

(def ^:private recorded-control-keys [:delta :delta-l :n :delta-beta])

(defn- bound-controls-shape
  "The checker preconditions: δ, δl, δβ exact rationals; n an int. Returns
  the first violation as a typed refusal detail, or nil when well-formed."
  [{:keys [delta delta-l n delta-beta]}]
  (cond
    (not (exact-rational? delta))
    {:part :delta :problem :not-exact-rational :value delta}

    (not (exact-rational? delta-l))
    {:part :delta-l :problem :not-exact-rational :value delta-l}

    (not (int? n))
    {:part :n :problem :not-an-int :value n}

    (not (exact-rational? delta-beta))
    {:part :delta-beta :problem :not-exact-rational :value delta-beta}

    :else nil))

(defn- control-correspondence
  "Compare each bound control with the value the pinned record declares.
  Returns {:part key :recorded r :bound b} on the first mismatch, or
  {:part key :problem :not-recorded} when the record does not declare a
  control that trial/finish specifies; nil when all four correspond."
  [record bound]
  (reduce (fn [_ key]
            (if-not (contains? record key)
              (reduced {:part key :problem :not-recorded})
              (let [recorded (get record key)
                    provided (get bound key)]
                (when (not= recorded provided)
                  (reduced {:part key :problem :mismatch
                            :recorded recorded :bound provided})))))
          nil recorded-control-keys))

(defn- protected-lookup
  "Keyword access can throw even on map? inputs, for example in sorted-map
  comparators. Keep those failures distinct from checker exceptions."
  [reason part lookup]
  (try
    (lookup)
    (catch Exception e
      (refusal reason {:part part :problem :lookup-failed
                       :exception (.getName (class e))
                       :message (ex-message e)}))))

(defn- check-precise [record {:keys [delta delta-l n delta-beta]}]
  (let [invocation
        (try
          {:status :ok
           :verdict (precise/check-run-precise record delta delta-l n delta-beta)}
          (catch Throwable t
            {:status :threw
             :evidence {:exception (.getName (class t))
                        :message (ex-message t)}}))]
    (cond
      (= :threw (:status invocation))
      (refusal :checker-threw (:evidence invocation))

      (true? (:valid (:verdict invocation)))
      {:status :admitted :record record :verdict (:verdict invocation)}

      :else
      (refusal :precise-check-failed {:verdict (:verdict invocation)}))))

(defn admit-precise-record
  "Admit an assembled generic record under caller-bound exact controls.

  `controls` must be a map {:delta d :delta-l dl :n n :delta-beta db} with
  exact rationals d/dl/db and an int n; the caller binds them, they are
  never read from anywhere else.

  Outcomes:
  - {:status :admitted :record record :verdict check} — the pinned checker
    returned :valid true; :record is the caller's record unchanged and
    :verdict is the checker's full evidence map.
  - {:status :refused :reason ... :detail ...} — otherwise. :reason is one
    of :malformed-record, :malformed-controls, :control-mismatch,
    :checker-threw, :precise-check-failed. On :precise-check-failed the
    checker's evidence map is retained under :detail :verdict."
  [record controls]
  (cond
    (not (map? record))
    (refusal :malformed-record {:part :record :problem :not-a-map})

    (not (map? controls))
    (refusal :malformed-controls {:part :controls :problem :not-a-map})

    :else
    ;; Capture only the four bound values, unchanged, before destructuring.
    ;; Subsequent validation and the checker do not re-read the caller map.
    (let [{:keys [bound] :as lookup}
          (protected-lookup :malformed-controls :controls
                            #(hash-map :bound (select-keys controls recorded-control-keys)))]
      (if (= :refused (:status lookup))
        lookup
        (if-let [shape-error (bound-controls-shape bound)]
          (refusal :malformed-controls shape-error)
          (or (protected-lookup :malformed-record :record
                                #(when-let [mismatch (control-correspondence record bound)]
                                   (refusal :control-mismatch mismatch)))
              (check-precise record bound)))))))
