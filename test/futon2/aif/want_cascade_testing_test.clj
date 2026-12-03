(ns futon2.aif.want-cascade-testing-test
  (:require [cheshire.core :as json]
            [clojure.test :refer [deftest is testing]]
            [clojure.string :as str]
            [futon2.aif.want-cascade-scoring :as scoring]
            [futon2.aif.want-cascade-testing :as testing-step]))

(def cascade
  {:id "M#1+2+3"
   :nodes [{:row 1 :pattern "p/stood" :test "Look for an implemented adapter."}
           {:row 2 :pattern "p/refuted" :test "Look for a missing boundary."}
           {:row 3 :pattern "p/unknown" :test "Look for an external observation."}]})

(def files
  {"/repo/stood.clj" "The implemented adapter is present and exercised by an integration test."
   "/repo/refuted.clj" "The required boundary remains explicitly absent from this implementation."
   "/repo/short.clj" "tiny quote and surrounding material"
   "/repo/mission.md" "The mission itself claims that the adapter is complete."})

(def opts
  {:mission-path "/repo/mission.md"
   :allowed-roots ["/repo"]
   :read-file #(if-let [text (get files %)] text (throw (ex-info "missing" {})))})

(defn raw [& entries]
  (json/generate-string {:tests entries}))

(defn entry [row pattern outcome path quote]
  {:row row :pattern pattern :outcome outcome :observation "Observed it."
   :evidence (if path [{:path path :quote quote}] [])})

(defn reasons [checked]
  (mapv :reason (:dropped checked)))

(deftest prompt-requires-external-evidence-and-allows-not-testable
  (let [prompt (testing-step/test-prompt "M" cascade)]
    (is (str/includes? prompt "/home/joe/code"))
    (is (str/includes? prompt "other than the mission file"))
    (is (str/includes? prompt "not-testable is an acceptable answer"))
    (is (str/includes? prompt "p/stood"))))

(deftest evidence-failures-have-distinct-reasons
  (testing "mission evidence"
    (is (= [:evidence-is-the-mission]
           (reasons (testing-step/check-test-reply
                     cascade
                     (raw (entry 1 "p/stood" "stood" "/repo/mission.md"
                                 "The mission itself claims that the adapter is complete."))
                     opts)))))
  (testing "quote absent and evidence absent"
    (is (= [:quote-not-found :no-evidence]
           (reasons (testing-step/check-test-reply
                     cascade
                     (raw (entry 1 "p/stood" "stood" "/repo/stood.clj"
                                 "This changed quotation is nowhere in the evidence file.")
                          (entry 2 "p/refuted" "refuted" nil nil))
                     opts)))))
  (testing "normalised path escapes root"
    (is (= [:path-outside-roots]
           (reasons (testing-step/check-test-reply
                     cascade
                     (raw (entry 1 "p/stood" "stood" "/home/joe/code/../.ssh/x"
                                 "A quotation that is sufficiently long.")) opts)))))
  (testing "not a cascade node"
    (is (= [:not-a-node]
           (reasons (testing-step/check-test-reply
                     cascade
                     (raw (entry 1 "p/other" "stood" "/repo/stood.clj"
                                 (files "/repo/stood.clj"))) opts))))))

(deftest remaining-entry-failures-and-unparseable-reply
  (let [base (entry 1 "p/stood" "stood" "/repo/stood.clj" (files "/repo/stood.clj"))]
    (is (= [:duplicate]
           (reasons (testing-step/check-test-reply cascade (raw base base) opts))))
    (doseq [[entry reason]
            [[(assoc base :row 2 :pattern "p/refuted" :outcome "maybe") :unknown-outcome]
             [(assoc base :row 3 :pattern "p/unknown"
                     :evidence [{:path "/repo/short.clj" :quote "tiny quote"}]) :quote-too-short]
             [(assoc base :row 2 :pattern "p/refuted"
                     :evidence [{:path "/repo/missing.clj"
                                 :quote "A quotation that is sufficiently long."}]) :file-unreadable]
             [{:row 3 :pattern "p/unknown" :outcome "not-testable" :reason " "} :no-reason]]]
      (is (= [reason]
             (reasons (testing-step/check-test-reply cascade (raw entry) opts))))))
  (is (= {:kept [] :dropped [] :status :unparseable}
         (testing-step/check-test-reply cascade "not json" opts))))

(deftest valid-outcomes-and-history
  (let [stood (entry 1 "p/stood" "stood" "/repo/stood.clj" (files "/repo/stood.clj"))
        refuted (entry 2 "p/refuted" "refuted" "/repo/refuted.clj" (files "/repo/refuted.clj"))
        unknown {:row 3 :pattern "p/unknown" :outcome "not-testable"
                 :observation "No observation can settle it." :evidence []
                 :reason "The proposed condition has no repository trace."}
        checked (testing-step/check-test-reply cascade (raw stood refuted unknown) opts)
        history (testing-step/test-history [checked])]
    (is (= 3 (count (:kept checked))))
    (is (every? #(re-matches #"[0-9a-f]{64}" %)
                (map (comp :sha256 first :evidence) (take 2 (:kept checked)))))
    (is (= {"p/stood" {:stood 1 :refuted 0}
            "p/refuted" {:stood 0 :refuted 1}}
           history))
    (is (not (contains? history "p/unknown")))))

(defn score-node [row pattern]
  {:row row :pattern pattern :judgement "strong"})

(defn score-cascade [id node]
  {:id id :wants [(:row node)] :nodes [node] :joins []})

(defn by-id [result]
  (into {} (map (juxt :cascade-id identity)) result))

(deftest checked-history-moves-cascade-scores-in-opposite-directions
  (let [want-cascades {:schema :wm/want-cascades-v1 :target "M" :mission-sha256 "m"
                       :cascades [(score-cascade "stood" (score-node 1 "p/stood"))
                                  (score-cascade "refuted" (score-node 2 "p/refuted"))]}
        checked (testing-step/check-test-reply
                 cascade
                 (raw (entry 1 "p/stood" "stood" "/repo/stood.clj" (files "/repo/stood.clj"))
                      (entry 2 "p/refuted" "refuted" "/repo/refuted.clj" (files "/repo/refuted.clj")))
                 opts)
        before (by-id (scoring/compare-cascades want-cascades {} {}))
        after (by-id (scoring/compare-cascades
                      want-cascades (testing-step/test-history [checked]) {}))]
    (is (< (get-in after ["stood" :G-efe]) (get-in before ["stood" :G-efe]))
        "stood history makes the regularity more likely to produce acceptance")
    (is (> (get-in after ["refuted" :G-efe]) (get-in before ["refuted" :G-efe]))
        "refuted history makes acceptance less likely")))
