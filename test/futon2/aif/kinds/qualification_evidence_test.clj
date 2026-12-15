(ns futon2.aif.kinds.qualification-evidence-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.kinds.qualification-evidence :as evidence]))

(defn artifact-ref [name]
  {:path (str "data/wm-evidence/run-1/" name)
   :sha256 (str "sha256-" name)})

(def good
  (evidence/seal
   {:schema/id evidence/schema
    :run/id "run-1" :click/id "click-1"
    :model-pin "model-1" :roster-pin "roster-1"
    :artifacts {:record (artifact-ref "record.edn")
                :verdict (artifact-ref "verdict.edn")
                :transcript (artifact-ref "transcript.log")}
    :compilation {:history/id "20261215T070000000000"
                  :db-ref (artifact-ref "compilation-history.db")
                  :command "bb wm-click --run-id run-1"
                  :started-at "2026-12-15T07:00:00Z"
                  :ended-at "2026-12-15T07:00:03Z"
                  :state :success :exit-code 0 :git-commit "abc123"}
    :captures [{:surface :emacs/wm :moment :before :status :captured
                :ref (artifact-ref "before.png")}
               {:surface :emacs/wm :moment :after :status :failed
                :reason :dramaturge/unavailable}]
    :operator-events [{:seq 0 :type :authorize :intent :approve
                       :at "2026-12-15T06:59:59Z"
                       :turn-ref (artifact-ref "operator-turn-0.edn")}]}))

(deftest complete-evidence-is-machine-valid-and-inspectable
  (let [result (evidence/check good)]
    (is (:machine-valid? result))
    (is (:inspectable? result))
    (is (:qualification-valid? result))))

(deftest missing-compilation-history-cannot-qualify
  (let [headless (evidence/seal (dissoc good :evidence-pin :compilation :captures))
        result (evidence/check headless)]
    (is (:machine-valid? result))
    (is (false? (:inspectable? result)))
    (is (false? (:qualification-valid? result)))))

(deftest an-explicit-capture-failure-is-retained-without-gating-the-run
  (let [failed (evidence/seal
                (assoc good :captures
                       [{:surface :emacs/wm :moment :after :status :failed
                         :reason :dramaturge/unavailable}]))
        result (evidence/check failed)]
    (is (:machine-valid? result))
    (is (get-in result [:clauses :inspection :captures-accounted]))
    (is (:qualification-valid? result))))

(deftest no-capture-is-a-valid-machine-run
  (let [headless (evidence/seal (assoc good :captures []))
        result (evidence/check headless)]
    (is (:machine-valid? result))
    (is (:inspectable? result))
    (is (:qualification-valid? result))))

(deftest tampering-and-embedded-captures-are-refused
  (testing "an artifact changed after sealing"
    (is (false? (:machine-valid?
                 (evidence/check (assoc-in good [:artifacts :record :path]
                                           "elsewhere.edn"))))))
  (testing "a screenshot is a reference, never copied bytes"
    (let [bad (evidence/seal
               (assoc good :captures
                      [{:surface :emacs/wm :moment :after :status :captured
                        :ref {:path "after.png" :sha256 "sha" :bytes "copy"}}]))]
      (is (false? (:inspectable? (evidence/check bad)))))))

(deftest operator-interventions-are-typed-and-ordered
  (let [bad (evidence/seal
             (assoc good :operator-events
                    [{:seq 1 :type :debugger-enter :intent :approve
                      :at "2026-12-15T07:00:01Z"
                      :turn-ref (artifact-ref "operator-turn-1.edn")}]))]
    (is (false? (:machine-valid? (evidence/check bad))))))
