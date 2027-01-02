(ns futon2.aif.wm.pattern-offers
  "PatternOffers.fromMove at mathlib4 e47b2b3dc8. Read the supplied move's
   original view and the two saves. A missing judgment is not a verdict.
   Whole-request answers belong to the request. Refused replies remain
   in the save. Only a real move with its own view establishes that the
   judged patterns were offered."
  (:require [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.pattern-use :as use]
            [futon2.aif.wm.request-table :as request]))

(defn- plain-map? [value]
  (and (map? value) (not (record? value))))

(defn- key-pair? [value]
  (and (vector? value) (= 2 (count value))
       (string? (get value 0)) (string? (get value 1))))

(defn- listing? [entry]
  (and (plain-map? entry) (key-pair? (get entry :key))))

(defn- row? [row]
  (let [hole (get row :hole)
        typing (get hole :typing)]
    (and (string? (get hole :id))
         (vector? (get row :needs))
         (case (get typing :kind)
           :untyped true
           (:typed :filled) (string? (get typing :statement))
           false))))

(defn- split-part? [part]
  (and (string? (get part :id)) (string? (get part :statement))
       (or (nil? (get part :built)) (vector? (get part :built)))))

(defn- split-entry? [entry]
  (let [proposal (get entry :proposal)
        parts (get proposal :parts)
        pattern (get-in proposal [:fit 0 :pattern])]
    (and (vector? (get-in entry [:original :trail]))
         (boolean? (get entry :accepted))
         (vector? parts) (every? split-part? parts)
         (or (nil? pattern) (key-pair? pattern)))))

(defn- fit-entry? [entry]
  (let [note (get entry 1)
        judgment (get note :judgment)
        comparison (get entry 3)]
    (and (<= 3 (count entry)) (<= (count entry) 4)
         (string? (get note :row)) (string? (get note :text-hash))
         (key-pair? (get note :pattern)) (string? (get note :judge))
         (string? (get note :fitter)) (some? (click/read-fit-reply judgment))
         (contains? #{:fits :does-not :could-not-say} (get entry 2))
         (or (nil? comparison) (set? comparison)))))

(defn- history-entry? [entry]
  (and (vector? entry)
       (case (get entry 0)
         :fitted (fit-entry? entry)
         :typing (let [pattern (get-in entry [1 :observation :pattern])]
                   (or (nil? pattern) (key-pair? pattern)))
         true)))

(defn- before? [saved]
  (let [mission (get saved :mission)
        rows (get mission :rows)
        want (get mission :want-of)
        trail (get saved :trail)
        splits (get saved :splits [])]
    (and (plain-map? saved)
         (string? (get-in mission [:entry :id]))
         (set? (get mission :stated))
         (plain-map? want) (every? set? (vals want))
         (vector? rows) (every? row? rows)
         (vector? trail) (every? history-entry? trail)
         (vector? splits) (every? split-entry? splits))))

(defn- offers [view before row]
  (let [library (get view :library)
        answered (set (click/answered row (get view :text-hash) before))
        n (count library)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i out []]
      (if (= n i)
        out
        (let [key (get (get library i) :key)]
          (recur (inc' i) (if (contains? answered (get key 1)) out (conj out key))))))))

(defn- in-use [before row]
  (let [typing (get-in (click/find-row before row) [:hole :typing])
        claim (get typing :statement)]
    (when (contains? #{:typed :filled} (get typing :kind))
      (get (use/owner (get (use/read-ledger before) :uses) {:row row :statement claim})
           :pattern))))

(defn- owed-before [before row]
  (let [held (click/finish before)
        wanted (get-in before [:mission :want-of row])]
    (into #{} (remove (fn [fact] (contains? held fact))) wanted)))

(defn- result-coverage [value]
  (case value
    :full :full
    :part :part
    :none-fits :nothing
    nil))

(defn- word [row owed entry place]
  (let [note (get entry 1)
        judgment (get note :judgment)]
    (cond
      (not (fit-entry? entry)) {:status :refused :reason :invalid-fit-judgment :place place}
      (not= row (get note :row)) nil
      :else
      (let [reading (request/reading row owed entry)]
        (if (map? reading)
          {:status :refused :reason (get reading :refusal) :place place}
          {:place place :pattern (get note :pattern) :judge (get note :judge)
           :said (get judgment :said) :verdict (get entry 2) :words (get judgment :words)
           :coverage (result-coverage reading)})))))

(defn- request-answer [row hash entry place]
  (let [note (get entry 1)
        id (get note :row)
        text (get note :text-hash)
        fitter (get note :fitter)
        tension (get note :tension)]
    (cond
      (not (and (= 2 (count entry)) (string? id) (string? text)
                (string? fitter) (string? tension)))
      {:status :refused :reason :invalid-none-fits :place place}
      (and (= row id) (= hash text)) {:fitter fitter :tension tension}
      :else nil)))

(defn- judgment-key [judgment]
  (get judgment :pattern))

(defn- unanswered [offered judged]
  (let [keys (mapv judgment-key judged)
        n (count offered)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i out []]
      (if (= n i)
        out
        (let [key (get offered i)]
          (recur (inc' i) (if (some (fn [found] (= key found)) keys) out (conj out key))))))))

(defn- stored-judgment? [j]
  (and (plain-map? j)
       (integer? (get j :place)) (<= 0 (get j :place))
       (key-pair? (get j :pattern))
       (string? (get j :judge)) (string? (get j :words))
       (contains? #{:fits :does-not :could-not-say} (get j :said))
       (contains? #{:fits :does-not :could-not-say} (get j :verdict))
       (contains? #{nil :full :part :nothing} (get j :coverage))))

(defn restore
  "Restore omitted not-judged pairs in offered order. Keep a saved refusal
   as-is. Refuse an unreadable record shape by name."
  [record]
  {:pre []}
  (let [offered (get record :offered)
        judged (get record :judged)
        current (get record :in-use)
        answer (get record :answer)]
    (cond
      (and (plain-map? record) (= :refused (get record :status))) record
      (and (plain-map? record)
           (string? (get record :click)) (integer? (get record :move)) (<= 0 (get record :move))
           (string? (get record :mission)) (string? (get record :row)) (string? (get record :text-hash))
           (vector? offered) (every? key-pair? offered)
           (vector? judged) (every? stored-judgment? judged)
           (or (nil? current) (key-pair? current))
           (or (nil? answer) (and (plain-map? answer)
                                 (string? (get answer :fitter)) (string? (get answer :tension)))))
      (assoc record :not-judged (unanswered offered judged))
      :else {:status :refused :reason :invalid-offers-record})))

(defn- added [trail start row hash owed]
  (let [n (count trail)
        i start]
    ^{:decreases (-' n i)}
    (loop [i i judged [] answer nil]
      (if (>= i n)
        {:judged judged :answer answer}
        (let [entry (get trail i)]
          (case (get entry 0)
            :fitted (let [j (word row owed entry i)]
                      (if (= :refused (get j :status))
                        j
                        (recur (inc' i) (if (nil? j) judged (conj judged j)) answer)))
            :none-fits (let [a (request-answer row hash entry i)]
                         (if (= :refused (get a :status))
                           a
                           (recur (inc' i) judged (or answer a))))
            (recur (inc' i) judged answer)))))))

(defn from-move
  "Return the request record for a fit-row action, nil for other actions,
   or a named refusal when a value read for the record is malformed."
  [click-name move view before after action]
  {:pre []}
  (when (and (vector? action) (= :fit-row (get action 0)))
    (let [row (get action 1)
          library (get view :library)
          hash (get view :text-hash)
          trail (get after :trail)]
      (cond
        (not (and (= 2 (count action)) (string? row)
                  (string? click-name) (integer? move) (<= 0 move)))
        {:status :refused :reason :invalid-fit-place}
        (not (and (plain-map? view) (string? hash) (vector? library) (every? listing? library)))
        {:status :refused :reason :invalid-fit-view}
        (not (before? before)) {:status :refused :reason :invalid-fit-before}
        (not (and (plain-map? after) (vector? trail) (every? vector? trail)))
        {:status :refused :reason :invalid-fit-after}
        :else
        (let [seen (added trail (count (get before :trail)) row hash (owed-before before row))
              current (in-use before row)]
          (cond
            (= :refused (get seen :status)) seen
            (not (or (nil? current) (key-pair? current)))
            {:status :refused :reason :invalid-current-pattern}
            :else
            (let [offered (offers view before row)
                  judged (get seen :judged)]
              {:click click-name :move move :mission (get-in before [:mission :entry :id])
               :row row :text-hash hash :in-use current :offered offered
               :judged judged :not-judged (unanswered offered judged)
               :answer (get seen :answer)})))))))
