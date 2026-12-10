(ns futon2.aif.selection-walkthrough-test
  "PC-O1: one plain-English line per selection step. Uses the fixtures the
  existing standalone calls use (outer_selection_wiring_test.clj:519,540:
  fixture makeup/observation under menu-fixture/with-fixture-constructor,
  which binds outer-select/*r1-of*)."
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-select-test :as fixtures]
            [futon2.aif.selection-walkthrough :as walkthrough]))

(use-fixtures :each menu-fixture/with-fixture-constructor)

(defn- line-of [lines step]
  (:line (first (filter #(= step (:step %)) lines))))

(defn- select-on-fixtures
  ([] (select-on-fixtures nil))
  ([r1-of]
   (try
     (if r1-of
       (binding [outer-select/*r1-of* r1-of]
         (outer-select/select fixtures/base-makeup fixtures/base-state fixtures/base-observation))
       (outer-select/select fixtures/base-makeup fixtures/base-state fixtures/base-observation))
     (catch clojure.lang.ExceptionInfo e (ex-data e)))))

(deftest successful-selection-gives-sixteen-lines-in-step-order
  ;; (a)
  (let [S (select-on-fixtures)
        lines (walkthrough/lines {:inputs {} :selection S})
        steps (mapv :step lines)]
    (is (= (vec (range 16)) steps) (pr-str steps))
    (is (every? #(and (map? %) (string? (:line %)) (keyword? (:name %))) lines)
        "every line is a {:step :name :line} map with a string line")
    (let [chosen-target (get-in S [:selection :selected :target])
          chosen-g (:G (first (filter #(= chosen-target (:pick %))
                                      (get-in S [:why :classes]))))
          step-14 (line-of lines 14)]
      (is (some? chosen-target) "the fixture selection chose something")
      (is (.contains ^String step-14 chosen-target)
          (str "step 14 names the chosen target: " step-14))
      (is (.contains ^String step-14 (format "G %.4f" (double chosen-g)))
          (str "step 14 carries the same G as S: " step-14)))))

(deftest step-seven-counts-equal-the-selection-counts
  ;; (b): one linked, one :no-benefit-path set aside with its why.
  (let [r1 (fn [target]
             (if (= "M-ready" target)
               ;; :by-benefit is required since 35677af36 (outer-select's
               ;; by-benefit-figures); shape as trial-outcome-test's r1-result.
               {:status :linked :below 1 :benefits ["B-fixture"]
                :by-benefit [{:benefit "B-fixture" :below 1}]
                :log-hash "fixture" :calibration #{:placeholder}}
               {:status :unlinked :why "no benefit path reaches this mission"}))
        S (select-on-fixtures r1)
        lines (walkthrough/lines {:inputs {} :selection S})
        step-7 (line-of lines 7)
        linked (count (:outer-score/admitted S))
        set-aside (count (filter #(= :no-benefit-path (:reason %))
                                 (:outer-score/excluded S)))]
    (is (= 1 linked))
    (is (= 1 set-aside))
    (is (.contains ^String step-7 (str linked " linked to a benefit")) (pr-str step-7))
    (is (.contains ^String step-7 (str set-aside " set aside :no-benefit-path")) (pr-str step-7))
    (is (.contains ^String step-7 "no benefit path reaches this mission")
        "the first three set-aside targets carry their :why")))

(deftest refusals-give-the-steps-that-ran-and-name-the-kind
  ;; (c): a real fixture refusal (r1 refuses the whole field) gives
  ;; steps 0–4 plus a final refusal line; an evidence-bearing refusal
  ;; (built from the fixture selection's evidence) also names its kind,
  ;; and no line claims a choice.
  (let [r1 (fn [_] {:status :refused :reason "fixture r1 refusal"})
        S (select-on-fixtures r1)
        lines (walkthrough/lines {:inputs {} :selection S})]
    (is (= :r1-refused (:kind S)))
    (is (= [0 1 2 3 4 :refusal] (mapv :step lines)) (pr-str (mapv :step lines)))
    (is (.contains ^String (line-of lines :refusal) ":r1-refused"))
    (is (not (some #(.contains ^String (:line %) "chose ") lines))
        "no line claims a choice"))
  (let [success (select-on-fixtures)
        evidence (-> success
                     (assoc :outcome {:status :refused :kind :pick-not-below-abstention})
                     (update :why dissoc :decision))
        refusal {:kind :pick-not-below-abstention
                 :G 3.0 :abstention-G 2.0
                 :selection-evidence evidence}
        lines (walkthrough/lines {:inputs {} :selection refusal})]
    (is (.contains ^String (line-of lines :refusal) ":pick-not-below-abstention"))
    (is (some #(= 14 (:step %)) lines) "the steps that ran are still reported")
    (is (.contains ^String (line-of lines 14) "not retained"))
    (is (not (some #(.contains ^String (:line %) "chose ") lines)))))

(deftest absent-evidence-prints-not-retained-never-zero-or-nil
  ;; (d): cascade scores removed from a successful selection.
  (let [S (dissoc (select-on-fixtures) :cascade-scores)
        lines (walkthrough/lines {:inputs {} :selection S})
        step-12 (line-of lines 12)]
    (is (every? string? (map :line lines)) "no line is nil")
    (is (.contains ^String step-12 "not retained (scoring") (pr-str step-12))
    (is (not (.contains ^String step-12 "0 cascades scored"))
        "the absent count is not printed as 0")))

(deftest r1-unavailable-refusal-does-not-throw
  ;; (e)
  (let [S {:status :refused :kind :r1-unavailable
           :reason "futon3c.cascade.live-r1/item-r1 is not resolvable"}
        lines (walkthrough/lines {:inputs {} :selection S})]
    (is (vector? lines))
    (is (= [0 1 2 3 4 :refusal] (mapv :step lines)) (pr-str (mapv :step lines)))
    (is (.contains ^String (line-of lines :refusal) ":r1-unavailable"))))
