(ns futon2.aif.wm.plan-retype
  "SituatedRetyping at 761fc87acf. Read the names and scan the supplied
   patterns. A withdrawn row is used only to read its available typings."
  (:require [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-retype :as retype]
            [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.plan-next-move :as next-move]
            [futon2.aif.wm.plan-typing-choice :as typing]))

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

(defn- held-unbarred-note [view saved name pattern]
  {:pre [(vector? name) (map? pattern)]}
  (let [trail (:trail saved) n (count trail) i 0
        id (first name) key (get name 1)]
    ^{:decreases (-' n i)}
    (loop [i i]
      (if (= i n)
        nil
        (let [note (positive-note (get trail i))
              statement (:statement note)
              held (when (and note (= id (:row note)) (= key (:pattern note)))
                     (click/held-fit? view saved id pattern statement))
              barred (when (and held (not (:refusal held)))
                       (retype/barred? view saved id statement))]
          (cond
            (:refusal held) held
            (:refusal barred) barred
            (and held (not barred)) note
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
                     (held-unbarred-note view saved name pattern)
                     matches)]
      (cond
        (:refusal ordinary) ordinary
        ordinary true
        :else (usable-on-table? view saved pattern)))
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

(defn can-request?
  "SituatedRetyping.canRequest. A fault row asks only when it has no
   covering alternative."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row)]}
  (let [open (retype/open-fault? view saved row)]
    (cond
      (:refusal open) open
      (not open) false
      :else (let [keys (alternatives view saved row)]
              (if (:refusal keys) keys (empty? keys))))))

(defn- request-state [view saved]
  {:pre [(map? view) (map? saved)]}
  (let [ordinary (typing/requests view saved)
        rows (get-in saved [:mission :rows]) n (count rows) i 0]
    (if (:refusal ordinary)
      ordinary
      ^{:decreases (-' n i)}
      (loop [i i wanted #{} added []]
        (if (= i n)
          {:requests wanted :added added}
          (let [row (get rows i)
                id (get-in row [:hole :id])
                fresh (can-request? view saved row)]
            (if (:refusal fresh)
              fresh
              (let [wanted? (or fresh (contains? ordinary id))
                    closed (when wanted? (retype/closed-question? view saved id))]
                (cond
                  (:refusal closed) closed
                  (and wanted? (not closed)) (recur (inc' i) (conj wanted id)
                                         (if fresh (conj added [:fit-row id]) added))
                  :else (recur (inc' i) wanted added))))))))))

(defn requests
  "SituatedRetyping.requests. Keep the ordinary or fault-led fit requests
   whose question is still open."
  [view saved]
  {:pre [(map? view) (map? saved) (vector? (get-in saved [:mission :rows]))]}
  (let [result (request-state view saved)]
    (if (:refusal result) result (:requests result))))

(defn- plan-action? [action]
  {:pre []}
  (not= :stop action))

(defn- ordinary-menu [view saved candidates]
  {:pre [(map? view) (map? saved) (vector? candidates)]}
  (let [actions (click/actions view saved)]
    (if (:refusal actions)
      actions
      (next-move/before-fit (filterv plan-action? actions) (mapv next-move/split-action candidates)))))

(defn- action-row [action]
  {:pre []}
  (when (and (vector? action)
             (contains? #{:ask-split :attempt-fill :fit-row :split-by :write-pattern :type-hole}
                        (first action)))
    (get action 1)))

(defn- kept-action? [action named wanted]
  {:pre [(vector? named) (set? wanted)]}
  (if (vector? action)
    (case (first action)
      :type-hole (click/includes-key? named [(get action 1) (get action 2)] 0)
      :fit-row (contains? wanted (get action 1))
      true)
    true))

(defn- add-action [actions action]
  {:pre [(vector? actions)]}
  (if (click/includes-key? actions action 0) actions (conj actions action)))

(defn- replacement-action [record]
  {:pre [(map? record)]}
  [:type-hole (:row record) (:fit record)])

(defn- prefix-row [actions replacements id]
  {:pre [(vector? actions) (vector? replacements)]}
  (let [n (count replacements) i 0]
    ^{:decreases (-' n i)}
    (loop [i i actions actions]
      (if (= i n)
        actions
        (let [record (get replacements i)]
          (recur (inc' i)
                 (if (= id (:row record))
                   (add-action actions (replacement-action record))
                   actions)))))))

(defn- prefix-kept [ordered named wanted replacements]
  {:pre [(vector? ordered) (vector? named) (set? wanted) (vector? replacements)]}
  (let [n (count ordered) i 0]
    ^{:decreases (-' n i)}
    (loop [i i actions [] kept-rows #{}]
      (if (= i n)
        {:menu actions :kept-rows kept-rows}
        (let [action (get ordered i)
              id (action-row action)]
          (if (kept-action? action named wanted)
            (recur (inc' i)
                   (add-action (if (some? id) (prefix-row actions replacements id) actions) action)
                   (if (some? id) (conj kept-rows id) kept-rows))
            (recur (inc' i) actions kept-rows)))))))

(defn- append-waiting [prefixed replacements]
  {:pre [(map? prefixed) (vector? replacements)]}
  (let [n (count replacements) i 0]
    ^{:decreases (-' n i)}
    (loop [i i actions (:menu prefixed)]
      (if (= i n)
        actions
        (let [record (get replacements i)]
          (recur (inc' i)
                 (if (contains? (:kept-rows prefixed) (:row record))
                   actions
                   (add-action actions (replacement-action record)))))))))

(defn- append-new-requests [actions added]
  {:pre [(vector? actions) (vector? added)]}
  (let [n (count added) i 0]
    ^{:decreases (-' n i)}
    (loop [i i actions actions]
      (if (= i n)
        actions
        (recur (inc' i) (add-action actions (get added i)))))))

(defn- ordered-context [view saved patterns named]
  {:pre [(map? view) (map? saved) (vector? patterns) (vector? named)]}
  (let [candidates (next-move/extra view saved)
        ordered (if (:refusal candidates) candidates (ordinary-menu view saved candidates))
        request (if (:refusal ordered) ordered (request-state view saved))
        replacements (if (:refusal request) request (retype/withdrawals view saved patterns))]
    (if (:refusal replacements)
      replacements
      (let [prefixed (prefix-kept ordered named (:requests request) replacements)
            waiting (append-waiting prefixed replacements)]
        {:menu (append-new-requests waiting (:added request))
         :candidates candidates :replacements replacements}))))

(defn order
  "SituatedRetyping.order. Put replacements before the kept actions on
   their row, then add replacements on rows absent from that filtered
   menu and any fresh fault-led fit requests."
  [view saved patterns]
  {:pre [(map? view) (map? saved) (or (nil? patterns) (vector? patterns) (list? patterns))
         (vector? (get-in saved [:mission :rows]))]}
  (let [named (names view saved)
        result (if (:refusal named) named (ordered-context view saved (vec patterns) named))]
    (if (:refusal result) result (:menu result))))

(defn- ordinary-closed-question? [view saved]
  {:pre [(map? view) (map? saved)]}
  (let [ordinary (typing/requests view saved)
        rows (get-in saved [:mission :rows]) n (count rows) i 0]
    (if (:refusal ordinary)
      ordinary
      ^{:decreases (-' n i)}
      (loop [i i]
        (if (= i n)
          false
          (let [id (get-in rows [i :hole :id])
                closed (when (contains? ordinary id) (retype/closed-question? view saved id))]
            (if closed closed (recur (inc' i)))))))))

(defn special?
  "SituatedRetyping.special. An open fault, a barred ordinary typing or
   a closed ordinary fit request needs the finite path."
  [view saved]
  {:pre [(map? view) (map? saved) (vector? (get-in saved [:mission :rows]))]}
  (let [open (any-open-fault? view saved)]
    (if open
      open
      (let [offered (move/names view saved)
            barred (if (:refusal offered) offered (any-barred-name? view saved offered))]
        (if barred barred (ordinary-closed-question? view saved))))))

(defn- catalogue-name [entry]
  {:pre [(vector? entry)]}
  (let [pattern (first entry)]
    [(:row-id pattern) (:pattern pattern)]))

(defn- chosen-replacement [replacements pattern]
  {:pre [(vector? replacements) (map? pattern)]}
  (let [n (count replacements) i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (when (< i n)
        (let [record (get replacements i)]
          (if (and (= (:row-id pattern) (:row record)) (= (:pattern pattern) (:fit record)))
            record
            (recur (inc' i))))))))

(defn- fit-reading [view saved pattern replacements]
  {:pre [(map? view) (map? saved) (map? pattern) (vector? replacements)]}
  (let [id (:row-id pattern)
        chosen (chosen-replacement replacements pattern)
        note (when-not chosen (held-unbarred-note view saved [id (:pattern pattern)] pattern))]
    (cond
      (:refusal note) note
      (not (or chosen note)) {:refusal [:missing-fit-statement id (:pattern pattern)]}
      :else
      (let [statement (if chosen (:statement chosen) (:statement note))
            eligible (click/eligible-row view saved pattern statement)
            row (when (and chosen (not eligible)) (click/find-row saved id))
            usable (cond
                     (:refusal row) row
                     row (retype/usable? view saved row pattern statement)
                     :else false)]
        (cond
          (:refusal eligible) eligible
          (:refusal usable) usable
          :else {:statement statement :admissible? (boolean (or eligible usable))})))))

(defn- fit-entries [view saved fitted replacements]
  {:pre [(map? view) (map? saved) (vector? fitted) (vector? replacements)]}
  (let [n (count fitted) i 0]
    ^{:decreases (-' n i)}
    (loop [i i base [] admissible #{}]
      (if (= i n)
        {:base base :admissible admissible}
        (let [pattern (first (get fitted i))
              reading (fit-reading view saved pattern replacements)]
          (if (:refusal reading)
            reading
            (recur (inc' i)
                   (conj base (assoc (assoc (assoc pattern :kind :fit)
                                           :statement (:statement reading))
                                     :verdict :fits))
                   (if (:admissible? reading) (conj admissible i) admissible))))))))

(defn- request-entries [saved menu base]
  {:pre [(map? saved) (vector? menu) (vector? base)]}
  (let [n (count menu) i 0]
    ^{:decreases (-' n i)}
    (loop [i i base base]
      (if (= i n)
        base
        (let [action (get menu i)
              id (when (and (vector? action) (= :fit-row (first action))) (get action 1))]
          (recur (inc' i)
                 (if (some? id)
                   (conj base {:kind :request :row-id id
                               :square {:then (get (get-in saved [:mission :want-of]) id #{})}})
                   base)))))))

(defn context
  "SituatedRetyping.entries and admissible. Read the catalogue before
   planning and keep its fits ahead of requests, with split candidates
   separate and admissible fit positions indexed into the base."
  [view saved patterns]
  {:pre [(map? view) (map? saved) (or (nil? patterns) (vector? patterns) (list? patterns))
         (vector? (get-in saved [:mission :rows]))]}
  (let [fitted (catalogue view saved patterns)]
    (if (or (:refusal fitted) (:missing-pattern fitted))
      fitted
      (let [ordered (ordered-context view saved (vec patterns) (mapv catalogue-name fitted))]
        (if (:refusal ordered)
          ordered
          (let [entries (fit-entries view saved fitted (:replacements ordered))]
            (if (:refusal entries)
              entries
              {:menu (:menu ordered)
               :base (request-entries saved (:menu ordered) (:base entries))
               :candidates (:candidates ordered)
               :admissible (:admissible entries)})))))))
