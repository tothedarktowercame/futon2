(ns wm-author-reach-preview
  "Read-only producer for the qualified-click admission receipt."
  (:require [cheshire.core :as json]
            [clojure.java.io :as io]
            [futon2.aif.full-loop-runtime :as runtime]))

(defn- args-map [args]
  (loop [xs args out {}]
    (if (empty? xs)
      out
      (let [[k v & more] xs]
        (when-not (and k v)
          (throw (ex-info "Expected --key value" {:args args})))
        (recur more (assoc out k v))))))

(defn -main [& args]
  (let [{:strs [--output]} (args-map args)
        _ (when-not (seq --output)
            (throw (ex-info "--output is required" {})))
        receipt (runtime/preview-author-reach
                 {:run-id (str "preclick-" (java.util.UUID/randomUUID))})]
    (io/make-parents --output)
    (spit --output (str (json/generate-string receipt {:pretty true}) "\n"))
    (println (name (or (:status receipt) :unknown))
             (name (or (:reason receipt) (:boundary receipt) :no-reason))
             --output)
    (when-not (= :ready (:status receipt))
      (System/exit 4))))
