(require '[clojure.edn :as edn]
         '[futon2.align.var-pointer :as pointer])

(let [root (System/getProperty "user.dir")
      ledger (edn/read-string (slurp (str root "/holes/labs/wm-contract/wm-click-acts.edn")))
      results (mapv (fn [row]
                      [(:act/id row)
                       (pointer/resolve-var
                        (-> (:emitted-at row)
                            (assoc :repo-root root :var (get-in row [:emitted-at :fn]))))])
                    (:acts ledger))
      bad (remove #(= :ok (get-in % [1 :status])) results)]
  (doseq [[id result] results]
    (println (name id) (pr-str (dissoc result :ns :var))))
  (when (seq bad)
    (binding [*out* *err*]
      (println "click-act pointer refusals:" (pr-str (mapv first bad))))
    (System/exit 1)))
