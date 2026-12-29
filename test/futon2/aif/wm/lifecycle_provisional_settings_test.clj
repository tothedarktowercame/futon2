(ns futon2.aif.wm.lifecycle-provisional-settings-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-hole-actions :as p4]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-lower-start :as lower]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]))

(defn- mission [name]
  (str (io/file (System/getProperty "user.home") "code" "futon0" "holes" "missions" name)))

(deftest live-step-uses-the-stock-policy-posterior
  (let [path (mission "M-mission-bookkeeping.md")
        {:keys [binding fuel]} provisional/settings
        trace (lower/lower-start binding {:kind :nothing} fuel)
        state (get-in trace [:result :state])
        actions (get-in trace [:model-input :actions])
        policies (mapv #(mapv actions %) (:policies state))
        boxes (get-in state [:posterior-enclosure :posterior])
        result (provisional/mission-step path)
        selected (actions (get-in trace [:decision :action]))
        targets (filterv #(= selected (:slice %)) (:admissible (p4/hole-actions path)))]
    (is (= :selected (:status trace)))
    (is (= #{[:attempt] [:return-to-operator]} (set policies)))
    (is (= (zipmap policies boxes) (:posterior result)))
    (is (every? (fn [{:keys [lo hi]}] (<= 0 lo hi 1)) boxes))
    (is (= :attempt selected))
    (is (= {:status :selected :action selected :posterior (zipmap policies boxes)
            :hole (first targets)} result))))

(deftest a-single-setting-changes-the-live-posterior
  (let [path (mission "M-mission-bookkeeping.md")
        original (provisional/mission-step path)
        counts (get-in provisional/settings [:binding :declaration :counts])
        changed (assoc-in provisional/settings [:binding :declaration :counts :e [:return-to-operator]]
                          (apply + (vals (:preference counts))))
        reserved (filterv #(= :return-to-operator (:slice %)) (:admissible (p4/hole-actions path)))]
    (with-redefs [provisional/settings changed]
      (let [result (provisional/mission-step path)]
        (is (not= (:posterior original) (:posterior result)))
        (is (= :return-to-operator (:action result)))
        (is (= [:refused :multiple-reserved-holes (mapv :hole-id reserved)]
               ((juxt :status :reason :hole-ids) result)))
        (is (nil? (:hole result)))))))

(deftest live-ambiguity-and-refusal
  (let [path (mission "M-mission-apparatus.md")
        attempts (filterv #(= :attempt (:slice %)) (:admissible (p4/hole-actions path)))]
    (is (< 1 (count attempts)))
    (is (= {:status :refused :reason :multiple-attempts :hole-ids (mapv :hole-id attempts)}
           (provisional/mission-step path))))
  (let [path (mission "M-benefit-probing.md")
        refusal (p1/read-hole-file path)]
    (is (= :refused (:status refusal)))
    (is (= refusal (provisional/mission-step path)))))
