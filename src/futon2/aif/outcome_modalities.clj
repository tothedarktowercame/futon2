(ns futon2.aif.outcome-modalities
  "Q9 two modalities (AUTH-q9-task-choice-factorized-c-2026-12-12):
  the ending -> {completion, relevance} projection.

  Completion C{1} in #{:completed :stopped :not-yet-evaluated}; conditional
  relevance C{2} in #{:focused :related :unrelated}, observed only for
  completed endings (:not-observed otherwise, matching
  DarkTower.WarMachine.OuterFactorizedPreference/project).")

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

