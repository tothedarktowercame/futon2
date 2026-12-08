(ns futon2.test-support.want-selection
  "Opt-in: a click that holds an outer selection, for tests whose behaviour
  comes after selection. Since the merge of PC-R2' (b1), e8c237186, a click
  selects through :outer/selection and want-execution/after-selection; the
  judge runs only for its readings, its choice is discarded and its throw is
  a typed absence that never stops the click. A test that supplied its
  selection (or its failure) through :judge-fn now abstains at
  :no-outer-selection before reaching what it tests.

  What this gives a test:
  - `opts`: :outer/selection in the shape full-loop-runtime retains (with a
    valid enactment pin), merged over EXTRA;
  - `with-want-inputs`: the want-execution input builders that read live
    sources (mission file, recruitment, authoring, test history) replaced by
    fixed inputs, as want-after-selection-click-test does;
  - `with-ready-cascade`: those inputs, and the cascade execution
    returning ready for the canonical cascade the selection bound, so the
    click goes on to construction, dispatch, build and close;
  - `throwing-after-selection`: a :want-execution-fn that throws, which is
    where a test that threw from :judge-fn to fail the :selection phase now
    throws.

  Deliberately NOT a default in isolated-runner-opts: a test that does not
  ask for a selection must not pass through one. The inputs mirror
  want-after-selection-click-test (claude-27's W1 harness); that file keeps
  its own copy."
  (:require [clojure.java.io :as io]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.row-id :as row-id]
            [futon2.aif.want-recruitment-reading :as recruitment]
            [futon2.aif.wm.cascade-decision :as wm-cascade-decision])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]
           [java.time Instant]))

(def target "M-test")
(def mission-text "# M-test\n\n- [ ] serve this want\n")
(def patterns ["test/one" "test/two"])

(defn- temp-dir [prefix]
  (.toFile (Files/createTempDirectory prefix (make-array FileAttribute 0))))

(def ^:dynamic *target*
  "The mission the outer selection names: `target` unless with-want-inputs
  was given a :want-row, when it is that call's :mission-id."
  target)

(defn outer-selection
  "The retained outer selection for *target*, completed five seconds ago, with
  the enactment pin validate-enactment-pin! checks."
  [run-id]
  (let [base {:cascade-id "outer/c1"
              :cascade-digest "outer-digest"
              :chosen-class {:id "chosen"}
              :selection {:selected {:target *target*}}
              :run-id run-id
              :completed-at (str (.minusSeconds (Instant/now) 5))}]
    (assoc base :enactment
           {:mode :implementation
            :outer-cascade-id "outer/c1"
            :selection-sha (outer-select/enactment-selection-sha base)})))

(defn opts
  "EXTRA with an outer selection for RUN-ID (EXTRA's :run-id, else
  \"want-selected\"), and a fresh :on-prod-history-root. A want cascade's
  precedence carries a :co-apply map, so the click checkpoints its selection
  there under run-id and attempt-id; tests that share a run-id in one JVM
  would otherwise collide (\"on-production history checkpoint collision\")."
  [extra]
  (let [run-id (or (:run-id extra) "want-selected")]
    (merge {:run-id run-id
            :outer/selection (outer-selection run-id)
            :on-prod-history-root (str (temp-dir "want-selected-on-prod-"))}
           extra)))

(defn- pattern-text [id]
  (str "@flexiarg " id "\n@title " id "\n! conclusion: test\n"
       "  + IF: the mission is open\n"
       "  + HOWEVER: evidence is incomplete\n"
       "  + THEN: test the regularity\n"
       "  + BECAUSE: testing resolves it\n"))

(defn- inputs []
  (let [root (temp-dir "want-selected-")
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
     :test-history {}
     :q6/predecessor {:status :absent :reason :no-earlier-started-run}
     :r20/makeup {:precision-iterations 1 :makeup/sha256 "fixture"}}))

(defn- manifest
  "The recruitment manifest for one open ROW (its line number) with text
  ROW-TEXT in mission TARGET, whose text is TEXT; both test patterns
  recruited strongly. HOLE-ID, when given, is the row's checkbox id, carried
  on the want as read-recruitment! carries it (item 26 slice A)."
  ([target text row row-text] (manifest target text row row-text nil))
  ([target text row row-text hole-id]
  (let [id (row-id/row-id target row-text)]
    {:manifest
     {:record {:schema :wm/want-recruitment-v1 :target target
               :mission-sha256 (identity/sha256 (.getBytes ^String text "UTF-8"))
               :library-commit "fixture"
               :wants [(cond-> {:row row :row-id id
                                :recruited
                                (mapv (fn [p] {:pattern p :relation "explains-why-open"
                                               :judgement "strong" :because "testing resolves it"
                                               :why "open" :test "run it"})
                                      patterns)}
                         hole-id (assoc :hole-id hole-id))]}
      :candidates {id (mapv (fn [p] {:pattern p :pool "library"
                                     :because "testing resolves it"})
                            patterns)}}})))

(defn- answer-fn [{:keys [target analysis-digest occurrences]}]
  {:schema "wm/occurrence-square-maps-v2" :target target
   :analysis_digest analysis-digest
   :entries
   (mapv (fn [{:keys [occurrence-id]}]
           {:occurrence_id occurrence-id
            :I1 {:element "open mission" :source "mission row"}
            :I2 {:element "incomplete evidence" :source "mission row"}
            :G {:element "testing regularity" :source "pattern ground"}
            :B {:element "resolved want" :source "pattern then"}})
         occurrences)})

(defn with-want-inputs
  "Call F with the want-execution input builders reading fixed inputs (no
  live mission file, recruitment seat, authoring seat or test history).
  OVERRIDES, when given, is merged over the mission inputs (for example a
  test's own :mission-text).

  To serve a real mission rather than the stub M-test, OVERRIDES also gives
  :want-row {:row N :text ROW-TEXT}, the open row the manifest recruits
  (optionally with :hole-id, the row's checkbox id, put on its want), with
  :mission-id, :mission-text, :source-path and :code-root for that mission.
  The outer selection then names :mission-id, and the manifest is keyed by
  that row's row-id and hashes :mission-text. :source-path must lie under
  :code-root, so the source contract's locator names the mission's own repo.
  Without :want-row the stub's manifest and selection are used unchanged."
  ([f] (with-want-inputs {} f))
  ([overrides f]
  (let [{:keys [want-row]} overrides
        in (merge (inputs) (dissoc overrides :want-row))
        recruited (if want-row
                    (manifest (:mission-id in) (:mission-text in)
                              (:row want-row) (:text want-row) (:hole-id want-row))
                    (manifest target mission-text 3 "- [ ] serve this want"))]
    (binding [*target* (if want-row (:mission-id in) target)]
      (with-redefs [runner/want-mission-inputs (fn [_ _] in)
                    runner/want-recruitment-inputs (fn [_] {})
                    runner/want-authoring-inputs
                    (fn [_] {:author "test-author" :answer-fn answer-fn})
                    runner/want-test-history (fn [_] {:test-history {}})
                    recruitment/read-recruitment! (fn [_] recruited)]
        (f))))))

(defn throwing-after-selection
  "A :want-execution-fn that throws T: the :selection phase fails after the
  outer selection is held, which is where a test that threw from :judge-fn
  now throws."
  [t]
  (fn [_ _] (throw t)))

(defn with-lane-construction
  "Call F with construct-selected-action building a want entry through the
  :default lane method, as it did before the want action had a kind.

  For tests whose stubbed cascade execution returns :cascade-ready without
  :compiled-digest. Production's :cascade-ready always carries one, and the
  runner builds the entry through compiled-cascade-construction from the
  compiled record; an entry without it reaches construct-selected-action's
  :want-cascade method, which refuses (shot 3, box S2). An entry with
  :compiled-cascade still takes the compiled route (construct-for-decision
  never calls construct-selected-action for it), so a click through the real
  execution seam is unaffected. Redefined at construct-selected-action, not
  construct-for-decision, because several tests capture
  runner/construct-for-decision as :construct-fn before this is in place."
  [f]
  (let [construct runner/construct-selected-action
        lane (get-method runner/construct-selected-action :default)]
    (with-redefs [runner/construct-selected-action
                  (fn [entry]
                    (if (= :want-cascade (get-in entry [:action :kind]))
                      (lane entry)
                      (construct entry)))]
      (f))))

(defn with-ready-cascade
  "with-want-inputs, and execute-selected-cascade! returning ready for the
  canonical cascade the selection bound (as want-after-selection-click-test's
  ready executions do), so the click goes on past execution. OVERRIDES as
  in with-want-inputs.

  Not production's construction route: the ready execution carries no
  :compiled-digest (no compiled record exists for the stub cascade), so the
  entry is built through with-lane-construction. No want-path test through
  this helper exercises the production constructor."
  ([f] (with-ready-cascade {} f))
  ([overrides f]
   (with-want-inputs
     overrides
     #(with-redefs [wm-cascade-decision/execute-selected-cascade!
                    (fn [entry _]
                      {:status :cascade-ready
                       :cascade-digest (get-in entry [:canonical-cascade :digest])})]
        (with-lane-construction f)))))
