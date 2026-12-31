(ns futon2.aif.wm.mission-survivors
  "SelectionSurvivors. Expand the compiled menu by tied-best target.
   The original row order and ascending target order enumerate alternatives.
   Results are diagnostics, outside the SelectionExplanation record."
  (:refer-clojure :exclude [next])
  (:require [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-record :as record]))

(defn next
  "SelectionSurvivors.next. A gate preserves the preceding comparison.
   A named count order descends and a generic order ascends."
  [menu previous step]
  (if-let [key (choice/order-key menu step)]
    (if (#{:by-unblocks :by-cone} step)
      (fn [a b] (>= (key a) (key b)))
      (fn [a b] (<= (key a) (key b))))
    previous))

(defn survivors
  "SelectionSurvivors.survivors. Apply the original row's compiled steps."
  [menu i]
  (choice/apply-selection-cascade menu (get-in menu [:policies i :steps])))

(defn last-key
  "SelectionSurvivors.lastKey. Without an order every comparison holds."
  [menu i]
  (reduce (partial next menu) (constantly true) (get-in menu [:policies i :steps])))

(defn best-tied
  "SelectionSurvivors.bestTied. Test against the final survivors, then
   deduplicate and enumerate target IDs independently of field order."
  [menu i]
  (let [remaining (survivors menu i)
        before? (last-key menu i)]
    (->> remaining
         (filter (fn [a] (every? #(before? a %) remaining)))
         (map :target)
         distinct
         sort
         vec)))

(defn canonical
  "SelectionSurvivors.canonical. Lexicographic (target, reach) order."
  [menu]
  (vec (sort-by (juxt :target :reach) (:field menu))))

(defn pairs
  "SelectionSurvivors.pairs. An empty survivor list contributes no pair."
  [menu]
  (vec (for [i (range (count (:policies menu)))
             target (best-tied menu i)]
         [i target])))

(defn target-policy
  "SelectionSurvivors.targetPolicy. Preserve the pattern list and use
   only the target gate, because the original row has already filtered."
  [menu i target]
  {:patterns (get-in menu [:policies i :patterns])
   :steps [[:gate :target target]]})

(defn pack
  "SelectionSurvivors.pack. Each policy position names one supplied pair."
  [menu pairs]
  (assoc (select-keys menu [:facts :mission-ids :kinds :rank-keys])
         :field (canonical menu)
         :policies (mapv (fn [[i target]] (target-policy menu i target)) pairs)))

(defn expand
  "SelectionSurvivors.expand and orderFree."
  [menu]
  (pack menu (pairs menu)))

(defn at-target
  "SelectionSurvivors.atTarget. Score the singleton candidate at reach zero."
  [menu inputs i target]
  (choice/score-policy (assoc menu :field [{:target target :reach 0}])
                       inputs (target-policy menu i target)))

(defn score-at
  "SelectionSurvivors.scoreAt. The expanded row uses the singleton target's
   feasibility chance through SelectionCascadeScores.scorePolicy."
  [menu inputs [i target]]
  (assoc (at-target menu inputs i target) :pair [i target]))

(defn work
  "SelectionSurvivors.work. Reconstruct the original structural charge
   from the supplied field and facts, then charge each expanded policy."
  ([menu] (work menu (pairs menu)))
  ([{:keys [field facts]} pairs]
   (let [code menu/code
         profiles (menu/profiles (mapv #(menu/profile code facts %) field))
         construction (menu/construction-work code field profiles)
         old (menu/work code field (menu/rows code profiles) construction)
         size (count (:order code))
         per-pair (+ (* (menu/longest code) size (count field)) size)]
     (+ old (* (count pairs) per-pair)))))

(defn- classes
  "Report exact prediction and novelty classes without changing trial size."
  [rows]
  (let [sizes (frequencies (map (juxt :law :novelty) (filter :g rows)))]
    {:class-count (count sizes) :class-sizes sizes}))

(defn score-pairs
  "SelectionSurvivors.pairs and scoreAt without forming a trial.
   The budget is checked before any belief is read."
  [menu inputs budget]
  (let [pairs (pairs menu)
        needed (work menu pairs)
        summary {:lean-record? false :pairs pairs :work needed :budget budget}]
    (if-let [cause (menu/budget-refusal needed budget)]
      (assoc summary :refusal cause)
      (let [rows (mapv (fn [index pair] (assoc (score-at menu inputs pair) :index index))
                       (range) pairs)]
        (merge summary {:rows rows} (classes rows))))))

(defn receipt
  "SelectionSurvivors.receipt. A refusal has no receipt."
  [menu budget decision]
  (if (:refusal decision)
    decision
    (assoc decision :receipt [(work menu) budget])))

(defn live-run
  "SelectionSurvivors.liveRun, refusesOver and sameWithin. Check the
   budget, then the empty-chain stop, then run SelectionDecision on every
   pair with a uniform habit. The engine trial is retained as :trial."
  [menu inputs budget]
  (let [pairs (pairs menu)
        needed (work menu pairs)
        summary {:lean-record? false :pairs pairs :work needed :budget budget}]
    (if-let [cause (menu/budget-refusal needed budget)]
      (assoc summary :refusal cause)
      (let [stop (record/stop-score (:preference inputs))]
        (if (:refusal stop)
          (merge summary stop)
          (let [live (assoc inputs :stop-g (:value stop) :habit (vec (repeat (count pairs) 1)))
                decision (choice/run (pack menu pairs) live)
                rows (mapv #(assoc %1 :pair %2) (:rows decision) pairs)
                result (cond-> (assoc (dissoc decision :record) :rows rows)
                         (:record decision) (assoc :trial (:record decision)))]
            (merge summary {:stop-g (:interval stop)} (classes rows)
                   (receipt menu budget result))))))))
