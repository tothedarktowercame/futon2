(ns futon2.aif.wm.q6-repeat-after-refusal-test
  "Requirements Q6 on the production reading-family route: when the previous
  started run in the run stream closed refused and its selection-input
  digest equals this run's, the previous structural reading-policy key is
  removed before the one G selector. The previous run is found by recorded
  start instant, the identity compared is the structural key, and the
  exporter reads only the run's own sealed :q6 carrier.

  Since 4b34a46ec (PC-R2') the runner click no longer carries the judge:
  its selection is the outer selection plus want-execution/after-selection
  and its sealed Q6 terminal is a typed want absence (shot 5, S1 part 3i;
  pinned in want-click-seals-a-typed-q6-absence). The Q6 guard itself is
  unchanged and lives in the reading-family decision under
  previous-run/*predecessor*; the deftests walk that path over sealed
  predecessor streams built with the same previous-run/start!/close! calls
  the runner used to make."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runtime]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.learning-trial-ledger :as ledger]
            [futon2.aif.previous-run :as previous-run]
            [futon2.test-support.class-history :as class-history]
            [futon2.test-support.reading-route :as route]
            [futon2.test-support.runner-fixture :as fixture]
            [futon2.test-support.want-selection :as want-selection]
            [wm-run-facts :as facts]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces
              ;; Class A-hist (a8a4caec6/bfcb2484b): class F reads the
              ;; reading-policy class-history index from the data root's
              ;; wm-runs, empty under the hermetic test root, so every policy
              ;; refused :class-free-energy-unavailable and route/decide
              ;; abstained. Reuse the three CONSTRUCTED retained run records
              ;; E-kimi-task-640 built for this same reading
              ;; [["p/a" "p/c"] "p/b"] (one per reading policy, each ended
              ;; :focused); see test/fixtures/reading-model-contracts/.
              (partial class-history/with-class-history
                       ["test/fixtures/reading-model-contracts/tick-run-record-2026-12-10-class-history-fixture-ab.edn"
                        "test/fixtures/reading-model-contracts/tick-run-record-2026-12-10-class-history-fixture-cb.edn"
                        "test/fixtures/reading-model-contracts/tick-run-record-2026-12-10-class-history-fixture-acb.edn"]))
(use-fixtures :each
  (fn [run]
    (binding [runner/*wm-status-reporting?* false]
      (route/with-empty-learning-ledger run))))

(def snap {:open-missions #{route/target} :open-excursions #{} :open-tickets #{}
           :patterns #{"p/a" "p/b" "p/c"} :seats #{"zai-5"} :library-pattern-count 3})

(defn- click!
  "One want click over run-record DIR (4b34a46ec): the click holds a want
  selection through the harness's fixed want inputs, so it does not abstain
  at :no-outer-selection. Used by want-click-seals-a-typed-q6-absence,
  which pins what a want click's Q6 terminal is; the Q6 guard itself is
  pinned at decision level by the other deftests."
  [dir]
  (let [result (want-selection/with-want-inputs
                (fn []
                  (runner/run-opportunity!
                   (want-selection/opts
                    (merge (fixture/isolated-runner-opts)
                           {:run-record-dir (str dir)
                            :repair-system-record-fn (fn [m] {:repair/id "repair-test"
                                                              :repair/class (:repair-class m)})
                            :dispatch-fn (fn [& _] (throw (ex-info "Unexpected dispatch" {})))})))))
        record (edn/read-string {:default tagged-literal} (slurp (:run-record result)))]
    {:result result :record record}))

(defn- lean-q6
  "Requirements.Q6 over exported facts: :nr when any field is not
  recomputable, else the implication's truth value."
  [f]
  (if (some #(and (map? %) (contains? % "not-recomputable")) (vals f))
    :nr
    (or (not (and (= "refused" (f "previousOutcome"))
                  (= (f "previousInputDigest") (f "currentInputDigest"))))
        (not= (f "previousChoice") (f "currentChoice")))))

;; -- the predecessor, built from a real stream ---------------------------------

(defn- decision [fx] (:decision (route/decide fx)))

(defn- closed-stream!
  "DIR's stream holding runs [id started-at terminal-opts] each started and
  closed, in the order given."
  [dir runs]
  (doseq [[id at t] runs]
    (previous-run/start! dir id at)
    (when t
      (previous-run/close! dir (previous-run/terminal (merge {:run-id id :started-at at} t))
                           (str "tick-run-record-" id ".edn"))))
  dir)

(defn- decide-after [fx predecessor]
  (binding [previous-run/*predecessor* predecessor]
    (route/decide fx)))

(defn- carrier-of [result] (get-in result [:decision :selection-certificate :q6]))

(deftest repeat-after-refusal-on-same-inputs-selects-a-distinct-policy
  ;; 4089b46f3 excludes retractions from canonical families; Q6 needs this
  ;; co-cited reading's three policies so forbidding one leaves a choice.
  ;;
  ;; Restated (4b34a46ec, PC-R2'): the click no longer carries the judge —
  ;; its selection is the outer selection plus want-execution/after-selection,
  ;; and its sealed Q6 terminal is the typed want absence pinned in
  ;; want-click-seals-a-typed-q6-absence below. The Q6 guard itself is
  ;; unchanged and lives where it always was computed: the reading-family
  ;; decision under previous-run/*predecessor*, over a sealed run stream.
  ;; This deftest now walks that path directly: run one's decision and
  ;; sealed terminal, then run two's decision after the predecessor, then
  ;; the exporter over a record carrying the same two carriers the runner
  ;; used to seal.
  (let [fx (route/fixture [["p/a" "p/c"] "p/b"])
        dir (route/temp-dir "q6-stream-")
        one-decision (decision fx)
        k1 (get-in (previous-run/choice one-decision) [:policy-key])
        ;; since f36d6c1ac a selected cascade is held in the open enactment
        ;; phase rather than refused for owed execution semantics; the close
        ;; is still a refusal, which is all Q6 reads
        one-terminal (previous-run/terminal
                      {:run-id "one" :started-at "2026-10-15T10:00:00Z"
                       :decision one-decision
                       :downstream {:kind :reading-policy-execution-semantics-owed}})
        _ (previous-run/start! dir "one" "2026-10-15T10:00:00Z")
        _ (previous-run/close! dir one-terminal "tick-run-record-one.edn")
        empty-pred (previous-run/predecessor (route/temp-dir "q6-none-")
                                             "one" "2026-10-15T10:00:00Z")
        one-q6 (get-in (:decision (decide-after fx empty-pred))
                       [:selection-certificate :q6])
        one-record {:run/id "one" :q6 {:predecessor empty-pred :terminal one-terminal}}
        two-pred (previous-run/predecessor dir "two" "2026-10-15T11:00:00Z")
        two-decision (:decision (decide-after fx two-pred))
        two-q6 (get-in two-decision [:selection-certificate :q6])
        two-terminal (previous-run/terminal
                      {:run-id "two" :started-at "2026-10-15T11:00:00Z"
                       :decision two-decision
                       :downstream {:kind :reading-policy-execution-semantics-owed}})
        two-record {:run/id "two" :q6 {:predecessor two-pred :terminal two-terminal}}]
    (testing "run one: no earlier run, nothing excluded, refused after selection"
      (is (= [:not-recomputable :no-earlier-started-run] ((juxt :status :reason) one-q6)))
      (is (= {:status :present :outcome :refused :kind :reading-policy-execution-semantics-owed}
             (:outcome one-terminal)))
      (is (previous-run/reading-key? k1))
      (is (= :nr (lean-q6 (facts/q6-facts one-record)))))
    (testing "run two: the predecessor is run one, read from the sealed stream"
      (is (= "one" (:previous-run/id two-pred)))
      (is (= one-terminal (:previous two-pred))))
    (testing "the same inputs: exactly run one's key is removed before the one selector"
      (is (= (:input-digest one-terminal) (:input-digest two-q6)))
      (is (= :forbidden (:status two-q6)))
      (is (= [k1] (:forbidden-keys two-q6)))
      (is (= 3 (:menu two-q6)))
      (is (previous-run/reading-key? (get-in (previous-run/choice two-decision) [:policy-key])))
      (is (not= k1 (get-in (previous-run/choice two-decision) [:policy-key])))
      (is (some #(= k1 (get-in % [:id :policy-key]))
                (get-in two-decision [:selection-certificate :candidates]))
          "the refused policy stays compared; it is not chosen"))
    (testing "the exporter reads the carrier and Q6 holds"
      (let [f (facts/q6-facts two-record)]
        (is (= "refused" (f "previousOutcome")))
        (is (= (f "previousInputDigest") (f "currentInputDigest")))
        (is (= true (lean-q6 f)))))))

(deftest only-candidate-refuses-typed-until-inputs-change
  ;; Restated as in repeat-after-refusal-... (4b34a46ec): decision-level
  ;; walk over a sealed stream, the same pins at the layer Q6 lives.
  (let [fx (route/fixture ["p/a"])
        dir (route/temp-dir "q6-stream-")
        one-decision (decision fx)
        k1 (get-in (previous-run/choice one-decision) [:policy-key])
        dir (closed-stream! dir [["one" "2026-10-15T10:00:00Z"
                                  {:decision one-decision
                                   :downstream {:kind :reading-policy-execution-semantics-owed}}]])
        one-terminal (:previous (previous-run/predecessor dir "two" "2026-10-15T11:00:00Z"))
        two-pred (previous-run/predecessor dir "two" "2026-10-15T11:00:00Z")
        two-decision (:decision (decide-after fx two-pred))
        two-terminal (previous-run/terminal
                      {:run-id "two" :started-at "2026-10-15T11:00:00Z"
                       :decision two-decision})
        _ (previous-run/start! dir "two" "2026-10-15T11:00:00Z")
        _ (previous-run/close! dir two-terminal "tick-run-record-two.edn")
        three-pred (previous-run/predecessor dir "three" "2026-10-15T12:00:00Z")
        three-decision (:decision (decide-after fx three-pred))
        three-terminal (previous-run/terminal
                        {:run-id "three" :started-at "2026-10-15T12:00:00Z"
                         :decision three-decision})
        _ (previous-run/start! dir "three" "2026-10-15T12:00:00Z")
        _ (previous-run/close! dir three-terminal "tick-run-record-three.edn")]
    (is (previous-run/reading-key? k1))
    (testing "the one policy was refused on the same inputs: no selection"
      (is (= :abstained (:status two-decision)))
      (is (= :repeat-choice-after-refusal (get-in two-decision [:refusals 0 :kind])))
      (is (= {:condition :selection-inputs-change
              :input-digest (:input-digest one-terminal)
              :excluded-key k1}
             (get-in two-decision [:refusals 0 :rearm])))
      (is (= {:status :absent :reason :chose-nothing}
             (:choice two-terminal)))
      (is (= :refused (get-in two-terminal [:outcome :outcome]))))
    (testing "the refusal holds on the next run while the inputs are unchanged"
      (is (= [:refused :repeat-refusal-rearm-not-met]
             ((juxt :status :reason)
              (get-in three-decision [:selection-certificate :q6])))))
    (testing "changed inputs re-arm selection of the same policy"
      (let [four-pred (previous-run/predecessor dir "four" "2026-10-15T13:00:00Z")
            four-decision (:decision
                           (with-redefs [ledger/pattern-theta
                                         (fn [_] {:status :recorded-trials :theta 13/16 :trials-count 7
                                                  :successes 6 :identities [] :targets [route/target]})]
                             (decide-after fx four-pred)))
            four-q6 (get-in four-decision [:selection-certificate :q6])]
        ;; run three chose nothing, so Q6 itself has no previous choice to
        ;; compare: not recomputable, and nothing is excluded
        (is (= [:not-recomputable :previous-choice-absent nil]
               ((juxt :status :reason :forbidden-keys) four-q6)))
        (is (= k1 (get-in (previous-run/choice four-decision) [:policy-key])))))))

(deftest changed-inputs-allow-the-same-policy
  ;; Restated as in repeat-after-refusal-... (4b34a46ec): decision-level
  ;; walk over a sealed stream, the same pins at the layer Q6 lives.
  (let [fx (route/fixture [["p/a" "p/c"] "p/b"])
        dir (route/temp-dir "q6-stream-")
        one-decision (decision fx)
        dir (closed-stream! dir [["one" "2026-10-15T10:00:00Z"
                                  {:decision one-decision
                                   :downstream {:kind :reading-policy-execution-semantics-owed}}]])
        one-terminal (:previous (previous-run/predecessor dir "two" "2026-10-15T11:00:00Z"))
        two-pred (previous-run/predecessor dir "two" "2026-10-15T11:00:00Z")
        two-decision (:decision
                      (with-redefs [ledger/pattern-theta
                                    (fn [_] {:status :recorded-trials :theta 13/16 :trials-count 7
                                             :successes 6 :identities [] :targets [route/target]})]
                        (decide-after fx two-pred)))
        two-q6 (get-in two-decision [:selection-certificate :q6])
        two-terminal (previous-run/terminal
                      {:run-id "two" :started-at "2026-10-15T11:00:00Z"
                       :decision two-decision :outcome :changed})
        two-record {:run/id "two" :q6 {:predecessor two-pred :terminal two-terminal}}]
    (is (not= (:input-digest one-terminal) (:input-digest two-q6)))
    (is (= [:not-triggered :selection-inputs-changed nil]
           ((juxt :status :reason :forbidden-keys) two-q6)))
    (is (= true (lean-q6 (facts/q6-facts two-record))))))

(deftest same-day-runs-are-ordered-by-recorded-start-not-by-name
  (let [fx (route/fixture [["p/a" "p/c"] "p/b"])
        d (decision fx)
        refused {:decision d :downstream {:kind :reading-policy-execution-semantics-owed}}
        ok {:decision d :outcome :grounded-change}
        ;; ids sort opposite to their start instants
        dir (closed-stream! (route/temp-dir "q6-order-")
                            [["2026-10-15-ffff" "2026-10-15T10:00:00Z" refused]
                             ["2026-10-15-0000" "2026-10-15T11:00:00Z" ok]
                             ["2026-10-15-8888" "2026-10-15T13:00:00Z" refused]])
        p (previous-run/predecessor dir "2026-10-15-cccc" "2026-10-15T12:00:00Z")]
    (is (= :present (:status p)))
    (is (= "2026-10-15-0000" (:previous-run/id p))
        "the latest start before this run's, not the name that sorts last")
    (is (= :changed (get-in p [:previous :outcome :outcome])) "its own close")
    (let [q6 (get-in (decide-after fx p) [:decision :selection-certificate :q6])]
      (testing "the refusal at 10:00 outlives the run at 11:00 that was not refused,
                on the same inputs; the refusal at 13:00 is after this run"
        (is (= ["2026-10-15-ffff"] (mapv :run-id (:refusal-history q6))))
        (is (= ["2026-10-15-ffff"] (:forbidden-runs q6)))))))

(deftest absent-unreadable-and-tampered-predecessors-never-certify
  (let [fx (route/fixture [["p/a" "p/c"] "p/b"])
        d (decision fx)
        refused {:decision d :downstream {:kind :reading-policy-execution-semantics-owed}}
        now "2026-10-15T12:00:00Z"
        stream (fn [runs] (closed-stream! (route/temp-dir "q6-bad-") runs))
        cases
        {:no-stream [(previous-run/predecessor (route/temp-dir "q6-none-") "c" now)
                     :no-earlier-started-run]
         :not-closed [(previous-run/predecessor (stream [["a" "2026-10-15T10:00:00Z" nil]]) "c" now)
                      :previous-run-not-closed]
         :unreadable-line
         [(let [dir (stream [["a" "2026-10-15T10:00:00Z" refused]])]
            (spit (previous-run/stream-file dir) "{:event :started :run/id\n" :append true)
            (previous-run/predecessor dir "c" now))
          :run-stream-unreadable]
         :tampered-close
         [(let [dir (stream [["a" "2026-10-15T10:00:00Z" refused]])
                f (previous-run/stream-file dir)]
            (spit f (.replace ^String (slurp f) ":refused" ":changed"))
            (previous-run/predecessor dir "c" now))
          :previous-terminal-carrier-tampered]
         :tampered-predecessor
         [(assoc-in (previous-run/predecessor (stream [["a" "2026-10-15T10:00:00Z" refused]]) "c" now)
                    [:previous :outcome :outcome] :changed)
          :predecessor-carrier-tampered]
         :not-supplied [nil :predecessor-carrier-not-supplied]
         :foreign-choice
         [(previous-run/predecessor
           (stream [["a" "2026-10-15T10:00:00Z"
                     (assoc refused :decision {:action {:target route/target
                                                        :precedence [{:id "p/a"}]}})]])
           "c" now)
          :previous-choice-foreign]}]
    (doseq [[label [p reason]] cases]
      (testing (name label)
        (let [r (decide-after fx p)
              c (carrier-of r)]
          (is (= [:not-recomputable reason] ((juxt :status :reason) c)))
          (is (nil? (:forbidden-keys c)) "nothing forbidden")
          (is (= 1 (:selector-calls r)))
          (let [f (facts/q6-facts {:run/id "c"
                                   :q6 {:predecessor p
                                        :terminal (previous-run/terminal
                                                   {:run-id "c" :started-at now
                                                    :decision (:decision r)
                                                    :downstream {:kind :x}})}})]
            (is (= :nr (lean-q6 f)) "missing evidence is not recomputable, never a pass")
            (is (contains? (f "previousChoice") "not-recomputable"))))))))

(deftest only-the-exact-structural-identity-is-forbidden
  (let [fx (route/fixture [["p/a" "p/c"] "p/b"])
        d (decision fx)
        p0 (previous-run/predecessor
            (closed-stream! (route/temp-dir "q6-id-")
                            [["a" "2026-10-15T10:00:00Z"
                              {:decision d :downstream {:kind :reading-policy-execution-semantics-owed}}]])
            "c" "2026-10-15T12:00:00Z")
        k (get-in p0 [:previous :choice :policy-key])
        [tag target id structure] k
        reseal (fn [key]
                 (let [prev (previous-run/seal (-> (:previous p0) (dissoc :sha256)
                                                   (assoc-in [:choice :policy-key] key)))]
                   ;; the history names the same run, so it moves with the key
                   (previous-run/seal (-> p0 (dissoc :sha256) (assoc :previous prev)
                                          (assoc-in [:refusal-history :entries] [])))))]
    (testing "the same key, same inputs: forbidden; of this fixture's three
              policies the refused class does not cover the menu, so selection
              goes on over what is left (the whole-menu refusal is pinned in
              q6-forbidden-class-test)"
      (let [c (carrier-of (decide-after fx p0))]
        (is (= [:forbidden nil [k]]
               ((juxt :status :no-admissible-class :forbidden-keys) c)))
        (is (seq (:forbidden-classes c)))
        (is (= 3 (:menu c)))))
    (doseq [[label key] {:arrangement [tag target id (update structure :edges conj ["p/a" "p/a" :overlap])]
                         :target [tag "M-elsewhere" id structure]
                         :policy [tag target (str target "/policy-0000000000000000ffff") structure]
                         :precedence-vector [target [{:id "p/a"} {:id "p/b"}]]}]
      (testing (name label)
        (let [r (decide-after fx (reseal key))]
          (is (= [] (:forbidden-classes (carrier-of r))) "a different identity forbids nothing")
          (is (= 3 (count (get-in r [:decision :selection-certificate :candidates])))))))))

(deftest exporter-reads-only-the-run-carrier
  ;; Restated as in repeat-after-refusal-... (4b34a46ec): the record is
  ;; constructed from the same two sealed carriers the runner used to seal,
  ;; so the exporter pins are unchanged.
  (let [fx (route/fixture [["p/a" "p/c"] "p/b"])
        dir (route/temp-dir "q6-stream-")
        one-decision (decision fx)
        dir (closed-stream! dir [["one" "2026-10-15T10:00:00Z"
                                  {:decision one-decision
                                   :downstream {:kind :reading-policy-execution-semantics-owed}}]])
        two-pred (previous-run/predecessor dir "two" "2026-10-15T11:00:00Z")
        two-decision (:decision (decide-after fx two-pred))
        two-terminal (previous-run/terminal
                      {:run-id "two" :started-at "2026-10-15T11:00:00Z"
                       :decision two-decision :outcome :changed})
        record {:run/id "two" :q6 {:predecessor two-pred :terminal two-terminal}}]
    (is (= true (lean-q6 (facts/q6-facts record))))
    (testing "without the carrier nothing is searched for"
      (is (= :nr (lean-q6 (facts/q6-facts (dissoc record :q6)))))
      (is (= :nr (lean-q6 (facts/q6-facts (update-in record [:q6] dissoc :predecessor))))))
    (testing "a tampered terminal is not recomputable"
      (is (= :nr (lean-q6 (facts/q6-facts
                           (assoc-in record [:q6 :terminal :input-digest] "0000"))))))
    (testing "the full export carries the same five fields"
      (let [f (:facts (facts/facts-for-record record "r" snap))]
        (is (= (facts/q6-facts record)
               (select-keys f ["previousChoice" "previousOutcome" "previousInputDigest"
                               "currentChoice" "currentInputDigest"])))))
    (is (.exists (io/file dir previous-run/stream-name)))))

(deftest want-click-seals-a-typed-q6-absence
  ;; Since 4b34a46ec (PC-R2') the click's selection is the outer selection
  ;; plus want-execution/after-selection; the judge and its reading-policy
  ;; family are no longer on the click path. A want click's sealed Q6
  ;; terminal is therefore a typed absence (shot 5, S1 part 3i): the choice
  ;; is :foreign, the selection-input digest is nil with a stated reason,
  ;; and the exporter reports not-recomputable rather than fabricating the
  ;; reading-route repeat comparison (which lives on in this namespace's
  ;; decision-level pins). The click holds a want selection through the
  ;; harness's fixed want inputs.
  (let [dir (route/temp-dir "q6-want-")
        run (click! dir)
        record (:record run)
        terminal (get-in record [:q6 :terminal])]
    (is (= {:status :foreign :reason :not-a-reading-policy-identity
            :target want-selection/target}
           (:choice terminal)))
    (is (nil? (:input-digest terminal)))
    (is (= {:status :not-applicable :reason :want-repeat-rule-reads-outer-repeat-inputs}
           (:input-digest-absence terminal)))
    (is (= [:absent :no-earlier-started-run]
           ((juxt :status :reason) (get-in record [:q6 :predecessor]))))
    (is (= :refused (get-in terminal [:outcome :outcome])))
    (is (= :nr (lean-q6 (facts/q6-facts record))))))

(deftest work-predecessor-passes-over-a-tick-that-never-decided
  (let [dir (route/temp-dir "q6-work-skip-")
        fx (route/fixture [["p/a" "p/c"] "p/b"])
        decided (previous-run/terminal {:run-id "decided" :started-at "2026-11-01T10:00:00Z"
                                        :decision (decision fx) :outcome :changed})
        failed (previous-run/terminal {:run-id "failed" :started-at "2026-11-01T11:00:00Z"
                                       :decision {} :outcome :incomplete})
        decided-file (io/file dir "decided.edn")
        failed-file (io/file dir "failed.edn")]
    (spit decided-file (pr-str {:run/id "decided" :q6 {:terminal decided}}))
    (spit failed-file (pr-str {:run/id "failed"
                               :failure {:kind :untyped-failure :stage :ticket-readiness-refresh}
                               :q6 {:terminal failed}}))
    (previous-run/start! dir "decided" "2026-11-01T10:00:00Z")
    (previous-run/close! dir decided decided-file)
    (previous-run/start! dir "failed" "2026-11-01T11:00:00Z")
    (previous-run/close! dir failed failed-file)
    (let [p (previous-run/predecessor dir "current" "2026-11-01T12:00:00Z")
          current (previous-run/terminal {:run-id "current" :started-at "2026-11-01T12:00:00Z"
                                          :decision (decision fx) :outcome :changed})
          record {:run/id "current" :q6 {:predecessor p :terminal current}}
          export (facts/facts-for-record record "fixture" snap)
          q6 (facts/q6-facts record)]
      (is (= "decided" (:previous-run/id p)))
      (is (= {:count 1 :failure-kinds [:ticket-readiness-refresh]}
             (:previous-skipped p)))
      (is (= "changed" (q6 "previousOutcome")))
      (is (string? (q6 "previousInputDigest")))
      (is (map? (q6 "previousChoice")))
      (is (= (:previous-skipped p) (get-in export [:diagnostics :previousSkipped])))
      (is (not-any? #(and (map? %) (contains? % "not-recomputable"))
                    (map q6 ["previousOutcome" "previousInputDigest" "previousChoice"]))))))

(deftest work-predecessor-keeps-a-refusal-after-scoring
  (let [dir (route/temp-dir "q6-work-refused-")
        terminal (previous-run/terminal
                  {:run-id "refused" :started-at "2026-11-01T10:00:00Z"
                   :decision (decision (route/fixture [["p/a" "p/c"] "p/b"]))
                   :downstream {:kind :execution-refused}})
        file (io/file dir "refused.edn")]
    (spit file (pr-str {:run/id "refused" :q6 {:terminal terminal}}))
    (previous-run/start! dir "refused" "2026-11-01T10:00:00Z")
    (previous-run/close! dir terminal file)
    (let [p (previous-run/predecessor dir "current" "2026-11-01T11:00:00Z")]
      (is (= "refused" (:previous-run/id p)))
      (is (= :refused (get-in p [:previous :outcome :outcome])))
      (is (not (contains? p :previous-skipped))))))
