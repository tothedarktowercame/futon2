;; Test step over a general run: one reader prompt per cascade, then checked records and a rescoring.
;; PHASE=prompts3 | final3 ; WORK=<dir> as for general.clj (needs each target's pin.edn).
;; Prompts are prompt3-<k>.md, replies raw3-<k>.txt, k = position of the cascade in the mission.
(require '[futon2.aif.want-cascade :as wc] '[futon2.aif.want-cascade-scoring :as ws]
         '[futon2.aif.want-cascade-testing :as wt] '[futon2.aif.action-identity :as identity]
         '[cheshire.core :as json] '[clojure.java.io :as io])
(def work (System/getenv "WORK"))
(def phase (System/getenv "PHASE"))
(def roots [(or (System/getenv "EVIDENCE_ROOT") "/home/joe/code")])
(def sample (json/parse-string (slurp (str work "/sample.json")) true))
(defn dir [t] (str work "/" t))
(defn slurp? [p] (let [f (io/file p)] (when (.exists f) (slurp f))))
(defn mission-cascades [target]
  (when-let [pin (some-> (slurp? (str (dir target) "/pin.edn")) read-string)]
    (let [m (read-string (slurp (:path pin)))]
      (when (:record m)
        {:manifest (:path pin)
         :cascades (mapv #(assoc % :target target)
                         (:cascades (wc/cascades (:record m) (:candidates m))))}))))
(def per
  (vec (for [{:keys [target path]} sample :let [mc (mission-cascades target)] :when mc]
         (assoc mc :target target :path path))))
(case phase
  "prompts3"
  (doseq [{:keys [target path cascades]} per]
    (doseq [f (.listFiles (io/file (dir target))) :when (re-matches #"prompt3-[0-9]+[.]md" (.getName f))]
      (io/delete-file f true))
    (doseq [[i c] (map-indexed vector cascades)]
      (spit (str (dir target) "/prompt3-" (inc i) ".md") (wt/test-prompt target c path))))
  "final3"
  (let [checked
        (vec (for [{:keys [target path cascades manifest]} per
                   [i c] (map-indexed vector cascades)
                   :let [raw (slurp? (str (dir target) "/raw3-" (inc i) ".txt"))
                         job (some-> (slurp? (str (dir target) "/job3-" (inc i) ".json")) (json/parse-string true))]]
               (merge {:target target :cascade-id (:id c) :nodes (count (:nodes c)) :recruitment-manifest manifest
                       :job-id (:job-id job) :reader-seat (:seat job)}
                      (if raw
                        (assoc (wt/check-test-reply c raw {:mission-path path :allowed-roots roots})
                               :raw-sha256 (identity/sha256 raw))
                        {:kept [] :dropped [] :status :no-reply}))))
        history (wt/test-history checked)
        all (vec (mapcat :cascades per))
        score (fn [h] (let [r (ws/compare-cascades {:target "general-run" :mission-sha256 "general-run" :cascades all} h {})]
                        (if (vector? r)
                          (mapv #(select-keys % [:cascade-id :G-efe :rank]) r)
                          {:refused (select-keys r [:status :reason])})))
        out {:schema :wm/cascade-tests-v2 :outcome-rule :derived-from-in-effect-and-predicted :mode :record-only :evidence-roots roots
             :tests checked :history history
             :scored-without-history (score {}) :scored-with-history (score history)}
        dest (str (or (System/getenv "MANIFEST_DIR") work) "/tests-" (subs (identity/sha256 (pr-str checked)) 0, 16) ".edn")]
    (io/make-parents dest)
    (spit dest (pr-str out))
    (spit (str work "/tests-pin.edn") (pr-str {:path dest}))
    (let [kept (mapcat :kept checked) dropped (mapcat :dropped checked)]
      (println "tests:" (count checked) "cascades," (count (filter #(= :no-reply (:status %)) checked)) "no reply,"
               (count (filter #(= :unparseable (:status %)) checked)) "unparseable")
      (println "kept" (frequencies (map :outcome kept)) "dropped" (frequencies (map :reason dropped)))
      (println "observations" (frequencies (map (juxt :in-effect :predicted) kept)))
      (println "patterns with history" (count history) "record" dest))))
