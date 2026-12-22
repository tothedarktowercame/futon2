(ns check-hazel-lean-alignment
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.java.shell]
            [clojure.string :as str])
  (:import [java.math BigInteger]
           [java.security MessageDigest]))

(defn sha256-file [f]
  (let [digest (MessageDigest/getInstance "SHA-256")]
    (with-open [in (io/input-stream f)]
      (let [buf (byte-array 65536)]
        (loop []
          (let [n (.read in buf)]
            (when (pos? n) (.update digest buf 0 n) (recur))))))
    (format "%064x" (BigInteger. 1 (.digest digest)))))

(defn sha256-bytes [^bytes b]
  (let [digest (MessageDigest/getInstance "SHA-256")]
    (.update digest b)
    (format "%064x" (BigInteger. 1 (.digest digest)))))

(defn bytes-at
  "The bytes of `path` at the pinned `revision` of `repo`, or nil. The
  crosswalk pins revisions, so it is checked at those revisions, never
  against whatever the working tree holds now (fixed 2026-12-22: the check
  read working trees and only confirmed the pinned revisions existed)."
  [repo revision path]
  (let [r (clojure.java.shell/sh "git" "-C" repo "show" (str revision ":" path)
                                 :out-enc :bytes)]
    (when (zero? (:exit r)) (:out r))))

(defn revision-available?
  "Pins are historical and the checker reads their bytes by revision. The commit
  must be kept reachable by a local or remote-tracking branch, but it need not
  be an ancestor of the working checkout's HEAD."
  [repo revision]
  (let [exists (clojure.java.shell/sh "git" "-C" repo "cat-file" "-e"
                                      (str revision "^{commit}"))]
    (and (zero? (:exit exists))
         (let [{:keys [exit out]} (clojure.java.shell/sh
                                  "git" "-C" repo "for-each-ref"
                                  "--contains" revision "refs/heads" "refs/remotes")]
           (and (zero? exit) (not (str/blank? out)))))))

(defn declaration-present? [text declaration]
  (boolean
   (re-find (re-pattern
             (str "(?m)^(?:noncomputable\\s+)?(?:inductive|structure|def|theorem)\\s+"
                  (java.util.regex.Pattern/quote declaration) "(?:\\s|\\{|\\()"))
            text)))

(defn- entry-report [e hazel-ok? read-lean diagnostics?]
  (let [declarations
        (vec
         (for [{:keys [path declarations]} (:lean e)
               declaration declarations
               :let [b (read-lean path)
                     text (when b (String. ^bytes b "UTF-8"))
                     passes? (boolean (and text (declaration-present? text declaration)))]]
           (cond-> {:path path :declaration declaration :passes? passes?}
             (and diagnostics? (not passes?))
             (assoc :error (if text :declaration-not-found :lean-source-unavailable)))))
        reductions-ok? (and (vector? (:reductions e)) (every? not-empty (:reductions e)))]
    {:id (:id e) :hazel-pin? hazel-ok?
     :declarations declarations :reductions-declared? reductions-ok?
     :passes? (and hazel-ok? reductions-ok? (every? :passes? declarations))}))

(defn validate-entry [lean-root lean-revision hazel-root hazel-revision e]
  (let [hb (bytes-at hazel-root hazel-revision (get-in e [:hazel :path]))
        hazel-ok? (boolean (and hb (= (get-in e [:hazel :sha256]) (sha256-bytes hb))))]
    (entry-report e hazel-ok? #(bytes-at lean-root lean-revision %) false)))

(defn- validate-v1 [x]
  (let [lean-root (get-in x [:lean :repo]) hazel-root (get-in x [:hazel :repo])
        entries (mapv #(validate-entry lean-root (get-in x [:lean :revision])
                                       hazel-root (get-in x [:hazel :revision]) %)
                      (:entries x))
        revision-ok? (and (revision-available? lean-root (get-in x [:lean :revision]))
                          (revision-available? hazel-root (get-in x [:hazel :revision])))]
    {:valid? (and revision-ok? (every? :passes? entries))
     :revision-pins? revision-ok? :entries entries}))

(defn- full-revision? [revision]
  (and (string? revision) (re-matches #"[0-9a-fA-F]{40}" revision)))

(defn- relative-git-path? [path]
  (and (string? path) (not (str/blank? path))
       (not-any? #(str/includes? path %) [":" "\\" "\u0000"])
       (not-any? #{"" "." ".."} (str/split path #"/" -1))))

(defn- pin-error [kind pin]
  (let [{:keys [repo revision root]} pin]
    (cond
      (nil? pin) :missing-pin
      (not (map? pin)) :malformed-pin
      (nil? repo) :missing-repo
      (or (not (string? repo)) (str/blank? repo) (str/includes? repo "\u0000")) :malformed-repo
      (nil? revision) :missing-revision
      (not (full-revision? revision)) :malformed-revision
      (and (= :hazel-rooms kind) (nil? root)) :missing-root
      (and (= :hazel-rooms kind) (not (relative-git-path? root))) :malformed-root
      (not (revision-available? repo revision)) :unreachable-revision)))

(defn- validate-v2-entry [rooms rooms-ok? read-lean e]
  (let [{:keys [path sha256]} (:hazel e)
        error (cond
                (not (relative-git-path? path)) :invalid-room-path
                (not rooms-ok?) :rooms-pin-invalid
                :else (let [hb (bytes-at (:repo rooms) (:revision rooms)
                                         (str (:root rooms) "/" path))]
                        (cond
                          (nil? hb) :room-not-found
                          (not= sha256 (sha256-bytes hb)) :room-sha256-mismatch)))
        report (entry-report e (nil? error) read-lean true)]
    (cond-> report error (assoc :hazel-error error :hazel-path path))))

(defn- validate-v2 [x]
  (let [kinds [:lean :hazel-engine :hazel-rooms]
        errors (into {} (keep (fn [kind]
                               (when-let [error (pin-error kind (get x kind))]
                                 [kind error]))) kinds)
        pins (into {} (map (fn [kind] [kind (not (contains? errors kind))])) kinds)
        lean (:lean x)
        read-lean (if (:lean pins) #(bytes-at (:repo lean) (:revision lean) %) (constantly nil))
        entries-declared? (and (vector? (:entries x)) (not-empty (:entries x)))
        entries (if entries-declared?
                  (mapv #(validate-v2-entry (:hazel-rooms x) (:hazel-rooms pins) read-lean %)
                        (:entries x)) [])]
    (cond-> {:valid? (boolean (and (empty? errors) entries-declared? (every? :passes? entries)))
             :revision-pins? (empty? errors) :revision-pins pins :pin-errors errors :entries entries}
      (not entries-declared?) (assoc :entries-error :missing-or-empty-entries))))

(defn- v2? [x]
  (= :wm/hazel-lean-crosswalk-v2 (:schema/id x)))

(defn esc [x]
  (-> (str x) (str/replace "&" "&amp;") (str/replace "<" "&lt;")
      (str/replace ">" "&gt;") (str/replace "\"" "&quot;")))

(defn html-page [x report lean-link]
  (str "<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\">"
       "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
       "<title>War Machine Hazel supplement " (esc (:snapshot/id x)) "</title>"
       "<style>body{max-width:76rem;margin:2rem auto;padding:0 1rem;font:17px/1.5 Georgia,serif;color:#222}"
       "h1,h2{font-family:Helvetica,Arial,sans-serif}table{border-collapse:collapse;width:100%}"
       "th,td{border:1px solid #bbb;padding:.45rem;vertical-align:top}th{background:#eee}"
       ".ok{background:#dff0d8}.warn{background:#fcf3cf}code{font-size:.9em}</style></head><body>"
       "<h1>War Machine Hazel supplement</h1>"
       "<p><strong>Snapshot:</strong> <code>" (esc (:snapshot/id x)) "</code>. "
       "Lean <code>" (esc (get-in x [:lean :revision])) "</code>; "
       (if (v2? x)
         (str "Hazel engine <code>" (esc (get-in x [:hazel-engine :revision]))
              "</code>; Hazel rooms <code>" (esc (get-in x [:hazel-rooms :revision])) "</code>.")
         (str "Hazel <code>" (esc (get-in x [:hazel :revision])) "</code>."))
       " <a href=\"" (esc lean-link) "\">Versioned Lean supplement</a>.</p>"
       "<p>This page checks a directional correspondence, not equivalence: each Hazel room is byte-pinned, "
       "each claimed Lean authority exists at the pinned revision, and every reduction is printed. "
       "The Clojure implementation still needs its own accepted witness.</p>"
       "<p class=\"" (if (:valid? report) "ok" "warn") "\"><strong>Mechanical result:</strong> "
       (if (:valid? report) "all crosswalk entries pass" "crosswalk failure") ".</p>"
       "<table><thead><tr><th>Hazel room</th><th>Lean authorities</th><th>Preserves</th><th>Declared reductions</th><th>check</th></tr></thead><tbody>"
       (apply str
              (for [e (:entries x)
                    :let [r (first (filter #(= (:id e) (:id %)) (:entries report)))]]
                (str "<tr><td><code>" (esc (get-in e [:hazel :path])) "</code></td><td>"
                     (str/join "<br>" (for [{:keys [path declarations]} (:lean e)]
                                             (str "<code>" (esc path) "</code>: "
                                                  (esc (str/join ", " declarations)))))
                     "</td><td>" (esc (:preserves e)) "</td><td><ul>"
                     (apply str (for [d (:reductions e)] (str "<li>" (esc d) "</li>")))
                     "</ul></td><td class=\"" (if (:passes? r) "ok" "warn") "\">"
                     (if (:passes? r) "pass" "FAIL") "</td></tr>")))
       "</tbody></table><h2>What this does not prove</h2>"
       "<p>Textual declaration existence plus pinned executable rooms prevents drift and unnamed weakening. "
       "It does not prove that the Hazel predicate is logically equivalent to the Lean proposition. "
       "That stronger bridge would require generated Lean values or proof terms for each room.</p>"
       "</body></html>"))

(defn hazel-room [report]
  (str "let snapshot_valid = " (:valid? report) " in\n"
       "let entry_count = " (count (:entries report)) " in\n"
       "let hazel_pins_valid = " (every? :hazel-pin? (:entries report)) " in\n"
       "let lean_declarations_present = "
       (every? #(every? :passes? (:declarations %)) (:entries report)) " in\n"
       "let reductions_declared = " (every? :reductions-declared? (:entries report)) " in\n"
       "(snapshot_valid, entry_count, hazel_pins_valid, lean_declarations_present, reductions_declared)\n"))

(defn- hazel-revisions [x]
  (when (v2? x)
    (apply str
           (for [[kind binding] [[:lean "lean_revision"]
                                 [:hazel-engine "hazel_engine_revision"]
                                 [:hazel-rooms "hazel_rooms_revision"]]
                 :let [revision (get-in x [kind :revision])]]
             (str "let " binding " = " (pr-str (if (full-revision? revision) revision "invalid")) " in\n")))))

(defn -main [& [crosswalk-path html-path hazel-path lean-link]]
  (when-not crosswalk-path
    (throw (ex-info "usage: bb check_hazel_lean_alignment.clj CROSSWALK [HTML-OUT] [HAZEL-OUT] [LEAN-LINK]" {})))
  (let [x (edn/read-string (slurp crosswalk-path))
        report (case (:schema/id x)
                 :wm/hazel-lean-crosswalk-v1 (validate-v1 x)
                 :wm/hazel-lean-crosswalk-v2 (validate-v2 x)
                 {:valid? false :schema-error :unsupported-crosswalk-schema :schema/id (:schema/id x)})]
    (when html-path (spit html-path (html-page x report (or lean-link "wm-lean-supplement.html"))))
    (when hazel-path (spit hazel-path (str (hazel-revisions x) (hazel-room report))))
    (prn report)
    (when-not (:valid? report) (System/exit 1))))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
