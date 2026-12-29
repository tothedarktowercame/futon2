(ns futon2.aif.wm.lifecycle-provisional-settings
  "One computed lifecycle step and its projection onto eligible holes."
  (:require [futon2.aif.wm.lifecycle-hole-actions :as p4]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-lower-start :as lower]))

(def settings
  "PROVISIONAL — Joe, 2026-12-29:
  “I think we could set any of these settings, whatever, and then we run it in the harness with the debugger on and if it comes back to me all the time and says, oh, there's not enough detail, well, we'll have to fix it ... rather than trying to preempt this thing by figuring out what the best values are let's see if we can get it to run at all.”
  The numbers remain provisional: at each cost a passing witness ranks above a recorded mismatch and no verdict, and within each verdict lower cost ranks higher."
  (let [states [[:holds :probed] [:holds :not-probed]
                [:fails :probed] [:fails :not-probed]]
        observations [[:passing-witness :low] [nil :over-budget]
                      [:recorded-mismatch :medium] [nil :low]
                      [:passing-witness :high] [:recorded-mismatch :over-budget]
                      [:passing-witness :medium] [nil :high]
                      [:recorded-mismatch :low] [:passing-witness :over-budget]
                      [nil :medium] [:recorded-mismatch :high]]
        actions [:attempt :return-to-operator]
        authority {:order {:states states :observations observations :actions actions}}]
    {:fuel 20
     :binding
     {:authority authority
      :declaration
      (assoc authority
             :beta-prior 1
             :rates {:eta-a 1 :eta-c 1 :eta-e 1
                     :omega-a 1 :omega-c 1 :omega-d 1 :omega-e 1}
             :counts {:instrument {:holds {:passing-witness 3 :recorded-mismatch 1}
                                   :fails {:passing-witness 1 :recorded-mismatch 2}}
                      :attempt-cost {:low 2 :medium 3 :high 5 :over-budget 7}
                      :return-cost {:low 1 :medium 2 :high 3 :over-budget 4}
                      :leak 1/10
                      :preference
                      (let [cost-rank {:low 4 :medium 3 :high 2 :over-budget 1}
                            verdict-rank {nil 0 :recorded-mismatch 1 :passing-witness 2}]
                        (into {} (for [[verdict cost :as observation] observations]
                                   [observation (+ (* (count cost-rank) (verdict-rank verdict))
                                                   (cost-rank cost))])))
                      :d (zipmap states (repeat 1))
                      :e (zipmap (mapv vector actions) (repeat 1))})}}))

(defn- project [result targets missing multiple]
  (case (count targets)
    0 (assoc result :status :refused :reason missing)
    1 (assoc result :hole (first targets))
    (assoc result :status :refused :reason multiple :hole-ids (mapv :hole-id targets))))

(defn- compute-step [by-slice belief]
  (let [{:keys [binding fuel]} settings
        binding (-> binding
                    (assoc-in [:authority :handed-prior] belief)
                    (assoc-in [:declaration :handed-prior] belief))
        {:keys [status decision model-input result] :as trace}
        (lower/lower-start binding {:kind :nothing} fuel)]
    (if (= :selected status)
      (let [state (:state result)
            actions (:actions model-input)
            policies (mapv #(mapv actions %) (:policies state))
            posterior (zipmap policies (get-in state [:posterior-enclosure :posterior]))
            action (actions (:action decision))]
        (project {:status status :posterior posterior :action action}
                 (by-slice action) :no-reserved-hole :multiple-reserved-holes))
      trace)))

(defn mission-step
  "Read a mission path through P1 or consume its parsed table. A singleton
  attempt supplies the hole whose belief is handed to the lower model.
  Return stock policy intervals keyed by action sequences, the selected slice
  action and its eligible hole. Keep the decision when projection is ambiguous."
  [path-or-table]
  (let [table (if (string? path-or-table) (p1/read-hole-file path-or-table) path-or-table)
        {:keys [admissible] :as eligibility} (p4/hole-actions table)]
    (if (= :refused (:status eligibility))
      eligibility
      (let [by-slice (group-by :slice admissible)
            attempts (:attempt by-slice)]
        (if (= 1 (count attempts))
          (let [id (:hole-id (first attempts))
                hole (first (filter #(= id (:id %)) (:holes table)))]
            (if (contains? hole :belief)
              (compute-step by-slice (:belief hole))
              {:status :refused :reason :no-hole-belief :hole-id id}))
          (project {} attempts :no-attempt :multiple-attempts))))))
