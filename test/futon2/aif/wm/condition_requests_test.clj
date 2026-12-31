(ns futon2.aif.wm.condition-requests-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.condition-requests :as conditions]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.seat-requests :as seats]))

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
