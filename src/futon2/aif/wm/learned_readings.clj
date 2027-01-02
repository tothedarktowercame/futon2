(ns futon2.aif.wm.learned-readings
  "WholeClickLearnedReadings.chances at 7c29efa5d3. Combine the table
   readings for one save. The active reviewer is selected by the caller."
  (:require [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.plan-typing-choice :as plan]
            [futon2.aif.wm.request-table :as request]
            [futon2.aif.wm.reviewer-choice :as choice]
            [futon2.aif.wm.reviewer-record :as reviewer]
            [futon2.aif.wm.start-table :as start]))

(def ^:private start-settings
  ;; LifecycleStartChoice.floor and the starting pool of WholeClickTables.
  {:floor 1/5 :initial 1/2 :strength 10})

(defn- refusal [reason]
  {:pre []}
  {:status :refused :reason reason})

(defn- save-refusal [saved]
  {:pre []}
  (let [recorded (start/recorded saved "")]
    (if (:status recorded)
      recorded
      (let [boundary (start/fresh? saved "")]
        (if (:status boundary)
          boundary
          (let [reason (click/save-error saved)]
            (when (some? reason) (refusal reason))))))))

(defn- row-reading
  "WholeClickLearnedReadings.futureFill and typingChance.
   The fill entry itself is WholeClickTables.attemptPrior."
  [saved id pool fresh-question agreement coverage]
  {:pre []}
  (let [belief (click/typing-belief saved id)]
    (if (or (integer? belief) (ratio? belief))
      (let [fresh (start/fresh? saved id)
            b (plan/bound belief)
            future-fill (if fresh pool (:adequacy step/provisional))
            approval (+' (*' b agreement) (*' (-' 1 b) (-' 1 agreement)))
            typing (*' approval (plan/pass future-fill))]
        {:typing-row typing
         :request (*' coverage typing)
         :fill (if fresh pool (click/prior saved [:attempt-fill id]))
         :question (if fresh fresh-question (plan/added))})
      (refusal :invalid-typing-belief))))

(defn- read-rows [saved pool coverage agreement review-law]
  {:pre []}
  (let [rows (get-in saved [:mission :rows])
        n (count rows)
        i 0
        fresh-question (plan/chance 1 (:adequacy step/provisional) pool)]
    ^{:decreases (-' n i)}
    (loop [i i values {:request {} :typing-row {} :fill {} :question {} :review review-law}]
      (if (= i n)
        values
        (let [id (get-in rows [i :hole :id])]
          (if (contains? (:fill values) id)
            (refusal :duplicate-row-id)
            (let [row (row-reading saved id pool fresh-question agreement coverage)]
              (if (:status row)
                row
                (recur (inc' i)
                       (-> values
                           (assoc :request (assoc (:request values) id (:request row)))
                           (assoc :typing-row (assoc (:typing-row values) id (:typing-row row)))
                           (assoc :fill (assoc (:fill values) id (:fill row)))
                           (assoc :question (assoc (:question values) id (:question row)))))))))))))

(defn- with-trust [saved pool coverage reviewer]
  {:pre []}
  (let [z (reviewer/learned reviewer)]
    (if (:status z)
      z
      (let [agreement (choice/read-agreement z)]
        (if (:status agreement)
          agreement
          (let [law (when-not (and (= 1 (:lo z)) (= 1 (:hi z)))
                      {true agreement false (-' 1 agreement)})]
            (read-rows saved pool coverage agreement law)))))))

(defn readings
  "WholeClickLearnedReadings.chances as plain row readings. Use the start
   table, request counts and the selected reviewer's trust record. Index
   named fits later with plan-typing-choice/chances-from-readings."
  [saved starts request-counts reviewer]
  {:pre []}
  (let [issue (save-refusal saved)]
    (cond
      issue issue
      (not (start/table? starts)) (refusal :invalid-start-table)
      :else (let [coverage (request/law request-counts :full)]
              (if (:status coverage)
                coverage
                (with-trust saved (start/start start-settings (:counts starts))
                            coverage reviewer))))))
