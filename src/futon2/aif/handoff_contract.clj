(ns futon2.aif.handoff-contract
  "One representation of an external producer/consumer contract."
  (:require [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.pprint :as pp]
            [clojure.string :as str]))

(def schema :wm/handoff-contract-v1)

(defn- parse-map [s]
  (try (let [v (json/parse-string s true)] (when (map? v) v))
       (catch Exception _ nil)))

(defn- parse-edn-map [s]
  (try
    (with-open [r (java.io.PushbackReader. (java.io.StringReader. s))]
      (let [v (edn/read {:eof ::eof} r)
            trailing (edn/read {:eof ::eof} r)]
        (when (and (map? v) (= ::eof trailing))
          (with-meta v {::normalization
                        {:kind :edn-map-to-handoff-map
                         :recorded? true}}))))
    (catch Exception _ nil)))

(defn response-normalization
  "Normalization evidence attached to an unambiguously decoded response."
  [answer]
  (::normalization (meta answer)))

(defn- balanced-object-spans
  "The top-level balanced `{...}` spans of s, in order. Depth is counted
  outside JSON strings within a span (`\\\"` and `\\\\` escapes respected);
  text outside every span is not inspected for quotes. nil when a `}` closes
  nothing or a `{` is left open at the end."
  [^String s]
  (let [n (count s)]
    (loop [i 0 depth 0 start 0 quoted? false escaped? false spans []]
      (if (= i n)
        (when (zero? depth) spans)
        (let [c (.charAt s i)]
          (cond
            (and quoted? escaped?) (recur (inc i) depth start true false spans)
            (and quoted? (= c \\)) (recur (inc i) depth start true true spans)
            (and quoted? (= c \")) (recur (inc i) depth start false false spans)
            quoted? (recur (inc i) depth start true false spans)
            (and (pos? depth) (= c \")) (recur (inc i) depth start true false spans)
            (= c \{) (recur (inc i) (inc depth) (if (zero? depth) i start)
                            false false spans)
            (= c \}) (cond
                       (zero? depth) nil
                       (= 1 depth) (recur (inc i) 0 start false false
                                          (conj spans (subs s start (inc i))))
                       :else (recur (inc i) (dec depth) start false false spans))
            :else (recur (inc i) depth start false false spans)))))))

(defn response-json-object
  "Decode one JSON object from an external handoff response. A response may
  be the map itself; or a string holding exactly one Markdown fence containing
  exactly one JSON object, with prose before or after the fence accepted
  (occ-c6325db5, 2026-10-17: the author returned the validated analysis
  fenced, followed by a one-line completion note, and the
  whole-response-fence requirement refused it and abstained the click); or,
  when there is no fence, a string holding exactly one balanced top-level
  JSON object, with prose before or after it accepted (F44a, 2026-10-20:
  on clicks 13 and 14 the author answered with a sentence and then one
  unfenced object, and the nil decode closed the click
  :open-cascade-review-answer-invalid before the reviewer was contacted;
  F44b names that case :open-cascade-author-answer-invalid).
  The fence rule keeps precedence when a fence is present. More than one
  fence, two unfenced objects, a `{` in the prose that leaves the object
  unclosed, arrays, scalars, prose alone and malformed JSON are refused as nil.
  A whole-string scalar parse is not trusted: cheshire stops at the first
  scalar (M-repl-circus, 2026-11-15: prose beginning \"0 problems — pin
  matches.\\n\\n{...}\" parsed as the number 0 and the balanced object was
  refused), so a scalar whole-parse counts as unparsed and the span rule
  decides; a scalar ALONE still has no object span and stays refused.

  This is a representation rule, not a semantic validator: callers still
  validate request binding, schema and fields after decoding."
  [raw]
  (cond
    (map? raw) raw
    (string? raw)
    (let [trimmed (str/trim raw)
          ;; A reply that is one balanced object from first character to last
          ;; is taken before the fence rule: fence marks inside its strings
          ;; are quoted text, not a fence (D20, 2026-12-03: a valid statements
          ;; reply quoting mission text with two fence marks was refused).
          whole-object (when (= [trimmed] (balanced-object-spans trimmed))
                         (parse-map trimmed))
          fences (re-seq #"(?s)```[^\n]*\n(.*?)```" raw)]
      (cond
        whole-object whole-object
        (seq fences)
        (when (= 1 (count fences))
          (let [candidate (second (first fences))]
            (or (parse-map candidate) (parse-edn-map candidate))))
        :else
        (let [whole (let [v (try (json/parse-string raw true)
                                 (catch Exception _ ::unparsed))]
                      ;; a whole string that parses to an array is refused
                      ;; here; a bare object is its own single span. A scalar
                      ;; whole-parse is demoted to ::unparsed: cheshire stops
                      ;; at the leading scalar of "0 problems ... {..}" style
                      ;; prose (M-repl-circus, 2026-11-15), and the span rule
                      ;; must decide; a scalar alone has no span and stays
                      ;; refused.
                      (if (coll? v) v ::unparsed))
              spans (balanced-object-spans raw)]
          (when (and (or (map? whole) (= ::unparsed whole))
                     (= 1 (count spans)))
            (let [candidate (first spans)]
              (or (parse-map candidate) (parse-edn-map candidate)))))))))

(defn contract [{:keys [id version response validator] :as value}]
  (when-not (and (keyword? id) (pos-int? version) (map? response)
                 (keyword? (:id validator)) (pos-int? (:version validator)))
    (throw (ex-info "Invalid handoff contract"
                    {:handoff/refusal :contract-invalid :value value})))
  {:schema schema :id id :version version
   :response response :validator validator})

(defn prompt-block [value]
  (str "ACCEPTANCE CONTRACT (authoritative; follow exactly):\n```edn\n"
       (with-out-str (pp/pprint (contract value)))
       "```\n"))

(defn response-payload
  "The one transport rule for Agency replies. Direct injected values pass
  through. A durable terminal job uses its full :result, then legacy :text,
  then its text events. :result-summary is intentionally never consumed."
  [answer]
  (if-not (map? answer)
    answer
    (if-not (some #(contains? answer %) [:state :result :text :events])
      answer
      (let [result (:result answer)
          text (:text answer)]
        (cond
          (and (string? result) (not (str/blank? result))) result
          (and (some? result) (not (string? result))) result
          (and (string? text) (not (str/blank? text))) text
          :else (let [events (str/join "\n"
                                      (keep :text
                                            (filter #(= "text" (:type %))
                                                    (:events answer))))]
                  (when-not (str/blank? events) events)))))))

(defn response-map
  "Normalize the Agency job envelope or a directly injected response to the
  map a handoff validator consumes.  Agency's durable terminal payload is
  `:result`; older adapters used `:text`.  Keeping that transport choice here
  prevents each handoff from drifting onto a different envelope field."
  [answer]
  (cond
    (map? (:analysis answer)) (:analysis answer)
    (and (map? answer) (nil? (:state answer))) answer
    (= "done" (:state answer))
    (some response-json-object [(:result answer) (:text answer)])
    :else nil))

(defn response-parse-error
  "Diagnostic for an undecodable response; never accepts a wider grammar."
  [answer]
  (let [raw (response-payload answer)]
    (if-not (string? raw)
      "Expected a JSON object response"
      (let [fences (re-seq #"(?s)```[^\n]*\n(.*?)```" raw)
            spans (when-not (seq fences) (balanced-object-spans raw))
            candidate (cond (= 1 (count fences)) (second (first fences))
                            (= 1 (count spans)) (first spans)
                            :else raw)]
        (try
          (json/parse-string candidate true)
          "Expected exactly one JSON object (one fence or one balanced object)"
          (catch Exception e (ex-message e)))))))

(defn contact-with-format-correction
  "One completed undecodable response gets one format correction. Transport
  failures do not consume this format budget. Both responses remain evidence."
  [{:keys [contact request decode job-ref parse-error]
    :or {decode response-map job-ref :job-id parse-error response-parse-error}}]
  (let [first-response (contact request)
        first-answer (decode first-response)
        correction (when (and (nil? first-answer) (= "done" (:state first-response)))
                     {:round 1 :limit 1 :author-job (job-ref first-response)
                      :parser-error (parse-error first-response)})
        response (if correction (contact (assoc request :format-correction correction))
                     first-response)]
    {:response response :answer (if correction (decode response) first-answer)
     :format-correction correction
     :responses (cond-> [first-response] correction (conj response))}))

(defn exchange
  "Run one external handoff through the common contact boundary.

  CONTACT receives REQUEST. DECODE converts the terminal Agency payload to
  the value the consumer validates; VALIDATE returns the consumer result.
  No caller needs to inspect Agency's :state, :result or legacy :text fields.
  Every failure is returned in the same typed shape and retains the job id
  when Agency created one, except a typed pre-dispatch clock-store hold: that
  throwable remains intact for the surrounding restartable phase."
  [{:keys [contact request decode validate]
    :or {decode identity validate identity}}]
  (if-not (fn? contact)
    {:schema :wm/handoff-exchange-v1 :status :not-contacted
     :reason :contact-unavailable :contacted? false}
    (let [answer (try (contact request)
                      (catch Throwable e
                        (let [data (ex-data e)]
                          (if (and (= :clock/store-busy (:failure-kind data))
                                   (true? (:dispatch/not-created? data)))
                            (throw e)
                            {::contact-threw e}))))]
      (cond
        (::contact-threw answer)
        {:schema :wm/handoff-exchange-v1 :status :refused
         :reason :contact-threw :contacted? true
         :message (ex-message ^Throwable (::contact-threw answer))}

        (and (map? answer) (= :not-contacted (:state answer)))
        {:schema :wm/handoff-exchange-v1 :status :not-contacted
         :reason (or (:reason answer) :not-contacted) :contacted? false
         :agent (or (:author answer) (:seat answer))}

        (and (map? answer) (contains? answer :state)
             (not= "done" (:state answer)))
        (merge
         {:schema :wm/handoff-exchange-v1 :status :refused
          :reason :job-not-done :contacted? true :state (:state answer)
          :job-id (:job-id answer)}
         ;; A terminal Agency failure is evidence, not an invalid answer.
         ;; Preserve the provider's bounded terminal classification so the
         ;; calling seam can report the actual external blocker instead of
         ;; reducing every failed contact to `job-not-done`.
         (select-keys answer [:terminal-code :terminal-message]))

        :else
        (let [raw (cond
                    (not (map? answer)) answer
                    (nil? (:state answer)) answer
                    :else (response-payload answer))
              decoded (try (decode raw)
                           (catch Throwable e {::decode-threw e}))]
          (cond
            (::decode-threw decoded)
            {:schema :wm/handoff-exchange-v1 :status :refused
             :reason :response-decode-threw :contacted? true
             :job-id (:job-id answer)
             :message (ex-message ^Throwable (::decode-threw decoded))}

            (nil? decoded)
            {:schema :wm/handoff-exchange-v1 :status :refused
             :reason :response-invalid :contacted? true
             :job-id (:job-id answer) :raw-answer raw}

            :else
            (try
              {:schema :wm/handoff-exchange-v1 :status :validated
               :contacted? true :job-id (:job-id answer)
               :value (validate decoded)}
              (catch Throwable e
                {:schema :wm/handoff-exchange-v1 :status :refused
                 :reason :response-validation-threw :contacted? true
                 :job-id (:job-id answer) :message (ex-message e)
                 :raw-answer raw}))))))))

(defn outcome [contract-value request-id state detail]
  (when-not (contains? #{:not-contacted :contacted :answered :refused
                         :validated :published :consumed} state)
    (throw (ex-info "Invalid handoff outcome state"
                    {:handoff/refusal :outcome-state-invalid :state state})))
  {:schema :wm/handoff-outcome-v1
   :contract (select-keys (contract contract-value) [:id :version :validator])
   :request-id request-id :state state :detail detail})
