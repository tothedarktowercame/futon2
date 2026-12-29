(ns futon2.aif.wm.lifecycle-hole-no-verdict-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.trial :as trial]
            [futon2.aif.wm.lifecycle-claim-belief :as claim]
            [futon2.aif.wm.lifecycle-hole-context :as context]
            [futon2.aif.wm.lifecycle-hole-counts :as counts]
            [futon2.aif.wm.lifecycle-hole-enaction :as enaction]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as fixture]
            [futon2.aif.wm.lifecycle-hole-lines :as lines]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-hole-return-test :as returns]
            [futon2.aif.wm.lifecycle-hole-step :as step]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]
            [futon2.aif.wm.lifecycle-write-back-test :as copies]
            [futon2.aif.wm.plan-ascent :as ascent])
  (:import [java.nio.file Files]
           [java.util Arrays]))

(def states
  {"failed" :ok "error" :ok "timeout" :ok "cancelled" :ok
   "done" :not-a-no-verdict "succeeded" :not-a-no-verdict "deduped" :not-a-no-verdict
   "queued" :job-not-final "accepted" :job-not-final "activating" :job-not-final
   "running" :job-not-final "overrun" :job-not-final "delivered" :job-not-final
   "delivering" :job-not-final "timed-out" :unknown-job-state "unknown" :unknown-job-state})

(defn receipt [state total]
  (assoc (returns/receipt total) :hole-id "A9" :author "claude-67" :judge "plan"
         :job-id "fixture-job" :state state))

(defn with-attempt [habit f]
  (copies/with-repo (fixture/example-text)
    (fn [path]
      (let [table (enaction/snapshot path)
            pin (fixture/pin-for path)
            {:keys [decision dispatch]} (enaction/select-dispatch table pin habit "plan" nil)]
        (f table pin decision (assoc dispatch :handed habit))))))

(deftest final-states-only
  (with-attempt fixture/nine
    (fn [table pin _ record]
      (doseq [[state expected] states]
        (testing state
          (let [result (observation/read-no-verdict table pin record (receipt state 0))]
            (is (= expected (or (:reason result) (:status result))))))))))

(defn refusals [table pin record]
  (let [r (receipt "failed" 0)]
    (mapv (fn [[reason dispatch input]]
            [reason (observation/read-no-verdict table pin dispatch input)])
          [[:no-handed-habit (dissoc record :handed) r]
           [:invalid-dispatch (assoc record :recipient :plan) r]
           [:wrong-hole record (assoc r :hole-id "A4")]
           [:wrong-author record (assoc r :author "someone-else")]
           [:wrong-judge record (assoc r :judge "other")]
           [:invalid-job-id record (assoc r :job-id " ")]
           [:invalid-job-id record (dissoc r :job-id)]
           [:unknown-job-state record (dissoc r :state)]
           [:invalid-tokens record (dissoc r :tokens)]
           [:invalid-tokens record (assoc-in r [:tokens :judge] -1)]
           [:invalid-tokens record (update r :tokens dissoc :instrument)]
           [:supplied-cost record (assoc r :cost :low)]
           [:no-verdict-has-verdict-fields record (assoc r :value nil)]
           [:no-verdict-has-verdict-fields record (assoc r :evidence nil)]
           [:no-verdict-has-verdict-fields record (assoc r :instrument nil)]])))

(deftest refusal-and-source-checks
  (with-attempt fixture/nine
    (fn [table pin decision record]
      (doseq [[reason result] (refusals table pin record)]
        (is (= {:status :refused :reason reason} result))
        (is (identical? result (step/observe-and-finish decision result))))
      (let [r (receipt "failed" 0)
            checked (observation/read-no-verdict table pin record r)
            {back :decision returning :dispatch} (enaction/select-dispatch table pin fixture/only-return "plan" nil)
            returning (assoc returning :handed fixture/only-return)
            returned (observation/read-return table pin returning (returns/receipt 0))]
        (is (= :not-an-attempt (:reason (observation/read-no-verdict table pin returning r))))
        (is (= :stale-decision (:reason (step/observe-and-finish back checked))))
        (is (= :stale-decision (:reason (step/observe-and-finish decision returned))))
        (doseq [bad [(with-meta checked nil) (assoc checked :index 9) (assoc checked :hole-id "A4")
                     (assoc-in checked [:receipt :state] "running") (assoc checked :tokens nil)]]
          (is (= :unchecked-observation (:reason (step/observe-and-finish decision bad))))
          (is (= :unchecked-observation (:reason (claim/claim-unchanged {} bad)))))
        (with-redefs [provisional/settings (assoc-in provisional/settings [:cost-mass :low] 0)]
          (is (= :impossible-cost-cell (:reason (observation/read-no-verdict table pin record r)))))))))

(deftest observed-attempt-uses-its-kept-trial-and-preserves-claims
  (with-attempt fixture/nine
    (fn [table pin decision record]
      (doseq [[total bucket index] returns/cases]
        (let [r (receipt "timeout" total)
              checked (observation/read-no-verdict table pin record r)
              original trial/step
              used (atom nil)
              finished (with-redefs [trial/step (fn [fuel active received]
                                                  (reset! used active)
                                                  (original fuel active received))]
                         (step/observe-and-finish decision checked))
              priors {"A4" 3/4 "A9" 1/4}
              mass (get-in provisional/settings [:cost-mass bucket])
              ;; The common positive nu factor cancels in agrees.
              expected (into {} (for [[id q] priors]
                                  [id (/ (* mass q) (+ (* mass q) (* mass (- 1 q))))]))]
          (is (= {:status :ok :receipt r :tokens (:tokens r) :cell [nil bucket]
                  :index index :hole-id "A9"} checked))
          (is (= {:table table :pin pin :dispatch record} (::observation/source (meta checked))))
          (is (= 1/92 (get-in decision [:models #{:nine} :predicted index])))
          (is (identical? (:trial decision) @used))
          (is (= #{:nine} (:enacted finished)))
          (is (= {:kind :said :value index} (get-in finished [:record :rcv 1])))
          (is (= (assoc (vec (repeat 12 0)) index 1) (ascent/cell-marginal (get-in decision [:trial :model])
                                                          (get-in finished [:record :step 1 :stateEstimate]))))
          (is (= {:status :ok :prior priors :posterior expected} (claim/claim-unchanged priors checked)))
          (is (claim/claim-transition? priors expected checked))
          (is (false? (claim/claim-transition? priors (assoc expected "A9" 1/2) checked))))))))

(defn columns []
  (let [{:keys [cost-mass start-strength start-floor]} provisional/settings
        start #(counts/start-column start-strength start-floor %)]
    {"A4" (start (counts/seed-attempt 3/4 cost-mass))
     "A9" (start (counts/seed-attempt 1/4 cost-mass))
     nil (start (counts/seed-return cost-mass))}))

(deftest increment-and-updated
  (let [before (columns)]
    (doseq [id ["A4" "A9"] [_ _ index] returns/cases]
      (let [learned (counts/learned before id index)
            column (learned id)]
        (is (= 1/8 (get-in before [id index])))
        (is (= 9/8 (column index)))
        (is (= 25/2 (reduce + column)))
        (is (= 9/100 (get (counts/column-forecast column) index)))
        (is (= (update-in before [id index] inc) learned))))))

(defn run-chain [total]
  (with-attempt fixture/nine
    (fn [table pin decision record]
      (let [path (.toPath (io/file (get-in table [:reading :path])))
            before (Files/readAllBytes path)
            result (enaction/continue-chain! table pin fixture/nine decision (dissoc record :handed)
                                             (receipt "cancelled" total) nil)]
        (is (not (Arrays/equals before (Files/readAllBytes path))))
        (is (identical? decision (:decision result)))
        (is (= :ok (get-in result [:write :status]) (get-in result [:commit :status])))
        (is (= [:no-verdict] (mapv :kind (lines/read-lines (:after result) (slurp (str path))))))
        result))))

(deftest accepted-retained-and-exclusive
  (doseq [[total bucket index] returns/cases]
    (let [{:keys [before after up checked claim counts] :as result} (run-chain total)
          rows (:holes after)
          priors {"A1" 1/2 "A4" 3/4 "A9" 1/4}]
      (is (enaction/no-verdict-ok? result))
      (is (enaction/no-verdict-ok? (select-keys result [:choice :dispatch :seen :before :after :up])))
      (is (false? (enaction/enaction-ok? result)))
      (is (false? (enaction/enaction-ok? (assoc result :up {:kind :returned}))))
      (is (nil? (:seen result)))
      (is (= (mapv #(dissoc % :span) (:holes before)) (mapv #(dissoc % :span) rows)))
      (is (= (:exits before) (:exits after)))
      (is (not (context/filled? (nth rows 8))))
      (is (context/waiting-on? rows (nth rows 6) "A9"))
      (is (= {:kind :no-verdict :hole "A9" :cost bucket} up))
      (is (= index (:index checked) (get-in result [:finish :rcv 1 :value])))
      (is (= #{:nine} (:enacted result)))
      (is (= 1 (get (ascent/cell-marginal (get-in result [:decision :trial :model])
                                            (get-in result [:finish :step 1 :stateEstimate])) index)))
      (is (= {:status :ok :prior priors :posterior priors} claim))
      (is (= (update-in (columns) ["A9" index] inc) counts))
      (is (= 9/100 (get (counts/column-forecast (counts "A9")) index)))
      (doseq [bad [(assoc result :seen fixture/passing)
                   (assoc-in result [:after :holes 8 :typing :kind] :filled)
                   (assoc-in result [:dispatch :selected] #{:four})
                   (assoc-in result [:choice :models #{:nine} :hole] "A4")
                   (assoc-in result [:up :hole] "A4")
                   (assoc-in result [:up :cost] (if (= bucket :low) :high :low))
                   (assoc-in result [:up :cost] :unknown)]]
        (is (false? (enaction/no-verdict-ok? bad)))))))

(deftest only-the-selected-column-changes-with-two-attempts
  (let [habit (assoc fixture/both #{:nine} 3)]
    (with-attempt habit
      (fn [table pin decision record]
        (let [result (enaction/continue-chain! table pin habit decision (dissoc record :handed)
                                               (receipt "failed" 60000) nil)]
          (is (= #{:nine} (:enacted result)))
          (is (= (update-in (columns) ["A9" 9] inc) (:counts result))))))))

(deftest rejected-jobs-never-write
  (copies/with-repo (fixture/example-text)
    (fn [path]
      (doseq [[state reason] [["running" :job-not-final] ["done" :not-a-no-verdict]
                              ["unknown" :unknown-job-state]]]
        (let [result (fixture/refusal path fixture/nine "plan" (receipt state 0) nil)]
          (is (= reason (:reason result)))
          (is (nil? (:write result)))
          (is (nil? (:finish result))))))))
