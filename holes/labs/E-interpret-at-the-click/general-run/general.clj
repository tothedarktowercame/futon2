;; General run of the recruiting step over many missions (E-interpret-at-the-click).
;; PHASE=prompts1 | prompts2 | final ; WORK=<dir> holding sample.json and one dir per target.
(require '[futon2.aif.want-recruitment-reading :as rr] '[futon2.aif.concern-reading :as cr]
         '[futon2.aif.want-cascade :as wc]
         '[futon2.aif.want-cascade-scoring :as ws] '[futon2.aif.mission-hole-wants :as mhw]
         '[futon2.aif.action-identity :as identity] '[cheshire.core :as json]
         '[clojure.java.io :as io] '[clojure.string :as str])
(def work (System/getenv "WORK"))
(def phase (System/getenv "PHASE"))
(def chunk-size (Integer/parseInt (or (System/getenv "CHUNK") "8")))
(def readings (Integer/parseInt (or (System/getenv "READINGS") "1")))
(def concern-dir (or (System/getenv "CONCERN_DIR")
                     (str (System/getProperty "user.home")
                          "/storage/cascade-live/concern-graphs/general-run-concern")))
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
  ([m text]
   (let [target (:target m) raw-a (slurp? (str (dir target) "/raw1.txt"))
         raw-b (when (= 2 readings) (slurp? (str (dir target) "/raw1b.txt")))
         meta-a (or (slurp? (str (dir target) "/job1.json"))
                    (slurp? (str (dir target) "/job1-1.json")))
         meta-b (when (= 2 readings)
                  (or (slurp? (str (dir target) "/job1b.json"))
                      (slurp? (str (dir target) "/job1b-1.json"))))]
     (when (and (= 2 readings) (not raw-b))
       (throw (ex-info "second statements reading missing"
                       {:target target :reason :second-statements-missing})))
     (opts m text (cond-> [raw-a] (= 2 readings) (conj raw-b))
           (cond-> [meta-a] (= 2 readings) (conj meta-b)))))
  ([{:keys [target path]} text raw1 meta1-text]
  (let [found (when (not= phase "prompts1") (lookup target))
        raws (if (vector? raw1) raw1 [raw1])
        meta-texts (if (vector? meta1-text) meta1-text [meta1-text])
        metas (mapv #(some-> % (json/parse-string true)) meta-texts)
        meta1 (first metas)]
    {:target target :mission-text text
     :source {:path path :sha256 (identity/sha256 text)}
     :library-commit (System/getenv "LIBRARY_COMMIT")
     :reader-seat (or (:seat meta1) "unknown")
     :search-fn (fn [q _] (mapv #(select-keys % [:pattern :because :score :pool]) (get found q [])))
     :statements-raw-replies (mapv #(or % "") raws)
     :statements-job-ids (mapv :job-id metas)})))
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
(defn job-seat
  "The one seat that read TARGET at STAGE on SIDE, or :several when a chunked
   mission's chunks went to different seats (the per-seat table then leaves
   that mission out, since its counts cannot be given to one seat)."
  [target stage side]
  (let [one (some-> (slurp? (str (dir target) "/job" stage side ".json")) (json/parse-string true) :seat)
        chunked (->> (.listFiles (io/file (dir target)))
                     (keep #(when (re-matches (re-pattern (str "job" stage side "-\\d+\\.json")) (.getName %))
                              (:seat (json/parse-string (slurp %) true))))
                     distinct vec)]
    (cond one one
          (= 1 (count chunked)) (first chunked)
          (seq chunked) :several)))
(defn agreement [target record-a record-b]
  (let [recruits (fn [record]
                   (into {} (for [w (:wants record) r (:recruited w)]
                              [[(:row w) (:pattern r)]
                               {:relation (:relation r) :strength (:judgement r)}])))
        a (recruits record-a) b (recruits record-b)
        recruit-keys (sort (into (set (keys a)) (keys b)))
        thin-a (into {} (map (juxt :row #(boolean (:thin %))) (:wants record-a)))
        thin-b (into {} (map (juxt :row #(boolean (:thin %))) (:wants record-b)))
        rows (sort (into (set (keys thin-a)) (keys thin-b)))]
    {:target target
     :seats {:statements [(job-seat target 1 "") (job-seat target 1 "b")]
             :judgement [(job-seat target 2 "") (job-seat target 2 "b")]}
     :recruits (mapv (fn [[row pattern]] {:row row :pattern pattern
                                          :a (a [row pattern]) :b (b [row pattern])})
                     recruit-keys)
     :rows (mapv (fn [row] {:row row :thin-a (get thin-a row false)
                            :thin-b (get thin-b row false)}) rows)}))
(doseq [{:keys [target path] :as m} sample]
  (try
    (let [text (slurp path)]
      (.mkdirs (io/file (dir target)))
      (case phase
        "prompts-concern"
        (let [p (str (dir target) "/promptC.md")]
          (when-not (.exists (io/file p))
            (spit p (cr/concern-prompt target text))))
        "concern-final"
        (when-let [raw (slurp? (str (dir target) "/rawC.txt"))]
          (let [meta (some-> (slurp? (str (dir target) "/jobC.json"))
                             (json/parse-string true))
                pin (cr/read-concern!
                     {:target target :mission-text text
                      :source {:path path :sha256 (identity/sha256 text)}
                      :reader-seat (or (:seat meta) "unknown")
                      :reader-job-id (:job-id meta)
                      :reader-raw-reply raw :manifest-dir concern-dir})]
            (spit (str (dir target) "/concern-pin.edn")
                  (pr-str (select-keys pin [:path :sha256])))))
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
                              raw-b (when (= 2 readings) (slurp? (str (dir target) "/raw1b-" k ".txt")))
                              meta (slurp? (str (dir target) "/job1-" k ".json"))
                              meta-b (when (= 2 readings) (slurp? (str (dir target) "/job1b-" k ".json")))]
                        :when raw]
                  (when (and (= 2 readings) (not raw-b))
                    (throw (ex-info "second chunk statements reading missing"
                                    {:target target :chunk k :reason :second-statements-missing})))
                  (io/delete-file p true)
                  (rr/read-recruitment!
                   (assoc (opts m (chunk-view text part)
                                (cond-> [raw] (= 2 readings) (conj raw-b))
                                (cond-> [meta] (= 2 readings) (conj meta-b)))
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
        "summary" nil
        "final"
        (let [meta2 (some-> (or (slurp? (str (dir target) "/job2.json"))
                                (slurp? (str (dir target) "/job2-1.json")))
                            (json/parse-string true))
              raw2 (slurp? (str (dir target) "/raw2.txt"))
              raw2b (when (= 2 readings) (slurp? (str (dir target) "/raw2b.txt")))
              pin (rr/read-recruitment!
                   (cond-> (assoc (opts m text) :manifest-dir (System/getenv "MANIFEST_DIR")
                                  :proposals-dir (System/getenv "PROPOSALS_DIR"))
                     raw2 (assoc :judgement-raw-reply raw2 :judgement-job-id (:job-id meta2))
                     (not raw2) (assoc :reader-contact (fn [_] {:state :not-contacted}))))]
          (spit (str (dir target) "/pin.edn") (pr-str (select-keys pin [:path :sha256])))
          (when (= 2 readings)
            (when-not raw2b
              (throw (ex-info "second judgement reading missing"
                              {:target target :reason :second-judgement-missing})))
            (let [meta2b (some-> (or (slurp? (str (dir target) "/job2b.json"))
                                     (slurp? (str (dir target) "/job2b-1.json")))
                                 (json/parse-string true))
                  pin-b (rr/read-recruitment!
                         (assoc (opts m text) :manifest-dir (str (dir target) "/tmp-b")
                                :judgement-raw-reply raw2b
                                :judgement-job-id (:job-id meta2b)))
                  result (agreement target (get-in pin [:manifest :record])
                                    (get-in pin-b [:manifest :record]))]
              (spit (str (dir target) "/agreement.edn") (pr-str result)))))))
    (catch Throwable e
      (spit (str (dir target) "/error-" phase ".txt") (str (.getMessage e) "\n" (pr-str (ex-data e)))))))
(when (= phase "concern-final")
  (let [per (mapv
             (fn [{:keys [target]}]
               (let [pin (some-> (slurp? (str (dir target) "/concern-pin.edn")) read-string)
                     manifest (when pin (read-string (slurp (:path pin))))
                     statement (get-in manifest [:record :statement])
                     serves (:serves statement)
                     usable? (and (map? serves) (string? (:token serves)))]
                 {:target target
                  :primary (when usable? (:token serves))
                  :secondary (mapv :token (:also-serves statement))
                  :lacks (mapv :token (:lacks statement))
                  :statement-status (if (:status statement) (:status statement)
                                        (if usable? :present :absent))}))
             sample)]
    (spit (str work "/concern-summary.edn")
          (pr-str {:per per
                   :primary-frequencies (frequencies (keep :primary per))
                   :no-usable-serves (mapv :target (remove :primary per))}))))
(def score-max-nodes (parse-long (or (System/getenv "SCORE_MAX_NODES") "16")))
;; PHASE=summary rebuilds summary.edn from the pins without reading any reply again.
(when (#{"final" "summary"} phase)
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
        ;; The scorer enumerates every subset of a cascade's units, so its cost
        ;; doubles with each unit: the 171-mission run died of heap exhaustion in
        ;; cascade-model-manifest/powerset (2026-12-03). Cascades over
        ;; SCORE_MAX_NODES are listed unscored instead.
        too-large (filterv #(> (count (:nodes %)) score-max-nodes) all)
        scorable (filterv #(<= (count (:nodes %)) score-max-nodes) all)
        scored (when (seq scorable)
                 (ws/compare-cascades {:target "general-run" :mission-sha256 "general-run" :cascades scorable} {} {}))]
    (spit (str work "/summary.edn")
          (pr-str {:per (mapv #(-> % (assoc :cascade-count (count (get-in % [:cascades :cascades]))
                                           :cascade-sizes (mapv (fn [c] [(count (:wants c)) (count (:nodes c))]) (get-in % [:cascades :cascades]))
                                           :unserved (count (get-in % [:cascades :unserved])))
                                     (dissoc :cascades)) per)
                   :score-max-nodes score-max-nodes
                   :unscored-too-large (mapv (fn [c] {:cascade-id (:id c) :target (:target c) :nodes (count (:nodes c))}) too-large)
                   :scored (if (vector? scored)
                             (mapv #(-> (select-keys % [:cascade-id :G-efe :rank])
                                        (assoc :want-term (get-in % [:certificate :steps 0 :want-term])
                                               :novelty (get-in % [:certificate :g-terms :expected-information-gain]))) scored)
                             scored)}))))
(when (and (= phase "final") (= 2 readings))
  (let [agreements (vec (keep #(some-> (slurp? (str (dir (:target %)) "/agreement.edn")) read-string) sample))
        recruits (mapcat :recruits agreements)
        rows (mapcat :rows agreements)
        seat-table
        (reduce
         (fn [table agreement]
           (reduce
            (fn [t [side suffix]]
              (if-let [seat (let [x (get-in agreement [:seats :judgement suffix])] (when (string? x) x))]
                (let [rs (keep side (:recruits agreement)) ws (:rows agreement)]
                  (-> t
                      (update-in [seat :judged] (fnil + 0) (count rs))
                      (update-in [seat :strong] (fnil + 0)
                                 (count (filter #(= "strong" (:strength %)) rs)))
                      (update-in [seat :thin-rows] (fnil + 0)
                                 (count (filter #(get % (if (= side :a) :thin-a :thin-b)) ws)))
                      (update-in [seat :rows] (fnil + 0) (count ws))))
                t))
            table [[:a 0] [:b 1]]))
         {} agreements)]
    (spit (str work "/agreement-summary.edn")
          (pr-str {:recruits (frequencies (map #(vector (get-in % [:a :strength])
                                                          (get-in % [:b :strength])) recruits))
                   :rows (frequencies (map #(vector (:thin-a %) (:thin-b %)) rows))
                   :missions (count agreements)
                   :missions-without-agreement (- (count sample) (count agreements))
                   :per-seat seat-table}))))
(shutdown-agents)
