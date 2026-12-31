(ns futon2.aif.wm.lifecycle-hole-choice-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.action :as action]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.efe :as efe]
            [futon2.aif.generic.transcendental :as trans]
            [futon2.aif.wm.lifecycle-hole-candidates :as candidates]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-count-replay-test :as replay-test]
            [futon2.aif.wm.lifecycle-hole-counts :as counts]
            [futon2.aif.wm.lifecycle-hole-counts-test :as counts-test]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as examples]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]
            [futon2.aif.wm.lifecycle-write-back-test :as copies]))

(defn fixture [claims]
  (let [path "fixture.md"
        text (reduce-kv (fn [body id value]
                          (if (and (ratio? value) (< 0 value 1))
                            (str/replace-first body
                                               (re-pattern (str "(?s)(### Breadcrumb " id " — .*?Belief: )1/2"))
                                               (str "$1" value))
                            body))
                        (examples/post-text) claims)
        table (choice/read-before path text)
        pin {:reading (:reading table)
             :owner {:one "A1" :two "A2" :three "A3" :four "A4" :five "A5" :nine "A9"}}]
    {:pin pin :post table}))

(defn columns [table]
  (:columns (choice/replay table nil)))

(def readings {"A4" 3/4 "A9" 1/4})
(def habit {#{:four} 1 #{:nine} 1})
(def equal (assoc habit #{} 1))

(deftest model-laws-and-ownership
  (let [{:keys [post pin]} (fixture readings)
        model #(choice/model post pin habit % (columns post))
        four (model #{:four})
        nine (model #{:nine})
        returning (model #{})
        aliases (assoc pin :owner (constantly "A4"))]
    (is (= 12 (count (set (:observations provisional/settings)))))
    (is (= ["A4" "A9" nil] (mapv :hole [four nine returning])))
    (doseq [[m law] [[four [4/23 3/46 1/92]]
                     [nine [3/46 4/23 1/92]]
                     [returning [1/92 1/92 21/92]]]]
      (is (= (mapcat #(repeat 4 %) law) (:predicted m)))
      (is (= 1 (reduce + (:predicted m)))))
    (is (not= (:predicted four) (:predicted nine)))
    (is (= four (choice/model post aliases habit #{:nine} (columns post))))
    (is (nil? (model #{:four :nine})))
    (is (nil? (model #{:one})))
    (is (nil? (choice/model post pin {#{:four} 0} #{:four} (columns post))))
    (is (nil? (choice/risk (:fuel provisional/settings) (model #{:four :nine}))))
    (is (nil? (choice/weight (:fuel provisional/settings) (:beta provisional/settings) habit #{:four :nine} nil)))))

(defn bounds [interval]
  (select-keys interval [:lo :hi]))

(defn score [risk novelty]
  {:lo (- (:lo risk) novelty) :hi (- (:hi risk) novelty)})

(deftest risks-match-the-lean-formulas
  (let [{:keys [post pin]} (fixture readings)
        {:keys [models risks]} (choice/choice post pin equal (columns post))
        four (risks #{:four}) nine (risks #{:nine}) returning (risks #{})]
    ;; LifecycleHoleStartRisk.values. Each pair of costs divides
    ;; the same forecast by the low or the halved preference.
    (doseq [[unit terms] [[#{:four} [[8/23 33/46] [8/23 33/23] [3/23 99/46] [3/23 99/23]
                                    [1/46 33/184] [1/46 33/92]]]
                          [#{:nine} [[3/23 99/368] [3/23 99/184] [8/23 132/23] [8/23 264/23]
                                    [1/46 33/184] [1/46 33/92]]]
                          [#{} [[1/46 33/736] [1/46 33/368] [1/46 33/92] [1/46 33/46]
                                [21/46 693/184] [21/46 693/92]]]]]
      (let [expected (counts-test/log-sum terms)
            direct (choice/risk (:fuel provisional/settings) (models unit))]
        (is (<= (:lo direct) (:lo expected) (:hi expected) (:hi direct)))
        (is (= (score direct 11/23) (bounds (risks unit))))
        (is (< (- (:hi direct) (:lo direct)) 1/1000000000000000000))))
    (is (< (:hi four) (:lo nine) (:hi nine) (:lo returning)))
    (let [gap (trans/add-interval nine (trans/negate-interval four))
          expected (counts-test/log-sum [[10/23 8]])]
      (is (<= (:lo gap) (:lo expected) (:hi expected) (:hi gap))))))

(deftest attempt-and-return-read-the-settings-cost-mass
  (let [{:keys [post pin]} (fixture readings)
        mass {:low 1/2 :medium 1/4 :high 1/8 :over-budget 1/8}]
    (with-redefs [provisional/settings (assoc provisional/settings :cost-mass mass)]
      (let [models (:models (choice/choice post pin equal (columns post)))]
        (is (= [31/92 4/23 17/184 17/184] (take 4 (:predicted (models #{:four})))))
        (is (= [41/92 21/92 11/92 11/92] (take-last 4 (:predicted (models #{})))))))))

(deftest preference-cell-changes-the-risk
  (let [{:keys [post pin]} (fixture readings)
        unit #{:four}
        before (get-in (choice/choice post pin equal (columns post)) [:risks unit])]
    (with-redefs [provisional/settings (assoc-in provisional/settings [:preference :pass-weight] 1)]
      (let [result (choice/mission-step post pin equal (columns post))
            after (get-in result [:risks unit])
            direct (choice/risk (:fuel provisional/settings) (get-in result [:models unit]))]
        (is (< (:hi before) (:lo after)))
        (is (= (score direct 11/23) (bounds after)))))))

(deftest choice-examples
  ;; The supplied weight of three exceeds exp(10/23 * log(8)).
  (doseq [[label claims handed winner]
          [["chosen" readings equal #{:four}]
           ["swapped" {"A4" 1/4 "A9" 3/4} equal #{:nine}]
           ["biased" readings (assoc equal #{:nine} 3) #{:nine}]
           ["excluded" readings (assoc equal #{:nine} 0) #{:four}]
           ["return" readings {#{} 1} #{}]]]
    (testing label
      (let [{:keys [post pin]} (fixture claims)
            result (choice/choice post pin handed (columns post))]
        (is (= :selected (:status result)))
        (is (not-any? #(contains? result %) [:tied :tie-rule]))
        (is (= winner (:unit result)))
        (is (= (if (empty? winner) :return :attempt) (:action result)))
        (is (= [1 1] (:beta-bracket result)))
        (when (zero? (get handed #{:nine} 1))
          (is (= {:lo 0 :hi 0} (get-in result [:masses #{:nine}])))
          (is (nil? (get-in result [:models #{:nine}]))))
        (when (= label "biased")
          (let [w #(choice/weight (:fuel provisional/settings) (:beta provisional/settings) handed % (get-in result [:risks %]))]
            (is (< (:hi (w #{:four})) (:lo (w #{:nine}))))))))))

(defn tied-text []
  (str/replace (examples/post-text) #"(?s)(### Breadcrumb A[49] — .*?Belief: )1/2" "$13/4"))

(defn swapped-text []
  (str/replace-first (tied-text)
                     #"(?s)(### Breadcrumb A4 — .*?)(### Breadcrumb A5 — .*?)(### Breadcrumb A9 — .*?)(?=### The first choice)"
                     "$3$2$1"))

(deftest tied-attempts-are-both-maximal
  (doseq [[text winner] [[(tied-text) #{:four}] [(swapped-text) #{:nine}]]]
    (copies/with-copy text
      (fn [path]
        (let [table (choice/read-before path text)
              result (choice/choice table (examples/pin-for path) equal (columns table))
              active (:trial result)
              units (get-in active [:model :actions])]
          (is (= :selected (:status result)))
          (is (= :attempt (:action result)))
          (is (= winner (:unit result) (:unit (::choice/source (meta result)))))
          (is (= :file-order (:tie-rule result)))
          (is (= :equal-columns (:witness result) (:tie-certificate result)))
          (is (= :indeterminate (get-in active [:engine-selection :status])))
          (is (= (get-in active [:engine-selection :candidates]) (get-in active [:action :actions])))
          (is (= #{#{:four} #{:nine}} (set (:tied result))))
          (is (= (mapv units (get-in active [:action :actions])) (:tied result)))
          (is (= (zipmap units (:G active)) (:risks result)))
          (is (= (zipmap units (get-in active [:action :masses])) (:masses result)))
          (is (< (get-in result [:masses #{} :hi]) (get-in result [:masses #{:four} :lo]))))))))

(deftest direct-risk-at-zero
  ;; LifecycleHoleChoice.atZero, attemptG and returnG, before any floor.
  ;; G(0) = log(1/(1/66)) for mismatch at high cost.
  (let [fuel (:fuel provisional/settings)
        point (fn [index] {:predicted (assoc (vec (repeat 12 0)) index 1)})
        attempt (choice/risk fuel (point 6))
        returning (choice/risk fuel (point 8))]
    (doseq [[actual argument] [[attempt 66] [returning 33/2]]]
      (let [expected (counts-test/log-sum [[1 argument]])]
        (is (<= (:lo actual) (:lo expected) (:hi expected) (:hi actual)))))
    (is (< (:hi returning) (:lo attempt)))))

(deftest attempt-precedes-return-only-on-a-certified-tie
  (let [{:keys [post pin]} (fixture readings)
        units [#{} #{:four}]
        handed (zipmap units [1 1])
        result (choice/choice post pin handed (columns post))
        certificate (action/select-action (vec (repeat 2 {:lo 1/2 :hi 1/2})))
        projected (#'choice/decision post (:models result) units certificate)]
    (is (= #{:four} (:unit result)))
    (is (not-any? #(contains? result %) [:tied :tie-rule]))
    (is (= :exact-equal-masses (:witness certificate)))
    (is (= #{:four} (:unit projected)))
    (is (= units (:tied projected)))
    (is (= :file-order (:tie-rule projected)))))

(deftest invalid-and-degenerate-beliefs-refuse-the-candidate
  (doseq [[q reason] [[0 :degenerate-hole-belief] [1 :degenerate-hole-belief]
                      [-1/4 :invalid-hole-belief] [5/4 :invalid-hole-belief]
                      [0.5 :invalid-hole-belief]]]
    (let [{:keys [post pin]} (fixture {})
          post (assoc-in post [:holes 3 :belief] q)
          refusal {:status :refused :reason reason :hole-id "A4"}]
      (is (= refusal (choice/model post pin habit #{:four} nil)))
      (is (= {:status :refused :reason :unmodelled-candidate :refused {#{:four} refusal}}
             (choice/choice post pin habit (dissoc (replay-test/expected-seeds) #{"A4"})))))))

(deftest written-belief-is-the-only-claim
  (let [{:keys [post pin]} (fixture {})
        unit #{:four}
        model (choice/model post pin habit unit (columns post))
        absent (update-in post [:holes 3] dissoc :belief)
        refusal {:status :refused :reason :no-hole-belief :hole-id "A4"}]
    (is (= 1/2 (get-in post [:holes 3 :belief])))
    (is (= (mapcat #(repeat 4 %) [11/92 11/92 1/92]) (:predicted model)))
    (is (= refusal (choice/model absent pin habit unit (columns post))))
    (is (= {unit refusal} (:refused (choice/choice absent pin equal (columns post)))))
    (is (nil? (choice/risk (:fuel provisional/settings) refusal)))))

(deftest live-workable-rows-use-their-own-beliefs
  (doseq [mission ["apparatus" "bookkeeping"]
          :let [table (let [path (str "/home/joe/code/futon0/holes/missions/M-mission-" mission ".md")]
                         (choice/read-before path (slurp path :encoding "UTF-8")))]
          :when (= :ok (:status table))
          row (:holes table)
          :when (candidates/workable? (:holes table) row)]
    (let [model (choice/attempt row (get (columns table) #{(:id row)}))]
      (cond
        (nil? (:belief row)) (is (= :no-hole-belief (:reason model)))
        (#{0 1} (:belief row)) (is (= :degenerate-hole-belief (:reason model)))
        :else
        (let [{:keys [start-strength start-floor cost-mass observations]} provisional/settings
              low (get (zipmap observations (:predicted model)) [:passing-witness :low])]
          (is (= (/ (+ (* start-strength (:belief row) (:low cost-mass)) start-floor)
                    (+ start-strength (* 12 start-floor)))
                 low)))))))

(deftest replayed-forecast-and-risk
  (let [text (replay-test/under "A4" (replay-test/passing-line :medium))
        table (choice/read-before "fixture.md" text)
        pin {:reading (:reading table) :owner {:four "A4" :nine "A9"}}
        seed (replay-test/expected-seeds)
        learned (columns table)
        old (choice/choice table pin equal seed)
        new (choice/choice table pin equal learned)
        unit #{:four}
        column (get learned #{"A4"})
        prediction (counts/column-forecast column)]
    (is (= 25/2 (reduce + column)))
    (is (= 6/25 (prediction 1)))
    (is (= prediction (get-in new [:models unit :predicted])))
    (is (= (score (choice/risk (:fuel provisional/settings) {:predicted prediction}) 11/25)
           (bounds (get-in new [:risks unit]))))
    (is (not= (get-in old [:risks unit]) (get-in new [:risks unit])))
    (is (= (dissoc (:models old) unit) (dissoc (:models new) unit)))
    (is (= (dissoc (:risks old) unit) (dissoc (:risks new) unit)))
    (is (= learned (:columns new) (:columns (::choice/source (meta new)))))
    (doseq [missing [#{} #{"A4"}]]
      (is (= :no-replayed-column
             (:reason (choice/mission-step table pin equal (dissoc learned missing))))))))

(deftest product-trial-laws
  (doseq [[text terms] [[(examples/example-text) {#{:four} 11/23 #{:nine} 11/23 #{} 11/23}]
                        [(replay-test/under "A4" (replay-test/passing-line :low))
                         {#{:four} 11/25 #{:nine} 11/23 #{} 11/23}]]]
    (let [table (choice/read-before "fixture.md" text)
          pin {:reading (:reading table) :owner {:four "A4" :nine "A9"}}
          result (choice/choice table pin equal (columns table))
          {:keys [states observations actions A B D novelty] :as model} (get-in result [:trial :model])
          fuel (:fuel provisional/settings)]
      (is (= (vec (for [unit actions cell observations] [unit cell])) states))
      (is (= 36 (count states)))
      (is (= 12 (count novelty)))
      (is (= (mapv (fn [[unit cell]]
                     (if (empty? unit)
                       (get (zipmap observations (get-in result [:models #{} :predicted])) cell)
                       0))
                   states)
             D))
      (doseq [[i unit] (map-indexed vector actions)]
        (let [policy [i]
              forecast (get-in result [:models unit :predicted])
              risk (choice/risk fuel (get-in result [:models unit]))
              column (get (:columns result) (if (empty? unit) #{} #{(get-in result [:models unit :hole])}))
              total (reduce + column)
              term (terms unit)
              expected (vec (mapcat #(if (= % unit) forecast (repeat 12 0)) actions))]
          (is (= (repeat 36 expected) (B i)))
          (is (= forecast (belief/predicted-outcomes model policy 1)))
          (is (= (bounds risk) (bounds (efe/step-risk fuel model policy 1 (provisional/preference)))))
          (is (= {:lo 0 :hi 0} (bounds (efe/step-ambiguity fuel model policy 1))))
          (is (= term (/ 11 (* 2 total)) (:lo (efe/novelty-step model policy 1))))
          (is (= (score risk term) (bounds (get-in result [:risks unit]))))
          (doseq [j (range 12)
                  :let [state (+ (* 12 i) j)
                        value (/ (- (/ 1 (column j)) (/ 1 total)) 2)]]
            (is (= (assoc (vec (repeat 12 0)) j 1) (A state)))
            (is (every? #(= value (% state)) novelty))))))))

(deftest totals-break-an-equal-forecast
  (let [table (choice/read-before "fixture.md" (tied-text))
        pin {:reading (:reading table) :owner {:four "A4" :nine "A9"}}
        seed (columns table)
        scaled (update seed #{"A4"} #(mapv (partial * 2) %))
        result (choice/choice table pin equal scaled)
        four (get-in result [:risks #{:four}])
        nine (get-in result [:risks #{:nine}])]
    (is (= (get-in result [:models #{:four} :predicted]) (get-in result [:models #{:nine} :predicted])))
    (is (< (:hi nine) (:lo four) (:hi four) (get-in result [:risks #{} :lo])))
    (is (= #{:nine} (:unit result)))
    (is (nil? (:tie-certificate result)))
    ;; Make the total gap smaller than the engine's enclosure width.
    (let [near (update seed #{"A4"} #(mapv (partial * (+ 1 1/1000000000000000000000000000000)) %))
          result (choice/choice table pin equal near)]
      (is (= :indeterminate (:status result)))
      (is (nil? (:tie-certificate result))))))

(deftest close-scores-respect-the-engine
  (let [table (choice/read-before "fixture.md" (tied-text))
        pin {:reading (:reading table) :owner {:four "A4" :nine "A9"}}
        epsilon 1/1000000000000000000000000000000
        near (-> (columns table) (update-in [#{"A4"} 0] + epsilon)
                 (update-in [#{"A4"} 1] - epsilon))
        result (choice/choice table pin equal near)]
    (is (not= (get-in result [:models #{:four} :predicted]) (get-in result [:models #{:nine} :predicted])))
    (is (= :indeterminate (:status result) (get-in result [:trial :action :status])))
    (is (= :action-masses-overlap (:reason result)))
    (is (nil? (:tie-certificate result)))))

(deftest novelty-reverses-risk-order
  ;; Keep the risk gap below the novelty gap. For each verdict, the
  ;; four cells have p = (10 × verdict mass / 4 + 1/8)/(10 + 3/2).
  ;; Doubling A4 counts leaves p unchanged. Sum p log(p × (33/2) / weight) over the
  ;; cells. At 4/5 the second risk is already lower, so use 7/10.
  (let [{:keys [post pin]} (fixture {"A4" 3/4 "A9" 7/10})
        seed (columns post)
        result (choice/choice post pin equal (update seed #{"A4"} #(mapv (partial * 2) %)))
        risk #(choice/risk (:fuel provisional/settings) (get-in result [:models %]))
        g (:risks result)]
    (is (< (:hi (risk #{:four})) (:lo (risk #{:nine}))))
    (is (< (:hi (g #{:nine})) (:lo (g #{:four})) (:hi (g #{:four})) (:lo (g #{}))))
    (is (= #{:nine} (:unit result)))))
