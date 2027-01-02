(ns futon2.aif.wm.mission-menu
  "Layer 1 through SelectionBoundedChoice.Bounded.run's budget check.
   A publication has :candidates and ordered [id pin] pairs in :sources.
   A row flattens MissionRow into Row. :link is the optional single benefit,
   :kind is :none, [:single b] or [:set bs], and :facts is either nil or
   [status unblocks cone]. :extra holds the four SelectionFacts flags in order.
   The caller supplies stated, a predicate of already available benefits."
  (:require [clojure.set :as set]))

(defn check
  "SelectionMissionField.check on sorted publication and row IDs."
  [published given]
  (let [p (frequencies published)
        g (frequencies given)]
    (or (some #(when (or (> (p % 0) 1) (> (g % 0) 1)) [:duplicate %])
              (concat published given))
        (some #(when-not (contains? g %) [:missing %]) published)
        (some #(when-not (contains? p %) [:unexpected %]) given))))

(defn- lexicographic [a b]
  (loop [xs (seq a) ys (seq b)]
    (cond
      (empty? xs) (if (empty? ys) 0 -1)
      (empty? ys) 1
      (= (first xs) (first ys)) (recur (next xs) (next ys))
      :else (compare (first xs) (first ys)))))

(defn- id-key [^String id]
  (.toArray (.codePoints id)))

(defn sort-ids
  "SelectionMissionField.ids in Lean String order."
  [ids]
  (sort-by id-key lexicographic ids))

(defn sorted
  "SelectionMissionField.sorted. Lean String order follows Unicode code points."
  [rows]
  (sort-by (comp id-key :id) lexicographic rows))

(defn held?
  "SelectionBenefitUnrealised.held and SelectionMissionNeeds.Available."
  [stated rows benefit]
  (or (stated benefit)
      (boolean (some #(and (:delivered %) (some? (:link %)) (= benefit (:link %))) rows))))

(defn field-reason
  "SelectionMissionField.reason, including the first unavailable need."
  [stated rows row]
  (cond
    (nil? (:pin row)) :unpinned
    (:delivered row) :delivered
    (not (:in-scope row)) :out-of-scope
    :else (or (some #(when-not (held? stated rows %) [:waiting %]) (:needs row))
              :candidate)))

(defn dispose-field
  "SelectionMissionField.dispose. Return the sorted ledger or a named refusal."
  [{:keys [candidates sources]} rows stated]
  (let [ordered (sorted rows)
        published (sort-ids candidates)
        refusal (check published (mapv :id ordered))]
    (if refusal
      {:refusal refusal}
      (let [pins (into {} (reverse sources))]
        (if-let [bad (first (remove #(= (:pin %) (pins (:id %))) ordered))]
          {:refusal [:pin (:id bad)]}
          {:ledger (mapv (fn [row] [row (field-reason stated ordered row)]) ordered)})))))

(defn- candidate-or-waiting? [status]
  (or (= :candidate status) (and (vector? status) (= :waiting (first status)))))

(defn benefit-names
  "SelectionBenefitUnrealised.names."
  [kind]
  (if (= :none kind)
    []
    (let [[form value] kind]
      (case form
        :single [value]
        :set value))))

(defn unrealised-members
  "SelectionBenefitUnrealised.unrealisedMembers and remaining_iff. Only
   the register removes names. Delivered links can still release needs."
  [stated _rows kind]
  (filterv #(not (stated %)) (benefit-names kind)))

(defn- entry-on
  "SelectionBenefitRequired.revise and SelectionBenefitUnrealised.entry.
   WholeClickUnnamed.entry keeps the field disposition of an unnamed row."
  [mission-list stated pair]
  (let [row (get pair 0)
        status (get pair 1)
        kind (:kind row)
        remaining (unrealised-members stated nil kind)]
    {:row row
     :status (cond
               (not (candidate-or-waiting? status)) status
               (= :none kind) (if (= :ordinary mission-list) :no-benefit-stated status)
               (empty? remaining) [:benefit-realised (benefit-names kind)]
               :else status)
     :remaining remaining}))

(defn entry
  "SelectionBenefitUnrealised.entry for the ordinary account."
  [stated _rows pair]
  {:pre [(vector? pair)]}
  (entry-on :ordinary stated pair))

(defn dispose
  "SelectionBenefitUnrealised.dispose or WholeClickUnnamed.dispose.
   Keep one entry for every published ID in either account."
  ([publication rows stated]
   {:pre [(or (nil? publication) (map? publication))]}
   (dispose publication rows stated :ordinary))
  ([publication rows stated mission-list]
   {:pre [(or (nil? publication) (map? publication)) (contains? #{:ordinary :wide} mission-list)]}
   (let [{:keys [ledger] :as result} (dispose-field publication rows stated)]
     (if ledger
       {:account (mapv (fn [pair] (entry-on mission-list stated pair)) ledger)}
       result))))

(defn tag
  "SelectionBenefitUnrealised.tag. Slot five counts unnamed rows excluded from ordinary choice."
  [status]
  (case (if (vector? status) (first status) status)
    :candidate 0
    :delivered 1
    :out-of-scope 2
    :unpinned 3
    :waiting 4
    :no-benefit-stated 5
    :benefit-realised 6
    nil))

(defn counts
  "The seven summands of SelectionBenefitUnrealised.tally in tag order."
  [account]
  (let [totals (frequencies (map #(tag (:status %)) account))]
    (mapv #(totals % 0) (range 7))))

(defn tally
  "SelectionBenefitUnrealised.tally."
  [account]
  (reduce + 0 (counts account)))

(defn- intake-entry? [entry]
  {:pre [(map? entry)]}
  (let [slot (tag (get entry :status))]
    (and (some? slot) (< slot 5))))

(defn- intake-pair [entry]
  {:pre [(map? entry)]}
  [(get entry :row) (get entry :status)])

(defn intake
  "SelectionBenefitUnrealised.intake. Keep all five original dispositions."
  [account]
  {:pre [(every? map? account)]}
  (mapv intake-pair (filterv intake-entry? account)))

(defn candidates
  "SelectionMissionField.candidates."
  [ledger]
  (vec (for [[row status] ledger :when (= :candidate status)] row)))

(defn target
  "SelectionMissionField.target."
  [index]
  {:pre []}
  (inc' index))

(defn field
  "SelectionMissionField.field."
  [ledger]
  (mapv (fn [i row] {:target (target i) :reach (:reach row)})
        (range) (candidates ledger)))

(defn at-target
  "SelectionMissionField.atTarget. Target zero is outside this numbered field."
  [ledger t]
  {:pre []}
  (get (candidates ledger) (dec' t)))

(defn facts
  "SelectionMissionField.facts. Missing Giraffe facts retain the extra flags."
  [ledger t]
  (let [row (at-target ledger t)
        [placed need later non] (:extra row [false false false false])]
    {:giraffe (or (:facts row) [:undetermined 0 0])
     :placed-work placed :unmet-need need :named-later-item later :non-work-placement non}))

(defn kind
  "SelectionMissionField.kind."
  [ledger t]
  (:kind (at-target ledger t) :none))

(defn link
  "SelectionMissionField.link."
  [ledger t]
  (let [k (kind ledger t)]
    (when (vector? k)
      (let [[form b] k]
        (when (= form :single) b)))))

(defn rank
  "SelectionMissionField.rank."
  [ledger t]
  (:rank (at-target ledger t)))

(defn- row-rank [entry]
  (get (first entry) :rank))

(defn last-rank
  "SelectionMissionField.lastRank, over the whole intake ledger."
  [ledger]
  (inc' (reduce max 0 (keep row-rank ledger))))

(defn rank-key
  "SelectionMissionField.rankKey."
  [ledger t]
  (or (rank ledger t) (last-rank ledger)))

(def interpret
  "SelectionGOverCascades.interpret. Each mkPattern has theta = 1."
  {:only-what-can-start-now
   {:consumes #{:ready} :forbids #{:unmet-need} :produces #{:can-begin} :theta 1}
   :prepare-the-ground
   {:consumes #{:cone :named-later-item} :forbids #{} :produces #{:later-item-reshaped} :theta 1}
   :what-others-wait-on-first
   {:consumes #{:ready :unblocks} :forbids #{} :produces #{:ready-count-rises} :theta 1}
   :find-out-before-building
   {:consumes #{:undetermined} :forbids #{} :produces #{:design-decided} :theta 1}
   :serves-a-way
   {:consumes #{:ready :placed-work} :forbids #{:non-work-placement} :produces #{:reason-names-way} :theta 1}})

(defn initial-tokens
  "SelectionGOverCascades.initialTokens."
  [{:keys [giraffe placed-work unmet-need named-later-item non-work-placement]}]
  (let [[status unblocks cone] giraffe]
    (cond-> #{}
      (= status :ready) (conj :ready)
      (= status :undetermined) (conj :undetermined)
      (pos? unblocks) (conj :unblocks)
      (pos? cone) (conj :cone)
      placed-work (conj :placed-work)
      unmet-need (conj :unmet-need)
      named-later-item (conj :named-later-item)
      non-work-placement (conj :non-work-placement))))

(defn guard?
  "CascadeTransition.guard."
  [{:keys [consumes forbids produces]} tokens]
  (and (set/subset? consumes tokens)
       (empty? (set/intersection forbids tokens))
       (not (set/subset? produces tokens))))

(defn support
  "SelectionFieldReading.support. facts-at maps a target to SelectionFacts."
  [facts-at field pattern]
  (count (filter #(guard? (interpret pattern) (initial-tokens (facts-at (:target %))))
                 field)))

(defn applicable?
  "SelectionFieldReading.applicable."
  [facts-at field pattern]
  (pos? (support facts-at field pattern)))

(defn active
  "SelectionFieldReading.active in code order."
  [{:keys [order pattern]} facts-at field]
  (filterv #(when-let [p (pattern %)] (applicable? facts-at field p)) order))

(defn component
  "SelectionFieldReading.component."
  [pattern]
  (case pattern
    :prepare-the-ground 1
    :find-out-before-building 2
    0))

(defn label
  "SelectionFieldReading.label."
  [code id]
  (when-let [pattern ((:pattern code) id)]
    (component pattern)))

(defn cite
  "SelectionFieldReading.cite. A citation carries its library pattern ID."
  [library id]
  (when (contains? library id) id))

(defn mapped
  "SelectionFieldReading.mapped."
  [{:keys [order pattern]}]
  (count (keep pattern order)))

(defn profile
  "SelectionCandidateReading.profile."
  [code facts-at candidate]
  (active code facts-at [candidate]))

(defn profiles
  "SelectionCandidateReading.profiles. Sort distinct nonempty lists lexicographically."
  [candidate-profiles]
  (vec (sort lexicographic (distinct (filter seq candidate-profiles)))))

(defn pieces
  "SelectionCandidateReading.pieces. Components retain first appearance order."
  [code ids]
  (let [groups (group-by #(label code %) ids)]
    (mapv groups (distinct (map #(label code %) ids)))))

(defn reading-of
  "SelectionCandidateReading.readingOf. Each fragment is a vector of citations."
  [code ids]
  (let [library (set (:order code))]
    (mapv #(vec (keep (partial cite library) %)) (pieces code ids))))

(defn- pair
  "Nat.pair for the unit ID in CascadeSpec.unitsAtAux."
  [a b]
  {:pre []}
  (if (< a b) (+' (*' b b) a) (+' (*' a a) a b)))

(defn- supported-units
  "CascadeSpec.supportedUnits. Number fragments before discarding empty ones."
  [reading]
  (->> reading
       (map-indexed (fn [fi fragment]
                      (mapv (fn [si id]
                              {:id (pair fi si) :pattern id :reading-provenance [fi si]})
                            (range) fragment)))
       (filterv seq)))

(defn- alternatives
  "CascadeSpec.alternatives. Choose one unit per supported fragment."
  [fragments]
  (reduce (fn [prefixes units]
            (for [prefix prefixes, unit units] (conj prefix unit)))
          [[]] fragments))

(defn- cascade-of-units
  "CascadeSpec.cascadeOfUnits?, directedEdges and overlapPairs.
   Every row contains a unit from each supported fragment, so successive
   supported fragments give exactly the adjacent pairs."
  [units]
  (when (seq units)
    (let [fragments (partition-by #(first (:reading-provenance %)) units)]
      {:units (set units)
       :precedes (set (for [[left right] (partition 2 1 fragments)
                            a left, b right] [a b]))
       :overlap (set (for [fragment fragments, a fragment, b fragment
                           :when (< (:id a) (:id b))] [a b]))})))

(defn all-reading-cascades
  "CascadeSpec.allReadingCascades. Both modes use only cited units with
   provenance and the exact overlap pairs required by readingFactsB."
  [reading]
  (let [fragments (supported-units reading)]
    (into [] (keep cascade-of-units)
          (concat (alternatives fragments) [(mapcat identity fragments)]))))

(defn structural-identity
  "CascadeSpec.Cascade.structuralIdentity. Ignore citation provenance."
  [{:keys [units precedes overlap]}]
  (let [edge-ids (fn [edges] (set (map #(mapv :id %) edges)))]
    {:units (set (map (juxt :id :pattern) units))
     :precedes (edge-ids precedes)
     :overlap (edge-ids overlap)}))

(defn structural-dedup
  "CascadeSpec.structuralDedup. Keep the first row for each identity."
  [rows]
  (loop [remaining (seq rows) seen #{} result []]
    (if-let [row (first remaining)]
      (let [key (structural-identity row)]
        (if (contains? seen key)
          (recur (next remaining) seen result)
          (recur (next remaining) (conj seen key) (conj result row))))
      result)))

(defn raw
  "SelectionCandidateReading.raw, in distinct profile order."
  [code profiles]
  (vec (mapcat #(all-reading-cascades (reading-of code %)) profiles)))

(defn rows
  "SelectionCandidateReading.rows."
  [code profiles]
  (structural-dedup (raw code profiles)))

(def find-out
  "SelectionStepLists.findOut. The rank step reads rankKey at the target."
  [[:gate :undetermined] [:order :rank]])

(def steps
  "SelectionFieldReading.Example.steps."
  {:only-what-can-start-now [:ready-gate]
   :prepare-the-ground [:by-cone]
   :what-others-wait-on-first [:by-unblocks]
   :find-out-before-building find-out
   :serves-a-way [[:gate :placed-work]]})

(def code
  "SelectionFieldReading.Example.code, with the library given by :order."
  {:order [0 1 2 3 4]
   :pattern {0 :only-what-can-start-now
             1 :prepare-the-ground
             2 :what-others-wait-on-first
             3 :find-out-before-building
             4 :serves-a-way}
   :steps steps})

(defn patterns
  "SelectionPolicyConstruction.patterns. List.dedup keeps the last occurrence."
  [{:keys [order pattern]} row]
  (let [ids (set (map :pattern (:units row)))]
    (->> order (filter ids) (keep pattern) reverse distinct reverse vec)))

(defn compile-policy
  "SelectionStepLists.compile and SelectionPolicyConstruction.CompileFailure."
  [{:keys [pattern steps] :as code} row]
  (if-let [lost (first (remove #(pattern (:pattern %)) (:units row)))]
    {:refusal [:unmapped lost]}
    (let [ps (patterns code row)]
      {:patterns ps :steps (vec (mapcat steps ps))})))

(defn sound?
  "SelectionBudget.Sound. Every mapped pattern has a nonempty step list."
  [{:keys [order pattern steps]}]
  (every? #(seq (steps %)) (keep pattern order)))

(defn longest
  "SelectionBudget.longest over all five SelectionPattern constructors."
  [code]
  (reduce max 0 (map #(count ((:steps code) %)) (keys interpret))))

(defn charge
  "SelectionCandidateReading.charge counts both reading modes before dedup."
  [code ids]
  (+ (* (count ids) (count ids))
     (count (all-reading-cascades (reading-of code ids)))))

(defn construction-work
  "SelectionCandidateReading.constructionWork."
  [code field profiles]
  (let [n (count field)]
    (+ (* (mapped code) n) (* n n) (reduce + (map #(charge code %) profiles)))))

(defn work
  "SelectionCandidateReading.work."
  [code field rows construction]
  (let [size (count (:order code))]
    (+ construction (* (count rows) (+ (* (longest code) size (count field)) size)))))

(defn budget-refusal
  "SelectionBoundedChoice.Bounded.run, first branch only."
  [needed budget]
  (when (< budget needed)
    [:over-budget needed budget]))

(defn build
  "SelectionCandidateReading and SelectionStepLists through the budget check.
   Accept a SelectionMissionField ledger, including the unit 11 example."
  [ledger budget]
  (let [field (field ledger)
        targets (mapv :target field)
        facts-at (into {} (map (juxt identity #(facts ledger %)) targets))
        candidate-profiles (mapv #(profile code facts-at %) field)
        profiles (profiles candidate-profiles)
        rows (rows code profiles)
        construction (construction-work code field profiles)
        needed (work code field rows construction)
        summary {:supports (mapv (fn [id] [id (support facts-at field ((:pattern code) id))])
                                 (:order code))
                 :candidate-profiles candidate-profiles
                 :profiles profiles
                 :construction-work construction
                 :work needed
                 :budget budget}]
    (if-let [refusal (budget-refusal needed budget)]
      (assoc summary :refusal refusal)
      (assoc summary
             :field field
             :facts facts-at
             :mission-ids (mapv :id (candidates ledger))
             :kinds (mapv #(kind ledger %) targets)
             :rank-keys (mapv #(rank-key ledger %) targets)
             :rows rows
             :policies (mapv #(compile-policy code %) rows)))))

(defn menu
  "Account disposal followed by bounded construction. A budget refusal
   retains the account and construction summary."
  ([publication rows stated budget]
   {:pre [(or (nil? publication) (map? publication))]}
   (menu publication rows stated budget :ordinary))
  ([publication rows stated budget mission-list]
   {:pre [(or (nil? publication) (map? publication)) (contains? #{:ordinary :wide} mission-list)]}
   (let [{:keys [account] :as result} (dispose publication rows stated mission-list)]
     (if account
       (assoc (assoc (build (intake account) budget) :account account) :counts (counts account))
       result))))
