(ns futon2.aif.apparatus-certificates-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.cascade-observation-scoring :as scoring]
            [futon2.aif.cascade-policy :as cascade-policy]
            [futon2.aif.choice-facts :as choice-facts]
            [futon2.aif.focus-receipt :as focus]
            [futon2.aif.run-participants :as participants]
            [futon2.aif.wm.apparatus-certificates :as apparatus]))

(defn participant-record [author reviewer]
  (let [state (atom nil)
        opts {:author author :reviewer reviewer :repair-reviewer "repair"
              :participants/state state}]
    (participants/observe! opts)
    (participants/record-value opts)))

(def terminal-preference
  {:focused 55/100 :related 35/100 :unrelated 5/100 :stop-the-line 5/100})

(defn class-scoring-decision []
  (let [target "M-test"
        start [target :start] done [target :done]
        step (assoc (cascade-policy/token-interpretation
                     :finish {:guard {:needs #{start} :forbids #{done}}
                              :produces #{done}}) :target target)
        candidate {:kind :cascade-candidate :id :C1 :target target :precedence [step]}
        model {:schema :wm/observation-model-v1 :backend :exact-enumeration
               :kind :class-emission :universe #{start done} :horizon 2
               :class-universe [:focused :related :unrelated :stop-the-line
                                :ending/not-yet-evaluated]
               :acceptance #{done} :target-class {target :focused}
               :class-preference {1 {:ending/not-yet-evaluated 1}
                                  2 terminal-preference}
               :provenance {:status :synthetic :calibrated false :source "r20-test"}}
        ranked (scoring/rank-cascade-actions
                {:cascade-belief {#{start} 1}} [candidate]
                {:observation-model model :horizon-steps 2
                 :prediction-context {:occurrence-id "r20-test" :tau 2}
                 :cascade-spec {:want #{done} :evidence #{} :zeroed #{}}})
        entry (first ranked)
        certificate (assoc (select-keys (:certificate entry)
                                        [:observation-model :steps :g-terms])
                           :id (:action entry))]
    {:action (:action entry)
     :selection-certificate {:scoring {0 certificate}}}))

(defn focus-decision []
  (let [inputs (focus/read-inputs)
        bare {:selection-certificate
              {:candidates [{:id {:target "M-wm-08-external-f2" :id :C1}}]}}
        context {:as-of "2026-09-21T18:00:00Z"
                 :previous-focus {:focus "WM" :as-of "2026-09-20T00:00:00Z"}}]
    (assoc-in bare [:selection-certificate :focus-receipt]
              (focus/build bare inputs context))))

(defn row [receipt node]
  (first (filter #(= node (:node %)) (:rows receipt))))

(deftest independence-uses-the-real-participant-producer
  (let [good (apparatus/receipt {:decision {} :participants (participant-record "author" "reviewer")})
        bad (apparatus/receipt {:decision {} :participants (participant-record "same" "same")})
        missing (apparatus/receipt {:decision {} :participants (participant-record nil "reviewer")})]
    (is (= [:agrees :author-is-not-reviewer]
           ((juxt :verdict :case) (row good :independence))))
    (is (= [:disagrees :same-agent]
           ((juxt :verdict :case) (row bad :independence))))
    (is (= :not-recorded (:verdict (row missing :independence))))))

(deftest class-preference-checks-real-scorer-output
  (let [decision (class-scoring-decision)
        good (apparatus/receipt {:decision decision :participants {}})
        bad-decision (update-in decision [:selection-certificate :scoring 0 :steps 1 :risk] + 0.01)
        bad (apparatus/receipt {:decision bad-decision :participants {}})
        missing (apparatus/receipt {:decision {} :participants {}})]
    (is (= [:agrees :at-horizon-supported]
           ((juxt :verdict :case) (row good :class-preference))))
    (is (= :disagrees (:verdict (row bad :class-preference))))
    (is (= :not-recorded (:verdict (row missing :class-preference))))))

(deftest class-preference-refuses-a-changed-preference-and-an-unsupported-prediction
  (let [decision (class-scoring-decision)
        other-preference (assoc-in decision
                                   [:selection-certificate :scoring 0 :observation-model
                                    :class-preference 2]
                                   {:focused 1})
        ;; before the horizon all preference mass is on not-yet-evaluated, so a
        ;; prediction of :focused there has infinite risk; the record still
        ;; reports the scorer's finite number
        unsupported (assoc-in decision
                              [:selection-certificate :scoring 0 :steps 0 :prediction]
                              {:focused 1})]
    (is (number? (get-in decision [:selection-certificate :scoring 0 :steps 0 :risk])))
    (is (= :disagrees
           (:verdict (row (apparatus/receipt {:decision other-preference :participants {}})
                          :class-preference))))
    (is (= :disagrees
           (:verdict (row (apparatus/receipt {:decision unsupported :participants {}})
                          :class-preference))))))

(def focus-target "M-wm-08-external-f2")

;; CTauClassPreference.scorerClass, written out here so the fixture does not
;; borrow the table under test
(def lean-scorer-class
  {:focus :focused :associated :related :useful-elsewhere :unrelated})

(defn focus-decision-with-scoring
  "The real focus receipt, plus a real class score whose model holds
   CONSUMED-CLASS for the focus candidate's target."
  [consumed-class]
  (let [focus (focus-decision)
        scoring (assoc-in (class-scoring-decision)
                          [:selection-certificate :scoring 0 :observation-model :target-class]
                          {focus-target consumed-class})]
    (update focus :selection-certificate merge (:selection-certificate scoring))))

(deftest strategic-focus-checks-real-focus-receipt
  (let [recorded (get-in (focus-decision)
                         [:selection-certificate :focus-receipt :candidates 0 :class])
        expected (get lean-scorer-class recorded :unknown)
        decision (focus-decision-with-scoring expected)
        good (apparatus/receipt {:decision decision :participants {}})
        bad-decision (assoc-in decision
                               [:selection-certificate :focus-receipt :candidates 0 :class]
                               :associated)
        bad (apparatus/receipt {:decision bad-decision :participants {}})
        other (first (remove #{expected} [:focused :related :unrelated]))
        scorer-consumed-other (apparatus/receipt
                               {:decision (focus-decision-with-scoring other)
                                :participants {}})
        unscored (apparatus/receipt {:decision (focus-decision) :participants {}})
        missing (apparatus/receipt {:decision {} :participants {}})]
    (is (not= :associated recorded))
    (is (= [:agrees :focus-kept]
           ((juxt :verdict :case) (row good :strategic-focus))))
    (is (= :disagrees (:verdict (row bad :strategic-focus))))
    (testing "the scorer consumed a different class from the one the relation gives"
      (is (= :disagrees (:verdict (row scorer-consumed-other :strategic-focus)))))
    (testing "a focus receipt with no class score has no scored class to check"
      (is (= :not-recorded (:verdict (row unscored :strategic-focus))))
      (is (some #{:scored-class} (:missing (row unscored :strategic-focus)))))
    (is (= :not-recorded (:verdict (row missing :strategic-focus))))))

(deftest certificate-is-total-and-fail-closed
  (let [r (apparatus/receipt {:decision {} :participants {}})]
    (is (= apparatus/node-order (mapv :node (:rows r))))
    (is (= 10 (count (:rows r))))
    (is (= (repeat 10 :not-recorded) (map :verdict (:rows r))))
    (is (= :interoception (:node (last (:rows r)))))
    (is (false? (:certified? r))))
  (testing "one missing row prevents certification even when implemented rows agree"
    (let [r (apparatus/receipt {:decision (merge (class-scoring-decision)
                                                 (focus-decision-with-scoring :focused))
                                :participants (participant-record "author" "reviewer")})]
      (is (some #(= :agrees (:verdict %)) (:rows r)))
      (is (false? (:certified? r))))))

(deftest interoception-absence-alone-prevents-certification
  ;; Force every other row to agree at the row-production boundary, so the
  ;; receipt's actual certification predicate must encounter this absence.
  (let [absent-var #'apparatus/absent
        original @absent-var
        r (with-redefs-fn
            {absent-var (fn [node & args]
                          (if (= :interoception node)
                            (apply original node args)
                            {:node node :verdict :agrees}))}
            #(apparatus/receipt {:decision {} :participants {}}))]
    (is (= "de33cabb48" (get-in r [:lean :mathlib4])))
    (is (= {:node :interoception :verdict :not-recorded
            :missing [:size :tick :observed]
            :reason :no-interoceptive-modality-recorded}
           (row r :interoception)))
    (is (every? #(= :agrees (:verdict %)) (butlast (:rows r))))
    (is (false? (:certified? r))
        "Even nine agreeing rows cannot certify an unrecorded modality")))

;; Two live pins: the :registered-run/model-usage and :registered-run/timing
;; values of two retained runs, copied whole into the fixture (see its :note).
(def cost-pins
  (:runs (edn/read-string (slurp "test/fixtures/r20-cost/two-runs.edn"))))

(defn cost-of [{:keys [model-usage timing]}]
  (row (apparatus/receipt {:decision {} :participants {}
                           :model-usage model-usage :timing timing})
       :cost))

(deftest cost-row-reads-the-recorded-usage-and-timing
  (let [complete (get cost-pins "2026-10-04-073cb1b3")
        partial-run (get cost-pins "2026-10-05-c9d25d6a")
        good (cost-of complete)
        checked (:checked good)]
    (testing "a fully accounted click agrees and says where the cost fell"
      (is (= [:agrees :mostly-acting] ((juxt :verdict :case) good)))
      (is (= {:through-selection 0 :after-selection 4467357 :total 4467357}
             (select-keys (:tokens checked) [:through-selection :after-selection :total])))
      ;; preflight 8339 + refresh 3739 + stop-lines 4472 + readiness 7 +
      ;; code-state 82 + selection 58014 + redecision 105593
      (is (= 180246 (get-in checked [:active-ms :through-selection])))
      ;; every other phase but :opportunity, the wall total
      (is (= 401508 (get-in checked [:active-ms :after-selection])))
      (is (= {:through-selection 0 :after-selection 2} (:jobs checked))))
    (testing "a job with no usage record leaves the row not recorded, naming the job"
      (let [r (cost-of partial-run)]
        (is (= :not-recorded (:verdict r)))
        (is (= [:complete-model-usage] (:missing r)))
        (is (= [{:job-id "invoke-1791177908824-32604-81a9c058"
                 :reason :provider-usage-missing-or-invalid}]
               (get-in r [:checked :missing-jobs])))))
    (testing "a recorded total that is not the sum of its jobs disagrees"
      (let [r (cost-of (update-in complete [:model-usage :total-tokens] inc))]
        (is (= :disagrees (:verdict r)))
        (is (= {:recorded 4467358 :sum-over-jobs 4467357}
               (get-in r [:checked :total-mismatches :total-tokens])))))
    (testing "a job whose total is not input plus output disagrees"
      (is (= :disagrees
             (:verdict (cost-of (update-in complete [:model-usage :jobs 0 :total-tokens] inc))))))
    (testing "no usage or no timing is not recorded"
      (is (= :not-recorded (:verdict (cost-of (dissoc complete :model-usage)))))
      (is (= :not-recorded (:verdict (cost-of (dissoc complete :timing))))))))

(deftest cost-case-follows-the-lean-rule
  (let [usage (fn [phase]
                {:status :complete :input-tokens 10 :output-tokens 2 :total-tokens 12
                 :jobs [{:job-id "j" :phase phase
                         :input-tokens 10 :output-tokens 2 :total-tokens 12}]})
        timing (fn [through after]
                 {:phase-timings-ms {:selection through :author-wait after :opportunity 999999}})]
    (is (= :mostly-choosing
           (:case (cost-of {:model-usage (usage :selection) :timing (timing 1 5)}))))
    (is (= :mostly-acting
           (:case (cost-of {:model-usage (usage :author-dispatch) :timing (timing 5 1)}))))
    (testing "equal tokens fall back to time, and :opportunity counts on neither side"
      (let [none {:status :complete :input-tokens 0 :output-tokens 0 :total-tokens 0 :jobs []}]
        (is (= :mostly-choosing (:case (cost-of {:model-usage none :timing (timing 5 1)}))))
        (is (= :even (:case (cost-of {:model-usage none :timing (timing 3 3)}))))))))

;; ---------------------------------------------------------------------------
;; Shot 5, S1 part 3d: the three decision rows on a want decision

(def ^:private want-beta-absent
  {:status :absent :reason :missing-e :missing [:missing-e :missing-f]
   :menu {:policy-ids ["M-w#a" "M-w#b"] :menu-sha256 "x"}
   :f-statuses {:not-supplied 2}})

(def ^:private want-score-law {:scorer :futon2.aif.want-cascade-acceptance/score})

(def ^:private want-decision
  {:selection-boundary :outer-selection
   :action {:id "M-w#a" :kind :want-cascade}
   :beta want-beta-absent
   :want-selection/scored-menu
   {:target "M-w" :rule {} :score-law want-score-law
    :policies [{:cascade-id "M-w#a" :score {:G 0.1}}
               {:cascade-id "M-w#b" :score {:G 0.2}}]}})

(defn- decision-rows [decision]
  (let [r (apparatus/receipt {:decision decision :participants {}})]
    (into {} (for [n [:precision :class-preference :strategic-focus]] [n (row r n)]))))

(def want-class-preference-row
  {:node :class-preference :verdict :not-recorded :missing [:class-preference]
   :reason :want-class-preference-not-kept
   :checked {:source [:want-selection/scored-menu :score-law] :score-law want-score-law}})

(def want-strategic-focus-row
  {:node :strategic-focus :verdict :not-recorded
   :missing [:previous-focus :focus :scored-class]
   :reason :want-selection-keeps-no-focus-receipt})

(deftest a-want-decision-answers-from-its-own-facts
  (let [rows (decision-rows want-decision)]
    (println "want rows ->" (pr-str rows))
    (is (= {:node :precision :verdict :not-recorded :missing [:update]
            :reason :want-precision-not-computed
            :checked {:source [:beta] :carry want-beta-absent}}
           (:precision rows)))
    (is (= want-class-preference-row (:class-preference rows)))
    (is (= want-strategic-focus-row (:strategic-focus rows)))))

(deftest a-computed-want-beta-is-reported-and-still-not-recorded
  (let [beta {:value 0.7 :status :r20-computed :menu (:menu want-beta-absent)}
        rows (decision-rows (assoc want-decision :beta beta))
        without (decision-rows (dissoc want-decision :beta))]
    (println "want computed beta ->" (pr-str (:precision rows)))
    (is (= {:node :precision :verdict :not-recorded :missing [:beta-prior :prior :posterior]
            :reason :want-precision-distributions-not-kept
            :checked {:source [:beta] :beta 0.7 :carry beta}}
           (:precision rows)))
    (is (= {:node :precision :verdict :not-recorded :missing [:update]
            :reason :want-precision-not-kept}
           (:precision without)))))

(deftest bad-case-a-judge-decision-without-a-precision-update
  (let [rows (decision-rows {:selection-certificate
                             {:policy-precision-state {:status :computed}}})]
    (println "bad case 1 ->" (pr-str (:precision rows)))
    (is (= :precision-update-not-retained (:reason (:precision rows))))
    (is (= [:selection-certificate :policy-precision-state]
           (get-in rows [:precision :checked :source])))))

(deftest bad-case-a-judge-decision-without-class-emission-scoring
  (let [rows (decision-rows {:selection-certificate {:candidates [{:id :C1}]}})]
    (println "bad case 2 ->" (pr-str (:class-preference rows)))
    (is (= {:node :class-preference :verdict :not-recorded
            :missing [:class-emission-scoring]
            :reason :no-scored-class-emission-candidate
            :checked {:source [:selection-certificate :scoring]}}
           (:class-preference rows)))))

;; A hand-built class-emission score (class-scoring-decision's scorer output
;; no longer carries an observation model): risks are the Lean class risk.
(defn- agreeing-judge-decision []
  (let [focus (focus-decision)
        recorded (get-in focus [:selection-certificate :focus-receipt :candidates 0 :class])]
    (-> focus
        (assoc :action :C1)
        (assoc-in [:selection-certificate :scoring]
                  {0 {:id :C1
                      :observation-model
                      {:kind :class-emission :horizon 2
                       :class-preference {1 {:ending/not-yet-evaluated 1} 2 terminal-preference}
                       :target-class {focus-target (get lean-scorer-class recorded :unknown)}}
                      :g-terms {:normalization :none}
                      :steps [{:tau 1 :prediction {:ending/not-yet-evaluated 1} :risk 0.0}
                              {:tau 2 :prediction {:focused 1}
                               :risk (Math/log (/ 1.0 0.55))}]}}))))

(deftest bad-case-a-want-decision-never-agrees-from-a-stray-certificate
  (let [judge (agreeing-judge-decision)
        stray (merge judge want-decision)
        judge-rows (decision-rows judge)
        rows (decision-rows stray)]
    (println "bad case 3: judge ->" (pr-str (update-vals judge-rows :verdict))
             "stray want ->" (pr-str (update-vals rows (juxt :verdict :reason))))
    (is (= {:class-preference :agrees :strategic-focus :agrees}
           (update-vals (dissoc judge-rows :precision) :verdict))
        "the stray certificate agrees on a judge decision, so the case is not vacuous")
    (is (and (choice-facts/want-decision? stray) (choice-facts/judge-decision? stray))
        "both kind tests are true of it")
    (is (= (decision-rows want-decision) rows) "want-decision? wins: the want rows")
    (is (not-any? #(= :agrees (:verdict %)) (vals rows)))))
