(ns futon2.aif.wm.reviewer-fault-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.closed-set-test :as closed]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.plan-fuel :as fuel]
            [futon2.aif.wm.plan-next-move :as move]
            [futon2.aif.wm.reviewer-fault :as fault]))

(def waiting (click/apply ex/view ex/fresh ex/fitting ex/none-answer))
(defn add-row [saved id kind belief]
  (let [row (-> (get-in ex/typed [:mission :rows 0])
                (assoc-in [:hole :id] id)
                (assoc-in [:hole :typing] (if (= kind :untyped) {:kind :untyped}
                                             {:kind kind :statement "proposal"}))
                (assoc :belief belief))]
    (-> saved
        (update-in [:mission :rows] conj row)
        (assoc-in [:mission :want-of id] #{:other}))))

(deftest fault-iff
  ;; FaultMenu.faultIff, noTypedFault and writeSelected. The last three
  ;; rows exercise both orders of the hole score and an offered write.
  (let [failed (click/apply ex/view ex/typed ex/fill ex/failing)
        high (add-row waiting "other" :typed 1/2)
        low (add-row waiting "other" :typed 1/10)]
    (doseq [[saved ending first-hole]
            [[ex/fresh {:ending :fault :name fault/instructions-fault} :stop]
             [waiting {:ending :write :row "initial"} :stop]
             [ex/typed {:ending :attempt :row "initial"} ex/fill]
             [failed {:ending :stop} :stop]
             [high {:ending :attempt :row "other"} [:attempt-fill "other"]]
             [low {:ending :write :row "initial"} :stop]]]
      (let [menu (click/actions ex/view saved)
            result (fault/after-mark ex/view saved)]
        (is (= (assoc ending :reviewer-named true) (dissoc result :hole)))
        (is (= first-hole (first (get-in result [:hole :tied]))))
        (is (= (= :fault (:ending result))
               (not-any? #{:attempt-fill :write-pattern} (keep #(when (vector? %) (first %)) menu))))
        (is (= :valid (get-in result [:hole :certificate :run])))))))

(deftest writes-retain-their-order-and-ignore-approvals
  ;; ordinaryWrites agrees when neither a request nor typing is offered.
  (let [only (click/actions ex/view waiting)
        pending (add-row waiting "aaa" :untyped 1/2)
        mixed (click/actions ex/view pending)
        both (click/apply ex/view pending [:fit-row "aaa"] ex/none-answer)]
    (is (= [ex/writing] (fault/write-menu only) (#'move/writes only)))
    (is (= [ex/writing [:fit-row "aaa"] :stop] mixed))
    (is (nil? (#'move/writes mixed)))
    (is (= [ex/writing] (fault/write-menu ex/view pending)))
    (is (= :write (:ending (fault/after-mark ex/view pending))))
    (let [typing-menu [ex/writing ex/typing :stop]]
      (is (nil? (#'move/writes typing-menu)))
      (is (= [ex/writing] (fault/write-menu typing-menu))))
    (is (= [ex/writing [:write-pattern "aaa"]] (fault/write-menu ex/view both)))
    (is (= {:ending :write :row "initial" :reviewer-named true}
           (dissoc (fault/after-mark ex/view both) :hole)))))

(deftest marked-choice
  ;; Streak.markChoice, independent of how the mark was reached.
  (let [ordinary (move/choose ex/view ex/fresh 2)
        marked (fault/compare-choice ex/view ex/fresh true ordinary)]
    (is (= ordinary (fault/compare-choice ex/view ex/fresh false ordinary)))
    (is (fault/check ex/view ex/fresh false ordinary ordinary))
    (is (= {:ending :fault :name "the reviewer's instructions" :reviewer-named true}
           (dissoc marked :hole)))
    (is (fault/check ex/view ex/fresh true ordinary marked))
    (doseq [flag [nil 0 :named "false" []]]
      (is (= {:refusal :invalid-named-flag} (fault/compare-choice ex/view ex/fresh flag ordinary)))
      (is (false? (fault/check ex/view ex/fresh flag ordinary ordinary))))))

(deftest passing-ends-delivered
  ;; passingEndsDelivered and deliveredChoice, 7c29efa5d3.
  (let [done (click/apply ex/view ex/typed ex/fill ex/passing)
        ordinary (move/choose ex/view done 2)
        exhausted (fuel/decide ex/view ex/typed [] 2 0)
        held (fuel/decide ex/view done [] 2 0)
        calls (atom 0)]
    (is (= :done (:selected ordinary)))
    (with-redefs [step/run-trial (fn [& _]
                                  (swap! calls inc)
                                  {:refusal :unexpected-hole-trial})]
      (is (= {:ending :delivered} (fault/after-mark ex/view done)))
      (doseq [flag [true false nil] choice [ordinary {:horizon 2 :selected :stop}]]
        (is (= ordinary (fault/compare-choice ex/view done flag choice)))
        (is (true? (fault/check ex/view done flag choice ordinary)))
        (is (false? (fault/check ex/view done flag choice (assoc ordinary :selected :stop)))))
      (doseq [decision [held exhausted {:refusal :already-refused} nil]]
        (let [result (fault/named-at-allowance ex/view done decision)]
          (is (= (move/choose ex/view done nil) result))
          (is (true? (fault/check-at-allowance ex/view done decision result))))))
    (is (zero? @calls))))

(deftest refusals-keep-their-names
  (let [bad (assoc ex/fresh :splits [{}])]
    (is (= {:refusal [:split-ended 0]}
           (fault/write-menu ex/view bad) (fault/after-mark ex/view bad))))
  (let [delivered (click/apply ex/view ex/typed ex/fill ex/passing)
        malformed (assoc delivered :splits [{}])]
    (is (click/delivered malformed))
    (is (= {:refusal [:split-ended 0]} (fault/after-mark ex/view malformed))))
  (with-redefs [step/run-trial (constantly {:refusal [:trial :invalid-certificate]})]
    (is (= {:refusal [:trial :invalid-certificate]} (fault/after-mark ex/view waiting)))))

(deftest ties-retain-menu-order-in-plain-data
  (let [saved (add-row ex/typed "other" :typed 1/2)
        other [:attempt-fill "other"]]
    (with-redefs [step/run-trial (constantly {:selected #{other ex/fill}})]
      (let [result (fault/after-mark ex/view saved)]
        (is (= {:ending :attempt :row "initial" :reviewer-named true} (dissoc result :hole)))
        (is (= [ex/fill other] (get-in result [:hole :tied]) (get-in result [:hole :selected])))))))

(deftest check-rebuilds-hole-settings
  (let [saved ex/typed
        changed (assoc-in saved [:mission :rows 0 :belief] 1/10)
        result (fault/after-mark ex/view saved)
        record (get-in result [:hole :trial])
        other (fault/after-mark ex/view changed)
        expected (step/settings-for (move/hole-model saved (click/actions ex/view saved)))
        checker engine/check-record
        calls (atom [])]
    (with-redefs [engine/check-record
                  (fn [& args]
                    (when (= record (first args)) (swap! calls conj args))
                    (apply checker args))]
      (is (fault/check ex/view saved true ex/fill result))
      (is (= [record expected] (first @calls))))
    (is (fault/check ex/view changed true ex/fill other))
    (is (false? (fault/check ex/view saved true ex/fill other)))
    (is (false? (fault/check ex/view saved true ex/fill (assoc result :row "other"))))
    (is (false? (fault/check ex/view saved true ex/fill (assoc-in result [:hole :trial] {}))))))

(deftest reviewer-fault-is-in-the-closed-set
  (let [lib 'futon2.aif.wm.reviewer-fault
        source (slurp (io/resource "futon2/aif/wm/reviewer_fault.clj"))
        audit (closed/audit [lib source])]
    (is (contains? (:namespaces audit) lib))
    (is (empty? (:errors audit)))
    (is (= closed/allowed (:edges audit)))))

(deftest failed-at-allowance-still-offers-an-attempt
  ;; failedAtAllowance and failedStillOffered use the same failed fill.
  (let [saved (click/apply ex/view ex/typed ex/fill ex/failing)
        ordinary (move/choose ex/view saved 2)
        ending (fault/compare-choice ex/view saved true ordinary)
        decision (fuel/decide ex/view saved [] 2 0)
        result (fault/named-at-allowance ex/view saved decision)]
    (is (= [ex/fill :stop] (click/actions ex/view saved)))
    (is (= {:ending :stop :reviewer-named true} (dissoc ending :hole)))
    (is (true? (fault/check ex/view saved true ordinary ending)))
    (is (false? (fault/check ex/view saved true ordinary (dissoc ending :reviewer-named))))
    (is (= :returned (get-in decision [:move :kind])))
    (is (seq (get-in decision [:record :left])))
    (is (true? (fuel/check ex/view saved [] 2 0 decision)))
    (is (= {:ending :fault :name fault/instructions-fault :reviewer-named true}
           (dissoc result :record :trial :hole)))
    (is (= (select-keys decision [:record :trial :hole])
           (select-keys result [:record :trial :hole])))
    (is (true? (fault/check-at-allowance ex/view saved decision result)))
    (doseq [other [(dissoc result :reviewer-named)
                   (assoc-in result [:record :fuel] 1)]]
      (is (false? (fault/check-at-allowance ex/view saved decision other))))
    (is (false? (fault/check-at-allowance ex/view waiting decision result)))
    (let [different (fuel/decide ex/view ex/fresh [] 2 0)]
      (is (false? (fault/check-at-allowance ex/view ex/fresh different result))))))

(deftest typed-and-writing-at-allowance
  ;; typedAtAllowance preserves the engine's attempt, including ties.
  ;; The extra request on a second row makes allowance 1 too small on the write case.
  (let [typed (add-row ex/typed "other" :typed 1/2)
        writing (add-row waiting "other" :untyped 1/2)]
    (doseq [[saved n kind] [[typed 0 :act] [waiting 0 :returned] [writing 1 :returned]]]
      (let [decision (fuel/decide ex/view saved [] 2 n)
            result (fault/named-at-allowance ex/view saved decision)]
        (is (true? (fuel/check ex/view saved [] 2 n decision)))
        (is (seq (get-in decision [:record :left])))
        (is (= kind (get-in decision [:move :kind])))
        (if (= :act kind)
          (is (= [ex/fill [:attempt-fill "other"]] (get-in decision [:move :hole-ties])))
          (is (seq (get-in decision [:move :reasons]))))
        (is (= (assoc decision :reviewer-named true) result))
        (is (true? (fault/check-at-allowance ex/view saved decision result)))))))

(deftest supplied-exit-is-the-only-hole-trial
  (let [ordinary (fuel/decide ex/view ex/typed [] 2 0)
        readings {:fill {"initial" 1/10}}
        learned (fuel/decide ex/view ex/typed [] 2 0 readings)
        calls (atom 0)]
    (is (= ex/fill (get-in ordinary [:move :action])))
    (is (= {:kind :returned :reasons [["initial" [:not-better]]]} (:move learned)))
    (is (false? (= (:hole ordinary) (:hole learned))))
    (is (true? (fuel/check ex/view ex/typed [] 2 0 learned readings)))
    (with-redefs [step/run-trial (fn [& _]
                                  (swap! calls inc)
                                  {:refusal :second-hole-trial})]
      (let [result (fault/named-at-allowance ex/view ex/typed learned)]
        (is (= :fault (:ending result)))
        (is (= (:hole learned) (:hole result)))
        (is (true? (fault/check-at-allowance ex/view ex/typed learned result)))
        (is (false? (fault/check-at-allowance ex/view ex/typed ordinary result)))))
    (is (= 0 @calls))))

(deftest only-an-exhausted-decision-has-an-allowance-ending
  (let [complete (fuel/decide ex/view ex/fresh [] 2 260)
        refused (fuel/decide ex/view ex/fresh [] 2 -1)
        exhausted (fuel/decide ex/view ex/fresh [] 2 0)]
    (is (empty? (get-in complete [:record :left])))
    (is (seq (get-in exhausted [:record :left])))
    (doseq [decision [complete nil [] (dissoc exhausted :record)]]
      (let [result (fault/named-at-allowance ex/view ex/fresh decision)]
        (is (= {:refusal :allowance-not-exhausted} result))
        (is (false? (fault/check-at-allowance ex/view ex/fresh decision result)))))
    (doseq [decision [(assoc-in exhausted [:move :kind] :other) (dissoc exhausted :hole)]]
      (is (= {:refusal :invalid-allowance-exit}
             (fault/named-at-allowance ex/view ex/fresh decision))))
    (is (= {:refusal :invalid-plan-fuel} refused
           (fault/named-at-allowance ex/view ex/fresh refused)))
    (is (false? (fault/check-at-allowance ex/view ex/fresh refused refused)))))
