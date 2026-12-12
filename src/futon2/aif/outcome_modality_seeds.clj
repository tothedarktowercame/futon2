(ns futon2.aif.outcome-modality-seeds
  "Q9 two modalities (AUTH-q9-task-choice-factorized-c-2026-12-12): the
  authorised seeds, derived from the 11-01 kernel's joint over the four
  terminal endings (futon2.aif.factorized-preference-sut/kernel): C{1}'s
  terminal masses are the kernel's completion marginal, C{2} is relevance
  conditioned on completion plus the :not-observed null row (see
  futon2.aif.outcome-modalities for the projection and the schedule entry
  shapes; this namespace carries the kernel dependency so the projection
  stays load-cycle-free).

  The :not-yet-evaluated null mass follows the same named rule as 15/100
  (cascade-shape-g/terminal-class-preference): the geometric mean of the
  terminal masses, carried to the hundredth. Per claude-11's ruling
  (kimi-q9-null-ruling-and-build-3.md), the rule is applied over the
  kernel's four JOINT terminal masses (the four classes), as R19 piece 1
  and cascade-shape-g apply it over the joint terminal outcomes -- not per
  modality (the old per-modality GM over {completed, stopped} mixed two
  different Cs and placed null ahead of completed-related)."
  (:require [futon2.aif.factorized-preference-sut :as sut]))

(def authorised-calibration
  "The 11-01 authorised relevance calibration: focused 0, related 1,
  unrelated 2 (receipt 4001, resources/wm/preference-authorizations.edn;
  AUTH-q9-factorized-preference-2026-11-01, extended to the task choice by
  AUTH-q9-task-choice-factorized-c-2026-12-12)."
  {:focused-cost 0 :related-cost 1 :unrelated-cost 2})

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

(defn terminal-joint
  "The normalised flat five-class terminal joint implied by the seeds at
  the authorised calibration: the kernel's four terminal products and the
  null rule's product, carried to one normalising constant (the same
  constant for every outcome, so cost differences are the kernel's)."
  []
  (let [{:keys [completion relevance]} (seeds authorised-calibration)
        joint {:focused (* (get completion :completed) (get relevance :focused))
               :related (* (get completion :completed) (get relevance :related))
               :unrelated (* (get completion :completed) (get relevance :unrelated))
               :stop-the-line (* (get completion :stopped)
                                 (get relevance :not-observed))
               :ending/not-yet-evaluated (* (get completion :not-yet-evaluated)
                                            (get relevance :not-observed))}
        z (reduce +' 0 (vals joint))]
    (into {} (map (fn [[k v]] [k (/ v z)])) joint)))

(defn terminal-preference
  "The terminal schedule entry {:completion c1 :relevance c2}: the
  normalised seeds at the authorised calibration (receipt 4001)."
  []
  (let [{:keys [completion-normalized relevance-normalized]}
        (seeds authorised-calibration)]
    {:completion completion-normalized :relevance relevance-normalized}))
