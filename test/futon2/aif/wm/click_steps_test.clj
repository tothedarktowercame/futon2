(ns futon2.aif.wm.click-steps-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.click-steps :as steps]
            [futon2.aif.wm.mission-expanded-record-test :as expanded]
            [futon2.aif.wm.mission-menu-test :as m]
            [futon2.aif.wm.mission-record-test :as f]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.mission-run-record-test :as fixture]
            [futon2.aif.wm.whole-click-test :as whole]))

(def parts [:belief :observation :update :preference :policies :g :choice])

(defn- values [reading]
  (into {} (map (juxt :part :values)) reading))

(deftest step-order-and-page
  (let [reading (steps/steps (run/run fixture/one))
        page (steps/page reading)
        titles (mapv :title reading)]
    (is (= (mapv #(vector 1 %) parts) (mapv (juxt :layer :part) reading)))
    (is (= [1 2 3 4 5 6 7] (mapv :n reading)))
    (is (every? #(and (seq (:lean %)) (seq (:text %))) reading))
    (is (= titles (filterv (set titles) (map #(str/replace % #"^Layer 1 · \d+\. " "")
                                             (str/split-lines page)))))
    (doseq [title titles]
      (is (= (str/index-of page title) (str/last-index-of page title))))))

(deftest unnamed-pages
  ;; WholeClickUnnamed.Example.resultMixed and resultLone.
  (doseq [[raw priority?] [[whole/raw true] [whole/only-b false]]]
    (let [reading (steps/steps (run/run raw))
          page (steps/page reading)]
      (is (= parts (mapv :part reading)))
      (is (every? #(seq (:text %)) reading))
      (is (str/includes? page "no benefit named yet, starting belief"))
      (is (= priority? (str/includes? page "Missions naming a benefit go first")))
      (is (= priority? (str/includes? page "The others get no mass"))))))

(deftest exact-record-paths
  ;; Compare whole projections, including both endpoints of every interval.
  (doseq [raw [fixture/one fixture/two]]
    (let [result (run/run raw)
          record (:record result)
          alternatives (:alternatives record)
          v (values (steps/steps result))
          setting #(get-in result [:outside-lean-record :provisional % :value])]
      (is (= {:readings (mapv #(select-keys % [:link :reading])
                              (filter #(#{:prior :stored :set} (first (:reading %))) alternatives))}
             (:belief v)))
      (is (= (select-keys result [:contributors :slice :unread-count :ignored]) (:observation v)))
      (is (= {:readings (mapv #(select-keys % [:pair :link :reading]) alternatives)
              :calibration (setting :calibration)}
             (:update v)))
      (is (= {:preference (setting :preference) :temperature (setting :temperature)
              :stop-g (:stop-g record)}
             (:preference v)))
      (is (= {:rows (:rows record) :pairs (mapv :pair alternatives)
              :missions (mapv #(get-in record [:account % :row :id]) [0 2])
              :account (mapv (juxt (comp :id :row) :status) (:account record))}
             (:policies v)))
      (is (= (mapv #(select-keys % [:pair :risk :novelty :g]) alternatives)
             (get-in v [:g :scores])))
      (is (= (cond-> (select-keys record [:comparison :outcome])
               (some? (setting :draw)) (assoc :draw (setting :draw)))
             (:choice v))))))

(deftest lean-examples
  ;; SelectionRunRecord.Example.firstRun, secondRun, contributed, chosenA,
  ;; chosenC. SelectionMissionReading.Example.priorQ and pendingQ.
  (let [one (values (steps/steps (run/run fixture/one)))
        two (values (steps/steps (run/run fixture/two)))]
    (is (= [["a" []] ["c" []]] (get-in one [:observation :contributors])))
    (is (= [["a" []] ["c" ["c"]]] (get-in two [:observation :contributors])))
    (is (= ["slice" 1] (get-in two [:observation :slice])))
    (is (= 7 (get-in two [:observation :unread-count])))
    (is (= [[:prior 3/5] [:set 3/5]] (mapv :reading (get-in one [:update :readings]))))
    (is (= [[:prior 3/5] [[:updated 1] 5/7]] (mapv :reading (get-in two [:update :readings]))))
    (is (= [11/23 7/23 1/23 1/23 3/23] (get-in one [:preference :preference])))
    (is (= 1 (get-in one [:preference :temperature])))
    (is (= 3/4 (get-in two [:update :calibration])))
    (is (= [{:link [:single "x"] :reading [:prior 3/5]}]
           (get-in two [:belief :readings])))
    (is (= {:rows [expanded/ready-row] :pairs [[0 1] [0 2]] :missions ["a" "c"]}
           (dissoc (:policies one) :account)))
    (is (= {:outcome :chosen :receipt [92 92] :alternative [1 [0]] :indices #{0}
            :tied #{[1 [0]] [2 [0]]} :used 0} (get-in one [:choice :outcome])))
    (is (= {:outcome :chosen :receipt [92 92] :alternative [2 [0]] :indices #{1}
            :tied #{[2 [0]]} :used nil} (get-in two [:choice :outcome])))
    ;; The Lean expressions are real logarithms and exponentials. Use the
    ;; layer 1 fixture's enclosures, keeping the rational endpoints intact.
    (f/encloses (get-in one [:preference :stop-g]) 203688192726104/100000000000000)
    (doseq [score (get-in one [:g :scores])]
      (f/encloses (:risk score) 10237453852408709/10000000000000000)
      (is (= 1/4 (:novelty score)))
      (f/encloses (:g score) 7737453852408709/10000000000000000))
    (f/encloses (get-in two [:g :scores 1 :g]) 5744422896307707/10000000000000000)
    (f/encloses (get-in two [:choice :comparison :masses 1]) 5496614959424719/10000000000000000)))

(deftest member-masses-and-draw
  (let [tied (steps/steps (run/run fixture/one))
        unused (steps/steps (run/run (assoc fixture/two :draw 1/2)))
        absent (peek (steps/steps (run/run fixture/two)))]
    (is (= {:masses [{:lo 1/2 :hi 1/2} {:lo 1/2 :hi 1/2}]
            :eligible #{0 1} :tied #{[1 [0]] [2 [0]]} :used 0}
           (get-in (peek tied) [:values :comparison])))
    (is (= 2 (count (re-seq #"mass 0\.5000" (:text (peek tied))))))
    (is (str/includes? (:text (peek tied)) "Tied alternatives"))
    (is (str/includes? (:text (peek tied)) "The draw 0.0000 was used."))
    (is (str/includes? (:text (peek unused)) "The draw 0.5000 was not used."))
    (is (= 1/2 (get-in (peek unused) [:values :draw])))
    (is (nil? (get-in (peek unused) [:values :comparison :used])))
    (is (not (contains? (:values absent) :draw)))
    (is (some #{:draw} (:absent absent)))
    (is (str/includes? (:text absent) "No draw was supplied."))))

(deftest one-field-one-step
  (let [record (run/run fixture/two)
        original (steps/steps record)]
    (doseq [[path value part] [[[:unread-count] 89 :observation]
                               [[:outside-lean-record :provisional :temperature :value] 7/3 :preference]
                               [[:record :alternatives 0 :risk] {:lo 9 :hi 9} :g]
                               [[:record :comparison :masses 0] {:lo 1/7 :hi 1/7} :choice]]]
      (testing (str path)
        (let [edited (steps/steps (assoc-in record path value))]
          (is (= [part] (mapv :part (remove (set original) edited)))))))))

(deftest long-lists-keep-exact-values
  (let [result (run/run fixture/one)
        alternative (get-in result [:record :alternatives 0])
        scores (mapv (fn [n] (assoc alternative :pair [0 n] :g {:lo n :hi n}))
                     [6 2 4 3 1 5])
        edited (-> result
                   (assoc-in [:record :alternatives] scores)
                   (assoc-in [:record :comparison :masses] (mapv #(hash-map :lo % :hi %) [6/10 2/10 4/10 3/10 1/10 5/10])))
        reading (steps/steps edited)
        score-step (nth reading 5)]
    (is (= 6 (count (get-in score-step [:values :scores]))))
    (is (= [6 2 4 3 1 5] (mapv #(get-in % [:g :lo]) (get-in score-step [:values :scores]))))
    (is (str/includes? (:text score-step) "6 alternatives"))
    (is (= ["1.0000" "2.0000" "3.0000" "4.0000" "5.0000"]
           (mapv second (re-seq #"G (\d+\.\d+)" (:text score-step)))))
    ;; Each alternative is printed beside its own mass, not its place in the list.
    (is (= ["0.1000" "0.2000" "0.3000" "0.4000" "0.5000"]
           (mapv second (re-seq #"mass (\d+\.\d+)" (:text (peek reading))))))))

(deftest a-reader-can-follow-a-mission-through-the-page
  (let [tied (steps/steps (run/run fixture/one))
        text (into {} (map (juxt :part :text)) (steps/steps (run/run fixture/two)))]
    (is (str/includes? (:update text) "a — x 0.6000 (starting belief retained)"))
    (is (str/includes? (:update text) "c — y 0.7143 (after 1 report)"))
    (is (str/includes? (:observation text) "2 missions checked"))
    (is (str/includes? (:observation text) "c — c"))
    (is (str/includes? (:policies text) "2 can be considered."))
    (is (str/includes? (:policies text) "whose benefit is already reached"))
    (is (str/includes? (:choice text) "Chosen mission c, by these patterns — only what can start now."))
    (is (str/includes? (:text (peek tied))
                       "Tied alternatives — a (only what can start now), c (only what can start now)."))))

(deftest endings
  (let [one fixture/one
        empty-field (assoc one :stated (constantly true))
        empty-menu (assoc one :roster [m/empty-d (assoc m/c :facts [:not-ready 0 0])
                                       m/e (assoc m/a :facts [:not-ready 0 0]) m/empty-b])
        stopped (assoc fixture/two :store {"a" {[:capability false :none] 1}
                                            "c" {[:capability false :none] 1}})
        coincident (assoc expanded/three-input :records [] :slice ["slice" 0]
                          :preference [1/5 1/10 2/5 1/10 1/5]
                          :store {"x" {[:pending false :none] 1}
                                  "y" {[:pending false :none] 1}
                                  "z" {[:capability false :none] 1}})
        no-scores [:belief :observation :preference :policies :choice]]
    (doseq [[raw ending expected message]
            [[{:refusal [:invalid-json 2]} :reader [:observation] "outside the Lean record"]
             [(assoc-in one [:pub :candidates] ["a" "a"]) :publication [:observation] "duplicate"]
             [(assoc one :records fixture/conflict) :decoder [:observation] "conflicting reports"]
             [(assoc one :preference [1 0 0 0 0]) :stop [:preference] "finite score"]
             [(assoc one :budget 91) :over-budget (pop no-scores) "92"]
             [empty-field :abstain-empty-field no-scores "empty field"]
             [empty-menu :empty-menu no-scores "without an alternative"]
             [(assoc one :promised #{"a"}) :missing (pop parts) "belief was missing"]
             [(assoc one :preference [0 0 0 0 1]) :refused (pop parts) "score could not be calculated"]
             [(assoc one :draw nil) :draw parts "valid draw"]
             [stopped :stop-epoch parts "No alternative beat stopping"]
             [(assoc fixture/two :class-limit 1) :class-limit (pop parts) "outside the Lean record"]
             [coincident :uncertified-class-action (pop parts) "outside the Lean record"]
             [(dissoc one :temperature) :missing-argument [:policies] "Missing input"]]]
      (testing (name ending)
        (let [result (run/run raw)
              outcome (get-in result [:record :outcome])
              reading (steps/steps result)]
          (is (= ending (or (first (:refusal outcome)) (:outcome outcome) (:stage result))))
          (is (= expected (mapv :part reading)))
          (is (str/includes? (:text (peek reading)) message)))))))

(deftest build-refusals-end-where-they-occur
  ;; Exercise the other two build-only endings with recorded stage shapes.
  (let [base (run/run (assoc fixture/two :class-limit 1))]
    (doseq [[reason trial expected] [[[:trial :invalid-certificate] nil :g]
                                     [[:unseparated :g [0 1]] {:step []} :choice]]]
      (let [reading (steps/steps (-> base
                                     (assoc :stage (first reason) :refusal reason)
                                     (assoc-in [:result :trial] trial)))]
        (is (= expected (:part (peek reading))))
        (is (= reason (get-in (peek reading) [:values :refusal])))
        (is (str/includes? (:text (peek reading)) "outside the Lean record"))))))
