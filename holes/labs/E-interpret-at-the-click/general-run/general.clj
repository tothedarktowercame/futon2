;; General run of the recruiting step over many missions (E-interpret-at-the-click).
;; PHASE=prompts1 | prompts2 | final ; WORK=<dir> holding sample.json and one dir per target.
(require '[futon2.aif.want-recruitment-reading :as rr] '[futon2.aif.want-cascade :as wc]
         '[futon2.aif.want-cascade-scoring :as ws] '[futon2.aif.mission-hole-wants :as mhw]
         '[futon2.aif.action-identity :as identity] '[cheshire.core :as json]
         '[clojure.java.io :as io] '[clojure.string :as str])
(def work (System/getenv "WORK"))
(def phase (System/getenv "PHASE"))
(def chunk-size (Integer/parseInt (or (System/getenv "CHUNK") "8")))
(def sample (json/parse-string (slurp (str work "/sample.json")) true))
(defn dir [t] (str work "/" t))
(defn slurp? [p] (let [f (io/file p)] (when (.exists f) (slurp f))))
(defn lookup [t]
  (let [req (some-> (slurp? (str (dir t) "/req.json")) (json/parse-string true))
        res (some-> (slurp? (str (dir t) "/res.json")) (json/parse-string true))]
    ;; A mission the search stage did not cover has no candidates to judge. Building
    ;; its judgement prompt anyway shows the reader empty lists, which reads as every
    ;; want being thin and gets a flexiarg drafted for each.
    (when-not (and req res)
      (throw (ex-info "no search results for this mission" {:target t :reason :search-not-run})))
    (zipmap (:queries req) (:results res))))
(defn opts
  ([m text] (opts m text (slurp? (str (dir (:target m)) "/raw1.txt"))
                       (or (slurp? (str (dir (:target m)) "/job1.json"))
                           (slurp? (str (dir (:target m)) "/job1-1.json")))))
  ([{:keys [target path]} text raw1 meta1-text]
  (let [found (when (not= phase "prompts1") (lookup target))
        meta1 (some-> meta1-text (json/parse-string true))]
    {:target target :mission-text text
     :source {:path path :sha256 (identity/sha256 text)}
     :library-commit (System/getenv "LIBRARY_COMMIT")
     :reader-seat (or (:seat meta1) "unknown")
     :search-fn (fn [q _] (mapv #(select-keys % [:pattern :because :score :pool]) (get found q [])))
     :statements-raw-replies [(or raw1 "")]
     :statements-job-ids [(:job-id meta1)]})))
(defn open-rows [target text]
  (filterv #(= :open (:stated %)) (mhw/checkbox-rows target text)))
(defn chunks [rows] (mapv vec (partition-all chunk-size rows)))
(defn chunked? [rows] (< chunk-size (count rows)))
(defn clear-chunk-prompts! [target n]
  (doseq [f (or (.listFiles (io/file (dir target))) (make-array java.io.File 0))
          :when (re-matches (re-pattern (str "prompt" n "-[0-9]+[.]md")) (.getName f))]
    (io/delete-file f true)))
(defn chunk-view
  "Keep line numbers stable while hiding other open rows from read-recruitment!."
  [text rows]
  (let [keep (set (map :line rows))]
    (->> (str/split-lines text)
         (map-indexed (fn [i line]
                        ;; Same pattern as mhw/checkbox-rows, so a row written "* [ ]"
                        ;; or with two spaces is hidden too.
                        (if (and (re-find #"^[-*]\s+\[\s\]\s+\S" line) (not (keep (inc i))))
                          (str/replace-first line #"^([-*]\s+)\[\s\]" "$1[x]") line)))
         (str/join "\n"))))
;; D13: a mission too large to put in a prompt is read from disk by a work-mode
;; seat. The prompt names the file instead of carrying its text; run.py sees the
;; marker line, sends in work mode and asks for the answer as a file.
(def large-bytes (parse-long (or (System/getenv "LARGE_MISSION_BYTES") "300000")))
(defn statements-prompt* [target path text rows]
  (if (> (count (.getBytes ^String text "UTF-8")) large-bytes)
    (str/replace (rr/statements-prompt target "" rows)
                 "MISSION TEXT (1-BASED LINES):\n1: "
                 (str "MISSION FILE (READ IT YOURSELF): " path "\n"
                      "The mission is too large to include here. Open that file read-only. "
                      "Line numbers in `cite` are its 1-based line numbers (`cat -n` shows them), "
                      "and every quote must be verbatim from it."))
    (rr/statements-prompt target text rows)))
(doseq [{:keys [target path] :as m} sample]
  (try
    (let [text (slurp path)]
      (.mkdirs (io/file (dir target)))
      (case phase
        "prompts1"
        (let [rows (open-rows target text) parts (chunks rows)]
          (clear-chunk-prompts! target 1)
          (if (chunked? rows)
            (do (io/delete-file (str (dir target) "/prompt1.md") true)
                (doseq [[i part] (map-indexed vector parts)]
                  (spit (str (dir target) "/prompt1-" (inc i) ".md")
                        (statements-prompt* target path text
                                              (mapv #(select-keys % [:line :text]) part)))))
            (spit (str (dir target) "/prompt1.md")
                  (statements-prompt* target path text
                                        (mapv #(select-keys % [:line :text]) rows)))))
        "prompts2"
        (let [rows (open-rows target text) parts (chunks rows)]
          (clear-chunk-prompts! target 2)
          (if (chunked? rows)
            (do (io/delete-file (str (dir target) "/prompt2.md") true)
                (doseq [[i part] (map-indexed vector parts)
                        :let [k (inc i) p (str (dir target) "/prompt2-" k ".md")
                              raw (slurp? (str (dir target) "/raw1-" k ".txt"))
                              meta (slurp? (str (dir target) "/job1-" k ".json"))]
                        :when raw]
                  (io/delete-file p true)
                  (rr/read-recruitment!
                   (assoc (opts m (chunk-view text part) raw meta)
                          :manifest-dir (str (dir target) "/tmp-" k)
                          :reader-contact (fn [req]
                                            (spit p (:prompt req))
                                            {:state :not-contacted})))))
            (let [p (str (dir target) "/prompt2.md")]
              (io/delete-file p true)
              (rr/read-recruitment!
               (assoc (opts m text) :manifest-dir (str (dir target) "/tmp")
                      :reader-contact (fn [req]
                                        (spit p (:prompt req))
                                        {:state :not-contacted}))))))
        "final"
        (let [meta2 (some-> (or (slurp? (str (dir target) "/job2.json"))
                                (slurp? (str (dir target) "/job2-1.json")))
                            (json/parse-string true))
              raw2 (slurp? (str (dir target) "/raw2.txt"))
              pin (rr/read-recruitment!
                   (cond-> (assoc (opts m text) :manifest-dir (System/getenv "MANIFEST_DIR")
                                  :proposals-dir (System/getenv "PROPOSALS_DIR"))
                     raw2 (assoc :judgement-raw-reply raw2 :judgement-job-id (:job-id meta2))
                     (not raw2) (assoc :reader-contact (fn [_] {:state :not-contacted}))))]
          (spit (str (dir target) "/pin.edn") (pr-str (select-keys pin [:path :sha256]))))))
    (catch Throwable e
      (spit (str (dir target) "/error-" phase ".txt") (str (.getMessage e) "\n" (pr-str (ex-data e)))))))
(when (= phase "final")
  (let [per (for [{:keys [target]} sample
                  :let [pin (some-> (slurp? (str (dir target) "/pin.edn")) read-string)
                        m (when pin (read-string (slurp (:path pin))))
                        record (:record m)
                        cs (when record (wc/cascades record (:candidates m)))]]
              {:target target :manifest (:path pin)
               :open-rows (count (filter #(= :open (:stated %)) (mhw/checkbox-rows target (slurp (:path (first (filter #(= target (:target %)) sample)))))))
               :statements-kept (count (get-in m [:statements :kept]))
               :statements-dropped (count (get-in m [:statements :dropped]))
               :statements-status (get-in m [:statements :status])
               :judgement-status (get-in m [:judgement :status]) :judgement-reason (get-in m [:judgement :reason])
               :entries-dropped (frequencies (map :why (get-in m [:judgement :dropped])))
               :wants (count (:wants record))
               :recruited (count (mapcat :recruited (:wants record)))
               :strong (count (filter #(= "strong" (:judgement %)) (mapcat :recruited (:wants record))))
               :relations (frequencies (map :relation (mapcat :recruited (:wants record))))
               :proposed (count (filter #(= "proposed" (get-in % [:pool :value])) (mapcat :nodes (:cascades cs))))
               :thin (count (filter :thin (:wants record)))
               :drafted (count (filter #(and (map? (:drafted %)) (:id (:drafted %)) (not (:status (:drafted %)))) (:wants record)))
               :proposals-written (count (:proposals-written m))
               :cascades cs})
        all (vec (mapcat (fn [p] (map #(assoc % :target (:target p) :id (:id %)) (get-in p [:cascades :cascades]))) per))
        ;; one comparison over every cascade of every mission: tokens carry their own target
        scored (when (seq all)
                 (ws/compare-cascades {:target "general-run" :mission-sha256 "general-run" :cascades all} {} {}))]
    (spit (str work "/summary.edn")
          (pr-str {:per (mapv #(-> % (assoc :cascade-count (count (get-in % [:cascades :cascades]))
                                           :cascade-sizes (mapv (fn [c] [(count (:wants c)) (count (:nodes c))]) (get-in % [:cascades :cascades]))
                                           :unserved (count (get-in % [:cascades :unserved])))
                                     (dissoc :cascades)) per)
                   :scored (if (vector? scored)
                             (mapv #(-> (select-keys % [:cascade-id :G-efe :rank])
                                        (assoc :want-term (get-in % [:certificate :steps 0 :want-term])
                                               :novelty (get-in % [:certificate :g-terms :expected-information-gain]))) scored)
                             scored)}))))
(shutdown-agents)
