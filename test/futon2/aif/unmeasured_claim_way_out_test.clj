(ns futon2.aif.unmeasured-claim-way-out-test
  "The retained f4b95abf author reply."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]))

(def reply-sha256
  "a2596820452b99a4cf70083d5cd868435cc50364a9f2da90fe816a67434b6511")

(def real-reply
  (slurp "test/resources/wm/unmeasured-claim/f4b95abf-author-reply.txt"))
(deftest the-retained-reply-is-the-real-f4b95abf-answer
  (is (str/ends-with? (str/trimr real-reply)
                      "FULL_LOOP_AUTHOR: REFUSE :already-satisfied-at-base-head"))
  (is (str/includes? real-reply "25684350a0b7896230492d6a34984fb2323f6daa"))
  (is (str/includes? real-reply "already mechanically satisfied in the mission file")))
