(ns futon2.aif.wm.plan-replan-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.closed-set-test :as closed-set]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-retype :as retype]
            [futon2.aif.wm.lifecycle-retype-test :as example]
            [futon2.aif.wm.plan-fuel :as fuel]
            [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.plan-next-move :as next-move]
            [futon2.aif.wm.plan-replan :as plan]
            [futon2.aif.wm.plan-retype :as menu]))

(def view example/view)
(def supply example/supply)
(defn ready []
  (click/apply view ex/fresh ex/fitting [:fit example/both]))

(defn rewritten []
  (:saved (retype/write view example/failed example/expected example/typing example/replacement)))

(defn closed-second-fault []
  (let [saved (click/apply view (rewritten) ex/fill
                           (example/failure example/new-statement "second work" :statement))
        after (click/apply view saved ex/fitting ex/none-answer)]
    (retype/remember view saved ex/fitting ex/none-answer after)))

(defn moves-only [decision]
  (select-keys (:move decision) [:kind :action :plan-ties :hole-ties :reasons]))

(deftest final-choice-and-short-on-fault
  ;; WholeClickRetype.picking, finalChoice and shortOnFault, 761fc87acf.
  (let [failed example/failed
        full (plan/decide view failed supply 4 3)
        short (plan/decide view failed supply 4 2)
        question [:ask-split "initial"]]
    (is (menu/special? view failed))
    (is (= {:kind :act :action ex/typing-alt :plan-ties [ex/typing-alt question] :hole-ties []}
           (moves-only full)))
    (is (= [:complete 3 3] (get-in full [:record :label])))
    (is (= {:kind :returned :reasons (move/reasons failed)} (:move short)))
    (is (= [ex/typing-alt] (get-in short [:record :leaders])))
    (is (= [:best-found-within 2 2 1] (get-in short [:record :label])))
    (is (= 2 (count (get-in short [:record :looked]))))
    (is (= 1 (count (get-in short [:record :left]))))
    (is (plan/check view failed supply 4 3 full))
    (is (plan/check view failed supply 4 2 short))
    (is (false? (plan/check view failed supply 4 4 short)))
    (is (false? (plan/check view failed supply 4 3 (assoc-in full [:move :action] question))))))

(deftest first-plan-and-tried-again
  ;; WholeClickRetype.firstPlan, noFuel and triedAgain, 761fc87acf.
  (let [saved (ready)
        first-plan (plan/decide view saved supply 4 3)
        no-fuel (plan/decide view saved supply 4 0)]
    (is (= {:kind :act :action ex/typing :plan-ties [ex/typing ex/typing-alt] :hole-ties []}
           (moves-only first-plan)))
    (is (= {:kind :returned :reasons (move/reasons saved)} (:move no-fuel)))
    (is (= [:nothing-looked-at 0 3] (get-in no-fuel [:record :label])))
    (doseq [[s n] [[saved 3] [saved 0] [example/typed 3] [(rewritten) 3]]]
      (let [expected (fuel/decide view s supply 4 n)
            actual (plan/decide view s supply 4 n)]
        (is (= expected actual))
        (is (= (pr-str expected) (pr-str actual)))
        (is (plan/check view s supply 4 n actual))))
    (doseq [s [example/typed (rewritten)]]
      (is (= {:kind :act :action ex/fill :plan-ties [] :hole-ties []}
             (moves-only (plan/decide view s supply 4 3)))))))

(deftest actions-are-offered-and-returns-name-the-rows
  ;; SituatedReplan.offered and namedReturn, 761fc87acf.
  (doseq [[saved n] [[(ready) 3] [example/typed 1] [example/failed 3] [(rewritten) 1] [(closed-second-fault) 1]]
          allowance (range (inc n))]
    (let [decision (plan/decide view saved supply 4 allowance)
          {:keys [kind action reasons]} (:move decision)
          ordinary (click/actions view saved)
          extra (mapv next-move/split-action (next-move/extra view saved))
          menu (menu/order view saved supply)]
      (is (= n (+ (count (get-in decision [:record :looked]))
                  (count (get-in decision [:record :left])))))
      (case kind
        :act (do (is (not= :stop action))
                 (is (some #{action} (concat menu ordinary extra))))
        :returned (do (is (= (move/reasons saved) reasons))
                      (is (map? (:record decision))))
        (is false (pr-str decision))))))

(deftest missing-patterns-and-delivery-precede-search
  ;; SituatedReplan.noScan and heldOnly, plus SituatedRetyping.resolve.
  (let [calls (atom [])
        ordinary (ready)
        delivered (click/apply view (rewritten) ex/fill [:fill example/new-statement ex/pass [] nil])
        early (fn [& _] (swap! calls conj :search) {:refusal :searched-too-early})]
    (with-redefs [fuel/listing early fuel/search early]
      (doseq [[saved expected-key] [[ordinary (:pattern ex/p)] [example/failed (:pattern ex/alt)]]
              patterns [nil []]
              allowance [0 3]]
        (let [decision (plan/decide view saved patterns 4 allowance)]
          (is (= {:kind :missing-pattern :row "initial" :key expected-key} (:move decision)))
          (is (not (contains? decision :record)))
          (is (plan/check view saved patterns 4 allowance decision))))
      (is (click/delivered delivered))
      (let [ordinary-held (plan/decide view delivered [] 4 0)]
        (is (= {:move {:kind :held-already}} ordinary-held))
        ;; Delivery hides the special work on a well-formed save. Force the
        ;; branch to exercise its delivered shortcut, before context.
        (with-redefs [menu/special? (constantly true)
                      menu/context early]
          (let [special-held (plan/decide view delivered nil 4 0)]
            (is (= {:kind :held-already} (:move special-held)))
            (is (not (contains? special-held :record)))
            (is (plan/check view delivered nil 4 0 special-held))
            (is (false? (plan/check view delivered nil 4 0 ordinary-held))))))
      (is (empty? @calls)))))

(deftest enough-fuel-agrees-with-the-ordinary-choice
  ;; SituatedReplan.sufficient, 761fc87acf.
  (doseq [[saved n] [[ex/fresh 2] [(ready) 3] [example/typed 1] [(rewritten) 1]]]
    (is (false? (menu/special? view saved)))
    (is (= (move/decide-move view saved supply 4)
           (:move (plan/decide view saved supply 4 n)))))
  (let [ordinary (plan/decide view (ready) supply 4 3)
        special (plan/decide view example/failed supply 4 3)]
    (is (false? (plan/check view (ready) supply 4 3 special)))
    (is (false? (plan/check view example/failed supply 4 3 ordinary)))))

(deftest hand-over-uses-the-saved-hole-trial
  ;; SituatedRetyping.pick, 761fc87acf, on a second statement fault with
  ;; its fit question closed. This prepared save has no eligible additions.
  (let [saved (closed-second-fault)
        decision (plan/decide view saved supply 4 1)
        ordinary (click/actions view saved)
        hand (next-move/hand-over {:saved saved} ordinary)]
    (is (menu/special? view saved))
    (is (= [] (:base (menu/context view saved supply))))
    (is (= [:hand-over] (get-in decision [:record :leaders])))
    (is (= [:complete 1 1] (get-in decision [:record :label])))
    (is (= :stop (:selected hand)))
    (is (= {:kind :returned :reasons (move/reasons saved)} (:move decision)))
    (is (= (get-in hand [:hole :trial]) (:hole decision)))
    (is (plan/check view saved supply 4 1 decision)))
  (let [saved (closed-second-fault)
        richer (assoc-in saved [:mission :rows 0 :belief] 1/2)
        decision (plan/decide view richer supply 4 1)]
    (is (= [:hand-over] (get-in decision [:record :leaders])))
    (is (= {:kind :act :action ex/fill :plan-ties [] :hole-ties []} (moves-only decision)))
    (is (plan/check view richer supply 4 1 decision))))

(deftest hand-over-in-a-plan-tie-does-not-run-the-hole
  ;; SituatedRetyping.pick, 761fc87acf, on a supplied complete tie.
  (let [calls (atom [])
        result {:complete? true :record {:leaders [:hand-over ex/typing-alt]}}]
    (with-redefs [fuel/search (constantly result)
                  next-move/hand-over (fn [& _]
                                        (swap! calls conj :hole)
                                        {:selected ex/fill
                                         :hole {:tied [ex/fill [:attempt-fill "other"]]}})]
      (is (= {:kind :act :action ex/typing-alt :plan-ties [ex/typing-alt :hand-over] :hole-ties []}
             (moves-only (plan/decide view example/failed supply 4 3))))
      (is (empty? @calls)))))

(deftest certificates-are-checked-against-the-saved-model
  (let [saved (closed-second-fault)
        original (plan/decide view saved supply 4 1)
        replay-hole (next-move/hand-over {:saved saved} (click/actions view saved))
        other-save (assoc-in saved [:mission :rows 0 :belief] 1/2)
        other-menu (click/actions view other-save)
        other-hole (next-move/hand-over {:saved other-save} other-menu)
        other-record (get-in other-hole [:hole :trial])
        other-settings (step/settings-for (next-move/hole-model other-save other-menu))
        forged (assoc original :hole other-record)]
    (is (plan/check view saved supply 4 1 original))
    (is (= :valid (:run (engine/check-record other-record other-settings))))
    (is (not= (:hole original) other-record))
    ;; Make replay equality alone accept, so only the intended model check
    ;; can reject the valid record from the other saved hole.
    (with-redefs [next-move/hand-over
                  (constantly (assoc-in replay-hole [:hole :trial] other-record))]
      (is (= forged (plan/decide view saved supply 4 1)))
      (is (false? (plan/check view saved supply 4 1 forged))))
    (with-redefs [fuel/check-search (constantly false)]
      (is (false? (plan/check view saved supply 4 1 original))))))

(deftest refuses-by-name-before-or-during-the-search
  (let [refused {:refusal :reader-unavailable}
        early (fn [& _] (throw (ex-info "read before fuel" {})))
        saved example/failed]
    (with-redefs [menu/special? early]
      (doseq [allowance [nil -1 1/2 "5"]]
        (is (= {:refusal :invalid-plan-fuel} (plan/decide view saved supply 4 allowance)))
        (is (false? (plan/check view saved supply 4 allowance {})))))
    (with-redefs [menu/special? (constantly refused)]
      (is (= refused (plan/decide view saved supply 4 3))))
    (with-redefs [menu/context (constantly refused)]
      (is (= refused (plan/decide view saved supply 4 3))))
    (with-redefs [fuel/search (constantly refused)]
      (is (= refused (plan/decide view saved supply 4 3))))
    (with-redefs [fuel/search (constantly {:complete? true :record {:leaders [:hand-over]}})
                  step/run-trial (constantly refused)]
      (is (= [:hole :reader-unavailable] (:refusal (plan/decide view saved supply 4 3)))))
    (with-redefs [fuel/search (constantly {:complete? true :record {:leaders [:hand-over]}})
                  move/reasons (constantly refused)]
      (is (= refused (plan/decide view saved supply 4 3))))))

(deftest new-entry-point-is-inside-the-closed-set
  (let [{:keys [errors edges namespaces]} (closed-set/audit '[futon2.aif.wm.plan-replan] nil)]
    (is (contains? namespaces 'futon2.aif.wm.plan-replan))
    (is (empty? errors) (pr-str errors))
    (is (empty? edges) (pr-str edges))))

(deftest same-at-todays-readings
  ;; SituatedReplan.compareAtToday, on the ordinary and fault fixtures.
  (doseq [[saved typing] [[(ready) 1/4] [example/failed 1/4]]
          n [0 1 2 260]]
    (let [belief (click/prior saved ex/fill)
          readings {:request {"initial" typing} :typing-row {"initial" typing}
                    :fill {"initial" belief} :question {"initial" 1/4} :review nil}
          plain (plan/decide view saved supply 4 n)
          explicit (plan/decide view saved supply 4 n readings)]
      (is (= plain explicit))
      (is (= (pr-str plain) (pr-str explicit))))))

(deftest replan-rechecks-the-callers-readings
  ;; A completed and an exhausted run on each route, with a different forecast.
  (let [high {:typing-row {"initial" 1}}
        low {:typing-row {"initial" 1/10}}
        invalid {:fill {"initial" -1/10}}]
    (doseq [saved [(ready) example/failed]
            n [2 260]]
      (let [plain (plan/decide view saved supply 4 n)
            picked (plan/decide view saved supply 4 n high)]
        (is (false? (= plain picked)))
        (is (true? (plan/check view saved supply 4 n picked high)))
        (is (false? (plan/check view saved supply 4 n picked low)))
        (is (false? (plan/check view saved supply 4 n plain invalid)))))
    (doseq [saved [(ready) example/failed]
            b [-1/10 11/10]]
      (is (= {:refusal :invalid-fill-belief}
             (plan/decide view saved [] 4 0 {:fill {"initial" b}}))))
    (let [delivered (click/apply view (rewritten) ex/fill [:fill example/new-statement ex/pass [] nil])]
      (is (= :held-already (get-in (plan/decide view delivered [] 4 0 invalid) [:move :kind]))))))

(deftest supplied-beliefs-drive-a-finished-hand-over
  (let [saved (assoc-in (closed-second-fault) [:mission :rows 0 :belief] 1/2)
        low {:fill {"initial" 1/10}}
        half {:fill {"initial" 1/2}}
        stopped (plan/decide view saved supply 4 1 low)
        attempted (plan/decide view saved supply 4 1 half)]
    (is (= :retype (:path stopped)))
    (is (:complete? stopped))
    (is (= {:kind :returned :reasons [["initial" [:not-better]]]} (:move stopped)))
    (is (= ex/fill (get-in attempted [:move :action])))
    (is (true? (plan/check view saved supply 4 1 stopped low)))
    (is (false? (plan/check view saved supply 4 1 stopped half)))))
