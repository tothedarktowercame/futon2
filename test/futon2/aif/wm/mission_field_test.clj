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
        stored [(row "open" :closed)
                (assoc-in (row "closed" :open) [:source :path] "old-path")
                (assoc-in (row "bookkeeping" :open) [:source :sha256] "old-digest")
                (row "removed" :closed)]
        result (field/project-field population stored)
        entries (:entries result)
        records (by-id result)]
    (is (= :ok (:status result)))
    (is (= {"open" :admitted "closed" :closed "unknown" :admitted
            "bookkeeping" :admitted "removed" :missing-source}
           (update-vals records :tag)))
    (is (= (:source (first population)) (get-in records ["open" :source])))
    (is (= {:files 4 :open 3 :closed 1} (:counts result)))
    (is (= ["bookkeeping" "closed"] (:stored-differs result)))
    (is (= ["unknown"] (:no-stored-record result) (:unlabelled result)))
    (is (= {:status :ok} (field/check-conservation population stored entries)))
    (doseq [changed [(conj entries (first entries)) (conj (rest entries) (last entries))]]
      (is (= :duplicate-id (:reason (field/check-conservation population stored changed)))))
    (doseq [id ["open" "removed"]]
      (is (= :incomplete-field
             (:reason (field/check-conservation population stored (remove #(= id (:id %)) entries))))))
    (is (= :duplicate-id (:reason (field/project-field (conj population (first population)) stored))))
    (is (= :duplicate-id (:reason (field/project-field population (conj stored (last stored))))))))

(deftest stored-source-only
  (with-redefs [files/entities
                (constantly [{:entity/external-id "M-a"
                              :entity/props {:provenance/path "old" :provenance/sha256 "sha"
                                             :mission/status-class :closed}}])]
    (is (= {:missions [{:id "M-a" :source {:path "old" :sha256 "sha"}}]}
           (files/load-missions))))
  (with-redefs [files/entities (constantly [])]
    (is (= {:missions []} (files/load-missions)))))

(deftest live-field-shape
  (let [population (:missions (files/load-missions-from-files files/default-code-root))
        stored (:missions (files/load-missions))
        {:keys [status entries counts]} (field/project-field population stored)]
    (is (= :ok status))
    (is (= {:status :ok} (field/check-conservation population stored entries)))
    (is (every? #(#{:admitted :closed :missing-source} (:tag %)) entries))
    (is (every? #(and (seq (get-in % [:source :path]))
                      (re-matches #"[0-9a-f]{64}" (get-in % [:source :sha256])))
                (filter #(= :admitted (:tag %)) entries)))
    (is (= (count population) (:files counts) (+ (:open counts) (:closed counts))))))
