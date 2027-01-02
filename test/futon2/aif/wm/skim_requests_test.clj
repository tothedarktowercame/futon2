(ns futon2.aif.wm.skim-requests-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-skim :as lifecycle-skim]
            [futon2.aif.wm.seat-requests-test :as seat-test]
            [futon2.aif.wm.skim-requests :as skim]))

(def text "éOpen")
(def digest (host/sha256 (.getBytes ^String text "UTF-8")))
(def reading {:source {:path "M-sample.md" :sha256 digest} :content-sha256 digest})
(def first-request (skim/skim-request "M-sample" text reading "reader" nil []))
(def place {:start-byte 2 :end-byte 6})
(def report {:text-hash digest :answer :yes :place place :quote "Open"
             :row "initial" :words "The work can begin."})
(def judgment {:text-hash digest :verdict :supported :words "The words support it."
               :receipt "note.md"})

(defn- job [seat value]
  {:agent-id seat :job-id (str seat "-job") :state "done"
   :result (str "~~~edn\n" (pr-str value) "\n~~~")})

(defn- read-answer [request value]
  (skim/read-skim request (job "reader" value)))

(defn- join-replies [request value review]
  (let [answer (read-answer request value)
        judge (skim/skim-judge-request request answer "judge")]
    (skim/skim-reply answer (skim/read-skim-judgment judge (job "judge" review)))))

(deftest supported-answers
  (doseq [kind [:yes :no :cannot-tell]]
    (let [row (when (= :yes kind) "initial")]
      (is (= {:text-hash digest :answer kind :passage place
              :reader "reader" :judge "judge" :receipt "note.md"
              :row row :words (:words report) :disagreed nil}
             (join-replies first-request (assoc report :answer kind :row row) judgment))))))

(deftest disagreement
  (doseq [kind [:yes :no :cannot-tell]]
    (is (= {:text-hash digest :answer :cannot-tell :passage place
            :reader "reader" :judge "judge" :receipt "note.md"
            :row "initial" :words (:words report)
            :disagreed {:answer kind :judge-words (:words judgment)}}
           (join-replies first-request (assoc report :answer kind)
                         (assoc judgment :verdict :not-supported))))))

(deftest questions
  (let [question "is there an open, useful part of this mission that can be started now without a person?"
        reader (:prompt (skim/skim-request "M-sample" text reading "reader" nil []))
        judge (:prompt (skim/skim-judge-request first-request (read-answer first-request report) "judge"))]
    (doseq [prompt [reader judge]]
      (is (str/includes? prompt question))
      (is (str/includes? prompt "M-sample.md"))
      (is (str/includes? prompt digest)))
    (is (str/includes? reader "Cite a nonempty passage for every answer, including no and cannot tell."))
    (is (str/includes? reader "Do not study the whole file."))
    (is (str/includes? reader "If you say yes, name the row the passage belongs to."))
    (is (str/includes? judge "Does the cited passage support this answer? After a failure, do the words answer the saved reason?"))
    (is (not (str/includes? judge "worth doing")))
    (doseq [part [":answer :yes" ":place 2 to 6" ":quote Open" ":row initial" (:words report)]]
      (is (str/includes? judge part)))
    (is (= {:refusal :text-hash} (skim/skim-request "M-sample" "changed" reading "reader" nil [])))))

(deftest failures-on-both-requests
  (let [latest [6 [:not-done {:row "a" :reason "The account was locked."}]]
        older [4 [:fill "write" {:artifact-revision "rev" :evidence [:external-judgment "No test."]}]]
        request (skim/skim-request "M-sample" text reading "reader" latest
                                   [["a" latest] ["b" older]] ["a" "b" "c"])
        answer (assoc report :row "a" :words " ")
        judge (skim/skim-judge-request request (read-answer request answer) "judge")]
    (doseq [prompt [(:prompt request) (:prompt judge)]
            part ["Latest work failure:\nEntry 6" "Row a. Entry 6" "The account was locked."
                  "Row b. Entry 4" "Commit rev. Judge's note: No test."]]
      (is (str/includes? prompt part)))
    (is (= " " (:words (join-replies request answer judgment))))
    (is (= "c" (:row (join-replies request (assoc report :row "c") judgment))))
    (is (= :unknown-row (:refusal (read-answer request (assoc report :row "initial")))))
    (is (= :unknown-row (:refusal (read-answer first-request (assoc report :row "a")))))))

(deftest passage-bytes
  (doseq [kind [:yes :no :cannot-tell]]
    (let [value (assoc report :answer kind)]
      (is (= :quote-not-at-place (:refusal (read-answer first-request (assoc value :quote "Wrong")))))
      (is (= :quote-not-at-place
             (:refusal (read-answer first-request (assoc value :place {:start-byte 1 :end-byte 5})))))
      (is (= :missing-key (:refusal (read-answer first-request (dissoc value :quote)))))
      (doseq [span [{:start-byte 2 :end-byte 8} {:start-byte 2 :end-byte 2}
                    {:start-byte 4 :end-byte 2}]]
        (is (= span (:passage (join-replies first-request (assoc value :place span) judgment))))))))

(deftest layer-refusals-pass-through
  (is (= "wrong" (:text-hash (join-replies first-request (assoc report :text-hash "wrong") judgment))))
  (is (= "wrong" (:text-hash (join-replies first-request report (assoc judgment :text-hash "wrong")))))
  (is (= "" (:receipt (join-replies first-request report (assoc judgment :receipt ""))))))

;; The mission file changed before the reader opened it, so hash and quote are
;; both of the other text. WholeClick.skimRefusal saves this as wrongHash.
(deftest a-changed-file-is-passed-on
  (let [other (host/sha256 (.getBytes "xOpened later" "UTF-8"))
        reply (join-replies first-request (assoc report :text-hash other :quote "pene") judgment)]
    (is (= other (:text-hash reply)))
    (is (= place (:passage reply)))))

;; WholeClick.workFailure counts these two endings as well.
(deftest endings-are-told-with-their-reason
  (doseq [[entry part] [[[:returned [["initial" [:not-better]]] false]
                         "another attempt is judged not better than stopping"]
                        [[:length-reached 4 false false [] false] "planned length of 4 moves without a result"]]]
    (let [request (skim/skim-request "M-sample" text reading "reader" [3 entry] [] ["initial"])
          judge (skim/skim-judge-request request (read-answer request report) "judge")]
      (doseq [prompt [(:prompt request) (:prompt judge)]]
        (is (str/includes? prompt "Latest work failure:\nEntry 3. "))
        (is (str/includes? prompt part))))))

(deftest the-question-is-the-saved-key's
  (is (= skim/question (get-in (lifecycle-skim/question-key "M-sample" digest) [1 1]))))

(deftest job-seats-and-shapes
  (let [answer (read-answer first-request report)
        judge (skim/skim-judge-request first-request answer "judge")]
    (is (= {:refusal :not-independent} (skim/skim-judge-request first-request answer "reader")))
    (is (= {:refusal :unnamed-seat} (skim/skim-judge-request first-request answer " ")))
    (is (= :wrong-seat (:refusal (skim/read-skim first-request (job "other" report)))))
    (is (= :wrong-seat (:refusal (skim/read-skim-judgment judge (job "other" judgment)))))
    (is (= :unknown-key (:refusal (read-answer first-request (assoc report :reader "other")))))
    (is (= :unknown-key (:refusal (skim/read-skim-judgment judge (job "judge" (assoc judgment :judge "other"))))))
    (is (= :unknown-answer (:refusal (read-answer first-request (assoc report :answer :maybe)))))
    (is (= :unknown-verdict (:refusal (join-replies first-request report (assoc judgment :verdict :no)))))
    (is (= :unreadable (:refusal (skim/read-skim first-request (assoc (job "reader" report) :result "~~~edn\n{\n~~~")))))
    (is (= :invalid-place (:refusal (read-answer first-request (assoc report :place {:start-byte -1 :end-byte 5})))))))

;; P-A9-61: every bad key is named, whatever the order of the reply's keys.
(deftest refused-skims-name-every-bad-key-in-any-order
  (let [answer #(read-answer first-request %)
        judge (skim/skim-judge-request first-request (answer report) "judge")
        judged #(skim/read-skim-judgment judge (job "judge" %))]
    (seat-test/key-order-checks answer report [:x :y] [:quote :row])
    (seat-test/key-order-checks #(answer (assoc report :place %)) place [:x :y] [:start-byte :end-byte])
    (seat-test/key-order-checks judged judgment [:x :y] [:words :receipt])
    ;; The right replies read as before.
    (is (= [nil report] ((juxt :refusal :report) (answer report))))
    (is (= [nil judgment] ((juxt :refusal :report) (judged judgment))))
    ;; Not a map: refused as before.
    (is (= :unreadable (:refusal (answer [:answer :yes]))))
    (is (= :unreadable (:refusal (judged [:verdict :supported]))))
    (is (= :invalid-place (:refusal (answer (assoc report :place [2 6])))))))
