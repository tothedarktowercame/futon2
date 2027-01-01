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
            [futon2.aif.wm.lifecycle-first-fit :as fit]))

(defn- rational-value? [x]
  (or (integer? x) (ratio? x)))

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
       (vector? span) (= 2 (count span)) (every? nat-int? span)))

(defn- row? [{:keys [hole scope needs belief] :as row}]
  (let [{:keys [id place resolver typing]} hole]
    (and (map? row) (= #{:hole :scope :needs :belief} (set (keys row)))
         (#{:in-scope :set-aside} scope)
         (or (nil? needs) (and (sequential? needs) (every? string? needs)))
         (or (nil? belief) (rational-value? belief))
         (map? hole) (= #{:id :place :resolver :typing} (set (keys hole)))
         (string? id) (place? place)
         (map? resolver) (resolver? resolver)
         (case (:kind typing)
           :untyped (= {:kind :untyped} typing)
           (:typed :filled) (and (map? typing) (= #{:kind :statement} (set (keys typing)))
                                 (string? (:statement typing)))
           false))))

(defn- vote?
  "Part.vote. Check the TypingObservation carrier, including the same
   HoleObservation as a fill. A pattern pair is well-formed but voteOK
   checks the expected pair for the assembly and nil for a part."
  [{:keys [proposal verdict pattern evidence] :as vote}]
  (and (map? vote)
       (= #{:proposal :verdict :pattern :evidence} (set (keys vote)))
       (#{:adequate :inadequate} verdict)
       (or (nil? pattern)
           (and (vector? pattern) (= 2 (count pattern)) (every? string? pattern)))
       (string? proposal) (click/observation? evidence)))

(defn- part? [{:keys [id statement resolver goal share needs] :as part}]
  (and (map? part)
       (= #{:id :statement :resolver :goal :share :vote :feasibility :built :needs} (set (keys part)))
       (vector? needs) (every? string? needs)
       (string? id) (string? statement) (map? resolver) (resolver? resolver)
       (set? goal) (rational-value? share)
       (or (nil? (:vote part)) (vote? (:vote part)))
       (or (nil? (:feasibility part)) (click/observation? (:feasibility part)))
       (let [built (:built part)]
         (or (nil? built)
             (and (vector? built) (= 2 (count built))
                  (string? (first built)) (click/observation? (second built)))))))

(defn- source? [source]
  (and (vector? source)
       (= (count source) (case (first source)
                           :mission 1
                           (:statement :words :reason) 2
                           :condition 3
                           nil))
       (every? #(and (integer? %) (not (neg? %))) (rest source))))

(defn proposal?
  "LifecycleSplit.Proposal and Part. Check the carrier separately from Valid.
   The assembly review has the vote shape. Feasibility uses the fill carrier."
  [{:keys [parent proposer assembly review parts text fit source name blueprints failures] :as p}]
  (and (map? p)
       (= #{:parent :proposer :assembly :review :parts :text :fit :source :name :blueprints :failures}
          (set (keys p)))
       (string? name) (vector? blueprints) (every? string? blueprints) (string? failures)
       (row? parent) (string? proposer) (string? assembly) (string? text)
       ;; Proposal.fit is a FittedPattern × Verdict, independent of VerdictOn.fit.
       (or (nil? fit) (and (vector? fit) (= 2 (count fit))
                           (click/fitted? (first fit))
                           (#{:fits :does-not :could-not-say} (second fit))))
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
  (if (zero? n) 1 (- 1 (/ (*' i (- 1 b)) n))))

(defn ratios
  "LifecycleSplit.ratios. Divide each cut by its predecessor, in order."
  [b n k]
  (mapv (fn [i]
          (let [previous (cut b n i)]
            (if (zero? previous) 0 (/ (cut b n (inc i)) previous))))
        (range k)))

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
      (loop [lo 1N hi (.shiftLeft java.math.BigInteger/ONE (int (quot (+ bits n -1) n)))]
        (when (<= lo hi)
          (let [mid (quot (+ lo hi) 2)
                power (.pow (biginteger mid) (int n))]
            (cond
              (= power x) mid
              (< power x) (recur (inc mid) hi)
              :else (recur lo (dec mid)))))))))

(defn shares
  "LifecycleSplit.shares, shares_equal, shares_product and shares_inside.
   A reduced fraction has a rational root exactly when both integers do."
  [b n]
  {:pre [(rational-value? b) (integer? n) (not (neg? n))]}
  (cond
    (zero? n) []
    (neg? b) (into [b] (repeat (dec n) 1))
    :else
    (let [num (if (ratio? b) (numerator b) b)
          den (if (ratio? b) (denominator b) 1)]
      (if-let [root (when-let [a (exact-root num n)]
                        (when-let [d (exact-root den n)] (/ a d)))]
        (vec (repeat n root))
        (ratios b n n)))))

(defn before "LifecycleSplit.before." [p]
  (reduce *' 1 (map :share (:parts p))))

(defn- posteriors [{:keys [review parts]}]
  (mapv (if review posterior :share) parts))

(defn after "LifecycleSplit.after. Without a review, use the original shares." [p]
  (reduce *' 1 (posteriors p)))

(defn mentioned
  "LifecycleSplit.mentioned. Reserve the attempted, cited and assumed ids."
  [[kind entry detail answer _posterior assumptions]]
  (case kind
    :typing [(get-in entry [:before :id]) (get-in entry [:after :id])
             (get-in entry [:observation :evidence :hole-id])]
    :fill (into [(:hole-id detail)] assumptions)
    :not-done (into [(:row entry)] (:assumptions entry))
    (:returned :conditions :operator-answer) []
    :proposals [entry]
    (:none-fits :written :fitted :no-answer) [(:row entry)]
    :rejected
    (let [action (when (vector? entry) [(second entry)])
          [tag data observation assumed] (when (vector? answer) answer)]
      (into (vec action)
            (case tag
              (:typing :unjudged :fit) [(:row data)]
              :batch (mapv (comp :row first) data)
              :fill (into [(:hole-id observation)] assumed)
              :not-done (into [(:row data)] (:assumptions data))
              :supply (mapv :row data)
              [])))))

(defn- row-id [r] (get-in r [:hole :id]))

(defn used
  "LifecycleSplit.used. Only entries in :splits reserve the part ids,
   including those of a refused split. A draft mentions just its row."
  [{:keys [saved]}]
  (vec (concat (map row-id (get-in saved [:mission :rows]))
               (mapcat mentioned (:trail saved))
               (mapcat (fn [{:keys [proposal]}]
                         (cons (row-id (:parent proposal)) (map :id (:parts proposal))))
                       (:splits saved)))))

(defn ancestor?
  "LifecycleSplit.ancestor. Positive-length reachability through accepted edges."
  [{:keys [saved]} from to]
  (let [edges (reduce (fn [m {:keys [accepted proposal]}]
                        (if accepted
                          (update m (row-id (:parent proposal)) into (map :id (:parts proposal)))
                          m))
                      {} (:splits saved))]
    (loop [pending (seq (edges from)) seen #{}]
      (if-let [id (first pending)]
        (cond
          (= id to) true
          (seen id) (recur (next pending) seen)
          :else (recur (concat (edges id) (next pending)) (conj seen id)))
        false))))

(defn- goal [saved id]
  (get-in saved [:mission :want-of id] #{}))

(defn parent-statement
  "LifecycleSplit.parentStatement. Only the leading list can supply the
   initial row's statement, on the reading that row still carries."
  [saved row]
  (let [[tag judged] (first (:trail saved))]
    (when (and (= :conditions tag) (= "initial" (row-id row))
               (= (:text-hash judged) (get-in row [:hole :place :reading :content-sha256])))
      judged)))

(defn parent-quote
  "LifecycleSplit.parentQuote. Match a place among all the quotations."
  [saved row place]
  (first (filter #(= place (:place %)) (:conditions (parent-statement saved row)))))

(defn from-list
  "LifecycleSplit.fromList. Keep every quotation in order, including ticks.
   The parent's belief is the row's own fill prior."
  [row judged]
  (let [words (str/join "\n" (map :words (:conditions judged)))]
    (-> row
        (assoc-in [:hole :typing] {:kind :typed :statement words})
        (assoc :belief (or (:belief row) (:adequacy step/provisional))))))

(defn- current-list [saved row hash]
  (when-let [judged (parent-statement saved row)]
    (when (and (nil? (click/list-issue judged hash))
               (= (click/goals judged) (goal saved (row-id row))))
      judged)))

(defn parent-on?
  "LifecycleSplit.parentOn. A list can type an untyped row under the
   parent's original reading of the same bytes. Keep the row's span."
  [saved row parent]
  {:pre [(map? saved) (map? row) (map? parent)]}
  (or (= row parent)
      (and (= :untyped (get-in row [:hole :typing :kind]))
           (let [hash (get-in row [:hole :place :reading :content-sha256])
                 old (get-in parent [:hole :place :reading])]
             (and (= hash (:content-sha256 old))
                  (let [judged (current-list saved row hash)]
                    (and (some? judged)
                         (= parent (from-list (assoc-in row [:hole :place :reading] old)
                                              judged)))))))))

(defn names-present?
  "LifecycleSplit.namesPresent. Check all needs before rerouting, including
   those of set-aside rows."
  [saved]
  (let [rows (get-in saved [:mission :rows])
        ids (set (map row-id rows))]
    (every? ids (mapcat :needs rows))))

(defn listed-ask?
  "LifecycleClick.listedAsk. A narrow refusal needs a workable row and
   a current judged list."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row)]}
  (and (click/may-split? view saved row)
       (step/can-work? (get-in saved [:mission :rows]) row)
       (some? (current-list saved row (:text-hash view)))))

(defn can-ask?
  "LifecycleClick.canAsk. A worker's report needs no judged list."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row)]}
  (or (listed-ask? view saved row)
      (click/worker-ready? view saved row)))

(defn- part-failures
  "Valid.parts. Compare whole goals, including those of set-aside rows."
  [reserved current ancestors operator? {:keys [id statement share goal resolver]}]
  (cond-> #{}
    (empty? id) (conj :id)
    (contains? reserved id) (conj :used)
    (empty? statement) (conj :statement)
    (neg? share) (conj :lower-bound)
    (> share 1) (conj :upper-bound)
    (empty? goal) (conj :goal)
    (and operator? (not= :operator (:kind resolver))) (conj :resolver)
    (contains? current goal) (conj :current-goal)
    (contains? ancestors goal) (conj :ancestor-goal)))

(defn- observed-by
  "LifecycleSplit.observedBy. Check identity, independence and instrument."
  [proposer id observation]
  (cond-> #{}
    (not= id (:hole-id observation)) (conj :hole-id)
    (not= proposer (:author observation)) (conj :author)
    (empty? (:judge observation)) (conj :judge)
    (not (step/independent? observation)) (conj :independent)
    (not= (:instrument step/provisional) (:instrument observation)) (conj :instrument)))

(defn- vote-failures
  "LifecycleSplit.voteOK and approved, for both assembly and part text."
  [proposer id text expected-pattern {:keys [proposal verdict pattern evidence] :as vote}]
  (if (nil? vote)
    #{:missing}
    (cond-> (observed-by proposer id evidence)
      (not= :adequate verdict) (conj :verdict)
      (not= text proposal) (conj :statement)
      (not= (:value evidence) (if (= :adequate verdict) :passing-witness :recorded-mismatch))
      (conj :value)
      (not= expected-pattern pattern) (conj :pattern))))

(defn- feasibility-failures
  "LifecycleSplit.approved. Match the part vote's judge and revision.
   A mismatch refuses the split independently of the product."
  [proposer {:keys [id vote feasibility]}]
  (if (nil? feasibility)
    #{:missing}
    (let [evidence (:evidence vote)]
      (cond-> (observed-by proposer id feasibility)
        (not= :passing-witness (:value feasibility)) (conj :value)
        (and vote (not= (:judge evidence) (:judge feasibility))) (conj :same-judge)
        (and vote (not= (:artifact-revision evidence) (:artifact-revision feasibility)))
        (conj :same-revision)))))

(defn- failures-by-part [parts failures]
  (into {} (keep-indexed (fn [i part]
                           (let [failed (failures part)]
                             (when (seq failed) [i {:id (:id part) :failed failed}])))
                         parts)))

(defn- approval-failures
  "LifecycleSplit.approved. Keep assembly, vote and feasibility failures separate."
  [{:keys [review proposer parent assembly parts fit]}]
  (let [review-errors (vote-failures proposer (row-id parent) assembly (:pattern (first fit)) review)
        votes (failures-by-part parts #(vote-failures proposer (:id %) (:statement %) nil (:vote %)))
        feasibility (failures-by-part parts #(feasibility-failures proposer %))]
    {:review review-errors :votes votes :feasibility feasibility
     :approval (cond-> #{}
                 (seq review-errors) (conj :review)
                 (seq votes) (conj :votes)
                 (seq feasibility) (conj :feasibility))}))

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
  [saved parent text [kind i j :as source]]
  (when (source? source)
    (let [id (row-id parent)
          hash (get-in parent [:hole :place :reading :content-sha256])
          [tag data omitted _said found covered words] (when i (at-index (:trail saved) i))]
      (case kind
        :mission text
        (:statement :words)
        (when (and (= :typing tag)
                   (= id (get-in data [:before :id]))
                   (= hash (get-in data [:observation :evidence :artifact-revision]))
                   (click/leaves-out? data (set/union omitted found) covered))
          (if (= :words kind) words (get-in data [:observation :proposal])))
        :condition (when (zero? i)
                     (:words (at-index (:conditions (parent-statement saved parent)) j)))
        :reason (case tag
                  :fill (when (and (= id (:hole-id omitted))
                                   (= {:kind :typed :statement data} (get-in parent [:hole :typing]))
                                   (= :recorded-mismatch (:value omitted))
                                   (= hash (:text-hash words))
                                   (= :statement (get-in words [:review :diagnosis :fault])))
                          (get-in words [:review :diagnosis :words]))
                  :not-done (when (and (= id (:row data))
                                       (seq (:text-hash data)) (= hash (:text-hash data)))
                              (:reason data))
                  nil)))))

(defn- fitted-failures
  "LifecycleSplit.Fitted, splitFit and citedAt. Check the common conditions
   even with no citations, then each span on the bytes of its own source."
  [saved {:keys [parent text proposer parts fit source]}]
  (if-not fit
    {:fitted #{:missing} :citations {}}
    (let [[pattern verdict] fit
          mission (:mission saved)
          held (fit/facts mission)
          then (get-in pattern [:square :then])
          wanted (goal saved (row-id parent))
          covered (reduce set/union #{} (map :goal parts))
          check (fn [content cite]
                  (fit/cited-conditions mission held content parent
                                        (assoc pattern :verdict verdict :cite cite)))
          citations (into {}
                          (keep (fn [[fact span]]
                                  (let [content (source-text saved parent text (get source fact))]
                                    (cond
                                      (nil? content) [fact #{:source}]
                                      (contains? (check content {fact span}) :citation) [fact #{:citation}]))))
                          (:cite pattern))
          common (check text {})]
      {:citations citations
       :fitted (cond-> (reduce set/union common (vals citations))
                 (click/written-by? saved (second (:pattern pattern)) (:judge pattern)) (conj :writer-judged)
                 (not= proposer (:fitter pattern)) (conj :proposer)
                 (not (set/subset? then covered)) (conj :then-covered)
                 (not (set/subset? (set/difference wanted held) then)) (conj :outstanding-covered))})))

(defn- built-failures
  "LifecycleSplit.BuiltOK. The builder need not be the proposer."
  [{:keys [id statement resolver built feasibility]}]
  (let [[q observation] built]
    (cond-> #{}
      (and built (= :operator (:kind resolver))) (conj :resolver)
      (and built (not= q statement)) (conj :statement)
      (and built (not= id (:hole-id observation))) (conj :hole-id)
      (and built (not (step/independent? observation))) (conj :independent)
      (and built (not= (:instrument step/provisional) (:instrument observation))) (conj :instrument)
      (and built (not= :passing-witness (:value observation))) (conj :value)
      (and built feasibility (= (:artifact-revision feasibility) (:artifact-revision observation)))
      (conj :different-revision))))

(defn- earlier?
  "LifecycleSplit.Valid.earlier. Compare first positions in this proposal."
  [parts]
  (let [ids (mapv :id parts)]
    (every? (fn [{:keys [id needs]}]
              (let [position (.indexOf ids id)]
                (every? #(< -1 (.indexOf ids %) position) needs)))
            parts)))

(defn eligibility
  "LifecycleSplit.Valid, allocation and approved. Part, vote and feasibility
   errors name the zero-based position, id and clauses. The assembly review
   has its own clauses. Strict growth is a separate requirement of accepts."
  [{:keys [saved] :as ledger} {:keys [parent proposer assembly parts] :as p}]
  (if-let [error (or (click/writing-error saved) (when-not (proposal? p) :invalid-proposal))]
    {:error error}
    (let [rows (get-in saved [:mission :rows])
          id (row-id parent)
          reserved (set (used ledger))
          current (set (map #(goal saved (row-id %)) rows))
          ancestors (set (for [{:keys [original proposal]} (:splits saved)
                               :let [old-id (row-id (:parent proposal))]
                               :when (ancestor? ledger old-id id)]
                           (goal original old-id)))
          operator? (= :operator (get-in parent [:hole :resolver :kind]))
          details (failures-by-part parts #(part-failures reserved current ancestors operator? %))
          {:keys [fitted citations]} (fitted-failures saved p)
          built (failures-by-part parts built-failures)
          checks (approval-failures p)
          approval (:approval checks)
          failed (cond-> approval
                   (not (some #(and (= :in-scope (:scope %)) (parent-on? saved % parent)) rows))
                   (conj :available)
                   (not (names-present? saved)) (conj :names-present)
                   (not= :typed (get-in parent [:hole :typing :kind])) (conj :typed)
                   (not= (:belief parent) (before p)) (conj :prior)
                   (not= (mapv :share parts) (shares (before p) (count parts))) (conj :allocation)
                   (empty? assembly) (conj :assembly)
                   (empty? proposer) (conj :proposer)
                   (not (unique? (map row-id rows))) (conj :unique)
                   (< (count parts) 2) (conj :size)
                   (not (unique? (map :id parts))) (conj :ids)
                   (some #{id} (:needs parent)) (conj :parent-not-self)
                   (not (earlier? parts)) (conj :earlier)
                   (not (unique? (map :goal parts))) (conj :distinct)
                   (seq details) (conj :parts)
                   (seq fitted) (conj :fitted)
                   (seq built) (conj :built)
                   (not (set/subset? (goal saved id) (reduce set/union #{} (map :goal parts))))
                   (conj :covers))]
      (assoc checks :failed failed :parts details :fitted fitted :citations citations :built built))))

(defn accepts?
  "LifecycleSplit.accepts and rise. Equality at either endpoint is insufficient."
  [ledger p]
  (and (= #{} (:failed (eligibility ledger p))) (< (before p) (after p))))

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
  "LifecycleSplit.route and routed. Expand every occurrence of the parent
   in an outside row's needs, keeping order, repetitions and absent lines."
  [{:keys [parent parts]} row]
  (if (nil? (:needs row))
    row
    (let [id (row-id parent)
          ids (mapv :id parts)]
      (update row :needs #(into [] (mapcat (fn [need] (if (= id need) ids [need]))) %)))))

(defn- install
  "LifecycleSplit.install, install_unique, replace and goals. Keep the parent goal and every
   unrelated goal. The children occupy the parent's original position."
  [saved {:keys [parent parts] :as p}]
  (let [id (row-id parent)
        children (mapv #(child p %) parts)]
    (-> saved
        (update-in [:mission :rows]
                   #(into [] (mapcat (fn [row] (if (= id (row-id row)) children [(route p row)]))) %))
        (update-in [:mission :want-of] into (map (juxt :id :goal) parts)))))

(defn split
  "LifecycleSplit.split and rejected. A malformed Proposal leaves the ledger
   intact. Every well-formed proposal adds one Entry, even on refusal.
   On acceptance restore completed parents newest first, including this split."
  [{:keys [saved] :as ledger} p]
  (if-let [error (or (click/writing-error saved) (when-not (proposal? p) :invalid-proposal))]
    (assoc ledger :error error)
    (let [accepted (accepts? ledger p)
          entry {:original saved :proposal p :accepted accepted :posteriors (posteriors p)}
          recorded (update (if accepted (install saved p) saved) :splits (fnil conj []) entry)]
      {:saved (if accepted (click/restore-completed recorded) recorded)})))

(defn roll
  "LifecycleNestedSplit.roll, read_filled_iff and product. Rejected entries
   leave the view alone. For an open split, keep the parts beneath the
   parent and show their current product on its row. A parent already
   present is left alone."
  [{:keys [accepted proposal]} saved]
  (cond
    (or (not accepted) (not (click/absent? saved proposal))) saved
    (click/complete? saved proposal) (click/restored saved proposal)
    :else (let [parent (assoc (:parent proposal) :belief (click/belief saved proposal))]
            (update-in saved [:mission :rows] #(into [parent] %)))))

(defn read-all
  "LifecycleNestedSplit.readAll and nestedProduct. Read the latest split
   first so each earlier parent sees its parts' current beliefs. This is
   a view only. Work and the click use the ledger's saved rows alone."
  [{:keys [saved]}]
  (reduce (fn [view entry] (roll entry view)) saved (reverse (:splits saved))))

(defn at-entry
  "LifecycleNestedSplit.atEntry. The view immediately before rolling
   entry n, with only the strictly later entries read back."
  [{:keys [saved]} n]
  (reduce (fn [view entry] (roll entry view)) saved (reverse (drop (inc n) (:splits saved)))))

(defn work
  "LifecycleSplit.work, keepsRecord, work_step and work_list. Preserve the click's error or build
   error alongside the unchanged ledger if the click cannot run."
  [view ledger verdict]
  (let [result (click/click view (:saved ledger) verdict)]
    (if (:decision result)
      (assoc ledger :saved (:saved result))
      (merge ledger result))))

(defn check
  "Replay a split against the complete resulting ledger."
  [ledger proposal result]
  (and (proposal? proposal) (= (split ledger proposal) result)))


(defn listed-split? [view {:keys [parent text fit]}]
  (and (= text (:text view)) (some? fit)
       (click/listed-pattern? view (row-id parent) (first fit))
       (not (click/listed-writer? view (second (:pattern (first fit))) (:judge (first fit))))))

(defn reviewed-name?
  "LifecycleSplit.reviewedName. An unjudged rejection of a review
   closes that row and name too. A missing reply does not."
  [saved id name]
  (or (some (fn [{:keys [proposal]}]
              (and (= id (row-id (:parent proposal))) (= name (:name proposal))))
            (:splits saved))
      (some (fn [[tag action _reason answer]]
              (and (= :rejected tag) (= [:split-by id name] action)
                   (vector? answer) (= :review (first answer))))
            (:trail saved))))

(defn shares-match?
  "LifecycleSplit.sharesMatch. Use the row's actual prior, before clamping."
  [saved {:keys [parent parts] :as proposal}]
  (and (seq parts)
       (every? #(<= 0 (:share %) 1) parts)
       (= (before proposal) (click/prior saved [:attempt-fill (row-id parent)]))))

(defn pending
  "LifecycleSplit.pending. Keep the trail order. A stale allocation
   remains in the trail and can wait again if the prior returns."
  [view saved id]
  (into []
        (for [[tag row pin drafts] (:trail saved)
              :when (and (= :proposals tag) (= id row) (= (:text-hash view) pin))
              draft drafts
              :when (and (not (reviewed-name? saved id (:name draft)))
                         (shares-match? saved draft))]
          draft)))

(defn ask-now? [view saved row]
  (let [id (row-id row)]
    (and (can-ask? view saved row)
         (empty? (pending view saved id))
         (not (click/closed? saved id (:text-hash view) :split))
         (not (click/needs-write? id (:text-hash view) (:trail saved))))))

(defn unreviewed? [{:keys [review failures parts]}]
  (and (nil? review) (= "" failures)
       (every? #(and (nil? (:vote %)) (nil? (:feasibility %))) parts)))

(defn- valid?
  "Valid excludes the assembly, vote and feasibility clauses of approved."
  [{:keys [error failed approval]}]
  (and (nil? error) (empty? (set/difference failed approval))))

(defn draft-ok? [view saved row p]
  (and (proposal? p) (not= "" (:name p))
       (= (row-id row) (row-id (:parent p)))
       (unreviewed? p)
       (not (reviewed-name? saved (row-id row) (:name p)))
       (listed-split? view p)
       (valid? (eligibility {:saved saved} p))))

(defn draft-ids [drafts]
  (mapcat #(map :id (:parts %)) drafts))

(defn draft-batch? [view saved row drafts]
  (and (ask-now? view saved row) (seq drafts)
       (unique? (map :name drafts)) (unique? (draft-ids drafts))
       (every? #(draft-ok? view saved row %) drafts)))

(defn draft
  "Proposal.draft. Clear just the fields the review may supply."
  [proposal]
  (-> proposal
      (assoc :review nil :failures "")
      (update :parts #(mapv (fn [part] (assoc part :vote nil :feasibility nil)) %))))

(defn split-offers [view saved row]
  (let [id (row-id row)]
    (cond
      (ask-now? view saved row) [[:ask-split id]]
      (can-ask? view saved row) (mapv #(vector :split-by id (:name %)) (pending view saved id))
      :else [])))

(defn ask-reply
  "LifecycleSplit.askReply. One entry for the whole batch."
  [view saved id drafts]
  (if (some #(and (= id (row-id %)) (draft-batch? view saved % drafts))
            (get-in saved [:mission :rows]))
    [:proposals id (:text-hash view) drafts]
    [:rejected [:ask-split id] (if (unique? (draft-ids drafts)) :invalid-drafts :shared-part-ids)
     [:proposals drafts]]))

(defn review-reply
  "LifecycleSplit.reviewReply. Only a matching, listed draft reaches
   split. Its ledger entry survives even when the review is refused."
  [view saved id name proposal]
  (let [waiting (filter #(= name (:name %)) (pending view saved id))
        refuse (fn [state reason]
                 (update state :trail conj [:rejected [:split-by id name] reason [:review proposal]]))]
    (cond
      (or (empty? waiting)
          (not-any? #(and (= id (row-id %)) (can-ask? view saved %))
                    (get-in saved [:mission :rows])))
      (refuse saved :no-draft)

      (not (some #{(draft proposal)} waiting)) (refuse saved :wrong-draft)
      (not (listed-split? view proposal)) (refuse saved :outside-library)
      :else
      (let [ledger {:saved saved}
            result (:saved (split ledger proposal))]
        (if (:accepted (peek (:splits result)))
          result
          (let [checks (eligibility ledger proposal)]
            (refuse result (cond
                             (not (valid? checks)) :invalid-split
                             (seq (:approval checks)) :split-review
                             :else :no-rise))))))))
