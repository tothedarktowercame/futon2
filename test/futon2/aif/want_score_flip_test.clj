(ns futon2.aif.want-score-flip-test
  "R5 part A: test records given to the click's history reader change which
  want cascade the scorer ranks first.

  The history comes from the REAL runner/want-test-history, reached through
  the real runner/run-want-selection: only the mission, recruitment and
  authoring input builders are stubbed (they read live sources), never
  want-test-history. The :want-execution-fn passed to run-want-selection
  (its documented seam for after-selection) does what after-selection does
  with the history (want_execution.clj: `reading-policies/policies` with
  `(:test-history opts)`, then `tie-at-minimum`, then the first unrefused
  policy), and stops the click there by throwing ::reached, so nothing after
  selection runs.

  Two cascades with disjoint patterns. They sit on two rows of one mission:
  every pattern recruited for one row joins that row's single cascade
  (want-cascade/cascades: a cascade is a connected piece of the row/pattern
  graph), so two cascades with disjoint patterns cannot share a row on the
  click path. A serves row 1 with p/a1 and p/a2; B serves row 2 with p/b."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.set :as set]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.row-id :as row-id]
            [futon2.aif.want-cascade-testing :as want-testing]
            [futon2.aif.want-execution :as want-execution]
            [futon2.aif.want-reading-policies :as reading-policies]
            [futon2.test-support.want-selection :as want-selection]))

(def target "M-flip")
(def text "# M-flip\n\n- [ ] row one\n- [ ] row two\n")
(def row-a (row-id/row-id target "row one"))
(def row-b (row-id/row-id target "row two"))
(def cascade-a (row-id/cascade-id target [row-a]))
(def cascade-b (row-id/cascade-id target [row-b]))

(defn- recruited [p]
  {:pattern p :relation "explains-why-open" :judgement "strong"
   :because "testing resolves it" :why "open" :test "run it"})

(def recruitment
  {:schema :wm/want-recruitment-v1 :target target
   :mission-sha256 (identity/sha256 (.getBytes ^String text "UTF-8"))
   :library-commit "fixture"
   :wants [{:row 3 :row-id row-a :recruited [(recruited "p/a1") (recruited "p/a2")]}
           {:row 4 :row-id row-b :recruited [(recruited "p/b")]}]})

(def candidates
  {row-a [{:pattern "p/a1" :pool "library"} {:pattern "p/a2" :pool "library"}]
   row-b [{:pattern "p/b" :pool "library"}]})

(def hex (apply str (repeat 64 "a")))

(defn- record
  "One checked test record in the v2 shape (observations, string :row-id),
  testing PATTERNS on row N of another mission. OBSERVED is
  [in-effect predicted]: [\"yes\" \"seen\"] is refuted, [\"yes\"
  \"not-seen\"] is stood (want-cascade-testing/outcome-of). Each record is its
  own trial: trials are keyed by [target row pattern]."
  [n patterns [in-effect predicted :as _observed]]
  (let [rid (row-id/row-id "M-history" (str "history row " n))
        entry (fn [p]
                (let [e {:row-id rid :pattern p :in-effect in-effect :predicted predicted
                         :evidence [{:path "/home/joe/code/futon2/README.md"
                                     :quote "a quote of at least twenty characters"
                                     :sha256 hex}]}]
                  (assoc e :outcome (want-testing/outcome-of e))))]
    {:target "M-history" :cascade-id (str "M-history#c-" n)
     :job-id (str "invoke-" (+ 1796000000000 n) "-1-flip")
     :reader-seat "reader" :raw-sha256 hex :status :checked
     :kept (mapv entry patterns) :dropped []}))

(def refuted ["yes" "seen"])
(def stood ["yes" "not-seen"])

(defn- records [observed]
  (mapv #(record % ["p/a1" "p/a2"] observed) (range 3)))

(defn- click-to-selection
  "Run run-want-selection with RECORDS (nil: none) as :test-history-records.
  Returns {:history-out <want-test-history's return> :policies :tied :selected
  :execution-calls n}, or {:thrown ex-data :execution-calls n} when the click
  refused before after-selection."
  [records]
  (let [calls (atom 0)
        history-out (atom nil)
        real-history runner/want-test-history
        execution (fn [opts _selection]
                    (swap! calls inc)
                    (let [result (reading-policies/policies
                                  {:record recruitment :candidates candidates
                                   :test-history (:test-history opts)})
                          tied (want-execution/tie-at-minimum (:policies result))]
                      (throw (ex-info "reached" {::reached
                                                 {:policies (:policies result)
                                                  :tied tied
                                                  :selected (when-not tied
                                                              (first (remove #(contains? (:score %) :refusal)
                                                                             (:policies result))))}}))))
        opts (want-selection/opts (cond-> {:run-id "want-score-flip" :want-execution-fn execution}
                                    records (assoc :test-history-records records)))]
    (with-redefs [runner/want-mission-inputs (fn [_ _] {})
                  runner/want-recruitment-inputs (fn [_] {})
                  runner/want-authoring-inputs (fn [_] {})
                  ;; observed, not replaced: the real reader runs
                  runner/want-test-history (fn [o] (let [r (real-history o)] (reset! history-out r) r))]
      (try (runner/run-want-selection opts (:outer/selection opts))
           {:returned true :execution-calls @calls}
           (catch clojure.lang.ExceptionInfo e
             (if-let [reached (::reached (ex-data e))]
               (assoc reached :history-out @history-out :execution-calls @calls)
               {:thrown (ex-data e) :cause (some-> (ex-cause e) ex-data)
                :history-out @history-out :execution-calls @calls}))))))

(defn- g-of [out id]
  (some #(when (= id (:cascade-id %)) (get-in % [:score :G])) (:policies out)))

(defn- print-g [label out]
  (println "want-score-flip" label
           {:A (g-of out cascade-a) :B (g-of out cascade-b)
            :selected (get-in out [:selected :cascade-id])
            :source (get-in out [:history-out :test-history-source :status])}))

(deftest disjoint-cascades-have-a-strict-order-with-no-records
  (let [out (click-to-selection nil)]
    (print-g "no-records" out)
    (is (= 1 (:execution-calls out)))
    (is (= :absent (get-in out [:history-out :test-history-source :status])))
    (is (= #{cascade-a cascade-b} (set (map :cascade-id (:policies out)))))
    (is (empty? (set/intersection
                 (set (map :pattern (:nodes (first (:policies out)))))
                 (set (map :pattern (:nodes (second (:policies out))))))))
    (is (nil? (:tied out)))
    (is (< (g-of out cascade-a) (g-of out cascade-b)) "A first with the prior alone")
    (is (= cascade-a (get-in out [:selected :cascade-id])))))

(deftest refuting-a-patterns-through-the-real-reader-selects-b
  (let [out (click-to-selection (records refuted))
        history (get-in out [:history-out :test-history])]
    (print-g "a-refuted" out)
    (is (= :present (get-in out [:history-out :test-history-source :status])))
    (is (= 3 (get-in out [:history-out :test-history-source :records])))
    (is (= {"p/a1" {:stood 0 :refuted 3} "p/a2" {:stood 0 :refuted 3}} history))
    (is (nil? (:tied out)))
    (is (< (g-of out cascade-b) (g-of out cascade-a)) "B now strictly lower G")
    (is (= cascade-b (get-in out [:selected :cascade-id])))))

(deftest bad-case-1-a-patterns-stood-do-not-flip
  (let [out (click-to-selection (records stood))]
    (print-g "a-stood" out)
    (is (= :present (get-in out [:history-out :test-history-source :status])))
    (is (= {"p/a1" {:stood 3 :refuted 0} "p/a2" {:stood 3 :refuted 0}}
           (get-in out [:history-out :test-history])))
    (is (< (g-of out cascade-a) (g-of out cascade-b)))
    (is (= cascade-a (get-in out [:selected :cascade-id])))))

(deftest bad-case-2-a-record-without-raw-sha256-refuses-before-scoring
  (let [bad (update (records refuted) 1 dissoc :raw-sha256)
        out (click-to-selection bad)]
    (testing "the typed refusal, and no history"
      (is (= :want-execution/test-record-invalid (get-in out [:thrown :failure-kind])))
      (is (= :no-raw-sha256 (get-in out [:thrown :reason])))
      (is (= 1 (get-in out [:thrown :record])))
      (is (nil? (:history-out out)) "want-test-history returned nothing"))
    (testing "the scorer is not run with {} in its place"
      (is (zero? (:execution-calls out)))
      (is (nil? (:policies out))))))

(def real-files
  ["/home/joe/storage/cascade-live/concern-graphs/archive-epoch-1/general-run/tests-1bfa165bb0aaa257.edn"
   "/home/joe/storage/cascade-live/concern-graphs/archive-epoch-1/general-run/tests-4af93782f3d50da5.edn"])

(deftest real-defect-free-v2-records-through-the-runner-reader
  ;; pattern_belief_test pins 357 trials with pattern-belief/advance directly
  ;; on all 214 records; this goes through runner/want-test-history, which
  ;; checks each record first, so the 6 without :raw-sha256 are left out here.
  (if-not (every? #(.exists (io/file %)) real-files)
    (println "want-score-flip: skipped real-file check, files absent:" real-files)
    (let [all (vec (mapcat #(:tests (edn/read-string (slurp %))) real-files))
          ok (vec (remove want-testing/record-defect all))
          out (runner/want-test-history {:test-history-records ok})]
      (is (= 214 (count all)))
      (is (= 208 (count ok)))
      (is (= :present (get-in out [:test-history-source :status])))
      (is (= 208 (get-in out [:test-history-source :records])))
      (is (= 357 (get-in out [:test-history-source :trials]))))))
