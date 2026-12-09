(ns futon2.aif.want-cut-test
  "PC-R2' (b1), the cut: a click selects only through the outer selection and
  want-execution/after-selection. With no outer selection the click is
  refused, typed, and the judge's choice is never used (it runs for its
  readings only); a direct task is refused
  before its pin is validated.

  The worktree guard (refuse-on-runner-source-drift!) is redefined away here
  so the real run-opportunity! runs from a worktree; it checks the serving
  JVM's loaded source against the canonical checkout, which is not what
  these tests are about."
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [clojure.java.io :as io]
            [clojure.java.shell :as sh]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.affective-level :as affective-level]
            [futon2.aif.full-loop-runtime]
            [futon2.aif.full-loop-runner :as runner]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [futon2.aif.outer-refusal-history :as refusal-history]
            [futon2.aif.outer-refusal-index :as index]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.meta-terminal-injury :as terminal-injury]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.want-reading-policies :as reading-policies]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.test-support.runner-fixture :as fixture]))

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

(defn- refusal [f]
  (try (f) nil
       (catch clojure.lang.ExceptionInfo e (ex-data e))))

(defn- click-without-outer-selection [run-id dispatched]
  (let [opts (merge (fixture/isolated-runner-opts)
                    {:run-id run-id
                     :dispatch-fn (fn [& _] (swap! dispatched inc)
                                    (throw (ex-info "no dispatch" {})))})]
    (deref (future (try (runner/run-opportunity! opts)
                        (catch Throwable t {:thrown (or (ex-data t) (str t))})))
           120000 ::timeout)))

(defn- run-record [result]
  (edn/read-string {:default tagged-literal} (slurp (:run-record result))))

(defn- classification
  "meta-terminal-injury/classify on the click's durable run record, the
   reading the terminal injury ingest makes. The fixture opts carry no
   click id (with one, the ingest would write the fixture's injury store,
   which the suite guard forbids), so the record is given one here; the
   classifier refuses a record without it."
  [result]
  (terminal-injury/classify
   (assoc (run-record result) :click/id "wm-click-want-cut")
   {:path (:run-record result) :sha256 (apply str (repeat 64 "0"))}))

(deftest no-outer-selection-abstains-even-when-the-judge-chooses
  ;; the readings swap: the judge runs once per click for its readings. The
  ;; fixture's judge returns a decision that selects an action; with no outer
  ;; selection the click still abstains, and the judge's choice is recorded
  ;; only as discarded
  (let [dispatched (atom 0)
        result (click-without-outer-selection "want-cut-no-outer" dispatched)
        failure (get-in result [:morning-brief-ref :failure])
        readings (:aif-readings (run-record result))]
    (is (not= ::timeout result))
    (is (nil? (ns-resolve 'futon2.aif.full-loop-runner 'strategic-selection!))
        "the judge fallback is gone from the click path")
    (is (some? (get-in (fixture/isolated-runner-opts) [:judge-fn]))
        "the fixture's judge is present and chooses")
    (is (= {:status :computed :read-by-selection false
            :judge-choice-status :discarded :reason :outer-selection-is-the-route}
           {:status (:status readings) :read-by-selection (:read-by-selection readings)
            :judge-choice-status (get-in readings [:judge-choice :status])
            :reason (get-in readings [:judge-choice :reason])})
        (pr-str readings))
    (is (zero? @dispatched) "the judge's choice dispatched nothing")
    (is (= :abstained (:outcome result)) (pr-str failure))
    (is (= {:kind :abstained :stage :selection} (select-keys failure [:kind :stage])))
    (is (= :want-execution/no-outer-selection
           (get-in (run-record result) [:failure :detail :want-refusal :kind]))
        "the typed refusal is kept on the run record")
    (is (str/includes? (get-in (run-record result)
                               [:failure :detail :want-refusal :operator-action])
                       "full-loop-runtime/run-opportunity!"))
    (is (= {:reason :want-execution/no-outer-selection :source :want :missing []}
           (select-keys (refusal-history/abstention-entry (run-record result))
                        [:reason :source :missing]))
        "the abstention reaches the outer refusal index with its kind, not :not-retained")
    (let [c (classification result)]
      (is (= :non-injury (:classification c)) (pr-str c))
      (is (= :ordinary-selection-abstention (:non-injury-reason c))
          "an operating condition opens no injury and no repair"))))

(deftest every-operating-condition-reaches-the-compact-index
  ;; claude-27, review of 708a2bbc1: the removed
  ;; every-abstention-source-reaches-the-compact-index covered judge, gate,
  ;; selection and reading abstentions; the want path is a new source. Each
  ;; of the five kinds is closed here through the real run-opportunity! and
  ;; terminal-record writer, then projected by the index-entry the outer
  ;; refusal index appends (outer-refusal-index/terminal-entry). The click
  ;; has no outer selection, so the runner raises :no-outer-selection; the
  ;; redef swaps in each kind at that one call, leaving the close untouched.
  (let [raise @#'runner/want-refusal!]
    (doseq [k (sort runner/want-operating-conditions)]
      (with-redefs [runner/want-refusal! (fn [_ data] (raise k data))]
        (let [result (click-without-outer-selection
                      (str "want-cut-index-" (name k)) (atom 0))
              path (:run-record result)
              row (refusal-history/index-entry
                   (run-record result) path (index/sha256-file path))]
          (is (= :abstained (:outcome result)) (str k))
          (is (= {:reason (keyword "want-execution" (name k)) :missing [] :source :want}
                 (select-keys (:abstention row) [:reason :missing :source]))
              (str k " reaches the index with its kind"))
          (is (= :non-injury (:classification (classification result))) (str k)))))))

(defn- repo-with-uncommitted-mission!
  "A code root holding repo futon-x whose HEAD has holes/missions/M-test.md
   and whose working tree has an uncommitted edit to it (as in
   want_mission_inputs_test). Returns the code root, the path and the sha of
   the edited text, which is what the registry would have hashed."
  []
  (let [root (.toFile (java.nio.file.Files/createTempDirectory
                       "want-cut-mission" (make-array java.nio.file.attribute.FileAttribute 0)))
        repo (io/file root "futon-x")
        f (io/file repo "holes/missions/M-test.md")
        edited "# M-test\n\n- [ ] the want\n- [ ] an uncommitted row\n"]
    (io/make-parents f)
    (spit f "# M-test\n\n- [ ] the want\n")
    (doseq [args [["init" "-q"] ["add" "."]
                  ["-c" "user.name=t" "-c" "user.email=t@t" "commit" "-q" "-m" "m"]]]
      (apply sh/sh "git" "-C" (str repo) args))
    (spit f edited)
    {:root (str root) :path (str f) :sha256 (identity/sha256 edited)}))

(deftest an-uncommitted-mission-reaches-the-index-under-its-target
  ;; claude-27, reviews of 2bb3e0f9e and 697e61ec4: :no-outer-selection has
  ;; no target, so the five-kind test never shows the target the outer
  ;; selection reads. Here the refusal is raised for real: at the runner's
  ;; one want-refusal! call the click runs the real want-mission-inputs on a
  ;; repository whose mission file has an uncommitted edit, and that
  ;; function raises :mission-file-uncommitted with its own data.
  (let [{:keys [root path sha256]} (repo-with-uncommitted-mission!)
        raise @#'runner/want-refusal!
        selection {:id "outer-selection/x"
                   :selection {:selected {:target "M-test"}}
                   :selected-source {:path path :sha256 sha256}}]
    (with-redefs [runner/want-refusal!
                  (fn [k data]
                    (if (= k :no-outer-selection)
                      (runner/want-mission-inputs
                       {:code-root root :library-commit-fn (constantly "c")}
                       selection)
                      (raise k data)))]
      (let [result (click-without-outer-selection "want-cut-index-target" (atom 0))
            record (run-record result)
            path* (:run-record result)
            row (refusal-history/index-entry record path* (index/sha256-file path*))]
        (is (= :abstained (:outcome result)))
        (is (= path (get-in record [:failure :detail :want-refusal :path]))
            "the refusal on the record is the one want-mission-inputs raised")
        (is (= {:target "M-test"
                :reason :want-execution/mission-file-uncommitted
                :missing [] :source :want}
               (:abstention row))
            "the row the outer selection reads names the refused mission")))))

(deftest a-dirty-library-keeps-its-paths-on-the-record
  ;; item 24: the run record's failure-detail kept only a nested map's
  ;; scalars, so a dirty library's :uncommitted paths (the list the operator
  ;; commits or reverts) reached the close data but not the durable record.
  ;; The refusal is raised for real by library-commit on a repository with an
  ;; untracked file, at the runner's one want-refusal! call.
  (let [{:keys [root]} (repo-with-uncommitted-mission!)
        lib (str root "/futon-x")
        _ (spit (io/file lib "pattern.flexiarg") "x")
        raise @#'runner/want-refusal!]
    (with-redefs [runner/want-refusal!
                  (fn [k data]
                    (if (= k :no-outer-selection)
                      (#'runner/library-commit lib)
                      (raise k data)))]
      (let [result (click-without-outer-selection "want-cut-dirty-library" (atom 0))
            refusal (get-in (run-record result) [:failure :detail :want-refusal])]
        (is (= :abstained (:outcome result)))
        (is (= :want-execution/library-tree-dirty (:kind refusal)) (pr-str refusal))
        (is (= [" M holes/missions/M-test.md" "?? pattern.flexiarg"]
               (:uncommitted refusal))
            "the paths the operator commits or reverts are on the record")
        (is (= 2 (:uncommitted-count refusal)))))))

(deftest a-want-refusal-outside-the-operating-conditions-stays-an-injury
  ;; the bad case: the same click with the condition taken out of the set
  ;; closes on its typed kind, and the classifier opens an injury
  (with-redefs [runner/want-operating-conditions #{}]
    (let [result (click-without-outer-selection "want-cut-injury" (atom 0))]
      (is (= :want-execution/no-outer-selection
             (get-in result [:morning-brief-ref :failure :kind])))
      (is (= :incomplete (:outcome result)))
      (is (= :injury (:classification (classification result)))))))

(deftest operating-conditions-abstain-and-other-want-refusals-stay-typed
  ;; changed assertion (item 7 step 2b-ii): :trial-store-unavailable added
  ;; changed assertion (item 18): :want-tie-at-minimum added
  (is (= #{:library-tree-dirty :mission-file-uncommitted
           :mission-text-changed-since-selection
           :no-outer-selection :direct-task-has-no-outer-selection
           :duplicate-want-row-text
           :trial-store-unavailable
           :want-tie-at-minimum}
         runner/want-operating-conditions))
  (let [d (refusal #(runner/want-search-config {}))]
    (is (= :want-execution/library-root-missing (:failure-kind d)))
    (is (not (contains? d :outcome)) "a missing root is a defect, not an abstention")))

;; item 18: the tie stop takes run-want-selection's route for a returned
;; refusal and closes :abstained with its map; the iteration above classes
;; every kind in the set as a non-injury
(deftest a-tie-at-the-minimum-abstains-carrying-its-map
  (let [stop {:kind :want-tie-at-minimum
                 :tied-cascade-ids ["M#a" "M#b"] :G 0.95 :unrefused 2
                 :test-history-source {:status :absent :reason :no-test-record-source}}
        d (refusal #(#'runner/want-refusal! (:kind stop)
                                             (assoc (dissoc stop :kind) :refusal stop)))]
    (is (= :abstained (:outcome d)))
    (is (not (contains? d :failure-kind)))
    (is (= {:kind :want-execution/want-tie-at-minimum
            :tied-cascade-ids ["M#a" "M#b"] :G 0.95 :unrefused 2
            :test-history-source {:status :absent :reason :no-test-record-source}
            :refusal stop}
           (:want-refusal d)))))

(deftest a-direct-task-is-refused-before-pin-validation
  ;; No pin at all: if pin validation ran first, the refusal would be the
  ;; pin's. The runner's input builders must not be reached either.
  (let [reached (atom [])
        d (with-redefs [runner/want-mission-inputs (fn [& _] (swap! reached conj :mission) {})]
            (refusal #(runner/run-want-selection
                       {}
                       {:task "M-direct" :status :not-exercised :reason :direct-task-entry
                        :entry {:kind :api}})))]
    (is (= :abstained (:outcome d)))
    (is (= :want-execution/direct-task-has-no-outer-selection (get-in d [:want-refusal :kind])))
    (is (= "M-direct" (get-in d [:want-refusal :task])))
    (is (str/includes? (get-in d [:want-refusal :operator-action]) "without :task"))
    (is (empty? @reached))))

;; ---------------------------------------------------------------------------
;; The beta record names its menu; F is never claimed computed

(def scored-policies
  ;; the shape want-reading-policies/policies returns: no :E and no :F
  [{:cascade-id "M#1" :score {:G -0.4}} {:cascade-id "M#2" :score {:G -0.1}}])

(deftest beta-without-e-or-f-is-a-typed-absence-naming-its-menu
  (let [out (runner/want-selection-precision {} scored-policies)
        beta (:beta out)]
    (is (= :absent (:status beta)))
    ;; R14 part A: no row supplies a habit, so the uniform habit is used and
    ;; only F is missing
    (is (= :missing-f (:reason beta)))
    (is (= [:missing-f] (:missing beta)))
    (is (= runner/want-uniform-habit (:habit beta)))
    (is (= ["M#1" "M#2"] (get-in beta [:menu :policy-ids])))
    (is (re-matches #"[0-9a-f]{64}" (get-in beta [:menu :menu-sha256])))
    (is (= {:not-supplied 2} (:f-statuses beta)) "an absent F is not :computed")
    (is (= runner/want-selection-tie-rule (:selection-order out)))
    (is (not= (get-in beta [:menu :menu-sha256])
              (get-in (runner/want-selection-precision {} (reverse scored-policies))
                      [:beta :menu :menu-sha256]))
        "the menu digest is of the menu in its order")))

(deftest an-f-the-row-does-not-state-as-computed-is-not-used
  (let [rows (mapv #(assoc-in % [:score :E] 0.5) scored-policies)
        unstated (runner/want-selection-precision {} (mapv #(assoc-in % [:score :F] 0.0) rows))]
    (is (= [:missing-f] (get-in unstated [:beta :missing])))
    (is (= {:unstated 2} (get-in unstated [:beta :f-statuses])))))

(defn- with-f [status f]
  (mapv #(cond-> (-> % (assoc-in [:score :E] 0.5) (assoc-in [:score :f-status] status))
           (some? f) (assoc-in [:score :F] f))
        scored-policies))

(deftest f-must-be-what-selection-posterior-admits-for-its-status
  (doseq [[label status f] [["computed, no F" :computed nil]
                            ["computed, NaN" :computed ##NaN]
                            ["computed, infinite" :computed ##Inf]
                            ["computed, not a number" :computed "0.0"]
                            ["zero-support with a value" :zero-support 0.0]
                            ["not-applicable with a value" :not-applicable 0.0]
                            ["a status selection-posterior refuses" :not-supplied nil]]]
    (is (= [:missing-f] (get-in (runner/want-selection-precision {} (with-f status f))
                                [:beta :missing]))
        label))
  (let [opts {:r20/makeup {:precision-iterations 1 :makeup/sha256 "fixture-makeup"}}]
    (doseq [[status f] [[:computed 0.0] [:not-applicable nil]]]
      (is (= :r20-computed (get-in (runner/want-selection-precision opts (with-f status f))
                                   [:beta :status]))
          (str status " is admitted")))))

(deftest the-tie-rule-on-the-record-is-the-order-policies-uses
  ;; sort-policies is the ordering want-reading-policies/policies returns its
  ;; menu in. The comparator here is built from the constant alone: a change
  ;; to sort-key that the constant does not state fails this test.
  (let [{:keys [order refusals]} runner/want-selection-tie-rule
        stated-key (fn [p]
                     (into [(if (contains? (:score p) :refusal) 1 0)]
                           (map (fn [[field dir]]
                                  (assert (= :ascending dir))
                                  (if (= :G field) (get-in p [:score :G] 0) (get p field)))
                                order)))
        menu [{:cascade-id "M#3" :score {:G -0.2}}
              {:cascade-id "M#0" :score {:refusal :no-occurrence}}
              {:cascade-id "M#2" :score {:G -0.2}}
              {:cascade-id "M#1" :score {:G -0.5}}]
        real (#'reading-policies/sort-policies menu)]
    (is (= :last refusals))
    (is (= ["M#1" "M#2" "M#3" "M#0"] (mapv :cascade-id real))
        "lowest G first; equal G by smaller cascade id; the refusal last")
    (is (= (mapv :cascade-id (sort-by stated-key menu)) (mapv :cascade-id real)))))

(deftest beta-with-every-term-computed-names-the-same-menu
  (let [rows (mapv #(-> % (assoc-in [:score :E] 0.5) (assoc-in [:score :F] 0.0)
                        (assoc-in [:score :f-status] :computed))
                   scored-policies)
        out (runner/want-selection-precision
             {:r20/makeup {:precision-iterations 1 :makeup/sha256 "fixture-makeup"}}
             rows)]
    (is (= :r20-computed (get-in out [:beta :status])) (pr-str (:beta out)))
    (is (number? (get-in out [:beta :value])))
    (is (= ["M#1" "M#2"] (get-in out [:beta :menu :policy-ids])))
    (is (= (get-in out [:beta :menu]) (get-in out [:reading-precision-carry :menu])))))

;; ---------------------------------------------------------------------------
;; R14 part A: the want menu states its uniform habit

(def ^:private cold {:status :absent :reason :no-earlier-started-run})
(def ^:private serving-makeup {:precision-iterations 16 :makeup/sha256 "fixture-makeup"})
(defn- precision [rows]
  (runner/want-selection-precision {:q6/predecessor cold :r20/makeup serving-makeup} rows))
(defn- with-status [rows status] (mapv #(assoc % :f-status status) rows))

(deftest no-habit-no-f-status-is-absent-for-f-only
  (let [beta (:beta (precision scored-policies))]
    (is (= :absent (:status beta)))
    (is (= :missing-f (:reason beta)))
    (is (= [:missing-f] (:missing beta)))
    (is (= {:not-supplied 2} (:f-statuses beta)))
    (is (= {:source :uniform :reason :want-model-has-no-habit-term
            :lean "DarkTower.WarMachine.PrecisionFromObservation.uniform_habit_prior"}
           (:habit beta)))))

(deftest uniform-habit-with-certified-zero-history-computes-the-carried-prior
  ;; the cold case part B will produce; the F status is stubbed on the
  ;; policies here, as choice_facts_readers_test's two-policy click does
  (let [out (precision (with-status scored-policies :not-applicable))
        beta (:beta out)
        prior (:beta-prior (affective-level/carried-valence-prior cold))]
    (println "R14 A test 2: prior" prior "beta" (pr-str (select-keys beta [:value :status :habit])))
    (is (= :r20-computed (:status beta)) (pr-str beta))
    (is (= prior (:value beta)) "a uniform habit and no F term leave beta at the prior")
    (is (= 1.25 prior))
    (is (= 16 (get-in out [:reading-precision-carry :iterations])))
    (is (= :uniform (get-in beta [:habit :source])))))

(deftest bad-case-a-menu-where-only-some-rows-supply-a-habit-is-missing-e
  (let [rows (with-status [(assoc (first scored-policies) :habit 0.5) (second scored-policies)]
               :not-applicable)
        beta (:beta (precision rows))]
    (is (= :absent (:status beta)))
    (is (= :missing-e (:reason beta)))
    (is (= [:missing-e] (:missing beta)))
    (is (= {:source :partly-supplied :rows-without-habit ["M#2"]} (:habit beta)))))

(deftest a-habit-every-row-supplies-is-used-as-supplied
  (let [computed (fn [rows] (-> rows
                                (assoc-in [0 :f] 0.7) (assoc-in [0 :f-status] :computed)
                                (assoc-in [1 :f-status] :not-applicable)))
        supplied (precision (computed [(assoc (first scored-policies) :habit 0.2)
                                       (assoc-in (second scored-policies) [:score :E] 0.8)]))
        uniform (precision (computed (vec scored-policies)))
        b-supplied (get-in supplied [:beta :value])
        b-uniform (get-in uniform [:beta :value])]
    (println "R14 A test 4: supplied" b-supplied "uniform" b-uniform)
    (is (= :r20-computed (get-in supplied [:beta :status])) (pr-str (:beta supplied)))
    (is (= {:source :supplied} (get-in supplied [:beta :habit])))
    (is (= :r20-computed (get-in uniform [:beta :status])))
    (is (= :uniform (get-in uniform [:beta :habit :source])))
    (is (not= b-supplied b-uniform) "the supplied habits are read")))

(deftest bad-case-an-f-with-no-status-stays-unstated-under-the-uniform-habit
  (let [beta (:beta (precision (mapv #(assoc-in % [:score :F] 0.0) scored-policies)))]
    (is (= :absent (:status beta)))
    (is (= [:missing-f] (:missing beta)))
    (is (= {:unstated 2} (:f-statuses beta)))
    (is (= :uniform (get-in beta [:habit :source])))))
