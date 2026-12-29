(ns futon2.aif.wm.lifecycle-provisional-settings-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.generic.model :as model]
            [futon2.aif.wm.lifecycle-hole-actions :as p4]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-lower-model-input :as p2]
            [futon2.aif.wm.lifecycle-lower-start :as lower]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]))

(defn- mission [name]
  (str (io/file (System/getProperty "user.home") "code" "futon0" "holes" "missions" name)))

(deftest preference-ranks-and-positivity
  (let [{:keys [counts order]} (get-in provisional/settings [:binding :declaration])
        preference (:preference counts)
        costs [:low :medium :high :over-budget]
        verdicts [:passing-witness nil :recorded-mismatch]
        cells (for [verdict verdicts cost costs] [verdict cost])]
    (is (= (set cells) (set (:observations order)) (set (keys preference))))
    (doseq [cell cells]
      (is (and (integer? (preference cell)) (pos? (preference cell))) (pr-str cell)))
    (doseq [cost costs other [nil :recorded-mismatch]]
      (is (> (preference [:passing-witness cost]) (preference [other cost]))
          (pr-str [cost other])))
    (doseq [verdict verdicts [cheaper dearer] (partition 2 1 costs)]
      (is (> (preference [verdict cheaper]) (preference [verdict dearer]))
          (pr-str [verdict cheaper dearer])))))

(deftest preference-kernel-is-the-exact-normalised-count-row
  (let [binding (:binding provisional/settings)
        preference (get-in binding [:declaration :counts :preference])
        observations (get-in binding [:authority :order :observations])
        total (reduce + (vals preference))
        lowered (p2/lower-model-input binding)
        stock (model/model-from-counts (:input lowered))]
    (is (= :ok (:status lowered) (:status stock)))
    (is (= observations (:observations stock)))
    (is (= (inc (:horizon stock)) (count (:C stock))))
    (doseq [[i observation] (map-indexed vector observations)
            row (:C stock)]
      (is (= (/ (preference observation) total) (nth row i)) (pr-str observation)))))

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
    (is (= [[:attempt] [:return-to-operator]] policies))
    (is (= [{:lo 16053170504102801520125038392347/8288071427158240901166721400832,
               :hi 8026585252051400760163385933077/4144035713579120450583360700416}
              {:lo 1403932256919443823820967843321/518004464197390056322920087552,
               :hi 350983064229860955958640393327/129501116049347514080730021888}]
           (mapv #(select-keys % [:lo :hi]) (:G state))))
    (is (= [{:lo 302231454903657293676544/441697777088951189583191,
               :hi 2417851639229258349471204/3533582216711609516695099,}
              {:lo 1115730577482351167223895/3533582216711609516695099,
               :hi 139466322185293895906647/441697777088951189583191,}]
           (mapv #(select-keys % [:lo :hi]) boxes)))
    (is (= [1 1] (get-in state [:precision :beta-bracket])))
    (is (= "B2" (get-in result [:hole :hole-id])))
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
