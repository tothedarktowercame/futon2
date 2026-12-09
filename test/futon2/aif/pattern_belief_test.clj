(ns futon2.aif.pattern-belief-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.pattern-belief :as sut]
            [futon2.aif.want-cascade-testing :as wct]))

(def record-a
  {:target "M-a" :job-id "invoke-1000-a"
   :kept [{:row 10 :pattern "p/a" :in-effect "yes" :predicted "not-seen" :outcome "stood"}
          {:row 11 :pattern "p/b" :in-effect "yes" :predicted "seen" :outcome "refuted"}]})
(def record-b
  {:target "M-a" :job-id "invoke-2000-b"
   :kept [{:row 12 :pattern "p/a" :in-effect "yes" :predicted "seen" :outcome "refuted"}
          {:row 13 :pattern "p/c" :in-effect "no" :predicted "seen" :outcome "stood"}]})
(def not-testable
  {:target "M-a" :job-id "invoke-3000-c"
   :kept [{:row 14 :pattern "p/d" :in-effect "no" :predicted "not-seen"
           :outcome "not-testable"}]})

(deftest unrepeated-observed-records-match-existing-history
  (let [records [record-a record-b]]
    (is (= (wct/test-history records)
           (sut/history (sut/advance sut/empty-state records))))))

(deftest advance-is-idempotent-by-record-identity
  (let [once (sut/advance sut/empty-state [record-a record-b])]
    (is (= once (sut/advance once [record-a record-b])))))

(deftest advance-is-order-independent
  (let [ab (sut/advance sut/empty-state [record-a record-b])]
    (is (= ab (-> sut/empty-state (sut/advance [record-a]) (sut/advance [record-b]))))
    (is (= ab (-> sut/empty-state (sut/advance [record-b]) (sut/advance [record-a]))))))

(deftest non-counting-record-is-still-consumed
  (let [state (sut/advance sut/empty-state [not-testable])]
    (is (= {} (sut/history state)))
    (is (= 1 (count (:consumed state))))
    (is (= state (sut/advance state [not-testable])))))

(deftest reader-chosen-entry-refuses-the-update
  ;; Replaces v1-shaped-entry-is-consumed-but-not-counted (OPTIONS-wm, "a test
  ;; record entry whose outcome the reader chose", (a)): that entry used to be
  ;; consumed and not counted; it now refuses the whole update.
  (let [record {:target "M-a" :job-id "invoke-4000-v1"
                :kept [{:row 15 :pattern "p/e" :outcome "stood"}]}
        observed (update record :kept
                         (fn [kept] (mapv #(-> % (dissoc :outcome)
                                               (assoc :in-effect "yes" :predicted "seen"))
                                          kept)))]
    (is (= {:status :refused :reason :entry-outcome-without-observation}
           (sut/advance sut/empty-state [record])))
    (is (= {:status :refused :reason :entry-outcome-without-observation}
           (sut/advance sut/empty-state [record-a record]))
        "one reader-chosen record refuses a batch with good records")
    (let [state (sut/advance sut/empty-state [observed])]
      (is (= 1 (count (:trials state))) "control: the observed form is counted")
      (is (= {"p/e" {:stood 0 :refuted 1}} (sut/history state))))))

(deftest entry-with-no-outcome-and-no-observations-is-skipped
  (let [record {:target "M-a" :job-id "invoke-4100-skip"
                :kept [{:row 16 :pattern "p/f"}]}
        state (sut/advance sut/empty-state [record])]
    (is (nil? (:status state)))
    (is (= {} (:trials state)))
    (is (= 1 (count (:consumed state))))))

(deftest newest-job-replaces-the-trial
  (let [older {:target "M-a" :job-id "invoke-5000-old"
               :kept [{:row 20 :pattern "p/x" :in-effect "yes" :predicted "seen"}]}
        newer {:target "M-a" :job-id "invoke-6000-new"
               :kept [{:row 20 :pattern "p/x" :in-effect "yes" :predicted "not-seen"}]}
        expected {"p/x" {:stood 1 :refuted 0}}]
    (is (= expected (sut/history (sut/advance sut/empty-state [older newer]))))
    (is (= expected (sut/history (sut/advance sut/empty-state [newer older]))))))

(deftest row-id-entries-are-one-trial-per-row
  ;; Two rows, same pattern, named by row-id (the form check-test-reply keeps
  ;; since item 21 slice 6c). Keyed by the absent :row they were one trial.
  (let [record {:target "M-a" :job-id "invoke-4000-d"
                :kept [{:row-id "M-a#aaaaaaaaaaaa" :pattern "p/x" :in-effect "yes"
                        :predicted "not-seen" :outcome "stood"}
                       {:row-id "M-a#bbbbbbbbbbbb" :pattern "p/x" :in-effect "yes"
                        :predicted "not-seen" :outcome "stood"}]}
        state (sut/advance sut/empty-state [record])]
    (is (= #{["M-a" "M-a#aaaaaaaaaaaa" "p/x"] ["M-a" "M-a#bbbbbbbbbbbb" "p/x"]}
           (set (keys (:trials state)))))
    (is (= {"p/x" {:stood 2 :refuted 0}} (sut/history state)))
    (is (= (wct/test-history [record]) (sut/history state)))))

(deftest observed-entry-naming-no-row-refuses-the-update
  (doseq [entry [{:pattern "p/x" :in-effect "yes" :predicted "seen" :outcome "stood"}
                 {:row-id 7 :pattern "p/x" :in-effect "yes" :predicted "seen" :outcome "stood"}
                 {:row-id nil :row 7 :pattern "p/x" :in-effect "yes" :predicted "seen"
                  :outcome "stood"}]]
    (is (= {:status :refused :reason :entry-without-row-name}
           (sut/advance sut/empty-state
                        [record-a {:target "M-a" :job-id "invoke-5000-e" :kept [entry]}])))))

(deftest malformed-job-time-refuses-without-partial-update
  (let [bad (assoc record-b :job-id "job-without-time")]
    (is (= {:status :refused :reason :record-without-job-time}
           (sut/advance sut/empty-state [record-a bad])))))

(deftest carry-distinguishes-absence-from-malformation
  (let [good (sut/advance sut/empty-state [record-a])]
    (is (= sut/empty-state (sut/carry nil)))
    (is (identical? good (sut/carry good)))
    (is (= {:status :refused :reason :malformed-pattern-belief}
           (sut/carry {:schema :wrong})))
    (is (= {:status :refused :reason :malformed-pattern-belief}
           (sut/carry [])))))

(def real-files
  "The general-run test files whose entries carry the observations. The third
   file, tests-f9d301ce3c75d76c.edn, holds reader-chosen entries only and is
   folded separately (reader-chosen-real-file-refuses)."
  ["/home/joe/storage/cascade-live/concern-graphs/archive-epoch-1/general-run/tests-1bfa165bb0aaa257.edn"
   "/home/joe/storage/cascade-live/concern-graphs/archive-epoch-1/general-run/tests-4af93782f3d50da5.edn"])

(def reader-chosen-file
  "/home/joe/storage/cascade-live/concern-graphs/archive-epoch-1/general-run/tests-f9d301ce3c75d76c.edn")

(deftest real-test-records-have-pinned-trial-counts
  (let [manifests (mapv #(edn/read-string (slurp %)) real-files)
        records (mapcat :tests manifests)
        state (sut/advance sut/empty-state records)
        counts (sut/history state)]
    (testing "all named files were read and contributed test records"
      (is (= 2 (count manifests)))
      (is (every? (comp seq :tests) manifests)))
    ;; Pinned 2026-12-04 when real-files also named tests-f9d301ce3c75d76c.edn;
    ;; that file's entries are reader-chosen, were skipped then, and refuse now,
    ;; so it was dropped and the pins hold from these two files unchanged.
    (is (= 357 (count (:trials state))))
    (is (= 198 (count counts)))
    (is (= 233 (reduce + (map :stood (vals counts)))))
    (is (= 4 (reduce + (map :refuted (vals counts)))))))

(deftest reader-chosen-real-file-refuses
  (let [records (:tests (edn/read-string (slurp reader-chosen-file)))]
    (is (seq records))
    (is (= {:status :refused :reason :entry-outcome-without-observation}
           (sut/advance sut/empty-state records)))))
