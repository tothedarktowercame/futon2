(ns futon2.aif.flight-runner-test
  "A refused observation is unknown."
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.flight-runner :as fr]))

(def target "M-test")

(deftest observe-fn-reads-refusals-as-unknown
  (let [of (fr/observe-fn (fn [locs]
                            (is (= #{:a :b :c} (set (keys locs))))
                            {:observed #{:a} :results {:a {} :b {}} :refused {:c {:status :missing}}}))]
    (is (= {:a true :b false :c :unknown}
           (of target {:a {:class :C4} :b {:class :C4} :c {:class :C9}})))))
