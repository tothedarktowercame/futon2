(ns futon2.aif.wm.click-ending-test
  "The page and briefing say what a step cost and what a click taught
   (P-A9-52C). Records are made by clicks with the loopback seats of
   click-entry-test, except where a test says otherwise."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.click-briefing :as briefing]
            [futon2.aif.wm.click-ending :as ending]
            [futon2.aif.wm.click-entry :as entry]
            [futon2.aif.wm.click-entry-test]
            [futon2.aif.wm.click-steps :as page]
            [futon2.aif.wm.cost-store :as ledger]
            [futon2.aif.wm.learned-preferences :as preferences]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-cost :as table]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.seat-jobs-test]))

(def ^:private with-click @#'futon2.aif.wm.click-entry-test/with-click)
(def ^:private with-run @#'futon2.aif.wm.click-entry-test/with-run)
(def ^:private with-overlap @#'futon2.aif.wm.click-entry-test/with-overlap)

(defn- read-edn [result file]
  (edn/read-string (slurp (io/file (:directory result) file))))

(defn- ending-page [result]
  (ending/read-page (:directory result)))

(defn- brief [result machine]
  (briefing/page (cond-> (briefing/read-clicks [(:directory result)])
                   machine (assoc :machine machine))))

(defn- machine [options]
  {:costs (:value (ledger/read-costs (:root options)))
   :preferences (:value (ledger/read-preferences (:root options)))})

(defn- left-by [result]
  (let [click (first (:clicks (briefing/read-clicks [(:directory result)])))]
    (ending/tables-after (merge (:ending click) (:learning click)) (:moves click))))

(defn- says [text & parts]
  (doseq [part parts] (is (str/includes? text part) text)))

(defn- never-says [text & parts]
  (doseq [part parts] (is (not (str/includes? text part)) text)))

(defn- saved [options]
  (:saved (store/read-store (io/file (:root options) "saved"))))

(def ^:private start-costs
  ;; LifecycleCostLearning.Example.startLaw: 81/84 (printed 27/28) and 1/84.
  (str "low " (page/number-text 27/28) ", medium " (page/number-text 1/84) ", high " (page/number-text 1/84)
       ", over budget " (page/number-text 1/84) ", from 0 measurements"))

(def ^:private one-high
  ;; The attempt column after one whole high reading: (seed + 1) / 11.
  (str "low " (page/number-text 135/154) ", medium " (page/number-text 5/462) ", high " (page/number-text 47/462)
       ", over budget " (page/number-text 5/462) ", from 1 measurement"))

(deftest first-with-cost-reads-the-table-in-force
  ;; WholeClickDelivered.firstWithCost and actualFirst at 58c9dbb474:
  ;; fit and type at low, the attempt whole at high, delivered.
  (with-run :passing-witness
    (fn [{:keys [options]}]
      (let [result (entry/click! (assoc options :length 4 :low 8000 :medium 24000))
            text (ending-page result)
            close (read-edn result "close.edn")]
        (is (= [:delivered 3] ((juxt :kind :moves) result)))
        (is (= (table/initial-costs) (read-edn result "costs-before.edn")))
        (says text
              (str "The choice between attempting and stopping read these expected costs. Of an attempt: "
                   start-costs ". Of stopping: " start-costs ".")
              "Measured; no choice reads it yet."
              "What this click taught:"
              (str "Layer 1: the class “" (str/replace (name (:class close)) "-" " ") "”.")
              "Layer 3, the attempt at move 3: a pass at high cost. It moves the weight of that cell."
              (str "a pass at high cost " (page/number-text 4/33) " to " (page/number-text 73/363))
              "A layer's weights always add to 1")
        ;; Only the attempt reads the table, so it is told once.
        (is (= 1 (count (re-seq #"read these expected costs" text))))
        (is (= 2 (count (re-seq #"Measured; no choice reads it yet\." text))))))))

(defn- second-click-set
  "A missing job that only the second click's judge has: the loopback
   seat reports no token count for job-judge once the flag is set."
  [flag]
  (reify clojure.lang.IPersistentSet
    (contains [_ k] (and @flag (= k "job-judge")))
    (get [_ k] (when (and @flag (= k "job-judge")) k))
    (disjoin [this _] this)
    (count [_] (if @flag 1 0))
    (cons [this _] this)
    (empty [this] this)
    (equiv [this other] (identical? this other))
    (seq [_] (when @flag (list "job-judge")))))

(deftest counted-partial-keeps-its-names
  ;; WholeClickDelivered.counted at 58c9dbb474: a whole high attempt in one
  ;; click, then a partial medium attempt in the next. The partial keeps
  ;; its names and adds nothing to the counts.
  (let [flag (atom false)]
    (#'futon2.aif.wm.seat-jobs-test/with-repo
     (fn [repo]
    (with-click {:fill (mapv #(assoc % :artifact (select-keys repo [:repo :commit]))
                             [{:value :passing-witness :assumed ["A1"]} {:value :passing-witness}])
                 :missing-jobs (second-click-set flag)}
      (fn [{:keys [options input]}]
        (#'futon2.aif.wm.click-entry-test/seed! options "a" (#'futon2.aif.wm.click-entry-test/overlap input 3/5))
        (let [opts (assoc options :length 1 :low 4000 :medium 24000)
              one (entry/click! opts)
              first-brief (brief one (machine options))
              _ (reset! flag true)
              two (entry/click! opts)
              after (:costs (machine options))
              seed (:counts (table/initial-costs))
              text (ending-page two)
              layer-3 (slurp (io/file (:directory two) "moves/1/layer-3.txt"))
              briefing (brief two (machine options))]
          (is (= [:attempt-fill "A9"] (:action (read-edn one "moves/1/record.edn"))))
          (is (= [:whole :high] (get-in (read-edn one "moves/1/record.edn") [:receipt :mark])))
          (is (= [:incomplete :medium ["job-judge"]] (get-in (read-edn two "moves/1/record.edn") [:receipt :mark])))
          (is (= (inc (get-in seed [:attempt-fill :high])) (get-in after [:counts :attempt-fill :high])))
          (is (= (get-in seed [:attempt-fill :medium]) (get-in after [:counts :attempt-fill :medium])))
          (is (= [1 0] ((juxt :partial :unknown) after)))
          (says text
                (str "Of an attempt: " one-high ". Of stopping: " start-costs ".")
                "tokens were counted; the cost of job-judge could not be measured."
                "Layer 3, the attempt at move 1: a pass; its cost was not measured, so nothing was learned.")
          (never-says text "This step cost")
          (says layer-3 "1 reading moved a weight.")
          ;; The click's own files give what the machine now holds.
          (is (= (machine options) (left-by two)))
          ;; A briefing made again after a later click says the same.
          (is (= first-brief (brief one (machine options))))
          (says first-brief "Costs so far: 1 whole, 0 in part, 0 unknown.")
          (says briefing "Costs so far: 1 whole, 1 in part, 0 unknown."
                "Layer 3's preference rests on 1 reading."
                "The starting weights are provisional, with strength 10."))))))))

(deftest unknown-delivery-says-both
  ;; WholeClickDelivered.unknownDelivery: the passing fill is saved before
  ;; the cut, so delivery is read from the save while the ending reports
  ;; the unknown cost.
  (with-run :unmetered
    (fn [{:keys [options]}]
      (let [result (entry/click! (dissoc options :length))
            text (ending-page result)]
        (is (= [:unmeasured [:unknown ["job-worker" "job-judge"]]] ((juxt :kind :mark) result)))
        (is (lifecycle/delivered (get (saved options) "a")))
        (says text "The work was saved. The click stopped because the cost of job-worker, job-judge could not be measured."
              "The mission is delivered."
              "Layer 3, the attempt at move 3: a pass; its cost was not measured, so nothing was learned.")
        (says (brief result nil) "1 click stopped at an unmeasured step. 1 of those delivered the mission.")))))

(deftest no-named-job-is-never-all-measured
  ;; By hand: LifecycleCostLearning.Measurement with an empty job list.
  ;; The frame's step-cost/mark gives one only for a step with no exchange.
  (let [text (ending/unmeasured-text [:unknown []] [:attempt-fill "a"])]
    (says text "no job was named")
    (never-says text "all measured"))
  (says (ending/step-cost-text {:kind :attempt-fill :mark [:incomplete :low []]} nil) "no job was named"))

(deftest a-failed-attempt-moves-no-weight
  ;; LifecycleGuardedPreference: a recorded mismatch is read but guarded.
  ;; The cost column still learns, so the next hole score is the one
  ;; under the starting preference (lifecycle-cost-test learned-scores).
  (with-overlap 3/5 [{:value :recorded-mismatch :assumed ["A1"]}]
    (fn [options _]
      (let [result (entry/click! (assoc options :length 1 :low 8000 :medium 24000))
            text (ending-page result)
            book (:preferences (machine options))
            first-choice (slurp (io/file (:directory result) "moves/1/layer-3.txt"))
            next-choice (slurp (io/file (:directory result) "last-choice/layer-3.txt"))]
        (is (= [:whole :high] (get-in (read-edn result "moves/1/record.edn") [:receipt :mark])))
        (is (= (get-in (preferences/initial-book) [:lower :counts]) (get-in book [:lower :counts])))
        (says text "Layer 3, the attempt at move 1: a recorded mismatch at high cost. Read, but moves no weight."
              "No layer 3 weight moved.")
        (never-says text "It moves the weight of that cell.")
        (says first-choice (str "G " (page/number-text 2.105226M)) (str "G " (page/number-text 2.819864M)))
        (says next-choice (str "G " (page/number-text 2.166739M)))))))

(deftest a-cut-click-has-no-class
  ;; WholeClick.TraceOn.endingClass: an unmeasured typing before delivery.
  (with-click {:missing-jobs #{"job-reader"}}
    (fn [{:keys [options]}]
      (let [result (entry/click! (assoc options :length 4))
            text (ending-page result)]
        (is (= [:unmeasured 2] ((juxt :kind :moves) result)))
        (is (nil? (:class (read-edn result "close.edn"))))
        (says text "Layer 1: no class, because the click was cut by an unmeasured cost before the mission was delivered."
              "Layer 3: no attempt was read.")
        (says (brief result nil) "1 click stopped at an unmeasured step. 0 of those delivered the mission.")))))

(deftest a-click-without-any-of-this-is-unchanged
  ;; Remove the starting tables and the close record, as in a click made
  ;; before they were written. Nothing of this packet is told, by the
  ;; page or by the briefing.
  (with-run :passing-witness
    (fn [{:keys [options]}]
      (let [result (entry/click! (assoc options :length 4))
            dir (:directory result)]
        (doseq [file ["costs-before.edn" "preferences-before.edn" "close.edn"]]
          (io/delete-file (io/file dir file)))
        (never-says (ending-page result) "expected costs" "Measured; no choice" "What this click taught")
        (never-says (brief result nil) "Costs so far" "Preference tallies" "strength")))))

(deftest a-return-for-not-better-reads-both-costs
  ;; LifecycleClick line 3781: notBetter comes from not beats, and beats is
  ;; liveWins on the readout's cost table. After one whole attempt reading
  ;; the attempt column rests on one measurement.
  (with-run :recorded-mismatch
    (fn [{:keys [options]}]
      (let [result (entry/click! (assoc options :length 4))
            text (ending-page result)]
        (is (= [:returned [["initial" [:not-better]]]] ((juxt :kind :reasons) result)))
        (says text "The choice to stop rather than attempt again read these expected costs. Of an attempt: "
              "from 1 measurement. Of stopping: "
              "The wait before the return: no result at low cost. Read, but moves no weight.")))))

(deftest a-return-without-a-wait-receipt-says-so
  ;; WholeClick.TraceOn.learnWait: a return whose wait has no receipt is
  ;; still read, and the page says that it is missing. By hand.
  (let [base {:ended :returned :kind :returned :reasons [["initial" [:not-better]]]
              :preferences-before (preferences/initial-book)
              :close-record {:id "click" :class nil}}]
    (says (ending/taught-text (assoc base :wait nil) [])
          "The wait before the return: no result; its cost receipt is missing, so nothing was learned.")
    (never-says (ending/taught-text base []) "The wait before the return")))

(deftest missing-offers-file-is-said-only-beside-an-existing-record
  (let [record {:action [:fit-row "initial"] :before {:trail []} :after {:trail []}}
        fit {:record record :saved? true}
        noted (assoc fit :offers {:status :refused :reason :old-format})
        ending {:mission "a" :kind :length-reached :length 2}
        without (ending/page ending nil [fit fit])
        partial (ending/page ending nil [noted fit])]
    (is (not (str/includes? without "offers file")))
    (is (= 1 (count (re-seq #"offers file for this fit request was not written" partial))))
    (is (str/includes? partial "The pattern offers record could not be read: :old-format."))))

(deftest offers-page-uses-the-recorded-verdict-even-when-the-words-differ
  (let [pattern ["press" "v1"]
        note {:pattern pattern :judgment {:tension false :ground true :result true
                                          :said :fits :words "Only one corner."}}
        record {:action [:fit-row "initial"] :before {:trail []}
                :after {:trail [[:fitted note :could-not-say nil]]}}
        offers {:offered [pattern] :not-judged []
                :judged [{:place 0 :pattern pattern :judge "reader" :said :fits
                          :verdict :could-not-say :words "Only one corner." :coverage nil}]}
        text (ending/page {:mission "a" :kind :length-reached :length 1}
                          nil [{:record record :saved? true :offers offers}])]
    (is (str/includes? text "the judge could not say whether it fits."))
    (is (str/includes? text "The judge said it fits, but answered no to: is there a tension here."))
    (is (not (str/includes? text "It counts as not fitting.")))))
