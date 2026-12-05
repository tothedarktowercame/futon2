(require '[clojure.edn :as edn]
         '[futon2.align.var-pointer :as pointer])

(let [root (System/getProperty "user.dir")
      census (edn/read-string (slurp (str root "/holes/labs/wm-contract/noun-census.edn")))
      results (mapv (fn [node]
                      (let [implementation (:implementation node)]
                        (if-let [p (:pointer implementation)]
                          [(:node node)
                           (pointer/resolve-var
                            {:repo-root root :ns (:ns p) :var (:var p)
                             :unit-sha256 (:unit-sha256 p)})]
                          [(:node node) (:pointer-finding implementation)])))
                    (:nodes census))
      pointer? (into {} (map (juxt :node #(boolean (get-in % [:implementation :pointer])))
                             (:nodes census)))
      findings (filterv (fn [[node _]] (not (pointer? node))) results)
      bad (filterv (fn [[node result]]
                     (and (pointer? node) (not= :ok (:status result))))
                   results)]
  (doseq [[node result] results]
    (println node (pr-str (dissoc result :ns :var))))
  (println "known findings:" (count findings))
  (when (seq bad)
    (binding [*out* *err*]
      (println "noun-census pointer refusals:" (pr-str (mapv first bad))))
    (System/exit 1)))
