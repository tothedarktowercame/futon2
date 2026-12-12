(ns futon2.aif.outcome-modalities
  "Q9 two modalities (AUTH-q9-task-choice-factorized-c-2026-12-12):
  the ending -> {completion, relevance} projection and the authorised seeds.

  Completion C{1} in #{:completed :stopped :not-yet-evaluated}; conditional
  relevance C{2} in #{:focused :related :unrelated}, observed only for
  completed endings (:not-observed otherwise, matching
  DarkTower.WarMachine.OuterFactorizedPreference/project). The seeds are
  derived from the 11-01 kernel's joint over the four terminal endings
  (futon2.aif.factorized-preference-sut/kernel): C{1}'s terminal masses are
  the kernel's completion marginal, C{2} is relevance conditioned on
  completion. The :not-yet-evaluated null mass follows the same named rule
  as 15/100 (cascade-shape-g/terminal-class-preference): the geometric mean
  of the modality's terminal masses, carried to the hundredth."
  (:require [futon2.aif.factorized-preference-sut :as sut]))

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

(defn- null-mass
  "Geometric mean of the terminal masses, carried to the hundredth as an
  exact rational (the 15/100 rule named in
  cascade-shape-g/terminal-class-preference)."
  [& terminal-masses]
  (let [gm (Math/pow (double (reduce * terminal-masses))
                     (/ 1.0 (count terminal-masses)))
        hundredths (Math/round (* 100.0 gm))]
    (/ hundredths 100)))

(defn seeds
  "Derive the two modality seeds from the kernel over CALIBRATION (calls
  futon2.aif.factorized-preference-sut/kernel; never copies its arithmetic).

  Returns {:completion {:completed mc :stopped ms :not-yet-evaluated mn}
           :completion-normalized {...sums to 1...}
           :relevance {:focused rf :related rr :unrelated ru}}
  where mc/ms are the kernel's completion marginal, mn the null-mass rule,
  and the relevance map is the kernel conditioned on completion, so that
  mc * relevance reproduces the kernel's four terminal probabilities exactly."
  [calibration]
  (let [probs (:probabilities (sut/kernel calibration))
        focused (:focused probs)
        related (:related probs)
        unrelated (:unrelated probs)
        stopped (:stop-the-line probs)
        completed (+ focused related unrelated)
        null (null-mass completed stopped)
        z (+ completed stopped null)]
    {:completion {:completed completed
                  :stopped stopped
                  :not-yet-evaluated null}
     :completion-normalized {:completed (/ completed z)
                             :stopped (/ stopped z)
                             :not-yet-evaluated (/ null z)}
     :relevance {:focused (/ focused completed)
                 :related (/ related completed)
                 :unrelated (/ unrelated completed)}}))
