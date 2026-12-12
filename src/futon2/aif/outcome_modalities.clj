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
  of the terminal masses, carried to the hundredth. Per claude-11's ruling
  (kimi-q9-null-ruling-and-build-3.md), the rule is applied over the
  kernel's four JOINT terminal masses (the four classes), as R19 piece 1 and
  cascade-shape-g apply it over the joint terminal outcomes -- not per
  modality (the old per-modality GM over {completed, stopped} mixed two
  different Cs and placed null ahead of completed-related).

  C{2} also has a fourth level, :not-observed, emitted whenever completion
  is :stopped or :not-yet-evaluated (SPM: every modality emits every epoch;
  an uninformative epoch is a null row with its own preference). Its
  unnormalised mass equals the total of the three completed rows, so every
  terminal product is proportional to the kernel's joint mass with one
  constant, and null's product is proportional to the GM rule value with
  the same constant. Cost order (cheap -> expensive): focused, related,
  null, unrelated, stopped -- the makeup's 55/35/5/5/15 order carried over."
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
  cascade-shape-g/terminal-class-preference). The rule is over the JOINT
  terminal outcomes: called with the kernel's four terminal joint masses
  (focused, related, unrelated, stop-the-line), not with a modality's
  marginal."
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
           :relevance {:focused rf :related rr :unrelated ru
                       :not-observed rn}
           :relevance-normalized {...sums to 1...}}
  where mc/ms are the kernel's completion marginal, mn the null-mass rule
  over the kernel's four joint terminal masses, and the relevance map is
  the kernel conditioned on completion plus a :not-observed row whose mass
  equals the completed total (rf+rr+ru), so that the product of the raw
  C{1} and C{2} masses reproduces the kernel's four terminal probabilities
  exactly and null's product equals the GM rule value with the same
  constant (1)."
  [calibration]
  (let [probs (:probabilities (sut/kernel calibration))
        focused (:focused probs)
        related (:related probs)
        unrelated (:unrelated probs)
        stopped (:stop-the-line probs)
        completed (+ focused related unrelated)
        null (null-mass focused related unrelated stopped)
        z (+ completed stopped null)
        relevance {:focused (/ focused completed)
                   :related (/ related completed)
                   :unrelated (/ unrelated completed)
                   :not-observed 1}
        zr (reduce + (vals relevance))]
    {:completion {:completed completed
                  :stopped stopped
                  :not-yet-evaluated null}
     :completion-normalized {:completed (/ completed z)
                             :stopped (/ stopped z)
                             :not-yet-evaluated (/ null z)}
     :relevance relevance
     :relevance-normalized (into {} (map (fn [[k v]] [k (/ v zr)]))
                                 relevance)}))
