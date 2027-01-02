(ns futon2.aif.wm.plan-retype-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.fit-question-test :as question]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-retype :as retype]
            [futon2.aif.wm.lifecycle-retype-test :as example]
            [futon2.aif.wm.lifecycle-split-move-test :as split-move]
            [futon2.aif.wm.lifecycle-split-test :as division]
            [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.plan-move-test :as ordinary]
            [futon2.aif.wm.plan-next-move :as next-move]
            [futon2.aif.wm.plan-split-row-test :as split-trial]
            [futon2.aif.wm.plan-typing-choice :as typing-choice]
            [futon2.aif.wm.plan-retype :as plan]
            [futon2.aif.wm.plan-typing-choice-test :as typing]))

(def replacement-name ["initial" (:pattern ex/alt)])

(defn- fit-entry [pattern statement]
  [:fitted (click/note pattern statement) :fits #{}])

(deftest only-the-alternative-needs-a-pattern
  ;; WholeClickRetype.singleName, newCatalogue and SituatedRetyping.missingName, 761fc87acf.
  (let [s example/failed v example/view]
    (is (= [] (move/names v s)))
    (is (= [replacement-name] (plan/names v s)))
    (is (= [(:pattern ex/alt)] (plan/alternatives v s (example/row s))))
    (is (true? (plan/special? v s)))
    (is (false? (move/matches-fit? v s replacement-name ex/alt)))
    (is (true? (plan/qualifies? v s replacement-name ex/alt)))
    (is (= [[ex/alt :fits]] (plan/catalogue v s example/supply)))
    (is (= [[ex/alt :fits]] (plan/catalogue v s [(assoc-in ex/alt [:joint :result] false) ex/alt])))
    (doseq [supply [[ex/p] [] nil]]
      (is (= {:missing-pattern replacement-name} (plan/catalogue v s supply))))))

(deftest barred-statements-are-independent-of-the-key
  ;; SituatedRetyping.barredName and newBytes, 761fc87acf.
  (let [renamed (assoc ex/p :pattern ["renamed" "renamed-v1"])
        v (update example/view :library conj (ex/listing (:pattern renamed)))
        copied (update example/failed :trail conj (fit-entry renamed example/old))
        name ["initial" (:pattern renamed)]
        with-new-note (update copied :trail conj (fit-entry renamed "Different statement."))]
    (is (not (plan/ordinary-name? v copied name)))
    (is (not (plan/qualifies? v copied name renamed)))
    (is (= [replacement-name] (plan/names v copied)))
    (is (true? (plan/ordinary-name? v with-new-note name)))
    (let [hash "another-text"
          renamed (-> renamed
                      (assoc-in [:reading :content-sha256] hash)
                      (assoc-in [:reading :source :sha256] hash))
          changed (update copied :trail conj (fit-entry renamed example/old))]
      (is (false? (retype/barred? (assoc v :text-hash hash) changed "initial" example/old)))
      (is (true? (plan/ordinary-name? (assoc v :text-hash hash) changed name)))
      (is (false? (plan/ordinary-name? (assoc v :text-hash "no-note") changed name))))))

(deftest the-second-special-clause-applies-without-an-open-fault
  ;; SituatedRetyping.special's second clause, 761fc87acf.
  (let [s (retype/withdraw example/failed "initial")
        v example/view]
    (is (false? (retype/open-fault? v s (example/row s))))
    (is (= [ordinary/initial-name replacement-name] (move/names v s)))
    (is (= [replacement-name] (plan/names v s)))
    (is (= [] (plan/alternatives v s (example/row s))))
    (is (true? (plan/special? v s)))
    (is (= [[ex/alt :fits]] (plan/catalogue v s example/supply))))
  (let [work (example/failed-on :work)]
    ;; LifecycleRetype.Example.workFault, 761fc87acf.
    (is (= [] (plan/alternatives example/view work (example/row work))))
    (is (false? (plan/special? example/view work)))))

(deftest coverage-on-the-withdrawn-table
  ;; WholeClickRetype.NarrowCase and LifecycleClick.typingKeys, 761fc87acf.
  (let [v ex/view
        pattern division/narrow-pattern
        start (assoc-in division/listed-start [:mission :rows 0 :hole :typing]
                        {:kind :typed :statement example/old})
        fitted (click/apply v start ex/fitting [:fit [[pattern example/new-statement click/fit-yes]]])
        s (click/apply v fitted ex/fill (example/failure example/old "commit" :statement))
        withdrawn (retype/withdraw s "initial")]
    (is (retype/open-fault? v s (example/row s)))
    (is (= [(:pattern pattern)] (click/fits-in-hand v withdrawn (example/row withdrawn))))
    (is (= [] (plan/alternatives v s (example/row s))))
    (is (false? (plan/qualifies? v s ["initial" (:pattern pattern)] pattern)))))

(deftest ordinary-names-precede-alternatives
  ;; SituatedRetyping.names, 761fc87acf. The fault row is first in the table.
  (let [row (assoc-in (example/row ex/fresh) [:hole :id] "other")
        other (assoc-in (assoc ex/p :row-id "other" :pattern ["other" "other-v1"])
                        [:square :then] #{:other})
        v (update example/view :library conj (ex/listing (:pattern other)))
        s (-> example/failed
              (update-in [:mission :rows] conj row)
              (assoc-in [:mission :want-of "other"] #{:other})
              (update :trail into [(fit-entry other "Other work.") (fit-entry ex/alt example/new-statement)]))
        first-name ["other" (:pattern other)]]
    (is (= ["initial" "other"] (mapv #(get-in % [:hole :id]) (get-in s [:mission :rows]))))
    (is (= [first-name] (move/names v s)))
    (is (= [(:pattern ex/alt) (:pattern ex/alt)] (plan/alternatives v s (example/row s))))
    (is (= [first-name replacement-name] (plan/names v s)))
    (is (= [[other :fits] [ex/alt :fits]] (plan/catalogue v s [ex/alt other])))
    (is (= {:missing-pattern first-name} (plan/catalogue v s [ex/alt])))
    (is (= {:missing-pattern replacement-name} (plan/catalogue v s [other])))
    (is (= {:missing-pattern first-name} (plan/catalogue v s [])))))

(deftest no-fault-agrees-with-the-ordinary-reader
  ;; SituatedMove.catalogue, 761fc87acf. Planner fixtures with no statement fault.
  (let [passed (click/apply ex/view example/typed ex/fill ex/passing)
        mismatch (example/failed-on :work)
        alias (assoc ex/p :judge "another")
        self (assoc ex/p :judge (:fitter ex/p))
        unheld (assoc ex/p :fitter "different")
        ineligible (assoc-in ex/p [:joint :result] false)
        permuted (update ex/fitted :trail into [(fit-entry ex/alt example/old) (fit-entry ex/p example/old)])]
    (doseq [[v s ps] [[ex/view ex/fresh ordinary/supply] [ex/view ex/fitted ordinary/supply]
                       [ex/view example/typed []] [example/view passed ordinary/supply]
                       [example/view mismatch []] [typing/fit-view typing/mixed-menu []]
                       [ex/view ex/fitted [alias]] [ex/view ex/fitted [ineligible alias ex/p]]
                       [ex/view ex/fitted [self unheld ineligible]]
                       [ex/enlarged permuted [ex/alt ex/p]] [ex/enlarged permuted [ex/alt]]
                       [split-move/written-view split-move/on-list []]
                       [ex/view (assoc-in ex/fresh [:mission :rows 0 :hole :resolver] {:kind :operator}) []]]]
      (is (= (move/names v s) (plan/names v s)))
      (is (= (move/catalogue v s ps) (plan/catalogue v s ps)))
      (is (false? (plan/special? v s))))))

(deftest named-refusals-retain-their-reason
  (let [v example/view
        s example/failed
        bad (update s :trail conj [:written {:patterns [["old" "old-hash"]]}])
        refusal {:refusal [:missing-pattern-writer (count (:trail s))]}
        sentinel {:refusal :reader-unavailable}]
    (is (= refusal (plan/names v bad)))
    (is (= refusal (plan/ordinary-name? v bad replacement-name)))
    (is (= refusal (plan/alternatives v bad (example/row bad))))
    (is (= refusal (plan/special? v bad)))
    (with-redefs [click/fits-in-hand (constantly sentinel)]
      (is (= sentinel (plan/alternatives v s (example/row s)))))
    (with-redefs [move/matches-fit? (constantly sentinel)]
      (is (= sentinel (plan/catalogue v s [ex/alt]))))
    (with-redefs [retype/usable? (constantly sentinel)]
      (is (= sentinel (plan/catalogue v s [ex/alt]))))
    (with-redefs [click/held-fit? (constantly sentinel)]
      (is (= sentinel (plan/catalogue v ex/fitted [ex/p]))))))

(defn- only-the-old-fit []
  (click/apply example/view (example/before-failure (vec (take 1 example/both)))
               ex/fill (example/failure example/old "commit" :statement)))

(deftest fault-menu-and-admissible-replacement
  ;; WholeClickRetype.active, noRequest, menuOrder and twoEntries, 761fc87acf.
  (let [v example/view
        saved example/failed
        supplied example/supply
        expected [ex/typing-alt ex/fill [:ask-split "initial"]]
        context (plan/context v saved supplied)]
    (is (false? (plan/can-request? v saved (example/row saved))))
    (is (= #{} (plan/requests v saved)))
    (is (= [ex/fill :stop] (click/actions v saved)))
    (is (= expected (plan/order v saved supplied)))
    (is (= expected (:menu context)))
    (is (= [(assoc ex/alt :kind :fit :statement example/new-statement :verdict :fits)]
           (:base context)))
    (is (= ["initial"] (:candidates context)))
    (is (= 2 (+ (count (:base context)) (count (:candidates context)))))
    (is (nil? (click/eligible-row v saved ex/alt example/new-statement)))
    (is (= #{0} (:admissible context)))
    (is (true? (plan/special? v saved)))
    (with-redefs [next-move/extra (fn [& _] (throw (ex-info "read before catalogue" {})))]
      (is (= {:missing-pattern replacement-name} (plan/context v saved nil))))))

(deftest a-fault-can-ask-for-a-new-fit
  ;; LifecycleRetype.Example.alone, aloneOffers and WholeClickRetype.freshQuestion.
  (let [v example/view
        saved (only-the-old-fit)
        supplied [ex/p]
        context (plan/context v saved supplied)]
    (is (not-any? #{ex/fitting} (click/actions v saved)))
    (is (true? (plan/can-request? v saved (example/row saved))))
    (is (= #{"initial"} (plan/requests v saved)))
    (is (= [ex/fill [:ask-split "initial"] ex/fitting] (plan/order v saved supplied)))
    (is (= [ex/fitting] (filterv #{ex/fitting} (:menu context))))
    (is (= [{:kind :request :row-id "initial" :square {:then #{:unit}}}] (:base context)))
    (is (= #{} (:admissible context)))))

(deftest a-stamp-closes-the-faults-question
  ;; SituatedRetyping.onNoneFits and the closed-question exclusion used in
  ;; WholeClickRetype.Review.noSecond, 761fc87acf. This is the stamped
  ;; noneFits arm, not exhaustedOnly or Review's stamped repeated fit.
  (let [v example/view
        saved (only-the-old-fit)
        unstamped (click/apply v saved ex/fitting ex/none-answer)
        stamped (retype/remember v saved ex/fitting ex/none-answer unstamped)]
    (is (false? (retype/closed-question? v unstamped "initial")))
    (is (true? (retype/closed-question? v stamped "initial")))
    (is (= #{"initial"} (plan/requests v unstamped)))
    (is (= #{} (plan/requests v stamped)))
    (is (= [ex/fill ex/fitting] (plan/order v unstamped [ex/p])))
    (is (= [ex/fill] (plan/order v stamped [ex/p])))
    (is (= [] (:base (plan/context v stamped [ex/p]))))))

(deftest an-ordinary-stamped-question-needs-the-finite-menu
  ;; SituatedRetyping.special's third clause and WholeClickRetype.Review.repeated.
  (let [v question/view
        first-answer (question/apply-and-remember v ex/fresh question/negative)
        second-answer (question/apply-and-remember v first-answer question/negative)]
    (is (false? (plan/special? v ex/fresh)))
    (is (false? (plan/special? v first-answer)))
    (is (false? (retype/open-fault? v second-answer (example/row second-answer))))
    (is (= [] (move/names v second-answer)))
    (is (= [ex/fitting :stop] (click/actions v second-answer)))
    (is (true? (plan/special? v second-answer)))
    (is (= #{} (plan/requests v second-answer)))
    (is (= [] (plan/order v second-answer [])))))

(deftest exhausted-ordinary-questions
  ;; SituatedRetyping.exhaustedOnly, 761fc87acf. In the original one-key
  ;; view these two split fixtures have used the only available hash.
  (let [v split-move/view]
    (doseq [s [split-move/on-list split-move/refused-on-list]]
      (is (= [] (:unjudged (retype/asked v s "initial"))))
      (is (seq (click/answered "initial" (:text-hash v) s)))
      (is (false? (retype/open-fault? v s (example/row s))))
      (is (true? (retype/closed-question? v s "initial")))
      (is (true? (plan/special? v s)))
      (is (= #{} (plan/requests v s)))
      (is (= [split-move/ask] (plan/order v s [])))
      (is (= [] (:base (plan/context v s []))))
      (is (= (move/names v s) (plan/names v s)))
      (is (= (move/catalogue v s []) (plan/catalogue v s []))))))

(deftest order-keeps-the-other-row-between-the-fault-rows-actions
  ;; SituatedRetyping.order, 761fc87acf. The Clojure examples add a second row.
  (let [row (assoc-in (example/row ex/fresh) [:hole :id] "other")
        other [:fit-row "other"]
        saved (-> example/failed
                  (update-in [:mission :rows] conj row)
                  (assoc-in [:mission :want-of "other"] #{:other}))
        v example/view]
    (is (= [ex/fill other :stop] (click/actions v saved)))
    (is (= [ex/typing-alt ex/fill other [:ask-split "initial"]]
           (plan/order v saved example/supply))))
  (let [v example/view
        saved (retype/withdraw example/failed "initial")]
    (is (= [ex/typing ex/typing-alt :stop] (click/actions v saved)))
    (is (= [ex/typing-alt] (plan/order v saved example/supply)))))

(deftest a-replacement-can-outlive-its-rows-ordinary-actions
  ;; Made up. The missing need blocks the attempt. The unanswered write
  ;; blocks the split question. The typing itself can still cover the row.
  (let [v example/view
        needs (assoc-in example/failed [:mission :rows 0 :needs] ["missing"])
        saved (click/apply v needs ex/fitting ex/none-answer)]
    (is (= [:stop] (click/actions v saved)))
    (is (= [] (next-move/extra v saved)))
    (is (= [replacement-name] (plan/names v saved)))
    (is (= [ex/typing-alt] (plan/order v saved example/supply)))
    (is (= #{0} (:admissible (plan/context v saved example/supply))))))

(defn- ordinary-fit-kind [entry]
  (if (= :request (:kind entry)) entry (assoc entry :kind :fit)))

(deftest ordinary-context-agrees-on-menu-and-entries
  ;; SituatedNextMove.ordered and SituatedFitRow.requests, 761fc87acf.
  (let [supply [ex/p split-move/q]
        reverse-requests (-> typing/mixed-menu (assoc :trail [])
                             (update-in [:mission :rows] (comp vec reverse)))]
    (doseq [[view saved patterns]
            [[ex/view ex/fresh []]
             [ex/view ex/fitted [ex/p]]
             [ex/view ex/typed []]
             [typing/view reverse-requests []]
             [split-trial/view split-trial/start-save [split-trial/other]]
             [split-trial/view split-trial/after-refusal [split-trial/other]]
             [split-move/written-view split-move/refused-on-list supply]
             [split-move/written-view split-move/drafted supply]]
            :let [actions (click/actions view saved)
                  candidates (next-move/extra view saved)
                  ordinary (next-move/before-fit (pop actions) (mapv next-move/split-action candidates))
                  entries (mapv ordinary-fit-kind (typing-choice/mission-entries view saved actions))
                  context (plan/context view saved patterns)]]
      (is (false? (plan/special? view saved)))
      (is (= ordinary (plan/order view saved patterns) (:menu context)))
      (is (= candidates (:candidates context)))
      (is (= (frequencies entries) (frequencies (:base context))))
      (is (= (set (range (count (filter #(= :fit (:kind %)) entries))))
             (:admissible context)))
      (when-not (= reverse-requests saved)
        (is (= (filterv #(= :request (:kind %)) entries)
               (filterv #(= :request (:kind %)) (:base context)))))))
  (let [reverse-requests (-> typing/mixed-menu (assoc :trail [])
                             (update-in [:mission :rows] (comp vec reverse)))]
    (is (= ["other" "initial"]
           (mapv :row-id (:base (plan/context typing/view reverse-requests [])))))))

(deftest menu-and-context-refusals-retain-their-reason
  (let [v example/view
        saved example/failed
        row (example/row saved)
        patterns example/supply
        refused {:refusal :reader-unavailable}]
    (testing "Fault and alternative readers"
      (with-redefs [retype/open-fault? (constantly refused)]
        (is (= refused (plan/can-request? v saved row))))
      (with-redefs [plan/alternatives (constantly refused)]
        (is (= refused (plan/can-request? v saved row)))))
    (testing "Fit requests and question closure"
      (with-redefs [typing-choice/requests (constantly refused)]
        (is (= refused (plan/requests v ex/fresh)))
        (is (= refused (plan/special? v ex/fresh))))
      (with-redefs [retype/closed-question? (constantly refused)]
        (is (= refused (plan/requests v ex/fresh)))
        (is (= refused (plan/special? v ex/fresh)))))
    (testing "Menu, catalogue and withdrawals"
      (with-redefs [plan/names (constantly refused)]
        (is (= refused (plan/order v saved patterns))))
      (with-redefs [plan/catalogue (constantly refused)]
        (is (= refused (plan/context v saved patterns))))
      (with-redefs [next-move/extra (constantly refused)]
        (is (= refused (plan/order v saved patterns)))
        (is (= refused (plan/context v saved patterns))))
      (with-redefs [plan/names (constantly []) click/actions (constantly refused)]
        (is (= refused (plan/order v ex/fresh []))))
      (with-redefs [next-move/before-fit (constantly refused)]
        (is (= refused (plan/context v saved patterns))))
      (with-redefs [retype/withdrawals (constantly refused)]
        (is (= refused (plan/order v saved patterns)))
        (is (= refused (plan/context v saved patterns)))))
    (testing "Eligibility and usability after reading the catalogue"
      (with-redefs [plan/catalogue (constantly [[ex/alt :fits]])
                    click/eligible-row (constantly refused)]
        (is (= refused (plan/context v saved patterns))))
      (with-redefs [plan/catalogue (constantly [[ex/alt :fits]])
                    retype/withdrawals (constantly [example/expected])
                    retype/usable? (constantly refused)]
        (is (= refused (plan/context v saved patterns)))))))
