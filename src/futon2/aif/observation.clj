(ns futon2.aif.observation
  "AIF observation layer for the War Machine.

   Normalises raw scan data (from `futon2.report.war-machine`'s
   `scan-*` projection functions) into a 15-channel observation
   vector in [0,1]. This is the War Machine's g-observe — the bridge
   between scan data and the AIF loop.

   cf. cyberants `ants/aif/observe.clj` — same pattern, strategic domain.")

(def observation-channels
  "The war machine's observation channels, harmonized from all vocabularies.
   Each channel is a named terminal with a source vocabulary and normalization.

   v0.10 added `:annotation-health` — the first belief-derived channel,
   sourced from `stack-annotations.edn`'s `:lift-anomalies` density.
   It is the channel for which R3a (likelihood model) is satisfied in v0.10."
  [:loop-health           ;; overall loop health [0,1] — from holistic argument
   :support-coverage      ;; S1-S5 evidence coverage [0,1] — from holistic argument
   :attack-coverage       ;; A1-A4 evidence coverage [0,1] — from holistic argument
   :mission-health        ;; mission triage health [0,1] — from peripheral-aif
   :stack-pct             ;; stack commit % [0,1] — from logic model / joe-hud
   :consulting-pct        ;; consulting commit % [0,1] — from JSDQ
   :portfolio-pct         ;; portfolio commit % [0,1] — from JSDQ
   :mathematics-pct       ;; mathematics commit % [0,1] — from JSDQ
   :active-repo-ratio     ;; active repos / total repos [0,1] — from logic model
   :sorry-count-norm      ;; open sorrys / 10 (capped at 1) — from sorry topology
   :coupling-density      ;; coupling edges / max edges [0,1] — from temporal analysis
   :ticks-firing-ratio    ;; firing ticks / total ticks [0,1] — from logic model
   :depositing-signal     ;; depositing cardinal direction [0,1] — from daily scan frames
   :annotation-health     ;; 1 − (lift-anomalies / sections) — from stack-annotations.edn (v0.10; R3a-likelihood-derived)
   :operator-turn         ;; typed operator turn strength, retaining mark and source pin
   ])

(def ^:private missing ::missing)

(defn- classify-input
  "Classify one raw input at PATH in DATA.

   :absent  — key missing or explicitly nil (nil is not a measurement).
   :invalid — present but not a number (false, string, …); :raw names it.
   :number  — a usable numeric reading."
  [data path]
  (let [v (get-in data path missing)]
    (cond
      (or (= missing v) (nil? v)) {:kind :absent}
      (number? v) {:kind :number :value v}
      :else {:kind :invalid :raw v})))

(defn- countable?
  "True when `count` can be called on V without throwing."
  [v]
  (or (sequential? v) (map? v) (string? v) (counted? v)))

(defn- positive-finite?
  "True when N is a positive number that is not infinite or NaN. A ratio over
   an infinite denominator is not a measurement (claude-27, review of
   f1933f1ea: 3 / ##Inf was 0.0 labelled :observed)."
  [n]
  (let [d (double n)]
    (and (pos? d) (not (Double/isInfinite d)))))

(defn- absent-status
  "Status for a channel whose inputs are missing/nil: the numeric
   projection coerces to 0.0, but provenance says so."
  [paths]
  {:variant :absent
   :reason :source-field-missing
   :paths (vec paths)
   :coerced-to 0.0})

(defn- invalid-status
  "Status for a channel whose input is present but not a number."
  [raw]
  {:variant :invalid :reason :not-a-number :raw (pr-str raw)})

(defn- undefined-ratio-status
  "Status for a ratio channel whose denominator is not a positive number."
  [paths]
  {:variant :absent
   :reason :undefined-ratio
   :paths (vec paths)
   :coerced-to 0.0})

(defn- direct-reading
  "Reading {:value :status} for a channel sourced directly from PATH."
  [data path]
  (let [{:keys [kind value raw]} (classify-input data path)]
    (case kind
      :absent {:value 0.0 :status (absent-status [path])}
      :invalid {:value 0.0 :status (invalid-status raw)}
      :number {:value value :status {:variant :observed}})))

(defn- combine-inputs
  "Classify each of PATHS. All must be numbers for the channel to compute.
   Absent paths are reported in PATHS order; the first present-but-invalid
   input is reported by its raw value."
  [data paths]
  (let [classified (mapv (fn [p] [p (classify-input data p)]) paths)
        absent (into [] (comp (filter #(= :absent (:kind (second %))))
                              (map first))
                     classified)
        invalid (first (filter #(= :invalid (:kind (second %))) classified))]
    (cond
      (seq absent) {:kind :absent :paths absent}
      invalid {:kind :invalid :raw (:raw (second invalid))}
      :else {:kind :ok
             :values (into {} (map (fn [[p c]] [p (:value c)])) classified)})))

(defn- ratio-reading
  "Reading for a channel computed as a ratio from numeric inputs at PATHS.
   COMPUTE receives the path→value map and returns either an observed
   reading or an undefined-ratio reading (denominator not positive)."
  [data paths compute]
  (let [{:keys [kind raw values] :as c} (combine-inputs data paths)]
    (case kind
      :absent {:value 0.0 :status (absent-status (:paths c))}
      :invalid {:value 0.0 :status (invalid-status raw)}
      :ok (compute values))))

(def ^:private active-repos-path [:graph :summary :active-repos])
(def ^:private total-repos-path [:graph :summary :total-repos])
(def ^:private total-sorrys-path [:graph :summary :total-sorrys])
(def ^:private coupling-edges-path [:graph :summary :coupling-edges])
(def ^:private ticks-firing-path [:graph :summary :ticks-firing])
(def ^:private ticks-path [:graph :dynamics :ticks])

(def ^:private operator-marks
  #{"㊥" "㊭" "㊣" "🈚" "㊟" "🈖" "🖖" "🈯" "㊢" "㊩" "㊬" "🈹"
    "🈡" "🈳" "🈲" "🈸" "㊯" "㊝" "㊮" "🈕" "🈰" "🈝" "🈘" "㊫"})

(defn- operator-turn-reading
  "Read one typed operator turn.  VALUE is already normalized by the turn
  adapter; this boundary additionally requires a known mark and a content pin.
  The mark and pin remain in provenance instead of being erased by projection."
  [data]
  (let [{:keys [mark turn-pin value] :as turn} (:operator-turn data)]
    (cond
      (nil? turn) {:value 0.0 :status (absent-status [[:operator-turn]])}
      (not (operator-marks mark))
      {:value 0.0 :status {:variant :invalid :reason :unknown-operator-mark
                           :raw (pr-str mark)}}
      (not (and (string? turn-pin) (re-matches #"[0-9a-f]{64}" turn-pin)))
      {:value 0.0 :status {:variant :invalid :reason :operator-turn-pin-invalid
                           :raw (pr-str turn-pin)}}
      (not (number? value))
      {:value 0.0 :status (invalid-status value)}
      :else {:value value :status {:variant :observed :mark mark :turn-pin turn-pin}})))

(defn- active-repo-reading
  "active-repos / total-repos. Denominator must be a positive number."
  [data]
  (ratio-reading data [active-repos-path total-repos-path]
                 (fn [values]
                   (let [denom (get values total-repos-path)]
                     (if (positive-finite? denom)
                       {:value (/ (double (get values active-repos-path)) denom)
                        :status {:variant :observed}}
                       {:value 0.0 :status (undefined-ratio-status [total-repos-path])})))))

(defn- sorry-count-reading
  "total-sorrys / 10, capped at 1.0 (unchanged projection)."
  [data]
  (ratio-reading data [total-sorrys-path]
                 (fn [values]
                   {:value (min 1.0 (/ (double (get values total-sorrys-path)) 10.0))
                    :status {:variant :observed}})))

(defn- coupling-reading
  "coupling-edges / max-edges, capped at 1.0 (unchanged projection).
   max-edges = n(n−1)/2; defined only when total-repos is positive and
   max-edges is positive."
  [data]
  (ratio-reading data [coupling-edges-path total-repos-path]
                 (fn [values]
                   (let [n (get values total-repos-path)
                         max-edges (/ (* n (dec n)) 2)]
                     (if (and (positive-finite? n) (positive-finite? max-edges))
                       {:value (min 1.0 (/ (double (get values coupling-edges-path))
                                           max-edges))
                        :status {:variant :observed}}
                       {:value 0.0 :status (undefined-ratio-status [total-repos-path])})))))

(defn- ticks-reading
  "ticks-firing / count(ticks). :ticks must be countable; an empty ticks
   collection makes the ratio undefined."
  [data]
  (let [ticks (get-in data ticks-path missing)
        firing (get-in data ticks-firing-path missing)
        absent-paths (cond-> []
                       (or (= missing ticks) (nil? ticks)) (conj ticks-path)
                       (or (= missing firing) (nil? firing)) (conj ticks-firing-path))]
    (cond
      (seq absent-paths)
      {:value 0.0 :status (absent-status absent-paths)}

      (not (countable? ticks))
      {:value 0.0 :status (invalid-status ticks)}

      (not (number? firing))
      {:value 0.0 :status (invalid-status firing)}

      :else
      (let [total (count ticks)]
        (if (pos? total)
          {:value (/ (double firing) total)
           :status {:variant :observed}}
          {:value 0.0 :status (undefined-ratio-status [ticks-path])})))))

(def ^:private direct-paths
  {:loop-health [:loop-health :overall]
   :support-coverage [:support-attack :support-coverage]
   :attack-coverage [:support-attack :attack-coverage]
   :mission-health [:mission-triage :health]
   :stack-pct [:graph :dynamics :commit-percentages :stack]
   :consulting-pct [:graph :dynamics :commit-percentages :consulting]
   :portfolio-pct [:graph :dynamics :commit-percentages :portfolio]
   :mathematics-pct [:graph :dynamics :commit-percentages :mathematics]
   :depositing-signal [:frames :depositing-signal]
   :annotation-health [:annotation-graph :health]})

(defn- channel-readings
  "Compute {:value :status} for every channel. Never throws: a present but
   unusable input becomes a coerced 0.0 with a tagged status."
  [data]
  (merge (into {} (map (fn [[channel path]]
                         [channel (direct-reading data path)]))
                direct-paths)
         {:active-repo-ratio (active-repo-reading data)
          :sorry-count-norm (sorry-count-reading data)
          :coupling-density (coupling-reading data)
          :ticks-firing-ratio (ticks-reading data)
          :operator-turn (operator-turn-reading data)}))

(defn observation-status
  "Return the tagged provenance for CHANNEL in an observation from `observe`."
  [observation channel]
  (get (::channel-statuses (meta observation)) channel
       {:variant :absent :reason :status-metadata-missing}))

(defn- invalid-observed-reason
  "Classify why VALUE is not a valid [0,1] channel reading, or nil if valid."
  [value]
  (cond
    (not (number? value)) :not-a-number
    (not (== value value)) :not-finite ;; NaN
    (or (= ##Inf value) (= ##-Inf value)) :not-finite
    (or (< value 0) (> value 1)) :out-of-range
    :else nil))

(defn observation-envelope
  "Return an EDN-safe tagged observation for persistence or typed consumers.

   Existing numeric consumers can continue to use the map returned by
   `observe`; new boundaries should persist this envelope so absence is not
   erased by EDN metadata printing. An :invalid channel status is passed
   through unchanged: the offending input's raw form is the diagnostic."
  [observation]
  {:type :futon2.aif/tagged-observation
   :channels
   (into {}
         (map (fn [channel]
                (let [status (observation-status observation channel)
                      value (get observation channel 0.0)]
                  [channel
                   (cond
                     (= :observed (:variant status))
                     (if-let [reason (invalid-observed-reason value)]
                       {:variant :invalid :reason reason :raw (pr-str value)}
                       (assoc status :value value))

                     (= :invalid (:variant status))
                     status

                     :else
                     (assoc status :value
                            (if (and (= :absent (:variant status))
                                     (contains? status :coerced-to))
                              (:coerced-to status)
                              value)))])))
         observation-channels)})

(defn observe
  "Produce normalized observation vector from raw scan data.
   Returns a map of channel-id → numeric value.

   This is the war machine's g-observe: the bridge between
   raw scan data and the AIF loop. `observe` never throws on any input
   value: a present-but-non-numeric input, a nil input, and a ratio whose
   denominator is not a positive number all coerce the channel to 0.0 and
   are tagged in metadata provenance (`observation-status`) as :invalid
   :not-a-number, :absent :source-field-missing, or :absent :undefined-ratio
   respectively. Computed values are not clamped; an out-of-range number
   stays as computed with status :observed, and `observation-envelope`
   tags it :invalid :out-of-range at the persistence boundary."
  [data]
  (let [readings (channel-readings data)]
    (with-meta
      (into {} (map (fn [[channel reading]] [channel (:value reading)])) readings)
      {::channel-statuses
       (into {} (map (fn [[channel reading]] [channel (:status reading)])) readings)})))

(defn sense->vector
  "Convert an observation to its ordered numeric vector, requiring the exact
   tagged envelope beside it. Requiring both objects makes absence provenance
   part of every vector boundary."
  [obs envelope]
  (let [expected (observation-envelope obs)]
    (when-not (= expected envelope)
      (throw (ex-info "numeric observation vector requires its matching envelope"
                      {:expected-type (:type expected)
                       :provided-type (:type envelope)})))
    (mapv #(get obs % 0.0) observation-channels)))
