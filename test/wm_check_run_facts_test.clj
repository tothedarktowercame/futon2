(ns wm-check-run-facts-test
  (:require [cheshire.core :as json]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [wm-check-run-facts :as sut])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(def reader-path "/home/joe/code/mathlib4/DarkTower/WarMachine/RequirementsReader.lean")

;; `scripts/wm_run_facts.clj --run` output for the 2026-11-01 record ac5bc477,
;; without `sources`.  Regenerate it rather than editing it.
(def live-export
  (json/parse-string (slurp "test/fixtures/wm-run-facts/ac5bc477-export.json")))

(defn- rational [n d] {"numerator" n "denominator" d})

(def selection-facts
  {"kind" "selection"
   "enumeratedTasks" ["t1" "t2"]
   "currentChoice" {"target" "t1" "cascade" "c1"}
   "currentReadingAuthority" {"sourcePin" "source-pin" "contentHash" "content"
                              "receiptHash" "receipt"}
   "selectedLiveSourceHash" "content"
   "targetConstruction" [{"targets" ["t1" "t2"] "action" "a"
                          "reading" {"sourcePin" "source-pin" "contentHash" "content"
                                     "receiptHash" "receipt"} "library" "l"
                          "graph" "g" "kernel" "k" "slice" ["p1"] "pool" ["p1"]
                          "sliceFromWholeLibrary" true "policyCount" 2
                          "policies" ["c1" "c2"]}]
   "libraryPatternCount" 19 "constructorPatternCount" 1
   "comparedPolicies" ["c1" "c2"] "constructedCascades" ["c1" "c2"]
   "policyG" [{"policy" "c1" "g" (rational 29949 10000)}
              {"policy" "c2" "g" (rational -1 2)}]
   "abstentionG" (rational 47875 10000)
   "policyPrediction" [{"policy" "c1" "digest" "d1"} {"policy" "c2" "digest" 0}]
   "abstentionPrediction" "stopped"
   "previousChoice" {"target" "t1" "cascade" "c2"} "previousOutcome" "refused"
   "previousInputDigest" "in" "currentInputDigest" "in"
   "refusalHistory" [{"cascade" "c2" "input-digest" "in"}]
   "refusalHistoryUnsealed" 0
   "pathAbsenceCount" 0
   "selectionPath" {"receipt" {"observed" "h1"} "pickRelation" {"observed" 0}
                    "pickReach" "defaulted" "pendingRun" ["run0" "absent"]
                    "consumedRuns" [["run0" {"observed" "h2"}]]
                    "learningApplied" true}})

(defn- run-q2-lean [cases]
  (let [dir (.toFile (Files/createTempDirectory "q2-projection" (make-array FileAttribute 0)))
        file (io/file dir "Q2Projection.lean")
        source (str (slurp reader-path) "\n"
                    "open DarkTower.WarMachine\n"
                    "open DarkTower.WarMachine.Requirements\n"
                    "open DarkTower.WarMachine.RequirementsReader\n"
                    (apply str
                           (map-indexed
                            (fn [i facts]
                              (str "def q2Case" i " : Evidence RunFacts := "
                                   (sut/evidence facts :q2) "\n"
                                   "#eval assessQ2 q2Case" i "\n"))
                            cases)))]
    (spit file source)
    (let [pb (doto (ProcessBuilder. ["lake" "env" "lean" (.getPath file)])
               (.directory (io/file "/home/joe/code/mathlib4"))
               (.redirectErrorStream true))
          _ (.put (.environment pb) "LEAN_NUM_THREADS" "6")
          p (.start pb)
          out (slurp (.getInputStream p))]
      {:exit (.waitFor p) :out out :source source :path (.getPath file)})))

(deftest q2-reading-authority-is-independent-of-live-source
  (let [mismatch (assoc selection-facts "selectedLiveSourceHash" "different-content")
        reading-mismatch (assoc selection-facts "currentReadingAuthority"
                                {"sourcePin" "different-source-pin"
                                 "contentHash" "content"
                                 "receiptHash" "receipt"})
        absent (-> selection-facts
                   (assoc "currentReadingAuthority"
                          {"not-recomputable" "reading receipt absent"})
                   (assoc-in ["targetConstruction" 0 "reading"]
                             {"not-recomputable" "reading receipt absent"}))
        result (run-q2-lean [selection-facts mismatch reading-mismatch absent])]
    (is (= 0 (:exit result)) (str (:out result) "\n" (:source result)))
    (is (str/includes? (:out result) "holds"))
    (is (str/includes? (:out result)
                       "violated \"reading content hash != selected live source hash\""))
    (is (str/includes? (:out result)
                       "violated \"target construction reading != run reading authority\""))
    (is (str/includes? (:out result) "unverifiable"))
    (is (= #{"selectedLiveSourceHash"}
           (set (for [k (keys selection-facts)
                      :when (not= (selection-facts k) (mismatch k))]
                  k)))
        "the negative changes the independently projected live hash only")))

(deftest partial-run-facts-fields-come-from-lean
  (testing "obsolete generator fields are absent when Lean removes them"
    (let [reader "structure PartialRunFacts where\n  q1 : Evidence RunFacts\n  q3 : Evidence RunFacts\n\ndef assess := true\n"]
      (is (= [:q1 :q3] (sut/partial-run-fact-fields reader)))
      (is (not-any? #{:q2 :q8 :q10}
                    (sut/partial-run-fact-fields reader)))))
  (testing "the current reader has a field per requirement"
    (is (= [:q1 :q2 :q3 :q4 :q5 :q6 :q7 :q9 :q11 :q12]
           (sut/partial-run-fact-fields (slurp reader-path))))))

(deftest unknown-lean-field-fails-before-generation
  (testing "a new Lean field without a generator clause cannot be skipped"
    (is (thrown-with-msg?
         clojure.lang.ExceptionInfo
         #"no generator clause"
         (sut/lean-source {"facts" {}} "exported" [:q13]))))
  (testing "it does not fire against the current reader"
    (is (string? (sut/lean-source live-export "exported"
                                  (sut/partial-run-fact-fields (slurp reader-path)))))))

(deftest live-record-prints-every-outcome
  (let [source (sut/lean-source live-export "exported"
                                (sut/partial-run-fact-fields (slurp reader-path)))]
    (is (str/includes? source "#eval outcomes exported"))
    (is (not (str/includes? source "#eval alert")))
    (testing "the historical construction lacks the new authority receipt"
      (is (str/includes? source
                         "q2 := .nr \"not recomputable: currentReadingAuthority,selectedLiveSourceHash\""))
      (is (not (str/includes? source "action := 0,"))))
    (testing "no stopped-kernel G exists on the inner path, so Q11 is not"
      (is (re-find #"q11 := \.nr \"not recomputable: [^\"]*abstentionG" source)))
    (testing "a work run's Q7 needs no selection path"
      (is (re-find #"q7 := \.known \{ Requirements\.click20 with pathAbsenceCount := 5, kind := \.work, selectionPath := none \}"
                   source)))))

(deftest selection-run-renders-its-typed-path
  (let [q7 (sut/evidence selection-facts :q7)]
    (is (str/includes? q7 "kind := .selection"))
    (is (str/includes? q7 "receipt := .observed "))
    (testing "an explicit digest of 0 stays the recorded absence"
      (is (str/includes? q7 "pickRelation := .observed 0,")))
    (is (str/includes? q7 "pickReach := .defaulted"))
    (is (re-find #"pendingRun := some \(\d+, \.absent\)" q7))
    (is (re-find #"consumedRuns := \[\(\d+, \.observed \d+\)\]" q7))
    (is (str/includes? q7 "learningApplied := true"))))

(deftest no-interpretation-renders-as-a-known-q5-constructor
  (is (= ".known { Requirements.click20 with interpretationOrder := .noInterpretation }"
         (sut/evidence {"interpretationOrder" "noInterpretation"} :q5))))

(deftest selection-run-without-a-path-is-not-recomputable
  (is (str/starts-with? (sut/evidence (dissoc selection-facts "selectionPath") :q7) ".nr"))
  (is (str/starts-with? (sut/evidence (assoc selection-facts "selectionPath" nil) :q7) ".nr")))

(deftest a-path-on-a-work-run-reaches-lean
  (is (re-find #"kind := \.work, selectionPath := some "
               (sut/evidence (assoc selection-facts "kind" "work") :q7))))

(deftest unknown-names-render-as-no-constructor
  (is (str/includes? (sut/evidence (assoc selection-facts "kind" "outer") :q2)
                     "kind := .unknownRunKind"))
  (is (str/includes? (sut/evidence (assoc-in selection-facts ["selectionPath" "receipt"] "tolerated") :q7)
                     "receipt := .unknownProvenance")))

(deftest q11-renders-exact-rationals
  (let [q11 (sut/evidence selection-facts :q11)]
    (is (str/starts-with? q11 ".known"))
    (is (str/includes? q11 "(29949 / 10000)"))
    (is (str/includes? q11 "(-1 / 2)"))
    (is (str/includes? q11 "abstentionG := (47875 / 10000)"))
    (is (re-find #"abstentionPrediction := \d+" q11))
    (testing "a prediction digest of 0 stays the recorded absence"
      (is (re-find #"policyPrediction := \[\(\d+, \d+\), \(\d+, 0\)\]" q11)))))

(deftest q11-refuses-anything-but-an-exact-rational
  (let [nr ".nr \"G not projected at a declared scale\""]
    (is (= nr (sut/evidence (assoc selection-facts "abstentionG" 4.7875) :q11)))
    (is (= nr (sut/evidence (assoc selection-facts "abstentionG" (rational 5 0)) :q11)))
    (is (= nr (sut/evidence (assoc-in selection-facts ["policyG" 0 "g"] 2.9949) :q11)))))

(deftest audit-fields-do-not-disturb-an-exact-rational
  (let [g {"numerator" 1635919 "denominator" 1000000 "scale" 1000000 "double" 1.6359186228431266}]
    (is (sut/exact-rational? g))
    (is (= "(1635919 / 1000000)" (sut/rational-term g)))))

(deftest not-recomputable-inside-a-construction-is-not-hashed-into-ids
  (let [facts (assoc-in selection-facts ["targetConstruction" 0 "slice"]
                        {"not-recomputable" "slice absent"})]
    (is (str/starts-with? (sut/evidence facts :q2) ".nr"))
    (is (str/starts-with? (sut/evidence facts :q11) ".nr"))))

(deftest decisions-render-as-the-lean-constructor
  (testing "a pick is Decision.pick over the two ids (L3b replaced Choice)"
    (is (re-find #"currentDecision := \(\.pick \d+ \d+\)" (sut/evidence selection-facts :q11)))
    (is (re-find #"currentDecision := \(\.pick \d+ \d+\)" (sut/evidence selection-facts :q2))))
  (testing "the two abstentions Joe admits"
    (is (= ".abstainEmptyField" (sut/decision "abstain-empty-field")))
    (is (re-find #"^\.abstainOnTask \d+$" (sut/decision {"abstain-on-task" "t1"}))))
  (testing "anything else is no constructor, which Lean refuses"
    (is (= ".unknownDecision" (sut/decision "none")))
    (is (= ".unknownDecision" (sut/decision {"target" "t1"}))))
  (testing "an abstained previous outcome reaches Lean as its constructor"
    (is (= ".abstained" (sut/outcomes "abstained")))))

(deftest previous-decision-distinguishes-option-none-from-an-unknown-decision
  (is (= "none" (sut/previous-decision "none")))
  (is (= "some .unknownDecision" (sut/previous-decision {"target" "t1"}))))

(deftest q11-without-the-stopped-prediction-is-not-recomputable
  (is (str/starts-with? (sut/evidence (dissoc selection-facts "abstentionPrediction") :q11) ".nr")))

(deftest q6-and-q11-carry-the-refusal-and-the-prediction-classes
  (testing "Q6 reads the compared policies' predictions, so a same-class re-choice is seen (L5-2L)"
    (let [q6 (sut/evidence selection-facts :q6)]
      (is (str/includes? q6 "previousOutcome := .refused"))
      (is (re-find #"comparedPolicies := \{\d+, \d+\}" q6))
      (is (re-find #"policyPrediction := \[\(\d+, \d+\), \(\d+, 0\)\]" q6))))
  (testing "Q11 reads the previous refusal and digests, so its minimum is over the admissible set"
    (let [q11 (sut/evidence selection-facts :q11)]
      (is (re-find #"previousDecision := some \(\.pick \d+ \d+\)" q11))
      (is (str/includes? q11 "previousOutcome := .refused"))
      (is (re-find #"previousInputDigest := (\d+), currentInputDigest := \1" q11))))
  (testing "without the previous run Q11 is not recomputable rather than inheriting click20's refusal"
    (is (str/starts-with? (sut/evidence (dissoc selection-facts "previousOutcome") :q11) ".nr"))))

(deftest refusal-history-reaches-q6-and-q11
  (testing "L5-2L-2: the history renders as (cascade, digest) pairs in both clauses"
    (is (re-find #"refusalHistory := \[\(\d+, \d+\)\]" (sut/evidence selection-facts :q6)))
    (is (re-find #"refusalHistory := \[\(\d+, \d+\)\]" (sut/evidence selection-facts :q11)))
    (testing "the history's digest renders identically to currentInputDigest"
      (let [q6 (sut/evidence selection-facts :q6)
            [_ cur] (re-find #"currentInputDigest := (\d+)" q6)
            [_ _ hist] (re-find #"refusalHistory := \[\((\d+), (\d+)\)\]" q6)]
        (is (= cur hist))))))

(deftest q6-carries-the-unsealed-count
  (testing "L5-2L-3: Q6 reads the producer's count of unverifiable terminals"
    (is (str/includes? (sut/evidence selection-facts :q6) "refusalHistoryUnsealed := 0"))
    (is (str/starts-with? (sut/evidence (dissoc selection-facts "refusalHistoryUnsealed") :q6) ".nr"))))
