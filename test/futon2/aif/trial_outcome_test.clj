(ns futon2.aif.trial-outcome-test
  "R14 piece 5g (part 2). (1) The trial pins the R1 that select's own score
  call read, and click 1 resolves R1 once. (2) Every trial result carries
  :outcome where it is produced (full_loop_runtime.clj); the deferred case
  is closed over every reason outer_pending_observation `defer`s with.
  (3) Tripwire T3 accepts each trial outcome through
  full-loop-cohort/no-attempt-click-outcomes, which is kept apart from
  outcome-kinds (machine C's support).

  runner_service's result-summary is in futon3c, which is not on futon2's
  classpath (and it is private and writes click bindings), so the tests
  assert on the runtime map that run-opportunity! hands it; result-summary
  reads :outcome from that map (runner_service.clj, result-summary).

  Hermetic: the harness of trial-click-t-test (temp state file and record
  dir, runner stubbed)."
  (:require [clojure.java.io :as io]
            [clojure.set :as set]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.full-loop-cohort :as cohort]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.task-policy-free-energy :as policy-f]
            [futon2.aif.trial-click-t-test :as tct]
            [futon2.aif.tripwire :as tripwire]))

(use-fixtures :each menu-fixture/with-fixture-constructor)

(def ^:private env @#'tct/env)
(def ^:private click! @#'tct/click!)
(def ^:private read-state @#'tct/read-state)
(def ^:private chain-obs @#'tct/chain-obs)
(def ^:private hand-trial @#'tct/hand-trial)
(def ^:private hand-obs @#'tct/hand-obs)
(def ^:private with-trial @#'tct/with-trial)
(def ^:private q-point tct/q-point)

(defn- enactable
  "SEL as trial-click-t-test's fixture-selection makes it enactable."
  [sel]
  (let [sel (update sel :cascades (fn [cs] (mapv #(assoc % :enactment-mode :implementation) cs)))]
    (assoc sel :enactment {:mode :implementation :outer-cascade-id (:cascade-id sel)
                           :selection-sha (outer-select/enactment-selection-sha sel)})))

(defn- r1-result [below]
  {:status :linked :below below :benefits ["B-fixture"]
   :by-benefit [{:benefit "B-fixture" :below below}]
   :log-hash "fixture" :calibration #{:placeholder}})

;;; --- 1. the R1 pin is select's own reading ------------------------------------

(deftest the-trial-pins-the-r1-select-read
  (let [real-select outer-select/select
        calls (atom 0)
        ;; a resolver whose R1 moves between its first and second call
        resolver (fn [_]
                   (let [n (swap! calls inc)]
                     (constantly (r1-result (if (= 1 n) 1 7/10)))))
        seen (atom nil)
        e (env)
        obs (chain-obs)
        _ (click! e {:obs obs
                     :select-fn (fn [_ state o]
                                  (let [sel (enactable (real-select tct/chain-makeup state o))]
                                    (reset! seen sel)
                                    sel))
                     :redefs {#'outer-select/selection-r1-of resolver}})
        tr (:outer/trial (read-state e))
        tasks (remove #(= policy-f/stopping-id (:id %)) (:policies tr))]
    (println "piece 5g2 R1 resolutions at click 1:" @calls
             "pinned :below" (into {} (map (fn [p] [(:id p) (into {} (map (fn [[k v]] [k (:below v)]))
                                                                  (get-in p [:scoring-inputs :r1]))]))
                                   tasks))
    (is (= 1 @calls) "click 1 resolves R1 once")
    (is (seq tasks))
    (doseq [p tasks]
      (testing (str (:id p))
        (is (= (get-in @seen [:policy-scoring-inputs (:id p)]) (:scoring-inputs p))
            "the trial pins what select returned")
        (is (seq (get-in p [:scoring-inputs :r1])))
        (is (every? #(= 1 (:below %)) (vals (get-in p [:scoring-inputs :r1])))
            "the pinned R1 is the first resolution's, the one score read")))))

;;; --- 1b. a pick with no pinned R1 refuses typed (claude-32 (b)) ---------------

(deftest a-pick-without-pinned-r1-refuses-typed
  (testing "the two-click fixture: click 2 scores every pinned pick, no refusal"
    (let [e (env)
          obs (chain-obs)
          _ (click! e {:obs obs :select-fn (constantly (#'tct/fixture-selection obs))})
          r (click! e {:obs obs :ending (@#'tct/ready :related)})]
      (println "piece 5g3 intact pin, click 2:" (pr-str (select-keys r [:ran :absent :reason :outcome])))
      (is (string? (:ran r)) "click 2 enacted a task")
      (is (nil? (:reason r)))
      (is (nil? (:outcome r)))))
  (testing "a pin with one pick removed"
    (let [e (env)
          obs (chain-obs)
          _ (click! e {:obs obs :select-fn (constantly (#'tct/fixture-selection obs))})
          st (read-state e)
          [i p] (first (keep-indexed (fn [i p] (when (< 1 (count (get-in p [:scoring-inputs :r1]))) [i p]))
                                     (get-in st [:outer/trial :policies])))
          pick (last (sort (keys (get-in p [:scoring-inputs :r1]))))
          _ (outer-state/write-state! (.getPath (:state-file e))
                                      (update-in st [:outer/trial :policies i :scoring-inputs :r1] dissoc pick))
          before (slurp (:state-file e))
          ran (atom 0)
          r (click! e {:obs obs :ending (@#'tct/ready :related)
                       :runner (fn [_] (swap! ran inc) {:ran true})})]
      (println "piece 5g3 pin without" pick "for" (:id p) ":"
               (pr-str (select-keys r [:absent :reason :outcome])) (pr-str (select-keys (:details r) [:policy :pick])))
      (is (= :trial-scoring-inputs-absent (:reason r)))
      (is (= :trial-scoring-inputs-absent (:outcome r)))
      (is (= {:policy (:id p) :pick pick} (select-keys (:details r) [:policy :pick])))
      (is (= 0 @ran))
      (is (= before (slurp (:state-file e))) "nothing written"))))

(deftest a-trial-click-carries-the-selected-mission-source
  (let [e (env)
        source {:path "/fixture/M-selected.md" :sha256 (apply str (repeat 64 "a"))}
        obs (assoc (chain-obs) :source-by-target {"T-08" source "T-10" source})
        _ (click! e {:obs obs :select-fn (constantly (#'tct/fixture-selection obs))})
        seen (atom nil)
        _ (click! e {:obs obs :ending (@#'tct/ready :related)
                     :runner (fn [opts] (reset! seen opts) {:ran (:run-id opts)})})]
    (is (= source (get-in @seen [:outer/selection :selected-source]))
        "click t carries the registry source for the action chosen from its trial")))

;;; --- 2. :outcome at every producing site --------------------------------------

(def deferred-table
  "Every reason outer_pending_observation `defer`s with, plus the runtime's
  :previous-giraffe-run-absent, with its trial outcome (claude-32 Q1)."
  {:run-in-flight :trial-awaiting-ending
   :run-completion-absent :trial-awaiting-ending
   :run-record-absent :trial-awaiting-ending
   :run-abandoned :trial-ending-unrecoverable
   :terminal-ending-class-absent :trial-ending-unrecoverable
   :run-stream-unreadable :trial-ending-defect
   :run-completion-ambiguous :trial-ending-defect
   :run-record-identity-mismatch :trial-ending-defect
   :run-record-tampered :trial-ending-defect
   :run-record-pin-unavailable :trial-ending-defect
   :run-ending-classification-invalid :trial-ending-defect
   :run-record-unreadable :trial-ending-defect
   :previous-giraffe-run-absent :trial-ending-defect})

(defn- defer-reasons-in-source []
  (let [src (slurp (io/resource "futon2/aif/outer_pending_observation.clj"))]
    (set (map (comp keyword second) (re-seq #"\(defer\s+:([A-Za-z0-9*+!?<>=/_.-]+)" src)))))

(deftest every-deferral-reason-has-a-row
  (let [in-source (defer-reasons-in-source)]
    (println "piece 5g2 defer reasons in source:" (sort in-source))
    (is (<= 10 (count in-source)) "the source scan finds the defer calls")
    (is (empty? (set/difference in-source (set (keys deferred-table))))
        "a reason `defer` is called with has no row in the table")
    (doseq [[reason outcome] deferred-table]
      (is (= outcome (runtime/trial-deferred-outcome reason)) (str reason)))
    (is (= :trial-ending-defect (runtime/trial-deferred-outcome :some-future-reason))
        "a reason not listed is a defect")))

(deftest a-deferred-click-t-carries-its-outcome-and-writes-nothing
  (doseq [reason [:run-in-flight :run-abandoned :run-record-tampered :previous-giraffe-run-absent]]
    (let [e (env)
          obs (chain-obs)
          _ (click! e {:obs obs :select-fn (constantly (#'tct/fixture-selection obs))})
          before (slurp (:state-file e))
          ran (atom 0)
          r (click! e {:obs obs
                       :ending (fn [run-id] {:status :deferred :reason reason :run-id run-id})
                       :runner (fn [_] (swap! ran inc) {:ran true})})
          expected (get deferred-table reason)]
      (println "piece 5g2 deferred" reason "->" (pr-str (select-keys r [:absent :outcome :epoch])))
      (testing (str reason)
        (is (= expected (:outcome r)))
        (is (= expected (:absent r)))
        (is (= 0 @ran))
        (is (= before (slurp (:state-file e))) "nothing written")))))

(deftest stop-and-tie-carry-their-outcomes
  (testing ":stop at click 2"
    (let [e (env)
          obs (chain-obs)
          _ (click! e {:obs obs :select-fn (constantly (#'tct/fixture-selection obs))})
          r (click! e {:obs (chain-obs ["T-08"]) :ending (@#'tct/ready :related)})]
      (println "piece 5g2 stop:" (pr-str (select-keys r [:absent :outcome :epoch :action])))
      (is (= :trial-empty-action (:absent r)))
      (is (= :trial-stopped (:outcome r)))))
  (testing "a tie on the epoch-t action marginal"
    (let [e (env)
          tr (hand-trial [{:id "A" :actions ["T-1" "T-2" :stop] :q q-point :picks ["T-1" "T-2"]
                           :relation-classes [:associated :associated]}
                          {:id "B" :actions ["T-1" "T-3" :stop] :q q-point :picks ["T-1" "T-3"]
                           :relation-classes [:associated :associated]}]
                         [["run-1" :related "T-1"]])
          _ (with-trial e tr)
          r (click! e {:obs (hand-obs ["T-1" "T-2" "T-3"])})]
      (println "piece 5g2 tie:" (pr-str (select-keys r [:absent :outcome :epoch])))
      (is (= :trial-choice-tie (:absent r)))
      (is (= :trial-choice-tie (:outcome r)))
      (is (not= :abstained (:outcome r)) "never read as an abstention record"))))

(deftest trial-refusals-carry-their-reason-as-outcome
  (testing "the closed set"
    (doseq [k [:trial-complete-unclosed :trial-open-at-click-1-write
               :trial-scoring-inputs-absent :trial-g-absent]]
      (let [r (#'runtime/outer-selection-refusal (ex-info "x" {:kind k :epoch 2}))]
        (is (= {:absent :outer-selection-refused :reason k :details {:epoch 2} :outcome k} r)
            (str k)))))
  (testing "every other reason's outcome is :outer-selection-refused (D5)"
    (doseq [data [{:kind :r1-unavailable :x 1} {:kind :outer-score/no-admitted-tasks} {}]]
      (let [r (#'runtime/outer-selection-refusal (ex-info "x" data))]
        (is (= {:absent :outer-selection-refused
                :reason (or (:kind data) :outer-selection-failed)
                :details (dissoc data :kind)
                :outcome :outer-selection-refused}
               r)
            (pr-str data)))))
  (testing "through the runtime: a pinned policy without scoring inputs"
    (let [e (env)
          tr (-> (hand-trial [{:id "A" :actions ["T-1" "T-2" :stop] :q q-point :picks ["T-1" "T-2"]
                               :relation-classes [:associated :associated]}]
                             [["run-1" :related "T-1"]])
                 (update :policies (fn [ps] (mapv #(dissoc % :scoring-inputs) ps))))
          _ (with-trial e tr)
          r (click! e {:obs (hand-obs ["T-1" "T-2"])})]
      (println "piece 5g2 refusal:" (pr-str (select-keys r [:absent :reason :outcome])))
      (is (= :trial-scoring-inputs-absent (:reason r)))
      (is (= :trial-scoring-inputs-absent (:outcome r)))))
  (testing "through the runtime: an open trial at a click-1 write"
    (let [e (env)
          tr (hand-trial [{:id "A" :actions ["T-1" "T-2" :stop] :q q-point :picks ["T-1" "T-2"]
                           :relation-classes [:associated :associated]}]
                         [["run-1" :related "T-1"]])
          _ (with-trial e tr)
          sel (#'tct/fixture-selection (chain-obs))
          r (click! e {:obs (chain-obs) :select-fn (constantly sel)
                       :redefs {#'runtime/open-incomplete-trial (constantly nil)}})]
      (is (= :trial-open-at-click-1-write (:outcome r))))))

;;; --- 3. T3 and the cohort vocabulary --------------------------------------------

(def trial-outcomes
  #{:trial-stopped :trial-awaiting-ending :trial-ending-unrecoverable :trial-ending-defect
    :trial-choice-tie :trial-complete-unclosed :trial-open-at-click-1-write
    :trial-scoring-inputs-absent :trial-g-absent})

(def ^:private no-repairs
  "An empty repair root: T3 never reads the live repair store here."
  (str (io/file (System/getProperty "java.io.tmpdir") "c8-p5g2-no-repairs")))

(deftest t3-accepts-each-trial-outcome
  (is (= trial-outcomes (set/union (set (vals deferred-table)) #{:trial-stopped :trial-choice-tie}
                                   runtime/trial-refusal-outcomes))
      "the runtime produces exactly these")
  (is (empty? (set/intersection trial-outcomes cohort/outcome-kinds))
      "none is in machine C's support")
  (is (contains? cohort/no-attempt-click-outcomes :cohort-complete))
  (doseq [o (conj trial-outcomes :cohort-complete)]
    (let [findings (#'tripwire/t3 {:phase :opportunity :transition :end :outcome o
                                   :cohort? true :attempt-id "attempt-x"
                                   :repair-root no-repairs})]
      (is (empty? findings) (str o " " (pr-str findings)))))
  (testing "an unlisted outcome is still caught"
    (is (= [{:kind :unknown-outcome :outcome :trial-made-up}]
           (filterv #(= :unknown-outcome (:kind %))
                    (#'tripwire/t3 {:phase :opportunity :transition :end :outcome :trial-made-up
                                    :cohort? true :attempt-id "attempt-x"
                                    :repair-root no-repairs}))))))

