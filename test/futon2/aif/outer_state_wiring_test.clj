(ns futon2.aif.outer-state-wiring-test
  (:require [futon2.aif.outer-menu-fixture :as menu-fixture]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.previous-run :as previous]
            [futon2.aif.reading-policy-class-history-index :as history]
            [futon2.aif.run-ending-classification :as run-ending]))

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
