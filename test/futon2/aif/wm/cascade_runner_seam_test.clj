(ns futon2.aif.wm.cascade-runner-seam-test
  "Selected-entry reading-pin control."
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runtime]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.interpretation-evidence :as evidence]
            [futon2.aif.learning-trial-ledger :as ledger]
            [futon2.aif.wm.reading-family-decision-test :as rfd]
            [futon2.test-support.runner-fixture :as fixture])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)
(use-fixtures :each
  (fn [run]
    (binding [runner/*wm-status-reporting?* false]
      (with-redefs [ledger/default-root
                    (.getPath (.toFile (Files/createTempDirectory
                                        "seam-ledger-"
                                        (make-array FileAttribute 0))))]
        (run)))))

(def square-fixture
  (edn/read-string (slurp "test/fixtures/three-halves-square/publication-cadence.edn")))

(defn- sha [c] (apply str (repeat 64 c)))

(def px "p/x")
(def py "p/y")

(defn- hex [x] (evidence/value-digest x))

;; occurrence ids the reading route can produce for a reading of [p/x p/y]:
;; alternatives mode forks per fragment, overlap joins both on fragment 0/1
(def occ-x0 [px 0])
(def occ-y1 [py 1])

(defn- reading-with-square [oid]
  {:reading-record-id (str "M-current:" (pr-str oid))
   :span {:start 0 :end 2 :text "fixture excerpt"}
   :source-text-digest (hex [:excerpt])
   :analysis-digest (hex [:analysis])
   :source-sha256 (sha "a")
   :square square-fixture})

(def square-readings
  {occ-x0 (reading-with-square occ-x0)
   occ-y1 (reading-with-square occ-y1)})

(defn- judgement-for [decision]
  {:decision decision :belief {} :belief-pre {} :observation {} :free-energy {}
   :prediction-errors {} :precision-state {} :micro-step-trace [] :mode :maintain})

(deftest selected-entry-retains-the-ranked-reading-pin
  (let [fx (@#'rfd/fixture [px py])
        decision (:decision (#'rfd/decide
                             fx [(get-in fx [:rows :current])]
                             {"M-current" 1}
                             {:bind-cascade-identity
                              {:readings (fn [_] square-readings)}}))
        entry (#'runner/selected-entry (judgement-for decision))]
    (is (= (get-in decision [:selection-certificate :selected-reading-pin])
           (:reading-pin entry)))
    (is (= (get-in decision [:selection-certificate :selected-canonical-cascade])
           (:canonical-cascade entry)))
    (is (= (get-in decision [:action :cascade-digest])
           (get-in entry [:canonical-cascade :digest])))
    (is (every? string? (vals (:reading-pin entry))))
    (is (= (:action decision) (:action entry)))))
