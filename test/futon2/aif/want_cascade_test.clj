(ns futon2.aif.want-cascade-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.row-id :as row-id]
            [futon2.aif.want-cascade :as cascade]))

(defn- entry [pattern relation judgement]
  {:pattern pattern :relation relation :judgement judgement
   :because (str pattern " because") :why "w" :test "t"})

(def ^:private record
  {:schema :wm/want-recruitment-v1 :target "M-x" :mission-sha256 "m" :library-commit "l"
   :wants [{:row 1 :row-id "M-x#r1" :recruited [(entry "a/one" "explains-why-open" "strong")
                               (entry "a/shared" "says-why-it-should-close" "moderate")]}
           {:row 2 :row-id "M-x#r2" :recruited [(entry "a/shared" "bears-against-the-plan" "strong")]}
           {:row 3 :row-id "M-x#r3" :recruited [(entry "b/alone" "says-why-it-should-close" "strong")]}
           {:row 4 :row-id "M-x#r4" :recruited [] :thin true :drafted {:id "m-x/drafted" :text "…"}}
           {:row 5 :row-id "M-x#r5" :recruited [] :thin false :drafted nil}]})

(def ^:private candidates
  ;; keyed by row-id since item 21 slice 3
  {"M-x#r1" [{:pattern "a/one" :pool "library"} {:pattern "a/shared" :pool "proposed"}]
   "M-x#r2" [{:pattern "a/shared" :pool "proposed"}]
   "M-x#r3" [{:pattern "b/alone"}]})

(def ^:private id-12 (row-id/cascade-id "M-x" ["M-x#r1" "M-x#r2"]))
(def ^:private id-3 (row-id/cascade-id "M-x" ["M-x#r3"]))

(deftest a-shared-regularity-pastes-two-wants-into-one-cascade
  (let [result (cascade/cascades record candidates)
        by-id (into {} (map (juxt :id identity)) (:cascades result))
        joined (by-id id-12)
        alone (by-id id-3)]
    (is (= (sort [id-12 id-3]) (mapv :id (:cascades result)))
        "the two cascades, listed sorted by id")
    (is (= (mapv #(get-in record [:wants % :row-id]) [0 1]) (:wants joined))
        "the joined cascade's wants are rows 1 and 2, named by row-id")
    (is (= [{:at {:want "M-x#r1"} :between ["a/one" "a/shared"]}
            {:at {:regularity "a/shared"} :between ["M-x#r1" "M-x#r2"]}]
           (:joins joined)))
    (is (= [] (:joins alone)))
    (testing "a want with nothing recruited is not a cascade"
      (is (= [{:row 4 :row-id "M-x#r4" :thin true :drafted "m-x/drafted"}
              {:row 5 :row-id "M-x#r5" :thin false :drafted nil}]
             (:unserved result))))
    (testing "a pool the manifest did not record is absent, not a default"
      (is (= {:status :absent :reason :pool-not-recorded} (:pool (first (:nodes alone))))))
    (testing "scoring inputs are counts read off the nodes"
      (is (= {:id id-12 :wants 2 :nodes 3 :explains 1 :doubts 1 :untested 3 :proposed 2 :pool-unknown 0}
             (cascade/scoring-inputs joined)))
      (is (= {:id id-3 :wants 1 :nodes 1 :explains 1 :doubts 0 :untested 1 :proposed 0 :pool-unknown 1}
             (cascade/scoring-inputs alone))))))

(deftest without-a-shared-regularity-the-wants-stay-apart
  (let [apart (update record :wants (fn [wants] (assoc-in (vec wants) [1 :recruited 0 :pattern] "a/other")))]
    (is (= (sort (map #(row-id/cascade-id "M-x" [%]) ["M-x#r1" "M-x#r2" "M-x#r3"]))
           (mapv :id (:cascades (cascade/cascades apart candidates)))))))

;; item 21 slice 6a: joins and :unserved name rows by row-id

(defn- want [line row-id & patterns]
  {:row line :row-id row-id
   :recruited (mapv #(entry % "explains-why-open" "strong") patterns)})

(defn- one-record [& wants]
  {:schema :wm/want-recruitment-v1 :target "M-y" :mission-sha256 "m" :library-commit "l"
   :wants (vec wants)})

(deftest two-patterns-on-one-row-join-at-its-row-id-wherever-the-row-sits
  (let [at-line (fn [line]
                  (-> (cascade/cascades (one-record (want line "M-y#aaa" "p/one" "p/two")) {})
                      :cascades first :joins))]
    (is (= [{:at {:want "M-y#aaa"} :between ["p/one" "p/two"]}] (at-line 7)))
    (is (= (at-line 7) (at-line 8))
        "the row one line lower is the same row, so the join is the same")))

(deftest one-pattern-on-two-rows-joins-their-row-ids
  (let [joins (-> (cascade/cascades (one-record (want 3 "M-y#ccc" "p/shared")
                                                (want 9 "M-y#bbb" "p/shared"))
                                    {})
                  :cascades first :joins)]
    (is (= [{:at {:regularity "p/shared"} :between ["M-y#bbb" "M-y#ccc"]}] joins)
        "row-ids, sorted as row-ids (not by line)")))

(deftest an-unserved-want-carries-its-row-id-and-its-line
  (is (= [{:row 4 :row-id "M-y#ddd" :thin false :drafted nil}]
         (:unserved (cascade/cascades (one-record (want 4 "M-y#ddd")) {})))))

;; item 21 slice 6d: a cascade's id is made from its rows' row-ids

(deftest a-cascade-id-names-its-rows-not-their-lines
  (let [ids (fn [& wants] (mapv :id (:cascades (cascade/cascades (apply one-record wants) {}))))
        two (ids (want 3 "M-y#aaa" "p/shared") (want 5 "M-y#bbb" "p/shared"))]
    (is (re-matches #"M-y#c-[0-9a-f]{12}" (first two)))
    (is (= [(row-id/cascade-id "M-y" ["M-y#aaa" "M-y#bbb"])] two))
    (is (= two (ids (want 4 "M-y#aaa" "p/shared") (want 6 "M-y#bbb" "p/shared")))
        "the same rows at other lines")
    (is (= two (ids (want 5 "M-y#bbb" "p/shared") (want 3 "M-y#aaa" "p/shared")))
        "the same rows listed in another order")
    (is (not= two (ids (want 3 "M-y#aaa" "p/shared") (want 5 "M-y#ccc" "p/shared")))
        "another row set")
    (is (not= ["M-y#aaa"] (ids (want 3 "M-y#aaa" "p/one")))
        "a one-row cascade is not named as its row")))

;; item 21 slice 6e: a cascade's :wants lists row-ids

(deftest a-cascade-wants-its-rows-by-row-id-sorted-wherever-they-sit
  (let [wants-at (fn [a b] (-> (cascade/cascades (one-record (want a "M-y#bbb" "p/shared")
                                                             (want b "M-y#aaa" "p/shared"))
                                                 {})
                               :cascades first :wants))]
    (is (= ["M-y#aaa" "M-y#bbb"] (wants-at 3 5))
        "sorted as row-ids, not by line: M-y#bbb sits on the earlier line")
    (is (= (wants-at 3 5) (wants-at 4 6)) "the same cascade one line lower")))
