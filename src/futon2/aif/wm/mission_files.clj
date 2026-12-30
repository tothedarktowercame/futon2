(ns futon2.aif.wm.mission-files
  "Read the mission field from primary checkouts and the stored registry."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.wm.host-reads :as host])
  (:import [java.io File]
           [java.net URI]
           [java.net.http HttpClient HttpRequest HttpResponse$BodyHandlers]
           [java.time Duration]))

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

(def ^:private acceptance-heading-pattern
  #"(?i)^\s*#{1,6}\s+.*(?:acceptance|walk[- ]?through).*$")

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

(def exit-marker "**Exit criterion:**")
(def verdict-re #"\*\*(?:Met|Not met|Not started)")

(def criteria-heading-re
  ;; the heading IS the name, optionally followed by a dash, colon or
  ;; parenthetical: "Acceptance (2026-09-12)" yes, "Acceptance tests" no
  #"(?i)^(?:completion criteria|acceptance(?: criteria| evidence)?|success criteria|exit criteria|done when)\s*(?:$|[:(]|[—–-]\s)")

(defn- heading [line]
  (when-let [[_ hashes title] (re-matches #"^(#+)\s+(.*)$" line)]
    {:level (count hashes) :title (str/trim title)}))

(defn- paragraph
  "Lines from I until a blank line or a heading, joined with newlines."
  [lines i]
  (str/join "\n" (take-while #(and (not (str/blank? %)) (nil? (heading %)))
                             (cons (nth lines i) (drop (inc i) lines)))))

(defn- bullet
  "A bullet's text: its first line and the indented continuation lines."
  [lines i]
  (str/join "\n" (cons (nth lines i)
                       (take-while #(and (not (str/blank? %)) (re-find #"^\s+\S" %)
                                         (not (re-find #"^\s*[-*]\s" %)))
                                   (drop (inc i) lines)))))

(defn- retained-finding? [text]
  (when-let [start (re-find verdict-re text)]
    (let [verdict (re-find #"^\*\*[^*]*\*\*" (subs text (str/index-of text start)))]
      (and verdict (re-find #"(?i)^Not met, retained as a finding"
                            (str/trim (subs verdict 2 (- (count verdict) 2))))))))

(defn- stated-work? [lines]
  ;; A checkbox is sufficient. Without one, the first non-retained
  ;; criterion suffices, even if its verdict is already Met.
  (or (some #(re-find #"^[-*]\s+\[\s\]\s+\S" %) lines)
      (loop [i 0 level nil]
        (when-let [line (get lines i)]
          (if-let [h (heading line)]
            (recur (inc i) (cond
                             (re-find criteria-heading-re (:title h)) (:level h)
                             (and level (<= (:level h) level)) nil
                             :else level))
            (let [criterion (cond
                              (str/starts-with? (str/triml line) exit-marker)
                              (paragraph lines i)
                              (and level (re-find #"^[-*]\s+(?!\[[ xX]\])\S" line))
                              (bullet lines i))]
              (if (and criterion (not (retained-finding? criterion)))
                true
                (recur (inc i) level))))))))

(defn- acceptance-complete? [lines]
  (loop [remaining lines level nil seen? false]
    (if-let [line (first remaining)]
      (let [depth (heading-level line)
            level (cond
                    (re-find acceptance-heading-pattern line) depth
                    (and level depth (<= depth level)) nil
                    :else level)
            box? (and level (re-find #"^[-*]\s+\[[ xX]\]\s+\S" line))]
        (if (and box? (not (re-find #"^[-*]\s+\[[xX]\]" line)))
          false
          (recur (rest remaining) level (or seen? box?))))
      (boolean seen?))))

(defn- contract-status [status lines]
  (cond
    (and (not (#{:complete :inactive} status)) (stated-work? lines)) :admitted
    (acceptance-complete? lines) :empty
    :else :unknown))

(defn- mission-doc->entry [path]
  (let [text (slurp path)
        lines (str/split-lines text)
        status-line (some #(second (re-matches status-line-pattern %)) (take 20 lines))
        gated? (boolean (seq (operator-gate-lines lines)))
        status (if gated? :operator-gated (classify-status status-line))
        contract (contract-status status lines)]
    (cond-> {:id (mission-id-from-path path)
             :source {:path path :sha256 (host/sha256 (.getBytes text "UTF-8"))}
             :status-class status
             :operator-gated? gated?
             :mission/work-contract {:status contract}}
      (and (= :empty contract) (not (#{:complete :inactive :draft :operator-gated} status)))
      (assoc :mission/unselectable-reason :open-mission-without-wants))))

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
                       (filter #(and (= 1 (count (re-seq #"/holes/" %)))
                                     (re-matches mission-path-pattern %)))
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
   shared explicit-repo reader. The stored registry has a separate reader."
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

(defn- stored-entry [entity]
  (let [props (parse-entity-props (:entity/props entity))
        path (:provenance/path props)
        sha256 (:provenance/sha256 props)]
    {:id (:entity/external-id entity)
     :source {:path path :sha256 sha256}
     :status-class (if-some [sc (:mission/status-class props)] (keyword sc) :unknown)
     :operator-gated? (true? (:mission/operator-gated? props))
     :mission/work-contract (select-keys (:mission/work-contract props) [:status])
     :mission/unselectable-reason
     (or (:mission/unselectable-reason props)
         (when-not (and (string? path) (seq path) (string? sha256) (seq sha256))
           :pathless-foreign-entity))}))

(defn- strip-api-suffix [s]
  (some-> s (str/replace #"/+$" "")
          (str/replace #"/api/alpha$" "")))

(defn configured-url
  "Resolve the one substrate authority URL. An explicit :substrate-url wins."
  ([] (configured-url {}))
  ([opts]
   (strip-api-suffix
    (or (:substrate-url opts)
        (System/getenv "FUTON_SUBSTRATE_URL")
        (System/getenv "FUTON1B_URL")
        (System/getenv "FUTON1A_URL")
        (System/getenv "FUTON1A_BASE_URL")
        "http://127.0.0.1:7073"))))

(defonce ^:private client
  (delay (-> (HttpClient/newBuilder) (.connectTimeout (Duration/ofSeconds 60)) (.build))))

(defn- entities []
  (let [url (str (configured-url) "/api/alpha/entities?type=mission&limit=1000"
                 "&include-total=false&ordered=false")
        request (-> (HttpRequest/newBuilder (URI/create url))
                    (.timeout (Duration/ofSeconds 60))
                    (.header "Accept" "application/edn")
                    (.GET)
                    (.build))]
    (loop [attempt 0]
      (let [response (.send @client request (HttpResponse$BodyHandlers/ofString))
            status (.statusCode response)
            body (try (edn/read-string {:default (fn [_ v] v)} (.body response))
                      (catch Throwable _ (.body response)))]
        (cond
          (<= 200 status 299) (:entities body)
          (and (= 503 status) (= :expensive-read-busy (:error body)) (< attempt 10))
          (do (Thread/sleep (long (* 1000 (or (:retry-after-seconds body) 1))))
              (recur (inc attempt)))
          :else
          (throw (ex-info "authoritative substrate request failed"
                          {:method :get :url url :status status :body body
                           :attempts (inc attempt)})))))))

(defn load-missions []
  (let [entities (try (entities)
                      (catch Throwable t
                        (throw (ex-info "substrate-2 mission registry unreachable"
                                        {:kind :substrate-unreachable} t))))
        entries (->> entities
                     (filter #(str/starts-with? (str (:entity/external-id %)) "M-"))
                     (map stored-entry)
                     (remove #(derived-mission-id? (:id %)))
                     vec)]
    (when (empty? entries)
      (throw (ex-info "substrate-2 mission registry returned no missions"
                      {:kind :substrate-mission-registry-empty})))
    {:missions entries}))
