(ns wm-author-reach-preflight
  (:require [clojure.edn :as edn]
            [futon2.aif.author-reach-readiness :as readiness]))

(defn -main [& [path]]
  (let [result (if path
                 (try (readiness/assess (edn/read-string (slurp path)))
                      (catch Throwable e
                        {:schema readiness/schema :status :refused
                         :reason :preview-unreadable :path path
                         :message (ex-message e) :side-effects :none}))
                 {:schema readiness/schema :status :refused
                  :reason :preview-path-required :side-effects :none})]
    (prn result)
    (when-not (= :ready (:status result))
      (System/exit 4))))
