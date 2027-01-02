(ns futon2.aif.wm.lifecycle-skim
  "Saved mission readers from WholeClick and SelectionSkim at f80f00d402.
   Positions are zero-based in the original trail, including passive entries."
  (:require [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.selection-feasibility :as feasibility]))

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

(defn- utf16-unit [unit]
  {:pre [(string? unit)]}
  unit)

(defn- unit-before?
  "Order one-unit strings by their UTF-16 values, including surrogate units."
  [unit bound]
  {:pre [(string? unit) (string? bound)]}
  (and (not= unit bound) (= unit (first (sort-by utf16-unit [unit bound])))))

(defn- low-surrogate? [unit]
  {:pre [(string? unit)]}
  (and (not (unit-before? unit "\uDC00")) (unit-before? unit "\uE000")))

(defn- utf8-size-from [text i total]
  {:pre [(string? text) (integer? i) (<= 0 i) (<= i (count text)) (integer? total)]
   :decreases (-' (count text) i)}
  (if (= i (count text))
    total
    (let [j (inc' i)
          unit (subs text i j)]
      (cond
        (unit-before? unit "\u0080") (recur text j (inc' total))
        (unit-before? unit "\u0800") (recur text j (+' total 2))
        (unit-before? unit "\uD800") (recur text j (+' total 3))
        (unit-before? unit "\uDC00")
        (if (and (< j (count text)) (low-surrogate? (subs text j (inc' j))))
          (recur text (inc' j) (+' total 4))
          (recur text j (inc' total)))
        (unit-before? unit "\uE000") (recur text j (inc' total))
        :else (recur text j (+' total 3))))))

(defn utf8-size
  "Count bytes of the text, including four per surrogate pair. Mission
   text is decoded UTF-8. A lone surrogate takes the JVM's one-byte
   replacement width for an in-memory string outside that reader."
  [text]
  {:pre [(string? text)]}
  (utf8-size-from text 0 0))

(defn- lean-blank-from? [words i]
  {:pre [(string? words) (integer? i) (<= 0 i) (<= i (count words))]
   :decreases (-' (count words) i)}
  (cond
    (= i (count words)) true
    (contains? #{" " "\t" "\r" "\n"} (subs words i (inc' i))) (recur words (inc' i))
    :else false))

(defn lean-blank?
  "Every character is Lean Char.isWhitespace, including the empty string."
  [words]
  {:pre [(string? words)]}
  (lean-blank-from? words 0))

(defn- answer? [value]
  {:pre []}
  (contains? #{:yes :no :cannot-tell} value))

(defn- byte-offset? [value]
  {:pre []}
  (and (integer? value) (<= 0 value)))

(defn- passage? [span]
  {:pre []}
  (and (map? span) (= #{:start-byte :end-byte} (set (keys span)))
       (byte-offset? (:start-byte span)) (byte-offset? (:end-byte span))))

(defn- disagreement? [answer value]
  ;; The frame records a disagreement as cannot-tell. The Lean has no
  ;; :disagreed field. It participates only in the carrier check.
  {:pre []}
  (or (nil? value)
      (and (= :cannot-tell answer) (map? value)
           (= #{:answer :judge-words} (set (keys value)))
           (answer? (:answer value)) (string? (:judge-words value)))))

(defn- skim-reply? [reply]
  {:pre []}
  (and (map? reply)
       (= #{:answer :text-hash :passage :reader :judge :receipt :row :words :disagreed}
          (set (keys reply)))
       (answer? (:answer reply))
       (passage? (:passage reply))
       (string? (:text-hash reply)) (string? (:reader reply)) (string? (:judge reply))
       (string? (:receipt reply)) (string? (:words reply))
       (or (nil? (:row reply)) (string? (:row reply)))
       (disagreement? (:answer reply) (:disagreed reply))))

(defn- inside-text? [text passage]
  {:pre [(string? text) (map? passage)]}
  (let [start (:start-byte passage)
        end (:end-byte passage)]
    (and (< start end) (or (<= end (count text)) (<= end (utf8-size text))))))

(defn- skim-refusal [saved view reply key failure]
  {:pre [(map? saved) (map? view) (map? reply) (vector? key)]}
  (cond
    (not= (:text-hash view) (:text-hash reply)) :wrong-hash
    (not (inside-text? (:text view) (:passage reply))) :outside-text
    (not (click/independent-seats? (:reader reply) (:judge reply))) :not-independent
    (= "" (:receipt reply)) :missing-receipt
    (consumed? saved key (some? failure)) :already-read
    :else nil))

(defn- advance-row [saved id position]
  {:pre [(map? saved) (string? id) (integer? position)]}
  (let [row (click/find-row saved id)]
    (when (and (= :in-scope (:scope row))
               (not (fit/filled? row))
               (not= :operator (get-in row [:hole :resolver :kind])))
      (let [prior (click/prior saved [:attempt-fill id])]
        [position prior (click/update prior :passing-witness)]))))

(defn- raise-rows [rows id belief]
  {:pre [(vector? rows) (string? id)]}
  (let [i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i changed []]
      (if (= i (count rows))
        changed
        (let [row (get rows i)]
          (recur (inc' i) (conj changed (if (= id (get-in row [:hole :id]))
                                         (assoc row :belief belief)
                                         row))))))))

(defn save-reading
  "WholeClick.skimRefusal, skimChecked and saveReading at 27417f110c.
   Scores and chance are supplied by layer 1. Compute all note admission
   and row changes from the pre-write save. A malformed carrier is refused
   without a trail entry. A well-formed mechanical refusal is recorded."
  [saved view reply settings]
  {:pre [(map? saved) (vector? (:trail saved)) (map? view) (string? (:text view))
         (string? (:text-hash view)) (map? settings)]}
  (if (skim-reply? reply)
    (let [mission (:mission saved)
          key (question-key (get-in mission [:entry :id]) (:text-hash view))
          failure (last-failure saved)
          mechanical (skim-refusal saved view reply key failure)
          id (:row reply)
          position (when (and (nil? mechanical) (= :yes (:answer reply)) (some? id))
                     (row-failure saved id))
          refusal (if (and (some? position) (lean-blank? (:words reply)))
                    :missing-explanation
                    mechanical)
          raised (when (and (nil? refusal) (some? position)) (advance-row saved id position))
          note (assoc (select-keys settings [:before :if-yes :if-no :price :tied :rank])
                      :key key :failure failure :refusal refusal :reply reply :raised raised)
          recorded (cost/persisted (click/append-passive saved [:skim note]))]
      (if raised
        (assoc recorded :mission (assoc mission :rows (raise-rows (:rows mission) id (get raised 2))))
        recorded))
    {:refusal :malformed-skim-reply}))
