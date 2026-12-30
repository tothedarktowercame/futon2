(ns futon2.aif.wm.injury-9ccf92a2-acceptance-test
  "Commissioned repair acceptance for the c52/9cc author handoff defect.

  The retained identities are historical. All corrected replies are explicitly
  synthetic test evidence; this namespace does not claim that zai-2 supplied a
  correction or that the original mission task succeeded."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]))

(def fixture
  (-> "resources/futon2/aif/wm/injury_9ccf92a2_acceptance_fixture.edn"
      io/resource slurp edn/read-string))
(def retained (:retained-identities fixture))
(def synthetic (:synthetic-responses fixture))

(defn- contains-text? [value fragment]
  ;; Missing historical observations are assertion failures, not null errors.
  (and (string? value) (str/includes? value fragment)))

(deftest retained-fixture-pins-the-full-c52-identity
  (is (= "38ee0703e9bb7ee8b3bcb69f2dc0ded8a7b43c0af239e53f144b1d42061b3a5f"
         (get-in retained [:cause-record-pin :sha256])))
  (is (= "90ba01cdc4ffa3cf8cc061901def0756f1304e391071f4da119763d999f206ad"
         (:dispatch-sha256 retained)))
  (is (= ["M-war-machine-wiring" "/home/joe/code/futon5a"
          "68120423443eab3243c400563cc9c66f45fea6e7" "zai-2"
          "invoke-1792869943375-3025-243e90fa"
          "cc5cbb7fe7ecd93ed9af5efb608fd1b87b5bb84a2f2aa4bf89dbe21dc437321f"
          "249ce8a6685edbbb23b019d2661d5dc2c2198e90"]
         ((juxt :target :repository :base-head :author :original-job-id
                :compiled-cascade-digest :existing-artifact) retained)))
  (is (contains-text? (:notice synthetic) "synthetic replies")))
