(require '[clojure.edn :as edn] '[clojure.string :as s] '[cheshire.core :as json] '[clojure.java.io :as io])
(def work (or (System/getenv "WORK") "/tmp/c27/general/pilot"))
(def prefs {"constant (now)" {:focused 0.55 :related 0.35 :unrelated 0.05 :stop 0.05}
            "Merlin" {:focused 0.70 :related 0.20 :unrelated 0.05 :stop 0.05}
            "Thor"   {:focused 0.35 :related 0.55 :unrelated 0.05 :stop 0.05}
            "Thyra"  {:focused 0.40 :related 0.20 :unrelated 0.05 :stop 0.35}})
(def missions (for [d (.listFiles (io/file work)) :when (and (.isDirectory d) (.exists (io/file d "pin.edn")))] d))
(def data
  (vec (for [d missions
             :let [pin (edn/read-string (slurp (io/file d "pin.edn")))
                   rec (edn/read-string (slurp (:path pin)))
                   rec (or (:record rec) rec)
                   by (into {} (for [w (:wants rec) r (:recruited w)] [[(:row w) (:pattern r)] r]))
                   pdir (if (.exists (io/file d "tests-v1")) (io/file d "tests-v1") d)
                   cascades (for [f (sort (.listFiles pdir)) :when (re-matches #"prompt3-\d+\.md" (.getName f))
                                  :let [t (slurp f) j (json/parse-string (first (s/split (subs t (+ 19 (.indexOf t "TEST INPUTS (JSON):"))) #"\n\nDELIVERY")) true)]]
                              {:id (str (.getName d) "/" (.getName f)) :mission (.getName d)
                               :nodes (mapv (fn [n] (merge n (select-keys (by [(:row n) (:pattern n)]) [:relation :judgement]))) (:nodes j))})]]
         {:mission (.getName d) :cascades (vec cascades)})))
(def all-nodes (mapcat :nodes (mapcat :cascades data)))
(def per-mission-count (frequencies (for [m data c (:cascades m) n (:nodes c)] [(:mission m) (:pattern n)])))
(def missions-of (reduce (fn [m [[mi p] _]] (update m p (fnil conj #{}) mi)) {} per-mission-count))
(defn klass [mission n]
  (cond (= "bears-against-the-plan" (:relation n)) :stop
        (nil? (:relation n)) :unrelated
        (or (> (per-mission-count [mission (:pattern n)]) 1) (> (count (missions-of (:pattern n))) 1)) :related
        :else :focused))
(println "judgements" (frequencies (map :judgement all-nodes)) "relations" (frequencies (map :relation all-nodes)))
(def cs (vec (for [m data c (:cascades m)]
               (let [ks (map #(klass (:mission m) %) (:nodes c)) n (count ks)
                     share (into {} (for [[k v] (frequencies ks)] [k (/ v (double n))]))]
                 (assoc c :n n :share share
                        :want (into {} (for [[nm p] prefs] [nm (- (Math/log (reduce + (for [[k v] share] (* v (p k))))))])))))))
(println "nodes by class" (frequencies (for [m data c (:cascades m) n (:nodes c)] (klass (:mission m) n))) "cascades" (count cs))
(println "cascades by distinct class mix:" (count (distinct (map :share cs))) "; all-focused:" (count (filter #(= {:focused 1.0} (:share %)) cs)))
(doseq [nm (keys prefs)]
  (let [vals (map #(get-in % [:want nm]) cs)]
    (println (format "%-15s want term min %.3f max %.3f distinct %d" nm (apply min vals) (apply max vals) (count (distinct (map #(format "%.4f" %) vals)))))))
(let [pairs (for [m data :let [mc (filter #(= (:mission m) (:mission %)) cs)] a mc b mc :when (neg? (compare (:id a) (:id b)))] [a b])
      sgn (fn [nm [a b]] (compare (get-in a [:want nm]) (get-in b [:want nm])))]
  (println "within-mission cascade pairs:" (count pairs))
  (doseq [nm ["Merlin" "Thor" "Thyra"]]
    (println nm "pairs ordered differently from the constant:" (count (filter #(not= (sgn "constant (now)" %) (sgn nm %)) pairs))
             "| tied under constant:" (count (filter #(zero? (sgn "constant (now)" %)) pairs)) "tied under" nm (count (filter #(zero? (sgn nm %)) pairs))))
  (let [size-pairs (filter (fn [[a b]] (not= (:n a) (:n b))) pairs)]
    (doseq [nm (keys prefs)]
      (println nm "of" (count size-pairs) "pairs of different size, larger has the better (lower) want term in"
               (count (filter (fn [[a b]] (let [[sm lg] (if (< (:n a) (:n b)) [a b] [b a])] (< (get-in lg [:want nm]) (get-in sm [:want nm])))) size-pairs))))))
(doseq [c (take 4 (sort-by #(- (get-in % [:share :stop] 0)) cs))]
  (println (:id c) "n" (:n c) (:share c) (into {} (for [[k v] (:want c)] [k (format "%.2f" v)]))))
