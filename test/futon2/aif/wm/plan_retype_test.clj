(ns futon2.aif.wm.plan-retype-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-retype :as retype]
            [futon2.aif.wm.lifecycle-retype-test :as example]
            [futon2.aif.wm.lifecycle-split-move-test :as split-move]
            [futon2.aif.wm.lifecycle-split-test :as division]
            [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.plan-move-test :as ordinary]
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
                       [split-move/view split-move/on-list []]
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
