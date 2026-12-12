(ns futon2.aif.outcome-modalities
  "Q9 two modalities (AUTH-q9-task-choice-factorized-c-2026-12-12):
  the ending -> {completion, relevance} projection and the pure schedule
  entry shapes. The kernel-derived seeds live in
  futon2.aif.outcome-modality-seeds (this namespace stays free of the
  factorized-preference-sut dependency so the observation model can use
  the projection without a load cycle).

  Completion C{1} in #{:completed :stopped :not-yet-evaluated}; conditional
  relevance C{2} in #{:focused :related :unrelated}, observed only for
  completed endings (:not-observed otherwise, matching
  DarkTower.WarMachine.OuterFactorizedPreference/project).

  C{2} also has a fourth level, :not-observed, emitted whenever completion
  is :stopped or :not-yet-evaluated (SPM: every modality emits every epoch;
  an uninformative epoch is a null row with its own preference). Its
  unnormalised mass equals the total of the three completed rows, so every
  terminal product is proportional to the kernel's joint mass with one
  constant, and null's product is proportional to the GM rule value with
  the same constant. Cost order (cheap -> expensive): focused, related,
  null, unrelated, stopped -- the makeup's 55/35/5/5/15 order carried over."
  )

(def completion-levels
  "The C{1} outcome levels."
  #{:completed :stopped :not-yet-evaluated})

(def relevance-levels
  "The C{2} outcome levels, including the null row :not-observed."
  #{:focused :related :unrelated :not-observed})

(def endings
  "The five outer endings (cascade-shape-g/class-universe)."
  [:focused :related :unrelated :stop-the-line :ending/not-yet-evaluated])

(defn project
  "ENDING -> {:completion c :relevance r-or-:not-observed}. Relevance is
  meaningful only for truthfully completed work; :stop-the-line and
  :ending/not-yet-evaluated leave it unobserved."
  [ending]
  (case ending
    :focused {:completion :completed :relevance :focused}
    :related {:completion :completed :relevance :related}
    :unrelated {:completion :completed :relevance :unrelated}
    :stop-the-line {:completion :stopped :relevance :not-observed}
    :ending/not-yet-evaluated {:completion :not-yet-evaluated
                               :relevance :not-observed}
    (throw (ex-info "unknown outer ending" {:ending ending}))))

(def null-preference
  "The pre-horizon schedule entry: completion is :not-yet-evaluated and
  relevance is :not-observed, each with mass 1. Every epoch emits both
  modalities; the null rows carry their own preference (SPM null row)."
  {:completion {:not-yet-evaluated 1} :relevance {:not-observed 1}})

(defn modality-entry
  "Project a flat distribution over the five endings into the factorised
  schedule entry {:completion c1 :relevance c2}: c1 is the completion
  marginal; c2 is the relevance distribution conditioned on completion
  plus the :not-observed row whose unnormalised mass equals the completed
  total (the amendment's null-row rule), normalised. A flat distribution
  with no completed mass is refused: the conditional does not exist."
  [flat]
  (let [completed (reduce +' 0 (map #(get flat % 0) [:focused :related :unrelated]))
        stopped (get flat :stop-the-line 0)
        null (get flat :ending/not-yet-evaluated 0)
        z1 (reduce +' 0 [completed stopped null])]
    (when-not (pos? completed)
      (throw (ex-info "modality entry refused: no completed mass"
                      {:kind :modality-entry-no-completed-mass
                       :distribution flat})))
    (let [conditional {:focused (/ (get flat :focused 0) completed)
                       :related (/ (get flat :related 0) completed)
                       :unrelated (/ (get flat :unrelated 0) completed)
                       :not-observed 1}
          z2 (reduce +' 0 (vals conditional))]
      {:completion {:completed (/ completed z1)
                    :stopped (/ stopped z1)
                    :not-yet-evaluated (/ null z1)}
       :relevance (into {} (map (fn [[k v]] [k (/ v z2)])) conditional)})))

(defn schedule-outcome-count
  "The outcome support of a schedule entry, for the per-step normalization
  divisor (cascade-observation-scoring/g-normalization-declaration): a
  factorised {:completion c1 :relevance c2} entry supports exactly the
  joint endings whose two modality masses are both positive; a flat class
  map supports its keys. The terminal seeds entry supports all five
  endings; the pre-horizon null entry supports one (the null outcome), as
  the flat {:ending/not-yet-evaluated 1} did."
  [entry]
  (if (and (map? entry) (contains? entry :completion) (contains? entry :relevance))
    (count (filter (fn [ending]
                     (let [{:keys [completion relevance]} (project ending)]
                       (and (pos? (get (:completion entry) completion 0))
                            (pos? (get (:relevance entry) relevance 0)))))
                   endings))
    (count entry)))

(defn marginals
  "Project a distribution over the five endings into the two modality
  distributions {:completion q1 :relevance q2}, summing masses per level.
  The scorer reads each modality's marginal. q = q1 x q2 (so Lean
  DarkTower.WarMachine.OutcomeModalities.risk_prod makes the summed terms
  the joint ones) only when q is a point mass or puts all its mass on
  completed endings; a q mixing completed with stopped/null endings is
  correlated across the modalities."
  [class-distribution]
  (reduce (fn [acc [ending p]]
            (let [{:keys [completion relevance]} (project ending)]
              (-> acc
                  (update-in [:completion completion] (fnil +' 0) p)
                  (update-in [:relevance relevance] (fnil +' 0) p))))
          {:completion {} :relevance {}}
          class-distribution))
