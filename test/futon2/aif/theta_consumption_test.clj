(ns futon2.aif.theta-consumption-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.cascade-model-manifest :as manifest]
            [futon2.aif.cascade-policy :as policy]
            [futon2.aif.learning-trial-ledger :as ledger]))

(def target "M-live-theta-fixture")
(def pattern-id :test/live-pattern)
(def effect [target :mission/done])

(defn- with-ledger [f]
  (let [root (.toFile (java.nio.file.Files/createTempDirectory
                       "live-theta-" (make-array java.nio.file.attribute.FileAttribute 0)))]
    (try (f (.getPath root))
         (finally (doseq [file (reverse (file-seq root))]
                    (io/delete-file file true))))))

(deftest absent-live-trials-have-typed-default
  (with-ledger
    (fn [root]
      (let [theta (ledger/pattern-theta pattern-id root)]
        (is (contains? #{:default :no-recorded-trials} (:status theta)))
        (is (= 1 (:theta theta)))))))

(deftest recorded-live-success-is-consumed-by-rollout
  (with-ledger
    (fn [root]
      (ledger/record!
       root
       {:trials [{:status :admitted-at-attempt-grain
                  :deduplication {:identity "live-occurrence-1"}
                  :learning-family "live-fixture-family"
                  :effect effect
                  :selected-cascade
                  {:precedence [{:id pattern-id :produces #{effect}}]}
                  :after-observation true}]})
      (let [theta (ledger/pattern-theta pattern-id root)
            step (-> (policy/token-interpretation
                      pattern-id
                      {:guard {:needs #{[target :mission/stated]}
                               :forbids #{effect}}
                       :produces #{effect}})
                     (assoc :target target :theta (:theta theta)))
            q0 {#{[target :mission/stated]} 1}
            rollout (manifest/rollout (constantly [step]) q0 1)]
        (is (= :recorded-trials (:status theta)))
        (is (= 3/4 (:theta theta)))
        (is (= ["live-occurrence-1"] (:identities theta)))
        (is (not= q0 (:belief rollout)))))))
