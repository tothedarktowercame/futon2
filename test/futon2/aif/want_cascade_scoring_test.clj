(ns futon2.aif.want-cascade-scoring-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.want-cascade-scoring :as scoring]))

(defn node
  "A node at line ROW; its row-id is \"M#r<ROW>\" unless ROW-ID is given
  (a row moved to another line keeps its row-id)."
  ([row pattern] (node row (str "M#r" row) pattern))
  ([row row-id pattern]
   {:row row :row-id row-id :pattern pattern :judgement "strong"}))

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
    (is (= #{[["M#r1" "p/a"]] [["M#r2" "p/b"]]}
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
    (is (= [["M#r1" "p/shared"] ["M#r2" "p/shared"]] units))
    (is (= (count units) (count (distinct units))))))

;; item 21 slice 6b: units and stands tokens name rows by row-id

(deftest a-cascade-one-line-lower-gives-the-same-units-tokens-and-counts
  (let [at (fn [shift]
             (cascade "c" [(node (+ 3 shift) "M#aaa" "p/one")
                           (node (+ 5 shift) "M#bbb" "p/one")
                           (node (+ 5 shift) "M#bbb" "p/two")]))
        history {"p/one" {:stood 2 :refuted 1}}
        ;; node :row and the cascade's :wants (a vector of lines, slice 6c)
        ;; are the only line-keyed parts
        strip (fn [c] (-> c (dissoc :wants) (update :nodes (partial mapv #(dissoc % :row)))))
        candidate (fn [c] (scoring/candidate (assoc c :target "M")
                                             (get (scoring/pattern-counts [c] history) "c")))]
    (is (= (strip (at 0)) (strip (at 1))) "the two cascades differ only in node :row and :wants")
    (is (= (candidate (at 0)) (candidate (at 1)))
        "units, :produces tokens and theta are the same")
    (is (= (scoring/pattern-counts [(at 0)] history)
           (scoring/pattern-counts [(at 1)] history)))
    (is (= (:bare-prior-units (meta (scoring/pattern-counts [(at 0)] history)))
           (:bare-prior-units (meta (scoring/pattern-counts [(at 1)] history)))))))

(deftest the-stands-token-names-the-row-by-its-row-id
  (let [c (scoring/candidate (assoc (cascade "c" [(node 7 "M#abc123def456" "p/one")])
                                    :target "M"))
        unit ["M#abc123def456" "p/one"]]
    (is (= #{["M" :regularity-stands "M#abc123def456" "p/one"]}
           (get-in c [:precedence :co-apply :patterns unit :produces])))))
