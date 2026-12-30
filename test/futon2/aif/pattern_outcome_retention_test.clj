(ns futon2.aif.pattern-outcome-retention-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.pattern-observation :as pattern-observation]
            [futon2.aif.token-outcome :as token-outcome]))

(def fixture
  (edn/read-string
   (slurp "test/resources/wm/retained-25e24-pattern-fold-projection.edn")))
(def after (:after fixture))
(def before "68120423443eab3243c400563cc9c66f45fea6e7")
(def source {:record-path "003-construction.edn"
             :record-sha256 (apply str (repeat 64 "a"))})

(defn supplied []
  (pattern-observation/supply
   {:prediction (:prediction fixture)
    :fold-conditions (:fold-conditions fixture)
    :revision {:repo "futon5a" :sha after}
    :source source}))

(deftest compares-supplied-attempt-observations
  (let [supplied (supplied)
        comparison (token-outcome/compare-supplied-outcomes
                    (:prediction fixture) supplied after)]
    (is (= :compared (:status comparison)))
    (is (= 2 (count (:tokens comparison))))
    (is (every? #(= [:observation-missing
                     :completion-check-not-executable
                     {:status :missing :kind :completion-check-not-executable}]
                    ((juxt :verdict :reason :observed) %))
                (:tokens comparison)))
    (is (= (:rows supplied) (mapv :measurement (:tokens comparison))))
    (is (not-any? #(and (vector? (:token %))
                        (keyword? (second (:token %)))
                        (.startsWith (name (second (:token %))) "hole/"))
                  (:tokens comparison)))))

(deftest supplied-revision-must-match-comparison-revision
  (let [comparison (token-outcome/compare-supplied-outcomes
                    (:prediction fixture) (supplied) before)]
    (is (every? #(= [:observation-missing :artifact-revision-mismatch]
                    ((juxt :verdict :reason) %))
                (:tokens comparison)))))

(deftest boolean-supplied-row-produces-a-verdict
  (let [s (supplied)
        zero ["gauntlet/world-is-hypergraph" 0]
        s (update s :rows
                  (fn [rows]
                    (mapv #(if (= zero (:occurrence %))
                             (assoc % :observed true)
                             %)
                          rows)))
        comparison (token-outcome/compare-supplied-outcomes
                    (:prediction fixture) s after)]
    (is (= :predicted-and-observed
           (:verdict (first (:tokens comparison)))))
    (is (= :observation-missing
           (:verdict (second (:tokens comparison)))))))

(deftest mission-prediction-is-refused-in-pattern-domain
  (let [prediction {:schema :wm/token-outcome-prediction-v1 :status :frozen
                    :target "M-war-machine-wiring"
                    :wanted [{:token ["M-war-machine-wiring" :hole/h3b6587f68a09]
                              :predicted 1}]}
        supplied (pattern-observation/supply
                  {:prediction prediction :fold-conditions []
                   :revision {:repo "futon5a" :sha after} :source source})
        comparison (token-outcome/compare-supplied-outcomes prediction supplied after)]
    (is (= :not-applicable (:status supplied)))
    (is (= [:refused :prediction-not-pattern-domain]
           ((juxt :status :reason) comparison)))
    (is (= supplied (:supplied comparison)))))
