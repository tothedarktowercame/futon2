(ns futon2.aif.wm.seat-requests-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.entry-field-test :as field]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-first-fit-test :as example]
            [futon2.aif.wm.seat-requests :as seats]))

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
