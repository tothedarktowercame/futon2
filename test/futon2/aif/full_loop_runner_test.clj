(ns futon2.aif.full-loop-runner-test
  (:require [futon2.aif.parameter-novelty-test :as novelty-fixture]
            [futon2.aif.load-identity :as load-identity]
            [futon2.aif.attempt-learning-test :as attempt-fixture]
            [babashka.http-client :as http]
            [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.full-loop-cli :as cli]
            [futon2.aif.c-fold-config :as digest]
            [futon2.aif.delivery-qa :as delivery-qa]
            [futon2.aif.effective-run-history :as effective-run-history]
            [futon2.aif.token-outcome-test :as token-fixture]
            [futon2.aif.kernel-example-test :as kernel-fixture]
            [futon2.aif.token-outcome :as token-outcome]
            [futon2.aif.focus-receipt :as focus-receipt]
            [futon2.aif.run-ending-classification :as run-ending]
            [futon2.aif.limb-evidence :as limb-evidence]
            [futon2.aif.d-predecessor-task-authority :as d-task]
            [futon2.aif.morning-brief :as brief]
            [futon2.aif.mission-registry :as missions]
            [futon2.aif.mission-hole-wants :as mission-hole-wants]
            [futon2.aif.row-id :as row-id]
            [futon2.aif.selected-want-outcome :as selected-want-outcome]
            [futon2.aif.wm.run-output :as run-output]
            [futon2.aif.observation-checks :as observation-checks]
            [futon2.aif.full-loop-cohort :as cohort]
            [futon2.aif.cascade-sources :as cascade-sources]
            [futon2.aif.accepted-increment :as accepted-increment]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.selected-mission-contract :as mission-contract]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.ticket-readiness :as ticket-readiness]
            [futon2.aif.substrate]
            [futon2.aif.policy :as policy]
            [futon2.aif.policy-precision-carry :as precision-carry]
            [futon2.aif.wm.loop-node-exercise :as loop-node-exercise]
            [futon2.aif.pattern-registry :as patterns]
            [futon2.aif.repair-obligation :as repair]
            [futon2.aif.reviewer-falsifier :as reviewer-falsifier]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.want-recruitment-reading :as recruitment]
            [futon2.aif.trace :as trace]
            [futon2.test-support.runner-fixture :as runner-fixture]
            [futon2.test-support.want-selection :as want-selection]
            [futon2.report.cascade-lane :as cascade]
            [futon2.report.war-machine :as wm])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]
           [java.time Instant]))

(def with-hermetic-traces runner-fixture/with-hermetic-traces)

(use-fixtures :once hermetic/with-hermetic-stores with-hermetic-traces)

(deftest reviewed-mission-pin-advances-only-to-reviewed-bytes
  (let [root (.toFile (Files/createTempDirectory "reviewed-mission-pin"
                                                 (make-array FileAttribute 0)))
        repo (.getAbsolutePath root)
        mission-file (io/file root "holes/M-reviewed.md")
        command (fn [& args] (apply shell/sh args))]
    (.mkdirs (.getParentFile mission-file))
    (spit mission-file "# Reviewed\n\nStatus: OPEN\n")
    (is (zero? (:exit (command "git" "-C" repo "init" "-q"))))
    (is (zero? (:exit (command "git" "-C" repo "add" "."))))
    (is (zero? (:exit (command "git" "-C" repo "-c" "user.name=Test"
                                "-c" "user.email=test@example.invalid"
                                "commit" "-q" "-m" "initial"))))
    (let [selected (#'missions/mission-doc->entry (.getAbsolutePath mission-file))]
      (spit mission-file "# Reviewed\n\nStatus: OPEN\n\n## Acceptance\n- [ ] reviewed increment\n")
      (is (zero? (:exit (command "git" "-C" repo "add" "."))))
      (is (zero? (:exit (command "git" "-C" repo "-c" "user.name=Test"
                                  "-c" "user.email=test@example.invalid"
                                  "commit" "-q" "-m" "reviewed"))))
      (let [commit (str/trim (:out (command "git" "-C" repo "rev-parse" "HEAD")))
            advanced (#'runner/reviewed-mission-entry selected repo commit)]
        (is (= :consistent
               (:status (missions/mission-standing-observation
                         (assoc advanced :kind :mission)))))
        (spit mission-file (str (slurp mission-file) "ambient mutation\n"))
        (let [refused (#'runner/reviewed-mission-entry selected repo commit)]
          (is (= :mission-standing-source-mismatch
                 (:reason (missions/mission-standing-observation
                           (assoc refused :kind :mission))))))))))

(deftest grounded-change-requires-the-enacted-closure-claim-test
  (let [action {:target "M-example"
                :precedence [{:id :p :produces #{["M-example" :hole/x]}}]}
        data {:commit "abcdef0" :artifact-binding {:commit "abcdef0"}}
        sources {:locators {"M-example" {:hole/x {:class :C4}}}}]
    (with-redefs [cascade-sources/load-declared (constantly sources)
                  cascade-sources/acceptance-of (fn [_] {:token :hole/x :locator {:class :C4}})
                  accepted-increment/accepted-increment (constantly {:accepted? false :failed :b})]
      (is (= :grounded-progress
             (runner/classify-grounded-outcome :grounded-change action data))))
    (with-redefs [cascade-sources/load-declared (constantly sources)
                  cascade-sources/acceptance-of (fn [_] {:token :hole/x :locator {:class :C4}})
                  accepted-increment/accepted-increment (constantly {:accepted? true})]
      (is (= :grounded-change
             (runner/classify-grounded-outcome :grounded-change action data))))))

(defn- without-live-wm-status
  [f]
  (binding [runner/*runtime-defaults* (runtime/production-defaults {})
            runner/*wm-status-reporting?* false
            runner/*r16-park-fn*
            (fn [_ finding]
              {:ok true :id (str "test-park/" (:repair/id finding))
               :status :parked})]
    (f)))

(defn- with-field-desk-stub
  [f]
  (with-redefs [delivery-qa/emit!
                (fn [_ item]
                  {:morning-brief/addendum-id
                   (str "qa-" (:attempt-id item))})]
    (f)))

(defn- with-fresh-run-records
  [f]
  ;; 12fe754c6 rejects unchanged inputs after a terminal refusal. Keep that
  ;; history within one deftest so unrelated tests cannot refuse each other.
  (with-redefs [runner/default-run-record-dir
                (#'hermetic/temp-root "wm-runner-record-test-")]
    (f)))

(use-fixtures :each with-fresh-run-records with-field-desk-stub without-live-wm-status)

(deftest entity-state-at-close-retains-the-in-force-row
  (let [row {:strengthened 0.4 :addressed 0.1 :falsified 0.1
             :reopened 0.1 :spawned 0.1 :refined 0.1 :foreclosed 0.1}
        record (runner/entity-state-at-close
                "entity-1" {"entity-1" row} {:run/id "run-1"} "at-1")]
    (is (= :wm/entity-state-at-close-v1 (:schema record)))
    (is (= row (:belief-row record)))
    (is (= :strengthened (:derived-status record)))
    (is (= {:run/id "run-1"} (:belief-source record)))))

(deftest entity-state-at-close-refuses-ties-and-missing-entities
  (let [tie-row {:strengthened 0.2 :addressed 0.2 :falsified 0.12
                 :reopened 0.12 :spawned 0.12 :refined 0.12
                 :foreclosed 0.12}
        tied (runner/entity-state-at-close
              :entity/tied {:entity/tied tie-row} {:run/id "run-tie"} "at-2")
        absent (runner/entity-state-at-close nil {} {} "at-3")]
    (is (= tie-row (:belief-row tied)))
    (is (= :ambiguous-tie (:derived-status tied)))
    (is (= :refused (:status tied)))
    (is (= {:status :absent :reason :no-selected-entity}
           (select-keys absent [:status :reason])))))

(deftest outcome-entity-at-close-types-every-selection-state
  (is (= {:status :present :entity/id "entity-1" :source :selection-target}
         (runner/outcome-entity-at-close
          {:selection-reached? true :selection-made? true :entity-id "entity-1"}
          {:entity/id "entity-1"})))
  (is (= {:status :absent :reason :failed-before-selection}
         (runner/outcome-entity-at-close {} {:status :absent})))
  (is (= {:status :absent :reason :no-selection-made}
         (runner/outcome-entity-at-close
          {:selection-reached? true :selection-made? false} {:status :absent})))
  (is (= {:status :absent :reason :selection-had-no-target}
         (runner/outcome-entity-at-close
          {:selection-reached? true :selection-made? true} {:status :absent}))))

(deftest outcome-entity-at-close-refuses-an-identity-mismatch
  (let [failure (try
                  (runner/outcome-entity-at-close
                   {:selection-reached? true :selection-made? true
                    :entity-id "selection-entity"}
                   {:entity/id "belief-entity"})
                  nil
                  (catch clojure.lang.ExceptionInfo e (ex-data e)))]
    (is (= :entity-identity-mismatch (:refusal failure)))
    (is (= "selection-entity" (get-in failure [:outcome-entity :entity/id])))
    (is (= "belief-entity"
           (get-in failure [:entity-state-at-close :entity/id])))))

(deftest run-opportunity-surfaces-stable-run-identity
  (let [record-dir (.getPath
                    (.toFile
                     (Files/createTempDirectory
                      "wm-run-record-test-" (make-array FileAttribute 0))))
        injury-root (.getPath
                     (.toFile
                      (Files/createTempDirectory
                       "wm-run-record-injury-test-" (make-array FileAttribute 0))))
        ledger-path (str (io/file injury-root "ledger.edn"))]
    (with-redefs-fn
      {#'runner/run-opportunity-core!
       (fn [_] {:attempt-id "attempt-run-port" :outcome :grounded-change
                :trace-path "/tmp/observed-trace"
                :wm/route [{:node :R20 :via "scan" :at "2026-08-31T00:00:00Z"}
                           {:node :R12 :via "observe" :at "2026-08-31T00:00:01Z"}]})}
      (fn []
       (let [isolated {:run-id "run-assigned"
                       :click-id "click-assigned"
                       :run-record-dir record-dir
                       ;; Explicit sinks: never fall through to the production
                       ;; meta-injury root or sealed ledger path (2026-10-22
                       ;; contamination, ledger ordinals 37+).
                       :meta-injury-root injury-root
                       :meta-injury-ledger-path ledger-path}
             assigned (runner/run-opportunity! isolated)
             generated (runner/run-opportunity! (dissoc isolated :run-id :click-id))
             generated-again (runner/run-opportunity! (dissoc isolated :run-id :click-id))
             record (edn/read-string (slurp (:run-record assigned)))]
        (is (= "run-assigned" (:run/id assigned)))
        (is (string? (:run/id generated)))
        (is (not (str/blank? (:run/id generated))))
        (is (not= (:run/id generated) (:run/id generated-again))
            "identical production-shaped invocations receive distinct occurrence ids")
        (is (= :present (:run-record-status assigned)))
        (is (not (contains? record :terminal))
            "existing routed record shape stays unchanged")
        (is (= "run-assigned" (:run/id record)))
        (is (= "click-assigned" (:click/id record)))
        (is (= :wm/critical-task-counts-v1
               (get-in record [:registered-run/critical-parameters :schema])))
        (is (= :terminal-fallback
               (get-in record [:registered-run/critical-parameters :basis])))
        (is (every? integer?
                    (vals (get-in record
                                  [:registered-run/critical-parameters
                                   :available-to-choose]))))
        (is (= [{:fromNode "R20" :toNode "R12"
                 :via "observe" :at_ "2026-08-31T00:00:01Z"}]
               (:route record))))))))

(deftest run4-operator-selected-packet-gets-run-record-route
  ;; 2026-09-12: operator-selected RUN4 production packets emit no
  ;; selection-judgment :wm/route, so persist-run-record! wrote nothing and
  ;; the terminal projection refused :missing-run-record AFTER a grounded
  ;; close (u88-zai-successor click wm-click-c398aea7, commit 5d595dc9).
  ;; The packet boundary is the honest route for such clicks.
  (let [pin {:path "holes/labs/wm-contract/runs/x/task-pin.edn"
             :sha256 (apply str (repeat 64 "a"))
             :series-id "run4-x-v1" :trial-id "M-u88-contextual-preferences"}
        hops (#'runner/packet-run-route
              ;; selection judgment with no :wm/route, ground carrying the pin
              {} {:run4/task-pin pin} :grounded-change nil)
        routed (#'runner/packet-run-route
                {} {:run4/task-pin pin} :grounded-change
                "/tmp/observed-trace")]
    (is (= [:RUN4_PACKET :FULL_LOOP_CLOSE] (mapv :node hops)))
    (is (= [:operator-selected-packet :grounded-change] (mapv :via hops)))
    (is (= :TRACE (:node (last routed)))
        "the trace hop still appends when a trace was written")
    (is (empty? (#'runner/packet-run-route
                 {} {} :grounded-change nil))
        "no pin and no seam route stays empty: nothing is invented for
         non-packet clicks")))

(deftest abstained-sorry-retains-frontier-and-loop-receipt-with-or-without-q2
  ;; L1 stopped at :incomplete-policy-menu-coverage. Its click-specific
  ;; counts were lost, so these are deliberately synthetic frontier values.
  (let [record-dir (.getPath
                    (.toFile
                     (Files/createTempDirectory
                      "wm-abstained-frontier-record-test-"
                      (make-array FileAttribute 0))))
        frontier {:eligible-count 7
                  :assessed-count 2
                  :reading-absent-ids ["M-synthetic-absent-a"
                                        "M-synthetic-absent-b"]}
        exercise {:schema :wm/loop-node-exercise-v1
                  :status :incomplete
                  :counts {:present 0 :bypassed 0 :refused 4}
                  :by-node {:R6 {:status :refused
                                 :reason :candidate-space-not-retained}}}
        retain (fn [run-id q2?]
                 (let [certificate (cond-> {:reading-frontier frontier
                                             :loop-node-exercise exercise}
                                     q2? (assoc :q2-construction
                                                {:status :absent
                                                 :reason :synthetic-q2-construction}) )
                       result {:attempt-id (str "attempt-" run-id)
                               :outcome :incomplete
                               :wm/route [{:node :SELECTION :via :abstained
                                           :at "2026-10-19T00:00:00Z"}]
                               :data {:failure-kind :abstained
                                      :failure-stage :selection
                                      :error "synthetic L1 abstention"}
                               :checkpoints
                               {:selection
                                {:sorry
                                 {:decision {:status :abstained
                                             :refusals [{:kind :incomplete-policy-menu-coverage
                                                         :target "M-synthetic-frontier"
                                                         :missing [:current-reading]}]
                                             :selection-certificate certificate}}}}}]
                   ;; Exercise the owned written-record projection directly.
                   ;; run-opportunity! rejects a worktree before persistence:
                   ;; its serving-JVM identity guard compares this source to
                   ;; the canonical checkout.
                   (let [written (runner/persist-run-record!
                                  {:run-record-dir record-dir
                                   :click-id (str "click-" run-id)}
                                  run-id "2026-10-19T00:00:00Z" result)]
                     (edn/read-string (slurp (:run-record written))))))]
    (doseq [[run-id q2?] [["abstained-with-q2" true]
                          ["abstained-without-q2" false]]]
      (let [record (retain run-id q2?)
            certificate (get-in record [:decision :selection-certificate])]
        (is (= frontier (:reading-frontier certificate)))
        (is (= exercise (:loop-node-exercise certificate)))
        (is (= q2? (contains? certificate :q2-construction)))
        (is (nil? (get-in record [:decision :action]))
            "retaining measurements never turns an abstention into a selection")))))

(deftest selection-publication-reconciles-onto-the-carried-sorry-decision
  ;; The decision is copied verbatim from the daily trace for
  ;; 2026-10-20-881a8839-d725-493e-95cf-eb06dd71b92c, whose terminal record
  ;; previously grew a receipt-only :judgment stub and shadowed this action.
  ;; The fixture is the F40a projection (f5c7b6d96): :status, :action and
  ;; :selection-certificate of that decision, values verbatim; the pin below
  ;; is the sha256 of the projected map's pr-str (the whole map's pr-str
  ;; hashed 08ebbe9f615fa1075bf87d13a10575dc6fd27c8887672eed8febdfa91fb066dc).
  (let [fixture "test/futon2/aif/fixtures/trace-decision-2026-10-20-881a8839.edn"
        decision (edn/read-string (slurp fixture))
        accumulation {:status :recorded :source "trace-fixture"}
        bmr {:status :absent :reason :proposal-family-unavailable}
        reconciled (#'runner/reconcile-selection-publication
                    {:sorry {:kind :no-selection :decision decision}}
                    {:accumulation-receipt accumulation :bmr-receipt bmr})
        absent (#'runner/reconcile-selection-publication
                {:sorry {:kind :no-selection}}
                {:accumulation-receipt accumulation :bmr-receipt bmr})
        judgment (#'runner/reconcile-selection-publication
                  {:judgment {:controller-decision decision}}
                  {:accumulation-receipt accumulation :bmr-receipt bmr})]
    (is (= "c2362894ee100c1ee0bc6779746d88b8317346ebcf57056259afa1a58074be1a"
           (load-identity/sha256 (.getBytes (pr-str decision) "UTF-8"))))
    (is (not (contains? reconciled :judgment)))
    (is (= accumulation (get-in reconciled [:sorry :decision :accumulation])))
    (is (= bmr (get-in reconciled [:sorry :decision :accumulation-bmr])))
    (is (= "M-formal-war-machine/policy-95a29538723f94edfa51"
           (get-in reconciled [:sorry :decision :action :id])))
    (is (= {:sorry {:kind :no-selection}} absent))
    (is (= accumulation (get-in judgment [:judgment :controller-decision :accumulation])))
    (is (= bmr (get-in judgment [:judgment :controller-decision :accumulation-bmr])))))

(deftest ordinary-self-heal-readiness-is-retained-only-when-carried
  ;; Historical input pin: wm-click-07653f2a met the active injury ledger at
  ;; 08:19Z. This exercises its typed absence through the real record writer.
  (let [record-dir (.getPath
                    (.toFile (Files/createTempDirectory
                              "wm-f2a-self-heal-record-"
                              (make-array FileAttribute 0))))
        readiness {:status :absent
                   :absent-terms [:diagnosis-port
                                  :acceptance-proposal-port
                                  :acceptance-review-port]}
        result (fn [run-id]
                 {:attempt-id (str "attempt-" run-id)
                  :outcome :incomplete
                  :wm/route [{:node :SELECTION :via :ordinary-selection
                              :at "2026-10-19T00:00:00Z"}]
                  :data {:failure-kind :abstained :failure-stage :selection}
                  :checkpoints {:selection {:sorry {:decision {:status :abstained}}}}})
        retain (fn [run-id opts]
                 (let [written (runner/persist-run-record!
                                (merge {:run-record-dir record-dir
                                        :click-id (str "click-" run-id)} opts)
                                run-id "2026-10-19T00:00:00Z" (result run-id))]
                   (edn/read-string (slurp (:run-record written)))))
        carried (retain "f2a-carried" {:meta-self-heal-readiness readiness})
        absent (retain "f2a-absent" {})]
    (is (= readiness (:meta-self-heal/readiness carried)))
    (is (not (contains? absent :meta-self-heal/readiness))
        "absence is retained as absent, never defaulted to success or exhaustion")))

(deftest process-conduct-receipts-are-retained-from-the-crossed-cells
  (let [record-dir (.getPath
                    (.toFile (Files/createTempDirectory
                              "wm-process-receipts-"
                              (make-array FileAttribute 0))))
        interpretation {:schema :wm/interpretation-receipt-v1 :id "i-1"}
        source {:path "futon0/holes/missions/M-receipts.md"
                :sha256 (apply str (repeat 64 "a"))}
        falsifier {:status :verified :approved? true}
        result {:outcome :grounded-progress
                :wm/route [{:node :SELECTION :via :ordinary-selection}]
                :morning-brief-ref {:brief-id "brief-1" :attempt-id "a-1"}
                :checkpoints
                {:selection
                 {:judgment
                  {:selected-action
                   {:target "M-receipts"
                    :mission-want-source source
                    :interpretation-receipts [interpretation]}
                   :controller-decision {:status :selected}}}
                 :build
                 {:judgment
                  {:validation
                   {:author {:request-receipt {:sha256 "request-pin"}}
                    :review-job "review-1"
                    :approved? true
                    :review-gate {:status :passed}
                    :reviewer-falsifier {:sha256 "falsifier-pin"}
                    :reviewer-falsifier-verification falsifier}}}}}
        written (runner/persist-run-record!
                 {:run-record-dir record-dir :click-id "click-receipts"}
                 "process-receipts" "2026-12-20T00:00:00Z" result)
        receipts (:process-receipts
                  (edn/read-string (slurp (:run-record written))))]
    (is (= :wm/process-receipts-v1 (:schema receipts)))
    (is (= [interpretation] (get-in receipts [:interpretation :receipts])))
    (is (= "request-pin" (get-in receipts [:author-request :sha256])))
    (is (= "review-1" (get-in receipts [:review-verdict :review-job])))
    (is (= falsifier (get-in receipts [:falsifier-verdict :verification])))
    (is (= source (:target-document receipts)))
    (is (= "brief-1" (get-in receipts [:morning-brief :brief-id])))))

(deftest every-terminal-wrapper-category-persists-a-run-record
  (let [record-dir (.getPath
                    (.toFile
                     (Files/createTempDirectory
                      "wm-total-run-record-test-" (make-array FileAttribute 0))))
        injury-root (.getPath
                     (.toFile
                      (Files/createTempDirectory
                       "wm-total-run-record-injury-test-" (make-array FileAttribute 0))))
        ledger-path (str (io/file injury-root "ledger.edn"))
        requested {:status :authenticated-not-enacted
                   :identity {:series-id "run4-f11-v3"
                              :trial-id "M-f11-find-production-successor"
                              :path "runs/f11/task-pin.edn"
                              :sha256 (apply str (repeat 64 "a"))}}
        stop-action {:type :repair-machine-failure
                     :target "repair-attempt-001"
                     :repair-obligation {:repair/id "repair-attempt-001"}}
        stop-result
        {:attempt-id "attempt-stop" :outcome :incomplete
         :checkpoints {:selection {:judgment {:selected-action stop-action}}}
         :wm/route (#'runner/packet-run-route
                    {:selected-action stop-action} {} :incomplete nil
                    {:selected-action stop-action
                     :requested-pin requested})
         :data {:failure-kind :machine-repair-lacks-grounded-review-evidence
                :failure-stage :stop-line-resolution}}
        run-with (fn [run-id core opts]
                   (with-redefs-fn {#'runner/run-opportunity-core! core}
                     #(runner/run-opportunity!
                       (merge {:run-id run-id :click-id (str "click-" run-id)
                               :run-record-dir record-dir
                               ;; Explicit sinks: never fall through to the
                               ;; production meta-injury root or sealed ledger
                               ;; (2026-10-22 contamination, ordinals 37-49).
                               :meta-injury-root injury-root
                               :meta-injury-ledger-path ledger-path}
                              opts))))]
    (testing "stop-line close carries enacted repair and requested-not-enacted pin"
      (let [result (run-with "stop" (fn [_] stop-result)
                             {:run4/requested-pin requested})
            record (edn/read-string (slurp (:run-record result)))]
        (is (= :present (:run-record-status result)))
        (is (= [{:fromNode "STOP_LINE" :toNode "FULL_LOOP_CLOSE"
                 :via :incomplete :at_ (get-in record [:route 0 :at_])}]
               (:route record)))
        (is (= {:kind :machine-repair-lacks-grounded-review-evidence
                :outcome :incomplete :repair-id "repair-attempt-001"
                :enacted-action stop-action :requested-not-enacted requested}
               (:terminal record)))))
    (testing "pre-core initialization failure is typed without invented selection"
      (let [result
            (run-with "initialization"
                      (fn [_] (throw (ex-info "pre-core failed"
                                             {:failure-kind :initialization-failed})))
                      {:repair-system-record-fn
                       (fn [m] (assoc m :repair/id "repair-initialization-test"))
                       :queue-fn (fn [_] {:morning-brief/addendum-id "brief-init"})})
            record (edn/read-string (slurp (:run-record result)))]
        (is (= :present (:run-record-status result)))
        (is (= ["INITIALIZATION"]
               (mapv :fromNode (:route record))))
        (is (= {:kind :initialization-failed :outcome :incomplete
                :failure-stage :initialization}
               (:terminal record)))
        (is (not (contains? record :run4/task-pin)))))
    (testing "cohort stopping rule records its observed counts"
      (let [result
            (run-with "cohort-complete"
                      (fn [_] (throw (ex-info "stopped"
                                             {:cohort/error :stopping-rule-reached
                                              :target 1 :attempted 1}))) {})
            record (edn/read-string (slurp (:run-record result)))]
        (is (= :present (:run-record-status result)))
        (is (= ["COHORT"] (mapv :fromNode (:route record))))
        (is (= {:kind :cohort-stopping-rule :outcome :cohort-complete
                :target 1 :attempted 1}
               (:terminal record)))))
    (testing "historical admission keeps its established shape"
      (let [route (#'runner/packet-run-route
                   {} {:run4/enacted-action {:type :revalidate-historical-repair}}
                   :historical-verification-awaiting-validation nil)]
        (is (= [:STOP_LINE :HISTORICAL_VERIFICATION] (mapv :node route)))))))

(deftest terminal-record-retains-run-ending-classification-before-sealing
  (let [dir (.getPath
             (.toFile
              (Files/createTempDirectory
               "wm-run-ending-terminal-" (make-array FileAttribute 0))))
        route [{:node :RUNNER :via :test :at "2026-11-01T00:00:00Z"}]
        retained (edn/read-string
                  (slurp "/home/joe/code/futon2/data/wm-full-loop-machinery-170/wm-contract-machinery-170-v1/attempt-002/retained/run-ending-classification.edn"))
        persist (fn [run-id receipt]
                  (let [written (runner/persist-run-record!
                                 {:run-record-dir dir :click-id (str "click-" run-id)}
                                 run-id "2026-11-01T00:00:00Z"
                                 {:attempt-id "attempt-002"
                                  :outcome :grounded-progress
                                  :wm/route route
                                  :run-ending-classification receipt
                                  :data {}})]
                    (edn/read-string (slurp (:run-record written)))))]
    (testing "the cc62f831 retained live receipt reaches the sealed tick record"
      (let [record (persist "cc62f831-replay" retained)]
        (is (= :unknown (get-in record [:run-ending-classification :class])))
        (is (= :recorded (get-in record [:run-ending-classification :status])))
        (is (= [:attested-increment]
               (get-in record [:run-ending-classification :missing])))
        (is ((requiring-resolve 'futon2.aif.previous-run/intact?)
             (get-in record [:q6 :terminal])))))
    (testing "a classifier refusal is retained rather than skipped"
      (let [refusal (run-ending/classify {:close []})
            record (persist "run-ending-refusal" refusal)]
        (is (= :refused (get-in record [:run-ending-classification :status])))
        (is (= :malformed-close (get-in record [:run-ending-classification :kind])))
        (is ((requiring-resolve 'futon2.aif.previous-run/intact?)
             (get-in record [:q6 :terminal])))))))

(deftest production-repair-root-is-unreachable-during-runner-suite
  (is (not= hermetic/production-repair-root repair/default-root))
  (is (not= hermetic/production-trip-root tripwire/default-trip-root)))

(deftest cancellation-command-uses-agency-single-finalizer-vocabulary
  (let [seen (atom nil)]
    (with-redefs [http/post
                  (fn [url opts]
                    (reset! seen {:url url
                                  :body (json/parse-string (:body opts) true)})
                    {:status 200
                     :body (json/generate-string
                            {:ok true :job-id "job-cancel-control"
                             :state "cancelled"
                             :terminal-code "operator-cancelled"})})]
      (is (= "cancelled"
             (:state (runner/cancel-job! {:agency-base "http://agency"}
                                         "job-cancel-control" "joe" "stop"))))
      (is (= "http://agency/api/alpha/invoke/jobs/job-cancel-control/cancel"
             (:url @seen)))
      (is (= {:caller "joe" :reason "stop"} (:body @seen))))))

(deftest cancelled-and-failed-jobs-remain-distinct
  (let [cancelled (try
                    (runner/throw-if-cancelled!
                     {:job-id "job-cancel-control" :state "cancelled"
                      :terminal-code "operator-cancelled"}
                     :author-wait)
                    nil
                    (catch clojure.lang.ExceptionInfo e e))]
    (is (= :cancelled (:outcome (ex-data cancelled))))
    (is (= :operator-cancelled (:failure-kind (ex-data cancelled))))
    (is (= {:job-id "job-failure-control" :state "failed"
            :terminal-code "invoke-exception"}
           (runner/throw-if-cancelled!
            {:job-id "job-failure-control" :state "failed"
             :terminal-code "invoke-exception"}
            :author-wait)))))

;; SPEC flat-removal H4 (2026-09-17): the runner's selected entry is a
;; CASCADE candidate, and the judgement's decision is a real
;; select-action-cascades decision. Mission and cascade identities are distinct.
(def selected-action
  {:kind :cascade-candidate :cascade-id :test/selected :id :test/selected :target "M-selected"
   :precedence [:test/selected-pattern :test/selected-followup]
   :construction-receipt {:cascade/id :test/selected :moves 1
                          :family-searched :unit :coverage 1}
   :interpretation-receipts [{:pattern :test/selected-pattern
                              :admitted-by :test-suite}]})

(defn loop-exercised-ranked-entry
  "Build the shared runner fixture at the selector's real evidence boundary.
  The full loop requires the same retained multi-step/class-emission evidence
  that production cascade scoring places under :certificate/:f."
  [action controller-score rank]
  (runner-fixture/loop-exercised-ranked-entry action controller-score rank))

(defn with-test-carry [decision]
  (-> decision
      (assoc-in [:selection-certificate :token-belief-stage :prospective-carry]
                {:schema :wm/prospective-token-carry-v1
                 :conditioning-status :not-wired
                 :occurrence-id "test-selection-carry"
                 :universe (set (keys (get-in decision [:action :observation-locators])))})))

(defn- token-loop-exercised-decision []
  (let [token-decision (token-fixture/decision)
        action (assoc (:action token-decision) :want (:want token-fixture/declaration))
        old-family (get-in token-decision [:selection-certificate :precision-family])
        candidates (mapv #(if (= (:id %) (:action token-decision))
                            (assoc % :id action)
                            %)
                         (:candidates old-family))
        family (precision-carry/seal
                (assoc (dissoc old-family :sha256)
                       :candidates candidates
                       :selected-action action
                       :model-id (precision-carry/model-identity
                                  (:model old-family) candidates
                                  (:observation-schedules old-family))))
        comparator (assoc action :cascade-id :test/token-comparator
                          :id :test/token-comparator
                          :precedence (conj (:precedence action)
                                            :test/token-comparator-followup))]
    (-> (runner-fixture/select-with-prefix-history
         [(runner-fixture/loop-exercised-ranked-entry action -2.0 1)
          (runner-fixture/loop-exercised-ranked-entry comparator -1.0 2)]
         {:beta 2.0})
        (assoc-in [:selection-certificate :precision-family]
                  family)
        (assoc-in [:selection-certificate :token-belief-stage]
                  (get-in token-decision [:selection-certificate :token-belief-stage]))
        with-test-carry)))

(defn- with-token-fixture-carry [decision]
  (let [token-decision (token-fixture/decision)
        action (:action decision)
        old-family (get-in token-decision [:selection-certificate :precision-family])
        candidates (mapv #(assoc % :id action) (:candidates old-family))
        family (precision-carry/seal
                (assoc (dissoc old-family :sha256)
                       :candidates candidates
                       :selected-action action
                       :model-id (precision-carry/model-identity
                                  (:model old-family) candidates
                                  (:observation-schedules old-family))))]
    (-> decision
        (assoc-in [:selection-certificate :precision-family] family)
        (assoc-in [:selection-certificate :token-belief-stage]
                  (get-in token-decision [:selection-certificate :token-belief-stage]))
        with-test-carry)))

(defn- judgement-for-action [action]
  {:decision (with-test-carry
              (runner-fixture/select-with-prefix-history
               [(loop-exercised-ranked-entry action -2.0 1)
                (loop-exercised-ranked-entry
                 (assoc action
                        :cascade-id "M-rank-head" :id "M-rank-head"
                        :precedence [:test/other-pattern :test/other-followup])
                 -1.0 2)]
               {:beta 2.0}))
   :belief {} :belief-pre {} :observation {} :free-energy {}
   :prediction-errors {} :precision-state {} :micro-step-trace []
   :mode :maintain})

(def judgement (judgement-for-action selected-action))

(deftest selection-without-retained-loop-evidence-records-absence
  (let [decision (policy/select-action-cascades
                  [{:action selected-action :controller-score -2.0 :rank 1}
                   {:action (assoc selected-action :id :test/bare-other)
                    :controller-score -1.0 :rank 2}]
                  {:beta 2.0})]
    (let [r (get-in (loop-node-exercise/require-complete! decision)
                    [:selection-certificate :loop-node-exercise])]
      (is (= #{:R13 :CTAU-CLASS}
             (set (keep (fn [[node v]] (when (= :refused (:status v)) node))
                        (:by-node r))))))))

(deftest content-addressed-decision-ground-keeps-large-selection-checkpoint-bounded
  ;; Click 54 selected and constructed, then the duplicated 16 MiB decision
  ;; made its selection event exceed the cohort's 32 MiB durability bound.
  (let [decision {:selection-certificate
                  {:token-belief-input
                   {:inspection (apply str (repeat (* 17 1024 1024) "x"))}}}
        ground (#'runner/decision-ground decision)
        cell {:judgment {:controller-decision decision} :ground ground}
        old-cell {:judgment {:controller-decision decision}
                  :ground {:kind :wm-judgement :decision decision}}
        size #(alength (.getBytes (pr-str %) "UTF-8"))]
    (is (> (size old-cell) cohort/max-checkpoint-bytes))
    (is (< (size cell) cohort/max-checkpoint-bytes))
    (is (= [:judgment :controller-decision] (:source ground)))
    (is (= (#'runner/sha256 decision) (:sha256 ground)))))

(deftest oversized-selection-retains-typed-sorry-before-rethrow
  (let [writes (atom [])
        recorded (atom nil)
        append (fn [cell]
                 (swap! writes conj cell)
                 (if (= 1 (count @writes))
                   (throw (ex-info "oversized"
                                   {:failure-kind :cohort-checkpoint-oversized
                                    :reason :checkpoint-size-limit-exceeded
                                    :size-bytes (inc cohort/max-checkpoint-bytes)
                                    :max-bytes cohort/max-checkpoint-bytes}))
                   {:payload cell}))]
    (is (thrown-with-msg?
         clojure.lang.ExceptionInfo #"oversized"
         (#'runner/append-checkpoint-or-refusal-sorry!
          append #(reset! recorded %) :selection {:judgment :large})))
    (is (= :cohort-checkpoint-oversized
           (get-in @recorded [:payload :sorry :kind])))
    (is (= :selection (get-in @recorded [:payload :sorry :refused-checkpoint])))
    (is (= (inc cohort/max-checkpoint-bytes)
           (get-in @recorded [:payload :sorry :details :size-bytes])))
    (is (not (contains? (get-in @recorded [:payload :sorry]) :cell-errors)))))

(defn explicitly-selected-repair-judgement
  "Select a repair through the real posterior, against a distinct ordinary
  candidate. Open repair memory alone does not select this action."
  ([obligation]
   (explicitly-selected-repair-judgement obligation nil))
  ([obligation admission]
   (let [action (cond-> {:type (if admission
                                :revalidate-historical-repair
                                :repair-machine-failure)
                        :target (:repair/id obligation)
                        :repair-obligation obligation}
                  admission (assoc :admission admission))
         decision (runner-fixture/select-with-prefix-history
                   [(loop-exercised-ranked-entry action -2.0 1)
                    (loop-exercised-ranked-entry selected-action -1.0 2)]
                   {:beta 2.0})]
     (is (= action (:action decision))
         "the real selector must choose the explicit repair from distinct candidates")
     (assoc judgement :decision (with-test-carry decision)))))

(defn synthetic-artifact-binding [_repo before author-job]
  {:fresh-author? true
   :fixture/job-id (:job-id author-job)
   :repo "/repo"
   :pre-dispatch-head (:head before)
   :observed-head (:artifact-ref author-job)
   :author-window-start-ms 1000
   :author-window-end-ms 2000
   :corroborates? true
   :disagreement? false
   :commit (:artifact-ref author-job)})

(defn enriched-test-fold [{:keys [shown]}]
  {:wiring {:boxes [] :wires [] :terminals []}
   :coverage-score-delta nil
   :policy-holes
   (mapv (fn [pattern-id]
           {:free (str "test construction for " pattern-id)
            :why "Production fold is isolated by this runner test"
            :unfolded-pattern pattern-id
            :obligation/id (str "test/" pattern-id)})
         shown)})

(defn assert-construction-validator-record! [result]
  ;; Re-read the saved judgment representation; derive every digest from it.
  (let [j (edn/read-string (pr-str (get-in result [:checkpoints :construction :judgment])))
        output-digest (digest/sha256 (pr-str (:fold-output j)))
        shape (:shape-validation j) correspondence (:correspondence-validation j)]
    (is (= "futon2.aif.fold/validate-fold-output-v1" (:validator shape)))
    (is (= "futon2.aif.fold/validate-fold-correspondence" (:validator correspondence)))
    (is (= [1 1] [(:version shape) (:version correspondence)]))
    (is (every? boolean? [(:ok shape) (:ok correspondence)]))
    (is (every? vector? [(:findings shape) (:findings correspondence)]))
    (is (= output-digest (:input-sha256 shape) (:fold-output-sha256 correspondence)))
    (is (= (digest/sha256 (pr-str (:patterns j))) (:cascade-sha256 correspondence)))))

(defn isolated-runner-opts
  ([] (isolated-runner-opts {}))
  ([opts]
   (assoc (runner-fixture/isolated-runner-opts opts)
          :effective-run-configuration-fn
          (:effective-run-configuration-fn (runtime/production-defaults {})))))

(def feature-card-claim
  {:built "Build-time feature cards now survive grounding into Morning Brief."
   :want-coverage "The grounded attempt carries the author's feature story and replay steps."
   :matches-intent? true
   :things-to-try ["clojure -X:test :nses '[futon2.aif.full-loop-runner-test]' -> all runner tests pass"
                   "clojure -M:wm-full-loop feature <attempt-id> -> the grounded feature card is printed"]})

(def successful-execution
  {:executed true :tool-events 3 :command-events 3})

(declare retention-cohort)

;; Opt-in want selection for tests whose behaviour comes after selection
;; (claude-27 packet, class (iii)): the click holds an outer selection and
;; the want cascade's execution returns ready, so it goes on to construction,
;; dispatch, review and close. Callers that do not ask keep their old path.
(defn- want-run
  "A click on a want selection. MISSION, when given, is want-selection's
  real-mission override (:want-row and the mission inputs); without it the
  stub M-test is served."
  ([opts] (want-run {} opts))
  ([mission opts]
   (want-selection/with-ready-cascade
     mission
     #(runner/run-opportunity! (want-selection/opts opts)))))

(defn- token-mission
  "want-selection's override serving the token fixture's own mission at
  MISSION-PATH (under the fixture root, so its locator names repo
  \"futon2\") with TEXT, the updater row open. ROW-MATCH, when given, picks
  another open row by a substring of its text."
  ([mission-path text]
   (token-mission mission-path text "Mint the shared posterior updater"))
  ([mission-path text row-match]
  (let [row (some #(when (str/includes? (:text %) row-match) %)
                  (mission-hole-wants/current-checkboxes token-fixture/target text))]
    (assert row "the chosen row is open in the fixture mission text")
    {:mission-id token-fixture/target
     :mission-text text
     :source-path (.getPath (io/file mission-path))
     :code-root observation-checks/repo-root
     :want-row {:row (:line row) :text (:text row) :hole-id (:id row)}})))

(defn- token-mission-fn
  "A :mission-fn for the token fixture's mission at MISSION-PATH that refuses
  any target other than that mission, as the registry does: a cascade id
  (\"<mission>#c-...\") handed to it fails here too (shot 1, box S4)."
  [mission-path]
  (fn [target]
    (when-not (= token-fixture/target target)
      (throw (ex-info "mission-fn asked for a target that is not the fixture's mission"
                      {:target target :fixture token-fixture/target})))
    (#'missions/mission-doc->entry (.getPath mission-path))))

(defn- assert-target-is-mission-and-cascade-named
  "Shot 1 (box S4): on a want click the selection names the mission as its
  target and the want action's cascade id as :selected-cascade, and the
  author's prompt names both, the cascade on its own line."
  [result dispatches]
  (let [selection (get-in result [:checkpoints :selection :judgment])
        cascade-id (get-in selection [:selected-action :cascade-id])
        author-prompt (:prompt (first dispatches))]
    (is (= token-fixture/target (:selected-mission selection)))
    (is (string? cascade-id))
    (is (= cascade-id (:selected-cascade selection)))
    (is (str/includes? author-prompt
                       (str "SELECTED TARGET: \"" token-fixture/target "\"\n")))
    (is (str/includes? author-prompt
                       (str "SELECTED CASCADE: \"" cascade-id "\"\n")))))

(defn- real-mission-runner-options
  "The runner options of the real-mission scaffold (item 26 B1; test debts
  2 and 5): the token fixture's mission served by token-mission-fn, and a
  construction carrying the entry's :selected-action, without which no
  mission observation is admitted. MISSION-OBSERVER, when given, sees every
  target the mission-fn is asked for."
  ([mission-path] (real-mission-runner-options mission-path nil))
  ([mission-path mission-observer]
   (let [mission-fn (token-mission-fn mission-path)]
     {:mission-fn (fn [target]
                    (when mission-observer (mission-observer target))
                    (mission-fn target))
      :construct-fn (fn [entry]
                      {:construction-kind :revision-test
                       :capability-contract {:must :preserve-contract}
                       :shown [:P1]
                       :semilattice []
                       :selected-action (:action entry)})})))

(defn- run-feature-card-attempt
  [{:keys [author-card author-summary grounded? artifacts? reviewer-execution
           reviewer-events reviewer-result cure-card cure-summary cure-commit build-cure-retries
           cure-observed-commit
           review-evidence-corrections reviewer-correction-execution
           reviewer-correction-events reviewer-correction-result
           reviewer-correction-agent reviewer-correction-artifact-head
           reviewer-correction-summary reviewer-correction-state
           author-response-corrections cure-agent
           initial-author-job delivery-qa-fn
           dispatch-observer runner-options
           isolate-modified-runner? want-selection? want-mission]
    :or {grounded? true artifacts? false
         cure-observed-commit ::from-artifact-ref}}]
  (let [root (.toFile (java.nio.file.Files/createTempDirectory
                       "wm-feature-card-" (make-array java.nio.file.attribute.FileAttribute 0)))
        cohort (retention-cohort "feature-card-attempt")
        mission-file (io/file root "M-selected.md")
        fold-file (io/file root "M-selected.executed.edn")
        proof-file (io/file root "logic/feature-witness.edn")
        queued (atom [])
        queued-operator-actions (atom [])
        dispatches (atom [])
        dispatch-requests (atom {})
        _ (spit mission-file
                "# Test mission\n\n- [ ] the selected feature card is persisted\n")
        ;; 5712b9067: derive the fixture's want from its own mission snapshot.
        contract (mission-contract/source-contract
                  (.getParent root) "M-selected" (.getPath mission-file)
                  (slurp mission-file))
        ;; Attach before selection: the action is also the certificate's identity.
        _mission-judgement (judgement-for-action
                           (mission-contract/attach selected-action contract))
        _ (when artifacts?
            (io/make-parents fold-file)
            (spit fold-file (pr-str {:boxes [:author :store]
                                     :want-coverage [:feature-card]}))
            (io/make-parents proof-file)
            (spit proof-file (pr-str {:witness :feature-card-persisted})))
        commit "feature123"
        cure-id "feature-cure"
        opts (merge
              (isolated-runner-opts)
              {:cohort? true
               :execution-cohort (:binding cohort)
               :repair-open-fn (constantly [])
               :operator-gate-queue-fn
               (fn [operator-action]
                 (swap! queued-operator-actions conj operator-action)
                 {:status :queued :mission (:mission operator-action)})
               :target-repo-fn (fn [& _] (.getPath root))
               :repair-system-record-fn
               (fn [finding] (assoc finding :repair/id "test-repair"))
               :mission-fn (fn [target]
                             {:id target :path (.getPath mission-file)})
               :trace-fn (constantly (.getPath (io/file root "trace.edn")))
               :author-artifact-observer-fn
               (fn [repo before author-job]
                 {:fresh-author? true
                  :repo repo
                  :fixture/job-id (:job-id author-job)
                  :pre-dispatch-head (:head before)
                  :observed-head (:artifact-ref author-job)
                  :corroborates? true
                  :commit (if (and (= cure-id (:job-id author-job))
                                   (not= ::from-artifact-ref
                                         cure-observed-commit))
                            cure-observed-commit
                            (:artifact-ref author-job))})
               :dispatch-fn
               (fn [_ agent _ _ prompt]
                 (when dispatch-observer
                   (dispatch-observer agent prompt))
                 (swap! dispatches conj agent)
                 (let [review-count (count (filter #(= "codex-7" %) @dispatches))
                       job-id (if (= agent "zai-5")
                                (if (> (count (filter #(= "zai-5" %) @dispatches)) 1)
                                  cure-id
                                  "feature-author")
                                (if (> review-count 1)
                                  "feature-review-correction"
                                  "feature-review"))]
                   (swap! dispatch-requests assoc job-id {:prompt prompt})
                   {:job-id job-id}))
               :poll-fn
               (fn [_ job-id]
                 (condp = job-id
                   "feature-author"
                   (or initial-author-job
                       (cond-> {:job-id job-id :state "done" :artifact-ref commit
                                :result-summary (or author-summary
                                                    (str "FULL_LOOP_AUTHOR: DONE " commit))
                                :execution successful-execution}
                         author-card (assoc :feature-card author-card)))
                   cure-id
                   (cond-> {:job-id job-id :state "done"
                            :artifact-ref (or cure-commit commit)
                            :result-summary (or cure-summary
                                                (str "FULL_LOOP_AUTHOR: DONE "
                                                     (or cure-commit commit)))
                            :execution successful-execution}
                     cure-agent (assoc :agent-id cure-agent)
                     cure-card (assoc :feature-card cure-card))
                   "feature-review"
                   (cond-> {:job-id job-id :agent-id "codex-7" :state "done"
                            :execution (or reviewer-execution successful-execution)
                            :result-summary (str "FULL_LOOP_REVIEW: APPROVE\n"
                                                 "FULL_LOOP_REVIEWER_NOTE: Replay steps verified.")
                            :request (get @dispatch-requests job-id)}
                     reviewer-result (assoc :result reviewer-result)
                     reviewer-events (assoc :events reviewer-events))
                   "feature-review-correction"
                   (cond-> {:job-id job-id
                            :agent-id (or reviewer-correction-agent "codex-7")
                            :state (or reviewer-correction-state "done")
                            :execution (or reviewer-correction-execution
                                           successful-execution)
                            :result-summary
                            (or reviewer-correction-summary
                                (str "FULL_LOOP_REVIEW: APPROVE\n"
                                     "FULL_LOOP_REVIEWER_NOTE: Corrected evidence."))
                            :request (get @dispatch-requests job-id)}
                     reviewer-correction-result
                     (assoc :result reviewer-correction-result)
                     reviewer-correction-events
                     (assoc :events reviewer-correction-events))))
               :resolve-build-fn
               (fn [_]
                 {:repo (.getPath root)
                  :files ["src/feature.clj" "logic/feature-witness.edn"]})
               :ground-fn
               (fn [& _]
                 {:before {:implementation-entity nil}
                  :after {:implementation-entity {:id "feature-impl"}}
                  :resolved? grounded?
                  :dial-moved? grounded?
                  :implementation-id "feature-impl"
                  :discharge-id "feature-discharge"})
               :repo-head-observation-fn
               (fn [_]
                 {:head (or reviewer-correction-artifact-head commit)
                  :observed-at-ms 0})
              :queue-fn #(swap! queued conj %)}
              (when (some? build-cure-retries)
                {:build-cure-retries build-cure-retries})
              (when (some? review-evidence-corrections)
                {:review-evidence-corrections review-evidence-corrections})
              (when (some? author-response-corrections)
                {:author-response-corrections author-response-corrections})
              (when delivery-qa-fn
                {:delivery-qa-fn delivery-qa-fn})
              runner-options)
        run (if want-selection?
              #(want-run (or want-mission {}) opts)
              #(runner/run-opportunity! opts))
        ;; Only the correction fixtures opt into worktree/source isolation.
        ;; Existing users of this long-lived helper keep their original gates.
        result (if (or isolate-modified-runner?
                       (some? review-evidence-corrections))
                 (with-redefs-fn
                   (cond-> {#'runner/refuse-on-runner-source-drift!
                            (constantly {:runner/source-check :fixture-current})}
                     ;; On a want selection the entry is the one want
                     ;; execution bound (selected-entry's 2-arity reads
                     ;; :want-execution/entry); this judge-decision stand-in
                     ;; is for the old path only.
                     (not want-selection?)
                     (assoc #'runner/selected-entry
                            (fn [j]
                              (when-let [action (get-in j [:decision :action])]
                                {:action action
                                 :rank (or (get-in j [:decision :rank]) 1)
                                 :G-efe (get-in j [:decision :controller-score])
                                 :controller-score
                                 (get-in j [:decision :controller-score])}))))
                   run)
                 (run))]
    ;; A run can queue an occurrence-square reference before its terminal
    ;; Morning Brief item; callers of this harness need the latter.
    {:result result :item (last @queued)
     :queued-operator-actions @queued-operator-actions
     :dispatches @dispatches
     :dispatch-requests @dispatch-requests
     :fold-file fold-file :proof-file proof-file}))

(defn- run-token-feature-card-attempt
  "Run the feature-card harness against the token fixture's actual Git object,
  mission bytes, and commit-bound D-task observations."
  ([cohort decision]
   (run-token-feature-card-attempt cohort decision {}))
  ([cohort _decision {:keys [mission-observer dispatch-fn ground-fn
                            dispatch-observer reviewer-result
                            author-summary author-result
                            artifacts? reviewer-execution reviewer-events grounded?
                            cure-card cure-artifact-ref initial-author-card
                            initial-artifact-ref initial-author-job build-files-fn
                            runner-options artifact-sha occurrence-bound-task?
                            real-mission? want-row-match]}]
   ((if artifact-sha
      (fn [f] (f artifact-sha))
      token-fixture/with-artifact)
   (fn [sha]
     (let [token-repo (io/file observation-checks/repo-root "futon2")
           mission-path (io/file token-repo
                                 "holes/missions/M-aif-policy-conditioned-eig.md")
           fold-file (io/file token-repo
                              "holes/missions/M-aif-policy-conditioned-eig.executed.edn")
           proof-file (io/file token-repo "logic/feature-witness.edn")
           production-complete d-task/complete!
           record (io/file (:root cohort) "d-task.edn")
           _ (when artifacts?
               (spit fold-file (pr-str {:boxes [:author :store]
                                        :want-coverage [:feature-card]}))
               (io/make-parents proof-file)
               (spit proof-file (pr-str {:witness :feature-card-persisted})))
           _ (spit record
                   (pr-str {:after-token-evidence
                            (token-fixture/measurements sha)}))]
       (binding [cascade-sources/*code-roots*
                 ["test/fixtures/library-pins/r7fc6a050"
                  "test/fixtures/library-pins/current"]]
         (with-redefs [d-task/complete!
                       (fn [root captured expected data _read-job]
                         (if occurrence-bound-task?
                           (runner-fixture/complete-occurrence-bound-task!
                            production-complete root captured expected data)
                           {:source {:path (.getPath record)
                                     :sha256 (digest/sha256 (slurp record))}}))]
           (let [result (run-feature-card-attempt
                         {:want-selection? real-mission?
                          :want-mission (when real-mission?
                                          (if want-row-match
                                            (token-mission mission-path (slurp mission-path)
                                                           want-row-match)
                                            (token-mission mission-path (slurp mission-path))))
                          :author-card (or initial-author-card
                                           (when-not cure-card feature-card-claim))
                          :grounded? (if (some? grounded?) grounded? true)
                          :author-summary author-summary
                          :cure-card cure-card
                          :cure-commit (when cure-card
                                         (or cure-artifact-ref sha))
                          :cure-observed-commit (when cure-card sha)
                          :reviewer-execution reviewer-execution
                          :reviewer-events reviewer-events
                          :reviewer-result reviewer-result
                          :dispatch-observer dispatch-observer
                          :initial-author-job
                          (or initial-author-job
                              (cond->
                               {:job-id "feature-author" :state "done"
                                :artifact-ref (or initial-artifact-ref sha)
                                :result-summary (or author-summary
                                                    (str "FULL_LOOP_AUTHOR: DONE "
                                                         (or initial-artifact-ref sha)))
                                :execution successful-execution}
                                author-result
                                (assoc :result (if (fn? author-result)
                                                 (author-result sha)
                                                 author-result))
                                (or initial-author-card
                                    (and (nil? author-summary) (nil? cure-card)))
                                (assoc :feature-card
                                       (or initial-author-card feature-card-claim))))
                          :runner-options
                          (merge
                           (cond->
                            {:cohort? true :execution-cohort (:binding cohort)
                           :target-repo-fn (fn [& _] (.getPath token-repo))
                           :repo-head-observation-fn
                           (fn [repo]
                             {:head (token-fixture/command repo "rev-parse" "HEAD")
                              :observed-at-ms 0})
                           :d-task-evidence-root (str (io/file (:root cohort) "d-task"))
                           :learning-trial-ledger-root
                           (str (io/file (:root cohort) "learning-ledger"))
                           :mission-fn
                           (fn [target]
                             (when mission-observer (mission-observer target))
                             (#'missions/mission-doc->entry (.getPath mission-path)))
                           :resolve-build-fn
                           (fn [commit]
                             {:repo (.getPath token-repo)
                              :files (if build-files-fn
                                       (build-files-fn commit)
                                       (cond-> ["unrelated.clj"]
                                         artifacts?
                                         (conj "logic/feature-witness.edn")))})
                           :author-artifact-observer-fn
                           (fn [_ before job]
                             (cond->
                              (assoc (synthetic-artifact-binding
                                      (.getPath token-repo) before job)
                                     :repo (.getPath token-repo))
                               (and cure-card (= "feature-cure" (:job-id job)))
                               (assoc :commit sha :observed-head sha)))}
                            dispatch-fn (assoc :dispatch-fn dispatch-fn)
                            ground-fn (assoc :ground-fn ground-fn)
                            real-mission?
                            (merge (real-mission-runner-options mission-path mission-observer)))
                           runner-options)})]
             (cond-> (assoc result :artifact-sha sha)
               artifacts? (assoc :fold-file fold-file
                                  :proof-file proof-file
                                  :rendered-feature-acceptance
                                  (-> {:attempt (:item result)}
                                      cli/feature-acceptance
                                      cli/render-feature-acceptance)))))))))))

(deftest r16-stop-line-registers-a-distinct-durable-park
  ;; Live pin: wm-trace run 36820e88-3d68-499d-b359-2d8dbe9743de records
  ;; :timestamp "2026-09-07T23:12:22.838749091Z" verbatim. The campaign file
  ;; is not present in every worktree, so the values are kept in this fixture.
  (let [attempt-id "36820e88-3d68-499d-b359-2d8dbe9743de"
        finding {:repair/id "repair-live-2026-09-07T23:12:22.838749091Z"}
        request (atom nil)]
    (binding [runner/*r16-park-fn* nil]
      (with-redefs [http/post
                    (fn [url opts]
                      (reset! request {:url url
                                       :body (json/parse-string (:body opts) true)})
                      {:status 200
                       :body (json/generate-string
                              {:ok true :id "park-r16" :status "parked"})})]
        (is (= "park-r16"
               (:id (runner/park-r16-stop-line!
                     {:agency-base "http://agency.test"} attempt-id finding))))
        (is (= "http://agency.test/api/alpha/park" (:url @request)))
        (is (= {:agent "war-machine"
                :surface "morning-brief"
                :mode "between-turn"
                :awaiting ["repair-live-2026-09-07T23:12:22.838749091Z"]
                :payload {:node "R16" :lifecycle/stage "parked"
                          :attempt-id attempt-id
                          :repair-id "repair-live-2026-09-07T23:12:22.838749091Z"}}
               (:body @request)))))))

(deftest r16-completion-queues-a-surfacing-discharge
  ;; Same live record pin as the parked-transition test above: run
  ;; 36820e88-3d68-499d-b359-2d8dbe9743de and its verbatim timestamp.
  (let [cohort (retention-cohort "r16-surfacing-success")
        {:keys [result item]}
        (run-token-feature-card-attempt
         cohort (token-loop-exercised-decision) {:real-mission? true})]
    (is (= :grounded-progress (:outcome result))
        "the real increment is grounded progress, not declared closure")
    (is (= :verified
           (get-in result [:checkpoints :build :judgment :validation
                           :reviewer-falsifier-verification :status])))
    (is (= {:node :R16 :stage :surfaced
            :attempt-id (:attempt-id item)
            :outcome (:outcome result)
            :parked-transition nil}
           (:lifecycle/discharge item))
        "the queued discharge preserves the exact close classification and identity"))
  (let [cohort (retention-cohort "r16-surfacing-failed")
        {:keys [result item]}
        (run-token-feature-card-attempt
         cohort (token-loop-exercised-decision)
         {:real-mission? true
          :reviewer-execution {:executed false
                               :tool-events 0
                               :command-events 0}})
        discharge (:lifecycle/discharge item)]
    (is (= :build-failed (:outcome result)))
    (is (= :build-failed (:outcome discharge)))
    (is (= :surfaced (:stage discharge)))
    (is (= (:attempt-id item) (:attempt-id discharge)))
    (is (some? (:parked-transition discharge))
        "a failed close durably parks the surfaced repair finding")))

;; DELETED (flat, SPEC flat-removal H4 2026-09-17):
;; judge-operator-actions-queue-at-the-runner-persistence-boundary — it
;; asserted operator gates queued from the judgement's :operator-actions,
;; a flat-candidate field that can no longer be produced.

;; DELETED (test debts, 2026-12-08):
;; opt-in-judgement-transform-runs-inside-the-selection-phase. It pinned
;; :judgement-transform-fn, a hook into the judge's decision, removed from
;; src in 4b34a46ec and 9ed6072bd; the judge's decision no longer selects.
;; Nothing replaces it and nothing is meant to.

(deftest delivered-commit-cannot-close-without-field-desk-qa
  (let [{:keys [result]}
        (run-feature-card-attempt
         {:want-selection? true
          :author-card feature-card-claim
          :delivery-qa-fn
          (fn [& _]
            (throw (ex-info "Field Desk unavailable" {})))})]
    (is (= :build-failed (:outcome result)))
    (is (= :delivery-qa-gate-failed
           (get-in result [:data :sorry :kind])))
    (is (= :close (get-in result [:data :failure-stage])))))

(deftest provider-capacity-is-a-bounded-infrastructure-retry
  (is (true? (runner/author-infrastructure-failure?
              {:state "failed" :artifact-ref nil :terminal-code "error"
               :terminal-message "The selected model is at capacity"
               :events []})))
  (is (false? (runner/author-infrastructure-failure?
               {:state "failed" :artifact-ref "abc1234" :terminal-code "error"
                :terminal-message "The selected model is at capacity"
                :events []}))
      "an invocation that already bound an artifact is never silently retried"))

(deftest invoke-exception-author-job-is-retried-once
  ;; Replays attempt-043: Agency rejected transcript persistence after tool
  ;; use. The failed job cannot count as work; a fresh dispatch must still
  ;; produce a repository-observed commit before review can proceed.
  ;; invoke-error is the spelling the invoke layer emits TODAY (wm click
  ;; 2026-09-19-1789780157: codex-23 'Exit 1: [No assistant message
  ;; returned]', which the old single-code predicate did not recognize and so
  ;; never retried); invoke-exception is the historical spelling kept for the
  ;; incident record. Both must retry; each is one deftest body below.
  (doseq [code ["invoke-error" "invoke-exception"]]
    (let [cohort (retention-cohort (str "invoke-retry-" code))
          {:keys [result dispatches]}
          (run-token-feature-card-attempt
           cohort (token-loop-exercised-decision)
           {:real-mission? true
            :initial-author-card feature-card-claim
            :cure-card feature-card-claim
            :initial-author-job
            {:job-id "feature-author"
             :state "failed"
             :artifact-ref nil
             :terminal-code code
             :terminal-message "invocation failed below the author contract"
             :events [{:type "failed" :code code}]}})]
      (is (= :grounded-progress (:outcome result)) (str code " retried"))
      (is (= :verified
             (get-in result [:checkpoints :build :judgment :validation
                             :reviewer-falsifier-verification :status])))
      (is (= ["zai-5" "zai-5" "codex-7"] dispatches)
          (str code ": one replacement author is dispatched before independent review"))
      (is (= "feature-author"
             (get-in result [:data :author-job :author-retries 0 :job-id])))))
  ;; A groundedness-gate failure must NOT be retried as infrastructure:
  ;; retrying no-execution-evidence would retry the thing the gate refused.
  (let [{:keys [dispatches]}
        (run-feature-card-attempt
         {:want-selection? true
          :author-card feature-card-claim
          :cure-card feature-card-claim
          :initial-author-job
          {:job-id "gate-author"
           :state "failed"
           :artifact-ref nil
           :terminal-code "no-execution-evidence"
           :events [{:type "failed" :code "no-execution-evidence"}]}})]
    (is (= ["zai-5"] dispatches)
        "no-execution-evidence is terminal, not infrastructure")))

(deftest retry-prompt-and-artifact-gate-share-the-fresh-head
  (let [head-observations (atom ["base-initial" "base-retry"])
        author-prompts (atom [])
        artifact-observer-inputs (atom [])
        findings (atom [])
        result
        (want-run
         (merge
          (isolated-runner-opts)
          {:repair-open-fn (constantly [])
           :trace-fn (constantly "/tmp/retry-repository-binding-trace.edn")
           :construct-fn (fn [_] {:shown [] :policy-holes []})
           :target-repo-fn (fn [& _] "/repo")
           :repo-head-observation-fn
           (fn [repo]
             (let [head (first @head-observations)]
               (swap! head-observations subvec 1)
               {:repo repo :head head :observed-at-ms 1000}))
           :author-artifact-observer-fn
           (fn [repo before author-job]
             (swap! artifact-observer-inputs conj
                    {:repo repo :before before :author-job author-job})
             {:fresh-author? true :repo repo
              :pre-dispatch-head (:head before)
              :observed-head (:head before)
              :text-artifact-ref (:artifact-ref author-job)
              :corroborates? false :disagreement? false :commit nil})
           :dispatch-fn
           (fn [_ agent _caller _target prompt]
             (if (= agent "zai-5")
               (let [n (inc (count @author-prompts))]
                 (swap! author-prompts conj prompt)
                 {:job-id (str "author-" n)})
               {:job-id "unexpected-reviewer"}))
           :poll-fn
           (fn [_ job-id]
             (case job-id
               "author-1" {:job-id job-id :state "failed"
                            :terminal-code "invoke-exception"
                            :artifact-ref nil}
               ;; sha-SHAPED but from the wrong repo: this test is about
               ;; observation failing to validate a claimed commit, not about a
               ;; ref that is not a commit at all (see
               ;; agency-artifact-ref-that-is-not-a-commit-is-typed-malformed).
               "author-2" {:job-id job-id :state "done"
                            :artifact-ref "beefcafe1234567890abcdef1234567890abcdef"}
               {:job-id job-id :state "done"}))
           :repair-system-record-fn
           (fn [finding]
             (swap! findings conj finding)
             (assoc finding :repair/id "repair-retry-binding"))}))]
    (is (= :build-failed (:outcome result)))
    (is (= :artifact-binding-mismatch
           (get-in result [:data :failure-kind])))
    (is (= 2 (count @author-prompts)))
    (is (re-find #"TARGET REPOSITORY BASE HEAD: \"base-initial\""
                 (first @author-prompts)))
    (is (re-find #"TARGET REPOSITORY BASE HEAD: \"base-retry\""
                 (second @author-prompts)))
    (is (= "base-retry"
           (get-in @artifact-observer-inputs [0 :before :head])))
    (is (= :artifact-binding-mismatch
           (:failure-kind (first @findings))))))

(deftest agency-prefix-contract-preserves-a-text-feature-card
  (let [summary (str "FULL_LOOP_FEATURE_CARD: "
                     "{:built \"compact repair\" :want-coverage \"card survives\" "
                     ":matches-intent? true :things-to-try [\"feature id -> card\"]}\n"
                     "FULL_LOOP_AUTHOR: DONE feature123")
        durable-prefix (subs summary 0 (min 200 (count summary)))
        cohort (retention-cohort "agency-prefix-card")
        decision (token-loop-exercised-decision)
        {:keys [result item]}
        (run-token-feature-card-attempt
         cohort decision {:real-mission? true :author-summary durable-prefix})]
    (is (<= (count (first (str/split-lines summary))) 200))
    (is (= :complete (:status (loop-node-exercise/receipt decision))))
    (is (= :grounded-progress (:outcome result)))
    (is (= "compact repair" (get-in item [:feature-card :built])))
    (is (= ["feature id -> card"]
           (get-in item [:feature-card :things-to-try])))))

(deftest newline-squashed-agency-prefix-still-yields-the-card
  ;; Observed on attempt-026: the durable prefix replaced the author's newline
  ;; with a space, leaving trailing prose ON the card line. The parser must
  ;; read the one EDN form and ignore what follows.
  (let [author-response
        (str "FULL_LOOP_FEATURE_CARD: "
             "{:built \"Durable compact author-card contract\" "
             ":want-coverage \"Cards survive Agency prefix\" "
             ":matches-intent? true "
             ":things-to-try [\"runner tests -> green\"]} "
             "Repaired the Agency 200-character prefix contract and added "
             "regression coverage for the full-loop runner.")
        squashed (subs author-response 0 200)
        cohort (retention-cohort "agency-squashed-prefix-card")
        decision (token-loop-exercised-decision)
        {:keys [result item]}
        (run-token-feature-card-attempt
         cohort decision {:real-mission? true :author-summary squashed})]
    (is (= 200 (count squashed)))
    (is (str/ends-with? squashed "Repaired the Agency "))
    (is (= :complete (:status (loop-node-exercise/receipt decision))))
    (is (= :grounded-progress (:outcome result)))
    (is (= "Durable compact author-card contract"
           (get-in item [:feature-card :built])))
    (is (= ["runner tests -> green"]
           (get-in item [:feature-card :things-to-try])))))

(deftest feature-card-validation-rejects-the-attempt-024-shape
  ;; attempt-024 used a large nested map as :built. Besides being a poor
  ;; replayable claim, it pushed the closing brace outside Agency's durable
  ;; prefix. Both the structured and text forms now fail with typed reasons.
  (let [nested {:built {:commit "abc" :feature :witness-bearing-edges}
                :want-coverage "cross-mission witnesses"
                :matches-intent? true
                :things-to-try ["runner tests -> green"]}
        truncated (str "FULL_LOOP_FEATURE_CARD: "
                       "{:built \"compact\" :want-coverage \""
                       (apply str (repeat 180 "x")))]
    (is (= :built-must-be-a-nonblank-string
           (:reason (#'runner/feature-card-validation
                     {:feature-card nested}))))
    (is (= :truncated-or-over-durable-limit
           (:reason (#'runner/feature-card-validation
                     {:result-summary truncated}))))))

(deftest complete-durable-result-cures-summary-truncation
  ;; attempt-051 (2026-07-25): the author's valid card exceeded the 220-char
  ;; whitespace-collapsed :result-summary window, and the cure reply put
  ;; prose before the marker. Agency durably stores and serves the complete
  ;; reply in :result; the parser now falls back to a line-anchored search
  ;; there before reporting a typed failure.
  (let [card-line (str "FULL_LOOP_FEATURE_CARD: "
                       "{:built \"cohort stopping-rule exception now returns "
                       ":cohort-complete instead of a spurious repair obligation\" "
                       ":want-coverage \"stopping rule fires without depositing "
                       "a repair obligation or morning-brief item\" "
                       ":matches-intent? true "
                       ":things-to-try [\"exhaust cohort -> :cohort-complete\"]}")
        truncated-summary (subs card-line 0 200)]
    (testing "verbose-but-valid card recovered from :result despite summary truncation"
      (let [{:keys [card source]}
            (#'runner/feature-card-validation
             {:result-summary truncated-summary
              :result (str card-line "\nFULL_LOOP_AUTHOR: DONE e8b24fa")})]
        (is (some? card))
        (is (= :result source))
        (is (str/starts-with? (:built card) "cohort stopping-rule"))))
    (testing "cure-shaped reply with prose before a line-anchored marker"
      (let [{:keys [card source]}
            (#'runner/feature-card-validation
             {:result-summary "The commit is already valid. Re-emitting a shorter card:"
              :result (str "The commit is already valid. Re-emitting a shorter card:\n"
                           card-line "\nFULL_LOOP_AUTHOR: DONE e8b24fa")})]
        (is (some? card))
        (is (= :result source))))
    (testing "a marker quoted mid-sentence is not line-anchored and does not match"
      (is (= :marker-not-at-durable-prefix
             (:reason (#'runner/feature-card-validation
                       {:result-summary "prose only"
                        :result (str "the validator looks for "
                                     "FULL_LOOP_FEATURE_CARD: {:built \"x\"} "
                                     "in the reply")})))))))

(deftest feature-card-validation-requires-replayable-observations
  (let [bad-step (assoc feature-card-claim
                        :things-to-try ["run the runner tests"])
        blank-command (assoc feature-card-claim
                             :things-to-try [" -> tests pass"])
        blank-observation (assoc feature-card-claim
                                 :things-to-try ["run tests -> "])
        empty-steps (assoc feature-card-claim :things-to-try [])]
    (is (= :things-to-try-must-be-observation-shaped
           (:reason (#'runner/feature-card-validation
                     {:feature-card bad-step}))))
    (is (= :things-to-try-must-be-observation-shaped
           (:reason (#'runner/feature-card-validation
                     {:feature-card blank-command}))))
    (is (= :things-to-try-must-be-observation-shaped
           (:reason (#'runner/feature-card-validation
                     {:feature-card blank-observation}))))
    (is (= :things-to-try-must-be-nonempty
           (:reason (#'runner/feature-card-validation
                     {:feature-card empty-steps}))))))

(deftest text-feature-card-must-be-the-durable-response-prefix
  (let [card (str "FULL_LOOP_FEATURE_CARD: "
                  "{:built \"prefix authority\" :want-coverage \"no echoes\" "
                  ":matches-intent? true :things-to-try [\"tests -> green\"]}")]
    (is (= :marker-not-at-durable-prefix
           (:reason (#'runner/feature-card-validation
                     {:result-summary (str "Completed work. " card)}))))
    (is (= :missing-marker
           (:reason (#'runner/feature-card-validation
                     {:terminal-message card}))))
    (is (= :missing-marker
           (:reason (#'runner/feature-card-validation
                     {:events [{:type "done" :text card}]}))))))

(deftest attempt-051-verbose-card-grounds-without-a-cure-bounce
  ;; Successor validation for repair-attempt-051-feature-card-missing-or-invalid:
  ;; replay the failing author-job shape end to end — a valid card whose closing
  ;; brace fell past the 200-char summary window, with the complete reply
  ;; durable in :result. The attempt must ground without burning a cure bounce.
  (let [card-line (str "FULL_LOOP_FEATURE_CARD: "
                       "{:built \"cohort stopping-rule exception now returns "
                       ":cohort-complete instead of a spurious repair obligation\" "
                       ":want-coverage \"stopping rule fires without depositing a "
                       "repair obligation or morning-brief item\" "
                       ":matches-intent? true "
                       ":things-to-try [\"exhaust cohort -> :cohort-complete\"]}")
        reply (str card-line "\nFULL_LOOP_AUTHOR: DONE feature123")
        cohort (retention-cohort "attempt-051-verbose-card")
        decision (token-loop-exercised-decision)
        {:keys [result item dispatches]}
        (run-token-feature-card-attempt
         cohort decision
         {:real-mission? true
          :author-summary (subs reply 0 200)
          :author-result reply})]
    (is (= :complete (:status (loop-node-exercise/receipt decision))))
    (is (= :grounded-progress (:outcome result)))
    (is (empty? (get-in result [:data :build-retries])))
    ;; Author dispatched once, reviewer once — no cure dispatch.
    (is (= ["zai-5" "codex-7"] dispatches))
    (let [review-job (get-in result [:data :review-job])
          grounded-commit (get-in result [:data :witness :commit])]
      (is (string? (get-in review-job [:request :prompt])))
      (is (empty? (tripwire/evaluate-wire
                   :T5 {:grounded-commit grounded-commit
                        :cohort? true
                        :reviewer-job review-job}))))
    (is (str/starts-with? (get-in item [:feature-card :built])
                          "cohort stopping-rule"))))

(deftest t5-refuses-copied-or-missing-review-prompt
  (let [sha "0123456789abcdef"
        observation {:grounded-commit sha :cohort? true}]
    (doseq [reviewer-job [{:job-id "review-copy"
                           :request {:prompt "Review fedcba9876543210"}}
                          {:job-id "review-missing"}]]
      (is (= [{:kind :review-grounding-commit-mismatch
               :grounded-commit sha
               :review-job-id (:job-id reviewer-job)
               :prompt-present? (boolean (get-in reviewer-job [:request :prompt]))}]
             (tripwire/evaluate-wire
              :T5 (assoc observation :reviewer-job reviewer-job)))))))

(deftest dispatched-review-prompt-survives-a-truncated-agency-event
  ;; Live run 2026-12-16-84176cf2: Agency retained only the first 1511 prompt
  ;; characters and ended the event in `…[trimmed]`. T5 then could not see the
  ;; amendment SHA even though it was in the actual re-review dispatch.
  (let [sha "5d453887cfa04ca08016148c68aa8b58c65e4e02"
        full-prompt (str "large construction ... AMENDMENT COMMIT: " sha)
        job {:job-id "review-live-shape"
             :events [{:type "prompt" :text "large construction …[trimmed]"}]}
        retained (#'runner/bind-dispatched-prompt job full-prompt)]
    (is (= full-prompt (:prompt retained)))
    (is (= 64 (count (:prompt-sha256 retained))))
    (is (empty? (tripwire/evaluate-wire
                 :T5 {:grounded-commit sha :cohort? true
                      :reviewer-job retained})))))

(deftest cure-claiming-an-unresolvable-commit-fails-closed
  ;; A cure turn that claims a NEW commit the runner cannot resolve to any
  ;; repository must not be accepted: new-repo/new-files used to fall back to
  ;; the PRIOR file list, so a card-only validation would declare the bounce
  ;; cured and bind the phantom sha downstream. The bounce is rejected
  ;; wholesale and retries exhaust fail-closed on the original failure.
  (let [good-card (str "FULL_LOOP_FEATURE_CARD: "
                       "{:built \"cure\" :want-coverage \"bound\" "
                       ":matches-intent? true :things-to-try [\"a -> b\"]}")
        cure-prompts (atom [])
        opts {:build-cure-retries 1
              :phase-log (str (System/getProperty "java.io.tmpdir")
                              "/cure-unresolved-test-phase.log")
              :dispatch-fn (fn [_ _ _ _ prompt]
                             (swap! cure-prompts conj prompt)
                             {:job-id "cure-1"})
              :poll-fn (fn [_ _] {:job-id "cure-1" :state "done"
                                  :artifact-ref "deadbee1234567890abcdef1234567890abcdef1"
                                  :result-summary
                                  (str good-card
                                       "\nFULL_LOOP_AUTHOR: DONE deadbee1234567890abcdef1234567890abcdef1")})
              :resolve-build-fn (fn [_] nil)}
        thrown (try
                 (#'runner/build-cure-loop
                  opts {} "author-x" (atom 0)
                  "target-x" "orig123" "/repo" ["src/x.clj"]
                  {:job-id "author-1" :state "done"
                   :result-summary "FULL_LOOP_AUTHOR: DONE orig123"
                   :events [{:type "text" :text "narrated event prose"}]}
                  false
                  {:repo "/repo" :pre-dispatch-head "base"})
                 nil
                 (catch clojure.lang.ExceptionInfo e (ex-data e)))]
    (is (some? thrown))
    (is (= :feature-card-missing-or-invalid (:failure-kind thrown)))
    (is (= "orig123" (:commit thrown))
        "the phantom sha must not replace the original commit in the failure")
    (is (= false (get-in thrown [:build-retries 0 :cured?])))
    (is (= :cure-commit-unresolved
           (get-in thrown [:build-retries 0 :cure-rejected])))
    (is (= "deadbee1234567890abcdef1234567890abcdef1" (get-in thrown [:build-retries 0 :claimed-commit])))
    ;; The cure prompt quotes the actual durable prefix, not job-text: event
    ;; narration must not be presented as what Agency preserved.
    (is (str/includes? (first @cure-prompts)
                       (pr-str "FULL_LOOP_AUTHOR: DONE orig123")))
    (is (not (str/includes? (first @cure-prompts) "narrated event prose")))
    (is (str/includes? (first @cure-prompts) "no prose before it"))))

(deftest fresh-author-cure-rebinds-against-a-fresh-pre-cure-snapshot
  ;; Review finding on the cure loop: the first implementation passed the
  ;; original binding's bare :pre-dispatch-head sha where fresh-artifact-binding
  ;; expects a {:head :observed-at-ms} snapshot, silently degrading cured
  ;; commits to narrated artifact-refs. Pin the repaired contract: a FRESH
  ;; snapshot is taken before the cure dispatch, handed to the observer, and
  ;; the returned binding (not the stale one) rides the cured author-job.
  (let [observer-calls (atom [])
        good-card (str "FULL_LOOP_FEATURE_CARD: "
                       "{:built \"cure\" :want-coverage \"bound\" "
                       ":matches-intent? true :things-to-try [\"a -> b\"]}")
        opts {:build-cure-retries 1
              :phase-log (str (System/getProperty "java.io.tmpdir")
                              "/cure-rebind-test-phase.log")
              :repo-head-observation-fn
              (fn [repo] {:repo repo :head "fresh-head" :observed-at-ms 42})
              :author-artifact-observer-fn
              (fn [repo before job]
                (swap! observer-calls conj {:repo repo :before before :job job})
                {:fresh-author? true :repo repo :commit "cured123"})
              :dispatch-fn (fn [& _] {:job-id "cure-1"})
              :poll-fn (fn [_ _] {:job-id "cure-1" :state "done"
                                  :artifact-ref "cured123"
                                  :result-summary
                                  (str good-card "\nFULL_LOOP_AUTHOR: DONE cured123")})
              :resolve-build-fn (fn [_] {:repo "/repo" :files ["src/x.clj"]})}
        result (#'runner/build-cure-loop
                opts {} "author-x" (atom 0)
                "target-x" "orig123" "/repo" ["src/x.clj"]
                {:job-id "author-1" :state "done"
                 :result-summary "FULL_LOOP_AUTHOR: DONE orig123"}
                true
                {:repo "/repo" :pre-dispatch-head "stale-sha"})]
    (is (= 1 (count @observer-calls)))
    (is (= {:repo "/repo" :head "fresh-head" :observed-at-ms 42}
           (select-keys (:before (first @observer-calls))
                        [:repo :head :observed-at-ms]))
        "the observer must receive a fresh snapshot map, never the stale sha")
    (is (= "cured123" (:commit result)))
    (is (= "cured123" (get-in result [:author-job :repo-observed-artifact-ref])))
    (is (= "cured123" (get-in result [:author-job :artifact-binding :commit]))
        "the cured author-job carries the NEW binding, not the stale one")
    (is (true? (get-in result [:build-retries 0 :cured?])))))

(deftest repair-author-prompt-references-recursive-history
  ;; Production shape: an old finding nests an earlier finding in its
  ;; selected action, plus a large checkpoint backtrace. Sending it verbatim
  ;; exceeded the CLI's 1,048,576-character input limit on 2026-09-19.
  (let [contract {:requires [:distinct-repair-commit :independent-review
                            :grounded-repair :distinct-production-shaped-successor]
                  :artifact-shape :code-commit}
        history {:backtrace {:checkpoints (apply str (repeat 1100000 "x"))}}
        mission {:repair/id "repair-prompt-test" :repair/class :machine-failure
                 :failure-stage :build-resolution :discharge-contract contract
                 :selected-entry {:action {:repair-obligation history}}
                 :backtrace history}
        prompt (#'runner/author-prompt
                {:author "author" :reviewer "reviewer"
                 :target-repository "/repo" :target-repository-head "base123"}
                (:repair/id mission) mission {} [mission])
        record-text (second (re-find #"MISSION RECORD: ([^\n]+)" prompt))
        projected (edn/read-string record-text)]
    (is (< (count prompt) 20000))
    (is (= contract (:discharge-contract projected)))
    (is (= :build-resolution (:failure-stage projected)))
    (is (str/includes? prompt
                       (str (io/file repair/default-root "findings"
                                     "repair-prompt-test.edn"))))
    (is (str/includes? prompt "Read the full finding"))))

(deftest author-contract-names-the-durable-feature-card-boundary
  (let [prompt (#'runner/author-prompt
                {:author "author" :reviewer "reviewer"
                 :target-repository "/repo" :target-repository-head "base123"}
                "target" {:id "target"} {} [])]
    (is (re-find #"BEGIN your response with one compact" prompt))
    (is (re-find #"at most 200 characters" prompt))
    (is (re-find #"closing brace is inside the 200-character limit" prompt))))

(deftest author-prompt-names-only-selected-token-surprises
  (let [root (.toFile (Files/createTempDirectory
                       "author-surprises-" (make-array FileAttribute 0)))
        empty-root (.toFile (Files/createTempDirectory
                             "author-surprises-empty-" (make-array FileAttribute 0)))
        file (io/file root "cohort" "attempt-001" "retained" "surprises.edn")
        action {:target "M-selected"
                :precedence [{:id :selected-pattern
                              :produces #{["M-selected" :selected-token]}}]}
        construction {:selected-action action}
        opts {:author "author" :reviewer "reviewer"
              :target-repository "/repo" :target-repository-head "base123"}
        matching {:schema :wm/surprise-v1 :surprise/id "surprise-matching"
                  :token ["M-selected" :selected-token] :model-part :B-effect}
        other {:schema :wm/surprise-v1 :surprise/id "surprise-other"
               :token ["M-selected" :different-token] :model-part :D-prediction}]
    (try
      (io/make-parents file)
      (spit file (pr-str [matching other]))
      (let [baseline (#'runner/author-prompt opts "M-selected" {:id "M-selected"}
                                             construction [])
            no-match (#'runner/author-prompt (assoc opts :surprise-root
                                                    (.getAbsolutePath empty-root))
                                             "M-selected" {:id "M-selected"}
                                             construction [])
            matched (#'runner/author-prompt (assoc opts :surprise-root
                                                   (.getAbsolutePath root))
                                            "M-selected" {:id "M-selected"}
                                            construction [])
            unreadable (#'runner/author-prompt
                        (assoc opts :surprise-root
                               (str (io/file root "does-not-exist")))
                        "M-selected" {:id "M-selected"} construction [])]
        (is (= baseline no-match))
        (is (str/includes? matched
                           (str "RECORDED SURPRISE: surprise-matching token "
                                "[\"M-selected\" :selected-token] kind :B-effect.")))
        (is (str/includes? matched "trailer line:\nSurprise: surprise-matching\n"))
        (is (not (str/includes? matched "surprise-other")))
        (is (str/includes? unreadable
                           ":kind :surprise-store-unreadable")))
      (finally
        (doseq [dir [root empty-root]
                child (reverse (file-seq dir))]
          (io/delete-file child true))))))

(deftest prompts-name-role-specific-limb-evidence-deposits
  (let [dir "/tmp/cohort/attempt-001/evidence"
        opts {:author "author" :reviewer "reviewer"
              :target-repository "/repo" :target-repository-head "base123"
              :attempt-evidence-dir dir}
        author (#'runner/author-prompt opts "target" {:id "target"} {} [])
        reviewer (#'runner/reviewer-prompt opts "target" {} "/repo" "abc123"
                  {:job-id "author-job"} [])
        revision-author (#'runner/revision-author-prompt
                         "author" "reviewer" dir "/repo" "base123"
                         "target" {} ["abc123"]
                         "requested changes")
        revision-reviewer (#'runner/revision-reviewer-prompt
                           opts "target" {} "/repo" "abc123" "def456"
                           {:job-id "revision-author"}
                           {:job-id "initial-review" :result "finding"} [])]
    (doseq [prompt [author reviewer revision-author revision-reviewer]]
      (is (str/includes? prompt dir))
      (is (re-find #"flat one-form EDN files only" prompt))
      (is (re-find #"invalid deposit refuses the whole close" prompt)))
    (doseq [prompt [author revision-author]]
      (is (re-find #":wm/limb-receipt-v1" prompt))
      (is (re-find #":wm/entity-revision-pair-v1" prompt))
      (is (re-find #"stdout/stderr bytes to flat companion files" prompt))
      (is (not (re-find #":wm/target-standing-decision-v1" prompt))))
    (doseq [prompt [reviewer revision-reviewer]]
      (is (re-find #":wm/target-standing-decision-v1" prompt))
      (is (re-find #":explanation-min-characters 80" prompt))
      (is (re-find #":decider-differs-from-author true" prompt))
      ;; The shared preamble names :wm/limb-receipt-v1 for every role
      ;; (7eefd0037); what only the author is given is the receipt's key list.
      (is (not (str/includes? prompt ":wm/limb-receipt-v1 keys ["))
          "the reviewer prompt does not contain the author's receipt key list"))))

(deftest author-contract-binds-work-to-the-observed-target-repository
  (let [prompt (#'runner/author-prompt
                {:author "author" :reviewer "reviewer"
                 :target-repository "/home/joe/code/futon2"
                 :target-repository-head "base123"
                 :repository-plan
                 {:allowed [{:repo "/home/joe/code/futon2" :base-head "base123"}
                            {:repo "/home/joe/code/futon3c" :base-head "base456"}]
                  :digest "plan-digest"}}
                "repair-artifact-binding"
                {:selected-entry
                 {:action
                  {:mission-path
                   "/home/joe/code/futon5a/holes/missions/M-learning-loop.md"}}}
                {} [])]
    (is (re-find #"TARGET REPOSITORY: \"/home/joe/code/futon2\"" prompt))
    (is (re-find #"TARGET REPOSITORY BASE HEAD: \"base123\"" prompt))
    (is (re-find #"\"/home/joe/code/futon3c\" @ \"base456\"" prompt)
        "every planned repository is listed with its runner-observed base")
    (is (re-find #"no repository outside it" prompt))
    (is (re-find #"FULL_LOOP_ARTIFACTS: \[" prompt))
    (is (not (re-find #"only in TARGET REPOSITORY" prompt)))))

(deftest revision-contract-names-the-bound-repository
  ;; Planted regression, run 2026-11-04-880b97dd (repair
  ;; wm-click-loop-repair-1a8bdbe5): the revision prompt said only "the
  ;; existing repository" and never restated round 1's artifact contract, so
  ;; the revision author committed the amendment in futon4 on the reviewer's
  ;; "commit in futon4" directive and the run stopped at :revision-build with
  ;; :artifact-ref-unresolved.
  (let [prompt (#'runner/revision-author-prompt
                "author" "reviewer" "/tmp/attempt-001/evidence"
                "/home/joe/code/futon2" "fbe2d376e47a097a7b5e6cc0737ef3f092459391"
                "T-arxana-direct-reads" {}
                ["fbe2d376e47a097a7b5e6cc0737ef3f092459391"]
                "FULL_LOOP_REVIEW: REQUEST_CHANGES the ticket status line is stale; "
                "commit in futon4, or wherever the ticket is canonically edited.")]
    (is (re-find #"TARGET REPOSITORY: \"/home/joe/code/futon2\"" prompt))
    (is (re-find #"TARGET REPOSITORY BASE HEAD: \"fbe2d376e47a097a7b5e6cc0737ef3f092459391\"" prompt))
    (is (re-find #"same repository as your prior commits" prompt))
    (is (re-find #"a commit in any other repository" prompt))
    ;; The reviewer's verbatim findings stay verbatim, but the contract must
    ;; say they never move the artifact binding.
    (is (re-find #"even when the\s+reviewer's findings name that location" prompt))
    (is (re-find #"artifact-binding mismatch" prompt))
    (is (re-find #"make no\s+commit and REFUSE" prompt))))

(deftest grounded-author-feature-card-is-persisted-and-rendered
  (let [cohort (retention-cohort "grounded-author-feature-card")
        decision (token-loop-exercised-decision)
        {:keys [result item fold-file proof-file rendered-feature-acceptance]}
        (run-token-feature-card-attempt
         cohort decision {:artifacts? true :real-mission? true})
        rendered rendered-feature-acceptance
        absent-artifacts
        (:item (run-feature-card-attempt {:author-card feature-card-claim}))]
    (is (= :complete (:status (loop-node-exercise/receipt decision))))
    (is (= :grounded-progress (:outcome result)))
    (is (= (.getPath fold-file) (get-in item [:feature-card :fold-ref])))
    (is (= (.getPath proof-file) (get-in item [:feature-card :proof-ref])))
    (is (= "Replay steps verified."
           (get-in item [:feature-card :reviewer-note])))
    (is (re-find #"4. THE SORRY / PROOF-HOLE[\s\S]*Want coverage:" rendered))
    (is (re-find #"5. WIRING DIAGRAM[\s\S]*Fold:" rendered))
    (is (re-find #"7. THE FEATURE[\s\S]*Build-time feature cards" rendered))
    (is (re-find #"8. THINGS TO TRY[\s\S]*full-loop-runner-test" rendered))
    (is (nil? (get-in absent-artifacts [:feature-card :fold-ref])))
    (is (nil? (get-in absent-artifacts [:feature-card :proof-ref])))))

(deftest grounded-attempt-without-author-card-is-an-incomplete-deliverable
  (let [{:keys [result item]} (run-feature-card-attempt {:want-selection? true})]
    (is (= :build-failed (:outcome result)))
    (is (= :feature-card-missing-or-invalid
           (get-in result [:data :failure-kind])))
    (is (= "feature123" (:commit item)))
    (is (nil? (:feature-card item)))
    (is (= :partial-authored (get-in item [:achievement :tier])))))

(deftest approving-code-review-without-execution-evidence-is-rejected
  (let [{:keys [result item]}
        (run-feature-card-attempt
         {:want-selection? true
          :author-card feature-card-claim
          :reviewer-execution {:executed false :tool-events 0 :command-events 0}})
        gate (get-in result [:checkpoints :build :judgment :validation
                             :review-gate])]
    (is (= :build-failed (:outcome result)))
    (is (= :review-execution-evidence-missing
           (get-in result [:data :failure-kind])))
    (is (false? (:passed? gate)))
    (is (false? (get-in result [:checkpoints :build :judgment :validation
                                :approved?])))
    (is (= :review-execution-evidence-missing
           (get-in item [:failure :kind])))))

(deftest opt-in-review-evidence-correction-rechecks-the-same-gate
  ;; This fixture's `feature123` is deliberately not a Git artifact and cannot
  ;; supply mission-standing or revision-authority evidence.  The claim here is
  ;; only that the bounded correction rechecks the same review gate; keep the
  ;; unrelated machine-falsifier continuation out of that dispatch count.
  (let [falsifier-calls (atom 0)
        {:keys [result dispatches dispatch-requests]}
        (with-redefs [reviewer-falsifier/verify
                      (fn [_candidate _inputs]
                        (swap! falsifier-calls inc)
                        {:status :verified :receipt/id "correction-scope-passes"})]
          (run-feature-card-attempt
           {:want-selection? true
            :author-card feature-card-claim
            :review-evidence-corrections 1
            :reviewer-execution {:executed false :tool-events 0 :command-events 0}
            :reviewer-correction-execution successful-execution}))
        validation (get-in result [:checkpoints :build :judgment :validation])
        correction (first (:review-evidence-corrections validation))]
    (is (pos? @falsifier-calls) "the later falsifier seam is still exercised")
    (is (= :verified (get-in validation [:reviewer-falsifier-verification :status])))
    (is (not= :review-execution-evidence-missing
              (get-in result [:data :failure-kind]))
        "the corrected job passes this gate and the same round continues")
    (is (= ["zai-5" "codex-7" "codex-7"] dispatches))
    (is (= 1 (count (filter #(= "zai-5" %) dispatches)))
        "author work is not repeated")
    (is (= :corrected (:status correction)))
    (is (= :review-execution-evidence-missing
           (get-in correction [:original :gate :failure-kind])))
    (is (true? (get-in correction [:corrected :gate :passed?])))
    (is (= "feature-review" (get-in correction [:original :job :job-id])))
    (is (= "feature-review-correction"
           (get-in correction [:corrected :job :job-id])))
    (is (str/includes?
         (get-in dispatch-requests ["feature-review-correction" :prompt])
         "EXACT GATE FINDING"))))

(deftest review-evidence-correction-is-bounded-and-fails-closed
  (testing "still missing evidence exhausts without another dispatch"
    (let [{:keys [result dispatches]}
          (run-feature-card-attempt
           {:want-selection? true
            :author-card feature-card-claim
            :review-evidence-corrections 1
            :reviewer-execution {:executed false :tool-events 0 :command-events 0}
            :reviewer-correction-execution
            {:executed false :tool-events 0 :command-events 0}})
          correction (get-in result [:data :error-data
                                     :review-evidence-corrections 0])]
      (is (= :build-failed (:outcome result)))
      (is (= :review-execution-evidence-missing
             (get-in result [:data :failure-kind])))
      (is (= :exhausted (:status correction)))
      (is (= 3 (count dispatches)))))
  (testing "wrong reviewer provenance refuses explicitly"
    (let [{:keys [result dispatches]}
          (run-feature-card-attempt
           {:want-selection? true
            :author-card feature-card-claim
            :review-evidence-corrections 1
            :reviewer-execution {:executed false :tool-events 0 :command-events 0}
            :reviewer-correction-agent "wrong-seat"})]
      (is (= :build-failed (:outcome result)))
      (is (= :review-evidence-correction-refused
             (get-in result [:data :failure-kind])))
      (is (= :reply-provenance-mismatch
             (get-in result [:data :error-data
                             :review-evidence-correction :reason])))
      (is (= 3 (count dispatches)))))
  (testing "artifact movement after dispatch refuses explicitly"
    (let [observations (atom ["feature123" "feature123" "changed456"])
          {:keys [result]}
          (run-feature-card-attempt
           {:want-selection? true
            :author-card feature-card-claim
            :review-evidence-corrections 1
            :reviewer-execution {:executed false :tool-events 0 :command-events 0}
            :runner-options
            {:repo-head-observation-fn
             (fn [_]
               (let [head (first @observations)]
                 (swap! observations subvec 1)
                 {:head head :observed-at-ms 0}))}})]
      (is (= :build-failed (:outcome result)))
      (is (= :artifact-revision-changed
             (get-in result [:data :error-data
                             :review-evidence-correction :reason])))))
  (testing "cancelled correction preserves cancellation semantics and record"
    (let [{:keys [result]}
          (run-feature-card-attempt
           {:want-selection? true
            :author-card feature-card-claim
            :review-evidence-corrections 1
            :reviewer-execution {:executed false :tool-events 0 :command-events 0}
            :reviewer-correction-state "cancelled"})]
      (is (= :cancelled (:outcome result)))
      (is (= :operator-cancelled (get-in result [:data :failure-kind])))
      (is (= :cancelled
             (get-in result [:data :error-data
                             :review-evidence-correction :status]))))))

(deftest review-evidence-correction-is-opt-in-and-pre-falsifier-only
  (testing "default zero and an already passing gate dispatch nothing extra"
    (doseq [options [{:isolate-modified-runner? true
                      :reviewer-execution
                      {:executed false :tool-events 0 :command-events 0}}
                     {:review-evidence-corrections 1
                      :reviewer-execution successful-execution}]]
      (let [falsifier-calls (atom 0)
            {:keys [result dispatches]}
            (with-redefs [reviewer-falsifier/verify
                          (fn [_candidate _inputs]
                            (swap! falsifier-calls inc)
                            {:status :verified
                             :receipt/id "correction-boundary-passes"})]
              (run-feature-card-attempt
               (merge {:want-selection? true :author-card feature-card-claim} options)))
            validation (get-in result [:checkpoints :build :judgment :validation])]
        (is (pos? @falsifier-calls) "the later falsifier seam is still exercised")
        (is (= :verified
               (get-in validation [:reviewer-falsifier-verification :status])))
        (is (= ["zai-5" "codex-7"] dispatches)))))
  (testing "post-review mechanical falsifier failure cannot dispatch correction"
    (let [{:keys [result dispatches]}
          (run-feature-card-attempt
           {:want-selection? true
            :author-card feature-card-claim
            :review-evidence-corrections 1
            ;; This subcase isolates the correction boundary: the deliberately
            ;; wrong prediction must reach the real falsifier and close there,
            ;; not enter the independently tested falsifier-revision feature.
            :runner-options {:revision-rounds 0}
            :judgement-transform-fn
            (fn [j]
              (assoc-in j [:token-outcome-prediction :tokens]
                        [{:identity ["wrong-target" :wrong-token]
                          :predicted true}]))})]
      (is (= :build-failed (:outcome result)))
      (is (= :reviewer-falsifier-failed
             (get-in result [:data :failure-kind])))
      (is (= ["zai-5" "codex-7"] dispatches)))))

(deftest review-evidence-correction-debugger-replay-does-not-redispatch
  (let [dispatches (atom 0)
        opts {:review-evidence-corrections 1
              :repo-head-observation-fn
              (fn [_] {:head "feature123" :observed-at-ms 0})
              :dispatch-fn
              (fn [& _]
                (swap! dispatches inc)
                (throw (ex-info "synthetic transport ambiguity"
                                {:kind :transport-failure})))}
        replaying-run-phase
        (fn [_ _ phase f & _]
          (if (= :review-evidence-correction-dispatch phase)
            (do (try (f) (catch Throwable _ nil))
                (f))
            (f)))
        thrown
        (with-redefs-fn
          {#'runner/run-phase! replaying-run-phase}
          #(try
             (#'runner/review-evidence-correction-loop
              opts {} "codex-7" "zai-5" (atom 0)
              "M-selected" "/repo" "feature123" ["src/feature.clj"]
              {:repo "/repo" :commit "feature123"
               :observed-head "feature123" :pre-dispatch-head "base"
               :corroborates? true}
              {:job-id "review-1" :agent-id "codex-7" :state "done"}
              {:passed? false
               :failure-kind :review-execution-evidence-missing})
             nil
             (catch Throwable t t)))]
    (is (= "synthetic transport ambiguity" (ex-message thrown)))
    (is (= 1 @dispatches)
        "a same-thunk run-phase replay rethrows the retained result without resending")))

(defn- correction-boundary-result
  [allowance corrected-job]
  (let [dispatches (atom 0)
        opts {:review-evidence-corrections allowance
              :repo-head-observation-fn (fn [_] {:head "feature123"})
              :dispatch-fn (fn [& _]
                             (swap! dispatches inc)
                             {:job-id "correction-1"})
              :poll-fn (fn [& _] corrected-job)}]
    {:dispatches dispatches
     :result
     (with-redefs-fn
       {#'runner/run-phase! (fn [_ _ _ thunk & _] (thunk))}
       #(try
          (#'runner/review-evidence-correction-loop
           opts {} "codex-7" "zai-5" (atom 0) "M-selected" "/repo"
           "feature123" ["src/feature.clj"]
           {:repo "/repo" :commit "feature123" :observed-head "feature123"
            :pre-dispatch-head "base" :corroborates? true}
           {:job-id "review-1" :agent-id "codex-7" :state "done"
            :execution {:executed false :tool-events 0 :command-events 0}}
           {:passed? false :failure-kind :review-execution-evidence-missing})
          (catch Throwable t t)))}))

(deftest review-evidence-correction-validates-raw-allowance
  (doseq [allowance [0.5 "1"]]
    (let [{:keys [result dispatches]}
          (correction-boundary-result allowance {})]
      (is (= :review-evidence-correction-config-invalid
             (:failure-kind (ex-data result))))
      (is (= allowance (:review-evidence-corrections (ex-data result))))
      (is (zero? @dispatches)))))

(deftest review-evidence-correction-retains-malformed-reply-before-checking
  (testing "correct seat malformed execution is a typed retained refusal"
    (let [{:keys [result dispatches]}
          (correction-boundary-result
           1 {:job-id "correction-1" :agent-id "codex-7" :state "done"
              :execution {:executed true :tool-events "malformed"}})
          correction (:review-evidence-correction (ex-data result))]
      (is (= :review-evidence-correction-refused (:failure-kind (ex-data result))))
      (is (= :corrected-review-evidence-malformed (:reason correction)))
      (is (= "correction-1" (get-in correction [:corrected :job :job-id])))
      (is (= "java.lang.ClassCastException"
             (get-in correction [:checker-error :class])))
      (is (= 1 @dispatches))))
  (testing "wrong seat is rejected before malformed evidence is evaluated"
    (let [{:keys [result]}
          (correction-boundary-result
           1 {:job-id "correction-1" :agent-id "wrong-seat" :state "done"
              :execution {:executed true :tool-events "malformed"}})]
      (is (= :reply-provenance-mismatch
             (get-in (ex-data result) [:review-evidence-correction :reason])))))
  (testing "cancelled malformed payload preserves cancellation"
    (let [{:keys [result]}
          (correction-boundary-result
           1 {:job-id "correction-1" :agent-id "codex-7" :state "cancelled"
              :execution {:executed true :tool-events "malformed"}})]
      (is (= :operator-cancelled (:failure-kind (ex-data result))))
      (is (= :cancelled
             (get-in (ex-data result) [:review-evidence-correction :status]))))))

(deftest retained-25e24-mechanical-failure-is-outside-review-correction
  (let [resource (io/resource "resources/wm/retained-25e24-review-correction-scope.edn")
        bytes (with-open [in (io/input-stream resource)] (.readAllBytes in))
        projection (edn/read-string (String. bytes "UTF-8"))
        fixture-sha (let [digest (.digest
                                  (java.security.MessageDigest/getInstance "SHA-256")
                                  bytes)]
                      (apply str (map #(format "%02x" %) digest)))
        failures (:observed-failures projection)]
    (is (= "5556f2d9c2043f926c40c04e154ed7b505dc080bfd8b9b7bd1242a23ddf33e82"
           fixture-sha)
        "the repository fixture is byte-identical to the retained projection")
    (is (= "25e24e8b" (:run-prefix projection)))
    (is (= [{:selected-want-hole-count 6 :pattern-done-count 2}
            {:measurements []}]
           (mapv :observed failures)))
    (is (every? false? (map :correction-capable? failures)))
    (is (false? (:review-evidence-correction-applicable? projection)))))

(deftest corrected-review-request-changes-enters-existing-revision-path
  (let [{:keys [result dispatches]}
        (run-feature-card-attempt
         {:want-selection? true
          :author-card feature-card-claim
          :review-evidence-corrections 1
          :reviewer-execution {:executed false :tool-events 0 :command-events 0}
          :reviewer-correction-summary
          "FULL_LOOP_REVIEW: REQUEST_CHANGES retain the missing negative control"
          :runner-options {:revision-rounds 1}})]
    (is (= "zai-5" (last dispatches))
        "the corrected negative verdict enters the existing author revision path")
    (is (contains? #{:build-failed :incomplete} (:outcome result)))
    (is (not= :reviewer-falsifier-failed
              (get-in result [:data :failure-kind])))))

(deftest reviewer-tool-ledger-corroborates-a-stale-execution-summary
  (let [cohort (retention-cohort "reviewer-tool-ledger")
        decision (token-loop-exercised-decision)
        {:keys [result item]}
        (run-token-feature-card-attempt
         cohort decision
         {:real-mission? true
          :reviewer-execution {:executed false :tool-events 0 :command-events 0}
          :reviewer-events [{:seq 4 :type "text" :text "Inspecting."}
                            {:seq 5 :type "tool_use" :tools ["Bash"]
                             :previews ["Bash clojure -X:test"]}
                            {:seq 6 :type "tool_use" :tools ["Read"]}]})
        validation (get-in result [:checkpoints :build :judgment :validation])
        gate (:review-gate validation)]
    (is (= :complete (:status (loop-node-exercise/receipt decision))))
    (is (= :grounded-progress (:outcome result)))
    (is (:passed? gate))
    (is (:executed? gate))
    (is (= 2 (:tool-events gate)))
    (is (= {:executed true :tool-events 2 :command-events 1}
           (:reviewer validation)))
    (is (= (str "FULL_LOOP_REVIEW: APPROVE\n"
                "FULL_LOOP_REVIEWER_NOTE: Replay steps verified.\n"
                "Inspecting.")
           (:review-text validation)))
    (is (= (:reviewer validation) (:execution gate)))
    (is (= :job-events (:execution-source gate)))
    (is (= :grounded-progress (get-in item [:achievement :tier])))))

(deftest non-grounded-attempt-never-persists-author-card
  (let [cohort (retention-cohort "non-grounded-feature-card")
        decision (token-loop-exercised-decision)
        {:keys [result item rendered-feature-acceptance]}
        (run-token-feature-card-attempt
         cohort decision {:real-mission? true :grounded? false :artifacts? true})
        rendered rendered-feature-acceptance]
    (is (= :complete (:status (loop-node-exercise/receipt decision))))
    (is (= :grounded-no-change (:outcome result)))
    (is (nil? (:feature-card item)))
    (is (re-find #"not rendered for this attempt ⟵ build-time gap" rendered))
    (is (re-find #"build-time feature card pending" rendered))))

(defn fire-pattern-action []
  (merge {:type :fire-pattern
          :proposer-id :pattern-enumerator
          :target "coordination/capability-gate"
          :pattern-title "Capability Gate"
          :pattern-summary "Make the capability boundary explicit"
          :evidence-ids ["ctx-1"]}
         (patterns/pattern-artifact-receipt
          "coordination/capability-gate"
          "/home/joe/code/futon3/library/coordination/capability-gate.flexiarg")))

(deftest real-opportunity-pins-construction-and-separates-review
  (let [cohort (retention-cohort "real-opportunity-construction")
        decision (token-loop-exercised-decision)
        selected (:action decision)
        phases (atom [])
        {:keys [result item dispatches dispatch-requests]}
        (run-token-feature-card-attempt
         cohort decision
         {:runner-options
          {:batch-id "overnight-2026-07-16"
           :phase-log-fn #(swap! phases conj %)}})]
    (is (= :complete (:status (loop-node-exercise/receipt decision))))
    (is (= :grounded-progress (:outcome result)))
    (is (= (:id selected)
           (get-in result [:checkpoints :construction :judgment
                           :selected-cascade]))
        "construction pins the selected cascade, not the raw rank head")
    (is (= (:target selected)
           (get-in result [:checkpoints :construction :judgment :mission]))
        "construction remains bound to the selected target")
    (is (= (mapv (comp str :id) (:precedence selected))
           (get-in result [:checkpoints :construction :judgment :patterns]))
        "construction uses exactly the selected cascade's ordered patterns")
    (is (= ["zai-5" "codex-7"] dispatches))
    (is (re-find #"FULL_LOOP_FEATURE_CARD:"
                 (get-in dispatch-requests ["feature-author" :prompt])))
    (is (re-find #"command or action -> expected observation"
                 (get-in dispatch-requests ["feature-author" :prompt])))
    (is (re-find #"Do not edit or commit"
                 (get-in dispatch-requests ["feature-review" :prompt])))
    (is (= :grounded-progress (:outcome item)))
    (is (= "overnight-2026-07-16" (:batch-id item)))
    (is (= selected
           (get-in item [:selection-review :selected-action])))
    (is (= "Was this the best available selection?"
           (get-in item [:selection-review :question])))
    (is (= [:runner-source :runner-source
            :opportunity :agent-readiness :agent-readiness :code-state :code-state
            :ration-admission :ration-admission
            :substrate-preflight :substrate-preflight
            :preference-refresh :preference-refresh
            :stop-line-memory :stop-line-memory :selection :selection
            :selected-target-reading :selected-target-reading
            :occurrence-square-authoring :occurrence-square-authoring
            :selected-reading :selected-reading
            :selection-world :selection-world
            :construction :construction
            :effective-run-comparison :effective-run-comparison
            :outer-repeat-comparison :outer-repeat-comparison
            :author-dispatch :author-dispatch
            :author-wait :author-wait :build-resolution :build-resolution
            :reviewer-dispatch :reviewer-dispatch :reviewer-wait :reviewer-wait
            :grounding :grounding :delivery-qa :delivery-qa
            :close-evidence-manifest :close-evidence-manifest :opportunity
            :meta-injury-deposit :meta-injury-deposit
            :meta-terminal-injury-ingest :meta-terminal-injury-ingest
            :outer-learning-publication :outer-learning-publication]
           (mapv :phase @phases)))
    (is (= #{:selection :construction :dispatch :build :adjudication}
           (set (keys (:checkpoints result)))))))

(deftest reviewer-prompt-cannot-supply-its-own-approval
  (let [job {:result-summary "FULL_LOOP_REVIEW: REQUEST_CHANGES live seam remains optional"
             :events [{:type "prompt" :text "FULL_LOOP_REVIEW: APPROVE"}]}]
    (is (not (re-find #"FULL_LOOP_REVIEW:\s*APPROVE"
                      (#'runner/job-text job))))))

(deftest agency-dispatch-explicitly-selects-work-mode
  (let [request (atom nil)]
    (with-redefs-fn
      {#'runner/post-json!
       (fn [url body]
         (reset! request {:url url :body body})
         {:job-id "work-job"})}
      #(runner/dispatch! {:agency-base "http://agency"}
                         "codex-7" "wm" :target "do the work"))
    (is (= "work" (get-in @request [:body :mode])))
    (is (= "request" (get-in @request [:body :type])))))

(deftest live-dispatch-binds-the-same-enactment-identity-into-author-and-reviewer-prompts
  (let [requests (atom [])
        dispatch {:status :captured
                  :dispatch {:occurrence {:action/value {:target "M-bound"}}
                             :selection {:identity "selection-1"}}}
        expected (d-task/prompt-binding (:dispatch dispatch))]
    (with-redefs-fn
      {#'runner/post-json!
       (fn [_ body]
         (swap! requests conj body)
         {:job-id (str "job-" (count @requests))})}
      #(do (runner/dispatch! {:agency-base "http://agency"
                              :d-task-dispatch-state (atom dispatch)}
                             "codex-7" "wm" :target "author prompt")
           (runner/dispatch! {:agency-base "http://agency"
                              :d-task-dispatch-state (atom dispatch)}
                             "claude-7" "wm" :target "reviewer prompt")))
    (is (= 2 (count @requests)))
    (is (every? #(str/starts-with? (:prompt %) expected) @requests))))

(deftest reviewer-receives-the-capability-construction-contract
  (let [contract {:construction-kind :capability-gap-repair
                  :selected-action {:type :learn-action-class
                                    :target-class :fire-pattern}
                  :capability-contract
                  {:action-class :fire-pattern
                   :required-components [:action-proposer-registration]}}
        prompt (#'runner/reviewer-prompt
                {:author "codex-7" :reviewer "claude-7"}
                :fire-pattern contract "/repo" "abc123"
                {:job-id "author-job"} [])]
    (is (re-find #"CONSTRUCTION CONTRACT" prompt))
    (is (re-find #":capability-gap-repair" prompt))
    (is (re-find #":action-proposer-registration" prompt))
    (is (re-find #"clj-kondo" prompt))
    (is (re-find #"check-parens\.el" prompt))
    (is (re-find #"relevant tests in a fresh JVM" prompt))
    (is (re-find #"Report the exact commands" prompt))))

(deftest stop-line-repair-contract-never-carries-a-nil-discharge
  ;; attempt-054's repair cascade ran with :discharge nil because schema-1
  ;; review-failure findings minted no discharge contract. Construction now
  ;; floors a contract-less obligation at the class-typed discharge, and a
  ;; minted contract stays authoritative.
  (testing "legacy review-failure finding gets the class-typed discharge"
    (let [construction
          (runner/construct-selected-action
           {:action {:type :repair-machine-failure
                     :target "repair-attempt-054"
                     :repair-obligation
                     {:repair/id "repair-attempt-054"
                      :repair/class :independent-review-failure
                      :attempt-id "attempt-054"
                      :failed-commit "bad123"}}})]
      (is (= [:distinct-repair-commit :independent-review
              :grounded-repair :distinct-production-shaped-successor]
             (get-in construction [:repair-contract :discharge :requires])))
      (is (= :code-commit
             (get-in construction
                     [:repair-contract :discharge :artifact-shape])))))
  (testing "a minted discharge contract on the obligation is authoritative"
    (let [construction
          (runner/construct-selected-action
           {:action {:type :repair-machine-failure
                     :target "repair-x"
                     :repair-obligation
                     {:repair/id "repair-x"
                      :repair/class :machine-failure
                      :attempt-id "attempt-x"
                      :discharge-contract
                      {:requires [:cleared-precondition]
                       :artifact-shape :code-commit}}}})]
      (is (= [:cleared-precondition]
             (get-in construction
                     [:repair-contract :discharge :requires]))))))

(deftest reviewer-receives-a-bounded-repair-contract-without-the-backtrace
  (let [contract
        {:construction-kind :machine-stop-line-repair
         :selected-action
         {:type :repair-machine-failure
          :target "repair-attempt-047-review-execution-evidence-missing"
          :repair-obligation
          {:repair/id "repair-attempt-047-review-execution-evidence-missing"
           :repair/class :machine-failure
           :repair/status :open
           :attempt-id "attempt-047"
           :failure-stage :reviewer-wait
           :failure-error "Independent review lacks execution evidence"
           :discharge-contract
           {:requires [:distinct-repair-commit :independent-review]}
           :backtrace {:unbounded-marker (apply str (repeat 100000 "x"))}}}
         :repair-contract
         {:repair-id "repair-attempt-047-review-execution-evidence-missing"
          :failure-kind :review-execution-evidence-missing}}
        prompt (#'runner/reviewer-prompt
                {:author "codex-1" :reviewer "codex-2"}
                "repair-attempt-047-review-execution-evidence-missing"
                contract "/repo" "abc123" {:job-id "author-job"} [])]
    (is (< (count prompt) 10000))
    (is (re-find #":machine-stop-line-repair" prompt))
    (is (re-find #":distinct-repair-commit" prompt))
    (is (re-find #"repair-attempt-047-review-execution-evidence-missing" prompt))
    (is (not (re-find #":backtrace|unbounded-marker" prompt)))))

(deftest code-review-execution-gate-requires-tools-not-just-an-executed-flag
  (let [gate (#'runner/review-execution-gate
              ["src/example.clj"]
              {:execution {:executed true :tool-events 0 :command-events 0}})]
    (is (:required? gate))
    (is (false? (:passed? gate)))
    (is (= :review-execution-evidence-missing (:failure-kind gate)))))

(deftest capability-gap-action-has-a-typed-production-construction
  (with-redefs [cascade/cascade-lane
                (fn [& _]
                  (throw (ex-info "capability repair entered ordinary cascade" {})))]
    (let [selected {:action {:type :learn-action-class
                             :target-class :fire-pattern
                             :rationale "no addressable patterns"}}
          construction (runner/construct-for-decision selected)]
      (is (= :capability-gap-repair (:construction-kind construction)))
      (is (= (:action selected) (:selected-action construction)))
      (is (= :fire-pattern
             (get-in construction [:capability-contract :action-class])))
      (is (= [:addressable-substrate-enumerator
              :action-proposer-registration
              :instance-executability-check
              :production-actuation-path]
             (get-in construction
                     [:capability-contract :required-components])))
      (is (= #{:proposer-support :candidate-shape :execution-support
               :boundary-regression}
             (set (map :check
                       (get-in construction
                               [:capability-contract :acceptance]))))))))

(deftest fire-pattern-has-a-typed-production-actuation-construction
  (with-redefs [cascade/cascade-lane
                (fn [& _]
                  (throw (ex-info "fire-pattern entered ordinary cascade" {})))]
    (let [action (fire-pattern-action)
          construction (runner/construct-for-decision {:action action})]
      (is (= :fire-pattern-actuation (:construction-kind construction)))
      (is (= action (:selected-action construction)))
      (is (= "coordination/capability-gate"
             (get-in construction [:actuation-contract :target])))
      (is (= [:author-dispatch :independent-review :grounded-implementation]
             (get-in construction
                     [:actuation-contract :production-route]))))))

;; DELETED (flat meta-action selection, SPEC flat-removal H4 2026-09-17):
;; fire-pattern-production-construction-reaches-full-loop-actuation — a
;; :fire-pattern action can no longer be a decision. The construction
;; contract itself stays covered by fire-pattern-construction-is-a-typed-
;; production-contract above (direct construct-for-decision call).

(defn- substrate-fixture []
  (let [docs (atom {})
        reserved #{:xt/id :entity/type :entity/name :entity/source}]
    {:docs docs
     :opts {:run-id "grounding-test-run"
            :entity-by-id-fn
            (fn [id]
              (when-let [doc (get @docs id)]
                {:id id :props (apply dissoc doc reserved)}))
            :put-doc-fn
            (fn [doc]
              (swap! docs assoc (:xt/id doc) doc)
              {:ok true})}}))

(deftest fire-pattern-grounding-persists-content-bound-provenance
  (let [action (fire-pattern-action)
        construction (runner/construct-for-decision {:action action})
        {:keys [docs opts]} (substrate-fixture)
        result (runner/ground-commit!
                "attempt-fire" "coordination/capability-gate"
                "codex-6" "claude-7" "/repo" "fireabc"
                ["src/fire.clj"] construction {:job-id "review-fire"} opts)
        implementation (get @docs "full-loop/implementation/fireabc")]
    (is (:resolved? result))
    (is (= :fire-pattern-actuation
           (:implementation/construction-kind implementation)))
    (is (= "coordination/capability-gate"
           (:implementation/pattern-id implementation)))
    (is (= (:pattern-path action)
           (:implementation/pattern-path implementation)))
    (is (= (:pattern-sha256 action)
           (:implementation/pattern-sha256 implementation)))
    (is (= ["ctx-1"]
           (:implementation/pattern-evidence-ids implementation)))
    (is (= (:actuation-contract construction)
           (:implementation/actuation-contract implementation)))))

(deftest fire-pattern-grounding-revalidates-before-writing
  (let [action (fire-pattern-action)
        construction (-> (runner/construct-for-decision {:action action})
                         (assoc-in [:selected-action :pattern-sha256]
                                   (apply str (repeat 64 "0"))))
        {:keys [docs opts]} (substrate-fixture)]
    (try
      (runner/ground-commit!
       "attempt-stale" "coordination/capability-gate"
       "codex-6" "claude-7" "/repo" "staleabc"
       ["src/fire.clj"] construction {:job-id "review-stale"} opts)
      (is false "stale pattern content must not reach the substrate")
      (catch clojure.lang.ExceptionInfo e
        (is (= :grounding-failed (:outcome (ex-data e))))))
    (is (empty? @docs) "failed revalidation writes neither implementation nor discharge")))

;; --- Grounding props must be storable as written (2026-09-23) ---
;;
;; Six groundings on 2026-09-23 recorded {:dial-moved? true :resolved?
;; false}: pattern-theta's recorded-trials attestation put Ratio theta
;; values into the grounded selected-action, XTDB 2 cannot store
;; clojure.lang.Ratio, and futon1b's rescue ladder silently answered by
;; pr-str-ing :entity/props into a string -- so the witness's
;; (get-in after [:props :implementation/commit]) read nil. The exact
;; rational stays on the in-JVM pattern (the pattern kernel requires
;; (ratio? theta)); the props copy is provenance and carries the double.

(defn- recorded-trials-action
  "The shape that degraded on 2026-09-23: a cascade candidate whose
   precedence carries pattern-theta's recorded-trials attestation with
   Ratio theta values."
  []
  {:kind :cascade-candidate :id :C1 :target "T-repair-occ-grounding"
   :precedence [{:theta-source :recorded-trials :theta 3/4
                 :theta-provenance {:trials-count 1 :successes 1
                                    :identities ["8e7d1aaf"] :targets ["M-x"]
                                    :unattributed-rows 0}
                 :id :apparatus/done-is-observed-running
                 :target "T-repair-occ-grounding"
                 :authority :documented-interpretation
                 :produces #{["T-repair-occ-grounding" :repair/obstruction-observed-cleared]}
                 :transition {:status :interpreted :operator :union
                              :produces #{["T-repair-occ-grounding" :repair/obstruction-observed-cleared]}}
                 :guard {:status :interpreted :operator :and
                         :clauses [{:status :interpreted
                                    :present #{["T-repair-occ-grounding" :admission/task-stated]}
                                    :absent #{}}]}}
                {:theta-source :recorded-trials :theta 1/4
                 :theta-provenance {:trials-count 1 :successes 0
                                    :identities ["674ca5d7"] :targets ["T-repair-occ-grounding"]
                                    :unattributed-rows 0}
                 :id :apparatus/evidence-to-disposition-once
                 :target "T-repair-occ-grounding"
                 :authority :documented-interpretation
                 :produces #{["T-repair-occ-grounding" :restoration-accepted]}
                 :transition {:status :interpreted :operator :union
                              :produces #{["T-repair-occ-grounding" :restoration-accepted]}}
                 :guard {:status :interpreted :operator :and :clauses []}}]
   :observation-locators {["T-repair-occ-grounding" :admission/task-stated]
                          {:class :C4 :repo "futon2" :sha "HEAD"
                           :path "holes/tickets/T-repair-occ-grounding.md"}}})

(defn- no-ratio-no-string-coll?
  "Every map in the value is a real map (never a pr-str string), and no
   Ratio survives."
  [v]
  (cond
    (ratio? v) false
    (map? v) (every? (fn [[k x]] (and (keyword? k) (no-ratio-no-string-coll? x))) v)
    (coll? v) (every? no-ratio-no-string-coll? v)
    :else true))

(deftest grounding-coerces-ratio-theta-to-a-storable-double
  ;; The bad case the guard is named for, built from the real shape.
  (let [construction {:construction-kind :cascade
                      :selected-action (recorded-trials-action)}
        {:keys [docs opts]} (substrate-fixture)
        result (runner/ground-commit!
                "attempt-theta" "T-repair-occ-grounding"
                "codex-6" "claude-7" "/repo" "deadbee"
                ["holes/tickets/T-repair-occ-grounding.md"] construction
                {:job-id "review-theta"} opts)
        implementation (get @docs "full-loop/implementation/deadbee")
        precedence (get-in implementation [:implementation/selected-action :precedence])]
    (is (:resolved? result) "the readback names the commit once props stay a map")
    (is (:dial-moved? result))
    (is (map? (:implementation/selected-action implementation))
        "the selected action is stored as a map, never a pr-str string")
    (is (no-ratio-no-string-coll? implementation)
        "no Ratio and no stringified collection anywhere in the stored doc")
    (is (= [0.75 0.25] (mapv :theta precedence))
        "theta keeps its value to double precision")
    (is (every? (comp double? :theta) precedence))
    (is (= 1 (get-in precedence [0 :theta-provenance :trials-count]))
        "the exact rational stays recoverable from the integer counts")
    (let [locators (get-in implementation [:implementation/selected-action :observation-locators])]
      (is (vector? locators)
          "a token-keyed map grounds as entries, never a pr-str string")
      (is (= {["T-repair-occ-grounding" :admission/task-stated]
              {:class :C4 :repo "futon2" :sha "HEAD"
               :path "holes/tickets/T-repair-occ-grounding.md"}}
             (into {} locators))
          "and the entries restore the original map exactly"))))

(deftest grounding-refuses-a-value-the-store-cannot-hold
  ;; Typed and loud, before any write: a symbol has no honest storable form.
  (let [construction {:construction-kind :cascade
                      :selected-action (assoc-in (recorded-trials-action)
                                                 [:precedence 0 :theta] 'three-quarters)}
        {:keys [docs opts]} (substrate-fixture)]
    (try
      (runner/ground-commit!
       "attempt-sym" "T-repair-occ-grounding"
       "codex-6" "claude-7" "/repo" "symbee"
       ["holes/tickets/T-repair-occ-grounding.md"] construction
       {:job-id "review-sym"} opts)
      (is false "an unstorable value must not reach the substrate")
      (catch clojure.lang.ExceptionInfo e
        (is (= :grounding-failed (:outcome (ex-data e))))
        (is (= :unstorable-grounding-value (:failure-kind (ex-data e))))
        (is (= :grounding (:failure-stage (ex-data e))))
        (is (= "clojure.lang.Symbol" (:value-type (ex-data e))))
        (is (= [:implementation/selected-action :precedence :theta]
               (:path (ex-data e)))
            "the refusal names the offending key path")))
    (is (empty? @docs) "a refused grounding writes neither implementation nor discharge")))

(deftest storable-grounding-doc-is-exact-about-clean-values-and-nils
  (let [f @#'runner/storable-grounding-doc]
    (is (= {:xt/id "x" :p {:a 1 :b ["s" :k true] :c #{["t" :u]} :d nil}}
           (f {:xt/id "x" :p {:a 1 :b ["s" :k true] :c #{["t" :u]} :d nil}}))
        "a clean document is value-identical, including a top-level nil value")
    (is (= {:p {:enacted-steps {:test/p nil} :deep {:deeper [nil]}}}
           (f {:p {:enacted-steps {:test/p nil} :deep {:deeper [nil]}}}))
        "nil map values at any depth and nils inside collections pass: XTDB
         2.1.0 stores them (probed 2026-09-24), and :enacted-steps carries
         {:pattern/id nil} whenever no pattern is enabled")
    (is (= {:p {:theta 0.75}} (f {:p {:theta 3/4}})))
    (is (= {:p 1} (f {:p 1N})) "a BigInt within long range coerces to long")
    (is (= {:p [[["T" :tok] 1]]} (f {:p {["T" :tok] 1}}))
        "a non-keyword-keyed map grounds as sorted entries, recoverable with into{}")
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"outside the substrate's range"
                          (f {:p (.pow java.math.BigInteger/TEN 40)}))
        "a BigInteger beyond i64 refuses")))

(deftest grounding-refuses-a-real-write-that-reports-no-rescue-stage
  ;; claude-5, reviewing d1f67d13. "Absent :rescue passes" is right for the
  ;; stubbed writers all over this suite, and wrong for a real write: futon1b's
  ;; entity envelope carries :rescue unconditionally
  ;; (futon1b_graph.clj/write-entity!), so absence THERE means an older store,
  ;; a changed contract, or a response we did not understand. Accepting it is
  ;; the check quietly not checking -- the failure mode it exists to end.
  (let [construction {:construction-kind :cascade
                      :selected-action (recorded-trials-action)}
        reads (atom 0)
        ;; no :put-doc-fn, so this is the REAL write path
        opts {:run-id "grounding-test-run"
              :entity-by-id-fn (fn [_] (swap! reads inc) nil)}]
    (with-redefs [futon2.aif.substrate/put-doc! (fn [_ _] {:ok true})]
      (try
        (runner/ground-commit!
         "attempt-norescue" "T-repair-occ-grounding"
         "codex-6" "claude-7" "/repo" "norescue1"
         ["holes/tickets/T-repair-occ-grounding.md"] construction
         {:job-id "review-norescue"} opts)
        (is false "a real write reporting no :rescue must refuse")
        (catch clojure.lang.ExceptionInfo e
          (is (= :grounding-failed (:outcome (ex-data e))))
          (is (= :grounding-write-unverified (:failure-kind (ex-data e))))
          (is (= :grounding (:failure-stage (ex-data e))))
          (is (= :implementation (:document (ex-data e)))
              "refused on the first write, not after both"))))
    (is (= 1 @reads)
        "only the pre-write existence check ran; the readback never happened")))

(deftest grounding-refuses-a-rescued-write
  ;; Every futon1b success envelope carries :rescue. On all six 2026-09-23
  ;; groundings it said :rescued-2 -- the document no longer had the shape
  ;; the caller wrote -- and ground-commit! discarded it. A missing key is
  ;; NOT a rescue (older futon1b, stubbed writers) and must pass.
  (let [construction {:construction-kind :cascade
                      :selected-action (recorded-trials-action)}]
    (let [reads (atom 0)
          opts {:run-id "grounding-test-run"
                :entity-by-id-fn (fn [_] (swap! reads inc) nil)
                :put-doc-fn (fn [_] {:ok true :rescue :rescued-2})}]
      (try
        (runner/ground-commit!
         "attempt-rescue" "T-repair-occ-grounding"
         "codex-6" "claude-7" "/repo" "rescued1"
         ["holes/tickets/T-repair-occ-grounding.md"] construction
         {:job-id "review-rescue"} opts)
        (is false "a rescued grounding write must refuse")
        (catch clojure.lang.ExceptionInfo e
          (is (= :grounding-failed (:outcome (ex-data e))))
          (is (= :grounding-write-rescued (:failure-kind (ex-data e))))
          (is (= :grounding (:failure-stage (ex-data e))))
          (is (= :rescued-2 (:rescue (ex-data e))))
          (is (= :implementation (:document (ex-data e))))
          (is (= "full-loop/implementation/rescued1" (:doc-id (ex-data e))))))
      (is (= 1 @reads)
          "only the pre-write existence check ran; the post-write readback never happened"))
    (let [{:keys [docs opts]} (substrate-fixture)
          opts (update opts :put-doc-fn
                       (fn [f] (fn [doc] (assoc (f doc) :rescue :ok))))
          result (runner/ground-commit!
                  "attempt-clean" "T-repair-occ-grounding"
                  "codex-6" "claude-7" "/repo" "cleanok"
                  ["holes/tickets/T-repair-occ-grounding.md"] construction
                  {:job-id "review-clean"} opts)]
      (is (:resolved? result))
      (is (:dial-moved? result))
      (is (some? (get @docs "full-loop/implementation/cleanok"))
          "an explicit :rescue :ok writes exactly as before"))))


(deftest construction-failure-opens-system-stop-line-and-does-not-write-trace
  (let [findings (atom [])
        traces (atom [])
        ;; the shared cascade judgement: the failure under test is the
        ;; constructor refusing (construct-fn nil), not the action grain
        _gap-judgement judgement
        result (want-run
                {:cohort? false :author "zai-5" :reviewer "codex-7" :repair-reviewer "codex-1"
                 :phase-log-fn (fn [_])
                 :repair-open-fn (constantly [])
                 :repair-system-record-fn
                 (fn [finding]
                   (swap! findings conj finding)
                   (assoc finding :repair/class :machine-failure))
                 :roster-fn (fn [_] {:zai-5 {:status "idle" :invoke-ready? true}
                                     :codex-7 {:status "idle" :invoke-ready? true}})
                 :refresh-fn (fn [])
                 :substrate-preflight-fn (fn [_] {:route :test})
                 :code-state-fn (fn [] {:repo "/futon2" :git-sha "head"
                                        :git-dirty? false :repo-heads {}})
                 :mode-flags-fn (fn [] {})
                 :version-stamp-fn identity
                 :mission-fn (fn [_] nil)
                 :trace-fn #(swap! traces conj %)
                 :construct-fn (constantly nil)
                 :queue-fn identity})]
    (is (= :incomplete (:outcome result)))
    (is (= :construction-failed
           (get-in result [:data :failure-kind])))
    (is (empty? @traces) "unsupported selection must not train the habit trace")
    (is (= :machine-failure
           (:repair/class (:repair-obligation (:data result)))))
    (is (= :construction (:failure-stage (first @findings))))))

(deftest construction-fold-wiring-gate-is-commissioned-in-both-directions
  (let [base (merge
              (isolated-runner-opts)
              {:repair-open-fn (constantly [])
               :trace-fn (constantly "/tmp/fold-wiring-commissioning-trace.edn")
               :construct-fn (fn [_] {:shown [:P1] :policy-holes []})})
        missing-findings (atom [])
        missing
        (want-run
         (assoc base
                :construction-wiring-fn
                (constantly
                 {:wiring
                  {:boxes [{:id :box/induced-invalid
                            :fits-pattern {:pattern/id :P1}
                            :warrant-kind :pattern
                            :conditions [{:condition "Induced condition"
                                          :status :established
                                          :witness :commissioning}]}]}
                  :coverage-score-delta nil
                  :policy-holes []})
                :repair-system-record-fn
                (fn [finding]
                  (swap! missing-findings conj finding)
                  (assoc finding :repair/id "fold-output-invalid"))))
        refusal {:fold/refused true
                 :why "Induced commissioning fixture has no grounded wiring"
                 :refusal/class :construction-evidence-unavailable}
        refused-findings (atom [])
        refused
        (want-run
         (assoc base
                :construction-wiring-fn
                (constantly refusal)
                :repair-system-record-fn
                (fn [finding]
                  (swap! refused-findings conj finding)
                  (assoc finding :repair/id "fold-wiring-refused"))))]
    (testing "induced enriched-invalid output fails loudly with a named finding"
      (is (= :incomplete (:outcome missing)))
      (is (= :fold-output-invalid
             (get-in missing [:data :failure-kind])))
      (is (= :box-pattern-revision-missing
             (get-in missing [:data :error-data :fold-findings 0 :finding])))
      (is (= "fold-output-invalid"
             (get-in missing [:data :repair-obligation :repair/id])))
      (is (= :not-reached-construction
             (get-in missing [:checkpoints :construction :sorry :kind])))
      (is (= :fold-output-invalid
             (get-in missing [:data :error-data :failure-kind]))))
    (testing "typed fold refusal is classified before construction persistence"
      (is (= :incomplete (:outcome refused)))
      (is (= :fold-wiring-refused
             (get-in refused [:data :failure-kind])))
      (is (= :not-reached-construction
             (get-in refused [:checkpoints :construction :sorry :kind])))
      (is (= refusal (get-in refused [:data :error-data :wiring-refusal])))
      (is (= "fold-wiring-refused"
             (get-in refused [:data :repair-obligation :repair/id]))))))

(deftest repair-construction-fold-holes-carry-real-obligation
  (let [obligation {:repair/id "repair-attempt-001"
                    :repair/class :machine-failure
                    :attempt-id "attempt-001"
                    :failure-stage :construction
                    :failure-kind :untyped-failure}
        construction (runner/construct-for-decision
                      {:action {:type :repair-machine-failure
                                :target (:repair/id obligation)
                                :repair-obligation obligation}})
        result (runner/construction-wiring-result construction)
        holes (get-in result [:fold-output :policy-holes])
        prereg (edn/read-string (slurp cohort/default-preregistration))
        cell {:judgment {:mission (:repair/id obligation)
                         :cascade (select-keys construction
                                               [:psi :semilattice :construction-kind
                                                :selected-action :repair-contract])
                         :sorries holes
                         :wiring (:wiring result)
                         :fold-output (:fold-output result)
                         :patterns (vec (:shown construction))
                         :deposit nil}
              :ground {:kind :test}}]
    (is (seq holes) "the real repair cascade exposes its unmatched patterns")
    (is (every? #(= (:repair/id obligation) (:obligation/id %)) holes))
    (is (every? #(and (seq (:free %)) (seq (:why %))) holes))
    (is (empty? (cohort/checkpoint-cell-errors prereg :construction cell))
        "the cohort's production validator, not a copied predicate, admits the fold")))

(declare tiny-target-prereg)

(deftest refused-construction-append-is-atomic-and-repair-selection-is-truthful
  (let [root (.getPath (.toFile (Files/createTempDirectory
                                 "wm-r3-seam-" (make-array FileAttribute 0))))
        prereg-path (str root "/cohort.edn")
        _ (tiny-target-prereg prereg-path)
        _ (cohort/activate! prereg-path root)
        raw (slurp prereg-path)
        authority {:preregistration prereg-path :data-root root
                   :cohort-id :test-cohort-exhaustion
                   :sha256 (digest/sha256 raw)}
        obligation {:repair/id "repair-attempt-001"
                    :repair/status :open
                    :repair/class :machine-failure
                    :attempt-id "attempt-001"
                    :failure-stage :construction
                    :failure-kind :untyped-failure}
        invalid-fold {:wiring {:boxes [] :wires [] :terminals []}
                      :coverage-score-delta nil
                      :policy-holes [{:unfolded-pattern "futon-theory/stop-the-line"}]}
        result (runner/run-opportunity!
                (merge (isolated-runner-opts)
                       {:cohort? true
                        :execution-cohort authority
                        :repair-open-fn (constantly [obligation])
                        :construction-wiring-fn (constantly invalid-fold)
                        :repair-system-record-fn
                        (fn [finding]
                          (assoc finding :repair/id "repair-r3-induced"))}))
        events (->> (file-seq (io/file root "test-cohort-exhaustion" "attempt-001"))
                    (filter #(.isFile %))
                    (map #(edn/read-string (slurp %)))
                    (filter map?)
                    vec)
        construction-events (filter #(= :construction (:checkpoint/type %)) events)]
    (is (= :incomplete (:outcome result)))
    (is (= :fold-output-invalid (get-in result [:data :failure-kind])))
    (is (= :not-reached-construction
           (get-in result [:checkpoints :construction :sorry :kind])))
    (is (= 1 (count construction-events))
        "only close!'s typed construction sorry is durable")
    (is (= :not-reached-construction
           (get-in (first construction-events) [:payload :sorry :kind])))
    (is (= :repair-action-not-traced
           (get-in result [:checkpoints :selection :judgment :trace-persistence])))
    (is (= :incomplete (:outcome (cohort/closed-execution authority "attempt-001"))))))

(deftest production-construction-requires-server-fold-port
  (let [construction {:shown ["iching/hexagram-43-guai"]}
        result (runner/construction-wiring-result construction nil true)]
    (is (= :invalid (:status result)))
    (is (= :construction-wiring-port-missing (:failure-kind result)))
    (is (= :construction-wiring-port-missing
           (get-in result [:findings 0 :finding])))))

(deftest selection-enaction-divergence-refuses
  (let [selected {:type :advance-mission :target "M-f11"}
        other {:type :repair-machine-failure :target "repair-1"}]
    (is (= :match
           (:verdict (runner/selection-enaction-record selected selected
                                                       {:source :test}))))
    (let [failure (try
                    (runner/selection-enaction-record selected other {:source :test})
                    nil
                    (catch clojure.lang.ExceptionInfo e e))]
      (is (= :selection-enaction-divergence
             (:failure-kind (ex-data failure))))
      (is (= :construction (:failure-stage (ex-data failure)))))))

(deftest rejected-review-preserves-authored-commit-in-morning-brief
  (let [queued (atom [])
        findings (atom [])
        result
        (want-run
         {:cohort? false :author "zai-5" :reviewer "codex-7" :repair-reviewer "codex-1"
          :revision-rounds 0
          :phase-log-fn (fn [_])
          :repair-open-fn (constantly [])
          :repair-record-fn #(swap! findings conj %)
          :roster-fn (fn [_] {:zai-5 {:status "idle" :invoke-ready? true}
                              :codex-7 {:status "idle" :invoke-ready? true}})
          :refresh-fn (fn [])
          :substrate-preflight-fn (fn [_] {:route :test})
          :code-state-fn (fn [] {:repo "/futon2" :git-sha "head"
                                 :git-dirty? false :repo-heads {}})
          :mode-flags-fn (fn [] {})
          :version-stamp-fn identity
          :mission-fn (fn [target] {:id target})
          :trace-fn (fn [_] "/tmp/test-trace.edn")
          :construction-wiring-fn enriched-test-fold
          :construct-fn (fn [_] {:shown [:P1] :psi :psi :cascade-score 1.0
                                 :semilattice [] :policy-holes []})
          :author-artifact-observer-fn synthetic-artifact-binding
          :dispatch-fn (fn [_ agent _ _ _]
                         {:job-id (if (= agent "zai-5")
                                    "author-job" "review-job")})
          :poll-fn (fn [_ job-id]
                     (if (= job-id "author-job")
                       {:job-id job-id :state "done" :artifact-ref "abc123"
                        :feature-card feature-card-claim
                        :execution successful-execution}
                       {:job-id job-id :state "done"
                        :execution successful-execution
                        :result-summary
                        "FULL_LOOP_REVIEW: REQUEST_CHANGES fail closed"}))
          :resolve-build-fn (fn [_] {:repo "/repo" :files ["src/real.clj"]})
          :queue-fn #(swap! queued conj %)
          ;; bb0a6a9d0: author-enactment-prompt has no default for this;
          ;; production and runner-fixture set :off.
          :wm/discovery-enactment :off})
        terminal-item (some #(when (and (map? %) (contains? % :outcome)) %)
                            @queued)]
    (is (= :build-failed (:outcome result)))
    (is (= "abc123" (get-in result [:data :commit])))
    (is (= "abc123" (:commit terminal-item)))
    (is (every? map? @queued)
        "only Morning Brief items are queued (the serving envelope once fed the Agency URL into :queue-fn)")
    (is (= :request-changes (:review-verdict (first @findings))))))

(defn- run-revision-attempt
  [review-verdicts & [{:keys [revision-rounds runner-options author-commits want-mission]}]]
  (let [cohort (retention-cohort "revision-attempt")
        phases (atom [])
        dispatches (atom [])
        queued (atom [])
        deliveries (atom [])
        grounded (atom [])
        author-count (atom 0)
        reviewer-count (atom 0)
        construction {:construction-kind :revision-test
                      :capability-contract {:must :preserve-contract}
                      :shown [:P1]
                      :semilattice []}
        opts
        (cond->
         (merge
          (isolated-runner-opts)
          {:cohort? true
           :execution-cohort (:binding cohort)
           :phase-log-fn #(swap! phases conj %)
           :repair-open-fn (constantly [])
           :repair-record-fn
           (fn [finding] (assoc finding :repair/id "review-finding"))
           :repair-system-record-fn
           (fn [finding] (assoc finding :repair/id "system-finding"))
           :trace-fn (constantly "/tmp/revision-round-trace.edn")
           :construct-fn (constantly construction)
           :target-repo-fn (fn [& _] "/repo")
           :repo-head-observation-fn
           (fn [repo] {:repo repo :head "observed-head"
                       :observed-at-ms 1000})
           :author-artifact-observer-fn
           (fn [repo before author-job]
             {:fresh-author? true
              :repo repo
              :pre-dispatch-head (:head before)
              :observed-head (:artifact-ref author-job)
              :author-window-start-ms 1000
              :author-window-end-ms 2000
              :corroborates? true
              :commit (:artifact-ref author-job)})
           :dispatch-fn
           (fn [_ agent _ _ prompt]
             (let [job-id
                   (if (= agent "zai-5")
                     (str "author-" (swap! author-count inc))
                     (str "review-" (swap! reviewer-count inc)))]
               (swap! dispatches conj {:agent agent :job-id job-id
                                       :prompt prompt})
               {:job-id job-id}))
           :poll-fn
           (fn [_ job-id]
             (case job-id
               "author-1"
               {:job-id job-id :state "done"
                :artifact-ref (or (first author-commits) "abc123")
                :feature-card feature-card-claim
                :execution successful-execution
                :result-summary (str "FULL_LOOP_AUTHOR: DONE "
                                     (or (first author-commits) "abc123"))}

               "author-2"
               {:job-id job-id :state "done"
                :artifact-ref (or (second author-commits) "def456")
                :execution successful-execution
                :result-summary (str "FULL_LOOP_AUTHOR: DONE "
                                     (or (second author-commits) "def456"))}

               "review-1"
               {:job-id job-id :state "done"
                :execution successful-execution
                :result-summary (first review-verdicts)}

               "review-2"
               {:job-id job-id :state "done"
                :execution successful-execution
                :result-summary (second review-verdicts)}))
           :resolve-build-fn
           (fn [_] {:repo "/repo" :files ["src/revision.clj"]})
           :ground-fn
           (fn [& args]
             (swap! grounded conj args)
             {:before {:implementation-entity nil}
              :after {:implementation-entity {:id "revision-impl"}}
              :resolved? true :dial-moved? true
              :implementation-id "revision-impl"})
           :queue-fn #(swap! queued conj %)
           :delivery-qa-fn
           (fn [_ item]
             (swap! deliveries conj item)
             {:morning-brief/addendum-id "revision-qa"})}
          runner-options)
          (some? revision-rounds)
          (assoc :revision-rounds revision-rounds))
        ;; Every caller of this harness tests author/review/revision after
        ;; selection, so it always clicks on a want selection (want-run).
        result (if want-mission (want-run want-mission opts) (want-run opts))]
    {:result result
     :cohort cohort
     :phases @phases
     :dispatches @dispatches
     :queued @queued
     :deliveries @deliveries
     :grounded @grounded}))

;; item 19 (b''): the :want-outcome a want click on the updater row should
;; record, with every id computed from the mission text and the prediction
;; copied from the selection's own :score
(defn- updater-want-outcome [result selected-text requested class]
  (let [row (some #(when (str/includes? (:text %) "Mint the shared posterior updater") %)
                  (mission-hole-wants/current-checkboxes token-fixture/target selected-text))
        score (get-in result [:checkpoints :selection :judgment :selected-action :score])]
    {:predicted (select-keys score [:acceptance-chance :chance])
     :requested-outcome requested
     :class class
     :rows [{:row-id (row-id/row-id token-fixture/target (:text row))
             :hole-id (:id row) :before false :after true}]}))

(defn- closed-want-outcome [cohort result]
  (get-in (cohort/read-edn (io/file (:root cohort) "test-cohort-exhaustion"
                                    (:attempt-id result) "007-closed.edn"))
          [:payload :judgment :want-outcome]))

(deftest rejected-review-is-revised-and-approved-once
  (token-fixture/with-artifact
   (fn [initial-sha]
    (let [first-review
          (str "FULL_LOOP_REVIEW: REQUEST_CHANGES preserve the typed gate\n"
               "Finding: the negative path is untested.")
          token-repo (io/file observation-checks/repo-root "futon2")
          pre-author-sha (token-fixture/command token-repo "rev-parse" "HEAD~1")
          mission-path (io/file token-repo
                                "holes/missions/M-aif-policy-conditioned-eig.md")
          selected-text (slurp mission-path)
          _ (spit mission-path
                  (str/replace
                   (slurp mission-path)
                   "- [ ] **Mint the shared posterior updater, then unify the two paths through"
                   "- [x] **Mint the shared posterior updater, then unify the two paths through"))
          _ (token-fixture/command token-repo "add" ".")
          _ (token-fixture/command
             token-repo "-c" "user.name=Fixture"
             "-c" "user.email=fixture@example.invalid"
             "commit" "-qm" "complete selected updater want")
          revised-sha (token-fixture/command token-repo "rev-parse" "HEAD")
          evidence-root (io/file (.getParentFile token-repo)
                                 "revision-evidence")
          _ (.mkdirs evidence-root)
          production-complete d-task/complete!
          observed-heads (atom [pre-author-sha initial-sha])
          {:keys [result phases dispatches deliveries grounded cohort]}
          (binding [cascade-sources/*code-roots*
                    ["test/fixtures/library-pins/r7fc6a050"
                     "test/fixtures/library-pins/current"]]
            (with-redefs [d-task/complete!
                          (fn [root captured expected data _read-job]
                            (runner-fixture/complete-occurrence-bound-task!
                             production-complete root captured expected data))]
              (run-revision-attempt
               [first-review "FULL_LOOP_REVIEW: APPROVE\nAmendment verified."]
               {:author-commits [initial-sha revised-sha]
                :want-mission (token-mission mission-path selected-text)
                :runner-options
                (merge
                 (real-mission-runner-options mission-path)
                 {:target-repo-fn (fn [& _] (.getPath token-repo))
                  :repo-head-observation-fn
                  (fn [repo]
                    (let [head (or (first @observed-heads) initial-sha)]
                      (swap! observed-heads #(if (next %) (subvec % 1) %))
                      {:repo repo :head head :observed-at-ms 1000}))
                  :resolve-build-fn
                  (fn [_] {:repo (.getPath token-repo)
                           :files ["unrelated.clj"]})
                  :d-task-evidence-root (.getPath evidence-root)})})))
        build (get-in result [:checkpoints :build :judgment])
        revision-phases
        (->> phases
             (filter #(and (= :start (:transition %))
                           (#{:revision-dispatch :revision-wait :revision-build
                              :re-review-dispatch :re-review-wait}
                            (:phase %))))
             (mapv :phase))]
    ;; item 26 slice B1: the selected updater row's mission observation went
    ;; false -> true at the approved revision, so the want click closes
    ;; :grounded-change (before B1 the four-element product clause gave
    ;; :grounded-progress)
    (is (= :grounded-change (:outcome result))
        "the selected updater row went false -> true at the approved revision")
    (let [row (some #(when (str/includes? (:text %) "Mint the shared posterior updater") %)
                    (mission-hole-wants/current-checkboxes token-fixture/target selected-text))
          selected-row-id (row-id/row-id token-fixture/target (:text row))]
      (is (= {:class :grounded-change :reason nil :rows [selected-row-id]}
             (get-in (cohort/read-edn (io/file (:root cohort) "test-cohort-exhaustion"
                                               (:attempt-id result) "007-closed.edn"))
                     [:payload :judgment :want-close]))))
    (is (= (updater-want-outcome result selected-text :grounded-change :grounded-change)
           (closed-want-outcome cohort result)))
    (is (= 2 (get-in build [:revision :round])))
    (is (= [initial-sha revised-sha] (get-in build [:revision :commits])))
    (is (= :approve (get-in build [:revision :review :verdict])))
    ;; the cascade step of the round refuses the want cascade by name; the
    ;; author revision and re-review above still run (shot 3, box S2)
    (is (= :want-cascade-is-bound-not-provisional
           (get-in build [:revision :cascade-revision :kind]))
        (pr-str (select-keys (get-in build [:revision :cascade-revision])
                             [:status :kind :proposal-production])))
    (is (= :verified
           (get-in build [:validation :reviewer-falsifier-verification :status])))
    (is (= [:request-changes :approve]
           (mapv :verdict (:reviews build))))
    (is (= [:revision-dispatch :revision-wait :revision-build
            :re-review-dispatch :re-review-wait]
           revision-phases))
    (is (= ["zai-5" "codex-7" "zai-5" "codex-7"]
           (mapv :agent dispatches))
        "revision and re-review use the same author and reviewer seams")
    (is (= 1 (count grounded))
        "approved amendment proceeds through adjudication")
    (is (= (:reviews build) (:reviews (first deliveries)))
        "both verdicts reach the delivery-QA body")
    (let [revision-prompt (:prompt (nth dispatches 2))
          selection (get-in result [:checkpoints :selection :judgment])
          ;; the want action's own cascade id (shot 1, box S4): the click's
          ;; target is the mission; the cascade travels under its own key
          cascade-id (get-in selection [:selected-action :cascade-id])]
      (is (= token-fixture/target (:selected-mission selection))
          "the click's target is the mission, not the cascade over its rows")
      (is (string? cascade-id))
      (is (= cascade-id (:selected-cascade selection)))
      (is (str/includes? revision-prompt
                         (str "SELECTED TARGET: \"" token-fixture/target "\"")))
      (is (str/includes? revision-prompt
                         (str "SELECTED CASCADE: \"" cascade-id "\"\n")))
      (is (str/includes? revision-prompt
                         "CONSTRUCTION CONTRACT: {:construction-kind :revision-test"))
      (is (str/includes? revision-prompt
                         (str "YOUR PRIOR COMMIT SHAS: [\"" initial-sha "\"]")))
      (is (str/includes? revision-prompt first-review)
          "review findings are included verbatim")
      (is (str/includes? revision-prompt "do not force-push")))))))

(deftest genuine-falsifier-refusal-is-amended-once-and-then-closes
  ;; The refused and the amended commit are real shas in the token fixture
  ;; repo (initial-sha, then revised-sha with the selected updater row
  ;; marked done): the want path admits a mission observation only over
  ;; commits that exist there. Same scaffold as
  ;; rejected-review-is-revised-and-approved-once.
  (token-fixture/with-artifact
   (fn [initial-sha]
    (let [calls (atom 0)
          seen-commits (atom [])
          token-repo (io/file observation-checks/repo-root "futon2")
          pre-author-sha (token-fixture/command token-repo "rev-parse" "HEAD~1")
          mission-path (io/file token-repo
                                "holes/missions/M-aif-policy-conditioned-eig.md")
          selected-text (slurp mission-path)
          _ (spit mission-path
                  (str/replace
                   (slurp mission-path)
                   "- [ ] **Mint the shared posterior updater, then unify the two paths through"
                   "- [x] **Mint the shared posterior updater, then unify the two paths through"))
          _ (token-fixture/command token-repo "add" ".")
          _ (token-fixture/command
             token-repo "-c" "user.name=Fixture"
             "-c" "user.email=fixture@example.invalid"
             "commit" "-qm" "complete selected updater want")
          revised-sha (token-fixture/command token-repo "rev-parse" "HEAD")
          evidence-root (io/file (.getParentFile token-repo)
                                 "revision-evidence")
          _ (.mkdirs evidence-root)
          production-complete d-task/complete!
          observed-heads (atom [pre-author-sha initial-sha])
          refusal {:status :refused
                   :reason :reviewer-falsifier-applicable-check-failed
                   :failed-checks [:selected-want-accounting]
                   :receipt {:receipt/id "falsifier-first"}}
          {:keys [result dispatches grounded]}
          (binding [cascade-sources/*code-roots*
                    ["test/fixtures/library-pins/r7fc6a050"
                     "test/fixtures/library-pins/current"]]
            (with-redefs [d-task/complete!
                          (fn [root captured expected data _read-job]
                            (runner-fixture/complete-occurrence-bound-task!
                             production-complete root captured expected data))
                          runner/refuse-on-runner-source-drift! (constantly nil)
                          reviewer-falsifier/verify
                          (fn [_candidate inputs]
                            (swap! seen-commits conj (:commit inputs))
                            (if (= 1 (swap! calls inc))
                              refusal
                              {:status :verified :receipt/id "falsifier-amended"}))]
              (run-revision-attempt
               ["FULL_LOOP_REVIEW: APPROVE"
                "FULL_LOOP_REVIEW: APPROVE\nAmended artifact independently verified."]
               {:revision-rounds 1
                :author-commits [initial-sha revised-sha]
                :want-mission (token-mission mission-path selected-text)
                :runner-options
                (merge
                 (real-mission-runner-options mission-path)
                 {:target-repo-fn (fn [& _] (.getPath token-repo))
                  :repo-head-observation-fn
                  (fn [repo]
                    (let [head (or (first @observed-heads) initial-sha)]
                      (swap! observed-heads #(if (next %) (subvec % 1) %))
                      {:repo repo :head head :observed-at-ms 1000}))
                  :resolve-build-fn
                  (fn [_] {:repo (.getPath token-repo)
                           :files ["unrelated.clj"]})
                  :d-task-evidence-root (.getPath evidence-root)})})))
          build (get-in result [:checkpoints :build :judgment])]
      (is (not= initial-sha revised-sha)
          "the refused and the amended commit are two different commits")
      (is (= :grounded-change (:outcome result))
          "a passed amended artifact continues through grounding and close")
      (is (= 2 @calls) "the falsifier is rerun exactly once after amendment")
      (is (= [initial-sha revised-sha] @seen-commits)
          "the rerun falsifies the amended commit, not the refused one")
      (is (= [initial-sha revised-sha] (:commits build)))
      (is (= :verified
             (get-in build [:validation :reviewer-falsifier-verification :status])))
      (is (= [:refused :verified]
             (mapv #(get-in % [:verification :status])
                   (get-in build [:validation :reviewer-falsifier-attempts]))))
      (is (= ["zai-5" "codex-7" "zai-5" "codex-7"]
             (mapv :agent dispatches)))
      (is (= 1 (count grounded)))))))

(deftest second-genuine-falsifier-refusal-keeps-terminal-failure
  (let [calls (atom 0)
        refusal (fn [receipt-id]
                  {:status :refused
                   :reason :reviewer-falsifier-applicable-check-failed
                   :failed-checks [:selected-want-accounting]
                   :receipt {:receipt/id receipt-id}})
        {:keys [result grounded]}
        (with-redefs-fn
          {#'runner/refuse-on-runner-source-drift! (constantly nil)
           #'reviewer-falsifier/verify
           (fn [_candidate _inputs]
             (refusal (str "falsifier-" (swap! calls inc))))}
          #(run-revision-attempt
            ["FULL_LOOP_REVIEW: APPROVE"
             "FULL_LOOP_REVIEW: APPROVE\nAmended artifact independently verified."]
            {:revision-rounds 1
             :author-commits ["abc123" "def456"]}))]
    (is (= :build-failed (:outcome result)))
    (is (= :reviewer-falsifier-failed (get-in result [:data :failure-kind])))
    (is (= :reviewer-wait (get-in result [:data :failure-stage])))
    (is (= 2 @calls) "a second refusal terminates without a correction loop")
    (is (= [:refused :refused]
           (mapv #(get-in % [:verification :status])
                 (get-in result [:checkpoints :build :judgment :validation
                                 :reviewer-falsifier-attempts]))))
    (is (empty? grounded))))

(deftest second-rejection-closes-with-both-review-records
  (token-fixture/with-artifact
   (fn [initial-sha]
     (let [token-repo (io/file observation-checks/repo-root "futon2")
           pre-author-sha (token-fixture/command token-repo "rev-parse" "HEAD~1")
           mission-path (io/file token-repo
                                 "holes/missions/M-aif-policy-conditioned-eig.md")
           selected-text (slurp mission-path)
           _ (spit mission-path
                   (str/replace
                    (slurp mission-path)
                    "- [ ] **Mint the shared posterior updater, then unify the two paths through"
                    "- [x] **Mint the shared posterior updater, then unify the two paths through"))
           _ (token-fixture/command token-repo "add" ".")
           _ (token-fixture/command
              token-repo "-c" "user.name=Fixture"
              "-c" "user.email=fixture@example.invalid"
              "commit" "-qm" "complete selected updater want")
           revised-sha (token-fixture/command token-repo "rev-parse" "HEAD")
           evidence-root (io/file (.getParentFile token-repo)
                                  "second-rejection-evidence")
           _ (.mkdirs evidence-root)
           production-complete d-task/complete!
           observed-heads (atom [pre-author-sha initial-sha])
           {:keys [result deliveries dispatches cohort]}
           (binding [cascade-sources/*code-roots*
                     ["test/fixtures/library-pins/r7fc6a050"
                      "test/fixtures/library-pins/current"]]
             (with-redefs
               [d-task/complete!
                (fn [root captured expected data _read-job]
                  (runner-fixture/complete-occurrence-bound-task!
                   production-complete root captured expected data))]
               (run-revision-attempt
                ["FULL_LOOP_REVIEW: REQUEST_CHANGES first defect"
                 "FULL_LOOP_REVIEW: REJECT amendment still violates the contract"]
                {:author-commits [initial-sha revised-sha]
                 :want-mission (token-mission mission-path selected-text)
                 :runner-options
                 {:mission-fn
                  (token-mission-fn mission-path)
                  :construct-fn
                  (fn [entry]
                    {:construction-kind :revision-test
                     :capability-contract {:must :preserve-contract}
                     :shown [:P1]
                     :semilattice []
                     :selected-action (:action entry)})
                  :target-repo-fn (fn [& _] (.getPath token-repo))
                  :repo-head-observation-fn
                  (fn [repo]
                    (let [head (or (first @observed-heads) initial-sha)]
                      (swap! observed-heads #(if (next %) (subvec % 1) %))
                      {:repo repo :head head :observed-at-ms 1000}))
                  :resolve-build-fn
                  (fn [_] {:repo (.getPath token-repo)
                           :files ["unrelated.clj"]})
                  :d-task-evidence-root (.getPath evidence-root)}})))
           build (get-in result [:checkpoints :build :judgment])]
       (is (= :build-failed (:outcome result)))
       (assert-target-is-mission-and-cascade-named result dispatches)
       ;; item 19 (b''): a rejected want click still records its prediction
       ;; and the row's observation, beside the class it closed with
       (is (= (updater-want-outcome result selected-text :build-failed :build-failed)
              (closed-want-outcome cohort result)))
       (is (true? (get-in result [:data :artifact-binding :fresh-author?])))
       (is (= (get-in build [:validation :artifact-binding])
              (get-in result [:data :artifact-binding])))
       (is (= [:request-changes :reject]
              (mapv :verdict (:reviews build))))
       (is (= [:request-changes :reject]
              (mapv :verdict (get-in result [:data :reviews]))))
       (is (= :verified
              (get-in build [:validation :reviewer-falsifier-verification :status])))
       (is (= (:reviews build) (:reviews (first deliveries))))))))

(deftest review-failure-finding-carries-the-authority-qualified-attempt-id
  ;; r6 (2026-09-13): the review-failure finding recorded from the outer
  ;; catch was named by the bare per-cohort ordinal ("attempt-002"), which
  ;; collided with a July finding of the same name in the shared durable
  ;; store; the CREATE_NEW refusal then escaped to the initialization
  ;; boundary and the review verdict was mistyped :initialization-failed.
  ;; Review-failure findings must carry the same ea1 authority-qualified
  ;; attempt id that system-failure findings already carry.
  (let [root (.getPath (.toFile (Files/createTempDirectory
                                 "wm-r6-seam-" (make-array FileAttribute 0))))
        prereg-path (str root "/cohort.edn")
        _ (tiny-target-prereg prereg-path)
        _ (cohort/activate! prereg-path root)
        authority {:preregistration prereg-path :data-root root
                   :cohort-id :test-cohort-exhaustion
                   :sha256 (digest/sha256 (slurp prereg-path))}
        expected-id (:id (cohort/execution-identity
                          (:authority (cohort/execution-context authority))
                          "attempt-001"))
        findings (atom [])
        result
        (want-run
         (merge
          (isolated-runner-opts)
          {:cohort? true
           :execution-cohort authority
           :revision-rounds 0
           :repair-open-fn (constantly [])
           :repair-record-fn (fn [finding]
                               (swap! findings conj finding)
                               (assoc finding :repair/id "captured-review-finding"))
           :trace-fn (constantly "/tmp/r6-seam-trace.edn")
           :construct-fn (fn [_] {:shown [:P1] :psi :psi :cascade-score 1.0
                                  :semilattice [] :policy-holes []})
           :mission-fn (fn [target] {:id target})
           :dispatch-fn (fn [_ agent _ _ _]
                          {:job-id (if (= agent "zai-5")
                                     "author-job" "review-job")})
           :poll-fn (fn [_ job-id]
                      (if (= job-id "author-job")
                        {:job-id job-id :state "done" :artifact-ref "abc123"
                         :feature-card feature-card-claim
                         :execution successful-execution}
                        {:job-id job-id :state "done"
                         :execution successful-execution
                         :result-summary
                         "FULL_LOOP_REVIEW: REQUEST_CHANGES fail closed"}))
           :resolve-build-fn (fn [_] {:repo "/repo" :files ["src/real.clj"]})}))]
    (is (= :build-failed (:outcome result)))
    (is (= 1 (count @findings)))
    (let [finding (first @findings)]
      (is (= :request-changes (:review-verdict finding)))
      (is (re-matches #"ea1-[0-9a-f]{64}--attempt-001" (:attempt-id finding))
          "the finding is named by the authority-qualified execution identity")
      (is (= expected-id (:attempt-id finding)))
      (is (not= "attempt-001" (:attempt-id finding))
          "bare per-cohort ordinals collide across cohorts in the shared store"))))

(deftest zero-revision-rounds-preserve-single-shot-records
  (let [{:keys [result phases dispatches]}
        (run-revision-attempt
         ["FULL_LOOP_REVIEW: REQUEST_CHANGES no revision permitted"]
         {:revision-rounds 0})
        build (get-in result [:checkpoints :build :judgment])]
    (is (= :build-failed (:outcome result)))
    (is (= ["abc123"] (:commits build)))
    (is (not (contains? build :revision)))
    (is (not (contains? build :reviews)))
    (is (= ["zai-5" "codex-7"] (mapv :agent dispatches)))
    (is (empty? (filter #(str/includes? (name (:phase %)) "revision")
                        phases)))))

(deftest first-review-approval-skips-revision-machinery
  ;; attempt-003, 2026-10-11: the bare harness predated the reviewer-falsifier
  ;; gate (907c151b3) and supplied none of its inputs, so a first-review
  ;; approval was refused as :build-failed for fixture reasons.  The falsifier
  ;; inputs travel the same authoritative carriers the revision sibling uses:
  ;; a real mission entry (standing), the cascade construction's selected
  ;; action (selected-want identity), and D-task measurements at the author's
  ;; commit (evidence authority).
  (token-fixture/with-artifact
   (fn [pre-author-sha]
     (let [token-repo (io/file observation-checks/repo-root "futon2")
           mission-path (io/file token-repo
                                 "holes/missions/M-aif-policy-conditioned-eig.md")
           selected-text (slurp mission-path)
           _ (spit mission-path
                   (str/replace
                    (slurp mission-path)
                    "- [ ] **Mint the shared posterior updater, then unify the two paths through"
                    "- [x] **Mint the shared posterior updater, then unify the two paths through"))
           _ (token-fixture/command token-repo "add" ".")
           _ (token-fixture/command
              token-repo "-c" "user.name=Fixture"
              "-c" "user.email=fixture@example.invalid"
              "commit" "-qm" "complete selected updater want")
           approved-sha (token-fixture/command token-repo "rev-parse" "HEAD")
           evidence-root (io/file (.getParentFile token-repo)
                                  "first-approval-evidence")
           _ (.mkdirs evidence-root)
           production-complete d-task/complete!
           {:keys [result phases dispatches cohort]}
           (binding [cascade-sources/*code-roots*
                     ["test/fixtures/library-pins/r7fc6a050"
                      "test/fixtures/library-pins/current"]]
             (with-redefs [d-task/complete!
                           (fn [root captured expected data _read-job]
                             (runner-fixture/complete-occurrence-bound-task!
                              production-complete root captured expected data))]
               (run-revision-attempt
                ["FULL_LOOP_REVIEW: APPROVE"]
                {:author-commits [approved-sha]
                 :want-mission (token-mission mission-path selected-text)
                 :runner-options
                 {:mission-fn
                  (token-mission-fn mission-path)
                  :construct-fn
                  (fn [entry]
                    {:construction-kind :revision-test
                     :capability-contract {:must :preserve-contract}
                     :shown [:P1]
                     :semilattice []
                     :selected-action (:action entry)})
                  :target-repo-fn (fn [& _] (.getPath token-repo))
                  :repo-head-observation-fn
                  (fn [repo]
                    {:repo repo :head pre-author-sha :observed-at-ms 1000})
                  :resolve-build-fn
                  (fn [_] {:repo (.getPath token-repo)
                           :files ["unrelated.clj"]})
                  :d-task-evidence-root (.getPath evidence-root)}})))
           build (get-in result [:checkpoints :build :judgment])]
       ;; item 26 slice B1: the selected row's mission observation went
       ;; false -> true at the approved commit, so the want click closes
       ;; :grounded-change (before B1 the four-element product clause gave
       ;; :grounded-progress)
       (is (= :grounded-change (:outcome result)))
       (assert-target-is-mission-and-cascade-named result dispatches)
       ;; item 26 slice A: the selected row's hole id rides beside the
       ;; selected action, keyed by its row-id, and the action has no copy
       (let [judgment (get-in result [:checkpoints :selection :judgment])
             row (some #(when (str/includes? (:text %) "Mint the shared posterior updater") %)
                       (mission-hole-wants/current-checkboxes token-fixture/target selected-text))
             selected-row-id (row-id/row-id token-fixture/target (:text row))
             action (:selected-action judgment)
             receipt (get-in result [:checkpoints :build :judgment :validation
                                     :mission-observation])]
         (is (= {selected-row-id (:id row)}
                (:want-holes judgment)))
         (is (not (contains? (:selected-action judgment) :want-holes)))
         ;; item 26 slice B1: the rule's whole output is on the close judgment
         (is (= {:class :grounded-change :reason nil :rows [selected-row-id]}
                (get-in (cohort/read-edn (io/file (:root cohort) "test-cohort-exhaustion"
                                                  (:attempt-id result) "007-closed.edn"))
                        [:payload :judgment :want-close])))
         ;; item 19 (b''): the prediction and the observation in one record;
         ;; the ratio survives the close file's EDN round trip
         (let [recorded (closed-want-outcome cohort result)]
           (is (= (updater-want-outcome result selected-text
                                        :grounded-change :grounded-change)
                  recorded))
           (is (ratio? (get-in recorded [:predicted :acceptance-chance]))))
         ;; a judgment whose :selected-action is not the action being closed
         ;; leaves the old path in force: no want-close, and the old classifier
         ;; on the judgment's action gives :grounded-progress
         (let [other (assoc action :wants ["M-aif-policy-conditioned-eig#000000000000"])]
           (is (map? (#'runner/want-close-for :grounded-change judgment action action receipt))
               "the same inputs with the closed action equal to the selected one do apply")
           (is (nil? (#'runner/want-close-for :grounded-change judgment action other receipt)))
           (is (= :grounded-progress
                  (runner/classify-grounded-outcome :grounded-change action {})))))
       (is (= [approved-sha] (:commits build)))
       (is (not (contains? build :revision)))
       (is (= :verified
              (get-in build [:validation :reviewer-falsifier-verification :status]))
           "first-review approval reaches the falsifier honestly and passes it")
       (is (= ["zai-5" "codex-7"] (mapv :agent dispatches)))
       (is (empty? (filter #(#{:revision-dispatch :revision-wait :revision-build
                              :re-review-dispatch :re-review-wait}
                            (:phase %))
                           phases)))))))

;; B1 follow-up (OPTIONS-wm, "which record says a selected want was
;; reached", (ii), ordering (1)): the want close's grant is checked against
;; the close-time accounting, computed once before the class on a mission
;; close and reused for the record

(defn- first-review-want-click
  "The first-review want click of first-review-approval-skips-revision-
  machinery, with every call of selected-want-outcome/receipt and
  run-output/receipt recorded in order as {:in :out}. WITHHOLD-DEMO? drops
  :demo-receipt from the accounting's input (a test-local redef)."
  [withhold-demo?]
  (token-fixture/with-artifact
   (fn [pre-author-sha]
     (let [token-repo (io/file observation-checks/repo-root "futon2")
           mission-path (io/file token-repo
                                 "holes/missions/M-aif-policy-conditioned-eig.md")
           selected-text (slurp mission-path)
           _ (spit mission-path
                   (str/replace
                    (slurp mission-path)
                    "- [ ] **Mint the shared posterior updater, then unify the two paths through"
                    "- [x] **Mint the shared posterior updater, then unify the two paths through"))
           _ (token-fixture/command token-repo "add" ".")
           _ (token-fixture/command
              token-repo "-c" "user.name=Fixture"
              "-c" "user.email=fixture@example.invalid"
              "commit" "-qm" "complete selected updater want")
           approved-sha (token-fixture/command token-repo "rev-parse" "HEAD")
           evidence-root (io/file (.getParentFile token-repo)
                                  "first-approval-evidence")
           _ (.mkdirs evidence-root)
           production-complete d-task/complete!
           production-accounting selected-want-outcome/receipt
           production-run-output run-output/receipt
           accounting-calls (atom [])
           run-output-calls (atom [])
           run (binding [cascade-sources/*code-roots*
                         ["test/fixtures/library-pins/r7fc6a050"
                          "test/fixtures/library-pins/current"]]
                 (with-redefs [d-task/complete!
                               (fn [root captured expected data _read-job]
                                 (runner-fixture/complete-occurrence-bound-task!
                                  production-complete root captured expected data))
                               selected-want-outcome/receipt
                               (fn [input]
                                 (let [input (if withhold-demo?
                                               (dissoc input :demo-receipt)
                                               input)
                                       out (production-accounting input)]
                                   (swap! accounting-calls conj {:in input :out out})
                                   out))
                               run-output/receipt
                               (fn [result commit]
                                 (let [out (production-run-output result commit)]
                                   (swap! run-output-calls conj
                                          {:in [result commit] :out out})
                                   out))]
                   (run-revision-attempt
                    ["FULL_LOOP_REVIEW: APPROVE"]
                    {:author-commits [approved-sha]
                     :want-mission (token-mission mission-path selected-text)
                     :runner-options
                     {:mission-fn
                      (token-mission-fn mission-path)
                      :construct-fn
                      (fn [entry]
                        {:construction-kind :revision-test
                         :capability-contract {:must :preserve-contract}
                         :shown [:P1]
                         :semilattice []
                         :selected-action (:action entry)})
                      :target-repo-fn (fn [& _] (.getPath token-repo))
                      :repo-head-observation-fn
                      (fn [repo]
                        {:repo repo :head pre-author-sha :observed-at-ms 1000})
                      :resolve-build-fn
                      (fn [_] {:repo (.getPath token-repo)
                               :files ["unrelated.clj"]})
                      :d-task-evidence-root (.getPath evidence-root)}})))
           row (some #(when (str/includes? (:text %) "Mint the shared posterior updater") %)
                     (mission-hole-wants/current-checkboxes token-fixture/target selected-text))]
       (assoc run
              :selected-row-id (row-id/row-id token-fixture/target (:text row))
              :accounting-calls @accounting-calls
              :run-output-calls @run-output-calls
              :production-accounting production-accounting)))))

(defn- closed-judgment [cohort result]
  (get-in (cohort/read-edn (io/file (:root cohort) "test-cohort-exhaustion"
                                    (:attempt-id result) "007-closed.edn"))
          [:payload :judgment]))

(deftest want-click-accounting-is-computed-once-before-the-class
  (let [{:keys [result cohort accounting-calls run-output-calls selected-row-id
                production-accounting]}
        (first-review-want-click false)
        judgment (closed-judgment cohort result)
        ;; the early call is the one accounting call that carries a demo
        ;; receipt (the review-time call carries none)
        close-calls (filterv #(contains? (:in %) :demo-receipt) accounting-calls)
        early (first close-calls)
        early-demo (get-in early [:in :demo-receipt])
        ;; the demo receipt the run record's :run-output projection builds
        ;; from the final outcome is the run-output call after the early one
        final-demo (:out (second run-output-calls))
        ;; what today's call at the old site would compute: the early input
        ;; plus the token comparison and the final demo receipt
        recomputed (production-accounting
                    (assoc (:in early)
                           :token-comparison (:token-outcome-comparison result)
                           :demo-receipt final-demo))]
    (println "PROBE accounting-calls"
             (pr-str (mapv #(select-keys (:out %) [:status :by-class]) accounting-calls)))
    (println "PROBE early-has-token-comparison" (contains? (:in early) :token-comparison))
    (println "PROBE run-output-calls"
             (pr-str (mapv #(select-keys (:out %) [:status :demo]) run-output-calls)))
    (println "PROBE early" (pr-str (select-keys (:out early) [:status :by-class :receipt/id])))
    (println "PROBE recomputed" (pr-str (select-keys recomputed [:status :by-class :receipt/id])))
    (println "PROBE want-close" (pr-str (:want-close judgment)))
    (is (= :grounded-change (:outcome result)))
    (is (= 1 (count close-calls)) "one close-time accounting call, reused for the record")
    (is (not (contains? (:in early) :token-comparison)))
    (is (= (:out early) recomputed)
        "on a mission close the accounting does not depend on the token comparison or the final outcome")
    (is (= (:out early) (:selected-want-outcomes judgment)))
    (is (= ((juxt :status #(get-in % [:demo :pointer])) early-demo)
           ((juxt :status #(get-in % [:demo :pointer])) final-demo)))
    (is (= :present (:status final-demo)))
    (is (= [[["M-aif-policy-conditioned-eig" :hole/h8f60df9fb404]]]
           [(get-in (:out early) [:by-class :reached])]))
    (is (= {:class :grounded-change :reason nil :rows [selected-row-id]}
           (:want-close judgment)))))

(deftest want-click-with-a-checkbox-only-row-closes-progress
  (let [{:keys [result cohort accounting-calls selected-row-id]}
        (first-review-want-click true)
        judgment (closed-judgment cohort result)]
    (println "PROBE outcome" (:outcome result))
    (println "PROBE want-close" (pr-str (:want-close judgment)))
    (println "PROBE accounting"
             (pr-str (select-keys (:selected-want-outcomes judgment) [:status :by-class])))
    (println "PROBE accounting-calls" (count accounting-calls))
    (is (= :grounded-progress (:outcome result)))
    (is (= {:class :grounded-progress :reason :selected-row-not-reached
            :rows [selected-row-id] :accounting {selected-row-id :checkbox-only}}
           (:want-close judgment)))
    (is (= [["M-aif-policy-conditioned-eig" :hole/h8f60df9fb404]]
           (get-in judgment [:selected-want-outcomes :by-class :checkbox-only])))
    (is (= :grounded-progress (get-in judgment [:want-outcome :class]))
        ":want-outcome's class follows the final class")
    (is (= :grounded-change (get-in judgment [:want-outcome :requested-outcome])))))

(deftest negative-review-without-findings-does-not-spend-revision-round
  ;; RED-SUITES-2-C (claude-6, 2026-11-05): this fixture's artifact also
  ;; fails the machine reviewer falsifier, and since 42598530e a genuine
  ;; falsifier failure (:reviewer-falsifier-applicable-check-failed) earns
  ;; one revision round of its own. That round is correct, but it is not
  ;; what this test is about, so the falsifier passes here and only the
  ;; human reviewer's bare REQUEST_CHANGES is left to (not) authorize a turn.
  (let [falsifier-calls (atom 0)
        {:keys [result phases dispatches]}
        (with-redefs-fn
          {#'runner/refuse-on-runner-source-drift! (constantly nil)
           #'reviewer-falsifier/verify
           (fn [_candidate _inputs]
             (swap! falsifier-calls inc)
             {:status :verified :receipt/id "falsifier-passes"})}
          #(run-revision-attempt ["FULL_LOOP_REVIEW: REQUEST_CHANGES"]))]
    (is (pos? @falsifier-calls) "the machine falsifier ran and passed")
    (is (= :build-failed (:outcome result)))
    (is (= ["zai-5" "codex-7"] (mapv :agent dispatches)))
    (is (empty? (filter #(#{:revision-dispatch :revision-wait :revision-build
                            :re-review-dispatch :re-review-wait}
                          (:phase %))
                        phases)))))

(deftest fresh-author-rejects-repo-head-disagreeing-with-claimed-artifact
  (let [events (atom [])
        resolved (atom nil)
        dispatches (atom [])
        result
        (want-run
         (merge
          (isolated-runner-opts)
          {:repair-open-fn (constantly [])
           :trace-fn (constantly "/tmp/artifact-binding-trace.edn")
           :construct-fn (fn [_] {:shown [] :policy-holes []})
           :target-repo-fn (fn [& _] "/repo")
           :repo-head-observation-fn
           (fn [repo]
             (swap! events conj :pre-dispatch-head)
             {:repo repo :head "base000" :observed-at-ms 1000})
           :author-artifact-observer-fn
           (fn [repo before author-job]
             (swap! events conj :post-author-head)
             {:fresh-author? true :repo repo
              :pre-dispatch-head (:head before)
              :observed-head "observed456"
              :author-window-start-ms 1000
              :author-window-end-ms 2000
              :text-artifact-ref (:artifact-ref author-job)
              :corroborates? false :disagreement? true
              :commit "observed456"})
           :dispatch-fn
           (fn [_ agent _ _ prompt]
             (swap! events conj (if (= agent "zai-5")
                                  :author-dispatch :reviewer-dispatch))
             (swap! dispatches conj {:agent agent :prompt prompt})
             {:job-id (if (= agent "zai-5") "author-job" "review-job")})
           :poll-fn
           (fn [_ job-id]
             (if (= job-id "author-job")
               {:job-id job-id :state "done" :artifact-ref "facade01234567890abcdef1234567890abcdef1"
                :feature-card feature-card-claim
                :execution successful-execution}
               {:job-id job-id :state "done"
                :execution successful-execution
                :result-summary "FULL_LOOP_REVIEW: APPROVE"}))
           :resolve-build-fn
           (fn [commit]
             (reset! resolved commit)
             {:repo "/repo" :files ["src/observed.clj"]})
           :ground-fn
           (fn [& _] {:resolved? true :dial-moved? true
                      :implementation-id "observed-impl"})}))]
    (is (= :build-failed (:outcome result)))
    (is (= :artifact-binding-mismatch (get-in result [:data :failure-kind])))
    (is (nil? @resolved))
    (is (= [:pre-dispatch-head :author-dispatch :post-author-head] @events))
    (is (= ["zai-5"] (mapv :agent @dispatches)))))

(deftest fresh-artifact-observation-validates-delta-ancestry-and-time-window
  (let [base-opts {:repo-head-observation-fn
                   (fn [repo] {:repo repo :head "observed456"
                               :observed-at-ms 2000})
                   :resolve-commit-sha-fn
                   (fn [_ commit] (when (= commit "facade01234567890abcdef1234567890abcdef1") "observed456"))
                   :ancestor-fn (fn [_ ancestor descendant]
                                  (and (= ancestor "base000")
                                       (= descendant "observed456")))
                   :commit-time-ms-fn (fn [& _] 1500)}
        before {:repo "/repo" :head "base000" :observed-at-ms 1000}
        binding (runner/fresh-artifact-binding
                 base-opts "/repo" before
                 {:artifact-ref "facade01234567890abcdef1234567890abcdef1"})]
    (is (= "observed456" (:commit binding)))
    (is (:descendant? binding))
    (is (:in-author-window? binding))
    (is (:corroborates? binding))
    (is (false? (:disagreement? binding)))
    (is (nil? (:commit
               (runner/fresh-artifact-binding
                (assoc base-opts :commit-time-ms-fn (fn [& _] 500000))
                "/repo" before {:artifact-ref "facade01234567890abcdef1234567890abcdef1"})))
        "a changed descendant outside the tolerated author window is rejected")))

(deftest artifact-binding-corroborates-the-authors-done-line-not-the-job-stamp
  ;; attempt-002, 2026-09-13: Agency stamps the job's :artifact-ref with the
  ;; pre-dispatch head, so an author who really commits was condemned as a
  ;; mismatch.  The DONE line's sha is the author's claim.
  (let [opts {:repo-head-observation-fn
              (fn [repo] {:repo repo :head "authored789" :observed-at-ms 2000})
              :resolve-commit-sha-fn
              (fn [_ commit] (when (= commit "9a6a012f") "authored789"))
              :ancestor-fn (fn [_ ancestor descendant]
                             (and (= ancestor "base000") (= descendant "authored789")))
              :commit-time-ms-fn (fn [& _] 1500)}
        before {:repo "/repo" :head "base000" :observed-at-ms 1000}
        binding (runner/fresh-artifact-binding
                 opts "/repo" before
                 {:artifact-ref "base000"
                  :events [{:type "text"
                            :text "validations pass\nFULL_LOOP_AUTHOR: DONE 9a6a012f"}]})]
    (is (= "9a6a012f" (:text-artifact-ref binding))
        "the claim comes from the DONE line, not the dispatch-time job stamp")
    (is (= "authored789" (:commit binding)))
    (is (:corroborates? binding))
    (is (false? (:disagreement? binding)))))

(deftest artifact-binding-resolves-unambiguous-structured-abbreviation
  (let [full "05d8898904e0aeacf0db9fcc7078162f1ddffcf2"
        bad-expansion "05d88989975d3f82a74c3d8a1c20822be915282a"
        opts {:repo-head-observation-fn
              (fn [repo] {:repo repo :head full :observed-at-ms 2000})
              :resolve-commit-sha-fn
              (fn [_ ref] (when (= ref "05d88989") full))
              :ancestor-fn (fn [_ ancestor descendant]
                             (and (= ancestor "base000") (= descendant full)))
              :commit-time-ms-fn (fn [& _] 1500)}
        before {:repo "/repo" :head "base000" :observed-at-ms 1000}
        binding (runner/fresh-artifact-binding
                 opts "/repo" before
                 {:artifact-ref "05d88989"
                  :result (str "Committed `05d88989`.\n\n"
                               "FULL_LOOP_AUTHOR: DONE " bad-expansion)})]
    (is (= full (:commit binding)))
    (is (= "05d88989" (:text-artifact-ref binding)))
    (is (= bad-expansion (:reported-text-artifact-ref binding)))
    (is (= :job-artifact-ref (:resolved-from binding)))
    (is (= :resolved (:claim-resolution binding)))
    (is (false? (:disagreement? binding)))))

(deftest artifact-binding-distinguishes-unresolved-from-disagreement
  (let [opts {:repo-head-observation-fn
              (fn [repo] {:repo repo :head "observed456" :observed-at-ms 2000})
              :resolve-commit-sha-fn
              (fn [_ ref] (case ref "deadbeef" "different-full" nil))
              :ancestor-fn (fn [_ ancestor descendant]
                             (or (and (= ancestor "base000")
                                      (= descendant "observed456"))
                                 (and (= ancestor "base000")
                                      (= descendant "different-full"))))
              :commit-time-ms-fn (fn [& _] 1500)}
        before {:repo "/repo" :head "base000" :observed-at-ms 1000}
        failure (fn [ref]
                  (try (runner/fresh-artifact-binding
                        opts "/repo" before {:artifact-ref ref})
                       nil
                       (catch clojure.lang.ExceptionInfo e (ex-data e))))
        unknown (failure "0badc0de")
        different (failure "deadbeef")]
    (is (= :artifact-ref-unresolved (:failure-kind unknown)))
    (is (= "0badc0de" (get-in unknown [:artifact-binding
                                        :text-artifact-ref])))
    (is (= :unresolved (get-in unknown [:artifact-binding
                                        :claim-resolution])))
    (is (false? (get-in unknown [:artifact-binding :disagreement?])))
    (is (= :artifact-binding-mismatch (:failure-kind different)))
    (is (true? (get-in different [:artifact-binding :disagreement?])))))

(deftest artifact-binding-refuses-an-actually-ambiguous-abbreviation
  ;; These are two valid commit objects whose independently computed SHA-1s
  ;; share the seven-hex prefix bd4109e.  Put both into a fixture repository
  ;; so the production git rev-parse seam, rather than an authored resolver
  ;; stub, proves that an ambiguous abbreviation does not resolve.
  (let [repo-file (.toFile (Files/createTempDirectory
                            "wm-ambiguous-commit-"
                            (make-array FileAttribute 0)))
        repo (.getPath repo-file)
        tree "4b825dc642cb6eb9a060e54bf8d69288fbee4904"
        commit-body (fn [stamp]
                      (str "tree " tree "\n"
                           "author Test <t@example.com> " stamp " +0000\n"
                           "committer Test <t@example.com> " stamp " +0000\n\n"
                           "ambiguous " stamp "\n"))]
    (try
      (is (zero? (:exit (shell/sh "git" "-C" repo "init" "-q"))))
      (is (= tree (str/trim (:out (shell/sh "git" "-C" repo
                                             "hash-object" "-w" "-t" "tree"
                                             "--stdin" :in "")))))
      (is (= "bd4109eaa62d7222dc82cec5ff425fdf25d4bbbb"
             (str/trim (:out (shell/sh "git" "-C" repo "hash-object" "-w"
                                       "-t" "commit" "--stdin"
                                       :in (commit-body 973))))))
      (is (= "bd4109e0bfc3adec9df7828cef12e2f2febce419"
             (str/trim (:out (shell/sh "git" "-C" repo "hash-object" "-w"
                                       "-t" "commit" "--stdin"
                                       :in (commit-body 13806))))))
      (let [failure
            (try
              (runner/fresh-artifact-binding
               {:repo-head-observation-fn
                (fn [_] {:repo repo :head "feedface" :observed-at-ms 2000})
                :ancestor-fn (constantly true)
                :commit-time-ms-fn (fn [& _] 1500)}
               repo {:repo repo :head "base000" :observed-at-ms 1000}
               {:artifact-ref "bd4109e"})
              nil
              (catch clojure.lang.ExceptionInfo e (ex-data e)))]
        (is (= :artifact-ref-unresolved (:failure-kind failure)))
        (is (= "bd4109e" (get-in failure [:artifact-binding
                                           :reported-text-artifact-ref])))
        (is (= "bd4109e" (get-in failure [:artifact-binding
                                           :text-artifact-ref])))
        (is (= :unresolved (get-in failure [:artifact-binding
                                            :claim-resolution])))
        (is (false? (get-in failure [:artifact-binding :disagreement?]))))
      (finally
        (doseq [f (reverse (file-seq repo-file))]
          (io/delete-file f true))))))

(deftest artifact-binding-takes-the-final-done-line-over-quoted-prior-rounds
  ;; Revision prompts quote the previous round's findings verbatim, so a
  ;; reply can carry an earlier round's DONE line (and prose shas such as
  ;; "base head 2e5e7409") ahead of the author's own final declaration.
  ;; The final DONE line is the authoritative claim; prose shas and quoted
  ;; earlier DONE lines must not be corroborated.
  (let [opts {:repo-head-observation-fn
              (fn [repo] {:repo repo :head "final789" :observed-at-ms 2000})
              :resolve-commit-sha-fn
              (fn [_ commit] (when (= commit "beadfeed") "final789"))
              :ancestor-fn (fn [_ ancestor descendant]
                             (and (= ancestor "2e5e7409") (= descendant "final789")))
              :commit-time-ms-fn (fn [& _] 1500)}
        before {:repo "/repo" :head "2e5e7409" :observed-at-ms 1000}
        reply (str "Round 1 findings (quoted): committed at the target "
                   "repository on base head 2e5e7409, reply ended\n"
                   "FULL_LOOP_AUTHOR: DONE 9a6a012f\n"
                   "Round 2: addressed findings in a follow-up commit.\n"
                   "FULL_LOOP_AUTHOR: DONE beadfeed")
        binding (runner/fresh-artifact-binding
                 opts "/repo" before
                 {:artifact-ref "2e5e7409"
                  :events [{:type "text" :text reply}]})]
    (is (= "beadfeed" (:text-artifact-ref binding))
        "the last DONE line wins over quoted prior rounds and prose shas")
    (is (= "final789" (:commit binding)))
    (is (:corroborates? binding))
    (is (false? (:disagreement? binding)))))

(deftest artifact-binding-reads-a-done-line-surviving-only-in-the-full-result
  ;; attempt-003 round 2: Agency trims event text at ~2000 chars, so the DONE
  ;; line at the end of a long reply survives only in :result.
  (let [opts {:repo-head-observation-fn
              (fn [repo] {:repo repo :head "revised123" :observed-at-ms 2000})
              :resolve-commit-sha-fn
              (fn [_ commit] (when (= commit "33ca99b0") "revised123"))
              :ancestor-fn (fn [_ ancestor descendant]
                             (and (= ancestor "prior000") (= descendant "revised123")))
              :commit-time-ms-fn (fn [& _] 1500)}
        before {:repo "/repo" :head "prior000" :observed-at-ms 1000}
        long-reply (str (apply str (repeat 2500 "x"))
                        "\nFULL_LOOP_AUTHOR: DONE 33ca99b0")
        binding (runner/fresh-artifact-binding
                 opts "/repo" before
                 {:artifact-ref "prior000"
                  :result long-reply
                  :events [{:type "text" :text (subs long-reply 0 2000)}]})]
    (is (= "33ca99b0" (:text-artifact-ref binding)))
    (is (:corroborates? binding))
    (is (false? (:disagreement? binding)))))

(deftest artifact-binding-requires-a-resolvable-matching-claim
  ;; Round-2 contract change (repair-ea1-3f4cac): a claim that resolves as a
  ;; fresh descendant of the base and lies in the observed history
  ;; CORROBORATES even when concurrent commits moved HEAD past it -- that is
  ;; the author's genuine artifact. Only unresolvable or absent claims
  ;; mismatch; the concurrent-head shape itself no longer fails the author.
  (let [opts {:repo-head-observation-fn
              (fn [repo] {:repo repo :head "concurrent-head" :observed-at-ms 2000})
              :ancestor-fn (constantly true)
              :commit-time-ms-fn (constantly 1500)
              :resolve-commit-sha-fn (fn [_ ref] (when (= ref "author-sha") "author-head"))}
        before {:head "base" :observed-at-ms 1000}]
    (doseq [claim [nil "0badc0de"]]
      (let [failure (try
                      (runner/fresh-artifact-binding opts "/repo" before {:artifact-ref claim})
                      nil
                      (catch clojure.lang.ExceptionInfo e (ex-data e)))]
        (is (= :artifact-ref-unresolved (:failure-kind failure)))
        (is (= "concurrent-head" (get-in failure [:artifact-binding :observed-head])))
        (is (nil? (get-in failure [:artifact-binding :commit])))))
    (let [binding (runner/fresh-artifact-binding
                   opts "/repo" before {:artifact-ref "author-sha"})]
      (is (:corroborates? binding)
          "a resolvable in-history claim corroborates despite a moved HEAD")
      (is (= "author-head" (:commit binding))))))

(deftest artifact-binding-rejects-a-stale-out-of-window-claim
  ;; Round-2 review finding (repair-ea1-3f4cac, job invoke-1789420253972):
  ;; the moved-HEAD amendment validated only the observed head's timestamp,
  ;; so a pre-existing side-branch commit merged during the window -- a
  ;; descendant of the base, an ancestor of head, authored long before the
  ;; dispatch -- corroborated as the author's artifact. The returned commit
  ;; itself must lie in the author window.
  (let [timestamp-queries (atom [])
        opts {:repo-head-observation-fn
              (fn [repo] {:repo repo :head "concurrent-head" :observed-at-ms 2000})
              :ancestor-fn (constantly true)
              :commit-time-ms-fn (fn [_ commit]
                                   (swap! timestamp-queries conj commit)
                                   (if (= commit "5ca1e000") 500000000 1500))
              :resolve-commit-sha-fn (fn [_ ref] (when (= ref "5ca1e000") "5ca1e000"))}
        before {:head "base" :observed-at-ms 1000}
        failure (try
                  (runner/fresh-artifact-binding opts "/repo" before
                                                 {:artifact-ref "5ca1e000"})
                  nil
                  (catch clojure.lang.ExceptionInfo e (ex-data e)))]
    (is (= :artifact-binding-mismatch (:failure-kind failure)))
    (is (get-in failure [:artifact-binding :in-author-window?])
        "the observed head is fresh; it is the CLAIM that is stale")
    (is (false? (get-in failure [:artifact-binding :claim-in-author-window?]))
        "binding evidence distinguishes stale claim from fresh observed HEAD")
    (is (= 500000000 (get-in failure [:artifact-binding :claim-commit-time-ms])))
    (is (= ["concurrent-head" "5ca1e000"] @timestamp-queries)
        "freshness is queried for both HEAD and the commit actually returned")
    (is (nil? (get-in failure [:artifact-binding :commit])))))

(deftest narrated-artifact-without-new-repo-head-stops-before-review
  (let [dispatches (atom [])
        author-prompts (atom [])
        findings (atom [])
        result
        (want-run
         (merge
          (isolated-runner-opts)
          {:repair-open-fn (constantly [])
           :trace-fn (constantly "/tmp/artifact-binding-mismatch-trace.edn")
           :construct-fn (fn [_] {:shown [] :policy-holes []})
           :target-repo-fn (fn [& _] "/repo")
           :repo-head-observation-fn
           (fn [repo] {:repo repo :head "base000" :observed-at-ms 1000})
           :author-artifact-observer-fn
           (fn [repo before author-job]
             {:fresh-author? true :repo repo
              :pre-dispatch-head (:head before)
              :observed-head (:head before)
              :author-window-start-ms 1000
              :author-window-end-ms 2000
              :text-artifact-ref (:artifact-ref author-job)
              :corroborates? false :disagreement? false :commit nil})
           :dispatch-fn
           (fn [_ agent _caller _target prompt]
             (swap! dispatches conj agent)
             (swap! author-prompts conj prompt)
             {:job-id "author-job"})
           :poll-fn
           (fn [& _] {:job-id "author-job" :state "done"
                      :artifact-ref "facade01234567890abcdef1234567890abcdef1"})
           :repair-system-record-fn
           (fn [finding]
             (swap! findings conj finding)
             (assoc finding :repair/id "repair-artifact-binding"))}))]
    (is (= :build-failed (:outcome result)))
    (is (= :artifact-binding-mismatch
           (get-in result [:data :failure-kind])))
    (is (= ["zai-5"] @dispatches)
        "no reviewer is dispatched for an unobserved narrated artifact")
    (is (re-find #"TARGET REPOSITORY: \"/repo\""
                 (first @author-prompts))
        "dispatch tells the author which repository the artifact gate observes")
    (is (= :machine-failure (:repair-class (first @findings))))
    (is (= :artifact-binding-mismatch
           (:failure-kind (first @findings))))))

(deftest review-obligation-recording-cannot-mask-typed-revision-failure
  (let [recording-calls (atom [])
        result
        (with-redefs-fn
          {#'runner/refuse-on-runner-source-drift!
           (constantly {:runner/source-check :fixture-current})}
          #(want-run
            (merge
             (isolated-runner-opts)
             {:repair-open-fn (constantly [])
           :trace-fn (constantly "/tmp/review-recording-failure-trace.edn")
           :construct-fn
           (fn [_]
             (throw
              (ex-info
               "Revision artifact does not match the reviewed commit"
               {:outcome :build-failed
                :failure-kind :artifact-binding-mismatch
                :failure-stage :revision-build
                :commit "c"
                :review-job
                {:job-id "reviewer-falsifier/receipt-1"
                 :reviewer-falsifier/synthetic? true
                 :state "done"
                 :result-summary
                 "FULL_LOOP_REVIEW: REQUEST_CHANGES synthetic finding"}})))
           :repair-record-fn
           (fn [finding]
             (swap! recording-calls conj finding)
             (throw
              (ex-info "Stop-the-line finding lacks required provenance"
                       {:failure-kind :repair-finding-provenance-missing})))
              :repair-system-record-fn
              (fn [finding]
                (assoc finding :repair/id "repair-original-failure"))})))]
    (is (= :build-failed (:outcome result)))
    (is (= :artifact-binding-mismatch
           (get-in result [:data :failure-kind])))
    (is (= :revision-build (get-in result [:data :failure-stage])))
    (is (empty? @recording-calls)
        "synthetic falsifier jobs do not create independent-review obligations")))

(deftest review-obligation-recording-failure-is-retained-not-substituted
  (let [result
        (with-redefs-fn
          {#'runner/refuse-on-runner-source-drift!
           (constantly {:runner/source-check :fixture-current})}
          #(want-run
            (merge
             (isolated-runner-opts)
             {:repair-open-fn (constantly [])
           :trace-fn (constantly "/tmp/review-recording-failure-detail-trace.edn")
           :construct-fn
           (fn [_]
             (throw
              (ex-info
               "Revision artifact does not match the reviewed commit"
               {:outcome :build-failed
                :failure-kind :artifact-binding-mismatch
                :failure-stage :revision-build
                :commit "c"
                :review-job
                {:job-id "independent-review-1"
                 :state "done"
                 :result-summary
                 "FULL_LOOP_REVIEW: REQUEST_CHANGES independent finding"}})))
           :repair-record-fn
           (fn [_]
             (throw
              (ex-info "Stop-the-line finding lacks required provenance"
                       {:failure-kind :repair-finding-provenance-missing})))
              :repair-system-record-fn
              (fn [finding]
                (assoc finding :repair/id "repair-original-failure"))})))]
    (is (= :build-failed (:outcome result)))
    (is (= :artifact-binding-mismatch
           (get-in result [:data :failure-kind])))
    (is (= :revision-build (get-in result [:data :failure-stage])))
    (is (= :repair-finding-provenance-missing
           (get-in result [:data :review-finding-recording-failure
                           :data :failure-kind])))))

(deftest machine-repair-binds-to-failed-machine-repository
  (let [original-action {:type :advance-mission
                         :target "M-learning-loop"
                         :mission-path "/home/joe/code/futon5a/holes/missions/M-learning-loop.md"}
        obligation {:repair/id "repair-attempt-021-artifact-binding-mismatch"
                    :repair/class :machine-failure
                    :selected-entry {:action original-action}
                    :backtrace {:code-state {:repo "/home/joe/code/futon2"}}}
        entry {:action {:type :repair-machine-failure
                        :target (:repair/id obligation)
                        :repair-obligation obligation}}]
    (is (= "/home/joe/code/futon2"
           (#'runner/target-repository
            {} entry obligation {:repo "/home/joe/code/futon2"})))
    (is (= "/explicit-machine-repo"
           (#'runner/target-repository
            {} (assoc-in entry [:action :repair-obligation :machine-repo]
                         "/explicit-machine-repo")
            obligation {:repo "/home/joe/code/futon2"})))
    (is (= "/home/joe/code/futon5a"
           (#'runner/target-repository
            {} {:action original-action} nil {:repo "/home/joe/code/futon2"})))
    (is (= "/home/joe/code/futon5a"
           (#'runner/target-repository
            {} (assoc-in entry [:action :repair-obligation :repair/class]
                         :independent-review-failure)
            obligation {:repo "/home/joe/code/futon2"})))))

(defn- no-commit-author-opts
  "Runner opts whose author job completes without any observable commit;
  the job's text is supplied by the caller. Mirrors attempt-020's shape."
  [dispatches findings author-job]
  (merge
   (isolated-runner-opts)
   {:repair-open-fn (constantly [])
    :trace-fn (constantly "/tmp/author-refusal-trace.edn")
    :construct-fn (fn [_] {:shown [] :policy-holes []})
    :target-repo-fn (fn [& _] "/repo")
    :repo-head-observation-fn
    (fn [repo] {:repo repo :head "base000" :observed-at-ms 1000})
    :author-artifact-observer-fn
    (fn [repo before _author-job]
      {:fresh-author? true :repo repo
       :pre-dispatch-head (:head before)
       :observed-head (:head before)
       :author-window-start-ms 1000
       :author-window-end-ms 2000
       :corroborates? false :disagreement? false :commit nil})
    :dispatch-fn (fn [_ agent & _]
                   (swap! dispatches conj agent)
                   {:job-id "author-job"})
    :poll-fn (fn [& _] author-job)
    :repair-system-record-fn
    (fn [finding]
      (swap! findings conj finding)
      (assoc finding :repair/id "repair-under-test"))}))

(deftest typed-author-refusal-is-an-environmental-hold-not-a-machine-failure
  ;; Replays the attempt-020 misclassification (2026-07-16): the author ended
  ;; with the contract's own legal no-commit marker — REFUSE with a typed
  ;; reason, line-anchored mid-message, not in :result-summary — and the
  ;; runner filed it as a :build-failed machine failure demanding a repair
  ;; commit. A typed refusal is an agent declining: environmental hold.
  (let [dispatches (atom [])
        findings (atom [])
        result
        (want-run
         (no-commit-author-opts
          dispatches findings
          {:job-id "author-job" :state "done" :artifact-ref nil
           :result-summary "The loop is escalating — declining at the protocol level..."
           :events [{:type "text"
                     :text (str "Reasoning about why this must be declined.\n\n"
                                "FULL_LOOP_AUTHOR: REFUSE operator-engaged-concurrent-identity"
                                " — author is under live operator direction\n\n"
                                "Joe — this is your call and easily reversed.")}]}))]
    (is (= :guardrail-refusal (:outcome result)))
    (is (= :guardrail-refusal (get-in result [:data :failure-kind])))
    (is (= ["zai-5" "zai-5"] @dispatches)
        "one bounded correction is dispatched to the author, never a reviewer or third turn")
    (is (= :environmental-hold (:repair-class (first @findings)))
        "a typed refusal must not open a machine-failure repair")
    (is (= :guardrail-refusal (:failure-kind (first @findings))))
    (is (= (str "operator-engaged-concurrent-identity"
                " — author is under live operator direction")
           (get-in result [:data :error-data :refusal-reason]))
        "the typed reason is preserved for the morning brief")
    (is (= (str "operator-engaged-concurrent-identity"
                " — author is under live operator direction")
           (get-in result [:data :error-data :author-job
                           :guardrail-continuation :reason]))
        "the correction record retains the original typed diagnostic")))

(deftest bare-refusal-without-typed-reason-stays-build-failed
  ;; Fail-closed: the contract demands REFUSE <typed reason>; a bare marker
  ;; is unverifiable and keeps the machine-failure classification.
  (let [dispatches (atom [])
        findings (atom [])
        result
        (want-run
         (no-commit-author-opts
          dispatches findings
          {:job-id "author-job" :state "done" :artifact-ref nil
           :events [{:type "text" :text "FULL_LOOP_AUTHOR: REFUSE"}]}))]
    (is (= :build-failed (:outcome result)))
    (is (= :machine-failure (:repair-class (first @findings))))))

(deftest author-refusal-does-not-attribute-concurrent-head-movement
  ;; repair-attempt-001: another actor's documentation commit moved HEAD
  ;; while the author reported REFUSE. It must never become a review parcel.
  (doseq [[marker artifact expected expected-dispatches original-diagnostic]
          [["FULL_LOOP_AUTHOR: REFUSE :required-negative-controls-failed" nil
            :guardrail-refusal ["zai-5" "zai-5"]
            ":required-negative-controls-failed"]
           ["FULL_LOOP_AUTHOR: REFUSE" nil :build-failed ["zai-5"] nil]
           ;; :guardrail-refusal, not :build-failed: L5-25 (21c40aff1,
           ;; OrdinaryRefusalProseRef.lean) -- an Agency-extracted commit ref
           ;; is prose, so a typed REFUSE that mentions one is still a refusal.
           ["FULL_LOOP_AUTHOR: REFUSE :blocked" "98d0dcb" :guardrail-refusal
            ["zai-5" "zai-5"] ":blocked"]]]
    (let [dispatches (atom []) findings (atom []) observed (atom false)
          built (atom false)
          opts (assoc (no-commit-author-opts
                       dispatches findings
                       {:job-id "author-job" :state "done" :artifact-ref artifact
                        :events [{:type "text" :text marker}]})
                      :author-artifact-observer-fn
                      (fn [repo before _]
                        (reset! observed true)
                        {:fresh-author? true :repo repo
                         :pre-dispatch-head (:head before)
                         :observed-head "98d0dcb" :commit "98d0dcb"})
                      :resolve-build-fn
                      (fn [& _]
                        (reset! built true)
                        {:repo "/repo" :files ["unrelated-document.md"]}))
          result (want-run opts)]
      (is (= expected (:outcome result)))
      (is (false? @observed) "refusal is resolved before artifact observation")
      (is (false? @built) "no build is resolved for unrelated HEAD movement")
      (is (= expected-dispatches @dispatches)
          "typed refusals get exactly one author correction; no reviewer or third turn")
      (when original-diagnostic
        (is (= original-diagnostic
               (get-in result [:data :error-data :author-job
                               :guardrail-continuation :reason]))
            "the bounded correction retains the original typed diagnostic"))
      (when (= expected :build-failed)
        (is (= :invalid-author-refusal (get-in result [:data :failure-kind])))))))

(deftest refusal-contract-applies-to-every-author-phase
  (doseq [stage [:author-wait :revision-wait :build-cure-wait]]
    (let [job {:state "done" :events [{:type "text"
                                      :text "FULL_LOOP_AUTHOR: REFUSE :blocked"}]}
          failure (try (#'runner/throw-if-author-refused! job "repair-attempt-001" stage)
                       nil
                       (catch clojure.lang.ExceptionInfo e (ex-data e)))]
      (is (= :guardrail-refusal (:outcome failure)))
      (is (= stage (:failure-stage failure)))
      (is (= ":blocked" (:refusal-reason failure)))))
  (is (nil? (#'runner/throw-if-author-refused!
             {:events [{:type "text" :text "FULL_LOOP_AUTHOR: DONE abc123"}]}
             "repair-attempt-001" :author-wait))))

(deftest done-claim-without-verifiable-commit-stays-build-failed
  ;; Fail-closed: a DONE claim that repository observation cannot validate is
  ;; exactly the failure the machine-failure line exists for.
  (let [dispatches (atom [])
        findings (atom [])
        result
        (want-run
         (no-commit-author-opts
          dispatches findings
          {:job-id "author-job" :state "done" :artifact-ref nil
           :events [{:type "text"
                     :text "FULL_LOOP_AUTHOR: DONE abc123 (narrated, never pushed)"}]}))]
    (is (= :build-failed (:outcome result)))
    (is (= :machine-failure (:repair-class (first @findings))))
    (is (= ["zai-5"] @dispatches))))

(deftest non-infrastructure-author-failure-is-not-retried
  (let [dispatches (atom [])
        findings (atom [])
        result
        (want-run
         (no-commit-author-opts
          dispatches findings
          {:job-id "author-job" :state "failed"
           :terminal-code "agent-error"
           :terminal-message "author process failed"}))]
    (is (= :build-failed (:outcome result)))
    (is (= ["zai-5"] @dispatches))
    (is (= :build-failed (get-in result [:data :failure-kind])))))

(deftest cancelled-author-closes-distinctly-from-build-failure
  (let [dispatches (atom [])
        findings (atom [])
        result
        (want-run
         (no-commit-author-opts
          dispatches findings
          {:job-id "author-job" :state "cancelled"
           :terminal-code "operator-cancelled"
           :terminal-message "cancelled by joe"}))]
    (is (= :cancelled (:outcome result)))
    (is (= :operator-cancelled (get-in result [:data :failure-kind])))
    (is (= :author-wait (get-in result [:data :failure-stage])))
    (is (= :environmental-hold (:repair-class (first @findings))))
    (is (= ["zai-5"] @dispatches))))

(deftest open-repair-memory-preserves-selection-and-repair-requires-evaluator
  (let [stop-line {:repair/id "repair-failed-1"
                   :repair/status :open
                   :repair/class :machine-failure
                   :attempt-id "failed-1"
                   :failure-stage :reviewer-wait
                   :failure-kind :review-execution-evidence-missing
                   :failed-commit "bad123"
                   :review-verdict :request-changes
                   :review-text "trusted provenance is mandatory"
                   :discharge-contract
                   {:requires [:distinct-repair-commit :independent-review
                               :grounded-repair
                               :distinct-production-shaped-successor]
                    :artifact-shape :code-commit}
                   :selected-entry {:action {:type :address-sorry
                                             :target :sorry/g2}
                                    :controller-score 4.0}}
        follow-up (assoc stop-line
                         :repair/id "repair-failed-2"
                         :attempt-id "failed-2"
                         :failed-commit "bad789"
                         :review-text "caller-controlled identity is spoofable")
        unrelated (assoc stop-line
                         :repair/id "repair-other"
                         :attempt-id "failed-other"
                         :target :sorry/other
                         :review-text "unrelated finding")]
    (let [cohort (retention-cohort "open-repair-ordinary")
          {:keys [result]}
          (run-token-feature-card-attempt
           cohort (token-loop-exercised-decision)
           {:runner-options {:repair-open-fn
                             (constantly [unrelated stop-line follow-up])}})]
      (is (= :grounded-progress (:outcome result)))
      (is (= :verified
             (get-in result [:checkpoints :build :judgment :validation
                             :reviewer-falsifier-verification :status])))
      (is (= (:action (token-loop-exercised-decision))
             (get-in result [:checkpoints :selection :judgment :selected-action])))
      (is (= {:count 3 :ids ["repair-other" "repair-failed-1" "repair-failed-2"]}
             (get-in result [:checkpoints :selection :judgment :open-stop-lines]))))
    (let [cohort (retention-cohort "open-repair-selected")
          store-opts (hermetic/runner-repair-options)
          finding-file (io/file (:repair-root store-opts) "findings"
                                "repair-failed-1.edn")
          evaluator-runs (atom 0)
          _ (io/make-parents finding-file)
          _ (spit finding-file (pr-str stop-line))
          {:keys [result]}
          (run-token-feature-card-attempt
           cohort (token-loop-exercised-decision)
           {:runner-options
            (merge store-opts
                   {:repair-open-fn (constantly [unrelated stop-line follow-up])
                    :mission-fn (fn [target] {:id target})
                    :construct-fn runner/construct-for-decision
                    :repair-evaluators {}
                    :repair-evaluator-registry
                    {:test (fn [& _] (swap! evaluator-runs inc))}})})]
      (is (= :grounded-change (:outcome result)))
      (is (= :repair-machine-failure
             (get-in result [:checkpoints :selection :judgment :selected-action :type])))
      (is (= :pass
             (get-in result [:checkpoints :build :judgment :validation
                             :reviewer-falsifier :checks :work-evidence :status])))
      (is (= :verified
             (get-in result [:checkpoints :build :judgment :validation
                             :reviewer-falsifier-verification :status])))
      (is (= :evidence-unavailable (get-in result [:repair/discharge :status])))
      (is (zero? @evaluator-runs))
      (is (not (.exists (io/file (:repair-root store-opts) "implementations"
                                 "repair-failed-1.edn"))))
      (is (not (.exists (io/file (:repair-root store-opts) "resolutions"
                                 "repair-failed-1.edn"))))
      (let [sibling (assoc-in stop-line [:discharge-contract :requires]
                              [:distinct-repair-commit])
            sibling-result
            (:result
             (run-token-feature-card-attempt
              (retention-cohort "open-repair-sibling-contract")
              (token-loop-exercised-decision)
              {:runner-options
               (merge store-opts
                      {:repair-open-fn (constantly [sibling])
                       :mission-fn (fn [target] {:id target})
                       :construct-fn runner/construct-for-decision
                       :repair-evaluators {}})}))]
        (is (= :build-failed (:outcome sibling-result)))
        (is (= :repair-work-evidence-mismatch
               (get-in sibling-result [:data :error-data :reviewer-falsifier
                                       :checks :work-evidence :reason])))
        (is (zero? @evaluator-runs))))))

(deftest job-activity-prefers-the-latest-parseable-agency-event
  (let [started "2026-07-14T10:00:00Z"
        latest "2026-07-14T10:02:03.456Z"]
    (is (= (.toEpochMilli (Instant/parse latest))
           (runner/job-last-activity-ms
            {:created-at "not-a-timestamp"
             :started-at started
             :events [{:at "2026-07-14T10:01:00Z"}
                      {:at latest}
                      {:at nil}]})))
    (is (nil? (runner/job-last-activity-ms {:events [{:at "bad"}]})))))

(deftest long-author-completes-and-silence-is-only-evidence
  (let [clock (atom 0) observations (atom []) state (atom [])
        reads (atom 0)]
    (with-redefs [runner/read-job!
                  (fn [_ _]
                    {:job-id "long-author" :state (if (= 4 (swap! reads inc)) "done" "running")
                     :started-at "1970-01-01T00:00:00Z"})
                  runner/emit-phase! (fn [_ _ record] (swap! observations conj record))]
      (let [job (runner/poll-job!
                 {:agent-budget-ms 1 :agent-silence-ms 10 :poll-ms 1
                  :job-liveness/state state :now-ms-fn #(deref clock)
                  :poll-sleep-fn (fn [_] (swap! clock + 10))}
                 "long-author")]
        (is (= "done" (:state job)))
        (is (= 4 @reads))
        (is (= 1 (count @state)) "one observation per silent interval")
        (is (= {:kind :stalled-job :job-id "long-author" :job-state "running"
                :silent-for-ms 10 :observed-at "1970-01-01T00:00:00.010Z"
                :activity-basis :agency-timestamp :waiting? true}
               (first @state)))
        (is (= @state (mapv :job-liveness @observations)))
        (is (= @state (tripwire/evaluate-wire :T9 (first @observations))))))))

(deftest readiness-observation-failure-is-closed-and-remembered
  (let [findings (atom [])
        queued (atom [])
        result
        (runner/run-opportunity!
         {:cohort? false :author "zai-5" :reviewer "codex-7" :repair-reviewer "codex-1"
          :phase-log-fn (fn [_])
          :roster-fn (fn [_] (throw (ex-info "agency unavailable" {})))
          :code-state-fn (fn [] {:repo "/futon2" :git-sha "head"
                                 :git-dirty? false :repo-heads {}})
          :repair-system-record-fn
          (fn [finding]
            (swap! findings conj finding)
            (assoc finding :repair/id "repair-readiness"))
          :queue-fn #(swap! queued conj %)})
        terminal-item (some #(when (and (map? %) (contains? % :outcome)) %)
                            @queued)]
    (is (= :agent-unavailable (:outcome result)))
    (is (= :agent-readiness-failed (get-in result [:data :failure-kind])))
    (is (= :unreachable (get-in result [:data :failure-detail])))
    (is (= :environmental-hold (:repair-class (first @findings))))
    (is (= :none (get-in terminal-item [:achievement :tier])))
    (is (= #{:selection :construction :dispatch :build :adjudication}
           (set (keys (:checkpoints result)))))))

(defn- readiness-run-opts [phases roster-fn]
  {:cohort? false
   :author "zai-5" :reviewer "codex-7"
   :phase-log-fn #(swap! phases conj %)
   ;; The run-start serving envelope has its own roster observation.  Keep
   ;; these tests' roster script scoped to the readiness/wake seam.
   :serving-envelope-fn (fn [_] {:schema :test/serving-envelope})
   :roster-fn roster-fn
   :code-state-fn (fn [] {:repo "/futon2" :git-sha "head"
                          :git-dirty? false :repo-heads {}})
   :refresh-fn (fn [])
   :repair-open-fn (constantly [])
   :repair-system-record-fn
   (fn [finding] (assoc finding :repair/id "repair-readiness"))
   :queue-fn identity})

(deftest selection-checkpoint-keeps-the-decision-the-want-path-returned
  ;; Test debts four, part 3 (2026-12-08). Was
  ;; selection-checkpoint-keeps-controller-decision-without-fixture-selector,
  ;; which compared the checkpoint with the judge's decision and asserted no
  ;; fixture selector ran. The selector is deleted (708a2bbc1) and "the judge
  ;; never selects" is held by
  ;; want_cut_test/no-outer-selection-abstains-even-when-the-judge-chooses.
  ;; What stays: the selection checkpoint keeps, whole, the decision the want
  ;; path returned, captured at run-want-selection.
  (let [seen (atom nil)
        returned (atom nil)
        real-run-want-selection runner/run-want-selection
        opts (-> (want-selection/opts (isolated-runner-opts))
                 (assoc :repair-open-fn (constantly [])
                        :construct-fn (fn [& _] (throw (ex-info "stop after selection"
                                                              {:outcome :incomplete})))))
        result (want-selection/with-ready-cascade
                #(with-redefs [wm/generate-war-machine
                               (fn [_ options]
                                 (reset! seen options)
                                 {:judgement judgement})
                               runner/run-want-selection
                               (fn [& args]
                                 (let [r (apply real-run-want-selection args)]
                                   (reset! returned (get-in r [:judgement :decision]))
                                   r))]
                   (runner/run-opportunity! opts)))]
    (is (map? @returned) "the want path returned a decision")
    (is (= @returned
           (get-in result [:checkpoints :selection :judgment
                           :controller-decision])))
    ;; S6 piece 1: the click no longer runs the judge's readings phase, so
    ;; generate-war-machine is not called (was: called with
    ;; :include-advisory-lanes? false)
    (is (nil? @seen) "the judge (generate-war-machine) is not called")))

(deftest early-terminal-selection-trace-retains-observed-judgement-once
  (with-redefs-fn {#'runner/refuse-on-runner-source-drift!
                    (constantly {:runner/source-check :fixture-current})}
    (fn []
      (let [root (.toFile (Files/createTempDirectory "wm-p11-trace-"
                                                (make-array FileAttribute 0)))
        run-id "2026-10-19-f9abc990-b43a-491b-8f2b-d8b14c7fa796"
        _selected-judgement
        {:decision {:status :selected
                    :selection-law {:applied :meta-algorithm-selection}
                    :action {:type :run-algorithm :target "M-p11-trace"}}
         :belief {} :belief-pre {} :observation {} :free-energy {}
         :prediction-errors {} :precision-state {} :micro-step-trace []
         :mode :maintain}
        failure-case
        (fn [label trace-fn]
          (let [case-root (.toFile (Files/createTempDirectory
                                    (str "wm-p11-" label "-")
                                    (make-array FileAttribute 0)))
                attempts (atom 0)
                result (runner/run-opportunity!
                        (assoc (isolated-runner-opts)
                               :run-id (str "p11-" label)
                               :trace-fn (fn [j] (swap! attempts inc) (trace-fn j))
                               :run-record-dir (.getPath (io/file case-root "runs"))
                               :repair-open-fn (constantly [])
                               :construct-fn (fn [& _]
                                               (throw (ex-info "validation stopped after selection"
                                                               {:outcome :incomplete
                                                                :failure-kind :fixture-validation-failed
                                                                :failure-stage :construction})))))]
            {:root case-root :attempts attempts :result result
             :record (edn/read-string (slurp (:run-record result)))}))
        early-result
        (runner/run-opportunity!
         (assoc (isolated-runner-opts)
                :run-id run-id
                :trace-fn #(trace/write-trace! % :dir (.getPath root)
                                             :return-record? true)
                :run-record-dir (.getPath (io/file root "runs"))
                :repair-open-fn (constantly [])
                :construct-fn (fn [& _]
                                (throw (ex-info "validation stopped after selection"
                                                {:outcome :incomplete
                                                 :failure-kind :fixture-validation-failed
                                                 :failure-stage :construction})))))
        early-records (trace/read-trace :dir (.getPath root))
        throwing (failure-case "trace-throws"
                               (fn [_] (throw (ex-info "trace writer failed" {}))))
        nil-return (failure-case "trace-nil" (constantly nil))
        successful-root (.toFile (Files/createTempDirectory "wm-p11-success-"
                                                           (make-array FileAttribute 0)))
        successful-id "p11-successful-selection"
        successful
        (runner/run-opportunity!
         (assoc (isolated-runner-opts)
                :run-id successful-id
                :trace-fn #(trace/write-trace! % :dir (.getPath successful-root)
                                             :return-record? true)
                :run-record-dir (.getPath (io/file successful-root "runs"))
                :repair-open-fn (constantly [])
                :construct-fn (fn [& _] {:shown [] :policy-holes []})))
        successful-records (trace/read-trace :dir (.getPath successful-root))
        pre-judgement-result
        (runner/run-opportunity!
         (assoc (isolated-runner-opts)
                :run-id "p11-before-judgement"
                :trace-dir (.getPath root)
                :run-record-dir (.getPath (io/file root "pre-runs"))
                :code-state-fn #(throw (ex-info "pre-judgement failure" {}))))]
    (try
      (is (= :present (get-in early-result [:trace-publication :status])))
      (is (= run-id (:run/id (first early-records))))
      (is (= 1 (count early-records)))
      (is (= :early-terminal (get-in early-records [0 :trace/terminal :status])))
      (is (= :construction (get-in early-records [0 :trace/terminal :stage])))
      (is (not (contains? (first early-records) :construction)))
      (is (= 1 (count successful-records)))
      (is (= successful-id (:run/id (first successful-records))))
      (is (not (contains? (first successful-records) :trace/terminal)))
      (is (map? successful))
      (doseq [{:keys [attempts result record]} [throwing nil-return]]
        (is (= 1 @attempts))
        (is (.isFile (io/file (:run-record result))))
        (is (= :fixture-validation-failed (get-in record [:failure :kind])))
        (is (false? (:traceWritten record)))
        (is (= :failed (get-in record [:trace-publication :status])))
        (is (not= :selection-judgement-not-observed
                  (get-in record [:trace-publication :reason]))))
      (is (= :trace-publication-threw
             (get-in throwing [:record :trace-publication :reason])))
      (is (= :trace-publication-returned-no-path
             (get-in nil-return [:record :trace-publication :reason])))
      (is (= {:status :absent :reason :selection-judgement-not-observed}
             (:trace-publication pre-judgement-result)))
      (is (= 1 (count (trace/read-trace :dir (.getPath root))))
          "pre-judgement failure creates no trace row")
      (finally
        (doseq [dir [root successful-root (:root throwing) (:root nil-return)]
                file (reverse (file-seq dir))]
          (io/delete-file file true))))))))

(deftest restored-agent-is-woken-once-before-readiness-proceeds
  (let [phases (atom [])
        roster-calls (atom 0)
        wake-calls (atom [])
        restored {:zai-5 {:status "restored" :invoke-ready? true}
                  :codex-7 {:status "idle" :invoke-ready? true}}
        idle (assoc-in restored [:zai-5 :status] "idle")
        opts (merge
              (readiness-run-opts
               phases
               (fn [_]
                 (if (= 1 (swap! roster-calls inc)) restored idle)))
              {:wake-agent-fn
               (fn [_ agent]
                 (swap! wake-calls conj agent)
                 {:ok true :job-id "wake-job-1"})
               :substrate-preflight-fn (fn [_] {:route :test})})
        result (runner/run-opportunity! opts)
        readiness-end (first (filter #(and (= :agent-readiness (:phase %))
                                            (= :end (:transition %)))
                                     @phases))]
    (is (= :abstained (:outcome result))
        "woken author passes readiness and reaches the injected abstention")
    (is (= ["zai-5"] @wake-calls) "exactly one whistle is attempted")
    (is (= 2 @roster-calls) "the roster is observed once, then rechecked once")
    (is (= :ok (:outcome readiness-end)))
    (is (true? (:readiness/wake-attempted readiness-end)))
    (is (= :woken (:readiness/wake-result readiness-end)))
    (is (= {:ok true :job-id "wake-job-1"}
           (:readiness/wake-receipt readiness-end)))))

(deftest readiness-wake-has-a-three-minute-safety-bound
  (is (= (* 3 60 1000) runner/readiness-wake-timeout-ms)))

(deftest post-wake-busy-seat-is-repolled-before-no-reply
  ;; Planted for held run 2026-11-11-ac1762fb (repair wm-click-loop-repair-69863e52):
  ;; the wake whistle itself invokes the seat, so the first roster recheck read
  ;; the runner's own ping as :busy and sealed :agent-unavailable. A busy
  ;; post-wake seat gets a bounded re-poll before :no-reply.
  (let [phases (atom [])
        roster-calls (atom 0)
        sleeps (atom [])
        restored {:zai-5 {:status "restored" :invoke-ready? true}
                  :codex-7 {:status "idle" :invoke-ready? true}}
        invoking (assoc-in restored [:zai-5 :status] "invoking")
        idle (assoc-in restored [:zai-5 :status] "idle")
        opts (merge
              (readiness-run-opts
               phases
               (fn [_]
                 (case (swap! roster-calls inc)
                   1 restored
                   2 invoking
                   idle)))
              {:wake-agent-fn (fn [_ _] {:ok true})
               :readiness-wake-sleep-fn #(swap! sleeps conj %)
               :substrate-preflight-fn (fn [_] {:route :test})})
        result (runner/run-opportunity! opts)
        readiness-end (first (filter #(and (= :agent-readiness (:phase %))
                                            (= :end (:transition %)))
                                     @phases))]
    (is (= :abstained (:outcome result))
        "the self-induced busy window passes readiness and reaches the injected abstention")
    (is (= 3 @roster-calls) "the roster is read once, then rechecked twice")
    (is (= [runner/readiness-wake-poll-delay-ms] @sleeps)
        "exactly one poll delay before the seat settles to idle")
    (is (= :ok (:outcome readiness-end)))
    (is (true? (:readiness/wake-attempted readiness-end)))
    (is (= :woken (:readiness/wake-result readiness-end)))))

(deftest post-wake-persistently-busy-seat-exhausts-polls-then-no-reply
  (let [phases (atom [])
        roster-calls (atom 0)
        sleeps (atom [])
        restored {:zai-5 {:status "restored" :invoke-ready? true}
                  :codex-7 {:status "idle" :invoke-ready? true}}
        invoking (assoc-in restored [:zai-5 :status] "invoking")
        opts (merge
              (readiness-run-opts
               phases
               (fn [_]
                 (if (= 1 (swap! roster-calls inc)) restored invoking)))
              {:wake-agent-fn (fn [_ _] {:ok true})
               :readiness-wake-sleep-fn #(swap! sleeps conj %)
               :substrate-preflight-fn (fn [_] {:route :test})})
        result (runner/run-opportunity! opts)
        readiness-end (first (filter #(and (= :agent-readiness (:phase %))
                                            (= :end (:transition %)))
                                     @phases))]
    (is (= :agent-unavailable (:outcome result)))
    (is (= :busy (get-in result [:data :failure-detail])))
    (is (= (repeat runner/readiness-wake-poll-attempts
                   runner/readiness-wake-poll-delay-ms)
           @sleeps)
        "polls are bounded, not unbounded")
    (is (= (inc (inc runner/readiness-wake-poll-attempts)) @roster-calls))
    (is (= :no-reply (:readiness/wake-result readiness-end)))))

(deftest no-cast-given-is-recorded-not-filled
  ;; Joe 2026-09-25: no default cast. The runner's config names no seat when
  ;; neither the caller nor the env does, and a tick that selects with no cast
  ;; records the absence instead of casting a literal seat.
  (is (every? nil? (map (runner/config {}) [:author :reviewer :repair-reviewer]))
      "no seat in the config when none is given (this JVM sets no FUTON_WM_*_AGENT)")
  (let [phases (atom [])
        idle {:zai-5 {:status "idle" :invoke-ready? true}
              :codex-7 {:status "idle" :invoke-ready? true}}
        ;; This click is meant to hold no selection; the other two do.
        abstaining (runner/run-opportunity!
                    (assoc (dissoc (readiness-run-opts phases (constantly idle))
                                   :author :reviewer)
                           :substrate-preflight-fn (fn [_] {:route :test})))
        selecting (want-run
                   (merge (dissoc (isolated-runner-opts) :author :reviewer :repair-reviewer)
                          {:repair-open-fn (constantly [])}))]
    (is (= :abstained (:outcome abstaining))
        "no cast is not a refusal before judging: the tick judges (a flight's click needs no seat)")
    (is (= :agent-unavailable (:outcome selecting)))
    (is (= {:absent :no-cast-given :roles [:author :reviewer]}
           (get-in selecting [:data :failure-detail]))
        "a selection with no cast records the absence where it would dispatch")
    (let [named (want-run
                 (assoc (readiness-run-opts phases (constantly idle)) :author "nobody-1"))]
      (is (= :agent-unavailable (:outcome named)))
      (is (= "nobody-1" (get-in named [:data :error-data :author]))
          "a cast naming a seat not on the roster is refused on the record, with the seat named"))))

(deftest restored-agent-no-reply-retains-unavailable-vocabulary-and-detail
  (let [phases (atom [])
        roster-calls (atom 0)
        wake-calls (atom 0)
        restored {:zai-5 {:status "restored" :invoke-ready? true}
                  :codex-7 {:status "idle" :invoke-ready? true}}
        opts (merge
              (readiness-run-opts
               phases
               (fn [_] (swap! roster-calls inc) restored))
              {:wake-agent-fn (fn [& _] (swap! wake-calls inc) nil)})
        result (runner/run-opportunity! opts)
        readiness-end (first (filter #(and (= :agent-readiness (:phase %))
                                            (= :end (:transition %)))
                                     @phases))]
    (is (= :agent-unavailable (:outcome result)))
    (is (= :agent-unavailable (get-in result [:data :failure-kind])))
    (is (= :restored-unwoken (get-in result [:data :failure-detail])))
    (is (= 1 @wake-calls))
    (is (= 2 @roster-calls))
    (is (= :no-reply (:readiness/wake-result readiness-end)))))

(deftest substrate-readiness-has-two-fixed-retries
  (let [calls (atom 0)
        sleeps (atom [])
        phases (atom [])
        opts {:phase-log-fn #(swap! phases conj %)
              :substrate-preflight-fn
              (fn [_]
                (if (< (swap! calls inc) 3)
                  (throw (ex-info "transient" {}))
                  {:route :test}))
              :readiness-sleep-fn #(swap! sleeps conj %)}
        recovered (runner/run-phase!
                   opts {} :substrate-preflight
                   #(runner/substrate-readiness! opts)
                   #(select-keys % [:readiness/substrate-transient]))
        phase-end (last @phases)]
    (is (= {:route :test :readiness/substrate-transient true} recovered))
    (is (= 3 @calls))
    (is (= [5000 5000] @sleeps))
    (is (= :ok (:outcome phase-end)))
    (is (true? (:readiness/substrate-transient phase-end))))
  (let [calls (atom 0)
        sleeps (atom [])
        failure (try
                  (runner/substrate-readiness!
                   {:substrate-preflight-fn
                    (fn [_]
                      (swap! calls inc)
                      (throw (ex-info "still down" {})))
                    :readiness-sleep-fn #(swap! sleeps conj %)})
                  nil
                  (catch clojure.lang.ExceptionInfo e e))]
    (is (= :substrate-unavailable (:outcome (ex-data failure))))
    (is (= :transient-exhausted (:failure-detail (ex-data failure))))
    (is (= 3 @calls))
    (is (= [5000 5000] @sleeps))))

(deftest substrate-readiness-escalates-retry-timeouts
  (let [timeouts (atom [])
        failure (try
                  (runner/substrate-readiness!
                   {:substrate-preflight-fn
                    (fn [opts]
                      (swap! timeouts conj (:substrate-preflight-timeout-ms opts))
                      (throw (ex-info "busy" {})))
                    :readiness-sleep-fn (fn [_])})
                  nil
                  (catch clojure.lang.ExceptionInfo e e))]
    (is (= [15000 30000 60000] @timeouts))
    (is (= :substrate-unavailable (:outcome (ex-data failure)))))
  (let [timeouts (atom [])]
    (try
      (runner/substrate-readiness!
       {:substrate-preflight-timeout-ms 7000
        :substrate-preflight-fn
        (fn [opts]
          (swap! timeouts conj (:substrate-preflight-timeout-ms opts))
          (throw (ex-info "busy" {})))
        :readiness-sleep-fn (fn [_])})
      (catch clojure.lang.ExceptionInfo _))
    (is (= [7000 7000 7000] @timeouts)
        "an explicit timeout pins all attempts")))

(deftest substrate-exhaustion-classifies-liveness
  (letfn [(exhaust [liveness-fn]
            (try
              (runner/substrate-readiness!
               (cond-> {:substrate-preflight-fn
                        (fn [_] (throw (ex-info "busy" {})))
                        :readiness-sleep-fn (fn [_])}
                 liveness-fn (assoc :substrate-liveness-fn liveness-fn)))
              nil
              (catch clojure.lang.ExceptionInfo e (ex-data e))))]
    (let [d (exhaust (fn [_] {:alive? true :latency-ms 3}))]
      (is (= :alive-but-slow (:substrate-state d)))
      (is (= {:alive? true :latency-ms 3} (:substrate-liveness d)))
      (is (= :substrate-unavailable (:outcome d))
          "classification refines the record; it does not rescue the attempt"))
    (let [d (exhaust (fn [_] {:alive? false :error "connect refused"}))]
      (is (= :unreachable (:substrate-state d))))
    (let [d (exhaust nil)]
      (is (= :liveness-unknown (:substrate-state d))
          "stubbed preflight without a liveness stub must not probe the real store"))
    (let [d (exhaust (fn [_] (throw (ex-info "classifier broke" {}))))]
      (is (= :substrate-unavailable (:outcome d))
          "a throwing classifier must not mask the authoritative failure")
      (is (= :liveness-unknown (:substrate-state d)))
      (is (re-find #"classifier broke"
                   (str (:classifier-error (:substrate-liveness d))))
          "the classifier failure is retained as diagnostic data"))))

(deftest exhausted-substrate-retries-close-with-existing-kind-and-new-detail
  (let [phases (atom [])
        calls (atom 0)
        findings (atom [])
        opts (merge
              (readiness-run-opts
               phases
               (fn [_] {:zai-5 {:status "idle" :invoke-ready? true}
                        :codex-7 {:status "idle" :invoke-ready? true}}))
              {:substrate-preflight-fn
               (fn [_]
                 (swap! calls inc)
                 (throw (ex-info "substrate down" {})))
               :readiness-sleep-fn (fn [_])
               :repair-system-record-fn
               (fn [finding]
                 (swap! findings conj finding)
                 (assoc finding :repair/id "repair-substrate"))})
        result (runner/run-opportunity! opts)]
    (is (= :substrate-unavailable (:outcome result)))
    (is (= :substrate-unavailable (get-in result [:data :failure-kind])))
    (is (= :transient-exhausted (get-in result [:data :failure-detail])))
    (is (= :transient-exhausted
           (get-in (first @findings) [:failure-data :failure-detail])))
    (is (= 3 @calls))))

(deftest invoking-agent-remains-busy-without-a-wake-attempt
  (let [phases (atom [])
        wake-calls (atom 0)
        admissions (atom 0)
        result
        (runner/run-opportunity!
         (merge
          (readiness-run-opts
           phases
           (fn [_] {:zai-5 {:status "invoking" :invoke-ready? true}
                    :codex-7 {:status "idle" :invoke-ready? true}}))
          {:wake-agent-fn (fn [& _] (swap! wake-calls inc))
           :readiness-admitted-fn (fn [] (swap! admissions inc))}))]
    (is (= :agent-unavailable (:outcome result)))
    (is (= :busy (get-in result [:data :failure-detail])))
    (is (zero? @wake-calls))
    (is (zero? @admissions)
        "a seat that became busy is refused before click-ration admission")))

(deftest healthy-readiness-paths-retain-original-values
  (let [roster {:zai-5 {:status "idle" :invoke-ready? true}}
        roster-calls (atom 0)
        wake-calls (atom 0)
        agent-result (runner/agent-readiness!
                      {:agency-base "http://test"
                       :roster-fn (fn [_] (swap! roster-calls inc) roster)
                       :wake-agent-fn (fn [& _] (swap! wake-calls inc))}
                      "zai-5")
        healthy {:route :test}
        substrate-calls (atom 0)
        substrate-result
        (runner/substrate-readiness!
         {:substrate-preflight-fn
          (fn [_] (swap! substrate-calls inc) healthy)
          :readiness-sleep-fn
          (fn [_] (throw (ex-info "healthy path must not sleep" {})))})]
    (is (= roster (:roster agent-result)))
    (is (= :not-needed (:readiness/wake-result agent-result)))
    (is (= 1 @roster-calls))
    (is (zero? @wake-calls))
    (is (= healthy substrate-result))
    (is (= 1 @substrate-calls))))

;; DELETED (test debts, 2026-12-08): flat-leading-g-stops-before-spending-
;; an-agent-turn. The :policy-nondiscrimination stop it pinned reads
;; [:decision :selection-law :posterior], which a want decision does not
;; carry, so it cannot fire on any click. Its replacement is the tie stop
;; want-execution/tie-at-minimum (:want-tie-at-minimum), held by
;; want_execution_test two-policies-at-exactly-equal-minimum-g-bind-nothing
;; and a-tie-stops-before-publishing-and-authoring. The old stop came before
;; any agent turn; the tie stop comes after the reader seat's turns and
;; before the author's, because the scores it compares come from the reading.

(deftest discharge-contracts-declare-backward-compatible-artifact-shape
  (doseq [repair-class [:machine-failure :environmental-hold
                        :incomplete-recoverable :unknown]]
    (is (= :code-commit
           (:artifact-shape (#'runner/discharge-contract repair-class))))))

(deftest clock-store-busy-mints-an-environmental-hold-contract
  (let [repair-class (#'runner/repair-class-for :clock/store-busy)
        finding {:failure-kind :clock/store-busy
                 :repair-class repair-class
                 :discharge-contract (#'runner/discharge-contract repair-class)}]
    (is (= :environmental-hold (:repair-class finding)))
    (is (= [:cleared-precondition :grounded-production-shaped-successor]
           (get-in finding [:discharge-contract :requires])))
    (is (= :code-commit
           (get-in finding [:discharge-contract :artifact-shape])))))

(deftest recoverable-late-author-completion-skips-second-author-turn
  (let [dispatches (atom [])
        resolutions (atom [])
        stop-line {:repair/id "repair-attempt-006-deferred-completion"
                   :repair/status :open
                   :repair/class :incomplete-recoverable
                   :attempt-id "attempt-006"
                   :failure-stage :author-wait
                   :failure-kind :agent-budget-expired
                   :failure-data
                   {:job-id "late-author-job"
                    :deferred-author-dispatch-context
                    {:schema :wm/deferred-author-dispatch-context-v1
                     :target "repair-attempt-006-deferred-completion"
                     :repository "/repo"
                     :pre-author-head {:repo "/repo" :head "original-head"
                                       :observed-at-ms 1000}
                     :job-id "late-author-job"
                     :prompt-sha256 (digest/sha256 "original request")}}}
        result
        (runner/run-opportunity!
         {:cohort? false :author "zai-5" :reviewer "codex-7" :repair-reviewer "codex-1"
          :phase-log-fn (fn [_])
          :repair-open-fn (constantly [stop-line])
          :repair-resolve-fn (fn [obligation resolution]
                               (swap! resolutions conj [obligation resolution]))
          :read-job-fn (fn [_ job-id]
                         {:job-id job-id :state "done"
                          :artifact-ref "1a7e1234567890abcdef1234567890abcdef1234"
                          :feature-card feature-card-claim
                          :execution successful-execution
                          :result-summary "FULL_LOOP_AUTHOR: DONE 1a7e1234567890abcdef1234567890abcdef1234"})
          :roster-fn (fn [_] {:zai-5 {:status "idle" :invoke-ready? true}
                              :codex-7 {:status "idle" :invoke-ready? true}
                              :codex-1 {:status "idle" :invoke-ready? true}})
          :refresh-fn (fn [])
          :substrate-preflight-fn (fn [_] {:route :test})
          :code-state-fn (fn [] {:repo "/futon2" :git-sha "head"
                                 :git-dirty? false :repo-heads {}})
          :mode-flags-fn (fn [] {})
          :version-stamp-fn identity
          :mission-fn (fn [target] {:id target})
          :construct-fn runner/construct-for-decision
          :construction-wiring-fn enriched-test-fold
          :dispatch-fn
          (fn [_ agent _ _ _]
            (swap! dispatches conj agent)
            {:job-id "review-job"})
          :poll-fn (fn [_ job-id]
                     {:job-id job-id :state "done"
                      :execution successful-execution
                      :result-summary "FULL_LOOP_REVIEW: APPROVE"})
          :resolve-build-fn (fn [_] {:repo "/repo" :files ["src/real.clj"]})
          :author-artifact-observer-fn
          (fn [repo before job]
            {:fresh-author? true :repo repo
             :pre-dispatch-head (:head before)
             :author-window-start-ms (:observed-at-ms before)
             :author-window-end-ms 2000
             :observed-head (:artifact-ref job)
             :corroborates? true :disagreement? false
             :commit (:artifact-ref job)})
          :ground-fn (fn [& _]
                       {:before {:implementation-entity nil}
                        :after {:implementation-entity {:id "impl"}}
                        :resolved? true :dial-moved? true
                        :implementation-id "impl"})
          :queue-fn identity})]
    (is (= :grounded-change (:outcome result)))
    (is (= :verified
           (get-in result [:checkpoints :build :judgment :validation
                           :reviewer-falsifier-verification :status])))
    (is (= :pass
           (get-in result [:checkpoints :build :judgment :validation
                           :reviewer-falsifier :checks :work-evidence :status])))
    (is (= :not-applicable
           (get-in result [:checkpoints :build :judgment :validation
                           :reviewer-falsifier :checks
                           :selected-want-accounting :status])))
    (is (= "original-head"
           (get-in result [:data :artifact-binding :pre-dispatch-head])))
    (is (= ["codex-1"] @dispatches)
        "deferred-completion dispatches only the standing Ground Control reviewer")
    ;; Substrate insertion is not a finding-specific repair observation.
    (is (empty? @resolutions))
    (is (= :evidence-unavailable (get-in result [:repair/discharge :status])))))

(deftest deferred-author-context-refuses-missing-and-foreign-jobs
  (let [job {:job-id "late-author-job"}
        context {:schema :wm/deferred-author-dispatch-context-v1
                 :target "repair-x" :repository "/repo"
                 :pre-author-head {:head "before" :observed-at-ms 1}
                 :job-id "late-author-job" :prompt-sha256 "request-digest"}
        obligation {:target "repair-x" :failure-data {}}]
    (is (= :deferred-author-context-missing
           (runner/deferred-author-context-failure obligation job)))
    (is (= :deferred-author-context-job-mismatch
           (runner/deferred-author-context-failure
            (assoc-in obligation [:failure-data :deferred-author-dispatch-context]
                      context)
            {:job-id "foreign-job"})))
    (is (nil? (runner/deferred-author-context-failure
               (assoc-in obligation [:failure-data :deferred-author-dispatch-context]
                         context)
               job)))))

(deftest recoverable-late-review-completion-skips-both-replacement-turns
  (let [dispatches (atom [])
        resolutions (atom [])
        author-job {:job-id "author-job" :state "done"
                    :artifact-ref "1a7e1234567890abcdef1234567890abcdef1234"
                    :repo-observed-artifact-ref "1a7e1234567890abcdef1234567890abcdef1234"
                    :artifact-binding
                    {:fresh-author? true :repo "/repo"
                     :pre-dispatch-head "original-head"
                     :author-window-start-ms 1000
                     :author-window-end-ms 2000
                     :observed-head "1a7e1234567890abcdef1234567890abcdef1234"
                     :corroborates? true :disagreement? false
                     :commit "1a7e1234567890abcdef1234567890abcdef1234"}
                    :feature-card feature-card-claim
                    :execution successful-execution}
        stop-line {:repair/id "repair-attempt-007-review-deferred-completion"
                   :repair/status :open
                   :repair/class :incomplete-recoverable
                   :attempt-id "attempt-007"
                   :failure-stage :reviewer-wait
                   :failure-kind :agent-budget-expired
                   :failure-data {:job-id "late-review-job"
                                  :author-job author-job
                                  :commit "1a7e1234567890abcdef1234567890abcdef1234"
                                  :repository "/repo"
                                  :files ["src/real.clj"]}}
        result
        (runner/run-opportunity!
         {:cohort? false :author "zai-5" :reviewer "codex-7" :repair-reviewer "codex-1"
          :phase-log-fn (fn [_])
          :repair-open-fn (constantly [stop-line])
          :repair-resolve-fn (fn [obligation resolution]
                               (swap! resolutions conj [obligation resolution]))
          :read-job-fn (fn [_ job-id]
                         {:job-id job-id :state "done"
                          :execution successful-execution
                          :result-summary "FULL_LOOP_REVIEW: APPROVE"})
          :roster-fn (fn [_] {:zai-5 {:status "idle" :invoke-ready? true}
                              :codex-7 {:status "idle" :invoke-ready? true}
                              :codex-1 {:status "idle" :invoke-ready? true}})
          :refresh-fn (fn [])
          :substrate-preflight-fn (fn [_] {:route :test})
          :code-state-fn (fn [] {:repo "/futon2" :git-sha "head"
                                 :git-dirty? false :repo-heads {}})
          :mode-flags-fn (fn [] {})
          :version-stamp-fn identity
          :mission-fn (fn [target] {:id target})
          :construct-fn runner/construct-for-decision
          :construction-wiring-fn enriched-test-fold
          :dispatch-fn (fn [& args]
                                       (swap! dispatches conj args)
                                       (throw (ex-info "unexpected replacement dispatch" {})))
          :resolve-build-fn (fn [_] {:repo "/repo" :files ["src/real.clj"]})
          :ground-fn (fn [& _]
                       {:before {:implementation-entity nil}
                        :after {:implementation-entity {:id "impl"}}
                        :resolved? true :dial-moved? true
                        :implementation-id "impl"})
          :queue-fn identity})]
    (is (= :grounded-change (:outcome result)))
    (is (empty? @dispatches))
    (is (empty? @resolutions)
        "recovered review alone cannot discharge without an admitted evaluator")))

(deftest recoverable-late-review-without-retained-artifact-binding-refuses
  (let [dispatches (atom [])
        author-job {:job-id "author-job" :state "done"
                    :artifact-ref "1a7e1234567890abcdef1234567890abcdef1234"
                    :feature-card feature-card-claim
                    :execution successful-execution}
        stop-line {:repair/id "repair-attempt-007-review-unbound"
                   :repair/status :open
                   :repair/class :incomplete-recoverable
                   :attempt-id "attempt-007"
                   :failure-stage :reviewer-wait
                   :failure-kind :agent-budget-expired
                   :failure-data {:job-id "late-review-job"
                                  :author-job author-job
                                  :commit "1a7e1234567890abcdef1234567890abcdef1234"
                                  :repository "/repo"
                                  :files ["src/real.clj"]}}
        result
        (runner/run-opportunity!
         {:cohort? false :author "zai-5" :reviewer "codex-7" :repair-reviewer "codex-1"
          :revision-rounds 0
          :phase-log-fn (fn [_])
          :repair-open-fn (constantly [stop-line])
          :repair-record-fn
          (fn [finding]
            (assoc finding :repair/id "repair-late-review-unbound-rejection"))
          :repair-supersede-fn (fn [& _] {:repair/status :superseded})
          :read-job-fn (fn [_ job-id]
                         {:job-id job-id :state "done"
                          :execution successful-execution
                          :result-summary "FULL_LOOP_REVIEW: REJECT"})
          :roster-fn (fn [_] {:zai-5 {:status "idle" :invoke-ready? true}
                              :codex-7 {:status "idle" :invoke-ready? true}
                              :codex-1 {:status "idle" :invoke-ready? true}})
          :refresh-fn (fn [])
          :substrate-preflight-fn (fn [_] {:route :test})
          :code-state-fn (fn [] {:repo "/futon2" :git-sha "head"
                                 :git-dirty? false :repo-heads {}})
          :mode-flags-fn (fn [] {})
          :version-stamp-fn identity
          :mission-fn (fn [target] {:id target})
          :construct-fn runner/construct-for-decision
          :construction-wiring-fn enriched-test-fold
          :dispatch-fn (fn [& args]
                         (swap! dispatches conj args)
                         (throw (ex-info "unexpected replacement dispatch" {})))
          :resolve-build-fn (fn [_] {:repo "/repo" :files ["src/real.clj"]})
          :queue-fn identity})]
    (is (= :build-failed (:outcome result)))
    (is (= :reviewer-falsifier-failed (get-in result [:data :failure-kind])))
    (is (= :fail
           (get-in result [:data :error-data :reviewer-falsifier :checks
                           :artifact-binding :status])))
    (is (empty? @dispatches)
        "missing retained provenance cannot trigger replacement turns")))

(deftest reviewer-deferred-completion-without-author-provenance-fails-before-dispatch
  (let [dispatches (atom [])
        stop-line {:repair/id "repair-legacy-review"
                   :repair/status :open
                   :repair/class :incomplete-recoverable
                   :attempt-id "legacy-attempt"
                   :failure-stage :reviewer-wait
                   :failure-kind :agent-budget-expired
                   :failure-data {:job-id "late-review-job"}}
        result
        (runner/run-opportunity!
         {:cohort? false :author "zai-5" :reviewer "codex-7" :repair-reviewer "codex-1"
          :phase-log-fn (fn [_])
          :repair-open-fn (constantly [stop-line])
          :repair-system-record-fn
          (fn [finding]
            (assoc finding :repair/id "repair-deferred-completion-provenance"))
          :repair-supersede-fn (fn [& _] {:repair/status :superseded})
          :read-job-fn (fn [_ job-id]
                         {:job-id job-id :state "done"
                          :result-summary "FULL_LOOP_REVIEW: APPROVE"})
          :roster-fn (fn [_] {:zai-5 {:status "idle" :invoke-ready? true}
                              :codex-7 {:status "idle" :invoke-ready? true}
                              :codex-1 {:status "idle" :invoke-ready? true}})
          :refresh-fn (fn [])
          :substrate-preflight-fn (fn [_] {:route :test})
          :code-state-fn (fn [] {:repo "/futon2" :git-sha "head"
                                 :git-dirty? false :repo-heads {}})
          :mode-flags-fn (fn [] {})
          :version-stamp-fn identity
          :mission-fn (fn [target] {:id target})
          :construct-fn runner/construct-for-decision
          :construction-wiring-fn enriched-test-fold
          :dispatch-fn (fn [& args]
                                       (swap! dispatches conj args)
                                       (throw (ex-info "unexpected replacement dispatch" {})))
          :queue-fn identity})]
    (is (= :incomplete (:outcome result)))
    (is (= :deferred-completion-provenance-missing
           (get-in result [:data :failure-kind])))
    (is (empty? @dispatches))))

(deftest terminal-deferred-completion-job-transitions-to-machine-repair
  (let [successors (atom [])
        supersessions (atom [])
        dispatches (atom [])
        stop-line {:repair/id "repair-dead-job" :repair/status :open
                   :repair/class :incomplete-recoverable
                   :attempt-id "attempt-dead" :failure-stage :author-wait
                   :failure-data {:job-id "dead-job"}}
        result
        (runner/run-opportunity!
         (merge (isolated-runner-opts)
                {:repair-open-fn (constantly [stop-line])
                 :read-job-fn (fn [& _] {:job-id "dead-job"
                                         :state "timed-out"})
                 :repair-system-record-fn
                 (fn [finding]
                   (let [finding (assoc finding :repair/id "repair-dead-successor")]
                     (swap! successors conj finding)
                     finding))
                 :repair-supersede-fn
                 (fn [old successor reason]
                   (swap! supersessions conj [old successor reason]))
                 :dispatch-fn (fn [& args]
                                       (swap! dispatches conj args)
                                       (throw (ex-info "unexpected replacement dispatch" {})))}))]
    (is (= :incomplete (:outcome result)))
    (is (= :deferred-completion-job-terminal (get-in result [:data :failure-kind])))
    (is (= :machine-failure (:repair-class (first @successors))))
    (is (= :deferred-completion-job-terminal (last (first @supersessions))))
    (is (empty? @dispatches))))

(deftest recovered-review-rejection-hands-line-to-one-review-finding
  (let [findings (atom [])
        supersessions (atom [])
        author-job {:job-id "author-job" :state "done" :artifact-ref "bad123"
                    :feature-card feature-card-claim
                    :execution successful-execution}
        stop-line {:repair/id "repair-review-wait" :repair/status :open
                   :repair/class :incomplete-recoverable
                   :attempt-id "attempt-review-wait"
                   :failure-stage :reviewer-wait
                   :failure-data {:job-id "rejecting-review"
                                  :author-job author-job}}
        result
        (runner/run-opportunity!
         (merge (isolated-runner-opts)
                {:revision-rounds 0
                 :repair-open-fn (constantly [stop-line])
                 :read-job-fn
                 (fn [& _] {:job-id "rejecting-review" :state "done"
                            :execution successful-execution
                            :result-summary
                            "FULL_LOOP_REVIEW: REQUEST_CHANGES\nreal defect"})
                 :resolve-build-fn
                 (fn [_] {:repo "/repo" :files ["src/real.clj"]})
                 :repair-record-fn
                 (fn [finding]
                   (let [finding (assoc finding :repair/id "repair-review-reject")]
                     (swap! findings conj finding)
                     finding))
                 :repair-supersede-fn
                 (fn [& args] (swap! supersessions conj args))
                 :dispatch-fn
                 (fn [& _] (throw (ex-info "must not dispatch" {})))}))]
    (is (= :build-failed (:outcome result)))
    (is (= 1 (count @findings)))
    (is (= 1 (count @supersessions)))
    (is (= "repair-review-reject"
           (get-in result [:data :repair-obligation :repair/id])))))

(deftest done-author-deferred-completion-without-artifact-transitions-before-dispatch
  (let [supersessions (atom [])
        dispatches (atom [])
        stop-line {:repair/id "repair-refusal" :repair/status :open
                   :repair/class :incomplete-recoverable
                   :attempt-id "attempt-refusal" :failure-stage :author-wait
                   :failure-data {:job-id "refusal-job"}}
        result
        (runner/run-opportunity!
         (merge (isolated-runner-opts)
                {:repair-open-fn (constantly [stop-line])
                 :read-job-fn (fn [& _] {:job-id "refusal-job" :state "done"})
                 :repair-system-record-fn
                 #(assoc % :repair/id "repair-refusal-successor")
                 :repair-supersede-fn
                 (fn [& args] (swap! supersessions conj args))
                 :dispatch-fn (fn [& args]
                                       (swap! dispatches conj args)
                                       (throw (ex-info "unexpected replacement dispatch" {})))}))]
    (is (= :deferred-completion-artifact-missing (get-in result [:data :failure-kind])))
    (is (= 1 (count @supersessions)))
    (is (empty? @dispatches))))

(deftest first-line-review-verdict-cannot-be-overridden-by-later-prose
  (is (= :request-changes
         (#'runner/review-verdict
          {:result-summary
           (str "FULL_LOOP_REVIEW: REQUEST_CHANGES\n"
                "Do not replace this with FULL_LOOP_REVIEW: APPROVE")})))
  (is (= :unverifiable
         (#'runner/review-verdict
          {:result-summary "prose mentions FULL_LOOP_REVIEW: APPROVE only"}))))

(deftest missing-agency-timestamps-observe-silence-without-ending-wait
  (let [clock (atom 0) reads (atom 0) state (atom [])]
    (with-redefs [runner/read-job!
                  (fn [_ _] {:job-id "no-clock"
                             :state (if (= 3 (swap! reads inc)) "done" "running")})
                  runner/emit-phase! (fn [& _])]
      (is (= "done" (:state
                     (runner/poll-job!
                      {:agent-budget-ms 1 :agent-silence-ms 5 :poll-ms 1
                       :job-liveness/state state :now-ms-fn #(deref clock)
                       :poll-sleep-fn (fn [_] (swap! clock + 10))} "no-clock"))))
      (is (= :first-poll (:activity-basis (first @state))))
      (is (= 10 (:silent-for-ms (first @state)))))))

(deftest transient-job-read-timeout-does-not-end-the-wait
  ;; wm-click-625b7a3f (2026-09-29): one 10 s job-status read timed out and
  ;; the click closed build-failed while the author job kept running.
  (let [clock (atom 0) reads (atom 0) state (atom [])
        timeout (fn [] (throw (ex-info "Agency job read failed" {}
                                       (java.net.http.HttpTimeoutException.
                                        "request timed out"))))]
    (with-redefs [runner/read-job!
                  (fn [_ _] (case (swap! reads inc)
                              1 {:job-id "j" :state "running"}
                              2 (timeout)
                              3 (timeout)
                              {:job-id "j" :state "done"}))
                  runner/emit-phase! (fn [& _])]
      (is (= "done" (:state (runner/poll-job!
                             {:poll-ms 1 :job-liveness/state state
                              :now-ms-fn #(deref clock)
                              :poll-sleep-fn (fn [_] (swap! clock + 1000))}
                             "j"))))
      (is (= [:job-read-transport-failure :job-read-transport-failure]
             (mapv :kind @state)))
      (is (= :transport-timeout (:transport (first @state))))))
  (testing "a continuous outage past the limit is thrown, not waited forever"
    (let [clock (atom 0)]
      (with-redefs [runner/read-job!
                    (fn [_ _] (throw (java.net.http.HttpTimeoutException.
                                      "request timed out")))]
        (is (thrown? java.net.http.HttpTimeoutException
                     (runner/poll-job!
                      {:poll-ms 1 :job-read-outage-ms 5000
                       :now-ms-fn #(deref clock)
                       :poll-sleep-fn (fn [_] (swap! clock + 1000))}
                      "j"))))))
  (testing "a non-transport read failure is still thrown at once"
    (with-redefs [runner/read-job!
                  (fn [_ _] (throw (ex-info "Agency job read failed"
                                            {:outcome :dispatch-failed :status 500})))]
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"job read failed"
                            (runner/poll-job! {:poll-ms 1 :poll-sleep-fn (fn [_])}
                                              "j"))))))

(deftest wm-phase-status-is-visible-and-opportunity-end-clears-it
  (is (= {:source "wm-full-loop"
          :status "invoking"
          :activity "selection attempt-052 (duree-click-on-demand)"}
         (#'runner/wm-status-payload
          {:attempt-id "attempt-052" :trigger :duree-click-on-demand}
          {:phase :selection :transition :start})))
  (is (= {:source "wm-full-loop" :status "idle"}
         (#'runner/wm-status-payload
          {:attempt-id "attempt-052" :trigger :duree-click-on-demand}
          {:phase :opportunity :transition :end}))))

(deftest poll-job-heartbeats-the-current-wait-phase
  (let [reports (atom [])
        phase-state (atom {:phase :author-wait
                           :context {:attempt-id "attempt-052"}})]
    (with-redefs-fn
      {#'runner/read-job!
       (fn [_ _] {:job-id "job-123" :state "done"})
       #'runner/post-wm-status!
       (fn [_ payload] (swap! reports conj payload))}
      (fn []
        (binding [runner/*wm-status-reporting?* true]
          (runner/poll-job! {:agent-budget-ms 1000
                             :poll-ms 1
                             :wm-phase-state phase-state}
                            "job-123"))))
    (is (= "invoking" (:status (first @reports))))
    (is (= "author-wait attempt-052 job job-123 0s"
           (:activity (first @reports))))))

(deftest initialization-failure-opens-emergency-stop-line
  (let [findings (atom [])
        queued (atom [])
        result
        (runner/run-opportunity!
         {:cohort? false :author "zai-5" :reviewer "codex-7" :repair-reviewer "codex-1"
          :phase-log nil
          :phase-log-fn (fn [_] (throw (ex-info "phase sink failed" {})))
          :repair-system-record-fn
          (fn [finding]
            (swap! findings conj finding)
            (assoc finding :repair/id "repair-initialization"))
          :queue-fn #(swap! queued conj %)})]
    (is (= :incomplete (:outcome result)))
    (is (= :initialization-failed (get-in result [:data :failure-kind])))
    (is (= :machine-failure (:repair-class (first @findings))))
    (is (= :none (get-in (first @queued) [:achievement :tier])))))

;; ---------------------------------------------------------------------------
;; Bounded build-cure loop: a mechanically-detectable, author-curable build
;; failure bounces back to the SAME author with the exact error instead of
;; burning the whole click. The card gate and review gate are NOT weakened:
;; a bounce is a bounded cure window inside the attempt, not fail-open.
;; ---------------------------------------------------------------------------

(deftest card-failure-cured-on-first-bounce-grounds-the-change
  (let [cohort (retention-cohort "card-cure-first-bounce")
        {:keys [result]}
        (run-token-feature-card-attempt
         cohort (token-loop-exercised-decision)
         {:real-mission? true :cure-card feature-card-claim :artifacts? true})]
    (is (= :grounded-progress (:outcome result)))
    (is (= :feature-card-missing-or-invalid
           (get-in result [:data :build-retries 0 :failure-kind])))
    (is (= true (get-in result [:data :build-retries 0 :cured?])))
    (is (= 1 (count (:build-retries (:data result)))))
    (is (= "feature-cure"
           (get-in result
                   [:checkpoints :build :judgment :validation
                    :artifact-binding :fixture/job-id]))
        "reviewer falsification is bound to the terminal cure artifact")))

(deftest feature-card-cure-prompt-repeats-the-required-schema
  ;; Measured reproduction: the initial prompt specified the four-field card,
  ;; but the cure prompt collapsed it to `{...}`.  The author consequently
  ;; emitted the legacy :target/:change/:sha shape and the validator correctly
  ;; rejected it as :built-must-be-a-nonblank-string.  A retry is an executable
  ;; continuation of the same contract, so it must carry the schema in full.
  (let [prompt (#'runner/build-cure-prompt
                "author-x" "repair-x" "abc1234"
                "Author feature card is invalid: built-must-be-a-nonblank-string (source text)"
                {:failure-kind :feature-card-missing-or-invalid}
                "FULL_LOOP_FEATURE_CARD: {:target \"repair-x\" :change \"fix\" :sha \"abc1234\"}")]
    (doseq [required [":built \"...\""
                      ":want-coverage \"...\""
                      ":matches-intent? true"
                      ":things-to-try [\"command -> observation\"]"]]
      (is (str/includes? prompt required)
          (str "cure prompt retains required field " required)))
    (is (str/includes? prompt
                       "legacy :target/:change/:sha cards are invalid"))
    (is (str/includes? prompt "built-must-be-a-nonblank-string"))
    (is (str/includes? prompt
                       "FULL_LOOP_FEATURE_CARD: {:target "))))

(deftest card-cure-uses-terminal-commit-when-agency-ref-is-a-path
  ;; Live shape from canary-da9681ce: the substantive author commit was already
  ;; observed, the cure reply began with a valid feature card, but Agency
  ;; extracted "/eoi_network_test.clj" as its artifact-ref.  A metadata-only
  ;; card cure must use the valid terminal claim rather than treating the path
  ;; as a replacement commit.  The feature-card gate itself remains unchanged.
  (let [cohort (retention-cohort "card-cure-path-ref")
        {:keys [result artifact-sha]}
        (run-token-feature-card-attempt
         cohort (token-loop-exercised-decision)
         {:real-mission? true
          :cure-card feature-card-claim
          :cure-artifact-ref "/eoi_network_test.clj"
          :artifacts? true})]
    (is (= :grounded-progress (:outcome result)))
    (is (= artifact-sha (get-in result [:data :commit])))
    (is (= true (get-in result [:data :build-retries 0 :cured?])))
    (is (nil? (get-in result [:data :build-retries 0 :cure-rejected])))))

(deftest card-failure-not-cured-fails-after-exhausting-retries
  (let [{:keys [result]}
        (run-feature-card-attempt
         {:want-selection? true
          :author-card nil
          :cure-card nil})]
    (is (= :build-failed (:outcome result)))
    (is (= :feature-card-missing-or-invalid
           (get-in result [:data :failure-kind])))
    (is (= :marker-not-at-durable-prefix
           (get-in result [:data :feature-card-invalid-reason])))
    (is (= :text
           (get-in result [:data :feature-card-source])))
    (is (= false (get-in result [:data :build-retries 0 :cured?])))
    (is (= 1 (count (:build-retries (:data result)))))))

(deftest reviewer-request-changes-is-not-bounced
  ;; A reviewer REQUEST_CHANGES must NOT trigger a cure dispatch. The cure
  ;; loop wraps only artifact-only and feature-card checks — never the
  ;; reviewer gate.
  (let [{:keys [result dispatches]}
        (run-feature-card-attempt
         {:want-selection? true
          :author-card feature-card-claim
          :reviewer-execution {:executed false :tool-events 0
                               :command-events 0}})]
    (is (= :build-failed (:outcome result)))
    (is (= :review-execution-evidence-missing
           (get-in result [:data :failure-kind])))
    ;; Author dispatched once, reviewer dispatched once — no cure dispatch.
    (is (= 2 (count dispatches)))
    (is (= ["zai-5" "codex-7"] dispatches))))

(deftest build-cure-retries-zero-reproduces-todays-behavior
  (let [{:keys [result dispatches]}
        (run-feature-card-attempt
         {:want-selection? true
          :author-card nil
          :build-cure-retries 0})]
    (is (= :build-failed (:outcome result)))
    (is (= :feature-card-missing-or-invalid
           (get-in result [:data :failure-kind])))
    ;; No cure dispatch — only the initial author dispatch.
    (is (= 1 (count dispatches)))
    (is (= ["zai-5"] dispatches))
    ;; No build-retries recorded when retries is 0.
    (is (empty? (:build-retries (:data result))))))

(deftest artifact-only-failure-bounces-and-substantive-cure-commits-grounds
  (let [cohort (retention-cohort "artifact-cure")
        {:keys [result]}
        (run-token-feature-card-attempt
         cohort (token-loop-exercised-decision)
         {:real-mission? true
          :initial-author-card feature-card-claim
          :initial-artifact-ref "bad-commit"
          :cure-card feature-card-claim
          :artifacts? true
          :build-files-fn
          (fn [commit]
            (if (= "bad-commit" commit)
              ["data/fold-turns/selection-authoring-flights.edn"]
              ["src/feature.clj" "logic/feature-witness.edn"]))})]
    (is (= :grounded-progress (:outcome result)))
    (is (= :verified
           (get-in result [:checkpoints :build :judgment :validation
                           :reviewer-falsifier-verification :status])))
    (is (= :artifact-only
           (get-in result [:data :build-retries 0 :failure-kind])))
    (is (= true (get-in result [:data :build-retries 0 :cured?])))
    (is (= 1 (count (:build-retries (:data result)))))))

(defn- tmp-cohort-root []
  (.getPath (.toFile (Files/createTempDirectory
                      "wm-runner-cohort-test"
                      (make-array FileAttribute 0)))))

(defn- tiny-target-prereg [path]
  ;; Write a minimal preregistration with stopping-rule target 1.
  (let [prereg {:cohort/id :test-cohort-exhaustion
                :protocol/version 4
                :status :preregistered
                :registered-on "2026-07-25"
                :purpose "Test fixture: target 1 cohort for stopping-rule verification."
                :activation :separate-append-only-marker
                :population "Test"
                :stopping-rule
                {:unit :trigger-opportunity
                 :target 1
                 :rule "Count 1 distinct eligible trigger opportunity."
                 :counts-as-attempt
                 [:selected-and-dispatched :abstained :no-selection
                  :agent-unavailable :substrate-unavailable :guardrail-refusal
                  :dispatch-failed :build-failed :grounded-no-change
                  :grounded-change]
                 :excluded [:manual-test :replay :duplicate-opportunity :pre-activation]
                 :replacement "None."}
                :allowed-triggers #{:duree-click-on-demand :duree-click-continuous
                                    :test-trigger}
                :checkpoint-order [:time-step :selection :construction :dispatch
                                   :build :adjudication :closed]
                :required-before-close #{:selection :construction :dispatch :build
                                         :adjudication}
                ;; production preregs validate close cells against this
                ;; contract; an empty map here let an invalid containment
                ;; cell pass tests while orphaning cohort-54 attempt-001
                :checkpoint-contract
                {:closed [:outcome :grounded? :artifact-only?
                          :duration-ms :resource-use]}
                :grounded-success {:outcome :grounded-change
                                   :requires []
                                   :artifact-only-counts? false}
                :machine-evolution {:allowed? true :rule "" :per-attempt-provenance []
                                    :epoch-boundary "" :analysis ""}
                :analysis {:primary [] :secondary [] :reporting ""}}]
    (io/make-parents path)
    (spit path (pr-str prereg))
    path))

(defn- exhaust-cohort! [prereg-path data-root]
  ;; Activate the cohort and open 1 attempt (exhausting target 1).
  ;; Returns the attempt-id of the sole attempt.
  (cohort/activate! prereg-path data-root)
  (let [term {:judgment {:opportunity-id "test/exhausting-attempt"
                         :trigger :test-trigger
                         :machine-state {:tick 1}
                         :agent-roster []
                         :code-state {:git-sha "abc" :git-dirty? false
                                      :resolved-mode-flags {}
                                      :configuration-digest "test"}
                         :semantic-epoch :test}
              :ground {:kind :test-witness}}]
    (:attempt/id (cohort/start-attempt! prereg-path data-root term))))

(deftest cohort-window-exhaustion-records-a-beyond-window-attempt
  "The cohort target bounds the measured window, not scheduler execution.
  Once target 1 has one attempt, the next opportunity must be retained and
  explicitly marked outside the window. This stays hermetic by exercising the
  cohort boundary directly; invoking the whole runner here would continue to
  selection and could reach live Agency dispatch.

  Typed recognition of old :stopping-rule-reached exceptions remains covered
  separately by stopping-rule-recognition-is-typed-not-textual."
  (let [data-root (tmp-cohort-root)
        prereg-path (str data-root "/cohort.edn")
        _ (tiny-target-prereg prereg-path)
        _ (exhaust-cohort! prereg-path data-root)
        event (cohort/start-attempt!
               prereg-path data-root
               {:judgment {:opportunity-id "test/post-window"
                           :trigger :test-trigger
                           :machine-state {:tick 2}
                           :agent-roster []
                           :code-state {:git-sha "abc" :git-dirty? false
                                        :resolved-mode-flags {}
                                        :configuration-digest "test"}
                           :semantic-epoch :test}
                :ground {:kind :test-witness}})]
    (is (true? (:cohort/beyond-window? event)))
    (is (= {:target 1 :attempted 1} (:cohort/window event)))
    (is (= "test/post-window"
           (get-in event [:payload :judgment :opportunity-id])))))

(deftest stopping-rule-recognition-is-typed-not-textual
  "Independent review of 6657f4c (codex-1): recognition must be typed
  cause-chain handling. Positive: the marker survives a wrapper that buries
  the ex-data. Negative: an untyped failure whose message merely mentions the
  phrase must NOT be classified as normal completion."
  (let [phases (atom [])
        base (assoc (readiness-run-opts
                     phases
                     (fn [_] {:zai-1 {:status "idle" :invoke-ready? true}
                              :codex-1 {:status "idle" :invoke-ready? true}}))
                    :cohort? true
                    :trigger :test-trigger
                    :opportunity-id "test/typed-recognition"
                    :semantic-epoch :test
                    :author "zai-1"
                    :reviewer "codex-1")]
    ;; positive: typed marker buried one level down a cause chain
    (let [repair-calls (atom [])
          opts (assoc base
                      :repair-system-record-fn
                      (fn [m] (swap! repair-calls conj m)
                        {:repair/id "should-not-fire"})
                      :queue-fn identity)]
      (with-redefs [cohort/start-attempt!
                    (fn [& _]
                      (throw (ex-info "cohort cell write failed"
                                      {:io :telemetry-wrapper}
                                      (ex-info "cohort stopping rule reached"
                                               {:cohort/error :stopping-rule-reached
                                                :target 2 :attempted 2}))))]
        (let [result (runner/run-opportunity! opts)]
          (is (= :cohort-complete (:outcome result))
              "typed marker in the cause chain is normal completion")
          (is (= 2 (get-in result [:data :target]))
              "target/attempted come from the typed cause, not the wrapper")
          (is (empty? @repair-calls)))))
    ;; negative: phrase in the message, no typed marker anywhere
    (let [repair-calls (atom [])
          opts (assoc base
                      :repair-system-record-fn
                      (fn [m] (swap! repair-calls conj m)
                        {:repair/id "repair-untyped"})
                      :queue-fn identity)]
      (with-redefs [cohort/start-attempt!
                    (fn [& _]
                      (throw (ex-info
                              "failed to record telemetry for: cohort stopping rule reached"
                              {:io :unrelated})))]
        (let [result (runner/run-opportunity! opts)]
          (is (not= :cohort-complete (:outcome result))
              "message text alone must never classify as completion")
          (is (seq @repair-calls)
              "an untyped initialization failure must open a repair obligation"))))))

(deftest cohort-complete-is-exempt-from-t3-not-in-outcome-kinds
  ":cohort-complete is a scheduler-level signal, NOT an attempt outcome.
  It must NOT be in outcome-kinds (which validates close checkpoints),
  but T3 tripwire must accept it without emitting :unknown-outcome or
  :missing-durable-stop-line (since no attempt was opened)."
  (is (not (contains? cohort/outcome-kinds :cohort-complete))
      ":cohort-complete must NOT pollute outcome-kinds (attempt outcomes)")
  (let [obs {:phase :opportunity :transition :end
             :outcome :cohort-complete :cohort? true
             :attempt-id "cohort-complete-test"}]
    (is (empty? (tripwire/evaluate-wire :T3 obs))
        "T3 must not fire on :cohort-complete (no unknown-outcome, no missing-stop-line)")))

;; --- transport failure typing (repair-attempt-057-untyped-failure) ----------

(deftest public-independent-review-evidence-uses-production-gates
  (let [job {:job-id "review-1" :state "done"
                         :result-summary "FULL_LOOP_REVIEW: APPROVE"
             :execution {:executed true :tool-events 1 :command-events 1}}]
    (is (false? (:valid? (runner/independent-review-evidence
                          ["qualification.edn"] (dissoc job :execution)))))
    (is (true? (:valid? (runner/independent-review-evidence ["qualification.edn"] job))))
    (is (true? (:valid? (runner/independent-review-evidence ["repair.clj"] job))))
    (is (false? (:valid? (runner/independent-review-evidence
                          ["repair.clj"] (assoc job :state "running")))))
    (is (false? (:valid? (runner/independent-review-evidence
                          ["repair.clj"] (assoc job :execution {})))))))

;; attempt-057 died at :selection with java.net.http.HttpTimeoutException after
;; 100s. Raw transport exceptions carry no ex-data, so failure-kind-from fell to
;; :untyped-failure and repair-class-for sent that down :else to :machine-failure
;; — demanding :distinct-repair-commit and :independent-review for a network
;; condition no code change can fix. These pin the typing both ways.

(def ^:private failure-kind-from* #'runner/failure-kind-from)
(def ^:private repair-class-for* #'runner/repair-class-for)

(deftest transport-exceptions-are-typed-environmental
  (testing "timeouts type as :transport-timeout and hold, not blame the machine"
    (doseq [e [(java.net.http.HttpTimeoutException. "request timed out")
               (java.net.SocketTimeoutException. "read timed out")]]
      (is (= :transport-timeout (failure-kind-from* e))
          (str (.getName (class e)) " must type as :transport-timeout"))
      (is (= :environmental-hold (repair-class-for* (failure-kind-from* e)))
          "a transport timeout is an environmental hold, not a machine failure")))
  (testing "connect-side failures type as :transport-unavailable"
    (doseq [e [(java.net.ConnectException. "connection refused")
               (java.net.UnknownHostException. "no such host")]]
      (is (= :transport-unavailable (failure-kind-from* e)))
      (is (= :environmental-hold (repair-class-for* (failure-kind-from* e))))))
  (testing "the cause chain is walked — these arrive wrapped in ex-info"
    (let [wrapped (ex-info "strategic selection failed" {}
                           (java.net.http.HttpTimeoutException. "request timed out"))]
      (is (= :transport-timeout (failure-kind-from* wrapped))
          "attempt-057's shape: a typed throw wrapping a transport cause"))))

(deftest transport-typing-is-fail-closed
  (testing "an unrecognised exception STAYS untyped and keeps the heavy contract"
    (let [e (RuntimeException. "boom")]
      (is (= :untyped-failure (failure-kind-from* e))
          "narrowing the untyped bucket must never widen the escape hatch")
      (is (= :machine-failure (repair-class-for* (failure-kind-from* e))))))
  (testing "explicit ex-data typing still wins over the transport cause"
    (let [e (ex-info "build failed" {:failure-kind :build-failed}
                     (java.net.http.HttpTimeoutException. "request timed out"))]
      (is (= :build-failed (failure-kind-from* e))
          "a phase that classified its own failure keeps that classification")
      (is (= :machine-failure (repair-class-for* (failure-kind-from* e)))))))

(deftest bare-socket-closure-is-narrowly-typed-environmental
  (testing "the measured peer closure is transport-unavailable"
    (let [e (java.net.SocketException. "Socket closed")]
      (is (= :transport-unavailable (failure-kind-from* e)))
      (is (= :environmental-hold (repair-class-for* (failure-kind-from* e))))))
  (testing "other bare SocketException messages remain fail-closed"
    (let [e (java.net.SocketException. "Socket option failed")]
      (is (= :untyped-failure (failure-kind-from* e)))
      (is (= :machine-failure (repair-class-for* (failure-kind-from* e)))))))

;; --- revision round 2 (reviewer findings) ----------------------------------

(deftest generic-timeout-is-not-a-transport-escape
  ;; java.util.concurrent.TimeoutException is raised by ANY bounded wait —
  ;; future/get, executor shutdown, an internal poll — not only by transport.
  ;; Typing it environmental would let a genuinely hung machine path escape the
  ;; machine-failure contract, which is the widening this repair must not do.
  (let [e (java.util.concurrent.TimeoutException. "timed out")]
    (is (= :untyped-failure (failure-kind-from* e))
        "a generic bounded-wait timeout is NOT a transport condition")
    (is (= :machine-failure (repair-class-for* (failure-kind-from* e)))
        "it keeps the heavy contract")
    (is (= :transport-timeout
           (failure-kind-from* (java.net.SocketTimeoutException. "read timed out")))
        "while a socket-specific timeout still types as transport")))

(deftest explicit-typing-wins-at-any-depth-in-the-cause-chain
  (testing "typed ex-info wrapped by an untyped throw, over a transport cause"
    ;; RuntimeException (untyped) -> ex-info :build-failed -> HttpTimeoutException.
    ;; Walking only the TOP throwable would miss :build-failed and let the
    ;; transport cause outrank a real machine failure.
    (let [e (RuntimeException.
             "wrapper"
             (ex-info "build failed" {:failure-kind :build-failed}
                      (java.net.http.HttpTimeoutException. "request timed out")))]
      (is (= :build-failed (failure-kind-from* e)))
      (is (= :machine-failure (repair-class-for* (failure-kind-from* e)))
          "a typed machine failure must not be downgraded to environmental")))
  (testing ":outcome typing is honoured at depth too"
    (let [e (RuntimeException.
             "wrapper"
             (ex-info "no selection" {:outcome :no-selection}
                      (java.net.ConnectException. "connection refused")))]
      (is (= :no-selection (failure-kind-from* e)))
      (is (= :environmental-hold (repair-class-for* (failure-kind-from* e))))))
  (testing "with no explicit typing anywhere, the transport cause still types"
    (let [e (RuntimeException.
             "wrapper"
             (RuntimeException.
              "inner"
              (java.net.http.HttpTimeoutException. "request timed out")))]
      (is (= :transport-timeout (failure-kind-from* e))
          "attempt-057 remains fixed through a deeper untyped chain"))))

;; --- outer-boundary transport typing (repair-attempt-058-untyped-failure) ---
;; attempt-058 repeated attempt-057's shape: HttpTimeoutException at :selection,
;; recorded :untyped-failure. The classifier repair covered close! inside
;; run-opportunity-core!, but run-opportunity!'s outer boundary HARDCODED
;; :machine-failure / :initialization-failed for every throwable — so the same
;; network fault arriving a moment earlier, before an attempt can own it, was
;; still charged to the machine.

(deftest initialization-transport-failure-is-environmental
  (let [findings (atom [])
        queued (atom [])
        result
        (runner/run-opportunity!
         {:cohort? false :author "zai-5" :reviewer "codex-7" :repair-reviewer "codex-1"
          :phase-log nil
          :phase-log-fn (fn [_]
                          (throw (java.net.http.HttpTimeoutException.
                                  "request timed out")))
          :repair-system-record-fn
          (fn [finding]
            (swap! findings conj finding)
            (assoc finding :repair/id "repair-initialization-transport"))
          :queue-fn #(swap! queued conj %)})]
    (is (= :incomplete (:outcome result)))
    (is (= :transport-timeout (get-in result [:data :failure-kind]))
        "a transport timeout at the outer boundary is typed, not :initialization-failed")
    (is (= :environmental-hold (:repair-class (first @findings)))
        "and it must not open a machine-failure repair")
    (is (= [:cleared-precondition :grounded-production-shaped-successor]
           (:requires (:discharge-contract (first @findings))))
        "the discharge follows the corrected class")
    (is (= :initialization (:failure-stage (first @findings)))
        "the stage is still honestly :initialization")
    (is (= :transport-timeout (get-in (first @queued) [:failure :kind]))
        "the morning brief carries the same typed kind")))

(deftest initialization-socket-closure-is-environmental
  (let [findings (atom [])
        result
        (runner/run-opportunity!
         {:cohort? false :author "zai-5" :reviewer "codex-7" :repair-reviewer "codex-1"
          :phase-log nil
          :phase-log-fn (fn [_]
                          (throw (java.net.SocketException. "Socket closed")))
          :repair-system-record-fn
          (fn [finding]
            (swap! findings conj finding)
            (assoc finding :repair/id "repair-initialization-socket-closed"))
          :queue-fn (fn [_])})]
    (is (= :incomplete (:outcome result)))
    (is (= :transport-unavailable (get-in result [:data :failure-kind])))
    (is (= :environmental-hold (:repair-class (first @findings))))
    (is (= :initialization (:failure-stage (first @findings))))))

(deftest initialization-non-transport-failure-stays-machine-failure
  ;; Fail-closed twin of the above, and of
  ;; initialization-failure-opens-emergency-stop-line: anything that is not a
  ;; recognised transport condition keeps the full machine-failure contract.
  (let [findings (atom [])
        result
        (runner/run-opportunity!
         {:cohort? false :author "zai-5" :reviewer "codex-7" :repair-reviewer "codex-1"
          :phase-log nil
          :phase-log-fn (fn [_] (throw (RuntimeException. "sink exploded")))
          :repair-system-record-fn
          (fn [finding]
            (swap! findings conj finding)
            (assoc finding :repair/id "repair-initialization-unknown"))
          :queue-fn (fn [_])})]
    (is (= :initialization-failed (get-in result [:data :failure-kind])))
    (is (= :machine-failure (:repair-class (first @findings))))
    (is (= [:distinct-repair-commit :independent-review
            :grounded-repair :distinct-production-shaped-successor]
           (:requires (:discharge-contract (first @findings)))))))

(deftest initialization-containment-propagates-stable-occurrence-identity
  ;; The four T8 echoes were reminted because this boundary generated a fresh
  ;; UUID on every catch. A retry observation of the same authority-qualified
  ;; run/event/kind must carry the same occurrence and display attempt id.
  (let [findings (atom [])
        opts {:run-id "authority-run/echo-1"
              :cohort? false
              :phase-log nil
              :phase-log-fn
              (fn [_]
                (throw (ex-info "T8 halted"
                                {:failure-kind :tripwire-tripped
                                 :trip/id "trip-stable-1"})))
              :repair-system-record-fn
              (fn [finding]
                (swap! findings conj finding)
                (assoc finding :repair/id "repair-occurrence-fixture"))
              :queue-fn (fn [_])}
        first-result (runner/run-opportunity! opts)
        second-result (runner/run-opportunity! opts)
        occurrences (mapv :occurrence @findings)]
    (is (= 2 (count occurrences)))
    (is (= (:occurrence/id (first occurrences))
           (:occurrence/id (second occurrences))))
    (is (= :tripwire-tripped
           (:occurrence/failure-kind (first occurrences))))
    (is (= (:attempt-id first-result) (:attempt-id second-result)))
    (is (= (get-in first-result [:data :repair/occurrence])
           (first occurrences)))))

(deftest initialization-retry-reuses-real-finding-and-appends-observation
  (let [root (.getPath (.toFile (Files/createTempDirectory
                                 "wm-initialization-occurrence-"
                                 (make-array FileAttribute 0))))
        opts {:run-id "authority-run/real-retry"
              :cohort? false :phase-log nil
              :phase-log-fn
              (fn [_]
                (throw (ex-info "T8 halted"
                                {:failure-kind :tripwire-tripped
                                 :trip/id "trip-real-retry"})))
              :repair-system-record-fn
              (fn [finding] (repair/record-system-failure! root finding))
              :queue-fn (fn [_])}
        first-result (runner/run-opportunity! opts)
        finding (get-in first-result [:data :repair-obligation])
        finding-path (io/file root "findings" (str (:repair/id finding) ".edn"))
        original-bytes (Files/readAllBytes (.toPath finding-path))
        _ (Thread/sleep 2)
        second-result (runner/run-opportunity! opts)
        replay (get-in second-result [:data :repair-obligation])
        evidence-dir (io/file root "occurrence-evidence"
                              (get-in finding [:repair/occurrence :occurrence/id]))]
    (is (= (:repair/id finding) (:repair/id replay)))
    (is (= (:opened-at finding) (:opened-at replay)))
    (is (java.util.Arrays/equals
         original-bytes (Files/readAllBytes (.toPath finding-path))))
    (is (= 1 (count (filter #(and (.isFile %)
                                  (str/ends-with? (.getName %) ".edn"))
                            (file-seq (io/file root "findings"))))))
    (is (= 2 (count (filter #(.isFile %) (file-seq evidence-dir)))))))

;; --- revision round 2 (reviewer finding) ------------------------------------
;; Consulting transport typing FIRST at the outer boundary was a fail-open: an
;; ex-info{:failure-kind :build-failed} wrapping any transport cause had that
;; cause found by the chain walk and was downgraded to :environmental-hold, so a
;; real typed machine failure escaped its own contract. Precedence at this
;; boundary now matches failure-kind-from exactly.

(deftest outer-boundary-does-not-downgrade-typed-machine-failures
  (testing "explicit typing wins over a transport cause deeper in the chain"
    (let [findings (atom [])
          result
          (runner/run-opportunity!
           {:cohort? false :author "zai-5" :reviewer "codex-7" :repair-reviewer "codex-1"
            :phase-log nil
            :phase-log-fn (fn [_]
                            (throw (ex-info "build failed"
                                            {:failure-kind :build-failed}
                                            (java.net.http.HttpTimeoutException.
                                             "request timed out"))))
            :repair-system-record-fn
            (fn [finding]
              (swap! findings conj finding)
              (assoc finding :repair/id "repair-initialization-typed"))
            :queue-fn (fn [_])})]
      (is (= :build-failed (get-in result [:data :failure-kind]))
          "a typed machine failure must keep its own kind")
      (is (= :machine-failure (:repair-class (first @findings)))
          "and must NOT be downgraded to environmental by its transport cause")
      (is (= [:distinct-repair-commit :independent-review
              :grounded-repair :distinct-production-shaped-successor]
             (:requires (:discharge-contract (first @findings)))))))
  (testing "a bare transport failure is still typed environmental"
    ;; attempt-058's own case must survive the precedence change.
    (let [findings (atom [])
          result
          (runner/run-opportunity!
           {:cohort? false :author "zai-5" :reviewer "codex-7" :repair-reviewer "codex-1"
            :phase-log nil
            :phase-log-fn (fn [_]
                            (throw (java.net.http.HttpTimeoutException.
                                    "request timed out")))
            :repair-system-record-fn
            (fn [finding]
              (swap! findings conj finding)
              (assoc finding :repair/id "repair-initialization-transport-2"))
            :queue-fn (fn [_])})]
      (is (= :transport-timeout (get-in result [:data :failure-kind])))
      (is (= :environmental-hold (:repair-class (first @findings)))))))

;; --- class-based transport typing --------------------------------------------
;; repair-initialization-6dd14f9e: SocketException "Socket closed" at
;; :initialization. The transport map was keyed on EXACT class name, so every
;; subclass fell through — java.net.BindException took the machine-failure
;; contract, and the bare-SocketException carve-out was keyed on one literal
;; message, so the identical condition worded "Socket is closed" landed on the
;; opposite side. Matching is now by class, with the message gate enumerated.

(deftest transport-typing-matches-by-class-not-name
  (testing "subclasses of a recognised condition are covered without enumeration"
    (doseq [e [(java.net.http.HttpConnectTimeoutException. "connect timed out")
               (java.net.BindException. "address already in use")
               (java.net.NoRouteToHostException. "no route")]]
      (is (= :environmental-hold (repair-class-for* (failure-kind-from* e)))
          (str (.getName (class e)) " is a transport condition"))))
  (testing "the recorded initialization failure types environmental"
    (let [e (java.net.SocketException. "Socket closed")]
      (is (= :transport-unavailable (failure-kind-from* e)))
      (is (= :environmental-hold (repair-class-for* (failure-kind-from* e)))))))

(deftest transport-message-typing-is-enumerated-not-fuzzy
  (testing "known JDK wordings for a channel that went away are all typed alike"
    ;; Before this, only "socket closed" was listed, so "Socket is closed" —
    ;; thrown by several JDK call sites for the SAME condition — took the
    ;; machine-failure contract. That was a coin-flip on wording, not a policy.
    (doseq [m ["Socket closed" "socket closed"
               "Connection reset" "Broken pipe" "  CONNECTION RESET BY PEER  "]]
      (is (= :transport-unavailable
             (failure-kind-from* (java.net.SocketException. m)))
          (str "SocketException " (pr-str m) " must type as transport"))))
  (testing "FAIL-CLOSED: a bare SocketException outside the set stays heavy"
    ;; Not fuzzy-matched: an unrecognised wording keeps the machine-failure
    ;; contract, so a genuine use-after-close bug is not laundered into an
    ;; environmental hold.
    (doseq [e [(java.net.SocketException.)
               (java.net.SocketException. "some unrelated socket problem")]]
      (is (= :untyped-failure (failure-kind-from* e)))
      (is (= :machine-failure (repair-class-for* (failure-kind-from* e))))))
  (testing "\"Socket is closed\" is LOCAL use-after-close and stays a machine fault"
    ;; One word from a listed entry, and on the opposite side on purpose. On this
    ;; JDK, calling getInputStream/getOutputStream/setSoTimeout/bind on a closed
    ;; java.net.Socket throws SocketException "Socket is closed" — that is our
    ;; own code misusing a socket, not a channel that went away, so it must NOT
    ;; discharge as :environmental-hold.
    (let [e (java.net.SocketException. "Socket is closed")]
      (is (= :untyped-failure (failure-kind-from* e)))
      (is (= :machine-failure (repair-class-for* (failure-kind-from* e)))))
    (is (= :transport-unavailable
           (failure-kind-from* (java.net.SocketException. "Socket closed")))
        "while \"Socket closed\" — a blocking op aborted by channel loss — is transport")))

(deftest ineligible-trigger-reaches-the-boundary-as-environmental-hold
  "Independent review of 4fea3b3 (codex-1): the cohort test proves the throw
  carries :failure-kind :trigger-ineligible, but stops before the runner mapping
  it was changed to feed. This drives the WHOLE path — a real cohort refusal,
  produced by the real start-attempt! guard, through run-opportunity!'s outer
  boundary — and asserts the obligation that actually gets recorded.

  Grounds repair-initialization-1f894133, where exactly this refusal was
  recorded as :initialization-failed / :machine-failure."
  (let [data-root (tmp-cohort-root)
        prereg-path (str data-root "/cohort.edn")
        _ (tiny-target-prereg prereg-path)
        _ (cohort/activate! prereg-path data-root)
        repair-calls (atom [])
        queue-calls (atom [])]
    (with-redefs [cohort/default-preregistration prereg-path
                  cohort/default-data-root data-root]
      (let [result (runner/run-opportunity!
                    {;; NOT in :allowed-triggers — the real guard refuses this
                     :trigger :instrumented-campaign-repair
                     :cohort? true
                     :opportunity-id "test/ineligible-trigger"
                     :semantic-epoch :test
                     :author "zai-1"
                     :reviewer "codex-1"
                     :repair-system-record-fn
                     (fn [m] (swap! repair-calls conj m)
                       (assoc m :repair/id "repair-ineligible-trigger"))
                     :queue-fn (fn [m] (swap! queue-calls conj m)
                                 {:morning-brief/addendum-id "brief-ineligible"})})
            finding (first @repair-calls)
            terminal-item
            (some #(when (and (map? %) (contains? % :outcome)) %)
                  @queue-calls)]
        (is (= :incomplete (:outcome result)))
        (is (= 1 (count @repair-calls))
            "the refusal must still open exactly one stop-line obligation")
        (is (= :trigger-ineligible (get-in result [:data :failure-kind]))
            "the typed kind must survive to the boundary, not become :initialization-failed")
        (is (= :trigger-ineligible (:failure-kind finding)))
        (is (= :environmental-hold (:repair-class finding))
            "an unpreregistered trigger is a precondition, not a machine defect")
        (is (= [:cleared-precondition :grounded-production-shaped-successor]
               (:requires (:discharge-contract finding)))
            "so the discharge is: preregister the trigger, or use an eligible one")
        (is (= :trigger-ineligible (get-in terminal-item [:failure :kind]))
            "and the morning brief carries the same typed kind")))))

(deftest eligible-trigger-does-not-open-a-trigger-ineligible-obligation
  "Fail-closed twin: the guard is not disabled. An ELIGIBLE trigger on the same
  cohort must not produce a :trigger-ineligible finding."
  (let [data-root (tmp-cohort-root)
        prereg-path (str data-root "/cohort.edn")
        _ (tiny-target-prereg prereg-path)
        _ (cohort/activate! prereg-path data-root)
        repair-calls (atom [])]
    (with-redefs [cohort/default-preregistration prereg-path
                  cohort/default-data-root data-root]
      (let [result (runner/run-opportunity!
                    {:trigger :test-trigger
                     :cohort? true
                     :opportunity-id "test/eligible-trigger"
                     :semantic-epoch :test
                     :author "zai-1"
                     :reviewer "codex-1"
                     ;; This test exercises trigger admission only. An empty
                     ;; injected roster bounds it immediately after the real
                     ;; cohort guard, before substrate, selection, or a live
                     ;; Agency author can be reached.
                     :roster-fn (fn [_] {})
                     :repair-system-record-fn
                     (fn [m] (swap! repair-calls conj m)
                       (assoc m :repair/id "repair-eligible"))
                     :queue-fn (fn [_] {:morning-brief/addendum-id "brief"})})]
        (is (not= :trigger-ineligible (get-in result [:data :failure-kind]))
            "an eligible trigger must never be typed :trigger-ineligible")
        (is (empty? (filter #(= :trigger-ineligible (:failure-kind %)) @repair-calls))
            "and must not open a trigger-ineligible obligation")))))

;; --- claimed-commit shape (repair-canary-067cd51a) ---------------------------
;; A cure turn had its claimed commit extracted as "/test_fm001_budgeted_solve.py"
;; — a file path — and the bounce was rejected :cure-commit-unresolved. That
;; blames the author for naming a commit that is not there, when in fact nothing
;; ever extracted a commit. find-commit-repo shells `git cat-file -e <x>^{commit}`
;; for any string, so the two faults were indistinguishable.

(deftest cure-claiming-a-non-commit-is-typed-malformed-not-unresolved
  "The measured case from repair-canary-067cd51a: a cure turn whose claimed
  commit was extracted as a FILE PATH. It must still be rejected — nothing is
  loosened — but typed as an extraction fault, not as the author naming a
  commit that is not there."
  (let [cure-prompts (atom [])
        opts {:build-cure-retries 1
              :phase-log (str (System/getProperty "java.io.tmpdir")
                              "/cure-malformed-test-phase.log")
              :dispatch-fn (fn [_ _ _ _ prompt]
                             (swap! cure-prompts conj prompt)
                             {:job-id "cure-1"})
              :poll-fn (fn [_ _]
                         {:job-id "cure-1" :state "done"
                          :artifact-ref "/test_fm001_budgeted_solve.py"
                          :result-summary
                          (str "FULL_LOOP_FEATURE_CARD: {:built \"x\" :want-coverage \"y\""
                               " :matches-intent? true :things-to-try [\"a -> b\"]}"
                               "\nFULL_LOOP_AUTHOR: DONE /test_fm001_budgeted_solve.py")})
              :resolve-build-fn (fn [_] nil)}
        thrown (try
                 (#'runner/build-cure-loop
                  opts {} "author-x" (atom 0)
                  "target-x" "orig123" "/repo" ["src/x.clj"]
                  {:job-id "author-1" :state "done"
                   :result-summary "FULL_LOOP_AUTHOR: DONE orig123"
                   :events [{:type "text" :text "prose"}]}
                  false
                  {:repo "/repo" :pre-dispatch-head "base"})
                 nil
                 (catch clojure.lang.ExceptionInfo e (ex-data e)))]
    (is (some? thrown))
    (is (= false (get-in thrown [:build-retries 0 :cured?]))
        "still rejected: the guard narrows the diagnosis, not the gate")
    (is (= :cure-commit-malformed
           (get-in thrown [:build-retries 0 :cure-rejected]))
        "a file path is not an unresolvable commit; it is not a commit")
    (is (= "/test_fm001_budgeted_solve.py"
           (get-in thrown [:build-retries 0 :claimed-commit]))
        "the offending value is preserved so the extractor can be found")))

(deftest commit-ish-accepts-real-object-names
  (testing "full and abbreviated shas, either case"
    (doseq [c ["7ed10a45534bb135afb26cf494a3d0f240092535"
               "5818c67"
               "c0798dfd8a8200123fe93a845c8547beebe23de0"
               "ABCDEF1234"]]
      (is (runner/commit-ish? c) (str (pr-str c) " is a git object name")))))

(deftest commit-ish-rejects-things-that-are-not-commits
  (testing "the measured case: a file path fragment"
    (is (not (runner/commit-ish? "/test_fm001_budgeted_solve.py"))))
  (testing "other non-commits"
    (doseq [c [nil "" "   " "abc123" "not-a-sha"
               "tests/test_fm001_budgeted_solve.py"
               "7ed10a45534bb135afb26cf494a3d0f240092535extra"
               "7ed10a4 " "zzzzzzz" :keyword 42]]
      (is (not (runner/commit-ish? c))
          (str (pr-str c) " must not pass as a commit")))))

(deftest resolve-build-refuses-non-commit-without-touching-git
  "Guard at the source, so every caller is protected — not just the cure path.

  Asserting only that the result is nil would NOT test the guard: git rejects a
  bogus ref anyway, so deleting the guard leaves the return value unchanged.
  (Mutation testing showed exactly that.) What the guard actually buys is that a
  value which is not a commit never reaches the repository probe at all, so this
  asserts find-commit-repo is not called."
  (let [probes (atom [])]
    (with-redefs [futon2.aif.full-loop-runner/find-commit-repo
                  (fn [c] (swap! probes conj c) nil)]
      (doseq [bad ["/test_fm001_budgeted_solve.py" nil "not-a-sha" "" "abc123"]]
        (is (nil? (runner/resolve-build bad))))
      (is (empty? @probes)
          "a non-commit must never be probed against the repositories")
      ;; and a well-formed sha DOES reach the probe — the guard is a filter,
      ;; not a blanket refusal.
      (is (nil? (runner/resolve-build "deadbee1234567890abcdef1234567890abcdef1")))
      (is (= ["deadbee1234567890abcdef1234567890abcdef1"] @probes)))))


;; --- revision prompts must name the AUTHORED commit -------------------------
;; repair-canary-067cd51a: the revision prompt carried prior-commits ["c0798df"]
;; — the pre-dispatch head, a trigger-classification test commit — instead of
;; the repair actually under review. The reviewer read an unrelated commit and
;; rejected on artifact-binding grounds.

(deftest revision-prompt-names-the-observed-authored-commit
  (let [prompts (atom [])
        authored "f0e7778d324a6560582ac231c45ab2085b8bae73"
        base "c0798dfd8a8200123fe93a845c8547beebe23de0"
        opts {:revision-rounds 1
              :phase-log (str (System/getProperty "java.io.tmpdir")
                              "/revision-binding-test-phase.log")
              :dispatch-fn (fn [_ _ _ _ prompt]
                             (swap! prompts conj prompt)
                             {:job-id "rev-1"})
              :poll-fn (fn [_ _] {:job-id "rev-1" :state "error"})
              :repo-head-observation-fn (fn [_] {:head base :observed-at-ms 0})}]
    (try
      (#'runner/run-revision-round
       opts {} "claude-7" "codex-1" (atom 0) "target-x" {}
       "/home/joe/code/futon2" base ["src/x.clj"]
       {:job-id "author-1" :state "done"}
       ;; artifact-binding observed a VALID authored commit
       {:fresh-author? true :repo "/home/joe/code/futon2" :commit authored}
       {:job-id "review-1" :state "done"
        :result-summary "FULL_LOOP_REVIEW: REQUEST_CHANGES do the thing"}
       nil [])
      (catch clojure.lang.ExceptionInfo _ nil))
    (is (seq @prompts) "a revision must have been dispatched")
    (let [prompt (first @prompts)
          lines (str/split-lines prompt)
          prior-line (some #(when (str/starts-with? % "YOUR PRIOR COMMIT SHAS:") %)
                           lines)
          base-line (some #(when (str/starts-with? % "TARGET REPOSITORY BASE HEAD:") %)
                          lines)]
      (is (str/includes? prior-line authored)
          "the prior-commit field names the commit the author made")
      (is (not (str/includes? prior-line base))
          "the unrelated pre-dispatch head is not a prior authored commit")
      (is (str/includes? base-line base)
          "the pre-dispatch head remains in its repository-safety field"))))

(deftest revision-prompt-falls-back-when-no-valid-authored-commit
  "artifact-binding/:commit is nil unless the observation was valid. With no
  authored commit observed, the prompt falls back rather than inventing one —
  and a malformed binding is never sent as a commit."
  (let [prompts (atom [])
        base "c0798dfd8a8200123fe93a845c8547beebe23de0"
        run (fn [binding]
              (reset! prompts [])
              (let [opts {:revision-rounds 1
                          :phase-log (str (System/getProperty "java.io.tmpdir")
                                          "/revision-fallback-test-phase.log")
                          :dispatch-fn (fn [_ _ _ _ p]
                                         (swap! prompts conj p) {:job-id "rev-1"})
                          :poll-fn (fn [_ _] {:job-id "rev-1" :state "error"})
                          :repo-head-observation-fn (fn [_] {:head base :observed-at-ms 0})}]
                (try
                  (#'runner/run-revision-round
                   opts {} "claude-7" "codex-1" (atom 0) "target-x" {}
                   "/home/joe/code/futon2" base ["src/x.clj"]
                   {:job-id "author-1" :state "done"}
                   binding
                   {:job-id "review-1" :state "done"
                    :result-summary "FULL_LOOP_REVIEW: REQUEST_CHANGES x"}
                   nil [])
                  (catch clojure.lang.ExceptionInfo _ nil))
                (first @prompts)))]
    (testing "no observed commit -> fall back to the bound commit"
      (is (str/includes? (run {:fresh-author? true :commit nil}) base)))
    (testing "a non-commit binding is NOT sent as a commit"
      (let [prompt (run {:fresh-author? true :commit "/tests/x_test.clj"})]
        (is (not (str/includes? prompt "/tests/x_test.clj")))
        (is (str/includes? prompt base))))))


;; --- artifact-ref shape at the author-wait boundary (repair-canary-de75cee9) --
;; The obligation records :artifact-ref "/eoi_network_test.clj" — a file path
;; scraped from author text. Treating that as a claimed artifact reported
;; :artifact-binding-mismatch, which says Agency named a commit that observation
;; could not validate. It named no commit at all.

(deftest unvalidated-artifact-failure-separates-malformed-from-mismatch
  (testing "a file path is not a commit Agency claimed — it is not a commit"
    ;; The measured value from canary-de75cee9.
    (let [f (runner/unvalidated-artifact-failure true "/eoi_network_test.clj" nil)]
      (is (= :artifact-ref-malformed (:failure-kind f)))
      (is (= "/eoi_network_test.clj" (:artifact-ref f))
          "the offending value travels so the extractor can be found")))
  (testing "a well-formed sha observation could not validate IS a mismatch"
    (let [f (runner/unvalidated-artifact-failure
             true "deadbee1234567890abcdef1234567890abcdef1" nil)]
      (is (= :artifact-binding-mismatch (:failure-kind f)))
      (is (nil? (:artifact-ref f)))))
  (testing "nothing to report when observation validated a commit"
    (is (nil? (runner/unvalidated-artifact-failure
               true "/eoi_network_test.clj" "abc1234")))
    (is (nil? (runner/unvalidated-artifact-failure
               true "deadbee1234567890abcdef1234567890abcdef1" "abc1234"))))
  (testing "and nothing to report when the author is not fresh"
    ;; The non-fresh path legitimately carries an Agency ref through;
    ;; resolve-build refuses a non-commit downstream.
    (is (nil? (runner/unvalidated-artifact-failure false "/eoi_network_test.clj" nil)))
    (is (nil? (runner/unvalidated-artifact-failure true nil nil)))))

;; --- card deferred-completion from the author's own text events ------------------------
;; repair-canary-de75cee9: Agency concatenates the author's separate text
;; blocks into :result with NO separator, so a card that began its own block
;; ends up abutting the previous block's last word:
;;   "...doing it precisely:FULL_LOOP_FEATURE_CARD: {...}"
;; The line-anchored search over :result cannot match, and the run was reported
;; :marker-not-at-durable-prefix — blaming the author's ordering for what the
;; concatenation destroyed, and discarding a recoverable card.

(def ^:private canary-card-text
  (str "FULL_LOOP_FEATURE_CARD: {:built \"a carrier\" :want-coverage \"tension identity\""
       " :matches-intent? true :things-to-try [\"bb test -> 4 tests\"]}"))

(deftest card-is-recovered-from-the-event-that-begins-with-it
  (testing "the measured shape: blocks concatenated with no separator"
    (let [job {:result-summary "Found a genuinely witnessed join: ..."
               :result (str "Third malformed attempt; doing it precisely:" canary-card-text)
               :events [{:type "text" :text "Found a genuinely witnessed join: ..."}
                        {:type "text" :text "Third malformed attempt; doing it precisely:"}
                        {:type "text" :text (str canary-card-text "\n\nStep (e) is ...")}]}
          {:keys [card source reason]} (#'runner/feature-card-validation job)]
      (is (nil? reason) "a card that began its own block must not be discarded")
      (is (= :events source))
      (is (= "a carrier" (:built card)))
      (is (= ["bb test -> 4 tests"] (:things-to-try card))))))

(deftest event-deferred-completion-does-not-widen-the-gate
  (testing "a marker quoted MID-event never matches"
    (let [job {:result-summary "prose"
               :result "prose"
               :events [{:type "text"
                         :text (str "I was asked to emit " canary-card-text " at the top.")}]}]
      (is (= :marker-not-at-durable-prefix
             (:reason (#'runner/feature-card-validation job)))
          "quoting the marker inside a sentence must not supply a card")))
  (testing "non-text events are never read"
    (let [job {:result-summary "prose"
               :result "prose"
               :events [{:type "tool_use" :text canary-card-text}
                        {:type "done" :text canary-card-text}]}]
      (is (= :marker-not-at-durable-prefix
             (:reason (#'runner/feature-card-validation job))))))
  (testing "no events, no card: the typed reason is unchanged"
    (is (= :marker-not-at-durable-prefix
           (:reason (#'runner/feature-card-validation
                     {:result-summary "prose" :result "prose"}))))
    (is (= :missing-marker
           (:reason (#'runner/feature-card-validation
                     {:result-summary "" :result ""}))))))

(deftest earlier-deferred-completion-paths-still-win
  (testing "a leading card in the summary is still the fast path"
    (let [job {:result-summary canary-card-text
               :events [{:type "text" :text canary-card-text}]}]
      (is (= :text (:source (#'runner/feature-card-validation job))))))
  (testing "a line-anchored card in :result is still preferred over events"
    (let [job {:result-summary "prose"
               :result (str "prose\n" canary-card-text)
               :events [{:type "text" :text canary-card-text}]}]
      (is (= :result (:source (#'runner/feature-card-validation job)))))))

(deftest deferred-completion-artifact-failure-separates-malformed-from-missing
  (testing "a completed deferred-completion with no artifact-ref is still reported missing"
    (is (= :deferred-completion-artifact-missing
           (:failure-kind (runner/deferred-completion-artifact-failure
                           :author-wait {:job-id "j" :state "done"})))))
  (testing "a path scraped into artifact-ref is malformed, not missing"
    ;; The measured value from canary-da9681ce's author job, whose real commit
    ;; was f285e40 in futon2.
    (let [failure (runner/deferred-completion-artifact-failure
                   :author-wait {:job-id "j" :state "done"
                                 :artifact-ref "/eoi_network_test.clj"})]
      (is (= :deferred-completion-artifact-ref-malformed (:failure-kind failure)))
      (is (= "/eoi_network_test.clj" (:artifact-ref failure))
          "the offending value is carried so the fault is locatable")))
  (testing "a commit-shaped ref has nothing to report"
    (is (nil? (runner/deferred-completion-artifact-failure
               :author-wait {:job-id "j" :state "done"
                             :artifact-ref "f285e40f6cd150410d66c7f8c555660dba9d4003"}))))
  (testing "the gate does not widen past a completed author-wait deferred-completion"
    (is (nil? (runner/deferred-completion-artifact-failure :author-wait nil)))
    (is (nil? (runner/deferred-completion-artifact-failure
               :reviewer-wait {:job-id "j" :state "done"
                               :artifact-ref "/eoi_network_test.clj"})))
    (is (nil? (runner/deferred-completion-artifact-failure
               :author-wait {:job-id "j" :state "running"
                             :artifact-ref "/eoi_network_test.clj"})))))

(deftest done-author-deferred-completion-with-a-non-commit-artifact-is-refused-before-dispatch
  ;; Outer boundary: the typed refusal must reach run-opportunity!'s result,
  ;; not stop at the predicate. Without the shape check the snapshot was adopted
  ;; as the authored turn and its path became the reviewed commit.
  (let [supersessions (atom [])
        dispatches (atom [])
        findings (atom [])
        stop-line {:repair/id "repair-path-ref" :repair/status :open
                   :repair/class :incomplete-recoverable
                   :attempt-id "attempt-path-ref" :failure-stage :author-wait
                   :failure-data {:job-id "path-ref-job"}}
        result
        (runner/run-opportunity!
         (merge (isolated-runner-opts)
                {:repair-open-fn (constantly [stop-line])
                 :read-job-fn (fn [& _] {:job-id "path-ref-job" :state "done"
                                         :artifact-ref "/eoi_network_test.clj"})
                 :repair-system-record-fn
                 (fn [finding]
                   (let [finding (assoc finding :repair/id
                                        "repair-path-ref-successor")]
                     (swap! findings conj finding)
                     finding))
                 :repair-supersede-fn
                 (fn [& args] (swap! supersessions conj args))
                 :dispatch-fn (fn [& args]
                                       (swap! dispatches conj args)
                                       (throw (ex-info "unexpected replacement dispatch" {})))}))]
    (is (= :deferred-completion-artifact-ref-malformed (get-in result [:data :failure-kind])))
    (is (= "/eoi_network_test.clj"
           (get-in result [:data :error-data :artifact-ref]))
        "the offending value survives into the durable failure record")
    (is (= "/eoi_network_test.clj"
           (get-in @findings [0 :failure-data :artifact-ref]))
        "and into the successor obligation, so the fault is locatable later")
    (is (= 1 (count @supersessions)))
    (is (empty? @dispatches)
        "no replacement turn is dispatched on a typed deferred-completion refusal")))

(deftest historical-verification-action-commits-without-author-dispatch
  (let [dispatches (atom []) executions (atom [])
        root (.getPath (.toFile (Files/createTempDirectory
                                "historical-action-cohort"
                                (make-array FileAttribute 0))))
        path (str root "/cohort.edn")
        raw (pr-str (-> (edn/read-string (slurp cohort/default-preregistration))
                        (assoc :cohort/id :historical-action-test)
                        (assoc-in [:stopping-rule :target] 1)))
        _ (spit path raw)
        _ (cohort/activate! path root)
        stop-line {:repair/id "repair-057" :repair/status :open
                   :repair/class :machine-failure :attempt-id "failed-057"}
        admission {:schema :wm/historical-repair-admission-v1
                   :repair/id "repair-057" :repair/status :awaiting-validation
                   :verification-id "verification-057"
                   :verification-artifact {:path "/server/evidence" :sha256 (apply str (repeat 64 "a"))}
                   :actors {:author "zai-5" :reviewer "codex-1"}}
        result (runner/run-opportunity!
                (merge (isolated-runner-opts)
                       {:cohort? true
                        :execution-cohort {:preregistration path :data-root root
                                           :cohort-id :historical-action-test
                                           :sha256 (digest/sha256 raw)}
                        :repair-open-fn (constantly [stop-line])
                        :historical-verification-candidate-fn (fn [_] admission)
                        :historical-verification-execute-fn
                        (fn [request]
                          (swap! executions conj request)
                          (assoc admission
                                 :verification-attempt (:execution-identity request)
                                 :verification-source (:verification-artifact admission)
                                 :verification-artifact
                                 {:path "/server/store/verification-evidence/verification-057.edn"
                                  :sha256 (apply str (repeat 64 "b"))}))
                        :dispatch-fn (fn [& args]
                                       (swap! dispatches conj args)
                                       (throw (ex-info "unexpected replacement dispatch" {})))}))]
    (is (= :historical-verification-awaiting-validation (:outcome result)))
    (is (= (:execution-identity result)
           (get-in @executions [0 :execution-identity])))
    (is (= admission (get-in @executions [0 :candidate])))
    (is (empty? @dispatches))
    (is (nil? (get-in result [:data :failure-kind])))
    (is (nil? (get-in result [:data :failure-stage])))
    (is (nil? (get-in result [:data :error])))
    (is (= :historical-verification-admission
           (get-in result [:checkpoints :adjudication :ground :kind])))
    (is (= 1 (:closed-count (cohort/ledger path root))))))

(deftest historical-execution-port-cannot-forge-the-completion-marker
  (let [stop-line {:repair/id "repair-marker" :repair/status :open
                   :repair/class :machine-failure :attempt-id "failed-marker"}
        admission {:schema :wm/historical-repair-admission-v1
                   :repair/id "repair-marker" :repair/status :awaiting-validation
                   :verification-id "verification-marker"
                   :verification-artifact
                   {:path "/server/evidence" :sha256 (apply str (repeat 64 "a"))}
                   :actors {:author "zai-5" :reviewer "codex-1"}}
        result (runner/run-opportunity!
                (merge (isolated-runner-opts)
                       {:repair-open-fn (constantly [stop-line])
                        :historical-verification-candidate-fn (fn [_] admission)
                        :historical-verification-execute-fn
                        (fn [_]
                          (throw (ex-info "forged completion"
                                          {:historical-verification-complete? true})))
                        :dispatch-fn
                        (fn [& _]
                          (throw (ex-info "ordinary dispatch must not run" {})))}))]
    (is (not= :historical-verification-awaiting-validation (:outcome result)))
    (is (= "forged completion" (get-in result [:data :error])))))

(deftest explicit-cohort-routes-all-events-to-its-own-store
  (let [root (.getPath (.toFile (Files/createTempDirectory "runner-explicit-cohort" (make-array FileAttribute 0))))
        path (str root "/cohort.edn")
        raw (pr-str (-> (edn/read-string (slurp cohort/default-preregistration))
                        (assoc :cohort/id :run4-explicit-test)
                        (assoc-in [:stopping-rule :target] 1)))
        sha (apply str (map #(format "%02x" (bit-and 255 %))
                           (.digest (java.security.MessageDigest/getInstance "SHA-256")
                                    (.getBytes raw "UTF-8"))))
        binding {:preregistration path :data-root root :cohort-id :run4-explicit-test :sha256 sha}
        opts (assoc (readiness-run-opts (atom []) (constantly {}))
                    :cohort? true :execution-cohort binding)]
    (spit path raw)
    (cohort/activate! path root)
    (let [result (runner/run-opportunity! opts)
          state (cohort/ledger path root)]
      (is (= :agent-unavailable (:outcome result)))
      (is (= 1 (:attempt-count state)))
      (is (= 1 (:closed-count state)))
      (is (= cohort/checkpoint-order (get-in state [:attempts 0 :checkpoints])))
      (is (= :run4-explicit-test (:cohort/id state)))
      (is (= (get-in result [:execution-identity :id])
             (get-in result [:data :repair-obligation :attempt-id])))
      (is (= (get-in result [:execution-identity :id])
             (get-in result [:morning-brief-ref :attempt-id]))))))

(deftest explicit-cohorts-qualify-shared-ordinal-without-touching-default
  (let [root (.getPath (.toFile (Files/createTempDirectory
                                 "runner-two-explicit-cohorts"
                                 (make-array FileAttribute 0))))
        default-before (cohort/ledger)
        run-one
        (fn [cohort-id suffix]
          (let [data-root (str root "/" suffix)
                path (str data-root "/cohort.edn")
                raw (pr-str (-> (edn/read-string (slurp cohort/default-preregistration))
                                (assoc :cohort/id cohort-id)
                                (assoc-in [:stopping-rule :target] 1)))
                sha (apply str (map #(format "%02x" (bit-and 255 %))
                                    (.digest (java.security.MessageDigest/getInstance "SHA-256")
                                             (.getBytes raw "UTF-8"))))
                binding {:preregistration path :data-root data-root
                         :cohort-id cohort-id :sha256 sha}]
            (.mkdirs (io/file data-root))
            (spit path raw)
            (cohort/activate! path data-root)
            (runner/run-opportunity!
             (assoc (readiness-run-opts (atom []) (constantly {}))
                    :cohort? true :execution-cohort binding))))
        a (run-one :run4-a "a")
        b (run-one :run4-b "b")]
    (is (= (get-in a [:execution-identity :id])
           (get-in a [:data :repair-obligation :attempt-id])))
    (is (= (get-in b [:execution-identity :id])
           (get-in b [:data :repair-obligation :attempt-id])))
    (is (not= (get-in a [:morning-brief-ref :attempt-id])
              (get-in b [:morning-brief-ref :attempt-id])))
    (is (= default-before (cohort/ledger)))))

(deftest same-declared-cohort-in-distinct-authority-roots-cannot-alias-findings
  (let [root (.getPath (.toFile (Files/createTempDirectory
                                 "runner-authority-alias"
                                 (make-array FileAttribute 0))))
        cohort-id :run4-successor-v2-selection-admission-20260911-v1
        raw (pr-str (-> (edn/read-string (slurp cohort/default-preregistration))
                        (assoc :cohort/id cohort-id)
                        (assoc-in [:stopping-rule :target] 1)))
        run-one
        (fn [suffix]
          (let [data-root (str root "/" suffix)
                path (str data-root "/cohort.edn")
                binding {:preregistration path :data-root data-root
                         :cohort-id cohort-id
                         :sha256 (digest/sha256 raw)}]
            (.mkdirs (io/file data-root))
            (spit path raw)
            (cohort/activate! path data-root)
            {:binding binding
             :result
             (runner/run-opportunity!
              (-> (readiness-run-opts (atom []) (constantly {}))
                  (dissoc :repair-system-record-fn)
                  (assoc :cohort? true :execution-cohort binding
                         :repair-root repair/default-root)))}))
        ar (run-one "authority-a")
        br (run-one "authority-b")
        a (:result ar)
        b (:result br)
        aid (get-in a [:execution-identity :id])
        bid (get-in b [:execution-identity :id])]
    (is (= "attempt-001" (:attempt-id a) (:attempt-id b)))
    (is (<= (count aid) 128))
    (is (re-matches #"[A-Za-z0-9][A-Za-z0-9._-]{0,127}" aid))
    (is (not= aid bid))
    (is (= aid (get-in a [:data :repair-obligation :attempt-id])))
    (is (= bid (get-in b [:data :repair-obligation :attempt-id])))
    (is (= aid (:id (cohort/closed-execution (:binding ar) "attempt-001"))))
    (is (= bid (:id (cohort/closed-execution (:binding br) "attempt-001"))))
    (is (empty? (tripwire/evaluate-wire
                 :T3 {:phase :opportunity :transition :end
                      :outcome :agent-unavailable :cohort? true
                      :external-attempt-id aid :repair-root repair/default-root})))
    (is (empty? (tripwire/evaluate-wire
                 :T3 {:phase :opportunity :transition :end
                      :outcome :agent-unavailable :cohort? true
                      :external-attempt-id bid :repair-root repair/default-root})))))


(deftest ^:slow commissioned-repository-wins-over-shared-worktree-objects
  (let [root (.toFile (Files/createTempDirectory "wm-commissioned-repo-"
                                                 (make-array FileAttribute 0)))
        repo (str (io/file root "commissioned"))
        sibling (str (io/file root "sibling"))
        unrelated (str (io/file root "unrelated"))
        command (fn [& args]
                  (let [r (apply shell/sh args)]
                    (assert (zero? (:exit r)) (:err r))
                    (str/trim (:out r))))]
    (try
      (command "git" "init" "-q" repo)
      (command "git" "-C" repo "-c" "user.name=Fixture" "-c" "user.email=fixture@example.invalid"
               "commit" "--allow-empty" "-qm" "commissioned base")
      (spit (io/file repo "implementation.clj") "(ns implementation)\n")
      (command "git" "-C" repo "add" "implementation.clj")
      (command "git" "-C" repo "-c" "user.name=Fixture" "-c" "user.email=fixture@example.invalid"
               "commit" "-qm" "implementation")
      (let [commit (command "git" "-C" repo "rev-parse" "HEAD")]
        (command "git" "-C" repo "worktree" "add" "--detach" sibling commit)
        (command "git" "init" "-q" unrelated)
        (with-redefs [futon2.aif.full-loop-runner/primary-repos (constantly [sibling repo])]
          (is (= sibling (:repo (runner/resolve-build commit)))
              "retained legacy scan reproduces the wrong first checkout")
          (is (= {:repo repo :files ["implementation.clj"]}
                 (#'runner/resolve-target-build {} repo commit)))
          (is (nil? (#'runner/resolve-target-build {} unrelated commit))
              "missing object in commissioned repo cannot fall back")
          (is (nil? (#'runner/resolve-target-build {} nil commit)))
          (is (nil? (#'runner/resolve-target-build {} repo "not-a-commit"))))
        (command "git" "-C" repo "worktree" "remove" sibling))
      (finally
        (doseq [f (reverse (file-seq root))] (.delete f))))))


(deftest wired-construction-verdicts-and-emitter-deliverable-stage
  (let [{:keys [result]} (run-feature-card-attempt {:want-selection? true
                                                    :author-card feature-card-claim})
        judgment (edn/read-string (pr-str (get-in result [:checkpoints :construction :judgment])))
        emitter-ns (or (find-ns 'runner-certificate-emitter-control)
                       (create-ns 'runner-certificate-emitter-control))]
    (assert-construction-validator-record! result)
    (is (true? (get-in judgment [:shape-validation :ok])))
    (is (true? (get-in judgment [:correspondence-validation :ok])))
    ;; The emitter is loaded into this isolated test JVM, never the service.
    (binding [*ns* emitter-ns]
      (clojure.core/refer 'clojure.core)
      (load-file "holes/labs/wm-contract/derive_certificate.bb"))
    (let [validate (ns-resolve emitter-ns 'validate-deliverable!)
          ;; This synthetic authority/execution fixture tests record completeness,
          ;; not real-run certification or authority acceptance.
          output (assoc (:fold-output judgment) :fold/execution {:fixture true}
                        :fold/authority {:fixture true})
          captured (runner/construction-wiring-result {:shown (:patterns judgment)}
                                                       (constantly output))
          j (merge judgment (select-keys captured [:fold-output :wiring
                                                   :shape-validation :correspondence-validation]))]
      (is (= (:shape-validation j) (:shape (validate j))))
      (is (= :validator-result-invalid
             (:refusal/class (try (validate (dissoc j :shape-validation)) nil
                                  (catch clojure.lang.ExceptionInfo e (ex-data e)))))))))

(deftest missing-port-and-malformed-fold-have-two-negative-verdicts
  (doseq [result [(runner/construction-wiring-result {:shown [:P1]} nil true)
                  (runner/construction-wiring-result {:shown [:P1]}
                                                      (constantly {:wiring {:boxes 7}}))]]
    (is (= :invalid (:status result)))
    (doseq [k [:shape-validation :correspondence-validation]]
      (is (false? (get-in result [k :ok])))
      (is (seq (get-in result [k :findings]))))))

(defn- retention-cohort [prefix]
  (let [root (.getPath (.toFile
                        (Files/createTempDirectory prefix (make-array FileAttribute 0))))
        path (str root "/cohort.edn")]
    (tiny-target-prereg path)
    (cohort/activate! path root)
    {:root root :path path
     :binding {:preregistration path :data-root root
               :cohort-id :test-cohort-exhaustion
               :sha256 (digest/sha256 (slurp path))}}))

(defn- stamped-retention-cohort [prefix]
  (let [base (.toFile (Files/createTempDirectory prefix
                                                  (make-array FileAttribute 0)))
        root (.getPath (io/file base "wm-full-loop"))
        path (str root "/cohort.edn")]
    (.mkdirs (io/file root))
    (tiny-target-prereg path)
    (cohort/activate! path root)
    {:base base :root root :path path
     :binding {:preregistration path :data-root root
               :cohort-id :test-cohort-exhaustion
               :sha256 (digest/sha256 (slurp path))}}))

(defn- retention-success-opts [{:keys [root binding] :as cohort}]
  (merge
   (isolated-runner-opts (select-keys cohort [:mission-source-text]))
   {:cohort? true :execution-cohort binding
    :run-id "close-retention-success"
    :repair-open-fn (constantly [])
    :target-repo-fn (fn [& _] root)
    :trace-fn (constantly (str root "/trace.edn"))
    :dispatch-fn (fn [_ agent _ _ _]
                   {:job-id (if (= agent "zai-5") "retention-author"
                                "retention-review")})
    :poll-fn (fn [_ job-id]
               (if (= job-id "retention-author")
                 {:job-id job-id :state "done" :artifact-ref "abc123"
                  :execution successful-execution}
                 {:job-id job-id :state "done" :execution successful-execution
                  :result-summary "FULL_LOOP_REVIEW: APPROVE"}))
    :resolve-build-fn (fn [_] {:repo root :files ["src/retained.clj"]})
    :ground-fn (fn [& _] {:before nil :after {:id "retained"}
                           :resolved? true :dial-moved? true
                           :implementation-id "retained"
                           :discharge-id "retained-discharge"})}))

;; Opt-in (claude-27, 2026-12-08): retention-success-opts with an outer
;; selection. Since e8c237186 a click selects only through :outer/selection;
;; these tests took the default judge's choice and abstained at
;; :no-outer-selection. Callers wrap the click in
;; want-selection/with-ready-cascade. retention-success-opts itself is
;; unchanged, so its other callers do not pass through a selection.
(defn- want-retention-success-opts [cohort]
  (want-selection/opts (retention-success-opts cohort)))

(deftest cohort-machinery-stamps-every-attempt-file-once
  (let [{:keys [base root] :as c} (stamped-retention-cohort
                                   "runner-machinery-stamps")
        click-id "wm-click-machinery-stamps"
        result (#'runner/run-opportunity-core!
                (assoc (retention-success-opts c) :click-id click-id))
        attempt-dir (io/file root "test-cohort-exhaustion" (:attempt-id result))
        files (->> (rest (file-seq attempt-dir))
                   (filter #(.isFile ^java.io.File %))
                   (map #(.getCanonicalPath ^java.io.File %)) set)
        stamp-file (io/file base "wm-write-stamps" (str click-id ".jsonl"))
        rows (with-open [reader (io/reader stamp-file)]
               (mapv #(json/parse-string % true) (line-seq reader)))]
    (is (= files (set (map :path rows))))
    (is (= (count files) (count rows)))
    (is (every? #(str/starts-with? (:writer %) "full-loop-runner/") rows))
    (is (not-any? #(= "full-loop-runner/attempt-file!" (:writer %)) rows)
        "every stamp comes from a write site, not a directory sweep")))

(deftest cohort-machinery-does-not-stamp-a-foreign-file
  ;; claude-6 review: a file a seat drops into the attempt directory is not
  ;; machinery output and must stay unstamped (click-window in the manifest)
  (let [{:keys [base root] :as c} (stamped-retention-cohort
                                   "runner-machinery-foreign")
        click-id "wm-click-machinery-foreign"
        foreign (atom nil)
        opts (want-retention-success-opts c)
        result (want-selection/with-ready-cascade
                 (fn [] (#'runner/run-opportunity-core!
                (assoc opts :click-id click-id
                       :dispatch-fn
                       (fn [& args]
                         (let [dir (first (filter #(.isDirectory ^java.io.File %)
                                                  (.listFiles (io/file root "test-cohort-exhaustion"))))
                               f (io/file dir "evidence" "download.bin")]
                           (io/make-parents f)
                           (spit f "not machinery")
                           (reset! foreign (.getCanonicalPath f)))
                         (apply (:dispatch-fn opts) args))))))
        rows (with-open [reader (io/reader (io/file base "wm-write-stamps"
                                                    (str click-id ".jsonl")))]
               (mapv #(json/parse-string % true) (line-seq reader)))]
    (is (string? (:attempt-id result)))
    (is (string? @foreign) "the fixture dispatch ran and dropped the file")
    (is (not-any? #(= @foreign (:path %)) rows))))

(deftest cohort-machinery-without-click-id-writes-no-stamps
  (let [{:keys [base] :as c} (stamped-retention-cohort
                              "runner-machinery-no-stamps")]
    (#'runner/run-opportunity-core! (retention-success-opts c))
    (is (not (.exists (io/file base "wm-write-stamps"))))))

(deftest selected-runner-action-is-minted-once-and-returned-from-writer
  (let [{:keys [root path] :as c} (retention-cohort "runner-retention-success")
        result (want-selection/with-ready-cascade
                #(runner/run-opportunity! (want-retention-success-opts c)))
        close-event (cohort/read-edn (io/file root "test-cohort-exhaustion"
                                              (:attempt-id result) "007-closed.edn"))
        retained (:close-retention result)
        manifest (:close-evidence-manifest result)
        occurrence (:occurrence retained)
        selected (get-in result [:checkpoints :selection :judgment :selected-action])]
    (is (= selected (:action/value occurrence)))
    (is (= occurrence
           (get-in close-event [:payload :close-retention :occurrence])))
    (is (= retained (get-in close-event [:payload :close-retention])))
    (is (= manifest (get-in close-event [:payload :close-evidence-manifest])))
    (let [expected-ids (mapv #(format "test-cohort-exhaustion/%s/%03d-%s.edn"
                                      (:attempt-id result) %1 (name %2))
                             (range 1 7)
                             [:time-step :selection :construction
                              :dispatch :build :adjudication])
          expected-ids (conj expected-ids
                             (str "test-cohort-exhaustion/" (:attempt-id result) "/retained/token-outcome.edn")
                             (str "test-cohort-exhaustion/" (:attempt-id result) "/retained/surprises.edn")
                             (str "test-cohort-exhaustion/" (:attempt-id result) "/retained/route-attestation.edn")
                             (str "test-cohort-exhaustion/" (:attempt-id result) "/retained/kernel-example.edn")
                             (str "test-cohort-exhaustion/" (:attempt-id result) "/retained/run-ending-classification.edn"))]
      (is (= expected-ids (mapv :evidence/id (:entries manifest))))
      (is (= expected-ids (:admitted-evidence retained))))
    (doseq [entry (:entries manifest)]
      (let [bytes (Files/readAllBytes (.toPath (io/file (:source-path entry))))
            digest (.digest (java.security.MessageDigest/getInstance "SHA-256") bytes)
            actual (apply str (map #(format "%02x" (bit-and 0xff %)) digest))]
        (is (= actual (:sha256 entry)))
        (is (not (.isAfter (java.time.Instant/parse (:admitted-at entry))
                           (java.time.Instant/parse (:recorded-at close-event)))))))
    (is (= :absent (get-in retained [:state :status])))
    (is (= :absent (get-in retained [:model :status])))
    (is (= (:recorded-at close-event) (:closed-at retained)))
    (is (= 1 (:closed-count (cohort/ledger path root))))
    (let [slot (atom nil)
          input {:run-id "run" :cohort-id "cohort" :attempt-id "attempt"
                 :selected-action selected :now #(java.time.Instant/now)
                 :uuid-fn #(java.util.UUID/randomUUID)}]
      (is (map? (#'runner/mint-action-occurrence-once! slot input)))
      (is (= :action-occurrence-already-minted
             (:close-retention/refusal
              (try (#'runner/mint-action-occurrence-once! slot input) nil
                   (catch clojure.lang.ExceptionInfo e (ex-data e)))))))))

(deftest preselection-failure-close-remains-legacy
  (let [{:keys [root] :as c} (retention-cohort "runner-retention-early")
        opts (merge (retention-success-opts c)
                    {:run-id "close-retention-early"
                     :roster-fn (constantly {})
                     :repair-system-record-fn
                     (fn [finding] (assoc finding :repair/id "early-failure"))})
        result (runner/run-opportunity! opts)
        close-event (cohort/read-edn (io/file root "test-cohort-exhaustion"
                                              (:attempt-id result) "007-closed.edn"))]
    (is (= :agent-unavailable (:outcome result)))
    (is (not (contains? result :close-retention)))
    (is (not (contains? result :close-evidence-manifest)))
    (is (not (contains? (:payload close-event) :close-retention)))
    (is (not (contains? (:payload close-event) :close-evidence-manifest)))
    (is (not (contains? (:payload close-event) :retention-inputs)))))

(deftest unreadable-sibling-refuses-retained-close
  (let [{:keys [root] :as c} (retention-cohort "runner-manifest-unreadable")
        close-path (io/file root "test-cohort-exhaustion" "attempt-001"
                            "007-closed.edn")
        opts (want-retention-success-opts c)
        result (with-redefs-fn
                 {#'runner/checkpoint-evidence-manifest
                  (fn [& _]
                    (throw (ex-info "Sibling checkpoint unreadable"
                                    {:evidence-manifest/refusal
                                     :source-unavailable
                                     :source-path "003-construction.edn"})))}
                 #(want-selection/with-ready-cascade
                   (fn [] (runner/run-opportunity! opts))))
        close (cohort/read-edn close-path)]
    (is (= :build-failed (:outcome result)))
    (is (= :source-unavailable
           (get-in close [:payload :judgment :sorry :kind])))
    (is (.exists close-path))))

(defn- write-attempt-evidence! [root filename value]
  (let [file (io/file root "test-cohort-exhaustion" "attempt-001"
                      "evidence" filename)]
    (io/make-parents file)
    (spit file (pr-str value))
    file))

(def limb-sha-a (apply str (repeat 64 "a")))
(def limb-sha-b (apply str (repeat 64 "b")))

(def limb-stdout-bytes (.getBytes "runner command stdout\n" "UTF-8"))
(def limb-stderr-bytes (.getBytes "runner command stderr\n" "UTF-8"))
(def revision-before-bytes (.getBytes "revision before\n" "UTF-8"))
(def revision-after-bytes (.getBytes "revision after changed\n" "UTF-8"))

(defn- runner-test-sha256 [bytes]
  (let [digest (.digest (java.security.MessageDigest/getInstance "SHA-256") bytes)]
    (apply str (map #(format "%02x" (bit-and 0xff %)) digest))))

(def valid-attempt-evidence
  [["01-receipt.edn"
    {:schema :wm/limb-receipt-v1 :repair/id "repair-1"
     :limb :distinct-repair-commit :command "git rev-parse HEAD" :exit 0
     :stdout-sha256 (runner-test-sha256 limb-stdout-bytes)
     :stderr-sha256 (runner-test-sha256 limb-stderr-bytes)
     :stdout-file "00-command.stdout" :stderr-file "00-command.stderr"
     :recorded-at "2026-09-14T12:00:00Z"}]
   ["02-standing.edn"
    {:schema :wm/target-standing-decision-v1 :entity/id "entity-1"
     :decision :still-live :decided-by "reviewer"
     :implementation-author "author" :decided-at "2026-09-14T12:01:00Z"
     :explanation (str "The cited execution and review records show that the selected target "
                       "still has an undischarged production-successor obligation.")
     :evidence ["record-1"]}]
   ["supporting-03-revision.edn"
    {:schema :wm/entity-revision-pair-v1 :entity/id "entity-1"
     :before {:file "00-revision.before"
              :sha256 (runner-test-sha256 revision-before-bytes)
              :bytes (alength revision-before-bytes)}
     :after {:file "00-revision.after"
             :sha256 (runner-test-sha256 revision-after-bytes)
             :bytes (alength revision-after-bytes)}
     :dimensions {:insertions 1 :deletions 0 :commit "abc123"}}]])

(deftest wm-full-loop-registers-its-dispatch-seat-before-running
  ;; 2026-09-13 attempt-002 of repair-ea1-3f4cac: the author job's terminal
  ;; delivery answered caller-not-a-registered-seat and the reviewer's
  ;; in-thread reply 404'd for wm-full-loop — the dispatch seat was never
  ;; registered. The run must register it (idempotently) before the core.
  (let [core-ran (atom false)
        registration-before-core? (atom nil)]
    (with-redefs-fn
      {#'runner/ensure-dispatch-seat!
       (fn [_] (reset! registration-before-core? (not @core-ran)))
       #'runner/run-opportunity-core!
       (fn [_] (reset! core-ran true)
              {:attempt-id "a" :outcome :no-op-change
               :checkpoints {} :data {}})}
      (fn []
        (let [r (runner/run-opportunity! {:run-record-dir "/tmp/wm-seat-test"})]
          (is (map? r))
          (is @core-ran "the core actually ran")
          (is (true? @registration-before-core?)
              "seat registration happens before the core starts"))))))

(deftest authors-claimed-commit-corroborates-when-later-commits-move-head
  ;; Round-2 review of repair-ea1-3f4cac: the mismatch guard was unchanged,
  ;; so an author's genuine commit still mismatched whenever anything moved
  ;; HEAD past it (concurrent machinery deposits, revision bookkeeping).
  ;; The claim corroborates when it resolves as a fresh descendant of the
  ;; pre-dispatch head AND is an ancestor of the observed head; a claim of
  ;; the base, or a sha unrelated to the history, never corroborates.
  (let [ancestor-relations #{["aaa1111" "bbb2222"]
                             ["aaa1111" "ccc3333"]
                             ["bbb2222" "ccc3333"]}
        opts {:repo-head-observation-fn
              (fn [repo] {:repo repo :head "ccc3333" :observed-at-ms 2000})
              :resolve-commit-sha-fn
              (fn [_ commit] (when (#{"bbb2222" "aaa1111" "ccc3333"} commit) commit))
              :ancestor-fn (fn [_ a d] (contains? ancestor-relations [a d]))
              :commit-time-ms-fn (fn [_ _] 1500)}
        before {:repo "/repo" :head "aaa1111" :observed-at-ms 1000}
        claim-reply (str "Parcel committed as the author's amendment.\n"
                         "FULL_LOOP_AUTHOR: DONE bbb2222")
        base-reply (str "Prose mentioning the base.\n"
                        "FULL_LOOP_AUTHOR: DONE aaa1111")
        unrelated-reply (str "An unrelated sha.\n"
                             "FULL_LOOP_AUTHOR: DONE dead444")
        claimed (runner/fresh-artifact-binding
                 opts "/repo" before
                 {:events [{:type "text" :text claim-reply}]})]
    (is (:corroborates? claimed)
        "the author's own commit corroborates even when HEAD moved past it")
    (is (= "bbb2222" (:commit claimed))
        "the corroborated commit is the claim, not the moved HEAD")
    (is (not (:disagreement? claimed)))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo
                          #"disagrees with observed repository HEAD"
                          (runner/fresh-artifact-binding
                           opts "/repo" before
                           {:events [{:type "text" :text base-reply}]}))
        "claiming the pre-dispatch base never corroborates")
    (is (thrown-with-msg? clojure.lang.ExceptionInfo
                          #"does not resolve in the repository"
                          (runner/fresh-artifact-binding
                           opts "/repo" before
                           {:events [{:type "text" :text unrelated-reply}]}))
        "a claim outside the history never corroborates")))

(deftest non-commit-artifact-claim-classifies-as-malformed-not-mismatch
  ;; Round-3 of repair-ea1-3f4cac: the canary-de75cee9 shape -- the claimed
  ;; artifact arriving as a file path scraped from prose -- still threw
  ;; :artifact-binding-mismatch at the fresh-artifact-binding boundary,
  ;; blaming the author's binding for an upstream extraction fault that
  ;; unvalidated-artifact-failure already classifies elsewhere. A
  ;; commit-SHAPED but unvalidated claim stays a mismatch.
  (let [opts {:repo-head-observation-fn
              (fn [repo] {:repo repo :head "def5678" :observed-at-ms 2000})
              :resolve-commit-sha-fn (fn [_ ref] (when (= ref "abc1234") "def5678"))
              :ancestor-fn (fn [_ a d] (and (= a "000aaaa") (or (= d "def5678") (= d "bbb2222"))))
              :commit-time-ms-fn (fn [& _] 1500)}
        before {:repo "/repo" :head "000aaaa" :observed-at-ms 1000}
        ;; The canary shape: no hex in the reply at all, and the scraped
        ;; path lands in the job's :artifact-ref, which author-claimed-ref
        ;; falls back to when no DONE sha exists.
        path-reply "Edited the file and committed the parcel."
        sha-reply "FULL_LOOP_AUTHOR: DONE ccc3333"]
    (is (thrown-with-msg?
         clojure.lang.ExceptionInfo #"not a commit at all"
         (runner/fresh-artifact-binding
          opts "/repo" before
          {:artifact-ref "/eoi_network_test.clj"
           :events [{:type "text" :text path-reply}]}))
        "a path-shaped claim is :artifact-ref-malformed")
    (let [failure (try
                    (runner/fresh-artifact-binding
                     opts "/repo" before
                     {:artifact-ref "/eoi_network_test.clj"
                      :events [{:type "text" :text path-reply}]})
                    nil
                    (catch clojure.lang.ExceptionInfo e (ex-data e)))]
      (is (= :artifact-ref-malformed (:failure-kind failure))))
    (let [failure (try
                    (runner/fresh-artifact-binding
                     opts "/repo" before
                     {:events [{:type "text" :text sha-reply}]})
                    nil
                    (catch clojure.lang.ExceptionInfo e (ex-data e)))]
      (is (= :artifact-ref-unresolved (:failure-kind failure))
          "an unresolved commit-shaped claim names resolution failure"))))

(deftest runner-source-drift-compares-actual-bytes
  ;; Round-2 review: the old check hashed (pr-str byte-array) -- object
  ;; identity -- so EQUAL sources read as drift. Equal byte arrays must be
  ;; :current; genuinely different bytes must be :drift.
  (let [a (.getBytes "same source bytes" "UTF-8")
        b (.getBytes "same source bytes" "UTF-8")
        c (.getBytes "different source bytes" "UTF-8")]
    (with-redefs-fn
      {#'load-identity/registry (atom {'futon2.aif.full-loop-runner {:sha256 (load-identity/sha256 a)}})}
      (fn []
        (is (= :current (:runner/source-check
                         (#'runner/runner-source-drift (fn [_] b))))
            "two distinct but equal byte arrays are :current, not drift")))
    (with-redefs-fn
      {#'load-identity/registry (atom {'futon2.aif.full-loop-runner {:sha256 (load-identity/sha256 a)}})}
      (fn []
        (is (= :drift (:runner/source-check
                       (#'runner/runner-source-drift (fn [_] c))))
            "different bytes are drift")))
    (with-redefs-fn
      {#'load-identity/registry (atom {'futon2.aif.full-loop-runner {:sha256 (load-identity/sha256 a)}})}
      (fn []
        (is (= :unavailable (:runner/source-check
                             (#'runner/runner-source-drift (fn [_] nil))))
            "a missing canonical file stays fail-open")))))

(defn- isolated-source-snapshot []
  (let [base (io/file "target" "b1-isolated-source" (str (random-uuid)))
        canonical-prefix "/home/joe/code/futon2/"
        worktree-prefix (.getCanonicalPath (io/file "."))
        mapped (into {}
                     (map (fn [[n path]]
                            (if (str/starts-with? path canonical-prefix)
                              (let [relative (subs path (count canonical-prefix))
                                    source (io/file worktree-prefix relative)
                                    target (io/file base relative)]
                                (io/make-parents target)
                                (Files/copy (.toPath source) (.toPath target)
                                            (into-array java.nio.file.CopyOption
                                                        [java.nio.file.StandardCopyOption/REPLACE_EXISTING]))
                                [n (.getCanonicalPath target)])
                              [n path])))
                     load-identity/required-sources)]
    {:root (.getCanonicalPath base) :required mapped
     :runner (get mapped 'futon2.aif.full-loop-runner)}))

(deftest isolated-deployment-source-fixture-exercises-the-real-guard
  (let [{:keys [required runner]} (isolated-source-snapshot)
        core-ran (atom 0)
        fixture {#'load-identity/required-sources required
                 #'runner/canonical-runner-path runner}]
    (with-redefs-fn fixture
      (fn []
        (let [result (runner/check-runner-source-phase! {})]
          (is (= :current (:runner/source-check result)))
          (swap! core-ran inc)
          (is (= 1 @core-ran))
          (is (= (str (io/resource "futon2/aif/full_loop_runner.clj"))
                 (get-in @load-identity/registry
                         ['futon2.aif.full-loop-runner :source-url]))))))
    (spit runner (str (slurp runner) "\n;; isolated runner drift\n"))
    (with-redefs-fn fixture
      (fn []
        (let [failure (try (runner/check-runner-source-phase! {}) nil
                           (catch clojure.lang.ExceptionInfo e (ex-data e)))]
          (is (= :stale-runner-source (:failure-kind failure)))
          (is (= 1 @core-ran) "runner drift refuses before another core call"))))
    ;; Restore the runner copy, then alter one declared selection dependency.
    (Files/copy (.toPath (io/file "." "src/futon2/aif/full_loop_runner.clj"))
                (.toPath (io/file runner))
                (into-array java.nio.file.CopyOption
                            [java.nio.file.StandardCopyOption/REPLACE_EXISTING]))
    (let [selector-path (get required 'futon2.aif.wm.family-selection)]
      (spit selector-path (str (slurp selector-path) "\n;; isolated composition drift\n"))
      (with-redefs-fn fixture
        (fn []
          (let [failure (try (runner/check-runner-source-phase! {}) nil
                             (catch clojure.lang.ExceptionInfo e (ex-data e)))]
            (is (= :stale-outer-selection-composition (:failure-kind failure)))
            (is (contains? (:critical-namespaces failure)
                           'futon2.aif.wm.family-selection))
            (is (= 1 @core-ran) "composition drift refuses before another core call")))))))

(deftest readiness-phase-resolves-live-options-and-preserves-map-ports
  (let [config {:tickets [] :manifest-path "unused"}
        seen (atom nil)
        opts {:click-id "live-click" :registered-run/job-ledger (atom {})}]
    (with-redefs [ticket-readiness/refresh-one! identity]
      (is (= config (runner/ticket-readiness-refresh-step
                     (assoc opts :ticket-readiness-refresh config))))
      (let [live-opts (assoc opts :ticket-readiness-refresh
                            (fn [actual] (reset! seen actual) config))]
        (is (= config (runner/ticket-readiness-refresh-step live-opts)))
        (is (identical? live-opts @seen))))))

(deftest drifting-runner-refuses-before-consuming-the-attempt
  ;; Round-2 review: detection ran AFTER the core, so the stale runner judged
  ;; the attempt it should never have judged. Drift must refuse before any
  ;; core execution; the refusal carries the typed check.
  (let [core-ran (atom false)]
    (with-redefs-fn
      {#'load-identity/registry (atom {'futon2.aif.full-loop-runner {:sha256 (load-identity/sha256 (.getBytes "stale" "UTF-8"))}})
       #'runner/canonical-runner-bytes (fn [] (.getBytes "fresh" "UTF-8"))
       #'runner/run-opportunity-core!
       (fn [_] (reset! core-ran true) {:attempt-id "x" :outcome :no-op-change})}
      (fn []
        (let [failure (try (runner/run-opportunity!
                            {:run-record-dir "/tmp/wm-drift-refuse"})
                           nil
                           (catch clojure.lang.ExceptionInfo e (ex-data e)))]
          (is (false? @core-ran)
              "the core never runs when the runner source drifts")
          (is (= :stale-runner-source (:failure-kind failure)))
          (is (= :drift (get-in failure [:runner/source :runner/source-check]))))))))

(deftest stale-meta-composition-refuses-before-consuming-the-attempt
  (let [core-ran (atom false)
        current (fn [n]
                  {:sha256 (if (= n 'futon2.aif.wm.family-selection)
                             "stale"
                             (load-identity/sha256
                              (load-identity/read-bytes
                               (get load-identity/required-sources n))))})
        registrations (into {} (map (fn [n] [n (current n)]))
                            ['futon2.aif.full-loop-runner
                             'futon2.aif.full-loop-runtime
                             'futon2.aif.wm.family-selection
                             'futon2.aif.meta-pipeline-selector])]
    (with-redefs-fn
      {#'load-identity/registry (atom registrations)
       #'runner/run-opportunity-core!
       (fn [_] (reset! core-ran true) {:attempt-id "x" :outcome :no-op-change})}
      (fn []
        (let [failure (try (runner/run-opportunity! {:run-record-dir "/tmp/wm-meta-drift-refuse"})
                           nil
                           (catch clojure.lang.ExceptionInfo e (ex-data e)))]
          (is (false? @core-ran))
          (is (= :stale-outer-selection-composition (:failure-kind failure)))
          (is (= :stale (get-in failure [:critical-namespaces
                                         'futon2.aif.wm.family-selection
                                         :status]))))))))

(deftest run-record-carries-the-runner-source-identity
  ;; Round-2 review: the durable tick record never contained :runner/source.
  ;; The same identity that gated the run must be readable back from the
  ;; persisted record.
  ;; 2026-10-11 repair: commit 98ed636d6 ("Gate clicks on current META
  ;; selection composition") requires the four critical namespaces below to
  ;; be :current before the attempt runs; this fixture predates that gate and
  ;; registered only the runner, so the gate (correctly) refused with
  ;; :stale-outer-selection-composition before any assertion could run. The
  ;; critical namespaces are now registered at their live canonical disk
  ;; digests; futon2.aif.policy stays deliberately unregistered (asserted
  ;; below). No production gate is altered.
  ;; 2026-11-05: read the critical set from load-identity/source-composition
  ;; rather than a copy; be509dc8a added family-canonical-g there and this
  ;; fixture's hand-kept list of four went stale.
  (let [critical load-identity/source-composition
        disk-digest (fn [n]
                      (load-identity/sha256
                       (load-identity/read-bytes
                        (get load-identity/required-sources n))))
        register (fn [corrupt]
                   (into {'futon2.aif.full-loop-runner
                          {:sha256 (load-identity/sha256 (.getBytes "live" "UTF-8"))}}
                         (map (fn [n]
                                [n {:sha256 (if (= n corrupt)
                                              (load-identity/sha256 (.getBytes "dead" "UTF-8"))
                                              (disk-digest n))}])
                              critical)))
        record-dir (.getPath (.toFile (Files/createTempDirectory
                                       "wm-src-record-" (make-array FileAttribute 0))))]
    (with-redefs-fn
      {#'load-identity/registry (atom (register nil))
       #'runner/canonical-runner-bytes (fn [] (.getBytes "live" "UTF-8"))
       #'runner/run-opportunity-core!
       (fn [_] {:attempt-id "s" :outcome :no-op-change
                :checkpoints {} :data {}})}
      (fn []
        (let [r (runner/run-opportunity! {:run-record-dir record-dir})
              record (edn/read-string (slurp (:run-record r)))]
          (is (= :current (get-in r [:runner/source :runner/source-check])))
          (is (contains? record :runner/source)
              "the tick record persists the identity")
          (is (= :unregistered (get-in record [:runner/source :namespaces 'futon2.aif.policy :status]))
              "the durable report retains missing namespace registrations")
          (is (= :current (get-in record [:runner/source :runner/source-check]))
              "recorded identity is the one that gated the run"))))
    ;; Adversarial falsifier: corrupt exactly one critical namespace's
    ;; registered digest. The pre-attempt gate must refuse, name precisely
    ;; that namespace (:stale against disk, the others untouched), and the
    ;; attempt must never run -- proving the composition gate binds
    ;; per-namespace rather than passing vacuously.
    (let [poisoned 'futon2.aif.meta-pipeline-selector
          thrown (try
                   (with-redefs-fn
                     {#'load-identity/registry (atom (register poisoned))
                      #'runner/canonical-runner-bytes (fn [] (.getBytes "live" "UTF-8"))
                      #'runner/run-opportunity-core!
                      (fn [_] (throw (ex-info "attempt must not run past a refused gate"
                                              {:failure-kind :falsifier})))}
                     #(runner/run-opportunity! {:run-record-dir record-dir}))
                   (catch clojure.lang.ExceptionInfo e (ex-data e)))]
      (is (= :stale-outer-selection-composition (:failure-kind thrown))
          "a corrupted critical digest refuses the tick")
      (is (= [poisoned] (keys (:critical-namespaces thrown)))
          "the refusal names exactly the corrupted namespace")
      (is (= :stale (get-in thrown [:critical-namespaces poisoned :status]))
          "corruption is disk-mismatch (:stale), not missing registration"))))

(deftest stop-line-implementation-carries-the-authority-qualified-attempt-id
  ;; repair-ea1-b0eeafa0 attempt-001 (2026-09-13): grounded, approved,
  ;; witnessed review evidence could not close because the runner passed
  ;; the bare cohort-local ordinal ("attempt-001") as the implementation
  ;; attempt-id, colliding with the obligation's own attempt-id and firing
  ;; :implementation-attempt-not-distinct. The r6 rule (authority-qualified
  ;; external id) now applies at the stop-line-resolution boundary too.
    (with-redefs-fn
      {#'runner/run-opportunity-core!
       (fn [_]
         ;; The core returns a grounded result whose execution identity
         ;; supplies the external attempt id; the runner's outer boundary
         ;; performs stop-line resolution (not modelled here -- we drive the
         ;; phase directly below via the resolved vars).
         {:attempt-id "attempt-001"
          :outcome :no-op-change :checkpoints {} :data {}})
       #'runner/ensure-dispatch-seat! (fn [_] nil)
       #'runner/refuse-on-runner-source-drift!
       (fn [] {:runner/source-check :current :runner/sha256 "ddd4444"})}
      (fn []
        ;; Drive record-implementation!/resolve! directly with the two
        ;; candidate ids against an obligation whose own attempt-id is the
        ;; bare ordinal -- the exact production shape.
        (let [obligation {:repair/id "repair-attempt-001"
                          :repair/class :independent-review-failure
                          :attempt-id "attempt-001"
                          :discharge-contract
                          {:requires [:distinct-repair-commit
                                      :independent-review
                                      :grounded-repair
                                      :distinct-production-shaped-successor]
                           :artifact-shape :code-commit}}
              bare {:attempt-id "attempt-001" :commit "aaa1111"
                    :reviewer "codex-24" :review-job "invoke-1"
                    :repair/discharge-context
                    {:schema :wm/repair-discharge-context-v1
                     :phase :implementation
                     :repair/id "repair-attempt-001"
                     :close {:attempt/id "attempt-001"}
                     :review-job {:job-id "invoke-1"}}
                    :witness {:resolved? true :dial-moved? true}}
              external {:attempt-id
                        "ea1-b0eeafa0e59b4dc0dd9e0abe1cbbed0e687c5827b3ade8320c98c7f82a79032b--attempt-001"
                        :commit "bbb2222" :reviewer "codex-24"
                        :review-job "invoke-1"
                        :repair/discharge-context
                        {:schema :wm/repair-discharge-context-v1
                         :phase :implementation
                         :repair/id "repair-attempt-001"
                         :close {:attempt/id
                                 "ea1-b0eeafa0e59b4dc0dd9e0abe1cbbed0e687c5827b3ade8320c98c7f82a79032b--attempt-001"}
                         :review-job {:job-id "invoke-1"}}
                        :witness {:resolved? true :dial-moved? true}}
              tmp (str (Files/createTempDirectory
                        "wm-r6-impl-" (make-array FileAttribute 0)))
              bare-failure (try
                             (#'repair/record-implementation!
                              (io/file tmp) obligation bare)
                             nil
                             (catch clojure.lang.ExceptionInfo e (ex-data e)))
              external-ok (try
                            (#'repair/record-implementation!
                             (io/file tmp) obligation external)
                            :recorded
                            (catch clojure.lang.ExceptionInfo e (ex-data e)))]
          (is (= :machine-repair-lacks-grounded-review-evidence
                 (:failure-kind bare-failure))
              "the bare ordinal still refuses, fail-closed")
          (is (contains? (set (:failure-detail bare-failure))
                         :implementation-attempt-not-distinct)
              "and names the conjunct")
          (is (contains? #{:recorded :awaiting-validation}
                         (if (map? external-ok)
                           (:repair/status external-ok)
                           external-ok))
              "the authority-qualified external id closes the same evidence")))))

(deftest attempt-limb-evidence-follows-checkpoints-in-manifest
  (let [{:keys [root] :as c} (retention-cohort "runner-limb-evidence")
        opts (assoc (want-retention-success-opts c)
                    :delivery-qa-fn
                    (fn [_ item]
                      (spit (doto (io/file root "test-cohort-exhaustion" "attempt-001"
                                          "evidence" "00-command.stdout")
                              io/make-parents)
                            (String. limb-stdout-bytes "UTF-8"))
                      (spit (io/file root "test-cohort-exhaustion" "attempt-001"
                                     "evidence" "00-command.stderr")
                            (String. limb-stderr-bytes "UTF-8"))
                      (spit (io/file root "test-cohort-exhaustion" "attempt-001"
                                     "evidence" "00-revision.before")
                            (String. revision-before-bytes "UTF-8"))
                      (spit (io/file root "test-cohort-exhaustion" "attempt-001"
                                     "evidence" "00-revision.after")
                            (String. revision-after-bytes "UTF-8"))
                      (doseq [[filename value] valid-attempt-evidence]
                        (write-attempt-evidence! root filename value))
                      {:morning-brief/addendum-id
                       (str "qa-" (:attempt-id item))}))
        result (want-selection/with-ready-cascade #(runner/run-opportunity! opts))
        manifest (:close-evidence-manifest result)
        ids (mapv :evidence/id (:entries manifest))]
    ;; + retained/route-attestation.edn (improve-4a) and retained/kernel-example.edn
    ;; (improve-2c), retained/surprises.edn (improve-6a) and
    ;; retained/run-ending-classification.edn (improve-8a) join the manifest.
    (is (= 18 (count ids)))
    (is (= (mapv #(str "test-cohort-exhaustion/attempt-001/evidence/" (first %))
                  valid-attempt-evidence)
           (subvec ids 10 13)))
    (is (= ids (get-in result [:close-retention :admitted-evidence])))
    (doseq [entry (drop 6 (:entries manifest))]
      (let [bytes (Files/readAllBytes (.toPath (io/file (:source-path entry))))
            digest (.digest (java.security.MessageDigest/getInstance "SHA-256") bytes)
            actual (apply str (map #(format "%02x" (bit-and 0xff %)) digest))]
        (is (= actual (:sha256 entry)))))))

(deftest mismatched-receipt-companion-refuses-close
  (let [{:keys [root] :as c} (retention-cohort "runner-limb-output-mismatch")
        close-path (io/file root "test-cohort-exhaustion" "attempt-001"
                            "007-closed.edn")
        bad-receipt (assoc (second (first valid-attempt-evidence))
                           :stdout-sha256 limb-sha-a
                           :stdout-file "00-command.stdout")
        opts (assoc (want-retention-success-opts c)
                    :delivery-qa-fn
                    (fn [_ item]
                      (let [file (io/file root "test-cohort-exhaustion" "attempt-001"
                                          "evidence" "00-command.stdout")]
                        (io/make-parents file)
                        (spit file "different bytes\n"))
                      (write-attempt-evidence! root "01-receipt.edn" bad-receipt)
                      {:morning-brief/addendum-id
                       (str "qa-" (:attempt-id item))}))
        result (want-selection/with-ready-cascade #(runner/run-opportunity! opts))
        close (cohort/read-edn close-path)]
    (is (= :build-failed (:outcome result)))
    (is (= :output-digest-mismatch
           (get-in close [:payload :judgment :sorry :kind])))
    (is (.exists close-path))))

(deftest invalid-attempt-evidence-refuses-close
  (doseq [[label filename content expected]
          [[:self-decided "01-standing.edn"
            (pr-str {:schema :wm/target-standing-decision-v1
                     :entity/id "entity-1" :decision :still-live
                     :decided-by "author" :implementation-author "author"
                     :decided-at "2026-09-14T12:01:00Z"
                     :evidence ["record-1"]
                     :explanation (str "This review-grade explanation describes how the cited evidence "
                                       "bears on whether the exact selected target remains live.")})
            :standing-decision-not-independent]
           [:two-forms "01-two-forms.edn" "{:schema :first}\n{:schema :second}\n"
            :evidence-not-single-edn]
           [:trailing-garbage "01-garbage.edn" "{:schema :first}\n#"
            :evidence-edn-invalid]
           [:wrong-subject "subject-wrong.edn"
            (pr-str {:schema :wm/entity-revision-pair-v1
                     :entity/id "not-the-selected-target"
                     :before {:file "before.bin" :sha256 limb-sha-a :bytes 1}
                     :after {:file "after.bin" :sha256 limb-sha-b :bytes 1}
                     :dimensions {:standing :open}})
            :subject-entity-mismatch]]]
    (let [{:keys [root] :as c} (retention-cohort (str "runner-limb-" (name label)))
          close-path (io/file root "test-cohort-exhaustion" "attempt-001"
                              "007-closed.edn")
          opts (assoc (want-retention-success-opts c)
                      :delivery-qa-fn
                      (fn [_ item]
                        (let [file (io/file root "test-cohort-exhaustion"
                                            "attempt-001" "evidence" filename)]
                          (io/make-parents file)
                          (spit file content))
                        {:morning-brief/addendum-id
                         (str "qa-" (:attempt-id item))}))
          result (want-selection/with-ready-cascade #(runner/run-opportunity! opts))
          close (cohort/read-edn close-path)]
      (is (= :build-failed (:outcome result)))
      (is (= expected (get-in close [:payload :judgment :sorry :kind])))
      (is (.exists close-path)))))

(deftest explanation-invalid-close-readmits-retained-receipts
  ;; Canonical runner-source guard blocks this in a worktree; owner runs on main.
  ;; This is the attempt-002 failure shape: :explanation was nested under the
  ;; map-valued :evidence instead of being review-grade top-level prose.
  (let [{:keys [root] :as c} (retention-cohort "runner-failure-receipts")
        close-path (io/file root "test-cohort-exhaustion" "attempt-001"
                            "007-closed.edn")
        opts (assoc (want-retention-success-opts c)
                    :delivery-qa-fn
                    (fn [_ item]
                      (write-attempt-evidence!
                       root "01-standing.edn"
                       {:schema :wm/target-standing-decision-v1
                        :entity/id "M-selected"
                        :decision :approve
                        :decided-by "codex-7"
                        :implementation-author "zai-5"
                        :decided-at "2026-09-21T23:43:25Z"
                        :evidence {:commit "abc123"
                                   :explanation "nested, therefore invalid"}})
                      {:morning-brief/addendum-id
                       (str "qa-" (:attempt-id item))}))
        result (want-selection/with-ready-cascade #(runner/run-opportunity! opts))
        close (cohort/read-edn close-path)
        judgment (get-in close [:payload :judgment])
        receipt (:run-ending-classification judgment)
        manifest-ids (set (map :evidence/id
                               (get-in close [:payload
                                              :close-evidence-manifest :entries])))
        retained-dir (io/file root "test-cohort-exhaustion" "attempt-001"
                              "retained")
        retained-names (set (map #(.getName ^java.io.File %)
                                 (filter #(.isFile ^java.io.File %)
                                         (seq (.listFiles retained-dir)))))
        admitted-retained
        (set (keep #(second (re-find #"/retained/(.+)$" %)) manifest-ids))]
    (is (= :build-failed (:outcome result)))
    (is (= :explanation-invalid (:failure-kind judgment)))
    ;; Not vacuous: the receipts written before the failure are really there.
    (is (every? retained-names ["token-outcome.edn" "route-attestation.edn"
                                "run-ending-classification.edn"]))
    (is (= retained-names admitted-retained))
    (is (run-ending/verify-close close receipt))
    (is (= (:class (run-ending/classify {:close close})) (:class receipt)))
    (is (= :stop-the-line (:class receipt)))
    (is (= :explanation-invalid (:failure-kind receipt)))))

(deftest failure-close-evidence-reclassifies-final-judgment
  (let [root (.getPath (.toFile
                        (Files/createTempDirectory
                         "failure-close-evidence-" (make-array FileAttribute 0))))
        attempt-dir (io/file root "cohort" "attempt")
        retained-dir (io/file attempt-dir "retained")
        checkpoint (io/file attempt-dir "001-time-step.edn")
        prior-receipt (io/file retained-dir "token-outcome.edn")
        judgment {:outcome :build-failed :grounded? false
                  :artifact-only? false :failure-kind :explanation-invalid}
        events {:time-step {:event/sequence 1 :checkpoint/type :time-step}}]
    (try
      (io/make-parents checkpoint)
      (spit checkpoint "{:checkpoint :time-step}")
      (io/make-parents prior-receipt)
      (spit prior-receipt "{:schema :test/prior-receipt}")
      (let [{:keys [run-ending manifest]}
            (#'runner/failure-close-evidence! events root :cohort "attempt" judgment)]
        (is (= :stop-the-line (:class run-ending)))
        (is (= :explanation-invalid (:failure-kind run-ending)))
        (is (= #{"cohort/attempt/001-time-step.edn"
                 "cohort/attempt/retained/token-outcome.edn"
                 "cohort/attempt/retained/run-ending-classification.edn"}
               (set (map :evidence/id (:entries manifest)))))
        (is (run-ending/verify-close judgment run-ending)))
      (finally
        (doseq [file (reverse (file-seq (io/file root)))]
          (io/delete-file file true))))))

(deftest arbitrary-close-throwable-produces-typed-close
  (let [{:keys [root] :as c} (retention-cohort "runner-close-throwable")
        close-path (io/file root "test-cohort-exhaustion" "attempt-001"
                            "007-closed.edn")
        opts (assoc (retention-success-opts c)
                    :queue-fn (fn [_] (throw (IllegalStateException. "queue broke"))))
        result (runner/run-opportunity! opts)
        close (cohort/read-edn close-path)]
    (is (= :build-failed (:outcome result)))
    (is (= :close-exception (get-in close [:payload :judgment :sorry :kind])))
    (is (= "java.lang.IllegalStateException"
           (get-in close [:payload :judgment :exception-class])))
    (is (.exists close-path))))

(deftest refused-cell-appends-typed-sorry-and-rethrows
  ;; repair-initialization-a9177cab: an invalid construction cell must not
  ;; leave the chain incomplete (dooming the failure-path close) — the
  ;; refusal appends a typed sorry, records it, and still stops the line.
  (let [appended (atom []) recorded (atom [])
        refusal (ex-info "invalid checkpoint cell"
                         {:failure-kind :invalid-checkpoint-cell
                          :errors [[:invalid-fold-output :x]]})
        append-refusing (fn [cell]
                          (swap! appended conj cell)
                          (if (:sorry cell) {:event :sorry-event}
                              (throw refusal)))]
    (is (thrown? clojure.lang.ExceptionInfo
                 (#'runner/append-checkpoint-or-refusal-sorry!
                  append-refusing #(swap! recorded conj %) :construction
                  {:judgment {:bad true} :ground {:k 1}})))
    (is (= 2 (count @appended)))
    (is (= :invalid-checkpoint-cell (get-in (second @appended) [:sorry :kind])))
    (is (= [[:invalid-fold-output :x]]
           (get-in (second @appended) [:sorry :cell-errors])))
    (is (not (contains? (get-in (second @appended) [:sorry]) :details)))
    (is (= [{:event :sorry-event}] @recorded)))
  (let [other (ex-info "unknown attempt" {})
        appended (atom [])]
    (is (thrown? clojure.lang.ExceptionInfo
                 (#'runner/append-checkpoint-or-refusal-sorry!
                  (fn [c] (swap! appended conj c) (throw other))
                  identity :dispatch {:sorry {:kind :x}})))
    (is (= 1 (count @appended)))))

(deftest measured-standing-decision-is-bound-to-dispatched-seats
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory
                      "standing-completion-"
                      (make-array java.nio.file.attribute.FileAttribute 0)))
        explanation (str "This independent review explains how the cited records bear "
                         "on whether this exact selected target remains live or resolved.")
        contract {:requires [:distinct-production-shaped-successor]}
        no-resolution (constantly nil)
        record {:schema :wm/target-standing-decision-v1
                :entity/id "target-1" :decision :still-live
                :decided-by "reviewer-1" :implementation-author "author-1"
                :decided-at "2026-09-14T18:00:00Z"
                :evidence ["checkpoint-1"] :explanation explanation}]
    (spit (io/file dir "standing.edn") (pr-str record))
    (is (#'runner/valid-standing-decision?
         (.getAbsolutePath dir) "target-1" "reviewer-1" "author-1"
         contract no-resolution))
    (is (not (#'runner/valid-standing-decision?
              (.getAbsolutePath dir) "target-1" "other-reviewer" "author-1"
              contract no-resolution)))
    (is (not (#'runner/valid-standing-decision?
              (.getAbsolutePath dir) "other-target" "reviewer-1" "author-1"
              contract no-resolution)))
    (spit (io/file dir "standing.edn")
          (pr-str (assoc record :explanation "too short")))
    (is (not (#'runner/valid-standing-decision?
              (.getAbsolutePath dir) "target-1" "reviewer-1" "author-1"
              contract no-resolution)))
    (let [dispatches (atom []) waits (atom 0)]
      (is (#'runner/ensure-standing-decision!
           (.getAbsolutePath dir) "target-1" "reviewer-1" "author-1"
           contract no-resolution
           (fn [prompt] (swap! dispatches conj prompt) {:job-id "completion"})
           (fn [_] (swap! waits inc)
             (spit (io/file dir "standing.edn") (pr-str record)))))
      (is (= 1 (count @dispatches)))
      (is (= 1 @waits))
      (let [readback (#'runner/ensure-standing-decision!
                      (.getAbsolutePath dir) "target-1" "reviewer-1" "author-1"
                      contract no-resolution
                      (fn [_] (throw (AssertionError. "must not redispatch")))
                      identity)]
        ;; the return is the annotated readback the caller persists into the
        ;; close (ruling packet 1: store facts visible to later observers);
        ;; a :still-live decision needs no store annotation.
        (is (= "target-1" (:entity/id readback)))
        (is (= :still-live (:decision readback)))
        (is (nil? (:standing/store-annotation readback)))))
    (spit (io/file dir "standing.edn")
          (pr-str (assoc record :decided-by "wrong-reviewer")))
    (let [dispatches (atom 0)
          failure (try
                    (#'runner/ensure-standing-decision!
                     (.getAbsolutePath dir) "target-1" "reviewer-1" "author-1"
                     contract no-resolution
                     (fn [_] (swap! dispatches inc) {:job-id "completion"})
                     identity)
                    nil
                    (catch clojure.lang.ExceptionInfo e (ex-data e)))]
      (is (= 1 @dispatches))
      (is (= :standing-evidence-insufficient (:failure-kind failure)))
      (is (= :incomplete (:outcome failure))))))

(deftest repair-subject-pairs-are-distinct-from-supporting-pairs
  (let [pair (second (nth valid-attempt-evidence 2))
        target "repair-target-1"
        subject (assoc pair :entity/id target)]
    (is (= subject
           (runner/validate-revision-evidence-role
            "subject-obligation.edn" target subject)))
    (let [failure (try
                    (runner/validate-revision-evidence-role
                     "subject-source.edn" target pair)
                    nil
                    (catch clojure.lang.ExceptionInfo e (ex-data e)))]
      (is (= :subject-entity-mismatch (:limb-evidence/refusal failure))))
    (is (= pair
           (runner/validate-revision-evidence-role
            "supporting-source.edn" target pair)))
    (let [failure (try
                    (runner/validate-revision-evidence-role
                     "source.edn" target pair)
                    nil
                    (catch clojure.lang.ExceptionInfo e (ex-data e)))]
      (is (= :revision-role-ambiguous (:limb-evidence/refusal failure))))))

(deftest resolved-standing-readback-exposes-pending-successor
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory
                      "standing-resolution-readback-"
                      (make-array java.nio.file.attribute.FileAttribute 0)))
        record {:schema :wm/target-standing-decision-v1
                :entity/id "repair-target-1" :decision :resolved
                :decided-by "reviewer-1" :implementation-author "author-1"
                :decided-at "2026-09-14T18:00:00Z"
                :evidence ["subject-obligation.edn"]
                :explanation
                (str "The admitted subject records and execution evidence support this "
                     "independent decision about the complete repair obligation.")}
        contract {:requires [:distinct-repair-commit :independent-review
                             :grounded-repair
                             :distinct-production-shaped-successor]}]
    (spit (io/file dir "standing.edn") (pr-str record))
    (is (= :resolution-unsupported-by-store
           (:standing/store-annotation
            (runner/standing-decision-readback
             (.getAbsolutePath dir) "repair-target-1" "reviewer-1" "author-1"
             contract (constantly nil)))))
    (is (= record
           (runner/standing-decision-readback
            (.getAbsolutePath dir) "repair-target-1" "reviewer-1" "author-1"
            contract (constantly {:repair/status :resolved}))))))

(deftest measured-close-persists-standing-readback
  ;; Ruling packet 1 (reviewer fix d1ff5aab): the standing readback must be
  ;; VISIBLE to later observers — this pins it end-to-end into the grounded
  ;; 007 cell, as recorded in the packet-1 acceptance.
  (let [{:keys [root] :as c} (retention-cohort "runner-standing-readback")
        evidence-file (io/file root "test-cohort-exhaustion" "attempt-001"
                               "evidence" "standing.edn")
        decision {:schema :wm/target-standing-decision-v1
                  :entity/id "M-aif-policy-conditioned-eig" :decision :still-live
                  :decided-by "codex-7" :implementation-author "zai-5"
                  :decided-at "2026-09-14T18:00:00Z"
                  :evidence ["subject-obligation.edn"]
                  :explanation
                  (str "This independent review explains how the cited records "
                       "bear on whether the exact selected target remains live.")}
        {:keys [result]}
        (run-token-feature-card-attempt
         c (token-loop-exercised-decision)
         {:real-mission? true
          :dispatch-observer
          (fn [_ prompt]
            (when (str/includes? prompt "Deposit the standing decision")
              (io/make-parents evidence-file)
              (spit evidence-file (pr-str decision))))
          :runner-options
          {:measured-acquisition? true
           :repair-resolution-read-fn (constantly nil)}})]
    (is (= :grounded-progress (:outcome result))
        "an honest measured increment is progress, not declared closure")
    (is (= :verified
           (get-in result [:checkpoints :build :judgment :validation
                           :reviewer-falsifier-verification :status])))
    (let [close (cohort/read-edn (io/file root "test-cohort-exhaustion"
                                          "attempt-001" "007-closed.edn"))]
      (is (= {:entity/id "M-aif-policy-conditioned-eig" :decision :still-live
              :decided-by "codex-7"}
             (get-in close [:payload :judgment :standing-readback]))
          "the measured completion deposit is durably visible to later observers"))))

(deftest measured-close-without-standing-record-refuses-readback
  (let [{:keys [root] :as c} (retention-cohort "runner-standing-missing")
        {:keys [result]}
        (run-token-feature-card-attempt
         c (token-loop-exercised-decision)
         {:real-mission? true
          :runner-options
          {:measured-acquisition? true
           :repair-resolution-read-fn (constantly nil)}})
        close (cohort/read-edn (io/file root "test-cohort-exhaustion"
                                        "attempt-001" "007-closed.edn"))]
    (is (= :incomplete (:outcome result)))
    (is (= :standing-evidence-insufficient
           (get-in result [:data :failure-kind])))
    (is (nil? (get-in close [:payload :judgment :standing-readback]))
        "a missing standing record never manufactures a durable readback")))

(deftest measured-prompts-declare-required-completion
  (let [opts {:author "author-1" :reviewer "reviewer-1"
              :target-repository "/repo" :target-repository-head "base"
              :attempt-evidence-dir "/tmp/attempt/evidence"
              :measured-acquisition? true}
        author (#'runner/author-prompt opts "target" {:id "m"} {} [])
        reviewer (#'runner/reviewer-prompt opts "target" {} "/repo" "abc123"
                                           {:job-id "author-job"} [])]
    (is (str/includes? author "REQUIRED FOR THIS MEASURED ATTEMPT"))
    (is (str/includes? author "DECLARED MEASURED-ACQUISITION ATTEMPT"))
    (is (str/includes? reviewer "REQUIRED FOR THIS MEASURED ATTEMPT"))
    (let [completion (#'runner/standing-completion-prompt
                      "target" "/tmp/attempt/evidence" "reviewer-1" "author-1")]
      (is (str/includes? completion ":wm/handoff-contract-v1"))
      (is (str/includes? completion ":explanation-min-characters 80"))
      (is (str/includes? completion ":decision-values [:still-live :resolved]")))))

(deftest effective-configuration-survives-success-and-containment
  ;; The close's mechanical reviewer falsifiers require the ordinary selected
  ;; action to carry target-bound wants with token prediction, measurements
  ;; against a real artifact, and a pinned mission source: the authoritative
  ;; token/mission harness (run-token-feature-card-attempt) supplies exactly
  ;; that carrier; the judge configuration rides the judgement's own
  ;; :effective-run-configuration channel, as before the falsifiers.
  (doseq [containment? [false true]]
    (let [expected {:schema :wm/effective-run-configuration-v1
                    :evaluation :evaluated :run/id "close-retention-success"
                    :effective-horizon 3 :effective-depth 3
                    :policy-details? true :fpi-dark? true :fpi-posterior? false}
          cohort (retention-cohort "effective-config-close")
          decision (token-loop-exercised-decision)
          run (fn []
                (run-token-feature-card-attempt
                 cohort decision
                 {:runner-options
                  {:run-id "close-retention-success"
                   ;; The runner snapshots :effective-run-configuration off the
                   ;; judgement before :judgement-transform-fn runs, so the
                   ;; config rides the judge channel itself, the same way the
                   ;; pre-falsifier fixture injected it.
                   }}))
          {:keys [result]}
          (if containment?
            (with-redefs-fn {#'runner/checkpoint-evidence-manifest
                             (fn [& _] (throw (ex-info "controlled manifest failure"
                                                       {:evidence-manifest/refusal :source-unavailable})))}
              run)
            (run))
          close (cohort/read-edn (io/file (:root cohort) "test-cohort-exhaustion"
                                          "attempt-001" "007-closed.edn"))]
      ;; The authoritative artifact is an honest increment, not a declared-
      ;; product closure, so the success arm closes as :grounded-progress
      ;; (classify-grounded-outcome); the configuration-retention purpose is
      ;; the three retention assertions, unchanged.
      (is (= (if containment? :build-failed :grounded-progress) (:outcome result)))
      (is (= expected (get-in result [:checkpoints :selection :judgment :effective-run-configuration])))
      (is (= expected (get-in result [:data :effective-run-configuration])))
      (is (= expected (get-in close [:payload :judgment :effective-run-configuration]))))))

(deftest ordinary-bare-selection-close-is-refused
  ;; Adversarial control for the falsifier contract the test above relies on:
  ;; an ordinary cascade whose selected action declares no wants (and whose
  ;; mission has no pinned source) must be refused before build approval.
  (let [{:as c} (retention-cohort "effective-config-bare")
        ;; Keep this missing-want control bare while other fixtures own a want.
        base (want-retention-success-opts (assoc c :mission-source-text "# Test mission\n"))
        ;; The route of want_after_selection_click_test's
        ;; a-mission-whose-source-states-no-want-is-refused-before-the-author:
        ;; the selected mission's only row is already checked, so the
        ;; selected action carries no :want and construction's guard refuses.
        ;; As that test's click! does, the recruitment manifest hashes the
        ;; mission text served.
        no-want-text "# M-test\n\n- [x] serve this want\n"
        result (want-selection/with-ready-cascade
                {:mission-text no-want-text}
                #(let [stub-recruitment recruitment/read-recruitment!]
                   (with-redefs [recruitment/read-recruitment!
                                 (fn [in]
                                   (assoc-in (stub-recruitment in)
                                             [:manifest :record :mission-sha256]
                                             (load-identity/sha256
                                              (.getBytes ^String no-want-text "UTF-8"))))]
                     (runner/run-opportunity!
                      (assoc base
                             :author-artifact-observer-fn
                             (fn [repo before job]
                               (assoc (synthetic-artifact-binding repo before job) :repo repo))
                             :poll-fn (fn [o id] (cond-> ((:poll-fn base) o id)
                                                   (= id "retention-author")
                                                   (assoc :feature-card feature-card-claim))))))))
        falsifier (get-in result [:data :error-data :reviewer-falsifier])]
    ;; Re-pinned 2026-11-03 (claude-2, F12b-b2 review). Since 5712b9067 the
    ;; want contract refuses a bare selection at require-before-author!, ahead
    ;; of the reviewer falsifier this control used to reach, and since
    ;; 8b833eed9 a typed guard refusal closes :guardrail-refusal, not
    ;; :build-failed. The claim is unchanged: refused before build approval.
    (is (= :guardrail-refusal (:outcome result)))
    (is (= :selected-want-contract-missing (get-in result [:data :failure-kind])))
    (is (nil? falsifier) "the refusal precedes the reviewer falsifier")))

(deftest pre-judge-failure-keeps-loaded-configuration-only
  (let [{:keys [root] :as c} (retention-cohort "effective-config-early")
        result (runner/run-opportunity! (assoc (retention-success-opts c) :roster-fn (constantly {})))
        close (cohort/read-edn (io/file root "test-cohort-exhaustion" "attempt-001" "007-closed.edn"))
        configuration (get-in close [:payload :judgment :effective-run-configuration])]
    (is (= :agent-unavailable (:outcome result)))
    (is (= :not-reached (:evaluation configuration)))
    (is (= trace/*persist-policy-trace-details?* (:policy-details? configuration)))
    (is (not (contains? configuration :effective-depth)))))

(deftest t-repair-prompt-uses-the-pinned-native-finding
  (let [root (tmp-cohort-root)
        finding {:repair/id "repair-native" :repair/class :machine-failure
                 :discharge-contract {:artifact-shape :code-commit
                                      :requires [:grounded-repair]}}
        file (io/file root "findings/repair-native.edn")
        _ (io/make-parents file)
        _ (spit file (pr-str finding))
        action {:type :cascade-candidate :target "T-repair-native" :repair/id "repair-native"
                :discharge-contract (:discharge-contract finding)
                :finding-source {:path (.getCanonicalPath file) :sha256 (digest/sha256 (slurp file))}
                :interpretation-receipts {:p {:kind :hand-admitted :reading "test"}}}]
    (is (= finding (#'runner/mission-for-decision {:action action} (:target action) root)))
    (is (= :finding-admission-unestablished
           (try (#'runner/mission-for-decision
                 {:action (assoc-in action [:finding-source :sha256] "stale")}
                 (:target action) root)
                nil
                (catch clojure.lang.ExceptionInfo e (:repair-discharge/refusal (ex-data e))))))))


(deftest cascade-selection-carries-mission-through-readers
  (testing "judge cascade (:kind :cascade-candidate, 05b856f89): the predicate only"
    ;; The full click on a judge decision no longer reaches construction (the
    ;; judge path was cut 2026-12-07, 4b34a46ec/9ed6072bd: it abstains), so
    ;; this shape is held at the two functions that read it.
    (let [recorded-action (edn/read-string
                           (slurp "test/fixtures/narrative-trace/selected-action-1789964661.edn"))
          entry {:action recorded-action}]
      (is (= :cascade-candidate (:kind recorded-action)))
      (is (= "M-aif-policy-conditioned-eig" (#'runner/selected-target entry)))
      (is (= :C1 (#'runner/selected-cascade entry)))))
  (testing "want entry: :kind :want-cascade, :cascade-id beside the mission :target (shots 1 and 3, boxes S4, S2)"
    (let [mission-id "M-aif-policy-conditioned-eig"
          prompts (atom [])
          mission-reads (atom [])
          cohort (retention-cohort "mission-reader-want")
          {:keys [docs opts]} (substrate-fixture)
          {:keys [result item]}
          (run-token-feature-card-attempt
           cohort (token-loop-exercised-decision)
           {:real-mission? true
            :mission-observer #(swap! mission-reads conj %)
            :dispatch-fn (fn [_ agent _ _ prompt]
                           (swap! prompts conj prompt)
                           {:job-id (if (= agent "zai-5")
                                      "feature-author" "feature-review")})
            :ground-fn (fn [& args]
                         (apply runner/ground-commit!
                                (concat (butlast args) [(merge (last args) opts)])))})
          selection (get-in result [:checkpoints :selection :judgment])
          construction (get-in result [:checkpoints :construction :judgment])
          implementation (first (filter #(= :implementation/commit (:entity/type %)) (vals @docs)))
          discharge (first (filter #(= :discharge (:entity/type %)) (vals @docs)))
          action (:selected-action selection)
          ;; read from the want entry's action, not written out
          cascade-id (:cascade-id action)]
      (is (= :want-cascade (:kind action)) "the want action names its kind (shot 3, box S2)")
      (is (string? cascade-id))
      (is (not= mission-id cascade-id))
      (is (= mission-id (:target action)))
      (is (= mission-id (#'runner/selected-target {:action action})))
      (is (= [mission-id] @mission-reads))
      (is (str/includes? (first @prompts) (str "SELECTED TARGET: " (pr-str mission-id) "\n")))
      (is (str/includes? (first @prompts) (str "SELECTED CASCADE: " (pr-str cascade-id) "\n")))
      (doseq [target [(:selected-mission selection) (:mission construction)
                      (:implementation/target implementation) (:discharge/mission discharge)
                      (:selected-target item) (#'cli/selected-target result)
                      (:delivery/selected-target (edn/read-string (:body (delivery-qa/qa-note item))))]]
        (is (= mission-id target))
        (is (not= cascade-id target)))
      (is (= cascade-id (:selected-cascade selection)))
      (is (= cascade-id (:selected-cascade construction)))
      (is (= cascade-id (:implementation/selected-cascade implementation)))
      (is (= cascade-id (:discharge/selected-cascade discharge)))
      ;; two readers the 05b856f89 test also held; kept on the want entry
      ;; (restored at review, claude-27)
      (let [root (.toFile (Files/createTempDirectory "mission-reader-brief-" (make-array FileAttribute 0)))]
        (try
          (brief/queue-item! (.getPath root) item)
          (is (= mission-id (:selected-target (first (brief/items (.getPath root))))))
          (finally
            (doseq [file (reverse (file-seq root))] (io/delete-file file true)))))
      (is (= mission-id
             (:target (#'tripwire/record-finding!
                       {:tripwire/repair-record-fn identity}
                       {:trip/observation item :trip/wire-id :test :trip/id "mission-test"}
                       "test-report")))))))

(defn- want-entry-for
  "An entry whose action has the want path's shape (want-execution/build-entry):
  :kind :want-cascade, :id and :cascade-id the cascade over MISSION-ID's rows,
  :target the mission. The cascade id is built with row-id/cascade-id, not
  written out."
  [mission-id]
  (let [cascade (row-id/cascade-id mission-id [(row-id/row-id mission-id "a want row")])]
    {:action {:kind :want-cascade :id cascade :cascade-id cascade :target mission-id
              :precedence {:co-apply {:units [] :patterns {}}}}}))

(deftest want-entry-registry-lookup-finds-the-mission
  ;; Shot 1 (box S4), comparison 1: the registry look-up at construction.
  ;; The census is the registry's own, over the real mission file; only the
  ;; scan of every repository is narrowed to that file.
  (let [mission-id "M-aif-policy-conditioned-eig"
        path (.getAbsolutePath (io/file "holes/missions/M-aif-policy-conditioned-eig.md"))
        census (missions/open-missions {:missions [(#'missions/mission-doc->entry path)]})
        entry (want-entry-for mission-id)
        cascade (get-in entry [:action :cascade-id])
        target (#'runner/selected-target entry)]
    (is (= [mission-id] (mapv :id census)) "the fixture mission is open in the census")
    (is (= mission-id target))
    (is (= cascade (#'runner/selected-cascade entry)))
    (with-redefs [missions/open-missions (constantly census)]
      (is (= mission-id (:id (#'runner/mission-for-decision entry target)))
          "the want entry's target finds the registry entry")
      (is (nil? (#'runner/mission-for-decision entry cascade))
          "bad case: handed the cascade id, the registry finds nothing"))))

(deftest want-entry-revision-subject-names-the-mission
  ;; Shot 1 (box S4), comparison 3: the revision check at close. A
  ;; subject-*.edn pair names the selected target by :entity/id.
  (let [mission-id "M-aif-policy-conditioned-eig"
        entry (want-entry-for mission-id)
        cascade (get-in entry [:action :cascade-id])
        target (#'runner/selected-target entry)
        record (fn [id] {:schema :wm/target-standing-decision-v1 :entity/id id})]
    (is (= (record mission-id)
           (runner/validate-revision-evidence-role "subject-obligation.edn" target
                                                   (record mission-id)))
        "a subject pair naming the mission is admitted on a want click")
    (let [e (try (runner/validate-revision-evidence-role "subject-obligation.edn" target
                                                         (record cascade))
                 nil
                 (catch clojure.lang.ExceptionInfo e e))]
      (is (= :subject-entity-mismatch (:limb-evidence/refusal (ex-data e)))
          "bad case: a subject pair naming the cascade id is refused"))))

(deftest want-entry-standing-readback-names-the-mission
  ;; Shot 1 (box S4), comparison 2: the standing-decision read-back at close
  ;; compares the click's target with the deposited record's :entity/id.
  (let [mission-id "M-aif-policy-conditioned-eig"
        entry (want-entry-for mission-id)
        cascade (get-in entry [:action :cascade-id])
        target (#'runner/selected-target entry)
        dir (.toFile (Files/createTempDirectory "standing-readback-" (make-array FileAttribute 0)))
        decision {:schema :wm/target-standing-decision-v1
                  :entity/id mission-id :decision :still-live
                  :decided-by "codex-7" :implementation-author "zai-5"
                  :decided-at "2026-09-14T18:00:00Z"
                  :evidence ["subject-obligation.edn"]
                  :explanation
                  (str "This independent review explains how the cited records "
                       "bear on whether the exact selected target remains live.")}
        readback (fn [t] (runner/standing-decision-readback
                          (.getPath dir) t "codex-7" "zai-5" {:requires []}
                          (constantly nil)))]
    (try
      (spit (io/file dir "standing.edn") (pr-str decision))
      (is (= mission-id (:entity/id (readback target)))
          "the record deposited for the mission is read back on a want click")
      (is (nil? (readback cascade))
          "bad case: handed the cascade id, the read-back finds no record")
      (finally
        (doseq [file (reverse (file-seq dir))] (io/delete-file file true))))))

;; Shot 2 (box S5): the runner's duplicate-run guard on want clicks. Two
;; real want clicks over the token fixture's mission share one run-record
;; directory, one fixture repository (so one base head) and one Giraffe
;; field; the identity each compares is the runner's own, never built here.

(def ^:private want-giraffe-sha (apply str (repeat 64 "a")))

(defn- want-click-into
  "One real want click over the token fixture's mission, at ARTIFACT-SHA, into
  RECORD-DIR as RUN-ID, its outer selection carrying a Giraffe manifest sha so
  the effective-run identity is comparable. EXTRA merges over the harness
  options (for :want-row-match). Returns the harness map, plus :comparisons:
  every effective-run comparison the click made, observed unchanged."
  [record-dir run-id artifact-sha & [extra]]
  (let [seen (atom [])
        compare-index effective-run-history/compare-index
        out (with-redefs [effective-run-history/compare-index
                          (fn [dir identity]
                            (let [c (compare-index dir identity)]
                              (swap! seen conj c)
                              c))]
              (run-token-feature-card-attempt
               (retention-cohort (str "dup-" run-id))
               (token-loop-exercised-decision)
               (merge {:real-mission? true
                       :artifact-sha artifact-sha
                       :runner-options
                       {:run-record-dir record-dir :run-id run-id
                        :outer/selection
                        (assoc (binding [want-selection/*target* token-fixture/target]
                                 (want-selection/outer-selection run-id))
                               :giraffe/manifest-sha256 want-giraffe-sha)}}
                      extra)))]
    (assoc out :comparisons @seen)))

(defn- index-rows-of [record-dir]
  (filterv #(= :wm/outer-refusal-index-entry-v1 (:schema %))
           (effective-run-history/index-rows record-dir)))

(deftest want-click-index-row-names-the-mission-with-a-comparable-identity
  (token-fixture/with-artifact
   (fn [sha]
     (let [dir (.getPath (.toFile (Files/createTempDirectory "want-dup-row-" (make-array FileAttribute 0))))
           first-click (want-click-into dir "2026-12-08-want-dup-row-1" sha)
           action (get-in first-click [:result :checkpoints :selection :judgment :selected-action])
           [row] (index-rows-of dir)]
       (is (string? (:cascade-digest action)))
       (is (= token-fixture/target (:target row)))
       (is (true? (:finished-work? row)))
       (is (effective-run-history/comparable? (:effective-run-identity row)))
       (is (= (:cascade-digest action) (get-in row [:effective-run-identity :policy-id]))
           "a want click's policy is its bound canonical cascade")))))

(deftest want-click-repeating-identical-work-is-refused-before-dispatch
  (token-fixture/with-artifact
   (fn [sha]
     (let [dir (.getPath (.toFile (Files/createTempDirectory "want-dup-" (make-array FileAttribute 0))))
           first-click (want-click-into dir "2026-12-08-want-dup-1" sha)
           second-click (want-click-into dir "2026-12-08-want-dup-2" sha)
           comparison (last (:comparisons second-click))
           result (:result second-click)]
       (is (true? (:finished-work? (first (index-rows-of dir)))))
       (is (= (get-in (first (:comparisons first-click)) [:identity])
              (:identity comparison))
           "same mission source, base head, field and cascade")
       (is (= :duplicate-effective-run (:status comparison)))
       ;; the guard's :refused closes as :guardrail-refusal (outcome-from,
       ;; pinned by duplicate-run-refusal-close-test)
       (is (= :guardrail-refusal (:outcome result)))
       (is (= :outer/duplicate-effective-run (get-in result [:data :failure-kind])))
       (is (= :effective-run-comparison (get-in result [:data :failure-stage])))
       (is (empty? (:dispatches second-click)) "no author or reviewer was contacted")))))

(deftest want-click-without-a-policy-id-is-incomparable-and-not-refused
  ;; The bad case for the :policy-id line: the same second click compared
  ;; under the identity minus :policy-id (as before shot 2) is not refused.
  (token-fixture/with-artifact
   (fn [sha]
     (let [dir (.getPath (.toFile (Files/createTempDirectory "want-dup-nil-" (make-array FileAttribute 0))))
           _ (want-click-into dir "2026-12-08-want-dup-nil-1" sha)
           compare-index effective-run-history/compare-index
           second-click (with-redefs [effective-run-history/compare-index
                                      (fn [d identity]
                                        (compare-index d (assoc identity :policy-id nil)))]
                          (want-click-into dir "2026-12-08-want-dup-nil-2" sha))
           comparison (last (:comparisons second-click))]
       (is (= :incomparable (:status comparison)))
       (is (= [:policy-id] (:missing comparison)))
       (is (not= :outer/duplicate-effective-run
                 (get-in second-click [:result :data :failure-kind])))
       (is (seq (:dispatches second-click)) "the author was contacted again")))))

(deftest want-click-on-another-cascade-of-the-same-mission-is-not-a-duplicate
  (token-fixture/with-artifact
   (fn [sha]
     (let [dir (.getPath (.toFile (Files/createTempDirectory "want-dup-other-" (make-array FileAttribute 0))))
           first-click (want-click-into dir "2026-12-08-want-dup-other-1" sha)
           second-click (want-click-into dir "2026-12-08-want-dup-other-2" sha
                                         {:want-row-match "Give the risk consumer a typed"})
           a (:identity (first (:comparisons first-click)))
           b (:identity (last (:comparisons second-click)))]
       (is (true? (:finished-work? (first (index-rows-of dir)))))
       (is (= (:target a) (:target b) token-fixture/target) "one mission")
       (is (= (dissoc a :policy-id) (dissoc b :policy-id)) "the rest of the identity is equal")
       (is (not= (:policy-id a) (:policy-id b)) "a different cascade")
       (is (= :no-duplicate (:status (last (:comparisons second-click)))))
       (is (not= :outer/duplicate-effective-run
                 (get-in second-click [:result :data :failure-kind])))))))

(deftest mission-baseline-is-durable-before-real-author-dispatch
  (let [recorded-action (edn/read-string
                         (slurp "test/fixtures/narrative-trace/selected-action-1789964661.edn"))
        action (assoc recorded-action :want (:want token-fixture/declaration))
        comparator (assoc action
                          :id :test/mission-baseline-comparator
                          :cascade-id :test/mission-baseline-comparator
                          :precedence (conj (:precedence action)
                                            :test/mission-baseline-followup))
        decision (-> (runner-fixture/select-with-prefix-history
                      [(runner-fixture/loop-exercised-ranked-entry action -2.0 1)
                       (runner-fixture/loop-exercised-ranked-entry comparator -1.0 2)]
                      {:beta 2.0})
                     with-token-fixture-carry)
        cohort (retention-cohort "mission-baseline-real-runner")
        observed (atom nil)
        result (run-token-feature-card-attempt
                cohort decision
                {:real-mission? true
                 :isolate-modified-runner? true
                 :dispatch-observer
                 (fn [agent _]
                   (when (= agent "zai-5")
                     (reset! observed
                             (cohort/read-pre-author-baseline
                              (:path cohort) (:root cohort) "attempt-001"))))})]
    (is (= :wm/pre-author-mission-baseline-event-v1 (:schema @observed)))
    (is (= :captured (get-in @observed [:baseline :status])))
    (is (string? (get-in @observed [:baseline :request :dispatch-sha256])))
    (is (= (get-in @observed [:baseline :occurrence-id])
           (get-in @observed [:baseline :request :dispatch
                              :occurrence :action/id])))
    (is (= "zai-5" (first (:dispatches result))))
    (let [calls (atom 0)
          failed (with-redefs [cohort/append-pre-author-baseline!
                               (fn [& _]
                                 (throw (ex-info "fixture write failure"
                                                 {:failure-kind :fixture-write-failure})))]
                   (run-token-feature-card-attempt
                    (retention-cohort "mission-baseline-write-failure") decision
                    {:real-mission? true
                     :isolate-modified-runner? true
                     :dispatch-fn (fn [& _] (swap! calls inc) {:job-id "must-not-send"})}))]
      (is (zero? @calls))
      (is (= :incomplete (get-in failed [:result :outcome])))
      (is (= :fixture-write-failure
             (get-in failed [:result :data :error-data :failure-kind]))))))

(deftest target-precedence-for-actions-that-are-not-cascades-over-a-target
  (doseq [[action target] [[{:type :repair-machine-failure :target "repair-1"} "repair-1"]
                           ;; a cascade over a target is read from :kind by name (shot 3,
                           ;; box S2, 2026-12-08). With no kind, a :cascade-id beside a
                           ;; :target is not one: this row expects the cascade id again, as
                           ;; before shot 1 (which expected "mission", reading the shape).
                           [{:cascade-id :old-cascade :id :old-id :target "mission"} :old-cascade]
                           [{:kind :want-cascade :cascade-id :old-cascade :id :old-id
                             :target "mission"} "mission"]
                           [{:cascade-id :old-cascade :id :old-id} :old-cascade]
                           [{:id :old-id :target "mission"} :old-id]
                           [{:target-class :class} :class]
                           [{:type :action} :action]]]
    (is (= target (#'runner/selected-target {:action action})))))

(deftest cohort-grounding-uses-the-started-cohort-and-run
  ;; Requires the canonical checkout's source guard; the owner runs this on
  ;; merged main. Direct ground-commit! coverage is in full-loop-discharge-test.
  (let [{:keys [binding] :as cohort} (retention-cohort "runner-discharge-cohort")
        {:keys [docs opts]} (substrate-fixture)
        decision (token-loop-exercised-decision)
        {:keys [result item]}
        (run-token-feature-card-attempt
         cohort decision
         {:real-mission? true
          :runner-options
          {:cohort? true :execution-cohort binding :run-id "cohort-discharge-run"
           ;; The recorded start event, not this caller-supplied hint, owns it.
           :cohort-id :wrong-caller-hint
           :ground-fn (fn [& args]
                        (apply runner/ground-commit!
                               (concat (butlast args) [(merge opts (last args))])))}})
        discharge (first (filter #(= :discharge (:entity/type %)) (vals @docs)))]
    (is (= :complete (:status (loop-node-exercise/receipt decision))))
    (is (= :grounded-progress (:outcome result)))
    (is (= "full-loop/discharge/cohort/test-cohort-exhaustion/run/cohort-discharge-run/attempt/attempt-001"
           (:xt/id discharge)))
    (is (= :test-cohort-exhaustion (:discharge/cohort-id discharge)))
    (is (= "cohort-discharge-run" (:discharge/run-id discharge)))
    (is (= (:xt/id discharge) (get-in item [:witness :discharge-id])))))


(deftest close-retains-token-mismatch-before-manifest-freeze
  ;; The runner source-identity guard remains enabled. Run on merged main.
  ;; RUNNER-SUITE-F: the recorded decision's interpretation receipts pin
  ;; futon3 flexiarg bytes (sha256 42371c5d...); resolve them against the
  ;; copy this suite owns (test/fixtures/library-pins, see its README), not
  ;; the live sibling checkout -- so the result does not depend on futon3's HEAD.
  ;; A stale pin is left out and recorded under :refused-sources (Joe,
  ;; 2026-12-04; cascade_sources_test); on the want path a pattern whose
  ;; bytes change during a click is refused (want_execution_test).
  (binding [cascade-sources/*code-roots* ["test/fixtures/library-pins/r7fc6a050" "test/fixtures/library-pins/current"]]
    (let [{:keys [root] :as c} (retention-cohort "runner-token-outcome")
          decision (token-loop-exercised-decision)
          {:keys [result]} (run-token-feature-card-attempt c decision)
           close-event (cohort/read-edn (io/file root "test-cohort-exhaustion"
                                                (:attempt-id result) "007-closed.edn"))
           receipt (get-in close-event [:payload :judgment :token-outcome-comparison])
           entry (first (filter #(str/ends-with? (:evidence/id %) "/retained/token-outcome.edn")
                                (get-in close-event [:payload :close-evidence-manifest :entries])))]
       (is (= :complete (:status (loop-node-exercise/receipt decision))))
       (is (= :grounded-progress (:outcome result)))
       (is (= :verified
              (get-in result [:checkpoints :build :judgment :validation
                              :reviewer-falsifier-verification :status])))
       ;; Retained files must not disturb the closed attempt's exact file set.
       (is (map? (cohort/closed-execution (:binding c) "attempt-001")))
       (is (= :wm/action-transition-occurrence-v2
              (get-in close-event [:payload :close-retention :occurrence :schema])))
       (is (= :frozen (get-in result [:checkpoints :selection :judgment
                                     :token-outcome-prediction :status])))
       (is (= 3 (count (:tokens receipt))))
       (is (= :predicted-not-observed
              (:verdict (first (filter #(= token-fixture/updater (:token %)) (:tokens receipt))))))
       (is (= receipt (edn/read-string (slurp (:source-path entry)))))
       (is (= (:sha256 entry) (digest/sha256 (slurp (:source-path entry)))))
       (is (.isBefore (Instant/parse (:admitted-at entry))
                      (Instant/parse (:recorded-at close-event)))))))

(deftest token-mismatch-without-complete-loop-receipt-retains-nothing
  (let [{:keys [root] :as cohort} (retention-cohort "runner-token-unexercised")
        {:keys [result]}
        (run-token-feature-card-attempt cohort (token-fixture/decision))
        retained (io/file root "test-cohort-exhaustion" "attempt-001" "retained")]
    ;; The incomplete loop receipt is rejected at selection, before close can
    ;; retain either token-outcome artifact.
    (is (= :no-selection (:outcome result)))
    (is (= :no-selection (get-in result [:data :failure-kind])))
    (doseq [name ["token-outcome.edn" "surprises.edn"]]
      (is (not (.exists (io/file retained name)))
          (str "selection refusal precedes retained/" name)))))


(deftest token-comparison-bytes-are-admitted-and-source-tampering-refuses
  (token-fixture/with-artifact
   (fn [sha]
     (let [root (.toFile (Files/createTempDirectory "comparison-retention-"
                                                  (make-array FileAttribute 0)))
           source (io/file root "d-task.edn")]
       (try
         (spit source (pr-str {:after-token-evidence (token-fixture/measurements sha)}))
         (let [d-result {:source {:path (.getPath source) :sha256 (digest/sha256 (slurp source))}}
               retained (#'runner/retain-token-outcome!
                         root :cohort "attempt" (token-outcome/freeze-prediction (token-fixture/decision))
                         d-result sha)
               manifest (#'runner/checkpoint-evidence-manifest
                         {} root :cohort "attempt" token-fixture/target
                         {:token-outcome-entry (:entry retained)})
               entry (first (:entries manifest))]
           (is (= 1 (count (:entries manifest))))
           (is (= (:receipt retained) (edn/read-string (slurp (:source-path entry)))))
           (is (= (:sha256 entry) (digest/sha256 (slurp (:source-path entry)))))
           (is (= :predicted-not-observed
                  (:verdict (first (filter #(= token-fixture/updater (:token %))
                                           (get-in retained [:receipt :tokens]))))))
           (spit source "{}")
           (is (= :evidence-digest-mismatch
                  (:token-outcome/refusal
                   (try (#'runner/retain-token-outcome!
                         root :cohort "another" nil d-result sha)
                        nil
                        (catch clojure.lang.ExceptionInfo e (ex-data e)))))))
         (finally (doseq [file (reverse (file-seq root))] (.delete file))))))))

(deftest evidence-manifest-treats-nested-directories-as-containers
  (let [root (.toFile (Files/createTempDirectory "nested-evidence-"
                                                  (make-array FileAttribute 0)))
        nested (io/file root "cohort" "attempt" "evidence"
                        "cascade-revision" "request-1" "evidence")]
    (try
      (.mkdirs nested)
      (let [manifest (#'runner/checkpoint-evidence-manifest
                      {} root :cohort "attempt" "M-target")]
        (is (= :wm/close-evidence-manifest-v1 (:schema manifest)))
        (is (empty? (:entries manifest))))
      (finally
        (doseq [file (reverse (file-seq root))] (.delete file))))))

(deftest evidence-manifest-freezes-nested-opaque-source-without-edn-parsing
  (let [root (.toFile (Files/createTempDirectory "nested-source-evidence-"
                                                  (make-array FileAttribute 0)))
        nested (io/file root "cohort" "attempt" "evidence"
                        "cascade-revision" "request-1" "evidence")
        source (io/file nested "pattern.source")]
    (try
      (.mkdirs nested)
      (spit source "@flexiarg example\n! conclusion: not EDN\n")
      (let [manifest (#'runner/checkpoint-evidence-manifest
                      {} root :cohort "attempt" "M-target")
            entry (first (:entries manifest))]
        (is (= 1 (count (:entries manifest))))
        (is (= "cohort/attempt/evidence/cascade-revision/request-1/evidence/pattern.source"
               (:evidence/id entry)))
        (is (= (.getAbsolutePath source) (:source-path entry))))
      (finally
        (doseq [file (reverse (file-seq root))] (.delete file))))))


(deftest admitted-token-initialization-survives-runner-close
  ;; Keep the test name for the fixed 34-test close gate. The interpreted
  ;; two-tick initialization route was retired in acb73f61bc. Its replacement
  ;; checks that the current admitted selection evidence survives close,
  ;; alongside the same persisted kernel-example and disposition assertions.
  (binding [cascade-sources/*code-roots*
            ["test/fixtures/library-pins/r7fc6a050" "test/fixtures/library-pins/current"]]
    (let [c (retention-cohort "runner-current-selection-retention")
          decision (token-loop-exercised-decision)
          attempt (try
                    (run-token-feature-card-attempt
                     c decision {:occurrence-bound-task? true})
                    (catch Exception e {:failure (ex-data e) :exception e}))
          failure (or (:exception attempt) (:failure attempt)
                      (get-in attempt [:result :data :failure-kind]))
          result (:result attempt)
          selected (get-in result [:checkpoints :selection :judgment :controller-decision])
          example (:kernel-example result)
          manifest (:close-evidence-manifest result)
          entry (first (filter #(str/ends-with? (:evidence/id %)
                                               "/retained/kernel-example.edn")
                               (:entries manifest)))]
      (is (nil? failure) "authorized current-route Prefix-F selection reaches close without failure")
      (is (some? (#'runner/selected-entry {:decision decision})))
      (is (= :grounded-progress (:outcome result)))
      (is (map? (cohort/closed-execution (:binding c) "attempt-001")))
      (is (= :recorded (:status example)))
      (is (= :grounded-progress (get-in example [:disposition :value])))
      (is (= :unavailable (get-in example [:missingness :observations])))
      (is (= example (edn/read-string (slurp (:source-path entry)))))
      (is (= (:sha256 entry) (digest/sha256 (slurp (:source-path entry)))))
      (let [exercise (get-in selected [:selection-certificate :loop-node-exercise])]
        (is (= :wm/loop-node-exercise-v1 (:schema exercise)))
        (is (= :complete (:status exercise)))
        (is (= (loop-node-exercise/receipt decision) exercise))
        (is (= (:selection-certificate decision)
               (dissoc (:selection-certificate selected) :loop-node-exercise))))
      (is (= (:action decision) (:action selected)))
      (is (some? (#'runner/selected-entry {:decision selected})))
      (is (= (get-in decision [:selection-certificate :precision-family])
             (get-in selected [:selection-certificate :precision-family]))))))

(deftest outer-enactment-pin-survives-selected-entry-and-construction
  (let [decision (token-loop-exercised-decision)
        base {:cascade-id :find-out-before-building
              :cascade-digest "outer-cascade-digest"
              :chosen-class "outer-class"
              :selection {:selected {:target "M-formal-patterns"}}}
        outer (assoc base :enactment
                     {:mode :discovery
                      :outer-cascade-id :find-out-before-building
                      :selection-sha (outer-select/enactment-selection-sha base)})
        ;; The judgement shape the want path passes (run-want-selection):
        ;; the bound entry under :want-execution/entry, selected-entry's
        ;; first branch. The judge's decision no longer selects.
        entry (#'runner/selected-entry
               {:want-execution/entry
                {:action (:action decision)
                 :rank 1
                 :G-efe (:controller-score decision)
                 :controller-score (:controller-score decision)}}
               outer)
        construction (runner/construct-selected-action entry)]
    (is (= (:enactment outer) (:outer-enactment entry)))
    (is (= (:enactment outer) (:outer-enactment construction)))
    (doseq [[changed expected]
            [[(dissoc entry :outer-enactment)
              :outer-selection/enactment-pin-lost]
             [(assoc-in entry [:outer-enactment :mode] :implementation)
              :outer-selection/enactment-pin-altered]]]
      (let [failure (try (runner/construct-selected-action changed)
                         nil
                         (catch clojure.lang.ExceptionInfo e (ex-data e)))]
        (is (= expected (:failure-kind failure)))))))

(deftest feature-card-close-retains-learning-receipt-without-changing-selection
  ;; Canonical runner-source guard stays enabled; owner runs after merge.
  (let [{:keys [root] :as c} (retention-cohort "learning-trial-feature-card")
        frozen (edn/read-string (slurp "test/fixtures/learning-trial/1789964661.edn"))
        ;; Replace only the posterior: the runner needs the law's :applied
        ;; marker to treat this as a cascade selection.
        d (assoc-in (token-loop-exercised-decision)
                    [:selection-law :posterior] (:posterior frozen))
        {:keys [result]}
        (run-token-feature-card-attempt c d)
        token-path (io/file root "test-cohort-exhaustion" (:attempt-id result)
                            "retained" "token-outcome.edn")
        surprise-path (io/file root "test-cohort-exhaustion" (:attempt-id result)
                               "retained" "surprises.edn")
        _ (is (= :complete (:status (loop-node-exercise/receipt d))))
        _ (is (= :grounded-progress (:outcome result)))
        _ (is (= :verified
                 (get-in result [:checkpoints :build :judgment :validation
                                 :reviewer-falsifier-verification :status])))
        _ (is (.exists token-path))
        _ (is (.exists surprise-path))
        ;; The close judgment is the cohort's durable close event; the
        ;; returned :checkpoints map stops at adjudication.
        closed (get-in (cohort/read-edn (io/file root "test-cohort-exhaustion"
                                                 (:attempt-id result) "007-closed.edn"))
                       [:payload :judgment])
        receipt (:learning-trial-receipt closed)
        surprises (cohort/read-edn surprise-path)]
    (is (= (mapv :surprise/id surprises) (:surprise-ids closed)))
    (is (some #(= (.getAbsolutePath surprise-path) (:source-path %))
              (:entries (:close-evidence-manifest result))))
    (is (= :wm/learning-trial-receipt-v2 (:schema receipt)))
    (is (seq (:trials receipt)))
    (is (every? #(and (= :held (:status %)) (false? (:counted? %))) (:trials receipt)))
    (is (= receipt (get-in closed [:token-outcome-comparison :learning-trial-receipt])))
    (is (= (pr-str (:selection-law d))
           (pr-str (get-in result [:checkpoints :selection :judgment :controller-decision :selection-law]))))
    (is (map? (cohort/closed-execution (:binding c) (:attempt-id result))))))

(deftest learning-receipt-missing-one-loop-carrier-is-retained-with-the-gap-recorded
  ;; RED-SUITES-3-O (claude-6, 2026-11-05): until 59a6d5ea8 an unexercised
  ;; required loop node vetoed selection, so nothing was retained. Since then
  ;; it is measured, not a veto (logic-model/correlation.md row 6: absence is
  ;; a typed receipt). The trial still observes the effect of the action that
  ;; ran, so its token outcome is retained; what must hold is that the run
  ;; record says R13 was not exercised.
  (let [{:keys [root] :as cohort} (retention-cohort "learning-trial-unexercised")
        decision (update-in
                  (token-loop-exercised-decision)
                  [:selection-certificate :candidates]
                  (fn [candidates]
                    (mapv #(assoc-in % [:class-emission :model :horizon] 1)
                          candidates)))
        {:keys [result]} (run-token-feature-card-attempt cohort decision)
        retained (io/file root "test-cohort-exhaustion" "attempt-001" "retained")]
    (is (= :incomplete (:status (loop-node-exercise/receipt decision))))
    (let [r (get-in (loop-node-exercise/require-complete! decision)
                    [:selection-certificate :loop-node-exercise])]
      (is (= :refused (get-in r [:by-node :R13 :status]))))
    (is (not= :required-loop-node-unexercised (get-in result [:data :failure-kind])))
    (is (not= :invalid-close-outcome (get-in result [:data :failure-kind])))
    (doseq [name ["token-outcome.edn" "surprises.edn"]]
      (is (.exists (io/file retained name)) name))
    (is (= :refused
           (get-in result [:checkpoints :selection :judgment :controller-decision
                           :selection-certificate :loop-node-exercise
                           :by-node :R13 :status]))
        "the run record carries the unexercised loop node")))

(deftest terminal-projection-prefers-original-typed-failure-over-close-wrapper
  (let [projected (#'runner/run-record-failure
                   {:data {:failure-kind :invalid-close-outcome
                           :failure-stage :close
                           :error "invalid close outcome"
                           :original-failure
                           {:failure-kind :required-loop-node-unexercised
                            :failure-stage :selection}
                           :cause-chain
                           [{:exception-class "clojure.lang.ExceptionInfo"
                             :message "Required loop nodes were not exercised"
                             :data {:failure-kind
                                    :required-loop-node-unexercised
                                    :failure-stage :selection}}]}})]
    (is (= :required-loop-node-unexercised (:kind projected)))
    (is (= :selection (:stage projected)))
    (is (= {:failure-kind :invalid-close-outcome :failure-stage :close}
           (get-in projected [:detail :wrapped-by])))
    (is (= :required-loop-node-unexercised
           (get-in projected [:cause 0 :data :failure-kind])))))

(deftest terminal-projection-retains-fold-findings
  (let [findings [{:policy-hole/index 0
                   :finding :policy-hole-free-missing}
                  {:policy-hole/index 0
                   :finding :policy-hole-why-missing}
                  {:policy-hole/index 0
                   :finding :policy-hole-obligation-id-missing}]
        projected (#'runner/run-record-failure
                   {:data {:failure-kind :fold-output-invalid
                           :failure-stage :construction
                           :error "Construction fold wiring is missing or malformed"
                           :error-data {:outcome :construction-failed
                                        :failure-kind :fold-output-invalid
                                        :fold-findings findings
                                        :failure-stage :construction
                                        :target "M-pattern-posteriors"}}})
        detail (:detail projected)]
    (is (= findings (:fold-findings detail)))
    (is (not (some #{:fold-findings} (:omitted detail))))))

(deftest terminal-projection-bounds-fold-findings
  (let [findings (mapv (fn [index]
                         {:policy-hole/index index
                          :finding :policy-hole-free-missing})
                       (range 33))
        projected (#'runner/run-record-failure
                   {:data {:failure-kind :fold-output-invalid
                           :failure-stage :construction
                           :error "Construction fold wiring is missing or malformed"
                           :error-data {:fold-findings findings}}})]
    (is (= {:omitted :entry-limit}
           (last (get-in projected [:detail :fold-findings]))))))

(deftest terminal-projection-retains-bounded-refusal-causes-with-overflow-artifact
  ;; L1's incomplete menu / no-current-target-reading and L2's close wrapper
  ;; are represented here as synthetic structured causes; their click counts
  ;; are unavailable and are not reconstructed.
  (let [root (.toFile (Files/createTempDirectory "wm-refusal-cause-test-"
                                             (make-array FileAttribute 0)))
        result {:data {:failure-kind :invalid-close-outcome
                       :failure-stage :close
                       :error "synthetic L2 close wrapper"
                       :original-failure
                       {:failure-kind :incomplete-policy-menu-coverage
                        :failure-stage :selection
                        :error-data
                        {:refusals
                         (vec
                          (concat
                           ;; More than the old traversal cap: the late causes
                           ;; must still contribute to exact counts and overflow.
                           (for [n (range 130)]
                             {:target (str "M-earlier-" n)
                              :stage :policy-family
                              :kind :no-policy-family
                              :failure-kind :early-family-refusal})
                           [{:target "M-l1-reading" :stage :policy-family
                             :kind :no-policy-family
                             :failure-kind :no-current-target-reading
                             :failures [{:kind :no-current-target-reading
                                         :reason :no-current-target-reading}]}
                            {:target "M-l1-menu" :stage :policy-family
                             :kind :no-policy-family
                             :failure-kind :incomplete-policy-menu-coverage
                             :failures [{:kind :incomplete-policy-menu-coverage}]}]))}}
                       :error-data
                       {:refusals
                        [{:target "M-l2-close" :stage :selection
                          :kind :required-loop-node-unexercised
                          :failure-kind :required-loop-node-unexercised}]}
                       :cause-chain
                       [{:exception-class "clojure.lang.ExceptionInfo"
                         :message "synthetic L2 close wrapper"
                         :data {:failure-kind :invalid-close-outcome
                                :failure-stage :close}}]}}
        projected (#'runner/run-record-failure
                   result
                   #(#'runner/write-refusal-cause-overflow! root "synthetic" %))
        summary (:causes projected)
        overflow (edn/read-string (slurp (get-in summary [:overflow :path])))
        kinds (set (mapcat (fn [cause]
                             (keep cause [:kind :failure-kind :reason]))
                           (:causes overflow)))]
    (try
      (is (= :incomplete-policy-menu-coverage (:kind projected)))
      (is (= :selection (:stage projected)))
      (is (= {:failure-kind :invalid-close-outcome :failure-stage :close}
             (get-in projected [:detail :wrapped-by])))
      (is (= (:total-count summary)
             (+ (:retained-count summary) (:omitted-count summary))))
      (is (= 2 (:retained-count summary)))
      (is (pos? (:omitted-count summary)))
      (is (.isFile (io/file (get-in summary [:overflow :path]))))
      (is (= (get-in summary [:overflow :path])
             (.getCanonicalPath (io/file root "refusal-causes-synthetic.edn"))))
      (is (re-matches #"tick-run-record-.*\.edn" "tick-run-record-synthetic.edn"))
      (is (not (re-matches #"tick-run-record-.*\.edn"
                           (.getName (io/file (get-in summary [:overflow :path]))))))
      (is (= (:total-count summary) (count (:causes overflow))))
      (is (> (:total-count summary) 130))
      (is (= (get-in summary [:overflow :sha256])
             (#'runner/sha256-bytes
              (Files/readAllBytes (.toPath (io/file (get-in summary [:overflow :path])))))))
      (is (every? kinds [:no-current-target-reading
                          :incomplete-policy-menu-coverage
                          :required-loop-node-unexercised]))
      (finally
        (doseq [file (reverse (file-seq root))] (io/delete-file file true))))))

(deftest terminal-projection-marks-unpersisted-refusal-overflow-absent
  (let [error-data {:refusals [{:kind :first} {:kind :second} {:kind :third}]}
        nil-summary (#'runner/refusal-cause-summary error-data nil nil (constantly nil))
        thrown-summary (#'runner/refusal-cause-summary
                        error-data nil nil
                        (fn [_] (throw (ex-info "overflow write failed" {}))))]
    (is (= {:status :absent :reason :cause-overflow-artifact-not-persisted}
           (:overflow nil-summary)))
    (is (= {:status :absent :reason :cause-overflow-persistence-failed}
           (:overflow thrown-summary)))))

(deftest aligned-example-retention-binds-real-evidence-and-manifest
  (kernel-fixture/with-example
   (fn [{:keys [context expected jobs]}]
     (let [root (.toFile (Files/createTempDirectory "kernel-retention-" (make-array java.nio.file.attribute.FileAttribute 0)))]
       (try
         (let [source (io/file root "task.edn")
               _ (spit source (pr-str (:record context)))
               d-result {:source {:path (.getPath source) :sha256 (digest/sha256 (slurp source))}}
               retained (#'runner/retain-kernel-example! root :cohort "attempt" context d-result expected jobs)
               manifest (#'runner/checkpoint-evidence-manifest
                         {} root :cohort "attempt" token-fixture/target
                         {:kernel-example-entry (:entry retained)})
               entry (first (:entries manifest))
               receipt (:receipt retained)]
           (is (= :recorded (:status receipt)))
           (is (= :admitted (get-in receipt [:observation-projection :status])))
           (is (= "cohort/attempt/retained/kernel-example.edn" (:evidence/id entry)))
           (is (= receipt (edn/read-string (slurp (:source-path entry)))))
           (is (= (:sha256 entry) (digest/sha256 (slurp (:source-path entry)))))
           (spit source "{}")
           (is (= :evidence-digest-mismatch
                  (:kernel-example/refusal
                   (try (#'runner/retain-kernel-example! root :cohort "attempt" context d-result expected jobs)
                        (catch clojure.lang.ExceptionInfo e (ex-data e)))))))
         (finally (doseq [file (reverse (file-seq root))] (io/delete-file file true))))))))

(deftest signed-attempt-learning-is-retained-and-deduplicated-before-close
  (attempt-fixture/with-trial
   (fn [{:keys [source-record comparison occurrence route expected read-job]} ledger-root]
     (let [root (io/file ledger-root "attempts")
           source (io/file ledger-root "d-task.edn")
           _ (io/make-parents source)
           _ (spit source (pr-str source-record))
           d-result {:source {:path (.getPath source) :sha256 (digest/sha256 (slurp source))}}
           context {:occurrence occurrence :route route :expected expected :read-job read-job
                    :ledger-root ledger-root}
           retain #(-> (#'runner/retain-token-outcome!
                        (.getPath root) :cohort "attempt" (:prediction comparison) d-result
                        (:artifact-sha comparison) context) :receipt :learning-trial-receipt)
           receipt (retain)
           file (io/file root "cohort/attempt/retained/token-outcome.edn")
           retained (edn/read-string (slurp file))
           ledger-bytes (slurp (io/file ledger-root "attempts.edn"))]
       (is (= receipt (:learning-trial-receipt retained)))
       (is (= 2 (count (:trials receipt))))
       (is (every? #(and (= :admitted-at-attempt-grain (:status %)) (:counted? %)) (:trials receipt)))
       (is (every? #(= :duplicate-replay (:reason %)) (:trials (retain))))
       (is (= ledger-bytes (slurp (io/file ledger-root "attempts.edn"))))))))

(deftest grounded-close-retains-parameter-novelty-selection-receipt
  ;; Runner source-authority guard stays enabled; owner runs on canonical main.
  (let [{:keys [root] :as c} (retention-cohort "parameter-novelty")
        original-ranked (novelty-fixture/frozen-ranked "1789964661")
        ranked (mapv runner-fixture/with-loop-exercise-evidence original-ranked)
        select! runner-fixture/select-with-prefix-history
        d (with-token-fixture-carry
           (select! ranked {:beta 1 :cascade-habit-path (str (io/file root "habit.edn"))
                            :novelty-inputs novelty-fixture/inputs}))
        {:keys [result]}
        (with-redefs [brief/default-root (str (io/file root "morning-brief"))]
          (run-token-feature-card-attempt c d))
        attempt-dir (io/file root "test-cohort-exhaustion" (:attempt-id result))
        selection (get-in (cohort/read-edn (io/file attempt-dir "002-selection.edn"))
                          [:payload :judgment :controller-decision])
        closed (get-in (cohort/read-edn (io/file attempt-dir "007-closed.edn")) [:payload :judgment])]
    (is (= :grounded-progress (:outcome result)))
    (is (= :complete (:status (loop-node-exercise/receipt d))))
    (is (= (mapv #(dissoc % :f) (mapv :certificate original-ranked))
           (mapv #(dissoc % :f) (mapv :certificate ranked))))
    (is (map? closed))
    (is (= 3 (count (get-in selection [:selection-certificate :parameter-novelty]))))
    (is (= (get-in d [:selection-certificate :parameter-novelty])
           (get-in selection [:selection-certificate :parameter-novelty])))
    (is (= (pr-str (:selection-law d)) (pr-str (:selection-law selection))))))

(deftest surprise-retention-enters-the-real-close-manifest
  (kernel-fixture/with-example
   (fn [{:keys [context expected jobs]}]
     (let [root (.toFile (java.nio.file.Files/createTempDirectory
                         "surprise-retention" (make-array java.nio.file.attribute.FileAttribute 0)))
           source (io/file root "d-task.edn")
           record (:record context)
           declared-at (str (.minusSeconds (java.time.Instant/parse (:observed-at record)) 1))]
       (try
         (spit source (pr-str record))
         (let [retained (#'runner/retain-token-outcome!
                         (.getPath root) :cohort "attempt" (:prediction context)
                         {:source {:path (.getPath source) :sha256 (digest/sha256 (slurp source))}}
                         (:artifact-sha context)
                         {:occurrence (:occurrence context) :selection-recorded-at declared-at
                          :route (:route record) :expected expected :read-job jobs
                          :ledger-root (.getPath (io/file root "ledger"))})
               manifest (#'runner/checkpoint-evidence-manifest
                         {} root :cohort "attempt" token-fixture/target
                         {:surprise-entry (:surprise-entry retained)})
               entry (first (:entries manifest))
               rows (edn/read-string (slurp (:source-path entry)))]
           (is (= 1 (count rows)))
           (is (= rows (:surprises retained)))
           (is (= :B-effect (:model-part (first rows))))
           (is (= declared-at (get-in rows [0 :expectation :declared-at])))
           (is (= (:observed-at record) (get-in rows [0 :observation :observed-at])))
           (is (= "cohort/attempt/retained/surprises.edn" (:evidence/id entry)))
           (is (= (:sha256 entry) (digest/sha256 (slurp (:source-path entry))))))
         (finally (doseq [f (reverse (file-seq root))] (io/delete-file f true))))))))

(deftest feature-card-selection-retains-record-only-focus
  ;; Passing grounded fixture; keep the canonical runner source guard enabled.
  (let [{:keys [root] :as c} (retention-cohort "focus-receipt-feature-card")
        d (focus-receipt/attach
           (token-loop-exercised-decision)
           (focus-receipt/read-inputs) {:as-of "2026-09-21T18:00:00Z"})
        {:keys [result]}
        (run-token-feature-card-attempt c d)
        selected (get-in result [:checkpoints :selection :judgment :controller-decision])]
    (is (= :grounded-progress (:outcome result)))
    (is (= :complete (:status (loop-node-exercise/receipt d))))
    (is (= (:action d) (get-in d [:selection-certificate :candidates 0 :id])))
    (is (map? (cohort/closed-execution (:binding c) (:attempt-id result))))
    (is (= (get-in d [:selection-certificate :focus-receipt])
           (get-in selected [:selection-certificate :focus-receipt])))
    (is (= (pr-str (:selection-law d)) (pr-str (:selection-law selected))))))

(deftest run-ending-receipt-enters-manifest
  (let [root (.toFile (Files/createTempDirectory "run-ending-retention-"
                                                 (make-array FileAttribute 0)))]
    (try
      (let [retained (#'runner/retain-run-ending!
                      root :cohort "attempt"
                      {:close {:outcome :incomplete :grounded? false
                               :artifact-only? false :failure-kind :typed-stop}})
            manifest (#'runner/checkpoint-evidence-manifest
                      {} root :cohort "attempt" "target"
                      {:run-ending-entry (:entry retained)})
            entry (first (:entries manifest))]
        (is (= :stop-the-line (get-in retained [:receipt :class])))
        (is (= "cohort/attempt/retained/run-ending-classification.edn"
               (:evidence/id entry)))
        (is (= (:receipt retained) (edn/read-string (slurp (:source-path entry)))))
        (is (= (:sha256 entry) (digest/sha256 (slurp (:source-path entry)))))
        (is (= 1 (count (:entries manifest)))))
      (finally (doseq [f (reverse (file-seq root))] (io/delete-file f true))))))

(deftest feature-card-close-retains-verifiable-run-ending-receipt
  ;; Canonical runner-source guard blocks this in a worktree; owner runs on main.
  (let [{:keys [root] :as c} (retention-cohort "run-ending-feature-card")
        d (focus-receipt/attach
           (token-loop-exercised-decision)
           (focus-receipt/read-inputs) {:as-of "2026-09-21T18:00:00Z"})
        {:keys [result]}
        (run-token-feature-card-attempt c d {:real-mission? true})
        close-file (io/file root "test-cohort-exhaustion" (:attempt-id result) "007-closed.edn")
        close (cohort/read-edn close-file)
        receipt (get-in close [:payload :judgment :run-ending-classification])
        entry (first (filter #(str/ends-with? (:evidence/id %)
                                              "/retained/run-ending-classification.edn")
                             (get-in close [:payload :close-evidence-manifest :entries])))]
    (is (= :grounded-progress (:outcome result)))
    (is (= :wm/run-ending-classification-receipt-v1 (:schema receipt)))
    (is (run-ending/verify-close close receipt))
    (is (= receipt (edn/read-string (slurp (:source-path entry)))))
    (is (= (:sha256 entry) (digest/sha256 (slurp (:source-path entry)))))))

(deftest feature-card-missing-measurements-reaches-reviewer-falsifier
  (let [c (retention-cohort "run-ending-wrong-token")
        d (token-loop-exercised-decision)
        production-artifact-tokens d-task/artifact-tokens
        reads (atom 0)
        {:keys [result]}
        (with-redefs [d-task/artifact-tokens
                      (fn [& args]
                        ;; Baseline capture and its close-time verification
                        ;; read the real pre-author revision.  Only the
                        ;; post-build measurement is absent in this fixture.
                        ;; Keyed on call order because in the token fixture
                        ;; the pre-author revision and the authored commit are
                        ;; the same sha (keying on revision empties the
                        ;; baseline too: claude-6, 2026-11-05). If the runner
                        ;; adds a read before the falsifier this goes stale,
                        ;; and the read-count assertion below says so.
                        (if (<= (swap! reads inc) 2)
                          (apply production-artifact-tokens args)
                          []))]
          (run-token-feature-card-attempt c d {:real-mission? true}))]
    (is (< 2 @reads) "the post-build measurement was read and came back empty")
    (is (= :build-failed (:outcome result)))
    (is (= :reviewer-falsifier-failed (get-in result [:data :failure-kind])))
    (is (= :reviewer-wait (get-in result [:data :failure-stage])))
    (is (= :complete (:status (loop-node-exercise/receipt d))))))

(deftest author-deposit-contract-forbids-unregistered-record-schemas
  (let [text (#'runner/evidence-deposit-instruction
              :author "/evidence" "wm-author" "wm-reviewer" false)]
    (is (str/includes? text "Only the schemas named below are accepted"))
    (is (str/includes? text "Do not invent a run-record"))
    (is (str/includes? text
                       "stdout/stderr companion bytes referenced by a :wm/limb-receipt-v1"))
    (is (str/includes? text
                       ":limb MUST be a keyword naming the checked limb"))
    (is (str/includes? text
                       "only :stdout-file and :stderr-file are optional"))
    (is (str/includes? text
                       "No other keys are accepted"))))

(deftest reviewer-standing-contract-is-the-close-validator-contract
  ;; Run 2026-09-21-1790033693 lost a grounded change because the reviewer
  ;; prompt listed keys but not the shape the close validates. Pin the prompt
  ;; to the validator: fill the template's placeholders and validate it.
  (let [target "M-aif-policy-conditioned-eig"
        text (#'runner/evidence-deposit-instruction
              :reviewer "/tmp/evidence" "wm-author" "wm-reviewer" false target)
        contract (limb-evidence/standing-decision-contract
                  target "wm-reviewer" "wm-author")]
    (is (str/includes? text (pr-str (:validator contract))))
    (doseq [required (:required (:response contract))]
      (is (str/includes? text (str required))))
    (is (= 80 (get-in contract [:response :constraints
                                :explanation-min-characters])))))

(deftest dispatch-carries-current-run-harness
  (doseq [id ["run-one" nil " "]]
    (let [sent (atom nil)
          ledger (atom {:order [] :jobs {}})]
      (with-redefs-fn {#'runner/post-json! (fn [_ payload] (reset! sent payload) {})}
        #(runner/dispatch! {:agency-base "http://agency" :run-id id
                            :click-id "click-one"
                            :registered-run/job-ledger ledger}
                           "seat" "wm-full-loop" "mission" "no-op"))
      (if (= id "run-one")
        (is (= {:kind :war-machine :basis :producer-context
                :execution-id id :source-ref "click-one"} (:harness @sent)))
        (do (is (= :unknown (get-in @sent [:harness :kind])))
            (is (string? (get-in @sent [:harness :reason])))
            (is (not (contains? (:harness @sent) :execution-id))))))))
(deftest lifecycle-census-is-retained-without-replacing-operational-stop-lines
  (let [cohort (retention-cohort "lifecycle-qualified-reporting")
        store-opts (hermetic/runner-repair-options)
        root (:repair-root store-opts)
        write! (fn [bucket record]
                 (let [file (io/file root bucket (str (:repair/id record) ".edn"))]
                   (io/make-parents file)
                   (spit file (pr-str record))))
        finding (fn [id repair-class]
                  {:repair/id id :repair/schema-version 3 :repair/status :open
                   :repair/class repair-class :attempt-id (str "attempt-" id)
                   :opened-at "2026-10-19T00:00:00Z"})]
    ;; The canonical reader, not a fabricated census, must classify all 60.
    (doseq [n (range 20)]
      (let [id (format "closed-%02d" n)]
        (write! "findings" (finding id :machine-failure))
        (write! "resolutions" {:repair/id id :repair/status :resolved})))
    (doseq [n (range 20)]
      (let [id (format "awaiting-%02d" n)]
        (write! "findings" (finding id :machine-failure))
        (write! "implementations" {:repair/id id
                                     :repair/status :awaiting-validation})))
    (doseq [n (range 20)]
      (let [id (format "environment-%02d" n)]
        (write! "findings" (finding id :environmental-hold))))
    (let [returned (atom nil)
          real-run-want-selection runner/run-want-selection
          {:keys [result]}
          (with-redefs-fn {#'runner/refuse-on-runner-source-drift!
                            (constantly {:runner/source-check :fixture-current})
                            #'runner/run-want-selection
                            (fn [& args]
                              (let [r (apply real-run-want-selection args)]
                                (reset! returned (get-in r [:judgement :decision]))
                                r))}
            #(run-token-feature-card-attempt
              cohort (token-loop-exercised-decision)
              {:real-mission? true
               :runner-options
               (merge store-opts
                      {:repair-open-fn (constantly [])
                       :repair-lifecycle-fn (partial repair/lifecycle-census root)})}))
          census (get-in result [:checkpoints :selection :judgment
                                 :repair-lifecycle-census])]
      ;; Reporting cannot turn an empty operational stop-line input into a
      ;; repair route. Until a04b157d25 the judge abstained here (:no-selection);
      ;; then the caller supplied the decision. On the want path no caller
      ;; supplies an action, so the claim is that the action the want path
      ;; selected (captured at run-want-selection) is what ran, and that it is
      ;; not a repair action.
      (is (= :grounded-progress (:outcome result)))
      (is (not (contains? #{:repair-machine-failure :revalidate-historical-repair}
                          (get-in result [:checkpoints :selection :judgment
                                          :selected-action :type]))))
      (is (map? @returned) "the want path returned a decision")
      (is (= (select-keys (:action @returned) [:id :target])
             (select-keys (get-in result [:checkpoints :selection :judgment
                                          :selected-action])
                          [:id :target])))
      (is (= {:count 0 :ids []}
             (get-in result [:checkpoints :selection :judgment :open-stop-lines])))
      (is (= :wm/repair-obligation-lifecycle-census-v1 (:schema census)))
      (is (= 60 (:finding-count census)))
      (is (= 0 (get-in census [:actionable-open :count])))
      (is (= 20 (get-in census [:awaiting-validation :count])))
      (is (= 20 (get-in census [:environmental-hold :count])))
      (is (= 20 (get-in census [:closed :count])))
      (is (:reconciled? census)))))

(deftest terminal-publication-types-retracted-injury-sinks-without-writing
  ;; 2026-12-20 retraction: terminal publication preserves the old sink names
  ;; as typed observations, but canonical runs no longer deposit or ingest
  ;; retained injuries.
  (let [injury-root (.getPath
                     (.toFile
                      (Files/createTempDirectory
                       "wm-isolation-injury-test-" (make-array FileAttribute 0))))
        ledger-path (str (io/file injury-root "ledger.edn"))
        record-dir (.getPath
                    (.toFile
                     (Files/createTempDirectory
                      "wm-isolation-record-test-" (make-array FileAttribute 0))))
        stop-action {:type :repair-machine-failure
                     :target "repair-attempt-001"
                     :repair-obligation {:repair/id "repair-attempt-001"}}
        stop-result
        {:attempt-id "attempt-isolation" :outcome :incomplete
         :checkpoints {:selection {:judgment {:selected-action stop-action}}}
         :wm/route (#'runner/packet-run-route
                    {:selected-action stop-action} {} :incomplete nil
                    {:selected-action stop-action
                     :requested-pin {:status :authenticated-not-enacted
                                     :identity {:series-id "run4-iso-v1"
                                                :trial-id "M-isolation"
                                                :path "runs/iso/task-pin.edn"
                                                :sha256 (apply str (repeat 64 "a"))}}})
         :data {:failure-kind :machine-repair-lacks-grounded-review-evidence
                :failure-stage :stop-line-resolution}}
        prod-injuries-before (hermetic/production-file-set
                              hermetic/production-meta-injury-root)
        prod-ledger-before (hermetic/production-file-set
                            hermetic/production-meta-injury-ledger-path)
        prod-transaction-before (hermetic/production-file-set
                                 hermetic/production-meta-injury-transaction-path)
        result (with-redefs-fn {#'runner/run-opportunity-core! (fn [_] stop-result)}
                 #(runner/run-opportunity!
                   {:run-id "isolation" :click-id "click-isolation"
                    :run-record-dir record-dir
                    :meta-injury-root injury-root
                    :meta-injury-ledger-path ledger-path}))
        sinks (get-in result [:terminal-publication :receipt :sinks])
        by-sink (into {} (map (juxt :sink identity)) sinks)]
    (is (= :present (:run-record-status result)))
    (doseq [sink [:meta-injury-deposit :meta-terminal-injury-ingest]]
      (is (= :not-attempted (get-in by-sink [sink :status])))
      (is (= :retained-injury-machinery-retracted
             (get-in by-sink [sink :reason]))))
    (is (not (.exists (io/file ledger-path))))
    (is (empty? (hermetic/production-file-set injury-root)))
    (is (= prod-injuries-before
           (hermetic/production-file-set hermetic/production-meta-injury-root))
        "production deposit root untouched")
    (is (= prod-ledger-before
           (hermetic/production-file-set hermetic/production-meta-injury-ledger-path))
        "production sealed ledger byte-for-byte untouched")
    (is (= prod-transaction-before
           (hermetic/production-file-set
            hermetic/production-meta-injury-transaction-path))
        "production transaction file untouched")))
(deftest author-want-report-produces-source-pinned-blockers
  (let [text (str "FULL_LOOP_FEATURE_CARD: {:built \"x\"}\n"
                  "FULL_LOOP_WANT: {:want [\"M-x\" \"W-reached\"] :status :reached "
                  ":demo {:command \"bb check\" :observation \"PASS\"}}\n"
                  "FULL_LOOP_WANT: {:want [\"M-x\" \"W-blocked\"] :status :blocked "
                  ":kind :missing-corpus :source {:path \"/tmp/corpus.edn\" :sha256 \"abc\"}}\n")
        rows (runner/parse-author-want-report text)]
    (is (= [:reached :blocked] (mapv :status rows)))
    (is (= ["M-x" "W-blocked"] (:want (second rows))))
    (is (= :missing-corpus (:kind (second rows))))
    (is (empty? (runner/author-want-report-errors
                 {:target "M-x" :want ["W-reached" "W-blocked"]} text)))
    (is (= :author-want-census-mismatch
           (-> (runner/author-want-report-errors
                {:target "M-x" :want ["W-reached" "W-missing"]} text)
               first :kind)))
    (let [reached ["M-x" "W-reached"]
          blocked ["M-x" "W-blocked"]
          locator {:class :C8 :repo "futon2" :path "check"}
          source-path "test/futon2/aif/full_loop_runner_test.clj"
          source {:path source-path
                  :sha256 (futon2.aif.meta-field-observation/sha256
                           (.getBytes (slurp source-path) "UTF-8"))}
          parsed-blocker (-> (second rows)
                             (select-keys [:kind])
                             (assoc :token blocked :source source))
          receipt (selected-want-outcome/receipt
                   {:selected-action
                    {:target "M-x" :want [reached blocked]
                     :observation-locators {reached locator blocked locator}}
                    :token-comparison
                    {:status :compared :prediction {:initial-belief {#{} 1}}
                     :tokens
                     [{:token reached :observed true
                       :measurement {:declared-locator locator
                                     :after-locator (assoc locator :sha "commit")
                                     :result {:evidence {:resolved-sha "commit"}}}}
                      {:token blocked :observed false
                       :measurement {:declared-locator locator
                                     :after-locator (assoc locator :sha "commit")
                                     :result {:evidence {:resolved-sha "commit"}}}}]}
                    :blockers [parsed-blocker]})]
      (is (= [reached] (get-in receipt [:by-class :reached])))
      (is (= [blocked] (get-in receipt [:by-class :blocked]))))))

(deftest author-and-reviewer-prompts-require-complete-want-census
  (let [opts {:author "author" :reviewer "reviewer"
              :target-repository "/repo" :target-repository-head "base"
              :repository-plan {:allowed []}}
        author (#'runner/author-prompt opts "M-x" {:id "M-x"} {} [])
        reviewer (#'runner/reviewer-prompt
                  {:author "author" :reviewer "reviewer"}
                  "M-x" {} "/repo" "commit"
                  {:job-id "job" :state "done" :result-summary "done"} [])]
    (is (str/includes? author "Continue autonomously until each selected want"))
    (is (str/includes? author "FULL_LOOP_WANT:"))
    (is (str/includes? author "target/mission owner supplies"))
    (is (str/includes? author ":target-has-no-mechanical-acceptance-declaration"))
    (is (not (str/includes? author "choose a bounded implementation parcel")))
    (is (str/includes? reviewer "SELECTED WANT CENSUS"))
    (is (str/includes? reviewer "complete author response"))))
