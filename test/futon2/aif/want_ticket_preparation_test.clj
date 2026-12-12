(ns futon2.aif.want-ticket-preparation-test
  "Build 1 of the ticket-preparation producer: the pure policy.

  The fixture is checked in under test/fixtures/ticket-preparation/: one
  suitable row (T-fixture-1), one unsuitable row (T-fixture-2, operator
  gate), one suitable-but-malformed row (T-fixture-3, increment-want not a
  vector), plus the retained contact result and the shared current-inputs.
  The pins are staged at test time: ticket-readiness/file-pin names a
  canonical path, so the test writes the staged assessment/contact files to a
  temp dir and attaches the real pins to the manifest rows.

  validate-want-score! is the real runner var, called directly. It needs no
  runner context beyond {:test-history ..} in opts: it compares
  (:controller-score entry) with (:G (want-acceptance/score (:action entry)
  test-history)) and (:precedence (:action entry)) with
  (want-reading-policies/precedence {:id :nodes} (:target action)
  test-history), and returns the entry unchanged when both agree."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.ticket-readiness :as readiness]
            [futon2.aif.want-cascade-acceptance :as want-acceptance]
            [futon2.aif.want-reading-policies :as want-reading-policies]
            [futon2.aif.want-ticket-preparation :as prep])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(def fixture-root "fixtures/ticket-preparation")

(defn- fixture-file [name]
  (io/file (io/resource (str fixture-root "/" name))))

(defn- fixture-edn [name]
  (edn/read-string (slurp (fixture-file name))))

(defn- temp-dir []
  (.toFile (Files/createTempDirectory "want-ticket-preparation"
                                      (make-array FileAttribute 0))))

(def current-inputs (fixture-edn "current-inputs.edn"))
(def contact-result (fixture-edn "contact-result.edn"))

(def ticket-ids ["T-fixture-1" "T-fixture-2" "T-fixture-3"])

(def inputs-by-id
  "current-inputs keyed by ticket-id, as suitable-section expects."
  (into {} (map (fn [id] [id current-inputs]) ticket-ids)))

(defn- contact-resolver [job-id]
  (when (= job-id (:job-id contact-result))
    {:job-id job-id :seat (:seat contact-result) :result (:result contact-result)}))

(defn- stage-file!
  "Write VALUE (a fixture map with staged pins spliced) to DIR/name and
  return its real ticket-readiness/file-pin."
  [dir name value]
  (let [f (io/file dir name)]
    (spit f (str (pr-str value) "\n"))
    (readiness/file-pin f)))

(defn staged-manifest
  "The checked-in manifest with real pins attached: the assessment and
  contact fixtures are staged to a temp dir, each record's
  :contact-provenance/result-pin is spliced to the staged contact file, and
  every entry gains its :assessment-pin and :input-identity."
  []
  (let [dir (temp-dir)
        contact-pin (stage-file! dir "contact-result.edn" contact-result)
        assess (fn [name]
                 (stage-file! dir name
                              (assoc-in (fixture-edn name)
                                        [:contact-provenance :result-pin]
                                        contact-pin)))
        pins {"T-fixture-1" (assess "assessment-suitable.edn")
              "T-fixture-2" (assess "assessment-unsuitable.edn")
              "T-fixture-3" (assess "assessment-malformed.edn")}
        manifest (fixture-edn "manifest.edn")]
    (assoc manifest
           :entries (mapv (fn [entry]
                            (assoc entry
                                   :assessment-pin (get pins (:ticket-id entry))
                                   :input-identity
                                   (readiness/value-digest current-inputs)))
                          (:entries manifest)))))

(deftest fixture-inputs-are-shared-verbatim
  (doseq [name ["assessment-suitable.edn" "assessment-unsuitable.edn"
                "assessment-malformed.edn"]]
    (is (= current-inputs (:inputs (fixture-edn name)))
        (str name " embeds the shared current-inputs"))))

(def test-history
  "History with one refuted regularity, so an arithmetic copy that skips the
  Beta smoothing or the novelty credit differs on this input."
  {:pattern/alpha {:stood 2 :refuted 1}})

(defn- policy-inputs []
  {:current-inputs inputs-by-id
   :contact-resolver contact-resolver
   :regularities [:pattern/alpha :pattern/beta]
   :test-history test-history})

(deftest policy-score-and-precedence-are-the-ports
  (let [manifest (staged-manifest)
        ticket {:id "T-fixture-1" :source (get-in manifest [:entries 0 :source-pin])}
        inputs (policy-inputs)
        result (prep/preparation-policy ticket manifest inputs)]
    (is (= :ok (:status result)))
    (is (= (want-acceptance/score (:cascade result) test-history)
           (:score result))
        "the recorded score is want-cascade-acceptance/score of the cascade, not a copy")
    (is (= (want-reading-policies/precedence (:cascade result) "T-fixture-1" test-history)
           (:precedence result))
        "the recorded precedence is want-reading-policies/precedence of the cascade")))

(deftest action-carries-the-readiness-row-and-locators
  (let [manifest (staged-manifest)
        inputs (policy-inputs)
        result (prep/preparation-policy {:id "T-fixture-1"} manifest inputs)
        action (:action result)
        row (first (:items (readiness/suitable-section
                            manifest inputs-by-id contact-resolver)))
        want (:increment-want row)]
    (is (= :want-cascade (:kind action)))
    (is (= "T-fixture-1" (:target action)))
    (is (= row (:ticket-readiness action))
        "the action carries the suitable readiness row, so the runner's dormant preparation consumers fire")
    (is (= [want] (:want action)))
    (is (= {want (:increment-locator row)} (:observation-locators action))
        "every selected want has its observation locator")
    (is (= (:precedence result) (:precedence action)))))

(deftest entry-passes-validate-want-score-by-construction
  (let [manifest (staged-manifest)
        inputs (policy-inputs)
        result (prep/preparation-policy {:id "T-fixture-1"} manifest inputs)
        entry {:action (:action result)
               :controller-score (:G (:score result))}]
    (is (= entry (runner/validate-want-score! {:test-history test-history} entry))
        "the runner's validator re-runs the same two ports and finds the recorded values")))

(deftest refusals-are-typed-by-kind
  (let [manifest (staged-manifest)
        inputs (policy-inputs)]
    (is (= :no-suitable-row
           (:kind (prep/preparation-policy {:id "T-fixture-2"} manifest inputs)))
        "the unsuitable (operator-gated) row yields no suitable preparation row")
    (is (= :malformed-row
           (:kind (prep/preparation-policy {:id "T-fixture-3"} manifest inputs)))
        "a suitable row whose increment-want is not a vector is refused")
    (is (= :increment-want-not-a-vector
           (:reason (prep/preparation-policy {:id "T-fixture-3"} manifest inputs))))
    (is (= :row-for-another-ticket
           (:kind (prep/preparation-policy {:id "T-fixture-absent"} manifest inputs)))
        "suitable rows exist, but every one names a different ticket")))

(deftest two-preparation-rows-for-one-ticket-are-refused
  ;; claude-11 (2026-12-12): manifest order does not choose which of two
  ;; suitable preparation rows a click prepares.
  (let [manifest (staged-manifest)
        first-row (first (:entries manifest))
        p2 {:increment-id :p2 :increment-want ["T-fixture-1" :contract-reviewed]}
        ;; the second row is current in its own right: its own staged
        ;; assessment record (suitable-section reads each row's record)
        p2-pin (stage-file! (temp-dir) "assessment-suitable-p2.edn"
                            (merge (edn/read-string (slurp (get-in first-row [:assessment-pin :path])))
                                   p2))
        second-row (merge first-row p2 {:assessment-pin p2-pin})
        doubled (update manifest :entries conj second-row)
        result (prep/preparation-policy {:id "T-fixture-1"} doubled (policy-inputs))]
    (is (= :duplicate-preparation-rows (:kind result)))
    (is (= [{:increment-id :p1 :source-pin (:source-pin first-row)
             :assessment-pin (:assessment-pin first-row)}
            {:increment-id :p2 :source-pin (:source-pin second-row)
             :assessment-pin (:assessment-pin second-row)}]
           (:rows result)))
    (is (= :ok (:status (prep/preparation-policy {:id "T-fixture-1"} manifest (policy-inputs))))
        "one suitable row still gives the policy")))
