(ns futon2.aif.want-cascade-acceptance-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.want-cascade-acceptance :as sut]))

(defn- cascade [& row-patterns]
  {:id "c" :nodes (mapv (fn [[r p]] {:row r :pattern p}) row-patterns)})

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
