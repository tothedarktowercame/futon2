(ns futon2.aif.mission-registry
  "Mission registry adapter for the WM AIF apparatus.

   AUTHORITATIVE SOURCE (2026-09-17, Joe): substrate-2 (futon1b :7073). The
   zero-arg `load-missions` reads mission entities from there — one per
   mission doc the file contract admits, written by the ingester
   `scripts/futon2/aif/mission_substrate_ingest.clj` — and refuses with a
   typed reason if the store is unreachable or empty. It never falls back to
   the filesystem. The explicit file scan survives as
   `load-missions-from-files` / the one-arg `load-missions`, for the ingester
   and the test suite.

   The interface (`load-missions` / `open-missions` /
   `can-propose? :open-mission` / the enumerator proposer) is unchanged;
   entries keep the file-scan shape (`:id :path :title :status-line
   :status-class :open-hole-count`) with substrate provenance under
   `:provenance/*` props."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.action-proposer :as ap]
            [futon2.aif.forward-model :as fm]
            [futon2.aif.load-identity :as load-identity]
            [futon2.aif.mission-hole-wants :as mission-wants]
            [futon2.aif.prose-hole-admission :as prose-hole-admission]
            [futon2.aif.substrate :as substrate]
            [futon2.aif.task-requisition :as task-requisition])
  (:import (java.io File)))

(load-identity/register! *ns* *file*)

(def default-code-root
  "The scan root the registry reads mission documents under. Public because a
   consumer deriving wants from those documents needs the same root to compute
   a repo-relative locator path. FUTON_WM_CODE_ROOT gives an isolated serving
   process an explicit task-document universe; omission preserves the canonical
   user-home/code authority."
  (or (some-> (System/getenv "FUTON_WM_CODE_ROOT") str/trim not-empty)
      (str (System/getProperty "user.home") "/code")))

(def ^:private mission-path-pattern
  #".*/holes/(?:missions/)?(M-[^/]+)\.md$")

(def ^:private ticket-path-pattern
  #".*/holes/tickets/(T-[^/]+)\.md$")

(def ^:private excursion-path-pattern
  #".*/holes/(?:excursions/)?(E-[^/]+)\.md$")

(defn task-document-kind
  "Return the canonical census kind for PATH, or nil.

  This is the shared structural contract for change triggers and the file
  census. Checkout authority and duplicate fences remain the loaders' job."
  [path]
  (let [path (str "/" (str/replace (str path) #"^/+" ""))]
    (when (= 1 (count (re-seq #"/holes/" path)))
      (cond
        (re-matches mission-path-pattern path) :mission
        (re-matches excursion-path-pattern path) :excursion
        (re-matches ticket-path-pattern path) :ticket
        :else nil))))

(def ^:private status-line-pattern
  #"(?i)^\s*(?:[-*]\s*)?(?:#+\s*)?(?:\*\*)?Status:?(?:\*\*)?\s*:?\s*(.+)$")

(def ^:private gate-line-pattern
  #"(?i)^\s*(?:[-*]\s*)?(?:#+\s*)?(?:\*\*)?Gate\b(?::(?:\*\*)?|\*\*:)\s*(.+)$")

(def ^:private operator-gate-pattern
  "The operator-keyword test an explicit Gate line must pass to gate the
   doc on the operator. Kept beside `gate-line-pattern` so missions and
   tickets share ONE rule (TICKET-GATE-1): status prose records work
   state, not permission -- only an explicit Gate line mentioning one of
   these words can remove a doc from selection."
  #"(?i)\b(?:await|pending|acceptance|decision|ratification|operator|Joe)\b")

(defn operator-gate-lines
  "The doc's explicit Gate lines that gate work on the operator: lines
   matching `gate-line-pattern` (a leading `Gate:` in any of its prose
   spellings) whose text passes `operator-gate-pattern`. Prose mentioning
   Joe elsewhere does not appear here and never gates. Shared by mission
   and ticket loading."
  [lines]
  (->> (or lines [])
       (keep (fn [line]
               (when-let [[_ gate] (re-matches gate-line-pattern line)]
                 (when (re-find operator-gate-pattern gate)
                   (str/trim line)))))
       distinct
       vec))

(def ^:private unchecked-task-pattern
  #"^\s*[-*]\s+\[\s\]\s+\S.*$")

(def ^:private explicit-work-marker-pattern
  #"(?i)(?:^|[\s`(*_:-])(?:TODO|FIXME|XXX|TBD)(?:$|[\s`),.:;_-])|(?:\b(?:open\s+)?(?:hole|sorry)\s*:)|\bsorry/[-A-Za-z0-9_.]+")

(def ^:private pending-lifecycle-pattern
  #"(?i)\b(?:HEAD|IDENTIFY|MAP|DERIVE|ARGUE|VERIFY|INSTANTIATE)\b[^.\n;|]*\b(?:pending|next|open|blocked|active|in[ -]progress|remaining|not yet|needed)\b|\b(?:pending|next|open|blocked|active|in[ -]progress|remaining|not yet|needed)\b[^.\n;|]*\b(?:HEAD|IDENTIFY|MAP|DERIVE|ARGUE|VERIFY|INSTANTIATE)\b")

(def ^:private open-section-heading-pattern
  #"(?i)^\s*#{2,6}\s+(?:open questions?|open tasks?|remaining work|remaining tasks?|pending work|next steps)\b.*$")

(def ^:private acceptance-heading-pattern
  #"(?i)^\s*#{1,6}\s+.*(?:acceptance|walk[- ]?through).*$")

(def ^:private terminal-standing-label-pattern
  #"(?i)\b(?:final\s+)?(?:lifecycle\s+(?:status|stamp)|final\s+status)\b")

(def ^:private terminal-standing-state-pattern
  #"(?i)\b(?:complete|completed|closed|done|discharged)\b")

(def ^:private list-item-pattern
  #"^\s*(?:[-*+]\s+|\d+[.)]\s+)\S.*$")

(defn- mission-id-from-path
  [path]
  (second (re-matches mission-path-pattern path)))

(defn- sandbox-path?
  [path]
  (str/includes? path "/.state/"))

(def ^:private non-primary-path-patterns
  "Patterns that identify non-primary checkout paths — git worktrees,
   directory copies, and other sources of duplicate mission-doc hits.

   Each entry is [pattern source-name]. These exclusions supplement the
   structural .git directory/file check at repository enumeration. They retain
   cross-repo exclusions and known directory-copy exclusions that .git alone
   cannot distinguish. Plain directories without .git are excluded by repository
   enumeration. Dedupe resolves any remaining duplicate IDs among admitted repos;
   it does not establish checkout authority.

   The patterns are deliberately structural (not per-directory-name):
     - /.worktrees/    — the standard git worktree location
     - -health-main    — futon5's health-check worktree
     - -index-check    — futon3c's index-check directory copy

   Adding a new drift source = adding a pattern here with its source name.
   The census script (scripts/mission_scan_census.bb) reports which patterns fire
   so future drift has a one-line explanation."
  [[#"/\.worktrees/" "git-worktree"]
   [#"-health-main/" "health-main-worktree"]
   [#"-index-check/" "index-check-copy"]])

(defn- non-primary-path?
  "True when PATH matches a known worktree, directory-copy, or cross-repo
   exclusion. Repository enumeration separately excludes .git-file worktrees."
  [path]
  (some (fn [[pattern _]] (re-find pattern path)) non-primary-path-patterns))

(defn- derived-mission-id?
  [mission-id]
  (str/includes? (or mission-id "") "."))

(defn- mission-title-from-lines
  [mission-id lines]
  (or (some (fn [line]
              (when-let [[_ title] (re-matches #"^#\s+(.+)$" line)]
                title))
            lines)
      mission-id))

(defn- sha256-text [text]
  (let [digest (.digest (java.security.MessageDigest/getInstance "SHA-256")
                        (.getBytes (str text) "UTF-8"))]
    (apply str (map #(format "%02x" %) digest))))

(def mission-classifier-version
  "Explicit version of the mission status/gate classification rules. Change
   this value whenever those rules change; its digest is retained with every
   derived mission record so unchanged source files are reclassified."
  "mission-classifier-v4-explicit-gate-label")

(def mission-classifier-sha256
  (sha256-text mission-classifier-version))

(defn- classify-status
  "Classify a mission from its Status line. Terminal / draft / inactive states are
   recognised ONLY from the LEADING state token (the mission's overall state, after
   stripping markdown emphasis). Mission statuses describe per-phase progress, so a
   mid-line keyword — \"HEAD complete; IDENTIFY drafted\", \"… 4 done\", \"MAP completed\",
   \"PARTIAL (Phases 2-4 deferred)\", \"revised-draft landed\" — must NOT terminally
   classify a still-live mission; the leading token wins. Bias is toward :unknown
   (kept live) when the lead is unrecognised — a work queue should not silently hide
   work."
  [status-line]
  (let [upper (str/upper-case (or status-line ""))
        lead  (-> upper (str/replace #"^[\s>*#`_~-]+" "") str/trim)
        head  (or (re-find #"[A-Z][A-Z-]*" lead) "")
        ;; A lifecycle qualifier immediately attached to an otherwise-live lead
        ;; is part of the overall state, not incidental phase prose.  In
        ;; particular, `OPEN — parked` must not become runnable merely because
        ;; OPEN is the first token.  Keep this deliberately narrower than a
        ;; search of the whole line: `PARTIAL (Phases 2-4 deferred)` remains live.
        held-qualifier (some-> (re-find
                                #"^(?:OPEN|ACTIVE|PARTIAL|IDENTIFY|HEAD|INSTANTIATE|MAP|DERIVE|ARGUE|VERIFY)\s*(?:[-—–:/]|\()\s*(PARKED|FROZEN|DEFERRED)\b"
                                lead)
                               second)
        prefix? (fn [coll] (some #(str/starts-with? head %) coll))]
    (cond
      (str/includes? upper "SPECIFIED, NOT YET IMPLEMENTED")            :draft
      (= "DRAFT" head)                                                  :draft
      ;; Finding-2 (E-live-loop-3): prefix match catches compound forms
      ;; like SUPERSEDED-AS-MISSION that the old exact-match missed.
      held-qualifier                                                   :inactive
      (prefix? #{"ARCHIVED" "PARKED" "SUPERSEDED" "ABANDONED" "DEFERRED"
                 "FROZEN"})                                           :inactive
      (prefix? #{"COMPLETE" "COMPLETED" "CLOSED" "DONE" "DISCHARGED"
                 "ANSWERED" "DISSOLVED"})                                :complete
      (= "ACTIVE" head)                                                 :active
      (= "OPEN" head)                                                   :open
      (= "PARTIAL" head)                                                :partial
      (= "IDENTIFY" head)                                               :identify
      (= "HEAD" head)                                                   :open
      ;; a leading lifecycle-phase token = work in flight = live
      (#{"INSTANTIATE" "MAP" "DERIVE" "ARGUE" "VERIFY"} head)           :active
      :else                                                            :unknown)))

(defn- heading-level
  [line]
  (some-> (re-find #"^\s*(#{1,6})\s+" line) second count))

(defn- open-section-items
  "The list items under an open-work heading, retained rather than summed.
   Same traversal as the count it replaces."
  [lines]
  (loop [remaining (map-indexed (fn [i l] [(inc i) l]) lines)
         active-level nil
         acc []]
    (if-let [[n line] (first remaining)]
      (let [level (heading-level line)
            next-active-level (cond
                                (re-find open-section-heading-pattern line) level
                                (and active-level level (<= level active-level)) nil
                                :else active-level)
            count-line? (and next-active-level
                             (not (re-find open-section-heading-pattern line))
                             (re-find list-item-pattern line))]
        (recur (rest remaining)
               next-active-level
               (cond-> acc
                 count-line? (conj {:kind :open-section-item :line n
                                    :text (str/trim line)}))))
      acc)))

(defn- hole-identity
  "Stable identity for a retained hole: the mission id with a SHA-256 prefix of
   the whitespace-normalised item text, so a hole keeps its identity when the
   surrounding document is edited and its line number moves."
  [mission-id text]
  (let [norm (str/replace (str/trim text) #"\s+" " ")
        md (java.security.MessageDigest/getInstance "SHA-256")
        bs (.digest md (.getBytes (str mission-id "\u0000" norm) "UTF-8"))]
    (str mission-id "#" (apply str (map #(format "%02x" %) (take 6 bs))))))

(defn open-holes
  "The remaining-work items a mission document states, RETAINED rather than
   summed away.

   These are the same matches `open-hole-count` has always made -- unchecked
   tasks, explicit work markers, pending lifecycle lines, and list items under
   an open-work heading. Until 2026-09-20 only their total survived, so 441
   stated pieces of remaining work across 86 live missions were recomputed on
   every run and discarded (Joe: \"a huge embarrassment ... exactly a facade\").
   They are the missions' own statements of what they want done, and C needs
   wants; a count cannot project into an outcome domain and an item can.

   One item per (pattern, line) match, exactly as the count was formed -- a line
   matching two kinds yields two items -- so `(count (open-holes ...))` equals
   the count this replaced, for every mission. Terminal/draft/inactive states
   have none."
  [mission-id status-class lines]
  (if (contains? #{:complete :inactive :draft} status-class)
    []
    (let [numbered (map-indexed (fn [i l] [(inc i) l]) lines)
          matching (fn [kind pat]
                     (for [[n l] numbered :when (re-find pat l)]
                       {:kind kind :line n :text (str/trim l)}))]
      (mapv (fn [h] (assoc h :id (hole-identity mission-id (:text h))))
            (concat (matching :unchecked-task unchecked-task-pattern)
                    (matching :work-marker explicit-work-marker-pattern)
                    (matching :pending-lifecycle pending-lifecycle-pattern)
                    (open-section-items lines))))))

(defn- open-hole-count
  "Count of the retained items. Derived from `open-holes` so the count and the
   items it summarises cannot disagree."
  [mission-id status-class lines]
  (count (open-holes mission-id status-class lines)))

(defn- code-root-for-mission-path
  "The scan root above REPO for an admitted …/REPO/holes/[missions/]M-*.md."
  [path]
  (loop [f (.getParentFile (io/file path))]
    (cond
      (nil? f) nil
      (= "holes" (.getName f)) (some-> f .getParentFile .getParent)
      :else (recur (.getParentFile f)))))

(defn- acceptance-checkboxes
  "Checkbox lines under a recognised acceptance heading. This is evidence that
  an empty existing want read is terminal, rather than a document still waiting
  for a machine reading to discover its closure form."
  [lines]
  (loop [remaining (map-indexed (fn [i l] [(inc i) l]) lines)
         active-level nil
         out []]
    (if-let [[line-no line] (first remaining)]
      (let [level (heading-level line)
            active-level (cond
                           (re-find acceptance-heading-pattern line) level
                           (and active-level level (<= level active-level)) nil
                           :else active-level)]
        (recur (rest remaining) active-level
               (cond-> out
                 (and active-level (re-find #"^[-*]\s+\[[ xX]\]\s+\S" line))
                 (conj {:line line-no :checked? (boolean (re-find #"^[-*]\s+\[[xX]\]" line))
                        :text (str/trim line)}))))
      out)))

(defn- source-contract-census
  "Classify one already-read mission without another filesystem read.

  The existing source reader decides whether work wants exist. An empty read is
  conclusive only when the document supplies an explicit acceptance checkbox
  surface and every item on it is checked; otherwise it remains :unknown so a
  later reading can discover a closure form rather than being hidden."
  [path text entry lines]
  (let [code-root (code-root-for-mission-path path)
        source (when code-root
                 (mission-wants/mission-source code-root (assoc entry :text text)))
        boxes (acceptance-checkboxes lines)
        checked (filterv :checked? boxes)
        unchecked (filterv (complement :checked?) boxes)]
    (cond
      (seq (:want source))
      {:status :admitted :want-count (count (:want source))
       :waiting-count (count (:unlocated source))}

      (and (seq boxes) (empty? unchecked))
      {:status :empty :want-count 0 :waiting-count 0
       :reason :open-mission-without-wants
       :evidence {:acceptance-checkboxes (count boxes)
                  :checked-checkboxes (count checked)}}

      :else
      {:status :unknown :want-count 0
       :waiting-count (count (:unlocated source))
       :reason :source-contract-not-conclusive})))

(defn- mission-doc->entry
  [path]
  (let [text (slurp path)
        lines (str/split-lines text)
        mission-id (mission-id-from-path path)
        status-line (some (fn [line]
                            (when-let [[_ status] (re-matches status-line-pattern line)]
                              status))
                          (take 20 lines))
        ;; Status prose records work state, not permission.  Only an explicit
        ;; Gate line can remove a mission from selection (operator-gate-lines
        ;; is the shared rule; tickets honour it too since TICKET-GATE-1).
        gate-lines (operator-gate-lines lines)
        operator-gated? (boolean (seq gate-lines))
        status-class (if operator-gated?
                       :operator-gated
                       (classify-status status-line))
        entry {:id mission-id
               :path path
               :title (mission-title-from-lines mission-id lines)
               :status-line status-line
               :status-class status-class
               :operator-gated? operator-gated?
               :operator-gate-lines gate-lines
               :requisition (task-requisition/read-state text)
               :requisition-record? (task-requisition/requisition-record? {:text text})
               :source {:path path :sha256 (sha256-text text)}
               :open-holes (open-holes mission-id status-class lines)
               :open-hole-count (open-hole-count mission-id status-class lines)}
        contract (source-contract-census path text entry lines)]
    (cond-> (assoc entry :mission/work-contract contract)
      (and (= :empty (:status contract))
           (not (contains? #{:complete :inactive :draft :operator-gated} status-class)))
      (assoc :mission/unselectable-reason :open-mission-without-wants))))

(defn mission-standing-observation
  "Read one mission task's pinned source and report contradictory current
   standing without deciding which declaration supersedes the other.

   A conflict requires both an explicit terminal lifecycle declaration and an
   unchecked item under an acceptance/walk-through heading.  Incidental uses
   of words such as 'complete' and historical unchecked lists elsewhere do not
   establish either side.  Exact lines and the caller's source authority are
   retained for admission and replay evidence."
  [{:keys [kind source]}]
  (if (not= :mission kind)
    {:status :not-applicable}
    (try
      (let [{:keys [path sha256]} source
            text (slurp path)
            actual-sha (sha256-text text)
            lines (vec (str/split-lines text))]
        (if (not= sha256 actual-sha)
          {:status :unknown :reason :mission-standing-source-mismatch
           :source source :actual-sha256 actual-sha}
          (let [terminal (->> lines
                              (keep-indexed
                               (fn [i line]
                                 (when (and (re-find terminal-standing-label-pattern line)
                                            (re-find terminal-standing-state-pattern line))
                                   {:kind :terminal-lifecycle-declaration
                                    :line (inc i) :text line})))
                              vec)
                unchecked
                (loop [i 0 active-heading nil acc []]
                  (if-let [line (get lines i)]
                    (let [level (heading-level line)
                          heading? (boolean (re-find acceptance-heading-pattern line))
                          active (cond
                                   heading? {:line (inc i) :text line :level level}
                                   (and active-heading level
                                        (<= level (:level active-heading))) nil
                                   :else active-heading)]
                      (recur (inc i) active
                             (cond-> acc
                               (and active (re-find unchecked-task-pattern line))
                               (conj {:kind :unchecked-acceptance
                                      :line (inc i) :text line
                                      :heading (dissoc active :level)}))))
                    acc))
                declarations (vec (concat terminal unchecked))]
            {:status (if (and (seq terminal) (seq unchecked)) :conflict :consistent)
             :source source :declarations declarations
             :terminal-declarations terminal
             :open-acceptance-declarations unchecked})))
      (catch Throwable t
        {:status :unknown :reason :mission-standing-source-unavailable
         :source source :error-class (.getName (class t))
         :error-message (.getMessage t)}))))

(defn- dedupe-by-id
  "Keep the first entry per mission id after path-length/alphabetic sorting.
   This resolves remaining duplicates among admitted primary checkouts;
   the sort itself does not establish checkout authority."
  [entries]
  (let [seen (atom #{})]
    (remove (fn [e]
              (if (contains? @seen (:id e))
                true
                (do (swap! seen conj (:id e))
                    false)))
            entries)))

;; ---------- mission record writes (futon3c watcher lane calls these) ----------
;; Single source for the machine's mission-entity record. The watcher's
;; scope lane (futon3c.watcher.multi/reingest-mission-scopes!) refreshes the
;; record after its scope reingest by calling `upsert-mission-record!`;
;; scripts/futon2/aif/mission_substrate_ingest.clj uses the same builders
;; for whole-corpus backfill.

(defn- sha256-file ^String [path]
  (let [digest (java.security.MessageDigest/getInstance "SHA-256")]
    (with-open [in (io/input-stream path)]
      (let [buf (make-array Byte/TYPE 8192)]
        (loop []
          (let [n (.read in buf)]
            (when (pos? n)
              (.update digest buf 0 n)
              (recur))))))
    (apply str (map #(format "%02x" %) (.digest digest)))))

(defn- repo-of
  "Source repo for an absolute mission-doc path: the path segment immediately
   under the scan root CODE-ROOT."
  [code-root path]
  (let [rel (str/replace-first (str path) (str code-root "/") "")]
    (first (str/split rel #"/"))))

(defn mission-record-props
  "The props the mission-record writer OWNS for one file-scan ENTRY. Status is
   carried un-reclassified: :mission/status-line is the raw line and
   :mission/status-class the registry classification as a string (unparseable
   stays \"unknown\", never silently defaulted live). Nil-valued keys are
   dropped: XTDB will not store them (learned 2026-09-17, e-f1b19720)."
  [code-root entry]
  (into {}
        (remove (comp nil? val))
        {:scope/role "mission"
         :mission/relation "relates-to"
         :mission/title (:title entry)
         :mission/status-line (:status-line entry)
         :mission/status-class (some-> (:status-class entry) name)
         :mission/operator-gated? (when (:operator-gated? entry) true)
         :mission/operator-gate-lines (when (seq (:operator-gate-lines entry))
                                        (vec (:operator-gate-lines entry)))
         :mission/requisition (:requisition entry)
         :mission/open-hole-count (some-> (:open-hole-count entry) long)
         ;; The items the count summarises. Until 2026-09-20 only the total was
         ;; stored, so every mission's stated remaining work was recomputed and
         ;; discarded on each scan; a count cannot project into an outcome
         ;; domain and an item can. Omitted when empty (XTDB drops nil).
         :mission/open-holes (when (seq (:open-holes entry)) (vec (:open-holes entry)))
         :mission/work-contract (:mission/work-contract entry)
         :mission/unselectable-reason (:mission/unselectable-reason entry)
         :mission/classifier-sha256 mission-classifier-sha256
         :provenance/repo (repo-of code-root (:path entry))
         :provenance/path (:path entry)
         :provenance/sha256 (get-in entry [:source :sha256])}))

(def mission-record-owned-keys
  "Every key `mission-record-props` can emit. The upsert retracts these from the
   existing props before merging, so a key the current rules do not emit for a
   file is removed rather than inherited from an older classification."
  [:scope/role :mission/relation :mission/title :mission/status-line :mission/status-class
   :mission/operator-gated? :mission/operator-gate-lines :mission/requisition
   :mission/open-hole-count :mission/open-holes :mission/work-contract
   :mission/unselectable-reason :mission/classifier-sha256
   :provenance/repo :provenance/path :provenance/sha256])

(defn- record-parse-props [props]
  (cond
    (map? props) props
    (string? props) (try (edn/read-string props) (catch Throwable _ {}))
    :else {}))

(defn mission-entity-index
  "All substrate-2 mission entities indexed by :entity/external-id (one
   bounded query; callers reuse it across a corpus run instead of N+1)."
  []
  (->> (substrate/entities-by-type "mission" {:limit 1000})
       (filter :entity/external-id)
       (map (fn [e] [(:entity/external-id e) e]))
       (into {})))

(defonce ^:private substrate-writer substrate/put-doc!)

(defn- checked-mission-writer []
  ;; Check the exact function we will invoke. Tests with an in-memory
  ;; substrate replace put-doc! itself, not the live client's transport.
  (let [writer substrate/put-doc!]
    (when (and (= "true" (System/getProperty "futon2.test-run"))
               (identical? writer substrate-writer))
      (throw (ex-info "Live mission registry writes are disabled in tests"
                      {:kind :live-registry-in-test})))
    writer))

(defn upsert-mission-record!
  "Refresh ONE mission entity in substrate-2 from its doc file (the watcher
   lane's per-land call; also usable standalone). Idempotent: foreign props
   already on the entity are preserved and an unchanged record is a no-op.
   Returns {:id .. :status :created|:updated|:unchanged}. The file scan must
   admit PATH — a path the contract rejects is an :error, not a silent skip.

   `:existing` is the entity this record belongs to. OMIT the key and it is
   looked up here (one bounded query); pass it — including as nil — and that
   answer is taken as given, which is what a corpus run does with a single
   shared `mission-entity-index`. Omitting it used to mean `nil`, and that
   silently cost all three of the guarantees above: with no existing entity
   to merge against, foreign props were replaced rather than preserved,
   `:unchanged` was unreachable so every land wrote, and `:entity/source` was
   overwritten on each pass. The watcher lane calls with `{:path path}`, so
   it got exactly that."
  ([] (upsert-mission-record! {:path nil}))
  ([{:keys [code-root path] :as opts}]
   (let [code-root (or code-root default-code-root)]
     (if-not (and path (re-matches mission-path-pattern (str path)))
       {:status :error :reason :path-not-admitted :path path}
       (let [entry (mission-doc->entry (str path))
             id (:id entry)
             existing (if (contains? opts :existing)
                        (:existing opts)
                        (do (checked-mission-writer)
                            (get (mission-entity-index) id)))
             props (record-parse-props (:entity/props existing))
             ;; The builder drops nil-valued keys (XTDB will not store them), so
             ;; a merge over the existing props would keep a stale derived value
             ;; the current rules no longer emit: 15 missions kept
             ;; :mission/operator-gated? true from the pre-a1419060a parser
             ;; through a refresh that reported them reclassified (2026-11-01).
             ;; Retract every writer-owned key first; foreign props stay.
             merged (into {} (remove (comp nil? val))
                          (merge (apply dissoc props mission-record-owned-keys)
                                 (mission-record-props code-root entry)))]
         (if (and existing (= props merged))
           {:id id :status :unchanged}
           (do ((checked-mission-writer)
                (cond-> {:entity/name (str "mission|" id)
                         :entity/type :mission
                         :entity/external-id id
                         :entity/props merged}
                  (:entity/id existing) (assoc :entity/id (:entity/id existing))
                  ;; ALWAYS send the source. futon1b's write-entity! builds a
                  ;; fresh document from the payload and puts it, so a field
                  ;; left out is erased rather than preserved — omitting an
                  ;; existing foreign source (e.g. "hinge-log-bridge") drops
                  ;; it on the first refresh.
                  true (assoc :entity/source
                              (or (:entity/source existing) "mission-doc-ingest"))))
               {:id id :status (if existing :updated :created)})))))))

(defn- primary-checkout?
  "A repository is a primary checkout exactly when its .git is a directory."
  [repo]
  (.isDirectory (io/file repo ".git")))

(defn- mission-scan-repo?
  "Admit only primary checkouts. The measured no-.git directories contribute
   no unique missions; exclude them alongside .git-file worktrees before
   enumerating documents, without a subprocess or recursive walk."
  [repo]
  (primary-checkout? repo))

(defn load-missions-from-repos
  "Shared file reader for explicit primary repo roots. Uses the registry's
   path fences, status/gate grammar and ID dedupe; never reads substrate."
  [repos]
  (let [;; The contract admits M-*.md directly in holes/ or holes/missions/.
         ;; Enumerate exactly those two directories in each primary checkout.
         ;; Walking all of ~/code traversed build trees, worktrees and node_modules before filtering
         ;; them out, turning a single construction lookup into minutes of IO.
         mission-files (->> repos
                            (map io/file)
                            (filter #(.isDirectory ^File %))
                            (filter mission-scan-repo?)
                            (mapcat #(vector (io/file % "holes")
                                             (io/file % "holes" "missions")))
                            (filter #(.isDirectory ^File %))
                            (mapcat #(or (.listFiles ^File %)
                                         (make-array File 0))))
         missions (->> mission-files
                       (filter #(.isFile %))
                       (map #(.getAbsolutePath %))
                       (filter #(= :mission (task-document-kind %)))
                       (remove sandbox-path?)
                       ;; Keep cross-repo and known-copy exclusions alongside
                       ;; the structural repository filter above.
                       (remove non-primary-path?)
                       ;; Resolve duplicate IDs among admitted checkouts
                       ;; by path length, then alphabetically. This
                       ;; heuristic is not evidence of checkout authority.
                       (sort-by (juxt count identity))
                       (map mission-doc->entry)
                       (remove #(derived-mission-id? (:id %)))
                       (dedupe-by-id)
                       vec)]
    {:missions missions}))

(defn load-missions-from-files
  "Read mission files from primary checkouts under code-root through the
   shared explicit-repo reader. Zero-arg load-missions still uses substrate."
  [code-root]
  (load-missions-from-repos
   (or (.listFiles (io/file code-root)) (make-array File 0))))

(defn- parse-entity-props
  "The entities read route returns :entity/props as an EDN string; normalize
   to a map (nil → {})."
  [props]
  (cond
    (map? props) props
    (string? props) (try (edn/read-string props) (catch Throwable _ {}))
    :else {}))

(defn- substrate-entity->entry
  "Map one substrate-2 mission entity to the file-scan entry shape
   (`:id :path :title :status-line :status-class :open-hole-count`).
   A mission entity with no recorded status class reads as `:unknown` — the
   same honest-unparseable bias `classify-status` gives a file whose Status
   line it cannot read; it is NOT silently defaulted to a live class."
  [entity]
  (let [props (parse-entity-props (:entity/props entity))
        path (:provenance/path props)
        sha256 (:provenance/sha256 props)]
    {:id (:entity/external-id entity)
     :path (:provenance/path props)
     :title (or (:mission/title props) (:entity/name entity) (:entity/external-id entity))
     :status-line (:mission/status-line props)
     :status-class (if-some [sc (:mission/status-class props)]
                     (keyword sc)
                     :unknown)
     :operator-gated? (true? (:mission/operator-gated? props))
     :operator-gate-lines (vec (or (:mission/operator-gate-lines props) []))
     :requisition (or (:mission/requisition props) {:absent :not-ingested})
     :source {:path path :sha256 sha256}
     :mission/work-contract (:mission/work-contract props)
     :mission/unselectable-reason
     (or (:mission/unselectable-reason props)
         (when-not (and (string? path) (seq path)
                        (string? sha256) (seq sha256))
           :pathless-foreign-entity))
     :open-hole-count (long (or (:mission/open-hole-count props) 0))
     :open-holes (vec (or (:mission/open-holes props) []))
     ;; A stored count with no stored items means this entity predates hole
     ;; retention: the mission HAS that many stated wants and substrate cannot
     ;; name them until re-ingest. Typed so the gap is legible instead of
     ;; reading as "no holes" -- that silence is the facade being fixed.
     :open-holes-status (cond
                          (seq (:mission/open-holes props)) :retained
                          (pos? (long (or (:mission/open-hole-count props) 0))) :not-ingested
                          :else :none)}))

(defn load-missions-from-substrate
  "Read the mission registry from substrate-2 (futon1b, :7073) and return the
   same `{:missions [...]}` shape the file scan produced. NO FALLBACK: an
   unreachable store or an empty registry is a typed refusal
   (`:kind :substrate-unreachable` / `:kind :substrate-mission-registry-empty`)
   that the caller must surface — this namespace never quietly re-scans files
   instead (Joe 2026-09-17: substrate-2 holds all the missions and the machine
   points at it, not at a second source it doesn't announce)."
  ([] (load-missions-from-substrate {}))
  ([opts]
   (let [entities (try
                    (substrate/entities-by-type "mission" (assoc opts :limit 1000))
                    (catch Throwable t
                      (throw (ex-info "substrate-2 mission registry unreachable"
                                      {:kind :substrate-unreachable}
                                      t))))
         entries (->> (or entities [])
                      (filter #(str/starts-with? (str (:entity/external-id %)) "M-"))
                      (map substrate-entity->entry)
                      (remove #(derived-mission-id? (:id %)))
                      vec)]
     (when (empty? entries)
       (throw (ex-info "substrate-2 mission registry returned no missions"
                       {:kind :substrate-mission-registry-empty})))
     {:missions entries})))

(defn load-missions
  "Load the mission registry the machine points at: substrate-2
   (`load-missions-from-substrate`). Zero-arg is the machine's read and NEVER
   falls back to the filesystem. The one-arg form is the EXPLICIT file scan
   (same as `load-missions-from-files`) — kept for the ingester and the test
   suite, never as an automatic fallback."
  ([] (load-missions-from-substrate))
  ([code-root] (load-missions-from-files code-root)))

(defn- refresh-mission-substrate-pass
  [code-root scan-fn index-fn upsert-fn]
  (let [entries (:missions (scan-fn code-root))
        before (index-fn)
        reclassified-ids (->> entries
                              (keep (fn [entry]
                                      (let [props (some-> (get before (:id entry))
                                                          :entity/props parse-entity-props)]
                                        (when (and props
                                                   (not= mission-classifier-sha256
                                                         (:mission/classifier-sha256 props)))
                                          (:id entry)))))
                              set)
        results (mapv (fn [entry]
                        (upsert-fn {:code-root code-root :path (:path entry)
                                    :existing (get before (:id entry))}))
                      entries)
        errors (filterv #(= :error (:status %)) results)
        after (index-fn)
        stale (->> entries
                   (keep (fn [entry]
                           (let [actual-props (some-> (get after (:id entry))
                                                      :entity/props parse-entity-props)
                                 actual-sha (:provenance/sha256 actual-props)
                                 expected-sha (sha256-file (:path entry))
                                 actual-classifier (:mission/classifier-sha256 actual-props)]
                             (when-not (and (= expected-sha actual-sha)
                                            (= mission-classifier-sha256 actual-classifier))
                               {:id (:id entry)
                                :expected {:sha256 expected-sha
                                           :classifier-sha256 mission-classifier-sha256}
                                :actual {:sha256 actual-sha
                                         :classifier-sha256 actual-classifier}}))))
                   vec)]
    {:entries entries :reclassified-ids reclassified-ids :results results
     :errors errors :stale stale}))

(defn refresh-mission-substrate!
  "Refresh the mission records from the canonical primary checkouts and prove
   that the substrate now carries every scanned file revision.  This is the
   outer-loop boundary used before a new WM decision: a healthy but stale
   substrate is not fresh evidence."
  ([] (refresh-mission-substrate! {}))
  ([{:keys [code-root scan-fn index-fn upsert-fn]
     :or {code-root default-code-root
          scan-fn load-missions-from-files
          index-fn mission-entity-index
          upsert-fn upsert-mission-record!}}]
   ;; An unavailable index must not hide an unguarded default refresh in tests.
   (when (and (identical? upsert-fn upsert-mission-record!)
              (identical? index-fn mission-entity-index))
     (checked-mission-writer))
   (let [first-pass (refresh-mission-substrate-pass code-root scan-fn index-fn upsert-fn)
         retry? (and (seq (:stale first-pass)) (empty? (:errors first-pass)))
         final-pass (if retry?
                      (refresh-mission-substrate-pass code-root scan-fn index-fn upsert-fn)
                      first-pass)
         {:keys [entries errors stale]} final-pass
         ;; One status per scanned mission: a write made by the first pass
         ;; (:created/:updated) is not undone by the retry reading it back as
         ;; :unchanged, and no mission is counted twice (review of a0e3de410).
         results (if retry?
                   (let [first-by-id (into {} (map (juxt :id identity)) (:results first-pass))]
                     (mapv (fn [r]
                             (let [earlier (get first-by-id (:id r))]
                               (if (and (= :unchanged (:status r))
                                        (#{:created :updated} (:status earlier)))
                                 earlier
                                 r)))
                           (:results final-pass)))
                   (:results final-pass))
         reclassified-ids (if retry?
                            (into (:reclassified-ids first-pass)
                                  (:reclassified-ids final-pass))
                            (:reclassified-ids final-pass))]
     (when (or (empty? entries) (seq errors) (seq stale))
       (throw (ex-info "Mission substrate freshness could not be established"
                       {:kind :mission-substrate-freshness-unestablished
                        :scanned (count entries) :errors errors :stale stale})))
     {:schema :wm/mission-substrate-freshness-v1
      :status :established
      :scanned (count entries)
      :retried-stale (if retry? (count (:stale first-pass)) 0)
      :created (count (filter #(= :created (:status %)) results))
      :updated (count (filter #(= :updated (:status %)) results))
      :reclassified (count (filter #(and (contains? reclassified-ids (:id %))
                                         (contains? #{:updated :unchanged} (:status %)))
                                   results))
      :unchanged (count (filter #(= :unchanged (:status %)) results))})))

(def ^:private missions-cache (atom nil))

(def missions-cache-ttl-ms
  "TTL for the load-missions snapshot. Since 2026-09-17 the zero-arg load is a
   bounded substrate-2 query (cheap), so the TTL exists only to coalesce the
   per-action hot path (the WM guardrail selector calls `mission-status` once
   per ranked :open-mission — dozens per selection). It is deliberately short
   so a stale store is re-read within one selection cycle rather than hidden."
  5000)

(defn load-missions-cached
  "Memoized `load-missions` (TTL = `missions-cache-ttl-ms`). Within one WM
   selection the per-action calls hit the cache after the first scan; across
   cycles the TTL refreshes. Use this on hot per-action paths, not `load-missions`."
  ([] (load-missions-cached nil))
  ([code-root]
   (let [now (System/currentTimeMillis)
         c   @missions-cache]
     (if (and c (= code-root (:code-root c)) (< (- now (:at c)) missions-cache-ttl-ms))
       (:doc c)
       ;; nil code-root => zero-arg load-missions (preserves any rebinding of the
       ;; zero-arity var, e.g. test redefs pointing at a tmpdir).
       (let [doc (if code-root (load-missions code-root) (load-missions))]
         ;; WM-MISSION-READ-CACHE-I: stamped when the read RETURNS. Stamped
         ;; with `now` (before the read) an entry was already as old as the
         ;; read took, so a read slower than the TTL never hit
         (reset! missions-cache {:at (System/currentTimeMillis) :code-root code-root :doc doc})
         doc)))))

(defn- addressable-live-mission?
  "True before applying a typed source-contract exclusion."
  [mission]
  (and (string? (:path mission))
       (seq (:path mission))
       (string? (get-in mission [:source :sha256]))
       (seq (get-in mission [:source :sha256]))
       (not (:operator-gated? mission))
       (not (contains? #{:complete :inactive :draft :operator-gated}
                       (:status-class mission)))))

(defn live-mission?
  "True when a loaded mission entry is admitted to the canonical open census."
  [mission]
  (and (addressable-live-mission? mission)
       (nil? (:mission/unselectable-reason mission))))

(defn open-mission-census
  "The single admitted open population and its retained typed exclusions.

   Both Q1/openTasks and selection consume `open-missions`, which projects
   `:open` from this census. Exclusions remain inspectable instead of silently
   disappearing from the registry."
  ([loaded]
   (let [ledger (prose-hole-admission/read-admission-ledger)]
     (when-not (= :read (:status ledger))
       (throw (ex-info "Prose-hole admission ledger refused"
                       {:kind :prose-hole-admission-ledger-refused
                        :ledger ledger})))
     (open-mission-census loaded (:decisions-by-subject ledger))))
  ([loaded decisions-by-subject]
   (let [gated (if decisions-by-subject
                 (prose-hole-admission/gate-loaded-missions
                  loaded decisions-by-subject)
                 (assoc loaded :preparation-tasks []))
         missions (:missions gated)]
     {:open (vec (filter live-mission? missions))
      :preparation-tasks (:preparation-tasks gated)
      :exclusions
      (->> missions
           (filter addressable-live-mission?)
           (keep (fn [mission]
                   (when-let [reason (:mission/unselectable-reason mission)]
                     (cond-> (select-keys mission [:id :path :status-class
                                                   :mission/work-contract
                                                   :prose-hole/decisions])
                       true (assoc :reason reason)))))
           vec)})))

(defn open-missions
  "Filter loaded missions to those that are live. Zero-arg variant
   scans the default code root; one-arg variant accepts a pre-loaded doc."
  ([] (open-missions (load-missions)))
  ([loaded]
   (:open (open-mission-census loaded)))
  ([loaded decisions-by-subject]
   (:open (open-mission-census loaded decisions-by-subject))))

(defn mission-target-id
  "Normalize a mission action target to the file-backed registry id when possible.
   Substrate-2 mission endpoints such as `futon4-d/mission/foo` normalize to
   `M-foo`; ordinary registry ids such as `M-foo` are returned unchanged."
  [target]
  (let [target (cond
                 (keyword? target) (name target)
                 (some? target) (str target)
                 :else nil)]
    (cond
      (nil? target) nil
      (str/starts-with? target "M-") target
      :else (when-let [[_ local-id] (re-find #"/mission/([^/]+)$" target)]
              (str "M-" local-id)))))

(defn live-mission-target?
  "True if TARGET resolves to one of MISSIONS' live registry ids."
  [missions target]
  (let [live-ids (set (map :id (filter live-mission? missions)))]
    (contains? live-ids (mission-target-id target))))

(defn mission-status
  "Return WM guardrail status for TARGET from the mission registry.
   The result is deliberately small and stable for requiring-resolve callers:
   `{:open? <bool> :open-hole-count <n>}`. Unknown targets are closed with
   zero holes."
  [target]
  (let [target-id (mission-target-id target)
        mission (some #(when (= target-id (:id %)) %)
                      (:missions (load-missions-cached)))]
    {:open? (boolean (and mission (live-mission? mission)))
     :open-hole-count (long (or (:open-hole-count mission) 0))}))

(defmethod fm/can-propose? :open-mission
  [state _action-type]
  (boolean (seq (:missions state))))

(defmethod fm/can-execute? :open-mission
  [state action]
  (live-mission-target? (:missions state []) (:target action)))

(defmethod fm/can-propose? :advance-mission
  [state _action-type]
  (boolean (seq (:missions state))))

(defmethod fm/can-execute? :advance-mission
  [state action]
  (live-mission-target? (:missions state []) (:target action)))

(def mission-enumerator-proposer
  "Proposer that emits one mission candidate per addressable mission in the
   state map. State must carry `:missions` (populated by `open-missions`).

   A live mission doc IS an already-open mission (the doc exists because the
   mission was opened), so the candidate type is `:advance-mission` — engage
   the mission's open holes — not `:open-mission`. Proposing `:open-mission`
   for already-open missions made the whole top of the WM differential
   un-earnable (teleport): the forward model predicted :spawned for missions
   that already existed (pilot cycle #1 finding, 2026-06-10). `:open-mission`
   remains a recognised type for a future substrate that can distinguish
   genuinely-unopened missions (e.g. proposals/drafts greenlit by the
   operator)."
  (reify ap/ActionProposer
    (propose [_ state]
      (mapcat
       (fn [m]
         (let [admissions (filterv #(= :admissible (:verdict %))
                                   (:prose-hole/decisions m))
               candidates (if (seq admissions) admissions [nil])]
           (for [admission candidates
                 :let [residual-key (second (:proposal-key admission))
                       candidate-key (when admission
                                       [(:subject-id admission) residual-key])]]
             (cond-> {:type :advance-mission
                      :target (:id m)
                      :weight 1.0
                      :mission-path (:path m)
                      ;; carried so the forward model can be TARGET-SENSITIVE without a
                      ;; registry dependency cycle (predict reads the action, not the
                      ;; registry) — same pattern as :intrinsic-value on address-sorry.
                      :open-hole-count (:open-hole-count m)
                      :rationale (str "mission substrate: " (:title m)
                                      " [" (name (:status-class m))
                                      "; advance open holes]")}
               admission
               (assoc :prose-hole/candidate-key candidate-key
                      :prose-hole/parent-mission (:id m)
                      :prose-hole/admission
                      (select-keys admission [:proposal-key :operation
                                              :completion-predicate]))))))
       (:missions state)))
    (proposer-id [_] :mission-enumerator)))

;; Ticket status table (Joe / claude-20, packet 21033, 2026-09-15):
;; DONE* -> complete; SUPERSEDED/DEFERRED/PARKED/ARCHIVED/ABANDONED -> inactive;
;; (mission table, Joe 2026-11-13: the Lucy ladder tickets closed as
;; ABANDONED are inactive, not open work)
;; WATCH/FINDING/DESIGN CONSTRAINT or awaiting Joe/Joe's call -> not-actionable;
;; PARTIAL/OPEN/STILL-OPEN/SCOPED/DESIGNED/RECLASSIFY and unknown -> live.
(defn ticket-status-text [lines]
  (some #(second (re-find #"(?i)^\s*\*\*Status(?:\s*\([^)]*\))?\s*:\s*(.*)$" %)) lines))

(defn classify-ticket-status [text]
  (let [s (-> (or text "") str/upper-case (str/replace #"^[\s*_]+" ""))]
    (cond
      (re-find #"JOE['’]S CALL|AWAIT[^.]*JOE" s) :not-actionable
      (str/starts-with? s "DONE") :complete
      (re-find #"^(SUPERSEDED|DEFERRED|PARKED|ARCHIVED|ABANDONED)\b" s) :inactive
      (re-find #"^(WATCH|FINDING|DESIGN CONSTRAINT)\b" s) :not-actionable
      :else :live)))

(def close-condition-placeholder
  "The close condition the census generator writes while nobody has stated
   one (futon3c/scripts/failure-tickets.py:56-58, the BODY template's `##
   What would close this` section). By the generator's own design everything
   below `census:end` is the operator's, so this placeholder can only be
   replaced by a person: while it stands the class has no promotion test and
   cannot reach SELECT. Held run 2026-11-07-2bbc63b7 made that concrete: five
   policies over such a ticket tied at posterior 0.125 because every
   discriminating input (habit, observed prefix) was empty and G was
   identical. SELECT-FLAT-2."
  "(unstated -- until it is, this class has no promotion test and cannot reach SELECT)")

(defn- collapse-whitespace [s]
  (str/trim (str/replace (or s "") #"\s+" " ")))

(defn close-condition-section
  "The lines under the `What would close this` heading, up to the next
   heading. nil when the ticket has no such heading."
  [lines]
  (when-let [after (next (drop-while #(not (re-find #"(?i)^#{2,}\s*What would close this\b" %))
                                     (or lines [])))]
    (let [body (take-while #(not (re-find #"^\s*#{1,6}\s" %)) after)]
      (when (seq body) body))))

(defn close-condition-unstated?
  "True when the ticket's `What would close this` section is still the
   census generator's placeholder, verbatim up to whitespace and line
   wrapping. Keyed on the placeholder TEXT, never on an empty or absent
   section: a hand-written close condition -- even a partial one, or text
   added after the placeholder -- differs from it and stays eligible, and a
   ticket without the heading at all is unaffected."
  [lines]
  (boolean (when-let [body (close-condition-section lines)]
             (= (collapse-whitespace (str/join "\n" body))
                (collapse-whitespace close-condition-placeholder)))))

(defn live-ticket?
  "Live by status AND selectable. Two typed exclusions, both recorded (never
   a silent drop): `:ticket-close-condition-unstated` when the close
   condition is still the census generator's `(unstated ...)` placeholder
   (carried on the ticket map as `:close-condition-unstated` and in the
   enumeration-completeness ledger), and `:ticket-operator-gated` when an
   explicit Gate line awaits the operator (`:operator-gated?`; same
   `operator-gate-lines` rule as missions -- Joe 2026-11-06, items gated on
   the operator are their own class and not for automated work). Writing a
   close condition into the section, or resolving the Gate line, restores
   eligibility on the next load."
  [ticket]
  (and (= :live (:status-class ticket))
       (not (:close-condition-unstated ticket))))

(defn- first-open-checkbox-line [lines]
  (some (fn [[index line]]
          (when (re-find #"^\s*[-*+]\s+\[\s\]" line)
            (inc index)))
        (map-indexed vector lines)))

(defn- ticket-doc->entry [path]
  (let [id (str/replace (.getName (io/file path)) #"\.md$" "")
        text (slurp path)
        lines (str/split-lines text)
        status (ticket-status-text lines)
        ;; Tickets honour the same explicit-Gate-line rule as
        ;; missions (TICKET-GATE-1): a Gate line passing the
        ;; operator-keyword test overrides the status table and
        ;; removes the ticket from selection. Prose alone
        ;; ("Do NOT start without Joe") never gates.
        gate-lines (operator-gate-lines lines)]
    {:id id :kind :ticket :path path
     :item-line (first-open-checkbox-line lines)
     :title (mission-title-from-lines id lines)
     :status-line status
     :status-class (if (seq gate-lines)
                     :operator-gated
                     (classify-ticket-status status))
     :operator-gated? (boolean (seq gate-lines))
     :operator-gate-lines gate-lines
     :close-condition-unstated (close-condition-unstated? lines)
     :requisition (task-requisition/read-state text)
     :requisition-record? (task-requisition/requisition-record? {:text text})
     :source {:path path :sha256 (sha256-text text)}
     :parent (some #(when (re-find #"(?i)parent" %)
                      (re-find #"M-[A-Za-z0-9_-]+" %)) lines)}))

(defn load-tickets
  "Immediate primary-checkout holes/tickets/T-*.md only. Same mission scan
   fences before ID deduplication; bare holes/T-* discovery notes excluded."
  ([] (load-tickets default-code-root))
  ([code-root]
   (let [configured-repos (some->> (System/getenv "FUTON_WM_TICKET_REPOS")
                                   (re-seq #"[^,[:space:]]+")
                                   set)]
    {:tickets
    (->> (or (.listFiles (io/file code-root)) (make-array File 0))
         (filter #(.isDirectory ^File %))
         (filter #(or (nil? configured-repos)
                      (contains? configured-repos (.getName ^File %))))
         (map #(io/file % "holes" "tickets"))
         (mapcat #(or (.listFiles ^File %) (make-array File 0)))
         (filter #(.isFile ^File %))
         (map #(.getAbsolutePath ^File %))
         (filter #(= :ticket (task-document-kind %)))
         (remove sandbox-path?)
         (remove #(non-primary-path? (str/replace % "/holes/tickets/" "/holes/missions/")))
         (sort-by (juxt count identity))
         (map ticket-doc->entry)
         dedupe-by-id vec)})))

(defn ticket-entry [target]
  (when (and (string? target) (str/starts-with? target "T-"))
    (some #(when (= target (:id %)) %) (:tickets (load-tickets)))))

(defn live-ticket-target? [tickets target]
  (boolean (some #(and (= target (:id %)) (live-ticket? %)) tickets)))

(defn ticket-status [target]
  (let [live? (boolean (some-> (ticket-entry target) live-ticket?))]
    {:open? live? :open-hole-count (if live? 1 0)}))

(defn work-target-status
  "Mission semantics unchanged; T- identities resolve only in the ticket registry."
  [target]
  (if (and (string? target) (str/starts-with? target "T-"))
    (ticket-status target)
    (mission-status target)))

(defmethod fm/can-propose? :advance-ticket [state _]
  (boolean (some live-ticket? (:tickets state))))
(defmethod fm/can-execute? :advance-ticket [state action]
  (live-ticket-target? (:tickets state) (:target action)))

(def ticket-enumerator-proposer
  (reify ap/ActionProposer
    (propose [_ state]
      (for [t (:tickets state) :when (live-ticket? t)]
        {:type :advance-ticket :target (:id t) :weight 1.0
         :ticket-path (:path t) :open-hole-count 1
         :rationale (str "ticket substrate: " (:title t))}))
    (proposer-id [_] :ticket-enumerator)))

;; Excursions (E-*.md), enumerated on the mission shape: same primary-checkout
;; fence, same Status-line classification, same dedupe. The pre-H5b loop had
;; no excursion enumerator; the three work-target kinds are M-, E- and T-
;; (PROOF-2a Clause T), so this is the third, built like the other two.
(defn- excursion-doc->entry [path]
  (let [text (slurp path)
        lines (str/split-lines text)
        id (second (re-matches excursion-path-pattern path))
        status-line (some (fn [line] (when-let [[_ status] (re-matches status-line-pattern line)] status))
                          (take 20 lines))]
    {:id id :kind :excursion :path path
     :title (mission-title-from-lines id lines)
     :status-line status-line
     :status-class (classify-status status-line)
     :requisition (task-requisition/read-state text)
     :requisition-record? (task-requisition/requisition-record? {:text text})
     :source {:path path :sha256 (sha256-text text)}}))

(defn load-excursions
  "Primary-checkout `<repo>/holes/E-*.md` and `<repo>/holes/excursions/E-*.md`
  under CODE-ROOT, fenced and deduplicated as `load-missions-from-files` is."
  ([] (load-excursions default-code-root))
  ([code-root]
   {:excursions
    (->> (or (.listFiles (io/file code-root)) (make-array File 0))
         (filter #(.isDirectory ^File %))
         (filter mission-scan-repo?)
         (mapcat #(vector (io/file % "holes") (io/file % "holes" "excursions")))
         (filter #(.isDirectory ^File %))
         (mapcat #(or (.listFiles ^File %) (make-array File 0)))
         (filter #(.isFile ^File %))
         (map #(.getAbsolutePath ^File %))
         (filter #(= :excursion (task-document-kind %)))
         (remove sandbox-path?)
         (remove non-primary-path?)
         (sort-by (juxt count identity))
         (map excursion-doc->entry)
         dedupe-by-id vec)}))

(defn task-document-entry
  "Read one primary-checkout task document through the census parsers/fences.
   No substrate access or whole-census scan. Caller must reject duplicate IDs
   against its authority snapshot before using the returned source."
  [path]
  (let [path (.getAbsolutePath (io/file path))
        kind (task-document-kind path)
        repo (when kind (io/file (first (str/split path #"/holes/"))))
        ticket-repos (some->> (System/getenv "FUTON_WM_TICKET_REPOS")
                              (re-seq #"[^,[:space:]]+") set)]
    (when (and kind (.isFile (io/file path)) (primary-checkout? repo)
               (not (sandbox-path? path))
               (not (non-primary-path? (if (= :ticket kind)
                                        (str/replace path "/holes/tickets/" "/holes/missions/")
                                        path)))
               (or (not= :ticket kind) (nil? ticket-repos)
                   (contains? ticket-repos (.getName repo))))
      (let [entry ((case kind :mission mission-doc->entry
                              :excursion excursion-doc->entry
                              :ticket ticket-doc->entry) path)]
        (when-not (and (= :mission kind) (derived-mission-id? (:id entry)))
          (assoc entry :kind kind))))))

(defn live-excursion? [excursion] (live-mission? excursion))

(def excursion-enumerator-proposer
  "One :advance-excursion candidate per live excursion in (:excursions state),
  shaped like the mission and ticket enumerators' candidates."
  (reify ap/ActionProposer
    (propose [_ state]
      (for [e (:excursions state) :when (live-excursion? e)]
        {:type :advance-excursion :target (:id e) :weight 1.0
         :excursion-path (:path e)
         :rationale (str "excursion substrate: " (:title e)
                         " [" (name (:status-class e)) "]")}))
    (proposer-id [_] :excursion-enumerator)))
