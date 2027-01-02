(ns futon2.aif.wm.condition-requests-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.condition-requests :as conditions]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.seat-requests :as seats]
            [futon2.aif.wm.seat-requests-test :as seat-test]))

(defn- ask [text]
  (let [hash (host/sha256 (.getBytes ^String text "UTF-8"))]
    (conditions/conditions-request "a" [:single "x"] {"x" "Working press" "y" "Other"}
                                   text {:source {:path "a.md" :sha256 hash}
                                         :content-sha256 hash :receipt "receipt"} "lister")))

(defn- job [report]
  {:state "done" :agent-id "lister" :job-id "job-1"
   :result (str "~~~edn\n" (pr-str report) "\n~~~")})

(defn- quote-at [words start end]
  {:words words :place {:start-byte start :end-byte end}})

(defn- report [request entries]
  {:text-sha256 (get-in request [:reading :content-sha256]) :conditions entries})

;; WholeClickStartingFact.Conditions.list. Make the third passage a box
;; line, keeping the first two spans. Words replace the Lean's fact indices.
(def text "Name required. Proof required.\n- [x] Date recorded.")
(def request (ask text))
(def entries [(quote-at "Name required." 0 14)
              (quote-at "Proof required." 15 30)
              (quote-at "- [x] Date recorded." 31 51)])
(def answer (report request entries))

(deftest the-list-is-in-file-order-with-the-quoted-facts
  (let [result (conditions/read-conditions request (job answer))
        reversed (conditions/read-conditions request (job (update answer :conditions (comp vec reverse))))
        list (assoc (select-keys result [:lister :text-hash :conditions])
                    :judge "reviewer" :receipt "list receipt")
        goals (into #{} (comp (remove :ticked) (map :fact)) (:conditions list))]
    (is (= {:kind :conditions :lister "lister" :text-hash (:text-sha256 answer)
            :conditions [{:words "Name required." :place [0 14] :ticked false :fact "Name required."}
                         {:words "Proof required." :place [15 30] :ticked false :fact "Proof required."}
                         {:words "- [x] Date recorded." :place [31 51] :ticked true
                          :fact "- [x] Date recorded."}]}
           (dissoc result :exchange)))
    (is (= (:conditions result) (:conditions reversed)))
    (is (= #{"Name required." "Proof required."} goals))
    (is (= #{:text-hash :lister :judge :receipt :conditions} (set (keys list))))
    (is (= {:request request :agent-id "lister" :job-id "job-1" :reply (:result (job answer))}
           (:exchange result)))))

(deftest the-question-has-no-hole
  (let [prompt (:prompt request)]
    (is (= {"x" "Working press"} (:titles request)))
    (is (= text (:text request)))
    (is (str/starts-with? prompt (str "Mission a\nThe benefit it is for: x, \"Working press\"\n"
                                      "Read a.md\nSHA-256 of the bytes: " (:text-sha256 answer)
                                      "\nRead only. Change nothing.\n")))
    (is (not (str/includes? prompt "A hole is")))
    (doseq [phrase ["ticked and unticked" "A different seat will judge the list"
                    "Cut the bytes to check them." ":none" "Send no bell or whistle."]]
      (is (str/includes? prompt phrase)))
    (doseq [[reason t seat] [[:text-hash "edited" "lister"] [:unnamed-seat text " \t"]]]
      (is (= {:refusal reason}
             (conditions/conditions-request "a" :none {} t (:reading request) seat))))))

(deftest byte-spans-and-box-markers
  (let [text "象\r\n  * [X] One\r\n+ [ ] Two\r\n- [x] Three"
        request (ask text)
        entries [(quote-at "  * [X] One" 5 16)
                 (quote-at "+ [ ] Two" 18 27)
                 (quote-at "- [x] Three" 29 40)]
        result (conditions/read-conditions request (job (report request entries)))]
    (is (= [true false true] (mapv :ticked (:conditions result))))
    (is (= [[5 16] [18 27] [29 40]] (mapv :place (:conditions result))))
    (is (= (mapv :words entries) (mapv :fact (:conditions result))))))

(defn- refusal [request reply reason index]
  (let [result (conditions/read-conditions request reply)]
    (is (= [reason index] ((juxt :refusal :index) result)))
    (is (= {:request request :agent-id (:agent-id reply) :job-id (:job-id reply) :reply (:result reply)}
           (:exchange result)))
    (is (nil? (:conditions result)))
    result))

(deftest a-bad-quotation-refuses-the-whole-list
  (doseq [[reason bad] [[:unreadable-place (quote-at "Name" -1 4)]
                        [:unreadable-place (quote-at "Name" 4 4)]
                        [:unreadable-place (quote-at "Name" 6 3)]
                        [:unreadable-place (quote-at "Name" 0 999)]
                        [:unreadable-place (quote-at "Name" 0 4.0)]
                        [:unreadable-place (assoc (first entries) :place [0 14])]
                        [:words-not-at-place (quote-at "Name required" 0 14)]
                        [:repeated-words (first entries)]
                        [:overlapping-places (quote-at "required." 5 14)]
                        [:unknown-key (assoc (first entries) :ticked false)]
                        [:unknown-key (assoc-in (first entries) [:place :extra] 0)]
                        [:missing-key (dissoc (first entries) :words)]
                        [:missing-key (dissoc (first entries) :place)]
                        [:invalid-words (assoc (first entries) :words nil)]
                        [:invalid-condition "Name required."]]]
    (let [reply (job (assoc answer :conditions [(first entries) bad nil]))
          result (refusal request reply reason 1)]
      (when (= reason :words-not-at-place)
        (is (= "Name required." (:actual result))))))
  (let [q (ask "象 Name")]
    (refusal q (job (report q [(quote-at "Name" 1 8)])) :unreadable-place 0))
  (let [q (ask "same same")]
    (refusal q (job (report q [(quote-at "same" 5 9) (quote-at "same" 0 4)])) :repeated-words 1))
  (let [q (ask "abcdef")]
    (refusal q (job (report q [(quote-at "def" 3 6) (quote-at "abcd" 0 4)])) :overlapping-places 1)
    (is (= ["abc" "def"] (mapv :fact (:conditions (conditions/read-conditions
                                                    q (job (report q [(quote-at "def" 3 6)
                                                                      (quote-at "abc" 0 3)])))))))))

(deftest a-passage-cannot-join-boxes
  (let [s "Heading\r\n- [ ] One\r\n  + [X] Two"
        q (ask s)]
    (refusal q (job (report q [(quote-at s 0 (count s))])) :several-boxes 0)))

(deftest a-ticked-box-cannot-read-as-open
  ;; Without its marker, "- [x] One" would be listed as still owed.
  (let [s "Heading\n  - [x] One. Two."
        q (ask s)]
    (doseq [[words start] [["Heading\n  - [x] One. Two." 0] ["[x] One. Two." 12]
                           ["One. Two." 16] ["Two." 21]]]
      (refusal q (job (report q [(quote-at words start 25)])) :box-not-at-start 0))
    (doseq [[words start] [["  - [x] One. Two." 8] ["- [x] One. Two." 10]]]
      (is (true? (get-in (conditions/read-conditions q (job (report q [(quote-at words start 25)])))
                         [:conditions 0 :ticked]))))))

(deftest a-mismatch-shows-only-the-first-200-characters
  (let [s (str (apply str (repeat 200 "象")) "tail")
        q (ask s)
        result (refusal q (job (report q [(quote-at "wrong" 0 604)])) :words-not-at-place 0)]
    (is (= (subs s 0 200) (:actual result)))))

(deftest only-an-empty-list-needs-a-reason
  (let [empty (report request [])
        words "No completion criteria."
        result (conditions/read-conditions request (job (assoc empty :none words)))]
    (is (= [[] words] ((juxt :conditions :none) result)))
    (refusal request (job empty) :missing-key nil)
    (refusal request (job (assoc empty :none " ")) :blank-none nil)
    (refusal request (job (assoc answer :none words)) :unknown-key nil)
    (refusal request (job (assoc answer :conditions (list (first entries)))) :invalid-conditions nil)))

(deftest job-and-block-failures-keep-the-exchange
  (let [reply (job answer)]
    (doseq [[reason bad] [[:wrong-seat (assoc reply :agent-id "other")]
                          [:job-not-done (assoc reply :state "running")]
                          [:missing-key (dissoc reply :job-id)]
                          [:no-block (assoc reply :result "No answer.")]
                          [:multiple-blocks (update reply :result str "\n" (:result reply))]
                          [:unreadable (assoc reply :result "~~~edn\n{\n~~~")]
                          [:unreadable (assoc reply :result nil)]
                          [:text-hash (job (assoc answer :text-sha256 "wrong"))]
                          [:missing-key (job (dissoc answer :text-sha256))]
                          [:missing-key (job (dissoc answer :conditions))]
                          [:unknown-key (job (assoc answer :judge "other"))]]]
      (refusal request bad reason nil))))

(deftest lister-comes-from-the-job
  ;; Isolate the provenance after read-reply has checked equality of seats.
  (let [reply (job answer)
        verified (seats/read-reply request reply)]
    (with-redefs [seats/read-reply (constantly verified)]
      (is (= "lister" (:lister (conditions/read-conditions (assoc request :to "other") reply)))))))

;; J-L23-11 part B, shortened to a test file. Like the judgment there,
;; the coherence claim repeats a ticked check, and a later change is optional.
(def passages ["- [x] The model passes the coherence test."
               "- [X] The updater is shared."
               "- [x] The replay is recorded."
               "The model reconstructs the prior."
               "The model names its domain."
               "The predictions differ.\nBoth policies are named."
               "The report includes a score."
               "A change needs approval."])
(def model-text (str "象\n" (str/join "\n" passages) "\nThe report gives limits."))
(def model-request (ask model-text))
(defn- passage [words]
  (let [index (str/index-of model-text words)
        offset (alength (.getBytes (subs model-text 0 index) "UTF-8"))]
    (quote-at words offset (+ offset (alength (.getBytes ^String words "UTF-8"))))))

(def listing (conditions/read-conditions model-request
                                         (job (report model-request (mapv passage passages)))))
(defn- judge-question [request listing seat]
  (conditions/conditions-judge-request "a" [:single "x"] (:titles request) (:text request)
                                      (:reading request) listing seat))
(def question (judge-question model-request listing "reviewer"))
(def repeat-strike {:number 4 :why :repeat :same-as 1 :reason "One coherence test settles both."})
(def optional-strike {:number 8 :why :not-a-condition :reason "Doing nothing satisfies this rule."})
(def judgment {:text-sha256 (:text-hash listing) :strikes [repeat-strike optional-strike]
               :left-out [] :receipt "/home/joe/storage/reviewer/note.md"})
(defn- review-job [answer]
  (assoc (job answer) :job-id "job-2" :agent-id "reviewer"))
(defn- review [answer]
  (conditions/read-conditions-judgment question (review-job answer)))

(defn- judgment-refusal [reply reason]
  (let [result (conditions/read-conditions-judgment question reply)]
    (is (= reason (:refusal result)))
    (is (= {:request question :agent-id (:agent-id reply) :job-id (:job-id reply) :reply (:result reply)}
           (:exchange result)))
    (is (nil? (:list result)))
    result))

(deftest the-question-gives-the-file-and-each-passage-in-order
  (let [prompt (:prompt question)
        numbered (apply str (map-indexed (fn [i words]
                                           (str "Passage " (inc i) ", "
                                                (if (< i 3) "marked done in the file" "not marked done")
                                                ":\n" words "\n\n"))
                                         passages))]
    (is (= model-text (:text question)))
    (is (str/starts-with? prompt
                         (str (seats/mission-context question)
                              "Another seat read the file and quoted these passages as what must be so "
                              "for this mission to be complete. Judge its list.\n\n" numbered)))
    (doseq [phrase ["a single check would settle both" "keep both" "the end of one phase only"
                    "doing nothing would satisfy" "do not strike a passage because it is marked"
                    "could still fail with everything kept here satisfied" "only says how to check"
                    "/home/joe/storage/reviewer/" seats/collected ":strikes" ":left-out" ":receipt"]]
      (is (str/includes? prompt phrase)))
    (is (= {:refusal :same-seat} (judge-question model-request listing "lister")))
    (is (= {:refusal :unnamed-seat} (judge-question model-request listing " \t")))
    (is (= {:refusal :text-hash} (judge-question (assoc model-request :text "other") listing "reviewer")))
    (is (= {:refusal :text-hash} (judge-question (assoc-in model-request [:reading :content-sha256] "other")
                                                listing "reviewer")))
    (is (= {:refusal :text-hash} (judge-question model-request (assoc listing :text-hash "other") "reviewer")))
    (let [bad (conditions/read-conditions model-request (job {}))]
      (is (= bad (judge-question model-request bad "reviewer"))))))

(deftest the-kept-list-and-the-struck-passages-are-whole
  (let [result (review judgment)
        conditions (:conditions listing)
        kept (mapv conditions [0 1 2 4 5 6])
        expected {:text-hash (:text-hash listing) :lister "lister" :judge "reviewer"
                  :receipt (:receipt judgment) :conditions kept}
        struck [(assoc (dissoc repeat-strike :number) :condition (conditions 3) :same-as (first passages))
                (assoc (dissoc optional-strike :number) :condition (conditions 7))]
        goals (set (mapv passages [4 5 6]))
        input (start/start-input "a" (:reading model-request) [:single "x"])
        state (:saved (click/resume input "a" nil (:list result)))]
    (is (= {:kind :judged-list :list expected :struck struck} (dissoc result :exchange)))
    (is (= {:request question :agent-id "reviewer" :job-id "job-2" :reply (:result (review-job judgment))}
           (:exchange result)))
    (is (nil? (click/list-issue (:list result) (:text-hash listing))))
    (is (= goals (click/goals (:list result))))
    (is (= {"initial" goals} (get-in state [:mission :want-of])))
    (is (= [[:conditions expected]] (:trail state)))
    (is (= 1 (count (get-in state [:mission :rows]))))))

(deftest an-omission-returns-the-strikes-and-no-list
  (let [words "The report gives limits."
        reason "  The score alone leaves this open.\n象  "
        missed (assoc (passage words) :reason reason)
        result (review (assoc judgment :left-out [missed]))
        place (:place missed)]
    (is (= {:kind :left-out :judge "reviewer" :receipt (:receipt judgment)
            :struck (:struck (review judgment))
            :left-out [{:words words :fact words :ticked false :reason reason
                        :place [(:start-byte place) (:end-byte place)]}]}
           (dissoc result :exchange)))
    (is (not (contains? result :list)))
    (is (= "job-2" (get-in result [:exchange :job-id])))))

(deftest omissions-may-extend-a-listed-passage
  (let [words "The report includes a score.\nA change needs approval."
        missed (assoc (passage words) :reason "The passage was cut short.")
        result (review (assoc judgment :left-out [missed]))]
    (is (= :left-out (:kind result)))
    (is (= [words] (mapv :words (:left-out result))))))

(deftest the-click-decides-if-the-list-is-long-enough
  (let [empty (conditions/read-conditions model-request
                                          (job (assoc (report model-request []) :none "No criteria.\nOnly questions.")))
        q (judge-question model-request empty "reviewer")
        result (conditions/read-conditions-judgment q (review-job (assoc judgment :strikes [])))
        one (review (update judgment :strikes into [(assoc optional-strike :number 5)
                                                   (assoc optional-strike :number 6)]))]
    (is (str/includes? (:prompt q) "No criteria.\nOnly questions."))
    (is (str/includes? (:prompt q) "Read the file for anything the list leaves out"))
    (is (not (str/includes? (:prompt q) "Strike a passage")))
    (is (str/includes? (:prompt q) ":strikes []"))
    (is (= [:judged-list :judged-list] (mapv :kind [result one])))
    (is (= [] (get-in result [:list :conditions])))
    (is (= #{(passages 6)} (click/goals (:list one))))
    (is (= :no-open-condition (click/list-issue (:list result) (:text-hash listing))))
    (is (nil? (click/list-issue (:list one) (:text-hash listing))))))

(deftest invalid-strikes-keep-the-exchange
  (doseq [[reason strikes] [[:invalid-strikes '()] [:invalid-strike [nil]]
                            [:strike-number [(assoc repeat-strike :number 0)]]
                            [:strike-number [(assoc repeat-strike :number 9)]]
                            [:strike-number [(assoc repeat-strike :number 1.0)]]
                            [:strike-number [(assoc repeat-strike :same-as "1")]]
                            [:strike-number [(assoc repeat-strike :same-as 9)]]
                            [:repeated-strike [repeat-strike repeat-strike]]
                            [:unknown-why [(assoc repeat-strike :why :other)]]
                            [:self-repeat [(assoc repeat-strike :same-as 4)]]
                            [:struck-target [(assoc repeat-strike :same-as 8) optional-strike]]
                            [:struck-target [optional-strike (assoc repeat-strike :same-as 8)]]
                            [:missing-key [(dissoc repeat-strike :same-as)]]
                            [:unknown-key [(assoc optional-strike :same-as 1)]]
                            [:blank-reason [(assoc repeat-strike :reason " \n")]]
                            [:missing-key [(dissoc optional-strike :reason)]]
                            [:unknown-key [(assoc optional-strike :extra true)]]]]
    (judgment-refusal (review-job (assoc judgment :strikes strikes)) reason)))

(deftest omissions-must-be-distinct-quotations-at-new-places
  (let [missed (assoc (passage "The report gives limits.") :reason "An independent check.")
        shorter (assoc (passage "gives limits.") :reason "A shorter version.")
        listed (fn [i] (assoc (passage (passages i)) :reason "Already there."))]
    (doseq [[reason entries] [[:invalid-left-out "none"]
                              [:already-listed [(listed 0)]] [:already-listed [(listed 3)]]
                              [:already-listed [(listed 7)]]
                              [:blank-reason [(assoc missed :reason " ")]]
                              [:missing-key [(dissoc missed :reason)]]
                              [:unknown-key [(assoc missed :extra true)]]
                              [:unreadable-place [(assoc-in missed [:place :start-byte] 1)]]
                              [:words-not-at-place [(assoc missed :words "Untrue.")]]
                              [:box-not-at-start [(assoc (passage "The updater is shared.") :reason "Missing.")]]
                              [:repeated-words [missed missed]]
                              [:overlapping-places [missed shorter]]]]
      (judgment-refusal (review-job (assoc judgment :left-out entries)) reason))))

(deftest the-judge-must-answer-for-this-text-and-in-its-own-job
  (doseq [[reason reply] [[:wrong-seat (assoc (review-job judgment) :agent-id "other")]
                          [:text-hash (review-job (assoc judgment :text-sha256 "other"))]
                          [:blank-receipt (review-job (assoc judgment :receipt " \t"))]
                          [:missing-key (review-job (dissoc judgment :strikes))]
                          [:missing-key (review-job (dissoc judgment :left-out))]
                          [:missing-key (review-job (dissoc judgment :receipt))]
                          [:unknown-key (review-job (assoc judgment :judge "other"))]]]
    (judgment-refusal reply reason)))

(deftest judge-comes-from-the-job
  ;; read-reply checks equality first. Isolate the provenance at its output
  ;; as in lister-comes-from-the-job, for both kinds of answer.
  (doseq [answer [judgment (assoc judgment :left-out [(assoc (passage "The report gives limits.")
                                                             :reason "Independent check.")])]]
    (let [reply (review-job answer)
          verified (seats/read-reply question reply)]
      (with-redefs [seats/read-reply (constantly verified)]
        (let [result (conditions/read-conditions-judgment (assoc question :to "other") reply)]
          (is (= "reviewer" (or (:judge result) (get-in result [:list :judge])))))))))

(deftest the-return-question-preserves-the-first-question-and-the-judges-words
  (let [reason "  The report needs limits.\n象  "
        missed (assoc (passage "The report gives limits.") :reason reason)
        result (review (assoc judgment :left-out [missed]))
        again (conditions/conditions-again-request model-request listing result)
        context (seats/mission-context model-request)
        prompt (:prompt again)]
    (is (= (dissoc model-request :prompt) (dissoc again :prompt)))
    (is (str/starts-with? prompt (str context "A different seat judged your list.")))
    (is (str/ends-with? prompt (subs (:prompt model-request) (count context))))
    (doseq [[i words] (map-indexed vector passages)]
      (is (str/includes? prompt (str "Passage " (inc i) ":\n" words "\n"))))
    (doseq [phrase [(:reason repeat-strike) (:reason optional-strike) (:words missed) reason
                    (str "Repeats:\n" (first passages)) "Give the whole list again, not only the changes."
                    "Follow the file where you disagree with the judge."]]
      (is (str/includes? prompt phrase)))
    (is (= (:conditions listing)
           (:conditions (conditions/read-conditions again (job (report again (mapv passage passages)))))))
    (is (= again (conditions/conditions-again-request model-request
                                                     (update-in listing [:exchange :request] dissoc :text)
                                                     result)))))

(deftest only-an-omission-on-this-list-can-go-back
  (let [missed (assoc (passage "The report gives limits.") :reason "It can fail separately.")
        result (review (assoc judgment :left-out [missed]))]
    (doseq [[reason request list decision]
            [[:not-left-out model-request listing (review judgment)]
             [:not-left-out model-request listing (assoc result :left-out [])]
             [:wrong-listing model-request (update listing :conditions pop) result]
             [:wrong-lister model-request (assoc listing :lister "other") result]
             [:wrong-lister (assoc model-request :to "other") listing result]
             [:wrong-lister model-request listing (assoc-in result [:exchange :request :listing :lister] "other")]
             [:text-hash (assoc model-request :text "new") listing result]
             [:text-hash model-request (assoc listing :text-hash "other") result]
             [:text-hash model-request listing (assoc-in result [:exchange :request :text] "other")]
             [:wrong-request (assoc model-request :mission-id "other") listing result]
             [:wrong-request model-request listing (assoc-in result [:exchange :request :mission-id] "other")]]]
      (is (= {:refusal reason} (conditions/conditions-again-request request list decision))))))

(deftest an-empty-list-can-be-returned-for-an-omission
  (let [empty (conditions/read-conditions model-request
                                          (job (assoc (report model-request []) :none "No criteria.")))
        q (judge-question model-request empty "reviewer")
        missed (assoc (passage "The report gives limits.") :reason "The report needs limits.")
        reply (assoc judgment :strikes [] :left-out [missed])
        decision (conditions/read-conditions-judgment q (review-job reply))
        again (conditions/conditions-again-request model-request empty decision)]
    (is (str/includes? (:prompt again) "You gave an empty list. Your reason:\nNo criteria."))
    (is (str/includes? (:prompt again) "What the judge struck and why:\nNothing."))
    (is (str/includes? (:prompt again) (:words missed)))))

;; P-A9-61: every bad key is named, whatever the order of the reply's keys.
(deftest refused-conditions-name-every-bad-key-in-any-order
  (let [listed #(conditions/read-conditions request (job %))
        entry #(listed (assoc answer :conditions [%]))
        strike #(review (assoc judgment :strikes [%]))
        omission #(review (assoc judgment :left-out [%]))
        missed (assoc (passage "The report gives limits.") :reason "An independent check.")]
    (seat-test/key-order-checks listed answer [:x :y] [:text-sha256 :conditions])
    (seat-test/key-order-checks listed (assoc answer :conditions [] :none "None here.") [:x :y] [:text-sha256 :none])
    (seat-test/key-order-checks entry (first entries) [:x :y] [:words :place])
    (seat-test/key-order-checks #(entry (assoc (first entries) :place %)) (:place (first entries))
                                [:x :y] [:start-byte :end-byte])
    (seat-test/key-order-checks review judgment [:x :y] [:strikes :receipt])
    (seat-test/key-order-checks strike repeat-strike [:x :y] [:number :same-as])
    (seat-test/key-order-checks strike optional-strike [:x :y] [:number :reason])
    (seat-test/key-order-checks omission missed [:x :y] [:words :place])
    ;; The right replies read as before.
    (is (= :conditions (:kind (listed answer))))
    (is (= 3 (count (:conditions (listed answer)))))
    (is (nil? (:refusal (review judgment))))
    (is (= "None here." (:none (listed (assoc answer :conditions [] :none "None here.")))))
    ;; Not a map: refused as before.
    (is (= :unreadable (:refusal (listed [:conditions]))))
    (is (= :unreadable (:refusal (review [:strikes]))))
    (is (= :invalid-condition (:refusal (entry [:words]))))
    (is (= :unreadable-place (:refusal (entry (assoc (first entries) :place [0 14])))))
    (is (= :invalid-strike (:refusal (strike [:number]))))
    (is (= :invalid-condition (:refusal (omission [:words]))))
    ;; Hand-named single keys are a set of one.
    (is (= #{:why} (:keys (strike (dissoc optional-strike :why)))))
    (is (= #{:reason} (:keys (omission (dissoc missed :reason)))))))
