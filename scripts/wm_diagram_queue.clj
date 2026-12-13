(require '[cheshire.core :as json])
(let [f (read-string (slurp (first *command-line-args*)))
      q (second (drop-while #(not= % :diagram-queue) f))]
  (println (json/generate-string (mapv (fn [m] (into {} (map (fn [[k v]] [(name k) (cond (keyword? v) (name v) (vector? v) (mapv str v) :else v)]) m))) q))))
