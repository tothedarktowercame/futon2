(ns futon2.aif.wm.mission-field
  "Account for the union of two mission-registry readings without I/O.
  An intake disposition is distinct from a Lean selection exclusion."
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

(defn- reading [record]
  (when record
    (let [status (:status-class record)
          disposition (cond
                        (:operator-gated? record) :operator-gated
                        (#{:complete :inactive :draft :operator-gated} status) status
                        :else (or (:mission/unselectable-reason record) status))]
      {:source (:source record)
       :status-class status
       :disposition disposition
       :contract-status (get-in record [:mission/work-contract :status])})))

(defn- entry [id file-record stored-record]
  (let [file (reading file-record)
        stored (reading stored-record)
        {:keys [source status-class disposition contract-status]} file
        base {:id id :source (or source (:source stored))}]
    (cond
      ;; The supplied scan is the authority for presence. No filesystem probe.
      (or (nil? file) (str/blank? (:path source))
          (and stored (str/blank? (get-in stored [:source :path]))))
      (assoc base :tag :missing-source :stored stored)

      (nil? stored) (assoc base :tag :unread :reason :no-stored-record)
      (not= (select-keys file [:source :disposition]) (select-keys stored [:source :disposition]))
      (assoc base :tag :stored-differs :file file :stored stored)

      (not (and (string? (:sha256 source)) (re-matches #"[0-9a-f]{64}" (:sha256 source))))
      (assoc base :tag :unread :reason :invalid-pin)

      (not (#{:open :active :partial :identify :complete :inactive :draft :operator-gated} status-class))
      (assoc base :tag :unread :reason :unknown-status)

      (or (#{:complete :inactive :draft :operator-gated} disposition)
          (:mission/unselectable-reason file-record))
      (assoc base :tag :refused :disposition disposition)

      (= :unknown contract-status)
      (assoc base :tag :unread :reason :source-contract-not-conclusive)

      :else (assoc base :tag :admitted))))

(defn- with-breadcrumbs [entry table]
  (if (and (= :source-contract-not-conclusive (:reason entry))
           (= :ok (:status table)))
    (let [open (count (remove #(= :filled (get-in % [:typing :kind])) (:holes table)))]
      (cond
        (not= (get-in entry [:source :sha256]) (get-in table [:reading :content-sha256]))
        (assoc entry :reason :p1-pin-mismatch)

        (zero? open) (assoc entry :reason :breadcrumbs-all-filled)

        :else (assoc (dissoc entry :reason) :tag :admitted :work-source :breadcrumbs :open-holes open)))
    entry))

(defn project-field
  "Project the file population and stored mission records, each a sequence
  of registry rows or the loader's {:missions rows} map. A stored-only id
  lacks a current source in the supplied population. A file-only id lacks
  a registry decision. Compare both readings before admitting a pinned row.
  Optional P1 tables by mission id supply work only for an inconclusive
  contract, provided their reading matches the file pin."
  ([population stored] (project-field population stored nil))
  ([population stored tables]
   (let [population (if (map? population) (:missions population) population)
         stored (if (map? stored) (:missions stored) stored)
         files (into {} (map (juxt :id identity)) population)
         registry (into {} (map (juxt :id identity)) stored)
         ids (set/union (set (keys files)) (set (keys registry)))
         entries (mapv #(with-breadcrumbs (entry % (files %) (registry %)) (get tables %))
                       (sort ids))
         checked (check-conservation population stored entries)]
     (if (= :ok (:status checked))
       (assoc checked :entries entries)
       checked))))
