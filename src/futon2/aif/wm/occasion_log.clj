(ns futon2.aif.wm.occasion-log
  "DarkTower.WarMachine.OccasionRecord (mathlib4 5e0da7e317), the recorder
   at each save: which steps were due, and which of them a move settled, as
   events of futon2.aif.wm.occasion-record. Pure: nothing is saved, no seat
   is asked, and no choice reads it. Dates, places, the id prefix, the
   trigger and the coverage come from the caller.

   State {:log [Event] :pending [Checked]}. :pending holds the passing
   results read so far (OccasionRecord.reads) whose occasion is not yet
   closed: closeFrom needs a witness, and credit for work may come at a
   later save, in a later click (OccasionRecord.witness).

   An occasion is open when the first opening of its id stands in the log
   and no closing that OccasionRecord.canClose accepts follows it
   (occasion-record/first-close, with the current date as cutoff)."
  (:require [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.occasion-boundary :as ob]
            [futon2.aif.wm.occasion-record :as oc]))

;; ---------------------------------------------------------------- open occasions

(defn- open-from [log cutoff os i out]
  {:pre [(vector? os) (integer? i) (<= 0 i) (<= i (count os))]
   :decreases (-' (count os) i)}
  (if (< i (count os))
    (let [o (get os i)]
      (if (and (= o (oc/first-opening log (get o :id))) (nil? (oc/first-close log o cutoff)))
        (recur log cutoff os (inc' i) (conj out o))
        (recur log cutoff os (inc' i) out)))
    out))

(defn open-occasions
  "The openings whose occasion is open at cutoff, in opening order."
  [log cutoff]
  {:pre [(vector? log) (integer? cutoff)]}
  (open-from log cutoff (oc/openings log) 0 []))

(defn- open-with [os need i]
  {:pre [(vector? os) (integer? i) (<= 0 i) (<= i (count os))]
   :decreases (-' (count os) i)}
  (if (< i (count os))
    (if (= need (get (get os i) :need)) (get os i) (recur os need (inc' i)))
    nil))

(defn- member? [xs x i]
  {:pre [(vector? xs) (integer? i) (<= 0 i) (<= i (count xs))]
   :decreases (-' (count xs) i)}
  (if (< i (count xs))
    (if (= x (get xs i)) true (recur xs x (inc' i)))
    false))

(defn- not-due-from [os due i out]
  {:pre [(vector? os) (integer? i) (<= 0 i) (<= i (count os))]
   :decreases (-' (count os) i)}
  (if (< i (count os))
    (if (member? due (get (get os i) :need) 0)
      (recur os due (inc' i) out)
      (recur os due (inc' i) (conj out (get (get os i) :id))))
    out))

;; ---------------------------------------------------------------- closing

(defn- close-pending [view saved at coverage pending i log events kept]
  {:pre [(vector? pending) (integer? i) (<= 0 i) (<= i (count pending))]
   :decreases (-' (count pending) i)}
  (if (< i (count pending))
    (let [read (get pending i)
          o (open-with (open-occasions log (get at :date)) (get read :need) 0)
          c (if (nil? o) nil (ob/close-from (get o :id) view saved at coverage read))]
      (cond
        (nil? c) (recur view saved at coverage pending (inc' i) log events (conj kept read))
        (contains? c :status) c
        :else (recur view saved at coverage pending (inc' i)
                     (conj log [:closed c]) (conj events [:closed c]) kept)))
    {:log log :events events :pending kept}))

;; ---------------------------------------------------------------- supersession

(defn- need-of [checked]
  (get checked :need))

(defn- superseding-reason [saved need]
  (let [scope (get need :scope)
        row (when (= :row (get scope 0)) (click/find-row saved (get scope 1)))
        old (get need :version)
        current (when row (ob/version row (get need :kind)))]
    (cond
      (or (nil? row) (= old current)) nil
      (not= (get old 1) (get current 1)) "The row's text changed."
      :else "The row's statement changed or was taken off.")))

(defn- supersede [closed saved due date]
  ;; The keeper's ruling of 09:27 UTC on 2 January 2027: a changed
  ;; version ends an obsolete, result-less occasion. Lean leaves it open to the caller.
  (let [log (get closed :log)
        open (open-occasions log date)
        with-result (mapv need-of (get closed :pending))
        n (count open)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i state closed]
      (if (= i n)
        state
        (let [opening (get open i)
              need (get opening :need)
              reason (when (and (not (member? due need 0))
                                (not (member? with-result need 0)))
                       (superseding-reason saved need))]
          (if (nil? reason)
            (recur (inc' i) state)
            (let [event [:closed {:id (get opening :id) :date date
                                  :disposition [:superseded reason]}]]
              (recur (inc' i) (assoc (assoc state :log (conj (get state :log) event))
                                    :events (conj (get state :events) event))))))))))

;; ---------------------------------------------------------------- opening

(defn- open-due [due at trigger prefix i log events]
  {:pre [(vector? due) (integer? i) (<= 0 i) (<= i (count due))]
   :decreases (-' (count due) i)}
  (if (< i (count due))
    (let [id (str prefix i)]
      (cond
        (some? (open-with (open-occasions log (get at :date)) (get due i) 0))
        (recur due at trigger prefix (inc' i) log events)
        (some? (oc/first-opening log id)) {:status :refused :reason :id-already-opened :id id}
        :else
        (let [e [:opened {:id id :need (get due i) :at-boundary at :trigger trigger}]]
          (recur due at trigger prefix (inc' i) (conj log e) (conj events e)))))
    {:log log :events events}))

(defn- opened-after [closed due rows at prefix trigger]
  (let [opened (open-due due at trigger prefix 0 (get closed :log) (get closed :events))]
    (if (contains? opened :status)
      opened
      {:status :ok
       :state {:log (get opened :log) :pending (get closed :pending)}
       :events (get opened :events)
       :not-offered rows
       :not-offered-count (count rows)
       :open-not-due (not-due-from (open-occasions (get opened :log) (get at :date)) due 0 [])})))

(defn- boundary-with [state view saved at prefix trigger coverage due rows]
  (let [closed (close-pending view saved at coverage (get state :pending) 0 (get state :log) [] [])
        result (if (contains? closed :status)
                 closed
                 (opened-after (supersede closed saved due (get at :date)) due rows at prefix trigger))]
    (if (= :ok (get result :status)) result (assoc result :state state))))

(defn at-boundary
  "At a save: close credited results, supersede changed needs, then open.
   Close: each pending result, in order, whose Need has an open occasion
   is passed to closeFrom with that occasion's id; a closing takes it out
   of :pending, nil leaves it there. Open: each Need of OccasionRecord.due
   without an open occasion gets one opening, with id prefix followed by
   its position in due; a Need whose occasion is open gets nothing, so a
   retry or a later click does not count again. notOffered and its count
   are returned beside the events, and the ids of occasions that are open
   and not due. The keeper supersedes a changed version with no result
   when its row remains and the need is no longer due. A refusal from
   occasion-boundary, or a prefix that would reuse an id, is returned with
   the state unchanged."
  [state view saved at prefix trigger coverage]
  {:pre [(map? state) (vector? (get state :log)) (vector? (get state :pending))
         (map? view) (map? saved) (map? at) (integer? (get at :date))
         (string? prefix) (string? trigger) (or (= :unknown coverage) (= :checked coverage))]}
  (let [due (ob/due view saved)
        rows (ob/not-offered view saved)]
    (cond
      (map? due) (assoc due :state state)
      (map? rows) (assoc rows :state state)
      :else (boundary-with state view saved at prefix trigger coverage due rows))))

;; ---------------------------------------------------------------- after a move

(defn- reads-into [view move at-result os i pending]
  {:pre [(vector? os) (vector? pending) (integer? i) (<= 0 i) (<= i (count os))]
   :decreases (-' (count os) i)}
  (if (< i (count os))
    (let [found (ob/reads view move at-result (get (get os i) :need))]
      (if (map? found)
        found
        (recur view move at-result os (inc' i) (into pending found))))
    pending))

(defn after-move
  "OccasionRecord.reads for the Need of every open occasion, in opening
   order, added to :pending. No event. A refusal is returned with the
   state unchanged."
  [state view move at-result]
  {:pre [(map? state) (vector? (get state :log)) (vector? (get state :pending))
         (map? view) (map? move) (map? at-result) (integer? (get at-result :date))]}
  (let [found (reads-into view move at-result (open-occasions (get state :log) (get at-result :date))
                          0 (get state :pending))]
    (if (map? found)
      (assoc found :state state)
      {:status :ok :state {:log (get state :log) :pending found}})))

(defn after-operator-answers
  "Read the unseen portion of a saved mission's trail. Return the new
   state, appended events and number of trail entries read. Help recovered
   at the next click has that later click's date."
  [state trail cursor date]
  {:pre [(map? state) (vector? (get state :log)) (vector? trail)
         (integer? cursor) (<= 0 cursor) (integer? date)]}
  (let [n (count trail)]
    (if (< n cursor)
      {:status :refused :reason :occasion-trail :state state :events [] :trail cursor}
      (let [log (get state :log)
            open (open-occasions log date)
            m (count open)
            i cursor]
        ^{:decreases (-' n i)}
        (loop [i i events []]
          (if (= n i)
            {:status :ok :state (assoc state :log (into log events))
             :events events :trail i}
            (let [entry (get trail i)]
              (if (and (= :operator-answer (get entry 0)) (seq (get entry 5)))
                (let [restored (set (get entry 5))
                      j 0
                      added
                      ^{:decreases (-' m j)}
                      (loop [j j added events]
                        (if (= m j)
                          added
                          (let [o (get open j)
                                need (get o :need)
                                scope (get need :scope)
                                ;; The keeper records the answer and leaves its use unknown.
                                help {:id (get o :id) :need need :date date
                                      :receipt (get entry 3) :mark nil
                                      :use :unknown :predecessor nil}]
                            (recur (inc' j)
                                   (if (and (= :row (get scope 0))
                                            (contains? restored (get scope 1))
                                            (oc/relevant-help? o date help))
                                     (conj added [:helped help])
                                     added)))))]
                  (recur (inc' i) added))
                (recur (inc' i) events)))))))))
