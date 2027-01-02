(ns futon2.aif.wm.pattern-requests-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.pattern-catalogue :as catalogue]
            [futon2.aif.wm.pattern-requests :as requests]
            [futon2.aif.wm.seat-requests :as seats]
            [futon2.aif.wm.seat-requests-test :as seat-test])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

;; LifecycleClick.Example.noneAnswer, alternative, supply and nextFit.
;; Replace the fixture's symbolic hash with the hash of its actual bytes.
(def text (:text ex/view))
(def digest (host/sha256 (.getBytes text "UTF-8")))
(def fresh (-> ex/fresh
               (assoc-in [:mission :rows 0 :hole :place :reading :content-sha256] digest)
               (assoc-in [:mission :rows 0 :hole :place :reading :source :sha256] digest)))
(def row (get-in fresh [:mission :rows 0]))
(def reading (get-in row [:hole :place :reading]))
(def view (assoc ex/view :text-hash digest :library [{:key ["names/old" "name-v1"] :writer nil
                                               :parts {:if "Old" :however "But" :then "Try" :because "Why"}}]))
(def none-answer (assoc-in ex/none-answer [1 :text-hash] digest))
(def saved (:saved (click/click view fresh none-answer)))
(def library
  {:patterns [{:id "names/old" :hash "name-v1" :if "Old" :however "But"
               :then "Try" :because "Why"}]
   :unread [{:path "names/broken.flexiarg" :unread [:missing-id]}]})

(defn ask [state]
  (requests/write-pattern-request "a" [:single "x"] {} text state "initial" library "writer"))

(def request (ask saved))
(def report
  {:text-sha256 digest :pattern-id "names/clear-2" :title "Clear names"
   :if "  A name is needed. " :however "A name can mislead."
   :then "Name the outcome.\nUse its own words." :because "象 can mean several things."
   :square (:square ex/alt) :cite (:cite ex/alt)})

(defn job [data]
  {:job-id "job-1" :agent-id "writer" :state "done"
   :result (str "~~~edn\n" (pr-str data) "\n~~~")})

(defn read-answer [reply]
  (requests/written-pattern request reply "2026-12-31"))

(deftest supply-is-proposed-and-never-a-fit
  (let [{:keys [answer file exchange]} (read-answer (job report))
        draft (get-in answer [1 0])
        fitted (:pattern draft)
        key ["names/clear-2" (host/sha256 (.getBytes ^String (:text file) "UTF-8"))]
        {:keys [decision saved] :as result} (click/click view saved answer)
        next-view (click/next view (:saved (click/click view fresh none-answer)) answer)]
    (is (= [:supply [{:pattern (merge (select-keys report [:square :cite])
                            {:pattern key :reading reading :row-id "initial" :fitter "writer"
                             :judge "" :joint {:tension false :ground false :result false}})
                    :writer "writer" :parts {:if "A name is needed." :however (:however report)
                                             :then (:then report) :because (:because report)}}]]
           answer))
    (is (click/fitted? fitted))
    (is (= {:path "names/clear-2.flexiarg" :hash (second key)
            :text (str "@flexiarg names/clear-2\n@title Clear names\n"
                       "@status proposed (2026-12-31; written by writer in job job-1 "
                       "for mission a, hole initial; not yet judged)\n"
                       "\n  + IF:\n    A name is needed.\n"
                       "\n  + HOWEVER:\n    A name can mislead.\n"
                       "\n  + THEN:\n    Name the outcome.\nUse its own words.\n"
                       "\n  + BECAUSE:\n    象 can mean several things.\n")}
           file))
    (is (= (dissoc request :catalogue) (:request exchange)))
    (is (= ex/writing (:selected decision)))
    (is (= [:written {:row "initial" :text-hash digest :patterns [[key "writer"]]}]
           (peek (get-in result [:saved :trail]))))
    (is (= [{:key key :writer "writer" :parts (:parts draft)}
            (first (:library view))] (:library next-view)))
    (is (= [ex/fitting :stop] (click/actions next-view saved)))
    (is (= ex/fitting (:selected (click/choose next-view saved))))
    (is (= [] (click/answered "initial" digest saved)))
    (let [dir (.toFile (Files/createTempDirectory "pattern-library" (make-array FileAttribute 0)))
          target (io/file dir (:path file))]
      (try
        (io/make-parents target)
        (spit target (:text file) :encoding "UTF-8")
        (let [loaded (catalogue/read-library dir)
              question (seats/fits-request "a" [:single "x"] {} text reading row #{:unit} loaded
                                          (set (click/answered "initial" digest saved)) "fitter")]
          (is (= {:unread [] :patterns [(merge (select-keys file [:path :hash])
                                               {:id "names/clear-2" :if "A name is needed."
                                                :however (:however report) :then (:then report)
                                                :because (:because report)})]}
                 loaded))
          (is (str/includes? (:prompt question) "Already answered for this row and text: none\n")))
        (finally
          (doseq [f (reverse (file-seq dir))] (Files/delete (.toPath f))))))))

(deftest the-writer-declines-in-their-own-words
  (let [words "  No general rule yet.\r\n  Still looking.  "
        result (read-answer (job {:text-sha256 digest :not-written words}))]
    (is (= [:no-answer {:who "writer" :words words}] (:answer result)))
    (is (= "writer" (get-in result [:exchange :agent-id])))
    (is (nil? (:file result)))
    (is (= [:no-answer {:request :write :row "initial" :text-hash digest :who "writer" :words words}]
           (peek (get-in (click/click view saved (:answer result)) [:saved :trail]))))))

(deftest latest-tension-for-this-row-and-text
  (let [newer (assoc-in (peek (:trail saved)) [1 :tension] "latest words")
        state (update saved :trail conj
                      [:fitted (assoc ex/note :text-hash digest) :does-not]
                      newer
                      (assoc-in newer [1 :row] "other")
                      (assoc-in newer [1 :text-hash] "old"))
        q (ask state)
        prompt (:prompt q)
        positions (mapv #(str/index-of prompt %)
                        ["Mission a" "Read only. Change nothing." "latest words"
                         "What this hole has to deliver:" "Pattern library:" "Already answered"
                         "Library sections: names" "A seat that searched" "Reply with exactly"])]
    (is (= "latest words" (:tension q)))
    (is (str/includes? prompt "The fitter's words about the tension:\nlatest words\n"))
    (is (not (str/includes? prompt "no matching tension")))
    (is (not (str/includes? prompt "author")))
    (is (str/includes? prompt "Already answered for this row and text: names/old\n"))
    (is (str/includes? prompt seats/fit-fields-text))
    (is (and (every? some? positions) (apply < positions)))))

(deftest only-sections-a-new-id-can-name-are-listed
  (let [mixed (update library :patterns conj {:id "math-CA/x" :hash "h"} {:id "象/y" :hash "k"})
        q (requests/write-pattern-request "a" [:single "x"] {} text saved "initial" mixed "writer")]
    (is (str/includes? (:prompt q) "Library sections: names\n"))))

(deftest refused-before-asking
  (is (= :no-tension (:refusal (ask fresh))))
  (is (= :no-tension (:refusal (ask (update saved :trail conj
                                            [:written {:row "initial" :text-hash digest :patterns [[["names/old" "name-v1"] "writer"]]}])))))
  (doseq [[reason t id seat] [[:unknown-row text "absent" "writer"]
                             [:text-hash "edited" "initial" "writer"]
                             [:unnamed-seat text "initial" "  "]]]
    (let [result (requests/write-pattern-request "a" [:single "x"] {} t saved id library seat)]
      (is (= reason (:refusal result)))
      (is (nil? (:prompt result))))))

(defn check-refusal [expected reply]
  (let [result (read-answer reply)]
    (is (= expected (:refusal result)))
    (is (= {:request (dissoc request :catalogue) :job-id (:job-id reply)
            :agent-id (:agent-id reply) :reply (:result reply)}
           (:exchange result)))
    (is (nil? (:answer result)))
    (is (nil? (:file result)))))

(deftest job-and-report-failures
  (doseq [[reason reply] [[:wrong-seat (assoc (job report) :agent-id "other")]
                         [:job-not-done (assoc (job report) :state "running")]
                         [:text-hash (job (assoc report :text-sha256 "old"))]
                         [:no-block (assoc (job report) :result "plain")]
                         [:multiple-blocks (update (job report) :result str "\n~~~edn\n{}\n~~~")]
                         [:unreadable (assoc (job report) :result "~~~edn\n{\n~~~")]
                         [:unknown-key (job (assoc report :judge "x"))]
                         [:blank-not-written (job {:text-sha256 digest :not-written " "})]
                         [:malformed-fit (job (assoc report :square []))]
                         [:malformed-fit (job (assoc report :cite {}))]]]
    (check-refusal reason reply))
  (doseq [k (keys report)]
    (check-refusal :missing-key (job (dissoc report k))))
  (doseq [k [:title :if :however :because :then] value ["" "   " 5 nil]]
    (check-refusal :invalid-prose (job (assoc report k value)))))

(deftest id-and-copy-checks
  (doseq [id ["../x" "names/A" "names/a/b" "names/a_b" "names/" "no-section" nil]]
    (check-refusal :invalid-id (job (assoc report :pattern-id id))))
  (check-refusal :unknown-section (job (assoc report :pattern-id "else/new")))
  (doseq [id ["names/old" "names/broken"]]
    (check-refusal :id-in-use (job (assoc report :pattern-id id))))
  (let [occupied (assoc-in request [:catalogue :patterns 0 :path] "names/clear-2.flexiarg")]
    (is (= :id-in-use (:refusal (requests/written-pattern occupied (job report) "2026-12-31")))))
  ;; Two files elsewhere already claim the id, so read-library refuses them both.
  (let [claimed (update-in request [:catalogue :unread] conj
                           {:path "names/one.flexiarg"
                            :unread [[:duplicate-id "names/clear-2" ["names/two.flexiarg"]]]})]
    (is (= :id-in-use (:refusal (requests/written-pattern claimed (job report) "2026-12-31")))))
  (let [copy (merge report (select-keys (first (:patterns library)) [:if :however :because :then]))]
    (let [answer (:answer (read-answer (job copy)))
          result (click/apply view saved ex/writing answer)]
      (is (= :supply (first answer)))
      (is (= [:rejected ex/writing :copy (click/describe answer)] (peek (:trail result))))
      (is (= view (click/next view saved answer)))
      (is (str/includes? (:prompt (ask result)) "names/clear-2")))
    (is (:answer (read-answer (job (assoc copy :then "Different")))))))

(deftest headings-cannot-break-the-file
  (doseq [body ["A line\n+ IF:\nAnother" "A line\n@title False" "@title" "A line\n  + THEN:"]]
    (check-refusal :unreadable-pattern (job (assoc report :if body))))
  (check-refusal :unreadable-pattern (job (assoc report :title "Title\n@status accepted"))))

(deftest the-decline-uses-the-job-identity
  ;; read-reply rejects a mismatch. Isolate the next boundary with an
  ;; already checked exchange to distinguish the two possible sources.
  (let [reply (job {:text-sha256 digest :not-written "Not enough context."})
        checked (seats/read-reply request reply)
        addressed (assoc request :to "other")]
    (is (= :wrong-seat (:refusal (requests/written-pattern addressed reply "2026-12-31"))))
    (with-redefs [seats/read-reply (constantly checked)]
      (is (= [:no-answer {:who "writer" :words "Not enough context."}]
             (:answer (requests/written-pattern addressed reply "2026-12-31")))))))

(deftest the-written-parts-retain-their-line-breaks
  (let [parts {:if "One\r\n\r\nTwo" :however "A\r\nB" :because "象\r\n\r\nC" :then "Use it."}
        result (read-answer (job (merge report parts)))
        file (:file result)
        parsed (catalogue/parse (:path file) (.getBytes ^String (:text file) "UTF-8"))]
    (is (= parts (get-in result [:answer 1 0 :parts])
           (select-keys parsed [:if :however :because :then])))
    (is (= "writer" (get-in result [:answer 1 0 :writer])))
    (is (= (:hash parsed) (get-in result [:answer 1 0 :pattern :pattern 1])))))

(deftest copy-names-are-for-this-row-and-text-in-trail-order
  (let [citation {:pattern ["names/a" "a"] :text-hash digest}
        entry [:rejected ex/writing :copy [:supply [citation
                                                   (assoc citation :pattern ["names/b" "b"])
                                                   (assoc citation :text-hash "old")]]]
        trail (conj (:trail saved) entry (assoc entry 1 [:write-pattern "other"]) entry)
        names (#'requests/refused-copies trail "initial" digest)]
    (is (vector? names))
    (is (= ["names/a" "names/b"] names))
    (is (= [] (#'requests/refused-copies trail "initial" "new")))))

;; P-A9-61: every bad key is named, whatever the order of the reply's keys.
;; The report has nine keys, so the edn reader makes a hash map of it; the
;; declined reply keeps its written order.
(deftest refused-patterns-name-every-bad-key-in-any-order
  (let [written #(read-answer (job %))
        declined {:text-sha256 digest :not-written "No pattern fits."}]
    (seat-test/key-order-checks written report [:x :y] [:title :square])
    (seat-test/key-order-checks written declined [:x :y] [])
    (is (= :supply (first (:answer (written report)))))
    (is (= :no-answer (first (:answer (written declined)))))
    (is (= :unreadable (:refusal (written [:title]))))))
