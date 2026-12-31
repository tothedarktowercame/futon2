(ns futon2.aif.wm.plan-next-move-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-first-fit-test :as fit]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.plan-next-move :as move]
            [futon2.aif.wm.plan-typing-choice :as plan]
            [futon2.aif.wm.plan-typing-choice-test :as fixture]))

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
  ;; tied and winners. V-LEAN-85 answer 8, both fits on initial and a
  ;; request on other. Only the aggregate of first moves picks the request.
  (let [saved (assoc fixture/saved :mission fit/two)
        t (System/nanoTime)
        result (decision fixture/view saved 3)
        best (apply max-key #(get-in % [:mass :lo]) (get-in result [:plan :plans]))]
    (println "Three entries, length three, seconds" (/ (- (System/nanoTime) t) 1e9))
    (is (close-to? [0.330326 0.235700 0.382994 0.050980] result)
        (str "First-move masses " (masses result)))
    (is (= [:add-square 0] (first (:plan best))))
    (is (= [:fit-row "other"] (:selected result)))
    (is (= [[:fit-row "other"]] (get-in result [:plan :tied])))))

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
  (let [tied (#'move/ordered {} [ex/fill :stop] #{:stop ex/fill})]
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
