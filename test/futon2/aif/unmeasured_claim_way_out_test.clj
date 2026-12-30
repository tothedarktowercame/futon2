(ns futon2.aif.unmeasured-claim-way-out-test
  "The retained f4b95abf reply and the author prompt’s mission-text rule."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runner :as runner]))

(def reply-sha256
  "a2596820452b99a4cf70083d5cd868435cc50364a9f2da90fe816a67434b6511")

(def real-reply
  (slurp "test/resources/wm/unmeasured-claim/f4b95abf-author-reply.txt"))
(deftest the-retained-reply-is-the-real-f4b95abf-answer
  (is (str/ends-with? (str/trimr real-reply)
                      "FULL_LOOP_AUTHOR: REFUSE :already-satisfied-at-base-head"))
  (is (str/includes? real-reply "25684350a0b7896230492d6a34984fb2323f6daa"))
  (is (str/includes? real-reply "already mechanically satisfied in the mission file")))
(deftest the-prompts-no-longer-invite-the-mission-text-claim
  (let [author (#'runner/author-prompt
                {:author "wm-author" :reviewer "wm-reviewer" :batch-id "b"
                 :target-repository "/home/joe/code/futon3"
                 :target-repository-head "263dfc26218e6bf0ea7417e48a897fe762801a66"}
                "M-pattern-retrieval-calibration" {} [] nil)]
    (is (str/includes? author "mission's own text is NEVER that existing artifact"))    (is (str/includes? author ":claim-mission-text-not-an-artifact"))))
