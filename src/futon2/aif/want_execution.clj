(ns futon2.aif.want-execution
  "Off-click pre-execution pipeline for a selected mission's recruited wants."
  (:require [futon2.aif.load-identity :as identity]
            [futon2.aif.cascade-construction-policy :as construction-policy]
            [futon2.aif.mission-hole-wants :as mission-hole-wants]
            [futon2.aif.occurrence-index :as occurrence-index]
            [futon2.aif.occurrence-square-authoring :as square-authoring]
            [futon2.aif.occurrence-square-registry :as square-registry]
            [futon2.aif.proposed-pattern-resolver :as proposed]
            [futon2.aif.selected-mission-contract :as mission-contract]
            [futon2.aif.want-reading-policies :as reading-policies]
            [futon2.aif.want-recruitment-publish :as publish]
            [futon2.aif.want-recruitment-reading :as recruitment]
            [futon2.aif.want-recruitment-search :as search]
            [futon2.aif.wm.selection-cascade-identity :as selection-identity])
  (:import [java.time Instant]))

(def score-law
  "What the policy's G is, as want-cascade-acceptance's docstring states it:
  the want term -log chance (Lean WantFreeEnergy.wantTerm over
  WantFreeEnergy.chance) minus the Lean-port novelty credit, with no
  ambiguity term (a recorded departure,
  want_cascade_acceptance_conformance_test). PC-R2' checks the executed
  score against this."
  {:scorer :futon2.aif.want-cascade-acceptance/score
   :lean [:DarkTower.WarMachine.WantFreeEnergy/wantTerm
          :DarkTower.WarMachine.WantFreeEnergy/chance]
   :novelty :futon2.aif.cascade-coapply-g/beta-novelty
   :departures [:no-ambiguity-term]})

(defn- instant [x]
  (cond (instance? Instant x) x
        (string? x) (try (Instant/parse x) (catch Exception _ nil))
        :else nil))

(defn- refuse [kind & [extra]]
  {:refusal (merge {:kind kind} extra)})

(defn- whole-text-digest [mission-text]
  (identity/sha256 (.getBytes ^String mission-text "UTF-8")))

(defn- recruitment-opts [opts selection started]
  (let [search-opts (:search opts)]
    (merge (:recruitment opts)
           {:target (:mission-id opts)
            :mission-text (:mission-text opts)
            :source {:sha256 (whole-text-digest (:mission-text opts))}
            :library-commit (:library-commit opts)
            :manifest-dir (:manifest-dir opts)
            :proposals-dir (:proposals-dir opts)
            :search-fn (search/search-fn search-opts)
            ;; The production search module has a batch port precisely so one
            ;; recruitment does not launch one model process per statement.
            ;; Construct that port from the same pinned search options.  An
            ;; explicitly injected function remains available to tests and
            ;; replay callers below.
            :search-all-fn (search/search-all-fn search-opts)
            :searched (search/searched search-opts)
            :as-of (str started)
            :selection-record-id (:id selection)
            :recruitment-started-at (str started)}
           (when-let [f (:search-all-fn opts)] {:search-all-fn f}))))

(defn- fragments [analysis]
  (vec (occurrence-index/indexed-fragments analysis)))

(defn- occurrence-nodes [policy published squares]
  ;; want-recruitment-analysis names a row's sentence by its row-id, and a
  ;; policy node carries the same :row-id (item 21 slice 5)
  (let [wanted (set (map (juxt :row-id :pattern) (:nodes policy)))
        entries (:entries squares)]
    (vec
     (for [[idx fragment] (fragments (:analysis published))
           ref (:pattern_refs fragment)
           :let [pattern (:id ref)
                 oid [pattern idx]]
           :when (and (= "candidate" (:status ref))
                      ;; Only the occurrences the policy arranges: the same
                      ;; pattern recruited on another row is not in this policy.
                      (contains? wanted [(:sentence-id fragment) pattern])
                      (contains? entries oid))]
       {:occurrence-id oid :pattern pattern :fragment-index idx
        :fragment-span (select-keys fragment [:start :end])
        :source-sha256 (:source_sha256 ref)
        :blend-square (get-in entries [oid :square])}))))

(defn- arrangement [policy published squares]
  (let [nodes (occurrence-nodes policy published squares)
        by-row (group-by #(second (:occurrence-id %)) nodes)
        edges (vec (mapcat (fn [[_ ns]]
                             (map (fn [[a b]] {:from (:occurrence-id a)
                                               :to (:occurrence-id b)
                                               :kind :precedes})
                                  (partition 2 1 ns)))
                           by-row))]
    {:nodes nodes :edges edges :precedence (mapv :occurrence-id nodes)}))

(defn- arrangement-refusal
  "Why POLICY's arrangement would be incomplete, or nil. arrangement keeps
  only the occurrences that have a square, so a policy one of whose
  occurrences has none would get a smaller arrangement, and so a smaller key
  than a record of the same cascade with every square carries. That is
  refused here rather than dropped: :occurrence-without-square names the
  candidate occurrences the policy arranges (occurrence-nodes' first two
  conditions) that have no entry in SQUARES; :node-without-occurrence names
  the policy's [row-id pattern] nodes that match no candidate occurrence."
  [policy published squares]
  (let [wanted (set (map (juxt :row-id :pattern) (:nodes policy)))
        entries (:entries squares)
        arranged (vec (for [[idx fragment] (fragments (:analysis published))
                            ref (:pattern_refs fragment)
                            :let [pair [(:sentence-id fragment) (:id ref)]]
                            :when (and (= "candidate" (:status ref))
                                       (contains? wanted pair))]
                        {:pair pair :occurrence-id [(:id ref) idx]}))
        without-square (vec (remove #(contains? entries %) (map :occurrence-id arranged)))
        unmatched (vec (sort-by pr-str (remove (set (map :pair arranged)) wanted)))]
    (cond
      (seq without-square)
      {:status :refused :reason :occurrence-without-square :missing without-square}

      (seq unmatched)
      {:status :refused :reason :node-without-occurrence :missing unmatched})))

(defn- policy-arrangements
  "For EVERY scored policy, chosen or not: {:target :arrangement}, the key
  material build-entry gives the chosen action, from the same PUBLISHED and
  SQUARES (no second publish, no store read); or the refusal of
  arrangement-refusal. Keyed by :cascade-id."
  [opts policies published squares]
  (into {}
        (map (fn [policy]
               [(:cascade-id policy)
                (or (arrangement-refusal policy published squares)
                    {:target (:mission-id opts)
                     :arrangement (arrangement policy published squares)})]))
        policies))

(defn- readings [entry pin]
  (into {}
        (for [node (get-in entry [:action :arrangement :nodes])]
          [(:occurrence-id node)
           {:reading-record-id (str (:target entry) "/" (get-in entry [:action :id]) "/"
                                    (pr-str (:occurrence-id node)))
            :span (:fragment-span node)
            :source-text-digest (:excerpt-digest pin)
            :analysis-digest (:analysis-digest pin)
            :source-sha256 (:source-sha256 node)
            :square (:blend-square node)}])))

(defn- authoring-judgement [target excerpt-digest analysis-digest]
  {:decision {:selection-certificate
              {:target-policy-field
               {:families [{:target-id target
                            :failures [{:kind :occurrence-squares-not-authored
                                        :excerpt-digest excerpt-digest
                                        :analysis-digest analysis-digest}]}]}}}})

(defn- build-entry [opts selection policy published squares]
  (let [target (:mission-id opts)
        pin {:excerpt-digest (:excerpt-digest published)
             :analysis-digest (:analysis-digest published)}
        ;; the mission's want contract is read from the same text the
        ;; selection admitted (selected-mission-contract/source-contract),
        ;; here on the want path: construction refuses a mission action
        ;; without it before any author contact, and the old attach site
        ;; (wm/family-selection) is no longer reachable (claude-27's route
        ;; ruling, constraint 3). A source with no want attaches nothing,
        ;; and that refusal stands.
        contract (mission-contract/source-contract
                  (:code-root opts) target (:source-path opts) (:mission-text opts))
        ;; The action names its own kind here, where it is made.
        ;; want-cascade-scoring/candidate builds this cascade with
        ;; :kind :cascade-candidate, but want-reading-policies/precedence keeps
        ;; only its :precedence, so the policy arrives with no kind. That
        ;; producer is left alone: :cascade-candidate would send a want action
        ;; through the judge's readers (construct-selected-action's
        ;; :selected-cascade method, revise-from-blocker's construction,
        ;; policy-view's reading-policy branch), none written for it. Every
        ;; reader of an action's :kind branches on :want-cascade by name.
        action (mission-contract/attach
                (assoc policy :kind :want-cascade
                       :id (:cascade-id policy) :target target
                       :arrangement (arrangement policy published squares))
                contract)
        score (get-in policy [:score :G])
        base {:action action :policy-id (:cascade-id policy) :target-id target
              :target target :reading-pin pin :G-efe score :controller-score score
              :score-law score-law :run-id (:run-id opts)
              :selection-record-id (:id selection)}
        bound (selection-identity/bind-entry base #(readings % pin))]
    (if-let [r (:refusal bound)]
      {:refusal r}
      (let [entry (:entry bound)
            d (get-in entry [:canonical-cascade :digest])]
        (if-not (= d (get-in entry [:action :cascade-digest]))
          (refuse :canonical-cascade-identity-mismatch {:canonical d
                                                        :action (get-in entry [:action :cascade-digest])})
          {:entry entry})))))

(defn want-holes
  "Row-id -> hole id for each of ROW-IDS whose want in the recruitment RECORD
  carries :hole-id (item 26 slice A), the hole id exactly as the record holds
  it (\"<mission>#<12 hex>\", mission-hole-wants/checkbox-rows :id). A row
  whose want has no :hole-id (a manifest written before item 21 slice 2) has
  no entry: nothing here derives one from a line or a row-id. Close joins
  these to the mission observation's [target :hole/h…] tokens. They travel
  beside the selected action, never in it, so the action's digests stay what
  they were."
  [record row-ids]
  (let [by-row-id (into {} (keep (fn [want]
                                   (when (and (:row-id want) (:hole-id want))
                                     [(:row-id want) (:hole-id want)])))
                        (:wants record))]
    (into {} (keep (fn [r] (when-let [h (get by-row-id r)] [r h]))) row-ids)))

(defn ticket-row
  "The one row of ROWS at a ticket-preparation want's declaration: TOKEN-OF
  the row is the declared WANT and LOCATOR-OF the row equals the declared
  LOCATOR. Nil unless exactly one row matches; nothing falls back to the
  token alone or to text. Shared by want-close-class (mission-observation
  rows, before-side :locator) and want-close-accounting (accounting
  outcomes, the measurement's :declared-locator), so both read a ticket row
  by the same rule (claude-11's ruling on ticket build 3b)."
  [rows token-of locator-of {:keys [want locator]}]
  (let [matches (filter #(and (= want (token-of %))
                              (= locator (locator-of %)))
                        rows)]
    (when (= 1 (count matches))
      (first matches))))

(defn want-close-class
  "Item 26 slice B: the close class of a want click whose requested outcome
  is :grounded-change, from the selected rows' mission observation.

  ROW-IDS are the closed action's :wants, WANT-HOLES the selection judgment's
  row-id -> hole id map (slice A), RECEIPT the mission-observation projection
  (rows of {:token [target :hole/h…] :before {:observed} :after {:observed}}).
  :grounded-change when every selected row's projection row went false ->
  true; otherwise :grounded-progress with the first reason that applies and
  the row-ids it applies to. A row is found only by its hole id's token
  (mission-hole-wants/want-token); nothing falls back to a line, a text match
  or any other row. Mission rows the cascade did not select are not judged.

  Second route (claude-11's ruling, E-kimi-task-655, on the build-2 seam
  845b6da89): an action carrying :ticket-readiness declares each selected
  want at one locator (the action's :observation-locators {want locator}).
  TICKET-WANTS is the caller's row-id -> {:want W :locator L} map for those
  rows. Such a row's projection row is the mission-observation row whose
  token IS the declared want and whose before-side :locator equals L —
  exactly one such row, or the row is :selected-row-not-observed. The same
  false-before, true-after and admitted rules apply to it. The route exists
  because the seam's preparation want lives in the readiness manifest, not in
  the mission text, so it has no hole id and the hole route alone would
  refuse a claim the close-time observation saw go false -> true at the
  declared locator. A row with neither a hole id nor a ticket-preparation
  locator is still :selected-row-without-hole-id; for every other action the
  hole-id route is unchanged."
  ([row-ids want-holes receipt]
   (want-close-class row-ids want-holes nil receipt))
  ([row-ids want-holes ticket-wants receipt]
   (let [row-ids (vec row-ids)
         progress (fn [reason rows & [extra]]
                    (merge {:class :grounded-progress :reason reason :rows (vec rows)}
                           extra))
         admitted? (and (map? receipt) (= :admitted (:status receipt)))
         hole-of (fn [r] (get want-holes r))
         ticket-of (fn [r] (get ticket-wants r))
         hole-row-of (fn [r]
                       (let [token (mission-hole-wants/want-token {:id (hole-of r)})]
                         (first (filter #(and (vector? (:token %))
                                              (= token (second (:token %))))
                                        (:rows receipt)))))
         ticket-row-of (fn [r]
                         (ticket-row (:rows receipt) :token
                                     #(get-in % [:before :locator])
                                     (ticket-of r)))
         row-of (fn [r] (if (string? (hole-of r)) (hole-row-of r) (ticket-row-of r)))
         observed (fn [row k] (get-in row [k :observed]))
         no-hole (filterv #(and (not (string? (hole-of %)))
                                (not (map? (ticket-of %))))
                          row-ids)
         unobserved (filterv #(let [row (row-of %)]
                                (not (and row
                                          (boolean? (observed row :before))
                                          (boolean? (observed row :after)))))
                             row-ids)
         true-before (filterv #(true? (observed (row-of %) :before)) row-ids)
         not-true-after (filterv #(not (true? (observed (row-of %) :after))) row-ids)]
     (cond
       (empty? row-ids) (progress :no-selected-rows [])
       (not admitted?)
       (progress :mission-observation-not-admitted row-ids
                 {:refusal (if (map? receipt)
                             (select-keys receipt [:status :reason :details])
                             {:status :absent})})
       (seq no-hole) (progress :selected-row-without-hole-id no-hole)
       (seq unobserved) (progress :selected-row-not-observed unobserved)
       (seq true-before) (progress :selected-row-true-before true-before)
       (seq not-true-after) (progress :selected-row-not-true-after not-true-after)
       :else {:class :grounded-change :reason nil :rows row-ids}))))

(defn want-close-accounting
  "B1 follow-up (OPTIONS-wm, \"which record says a selected want was reached\",
  option (ii)): a want close's grant stands only when the close-time want
  accounting (selected-want-outcome/receipt) classes every selected row
  :reached.

  CLOSE is want-close-class's output, ROW-IDS the closed action's :wants,
  WANT-HOLES the selection judgment's row-id -> hole id map, ACCOUNTING the
  accounting receipt, nil, or a typed absence {:absent reason}. A CLOSE that
  is not a grant is returned unchanged. A grant becomes :grounded-progress
  with reason :accounting-not-available (and :missing {:status :reason}) when
  the accounting is absent or not :verified, and with reason
  :selected-row-not-reached, the :rows not reached and :accounting
  {row-id class} for them when some selected row is not :reached. A row's
  accounting row is found only by its hole id's token
  (mission-hole-wants/want-token) against the second element of the row's
  :want; a row without a hole id or without an accounting row has class
  :absent. Wants the cascade did not select are not judged.

  TICKET-WANTS (the 5-arity) is the same row-id -> {:want W :locator L} map
  want-close-class takes: a row without a hole id that has a ticket entry
  finds its accounting outcome by ticket-row, the outcome's :want being W and
  its measurement's :declared-locator being L; no match is :absent."
  ([close row-ids want-holes accounting]
   (want-close-accounting close row-ids want-holes nil accounting))
  ([close row-ids want-holes ticket-wants accounting]
   (if-not (= :grounded-change (:class close))
     close
     (let [row-ids (vec row-ids)
           unavailable (fn [missing]
                         {:class :grounded-progress :reason :accounting-not-available
                          :rows row-ids :missing missing})]
       (cond
         (not (map? accounting))
         (unavailable {:status :absent :reason :absent})

         (contains? accounting :absent)
         (unavailable {:status :absent :reason (:absent accounting)})

         (not= :verified (:status accounting))
         (unavailable {:status (get accounting :status :absent)
                       :reason (get accounting :reason :absent)})

         :else
         (let [class-of
               (fn [r]
                 (let [hole (get want-holes r)
                       token (when (string? hole)
                               (mission-hole-wants/want-token {:id hole}))
                       ticket (get ticket-wants r)
                       row (cond
                             token
                             (first (filter #(and (vector? (:want %))
                                                  (= token (second (:want %))))
                                            (:outcomes accounting)))
                             (map? ticket)
                             (ticket-row (:outcomes accounting) :want
                                         #(get-in % [:after :measurement
                                                     :declared-locator])
                                         ticket))]
                   (or (:classification row) :absent)))
               classes (mapv (juxt identity class-of) row-ids)
               not-reached (filterv #(not= :reached (second %)) classes)]
           (if (seq not-reached)
             {:class :grounded-progress :reason :selected-row-not-reached
              :rows (mapv first not-reached)
              :accounting (into {} not-reached)}
             close)))))))

(defn want-outcome-record
  "Item 19 (b''): one record pairing a want click's predicted chance with
  what its close observed. Pure; nothing reads it yet.

  ROW-IDS are the closed action's :wants, SCORE its :score, WANT-HOLES the
  selection judgment's row-id -> hole id map, RECEIPT the mission-observation
  projection (as for want-close-class). REQUESTED is the outcome as
  close-core! received it, after refusal-legality and before the close
  classification; CLASS is the final close class.

  :predicted copies :acceptance-chance and :chance from SCORE (not
  recomputed); with no :score or no :acceptance-chance it is
  {:status :absent}. :rows has one entry per selected row in :wants order;
  a row's :hole-id, :before or :after that cannot be read is :absent (a row
  without a hole id, a hole with no projection row, a projection that was
  not admitted, or an observation that is not a boolean), never false and
  never left out.

  Not covered: the fallback close that close! writes from sorry-data when
  close-core! itself throws never builds the close judgment, so it carries
  no :want-outcome."
  [row-ids score want-holes receipt requested class]
  (let [admitted? (and (map? receipt) (= :admitted (:status receipt)))
        row-of (fn [hole]
                 (when admitted?
                   (let [token (mission-hole-wants/want-token {:id hole})]
                     (first (filter #(and (vector? (:token %))
                                          (= token (second (:token %))))
                                    (:rows receipt))))))
        observed (fn [row k]
                   (let [v (get-in row [k :observed])]
                     (if (boolean? v) v :absent)))
        row-record (fn [r]
                     (let [hole (get want-holes r)]
                       (if (string? hole)
                         (let [row (row-of hole)]
                           {:row-id r :hole-id hole
                            :before (observed row :before)
                            :after (observed row :after)})
                         {:row-id r :hole-id :absent
                          :before :absent :after :absent})))]
    {:predicted (if (and (map? score) (some? (:acceptance-chance score)))
                  {:acceptance-chance (:acceptance-chance score)
                   :chance (if (some? (:chance score)) (:chance score) :absent)}
                  {:status :absent})
     :requested-outcome requested
     :class class
     :rows (mapv row-record row-ids)}))

(defn- read-recruitment
  "recruitment/read-recruitment!, with the one throw that is an operating
  condition returned as a refusal: two open rows sharing one row-id
  (item 21, open-rows!). The operator edits the mission; nothing in the
  machine needs repair. Any other throw passes through unchanged."
  [opts selection started]
  (try
    (recruitment/read-recruitment!
     (recruitment-opts opts selection (instant started)))
    (catch clojure.lang.ExceptionInfo e
      (let [data (ex-data e)]
        (if (= :duplicate-want-row-text (:kind data))
          (refuse :duplicate-want-row-text (select-keys data [:target :row-id :lines]))
          (throw e))))))

(defn tie-at-minimum
  "Item 18: when two or more unrefused POLICIES have a :G exactly equal to the
  minimum :G, {:tied-cascade-ids [sorted] :G <the common G> :unrefused <count>};
  otherwise nil. Exact equality as want-reading-policies/sort-key compares
  (compare = 0), no margin. A refused policy is never one of the tied, whatever
  its score holds. Joe, 2026-10-18: a tie at selection is symptomatic of
  incomplete ingest, and a tie-breaker, if any, is a G comparison, not an
  arbitrary order; Lean SelectionDraw: tie_without_sealed_draw_invalid."
  [policies]
  (let [scored (remove #(contains? (:score %) :refusal) policies)
        g-min (first (sort (map #(get-in % [:score :G]) scored)))
        tied (filter #(zero? (compare (get-in % [:score :G]) g-min)) scored)]
    (when (< 1 (count tied))
      {:tied-cascade-ids (vec (sort (map :cascade-id tied)))
       :G g-min
       :unrefused (count scored)})))

(defn- tied-cascades
  "The tied POLICIES named by TIED's :tied-cascade-ids, in that (sorted) order,
  each as {:cascade-id :nodes} with the nodes as scored: the full node an
  untied entry's :action :nodes holds."
  [policies tied]
  (let [by-id (into {} (map (juxt :cascade-id identity)) policies)]
    (mapv (fn [id] {:cascade-id id :nodes (vec (:nodes (by-id id)))})
          (:tied-cascade-ids tied))))

(defn- recruitment-ref
  "Item 15a: what the run record keeps of one recruitment read, so it leads
  to the reader exchange: the manifest file's :path and :sha256 (the file holds
  the prompts' and replies' text), the manifest's :reader as it stands
  ({:seat :job-ids :prompt-sha256s}), and the sha256 of each raw reply with its
  job id, never the reply text."
  [manifest]
  (let [m (:manifest manifest)
        statements (get-in m [:statements :readings])
        judgement (:judgement m)]
    (cond-> {:manifest (select-keys manifest [:path :sha256])}
      (contains? m :reader) (assoc :reader (:reader m))
      (or (seq statements) (:raw-reply-sha256 judgement))
      (assoc :reply-sha256s
             (cond-> {:statements (mapv #(select-keys % [:job-id :raw-reply-sha256])
                                        statements)}
               (:raw-reply-sha256 judgement)
               (assoc :judgement (:raw-reply-sha256 judgement)))))))

(defn- recruitment-stage-refusal
  "Keep a failed recruitment stage distinct from a successful empty reading.

  The manifest is durable evidence even when its reader, search, or judgement
  boundary refused.  Collapsing those cases into an empty :wants vector makes
  after-selection report :no-want-served, falsely saying the mission had no
  actionable want when in fact recruitment never produced a reading."
  [manifest]
  (let [m (:manifest manifest)]
    (some (fn [[stage value]]
            (when (= :absent (:status value))
              {:kind :want-recruitment-unavailable
               :stage stage
               :reason (:reason value)}))
          [[:statements (:statements m)]
           [:candidates (:candidates m)]
           [:judgement (:judgement m)]])))

(defn after-selection
  "Recruit, publish, author, score and bind the selected mission's want policy."
  [opts selection]
  (let [run-id (:run-id opts)
        selection-run-id (:run-id selection)
        started ((or (:clock opts) #(Instant/now)))
        completed (instant (:completed-at selection))]
    (cond
      ;; whole-text-digest and recruitment both need the text; a missing one
      ;; was an NPE before (PC-R2' b0-2)
      (not (string? (:mission-text opts)))
      (refuse :mission-text-missing {:mission-id (:mission-id opts)})

      ;; nil = nil would pass the run check below (b0-1 review)
      (or (nil? run-id) (nil? selection-run-id))
      (refuse :run-id-missing {:run-id run-id :selection-run-id selection-run-id})

      (not= run-id selection-run-id)
      (refuse :selection-from-another-run {:expected run-id :actual selection-run-id})

      (or (nil? completed) (nil? (instant started))
          (.isBefore ^Instant (instant started) ^Instant completed))
      (refuse :recruitment-before-selection {:selection-record-id (:id selection)
                                             :selection-completed-at (:completed-at selection)
                                             :recruitment-started-at (str started)})

      :else
      (let [resolver-inputs [(:library-root opts) (:proposal-dirs opts)]
            resolver (proposed/resolver (first resolver-inputs) (second resolver-inputs))
            manifest (read-recruitment opts selection started)
            stage-refusal (recruitment-stage-refusal manifest)
            ;; item 15a: the run record leads to the reader exchange; only
            ;; when recruitment itself did not refuse (no manifest then)
            retained (when-not (:refusal manifest) (recruitment-ref manifest))
            record (assoc (get-in manifest [:manifest :record])
                          :selection-record-id (:id selection)
                          :recruitment-started-at (str started))
            ;; a returned recruitment refusal reaches nothing below
            pre-score (when-not (or (:refusal manifest) stage-refusal)
                        (reading-policies/policies
                         {:record record
                          :candidates (get-in manifest [:manifest :candidates])
                          :test-history (:test-history opts)}))
            ;; item 18 follow-up: policies is pure and the binding point
            ;; scores the same record, candidates and history, so a tie is
            ;; known here, before publishing and before the author seat works
            initial-tie (when-not (or (:refusal manifest) stage-refusal
                                      (:refusal pre-score))
                          (tie-at-minimum (:policies pre-score)))
            cascade-observer
            (or (:cascade-observer opts)
                (when (fn? (:cascade-test-reader opts))
                  (construction-policy/checked-test-observer
                   {:target (:target record)
                    :mission-path (:source-path opts)
                    :ask (:cascade-test-reader opts)
                    :read-file (or (:read-file opts) slurp)
                    :allowed-roots (or (:allowed-roots opts) [])})))
            construction (when (and initial-tie
                                    (pos-int? (:cascade-refinement-budget opts)))
                           (construction-policy/construct-with-observations
                            {:target (:target record)
                             :policies (:policies pre-score)
                             :test-history (:test-history opts)
                             :budget (:cascade-refinement-budget opts)
                             :observation-budget (or (:cascade-observation-budget opts) 0)
                             :persist-observation-intent
                             (:cascade-observation-intent-fn opts)
                             :observe cascade-observer}))
            constructed? (= :chosen (:status construction))
            effective-policies (if constructed? (:family construction) (:policies pre-score))
            tied (when (and initial-tie (not constructed?))
                   (if construction
                     (assoc initial-tie
                            :construction-status (:status construction)
                            :construction-replay (:trail construction)
                            :construction-receipt (:receipt construction)
                            :construction-observation-replay
                            (:observation-replay construction)
                            :construction-observation-loop
                            (:observation-loop construction)
                            :construction-test-history
                            (:test-history construction))
                     initial-tie))
            published (when-not (or (:refusal manifest) stage-refusal
                                    (:refusal pre-score) tied)
                        (publish/publish!
                       (:target-reading-root opts)
                       {:record record :mission-text (:mission-text opts)
                        :source-path (:source-path opts)
                        :pattern-sha256 #(some-> (proposed/source resolver-inputs %) :sha256)}))]
        (cond->
         (cond
          (:refusal manifest)
          manifest

          stage-refusal
          {:refusal stage-refusal}

          (= :candidates-keyed-by-line (:refusal pre-score))
          (refuse :candidates-keyed-by-line (select-keys pre-score [:target :lines]))

          (= :row-id-absent (:refusal pre-score))
          (refuse :row-id-absent (select-keys pre-score [:target :rows]))

          (:refusal pre-score)
          (refuse :no-want-served {:unserved (:unserved pre-score)})

          ;; item 18: an exact tie at the minimum binds nothing; the
          ;; :cascade-id order of the menu is display order only. The tied
          ;; cascades keep their scored nodes, so the click's test can be
          ;; asked over them (tie then test, slice 1), and the scored
          ;; policies ride beside the refusal, so the retained cell records
          ;; their ids as it does for a bound entry.
          tied
          (assoc (refuse :want-tie-at-minimum
                         (assoc tied
                                :target (:target record)
                                :tied-cascades (tied-cascades effective-policies tied)
                                :test-history-source (:test-history-source opts)))
                 :policies effective-policies)

          ;; b0-6: a recruited proposal missing an IF/HOWEVER/THEN/BECAUSE
          ;; field has no text to render; the refusal names the field.
          (and (= :pattern-not-in-library (:refusal published))
               (proposed/incomplete resolver-inputs (:pattern published)))
          (let [{:keys [missing] :as gap} (proposed/incomplete resolver-inputs
                                                               (:pattern published))]
            (refuse (keyword (str "proposal-missing-" (name (first missing))))
                    (assoc gap :missing-fields missing)))

          (:refusal published)
          {:refusal (if (map? (:refusal published)) (:refusal published)
                      {:kind (:refusal published)})}

          :else
          (let [excerpt (whole-text-digest (:mission-text opts))
                judgement (authoring-judgement (:mission-id opts) excerpt
                                                (:analysis-digest published))
                authored (square-authoring/repair!
                          {:answer-fn (:answer-fn opts) :author (:author opts)
                           :target-reading-root (:target-reading-root opts)
                           :occurrence-square-root (:occurrence-square-root opts)
                           :pattern-library-root (:library-root opts)
                           :pattern-resolver resolver}
                          judgement)]
            (if (not= :published (:status authored))
              (refuse (:kind authored) {:detail authored})
              (let [squares (square-registry/current
                             (:occurrence-square-root opts) (:mission-id opts)
                             (:analysis-digest published) resolver)
                    result (if constructed?
                             (assoc pre-score :policies effective-policies)
                             (reading-policies/policies
                              {:record record
                               :candidates (get-in manifest [:manifest :candidates])
                               :test-history (:test-history opts)}))
                    scored-policies (vec (remove #(contains? (:score %) :refusal)
                                                 (:policies result)))
                    policy (first scored-policies)]
                (cond
                  (not= square-registry/schema (:schema squares))
                  (refuse (or (:kind squares) :occurrence-squares-unavailable)
                          {:detail squares})

                  (not policy)
                  (refuse :no-want-served {:unserved (:unserved result)})

                  :else
                  ;; :want-holes rides beside :entry, not in its :action
                  (let [built-menu (mapv #(build-entry opts selection % published squares)
                                         scored-policies)
                        failed (first (keep :refusal built-menu))
                        built (first built-menu)]
                    (if failed
                      (refuse :planning-candidate-identity-unavailable
                              {:candidate-refusal failed})
                      (cond-> (assoc built
                             :policies (:policies result)
                             :planning-entries (mapv :entry built-menu)
                             :want-holes (want-holes record (:wants policy))
                             ;; R14 B2b: every scored policy's key material,
                             ;; for the census of validated selections.
                             :policy-arrangements
                             (policy-arrangements opts (:policies result)
                                                  published squares))
                        construction (assoc :cascade-refinement construction)))))))))
          retained (assoc :recruitment retained))))))
