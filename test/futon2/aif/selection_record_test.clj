(ns futon2.aif.selection-record-test
  (:require [clojure.test :refer [deftest is testing use-fixtures]]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.java.io :as io]
            [futon2.aif.area-focus :as area-focus]
            [futon2.aif.selection-record :as store]
            [futon2.aif.previous-run :as previous]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-select :as select]
            [futon2.aif.outer-state :as state]
            [futon2.aif.outer-observation :as observation]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.trial-click-t-test :as tct]
            [wm-run-facts :as facts]))

(defn temp-dir []
  (.toFile (java.nio.file.Files/createTempDirectory "selection-record-test" (make-array java.nio.file.attribute.FileAttribute 0))))
(def section
  {:construction {:policy-count 1} :classes [] :cascades []
   :chosen-class "class-1" :selection {:selected {:target "M-task"}}
   :choice-input-digest {:sha256 "unchanged" :covers {:focus "M-focus"}}
   :outcome {:status :chosen}})
(def opts {:run-id "first" :startedAt "2026-11-01T12:00:00Z"})
(def snap {:open-task-ids #{"M-task"} :patterns #{} :seats #{}})

(deftest immutable-decision-completion-and-predecessor
  (let [dir (temp-dir)
        ref (store/write-decision! dir opts section {:status :refused :kind :repeat-choice})
        record (store/read-reference ref)
        before (slurp (:path ref))
        p (previous/selection-predecessor dir "second" "2026-11-01T12:01:00Z")
        exported (facts/selection-facts-for-record
                  {:outer/selection (assoc section :previous p)} "fixture" snap {})]
    (is (= :refused (:outcome p)))
    (is (= "unchanged" (:choice-input-digest p)))
    (is (= "class-1" (:chosen-class p)))
    (is (= "refused" (get-in exported [:facts "previousOutcome"])))
    (is (= "unchanged" (get-in exported [:facts "previousInputDigest"])))
    (is (= {"target" "M-task" "cascade" "class-1"} (get-in exported [:facts "previousChoice"])))
    (is (= "not-run" (get-in (facts/selection-facts-for-record record (:path ref) snap {}) [:diagnostics :workRunStatus])))
    (store/complete! ref {:status :refused})
    (is (= before (slurp (:path ref))))
    (is (= (:sha256 ref) (store/file-sha (:path ref))))
    (is (thrown? java.nio.file.FileAlreadyExistsException
                 (store/write-decision! dir opts section {:status :chosen})))
    (spit (:path ref) "{}")
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"does not match" (store/read-reference ref)))
    (is (= :not-recomputable (:status (previous/selection-predecessor dir "second" "2026-11-01T12:01:00Z"))))))

(deftest tick-reference-is-authoritative-and-completion-proves-work
  (let [full-section (assoc section
                            :q6 {:status :present}
                            :world-census {:missions 1})
        dir (temp-dir) ref (store/write-decision! dir opts full-section {:status :chosen})
        tick (io/file dir "tick.edn")
        record {:run/id "first" :selection-record ref :outer/selection section}
        projected (facts/selection-facts-for-record record (str tick) snap {})]
    (testing "the tick may omit carriers retained by its immutable authority"
      (is (facts/selection-projection-agrees? section full-section))
      (is (nil? (get-in projected [:diagnostics :selectionRecordDisagreement]))))
    (testing "a changed or invented projected field remains a loud fault"
      (is (false? (facts/selection-projection-agrees?
                   (assoc section :chosen-class "wrong") full-section)))
      (is (false? (facts/selection-projection-agrees?
                   (assoc section :invented true) full-section))))
    (is (= {"target" "M-task" "cascade" "class-1"} (get-in projected [:facts "currentChoice"])))
    (is (= {"not-recomputable" "selection-reselected-after-decision"}
           (get-in (facts/selection-facts-for-record (assoc record :outer/selection {:chosen-class "wrong"}) (str tick) snap {})
                   [:facts "currentChoice"])))
    (spit tick (pr-str record))
    (store/complete! ref {:run-record tick :outcome :incomplete})
    (is (= {:status :present :outcome :invalid :raw :incomplete}
           (:outcome (previous/selection-predecessor dir "second" "2026-11-01T12:01:00Z"))))
    (is (= (store/file-sha tick) (get-in (edn/read-string (slurp (str (:path ref) ".completion.edn"))) [:tick-record :sha256])))
    (spit (:path ref) "{}")
    (is (thrown? clojure.lang.ExceptionInfo (facts/selection-facts-for-record record (str tick) snap {})))))

(deftest predecessor-carries-the-completions-recorded-ending
  (testing "a verified completion's :end-status is carried, typed as the Q6 terminal types it"
    (let [dir (temp-dir)
          ref (store/write-decision! dir opts section {:status :chosen})
          tick (io/file dir "tick.edn")]
      (spit tick (pr-str {:run/id "first" :selection-record ref :outer/selection section}))
      (store/complete! ref {:run-record tick :outcome :build-failed})
      (let [p (previous/selection-predecessor dir "second" "2026-11-01T12:01:00Z")]
        (is (= :present (:status p)))
        ;; :build-failed is not a RunOutcome the typing knows (CloseOutcomeImage
        ;; keeps it at invalid): typed, with the raw ending kept, never :changed.
        (is (= {:status :present :outcome :invalid :raw :build-failed} (:outcome p))))))
  (testing "a :refused end-status carries :refused and triggers the Q6 repeat-refusal rule"
    (let [dir (temp-dir)
          ref (store/write-decision! dir opts section {:status :chosen})
          tick (io/file dir "tick.edn")]
      (spit tick (pr-str {:run/id "first" :selection-record ref :outer/selection section}))
      (store/complete! ref {:run-record tick :outcome :refused})
      (let [p (previous/selection-predecessor dir "second" "2026-11-01T12:01:00Z")
            outcome (:outcome p)
            digest (previous/selection-inputs-digest [] {} nil nil)
            terminal (previous/seal {:schema previous/terminal-schema
                                     :run/id "first" :startedAt "2026-11-01T12:00:00Z"
                                     :choice {:status :present
                                              :policy-key [:wm/reading-policy-v1 "policy"]
                                              :target "M-task"}
                                     :outcome outcome
                                     :input-digest digest})
            predecessor (previous/seal {:schema previous/predecessor-schema
                                        :run/id "second" :startedAt "2026-11-01T12:01:00Z"
                                        :status :present :previous terminal})
            decided (previous/exclusion predecessor [] {} nil nil)]
        (is (= {:status :present :outcome :refused :raw :refused} outcome))
        (is (= :forbidden (get-in decided [:carrier :status])))
        (is (= :previous-choice-refused-on-same-inputs (get-in decided [:carrier :reason]))))))
  (testing "no completion sidecar keeps the typed absence, never an ending"
    (let [dir (temp-dir)]
      (store/write-decision! dir opts section {:status :chosen})
      (let [p (previous/selection-predecessor dir "second" "2026-11-01T12:01:00Z")]
        (is (= :present (:status p)))
        (is (= {:status :absent :reason :selection-work-entry-unretained} (:outcome p))))))
  (testing "a sidecar whose tick record is absent keeps its typed :work-record-not-produced"
    (let [dir (temp-dir)
          ref (store/write-decision! dir opts section {:status :chosen})]
      (store/complete! ref {:outcome :build-failed})
      (let [p (previous/selection-predecessor dir "second" "2026-11-01T12:01:00Z")]
        (is (= :present (:status p)))
        (is (= {:status :absent :reason :work-record-not-produced} (:outcome p)))))))

(use-fixtures :each menu-fixture/with-fixture-constructor)

(defn- enactable-selection
  "A selection the R14 trial can open, for the selector stubs that reach the
  runner: trial-click-t-test's fixture-selection (outer-select/select on
  chain-makeup over FIELD, enactment pinned). SECTION carries no
  :policy-posterior, so task-trial/open-trial refuses
  :trial-policy-posterior-absent (ca04912ef) before the runner is entered.
  FIELD [\"T-10\" \"T-08\"] selects T-08, [\"T-10\"] selects T-10, each under its
  own class."
  ([] (enactable-selection ["T-10" "T-08"]))
  ([field] (@#'tct/fixture-selection (@#'tct/chain-obs field))))

(defn call-ordinary [dir selector inner]
  (with-redefs-fn
    {#'runtime/find-giraffe-run (constantly dir)
     #'state/load-makeup (constantly {:makeup/sha256 "makeup-pin"})
     ;; No focus manifest under the test data root, so the real call would
     ;; dispatch a reader; nil is the runtime's typed focus absence.
     #'area-focus/acquire-focus! (constantly nil)
     #'state/read-state (fn [& _] {})
     #'state/write-state! (fn [& _] nil)
     #'runtime/resolve-pending-learning (fn [& _] {:status :none :state {}})
     #'observation/outer-observation (fn [_] {:giraffe/run-id "pinned-pass" :focus "M-focus" :relation (fn [& _] :associated)})
     #'select/select selector
     #'runtime/run-ordinary-opportunity-with-task!
     (fn [o]
       (let [ref (when-let [retain! (:selection-record/retain-fn o)]
                   (retain! {:kind :runner-execution
                             :id "ea1-fixture--attempt-001"}))]
         (inner (cond-> o ref (assoc :selection-record ref)))))}
    #(#'runtime/run-ordinary-opportunity! (assoc opts :run-record-dir dir))))

(deftest refusal-retained-and-success-retained-before-inner-entry
  (let [dir (temp-dir)
        result (call-ordinary dir
                 (fn [& _] (throw (ex-info "refused" {:kind :test-refusal :selection-evidence section})))
                 (fn [_] (throw (AssertionError. "inner ran"))))
        record (store/read-reference (:selection-record result))]
    (is (= :test-refusal (get-in record [:selection-outcome :kind])))
    (is (= section (select-keys (:outer/selection record) (keys section))))
    (is (empty? (filter #(str/starts-with? (.getName %) "tick-") (.listFiles dir)))))
  (let [dir (temp-dir)
        chosen (enactable-selection)
        result (call-ordinary dir (fn [& _] chosen)
                 (fn [o]
                   (is (= :chosen (get-in (store/read-reference (:selection-record o)) [:selection-outcome :status])))
                   (let [tick (io/file dir "tick.edn")]
                     (spit tick (pr-str {:selection-record (:selection-record o)}))
                     {:run-record tick :outcome :incomplete})))
        tick (edn/read-string (slurp (:run-record result)))]
    (is (= (:selection-record result) (:selection-record tick)))
    (is (= (:chosen-class chosen) (get-in (store/read-reference (:selection-record tick)) [:outer/selection :chosen-class])))))

(deftest no-giraffe-and-meta-bypass-are-retained
  (let [dir (temp-dir)]
    (with-redefs [runtime/find-giraffe-run (constantly nil)]
      (is (= :no-verified-giraffe-run
             (get-in (store/read-reference (:selection-record (#'runtime/run-ordinary-opportunity! (assoc opts :run-record-dir dir))))
                     [:selection-outcome :kind])))))
  (let [dir (temp-dir)]
    (with-redefs-fn {#'runtime/resolve-medic-authority (constantly {:status :refused :reason :test-authority})}
      #(let [result (runtime/run-opportunity! (assoc opts :run-record-dir dir))
             record (store/read-reference (:selection-record result))]
         (is (= {:status :not-exercised :path :authority-refusal :reason :test-authority} (:selection-outcome record)))
         (is (.isFile (io/file (get-in result [:selection-completion :path]))))))))

(deftest reading-reselection-retains-a-chain-and-tick-names-terminal
  (let [dir (temp-dir) n (atom 0) root-ref (atom nil)
        first-sel (enactable-selection)
        next-sel (enactable-selection ["T-10"])
        result (call-ordinary dir
                 (fn [& _] (if (= 1 (swap! n inc)) first-sel next-sel))
                 (fn [opts]
                   (reset! root-ref (:selection-record opts))
                   ((:selected-target-reading-reselect-fn opts)
                    {:target (get-in first-sel [:selection :selected :target]) :kind :reader-refused})
                   (let [current @(:reading-reselection/state opts)
                         tick (io/file dir "tick.edn")]
                     (spit tick (pr-str (assoc (select-keys current [:outer/selection :selection-record]) :run/id "first")))
                     {:run-record tick :outcome :incomplete})))
        terminal (:selection-record result)
        chain (store/read-chain terminal)
        record (edn/read-string (slurp (:run-record result)))
        projected (facts/selection-facts-for-record record (str (:run-record result)) snap {})]
    (is (= 2 (:length chain)))
    (is (= @root-ref (:root chain)))
    (is (= (:sha256 @root-ref) (:supersedes (store/read-reference terminal))))
    (is (= :reader-refusal (get-in (store/read-reference terminal) [:cause :kind])))
    (is (= (:outer/selection (store/read-reference terminal)) (:outer/selection record)))
    (is (= {"target" "T-10" "cascade" (:chosen-class next-sel)} (get-in projected [:facts "currentChoice"])))
    (store/complete! terminal result)
    (is (= @root-ref (:selection-root (store/read-completion terminal))))
    (is (= terminal (:selection-record (store/read-completion @root-ref))))
    (is (= 2 (:chain-length (previous/selection-predecessor dir "next" "2026-11-01T12:02:00Z"))))
    (is (= (:chosen-class next-sel) (:chosen-class (previous/selection-predecessor dir "next" "2026-11-01T12:02:00Z"))))))

(deftest retained-comparison-survives-refusal-roundtrip
  (let [{:keys [section source]} (edn/read-string (slurp "test/fixtures/wm/l5-4f-selection-decision.edn"))
        dir (temp-dir)
        ref (store/write-decision! dir opts section {:status :refused :kind :fixture-post-comparison-refusal})
        next (previous/selection-predecessor dir "next" "2026-11-01T12:02:00Z")]
    (is (= 64 (count (:sha256 source))))
    (is (= "M-pattern-retrieval-calibration" (:pick next)))
    (is (= 2 (count (:classes section))))
    (is (= section (:outer/selection (store/read-reference ref))))
    (is (= :refused (:outcome next)))
    (is (= (get-in section [:choice-input-digest :sha256]) (:choice-input-digest next)))))

(deftest missing-index-and-changed-completion-do-not-skip-the-refusal
  (let [dir (temp-dir) ref (store/write-decision! dir opts section {:status :refused})]
    (.delete (io/file dir store/index-name))
    (is (= :not-recomputable (:status (previous/selection-predecessor dir "second" "2026-11-01T12:01:00Z"))))
    (store/complete! ref {:status :refused})
    (spit (str (:path ref) ".completion.edn") "{}")
    (is (thrown? clojure.lang.ExceptionInfo (store/read-completion ref)))))

(deftest filename-carries-click-id-while-record-retains-run-id
  (let [dir (temp-dir) ref (store/write-decision! dir (assoc opts :click-id "wm-click-explicit") section {:status :chosen})]
    (is (= "selection-record-2026-11-01-wm-click-explicit.edn" (.getName (io/file (:path ref)))))
    (is (= "first" (:run/id (store/read-reference ref))))))

(deftest exporter-reads-the-typed-predecessor-outcome
  ;; a692da78a made a chosen predecessor with a verified completion carry a
  ;; typed RunOutcome map; the selection-history exporter reads it, keeps the
  ;; summary's keywords, and never turns a typed absence into an ending.
  (let [history #(get (#'facts/selection-history-facts
                       {:previous (merge {:status :present :pick "T-x" :chosen-class "c"} %)})
                      "previousOutcome")
        refusal #(:previous-outcome (#'facts/previous-path-facts
                                     (merge {:status :present} %)))]
    (is (= "changed" (history {:outcome {:status :present :outcome :changed :raw :grounded-change}})))
    (is (= "invalid" (history {:outcome {:status :present :outcome :invalid :raw :build-failed}})))
    (is (= "refused" (history {:outcome {:status :present :outcome :refused :raw :refused}})))
    (is (= "refused" (history {:outcome :refused})))
    (is (= "abstained" (history {:outcome :abstained})))
    (is (contains? (history {:outcome {:status :absent :reason :work-record-not-produced}})
                   "not-recomputable"))
    (is (= :invalid (refusal {:outcome {:status :present :outcome :invalid :raw :build-failed}})))
    (is (= {:status :absent :reason :previous-outcome-unretained}
           (refusal {:outcome {:status :absent :reason :selection-work-entry-unretained}})))))
