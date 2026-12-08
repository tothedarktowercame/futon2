(ns futon2.aif.want-reading-policies-test
  "PC-C1a: one scored reading policy per want cascade. The record and
   candidates fixture is copied from want_cascade_test.clj (not edited)."
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.row-id :as row-id]
            [futon2.aif.want-cascade :as cascade]
            [futon2.aif.want-cascade-acceptance :as acceptance]
            [futon2.aif.want-cascade-scoring :as scoring]
            [futon2.aif.want-reading-policies :as sut]))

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

(deftest one-policy-per-cascade-each-scored-by-the-acceptance-scorer
  (let [envelope (cascade/cascades record candidates)
        history {"a/one" {:stood 3 :refuted 0}}
        result (sut/policies {:record record :candidates candidates
                              :test-history history})]
    ;; one policy per cascade; policies are listed by G and cascades by id
    ;; (item 21 slice 6d), so they are paired by id, not by position
    (is (= (sort (map :id (:cascades envelope)))
           (sort (map :cascade-id (:policies result)))))
    (doseq [:let [by-id (into {} (map (juxt :id identity)) (:cascades envelope))]
            policy (:policies result)
            :let [cascade' (by-id (:cascade-id policy))]]
      (is (= (:id cascade') (:cascade-id policy)))
      (is (= (:wants cascade') (:wants policy)))
      (is (= (:nodes cascade') (:nodes policy)))
      (is (= (acceptance/score cascade' history) (:score policy)))
      ;; PC-R2' (b1): the row carries the precedence its producer builds, so
      ;; the runner can refuse an action whose precedence was changed after scoring
      (is (= (:precedence (scoring/candidate
                           (assoc cascade' :target (:target envelope))
                           (get (scoring/pattern-counts [cascade'] history) (:id cascade'))))
             (:precedence policy)))
      (is (map? (get-in policy [:precedence :co-apply]))))))

(def ^:private id-12 (row-id/cascade-id "M-x" ["M-x#r1" "M-x#r2"]))
(def ^:private id-3 (row-id/cascade-id "M-x" ["M-x#r3"]))

(deftest a-lower-G-comes-first-and-the-order-swaps-with-the-history
  (let [history-1 {"a/one" {:stood 100 :refuted 0}
                   "a/shared" {:stood 100 :refuted 0}
                   "b/alone" {:stood 0 :refuted 100}}
        history-2 {"a/one" {:stood 0 :refuted 100}
                   "a/shared" {:stood 0 :refuted 100}
                   "b/alone" {:stood 100 :refuted 0}}
        ids (fn [history]
              (mapv :cascade-id
                    (:policies (sut/policies {:record record :candidates candidates
                                              :test-history history}))))]
    (is (apply < (map (fn [history]
                        (get-in (first (filter #(= id-12 (:cascade-id %))
                                               (:policies (sut/policies
                                                           {:record record
                                                            :candidates candidates
                                                            :test-history history}))))
                                          [:score :G]))
                      [history-1 history-2]))
        "the joined cascade's G is strictly lower under history-1")
    (is (= [id-12 id-3] (ids history-1)))
    (is (= [id-3 id-12] (ids history-2)))))

(deftest a-policy-wants-the-row-ids-its-cascade-wants
  (let [policy (first (filter #(= id-12 (:cascade-id %))
                              (:policies (sut/policies {:record record :candidates candidates}))))]
    (is (= (mapv #(get-in record [:wants % :row-id]) [0 1]) (:wants policy)))
    (is (= (:wants (first (filter #(= id-12 (:id %)) (:cascades (cascade/cascades record candidates)))))
           (:wants policy)))))

(deftest unserved-is-carried-through
  (let [envelope (cascade/cascades record candidates)
        result (sut/policies {:record record :candidates candidates})]
    (is (= (:unserved envelope) (:unserved result)))
    (is (= (:target envelope) (:target result)))
    (is (= (:mission-sha256 envelope) (:mission-sha256 result)))
    (is (= (:library-commit envelope) (:library-commit result)))
    (is (= :wm/want-reading-policies-v1 (:schema result)))))

(deftest a-recruitment-that-serves-no-want-refuses
  (let [empty-record (assoc record
                            :wants [{:row 1 :row-id "M-x#r1" :recruited [] :thin true :drafted nil}])
        result (sut/policies {:record empty-record :candidates candidates})]
    (is (= :no-want-served (:refusal result)))
    (is (not (contains? result :policies)))
    (is (contains? result :unserved))
    (is (= "M-x" (:target result)))))

(deftest an-over-limit-cascade-is-last-with-its-refusal
  ;; want-cascade-acceptance/max-rows is 20; one cascade over 21 rows shares one
  ;; regularity, and a solo row forms a second, small, still-scored cascade.
  (let [limit-record
        {:schema :wm/want-recruitment-v1 :target "M-limit"
         :mission-sha256 "m" :library-commit "l"
         :wants (vec (concat
                      (for [r (range 1 22)]
                        {:row r :row-id (str "M-limit#r" r)
                         :recruited [(entry "shared" "explains-why-open" "strong")]})
                      [{:row 22 :row-id "M-limit#r22" :recruited [(entry "solo" "explains-why-open" "strong")]}]))}
        result (sut/policies {:record limit-record :candidates {}})
        policies (:policies result)
        last-policy (peek (vec policies))
        scored (pop (vec policies))]
    (is (= :too-many-rows (get-in last-policy [:score :refusal])))
    (is (= (row-id/cascade-id "M-limit" (map #(str "M-limit#r" %) (range 1 22)))
           (:cascade-id last-policy))
        "the 21-row shared cascade is the refused one")
    (is (= [(row-id/cascade-id "M-limit" ["M-limit#r22"])] (mapv :cascade-id scored))
        "the solo row is still scored")
    (is (every? #(not (contains? (:score %) :refusal)) scored))
    (is (number? (get-in (first scored) [:score :G])))))

(deftest a-manifest-keyed-by-line-is-refused-by-name
  ;; item 21 slice 3: a manifest written before candidates were keyed by
  ;; row-id would find no pool by row-id and read every node as
  ;; :pool-not-recorded; it is refused instead, naming the lines
  (let [by-line {1 [{:pattern "a/one" :pool "library"}]
                 3 [{:pattern "b/alone"}]}
        result (sut/policies {:record record :candidates by-line})]
    (is (= :candidates-keyed-by-line (:refusal result)))
    (is (= [1 3] (:lines result)))
    (is (not (contains? result :policies)))
    (is (= "M-x" (:target result)))))

(deftest a-want-with-no-row-id-is-refused-before-any-cascade
  ;; item 21 slice 6a: a cascade names its rows by row-id and never falls
  ;; back to the line, so a record want without one is refused by its line
  (let [thin-record (update record :wants
                            (fn [wants] (update (vec wants) 2 dissoc :row-id)))
        result (sut/policies {:record thin-record :candidates candidates})]
    (is (= :row-id-absent (:refusal result)))
    (is (= [3] (:rows result)))
    (is (not (contains? result :policies)) "no cascade was scored")
    (is (not (contains? result :unserved)) "cascades was not reached")
    (is (= "M-x" (:target result)))))
