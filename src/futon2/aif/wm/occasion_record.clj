(ns futon2.aif.wm.occasion-record
  "DarkTower.WarMachine.OccasionRecord (mathlib4 5e0da7e317): the record of
   occasions for work and of the operator's help, and its counts. It sits
   beside a click record. No choice and no learning reads it. Dates, occasion
   ids and evidence places come from the caller.

   A log is a vector of events in the order written:
     [:opened Opening] | [:closed Closing] | [:helped Help].
   Need      {:mission s :scope [:row s]|[:other s]
              :kind :fit|:typing|:work|[:other s]
              :version [:text hash]|[:statement text-hash words]}
   Place     {:click s :move n-or-nil :trail n-or-nil}
   Reading   {:date n :place Place}
   Opening   {:id s :need Need :at-boundary Reading :trigger s}
   Witness   {:need Need :result Reading :credit Place-or-nil}
   Closing   {:id s :date n :disposition D}, D is
             [:done Witness :unknown|:checked] | [:withdrawn s] | [:superseded s]
   Help      {:id s :need Need :date n :receipt s
              :mark nil|:clarify|:explain|:disagree
              :use :unknown|:unused|[:used Place] :predecessor s-or-nil}
   Period    {:start n :end-exclusive n :cutoff n}
   Outcomes keep the Lean's names as keywords: :alone :with-help :still-open
   :withdrawn-or-superseded :help-unknown. Words for a reader come only from
   outcome-words.")

;; ---------------------------------------------------------------- reading

(defn- prefix [k path]
  (if (nil? path) nil (into [k] path)))

(defn- plain-map?
  "A map whose keyword lookups cannot throw: a sorted map with string or
   number keys throws on get with a keyword, so it is refused."
  [x]
  (and (map? x) (not (sorted? x))))

(defn- nat? [x]
  (and (integer? x) (<= 0 x)))

(defn- optional-nat? [x]
  (or (nil? x) (nat? x)))

(defn- tagged-text? [v tag]
  (and (vector? v) (= 2 (count v)) (= tag (get v 0)) (string? (get v 1))))

(defn- scope-problem [s]
  (if (or (tagged-text? s :row) (tagged-text? s :other)) nil [:scope]))

(defn- kind-problem [k]
  (if (or (= :fit k) (= :typing k) (= :work k) (tagged-text? k :other)) nil [:kind]))

(defn- version-problem [v]
  (if (or (tagged-text? v :text)
          (and (vector? v) (= 3 (count v)) (= :statement (get v 0))
               (string? (get v 1)) (string? (get v 2))))
    nil
    [:version]))

(defn- need-problem [n]
  (cond
    (not (plain-map? n)) []
    (not (string? (get n :mission))) [:mission]
    :else (or (scope-problem (get n :scope)) (kind-problem (get n :kind))
              (version-problem (get n :version)))))

(defn- read-need [n]
  {:mission (get n :mission) :scope (get n :scope) :kind (get n :kind) :version (get n :version)})

(defn- place-problem [p]
  (cond
    (not (plain-map? p)) []
    (not (string? (get p :click))) [:click]
    (not (optional-nat? (get p :move))) [:move]
    (not (optional-nat? (get p :trail))) [:trail]
    :else nil))

(defn- read-place [p]
  {:click (get p :click) :move (get p :move) :trail (get p :trail)})

(defn- reading-problem [r]
  (cond
    (not (plain-map? r)) []
    (not (nat? (get r :date))) [:date]
    :else (prefix :place (place-problem (get r :place)))))

(defn- read-reading [r]
  {:date (get r :date) :place (read-place (get r :place))})

(defn- opening-problem [o]
  (cond
    (not (plain-map? o)) []
    (not (string? (get o :id))) [:id]
    (not (string? (get o :trigger))) [:trigger]
    :else (or (prefix :need (need-problem (get o :need)))
              (prefix :at-boundary (reading-problem (get o :at-boundary))))))

(defn- read-opening [o]
  {:id (get o :id) :need (read-need (get o :need))
   :at-boundary (read-reading (get o :at-boundary)) :trigger (get o :trigger)})

(defn- witness-problem [w]
  (cond
    (not (plain-map? w)) []
    (not (or (nil? (get w :credit)) (nil? (place-problem (get w :credit))))) [:credit]
    :else (or (prefix :need (need-problem (get w :need)))
              (prefix :result (reading-problem (get w :result))))))

(defn- read-credit [p]
  (if (nil? p) nil (read-place p)))

(defn- read-witness [w]
  {:need (read-need (get w :need)) :result (read-reading (get w :result))
   :credit (read-credit (get w :credit))})

(defn- coverage? [c]
  (or (= :unknown c) (= :checked c)))

(defn- ended-problem [d]
  (cond
    (< 2 (count d)) [:size]
    (not (string? (get d 1))) [:reason]
    :else nil))

(defn- disposition-problem [d]
  (cond
    (not (vector? d)) []
    (or (= :withdrawn (get d 0)) (= :superseded (get d 0))) (ended-problem d)
    (not (= :done (get d 0))) [:tag]
    (not (or (= 2 (count d)) (= 3 (count d)))) [:size]
    (not (or (= 2 (count d)) (coverage? (get d 2)))) [:coverage]
    :else (prefix :witness (witness-problem (get d 1)))))

(defn- read-disposition
  "Disposition.done's coverage defaults to unknown, as in the Lean."
  [d]
  (if (= :done (get d 0))
    [:done (read-witness (get d 1)) (if (= 2 (count d)) :unknown (get d 2))]
    [(get d 0) (get d 1)]))

(defn- closing-problem [c]
  (cond
    (not (plain-map? c)) []
    (not (string? (get c :id))) [:id]
    (not (nat? (get c :date))) [:date]
    :else (prefix :disposition (disposition-problem (get c :disposition)))))

(defn- read-closing [c]
  {:id (get c :id) :date (get c :date) :disposition (read-disposition (get c :disposition))})

(defn- mark? [m]
  (or (nil? m) (= :clarify m) (= :explain m) (= :disagree m)))

(defn- use-problem [u]
  (cond
    (= :unknown u) nil
    (= :unused u) nil
    (and (vector? u) (= 2 (count u)) (= :used (get u 0))) (prefix :evidence (place-problem (get u 1)))
    :else []))

(defn- read-use [u]
  (if (vector? u) [:used (read-place (get u 1))] u))

(defn- help-problem [h]
  (cond
    (not (plain-map? h)) []
    (not (string? (get h :id))) [:id]
    (not (nat? (get h :date))) [:date]
    (not (string? (get h :receipt))) [:receipt]
    (not (mark? (get h :mark))) [:mark]
    (not (or (nil? (get h :predecessor)) (string? (get h :predecessor)))) [:predecessor]
    :else (or (prefix :need (need-problem (get h :need)))
              (prefix :use (use-problem (get h :use))))))

(defn- read-help
  "An absent predecessor reads as none."
  [h]
  {:id (get h :id) :need (read-need (get h :need)) :date (get h :date)
   :receipt (get h :receipt) :mark (get h :mark) :use (read-use (get h :use))
   :predecessor (get h :predecessor)})

(defn- event-problem [e]
  (cond
    (not (and (vector? e) (= 2 (count e)))) [:event]
    (= :opened (get e 0)) (prefix :opened (opening-problem (get e 1)))
    (= :closed (get e 0)) (prefix :closed (closing-problem (get e 1)))
    (= :helped (get e 0)) (prefix :helped (help-problem (get e 1)))
    :else [:event :tag]))

(defn- read-event [e]
  (case (get e 0)
    :opened [:opened (read-opening (get e 1))]
    :closed [:closed (read-closing (get e 1))]
    :helped [:helped (read-help (get e 1))]
    [:event (get e 0)]))

(defn- read-from [saved i out]
  {:pre [(vector? saved) (integer? i) (<= 0 i) (<= i (count saved))]
   :decreases (-' (count saved) i)}
  (if (< i (count saved))
    (let [problem (event-problem (get saved i))]
      (if (nil? problem)
        (recur saved (inc' i) (conj out (read-event (get saved i))))
        {:status :refused :reason :malformed-event :index i :field problem}))
    {:status :ok :log out}))

(defn read-log
  "OccasionRecord.Log read from its saved form. A malformed event is refused
   with its index and the path of the field at fault; nothing is thrown.
   Keys outside the stated fields are dropped."
  [saved]
  (if (vector? saved)
    (read-from saved 0 [])
    {:status :refused :reason :malformed-log :index nil :field []}))

;; ---------------------------------------------------------------- events

(defn- event-body [e]
  (get e 1))

(defn- opened? [e]
  (= :opened (get e 0)))

(defn- helped? [e]
  (= :helped (get e 0)))

(defn opening
  "OccasionRecord.opening."
  [e]
  {:pre [(vector? e)]}
  (if (opened? e) (get e 1) nil))

(defn openings
  "OccasionRecord.openings. The first opening owns its id throughout the log."
  [log]
  {:pre [(vector? log)]}
  (mapv event-body (filterv opened? log)))

(defn- first-with-id [os id i]
  {:pre [(vector? os) (integer? i) (<= 0 i) (<= i (count os))]
   :decreases (-' (count os) i)}
  (if (< i (count os))
    (if (= id (get (get os i) :id)) (get os i) (recur os id (inc' i)))
    nil))

(defn first-opening
  "OccasionRecord.firstOpening."
  [log id]
  {:pre [(vector? log)]}
  (first-with-id (openings log) id 0))

(defn opens-id?
  "OccasionRecord.opensId."
  [id e]
  {:pre [(vector? e)]}
  (and (opened? e) (= id (get (get e 1) :id))))

(defn- index-opening [log id i]
  {:pre [(vector? log) (integer? i) (<= 0 i) (<= i (count log))]
   :decreases (-' (count log) i)}
  (if (< i (count log))
    (if (opens-id? id (get log i)) i (recur log id (inc' i)))
    i))

(defn- copy-from [log i out]
  {:pre [(vector? log) (integer? i) (<= 0 i) (<= i (count log))]
   :decreases (-' (count log) i)}
  (if (< i (count log))
    (recur log (inc' i) (conj out (get log i)))
    out))

(defn after-opening
  "OccasionRecord.afterOpening. The events after the first opening of id."
  [id log]
  {:pre [(vector? log)]}
  (let [i (index-opening log id 0)]
    (if (< i (count log)) (copy-from log (inc' i) []) [])))

;; ---------------------------------------------------------------- one occasion

(defn- opened-on [o]
  (get (get o :at-boundary) :date))

(defn- witness-fits? [o date w]
  (let [result (get (get w :result) :date)]
    (and (= (get w :need) (get o :need))
         (<= (opened-on o) result) (<= result date)
         (or (not= :work (get (get o :need) :kind)) (some? (get w :credit))))))

(defn can-close?
  "OccasionRecord.canClose. A witness must belong to this occasion; work
   also needs credit. Withdrawal and supersession need only id and dates."
  [o cutoff c]
  {:pre [(map? o) (integer? cutoff) (map? c)]}
  (let [date (get c :date)
        d (get c :disposition)]
    (and (= (get c :id) (get o :id))
         (<= (opened-on o) date) (<= date cutoff)
         (if (= :done (get d 0)) (witness-fits? o date (get d 1)) true))))

(defn relevant-help?
  "OccasionRecord.relevantHelp."
  [o closing h]
  {:pre [(map? o) (integer? closing) (map? h)]}
  (and (nil? (get h :predecessor))
       (= (get h :id) (get o :id))
       (= (get h :need) (get o :need))
       (not= "" (get h :receipt))
       (<= (opened-on o) (get h :date))
       (<= (get h :date) closing)))

(defn used?
  "OccasionRecord.used."
  [h]
  {:pre [(map? h)]}
  (let [u (get h :use)]
    (and (vector? u) (= :used (get u 0)))))

(defn untested?
  "OccasionRecord.untested."
  [h]
  {:pre [(map? h)]}
  (= :unknown (get h :use)))

(defn- or-used [seen h]
  (or seen (used? h)))

(defn- or-untested [seen h]
  (or seen (untested? h)))

(defn- or-unused [seen h]
  (or seen (= :unused (get h :use))))

(defn closed-outcome
  "OccasionRecord.closedOutcome."
  [o prior c]
  {:pre [(vector? prior)]}
  (let [d (get c :disposition)]
    (if (= :done (get d 0))
      (let [relevant (filterv (fn [h] (relevant-help? o (get c :date) h)) prior)]
        (cond
          (reduce or-used false relevant) :with-help
          (and (= :checked (get d 2)) (not (reduce or-untested false relevant))) :alone
          :else :help-unknown))
      :withdrawn-or-superseded)))

(defn- finish-from [o cutoff prior log i]
  {:pre [(vector? prior) (vector? log) (integer? i) (<= 0 i) (<= i (count log))]
   :decreases (-' (count log) i)}
  (if (< i (count log))
    (let [e (get log i)]
      (cond
        (and (= :closed (get e 0)) (can-close? o cutoff (get e 1))) (closed-outcome o prior (get e 1))
        (helped? e) (recur o cutoff (conj prior (get e 1)) log (inc' i))
        :else (recur o cutoff prior log (inc' i))))
    :still-open))

(defn finish
  "OccasionRecord.finish. The first applicable closing decides, by list
   order even when dates differ. Help seen before it is carried along."
  [o cutoff prior log]
  {:pre [(vector? prior) (vector? log)]}
  (finish-from o cutoff prior log 0))

(defn outcome
  "OccasionRecord.outcome."
  [log cutoff o]
  {:pre [(vector? log)]}
  (finish o cutoff [] (after-opening (get o :id) log)))

;; ---------------------------------------------------------------- periods

(defn in-period?
  "OccasionRecord.inPeriod. Start inclusive, end exclusive, at or before the cutoff."
  [p o]
  {:pre [(map? p) (map? o)]}
  (let [d (opened-on o)]
    (and (<= (get p :start) d) (< d (get p :end-exclusive)) (<= d (get p :cutoff)))))

(defn- distinct-ids [os i seen out]
  {:pre [(vector? os) (integer? i) (<= 0 i) (<= i (count os))]
   :decreases (-' (count os) i)}
  (if (< i (count os))
    (let [id (get (get os i) :id)]
      (if (contains? seen id)
        (recur os (inc' i) seen out)
        (recur os (inc' i) (conj seen id) (conj out id))))
    out))

(defn cohort
  "OccasionRecord.cohort. Ids whose first opening falls in the period, in
   the order of their first opening (the Lean's Finset has no order)."
  [log p]
  {:pre [(vector? log) (map? p)]}
  (filterv (fn [id] (in-period? p (first-opening log id))) (distinct-ids (openings log) 0 #{} [])))

(defn keeps?
  "OccasionRecord.keeps."
  [id e]
  {:pre [(vector? e)]}
  (if (= :closed (get e 0)) (not= id (get (get e 1) :id)) true))

(defn skipped
  "OccasionRecord.skipped. Remove the closings of this id and nothing else."
  [log id]
  {:pre [(vector? log)]}
  (filterv (fn [e] (keeps? id e)) log))

;; ---------------------------------------------------------------- earlier steps on the row

(defn closes-at?
  "OccasionRecord.closesAt."
  [o cutoff e]
  {:pre [(map? o) (integer? cutoff) (vector? e)]}
  (and (= :closed (get e 0)) (can-close? o cutoff (get e 1))))

(defn- until-opening [log id i out]
  {:pre [(vector? log) (integer? i) (<= 0 i) (<= i (count log))]
   :decreases (-' (count log) i)}
  (if (and (< i (count log)) (not (opens-id? id (get log i))))
    (recur log id (inc' i) (conj out (get log i)))
    out))

(defn pre-opening
  "OccasionRecord.preOpening. Events before the first opening of o's id."
  [log o]
  {:pre [(vector? log)]}
  (until-opening log (get o :id) 0 []))

(defn- until-closing [log o cutoff i out]
  {:pre [(vector? log) (integer? i) (<= 0 i) (<= i (count log))]
   :decreases (-' (count log) i)}
  (if (and (< i (count log)) (not (closes-at? o cutoff (get log i))))
    (recur log o cutoff (inc' i) (conj out (get log i)))
    out))

(defn pre-closing
  "OccasionRecord.preClosing. Events before the opening, then those after
   it up to the first applicable closing."
  [log o cutoff]
  {:pre [(vector? log)]}
  (into (pre-opening log o) (until-closing (after-opening (get o :id) log) o cutoff 0 [])))

(defn- closing-in [log o cutoff i]
  {:pre [(vector? log) (integer? i) (<= 0 i) (<= i (count log))]
   :decreases (-' (count log) i)}
  (if (< i (count log))
    (if (closes-at? o cutoff (get log i)) (get (get log i) 1) (recur log o cutoff (inc' i)))
    nil))

(defn first-close
  "OccasionRecord.firstClose."
  [log o cutoff]
  {:pre [(vector? log)]}
  (closing-in (after-opening (get o :id) log) o cutoff 0))

(defn same-row?
  "OccasionRecord.sameRow."
  [a b]
  {:pre [(map? a) (map? b)]}
  (let [sa (get a :scope)
        sb (get b :scope)]
    (and (= :row (get sa 0)) (= :row (get sb 0))
         (= (get a :mission) (get b :mission)) (= (get sa 1) (get sb 1)))))

(defn- opening-id [o]
  (get o :id))

(defn predecessors
  "OccasionRecord.predecessors. Earlier openings of the same mission and
   row, any kind or version, each read as its id's first opening there.
   An id opened twice before appears twice, as in the Lean."
  [log o]
  {:pre [(vector? log)]}
  (let [before (pre-opening log o)]
    (filterv (fn [p] (same-row? (get p :need) (get o :need)))
             (mapv (fn [id] (first-opening before id)) (mapv opening-id (openings before))))))

(defn help-events
  "OccasionRecord.helpEvents."
  [log]
  {:pre [(vector? log)]}
  (mapv event-body (filterv helped? log)))

(defn- linked-help? [o date p h]
  (and (= (get h :id) (get o :id)) (= (get h :need) (get o :need))
       (= (get h :predecessor) (get p :id)) (<= (get h :date) date)))

(defn- linked-from [hs o date p i out]
  {:pre [(vector? hs) (integer? i) (<= 0 i) (<= i (count hs))]
   :decreases (-' (count hs) i)}
  (if (< i (count hs))
    (recur hs o date p (inc' i) (if (linked-help? o date p (get hs i)) (conj out (get hs i)) out))
    out))

(defn linked
  "OccasionRecord.linked. Help on o that names p as its predecessor, dated
   no later than date."
  [hs o date p]
  {:pre [(vector? hs)]}
  (linked-from hs o date p 0 []))

(defn- blocks? [p date h]
  (and (or (relevant-help? p date h)
           (and (= (get h :id) (get p :id)) (= (get h :need) (get p :need))
                (some? (get h :predecessor)) (<= (get h :date) date)))
       (or (used? h) (untested? h))))

(defn- any-block [hs p date i]
  {:pre [(vector? hs) (integer? i) (<= 0 i) (<= i (count hs))]
   :decreases (-' (count hs) i)}
  (if (< i (count hs))
    (if (blocks? p date (get hs i)) true (recur hs p date (inc' i)))
    false))

(defn clears?
  "OccasionRecord.clears. An unused link clears. Otherwise the
   predecessor's own outcome at the date, not carried: no recorded help
   clears; withdrawn or superseded clears only without used or unresolved
   help on its record."
  [before hs o date p]
  {:pre [(vector? before) (vector? hs)]}
  (or (reduce or-unused false (linked hs o date p))
      (case (outcome before date p)
        :alone true
        :withdrawn-or-superseded (not (any-block hs p date 0))
        false)))

(defn with-predecessors
  "OccasionRecord.withPredecessors."
  [own used clear]
  {:pre [(keyword? own) (boolean? used) (boolean? clear)]}
  (case own
    (:alone :help-unknown) (cond
                             used :with-help
                             (and (= :alone own) clear) :alone
                             :else :help-unknown)
    own))

(defn- any-linked-used [ps hs o date i]
  {:pre [(vector? ps) (vector? hs) (integer? i) (<= 0 i) (<= i (count ps))]
   :decreases (-' (count ps) i)}
  (if (< i (count ps))
    (if (reduce or-used false (linked hs o date (get ps i))) true (recur ps hs o date (inc' i)))
    false))

(defn- all-clear [ps before hs o date i]
  {:pre [(vector? ps) (vector? hs) (integer? i) (<= 0 i) (<= i (count ps))]
   :decreases (-' (count ps) i)}
  (if (< i (count ps))
    (if (clears? before hs o date (get ps i)) (recur ps before hs o date (inc' i)) false)
    true))

(defn- carried-with [log cutoff o own c]
  (let [before (pre-closing log o cutoff)
        hs (help-events before)
        ps (predecessors log o)]
    (with-predecessors own
      (any-linked-used ps hs o (get c :date) 0)
      (all-clear ps before hs o (get c :date) 0))))

(defn carried-outcome
  "OccasionRecord.carriedOutcome. Help reaches a step from the earlier
   steps on its row one level back only."
  [log cutoff o]
  {:pre [(vector? log)]}
  (let [own (outcome log cutoff o)
        c (first-close log o cutoff)]
    (if (nil? c) own (carried-with log cutoff o own c))))

;; ---------------------------------------------------------------- counts

(defn status
  "OccasionRecord.status."
  [log p id]
  {:pre [(vector? log) (map? p)]}
  (let [o (first-opening log id)]
    (if (nil? o) :still-open (carried-outcome log (get p :cutoff) o))))

(defn- statuses [log p]
  (mapv (fn [id] (status log p id)) (cohort log p)))

(defn- tally [ss k]
  (reduce (fn [n s] (if (= s k) (inc' n) n)) 0 ss))

(defn outcome-count
  "OccasionRecord.count (renamed: a definition may not be named like a core function)."
  [log p k]
  {:pre [(vector? log) (map? p)]}
  (tally (statuses log p) k))

(defn counts
  "OccasionRecord.counts. Needed is the cohort's size; the five outcomes
   partition it (OccasionRecord.totals)."
  [log p]
  {:pre [(vector? log) (map? p)]}
  (let [ss (statuses log p)]
    {:needed (count ss) :alone (tally ss :alone) :with-help (tally ss :with-help)
     :still-open (tally ss :still-open)
     :withdrawn-or-superseded (tally ss :withdrawn-or-superseded)
     :help-unknown (tally ss :help-unknown)}))

(defn rate
  "OccasionRecord.rate. An exact ratio, or nil when nothing was needed."
  [c]
  {:pre [(map? c)]}
  (if (zero? (get c :needed)) nil (/ (get c :alone) (get c :needed))))

(defn possible-rate
  "OccasionRecord.possibleRate."
  [c]
  {:pre [(map? c)]}
  (if (zero? (get c :needed)) nil (/ (+' (get c :alone) (get c :help-unknown)) (get c :needed))))

;; ---------------------------------------------------------------- words

(defn outcome-words
  "The only words a reader is shown for the five outcomes (ruling on item
   117, claude-67 02:14 UTC 2027-01-02): the ending the Lean calls alone is
   \"no recorded help on this step\"; no label says it otherwise."
  [k]
  (case k
    :alone "no recorded help on this step"
    :with-help "the operator's help was recorded and used on this step"
    :still-open "still open"
    :withdrawn-or-superseded "withdrawn or superseded"
    :help-unknown "not known whether the operator's help was used on this step"
    {:status :refused :reason :unknown-outcome :outcome k}))
