(ns futon2.aif.want-cascade-acceptance
  "The want term of a want cascade under acceptance per row (D1, ruled
  2026-12-04): a cascade is accepted when every row it serves is served, and a
  row is served when any one regularity recruited for it stands.

  The shared scorer's class channel accepts a state holding ANY acceptance
  token, so through it a cascade counts as accepted when any one of its
  regularities stands, and every further regularity is one more chance. This
  namespace computes the chance of the outcome by the ruled reading and applies
  the same chance = sum over outcomes of q(o) c(o) (Lean
  `WantFreeEnergy.chance`), with the same terminal class preference. It does
  not go through the shared scorer and is not on the click path.

  A regularity recruited for several rows is one regularity: it stands or it
  does not, once, for the target, and its novelty is counted once."
  (:require [clojure.set :as set]
            [futon2.aif.cascade-shape-g :as shape-g]))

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

(defn score
  "CASCADE is {:id .. :nodes [{:row .. :pattern ..}]}; TEST-HISTORY is pattern ->
  {:stood n :refuted m}. Returns the terms, or {:refusal :too-many-rows} over
  MAX-ROWS rows (the sum has 2^rows terms)."
  ([cascade test-history] (score cascade test-history shape-g/terminal-class-preference))
  ([cascade test-history class-preference]
   (let [row->patterns (reduce (fn [m {:keys [row pattern]}]
                                 (update m row (fnil conj #{}) pattern))
                               {} (:nodes cascade))
         patterns (apply set/union #{} (vals row->patterns))
         counts (into {} (map (juxt identity #(counts-of test-history %))) patterns)
         theta (into {} (map (fn [[p [a b]]] [p (/ a (+ a b))])) counts)]
     (if (< max-rows (count row->patterns))
       {:cascade-id (:id cascade) :refusal :too-many-rows :rows (count row->patterns)}
       (let [q (acceptance-chance row->patterns theta)
             chance (+ (* q (:focused class-preference))
                       (* (- 1 q) (:stop-the-line class-preference)))
             novelty (reduce + (map (fn [[a b]] (/ 1 (* 2 (+ a b)))) (vals counts)))
             want-term (- (Math/log (double chance)))]
         {:cascade-id (:id cascade)
          :rows (count row->patterns)
          :regularities (count patterns)
          :recruits (count (:nodes cascade))
          :acceptance-chance q
          :chance chance
          :want-term want-term
          :novelty novelty
          :G (- want-term (double novelty))})))))
