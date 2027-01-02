(ns futon2.aif.wm.mission-choice-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.action :as action]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.mission-expanded-record :as expanded]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-menu-test :as fixture]))

;; CTauClassPreference.terminalPreference, R20Step.outerExampleRelation,
;; R1ThreeAxesWitness.pendingReading, SelectionMissionReading.Example.
(def pref [11/23 7/23 1/23 1/23 3/23])
(defn pending-reading [[avail _ _] pending?]
  (if (= pending? (= avail :pending)) 3/4 1/4))

(def inputs
  {:stop-g 3 :temperature 1 :habit [1] :draw nil :focus 1
   :relation (fn [_ _] :focus) :preference pref
   :store (constantly nil) :observations (constantly []) :kernel pending-reading
   :promised (constantly false)})

(defn scored [result]
  (is (= :valid (get-in result [:certificate :run])))
  (is (= :valid (:run (engine/check-record (:record result)))))
  result)

(defn encloses [interval value]
  (is (<= (:lo interval) value (:hi interval)))
  (is (< (- (:hi interval) (:lo interval)) 1/1000000000)))

(deftest literal-benefits
  ;; R1ThreeAxes.BenefitState and R1ThreeAxesWitness.uniform.
  (let [states (vec (for [avail [:none :promised :pending :capability]
                          habit [false true]
                          :when (or (not habit) (= avail :capability))
                          reach [:none :witness :realised]]
                      [avail habit reach]))
        prior (zipmap states (repeat 1/15))]
    (is (= 15 (count states)))
    (is (= states choice/benefit-states))
    (is (= prior choice/uniform))
    (is (= (pr-str prior) (pr-str choice/uniform)))))

(deftest cascade-prefix
  ;; R20Step.applySelectionCascade and SelectionRankEvidence.rankStep.
  (let [field [{:target 3 :reach 1} {:target 2 :reach 2} {:target 1 :reach 1}]
        m {:field field
           :facts {1 {:giraffe [:ready 2 3] :placed-work true}
                   2 {:giraffe [:undetermined 3 2]}
                   3 {:giraffe [:ready 2 3] :placed-work true}}
           :rank-keys [1 2 1]}
        targets (fn [step] (mapv :target (choice/apply-selection-step m field step)))]
    (is (= [3 2 3] (mapv (choice/order-key m :by-cone) field)))
    (is (= [3 1 2] (targets :by-cone) (targets [:order :rank]) (targets [:order :reach])))
    (is (= [2 3 1] (targets :by-unblocks)))
    (is (= [3 1] (targets :ready-gate) (targets [:gate :placed-work])))
    (is (= [2] (targets [:gate :target 2]) (targets [:gate :undetermined])
           (targets [:gate #(even? (:target %))])))
    (is (= field (choice/apply-selection-cascade m [])))
    (let [policy {:steps [:by-unblocks [:order :rank]]}]
      (is (= [3 1 2] (mapv :target (choice/apply-selection-cascade m (:steps policy)))))
      (is (= (first field) (choice/cascade-pick m policy)))
      (is (nil? (choice/cascade-pick (assoc m :field []) policy))))))

(deftest unknown-step-stops
  ;; R20Step.SelectionStep has no constructor for an unknown step tag.
  (let [candidate {:target 1}
        m {:facts {1 {:placed-work true}}}]
    (doseq [step [:unknown [:foo :placed-work]]]
      (is (nil? (choice/order-key m step)))
      (doseq [field [[] [candidate]]]
        (is (thrown? AssertionError (choice/apply-selection-step m field step)))))
    (is (thrown? AssertionError (#'choice/gate-passes? (:facts m) [:foo :placed-work] candidate)))))

(deftest placed-work-ignores-giraffe-status
  (let [field [{:target 1} {:target 2}]
        m {:facts {1 {:giraffe 9 :placed-work true}
                   2 {:giraffe 9 :placed-work false}}}]
    (is (= [{:target 1}] (choice/apply-selection-step m field [:gate :placed-work])))))

(deftest supplied-gate-visits-field-once
  (let [field [{:target 3} {:target 1} {:target 2}]
        calls (atom [])
        gate (fn [candidate]
               (swap! calls conj candidate)
               (odd? (:target candidate)))]
    (is (= [{:target 3} {:target 1}] (choice/apply-selection-step {} field [:gate gate])))
    (is (= field @calls))))

(deftest belief-prefix
  ;; SlowUpdate.lik, evid and update, SelectionMissionReading.Read.q.
  (let [pending [:pending false :witness]
        capable [:capability false :none]
        prior {pending 1/2 capable 1/2}
        observations [true true]
        posterior {pending 9/10 capable 1/10}]
    (is (= [0 1/2] (mapv #'choice/capability-mass prior)))
    (is (= 1/2 (choice/below-mass prior) (choice/read-q {:belief prior})))
    (is (= 1 (choice/read-q {}) (choice/below-mass {pending 1})))
    (is (= {pending 9/32 capable 1/32} (#'choice/weighted prior pending-reading observations)))
    (is (= 5/16 (choice/evid prior pending-reading observations)))
    (is (= posterior (choice/update-belief prior pending-reading observations)))
    (is (= (pr-str posterior) (pr-str (choice/update-belief prior pending-reading observations))))
    (is (= 0 (choice/evid prior (constantly 0) observations)))
    (is (nil? (choice/update-belief prior (constantly 0) observations)))))

(deftest bounded-choice
  ;; SelectionBoundedChoice.Example.at42 and SelectionBenefitRequired.Example.scoreNow.
  (let [m (menu/menu fixture/pub fixture/named-rs fixture/s 42)
        result (scored (choice/bounded-run m inputs))
        row (first (:rows result))]
    (is (= [42 42] (:receipt result)))
    (is (= "a" (get-in m [:account 0 :row :id])))
    (is (= [1 [:single "x"] :prior 3/5 1/4]
           [(:pick row) (:link row) (get-in row [:reading :origin]) (:q row) (:novelty row)]))
    (is (= [3/5 0 2/5 0 0] (:law row)))
    (encloses (:risk row) 102374538524087/100000000000000)
    (encloses (:g row) 77374538524087/100000000000000)
    (is (= {:lo 1 :hi 1} (:mass row)))
    (is (= {:outcome :chosen :alternative [1 [0]] :indices #{0} :tied #{[1 [0]]} :used nil}
           (select-keys result [:outcome :alternative :indices :tied :used]))))
  ;; SelectionBoundedChoice.Example.at41. No readings can be requested.
  (is (= {:refusal [:over-budget 42 41]}
         (choice/bounded-run (menu/menu fixture/pub fixture/named-rs fixture/s 41) {})))
  ;; SelectionBoundedChoice.Example.at24, SelectionBenefitUnrealised.Example.scoreNow.
  (let [m (menu/menu fixture/pub-six fixture/named-roster fixture/stated-x 24)
        result (scored (choice/bounded-run m inputs))
        row (first (:rows result))]
    (is (= [24 24] (:receipt result)))
    (is (= [1 [0]] (:alternative result)))
    (is (= "c" (get-in m [:account 2 :row :id])))
    (is (= [1 [:set ["y" "z"]] :set 3/5]
           [(:pick row) (:link row) (get-in row [:reading :origin]) (:q row)]))
    (encloses (:g row) 77374538524087/100000000000000)))

(deftest reading
  ;; SelectionMissionEvidence.readFor, singlePending and setPending.
  (let [kinds [[:single "x"] :none [:set ["y" "z"]]]
        one (assoc inputs :observations {"a" [true]})
        read (fn [args]
               (mapv (fn [kind]
                       (let [r (choice/read-for args "a" kind)]
                         [(:origin r) (choice/read-q r) (:members r)]))
                     kinds))]
    (is (= [[:prior 3/5 ["x"]] [:unlinked 1 []] [:set 3/5 ["y" "z"]]] (read inputs)))
    (is (= [[[:updated 1] 5/7 ["x"]] [:unlinked 1 []] [[:updated 1] 5/7 ["y" "z"]]] (read one)))
    (doseq [[args origin q] [[inputs :set 3/5] [one [:updated 1] 5/7]]]
      (let [blocked (fn [_] (throw (ex-info "Unexpected lookup" {})))
            r (choice/read-for (assoc args :store blocked :promised blocked) "a" [:set ["y" "z"]])]
        (is (= [origin q ["y" "z"]] [(:origin r) (choice/read-q r) (:members r)]))))
    (is (= (choice/update-belief choice/uniform pending-reading [true])
           (:belief (choice/read-for one "a" [:single "x"]))))
    (is (= 7/20 (choice/evid choice/uniform pending-reading [true])))
    (is (= {:refusal ["a" [:unreadable "a"]]}
           (choice/read-row (assoc inputs :promised #(= "a" %)) fixture/a)))
    ;; SelectionMissionReading.readAt, impossible branch: zero likelihood throughout.
    (is (= {:refusal [:impossible "a"]}
           (choice/read-for (assoc one :kernel (fn [_ observed] (if observed 0 1)))
                           "a" [:single "x"])))))

(deftest reading-callbacks
  (let [calls (atom [])
        args {:observations (fn [id] (swap! calls conj [:observations id]) [])
              :store (fn [id] (swap! calls conj [:store id]) choice/uniform)
              :promised (fn [id] (swap! calls conj [:promised id]) true)}]
    (is (= {:origin :stored :belief choice/uniform :members ["x"]}
           (choice/read-at args [:single "x"])))
    (is (= [[:observations "x"] [:store "x"] [:promised "x"]] @calls))
    (reset! calls [])
    (is (= {:origin :set :belief choice/uniform :members ["x"]}
           (choice/read-for args "a" [:set ["x"]])))
    (is (= [[:observations "a"]] @calls))
    (reset! calls [])
    (let [with-report (assoc args :observations (constantly [true]) :kernel pending-reading)]
      (is (= [:updated 1] (:origin (choice/read-for with-report "a" [:set ["x"]]))))
      (is (empty? @calls)))
    (reset! calls [])
    (is (= {:refusal ["a" [:bad]]}
           (choice/read-row (assoc args :observations (constantly {:refusal [:bad]}))
                            {:id "a" :kind [:single "x"]})))
    (is (nil? (choice/read-at args [:unknown "x"])))
    (is (empty? @calls))))

(deftest reader-keys
  (let [{:keys [link reading]} (choice/menu-inputs {:mission-ids ["a"] :kinds [:none]} inputs)]
    (is (= {:origin :prior :belief choice/uniform :members []} (reading (link 1))))
    (is (nil? (link 2)))
    (is (nil? (link nil)))
    (is (= {:origin :prior :belief choice/uniform :members "x"}
           (reading ["ghost" [:unknown "x"]]))))
  (is (thrown? IndexOutOfBoundsException
               ((:link (choice/menu-inputs {:mission-ids [] :kinds [[:single "x"]]} inputs)) 1))))

(deftest score-prefix
  (let [patterns [{:consumes #{} :produces #{:x}}
                  {:consumes #{:x} :produces #{:y}}
                  {:consumes #{:y} :produces #{:z}}]
        reach (#'choice/containment patterns)
        initial (choice/initial-r1 1/2 #{:can-begin})]
    (is (= #{[0 1] [1 2]} (#'choice/containment-pass patterns #{} nil)))
    (is (= #{[0 1] [0 2] [1 2]} reach))
    (is (= {#{:benefit-below} 1} (choice/initial-r1 1/2 #{:benefit-below})))
    (is (= [0] (choice/enabled-frontier patterns reach #{:can-begin})))
    (is (true? (#'choice/reaches-enabled? reach [0 2] 0)))
    (is (= #{:can-begin :x :z} (choice/co-step patterns [2 0 2] #{:can-begin})))
    (is (thrown? IndexOutOfBoundsException (choice/co-step patterns [3] #{})))
    (is (= 1/4 (choice/expected-novelty patterns reach initial)))
    (is (= [1/2 0 1/2 0 0] (choice/law patterns reach initial :focused)))
    (is (= [0 0 1 0 0] (choice/law patterns reach initial :unrelated)))
    (is (thrown? NullPointerException (choice/law patterns reach initial :unknown))))
  (is (= [(get menu/interpret :only-what-can-start-now) nil]
         (:patterns (choice/benefit-candidate {:patterns [:only-what-can-start-now :unknown]}
                                             #{} 1/2 :focused)))))

(def feeding-patterns
  [{:consumes #{} :produces #{:link :can-begin :benefit-below}}
   {:consumes #{:link} :produces #{:other}}])

(deftest feeding-frontier
  ;; enabledFrontier excludes 0 because 0 reaches enabled 1. Only 1 adds a
  ;; fact, so can-begin stays absent and predictionOf puts all mass on not-yet-evaluated.
  (let [tokens #{:link}
        reach #{[0 1]}]
    (is (= [1] (choice/enabled-frontier feeding-patterns reach tokens)))
    (is (= [0 0 0 0 1] (choice/law feeding-patterns reach {tokens 1} :focused)))))

(deftest fork-frontier
  ;; Both leaves have a holding guard and reach no enabled occurrence.
  ;; Unit mass on this state gives two contributions of 1/4 to novelty.
  (let [tokens #{:link}
        patterns (conj feeding-patterns {:consumes #{:link} :produces #{:tail}})
        reach #{[0 1] [0 2]}]
    (is (= [1 2] (choice/enabled-frontier patterns reach tokens)))
    (is (= 1/2 (choice/expected-novelty patterns reach {tokens 1})))))

(deftest four-chain-frontier
  ;; Every guard holds: each consumes a held token and produces a fresh one.
  ;; 0, 1 and 2 reach their immediate successors, and 3 reaches nobody.
  (let [patterns [{:consumes #{:a} :produces #{:b :fresh-0}}
                  {:consumes #{:b} :produces #{:c :fresh-1}}
                  {:consumes #{:c} :produces #{:d :fresh-2}}
                  {:consumes #{:d} :produces #{:e}}]]
    (is (= [3] (choice/enabled-frontier patterns (#'choice/containment patterns) #{:a :b :c :d})))))

(deftest reach-query-order
  ;; For 0 the first hit is 1. For 1 both tests miss. Neither guard filters out a row.
  (let [queries (atom [])
        reach (fn [pair]
                (swap! queries conj pair)
                (= [0 1] pair))]
    (is (= [1] (choice/enabled-frontier feeding-patterns reach #{:link})))
    (is (= [[0 0] [0 1] [1 0] [1 1]] @queries))))

(deftest candidate-reading
  ;; SelectionCandidateReading.Example.scores, q, G, picks and exactValues.
  (let [m (menu/build fixture/ledger 100)
        args (assoc inputs :habit [1 1])
        quiet (scored (choice/bounded-run m args))
        observed (scored (choice/bounded-run m (assoc args :observations {"a" [true]})))]
    (is (= [1 2] (mapv :pick (:rows quiet))))
    ;; WholeClickUnnamed.prior supplies b's score without a benefit link.
    (is (= [3/5 3/5] (mapv :q (:rows quiet))))
    (is (= [5/7 3/5] (mapv :q (:rows observed))))
    (is (= [:prior :prior] (mapv #(get-in % [:reading :origin]) (:rows quiet))))
    (is (nil? (get-in quiet [:rows 1 :link])))
    (encloses (get-in quiet [:rows 0 :g]) 77374538524087/100000000000000)
    (encloses (get-in quiet [:rows 1 :g]) 178688192726104/100000000000000)
    (encloses (get-in observed [:rows 0 :g]) 57444228963077/100000000000000)
    (is (= [0 0 0 0 1] (get-in quiet [:rows 1 :law])))
    (is (= [1 [0]] (:alternative observed)))))

;; SelectionMissionScore.Example.readings and SelectionCascadeScores.Example.
(def low {[:capability false :none] 6/7 [:pending false :none] 1/7})
(def high {[:capability false :none] 1/12 [:pending false :none] 11/12})
(def ready {:giraffe [:ready 0 0] :placed-work false :unmet-need false
            :named-later-item false :non-work-placement false})
(def first-policy {:patterns [:only-what-can-start-now] :steps [:ready-gate]})
(def second-policy {:patterns [:only-what-can-start-now] :steps [:ready-gate [:gate :target 2]]})
(def extra-policy {:patterns [:only-what-can-start-now :serves-a-way] :steps [:ready-gate]})
(def ranked {:patterns [:only-what-can-start-now] :steps [:ready-gate [:order :rank]]})
(def pair-menu {:field [{:target 1 :reach 1} {:target 2 :reach 1}]
                :facts {1 ready 2 ready} :rank-keys [1 2]
                :mission-ids ["a" "b"]
                :kinds [[:single false] [:single true]]
                :policies [ranked second-policy]})
(def pair-inputs (assoc inputs :habit [1 1] :store {"a" low "b" high}))
(def placed-menu (assoc-in pair-menu [:facts 1 :placed-work] true))
(def three-menu (assoc placed-menu :policies [first-policy second-policy extra-policy]))
(def three-inputs (assoc pair-inputs :habit [1 1 1]))

(deftest free-zero
  ;; SelectionCascadeTrial.free, freeZero and Example.menu. Each
  ;; policy has an exact zero at every recorded step.
  (let [trial (:record (scored (choice/run three-menu three-inputs)))]
    (is (= [[0 0 0] [0 0 0]] (mapv #(mapv :value (:F %)) (:step trial))))
    (doseq [step (:step trial) f (:F step)]
      (is (= {:lo 0 :hi 0} (select-keys (:engine-interval f) [:lo :hi]))))))

(deftest faithful-keying
  ;; SelectionDecision.Example.k1, k2 and k3. The compiled twins
  ;; in k2 coincide in both pick and policy. k3 separates by pick.
  (let [twin {:patterns [:only-what-can-start-now :serves-a-way]
              :steps [:ready-gate [:gate :placed-work]]}
        built (assoc placed-menu :policies [first-policy twin twin])]
    (doseq [[menu expected] [[three-menu [[1 [0]] [2 [0]] [1 [0 4]]]]
                             [built [[1 [0]] [1 [0 4]] [1 [0 4]]]]
                             [pair-menu [[1 [0]] [2 [0]]]]]]
      (is (= expected (mapv (fn [policy] [(:target (choice/cascade-pick menu policy))
                                         (choice/code policy)]) (:policies menu))))
      (is (expanded/faithful? menu)))
    ;; Same pick and code, but the second policy adds a rank order.
    (is (false? (expanded/faithful? (assoc pair-menu :policies [first-policy ranked]))))))

(deftest decode-keys
  ;; SelectionMissionReading.decode and Example.setKey.
  (is (= [:single "x"] (choice/decode [:single "x"])))
  (is (= [:set ["y" "z"]] (choice/decode [:set ["y" "z"]])))
  (let [ledger {:mission-ids ["a" "b" "c"] :kinds [[:single "x"] :none [:set ["y" "z"]]]}
        {:keys [link reading]} (choice/menu-inputs ledger inputs)
        key (link 3)]
    (is (= ["c" [:set ["y" "z"]]] key))
    (is (not= ["c" [:single ["y" "z"]]] key))
    (is (= {:origin :set :belief choice/uniform :members ["y" "z"]} (reading key)))
    (is (= 3/5 (choice/read-q (reading key))))))

(deftest cascade-trial
  ;; SelectionCascadeTrial.Example.ok3, three, least and samePick.
  (let [result (scored (choice/run three-menu three-inputs))
        rows (:rows result)]
    (is (= [1 2 1] (mapv :pick rows)))
    (is (= [1/7 11/12 1/7] (mapv :q rows)))
    (is (= [1/4 1/4 1/2] (mapv :novelty rows)))
    (encloses (:g (rows 0)) 213282143009812/100000000000000)
    (encloses (:g (rows 1)) 40058756614115/100000000000000)
    (encloses (:g (rows 2)) 188282143009812/100000000000000)
    (is (< (get-in rows [0 :mass :hi]) (get-in rows [2 :mass :lo])))
    (is (< (get-in rows [2 :mass :hi]) (get-in rows [1 :mass :lo])))
    ;; SelectionDecision.Example.oneWins.
    (is (= [2 [0]] (:alternative result)))
    (is (= #{1} (:indices result)))
    (is (nil? (:used result)))
    ;; QTrialRecord.QRunValid checks the stored posterior, which is the action
    ;; mass vector here because every policy has one distinct action.
    (is (= :invalid (:run (engine/check-record
                           (assoc-in (:record result) [:step 0 :posterior 1] 0)))))))

(deftest rank-evidence
  ;; SelectionRankEvidence.Example.rankRead, scores, rankCanLose.
  (let [normal (scored (choice/run pair-menu pair-inputs))
        swapped (scored (choice/run (assoc pair-menu :rank-keys [2 1]) pair-inputs))]
    (is (= [1 2] (mapv :pick (:rows normal))))
    (is (= [2 2] (mapv :pick (:rows swapped))))
    (encloses (get-in normal [:rows 0 :g]) 213282143009812/100000000000000)
    (encloses (get-in normal [:rows 1 :g]) 40058756614115/100000000000000)
    (is (= [2 [0]] (:alternative normal)))))

(deftest twins
  ;; SelectionPolicyConstruction.Example.policies and SelectionDecision.Example.twinsWin.
  (let [twin {:patterns [:only-what-can-start-now :serves-a-way]
              :steps [:ready-gate [:gate :placed-work]]}
        m (assoc placed-menu :policies [first-policy twin twin])
        result (scored (choice/run m three-inputs))]
    (is (= [1 [0 4]] (:alternative result)))
    (is (= #{1 2} (:indices result)))
    (is (= #{[1 [0 4]]} (:tied result)))
    (is (nil? (:used result)))))

(deftest sealed-draw
  ;; SelectionDecision.Example.twoTie, revTie, sealed and picked.
  (let [args (assoc pair-inputs :store {"a" low "b" low})
        reversed (assoc pair-menu :policies [second-policy ranked])]
    (doseq [m [pair-menu reversed]]
      (let [first-draw (scored (choice/run m (assoc args :draw 0)))
            second-draw (scored (choice/run m (assoc args :draw 1/2)))]
        (is (= #{[1 [0]] [2 [0]]} (:tied first-draw) (:tied second-draw)))
        (is (= [[1 [0]] 0] ((juxt :alternative :used) first-draw)))
        (is (= [[2 [0]] 1/2] ((juxt :alternative :used) second-draw))))
      ;; SelectionDecision.drawAt and Draw.Valid.
      (is (= [:draw] (:refusal (scored (choice/run m args)))))
      (is (= [:draw] (:refusal (scored (choice/run m (assoc args :draw 1)))))))
    ;; SelectionDecision.Example.stops, exactly R(1/7) - 1/4.
    (let [stop {:law [1/7 0 6/7 0 0] :preference pref :novelty 1/4}]
      (is (= :stop-epoch (:outcome (scored (choice/run pair-menu (assoc args :stop-g stop)))))))))

(deftest refusal-and-abstention
  ;; SelectionDecision.Example.missing and SelectionDecision.empty.
  (let [result (choice/run pair-menu (assoc pair-inputs :store {"b" high} :promised (constantly true)))]
    (is (= [:missing 0] (:refusal result)))
    (is (= [:unreadable "a"] (get-in result [:rows 0 :reading :refusal])))
    (is (= 1 (get-in result [:rows 0 :pick])))
    (is (nil? (:record result))))
  (is (= {:refusal [:empty-menu] :rows []} (choice/run (assoc pair-menu :policies []) inputs)))
  (is (= {:outcome :abstain-empty-field :rows []} (choice/run {:field [] :policies []} inputs)))
  ;; CascadeCoApplyG.scoreWithKernel refuses positive mass against zero preference.
  (is (= [:refused 0 :inadmissible-risk]
         (:refusal (choice/run pair-menu (assoc pair-inputs :preference [0 0 0 0 1])))))
  (doseq [arg [:stop-g :temperature :habit :draw :focus :relation :preference
               :store :observations :kernel :promised]]
    (is (= [:missing-argument arg] (:refusal (choice/run pair-menu (dissoc pair-inputs arg)))))))

(deftest non-uniform-habit
  ;; SelectionCascadeTrial.taskMass. At temperature 1 the ratio of row 0 to
  ;; row 1 is 10 exp(0.400588 - 2.132822) > 10 exp(-2) > 1 since e² < 8.
  (let [result (scored (choice/run pair-menu (assoc pair-inputs :habit [10 1])))]
    (is (= [1 [0]] (:alternative result)))
    (is (> (get-in result [:rows 0 :mass :lo]) (get-in result [:rows 1 :mass :hi])))
    (is (> (get-in result [:rows 0 :g :lo]) (get-in result [:rows 1 :g :hi])))))

(deftest ending-classes
  ;; R15StrategicTarget.outcomeClass, SelectionGOverCascades.pickEnding,
  ;; SelectionR1.observedClassR1. An unrelated ending merges both branches.
  (let [rel (fn [focus target] (if (= focus target) :associated :useful-elsewhere))
        result (scored (choice/run pair-menu (assoc pair-inputs :relation rel)))]
    (is (= [:related :unrelated] (mapv :ending (:rows result))))
    (is (= [[0 1/7 6/7 0 0] [0 0 1 0 0]] (mapv :law (:rows result))))
    (is (= :stop-the-line (choice/pick-ending 1 rel nil)))
    (is (= :not-yet-evaluated (choice/pick-ending 1 (fn [_ _] [:other 0]) {:target 2})))))

(deftest unresolved-comparisons
  ;; SelectionDecision.eligible and best use reals. At finite precision
  ;; differing inputs in overlapping boxes leave the order uncertified.
  (let [near (assoc pair-inputs :store {"a" low "b" low}
                    :habit [1 100000000000001/100000000000000])]
    (is (= [:unseparated :mass [0 1]] (:refusal (choice/run pair-menu near)))))
  (let [m (menu/menu fixture/pub fixture/named-rs fixture/s 42)
        stop (assoc inputs :stop-g 77374538524087/100000000000000)]
    (is (= [:unseparated :stop-g [0 :stop]]
           (:refusal (scored (choice/bounded-run m stop)))))))

(deftest no-pick
  ;; SelectionCascadeScores.noPick and SelectionBenefitScore.idle.
  (let [m (assoc pair-menu :policies [{:patterns [:only-what-can-start-now]
                                       :steps [[:gate :undetermined]]}])
        result (scored (choice/run m inputs))]
    (is (= :stop-epoch (:outcome result)))
    (is (= [nil :stop-the-line [0 0 0 0 1] 0]
           ((juxt :pick :ending :law :novelty) (first (:rows result)))))))

(deftest explicit-folds-and-ending-order
  ;; SelectionR1.belowMass, SelectionFeasibility.mix and SelectionDecision.best.
  (is (= 1 (choice/below-mass {})))
  (is (= 1/5 (choice/below-mass {[:capability false :none] 1/5
                                [:capability true :none] 3/5
                                [:pending false :none] 1/5})))
  (let [mass [1/2 1/3 1/12 1/12 0]
        expected [1/4 1/6 1/24 13/24 0]]
    (is (= expected (choice/mix 1/2 mass)))
    (is (= expected (choice/mix 1/2 (conj mass 1))))
    (is (= (take 3 expected) (choice/mix 1/2 (take 3 mass)))))
  (let [low {:index 0 :mass {:lo 1/10 :hi 1/5} :mass-inputs [:low]}
        high {:index 1 :mass {:lo 4/5 :hi 9/10} :mass-inputs [:high]}]
    (is (= [high] (choice/best [low high])))
    (is (= [high] (choice/best [high low])))
    (is (thrown? clojure.lang.ArityException (choice/best [])))))

(defn comparison-row [index low high exact]
  {:index index :pick (inc index) :policy first-policy :mass {:lo low :hi high}
   :mass-inputs exact :g {:lo 1 :hi 1}})

(deftest leader-order
  (let [a (comparison-row 8 2/5 3/5 [:exact])
        twin (comparison-row 2 2/5 3/5 [:exact])
        b (comparison-row 4 1/2 7/10 [:other])
        c (comparison-row 1 1/2 4/5 [:third])
        low (comparison-row 0 0 1/10 [:low])]
    (is (= {:refusal [:unseparated :mass [8 4]]} (choice/best [low a twin b c])))
    (is (= [twin a] (choice/best [low twin a])))
    (is (= #{(choice/alternative a)}
           (choice/tied [a (assoc twin :pick (:pick a))])))
    (is (= #{2 8} (choice/group [a (assoc twin :pick (:pick a)) b] (choice/alternative a))))))

(deftest certify-exact-classes
  (let [selection {:reason :action-masses-overlap :masses [::m0 ::m1 ::m2]}
        state {:action selection :policies [[0] [1] [2]] :record {:step [{}]}}
        exact [[1 0 0 0 0] pref 1/4 1]
        rows [{:index 0 :mass-inputs exact :g {:lo 1 :hi 2}}
              {:index 1 :mass-inputs (assoc exact 3 0)}
              {:index 2 :mass-inputs exact :g {:lo 2 :hi 3}}]
        calls (atom [])]
    (with-redefs [action/certify-tie (fn [& args] (swap! calls conj args) {:status :certified})]
      (let [result (#'choice/certify-tie state rows)
            signature [0 (subvec exact 0 3) 1]]
        (is (= [[selection (:policies state) 0 {0 signature 2 signature}]] @calls))
        (is (= {:status :certified :masses (:masses selection)} (:action result)))
        (is (= (:action result) (get-in result [:record :step 0 :engine-action])))))))

(deftest decision-flags
  (let [base (comparison-row 0 1/5 4/5 [:equal])
        rows [(assoc base :pick nil)
              (assoc base :index 1 :g {:lo 2 :hi 2})
              (assoc base :index 8 :g {:lo 1 :hi 3})
              (assoc base :index 2 :g {:lo 0 :hi 1})
              (assoc base :index 4 :g {:lo 1 :hi 3})]
        args {:stop-g 2 :draw nil}]
    (is (= [nil false {:refusal [:unseparated :stop-g [8 :stop]]}
            true {:refusal [:unseparated :stop-g [4 :stop]]}]
           (#'choice/eligibility-flags rows args)))
    (is (= [(nth rows 3)] (#'choice/eligible-rows rows (#'choice/eligibility-flags rows args))))
    (is (= {:refusal [:unseparated :stop-g [8 :stop]]} (choice/decide [1] rows args)))
    (is (= #{2} (:eligible (choice/decide [1] [(nth rows 3)] args))))
    (is (= :abstain-empty-field (:outcome (choice/decide [] rows args))))
    (is (thrown? NullPointerException (choice/decide [] [(dissoc base :g)] args)))))

(deftest draw-order-and-stop-equality
  (let [alternatives #{[1 [0 0]] [2 []] [1 []] [1 [1]] [1 [0]]}]
    (is (= [[1 []] [1 [0]] [1 [0 0]] [1 [1]] [2 []]]
           (mapv (fn [d] (first (choice/draw-at alternatives d))) [0 1/5 2/5 3/5 4/5])))
    (is (= [[1 [0]] nil] (choice/draw-at #{[1 [0]]} 4)))
    (is (= [nil nil nil] (mapv #(choice/draw-at alternatives %) [nil -1/5 1])))
    (is (= -1 (#'choice/alternative-order [1 [0 1]] [1 [0 2]]))))
  (let [law [1 0 0 0 0]
        symbolic {:law law :preference pref :novelty 1/4}
        calls (atom [])
        row {:pick 1 :index 0 :law law :novelty 1/4 :g {:lo 1 :hi 2}}]
    (with-redefs [real/kl (fn [& args] (swap! calls conj args) {:lo 5/4 :hi 9/4})]
      (is (= {:lo 1 :hi 2} (choice/stop-interval symbolic)))
      (is (false? (choice/eligible row {:stop-g symbolic :preference pref})))
      (is (= [[12 law pref] [12 law pref]] @calls)))))

(deftest empty-set-has-no-draw
  ;; SelectionDecision.drawAt uses optional indexing. Nothing is at index 0.
  (is (nil? (choice/draw-at #{} 0)))
  (is (nil? (choice/draw-at #{} 2/3)))
  (is (nil? (choice/draw-at #{} nil))))

(deftest trial-construction-order
  (is (= [:missing-argument :stop-g] (choice/missing-input {})))
  (let [calls (atom [])
        policies [:ok :missing :refused]
        a {:policy :ok}
        b {:policy :missing :reading {:refusal [:bad]}}
        c {:policy :refused :score-refusal :bad}]
    (with-redefs [choice/score-policy (fn [_ _ policy]
                                      (swap! calls conj policy)
                                      (case policy :ok a :missing b :refused c))
                  engine/begin (fn [& _] (swap! calls conj :begin) (throw (AssertionError.)))]
      (is (= {:rows [(assoc a :index 0) (assoc b :index 1) (assoc c :index 2)]
              :refusal [:missing 1]}
             (choice/run {:field [1] :policies policies} inputs)))
      (is (= policies @calls))))
  (let [row {:law [1 0 0 0 0] :novelty 1/4}
        model (choice/trial-model [row row] inputs)]
    (is (= [0 :focused] (first (:states model))))
    (is (= [1 :not-yet-evaluated] (peek (:states model))))
    (is (= [0 0 0 0 0 1 0 0 0 0] (get-in model [:B 1 0])))
    (is (= [1 0 0 0 0 0 0 0 0 0] (:D model))))
  (let [rows [(assoc (comparison-row 0 0 1 []) :link nil)
              (assoc (comparison-row 1 0 1 []) :link [:single "x"])]
        mixed {:kinds [:none [:single "x"]]}
        named-stops (assoc-in rows [1 :g] {:lo 3 :hi 3})]
    (is (= [0 1] (:habit (#'choice/trial-inputs mixed inputs rows))))
    (is (= [1 1] (:habit (#'choice/trial-inputs mixed inputs named-stops))))
    (is (= [{:g {:lo 1 :hi 2} :mass 1/3 :mass-inputs [nil pref nil 1]
             :index 0 :pick 1 :link nil :policy first-policy}]
           (#'choice/scored-rows rows [{:lo 1 :hi 2 :unused 7}] [1/3] inputs)))))

(deftest score-preparation
  (with-redefs-fn {#'choice/containment (constantly #{[0 0]})}
    #(is (= {:score-refusal :cyclic-containment}
            (choice/benefit-score {:patterns [{}] :initial {#{} 1} :ending :focused} pref))))
  (let [m (assoc pair-menu :field [{:target 2} {:target 1}])
        row (choice/score-policy m pair-inputs (assoc first-policy :steps []))]
    (is (= 2 (:pick row)))
    (is (= {:passing 2 :position 2 :gate-position 2} (:gates row)))))
