(ns futon2.aif.wm.reviewer-table
  "LifecycleReviewerTable at fa75aae1de. One pool learns the two adequacy words.
   No choice reads this table and no click changes. The joining unit must fix
   audits before verdicts and keep audit results separate from trust learning.
   This reader checks the supplied keys and receipts, not those two obligations."
  (:refer-clojure :exclude [update])
  (:require [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.pattern-use :as pattern]))

(defn- refused [reason]
  {:status :refused :reason reason})

(defn verdict? [v]
  {:pre []}
  (contains? #{:adequate :inadequate} v))

(defn- result? [o]
  (contains? #{:passing-witness :recorded-mismatch} o))

(defn- exact? [x]
  (or (integer? x) (ratio? x)))

(defn chance? [x]
  {:pre []}
  (and (exact? x) (<= 0 x) (<= x 1)))

(defn- positive-rational? [x]
  (and (exact? x) (pos? x)))

(defn- column? [x]
  (and (map? x) (= 2 (count x))
       (positive-rational? (:adequate x)) (positive-rational? (:inadequate x))))

(defn counts?
  "Counts. The two Boolean states each hold two positive concentrations."
  [c]
  {:pre []}
  (and (map? c) (= 2 (count c)) (column? (get c true)) (column? (get c false))))

(def seed
  "LifecycleReviewerTable.seed. Ten per state, from the provisional 9/10 instrument."
  {true {:adequate 9 :inadequate 1}
   false {:adequate 1 :inadequate 9}})

(defn law
  "LifecycleReviewerTable.law. Normalise one state's verdict column."
  [c b v]
  {:pre []}
  (cond
    (not (counts? c)) (refused :counts)
    (not (boolean? b)) (refused :state)
    (not (verdict? v)) (refused :verdict)
    :else (let [column (get c b)]
            (/ (get column v) (+' (:adequate column) (:inadequate column))))))

(defn state-bit
  "Read a supplied adequacy bit without truncating a wide vector index."
  [bits id]
  {:pre []}
  (cond
    (map? bits) (get bits id)
    (and (vector? bits) (integer? id) (<= 0 id) (< id (count bits))) (get bits id)
    :else nil))

(defn verdict-law
  "LifecycleReviewerTable.verdictLaw. The partial plan supplies its last
   question id, or nil. Bits address that id with an adequacy Boolean."
  [c last-question bits]
  {:pre []}
  (cond
    (not (counts? c)) (refused :counts)
    (nil? last-question) {:none-due 1 :adequate 0 :inadequate 0}
    (not (or (map? bits) (vector? bits))) (refused :bits)
    :else (let [b (state-bit bits last-question)]
            (if (boolean? b)
              {:none-due 0 :adequate (law c b :adequate) :inadequate (law c b :inadequate)}
              (refused :state)))))

(defn posterior
  "LifecycleReviewerTable.posterior."
  [c p v]
  {:pre []}
  (cond
    (not (counts? c)) (refused :counts)
    (not (chance? p)) (refused :prior)
    (not (verdict? v)) (refused :verdict)
    :else (let [yes (*' p (law c true v))
                no (*' (-' 1 p) (law c false v))]
            (/ yes (+' yes no)))))

(defn after-fault
  "LifecycleReviewerTable.afterFault. The second update uses the fixed instrument."
  [c p v]
  {:pre []}
  (let [b (posterior c p v)]
    (if (map? b) b (click/update b :recorded-mismatch))))

(defn estimate
  "LifecycleReviewerTable.estimate. Use only the later result and the fresh half prior."
  [o b]
  {:pre []}
  (cond
    (not (result? o)) (refused :result)
    (not (boolean? b)) (refused :state)
    :else (let [p (click/update 1/2 o)]
            (if b p (-' 1 p)))))

(defn- add-column [column v amount]
  (assoc column v (+' (get column v) amount)))

(defn add
  "LifecycleReviewerTable.add. One verdict row receives the two later-only weights."
  [c v o]
  {:pre []}
  (cond
    (not (counts? c)) (refused :counts)
    (not (verdict? v)) (refused :verdict)
    (not (result? o)) (refused :result)
    :else {true (add-column (get c true) v (estimate o true))
           false (add-column (get c false) v (estimate o false))}))

(defn- place? [x]
  (and (integer? x) (<= 0 x)))

(defn- named? [x]
  (and (string? x) (not= "" x)))

(defn key?
  "LifecycleReviewerTable.Key. Identity includes the judgment's trail index."
  [k]
  {:pre []}
  (and (map? k) (= 5 (count k)) (place? (:place k))
       (every? string? [(:mission k) (:row k) (:pin k) (:statement k)])))

(defn- judgment?
  "LifecycleReviewerTable.Judgment."
  [j]
  (and (map? j) (= 4 (count j)) (key? (:id j))
       (named? (:judge j)) (named? (:ticket j)) (verdict? (:word j))))

(defn independent?
  "LifecycleReviewerTable.independent. Receipt and identity must differ."
  [j n reader ticket]
  {:pre []}
  (and (judgment? j) (place? n) (< (get-in j [:id :place]) n)
       (named? reader) (not= (:judge j) reader)
       (named? ticket) (not= (:ticket j) ticket)))

(defn- source? [source o]
  (and (vector? source)
       (case (first source)
         :passed (and (= 2 (count source)) (string? (get source 1)) (= :passing-witness o))
         :fault (and (= 2 (count source)) (string? (get source 1)) (= :recorded-mismatch o))
         :reviewed (= 1 (count source))
         :operator (= 1 (count source))
         false)))

(defn receipt?
  "LifecycleReviewerTable.Receipt, including the conditions its readers guarantee."
  [r]
  {:pre []}
  (and (map? r) (= 6 (count r)) (result? (:result r))
       (source? (:source r) (:result r))
       (independent? (:judgment r) (:later r) (:reader r) (:ticket r))))

(defn receipt-id
  "LifecycleReviewerTable.Receipt.id."
  [r]
  {:pre []}
  (if (receipt? r) (get-in r [:judgment :id]) (refused :receipt)))

(defn- receipt [j source n who ticket o]
  {:judgment j :source source :later n :reader who :ticket ticket :result o})

(defn- ticket-of [e]
  (if (and (vector? e) (= 2 (count e))
           (contains? #{:external-judgment :independent-replay} (first e)))
    (get e 1)
    ""))

(defn- saved-header? [s]
  (and (map? s) (string? (get-in s [:mission :entry :id]))
       (vector? (:trail s)) (vector? (get s :splits []))))

(defn judgment-at
  "LifecycleReviewerTable.judgmentAt. Read the original breadcrumb and both
   omission sets. An explicit omission cannot train the original reviewer word."
  [s i]
  {:pre []}
  (cond
    (not (saved-header? s)) (refused :save)
    (not (place? i)) (refused :place)
    :else (let [entry (when (< i (count (:trail s))) (get (:trail s) i))
                crumb (get entry 1)
                o (:observation crumb)
                e (:evidence o)
                ticket (ticket-of (:evidence e))
                row (get-in crumb [:before :id])
                pin (:artifact-revision e)
                k {:mission (get-in s [:mission :entry :id]) :row row
                   :pin pin :statement (:proposal o) :place i}
                omitted (get entry 2)
                said (get entry 3)
                found (get entry 4)]
            (cond
              (not (and (vector? entry) (= :typing (first entry)))) (refused :no-typing)
              (not (and (key? k) (verdict? (:verdict o)) (verdict? said)
                        (set? omitted) (set? found) (string? (:author e))
                        (string? (get-in crumb [:before :place :reading :content-sha256]))))
              (refused :typing-shape)
              (or (seq omitted) (seq found)) (refused :omission)
              (not= (:verdict o) (first (click/typing-read said #{}))) (refused :changed-word)
              (not= row (:hole-id e)) (refused :wrong-row)
              (not= pin (get-in crumb [:before :place :reading :content-sha256])) (refused :wrong-pin)
              (not (and (named? (:judge e)) (not= (:author e) (:judge e)) (named? ticket)))
              (refused :typing-evidence)
              :else {:id k :judge (:judge e) :ticket ticket :word (:verdict o)}))))

(defn result-of
  "LifecycleReviewerTable.resultOf. A mismatch needs the separate statement diagnosis."
  [j n o audit]
  {:pre []}
  (let [ticket (ticket-of (:evidence o))
        id (:id j)
        who (:judge o)
        diagnosis (get-in audit [:review :diagnosis])
        result (:value o)
        rev (:artifact-revision o)]
    (cond
      (not (judgment? j)) (refused :judgment)
      (not (place? n)) (refused :place)
      (not (and (map? o) (string? rev) (string? (:author o)) (named? who)
                (result? result))) (refused :observation)
      (not= (:row id) (:hole-id o)) (refused :wrong-row)
      (or (= (:author o) who) (not (named? ticket))) (refused :fill-evidence)
      (= :passing-witness result)
      (if (independent? j n who ticket)
        (receipt j [:passed rev] n who ticket result)
        (refused :not-independent))
      (not= (:pin id) (:text-hash audit)) (refused :wrong-pin)
      (not (and (= :statement (:fault diagnosis)) (= who (:judge diagnosis))))
      (refused :no-statement-diagnosis)
      (not (independent? j n who (:receipt diagnosis))) (refused :not-independent)
      :else (receipt j [:fault rev] n who (:receipt diagnosis) result))))

(defn- fill-work
  "Copies the work shape produced by futon2.aif.wm.pattern-use/fill."
  [entry]
  (let [o (get entry 2)]
    {:row (:hole-id o) :statement (get entry 1)
     :result {:kind :fill :value (:value o) :revision (:artifact-revision o)}}))

(defn- witness [w witnesses]
  (let [i 0]
    ^{:decreases (-' (count witnesses) i)}
    (loop [i i]
      (when (< i (count witnesses))
        (let [a (get witnesses i)]
          (if (= w (:work a)) a (recur (inc' i))))))))

(defn- earlier-fill? [trail w n]
  (let [k (pattern/work-key w)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (if (= i n)
        false
        (let [e (get trail i)]
          (if (and (vector? e) (= :fill (first e)) (= k (pattern/work-key (fill-work e))))
            true
            (recur (inc' i))))))))

(defn from-work
  "LifecycleReviewerTable.fromWork. Use the first fill key and the ledger's typing source."
  [s ledger item]
  {:pre []}
  (let [n (get item 1)
        entry (get item 0)]
    (cond
      (not (saved-header? s)) (refused :save)
      (not (and (map? ledger) (vector? (:witnesses ledger)))) (refused :ledger)
      (not (and (vector? item) (= 2 (count item)) (place? n) (< n (count (:trail s)))
                (= entry (get (:trail s) n)))) (refused :trail-item)
      (not (and (vector? entry) (= :fill (first entry)))) (refused :no-fill)
      :else (let [w (fill-work entry)
                  u (:source (witness w (:witnesses ledger)))]
              (cond
                (not= :typing (get-in u [:purpose :kind])) (refused :no-typing-source)
                (earlier-fill? (:trail s) w n) (refused :duplicate-fill)
                :else (let [j (judgment-at s (:place u))]
                        (cond
                          (:status j) j
                          (not= (get-in j [:id :statement]) (:statement w)) (refused :wrong-statement)
                          (not= (get-in j [:id :row]) (:row w)) (refused :wrong-row)
                          :else (result-of j n (get entry 2) (get entry 6)))))))))

(defn- part-shape? [p]
  (and (map? p) (or (nil? (:built p))
                    (and (vector? (:built p)) (= 2 (count (:built p)))))))

(defn- split-shape? [s]
  (and (map? s) (vector? (get-in s [:original :trail]))
       (vector? (get-in s [:proposal :parts]))
       (every? part-shape? (get-in s [:proposal :parts]))))

(defn from-save
  "LifecycleReviewerTable.fromSave. Return qualifying receipts in trail order."
  [s]
  {:pre []}
  (if (not (and (saved-header? s) (every? vector? (:trail s))
                (every? split-shape? (get s :splits []))))
    (refused :save)
    (let [ledger (pattern/read-ledger s)
          trail (:trail s)
          i 0]
      ^{:decreases (-' (count trail) i)}
      (loop [i i out []]
        (if (= i (count trail))
          out
          (let [r (from-work s ledger [(get trail i) i])]
            (recur (inc' i) (if (:status r) out (conj out r)))))))))

(defn- check?
  "LifecycleReviewerTable.Check."
  [a]
  (and (map? a) (= 6 (count a)) (key? (:id a)) (place? (:later a))
       (string? (:reader a)) (string? (:ticket a))
       (boolean? (:operator a)) (verdict? (:word a))))

(defn from-check
  "LifecycleReviewerTable.fromCheck. Caller attests the independent check and its clock."
  [s a]
  {:pre []}
  (if (not (check? a))
    (refused :check)
    (let [j (judgment-at s (get-in a [:id :place]))
          n (:later a)
          who (:reader a)
          ticket (:ticket a)]
      (cond
        (:status j) j
        (not= (:id j) (:id a)) (refused :wrong-judgment)
        (not (independent? j n who ticket)) (refused :not-independent)
        :else (receipt j (if (:operator a) [:operator] [:reviewed]) n who ticket
                       (if (= :adequate (:word a)) :passing-witness :recorded-mismatch))))))

(defn table?
  "LifecycleReviewerTable.Table. A vector represents a finite set of judgment keys."
  [t]
  {:pre []}
  (and (map? t) (= 2 (count t)) (counts? (:counts t))
       (vector? (:seen t)) (every? key? (:seen t))))

(defn initial
  "LifecycleReviewerTable.initial."
  []
  {:pre []}
  {:counts seed :seen []})

(defn seen?
  "Membership by the whole judgment key. A non-vector has no key."
  [keys k]
  {:pre []}
  (if (vector? keys)
    (let [i 0]
      ^{:decreases (-' (count keys) i)}
      (loop [i i]
        (cond
          (= i (count keys)) false
          (= k (get keys i)) true
          :else (recur (inc' i)))))
    false))

(defn update
  "LifecycleReviewerTable.update. The first receipt for a key wins."
  [t r]
  {:pre []}
  (cond
    (not (table? t)) (refused :table)
    (not (receipt? r)) (refused :receipt)
    :else (let [id (receipt-id r)]
            (if (seen? (:seen t) id)
              t
              {:counts (add (:counts t) (get-in r [:judgment :word]) (:result r))
               :seen (conj (:seen t) id)}))))

(defn carry
  "LifecycleReviewerTable.carry. Fold in supplied receipt order."
  [t rs]
  {:pre []}
  (cond
    (not (table? t)) (refused :table)
    (not (and (vector? rs) (every? receipt? rs))) (refused :receipts)
    :else (let [i 0]
            ^{:decreases (-' (count rs) i)}
            (loop [i i acc t]
              (if (= i (count rs))
                acc
                (recur (inc' i) (update acc (get rs i))))))))

(defn- included? [xs ys]
  (let [i 0]
    ^{:decreases (-' (count xs) i)}
    (loop [i i]
      (cond
        (= i (count xs)) true
        (seen? ys (get xs i)) (recur (inc' i))
        :else false))))

(defn audited
  "LifecycleReviewerTable.audited. Match exactly the scheduled key set.
   The caller attests the schedule was set before the original verdicts."
  [scheduled rs]
  {:pre []}
  (cond
    (not (and (vector? scheduled) (every? key? scheduled))) (refused :schedule)
    (not (and (vector? rs) (every? receipt? rs))) (refused :receipts)
    :else (let [ids (mapv receipt-id rs)]
            (if (and (included? scheduled ids) (included? ids scheduled))
              rs
              []))))
