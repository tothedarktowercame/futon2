(ns futon2.aif.wm.mission-expanded-record-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.mission-expanded-record :as expanded]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-menu-test :as m]
            [futon2.aif.wm.mission-record-test :as f]))

;; SelectionExpandedExplanation.Example.first, short and single. The
;; unit 12 control uses empty sets on b and d to keep the same candidates.
(def first-input (assoc f/first-input :budget 92 :draw 0 :sources {"a" [] "c" []} :unread-count 0))
(def single-c (assoc m/c :link "y" :kind [:single "y"]))
(def single-input (assoc first-input :roster [m/empty-d single-c m/e m/a m/empty-b]
                         :draw nil :sources {"a" [] "c" []}))
(def ready-row {:index 0 :patterns [:only-what-can-start-now] :steps [:ready-gate]
                :survivors [1 2] :tied [1 2] :ordered false :rank false})
(defn checked [inputs]
  (let [{:keys [explanation? record]} (expanded/live-run inputs)]
    (is explanation?)
    (is (= {:valid? true :failures #{}
            :full (if (nil? (:rows record)) :not-recorded :passed)}
           (expanded/check inputs record)))
    record))

(defn round-trip [inputs record]
  (let [decoded (edn/read-string (pr-str record))]
    (is (= record decoded))
    (is (:valid? (expanded/check inputs decoded)))))

(deftest accepted
  ;; SelectionExpandedExplanation.Example.accepted, everyTied and ranking.
  (let [record (checked first-input)
        [a c] (:alternatives record)
        extra (:outside-lean-record record)]
    (is (= {:ref {:path "run" :sha256 "hash"} :account f/first-account
            :counts [2 1 0 0 0 0 2] :support [[0 2] [1 0] [2 0] [3 0] [4 0]]
            :profiles [[[0] [1 2]]] :rows [ready-row]
            :alternatives [{:pair [0 1] :link [:single "x"] :reading [:prior 3/5] :novelty 1/4
                            :chance 1 :key [3/5 :focused true 1] :preference (:preference first-input)}
                           {:pair [0 2] :link [:set ["y" "z"]] :reading [:set 3/5] :novelty 1/4
                            :chance 1 :key [3/5 :focused true 1] :preference (:preference first-input)}]
            :comparison {:masses [{:lo 1/2 :hi 1/2} {:lo 1/2 :hi 1/2}]
                         :eligible #{0 1} :tied #{[1 [0]] [2 [0]]} :used 0}
            :outcome {:outcome :chosen :receipt [92 92] :alternative [1 [0]]
                      :indices #{0} :tied #{[1 [0]] [2 [0]]} :used 0}
            :original 42 :added 50 :budget 92 :ranking [1 2 false false 2 [1]]}
           (-> record (dissoc :stop-g :outside-lean-record)
               (update :alternatives #(mapv (fn [entry] (dissoc entry :g :risk)) %))
               (update-in [:ranking 5] #(mapv first %)))))
    (f/encloses (:stop-g record) 203688192726104/100000000000000)
    (doseq [entry [a c]]
      (f/encloses (:risk entry) 10237453852408709/10000000000000000)
      (f/encloses (:g entry) 7737453852408709/10000000000000000))
    (f/encloses (get-in record [:ranking 5 0 1]) 7737453852408709/10000000000000000)
    (is (= 68 (:lumped-work extra)))
    (is (= [0 1] (get-in extra [:classes 0 :members])))
    (is (= 2 (get-in extra [:classes 0 :size])))
    (is (= {"a" [] "c" []} (:sources extra)))
    (is (= 0 (:unread-count extra)))
    (is (= :valid (get-in extra [:certificate :run])))
    (is (= [[:stop-g] [:alternatives :risk] [:alternatives :g]
             [:comparison :masses] [:ranking :scores]
             [:classes :risk] [:classes :g] [:classes :mass] [:classes :member-mass]]
           (get-in extra [:precision :intervals])))
    (is (= 1/1000000000 (get-in extra [:precision :tolerance])))
    (round-trip first-input record)))

(deftest refuses-legacy-interval-paths
  (let [record (:record (expanded/live-run first-input))
        old (update-in record [:outside-lean-record :precision :intervals] set)]
    (is (:valid? (expanded/check first-input record)))
    (is (= {:valid? false :failures #{:outside-lean-record} :full :passed}
           (expanded/check first-input old)))))

(deftest refused
  ;; SelectionExpandedExplanation.Example.refused and reached.
  (let [inputs (assoc first-input :budget 91)
        record (checked inputs)]
    (is (= {:refusal [:over-budget 92 91]} (:outcome record)))
    (is (= [42 50 91] ((juxt :original :added :budget) record)))
    (is (= f/first-account (:account record)))
    (is (= [2 1 0 0 0 0 2] (:counts record)))
    (is (= [[0 2] [1 0] [2 0] [3 0] [4 0]] (:support record)))
    (is (= [[[0] [1 2]]] (:profiles record)))
    (is (= [nil nil nil nil] ((juxt :rows :alternatives :comparison :ranking) record)))
    (f/encloses (:stop-g record) 203688192726104/100000000000000)
    (round-trip inputs record))
  (is (= {:refusal [:over-budget 92 1]} (:outcome (checked (assoc first-input :budget 1))))))

(deftest single
  ;; SelectionExpandedExplanation.Example.decoded, single, winner, pairScores and masses.
  (let [inputs (assoc single-input :observations {"c" [true]} :sources {"a" [] "c" ["c"]})
        record (checked inputs)
        [a c] (:alternatives record)
        [x y] (get-in record [:comparison :masses])]
    (is (= [:prior 3/5] (:reading a)))
    (is (= [[:updated 1] 5/7] (:reading c)))
    (is (= [:single "y"] (:link c)))
    (f/encloses (:g a) 7737453852408709/10000000000000000)
    (f/encloses (:g c) 5744422896307707/10000000000000000)
    (f/encloses x 4503385040575281/10000000000000000)
    (f/encloses y 5496614959424719/10000000000000000)
    (is (= [2 [0]] (get-in record [:outcome :alternative])))
    (is (= #{1} (get-in record [:outcome :indices])))
    (is (= #{[2 [0]]} (get-in record [:comparison :tied])))
    (is (nil? (get-in record [:comparison :used])))
    (is (= {"a" [] "c" ["c"]} (get-in record [:outside-lean-record :sources])))))

(deftest validity-fields
  ;; SelectionExpandedExplanation.Valid, altered and omitted. Each edit
  ;; touches one field. The first G interval is translated by exactly 1.
  (let [r (checked first-input)
        edits {:ref (assoc-in r [:ref :path] "other")
               :account (update r :account pop)
               :counts (assoc-in r [:counts 0] 3)
               :support (assoc-in r [:support 0 1] 3)
               :profiles (assoc-in r [:profiles 0 1] [1])
               :rows (assoc-in r [:rows 0 :ordered] true)
               :alternatives (update-in r [:alternatives 0 :g] #(update-vals % inc))
               :stop-g (assoc r :stop-g {:lo 0 :hi 0})
               :comparison (assoc-in r [:comparison :eligible] #{})
               :outcome (assoc-in r [:outcome :indices] #{1})
               :original (assoc r :original 43)
               :added (assoc r :added 49)
               :budget (assoc r :budget 93)
               :ranking (assoc-in r [:ranking 4] 1)}]
    (doseq [[field changed] edits]
      (is (contains? (:failures (expanded/check first-input changed)) field) (str field)))
    (is (= #{:alternatives :live}
           (:failures (expanded/check first-input (update r :alternatives pop)))))
    (doseq [path [[:alternatives 0 :risk] [:alternatives 0 :g] [:stop-g]
                  [:comparison :masses 1] [:ranking 5 0 1]]]
      (let [wide (update-in r path #(update % :hi inc))]
        (is (contains? (:failures (expanded/check first-input wide)) (first path)))))
    (doseq [path [[:sources "a"] [:unread-count] [:precision :tolerance]
                  [:classes 0 :size] [:classes 0 :members] [:classes 0 :member-mass]
                  [:trial :step 0 :posterior] [:certificate :run]]]
      (let [altered (assoc-in r (into [:outside-lean-record] path) nil)]
        (is (contains? (:failures (expanded/check first-input altered)) :outside-lean-record))))
    (doseq [changed [(assoc-in r [:outside-lean-record :classes] 1)
                     (assoc-in r [:outside-lean-record :classes 0 :members] 1)
                     (assoc-in r [:outside-lean-record :classes 0 :mass] {:lo 1/2 :hi 1/2})
                     (assoc-in r [:comparison :masses 0] {:lo 1 :hi 1})]]
      (is (contains? (:failures (expanded/check first-input changed)) :trial)))))

(deftest wrong-stop
  ;; SelectionExpandedExplanation.Example.wrongStop. A fresh explicit
  ;; explanation still fails the independent Live condition.
  (let [inputs (assoc first-input :stop-g 0)
        record (:record (expanded/explain inputs))]
    (is (= :stop-epoch (get-in record [:outcome :outcome])))
    (is (= {:lo 0 :hi 0} (:stop-g record)))
    (is (false? (expanded/live? inputs record)))
    (is (contains? (:failures (expanded/check inputs record)) :live))
    (is (= (expanded/live-run first-input)
           (expanded/live-run (assoc inputs :habit [8 1]))))))

(deftest reached-stages
  ;; SelectionExpandedExplanation.reached, components, compare and ranking.
  (let [empty-field (checked (assoc first-input :roster [m/empty-d m/c m/e m/a m/empty-b]
                                    :stated (constantly true)))
        empty-menu (checked (assoc first-input :roster [m/empty-d (assoc m/c :facts [:not-ready 0 0])
                                                       m/e (assoc m/a :facts [:not-ready 0 0]) m/empty-b]))
        missing (checked (assoc first-input :promised #{"a"}))
        refused (checked (assoc first-input :preference [0 0 0 0 1]))
        failed-draw (checked (assoc first-input :draw nil))
        stopped (checked (assoc single-input :store {"a" {[:capability false :none] 1}
                                                     "c" {[:capability false :none] 1}}))]
    (is (= :abstain-empty-field (get-in empty-field [:outcome :outcome])))
    (is (= [:empty-menu] (get-in empty-menu [:outcome :refusal])))
    (doseq [r [empty-field empty-menu]]
      (is (= [[] [] nil nil] ((juxt :rows :alternatives :comparison :ranking) r))))
    (is (= [:missing 0] (get-in missing [:outcome :refusal])))
    (is (= [:refused 0 :inadmissible-risk] (get-in refused [:outcome :refusal])))
    (is (nil? (get-in missing [:alternatives 0 :reading])))
    (is (nil? (get-in missing [:alternatives 0 :g])))
    (is (= [:error :inadmissible-risk] (get-in refused [:alternatives 0 :g])))
    (is (= [:prior 3/5] (get-in refused [:alternatives 0 :reading])))
    (doseq [r [missing refused]]
      (is (= [ready-row] (:rows r)))
      (is (= 2 (count (:alternatives r))))
      (is (= [nil nil] ((juxt :risk :novelty) (first (:alternatives r)))))
      (is (nil? (:comparison r))))
    (is (= [:draw] (get-in failed-draw [:outcome :refusal])))
    (is (= #{[1 [0]] [2 [0]]} (get-in failed-draw [:comparison :tied])))
    (is (= :stop-epoch (get-in stopped [:outcome :outcome])))
    (is (= #{} (get-in stopped [:comparison :eligible])))
    (doseq [r [empty-menu empty-field missing refused failed-draw stopped]]
      (is (nil? (:ranking r))))))

(def three-input
  (assoc single-input :pub (assoc m/pub :candidates ["x" "y" "z"]
                                  :sources [["x" m/pin] ["y" m/pin] ["z" m/pin]])
         :roster [(assoc m/a :id "x") (assoc single-c :id "y" :rank 2)
                  (assoc m/a :id "z" :link "z" :kind [:single "z"])]
         :budget 200 :sources {"x" [] "y" [] "z" []}))

(deftest outside-record
  ;; SelectionLiveInputs.stopRefusal and the executable interval and
  ;; engine refusals outside SelectionExpandedExplanation.Valid.
  (let [q (+ 3/5 1/1000000000000000000000)
        saved {[:capability false :none] (- 1 q) [:pending false :none] q}]
    (doseq [[args cause] [[(assoc first-input :roster [m/a]) :missing]
                          [(assoc first-input :preference [1 0 0 0 0]) :inadmissible-risk]
                          [(assoc single-input :store {"c" saved}) :uncertified-class-action]
                          [(assoc three-input :store {"z" saved}) :unseparated]
                          [(assoc first-input :preference [1/2 0 1/4 0 1/4]) :trial]]]
      (let [result (expanded/live-run args)]
        (is (false? (:explanation? result)))
        (is (not (contains? result :record)))
        (is (= cause (first (:refusal result))))
        (when (#{:uncertified-class-action :unseparated :trial} cause)
          (is (= {:valid? false :build-ending? true :reproduced? true :failures #{} :full :not-recorded}
                 (expanded/check args result)))
          (is (false? (:reproduced? (expanded/check args (dissoc result :reason))))))))))

(deftest structural-rows
  ;; SelectionExpandedExplanation.structural, noHead and everyTied.
  ;; A supplied complete menu has a dead gate and two identical ready rows.
  (let [base (menu/menu m/pub m/named-rs m/s 92)
        policy {:patterns [:only-what-can-start-now] :steps [:ready-gate]}
        rows [{:patterns [:find-out-before-building] :steps [[:gate :undetermined]]} policy policy]
        args (assoc first-input :budget 500)]
    (with-redefs [menu/menu (constantly (assoc base :policies rows))]
      (let [r (:record (expanded/live-run args))]
        (is (= #{:full} (:failures (expanded/check args r))))
        (is (= [0 1 2] (mapv :index (:rows r))))
        (is (= [] (get-in r [:rows 0 :survivors])))
        (is (= [[1 1] [1 2] [2 1] [2 2]] (mapv :pair (:alternatives r))))
        (is (= #{0 2} (get-in r [:outcome :indices])))
        (is (= [1 3] (mapv first (get-in r [:ranking 5]))))))
    (with-redefs [menu/menu (constantly (update base :field reverse))]
      (let [r (:record (expanded/live-run first-input))]
        (is (= #{:full} (:failures (expanded/check first-input r))))
        (is (= [2 1] (get-in r [:rows 0 :survivors])))
        (is (= [1 2] (get-in r [:rows 0 :tied])))
        (is (= [1 [0]] (get-in r [:outcome :alternative])))))
    (doseq [step [[:order :rank] [:order :reach] :by-unblocks :by-cone]]
      (is (true? (expanded/ordered step))))
    (is (false? (expanded/ordered :ready-gate)))))

(deftest ranking
  ;; SelectionExpandedExplanation.ranking. a is ready, c undetermined.
  ;; Row 0 has no rank step. Row 1 ranks c first (key 1) with
  ;; G = log(23/3) - 1/4. Certain capability gives a log(23) - 1/4,
  ;; above the stop. At the prior a instead scores 0.7737 and wins.
  (let [args (assoc f/rank-input :budget 200 :sources {"a" [] "c" []} :unread-count 0)
        winner (checked args)
        loser (checked (assoc args :store (constantly nil)))]
    (is (= [2 1 true true 2] (pop (:ranking winner))))
    (is (= [1 2 true false 2] (pop (:ranking loser))))
    (doseq [r [winner loser]]
      (is (= [false true] (mapv :rank (:rows r))))
      (is (= 1 (get-in r [:ranking 5 0 0])))
      (f/encloses (get-in r [:ranking 5 0 1]) 178688192726104/100000000000000))))

(deftest class-total-loses
  ;; SelectionLumped.Example.picked, masses and twoClasses.
  (let [inputs (assoc three-input :observations {"z" [true]} :sources {"x" [] "y" [] "z" ["z"]})
        r (checked inputs)
        extra (:outside-lean-record r)]
    (is (= [2 1] (mapv :size (:classes extra))))
    (is (= 0 (:largest-class-total-not-the-layer-1-choice extra)))
    (is (= [3 [0]] (get-in r [:outcome :alternative])))
    (is (= #{2} (get-in r [:outcome :indices])))
    (is (contains? (:failures (expanded/check inputs (assoc-in r [:outcome :alternative] [1 [0]])))
                   :outcome))))

(deftest full-examples
  ;; SelectionCandidateReading.Example.shape and compiled. Unit 11
  ;; takes the earlier ledger directly. Unit 13 excludes the empty set on b, so
  ;; this case checks Full on its own rather than changing the live run.
  (let [unit-11 {:account [{:row m/a :status :candidate}
                           {:row m/b :status :candidate}
                           {:row m/c :status :candidate}]
                 :profiles [[[0] [1 3]] [[3] [2]]]
                 :rows [(assoc ready-row :survivors [1 3] :tied [1 3])
                        {:index 1 :patterns [:find-out-before-building]
                         :steps [[:gate :undetermined] [:order :rank]]
                         :survivors [2] :tied [2] :rank true :ordered true}]}]
    (is (= {:full :passed} (expanded/full unit-11))))
  ;; SelectionBenefitRequired.Example.shape and SelectionSurvivors.Example.unchanged.
  (let [unit-12 (checked first-input)
        unit-13 (checked (assoc f/second-input :budget 39 :sources {} :unread-count 0))]
    (is (= [ready-row] (:rows unit-12)))
    (is (= [[[0] [1]]] (:profiles unit-13)))
    (is (= [(assoc ready-row :survivors [1] :tied [1])] (:rows unit-13)))))

(defn- with-candidates [rows]
  (assoc first-input :pub {:ref (:ref m/pub) :candidates (mapv :id rows)
                           :sources (mapv (juxt :id :pin) rows)}
         :roster rows :budget 1000))

(def placed (assoc m/a :extra [true false false false]))
(def both-components (assoc placed :facts [:ready 0 1] :extra [true false true false]))
(defn patterns [record] (mapv :patterns (:rows record)))

(deftest full-components
  ;; SelectionCandidateReading.Example.controlRows. The two citations
  ;; of one component produce each singleton and then the whole fragment.
  (let [one (checked (with-candidates [placed]))
        two (checked (with-candidates [both-components]))]
    (is (= [[[0 4] [1]]] (:profiles one)))
    (is (= [[:only-what-can-start-now] [:serves-a-way]
            [:only-what-can-start-now :serves-a-way]] (patterns one)))
    ;; SelectionCandidateReading.pieces, readingOf and CascadeSpec.alternatives.
    ;; [0 1 4] gives components [0 4] and [1]. The product goes first.
    (is (= [[[0 1 4] [1]]] (:profiles two)))
    (is (= [[:only-what-can-start-now :prepare-the-ground]
            [:prepare-the-ground :serves-a-way]
            [:only-what-can-start-now :prepare-the-ground :serves-a-way]]
           (patterns two)))
    (is (= [[:ready-gate :by-cone] [:by-cone [:gate :placed-work]]
            [:ready-gate :by-cone [:gate :placed-work]]]
           (mapv :steps (:rows two))))))

(def distinct-units
  ;; CascadeSpec.structuralIdentity and structuralDedup. The ready
  ;; singleton repeats on opposite sides of [0 1]. Pattern 4 occurs
  ;; first at unit 1 of [0 4], then at unit 0 of [4]. Both must survive.
  (with-candidates [m/a (assoc m/c :facts [:ready 0 1] :extra [false false true false])
                    (assoc placed :id "d" :link "d" :kind [:single "d"])
                    (assoc placed :id "e" :link "e" :kind [:single "e"]
                           :extra [true true false false])]))

(deftest full-structural-identity
  (let [r (checked distinct-units)]
    (is (= [[[0] [1]] [[0 1] [2]] [[0 4] [3]] [[4] [4]]] (:profiles r)))
    (is (= [[:only-what-can-start-now] [:only-what-can-start-now :prepare-the-ground]
            [:serves-a-way] [:only-what-can-start-now :serves-a-way] [:serves-a-way]]
           (patterns r)))))

(deftest full-record-edits
  ;; SelectionBoundedChoice.Full.size, compiled and keys.
  (let [r (checked distinct-units)
        rows (:rows r)]
    (doseq [[changed cause] [[(update r :rows pop) :size]
                             [(update r :rows conj (first rows)) :size]
                             [(assoc-in r [:rows 0 :steps] [:by-cone]) :steps]
                             [(assoc r :rows (assoc rows 0 (rows 1) 1 (rows 0))) :patterns]
                             [(update r :profiles reverse) :profiles]
                             [(assoc-in r [:rows 4 :steps] [:ready-gate]) :keys]]]
      (let [verdict (expanded/check distinct-units changed)]
        (is (contains? (:failures verdict) :full))
        (is (contains? (:full-failures verdict) cause))))))

(deftest full-construction-faults
  ;; The same faulty builder is in force for the writer and replay.
  ;; Only the independent Full check can distinguish these records.
  (let [rows menu/rows
        compile menu/compile-policy
        reject (fn [cause]
                 (let [r (:record (expanded/live-run distinct-units))
                       verdict (expanded/check distinct-units r)]
                   (is (= #{:full} (:failures verdict)))
                   (is (contains? (:full-failures verdict) cause))))]
    (doseq [[change cause] [[pop :size] [#(conj % (first %)) :size]
                            [#(assoc % 0 (% 1) 1 (% 0)) :patterns]]]
      (with-redefs [menu/rows (fn [code profiles] (change (rows code profiles)))]
        (reject cause)))
    (with-redefs [menu/compile-policy (fn [code row]
                                        (let [policy (compile code row)]
                                          (if (= [:only-what-can-start-now] (:patterns policy))
                                            (assoc policy :steps [:ready-gate [:gate :target 1]])
                                            policy)))]
      (reject :steps))))

(deftest intended-trial-settings
  (let [original (:record (expanded/live-run first-input))
        other (:record (expanded/live-run
                        (assoc first-input :preference [10/23 8/23 1/23 1/23 3/23])))
        path [:outside-lean-record :trial]]
    (f/check-intended-trial #(expanded/check first-input %) original
                            (assoc-in original path (get-in other path)) path :C :trial)))


(deftest malformed-saved-account
  ;; SelectionBoundedChoice.Full checks the account before building the intake.
  (let [empty-input (assoc first-input :roster [m/empty-d (assoc m/c :facts [:not-ready 0 0])
                                               m/e (assoc m/a :facts [:not-ready 0 0]) m/empty-b])
        saved (checked first-input)
        empty-menu (checked empty-input)
        entry (get-in saved [:account 0])
        key-values (apply list (mapcat identity entry))]
    (is (= :chosen (get-in saved [:outcome :outcome])))
    (is (= [:empty-menu] (get-in empty-menu [:outcome :refusal])))
    (doseq [[label inputs damaged]
            [[:key-value-list first-input (assoc-in saved [:account 0] key-values)]
             [:number first-input (assoc-in saved [:account 0] 17)]
             [:missing first-input (dissoc saved :account)]
             [:empty-menu empty-input (assoc-in empty-menu [:account 0] 17)]
             [:account-list first-input (update saved :account #(apply list %))]
             [:empty-menu-account-list empty-input (update empty-menu :account #(apply list %))]]]
      (is (= {:valid? false :failures #{:account :full}
              :full :failed :full-failures #{:account}}
             (expanded/check inputs damaged))
          (name label)))))
