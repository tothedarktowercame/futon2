(ns futon2.aif.wm.lifecycle-hole-enaction
  "One selected unit, one dispatch and a supplied receipt. The only
  writer is K6. The upward message is data for the caller."
  (:require [clojure.java.io :as io]
            [futon2.aif.wm.lifecycle-exit-order :as exits]
            [futon2.aif.wm.lifecycle-claim-belief :as claim]
            [futon2.aif.wm.lifecycle-hole-candidates :as candidates]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-counts :as counts]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-hole-step :as step]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]
            [futon2.aif.wm.lifecycle-write-back :as write]))

(defn snapshot
  "Read the P1 table and phase exits together for a single selection."
  [path]
  (let [text (slurp path :encoding "UTF-8")
        verdicts (exits/read-exits text)]
    (if (= :refused (:status verdicts))
      verdicts
      (let [table (choice/read-before path text)]
        (if (= :ok (:status table))
          (assoc table :exits (:exits verdicts))
          table)))))

(defn select-dispatch
  "Read-only K3/K5 path. Keep the original decision and its source metadata."
  ([table pin handed above judge]
   (select-dispatch table pin handed above judge nil))
  ([table pin handed above judge catalogue]
   (let [problem (provisional/cost-mass-error (:cost-mass provisional/settings))
         path (get-in table [:reading :path])
         committed (when (and (= :ok (:status table)) (not problem))
                     (write/committed-reading (.getParentFile (.getAbsoluteFile (io/file path))) path))
         decision (cond
                    problem {:status :refused :reason problem}
                    (= :refused (:status table)) table
                    (= :refused (:status committed)) committed
                    (not= (:reading table) (:reading committed)) {:status :refused :reason :file-changed}
                    :else (let [replay (choice/replay table catalogue)]
                            (if (= :ok (:status replay))
                              (choice/mission-step table pin handed (:columns replay))
                              replay)))]
     (if (= :selected (:status decision))
       (let [record (dispatch/dispatch table pin handed decision above judge)]
         (if (= :refused (:status record))
           record
           {:decision (vary-meta decision assoc ::dispatch-commit (:commit committed))
            :choice (assoc decision :pin pin :handed handed)
            :dispatch (assoc record :commit (:commit committed))}))
       decision))))

(defn- logical-rows [table]
  ;; K6 verifies the new byte coordinates. Lean's fill compares the rows
  ;; under one reading, so the two physical spans are not row identities.
  (mapv #(dissoc % :span) (:holes table)))

(defn- verdict [id value]
  {:kind :verdict :hole-id id :value value})

(defn- same-snapshot? [before after]
  ;; Receipt lines change the reading and byte spans. The Lean snapshot
  ;; contains the logical rows and exits under the same mission path.
  (and (= (get-in before [:reading :path]) (get-in after [:reading :path]))
       (= (logical-rows before) (logical-rows after))
       (= (:exits before) (:exits after))))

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
           :recorded-mismatch (same-snapshot? before after)
           false))))

(defn- picked-dispatch? [choice dispatch before after]
  (let [{:keys [pin handed unit columns]} choice
        source (::choice/source (meta choice))
        picked (when-not (provisional/cost-mass-error (:cost-mass provisional/settings))
                 (choice/mission-step before pin handed (:columns source)))]
    (and (= :ok (:status before) (:status after))
         (vector? (:exits before))
         (= columns (:columns source) (:columns picked))
         (= before (:table source))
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
              (same-snapshot? before after)
              (= up {:kind :returned}))
         (observed-ok? choice dispatch seen before after up))))

(defn no-verdict-ok?
  "Check LifecycleHoleNoVerdict.NoVerdictOK on the logical record. The
  job receipt is checked separately. When present it supplies Lean's k."
  [{:keys [choice dispatch seen before after up checked]}]
  (and (picked-dispatch? choice dispatch before after)
       (seq (:unit dispatch))
       (nil? seen)
       (same-snapshot? before after)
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
         (= (:columns decision) (:columns source))
         (= (:unit decision) (:unit source))
         (= (get-in decision [:models (:unit decision) :hole])
            (when-let [index (first (:unit decision))]
              (:id (candidates/target before pin index))))
         (identical? (:trial decision) (:trial source)))))

(defn- written-beliefs [table]
  (into {} (keep (fn [{:keys [id belief]}] (when (some? belief) [id belief])) (:holes table))))

(defn- learned-counts [decision checked]
  ;; ANS-24. The decision predates publication. Count the checked cell
  ;; once, retaining K15's hole-id keys and nil for the return column.
  (let [hole (get-in decision [:models (:unit decision) :hole])
        columns (update-keys (:columns decision) first)]
    (counts/learned columns hole (:index checked))))

(defn- written-table
  "Read the exits from the exact published bytes. Retain the reader's
  refusal if those bytes have duplicate verdicts."
  [write]
  (let [text (String. ^bytes (:bytes write) java.nio.charset.StandardCharsets/UTF_8)
        verdicts (exits/read-exits text)]
    (if (= :refused (:status verdicts))
      verdicts
      (choice/with-before-text (assoc (:table write) :exits (:exits verdicts)) text))))

(defn- finish-chain
  "Check the published exits after the write and commit have happened.
  Keep the checked receipt, write and commit on a refusal. Never retry
  or reverse the published step."
  [chain pin handed outcome]
  (let [{:keys [snapshot decision dispatch checked write]} chain
        seen (:observation checked)
        after (if write (written-table write) snapshot)
        failed-hole (:hole-id checked)
        up (cond
             seen (verdict (:hole-id seen) (:value seen))
             failed-hole {:kind :no-verdict :hole failed-hole :cost (second (:cell checked))}
             :else {:kind :returned})
        effect {:choice (assoc decision :pin pin :handed handed)
                :dispatch dispatch :before snapshot :after after :seen seen :up up}
        result (merge chain effect)
        valid? (if failed-hole (no-verdict-ok? result) (enaction-ok? effect))]
    (cond
      (= :refused (:status after))
      (merge result (select-keys after [:status :reason :stage :lines]))
      valid?
      (let [finished (assoc result :counts (learned-counts decision checked)
                            :finish (:record outcome) :enacted (:enacted outcome)
                            :verdict (:verdict outcome) :certificate (:certificate outcome))]
        (if seen
          (let [row (candidates/target snapshot pin (first (:unit dispatch)))]
            (assoc finished :claim (claim/claim-posterior (:belief row) checked)))
          (assoc finished :claim (claim/claim-unchanged (written-beliefs snapshot) checked))))
      :else (assoc result :status :refused :reason :invalid-enaction))))

(defn continue-chain!
  "Continue the supplied K3 decision and K5 dispatch from one snapshot.
  Keep the checked receipt, write result and later refusals together. Only
  K6 writes. A later refusal never retries or reverses a published step.
  A plan return or a failed attempt leaves :seen nil. Each checked step
  returns updated in-memory columns keyed by hole id, with nil for return.
  For indexed receipts, pass the dispatch pin's K53 catalogue to K6."
  ([before pin handed decision record receipt record-text]
   (continue-chain! before pin handed decision record receipt record-text (write/utc-minute)))
  ([before pin handed decision record receipt record-text at]
   (continue-chain! before pin handed decision record receipt record-text at nil))
  ([before pin handed decision record receipt record-text at catalogue]
  (let [chain {:snapshot before :decision decision :dispatch record
               :checked nil :write nil :commit nil :up nil :finish nil}]
    (cond
      (= :refused (:status decision)) (merge chain decision)
      (= :refused (:status record)) (merge chain record)
      (or (not (current-decision? before pin handed decision))
          (nil? (:commit record))
          (not= (:commit record) (::dispatch-commit (meta decision))))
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
            bound (assoc record :handed handed)
            checked (reader before pin bound receipt)
            result (assoc chain :checked checked)]
        (cond
          (= :refused (:status checked)) (merge result checked)
          :else
          (let [outcome (step/observe-and-finish decision checked)]
            (if (= :refused (:status outcome))
              (merge result outcome)
              (let [{:keys [write commit] :as publication}
                    (write/write-step! before pin bound checked record-text at catalogue)
                    result (merge result publication)]
                (cond
                  (= :refused (:status write)) (merge result (select-keys write [:status :reason]))
                  (= :refused (:status commit)) (merge result (select-keys commit [:status :reason]))
                  :else (finish-chain result pin handed outcome)))))))))))

(defn enact!
  "Require a committed P1 reading before selection. Each checked step is
  written and committed by K6. Only a passing observation adds a fill."
  ([path pin handed above receipt record-text]
   (enact! path pin handed above nil receipt record-text))
  ([path pin handed above judge receipt record-text]
   (enact! path pin handed above judge receipt record-text nil))
  ([path pin handed above judge receipt record-text catalogue]
   (let [before (snapshot path)
         selection (select-dispatch before pin handed above judge catalogue)]
     (if-let [record (:dispatch selection)]
       (continue-chain! before pin handed (:decision selection) record receipt record-text
                        (write/utc-minute) catalogue)
       selection))))
