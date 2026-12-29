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
    (doseq [[result expected] [[low [0.6739883924671737 0.3260116075328263]]
                               [high [0.6891357697369064 0.3108642302630936]]]]
      (is (= [:selected :attempt "H"] [(:status result) (:action result)
                                      (get-in result [:hole :hole-id])]))
      (doseq [[policy point] (map vector [[:attempt] [:return-to-operator]] expected)]
        (let [{:keys [lo hi]} (get-in result [:posterior policy])]
          (is (and lo hi (<= lo hi)
                   (<= (abs (- (double lo) point)) 1e-12)
                   (<= (abs (- (double hi) point)) 1e-12))))))))

(deftest step-uses-the-stock-policy-posterior
  (let [return-g {:lo 1403932256919443823820967843321/518004464197390056322920087552
                  :hi 350983064229860955958640393327/129501116049347514080730021888}]
    (doseq [[literal attempt-g posterior]
            [["1/4"
                  {:lo 4110864101201930000126623295753/2072017856789560225291680350208
                   :hi 8221728202403860000354833378031/4144035713579120450583360700416}
                  [{:lo 2417851639229258349412352/3587378753480563548751411
                    :hi 2417851639229258349471624/3587378753480563548779989}
                   {:lo 1169527114251305199308365/3587378753480563548779989
                    :hi 1169527114251305199339059/3587378753480563548751411}]]
                 ["1/2"
                  {:lo 16053170504102801520125038392347/8288071427158240901166721400832
                   :hi 8026585252051400760163385933077/4144035713579120450583360700416}
                  [{:lo 302231454903657293676544/441697777088951189583191
                    :hi 2417851639229258349471204/3533582216711609516695099}
                   {:lo 1115730577482351167223895/3533582216711609516695099
                    :hi 139466322185293895906647/441697777088951189583191}]]
                 ["3/4"
                  {:lo 7932465622890873305868565467967/4144035713579120450583360700416
                   :hi 15864931245781746611937638552123/8288071427158240901166721400832}
                  [{:lo 151115727451828646838272/219282954227612634424249
                    :hi 37778931862957161710482/54820738556903158606529}
                   {:lo 17041806693945996896047/54820738556903158606529
                    :hi 68167226775783987585977/219282954227612634424249}]]]]
      (let [table (single-attempt literal)
            belief (get-in table [:holes 0 :belief])
            {:keys [binding fuel]} provisional/settings
            binding (-> binding
                        (assoc-in [:authority :handed-prior] belief)
                        (assoc-in [:declaration :handed-prior] belief))
            trace (lower/lower-start binding {:kind :nothing} fuel)
            state (get-in trace [:result :state])
            actions (get-in trace [:model-input :actions])
            policies (mapv #(mapv actions %) (:policies state))
            boxes (get-in state [:posterior-enclosure :posterior])
            result (provisional/mission-step table)
            selected (actions (get-in trace [:decision :action]))
            targets (filterv #(= selected (:slice %)) (:admissible (p4/hole-actions table)))]
        (is (every? #(not (contains? % :handed-prior)) (vals (:binding provisional/settings))))
        (is (= [0 belief 0 (- 1 belief)] (get-in trace [:model-input :handed-D])))
        (is (= :selected (:status trace)))
        (is (= [[:attempt] [:return-to-operator]] policies))
        (is (= [attempt-g return-g] (mapv #(select-keys % [:lo :hi]) (:G state))) literal)
        (is (= posterior (mapv #(select-keys % [:lo :hi]) boxes)) literal)
        (is (= [1 1] (get-in state [:precision :beta-bracket])))
        (is (= 1 (count targets)))
        (is (= (zipmap policies boxes) (:posterior result)))
        (is (every? (fn [{:keys [lo hi]}] (<= 0 lo hi 1)) boxes))
        (is (= :attempt selected))
        (is (= {:status :selected :action selected :posterior (zipmap policies boxes)
                :hole (first targets)} result))))))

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
                   (when (= :refused (:status table))
                     (is (= :refused (:status result)))
                     (is (= table (provisional/mission-step table)))))
      (is false (str "unknown status " (:status result))))))

(deftest live-steps-have-the-result-shape
  (doseq [name ["M-mission-bookkeeping.md" "M-mission-apparatus.md" "M-benefit-probing.md"]]
    (check-live-step (mission name))))
