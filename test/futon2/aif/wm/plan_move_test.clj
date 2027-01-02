(ns futon2.aif.wm.plan-move-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-cost-test :as cost-test]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-first-fit-test :as fit-fixture]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-move-test :as example]
            [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.plan-typing-choice :as plan]
            [futon2.aif.wm.plan-next-move :as next-move]
            [futon2.aif.wm.plan-typing-choice-test :as fixture]))

(def supply [ex/p])
(def initial-name ["initial" (:pattern ex/p)])
(def missing {:kind :missing-pattern :row "initial" :key (:pattern ex/p)})

(defn- checked [view saved patterns horizon]
  (let [result (move/decide-move view saved patterns horizon)]
    (is (move/check view saved patterns horizon result))
    (when (= :act (:kind result))
      ;; SituatedMove.offered
      (is (some #{(:action result)} (click/actions view saved)))
      (is (not= :stop (:action result))))
    result))

(deftest examples
  ;; Example.fresh, afterFit, afterTyping, passed, failed, noPattern
  ;; and onlyOperator. The first five states follow the click itself.
  (let [fitted (:saved (click/click ex/view ex/fresh ex/fit-reply))
        typed (:saved (click/click ex/view fitted ex/accept))
        passed (:saved (click/click ex/view typed ex/passing))
        failed (:saved (click/click ex/view typed ex/failing))
        operator (assoc-in ex/fresh [:mission :rows 0 :hole :resolver] {:kind :operator})]
    (doseq [[s action] [[ex/fresh ex/fitting] [fitted ex/typing] [typed ex/fill]]]
      (let [r (checked ex/view s supply 2)]
        (is (= {:kind :act :action action :plan-ties [] :hole-ties []}
               (dissoc r :decision)))
        (is (= action (get-in r [:decision :selected])))
        (is (= :valid (get-in r [:decision :plan :certificate :run])))))
    (doseq [[s causes] [[failed [:not-better]] [operator [:operator]]]]
      (let [r (checked ex/view s [] 2)]
        (is (= :returned (:kind r)))
        (is (= [["initial" causes]] (:reasons r)))
        (is (= :stop (get-in r [:decision :selected])))
        (is (false? (move/check ex/view s [] 2 (assoc r :reasons []))))))
    (with-redefs [next-move/choose (fn [& _] (throw (ex-info "Unexpected trial" {})))]
      (is (= {:kind :held-already} (checked ex/view passed supply 2)))
      (is (= missing (checked ex/view fitted [] 2))))))

(deftest other-work
  ;; SituatedMove.Example.missingWithWork. A missing name blocks the whole
  ;; move even if another row has a request.
  (let [s fixture/mixed-menu
        v fixture/fit-view
        key ["press-alt" "press-v1"]]
    (is (= [[:type-hole "initial" key] [:fit-row "other"] :stop] (click/actions v s)))
    (with-redefs [next-move/choose (fn [& _] (throw (ex-info "Unexpected trial" {})))]
      (is (= {:kind :missing-pattern :row "initial" :key key} (checked v s [] 2))))))

(deftest judge-alias
  ;; matchesFit, V-LEAN-97 answer 1. The note's judge can differ
  ;; from the supplied judge. The latter must pass eligibility.
  (let [alias (assoc ex/p :judge "another")
        self (assoc ex/p :judge (:fitter ex/p))
        unheld (assoc ex/p :fitter "different")
        ineligible (assoc-in ex/p [:joint :result] false)]
    (is (= [[alias :fits]] (move/catalogue ex/view ex/fitted [alias])))
    (is (= [[alias :fits]] (move/catalogue ex/view ex/fitted [ineligible alias ex/p])))
    (is (= [[ex/p :fits]] (move/catalogue ex/view ex/fitted [ex/p alias])))
    (is (= ex/typing (:action (checked ex/view ex/fitted [alias] 2))))
    (doseq [p [self unheld ineligible]]
      (is (= {:missing-pattern initial-name} (move/catalogue ex/view ex/fitted [p])))
      (is (= missing (checked ex/view ex/fitted [p] 2))))))

(deftest permuted
  ;; named, scanned, missing and permuted. A duplicate note cannot
  ;; create a second offered name. A missing first name stops the scan.
  (let [s (update ex/fitted :trail into [[:fitted (click/note ex/alt "proposal") :fits]
                                         [:fitted ex/note :fits]])
        v ex/enlarged
        names [initial-name ["initial" (:pattern ex/alt)]]
        a (checked v s [ex/p ex/alt] 2)
        b (checked v s [ex/alt ex/p] 2)]
    (is (= names (move/names v s)))
    (is (= [[ex/p :fits] [ex/alt :fits]] (move/catalogue v s [ex/alt ex/p])))
    (is (= a b))
    (is (= ex/typing (:action a)))
    (is (= [ex/typing ex/typing-alt] (:plan-ties a)))
    (is (= missing (checked v s [ex/alt] 2)))
    (is (= {:kind :missing-pattern :row "initial" :key (:pattern ex/alt)}
           (checked v s [ex/p] 2)))))

(defn- row [id kind needs]
  (-> (get-in ex/typed [:mission :rows 0])
      (assoc :needs needs)
      (assoc-in [:hole :id] id)
      (assoc-in [:hole :typing :kind] kind)))

(deftest undecided-need-on-filled-row
  ;; Keep the comparison's refusal, even when the explanation would
  ;; list the same need either way.
  (let [a (row "A" :typed [])
        b (row "B" :filled ["A"])
        saved (assoc ex/fresh :mission (assoc (:mission ex/fresh) :rows [a b]
                                             :want-of {"A" #{0} "B" #{1}}))
        refusal {:refusal [:unseparated-attempt "A"]}]
    (with-redefs [click/beats (constantly refusal)]
      (is (= refusal (move/reasons saved))))
    (let [only-b (assoc-in saved [:mission :rows 0 :scope] :set-aside)]
      (is (= [["B" [[:waiting "A"]]]] (move/reasons only-b))))))

(deftest chain-return
  ;; chainReturn and trueWhy. C can assume A9, but needs its credit.
  (let [a1 (assoc (row "A1" :typed []) :belief 1/10)
        a9 (row "A9" :filled ["A1"])
        c (row "C" :filled ["A9"])
        s (assoc ex/fresh :mission (assoc (:mission ex/fresh) :rows [a1 a9 c]
                                         :want-of {"A1" #{0} "A9" #{1} "C" #{2}}))
        result (checked ex/view s [] 2)]
    (is (= ["A9"] (click/assumed s c)))
    (is (= #{} (click/finish s)))
    (is (= :returned (:kind result)))
    (is (= [["A1" [:not-better]] ["A9" [[:waiting "A1"]]] ["C" [[:waiting "A9"]]]]
           (:reasons result)))
    (let [unfilled (assoc-in s [:mission :rows 2 :hole :typing :kind] :typed)
          op (assoc-in s [:mission :rows 2 :hole :resolver] {:kind :operator})]
      (is (= [] (move/why unfilled (get-in unfilled [:mission :rows 2]))))
      (is (= [:operator [:waiting "A9"]] (move/why op (get-in op [:mission :rows 2]))))
      (is (= [] (move/why s (row "C" :filled [])))))
    (let [op (-> s
                 (assoc-in [:mission :rows 1 :hole :resolver] {:kind :operator})
                 (assoc-in [:mission :rows 1 :needs] ["A1" "missing" "A1"])
                 (assoc-in [:mission :rows 2 :scope] :set-aside)
                 (assoc-in [:mission :rows 0 :scope] :set-aside))]
      (is (= [["A9" [:operator [:waiting "A1"] [:waiting "missing"] [:waiting "A1"]]]]
             (:reasons (checked ex/view op [] 2)))))
    (let [settled (assoc-in s [:mission :stated] #{0})]
      (is (= [] (move/reasons settled)))
      (is (= {:kind :held-already} (checked ex/view settled [] 2))))))

(deftest ties-and-write
  ;; ties, offered, ordered and handOver. Reverse row order to put
  ;; the second catalogue index first in the actual menu.
  (let [two (assoc fixture/mixed-menu :trail [])
        reverse-rows (update-in two [:mission :rows] (comp vec reverse))
        requests [[:fit-row "other"] [:fit-row "initial"]]
        result (checked fixture/view reverse-rows [] 3)
        waiting (:saved (click/click ex/view ex/fresh ex/none-answer))
        write (checked ex/view waiting [] 2)]
    (is (= (first requests) (:action result)))
    (is (= requests (:plan-ties result)))
    (is (= [] (:hole-ties result)))
    (is (false? (move/check fixture/view reverse-rows [] 3 (assoc result :plan-ties []))))
    (is (false? (move/check fixture/view reverse-rows [] 3 (assoc result :action (last requests)))))
    (is (= {:kind :act :action ex/writing :plan-ties [] :hole-ties []} (dissoc write :decision))))
  (let [s (-> ex/typed (update-in [:mission :rows] conj (row "other" :typed []))
              (assoc-in [:mission :want-of "other"] #{:other}))
        r (checked ex/view s [] 2)]
    (is (= ex/fill (:action r)))
    (is (= [] (:plan-ties r)))
    (is (= [ex/fill [:attempt-fill "other"]] (:hole-ties r))))
  ;; A supplied winning list exercises hand-over last and duplicate
  ;; removal. No hole trial is reported when an addition wins that tie.
  (with-redefs [next-move/choose (constantly {:selected ex/fitting
                                              :plan {:tied [ex/fitting ex/fitting :hand-over]}
                                              :hole {:tied [ex/fill :stop]}})]
    (let [r (move/decide-move ex/view ex/fresh [] 2)]
      (is (= [ex/fitting :hand-over] (:plan-ties r)))
      (is (= [] (:hole-ties r))))))

(deftest same-step
  ;; sameStep and step. The ordinary click and the plan disagree when
  ;; a write precedes a request. Only the given action changes the view.
  (let [waiting (:saved (click/click ex/view ex/fresh ex/none-answer))
        answer [:supply [(ex/draft ex/alt)]]]
    ;; Lean's verdicts are typed. A malformed one never becomes a saved state.
    (is (= {:error :invalid-verdict :saved ex/typed}
           (move/step ex/view ex/typed ex/fill [:unknown])
           (click/click ex/view ex/typed [:unknown])))
    (doseq [[s v] [[ex/fresh ex/fit-reply] [ex/fitted ex/accept] [ex/typed ex/passing]
                   [waiting answer]]]
      (let [action (:selected (click/choose ex/view s))]
        (is (= {:saved (:saved (click/click ex/view s v)) :view (click/next ex/view s v)}
               (move/step ex/view s action v)))))
    (let [other (assoc-in (get-in ex/fresh [:mission :rows 0]) [:hole :id] "other")
          s (-> waiting (update-in [:mission :rows] conj other)
                (assoc-in [:mission :want-of "other"] #{:other}))
          planned (:action (checked ex/view s [] 2))]
      (is (= ex/writing (:selected (click/choose ex/view s))))
      (is (= [:fit-row "other"] planned))
      (is (= ex/enlarged (click/next ex/view s answer)))
      (is (= {:saved (update s :trail conj [:rejected planned :wrong-action [:supply [(click/citation ex/alt)]]])
              :view ex/view}
             (move/step ex/view s planned answer))))))

(deftest refusals
  ;; An unsuccessful comparison or a bad horizon gives no return.
  (let [bad (move/decide-move ex/view ex/fresh [] 1)
        close (assoc-in ex/typed [:mission :rows 0 :belief] 1627594399255109/10000000000000000)
        overlap (move/decide-move ex/view close [] 2)]
    (is (= [:plan :invalid-horizon] (:refusal bad)))
    (is (= [:plan [:unseparated-attempt "initial"]] (:refusal overlap)))
    (is (nil? (:kind bad)))
    (is (nil? (:kind overlap)))
    (is (false? (move/check ex/view ex/fresh [] 1 bad)))))


(deftest no-judged-list
  ;; Construct the no-list case from C50's refusalOnList. The operator
  ;; takes over the row after the refusal, so the click can return it.
  (let [listed example/refused-on-list
        unlisted (update listed :trail #(subvec % 1))
        operator (assoc-in unlisted [:mission :rows 0 :hole :resolver] {:kind :operator})
        reasons [["initial" [:no-judged-list :operator]]]
        result (checked ex/view operator [] 4)]
    (is (= [["initial" [:no-judged-list]]] (move/reasons unlisted)))
    (is (= [["initial" []]] (move/reasons listed)))
    (is (= :returned (:kind result)))
    (is (= reasons (:reasons result) (move/reasons operator)))
    (is (= [:stop] (click/actions ex/view operator)))
    (is (= [["initial" [:no-judged-list :operator [:waiting "other"]]]]
           (move/reasons (assoc-in operator [:mission :rows 0 :needs] ["other"]))))
    (doseq [s [listed unlisted operator ex/fresh ex/typed]]
      (let [before (move/reasons s)
            returned (-> s (click/append-return before false) (click/append-return before true))]
        (is (= before (move/reasons returned)))
        (doseq [row (get-in s [:mission :rows])]
          (is (= (move/why s row) (move/why returned row))))))))

(deftest list-and-refusal-boundaries
  ;; trueWhy. parentStatement looks at the leading list's hash,
  ;; even if that list could no longer supply the row's goals.
  (let [s example/refused-on-list
        wrong-hash (assoc-in s [:trail 0 1 :text-hash] "different")
        wrong-goals (assoc-in s [:trail 0 1 :conditions 0 :fact] :other)
        unlisted (update s :trail #(subvec % 1))
        typed (assoc-in unlisted [:mission :rows 0 :hole :typing] {:kind :typed :statement "old"})
        settled (assoc-in unlisted [:mission :stated] #{true false})
        empty-coverage (assoc-in unlisted [:trail 1 5] #{})
        different-text (assoc-in unlisted [:trail 1 1 :observation :evidence :artifact-revision] "old")
        singleton (click/apply ex/view ex/fitted ex/typing ex/decline)]
    (is (= [["initial" [:no-judged-list]]] (move/reasons wrong-hash)))
    (is (not (split/can-ask? ex/view wrong-goals (get-in wrong-goals [:mission :rows 0]))))
    (is (= [["initial" []]] (move/reasons wrong-goals)))
    (is (= [] (move/reasons settled)))
    ;; The old-text refusal no longer blocks the current fit itself.
    (let [row (get-in different-text [:mission :rows 0])]
      (is (empty? (click/narrow ex/view different-text row)))
      (is (= [#{true}] (mapv second (click/in-hand-parts ex/view different-text row))))
      (is (click/may-split? ex/view different-text row))
      (is (= [:no-judged-list] (move/why different-text row))))
    (doseq [saved [typed settled empty-coverage singleton ex/fresh]]
      (let [r (get-in saved [:mission :rows 0])]
        (is (not (click/may-split? ex/view saved r)))
        (is (not (some #{:no-judged-list} (move/why saved r))))))))

(deftest refusal-on-row-reading
  ;; A different view does not erase the refusal on the saved row.
  (let [view (assoc ex/view :text-hash "hash-2")
        pattern (assoc (ex/pattern (:text ex/revised-input))
                       :square {:if #{} :however #{true} :because #{} :then #{true}}
                       :cite {true {:start-byte 0 :end-byte 14}})
        start (click/fresh-for ex/revised-input #{true false})
        fitted (click/apply view start ex/fitting [:fit [[pattern "One fact" click/fit-yes]]])
        saved (click/apply view fitted ex/typing [:typing pattern "One fact" "receipt" :inadequate #{false} ""])
        r (get-in saved [:mission :rows 0])]
    (is (click/may-split? view saved r))
    (is (not (click/may-split? ex/view saved r)))
    (is (= [:no-judged-list] (move/why saved r)))))

(deftest negative-reasons
  (let [s (update example/refused-on-list :trail subvec 1)
        old (assoc ex/view :text-hash "old")
        declined (click/apply old s [:ask-split "initial"] [:no-answer {:who "d" :words "first"}])
        other (click/apply ex/view declined [:write-pattern "other"] [:no-answer {:who "w" :words "other"}])
        both (click/apply ex/view other ex/writing [:no-answer {:who "w" :words "second"}])
        reasons [["initial" [[:no-answer :split "old" "d" "first"]
                             [:no-answer :write "hash" "w" "second"]
                             :no-judged-list]]]]
    (is (= reasons (move/reasons both)))
    (is (= reasons (move/reasons (click/append-return both reasons false))))
    (is (= reasons (:reasons (checked ex/view both [] 4))))))


(deftest narrow-and-covering-supply
  (let [v example/view
        saved example/on-list
        row (get-in saved [:mission :rows 0])
        narrow (get-in saved [:trail 1 1])
        full (assoc ex/p :square {:if #{} :however #{true} :because #{} :then #{true false}}
                         :cite {true {:start-byte 0 :end-byte 14}})
        full-note (click/note full "Both facts")
        both (update saved :trail conj [:fitted full-note :fits])
        other (assoc full :pattern (:pattern ex/alt))
        other-save (update saved :trail conj [:fitted (click/note other "Both facts") :fits])
        without-list (assoc saved :trail (vec (rest (:trail saved))))
        changed (assoc-in saved [:trail 0 1 :text-hash] "old")]
    (is (= [[narrow #{true}]] (click/in-hand-parts v saved row)))
    (is (= [ex/fitting :stop] (click/actions v saved)))
    (is (= [] (move/catalogue v saved [])))
    (is (= example/ask (:action (move/decide-move v saved [] 4))))
    (is (= [ex/typing :stop] (click/actions v both)))
    (is (= missing (move/decide-move v both [] 4)))
    (is (= missing (move/decide-move v both [(click/rebuild narrow row)] 4)))
    (is (= [[full :fits]] (move/catalogue v both [(click/rebuild narrow row) full])))
    (is (= #{true false} (get-in (plan/mission-entries v both (click/actions v both))
                                 [0 :square :then])))
    (is (= [ex/typing-alt :stop] (click/actions ex/enlarged other-save)))
    (is (move/lacking-list? without-list row))
    (is (move/lacking-list? changed row))
    (is (not (move/lacking-list? saved row)))
    (is (not (move/lacking-list? (assoc-in without-list [:trail 0 1 :text-hash] "other") row)))))

(deftest comparison-independent
  ;; comparisonIndependent proves equality of inHandParts. The verifier
  ;; read the other consumers. There is no theorem for the plan's choice.
  (let [v example/view
        saved example/on-list
        row (get-in saved [:mission :rows 0])
        entry (peek (:trail saved))
        variants (mapv #(assoc-in saved [:trail 1] (assoc entry 3 %)) [#{false} #{} nil])
        results (mapv #(move/decide-move v % [] 4) variants)]
    (doseq [[state result] (map vector variants results)]
      (is (move/check v state [] 4 result))
      (is (some #{(:action result)} (get-in result [:decision :menu]))))
    (is (= [#{false} #{} nil] (mapv #(get-in % [:trail 1 3]) variants)))
    (is (= [#{true}] (mapv second (click/in-hand-parts v saved row))))
    (is (apply = (map #(click/in-hand-parts v % row) variants)))
    (is (apply = (map #(click/actions v %) variants)))
    (is (apply = (map #(get-in % [:decision :menu]) results)))
    (is (apply = (map #(mapv :full-g (get-in % [:decision :plan :plans])) results)))
    (is (= [example/ask ex/fitting] (:plan-ties (first results))))
    (is (apply = (map #(select-keys % [:action :plan-ties :hole-ties]) results)))
    (is (= example/ask (:action (first results))))))

(defn- changed-preference [row]
  (assoc row 0 (get row 4) 4 (get row 0)))

(defn- finish-plan-record [model stop-bound]
  (let [started (engine/begin (assoc model :stop-test {:statistic :estimate-uncertainty :bound stop-bound}))
        turn (engine/step 12 started {:kind :said :value 0})
        state (if (= :action-masses-overlap (:reason turn))
                (#'plan/finish-initial-tie (:state turn))
                (:state turn))]
    (:record (engine/finish state))))

(defn- refuses-other-model [record field check]
  (let [engine-check engine/check-record
        seen (atom [])]
    (is (= {:run :valid :settings-source :record}
           (select-keys (engine-check record) [:run :settings-source])))
    (with-redefs [engine/check-record
                  (fn ([record] (engine-check record))
                      ([submitted settings]
                       (let [verdict (engine-check submitted settings)]
                         (when (= record submitted) (swap! seen conj verdict))
                         verdict)))]
      (is (not (check record))))
    (is (some (fn [verdict]
                (and (= :invalid (:run verdict))
                     (= :supplied (:settings-source verdict))
                     (some #(and (= :settings-mismatch (:part %))
                                 (= field (:field %))) (:errors verdict))))
              @seen)
        (str "Expected a mismatch for " field))))

(deftest click-certificate-uses-intended-prior
  (let [result (click/click ex/view ex/fresh :nothing)
        model (click/trial ex/view ex/fresh)
        other (:trial (step/run-trial (assoc model :D [0 2/3 0 1/3])))]
    (is (:valid? (click/check ex/view ex/fresh :nothing result)))
    (refuses-other-model other :D
                         #(->> (assoc-in result [:decision :trial] %)
                               (click/check ex/view ex/fresh :nothing)
                               :valid?))
    (doseq [record [[] nil (assoc-in (get-in result [:decision :trial]) [:step 0] nil)]]
      (is (false? (:valid? (click/check ex/view ex/fresh :nothing (assoc-in result [:decision :trial] record))))))))

(deftest first-step-certificate-uses-intended-preference-and-start
  (let [state (:mission ex/fresh)
        result (step/decide state)
        other (:trial (step/run-trial (update (step/first-step state) :C #(mapv changed-preference %))))]
    (is (:valid? (step/check state result)))
    (is (false? (:valid? (step/check (:mission ex/typed) result))))
    (refuses-other-model other :C #(->> (assoc result :trial %) (step/check state) :valid?))))

(deftest move-plan-certificate-uses-intended-habit
  (let [result (move/decide-move ex/view ex/fresh [] 4)
        model (plan/mission-model ex/view ex/fresh 4)
        other (finish-plan-record (assoc-in model [:E :weights 0] 2) 1)]
    (is (move/certificates-valid? ex/view ex/fresh 4 result))
    (refuses-other-model other :E
                         #(move/certificates-valid? ex/view ex/fresh 4 (assoc-in result [:decision :plan :record] %)))))

(deftest move-hole-certificate-reads-the-working-costs
  (let [saved (assoc ex/typed :current {:costs (:counts (cost-test/high :stop 4)) :learned nil})
        result (move/decide-move ex/view saved [] 4)
        other (:trial (step/run-trial (click/trial-on ex/typed [ex/fill :stop])))]
    (is (move/certificates-valid? ex/view saved 4 result))
    (refuses-other-model other :A
                         #(move/certificates-valid? ex/view saved 4 (assoc-in result [:decision :hole :trial] %)))))

(deftest next-move-checks-the-expanded-preference
  ;; The engine has a single extension, repeat-last. Change a later
  ;; preference row, which changes the expanded C in the record.
  (let [result (next-move/choose ex/view ex/fresh 4)
        model (plan/mission-model ex/view ex/fresh 4)
        row (get-in model [:C 0])
        last-row (vec (repeat (count row) (/ 1 (count row))))
        other (finish-plan-record (assoc-in model [:C 4] last-row) 1)]
    (is (next-move/check ex/view ex/fresh 4 result))
    (is (= :invalid-c (:refusal (plan/settings-for (assoc model :preference-extension :other)))))
    (refuses-other-model other :C
                         #(next-move/check ex/view ex/fresh 4 (assoc-in result [:plan :record] %)))))

(deftest prepared-plan-checks-the-intended-horizon
  (let [result (plan/choose-mission ex/view ex/typed 4)
        other (:record (plan/choose-mission ex/view ex/typed 3))]
    (is (plan/check ex/view ex/typed 4 result))
    (refuses-other-model other :horizon #(plan/check ex/view ex/typed 4 (assoc result :record %)))))

(deftest example-plan-checks-the-intended-stop-test
  (let [input fixture/single
        result (plan/choose input)
        other (finish-plan-record (#'plan/example-model input 3) 9/10)]
    (is (plan/check input 3 result))
    (is (plan/check input 2 (plan/choose-two input)))
    (is (false? (plan/check input 2 result)))
    (refuses-other-model other :testBound #(plan/check input 3 (assoc result :record %)))))

(deftest row-readings-follow-resolved-fit-indices
  (let [other (assoc-in fit-fixture/second-pattern [:square :then] #{1})
        saved (-> fixture/mixed-menu
                  (assoc :trail (conj (:trail fixture/mixed-menu) (fixture/fitted-note other)))
                  (update-in [:mission :rows] (comp vec reverse)))
        supply [(dissoc other :verdict :statement)
                (dissoc fit-fixture/alt :verdict :statement)]
        readings {:typing-row {"initial" 1/4 "other" 4/5}}
        decision (move/decide-move fixture/view saved supply 3 readings)]
    (is (= ["other" "initial"]
           (mapv (comp :row-id first) (move/catalogue fixture/view saved supply))))
    (is (= [1/4 4/5] (:typing (move/decision-chances fixture/view saved readings))))
    (is (true? (move/check fixture/view saved supply 3 decision readings)))
    (is (false? (move/certificates-valid? fixture/view saved 3 decision
                                         {:typing-row {"initial" 4/5 "other" 1/4}})))))
