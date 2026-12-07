(ns futon2.aif.want-after-selection-click-test
  "PC-R2' (b1): a click goes through the real want-execution/after-selection to
  a successful selection and on past it. claude-27's review of 9ed6072bd: no
  test reached the point after a successful want selection, which is why the
  WIP wiring's occurrence-square check (it threw \"Occurrence-square authoring
  failed before G\" on every successful want selection) went unseen.

  What is real here: run-opportunity!, the :selection phase, run-want-selection,
  pin validation, want-execution/after-selection (recruitment record,
  publication, square authoring by the answer function, scoring, binding),
  validate-want-score!, the precision record, selected-entry and the
  executed = canonical check. What is stubbed: the input builders that read
  live sources (their own tests cover them; the inputs are given here
  directly), the recruitment read (an agent seat), and the cascade execution
  (wm-cascade-decision/execute-selected-cascade!), which returns a ready or
  held execution naming a digest the test chooses, except in
  a-real-execution-holds-the-selected-canonical-cascade, which runs the real
  seam against temporary roots. Dispatch throws, so a ready click stops
  after execution.

  The worktree guard (refuse-on-runner-source-drift!) is redefined away so the
  real run-opportunity! runs from a worktree; it checks the serving JVM's
  loaded source against the canonical checkout, which is not what these tests
  are about."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.java.shell :as sh]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.action-identity :as action-identity]
            [futon2.aif.full-loop-runtime]
            [futon2.aif.full-loop-runner :as runner]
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
             :wants [{:row 3 :recruited
                      (mapv (fn [p] {:pattern p :relation "explains-why-open"
                                     :judgement "strong" :because "testing resolves it"
                                     :why "open" :test "run it"})
                            patterns)}]}
    :candidates {3 (mapv (fn [p] {:pattern p :pool "library"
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
        result (with-redefs [runner/want-mission-inputs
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
                        120000 ::timeout))]
    {:result result
     :record (when-let [p (:run-record result)]
               (edn/read-string {:default tagged-literal} (slurp p)))
     :executed @executed
     :authored @authored}))

(defn- canonical [entry] (get-in entry [:canonical-cascade :digest]))

(deftest a-successful-want-selection-reaches-cascade-execution
  (let [{:keys [result record executed authored]}
        (click! "want-after-selection-ready"
                (fn [entry] {:status :cascade-ready :cascade-digest (canonical entry)}))
        failure (:failure record)]
    (is (not= ::timeout result))
    (is (nil? (:thrown result)) (pr-str (:thrown result)))
    (is (= 1 authored) "the squares were authored once, by the answer function")
    (is (= 1 (count executed)) "the click got past selection to cascade execution")
    (let [entry (first executed)]
      (is (string? (canonical entry)) "the entry carries the canonical cascade it bound")
      (is (= target (get-in entry [:action :target]))
          "the executed entry is the outer selection's target"))
    (is (not= :selection (get-in result [:morning-brief-ref :failure :stage]))
        (pr-str (get-in result [:morning-brief-ref :failure])))
    ;; reaching execution is not enough: construction refused every want
    ;; entry before the author (:selected-want-contract-missing at
    ;; :pre-author) until the want path attached the mission's contract
    (is (not= :pre-author (get-in result [:morning-brief-ref :failure :stage]))
        (pr-str (get-in result [:morning-brief-ref :failure])))
    (is (seq (get-in (first executed) [:action :want]))
        "the executed action carries the mission's source want contract")
    (is (not (contains? #{:want-execution/executed-not-canonical}
                        (get-in result [:morning-brief-ref :failure :kind])))
        "a ready execution of the canonical cascade passes the check")
    (is (= {:selection-id (str "outer-selection/"
                               (get-in (outer-selection "x") [:enactment :selection-sha]))
            :validated? true :status :entry}
           (-> (:want-selection record)
               (select-keys [:selection-id :validated?])
               (assoc :status (get-in record [:want-selection :after-selection :status]))))
        "the record names the outer selection and the validated entry")
    (is (some? failure) "dispatch throws, so the click closes after execution")))

(deftest a-held-execution-of-another-cascade-is-refused
  ;; executed = canonical on any status (9ed6072bd): a held execution that ran
  ;; another cascade is refused, not only a ready one
  (let [{:keys [result executed]}
        (click! "want-after-selection-held-other"
                (fn [_] {:status :held :kind :wm/open-cascade-execution-error
                         :cascade-digest "another-cascade"}))]
    (is (not= ::timeout result))
    (is (= 1 (count executed)))
    (is (= :want-execution/executed-not-canonical
           (get-in result [:morning-brief-ref :failure :kind]))
        (pr-str (get-in result [:morning-brief-ref :failure])))))

(deftest a-mission-whose-source-states-no-want-is-refused-before-the-author
  ;; the bad case for route 2: the contract is read from the selected text,
  ;; so a mission whose only item is already checked gets no :want, and
  ;; construction's guard refuses it, typed, before any author contact
  (let [{:keys [result executed]}
        (click! "want-after-selection-no-want"
                (fn [entry] {:status :cascade-ready :cascade-digest (canonical entry)})
                {::inputs {:mission-text "# M-test\n\n- [x] serve this want\n"}})
        failure (get-in result [:morning-brief-ref :failure])]
    (is (not= ::timeout result))
    (is (= 1 (count executed)) (pr-str failure))
    (is (nil? (get-in (first executed) [:action :want])))
    (is (= {:kind :selected-want-contract-missing :stage :pre-author}
           (select-keys failure [:kind :stage]))
        (pr-str failure))))

(defn- temp-roots []
  {:executable-cascade-root (str (temp-dir "want-xc-"))
   :execution-journal-root (str (io/file (temp-dir "want-journal-") "journal"))
   :on-prod-history-root (str (temp-dir "want-on-prod-"))})

(deftest a-real-execution-holds-the-selected-canonical-cascade
  ;; execute-selected-cascade! is NOT stubbed here (temp roots only). No
  ;; operational clause is authored for either occurrence, so the real seam
  ;; saves the canonical and compiled records and holds :compile open with
  ;; two holes. Its :cascade-digest is the compiled digest; the cascade it
  ;; ran is :selected-cascade-digest, and the canonical check reads that.
  (let [roots (temp-roots)
        {:keys [result executed]} (click! "want-after-selection-real" nil roots)
        failure (get-in result [:morning-brief-ref :failure])
        entry (first executed)
        saved (set (map #(.getName ^java.io.File %)
                        (.listFiles (io/file (:executable-cascade-root roots)))))]
    (is (not= ::timeout result))
    (is (= 1 (count executed)))
    (is (seq (get-in entry [:action :want])))
    (is (= {:kind :wm/open-cascade-execution-error :stage :cascade-execution}
           (select-keys failure [:kind :stage]))
        (pr-str failure))
    (is (contains? saved (str (canonical entry) ".edn"))
        "the seam saved the canonical cascade the selection bound")
    (is (= 2 (count saved)) "and one compiled record beside it")))

(deftest an-execution-naming-another-selected-cascade-is-refused
  ;; the bad case deferred from step 4: an execution that reports a
  ;; different cascade as the one it ran is refused, ready or held, and the
  ;; field read is :selected-cascade-digest even when :cascade-digest agrees
  (doseq [[label execution]
          {"ready" (fn [entry] {:status :cascade-ready
                                :cascade-digest (canonical entry)
                                :selected-cascade-digest "another-cascade"})
           "held" (fn [entry] {:status :cascade-enactment-open
                               :kind :wm/open-cascade-execution-error
                               :cascade-digest (canonical entry)
                               :selected-cascade-digest "another-cascade"})}]
    (let [{:keys [result executed]}
          (click! (str "want-after-selection-other-" label) execution)]
      (is (= 1 (count executed)) label)
      (is (= :want-execution/executed-not-canonical
             (get-in result [:morning-brief-ref :failure :kind]))
          (str label " " (pr-str (get-in result [:morning-brief-ref :failure])))))))

;; ---------------------------------------------------------------------------
;; O1: the want selection is retained before validation

(defn- retained [record] (:want-selection record))

(def outer-id
  (str "outer-selection/" (get-in (outer-selection "x") [:enactment :selection-sha])))

(defn- scored-wrong
  "A want-execution-fn whose entry records a score the Lean port does not
   give: the click fails at validate-want-score!, after selection and
   before construction."
  [_ _]
  {:entry {:action {:id "want/c1" :cascade-id "want/c1" :target target}
           :controller-score 99.0 :canonical-cascade {:digest "canonical"}}
   :policies [{:cascade-id "want/c1"}]})

(deftest a-click-failing-after-selection-still-names-the-selection
  (let [{:keys [result record]}
        (click! "want-retained-score" (constantly nil) {:want-execution-fn scored-wrong})
        w (retained record)]
    (is (= :want-execution/score-not-lean-port
           (get-in result [:morning-brief-ref :failure :kind]))
        (pr-str (get-in result [:morning-brief-ref :failure])))
    (is (= outer-id (:selection-id w)) (pr-str w))
    (is (= :entry (get-in w [:after-selection :status])))
    (is (= 99.0 (get-in w [:after-selection :entry :controller-score]))
        "the retained entry is the one validation refused")
    (is (= ["want/c1"] (get-in w [:after-selection :policy-ids])))
    (is (false? (:validated? w)))))

(deftest a-refused-after-selection-is-retained-with-its-refusal
  (let [{:keys [result record]}
        (click! "want-retained-refusal" (constantly nil)
                {:want-execution-fn (fn [_ _] {:refusal {:kind :no-want-served :unserved [3]}})})
        w (retained record)]
    (is (= :want-execution/no-want-served (get-in result [:morning-brief-ref :failure :kind])))
    (is (= outer-id (:selection-id w)) (pr-str w))
    (is (= {:status :refused :refusal {:kind :no-want-served :unserved [3]}}
           (select-keys (:after-selection w) [:status :refusal])))))

(deftest a-failing-retention-does-not-replace-the-failure
  ;; the bad case: building the cell throws; the click still fails on the
  ;; score, and the record says retention failed
  (with-redefs [runner/want-selection-cell
                (fn [& _] (throw (ex-info "retention write failed" {})))]
    (let [{:keys [result record]}
          (click! "want-retained-error" (constantly nil) {:want-execution-fn scored-wrong})
          w (retained record)]
      (is (= :want-execution/score-not-lean-port
             (get-in result [:morning-brief-ref :failure :kind])))
      (is (= outer-id (:selection-id w)) (pr-str w))
      (is (= "retention write failed" (get-in w [:retention-error :message]))))))

(deftest a-throwing-after-selection-still-names-the-selection
  ;; claude-27, review of 605d58f05: after-selection itself throws (a seat
  ;; failure while authoring, say); nothing was returned to retain, but the
  ;; click held an outer selection and the record names it
  (let [{:keys [result record]}
        (click! "want-retained-throw" (constantly nil)
                {:want-execution-fn
                 (fn [_ _] (throw (ex-info "author seat unavailable"
                                           {:failure-kind :test/author-seat-down})))})
        w (retained record)]
    (is (= :test/author-seat-down (get-in result [:morning-brief-ref :failure :kind]))
        (pr-str (get-in result [:morning-brief-ref :failure])))
    (is (= outer-id (:selection-id w)) (pr-str w))
    (is (false? (:validated? w)))
    (is (= {:status :threw :stage :after-selection
            :error {:class "clojure.lang.ExceptionInfo" :message "author seat unavailable"
                    :failure-kind :test/author-seat-down}}
           (:after-selection w)))))

(defn- mission-repo!
  "A code root holding repo futon-x whose HEAD has holes/missions/M-test.md."
  []
  (let [root (temp-dir "want-uncommitted-")
        repo (io/file root "futon-x")
        f (io/file repo "holes/missions/M-test.md")]
    (io/make-parents f)
    (spit f mission-text)
    (doseq [args [["init" "-q"] ["add" "."]
                  ["-c" "user.name=t" "-c" "user.email=t@t" "commit" "-q" "-m" "m"]]]
      (apply sh/sh "git" "-C" (str repo) args))
    {:root (str root) :path (str f)}))

(deftest a-refusal-while-reading-the-mission-still-names-the-selection
  ;; claude-27: whenever the click held an outer selection, the run record
  ;; names it. The real want-mission-inputs reads HEAD of a repository whose
  ;; working tree has an uncommitted edit the registry hashed.
  (let [{:keys [root path]} (mission-repo!)
        edited (str mission-text "- [ ] an uncommitted row\n")
        _ (spit path edited)
        base (-> (outer-selection "want-retained-uncommitted")
                 (dissoc :enactment)
                 (assoc :selected-source {:path path :sha256 (action-identity/sha256 edited)}))
        selection (assoc base :enactment
                         {:mode :implementation :outer-cascade-id "outer/c1"
                          :selection-sha (outer-select/enactment-selection-sha base)})
        id (str "outer-selection/" (get-in selection [:enactment :selection-sha]))
        {:keys [result record executed]}
        (click! "want-retained-uncommitted" (constantly nil)
                {:outer/selection selection :code-root root
                 :library-commit-fn (constantly "c")
                 ::real-mission-inputs true})
        w (retained record)]
    ;; an operating condition: the click abstains, the refusal names why
    (is (= {:kind :abstained :stage :selection}
           (select-keys (get-in result [:morning-brief-ref :failure]) [:kind :stage]))
        (pr-str (or (get-in result [:morning-brief-ref :failure]) result)))
    (is (= [] executed))
    (is (= id (:selection-id w)) (pr-str w))
    (is (false? (:validated? w)))
    (is (= {:status :threw :stage :inputs}
           (select-keys (:after-selection w) [:status :stage])))
    (is (= :want-execution/mission-file-uncommitted
           (get-in w [:after-selection :error :failure-kind])))
    (is (= {:kind :want-execution/mission-file-uncommitted :path path}
           (select-keys (get-in w [:after-selection :refusal]) [:kind :path])))))

(deftest a-click-without-a-want-selection-records-its-absence
  (is (= {:schema :wm/want-selection-v1 :status :absent
          :reason :no-want-selection-retained}
         (runner/want-selection-record nil))))
