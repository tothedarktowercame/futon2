(ns futon2.aif.want-cascade-scoring-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.want-cascade-scoring :as scoring]))

(defn node [row pattern]
  {:row row :pattern pattern :judgement "strong"})

(defn cascade [id nodes]
  {:id id :wants (vec (distinct (map :row nodes))) :nodes nodes :joins []})

(defn envelope [& cascades]
  {:schema :wm/want-cascades-v1 :target "M" :mission-sha256 "mission"
   :cascades (vec cascades)})

(defn by-id [result]
  (into {} (map (juxt :cascade-id identity)) result))

(deftest equal-structure-and-bare-priors-tie
  (let [result (scoring/compare-cascades
                (envelope (cascade "a" [(node 1 "p/a")])
                          (cascade "b" [(node 2 "p/b")])) {} {})]
    (is (vector? result) (pr-str result))
    (is (= 1 (count (set (map :G-efe result)))))
    (is (= #{"a" "b"} (set (:g-tie (first result)))))
    (is (= #{[[1 "p/a"]] [[2 "p/b"]]}
           (set (map :bare-prior-units result))))))

(deftest stood-history-reduces-novelty-and-makes-g-higher
  (let [result (scoring/compare-cascades
                (envelope (cascade "tested" [(node 1 "p/tested")])
                          (cascade "bare" [(node 2 "p/bare")]))
                {"p/tested" {:stood 5 :refuted 0}} {})
        entries (by-id result)]
    (is (< (get-in entries ["tested" :certificate :g-terms :expected-information-gain])
           (get-in entries ["bare" :certificate :g-terms :expected-information-gain])))
    (is (> (get-in entries ["tested" :G-efe]) (get-in entries ["bare" :G-efe])))
    (is (= 1 (get-in entries ["bare" :rank])))
    (is (empty? (get-in entries ["tested" :bare-prior-units])))))

(deftest shared-regularity-covering-two-wants-scores-differently
  (let [result (scoring/compare-cascades
                (envelope (cascade "two" [(node 1 "p/shared") (node 2 "p/shared")])
                          (cascade "one" [(node 3 "p/other")])) {} {})
        entries (by-id result)]
    (is (not= (get-in entries ["two" :G-efe]) (get-in entries ["one" :G-efe])))
    (is (< (get-in entries ["two" :G-efe]) (get-in entries ["one" :G-efe]))
        "two frontier units contribute more novelty at the bare prior")))

(deftest unit-id-is-unique-per-row-and-pattern
  (let [c (scoring/candidate
           (assoc (cascade "shared" [(node 1 "p/shared") (node 2 "p/shared")])
                  :target "M"))
        units (get-in c [:precedence :co-apply :units])]
    (is (= [[1 "p/shared"] [2 "p/shared"]] units))
    (is (= (count units) (count (distinct units))))))
