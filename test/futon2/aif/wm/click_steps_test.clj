(ns futon2.aif.wm.click-steps-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.click-steps :as steps]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.mission-expanded-record-test :as expanded]
            [futon2.aif.wm.mission-menu-test :as m]
            [futon2.aif.wm.mission-record-test :as f]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.mission-run-record-test :as fixture]
            [futon2.aif.wm.selection-feasibility-test :as history]
            [futon2.aif.wm.whole-click :as click]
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

(deftest awaiting-an-analysis-of-expected-benefit
  ;; SelectionBenefitRequired.revise and SelectionBenefitUnrealised.tag.
  (let [one (steps/page (steps/steps (run/run whole/raw)))
        two (steps/page (steps/steps (run/run (assoc fixture/one :roster m/rs))))]
    (is (str/includes? one "1 awaiting an analysis of its expected benefit"))
    (is (str/includes? two "2 awaiting an analysis of their expected benefit"))))

(deftest unnamed-pages
  ;; WholeClickUnnamed.Example.resultMixed and resultLone.
  (doseq [[raw priority?] [[whole/raw true] [whole/only-b false]]]
    (let [reading (steps/steps (run/run raw :wide))
          page (steps/page reading)]
      (is (= parts (mapv :part reading)))
      (is (every? #(seq (:text %)) reading))
      (is (str/includes? (:text (first reading)) "b — no benefit named yet"))
      (is (str/includes? (:text (nth reading 2)) "b — 0.6000 unchanged"))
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
      (let [beliefs (get-in result [:outside-lean-record :beliefs])]
        (is (= {:beliefs beliefs :feasibility (get-in result [:outside-lean-record :feasibility])}
               (:belief v)))
        (is (= (assoc (select-keys result [:contributors :slice :unread-count :ignored])
                      :beliefs beliefs)
               (:observation v)))
        (is (= {:beliefs beliefs :calibration (setting :calibration)} (:update v)))
        (is (every? #(not (contains? % :absent)) (take 3 (steps/steps result)))))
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
    (is (= [[:prior 3/5] [:set 3/5]]
           (mapv (comp (juxt :origin :q) :start) (get-in one [:update :beliefs]))))
    (is (= [:same :same] (mapv :end (get-in one [:update :beliefs]))))
    (is (= [:same [[:updated 1] 5/7]]
           (mapv #(if (= :same (:end %)) :same ((juxt :origin :q) (:end %)))
                 (get-in two [:update :beliefs]))))
    (is (= [11/23 7/23 1/23 1/23 3/23] (get-in one [:preference :preference])))
    (is (= 1 (get-in one [:preference :temperature])))
    (is (= 3/4 (get-in two [:update :calibration])))
    (is (= [[:single "x"] [:single "y"]] (mapv :link (get-in two [:belief :beliefs]))))
    (is (= [3/5 3/5] (mapv (comp :q :start) (get-in two [:belief :beliefs]))))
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
    (is (str/includes? (:update text) "a — 0.6000 unchanged"))
    (is (str/includes? (:update text) "c — 0.6000 to 0.7143 after 1 report"))
    (is (str/includes? (:observation text) "1 of 2 missions had a report"))
    (is (str/includes? (:observation text) "c — 1 report from its own records"))
    (is (not (str/includes? (:observation text) "c — c")))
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
        coincident (assoc expanded/three-input :relation (constantly :focus) :records [] :slice ["slice" 0]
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

(defn- first-three [result]
  (mapv :text (take 3 (steps/steps result))))

(deftest typing-and-record-give-the-same-update
  ;; priorQ, pendingQ and singlePending. The report has a different source.
  (let [raw (assoc-in whole/raw [:roster 2] whole/named-b)
        typed (click/feed {"a" whole/typed} raw)
        event {:mission "a" :about ["x"] :at 1000 :state :started}
        dated (assoc raw :records [event])
        [start typing after] (first-three (run/run typed))
        [_ record updated] (first-three (run/run dated))]
    (is (= 1 (count (re-seq #"0\.6000" start))))
    (is (str/includes? start "All 2 missions"))
    (is (str/includes? start "a — x"))
    (is (str/includes? typing "a — 1 report from an accepted typing."))
    (is (str/includes? typing "0 from their own records and 1 from an accepted typing"))
    (is (str/includes? record "a — 1 report from its own records"))
    (is (str/includes? record "1970-01-01 00:00:01 UTC"))
    (is (str/includes? record "1 from their own records and 0 from an accepted typing"))
    (is (= after updated))
    (is (str/includes? after "a — 0.6000 to 0.7143 after 1 report"))
    (is (str/includes? after "b — 0.6000 unchanged"))))

(deftest a-later-backlog-event-gives-no-report
  (let [started {:mission "a" :about ["x"] :at 1000 :state :started}
        backlog (assoc started :at 2000 :state :backlog)
        raw (assoc fixture/one :pending #{"a"} :records [backlog started])
        [_ reports update] (first-three (run/run raw))]
    (is (str/includes? reports "0 of 2 missions had a report"))
    (is (str/includes? reports "1 had records but no report"))
    (is (str/includes? reports "a — 0 reports from its own records"))
    (is (str/includes? reports "backlog on 1970-01-01 00:00:02 UTC"))
    (is (str/includes? update "a — 0.6000 unchanged"))))

(deftest missing-and-refused-readings
  (let [missing (update (run/run fixture/two) :outside-lean-record dissoc :beliefs)]
    (doseq [step (take 3 (steps/steps missing))]
      (is (= [:beliefs] (:absent step)))
      (is (empty? (:values step)))
      (is (not (re-find #"\d" (:text step))))))
  (let [result (run/run (assoc fixture/one :promised #{"a"}))
        [start _ after] (first-three result)]
    (is (str/includes? start "a — x — reading refused"))
    (is (str/includes? after "a — reading refused"))
    (doseq [text [start after]]
      (is (not (re-find #"a — [^\n]*\d[^\n]*reading refused" text))))))

(deftest chosen-first-and-each-mission-keeps-its-numbers
  (let [result (run/run (fixture/many-classes 7))
        row (get-in result [:record :alternatives 0])
        scores (mapv #(assoc row :pair [0 %] :g {:lo % :hi %}) [1 2 2 3 4 5 6 7])
        edited (-> result
                   (assoc-in [:record :outcome] {:outcome :chosen :alternative [7 [0]]})
                   (assoc-in [:record :alternatives] scores))
        [start reports after] (first-three edited)
        lines (fn [text] (filterv #(re-find #"^\d —" %) (str/split-lines text)))]
    (doseq [text [start reports after]]
      (is (= ["7" "1" "2" "3" "4"] (mapv #(subs % 0 1) (lines text)))))
    (is (= ["7 — 7 — 0.0700 — chance 1.0000 (the results behind it are not recorded)"
            "1 — 1 — 0.0100 — chance 1.0000 (the results behind it are not recorded)"
            "2 — 2 — 0.0200 — chance 1.0000 (the results behind it are not recorded)"
            "3 — 3 — 0.0300 — chance 1.0000 (the results behind it are not recorded)"
            "4 — 4 — 0.0400 — chance 1.0000 (the results behind it are not recorded)"] (lines start)))
    (is (= ["7 — 0.0700 unchanged" "1 — 0.0100 unchanged" "2 — 0.0200 unchanged"
            "3 — 0.0300 unchanged" "4 — 0.0400 unchanged"] (lines after)))
    (is (= 7 (count (get-in (first (steps/steps edited)) [:values :beliefs]))))
    (testing "an entry missing from the beliefs shifts no other mission's numbers"
      (let [short-list (update-in edited [:outside-lean-record :beliefs] #(vec (rest %)))]
        (is (= ["7 — 0.0700 unchanged" "2 — 0.0200 unchanged"
                "3 — 0.0300 unchanged" "4 — 0.0400 unchanged"]
               (lines (last (first-three short-list)))))))))

(defn- decision [raw saved]
  (click/decide (assoc whole/input :raw raw :saved saved)))

(defn- starting [decision]
  (first (steps/steps (:run decision))))

(defn- with-results [& entries]
  (apply update whole/typed :trail conj entries))

(deftest saved-results-and-chances-stay-with-their-mission
  ;; SelectionFeasibility.initial, mismatch, twice, and the passing case.
  ;; These are saved entries, not probabilities supplied to the page.
  (doseq [[entries chance description]
          [[[] 2/3 "no result yet"]
           [[history/failed] 2/11 "1 result counts — work that did not match"]
           [[history/report] 2/11 "1 result counts — a worker’s “not done”"]
           [[history/no-result] 2/11 "1 result counts — a click that came back without attempting any work"]
           [[history/passed] 18/19 "1 result counts — work that passed"]
           [[history/failed history/report] 2/83 "2 results count — work that did not match; a worker’s “not done”"]
           [[history/failed history/failed history/after-result] 2/11 "1 result counts — work that did not match"]]]
    (let [d (decision history/pair (if (seq entries) {"a" (apply with-results entries)} {}))
          step (starting d)
          readings (get-in step [:values :feasibility])]
      (is (= (get-in d [:run :outside-lean-record :feasibility]) readings))
      (is (= [["a" chance] ["f" 2/3]] (mapv (juxt :id :chance) readings)))
      (is (str/includes? (:text step) (str "a — x — chance " (steps/decimal chance)
                                           " (" description ")")))
      (is (str/includes? (:text step) "f — x — chance 0.6667 (no result yet)"))
      (is (str/includes? (:text step) "Without any result that counts it is 0.6667."))
      (is (not (str/includes? (:text step) "Other missions with a failed result"))))))

(defn- checked-page [saved chance]
  (let [raw (click/feed {"a" saved} history/pair)
        result (run/run raw)]
    (is (= :finished (:stage result)))
    (is (:valid? (run/check raw result)))
    (is (= chance (get-in result [:outside-lean-record :feasibility 0 :chance])))
    (steps/page (steps/steps result))))

(deftest page-names-a-length-ending
  ;; SelectionFeasibility.lengthReading.
  (let [page (checked-page (with-results [:length-reached 4 false false [] false]) 2/11)]
    (is (str/includes? page "1 result counts — a click that reached its length without getting the mission further"))))

(deftest page-names-a-negative-skim
  ;; SelectionFeasibility.skimReadings and LifecycleClick.SkimNote.observed.
  (let [page (checked-page (with-results [:skim {:refusal nil :reply {:answer :no}}]) 2/11)]
    (is (str/includes? page "1 result counts — a skim that found the mission cannot be worked now"))))

(deftest page-names-a-positive-skim
  ;; SelectionFeasibility.skimReadings and LifecycleClick.SkimNote.observed.
  (let [page (checked-page (with-results [:skim {:refusal nil :reply {:answer :yes}}]) 18/19)]
    (is (str/includes? page "1 result counts — a skim that found the mission can be worked"))))

(deftest page-distinguishes-set-aside-history-from-no-history
  ;; SelectionFeasibility.answeredReadings.
  (let [returned (lifecycle/append-return (with-results history/failed) whole/reason true)
        index (dec (count (:trail returned)))
        answered (lifecycle/answer returned index "Ready" "receipt" true)
        page (checked-page answered 2/3)]
    (is (= :operator-answer (first (peek (:trail answered)))))
    (is (str/includes? page "a — x — chance 0.6667 (no result yet)"))
    (is (str/includes? page "Without any result that counts it is 0.6667."))
    (is (not (str/includes? page "Without any history")))
    (is (not (str/includes? page "work that did not match")))
    (is (not (str/includes? page "Other missions with a failed result")))))

(deftest history-is-in-saved-order-and-shortened-only-in-prose
  (let [saved (with-results history/report history/failed history/no-result
                            (assoc-in history/passed [2 :artifact-revision] "another"))
        step (starting (decision history/pair {"a" saved "f" (with-results history/passed)}))
        text (:text step)]
    (is (= 4 (count (get-in step [:values :feasibility 0 :readings]))))
    (is (str/includes? text (str "4 results count — a worker’s “not done”; work that did not match; "
                                  "a click that came back without attempting any work; 1 more")))
    (is (str/includes? text "Candidates with results that count — 2 of 2."))
    (is (not (str/includes? text "Without any result that counts")))))

(deftest no-chance-is-inferred-from-the-prior-or-the-score
  (let [d (decision history/pair {})
        path [:run :outside-lean-record :feasibility]
        old (starting (update-in d (pop path) dissoc :feasibility))
        missing (starting (update-in d (conj path 0) dissoc :chance))
        no-results (starting (assoc-in d (conj path 0 :readings) nil))]
    (is (= [:feasibility] (:absent old) (:absent missing)))
    (is (str/includes? (:text old) "The chances of useful work are missing from this record."))
    (is (not (str/includes? (:text old) "0.6667")))
    (is (str/includes? (:text missing) "a — x — chance missing (no result yet)"))
    (is (str/includes? (:text no-results) "a — x — chance 0.6667 (the results behind it are not recorded)"))
    (is (str/includes? (:text no-results) "The record does not say how many candidates have results."))))

(deftest the-fourth-ending-is-getting-nowhere
  (let [steps (steps/steps (:run (decision history/pair {})))
        text (into {} (map (juxt :part :text)) steps)]
    (is (str/includes? (:preference text)
                       "in focus 0.4933, related 0.3139, useful elsewhere 0.0448, got nowhere 0.0135, not yet evaluated 0.1345"))
    (is (str/includes? (:preference text) "Stopping scores"))
    (is (str/includes? (:g text) "puts the rest on getting nowhere.")))
  ;; Without a store the weights are terminalPreference's, whose fourth is stopTheLine.
  (let [text (:text (first (filter #(= :preference (:part %))
                                   (steps/steps (run/run (fixture/many-classes 7))))))]
    (is (str/includes? text ", stop "))
    (is (not (str/includes? text "got nowhere")))))

(deftest the-failed-winner-is-still-named
  ;; SelectionFeasibilityClicks.afterFailure, with more peers than the page shows.
  (let [ids (mapv str "abcdefghijkl")
        raw (assoc history/pair
                   :pub (assoc (:pub history/pair) :candidates ids
                               :sources (mapv #(vector % whole/pin) ids))
                   :roster (mapv #(assoc whole/a :id % :rank (int (first %))) ids)
                   :budget 1000000)
        first-id (get-in (decision raw {}) [:row :id])
        failed (take 7 (cons first-id (remove #{first-id} ids)))
        saved (into {} (for [id failed]
                         [id (-> (with-results history/failed)
                                 (assoc-in [:mission :entry :id] id))]))
        d (decision raw saved)
        text (:text (starting d))]
    (is (= "a" first-id))
    (is (= "h" (get-in d [:row :id])))
    (is (str/includes? text "h — x — chance 0.6667 (no result yet)"))
    (is (not (str/includes? text "a — x — chance")))
    (is (str/includes? text (str "Other missions with a failed result and their chances — "
                                 "a (0.1818), b (0.1818), c (0.1818), d (0.1818), e (0.1818), 2 more.")))))

(deftest pattern-names-are-the-selection-tags-read-backwards
  (is (= (into {} (map (fn [[tag code]] [code tag])) choice/tags)
         @#'steps/pattern-names)))
