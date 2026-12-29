(ns futon2.aif.wm.lifecycle-hole-lines
  "Pure codec for the mission's Observation, Return, NoVerdict and Fit lines.
  Render uses K10 source metadata. Replay uses caller-supplied pinned text."
  (:require [clojure.string :as str]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-hole-table :as p1])
  (:import [java.time LocalDateTime]
           [java.time.format DateTimeParseException]))

(def ^:private forms
  {:observation ["Observation:" [:at :value :author :judge :above :evidence :instrument
                                 :reliability :artifact :tokens :pin :handed :unit]]
   :return ["Return:" [:at :above :tokens :pin :handed]]
   :no-verdict ["NoVerdict:" [:at :author :judge :above :job :tokens :pin :handed :unit]]
   :fit ["Fit:" [:at :pattern :if :however :because :fitter :judge :tension :ground :result :pin]]})

(defn- refusal [reason]
  {:status :refused :reason reason})

(defn- field-value? [s]
  (and (string? s) (boolean (re-matches #"[^\s=]+" s))))

(defn- utc-minute? [s]
  (and (string? s)
       (re-matches #"[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}Z" s)
       (try
         (LocalDateTime/parse (subs s 0 16))
         true
         (catch DateTimeParseException _ false))))

(defn- rational [text]
  (when-let [[_ p q] (re-matches #"([0-9]+)(?:/([0-9]+))?" text)]
    (let [denominator (bigint (or q "1"))]
      (when (pos? denominator)
        (/ (bigint p) denominator)))))

(defn- unit-id? [id]
  (and (field-value? id) (not (re-find #"[:,@]" id))))

(defn- parse-handed [text]
  (reduce (fn [{:keys [handed owners] :as result} entry]
            (let [split (str/last-index-of entry ":")
                  label (when split (subs entry 0 split))
                  [hole square] (when label (str/split label #"@" 2))
                  unit (if (= label "return") #{} #{(or square hole)})
                  weight (when split (rational (subs entry (inc split))))]
              (cond
                (or (not (unit-id? hole))
                    (and square (or (= hole "return") (not (unit-id? square)))))
                (reduced (refusal :invalid-handed))
                (not (and weight (pos? weight))) (reduced (refusal :invalid-weight))
                (and (seq unit) (some seq (keys handed))
                     (not= (some? square) (some? owners)))
                (reduced (refusal :mixed-handed))
                (contains? handed unit) (reduced (refusal :duplicate-unit))
                :else (cond-> (assoc-in result [:handed unit] weight)
                        square (assoc-in [:owners square] hole)))))
          {:handed {}} (str/split text #"," -1)))

(defn- unit-label [unit owner]
  (if (empty? unit)
    "return"
    (let [id (first unit)
          hole (owner id)]
      (cond
        (or (not (unit-id? hole)) (= hole "return")) nil
        ;; Legacy K15 callers use symbolic keywords as hole aliases.
        (or (= hole id) (keyword? id)) hole
        (unit-id? id) (str hole "@" id)))))

(defn- render-handed [handed owner]
  (let [entries
        (reduce-kv
         (fn [entries unit weight]
           (cond
             (not (set? unit)) (reduced (refusal :invalid-handed))
             (> (count unit) 1) (reduced (refusal :grouped-unit))
             (not (and (or (integer? weight) (ratio? weight)) (<= 0 weight)))
             (reduced (refusal :invalid-weight))
             (zero? weight) entries
             :else
             (let [id (unit-label unit owner)]
               (cond
                 (nil? id) (reduced (refusal :invalid-handed))
                 (contains? entries id) (reduced (refusal :duplicate-unit))
                 :else (assoc entries id weight)))))
         {} handed)]
    (cond
      (:reason entries) entries
      (empty? entries) (refusal :invalid-handed)
      (let [labels (keys (dissoc entries "return"))]
        (and (some #(str/includes? % "@") labels)
             (some #(not (str/includes? % "@")) labels)))
      (refusal :mixed-handed)
      ;; Sort by the complete wire label, independent of map traversal order.
      :else (str/join "," (map (fn [[id w]] (str id ":" w)) (sort-by key entries))))))

(defn- parse-tokens [kind text]
  (if (= kind :return)
    (when (re-matches #"[0-9]+" text) {:total (bigint text)})
    (when-let [[_ a j i] (re-matches #"author:([0-9]+),judge:([0-9]+),instrument:([0-9]+)" text)]
      {:author (bigint a) :judge (bigint j) :instrument (bigint i)})))

(defn- render-tokens [kind {:keys [author judge instrument total]}]
  (if (= kind :return)
    (str (or total (+' author judge instrument)))
    (str "author:" author ",judge:" judge ",instrument:" instrument)))

(defn- parse-pin [text]
  (when-let [[_ commit sha] (re-matches #"([0-9a-fA-F]{4,40}):([0-9a-f]{64})" text)]
    {:commit commit :content-sha256 sha}))

(defn- parse-observation [{:keys [value evidence instrument reliability artifact]}]
  (let [[tag receipt] (str/split evidence #":" 2)
        [modality rest] (str/split instrument #"@" 2)
        split (when rest (str/last-index-of rest "#"))
        revision (when split (subs rest 0 split))
        code-hash (when split (subs rest (inc split)))
        r (when (re-matches #"[0-9]+/[0-9]+" reliability) (rational reliability))]
    (cond
      (not (#{"passing-witness" "recorded-mismatch"} value)) (refusal :invalid-value)
      (not (and (#{"independent-replay" "external-judgment"} tag) (seq receipt)))
      (refusal :invalid-evidence)
      (not (and (seq modality) (seq revision) (seq code-hash))) (refusal :invalid-instrument)
      (not (and r (< 1/2 r) (<= r 1))) (refusal :invalid-reliability)
      :else {:value (keyword value)
             :evidence {:tag (keyword tag) :receipt receipt}
             :instrument {:modality modality :revision revision :code-hash code-hash :reliability r}
             :artifact-revision artifact})))

(defn- parse-job [text]
  ;; The final state is a single word. The Agency id may contain colons.
  (let [split (str/last-index-of text ":")]
    (if (and split (pos? split) (< split (dec (count text))))
      {:job-id (subs text 0 split) :state (subs text (inc split))}
      (refusal :invalid-job))))

(defn- unit-error [kind {:keys [handed owners unit] :as fields} hole-id]
  (let [required? (and (not= kind :return) (seq owners))]
    (cond
      (and required? (not (contains? fields :unit))) :missing-unit
      (and (not required?) (contains? fields :unit)) :unexpected-unit
      (and required? (not (and (contains? owners unit) (pos? (get handed #{unit} 0)))))
      :unit-not-handed
      (and required? hole-id (not= hole-id (get owners unit))) :unit-wrong-hole)))

(defn- decode [kind fields]
  (let [{:keys [at above author judge pin handed tokens]} fields
        pin (parse-pin pin)
        handed (parse-handed handed)
        tokens (parse-tokens kind tokens)
        indexed (merge handed (select-keys fields [:unit]))
        problem (unit-error kind indexed nil)
        details (case kind
                  :observation (parse-observation fields)
                  :no-verdict (parse-job (:job fields))
                  :return {})]
    (cond
      (not (utc-minute? at)) (refusal :invalid-at)
      (nil? pin) (refusal :invalid-pin)
      (nil? tokens) (refusal :invalid-tokens)
      (:reason handed) handed
      problem (refusal problem)
      (:reason details) details
      :else {:kind kind
             :fields (merge {:at at :above above :tokens tokens :pin pin} indexed
                            (when-not (= :return kind) {:author author :judge judge})
                            details)})))

(defn- parse-pattern [text]
  ;; A valid commit and digest leave exactly the first @ and last # as
  ;; delimiters. Neither character may occur in the library path.
  (when-let [[_ path commit sha] (re-matches #"([^@#]+)@([0-9a-fA-F]{4,40})#([0-9a-f]{64})" text)]
    {:path path :commit commit :content-sha256 sha}))

(defn- parse-span [text]
  (when-let [[_ start end sha] (re-matches #"([0-9]+)-([0-9]+)#([0-9a-f]{64})" text)]
    (let [start (bigint start) end (bigint end)]
      (when (< start end)
        {:start start :end end :sha256 sha}))))

(defn- parse-judgment [text]
  (when-let [[_ answer job] (re-matches #"(yes|no):(.+)" text)]
    {:answer (keyword answer) :job-id job}))

(defn- decode-fit [{:keys [at pattern pin] :as fields}]
  (let [pattern (parse-pattern pattern)
        pin (parse-pin pin)
        spans (into {} (for [corner [:if :however :because]]
                         [corner (mapv parse-span (str/split (fields corner) #"," -1))]))
        judgments (into {} (for [key [:tension :ground :result]]
                             [key (parse-judgment (fields key))]))]
    (cond
      (not (utc-minute? at)) (refusal :invalid-at)
      (nil? pattern) (refusal :invalid-pattern)
      (nil? pin) (refusal :invalid-pin)
      (some nil? (mapcat identity (vals spans))) (refusal :invalid-span)
      (some nil? (vals judgments)) (refusal :invalid-judgment)
      :else {:kind :fit
             :fields (merge fields spans judgments {:pattern pattern :pin pin})})))

(defn parse-line
  "Parse exactly one line. Placement and the pinned reading are checked later."
  [line]
  (let [[label & parts] (str/split line #" " -1)
        kind (some (fn [[k [prefix]]] (when (= label prefix) k)) forms)
        order (second (forms kind))
        pairs (mapv #(str/split % #"=" 2) parts)
        names (mapv first pairs)
        expected (mapv name (if (and (= :unit (last order)) (not (some #{"unit"} names)))
                              (pop order) order))]
    (cond
      (nil? kind) (refusal :unknown-line-kind)
      (not= (count names) (count (set names))) (refusal :duplicate-field)
      (and (= kind :return) (some #{"unit"} names)) (refusal :unexpected-unit)
      (and (= kind :fit) (some #(= ["however" ""] %) pairs)) (refusal :empty-however)
      (some #(not (field-value? (second %))) pairs) (refusal :invalid-field-value)
      (some #(not (contains? (set expected) %)) names) (refusal :unknown-field)
      (< (count names) (count expected)) (refusal :missing-field)
      (not= names expected) (refusal :field-order)
      :else (let [fields (zipmap order (map second pairs))]
              (if (= kind :fit) (decode-fit fields) (decode kind fields))))))

(defn parse-fit-line
  "Parse one Fit line into the same kind and fields used by read-lines."
  [line]
  (let [parsed (parse-line line)]
    (if (or (= :fit (:kind parsed)) (= :refused (:status parsed)))
      parsed
      (refusal :wrong-line-kind))))

(defn- render-span [{:keys [start end sha256]}]
  (str start "-" end "#" sha256))

(defn render-fit
  "Render K23 Fit fields in wire order. The hole id comes from placement.
  Require a lossless round trip through the reader before returning text."
  [{:keys [pattern pin] :as fields}]
  (let [[label order] (forms :fit)
        values (assoc fields
                      :pattern (str (:path pattern) "@" (:commit pattern) "#" (:content-sha256 pattern))
                      :pin (str (:commit pin) ":" (:content-sha256 pin)))
        wire (fn [key]
               (case key
                 (:if :however :because) (str/join "," (map render-span (key fields)))
                 (:tension :ground :result)
                 (let [{:keys [answer job-id]} (key fields)]
                   (str (when (keyword? answer) (name answer)) ":" job-id))
                 (key values)))
        parts (mapv wire order)]
    (cond
      (empty? (:however fields)) (refusal :empty-however)
      (not (every? field-value? parts)) (refusal :invalid-field-value)
      :else
      (let [line (str/join " " (cons label (map #(str (name %1) "=" %2) order parts)))
            parsed (parse-fit-line line)]
        (cond
          (= :refused (:status parsed)) parsed
          (= fields (:fields parsed)) line
          :else (refusal :invalid-fit-fields))))))

(defn- observation-fields [{:keys [value evidence instrument artifact-revision]}]
  (let [{:keys [modality revision code-hash reliability]} instrument]
    {:value (name value)
     :evidence (str (name (:tag evidence)) ":" (:receipt evidence))
     :instrument (str modality "@" revision "#" code-hash)
     :reliability (if (integer? reliability) (str reliability "/1") (str reliability))
     :artifact artifact-revision}))

(defn- encode [kind receipt record pin commit at handed]
  (let [[label fields-order] (forms kind)
        indexed? (and (not= kind :return) (str/includes? handed "@"))
        order (if (and (not indexed?) (= :unit (last fields-order)))
                (pop fields-order) fields-order)
        unit (when (and (set? (:unit record)) (= 1 (count (:unit record))))
               (first (:unit record)))
        problem (when indexed?
                  (unit-error kind {:handed (:handed record) :owners (:owner pin) :unit unit}
                              (:hole-id receipt)))
        fields (merge {:at at :above (:above record) :handed handed
                       :tokens (render-tokens kind (:tokens receipt))
                       :pin (str commit ":" (get-in pin [:reading :content-sha256]))}
                      (when indexed? {:unit unit})
                      (select-keys receipt [:author :judge])
                      (case kind
                        :observation (observation-fields receipt)
                        :no-verdict {:job (str (:job-id receipt) ":" (:state receipt))}
                        :return {}))]
    (cond
      problem (refusal problem)
      (not (every? field-value? (map fields order))) (refusal :invalid-field-value)
      (not (parse-pin (:pin fields))) (refusal :invalid-pin)
      (and (= kind :observation)
           (or (str/includes? (get-in receipt [:instrument :modality]) "@")
               (str/includes? (get-in receipt [:instrument :code-hash]) "#")))
      (refusal :ambiguous-instrument)
      :else (str/join " " (cons label (map #(str (name %) "=" (fields %)) order))))))

(defn render
  "Render one checked K10 result and its handed dispatch. Resolve singleton
  indices through the original pin. Zero weights are omitted."
  [kind checked record commit at]
  (let [{:keys [pin dispatch]} (::observation/source (meta checked))
        actual-kind (cond (:observation checked) :observation
                          (:hole-id checked) :no-verdict
                          :else :return)
        handed (when (and (map? (:handed record)) (ifn? (:owner pin)))
                 (render-handed (:handed record) (:owner pin)))]
    (cond
      (or (= kind :fit) (nil? (forms kind))) (refusal :unknown-line-kind)
      (= :refused (:status checked)) checked
      (not (utc-minute? at)) (refusal :invalid-at)
      (not (field-value? (:above record))) (refusal :invalid-field-value)
      (:reason handed) handed
      (not (observation/checked? checked)) (refusal :unchecked-observation)
      (not= kind actual-kind) (refusal :wrong-line-kind)
      :else
      (let [wire (encode kind (or (:observation checked) (:receipt checked))
                         record pin commit at handed)]
        (cond
          (:reason wire) wire
          (not= dispatch record) (refusal :dispatch-mismatch)
          :else wire)))))

(defn- heading [text section ids]
  (cond
    (= text "## Breadcrumbs") [:breadcrumbs nil]
    (= text "## Step returns") [:returns nil]
    (re-find #"^#{1,2} " text) [nil nil]
    (str/starts-with? text "### ")
    (let [[_ id] (re-matches #"### Breadcrumb (\S+) — .*" text)]
      [section (when (and (= :breadcrumbs section) (contains? ids id)) id)])
    :else nil))

(defn read-lines
  "Read the current file in physical order. Breadcrumb ids belong to the
  current P1 table. Only the pinned text is used for replay."
  [table text]
  (let [ids (set (map :id (:holes table)))
        last-hole (:id (last (:holes table)))]
    (loop [lines (seq (str/split-lines text)) number 1 section nil hole nil
           past-last? false previous nil result []]
      (if-let [line (first lines)]
        (if-let [[next-section next-hole] (heading line section ids)]
          (recur (next lines) (inc number) next-section next-hole
                 (or past-last? (and next-hole (= next-hole last-hole))) previous result)
          (if (re-find #"^(?:Observation|Return|NoVerdict|Fit):|^\w+: at=" line)
            (let [{:keys [kind fields reason] :as parsed} (parse-line line)
                  at (:at fields)
                  problem (cond
                            reason reason
                            (and (= kind :return) (not (and past-last? (= section :returns))))
                            :outside-step-returns
                            (and (not= kind :return) (nil? hole)) :outside-breadcrumb
                            (and previous (neg? (compare at previous))) :out-of-order)]
              (if problem
                (assoc (refusal problem) :line number)
                (recur (next lines) (inc number) section hole past-last? at
                       (conj result (assoc parsed :line number :hole-id hole
                                          :path (get-in table [:reading :path]))))))
            (recur (next lines) (inc number) section hole past-last? previous result)))
        result))))

(defn line->inputs
  "Replay a placed line at its dispatch pin. The pair is [dispatch receipt].
  Indexed entries require the pinned K53 catalogue and an explicit enacted
  square on attempts. Bare lines retain the breadcrumb id as their unit."
  ([parsed pinned-text] (line->inputs parsed pinned-text nil))
  ([{:keys [kind fields hole-id path] :as parsed} pinned-text catalogue]
   (let [{:keys [pin handed owners above author judge]} fields
         table (p1/read-hole-table {:path path :text pinned-text})
         ids (set (map :id (:holes table)))
         owner (or owners (zipmap ids ids))
         problem (unit-error kind fields hole-id)
         unit (cond
                (= kind :return) #{}
                owners #{(:unit fields)}
                :else #{hole-id})]
     (cond
       (= :refused (:status parsed)) parsed
       (= kind :fit) (refusal :wrong-line-kind)
       (= :refused (:status table)) table
       (not= (:content-sha256 pin) (get-in table [:reading :content-sha256])) (refusal :pin-mismatch)
       (and (not= kind :return) (nil? hole-id)) (refusal :outside-breadcrumb)
       (and (= kind :return) hole-id) (refusal :outside-step-returns)
       problem (refusal problem)
       (or (and hole-id (not (contains? ids hole-id)))
           (some #(not (contains? ids (owner %))) (mapcat identity (keys handed))))
       (refusal :unknown-hole)
       (and owners (not (map? (:owners catalogue)))) (refusal :missing-catalogue)
       (and owners (get-in catalogue [:pin :sha256])
            (not= (:content-sha256 pin) (get-in catalogue [:pin :sha256])))
       (refusal :pin-mismatch)
       (and owners
            (some (fn [[id hole]] (not= hole (get-in catalogue [:owners id]))) owners))
       (refusal :owner-mismatch)
       :else
       (let [record {:unit unit :selected unit :worker author :judge judge :above above
                     :recipient (if (= kind :return) :plan [:worker author]) :handed handed}
             receipt (cond-> (dissoc fields :at :above :handed :owners :unit :pin)
                       hole-id (assoc :hole-id hole-id))]
         (with-meta [record receipt]
           {:table table :pin {:reading (:reading table) :owner owner}
            :commit (:commit pin)}))))))
