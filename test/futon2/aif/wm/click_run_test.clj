(ns futon2.aif.wm.click-run-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.click-briefing :as brief]
            [futon2.aif.wm.click-briefing-test :as fixtures]
            [futon2.aif.wm.click-entry :as entry]
            [futon2.aif.wm.click-entry-test :as clicks]
            [futon2.aif.wm.click-run :as runs]
            [futon2.aif.wm.cost-store :as ledger]
            [futon2.aif.wm.learned-preferences :as preferences]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.occasion-log-test :as occasion-fixture]
            [futon2.aif.wm.occasion-store :as occasions]
            [futon2.aif.wm.saved-store-test :as disk]
            [futon2.aif.wm.selection-feasibility-test :as history]
            [futon2.aif.wm.click-readings :as readings]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as example])
  (:import [java.io IOException]
           [java.nio.file Files]
           [java.time Instant]))

(defn- choice [raw saved]
  (with-redefs [readings/read-input! (fn [_ store]
                                    (assoc example/input :raw raw :saved store))
                whole/plan (fn [& _] (throw (AssertionError. "The briefing planned a move")))]
    (runs/field-choice {} saved)))

(deftest no-draw-and-no-plan
  (let [field (choice history/pair {})]
    (is (nil? (:target field)))
    (is (= [:draw] (get-in field [:run :record :outcome :refusal])))
    (is (= "On today's field\nTied for first, so none was chosen: a, f."
           (brief/field-text field)))))

(deftest the-last-failure-changes-the-next-choice
  ;; SelectionFeasibilityClicks.afterFailure. The briefing takes the
  ;; saved trail, not the record of the choice before the failed fill.
  (let [saved (update example/typed :trail conj history/failed history/after-result)
        field (choice history/pair {"a" saved})]
    (is (= 2 (:target field)))
    (is (= "On today's field\nAs things stand, no click will choose these missions again by itself. None scored better than stopping: a.\nThe next click would choose f."
           (brief/field-text field)))))

(deftest a-mission-without-a-score-did-not-lose-to-stopping
  (let [raw (assoc-in example/raw [:roster 2] (assoc example/named-b :facts [:not-ready 0 0]))
        field (choice raw {"b" (update example/fresh :trail conj history/no-result)})
        text (brief/field-text field)]
    (is (str/includes? text "not in first place for any pattern: b."))
    (is (not (str/includes? text "None scored better than stopping")))))

(deftest failed-read-is-local-to-the-field
  (let [field (with-redefs [readings/read-input! (fn [& _] (throw (java.io.IOException. "missing")))]
                (runs/field-choice {} {}))
        clicks [{:directory "test" :moves []}]
        page (brief/page {:clicks clicks :field field})]
    (is (= :field-read (:refusal field)))
    (is (str/includes? page "The field could not be read for the next choice. [missing]"))
    (is (str/includes? page "No decision is recorded."))
    (is (not (str/includes? (brief/page {:clicks clicks}) "On today's field")))))

(deftest an-unreadable-repository-does-not-mean-unmerged
  (let [click (#'fixtures/unmerged
               (fn [artifact]
                 (#'fixtures/run-click {:value :passing-witness :artifact artifact})))
        clicks [click]
        work (first (:work (brief/changes click)))
        status (runs/merge-status clicks)
        text (brief/page {:clicks clicks :merge-status status})]
    ;; The fixture's repository is gone by briefing time.
    (is (= false (:merged work)))
    (is (= {[(:repo work) (:commit work)] :unknown} status))
    (is (str/includes? text "Whether it is merged now is not known."))
    (is (not (str/includes? text "unmerged")))
    (is (not (str/includes? text "awaiting merge")))))

(defn- snapshot [root]
  (into {} (for [file (file-seq (io/file root)) :when (.isFile file)]
             [(str file) (vec (Files/readAllBytes (.toPath file)))])))

(defn- read-run [root start]
  (edn/read-string (slurp (io/file root "runs" start "run.edn"))))

(defn- with-pair [f]
  ;; Both missions use the same test bytes. Only the fixture supplies a draw
  ;; for the initial tie. The final field reading always clears it.
  (#'fixtures/with-click
   {:value :not-done :length 5}
   (fn [options]
     (let [read-input readings/read-input!
           pair (fn [paths saved]
                  (let [input (read-input paths saved)
                        row (get-in input [:raw :roster 1])
                        peer (assoc row :id "b" :rank 3)]
                    (-> input
                        (assoc :text (constantly ((:text input) "a")))
                        (assoc-in [:raw :roster 2] peer)
                        (assoc-in [:raw :pub :sources 1 1] (:pin row))
                        (assoc-in [:raw :draw] 0))))]
       (with-redefs [readings/read-input! pair]
         (f options))))))

(defn- pair-run [options]
  (runs/run! (assoc options :count 2)))

(deftest two-clicks-use-their-own-list-and-the-previous-save
  (with-pair
   (fn [{:keys [root] :as options}]
     (let [hand (assoc options :root (str (io/file root "manual")))
           _ (entry/click! hand)
           _ (entry/click! hand)
           other (with-redefs [whole/check (constantly {:valid? false :failures #{:neighbour}})]
                   (entry/click! (assoc options :length 0)))
           {:keys [run path text]} (pair-run options)
           later (entry/click! options)
           pages (:clicks (brief/read-clicks (mapv :directory (:clicks run))))
           times (concat [(:start run)] (mapcat (juxt :start :end) (:clicks run)) [(:end run)])]
       (is (= (entry/read-saves (:root hand)) (entry/read-saves root)))
       (is (= ["a" "b"] (mapv #(get-in % [:ending :mission]) pages)))
       (is (= [2/3 2/11] (mapv #(get-in % [:decision :run :outside-lean-record :feasibility 0 :chance]) pages)))
       (is (= [:returned :returned] (mapv :kind (:clicks run))))
       (is (= :count (:reason run)))
       (is (= run (read-run root (:start run))))
       (is (= times (sort-by #(Instant/parse %) times)))
       (is (= path (str (io/file root "briefings" (str (:start run) ".md")))))
       (is (= text (slurp path)))
       (is (every? #(str/includes? text %) times))
       (is (str/includes? text "2 clicks requested. 2 ran."))
       (is (str/includes? text "None scored better than stopping: a, b."))
       (is (= [] (get-in (second pages) [:decision :run :outside-lean-record :feasibility 1 :readings])))
       (is (not (str/includes? text "when each click ended")))
       (is (every? #(not (str/includes? text (:directory %))) [other later]))
       (is (every? #(str/includes? text (:directory %)) pages))
       (let [before (snapshot root)
             again (runs/briefing! root (:start run) options)]
         (is (= text (:text again)))
         (is (= before (snapshot root))))))))

(defn- with-one [response f]
  (#'fixtures/with-click
   response
   (fn [options]
     (let [read-input readings/read-input!]
       (with-redefs [readings/read-input! (fn [paths saved]
                                         (let [input (read-input paths saved)
                                               pin (get-in input [:raw :roster 1 :pin])]
                                           (assoc input :raw (-> example/only-a
                                                                 (assoc-in [:pub :sources 0 1] pin)
                                                                 (assoc-in [:roster 0 :pin] pin)))))]
         (f options))))))

(deftest the-second-click-with-no-save-ends-the-run
  (with-one
   {:value :not-done :length 5}
   (fn [{:keys [root] :as options}]
     (let [{:keys [run text]} (runs/run! (assoc options :count 3))]
       (is (= [:returned :no-mission] (mapv :kind (:clicks run))))
       (is (= 2 (count (.list (io/file root "clicks")))))
       (is (= :no-save (:reason run)))
       (is (str/includes? text "3 clicks requested. 2 ran."))
       (is (str/includes? text (str "The click started " (:start (second (:clicks run))) " saved nothing;")))
       (is (str/includes? text "The next one would start from the same saves and make the same choice, so the run stopped. 1 click not run."))
       (is (str/includes? text "This rule belongs to the launcher, not to the Lean."))))))

(deftest argument-errors-precede-every-directory
  (#'disk/with-directory
   (fn [dir]
     (let [options {:root (str dir) :paths {} :fitter "a" :judge "b" :worker "c" :work-judge "d" :count 1}]
       (doseq [bad (concat (map #(dissoc options %) [:root :paths :fitter :judge :worker :work-judge])
                           (for [key [:fitter :judge :worker :work-judge] value [" " 7]]
                             (assoc options key value))
                           [(assoc options :judge "a") (assoc options :work-judge "c")])]
         (is (= (entry/click! bad) (runs/run! bad))))
       (doseq [n [nil 0 -1 1.5 1/2 "2"]]
         (is (= :refused (:kind (runs/run! (assoc options :count n))))))
       (is (empty? (.list (.toFile dir))))))))

(deftest a-failed-replacement-leaves-the-old-file-whole
  (#'disk/with-directory
   (fn [dir]
     (let [file (io/file (str dir) "old")]
       (entry/replace-text! file "first")
       (is (thrown? ClassCastException (entry/replace-text! file (Object.))))
       (is (= "first" (slurp file)))
       (is (= ["old"] (vec (.list (.toFile dir)))))
       (entry/replace-text! file "new text")
       (is (= "new text" (slurp file)))))))

(deftest checkpoint-precedes-each-click-and-the-last-reading-writes-nothing
  (with-pair
   (fn [{:keys [root] :as options}]
     (let [seen (atom [])
           start! (fn [directory]
                    (let [start (first (.list (io/file root "runs")))
                          run (read-run root start)]
                      (is (= directory (:directory (peek (:clicks run)))))
                      (is (empty? (.list (io/file directory))))
                      (swap! seen conj run)))
           read-field runs/field-choice
           before (atom nil)
           result (with-redefs [runs/field-choice (fn [paths saved]
                                                    (reset! before (snapshot root))
                                                    (read-field paths saved))]
                    (pair-run (assoc options :on-start start!)))]
       (is (= [1 2] (mapv #(count (:clicks %)) @seen)))
       (is (= :returned (get-in @seen [1 :clicks 0 :kind])))
       (is (nil? (get-in @seen [1 :clicks 1 :end])))
       (is (= @before (dissoc (snapshot root) (:path result))))
       (is (= (:run result) (read-run root (get-in result [:run :start]))))
       (is (not (contains? (:run result) :field)))))))

(deftest the-first-checkpoint-exists-before-entry
  (#'fixtures/with-click
   {}
   (fn [{:keys [root] :as options}]
     (let [before (atom nil)
           click entry/click!]
       (with-redefs [entry/click! (fn [opts]
                                   (reset! before (read-run root (first (.list (io/file root "runs")))))
                                   (click opts))]
         (let [{:keys [run]} (runs/run! (assoc options :count 1))]
           (is (= {:start (:start run) :count 1 :clicks []} @before))))))))

(deftest exceptions-end-the-run-and-errors-escape
  (doseq [failure [(IOException. "bad input") (AssertionError. "broken")]]
    (#'fixtures/with-click
     {}
     (fn [{:keys [root] :as options}]
       (let [opts (assoc options :count 2 :on-start (fn [_] (throw failure)))]
         (if (instance? Error failure)
           (is (thrown? AssertionError (runs/run! opts)))
           (let [text (:text (runs/run! opts))]
             (is (str/includes? text "java.io.IOException [bad input]"))))
         (let [run (read-run root (first (.list (io/file root "runs"))))]
           (is (= :exception (:reason run)))
           (is (= [(.getName (class failure)) (ex-message failure)]
                  ((juxt :class :message) (first (:clicks run)))))
           (is (= 1 (count (:clicks run))))))))))

(deftest recovering-a-run-does-not-start-a-click
  (#'fixtures/with-click
   {:length 1}
   (fn [{:keys [root] :as options}]
     (let [start "2026-12-31T02:00:00Z"
           file (io/file root "runs" start "run.edn")
           empty-run {:start start :count 2 :clicks []}]
       (.mkdirs (.getParentFile file))
       (spit file (pr-str empty-run))
       (is (str/includes? (:text (runs/briefing! root start options)) "before its first click"))
       (let [dir (:directory (entry/click! options))
             run (assoc empty-run :clicks [{:directory dir :start (.getName (io/file dir))}])]
         (doseq [name ["ending.edn" "ending.txt"]]
           (Files/delete (.toPath (io/file dir name))))
         (spit file (pr-str run))
         (let [before (snapshot root)
               {:keys [text path]} (runs/briefing! root start options)]
           (is (str/includes? text "The run did not end by itself."))
           (is (str/includes? text "This click did not end."))
           (is (str/includes? text "Move 1."))
           (is (= (dissoc before path) (dissoc (snapshot root) path)))))))))

(deftest unchanging-saves-stop-even-a-different-ending
  (doseq [kind [:delivered :returned :length-reached :missing-pattern :not-built :unknown-cost :unmeasured
                :no-verdict :no-mission :outside-lean :refused :error]]
    (#'disk/with-directory
     (fn [dir]
       (let [options {:root (str dir) :paths {} :fitter "a" :judge "b" :worker "c" :work-judge "d" :count 2}]
         (with-redefs [entry/click! (fn [{:keys [on-start]}]
                                     (let [path (io/file (str dir) "clicks" (str (Instant/now)))]
                                       (.mkdirs path)
                                       (on-start (str path))
                                       {:kind kind}))
                       readings/read-input! (fn [_ saved] (assoc example/input :saved saved))]
           (let [run (:run (runs/run! options))]
             (is (= :no-save (:reason run)))
             (is (= [kind] (mapv :kind (:clicks run)))))))))))

(deftest a-return-alone-counts-as-a-change
  (#'fixtures/with-click
   {}
   (fn [{:keys [root] :as options}]
     (let [state (assoc-in example/typed [:mission :rows 0 :belief] 1/10)]
       (#'clicks/seed! options "a" state)
       (let [run (:run (runs/run! (assoc options :count 2)))
             trail (get-in (entry/read-saves root) [:saved "a" :trail])]
         (is (= :returned (get-in run [:clicks 0 :kind])))
         (is (= :returned (first (peek trail))))
         (is (= 2 (count (:clicks run)))))))))

(deftest failed-reads-do-not-lose-the-briefing
  (#'fixtures/with-click
   {:length 1}
   (fn [options]
     (let [read-input readings/read-input!
           calls (atom 0)
           result (with-redefs [readings/read-input! (fn [paths saved]
                                                   (if (= 1 (swap! calls inc))
                                                     (read-input paths saved)
                                                     (throw (IOException. "field unavailable"))))]
                    (runs/run! (assoc options :count 1)))]
       (is (str/includes? (:text result) "[field unavailable]"))
       (is (str/includes? (:text result) "Move 1."))
       (let [read-saves entry/read-saves
             n (atom 0)
             result (with-redefs [entry/read-saves (fn [root]
                                                     (if (< (swap! n inc) 3)
                                                       (read-saves root)
                                                       {:refusal :unreadable}))]
                      (runs/run! (assoc options :count 2)))]
         (is (= :unreadable-saves (get-in result [:run :reason])))
         (is (str/includes? (:text result) "saves could not be read after the click"))
         (is (= 1 (count (get-in result [:run :clicks])))))))))

(deftest the-field-reading-can-end-in-a-tie
  (with-pair
   (fn [options]
     (with-redefs [whole/check (constantly {:valid? false :failures #{:fixture}})]
       (let [{:keys [run text]} (runs/run! (assoc options :count 3 :length 0))]
         (is (= :no-save (:reason run)))
         (is (= [:refused] (mapv :kind (:clicks run))))
         (is (str/includes? text "Tied for first, so none was chosen: a, b.")))))))

(deftest checked-zero-length-endings-are-saves
  (with-pair
   (fn [options]
     (let [{:keys [run text]} (runs/run! (assoc options :count 3 :length 0))]
       (is (= :no-save (:reason run)))
       (is (= [:length-reached :length-reached :no-mission] (mapv :kind (:clicks run))))
       (is (str/includes? text "None scored better than stopping: a, b."))))))

(deftest refusal-and-missing-pattern-without-a-save
  (with-one
   {:verdict :bad-fit}
   (fn [options]
     (let [run (:run (pair-run options))]
       (is (= [:no-verdict] (mapv :kind (:clicks run))))
       (is (= :no-save (:reason run))))))
  (with-one
   {}
   (fn [{:keys [root] :as options}]
     (entry/click! (assoc options :length 1))
     (#'clicks/seed! options "a" (get-in (entry/read-saves root) [:saved "a"]))
     (let [run (:run (pair-run options))]
       (is (= [:missing-pattern] (mapv :kind (:clicks run))))
       (is (= :no-save (:reason run)))))))

(deftest a-partial-save-is-enough-to-go-on
  (#'clicks/with-run :unmetered
    (fn [{:keys [options]}]
      (let [run (:run (pair-run (assoc options :length 4)))
            [one two] (:clicks run)
            second-ending (edn/read-string (slurp (io/file (:directory two) "ending.edn")))]
        ;; Mission a is delivered and b states no benefit: nothing is left to work on.
        (is (= [:unmeasured :no-mission] (mapv :kind (:clicks run))))
        (is (= :no-mission (:kind second-ending)))
        (is (not= (:directory one) (:directory two)))
        (is (= :no-save (:reason run))))))
  (with-one
   {:length 1}
   (fn [options]
     (let [run (:run (pair-run options))]
       (is (= [:length-reached :length-reached] (mapv :kind (:clicks run))))
       (is (= :count (:reason run)))))))

(deftest a-delivery-goes-on-and-a-refused-save-stops
  (#'clicks/with-run :passing-witness
    (fn [{:keys [options]}]
      (let [run (:run (pair-run (assoc options :length 4)))]
        (is (= :delivered (get-in run [:clicks 0 :kind])))
        (is (= 2 (count (:clicks run)))))))
  (with-one
   {}
   (fn [{:keys [root] :as options}]
     (let [file (io/file root "saved" "a.edn")]
       (.mkdirs (.getParentFile file))
       (spit file "{broken")
       (let [{:keys [run text]} (pair-run options)]
         (is (= [:refused] (mapv :kind (:clicks run))))
         (is (= :unreadable-saves (:reason run)))
         (is (str/includes? text "saves could not be read after the click")))))))

(deftest a-completed-click-is-on-disk-before-the-save-comparison
  (with-one
   {:length 1}
   (fn [options]
     (let [reader entry/read-saves
           reads (atom [])
           result (with-redefs [entry/read-saves (fn [root]
                                                   (let [start (first (.list (io/file root "runs")))]
                                                     (swap! reads conj (read-run root start)))
                                                   (reader root))]
                    (runs/run! (assoc options :count 1)))
           after-click (nth @reads 2)]
       (is (= :length-reached (get-in after-click [:clicks 0 :kind])))
       (is (= (:clicks (:run result)) (:clicks after-click)))
       (is (nil? (:end after-click)))))))

(deftest a-click-that-died-before-its-decision-is-still-on-the-page
  ;; The process stopped between the checkpoint and the first file.
  (#'fixtures/with-click
   {:length 1}
   (fn [{:keys [root] :as options}]
     (let [start "2026-12-31T02:00:00Z"
           file (io/file root "runs" start "run.edn")
           dir (io/file root "clicks" "2026-12-31T02:00:01Z")]
       (.mkdirs (.getParentFile file))
       (.mkdirs dir)
       (spit file (pr-str {:start start :count 2 :clicks [{:directory (str dir) :start (.getName dir)}]}))
       (let [text (:text (runs/briefing! root start options))]
         (is (str/includes? text "2 clicks requested. 1 ran. The run did not end by itself."))
         (is (str/includes? text "Click started 2026-12-31T02:00:01Z\nThis click did not end."))
         (is (str/includes? text "No decision is recorded."))
         (is (str/includes? text "0 clicks got nowhere. 0 of those still saved judgments. 1 click did not end.")))))))

(deftest rebuilding-a-briefing-only-reads-the-machine-tables
  (#'disk/with-directory
    (fn [root]
      (let [start "2027-01-01T10:00:00Z"
            run-file (io/file (str root) "runs" start "run.edn")
            cost-file (io/file (str root) "costs.edn")
            book-file (io/file (str root) "preferences.edn")
            costs (cost/update-costs (cost/initial-costs) {:id "stop" :kind :stop :mark [:whole :high]})
            book (preferences/close-click (preferences/initial-book) "close" :focused)
            received (atom nil)]
        (io/make-parents run-file)
        (spit run-file (pr-str {:start start :count 1 :clicks []}))
        (is (= :written (:status (ledger/write-costs! root nil costs))))
        (is (= :written (:status (ledger/write-preferences! root nil book))))
        (with-redefs [runs/field-choice (constantly nil)
                      brief/page (fn [input] (reset! received (:machine input)) "Page")
                      ledger/start! (fn [& _] (throw (AssertionError. "briefing carried receipts")))]
          (let [bytes [(slurp cost-file) (slurp book-file) (slurp run-file)]]
            (runs/briefing! (str root) start {})
            (is (= {:costs costs :preferences book} @received))
            (is (= bytes [(slurp cost-file) (slurp book-file) (slurp run-file)])))
          (spit book-file "{")
          (runs/briefing! (str root) start {})
          (is (= {:refusal :preferences :reason :edn} @received))
          (is (= "{" (slurp book-file)))
          (is (.delete cost-file))
          (runs/briefing! (str root) start {})
          (is (= {:refusal :costs :reason :missing} @received))
          (is (not (.exists cost-file))))))))

(deftest briefing-reads-only-the-occasion-files-for-its-worked-missions
  (#'disk/with-directory
    (fn [root]
      (let [start "2027-01-01T10:00:00Z"
            run-file (io/file (str root) "runs" start "run.edn")
            clicks (mapv (fn [time id]
                           (let [dir (io/file (str root) "clicks" time)
                                 file (io/file dir "decision.edn")]
                             (io/make-parents file)
                             (spit file (pr-str {:kind :work :row {:id id} :patterns []}))
                             {:directory (str dir) :start time}))
                         ["2027-01-01T10:00:01Z" "2027-01-01T10:00:02Z" "2027-01-01T10:00:03Z"]
                         ["a" "b" "a"])
            file {:form 1 :mission-id "a" :pending [] :trail 0
                  :through {:click "2027-01-01T10:00:01Z" :move nil}
                  :log [(assoc-in (occasion-fixture/typing-opening "initial") [1 :need :mission] "a")]}
            path (io/file (str root) "occasions" "b.edn")
            inputs (atom nil)]
        (io/make-parents run-file)
        (spit run-file (pr-str {:start start :count 3 :clicks clicks}))
        (is (= :written (:status (occasions/write-occasion! root "a" nil file))))
        (spit path "{")
        (spit (io/file (str root) "occasions" "unrelated.edn") "{")
        (with-redefs [runs/field-choice (constantly nil)
                      brief/page (fn [input] (reset! inputs (:occasions input)) "Page")]
          (runs/briefing! (str root) start {})
          (is (= [{:mission "a" :value file} {:mission "b" :refusal :edn}]
                 (mapv #(select-keys % [:mission :value :refusal]) (get @inputs :missions))))
          (is (<= 1000000000000000000 (get @inputs :date)))
          (is (= file (:value (occasions/read-occasion root "a"))))
          (is (= "{" (slurp path))))))))
