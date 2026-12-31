(ns futon2.aif.wm.mission-files
  "Read the mission field from primary checkouts."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.wm.host-reads :as host])
  (:import [java.io File]
           [java.nio.charset StandardCharsets]
           [java.nio.file FileVisitOption Files Path]))

(def default-code-root
  "The scan root for mission documents. Public because a
   consumer deriving wants from those documents needs the same root to compute
   a repo-relative locator path. FUTON_WM_CODE_ROOT gives an isolated serving
   process an explicit task-document universe; omission preserves the canonical
   user-home/code authority."
  (or (some-> (System/getenv "FUTON_WM_CODE_ROOT") str/trim not-empty)
      (str (System/getProperty "user.home") "/code")))

(def ^:private mission-path-pattern
  #".*/holes/(?:missions/)?(M-[^/]+)\.md$")

(def ^:private status-line-pattern
  #"(?i)^[\s>*#`_~+\-]*Status(?=$|[\s:*`_~])")

(defn status-label
  "Read the first Status line in the first twenty lines. Only the first
   word after the markdown marks matters. An absent or unfamiliar label
   stays open and is reported for review."
  [text]
  (let [tail (some (fn [line]
                     (when-let [prefix (re-find status-line-pattern line)]
                       (subs line (count prefix))))
                   (take 20 (str/split-lines text)))
        label (some-> tail (str/replace #"^[\s:*`_~]+" ""))
        word (some->> label (re-find #"(?U)^\w+") str/upper-case)]
    {:status-class (if (= "CLOSED" word) :closed :open)
     :unlabelled? (not (contains? #{"OPEN" "CLOSED"} word))}))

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

(defn- mission-doc->entry [path]
  (let [bytes (Files/readAllBytes (Path/of path (make-array String 0)))
        text (String. bytes StandardCharsets/UTF_8)]
    (assoc (status-label text)
           :id (mission-id-from-path path)
           :source {:path path :sha256 (host/sha256 bytes)})))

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

(defn- deeper-count
  "How many M-*.md files lie below holes/ other than directly in it or in
   holes/missions/. They are run copies, drafts and evidence, not missions
   (claude-67, 2026-12-31). Names are counted; no such file is opened.
   Symbolic links are not followed."
  [holes]
  (let [root (.toPath (io/file holes))
        direct #{root (.resolve root "missions")}]
    (with-open [paths (Files/walk root (make-array FileVisitOption 0))]
      (count (filter (fn [^Path path]
                       (and (re-matches #"M-.*\.md" (str (.getFileName path)))
                            (not (direct (.getParent path)))
                            (.isFile (.toFile path))))
                     (iterator-seq (.iterator paths)))))))

(defn- deeper-total
  "The sum over primary repos, or nil when a directory cannot be walked,
   for example because it was removed meanwhile. This is information only
   and never stops a read."
  [repos]
  (try
    (transduce (comp (map #(io/file % "holes"))
                     (filter #(.isDirectory ^File %))
                     (map deeper-count))
               + repos)
    (catch java.io.IOException _ nil)
    (catch java.io.UncheckedIOException _ nil)))

(defn load-missions-from-repos
  "Shared file reader for explicit primary repo roots. Uses the field's
   path fences, status label and ID dedupe; never reads substrate. :skipped
   counts the files that are not missions: companion documents, whose id
   has a dot, and files deeper under holes/."
  [repos]
  (let [primary (->> repos
                     (map io/file)
                     (filter #(.isDirectory ^File %))
                     (filter mission-scan-repo?))
        ;; The contract admits M-*.md directly in holes/ or holes/missions/.
        ;; Enumerate exactly those two directories in each primary checkout.
        ;; Walking all of ~/code traversed build trees, worktrees and node_modules before filtering
        ;; them out, turning a single construction lookup into minutes of IO.
        mission-files (->> primary
                           (mapcat #(vector (io/file % "holes")
                                            (io/file % "holes" "missions")))
                           (filter #(.isDirectory ^File %))
                           (mapcat #(or (.listFiles ^File %)
                                        (make-array File 0))))
        paths (->> mission-files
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
                   (sort-by (juxt count identity)))
        {companions true documents false} (group-by (comp derived-mission-id? mission-id-from-path) paths)]
    {:missions (vec (dedupe-by-id (map mission-doc->entry documents)))
     :skipped {:dotted-id (count companions)
               :deeper (deeper-total primary)}}))

(defn load-missions-from-files
  "Read mission files from primary checkouts under code-root through the
   shared explicit-repo reader. Only files supply mission ids."
  [code-root]
  (load-missions-from-repos
   (or (.listFiles (io/file code-root)) (make-array File 0))))
