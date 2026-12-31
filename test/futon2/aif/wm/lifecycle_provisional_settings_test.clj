(ns futon2.aif.wm.lifecycle-provisional-settings-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]
            [futon2.aif.wm.plan-habit :as habit]))

(deftest head-presence
  (is (= {:reason "HEAD is present when the file has a HEAD section heading or a HEAD verdict line."
          :sources [:head-heading? :head-verdict?]}
         (:with-head provisional/settings))))

(deftest plan-matches-b2d
  (let [project (edn/read-string (slurp "holes/labs/wm-contract/wm-defproject.clj"))
        rows (some #(get-in % [:packets :rows]) project)
        row (some #(when (= :B2d (:id %)) %) rows)
        source (:provisional row)
        plan (:plan provisional/settings)
        reader {:fits 1/3 :does-not 1/3 :could-not-say 1/3}]
    (is (nil? (provisional/plan-settings-error plan)))
    (is (= "uniform over the three verdict values" (:readers source)))
    ;; B2d predates the separate stop ruling.
    (is (= (get source :stop-bound 1/8) (:stop-bound plan)))
    (is (= (assoc (select-keys source [:beta2-prior :delta-beta :T2 :T1 :leak])
                  :plan-fuel (:T2 source)
                  :readers {:fit reader :review reader})
           (dissoc plan :stop-bound)))))

(deftest plan-bounds-and-required-keys
  (let [plan (:plan provisional/settings)]
    (is (nil? (provisional/plan-settings-error (assoc plan :T2 1 :leak 0))))
    (doseq [k (keys plan)]
      (is (= :invalid-plan-settings (provisional/plan-settings-error (dissoc plan k)))))
    (doseq [[path value] [[[:T2] 0] [[:T1] -1] [[:T2] 3/2] [[:T1] 1.0]
                          [[:plan-fuel] 0] [[:plan-fuel] -1] [[:plan-fuel] 1/2] [[:plan-fuel] 2.0]
                          [[:stop-bound] 0] [[:stop-bound] 1] [[:stop-bound] 1.5]
                          [[:stop-bound] -1/8] [[:stop-bound] 9/8] [[:stop-bound] 0.125]
                          [[:beta2-prior] 0] [[:beta2-prior] 1.0]
                          [[:delta-beta] -1/1000] [[:delta-beta] 0]
                          [[:leak] -1/10] [[:leak] 1] [[:leak] 0.1]
                          [[:readers] (dissoc (:readers plan) :fit)]
                          [[:readers :review :fits] 0.5]]]
      (is (= :invalid-plan-settings
             (provisional/plan-settings-error (assoc-in plan path value))) (str path value)))))

(deftest reader-cells-must-be-positive-and-normalized
  (let [plan (:plan provisional/settings)]
    (doseq [kind [:fit :review]]
      (let [path [:readers kind]
            reader (get-in plan path)]
        (doseq [verdict (keys reader)]
          (let [other (first (remove #{verdict} (keys reader)))
                changed (assoc-in (assoc-in plan (conj path verdict) 0)
                                  (conj path other) 2/3)]
            (is (= :impossible-reader-cell (provisional/plan-settings-error changed)))))
        (doseq [invalid [(dissoc reader :fits) (assoc reader :unknown 1/3)
                         (assoc reader :fits -1/3 :does-not 1)
                         (assoc reader :fits 1/2)]]
          (is (= :invalid-reader (provisional/plan-settings-error (assoc-in plan path invalid)))))))))

(deftest uniform-base-habit-before-masking
  (let [square [:add-square :unit]
        hand [:hand-over]
        menu (habit/policies #{:unit} #{} 2)
        good (fn [s j] (and (#{#{} #{:unit}} s) (empty? j)))
        e0 (provisional/uniform-e0 menu)]
    (is (= {[square square] 1/4 [square hand] 1/4 [hand square] 1/4 [hand hand] 1/4} e0))
    (is (= {[square square] 0 [square hand] 1/4 [hand square] 0 [hand hand] 1/4}
           (habit/build-habit #{:unit} #{} 2 good e0)))
    (is (= {:status :refused :reason :no-policies} (provisional/uniform-e0 [])))))

(deftest verdict-and-cost-orders
  ;; provisionalPreference, positive, verdictOrder, costOrder, crossTie,
  ;; totalWeight, prefSum and prefPos.
  (let [cells (:observations provisional/settings)
        weights (provisional/preference-weights cells)
        w (zipmap cells weights)
        pref (provisional/preference)]
    (is (= [4 4 2 2 1/2 1/2 1/4 1/4 1 1 1/2 1/2] weights))
    (is (= 33/2 (reduce + weights)))
    (is (= 1 (reduce + pref)))
    (is (every? pos? (concat weights pref)))
    (is (= (mapv #(/ % 33/2) weights) pref))
    (doseq [cost [:low :medium :high :over-budget]]
      (is (< (w [:recorded-mismatch cost]) (w [nil cost]) (w [:passing-witness cost]))))
    (doseq [verdict [:passing-witness :recorded-mismatch nil]]
      (is (= (w [verdict :low]) (w [verdict :medium])))
      (is (= (w [verdict :high]) (w [verdict :over-budget])))
      (is (< (w [verdict :high]) (w [verdict :low]))))
    (is (= 1/2 (w [:recorded-mismatch :low]) (w [nil :high])))))

(deftest settings-match-the-choice-trial
  (let [{:keys [observations preference beta fuel delta-beta]} provisional/settings]
    (is (= (for [verdict [:passing-witness :recorded-mismatch nil]
                 cost [:low :medium :high :over-budget]]
             [verdict cost])
           observations))
    (is (= {:pass-weight 4 :failed-weight 1/2 :expensive-factor 1/2} preference))
    (is (= {:low 1/4 :medium 1/4 :high 1/4 :over-budget 1/4} (:cost-mass provisional/settings)))
    (is (= [10 1/8] ((juxt :start-strength :start-floor) provisional/settings)))
    (is (= [1 20 1/4096] [beta fuel delta-beta]))))

(deftest cost-mass-must-be-positive-and-normalized
  (let [mass (:cost-mass provisional/settings)]
    (is (nil? (provisional/cost-mass-error mass)))
    (doseq [bucket (keys mass)]
      (is (= :impossible-cost-cell (provisional/cost-mass-error (assoc mass bucket 0)))))
    (doseq [invalid [nil (dissoc mass :high) (assoc mass :other 1/4)
                     (assoc mass :low 1/2) (assoc mass :low -1/4 :high 3/4)
                     (assoc mass :low 0.25)]]
      (is (= :invalid-cost-mass (provisional/cost-mass-error invalid))))))

(deftest mission-step-reads-the-pinned-table-and-requires-a-habit
  (let [path (.getPath (io/file (io/resource "fixtures/wm-p1/M-mission-apparatus.md")))
        table (choice/read-before path (slurp path :encoding "UTF-8"))
        columns (:columns (choice/replay table nil))
        pin {:reading (:reading table) :owner {:one "A1"}}
        handed {#{} 1 #{:one} 1}
        result (choice/mission-step path pin handed columns)]
    (is (= :ok (:status table)))
    (is (= result (choice/mission-step table pin handed columns)))
    (is (= :selected (:status result)))
    (is (= #{:one} (:unit result)))
    (is (= "A1" (get-in result [:models #{:one} :hole])))
    (is (= {:status :refused :reason :no-handed-habit}
           (choice/mission-step path pin nil columns)
           (choice/mission-step table nil nil columns)))
    (is (= :invalid-e (:reason (choice/mission-step table pin {} columns))))
    (is (= :return (:action (choice/mission-step table pin {#{} 1} columns))))))

(deftest mission-step-preserves-reader-refusals
  (let [refusal (p1/read-hole-table {:path "fixture" :text "No breadcrumbs"})]
    (is (= :missing-breadcrumbs (:reason refusal)))
    (is (= refusal (choice/mission-step refusal nil nil nil)
           (choice/mission-step refusal nil {#{} 1} nil)))))

(deftest retired-paths-are-absent
  (doseq [resource ["futon2/aif/wm/lifecycle_hole_actions.clj"
                    "futon2/aif/wm/lifecycle_lower_start.clj"]]
    (is (nil? (io/resource resource))))
  (doseq [old-name '[mission-step compute-step project]]
    (is (nil? (ns-resolve 'futon2.aif.wm.lifecycle-provisional-settings old-name)))))
