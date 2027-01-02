(ns futon2.aif.wm.reviewer-fault-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.closed-set-test :as closed]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-first-step :as step]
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
        (is (= ending (dissoc result :hole)))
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
    (is (= {:ending :write :row "initial"}
           (dissoc (fault/after-mark ex/view both) :hole)))))

(deftest marked-choice
  ;; Streak.markChoice, independent of how the mark was reached.
  (let [ordinary (move/choose ex/view ex/fresh 2)
        marked (fault/compare-choice ex/view ex/fresh true ordinary)]
    (is (= ordinary (fault/compare-choice ex/view ex/fresh false ordinary)))
    (is (fault/check ex/view ex/fresh false ordinary ordinary))
    (is (= {:ending :fault :name "the reviewer's instructions"} (dissoc marked :hole)))
    (is (fault/check ex/view ex/fresh true ordinary marked))
    (doseq [flag [nil 0 :named "false" []]]
      (is (= {:refusal :invalid-named-flag} (fault/compare-choice ex/view ex/fresh flag ordinary)))
      (is (false? (fault/check ex/view ex/fresh flag ordinary ordinary))))))

(deftest delivered-mark-is-still-a-fault
  (let [done (click/apply ex/view ex/typed ex/fill ex/passing)
        ordinary (move/choose ex/view done 2)]
    (is (= [:stop] (click/actions ex/view done)))
    (is (= :done (:selected ordinary)))
    (is (= ordinary (fault/compare-choice ex/view done false ordinary)))
    (is (= {:ending :fault :name fault/instructions-fault}
           (dissoc (fault/compare-choice ex/view done true ordinary) :hole)))))

(deftest refusals-keep-their-names
  (let [bad (assoc ex/fresh :splits [{}])]
    (is (= {:refusal [:split-ended 0]}
           (fault/write-menu ex/view bad) (fault/after-mark ex/view bad))))
  (with-redefs [step/run-trial (constantly {:refusal [:trial :invalid-certificate]})]
    (is (= {:refusal [:trial :invalid-certificate]} (fault/after-mark ex/view waiting)))))

(deftest ties-retain-menu-order-in-plain-data
  (let [saved (add-row ex/typed "other" :typed 1/2)
        other [:attempt-fill "other"]]
    (with-redefs [step/run-trial (constantly {:selected #{other ex/fill}})]
      (let [result (fault/after-mark ex/view saved)]
        (is (= {:ending :attempt :row "initial"} (dissoc result :hole)))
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
