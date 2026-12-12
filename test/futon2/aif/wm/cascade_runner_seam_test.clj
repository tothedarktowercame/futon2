(ns futon2.aif.wm.cascade-runner-seam-test
  "Packet D3 focused tests: the production runner seam for a selected
  reading-family cascade, driven through runner/run-opportunity!  One G
  selection, then the mandatory canonical identity verification, append-only
  persistence, attributed compilation, validation and journal open.  With
  incomplete authoring the SAME phase is held as a typed, repairable
  open-cascade condition — never abstention, refusal or no-selection — and
  selection is never rerun."
  (:require [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runtime]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.interpretation-evidence :as evidence]
            [futon2.aif.learning-trial-ledger :as ledger]
            
            [futon2.aif.wm.execution-journal :as execution-journal]
            [futon2.aif.wm.executable-cascade :as xc]
            [futon2.aif.wm.open-cascade-resume :as resume]
            [futon2.aif.wm.reading-family-decision-test :as rfd]
            [futon2.aif.wm.selection-cascade-identity :as selection-identity]
            [futon2.test-support.runner-fixture :as fixture]
            [futon2.test-support.want-selection :as want-selection]
            [futon2.aif.want-execution :as want-execution])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)
(use-fixtures :each
  (fn [run]
    (binding [runner/*wm-status-reporting?* false]
      (with-redefs [ledger/default-root
                    (.getPath (.toFile (Files/createTempDirectory
                                        "seam-ledger-"
                                        (make-array FileAttribute 0))))]
        (run)))))

(defn- temp-dir [prefix]
  (.toFile (Files/createTempDirectory prefix (make-array FileAttribute 0))))

(def square-fixture
  (edn/read-string (slurp "test/fixtures/three-halves-square/publication-cadence.edn")))

(defn- sha [c] (apply str (repeat 64 c)))

(def px "p/x")
(def py "p/y")

(defn- hex [x] (evidence/value-digest x))

;; occurrence ids the reading route can produce for a reading of [p/x p/y]:
;; alternatives mode forks per fragment, overlap joins both on fragment 0/1
(def occ-x0 [px 0])
(def occ-y1 [py 1])

(defn- reading-with-square [oid]
  {:reading-record-id (str "M-current:" (pr-str oid))
   :span {:start 0 :end 2 :text "fixture excerpt"}
   :source-text-digest (hex [:excerpt])
   :analysis-digest (hex [:analysis])
   :source-sha256 (sha "a")
   :square square-fixture})

(def square-readings
  {occ-x0 (reading-with-square occ-x0)
   occ-y1 (reading-with-square occ-y1)})

(defn- judgement-for [decision]
  {:decision decision :belief {} :belief-pre {} :observation {} :free-energy {}
   :prediction-errors {} :precision-state {} :micro-step-trace [] :mode :maintain})

(defn- click!
  "One production click on a want selection. Since 4b34a46ec a click selects
  through :outer/selection and want-execution/after-selection; the click
  holds want-selection's outer selection and the want-execution inputs are
  fixed (want-selection/with-want-inputs), so the real
  execute-selected-cascade! runs on the want cascade the selection bound.
  The reading-family decision this helper used to compute (rfd/decide) was
  never read by the runner after 4f0a9f9c0 dropped :judge-fn; it is gone.
  Returned instead: :want-entry, the entry after-selection bound, and
  ::after-selection-calls. SEAM-OPTS reach the runner, except
  :test/answer-fn, which replaces the fixed square author's answer function
  (want-selection's want-authoring-inputs); _DECIDE-OPTS is kept for callers
  and unused."
  [_read seam-opts _decide-opts]
  (let [run-core? (:test/run-core? seam-opts)
        answer-fn (:test/answer-fn seam-opts)
        seam-opts (dissoc seam-opts :test/run-core? :test/answer-fn)
        after-selection-calls (atom 0)
        want-entry (atom nil)
        after-selection (or (:want-execution-fn seam-opts) want-execution/after-selection)
        cascades (temp-dir "seam-cascades-")
        journal (or (some-> (:execution-journal-root seam-opts) io/file)
                    (temp-dir "seam-journal-"))
        phase-events (atom [])
        ;; this suite runs from an isolated Packet worktree, not the
        ;; canonical checkout the runner's source-drift guard pins to; the
        ;; guard is redef'd away HERE ONLY, with the runner otherwise real
        runner-opts
        (want-selection/opts
         (merge (fixture/isolated-runner-opts)
                {:selected-reading-ask-fn (fn [request]
                                            {:request-id (:request-id request)
                                             :by "stub-reader"
                                             :verdicts (mapv (fn [o]
                                                               {:occurrence-id (:occurrence-id o)
                                                                :pattern (:pattern o)
                                                                :verdict "accepted"
                                                                :reason "fits"})
                                                             (:owed request))})
                 :pattern-library-root (.getPath (temp-dir "seam-library-"))
                 :interpretation-ask-fn (fn [& _] (throw (ex-info "old ask reached" {})))
                 :repair-system-record-fn (fn [m] {:repair/id "repair-seam"
                                                   :repair/class (:repair-class m)})
                 :dispatch-fn (fn [& _] (throw (ex-info "no enactment" {})))
                 :phase-log-fn #(swap! phase-events conj %)
                 :executable-cascade-root (.getPath cascades)
                 :execution-journal-root (.getPath journal)}
                seam-opts
                {:want-execution-fn
                 (fn [o selection]
                   (swap! after-selection-calls inc)
                   (let [r (after-selection o selection)]
                     (reset! want-entry (:entry r))
                     r))}))
        run (fn []
              (if run-core?
                (#'runner/run-opportunity-core! runner-opts)
                (with-redefs [runner/refuse-on-runner-source-drift! (fn [] nil)]
                  (runner/run-opportunity! runner-opts))))
        result (want-selection/with-want-inputs
                (fn []
                  (if answer-fn
                    (with-redefs [runner/want-authoring-inputs
                                  (fn [_] {:author "test-author" :answer-fn answer-fn})]
                      (run))
                    (run))))]
    {:result result :want-entry @want-entry
     ::after-selection-calls @after-selection-calls
     :phase-events @phase-events
     :cascades cascades :journal journal :click true}))

(defn- stamp-rows [stamp-file]
  (with-open [reader (io/reader stamp-file)]
    (mapv #(json/parse-string % true) (line-seq reader))))

(deftest execution-journal-files-are-stamped-at-the-write-site
  (let [base (temp-dir "seam-journal-stamps-")
        journal (io/file base "wm-execution-journals")
        foreign (io/file journal "foreign-seat-output.edn")
        click-id "wm-click-journal-stamps"
        _ (do (io/make-parents foreign) (spit foreign "{:foreign true}"))
        _click
        (click! [px py]
                {:execution-journal-root (.getPath journal)
                 :test/run-core? true
                 :click-id click-id
                 :run-id "journal-stamp-run"
                 :cascade-reading-pins
                 {"M-current" {:excerpt-digest (hex [:excerpt])
                               :analysis-digest (hex [:analysis])}}
                 :cascade-occurrence-readings (fn [_] square-readings)}
                {:bind-cascade-identity
                 {:readings (fn [_] square-readings)}})
        journal-files (->> (file-seq journal)
                           (filter #(.isFile ^java.io.File %))
                           (map #(.getCanonicalPath ^java.io.File %)) set)
        stamp-file (io/file base "wm-write-stamps" (str click-id ".jsonl"))
        rows (stamp-rows stamp-file)
        stamped (set (map :path rows))]
    (is (= (disj journal-files (.getCanonicalPath foreign)) stamped))
    (is (= (count stamped) (count rows)) "one stamp per journal file")
    (is (not (contains? stamped (.getCanonicalPath foreign))))
    (is (every? #(= "cascade-decision/execute-selected-cascade!" (:writer %))
                rows))))

(deftest execution-journal-without-click-id-writes-no-stamps
  (let [base (temp-dir "seam-journal-no-stamps-")
        journal (io/file base "wm-execution-journals")]
    (click! [px py]
            {:execution-journal-root (.getPath journal)
             :test/run-core? true
             :run-id "journal-no-stamp-run"
             :cascade-reading-pins
             {"M-current" {:excerpt-digest (hex [:excerpt])
                           :analysis-digest (hex [:analysis])}}
             :cascade-occurrence-readings (fn [_] square-readings)}
            {:bind-cascade-identity
             {:readings (fn [_] square-readings)}})
    (is (seq (filter #(.isFile ^java.io.File %) (file-seq journal))))
    (is (not (.exists (io/file base "wm-write-stamps"))))))

(deftest selected-cascade-is-bound-saved-validated-and-held-open
  (let [runtime-error (atom nil)
        {:keys [result want-entry cascades journal] :as click}
        (click! [px py]
                {:cascade-reading-pins
                 {"M-current" {:excerpt-digest (hex [:excerpt])
                               :analysis-digest (hex [:analysis])}}
                 :cascade-occurrence-readings (fn [_] square-readings)
                 :open-cascade-resume-fn
                 (fn [error & _]
                   (reset! runtime-error error)
                   ;; This test observes the D3 carrier; leave it held. The
                   ;; reviewed-resume test below exercises the actual retry.
                   error)}
                {:bind-cascade-identity
                 {:readings (fn [_] square-readings)}})
        cell (get-in result [:checkpoints :selection :sorry])
        held (get-in cell [:held-phase])
        d (:selected-cascade-digest held)
        cd (:cascade-digest held)
        saved-file (io/file cascades (str d ".edn"))
        compiled-file (io/file cascades (str cd ".edn"))]
    (testing "one G selection; the runner never reselects"
      ;; Restated (4b34a46ec): the click selects through want-execution
      ;; after-selection, not the reading-family selector.
      (is (= 1 (::after-selection-calls click)) "the selection ran exactly once"))
    (testing "the seam held the SAME phase as a typed open-cascade condition"
      (is (map? held))
      (is (= :wm/open-cascade-execution-error (:kind held)))
      (is (= :cascade-enactment-open (:reason held)))
      (is (= :compile (:phase held)))
      (is (true? (:open-cascade held)))
      (is (true? (:repairable held)))
      (is (not= :reading-policy-execution-semantics-owed (:kind held))
          "the legacy execution-semantics refusal is gone")
      (is (not (contains? #{:refused :abstained :no-selection}
                          (get-in result [:run-output :outcome])))))
    (testing "the live carrier conforms to D4 but executable code is not persisted"
      (is (= :held (:status (resume/recognize @runtime-error))))
      (is (ifn? (get-in @runtime-error [:resume-port :retry])))
      (is (not (contains? held :resume-port))))
    (testing "the selected identity and its executable refinement are both bound"
      (is (string? d))
      (is (string? cd))
      ;; Restated (4b34a46ec): the selection's bound canonical cascade, where
      ;; it was the reading-family decision's pre-selector bind.
      (is (= d (get-in want-entry [:canonical-cascade :digest]))
          "the selection's bound digest is the seam's digest")
      (is (not= d cd)
          "an executable refinement has its own identity")
      (is (.isFile saved-file) "the canonical cascade was persisted")
      (is (.isFile compiled-file) "the executable refinement was persisted")
      (let [reloaded (xc/load-record saved-file)
            compiled (xc/load-record compiled-file)
            certificate (xc/validate-cascade reloaded)
            compiled-certificate (xc/validate-cascade compiled)]
        (is (= d (:digest reloaded)))
        (is (= d (xc/digest reloaded)) "reload re-digests to the same identity")
        (is (= cd (:digest compiled)))
        (is (= (:structural-digest reloaded) (:structural-digest compiled))
            "refinement preserves the certified structural projection")
        (is (xc/certified? certificate))
        (is (xc/certified? compiled-certificate))))
    (testing "open holes retained with re-entry inputs"
      (is (seq (:holes held)))
      (is (every? :owner (:holes held)))
      (is (= :operational-authoring-supplied
             (get-in held [:re-entry :condition])))
      (let [reloaded (xc/load-record saved-file)]
        (is (every? #(= :open-hole (:enactment-status %))
                    (:executable-nodes reloaded)) "no hole was silently closed")))
    (testing "the journal is opened bound to the cascade identity"
      (let [entries (execution-journal/load-journal journal)]
        (is (seq entries))
        (is (every? #(= cd (:journal-id %)) entries)
            "the journal binds the compiled refinement's identity")
        (is (every? #(= :open-hole (:phase %)) entries)
            "no enactment without a verified effect")))
    (testing "no enactment fired"
      (is (not-any? #(= :enacted (:phase %))
                    (execution-journal/load-journal journal))))
    (testing "the selected cascade is retained on the run record"
      ;; Restated (4b34a46ec): the want entry's action, not the decision's.
      (is (= (get-in want-entry [:action :id]) (:cascade-id held))))))

;; RETIRED (red fix 8): production-default-without-squares-holds-open-honestly
;; pinned the reading family's no-squares route: a selected reading cascade
;; with zero occurrences held :cascade-enactment-open with typed unread
;; citations, no digest, no journal and no D4 resume. Since 4f0a9f9c0 the
;; click has no reading-family route (the judge is gone from the click), and
;; a want cascade always has occurrences (one per recruited pattern), so the
;; zero-occurrence hold cannot arise. The want path's own honest case is a
;; square authoring that does not publish; it is pinned by
;; want-click-whose-square-authoring-is-refused-stops-typed-before-execution.

(deftest want-click-whose-square-authoring-is-refused-stops-typed-before-execution
  (let [resume-called? (atom false)
        answers (atom 0)
        {:keys [result journal want-entry] :as click}
        (click! [px py]
                {:test/answer-fn (fn [_] (swap! answers inc) {:schema "not-a-square-map"})
                 :open-cascade-resume-fn
                 (fn [_]
                   (reset! resume-called? true)
                   (throw (ex-info "D4 called with no published squares" {})))}
                {})]
    (testing "the author was asked once and its answer did not publish squares"
      (is (= 1 @answers))
      (is (= 1 (::after-selection-calls click)))
      (is (= {:status :refused
              :refusal-kind :occurrence-square-answer-unbound
              :missing #{["test/one" 0] ["test/two" 0]}}
             (let [a (get-in result [:checkpoints :selection :judgment
                                     :want-execution/after-selection])]
               {:status (:status a)
                :refusal-kind (get-in a [:refusal :kind])
                :missing (set (get-in a [:refusal :detail :missing]))}))
          "the refusal is typed and names the occurrences left without squares"))
    (testing "the click stops typed at selection: no entry, no execution"
      (is (= :incomplete (:outcome result)))
      (is (= [:selection :want-execution/occurrence-square-answer-unbound]
             [(get-in result [:data :failure-stage]) (get-in result [:data :failure-kind])]))
      (is (nil? want-entry) "no cascade is bound without published squares")
      (is (empty? (execution-journal/load-journal journal)))
      (is (false? @resume-called?) "no D4 resume"))))

(deftest authored-frontier-routes-into-the-existing-full-loop
  ;; Restated (4b34a46ec): the selected cascade is the want cascade, so the
  ;; authored clauses cover its occurrences (its structural nodes'
  ;; occurrence ids), where they covered the reading family's occ-x0 and occ-y1.
  (let [authoring (fn [entry]
                    {:attribution {:author :operator :authority :wm/operator}
                     :clauses (into {}
                                    (for [oid (map :occurrence-id
                                                   (get-in entry [:canonical-cascade :structural :nodes]))]
                                      [oid
                                       {:operation :apply-pattern
                                        :capability :wm/pattern-apply}]))})
        {:keys [result]}
        (click! [px py]
                {:cascade-reading-pins
                 {"M-current" {:excerpt-digest (hex [:excerpt])
                               :analysis-digest (hex [:analysis])}}
                 :cascade-occurrence-readings (fn [_] square-readings)
                 :cascade-operational-authoring authoring}
                {:bind-cascade-identity {:readings (fn [_] square-readings)}})
        cell (get-in result [:checkpoints :selection])]
    (is (map? (get-in cell [:judgment :selected-action]))
        "a routed cascade remains the selected entry for normal execution")
    (is (nil? (:sorry cell)))
    ;; Restated (797ba0306 with 4b34a46ec): a want action is a mission, so
    ;; before the author the click needs a durable pre-author baseline; with
    ;; no cohort it stops at :construction, which is still downstream of
    ;; routing. The reading-family action reached the dispatch stop.
    (is (= [:construction :pre-author-baseline-durability-disabled]
           [(get-in result [:data :failure-stage]) (get-in result [:data :failure-kind])])
        "the fixture's stop is downstream of routing")
    (is (not= :flight-boundary-not-wired
              (get-in result [:data :failure-kind])))))

(deftest verified-resume-product-becomes-operational-authoring
  ;; Restated (4b34a46ec): the held cascade is the want cascade, so the
  ;; reviewed decisions answer its held holes, where they answered the
  ;; reading family's occ-x0 and occ-y1.
  (let [resume-count (atom 0)
        decisions-for (fn [ctx]
                        (into {} (for [h (:holes ctx)]
                                   [(:hole-id h) {:operation :apply-pattern
                                                  :capability :wm/pattern-apply}])))
        {:keys [result phase-events] :as click}
        (click! [px py]
                {:cascade-reading-pins
                 {"M-current" {:excerpt-digest (hex [:excerpt])
                               :analysis-digest (hex [:analysis])}}
                 :cascade-occurrence-readings (fn [_] square-readings)
                 :open-cascade-resume-fn
                 (fn [error & _]
                   (swap! resume-count inc)
                   (let [ctx (resume/recognize error)
                         decisions (decisions-for ctx)
                         req (resume/authoring-requisition ctx "zai-2" "zai-6")
                         accepted (resume/validate-answer
                                   req {:requisition-id (:requisition-id req)
                                        :cascade-digest (:cascade-digest req)
                                        :by "zai-2" :accepted-by "zai-6"
                                        :decisions decisions
                                        :patch {:namespace "fixture"
                                                :var "repair"
                                                :source-digest (hex [:patch])}})
                         retried ((:retry ctx) (assoc ctx
                                                     :authoring accepted
                                                     :authoring-product decisions))]
                     {:status :resumed :result retried}))}
                {:bind-cascade-identity {:readings (fn [_] square-readings)}})
        cell (get-in result [:checkpoints :selection])]
    (is (= 1 @resume-count))
    ;; Restated (4b34a46ec): the selection is want-execution's after-selection
    ;; (in :selection); the reading-family phases :selected-target-reading,
    ;; :occurrence-square-authoring and :selected-reading do not run on it.
    (is (= 1 (::after-selection-calls click))
        "same-phase resume did not rerun G selection")
    (doseq [phase [:selection :cascade-execution :cascade-resume]]
      (is (= [:start :end]
             (mapv :transition (filter #(= phase (:phase %)) phase-events)))
          (str phase " is an addressable run-phase! boundary")))
    (is (nil? (:sorry cell)) "the held cascade was closed on the same selection")
    ;; Restated (797ba0306 with 4b34a46ec): as in
    ;; authored-frontier-routes-into-the-existing-full-loop, the want click's
    ;; first stop after compilation is the durable-baseline refusal.
    (is (= [:construction :pre-author-baseline-durability-disabled]
           [(get-in result [:data :failure-stage]) (get-in result [:data :failure-kind])])
        "execution advanced past cascade compilation to the fixture's stop")))

(deftest selected-entry-retains-the-ranked-reading-pin
  (let [fx (@#'rfd/fixture [px py])
        decision (:decision (#'rfd/decide
                             fx [(get-in fx [:rows :current])]
                             {"M-current" 1}
                             {:bind-cascade-identity
                              {:readings (fn [_] square-readings)}}))
        entry (#'runner/selected-entry (judgement-for decision))]
    (is (= (get-in decision [:selection-certificate :selected-reading-pin])
           (:reading-pin entry)))
    (is (= (get-in decision [:selection-certificate :selected-canonical-cascade])
           (:canonical-cascade entry)))
    (is (= (get-in decision [:action :cascade-digest])
           (get-in entry [:canonical-cascade :digest])))
    (is (every? string? (vals (:reading-pin entry))))
    (is (= (:action decision) (:action entry)))))

(deftest failed-open-cascade-resume-surfaces-the-handler-error
  (let [resume-error {:status :error
                      :kind :open-cascade-review-answer-invalid
                      :phase :cascade-execution
                      :repairable true
                      :review-answer {:status :invalid}}
        {:keys [result]}
        (click! [px py]
                {:cascade-reading-pins
                 {"M-current" {:excerpt-digest (hex [:excerpt])
                               :analysis-digest (hex [:analysis])}}
                 :cascade-occurrence-readings (fn [_] square-readings)
                 :open-cascade-resume-fn (constantly resume-error)}
                {:bind-cascade-identity
                 {:readings (fn [_] square-readings)}})
        cell (get-in result [:checkpoints :selection :sorry])]
    (testing "the resume handler's typed failure replaces the stale open carrier"
      (is (= resume-error (get-in cell [:downstream-refusal])))
      ;; Injury 94091 (2026-10-23): the handler's typed failure REPLACES the
      ;; stale open carrier but the phase stays HELD, projected explicitly —
      ;; a nil :held-phase here is what let the runner relabel the typed
      ;; machine condition as the tick's abstention.
      (is (get-in cell [:held-phase :open-cascade]))
      (is (true? (get-in cell [:held-phase :repairable])))
      (is (= :open-cascade-review-answer-invalid
             (get-in cell [:held-phase :kind]))))))

(defn- enactment-after-selection
  "A want click whose after-selection result passes through AFTER (identity
  for an honest click) once want-execution/after-selection returns, with
  every selection-identity/bind-entry call counted by whether it came after
  that point. Returns the click with :selection-binds and
  :post-selection-binds."
  [after]
  (let [selected? (atom false)
        binds (atom {:selection 0 :post-selection 0})
        bind selection-identity/bind-entry
        click (with-redefs [selection-identity/bind-entry
                            (fn [& args]
                              (swap! binds update
                                     (if @selected? :post-selection :selection) inc)
                              (apply bind args))]
                (click! [px py]
                        {:want-execution-fn
                         (fn [o selection]
                           (let [r (want-execution/after-selection o selection)]
                             (reset! selected? true)
                             (after r)))}
                        {}))]
    (assoc click
           :selection-binds (:selection @binds)
           :post-selection-binds (:post-selection @binds))))

(deftest selected-canonical-record-is-not-rebuilt-after-selection
  ;; Restated (red fix 8). The reading-family version planted a different
  ;; span through :cascade-occurrence-readings, which the want path never
  ;; reads (4f0a9f9c0, 4b34a46ec); with the span change removed it still
  ;; passed. On the want path the record compared and chosen is the entry's
  ;; :canonical-cascade, minted by bind-entry inside after-selection; the
  ;; seam must enact that record and never rebuild it after selection.
  (testing "an honest click enacts the record after-selection minted"
    (let [{:keys [result want-entry cascades selection-binds post-selection-binds]}
          (enactment-after-selection identity)
          record (:canonical-cascade want-entry)
          held (get-in result [:checkpoints :selection :sorry :held-phase])
          saved (for [f (file-seq cascades) :when (.isFile f)]
                  (xc/load-record f))]
      (is (pos? selection-binds) "bind-entry minted the record at selection")
      (is (zero? post-selection-binds) "and nothing rebuilt it afterwards")
      (is (= (:digest record) (:selected-cascade-digest held)))
      (is (some #(= (:digest record) (:digest %)) saved)
          "the saved canonical record is the minted one")
      (is (= :cascade-enactment-open (:reason held)))))
  (testing "a record changed after selection is refused, not re-derived"
    (let [{:keys [result post-selection-binds want-entry]}
          (enactment-after-selection
           (fn [r]
             ;; the digest is kept; the record under it is not
             (update-in r [:entry :canonical-cascade :structural :nodes 0]
                        assoc :tampered-after-selection true)))
          refusal (get-in result [:checkpoints :selection :sorry :downstream-refusal])]
      (is (zero? post-selection-binds) "the seam did not rebuild a record to adopt")
      (is (= [:cascade-execution :identity-forged]
             [(get-in result [:data :failure-stage]) (get-in result [:data :failure-kind])]))
      (is (= {:kind :identity-forged :stage :post-selector-record-redigest
              :carried (get-in want-entry [:canonical-cascade :digest])}
             (select-keys (:refusal refusal) [:kind :stage :carried]))
          "the retained record no longer hashes to the digest selection bound"))))
