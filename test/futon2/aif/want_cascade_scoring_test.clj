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

(defn- terms [entry]
  {:g (:G-efe entry)
   :novelty (get-in entry [:certificate :g-terms :expected-information-gain])
   :want (get-in entry [:certificate :steps 0 :want-term])})

(deftest test-history-moves-both-the-chance-and-the-novelty
  (let [result (scoring/compare-cascades
                (envelope (cascade "stood" [(node 1 "p/stood")])
                          (cascade "bare" [(node 2 "p/bare")])
                          (cascade "refuted" [(node 3 "p/refuted")]))
                {"p/stood" {:stood 5 :refuted 0} "p/refuted" {:stood 0 :refuted 5}} {})
        entries (by-id result)
        stood (terms (entries "stood")) bare (terms (entries "bare")) refuted (terms (entries "refuted"))]
    (is (vector? result) (pr-str result))
    (is (every? number? (mapcat vals [stood bare refuted])) (pr-str [stood bare refuted]))
    (is (< (:novelty stood) (:novelty bare)) "a tested regularity has less left to learn")
    (is (= (:novelty stood) (:novelty refuted)) "novelty counts tests, whichever way they went")
    (is (< (:want stood) (:want bare) (:want refuted))
        "the want term follows the chance the regularity stands")
    (is (< (:g stood) (:g refuted)) "a regularity that kept failing does not score like one that kept standing")
    (is (empty? (get-in entries ["stood" :bare-prior-units])))))

(deftest reader-judgement-does-not-enter-the-score
  (let [run (fn [judgement]
              (-> (scoring/compare-cascades
                   (envelope (cascade "a" [(assoc (node 1 "p/a") :judgement judgement)])) {} {})
                  first :G-efe))]
    (is (= (run "strong") (run "weak")))))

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
