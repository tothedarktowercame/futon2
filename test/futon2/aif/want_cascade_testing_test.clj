(ns futon2.aif.want-cascade-testing-test
  (:require [cheshire.core :as json]
            [clojure.test :refer [deftest is testing]]
            [clojure.string :as str]
            [futon2.aif.want-cascade-scoring :as scoring]
            [futon2.aif.want-cascade-testing :as testing-step]))

(def cascade
  {:id "M#1+2+3"
   :nodes [{:row 1 :row-id "M#r1" :pattern "p/stood" :test "Look for an implemented adapter."}
           {:row 2 :row-id "M#r2" :pattern "p/refuted" :test "Look for a missing boundary."}
           {:row 3 :row-id "M#r3" :pattern "p/unknown" :test "Look for an external observation."}]})

(def files
  {"/repo/stood.clj" "The implemented adapter is present and exercised by an integration test."
   "/repo/refuted.clj" "The required boundary remains explicitly absent from this implementation."
   "/repo/short.clj" "tiny quote and surrounding material"
   "/repo/mission.md" "The mission itself claims that the adapter is complete."
   "/repo/copy-of-mission.md" "A note. The mission itself claims that the adapter is complete. End."})

(def opts
  {:mission-path "/repo/mission.md"
   :allowed-roots ["/repo"]
   :read-file #(if-let [text (get files %)] text (throw (ex-info "missing" {})))})

(defn raw [& entries]
  (json/generate-string {:tests entries}))

(defn row-id [row] (str "M#r" row))

(defn entry
  "A reply entry for the node at ROW, named by its row-id, whose two
   observations give OUTCOME: stood as in effect with the predicted trouble
   not seen, refuted as in effect with it seen."
  [row pattern outcome path quote]
  {:row-id (row-id row) :pattern pattern
   :in-effect "yes" :predicted ({"stood" "not-seen" "refuted" "seen"} outcome)
   :observation "Observed it."
   :evidence (if path [{:path path :quote quote}] [])})

(defn reasons [checked]
  (mapv :reason (:dropped checked)))

(deftest prompt-requires-external-evidence-and-allows-not-testable
  (let [prompt (testing-step/test-prompt "M" cascade)]
    (is (str/includes? prompt "/home/joe/code"))
    (is (str/includes? prompt "other than the mission file"))
    (is (str/includes? prompt "unknown is an acceptable answer"))
    (is (str/includes? prompt "Do not decide whether the test passed"))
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
            [[(assoc base :row-id "M#r2" :pattern "p/refuted" :in-effect "maybe") :unknown-outcome]
             [(assoc base :row-id "M#r3" :pattern "p/unknown"
                     :evidence [{:path "/repo/short.clj" :quote "tiny quote"}]) :quote-too-short]
             [(assoc base :row-id "M#r2" :pattern "p/refuted"
                     :evidence [{:path "/repo/missing.clj"
                                 :quote "A quotation that is sufficiently long."}]) :file-unreadable]
             [{:row-id "M#r3" :pattern "p/unknown" :in-effect "unknown" :predicted "seen" :reason " "} :no-reason]]]
      (is (= [reason]
             (reasons (testing-step/check-test-reply cascade (raw entry) opts))))))
  (is (= {:kept [] :dropped [] :status :unparseable}
         (testing-step/check-test-reply cascade "not json" opts))))

(deftest valid-outcomes-and-history
  (let [stood (entry 1 "p/stood" "stood" "/repo/stood.clj" (files "/repo/stood.clj"))
        refuted (entry 2 "p/refuted" "refuted" "/repo/refuted.clj" (files "/repo/refuted.clj"))
        unknown {:row-id "M#r3" :pattern "p/unknown" :in-effect "no" :predicted "unknown"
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

(deftest evidence-that-is-the-mission-by-another-route-is-refused
  (testing "a different file repeating the mission's wording"
    (is (= [:quote-is-in-the-mission]
           (reasons (testing-step/check-test-reply
                     cascade
                     (raw (entry 1 "p/stood" "stood" "/repo/copy-of-mission.md"
                                 "The mission itself claims that the adapter is complete."))
                     opts)))))
  (testing "a path that leaves the allowed root with .."
    (is (= [:path-outside-roots]
           (reasons (testing-step/check-test-reply
                     cascade
                     (raw (entry 1 "p/stood" "stood" "/repo/../etc/stood.clj"
                                 "A quotation that is sufficiently long.")) opts)))))
  (testing "the mission path written with .. is still the mission"
    (is (= [:evidence-is-the-mission]
           (reasons (testing-step/check-test-reply
                     cascade
                     (raw (entry 1 "p/stood" "stood" "/repo/sub/../mission.md"
                                 "The mission itself claims that the adapter is complete."))
                     opts)))))
  (testing "a symbolic link under the root that points at the mission file, on real files"
    (let [dir (java.nio.file.Files/createTempDirectory "wct" (make-array java.nio.file.attribute.FileAttribute 0))
          mission (.resolve dir "mission.md")
          link (.resolve dir "evidence.md")
          outside (java.nio.file.Files/createTempFile "wct-outside" ".md" (make-array java.nio.file.attribute.FileAttribute 0))
          link2 (.resolve dir "elsewhere.md")]
      (spit (str mission) "The mission text says the adapter is finished and tested.")
      (spit (str outside) "A file outside the root that says something long enough.")
      (java.nio.file.Files/createSymbolicLink link mission (make-array java.nio.file.attribute.FileAttribute 0))
      (java.nio.file.Files/createSymbolicLink link2 outside (make-array java.nio.file.attribute.FileAttribute 0))
      (is (= [:evidence-is-the-mission :path-outside-roots]
             (reasons (testing-step/check-test-reply
                       cascade
                       (raw (entry 1 "p/stood" "stood" (str link)
                                   "The mission text says the adapter is finished and tested.")
                            (entry 2 "p/refuted" "refuted" (str link2)
                                   "A file outside the root that says something long enough."))
                       {:mission-path (str mission) :allowed-roots [(str dir)]})))))))

(deftest outcome-is-derived-from-the-two-observations
  ;; The pilot fault: a regularity not built yet, with the trouble its test
  ;; sentence predicts present, was recorded as refuted. It stands.
  (is (= "stood" (testing-step/outcome-of {:in-effect "no" :predicted "seen"})))
  (is (= "stood" (testing-step/outcome-of {:in-effect "yes" :predicted "not-seen"})))
  (is (= "refuted" (testing-step/outcome-of {:in-effect "yes" :predicted "seen"})))
  (is (= "not-testable" (testing-step/outcome-of {:in-effect "no" :predicted "not-seen"}))
      "not built and nothing seen is no occasion, not a refutation")
  (is (= "not-testable" (testing-step/outcome-of {:in-effect "unknown" :predicted "seen"})))
  (is (= "not-testable" (testing-step/outcome-of {:in-effect "no" :predicted "unknown"})))
  (is (nil? (testing-step/outcome-of {:in-effect "no"})))
  (is (nil? (testing-step/outcome-of {:outcome "stood"}))))

(deftest a-reader-written-outcome-is-not-used
  (let [not-built (assoc (entry 1 "p/stood" "stood" "/repo/stood.clj" (files "/repo/stood.clj"))
                         :in-effect "no" :predicted "seen" :outcome "refuted")
        old-style {:row-id "M#r2" :pattern "p/refuted" :outcome "refuted" :observation "x"
                   :evidence [{:path "/repo/refuted.clj" :quote (files "/repo/refuted.clj")}]}
        checked (testing-step/check-test-reply cascade (raw not-built old-style) opts)]
    (is (= ["stood"] (mapv :outcome (:kept checked))))
    (is (= [:unknown-outcome] (reasons checked)))
    (is (= {"p/stood" {:stood 1 :refuted 0}} (testing-step/test-history [checked])))))

(deftest an-outside-path-is-not-counted-but-a-missing-quote-drops-the-entry
  (let [good {:path "/repo/stood.clj" :quote (files "/repo/stood.clj")}
        outside {:path "/elsewhere/notes.md" :quote "A quotation that is sufficiently long."}
        missing {:path "/repo/stood.clj" :quote "This sentence is not in the file at all."}
        base (entry 1 "p/stood" "stood" nil nil)
        kept (testing-step/check-test-reply cascade (raw (assoc base :evidence [good outside])) opts)]
    (is (= [1] (mapv :evidence-not-counted (:kept kept))))
    (is (= ["/repo/stood.clj"] (mapv :path (:evidence (first (:kept kept))))))
    (is (= [:path-outside-roots]
           (reasons (testing-step/check-test-reply cascade (raw (assoc base :evidence [outside])) opts))))
    (is (= [:quote-not-found]
           (reasons (testing-step/check-test-reply cascade (raw (assoc base :evidence [good missing])) opts))))))

(deftest the-prompt-names-each-node-by-row-id-and-gives-its-line
  (let [prompt (testing-step/test-prompt "M" cascade "/repo/mission.md")
        inputs (json/parse-string (subs prompt (+ (str/index-of prompt "TEST INPUTS (JSON):\n")
                                                  (count "TEST INPUTS (JSON):\n")))
                                  true)]
    (is (= [{:row-id "M#r1" :line 1 :pattern "p/stood" :test "Look for an implemented adapter."}
            {:row-id "M#r2" :line 2 :pattern "p/refuted" :test "Look for a missing boundary."}
            {:row-id "M#r3" :line 3 :pattern "p/unknown" :test "Look for an external observation."}]
           (:nodes inputs)))
    (is (str/includes? prompt "{\"tests\":[{\"row-id\":\"...\",\"pattern\""))
    (is (not (str/includes? prompt "\"row\":N")))
    (is (str/includes? prompt "Copy each node's row-id back unchanged"))))

(defn- one-line-lower [c]
  (update c :nodes (partial mapv #(update % :row inc))))

(deftest a-reply-by-row-id-is-kept-the-same-for-the-cascade-one-line-lower
  (let [reply (raw (entry 1 "p/stood" "stood" "/repo/stood.clj" (files "/repo/stood.clj"))
                   (entry 2 "p/refuted" "refuted" "/repo/refuted.clj" (files "/repo/refuted.clj")))
        here (testing-step/check-test-reply cascade reply opts)
        lower (testing-step/check-test-reply (one-line-lower cascade) reply opts)]
    (is (= ["M#r1" "M#r2"] (mapv :row-id (:kept here))))
    (is (= [] (:dropped here)))
    (is (= here lower))))

(deftest a-reply-entry-naming-only-its-line-is-not-a-node
  (let [by-line (-> (entry 3 "p/unknown" "stood" "/repo/stood.clj" (files "/repo/stood.clj"))
                    (dissoc :row-id)
                    (assoc :row 3))
        checked (testing-step/check-test-reply cascade (raw by-line) opts)]
    (is (= [] (:kept checked)))
    (is (= [:not-a-node] (reasons checked)))))

(def stored-record
  {:cascade-id "M#1+2+3" :raw-sha256 (apply str (repeat 64 "a"))
   :kept [{:row-id "M#r1" :pattern "p/stood" :outcome "stood"
           :evidence [{:path "/repo/stood.clj" :quote "The implemented adapter is present"
                       :sha256 (apply str (repeat 64 "b"))}]}]})

(deftest stored-entries-name-their-row-by-row-id-or-are-old-form
  (is (nil? (testing-step/record-defect stored-record)) "new form")
  (is (nil? (testing-step/record-defect
             (update-in stored-record [:kept 0] #(-> % (dissoc :row-id) (assoc :row 76)))))
      "old form: integer :row, no :row-id")
  (is (= {:reason :entry-shape :entry 0}
         (testing-step/record-defect (update-in stored-record [:kept 0] dissoc :row-id)))
      "neither")
  (is (= {:reason :entry-shape :entry 0}
         (testing-step/record-defect (assoc-in stored-record [:kept 0 :row-id] 3)))
      "a row-id that is not a string"))
