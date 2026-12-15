(ns futon2.aif.kinds.migration-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.kinds.migration :as migration]))

(def complete
  {:run/id "legacy-12" :run-pin "sha-run" :ending :abstained :stage :selection
   :lower-stopped-estimate [1/2 1/2] :lower-checker-receipt {:sha256 "lower"}
   :roster-pin "roster" :enacted-binding-pin "binding"
   :recomputed-smoothing [[1/2 1/2]] :stop-test-value 1/2})

(deftest fully-evidenced-legacy-record-is-eligible-not-silently-installed
  (let [r (migration/classify complete)]
    (is (= :eligible (:status r)))
    (is (= :eligible (get-in r [:receipt :outcome])))
    (is (string? (get-in r [:receipt :evidence-digest])))))

(deftest gaps-are-absent-not-zero-or-invented
  (let [r (migration/classify (dissoc complete :lower-stopped-estimate
                                      :enacted-binding-pin :stop-test-value))]
    (is (= :unreplayable (:status r)))
    (is (= #{:lower-stopped-estimate :enacted-binding-pin :stop-test-value}
           (set (:missing r))))
    (is (not (contains? r :derived-record)))))
