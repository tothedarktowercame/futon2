(ns futon2.aif.task-learned-model
  "The learned C and learned A counts replayed from the outer state's
  consumption receipts, as one pure function (E-kimi-task-585).

  Nothing live calls this yet; threading it into select follows the R14
  piece 5 design.  This namespace is the one function select will call.

  Trial grouping: a receipt carrying :trial-epoch belongs to that trial —
  the epoch's :trial-id, written by outer-state/consume-observation from
  the open trial, is the key.  Every receipt without :trial-epoch is its
  own one-click trial, keyed by its run-id.  (So the pre-trial receipts of
  the 2026-11 records are one-click trials.)

  C: task-learning/replay-consumptions with that trial-of — every receipt
  counts by its ending class, :not-yet-evaluated adding nothing but its
  trial still decaying (task-learning/advance-c-trial's endingDelta rule).

  A: task-learning/initial-a, then task-learning/advance-a-trial once per
  trial, in the same order replay-consumptions uses (trials by their least
  :click-count-before, epochs within a trial likewise).  The pairs come
  from task-a-replay/pairs-for-a over that trial's receipts, each replay
  posterior-weighted against the A counts as they stand BEFORE the trial
  advances (SPM learns a from o ⊗ X with X the state belief at the time of
  the choice, spm_MDP_VB_X.m:1120-1130).  A trial whose receipts give no
  pairs still advances once (ω_a decay with an empty observation sum — the
  same reading as advance-c-trial's empty trial).

  A receipt that cannot give a pair is listed in :skipped with a typed
  reason, contributes nothing, and is never counted as 0: a not-yet-evaluated
  or otherwise non-terminal ending (:non-terminal-ending — it never even
  reaches the replay), a pinned record the receipt cannot be replayed from
  (task-a-replay/replay-one's typed kinds, e.g. :pin-missing,
  :pin-sha256-mismatch — a selection that is not retained or has the wrong
  sha), or :zero-posterior-mass from pairs-for-a.  Only ExceptionInfo
  refusals are listed; any other exception is a bug and propagates.
  :skipped only concerns A pairs — C still counts the receipt by its
  witnessed ending class (C needs no pinned record).

  E (E-kimi-task-586): task-learning/advance-e-trial once per trial whose
  clicks gave at least one posterior, with the trial-final pi — the
  policy ids are cascade-class names that recur across menus
  (operator-focus, giraffe-order--chain-3, stopping), so Parr 2022 B.12's
  e' = omega_e*e + eta_e*pi applies keyed by policy id.  A click's pi is
  the :terms pi of its pinned selection's :policy-posterior (piece 0,
  click 1); later clicks' stored choice records join once piece 5d
  exists.  A click whose pinned selection has no :policy-posterior (every
  record before piece 0) contributes no pi and is listed in :skipped with
  :reason :no-policy-posterior (and :for :e), never as a zero or uniform
  pi.  A trial with no pi at all leaves E unchanged — no advance-e-trial
  call, so omega_e is not applied either: no trial of the E model
  happened.  A newly seen policy id starts at the makeup's :e-seed
  (Sajid 2021 Alg. 1; advance-e-trial's seeding rule).  E skip entries
  carry :for :e to distinguish them from the A-pair entries.

  Rates come only from the makeup: a missing key throws
  task-learning's {:kind :missing-rate}; there is no default anywhere.

  Pure and read-only: no store write, no JVM reload, no click.  OPTS may
  supply {:replay-one f} to replay a receipt (default
  task-a-replay/replay-one); tests supply a stub, nothing else does.

  Cache (E-kimi-task-589): a receipt's pinned selection is immutable —
  pinned by sha256, verified on every read — so the per-receipt pi read
  ({:pi ..} or {:skip ..}, skips are likewise fixed by the pins) is cached
  in the pi-read-cache atom keyed by [run-id record-pin-sha256].  The same
  run-id under a DIFFERENT record-pin sha is a different key (a receipt
  re-pinned to another record is another read), and a receipt with no
  record-pin is never cached (there is nothing immutable to key on)."
  (:require [futon2.aif.load-identity :as load-identity]
            [futon2.aif.task-a-replay :as a-replay]
            [futon2.aif.task-learning :as task-learning]))

(load-identity/register! *ns* *file*)

(set! *warn-on-reflection* true)

(defn trial-key-of
  "The trial key of a consumption receipt: a receipt carrying
  :trial-epoch belongs to that trial (keyed by the epoch's :trial-id);
  every earlier receipt is its own one-click trial, keyed by its run-id.
  See the namespace docstring."
  [receipt]
  (if-let [trial-id (get-in receipt [:trial-epoch :trial-id])]
    [:trial trial-id]
    [:one-click (:run-id receipt)]))

(defn- ordered-trials
  "The consumption receipts of OUTER-STATE grouped by trial-key-of: a
  vector of trial vectors, epochs sorted by :click-count-before within a
  trial, trials by their least :click-count-before — the same
  deterministic order task-learning/replay-consumptions folds."
  [outer-state]
  (->> (vals (:outer/consumptions outer-state))
       (group-by trial-key-of)
       (vals)
       (map (fn [rs] (vec (sort-by :click-count-before rs))))
       (sort-by (fn [rs] (reduce min (map :click-count-before rs))))
       (vec)))

(defn- pairs-for-receipt
  "The posterior-weighted A pairs for one RECEIPT against A-COUNTS, or a
  skip entry.  Returns {:pairs [...]} or {:skip {:run-id :reason ...}}.
  REPLAY-ONE reconstructs the receipt's predicted q(ĉ) from its pinned
  records; its typed refusals (ExceptionInfo :kind) become the skip
  reason.  A non-terminal ending is skipped without consulting the pins."
  [replay-one a-counts receipt]
  (let [run-id (:run-id receipt)
        ending-class (get-in receipt [:ending :ending-class])]
    (if-not (contains? a-replay/terminal-ending-classes ending-class)
      {:skip {:run-id run-id :reason :non-terminal-ending
              :ending-class ending-class}}
      (let [replayed (try (replay-one receipt)
                          (catch clojure.lang.ExceptionInfo e
                            {:skip {:run-id run-id
                                    :reason (or (:kind (ex-data e))
                                                :replay-refused)}}))]
        (if (map? replayed)
          (if (contains? replayed :skip)
            replayed
            (try {:pairs (a-replay/pairs-for-a a-counts [replayed])}
                 (catch clojure.lang.ExceptionInfo e
                   {:skip {:run-id run-id
                           :reason (or (:kind (ex-data e)) :pairs-refused)
                           :ending-class ending-class}})))
          {:skip {:run-id run-id :reason :replay-returned-no-map}})))))

(defn- pi-for-receipt
  "The policy posterior of one RECEIPT's pinned selection: {:pi {id pi}}
  from the :terms of the selection's :policy-posterior, or {:skip {...}}
  with :reason :no-policy-posterior (the selection predates piece 0) or
  the typed pin kind SELECTION-OF refused with.  Every E skip carries
  :for :e.  A nil :policy-posterior is a skip, never a zero or uniform
  pi."
  [selection-of receipt]
  (try
    (let [post (:policy-posterior (selection-of receipt))]
      (if (and (map? post) (map? (:terms post)))
        {:pi (into {} (map (fn [[id t]] [id (:pi t)]) (:terms post)))}
        {:skip {:run-id (:run-id receipt) :reason :no-policy-posterior
                :for :e}}))
    (catch clojure.lang.ExceptionInfo e
      {:skip {:run-id (:run-id receipt)
              :reason (or (:kind (ex-data e)) :selection-refused)
              :for :e}})))

;; The per-receipt pi read cache: {[run-id record-pin-sha256] -> the
;; {:pi ..} or {:skip ..} result of pi-for-receipt}.  A receipt's pinned
;; selection is immutable (pinned by sha256 and verified on read), so the
;; result is fixed by the key; skips are cached too.  A receipt with no
;; :record-pin is never cached.  defonce so a namespace reload keeps the
;; cache.
(defonce ^:private pi-read-cache (atom {}))

(defn- pi-read
  "The pi-for-receipt result for RECEIPT, cached by [run-id
  record-pin-sha256] when the receipt carries a record-pin (see
  pi-read-cache).  STATS, an atom {:hits :misses}, counts this call's
  cache outcome; an uncached receipt counts neither."
  [selection-of stats receipt]
  (let [sha (get-in receipt [:ending :record-pin :sha256])]
    (if (nil? sha)
      (pi-for-receipt selection-of receipt)
      (let [k [(:run-id receipt) sha]]
        (if-let [entry (find @pi-read-cache k)]
          (do (swap! stats update :hits inc)
              (val entry))
          (let [r (pi-for-receipt selection-of receipt)]
            (swap! pi-read-cache assoc k r)
            (swap! stats update :misses inc)
            r))))))

(defn learned-e
  "The learned E counts replayed from OUTER-STATE's consumption receipts —
  only the E fold of learned-model (no C replay, no A pairs), so callers
  that need E alone (the task choice, outer-select/select) do not pay for
  the per-receipt A re-scoring.

  Returns {:e-counts {policy-id count} :trials n :e-source {...}
  :skipped [{:run-id :reason ... :for :e}]} — the same E fold
  learned-model runs: advance-e-trial once per trial whose clicks gave at
  least one posterior, with the trial-final pi; a click whose pinned
  selection has no :policy-posterior is an E skip, never a zero pi; a
  trial with no pi at all leaves E unchanged (omega_e is not applied).
  See the namespace docstring.

  The three E rates (:eta-e :omega-e :e-seed) are validated up front
  (task-learning/require-e-rates): a missing key throws
  {:kind :missing-rate} even when the fold itself would not reach the
  rate — the choice reading E refuses a partial makeup rather than
  silently running without a rate it might need.  OPTS may supply
  {:selection-of f} (default task-a-replay/pinned-selection); tests
  supply a stub, nothing else does.  The per-receipt pi read is cached
  across calls (see the ns docstring); :e-source's :cache {:hits :misses}
  counts this call's cache outcomes."
  ([makeup outer-state] (learned-e makeup outer-state {}))
  ([makeup outer-state {:keys [selection-of]
                        :or {selection-of a-replay/pinned-selection}}]
   (task-learning/require-e-rates makeup)
   (let [stats (atom {:hits 0 :misses 0})
         trials (ordered-trials outer-state)
         {:keys [e-counts skipped]}
         (reduce
          (fn [{:keys [e-counts skipped]} receipts]
            (let [{:keys [pis skipped]}
                  (reduce (fn [{:keys [pis skipped]} receipt]
                            (let [r (pi-read selection-of stats receipt)]
                              (if (:skip r)
                                {:pis pis :skipped (conj skipped (:skip r))}
                                {:pis (conj pis (:pi r)) :skipped skipped})))
                          {:pis [] :skipped skipped}
                          receipts)]
              (if (seq pis)
                ;; The trial-final posterior (advance-e-trial's pi-final):
                ;; the LAST pi-bearing click of the trial.
                {:e-counts (task-learning/advance-e-trial makeup e-counts
                                                          (peek pis))
                 :skipped skipped}
                ;; No pi anywhere in the trial: E is unchanged and omega_e
                ;; is not applied — no trial of the E model happened.
                {:e-counts e-counts :skipped skipped})))
          {:e-counts {} :skipped []}
          trials)]
     {:e-counts e-counts
      :trials (count trials)
      :e-source {:step :task-learning/advance-e-trial
                 :pi :policy-posterior-terms-last-per-trial
                 :selection-of (if (= selection-of a-replay/pinned-selection)
                                 :task-a-replay/pinned-selection
                                 :opts-supplied)
                 :rates [:eta-e :omega-e :e-seed]
                 :cache @stats}
      :skipped skipped})))

(defn learned-a
  "The learned ending likelihood A replayed from OUTER-STATE without also
  replaying C or E. The seed is task-learning/initial-a, whose positive
  :a-seed gives every declared terminal class support before the first
  observation. Returns {:a-counts :a-source :skipped}."
  ([makeup outer-state] (learned-a makeup outer-state {}))
  ([makeup outer-state {:keys [replay-one]
                        :or {replay-one a-replay/replay-one}}]
   (let [trials (ordered-trials outer-state)
         {:keys [a-counts skipped]}
         (reduce
          (fn [{:keys [a-counts skipped]} receipts]
            (let [{:keys [pairs skipped]}
                  (reduce (fn [{:keys [pairs skipped]} receipt]
                            (let [r (pairs-for-receipt replay-one a-counts receipt)]
                              (if (:skip r)
                                {:pairs pairs :skipped (conj skipped (:skip r))}
                                {:pairs (into pairs (:pairs r)) :skipped skipped})))
                          {:pairs [] :skipped skipped}
                          receipts)]
              {:a-counts (task-learning/advance-a-trial makeup a-counts pairs)
               :skipped skipped}))
          {:a-counts (task-learning/initial-a makeup) :skipped []}
          trials)]
     {:a-counts a-counts
      :a-source {:seed :task-learning/initial-a
                 :step :task-learning/advance-a-trial
                 :pairs :task-a-replay/pairs-for-a
                 :replay-one (if (= replay-one a-replay/replay-one)
                               :task-a-replay/replay-one
                               :opts-supplied)
                 :rates [:a-kappa :a-seed :eta-a :omega-a]}
      :skipped skipped})))

(defn learned-model
  "The learned model replayed from OUTER-STATE's consumption receipts
  (the parsed map, read read-only; this function does not touch the file):

    {:c        {ending-class count}     — task-learning/replay-consumptions
     :a-counts {ĉ {o count}}            — initial-a then advance-a-trial per trial
     :e-counts {policy-id count}        — advance-e-trial per pi-bearing trial
     :trials   n                        — the number of trials replayed
     :c-source / :a-source / :e-source  — what produced the counts
     :skipped  [{:run-id :reason ...}]  — receipts that gave no A pair
                                          (no :for key) or no E pi (:for :e)}

  See the namespace docstring for the grouping, the skip kinds, and the
  no-default rate rule.  OPTS may supply {:replay-one f} and
  {:selection-of f} (defaults task-a-replay/replay-one and
  task-a-replay/pinned-selection); tests supply stubs, nothing else
  does."
  ([makeup outer-state] (learned-model makeup outer-state {}))
  ([makeup outer-state {:keys [replay-one selection-of]
                        :or {replay-one a-replay/replay-one
                             selection-of a-replay/pinned-selection}}]
   (let [c (task-learning/replay-consumptions makeup outer-state trial-key-of)
         trials (ordered-trials outer-state)
         {:keys [a-counts skipped a-source]}
         (learned-a makeup outer-state {:replay-one replay-one})
         {:keys [e-counts skipped e-source trials]}
         ;; One E fold, shared with the task choice's learned-e caller: the
         ;; A skips computed above seed the skip list so :skipped reports
         ;; A-pair entries (no :for) and E entries (:for :e) together.
         (let [e (learned-e makeup outer-state {:selection-of selection-of})]
           {:e-counts (:e-counts e)
            :e-source (:e-source e)
            :trials (:trials e)
            :skipped (into skipped (:skipped e))})]
     {:c c
      :a-counts a-counts
      :e-counts e-counts
      :trials trials
      :c-source {:fn :task-learning/replay-consumptions
                 :rates [:kappa :c-kit :eta-c :omega-c]}
      :a-source a-source
      :e-source e-source
      :skipped skipped})))
