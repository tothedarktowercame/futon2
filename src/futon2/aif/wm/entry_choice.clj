(ns futon2.aif.wm.entry-choice
  "DIR-1. Only a choice produced from this invocation's field can reach C3c."
  (:require [clojure.java.io :as io]
            [futon2.aif.wm.mission-files :as missions]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.entry-field :as field]
            [futon2.aif.wm.mission-candidates :as candidates]))

(defn- refusal [detail]
  {:status :refused :reason :no-entry-field-choice :detail detail})

(defn choice-ok?
  "Check the K36 row pins and the identity of the complete K64 result.
  The field object is an in-process reference, never a persisted token."
  [field choice]
  (let [{:keys [mission mission-sha benefit-pins field-run]} choice
        row (some #(when (= mission (:id %)) %) (:rows field))
        pins (:pins row)
        reading (get-in field [:links mission] pins)
        link (candidates/link-reading reading)]
    (cond
      (or (not (map? choice)) (nil? mission)) (refusal :no-choice)
      (and (= :ok (:status field)) (= :no-hand-down-for-set (:reason link)))
      (assoc (refusal :no-hand-down-for-set) :why (:why link))
      (or (not= :ok (:status field)) (not (contains? (:selectable field) mission))
          (nil? row)) (refusal :not-selectable)
      (or (nil? mission-sha) (not= mission-sha (:mission-sha256 pins)))
      (refusal :mission-sha-mismatch)
      (or (empty? benefit-pins) (not= benefit-pins (:edges pins) (:edges reading)))
      (refusal :benefit-pins-mismatch)
      (not (identical? field field-run)) (refusal :other-field-read)
      :else {:status :ok})))

(defn layer-1-choice
  "C2b–C4 are unbuilt. This is the sole producer of a mission choice."
  [_field]
  (refusal :no-layer-1-chooser))

(defn- field-counts [{:keys [entries counts selectable pins]}]
  (when (and entries counts)
    {:ids (count entries)
     :admitted (:admitted counts)
     :selectable (count selectable)
     :selectable-with-p1 (count (filter #(= :ok (get-in pins [:p1 % :status])) selectable))}))

(defn entry-choice!
  "Read K64 once. Ignore all caller options. Retain the observed futon0 HEAD
  separately from the field's per-source hashes. Never serialize field-run."
  [_opts]
  (let [field (field/read-field!)
        choice (layer-1-choice field)
        result (if (= :refused (:status choice))
                 choice
                 (let [checked (choice-ok? field choice)]
                   (if (= :ok (:status checked))
                     (assoc checked :choice choice)
                     checked)))
        repo (io/file missions/default-code-root "futon0")]
    (assoc result :counts (field-counts field)
                  :stored-differs-ids (when-let [entries (:entries field)]
                                        (mapv :id (filter #(= :stored-differs (:tag %)) entries)))
                  :futon0-sha (:head (host/observe-repo-head {} (str repo))))))
