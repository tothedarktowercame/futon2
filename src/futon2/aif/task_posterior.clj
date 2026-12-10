(ns futon2.aif.task-posterior
  "The task choice's policy posterior, precision, and action rule, as pure
  functions aligned with the Lean modules:

  * `posterior` — DarkTower.WarMachine.PolicyPrecision.precisionWeightedPosterior
    (PolicyPrecision.lean:49) and PolicyPosterior.softmaxWithFPi
    (PolicyPosterior.lean:16): pi = sigma(ln E - F - gamma G) over the
    candidate policies (Parr et al. 2022 B.9; Friston et al. 2017 eq. 2.7),
    with pi_0 = sigma(ln E - gamma G) (Parr B.7) and beta converged to the
    eq. 2.8 fixed point by `futon2.aif.policy-precision/converge-beta`
    (policy_precision.clj:95).  The habit prior is turned ON here via
    `:log-prior-placement :both` (the SPM implementation form,
    spm_MDP_VB_X.m:964): converge-beta's default is `:none`, which drops
    ln E from BOTH distributions, and `:pi` puts it only in pi; B.7 and B.9
    both carry ln E, so `:both` is the placement this namespace passes.

  * `action` — DarkTower.WarMachine.Proof2.ActionAtMachine.machineActionMass
    (:65) / chooseAction (:79), applied at the candidate posterior as in
    ActionAtCandidate.machineActionAtCandidate (:45): Da Costa et al. 2020
    eq. (11) (refs/dacosta2020.txt:685-693),
    u = argmax_u sum_pi delta(u, pi_t) Q(pi).  Each candidate's `:first-task`
    is its pi_t: a cascade and the chain variants that start with it all
    vote for the same first task, and stopping is its own first task.  An
    exact tie at the maximum is a typed abstention {:abstain :tie} (R6);
    Lean's chooseAction instead breaks the tie by taking the FIRST strict
    maximiser in sorted order (pickFirstMax keeps the incumbent unless the
    challenger is strictly greater), which is a deterministic choice where
    this machine refuses to discriminate.  That is the one deliberate
    difference, recorded here.

  F may be ##Inf (a policy ruled out by observed outcomes; its pi is exactly
  0).  A MISSING F is a typed refusal {:kind :missing-f}, never 0: an absent
  accuracy term is not a zero-surprise observation.

  Pure: no state is read or written.  Counts in, distributions out."
  (:require [futon2.aif.policy-precision :as policy-precision]))

(defn- fail!
  [message data]
  (throw (ex-info message data)))

(defn- finite-number?
  [x]
  (and (number? x) (Double/isFinite (double x))))

;;; ---------------------------------------------------------------------------
;;; Candidate validation
;;; ---------------------------------------------------------------------------

(defn- checked-candidates
  "Validate the candidate vector.  Each candidate must carry :id, :first-task,
  a finite :G, a finite :ln-E, and an :F that is a number (##Inf allowed — it
  rules the policy out of pi; Double/isInfinite is detected and the value is
  carried as the underflow sentinel below).  A missing :F key throws
  {:kind :missing-f}: F is the accuracy term of Parr B.4 and its absence is a
  defect of the caller, not a zero surprise."
  [candidates]
  (when-not (and (sequential? candidates) (seq candidates))
    (fail! "candidates must be a non-empty sequential collection"
           {:kind :empty-candidates :value candidates}))
  (mapv (fn [c]
          (when-not (contains? c :F)
            (fail! "candidate is missing :F — an absent accuracy term is not a zero surprise"
                   {:kind :missing-f :candidate-id (:id c) :candidate c}))
          (when-not (number? (:F c))
            (fail! "candidate :F must be a number (##Inf allowed)"
                   {:kind :invalid-f :candidate-id (:id c) :value (:F c)}))
          (when-not (finite-number? (:G c))
            (fail! "candidate :G must be finite"
                   {:kind :invalid-g :candidate-id (:id c) :value (:G c)}))
          (when-not (finite-number? (:ln-E c))
            (fail! "candidate :ln-E must be finite"
                   {:kind :invalid-ln-e :candidate-id (:id c) :value (:ln-E c)}))
          (when (nil? (:id c))
            (fail! "candidate is missing :id" {:kind :missing-id :candidate c}))
          (when (nil? (:first-task c))
            (fail! "candidate is missing :first-task"
                   {:kind :missing-first-task :candidate-id (:id c)}))
          c)
        candidates))

;;; ---------------------------------------------------------------------------
;;; posterior — pi, pi_0, gamma, beta at the eq. 2.7/2.8 fixed point
;;; ---------------------------------------------------------------------------

(def ^:private infinity-sentinel
  "Stand-in for an ##Inf F inside converge-beta, which requires finite
  vectors.  exp(lnE - 1e308 - gamma*G) underflows to exactly 0.0 in IEEE
  doubles (the result is 0 for any exponent below about -745), so the
  candidate's pi is EXACTLY 0 — the same value the true infinite-F limit
  gives — while pi-0, which does not contain F, is untouched."
  1.0e308)

(defn posterior
  "Converge beta from the carried `beta-prior` over `candidates`
  ([{:id .. :first-task .. :G .. :F .. :ln-E ..}]) and return the policy
  posterior with every term recorded per candidate id.

  `opts` is passed through to policy-precision/converge-beta (solver,
  tolerance, brackets, ...).  The makeup's :precision-iterations 16 is the
  SPM fixed gradient count (spm_MDP_VB_X.m:224-245, Ni=16, NOT a convergence
  test) and does not apply to the default :bisect solver, which terminates on
  the eq. 2.7 residual; pass {:solver :gradient :max-iterations 16} explicitly
  to reproduce the SPM scheme.

  Returns {:beta :beta-prior :gamma :pi :pi-0 :terms :solver-result}
  where :pi / :pi-0 are aligned with `candidates` and :terms maps each
  candidate id to {:G :F :ln-E :pi :pi-0}."
  ([candidates beta-prior] (posterior candidates beta-prior {}))
  ([candidates beta-prior opts]
   (let [candidates (checked-candidates candidates)
         _ (when (every? #(Double/isInfinite (double (:F %))) candidates)
             ;; softmax subtracts its maximum, so with every F at the sentinel
             ;; the sentinels cancel and pi would silently come out as pi-0.
             (fail! "every candidate has F = ##Inf: the observed outcome is impossible under every policy"
                    {:kind :observation-impossible-under-every-policy
                     :candidate-ids (mapv :id candidates)}))
         g-values (mapv #(double (:G %)) candidates)
         f-values (mapv (fn [c] (let [f (double (:F c))]
                                  (if (Double/isInfinite f)
                                    infinity-sentinel
                                    f)))
                        candidates)
         ln-e (mapv #(double (:ln-E %)) candidates)
         result (policy-precision/converge-beta
                 beta-prior g-values f-values
                 (merge {:log-priors ln-e :log-prior-placement :both} opts))]
     (when-not (:converged? result)
       (fail! "beta did not converge at the eq. 2.7 fixed point"
              {:kind :beta-not-converged :solver-result result}))
     {:beta (:beta-posterior result)
      :beta-prior (double beta-prior)
      :gamma (:gamma result)
      :pi (:pi result)
      :pi-0 (:pi-0 result)
      :terms (into {}
                   (map (fn [c p p0]
                          [(:id c) {:G (:G c)
                                    :F (:F c)
                                    :ln-E (:ln-E c)
                                    :pi p
                                    :pi-0 p0}])
                        candidates (:pi result) (:pi-0 result)))
      :solver-result (dissoc result :pi :pi-0)})))

;;; ---------------------------------------------------------------------------
;;; action — Da Costa 2020 eq. 11
;;; ---------------------------------------------------------------------------

(defn masses-by-task
  "The Bayesian-model-average mass per action:
  m(u) = sum over candidates whose action (ACTION-OF, default :first-task)
  is u of pi(candidate). Lean machineActionMass (ActionAtMachine.lean:65) is
  the same sum over whichever key names a policy's action at the epoch: the
  first task at click 1, the t-th action at click t of a trial (R14 piece 4,
  task-epoch-choice)."
  ([candidates pi] (masses-by-task candidates pi :first-task))
  ([candidates pi action-of]
   (when-not (= (count candidates) (count pi))
     (fail! "candidates and pi must align"
            {:kind :length-mismatch
             :candidates (count candidates) :pi (count pi)}))
   (reduce (fn [m [c p]]
             (when-not (finite-number? p)
               (fail! "pi entries must be finite"
                      {:kind :invalid-pi :candidate-id (:id c) :value p}))
             (update m (action-of c) (fnil + 0.0) (double p)))
           {}
           (map vector candidates pi))))

(defn action
  "Da Costa et al. 2020 eq. (11): u = argmax over first tasks of the summed
  posterior mass of the candidates whose :first-task it is.

  `pi` is a posterior vector aligned with `candidates` (ordinarily the :pi of
  `posterior`, but the function is pure in its arguments so a test may supply
  masses directly).

  Returns {:task u :mass m(u) :masses {task mass}}.  An EXACT tie at the
  maximum is a typed abstention {:abstain :tie :tasks [...] :masses masses}
  (R6): the averaged mass does not discriminate, so no action is chosen.
  Difference from the Lean: ActionAtMachine.chooseAction/pickFirstMax takes
  the first strict maximiser in sorted order; this machine abstains instead.

  ACTION-OF (default :first-task) names each candidate's action at the
  epoch being chosen (R14 piece 4: the t-th action at click t)."
  ([candidates pi] (action candidates pi :first-task))
  ([candidates pi action-of]
   (let [candidates (checked-candidates candidates)
         masses (masses-by-task candidates pi action-of)
         best (reduce max (vals masses))
         winners (vec (keys (filter (fn [[_ m]] (== best m)) masses)))]
     (if (= 1 (count winners))
       {:task (first winners) :mass best :masses masses}
       {:abstain :tie :tasks winners :mass best :masses masses}))))
