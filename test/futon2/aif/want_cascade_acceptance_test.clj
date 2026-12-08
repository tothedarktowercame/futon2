(ns futon2.aif.want-cascade-acceptance-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.want-cascade-acceptance :as sut]))

(defn- cascade [& row-patterns]
  {:id "c" :nodes (mapv (fn [[r p]] {:row r :row-id (str "M#r" r) :pattern p}) row-patterns)})

(deftest one-row-is-served-by-any-one-regularity
  (is (= 1/2 (:acceptance-chance (sut/score (cascade [1 "a"]) {}))))
  (is (= 3/4 (:acceptance-chance (sut/score (cascade [1 "a"] [1 "b"]) {}))))
  ;; chance = q * 0.55 + (1 - q) * 0.05
  (is (= 3/10 (:chance (sut/score (cascade [1 "a"]) {})))))

(deftest every-row-must-be-served
  ;; two rows, one untested regularity each: 1/2 * 1/2, where "any one stands" gives 3/4
  (is (= 1/4 (:acceptance-chance (sut/score (cascade [1 "a"] [2 "b"]) {}))))
  ;; adding a row lowers the chance of acceptance
  (is (< (:acceptance-chance (sut/score (cascade [1 "a"] [1 "b"] [2 "c"]) {}))
         (:acceptance-chance (sut/score (cascade [1 "a"] [1 "b"]) {})))))

(deftest a-regularity-recruited-for-two-rows-is-one-regularity
  (let [shared (sut/score (cascade [1 "a"] [2 "a"]) {})]
    ;; it stands once for both rows: 1/2, not 1/4
    (is (= 1/2 (:acceptance-chance shared)))
    (is (= 1 (:regularities shared)))
    (is (= 2 (:recruits shared)))
    (is (= 1/4 (:novelty shared))))
  ;; rows {a b} and {b c}: served unless b fails and (a or c) fails = 1 - 1/2 * 3/4
  (is (= 5/8 (:acceptance-chance
              (sut/score (cascade [1 "a"] [1 "b"] [2 "b"] [2 "c"]) {})))))

(deftest test-history-moves-the-chance-and-the-novelty
  (let [stood (sut/score (cascade [1 "a"]) {"a" {:stood 5 :refuted 0}})
        refuted (sut/score (cascade [1 "a"]) {"a" {:stood 0 :refuted 5}})]
    (is (= 6/7 (:acceptance-chance stood)))
    (is (= 1/7 (:acceptance-chance refuted)))
    (is (= 1/14 (:novelty stood)))
    (is (< (:G stood) (:G refuted)))))

(deftest too-many-rows-is-refused-not-guessed
  (is (= :too-many-rows
         (:refusal (sut/score (apply cascade (map #(vector % (str "p" %)) (range 21))) {})))))

(def ^:private warrant-limit-11+46
  ;; the cascade worked through on wip/cascade-worked-example.html
  (cascade [11 "pin"] [11 "standing"] [11 "verify"] [46 "standing"] [46 "idempotent"]))

(deftest more-rows-first-then-one-more-per-row
  (is (= ["standing" "pin" "idempotent" "verify"] (sut/test-order warrant-limit-11+46)))
  ;; no shared regularity: one per row before a second for any row
  (is (= ["a" "c" "b"] (sut/test-order (cascade [1 "a"] [1 "b"] [2 "c"])))))

(deftest the-worked-example-at-each-horizon
  (is (= [1/2 1/2 5/8 11/16]
         (mapv #(:acceptance-chance (sut/score-at-horizon warrant-limit-11+46 {} %)) [1 2 3 4])))
  (is (= [1/4 1/2 3/4 1]
         (mapv #(:novelty (sut/score-at-horizon warrant-limit-11+46 {} %)) [1 2 3 4])))
  ;; a longer horizon than the cascade changes nothing
  (is (= (:G (sut/score warrant-limit-11+46 {}))
         (:G (sut/score-at-horizon warrant-limit-11+46 {} 9)))))

(deftest more-rows-than-the-horizon-cannot-be-accepted
  (let [three (cascade [1 "a"] [2 "b"] [3 "c"])
        at-2 (sut/score-at-horizon three {} 2)]
    (is (= 0 (:acceptance-chance at-2)))
    (is (= 2 (:rows-reached at-2)))
    (is (= 1/20 (:chance at-2)))
    ;; and it scores worse than a one-row cascade at the same horizon
    (is (> (:G at-2) (:G (sut/score-at-horizon (cascade [1 "a"] [1 "b"]) {} 2))))
    (is (= 1/8 (:acceptance-chance (sut/score-at-horizon three {} 3))))))

;; item 21 slice 6b: rows are grouped by row-id, so a cascade whose rows sit
;; one line lower, with the same row-ids, scores and orders identically
(deftest the-worked-example-one-line-lower-is-unchanged
  (let [lower (update warrant-limit-11+46 :nodes (partial mapv #(update % :row inc)))]
    (is (= (sut/test-order warrant-limit-11+46) (sut/test-order lower)))
    (is (= (sut/score warrant-limit-11+46 {}) (sut/score lower {})))
    (is (= (mapv #(sut/score-at-horizon warrant-limit-11+46 {} %) [1 2 3 4])
           (mapv #(sut/score-at-horizon lower {} %) [1 2 3 4])))))
