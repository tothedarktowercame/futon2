(ns futon2.aif.want-test-history-test
  "PC-R2' b0-5: the acceptance score's test history reaches after-selection
   with its source named: counts from checked want-cascade-testing records
   when given, otherwise a typed absence (the scorer then reads every pattern
   at the Beta(1,1) prior). Records are folded by pattern-belief (newest job
   per trial). Fixtures, copied verbatim (sources and sha256 in each file's
   header): records.edn holds records 0 and 11 of general-run
   tests-1bfa165bb0aaa257.edn (observed entries); reader-chosen-record.edn
   holds record 0 of tests-f9d301ce3c75d76c.edn (reader-chosen entries), the
   old fixture's first record."
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.pattern-belief :as pattern-belief]
            [futon2.aif.want-cascade-testing :as want-testing]))

(def records (edn/read-string (slurp "test/resources/wm/want-test-history/records.edn")))
(def reader-chosen-record
  (edn/read-string (slurp "test/resources/wm/want-test-history/reader-chosen-record.edn")))

(def folded
  "The history the runner must give for RECORDS: the pattern-belief fold."
  (pattern-belief/history (pattern-belief/advance pattern-belief/empty-state records)))

(defn- refusal-of [opts]
  (try (runner/want-test-history opts)
       nil
       (catch clojure.lang.ExceptionInfo e (ex-data e))))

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
    ;; changed assertions (item 7 step 1): was (seq ...) and equality with the
    ;; flat want-testing/test-history over the reader-chosen fixtures; now the
    ;; counts printed from the observed fixtures, and equality with the
    ;; pattern-belief fold.
    (is (= {"snatch/mark-without-force" {:stood 1 :refuted 0}
            "war-room/wr-6-daily-scan-is-depositing-heartbeat" {:stood 1 :refuted 0}
            "apparatus/derived-views-cached-by-sidecar" {:stood 0 :refuted 1}
            "futon-theory/micro-suite-from-prelim-problems" {:stood 1 :refuted 0}}
           (:test-history out)))
    (is (= folded (:test-history out)))
    (is (= :present (get-in out [:test-history-source :status])))
    (is (= 2 (get-in out [:test-history-source :records])))
    (is (= 2 (count (set (get-in out [:test-history-source :record-sha256s])))))
    (is (= {:at-test-time 'futon2.aif.want-cascade-testing/check-test-reply
            :here 'futon2.aif.want-cascade-testing/record-defect
            :quotes-reread? false}
           (get-in out [:test-history-source :checked-by])))
    (is (= 'futon2.aif.pattern-belief/advance (get-in out [:test-history-source :folded-by])))
    (is (= 4 (get-in out [:test-history-source :trials])))))

(deftest no-records-absence-is-unchanged
  (is (= {:test-history {}
          :test-history-source {:status :absent :reason :no-test-record-source :prior :beta-1-1}}
         (runner/want-test-history {})))
  (is (= (pr-str {:test-history {}
                  :test-history-source {:status :absent :reason :no-test-record-source
                                        :prior :beta-1-1}})
         (pr-str (runner/want-test-history {:test-history-records []})))))

(deftest a-duplicate-trial-counts-once-newest-wins
  ;; Derived from fixture record 0: the same trial again under a later job, with
  ;; the observation flipped (in-effect "no", predicted "seen" is stood; "yes",
  ;; "seen" is refuted). The flat fold would count the pattern twice.
  (let [older (first records)
        newer (-> older
                  (assoc :job-id "invoke-1796335592316-39218-newer")
                  (assoc-in [:kept 0 :in-effect] "yes")
                  (assoc-in [:kept 0 :outcome] "refuted"))
        pattern (get-in older [:kept 0 :pattern])]
    (testing "the two records are one trial for this pattern"
      (is (= [(:target older) (get-in older [:kept 0 :row]) pattern]
             [(:target newer) (get-in newer [:kept 0 :row]) pattern])))
    (doseq [order [[older newer] [newer older]]]
      (let [out (runner/want-test-history {:test-history-records order})]
        (is (= {:stood 0 :refuted 1} (get (:test-history out) pattern)))
        (is (= 2 (get-in out [:test-history-source :trials])))))))

(deftest a-record-without-job-time-refuses-typed
  (let [d (refusal-of {:test-history-records [(first records)
                                              (assoc (second records) :job-id "no-time")]})]
    (is (= :want-execution/test-record-invalid (:failure-kind d)))
    (is (= :record-without-job-time (:reason d)))))

(deftest a-reader-chosen-record-refuses-typed
  (let [d (refusal-of {:test-history-records [(first records) reader-chosen-record]})]
    (is (nil? (want-testing/record-defect reader-chosen-record))
        "the record passes record-defect; the fold refuses it")
    (is (= :want-execution/test-record-invalid (:failure-kind d)))
    (is (= :entry-outcome-without-observation (:reason d)))))

(deftest record-digests-do-not-depend-on-map-order
  (let [r (first records)
        reordered (into (sorted-map-by #(compare (str %2) (str %1))) r)
        sha #(first (get-in (runner/want-test-history {:test-history-records [%]})
                            [:test-history-source :record-sha256s]))]
    (is (not= (pr-str r) (pr-str reordered)))
    (is (= (sha r) (sha (into {} reordered))))
    (is (re-matches #"[0-9a-f]{64}" (sha r)))))

(deftest a-record-that-fails-the-check-is-refused-and-not-counted
  (doseq [[label bad expected]
          [["outcome" (assoc-in (first records) [:kept 0 :outcome] "maybe") :unknown-outcome]
           ["evidence" (assoc-in (first records) [:kept 0 :evidence] []) :no-evidence]
           ["short quote" (assoc-in (first records) [:kept 0 :evidence 0 :quote] "x") :evidence-shape]
           ["relative path" (assoc-in (first records) [:kept 0 :evidence 0 :path] "rel/p.py") :evidence-shape]
           ["raw sha" (dissoc (first records) :raw-sha256) :no-raw-sha256]]]
    (let [d (try (runner/want-test-history {:test-history-records [(second records) bad]})
                 nil
                 (catch clojure.lang.ExceptionInfo e (ex-data e)))]
      (is (= :want-execution/test-record-invalid (:failure-kind d)) label)
      (is (= expected (:reason d)) label)
      (is (= 1 (:record d)) label)))
  (is (= :present (get-in (runner/want-test-history {:test-history-records records})
                          [:test-history-source :status]))
      "the stored general-run records pass"))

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
    ;; changed assertion: was equality with the flat want-testing/test-history
    (is (= folded (:test-history @seen)))
    (is (= :present (get-in @seen [:test-history-source :status])))))
