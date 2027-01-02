(ns futon2.aif.wm.lifecycle-split
  "LifecycleSplit. A Ledger is {:saved SavedOn}. Its split history lives in SavedOn.
   A Proposal holds :parent, :proposer, :assembly, :review, :parts, :text,
   :fit, :source, :name, :blueprints and :failures. Each cited fact names
   one source of UTF-8 bytes. The last three fields are retained with the
   proposal. The cited pattern is checked against the parent. Its
   library membership, whether IF is held and the text hash are unchecked.
   The assembly review and each part vote are optional typing observations.
   Only Part.feasibility enters the rise test. A built part installs as
   filled with a further belief update. A build supplied with the split
   needs a different revision from that part's feasibility reading. A later
   fill checks the part's feasibility and build revisions. An open sibling
   may still lose to stop. An accepted split or passing fill restores
   completed parents, newest first.
   Every part must pass its feasibility reading, even if a mixed product
   rises. A part inherits its parent's needs and may also name earlier
   siblings. Every existing need must name a row. A current judged list
   can supply the typed parent of an untyped initial row. The records
   cannot prove who judged them or what the judge saw. Work keeps the
   parts. The nested reading is a view only. Never save it or give it
   to the click. An open parent in the view is not an action."
  (:require [clojure.set :as set]
            [clojure.string :as str]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]))

(defn- rational-value? [x]
  (or (integer? x) (ratio? x)))

(defn- text? [x]
  (string? x))

(defn- span-point? [x]
  (nat-int? x))

(defn- resolver? [r]
  (or (= {:kind :operator} r)
      (and (= #{:kind :identity} (set (keys r)))
           (= :agent (:kind r)) (string? (:identity r)))))

(defn- pin? [pin]
  (and (map? pin) (= #{:path :sha256} (set (keys pin)))
       (string? (:path pin)) (string? (:sha256 pin))))

(defn- place? [{:keys [reading span] :as place}]
  (and (map? place) (= #{:reading :span} (set (keys place)))
       (map? reading) (= #{:source :content-sha256 :receipt} (set (keys reading)))
       (pin? (:source reading)) (string? (:content-sha256 reading))
       (or (string? (:receipt reading)) (pin? (:receipt reading)))
       (vector? span) (= 2 (count span)) (every? span-point? span)))

(defn- row? [{:keys [hole scope needs belief] :as row}]
  (let [{:keys [id place resolver typing]} hole]
    (and (map? row) (= #{:hole :scope :needs :belief} (set (keys row)))
         (get #{:in-scope :set-aside} scope)
         (or (nil? needs) (and (sequential? needs) (every? text? needs)))
         (or (nil? belief) (rational-value? belief))
         (map? hole) (= #{:id :place :resolver :typing} (set (keys hole)))
         (string? id) (place? place)
         (map? resolver) (resolver? resolver)
         (case (:kind typing)
           :untyped (= {:kind :untyped} typing)
           (:typed :filled) (and (map? typing) (= #{:kind :statement} (set (keys typing)))
                                 (string? (:statement typing)))
           false))))

(defn reading?
  "A split observation may carry a measured level or omit the key."
  [observation]
  {:pre []}
  ;; P-CO-1c proves acceptance and the next step for feasibility and built
  ;; readings. Later steps, votes and the assembly review rely on the
  ;; reading in V-LEAN-152 and V-LEAN-153 §§5–6. Revisit the ruling
  ;; before using these levels.
  (or (click/observation? observation) (click/fill-observation? observation)))

(defn- reading-level-form [reading]
  {:pre []}
  (when (map? reading)
    (cond
      (not (contains? reading :cost)) :unlevelled
      (contains? (:cost step/provisional) (:cost reading)) :levelled
      :else :invalid-split-cost-level)))

(defn- combine-level-forms [a b]
  {:pre []}
  (cond
    (or (= :invalid-split-cost-level a) (= :invalid-split-cost-level b))
    :invalid-split-cost-level
    (nil? a) b
    (or (nil? b) (= a b)) a
    :else :mixed-split-cost-levels))

(defn review-level-form
  "Classify the readings of the review job. Built readings have their
   own job and are checked for a valid level independently."
  [proposal]
  {:pre []}
  (let [parts (:parts proposal)
        parts (if (sequential? parts) (vec parts) [])
        review (reading-level-form (get-in proposal [:review :evidence]))
        n (count parts)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i form review]
      (if (= i n)
        form
        (let [part (get parts i)
              vote (reading-level-form (get-in part [:vote :evidence]))
              feasibility (reading-level-form (:feasibility part))
              built (reading-level-form (get-in part [:built 1]))
              next-form (combine-level-forms form (combine-level-forms vote feasibility))]
          (if (or (= :invalid-split-cost-level built) (= :invalid-split-cost-level next-form))
            :invalid-split-cost-level
            (recur (inc' i) next-form)))))))

(defn review-verdict-error
  "A review with an invalid level or mixed presence cannot change the save."
  [verdict]
  {:pre []}
  (when (and (vector? verdict) (= :review (first verdict)))
    (let [form (review-level-form (second verdict))]
      (when (contains? #{:invalid-split-cost-level :mixed-split-cost-levels} form)
        form))))

(defn- vote?
  "Part.vote. Check the TypingObservation carrier and its split reading.
   A pattern pair is well-formed but voteOK checks the expected pair for
   the assembly and nil for a part."
  [{:keys [proposal verdict pattern evidence] :as vote}]
  (and (map? vote)
       (= #{:proposal :verdict :pattern :evidence} (set (keys vote)))
       (get #{:adequate :inadequate} verdict)
       (or (nil? pattern)
           (and (vector? pattern) (= 2 (count pattern)) (every? text? pattern)))
       (string? proposal) (reading? evidence)))

(defn- part? [{:keys [id statement resolver goal share needs] :as part}]
  (and (map? part)
       (= #{:id :statement :resolver :goal :share :vote :feasibility :built :needs} (set (keys part)))
       (vector? needs) (every? text? needs)
       (string? id) (string? statement) (map? resolver) (resolver? resolver)
       (set? goal) (rational-value? share)
       (or (nil? (:vote part)) (vote? (:vote part)))
       (or (nil? (:feasibility part)) (reading? (:feasibility part)))
       (let [built (:built part)]
         (or (nil? built)
             (and (vector? built) (= 2 (count built))
                  (string? (first built)) (reading? (second built)))))))

(defn- source-index? [x]
  (and (integer? x) (not (neg? x))))

(defn- source-indices?
  "Every element of the vector after its tag is a nonnegative integer."
  [source]
  {:pre [(vector? source)]}
  (let [n (count source) i 1]
    ^{:decreases (-' n i)}
    (loop [i i]
      (cond
        (>= i n) true
        (source-index? (get source i)) (recur (inc' i))
        :else false))))

(defn- source? [source]
  (and (vector? source)
       (= (count source) (case (first source)
                           :mission 1
                           (:statement :words :reason) 2
                           :condition 3
                           nil))
       (source-indices? source)))

(defn proposal?
  "LifecycleSplit.Proposal and Part. Check the carrier separately from Valid.
   The assembly review has the vote shape. Parts use the same split reading."
  [{:keys [parent proposer assembly review parts text fit source blueprints failures] :as p
    proposal-name :name}]
  (and (map? p)
       (= #{:parent :proposer :assembly :review :parts :text :fit :source :name :blueprints :failures}
          (set (keys p)))
       (string? proposal-name) (vector? blueprints) (every? text? blueprints) (string? failures)
       (row? parent) (string? proposer) (string? assembly) (string? text)
       ;; Proposal.fit is a FittedPattern × Verdict, independent of VerdictOn.fit.
       (or (nil? fit) (and (vector? fit) (= 2 (count fit))
                           (click/fitted? (first fit))
                           (get #{:fits :does-not :could-not-say} (second fit))))
       ;; fitted? already requires cite to have exactly the three input sets.
       (map? source) (= (set (keys source)) (set (keys (:cite (first fit)))))
       (every? source? (vals source))
       (or (nil? review) (vote? review))
       (sequential? parts) (every? part? parts)))

(defn posterior
  "Part.posterior and part_moves. Only the feasibility reading moves belief."
  [{:keys [share feasibility]}]
  (if feasibility (click/update share (:value feasibility)) share))

(defn cut
  "LifecycleSplit.cut. The ith point from one to b in n equal steps."
  [b n i]
  (if (zero? n) 1 (-' 1 (/ (*' i (-' 1 b)) n))))

(defn- ratio-at
  "LifecycleSplit.ratios. The ith cut divided by its predecessor."
  [b n i]
  (let [previous (cut b n i)]
    (if (zero? previous) 0 (/ (cut b n (inc' i)) previous))))

(defn ratios
  "LifecycleSplit.ratios. Divide each cut by its predecessor, in order."
  [b n k]
  (let [i 0]
    ^{:decreases (-' k i)}
    (loop [i i result []]
      (if (< i k)
        (recur (inc' i) (conj result (ratio-at b n i)))
        result))))

(defn- exact-root
  "Find a nonnegative integer nth root by binary search. For x > 1 a
   root would be at least two, so n must be less than the bit length."
  [x n]
  (let [x (biginteger x)
        bits (.bitLength x)]
    (cond
      (or (<= x 1) (= n 1)) x
      (>= n bits) nil
      :else
      (let [lo 1N
            hi (.shiftLeft java.math.BigInteger/ONE (int (quot (-' (+' bits n) 1) n)))]
        ^{:decreases (-' (inc' hi) lo)}
        (loop [lo lo hi hi]
          (when (<= lo hi)
            (let [mid (quot (+' lo hi) 2)
                  power (.pow (biginteger mid) (int n))]
              (cond
                (= power x) mid
                (< power x) (recur (inc' mid) hi)
                :else (recur lo (dec' mid))))))))))

(defn shares
  "LifecycleSplit.shares, shares_equal, shares_product and shares_inside.
   A reduced fraction has a rational root exactly when both integers do."
  [b n]
  {:pre [(rational-value? b) (integer? n) (not (neg? n))]}
  (cond
    (zero? n) []
    (neg? b) (into [b] (repeat (dec n) 1))
    :else
    (let [numer (if (ratio? b) (numerator b) b)
          den (if (ratio? b) (denominator b) 1)
          a (exact-root numer n)
          d (when a (exact-root den n))
          root (when d (/ a d))]
      (if root
        (vec (repeat n root))
        (ratios b n n)))))

(defn- share-of [part]
  (:share part))

(defn before "LifecycleSplit.before." [p]
  (reduce *' 1 (mapv share-of (:parts p))))

(defn- part-share [part]
  {:pre [(map? part)]}
  (:share part))

(defn- posteriors [{:keys [review parts]}]
  (if review (mapv posterior parts) (mapv part-share parts)))

(defn after "LifecycleSplit.after. Without a review, use the original shares." [p]
  (reduce *' 1 (posteriors p)))

(defn- batch-row
  "LifecycleSplit.mentioned. The row of a batch item's first element."
  [item]
  (:row (first item)))

(defn- entry-row
  "LifecycleSplit.mentioned. The row a supplied item names."
  [item]
  (:row item))

(defn mentioned
  "LifecycleSplit.mentioned. Reserve the attempted, cited and assumed ids."
  [trail-entry]
  (let [kind (nth trail-entry 0 nil)
        entry (nth trail-entry 1 nil)
        detail (nth trail-entry 2 nil)
        answer (nth trail-entry 3 nil)
        assumptions (nth trail-entry 5 nil)]
    (case kind
      :typing [(get-in entry [:before :id]) (get-in entry [:after :id])
               (get-in entry [:observation :evidence :hole-id])]
      :fill (into [(:hole-id detail)] assumptions)
      :not-done (into [(:row entry)] (:assumptions entry))
      :part-refuted
      (let [row (get-in entry [:reading :hole-id]) parent (:parent entry)
            ids (if (nil? parent) [row] [row parent])]
        (into (into ids (:removed entry)) (:reopened entry)))
      (:returned :conditions :operator-answer :length-reached :skim :naming) []
      :proposals [entry]
      (:none-fits :written :fitted :no-answer) [(:row entry)]
      :rejected
      (let [action (when (vector? entry) [(second entry)])
            [tag data observation assumed] (when (vector? answer) answer)]
        (into (vec action)
              (case tag
                (:typing :unjudged :fit) [(:row data)]
                :batch (mapv batch-row data)
                :fill (into [(:hole-id observation)] assumed)
                :not-done (into [(:row data)] (:assumptions data))
                :supply (mapv entry-row data)
                [])))
      [])))

(defn- row-id [r] (get-in r [:hole :id]))

(defn- id-of [part]
  (:id part))

(defn- trail-mentions
  "LifecycleSplit.used. The ids each trail entry mentions, in trail order."
  [trail]
  (let [pending (seq trail)]
    ^{:decreases (count pending)}
    (loop [pending pending ids []]
      (if (nil? pending)
        ids
        (recur (next pending) (into ids (mentioned (first pending))))))))

(defn- split-ids
  "LifecycleSplit.used. A ledger entry reserves its parent and part ids."
  [{:keys [proposal]}]
  (into [(row-id (:parent proposal))] (mapv id-of (:parts proposal))))

(defn- split-mentions
  "LifecycleSplit.used. The ids each ledger entry reserves, in ledger order."
  [splits]
  (let [pending (seq splits)]
    ^{:decreases (count pending)}
    (loop [pending pending ids []]
      (if (nil? pending)
        ids
        (recur (next pending) (into ids (split-ids (first pending))))))))

(defn used
  "LifecycleSplit.used. Only entries in :splits reserve the part ids,
   including those of a refused split. A draft mentions just its row."
  [{:keys [saved]}]
  (into (into (mapv row-id (get-in saved [:mission :rows])) (trail-mentions (:trail saved)))
        (split-mentions (:splits saved))))

(defn- extend-ancestry [entries from reached]
  {:pre [(vector? entries) (set? reached)]}
  (let [i 0]
    ^{:decreases (-' (count entries) i)}
    (loop [i i ids reached]
      (if (= i (count entries))
        ids
        (let [entry (get entries i) proposal (:proposal entry) parent (row-id (:parent proposal))]
          (recur (inc' i)
                 (if (and (click/active? entry) (or (= parent from) (contains? reached parent)))
                   (into ids (mapv click/part-id (:parts proposal)))
                   ids)))))))

(defn- entry-names [entry]
  {:pre [(map? entry)]}
  (mapv click/part-id (get-in entry [:proposal :parts])))

(defn- entry-name-set
  "LifecycleSplit.ancestor. Every part id of the ledger, as a set."
  [entries]
  {:pre [(vector? entries)]}
  (let [i 0]
    ^{:decreases (-' (count entries) i)}
    (loop [i i names #{}]
      (if (= i (count entries))
        names
        (recur (inc' i) (into names (entry-names (get entries i))))))))

(defn ancestor?
  "LifecycleSplit.ancestor. Positive-length reachability through active edges."
  [{:keys [saved]} from to]
  {:pre [(map? saved)]}
  (let [entries (vec (:splits saved))
        names (entry-name-set entries)
        reached #{}]
    ^{:decreases (-' (count names) (count reached))}
    (loop [reached reached]
      (let [expanded (extend-ancestry entries from reached)]
        (cond
          (contains? expanded to) true
          (= reached expanded) false
          :else (recur expanded))))))

(defn- goal [saved id]
  (get (get (get saved :mission) :want-of) id #{}))

(defn parent-statement
  "LifecycleSplit.parentStatement. Only the leading list can supply the
   initial row's statement. Leading skims and answers reserve no list."
  [saved row]
  {:pre [(map? saved) (vector? (:trail saved)) (map? row)]}
  (let [trail (:trail saved)
        entry (get trail (click/preamble-size trail))
        judged (second entry)]
    (when (and (= :conditions (first entry)) (= "initial" (row-id row))
               (= (:text-hash judged) (get-in row [:hole :place :reading :content-sha256])))
      judged)))

(defn parent-quote
  "LifecycleSplit.parentQuote. Match a place among all the quotations."
  [saved row place]
  (let [pending (seq (:conditions (parent-statement saved row)))]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) nil
        (= place (:place (first pending))) (first pending)
        :else (recur (next pending))))))

(defn- open-quote? [condition]
  (not (:ticked condition)))

(defn- quote-words [condition]
  (:words condition))

(defn from-list
  "LifecycleSplit.fromList. A sole open fact uses only the open words.
   Otherwise keep every quotation in order, including ticks."
  [row judged]
  {:pre [(map? row) (map? judged)]}
  (let [conditions (:conditions judged)
        quoted (if (= 1 (count (click/goals judged)))
                 (filterv open-quote? conditions)
                 conditions)
        words (str/join "\n" (mapv quote-words quoted))
        hole (assoc (:hole row) :typing {:kind :typed :statement words})]
    (assoc row :hole hole :belief (or (:belief row) (:adequacy step/provisional)))))

(defn- current-list [saved row text-hash]
  (let [judged (parent-statement saved row)]
    (when judged
      (when (and (nil? (click/list-issue judged text-hash))
                 (= (click/goals judged) (goal saved (row-id row))))
        judged))))

(defn parent-on?
  "LifecycleSplit.parentOn. A list can type an untyped row under the
   parent's original reading of the same bytes. Keep the row's span."
  [saved row parent]
  {:pre [(map? saved) (map? row) (map? parent)]}
  (or (= row parent)
      (and (= :untyped (get-in row [:hole :typing :kind]))
           (let [row-hash (get-in row [:hole :place :reading :content-sha256])
                 old (get-in parent [:hole :place :reading])]
             (and (= row-hash (:content-sha256 old))
                  (let [judged (current-list saved row row-hash)]
                    (and (some? judged)
                         (= parent (from-list (assoc-in row [:hole :place :reading] old)
                                              judged)))))))))

(defn- needs-named?
  "LifecycleSplit.namesPresent. Each need is a truthy member of ids."
  [ids needs]
  (let [pending (seq needs)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) true
        (get ids (first pending)) (recur (next pending))
        :else false))))

(defn- rows-needs-named?
  "LifecycleSplit.namesPresent. The needs of every row, in row order."
  [ids rows]
  (let [pending (seq rows)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) true
        (needs-named? ids (:needs (first pending))) (recur (next pending))
        :else false))))

(defn names-present?
  "LifecycleSplit.namesPresent. Check all needs before rerouting, including
   those of set-aside rows."
  [saved]
  (let [rows (get-in saved [:mission :rows])
        ids (set (mapv row-id rows))]
    (rows-needs-named? ids rows)))

(defn- listed-row? [view saved row]
  (and (step/can-work? (get-in saved [:mission :rows]) row)
       (= (get-in row [:hole :place :reading :content-sha256]) (:text-hash view))
       (not (click/settled? saved row))
       (some? (current-list saved row (:text-hash view)))))

(defn single-miss?
  "A singleton miss that can support a question on this untyped row.
   The comparison alone cannot supply its parent's statement."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row)]}
  (and (listed-row? view saved row) (click/single-miss-witness? view saved row)))

(defn listed-ask?
  "LifecycleClick.listedAsk. A workable row and current judged list
   can use a partial statement or a complete miss on the sole open fact."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row)]}
  (and (listed-row? view saved row)
       (let [part (click/may-split? view saved row)]
         (if (:refusal part) part (or part (click/single-miss-witness? view saved row))))))

(defn can-ask?
  "LifecycleClick.canAsk. A worker's report needs no judged list."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row)]}
  (let [listed (listed-ask? view saved row)]
    (if (:refusal listed) listed (or listed (click/worker-ready? view saved row)))))

(defn spare-names
  "LifecycleClick.spareNames. Provisional allowance per mission."
  []
  {:pre []}
  (:spare-names settings/settings))

(defn- collect-facts [items mission i facts]
  {:pre [(vector? items) (integer? i) (<= 0 i) (<= i (count items))]
   :decreases (-' (count items) i)}
  (if (< i (count items))
    (let [item (nth items i)
          wanted (if mission (get (get mission :want-of) (row-id item) #{}) (:goal item))]
      (recur items mission (inc' i) (into facts wanted)))
    facts))

(defn part-facts-of [proposal]
  {:pre [(map? proposal)]}
  (collect-facts (vec (:parts proposal)) nil 0 #{}))

(defn row-facts [saved]
  {:pre [(map? saved)]}
  (let [mission (:mission saved)]
    (collect-facts (vec (:rows mission)) mission 0 (:stated mission))))

(defn- spent-facts [entries reserved? i facts]
  {:pre [(vector? entries) (integer? i) (<= 0 i) (<= i (count entries))]
   :decreases (-' (count entries) i)}
  (if (< i (count entries))
    (let [entry (nth entries i)]
      (if (:accepted entry)
        (let [earlier (row-facts (:original entry))
              parts (part-facts-of (:proposal entry))
              names (if reserved? (set/difference parts earlier) (into earlier parts))]
          (recur entries reserved? (inc' i) (into facts names)))
        (recur entries reserved? (inc' i) facts)))
    facts))

(defn reserved-names
  "Names introduced by accepted splits remain spent after restoration."
  [saved]
  {:pre [(map? saved)]}
  (spent-facts (vec (:splits saved)) true 0 #{}))

(defn new-names [saved proposal]
  {:pre [(map? saved) (map? proposal)]}
  (set/difference (part-facts-of proposal)
                  (spent-facts (vec (:splits saved)) false 0 (row-facts saved))))

(defn inherited-names? [saved proposal]
  {:pre [(map? saved) (map? proposal)]}
  (let [outside (set/difference (part-facts-of proposal) (goal saved (row-id (:parent proposal))))]
    (empty? (set/intersection outside (reserved-names saved)))))

(defn- separate-names? [parts fresh i seen]
  {:pre [(vector? parts) (integer? i) (<= 0 i) (<= i (count parts))]
   :decreases (-' (count parts) i)}
  (if (< i (count parts))
    (let [names (set/intersection fresh (:goal (nth parts i)))]
      (if (empty? (set/intersection names seen))
        (recur parts fresh (inc' i) (into seen names))
        false))
    true))

(defn- over-limit? [saved proposal n]
  (> (count (into (reserved-names saved) (new-names saved proposal))) n))

(defn names-ok?
  "LifecycleClick.namesOK. Only the parent's own reserved names can
   descend. Each freshly introduced name belongs to one part."
  ([saved proposal]
   {:pre [(map? saved) (map? proposal)]}
   (names-ok? saved proposal (spare-names)))
  ([saved proposal n]
   {:pre [(map? saved) (map? proposal) (integer? n) (<= 0 n)]}
   (and (not (over-limit? saved proposal n))
        (inherited-names? saved proposal)
        (separate-names? (vec (:parts proposal)) (new-names saved proposal) 0 #{}))))

(defn- goal-seen? [goals wanted i]
  {:pre [(vector? goals) (integer? i) (<= 0 i) (<= i (count goals))]
   :decreases (-' (count goals) i)}
  (if (< i (count goals))
    (if (= wanted (nth goals i)) true (recur goals wanted (inc' i)))
    false))

(defn- lineage [ledger id entries i goals]
  {:pre [(vector? entries) (integer? i) (<= 0 i) (<= i (count entries))]
   :decreases (-' (count entries) i)}
  (if (< i (count entries))
    (let [entry (nth entries i)
          parent (row-id (get-in entry [:proposal :parent]))
          wanted (goal (:original entry) parent)]
      (recur ledger id entries (inc' i)
             (if (and (ancestor? ledger parent id) (not (goal-seen? goals wanted 0)))
               (conj goals wanted)
               goals)))
    goals))

(defn ancestral-goals
  "LifecycleSplit.ancestralGoals. Follow active edges, then check every
   ledger entry for those parents. Keep distinct goals in ledger order."
  [ledger id]
  {:pre [(map? ledger) (string? id)]}
  (lineage ledger id (vec (get-in ledger [:saved :splits])) 0 []))

(defn- row-collision? [saved rows parent part final? i]
  {:pre [(vector? rows) (integer? i) (<= 0 i) (<= i (count rows))]
   :decreases (-' (count rows) i)}
  (if (< i (count rows))
    (let [id (row-id (nth rows i))]
      (if (and (= (:goal part) (goal saved id))
               (not (and (= id parent) final? (seq (:needs part)))))
        true
        (recur saved rows parent part final? (inc' i))))
    false))

(defn- part-failures
  "Valid.parts. Only the last part can repeat its parent, with a need of
   its own. Inherited needs do not count. Ancestors are always excluded."
  [reserved collision? ancestors operator? part]
  (let [bad-id (if (empty? (:id part)) #{:id} #{})
        used-id (if (contains? reserved (:id part)) (conj bad-id :used) bad-id)
        words (if (empty? (:statement part)) (conj used-id :statement) used-id)
        low (if (neg? (:share part)) (conj words :lower-bound) words)
        high (if (> (:share part) 1) (conj low :upper-bound) low)
        empty-goal (if (empty? (:goal part)) (conj high :goal) high)
        resolver (if (and operator? (not= :operator (get-in part [:resolver :kind])))
                   (conj empty-goal :resolver) empty-goal)
        current (if collision? (conj resolver :current-goal) resolver)]
    (if (goal-seen? ancestors (:goal part) 0) (conj current :ancestor-goal) current)))

(defn- part-details [saved parts id reserved ancestors operator? i details]
  {:pre [(vector? parts) (integer? i) (<= 0 i) (<= i (count parts))]
   :decreases (-' (count parts) i)}
  (if (< i (count parts))
    (let [part (nth parts i)
          collision? (row-collision? saved (vec (get-in saved [:mission :rows])) id part
                                     (= (inc' i) (count parts)) 0)
          errors (part-failures reserved collision? ancestors operator? part)]
      (recur saved parts id reserved ancestors operator? (inc' i)
             (if (empty? errors) details (assoc details i {:id (:id part) :failed errors}))))
    details))

(defn- distinct-part-goals? [parts i goals]
  {:pre [(vector? parts) (integer? i) (<= 0 i) (<= i (count parts))]
   :decreases (-' (count parts) i)}
  (if (< i (count parts))
    (let [wanted (:goal (nth parts i))]
      (if (goal-seen? goals wanted 0)
        false
        (recur parts (inc' i) (conj goals wanted))))
    true))

(defn- observed-by
  "LifecycleSplit.observedBy. Check identity, independence and instrument."
  [proposer id observation]
  (let [hole-id (if (not= id (:hole-id observation)) #{:hole-id} #{})
        author (if (not= proposer (:author observation)) (conj hole-id :author) hole-id)
        judge (if (empty? (:judge observation)) (conj author :judge) author)
        independent (if (step/independent? observation) judge (conj judge :independent))]
    (if (not= (:instrument step/provisional) (:instrument observation))
      (conj independent :instrument)
      independent)))

(defn- vote-failures
  "LifecycleSplit.voteOK and approved, for both assembly and part text."
  [proposer id text expected-pattern {:keys [proposal verdict pattern evidence] :as vote}]
  (if (nil? vote)
    #{:missing}
    (let [observed (observed-by proposer id evidence)
          judged (if (not= :adequate verdict) (conj observed :verdict) observed)
          stated (if (not= text proposal) (conj judged :statement) judged)
          valued (if (not= (:value evidence)
                           (if (= :adequate verdict) :passing-witness :recorded-mismatch))
                   (conj stated :value)
                   stated)]
      (if (not= expected-pattern pattern) (conj valued :pattern) valued))))

(defn- feasibility-failures
  "LifecycleSplit.approved. Match the part vote's judge and revision.
   A mismatch refuses the split independently of the product."
  [proposer {:keys [id vote feasibility]}]
  (if (nil? feasibility)
    #{:missing}
    (let [evidence (:evidence vote)
          observed (observed-by proposer id feasibility)
          valued (if (not= :passing-witness (:value feasibility)) (conj observed :value) observed)
          judged (if (and vote (not= (:judge evidence) (:judge feasibility)))
                   (conj valued :same-judge)
                   valued)]
      (if (and vote (not= (:artifact-revision evidence) (:artifact-revision feasibility)))
        (conj judged :same-revision)
        judged))))

(defn- vote-failures-by-part
  "LifecycleSplit.voteOK for each part, keyed by zero-based position."
  [proposer parts]
  (let [pending (seq parts) i 0]
    ^{:decreases (count pending)}
    (loop [pending pending i i result {}]
      (if (nil? pending)
        result
        (let [part (first pending)
              failed (vote-failures proposer (:id part) (:statement part) nil (:vote part))]
          (recur (next pending) (inc' i)
                 (if (seq failed) (assoc result i {:id (:id part) :failed failed}) result)))))))

(defn- feasibility-failures-by-part
  "LifecycleSplit.approved. Feasibility failures keyed by zero-based position."
  [proposer parts]
  (let [pending (seq parts) i 0]
    ^{:decreases (count pending)}
    (loop [pending pending i i result {}]
      (if (nil? pending)
        result
        (let [part (first pending)
              failed (feasibility-failures proposer part)]
          (recur (next pending) (inc' i)
                 (if (seq failed) (assoc result i {:id (:id part) :failed failed}) result)))))))

(defn- approval-failures
  "LifecycleSplit.approved. Keep assembly, vote and feasibility failures separate."
  [{:keys [review proposer parent assembly parts fit]}]
  (let [review-errors (vote-failures proposer (row-id parent) assembly (:pattern (first fit)) review)
        votes (vote-failures-by-part proposer parts)
        feasibility (feasibility-failures-by-part proposer parts)
        reviewed (if (seq review-errors) #{:review} #{})
        voted (if (seq votes) (conj reviewed :votes) reviewed)]
    {:review review-errors :votes votes :feasibility feasibility
     :approval (if (seq feasibility) (conj voted :feasibility) voted)}))

(defn approved?
  "LifecycleSplit.approved on a well-formed proposal."
  [p]
  (empty? (:approval (approval-failures p))))

(defn- unique? [xs] (= (count xs) (count (set xs))))

(defn- at-index [xs i]
  (when (< i (count xs))
    (nth xs i)))

(defn source-text
  "LifecycleSplit.sourceText and refusalText. Read a zero-based trail
   position on the proposed parent's own reading. A refusal need not be
   recent or cover a nonempty part. An empty string is still a source."
  [saved parent text source]
  (let [kind (nth source 0 nil)
        i (nth source 1 nil)
        j (nth source 2 nil)]
    (when (source? source)
      (let [id (row-id parent)
            reading-hash (get-in parent [:hole :place :reading :content-sha256])
            entry (when i (at-index (:trail saved) i))
            tag (nth entry 0 nil)
            data (nth entry 1 nil)
            omitted (nth entry 2 nil)
            found (nth entry 4 nil)
            covered (nth entry 5 nil)
            words (nth entry 6 nil)]
        (case kind
          :mission text
          (:statement :words)
          (when (and (= :typing tag)
                     (= id (get-in data [:before :id]))
                     (= reading-hash (get-in data [:observation :evidence :artifact-revision]))
                     (click/leaves-out? data (set/union omitted found) covered))
            (if (= :words kind) words (get-in data [:observation :proposal])))
          :condition (when (= i (click/preamble-size (:trail saved)))
                       (:words (at-index (:conditions (parent-statement saved parent)) j)))
          :reason (case tag
                    :fill (when (and (= id (:hole-id omitted))
                                     (= {:kind :typed :statement data} (get-in parent [:hole :typing]))
                                     (= :recorded-mismatch (:value omitted))
                                     (= reading-hash (:text-hash words))
                                     (= :statement (get-in words [:review :diagnosis :fault])))
                            (get-in words [:review :diagnosis :words]))
                    :not-done (when (and (= id (:row data))
                                         (seq (:text-hash data)) (= reading-hash (:text-hash data)))
                                (:reason data))
                    nil)
          nil)))))

(defn- goal-union
  "LifecycleSplit.Valid.covers and splitFit. The union of the part goals, in order."
  [parts]
  (let [pending (seq parts)]
    ^{:decreases (count pending)}
    (loop [pending pending covered #{}]
      (if (nil? pending)
        covered
        (recur (next pending) (set/union covered (:goal (first pending))))))))

(defn- union-all
  "LifecycleSplit.Fitted. Add each set of failures to the common ones."
  [start sets]
  (let [pending (seq sets)]
    ^{:decreases (count pending)}
    (loop [pending pending result start]
      (if (nil? pending)
        result
        (recur (next pending) (set/union result (first pending)))))))

(defn- all-contained?
  "Each element of xs is a member of s."
  [xs s]
  (let [pending (seq xs)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) true
        (contains? s (first pending)) (recur (next pending))
        :else false))))

(defn- within?
  "The subset test of clojure.set, written out: no larger, and every element held."
  [xs s]
  (and (<= (count xs) (count s)) (all-contained? xs s)))

(defn- cite-check
  "LifecycleSplit.citedAt. The cited conditions of the fitted pattern on content."
  [mission held parent pattern verdict content cite]
  (fit/cited-conditions mission held content parent
                        (assoc (assoc pattern :verdict verdict) :cite cite)))

(defn- citation-failures
  "LifecycleSplit.splitFit and citedAt. Each cited fact, in the order of the
   pattern's citations, with a missing source or a failed citation."
  [saved parent text source mission held pattern verdict]
  (let [pending (seq (:cite pattern))]
    ^{:decreases (count pending)}
    (loop [pending pending result {}]
      (if (nil? pending)
        result
        (let [item (first pending)
              fact (nth item 0 nil)
              span (nth item 1 nil)
              content (source-text saved parent text (get source fact))
              failed (cond
                       (nil? content) #{:source}
                       (contains? (cite-check mission held parent pattern verdict content {fact span})
                                  :citation)
                       #{:citation}
                       :else nil)]
          (recur (next pending) (if failed (assoc result fact failed) result)))))))

(defn- fitted-failures
  "LifecycleSplit.Fitted, splitFit and citedAt. Check the common conditions
   even with no citations, then each span on the bytes of its own source."
  [saved {:keys [parent text proposer parts fit source]}]
  (if-not fit
    {:fitted #{:missing} :citations {}}
    (let [pattern (nth fit 0 nil)
          verdict (nth fit 1 nil)
          mission (:mission saved)
          held (fit/facts mission)
          then (get-in pattern [:square :then])
          wanted (goal saved (row-id parent))
          covered (goal-union parts)
          citations (citation-failures saved parent text source mission held pattern verdict)
          common (cite-check mission held parent pattern verdict text {})
          writer (click/written-by? saved (second (:pattern pattern)) (:judge pattern))]
      (if (:refusal writer)
        writer
        (let [cited (union-all common (vals citations))
              judged (if writer (conj cited :writer-judged) cited)
              proposed (if (not= proposer (:fitter pattern)) (conj judged :proposer) judged)
              then-covered (if (within? then covered) proposed (conj proposed :then-covered))]
          {:citations citations
           :fitted (if (within? (set/difference wanted held) then)
                     then-covered
                     (conj then-covered :outstanding-covered))})))))

(defn- built-failures
  "LifecycleSplit.BuiltOK. The builder need not be the proposer."
  [{:keys [id statement resolver built feasibility]}]
  (let [q (nth built 0 nil)
        observation (nth built 1 nil)
        by-operator (if (and built (= :operator (:kind resolver))) #{:resolver} #{})
        stated (if (and built (not= q statement)) (conj by-operator :statement) by-operator)
        hole (if (and built (not= id (:hole-id observation))) (conj stated :hole-id) stated)
        independent (if (and built (not (step/independent? observation)))
                      (conj hole :independent)
                      hole)
        instrument (if (and built (not= (:instrument step/provisional) (:instrument observation)))
                     (conj independent :instrument)
                     independent)
        valued (if (and built (not= :passing-witness (:value observation)))
                 (conj instrument :value)
                 instrument)]
    (if (and built feasibility (= (:artifact-revision feasibility) (:artifact-revision observation)))
      (conj valued :different-revision)
      valued)))

(defn- built-failures-by-part
  "LifecycleSplit.BuiltOK for each part, keyed by zero-based position."
  [parts]
  (let [pending (seq parts) i 0]
    ^{:decreases (count pending)}
    (loop [pending pending i i result {}]
      (if (nil? pending)
        result
        (let [part (first pending)
              failed (built-failures part)]
          (recur (next pending) (inc' i)
                 (if (seq failed) (assoc result i {:id (:id part) :failed failed}) result)))))))

(defn- first-position
  "LifecycleSplit.Valid.earlier. The first index of x in ids, or -1."
  [ids x]
  {:pre [(vector? ids)]}
  (let [i 0]
    ^{:decreases (-' (count ids) i)}
    (loop [i i]
      (cond
        (= i (count ids)) -1
        (= (get ids i) x) i
        :else (recur (inc' i))))))

(defn- needs-earlier?
  "LifecycleSplit.Valid.earlier. Each need is a sibling strictly before position."
  [ids needs position]
  (let [pending (seq needs)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (if (nil? pending)
        true
        (let [k (first-position ids (first pending))]
          (if (and (< -1 k) (< k position))
            (recur (next pending))
            false))))))

(defn- part-earlier?
  "LifecycleSplit.Valid.earlier for one part."
  [ids {:keys [id needs]}]
  (needs-earlier? ids needs (first-position ids id)))

(defn- earlier?
  "LifecycleSplit.Valid.earlier. Compare first positions in this proposal."
  [parts]
  (let [ids (mapv id-of parts)
        pending (seq parts)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) true
        (part-earlier? ids (first pending)) (recur (next pending))
        :else false))))

(defn- parent-available?
  "LifecycleSplit.Valid.available. Some in-scope row carries the parent."
  [saved rows parent]
  (let [pending (seq rows)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) false
        (let [row (first pending)]
          (and (= :in-scope (:scope row)) (parent-on? saved row parent)))
        true
        :else (recur (next pending))))))

(defn- lists-id?
  "LifecycleSplit.Valid. A truthy id occurs among the needs."
  [needs id]
  (let [pending (seq needs)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) false
        (and id (= id (first pending))) true
        :else (recur (next pending))))))

(defn eligibility
  "LifecycleSplit.Valid, allocation and approved. Part, vote and feasibility
   errors name the zero-based position, id and clauses. The assembly review
   has its own clauses. Strict growth is a separate requirement of accepts."
  ([ledger p] (eligibility ledger p (spare-names)))
  ([{:keys [saved] :as ledger} {:keys [parent proposer assembly parts] :as p} n]
   (let [error (or (click/save-error saved) (when-not (proposal? p) :invalid-proposal))]
     (if error
       {:error error}
       (let [rows (get-in saved [:mission :rows])
             id (row-id parent)
             reserved (set (used ledger))
             ancestral (ancestral-goals ledger id)
             operator? (= :operator (get-in parent [:hole :resolver :kind]))
             details (part-details saved (vec parts) id reserved ancestral operator? 0 {})
             fit-check (fitted-failures saved p)]
         (if (:refusal fit-check)
           fit-check
           (let [fitted (:fitted fit-check)
                 citations (:citations fit-check)
                 built (built-failures-by-part parts)
                 checks (approval-failures p)
                 approval (:approval checks)
                 ;; The clauses of Valid, tested in this order, each adding its tag.
                 names (if (names-ok? saved p n) approval (conj approval :names))
                 available (if (parent-available? saved rows parent) names (conj names :available))
                 present (if (names-present? saved) available (conj available :names-present))
                 typed (if (= :typed (get-in parent [:hole :typing :kind])) present (conj present :typed))
                 prior (if (= (:belief parent) (before p)) typed (conj typed :prior))
                 allocation (if (= (mapv share-of parts) (shares (before p) (count parts)))
                              prior
                              (conj prior :allocation))
                 assembled (if (empty? assembly) (conj allocation :assembly) allocation)
                 proposed (if (empty? proposer) (conj assembled :proposer) assembled)
                 unique-rows (if (unique? (mapv row-id rows)) proposed (conj proposed :unique))
                 sized (if (< (count parts) 2) (conj unique-rows :size) unique-rows)
                 unique-ids (if (unique? (mapv id-of parts)) sized (conj sized :ids))
                 not-self (if (lists-id? (:needs parent) id)
                            (conj unique-ids :parent-not-self)
                            unique-ids)
                 ordered (if (earlier? parts) not-self (conj not-self :earlier))
                 distinct-goals (if (distinct-part-goals? (vec parts) 0 []) ordered (conj ordered :distinct))
                 part-checked (if (seq details) (conj distinct-goals :parts) distinct-goals)
                 fit-checked (if (seq fitted) (conj part-checked :fitted) part-checked)
                 build-checked (if (seq built) (conj fit-checked :built) fit-checked)
                 failed (if (within? (goal saved id) (goal-union parts))
                          build-checked
                          (conj build-checked :covers))]
             (assoc (assoc (assoc (assoc (assoc checks :failed failed) :parts details)
                                  :fitted fitted)
                           :citations citations)
                    :built built))))))))

(defn accepts?
  "LifecycleSplit.accepts and rise. Equality at either endpoint is insufficient."
  ([ledger p] (accepts? ledger p (spare-names)))
  ([ledger p n]
   {:pre [(map? ledger) (integer? n) (<= 0 n)]}
   (and (not= :mixed-split-cost-levels (review-level-form p))
        (let [checks (eligibility ledger p n)]
          (if (:refusal checks)
            checks
            (and (= #{} (:failed checks)) (< (before p) (after p))))))))

(defn child
  "LifecycleSplit.child and builtFacts. A built part gets a second update
   on installation. The entry and rise retain only the feasibility posterior."
  [p {:keys [id resolver statement built] :as part}]
  (let [belief (posterior part)]
    {:hole {:id id :place (get-in p [:parent :hole :place]) :resolver resolver
            :typing {:kind (if built :filled :typed) :statement statement}}
     :scope :in-scope :needs (into (vec (get-in p [:parent :needs])) (:needs part))
     :belief (if built (click/update belief (:value (second built))) belief)}))

(defn route
  "LifecycleSplit.route. Installation and restoration share the same routing."
  [proposal row]
  {:pre [(map? proposal) (map? row)]}
  (click/route proposal row))

(defn install
  "LifecycleSplit.install, install_unique, replace and goals. Keep the parent goal and every
   unrelated goal. The children occupy the parent's original position."
  [saved {:keys [parent parts] :as p}]
  (let [id (row-id parent)
        mission (:mission saved)
        rows (vec (:rows mission))
        parts (vec parts)
        j 0
        children
        ^{:decreases (-' (count parts) j)}
        (loop [j j result []]
          (if (= j (count parts))
            result
            (recur (inc' j) (conj result (child p (get parts j))))))
        i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i installed []]
      (if (= i (count rows))
        (let [k 0
              want
              ^{:decreases (-' (count parts) k)}
              (loop [k k want (:want-of mission)]
                (if (= k (count parts))
                  want
                  (let [part (get parts k)]
                    (recur (inc' k) (assoc want (:id part) (:goal part))))))]
          (assoc saved :mission (assoc (assoc mission :rows installed) :want-of want)))
        (let [row (get rows i)]
          (recur (inc' i) (if (= id (row-id row))
                            (into installed children)
                            (conj installed (route p row)))))))))

(defn split-row
  "LifecycleSplit.split and rejected. A malformed Proposal leaves the ledger
   intact. Every well-formed proposal adds one Entry, even on refusal.
   On acceptance restore completed parents newest first, including this split."
  ([ledger p] (split-row ledger p (spare-names)))
  ([{:keys [saved] :as ledger} p n]
   {:pre [(map? ledger) (integer? n) (<= 0 n)]}
   (let [form (review-level-form p)
         error (or (click/save-error saved)
                   (when (contains? #{:invalid-split-cost-level :mixed-split-cost-levels} form) form)
                   (when-not (proposal? p) :invalid-proposal))]
     (if error
       (assoc ledger :error error)
       (let [accepted (accepts? ledger p n)]
         (if (:refusal accepted)
           accepted
           (let [entry {:original (dissoc saved :current) :proposal p :accepted accepted
                        :posteriors (posteriors p) :ended false}
                 state (if accepted (install saved p) saved)
                 recorded (assoc state :splits (conj (vec (:splits state)) entry))]
             {:saved (if accepted (click/restore-completed recorded) recorded)})))))))

(defn roll
  "LifecycleNestedSplit.roll. Read an absent parent of an active split."
  [{:keys [proposal] :as entry} saved]
  {:pre [(map? entry) (map? saved)]}
  (cond
    (or (not (click/active? entry)) (not (click/absent? saved proposal))) saved
    (click/complete? saved proposal) (click/restore-rows saved proposal)
    :else (let [mission (:mission saved)
                parent (assoc (:parent proposal) :belief (click/belief saved proposal))]
            (assoc saved :mission (assoc mission :rows (into [parent] (:rows mission)))))))

(defn at-entry
  "LifecycleNestedSplit.atEntry. Read strictly later entries, latest first."
  [{:keys [saved]} n]
  {:pre [(map? saved) (integer? n)]}
  (let [entries (:splits saved) k (count entries)]
    ^{:decreases k}
    (loop [k k state saved]
      (if (and (pos? k) (> k (inc' n)))
        (let [i (dec k)]
          (recur i (roll (get entries i) state)))
        state))))

(defn read-all
  "LifecycleNestedSplit.readAll. Read the parents of active entries as a
   view, without changing the saved table from which the click works."
  [{:keys [saved] :as ledger}]
  {:pre [(map? saved)]}
  (at-entry ledger -1))

(defn work
  "LifecycleSplit.work, keepsRecord, work_step and work_list. Preserve the click's error or build
   error alongside the unchanged ledger if the click cannot run."
  [view ledger verdict]
  (let [result (click/click view (:saved ledger) verdict)]
    (if (:decision result)
      (assoc ledger :saved (:saved result))
      ;; merge of two maps, written out: nil when both are absent.
      (when (or ledger result) (conj (or ledger {}) result)))))

(defn check
  "Replay a split against the complete resulting ledger."
  [ledger proposal result]
  (and (proposal? proposal) (= (split-row ledger proposal) result)))


(defn listed-split? [view {:keys [parent text fit]}]
  (and (= text (:text view)) (some? fit)
       (click/listed-pattern? view (row-id parent) (first fit))
       (not (click/listed-writer? view (second (:pattern (first fit))) (:judge (first fit))))))

(defn- split-named?
  "LifecycleSplit.reviewedName. A ledger entry for this row and name."
  [id proposal-name {:keys [proposal]}]
  (and (= id (row-id (:parent proposal))) (= proposal-name (:name proposal))))

(defn- review-rejected?
  "LifecycleSplit.reviewedName. An unjudged rejection of this row and name's review."
  [id proposal-name trail-entry]
  (let [tag (nth trail-entry 0 nil)
        action (nth trail-entry 1 nil)
        answer (nth trail-entry 3 nil)]
    (and (= :rejected tag) (= [:split-by id proposal-name] action)
         (vector? answer) (= :review (first answer)))))

(defn- any-split-named?
  "LifecycleSplit.reviewedName. true at the first matching entry, else nil."
  [id proposal-name splits]
  (let [pending (seq splits)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) nil
        (split-named? id proposal-name (first pending)) true
        :else (recur (next pending))))))

(defn- any-review-rejected?
  "LifecycleSplit.reviewedName. true at the first matching entry, else nil."
  [id proposal-name trail]
  (let [pending (seq trail)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) nil
        (review-rejected? id proposal-name (first pending)) true
        :else (recur (next pending))))))

(defn reviewed-name?
  "LifecycleSplit.reviewedName. An unjudged rejection of a review
   closes that row and name too. A missing reply does not."
  [saved id proposal-name]
  (or (any-split-named? id proposal-name (:splits saved))
      (any-review-rejected? id proposal-name (:trail saved))))

(defn- unit-share?
  "LifecycleSplit.sharesMatch. The share lies in the closed unit interval."
  [part]
  (let [share (:share part)]
    (and (<= 0 share) (<= share 1))))

(defn shares-match?
  "LifecycleSplit.sharesMatch. Use the row's actual prior, before clamping."
  [saved {:keys [parent parts] :as proposal}]
  (and (seq parts)
       (every? unit-share? parts)
       (= (before proposal) (click/prior saved [:attempt-fill (row-id parent)]))))

(defn- open-draft? [saved id reserved draft]
  {:pre [(map? saved) (set? reserved) (map? draft)]}
  (and (not (reviewed-name? saved id (:name draft)))
       (shares-match? saved draft)
       (let [parts (:parts draft) i 0]
         ^{:decreases (-' (count parts) i)}
         (loop [i i]
           (cond
             (= i (count parts)) true
             (contains? reserved (:id (get parts i))) false
             :else (recur (inc' i)))))))

(defn- waiting-drafts [saved id reserved drafts result]
  {:pre [(map? saved) (set? reserved) (vector? result)]}
  (let [i 0]
    ^{:decreases (-' (count drafts) i)}
    (loop [i i waiting result]
      (if (= i (count drafts))
        waiting
        (let [draft (get drafts i)]
          (recur (inc' i) (if (open-draft? saved id reserved draft) (conj waiting draft) waiting)))))))

(defn pending
  "LifecycleSplit.pending. A draft whose names have since been used stays
   in the trail but no longer waits for review."
  [view saved id]
  {:pre [(map? view) (map? saved)]}
  (let [trail (:trail saved) reserved (set (used {:saved saved})) i 0]
    ^{:decreases (-' (count trail) i)}
    (loop [i i waiting []]
      (if (= i (count trail))
        waiting
        (let [entry (get trail i)]
          (recur (inc' i)
                 (if (and (= :proposals (get entry 0)) (= id (get entry 1))
                          (= (:text-hash view) (get entry 2)))
                   (waiting-drafts saved id reserved (get entry 3) waiting)
                   waiting)))))))

(defn ask-now? [view saved row]
  (let [id (row-id row)
        can (can-ask? view saved row)]
    (if (:refusal can)
      can
      (and can
           (empty? (pending view saved id))
           (not (click/closed? saved id (:text-hash view) :split))
           (not (click/needs-write? id (:text-hash view) (:trail saved)))))))

(defn- unreviewed-part? [part]
  (and (nil? (:vote part)) (nil? (:feasibility part))))

(defn unreviewed? [{:keys [review failures parts]}]
  (and (nil? review) (= "" failures)
       (every? unreviewed-part? parts)))

(defn- valid?
  "Valid excludes the assembly, vote and feasibility clauses of approved."
  [{:keys [error failed approval] :as checks}]
  (if (:refusal checks)
    checks
    (and (nil? error) (empty? (set/difference failed approval)))))

(defn draft-ok? [view saved row p]
  (and (proposal? p) (not= "" (:name p))
       (= (row-id row) (row-id (:parent p)))
       (unreviewed? p)
       (not (reviewed-name? saved (row-id row) (:name p)))
       (listed-split? view p)
       (valid? (eligibility {:saved saved} p))))

(defn draft-ids [drafts]
  (mapcat #(map :id (:parts %)) drafts))

(defn- draft-part-ids
  "The part ids of every draft, in order, as a vector (draft-ids, realised)."
  [drafts]
  (let [pending (seq drafts)]
    ^{:decreases (count pending)}
    (loop [pending pending ids []]
      (if (nil? pending)
        ids
        (recur (next pending) (into ids (mapv id-of (:parts (first pending)))))))))

(defn- name-of [p]
  (:name p))

(defn- valid-drafts? [view saved row drafts i]
  {:pre [(vector? drafts) (integer? i) (<= 0 i) (<= i (count drafts))]
   :decreases (-' (count drafts) i)}
  (if (= i (count drafts))
    true
    (let [valid (draft-ok? view saved row (get drafts i))]
      (cond
        (:refusal valid) valid
        valid (recur view saved row drafts (inc' i))
        :else false))))

(defn draft-batch? [view saved row drafts]
  {:pre [(map? view) (map? saved) (map? row)]}
  (let [now (ask-now? view saved row)]
    (if (:refusal now)
      now
      (and now (seq drafts)
           (unique? (mapv name-of drafts)) (unique? (draft-part-ids drafts))
           (valid-drafts? view saved row (vec drafts) 0)))))

(defn- clear-part-review [part]
  (assoc (assoc part :vote nil) :feasibility nil))

(defn draft
  "Proposal.draft. Clear just the fields the review may supply."
  [proposal]
  (let [cleared (assoc (assoc proposal :review nil) :failures "")]
    (assoc cleared :parts (mapv clear-part-review (get cleared :parts)))))

(defn- split-by-offers
  "One :split-by action per waiting draft, in order."
  [id drafts]
  {:pre [(vector? drafts)]}
  (let [i 0]
    ^{:decreases (-' (count drafts) i)}
    (loop [i i offers []]
      (if (= i (count drafts))
        offers
        (recur (inc' i) (conj offers [:split-by id (:name (get drafts i))]))))))

(defn split-offers [view saved row]
  (let [id (row-id row)
        now (ask-now? view saved row)
        can (when (and (not (:refusal now)) (not now)) (can-ask? view saved row))]
    (cond
      (:refusal now) now
      now [[:ask-split id]]
      (:refusal can) can
      can (split-by-offers id (pending view saved id))
      :else [])))

(defn- names-reason [saved proposal otherwise]
  (cond
    (over-limit? saved proposal (spare-names)) :too-many-names
    (not (inherited-names? saved proposal)) :used-name
    :else otherwise))

(defn- repeats-ancestor? [parts goals i]
  {:pre [(vector? parts) (integer? i) (<= 0 i) (<= i (count parts))]
   :decreases (-' (count parts) i)}
  (if (< i (count parts))
    (if (goal-seen? goals (:goal (nth parts i)) 0)
      true
      (recur parts goals (inc' i)))
    false))

(defn- batch-limits [saved drafts i excess? used? ancestor?]
  {:pre [(vector? drafts) (integer? i) (<= 0 i) (<= i (count drafts))]
   :decreases (-' (count drafts) i)}
  (if (< i (count drafts))
    (let [p (nth drafts i)
          goals (ancestral-goals {:saved saved} (row-id (:parent p)))]
      (recur saved drafts (inc' i)
             (or excess? (over-limit? saved p (spare-names)))
             (or used? (not (inherited-names? saved p)))
             (or ancestor? (repeats-ancestor? (vec (:parts p)) goals 0))))
    {:excess excess? :used used? :ancestor ancestor?}))

(defn- batch-reason [saved drafts]
  (let [limits (batch-limits saved drafts 0 false false false)]
    (cond
      (not (unique? (draft-part-ids drafts))) :shared-part-ids
      (:excess limits) :too-many-names
      (:used limits) :used-name
      :else :invalid-drafts)))

(defn- rejected-batch? [entry]
  (and (= :rejected (first entry)) (= :ask-split (get-in entry [1 0]))
       (= :proposals (get-in entry [3 0]))))

(defn limit-words
  "LifecycleSplit.limitWords. Recompute both limits from the save before
   the move. The recorded rejection reason alone cannot explain the draft."
  [saved entry]
  {:pre [(map? saved) (vector? entry)]}
  (let [drafts (cond
                 (rejected-batch? entry) (get-in entry [3 1])
                 (and (= :rejected (first entry)) (= :split-by (get-in entry [1 0]))
                      (= :review (get-in entry [3 0]))) [(get-in entry [3 1])]
                 :else [])
        limits (batch-limits saved drafts 0 false false false)
        words (if (:excess limits) [:too-many-names] [])]
    (if (:ancestor limits) (conj words :ancestor-goal) words)))

(defn- refused-draft-count [entry]
  (if (and (rejected-batch? entry) (= :too-many-names (get entry 2)))
    (count (get-in entry [3 1]))
    0))

(defn over-limit-count
  "LifecycleSplit.overLimitCount. Count all drafts in each over-limit
   batch once. Reviews do not add to the count."
  [saved]
  {:pre [(map? saved)]}
  (reduce +' 0 (mapv refused-draft-count (:trail saved))))

(defn ask-reply
  "LifecycleSplit.askReply. One entry for the whole batch."
  [view saved id drafts]
  {:pre [(map? view) (map? saved) (string? id) (vector? drafts)]}
  (let [row (click/find-row saved id)
        valid (and row (draft-batch? view saved row drafts))]
    (cond
      (:refusal valid) valid
      valid [:proposals id (:text-hash view) drafts]
      :else [:rejected [:ask-split id] (batch-reason saved drafts) [:proposals drafts]])))

(defn- rejected-review [saved id proposal-name proposal reason]
  {:pre [(map? saved)]}
  (assoc saved :trail (conj (:trail saved) [:rejected [:split-by id proposal-name] reason [:review proposal]])))

(defn- askable-parent? [view saved id i]
  {:pre [(integer? i) (<= 0 i) (<= i (count (get-in saved [:mission :rows])))]
   :decreases (-' (count (get-in saved [:mission :rows])) i)}
  (let [rows (vec (get-in saved [:mission :rows]))]
    (if (= i (count rows))
      false
      (let [row (get rows i)
            can (and (= id (row-id row)) (can-ask? view saved row))]
        (cond
          (:refusal can) can
          can true
          :else (recur view saved id (inc' i)))))))

(defn- named-drafts
  "LifecycleSplit.reviewReply. The waiting drafts with this name, in order."
  [proposal-name drafts]
  {:pre [(vector? drafts)]}
  (let [i 0]
    ^{:decreases (-' (count drafts) i)}
    (loop [i i waiting []]
      (if (= i (count drafts))
        waiting
        (let [d (get drafts i)]
          (recur (inc' i) (if (= proposal-name (:name d)) (conj waiting d) waiting)))))))

(defn- holds-draft?
  "LifecycleSplit.reviewReply. Some waiting draft equals this one."
  [waiting d]
  {:pre [(vector? waiting)]}
  (let [i 0]
    ^{:decreases (-' (count waiting) i)}
    (loop [i i]
      (cond
        (= i (count waiting)) false
        (= d (get waiting i)) true
        :else (recur (inc' i))))))

(defn review-reply
  "LifecycleSplit.reviewReply. Only a matching, listed draft reaches
   split. Its ledger entry survives even when the review is refused."
  [view saved id proposal-name proposal]
  (let [waiting (named-drafts proposal-name (pending view saved id))
        form (review-level-form proposal)
        malformed? (contains? #{:invalid-split-cost-level :mixed-split-cost-levels} form)
        can (and (not malformed?) (seq waiting) (askable-parent? view saved id 0))]
    (cond
      malformed? {:error form :saved saved}
      (:refusal can) can
      (not can) (rejected-review saved id proposal-name proposal :no-draft)
      (not (holds-draft? waiting (draft proposal)))
      (rejected-review saved id proposal-name proposal :wrong-draft)
      (not (listed-split? view proposal))
      (rejected-review saved id proposal-name proposal :outside-library)
      :else
      (let [ledger {:saved saved}
            split (split-row ledger proposal)
            result (:saved split)]
        (cond
          (:refusal split) split
          (:accepted (peek (:splits result))) result
          :else
          (let [checks (eligibility ledger proposal)]
            (if (:refusal checks)
              checks
              (rejected-review result id proposal-name proposal
                               (cond
                                 (not (valid? checks)) (names-reason saved proposal :invalid-split)
                                 (seq (:approval checks)) :split-review
                                 :else :no-rise)))))))))

(defn- unlevelled-review? [proposal]
  {:pre []}
  (and (map? proposal)
       (let [form (review-level-form proposal)]
         (or (nil? form) (= :unlevelled form)))))

(defn- unlevelled-split [entry]
  {:pre []}
  (if (unlevelled-review? (:proposal entry)) 1 0))

(defn- unlevelled-rejection [entry]
  {:pre []}
  ;; Later review refusals have a split ledger entry and are counted there.
  (if (and (= :rejected (first entry))
           (= :split-by (get-in entry [1 0]))
           (contains? #{:no-draft :wrong-draft :outside-library} (get entry 2))
           (= :review (get-in entry [3 0]))
           (unlevelled-review? (get-in entry [3 1])))
    1
    0))

(defn unlevelled-reviews
  "Count accepted and refused reviews saved without a job's level.
   Each ledger review is counted once, including ones also in the trail."
  [saved]
  {:pre [(map? saved)]}
  (+' (reduce +' 0 (mapv unlevelled-split (:splits saved)))
      (reduce +' 0 (mapv unlevelled-rejection (:trail saved)))))
