(ns futon2.aif.outer-state-wiring-test
  (:require [futon2.aif.outer-menu-fixture :as menu-fixture]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.area-focus :as area-focus]
            [futon2.aif.focus-receipt :as focus-receipt]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-observation :as outer-observation]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.placement-adapter :as placement-adapter]
            [futon2.aif.previous-run :as previous]
            [futon2.aif.reading-policy-class-history-index :as history]
            [futon2.aif.run-ending-classification :as run-ending]
            [futon2.aif.selection-world :as selection-world]))

(clojure.test/use-fixtures :each menu-fixture/with-fixture-constructor)

(def makeup
  {:schema :wm/outer-makeup-v1
   :makeup/sha256 (apply str (repeat 64 "b"))
   :default-reach 1/2
   :cascades [{:id :ready :patterns ["test"] :steps [:ready-gate]}]
   :c-kit {:focused 55/100 :related 35/100 :unrelated 5/100
           :stop-the-line 5/100 :not-yet-evaluated 0}
   :kappa 1
   :state-kit {:ready {:doable 1 :blocked 1}
               :not-ready {:doable 1 :blocked 3}
               :undetermined {:doable 1 :blocked 1}}
   :gain-kit {:none 1 :one 2 :several 3}
   ;; :eta-e :omega-e :e-seed: select reads the learned E from them once
   ;; (5bd42d917; there is no default rate), as the other hermetic runtime
   ;; harnesses (trial-open-close-test, trial-click-t-test) merge them in.
   :eta-e 1 :omega-e 9/10 :e-seed 1
   :eta-c 1 :omega-c 9/10
   :eta-state 1 :omega-state 9/10
   :eta-gain 1 :omega-gain 9/10})

(def candidate {:target "M-selected" :reach 1/2})

(defn observation [run-id field facts]
  {:giraffe/run-id run-id
   :giraffe/manifest-sha256 (apply str (repeat 64 "c"))
   :focus "M-focus"
   :relation (fn [_ _] :associated)
   :field field
   :facts facts})

(def old-observation
  (observation "old-run" [candidate]
               {"M-selected" {:status :ready :unblocks 1 :cone 1}}))

(def current-observation
  (observation "current-run" [candidate]
               {"M-selected" {:status :ready :unblocks 1 :cone 1}}))

(defn temp-dir []
  (.toFile (java.nio.file.Files/createTempDirectory
            "outer-state-wiring-test"
            (make-array java.nio.file.attribute.FileAttribute 0))))

(defn approx= [expected actual]
  (< (Math/abs (- (double expected) (double actual))) 1.0e-12))

;;; --- completion evidence, written by the code's own writers -----------------
;;
;; outer-pending-observation/observe proves completion from the sealed
;; run-stream (previous/read-stream, :closed events) since 7ec89be6a: the
;; stream's :closed event carries the run's sealed terminal carrier, the tick
;; run record carries the same carrier under [:q6 :terminal], and the
;; history index pins the record's sha. Every event and row below is written
;; by the code's own writer: previous/terminal seals the carrier,
;; previous/close! appends the :closed event, and
;; history/append-run-record! appends the index row. The stream holds only
;; the :closed event: the fixture runs were never started by this JVM (their
;; :started events are the stubbed runner's), and completion is what the
;; pending observation proves.

(def related-classification
  "A recorded classification receipt with a terminal ending class. The
  wiring under test consumes the class; deriving it is
  run-ending-classification's own test's business."
  {:schema :wm/run-ending-classification-receipt-v1
   :status :recorded
   :class :related})

(defn publish-completed-run!
  "DIR gains RUN-ID's completion evidence: sealed terminal carrier, tick run
  record, and history index row. Returns the record file."
  [dir run-id classification]
  (let [terminal (previous/terminal {:run-id run-id
                                     :started-at "2026-12-12T00:00:00Z"
                                     :outcome :grounded-change})
        file (io/file dir (str "tick-run-record-" run-id ".edn"))
        record {:run/id run-id
                :q6 {:terminal terminal}
                :run-ending-classification classification}]
    (spit file (pr-str record))
    (previous/close! dir terminal file)
    (history/append-run-record! dir file record)
    file))

(defn publish-stream-only!
  "Only the sealed run-stream's :closed event for RUN-ID: completion is
  proven, but the run's own record file (the evidence the consumption pins)
  is absent."
  [dir run-id]
  (let [terminal (previous/terminal {:run-id run-id
                                     :started-at "2026-12-12T00:00:00Z"
                                     :outcome :grounded-change})]
    (previous/close! dir terminal (io/file dir (str "tick-run-record-" run-id ".edn")))))

(defn invoke-missing-task
  [state-path run-record-dir current-dir current runner]
  (with-redefs-fn
    {#'runtime/find-giraffe-run (constantly current-dir)
     #'outer-state/load-makeup (constantly makeup)
     #'outer-observation/outer-observation (constantly current)
     #'focus-receipt/read-inputs (constantly {})
     #'focus-receipt/relation-context (constantly {})
     ;; hermetic: no seat contact, no live placement or world reads/writes
     #'area-focus/acquire-focus! (constantly nil)
     #'area-focus/load-corpus (constantly {})
     #'placement-adapter/load-placements (constantly {:status :absent :rows {} :source {}
                                                      :reason :no-pinned-source})
     #'placement-adapter/retain-sources! (fn [p _] p)
     #'selection-world/capture-census (constantly {:fixture true})
     #'runtime/run-ordinary-opportunity-with-task! runner}
    (fn []
      (#'runtime/run-ordinary-opportunity!
       {:outer/state-path (.getPath state-path)
        :run-record-dir (.getPath run-record-dir)}))))

(deftest selection-pends-and-next-selection-learns
  (testing "the next selection consumes the previous click and creates its own pending row"
    (let [root (temp-dir)
          state-file (io/file root "state.edn")
          records (doto (io/file root "records") .mkdirs)
          old-dir (doto (io/file root "old-run") .mkdirs)
          first-opts (atom nil)]
      (invoke-missing-task state-file records old-dir old-observation
                           (fn [opts] (reset! first-opts opts) {:ran true}))
      (let [after-first (outer-state/read-state makeup state-file)
            first-run-id (:run-id @first-opts)
            pending (:pending after-first)]
        (is (= first-run-id (:run-id pending)))
        (is (= "old-run" (:giraffe/run-id pending)))
        (is (= :ready (get-in pending [:selection :cascade-id])))
        ;; The first click's completion evidence, as its run would have
        ;; published it: sealed stream, pinned record, index row.
        (publish-completed-run! records first-run-id related-classification)
        (let [current-dir (doto (io/file root "current-run") .mkdirs)
              second-opts (atom nil)
              second-result
              (with-redefs-fn
                {#'runtime/previous-giraffe-observation (fn [_ _ _] old-observation)}
                #(invoke-missing-task state-file records current-dir current-observation
                                      (fn [opts] (reset! second-opts opts) {:ran true})))
              after-second (outer-state/read-state makeup state-file)]
          (testing "click 2 consumes the sealed completion"
            (is (= 1 (:click-count after-second)))
            ;; Step 2b (cbebb69bd): the learned state no longer carries counts.
            (is (not (contains? after-second :c)))
            (is (not (contains? after-second :gain-counts)))
            (is (not (contains? after-second :state-counts)))
            (is (= :applied (get-in second-result [:outer/selection :outer/learning :status]))
                (pr-str (:outer/learning second-result)))
            (is (= :related (get-in second-result [:outer/selection :outer/learning :ending-class])))
            (is (= :related
                   (get-in after-second [:outer/consumptions first-run-id :ending :ending-class])))
            ;; R14: with the trial open, this click is a trial click; the
            ;; trial's one enacted action has its ending, so the choice is
            ;; :stop and no run is fired (the runner is never called).
            (is (nil? @second-opts))
            (is (nil? (:pending after-second))))
          (testing "the following selection closes the stopped trial and pends its own row"
            (let [third-dir (doto (io/file root "third-run") .mkdirs)
                  third-opts (atom nil)]
              (invoke-missing-task state-file records third-dir current-observation
                                   (fn [opts] (reset! third-opts opts) {:ran true}))
              (let [after-third (outer-state/read-state makeup state-file)]
                (is (some? (:run-id @third-opts)))
                (is (= (:run-id @third-opts) (get-in after-third [:pending :run-id])))
                (is (not= first-run-id (:run-id @third-opts)))
                (is (= 1 (count (:outer/closed-trials after-third))))))))))))

(deftest missing-run-record-defers-without-replacing-pending
  (let [root (temp-dir)
        state-file (io/file root "state.edn")
        records (doto (io/file root "records") .mkdirs)
        old-dir (doto (io/file root "old-run") .mkdirs)
        first-opts (atom nil)]
    (invoke-missing-task state-file records old-dir old-observation
                         (fn [opts] (reset! first-opts opts) {:ran true}))
    (let [first-run-id (:run-id @first-opts)
          before (slurp state-file)
          current-dir (doto (io/file root "current-run") .mkdirs)
          runner-called (atom false)]
      ;; Completion is sealed in the stream, but the run's own record file —
      ;; the evidence the consumption pins — was never written.
      (publish-stream-only! records first-run-id)
      (let [result (invoke-missing-task state-file records current-dir current-observation
                                        (fn [_] (reset! runner-called true) {:ran true}))
            learning (:outer/learning result)]
        ;; The typed reason is :run-record-absent: the sealed stream proves
        ;; the run closed, so this is not :run-completion-absent; what is
        ;; missing is the record itself, which waiting can clear — it is in
        ;; trial-awaiting-ending-reasons, not 5h's unrecoverable set — so the
        ;; click defers, the runner never runs, and the pending is kept.
        (is (= :trial-awaiting-ending (:outcome result)) (pr-str result))
        (is (= :deferred (:status learning)))
        (is (= :run-record-absent (:reason learning)))
        (is (false? @runner-called))
        (is (= before (slurp state-file)))
        (is (= first-run-id
               (get-in (outer-state/read-state makeup state-file) [:pending :run-id])))))))

(deftest gain-is-observed-only-after-selected-task-closes
  (let [before (observation "before" [candidate {:target "M-other" :reach 1/2}]
                            {"M-selected" {:status :ready :unblocks 0 :cone 0}
                             "M-other" {:status :not-ready :unblocks 0 :cone 0}})
        still-open (observation "open" [candidate {:target "M-other" :reach 1/2}]
                                {"M-selected" {:status :ready :unblocks 0 :cone 0}
                                 "M-other" {:status :ready :unblocks 0 :cone 0}})
        closed-one (update still-open :field #(vec (remove (fn [c]
                                                             (= "M-selected" (:target c))) %)))
        closed-several (assoc closed-one
                              :field [{:target "M-other" :reach 1/2}
                                      {:target "M-third" :reach 1/2}]
                              :facts {"M-other" {:status :ready}
                                      "M-third" {:status :ready}})]
    (is (= :none (#'runtime/ready-gain before still-open "M-selected")))
    (is (= :one (#'runtime/ready-gain before closed-one "M-selected")))
    (is (= :several (#'runtime/ready-gain before closed-several "M-selected")))))

(deftest caller-task-never-touches-outer-state
  (let [root (temp-dir)
        state-file (io/file root "state.edn")
        _ (spit state-file "sentinel\n")
        received (atom nil)]
    (with-redefs-fn
      {#'runtime/run-ordinary-opportunity-with-task!
       (fn [opts] (reset! received opts) {:ran true})}
      #(is (= {:ran true}
              (dissoc (#'runtime/run-ordinary-opportunity!
                        {:task {:id "M-caller"} :outer/state-path (.getPath state-file)})
                      :selection-record))))
    (is (= "sentinel\n" (slurp state-file)))
    (is (= {:id "M-caller"} (:task @received)))))

(deftest retained-qualified-already-satisfied-advances-c
  ;; Hermetic restatement (E-kimi-task-635): the close judgment, occurrence
  ;; and outer selection are constructed rows in the shapes
  ;; run-ending-classification/classify reads — the qualified arm carries the
  ;; runner-validated grounded commit
  ;; (stop-line/producer-qualified-already-satisfied?) and classify derives
  ;; :related from the :associated outer relation. The previous form read
  ;; live attempt and run files under data/wm-full-loop-machinery-156 and
  ;; data/wm-runs (close sha be384ea7…, route sha 55642cfe…, record sha
  ;; 0d11787a…); nothing is read from live data at run time now.
  (let [target "M-selected"
        occurrence {:schema :wm/action-transition-occurrence-v2
                    :run/id "retained-already-satisfied"
                    :cohort/id "cohort" :attempt/id "attempt-001"
                    :transition/id "transition-00000000-0000-0000-0000-000000000001"
                    :action/id "action-00000000-0000-0000-0000-000000000002"
                    :action/value {:target target}
                    :action/value-sha256 (identity/digest {:target target})
                    :action-at "2026-10-29T00:00:00Z"}
        judgment {:outcome :already-satisfied :grounded? false :artifact-only? false
                  :failure-kind :already-satisfied :occurrence occurrence}
        grounded-commit {:repo "futon2" :sha "b1a049d7d4f84f63be696872d86e8827b1a049d7"}
        outer-selection {:selection {:selected candidate} :selected-relation :associated}
        classification (run-ending/classify
                        {:close (assoc judgment :grounded-commit grounded-commit)
                         :outer-selection outer-selection})
        root (temp-dir)
        records (doto (io/file root "records") .mkdirs)
        current-dir (doto (io/file root "current-run") .mkdirs)
        run-id "retained-already-satisfied"
        ;; Production retained selections always carry their Makeup pin.
        selected {:makeup/sha256 (:makeup/sha256 makeup)
                  :cascade-index 0 :cascade-id :ready :steps [:ready-gate]
                  :selection {:selected candidate}
                  :focus "WM" :selected-relation :associated}
        state (assoc (outer-state/init-state makeup)
                     :pending {:run-id run-id :giraffe/run-id "old-run"
                               :selection selected})]
    (publish-completed-run! records run-id classification)
    (let [learned (with-redefs-fn
                    {#'runtime/previous-giraffe-observation
                     (fn [_ _ _] old-observation)}
                    #(#'runtime/resolve-pending-learning
                      {:run-record-dir (.getPath records)} makeup state current-dir
                      current-observation))]
      (is (= :related (:class classification)) (pr-str classification))
      (is (= :applied (:status learned)) (pr-str learned))
      ;; Step 2b (cbebb69bd) retired the learned state's counts: what the
      ;; consumption advances today is the click count, and the learned C
      ;; is replayed from the consumption receipts (task-learned-model),
      ;; this one carrying the observed :related ending.
      (is (= 1 (get-in learned [:state :click-count])))
      (is (not (contains? (:state learned) :c)))
      (is (= :related
             (get-in learned [:state :outer/consumptions run-id :ending :ending-class]))))
    ;; The unrecoverable arm: a sealed stream whose ending class is absent
    ;; (a recorded :unknown receipt the record cannot derive on read). R14
    ;; piece 5h (87989d9d7) made this reason a click-level discharge
    ;; (outer-state/discharge-absent-ending wraps the click's call);
    ;; resolve-pending-learning itself is unchanged and still defers with
    ;; :terminal-ending-class-absent, which is what this level asserts.
    (let [absent-records (doto (io/file root "absent-records") .mkdirs)
          absent-classification {:schema :wm/run-ending-classification-receipt-v1
                                 :status :recorded :class :unknown
                                 :close-projection {:outcome :already-satisfied}}]
      (publish-completed-run! absent-records run-id absent-classification)
      (let [deferred (with-redefs-fn
                       {#'runtime/previous-giraffe-observation
                        (fn [_ _ _] old-observation)}
                       #(#'runtime/resolve-pending-learning
                         {:run-record-dir (.getPath absent-records)} makeup state current-dir
                         current-observation))]
        (is (= :deferred (:status deferred)) (pr-str deferred))
        (is (= :terminal-ending-class-absent (:reason deferred)))
        (is (= :terminal-ending-class-unavailable
               (get-in deferred [:classification-absence :reason])))
        (is (= state (:state deferred)))))))
