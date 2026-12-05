;;; selection_walkthrough.clj — PC-O1: run outer selection outside a click
;;; and print one plain-English line per step (steps 0–4 before `select`,
;;; so a watcher sees progress during the long scoring), writing all lines
;;; to --out as EDN.
;;;
;;; Run command (from ~/code/futon3c, after merge, so futon3c's src is on
;;; the classpath for live-r1/item-r1 and giraffe verify-run; takes about
;;; 19 minutes and reads the store — claude-27 runs it, not the builder):
;;;
;;;   cd ~/code/futon3c && clojure \
;;;     -Sdeps '{:paths ["src"] :deps {futon2/futon2 {:local/root "/home/joe/code/futon2"}}}' \
;;;     -M /home/joe/code/futon2/scripts/selection_walkthrough.clj \
;;;     --focus-manifest <path-to-a-focus-manifest-on-disk> \
;;;     --out /tmp/selection-walkthrough.edn
;;;
;;; Deviations from run-ordinary-opportunity-impl! (runtime 1813–1890), on
;;; purpose, all noted so a reader of the lines knows what differed:
;;;   - step 2 (operator focus): read from --focus-manifest, NO reader seat
;;;     contacted (the step-2 line says so);
;;;   - placement retain-sources! is skipped (it copies placement
;;;     authorities into a store dir; this walk-through writes nothing);
;;;     placements are loaded and annotated exactly as the runtime does;
;;;   - resolve-pending-learning is not applied (it is private to the
;;;     runtime and select does not read it — nothing in the decision
;;;     reads the state since step 2a);
;;;   - no selection record, no index row, no click budget
;;;     (retain-selection! / write-decision! are never called).
;;;
;;; Optional: --giraffe-root DIR (default the runtime's giraffe root),
;;; --makeup-path PATH (default outer-state/default-makeup-path),
;;; --run-record-dir DIR (default the runner's run-record dir, for the
;;; index rows and the previous selection), --help.

(require '[clojure.edn :as edn]
         '[clojure.java.io :as io]
         '[futon2.aif.area-focus :as area-focus]
         '[futon2.aif.c1-exclusion :as c1-exclusion]
         '[futon2.aif.effective-run-history :as effective-run-history]
         '[futon2.aif.outer-observation :as outer-observation]
         '[futon2.aif.outer-select :as outer-select]
         '[futon2.aif.outer-state :as outer-state]
         '[futon2.aif.placement-adapter :as placement-adapter]
         '[futon2.aif.previous-run :as previous-run]
         '[futon2.aif.selection-walkthrough :as walkthrough]
         '[futon2.data-paths :as data-paths])

(import '[java.security MessageDigest]
        '[java.time Instant])

(defn- sha256-hex
  "Hex64 SHA-256 of FILE's bytes (streamed; the file may be large)."
  [^java.io.File file]
  (let [digest (MessageDigest/getInstance "SHA-256")]
    (with-open [in (io/input-stream file)]
      (let [buf (byte-array 65536)]
        (loop []
          (let [n (.read in buf)]
            (when (pos? n)
              (.update digest buf 0 n)
              (recur))))))
    (apply str (map #(format "%02x" %) (.digest digest)))))

(defn- sha256-of-string
  ^String [^String s]
  (let [digest (.digest (MessageDigest/getInstance "SHA-256")
                        (.getBytes s "UTF-8"))]
    (apply str (map #(format "%02x" %) digest))))

(defn usage []
  (println "usage: clojure -Sdeps '{:paths [\"src\"] :deps {futon2/futon2 {:local/root \"/home/joe/code/futon2\"}}}' -M scripts/selection_walkthrough.clj --focus-manifest PATH --out PATH [--giraffe-root DIR] [--makeup-path PATH] [--run-record-dir DIR]"))

(defn- parse-args [args]
  (loop [args args opts {}]
    (if (empty? args)
      opts
      (let [[k v & rest] args]
        (case k
          "--focus-manifest" (recur rest (assoc opts :focus-manifest v))
          "--out" (recur rest (assoc opts :out v))
          "--giraffe-root" (recur rest (assoc opts :giraffe-root v))
          "--makeup-path" (recur rest (assoc opts :makeup-path v))
          "--run-record-dir" (recur rest (assoc opts :run-record-dir v))
          "--help" (do (usage) (System/exit 0))
          (do (println "unknown argument:" k) (usage) (System/exit 1)))))))

(def default-giraffe-root
  (data-paths/code-path "storage" "giraffe"))

;; find-giraffe-run, re-implemented as the runtime does it
;; (full_loop_runtime.clj 1461–1515): the newest run dir whose
;; manifest.edn is a missions giraffe manifest and whose
;; futon3c.giraffe.run/verify-run passes. No pin: a walk-through names
;; the run it found, it does not follow the click loop's pin.
(defn- missions-giraffe-manifest? [manifest]
  (let [edge-path (get-in manifest [:sources :edges :path])]
    (and (string? edge-path)
         (boolean (re-find #"(^|/)holes/missions/" edge-path))
         (not (contains? (:sources manifest) :tickets-index)))))

(defn- verified-giraffe-run? [dir]
  (try
    (let [manifest-file (io/file dir "manifest.edn")
          manifest (when (.isFile manifest-file)
                     (edn/read-string (slurp manifest-file)))
          verify-run (requiring-resolve 'futon3c.giraffe.run/verify-run)]
      (and (missions-giraffe-manifest? manifest)
           (:ok? (verify-run dir))))
    (catch Exception _ false)))

(defn- find-giraffe-run [root]
  (when (.isDirectory (io/file root))
    (->> (.listFiles (io/file root))
         (filter #(.isDirectory ^java.io.File %))
         (sort-by #(.getName ^java.io.File %) (fn [a b] (compare b a)))
         (some #(when (verified-giraffe-run? %) %)))))

(defn- print-lines!
  "Print each line as it becomes available, with the step number."
  [lines]
  (doseq [{:keys [step line]} lines]
    (println (str (if (number? step) (format "%2d" step) "--") "  " line)))
  (flush))

(let [{:keys [focus-manifest out giraffe-root makeup-path run-record-dir]
       :or {giraffe-root default-giraffe-root
            makeup-path outer-state/default-makeup-path
            run-record-dir (deref (requiring-resolve 'futon2.aif.full-loop-runner/default-run-record-dir))}}
  (parse-args *command-line-args*)]
  (when (or (nil? focus-manifest) (nil? out))
    (usage)
    (System/exit 1))
  (let [giraffe-dir (or (find-giraffe-run giraffe-root)
                        (do (println "no verified giraffe run under" giraffe-root)
                            (System/exit 2)))
        run-manifest (edn/read-string (slurp (io/file giraffe-dir "manifest.edn")))
        run-count (count (.listFiles (io/file giraffe-root)))
        makeup (outer-state/load-makeup makeup-path)
        decision-as-of (str (Instant/now))
        focus-file (io/file focus-manifest)
        focus-text (slurp focus-file)
        focus-manifest-sha (sha256-hex focus-file)
        focus-edn (edn/read-string focus-text)
        area-corpus (area-focus/load-corpus)
        observation (outer-observation/outer-observation
                     {:run-dir giraffe-dir
                      :makeup makeup
                      :decision-as-of decision-as-of
                      :area-corpus area-corpus
                      :focus-manifest focus-edn
                      :focus-manifest-sha256 focus-manifest-sha
                      :focus-manifest-source {:path (.getCanonicalPath focus-file)
                                              :note "focus read from --focus-manifest; no reader seat contacted"}})
        placements (placement-adapter/load-placements placement-adapter/default-paths)
        observation (placement-adapter/annotate observation placements)
        run-record-dir (if (instance? clojure.lang.Var run-record-dir)
                         (deref run-record-dir) run-record-dir)
        effective-index-rows (effective-run-history/index-rows run-record-dir)
        observation (if (nil? effective-index-rows)
                      observation
                      (assoc observation :effective-run-index-rows effective-index-rows))
        legal-terminal-rows
        (mapcat (fn [index-row]
                  (keep identity
                        [(some-> (:c1-exclusion index-row)
                                 (assoc :exclusion-reason :c1-already-satisfied))
                         (some-> (:c2-exclusion index-row)
                                 (assoc :exclusion-reason :c2-legitimate-question))
                         (some-> (:c3-exclusion index-row)
                                 (assoc :exclusion-reason :c3-harm-declined))]))
                (or effective-index-rows []))
        legal-terminal-exclusions
        (c1-exclusion/field-exclusions
         legal-terminal-rows
         #(get-in observation [:mission-source-sha256-by-target %])
         (mapv :target (:field observation)))
        observation (assoc observation :c1-exclusions legal-terminal-exclusions)
        observation (assoc observation :previous-selection
                           (previous-run/selection-predecessor
                            run-record-dir nil (str (Instant/now))))
        inputs {:giraffe/run-id (.getName ^java.io.File giraffe-dir)
                :giraffe/manifest-sha256 (or (:sha256 run-manifest)
                                             (sha256-of-string (slurp (io/file giraffe-dir "manifest.edn"))))
                :giraffe/run-count run-count
                :giraffe/root (.getCanonicalPath (io/file giraffe-root))
                :makeup/sha256 (or (:makeup/sha256 makeup)
                                   (sha256-hex (io/file makeup-path)))
                :focus (:focus observation)
                :focus/source {:path (.getCanonicalPath focus-file)
                               :as-of (:as-of focus-edn)
                               :note "focus read from --focus-manifest; no reader seat contacted"}
                :focus/manifest-sha256 focus-manifest-sha
                :observation/enumerated-count (count (get-in observation [:field-facts :enumerated]))
                :observation/excluded (vec (:excluded observation))
                :run-history/row-count (count (or effective-index-rows []))
                :c1-exclusion-count (count legal-terminal-exclusions)}]
    (print-lines! (walkthrough/lines {:inputs inputs :selection nil}))
    (println "  … select running (about 19 minutes on a real field)")
    (flush)
    (let [selection (try
                      (outer-select/select makeup (outer-state/read-state
                                                   makeup outer-state/default-state-path)
                                           observation)
                      (catch clojure.lang.ExceptionInfo e
                        (ex-data e)))
          all-lines (walkthrough/lines {:inputs inputs :selection selection})]
      ;; Write first, print second: the lines cost a ~20 minute select, so
      ;; a printing fault must not lose them.
      (spit out (str (pr-str {:schema :wm/selection-walkthrough-v1
                              :as-of decision-as-of
                              :inputs inputs
                              :lines all-lines})
                     "\n"))
      (print-lines! (drop 5 all-lines))
      (println "lines written to" out))))
