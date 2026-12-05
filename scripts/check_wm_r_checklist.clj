(require '[clojure.edn :as edn]
         '[clojure.java.io :as io]
         '[clojure.string :as str]
         '[futon2.align.module-pointer :as module]
         '[futon2.align.tex-paragraph-pointer :as paragraph]
         '[futon2.align.var-pointer :as var-pointer])

(def root (System/getProperty "user.dir"))
;; A moved checkout is repointed here; the ledger remains repository-relative.
(def repo-roots
  {"futon2" root
   "mathlib4" "/home/joe/code/mathlib4"
   "p4ng" "/home/joe/code/p4ng"
   "hazel" "/home/joe/hazel/demo"})

(def checklist
  (edn/read-string (slurp (str root "/holes/labs/wm-contract/wm-r-checklist.edn"))))

(defn resolve-pointer [end pointer]
  (case end
    :catalogue (paragraph/resolve-paragraph
                (assoc pointer :repo-root (repo-roots (:repo pointer))))
    :lean (module/resolve-module
           (assoc pointer :repo-root (repo-roots (:repo pointer))))
    :clojure (var-pointer/resolve-var
              (assoc pointer :repo-root (repo-roots (:repo pointer))))
    :hazel (module/resolve-room
            (assoc pointer :repo-root (repo-roots "hazel")))
    ;; The store is not read here. An edge is as fresh as the row records it:
    ;; :recorded-state :stale reads stale; anything else reads ok.
    :arxana (if (= :stale (:recorded-state pointer))
              {:status :recorded-stale :edge (:edge pointer) :why (:why pointer)}
              {:status :ok :edge (:edge pointer)})))

(def ends [:catalogue :lean :clojure :hazel :arxana])

(defn end-result [row end]
  (let [pointers (get row end)
        results (mapv #(resolve-pointer end %) pointers)
        bad (filterv #(not= :ok (:status %)) results)]
    (cond
      (empty? pointers) {:state :absent :results []}
      (seq bad) {:state :stale :results results :bad bad}
      :else {:state :present :results results})))

(defn checked-row [row]
  (let [states (into {} (map (fn [end] [end (end-result row end)]) ends))]
    (assoc row :states states
           :done? (every? #(= :present (get-in states [% :state])) (:required row)))))

(def checked (mapv checked-row (:rows checklist)))

(defn reason [result]
  (case (:status result)
    :changed (str "changed expected=" (:expected result) " found=" (:found result))
    :missing "missing"
    :ambiguous (str "ambiguous count=" (:count result))
    :unreadable (str "unreadable " (:message result))
    :recorded-stale (str "recorded stale: " (:why result))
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
            (format "[[file:%s][%s]]" (absolute (:repo pointer) file) (:module pointer)))
    :clojure (let [resolved (resolve-pointer end pointer)]
               (if (:file resolved)
                 (format "[[file:%s::%s][%s/%s]]"
                         (absolute (:repo pointer) (:file resolved))
                         (:var pointer) (:ns pointer) (:var pointer))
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

(when-let [index (.indexOf (vec *command-line-args*) "--org")]
  (when (not= -1 index)
    (let [path (nth *command-line-args* (inc index) nil)]
      (when-not path (throw (ex-info "--org requires PATH" {})))
      (spit path (org-text))
      (println "org:" path))))
