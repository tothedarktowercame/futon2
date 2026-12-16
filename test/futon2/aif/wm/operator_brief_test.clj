(ns futon2.aif.wm.operator-brief-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.operator-brief :as sut]))

(def decision-path
  "holes/missions/M-run-produces-its-own-brief/run-decisions.edn")
(def state-path
  "holes/missions/M-run-produces-its-own-brief/run-build-state.edn")

(deftest named-surface-presents-both-run-owned-halves
  (let [result (sut/produce decision-path state-path)]
    (is (= :wm/operator-brief-v1 (:schema result)))
    (is (= "run-2026-12-16-439fd9c3" (:occasion/id result)))
    (is (.contains (:text result) "# Run brief — decisions"))
    (is (.contains (:text result) "## Qualified build state"))
    (is (.contains (:text result) "basis:"))))

(deftest surface-refuses-to-combine-different-runs
  (let [state (read-string (slurp state-path))
        file (java.io.File/createTempFile "other-run" ".edn")]
    (try
      (spit file (pr-str (assoc state :occasion/id "other-run")))
      (let [result (sut/produce decision-path (.getPath file))]
        (is (= :occasion-mismatch (:kind result)))
        (is (= "run-2026-12-16-439fd9c3" (:decision-occasion result)))
        (is (= "other-run" (:build-state-occasion result))))
      (finally (.delete file)))))
