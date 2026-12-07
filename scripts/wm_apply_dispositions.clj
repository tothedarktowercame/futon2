;; Record a disposition on Lean pointers whose reading is not :matches.
;;
;;   clojure -M scripts/wm_apply_dispositions.clj DISPOSITIONS.edn
;;
;; DISPOSITIONS.edn is a vector of
;;   {:row "R6" :name "<module>.<declaration> or a dotted suffix of it"
;;    :disposition {:kind :superseded-by | :restate | :clojure-gap |
;;                        :not-on-click-by-design | :dead | :option
;;                  :successor "..." :reason "..." :detail "..." :audit "..."}}
;; The disposition is merged into any disposition already under the pointer's
;; :read-against-click (given keys replace, other keys stay). It does
;; not change the verdict: a pointer with a disposition still does not match.
;; Every entry must name exactly one non-matching pointer of its row, or
;; nothing is written.
(require '[clojure.edn :as edn]
         '[clojure.pprint :as pp]
         '[clojure.string :as str])

(def checklist-path "holes/labs/wm-contract/wm-r-checklist.edn")
(def kinds #{:superseded-by :restate :clojure-gap :not-on-click-by-design :dead :option})

(defn- full-name [p]
  (if (:declaration p) (str (:module p) "." (:declaration p)) (:module p)))

(defn- names? [p n]
  (let [f (full-name p)] (or (= f n) (str/ends-with? f (str "." n)))))

(let [[path] *command-line-args*
      entries (edn/read-string (slurp path))
      checklist (edn/read-string (slurp checklist-path))
      by-row (group-by #(keyword "wm-r" (:row %)) entries)
      problems (atom [])
      rows (mapv
            (fn [row]
              (if-let [es (by-row (:id row))]
                (reduce
                 (fn [row e]
                   (let [hits (keep-indexed
                               (fn [i p] (when (and (names? p (:name e))
                                                    (not= :matches (get-in p [:read-against-click :verdict])))
                                           i))
                               (:lean row))
                         d (into {} (remove (comp nil? val)) (:disposition e))]
                     (cond
                       (not (kinds (:kind d)))
                       (do (swap! problems conj [:bad-kind e]) row)
                       (not= 1 (count hits))
                       (do (swap! problems conj [:hits (count hits) (:row e) (:name e)]) row)
                       :else
                       (update-in row [:lean (first hits) :read-against-click :disposition] merge d))))
                 row es)
                row))
            (:rows checklist))
      unknown (remove (set (map :id (:rows checklist))) (keys by-row))]
  (when (seq unknown) (swap! problems conj [:no-such-row unknown]))
  (if (seq @problems)
    (do (doseq [p @problems] (println "REFUSED" (pr-str p))) (System/exit 1))
    (do (spit checklist-path (with-out-str (pp/pprint (assoc checklist :rows rows))))
        (println "recorded" (count entries) "dispositions"))))
(shutdown-agents)
