(ns futon2.aif.wm.plan-chances
  "LifecycleStartChoice and LifecycleRequestChoice at ddf64c9314.
   Read the two tables separately for one saved mission."
  (:require [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.plan-typing-choice :as plan]
            [futon2.aif.wm.request-table :as request]
            [futon2.aif.wm.start-table :as start]))

(defn- refusal [reason]
  {:pre []}
  {:status :refused :reason reason})

(defn- plain-map? [value]
  {:pre []}
  (and (map? value) (not (record? value)) (not (sorted? value))))

(defn- refused? [result]
  {:pre []}
  (and (plain-map? result)
       (or (= :refused (:status result)) (some? (:refusal result)))))

(defn- exact? [value]
  {:pre []}
  (or (integer? value) (ratio? value)))

(defn- nonnegative-count? [value]
  {:pre []}
  (and (exact? value) (<= 0 value)))

(defn- cover
  "LifecycleRequestChoice.law. Use the existing law on positive counts.
   The verified Counts extends its domain to zero cells with positive total."
  [counts]
  {:pre []}
  (let [existing (request/law counts :full)]
    (if (and (refused? existing) (plain-map? counts) (= 3 (count counts))
             (nonnegative-count? (:full counts))
             (nonnegative-count? (:part counts))
             (nonnegative-count? (:none-fits counts)))
      (let [fitted (+' (:full counts) (:part counts))
            total (+' fitted (:none-fits counts))]
        (if (pos? total) (/ (:full counts) total) existing))
      existing)))

(defn- row-chances [saved id pool full]
  {:pre []}
  (let [fresh (start/fresh? saved id)]
    (if (refused? fresh)
      fresh
      (let [belief (click/typing-belief saved id)]
        (if (not (exact? belief))
          (refusal :invalid-typing-belief)
          (let [learned? (and (some? pool) fresh)
                typing (plan/chance 1 (plan/bound belief) (if learned? pool 1/2))
                requested (if (nil? full) typing (request/request-chance saved id full))]
            (if (refused? requested)
              requested
              {:request requested
               :typing typing
               :fill (if learned? pool (click/prior saved [:attempt-fill id]))
               :question (if learned? (plan/chance 1 (:adequacy step/provisional) pool)
                             (plan/added))})))))))

(defn- per-row [saved rows pool full]
  {:pre [(vector? rows)]}
  (let [n (count rows) i 0]
    ^{:decreases (-' n i)}
    (loop [i i values {:request {} :typing {} :fill {} :question {}}]
      (if (= i n)
        values
        (let [id (get-in (get rows i) [:hole :id])
              row (row-chances saved id pool full)]
          (cond
            (refused? row) row
            (contains? (:fill values) id) (refusal :duplicate-row-id)
            :else
            (recur (inc' i)
                   (-> values
                       (assoc :request (assoc (:request values) id (:request row)))
                       (assoc :typing (assoc (:typing values) id (:typing row)))
                       (assoc :fill (assoc (:fill values) id (:fill row)))
                       (assoc :question (assoc (:question values) id (:question row)))))))))))

(defn- fit-entry? [entry]
  {:pre []}
  (and (plain-map? entry) (string? (:row-id entry))
       (or (nil? (:kind entry)) (= :fit (:kind entry)))
       (or (not (contains? entry :verdict)) (= :fits (:verdict entry)))))

(defn- in-fit-order [fits by-row]
  {:pre [(vector? fits) (map? by-row)]}
  (let [n (count fits) i 0]
    ^{:decreases (-' n i)}
    (loop [i i values []]
      (if (= i n)
        values
        (let [entry (get fits i)]
          (cond
            (refused? entry) entry
            (not (fit-entry? entry)) (refusal :invalid-fit-entry)
            :else
            (let [id (:row-id entry)]
              (if (contains? by-row id)
                (recur (inc' i) (conj values (get by-row id)))
                (refusal :fit-row-not-saved)))))))))

(defn- shape [saved fits pool full]
  {:pre []}
  (cond
    (refused? saved) saved
    (refused? fits) fits
    (not (vector? fits)) (refusal :invalid-fits)
    :else
    (let [recorded (start/recorded saved "")]
      (if (refused? recorded)
        recorded
        (let [rows (get-in saved [:mission :rows])
              ;; A rowless save still has a trail and a split ledger to validate.
              empty-check (when (empty? rows) (start/fresh? saved ""))
              values (if (refused? empty-check) empty-check (per-row saved rows pool full))]
          (if (refused? values)
            values
            (let [typing (in-fit-order fits (:typing values))]
              (if (refused? typing) typing (assoc values :typing typing)))))))))

(defn start-chances
  "LifecycleStartChoice.chances. Read the start pool only for fresh rows.
   The caller supplies the start settings and fits in mission-entries order."
  [settings counts saved fits]
  {:pre []}
  (let [pool (start/start settings counts)]
    (if (refused? pool) pool (shape saved fits pool nil))))

(defn request-chances
  "LifecycleRequestChoice.learnedChances. Only requests read full coverage.
   The caller supplies counts and fits in mission-entries order."
  [counts saved fits]
  {:pre []}
  (let [full (cover counts)]
    (if (refused? full) full (shape saved fits nil full))))
