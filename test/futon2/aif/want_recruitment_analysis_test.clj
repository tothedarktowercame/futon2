(ns futon2.aif.want-recruitment-analysis-test
  "PC-C1b: a recruitment record as a target-reading analysis."
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.analysis-cascade :as analysis-cascade]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.row-id :as row-id]
            [futon2.aif.want-recruitment-analysis :as sut]))

(def ^:private mission-text
  "# M-two-rows

Some prose before the first row.

- [ ] first open row
- [x] a ticked row, not recruited
- [ ] second open row
")

(def ^:private hex64 "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef")

(defn- mission-sha []
  (identity/sha256 (.getBytes ^String mission-text "UTF-8")))

(def ^:private record
  {:schema :wm/want-recruitment-v1 :target "M-two-rows"
   :mission-sha256 (mission-sha) :library-commit "l"
   :wants [{:row 5 :row-id (row-id/row-id "M-two-rows" "- [ ] first open row")
            :recruited [{:pattern "a/one" :relation "explains-why-open"
                                :judgement "strong" :because "one because"
                                :why "w" :test "t"}
                               {:pattern "a/two" :relation "bears-against-the-plan"
                                :judgement "moderate" :because "two because"
                                :why "w" :test "t"}]}
           {:row 6 :recruited [] :thin true :drafted nil}
           {:row 7 :row-id (row-id/row-id "M-two-rows" "- [ ] second open row")
            :recruited [{:pattern "b/alone" :relation "says-why-should-close"
                                :judgement "strong" :because "alone because"
                                :why "w" :test "t"}]}]})

(defn- sha-fn [& missing]
  (fn [pattern] (when-not (some #{pattern} missing) hex64)))

(defn- codepoint-slice
  [^String s start end]
  (let [a (.offsetByCodePoints s 0 start)
        b (.offsetByCodePoints s 0 end)]
    (.substring s a b)))

(deftest one-node-per-row-and-pattern-with-occurrence-ids-and-true-spans
  (let [result (sut/analysis {:record record :mission-text mission-text
                              :pattern-sha256 (sha-fn)})
        constructed (analysis-cascade/analysis->cascades result)
        [c1 c2] (:cascades constructed)
        nodes (concat (:nodes c1) (:nodes c2))]
    (is (= :constructed (:status constructed)))
    (is (= #{["a/one" 0] ["a/two" 0] ["b/alone" 1]}
           (set (map (juxt :pattern :fragment-index) nodes)))
        "one node per (row, pattern) with occurrence ids [pattern fragment-index]")
    (is (= 2 (count (:cascades constructed)))
        "refs on one fragment fork readings in :alternatives mode")
    (doseq [node nodes
            :let [span [(get-in node [:fragment :start])
                        (get-in node [:fragment :end])]
                  row-text (if (zero? (:fragment-index node))
                             "- [ ] first open row"
                             "- [ ] second open row")]]
      (is (= row-text (apply codepoint-slice mission-text span))
          (str "span slices back to the row line exactly: " (:pattern node))))
    (is (= "one because" (get-in (first (:nodes c1)) [:pattern-rationale])))
    (is (= [] (get-in (first (:nodes c1)) [:roles]))
        "relations stay empty (vocabulary mismatch)")))

(deftest non-ascii-before-the-row-keeps-the-span-on-codepoints
  (let [text "# M-non-ascii\n\né – ü — ünïcode 🙂 prose line\n\n- [ ] the open row\n"
        rec {:schema :wm/want-recruitment-v1 :target "M-non-ascii"
             :mission-sha256 (identity/sha256 (.getBytes ^String text "UTF-8"))
             :library-commit "l"
             :wants [{:row 5 :row-id (row-id/row-id "M-non-ascii" "- [ ] the open row")
                      :recruited [{:pattern "a/one" :relation "explains-why-open"
                                          :judgement "strong" :because "b"
                                          :why "w" :test "t"}]}]}
        result (sut/analysis {:record rec :mission-text text
                              :pattern-sha256 (sha-fn)})
        node (-> (analysis-cascade/analysis->cascades result)
                 :cascades first :nodes first)]
    (is (= "- [ ] the open row"
           (codepoint-slice text
                            (get-in node [:fragment :start])
                            (get-in node [:fragment :end]))))))

(deftest the-three-refusals
  (let [call (fn [rec text f]
               (sut/analysis {:record rec :mission-text text :pattern-sha256 f}))]
    (is (= {:refusal :mission-text-changed}
           (call (update record :mission-sha256 (fn [_] "deadbeef"))
                 mission-text (sha-fn)))
        "changed mission text")
    (is (= {:refusal :row-not-in-text :row 42}
           (call (update record :wants
                         (fn [wants] (assoc-in wants [0 :row] 42)))
                 mission-text (sha-fn)))
        "a row whose line is not a checkbox row of the text")
    (is (= {:refusal :pattern-not-in-library :pattern "a/missing"}
           (call (update-in record [:wants 0 :recruited 0 :pattern]
                            (fn [_] "a/missing"))
                 mission-text (sha-fn "a/missing")))
        "a pattern the library sha fn does not know")))

(deftest a-row-with-nothing-recruited-yields-no-fragment
  (let [result (sut/analysis {:record record :mission-text mission-text
                              :pattern-sha256 (sha-fn)})]
    (is (= 2 (count (mapcat :fragments (:sentences result))))
        "row 6 (empty :recruited) contributes nothing")
    (is (= [(row-id/row-id "M-two-rows" "- [ ] first open row")
            (row-id/row-id "M-two-rows" "- [ ] second open row")]
           (mapv :id (:sentences result))))))

;; Item 21 slice 5: a sentence is named by its row's row-id, not its line.

(deftest a-rows-sentence-id-is-its-row-id-wherever-the-row-sits
  (let [row "- [ ] the open row"
        at (fn [prefix line]
             (let [text (str "# M-moving\n" prefix "\n- [ ] the open row\n")
                   rec {:schema :wm/want-recruitment-v1 :target "M-moving"
                        :mission-sha256 (identity/sha256 (.getBytes ^String text "UTF-8"))
                        :library-commit "l"
                        :wants [{:row line :row-id (row-id/row-id "M-moving" row)
                                 :recruited [{:pattern "a/one" :because "b"}]}]}]
               (sut/analysis {:record rec :mission-text text :pattern-sha256 (sha-fn)})))
        at-7 (at "\n\n\n\n" 7)
        at-8 (at "\n\n\n\n\n" 8)]
    (is (= [(row-id/row-id "M-moving" row)] (mapv :id (:sentences at-7))))
    (is (= (mapv :id (:sentences at-7)) (mapv :id (:sentences at-8)))
        "a line inserted above the row does not change its sentence id")
    (is (not= (get-in at-7 [:sentences 0 :fragments 0 :start])
              (get-in at-8 [:sentences 0 :fragments 0 :start]))
        "the row did move")))

(deftest a-served-want-with-no-row-id-is-refused-not-named-by-line
  (is (= {:refusal :row-id-absent :row 7}
         (sut/analysis {:record (update record :wants
                                        (fn [wants] (update wants 2 dissoc :row-id)))
                        :mission-text mission-text :pattern-sha256 (sha-fn)}))))
