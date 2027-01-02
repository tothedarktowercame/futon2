(ns futon2.aif.wm.mission-record-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.mission-record :as record]
            [futon2.aif.wm.mission-menu-test :as fixture]))

;; SelectionExplanation.Example.first and second. The publication and
;; roster use the empty-set controls for b and d to keep the same candidates.
(def first-input
  {:pub fixture/pub :roster fixture/named-rs :stated (constantly false) :budget 42
   :store (constantly nil) :observations (constantly []) :promised (constantly false)
   :kernel (fn [[avail _ _] pending?] (if (= pending? (= avail :pending)) 3/4 1/4))
   :temperature 1 :draw nil :focus 1 :relation (fn [_ _] :focus)
   :preference [11/23 7/23 1/23 1/23 3/23]})

(def second-input
  (assoc first-input :pub fixture/pub-six :roster fixture/named-roster :stated fixture/stated-x :budget 24))

(def first-account
  [{:row fixture/a :status :candidate :remaining ["x"]}
   {:row fixture/empty-b :status [:benefit-realised []] :remaining []}
   {:row fixture/c :status :candidate :remaining ["y" "z"]}
   {:row fixture/empty-d :status [:benefit-realised []] :remaining []}
   {:row fixture/e :status :delivered :remaining []}])

(def second-account
  [{:row fixture/a :status [:benefit-realised ["x"]] :remaining []}
   {:row fixture/empty-b :status [:benefit-realised []] :remaining []}
   {:row fixture/c :status :candidate :remaining ["y" "z"]}
   {:row fixture/empty-d :status [:benefit-realised []] :remaining []}
   {:row fixture/delivered-x :status :delivered :remaining []}
   {:row fixture/f :status [:benefit-realised ["x"]] :remaining []}])

(defn encloses [box value]
  (is (<= (:lo box) value (:hi box)))
  (is (<= (- (:hi box) (:lo box)) 1/1000000000)))

(defn round-trip [inputs explanation]
  (let [decoded (edn/read-string (pr-str explanation))]
    (is (= explanation decoded))
    (is (= {:valid? true :failures #{}} (record/check inputs decoded)))))

(deftest stop-value
  ;; SelectionLiveInputs.Example.value and noStop. The empty chain
  ;; ends at not-yet-evaluated, with mass 3/23 and novelty zero.
  (let [value (record/stop-value [11/23 7/23 1/23 1/23 3/23])]
    (is (= {:law [0 0 0 0 1] :preference [11/23 7/23 1/23 1/23 3/23] :novelty 0}
           value))
    (encloses (choice/stop-interval value) 203688192726104/100000000000000))
  (is (nil? (record/stop-value [1 0 0 0 0]))))

(deftest first-live
  ;; SelectionLiveInputs.Example.choosesA, value and SelectionExplanation.Example
  ;; accepted, readyLine, parts, singleMass and flags.
  (let [{:keys [record flags gates explanation?]} (record/live-run first-input)
        row (first (:rows record))]
    (is explanation?)
    (is (= {:ref {:path "run" :sha256 "hash"}
            :account first-account :counts [2 1 0 0 0 0 2]
            :support [[0 2] [1 0] [2 0] [3 0] [4 0]]
            :profiles [[[0] [1 2]]]
            :rows [{:index 0 :patterns #{0} :steps [:ready-gate] :rank false
                    :pick 1 :link [:single "x"] :reading [:prior 3/5] :novelty 1/4}]
            :comparison {:masses [{:lo 1 :hi 1}] :eligible #{0} :tied #{[1 [0]]} :used nil}
            :outcome {:receipt [42 42] :outcome :chosen :alternative [1 [0]]
                      :indices #{0} :tied #{[1 [0]]} :used nil}
            :work 42 :budget 42 :ranking [1 2 false 2 []]}
           (-> record (dissoc :trial :certificate :precision :stop-g)
               (update-in [:rows 0] dissoc :risk :g))))
    (encloses (:stop-g record) 203688192726104/100000000000000)
    (encloses (:risk row) 102374538524087/100000000000000)
    (encloses (:g row) 77374538524087/100000000000000)
    (is (= [false false] flags))
    (is (= [{:index 0 :passing 2 :position 1 :gate-position 1}] gates))
    (is (= :valid (get-in record [:certificate :run])))
    (is (= [1] (get-in record [:trial :step 0 :posterior])))
    (is (= [[:rows :risk] [:rows :g] [:stop-g] [:comparison :masses] [:ranking :scores]]
           (get-in record [:precision :intervals])))
    (is (= 1/1000000000 (get-in record [:precision :tolerance])))
    (round-trip first-input record)))

(deftest refuses-legacy-interval-paths
  (let [record (:record (record/live-run first-input))
        old (update-in record [:precision :intervals] set)]
    (is (= {:valid? true :failures #{}} (record/check first-input record)))
    (is (= {:valid? false :failures #{:precision}} (record/check first-input old)))))

(deftest second-live
  ;; SelectionLiveInputs.Example.choosesC and SelectionExplanation.Example.refused.
  (let [chosen (:record (record/live-run second-input))
        over-input (assoc second-input :budget 23)
        refused (:record (record/live-run over-input))]
    (is (= [24 24] (get-in chosen [:outcome :receipt])))
    (is (= [1 [0]] (get-in chosen [:outcome :alternative])))
    (is (= [:set ["y" "z"]] (get-in chosen [:rows 0 :link])))
    (is (= [:set 3/5] (get-in chosen [:rows 0 :reading])))
    (doseq [r [chosen refused]]
      (is (= second-account (:account r)))
      (is (= [1 1 0 0 0 0 4] (:counts r)))
      (is (= [[0 1] [1 0] [2 0] [3 0] [4 0]] (:support r)))
      (is (= [[[0] [1]]] (:profiles r)))
      (encloses (:stop-g r) 203688192726104/100000000000000))
    (is (= {:refusal [:over-budget 24 23]} (:outcome refused)))
    (is (= [24 23] ((juxt :work :budget) refused)))
    (is (= [nil nil nil nil] ((juxt :rows :comparison :ranking :trial) refused)))
    (round-trip over-input refused)))

(deftest valid-fields
  ;; SelectionExplanation.Valid, omitted and altered. Each edit touches
  ;; only one of the twelve fields. The altered interval is G + 1.
  (let [original (:record (record/live-run first-input))
        edits {:ref (assoc original :ref {:path "other" :sha256 "hash"})
               :account (update original :account #(vec (rest %)))
               :counts (assoc-in original [:counts 0] 3)
               :support (assoc-in original [:support 0 1] 3)
               :profiles (assoc-in original [:profiles 0 1] [1])
               :rows (update-in original [:rows 0 :g] #(update-vals % inc))
               :stop-g (assoc original :stop-g {:lo 0 :hi 0})
               :comparison (assoc-in original [:comparison :eligible] #{})
               :outcome (assoc-in original [:outcome :outcome] :stop-epoch)
               :work (assoc original :work 41)
               :budget (assoc original :budget 43)
               :ranking (assoc-in original [:ranking 3] 1)}]
    (doseq [[field changed] edits]
      (let [result (record/check first-input changed)]
        (is (false? (:valid? result)) (str field))
        (is (contains? (:failures result) field) (str field))))
    (is (= #{:work :account}
           (:failures (record/check first-input (assoc original :work 41 :account [])))))))

(deftest interval-and-trial-checks
  ;; SelectionExplanation.sound and SelectionLiveInputs.checked, with
  ;; bounded intervals and the engine run evidence required by this port.
  (let [original (:record (record/live-run first-input))
        wide {:lo 0 :hi 1}
        narrow {:lo 77374538524087/100000000000000 :hi 77374538524087/100000000000000}]
    (is (:valid? (record/check first-input (assoc-in original [:rows 0 :g] narrow))))
    (is (= #{:rows} (:failures (record/check first-input (assoc-in original [:rows 0 :g] wide)))))
    (is (= #{:comparison}
           (:failures (record/check first-input (assoc-in original [:comparison :masses 0] wide)))))
    (is (contains? (:failures (record/check first-input
                                          (assoc-in original [:precision :tolerance] 1))) :precision))
    (is (contains? (:failures (record/check first-input
                                          (assoc-in original [:trial :step 0 :posterior 0] 0))) :trial))
    (is (contains? (:failures (record/check first-input
                                          (assoc-in original [:certificate :run] :invalid))) :certificate))))

(deftest live-inputs
  ;; SelectionLiveInputs.Example.control. The supplied stop is meaningful
  ;; for explain, while liveRun computes its own stop and uniform habit.
  (let [supplied (assoc first-input :stop-g 0 :habit [1])
        control (:record (record/explain supplied))]
    (is (= :stop-epoch (get-in control [:outcome :outcome])))
    (is (= [42 42] (get-in control [:outcome :receipt])))
    (is (= {:lo 0 :hi 0} (:stop-g control)))
    (is (false? (record/live? supplied control)))
    (is (contains? (:failures (record/check supplied control)) :live))
    (is (= (record/live-run first-input) (record/live-run supplied))))
  ;; SelectionLiveInputs.Example.noStop and stopRefusal. An over-budget
  ;; refusal takes precedence even when there is no admissible stop.
  (let [no-stop (assoc first-input :preference [1 0 0 0 0]
                       :store (fn [_] (throw (ex-info "unexpected reading" {}))))
        result (record/live-run no-stop)]
    (is (= [:inadmissible-risk] (:refusal result)))
    (is (= :stop (:stage result)))
    (is (false? (:explanation? result)))
    (is (nil? (:record result)))
    (is (= [:over-budget 42 41] (:refusal (record/live-run (assoc no-stop :budget 41))))))
  ;; SelectionLiveInputs.Example.aboveStop.
  (let [certain (assoc first-input :store {"a" {[:capability false :none] 1}})
        result (:record (record/live-run certain))]
    (is (= [:stored 0] (get-in result [:rows 0 :reading])))
    (encloses (get-in result [:rows 0 :g]) 288549421592915/100000000000000)
    (is (= :stop-epoch (get-in result [:outcome :outcome])))
    (is (= #{} (get-in result [:comparison :eligible])))
    (is (nil? (:ranking result)))))

;; Two published missions. SelectionCandidateReading.profile gives [0]
;; for a and [3] for c. The rank step picks c, target 2, at rank 1.
;; a has capability for certain, so G = log 23 - 1/4 is above the stop.
;; c has not-yet-evaluated with novelty 1/4, so G = log(23/3) - 1/4.
;; The sole eligible row reads rank and picks the top, hence both flags.
(def rank-input
  (assoc first-input :pub (assoc fixture/pub :candidates ["c" "a"])
         :roster [(assoc fixture/c :facts nil) fixture/a]
         :store {"a" {[:capability false :none] 1}} :budget 70))

(deftest rank-reading
  ;; SelectionExplanation.ranking, rankFlags and rankReadOff.
  (let [{:keys [record flags gates] :as result} (record/live-run rank-input)
        [a c] (:rows record)]
    (is (= [true true] flags))
    (is (= [false true] [(:rank a) (:rank c)]))
    (is (= [2 [3]] (get-in record [:outcome :alternative])))
    (is (= #{1} (get-in record [:comparison :eligible])))
    (is (= [2 1 true 2] (pop (:ranking record))))
    (is (= 1 (get-in record [:ranking 4 0 0])))
    (encloses (get-in record [:ranking 4 0 1]) 178688192726104/100000000000000)
    (is (= [{:index 0 :passing 1 :position 1 :gate-position 1}
            {:index 1 :passing 1 :position 2 :gate-position 1}] gates))
    (is (= result (record/live-run (assoc rank-input :habit [100 1]))))
    (is (false? (record/live? rank-input
                             (:record (record/explain (assoc rank-input :habit [100 1]
                                                            :stop-g {:law [0 0 0 0 1]
                                                                     :preference (:preference rank-input)
                                                                     :novelty 0}))))))
    (is (:valid? (record/check rank-input record)))))

(deftest decision-refusals
  ;; SelectionExplanation.lines and compare. A promised a with no store
  ;; makes row 0 missing. Row 1 still has a set reading and a score.
  (let [input (assoc rank-input :store (constantly nil) :promised #(= "a" %))
        record (:record (record/live-run input))]
    (is (= {:refusal [:missing 0]} (:outcome record)))
    (is (= [1 2] (mapv :pick (:rows record))))
    (is (= [nil [:set 3/5]] (mapv :reading (:rows record))))
    (is (nil? (get-in record [:rows 0 :g])))
    (encloses (get-in record [:rows 1 :g]) 178688192726104/100000000000000)
    (is (nil? (:comparison record)))
    (is (:valid? (record/check input record))))
  ;; CascadeCoApplyG.scoreWithKernel. The stop is defined but a's positive
  ;; prediction against zero preference refuses the score.
  (let [input (assoc rank-input :preference [0 0 0 0 1])
        record (:record (record/live-run input))]
    (is (= [:refused 0 :inadmissible-risk] (get-in record [:outcome :refusal])))
    (is (= [:error :inadmissible-risk] (get-in record [:rows 0 :g])))
    (is (nil? (:comparison record)))
    (is (:valid? (record/check input record)))))

(deftest draw-and-tie
  ;; SelectionDecision.drawAt and SelectionExplanation.compare, used.
  ;; The unmet need forbids 0, leaving only 2 on a. c has only 3.
  ;; Neither enables canBegin. Both predict not-yet-evaluated, with
  ;; one firing occurrence each, so their exact mass inputs are equal.
  (let [input (assoc rank-input :roster [(assoc fixture/c :facts nil)
                                         (assoc fixture/a :facts [:ready 1 0]
                                                :extra [false true false false])])
        refused (:record (record/live-run input))
        drawn (:record (record/live-run (assoc input :draw 1/2)))]
    (is (= [:draw] (get-in refused [:outcome :refusal])))
    (is (= #{[1 [2]] [2 [3]]} (get-in refused [:comparison :tied])))
    (is (= #{0 1} (get-in refused [:comparison :eligible])))
    (is (nil? (get-in refused [:comparison :used])))
    (is (nil? (:ranking refused)))
    (is (= [2 [3]] (get-in drawn [:outcome :alternative])))
    (is (= 1/2 (get-in drawn [:comparison :used])))
    (is (:valid? (record/check input refused)))
    (is (:valid? (record/check (assoc input :draw 1/2) drawn)))))

(deftest empty-and-outside-domain
  ;; SelectionDecision.empty, SelectionExplanation.lines, compare.
  (let [input (assoc first-input :pub (assoc fixture/pub :candidates ["a"]) :roster [fixture/a])
        empty-menu (:record (record/live-run (assoc input :roster [(assoc fixture/a :facts [:not-ready 0 0])])))
        abstain (:record (record/live-run (assoc input :roster [(assoc fixture/a :delivered true)])))]
    (is (= [:empty-menu] (get-in empty-menu [:outcome :refusal])))
    (is (= :abstain-empty-field (get-in abstain [:outcome :outcome])))
    (doseq [r [empty-menu abstain]]
      (is (= [] (:rows r)))
      (is (nil? (:comparison r)))))
  ;; SelectionMissionField.check. A failed publication has no Input.
  (let [refused (record/live-run (assoc first-input :roster [fixture/a]))]
    (is (= [:missing "b"] (:refusal refused)))
    (is (= :publication (:stage refused)))
    (is (false? (:explanation? refused)))
    (is (nil? (:record refused)))))

(deftest unresolved-is-not-an-explanation
  ;; The two different ending laws have the same KL and novelty. The
  ;; interval comparison cannot prove that equality from identical inputs.
  (let [input (assoc rank-input :store {"a" {[:pending false :none] 1}}
                     :preference [1/4 1/4 1/8 1/8 1/4])
        result (record/live-run input)]
    (is (= [:unseparated :mass [0 1]] (:refusal result)))
    (is (false? (:explanation? result)))
    (is (nil? (:record result)))
    (is (= 2 (count (get-in result [:result :rows]))))))

(defn check-intended-trial
  "TrialRecord.Valid at the caller's settings, separately from fresh equality."
  [check original changed path field failure]
  (let [trial (get-in changed path)
        check-engine engine/check-record
        examined (atom [])]
    (is (map? trial))
    (is (not= trial (get-in original path)))
    (is (= :valid (:run (check-engine trial))))
    (is (:valid? (check original)))
    (with-redefs [engine/check-record
                  (fn
                    ([actual] (check-engine actual))
                    ([actual intended]
                     (let [verdict (check-engine actual intended)]
                       (when (= actual trial)
                         (swap! examined into (:errors verdict)))
                       verdict)))]
      (is (contains? (:failures (check changed)) failure))
      (is (some #(and (= :settings-mismatch (:part %)) (= field (:field %)))
                @examined)))))

(deftest intended-trial-settings
  (let [original (:record (record/live-run first-input))
        other (:record (record/live-run (assoc first-input :temperature 2)))]
    (check-intended-trial #(record/check first-input %) original
                          (assoc original :trial (:trial other)) [:trial] :beta0 :trial)))
