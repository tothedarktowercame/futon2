(ns futon2.aif.wm.cascade-runner-seam-test
  "Shared cascade execution fixture and selected-entry reading-pin control."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runtime]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.interpretation-evidence :as evidence]
            [futon2.aif.learning-trial-ledger :as ledger]
            [futon2.aif.wm.reading-family-decision-test :as rfd]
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
