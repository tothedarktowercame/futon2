(require '[futon2.aif.want-reading-policies :as p] '[futon2.aif.want-cascade :as wc] '[futon2.aif.want-cascade-acceptance :as acc] '[futon2.aif.row-id :as row-id])
(defn rec [rows per shared]
  {:schema :wm/want-recruitment-v1 :target "M-demo" :mission-sha256 "m" :library-commit "l"
   :wants (vec (for [r (range rows)]
                 {:row (inc r) :row-id (row-id/row-id "M-demo" (str "row " r))
                  :recruited (vec (for [k (range per)]
                                    {:pattern (if (and (zero? k) (< r shared)) "shared/p" (str "lib/p" r "-" k))
                                     :relation "explains-why-open" :judgement "strong"
                                     :because "b" :why "w" :test "t"}))}))})
(doseq [[rows per shared] [[3 2 2] [6 3 0] [12 4 12] [20 3 20]]]
  (let [r (rec rows per shared) t0 (System/nanoTime)
        out (p/policies {:record r :candidates {} :test-history {"shared/p" {:stood 3 :refuted 1}}})
        ms (/ (- (System/nanoTime) t0) 1e6)]
    (println {:rows rows :per-row per :shared-rows shared :cascades (count (:policies out)) :ms (format "%.1f" ms)
              :first (-> out :policies first :score (select-keys [:rows :regularities :acceptance-chance :G]))})))
(let [c (first (:cascades (wc/cascades (rec 3 2 2) {})))]
  (println "joins" (:joins c))
  (println "scoring-inputs" (wc/scoring-inputs c))
  (println "test-order" (acc/test-order c))
  (println "full G" (:G (acc/score c {})) "| drop one node G" (:G (acc/score (update c :nodes (comp vec rest)) {})) "| horizon 1" (select-keys (acc/score-at-horizon c {} 1) [:rows-reached :acceptance-chance :G])))
