(ns futon2.aif.wm.whole-click-fuel-test
  "WholeClick.ClickInputOn.fuel, performed, drive, replay and clickWithFuel,
   and WholeClickRetype at mathlib4 761fc87acf. Saves from lifecycle-retype-test,
   plan-replan-test and fit-question-test."
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.closed-set-test :as closed-set]
            [futon2.aif.wm.fit-question-test :as question]
            [futon2.aif.wm.learned-preferences :as pref]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.lifecycle-cost-test :as cost-ex]
            [futon2.aif.wm.lifecycle-retype :as retype]
            [futon2.aif.wm.lifecycle-retype-test :as example]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.plan-replan :as replan]
            [futon2.aif.wm.plan-replan-test :as replan-ex]
            [futon2.aif.wm.plan-retype :as menu]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as clicks]))

;; WholeClickRetype: view, supply, ready, typed, failed, w, rewritten, endState, reply.
(def view example/view)
(def supply example/supply)
(def pass-answer [:fill example/new-statement ex/pass [] nil])
(def finding (example/failure example/old "commit" :statement))
(def w example/expected)

(defn ready [] (replan-ex/ready))
(defn rewritten [] (replan-ex/rewritten))
(defn end-state [] (click/apply view (rewritten) ex/fill pass-answer))

(defn reply [saved _ action]
  (case (first action)
    :type-hole (if (= ex/typing action) ex/accept example/replacement)
    :attempt-fill (if (= 3 (count (:trail saved))) finding pass-answer)
    :fit-row [:fit example/both]
    :nothing))

(defn trace
  ([saved fuel] (trace saved 4 fuel))
  ([saved n fuel]
   (whole/drive reply n saved view supply nil (cost/initial-costs) (pref/initial-book) fuel)))

(def start-reading (get-in ex/fresh [:mission :rows 0 :hole :place :reading]))

(defn input
  "WholeClickRetype.input: the saved mission a is ready."
  [fuel]
  (-> clicks/input
      (assoc :saved {"a" (ready)} :view (constantly view) :patterns (constantly supply)
             :text (constantly start-reading) :fuel fuel)
      (assoc-in [:raw :pub :sources 0 1] (:source start-reading))
      (assoc-in [:raw :roster 1 :pin] (:source start-reading))))

(defn- unlabelled
  "WholeClick.TraceOn.unlabelled, and the two fields only one side writes."
  [t]
  (-> t
      (update :moves #(mapv (fn [m] (dissoc m :comparison)) %))
      (dissoc :terminal :conventions :decisions :end-decision)))

(defn- unlabelled-record [r]
  (cond-> (dissoc r :fuel :conventions)
    (:trace r) (update :trace unlabelled)))

(deftest whole-and-counted
  ;; WholeClickRetype.whole and counted: fuel 3.
  (let [t (trace (ready) 3)
        moves (:moves t)
        result (whole/click (input 3) reply)]
    (is (= [ex/typing ex/fill ex/typing-alt ex/fill] (mapv :action moves)))
    (is (= [nil nil w nil] (mapv :withdrawal moves)))
    (is (= {:row "initial" :old "proposal" :position 3 :fit (:pattern ex/alt) :statement "proposal!"} w))
    (is (= [ex/accept finding example/replacement pass-answer] (mapv :verdict moves)))
    (is (= :delivered (:ending t)))
    (is (= (end-state) (:last t)))
    (is (= [:by-convention] (filterv some? (mapv :convention moves))))
    (is (= 1 (:conventions t)))
    ;; Delivered by the last move at the full length: no terminal decision.
    (is (not (contains? t :terminal)))
    (is (not (contains? t :decisions)))
    (is (every? map? (mapv :comparison moves)))
    (is (= [example/typed example/failed (rewritten)] (mapv :after (take 3 moves))))
    (is (= {"a" (end-state)} (:store result)))
    (is (= 1 (get-in result [:record :conventions])))
    (is (= 3 (get-in result [:record :fuel])))
    (is (= {:valid? true :failures #{}} (whole/check (input 3) result)))))

(deftest fuel-is-given-afresh
  ;; Each decision gets the whole fuel again: the first uses all of it
  ;; and the next still compares its plans.
  (let [t (trace (ready) 3)
        records (mapv #(get-in % [:comparison :record]) (:moves t))]
    (is (= [3 3 3 3] (mapv :fuel records)))
    (is (= [:complete 3 3] (:label (first records))))
    (is (= [3 1 3 1] (whole/plans-compared t)))
    (is (every? pos? (mapv #(count (:looked %)) records)))
    (is (= (mapv #(count (:looked (:record %))) (mapv :comparison (:moves t)))
           (whole/plans-compared t)))))

(deftest no-fuel-returns-with-a-record
  ;; WholeClickRetype.noFuel: fuel 0.
  (let [t (trace (ready) 0)
        result (whole/click (input 0) reply)]
    (is (= [] (:moves t)))
    (is (= [:returned (move/reasons (ready))] (:ending t)))
    (is (map? (get-in t [:terminal :record])))
    (is (= [:nothing-looked-at 0 3] (get-in t [:terminal :record :label])))
    (is (= [0] (whole/plans-compared t)))
    (is (= {"a" (click/append-return (ready) (move/reasons (ready)) false)} (:store result)))
    (is (= [:returned (move/reasons (ready)) false] (peek (get-in result [:store "a" :trail]))))
    (is (= {:valid? true :failures #{}} (whole/check (input 0) result)))))

(deftest short-on-fault
  ;; WholeClickRetype.shortOnFault: drive length 2 from the failed save, fuel 2.
  (let [t (trace example/failed 2 2)]
    (is (= [] (:moves t)))
    (is (= [:returned (move/reasons example/failed)] (:ending t)))
    (is (map? (get-in t [:terminal :record])))
    ;; The best found within the fuel is evidence only: it is not acted on.
    (is (= [ex/typing-alt] (get-in t [:terminal :record :leaders])))
    (is (= [:best-found-within 2 2 1] (get-in t [:terminal :record :label])))))

(deftest held-already-and-drive-at-zero
  (let [done (end-state)
        left (trace done 4 3)
        zero (trace done 0 3)]
    (is (click/delivered done))
    (is (= :delivered (:ending left)))
    (is (= {:kind :held-already} (get-in left [:terminal :move])))
    (is (= :delivered (:ending zero)))
    (is (not (contains? zero :terminal)))
    (is (= [] (whole/plans-compared left)))))

(deftest bounded-with-fuel
  ;; WholeClick.boundedWithFuel and namedReturn.
  (doseq [[saved plans] [[(ready) 3] [example/typed 1] [example/failed 3] [(rewritten) 1]]
          fuel (range (inc plans))
          n (range 5)]
    (let [t (trace saved n fuel)
          moves (:moves t)]
      (is (<= (count moves) n))
      (is (every? map? (mapv :comparison moves)))
      (when (and (vector? (:ending t)) (= :returned (first (:ending t))))
        (is (< (count moves) n))
        (is (= :returned (get-in t [:terminal :move :kind])))
        (is (map? (get-in t [:terminal :record])))
        (is (= (move/reasons (:last t)) (second (:ending t)))))
      (when (= :delivered (:ending t))
        (is (click/delivered (:last t))))
      (when (and (vector? (:ending t)) (= :length-reached (first (:ending t))))
        (is (= n (count moves)))
        (is (not (contains? t :terminal)))))))

(deftest enough-run
  ;; WholeClick.enoughRun and enoughClick on ordinary saves. sufficientRun
  ;; asks that remember changes no save, so no reply here is a negative fit.
  (doseq [r [clicks/replies clicks/misses]]
    (let [plain (whole/click clicks/input r)
          fueled (whole/click (assoc clicks/input :fuel 200) r)
          t (get-in fueled [:record :trace])]
      (is (= (unlabelled-record (:record plain)) (unlabelled-record (:record fueled))))
      (is (= (:store plain) (:store fueled)))
      (doseq [k (range 5)]
        (is (= (whole/store-at {} (:record plain) k) (whole/store-at {} (:record fueled) k))))
      (is (= 0 (:conventions t)))
      (is (every? nil? (mapv :withdrawal (:moves t))))
      ;; A return, or delivery with moves left (held already), keeps :terminal.
      (is (= (or (and (vector? (:ending t)) (= :returned (first (:ending t))))
                 (and (= :delivered (:ending t)) (< (count (:moves t)) 4)))
             (contains? t :terminal)))
      (is (= {:valid? true :failures #{}} (whole/check (assoc clicks/input :fuel 200) fueled))))))

(deftest a-negative-fit-is-stamped-and-the-published-view-kept
  ;; written-run answers the first fit request with none-fits, so it is
  ;; outside sufficientRun: with fuel that answer is stamped. The view for
  ;; the next move is the ordinary step's, from the save before the move.
  (let [plain (whole/drive clicks/written-run 4 clicks/fresh ex/view)
        t (whole/drive clicks/written-run 4 clicks/fresh ex/view [] nil (cost/initial-costs)
                       (pref/initial-book) 200)
        first-after (get-in t [:moves 0 :after])]
    (is (= (mapv :action (:moves plain)) (mapv :action (:moves t))))
    (is (= (:ending plain) (:ending t)))
    (is (= ex/enlarged (:view plain) (:view t)))
    (is (= (retype/asked ex/view clicks/fresh "initial") (get-in first-after [:trail 0 1 :asked])))
    (is (= (assoc-in (get-in plain [:moves 0 :after]) [:trail 0 1 :asked] (get-in first-after [:trail 0 1 :asked]))
           first-after))
    (is (not (contains? t :terminal)))))

(deftest saved-last-and-replay
  ;; WholeClick.replay_prefix and savedLast, on whole too.
  (doseq [[saved fuel] [[(ready) 3] [(ready) 1] [clicks/fresh 200]]]
    (let [v (if (= clicks/fresh saved) ex/view view)
          r (if (= clicks/fresh saved) clicks/written-run reply)
          t (whole/drive r 4 saved v (if (= clicks/fresh saved) [] supply) nil
                         (cost/initial-costs) (pref/initial-book) fuel)
          moves (:moves t)
          pairs (mapv (juxt :action :verdict) moves)
          reads (mapv #(:current (:before %)) moves)
          changes (mapv whole/trace-step moves)]
      (doseq [k (range (inc (count moves)))]
        (is (= (whole/save-moves {} "a" (take k moves))
               (first (whole/replay "a" (take k pairs) {} saved v (take k reads) (take k changes))))))
      (is (= (:last t) (second (whole/replay "a" pairs {} saved v reads changes))))
      (is (= (:view t) (get (whole/replay "a" pairs {} saved v reads changes) 2)))))
  (let [t (trace (ready) 3)
        moves (:moves t)
        pairs (mapv (juxt :action :verdict) moves)
        reads (mapv #(:current (:before %)) moves)
        changes (mapv whole/trace-step moves)]
    (is (= [[nil true] [nil true] [w true] [nil true]] changes))
    (is (= {"a" (end-state)} (first (whole/replay "a" pairs {} (ready) view reads changes))))
    ;; Without the withdrawal, or without the changes, it does not.
    (is (not= {"a" (end-state)}
              (first (whole/replay "a" pairs {} (ready) view reads (assoc changes 2 [nil true])))))
    (is (not= {"a" (end-state)} (first (whole/replay "a" pairs {} (ready) view))))))

(deftest kept-repeated-no-second
  ;; WholeClickRetype.Review.kept, repeated and noSecond, on the fit-question
  ;; saves: a stamped negative answer is in the save after the move, and the
  ;; question is not asked a second time.
  (let [v question/view
        first-answer (question/apply-and-remember v ex/fresh question/negative)
        second-answer (question/apply-and-remember v first-answer question/negative)
        asked (retype/asked v first-answer "initial")
        seat (fn [_ _ action] (if (= ex/fitting action) question/negative :nothing))
        t (whole/drive seat 4 first-answer v [] nil (cost/initial-costs) (pref/initial-book) 3)
        plain (whole/drive seat 4 first-answer v [] nil (cost/initial-costs) (pref/initial-book))
        after (get-in t [:moves 0 :after])]
    (is (false? (retype/closed-question? v first-answer "initial")))
    (is (= [ex/fitting] (mapv :action (:moves t))))
    (is (= second-answer after))
    (is (= [:rejected ex/fitting :refused-before [:unjudged ex/cited "author" asked]]
           (peek (:trail after))))
    (is (retype/closed-question? v after "initial"))
    (is (= #{} (menu/requests v after)))
    (is (= :returned (first (:ending t))))
    ;; Without fuel nothing is stamped, and the question is asked again.
    (is (not= after (get-in plain [:moves 0 :after])))
    (is (false? (retype/closed-question? v (get-in plain [:moves 0 :after]) "initial")))))

(defn- other-statement [saved v action]
  (if (= ex/typing-alt action)
    [:typing ex/alt "another statement" "replacement" :adequate #{} ""]
    (reply saved v action)))

(deftest reply-with-another-statement
  ;; SituatedRetyping.write: the row is cleared and the trail gets the rejection.
  (let [t (whole/drive other-statement 4 (ready) view supply nil (cost/initial-costs)
                       (pref/initial-book) 3)
        third (get-in t [:moves 2])
        answer [:typing ex/alt "another statement" "replacement" :adequate #{} ""]]
    (is (= ex/typing-alt (:action third)))
    (is (= w (:withdrawal third)))
    (is (= {:kind :untyped} (get-in (click/find-row (:after third) "initial") [:hole :typing])))
    (is (= [:rejected ex/typing-alt :no-fit-in-hand (click/describe answer)] (peek (:trail (:after third)))))
    (is (= 4 (count (:moves t))))))

(deftest measured-run
  ;; Receipts, the cut and the learned book as without fuel.
  (let [previous (cost-ex/high :stop 4)
        base (assoc clicks/input :saved {"a" clicks/typed} :costs previous
                    :frame (clicks/measured-frame [:whole :high] [:whole :low]))
        cut (assoc clicks/input :costs (cost/initial-costs)
                   :frame (clicks/measured-frame [:unknown ["judge"]] nil))]
    (doseq [[i r] [[base clicks/misses] [cut clicks/replies]]]
      (let [plain (whole/click i r)
            fueled (whole/click (assoc i :fuel 200) r)
            pt (get-in plain [:record :trace])
            ft (get-in fueled [:record :trace])]
        (is (= (unlabelled-record (:record plain)) (unlabelled-record (:record fueled))))
        (is (= (whole/receipts pt) (whole/receipts ft)))
        (is (= (:store plain) (:store fueled)))
        (is (= (whole/machine-at i (:record plain) 4)
               (whole/machine-at (assoc i :fuel 200) (:record fueled) 4)))
        (is (:valid? (whole/check (assoc i :fuel 200) fueled)))))
    (let [ft (get-in (whole/click (assoc cut :fuel 200) clicks/replies) [:record :trace])]
      (is (= [:unmeasured [:unknown ["judge"]]] (:ending ft)))
      (is (not (contains? ft :terminal))))
    (let [ft (get-in (whole/click (assoc base :fuel 200) clicks/misses) [:record :trace])]
      (is (= :returned (first (:ending ft))))
      (is (= :returned (get-in ft [:terminal :move :kind])))
      (is (some? (:wait ft))))))

(deftest malformed-fuel-is-refused-before-anything
  (doseq [bad [-1 1/2 "3" nil 2.0 :many]]
    (let [calls (atom 0)
          seat (fn [& _] (swap! calls inc) :nothing)
          frame (fn [& _] (swap! calls inc) ["x" [:whole :low]])]
      (with-redefs [run/run (fn [& _] (swap! calls inc) {})]
        (is (= {:refusal :invalid-plan-fuel} (whole/click (assoc (input 3) :fuel bad :frame frame) seat)))
        (is (= {:refusal :invalid-plan-fuel} (whole/decide (assoc (input 3) :fuel bad))))
        (is (= {:valid? false :failures #{:invalid-plan-fuel}}
               (whole/check (assoc (input 3) :fuel bad) {:record {} :store {}}))))
      (is (= 0 @calls))
      (when (some? bad)
        (is (= {:refusal :invalid-plan-fuel}
               (whole/drive seat 4 (ready) view supply nil (cost/initial-costs) (pref/initial-book) bad)))
        (is (= {:refusal :invalid-plan-fuel}
               (whole/recorded-trace 4 (ready) view supply nil false (cost/initial-costs)
                                     (pref/initial-book) bad {:moves []})))
        (is (= 0 @calls)))))
  ;; Zero is a number.
  (is (= [] (:moves (trace (ready) 0)))))

(deftest refusals-end-the-trace-by-name
  (let [real-decide replan/decide
        decided (atom 0)]
    (with-redefs [replan/decide (fn [v saved ps horizon fuel & [readings]]
                                  (if (= 2 (swap! decided inc))
                                    {:refusal :reader-unavailable}
                                    (real-decide v saved ps horizon fuel readings)))]
      (let [t (trace (ready) 3)]
        (is (= 1 (count (:moves t))))
        (is (= [:plan-refusal :reader-unavailable] (get-in t [:ending :reason]))))))
  (doseq [[redef reason] [[{#'retype/withdrawal (constantly {:refusal :unreadable})} [:withdrawal-refusal :unreadable]]
                          [{#'retype/write (fn [_ saved & _] {:error :bad-write :saved saved})} :bad-write]
                          [{#'retype/remember (constantly {:refusal :bad-stamp})} [:remember-refusal :bad-stamp]]]]
    (with-redefs-fn redef
      (fn []
        (let [t (trace (ready) 3)]
          (is (= [] (:moves t)))
          (is (= :outside-lean (get-in t [:ending :kind])))
          (is (= reason (get-in t [:ending :reason])))))))
  ;; A refusal after a move keeps the moves before it.
  (let [real-withdrawal retype/withdrawal]
    (with-redefs [retype/withdrawal (fn [v saved ps action]
                                      (if (= ex/typing-alt action)
                                        {:refusal :unreadable}
                                        (real-withdrawal v saved ps action)))]
      (let [t (trace (ready) 3)]
        (is (= [ex/typing ex/fill] (mapv :action (:moves t))))
        (is (= [:withdrawal-refusal :unreadable] (get-in t [:ending :reason])))))))

(deftest check-compares-fuel-and-each-decision
  (let [result (whole/click (input 3) reply)
        returned (whole/click (input 0) reply)
        plain (whole/click (dissoc (input 3) :fuel) reply)
        failures (fn [i r] (:failures (whole/check i r)))]
    (is (= {:valid? true :failures #{}} (whole/check (dissoc (input 3) :fuel) plain)))
    ;; Another number, or none, either way round.
    (is (contains? (failures (input 2) result) :fuel))
    (is (contains? (failures (dissoc (input 3) :fuel) result) :fuel))
    (is (contains? (failures (dissoc (input 3) :fuel) result) :comparison))
    (is (contains? (failures (input 3) plain) :fuel))
    (is (contains? (failures (input 3) plain) :comparison))
    ;; Named failures for the fields a run with fuel writes.
    (is (contains? (failures (input 3) (assoc-in result [:record :trace :moves 2 :withdrawal]
                                                 (assoc w :position 2)))
                   :withdrawal))
    (is (contains? (failures (input 3) (update-in result [:record :trace :moves 2] dissoc :convention))
                   :convention))
    (is (contains? (failures (input 3) (assoc-in result [:record :trace :moves 0 :comparison :record :leaders]
                                                 [ex/typing-alt]))
                   :comparison))
    (is (contains? (failures (input 0) (assoc-in returned [:record :trace :terminal :record :label]
                                                 [:complete 0 0]))
                   :terminal))
    (is (contains? (failures (input 0) (update-in returned [:record :trace] dissoc :terminal))
                   :terminal))))

(deftest certificates-checked-on-each-moves-own-save
  ;; The recorded comparison is rechecked by plan-replan/check on the
  ;; move's own save, view and supply, never from the record.
  (let [result (whole/click (input 3) reply)
        seen (atom [])
        real-check replan/check]
    (with-redefs [replan/check (fn [v saved ps horizon fuel decision & [readings]]
                                 (swap! seen conj [saved ps fuel])
                                 (real-check v saved ps horizon fuel decision readings))]
      (is (:valid? (whole/check (input 3) result))))
    (is (= (mapv :before (get-in result [:record :trace :moves])) (mapv first @seen)))
    (is (= [supply supply supply supply] (mapv second @seen)))
    (is (= [3 3 3 3] (mapv #(get % 2) @seen)))
    (with-redefs [replan/check (constantly false)]
      (is (contains? (:failures (whole/check (input 3) result)) :certificate)))))

(deftest conventions-count-moves-with-a-convention
  (is (= 0 (:conventions (#'whole/tie-counts [{:plan-ties [ex/typing-alt [:ask-split "initial"]]}] true))))
  (is (= 1 (:conventions (#'whole/tie-counts [{:plan-ties [] :convention :by-convention}] true))))
  (is (not (contains? (#'whole/tie-counts [{:plan-ties []}] false) :conventions))))

(deftest without-fuel-nothing-changes
  ;; The Lean's none: same value and print as before, record included.
  (let [result (whole/click clicks/input clicks/replies)
        record (:record result)]
    (is (not (contains? record :fuel)))
    (is (not (contains? record :conventions)))
    (is (contains? (:trace record) :decisions))
    (is (not-any? #(contains? % :comparison) (get-in record [:trace :moves])))
    (is (= (pr-str (whole/drive clicks/replies 4 clicks/fresh ex/view))
           (pr-str (whole/drive clicks/replies 4 clicks/fresh ex/view [] nil (cost/initial-costs)
                                (pref/initial-book) nil))))))

(deftest whole-click-stays-in-the-closed-set
  (let [{:keys [errors edges]} (closed-set/audit '[futon2.aif.wm.whole-click] nil)]
    (is (empty? errors) (pr-str errors))
    (is (empty? edges) (pr-str edges))))
