(ns futon2.aif.wm.mission-field
  "Account for every file and stored id. Only the file label sets scope."
  (:require [clojure.set :as set]
            [clojure.string :as str]))

(defn- refusal [reason]
  {:status :refused :reason reason})

(defn check-conservation
  "Check the output against the original inputs, including stored-only ids."
  [population stored entries]
  (let [file-ids (map :id population)
        stored-ids (map :id stored)
        ids (map :id entries)
        expected (set/union (set file-ids) (set stored-ids))]
    (cond
      (some str/blank? expected) (refusal :missing-id)
      (some #(not= (count %) (count (set %))) [file-ids stored-ids ids])
      (refusal :duplicate-id)
      (or (not= (count expected) (count entries)) (not= expected (set ids)))
      (refusal :incomplete-field)
      :else {:status :ok})))

(defn- entry [id file stored]
  (if file
    {:id id :source (:source file)
     :tag (if (= :closed (:status-class file)) :closed :admitted)}
    {:id id :source (:source stored) :tag :missing-source :stored stored}))

(defn project-field
  "Project the union of file and registry rows. A stored-only id lacks a
   current source. Compare path and digest for information only. Keep the
   file reader's :skipped counts when it supplies them."
  [population stored]
  (let [skipped (when (map? population) (:skipped population))
        population (if (map? population) (:missions population) population)
        stored (if (map? stored) (:missions stored) stored)
        files (into {} (map (juxt :id identity)) population)
        registry (into {} (map (juxt :id identity)) stored)
        ids (sort (set/union (set (keys files)) (set (keys registry))))
        entries (mapv #(entry % (files %) (registry %)) ids)
        checked (check-conservation population stored entries)]
    (if (= :ok (:status checked))
      (let [file-ids (filter files ids)
            closed (count (filter #(= :closed (:tag %)) entries))]
        (assoc checked :entries entries
               :skipped skipped
               :counts {:files (count file-ids) :closed closed
                        :open (- (count file-ids) closed)}
               :unlabelled (filterv #(:unlabelled? (files %)) file-ids)
               :no-stored-record (filterv #(not (registry %)) file-ids)
               :stored-differs (filterv #(and (registry %)
                                              (not= (:source (files %)) (:source (registry %))))
                                        file-ids)))
      checked)))
