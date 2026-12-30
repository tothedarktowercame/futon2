(ns futon2.aif.want-step-record-test
  "R8 piece 3: the observed steps of one want cascade, joined from the census,
  the run records and the click-test files. Each case is built from the bad
  input it names."
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.want-selection-census :as census]
            [futon2.aif.want-step-record :as step-record]
            [futon2.test-support.runner-fixture :as fixture]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)

;; --- hand-built inputs --------------------------------------------------------

(def row "M-x#r1")

(defn- action [target patterns]
  {:target target
   :cascade-id (str target "#c-1")
   :nodes (mapv (fn [p] {:row-id row :pattern p}) patterns)
   :arrangement {:nodes (vec (map-indexed (fn [i p] {:occurrence-id (str "o" i) :pattern p}) patterns))
                 :precedence (mapv #(str "o" %) (range (count patterns)))
                 :edges []}})

(def act (action "M-x" ["p/a" "p/b"]))
(def other-act (action "M-y" ["p/a" "p/b"]))
(def k (census/policy-key act))

(def scored {:test-history-source {:status :present :source :pattern-trial-store}
             :decision-as-of "2026-12-09T02:00:00Z"
             :counts {"p/a" {:stood 2 :refuted 1} "p/b" {:stood 0 :refuted 3}}})

(defn- record
  ([run-id a] (record run-id a scored))
  ([run-id a scored-from]
   {:run/id run-id
    :want-selection (cond-> {:validated? true :after-selection {:entry {:action a}}}
                      scored-from (assoc :scored-from scored-from))}))

(defn- kept [p outcome] {:row-id row :pattern p :outcome outcome})

(defn- click-test [run-id state kept-entries & [dropped]]
  {:schema :wm/click-test-v1 :run-id run-id :state state
   :record {:kept (vec kept-entries) :dropped (vec dropped)
            :reader-seat "猴-1" :job-id (str "invoke-" run-id)}})

(defn- item [run-id a] {:file (str "tick-run-record-" run-id ".edn") :run-id run-id
                        :cascade-id (:cascade-id a) :policy-key (census/policy-key a)})

(defn- census-of [& items]
  {:schema census/schema :status :complete :records (count items)
   :selections (vec items) :digest "census-digest"})

(defn- sources [c records tests & [calls]]
  {:census c
   :read-record (fn [i]
                  (when calls (swap! calls conj (:run-id i)))
                  (get records (:run-id i) {:status :refused :reason :absent}))
   :read-click-test (fn [run-id] (get tests run-id))})

(def answered (click-test "r1" :answered [(kept "p/a" "stood") (kept "p/b" "refuted")]))

;; --- tests ----------------------------------------------------------------------

(deftest t1-one-answered-click-two-occurrences-two-steps
  (let [out (step-record/steps (sources (census-of (item "r1" act))
                                        {"r1" (record "r1" act)} {"r1" answered})
                               k)]
    (is (= {:schema :wm/want-step-record-v1 :policy-key k :status :complete :clicks 1
            :steps [{:run-id "r1" :row-id row :pattern "p/a" :counts {:stood 2 :refuted 1}
                     :verdict :stood :reader-seat "猴-1" :job-id "invoke-r1"}
                    {:run-id "r1" :row-id row :pattern "p/b" :counts {:stood 0 :refuted 3}
                     :verdict :refuted :reader-seat "猴-1" :job-id "invoke-r1"}]
            :without-observation []
            :census-digest "census-digest"}
           out))))

(defn- one [tests & [records]]
  (step-record/steps (sources (census-of (item "r1" act))
                              (or records {"r1" (record "r1" act)}) tests)
                     k))

(deftest t3-no-click-test-file
  (let [out (one {})]
    (is (= :incomplete (:status out)))
    (is (= [] (:steps out)))
    (is (= [{:run-id "r1" :row-id row :pattern "p/a" :why :no-click-test-file}
            {:run-id "r1" :row-id row :pattern "p/b" :why :no-click-test-file}]
           (:without-observation out)))))

(deftest t4-file-asked-pending-carries-its-state
  (let [out (one {"r1" (assoc answered :state :asked-pending)})]
    (is (= :incomplete (:status out)))
    (is (= [] (:steps out)))
    (is (= #{{:why :click-test-not-answered :state :asked-pending}}
           (set (map #(select-keys % [:why :state]) (:without-observation out)))))
    (is (= 2 (count (:without-observation out))))))

(deftest t5-not-testable-outcome
  (let [out (one {"r1" (click-test "r1" :answered [(kept "p/a" "stood") (kept "p/b" "not-testable")])})]
    (is (= :incomplete (:status out)))
    (is (= ["p/a"] (mapv :pattern (:steps out))))
    (is (= [{:run-id "r1" :row-id row :pattern "p/b" :why :not-testable}]
           (:without-observation out)))))

(deftest t5b-dropped-entry-and-no-entry-are-told-apart
  (let [out (one {"r1" (click-test "r1" :answered []
                                   [{:entry {:row-id row :pattern "p/a"} :reason :no-evidence}])})]
    (is (= [{:run-id "r1" :row-id row :pattern "p/a" :why :dropped :dropped-reason :no-evidence}
            {:run-id "r1" :row-id row :pattern "p/b" :why :no-reader-entry}]
           (:without-observation out)))))

(deftest t6-record-without-scored-from-makes-no-zero-count-step
  (let [out (one {"r1" answered} {"r1" (record "r1" act nil)})]
    (is (= :incomplete (:status out)))
    (is (= [] (:steps out)) "no step with made-up counts")
    (is (= [{:run-id "r1" :row-id row :pattern "p/a" :why :no-scored-from}
            {:run-id "r1" :row-id row :pattern "p/b" :why :no-scored-from}]
           (:without-observation out)))))

(deftest t6b-unreadable-record-and-a-record-with-another-key
  (let [unread (one {"r1" answered} {})
        changed (one {"r1" answered} {"r1" (record "r1" other-act)})]
    (is (= [{:run-id "r1" :row-id nil :pattern nil :why :run-record-unreadable
             :refusal {:status :refused :reason :absent}}]
           (:without-observation unread)))
    (is (= [{:run-id "r1" :row-id nil :pattern nil :why :policy-key-differs-from-census}]
           (:without-observation changed)))
    (is (every? #(= :incomplete (:status %)) [unread changed]))))

(deftest t7-another-keys-click-is-not-read
  (let [calls (atom [])
        out (step-record/steps (sources (census-of (item "r1" act) (item "r2" other-act))
                                        {"r1" (record "r1" act) "r2" (record "r2" other-act)}
                                        {"r1" answered
                                         "r2" (click-test "r2" :answered [(kept "p/a" "stood")])}
                                        calls)
                               k)]
    (is (= ["r1"] @calls))
    (is (= 1 (:clicks out)))
    (is (= #{"r1"} (set (map :run-id (:steps out)))))
    (is (= :complete (:status out)))))

(deftest t7b-a-run-id-in-two-census-files-gives-no-step
  (let [c (update (census-of (item "r1" act) (item "r1" act)) :selections
                  (fn [[a b]] [a (assoc b :file "tick-run-record-r1-copy.edn")]))
        out (step-record/steps (sources c {"r1" (record "r1" act)} {"r1" answered}) k)]
    (is (= [] (:steps out)))
    (is (= :incomplete (:status out)))
    (is (= 2 (:clicks out)))
    (is (= #{:run-id-repeated-in-census} (set (map :why (:without-observation out)))))
    (is (= 4 (count (:without-observation out))))))

(deftest t8-incomplete-census-and-a-key-that-is-not-a-string-are-refusals
  (let [inc-census (assoc (census-of (item "r1" act)) :status :incomplete :reason :cache-cold)
        a (step-record/steps (sources inc-census {"r1" (record "r1" act)} {"r1" answered}) k)
        b (step-record/steps (sources (census-of (item "r1" act)) {"r1" (record "r1" act)}
                                      {"r1" answered})
                             (keyword k))]
    (is (= {:status :refused :reason :census-not-complete
            :census-status :incomplete :census-reason :cache-cold}
           a))
    (is (= :refused (:status b)))
    (is (= :policy-key-not-a-string (:reason b)))
    (is (not (contains? a :steps)))))

(deftest t9-zero-selections-for-the-key-is-complete
  (let [out (step-record/steps (sources (census-of (item "r2" other-act)) {} {}) k)]
    (is (= {:schema :wm/want-step-record-v1 :policy-key k :status :complete :clicks 0
            :steps [] :without-observation [] :census-digest "census-digest"}
           out))))
