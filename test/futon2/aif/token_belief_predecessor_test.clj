(ns futon2.aif.token-belief-predecessor-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.cascade-habit-store :as habit]
            [futon2.aif.runner-record-fixture :as files]
            [futon2.aif.scoring-input-receipts :as receipts]
            [futon2.aif.token-belief-carry-test :as fixture]
            [futon2.aif.trace :as trace]
            [futon2.report.cascade-decision-test :as cascade-fixture]))

(defn decision [previous prior]
  (with-redefs [habit/default-path fixture/absent-habit-path]
    (:decision
     (#'cascade-fixture/decision
      (fixture/assembled)
      (assoc cascade-fixture/live-c-opts
             :cascade-habit-path fixture/absent-habit-path
             :prospective-token-carry prior
             :token-belief-predecessor-trace previous
             :token-belief-context {:occurrence-id "d-2b-fixture"})))))

(deftest changed-domain-initializes-fresh-without-remapping
  (let [d (decision nil nil)
        prior (get-in d [:selection-certificate :token-belief-stage :prospective-carry])
        changed (decision nil (update prior :universe conj [:elsewhere :new-token]))
        input (get-in changed [:selection-certificate :token-belief-input])]
    (is (= :carry-domain-changed (get-in input [:carry-admission :kind])))
    (is (= (:value (:initial-belief-receipt changed)) (:continuation-belief input)))
    (is (= (fixture/outcomes d) (fixture/outcomes changed)))))

(deftest refusal-survives-trace-and-read-time-validation
  (files/with-dir
   (fn [dir]
     (let [d (decision nil nil)
           path (trace/write-trace! {:decision d :belief {"entity" {:healthy 1}}}
                                   :dir (str dir))
           record (edn/read-string (slurp path))
           input-path [:decision :selection-certificate :token-belief-input]
           record (-> record
                      (assoc :habit-reads (receipts/habit-log [])
                             :habit-fold-snapshot (receipts/habit-fold-snapshot nil nil nil))
                      (assoc-in [:decision :selection-certificate :candidates] [])
                      ;; Both receipts are derived from the candidates just
                      ;; cleared, so the validator rightly refuses them; they
                      ;; have their own tests (improve-2a, improve-7a).
                      (update-in [:decision :selection-certificate]
                                 dissoc :focus-receipt :preference-audit))]
       (is (= (get-in d [:selection-certificate :token-belief-input]) (get-in record input-path)))
       (is (= :carry-no-predecessor (get-in record (into input-path [:carry-admission :kind]))))
       (is (= :valid (:status (receipts/validate-record record))))
       (is (= :invalid (:status (receipts/validate-record
                                (assoc-in record (conj input-path :continuation-belief) {#{} 1})))))))))
