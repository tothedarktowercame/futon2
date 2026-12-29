(ns futon2.aif.wm.lifecycle-provisional-settings-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-hole-actions :as p4]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-lower-start :as lower]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]))

(defn- mission [name]
  (str (io/file (System/getProperty "user.home") "code" "futon0" "holes" "missions" name)))

(defn- single-attempt [belief]
  (p1/read-hole-table
   {:path "unit"
    :text (str "## Breadcrumbs\n### Breadcrumb H — typed — claim\n"
               "Resolver: agent reader\nScope: in scope\nStatement: claim\n"
               "Belief: " belief "\n")}))

(deftest hole-belief-changes-the-policy-posterior
  ;; H=1, F=0, equal habits, beta=1. Each pair is the independently
  ;; calculated 1/(1+exp(G_attempt-G_return)) and its complement.
  (let [low (provisional/mission-step (single-attempt "1/4"))
        high (provisional/mission-step (single-attempt "3/4"))]
    (is (not= (:posterior low) (:posterior high)))
    (doseq [[result expected] [[low [0.6861257424837314 0.3138742575162686]]
                               [high [0.6709719899139013 0.3290280100860987]]]]
      (is (= [:selected :attempt "H"] [(:status result) (:action result)
                                      (get-in result [:hole :hole-id])]))
      (doseq [[policy point] (map vector [[:attempt] [:return-to-operator]] expected)]
        (let [{:keys [lo hi]} (get-in result [:posterior policy])]
          (is (and lo hi (<= lo hi)
                   (<= (abs (- (double lo) point)) 1e-12)
                   (<= (abs (- (double hi) point)) 1e-12))))))))

(deftest step-uses-the-stock-policy-posterior
  (let [table (single-attempt "3/4")
        {:keys [binding fuel]} provisional/settings
        binding (-> binding
                    (assoc-in [:authority :handed-prior] 3/4)
                    (assoc-in [:declaration :handed-prior] 3/4))
        trace (lower/lower-start binding {:kind :nothing} fuel)
        state (get-in trace [:result :state])
        actions (get-in trace [:model-input :actions])
        policies (mapv #(mapv actions %) (:policies state))
        boxes (get-in state [:posterior-enclosure :posterior])
        result (provisional/mission-step table)
        selected (actions (get-in trace [:decision :action]))
        targets (filterv #(= selected (:slice %)) (:admissible (p4/hole-actions table)))]
    (is (every? #(not (contains? % :handed-prior)) (vals (:binding provisional/settings))))
    (is (= [0 3/4 0 1/4] (get-in trace [:model-input :handed-D])))
    (is (= :selected (:status trace)))
    (is (= #{[:attempt] [:return-to-operator]} (set policies)))
    (is (= (zipmap policies boxes) (:posterior result)))
    (is (every? (fn [{:keys [lo hi]}] (<= 0 lo hi 1)) boxes))
    (is (= :attempt selected))
    (is (= {:status :selected :action selected :posterior (zipmap policies boxes)
            :hole (first targets)} result))))

(deftest a-single-setting-changes-the-posterior
  (let [table (single-attempt "1/4")
        original (provisional/mission-step table)
        counts (get-in provisional/settings [:binding :declaration :counts])
        changed (assoc-in provisional/settings [:binding :declaration :counts :e [:return-to-operator]]
                          (apply + (vals (:preference counts))))
        reserved (filterv #(= :return-to-operator (:slice %)) (:admissible (p4/hole-actions table)))]
    (with-redefs [provisional/settings changed]
      (let [result (provisional/mission-step table)]
        (is (not= (:posterior original) (:posterior result)))
        (is (= :return-to-operator (:action result)))
        (is (= [:refused :no-reserved-hole nil]
               ((juxt :status :reason :hole-ids) result)))
        (is (empty? reserved))
        (is (nil? (:hole result)))))))

(deftest live-ambiguity-and-refusal
  (let [result (provisional/mission-step (mission "M-mission-bookkeeping.md"))]
    (prn :bookkeeping result)
    (is (= {:status :refused :reason :no-hole-belief :hole-id "B2"} result)))
  (let [path (mission "M-mission-apparatus.md")
        attempts (filterv #(= :attempt (:slice %)) (:admissible (p4/hole-actions path)))
        result (provisional/mission-step path)]
    (prn :apparatus result)
    (is (< 1 (count attempts)))
    (is (= {:status :refused :reason :multiple-attempts :hole-ids (mapv :hole-id attempts)}
           result)))
  (let [path (mission "M-benefit-probing.md")
        refusal (p1/read-hole-file path)]
    (is (= :refused (:status refusal)))
    (is (= refusal (provisional/mission-step path)))))
