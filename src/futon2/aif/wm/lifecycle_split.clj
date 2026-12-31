(ns futon2.aif.wm.lifecycle-split
  "LifecycleSplit. A Ledger is {:saved SavedOn :splits [Entry ...]}.
   A Proposal holds :parent, :proposer, :assembly, :review and :parts.
   Each Part.vote is an optional TypingObservation. It names a judge
   and statement. The vote cannot prove the named judge actually judged
   it or saw the part's goal or the assembly text. Work keeps the parts,
   and restored reads one completed parent back without recursively
   restoring ancestors."
  (:require [clojure.set :as set]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-step :as step]))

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
   requires its absence."
  [{:keys [proposal verdict pattern evidence] :as vote}]
  (and (map? vote)
       (= #{:proposal :verdict :pattern :evidence} (set (keys vote)))
       (#{:adequate :inadequate} verdict)
       (or (nil? pattern)
           (and (vector? pattern) (= 2 (count pattern)) (every? string? pattern)))
       (click/verdict? [:fill proposal evidence])))

(defn- part? [{:keys [id statement resolver goal share] :as part}]
  (and (map? part) (= #{:id :statement :resolver :goal :share :vote} (set (keys part)))
       (string? id) (string? statement) (map? resolver) (resolver? resolver)
       (set? goal) (rational-value? share)
       (or (nil? (:vote part)) (vote? (:vote part)))))

(defn proposal?
  "LifecycleSplit.Proposal and Part. Check the carrier separately from Valid.
   A review has the same HoleObservation shape as a fill verdict."
  [{:keys [parent proposer assembly review parts] :as p}]
  (and (map? p) (= #{:parent :proposer :assembly :review :parts} (set (keys p)))
       (row? parent) (string? proposer) (string? assembly)
       (or (nil? review) (click/verdict? [:fill "" review]))
       (sequential? parts) (every? part? parts)))

(defn posterior
  "Part.posterior, using TypingVerdict.asObservationValue."
  [{:keys [share] :as part}]
  (case (get-in part [:vote :verdict])
    nil share
    :adequate (click/update share :passing-witness)
    :inadequate (click/update share :recorded-mismatch)))

(defn before "LifecycleSplit.before." [p]
  (reduce *' 1 (map :share (:parts p))))

(defn- posteriors [{:keys [review parts]}]
  (mapv (if review posterior :share) parts))

(defn after "LifecycleSplit.after. Without a review, votes have no effect." [p]
  (reduce *' 1 (posteriors p)))

(defn mentioned
  "LifecycleSplit.mentioned. Include both sides of a rejected click."
  [[kind entry verdict]]
  (case kind
    :typing [(get-in entry [:before :id]) (get-in entry [:after :id])
             (get-in entry [:observation :evidence :hole-id])]
    :fill [(:hole-id verdict)]
    :rejected (cond-> []
                (vector? entry) (conj (second entry))
                (vector? verdict) (conj (case (first verdict)
                                          :fill (get-in verdict [2 :hole-id])
                                          :typing (get-in verdict [1 :fit :row-id]))))))

(defn- row-id [r] (get-in r [:hole :id]))

(defn used
  "LifecycleSplit.used. Rejected proposals also reserve their identifiers."
  [{:keys [saved splits]}]
  (vec (concat (map row-id (get-in saved [:mission :rows]))
               (mapcat mentioned (:trail saved))
               (mapcat (fn [{:keys [proposal]}]
                         (cons (row-id (:parent proposal)) (map :id (:parts proposal))))
                       splits))))

(defn ancestor?
  "LifecycleSplit.ancestor. Positive-length reachability through accepted edges."
  [{:keys [splits]} from to]
  (let [edges (reduce (fn [m {:keys [accepted proposal]}]
                        (if accepted
                          (update m (row-id (:parent proposal)) into (map :id (:parts proposal)))
                          m))
                      {} splits)]
    (loop [pending (seq (edges from)) seen #{}]
      (if-let [id (first pending)]
        (cond
          (= id to) true
          (seen id) (recur (next pending) seen)
          :else (recur (concat (edges id) (next pending)) (conj seen id)))
        false))))

(defn- goal [saved id]
  (get-in saved [:mission :want-of id] #{}))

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

(defn- vote-failures
  "LifecycleSplit.voteOK and approved. A missing vote fails existence;
   an inadequate one fails approval even when its evidence agrees."
  [proposer {:keys [id statement vote]}]
  (if (nil? vote)
    #{:missing}
    (let [{:keys [proposal verdict pattern evidence]} vote]
      (cond-> #{}
        (not= :adequate verdict) (conj :verdict)
        (not= statement proposal) (conj :statement)
        (not= id (:hole-id evidence)) (conj :hole-id)
        (not= proposer (:author evidence)) (conj :author)
        (empty? (:judge evidence)) (conj :judge)
        (not (step/independent? evidence)) (conj :independent)
        (not= (:instrument step/provisional) (:instrument evidence)) (conj :instrument)
        (not= (:value evidence) (if (= :adequate verdict) :passing-witness :recorded-mismatch))
        (conj :value)
        (some? pattern) (conj :pattern)))))

(defn- approval-failures
  "LifecycleSplit.approved. JudgeIndependent covers the author and provenance."
  [{:keys [review proposer parent parts]}]
  (let [votes (into {} (keep-indexed (fn [i part]
                                        (let [failed (vote-failures proposer part)]
                                          (when (seq failed) [i {:id (:id part) :failed failed}])))
                                      parts))]
    {:votes votes
     :approval (cond-> #{}
                  (nil? review) (conj :review)
                  (and review (not= proposer (:author review))) (conj :author)
                  (and review (empty? (:judge review))) (conj :judge)
                  (and review (not (step/independent? review))) (conj :independent)
                  (and review (not= (row-id parent) (:hole-id review))) (conj :hole-id)
                  (and review (not= (:instrument step/provisional) (:instrument review))) (conj :instrument)
                  (and review (not= :passing-witness (:value review))) (conj :value)
                  (seq votes) (conj :votes))}))

(defn approved?
  "LifecycleSplit.approved on a well-formed proposal."
  [p]
  (empty? (:approval (approval-failures p))))

(defn- unique? [xs] (= (count xs) (count (set xs))))

(defn eligibility
  "LifecycleSplit.Valid and approved. :failed names the conditions, :parts
   and :votes map failing zero-based positions to their id and clauses. Strict growth
   is a separate requirement of accepts."
  [{:keys [saved splits] :as ledger} {:keys [parent proposer assembly parts] :as p}]
  (if-not (proposal? p)
    {:error :invalid-proposal}
    (let [rows (get-in saved [:mission :rows])
          id (row-id parent)
          reserved (set (used ledger))
          current (set (map #(goal saved (row-id %)) rows))
          ancestors (set (for [{:keys [original proposal]} splits
                               :let [old-id (row-id (:parent proposal))]
                               :when (ancestor? ledger old-id id)]
                           (goal original old-id)))
          operator? (= :operator (get-in parent [:hole :resolver :kind]))
          details (into {} (keep-indexed
                            (fn [i part]
                              (let [failed (part-failures reserved current ancestors operator? part)]
                                (when (seq failed) [i {:id (:id part) :failed failed}])))
                            parts))
          {:keys [approval votes]} (approval-failures p)
          failed (cond-> approval
                   (not (and (= :in-scope (:scope parent)) (some #{parent} rows))) (conj :available)
                   (not= :typed (get-in parent [:hole :typing :kind])) (conj :typed)
                   (not= (:belief parent) (before p)) (conj :prior)
                   (empty? assembly) (conj :assembly)
                   (empty? proposer) (conj :proposer)
                   (not (unique? (map row-id rows))) (conj :unique)
                   (< (count parts) 2) (conj :size)
                   (not (unique? (map :id parts))) (conj :ids)
                   (not (unique? (map :goal parts))) (conj :distinct)
                   (seq details) (conj :parts)
                   (not (set/subset? (goal saved id) (reduce set/union #{} (map :goal parts))))
                   (conj :covers))]
      {:failed failed :parts details :approval approval :votes votes})))

(defn accepts?
  "LifecycleSplit.accepts and rise. Equality at either endpoint is insufficient."
  [ledger p]
  (and (= #{} (:failed (eligibility ledger p))) (< (before p) (after p))))

(defn child
  "LifecycleSplit.child. The inherited place is the parent's own."
  [p {:keys [id resolver statement] :as part}]
  {:hole {:id id :place (get-in p [:parent :hole :place]) :resolver resolver
          :typing {:kind :typed :statement statement}}
   :scope :in-scope :needs [] :belief (posterior part)})

(defn- install
  "LifecycleSplit.install, install_unique, replace and goals. Keep the parent goal and every
   unrelated goal. The children occupy the parent's original position."
  [saved {:keys [parent parts] :as p}]
  (let [id (row-id parent)
        children (mapv #(child p %) parts)]
    (-> saved
        (update-in [:mission :rows]
                   #(into [] (mapcat (fn [row] (if (= id (row-id row)) children [row]))) %))
        (update-in [:mission :want-of] into (map (juxt :id :goal) parts)))))

(defn split
  "LifecycleSplit.split and rejected. A malformed Proposal leaves the ledger
   intact. Every well-formed proposal adds one Entry, even on refusal."
  [{:keys [saved] :as ledger} p]
  (if-not (proposal? p)
    (assoc ledger :error :invalid-proposal)
    (let [accepted (accepts? ledger p)
          entry {:original saved :proposal p :accepted accepted :posteriors (posteriors p)}]
      (-> ledger
          (assoc :saved (if accepted (install saved p) saved))
          (update :splits conj entry)))))

(defn belief
  "LifecycleSplit.belief. Use the click's fill prior, including its fallback."
  [saved p]
  (reduce *' 1 (map #(click/prior saved [:attempt-fill (:id %)]) (:parts p))))

(defn complete?
  "LifecycleSplit.complete. Every direct part must have an in-scope settled row."
  [saved p]
  (let [held (click/finish saved)
        settled (set (for [r (get-in saved [:mission :rows])
                           :when (and (= :in-scope (:scope r))
                                      (click/settled? saved r held))]
                       (row-id r)))]
    (every? #(contains? settled (:id %)) (:parts p))))

(defn parent-now
  "LifecycleSplit.parentNow and filled_iff."
  [saved {:keys [parent] :as p}]
  (if (complete? saved p)
    (cond-> (assoc parent :belief (belief saved p))
      (= :typed (get-in parent [:hole :typing :kind])) (assoc-in [:hole :typing :kind] :filled))
    parent))

(defn restored
  "LifecycleSplit.restored. Return a view with the completed parent first."
  [saved p]
  (if (complete? saved p)
    (let [ids (set (map :id (:parts p)))]
      (update-in saved [:mission :rows]
                 #(into [(parent-now saved p)] (remove (comp ids row-id)) %)))
    saved))

(defn work
  "LifecycleSplit.work, keepsRecord, work_step and work_list. Preserve the click's error or build
   error alongside the unchanged ledger if the click cannot run."
  [ledger verdict]
  (let [result (click/click (:saved ledger) verdict)]
    (if (:decision result)
      (assoc ledger :saved (:saved result))
      (merge ledger result))))

(defn check
  "Replay a split against the complete resulting ledger."
  [ledger proposal result]
  (and (proposal? proposal) (= (split ledger proposal) result)))
