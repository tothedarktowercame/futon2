(ns futon2.aif.run-record-identity
  "Authoritative top-level ownership projection for retained run records."
  (:require [clojure.edn :as edn]))

(defn read-identity [path]
  (let [record (edn/read-string (slurp path))]
    {:run/id (:run/id record) :click/id (:click/id record)}))

(defn -main [path]
  (let [identity (read-identity path)]
    (println (or (:run/id identity) ""))
    (println (or (:click/id identity) ""))))
