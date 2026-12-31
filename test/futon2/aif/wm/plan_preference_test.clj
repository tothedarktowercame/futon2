(ns futon2.aif.wm.plan-preference-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]
            [futon2.aif.wm.plan-observation :as observation]
            [futon2.aif.wm.plan-preference :as preference]))

(defn- unit-outcomes []
  ;; Partial Unit Unit has 2 × 2 × 3 × 2 values. The full product
  ;; includes even the verdict combinations with zero likelihood.
  (let [options [nil :fits :does-not :could-not-say]]
    (for [start [#{} #{:unit}]
          squares [#{} #{:unit}]
          joinings [#{} #{:unit}]
          phase [:building :just-handed :done]
          last [nil :unit]
          fit options
          review options]
      {:snapshot [start {:squares squares :joinings joinings :phase phase :last last}]
       :fit fit :review review})))

(defn- visible [{:keys [start partial]} fit review]
  {:snapshot [start partial] :fit fit :review review})

(deftest wanted-fact-values
  (let [wanted #{:unit}
        outcomes (unit-outcomes)
        absent (observation/observation #{} observation/partial-start nil nil)
        present (observation/observation wanted observation/partial-start nil nil)
        canonical (preference/canonical-plan wanted outcomes)]
    (testing "WantedFact.total, CascadeBuildPlanPreference.lean:59"
      (is (= 768 (count canonical)))
      (is (= 1536 (reduce + (map #(preference/plan-preference wanted %) outcomes)))))
    (testing "WantedFact.values, strictly_preferred and canonical, lines 73–85"
      (is (= 1/1536 (canonical absent)))
      (is (= 1/512 (canonical present)))
      (is (< (canonical absent) (canonical present)))
      (is (= 1 (reduce + (vals canonical))))
      (is (= 1/1536 (canonical (assoc absent :fit :fits :review :does-not)))))))

(deftest finish-visibility
  (let [wanted #{:unit}
        canonical (preference/canonical-plan wanted (unit-outcomes))
        a {:start #{} :finish #{} :partial observation/partial-start}
        b (assoc a :finish wanted)]
    (testing "WantedFact.final_finish_invisible, line 89"
      (is (= (canonical (visible a :fits :could-not-say))
             (canonical (visible b :fits :could-not-say)))))
    (testing "WantedFact.distinct_finishes, line 97"
      (is (not= (:finish a) (:finish b)))
      (is (= 1/1536 (canonical (visible a nil nil)) (canonical (visible b nil nil)))))
    (testing "LifecyclePlanBoundary.nextStart, line 72"
      (is (= 1/512 (canonical (visible (assoc b :start (:finish b)) nil nil)))))))

(deftest each-wanted-fact
  ;; factWeight, weight_lt, complete_max, irrelevant and further.
  (let [wanted #{:a :b}
        outcome (observation/observation #{:a} observation/partial-start nil nil)
        complete (assoc-in outcome [:snapshot 0] #{:a :b :extra})]
    (is (= 3 (preference/fact-base)))
    (is (= 1 (preference/fact-weight wanted #{})))
    (is (= 3 (preference/plan-preference wanted outcome)))
    (is (= 9 (preference/plan-preference wanted complete)))
    (is (= 9 (preference/fact-weight wanted wanted)))
    (is (= 1 (preference/plan-preference #{} outcome)))
    (with-redefs [provisional/settings (assoc-in provisional/settings [:plan-preference :base] 5/2)]
      (is (= 5/2 (preference/plan-preference wanted outcome)))
      (is (= 25/4 (preference/plan-preference wanted complete)))
      (is (= {outcome 2/7 complete 5/7}
             (preference/canonical-plan wanted [outcome complete]))))))

(defn- wants [text]
  (preference/wanted-set (p1/read-hole-table {:path "fixture.md" :text text})
                         (.getBytes ^String text "UTF-8")))

(deftest unstated-rows-refuse
  (let [text (str "## Breadcrumbs\n"
                  "### Breadcrumb A — untyped — one\nResolver: operator\nScope: in scope\n"
                  "### Breadcrumb B — untyped — two\nResolver: operator\nScope: set aside\n"
                  "### Breadcrumb C — untyped — three\nResolver: operator\nScope: in scope\n")
        result (wants text)
        outcome (observation/observation #{} observation/partial-start nil nil)]
    (is (= {:status :refused :reason :want-unstated :rows ["A" "C"]} result))
    (is (= result (preference/plan-preference result outcome)))
    (is (= result (preference/canonical-plan result [outcome])))))

(deftest in-scope-statement-spans
  (let [prefix (str "## Breadcrumbs\n"
                    "### Breadcrumb A — typed — one\nResolver: operator\nScope: in scope\nStatement: ")
        middle (str "### Breadcrumb B — typed — two\nResolver: operator\nScope: set aside\nStatement: ignored\n"
                    "### Breadcrumb C — filled — three\nResolver: operator\nScope: in scope\nStatement: ")
        text (str prefix "λ\n" middle "λ\n")
        a (alength (.getBytes prefix "UTF-8"))
        c (alength (.getBytes (str prefix "λ\n" middle) "UTF-8"))]
    (is (= #{[a (+ a 2)] [c (+ c 2)]} (wants text)))
    (is (= #{} (wants (str "## Breadcrumbs\n"
                           "### Breadcrumb B — untyped — two\nResolver: operator\nScope: set aside\n"))))
    (is (= :missing-breadcrumbs (:reason (wants "No table"))))))

(deftest plan-weight-refusals
  (let [outcome (observation/observation #{} observation/partial-start nil nil)
        refusal {:status :refused :reason :invalid-plan-weights}]
    (doseq [base [nil -1 0 1 1/2 3.0 "3"]]
      (with-redefs [provisional/settings (assoc provisional/settings :plan-preference {:base base})]
        (is (= refusal (preference/plan-preference #{:unit} outcome)))
        (is (= refusal (preference/canonical-plan #{:unit} [outcome])))))
    (is (= {:status :refused :reason :zero-total} (preference/canonical-plan #{:unit} [])))))
