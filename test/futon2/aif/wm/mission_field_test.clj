(ns futon2.aif.wm.mission-field-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.mission-files :as files]
            [futon2.aif.wm.mission-field :as field]))

(defn- row [id status]
  (let [path (str "/fixture/" id ".md")]
    {:id id :status-class status :path path
     :source {:path path :sha256 (host/sha256 (.getBytes id "UTF-8"))}}))

(defn- by-id [result]
  (into {} (map (juxt :id identity)) (:entries result)))

(deftest file-authority-and-conservation
  (let [population [(row "open" :open) (row "closed" :closed)
                    (assoc (row "unknown" :open) :unlabelled? true)
                    (row "bookkeeping" :open)]
        result (field/project-field population)
        entries (:entries result)
        records (by-id result)]
    (is (= :ok (:status result)))
    (is (= {"open" :admitted "closed" :closed "unknown" :admitted
            "bookkeeping" :admitted}
           (update-vals records :tag)))
    (is (= (:source (first population)) (get-in records ["open" :source])))
    (is (= {:files 4 :open 3 :closed 1} (:counts result)))
    (is (= ["unknown"] (:unlabelled result)))
    (is (= {:status :ok} (field/check-conservation population entries)))
    (doseq [changed [(conj entries (first entries)) (conj (rest entries) (last entries))]]
      (is (= :duplicate-id (:reason (field/check-conservation population changed)))))
    (doseq [id ["open" "closed"]]
      (is (= :incomplete-field
             (:reason (field/check-conservation population (remove #(= id (:id %)) entries))))))
    (is (= :duplicate-id (:reason (field/project-field (conj population (first population))))))))

(deftest live-field-shape
  (let [population (:missions (files/load-missions-from-files files/default-code-root))
        {:keys [status entries counts]} (field/project-field population)]
    (is (= :ok status))
    (is (= {:status :ok} (field/check-conservation population entries)))
    (is (every? #(#{:admitted :closed} (:tag %)) entries))
    (is (every? #(and (seq (get-in % [:source :path]))
                      (re-matches #"[0-9a-f]{64}" (get-in % [:source :sha256])))
                entries))
    (is (= (count population) (:files counts) (+ (:open counts) (:closed counts))))))
