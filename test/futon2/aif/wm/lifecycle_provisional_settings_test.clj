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
  (let [binding (-> (:binding provisional/settings)
                    (assoc-in [:authority :handed-prior] 1/2)
                    (assoc-in [:declaration :handed-prior] 1/2))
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
    (is (= [[:attempt] [:return-to-operator]] policies))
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

(defn- table-text [& blocks]
  (p1/read-hole-table {:path "unit" :text (apply str "## Breadcrumbs\n" blocks)}))

(defn- typed-block [id belief]
  (str "### Breadcrumb " id " — typed — claim " id "\n"
       "Resolver: agent reader\nScope: in scope\nStatement: claim " id "\n"
       (when belief (str "Belief: " belief "\n"))))

(deftest literal-refusals
  (is (= {:status :refused :reason :no-hole-belief :hole-id "H"}
         (provisional/mission-step (table-text (typed-block "H" nil)))))
  (is (= {:status :refused :reason :multiple-attempts :hole-ids ["H" "K"]}
         (provisional/mission-step (table-text (typed-block "H" "1/4") (typed-block "K" "3/4"))))))

(defn- interval? [{:keys [lo hi]}]
  (and (number? lo) (number? hi) (<= 0 lo hi 1)))

(defn- check-live-step [path]
  (let [table (p1/read-hole-file path)
        result (provisional/mission-step path)]
    (prn :live-step path (get-in table [:reading :content-sha256]) result)
    (is (keyword? (:status result)))
    (case (:status result)
      :selected (do (is (keyword? (:action result)))
                    (is (string? (get-in result [:hole :hole-id])))
                    (is (seq (:posterior result)))
                    (is (every? interval? (vals (:posterior result)))))
      :refused (do (is (keyword? (:reason result)))
                   (when (contains? result :hole-id) (is (string? (:hole-id result))))
                   (when (contains? result :hole-ids)
                     (let [ids (:hole-ids result)]
                       (is (vector? ids))
                       (is (every? string? ids))
                       (is (apply distinct? ids))
                       (is (<= 2 (count ids)))))
                   (when (= :refused (:status table)) (is (= table result))))
      (is false (str "unknown status " (:status result))))))

(deftest live-steps-have-the-result-shape
  (doseq [name ["M-mission-bookkeeping.md" "M-mission-apparatus.md" "M-benefit-probing.md"]]
    (check-live-step (mission name))))
