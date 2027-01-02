(ns futon2.aif.wm.operator-answer-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.click-briefing :as briefing]
            [futon2.aif.wm.cost-store :as ledger]
            [futon2.aif.wm.learned-preferences :as preferences]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-click-test :as local]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.lifecycle-naming :as naming]
            [futon2.aif.wm.lifecycle-naming-test :as name-fixture]
            [futon2.aif.wm.saved-name :as saved-name]
            [futon2.aif.wm.operator-answer :as answer]
            [futon2.aif.wm.occasion-log-test :as occasion-fixture]
            [futon2.aif.wm.occasion-store :as occasions]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.saved-store-test :as disk]
            [futon2.aif.wm.selection-feasibility :as feasibility]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as example]))

(def ^:private failed-run
  (delay (whole/click example/input example/misses)))

(def ^:private words "The checker can now be run.")
(def ^:private receipt "operator receipt")

(defn- with-return [test-fn]
  (#'disk/with-directory
    (fn [directory]
      (let [directory (.resolve directory "saved")
            saved (get-in @failed-run [:store "a"])
            patterns [(ffirst (second example/fit-reply))]
            written (store/write! directory {} (#'disk/work saved patterns))]
        (is (= :written (:status written)))
        (test-fn directory saved patterns)))))

(defn- read-a [directory]
  (get-in (store/read-store directory) [:saved "a"]))

(defn- chances [saved]
  [(lifecycle/prior saved local/fill) (:chance (feasibility/from-save saved))])

(deftest answer-on-return-uses-the-layer-restorations-and-keeps-the-supply
  ;; SelectionFeasibilityClicks.Answer.answerOnce.
  (with-return
    (fn [directory before patterns]
      (let [peer (assoc-in example/fresh [:mission :entry :id] "e")
            peer-file (.resolve directory "e.edn")]
        (is (= :written (:status (store/write! directory (store/read-store directory) (#'disk/work peer)))))
        (let [peer-bytes (#'disk/bytes-of peer-file)
              result (answer/write! (.getParent directory) "a" 3 words receipt true nil)
              after (read-a directory)
              msg [:operator-answer 3 words receipt true ["initial"]]]
          (is (= {:status :written :file "a.edn" :restored ["initial"]} result))
          (is (= [1/10 2/11] (chances before)))
          (is (= [1/2 2/3] (chances after)))
          (is (= (conj (:trail before) msg) (:trail after)))
          (is (seq patterns))
          (is (= patterns (get-in (store/read-store directory) [:patterns "a"])))
          (is (= peer-bytes (#'disk/bytes-of peer-file)))
          (let [bytes (#'disk/bytes-of (.resolve directory "a.edn"))]
            (is (= {:status :not-answerable} (answer/write! (.getParent directory) "a" 3 words receipt true nil)))
            (is (= bytes (#'disk/bytes-of (.resolve directory "a.edn"))))))))))

(deftest no-then-yes-on-a-return-length-and-bare-entry
  ;; LifecycleClick.afterNo and SelectionFeasibilityClicks.Checkpoint.noThenYes.
  (let [returned (get-in @failed-run [:store "a"])
        bare (get-in @failed-run [:record :trace :last])
        length (lifecycle/append-passive bare [:length-reached 3 true true [] false])]
    (doseq [[initial index] [[returned 3] [length 3] [bare 2]]]
      (#'disk/with-directory
        (fn [root]
          (let [directory (.resolve root "saved")]
            (is (= :written (:status (store/write! directory {} (#'disk/work initial)))))
            (is (= {:status :written :file "a.edn" :restored []}
                   (answer/write! root "a" index "Still blocked" "n1" false nil)))
            (let [first-no (read-a directory)]
              (is (= (update initial :trail conj [:operator-answer index "Still blocked" "n1" false []]) first-no))
              (is (= [1/10 2/11] (chances first-no)))
              (is (= :not-answerable (:status (answer/write! root "a" index "Still blocked" "n1" false nil))))
              (is (= :written (:status (answer/write! root "a" index "Still no" "n2" false nil))))
              (let [second-no (read-a directory)]
                (is (= (update first-no :trail conj [:operator-answer index "Still no" "n2" false []]) second-no))
                (is (= [1/10 2/11] (chances second-no)))
                (is (= :written (:status (answer/write! root "a" index words receipt true nil))))
                (is (= [1/2 2/3] (chances (read-a directory))))
                (let [bytes (#'disk/bytes-of (.resolve directory "a.edn"))]
                  (is (= :not-answerable (:status (answer/write! root "a" index "Another answer" "fresh" false nil))))
                  (is (= bytes (#'disk/bytes-of (.resolve directory "a.edn")))))))))))))

(deftest a-later-work-entry-closes-the-older-ending
  (with-return
    (fn [directory before patterns]
      (let [fit (first (:trail before))
            later (update before :trail conj fit)
            path (.resolve directory "a.edn")]
        (is (= :written (:status (store/write! directory (store/read-store directory) (#'disk/work later patterns)))))
        (let [bytes (#'disk/bytes-of path)]
          (is (= :not-answerable (:status (answer/write! (.getParent directory) "a" 3 words receipt true nil))))
          (is (= bytes (#'disk/bytes-of path))))))))

(deftest a-newer-click-makes-the-answer-stale
  (with-return
    (fn [directory before patterns]
      (let [write store/write!
            newer (update before :trail conj (first (:trail before)))
            result (with-redefs [store/write!
                                 (fn [dir previous record]
                                   (is (= :written (:status (write dir previous (#'disk/work newer patterns)))))
                                   (write dir previous record))]
                     (answer/write! (.getParent directory) "a" 3 words receipt true nil))]
        (is (= [:refused :stale] ((juxt :status :refusal) result)))
        (is (= newer (read-a directory)))))))

(deftest inputs-are-refused-before-the-store-is-read
  (with-redefs [store/read-store (fn [& _] (throw (AssertionError. "store was read")))]
    (doseq [[index words ticket yes reason]
            [[0 " " receipt true :blank-words] [0 words nil true :blank-receipt]
             [-1 words receipt true :invalid-index] [1/2 words receipt true :invalid-index]
             [1.0 words receipt true :invalid-index] [0 words receipt :yes :invalid-answer]]]
      (is (= {:status :refused :refusal reason}
             (answer/write! nil "a" index words ticket yes nil))))))

(deftest no-save-and-read-or-comparison-refusals
  (#'disk/with-directory
    (fn [directory]
      (is (= {:status :no-save} (answer/write! directory "absent" 0 words receipt true nil)))
      (is (empty? (#'disk/names-in directory)))
      (with-redefs [store/read-store (constantly {:refusal :saved-store :failures [{:file "x.edn"}]})]
        (is (= {:status :refused :refusal :saved-store :failures [{:file "x.edn"}]}
               (answer/write! directory "a" 0 words receipt true nil))))))
  (with-return
    (fn [directory before _]
      (let [failure {:refusal [:comparison :unseparated]}]
        (with-redefs [lifecycle/answer (constantly failure)
                      store/write! (fn [& _] (throw (AssertionError. "refusal was written")))]
          (is (= (assoc failure :status :refused) (answer/write! (.getParent directory) "a" 3 words receipt true nil))))
        (is (= before (read-a directory)))))))

(defn- recorded-click [directory after ending]
  {:directory directory
   :decision {:kind :work :row {:id "a"} :patterns []}
   :ending ending
   :moves [{:n 1 :record {:after after :before after} :write {:status :written}}]})

(deftest the-briefing-previews-only-the-latest-save
  (let [machine {:costs (cost/initial-costs) :preferences (preferences/initial-book)}
        bare (get-in @failed-run [:record :trace :last])
        old (recorded-click "2027-01-01T10:00:00Z" bare
                            {:kind :length-reached :length 3 :moves 1 :saved "a.edn"
                             :length-entry [:length-reached 3 true true [] false]})
        low (get-in @failed-run [:store "a"])
        yes (lifecycle/answer low 3 words receipt true)
        newer (recorded-click "2027-01-01T11:00:00Z" yes nil)
        no (lifecycle/answer low 3 "Still blocked" "later" false)
        latest (recorded-click "2027-01-01T11:00:00Z" no nil)
        page (briefing/page {:machine machine :clicks [old]})
        one (briefing/page {:machine machine :clicks [old latest]})
        closed (briefing/page {:machine machine :clicks [newer old]})
        no-change (briefing/page {:machine machine :clicks [(recorded-click "2027-01-01T09:00:00Z" example/typed nil)]})
        notice "a, saved entry 3. A yes would restore \"initial\" from 1/10 to 1/2. The mission's chance of useful work is 2/11 now and would be 2/3 after a yes."]
    (is (str/includes? page notice))
    (is (= 1 (count (filter #{notice} (str/split-lines one)))))
    (is (= one (briefing/page {:machine machine :clicks [latest old]})))
    (is (not (str/includes? closed "The machine goes on without an answer.")))
    (is (not (str/includes? no-change "The machine goes on without an answer.")))))

(defn- high-stop [id]
  {:id id :kind :stop :mark [:whole :high]})

(defn- stop-table [n]
  (cost/carry-costs (cost/initial-costs)
                   (mapv #(high-stop (str "stop-" %)) (range n))))

(defn- machine-files! [root costs]
  (is (= :written (:status (ledger/write-costs! root nil costs))))
  (is (= :written (:status (ledger/write-preferences! root nil (preferences/initial-book))))))

(defn- table-bytes [root]
  (mapv (fn [name] (#'disk/bytes-of (.resolve root name))) ["costs.edn" "preferences.edn"]))

(deftest a-yes-uses-starting-or-learned-comparisons
  ;; WholeClick.Example.failedRun and SelectionFeasibilityClicks.Answer.answerOnce.
  ;; The four-stop result (1/10) is the scratch proof in V-LEAN-146, line 23.
  (doseq [[n expected restored] [[0 1/2 ["initial"]] [4 1/10 []]]]
    (with-return
      (fn [directory before _]
        (let [root (.getParent directory)]
          (machine-files! root (stop-table n))
          (let [bytes (table-bytes root)
                result (answer/write! root "a" 3 words receipt true nil)
                after (read-a directory)]
            (is (= 1/10 (first (chances before))))
            (is (= {:status :written :file "a.edn" :restored restored} result))
            (is (= expected (first (chances after))))
            (is (= [:operator-answer 3 words receipt true restored] (peek (:trail after))))
            (is (not (contains? after :current)))
            (is (= bytes (table-bytes root)))))))))

(deftest a-saved-wait-is-carried-before-the-answer
  ;; Same four stops as V-LEAN-146. The last wait has a saved return
  ;; but the process died before recording its write result and tables.
  (with-return
    (fn [directory before _]
      (let [root (.getParent directory)
            click "2027-01-01T10:00:00Z"
            receipt-on-disk (high-stop (str click "/wait"))
            wait (io/file (str root) "clicks" click "wait.edn")
            costs (stop-table 3)]
        (machine-files! root costs)
        (io/make-parents wait)
        (spit wait (pr-str {:receipt receipt-on-disk :id "a" :after before}))
        (is (= {:status :written :file "a.edn" :restored []}
               (answer/write! root "a" 3 words receipt true nil)))
        (is (= 1/10 (first (chances (read-a directory)))))
        (is (= {:value (cost/update-costs costs receipt-on-disk)} (ledger/read-costs root)))
        (is (= {:value (whole/learn-wait {:ending [:returned] :wait receipt-on-disk}
                                         (preferences/initial-book))}
               (ledger/read-preferences root)))))))

(deftest table-refusals-leave-the-save-byte-for-byte
  (doseq [[file table broken reason] [["costs.edn" :costs nil :missing]
                                     ["preferences.edn" :preferences nil :missing]
                                     ["costs.edn" :costs "{" :edn]
                                     ["preferences.edn" :preferences "{}" :invalid-preference-book]]]
    (with-return
      (fn [directory _ _]
        (let [root (.getParent directory)
              mission (.resolve directory "a.edn")
              original (#'disk/bytes-of mission)
              path (io/file (str root) file)]
          (machine-files! root (cost/initial-costs))
          (if broken (spit path broken) (is (.delete path)))
          (is (= {:status :refused :refusal table :reason reason}
                 (answer/write! root "a" 3 words receipt true nil)))
          (is (= original (#'disk/bytes-of mission)))
          (is (= broken (when (.exists path) (slurp path)))))))))


(deftest previews-and-written-answers-agree-with-both-tables
  (doseq [[n expected] [[0 1/2] [4 1/10]]]
    (with-return
      (fn [directory before _]
        (let [root (.getParent directory)
              click (recorded-click "2027-01-01T10:00:00Z" before nil)]
          (machine-files! root (stop-table n))
          (let [machine {:costs (:value (ledger/read-costs root))
                         :preferences (:value (ledger/read-preferences root))}
                checkpoint (table-bytes root)
                page (briefing/page {:clicks [click] :machine machine})
                result (answer/write! root "a" 3 words receipt true nil)
                after (read-a directory)
                clause (str "The mission's chance of useful work is " (second (chances before))
                            " now and would be " (second (chances after)) " after a yes.")]
            (is (= :written (:status result)))
            (is (= expected (first (chances after))))
            (is (= [2/11 2/3] (mapv (comp second chances) [before after])))
            (is (str/includes? page (str "a, saved entry 3. "
                                        (when (seq (:restored result))
                                          (str "A yes would restore \"initial\" from 1/10 to " expected ". "))
                                        clause)))
            (is (= (boolean (seq (:restored result))) (str/includes? page "A yes would restore")))
            (is (= checkpoint (table-bytes root)))))))))

(deftest missing-machine-tables-leave-the-preview-unknown
  (let [before (get-in @failed-run [:store "a"])
        click (recorded-click "2027-01-01T10:00:00Z" before nil)]
    (with-redefs [whole/answer-machine (fn [& _] (throw (AssertionError. "preview guessed a table")))]
      (doseq [[machine expected] [[nil "the cost table and preference book were not both supplied"]
                                 [{:refusal :costs :reason :missing} "the cost table could not be read (missing)"]
                                 [{:refusal :preferences :reason :edn} "the preference book could not be read (edn)"]]]
        (let [page (briefing/page {:clicks [click] :machine machine})]
          (is (str/includes? page (str "a, saved entry 3. The effect of a yes was not worked out because " expected ".")))
          (is (not (str/includes? page "A yes would restore")))
          (is (not (str/includes? page "The mission's chance of useful work is"))))))))

(defn- naming-turn [saved proposal]
  (naming/turn name-fixture/input saved name-fixture/view proposal))

(defn- with-purpose [test-fn]
  (#'disk/with-directory
    (fn [root]
      (let [directory (.resolve root "saved")
            opened (:closed (naming-turn name-fixture/fresh name-fixture/finding))]
        (is (= :written (:status (store/write! directory {} (#'disk/work opened)))))
        (test-fn root directory opened)))))

(defn- read-b [directory]
  (get-in (store/read-store directory) [:saved "b"]))

(deftest purpose-answer-saves-the-operators-benefit
  ;; WholeClickNaming.purposeAnswer. The words supply the link and
  ;; append the same operator answer, with no row restored for this reason.
  (with-purpose
    (fn [root directory opened]
      (machine-files! root (stop-table 4))
      (let [tables (table-bytes root)
            words "  Give a reproducible check.\r\nÉpreuve.  "
            result (answer/write! root "b" 1 words receipt true name-fixture/file-row)
            saved (read-b directory)]
        (is (= {:status :written :file "b.edn" :restored []} result))
        (is (= [:single words] (get-in saved [:mission :entry :link])))
        (is (= (conj (:trail opened) [:operator-answer 1 words receipt true []]) (:trail saved)))
        (is (= {:origin [:operator 2] :row (assoc name-fixture/file-row :kind [:single words] :link words)}
               (saved-name/read-row name-fixture/file-row saved)))
        (is (= tables (table-bytes root)))))))

(deftest after-naming-the-earlier-purpose-is-still-open
  ;; WholeClickNaming.afterNaming and openAfter. A negative answer and
  ;; a later reviewed refusal with its one-move ending preserve the question.
  (with-purpose
    (fn [root directory opened]
      (is (= {:status :written :file "b.edn" :restored []}
             (answer/write! root "b" 1 "Still thinking" "no" false nil)))
      (let [no (read-b directory)
            later (:closed (naming-turn no [:propose (assoc @#'disk/disk-naming-answer :verdict :not-stated)]))
            tables (table-bytes root)]
        (is (= (conj (:trail opened) [:operator-answer 1 "Still thinking" "no" false []]) (:trail no)))
        (is (= 1 (saved-name/open-purpose name-fixture/file-row no)))
        (is (= :written (:status (store/write! directory (store/read-store directory) (#'disk/work later)))))
        (is (= [:naming :returned :operator-answer :naming :length-reached] (mapv first (:trail later))))
        (is (= 1 (saved-name/open-purpose name-fixture/file-row later)))
        (is (= {:status :written :file "b.edn" :restored []}
               (answer/write! root "b" 1 words receipt true name-fixture/file-row)))
        (let [saved (read-b directory)]
          (is (= (conj (:trail later) [:operator-answer 1 words receipt true []]) (:trail saved)))
          (is (= [:operator 5] (saved-name/origin name-fixture/file-row saved))))
        (is (= tables (table-bytes root)))))))

(deftest closed-purpose-refuses-each-superseding-case
  ;; WholeClickNaming.closedPurpose: the link, the file's kind, the pin,
  ;; and the open suffix are all necessary. A closed save keeps its bytes.
  (with-purpose
    (fn [root directory opened]
      (machine-files! root (cost/initial-costs))
      (let [row name-fixture/file-row
            accepted (:closed (naming-turn opened [:propose @#'disk/disk-naming-answer]))
            yes (lifecycle/answer opened 1 "Already answered" "legacy" true)
            newer (:closed (naming-turn opened name-fixture/finding))
            file (.resolve directory "b.edn")
            tables (table-bytes root)]
        (is (nil? (get-in yes [:mission :entry :link])))
        (is (= 3 (saved-name/open-purpose row newer)))
        (doseq [[case saved row] [[:accepted accepted row]
                                 [:already-answered yes row]
                                 [:changed-text opened (assoc-in row [:pin :sha256] "new")]
                                 [:newer-purpose newer row]
                                 [:another-missions-row opened (assoc row :id "a")]
                                 [:named-file opened (assoc row :kind [:single "File name"] :link "File name")]]]
          (let [published (store/write! directory (store/read-store directory) (#'disk/work saved))
                bytes (#'disk/bytes-of file)]
            (is (contains? #{:written :unchanged} (:status published)) (name case))
            (is (= {:status :not-answerable} (answer/write! root "b" 1 words receipt true row)) (name case))
            (is (= bytes (#'disk/bytes-of file)) (name case))
            (is (= tables (table-bytes root)) (name case))))))))

(deftest a-purpose-yes-without-a-file-row-writes-nothing
  (with-purpose
    (fn [root directory _]
      (let [file (.resolve directory "b.edn")
            bytes (#'disk/bytes-of file)
            expected {:status :refused :refusal :mission-row}]
        (is (= expected (answer/write! root "b" 1 words receipt true nil)))
        (is (= #{"saved"} (#'disk/names-in root)))
        (machine-files! root (cost/initial-costs))
        (let [tables (table-bytes root)]
          (is (= expected (answer/write! root "b" 1 words receipt true nil)))
          (is (= bytes (#'disk/bytes-of file)))
          (is (= tables (table-bytes root))))))))

(deftest a-purpose-reader-refusal-keeps-its-reason-and-position
  (with-purpose
    (fn [root directory _]
      (let [file (.resolve directory "b.edn")
            bytes (#'disk/bytes-of file)
            refusal {:status :refused :reason :malformed-naming :index 0}]
        (with-redefs [saved-name/purpose-at (constantly refusal)]
          (is (= refusal (answer/write! root "b" 1 words receipt true name-fixture/file-row))))
        (is (= bytes (#'disk/bytes-of file)))
        (is (= #{"saved"} (#'disk/names-in root)))))))

(deftest the-briefing-does-not-preview-a-purpose-as-an-ordinary-yes
  (let [opened (:closed (naming-turn name-fixture/fresh name-fixture/finding))
        record (assoc-in (recorded-click "2027-01-01T10:00:00Z" opened nil) [:decision :row :id] "b")
        machine {:costs (cost/initial-costs) :preferences (preferences/initial-book)}
        preview whole/answer-machine
        calls (atom [])]
    (with-redefs [whole/answer-machine (fn [& args]
                                       (swap! calls conj args)
                                       (apply preview args))]
      (let [page (briefing/page {:machine machine :clicks [record]})
            missing-tables (briefing/page {:clicks [record]})]
        (is (empty? @calls))
        (is (not (str/includes? page "b, saved entry 1.")))
        (is (not (str/includes? missing-tables "b, saved entry 1.")))
        (is (not (str/includes? page "after a yes")))))))

(defn- occasion-file [saved]
  {:form 1 :mission-id "a" :pending [] :trail (long (count (:trail saved)))
   :through {:click "the-previous-click" :move 1}
   :log [(assoc-in (occasion-fixture/typing-opening "initial") [1 :need :mission] "a")]})

(deftest operator-help-is-written-only-after-the-save
  (with-return
    (fn [directory before _]
      (let [root (.getParent directory)
            old (occasion-file before)
            real-write occasions/write-occasion!
            observed (atom nil)]
        (let [made (real-write root "a" nil old)]
          (is (= :written (:status made)) (pr-str made)))
        (with-redefs [occasions/write-occasion! (fn [root id previous value]
                                                (reset! observed (peek (:trail (read-a directory))))
                                                (real-write root id previous value))]
          (is (= {:status :written :file "a.edn" :restored ["initial"]}
                 (answer/write! root "a" 3 words receipt true nil))))
        (is (= [:operator-answer 3 words receipt true ["initial"]] @observed))
        (let [value (:value (occasions/read-occasion root "a"))
              [tag h] (peek (:log value))]
          (is (= (:through old) (:through value)))
          (is (= (inc (:trail old)) (:trail value)))
          (is (= :helped tag))
          (is (and (integer? (:date h)) (<= 1000000000000000000 (:date h))))
          (is (= {:id "initial" :need (get-in old [:log 0 1 :need])
                  :receipt receipt :mark nil :use :unknown :predecessor nil}
                 (dissoc h :date))))))))

(deftest occasion-file-refusals-leave-the-answer-saved
  (doseq [[failure expected] [[{:status :refused :refusal :compare} :compare]
                              [nil :edn]]]
    (with-return
      (fn [directory before _]
        (let [root (.getParent directory)
              old (occasion-file before)
              file (io/file (str root) "occasions" "a.edn")]
          (let [made (occasions/write-occasion! root "a" nil old)]
            (is (= :written (:status made)) (pr-str made)))
          (when-not failure (spit file "{"))
          (is (= {:status :written :file "a.edn" :restored ["initial"] :occasion-refusal expected}
                 (with-redefs [occasions/write-occasion! (constantly failure)]
                   (answer/write! root "a" 3 words receipt true nil))))
          (is (= [:operator-answer 3 words receipt true ["initial"]] (peek (:trail (read-a directory)))))
          (if failure
            (is (= old (:value (occasions/read-occasion root "a"))))
            (is (= "{" (slurp file)))))))))

(deftest no-occasion-file-creates-none
  (with-return
    (fn [directory _ _]
      (let [root (.getParent directory)]
        (is (= {:status :written :file "a.edn" :restored ["initial"]}
               (answer/write! root "a" 3 words receipt true nil)))
        (is (not (.exists (io/file (str root) "occasions"))))))))
