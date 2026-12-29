(ns futon2.aif.wm.lifecycle-hole-actions-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-hole-actions :as actions]
            [futon2.aif.wm.lifecycle-hole-table :as p1])
  (:import [java.nio.file Files StandardCopyOption]
           [java.nio.file.attribute FileAttribute]))

(defn- mission-path [name]
  (str (io/file (System/getProperty "user.home") "code" "futon0" "holes" "missions"
                (str "M-mission-" name ".md"))))

(defn- pinned-bookkeeping []
  (let [fixture (io/resource "fixtures/wm-p1/M-mission-bookkeeping.md")
        table (p1/read-hole-file (.getPath (io/file fixture)))]
    (is (= :ok (:status table)))
    (is (= "3ba61df9cee0d25939f4a85f5b132d79550c67689140fb1529b00da91c64ab7e"
           (get-in table [:reading :content-sha256])))
    table))

(defn- edited-copy [edit]
  (let [source (.toPath (io/file (get-in (pinned-bookkeeping) [:reading :path])))
        copy (Files/createTempFile (.toPath (io/file "/tmp")) "p4-" ".md"
                                   (make-array FileAttribute 0))]
    (try
      (Files/copy source copy (into-array StandardCopyOption [StandardCopyOption/REPLACE_EXISTING]))
      (let [before (Files/readString copy)
            after (edit before)]
        (is (not= before after))
        (Files/writeString copy after (make-array java.nio.file.OpenOption 0))
        (p1/read-hole-file (str copy)))
      (finally (Files/deleteIfExists copy)))))

(defn- request [table id]
  {:ground :operator-reserved
   :question "What should this hole cover?"
   :reading-hash (get-in table [:reading :content-sha256])
   :cited-spans (mapv :span (filter #(= id (:id %)) (:holes table)))})

(defn- attempt-side [result]
  (filterv #(= :attempt (:slice %)) (:admissible result)))

(deftest pinned-bookkeeping-actions
  (let [table (pinned-bookkeeping)
        result (actions/hole-actions (get-in table [:reading :path]))
        statement (get-in (second (:holes table)) [:typing :statement])]
    (is (= "B2" (:id (second (:holes table)))))
    (is (= {"B1" nil "B2" statement "B3" nil "B4" nil} (:fill-claims result)))
    (is (= [{:action :attempt-fill :hole-id "B2" :statement statement :slice :attempt}
            {:action :return-to-operator :hole-id "B3" :ground :operator-reserved
             :slice :return-to-operator}
            {:action :return-to-operator :hole-id "B4" :ground :operator-reserved
             :slice :return-to-operator}]
           (:admissible result)))
    (is (= [[:attempt-fill "B2"]] (mapv (juxt :action :hole-id) (attempt-side result))))
    (is (= (:admissible result) (:admissible (actions/hole-actions table))))))

(deftest reserved-returns
  (let [table (pinned-bookkeeping)
        check (:return-check (actions/hole-actions table))]
    (doseq [id ["B1" "B2"]]
      (is (= :refused (:status (check (request table id) id)))))
    (doseq [id ["B3" "B4"]]
      (let [good (request table id)
            span (first (:cited-spans good))]
        (is (= :valid (check good id)))
        (is (= :valid (check (assoc good :question " ") id)))
        (doseq [bad [(assoc good :question "")
                     (assoc good :reading-hash "wrong")
                     (assoc good :cited-spans [])
                     (assoc good :cited-spans [(assoc span :end-byte (:start-byte span))])
                     (update good :cited-spans conj (assoc span :start-byte (:end-byte span)
                                                               :end-byte (:start-byte span)))
                     (dissoc good :ground)]]
          (is (= :refused (:status (check bad id)))))))
    (is (= :refused (:status (check (request table "B3") "unknown"))))))

(deftest untyped-b2
  (let [table (edited-copy #(-> %
                               (str/replace-first "B2 — typed" "B2 — untyped")
                               (str/replace-first #"(?m)^Statement: one command.*\n" "")))
        result (actions/hole-actions table)]
    (is (= :ok (:status table)))
    (is (every? nil? (vals (:fill-claims result))))
    (is (= [{:action :type-hole :hole-id "B2" :slice :attempt}] (attempt-side result)))
    (is (= :refused (:status ((:return-check result) (request (pinned-bookkeeping) "B3") "B3"))))))

(deftest agent-b3
  (let [table (edited-copy #(str/replace-first % "Resolver: operator" "Resolver: agent claude-67"))
        result (actions/hole-actions table)]
    (is (= :ok (:status table)))
    (is (= [[:attempt-fill "B2"] [:type-hole "B3"]]
           (mapv (juxt :action :hole-id) (attempt-side result))))
    (is (= :refused (:status ((:return-check result) (request table "B3") "B3"))))))

(deftest operator-filled-b1
  (let [table (edited-copy #(str/replace-first % "Resolver: agent claude-67"
                                               "Resolver: operator"))
        result (actions/hole-actions table)]
    (is (= :ok (:status table)))
    (is (= :filled (get-in table [:holes 0 :typing :kind])))
    (is (nil? (get-in result [:fill-claims "B1"])))
    (is (not-any? #(= "B1" (:hole-id %)) (attempt-side result)))
    (is (= [{:action :return-to-operator :hole-id "B1" :ground :operator-reserved
             :slice :return-to-operator}]
           (filterv #(= "B1" (:hole-id %)) (:admissible result))))
    (is (= :valid ((:return-check result) (request table "B1") "B1")))))

(deftest operator-typed-b2
  (let [table (edited-copy #(str/replace-first % #"(### Breadcrumb B2[\s\S]*?Resolver: )agent \S+"
                                               "$1operator"))
        result (actions/hole-actions table)]
    (is (= :ok (:status table)))
    (is (= (get-in table [:holes 1 :typing :statement]) (get-in result [:fill-claims "B2"])))
    (is (empty? (attempt-side result)))
    (is (= :valid ((:return-check result) (request table "B2") "B2")))))

(deftest refusal-passes-through
  (let [table (edited-copy #(str/replace-first % "## Breadcrumbs" "## History"))]
    (is (= :refused (:status table)))
    (is (identical? table (actions/hole-actions table)))))

(defn- check-live-actions [path]
  (let [table (p1/read-hole-file path)
        {:keys [admissible]} (actions/hole-actions table)
        holes (into {} (map (juxt :id identity)) (:holes table))]
    (println "live hole actions" {:path path
                                  :sha256 (get-in table [:reading :content-sha256])
                                  :admissible admissible})
    (is (= :ok (:status table)))
    (is (vector? admissible))
    (doseq [{:keys [action hole-id slice] :as entry} admissible]
      (testing (pr-str entry)
        (is (contains? holes hole-id))
        (case action
          :attempt-fill (do (is (contains? entry :statement))
                            (is (= :attempt slice)))
          :type-hole (is (= :attempt slice))
          :return-to-operator (do (is (contains? entry :ground))
                                  (is (= :return-to-operator slice)))
          (is false "Unknown action"))
        (when (= :attempt slice)
          (let [hole (get holes hole-id)]
            (is (= :in-scope (:scope hole)))
            (is (#{:typed :untyped} (get-in hole [:typing :kind])))))))))

(deftest live-bookkeeping
  (check-live-actions (mission-path "bookkeeping")))

(deftest live-apparatus
  (check-live-actions (mission-path "apparatus")))
