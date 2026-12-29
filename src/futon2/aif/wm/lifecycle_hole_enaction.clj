(ns futon2.aif.wm.lifecycle-hole-enaction
  "One selected unit, one dispatch and a supplied receipt. The only
  write is K6's passing fill. The upward message is data for the caller."
  (:require [futon2.aif.lifecycle-exits :as exits]
            [futon2.aif.wm.lifecycle-claim-belief :as claim]
            [futon2.aif.wm.lifecycle-hole-candidates :as candidates]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-counts :as counts]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-hole-step :as step]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]
            [futon2.aif.wm.lifecycle-write-back :as write]))

(defn snapshot
  "Read the P1 table and phase exits together for a single selection."
  [path]
  (let [text (slurp path :encoding "UTF-8")
        table (p1/read-hole-table {:path (str path) :text text})]
    (if (= :ok (:status table))
      (assoc table :exits (filterv :verdict (exits/section-verdicts text)))
      table)))

(defn select-dispatch
  "Read-only K3/K5 path. Keep the original decision and its source metadata."
  [table pin handed above judge]
  (let [problem (provisional/cost-mass-error (:cost-mass provisional/settings))
        decision (if problem
                   {:status :refused :reason problem}
                   (choice/mission-step table pin handed))]
    (if (= :selected (:status decision))
      (let [record (dispatch/dispatch table pin handed decision above judge)]
        (if (= :refused (:status record))
          record
          {:decision decision :choice (assoc decision :pin pin :handed handed)
           :dispatch record}))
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

(defn- picked-dispatch? [choice dispatch before after]
  (let [{:keys [pin handed unit]} choice
        picked (when-not (provisional/cost-mass-error (:cost-mass provisional/settings))
                 (choice/mission-step before pin handed))]
    (and (= :ok (:status before) (:status after))
         (vector? (:exits before))
         (= :selected (:status picked) (:status choice))
         (= unit (:unit picked))
         (= unit (:selected dispatch))
         (dispatch/dispatch-ok? before pin handed dispatch)
         (= (:exits before) (:exits after)))))

(defn enaction-ok?
  "Check a judged attempt or plan return against the selected unit."
  [{:keys [choice dispatch seen before after up]}]
  (and (picked-dispatch? choice dispatch before after)
       (dispatch/receipt-ok? dispatch seen)
       (if (nil? seen)
         (and (= #{} (:unit dispatch))
              (= after before)
              (= up {:kind :returned}))
         (observed-ok? choice dispatch seen before after up))))

(defn no-verdict-ok?
  "Check LifecycleHoleNoVerdict.NoVerdictOK on the logical record. The
  job receipt is checked separately. When present it supplies Lean's k."
  [{:keys [choice dispatch seen before after up checked]}]
  (and (picked-dispatch? choice dispatch before after)
       (seq (:unit dispatch))
       (nil? seen)
       (= after before)
       (dispatch/assigned? before (:pin choice) dispatch)
       (let [row (candidates/target before (:pin choice) (first (:unit dispatch)))
             id (:id row)
             cost (if checked (second (:cell checked)) (:cost up))]
         (and (= id (get-in choice [:models (:unit choice) :hole]))
              (some? (observation/cell-index [nil cost]))
              (= up {:kind :no-verdict :hole id :cost cost})))))

(defn- current-decision? [before pin handed decision]
  (let [source (::choice/source (meta decision))]
    (and (= :ok (:status before))
         (vector? (:exits before))
         (= :selected (:status decision))
         (= (:reading before) (:reading pin))
         (= before (:table source))
         (= pin (:pin source))
         (= handed (:handed source))
         (= (:unit decision) (:unit source))
         (= (get-in decision [:models (:unit decision) :hole])
            (when-let [index (first (:unit decision))]
              (:id (candidates/target before pin index))))
         (identical? (:trial decision) (:trial source)))))

(defn- written-beliefs [table]
  (into {} (keep (fn [{:keys [id belief]}] (when (some? belief) [id belief])) (:holes table))))

(defn- learned-counts [snapshot decision checked]
  (let [{:keys [cost-mass start-strength start-floor]} provisional/settings
        priors (written-beliefs snapshot)
        columns (into {} (for [{:keys [hole]} (vals (:models decision))
                               :let [seed (if hole
                                            (counts/seed-attempt (priors hole) cost-mass)
                                            (counts/seed-return cost-mass))]]
                           [hole (counts/start-column start-strength start-floor seed)]))]
    (counts/learned columns (:hole-id checked) (:index checked))))

(defn- finish-chain [chain pin handed]
  (let [{:keys [snapshot decision dispatch checked write]} chain
        seen (:observation checked)
        after (if write (assoc (:table write) :exits (:exits snapshot)) snapshot)
        failed-hole (:hole-id checked)
        up (cond
             seen (verdict (:hole-id seen) (:value seen))
             failed-hole {:kind :no-verdict :hole failed-hole :cost (second (:cell checked))}
             :else {:kind :returned})
        effect {:choice (assoc decision :pin pin :handed handed)
                :dispatch dispatch :before snapshot :after after :seen seen :up up}
        result (merge chain effect)
        valid? (if failed-hole (no-verdict-ok? result) (enaction-ok? effect))]
    (if valid?
      (let [outcome (step/observe-and-finish decision checked)
            finished (if (:record outcome)
                       (assoc result :finish (:record outcome) :enacted (:enacted outcome))
                       (assoc result :finish outcome))]
        (if seen
          (let [row (candidates/target snapshot pin (first (:unit dispatch)))]
            (assoc finished :claim (claim/claim-posterior (:belief row) checked)))
          (cond-> (assoc finished :claim (claim/claim-unchanged (written-beliefs snapshot) checked))
            failed-hole (assoc :counts (learned-counts snapshot decision checked)))))
      (assoc result :status :refused :reason :invalid-enaction))))

(defn continue-chain!
  "Continue the supplied K3 decision and K5 dispatch from one snapshot.
  Keep the checked receipt, write result and later refusals together. Only
  K6 writes. A later refusal never retries or reverses a committed fill.
  A plan return or a failed attempt leaves :seen nil. Only a failed attempt
  returns updated in-memory columns keyed by hole id, with nil for return."
  [before pin handed decision record receipt record-text]
  (let [chain {:snapshot before :decision decision :dispatch record
               :checked nil :write nil :up nil :finish nil}]
    (cond
      (= :refused (:status decision)) (merge chain decision)
      (= :refused (:status record)) (merge chain record)
      (not (current-decision? before pin handed decision))
      (assoc chain :status :refused :reason :stale-decision)
      (not (and (= (:unit decision) (:selected record))
                (dispatch/dispatch-ok? before pin handed record)))
      (assoc chain :status :refused :reason :invalid-dispatch)
      (and (nil? receipt) (seq (:unit record)))
      (assoc chain :status :refused :reason :invalid-enaction)
      :else
      (let [reader (cond
                     (empty? (:unit record)) observation/read-return
                     (or (contains? receipt :job-id) (contains? receipt :state))
                     observation/read-no-verdict
                     :else observation/read-observation)
            checked (reader before pin (assoc record :handed handed) receipt)
            observed (:observation checked)
            written (when (= :passing-witness (:value observed))
                      (write/write-fill! (get-in before [:reading :path])
                                         pin handed record observed record-text))
            result (assoc chain :checked checked :write written)]
        (cond
          (= :refused (:status checked)) (merge result checked)
          (= :refused (:status written)) (merge result written)
          :else (finish-chain result pin handed))))))

(defn enact!
  "Use the P1 beliefs and K3 settings. A passing observation alone calls
  write-fill!. For a mismatch, failed attempt or return the reading is unchanged.
  The supplied record text is used only for a fill. Supply measured tokens
  alone for a return."
  ([path pin handed above receipt record-text]
   (enact! path pin handed above nil receipt record-text))
  ([path pin handed above judge receipt record-text]
   (let [before (snapshot path)
         selection (select-dispatch before pin handed above judge)]
     (if-let [record (:dispatch selection)]
       (continue-chain! before pin handed (:decision selection) record receipt record-text)
       selection))))
