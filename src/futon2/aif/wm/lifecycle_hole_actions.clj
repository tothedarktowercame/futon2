(ns futon2.aif.wm.lifecycle-hole-actions
  "Hole-level eligibility for observed actions and operator-reserved returns."
  (:require [futon2.aif.wm.lifecycle-hole-table :as p1]))

(defn- valid-span? [{:keys [start-byte end-byte]}]
  (and (integer? start-byte) (integer? end-byte) (<= 0 start-byte) (< start-byte end-byte)))

(defn- check-return [reserved content-hash request id]
  (let [{:keys [ground question reading-hash cited-spans]} request
        reason (cond
                 (not (contains? reserved id)) :not-operator-reserved
                 (not= :operator-reserved ground) :wrong-ground
                 (not (and (string? question) (seq question))) :empty-question
                 (not= content-hash reading-hash) :wrong-reading-hash
                 (not (and (sequential? cited-spans) (seq cited-spans))) :missing-spans
                 (not (every? valid-span? cited-spans)) :invalid-span)]
    (if reason
      {:status :refused :reason reason :hole-id id}
      :valid)))

(defn- admissible-action [{:keys [id resolver typing]}]
  (let [kind (:kind typing)]
    (cond
      (= :operator (:kind resolver))
      {:action :return-to-operator :hole-id id :ground :operator-reserved
       :slice :return-to-operator}
      (= :filled kind) nil
      (= :typed kind)
      {:action :attempt-fill :hole-id id :statement (:statement typing) :slice :attempt}
      (= :untyped kind)
      {:action :type-hole :hole-id id :slice :attempt})))

(defn hole-actions
  "Read a live path through P1, or project a P1 result purely. Pass refusals
  through unchanged. Actions are in file order. Each :slice is the image
  under sliceAction. A typing still needs a proposal and a reserved return
  still needs a request accepted by (return-check request hole-id).
  The request has :ground :operator-reserved, :question, :reading-hash
  and :cited-spans in the P1 byte-span format.
  Scope is absent from Lean Hole. Eligibility alone establishes no click."
  [path-or-table]
  (let [table (if (string? path-or-table)
                (p1/read-hole-file path-or-table)
                path-or-table)]
    (if (= :ok (:status table))
      (let [holes (:holes table)
            actions (into [] (keep admissible-action) holes)
            reserved (into #{} (keep #(when (= :return-to-operator (:action %))
                                        (:hole-id %))) actions)]
        {:fill-claims (into {} (map (fn [{:keys [id typing]}]
                                     [id (when (= :typed (:kind typing))
                                           (:statement typing))])) holes)
         :admissible actions
         :return-check (partial check-return reserved (get-in table [:reading :content-sha256]))})
      table)))
