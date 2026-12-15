(ns futon2.aif.kinds.lean-bridge-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.kinds.lean-bridge :as bridge]))

(def path "holes/labs/wm-contract/tight-informative-fixture-v1.edn")

(deftest frozen-lean-informative-example-agrees
  (let [r (bridge/check-fixture path)]
    (is (:valid? r) (pr-str (:clauses r)))
    (is (every? true? (vals (:clauses r))))))

(deftest authority-or-value-drift-is-caught
  (let [fixture (edn/read-string (slurp path))
        changed (assoc-in fixture [:expected :posterior] [0 1])
        tmp (java.io.File/createTempFile "wm-lean-drift" ".edn")]
    (spit tmp (pr-str changed))
    (is (false? (:valid? (bridge/check-fixture (.getPath tmp)))))
    (is (false? (get-in (bridge/check-fixture (.getPath tmp)) [:clauses :posterior])))))
