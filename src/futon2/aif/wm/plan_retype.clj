(ns futon2.aif.wm.plan-retype
  "SituatedRetyping at 761fc87acf. Read the names and scan the supplied
   patterns. A withdrawn row is used only to read its available typings."
  (:require [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-retype :as retype]
            [futon2.aif.wm.plan-move :as move]))

(defn- positive-note [entry]
  {:pre []}
  (when (and (vector? entry) (= :fitted (first entry)) (= :fits (get entry 2)))
    (let [note (get entry 1)]
      (when (click/positive? note) note))))

(defn- named-note [entry id hash key]
  {:pre []}
  (let [note (positive-note entry)]
    (when (and note (= id (:row note)) (= hash (:text-hash note)) (= key (:pattern note)))
      note)))

(defn ordinary-name?
  "SituatedRetyping.ordinaryName. Bar the statement across all pattern keys."
  [view saved name]
  {:pre [(map? view) (map? saved) (vector? name) (vector? (:trail saved))]}
  (let [id (first name) key (get name 1) hash (:text-hash view)
        trail (:trail saved) n (count trail) i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (if (= i n)
        false
        (let [note (named-note (get trail i) id hash key)
              barred (when note (retype/barred? view saved id (:statement note)))]
          (cond
            (:refusal barred) barred
            (and note (not barred)) true
            :else (recur (inc' i))))))))

(defn- covered-key? [trail id hash key wanted]
  {:pre [(vector? trail) (set? wanted)]}
  (let [n (count trail) i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (if (= i n)
        false
        (let [note (named-note (get trail i) id hash key)
              given (:then note)]
          (if (and note (= given (into given wanted)))
            true
            (recur (inc' i))))))))

(defn- covering-alternatives [view saved withdrawn row keys]
  {:pre [(map? view) (map? saved) (map? withdrawn) (map? row) (vector? keys)]}
  (let [id (get-in row [:hole :id])
        wanted (click/owed withdrawn row)
        n (count keys) i 0]
    (if (:refusal wanted)
      wanted
      ^{:decreases (-' n i)}
      (loop [i i result []]
        (if (= i n)
          result
          (let [key (get keys i)
                covers (covered-key? (:trail withdrawn) id (:text-hash view) key wanted)
                ordinary (when covers (ordinary-name? view saved [id key]))]
            (if (:refusal ordinary)
              ordinary
              (recur (inc' i) (if ordinary (conj result key) result)))))))))

(defn alternatives
  "SituatedRetyping.alternatives. Keep covering keys in trail order.
   typingKeys can repeat a key when several eligible notes share it."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row) (vector? (get-in saved [:mission :rows]))]}
  (let [open (retype/open-fault? view saved row)]
    (cond
      (:refusal open) open
      (not open) []
      :else (let [id (get-in row [:hole :id])
                  withdrawn (retype/withdraw saved id)]
              (if (:refusal withdrawn)
                withdrawn
                (let [clear (click/find-row withdrawn id)
                      keys (if (:refusal clear) clear (click/fits-in-hand view withdrawn clear))]
                  (if (:refusal keys)
                    keys
                    (covering-alternatives view saved withdrawn clear keys))))))))

(defn- ordinary-names [view saved offered]
  {:pre [(vector? offered)]}
  (let [n (count offered) i 0]
    ^{:decreases (-' n i)}
    (loop [i i result []]
      (if (= i n)
        result
        (let [name (get offered i)
              accepted (ordinary-name? view saved name)]
          (if (:refusal accepted)
            accepted
            (recur (inc' i) (if accepted (conj result name) result))))))))

(defn- append-names [result id keys]
  {:pre [(vector? result) (vector? keys)]}
  (let [n (count keys) i 0]
    ^{:decreases (-' n i)}
    (loop [i i result result]
      (if (= i n)
        result
        (let [name [id (get keys i)]]
          (recur (inc' i) (if (click/includes-key? result name 0) result (conj result name))))))))

(defn- append-alternatives [view saved ordinary]
  {:pre [(vector? ordinary)]}
  (let [rows (get-in saved [:mission :rows])
        n (count rows) i 0]
    ^{:decreases (-' n i)}
    (loop [i i result ordinary]
      (if (= i n)
        result
        (let [row (get rows i)
              keys (alternatives view saved row)]
          (if (:refusal keys)
            keys
            (recur (inc' i) (append-names result (get-in row [:hole :id]) keys))))))))

(defn names
  "SituatedRetyping.names. Keep today's unbarred names, then the first
   occurrence of each alternative in row and trail order."
  [view saved]
  {:pre [(map? view) (map? saved) (vector? (get-in saved [:mission :rows]))]}
  (let [offered (move/names view saved)
        ordinary (if (:refusal offered) offered (ordinary-names view saved offered))]
    (if (:refusal ordinary)
      ordinary
      (append-alternatives view saved ordinary))))

(defn- held-unbarred? [view saved name pattern]
  {:pre [(vector? name) (map? pattern)]}
  (let [trail (:trail saved) n (count trail) i 0
        id (first name) key (get name 1)]
    ^{:decreases (-' n i)}
    (loop [i i]
      (if (= i n)
        false
        (let [note (positive-note (get trail i))
              statement (:statement note)
              held (when (and note (= id (:row note)) (= key (:pattern note)))
                     (click/held-fit? view saved id pattern statement))
              barred (when (and held (not (:refusal held)))
                       (retype/barred? view saved id statement))]
          (cond
            (:refusal held) held
            (:refusal barred) barred
            (and held (not barred)) true
            :else (recur (inc' i))))))))

(defn- usable-on-row? [view saved row pattern]
  {:pre [(map? row) (map? pattern)]}
  (let [trail (:trail saved) n (count trail) i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (if (= i n)
        false
        (let [note (positive-note (get trail i))
              usable (when note (retype/usable? view saved row pattern (:statement note)))]
          (cond
            (:refusal usable) usable
            usable true
            :else (recur (inc' i))))))))

(defn- usable-on-table? [view saved pattern]
  {:pre [(map? pattern)]}
  (let [rows (get-in saved [:mission :rows]) n (count rows) i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (if (= i n)
        false
        (let [usable (usable-on-row? view saved (get rows i) pattern)]
          (if usable usable (recur (inc' i))))))))

(defn qualifies?
  "SituatedRetyping.qualifies. Either witness requires a positive held fit,
   which supplies its exact statement in the saved trail."
  [view saved name pattern]
  {:pre [(map? view) (map? saved) (vector? name) (vector? (get-in saved [:mission :rows]))]}
  (if (and (= name [(:row-id pattern) (:pattern pattern)]) (click/fitted? pattern))
    (let [matches (move/matches-fit? view saved name pattern)
          ordinary (if (and matches (not (:refusal matches)))
                     (held-unbarred? view saved name pattern)
                     matches)]
      (if ordinary ordinary (usable-on-table? view saved pattern)))
    false))

(defn- supplied-pattern [view saved name patterns]
  {:pre [(vector? name) (vector? patterns)]}
  (let [n (count patterns) i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (when (< i n)
        (let [pattern (get patterns i)
              hit (qualifies? view saved name pattern)]
          (cond
            (:refusal hit) hit
            hit pattern
            :else (recur (inc' i))))))))

(defn catalogue
  "SituatedRetyping.catalogue. Keep the first qualifying supplied pattern
   at every name, or report the first missing name."
  [view saved patterns]
  {:pre [(map? view) (map? saved)]}
  (let [needed (names view saved) supply (vec patterns) n (count needed) i 0]
    (if (:refusal needed)
      needed
      ^{:decreases (-' n i)}
      (loop [i i result []]
        (if (= i n)
          result
          (let [name (get needed i)
                pattern (supplied-pattern view saved name supply)]
            (cond
              (:refusal pattern) pattern
              (nil? pattern) {:missing-pattern name}
              :else (recur (inc' i) (conj result [pattern :fits])))))))))

(defn- any-open-fault? [view saved]
  {:pre [(map? view) (map? saved)]}
  (let [rows (get-in saved [:mission :rows]) n (count rows) i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (if (= i n)
        false
        (let [open (retype/open-fault? view saved (get rows i))]
          (if open open (recur (inc' i))))))))

(defn- any-barred-name? [view saved offered]
  {:pre [(vector? offered)]}
  (let [n (count offered) i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (if (= i n)
        false
        (let [ordinary (ordinary-name? view saved (get offered i))]
          (cond
            (:refusal ordinary) ordinary
            (not ordinary) true
            :else (recur (inc' i))))))))

(defn special?
  "The first two clauses of SituatedRetyping.special."
  [view saved]
  {:pre [(map? view) (map? saved) (vector? (get-in saved [:mission :rows]))]}
  (let [open (any-open-fault? view saved)]
    (if open
      open
      (let [offered (move/names view saved)]
        (if (:refusal offered) offered (any-barred-name? view saved offered))))))
