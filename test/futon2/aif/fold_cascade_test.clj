(ns futon2.aif.fold-cascade-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.fold :as fold]
            [futon2.aif.fold-cascade :as cascade]
            [futon2.aif.fold-classical :as classical]
            [futon2.aif.full-loop-runner :as runner]))

(defn- recorded-entry [name]
  (:selected-entry
   (edn/read-string
    (slurp (str "test/fixtures/cascade-fold-repair/" name ".edn")))))

(defn- construct [entry]
  (cascade/realize (runner/construct-for-decision entry)))

(deftest receipts-and-transitions-cannot-be-fabricated
  (let [entry (recorded-entry "compliance")
        id (get-in entry [:action :precedence 0 :id])]
    (doseq [[bad blocker]
            [[(assoc-in entry [:action :interpretation-receipts id :source :sha256]
                        (apply str (repeat 64 "0")))
              :interpretation-source-unverified]
             [(assoc-in entry [:action :precedence 0 :transition :produces] #{})
              :transition-unverified]
             [(assoc-in entry [:action :precedence 0 :guard :operator] :or)
              :no-observable-guard]]]
      (let [out (construct bad)]
        (is (empty? (get-in out [:wiring :boxes])))
        (is (= 1 (count (:policy-holes out))))
        (is (some #{blocker} (get-in out [:policy-holes 0 :construction-blockers])))
        (is (nil? (:coverage-score-delta out)))))))

(deftest known-rule-still-needs-proof-fields
  (let [out (classical/classical-fold ["devmap-coherence/prototype-structure-checklist"] {})]
    (is (= 1 (count (get-in out [:wiring :boxes]))))
    (is (false? (:ok (fold/validate-fold-output-v1 out))))))

(deftest recorded-inputs-without-observation-locators-retain-holes
  (doseq [[name n] [["compliance" 1] ["expressions-of-interest" 3]]]
    (let [out (construct (recorded-entry name))]
      (is (empty? (get-in out [:wiring :boxes])))
      (is (= n (count (:policy-holes out))))
      (is (every? :guard-evidence (:policy-holes out)))
      (is (nil? (:coverage-score-delta out))))))

(deftest unparseable-and-empty-guards-never-form-unwitnessed-boxes
  (let [e (recorded-entry "compliance")
        good (get-in e [:action :precedence 0 :guard])
        guards [(assoc good :status :unknown)
                (assoc good :operator :or)
                (assoc good :clauses [])
                (assoc-in good [:clauses 0 :status] :unknown)
                (assoc-in good [:clauses 0 :present] [])
                nil
                (assoc good :clauses [{:status :interpreted :present #{} :absent #{}}])]]
    (doseq [guard guards]
      (let [out (construct (assoc-in e [:action :precedence 0 :guard] guard))]
        (is (= 0 (count (get-in out [:wiring :boxes]))))
        (is (= 1 (count (:policy-holes out))))
        (is (some #{:no-observable-guard}
                  (get-in out [:policy-holes 0 :construction-blockers])))
        (is (empty? (get-in out [:policy-holes 0 :guard-evidence])))
        (is (nil? (:coverage-score-delta out)))))))
