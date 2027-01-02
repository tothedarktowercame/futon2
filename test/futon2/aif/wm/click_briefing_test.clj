(ns futon2.aif.wm.click-briefing-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.click-briefing :as brief]
            [futon2.aif.wm.click-ending :as ending]
            [futon2.aif.wm.click-entry :as entry]
            [futon2.aif.wm.click-review :as review]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-click-test :as history]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-test :as division]
            [futon2.aif.wm.lifecycle-split-move-test :as moves]
            [futon2.aif.wm.lifecycle-start-test :as start]
            [futon2.aif.wm.lifecycle-first-fit-test :as example]
            [futon2.aif.wm.pattern-catalogue :as catalogue]
            [futon2.aif.wm.pattern-use :as pattern-use]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.occasion-log-test :as occasion-fixture]
            [futon2.aif.wm.saved-store-test :as disk]
            [futon2.aif.wm.seat-jobs :as jobs]
            [futon2.aif.wm.seat-jobs-test :as server]
            [futon2.aif.wm.seat-requests-test :as replies]
            [futon2.aif.wm.click-readings :as readings]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as fixture])
  (:import [java.nio.file Files]))

;; The private click-entry-test helpers are adapted here for one fit.
;; The field and library are fixtures. The entry and its files are real.
(defn- reply [agent report]
  (#'replies/job agent report))

(defn- fit-handler [hash {:keys [statement verdict gives omitted]}]
  (let [fit (assoc @#'replies/first-proposal :gives (or gives [1])
                   :statement (or statement example/statement))
        proposal (if (= verdict :bad-fit)
                   (assoc (reply "writer" {}) :result "No answer block.")
                   (reply "writer" {:text-sha256 hash :fits [fit]}))
        vote (reply "reader" (assoc @#'replies/fit-judgment :text-sha256 hash
                                    :verdict (or verdict :fits)
                                    :joint (if (= verdict :does-not)
                                             {:tension true :ground false :result false}
                                             (:joint example/pattern))))
        review (reply "reader" {:text-sha256 hash :receipt example/receipt
                                :adequacy :adequate :leaves-out (or omitted [])
                                :words "The work can be checked."})
        sent (atom {})]
    (fn [[method path payload]]
      (if (= "POST" method)
        (let [job (cond
                    (str/includes? (:prompt payload) "A worker reported \"not done\".")
                    (reply "writer" {:text-sha256 hash :no-split "No division."})
                    (= "writer" (:agent-id payload)) proposal
                    (str/includes? (:prompt payload) "Is the statement adequate?") review
                    :else vote)]
          (swap! sent assoc (str "/api/alpha/invoke/jobs/" (:job-id job)) job)
          [202 {:job-id (:job-id job)}])
        (if-let [job (get @sent path)]
          (#'server/completed job)
          [404 {:ok false}])))))

(defn- rebuttal? [payload]
  (and (= "worker" (:agent-id payload)) (str/includes? (str (:prompt payload)) "You may answer once.")))

(defn- work-handler [typing hash {:keys [artifact value assumed]}]
  (let [worker (if (= value :not-done)
                 (reply "worker" {:text-sha256 hash :not-done "No source."})
                 (reply "worker" {:text-sha256 hash :artifact artifact :what "Work recorded."}))
        judge (reply "judge" {:text-sha256 hash :value value :evidence :external-judgment
                              :receipt "note.md" :assumed (or assumed [])})
        work (#'server/answered worker @#'server/codex20)
        review (#'server/answered judge @#'server/codex60)
        fill (#'server/with-window (#'server/work-agency work review) (#'server/measure-window work review))
        ;; P-A9-46: after a mismatch this worker agrees with the judge.
        agreed (assoc (reply "worker" {:text-sha256 hash :accepted "The judge is right."}) :job-id "job-rebuttal")]
    (fn [[method path payload :as call]]
      (cond
        (and (= "POST" method) (rebuttal? payload)) [202 {:job-id "job-rebuttal"}]
        (str/ends-with? path "/job-rebuttal") (#'server/completed agreed)
        (or (#{"worker" "judge"} (get-in call [2 :agent-id]))
            (str/ends-with? path "/job-worker") (str/ends-with? path "/job-judge")
            (str/ends-with? path "/invoke/jobs"))
        (fill call)
        :else (typing call)))))

(defn- work-sequence [typing hash responses]
  (let [handlers (mapv #(work-handler typing hash %) responses)
        index (atom -1)]
    (fn [[method _ payload :as call]]
      (when (and (= method "POST") (= "worker" (:agent-id payload)) (not (rebuttal? payload)))
        (swap! index inc))
      ((nth handlers @index) call))))

(defn- with-click [response test-fn]
  (#'disk/with-directory
   (fn [root]
     (let [source (io/file (str root) "a.txt")
           _ (spit source example/text)
           hash (host/sha256 (.getBytes ^String example/text "UTF-8"))
           pin {:path (str source) :sha256 hash}
           raw (-> fixture/raw
                   (assoc-in [:pub :sources 0 1] pin)
                   (assoc-in [:roster 1 :pin] pin)
                   (assoc-in [:roster 1 :facts] [:ready 1 1])
                   (assoc :budget 10000)
                   (cond-> (:named-rival response) (assoc-in [:roster 2] fixture/named-b)))
           typing (fit-handler hash response)
           handler (cond
                     (:fills response) (work-sequence typing hash (:fills response))
                     (:value response) (work-handler typing hash response)
                     :else typing)]
       (#'server/with-agency
        (server/measured-click-jobs handler #{})
        (fn [base _calls]
          (let [options {:root (str root) :paths {:field :fixture} :fitter "writer" :judge "reader"
                         :worker "worker" :work-judge "judge" :worker-deadline-ms 400
                         :base base :deadline-ms 2000 :pause-ms 5 :library-root "test-library"
                         :length (or (:length response) 4)}
                data {:inputs raw :titles {"x" "Working press"}}]
            (with-redefs [readings/read-input! (fn [_ saved] (readings/click-input data saved))
                          catalogue/read-library (fn [& _] @#'replies/catalogue)]
              (test-fn options)))))))))

(defn- run-click [response]
  (with-click response
    (fn [options]
      (let [dir (:directory (entry/click! options))]
        (is (= (slurp (io/file dir "ending.txt")) (ending/read-page dir)))
        (first (:clicks (brief/read-clicks [dir])))))))

(defn- unmerged [test-fn]
  (#'server/with-repo
   (fn [{:keys [repo detached]}]
     (#'server/git! repo "branch" "worker" detached)
     (test-fn {:repo repo :commit detached}))))

(defn- no-move []
  (with-click {}
    (fn [options]
      (with-redefs [readings/read-input! (constantly (assoc fixture/input :raw
                                                         (assoc fixture/raw :stated (constantly true)
                                                                :roster [fixture/e fixture/a fixture/empty-b])))]
        (let [dir (:directory (entry/click! options))]
          (is (= (slurp (io/file dir "ending.txt")) (ending/read-page dir)))
          (first (:clicks (brief/read-clicks [dir]))))))))

(defn- run-fixtures []
  (unmerged
   (fn [artifact]
     (let [delivered (run-click {:value :passing-witness :artifact artifact})
           returned (run-click {:value :recorded-mismatch :artifact artifact})
           stopped (run-click {:value :not-done :length 3})
           rejected (run-click {:verdict :does-not :length 1})]
       {:clicks [delivered returned stopped rejected (no-move)]}))))

(defn- review-fixture [root id decision]
  (let [dir (io/file (str root) id)]
    (.mkdir dir)
    (spit (io/file dir "decision.edn") (pr-str decision) :encoding "UTF-8")
    dir))

(defn- verdict-page [dirs]
  (brief/page (brief/read-clicks dirs)))

(deftest verdicts-belong-to-clicks
  (#'disk/with-directory
   (fn [root]
     (let [decision (whole/decide fixture/input)
           one (review-fixture root "one" decision)
           two (review-fixture root "two" decision)
           three (review-fixture root "three" decision)
           none (review-fixture root "none" {:kind :no-mission})
           old (review-fixture root "old" (dissoc decision :patterns))
           dirs [one two three none old]
           missing "You have not given a verdict. None is needed."
           note "No choice reads your verdict yet."
           without (verdict-page dirs)
           first-answer {:verdict :accepted :words "Use this."}
           second-answer {:verdict :rejected :words "The check is incomplete."}]
       (is (= 3 (count (filter #{missing} (str/split-lines without)))))
       (is (not (str/includes? without note)))
       (is (= :written (:status (review/write! root "one" first-answer))))
       (is (= :written (:status (review/write! root "two" second-answer))))
       (let [page (verdict-page dirs)]
         (is (= 1 (count (filter #{note} (str/split-lines page)))))
         (is (str/includes? page "Your verdict: accepted.\nUse this."))
         (is (str/includes? page "Your verdict: rejected.\nThe check is incomplete."))
         (is (= 1 (count (filter #{missing} (str/split-lines page)))))
         (is (= without (-> page
                            (str/replace (str note "\n\n") "")
                            (str/replace "Your verdict: accepted.\nUse this." missing)
                            (str/replace "Your verdict: rejected.\nThe check is incomplete." missing)))))
       (let [file (io/file two "review.edn")
             valid (review/read-review two)]
         (doseq [text [(pr-str (assoc valid :click "one"))
                       (pr-str (assoc valid :candidate "b")) "{broken"]]
           (spit file text :encoding "UTF-8")
           (let [page (verdict-page [two])]
             (is (str/includes? page "Your verdict could not be read."))
             (is (not (str/includes? page "The check is incomplete.")))
             (is (not (str/includes? page "Your verdict:")))
             (is (not (str/includes? page note))))))
       (let [page (verdict-page dirs)]
         (is (str/includes? page "Your verdict could not be read."))
         (is (not (str/includes? page "The check is incomplete.")))
         (is (str/includes? page "Your verdict: accepted.\nUse this."))
         (is (str/includes? page missing)))))))

(deftest counts-and-judgments
  (let [{:keys [clicks] :as input} (run-fixtures)
        page (brief/page input)
        trails (mapv #(mapv first (get-in (last (:moves %)) [:record :after :trail])) clicks)]
    (is (= [[:fitted :typing :fill] [:fitted :typing :fill] [:fitted :typing :not-done]
            [:fitted] []] trails))
    (is (= [:delivered :returned :length-reached :length-reached :no-mission]
           (mapv #(get-in % [:ending :kind]) clicks)))
    (is (str/starts-with? page "5 clicks run. 3 holes got an accepted statement. 1 hole filled. 1 mission delivered.\n2 clicks got nowhere. 1 of those still saved judgments."))
    (is (str/includes? page "another attempt is judged not better than stopping"))
    (is (str/includes? page "worker reported “not done”. No source."))
    (is (str/includes? page "Pattern press was judged not to fit."))
    (is (str/includes? page "Benefit: Working press."))
    (is (str/includes? page "The machine can go on without waiting for you."))
    (is (= page (brief/page {:clicks (reverse clicks)})))
    (is (< (str/index-of page (:directory (last clicks))) (str/index-of page (:directory (first clicks)))))
    (is (= "No clicks were supplied for this briefing." (brief/page {:clicks []})))
    ;; Loopback fit, its judge and the typing each cost 100. A report
    ;; of "not done" has no second seat, so its one worker is the total.
    ;; P-A9-46: after the failed reading the worker was asked for an
    ;; argument, and that job counts too.
    (is (= 1 (count (re-seq #"Tokens: 32285[.]" page))))
    (is (= 1 (count (re-seq #"Tokens: 32385[.]" page))))
    (is (str/includes? page "After a failed reading the clicks asked the worker for 1 argument and the judge for 0 second readings."))
    (is (str/includes? page "Tokens: 8293."))
    (is (not (str/includes? page "Part is unknown:")))
    (is (str/includes? page "1 delivered commit awaiting merge."))
    (let [work (get-in (first clicks) [:moves 2 :seats :record :work])
          key (mapv work [:artifact :branches])
          revision ((juxt :repo :commit) (first key))
          merged (brief/page (assoc input :merge-status {revision :merged}))]
      (is (= ["worker"] (second key)))
      (is (str/includes? page "Unmerged when judged. It has not been checked since."))
      (is (str/includes? merged "Now merged."))
      (is (not (str/includes? merged "awaiting merge"))))))

(deftest only-new-fills
  ;; As in click-entry-test/overlap-open-and-done-across-a-second-jvm,
  ;; the first fill is saved but waits for A1. The next click fills A1.
  (unmerged
   (fn [artifact]
     (let [first-work {:value :passing-witness :artifact artifact :assumed ["A1"]}
           second-work (dissoc first-work :assumed)]
       (with-click {:fills [first-work second-work]}
         (fn [options]
           (let [file (io/file (:root options) "saved" "a.edn")
                 reading ((:text (readings/read-input! nil {})) "a")
                 rows (mapv #(assoc-in % [:hole :place :reading] reading) @#'replies/apparatus-rows)
                 saved (-> fixture/fresh
                           (assoc-in [:mission :rows] (assoc-in rows [2 :belief] 3/5))
                           (assoc-in [:mission :want-of] {"A1" #{0} "A5" #{2} "A9" #{0 1}}))
                 _ (.mkdirs (.getParentFile file))
                 _ (spit file (store/encode "a" saved []))
                 first-click (entry/click! (assoc options :length 1))
                 second-click (entry/click! options)
                 dirs (mapv :directory [first-click second-click])
                 page (brief/page (brief/read-clicks dirs))]
             (is (= [:length-reached :delivered] (mapv :kind [first-click second-click])))
             (is (str/includes? page "2 holes filled. 1 mission delivered."))
             (is (str/includes? page "It is done, and not counted yet"))
             (is (str/includes? page "filled earlier, now counts as done.")))))))))

(deftest distinct-next-score
  (let [click (run-click {:named-rival true})
        page (brief/page {:clicks [click]})
        record (get-in click [:decision :run :record])
        target (get-in click [:decision :target])
        rivals (remove #(= target (second (:pair %))) (:alternatives record))]
    (is (seq rivals))
    (is (< 1 (count (filter #(= target (second (:pair %))) (:alternatives record)))))
    (is (str/includes? page "Next: b at "))
    (is (not (str/includes? page "Next: a at ")))
    (is (str/includes? page "Lower is better."))))

(deftest decisions-still-standing
  ;; Pure input: the renderer's own rules on clicks the entry made.
  (unmerged
   (fn [artifact]
     (let [returned (assoc (run-click {:value :recorded-mismatch :artifact artifact})
                           :directory "/c/2026-12-31T01:00:00Z")
           delivered (assoc (run-click {:value :passing-witness :artifact artifact})
                            :directory "/c/2026-12-31T02:00:00Z")
           alone (brief/page {:clicks [returned]})
           after (brief/page {:clicks [returned delivered]})
           unsure (brief/page {:clicks [(assoc-in delivered [:moves 2 :seats :record :work :merged] nil)]})]
       (is (str/includes? alone "\na. The click returned the mission to you."))
       (is (not (str/includes? after "\na. The click returned the mission to you."))
           "a later delivery settles the earlier return")
       (is (str/includes? unsure "For 1 of them it is not known whether it is merged."))))))

(deftest a-tie-between-missions-is-named
  (let [click (run-click {:length 1 :named-rival true})
        tie (-> click
                (assoc-in [:decision :run :record :comparison :tied] #{[1 [0]] [2 [0]]})
                (assoc-in [:decision :run :record :outcome] {:refusal [:draw]})
                (assoc :moves [] :ending {:kind :no-mission}))
        page (brief/page {:clicks [tie]})]
    (is (str/includes? page "Tied for first, so none was chosen: a, b."))))

(deftest page-keeps-words
  (let [statement (str/join " " (map #(str "word" %) (range 1 50)))
        click (run-click {:statement statement :gives [1] :omitted [1]})
        page (brief/page {:clicks [click]})
        ;; Supply the older narrow judgment to the page separately.
        old (run-click {:statement statement :gives [] :length 1})
        before (get-in old [:moves 0 :record :after])
        [pattern proposed] (get-in old [:moves 0 :record :verdict 1 0])
        action [:type-hole "initial" (:pattern pattern)]
        verdict [:typing pattern proposed example/receipt :adequate #{"a"} "The work can be checked."]
        view (assoc (get-in old [:decision :view]) :library [{:key (:pattern pattern)}])
        after (lifecycle/apply view before action verdict)
        record {:before before :after after :verdict verdict :action action}
        supplied (update old :moves conj {:n 2 :record record :write {:status :written}})
        former (brief/page {:clicks [supplied]})]
    (is (str/includes? page "word40” [cut. Full statement in moves/1/record.edn]"))
    (is (not (str/includes? page "word41")))
    (is (str/includes? page "Nothing the hole still owes is left out."))
    (is (not (str/includes? page "It leaves out:")))
    (is (str/includes? former "It leaves out: the whole of this mission, as its file states it."))
    (is (str/includes? page "The judge named as left out:"))
    (is (not (str/includes? page "Left out by comparison")))
    (is (str/includes? former "Left out by comparison, because the pattern does not give it:"))
    (is (str/includes? former "The judge named as left out:"))
    (is (str/includes? page "0 holes got an accepted statement."))))

(deftest missing-write-is-not-a-save
  (with-click {}
    (fn [options]
      (let [dir (:directory (entry/click! (assoc options :length 2)))
            file #(io/file dir %)]
        (doseq [path ["moves/2/write.edn" "moves/2/next.edn" "moves/2/check.edn"
                      "run-check.edn" "ending.edn" "ending.txt"]]
          (Files/deleteIfExists (.toPath (file path))))
        (let [page (brief/page (brief/read-clicks [dir]))]
          (is (str/includes? page "0 holes got an accepted statement."))
          (is (str/includes? page "not known to be saved"))
          (is (str/includes? page "No ending was written. It cannot be told whether the click was still running.")))))))

(deftest broken-click-is-local
  (with-click {}
    (fn [options]
      (let [good (:directory (entry/click! options))
            bad (:directory (entry/click! options))]
        (spit (io/file bad "decision.edn") "{broken")
        (let [input (brief/read-clicks [good bad])
              page (brief/page input)
              single (brief/page (brief/read-clicks [good]))]
          (is (= [good bad] (mapv :directory (:clicks input))))
          (is (str/includes? page "Could not read decision.edn."))
          (is (str/includes? page "No decision is recorded."))
          (is (str/includes? page (first (filter #(str/starts-with? % "Patterns that chose it: ") (str/split-lines single)))))
          (is (str/includes? page "2 clicks run. 1 hole got an accepted statement."))
          (is (str/includes? page "1 click got nowhere.")))))))

(deftest exception-has-a-step
  (with-click {}
    (fn [options]
      (with-redefs [jobs/adequacy! (fn [& _] (throw (ex-info "Interrupted" {})))]
        (is (thrown? Exception (entry/click! options))))
      (let [dir (first (.listFiles (io/file (:root options) "clicks")))
            page (brief/page (brief/read-clicks [dir]))]
        (is (str/includes? page "The click failed at typing."))
        (is (str/includes? page "1 click got nowhere. 1 of those still saved judgments."))))))


(deftest refusals-are-named
  (let [refused (run-click {:verdict :bad-fit})]
    (is (str/includes? (brief/page {:clicks [refused]}) "Question refused: the seat sent no answer block.")))
  (with-click {}
    (fn [options]
      (let [one (entry/click! (assoc options :length 1))
            file (io/file (:root options) "saved" "a.edn")
            state (get-in (store/read-store (.getParentFile file)) [:saved "a"])]
        (spit file (store/encode "a" state []))
        (let [two (entry/click! options)
              page (brief/page (brief/read-clicks (mapv :directory [one two])))]
          (is (= :missing-pattern (:kind two)))
          (is (str/includes? page "The full text of pattern press is missing for the hole “initial”."))))))
  (with-click {:length 2 :fills [{:value :not-done} {:value :not-done}]}
    (fn [options]
      (let [file (io/file (:root options) "saved" "a.edn")
            reading ((:text (readings/read-input! nil {})) "a")
            saved (-> fixture/typed
                      (assoc-in [:mission :rows 0 :belief] 9/10)
                      (assoc-in [:mission :rows 0 :hole :place :reading] reading))]
        (.mkdirs (.getParentFile file))
        (spit file (store/encode "a" saved []))
        (let [result (entry/click! options)
              page (brief/page (brief/read-clicks [(:directory result)]))]
          (is (= :length-reached (:kind result)))
          (is (str/includes? page "The click refused the answer: this worker's report had already been counted for this hole."))
          (is (not (str/includes? page ":reused-receipt")))
          (is (str/includes? page "worker reported “not done”. No source.")))))))

(deftest one-broken-file-does-not-hide-the-other-click
  (with-click {}
    (fn [options]
      (let [first-dir (:directory (entry/click! (assoc options :length 1)))
            second-dir (:directory (entry/click! (assoc options :length 1)))
            read-both #(brief/page (brief/read-clicks [first-dir second-dir]))
            first-lines (str/split (read-both) (re-pattern (java.util.regex.Pattern/quote first-dir)))]
        (spit (io/file second-dir "moves/1/write.edn") "{")
        (let [page (read-both)]
          (is (str/includes? page "Could not read moves/1/write.edn."))
          (is (str/includes? page "This move is not known to be saved."))
          (is (= (last first-lines) (last (str/split page (re-pattern (java.util.regex.Pattern/quote first-dir)))))))))))

(deftest list-costs-are-part-of-the-click-total
  (let [click {:directory "one" :ending {:kind :length-reached}
               :moves [{:seats {:record {:step-cost {:tokens 100}}}}]}
        page (fn [cost]
               (brief/page {:clicks [(assoc-in click [:ending :conditions :step-cost] cost)]}))]
    (is (str/includes? (page {:tokens 330}) "Tokens: 430."))
    (is (str/includes? (page {:known {[1 :lister] 110} :unknown {[1 :judge] :no-usage}})
                       "Tokens: at least 210. Part is unknown:"))
    (is (str/includes? (page {:known {} :unknown {[1 :lister] :no-usage}})
                       "Tokens: at least 100. Part is unknown:"))))

(deftest an-operators-no-is-an-answer-in-its-own-words
  (let [operator (assoc-in fixture/fresh [:mission :rows 0 :hole :resolver] {:kind :operator})
        before (lifecycle/append-return operator [["initial" [:operator]]] false)
        words "  Still blocked.\r\nNo source.  "
        after (lifecycle/answer before 0 words "note" false)
        entry (peek (:trail after))
        move {:record {:before before :after after}}
        text (str "The operator said the work cannot be done now.\nIn the operator's words:\n" words)]
    (is (= text (ending/entry-text before after entry)))
    (is (= text (#'brief/entry-line move entry)))
    (is (not (str/includes? text "worker")))))

(defn- pattern-lines [page]
  (let [lines (drop-while #(not= "What came of the patterns used" %) (str/split-lines page))]
    (vec (take-while seq lines))))

(defn- pattern-page [saved]
  ;; The supplied PatternUse examples are saves, not new click runs.
  (let [decision (whole/decide fixture/input)
        move {:n 1 :record {:before saved :after saved} :write {:status :written}}]
    (pattern-lines (brief/page {:clicks [{:directory "example" :decision decision :moves [move]}]}))))

(defn- typing [key verdict]
  (history/expected-typing
   (first start/fixtures)
   (history/expected-observation "Show both facts" verdict key)
   9/10 {:kind :typed :statement "Show both facts"}))

(defn- parent-with-work [revision]
  (assoc (:saved division/initial) :trail
         [(typing ["name" "name-v1"] :adequate)
          [:fill "Show both facts" (assoc history/mismatch :artifact-revision revision) 1/2 1/10 [] nil]]))

(defn- partial-plan [result]
  (let [built (assoc result :hole-id "A" :author "worker" :artifact-revision "built"
                     :cost (get-in division/a [:feasibility :cost]))
        part (assoc division/a :built [(:statement division/a) built])]
    (assoc division/plan :parts [part division/b])))

(deftest latest-written-history-once-in-either-order
  (with-click {:value :not-done}
    (fn [options]
      (let [one (:directory (entry/click! (assoc options :length 2)))
            two (:directory (entry/click! (assoc options :length 1)))
            input (brief/read-clicks [one two])
            read-uses pattern-use/uses
            calls (atom [])
            page (with-redefs [pattern-use/uses (fn [saved]
                                                  (swap! calls conj saved)
                                                  (read-uses saved))]
                   (brief/page input))
            lines (pattern-lines page)
            latest (get-in input [:clicks 1 :moves 0 :record :after])]
        (is (= [latest] @calls))
        (is (= [:fitted :typing :length-reached :not-done] (mapv first (:trail latest))))
        (is (= page (brief/page (brief/read-clicks [two one]))))
        (is (= lines (pattern-lines (verdict-page [two]))))
        (is (= "What came of the patterns used" (first lines)))
        (is (str/includes? (second lines) "whole saved history"))
        (is (= "press. 1 accepted use. Work on the statements: 0 passed, 0 did not match, 1 “not done”."
               (get lines 2)))
        (is (= "No choice reads this yet." (last lines)))
        (when-let [dir (System/getProperty "brief.report")]
          (spit (io/file dir "page.txt") page))))))

(deftest partial-pass-and-shared-revision
  ;; PatternUse.partialPass and sharedRevision, including the latter's supplied split.
  (let [plan (partial-plan history/pass)
        partial (:saved (split/split-row {:saved (parent-with-work "r1")} plan))
        prior (parent-with-work "built")
        shared (assoc prior :splits [{:original prior :proposal plan :accepted true :posteriors [] :ended false}])
        lines (pattern-page partial)
        common (pattern-page shared)]
    (is (= ["name. 1 accepted use. Work on the statements: 0 passed, 1 did not match, 0 “not done”."
            "split. 1 accepted use. Work on the statements: 1 passed, 0 did not match, 0 “not done”."]
           (vec (drop 2 (butlast lines)))))
    (is (= 2 (count (filter #(str/includes? % "built (the same commit, judged for two statements)") common))))
    (is (not (str/includes? (str/join common) "failed")))
    (is (not (str/includes? (str/join lines) "worked")))))

(deftest open-use-does-not-claim-open-work
  (let [lines (pattern-page (assoc history/fresh :trail [(typing ["name" "name-v1"] :adequate)]))]
    (is (str/includes? (get lines 2) "no result counted under this use"))
    (is (not (str/includes? (str/join lines) "open")))))

(deftest unrelated-work-has-its-own-line
  (let [saved (assoc-in (parent-with-work "r1") [:trail 1 1] "A different statement")
        lines (pattern-page saved)]
    (is (str/includes? (get lines 2) "no result counted under this use"))
    (is (not (str/includes? (get lines 2) "did not match")))
    (is (= "1 case of work on statements that no recorded pattern use supplied." (get lines 3)))))

(deftest refused-uses-have-no-results
  (let [refused (:saved (split/split-row division/initial (partial-plan history/mismatch)))
        saved (assoc refused :trail [(typing ["name" "name-v1"] :inadequate)])
        lines (pattern-page saved)]
    (is (= "name. 0 accepted uses. 1 refused use. The judge said 1 “inadequate”." (get lines 2)))
    (is (= "split. 0 accepted uses. 1 refused use. The judge said 1 “adequate”." (get lines 3)))
    (is (not (str/includes? (str/join lines) "did not match")))))

(deftest two-texts-of-one-pattern-stay-apart
  (let [saved (update (parent-with-work "r1") :trail conj (typing ["name" "name-v2"] :adequate))
        lines (pattern-page saved)]
    (is (str/includes? (get lines 2) "name (text 1 of this pattern). 1 accepted use."))
    (is (str/includes? (get lines 2) "1 did not match"))
    (is (str/includes? (get lines 3) "name (text 2 of this pattern). 1 accepted use."))
    (is (str/includes? (get lines 3) "no result counted under this use"))))

(deftest unreadable-and-older-histories-are-left-out
  (with-click {}
    (fn [options]
      (let [dir (:directory (entry/click! (assoc options :length 2)))
            click (first (:clicks (brief/read-clicks [dir])))
            old (assoc-in (dissoc (:decision click) :patterns) [:row :id] "old-mission")
            old-dir (review-fixture (:root options) "old" old)
            file (io/file dir "moves/2/record.edn")]
        (is (seq (pattern-lines (verdict-page [dir]))))
        (spit file "{broken")
        (let [page (verdict-page [dir old-dir])]
          (is (empty? (pattern-lines page)))
          (is (str/includes? page "This click was left out of the pattern history for a, which may be incomplete."))
          (is (str/includes? page "old-mission\nOlder provisional form."))
          (is (str/includes? page "Could not read moves/2/record.edn.")))))))

(deftest no-pattern-use-keeps-the-page
  (let [click (run-click {:length 1})
        input {:clicks [click]}
        page (brief/page input)]
    (is (empty? (pattern-lines page)))
    (is (= page (with-redefs [brief/patterns-text (constantly nil)] (brief/page input))))))

(deftest an-unreadable-latest-save-leaves-the-earlier-one-and-says-so
  (with-click {:value :not-done}
    (fn [options]
      (let [one (:directory (entry/click! (assoc options :length 2)))
            two (:directory (entry/click! (assoc options :length 1)))]
        (spit (io/file two "moves/1/record.edn") "{broken")
        (let [page (verdict-page [one two])]
          (is (str/includes? (get (pattern-lines page) 2) "no result counted under this use"))
          (is (str/includes? page "left out of the pattern history for a, which may be incomplete.")))))))

(deftest a-use-without-a-pattern-says-so
  ;; Use.pattern is an Option in PatternUse.lean.
  (let [lines (pattern-page (assoc history/fresh :trail [(typing nil :adequate)]))]
    (is (str/starts-with? (get lines 2) "No pattern named. 1 accepted use."))))

(deftest an-old-receipt-ending-is-readable
  (let [old {:kind :no-verdict :refusal :repeated-receipt}
        page (ending/page old nil [])
        briefing (brief/page {:clicks [{:directory "old" :ending old :moves []}]})]
    (is (str/includes? page "No usable answer came back: repeated receipt."))
    (is (str/includes? briefing "No usable answer came back."))
    (is (not (str/includes? (str page briefing) ":repeated-receipt")))))

(defn- budget-click [directory before after]
  {:directory directory :decision {:kind :work :row {:id "a"}}
   :moves [{:n 1 :record {:before before :after after} :write {:status :written}}]})

(deftest draft-limit-counts-the-latest-save-once-and-counts-drafts
  (let [before (division/lemma-miss (division/lemma-start #{0}))
        p (division/lemma-inner before)
        d (split/draft p)
        action [:ask-split "L"]
        view (division/lemma-view p)
        one (update before :trail conj (split/ask-reply view before "L" [d]))
        second-draft (-> d (assoc :name "Second draft")
                         (assoc-in [:parts 0 :id] "new idea") (assoc-in [:parts 1 :id] "new last step")
                         (assoc-in [:parts 0 :goal] #{1}))
        two (update one :trail conj (split/ask-reply view one "L" [d second-draft])
                    [:rejected [:split-by "L" "inner"] :too-many-names [:review p]])
        first-click (budget-click "2027-01-01T10:00:00Z" before one)
        second-click (budget-click "2027-01-01T11:00:00Z" one two)
        page-one (brief/page {:clicks [first-click]})
        page-both (brief/page {:clicks [first-click second-click]})
        line "a had 3 drafts refused for adding too many new items, counting every draft of a batch in which one did."]
    (is (= [:rejected action :too-many-names [:proposals [d second-draft]]] (peek (pop (:trail two)))))
    (is (= [] (split/limit-words one [:rejected action :invalid-drafts [:proposals [second-draft]]])))
    (is (str/includes? page-one "a had 1 draft refused for adding too many new items."))
    (is (not (str/includes? page-one "counting every draft")))
    (is (= [line] (filterv #(str/starts-with? % "a had ") (str/split-lines page-both))))
    (is (= page-both (brief/page {:clicks [second-click first-click]})))
    (is (= [line] (filterv #(str/starts-with? % "a had ")
                           (str/split-lines (brief/page {:clicks [second-click]})))))))

(deftest reviews-without-a-level-count-once-per-mission
  ;; Supplied saves, with one early refusal and a second recorded review.
  (let [p (moves/unlevelled-review moves/answer)
        early (update moves/drafted :trail conj [:rejected moves/review :no-draft [:review p]])
        later (update early :trail conj [:rejected moves/review :outside-library [:review p]])
        first-click (budget-click "2027-01-01T10:00:00Z" moves/drafted early)
        second-click (budget-click "2027-01-01T11:00:00Z" early later)
        page (brief/page {:clicks [first-click second-click]})]
    (is (= 1 (split/unlevelled-reviews early)))
    (is (= 2 (split/unlevelled-reviews later)))
    (is (= ["a. 2 saved reviews have no cost level."]
           (filterv #(str/includes? % "no cost level") (str/split-lines page))))
    (is (= page (brief/page {:clicks [second-click first-click]})))
    (is (nil? (ending/unlevelled-review-text moves/drafted)))
    (is (not (str/includes? (brief/page {:clicks [(budget-click "one" moves/drafted moves/drafted)]})
                            "no cost level")))))

(deftest needed-steps-report-outcomes-and-exclude-unreadable-files
  (let [opening (occasion-fixture/typing-opening "initial")
        other (-> (occasion-fixture/typing-opening "other")
                  (assoc-in [1 :need :kind] :fit))
        future (-> (occasion-fixture/typing-opening "future")
                   (assoc-in [1 :at-boundary :date] 6))
        closed [:closed {:id "initial" :date 3
                         :disposition [:superseded "The row's text changed."]}]
        log [opening other future closed]
        input {:run {:start "2027-01-01T10:00:00Z" :count 0 :clicks []} :clicks []}
        page (brief/page (assoc input :occasions
                                {:date 5 :missions [{:mission "a" :value {:log log}}
                                                    {:mission "b" :refusal :edn}]}))]
    (is (= (brief/page input) (brief/page (assoc input :occasions {:date 5 :missions []}))))
    (is (str/includes? page "**Total** (excluding unreadable records)\n2 steps needed."))
    (is (str/includes? page "**a**\n2 steps needed."))
    (is (str/includes? page "Could not read the needed steps for b (:edn)."))
    (is (not (str/includes? page "**b**")))
    (is (not (str/includes? page "0 steps needed")))
    (is (str/includes? page "1 — withdrawn or superseded"))
    (is (str/includes? page "0 — no recorded help on this step"))
    (is (str/includes? page "A statement was needed for hole “initial” and was superseded. The row's text changed."))
    (is (str/includes? page "A fit was needed for hole “other” and is still open."))
    (is (str/includes? page "The record does not say whether these open steps are still offered."))
    (is (not (str/includes? page "future")))
    (is (= 1 (count (re-seq #"Nobody has checked" page))))
    (is (= 1 (count (re-seq #"The record covers only missions that clicks worked on" page))))
    (is (not (str/includes? page "independent")))
    (is (not (str/includes? page "%")))))

(deftest total-sums-only-records-for-the-missions-with-readable-files
  (let [opened (occasion-fixture/typing-opening "initial")
        done (occasion-fixture/typing-closing "initial" 2 :unknown)
        a {:mission "a" :value {:log [opened done]}}
        b {:mission "b" :value {:log [opened]}}
        input {:run {:start "2027-01-01T10:00:00Z" :count 0 :clicks []} :clicks []}
        page (brief/page (assoc input :occasions {:date 5 :missions [a b]}))]
    (is (str/includes? page "**Total**\n2 steps needed.\n- 0 — no recorded help on this step"))
    (is (str/includes? page "1 — not known whether the operator's help was used on this step"))
    (is (str/includes? page "**a**\n1 step needed."))
    (is (str/includes? page "**b**\n1 step needed."))))

(deftest fit-request-totals-count-an-offered-pattern-again-at-each-request
  (let [directory "/clicks/2027-01-02T10:30:00Z"
        move {:offers {:offered [["one" "1"] ["two" "2"]]
                       :judged [{:pattern ["one" "1"]}]
                       :not-judged [["two" "2"]]}}
        whole {:offers {:offered [["two" "2"]] :judged [] :not-judged [["two" "2"]]}}
        refused {:offers {:status :refused :reason :invalid-offers-record}}
        click {:directory directory :moves []}
        old (brief/page {:clicks [click]})
        text (brief/page {:clicks [(assoc click :moves [move whole refused])]})]
    (is (not (str/includes? old "with an offers file")))
    (is (str/includes? text "3 fit requests with an offers file. 1 pattern judged. 2 patterns offered but not judged."))
    (is (str/includes? text "Offered but not judged counts a pattern again at each request."))
    (is (str/includes? text "The pattern counts exclude 1 unreadable or refused record."))))
