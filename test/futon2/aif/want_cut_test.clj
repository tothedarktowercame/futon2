(ns futon2.aif.want-cut-test
  "Want refusal, precision and habit controls."
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.affective-level :as affective-level]
            [futon2.aif.full-loop-runtime]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.want-reading-policies :as reading-policies]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.test-support.runner-fixture :as fixture]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)

(use-fixtures
 :each
 (fn [f]
   (debugger/detach!)
   (try
     (binding [runner/*wm-status-reporting?* false]
       (with-redefs [tripwire/observe! (fn [& _])
                     runner/refuse-on-runner-source-drift! (fn [] nil)]
         (f)))
     (finally (debugger/detach!)))))

(defn- refusal [f]
  (try (f) nil
       (catch clojure.lang.ExceptionInfo e (ex-data e))))

(deftest operating-conditions-abstain-and-other-want-refusals-stay-typed
  ;; changed assertion (item 7 step 2b-ii): :trial-store-unavailable added
  ;; changed assertion (item 18): :want-tie-at-minimum added
  (is (= #{:library-tree-dirty :mission-file-uncommitted
           :mission-text-changed-since-selection
           :no-outer-selection
           :duplicate-want-row-text
           :trial-store-unavailable
           :want-tie-at-minimum
           :reading-precision-predecessor-unavailable}
         runner/want-operating-conditions))
  (let [d (refusal #(runner/want-search-config {}))]
    (is (= :want-execution/library-root-missing (:failure-kind d)))
    (is (not (contains? d :outcome)) "a missing root is a defect, not an abstention")))

;; item 18: the tie stop takes run-want-selection's route for a returned
;; refusal and closes :abstained with its map.
(deftest a-tie-at-the-minimum-abstains-carrying-its-map
  (let [stop {:kind :want-tie-at-minimum
                 :tied-cascade-ids ["M#a" "M#b"] :G 0.95 :unrefused 2
                 :test-history-source {:status :absent :reason :no-test-record-source}}
        d (refusal #(#'runner/want-refusal! (:kind stop)
                                             (assoc (dissoc stop :kind) :refusal stop)))]
    (is (= :abstained (:outcome d)))
    (is (not (contains? d :failure-kind)))
    (is (= {:kind :want-execution/want-tie-at-minimum
            :tied-cascade-ids ["M#a" "M#b"] :G 0.95 :unrefused 2
            :test-history-source {:status :absent :reason :no-test-record-source}
            :refusal stop}
           (:want-refusal d)))))

;; ---------------------------------------------------------------------------
;; The beta record names its menu; F is never claimed computed

(def scored-policies
  ;; the shape want-reading-policies/policies returns: no :E and no :F
  [{:cascade-id "M#1" :score {:G -0.4}} {:cascade-id "M#2" :score {:G -0.1}}])

(def ^:private cold
  "The declared cold start: no earlier posterior was ever formed."
  {:status :absent :reason :no-earlier-started-run})

(deftest beta-without-e-or-f-is-a-typed-absence-naming-its-menu
  (let [out (runner/want-selection-precision {} scored-policies)
        beta (:beta out)]
    (is (= :absent (:status beta)))
    ;; R14 part A: no row supplies a habit, so the uniform habit is used and
    ;; only F is missing
    (is (= :missing-f (:reason beta)))
    (is (= [:missing-f] (:missing beta)))
    (is (= runner/want-uniform-habit (:habit beta)))
    (is (= ["M#1" "M#2"] (get-in beta [:menu :policy-ids])))
    (is (re-matches #"[0-9a-f]{64}" (get-in beta [:menu :menu-sha256])))
    (is (= {:not-supplied 2} (:f-statuses beta)) "an absent F is not :computed")
    (is (= runner/want-selection-tie-rule (:selection-order out)))
    (is (not= (get-in beta [:menu :menu-sha256])
              (get-in (runner/want-selection-precision {} (reverse scored-policies))
                      [:beta :menu :menu-sha256]))
        "the menu digest is of the menu in its order")))

(deftest an-f-the-row-does-not-state-as-computed-is-not-used
  (let [rows (mapv #(assoc-in % [:score :E] 0.5) scored-policies)
        unstated (runner/want-selection-precision {} (mapv #(assoc-in % [:score :F] 0.0) rows))]
    (is (= [:missing-f] (get-in unstated [:beta :missing])))
    (is (= {:unstated 2} (get-in unstated [:beta :f-statuses])))))

(defn- with-f [status f]
  (mapv #(cond-> (-> % (assoc-in [:score :E] 0.5) (assoc-in [:score :f-status] status))
           (some? f) (assoc-in [:score :F] f))
        scored-policies))

(deftest f-must-be-what-selection-posterior-admits-for-its-status
  (doseq [[label status f] [["computed, no F" :computed nil]
                            ["computed, NaN" :computed ##NaN]
                            ["computed, infinite" :computed ##Inf]
                            ["computed, not a number" :computed "0.0"]
                            ["zero-support with a value" :zero-support 0.0]
                            ["not-applicable with a value" :not-applicable 0.0]
                            ["a status selection-posterior refuses" :not-supplied nil]]]
    (is (= [:missing-f] (get-in (runner/want-selection-precision {} (with-f status f))
                                [:beta :missing]))
        label))
  (let [opts {:q6/predecessor cold
              :r20/makeup {:precision-iterations 1 :makeup/sha256 "fixture-makeup"}}]
    (doseq [[status f] [[:computed 0.0] [:not-applicable nil]]]
      (is (= :r20-computed (get-in (runner/want-selection-precision opts (with-f status f))
                                   [:beta :status]))
          (str status " is admitted")))))

(deftest the-tie-rule-on-the-record-is-the-order-policies-uses
  ;; sort-policies is the ordering want-reading-policies/policies returns its
  ;; menu in. The comparator here is built from the constant alone: a change
  ;; to sort-key that the constant does not state fails this test.
  (let [{:keys [order refusals]} runner/want-selection-tie-rule
        stated-key (fn [p]
                     (into [(if (contains? (:score p) :refusal) 1 0)]
                           (map (fn [[field dir]]
                                  (assert (= :ascending dir))
                                  (if (= :G field) (get-in p [:score :G] 0) (get p field)))
                                order)))
        menu [{:cascade-id "M#3" :score {:G -0.2}}
              {:cascade-id "M#0" :score {:refusal :no-occurrence}}
              {:cascade-id "M#2" :score {:G -0.2}}
              {:cascade-id "M#1" :score {:G -0.5}}]
        real (#'reading-policies/sort-policies menu)]
    (is (= :last refusals))
    (is (= ["M#1" "M#2" "M#3" "M#0"] (mapv :cascade-id real))
        "lowest G first; equal G by smaller cascade id; the refusal last")
    (is (= (mapv :cascade-id (sort-by stated-key menu)) (mapv :cascade-id real)))))

(deftest beta-with-every-term-computed-names-the-same-menu
  (let [rows (mapv #(-> % (assoc-in [:score :E] 0.5) (assoc-in [:score :F] 0.0)
                        (assoc-in [:score :f-status] :computed))
                   scored-policies)
        out (runner/want-selection-precision
             {:q6/predecessor cold
              :r20/makeup {:precision-iterations 1 :makeup/sha256 "fixture-makeup"}}
             rows)]
    (is (= :r20-computed (get-in out [:beta :status])) (pr-str (:beta out)))
    (is (number? (get-in out [:beta :value])))
    (is (= ["M#1" "M#2"] (get-in out [:beta :menu :policy-ids])))
    (is (= (get-in out [:beta :menu]) (get-in out [:reading-precision-carry :menu])))))

;; ---------------------------------------------------------------------------
;; R14 part A: the want menu states its uniform habit

(def ^:private serving-makeup {:precision-iterations 16 :makeup/sha256 "fixture-makeup"})
(defn- precision [rows]
  (runner/want-selection-precision {:q6/predecessor cold :r20/makeup serving-makeup} rows))
(defn- with-status [rows status] (mapv #(assoc % :f-status status) rows))

(deftest no-habit-no-f-status-is-absent-for-f-only
  (let [beta (:beta (precision scored-policies))]
    (is (= :absent (:status beta)))
    (is (= :missing-f (:reason beta)))
    (is (= [:missing-f] (:missing beta)))
    (is (= {:not-supplied 2} (:f-statuses beta)))
    (is (= {:source :uniform :reason :want-model-has-no-habit-term
            :lean "DarkTower.WarMachine.PrecisionFromObservation.uniform_habit_prior"}
           (:habit beta)))))

(deftest uniform-habit-with-certified-zero-history-computes-the-carried-prior
  ;; the cold case part B will produce; the F status is stubbed on the
  ;; policies here, as choice_facts_readers_test's two-policy click does
  (let [out (precision (with-status scored-policies :not-applicable))
        beta (:beta out)
        prior (:beta-prior (affective-level/carried-valence-prior cold))]
    (println "R14 A test 2: prior" prior "beta" (pr-str (select-keys beta [:value :status :habit])))
    (is (= :r20-computed (:status beta)) (pr-str beta))
    (is (= prior (:value beta)) "a uniform habit and no F term leave beta at the prior")
    (is (= 1.25 prior))
    (is (= 16 (get-in out [:reading-precision-carry :iterations])))
    (is (= :uniform (get-in beta [:habit :source])))))

(deftest bad-case-a-menu-where-only-some-rows-supply-a-habit-is-missing-e
  (let [rows (with-status [(assoc (first scored-policies) :habit 0.5) (second scored-policies)]
               :not-applicable)
        beta (:beta (precision rows))]
    (is (= :absent (:status beta)))
    (is (= :missing-e (:reason beta)))
    (is (= [:missing-e] (:missing beta)))
    (is (= {:source :partly-supplied :rows-without-habit ["M#2"]} (:habit beta)))))

(deftest a-habit-every-row-supplies-is-used-as-supplied
  (let [computed (fn [rows] (-> rows
                                (assoc-in [0 :f] 0.7) (assoc-in [0 :f-status] :computed)
                                (assoc-in [1 :f-status] :not-applicable)))
        supplied (precision (computed [(assoc (first scored-policies) :habit 0.2)
                                       (assoc-in (second scored-policies) [:score :E] 0.8)]))
        uniform (precision (computed (vec scored-policies)))
        b-supplied (get-in supplied [:beta :value])
        b-uniform (get-in uniform [:beta :value])]
    (println "R14 A test 4: supplied" b-supplied "uniform" b-uniform)
    (is (= :r20-computed (get-in supplied [:beta :status])) (pr-str (:beta supplied)))
    (is (= {:source :supplied} (get-in supplied [:beta :habit])))
    (is (= :r20-computed (get-in uniform [:beta :status])))
    (is (= :uniform (get-in uniform [:beta :habit :source])))
    (is (not= b-supplied b-uniform) "the supplied habits are read")))

(deftest bad-case-an-f-with-no-status-stays-unstated-under-the-uniform-habit
  (let [beta (:beta (precision (mapv #(assoc-in % [:score :F] 0.0) scored-policies)))]
    (is (= :absent (:status beta)))
    (is (= [:missing-f] (:missing beta)))
    (is (= {:unstated 2} (:f-statuses beta)))
    (is (= :uniform (get-in beta [:habit :source])))))
