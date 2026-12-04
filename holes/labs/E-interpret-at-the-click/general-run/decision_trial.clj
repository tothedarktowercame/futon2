;; D2 trial: which cascade would be chosen, over the pinned cascades of DIRS, when a
;; mission's class comes from its concern record and a character's focus (classes.json
;; from concern_classes.py). The class enters where the scorer has :focused: an accepted
;; cascade of a related mission is worth the :related weight. Lab only; not the click path.
;;   DIRS=a:b CLASSES=/tmp/c27/concern/classes.json H=3 clojure -J-Xmx8g -M -e '(load-file ".../decision_trial.clj")'
(require '[clojure.string :as str] '[clojure.java.io :as io] '[cheshire.core :as json]
         '[futon2.aif.want-cascade :as wc] '[futon2.aif.cascade-shape-g :as shape-g]
         '[futon2.aif.want-cascade-acceptance :as acc])
(let [dirs (str/split (System/getenv "DIRS") #":")
      h (parse-long (or (System/getenv "H") "3"))
      classes (json/parse-string (slurp (System/getenv "CLASSES")))
      pref shape-g/terminal-class-preference
      pins (reduce (fn [m d] (reduce (fn [m f] (assoc m (.getName (.getParentFile f)) f)) m
                                     (filter #(= "pin.edn" (.getName %)) (file-seq (io/file d)))))
                   {} dirs)
      cascades (vec (for [[target f] pins
                          :let [m (read-string (slurp (:path (read-string (slurp f)))))]
                          :when (:record m)
                          c (:cascades (wc/cascades (:record m) (:candidates m)))]
                      (assoc c :mission target :id (str target "#" (:id c)))))
      out (into {}
                (for [[focus by-mission] classes]
                  [focus
                   (let [scored (for [c cascades
                                      :let [cls (keyword (get by-mission (:mission c) "no-record"))
                                            w (get pref cls)]
                                      :when w]
                                  (assoc (acc/score-at-horizon c {} h (assoc pref :focused w))
                                         :mission (:mission c) :class cls))
                         ranked (vec (sort-by :G scored))]
                     {:scored (count ranked)
                      :distinct-G (count (distinct (map :G ranked)))
                      :top-classes (frequencies (map :class (take 50 ranked)))
                      :missions-in-top-50 (count (distinct (map :mission (take 50 ranked))))
                      :top (mapv #(select-keys % [:cascade-id :mission :class :rows :regularities :acceptance-chance :G :tested])
                                 (take 12 ranked))})]))]
  (spit (str "/tmp/c27/concern/decision-H" h ".edn") (pr-str out))
  (doseq [[focus r] out]
    (println "\n==" focus (dissoc r :top))
    (doseq [t (:top r)]
      (println (format "  %7.3f %-9s rows %d regs %d q %.3f  %s" (double (:G t)) (name (:class t)) (:rows t) (:regularities t) (double (:acceptance-chance t)) (:cascade-id t))))))
