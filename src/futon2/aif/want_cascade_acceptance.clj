(ns futon2.aif.want-cascade-acceptance
  "The want term of a want cascade under acceptance per row (D1, ruled
  2026-12-04): a cascade is accepted when every row it serves is served, and a
  row is served when any one regularity recruited for it stands.

  The shared scorer's class channel accepts a state holding ANY acceptance
  token, so through it a cascade counts as accepted when any one of its
  regularities stands, and every further regularity is one more chance. This
  namespace computes the chance of the outcome by the ruled reading and applies
  the same chance = sum over outcomes of q(o) c(o) (Lean
  `WantFreeEnergy.chance`), with the same terminal class preference. The
  chance, the want term and the novelty credit are computed by the existing
  ports of the Lean (`futon2.aif.want-free-energy`, `cascade-coapply-g`), not
  by arithmetic of this namespace's own. It keeps no ambiguity term (a recorded
  departure: `want_cascade_acceptance_conformance_test`). It does not go
  through the shared scorer. It is on the click path: want-reading-policies
  scores every want policy of the menu with `score`, and the runner's
  validate-want-score! re-scores the chosen action with it.

  A regularity recruited for several rows is one regularity: it stands or it
  does not, once, for the target, and its novelty is counted once."
  (:require [clojure.set :as set]
            [futon2.aif.cascade-coapply-g :as coapply-g]
            [futon2.aif.cascade-shape-g :as shape-g]
            [futon2.aif.want-free-energy :as wfe]))

(defn- counts-of [test-history pattern]
  (let [h (get test-history pattern)]
    [(inc (or (:stood h) 0)) (inc (or (:refuted h) 0))]))

(defn- subsets [xs]
  (reduce (fn [acc x] (into acc (map #(conj % x)) acc)) [#{}] xs))

(defn acceptance-chance
  "The chance that every row has a standing regularity. ROW->PATTERNS maps a
  row to the set of patterns recruited for it; THETA maps a pattern to its
  chance of standing; patterns stand independently. By inclusion and exclusion
  over rows: sum over sets S of rows of (-1)^|S| times the chance that no
  pattern of any row in S stands. A row with no pattern is never served."
  [row->patterns theta]
  (reduce + (for [s (subsets (keys row->patterns))]
              (* (if (even? (count s)) 1 -1)
                 (reduce * 1 (map #(- 1 (theta %))
                                  (apply set/union #{} (map row->patterns s))))))))

(def max-rows 20)

(defn- want
  "Chance and want term of acceptance chance Q, by the Lean ports
  (`want-free-energy/chance`, `want-term`): the prediction has two outcomes,
  accepted with chance Q and not accepted, and the want effect gives the first
  the focused weight and the second the stop-the-line weight."
  [q class-preference]
  (let [prediction {:accepted q :not-accepted (- 1 q)}
        effect {:accepted (:focused class-preference)
                :not-accepted (:stop-the-line class-preference)}]
    {:chance (wfe/chance prediction effect)
     :want-term (wfe/want-term prediction effect)}))

(defn- novelty-of
  "One credit per regularity, by the Lean port (`cascade-coapply-g/beta-novelty`)."
  [counts]
  (reduce + (map (fn [[a b]] (coapply-g/beta-novelty [a b])) counts)))

(defn score
  "CASCADE is {:id .. :nodes [{:row-id .. :pattern ..}]}; TEST-HISTORY is pattern ->
  {:stood n :refuted m}. Returns the terms, or {:refusal :too-many-rows} over
  MAX-ROWS rows (the sum has 2^rows terms)."
  ([cascade test-history] (score cascade test-history shape-g/terminal-class-preference))
  ([cascade test-history class-preference]
   (let [row->patterns (reduce (fn [m {:keys [row-id pattern]}]
                                 (update m row-id (fnil conj #{}) pattern))
                               {} (:nodes cascade))
         patterns (apply set/union #{} (vals row->patterns))
         counts (into {} (map (juxt identity #(counts-of test-history %))) patterns)
         theta (into {} (map (fn [[p [a b]]] [p (/ a (+ a b))])) counts)]
     (if (< max-rows (count row->patterns))
       {:cascade-id (:id cascade) :refusal :too-many-rows :rows (count row->patterns)}
       (let [q (acceptance-chance row->patterns theta)
             {:keys [chance want-term]} (want q class-preference)
             novelty (novelty-of (vals counts))]
         {:cascade-id (:id cascade)
          :rows (count row->patterns)
          :regularities (count patterns)
          :recruits (count (:nodes cascade))
          :acceptance-chance q
          :chance chance
          :want-term want-term
          :novelty novelty
          :G (- want-term (double novelty))})))))

(defn test-order
  "The order in which a cascade's regularities are tested (Joe, 2026-12-04:
  \"regularities that serve more rows first\"). At each step take the
  regularity that serves the most of the rows that so far have the fewest
  tested regularities; ties go to the one serving more rows overall, then to
  the one recruited first. So a regularity shared by every row comes first,
  and after it each row gets one more before any row gets two."
  [cascade]
  (let [nodes (:nodes cascade)
        patterns (vec (distinct (map :pattern nodes)))
        first-seen (zipmap patterns (range))
        rows-of (reduce (fn [m {:keys [row-id pattern]}] (update m pattern (fnil conj #{}) row-id))
                        {} nodes)
        rows (set (map :row-id nodes))]
    (loop [order [] depth (zipmap rows (repeat 0)) remaining (set patterns)]
      (if (empty? remaining)
        order
        (let [least (apply min (vals depth))
              least-rows (set (keep (fn [[r d]] (when (= d least) r)) depth))
              pick (first (sort-by (fn [p] [(- (count (filter least-rows (rows-of p))))
                                            (- (count (rows-of p)))
                                            (first-seen p)])
                                   remaining))]
          (recur (conj order pick)
                 (reduce #(update %1 %2 inc) depth (rows-of pick))
                 (disj remaining pick)))))))

(defn score-at-horizon
  "The terms when only the first H regularities of `test-order` can be tested:
  one step is one test. A row none of whose regularities is among those tested
  cannot be served, so a cascade whose rows cannot all be reached in H tests
  has acceptance chance 0; novelty is counted for the tested regularities only
  and is at most H times the largest single credit."
  ([cascade test-history h] (score-at-horizon cascade test-history h shape-g/terminal-class-preference))
  ([cascade test-history h class-preference]
   (let [order (test-order cascade)
         tested (set (take h order))
         kept (filterv #(tested (:pattern %)) (:nodes cascade))
         all-rows (set (map :row-id (:nodes cascade)))
         reached (set (map :row-id kept))
         full (score (assoc cascade :nodes kept) test-history class-preference)]
     (if (:refusal full)
       full
       (let [q (if (= all-rows reached) (:acceptance-chance full) 0)
             {:keys [chance want-term]} (want q class-preference)]
         (assoc full
                :horizon h
                :tested (vec (take h order))
                :rows (count all-rows)
                :rows-reached (count reached)
                :acceptance-chance q
                :chance chance
                :want-term want-term
                :G (- want-term (double (:novelty full)))))))))
