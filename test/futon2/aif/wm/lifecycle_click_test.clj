(ns futon2.aif.wm.lifecycle-click-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-first-fit-test :as example]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.lifecycle-start-test :as fixture]))

(def typing [:type-hole "initial"])
(def fill [:attempt-fill "initial"])

(defn expected-state
  "LifecycleClick.state on the three LifecycleStart.Example inputs."
  [input link typing belief trail]
  {:mission {:entry {:id (:id input) :link link :needs [] :delivered false :in-scope true}
             :rows [{:hole {:id "initial" :place {:reading (:text input) :span [0 0]}
                            :resolver {:kind :agent :identity "agent"} :typing typing}
                     :scope :in-scope :needs [] :belief belief}]
             :stated #{} :want-of {"initial" #{:unit}}}
   :trail trail})

(def fresh (expected-state (first fixture/fixtures) [:single "x"] {:kind :untyped} 1/2 []))
(def typed (expected-state (first fixture/fixtures) [:single "x"]
                           {:kind :typed :statement "proposal"} 1/2 []))

(defn encloses? [{:keys [lo hi]} expected]
  (and (<= (double lo) expected (double hi)) (< (double (- hi lo)) 1e-10)))

(defn by-action [decision]
  (into {} (map (juxt :action identity)) (:actions decision)))

(deftest saved-and-actions
  ;; Saved, resume, actions, idle, prior, canFill, half and direct.
  (is (= {:saved fresh :source-changed? false} (click/resume (first fixture/fixtures) nil)))
  (is (= {:saved typed :source-changed? true}
         (click/resume (assoc-in (first fixture/fixtures) [:text :content-sha256] "updated") typed)))
  (is (= [typing :stop] (click/actions fresh)))
  (is (= [fill :stop] (click/actions typed)))
  (is (= 1/2 (click/prior fresh typing) (click/prior typed :stop)))
  (let [missing (assoc-in typed [:mission :rows 0 :belief] nil)]
    (is (= [fill :stop] (click/actions missing)))
    (is (= 1/2 (click/prior missing fill)))
    (is (= fill (:selected (click/choose missing)))))
  (is (= [0 0 0 1] (:D (click/direct -1))))
  (is (= [0 1 0 0] (:D (click/direct 2))))
  (is (= [1/2 0 1/2 0] (click/forecast fresh typing)))
  (is (= [0 1/2 0 1/2] (click/forecast fresh :stop))))

(deftest agrees
  ;; LifecycleClick.agrees and the empty-want counterexample in P-L23-3.
  (let [done (assoc-in typed [:mission :rows 0 :hole :typing :kind] :filled)
        empty-want (assoc-in fresh [:mission :want-of "initial"] #{})]
    (is (= [false #{} [:partial #{"initial"}]]
           [(click/delivered fresh) (click/finish fresh) (start/report (:mission fresh) #{})]))
    (is (= [true #{:unit} :delivered]
           [(click/delivered done) (click/finish done) (start/report (:mission done) #{:unit})]))
    (is (false? (click/delivered empty-want)))
    (is (= [typing :stop] (click/actions empty-want)))
    (is (click/delivered (assoc-in fresh [:mission :rows] [])))
    (is (click/delivered (assoc-in fresh [:mission :rows 0 :scope] :set-aside)))
    (is (= #{} (click/finish empty-want)))
    (is (= :delivered (start/report (:mission empty-want) (click/finish empty-want))))
    (is (= :done (:selected (click/choose (assoc-in fresh [:mission :rows 0 :scope] :set-aside)))))
    (is (= :stop (:selected (click/choose (assoc-in fresh [:mission :rows 0 :hole :resolver]
                                                  {:kind :operator})))))))

(deftest mixed-priors
  ;; freshWins, directG. This menu gives each action its own
  ;; direct value, using retryScore at 1/10 and LifecycleFirstStep.scores at 1/2.
  (let [other (assoc-in (get-in fresh [:mission :rows 0]) [:hole :id] "other")
        mixed (-> typed (assoc-in [:mission :rows 0 :belief] 1/10)
                  (update-in [:mission :rows] conj other)
                  (assoc-in [:mission :want-of "other"] #{:unit}))
        result (click/choose mixed)
        scores (by-action result)]
    (is (= [fill [:type-hole "other"] :stop] (click/actions mixed)))
    (is (= 1/10 (click/prior mixed fill)))
    (is (= [1/10 0 9/10 0] (click/forecast mixed fill)))
    (is (= [0 1/2 0 1/2] (:D (click/trial mixed))))
    (is (= (vec (repeat 4 [1/10 0 9/10 0])) (get-in (click/trial mixed) [:B 0])))
    (is (= :valid (get-in result [:certificate :run])))
    (is (= [:type-hole "other"] (:selected result)))
    (is (encloses? (:g (scores fill)) 2.975897570545463))
    (is (encloses? (:g (scores [:type-hole "other"])) 2.088722583458065))
    (is (encloses? (:g (scores :stop)) 2.803360380906535))
    ;; minimum permits either equal leader. The build takes the earlier row.
    (let [tie (click/choose (assoc-in mixed [:mission :rows 0 :belief] 1/2))]
      (is (= fill (:selected tie)))
      (is (= #{fill [:type-hole "other"]} (:tied tie)))
      (is (= :build-row-order (:tie-order tie))))))

(deftest uncertified
  (with-redefs [step/run-trial (constantly {:refusal [:trial :invalid-certificate]})]
    (is (= {:saved fresh :build-error [:trial :invalid-certificate]} (click/choose fresh)))
    (is (= {:actions [] :selected :done}
           (click/choose (assoc-in typed [:mission :rows 0 :hole :typing :kind] :filled))))))

;; LifecycleClick.evidence and proposal, with LifecycleTurn.Examples.obs.
(def pass
  {:hole-id "initial" :value :passing-witness :cost :low
   :instrument {:modality "test" :revision "tool" :code-hash "code" :reliability 9/10}
   :artifact-revision "commit" :author "author" :judge "judge"
   :evidence [:independent-replay "proof"]})
(def mismatch (assoc pass :value :recorded-mismatch))
(defn typing-verdict
  "LifecycleClick.Example.pattern and proposal."
  [reading statement verdict]
  [:typing {:text "Name required."
            :fit {:pattern ["name" "name-v1"] :reading reading :row-id "initial"
                  :square {:if #{} :however #{:unit} :because #{} :then #{:unit}}
                  :cite {:unit {:start-byte 0 :end-byte 14}}
                  :statement statement :fitter "author" :judge "judge" :verdict :fits
                  :joint {:tension true :ground true :result true}}
            :receipt "adequacy-review" :verdict verdict}])

(defn expected-observation [statement verdict pattern]
  {:proposal statement :verdict verdict :pattern pattern
   :evidence {:hole-id "initial" :cost :low :artifact-revision "hash"
              :value (if (= verdict :adequate) :passing-witness :recorded-mismatch)
              :instrument {:modality "test" :revision "tool" :code-hash "code" :reliability 9/10}
              :author "author" :judge "judge" :evidence [:external-judgment "adequacy-review"]}})

(def accept (typing-verdict (:text (first fixture/fixtures)) "proposal" :adequate))
(def decline (typing-verdict (:text (first fixture/fixtures)) "proposal" :inadequate))
(def retry (assoc-in accept [1 :fit :pattern] ["name-alt" "name-v1"]))
(def positive (expected-observation "proposal" :adequate ["name" "name-v1"]))
(def negative (expected-observation "proposal" :inadequate ["name" "name-v1"]))
(def passing [:fill "proposal" pass])
(def failing [:fill "proposal" mismatch])

(defn expected-typing
  "LifecycleClick.judge and typeClick, with literal posterior and typing."
  [input observation posterior typing]
  (let [hole {:id "initial" :place {:reading (:text input) :span [0 0]}
              :resolver {:kind :agent :identity "agent"} :typing {:kind :untyped}}]
    [:typing {:before hole :observation observation :prior-adequate 1/2
              :posterior-adequate posterior :threshold {:owner "joe" :value 4/5}
              :after (assoc hole :typing typing)}]))

(defn assert-decision [decision selected action work-g work-mass stop-mass]
  (let [scores (by-action decision)]
    (is (= #{action :stop} (set (keys scores))))
    (is (= selected (:selected decision)))
    (is (= :valid (get-in decision [:certificate :run])))
    (is (encloses? (:g (scores action)) work-g))
    (is (encloses? (:g (scores :stop)) 2.803360380906535))
    (is (encloses? (:mass (scores action)) work-mass))
    (is (encloses? (:mass (scores :stop)) stop-mass))
    (is (= 0 (:f (scores action)) (:f (scores :stop))))))

(deftest run-two
  ;; previous, run_two, unnamed_run, typingChoice, fillChoice, Wins and two.
  ;; The decimals evaluate typeG and stopG, then normalize exp(-G).
  (doseq [[input link] (map vector fixture/fixtures [[:single "x"] [:set ["y" "z"]] nil])]
    (let [before (:saved (click/resume input nil))
          judgment (typing-verdict (:text input) "proposal" :adequate)
          one (click/click before judgment)
          two (click/click (:saved one) passing)
          statement {:kind :typed :statement "proposal"}
          crumb (expected-typing input positive 9/10 statement)]
      (is (= (expected-state input link {:kind :untyped} 1/2 []) before))
      (is (= (expected-state input link statement 1/2 [crumb]) (:saved one)))
      (is (= (expected-state input link {:kind :filled :statement "proposal"} 9/10
                             [crumb [:fill "proposal" pass 1/2 9/10]]) (:saved two)))
      (when (nil? link)
        (is (= :name-benefit (second (start/starting-hole input)))))
      (is (= 1/2 (click/typing-belief before "initial")))
      (is (= 9/10 (click/typing-belief (:saved one) "initial")
             (click/typing-belief (:saved two) "initial")))
      (is (= [false true] (mapv (comp click/delivered :saved) [one two])))
      (assert-decision (:decision one) typing typing 2.088722583458065 0.6714251324423679 0.3285748675576321)
      (assert-decision (:decision two) fill fill 2.088722583458065 0.6714251324423679 0.3285748675576321)
      (is (= {:valid? true :failures #{}} (click/check before judgment one)
             (click/check (:saved one) passing two))))))

(deftest exhausted-and-reopened
  ;; exhausted, reopened, clickPattern and refusedTyping.
  (let [a (:saved (click/click fresh decline))
        again (click/click a accept)
        rejected [:rejected typing accept]
        trail (conj (:trail a) rejected)
        entry (get-in accept [1 :fit])
        alternative (get-in retry [1 :fit])]
    (is (= typing (get-in again [:decision :selected])))
    (is (= (assoc a :trail trail) (:saved again)))
    (is (= [(second (first (:trail a)))] (click/judgments trail)))
    (is (true? (fit/no-eligible? (:mission a) "Name required." (click/judgments trail) [entry])))
    (is (false? (fit/no-eligible? (:mission a) "Name required." (click/judgments trail) [alternative entry])))
    (is (= #{:fresh} (:failed (fit/eligibility (:mission a) "Name required." (click/judgments trail) entry))))
    (let [reopened (:saved (click/click (:saved again) retry))]
      (is (= ["name-alt" "name-v1"] (get-in reopened [:trail 2 1 :observation :pattern])))
      (is (= :typed (get-in reopened [:mission :rows 0 :hole :typing :kind])))
      (is (= 2 (count (click/judgments (:trail reopened))))))))

(deftest refusal-bound
  ;; Refusals, afterRefusal and refusalBound. Repeated attempts are rejected
  ;; entries, so they cannot increase the number of judged refusals.
  (let [verdicts [decline (assoc-in decline [1 :fit :pattern] ["name-alt" "name-v1"])
                  (assoc-in decline [1 :fit :pattern] ["name" "name-v2"])]
        catalogue (mapv #(get-in % [1 :fit]) verdicts)
        states (reductions #(-> (click/click %1 %2) :saved) fresh (concat verdicts verdicts))]
    (doseq [[saved expected] (map vector states [[#{} #{} #{}] [#{:fresh} #{} #{}]
                                                  [#{:fresh} #{:fresh} #{}] [#{:fresh} #{:fresh} #{:fresh}]])]
      (is (= expected (mapv #(:failed (fit/eligibility (:mission saved) "Name required."
                                                       (click/judgments (:trail saved)) %)) catalogue))))
    (let [last-state (last states)
          judgments (click/judgments (:trail last-state))]
      (is (= [1/10 1/10 1/10] (mapv :posterior-adequate judgments)))
      (is (= [:typing :typing :typing :rejected :rejected :rejected]
             (mapv first (:trail last-state))))
      (is (= (:mission fresh) (:mission last-state)))
      (is (true? (fit/no-eligible? (:mission last-state) "Name required." judgments catalogue))))))

(deftest blocked-second-and-other-row
  ;; blockedSecond and sharedGoal. The pending row has the same sole goal.
  (let [other (assoc-in (get-in fresh [:mission :rows 0]) [:hole :id] "other")
        two (-> fresh (update-in [:mission :rows] conj other)
                (assoc-in [:mission :want-of "other"] #{:unit}))
        blocked (assoc-in two [:mission :rows 0 :hole :typing] {:kind :filled :statement "checked"})
        other-verdict (assoc-in accept [1 :fit :row-id] "other")
        result (click/click blocked other-verdict)]
    (is (= [:stop] (click/actions blocked)))
    (is (= :done (get-in result [:decision :selected])))
    (is (= blocked (:saved result)))
    (is (click/delivered (:saved result)))
    (is (click/settled? blocked other))
    (is (fit/no-eligible? (:mission blocked) "Name required." [] [(get-in other-verdict [1 :fit])]))
    (is (= #{:unit} (click/finish blocked)))
    (is (= :delivered (start/report (:mission blocked) (click/finish blocked))))
    (is (= #{:goal-outstanding :outstanding :distinct}
           (:failed (fit/eligibility (:mission blocked) "Name required." [] (get-in other-verdict [1 :fit])))))
    (is (= #{:distinct} (:failed (fit/eligibility (:mission two) "Name required." [] (get-in other-verdict [1 :fit])))))
    (let [different (assoc-in two [:mission :want-of "initial"] #{:another})]
      (is (= #{} (:failed (fit/eligibility (:mission different) "Name required." [] (get-in other-verdict [1 :fit])))))
      (is (= (assoc different :trail [[:rejected typing other-verdict]])
             (:saved (click/click different other-verdict)))))
    (is (= (assoc two :trail [[:rejected typing other-verdict]]) (:saved (click/click two other-verdict))))
    (is (= [] (click/judgments (:trail (:saved result)))))))

(deftest fresh-agreement
  ;; freshOpen, freshGoal, oneEligible, sameTrial and agreement. The only difference
  ;; in the typed and filled states is which fact the row owes.
  (doseq [input fixture/fixtures]
    (let [fact {:realisation (:id input)}
          initial (click/fresh input fact)
          old (:saved (click/resume input nil))
          v (typing-verdict (:text input) "proposal" :adequate)
          supplied (-> v (assoc-in [1 :fit :square :however] #{fact})
                       (assoc-in [1 :fit :square :then] #{fact})
                       (assoc-in [1 :fit :cite] {fact {:start-byte 0 :end-byte 14}}))
          first-click (click/click initial supplied)
          second-click (click/click (:saved first-click) passing)
          old-first (click/click old v)
          old-second (click/click (:saved old-first) passing)]
      (is (false? (click/delivered initial)))
      (is (false? (click/settled? initial (first (get-in initial [:mission :rows])))))
      (is (= (assoc-in old [:mission :want-of] {"initial" #{fact}}) initial))
      (is (fit/distinct-goals? (:mission initial)))
      (is (= #{} (:failed (fit/eligibility (:mission initial) "Name required." [] (get-in supplied [1 :fit])))))
      (doseq [[a b delivered] [[first-click old-first false] [second-click old-second true]]]
        (is (= (:decision b) (:decision a)))
        (is (= (get-in b [:saved :mission :rows]) (get-in a [:saved :mission :rows])))
        (is (= (get-in b [:saved :trail]) (get-in a [:saved :trail])))
        (is (= delivered (click/delivered (:saved a)) (click/delivered (:saved b))))
        (is (= 9/10 (click/typing-belief (:saved a) "initial"))))
      (is (= #{fact} (click/finish (:saved second-click)))))))

(deftest delivered-second
  ;; previous, TwoRows.before, available, typed, filled and deliveredSecond.
  (let [done (assoc-in example/row [:hole :typing] {:kind :filled :statement "checked"})
        before {:mission (assoc example/two :rows [done example/other]) :trail []}
        judgment (assoc-in (example/verdict :adequate) [1 :fit] example/second-pattern)
        witness (assoc pass :hole-id "other")
        first-click (click/click before judgment)
        second-click (click/click (:saved first-click) [:fill example/statement witness])
        typed-other (assoc-in example/other [:hole :typing] {:kind :typed :statement example/statement})
        filled-other (-> typed-other (assoc-in [:hole :typing :kind] :filled) (assoc :belief 9/10))]
    (is (= {:failed #{} :row example/other}
           (fit/eligibility (:mission before) example/text [] example/second-pattern)))
    (is (= [done typed-other] (get-in first-click [:saved :mission :rows])))
    (is (= {"initial" #{0} "other" #{2}} (get-in first-click [:saved :mission :want-of])))
    (is (= [done filled-other] (get-in second-click [:saved :mission :rows])))
    (is (= 9/10 (click/typing-belief (:saved first-click) "other")))
    (is (= [false false true] (mapv click/delivered [before (:saved first-click) (:saved second-click)])))
    (is (= [#{0} #{0} #{0 2}] (mapv click/finish [before (:saved first-click) (:saved second-click)])))
    (doseq [[result action] [[first-click [:type-hole "other"]] [second-click [:attempt-fill "other"]]]]
      (assert-decision (:decision result) action action 2.088722583458065 0.6714251324423679 0.3285748675576321))))

(deftest click-keeps-goals
  ;; clickKeeps, keepsGoals and fillKeeps, with two distinct goals.
  (let [before {:mission example/two :trail []}
        typed-state {:mission example/typed-two :trail [[:typing example/accepted]]}
        accepted (example/verdict :adequate)
        refused (example/verdict :inadequate)
        ineligible (assoc-in accepted [1 :fit :square :then] #{1})]
    (doseq [[s v kind goals] [[before accepted :typing {"initial" #{2} "other" #{1}}]
                              [before refused :typing {"initial" #{0} "other" #{1}}]
                              [before ineligible :rejected {"initial" #{0} "other" #{1}}]
                              [typed-state [:fill example/statement pass] :fill {"initial" #{2} "other" #{1}}]
                              [typed-state [:fill example/statement mismatch] :fill {"initial" #{2} "other" #{1}}]
                              [before :nothing :rejected {"initial" #{0} "other" #{1}}]]]
      (let [after (:saved (click/click s v))]
        (is (fit/distinct-goals? (:mission s)))
        (is (fit/distinct-goals? (:mission after)))
        (is (= kind (first (peek (:trail after)))))
        (is (= goals (get-in after [:mission :want-of])))))))

(deftest finish-and-report
  ;; finish and agrees. The first filled row supplies 0 and 1. Only 2
  ;; remains outstanding. Setting aside the other row does not supply 2.
  (let [done (assoc-in example/row [:hole :typing] {:kind :filled :statement "checked"})
        partial {:mission (assoc example/two :rows [done example/other]
                                 :want-of {"initial" #{0 1} "other" #{1 2}}) :trail []}
        complete (assoc-in partial [:mission :rows 1 :hole :typing] {:kind :filled :statement "done"})
        aside (assoc-in partial [:mission :rows 1 :scope] :set-aside)]
    (doseq [[saved credited delivered report] [[partial #{0 1} false [:partial #{"other"}]]
                                             [complete #{0 1 2} true :delivered]
                                             [aside #{0 1} true :delivered]]]
      (is (= credited (click/finish saved)))
      (is (= delivered (click/delivered saved)))
      (is (= report (start/report (:mission saved) (click/finish saved)))))))

(deftest run-rejected
  ;; run_rejected. A valid inadequate typing is a typing entry.
  (let [a (:saved (click/click fresh decline))
        b (:saved (click/click a retry))
        c (:saved (click/click b passing))
        input (first fixture/fixtures)
        refused (expected-typing input negative 1/10 {:kind :untyped})
        accepted (expected-typing input (expected-observation "proposal" :adequate ["name-alt" "name-v1"])
                                  9/10 {:kind :typed :statement "proposal"})]
    (is (= (assoc fresh :trail [refused]) a))
    (is (= 1/10 (click/typing-belief a "initial")))
    (is (= 9/10 (click/typing-belief b "initial")))
    (is (= 1/2 (click/typing-belief c "other")))
    (is (= typing (:selected (click/choose a))))
    (is (= [refused accepted [:fill "proposal" pass 1/2 9/10]] (:trail c)))
    (is (click/delivered c))))

(deftest mismatch-keeps-typing
  ;; fillClick, recordedMismatch. Only the scalar changes.
  (is (= (expected-state (first fixture/fixtures) [:single "x"]
                         {:kind :typed :statement "proposal"} 1/10
                         [[:fill "proposal" mismatch 1/2 1/10]])
         (click/apply typed fill failing))))

(deftest run-failed-fill
  ;; run_failed_fill, retryScore and retryOrder. Evaluate
  ;; .18 log(297/400) + .82 log(1353/50) - .9 log(.9) - .1 log(.1).
  (let [one (:saved (click/click fresh accept))
        failed (:saved (click/click one failing))
        crumb (expected-typing (first fixture/fixtures) positive 9/10
                               {:kind :typed :statement "proposal"})]
    (is (= (expected-state (first fixture/fixtures) [:single "x"] {:kind :typed :statement "proposal"}
                           1/10 [crumb [:fill "proposal" mismatch 1/2 1/10]]) failed))
    (assert-decision (click/choose failed) :stop fill 2.975897570545463 0.4569723907031656 0.5430276092968345)
    (is (= failed (:saved (click/click failed :nothing))))
    (is (= 1/2 (click/update 1/10 :passing-witness)))
    (is (= 9/10 (get-in (click/click (assoc-in one [:mission :rows 0 :belief] nil) passing)
                         [:saved :mission :rows 0 :belief])))
    (is (= 1/10 (click/update 1/2 :recorded-mismatch)))
    (is (= 9/10 (click/update 1/2 :passing-witness)))
    ;; Apply still accepts a supplied action below the typing threshold.
    (let [after (click/apply failed fill passing)]
      (is (= 1/2 (get-in after [:mission :rows 0 :belief])))
      (is (click/delivered after)))))

(deftest zero-score
  ;; zeroScore and zeroOrder. G = log(33/2) + .7 log(2).
  (let [saved (assoc-in typed [:mission :rows 0 :belief] 0)
        decision (click/choose saved)
        scores (by-action decision)]
    (is (= [fill :stop] (click/actions saved)))
    (is (= :stop (:selected decision)))
    (is (encloses? (:g (scores fill)) 3.2885634072984966))
    (is (encloses? (:g (scores :stop)) 2.803360380906535))))

(deftest wrong-hole-and-invalid-receipts
  ;; wrong_hole and the rejection branch of apply.
  (let [one (:saved (click/click fresh accept))
        changes [[:judge "author"] [:evidence :author-assertion]
                 [:instrument (assoc (:instrument pass) :revision "other")]
                 [:instrument (assoc (:instrument pass) :reliability 1)]
                 [:hole-id "other"]]]
    (doseq [[key value] changes]
      (let [bad-fill (assoc-in passing [2 key] value)]
        (is (= (update-in one [:trail] conj [:rejected fill bad-fill])
               (:saved (click/click one bad-fill))))))
    (doseq [[before action verdict] [[fresh typing (assoc-in accept [1 :fit :judge] "author")]
                                     [fresh typing (assoc-in accept [1 :fit :verdict] :does-not)]
                                     [fresh typing (assoc-in accept [1 :fit :cite :unit :end-byte] 15)]
                                     [fresh typing passing] [fresh typing :nothing]
                                     [one fill [:fill "other" pass]] [one fill accept] [one fill :nothing]
                                     [one typing accept] [fresh fill passing]
                                     [fresh [:type-hole "other"] accept] [one [:attempt-fill "other"] passing]
                                     [fresh :stop accept]]]
      (is (= (update-in before [:trail] conj [:rejected action verdict])
             (click/apply before action verdict))))
    (doseq [[before action verdict] [[fresh typing accept] [one fill passing]]
            [path value] [[[:scope] :set-aside] [[:hole :resolver] {:kind :operator}]]]
      (let [unavailable (assoc-in before (into [:mission :rows 0] path) value)]
        (is (= (update-in unavailable [:trail] conj [:rejected action verdict])
               (click/apply unavailable action verdict)))))
    (doseq [bad [nil [] :empty [:typing {}] [:fill "proposal"] [:fill "proposal" (dissoc pass :judge)]
                 [:typing {:proposal "proposal" :verdict :adequate :evidence pass}]
                 (update-in accept [1 :fit] dissoc :pattern)
                 (update-in accept [1 :fit :cite] dissoc :unit)
                 (assoc-in accept [1 :verdict] :unknown) (assoc-in passing [2 :value] :unknown)]]
      (is (= {:error :invalid-verdict :saved one} (click/click one bad) (click/apply one fill bad))))))

(deftest done-stays
  ;; done_stays, delivered and apply on stop with nothing.
  (let [complete (:saved (click/click typed passing))
        aside (assoc-in fresh [:mission :rows 0 :scope] :set-aside)
        operator (assoc-in fresh [:mission :rows 0 :hole :resolver] {:kind :operator})]
    (doseq [verdict [accept passing :nothing]]
      (is (= {:decision {:selected :done :actions []} :saved complete}
             (click/click complete verdict))))
    (is (= {:decision {:selected :done :actions []} :saved aside} (click/click aside :nothing)))
    (is (= :stop (get-in (click/click operator :nothing) [:decision :selected])))
    (is (= operator (:saved (click/click operator :nothing))))
    (is (= typing (:selected (click/choose (assoc-in fresh [:mission :entry :delivered] true)))))))

(deftest resume-run
  ;; resume_run, also replay a failed fill and a rejected receipt.
  (let [input (first fixture/fixtures)
        one (:saved (click/click fresh accept))]
    (doseq [before [one (:saved (click/click one failing))
                    (:saved (click/click one [:fill "wrong" pass]))]]
      (let [saved (edn/read-string (pr-str before))
            resumed (click/resume input saved)]
        (is (= before saved (:saved resumed)))
        (is (= (click/click before passing) (click/click (:saved resumed) passing)))))))

(deftest decision-and-check
  ;; click = apply s (choose s) v. The receipt is absent from the trial.
  (let [result (click/click fresh accept)
        choose click/choose
        seen (atom [])]
    (with-redefs [click/choose (fn [saved] (swap! seen conj saved) (choose saved))]
      (click/click fresh accept)
      (click/click fresh :nothing))
    (is (= [fresh fresh] @seen))
    (is (= (:decision result) (:decision (click/click fresh decline))
           (:decision (click/click fresh :nothing))))
    (is (= {:valid? false :failures #{:saved}}
           (click/check fresh accept (assoc-in result [:saved :mission :rows 0 :belief] 1/10))))
    (is (= {:valid? false :failures #{:decision}}
           (click/check fresh accept (update-in result [:decision :actions 0 :g :lo] inc))))
    (is (false? (:valid? (click/check fresh decline result))))
    (with-redefs [step/run-trial (constantly {:refusal [:trial :invalid-certificate]})]
      (is (= {:build-error [:trial :invalid-certificate] :saved fresh} (click/click fresh accept))))))

(deftest covered
  ;; Covered.ties and stuck. The build's row order supplies the two
  ;; minimisers assumed by the theorem.
  (let [initial {:mission example/two :trail []}
        offer (-> (example/verdict :adequate)
                  (assoc-in [1 :fit :square :then] #{0 1})
                  (assoc-in [1 :fit :statement] "Check both facts")
                  (assoc-in [1 :receipt] "review"))
        witness [:fill "Check both facts" pass]
        one (click/click initial offer)
        two (click/click (:saved one) witness)
        done (:saved two)
        other-typing [:type-hole "other"]]
    (doseq [[result first-action] [[one typing] [two fill]]]
      (let [decision (:decision result)
            scores (by-action decision)
            g (:g (scores first-action))]
        (is (= #{first-action other-typing :stop} (set (keys scores))))
        (is (= #{first-action other-typing} (:tied decision)))
        (is (= first-action (:selected decision)))
        (is (= g (:g (scores other-typing))))
        (is (encloses? g 2.088722583458065))
        (is (encloses? (:g (scores :stop)) 2.803360380906535))
        (is (< (:hi g) (get-in scores [:stop :g :lo])))))
    (is (= [false false true] (mapv click/delivered [initial (:saved one) done])))
    (is (= [:stop] (click/actions done)))
    (is (= :done (:selected (click/choose done))))
    (is (= example/other (get-in done [:mission :rows 1])))
    (is (click/settled? done example/other))
    (is (= #{0 1} (click/finish done)))
    (is (= {1 ["initial"]} (click/sources done example/other)))
    (is (= done (:saved (click/click done offer))))
    ;; These order controls are observations of the build, outside stuck.
    (let [swapped (update-in initial [:mission :rows] rseq)
          rejected (click/click swapped offer)
          wrong-row (assoc-in (example/verdict :adequate) [1 :fit] example/second-pattern)]
      (is (= other-typing (get-in rejected [:decision :selected])))
      (is (= (assoc swapped :trail [[:rejected other-typing offer]]) (:saved rejected)))
      (is (false? (click/delivered (:saved rejected))))
      (is (= (assoc initial :trail [[:rejected typing wrong-row]])
             (:saved (click/click initial wrong-row)))))))

(deftest held-sources
  ;; sources, agrees and noWork. Fact 0 is stated, 1 has two filled
  ;; witnesses, and 2 has both kinds. The set-aside row supplies nothing.
  (let [done (assoc-in example/row [:hole :typing] {:kind :filled :statement "checked"})
        second-done (assoc-in done [:hole :id] "second")
        aside (-> done (assoc :scope :set-aside) (assoc-in [:hole :id] "aside"))
        waiting (assoc-in example/other [:hole :typing] {:kind :typed :statement "proposal"})
        saved {:mission (assoc example/two :rows [done second-done aside waiting]
                              :stated #{0 2 :unused}
                              :want-of {"initial" #{1 2} "second" #{1}
                                        "aside" #{1 3} "other" #{0 1 2}})
               :trail []}]
    (is (= #{0 1 2 :unused} (click/finish saved)))
    (is (= {0 :stated 1 ["initial" "second"] 2 :stated} (click/sources saved waiting)))
    (is (false? (click/settled? saved aside)))
    (is (nil? (click/sources saved aside)))
    (is (click/settled? saved waiting))
    (is (= :delivered (start/report (:mission saved) (click/finish saved))))
    (is (click/delivered saved))
    (is (= [:stop] (click/actions saved)))
    (is (= :done (:selected (click/choose saved))))
    (let [outstanding (assoc-in saved [:mission :want-of "other"] #{3})]
      (is (false? (click/delivered outstanding)))
      (is (= [[:attempt-fill "other"] :stop] (click/actions outstanding))))
    ;; Stated facts alone settle both original rows without work.
    (let [stated {:mission (assoc example/two :stated #{0 1}) :trail []}]
      (is (click/delivered stated))
      (is (= #{0 1} (click/finish stated)))
      (is (= [:stop] (click/actions stated)))
      (is (= {:decision {:selected :done :actions []} :saved stated}
             (click/click stated :nothing))))
    ;; apply still accepts an explicitly supplied action outside the menu.
    (let [covered (assoc-in typed [:mission :stated] #{:unit})]
      (is (= [:stop] (click/actions covered)))
      (is (= :filled (get-in (click/apply covered fill passing) [:mission :rows 0 :hole :typing :kind]))))))

(deftest previous-menu
  ;; previous, typeG and stopG. A set-aside row supplies no facts.
  ;; The other row remains available, with the original scores.
  (let [aside (assoc-in fresh [:mission :rows 0 :scope] :set-aside)
        aside-filled (assoc-in aside [:mission :rows 0 :hole :typing] {:kind :filled :statement "old"})
        still-open (-> aside-filled
                       (update-in [:mission :rows] conj example/other)
                       (assoc-in [:mission :want-of "other"] #{:unit}))]
    (doseq [s [aside aside-filled (assoc-in fresh [:mission :rows] [])]]
      (is (click/delivered s))
      (is (= [:stop] (click/actions s)))
      (is (= :done (:selected (click/choose s)))))
    (is (false? (click/delivered still-open)))
    (is (= [[:type-hole "other"] :stop] (click/actions still-open)))
    (assert-decision (click/choose still-open) [:type-hole "other"] [:type-hole "other"] 2.088722583458065
                     0.6714251324423679 0.3285748675576321)))
