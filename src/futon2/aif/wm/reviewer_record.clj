(ns futon2.aif.wm.reviewer-record
  "LifecycleTrustChoice at 7c29efa5d3. Keep audit evidence separate from
   reviewer-version trust and preserve the prefix on a computation refusal."
  (:require [futon2.aif.wm.reviewer-choice :as choice]
            [futon2.aif.wm.reviewer-table :as table]
            [futon2.aif.wm.reviewer-trust :as trust]))

(defn- refusal
  ([reason]
   {:pre []}
   {:status :refused :reason reason})
  ([reason record]
   {:pre []}
   {:status :refused :reason reason :record record}))

(defn- plain-map? [x]
  {:pre []}
  (and (map? x) (not (record? x)) (not (sorted? x))))

(defn- version? [x]
  {:pre []}
  (and (plain-map? x) (= 2 (count x))
       (string? (:reviewer x)) (string? (:instructions-hash x))))

(defn- judgment-key? [x]
  {:pre []}
  (and (plain-map? x) (table/key? x)))

(defn- receipt? [x]
  {:pre []}
  (and (plain-map? x) (plain-map? (:judgment x))
       (judgment-key? (get-in x [:judgment :id]))
       (table/receipt? x)))

(defn initial
  "LifecycleTrustChoice.initial."
  []
  {:pre []}
  {:table (trust/initial trust/provisional) :receipts [] :named false})

(defn learned
  "LifecycleTrustChoice.learned. The precision of the retained rate."
  [record]
  {:pre []}
  (let [t (when (plain-map? record) (:table record))
        rate (when (plain-map? t) (:rate t))]
    (if (plain-map? rate)
      (trust/precision trust/provisional rate)
      (refusal :invalid-trust-rate))))

(defn empty-book
  "LifecycleTrustChoice.emptyBook. Versions absent from the vector read as initial."
  []
  {:pre []}
  [])

(defn- position [book version]
  {:pre [(vector? book)]}
  (let [n (count book) i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (cond
        (= i n) nil
        (= version (:version (get book i))) i
        :else (recur (inc' i))))))

(defn- record-at [book index]
  {:pre []}
  (if (nil? index) (initial) (:trust (get book index))))

(defn trust-for
  "LifecycleTrustChoice.Book. Read a version from a validated book."
  [book version]
  {:pre []}
  (cond
    (not (version? version)) (refusal :invalid-reviewer-version)
    (not (vector? book)) (refusal :invalid-book)
    :else (record-at book (position book version))))

(defn- put-check [book index version record]
  {:pre [(vector? book)]}
  (let [entry {:version version :trust record}]
    (if (nil? index) (conj book entry) (assoc book index entry))))

(defn observe
  "LifecycleTrustChoice.observe. Keep the receipt that reaches the mark.
   A failed computation returns the original trust record with its reason."
  [record receipt options]
  {:pre []}
  (cond
    (not (receipt? receipt)) (refusal :invalid-receipt record)
    (not (and (plain-map? record) (plain-map? (:table record))
              (vector? (:receipts record)) (boolean? (:named record))))
    (refusal :invalid-trust-record record)
    (or (:named record) (table/seen? (get-in record [:table :seen]) (table/receipt-id receipt)))
    record
    :else
    (let [advanced (trust/update trust/provisional table/seed (:table record) receipt options)]
      (cond
        (= :indeterminate (:status advanced))
        (assoc (refusal :trust-indeterminate record) :detail (:reason advanced))
        (:status advanced)
        (assoc (refusal :trust-update-refused record) :detail (:reason advanced))
        :else
        (let [precision (learned (assoc record :table advanced))
              marked (if (:status precision) precision (choice/marked? precision))]
          (if (boolean? marked)
            {:table advanced :receipts (conj (:receipts record) receipt) :named marked}
            (refusal (:reason marked) record)))))))

(defn- duplicates? [items]
  {:pre [(vector? items)]}
  (let [n (count items) i 0]
    ^{:decreases (-' n i)}
    (loop [i i seen []]
      (cond
        (= i n) false
        (table/seen? seen (get items i)) true
        :else (recur (inc' i) (conj seen (get items i)))))))

(defn start-learning
  "LifecycleTrustChoice.startLearning. The caller supplies audit keys fixed
   before verdicts. An empty schedule accepts no audit."
  [scheduled]
  {:pre []}
  (cond
    (not (and (vector? scheduled) (every? judgment-key? scheduled)))
    (refusal :invalid-schedule)
    (duplicates? scheduled) (refusal :duplicate-scheduled-key)
    :else {:scheduled scheduled :audit (table/initial) :book (empty-book) :trust-seen []}))

(defn- learning-shape? [s]
  {:pre []}
  (and (plain-map? s) (= 4 (count s)) (vector? (:scheduled s))
       (plain-map? (:audit s)) (vector? (get-in s [:audit :seen]))
       (vector? (:book s)) (vector? (:trust-seen s))))

(defn accepted-audit
  "LifecycleTrustChoice.acceptedAudit. Check trust use before the schedule.
   A valid retry preserves the learning record itself."
  [s receipt]
  {:pre []}
  (cond
    (not (learning-shape? s)) (refusal :invalid-learning-record s)
    (not (receipt? receipt)) (refusal :invalid-receipt s)
    :else (let [key (table/receipt-id receipt)
                audit (:audit s)]
            (cond
              (table/seen? (:trust-seen s) key) (refusal :used-for-trust s)
              (not (table/seen? (:scheduled s) key)) (refusal :outside-audit-schedule s)
              (table/seen? (:seen audit) key) s
              :else (let [advanced (table/update audit receipt)]
                      (if (:status advanced)
                        (refusal (:reason advanced) s)
                        (assoc s :audit advanced)))))))

(defn record-check
  "LifecycleTrustChoice.recordCheck. Audit use comes before schedule
   protection, and both come before the no-op cases."
  [s version receipt options]
  {:pre []}
  (cond
    (not (learning-shape? s)) (refusal :invalid-learning-record s)
    (not (version? version)) (refusal :invalid-reviewer-version s)
    (not (receipt? receipt)) (refusal :invalid-receipt s)
    :else (let [key (table/receipt-id receipt)]
            (cond
              (table/seen? (get-in s [:audit :seen]) key) (refusal :used-for-audit s)
              (table/seen? (:scheduled s) key) (refusal :scheduled-for-audit s)
              :else
              (let [book (:book s)
                    index (position book version)
                    before (record-at book index)]
                (if (or (:named before) (table/seen? (:trust-seen s) key))
                  s
                  (let [after (observe before receipt options)]
                    (if (:status after)
                      (assoc after :record s)
                      (-> s
                          (assoc :book (put-check book index version after))
                          (assoc :trust-seen (conj (:trust-seen s) key)))))))))))

(defn- subset-keys? [xs ys]
  {:pre [(vector? xs) (vector? ys)]}
  (let [n (count xs) i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (or (= i n)
          (and (table/seen? ys (get xs i)) (recur (inc' i)))))))

(defn- disjoint-keys? [xs ys]
  {:pre [(vector? xs) (vector? ys)]}
  (let [n (count xs) i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (or (= i n)
          (and (not (table/seen? ys (get xs i))) (recur (inc' i)))))))

(defn- trust-entry-error [record trust-seen used]
  {:pre [(vector? trust-seen) (vector? used)]}
  (let [t (when (plain-map? record) (:table record))
        keys (when (plain-map? t) (:seen t))
        receipts (when (plain-map? record) (:receipts record))]
    (cond
      (not (and (plain-map? t) (= 3 (count record))
                (boolean? (:named record)) (vector? receipts)
                (vector? keys) (every? judgment-key? keys)))
      :invalid-trust-record
      (:status (learned record)) :invalid-trust-rate
      (duplicates? keys) :duplicate-trust-table-key
      (not (every? receipt? receipts)) :invalid-saved-receipt
      (not (subset-keys? (mapv table/receipt-id receipts) keys)) :receipt-not-in-table
      (duplicates? (mapv table/receipt-id receipts)) :duplicate-receipt-key
      (not (subset-keys? keys trust-seen)) :trust-key-not-seen
      (not (disjoint-keys? keys used)) :duplicate-key-across-versions
      :else nil)))

(defn- book-error [book trust-seen]
  {:pre [(vector? book) (vector? trust-seen)]}
  (let [n (count book) i 0]
    ^{:decreases (-' n i)}
    (loop [i i versions [] used []]
      (if (= i n)
        nil
        (let [entry (get book i)
              version (when (plain-map? entry) (:version entry))
              record (when (plain-map? entry) (:trust entry))]
          (cond
            (not (and (plain-map? entry) (= 2 (count entry)) (version? version)))
            :invalid-book-entry
            (table/seen? versions version) :duplicate-reviewer-version
            :else
            (let [reason (trust-entry-error record trust-seen used)]
              (if reason
                reason
                (recur (inc' i) (conj versions version)
                       (into used (get-in record [:table :seen])))))))))))

(defn valid?
  "LifecycleTrustChoice.LearningRecord.Valid plus the vector representation
   checks. Return true for a valid saved record or a named refusal."
  [s]
  {:pre []}
  (if (not (learning-shape? s))
    (refusal :invalid-learning-record)
    (let [schedule (:scheduled s)
          audit (:audit s)
          seen (:trust-seen s)
          reason (cond
                   (not (every? judgment-key? schedule)) :invalid-schedule
                   (duplicates? schedule) :duplicate-scheduled-key
                   (not (and (every? judgment-key? (:seen audit)) (table/table? audit)))
                   :invalid-audit-table
                   (duplicates? (:seen audit)) :duplicate-audit-key
                   (not (every? judgment-key? seen)) :invalid-trust-seen
                   (duplicates? seen) :duplicate-trust-seen-key
                   (not (subset-keys? (:seen audit) schedule)) :audit-key-not-scheduled
                   (not (disjoint-keys? schedule seen)) :scheduled-trust-key
                   :else (book-error (:book s) seen))]
      (if reason (refusal reason) true))))

(defn learn
  "LifecycleTrustChoice.learn. A call has :kind :audit or :trust and a
   :receipt. A trust call also supplies :version."
  [s call options]
  {:pre []}
  (if (not (plain-map? call))
    (refusal :invalid-learning-call s)
    (case (:kind call)
      :audit (accepted-audit s (:receipt call))
      :trust (record-check s (:version call) (:receipt call) options)
      (refusal :invalid-learning-call s))))

(def ^:private learning-refusals
  #{:used-for-audit :used-for-trust :scheduled-for-audit :outside-audit-schedule})

(defn saved-review-call
  "LifecycleTrustChoice.savedReviewCall. Use the version saved with the judgment."
  [version receipt]
  {:pre []}
  (cond
    (nil? version) nil
    (not (version? version)) (refusal :invalid-reviewer-version)
    :else {:kind :trust :version version :receipt receipt}))

(defn learn-saved-review
  "LifecycleTrustChoice.learnSavedReview. Policy refusals preserve the record
   as in learnStep. Malformed inputs and computation refusals are returned."
  [s version receipt options]
  {:pre []}
  (let [call (saved-review-call version receipt)]
    (cond
      (nil? call) s
      (:status call) (assoc call :record s)
      :else (let [result (learn s call options)]
              (if (contains? learning-refusals (:reason result)) s result)))))

(defn learn-all
  "LifecycleTrustChoice.learnAll. Collect named policy refusals by zero-based
   call index. On a failed computation return that index and the valid prefix."
  [s calls options]
  {:pre []}
  (if (not (vector? calls))
    (refusal :invalid-learning-calls s)
    (let [n (count calls) i 0]
      ^{:decreases (-' n i)}
      (loop [i i current s refused []]
        (if (= i n)
          {:record current :refusals refused}
          (let [result (learn current (get calls i) options)]
            (cond
              (not (:status result)) (recur (inc' i) result refused)
              (contains? learning-refusals (:reason result))
              (recur (inc' i) current (conj refused {:index i :reason (:reason result)}))
              :else (assoc (assoc result :index i) :refusals refused))))))))

(defn installs?
  "LifecycleTrustChoice.installs. A named version never installs a fresh approval."
  [record verdict]
  {:pre []}
  (if (and (plain-map? record) (:named record))
    false
    (let [precision (learned record)]
      (if (:status precision) precision (choice/installs? precision verdict)))))
