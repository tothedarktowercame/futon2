(ns futon2.aif.wm.naming-requests-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.naming-requests :as naming]
            [futon2.aif.wm.saved-name :as saved-name])
  (:import [java.nio.charset StandardCharsets]))

;; WholeClickNaming.Example.positive supplies an invented text and a synthetic pin.
;; Here the frame computes the pin from exactly that text.
(def text "The benefit is a reproducible check")
(def benefit "a reproducible check")
(def codes [["CHECK" "Reproducible verification"] ["READ" "Readable results"]])

(defn byte-size [s]
  (alength (.getBytes ^String s StandardCharsets/UTF_8)))

(defn reading-of [s]
  (let [hash (host/sha256 (.getBytes ^String s StandardCharsets/UTF_8))]
    {:source {:path "/missions/b.md" :sha256 hash}
     :content-sha256 hash :receipt "file reading"}))

(def reading (reading-of text))
(def row {:id "b" :kind :none :pin (:source reading)})
(def hash-of-text (:content-sha256 reading))
(def span {:start-byte 0 :end-byte (byte-size text)})
(def report {:text-sha256 hash-of-text :benefit benefit :place span :words text :receipt "author receipt"})
(def verdict {:text-sha256 hash-of-text :verdict :stated :words "The text states it." :receipt "naming receipt"})

(defn job [seat form]
  {:job-id (str seat "-job") :state :done :agent-id seat
   :result (str "```edn\n" (pr-str form) "\n```")})

(defn request
  ([] (request nil))
  ([saved] (naming/naming-request row text reading codes saved "author")))

(defn proposed [form]
  (naming/read-naming (request) (job "author" form)))

(defn reviewed [form judgment]
  (let [answer (proposed form)
        question (naming/naming-judge-request (request) answer "judge")]
    (naming/naming-proposal answer (naming/read-naming-judgment question (job "judge" judgment)))))

(defn save-entry [link entry]
  {:mission {:entry {:id "b" :link link} :rows []} :trail [entry]})

(defn judgment-entry [answer accepted]
  [:naming {:kind :judged :answer answer :accepted accepted :asked-hash hash-of-text :reviewed true}])

(deftest positive-example-uses-the-judge-receipt
  (let [result (reviewed report verdict)
        answer (second (:proposal result))]
    (is (= [:propose {:benefit benefit :passage {:reading reading :span span}
                      :proposer "author" :judge "judge" :receipt "naming receipt" :verdict :stated}]
           (:proposal result)))
    (is (= [:naming 0] (saved-name/origin row (save-entry [:single benefit] (judgment-entry answer true)))))
    (is (= text (get-in result [:record :proposer-words])))
    (is (= (:words verdict) (get-in result [:record :judge-words])))
    (is (= "author-job" (get-in result [:record :proposer :job-id])))
    (is (= "judge-job" (get-in result [:record :judge :job-id])))))

(deftest reviewed-refusal-bars-only-that-text
  (let [negative (reviewed report (assoc verdict :verdict :not-stated))
        saved (save-entry nil (judgment-entry (second (:proposal negative)) false))
        question (request saved)
        answer (naming/read-naming question (job "author" report))
        changed (str text ".")
        pin (reading-of changed)
        next-question (naming/naming-request row changed pin codes saved "author")]
    (is (= :propose (first (:proposal negative))))
    (is (= :not-stated (get-in negative [:proposal 1 :verdict])))
    (is (str/includes? (:prompt question) (str "Do not give them again:\n" (pr-str benefit))))
    (is (= {:refusal :repeat-name} (naming/naming-judge-request question answer "judge")))
    (is (= [:repeat-name {:benefit benefit :reading reading :span span
                          :proposer "author" :receipt "author receipt"}]
           (:proposal (naming/naming-proposal answer nil))))
    (is (= [] (:barred next-question)))
    (is (= :naming-judgment
           (:kind (naming/naming-judge-request next-question
                    (naming/read-naming next-question (job "author" (assoc report :text-sha256 (:content-sha256 pin))))
                    "judge"))))))

(deftest none-stated-is-a-finding
  (let [answer (proposed {:text-sha256 hash-of-text :none "There is only a title." :receipt "note"})
        outcome (naming/naming-proposal answer nil)
        finding (second (:proposal outcome))]
    (is (= {:refusal :none-stated} (naming/naming-judge-request (request) answer "judge")))
    (is (= [:none-stated {:reading reading :proposer "author" :receipt "note"}] (:proposal outcome)))
    (is (= "There is only a title." (get-in outcome [:record :none])))
    (is (true? (saved-name/waiting? row (save-entry nil [:naming (assoc finding :kind :none-stated)]))))))

(deftest the-judge-is-asked-only-whether-the-text-states-the-benefit
  (let [code (proposed (assoc report :benefit "CHECK"))
        quoted (proposed report)
        code-prompt (:prompt (naming/naming-judge-request (request) code "judge"))
        words-prompt (:prompt (naming/naming-judge-request (request) quoted "judge"))]
    (is (true? (:listed? code)))
    (is (false? (:listed? quoted)))
    (is (false? (get-in (reviewed report verdict) [:record :listed?])))
    (is (str/includes? code-prompt "CHECK — Reproducible verification"))
    (is (str/includes? words-prompt "not one of the listed benefits"))
    (is (str/includes? words-prompt "/missions/b.md"))
    (is (str/includes? words-prompt text))
    (is (str/includes? words-prompt "Does this mission's text state that this is what the mission is for?"))
    (is (not (str/includes? (str/lower-case words-prompt) "adequate")))
    (is (= :unquoted-benefit (:reason (proposed (assoc report :benefit "NOT-SHOWN")))))
    (is (= :unquoted-benefit (:reason (proposed (assoc report :benefit "work done")))))))

(deftest span-must-be-nonempty-and-match-utf8-bytes
  (let [s "é check"
        pin (reading-of s)
        q (naming/naming-request row s pin codes nil "author")
        form {:text-sha256 (:content-sha256 pin) :benefit "check" :words "check" :receipt "note"}
        at (fn [place] (naming/read-naming q (job "author" (assoc form :place place))))]
    (is (= :benefit (:kind (at {:start-byte 3 :end-byte 8}))))
    (is (= :quote-not-at-place (:reason (at {:start-byte 2 :end-byte 7}))))
    (doseq [place [{:start-byte 3 :end-byte 9} {:start-byte 1 :end-byte 8}
                   {:start-byte 3 :end-byte 3} {:start-byte -1 :end-byte 8}
                   {:start-byte 3} {:start-byte 3 :end-byte 8 :other 1}]]
      (is (= :invalid-place (:reason (at place))) (pr-str place)))))

(deftest arrived-but-unusable-replies-have-a-nil-proposal
  (let [q (request)
        answer (proposed report)
        judge-q (naming/naming-judge-request q answer "judge")
        malformed (fn [seat] (assoc (job seat {}) :result "```edn\n{:bad\n```"))]
    (doseq [[side given reason]
            [[:author (malformed "author") :unreadable]
             [:author (assoc (job "author" {}) :result "No EDN here") :no-block]
             [:author (job "author" (assoc report :text-sha256 "old")) :text-hash]
             [:author (job "author" (assoc report :words "different")) :quote-not-at-place]
             [:author (job "author" (assoc report :place {:start-byte 0 :end-byte 500})) :invalid-place]
             [:author (job "author" (assoc report :receipt " \r\n\t")) :blank-field]
             [:author (job "author" (assoc report :benefit "")) :blank-field]
             [:author (job "author" (assoc report :words "")) :blank-field]
             [:author (job "author" {:text-sha256 hash-of-text :none " " :receipt "note"}) :blank-field]
             [:author (job "author" (assoc report :benefit "elsewhere")) :unquoted-benefit]
             [:author (job "author" (dissoc report :receipt)) :missing-key]
             [:judge (malformed "judge") :unreadable]
             [:judge (assoc (job "judge" {}) :result "") :no-block]
             [:judge (job "judge" (assoc verdict :text-sha256 "old")) :text-hash]
             [:judge (job "judge" (assoc verdict :words "\t")) :blank-field]
             [:judge (job "judge" (assoc verdict :receipt "")) :blank-field]
             [:judge (job "judge" (assoc verdict :verdict :maybe)) :unknown-verdict]
             [:judge (job "judge" (assoc verdict :extra 1)) :unknown-key]]]
      (let [outcome (if (= :author side)
                      (naming/naming-proposal (naming/read-naming q given) nil)
                      (naming/naming-proposal answer (naming/read-naming-judgment judge-q given)))]
        (is (= {:proposal nil :reason reason} (select-keys outcome [:proposal :reason])) (pr-str [side reason]))
        (is (nil? (:refusal outcome)))
        (is (= (:result given) (get-in outcome [:record (if (= :author side) :proposer :judge) :reply])))))))

(deftest missing-or-mismatched-jobs-have-no-proposal-key
  (let [q (request)
        answer (proposed report)
        judge-q (naming/naming-judge-request q answer "judge")]
    (doseq [[seat read-job join] [["author" #(naming/read-naming q %) #(naming/naming-proposal % nil)]
                                  ["judge" #(naming/read-naming-judgment judge-q %) #(naming/naming-proposal answer %)]]
            [given reason] [[(assoc (job seat {}) :state :failed) :job-not-done]
                            [(assoc (job seat {}) :result nil) :no-reply]
                            [nil :no-reply]
                            [{:refusal :deadline :job-id "pending-job"} :deadline]
                            [(assoc (job seat {}) :agent-id "another seat") :wrong-seat]
                            [(dissoc (job seat {}) :job-id) :missing-key]]]
      (let [result (join (read-job given))]
        (is (not (contains? result :proposal)))
        (is (= {:refusal reason :seat seat} (select-keys result [:refusal :seat])))
        (is (= (:agent-id given) (get-in result [:record (if (= "author" seat) :proposer :judge) :agent-id])))))))

(deftest diagnostics-name-all-bad-keys-in-either-order
  (let [q (request)
        answer (proposed report)
        judge-q (naming/naming-judge-request q answer "judge")]
    (doseq [[reader good missing-a missing-b]
            [[#(naming/read-naming q (job "author" %)) report :words :receipt]
             [#(naming/read-naming-judgment judge-q (job "judge" %)) verdict :words :receipt]]
            :let [schema (fn [form] (select-keys (reader form) [:reason :keys]))
                  without (dissoc good missing-a missing-b)]]
      (is (= {:reason :unknown-key :keys #{:z :a}}
             (schema (into (array-map :z 1 :a 2) good))
             (schema (into (array-map :a 2 :z 1) good))))
      (is (= {:reason :missing-key :keys #{missing-a missing-b}}
             (schema (into (array-map) without))
             (schema (into (array-map) (reverse (vec without)))))))))

(deftest request-refusals-build-no-question
  (let [q (request)
        answer (proposed report)]
    (is (= {:refusal :not-independent} (naming/naming-judge-request q answer "author")))
    (is (= {:refusal :unnamed-seat} (naming/naming-judge-request q answer " \t")))
    (is (= {:refusal :unnamed-seat} (naming/naming-request row text reading codes nil "\r \n")))
    (is (= {:refusal :named-row}
           (naming/naming-request (assoc row :kind [:single benefit]) text reading codes nil "author")))
    (is (= {:refusal :text-hash} (naming/naming-request row (str text ".") reading codes nil "author")))
    (is (= {:status :refused :reason :malformed-naming :index 1}
           (request {:trail [[:returned [] false] [:naming {}]]})))
    (is (= :naming (:kind (naming/naming-request row text reading codes nil "\u00a0"))))
    (is (= :propose (first (:proposal (reviewed report (assoc verdict :words "\u00a0"))))))))
