(ns futon2.aif.wm.lifecycle-skim
  "Saved mission readers from WholeClick and SelectionSkim at f80f00d402.
   Positions are zero-based in the original trail, including passive entries."
  (:require [futon2.aif.wm.selection-feasibility :as feasibility]))

(defn question-key
  "SelectionSkim.key, using the row's id and the pin's SHA-256."
  [id text-hash]
  {:pre [(string? id) (string? text-hash)]}
  [id [:only-what-can-start-now
       "is there an open, useful part of this mission that can be started now without a person?"]
   text-hash])

(defn- work-failure?
  "WholeClick.workFailure. A negative skim is never a work failure."
  [entry]
  {:pre [(vector? entry)]}
  (and (not= :skim (first entry))
       (= :recorded-mismatch (:value (feasibility/observation entry)))))

(defn- latest-work
  "WholeClick.lastFailure, searching the first n positions backwards."
  [trail n]
  {:pre [(vector? trail) (integer? n) (<= 0 n (count trail))]
   :decreases n}
  (cond
    (zero? n) nil
    (work-failure? (get trail (dec n))) (dec n)
    :else (recur trail (dec n))))

(defn last-failure
  "WholeClick.lastFailure. An operator answer does not erase the position."
  [saved]
  {:pre [(map? saved) (vector? (:trail saved))]}
  (latest-work (:trail saved) (count (:trail saved))))

(defn- closes-failures?
  "LifecycleClick.closesFailures. Only a pass or actual restoration closes
   this row's failures. The click's private reader serves beforeFailures."
  [id entry]
  {:pre [(string? id) (vector? entry)]}
  (case (first entry)
    :operator-answer (and (true? (get entry 4))
                          (some? (some (fn [row] (= row id)) (get entry 5))))
    :fill (and (= id (get-in entry [2 :hole-id]))
               (= :passing-witness (get-in entry [2 :value])))
    false))

(defn- failure-prior
  "LifecycleClick.failurePrior for a row, not the mission-wide observation."
  [id entry]
  {:pre [(string? id) (vector? entry)]}
  (case (first entry)
    :fill (when (and (= id (get-in entry [2 :hole-id]))
                     (= :recorded-mismatch (get-in entry [2 :value])))
            (get entry 3))
    :not-done (when (= id (get-in entry [1 :row])) (get-in entry [1 :prior]))
    nil))

(defn- latest-row
  "WholeClick.rowFailure, stopping at this row's last closure."
  [trail id n]
  {:pre [(vector? trail) (string? id) (integer? n) (<= 0 n (count trail))]
   :decreases n}
  (when (pos? n)
    (let [entry (get trail (dec n))]
      (cond
        (closes-failures? id entry) nil
        (some? (failure-prior id entry)) (dec n)
        :else (recur trail id (dec n))))))

(defn row-failure
  "WholeClick.rowFailure. The latest active position, unlike the oldest prior that LifecycleClick.beforeFailures uses for restoration."
  [saved id]
  {:pre [(map? saved) (vector? (:trail saved)) (string? id)]}
  (latest-row (:trail saved) id (count (:trail saved))))

(defn consumed?
  "WholeClick.consumed and LifecycleClick.SkimNote.used. Only the presence of a prior failure matters, not how many failures or which position."
  [saved key after-failure?]
  {:pre [(map? saved) (vector? (:trail saved)) (vector? key) (boolean? after-failure?)]}
  (some? (some (fn [entry]
                 (let [note (second entry)]
                   (and (= :skim (first entry))
                        (nil? (:refusal note))
                        (= key (:key note))
                        (= after-failure? (some? (:failure note))))))
               (:trail saved))))

(defn can-read?
  "WholeClick.canRead. An accepted cannot-tell uses the same slot as yes or no."
  [saved key]
  {:pre [(map? saved) (vector? (:trail saved)) (vector? key)]}
  (not (consumed? saved key (some? (last-failure saved)))))
