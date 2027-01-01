(ns futon2.aif.wm.selection-skim
  "SelectionSkim and WholeClickSkim at f80f00d402. A price is the expected
   minimum after the answer, including stopping. The only question is the
   one from SelectionSkim.question. The order of bids is target order."
  (:require [futon2.aif.generic.transcendental :as real]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-skim :as skim]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.mission-classes :as classes]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-record :as record]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.selection-feasibility :as feasibility]
            [futon2.aif.wm.whole-click :as whole]))

(defn skim-ready
  "WholeClickSkim.readAgain. The saved benefit name belongs to item 10, still unverified. For now the entrance returns its input unchanged."
  [input]
  {:pre [(map? input)]}
  input)

(defn- exact?
  "SelectionSkim.Chances and the rational interval carrier."
  [x]
  {:pre []}
  (or (integer? x) (ratio? x)))

(defn- score?
  "WholeClickSkim.account. All alternatives must have both ordered ends."
  [g]
  {:pre []}
  (and (map? g) (exact? (:lo g)) (exact? (:hi g)) (<= (:lo g) (:hi g))))

(defn r
  "SelectionSkim.r, the probability of yes."
  [p]
  {:pre [(exact? p) (<= 0 p 1)]}
  (+' 1/10 (*' 8/10 p)))

(defn after
  "SelectionSkim.after. An inconclusive reading changes no chance."
  [p answer]
  {:pre [(exact? p) (<= 0 p 1) (contains? #{:yes :no :cannot-tell} answer)]}
  (case answer
    :yes (/ (*' 9 p) (+' 1 (*' 8 p)))
    :no (/ p (-' 9 (*' 8 p)))
    p))

(defn move
  "SelectionSkim.move. The chance carrier here is the exact ratio itself."
  [p answer]
  {:pre [(exact? p) (<= 0 p 1) (contains? #{:yes :no :cannot-tell} answer)]}
  (after p answer))

(defn- scored
  "SelectionSkim.scored. Keep the exact law, preference and novelty that
   mission-choice uses to certify equality, beside the enclosure."
  [g law preference novelty]
  {:pre [(map? g) (vector? law) (vector? preference) (exact? novelty)]}
  {:score g :terms [[[law preference novelty] 1]]})

(defn cost
  "SelectionSkim.cost on one expanded alternative. The label is unchanged by the question. Reuse the run's score when its chance is unchanged."
  [alternative p]
  {:pre [(map? alternative) (exact? p) (<= 0 p 1)]}
  (let [label (:key alternative)
        preference (:preference alternative)
        result (if (= p (:chance alternative))
                 (let [[law novelty] (classes/terms-of label p)]
                   {:g (:g alternative) :law law :novelty novelty})
                 (classes/evaluate preference label p))]
    (if (:g result)
      (scored (:g result) (:law result) preference (:novelty result))
      {:status :refused :reason :missing-skim-score :pair (:pair alternative)})))

(defn- same-price?
  "SelectionSkim.lowest. Exact point scores or equal weighted terms.
   Never use the overlap of two enclosures as evidence of equality."
  [a b]
  {:pre [(map? a) (map? b)]}
  (or (= (:terms a) (:terms b))
      (= (get-in a [:score :lo]) (get-in a [:score :hi])
         (get-in b [:score :lo]) (get-in b [:score :hi]))))

(defn- order-of
  "SelectionSkim.lowest and bids. A comparison outside the final precision
   is a refusal, with both enclosures available for inspection."
  [a b]
  {:pre [(map? a) (map? b)]}
  (let [x (:score a) y (:score b)]
    (cond
      (same-price? a b) :equal
      (< (:hi x) (:lo y)) :lower
      (> (:lo x) (:hi y)) :higher
      :else {:status :refused :reason :unseparated-skim-scores :left x :right y})))

(defn- least
  "SelectionSkim.lowest. Only a value reaching the least upper bound can
   win. Compare those values by the same exact rule as the class trial."
  [values n ceiling leaders]
  {:pre [(vector? values) (integer? n) (<= 0 n (count values)) (vector? leaders)]
   :decreases (-' (count values) n)}
  (if (= n (count values))
    leaders
    (let [v (get values n)]
      (if (> (get-in v [:score :lo]) ceiling)
        (recur values (inc' n) ceiling leaders)
        (let [order (if (empty? leaders) :lower (order-of v (first leaders)))]
          (case order
            :lower (recur values (inc' n) ceiling [v])
            :equal (recur values (inc' n) ceiling (conj leaders v))
            :higher (recur values (inc' n) ceiling leaders)
            order))))))

(defn- upper
  "SelectionSkim.lowest. The smallest upper endpoint so far."
  [hi v]
  {:pre [(exact? hi) (map? v)]}
  (min hi (get-in v [:score :hi])))

(defn- lowest
  "SelectionSkim.lowest. Preserve the order of the supplied targets."
  [values]
  {:pre [(vector? values)]}
  (if (empty? values)
    []
    (least values 0 (reduce upper (get-in values [0 :score :hi]) values) [])))

(defn best
  "SelectionSkim.best. The stop is always an alternative, even when the expanded menu has no row. Keep the winning terms for price equality."
  [stop scores]
  {:pre [(map? stop) (vector? scores)]}
  (let [leaders (lowest (conj scores stop))]
    (if (map? leaders) leaders (first leaders))))

(defn- weighted-terms
  "SelectionSkim.price. Combine identical terms, drop zero weights and
   order the remaining two terms by their exact law, preference and novelty."
  [w yes no]
  {:pre [(exact? w) (map? yes) (map? no)]}
  (let [a (get-in yes [:terms 0 0]) b (get-in no [:terms 0 0])]
    (cond
      (= a b) [[a 1]]
      (< w 1) (vec (sort [[a w] [b (-' 1 w)]]))
      :else [[a 1]])))

(defn price
  "SelectionSkim.price. Yes and no are the two minima, not the two costs of necessarily doing the mission that was read."
  [p yes no]
  {:pre [(exact? p) (<= 0 p 1) (map? yes) (map? no)]}
  (let [w (r p)]
    {:score (real/add-interval (real/scale-interval w (:score yes))
                               (real/scale-interval (-' 1 w) (:score no)))
     :terms (weighted-terms w yes no)}))

(defn- admitted?
  "WholeClickSkim.admitted and account. A missing draw is the one
   decision refusal a question can resolve. A failed score is never zero."
  [decision draw]
  {:pre [(map? decision)]}
  (let [result (:run decision)
        explanation (:record result)
        outcome (:outcome explanation)]
    (and (= :finished (:stage result))
         (or (some? (:outcome outcome))
             (and (nil? draw) (= [:draw] (:refusal outcome))))
         (not= :error (:kind decision))
         (not= :outside-lean (:kind decision))
         (score? (:stop-g explanation))
         (vector? (:alternatives explanation))
         (not (some (fn [alt] (or (nil? (:key alt)) (not (score? (:g alt)))))
                    (:alternatives explanation))))))

(defn- target-of
  "SelectionSkim.target, in the run's expanded pair order."
  [alternative]
  {:pre [(map? alternative)]}
  (second (:pair alternative)))

(defn- initial-score
  "SelectionSkim.cost with the saved chance."
  [alternative]
  {:pre [(map? alternative)]}
  (cost alternative (:chance alternative)))

(defn- score-table
  "SelectionSkim.scored. Keep the current row costs and the exact stop
   from the same run. Only a queried target needs new logarithms."
  [explanation preference]
  {:pre [(map? explanation) (vector? preference)]}
  (let [stop (record/stop-value preference)
        alternatives (:alternatives explanation)
        scores (mapv initial-score alternatives)]
    {:stop (scored (:stop-g explanation) (:law stop) preference (:novelty stop))
     :scores scores :alternatives alternatives}))

(defn- changed-scores
  "SelectionSkim.other and step. Reprice every occurrence of the target."
  [table target p n rows]
  {:pre [(map? table) (integer? target) (exact? p) (integer? n)
         (<= 0 n (count (:alternatives table))) (vector? rows)]
   :decreases (-' (count (:alternatives table)) n)}
  (if (= n (count (:alternatives table)))
    rows
    (let [alt (get (:alternatives table) n)]
      (if (= target (target-of alt))
        (let [changed (cost alt p)]
          (if (:status changed) changed
              (recur table target p (inc' n) (assoc rows n changed))))
        (recur table target p (inc' n) rows)))))

(defn- after-best
  "SelectionSkim.price. The new best may be another mission or stop."
  [table target p answer]
  {:pre [(map? table) (integer? target) (exact? p)
         (contains? #{:yes :no :cannot-tell} answer)]}
  (let [scores (changed-scores table target (move p answer) 0 (:scores table))]
    (if (map? scores) scores (best (:stop table) scores))))

(defn- quote-price
  "WholeClick.skimNote, before the answer. Preserve the exact comparison
   inputs internally and export just the enclosures in saved fields."
  [table candidate]
  {:pre [(map? table) (map? candidate)]}
  (let [t (:target candidate)
        p (:chance candidate)
        yes (after-best table t p :yes)
        no (after-best table t p :no)]
    (cond
      (:status yes) yes
      (:status no) no
      :else (let [quoted (price p yes no)]
              (assoc quoted :id (:id candidate) :rank (:rank candidate)
                     :before p :if-yes (:score yes) :if-no (:score no))))))

(defn- bid
  "WholeClickSkim.Bid. Only the score enclosure crosses the boundary."
  [priced]
  {:pre [(map? priced)]}
  {:id (:id priced) :price (:score priced) :rank (:rank priced)})

(defn- bids
  "SelectionSkim.bids. Strict gain only, relative to the whole menu."
  [table current candidates n result]
  {:pre [(map? table) (map? current) (vector? candidates)
         (integer? n) (<= 0 n (count candidates)) (vector? result)]
   :decreases (-' (count candidates) n)}
  (if (= n (count candidates))
    result
    (let [quoted (quote-price table (get candidates n))
          order (if (:status quoted) quoted (order-of quoted current))]
      (case order
        :lower (recur table current candidates (inc' n) (conj result quoted))
        :equal (recur table current candidates (inc' n) result)
        :higher (recur table current candidates (inc' n) result)
        order))))

(defn- rank-of
  "SelectionSkim.ranked. Use the existing intake rank key."
  [entry]
  {:pre [(map? entry)]}
  (:rank entry))

(defn- ranked
  "SelectionSkim.ranked. Rank is read only among equal price leaders."
  [leaders]
  {:pre [(vector? leaders)]}
  (if (empty? leaders)
    []
    (let [rank (:rank (first (sort-by rank-of leaders)))]
      (vec (keep (fn [item] (when (= rank (:rank item)) item)) leaders)))))

(defn- observed
  "LifecycleClick.SkimNote.observed and SelectionSkim.observe. The base
   reader predates skims. Apply only answers it has not already read.
   A refused or inconclusive answer supplies no evidence."
  [entry]
  {:pre [(vector? entry)]}
  (when (and (= :skim (first entry))
             (nil? (get-in entry [1 :refusal]))
             (nil? (feasibility/observation entry)))
    (case (get-in entry [1 :reply :answer])
      :yes :yes
      :no :no
      nil)))

(defn- read-answer
  "SelectionSkim.readChance. The exact likelihood ratios commute with
   the work readings already counted by SelectionFeasibility.fromSave."
  [p entry]
  {:pre [(exact? p) (vector? entry)]}
  (move p (or (observed entry) :cannot-tell)))

(defn- chances
  "WholeClickSkim.afterSkim. Only replace chances whose unrefused skim
   answers are still silent in the input's ordinary reader."
  [saved ids n result]
  {:pre [(map? saved) (vector? ids) (integer? n) (<= 0 n (count ids)) (map? result)]
   :decreases (-' (count ids) n)}
  (if (= n (count ids))
    result
    (let [id (get ids n)
          state (get saved id)
          trail (:trail state)]
      (if (some observed trail)
        (let [prior (:chance (feasibility/from-save state))]
          (if (nil? prior)
            {:status :refused :reason :unreadable-skim-trail :id id}
            (recur saved ids (inc' n) (assoc result id (reduce read-answer prior trail)))))
        (recur saved ids (inc' n) result)))))

(defn- ordinary
  "WholeClickSkim.account. On a base that reads the skims, decide directly.
   While the base is silent, use its own run and decision-for-target with
   the saved answers incorporated into the fed chances."
  [input]
  {:pre [(map? input)]}
  (let [saved (:saved input)
        changed (chances saved (vec (sort (keys saved))) 0 {})]
    (cond
      (:status changed) {:kind :outside-lean :reason (:reason changed)}
      (empty? changed) (whole/decide input)
      :else
      (let [fed (:raw (whole/ready input))
            chance (:feasible fed)
            result (run/run (assoc fed :feasible (fn [id] (get changed id (chance id)))))
            target (run/selected result)]
        (cond
          (not (:lean-record? result)) {:kind :outside-lean :run result}
          target (whole/decision-for-target input result target)
          :else {:kind :no-mission :run result})))))

(defn- matching?
  "WholeClickSkim.matching. Check both readings against the pin."
  [row text view]
  {:pre [(map? row)]}
  (let [pin (:pin row)]
    (and (string? (:text view)) (string? (:sha256 pin))
         (= pin (:source text))
         (= (:sha256 pin) (:content-sha256 text) (:text-hash view)))))

(defn- read-missions
  "WholeClickSkim.matching at the edge. Capture each candidate's text
   and view once, for both the ordinary decision and the question."
  [input entries n texts views]
  {:pre [(map? input) (vector? entries) (integer? n) (<= 0 n (count entries))
         (map? texts) (map? views)]
   :decreases (-' (count entries) n)}
  (if (= n (count entries))
    (assoc input :text texts :view views :skim-entries entries)
    (let [entry (get entries n)
          id (get-in entry [:row :id])]
      (if (= :candidate (:status entry))
        (recur input entries (inc' n) (assoc texts id ((:text input) id))
               (assoc views id ((:view input) id)))
        (recur input entries (inc' n) texts views)))))

(defn- snapshot
  "WholeClickSkim.account. The disposed intake decides which readings
   can be needed. Publication failure needs no text."
  [input]
  {:pre [(map? input)]}
  (let [raw (:raw (whole/ready input))
        entries (when-not (:refusal raw) (:account (run/dispose raw)))]
    (when (vector? entries)
      (read-missions input entries 0 {} {}))))

(defn- read-base
  "WholeClick.readBase. The question uses the save itself, without
   refreshing it or installing a judged list."
  [input row]
  {:pre [(map? input) (map? row)]}
  (let [id (:id row)]
    (or (get (:saved input) id)
        (click/fresh (start/start-input id (get (:text input) id) (:kind row))
                     ((:fact input) id)))))

(defn- available
  "WholeClick.skimAvailable. A target must
   actually occur in an expanded pair. Keep it once in intake order."
  [input ledger alternatives t result]
  {:pre [(map? input) (vector? ledger) (vector? alternatives)
         (integer? t) (pos? t) (vector? result)]
   :decreases (-' (inc' (count ledger)) t)}
  (let [row (menu/at-target ledger t)]
    (if (nil? row)
      result
      (let [id (:id row)
            alt (some (fn [a] (when (= t (target-of a)) a)) alternatives)
            pin (:pin row)]
        (if (and alt pin (not= [:set []] (:kind row)))
          (let [key (skim/question-key id (:sha256 pin))
                saved (read-base input row)]
            (if (skim/can-read? saved key)
              (recur input ledger alternatives (inc' t)
                     (conj result {:id id :target t :rank (menu/rank-key ledger t)
                                   :chance (:chance alt) :key key :saved saved
                                   :matches (matching? row (get (:text input) id)
                                                       (get (:view input) id))}))
              (recur input ledger alternatives (inc' t) result)))
          (recur input ledger alternatives (inc' t) result))))))

(defn- matches?
  "WholeClickSkim.available. The pool excludes stale readings."
  [candidate]
  {:pre [(map? candidate)]}
  (:matches candidate))

(defn- account
  "WholeClickSkim.account. Require the admitted run, every score and a
   non-error decision. No account means no question."
  [input]
  {:pre [(map? input)]}
  (let [data (snapshot input)
        decision (when data (ordinary data))]
    (when (and decision (admitted? decision (get-in data [:raw :draw])))
      (let [explanation (get-in decision [:run :record])
            ledger (menu/intake (:account explanation))
            table (score-table explanation feasibility/preference)
            eligible (available data ledger (:alternatives explanation) 1 [])]
        {:table table :views (:view data)
         :eligible eligible :available (filterv matches? eligible)}))))

(defn- mission-id
  "WholeClickSkim.names."
  [candidate]
  {:pre [(map? candidate)]}
  (:id candidate))

(defn skim-pool
  "WholeClickSkim.initial. The caller removes an id even after refusal."
  [input]
  {:pre [(map? input)]}
  (let [a (account input)]
    (set (mapv mission-id (:available a)))))

(defn- cite
  "WholeClickSkim.cite, preserving the position in the original save."
  [saved index]
  {:pre [(map? saved) (or (nil? index) (integer? index))]}
  (when (some? index) [index (get (:trail saved) index)]))

(defn- request
  "WholeClickSkim.request. The row list is in mission order, not failure order."
  [candidate view]
  {:pre [(map? candidate) (map? view)]}
  (let [s (:saved candidate)]
    {:key (:key candidate) :text (:text view)
     :failure (cite s (skim/last-failure s))
     :rows (vec (keep (fn [row]
                        (let [id (get-in row [:hole :id])
                              index (skim/row-failure s id)]
                          (when (some? index) [id (cite s index)])))
                      (get-in s [:mission :rows])))}))

(defn- leaders
  "SelectionSkim.leaders for the supplied pool. Keep the present best
   score beside the leaders for the question and its saved fields."
  [table candidates]
  {:pre [(map? table) (vector? candidates)]}
  (let [current (best (:stop table) (:scores table))
        prices (if (:status current) current (bids table current candidates 0 []))
        winning (if (map? prices) prices (lowest prices))]
    (if (map? winning) winning {:best (:score current) :leaders winning})))

(defn skim-next
  "WholeClickSkim.next. An unresolved comparison is a refusal, not a draw. An exact price and rank tie asks nobody."
  [input left]
  {:pre [(map? input) (set? left)]}
  (let [a (account input)
        pool (vec (keep (fn [item] (when (contains? left (:id item)) item)) (:available a)))]
    (if (empty? pool)
      {}
      (let [result (leaders (:table a) pool)
            winners (ranked (or (:leaders result) []))]
        (cond
          (:status result) result
          (empty? winners) {}
          (> (count winners) 1) {:tie (mapv bid winners)}
          :else (let [id (:id (first winners))
                      candidate (some (fn [item] (when (= id (:id item)) item)) pool)]
                  {:ask {:id id :request (request candidate (get (:views a) id))
                         :leaders (mapv bid (:leaders result))
                         :by-rank (> (count (:leaders result)) 1)
                         :best (:best result)}}))))))

(defn- tied-entry
  "WholeClick.skimNote, the tied id and rank before the rank comparison."
  [item]
  {:pre [(map? item)]}
  [(:id item) (:rank item)])

(defn skim-fields
  "WholeClick.skimNote. Recompute on the input before the answer. The saved tie uses all skimAvailable, not just the remaining question pool."
  [input id]
  {:pre [(map? input) (string? id)]}
  (let [a (account input)
        candidate (some (fn [item] (when (= id (:id item)) item)) (:available a))]
    (when candidate
      (let [result (leaders (:table a) (:eligible a))
            quoted (quote-price (:table a) candidate)]
        (cond
          (:status result) result
          (:status quoted) quoted
          :else {:before (:before quoted) :if-yes (:if-yes quoted) :if-no (:if-no quoted)
                 :price (:score quoted) :tied (mapv tied-entry (:leaders result))
                 :rank (:rank quoted)})))))

(defn skim-handoff
  "WholeClickSkim.handoff. A tie removes the draw for the next decision."
  [input tie]
  {:pre [(map? input) (vector? tie)]}
  (if (empty? tie) input (assoc input :raw (assoc (:raw input) :draw nil))))

(defn skim-skipped
  "WholeClickSkim.skipped in account order. These are WholeClick.Failure values, as in row-to-start. A spent question is neither failure."
  [input]
  {:pre [(map? input)]}
  (let [data (snapshot input)
        entries (:skim-entries data)]
    (vec (keep (fn [entry]
                 (let [row (:row entry) id (:id row)]
                   (cond
                     (= :unpinned (:status entry)) [:missing-pin id]
                     (and (= :candidate (:status entry)) (:pin row)
                          (not (matching? row (get (:text data) id) (get (:view data) id))))
                     [:stale-reading id]
                     :else nil)))
               entries))))
