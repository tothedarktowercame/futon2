(ns futon2.aif.want-after-selection-click-test
  "Shared want-execution fixtures and independent record and priority readers."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.report.war-machine]
            [futon2.aif.row-id :as row-id]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.test-support.want-selection :as want-selection]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.want-recruitment-reading :as recruitment]
            [futon2.aif.wm.cascade-decision :as wm-cascade-decision]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.test-support.runner-fixture :as fixture])
  (:import [java.time Instant]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)

(use-fixtures
 :each
 (fn [f]
   (debugger/detach!)
   (try
     (binding [runner/*wm-status-reporting?* false]
       (with-redefs [tripwire/observe! (fn [& _])
                     runner/refuse-on-runner-source-drift! (fn [] nil)]
         (f)))
     (finally (debugger/detach!)))))

;; ---------------------------------------------------------------------------
;; The want-execution inputs (as in want_execution_test)

(def mission-text "# M-test\n\n- [ ] serve this want\n")
(def target "M-test")
(def patterns ["test/one" "test/two"])

(defn- temp-dir [name]
  (.toFile (java.nio.file.Files/createTempDirectory
            name (make-array java.nio.file.attribute.FileAttribute 0))))

(defn- pattern-text [id]
  (str "@flexiarg " id "\n@title " id "\n! conclusion: test\n"
       "  + IF: the mission is open\n"
       "  + HOWEVER: evidence is incomplete\n"
       "  + THEN: test the regularity\n"
       "  + BECAUSE: testing resolves it\n"))

(defn- inputs []
  (let [root (temp-dir "want-after-selection-")
        library (io/file root "library")
        proposals (io/file root "proposals")
        mission (io/file root "M-test.md")
        script (io/file root "because_search.py")]
    (.mkdirs proposals)
    (spit mission mission-text)
    (spit script "# stub\n")
    (doseq [p patterns]
      (let [f (io/file library (str p ".flexiarg"))]
        (.mkdirs (.getParentFile f))
        (spit f (pattern-text p))))
    {:mission-id target :mission-text mission-text
     :source-path (str mission) :library-commit "fixture"
     :library-root library :proposal-dirs [proposals]
     :manifest-dir (io/file root "manifests") :proposals-dir proposals
     :target-reading-root (io/file root "readings")
     :occurrence-square-root (io/file root "squares")
     :search {:script script :library-root library :proposal-dirs [proposals]}
     :author "test-author" :test-history {}
     :q6/predecessor {:status :absent :reason :no-earlier-started-run}
     :r20/makeup {:precision-iterations 1 :makeup/sha256 "fixture"}}))

(def manifest
  {:manifest
   {:record {:schema :wm/want-recruitment-v1 :target target
             :mission-sha256 (identity/sha256 (.getBytes mission-text "UTF-8"))
             :library-commit "fixture"
             :wants [{:row 3 :row-id (row-id/row-id target "- [ ] serve this want")
                      :recruited
                      (mapv (fn [p] {:pattern p :relation "explains-why-open"
                                     :judgement "strong" :because "testing resolves it"
                                     :why "open" :test "run it"})
                            patterns)}]}
    :candidates {(row-id/row-id target "- [ ] serve this want") (mapv (fn [p] {:pattern p :pool "library"
                                  :because "testing resolves it"})
                         patterns)}}})

(defn- answer-fn [authored]
  (fn [{:keys [target analysis-digest occurrences]}]
    (swap! authored inc)
    {:schema "wm/occurrence-square-maps-v2" :target target
     :analysis_digest analysis-digest
     :entries
     (mapv (fn [{:keys [occurrence-id]}]
             {:occurrence_id occurrence-id
              :I1 {:element "open mission" :source "mission row"}
              :I2 {:element "incomplete evidence" :source "mission row"}
              :G {:element "testing regularity" :source "pattern ground"}
              :B {:element "resolved want" :source "pattern then"}})
           occurrences)}))

(defn- outer-selection [run-id]
  (let [base {:cascade-id "outer/c1"
              :cascade-digest "outer-digest"
              :chosen-class {:id "chosen"}
              :selection {:selected {:target target}}
              :run-id run-id
              :completed-at (str (.minusSeconds (Instant/now) 5))}]
    (assoc base :enactment
           {:mode :implementation
            :outer-cascade-id "outer/c1"
            :selection-sha (outer-select/enactment-selection-sha base)})))

(defn- click!
  "Run one click whose cascade execution returns (EXECUTION entry). Returns
   the click result, the run record, the entries execution was handed, and
   the author call count. EXTRA is merged into the click's opts."
  [run-id execution & [extra]]
  (let [in (merge (inputs) (::inputs extra))
        real-inputs? (::real-mission-inputs extra)
        extra (dissoc extra ::inputs ::real-mission-inputs)
        real-mission-inputs runner/want-mission-inputs
        authored (atom 0)
        executed (atom [])
        opts (merge (fixture/isolated-runner-opts)
                    {:run-id run-id
                     :outer/selection (outer-selection run-id)
                     :dispatch-fn (fn [& _]
                                    (throw (ex-info "dispatch stops this test"
                                                    {:failure-kind :test/dispatch-stop})))}
                    extra)
        real-execute wm-cascade-decision/execute-selected-cascade!
        ;; a stubbed ready execution carries no :compiled-digest, so the entry
        ;; is built through the lane (want-selection/with-lane-construction);
        ;; through the real seam (EXECUTION nil) the compiled route is taken
        result (want-selection/with-lane-construction
                #(with-redefs [runner/want-mission-inputs
                             (if real-inputs?
                               real-mission-inputs
                               (fn [_ _] (dissoc in :author)))
                             runner/want-recruitment-inputs (fn [_] {})
                             runner/want-authoring-inputs
                             (fn [_] {:author (:author in) :answer-fn (answer-fn authored)})
                             runner/want-test-history (fn [_] {:test-history {}})
                             recruitment/read-recruitment!
                             (fn [_] (assoc-in manifest [:manifest :record :mission-sha256]
                                               (identity/sha256 (.getBytes ^String (:mission-text in) "UTF-8"))))
                             wm-cascade-decision/execute-selected-cascade!
                             (fn [entry o]
                               (swap! executed conj entry)
                               (if execution (execution entry) (real-execute entry o)))]
                 (deref (future (try (runner/run-opportunity! opts)
                                     (catch Throwable t {:thrown (or (ex-data t) (str t))})))
                        120000 ::timeout)))]
    {:result result
     :record (when-let [p (:run-record result)]
               (edn/read-string {:default tagged-literal} (slurp p)))
     :executed @executed
     :authored @authored}))

(defn- canonical [entry] (get-in entry [:canonical-cascade :digest]))

(defn- temp-roots []
  {:executable-cascade-root (str (temp-dir "want-xc-"))
   :execution-journal-root (str (io/file (temp-dir "want-journal-") "journal"))
   :on-prod-history-root (str (temp-dir "want-on-prod-"))})

(deftest a-click-without-a-want-selection-records-its-absence
  (is (= {:schema :wm/want-selection-v1 :status :absent
          :reason :no-want-selection-retained}
         (runner/want-selection-record nil))))

(deftest a-nil-missing-head-yields-no-priority
  (is (= [] (vec (#'futon2.report.war-machine/head-priorities {:missing [nil] :heads []})))))

;; The pre-author baseline here is taken by the real
;; mission-observation/capture-before, with nothing stubbed. The mission
;; lives in the fixture's own temporary git repository (d4-click!), so the
;; click never reads /home/joe/storage; the want's one C4 locator names
;; that repository by a code-root-relative name that does not resolve
;; against the observation repo-root, so the row is {:status :missing
;; :kind :different-artifact-repository} with :observed nil. A baseline row
;; that was never observed is not a capture (absence must not read as a
;; value), so capture-before refuses :baseline-row-unobserved and the click
;; stops at :pre-author-baseline-unavailable.
