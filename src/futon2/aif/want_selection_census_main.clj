(ns futon2.aif.want-selection-census-main
  "Warm the want-selection census cache out of process:

    clojure -M -m futon2.aif.want-selection-census-main <dir> <cache-file>

  Runs the census of DIR with no byte limit, which writes CACHE-FILE, and
  prints status, counts, digest and wall time. It makes no certificate."
  (:require [futon2.aif.want-selection-census :as census]))

(defn run
  "The census summary for DIR with CACHE-FILE, as data."
  [dir cache-file]
  (let [t0 (System/nanoTime)
        c (census/census dir {:cache-file cache-file :max-uncached-bytes Long/MAX_VALUE})
        ms (quot (- (System/nanoTime) t0) 1000000)]
    {:status (:status c)
     :reason (:reason c)
     :records (:records c)
     :selections (count (:selections c))
     :not-selections (count (:not-selections c))
     :unreadable (count (:unreadable c))
     :unattributed (count (:unattributed c))
     :digest (:digest c)
     :cache (:cache c)
     :wall-ms ms}))

(defn -main [& args]
  (if (not= 2 (count args))
    (do (binding [*out* *err*]
          (println "usage: want-selection-census-main <dir> <cache-file>"))
        (System/exit 2))
    (let [summary (apply run args)]
      (prn summary)
      (shutdown-agents)
      (System/exit (if (= :complete (:status summary)) 0 1)))))
