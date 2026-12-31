(ns futon2.aif.wm.mission-field
  "Account for every mission file. The file label sets scope."
  (:require [clojure.string :as str]))

(defn- refusal [reason]
  {:status :refused :reason reason})

(defn check-conservation
  "Check the output against the file population."
  [population entries]
  (let [file-ids (map :id population)
        ids (map :id entries)]
    (cond
      (some str/blank? file-ids) (refusal :missing-id)
      (some #(not= (count %) (count (set %))) [file-ids ids]) (refusal :duplicate-id)
      (not= (set file-ids) (set ids)) (refusal :incomplete-field)
      :else {:status :ok})))

(defn- entry [{:keys [id source status-class]}]
  {:id id :source source :tag (if (= :closed status-class) :closed :admitted)})

(defn project-field
  "Project a file population or loader result, preserving skipped counts."
  [population]
  (let [skipped (when (map? population) (:skipped population))
        files (sort-by :id (if (map? population) (:missions population) population))
        entries (mapv entry files)
        checked (check-conservation files entries)]
    (if (= :ok (:status checked))
      (let [closed (count (filter #(= :closed (:tag %)) entries))]
        (assoc checked :entries entries :skipped skipped
               :counts {:files (count files) :closed closed :open (- (count files) closed)}
               :unlabelled (mapv :id (filter :unlabelled? files))))
      checked)))
