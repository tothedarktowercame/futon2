(require '[clojure.java.io :as io]
         '[clojure.pprint :as pp]
         '[clojure.string :as str]
         '[futon2.align.checklist :as checklist])

(def root (System/getProperty "user.dir"))
(def repo-roots (assoc checklist/default-repo-roots "futon2" root))
(def ends checklist/ends)
(defn resolve-pointer [end pointer] (checklist/resolve-pointer repo-roots end pointer))

(def data (checklist/read-checklist (str root "/holes/labs/wm-contract/wm-r-checklist.edn")))

(def args (vec *command-line-args*))
(defn arg-after [flag]
  (let [index (.indexOf args flag)]
    (when (not= -1 index) (nth args (inc index) nil))))

;; --row wm-r/R5 --edn : one row's check as data on stdout, nothing else.
(when-let [row-id (arg-after "--row")]
  (let [id (keyword row-id)
        row (checklist/find-row data id)]
    (pp/pprint (if row
                 (checklist/check-row repo-roots row)
                 {:id id :error :no-such-row}))
    (System/exit 0)))

(def checked (mapv #(checklist/check-row repo-roots %) (:rows data)))

(defn reason [result]
  (case (:status result)
    :changed (str "changed expected=" (:expected result) " found=" (:found result))
    :missing "missing"
    :ambiguous (str "ambiguous count=" (:count result))
    :unreadable (str "unreadable " (:message result))
    :recorded-stale (str "recorded stale: " (:why result))
    :malformed "edge is not a map with :edge"
    (name (:status result))))

(doseq [row checked]
  (println (name (:id row))
           (str/join " "
                     (for [end ends
                           :let [r (get-in row [:states end])]]
                       (str (name end) "=" (name (:state r))
                            (when (= :stale (:state r))
                              (str "[" (str/join ";" (map reason (:bad r))) "]")))))
           (str "done?=" (:done? row))))

(println "rows:" (count checked) "done:" (count (filter :done? checked)))

(defn absolute [repo relative]
  (.getPath (io/file (repo-roots repo) relative)))

(defn org-link [end pointer]
  (case end
    :catalogue (format "[[file:%s::%s][%s]]"
                       (absolute (:repo pointer) (:file pointer))
                       (:title pointer) (:title pointer))
    :lean (let [file (str (str/replace (:module pointer) "." "/") ".lean")]
            (str (format "[[file:%s][%s]]" (absolute (:repo pointer) file) (:module pointer))
                 (case (:verdict (:read-against-click pointer))
                   :matches " (read: matches the click)"
                   :differs " (read: differs from what the click computes)"
                   :no-counterpart " (read: nothing on the click path corresponds)"
                   :old-path " (read: about a path the click does not use)"
                   " (not read against the click)")))
    :clojure (let [resolved (resolve-pointer end pointer)]
               (if (:file resolved)
                 (str (format "[[file:%s::%s][%s/%s]]"
                              (absolute (:repo pointer) (:file resolved))
                              (:var pointer) (:ns pointer) (:var pointer))
                      (let [reach (:reached-from-click pointer)]
                        (case (:verdict reach)
                          :reached ""
                          :conditional (str " (a click reaches it only when: " (:condition reach) ")")
                          :not-reached (str " (no click calls it"
                                            (if-let [r (:replacement reach)]
                                              (str "; on the click path, in part: " r ")")
                                              "; nothing on the click path does this job)"))
                          " (click reach not recorded)")))
                 (str (:ns pointer) "/" (:var pointer) " (does not resolve)")))
    :hazel (format "[[file:%s][%s]]"
                   (absolute "hazel" (str (:room pointer) ".hz")) (:room pointer))
    :arxana (str (:edge pointer))))

(defn org-text []
  (str "#+TITLE: War Machine R-node checklist\n\n"
       "| Row | Catalogue | Lean | Clojure | Hazel | Arxana | Done? |\n"
       "|---+---+---+---+---+---+---|\n"
       (apply str
              (for [row checked]
                (format "| %s | %s | %s | %s | %s | %s | %s |\n"
                        (name (:id row))
                        (name (get-in row [:states :catalogue :state]))
                        (name (get-in row [:states :lean :state]))
                        (name (get-in row [:states :clojure :state]))
                        (name (get-in row [:states :hazel :state]))
                        (name (get-in row [:states :arxana :state]))
                        (if (:done? row) "yes" "no"))))
       "\n"
       (apply str
              (for [row checked]
                (str "* " (name (:id row)) "\n"
                     "- Done :: " (if (:done? row) "yes" "no") "\n"
                     (apply str
                            (for [end ends]
                              (str "- " (str/capitalize (name end)) " :: "
                                   (name (get-in row [:states end :state]))
                                   (when (seq (get row end))
                                     (str " — " (str/join ", " (map #(org-link end %) (get row end)))))
                                   "\n")))
                     "- Todo :: " (if (seq (:todo row))
                                     (str/join "; " (:todo row)) "none") "\n\n")))))

(when-let [path (arg-after "--org")]
  (spit path (org-text))
  (println "org:" path))

;; --json PATH : every row as checked, for readers that are not Clojure (the
;; Cascade Live page). Each pointer is named by what it points at, never by a
;; file and line.
(defn pointer-name [end pointer]
  (case end
    :catalogue (:title pointer)
    :lean (if-let [declaration (:declaration pointer)]
            (str (:module pointer) "/" declaration)
            (:module pointer))
    :clojure (str (:ns pointer) "/" (:var pointer))
    :hazel (:room pointer)
    :arxana (if (map? pointer) (:edge pointer) (str pointer))))

(defn pointer-json [end result]
  (let [pointer (:pointer result)
        reading (when (map? pointer) (:read-against-click pointer))
        reach (when (map? pointer) (:reached-from-click pointer))
        repo (if (= end :hazel) "hazel" (:repo pointer))
        relative (or (:unit-file result) (:file result))
        where (when (and repo relative (:line result) (:end-line result))
                {:file (.getAbsolutePath (io/file (repo-roots repo) relative))
                 :start-line (:line result)
                 :end-line (:end-line result)})]
    (cond-> {:name (pointer-name end pointer)
             :status (name (:status result))}
      where (assoc :where where)
      (and (= end :catalogue) (:text result)) (assoc :text (:text result))
      (:verdict reading) (assoc :reading (name (:verdict reading))
                                :reading-against (:against reading)
                                :reading-note (:note reading))
      (:disposition reading) (assoc :disposition (name (:kind (:disposition reading)))
                                    :disposition-successor (:successor (:disposition reading))
                                    :disposition-reason (:reason (:disposition reading)))
      (and (= end :lean) (:declaration pointer))
      (assoc :declaration (:declaration pointer))
      (:verdict reach) (assoc :reach (name (:verdict reach)))
      (:replacement reach) (assoc :replacement (:replacement reach)
                                  :replacement-does-not-cover (:replacement-does-not-cover reach))
      (:condition reach) (assoc :condition (:condition reach)))))

(when-let [path (arg-after "--json")]
  (require '[cheshire.core :as json] '[clojure.java.shell :as sh])
  (let [generate (resolve 'cheshire.core/generate-string)
        sh (resolve 'clojure.java.shell/sh)
        file "holes/labs/wm-contract/wm-r-checklist.edn"
        commit (str/trim (:out (sh "git" "log" "-1" "--format=%H" "--" file)))
        dirty (not (str/blank? (:out (sh "git" "status" "--porcelain" "--" file))))
        out {:schema "wm/r-checklist-check-v1"
             :checked-at (str (java.time.Instant/now))
             :checklist-commit commit
             :checklist-uncommitted dirty
             :model-decisions (vec (:model-decisions data))
             :rows (vec (for [row checked]
                          {:id (name (:id row))
                           :title (some-> row :catalogue first :title)
                           :required (mapv name (:required row))
                           :done (boolean (:done? row))
                           :todo (vec (:todo row))
                           :ends (into {}
                                       (for [end ends]
                                         [(name end)
                                          {:state (name (get-in row [:states end :state]))
                                           :pointers (mapv #(pointer-json end %)
                                                           (get-in row [:states end :results]))}]))}))}
        tmp (str path ".tmp")]
    (spit tmp (str (generate out {:pretty true}) "\n"))
    (.renameTo (io/file tmp) (io/file path))
    (println "json:" path)))

;; JSON provenance uses clojure.java.shell, whose agent pool otherwise keeps a
;; one-shot script process alive after all output has been written.
(shutdown-agents)
