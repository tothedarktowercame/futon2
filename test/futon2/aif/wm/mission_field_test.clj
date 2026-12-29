(ns futon2.aif.wm.mission-field-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.mission-registry :as registry]
            [futon2.aif.wm.mission-field :as field]))

(defn- row [id status]
  (let [path (str "/fixture/" id ".md")]
    {:id id :status-class status :path path
     :source {:path path :sha256 (apply str (repeat 64 "a"))}}))

(defn- by-id [result]
  (into {} (map (juxt :id identity)) (:entries result)))

(deftest five-tags-and-conservation
  (let [population [(row "open" :open) (row "closed" :complete)
                    (row "unknown" :unknown) (row "bookkeeping" :open)]
        stored (conj (assoc population 3 (row "bookkeeping" :operator-gated))
                     (row "removed" :inactive))
        result (field/project-field population stored)
        entries (:entries result)
        records (by-id result)]
    (is (= :ok (:status result)))
    (is (= {"open" :admitted "closed" :refused "unknown" :unread
            "bookkeeping" :stored-differs "removed" :missing-source}
           (update-vals records :tag)))
    (is (= (:source (first population)) (get-in records ["open" :source])))
    (is (= :complete (get-in records ["closed" :disposition])))
    (is (= :operator-gated (get-in records ["bookkeeping" :stored :disposition])))
    (is (= :open (get-in records ["bookkeeping" :file :disposition])))
    (is (= {:status :ok} (field/check-conservation population stored entries)))
    (doseq [changed [(conj entries (first entries)) (conj (rest entries) (last entries))]]
      (is (= :duplicate-id (:reason (field/check-conservation population stored changed)))))
    (doseq [id ["open" "removed"]]
      (is (= :incomplete-field
             (:reason (field/check-conservation population stored (remove #(= id (:id %)) entries))))))
    (is (= :duplicate-id (:reason (field/project-field (conj population (first population)) stored))))
    (is (= :duplicate-id (:reason (field/project-field population (conj stored (last stored))))))))

(deftest unread-statuses
  (doseq [line ["Status: notes only (2026-12-20). This file was created by claude-67 at Joe's"
                "**Status:** STUB — IDENTIFY, to follow on from futon3c M-repl-circus (Joe,"]]
    (let [status (second (re-matches @#'registry/status-line-pattern line))
          record (assoc (row "mission" (#'registry/classify-status status)) :status-line status)]
      (is (= :unknown (:status-class record)))
      (is (= :unread (get-in (field/project-field [record] [record]) [:entries 0 :tag]))))))

(deftest pins-and-dispositions
  (let [open (row "open" :open)
        other (assoc-in open [:source :sha256] (apply str (repeat 64 "b")))
        unknown (assoc open :mission/work-contract {:status :unknown})
        pathless (assoc open :path nil :source {:path nil :sha256 nil})
        bad-pin (assoc-in open [:source :sha256] "bad")
        empty-work (assoc open :mission/unselectable-reason :open-mission-without-wants)
        changed (first (:entries (field/project-field [open] [other])))]
    (is (= :stored-differs (:tag changed)))
    (is (= [(:source open) (:source other)] (mapv :source [(:file changed) (:stored changed)])))
    (is (= :source-contract-not-conclusive (get-in (field/project-field [unknown] [unknown]) [:entries 0 :reason])))
    (is (= :missing-source (get-in (field/project-field [] [pathless]) [:entries 0 :tag])))
    (is (= :no-stored-record (get-in (field/project-field [open] []) [:entries 0 :reason])))
    (is (= :invalid-pin (get-in (field/project-field [bad-pin] [bad-pin]) [:entries 0 :reason])))
    (is (= {:status :ok :entries []} (field/project-field [] [])))
    (is (= :open-mission-without-wants
           (get-in (field/project-field [empty-work] [empty-work]) [:entries 0 :disposition])))))

(deftest registry-dispositions-stay-dispositions
  (doseq [status [:complete :inactive :operator-gated :draft]]
    (let [record (row "mission" status)
          entry (first (:entries (field/project-field [record] [record])))]
      (is (= :refused (:tag entry)))
      (is (= status (:disposition entry)))
      (is (not-any? #(contains? entry %) [:reason :exclusion :exclusion-reason])))))

(deftest live-field-shape
  (let [population (:missions (registry/load-missions-from-files registry/default-code-root))
        stored (:missions (registry/load-missions))
        {:keys [status entries]} (field/project-field population stored)]
    (is (= :ok status))
    (is (= {:status :ok} (field/check-conservation population stored entries)))
    (is (every? #(#{:admitted :refused :unread :stored-differs :missing-source} (:tag %)) entries))
    (is (every? #(and (seq (get-in % [:source :path]))
                      (re-matches #"[0-9a-f]{64}" (get-in % [:source :sha256])))
                (filter #(= :admitted (:tag %)) entries)))))
