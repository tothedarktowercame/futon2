(ns futon2.aif.wm.lifecycle-provisional-settings-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]))

(deftest settings-match-the-choice-trial
  (let [{:keys [observations preference beta fuel delta-beta]} provisional/settings]
    (is (= (for [verdict [:passing-witness :recorded-mismatch nil]
                 cost [:low :medium :high :over-budget]]
             [verdict cost])
           observations))
    (is (= 12 (count preference)))
    (is (= 15 (reduce + preference)))
    (doseq [[cell count] (map vector observations preference)]
      (is (= (if (= [:passing-witness :low] cell) 4 1) count)))
    (is (= (mapv #(/ % 15) preference) (provisional/preference)))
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
        table (p1/read-hole-file path)
        pin {:reading (:reading table) :owner {:one "A1"}}
        handed {#{} 1 #{:one} 1}
        result (choice/mission-step path pin handed)]
    (is (= :ok (:status table)))
    (is (= result (choice/mission-step table pin handed)))
    (is (= :selected (:status result)))
    (is (= #{:one} (:unit result)))
    (is (= "A1" (get-in result [:models #{:one} :hole])))
    (is (= {:status :refused :reason :no-handed-habit}
           (choice/mission-step path pin nil)
           (choice/mission-step table nil nil)))
    (is (= :invalid-e (:reason (choice/mission-step table pin {}))))
    (is (= :return (:action (choice/mission-step table pin {#{} 1}))))))

(deftest mission-step-preserves-reader-refusals
  (let [refusal (p1/read-hole-table {:path "fixture" :text "No breadcrumbs"})]
    (is (= :missing-breadcrumbs (:reason refusal)))
    (is (= refusal (choice/mission-step refusal nil nil)
           (choice/mission-step refusal nil {#{} 1})))))

(deftest retired-paths-are-absent
  (doseq [resource ["futon2/aif/wm/lifecycle_hole_actions.clj"
                    "futon2/aif/wm/lifecycle_lower_start.clj"]]
    (is (nil? (io/resource resource))))
  (doseq [old-name '[mission-step compute-step project]]
    (is (nil? (ns-resolve 'futon2.aif.wm.lifecycle-provisional-settings old-name)))))
