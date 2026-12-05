(require '[clojure.edn :as edn]
         '[futon2.align.tex-paragraph-pointer :as paragraph]
         '[futon2.align.var-pointer :as var-pointer])

(let [root (System/getProperty "user.dir")
      ;; Repoint a moved checkout here; ledger records remain repository-relative.
      repo-roots {"futon2" root "p4ng" "/home/joe/code/p4ng"}
      census (edn/read-string (slurp (str root "/holes/labs/wm-contract/noun-census.edn")))
      results (mapcat
               (fn [node]
                 (let [implementation (:implementation node)
                       catalogue (:catalogue node)
                       implementation-pointer (:pointer implementation)
                       catalogue-pointer (:pointer catalogue)]
                   [[(:node node) :implementation (boolean implementation-pointer)
                     (if implementation-pointer
                       (var-pointer/resolve-var
                        {:repo-root (repo-roots (:repo implementation-pointer))
                         :ns (:ns implementation-pointer) :var (:var implementation-pointer)
                         :unit-sha256 (:unit-sha256 implementation-pointer)})
                       (:pointer-finding implementation))]
                    [(:node node) :catalogue (boolean catalogue-pointer)
                     (if catalogue-pointer
                       (paragraph/resolve-paragraph
                        {:repo-root (repo-roots (:repo catalogue-pointer))
                         :file (:file catalogue-pointer) :title (:title catalogue-pointer)
                         :unit-sha256 (:unit-sha256 catalogue-pointer)})
                       (:pointer-finding catalogue))]]))
               (:nodes census))
      findings (filterv (fn [[_ _ pointer? _]] (not pointer?)) results)
      bad (filterv (fn [[_ _ pointer? result]]
                     (and pointer? (not= :ok (:status result))))
                   results)]
  (doseq [[node kind _ result] results]
    (println node (name kind) (pr-str (dissoc result :ns :var :title))))
  (println "known findings:" (count findings))
  (when (seq bad)
    (binding [*out* *err*]
      (println "noun-census pointer refusals:"
               (pr-str (mapv (fn [[node kind _ _]] [node kind]) bad))))
    (System/exit 1)))
