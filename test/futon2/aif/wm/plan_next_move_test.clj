(ns futon2.aif.wm.plan-next-move-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.efe :as efe]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-start-test :as start-fixture]
            [futon2.aif.wm.lifecycle-first-fit-test :as fit]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-split-move :as split-move]
            [futon2.aif.wm.lifecycle-split-move-test :as example]
            [futon2.aif.wm.lifecycle-split-test :as parts]
            [futon2.aif.wm.plan-move :as planned]
            [futon2.aif.wm.plan-next-move :as move]
            [futon2.aif.wm.plan-split-row :as split]
            [futon2.aif.wm.plan-split-row-test :as split-test]
            [futon2.aif.wm.plan-typing-choice :as plan]
            [futon2.aif.wm.plan-typing-choice-test :as fixture]
            [futon2.aif.wm.start-table :as start-table]
            [futon2.aif.wm.start-table-test :as learning]))

(defn- decision [view saved horizon]
  ;; offered, planOffered and handOffered.
  (let [result (move/choose view saved horizon)
        action (:selected result)
        menu (click/actions view saved)]
    (is (or (= :done action) (some #{action} menu)))
    (when-not (= :done action)
      (is (= menu (:menu result)))
      (is (= :stop (peek (:menu result)))))
    (doseq [trial (keep result [:plan :hole])]
      (is (= :valid (get-in trial [:certificate :run])))
      (is (every? (set (conj menu :hand-over)) (:tied trial))))
    result))

(defn- masses [result]
  (mapv (comp double :lo) (get-in result [:plan :record :step 0 :engine-action :masses])))

(defn- close-to? [expected result]
  (let [actual (masses result)]
    (and (= (count expected) (count actual))
         (every? true? (map #(< (Math/abs (- %1 %2)) 0.0000005) expected actual)))))

(deftest fresh-shape-and-one-fit
  ;; Example.freshShape, oneFit. V-LEAN-85 answer 8 supplies the calculated masses.
  (doseq [[saved action] [[ex/fresh ex/fitting] [ex/fitted ex/typing]]]
    (let [result (decision ex/view saved 4)]
      (is (= action (:selected result)))
      (is (= [action] (get-in result [:plan :tied])))
      (is (close-to? [0.885141 0.114859] result))
      (is (nil? (:hole result)))))
  (let [done (click/apply ex/view ex/typed ex/fill ex/passing)]
    (with-redefs [plan/choose-with-menu (fn [& _] (throw (ex-info "trial on delivery" {})))]
      (is (= {:selected :done :saved done :horizon 4} (decision ex/view done 4))))))

(deftest ordered-requests
  ;; order, first. The same two requests tie under permutation.
  (let [saved (assoc fixture/mixed-menu :trail [])
        other (update-in saved [:mission :rows] (comp vec reverse))
        requests [[:fit-row "initial"] [:fit-row "other"]]]
    (doseq [[s order] [[saved requests] [other (vec (reverse requests))]]]
      (let [result (decision fixture/view s 4)]
        (is (= (first order) (:selected result)))
        (is (= order (get-in result [:plan :tied])))
        (is (= :listed-order (get-in result [:plan :tie-order])))
        (is (close-to? [0.487074 0.487074 0.025851] result))
        (is (nil? (:hole result)))))))

(deftest greatest-first-mass
  ;; The alt THEN gives only 2. Initial owes 0, so that key must
  ;; not contribute to any of the first-move masses.
  (let [saved (assoc fixture/saved :mission fit/two)
        result (decision fixture/view saved 3)
        best (apply max-key #(get-in % [:mass :lo]) (get-in result [:plan :plans]))
        expected [:type-hole "initial" (:pattern fit/pattern)]]
    (is (= [expected [:fit-row "other"] :stop] (:menu result)))
    (is (close-to? [0.502120 0.420386 0.077494] result)
        (str "First-move masses " (masses result)))
    (is (= [:add-square 0] (first (:plan best))))
    (is (= expected (:selected result)))
    (is (= [expected] (get-in result [:plan :tied])))))

(deftest greatest-sum-not-best-plan
  ;; tied and winners. Two covering fits on initial and a request on other.
  ;; The best single plan starts with a typing. The sum over the plans that
  ;; share a first move picks the request.
  (let [[full alt] (:catalogue fixture/forecast-input)
        alt (assoc-in alt [:square :then] #{0 2})
        saved (assoc fixture/saved :mission fit/two
                     :trail (mapv fixture/fitted-note [full alt]))
        result (decision fixture/view saved 3)
        best (apply max-key #(get-in % [:mass :lo]) (get-in result [:plan :plans]))]
    (is (= [[:type-hole "initial" (:pattern full)] [:type-hole "initial" (:pattern alt)]
            [:fit-row "other"] :stop]
           (:menu result)))
    (is (= :add-square (ffirst (:plan best))))
    (is (not= [:add-square 2] (first (:plan best))))
    (is (= [:fit-row "other"] (:selected result)))
    (is (= [[:fit-row "other"]] (get-in result [:plan :tied])))
    (is (every? #(> (nth (masses result) 2) %) (map (masses result) [0 1 3]))
        (str "First-move masses " (masses result)))))

(deftest hand-and-return
  ;; sameScore, returns, noAttempt. The attempt stays offered after the failure.
  (let [failed (click/apply ex/view ex/typed ex/fill ex/failing)]
    (is (= 1/10 (get-in failed [:mission :rows 0 :belief])))
    (doseq [[saved action] [[ex/typed ex/fill] [failed :stop]]]
      (let [result (decision ex/view saved 4)]
        (is (= [:hand-over] (get-in result [:plan :tied])))
        (is (= [action] (get-in result [:hole :tied])))
        (is (= action (:selected result)))
        (is (= (:actions (click/choose ex/view saved)) (get-in result [:hole :actions])))))
    (is (empty? (plan/attempts ex/view failed)))))

(deftest writes-wait
  ;; writes and handOver. A write is outside the trial and waits for other work.
  (let [waiting (click/apply ex/view ex/fresh ex/fitting ex/none-answer)
        result (decision ex/view waiting 4)
        other (assoc-in (get-in waiting [:mission :rows 0]) [:hole :id] "other")
        two (-> waiting (update-in [:mission :rows] conj other)
                (assoc-in [:mission :want-of "other"] #{:other}))]
    (is (= ex/writing (:selected result)))
    (is (= [:stop] (get-in result [:hole :tied])))
    (is (= [:fit-row "other"] (:selected (decision ex/view two 4))))
    (is (empty? (#'move/writes [ex/writing [:fit-row "other"] :stop])))
    (is (empty? (#'move/writes [ex/writing ex/typing :stop])))))

(deftest restricted-trial
  ;; holeMenu, sameScore. A typing must not enter this trial even if offered.
  (let [other (assoc-in (get-in ex/fitted [:mission :rows 0]) [:hole :id] "other")
        saved (-> ex/fitted (update-in [:mission :rows] conj other)
                  (assoc-in [:mission :want-of "other"] #{:other})
                  (assoc-in [:mission :rows 1 :hole :typing] {:kind :typed :statement "other"}))
        menu (click/actions ex/view saved)
        result (#'move/hand-over {:saved saved} menu)
        scores (ex/by-action (click/choose ex/view saved))]
    (is (= [ex/typing [:attempt-fill "other"] :stop] menu))
    (is (= [[:attempt-fill "other"] :stop] (mapv :action (get-in result [:hole :actions]))))
    (doseq [{:keys [action g]} (get-in result [:hole :actions])]
      (is (= g (:g (scores action)))))))

(deftest tie-order
  ;; ordered and first. No certified attempt/stop tie was found. The two
  ;; neighbouring millionths straddle the crossing. Test ordering directly.
  (doseq [[b action] [[162759/1000000 :stop] [162760/1000000 ex/fill]]]
    (let [saved (assoc-in ex/typed [:mission :rows 0 :belief] b)]
      (is (= action (:selected (step/run-trial (click/trial-on saved [ex/fill :stop])))))))
  ;; The winners arrive as a vector (house style: no set of vectors), here in
  ;; the reverse of menu order; :tied must still follow the menu.
  (let [tied (#'move/ordered {} [ex/fill :stop] [:stop ex/fill])]
    (is (= [ex/fill :stop] (:tied tied)))
    (is (= :listed-order (:tie-order tied))))
  ;; A supplied winning set exercises the order even when hand-over ties.
  (let [trial {:entries [{:kind :request :row "initial"}]
               :selected #{[:hand-over] [:add-square 0]}}]
    (with-redefs [plan/choose-with-menu (constantly {:menu [ex/fitting :stop] :plan trial})]
      (let [result (move/choose ex/view ex/fresh 2)]
        (is (= [ex/fitting :hand-over] (get-in result [:plan :tied])))
        (is (= ex/fitting (:selected result)))
        (is (nil? (:hole result)))))))

(deftest refusals
  (is (= [:plan :invalid-horizon] (:refusal (move/choose ex/view ex/fresh 1))))
  (with-redefs [step/run-trial (constantly {:refusal :bad-trial})]
    ;; A typed row also needs a trial for the plan's attempt forecast.
    (is (= [:plan [:attempt-trial :bad-trial]]
           (:refusal (move/choose ex/view ex/typed 2))))
    (let [saved (click/apply ex/view ex/fresh ex/fitting ex/none-answer)
          result (move/choose ex/view saved 2)]
      (is (= [:hole :bad-trial] (:refusal result)))
      (is (nil? (:selected result)))
      (is (false? (move/check ex/view saved 2 result))))))

(deftest replay
  (let [result (decision ex/view ex/fresh 2)
        check #(move/check ex/view ex/fresh 2 %)]
    (is (check result))
    (is (false? (check (assoc result :selected :stop))))
    (is (false? (check (assoc-in result [:plan :tied] [:hand-over]))))
    (is (false? (check (assoc-in result [:plan :record :step 0 :engine-action :masses 0 :lo] 0))))
    (is (false? (move/check ex/view (assoc-in ex/fresh [:mission :rows 0 :belief] 1/10) 2 result))))
  (let [result (decision ex/view ex/typed 2)]
    (is (move/check ex/view ex/typed 2 result))
    (is (false? (move/check ex/view ex/typed 2 (assoc-in result [:hole :trial :stop] 0))))))

(deftest covers-and-replays-menu
  ;; SituatedNextMove.ordered and covers. In the reverse fixture the
  ;; click order is different from sorting by row id.
  (let [two (-> fixture/mixed-menu (assoc :trail []) (update-in [:mission :rows] (comp vec reverse)))
        operator (assoc-in ex/fresh [:mission :rows 0 :hole :resolver] {:kind :operator})
        actions click/actions
        calls (atom [])
        result (with-redefs [click/actions (fn [v s] (swap! calls conj s) (actions v s))]
                 (move/choose fixture/view two 3))
        stop-only (decision ex/view operator 2)]
    (is (= [two] @calls))
    (is (= [[:fit-row "other"] [:fit-row "initial"] :stop] (:menu result)))
    (is (= (pop (:menu result)) (get-in result [:plan :tied])))
    (is (= [:stop] (:menu stop-only)))
    (is (= :stop (:selected stop-only)))
    (is (= result (edn/read-string (pr-str result))))
    (is (move/check fixture/view two 3 (edn/read-string (pr-str result))))
    (doseq [bad [(dissoc result :menu) (update result :menu pop)
                 (assoc result :menu [[:fit-row "initial"] [:fit-row "other"] :stop])
                 (update-in result [:plan :state-names 0 :adequacy] not)
                 (update-in result [:plan :observation-names] (comp vec reverse))]]
      (is (false? (move/check fixture/view two 3 bad)))))
  (let [before (decision ex/view ex/fresh 2)
        after (click/apply ex/view ex/fresh (:selected before) ex/fit-reply)]
    (is (= [ex/fitting :stop] (:menu before)))
    (is (= [ex/typing :stop] (click/actions ex/view after)))
    (is (false? (move/check ex/view ex/fresh 2 (assoc before :menu (click/actions ex/view after)))))))


(deftest split-choices
  ;; WholeClickSplitMoves.asks, questionAgain, writePlan, reviewPlan.
  ;; The orders are proved. The numerical scores are independent
  ;; calculations, compared individually to six decimal places.
  (let [supply [ex/p example/q]
        request {#{} 91/100 #{true false} 9/100}
        question {#{} 3/4 #{true false} 1/4}
        review (zipmap split-test/outcomes split-test/masses)]
    (doseq [[view saved action kind gain score]
            [[example/view example/refused-on-list example/ask :question question 38.317888]
             [example/written-view example/sent example/ask :question question 38.317888]
             [example/written-view example/drafted example/review :split review 38.340287]]]
      (let [result (planned/decide-move view saved supply 4)
            decision (:decision result)
            trial (:plan decision)
            entries (:entries trial)
            candidates (move/extra view saved)
            prediction (split/prediction view saved candidates)]
        (is (= :act (:kind result)))
        (is (= action (:action result) (:selected decision)))
        (is (= [] (:plan-ties result) (:hole-ties result)))
        (is (= [action] (:tied trial)))
        (is (= (if (= :question kind) [action ex/fitting :stop] [ex/fitting :stop action])
               (:menu decision)))
        (is (= {:value 1/2 :provisional? true} (:proposal-adequacy decision)))
        (is (= [:request kind] (mapv :kind entries)))
        (is (= ["initial" "initial"] (mapv :row entries)))
        (is (= [#{true false} #{true false}] (mapv :yield entries)))
        (is (= request (prediction (split-test/build 0) #{})))
        (is (= gain (prediction (split-test/build 1) #{})))
        (is (= [[:add-square 0] [:add-square 1] [:hand-over]]
               (mapv (comp first :plan) (:plans trial))))
        (doseq [[p expected] (map vector (:plans trial) [39.540594 score 40.909235])]
          (is (< (Math/abs (- expected (double (get-in p [:full-g :lo])))) 0.000001)))
        (is (planned/check view saved supply 4 result))
        (is (move/check view saved 4 decision))
        (doseq [bad [(update decision :menu pop)
                     (update-in decision [:plan :entries] pop)
                     (assoc-in decision [:proposal-adequacy :value] 1/3)
                     (dissoc decision :proposal-adequacy)
                     (assoc-in decision [:plan :plans 1 :full-g :lo] 0)]]
          (is (not (move/check view saved 4 bad))))))
    (let [write (move/choose example/view example/denied 4)]
      (is (= [] (move/extra example/view example/denied)))
      (is (= ex/writing (:selected write)))
      (is (= [ex/writing :stop] (:menu write)))
      (is (nil? (:proposal-adequacy write))))))

(deftest accepted-choices
  ;; WholeClickSplitMoves.noEntries, choices. A passing fill of A
  ;; leaves B as the sole attempt on the next step.
  (let [v example/written-view
        a [:attempt-fill "A"]
        b [:attempt-fill "B"]
        after (split-move/apply v example/accepted a
                                [:fill "Show true" (assoc ex/pass :hole-id "A" :artifact-revision "fill") [] nil])]
    (doseq [[s action menu] [[example/accepted a [a b :stop]] [after b [b :stop]]]]
      (let [result (planned/decide-move v s [example/q] 4)
            decision (:decision result)]
        (is (= [] (move/extra v s) (:plan-ties result) (:hole-ties result)))
        (is (= action (:action result)))
        (is (= menu (:menu decision) (mapv :action (get-in decision [:hole :actions]))))
        (is (= [:hand-over] (get-in decision [:plan :tied])))
        (is (nil? (:proposal-adequacy decision)))))))

(deftest draft-order
  ;; proposalOrder. Identical gain laws tie exactly. Only the trail
  ;; order breaks the tie. Each proposal gets its own part names.
  (let [v example/written-view
        first-draft example/offered-draft
        other (-> first-draft (assoc :name "second")
                  (assoc-in [:parts 0 :id] "X") (assoc-in [:parts 1 :id] "Y"))
        second-action [:split-by "initial" "second"]
        run (fn [ds]
              (let [s (split-move/apply v example/sent example/ask [:proposals ds])
                    result (planned/decide-move v s [example/q] 4)
                    actions (mapv move/split-action ds)]
                (is (= ds (move/extra v s)))
                (is (= (into [ex/fitting :stop] actions) (get-in result [:decision :menu])))
                (is (= actions (:plan-ties result)))
                (is (= [] (:hole-ties result)))
                (is (= (first actions) (:action result)))
                (is (planned/check v s [example/q] 4 result))
                (mapv :mass (get-in result [:decision :plan :plans]))))
        forward (run [first-draft other])
        backward (run [other first-draft])]
    (is (= example/review (move/split-action first-draft)))
    (is (= second-action (move/split-action other)))
    (is (= forward backward))
    (is (= (forward 1) (forward 2)))))

(deftest extra-conditions
  (let [v example/written-view
        stale (assoc-in example/drafted [:mission :rows 0 :belief] 1/10)
        writing (click/apply v example/drafted ex/fitting ex/none-answer)]
    (is (= ["initial"] (move/extra v stale) (move/extra v example/sent)))
    (is (= [] (move/extra v writing)))
    (is (= ex/writing (:selected (move/choose v writing 4))))
    (is (= [example/offered-draft] (move/extra v example/drafted)))
    (is (= ["initial"] (move/extra example/view example/on-list)))
    (is (= [] (move/extra example/view ex/fresh)
           (move/extra (assoc v :text-hash "other") example/drafted)))))

(deftest extra-tie-order
  ;; ordered and handOver. Supply an exact winning set to exercise
  ;; all three places. The question precedes its own request.
  (let [trial {:entries [{:kind :request :row "initial"} {:kind :question :row "initial"}]
               :selected #{[:hand-over] [:add-square 1] [:add-square 0]}}
        menu [ex/fitting :stop]]
    (with-redefs [split/choose-with-menu (constantly {:menu menu :plan trial})]
      (let [result (planned/decide-move example/view example/refused-on-list [] 4)]
        (is (= [example/ask ex/fitting :hand-over] (:plan-ties result)))
        (is (= example/ask (:action result)))
        (is (= [] (:hole-ties result)))))
    (with-redefs [split/choose-with-menu (constantly {:menu menu :plan (assoc trial :selected [:hand-over])})]
      (let [result (move/choose example/view example/refused-on-list 4)]
        (is (= [:stop] (mapv :action (get-in result [:hole :actions]))))
        (is (= :stop (:selected result)))))))

(deftest ordinary-path
  ;; ordinaryMenu and ordinaryTrial. No split builder is needed.
  (let [calls (atom [])
        build split/choose-with-menu]
    (with-redefs [split/choose-with-menu (fn [v s candidates h]
                                          (swap! calls conj candidates)
                                          (build v s candidates h))]
      (doseq [s [ex/fresh ex/fitted ex/typed example/denied]]
        (let [v example/view
              {:keys [plan menu]} (plan/choose-with-menu v s 3)
              result (move/choose v s 3)]
          (is (= [] (move/extra v s)))
          (is (= menu (:menu result)))
          (is (= plan (dissoc (:plan result) :tied :tie-order)))
          (is (not (contains? result :proposal-adequacy)))))
      (is (empty? @calls)))))

(deftest separate-requests
  (let [v example/view
        no [:no-answer {:who "writer" :words "I did not write one"}]
        declined (click/apply v example/denied ex/writing no)
        pending (click/apply example/written-view example/drafted example/ask no)]
    (is (= ex/writing (:selected (move/choose v example/denied 4))))
    (is (= [:stop] (click/actions v declined)))
    (is (= ["initial"] (move/extra v declined)))
    (is (= example/ask (:selected (move/choose v declined 4))))
    (is (= [example/offered-draft] (move/extra example/written-view pending)))
    (is (= example/review (:selected (move/choose example/written-view pending 4))))
    ;; oldEntries and oldChoice. The ordinary trial is identical, including
    ;; the scores and masses, when neither request has been declined.
    (doseq [s [ex/fresh ex/fitted ex/typed example/denied]]
      (let [other (click/apply v s [:write-pattern "other"] no)]
        (is (= (move/choose v s 3)
               (-> (move/choose v other 3) (assoc :saved s) (assoc-in [:plan :saved] s))))))))


(deftest cross-row-order
  ;; V-LEAN-121 crossRow. Supply tied winners without running a trial.
  (let [a [:fit-row "a"]
        b [:fit-row "b"]
        question [:ask-split "a"]
        other [:ask-split "c"]
        review [:split-by "d" "draft"]
        menu (move/before-fit [a b :stop] [question other review])
        trial {:entries [{:kind :request :row "a"} {:kind :request :row "b"}
                         {:kind :question :row "a"}]
               :selected #{[:add-square 1] [:add-square 2]}}]
    (is (= [question a b :stop other review] menu))
    (is (= [question b] (:tied (#'move/winners trial menu))))))


(defn supplied-today [view saved]
  (plan/today saved (plan/mission-entries view saved (click/actions view saved))))

(deftest explicit-today-agrees
  ;; SituatedChancesChoice.asToday, across ordinary, split and hole trials.
  (let [delivered (click/apply ex/view ex/typed ex/fill ex/passing)]
    (doseq [[view saved] [[ex/view ex/fresh] [ex/view ex/fitted] [ex/view ex/typed]
                          [example/view example/on-list]
                          [example/written-view example/drafted]
                          [ex/view delivered]]
            :let [old (move/choose view saved 4)
                  supplied (move/choose view saved 4 (supplied-today view saved))]]
      (is (= old supplied))
      (is (= (pr-str old) (pr-str supplied))))))

(defn- quoted-case []
  (let [judged (update parts/conditions :conditions #(vector (first %)))
        start (:saved (click/resume (first start-fixture/fixtures) true nil judged))
        pattern (-> parts/narrow-pattern
                    (assoc :square {:if #{} :however #{false} :because #{} :then #{false}})
                    (assoc :cite {false {:start-byte 0 :end-byte 14}}))
        saved (click/apply example/view start ex/fitting
                           [:fit [[pattern "One fact" click/fit-yes]]])]
    saved))

(deftest supplied-request-and-question
  ;; SituatedChancesChoice.QuotedExample.near and changes.
  (let [saved (quoted-case)
        view example/view
        today (supplied-today view saved)
        request-zero (assoc-in today [:request "initial"] 0)
        question-zero (assoc-in today [:question "initial"] 0)
        result (move/choose view saved 4 request-zero)]
    (is (= [example/ask ex/fitting] (get-in (move/choose view saved 4 today) [:plan :tied])))
    (is (= [example/ask] (get-in result [:plan :tied])))
    (is (= [ex/fitting] (get-in (move/choose view saved 4 question-zero) [:plan :tied])))
    (is (move/check view saved 4 result request-zero))
    (is (false? (move/check view saved 4 result today)))
    (is (false? (move/check view saved 4 result)))))

(deftest supplied-typing-changes-choice
  ;; LifecycleStartChoice.PlanExample.planChanges and planNear.
  (let [saved (-> (fixture/mixed 1/2)
                  (assoc-in [:mission :want-of "other"] #{0 1})
                  (update :trail conj [:fill "Jobs clash." (assoc ex/mismatch :hole-id "other")
                                       1/2 1/10 [] nil]))
        today (supplied-today fixture/view saved)
        typing [:type-hole "initial" (:pattern fit/alt)]
        hand-over [:attempt-fill "other"]]
    (doseq [[q action] [[1/4 typing]
                        [4636325677109741/22900393954296100 typing]
                        [151359400512612182958873268214597/780201685623744993419625646474500 hand-over]
                        [13/100 hand-over]]]
      (let [given (assoc today :typing [q])
            choice (move/choose fixture/view saved 4 given)]
        (is (= action (:selected choice)))
        (is (= (if (= hand-over action) :hand-over action)
               (first (get-in choice [:plan :tied]))))))))

(defn- hole-score-enclosure [model index]
  ;; Bound the logs at outward endpoints. The observation and state
  ;; probabilities used as weights remain exact.
  (let [policy [index]
        received [{:kind :said :value 0}]
        observed (assoc model :D (belief/belief-under model policy received 0))
        p (belief/predicted-outcomes observed policy 1)
        preference (model/preference-at observed 1)
        risk (reduce real/add-interval {:lo 0 :hi 0}
                     (for [[q c] (map vector p preference) :when (pos? q)]
                       (let [ratio (/ q c)
                             bounds (real/round-outward 32 {:lo ratio :hi ratio})]
                         (real/scale-interval
                          q {:lo (:lo (real/ln-interval 10 (:lo bounds)))
                             :hi (:hi (real/ln-interval 10 (:hi bounds)))}))))]
    (real/add-interval risk (efe/step-ambiguity 10 observed policy 1))))

(deftest supplied-hole-beliefs-change-choice
  ;; LifecycleStartChoice.twoOffers, near and changes.
  (let [older (-> (get-in ex/typed [:mission :rows 0])
                  (assoc-in [:hole :id] "other")
                  (assoc :belief 1/4))
        newer (assoc-in (get-in ex/typed [:mission :rows 0]) [:hole :id] "another")
        saved (-> ex/typed
                  (assoc-in [:mission :rows] [older newer])
                  (assoc-in [:mission :want-of] {"other" #{:old} "another" #{:new}}))
        today (supplied-today ex/view saved)
        menu (click/actions ex/view saved)
        after (fn [n]
                (start-table/start learning/settings
                                   (nth (iterate #(start-table/add learning/settings % learning/miss)
                                                 (start-table/seed learning/settings)) n)))]
    (is (= [:attempt-fill "another"] (:selected (move/hand-over {:saved saved} menu today))))
    ;; At 13 and 14 misses the exact priors have thousands of digits.
    ;; Check separation on the same intended model without a run record.
    (doseq [[b winner] [[(after 13) 1] [(after 14) 0]]]
      (let [given (assoc-in today [:fill "another"] b)
            model (:model (engine/begin (move/hole-model saved menu given)))
            scores (mapv #(hole-score-enclosure model %) [0 1 2])]
        (is (= [[:attempt-fill "other"] [:attempt-fill "another"] :stop]
               (:actions model)))
        (is (every? zero? (mapcat identity (:novelty model))))
        (doseq [i (remove #{winner} [0 1 2])]
          (is (= :lt (real/interval-compare (scores winner) (scores i)))))))))

(deftest supplied-fill-readers
  (let [saved ex/typed
        menu (click/actions ex/view saved)
        today (supplied-today ex/view saved)
        prior (atom [])
        wins click/wins
        high (assoc-in today [:fill "initial"] 2)
        low (assoc-in today [:fill "initial"] 0)]
    (with-redefs [click/wins (fn [current b] (swap! prior conj b) (wins current b))]
      (is (= #{"initial"} (plan/attempts-for saved menu high)))
      (is (= [2] @prior)))
    (is (= #{} (plan/attempts-for saved menu low)))
    (is (= ex/fill (:selected (move/hand-over {:saved saved} menu today))))
    (is (= :stop (:selected (move/hand-over {:saved saved} menu low))))))

(deftest supplied-boundary
  (let [s ex/fitted
        e (plan/mission-entries ex/view s (click/actions ex/view s))
        today (supplied-today ex/view s)]
    (is (= today (plan/on-save s e {:request {"gone" 1} :typing [1/4]
                                  :fill {"gone" 99} :question {"gone" 0}})))
    (is (= -2 (get-in (plan/on-save s e (assoc-in today [:fill "initial"] -2)) [:fill "initial"])))
    (with-redefs [click/wins (fn [& _] (throw (ex-info "scored an invalid input" {})))]
      (doseq [[bad refusal] [[(assoc today :typing []) :invalid-typing-chance]
                             [(assoc today :typing [1/4 1/4]) :invalid-typing-chance]
                             [(assoc today :typing [1.0]) :invalid-typing-chance]
                             [(assoc-in today [:request "initial"] -1/2) :invalid-request-chance]
                             [(assoc-in today [:fill "initial"] 0.5) :invalid-fill-belief]
                             [(assoc-in today [:question "initial"] 2) :invalid-question-chance]]]
        (is (= [:plan refusal] (:refusal (move/choose ex/view s 4 bad))))))))

(defn- guarded-request-save []
  (let [history (ex/expected-typing {:text fit/reading}
                                    (ex/expected-observation "previous statement" :adequate (:pattern fit/pattern))
                                    9/10 {:kind :typed :statement "previous statement"})]
    {:mission (assoc fit/two :want-of {"initial" #{0} "other" #{0 1}})
     :trail [history] :splits []}))

(deftest trust-example-choices
  ;; LifecycleTrustChoice.Example.changesSingleFits, changes and sameAtStart.
  (let [saved (guarded-request-save)
        v (assoc fixture/view :library [])
        today (supplied-today v saved)
        guard (assoc today :review {true 4/5 false 1/5}
                     :request {"initial" 37/100 "other" 1/4})
        start (move/choose v saved 3)
        changed (move/choose v saved 3 guard)
        score (fn [result i]
                (let [key [[:add-square i] [:hand-over] [:hand-over]]]
                  (first (filter #(= key (:plan %)) (get-in result [:plan :plans])))))
        initial [:fit-row "initial"]
        other [:fit-row "other"]]
    (is (= #{"initial" "other"} (plan/requests v saved)))
    (is (= {"initial" 41/100 "other" 1/4} (:request today)))
    (is (= [initial] (get-in start [:plan :tied])))
    (is (= [other] (get-in changed [:plan :tied])))
    (is (= other (:selected changed)))
    (is (= :lt (real/interval-compare (:full-g (score start 0)) (:full-g (score start 1)))))
    (is (= :lt (real/interval-compare (:full-g (score changed 1)) (:full-g (score changed 0)))))
    (is (move/check v saved 3 changed guard))))

(deftest review-law-today-and-replay
  ;; The default likelihood is the same when the law is written out.
  (doseq [[v s] [[ex/view ex/fitted] [example/view example/on-list]]
          :let [today (supplied-today v s)
                old (move/choose v s 3)]]
    (doseq [review [nil {true 9/10 false 1/10}]]
      (let [given (assoc today :review review)
            result (move/choose v s 3 given)]
        (is (= old result))
        (is (= (pr-str old) (pr-str result)))))
    (let [given (assoc today :review {true 7/10 false 1/10})
          alternative (assoc today :review {true 4/5 false 1/5})
          result (move/choose v s 3 given)]
      (is (move/check v s 3 result given))
      (is (false? (move/check v s 3 result alternative)))
      (is (false? (move/check v s 3 result))))))

(deftest review-law-refusals
  (let [today (supplied-today ex/view ex/fitted)]
    (doseq [[law why] [[{true 0.9 false 1/10} :invalid-review-law]
                       [{true 2 false 1/10} :invalid-review-law]
                       [{true 9/10 false -1/10} :invalid-review-law]
                       [{true 9/10} :invalid-review-law]
                       [{true 9/10 false 1/10 :extra 0} :invalid-review-law]
                       [{true {:lo 9/10 :hi 9/10} false 1/10} :invalid-review-law]
                       [{true {:lo 9/10 :hi 1/2} false 1/10} :invalid-review-law]
                       [{true {:lo 4/5 :hi 9/10} false 1/10} :inexact-review-law]
                       [{true 9/10 false {:lo 1/10 :hi 1/5}} :inexact-review-law]]]
      (is (= [:plan why]
             (:refusal (move/choose ex/view ex/fitted 3 (assoc today :review law))))))))
