(ns futon2.aif.mission-registry-test
  "Tests for the mission-doc substrate adapter that flips
   `forward-model/can-propose? :open-mission` to true."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.action-proposer :as ap]
            [futon2.aif.forward-model :as fm]
            [futon2.aif.mission-registry :as mr])
  (:import (java.io File)
           (java.nio.file Files)
           (java.nio.file.attribute FileAttribute)))

(def ^:dynamic *tmpdir* nil)

(defn- with-tmpdir [f]
  (let [dir (Files/createTempDirectory "wm-mission-registry-test"
                                       (into-array FileAttribute []))]
    (binding [*tmpdir* (str dir)]
      (try (f)
           (finally
             (doseq [^File child (reverse (file-seq (io/file (str dir))))]
               (.delete child)))))))

(use-fixtures :each with-tmpdir)

(deftest task-document-kind-is-the-census-path-contract
  (is (= :mission (mr/task-document-kind "/code/futon4/holes/M-root.md")))
  (is (= :mission (mr/task-document-kind "/code/futon4/holes/missions/M-nested.md")))
  (is (= :excursion (mr/task-document-kind "/code/futon4/holes/E-root.md")))
  (is (= :excursion (mr/task-document-kind "/code/futon4/holes/excursions/E-nested.md")))
  (is (= :ticket (mr/task-document-kind "/code/futon4/holes/tickets/T-one.md")))
  (is (nil? (mr/task-document-kind "/code/futon4/holes/labs/M-false.md")))
  (is (nil? (mr/task-document-kind
             "/code/futon4/holes/labs/run/authority/holes/missions/M-snapshot.md"))
      "a nested snapshot is not an immediate census document")
  (is (nil? (mr/task-document-kind "/code/futon4/holes/qa/T-not-a-ticket.md"))))

(defn- write-mission!
  [relative-path body]
  (let [path (io/file *tmpdir* relative-path)]
    (io/make-parents path)
    (spit path body)
    (.getAbsolutePath path)))

(defn- write-primary-mission!
  "Legacy document fixtures model primary checkouts under the tightened contract."
  [relative-path body]
  (.mkdirs (io/file *tmpdir* (first (.split ^String relative-path "/")) ".git"))
  (write-mission! relative-path body))

(deftest load-missions-finds-top-level-mission-docs-test
  (write-primary-mission! "futon0/holes/missions/M-alpha.md"
                  (str "**Status:** OPEN\n"
                       "# Mission Alpha\n"))
  (write-primary-mission! "futon3/holes/missions/M-beta.md"
                  (str "**Status:** COMPLETE\n"
                       "# Mission Beta\n"))
  (write-primary-mission! "futon3/holes/missions/M-beta.journal/hinge-log.md"
                  "# Not a mission doc\n")
  (write-primary-mission! "futon5a/holes/missions/M-handoffs/README.md"
                  "# Not a top-level mission doc\n")
  (let [doc (mr/load-missions *tmpdir*)
        ids (set (map :id (:missions doc)))]
    (is (= #{"M-alpha" "M-beta"} ids))
    (is (not (contains? ids "hinge-log")))
    (is (not (contains? ids "README")))))

(deftest registry-rows-retain-requisition-and-source-pin-for-all-task-kinds
  (let [body (fn [id state]
               (str "# " id "\n\n**Requisition:** " state " — retained evidence\n\n"
                    "**Status:** OPEN\n"))]
    (write-primary-mission! "futon0/holes/missions/M-req.md"
                            (body "M-req" "completed"))
    (write-primary-mission! "futon0/holes/excursions/E-req.md"
                            (body "E-req" "in-progress"))
    (write-primary-mission! "futon0/holes/tickets/T-req.md"
                            (body "T-req" "completed"))
    (let [rows [(first (:missions (mr/load-missions *tmpdir*)))
                (first (:excursions (mr/load-excursions *tmpdir*)))
                (first (:tickets (mr/load-tickets *tmpdir*)))]
          mission-props (mr/mission-record-props *tmpdir* (first rows))]
      (is (= ["M-req" "E-req" "T-req"] (mapv :id rows)))
      (is (= [:completed :in-progress :completed]
             (mapv #(get-in % [:requisition :state]) rows)))
      (is (every? #(re-matches #"[0-9a-f]{64}" (get-in % [:source :sha256])) rows))
      (is (every? #(= (:path %) (get-in % [:source :path])) rows))
      (is (= (:requisition (first rows)) (:mission/requisition mission-props)))
      (is (= (get-in (first rows) [:source :sha256])
             (:provenance/sha256 mission-props))))))

(deftest registry-rows-retain-a-requisition-marker-below-status-metadata
  (write-primary-mission! "futon0/holes/excursions/E-status-first.md"
                          (str "# E-status-first\n\n"
                               "**Status:** DONE\n\n"
                               "**Requisition:** completed — retained receipt\n"))
  (let [row (first (:excursions (mr/load-excursions *tmpdir*)))]
    (is (= {:absent :no-requisition} (:requisition row))
        "state parsing keeps its first-line contract")
    (is (true? (:requisition-record? row))
        "population membership follows the marker wherever it occurs")))

(deftest load-missions-excludes-sandbox-and-derived-docs-test
  (write-primary-mission! "futon0/holes/missions/M-alpha.md"
                  (str "Status: OPEN\n"
                       "# Mission Alpha\n"))
  (write-primary-mission! "futon0/holes/missions/M-alpha.v1.md"
                  (str "Status: IDENTIFY (draft 1)\n"
                       "# Mission Alpha v1\n"))
  (write-primary-mission! "futon0/holes/missions/M-alpha.aif-wiring.md"
                  (str "Status: OPEN\n"
                       "# Mission Alpha wiring support\n"))
  (write-primary-mission! "futon3c/.state/night-shift-frames/frame/checkout/holes/missions/M-sandbox.md"
                  (str "Status: OPEN\n"
                       "# Sandbox Mission\n"))
  (let [doc (mr/load-missions *tmpdir*)
        ids (set (map :id (:missions doc)))]
    (is (= #{"M-alpha"} ids))))

(deftest open-missions-filters-closed-inactive-and-draft-test
  (let [entry (fn [id status]
                {:id id :status-class status :path (str "/fixture/" id ".md")
                 :source {:path (str "/fixture/" id ".md") :sha256 "fixture-sha"}})
        doc {:missions [(entry "M-open" :open)
                        (entry "M-active" :active)
                        (entry "M-partial" :partial)
                        (entry "M-unknown" :unknown)
                        (entry "M-complete" :complete)
                        (entry "M-inactive" :inactive)
                        (entry "M-draft" :draft)]}
        openes (mr/open-missions doc)]
    (is (= #{"M-open" "M-active" "M-partial" "M-unknown"}
           (set (map :id openes))))))

(deftest checked-acceptance-contract-is-a-retained-open-census-exclusion
  (write-primary-mission!
   "futon0/holes/missions/M-checked.md"
   (str "# Checked\n\n**Status:** OPEN\n\n"
        "## Acceptance checklist\n\n- [x] first\n- [X] second\n"))
  (write-primary-mission!
   "futon0/holes/missions/M-unchecked.md"
   (str "# Unchecked\n\n**Status:** OPEN\n\n"
        "## Acceptance checklist\n\n- [x] first\n- [ ] second\n"))
  (let [loaded (mr/load-missions *tmpdir*)
        census (mr/open-mission-census loaded)
        admitted (mr/open-missions loaded)
        enumerated (ap/propose mr/mission-enumerator-proposer
                               {:missions admitted})]
    (is (= ["M-unchecked"] (mapv :id admitted)))
    (is (= [{:id "M-checked"
             :reason :open-mission-without-wants}]
           (mapv #(select-keys % [:id :reason]) (:exclusions census))))
    (is (= :empty
           (get-in (first (:exclusions census)) [:mission/work-contract :status])))
    (is (= (set (map :id (:open census)))
           (set (map :target enumerated)))
        "openTasks and the enumerated selection population share one census")))

(deftest status-line-variants-are-classified-test
  (write-primary-mission! "futon0/holes/missions/M-plain.md"
                  (str "Status: DONE\n"
                       "# Plain Status\n"))
  (write-primary-mission! "futon0/holes/missions/M-heading.md"
                  (str "## Status: archived\n"
                       "# Heading Status\n"))
  (write-primary-mission! "futon0/holes/missions/M-bulleted.md"
                  (str "- **Status:** **CLOSED 2026-06-04**\n"
                       "# Bulleted Status\n"))
  (write-primary-mission! "futon0/holes/missions/M-draft.md"
                  (str "**Status:** SPECIFIED, NOT YET IMPLEMENTED\n"
                       "# Draft Status\n"))
  (let [by-id (->> (:missions (mr/load-missions *tmpdir*))
                   (map (juxt :id :status-class))
                   (into {}))]
    (is (= :complete (get by-id "M-plain")))
    (is (= :inactive (get by-id "M-heading")))
    (is (= :complete (get by-id "M-bulleted")))
    (is (= :draft (get by-id "M-draft")))))

(deftest open-hole-count-uses-representative-mission-work-signals-test
  (write-primary-mission! "futon0/holes/missions/M-live-work.md"
                  (str "**Status:** HEAD complete; DERIVE pending; INSTANTIATE next\n"
                       "# Live Work\n"
                       "- [ ] unchecked task\n"
                       "- [x] finished task\n"
                       "TODO: tighten the witness\n"
                       "hole: unresolved derivation case\n"
                       "Parent sorry: `sorry/example-open`\n"
                       "## Open questions\n"
                       "1. Which substrate owns the new edge?\n"
                       "2. How should the UI display it?\n"))
  (let [mission (->> (:missions (mr/load-missions *tmpdir*))
                     (filter #(= "M-live-work" (:id %)))
                     first)]
    (is (= :open (:status-class mission)))
    (is (= 7 (:open-hole-count mission)))))

(deftest open-hole-count-is-zero-for-closed-missions-test
  (write-primary-mission! "futon0/holes/missions/M-done.md"
                  (str "**Status:** DONE\n"
                       "# Done\n"
                       "- [ ] stale unchecked task from old plan\n"
                       "TODO: stale note\n"
                       "## Open questions\n"
                       "1. Historical question already closed\n"))
  (let [mission (->> (:missions (mr/load-missions *tmpdir*))
                     (filter #(= "M-done" (:id %)))
                     first)]
    (is (= :complete (:status-class mission)))
    (is (zero? (:open-hole-count mission)))))

(deftest default-open-missions-includes-at-least-one-addressable-mission-test
  (let [missions (mr/open-missions)
        ids (set (map :id missions))]
    (is (seq missions))
    (is (contains? ids "M-the-futon-stack"))))

(deftest can-propose-open-mission-when-state-has-missions-test
  (is (false? (fm/can-propose? {:missions []} :open-mission)))
  (is (false? (fm/can-propose? {} :open-mission)))
  (is (true? (fm/can-propose? {:missions [{:id "M-alpha"}]} :open-mission))))

(deftest can-execute-open-mission-requires-target-in-state-test
  (let [entry (fn [id] {:id id :path (str "/fixture/" id ".md")
                        :source {:path (str "/fixture/" id ".md") :sha256 "fixture-sha"}})
        state {:missions [(entry "M-alpha") (entry "M-beta")]}]
    (is (true? (fm/can-execute? state {:type :open-mission :target "M-alpha"})))
    (is (true? (fm/can-execute? state {:type :open-mission :target "M-beta"})))
    (is (true? (fm/can-execute? state {:type :open-mission
                                       :target "futon4-d/mission/alpha"})))
    (is (false? (fm/can-execute? state {:type :open-mission :target "M-missing"})))))

(deftest live-mission-target-normalizes-substrate-2-mission-endpoints-test
  (let [entry (fn [id status]
                {:id id :status-class status :path (str "/fixture/" id ".md")
                 :source {:path (str "/fixture/" id ".md") :sha256 "fixture-sha"}})
        missions [(entry "M-alpha" :open)
                  (entry "M-beta" :complete)
                  (entry "M-gamma" :draft)]]
    (is (= "M-alpha" (mr/mission-target-id "futon4-d/mission/alpha")))
    (is (= "M-alpha" (mr/mission-target-id "M-alpha")))
    (is (true? (mr/live-mission-target? missions "futon4-d/mission/alpha")))
    (is (false? (mr/live-mission-target? missions "futon4-d/mission/beta")))
    (is (false? (mr/live-mission-target? missions "futon4-d/mission/gamma")))
    (is (false? (mr/live-mission-target? missions "futon4-d/mission/missing")))))

(deftest mission-status-reports-open-and-hole-count-test
  (write-primary-mission! "futon0/holes/missions/M-alpha.md"
                  (str "Status: OPEN\n"
                       "# Alpha\n"
                       "- [ ] remaining task\n"))
  (let [load-missions mr/load-missions]
    (with-redefs [mr/load-missions (fn
                                     ([] (load-missions *tmpdir*))
                                     ([root] (load-missions root)))]
      (is (= {:open? true :open-hole-count 1}
             (mr/mission-status "M-alpha")))
      (is (= {:open? true :open-hole-count 1}
             (mr/mission-status "futon4-d/mission/alpha")))
      (is (= {:open? false :open-hole-count 0}
             (mr/mission-status "M-missing"))))))

(deftest mission-enumerator-proposer-emits-candidates-test
  (let [state {:missions [{:id "M-alpha" :title "Mission Alpha" :status-class :open :path "/tmp/a"}
                          {:id "M-beta" :title "Mission Beta" :status-class :partial :path "/tmp/b"}]}
        candidates (ap/propose mr/mission-enumerator-proposer state)]
    (is (= 2 (count candidates)))
    ;; live mission docs are ALREADY-OPEN missions: the enumerator proposes
    ;; advancing them, never re-opening them (pilot cycle #1, 2026-06-10)
    (is (every? #(= :advance-mission (:type %)) candidates))
    (is (= #{"M-alpha" "M-beta"} (set (map :target candidates))))
    (is (every? :mission-path candidates))
    (is (every? #(string? (:rationale %)) candidates))))

(deftest proposer-id-test
  (is (= :mission-enumerator (ap/proposer-id mr/mission-enumerator-proposer))))

(deftest integration-bootstrap-no-longer-surfaces-open-mission-gap-test
  (let [state-with-missions {:missions [{:id "M-alpha" :title "Mission Alpha" :status-class :open}]
                             :observation {}
                             :belief {}}
        proposed (ap/propose ap/bootstrap-proposer state-with-missions)
        learn-targets (->> proposed
                           (filter #(= :learn-action-class (:type %)))
                           (map :target-class)
                           set)]
    (is (not (contains? learn-targets :open-mission)))
    (is (contains? learn-targets :address-sorry))
    (is (contains? learn-targets :fire-pattern))))

(deftest sub-phase-keywords-do-not-terminally-classify-test
  ;; Mission statuses describe per-phase progress; a mid-line terminal keyword
  ;; (complete/done/deferred/draft for a SUB-phase) must NOT exclude a still-live
  ;; mission. Only the LEADING state token classifies. Regression guard for the
  ;; over-exclusion fix (claude-1 review of a3f8702): "HEAD complete; ... pending",
  ;; "INSTANTIATE (... MAP completed ...)", "PARTIAL (... deferred)", and a
  ;; "MAP ... revised-draft" lead all stay live; a leading COMPLETE is excluded.
  (write-primary-mission! "futon0/holes/missions/M-subphase-complete.md"
                  "**Status:** HEAD complete; IDENTIFY drafted; MAP pilot run; DERIVE pending\n# X\n")
  (write-primary-mission! "futon0/holes/missions/M-instantiate-active.md"
                  "**Status:** INSTANTIATE (INSTANTIATE-0 active; MAP completed; VERIFY accepted)\n# X\n")
  (write-primary-mission! "futon0/holes/missions/M-partial-deferred.md"
                  "**Status:** PARTIAL (Phase 1 shipped; Phases 2-4 deferred)\n# X\n")
  (write-primary-mission! "futon0/holes/missions/M-map-lead-draft.md"
                  "**Status:** MAP / DERIVE all complete. INSTANTIATE in progress; revised-draft landed\n# X\n")
  (write-primary-mission! "futon0/holes/missions/M-really-complete.md"
                  "**Status:** COMPLETE (2026-01-01)\n# X\n")
  (let [open-ids (set (map :id (mr/open-missions (mr/load-missions *tmpdir*))))]
    (is (contains? open-ids "M-subphase-complete"))
    (is (contains? open-ids "M-instantiate-active"))
    (is (contains? open-ids "M-partial-deferred"))
    (is (contains? open-ids "M-map-lead-draft"))
    (is (not (contains? open-ids "M-really-complete")))))

(deftest explicit-held-qualifier-overrides-live-lead-test
  ;; An attached lifecycle qualifier describes the mission as a whole.  This is
  ;; distinct from later prose about a deferred sub-phase and from an ordinary
  ;; descriptive OPEN suffix such as "awaiting Joe verbatims".
  (write-primary-mission! "futon0/holes/missions/M-open-parked.md"
                          "**Status:** OPEN — parked\n# Parked\n")
  (write-primary-mission! "futon0/holes/missions/M-active-frozen.md"
                          "**Status:** ACTIVE / frozen\n# Frozen\n")
  (write-primary-mission! "futon0/holes/missions/M-open-description.md"
                          "**Status:** OPEN — work continues\n# Live\n")
  (let [loaded (mr/load-missions *tmpdir*)
        by-id (into {} (map (juxt :id :status-class) (:missions loaded)))
        open-ids (set (map :id (mr/open-missions loaded)))]
    (is (= :inactive (get by-id "M-open-parked")))
    (is (= :inactive (get by-id "M-active-frozen")))
    (is (= :open (get by-id "M-open-description")))
    (is (not (contains? open-ids "M-open-parked")))
    (is (not (contains? open-ids "M-active-frozen")))
    (is (contains? open-ids "M-open-description"))))

(deftest finding-2-compound-superseded-status-classifies-inactive
  "Finding-2 (E-live-loop-3): SUPERSEDED-AS-MISSION must classify as :inactive.
   The old exact-match missed compound forms; prefix matching catches them."
  (write-primary-mission! "futon0/holes/missions/M-superseded-compound.md"
                  (str "**Status:** SUPERSEDED-AS-MISSION toward Campaign-bayesian\n"
                       "# Superseded Compound\n"))
  (write-primary-mission! "futon0/holes/missions/M-superseded-plain.md"
                  (str "**Status:** SUPERSEDED\n"
                       "# Superseded Plain\n"))
  (write-primary-mission! "futon0/holes/missions/M-archived-compound.md"
                  (str "**Status:** ARCHIVED-LEGACY\n"
                       "# Archived Legacy\n"))
  (let [by-id (->> (:missions (mr/load-missions *tmpdir*))
                   (map (juxt :id :status-class))
                   (into {}))]
    (is (= :inactive (get by-id "M-superseded-compound"))
        "SUPERSEDED-AS-MISSION classifies :inactive (the Finding-2 bug)")
    (is (= :inactive (get by-id "M-superseded-plain"))
        "SUPERSEDED still classifies :inactive (unchanged)")
    (is (= :inactive (get by-id "M-archived-compound"))
        "ARCHIVED-LEGACY classifies :inactive (prefix match catches compounds)")))

(deftest gate-label-requires-a-colon
  (let [bookkeeping ["  (observe, propose, execute, validate, classify, integrate, commit,"
                     "  gate-review, completed), not the lifecycle's phases. It does have what Joe"]
        explicit "**Gate:** operator-acceptance — HEAD must be recognised as faithful before"]
    (is (empty? (mr/operator-gate-lines bookkeeping)))
    (is (= [explicit] (mr/operator-gate-lines (conj bookkeeping explicit))))
    (doseq [label ["Gate:" "**Gate:**" "**Gate**:" "- Gate:" "## Gate:"]]
      (let [line (str label " awaiting Joe's decision")]
        (is (= [line] (mr/operator-gate-lines [line])))))
    (doseq [line ["Gateway: Joe must decide" "gates: decision pending"
                  "gate-review completed by Joe" "Gate record: Joe approved"
                  "Gate P6 — Joe's approval" "Gate awaiting Joe" "Gate: ordinary work"]]
      (is (empty? (mr/operator-gate-lines [line])) line))))

(deftest only-explicit-operator-gates-are-not-selectable
  (write-primary-mission! "futon7/holes/M-awaiting-joe.md"
                          (str "**Status:** OPEN — awaiting Joe verbatims\n"
                               "# Awaiting Joe\n"
                               "- [ ] Draft the result\n"))
  (write-primary-mission! "futon3/holes/M-acceptance-gate.md"
                          (str "**Status:** HEAD complete; IDENTIFY active\n"
                               "# Acceptance gate\n"
                               "**Gate:** HEAD awaits operator acceptance.\n"))
  (let [loaded (mr/load-missions *tmpdir*)
        by-id (into {} (map (juxt :id identity) (:missions loaded)))]
    (is (= :open (:status-class (get by-id "M-awaiting-joe")))
        "incidental status prose does not declare an operator gate")
    (is (false? (:operator-gated? (get by-id "M-awaiting-joe"))))
    (is (empty? (:operator-gate-lines (get by-id "M-awaiting-joe"))))
    (is (= :operator-gated (:status-class (get by-id "M-acceptance-gate"))))
    (is (= ["**Gate:** HEAD awaits operator acceptance."]
           (:operator-gate-lines (get by-id "M-acceptance-gate"))))
    (is (= ["M-awaiting-joe"] (mapv :id (mr/open-missions loaded)))
        "only the explicitly gated mission is withheld")))

(deftest finding-2-bayesian-structure-learning-filtered-from-live-missions
  "The real mission that triggered Finding-2: M-bayesian-structure-learning
   has SUPERSEDED-AS-MISSION status and must be filtered from the live set."
  (let [missions (mr/open-missions)
        ids (set (map :id missions))]
    (is (not (contains? ids "M-bayesian-structure-learning"))
        "M-bayesian-structure-learning is NOT in the live mission set")))

(deftest duplicate-scan-dedupes-worktree-copies
  "Worktrees and directory copies under the code root produce duplicate
   mission-doc hits with identical ids. The scan must dedupe by id,
   keeping the primary checkout (shortest path)."
  (write-primary-mission! "futon3c/holes/missions/M-dup-test.md"
                  (str "**Status:** OPEN\n"
                       "# Dup Test\n"))
  (write-primary-mission! "futon3c-index-check/holes/missions/M-dup-test.md"
                  (str "**Status:** OPEN\n"
                       "# Dup Test (copy)\n"))
  (write-primary-mission! ".worktrees/futon5-x/holes/missions/M-dup-test.md"
                  (str "**Status:** OPEN\n"
                       "# Dup Test (worktree)\n"))
  (let [doc (mr/load-missions *tmpdir*)
        matches (filter #(= "M-dup-test" (:id %)) (:missions doc))]
    (is (= 1 (count matches)) "duplicate ids deduped to one entry")
    (is (= "OPEN" (:status-line (first matches))))
    ;; Primary checkout (shortest path) is kept
    (is (re-find #"futon3c/holes" (:path (first matches)))
        "primary checkout (shortest path) kept over worktree/copy")))

(deftest scan-root-fence-excludes-non-primary-checkouts
  "W-candidate-drift-fence: the scan-root fence excludes non-primary checkouts
   (worktrees, directory copies, cross-repo duplicates) BEFORE dedupe, so they
   never enter the candidate pool. This is structural, not heuristic."
  (write-primary-mission! "futon3c/holes/missions/M-fence-test.md"
                  (str "**Status:** OPEN\n"
                       "# Fence Test\n"))
  (write-primary-mission! "futon3c-index-check/holes/missions/M-fence-test.md"
                  (str "**Status:** OPEN\n"
                       "# Fence Test (index-check copy)\n"))
  (write-primary-mission! "futon5-health-main/holes/missions/M-fence-test.md"
                  (str "**Status:** OPEN\n"
                       "# Fence Test (health-main worktree)\n"))
  (write-primary-mission! ".worktrees/futon5-x/holes/missions/M-fence-test.md"
                  (str "**Status:** OPEN\n"
                       "# Fence Test (git worktree)\n"))
  (let [doc (mr/load-missions *tmpdir*)
        matches (filter #(= "M-fence-test" (:id %)) (:missions doc))]
    (is (= 1 (count matches)) "only the primary checkout appears")
    (is (re-find #"futon3c/holes" (:path (first matches)))
        "the primary checkout path is kept, not a worktree or copy")))


(deftest structural-worktree-fence-precedes-path-length-dedupe
  (doseq [[case-name primary-name worktree-name]
          [["long-worktree" "primary" "primary-scoring-input-receipts"]
           ["short-worktree" "primary-checkout-with-a-deliberately-long-name" "wt"]]]
    (binding [*tmpdir* (str (io/file *tmpdir* case-name))]
      (let [primary-path (write-mission!
                          (str primary-name "/holes/missions/M-X.md")
                          "# Primary mission\nStatus: OPEN\n")
            worktree-path (write-mission!
                           (str worktree-name "/holes/missions/M-X.md")
                           "# Worktree mission\nStatus: OPEN\n")
            parsed-paths (atom [])
            parse-entry @#'mr/mission-doc->entry]
        (.mkdirs (io/file *tmpdir* primary-name ".git"))
        (spit (io/file *tmpdir* worktree-name ".git")
              "gitdir: /primary/.git/worktrees/fixture\n")
        (when (= case-name "short-worktree")
          (is (< (count worktree-path) (count primary-path))
              "the old path-length sort would select the WRONG copy"))
        (let [result (with-redefs-fn
                       {#'mr/mission-doc->entry
                        (fn [path]
                          (swap! parsed-paths conj path)
                          (parse-entry path))}
                       #(mr/load-missions-from-files *tmpdir*))
              matches (filter #(= "M-X" (:id %)) (:missions result))]
          (is (= 1 (count matches)))
          (is (= primary-path (:path (first matches))))
          (is (= [primary-path] @parsed-paths)
              "the real parser never sees the worktree; dedupe cannot hide it"))))))

(deftest structural-fence-excludes-plain-directories-but-admits-futon3b
  ;; Real-data census: plain directories add only duplicates, no unique IDs.
  ;; Their exclusion is a measured contract change, not an incidental tightening.
  (let [plain-path (write-mission! "plain/holes/missions/M-plain.md"
                                    "# Plain directory\nStatus: OPEN\n")
        primary-path (write-mission! "futon3/holes/missions/M-primary.md"
                                      "# Primary\nStatus: OPEN\n")
        ;; futon3b's missions directory holds its own missions now
        ;; (M-coordination-rewrite, 2026-12-04); duplicate ids are left to dedupe.
        futon3b-path (write-mission! "futon3b/holes/missions/M-cross-repo-only.md"
                                      "# Cross-repo mission\nStatus: OPEN\n")]
    (.mkdirs (io/file *tmpdir* "futon3" ".git"))
    (.mkdirs (io/file *tmpdir* "futon3b" ".git"))
    (is (not (.exists (io/file *tmpdir* "plain" ".git"))))
    (is (.isDirectory (io/file *tmpdir* "futon3b" ".git"))
        "futon3b is a primary checkout and is admitted like any other")
    (is (.isFile (io/file plain-path)))
    (is (= {"M-primary" primary-path "M-cross-repo-only" futon3b-path}
           (into {} (map (juxt :id :path))
                 (:missions (mr/load-missions-from-files *tmpdir*)))))
    (is (false? (#'mr/primary-checkout? (io/file *tmpdir* "plain")))
        "plain directories are not primary checkouts")))


(deftest top-level-missions-use-the-same-short-worktree-fence
  (let [primary "primary-checkout-with-a-deliberately-long-name"
        worktree "wt"
        paths (into {} (for [repo [primary worktree]
                             relative ["holes/M-X.md" "holes/missions/M-Y.md"]]
                         [[repo relative]
                          (write-mission! (str repo "/" relative)
                                          "# Mission\nStatus: OPEN\n")]))
        primary-x (get paths [primary "holes/M-X.md"])
        primary-y (get paths [primary "holes/missions/M-Y.md"])
        worktree-x (get paths [worktree "holes/M-X.md"])
        parsed (atom [])
        parse-entry @#'mr/mission-doc->entry]
    (.mkdirs (io/file *tmpdir* primary ".git"))
    (spit (io/file *tmpdir* worktree ".git") "gitdir: /primary/.git/worktrees/wt\n")
    (is (< (count worktree-x) (count primary-x)))
    (doseq [[path stem] [[primary-x "M-X"] [primary-y "M-Y"]]]
      (is (= stem (#'mr/mission-id-from-path path))))
    (is (nil? (#'mr/mission-id-from-path (str *tmpdir* "/repo/notes/M-X.md"))))
    (let [missions (:missions
                    (with-redefs-fn {#'mr/mission-doc->entry
                                    (fn [path] (swap! parsed conj path) (parse-entry path))}
                      #(mr/load-missions-from-files *tmpdir*)))]
      (is (= {"M-X" primary-x "M-Y" primary-y}
             (into {} (map (juxt :id :path)) missions)))
      (is (= 1 (count (filter #(= "M-X" (:id %)) missions))))
      (is (= 2 (count @parsed)))
      (is (= #{primary-x primary-y} (set @parsed))
          "neither worktree layout reaches the real parser"))))
