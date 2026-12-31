(ns futon2.aif.wm.split-requests-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-test :as example]
            [futon2.aif.wm.split-requests :as requests]))

;; LifecycleSplit.Example.plan and initial, 1a1bc4ca06. The example
;; reading uses the literal "hash", and its two facts are true and false.
(defn- unreviewed [plan]
  (-> plan
      (assoc :review nil)
      (update :parts #(mapv (fn [part] (assoc part :vote nil :feasibility nil)) %))))

(def ^:private proposal (unreviewed example/plan))

(defn- ask [p seat]
  (requests/split-review-request "a" [:single "x"] {"x" "Both facts"}
                                 (get-in p [:parent :hole :place :reading]) p seat))

(def ^:private request (ask proposal "judge"))
(def ^:private report
  {:text-sha256 "hash" :assembly :adequate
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
  (is (= :missing-cost (:refusal (requests/reviewed-proposal request proposal (job report) nil))))
  (let [p (assoc proposal :fit nil)]
    (is (nil? (get-in (requests/reviewed-proposal (ask p "judge") p (job report) :low)
                      [:proposal :review :pattern])))
    (is (not (str/includes? (:prompt (ask p "judge")) "drafted from")))))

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
