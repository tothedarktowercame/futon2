(ns futon2.aif.row-closure
  "Read-only detection and append-only recording of acceptance-row closures."
  (:require [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [futon2.aif.row-id :as row-id])
  (:import (java.math BigInteger)
           (java.nio.file FileAlreadyExistsException Files StandardOpenOption)
           (java.security MessageDigest)))

(def ^:private row-pattern #"^\s*(?:[-*+]|\d+[.)])\s+\[([ xX])\].*$")
(def ^:private sha-pattern #"(?i)^[0-9a-f]{40}$")

(defn- rows
  [text]
  (->> (str/split-lines (str text))
       (map-indexed
        (fn [index line]
          (when-let [[_ mark] (re-matches row-pattern line)]
            {:row-text line
             :line (inc index)
             :normal-text (row-id/normal-text line)
             :ticked? (boolean (re-matches #"[xX]" mark))})))
       (remove nil?)
       vec))

(defn- indexed
  [text]
  (group-by :normal-text (rows text)))

(defn closures
  "Find rows observed unticked in BEFORE and ticked in AFTER.

  Matching uses row-id/normal-text. Duplicate normalized text in either input
  is returned under :ambiguous and never guessed."
  [before-text after-text]
  (let [before (indexed before-text)
        after (indexed after-text)
        names (sort (into (set (keys before)) (keys after)))
        ambiguous (->> names
                       (keep (fn [normal]
                               (let [bs (get before normal [])
                                     as (get after normal [])]
                                 (when (or (> (count bs) 1) (> (count as) 1))
                                   {:normal-text normal
                                    :lines-before (mapv :line bs)
                                    :lines-after (mapv :line as)}))))
                       vec)
        ambiguous-names (set (map :normal-text ambiguous))
        closed (->> names
                    (remove ambiguous-names)
                    (keep (fn [normal]
                            (let [b (first (get before normal))
                                  a (first (get after normal))]
                              (when (and b a (not (:ticked? b)) (:ticked? a))
                                {:row-text (:row-text a)
                                 :line-before (:line b)
                                 :line-after (:line a)}))))
                    vec)]
    {:closures closed :ambiguous ambiguous}))

(defn observation
  "Make one closure observation, refusing non-SHA commit identities."
  [{:keys [mission row-text commit observed-by at repo path committed-at]}]
  (when-not (and (string? commit) (re-matches sha-pattern commit))
    (throw (ex-info "commit must be a 40-hex SHA"
                    {:refusal :commit-not-a-sha :commit commit})))
  (cond->
  {:schema :wm/row-closure-observation-v1
   :mission mission
   :row-id (row-id/row-id mission row-text)
   :row-text row-text
   :commit commit
   :repo repo
   :path path
   :observed-by observed-by
   :at at}
   committed-at (assoc :committed-at committed-at)))

(defn- commit-date
  "The commit's own date (ISO 8601), which is when the row closed; :at is when
  it was observed, and may be much later."
  [repo-dir commit]
  (let [{:keys [exit out]} (shell/sh "git" "-C" (str repo-dir) "show" "-s" "--format=%cI" commit)]
    (when (zero? exit) (not-empty (str/trim out)))))

(defn- git-show
  [repo-dir object]
  (let [{:keys [exit out]} (shell/sh "git" "-C" (str repo-dir) "show" object)]
    (when (zero? exit) out)))

(defn observe-commit
  "Observe checkbox closures in PATH between COMMIT^ and COMMIT without checkout."
  [repo-dir path commit mission observed-by at]
  (let [before (git-show repo-dir (str commit "^:" path))]
    (if (nil? before)
      []
      (let [after (git-show repo-dir (str commit ":" path))]
        (if (nil? after)
          []
          (mapv (fn [{:keys [row-text]}]
                  (observation {:mission mission
                                :row-text row-text
                                :commit commit
                                :repo (str repo-dir)
                                :path path
                                :observed-by observed-by
                                :committed-at (commit-date repo-dir commit)
                                :at at}))
                (:closures (closures before after))))))))

(defn- sha256
  [value]
  (format "%064x"
          (BigInteger. 1
                        (.digest (MessageDigest/getInstance "SHA-256")
                                 (.getBytes (pr-str (into (sorted-map)
                                                         (dissoc value :at)))
                                            "UTF-8")))))

(defn record!
  "Write one content-addressed EDN observation. Existing content wins."
  [dir obs]
  (let [directory (.toPath (io/file dir))
        target (.resolve directory (str "row-closure-" (sha256 obs) ".edn"))
        bytes (.getBytes (str (pr-str obs) "\n") "UTF-8")]
    (Files/createDirectories directory (make-array java.nio.file.attribute.FileAttribute 0))
    (try
      (Files/write target bytes
                   (into-array StandardOpenOption
                               [StandardOpenOption/CREATE_NEW StandardOpenOption/WRITE]))
      (catch FileAlreadyExistsException _))
    (.toFile target)))
