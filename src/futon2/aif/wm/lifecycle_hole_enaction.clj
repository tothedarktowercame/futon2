(ns futon2.aif.wm.lifecycle-hole-enaction
  "One selected unit, one dispatch and a supplied observation. The only
  write is K6's passing fill. The upward message is data for the caller."
  (:require [futon2.aif.lifecycle-exits :as exits]
            [futon2.aif.wm.lifecycle-hole-candidates :as candidates]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-write-back :as write]))

(defn- snapshot [path]
  (let [text (slurp path :encoding "UTF-8")
        table (p1/read-hole-table {:path (str path) :text text})]
    (if (= :ok (:status table))
      (assoc table :exits (filterv :verdict (exits/section-verdicts text)))
      table)))

(defn select-dispatch
  "Read-only K3/K5 path. Keep the pin and handed habit with the decision
  so EnactionOK can replay the choice against the original reading."
  [table pin handed above judge]
  (let [decision (choice/mission-step table pin handed)]
    (if (#{:selected :selected-tied} (:status decision))
      (let [record (dispatch/dispatch table pin handed decision above judge)]
        (if (= :refused (:status record))
          record
          {:choice (assoc decision :pin pin :handed handed) :dispatch record}))
      decision)))

(defn- logical-rows [table]
  ;; K6 verifies the new byte coordinates. Lean's fill compares the rows
  ;; under one reading, so the two physical spans are not row identities.
  (mapv #(dissoc % :span) (:holes table)))

(defn- verdict [id value]
  {:kind :verdict :hole-id id :value value})

(defn- checked-observation [table decision record seen]
  (observation/read-observation table (:pin decision)
                                (assoc record :handed (:handed decision)) seen))

(defn- observed-ok? [decision record seen before after up]
  (let [{:keys [pin handed unit]} decision
        row (candidates/target before pin (first (:unit record)))
        id (:id row)
        value (:value seen)]
    (and (= :ok (:status (checked-observation before decision record seen)))
         (dispatch/assigned? before pin record)
         (= id (get-in decision [:models unit :hole]))
         (= id (:hole-id seen))
         (= up (verdict id value))
         (case value
           :passing-witness
           (write/fill-by-dispatch? (assoc before :holes (logical-rows before))
                                    pin handed record seen (dissoc row :span)
                                    (logical-rows after))
           :recorded-mismatch (= after before)
           false))))

(defn enaction-ok?
  "Check the selected unit against the trial, the dispatch and receipt,
  unchanged exits, and the message and effect of this observation."
  [{:keys [choice dispatch seen before after up]}]
  (let [{:keys [pin handed unit]} choice
        picked (choice/mission-step before pin handed)]
    (and (= :ok (:status before) (:status after))
         (vector? (:exits before))
         (= :selected (:status picked) (:status choice))
         (= unit (:unit picked))
         (= unit (:selected dispatch))
         (dispatch/dispatch-ok? before pin handed dispatch)
         (dispatch/receipt-ok? dispatch seen)
         (= (:exits before) (:exits after))
         (if (nil? seen)
           (and (= #{} (:unit dispatch))
                (= after before)
                (= up {:kind :returned}))
           (observed-ok? choice dispatch seen before after up)))))

(defn- checked [enaction]
  (if (enaction-ok? enaction)
    enaction
    {:status :refused :reason :invalid-enaction}))

(defn enact!
  "Use the P1 beliefs and K3 settings. A passing observation alone calls
  write-fill!. For a mismatch or return the before reading is also after.
  The supplied record text is used only for a fill."
  ([path pin handed above seen record-text]
   (enact! path pin handed above nil seen record-text))
  ([path pin handed above judge seen record-text]
   (let [before (snapshot path)
         selection (select-dispatch before pin handed above judge)]
     (if-not (:dispatch selection)
       selection
       (let [record (:dispatch selection)
             receipt (when (some? seen)
                       (checked-observation before (:choice selection) record seen))]
         (if (= :refused (:status receipt))
           receipt
           (let [observed (:observation receipt)
                 up (if observed (verdict (:hole-id observed) (:value observed)) {:kind :returned})
                 enaction (assoc selection :seen observed :before before :up up)]
             (if (= :passing-witness (:value observed))
               (let [result (write/write-fill! path pin handed record observed record-text)]
                 (if (= :ok (:status result))
                   (checked (assoc enaction :after (snapshot path)))
                   result))
               (checked (assoc enaction :after before))))))))))
