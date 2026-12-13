;; Print the defproject's :diagram-queue as JSON.  Usage: bb wm_diagram_queue.clj wm-defproject.clj
(require '[cheshire.core :as json])
(defn plain [v] (cond (keyword? v) (name v) (symbol? v) (str v) (map? v) (into {} (map (fn [[k x]] [(name k) (plain x)]) v))
                      (sequential? v) (mapv plain v) :else v))
(let [f (read-string (slurp (first *command-line-args*)))
      after (fn [k] (second (drop-while #(not= % k) f)))]
  (println (json/generate-string {"items" (plain (after :diagram-queue)) "working-on" (plain (after :diagram-queue-working-on))})))
