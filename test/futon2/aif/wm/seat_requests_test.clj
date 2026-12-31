(ns futon2.aif.wm.seat-requests-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.entry-field-test :as field]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-first-fit-test :as example]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.seat-requests :as seats])
  (:import [java.nio.charset StandardCharsets]))

(def ^:private catalogue
  {:patterns [{:id "press" :hash "press-v1" :if "A press is needed."
               :however "Jobs clash." :because "Only one job can run at a time."
               :then "Arrange separate slots."}
              {:id "other" :hash "other-v1" :if "Not in the prompt."}]
   :unread []})

(def ^:private request
  (seats/fit-request "a" [:single "Jobs"] {"Jobs" "Jobs run on time"}
                     example/text example/reading example/row catalogue ["past"] "writer"))

(def ^:private fit-report
  (assoc (select-keys example/pattern [:square :cite :statement])
         :text-sha256 "hash" :pattern-id "press"))

(def ^:private judge-report
  {:text-sha256 "hash" :verdict :fits :joint (:joint example/pattern)
   :adequacy :adequate :receipt example/receipt})

(defn- job [agent report]
  {:job-id (str "job-" agent) :agent-id agent :state "done"
   :result (str "First paragraph.\n```edn\n" (pr-str report)
                "\n```\nLast paragraph.")})

(def ^:private fit-reply (job "writer" fit-report))
(def ^:private accepted (seats/read-fit request fit-reply))
(def ^:private judging (seats/judge-request request accepted "reader"))

(deftest replies-give-the-example-verdict-and-write
  (doseq [[answer expected] [[:adequate {:mission (assoc example/mission :rows [example/typed-row])
                                         :breadcrumbs [example/accepted]}]
                             [:inadequate {:mission example/mission :breadcrumbs [example/refused]}]]]
    (let [reply (job "reader" (assoc judge-report :adequacy answer))
          judgment (seats/read-judgment judging reply)
          {:keys [verdict record]} (seats/typing-verdict accepted judgment)]
      (is (= (example/verdict answer) verdict))
      (is (= expected (fit/write example/mission [] verdict)))
      (is (= {:fit {:request (dissoc request :catalogue) :reply (:result fit-reply) :job-id "job-writer" :agent-id "writer"}
              :judge {:request judging :reply (:result reply) :job-id "job-reader" :agent-id "reader"}}
             record)))))

(deftest prompts-give-the-work-without-the-fitter
  (is (= [:fit "writer" "initial"] ((juxt :kind :to :row-id) request)))
  (is (= [:judge "reader"] ((juxt :kind :to) judging)))
  (doseq [phrase ["Mission a" "The benefit it is for: Jobs, \"Jobs run on time\"\n" "Read a" "hash" "initial" "Nothing has yet been written down" "library" "past"
                  ":text-sha256" ":pattern-id" ":square" ":cite" ":statement" ":none-fits"]]
    (is (str/includes? (:prompt request) phrase) phrase))
  (is (not (str/includes? (:prompt request) "Not in the prompt.")))
  (doseq [phrase ["A press is needed." "Jobs clash." "Only one job can run at a time."
                  "Arrange separate slots." "Press busy." example/statement "Answer both" "The benefit it is for: Jobs, \"Jobs run on time\"\n"
                  "realise the benefit this hole stands for"
                  "a seat other than the worker"
                  ":tension" ":ground" ":result" ":adequacy" ":receipt" "path"]]
    (is (str/includes? (:prompt judging) phrase) phrase))
  (is (not (str/includes? (:prompt judging) "writer")))
  (doseq [prompt [(:prompt request) (:prompt judging)]]
    (is (str/includes? prompt "Send no bell or whistle."))
    (is (str/includes? prompt "Read only"))
    (is (str/includes? prompt "Change nothing")))
  (is (str/includes? (:prompt judging) "/home/joe/storage/reader/"))
  (let [row (assoc-in example/row [:hole :typing] {:kind :typed :statement "Current claim"})]
    (is (str/includes? (:prompt (seats/fit-request "a" [:single "Jobs"] {} example/text example/reading row
                                                   catalogue [] "writer")) "Current claim"))))

(deftest every-form-of-benefit-is-put-in-words
  (let [titles (assoc (:titles (field/field-with-cards field/recorded-cards)) "other" "Unrelated")
        rk9 "R-K9, \"People who run the stack can read the current state on a page\""
        b08 "B08, \"Contributors seeking collaborators or clients can find aligned collaborators and paid work through their public work\""]
    (doseq [[benefits codes words] [[[:single "R-K9"] ["R-K9"] (str "The benefit it is for: " rk9 "\n")]
                                   [[:set ["B08" "R-K9"]] ["B08" "R-K9"]
                                    (str "The benefit it is for: " b08 "\n" rk9 "\n")]
                                   [[:single "missing"] [] "The benefit it is for: missing, the store gives no single wording for it\n"]
                                   [:none [] "The mission names no benefit.\n"]]]
      (let [req (seats/fit-request "a" benefits titles example/text example/reading example/row
                                   catalogue [] "writer")
            fit (seats/read-fit req fit-reply)
            judge (seats/judge-request req fit "reader")
            judgment (seats/read-judgment judge (job "reader" judge-report))
            record (:record (seats/typing-verdict fit judgment))]
        (doseq [r [req judge (get-in record [:fit :request]) (get-in record [:judge :request])]]
          (is (= (select-keys titles codes) (:titles r)))
          (is (str/includes? (:prompt r) words))
          (is (not (str/includes? (:prompt r) "Unrelated"))))))))

(deftest same-seat-gets-no-request
  (is (= {:refusal :same-seat} (seats/judge-request request accepted "writer"))))

(deftest only-the-job-identifies-the-fitter
  (let [forged (seats/read-fit request (job "writer" (assoc fit-report :fitter "impostor")))
        judgment (seats/read-judgment judging (job "reader" judge-report))]
    (is (= :unknown-key (:refusal forged)))
    (is (= "writer" (get-in (seats/typing-verdict accepted judgment) [:verdict 1 :fit :fitter])))))

(deftest job-and-block-failures
  (doseq [[read-response req agent report] [[seats/read-fit request "writer" fit-report]
                                            [seats/read-judgment judging "reader" judge-report]]]
    (let [reply (job agent report)
          text (:result reply)]
      (doseq [[check bad] [[:job-not-done (assoc reply :state "running")]
                           [:wrong-seat (assoc reply :agent-id "another")]
                           [:missing-key (dissoc reply :job-id)]
                           [:no-block (assoc reply :result (pr-str report))]
                           [:multiple-blocks (assoc reply :result (str text "\n" text))]
                           [:unreadable (assoc reply :result nil)]
                           [:unreadable (assoc reply :result "```edn\n{bad\n```")]
                           [:unreadable (assoc reply :result "```edn\n{} {}\n```")]
                           [:unreadable (assoc reply :result "```edn\n{}")]
                           [:unreadable (assoc reply :result "```edn\n[]\n```")]
                           [:text-hash (job agent (assoc report :text-sha256 "old"))]]]
        (testing (name check)
          (is (= check (:refusal (read-response req bad))))))
      (doseq [key (keys report)]
        (is (= {:refusal :missing-key :key key}
               (select-keys (read-response req (job agent (dissoc report key))) [:refusal :key]))))
      (doseq [key [:fitter :judge :pattern :pattern-hash :hash :reading :text :other]]
        (is (= {:refusal :unknown-key :key key}
               (select-keys (read-response req (job agent (assoc report key "invented"))) [:refusal :key]))))
      (is (= report (:report (read-response req (assoc reply :result (str/replace text "\n" "\r\n"))))))))
  (is (= :unknown-pattern
         (:refusal (seats/read-fit request (job "writer" (assoc fit-report :pattern-id "missing")))))))

(deftest no-fit-is-an-answer
  (let [reason "One slot cannot serve both jobs."
        result (seats/read-fit request (job "writer" {:text-sha256 "hash" :none-fits reason}))]
    (is (= [:none-fits reason nil] ((juxt :kind :none-fits :refusal) result)))
    (is (= {:refusal :no-fit} (seats/judge-request request result "reader")))
    (is (= :unreadable (:refusal (seats/read-fit request (job "writer" {:text-sha256 "hash"
                                                                         :none-fits ""})))))))

(deftest malformed-fit-never-reaches-a-judge
  (let [[fact other] (keys (:cite fit-report))
        span (get-in fit-report [:cite fact])]
    (doseq [[path bad] [[[:fit :cite fact] (update fit-report :cite dissoc fact)]
                        [[:fit :cite "extra"] (assoc-in fit-report [:cite "extra"] span)]
                        [[:fit :cite other] (assoc-in fit-report [:cite other] '(1 2 3))]
                        [[:fit :square] (assoc fit-report :square "all")]
                        [[:fit :square :then] (update fit-report :square dissoc :then)]
                        [[:fit :statement] (assoc fit-report :statement nil)]]]
      (let [result (seats/read-fit request (job "writer" bad))]
        (is (= :malformed-fit (:refusal result)))
        (is (contains? (:fields result) path) (pr-str path))
        (is (every? #{:square :cite :statement} (map second (:fields result))))
        (is (= {:refusal :no-fit} (seats/judge-request request result "reader")))))))

(deftest every-joint-answer-is-required
  (doseq [key [:tension :ground :result]]
    (let [missing (update judge-report :joint dissoc key)
          result (seats/read-judgment judging (job "reader" missing))]
      (is (= {:refusal :missing-key :key key} (select-keys result [:refusal :key])))
      (is (nil? (:verdict (seats/typing-verdict accepted result))))))
  (is (= :unknown-key (:refusal (seats/read-judgment judging
                                                     (job "reader" (assoc-in judge-report [:joint :other] true)))))))

(deftest non-fit-and-adequate-are-independent
  (let [judgment (seats/read-judgment judging (job "reader" (assoc judge-report :verdict :does-not)))
        verdict (:verdict (seats/typing-verdict accepted judgment))]
    (is (= (assoc-in (example/verdict :adequate) [1 :fit :verdict] :does-not) verdict))
    (is (= {:mission example/mission :failed #{:fits} :breadcrumbs []}
           (fit/write example/mission [] verdict)))))

(deftest utf8-passages-and-unreadable-spans
  (let [text "象 café"
        req (assoc request :text text)
        prompt (fn [start end]
                 (let [report (assoc fit-report
                                       :square {:if #{0} :however #{0} :because #{0} :then #{2}}
                                       :cite {0 {:start-byte start :end-byte end}})
                       answer (seats/read-fit req (job "writer" report))]
                   (:prompt (seats/judge-request req answer "reader"))))]
    (is (str/includes? (prompt 4 9) ": café\n"))
    (is (str/includes? (prompt 0 3) ": 象\n"))
    (doseq [[start end] [[0 10] [1 3] [0 2] [4 8] [3 3] [0 999999999999999999999N]]]
      (is (str/includes? (prompt start end) "span does not name readable text")))))

(deftest mission-fences-do-not-count-as-reply-blocks
  (let [req (assoc request :text (str example/text "\n```edn\n{:text \"another block\"}\n```"))
        reply (seats/read-fit req fit-reply)]
    (is (= :fit (:kind reply)))
    (is (= fit-report (:report reply)))
    (is (= (:result fit-reply) (get-in reply [:exchange :reply])))))

(deftest exchanges-must-belong-together
  (let [other (seats/read-fit request (job "writer" (assoc fit-report :statement "Different.")))
        judgment (seats/read-judgment judging (job "reader" judge-report))]
    (is (= :wrong-request (:refusal (seats/typing-verdict other judgment))))
    (is (= :wrong-request (:refusal (seats/judge-request (assoc request :mission-id "other")
                                                          accepted "reader"))))))

;; Exercise 1, c79/exercise-1/saved-by-the-click.edn. Keep the saved mission
;; and reading. The prior typing trail is immaterial to an attempt to fill.
(def ^:private exercise-id "M-run-produces-its-own-brief")
(def ^:private exercise-statement
  "The hole is filled when the run itself records each handoff at dispatch and links the receiving lane's output to it on return, so a reader can trace what passed between lanes and what each produced without a coordinating owner's account.")
(def ^:private exercise-hash "df661671d4c458b1f6814b3a7b02c99d3c4b514cbf277e3ce3dd5ecd8a3f7955")
(def ^:private exercise-reading
  {:source {:path "/home/joe/code/futon2/holes/missions/M-run-produces-its-own-brief.md"
            :sha256 exercise-hash}
   :content-sha256 exercise-hash
   :receipt {:path "/home/joe/code"
             :sha256 "ec456e6bf4086bb560b8afa2efcbf4fe37d9d03196f4dab86cab3c9f0a8781c6"}})
(def ^:private exercise-row
  {:hole {:id "initial" :place {:reading exercise-reading :span [0 0]}
          :resolver {:kind :agent :identity "agent"}
          :typing {:kind :typed :statement exercise-statement}}
   :scope :in-scope :needs [] :belief 1/2})
(def ^:private exercise-saved
  {:mission {:entry {:id exercise-id :link [:single "R-K9"] :needs [] :delivered false :in-scope true}
             :rows [exercise-row] :stated #{}
             :want-of {"initial" #{"The run records each handoff when it dispatches the work."
                                   "The run can reconstruct the exchange from those records alone."
                                   "Each lane records its output against the handoff when it returns the work."}}}
   :trail []})

(defn- ask-worker [rows id]
  (seats/work-request exercise-id [:single "R-K9"]
                      {"R-K9" "People who run the stack can read the current state on a page"}
                      "Today's mission text" exercise-reading rows id "worker"))

(def ^:private work-question (ask-worker [exercise-row] "initial"))
(def ^:private artifact {:repo "/home/joe/code/futon2" :commit "0123456789abcdef0123456789abcdef01234567"})
(def ^:private work-report {:text-sha256 exercise-hash :artifact artifact :what "Private worker account."})
(def ^:private work-answer (seats/read-work work-question (job "worker" work-report)))
(def ^:private work-judge (seats/work-judge-request work-question work-answer "judge"))
(def ^:private work-judgment
  {:text-sha256 exercise-hash :value :passing-witness :evidence :external-judgment :receipt "note.md"})

(deftest work-only-on-an-eligible-typed-row
  (doseq [[row reason] [[(assoc-in exercise-row [:hole :resolver :kind] :operator) :cannot-fill]
                        [(assoc-in exercise-row [:hole :typing] {:kind :untyped}) :not-typed]
                        [(assoc-in exercise-row [:hole :typing :kind] :filled) :not-typed]
                        [(assoc exercise-row :scope :out-of-scope) :cannot-fill]]]
    (is (not (click/can-fill? [row] row "initial")))
    (is (= {:refusal reason :row-id "initial"} (ask-worker [row] "initial"))))
  (is (= {:refusal :unknown-row :row-id "other"} (ask-worker [exercise-row] "other")))
  (is (= :missing-statement
         (:refusal (ask-worker [(update-in exercise-row [:hole :typing] dissoc :statement)] "initial"))))
  (with-redefs [click/can-fill? (constantly false)]
    (is (= :cannot-fill (:refusal (ask-worker [exercise-row] "initial"))))))

(deftest worker-and-judge-see-the-statement
  (is (= :work (:kind work-answer)))
  (is (= :work-judge (:kind work-judge)))
  (doseq [prompt [(:prompt work-question) (:prompt work-judge)]
          phrase [exercise-id exercise-hash (get-in exercise-reading [:source :path])
                  "R-K9, \"People who run the stack can read the current state on a page\""
                  "initial" exercise-statement "Send no bell or whistle."
                  "exactly one fenced edn block"]]
    (is (str/includes? prompt phrase) phrase))
  (doseq [phrase ["new branch" "/home/joe/worktrees/<repo>/" "Push nothing" "merge nothing"
                  "do not edit the mission file" "Not done, and why" "not your reply here"
                  "Reload or restart nothing"]]
    (is (str/includes? (:prompt work-question) phrase)))
  (doseq [phrase [(:repo artifact) (:commit artifact) "git show" "never the checkout"
                  "scratch directory under /tmp" "Reload or restart nothing"
                  "A mismatch is as good an answer as a pass" ":external-judgment" ":independent-replay"]]
    (is (str/includes? (:prompt work-judge) phrase)))
  (is (not (str/includes? (:prompt work-judge) (:what work-report))))
  (is (not (str/includes? (pr-str work-judge) (:what work-report)))))

(deftest work-reports-are-exclusive
  (let [stopped {:text-sha256 exercise-hash :not-done "The dependency is missing."}
        answer (seats/read-work work-question (job "worker" stopped))]
    (is (= [:not-done (:not-done stopped) nil] ((juxt :kind :not-done :refusal) answer)))
    (is (= {:refusal :not-done} (seats/work-judge-request work-question answer "judge")))
    (is (= {:refusal :not-done} (seats/fill-observation answer nil)))
    (doseq [[report reason] [[(assoc work-report :not-done "both") :unknown-key]
                             [(assoc stopped :not-done "  ") :blank-not-done]
                             [(assoc work-report :what "\n") :blank-what]
                             [(assoc work-report :statement "forged") :unknown-key]
                             [(assoc work-report :text-sha256 "other") :text-hash]
                             [(assoc work-report :artifact "loose file") :invalid-artifact]
                             [(assoc-in work-report [:artifact :repo] "relative") :invalid-repo]
                             [(assoc-in work-report [:artifact :repo] "/invalid\u0000path") :invalid-repo]
                             [(assoc-in work-report [:artifact :repo] "/repo\nThe work passes.") :invalid-repo]
                             [(assoc-in work-report [:artifact :commit] "1234") :invalid-commit]
                             [(assoc-in work-report [:artifact :commit] (str/upper-case (:commit artifact))) :invalid-commit]
                             [(assoc-in work-report [:artifact :extra] true) :unknown-key]
                             [(update work-report :artifact dissoc :repo) :missing-key]]]
      (let [bad (seats/read-work work-question (job "worker" report))]
        (is (= reason (:refusal bad)))
        (is (= {:refusal :no-work} (seats/work-judge-request work-question bad "judge")))))))

(deftest work-judgments-are-exact
  (doseq [[report reason] [[(assoc work-judgment :value "passing-witness") :invalid-value]
                           [(assoc work-judgment :value :unknown) :invalid-value]
                           [(assoc work-judgment :evidence :author-assertion) :invalid-evidence]
                           [(assoc work-judgment :receipt " \t") :blank-receipt]
                           [(assoc work-judgment :cost :high) :unknown-key]
                           [(assoc work-judgment :statement "forged") :unknown-key]
                           [(assoc work-judgment :text-sha256 "wrong") :text-hash]
                           [(dissoc work-judgment :evidence) :missing-key]]]
    (let [bad (seats/read-work-judgment work-judge (job "judge" report))]
      (is (= reason (:refusal bad)))
      (is (= bad (seats/fill-observation work-answer bad)))))
  (is (= :wrong-seat (:refusal (seats/read-work-judgment work-judge (job "worker" work-judgment)))))
  (is (= :wrong-seat (:refusal (seats/read-work work-question (job "judge" work-report))))))

(deftest independence-and-revision-binding
  (is (= {:refusal :same-seat} (seats/work-judge-request work-question work-answer "worker")))
  ;; Distinguish the job identity from the requested identity even if the
  ;; exchange was edited after reading. The same seat must still be refused.
  (let [edited (assoc-in work-answer [:exchange :agent-id] "actual-worker")]
    (is (= {:refusal :same-seat} (seats/work-judge-request work-question edited "actual-worker"))))
  (is (= {:refusal :wrong-request}
         (seats/work-judge-request (assoc work-question :mission-id "other") work-answer "judge")))
  (let [judgment (seats/read-work-judgment work-judge (job "judge" work-judgment))]
    (is (= {:refusal :same-seat}
           (seats/fill-observation work-answer (assoc-in judgment [:exchange :agent-id] "worker"))))
    (doseq [[path value] [[[:artifact :commit] (apply str (repeat 40 "a"))]
                          [[:artifact :repo] "/other"]
                          [[:reading :content-sha256] "different"]
                          [[:row-id] "another"]
                          [[:typing :statement] "other statement"]]]
      (is (= {:refusal :wrong-request}
             (seats/fill-observation work-answer
                                     (assoc-in judgment (into [:exchange :request] path) value)))))))

(deftest exercise-fill-observations
  ;; LifecycleClick.fillClick, run_two and run_failed_fill. The cost is
  ;; supplied only here to exercise the two complete verdicts.
  (doseq [[value evidence kind belief] [[:passing-witness :external-judgment :filled 9/10]
                                        [:recorded-mismatch :independent-replay :typed 1/10]]]
    (let [report (assoc work-judgment :value value :evidence evidence)
          judgment (seats/read-work-judgment work-judge (job "judge" report))
          {:keys [statement observation] :as result} (seats/fill-observation work-answer judgment)
          complete (assoc observation :cost :medium)
          action [:attempt-fill "initial"]
          after (click/apply exercise-saved action [:fill statement complete])]
      (is (= {:record {:work (:exchange work-answer) :judge (:exchange judgment)
                       :provisional #{:instrument}}
              :statement exercise-statement
              :observation {:hole-id "initial" :instrument (:instrument step/provisional)
                            :value value :artifact-revision (:commit artifact)
                            :author "worker" :judge "judge" :evidence [evidence "note.md"]}
              :missing #{:cost}}
             result))
      (is (= {:error :invalid-verdict :saved exercise-saved}
             (click/apply exercise-saved action [:fill statement observation])))
      (is (= {:kind kind :statement exercise-statement}
             (get-in after [:mission :rows 0 :hole :typing])))
      (is (= belief (get-in after [:mission :rows 0 :belief])))
      (is (= [[:fill exercise-statement complete 1/2 belief]] (:trail after))))))

(defn- ask-fits [hashes]
  (seats/fits-request "a" [:single "Jobs"] {"Jobs" "Jobs run on time"}
                      example/text example/reading example/row catalogue hashes "writer"))

(def ^:private batch-request (ask-fits #{}))
(def ^:private first-proposal (dissoc fit-report :text-sha256))
(def ^:private second-proposal
  (assoc first-proposal :pattern-id "other" :statement "Put the jobs in a queue."))
(def ^:private batch {:text-sha256 "hash" :fits [first-proposal second-proposal]})
(def ^:private fit-judgment (dissoc judge-report :adequacy))

(defn- read-batch [report]
  (seats/read-fits batch-request (job "writer" report)))

(defn- judge-fit [fits position reader verdict]
  (let [question (seats/fit-judge-request fits position reader)
        report (assoc fit-judgment :verdict verdict)]
    (seats/read-fit-judgment question (job reader report))))

(deftest two-fits-in-seat-order
  ;; VerdictOn.fit and twoFits. Each answer has its own judge and outcome.
  (let [fits (read-batch batch)
        first-answer (judge-fit fits 0 "reader" :fits)
        second-answer (judge-fit fits 1 "other-reader" :does-not)
        result (seats/fits-answer fits [first-answer second-answer])
        ;; VerdictOn.fit holds the statement and verdict beside the pattern.
        fitted (dissoc example/pattern :verdict :statement)
        other (assoc fitted :pattern ["other" "other-v1"] :judge "other-reader")]
    (is (= [:fit [[fitted example/statement :fits]
                  [other (:statement second-proposal) :does-not]]]
           (:answer result)))
    (is (= {:fit (update (:exchange fits) :request dissoc :catalogue)
            :judges [(:exchange first-answer) (:exchange second-answer)]}
           (:record result)))
    (is (str/includes? (get-in result [:record :fit :reply]) "Last paragraph."))
    (is (not (contains? (get-in result [:record :fit :request]) :catalogue)))
    (is (= :could-not-say
           (get-in (seats/fits-answer fits [first-answer (judge-fit fits 1 "reader" :could-not-say)])
                   [:answer 1 1 2])))))

(deftest one-fit-and-repeated-fits
  (let [one (read-batch (assoc batch :fits [first-proposal]))
        repeated (read-batch (assoc batch :fits (vec (repeat 12 first-proposal))))
        answers (mapv #(judge-fit repeated % "reader" :fits) (range 12))]
    (is (= 1 (count (get-in (seats/fits-answer one [(judge-fit one 0 "reader" :fits)]) [:answer 1]))))
    (is (= 12 (count (get-in (seats/fits-answer repeated answers) [:answer 1]))))
    (is (= :wrong-request (:refusal (seats/fits-answer repeated (vec (reverse answers))))))
    (is (= :unknown-fit (:refusal (seats/fit-judge-request one 1 "reader"))))))

(deftest none-answer-retains-the-tension
  ;; LifecycleClick.noneAnswer.
  (let [fits (read-batch {:text-sha256 "hash" :none-fits "no matching tension"})
        result (seats/fits-answer fits [])]
    (is (= [:none-fits {:tension "no matching tension" :fitter "writer" :text-hash "hash"}]
           (:answer result)))
    (is (= [] (get-in result [:record :judges])))
    (is (= :no-fit (:refusal (seats/fit-judge-request fits 0 "reader"))))
    (is (= :extra-judgment (:refusal (seats/fits-answer fits [(judge-fit (read-batch batch) 0 "reader" :fits)])))))
  (doseq [blank ["" " \n" nil]]
    (is (= :blank-tension (:refusal (read-batch {:text-sha256 "hash" :none-fits blank}))))))

(deftest empty-is-not-none
  (let [empty (read-batch (assoc batch :fits []))]
    (is (= :empty-fit (:refusal empty)))
    (is (nil? (:answer (seats/fits-answer empty [])))))
  (is (= :unreadable (:refusal (read-batch (assoc batch :fits (list first-proposal))))))
  (is (= :unknown-key (:refusal (read-batch (assoc batch :none-fits "tension"))))))

(deftest bad-second-proposal-refuses-everything
  (doseq [[bad reason field] [[(dissoc second-proposal :statement) :malformed-fit [:fit :statement]]
                              [(assoc-in second-proposal [:square :if] "wrong") :malformed-fit [:fit :square :if]]
                              [(update second-proposal :cite dissoc 0) :malformed-fit [:fit :cite 0]]
                              [(assoc second-proposal :fitter "impostor") :malformed-fit [:fit :fitter]]
                              [(assoc second-proposal :pattern-id "missing") :unknown-pattern [:fit :pattern-id]]
                              [(dissoc second-proposal :pattern-id) :malformed-fit [:fit :pattern-id]]
                              [nil :malformed-fit [:fit]]]]
    (let [result (read-batch (assoc-in batch [:fits 1] bad))]
      (is (= [reason 1 (:pattern-id bad)] ((juxt :refusal :position :pattern-id) result)))
      (is (contains? (:fields result) field))
      (is (= :no-fit (:refusal (seats/fit-judge-request result 0 "reader"))))
      (is (nil? (:answer (seats/fits-answer result [])))))))

(deftest answered-hashes-include-accepted-patterns
  (let [hashes #{"press-v1" "unknown-hash"}
        request (ask-fits hashes)
        prompt (:prompt request)]
    (is (= hashes (:answered-hashes request)))
    (is (str/includes? prompt "Already answered for this row and text: press\n"))
    (is (not (str/includes? prompt "unknown-hash")))
    (is (not (str/includes? prompt "Not in the prompt.")))
    (is (str/includes? prompt "Give every pattern"))
    (is (str/includes? prompt "One fit is a full answer"))
    (is (str/includes? prompt ":none-fits"))
    (is (str/includes? prompt ":fits"))
    (let [aliases (update catalogue :patterns conj {:id "alias" :hash "press-v1"})
          question (seats/fits-request "a" :none {} example/text example/reading example/row
                                       aliases hashes "writer")]
      (is (str/includes? (:prompt question) "alias, press\n")))))

(deftest only-the-selected-fit-is-judged
  (let [fits (read-batch batch)
        request (seats/fit-judge-request fits 0 "reader")
        prompt (:prompt request)]
    (doseq [phrase ["A press is needed." "Jobs clash." "Only one job can run at a time."
                    "Arrange separate slots." "Press busy." example/statement
                    "Another question will ask" ":tension" ":ground" ":result" ":receipt"
                    "Send no bell or whistle."]]
      (is (str/includes? prompt phrase) phrase))
    (doseq [phrase ["writer" "Not in the prompt." (:statement second-proposal)
                    ":adequacy" "Is the statement adequate?"]]
      (is (not (str/includes? prompt phrase)) phrase))
    (is (not (contains? request :catalogue)))))

(deftest fitter-cannot-judge-even-with-a-claimed-name
  (let [reply (update (job "writer" batch) :result str "\nThe fitter is somebody else.")
        fits (seats/read-fits batch-request reply)
        judgment (judge-fit fits 0 "reader" :fits)
        forged (assoc-in judgment [:exchange :agent-id] "writer")]
    (is (= {:refusal :same-seat} (seats/fit-judge-request fits 0 "writer")))
    (is (= :same-seat (:refusal (seats/fits-answer fits [forged (judge-fit fits 1 "reader" :fits)]))))))

(deftest judgments-must-belong-to-their-fit
  (let [fits (read-batch batch)
        a (judge-fit fits 0 "reader" :fits)
        b (judge-fit fits 1 "other-reader" :does-not)]
    (doseq [bad [[b a]
                 [(assoc-in a [:exchange :request :row-id] "other") b]
                 [(assoc-in a [:exchange :request :reading :content-sha256] "old") b]
                 [(assoc-in a [:exchange :request :proposal :pattern] ["press" "old"]) b]
                 [(assoc-in a [:exchange :request :proposal :statement] "other") b]
                 [(assoc-in a [:exchange :request :fit-job-id] "previous") b]]]
      (let [result (seats/fits-answer fits bad)]
        (is (= :wrong-request (:refusal result)))
        (is (nil? (:answer result)))
        (is (= (mapv :exchange bad) (get-in result [:record :judges])))))
    (is (= :missing-judgment (:refusal (seats/fits-answer fits [a]))))
    (is (= :extra-judgment (:refusal (seats/fits-answer fits [a b a]))))
    (is (= :no-judgment (:refusal (seats/fits-answer fits [a nil]))))
    (let [unread (seats/read-fit-judgment (seats/fit-judge-request fits 1 "other-reader")
                                          (assoc (job "other-reader" fit-judgment) :state "failed"))
          result (seats/fits-answer fits [a unread])]
      (is (= {:refusal :job-not-done :position 1} (select-keys result [:refusal :position :answer])))
      (is (= (:exchange a) (get-in result [:record :judges 0]))))))

(deftest fit-only-replies-have-exact-keys
  (let [question (seats/fit-judge-request (read-batch batch) 0 "reader")]
    (doseq [[read-response req agent report] [[seats/read-fits batch-request "writer" batch]
                                              [seats/read-fit-judgment question "reader" fit-judgment]]]
      (let [reply (job agent report)]
        (doseq [[reason bad] [[:job-not-done (assoc reply :state "running")]
                              [:wrong-seat (assoc reply :agent-id "another")]
                              [:missing-key (dissoc reply :job-id)]
                              [:no-block (assoc reply :result "no answer")]
                              [:multiple-blocks (update reply :result str "\n" (:result reply))]
                              [:unreadable (assoc reply :result "```edn\n{bad\n```")]
                              [:text-hash (job agent (assoc report :text-sha256 "old"))]
                              [:unknown-key (job agent (assoc report :adequacy :adequate))]]]
          (is (= reason (:refusal (read-response req bad)))))
        (doseq [key (keys report)]
          (is (= :missing-key (:refusal (read-response req (job agent (dissoc report key)))))))))
    (doseq [[reason report] [[:invalid-verdict (assoc fit-judgment :verdict :yes)]
                             [:invalid-joint (assoc-in fit-judgment [:joint :result] "true")]
                             [:missing-key (update fit-judgment :joint dissoc :result)]
                             [:unknown-key (assoc-in fit-judgment [:joint :extra] true)]
                             [:blank-receipt (assoc fit-judgment :receipt " ")]]]
      (is (= reason (:refusal (seats/read-fit-judgment question (job "reader" report))))))))

(def ^:private text-hash (host/sha256 (.getBytes ^String example/text StandardCharsets/UTF_8)))

(defn- accepted-statement []
  (let [question (assoc-in batch-request [:reading :content-sha256] text-hash)
        report {:text-sha256 text-hash :fits [first-proposal]}
        fits (seats/read-fits question (job "writer" report))
        judgment (seats/read-fit-judgment
                  (seats/fit-judge-request fits 0 "reader")
                  (job "reader" (assoc fit-judgment :text-sha256 text-hash)))]
    (get-in (seats/fits-answer fits [judgment]) [:answer 1 0])))

(defn- ask-adequacy [seat]
  (let [[fitted statement] (accepted-statement)]
    (seats/adequacy-request "a" [:single "Jobs"] {"Jobs" "Jobs run on time"}
                            example/text example/row catalogue fitted statement seat)))

(def ^:private adequacy-report
  {:text-sha256 text-hash :adequacy :inadequate :receipt example/receipt})

(deftest standalone-question-shares-the-original-wording
  ;; SHA-256 of the UTF-8 prompt from main d2e5067ed, with this same example.
  (is (= "4dcf8c78f61750b21e676dd59b3b2016d913ad4afb44241e6b11c734b3f6458a"
         (host/sha256 (.getBytes ^String (:prompt judging) StandardCharsets/UTF_8))))
  (let [question (ask-adequacy "reader")
        prompt (:prompt question)
        other (ask-adequacy "another-reader")]
    (is (= "another-reader" (:to other)))
    (is (= "reader" (:to question)))
    (is (= text-hash (get-in question [:reading :content-sha256])))
    (is (not (contains? question :catalogue)))
    (doseq [phrase ["Jobs run on time" "initial" text-hash "Pattern press"
                    "A press is needed." "Jobs clash." "Only one job can run at a time."
                    "Arrange separate slots." (pr-str (:square example/pattern))
                    "Press busy." example/statement "Take the pattern as fitting"
                    "Send no bell or whistle." @#'seats/adequacy-question]]
      (is (str/includes? prompt phrase) phrase))
    (doseq [phrase ["Does the pattern fit?" "2. Is" ":joint" ":verdict" "Not in the prompt."]]
      (is (not (str/includes? prompt phrase)) phrase))))

(deftest adequacy-judge-comes-from-the-job
  ;; Isolate provenance after the reader has checked that the two ids agree.
  (let [question (ask-adequacy "reader")
        reply (job "reader" adequacy-report)
        checked (@#'seats/read-reply question reply)]
    (with-redefs-fn {#'seats/read-reply (fn [_ _] checked)}
      #(is (= "reader" (:judge (seats/read-adequacy (assoc question :to "other") reply)))))))

(deftest adequacy-requires-one-exact-report
  (let [question (ask-adequacy "reader")
        reply (job "reader" adequacy-report)]
    (doseq [[reason bad] [[:no-block "No answer"]
                          [:multiple-blocks (str (:result reply) "\n" (:result reply))]
                          [:unreadable "```edn\n{\n```"]
                          [:unknown-key (:result (job "reader" (assoc adequacy-report :judge "x")))]
                          [:missing-key (:result (job "reader" (dissoc adequacy-report :adequacy)))]
                          [:missing-key (:result (job "reader" (dissoc adequacy-report :text-sha256)))]]]
      (is (= reason (:refusal (seats/read-adequacy question (assoc reply :result bad))))))))
