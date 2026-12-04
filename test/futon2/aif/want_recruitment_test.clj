(ns futon2.aif.want-recruitment-test
  (:require [cheshire.core :as json]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.row-id]
            [futon2.aif.want-recruitment :as recruitment]))

(def ^:private fixture-dir "test/resources/want-recruitment")

(defn- read-json [name]
  (json/parse-string (slurp (str fixture-dir "/" name)) true))

(def ^:private sealed
  (read-json "stop-3a-abductive-recruitment-M-typed-memories.json"))

(def ^:private candidates-fixture
  (read-json "stop-3a-candidates.json"))

(def ^:private candidates
  (into {}
        (map (juxt :pattern :because))
        (mapcat val (:candidates candidates-fixture))))

(def ^:private open-rows #{86 88 89})

(def ^:private complete-draft
  {:id "memory/facet-split-without-rewrite"
   :text (str "@flexiarg memory/facet-split-without-rewrite\n"
              "! conclusion:\n  Split a facet through graph edges.\n"
              "+ IF:\n  One facet carries distinct uses.\n"
              "+ HOWEVER:\n  Rewriting memories destroys their identity.\n"
              "+ THEN:\n  Add facet nodes and attachment edges.\n"
              "+ BECAUSE:\n  Classification can change without changing evidence.\n")})

(defn- sealed-reply []
  {:wants (:wants sealed)})

(defn- checked [reply]
  (recruitment/check {:open-rows open-rows :candidates candidates} reply))

(defn- recorded [reply]
  (recruitment/record
   {:target "M-typed-memories"
    :reader "zai-test"
    :library-commit (:library-commit candidates-fixture)
    :mission-sha256 "13398bac747d23631c659e1e55695802032b08c40da6ee1c82d9897b2536f515"
    :checked (checked reply)}))

(defn- update-first-recruitment [reply f]
  (update-in reply [:wants 0 :recruited 0] f))

(deftest sealed-recruitment-replays-and-agrees
  (let [result (checked (sealed-reply))
        record (recorded (sealed-reply))]
    (is (= 11 (reduce + (map (comp count :kept) (:wants result)))))
    (is (every? (comp empty? :dropped) (:wants result)))
    (is (= [] (:dropped-wants result)))
    (is (= :wm/want-recruitment-v1 (:schema record)))
    (is (:agrees? (recruitment/agrees-with-seal? record sealed)))))

(deftest malformed-recruitments-have-specific-reasons
  (let [base (sealed-reply)
        unknown-pattern (update-first-recruitment
                         base #(assoc % :pattern "patterns/not-a-candidate"))
        changed-because (update-first-recruitment
                         base #(update % :because
                                       (fn [text] (str text " Changed."))))
        bad-relation (update-first-recruitment base #(assoc % :relation "supports"))
        blank-test (update-first-recruitment base #(assoc % :test "  "))
        ticked-row (update base :wants conj
                           {:row 84 :recruited [] :thin false :drafted nil})]
    (testing "unknown candidate"
      (is (= [:pattern-not-candidate]
             (mapv :why (get-in (checked unknown-pattern) [:wants 0 :dropped])))))
    (testing "reworded BECAUSE"
      (is (= [:because-mismatch]
             (mapv :why (get-in (checked changed-because) [:wants 0 :dropped])))))
    (testing "undeclared relation"
      (is (= [:relation-undeclared]
             (mapv :why (get-in (checked bad-relation) [:wants 0 :dropped])))))
    (testing "blank falsifier"
      (is (= [:test-blank]
             (mapv :why (get-in (checked blank-test) [:wants 0 :dropped])))))
    (testing "ticked row is not an open want"
      (is (= [:row-not-open] (mapv :why (:dropped-wants (checked ticked-row))))))))

(deftest omission-of-sealed-strong-pattern-is-named
  (let [omitted "cascades/declared-skeleton"
        reply (update-in (sealed-reply) [:wants 2 :recruited]
                         #(filterv (fn [entry] (not= omitted (:pattern entry))) %))
        agreement (recruitment/agrees-with-seal? (recorded reply) sealed)
        row-89 (first (filter #(= 89 (:row %)) (:by-want agreement)))]
    (is (false? (:agrees? agreement)))
    (is (= #{omitted} (:missing row-89)))
    (is (false? (:agrees? row-89)))))

(defn- row-88-reply [f]
  (update-in (sealed-reply) [:wants 1] f))

(deftest thin-want-draft-and-no-strong-seal-semantics
  (testing "a complete generated draft makes the thin reading explicit"
    (let [reply (row-88-reply #(assoc % :thin true :drafted complete-draft))
          result (checked reply)
          want (second (:wants result))]
      (is (= complete-draft (:drafted want)))
      (is (:agrees? (recruitment/agrees-with-seal? (recorded reply) sealed)))))
  (testing "a generated draft without BECAUSE is refused"
    (let [bad-draft (update complete-draft :text
                            #(subs % 0 (.indexOf ^String % "+ BECAUSE:")))
          reply (row-88-reply #(assoc % :thin true :drafted bad-draft))
          drafted (get-in (checked reply) [:wants 1 :drafted])]
      (is (= :refused (:status drafted)))
      (is (= :draft-incomplete (:reason drafted)))
      (is (= [:because] (:missing drafted)))))
  (testing "a strong recruitment on a seal with no strong entry disagrees"
    (let [reply (row-88-reply
                 #(-> %
                      (assoc :thin false)
                      (assoc-in [:recruited 0 :judgement] "strong")))
          agreement (recruitment/agrees-with-seal? (recorded reply) sealed)
          row-88 (first (filter #(= 88 (:row %)) (:by-want agreement)))]
      (is (false? (:agrees? agreement)))
      (is (false? (:agrees? row-88)))))
  (testing "thin plus a kept strong entry records the contradiction"
    (let [reply (row-88-reply
                 #(-> %
                      (assoc :thin true :drafted complete-draft)
                      (assoc-in [:recruited 0 :judgement] "strong")))
          result (checked reply)]
      (is (true? (get-in result [:wants 1 :thin-contradicted])))
      (is (true? (get-in (recorded reply) [:wants 1 :thin-contradicted]))))))

(deftest a-want-the-record-omits-never-agrees
  (let [full (recorded (sealed-reply))
        without-88 (update full :wants (fn [ws] (vec (remove #(= 88 (:row %)) ws))))
        result (recruitment/agrees-with-seal? without-88 sealed)]
    (is (false? (:agrees? result)))
    (is (false? (:agrees? (first (filter #(= 88 (:row %)) (:by-want result))))))))

(deftest a-want-with-no-recruited-list-is-malformed-not-empty
  (let [reply {:wants [{:row 89 :kept [{:pattern "cascades/declared-skeleton"}] :thin false}]}
        result (checked reply)]
    (is (= [] (:wants result)))
    (is (= [:recruited-absent] (mapv :why (:dropped-wants result))))))

(deftest record-names-rows-when-given-their-text
  ;; D15: without row texts the record is as before (line numbers only);
  ;; with them each want carries the text and a row id that a tick does not change.
  (let [plain (recorded (sealed-reply))
        named (recruitment/record
               {:target "M-typed-memories" :reader "zai-test"
                :library-commit (:library-commit candidates-fixture)
                :mission-sha256 "x" :checked (checked (sealed-reply))
                :row-texts {86 "- [ ] first row" 88 "- [ ] second row"}})
        by-row (into {} (map (juxt :row identity)) (:wants named))]
    (is (every? #(not (contains? % :row-id)) (:wants plain)))
    (is (= "- [ ] first row" (:text (by-row 86))))
    (is (= (futon2.aif.row-id/row-id "M-typed-memories" "- [x] first row") (:row-id (by-row 86))))
    ;; a row with no text given is left unnamed, not given an invented id
    (is (not (contains? (by-row 89) :row-id)))))
