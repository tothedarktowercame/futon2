(ns futon2.aif.want-recruitment-reading
  "Two-stage, record-only reader boundary for abductive want recruitment."
  (:require [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.handoff-contract :as handoff]
            [futon2.aif.mission-hole-wants :as mhw]
            [futon2.aif.row-id :as row-id]
            [futon2.aif.three-halves-square :as square]
            [futon2.aif.want-recruitment :as recruitment])
  (:import [java.time Instant]))

(def ^:private statements-resource "wm/recruitment/statements-reader-v1.md")
(def ^:private judgement-resource "wm/recruitment/judgement-reader-v1.md")

(def statements-contract
  (handoff/contract
   {:id :wm/want-recruitment-statements :version 1
    :response {:wants []}
    :validator {:id :want-recruitment/check-statements :version 1}}))

(def judgement-contract
  (handoff/contract
   {:id :wm/want-recruitment-judgement :version 1
    :response {:wants []}
    :validator {:id :want-recruitment/check :version 1}}))

(defn- numbered-text [mission-text]
  (->> (str/split-lines (str mission-text))
       (map-indexed #(str (inc %1) ": " %2))
       (str/join "\n")))

(defn statements-prompt
  [target mission-text open-rows]
  ;; The Agency boundary supplies the single Requisition line from the
  ;; request's :target.  Repeating it inside :prompt made the brief contain
  ;; two different targets (the operation name and the mission), which the
  ;; handoff validator correctly refuses before the reader can answer.
  (str "Target: " target " — War Machine recruitment statements\n\n"
       (slurp (io/resource statements-resource))
       "\n\nOPEN ACCEPTANCE ROWS (JSON):\n"
       (json/generate-string open-rows {:pretty true})
       "\n\nOUTPUT ROW SKELETON (JSON; keep every row integer unchanged):\n"
       (json/generate-string
        {:wants (mapv (fn [{:keys [line]}]
                        {:row line
                         :why-open {:text "..." :general "..." :cite [line line] :quote "..."}
                         :why-close {:text "..." :general "..." :cite [line line] :quote "..."}})
                      open-rows)}
        {:pretty true})
       "\n\nMISSION TEXT (1-BASED LINES):\n" (numbered-text mission-text)
       "\n\n" (handoff/prompt-block statements-contract)))

(defn judgement-prompt
  [target rows statements candidates]
  (str "Target: " target " — War Machine recruitment judgement\n\n"
       (slurp (io/resource judgement-resource))
       "\n\nRECRUITMENT INPUTS (JSON):\n"
       (json/generate-string
        {:wants (mapv (fn [row]
                        {:row (:line row) :text (:text row)
                         ;; one entry per statements reading of this row
                         :statements (filterv #(= (:line row) (:row %)) statements)
                         :candidates (get candidates (:line row))})
                      rows)}
        {:pretty true})
       "\n\nOUTPUT ROW SKELETON (JSON; keep every row integer unchanged):\n"
       (json/generate-string
        {:wants (mapv (fn [{:keys [line]}]
                        {:row line :recruited [] :thin false :drafted nil})
                      rows)}
        {:pretty true})
       "\n\n" (handoff/prompt-block judgement-contract)))

(defn- response-shape? [value]
  (and (map? value) (vector? (:wants value))))

(defn- dispatch!
  [contact seat target prompt kind contract]
  (let [request {:kind kind :target target :prompt prompt}
        formatted (when (fn? contact)
                    (handoff/contact-with-format-correction
                     {:contact contact :request request :decode handoff/response-map}))
        exchange (handoff/exchange
                  {:contact (when formatted (constantly (:response formatted)))
                   :request request :decode handoff/response-json-object
                   :validate (fn [value]
                               (when-not (response-shape? value)
                                 (throw (ex-info "reply lacks wants" {:reply value})))
                               value)})
        raw (some-> formatted :response handoff/response-payload)]
    {:seat seat :job-id (:job-id exchange) :exchange exchange
     :raw-reply (when (string? raw) raw) :contract (:id contract)}))

(defn- injected [raw seat job-id]
  (let [value (handoff/response-json-object raw)]
    {:seat seat :job-id job-id :raw-reply raw
     :exchange (if (response-shape? value)
                 {:status :validated :value value}
                 {:status :refused :reason :response-invalid})}))

(defn- failure-reason [exchange]
  (cond
    (= :not-contacted (:status exchange)) :not-contacted
    (= :response-invalid (:reason exchange)) :reply-unparseable
    :else :reader-handoff-refused))

(defn- normalise-space [value]
  (str/trim (str/replace (str value) #"\s+" " ")))

(defn- quote-valid? [lines statement]
  (let [cite (:cite statement) quote (:quote statement)]
    (and (vector? cite) (= 2 (count cite)) (every? integer? cite)
         (let [[a b] cite]
           (and (<= 1 a b (count lines))
                (not (str/blank? (str quote)))
                (str/includes? (normalise-space (str/join "\n" (subvec lines (dec a) b)))
                               (normalise-space quote)))))))

(defn- check-statements [mission-text open-lines reply]
  (let [lines (vec (str/split-lines (str mission-text)))]
    (reduce
     (fn [result want]
       (if-not (contains? open-lines (:row want))
         (update result :dropped conj {:want want :why :row-not-open})
         (let [checked (reduce
                        (fn [row kind]
                          (if-let [statement (get want kind)]
                            (if (quote-valid? lines statement)
                              (assoc row kind statement)
                              (update row :drops conj
                                      {:row (:row want) :kind kind
                                       :statement statement :why :quote-not-at-lines}))
                            row))
                        {:row (:row want) :drops []}
                        [:why-open :why-close])]
           (-> result
               (update :kept conj (dissoc checked :drops))
               (update :dropped into (:drops checked))))))
     {:kept [] :dropped []}
     (:wants reply))))

(defn- candidate-union [rows]
  (->> rows
       (sort-by :score >)
       (reduce (fn [{:keys [seen] :as result} candidate]
                 (if (contains? seen (:pattern candidate))
                   result
                   (-> result
                       (update :items conj candidate)
                       (update :seen conj (:pattern candidate)))))
               {:items [] :seen #{}})
       :items))

(defn- row-texts
  "The statement texts of one row's wants, as searched today: every
  :why-open/:why-close reading's :text and :general, blanks removed,
  distinct."
  [wants]
  (->> wants
       (mapcat (fn [want] (keep #(get want %) [:why-open :why-close])))
       (mapcat (juxt :text :general))
       (remove #(str/blank? (str %)))
       distinct))

(defn- search-statements
  "Candidates per row: the union over every statements reading of the row, each
  statement searched as said of this mission and as the general rule it would
  be a case of. One reading words its statements one way, and the candidates
  follow the wording (three runs on 2026-12-03 gave three different lists).
  SEARCH-ALL-FN (PC-C1h), when given, batches every distinct text into ONE
  call and the rows are built from the returned map text -> results; the
  per-text SEARCH-FN path and the extraction of the texts are unchanged."
  ([search-fn top statements] (search-statements search-fn nil top statements))
  ([search-fn search-all-fn top statements]
  (if-not (or (fn? search-all-fn) (fn? search-fn))
    {:status :absent :reason :search-unavailable}
    (try
      (let [texts-by-row (into {}
                               (map (fn [[row wants]] [row (vec (row-texts wants))]))
                               (group-by :row statements))
            all-texts (vec (distinct (mapcat val texts-by-row)))
            by-text (if (fn? search-all-fn)
                      (or (search-all-fn all-texts top) {})
                      (into {} (map (fn [text] [text (or (search-fn text top) [])]))
                            all-texts))]
        (into {}
              (map (fn [[row texts]]
                     [row (if (seq texts)
                            (candidate-union (mapcat #(or (by-text %) []) texts))
                            {:row row :status :absent :reason :no-statement})]))
              texts-by-row))
      (catch Throwable _
        {:status :absent :reason :search-unavailable})))))

(defn- candidate-map [candidates]
  (if (= :absent (:status candidates))
    {}
    (into {}
          (map (juxt :pattern :because))
          (mapcat #(if (vector? %) % []) (vals candidates)))))

(defn- candidate-manifest
  "The manifest's candidates, keyed by each row's row-id (item 21 slice 3):
  the in-click map is keyed by line, because the reader seat replies \"row N\",
  and a line number does not survive an edit above it. ROW-IDS maps an open
  row's line to its row-id; every searched row is an open row (check-statements
  keeps only open lines), so a line without one is refused, never written
  under its line."
  [candidates row-ids]
  (if (= :absent (:status candidates))
    candidates
    (into {}
          (map (fn [[row rows]]
                 [(or (get row-ids row)
                      (throw (ex-info "a searched row is not an open row"
                                      {:kind :candidate-row-not-open :row row})))
                  (if (vector? rows)
                        (mapv #(-> (select-keys % [:pattern :score :pool])
                                   (assoc :because-sha256 (identity/sha256 (str (:because %))))) rows)
                        rows)]))
          candidates)))

(defn- write-manifest! [dir manifest]
  (let [content (str (pr-str manifest) "\n") sha (identity/sha256 content)
        file (io/file dir (str "recruitment-" sha ".edn"))]
    (.mkdirs (.getParentFile file))
    (spit file content)
    {:status :ok :path (.getCanonicalPath file) :sha256 sha :manifest manifest}))

(defn proposal-records
  "The flexiargs the reader drafted for thin wants, as proposal records in the
  shape 象 writes for operator turns (id, title, context, if, however, then,
  because), so one search and one ladder serve both generators.

  :for is the want's row-id (item 21 slice 4), taken from the record want
  (recruitment/record sets it from the row's text), so the record and its
  file name stay the same when the row moves to another line. A drafted
  want with no :row-id is returned as {:refusal {:kind
  :proposal-row-id-absent ...}}, never written under a line number."
  [{:keys [target reader as-of]} checked-wants]
  (into []
        (keep (fn [want]
                (let [drafted (:drafted want)]
                  (when (and (:thin want) (map? drafted) (string? (:text drafted))
                             (not (:status drafted)))
                    (if-not (string? (:row-id want))
                      {:refusal {:kind :proposal-row-id-absent :target target
                                 :row (:row want) :id (:id drafted)}}
                      (let [text (:text drafted) parts (square/pattern-parts text)
                            line (fn [re] (some-> (re-find re text) second str/trim))]
                        {:for (:row-id want)
                         :by (str "war-machine/" reader)
                         :at as-of
                         :candidates
                         [{:id (:id drafted)
                           :title (line #"(?m)^@title[ \t]+(.*)$")
                           ;; the line number stays here as a locator for a
                           ;; human reader of this reading; :for names the row
                           :context (str "Drafted while recruiting for " target " acceptance row "
                                         (:row want) ": no library or proposed regularity was strong.")
                           :if (get parts "IF") :however (get parts "HOWEVER")
                           :then (get parts "THEN") :because (get parts "BECAUSE")
                           :conclusion (line #"(?mi)^!\s+conclusion:\s*(.*)$")
                           :flexiarg text}]}))))))
        checked-wants))

(defn proposal-file-name
  "The file a proposal record is kept in: named by what was drafted, for which
  row and by whom, and not by when. The name used to hash the whole record
  with its :at, so every rerun of a final phase over the same reading wrote
  another copy (103 files for 53 rows on 2026-12-03), and the search counted
  each copy as another record proposing the draft."
  [record]
  (let [candidate (first (:candidates record))]
    (str "turn-wm-"
         (subs (identity/sha256 (str/join "\n" [(:for record) (:by record)
                                                (:id candidate) (:flexiarg candidate)]))
               0 12)
         ".candidates.json")))

(def ^:private old-form-for #"^(.*)#row-\d+$")

(defn- draft-key [record]
  (let [candidate (first (:candidates record))]
    [(:by record) (:id candidate) (:flexiarg candidate)]))

(defn- existing-proposals
  "The turn-wm-*.candidates.json files already in DIR, read once per write:
  {:records [[file record] ...] :unreadable [path ...]}. A file that does
  not parse as a record with a :candidates vector is skipped for the
  comparison and named, never a reason to fail the write."
  [dir]
  (reduce (fn [acc ^java.io.File f]
            (let [record (try (json/parse-string (slurp f) true) (catch Exception _ nil))]
              (if (and (map? record) (vector? (:candidates record))
                       (map? (first (:candidates record))))
                (update acc :records conj [f record])
                (update acc :unreadable conj (.getCanonicalPath f)))))
          {:records [] :unreadable []}
          (sort-by #(.getName ^java.io.File %)
                   (filter #(let [n (.getName ^java.io.File %)]
                              (and (.isFile ^java.io.File %) (str/starts-with? n "turn-wm-")
                                   (str/ends-with? n ".candidates.json")))
                           (or (.listFiles (io/file dir)) [])))))

(defn- written-before?
  "Whether OLD is an earlier writing of RECORD's draft: the same :by, first
  candidate :id and :flexiarg, and either the same :for, or an old-form
  :for (\"<mission>#row-N\", before item 21 slice 4) naming the same
  mission. A new-form :for (a row-id) for another row is another proposal.
  Known limit: an old-form file cannot say which row of today's text it was
  for, so the same draft text proposed for a different row of that mission
  is taken as already written. It is not resolved from the line number."
  [old record]
  (and (= (draft-key old) (draft-key record))
       (or (= (:for old) (:for record))
           (when-let [[_ mission] (and (string? (:for old)) (re-matches old-form-for (:for old)))]
             (= mission (first (str/split (str (:for record)) #"#" 2)))))))

(defn- write-proposals!
  "Write each record under proposal-file-name unless it, or an earlier
  writing of the same draft (written-before?), is already in DIR; the first
  writing stands, with its :for and :at. Returns {:written [{:path :id}]
  :unreadable [path]}."
  [dir records]
  (let [{existing :records unreadable :unreadable} (existing-proposals dir)]
    {:written
     (mapv (fn [record]
             (let [file (io/file dir (proposal-file-name record))
                   earlier (some (fn [[f old]] (when (written-before? old record) f)) existing)]
               (cond
                 earlier nil
                 ;; the first writing stands, with its :at
                 (.exists file) nil
                 :else (do (.mkdirs (.getParentFile file))
                           (spit file (str (json/generate-string record {:pretty true}) "\n"))))
               {:path (.getCanonicalPath ^java.io.File (or earlier file))
                :id (get-in record [:candidates 0 :id])}))
           records)
     :unreadable unreadable}))

(defn- open-rows!
  "The open checkbox rows of TARGET's mission text. Item 21, OPTIONS-wm.md
  \"what names a want row\" option (a): every want-row site keys by
  row-id/row-id, and a row-id names a row's text, so two open rows with the
  same text share one row-id and no downstream site could tell them apart.
  Refuse the mission here, with no ordinal fallback; :lines names the
  colliding lines as locators only."
  [target checkboxes]
  (let [open (filterv #(= :open (:stated %)) checkboxes)
        by-id (group-by #(row-id/row-id target (:text %)) open)
        dup (first (filter #(> (count (val %)) 1) by-id))]
    (when dup
      (throw (ex-info "two open rows share one row-id"
                      {:kind :duplicate-want-row-text
                       :target target
                       :row-id (key dup)
                       :lines (mapv :line (val dup))})))
    open))

(defn read-recruitment!
  [{:keys [target mission-text source library-commit reader-contact reader-seat
           search-fn search-all-fn top manifest-dir proposals-dir as-of statements-raw-reply
           judgement-raw-reply statements-job-id judgement-job-id
           readings statements-raw-replies statements-job-ids searched]
    :or {reader-seat "猴-1" top 14 readings 1}}]
  (let [checkboxes (mhw/checkbox-rows target mission-text)
        open-rows (open-rows! target checkboxes)
        open-lines (set (map :line open-rows))
        prompt-1 (statements-prompt target mission-text
                                    (mapv #(select-keys % [:line :text]) open-rows))
        ;; several statements readings of the same prompt; their candidates
        ;; are pooled before the one judgement
        raw-replies (or statements-raw-replies
                        (when (some? statements-raw-reply) [statements-raw-reply]))
        job-ids (vec (or statements-job-ids (when statements-job-id [statements-job-id])))
        stages (if raw-replies
                 (vec (map-indexed #(injected %2 reader-seat (get job-ids %1)) raw-replies))
                 (mapv (fn [_] (dispatch! reader-contact reader-seat target prompt-1
                                          :want-recruitment-statements statements-contract))
                       (range (max 1 readings))))
        stage-1 (first stages)
        reads (mapv (fn [stage]
                      (let [ok? (= :validated (get-in stage [:exchange :status]))]
                        {:stage stage :ok? ok?
                         :checked (when ok?
                                    (check-statements mission-text open-lines
                                                      (get-in stage [:exchange :value])))}))
                    stages)
        statements-ok? (boolean (some :ok? reads))
        statements-checked {:kept (vec (mapcat (comp :kept :checked) reads))
                            :dropped (vec (mapcat (comp :dropped :checked) reads))}
        statements-part (merge
                         (if statements-ok?
                           statements-checked
                           {:status :absent :reason (failure-reason (:exchange stage-1))
                            :kept [] :dropped []})
                         {:readings (mapv (fn [{:keys [stage ok?]}]
                                            (cond-> {:job-id (:job-id stage)
                                                     :raw-reply-sha256
                                                     (when-let [raw (:raw-reply stage)]
                                                       (identity/sha256 raw))}
                                              (not ok?) (assoc :status :absent
                                                               :reason (failure-reason (:exchange stage)))))
                                          reads)})
        candidates (if statements-ok?
                     (search-statements search-fn search-all-fn top (:kept statements-checked))
                     {:status :absent :reason :no-statement})
        searchable? (and (not= :absent (:status candidates))
                         (some vector? (vals candidates)))
        prompt-2 (when searchable?
                   (judgement-prompt target open-rows (:kept statements-checked) candidates))
        stage-2 (when searchable?
                  (if (some? judgement-raw-reply)
                    (injected judgement-raw-reply reader-seat judgement-job-id)
                    (dispatch! reader-contact reader-seat target prompt-2
                               :want-recruitment-judgement judgement-contract)))
        judgement-ok? (= :validated (get-in stage-2 [:exchange :status]))
        judgement-part (cond
                         judgement-ok?
                         {:raw-reply (:raw-reply stage-2)
                          :raw-reply-sha256 (identity/sha256 (str (:raw-reply stage-2)))}
                         stage-2
                         {:status :absent :reason (failure-reason (:exchange stage-2))}
                         :else
                         {:status :absent :reason (or (:reason candidates) :no-candidates)})
        checked (recruitment/check {:open-rows open-lines
                                    :candidates (candidate-map candidates)}
                                   (if judgement-ok? (get-in stage-2 [:exchange :value]) {:wants []}))
        record (recruitment/record {:target target :reader reader-seat
                                    :library-commit library-commit
                                    :mission-sha256 (:sha256 source) :checked checked
                                    :row-texts (into {} (map (juxt :line :text)) open-rows)
                                    :hole-ids (into {} (map (juxt :line :id)) open-rows)})
        raw-1 (:raw-reply stage-1)
        as-of (or as-of (str (Instant/now)))
        drafts (when proposals-dir
                 (group-by #(contains? % :refusal)
                           (proposal-records {:target target :reader reader-seat
                                              :as-of as-of}
                                             (:wants record))))
        proposed (when proposals-dir
                   (write-proposals! proposals-dir (vec (get drafts false))))
        manifest {:schema :wm/want-recruitment-manifest-v1
                  :as-of as-of
                  :proposals-written (or (:written proposed) [])
                  ;; what SEARCH-FN searched, as its builder describes it
                  ;; (want-recruitment-search/searched)
                  :searched (or searched {:status :absent :reason :not-described})
                  :record record
                  :statements (merge statements-part
                                     {:raw-reply raw-1
                                      :raw-reply-sha256 (when raw-1 (identity/sha256 raw-1))})
                  :candidates (candidate-manifest
                               candidates
                               (into {} (map (juxt :line #(row-id/row-id target (:text %))))
                                     open-rows))
                  :judgement (merge judgement-part
                                    {:raw-reply (:raw-reply stage-2)
                                     :raw-reply-sha256
                                     (when-let [raw (:raw-reply stage-2)]
                                       (identity/sha256 raw))}
                                    (when judgement-ok?
                                      {:dropped (vec (concat (:dropped-wants checked)
                                                             (mapcat :dropped (:wants checked))))}))
                  :reader {:seat reader-seat
                           :job-ids (vec (keep :job-id (conj stages stage-2)))
                           :prompt-sha256s (cond-> {:statements (identity/sha256 prompt-1)}
                                             prompt-2 (assoc :judgement (identity/sha256 prompt-2)))}}]
    (write-manifest! manifest-dir
                     (cond-> manifest
                       (seq (get drafts true))
                       (assoc :proposals-refused (mapv :refusal (get drafts true)))
                       (seq (:unreadable proposed))
                       (assoc :proposals-unreadable (:unreadable proposed))))))

(defn replay [path]
  (:record (edn/read-string (slurp path))))
