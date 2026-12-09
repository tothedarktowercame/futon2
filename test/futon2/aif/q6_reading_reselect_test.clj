(ns futon2.aif.q6-reading-reselect-test
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [futon2.aif.previous-run :as previous]
            [futon2.test-support.runner-fixture :as fixture]
            [futon2.aif.hermetic-repair-fixture :as hermetic]))
(use-fixtures :once fixture/with-hermetic-traces hermetic/with-hermetic-stores)
(defn retained []
  (edn/read-string (slurp (io/resource "fixtures/q6-reselection/preview.edn"))))
;; S6 piece 2: frozen-click51-q6-uses-production-judge-and-existing-reselection
;; and no-reduced-field-keeps-exclusions-and-typed-absence pinned the judge
;; (selection-judge, reselect-q6-refusal) and are deleted with it.

(deftest changed-digest-does-not-exclude-the-target-on-a-later-click
  ;; S6 piece 2: re-pointed. It also ran reselect-q6-refusal with a stand-in
  ;; judge; that function is gone with the judge. What stays: previous-run's
  ;; exclusion decision on the retained click-51 predecessor.
  (let [{:keys [predecessor decision]} (retained)
        digest (get-in decision [:selection-certificate :q6 :input-digest])
        unchanged (#'previous/decide-exclusion predecessor digest)
        changed (#'previous/decide-exclusion predecessor (str digest "-changed"))]
    (is (= :excluded (:status unchanged)))
    (is (= :selection-inputs-changed (:reason changed)))))
