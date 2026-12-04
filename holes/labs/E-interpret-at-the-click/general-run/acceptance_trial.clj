;; D1 trial: the want term under acceptance per row, over the pinned cascades of the work
;; directories given in DIRS (colon-separated; a later directory stands for a mission in two).
;;   DIRS=/tmp/c27/general/full:/tmp/c27/general/reask clojure -M -e '(load-file "holes/labs/E-interpret-at-the-click/general-run/acceptance_trial.clj")'
(require '[clojure.string :as str] '[clojure.java.io :as io]
         '[futon2.aif.want-cascade :as wc]
         '[futon2.aif.want-cascade-acceptance :as acc])
(let [dirs (str/split (System/getenv "DIRS") #":")
      pins (reduce (fn [m d] (reduce (fn [m f] (assoc m (.getName (.getParentFile f)) f)) m
                                     (filter #(= "pin.edn" (.getName %)) (file-seq (io/file d)))))
                   {} dirs)
      cascades (vec (for [[target f] pins
                          :let [m (read-string (slurp (:path (read-string (slurp f)))))]
                          :when (:record m)
                          c (:cascades (wc/cascades (:record m) (:candidates m)))]
                      (assoc c :id (str target "#" (:id c)))))
      scored (mapv #(acc/score % {}) cascades)
      ok (remove :refusal scored)
      by (fn [k] (into (sorted-map) (map (fn [[n xs]] [n {:n (count xs) :G-min (apply min (map :G xs)) :G-max (apply max (map :G xs))}])) (group-by k ok)))]
  (println {:missions (count pins) :cascades (count cascades) :scored (count ok) :refused (mapv (juxt :cascade-id :rows) (filter :refusal scored))
            :distinct-G (count (distinct (map :G ok)))
            :shared-regularities (count (filter #(< (:regularities %) (:recruits %)) ok))})
  (println "by rows" (by :rows))
  (println "by regularities" (by :regularities))
  ;; the same cascades at a horizon of H tests, tested in acc/test-order
  (doseq [h [1 2 3 5 8 13]]
    (let [at (sort-by :G (mapv #(acc/score-at-horizon % {} h) cascades))
          top (take 20 at)]
      (println "H" h {:distinct-G (count (distinct (map :G at)))
                      :unreachable (count (filter #(< (:rows-reached %) (:rows %)) at))
                      :best (select-keys (first at) [:cascade-id :rows :regularities :G])
                      :top20-rows (frequencies (map :rows top))
                      :largest-rank (inc (count (take-while #(not= 17 (:rows %)) at)))})))
  (spit (str (last dirs) "/acceptance-trial.edn") (pr-str scored)))
