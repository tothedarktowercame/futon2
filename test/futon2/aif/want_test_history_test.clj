(ns futon2.aif.want-test-history-test
  "PC-R2' b0-5: the acceptance score's test history reaches after-selection
   with its source named: counts from checked want-cascade-testing records
   when given, otherwise a typed absence (the scorer then reads every pattern
   at the Beta(1,1) prior). Records: the first two of the general run's
   storage/cascade-live/concern-graphs/general-run/tests-f9d301ce3c75d76c.edn."
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.want-cascade-testing :as want-testing]))

(def records (edn/read-string (slurp "test/resources/wm/want-test-history/records.edn")))

(deftest no-records-is-a-typed-absence
  (let [out (runner/want-test-history {})]
    (is (= {} (:test-history out)))
    (is (= {:status :absent :reason :no-test-record-source :prior :beta-1-1}
           (:test-history-source out)))))

(deftest a-caller-supplied-map-without-records-is-not-taken-as-evidence
  (is (= :absent (get-in (runner/want-test-history {:test-history {"p/x" {:stood 9 :refuted 0}}})
                         [:test-history-source :status]))))

(deftest records-give-counts-and-are-named
  (let [out (runner/want-test-history {:test-history-records records})]
    (is (seq (:test-history out)))
    (is (= (want-testing/test-history records) (:test-history out)))
    (is (= :present (get-in out [:test-history-source :status])))
    (is (= 2 (get-in out [:test-history-source :records])))
    (is (= 2 (count (set (get-in out [:test-history-source :record-sha256s])))))))

(defn- outer-selection []
  (let [base {:cascade-id "outer/c1" :cascade-digest "outer-digest"
              :chosen-class {:id "chosen"} :selection {:selected {:target "M-test"}}}]
    (assoc base
           :selected-source {:path "/x/M-test.md" :sha256 "s"}
           :run-id "run-A" :completed-at "2026-12-07T18:00:00Z"
           :enactment {:mode :implementation :outer-cascade-id "outer/c1"
                       :selection-sha (outer-select/enactment-selection-sha base)})))

(deftest after-selection-receives-the-history-the-runner-computed
  (let [seen (atom nil)]
    (with-redefs [runner/want-mission-inputs (fn [_ _] {})
                  runner/want-recruitment-inputs (fn [_] {})
                  runner/want-authoring-inputs (fn [_] {})]
      (try (runner/run-want-selection
            {:test-history-records records
             :test-history {"caller/supplied" {:stood 9 :refuted 0}}
             :want-execution-fn (fn [opts _] (reset! seen opts) {:refusal {:kind :stop}})}
            (outer-selection))
           (catch clojure.lang.ExceptionInfo _ nil)))
    (is (= (want-testing/test-history records) (:test-history @seen)))
    (is (= :present (get-in @seen [:test-history-source :status])))))
