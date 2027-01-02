(ns futon2.aif.wm.split-requests-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [clojure.walk :as walk]
            [clojure.java.io :as io]
            [futon2.aif.wm.click-ending :as ending]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.saved-store-test :as disk]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as fixture]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-test :as example]
            [futon2.aif.wm.pattern-catalogue :as library]
            [futon2.aif.wm.seat-requests :as seats]
            [futon2.aif.wm.seat-requests-test :as seat-test]
            [futon2.aif.wm.split-requests :as requests]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as worker]))

;; LifecycleSplit.Example.plan and initial, 1a1bc4ca06. The example
;; reading uses the literal "hash", and its two facts are true and false.
(defn- unreviewed [plan]
  (-> plan
      (assoc :review nil)
      (update :parts #(mapv (fn [part] (assoc part :vote nil :feasibility nil)) %))))

(def ^:private proposal (unreviewed example/plan))

(def ^:private catalogue
  {:patterns [{:id "blueprints/z" :path "a.flexiarg" :hash "hz"}
              {:id "other/blueprints/a" :path "blueprints/other.flexiarg" :hash "other"}
              {:id "blueprints/a" :path "z.flexiarg" :hash "ha"}
              {:id "blueprints-extra/b" :path "extra.flexiarg" :hash "extra"}
              {:id "blueprints/m" :path "nested/m.flexiarg" :hash "hm"}]
   :unread []})

(defn- ask [p seat]
  (requests/split-review-request "a" [:single "x"] {"x" "Both facts"}
                                 (get-in p [:parent :hole :place :reading])
                                 (:saved example/initial) p catalogue seat))

(def ^:private request (ask proposal "judge"))
(def ^:private report
  {:text-sha256 "hash" :assembly :adequate :fails []
   :parts [{:id "A" :adequacy :adequate :can-be-done true}
           {:id "B" :adequacy :adequate :can-be-done true}]
   :receipt "/home/joe/storage/judge/review.md"})

(defn- job [answer]
  {:job-id "review-job" :agent-id "judge" :state "done"
   :result (str "My review.\n```edn\n" (pr-str answer) "\n```\nSee my note.")})

(defn- review [answer]
  (requests/reviewed-proposal request proposal (job answer) :medium))

(deftest question-shows-the-work-in-order
  (let [p (-> proposal
              (assoc-in [:parts 1 :needs] ["A"])
              (assoc-in [:parts 1 :resolver] {:kind :operator}))
        prompt (:prompt (ask p "judge"))]
    (doseq [text ["Mission a" "x, \"Both facts\"" "Read a" "SHA-256 of the bytes: hash"
                  "This one is initial. Its present statement: Show both facts"
                  "Assembly: Together the two facts exhaust Bool"
                  "The pattern this split was drafted from: split. Whether it fits is a separate question"
                  "If every part were done as stated, would the hole's present statement be met, in the way this text says?"
                  "Part A\nStatement: Show true\nFacts to deliver: true\nWho is to do it: agent"
                  "Part B\nStatement: Show false\nFacts to deliver: false\nWho is to do it: the operator\nNeeds: A"
                  "Is the statement adequate? Would work that does what this statement says realise the benefit this hole stands for (for a part of a split: its share of the parent's statement), and could a seat other than the worker check that it had been done?"
                  "Can this part be done as it is stated, now, with what exists? Look before you answer. If it needs other parts, take those as done."
                  "A no is as good an answer as a yes." "/home/joe/storage/judge/"]]
      (is (str/includes? prompt text) text))
    (is (< (str/index-of prompt "Part A") (str/index-of prompt "Part B")
           (str/index-of prompt "Is the statement adequate?") (str/index-of prompt "Can this part")))
    (is (not (str/includes? prompt "author")))
    (is (not (str/includes? prompt "1/10")))
    (is (= p (unreviewed (:proposal (requests/reviewed-proposal (ask p "judge") p (job report) :low)))))))

(deftest no-question-for-an-unnamed-or-involved-judge-or-a-reviewed-plan
  (is (= {:refusal :same-seat} (ask proposal "author")))
  (doseq [name [nil "" "  "]]
    (is (= {:refusal :unnamed-seat} (ask proposal name)))
    (is (= {:refusal :unnamed-seat} (ask (assoc proposal :proposer name) "judge"))))
  (doseq [path [[:review] [:parts 0 :vote] [:parts 1 :feasibility]]]
    (is (= {:refusal :already-reviewed} (ask (assoc-in proposal path (get-in example/plan path)) "judge"))))
  ;; Valid belongs to the checker, even for an impossible share.
  (is (= :split-review (:kind (ask (assoc-in proposal [:parts 0 :share] -1) "judge")))))

(deftest plan-passes-with-the-jobs-judge-and-the-supplied-cost
  (doseq [cost [:low :medium :high]]
    (let [reply (job report)
          result (requests/reviewed-proposal request proposal reply cost)
          plan (:proposal result)
          observations (into [(get-in plan [:review :evidence])]
                             (mapcat #(vector (get-in % [:vote :evidence]) (:feasibility %)) (:parts plan)))]
      (is (= {:request request :agent-id "judge" :job-id "review-job" :reply (:result reply)}
             (:exchange result)))
      (is (= proposal (unreviewed plan)))
      (is (= (select-keys (:review example/plan) [:proposal :verdict :pattern])
             (select-keys (:review plan) [:proposal :verdict :pattern])))
      (is (= (mapv #(select-keys (:vote %) [:proposal :verdict :pattern]) (:parts example/plan))
             (mapv #(select-keys (:vote %) [:proposal :verdict :pattern]) (:parts plan))))
      (is (= ["initial" "A" "A" "B" "B"] (mapv :hole-id observations)))
      (doseq [o observations]
        (is (= {:author "author" :judge "judge" :artifact-revision "hash"
                :cost cost :value :passing-witness
                :instrument (get-in example/plan [:review :evidence :instrument])
                :evidence [:external-judgment (:receipt report)]}
               (dissoc o :hole-id))))
      (is (split/approved? plan))
      (is (split/accepts? example/initial plan))
      (is (= 1/4 (split/after plan)))))
  (is (= :invalid-cost (:refusal (requests/reviewed-proposal request proposal (job report) :other))))
  (let [p (assoc proposal :fit nil)]
    (is (nil? (get-in (requests/reviewed-proposal (ask p "judge") p (job report) :low)
                      [:proposal :review :pattern])))
    (is (not (str/includes? (:prompt (ask p "judge")) "drafted from")))))

(deftest an-unmeasured-review-omits-all-five-levels
  ;; LifecycleFillCostLabel.approval and acceptance at 3335d493f1.
  ;; The same proposed division as Example.plan, with a supplied job.
  (let [result (requests/reviewed-proposal request proposal (job report) nil)
        plan (:proposal result)
        readings (into [(get-in plan [:review :evidence])]
                       (mapcat #(vector (get-in % [:vote :evidence]) (:feasibility %)) (:parts plan)))]
    (is (nil? (:refusal result)))
    (is (= proposal (unreviewed plan)))
    (is (= 5 (count readings)))
    (is (every? split/reading? readings))
    (is (not-any? #(contains? % :cost) readings))
    (is (= :unlevelled (split/review-level-form plan)))
    (is (split/approved? plan))
    (is (split/accepts? example/initial plan))
    (is (= 1/4 (split/after plan)))))

(deftest review-fields-do-not-depend-on-map-order
  (doseq [[a b reason] [[(assoc report :a 1 :b 2) (assoc report :b 2 :a 1) :unknown-key]
                        [(dissoc report :assembly :parts) (dissoc report :parts :assembly) :missing-key]]]
    (let [read-bad (fn [answer] (dissoc (requests/reviewed-proposal request proposal (job answer) nil) :exchange :report))]
      (is (= reason (:refusal (read-bad a))))
      (is (= (read-bad a) (read-bad b)))
      (is (= 2 (count (:keys (read-bad a))))))))

(deftest two-parts-with-one-id-are-stopped-by-the-split-checker
  (let [p (assoc-in proposal [:parts 1 :id] "A")
        plan (:proposal (requests/reviewed-proposal
                         (ask p "judge") p (job (assoc-in report [:parts 1 :id] "A")) :low))]
    (is (some? plan))
    (is (false? (split/accepts? example/initial plan)))))

(deftest mixed-plan-and-votes-only
  (let [plan (:proposal (review (assoc-in report [:parts 1 :can-be-done] false)))
        votes-only (update plan :parts #(mapv (fn [part] (assoc part :feasibility nil)) %))]
    (is (= [:passing-witness :recorded-mismatch] (mapv #(get-in % [:feasibility :value]) (:parts plan))))
    (is (= [:adequate :adequate] (mapv #(get-in % [:vote :verdict]) (:parts plan))))
    (is (= #{:feasibility} (:failed (split/eligibility example/initial plan))))
    (is (= {1 {:id "B" :failed #{:value}}} (:feasibility (split/eligibility example/initial plan))))
    (is (= 1/164 (split/after plan)))
    (is (false? (split/accepts? example/initial plan)))
    (is (= 1/100 (split/after votes-only)))
    (is (false? (split/accepts? example/initial votes-only)))))

(deftest inadequate-assembly-and-part-stay-separate
  (doseq [[path failure details] [[[:assembly] :review #{:verdict}]
                                  [[:parts 0 :adequacy] :votes {0 {:id "A" :failed #{:verdict}}}]]]
    (let [plan (:proposal (review (assoc-in report path :inadequate)))
          checks (split/eligibility example/initial plan)]
      (is (= #{failure} (:failed checks)))
      (is (= details (get checks failure)))
      (is (= {} (:feasibility checks)))
      (is (= 1/4 (split/after plan)))
      (is (false? (split/accepts? example/initial plan))))))

(deftest parts-must-match-exactly
  (let [[a b] (:parts report)]
    (doseq [parts [[b a] [a] [a a] [a b b] [(assoc a :id "other") b] (list a b)]]
      (let [result (review (assoc report :parts parts))]
        (is (= :wrong-parts (:refusal result)))
        (is (not (contains? result :proposal)))))))

(deftest reply-requires-the-asked-fields-and-the-right-job
  (doseq [[answer reason] [[(assoc report :assembly :yes) :invalid-assembly]
                           [(assoc-in report [:parts 0 :adequacy] :yes) :invalid-adequacy]
                           [(assoc-in report [:parts 0 :can-be-done] "true") :invalid-can-be-done]
                           [(update-in report [:parts 0] dissoc :can-be-done) :missing-key]
                           [(assoc-in report [:parts 0 :extra] 1) :unknown-key]
                           [(assoc-in report [:parts 0] nil) :invalid-part]
                           [(assoc report :judge "other") :unknown-key]
                           [(dissoc report :receipt) :missing-key]
                           [(assoc report :receipt "  ") :blank-receipt]
                           [(assoc report :text-sha256 "other") :text-hash]]]
    (is (= reason (:refusal (review answer)))))
  (doseq [[reply reason] [[(assoc (job report) :agent-id "author") :same-seat]
                          [(assoc (job report) :agent-id "other") :wrong-seat]
                          [(assoc (job report) :state "running") :job-not-done]
                          [(assoc (job report) :result "No block") :no-block]
                          [(assoc (job report) :result "```edn\n{\n```") :unreadable]
                          [(update (job report) :result str "\n```edn\n{}\n```") :multiple-blocks]]]
    (is (= reason (:refusal (requests/reviewed-proposal request proposal reply :low)))))
  (doseq [changed [(assoc proposal :assembly "Other")
                   (assoc-in proposal [:parts 0 :share] 1/3)
                   (assoc-in proposal [:parts 1 :statement] "Other")]]
    (is (= :wrong-request (:refusal (requests/reviewed-proposal request changed (job report) :low))))))

(def ^:private reading-proposal
  (assoc proposal :blueprints ["blueprints/a" "blueprints/m" "blueprints/z"]))

(def ^:private with-reading (ask reading-proposal "judge"))

(def ^:private failures
  [{:pattern "blueprints/z" :words "  The example misses a step.\n  The step needs its own statement. "}
   {:pattern "blueprints/a" :words "\nThe parts overlap.  \n"}])

(deftest reading-is-complete-and-ordered-by-id
  (let [prompt (:prompt with-reading)
        section (str "Read these patterns about splitting before you answer. "
                     "Say in words which of them this split fails, if any. "
                     "This does not decide your other answers.\n"
                     "Pattern library: " library/default-library-root "\n"
                     "Each pattern and its file in that directory:\n"
                     "blueprints/a — z.flexiarg\nblueprints/m — nested/m.flexiarg\n"
                     "blueprints/z — a.flexiarg\n\n")]
    (is (= [{:id "blueprints/a" :hash "ha" :path "z.flexiarg"}
            {:id "blueprints/m" :hash "hm" :path "nested/m.flexiarg"}
            {:id "blueprints/z" :hash "hz" :path "a.flexiarg"}]
           (:blueprints with-reading)))
    (is (str/includes? prompt section))
    (is (< (str/index-of prompt "Part B") (str/index-of prompt "Read these patterns")
           (str/index-of prompt "For each part, answer both questions")))
    (is (not (str/includes? prompt "other.flexiarg")))
    (is (not (str/includes? prompt "extra.flexiarg")))
    (is (not (str/includes? (:prompt request) "Read these patterns")))
    (doseq [q [request with-reading]]
      (is (str/includes? (:prompt q) ":fails a vector of {:pattern id :words reason}"))
      (is (str/includes? (:prompt q) "Give [] if none.")))))

(deftest blueprint-comments-leave-the-plan-and-approval-alone
  (let [ordinary (review report)
        plain (:proposal (requests/reviewed-proposal with-reading reading-proposal (job report) :medium))
        reply (job (assoc report :fails failures))
        result (requests/reviewed-proposal with-reading reading-proposal reply :medium)
        reviewed (:proposal result)]
    (is (= {:given [] :fails []} (:blueprints ordinary)))
    (is (= {:given [{:id "blueprints/a" :hash "ha"}
                    {:id "blueprints/m" :hash "hm"}
                    {:id "blueprints/z" :hash "hz"}]
            :fails failures}
           (:blueprints result)))
    (is (= (:result reply) (get-in result [:exchange :reply])))
    (is (= "" (:failures plain)))
    (is (= (str "blueprints/z:   The example misses a step.\n  The step needs its own statement. \n"
                "blueprints/a: \nThe parts overlap.  \n")
           (:failures reviewed)))
    (is (= plain (assoc reviewed :failures "")))
    (is (= reading-proposal (unreviewed (assoc reviewed :failures ""))))
    (is (= (split/eligibility example/initial plain)
           (split/eligibility example/initial reviewed)))
    (is (split/accepts? example/initial (:proposal result)))
    (is (= 1/4 (split/after (:proposal result))))))

(deftest bad-blueprint-answers-keep-the-exchange
  (doseq [[q answer error] [[with-reading (assoc-in report [:fails] [{:pattern "blueprints/x" :words "No."}])
                             {:refusal :unknown-pattern :pattern-id "blueprints/x"}]
                            [request (assoc report :fails failures)
                             {:refusal :unknown-pattern :pattern-id "blueprints/z"}]
                            [with-reading (assoc report :fails [(assoc (first failures) :words " \n ")])
                             {:refusal :blank-words}]
                            [with-reading (dissoc report :fails) {:refusal :missing-key :keys #{:fails}}]
                            [request (dissoc report :fails) {:refusal :missing-key :keys #{:fails}}]
                            [with-reading (assoc report :fails "none") {:refusal :invalid-fails}]
                            [with-reading (assoc report :fails [(dissoc (first failures) :words)])
                             {:refusal :missing-key :keys #{:words}}]
                            [with-reading (assoc report :fails [(assoc (first failures) :extra true)])
                             {:refusal :unknown-key :keys #{:extra}}]
                            [with-reading (assoc report :fails ["bad"]) {:refusal :invalid-failure}]]]
    (let [reply (job answer)
          result (requests/reviewed-proposal q (:proposal q) reply :medium)]
      (is (= error (dissoc result :exchange :report)))
      (when (= #{:fails} (:keys error))
        (is (= answer (:report result))))
      (is (= {:request q :reply (:result reply) :agent-id "judge" :job-id "review-job"}
             (:exchange result))))))

;; The Lean examples use "hash" as a placeholder. Pin their actual text
;; in both the saved row and the fitted pattern for the byte check.
(def ^:private draft-hash (host/sha256 (.getBytes ^String (:text example/plan) "UTF-8")))
(def ^:private draft-reading {:source {:path "a" :sha256 draft-hash}
                              :content-sha256 draft-hash :receipt "receipt"})
(def ^:private draft-library
  (update catalogue :patterns conj
          {:id "split" :hash "split-v1" :path "split.flexiarg"
           :if "There are two facts." :however "Both are needed."
           :because "Each needs its own check." :then "Show both facts."}))

(defn- pinned-ledger [ledger]
  (update-in ledger [:saved :mission :rows]
             #(mapv (fn [r] (assoc-in r [:hole :place :reading] draft-reading)) %)))

(defn- pinned-fit [p]
  (assoc-in (:fit p) [0 :reading] draft-reading))

(defn- ask-draft [ledger id fit]
  (requests/split-draft-request "a" [:single "x"] {"x" "Both facts"} "Both" ledger id fit draft-library))

(def ^:private first-ledger (pinned-ledger example/initial))
(def ^:private first-fit (pinned-fit example/plan))
(def ^:private draft-request (ask-draft first-ledger "initial" first-fit))
(def ^:private draft-report
  {:text-sha256 draft-hash :name "Two facts" :assembly example/assembly
   :parts [{:id "A" :statement "Show true" :delivers [2] :who :seat :needs []}
           {:id "B" :statement "Show false" :delivers [1] :who :seat :needs []}]})

(defn- draft-job [answer]
  (assoc (job answer) :job-id "draft-job" :agent-id "author"))

(defn- draft [q answer]
  (requests/drafted-proposal q (draft-job answer)))

(defn- approved-draft [p]
  (let [answer (assoc report :text-sha256 draft-hash
                      :parts (mapv #(assoc %1 :id (:id %2)) (:parts report) (:parts p)))]
    (:proposal (requests/reviewed-proposal (ask p "judge") p (job answer) :low))))

(deftest drafting-example-plan-before-and-after-review
  (let [result (draft draft-request draft-report)
        p (:proposal result)
        expected (-> proposal
                     (assoc :parent (get-in first-ledger [:saved :mission :rows 0]) :fit first-fit
                            :name "Two facts" :blueprints ["blueprints/a" "blueprints/m" "blueprints/z"]))
        checks (split/eligibility first-ledger p)
        reviewed (approved-draft p)]
    (is (= "author" (:to draft-request)))
    (is (= [false true] (:facts draft-request)))
    (is (= expected p))
    (is (= [1/10 1/10] (mapv :share (:parts p))))
    (is (= [#{true} #{false}] (mapv :goal (:parts p))))
    (is (= {:request draft-request :agent-id "author" :job-id "draft-job"
            :reply (:result (draft-job draft-report))} (:exchange result)))
    (is (= #{:review :votes :feasibility} (:failed checks)))
    (is (= #{:missing} (:review checks)))
    (is (= #{} (:failed (split/eligibility first-ledger reviewed))))
    (is (split/accepts? first-ledger reviewed))
    (is (= 1/4 (split/after reviewed)))))

(deftest nested-draft-reserves-the-first-splits-names
  ;; LifecycleNestedSplit.Nested.one and two, with the same byte pin.
  (let [start (pinned-ledger example/nested-start)
        outer (assoc example/outer-plan :parent (get-in start [:saved :mission :rows 0])
                     :fit (pinned-fit example/outer-plan))
        one (split/split-row start outer)
        q (ask-draft one "A" (pinned-fit example/inner-plan))
        answer (assoc draft-report :assembly "Combine the facts"
                      :parts [{:id "X" :statement "X" :delivers [1] :who :seat :needs []}
                              {:id "Y" :statement "Y" :delivers [2] :who :seat :needs []}])
        p (:proposal (draft q answer))
        reused (:proposal (draft q (assoc-in answer [:parts 0 :id] "B")))]
    (is (= [true] (mapv :accepted (get-in one [:saved :splits]))))
    (is (= ["A" "B" "initial"] (:used q)))
    (is (str/includes? (:prompt q) "Names already taken: A, B, initial."))
    (is (= [0 1] (:facts q)))
    (is (= [3/4 2/3] (mapv :share (:parts p))))
    (is (= [#{0} #{1}] (mapv :goal (:parts p))))
    (is (= #{:review :votes :feasibility} (:failed (split/eligibility one p))))
    (is (split/accepts? one (approved-draft p)))
    (is (= "B" (get-in reused [:parts 0 :id])))
    (is (= {0 {:id "B" :failed #{:used}}} (:parts (split/eligibility one reused))))
    (is (false? (split/accepts? one (approved-draft reused))))))

(deftest shares-and-needs-stay-in-draft-order
  (let [ledger (assoc-in first-ledger [:saved :mission :rows 0 :belief] 1/2)
        q (ask-draft ledger "initial" first-fit)
        answer (assoc-in draft-report [:parts 1 :needs] ["A"])
        p (:proposal (draft q answer))
        later (:proposal (draft q (assoc-in draft-report [:parts 0 :needs] ["B"])))
        single (:proposal (draft q (update draft-report :parts pop)))]
    (is (= [3/4 2/3] (mapv :share (:parts p))))
    (is (= [[] ["A"]] (mapv :needs (:parts p))))
    (is (split/accepts? ledger (approved-draft p)))
    (is (= [["B"] []] (mapv :needs (:parts later))))
    (is (= #{:earlier} (:failed (split/eligibility ledger (approved-draft later)))))
    (is (= [1/2] (mapv :share (:parts single))))
    (is (contains? (:failed (split/eligibility ledger single)) :size))))

(deftest two-parts-of-one-name-reach-the-checker-and-are-refused
  ;; LifecycleSplit.Valid, 1a1bc4ca06: the part names differ. The reader
  ;; neither renames nor drops a part, and a passing review does not help.
  (let [p (:proposal (draft draft-request (assoc-in draft-report [:parts 1 :id] "A")))]
    (is (= ["A" "A"] (mapv :id (:parts p))))
    (is (seq (:failed (split/eligibility first-ledger p))))
    (is (false? (split/accepts? first-ledger (approved-draft p))))))

(deftest draft-question-shows-the-union-and-only-narrow-statements
  (let [crumb {:before {:id "initial"} :after {:id "initial"}
               :observation {:proposal "Only true." :verdict :inadequate :evidence {:hole-id "initial"}}}
        trail [[:typing crumb #{false} :inadequate #{false} #{true} ""]
               [:typing (assoc-in crumb [:observation :proposal] "By comparison.") #{} :adequate #{"a"} #{true} ""]
               [:typing (assoc-in crumb [:observation :proposal] "Both sources.") #{false} :inadequate #{"a" false} #{} ""]
               [:typing (assoc-in crumb [:observation :proposal] "No omissions.") #{} :inadequate #{} #{} ""]
               [:typing (assoc-in crumb [:before :id] "another") #{false} :inadequate #{} #{} ""]]
        ledger (-> first-ledger
                   (assoc-in [:saved :trail] trail)
                   (assoc-in [:saved :mission :want-of "initial"] #{"a" false}))
        q (ask-draft ledger "initial" first-fit)
        prompt (:prompt q)
        sections ["Its present statement: Show both facts" "It is the reason for dividing the hole." "Pattern split" "IF: There are two facts."
                  "HOWEVER: Both are needed." "BECAUSE: Each needs its own check." "THEN: Show both facts."
                  ": Both\n" "What this hole has to deliver:"
                  "1. the whole of this mission, as its file states it\n2. false\n3. true"
                  "Earlier statement, judged too narrow: Only true. It left out: false. It would give: true."
                  "Earlier statement, judged too narrow: By comparison. It left out: the whole of this mission, as its file states it. It would give: true."
                  "Earlier statement, judged too narrow: Both sources. It left out: the whole of this mission, as its file states it; false."
                  "Names already taken: initial, another."
                  "Read these patterns about splitting before you draft."
                  "blueprints/a — z.flexiarg" "blueprints/m — nested/m.flexiarg" "blueprints/z — a.flexiarg"
                  "Divide this hole into parts" ":text-sha256"
                  ":name a short name for this division, a nonblank string" ":no-split"]]
    (is (= ["a" false true] (:facts q)))
    (is (every? #(str/includes? prompt %) sections))
    (let [positions (map #(str/index-of prompt %) sections)]
      (is (and (every? some? positions) (apply < positions))))
    (doseq [hidden ["No omissions." "which of them this split fails" "1/100" "1/10" "other.flexiarg"]]
      (is (not (str/includes? prompt hidden))))
    (is (= #{:parent :fit :text :facts :used :blueprints :kind :to :mission-id :benefits
             :titles :reading :row-id :typing :prompt} (set (keys q))))))

(deftest draft-resolvers-follow-the-parent
  (let [operator (assoc-in first-ledger [:saved :mission :rows 0 :hole :resolver] {:kind :operator})
        q (ask-draft operator "initial" first-fit)
        answer (update draft-report :parts #(mapv (fn [p] (dissoc p :who)) %))
        p (:proposal (draft q answer))
        mixed (:proposal (draft draft-request (assoc-in draft-report [:parts 1 :who] :operator)))]
    (is (str/includes? (:prompt q) "Every part is the operator's."))
    (is (not (str/includes? (:prompt q) ":who")))
    (is (= [{:kind :operator} {:kind :operator}] (mapv :resolver (:parts p))))
    (is (= :unknown-key (:refusal (draft q draft-report))))
    (is (= [{:kind :agent :identity "agent"} {:kind :operator}] (mapv :resolver (:parts mixed))))))

(deftest draft-refusals-before-any-question
  (let [args ["a" [:single "x"] {} "Both" first-ledger "initial" first-fit draft-library]]
    (doseq [[bad reason] [[(assoc args 5 "absent") :unknown-row]
                          [(assoc-in args [4 :saved :mission :rows 0 :hole :typing] {:kind :untyped}) :missing-statement]
                          [(assoc args 6 nil) :no-fit]
                          [(assoc-in args [6 1] :does-not) :no-fit]
                          [(assoc-in args [6 0 :row-id] "other") :wrong-row]
                          [(assoc args 3 "Both.") :text-hash]
                          [(assoc-in args [6 0 :reading :content-sha256] "wrong") :text-hash]
                          [(assoc-in args [6 0 :pattern 0] "other") :unknown-pattern]
                          [(assoc-in args [6 0 :pattern 1] "old") :unknown-pattern]
                          [(assoc-in args [6 0 :fitter] " ") :unnamed-fitter]
                          [(assoc-in args [4 :saved :mission :rows 0 :belief] nil) :missing-belief]]]
      (let [result (apply requests/split-draft-request bad)]
        (is (= reason (:refusal result)))
        (is (nil? (:prompt result)))))))

(deftest a-single-fact-does-not-block-the-draft-question
  (let [ledger (assoc-in first-ledger [:saved :mission :want-of "initial"] #{true})
        fit (assoc-in first-fit [0 :square :then] #{true})
        question (ask-draft ledger "initial" fit)]
    (is (= [true] (:facts question)))
    (is (str/includes? (:prompt question) "Only the last part may deliver exactly what the whole hole delivers"))
    (is (str/includes? (:prompt question) "only if it needs an earlier part of this division"))))

(deftest draft-job-identity-and-no-split
  (let [answer {:text-sha256 draft-hash :no-split "  The checks must run together.\n"}
        result (draft draft-request answer)
        wrong (requests/drafted-proposal draft-request (assoc (draft-job draft-report) :agent-id "another"))]
    (is (= {:no-split (:no-split answer)
            :exchange {:request draft-request :job-id "draft-job" :agent-id "author"
                       :reply (:result (draft-job answer))}} result))
    (is (= :wrong-seat (:refusal wrong)))
    (is (= "another" (get-in wrong [:exchange :agent-id])))
    (is (nil? (:proposal wrong)))))

(deftest draft-proposer-comes-from-the-job
  ;; Isolate the source after the job reader's seat check. A real job
  ;; from the wrong seat is refused by draft-job-identity-and-no-split.
  (let [reply (assoc (draft-job draft-report) :agent-id "answering-seat")
        checked (seats/read-reply (assoc draft-request :to "answering-seat") reply)]
    (with-redefs [seats/read-reply (fn [_ _] checked)]
      (is (= "answering-seat" (get-in (requests/drafted-proposal draft-request reply)
                                     [:proposal :proposer]))))))

(deftest bad-drafts-keep-their-exchange
  (doseq [[bad reason] [[(dissoc draft-report :text-sha256) :missing-key]
                        [(assoc draft-report :text-sha256 "other") :text-hash]
                        [(dissoc draft-report :name) :missing-key]
                        [(assoc draft-report :name " ") :blank-name]
                        [(assoc draft-report :name nil) :blank-name]
                        [(dissoc draft-report :assembly) :missing-key]
                        [(assoc draft-report :assembly " ") :blank-assembly]
                        [(dissoc draft-report :parts) :missing-key]
                        [(assoc draft-report :parts "two") :invalid-parts]
                        [(assoc draft-report :no-split "No.") :unknown-key]
                        [{:text-sha256 draft-hash :no-split " "} :blank-no-split]
                        [(assoc-in draft-report [:parts 0] nil) :invalid-part]
                        [(assoc-in draft-report [:parts 0 :extra] 1) :unknown-key]
                        [(assoc-in draft-report [:parts 0 :id] "") :blank-id]
                        [(assoc-in draft-report [:parts 0 :statement] nil) :blank-statement]
                        [(assoc-in draft-report [:parts 0 :who] "seat") :invalid-who]
                        [(assoc-in draft-report [:parts 0 :needs] [:A]) :invalid-needs]
                        [(assoc-in draft-report [:parts 0 :needs] "A") :invalid-needs]]]
    (let [result (draft draft-request bad)]
      (is (= reason (:refusal result)))
      (is (= (:result (draft-job bad)) (get-in result [:exchange :reply])))
      (is (nil? (:proposal result)))))
  (doseq [key [:id :statement :who :delivers :needs]]
    (let [result (draft draft-request (update-in draft-report [:parts 1] dissoc key))]
      (is (= [:missing-key #{key}] ((juxt :refusal :keys) result)))))
  (doseq [bad [[] [0] [3] [1 "2"] [:new] [1 :new] [:new 1] [1/2] nil '(1)]]
    (is (= :invalid-delivers (:refusal (draft draft-request (assoc-in draft-report [:parts 0 :delivers] bad)))))))

(defn- cite [saved proposal patterns]
  (requests/split-review-request "a" [:single "x"] {"x" "Both facts"}
                                 (get-in proposal [:parent :hole :place :reading])
                                 saved proposal patterns "judge"))

(defn- cited-proposal [parent source span]
  (-> proposal
      (assoc :parent parent :text (:text fixture/view) :source {true source})
      (assoc-in [:fit 0 :cite true] span)))

(defn- listed-review [patterns]
  ;; Refusal.refusalOnList has the list at 0, the fit at 1 and the typing at 2.
  (let [saved (#'example/refuse-one example/listed-start)
        row (get-in saved [:mission :rows 0])
        parent (split/from-list row example/conditions)
        p (-> (cited-proposal parent [:words 2] {:start-byte 15 :end-byte 21})
              (assoc :name "two facts" :blueprints (mapv :id patterns))
              (assoc-in [:parts 0 :share] 3/4)
              (assoc-in [:parts 1 :share] 2/3))]
    (cite saved p {:patterns patterns})))

(deftest the-judges-words-are-not-mission-bytes
  ;; Refusal.proposal, onWords and onMission. Without a leading list the
  ;; typing is at 1. The listed version has the same words at 2.
  (let [saved (#'example/refuse-one (assoc example/listed-start :trail []))
        parent (get-in saved [:mission :rows 0])
        p (cited-proposal parent [:words 1] {:start-byte 15 :end-byte 21})
        direct (cite saved p catalogue)
        listed (listed-review [])]
    (doseq [q [direct listed]]
      (let [prompt (or (:prompt q) "")]
        (is (str/includes? prompt "true — in the judge's words about an earlier statement:\nsecond\n"))
        (is (< (or (str/index-of prompt "second") 0) (or (str/index-of prompt "Part A") 0)))
        (is (not (contains? q :saved)))))
    (is (= {:refusal :citation :fact true}
           (cite saved (assoc-in p [:source true] [:mission]) catalogue)))
    (is (= {:refusal :source-text :fact true}
           (cite saved (assoc-in p [:source true] [:words 0]) catalogue)))))

(deftest each-passage-is-cut-from-its-own-utf8-bytes
  (let [saved (#'example/refuse-one example/listed-start)
        parent (get-in saved [:mission :rows 0])
        tick {:words "éDone." :place [15 22] :ticked true :fact :done}
        saved (-> saved
                  (assoc-in [:trail 2 1 :observation :proposal] "éPart.")
                  (assoc-in [:trail 2 6] "éWord.")
                  (assoc-in [:trail 0 1 :conditions 0 :words] "éOpen.")
                  (update-in [:trail 0 1 :conditions] conj tick)
                  (update :trail conj [:not-done {:row "initial" :text-hash "hash" :reason "éLate."}]))
        span {:start-byte 2 :end-byte 6}]
    (doseq [[source label passage] [[[:statement 2] "in an earlier statement of this hole" "Part"]
                                    [[:words 2] "in the judge's words about an earlier statement" "Word"]
                                    [[:condition 0 0] "in the list of conditions" "Open"]
                                    [[:condition 0 2] "in the list of conditions" "Done"]
                                    [[:reason 3] "in a worker's reason for not doing it" "Late"]]]
      (let [p (cited-proposal parent source span)
            q (cite saved p catalogue)]
        (is (str/includes? (or (:prompt q) "") (str "true — " label ":\n" passage "\n")))
        (is (= {:refusal :citation :fact true}
               (cite saved (assoc-in p [:fit 0 :cite true :start-byte] 1) catalogue)))
        (is (= {:refusal :citation :fact true}
               (cite saved (assoc-in p [:fit 0 :cite true :end-byte] 80) catalogue)))))
    (is (str/includes? (:prompt request) "true — in the mission:\nBoth\n"))))

(deftest review-reading-is-the-drafts-own-list
  (let [p (assoc proposal :blueprints ["blueprints/z" "blueprints/a"])
        q (ask p "judge")]
    (is (= ["blueprints/z" "blueprints/a"] (mapv :id (:blueprints q))))
    (is (not (str/includes? (:prompt q) "blueprints/m")))
    (is (< (str/index-of (:prompt q) "blueprints/z") (str/index-of (:prompt q) "blueprints/a")))
    (is (= {:refusal :missing-blueprint :pattern-id "blueprints/gone"}
           (ask (update p :blueprints conj "blueprints/gone") "judge")))))

(deftest only-citations-get-sources
  (let [fit (-> first-fit
                (assoc-in [0 :square :if] #{"x"})
                (assoc-in [0 :square :because] #{"x" "y"})
                (assoc-in [0 :cite "x"] {:start-byte 0 :end-byte 1})
                (assoc-in [0 :cite "y"] {:start-byte 1 :end-byte 4}))
        q (ask-draft first-ledger "initial" fit)
        p (:proposal (draft q draft-report))]
    (is (= {true [:mission] "x" [:mission] "y" [:mission]} (:source p)))
    (is (= "Two facts" (:name p)))
    (is (= "" (:failures p)))
    (is (= (mapv :id (:blueprints q)) (:blueprints p)))))

;; Refusal.refusalOnList, with its placeholder "hash" replaced by the hash
;; of the example's actual bytes. Keep the original refusal and its words.
(def ^:private list-text (:text fixture/view))
(def ^:private list-hash (host/sha256 (.getBytes ^String list-text "UTF-8")))
(def ^:private list-view (-> fixture/view
                             (assoc :text-hash list-hash)
                             (update :library conj {:key ["split" "split-v1"] :writer nil
                                                    :parts (select-keys (first (:patterns draft-library))
                                                                        [:if :however :because :then])})))

(defn- list-ledger []
  (let [saved (#'example/refuse-one example/listed-start)]
    {:saved (-> saved
                (assoc-in [:mission :rows 0 :hole :place :reading :content-sha256] list-hash)
                (assoc-in [:mission :rows 0 :hole :place :reading :source :sha256] list-hash)
                (assoc-in [:trail 0 1 :text-hash] list-hash)
                (assoc-in [:trail 2 1 :observation :evidence :artifact-revision] list-hash))}))

(defn- ask-first [ledger]
  (requests/first-split-request "a" [:single "x"] {"x" "Both facts"} list-text
                                 ledger "initial" list-view draft-library "author"))

(def ^:private first-answer
  (assoc draft-report :text-sha256 list-hash :name "two facts" :pattern-id "split"
         :square {:if #{true} :however #{true} :because #{true}}
         :cite {true {:text 5 :words "second"}}))

(defn- read-first [q answer]
  (requests/read-first-split q (draft-job answer)))

(def ^:private first-judgment
  {:text-sha256 list-hash :verdict :fits
   :joint {:tension true :ground true :result true}
   :words "The second fact is missing from the first statement.\nThe pattern accounts for it."
   :receipt "fit-note.md"})

(defn- judge-first [drafted saved]
  (requests/first-fit-judge-request drafted saved draft-library "judge"))

(defn- first-vote [question answer]
  (seats/read-fit-judgment question (job answer)))

(deftest the-list-and-the-refusal-supply-the-first-draft
  (let [ledger (list-ledger)
        saved (:saved ledger)
        row (get-in saved [:mission :rows 0])
        q (ask-first ledger)
        {:keys [draft exchange] :as drafted} (read-first q first-answer)
        fit (:fit draft)
        question (judge-first drafted saved)
        judgment (first-vote question first-judgment)
        result (requests/judged-draft drafted judgment)
        judged (:proposal result)
        checks (split/eligibility ledger judged)]
    (is (split/can-ask? list-view saved row))
    (is (= [false true] (:facts q)))
    (is (= [{:source [:mission] :text list-text}
            {:source [:condition 0 0] :text "Name"}
            {:source [:condition 0 1] :text "required."}
            {:source [:statement 2] :text "One fact"}
            {:source [:words 2] :text "This omits the second fact."}]
           (:texts q)))
    (is (= (split/from-list row (split/parent-statement saved row)) (:parent draft)))
    (is (= {:pattern ["split" "split-v1"] :reading (:reading q) :row-id "initial"
            :fitter "author" :square (assoc (:square first-answer) :then #{true false})
            :cite {true {:start-byte 15 :end-byte 21}}} fit))
    (is (= {true [:words 2]} (:source draft)))
    (is (= "author" (:agent-id exchange) (:proposer draft) (:fitter fit)))
    (is (= ["blueprints/a" "blueprints/m" "blueprints/z"] (:blueprints draft)))
    (is (= [3/4 2/3] (mapv :share (:parts draft))))
    (is (= "two facts" (:name draft)))
    (is (= "" (:failures draft)))
    (is (nil? (:review draft)))
    (is (false? (split/proposal? draft)))
    (is (split/proposal? judged))
    (is (= [:fits "judge" (:joint first-judgment)]
           [(second (:fit judged)) (get-in judged [:fit 0 :judge]) (get-in judged [:fit 0 :joint])]))
    (is (= draft (assoc judged :fit (dissoc (first (:fit judged)) :judge :joint))))
    (is (= {:draft (update exchange :request dissoc :patterns) :judge (:exchange judgment)}
           (:record result)))
    (is (str/includes? (get-in result [:record :judge :reply]) (pr-str (:words first-judgment))))
    (is (not (str/includes? (pr-str judged) "The pattern accounts for it.")))
    (is (not (contains? (get-in result [:record :draft :request]) :patterns)))
    (is (= #{} (:fitted checks)))
    (is (= #{:review :votes :feasibility} (:failed checks)))
    (is (not (str/includes? (:prompt q) "Text 1: the mission file named above. Read it there.\nName required.")))
    (doseq [line ["Text 2: item 1 of the list of conditions\nName\nEnd of text 2."
                  "Text 3: item 2 of the list of conditions\nrequired.\nEnd of text 3."
                  "Text 4: an earlier statement of this hole, judged too narrow\nOne fact\nEnd of text 4."
                  "Text 5: the judge's words about it\nThis omits the second fact.\nEnd of text 5."
                  "Here THEN stands for everything in the numbered list."
                  ":assembly why the parts together meet the whole list of conditions, in words"
                  "One other seat will judge whether the pattern fits on these passages."
                  "A different seat will judge whether the parts together meet the whole list of conditions"]]
      (is (str/includes? (:prompt q) line) line))))

(deftest only-an-askable-row-can-be-divided
  (let [ledger (list-ledger)
        args ["a" [:single "x"] {} list-text ledger "initial" list-view draft-library "author"]]
    (doseq [[bad refusal] [[(assoc args 5 "gone") :unknown-row]
                          [(assoc args 8 " ") :unnamed-seat]
                          [(assoc args 3 "Old text.") :text-hash]
                          [(assoc-in args [6 :text-hash] "old") :text-hash]
                          [(assoc-in args [4 :saved :mission :rows 0 :hole :place :reading :content-sha256] "old")
                           :text-hash]
                          [(assoc-in args [4 :saved :mission :want-of "initial"] #{true}) :cannot-ask]
                          [(update-in args [4 :saved :trail] #(vec (rest %))) :cannot-ask]
                          [(assoc-in args [4 :saved :mission :rows 0 :hole :typing] {:kind :typed :statement "Both"})
                           :cannot-ask]
                          [(assoc-in args [4 :saved :mission :want-of "initial"] #{true "other"}) :cannot-ask]
                          [(assoc-in args [4 :saved :trail 0 1 :text-hash] "old") :cannot-ask]]]
      (let [result (apply requests/first-split-request bad)]
        (is (= refusal (:refusal result)))
        (is (nil? (:prompt result)))))))

(deftest passages-are-unique-and-measured-in-utf8
  (let [ledger (-> (list-ledger)
                   (assoc-in [:saved :trail 2 6] "é雪 second")
                   (update-in [:saved :trail] conj
                              [:not-done {:row "initial" :text-hash list-hash :reason "ééé"}]
                              [:not-done {:row "initial" :text-hash "old" :reason "Old reason."}]))
        q (ask-first ledger)
        result (read-first q first-answer)]
    (is (= {:start-byte 6 :end-byte 12} (get-in result [:draft :fit :cite true])))
    (is (= {true [:words 2]} (get-in result [:draft :source])))
    (is (= {:source [:reason 3] :text "ééé"} (peek (:texts q))))
    (is (str/includes? (:prompt q) "Text 6: a worker's reason for not doing it\nééé\nEnd of text 6."))
    (is (not (str/includes? (:prompt q) "Old reason.")))
    (doseq [[passage why] [[{:text 5 :words "Name"} :words-not-found]
                           [{:text 6 :words "éé"} :words-repeated]
                           [{:text 0 :words "Name"} :invalid-text]
                           [{:text 5 :words " "} :blank-words]]]
      (let [answer (assoc-in first-answer [:cite true] passage)
            result (read-first q answer)]
        (is (= [why true] ((juxt :refusal :fact) result)))
        (is (nil? (:draft result)))
        (is (= (:result (draft-job answer)) (get-in result [:exchange :reply])))))))

(deftest the-reader-keeps-the-list-even-when-the-parts-miss-a-fact
  (let [q (ask-first (list-ledger))
        answer (-> first-answer
                   (assoc-in [:parts 1 :delivers] [2])
                   (assoc-in [:square :if] #{"A name"})
                   (assoc-in [:cite "A name"] {:text 1 :words "Name"}))
        draft (:draft (read-first q answer))]
    (is (= #{true false} (get-in draft [:fit :square :then])))
    (is (= {true [:words 2] "A name" [:mission]} (:source draft)))
    (is (= [#{true} #{true}] (mapv :goal (:parts draft))))
    (is (not (contains? (:fit draft) :judge)))
    (is (not (contains? (:fit draft) :joint)))
    (is (not (contains? (:fit draft) :verdict)))))

(deftest first-draft-refusals-retain-the-reply
  (let [q (ask-first (list-ledger))]
    (doseq [[answer reason] [[(assoc first-answer :name " ") :blank-name]
                             [(assoc first-answer :pattern-id "gone") :unknown-pattern]
                             [(assoc-in first-answer [:square :however] #{}) :empty-however]
                             [(assoc-in first-answer [:square :then] #{true}) :unknown-key]
                             [(assoc-in first-answer [:cite false] {:text 2 :words "Name"}) :extra-citation]
                             [(assoc first-answer :cite {}) :missing-citation]
                             [(assoc-in first-answer [:parts 0 :delivers] [3]) :invalid-delivers]
                             [(assoc first-answer :text-sha256 "old") :text-hash]]]
      (let [result (read-first q answer)]
        (is (= reason (:refusal result)))
        (is (nil? (:draft result)))
        (is (= (:result (draft-job answer)) (get-in result [:exchange :reply])))))
    (let [declined {:text-sha256 list-hash :no-split "The work must be checked together."}]
      (is (= [:no-answer {:who "author" :words (:no-split declined)}]
             (:answer (read-first q declined))))
      (is (= :blank-no-split (:refusal (read-first q (assoc declined :no-split " ")))))
      (is (= :wrong-seat (:refusal (requests/read-first-split q (job declined))))))
    (is (= :wrong-seat (:refusal (requests/read-first-split q (job first-answer)))))))

(deftest the-fit-judge-sees-the-passages-and-the-list
  (doseq [words ["This omits the second fact." "雪é second"]]
    (let [ledger (assoc-in (list-ledger) [:saved :trail 2 6] words)
          drafted (read-first (ask-first ledger) first-answer)
          q (judge-first drafted (:saved ledger))
          prompt (:prompt q)]
      (is (str/starts-with? prompt (seats/context (get-in drafted [:exchange :request]))))
      (doseq [line ["Pattern split" "IF: There are two facts." "HOWEVER: Both are needed."
                    "BECAUSE: Each needs its own check." "THEN: Show both facts."
                    "IF: #{true}\nHOWEVER: #{true}\nBECAUSE: #{true}"
                    "true — in the judge's words about an earlier statement:\nsecond"
                    "1. false\n2. true" "THEN is taken here to give the whole numbered list."
                    "A no is as good an answer as a yes." "Another question will judge the division into parts."
                    "Do the cited passages say these facts" "it is kept with your answer as you write it"
                    ":receipt the path of your note, a string"]]
        (is (str/includes? prompt line) line))
      (doseq [hidden ["Show true" "Show false" "Together the two facts exhaust Bool"
                      "Its present statement:" "Name required." "in the mission:"
                      "it is saved with the mission"]]
        (is (not (str/includes? prompt hidden)) hidden))
      (is (not (contains? q :patterns)))
      (is (not (contains? q :catalogue))))))

(deftest what-the-fit-judge-said-goes-to-the-checker
  (let [ledger (list-ledger)
        drafted (read-first (ask-first ledger) first-answer)
        q (judge-first drafted (:saved ledger))]
    (doseq [[answer clause] [[(assoc first-judgment :verdict :does-not) :fits]
                             [(assoc first-judgment :verdict :could-not-say) :fits]
                             [(assoc-in first-judgment [:joint :tension] false) :tension]
                             [(assoc-in first-judgment [:joint :ground] false) :ground]
                             [(assoc-in first-judgment [:joint :result] false) :result]]]
      (let [result (requests/judged-draft drafted (first-vote q answer))
            p (:proposal result)
            checks (split/eligibility ledger p)]
        (is (= (:verdict answer) (second (:fit p))))
        (is (= (:joint answer) (get-in p [:fit 0 :joint])))
        (is (= #{clause} (:fitted checks)))
        (is (= #{:fitted :review :votes :feasibility} (:failed checks)))
        (is (= "" (:failures p)))))))

(deftest an-untyped-hole-through-both-judgments
  (let [ledger (list-ledger)
        saved (:saved ledger)
        drafted (read-first (ask-first ledger) first-answer)
        fit-question (judge-first drafted saved)
        judgment (first-vote fit-question first-judgment)
        p (:proposal (requests/judged-draft drafted judgment))
        review-question (requests/split-review-request "a" [:single "x"] {"x" "Both facts"}
                                                      (:reading fit-question) saved p draft-library "reviewer")
        reply (assoc (job (assoc report :text-sha256 list-hash)) :agent-id "reviewer")
        reviewed (:proposal (requests/reviewed-proposal review-question p reply :medium))]
    (is (str/includes? (:prompt review-question) "in the judge's words about an earlier statement:\nsecond"))
    (is (= p (unreviewed reviewed)))
    (is (= #{} (:failed (split/eligibility ledger reviewed))))
    (is (split/accepts? ledger reviewed))))

(deftest a-fit-question-needs-an-independent-judge-and-readable-sources
  (let [ledger (list-ledger)
        saved (:saved ledger)
        request (ask-first ledger)
        drafted (read-first request first-answer)
        declined (read-first request {:text-sha256 list-hash :no-split "No division."})
        refused (read-first request (assoc first-answer :name " "))]
    (doseq [[draft patterns seat error]
            [[declined draft-library "judge" {:refusal :no-draft}]
             [refused draft-library "judge" {:refusal :no-draft}]
             [drafted draft-library " " {:refusal :unnamed-seat}]
             [drafted draft-library "author" {:refusal :same-seat}]
             [drafted catalogue "judge" {:refusal :unknown-pattern}]
             [drafted (assoc-in draft-library [:patterns 5 :hash] "old") "judge" {:refusal :unknown-pattern}]
             [(assoc-in drafted [:draft :source true] [:words 0]) draft-library "judge"
              {:refusal :source-text :fact true}]
             [(assoc-in drafted [:draft :fit :cite true :end-byte] 500) draft-library "judge"
              {:refusal :citation :fact true}]]]
      (is (= error (requests/first-fit-judge-request draft saved patterns seat))))))

(deftest a-judgment-belongs-to-one-draft-and-keeps-its-exchanges
  (let [ledger (list-ledger)
        request (ask-first ledger)
        drafted (read-first request first-answer)
        q (judge-first drafted (:saved ledger))
        judgment (first-vote q first-judgment)
        other (read-first request (assoc first-answer :name "Another division"))
        refused (first-vote q (assoc first-judgment :words " "))
        declined (read-first request {:text-sha256 list-hash :no-split "No division."})]
    (doseq [[draft vote reason] [[other judgment :wrong-request]
                                 [(assoc-in drafted [:exchange :job-id] "other-job") judgment :wrong-request]
                                 [drafted (assoc-in judgment [:exchange :agent-id] "author") :same-seat]
                                 [drafted refused :blank-words]
                                 [drafted nil :no-judgment]
                                 [declined nil :no-draft]]]
      (let [result (requests/judged-draft draft vote)]
        (is (= reason (:refusal result)))
        (is (nil? (:proposal result)))
        (is (= (update (:exchange draft) :request dissoc :patterns)
               (get-in result [:record :draft])))
        (is (= (:exchange vote) (get-in result [:record :judge])))))))

;; WholeClickSplitMoves.Worker at 0ddd4f56ba, with the fixture's "hash"
;; replaced by the SHA-256 of the bytes that the two seats actually see.
(defn- worker-trace []
  (let [result (whole/click @#'worker/worker-input @#'worker/worker-reply 3)]
    (walk/postwalk-replace {"hash" list-hash} (get-in result [:record :trace]))))

(defn- worker-question [saved view]
  (requests/first-split-request "a" [:single "x"] {"x" "Both facts"} (:text view)
                                {:saved saved} "initial" view draft-library "author"))

(defn- worker-answer [reason-number]
  (assoc first-answer :name "divide"
         :square {:if #{true} :however #{false} :because #{true}}
         :cite {true {:text reason-number :words "One part"}
                false {:text 1 :words "Name"}}))

(defn- worker-judgment [q saved answer]
  (let [drafted (read-first q answer)
        judge (judge-first drafted saved)]
    (requests/judged-draft drafted (first-vote judge first-judgment))))

(deftest typed-parent-keeps-its-statement-and-belief
  (let [{:keys [last view]} (worker-trace)
        row (get-in last [:mission :rows 0])]
    (is (= "Both facts" (get-in row [:hole :typing :statement])))
    (is (= 1/10 (:belief row)))
    (is (some? (split/parent-statement last row)))
    (doseq [saved [last (update last :trail #(vec (rest %)))]]
      (let [q (worker-question saved view)
            drafted (read-first q (worker-answer (count (:texts q))))
            judge (judge-first drafted saved)]
        (is (= row (:parent q) (get-in drafted [:draft :parent])))
        (is (= [11/20 2/11] (mapv :share (get-in drafted [:draft :parts]))))
        (is (str/includes? (:prompt q) "The whole is the statement above."))
        (is (str/includes? (:prompt q) "A worker reported \"not done\"."))
        (is (str/includes? (:prompt q) "You may cite the worker's reason below."))
        (doseq [prompt [(:prompt q) (:prompt judge)]]
          (is (str/includes? prompt "Its present statement: Both facts"))
          (is (not (str/includes? prompt "There is no accepted statement"))))))))

(deftest no-division-is-asked-for-on-a-refused-comparison
  ;; C83: a refusal is handed back, not read as yes or put in the question.
  (let [{:keys [last view]} (worker-trace)
        missing {:refusal [:missing-pattern-writer 0]}]
    (is (= :first-split (:kind (worker-question last view))))
    (with-redefs [split/can-ask? (constantly missing)]
      (is (= missing (worker-question last view))))
    (with-redefs [click/in-hand-parts (constantly missing)
                  split/can-ask? (constantly true)]
      (is (= missing (worker-question last view))))))

(deftest worker-report-must-match-and-one-fact-must-be-owed
  ;; LifecycleClick.workerReady at 717bc2ca81.
  (let [{:keys [last view]} (worker-trace)]
    (doseq [saved [(assoc-in last [:mission :want-of "initial"] #{true})
                   (assoc-in last [:mission :stated] #{true})]]
      (let [q (worker-question saved view)]
        (is (= :first-split (:kind q)))
        (is (= (click/owed saved (click/find-row saved "initial")) (:owed q)))
        (is (= 1 (count (:owed q))))
        (is (str/includes? (:prompt q) "A worker reported \"not done\"."))))
    (doseq [saved [(assoc-in last [:mission :stated] #{true false})
                   (assoc-in last [:trail 3 1 :text-hash] "old")
                   (assoc-in last [:trail 3 1 :statement] "Another statement")]]
      (is (= {:refusal :cannot-ask} (worker-question saved view))))))

(deftest whole-goal-includes-the-fact-already-met
  (let [{:keys [last view]} (worker-trace)
        saved (-> last
                  (assoc-in [:mission :want-of "initial"] #{"held" true false})
                  (assoc-in [:mission :stated] #{"held"}))
        q (worker-question saved view)
        answer (-> (worker-answer 4)
                   (assoc-in [:parts 0 :delivers] [3])
                   (assoc-in [:parts 1 :delivers] [2]))
        partial (:proposal (worker-judgment q saved answer))
        complete (:proposal (worker-judgment q saved (assoc-in answer [:parts 0 :delivers] [1 3])))]
    (is (= ["held" false true] (:facts q)))
    (is (str/includes? (:prompt q) "All the numbered facts are needed"))
    (is (str/includes? (:prompt q) "1. \"held\" (already met)\n2. false (still owed)\n3. true (still owed)"))
    (is (= #{"held" true false} (get-in partial [:fit 0 :square :then])))
    (is (contains? (:failed (split/eligibility {:saved saved} partial)) :covers))
    (is (= :rejected (first (split/ask-reply view saved "initial" [partial]))))
    (is (= [:proposals "initial" list-hash [complete]]
           (split/ask-reply view saved "initial" [complete])))))

(deftest worker-reason-is-a-citable-text
  (let [{:keys [last view]} (worker-trace)
        q (worker-question last view)
        proposal (:proposal (worker-judgment q last (worker-answer 4)))]
    (is (= {:source [:reason 3] :text "One part at a time"} (peek (:texts q))))
    (is (str/includes? (:prompt q) "a worker's reason for not doing it\nOne part at a time"))
    (is (= {true [:reason 3] false [:mission]} (:source proposal)))
    (is (= {:start-byte 0 :end-byte 8} (get-in proposal [:fit 0 :cite true])))))

(deftest untyped-questions-stay-byte-for-byte
  ;; UTF-8 of both questions at 4c64c61c4 with this same list and refusal.
  (let [ledger (list-ledger)
        q (ask-first ledger)
        judge (judge-first (read-first q first-answer) (:saved ledger))]
    ;; Remove only the new instructions before checking the earlier bytes.
    ;; The prompt names the library's place on this machine; the hash was taken on zone.
    (let [original (-> (:prompt q)
                       (str/replace (str library/default-library-root) "/home/joe/code/futon3/library")
                       (str/replace "and none may deliver exactly what another open hole delivers. "
                                    "and none may deliver exactly what the whole hole or another open hole delivers. ")
                       (str/replace "Only the last part may deliver exactly what the whole hole delivers, and only if it needs an earlier part of this division. " "")
                       (str/replace "This mission may still add 1 new item. For an intermediate result on no list, use :new alone as :delivers. The part's own statement is the new item. " "")
                       (str/replace ", or :new alone if allowed" ""))]
      (is (= "3ba2c5b0ff5091821836895735fabda02a62d5e6bdab9989b556049ad3d10bfb"
             (host/sha256 (.getBytes ^String original "UTF-8")))))
    (is (= "cc0a78b8bc76b48d9c2ecf0cd73767fd4bc6544c8d9fe4f6a11ce8c40354573f"
           (host/sha256 (.getBytes ^String (:prompt judge) "UTF-8"))))))

(defn- partial-list []
  (let [saved (:saved (list-ledger))
        row (get-in saved [:mission :rows 0])
        pattern (assoc example/narrow-pattern :reading (get-in row [:hole :place :reading]))
        before (assoc saved :trail [(first (:trail saved))])]
    (click/apply list-view before fixture/fitting [:fit [[pattern "One fact" click/fit-yes]]])))

(deftest a-held-fact-is-not-listed-as-left-out
  (let [saved (-> (partial-list)
                  (assoc-in [:mission :want-of "initial"] #{true false :held})
                  (assoc-in [:mission :stated] #{:held})
                  (update-in [:trail 0 1 :conditions] conj
                             {:fact :held :words "Name required." :place [0 14] :ticked false}))
        q (ask-first {:saved saved})]
    (is (= #{true false} (:owed q)))
    (is (str/includes? (:prompt q) "Still owed and left out: false."))
    (is (not (str/includes? (:prompt q) "Still owed and left out: :held")))))

(deftest the-fit-in-hand-shows-only-what-is-still-owed
  (let [saved (partial-list)
        q (ask-first {:saved saved})
        note (get-in saved [:trail 1 1])
        prompt (:prompt q)
        held (assoc-in saved [:mission :stated] #{false})
        row (get-in held [:mission :rows 0])]
    (is (= [[note #{true}]] (:in-hand q)))
    (is (= #{false true} (:owed q)))
    (is (= [[:mission] [:condition 0 0] [:condition 0 1]] (mapv :source (:texts q))))
    (is (str/includes? prompt "Pattern name\nProposed statement: One fact"))
    (is (str/includes? prompt "It would give: true.\nStill owed and left out: false."))
    (is (str/includes? prompt "Nobody has judged the statement."))
    (is (not (str/includes? prompt "Nothing has yet been written down")))
    (is (str/includes? prompt "These notes are not texts you may cite."))
    (is (empty? (click/in-hand-parts list-view held row)))
    (is (= note (click/full-note list-view held row (:pattern note))))
    (is (= {:refusal :cannot-ask} (ask-first {:saved held})))
    (let [reply {:text-sha256 list-hash :none-fits "Nothing fits the whole."}]
      (is (= [:none-fits {:text-hash list-hash :tension "Nothing fits the whole." :fitter "author"}]
             (:answer (read-first q reply))))
      (is (= :blank-tension (:refusal (read-first q (assoc reply :none-fits " ")))))
      (is (= :unknown-key (:refusal (read-first (ask-first (list-ledger)) reply))))
      (is (= :no-answer (first (:answer (read-first q {:text-sha256 list-hash :no-split "No division."}))))))))


(deftest a-statement-fault-supplies-the-judges-words
  (let [{:keys [view moves]} (worker-trace)
        before (:after (second moves))
        diagnosis {:fault :statement :judge "judge" :receipt "receipt 2"
                   :words "The claim joins two independent facts."}
        reply [:fill "Both facts" fixture/mismatch [] {:diagnosis diagnosis :rebuttal nil}]
        after (click/apply view before fixture/fill reply)
        question (worker-question after view)
        answer (assoc-in (worker-answer 4) [:cite true :words] "two independent facts")
        judge (judge-first (read-first question answer) after)
        proposal (:proposal (worker-judgment question after answer))]
    (is (= {:source [:reason 3] :text (:words diagnosis)} (peek (:texts question))))
    (is (str/includes? (:prompt question) "A judge found the statement at fault."))
    (is (str/includes? (:prompt question) "a judge's reason for finding the statement at fault"))
    (is (not (str/includes? (:prompt question) "A worker reported")))
    (is (str/includes? (:prompt judge) "in a judge's reason for finding the statement at fault"))
    (is (not (str/includes? (:prompt judge) "in a worker's reason")))
    (is (= {true [:reason 3] false [:mission]} (:source proposal)))
    (let [silent (click/apply view before fixture/fill (assoc-in reply [4 :diagnosis :words] ""))
          prompt (:prompt (worker-question silent view))]
      (is (str/includes? prompt "A judge found the statement at fault."))
      (is (not (str/includes? prompt "A worker reported"))))
    (doseq [review [{:diagnosis (assoc diagnosis :fault :work) :rebuttal nil}
                    {:diagnosis nil :rebuttal ["Check again." fixture/pass]}]]
      (let [state (click/apply view before fixture/fill (assoc reply 4 review))]
        (is (= :cannot-ask (:refusal (worker-question state view))))
        (is (empty? (#'requests/trail-sources 3 (peek (:trail state)))))))))

;; LifecycleClick.singleMiss and WholeClickQuotedLemma at 717bc2ca81.
;; A new fact in a seat reply is the statement itself, here "Show false".
(defn- singleton [typing?]
  (let [base (:saved (list-ledger))
        row (click/find-row base "initial")
        start (-> base
                  (assoc-in [:mission :want-of "initial"] #{true})
                  (assoc :trail [(assoc-in (first (:trail base)) [1 :conditions 1 :ticked] true)]))
        pattern (assoc example/narrow-pattern
                       :reading (get-in row [:hole :place :reading])
                       :square {:if #{} :however #{false} :because #{} :then #{false}}
                       :cite {false {:start-byte 0 :end-byte 14}})
        fitted (click/apply list-view start fixture/fitting [:fit [[pattern "One fact" click/fit-yes]]])]
    (if typing?
      (let [refused (click/apply list-view fitted fixture/typing
                                 [:typing pattern "One fact" "receipt" :adequate #{} ""])]
        (assoc refused :trail [(first (:trail refused)) (peek (:trail refused))]))
      fitted)))

(def ^:private lemma-answer
  (assoc first-answer :name "lemma" :assembly "Use the lemma to show true"
         :cite {true {:text 2 :words "Name"}}
         :parts [{:id "B" :statement "Show false" :delivers :new :who :seat :needs []}
                 {:id "A" :statement "Show true" :delivers [1] :who :seat :needs ["B"]}]))

(defn- read-lemma [saved question answer]
  (let [drafted (read-first question answer)
        judge (judge-first drafted saved)
        result (requests/judged-draft drafted (first-vote judge first-judgment))]
    (:proposal result)))

(defn- review-lemma [saved proposal]
  (let [q (requests/split-review-request "a" [:single "x"] {"x" "Both facts"}
                                         (get-in proposal [:parent :hole :place :reading])
                                         saved proposal draft-library "reviewer")
        answer (assoc report :text-sha256 list-hash :parts (vec (reverse (:parts report))))
        result (requests/reviewed-proposal q proposal (assoc (job answer) :agent-id "reviewer") :low)]
    (:proposal result)))

(defn- saved-entry [saved entry]
  (let [state (update saved :trail conj entry)]
    (#'disk/with-directory
     (fn [dir]
       (is (= :written (:status (store/write! dir {} (#'disk/work state)))))
       (is (= {"a" state} (:saved (store/read-store dir))))))
    state))

(deftest one-open-condition-and-a-new-item
  (let [saved (singleton false)
        q (ask-first {:saved saved})
        drafted (read-first q lemma-answer)
        judge (judge-first drafted saved)
        proposal (read-lemma saved q lemma-answer)
        review (requests/split-review-request "a" [:single "x"] {} (:reading q)
                                              saved proposal draft-library "reviewer")
        entry (split/ask-reply list-view saved "initial" [proposal])
        state (saved-entry saved entry)]
    (is (= [:proposals "initial" list-hash [proposal]] entry))
    (is (= [proposal] (split/pending list-view state "initial")))
    (is (= [#{"Show false"} #{true}] (mapv :goal (:parts proposal))))
    (is (= [3/4 2/3] (mapv :share (:parts proposal))))
    (is (= "Name" (get-in proposal [:parent :hole :typing :statement])))
    (doseq [prompt [(:prompt judge) (:prompt review)]]
      (is (str/includes? prompt "New items, not in the mission file:\nShow false")))
    (doseq [state [saved (singleton true)]]
      (let [prompt (:prompt (ask-first {:saved state}))]
        (is (str/includes? prompt "The mission file states one condition that is still open. It is the statement of this hole."))
        (is (str/includes? prompt "What was tried gives nothing of what this hole has to deliver."))
        (is (str/includes? prompt "Text 2: item 1 of the list of conditions\nName"))
        (is (not (str/includes? prompt "required.")))
        (is (not (str/includes? prompt "whole list")))
        (is (not (str/includes? prompt "too narrow")))
        (is (not (str/includes? prompt "Nothing has yet been written down")))))
    (when-let [dir (System/getProperty "lemma.report")]
      (spit (io/file dir "question.txt") (:prompt q)))))

(deftest the-checker-refuses-two-new-items
  (let [saved (singleton false)
        q (ask-first {:saved saved})
        answer (assoc-in lemma-answer [:parts 1 :delivers] :new)
        proposal (read-lemma saved q answer)]
    (when (is (= [#{"Show false"} #{"Show true"}] (mapv :goal (:parts proposal))))
      (let [entry (split/ask-reply list-view saved "initial" [proposal])
            state (saved-entry saved entry)]
        (is (= [:rejected [:ask-split "initial"] :too-many-names [:proposals [proposal]]] entry))
        (is (str/includes? (ending/entry-text saved state entry)
                           "The mission has used its spare items. This draft needs more, so it was refused."))))
    (doseq [bad [[:new] [:new 1] [1 :new]]]
      (is (= :invalid-delivers (:refusal (read-first q (assoc-in answer [:parts 0 :delivers] bad))))))))

(deftest only-a-dependent-last-step-may-repeat-the-goal
  (let [saved (singleton false)
        q (ask-first {:saved saved})]
    (doseq [answer [(assoc-in lemma-answer [:parts 1 :needs] [])
                    (assoc lemma-answer :parts [(assoc (get-in lemma-answer [:parts 1]) :needs [])
                                                (get-in lemma-answer [:parts 0])])]]
      (let [p (read-lemma saved q answer)]
        (is (= [:rejected [:ask-split "initial"] :invalid-drafts [:proposals [p]]]
               (split/ask-reply list-view saved "initial" [p])))))
    (with-redefs [split/spare-names (constantly 3)]
      (is (str/includes? (:prompt (ask-first {:saved saved})) "This mission may still add 3 new items.")))))

(deftest a-lemma-and-its-last-step
  (let [saved (singleton false)
        proposal (read-lemma saved (ask-first {:saved saved}) lemma-answer)
        reviewed (review-lemma saved proposal)
        installed (:saved (split/split-row {:saved saved} reviewed))
        missing (fn [id statement]
                  (click/apply list-view installed [:attempt-fill id]
                               [:not-done {:row id :statement statement :worker "worker"
                                           :reason "Needs work" :receipt id
                                           :assumptions (click/assumed installed (click/find-row installed id))}]))
        ask-part (fn [state id]
                   (requests/first-split-request "a" [:single "x"] {} list-text
                                                 {:saved state} id list-view draft-library "author"))
        b (missing "B" "Show false")
        a (missing "A" "Show true")
        b-question (ask-part b "B")
        a-question (ask-part a "A")
        answer (assoc lemma-answer :name "again" :cite {true {:text 1 :words "Name"}}
                      :parts [{:id "X" :statement "Show false" :delivers :new :who :seat :needs []}
                              {:id "Y" :statement "Show true" :delivers [1] :who :seat :needs ["X"]}])
        draft (read-lemma a a-question answer)]
    (is (= #{"Show false"} (split/reserved-names installed)))
    (is (str/includes? (:prompt b-question) "Its present statement: Show false"))
    (is (str/includes? (:prompt b-question) "This mission has already added its one new item. Do not use :new. If the hole cannot be divided without one, say so."))
    (is (str/includes? (:prompt a-question) "No item may deliver exactly what the whole hole delivers, because a hole above this one was to deliver the same."))
    (is (= :used-name (get (split/ask-reply list-view a "A" [draft]) 2)))
    (is (contains? (get-in (split/eligibility {:saved a} draft) [:parts 1 :failed]) :ancestor-goal))
    (is (contains? (:failed (split/eligibility {:saved a} draft)) :parts))))

(defn- lemma-input []
  (let [i (@#'worker/lemma-input)
        reading (get-in (singleton false) [:mission :rows 0 :hole :place :reading])]
    (-> i
        (assoc :text (constantly reading) :view (constantly list-view))
        (assoc-in [:raw :pub :sources 0 1] (:source reading))
        (assoc-in [:raw :roster 1 :pin] (:source reading)))))

(defn- lemma-replies [saved view action]
  (let [pattern (assoc example/narrow-pattern :reading (get-in (click/find-row saved "initial")
                                                              [:hole :place :reading]))]
    (case action
      [:fit-row "initial"] [:fit [[pattern "Show true" click/fit-yes]]]
      [:type-hole "initial" ["name" "name-v1"]] [:typing pattern "Show true" "type" :adequate #{} ""]
      [:ask-split "initial"]
      (let [question (worker-question saved view)
            answer (assoc lemma-answer :cite {true {:text 2 :words "Need"}})]
        [:proposals [(read-lemma saved question answer)]])
      [:split-by "initial" "lemma"]
      [:review (review-lemma saved (first (split/pending view saved "initial")))]
      (@#'worker/lemma-reply saved view action))))

(deftest whole-click-lemma-through-the-readers
  ;; WholeClickLemma.savedFirstWork and nextReady. A yes answers the
  ;; saved length ending and puts back the belief for the next click.
  (let [input (lemma-input)
        first-run (whole/click input lemma-replies)
        asked (get-in first-run [:store "a"])
        draft (get-in asked [:trail 3 3 0])
        restored (click/answer asked 4 "The missing input is ready." "answer" true)
        later (assoc input :saved {"a" restored}
                     :patterns {"a" (get-in first-run [:record :trace :patterns])})
        next-run (whole/click later lemma-replies)
        trace (get-in next-run [:record :trace])
        finished (get-in next-run [:store "a"])]
    (is (= [fixture/fitting fixture/typing fixture/fill [:ask-split "initial"]]
           (mapv :action (get-in first-run [:record :trace :moves]))))
    (is (= [11/20 2/11] (mapv :share (:parts draft))))
    (is (= {true [:reason 2]} (:source draft)))
    (is (= [fixture/fill [:split-by "initial" "lemma"] [:attempt-fill "B"] [:attempt-fill "A"]]
           (mapv :action (:moves trace))))
    (is (= :delivered (:ending trace)))
    (is (= 891/950 (:belief (click/find-row finished "initial"))))
    (is (= #{true "Show false"} (click/finish finished)))
    (is (click/delivered finished))
    (is (:valid? (whole/check input first-run)))
    (is (:valid? (whole/check later next-run)))
    (let [moves (mapv (fn [record] {:record record :saved? true}) (:moves trace))
          page (ending/page {:mission "a" :kind :delivered} restored moves)]
      (is (str/includes? page "New item: \"Show false\". It was not in the mission file."))
      (when-let [dir (System/getProperty "limits.report")]
        (spit (io/file dir "accepted.txt") page)))))

;; P-A9-61: every bad key is named, whatever the order of the reply's keys.
(deftest refused-splits-name-every-bad-key-in-any-order
  (let [parts (:parts report)
        part #(review (assoc report :parts [% (second parts)]))
        failure #(requests/reviewed-proposal with-reading (:proposal with-reading)
                                             (job (assoc report :fails [%])) :medium)
        drafted #(draft draft-request %)
        operator-q (ask-draft (assoc-in first-ledger [:saved :mission :rows 0 :hole :resolver]
                                        {:kind :operator})
                              "initial" first-fit)
        operator-part (dissoc (first (:parts draft-report)) :who)
        q (ask-first (list-ledger))
        first-read #(read-first q %)
        held-q (ask-first {:saved (partial-list)})
        none {:text-sha256 list-hash :none-fits "Nothing fits the whole."}
        declined {:text-sha256 draft-hash :no-split "The checks must run together."}]
    (seat-test/key-order-checks review report [:x :y] [:assembly :receipt])
    (seat-test/key-order-checks part (first parts) [:x :y] [:adequacy :can-be-done])
    (seat-test/key-order-checks failure (first failures) [:x :y] [:pattern :words])
    (seat-test/key-order-checks drafted draft-report [:x :y] [:name :assembly])
    (seat-test/key-order-checks drafted declined [:x :y] [])
    (seat-test/key-order-checks #(drafted (assoc-in draft-report [:parts 0] %)) (first (:parts draft-report))
                                [:x :y] [:statement :who])
    (seat-test/key-order-checks #(draft operator-q (assoc draft-report :parts [% (assoc operator-part :id "B")]))
                                operator-part [:x :y] [:statement :needs])
    (seat-test/key-order-checks first-read first-answer [:x :y] [:square :cite])
    (seat-test/key-order-checks #(read-first held-q %) none [:x :y] [])
    (seat-test/key-order-checks #(first-read (assoc first-answer :cite {true %})) {:text 5 :words "second"}
                                [:x :y] [:text :words])
    (seat-test/key-order-checks #(first-read (assoc first-answer :square %)) (:square first-answer)
                                [:x :y] [:however :because])
    ;; The right replies read as before.
    (is (some? (:proposal (review report))))
    (is (some? (:proposal (failure (first failures)))))
    (is (some? (:proposal (drafted draft-report))))
    (is (some? (:draft (first-read first-answer))))
    (is (= :none-fits (first (:answer (read-first held-q none)))))
    ;; Not a map: refused as before.
    (is (= :unreadable (:refusal (review [:assembly]))))
    (is (= :unreadable (:refusal (drafted [:name]))))
    (is (= :unreadable (:refusal (first-read [:name]))))
    (is (= :invalid-part (:refusal (part [:id]))))
    (is (= :invalid-failure (:refusal (failure [:pattern]))))
    (is (= :invalid-part (:refusal (drafted (assoc-in draft-report [:parts 0] [:id])))))
    (is (= :invalid-citation (:refusal (first-read (assoc first-answer :cite {true [5]})))))
    (is (= :invalid-square (:refusal (first-read (assoc first-answer :square [:if])))))))
