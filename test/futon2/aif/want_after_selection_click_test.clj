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
  (:require [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.java.shell :as sh]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [babashka.http-client]
            [futon2.aif.calibration-cycle]
            [futon2.aif.free-energy]
            [futon2.aif.learning-trial-ledger]
            [futon2.aif.observation]
            [futon2.aif.precision]
            [futon2.report.war-machine]
            [futon2.aif.action-identity :as action-identity]
            [futon2.aif.row-id :as row-id]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.test-support.want-selection :as want-selection]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.mission-registry :as mission-registry]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.pattern-graph-pin :as graph-pin]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.want-recruitment-reading :as recruitment]
            [futon2.aif.wm.cascade-decision :as wm-cascade-decision]
            [futon2.aif.wm.cascade-patch-delivery :as patch-delivery]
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
          "the executed entry is the outer selection's target")
      ;; shot 4 (box S3): the run record names the cascade's patterns, in
      ;; declared order, read from the action's co-apply map
      (let [{:keys [units patterns]} (get-in entry [:action :precedence :co-apply])]
        (is (= 2 (count units)))
        (is (= (mapv (comp :id patterns) units)
               (get-in record [:decision :chosen :precedence]))
            (pr-str (get-in record [:decision :chosen])))))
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
    (is (some? failure) "dispatch throws, so the click closes after execution")
    ;; shot 4 (box S3, 2b): the close record says by name why (b) has no
    ;; declared tokens on a want click, and the verdict is unchanged
    (let [ai (:accepted-increment result)]
      (is (= {:status :not-read :reason :want-cascade-close-checks-not-settled :box "R16"}
             (:declared-tokens-finding ai)))
      (is (= :want-cascade-asks-every-compiled-step (get-in ai [:criterion-step :reason])))
      (is (empty? (:declared-tokens ai)))
      (is (= {:accepted? :no-acceptance-declared
              :reason :target-has-no-mechanical-acceptance-declaration}
             (select-keys ai [:accepted? :reason]))))))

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

(defn- tied-node [i]
  {:pool {:status :known :value "library"} :why "open" :judgement "strong"
   :row-id (str "M-test#row" i) :relation "explains-why-open"
   :because "testing resolves it" :test "run it" :row (+ 3 i)
   :pattern (str "test/p" i)})

(def ^:private tied-refusal
  "A :want-tie-at-minimum refusal as after-selection returns it (tie then
   test, slice 1): two tied cascades with their scored nodes, nested deeply
   enough that the failure record's bounded copy cuts them."
  {:kind :want-tie-at-minimum
   :tied-cascade-ids ["want/c1" "want/c2"]
   :G 0.95 :unrefused 3 :target target
   :tied-cascades [{:cascade-id "want/c1" :nodes (mapv tied-node [0 1 2])}
                   {:cascade-id "want/c2" :nodes (mapv tied-node [3 4])}]
   :test-history-source {:status :absent :reason :no-test-record-source}})

(def ^:private probe-recruitment
  "What after-selection keeps of a recruitment read whose manifest carries
   marker values (item 15a)."
  {:manifest {:path "/probe/recruitment-SHAPROBE.edn" :sha256 "SHAPROBE"}
   :reader {:seat "seat-PROBE" :job-ids ["job-PROBE-1" "job-PROBE-2"]
            :prompt-sha256s {:statements "psha-PROBE-1" :judgement "psha-PROBE-2"}}
   :reply-sha256s {:statements [{:job-id "job-PROBE-1" :raw-reply-sha256 "rawsha-PROBE-1"}]
                   :judgement "rawsha-PROBE-2"}})

(deftest a-tied-click-keeps-the-tied-cascades-nodes-on-its-run-record
  (let [{:keys [result record]}
        (click! "want-retained-tie" (constantly nil)
                {:want-execution-fn
                 (fn [_ _] {:refusal tied-refusal
                            :recruitment probe-recruitment
                            :policies [{:cascade-id "want/c1"} {:cascade-id "want/c2"}
                                       {:cascade-id "want/c3"}]})})
        w (retained record)]
    (is (= :abstained (:outcome result)) (pr-str (select-keys result [:outcome])))
    (is (= outer-id (:selection-id w)) (pr-str w))
    (is (= :refused (get-in w [:after-selection :status])))
    (is (= tied-refusal (get-in w [:after-selection :refusal]))
        "the run record's copy of the refusal is whole, nodes included")
    (is (every? #(string? (:row-id %))
                (mapcat :nodes (get-in w [:after-selection :refusal :tied-cascades]))))
    (is (= ["want/c1" "want/c2" "want/c3"] (get-in w [:after-selection :policy-ids]))
        "every scored policy's id, not []")
    (is (= probe-recruitment (get-in w [:after-selection :recruitment]))
        "a tied click's record leads to the reader exchange too")))

(deftest a-want-click-record-leads-to-the-reader-exchange
  ;; item 15a: the real after-selection, its manifest read stubbed with
  ;; marker values; the run record keeps the manifest's path and sha, the
  ;; reader block, the reply shas, and none of the reply text
  (let [marked (-> manifest
                   (assoc :status :ok :path "/probe/recruitment-SHAPROBE.edn" :sha256 "SHAPROBE")
                   (assoc-in [:manifest :reader] (:reader probe-recruitment))
                   (assoc-in [:manifest :statements]
                             {:kept [] :dropped []
                              :readings [{:job-id "job-PROBE-1" :raw-reply-sha256 "rawsha-PROBE-1"}]
                              :raw-reply "raw-PROBE-1 text" :raw-reply-sha256 "rawsha-PROBE-1"})
                   (assoc-in [:manifest :judgement]
                             {:raw-reply "raw-PROBE-2 text" :raw-reply-sha256 "rawsha-PROBE-2"}))
        {:keys [record]}
        (with-redefs [manifest marked]
          (click! "want-retained-recruitment"
                  (fn [entry] {:status :cascade-ready :cascade-digest (canonical entry)})))
        w (retained record)]
    (is (= :entry (get-in w [:after-selection :status])) (pr-str (:after-selection w)))
    (is (= probe-recruitment (get-in w [:after-selection :recruitment])))
    (is (not (str/includes? (pr-str record) "raw-PROBE")) "no raw reply text on the record")
    ;; item 15: the click ask is retired; the record's typed "no ask" stays
    (is (= {:status :not-applicable :reason :selection-complete-no-ask-required}
           (:interpretation-ask record)))
    ;; the world-at-selection half of the retired a-selecting-tick-never-asks
    (is (= :wm/world-at-selection-v1 (get-in record [:world-at-selection :schema])))
    (is (string? (get-in record [:world-at-selection :selection-input-digest])))))

(deftest a-click-whose-recruitment-refused-has-no-recruitment-key
  (let [{:keys [record]}
        (click! "want-retained-recruitment-refusal" (constantly nil)
                {:want-execution-fn (fn [_ _] {:refusal {:kind :reader-contact-missing}})})
        w (retained record)]
    (is (= :refused (get-in w [:after-selection :status])) (pr-str (:after-selection w)))
    (is (not (contains? (:after-selection w) :recruitment)))))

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
           (select-keys (get-in w [:after-selection :refusal]) [:kind :path])))
    ;; no want entry, so no R16 reading from one
    (is (= {:status :absent :reason :no-want-entry}
           (get-in record [:aif-readings :r16-thetas])))))

(deftest a-click-without-a-want-selection-records-its-absence
  (is (= {:schema :wm/want-selection-v1 :status :absent
          :reason :no-want-selection-retained}
         (runner/want-selection-record nil))))

;; ---------------------------------------------------------------------------
;; The readings swap (Joe, 2026-12-07: swap, not deletion; OPTIONS-wm.md, the
;; judge's AIF steps at the cut, option (b)). The judge still runs once per
;; click for its readings; its choice is discarded.

(def ^:private reading-fns
  "The six rows' matched functions (b1-reachability), each wrapped by a
   counting spy around the production function."
  {:R2 [#'futon2.aif.observation/observe]
   :R3 [#'futon2.report.war-machine/apply-arena-belief-events]
   :R7 [#'futon2.aif.precision/update-precision-state]
   :R8 [#'futon2.aif.free-energy/compute-prediction-error
        #'futon2.aif.free-energy/channel-prediction-error]
   :R12 [#'futon2.aif.calibration-cycle/check-apparatus
         #'futon2.aif.calibration-cycle/apparatus-return]
   :R16 [#'futon2.aif.learning-trial-ledger/pattern-theta]})

(defn- pinned-graph
  "A pinned pattern graph naming the fixture's two patterns, as production
   supplies full-loop-runtime/default-pattern-graph-path; without one the
   judge abstains :graph-path-not-supplied before it forms a family."
  []
  (let [file (io/file (temp-dir "want-aif-graph-") "graph.json")]
    (spit file (json/generate-string
                {:records 0 :patterns (count patterns)
                 :pattern_ids patterns
                 :summary [{:through "why" :edges 0} {:through "how" :edges 0}]
                 :edges []}))
    (graph-pin/pin! file)
    (str file)))

(defn- real-judge-click!
  "One want click whose readings come from the REAL runtime :judge-fn
   (full-loop-runtime/production-defaults: selection-judge ->
   generate-war-machine -> judge) over hermetic inputs. Stubbed: the network
   (every HTTP call answers 503, except one valid portfolio state) and the
   registry's reads, which read a fixture code root holding M-test instead
   of substrate-2 and ~/code. A first click publishes the target's reading
   and squares; the second click's readings, taken before its selection, see
   them, as a click after an earlier selection of the target would. Returns
   the second click, the spy counts and the judge's (discarded) decision.
   With :portfolio? false the portfolio endpoint answers 503 as well, as it
   does during a futon3c hiccup. The learning-trial ledger is a private root
   holding one recorded (successful) trial for test/one."
  [run-id & {:keys [portfolio?] :or {portfolio? true}}]
  (let [calls (atom {})
        ledger-root (str (temp-dir "want-aif-ledger-"))
        _ (spit (io/file ledger-root "attempts.edn")
                (pr-str {:schema :wm/attempt-learning-count-v1
                         :identity "fixture/trial-1" :pattern-key "test/one"
                         :observed true}))
        {:keys [root path]} (mission-repo!)
        spies (into {}
                    (for [v (mapcat val reading-fns)]
                      (let [f @v]
                        [v (fn [& args]
                             (swap! calls update (symbol v) (fnil inc 0))
                             (apply f args))])))]
    (with-redefs-fn
      (merge spies
             {#'mission-registry/load-missions-from-substrate
              (fn [& _] (mission-registry/load-missions-from-files root))
              #'mission-registry/default-code-root root
              #'babashka.http-client/get
              (fn [url & _]
                ;; one valid portfolio state, unless :portfolio? false
                (if (and portfolio? (re-find #"/api/alpha/portfolio/state" (str url)))
                  {:status 200
                   :body "{\"ok\":true,\"state\":{\"mu\":{\"mode\":\"BUILD\",\"urgency\":0.1},\"tau\":1.0,\"step-count\":1}}"}
                  {:status 503 :body ""}))
              #'babashka.http-client/post (fn [& _] {:status 503 :body ""})})
      (fn []
        (let [in (assoc (inputs) :source-path path)
              judge0 (:judge-fn (runtime/production-defaults
                                 (merge (fixture/isolated-runner-opts)
                                        {:task {:id target}}
                                        (select-keys in [:target-reading-root
                                                         :occurrence-square-root])
                                        {:pattern-library-root (str (:library-root in))
                                         :pattern-graph-path (pinned-graph)})))
              last-decision (atom nil)
              judge (fn [days] (let [g (judge0 days)]
                                 (reset! last-decision (get-in g [:judgement :decision]))
                                 g))
              ready (fn [entry] {:status :cascade-ready :cascade-digest (canonical entry)})
              extra {:judge-fn judge ::inputs in :learning-trial-ledger-root ledger-root}
              _first (click! (str run-id "-first") ready extra)
              _ (reset! calls {})]
          (assoc (click! run-id ready extra)
                 :calls @calls
                 :judge-decision (select-keys @last-decision [:status :kind :refusals])))))))

(defn- called? [calls row]
  (some #(pos? (get calls (symbol %) 0)) (get reading-fns row)))

(deftest the-real-judge-still-produces-the-six-readings-on-a-want-click
  (let [{:keys [result record executed calls judge-decision]} (real-judge-click! "want-aif-readings")
        cell (:aif-readings record)
        readings (:readings cell)]
    (is (= 1 (count executed)) "the want click still reaches cascade execution")
    (is (= :computed (:status cell)) (pr-str (dissoc cell :readings :r12-admission)))
    (is (false? (:read-by-selection cell)))
    (testing "R2: the fourteen channels, from observation/observe"
      (is (called? calls :R2) (pr-str calls))
      (is (= 14 (count (get-in readings [:observation-envelope :channels]))))
      (is (= :futon2.aif/tagged-observation (get-in readings [:observation-envelope :type]))))
    (testing "R3: the belief update, from apply-arena-belief-events"
      (is (called? calls :R3) (pr-str calls))
      (is (map? (:belief readings)))
      (is (contains? readings :belief-pre)))
    (testing "R7: precision, from update-precision-state"
      (is (called? calls :R7) (pr-str calls))
      (is (map? (:precision-state readings))))
    (testing "R8: prediction errors, from compute-prediction-error"
      (is (called? calls :R8) (pr-str calls))
      (is (map? (:prediction-errors readings))))
    (testing "R12: the apparatus admission, from check-apparatus and apparatus-return"
      (is (called? calls :R12) (pr-str calls))
      (is (contains? (:r12-admission cell) :check) (pr-str (:r12-admission cell))))
    (testing "R16: pattern-theta for each of the want entry's patterns"
      ;; claude-27's ruling: R16 is read from the want entry after selection.
      (let [entry-patterns (set (keep :pattern (get-in (first executed)
                                                       [:action :arrangement :nodes])))
            thetas (:r16-thetas cell)]
        (is (= (set patterns) entry-patterns) "the fixture's entry arranges both patterns")
        (is (= (count entry-patterns)
               (get calls 'futon2.aif.learning-trial-ledger/pattern-theta))
            (pr-str calls))
        (is (= :want-entry-patterns (:r16-source cell)))
        (is (= entry-patterns (set (keys thetas))) (pr-str thetas))
        (is (= {:status :recorded-trials :theta 3/4 :trials-count 1}
               (select-keys (get thetas "test/one") [:status :theta :trials-count])))
        (is (= :no-recorded-trials (get-in thetas ["test/two" :status]))))
      ;; The judge's own thetas stay empty: it looks for a target reading at
      ;; the current excerpt's digest, the want path publishes under the
      ;; whole mission text's sha, so the judge abstains
      ;; :stale-target-reading before it forms a family.
      (is (= :stale-target-reading
             (get-in judge-decision [:refusals 0 :failure-kind]))
          (pr-str judge-decision))
      (is (= {} (:r16-judge-thetas cell))))
    (testing "the judge's choice is discarded"
      (is (= {:status :discarded :reason :outer-selection-is-the-route}
             (select-keys (:judge-choice cell) [:status :reason])))
      (is (= target (get-in (first executed) [:action :target]))))
    (is (not= ::timeout result))))

(deftest the-readings-survive-an-unavailable-portfolio-endpoint
  ;; With futon3c's portfolio endpoint down, scan-aif-heads leaves a nil head
  ;; in :missing; head-priorities used to throw an NPE on it, and every click
  ;; during the outage recorded :readings-failed.
  (let [{:keys [record executed]} (real-judge-click! "want-aif-readings-no-portfolio"
                                                     :portfolio? false)
        cell (:aif-readings record)]
    (is (= 1 (count executed)))
    (is (= :computed (:status cell)) (pr-str (select-keys cell [:status :reason :error])))
    (is (= 14 (count (get-in cell [:readings :observation-envelope :channels]))))))

(deftest a-nil-missing-head-yields-no-priority
  (is (= [] (vec (#'futon2.report.war-machine/head-priorities {:missing [nil] :heads []})))))

(deftest the-allow-list-keeps-only-the-readings
  (let [judge {:decision {:status :selected :action {:id "judge/choice" :target "M-other"}}
               :made-up/extra 42
               :belief {"M-test" {:a 1.0}}
               :precision-state {:ch {:pi 1.0}}}
        cell (runner/aif-readings-cell {:judgement judge})
        want {:decision {:action {:id "want/c1"}} :outer-task-selection {:id "o"}}
        merged (runner/with-aif-readings want (select-keys judge runner/aif-reading-keys))]
    (is (= {:action {:id "want/c1"}} (:decision merged)) "the want decision is untouched")
    (is (not (contains? merged :made-up/extra)))
    (is (= :judge-readings (:aif-readings-source merged)))
    (is (= {"M-test" {:a 1.0}} (:belief merged)))
    (is (not (contains? (:readings cell) :decision)))
    (is (not (contains? (:readings cell) :made-up/extra)))
    (is (= #{:belief :precision-state :observation-envelope} (set (keys (:readings cell)))))
    (is (= :discarded (get-in cell [:judge-choice :status])))))

(deftest a-failing-readings-producer-does-not-stop-the-click
  (let [{:keys [record executed]}
        (click! "want-aif-readings-failed"
                (fn [entry] {:status :cascade-ready :cascade-digest (canonical entry)})
                {:judge-fn (fn [_] (throw (NullPointerException. "scan blew up")))})]
    (is (= 1 (count executed)) "the click went on to cascade execution")
    (is (= {:status :absent :reason :readings-failed}
           (select-keys (:aif-readings record) [:status :reason])))
    (is (= {:class "java.lang.NullPointerException" :message "scan blew up" :failure-kind nil}
           (select-keys (get-in record [:aif-readings :error]) [:class :message :failure-kind])))
    (is (string? (get-in record [:aif-readings :error :at])) "the throw site is named")))

(deftest a-judge-refusal-is-recorded-as-refused-readings
  (let [{:keys [record executed]}
        (click! "want-aif-readings-refused"
                (fn [entry] {:status :cascade-ready :cascade-digest (canonical entry)})
                {:judge-fn (fn [_] (throw (ex-info "No task selection policy"
                                                   {:absent :no-task-selection-policy})))})]
    (is (= 1 (count executed)))
    (is (= {:status :absent :reason :readings-refused :refusal :no-task-selection-policy}
           (select-keys (:aif-readings record) [:status :reason :refusal])))))

;; ---------------------------------------------------------------------------
;; W1 (claude-27, 2026-12-07): a want cascade through the D4 resume to
;; construction. The real execute-selected-cascade! holds :compile; the real
;; runtime/open-cascade-resume-handler contacts the author and a distinct
;; reviewer, checks the delivery, hot-loads the reviewed namespace, validates
;; its product and retries the held phase; the click goes on to construction.
;;
;; Stubbed: only the two answer functions (the seats). The author stub does
;; what an author does: it writes an authored namespace answering the
;; requisition's holes, commits it on the canonical repository's HEAD and
;; answers with its descriptor. The canonical repository is a temporary git
;; repository (patch-delivery/canonical-repository is pointed at it) and its
;; src/ is served on the click thread's context classloader while the handler
;; runs, so the real check-delivery (committed on HEAD, and the serving
;; resource) and the real patch-loader (require :reload, load-identity digest)
;; run unchanged.

(defn- git! [dir & args]
  (let [r (apply sh/sh "git" "-C" (str dir) args)]
    (when-not (zero? (:exit r))
      (throw (ex-info "git failed" (assoc r :args args))))
    (:out r)))

(defn- canonical-repo! []
  (let [dir (.getCanonicalFile (temp-dir "w1-canonical-"))]
    (git! dir "init" "-q")
    (spit (io/file dir "README") "W1 canonical repository\n")
    (git! dir "add" ".")
    (git! dir "-c" "user.name=w1" "-c" "user.email=w1@test" "commit" "-q" "-m" "init")
    dir))

(defn- hole-ids [req] (mapv :hole-id (:holes req)))

(defn- clause [hole round]
  {:operation (keyword (str "apply-" (str/replace (str (first hole)) "/" "-")))
   :capability :wm/pattern-apply
   :completion-check [:w1-observable (str "round " round ": the occurrence "
                                          (pr-str hole) " is applied")]})

(defn- write-authored! [repo req round]
  (let [n (str "futon2.aif.wm.authored.w1-" (subs (:requisition-id req) 0 12)
               "-" round "-" (System/nanoTime))
        rel (str "src/" (-> n (str/replace "." "/") (str/replace "-" "_")) ".clj")
        clauses (into {} (map (fn [h] [h (clause h round)])) (hole-ids req))
        text (str "(ns " n "\n"
                  "  \"W1 fixture: authored clauses for held cascade "
                  (:cascade-digest req) ", round " round ".\"\n"
                  "  (:require [futon2.aif.load-identity :as load-identity]))\n\n"
                  "(load-identity/register! *ns* *file*)\n\n"
                  "(def clauses '" (pr-str clauses) ")\n\n"
                  "(defn decisions [{:keys [cascade-digest phase]}]\n"
                  "  (if (and (= cascade-digest " (pr-str (:cascade-digest req)) ")\n"
                  "           (= phase " (pr-str (:phase req)) "))\n"
                  "    clauses\n"
                  "    {:status :error :kind :patch-cascade-context-mismatch}))\n")
        f (io/file repo rel)]
    (io/make-parents f)
    (spit f text)
    (git! repo "add" rel)
    (git! repo "-c" "user.name=w1" "-c" "user.email=w1@test" "commit" "-q" "-m" n)
    {:namespace n :var "decisions"
     :source-digest (identity/sha256 (.getBytes ^String text "UTF-8"))
     :commit (str/trim (git! repo "rev-parse" "HEAD"))
     :clauses clauses}))

(defn- envelope [job m]
  {:state "done" :job-id job :result (json/generate-string m)})

(defn- w1-author-fn
  "The author seat: for the requisition (or its objection round) write,
   commit and describe one authored namespace."
  [repo author contacts]
  (fn [request]
    (let [revision? (contains? request :objection)
          req (if (contains? request :requisition) (:requisition request) request)
          round (if revision? "revision" "first")
          {:keys [clauses] :as patch} (write-authored! repo req round)]
      (swap! contacts conj [:author round])
      (envelope (str "job-author-" round)
                {:requisition-id (:requisition-id req)
                 :cascade-digest (:cascade-digest req)
                 :by author
                 :decisions (mapv (fn [[h c]] (assoc c :hole (pr-str h))) clauses)
                 :patch (dissoc patch :clauses)}))))

(defn- w1-reviewer-fn
  "The reviewer seat. VERDICTS is the sequence of verdicts it gives, one per
   contact: :accept, or :object (an explicit refusal with a reason)."
  [reviewer verdicts contacts]
  (let [left (atom verdicts)]
    (fn [{:keys [requisition author-answer]}]
      (let [v (first @left)]
        (swap! left rest)
        (swap! contacts conj [:reviewer v])
        (envelope (str "job-reviewer-" (count @contacts))
                  (if (= :accept v)
                    {:requisition-id (:requisition-id requisition)
                     :cascade-digest (:cascade-digest requisition)
                     :patch {:source-digest (get-in author-answer [:patch :source-digest])}
                     :accepted true :accepted-by reviewer}
                    {:accepted false :accepted-by nil
                     :reason "the completion checks do not name an observable"}))))))

(defn- serving
  "The real handler, run with REPO's src/ on the click thread's context
   classloader (what a serving JVM with REPO on its classpath sees)."
  [handler repo]
  ;; the directory must exist when its URL is made, or the URL lacks the
  ;; trailing slash that marks a directory and the loader reads it as a jar
  (.mkdirs (io/file repo "src"))
  (let [loader (java.net.URLClassLoader.
                (into-array java.net.URL [(.toURL (io/file repo "src/"))])
                (.getContextClassLoader (Thread/currentThread)))]
    (fn [& args]
      (let [t (Thread/currentThread)
            old (.getContextClassLoader t)]
        (.setContextClassLoader t loader)
        (try (apply handler args)
             (finally (.setContextClassLoader t old)))))))

(defn- d4-click!
  "One want click through the real execution seam and the real D4 handler."
  [run-id {:keys [author reviewer verdicts]}]
  (let [repo (canonical-repo!)
        contacts (atom [])
        events (atom [])
        constructed (atom [])
        handler (runtime/open-cascade-resume-handler
                 {:open-cascade-author-answer-fn (w1-author-fn repo author contacts)
                  :open-cascade-reviewer-answer-fn (w1-reviewer-fn reviewer verdicts contacts)
                  :delivery-failure-evidence-root (str (temp-dir "w1-delivery-evidence-"))})
        click (with-redefs [patch-delivery/canonical-repository (str repo)]
                (click! run-id nil
                        (merge (temp-roots)
                               {:author author :reviewer reviewer
                                :roster-fn (fn [_] (into {} (for [a (distinct [author reviewer])]
                                                              [(keyword a) {:status "idle" :invoke-ready? true}])))
                                :open-cascade-resume-fn (serving handler repo)
                                :phase-log-fn #(swap! events conj %)
                                :construct-fn (fn [entry]
                                                (swap! constructed conj entry)
                                                (runner/construct-for-decision entry))})))]
    (assoc click :contacts @contacts :events @events :constructed @constructed)))

(defn- d4-phases [events]
  (into {} (map (fn [e] [(:phase e) (select-keys e [:status :kind :outcome])]))
        (filter #(and (= :end (:transition %))
                      (#{:cascade-execution :cascade-resume :construction} (:phase %)))
                events)))

;; Known failing (test debts 4a, claude-32, 2026-12-08): the pre-author
;; baseline here is taken by the real mission-observation/capture-before,
;; with nothing stubbed. It reads the git repository /home/joe/storage (the
;; fixture directory sits under it), its one row is {:status :missing :kind
;; :different-artifact-repository} with :observed nil, and its status is still
;; :captured, so the click passes the baseline guard and stops at
;; :pre-author-baseline-durability-disabled instead of the
;; :pre-author-baseline-unavailable asserted below. The expectation is left as
;; written until the item on whether an all-:missing baseline is :captured
;; (and on the fixture's repository) is decided.
(deftest w1-a-want-cascade-resumes-through-d4-to-construction
  (let [{:keys [result record executed contacts events constructed]}
        (d4-click! "want-w1" {:author "w1-author" :reviewer "w1-reviewer"
                              :verdicts [:accept]})
        phases (d4-phases events)
        entry (first executed)
        occurrences (vec (sort-by pr-str (map :occurrence-id
                                              (get-in entry [:action :arrangement :nodes]))))
        delivery (:answer-delivery record)]
    (is (not= ::timeout result))
    (testing "the real seam holds :compile"
      (is (= {:status :cascade-enactment-open :kind :wm/open-cascade-execution-error}
             (select-keys (:cascade-execution phases) [:status :kind]))
          (pr-str phases)))
    (testing "the real D4 handler resumes it with one author and one distinct reviewer"
      (is (= [[:author "first"] [:reviewer :accept]] contacts))
      (is (= :resumed (get-in phases [:cascade-resume :status])) (pr-str phases)))
    (testing "the resume record on the run record: the reviewed patch answered every hole"
      (is (= :reviewed-patch-function (:source delivery)) (pr-str delivery))
      (is (string? (:requisition-id delivery)))
      (is (= occurrences (:answered delivery)))
      (is (true? (:claim-matches? delivery)))
      (is (= [] (:author-response-defects delivery)))
      (is (re-matches #"[0-9a-f]{40}" (str (get-in delivery [:patch :commit])))))
    (testing "the click reaches construction"
      (is (= :ok (get-in phases [:construction :outcome])) (pr-str phases))
      (is (= 1 (count constructed)))
      (is (every? #(contains? (get-in record [:registered-run/timing :phase-timings-ms]) %)
                  [:cascade-execution :cascade-resume :construction]))
      ;; the fixture stops after construction, at the pre-author baseline (its
      ;; code-state stub has no mission baseline); that is past W1's bar
      (is (= {:kind :pre-author-baseline-unavailable :stage :construction}
             (select-keys (:failure record) [:kind :stage]))))
    (testing "the entry is still the want entry, held and resumed alike"
      (is (= 2 (count executed)) "the held execution and the resumed retry")
      (is (apply = (map canonical executed)))
      (is (seq (get-in entry [:action :want])))
      (is (= (get-in entry [:action :id]) (get-in (first constructed) [:action :id])
             (get-in record [:decision :chosen :id]))
          (pr-str (get-in record [:decision :chosen :id])))
      (is (true? (get-in record [:want-selection :validated?]))))))

(deftest w1-the-same-agent-as-author-and-reviewer-is-refused-and-held
  (let [{:keys [result record contacts events constructed]}
        (d4-click! "want-w1-same" {:author "w1-author" :reviewer "w1-author"
                                   :verdicts [:accept]})
        phases (d4-phases events)]
    (is (not= ::timeout result))
    (is (= [] contacts) "no seat is contacted")
    (is (= {:status :error :kind :requisition-author-equals-reviewer}
           (select-keys (:cascade-resume phases) [:status :kind]))
        (pr-str phases))
    (is (empty? constructed))
    (is (= {:kind :requisition-author-equals-reviewer :stage :cascade-resume}
           (select-keys (:failure record) [:kind :stage]))
        (pr-str (dissoc (:failure record) :causes)))))

(deftest w1-a-reviewer-objecting-twice-holds-the-click-typed
  (let [{:keys [result record contacts events constructed]}
        (d4-click! "want-w1-object" {:author "w1-author" :reviewer "w1-reviewer"
                                     :verdicts [:object :object]})
        phases (d4-phases events)]
    (is (not= ::timeout result))
    (is (= [[:author "first"] [:reviewer :object] [:author "revision"] [:reviewer :object]]
           contacts)
        "one objection round: the same author revises, the same reviewer re-reviews")
    (is (= {:status :error :kind :open-cascade-review-refused}
           (select-keys (:cascade-resume phases) [:status :kind]))
        (pr-str phases))
    (is (empty? constructed))
    (is (= {:kind :open-cascade-review-refused :stage :cascade-resume}
           (select-keys (:failure record) [:kind :stage]))
        (pr-str (dissoc (:failure record) :causes)))))
