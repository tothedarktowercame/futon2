(ns futon2.aif.outer-consumption-test
  (:require [clojure.test :refer [deftest is testing use-fixtures]]
            [clojure.edn :as edn] [clojure.java.io :as io]
            [futon2.aif.outer-state :as state]
            [futon2.aif.outer-pending-observation :as pending]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-observation :as observation]
            [futon2.aif.outer-refusal-index :as durable]
            [futon2.aif.focus-receipt :as focus]
            [futon2.aif.area-focus :as area-focus]
            [futon2.aif.operator-focus :as operator-focus]
            [futon2.aif.placement-adapter :as placement-adapter]
            [futon2.aif.outer-select :as select]
            [futon2.test-support.runner-fixture :as fixture]
            [futon2.aif.hermetic-repair-fixture :as hermetic]))
(use-fixtures :once fixture/with-hermetic-traces hermetic/with-hermetic-stores)
(def run-id "2026-10-29-f74df9cc-c27b-420b-91ec-7a32db708c41")

;; The fixture state's makeup history, each link written by the code's own
;; migrate-makeup-pin + write-makeup-migration! (never by hand):
;;   pending selection pinned to 4928... (pre-precision makeup)
;;   -> f312... :precision-extension, receipt 59a7... (old state 240ae86b
;;      restated as d8f86776, kimi-5 E-649)
;;   -> e596... :learned-rate-extension adding :eta-e :omega-e :e-seed with
;;      the live makeup's values (5bd42d917 reads them with no default),
;;      receipt 2caf..., old state 59a7c7bf (claude-32, 2026-12-12).
;; Neither migration alone takes 4928 to e596: check-makeup-extension!
;; allows one shape per migration, so the pending is reached only by the
;; chain (claude-11 ruling (iv), 2026-12-12).
(def pin-4928 "4928454fcc104af7d4ca2403edf2d8c62ab242c8864488864f0122bb5889ffa1")
(def pin-f312 "f312583522597c49b4134b08c4a186a013baaaa12a6f1c332fe9875e57f58e3a")
(def receipt-59a7 "outer-state.edn.makeup-migration-59a7c7bf76eea185c242475a4332e0a1fd25ce4036fabad158825128cab411bc.edn")
(def receipt-2caf "outer-state.edn.makeup-migration-2caf9e47d2d37fed072392fe253ff6f1f0dc6e4de756d167c4aada1e14d0b825.edn")

(defn- constructed-r1
  "Constructed R1 for the run's outer selection: 2c7b1a672 made selection
  require an r1-of, and futon3c (futon3c.cascade.live-r1/item-r1) is not on
  this classpath, so the test supplies one through the *r1-of* seam
  (outer_select.clj:422-444), as outer-selection-history-test does (24cf4f566).
  Every item is :linked at :below 1: q = 1 scores exactly the pre-R1 point
  mass (selection_r1_test/linked-q-one-gives-the-unlinked-g)."
  [_]
  {:status :linked :below 1 :benefits ["fixture-benefit"]
   :by-benefit [{:benefit "fixture-benefit" :below 1}]
   :log-hash "fixture" :calibration #{:fixture}})
(defn read-edn [p] (edn/read-string (slurp p)))
(defn copy-fixture []
  (let [source (.getParentFile (io/file (io/resource "fixtures/outer-consumption/README.md")))
           ;; resolved from a FILE resource: a directory resource enters the
           ;; Test Registry closure as an entry it cannot hash and the warrant
           ;; dies on it (zai-16, 2026-09-17; cascade_sources/load-declared)
        root (.toFile (java.nio.file.Files/createTempDirectory "outer-consumption-" (make-array java.nio.file.attribute.FileAttribute 0)))]
    (doseq [file (file-seq source) :when (.isFile file)
              :let [_ (io/resource (str "fixtures/outer-consumption/"
                                        (.relativize (.toPath source) (.toPath file))))]]
      (let [target (io/file root (str (.relativize (.toPath source) (.toPath file))))]
        (io/make-parents target) (io/copy file target)))
    root))
(defn makeup [root]
  ;; Migration evidence retains the fixture declaration identity, not the
  ;; test copy's physical location: the pinned receipt's :new-makeup names
  ;; the literal fixture path below (the receipt was re-derived with the
  ;; code's own state/migrate-makeup-pin, E-kimi-task-633, after b13461d2e
  ;; turned state/default-makeup-path into a scratch path under :test).
  ;; No canonical state/record is read.
  (assoc (state/load-makeup (io/file root "outer-makeup.edn"))
         :makeup/path "fixtures/outer-consumption/outer-makeup.edn"))
(defn current-observation []
  (let [{:keys [observation relation-classes]}
        (read-edn (io/resource "fixtures/q6-reselection/preview.edn"))]
    (assoc observation :relation (fn [_ target] (get relation-classes target)))))
(defn approx [a b] (< (Math/abs (- (double a) (double b))) 1e-12))

(defonce ^:private giraffe-loader
  ;; The retained Giraffe run under the fixture is verified by Giraffe's own
  ;; verifier, which lives in futon3c. The serving JVM has that source root;
  ;; this isolated process adds it, as outer_observation_test does, without
  ;; making futon2 depend on futon3c.
  (doto (clojure.lang.DynamicClassLoader.
         (.getContextClassLoader (Thread/currentThread)))
    (.addURL (.toURL (.toURI (io/file "/home/joe/code/futon3c/src"))))))

(defn- actual-var [symbol]
  (with-bindings {clojure.lang.Compiler/LOADER giraffe-loader}
    (requiring-resolve symbol)))

(deftest retained-run-consumed-and-replaced-atomically-on-real-outer-path
  (binding [observation/*resolve-var* actual-var]
  (let [root (copy-fixture) m (makeup root) state-path (io/file root "outer-state.edn")
        ;; e42c1786b ("Defer outer learning without terminal ending class")
        ;; deliberately retired what this deftest originally pinned: an
        ;; unclassified ending is no longer consumed as :not-yet-evaluated —
        ;; observe defers :terminal-ending-class-absent and consume-observation
        ;; refuses :outer-ending-unclassified. The guarded behaviour that
        ;; remains is exactly-once atomic consumption of a CLASSIFIED ending,
        ;; so classify the fixture run's record (the same control
        ;; verified-terminal-class-is-used publishes) and re-pin its index row.
        record-file (io/file root (str "tick-run-record-" run-id ".edn"))
        index (io/file root "reading-policy-class-history-index.ednl")
        _ (spit record-file (pr-str (assoc (read-edn record-file) :run-ending-classification
                                           {:schema :wm/run-ending-classification-receipt-v1
                                            :status :recorded :class :related})))
        _ (spit index (str (pr-str (assoc (read-edn index) :record-sha256 (durable/sha256-file record-file))) "\n"))
        before (state/read-state m state-path) old-pending (:pending before)
        current (current-observation) current-dir (io/file root "current")
        ;; Outer selection contacts a seat (the operator-focus reader) before
        ;; the runner starts, and dispatch! refuses a WM-run contact without
        ;; a run-local job ledger (:wm-job-ledger-unavailable). The focus read
        ;; is not the thing under test here — the consumption of the ending
        ;; is — so supply a fresh retained manifest (as-of = decision-as-of,
        ;; age 0 <= 60 min), which acquire-focus! reuses without contacting
        ;; the reader. The remaining stubs: area-focus/load-corpus (the
        ;; observation itself is stubbed below, so the corpus never reaches a
        ;; scorer) and placement-adapter/default-paths (missing files are a
        ;; typed :absent placement fact, as on a code root without A1 reads).
        as-of "2026-10-28T12:00:00Z"
        focus-root (.toFile (java.nio.file.Files/createTempDirectory
                             "outer-consumption-focus-"
                             (make-array java.nio.file.attribute.FileAttribute 0)))
        _ (operator-focus/write-manifest!
           focus-root {:as-of as-of :result {:status :present :ranked [{:area "WM"}]}})
        opts {:outer/state-path (str state-path) :run-record-dir (str root)
              :run-id "click51-test"
              :decision-as-of as-of
              :operator-focus/manifest-dir (str focus-root)}
        ending (pending/observe root run-id)
        prev (#'runtime/previous-giraffe-observation current-dir m old-pending)
        obs (#'runtime/learning-observation old-pending prev)
        gain (#'runtime/ready-gain prev current (get-in old-pending [:selection :selection :selected :target]))
        captured (atom nil)
        result (binding [select/*r1-of* constructed-r1]
                 (with-redefs-fn
                  {#'state/load-makeup (constantly m)
                   #'runtime/find-giraffe-run (constantly current-dir)
                   #'observation/outer-observation (constantly current)
                   #'focus/read-inputs (constantly {}) #'focus/relation-context (constantly {})
                   #'area-focus/load-corpus (fn [& _] {})
                   #'placement-adapter/default-paths
                   {:tsv (str (io/file focus-root "placements.tsv"))
                    :classes (str (io/file focus-root "classes.tsv"))}
                   #'runtime/run-ordinary-opportunity-with-task!
                   (fn [o] (reset! captured o) {:status :before-author})}
                  #(#'runtime/run-ordinary-opportunity! opts)))
        after (state/read-state m state-path)
        repeated (state/consume-observation m after old-pending obs (assoc ending :observed-gain gain))]
    (is (= :before-author (:status result)) (pr-str result))
    (is (= :related (:ending-class ending)))
    (is (nil? (:classification-absence ending)))
    (is (= 0 (:click-count before)))
    (is (= 1 (:click-count after)))
    ;; M-cascade-live-causal step 2b retired the durable learned counts: the
    ;; consumption receipt is the learning record and next-state drops the
    ;; old count keys from the state it returns.
    (is (not (contains? after :c)))
    (is (not (contains? after :state-counts)))
    (is (not (contains? after :gain-counts)))
    ;; The observed gain still travels with the receipt's ending.
    (is (= gain (get-in after [:outer/consumptions run-id :ending :observed-gain])))
    (is (= "click51-test" (get-in after [:pending :run-id])))
    (is (= (get-in @captured [:outer/selection :outer/learning :receipt])
           (get-in after [:outer/consumptions run-id])))
    (is (= :already-consumed (:status repeated)))
    (is (= after (:state repeated)))
    ;; The existing Q6/reading reselection replaces this same click's pending
    ;; target without learning the predecessor a second time.
    ((:selected-target-reading-reselect-fn @captured)
     {:target (get-in @captured [:task :id]) :kind :repeat-choice-after-refusal})
    (let [reselected (state/read-state m state-path)]
      (is (= 1 (:click-count reselected)))
      (is (= "M-peradam-grounding"
             (get-in reselected [:pending :selection :selection :selected :target])))
      (is (= (:outer/consumptions after) (:outer/consumptions reselected))))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"Outer state refused"
                         (state/replace-pending before {:run-id "overwrite"})))
    (println :consumption {:click-count (:click-count after) :gain gain
                          :target (get-in after [:pending :selection :selection :selected :target])}))))
(deftest migration-receipt-with-a-different-new-makeup-is-refused
  ;; checked-migration? compares the loaded makeup to the receipt's
  ;; :new-makeup and recomputes the changed learning parameters from the
  ;; pinned makeups. A receipt whose :new-makeup differs in any key other
  ;; than the agreed fixture :makeup/path is not this state's migration
  ;; evidence and must be refused.
  (let [root (copy-fixture)
        m (makeup root)
        state-path (io/file root "outer-state.edn")
        receipt-file (io/file root receipt-2caf)
        tampered (assoc-in (read-edn receipt-file) [:new-makeup :default-reach] 3/4)]
    (spit receipt-file (pr-str tampered))
    (is (= :invalid-migration-receipt
           (try (state/read-state m state-path)
                :unexpected-success
                (catch clojure.lang.ExceptionInfo e (:kind (ex-data e))))))))

(defn- advance
  "next-state on the fixture's durable state, read from ROOT, for the pending
  selection (optionally re-pinned to PIN): the click count it reaches, or the
  refusal's data."
  ([root] (advance root nil))
  ([root pin]
   (let [m (makeup root)
         st (state/read-state m (io/file root "outer-state.edn"))
         selection (cond-> (get-in st [:pending :selection]) pin (assoc :makeup/sha256 pin))]
     (try (:click-count (state/next-state m st selection nil nil))
          (catch clojure.lang.ExceptionInfo e (ex-data e))))))

(deftest two-link-chain-reaches-the-pending-pin
  ;; The pending selection is pinned to 4928 and the state to e596; only the
  ;; chain 4928 -> f312 (59a7) -> e596 (2caf) joins them. The full consumption
  ;; on this chain is retained-run-consumed-and-replaced-atomically-on-real-outer-path.
  (let [root (copy-fixture)
        st (state/read-state (makeup root) (io/file root "outer-state.edn"))]
    (is (= pin-4928 (get-in st [:pending :selection :makeup/sha256])))
    (is (= 1 (advance root)))))

(deftest tampered-older-link-refuses
  ;; The older receipt still joins its neighbours (same shas, same makeups)
  ;; but fails its own pair's checks: it claims a learning-parameter change
  ;; the makeups do not carry, or carries an old makeup outside the one-shape
  ;; rule. Either way the chain is broken at 59a7 and the refusal says so.
  (doseq [[label tamper] [[:claims-a-change #(assoc % :learning-parameters-equal false)]
                          [:not-one-shape #(assoc-in % [:old-makeup :default-reach] 3/4)]]]
    (let [root (copy-fixture)
          file (io/file root receipt-59a7)
          _ (spit file (pr-str (tamper (read-edn file))))
          refusal (advance root)]
      (is (= :pending-makeup-migration-required (:kind refusal)) (str label))
      (is (= :link-refused (:end refusal)) (str label))
      (is (= [:checked :refused] (mapv :status (:chain refusal))) (str label)))))

(deftest pin-not-on-the-chain-refuses
  (let [root (copy-fixture)
        refusal (advance root (apply str (repeat 64 "0")))]
    (is (= :pending-makeup-migration-required (:kind refusal)))
    ;; Followed to the end: both receipts checked, then no receipt for the
    ;; state 59a7 migrated from (240ae86b's restatement d8f86776).
    (is (= [:checked :checked] (mapv :status (:chain refusal))))
    (is (= :receipt-absent (:end refusal))))
  (testing "a receipt whose predecessor is a state already on the chain is a cycle"
    (let [root (copy-fixture)
          file (io/file root receipt-59a7)
          _ (spit file (pr-str (assoc (read-edn file) :old-state-sha256
                                      "2caf9e47d2d37fed072392fe253ff6f1f0dc6e4de756d167c4aada1e14d0b825")))
          refusal (advance root (apply str (repeat 64 "0")))]
      (is (= :cycle (:end refusal))))))

(deftest single-step-migration-unchanged
  ;; With only the newest receipt present the walk reads nothing older: a pin
  ;; equal to that receipt's old makeup is accepted, as before the chain, and
  ;; the original 4928 pin is now refused for want of the 59a7 receipt.
  (let [root (copy-fixture)]
    (.delete (io/file root receipt-59a7))
    (is (= 1 (advance root pin-f312)))
    (let [refusal (advance root)]
      (is (= :pending-makeup-migration-required (:kind refusal)))
      (is (= :receipt-absent (:end refusal)))
      (is (= [pin-f312] (mapv :old-makeup-sha256 (:chain refusal)))))))

(deftest in-flight-and-tampered-records-defer
  (let [root (copy-fixture) stream (io/file root "run-stream.edn")
        saved (slurp stream) file (io/file root (str "tick-run-record-" run-id ".edn"))
        ;; The fixture's 2026-10-29 start predates this JVM, so it is
        ;; provably abandoned (:run-abandoned) under the restart rule; a run
        ;; this JVM fired stays :run-in-flight. Rewrite only the timestamp.
        fresh-started (pr-str {:event :started :run/id run-id
                               :startedAt (str (java.time.Instant/now))})]
    (spit stream (str fresh-started "\n"))
    (is (= :run-in-flight (:reason (pending/observe root run-id))))
    (spit stream saved)
    (spit file (pr-str (assoc (read-edn file) :failure {:kind :fabricated})))
    (is (= :run-record-tampered (:reason (pending/observe root run-id))))
    (spit file "{")
    (is (= :run-record-unreadable (:reason (pending/observe root run-id))))))

(deftest verified-terminal-class-is-used
  (let [root (copy-fixture) file (io/file root (str "tick-run-record-" run-id ".edn"))
        index (io/file root "reading-policy-class-history-index.ednl")]
    ;; Control for the already-classified arm. It uses the real record shape
    ;; and re-publishes its pin, rather than treating a changed record as trusted.
    (spit file (pr-str (assoc (read-edn file) :run-ending-classification
                             {:schema :wm/run-ending-classification-receipt-v1
                              :status :recorded :class :related})))
    (spit index (str (pr-str (assoc (read-edn index) :record-sha256 (durable/sha256-file file))) "\n"))
    (is (= :related (:ending-class (pending/observe root run-id))))))
