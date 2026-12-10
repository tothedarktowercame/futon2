(ns futon2.aif.task-epoch-choice
  "R14 piece 4: the task choice at click t >= 2 of an open trial (pure).

  Click 1 is outer-select/policy-posterior-choice (piece 0). At click t of a
  trial (task-trial, :outer/trial; :epoch t, with t - 1 action epochs
  recorded), the rival policies are exactly the trial's pinned :policies,
  none removed for any reason, and

    pi = sigma(ln E - F - gamma G)          (Parr 2022 B.9; Friston 2017 eq. 2.7)
    u_t = argmax_u sum_pi delta(u, pi_t) pi  (Da Costa 2020 eq. 11)

  where pi_t is each policy's t-th action, (nth :actions (dec t)), not its
  first. The terms:

  * F: task-policy-free-energy/trial-free-energy :by-policy, the sum over
    the observed epochs (piece 3); :infinite goes to task-posterior as ##Inf.
    With no observed epoch (every epoch so far a stop or not an
    observation) F is the epoch-1 common term, 0.0 with :f-source
    :trial-epoch-1-common, as piece 0 records it. A policy without F
    otherwise refuses :missing-f.
  * G: re-evaluated at click t over the remaining epochs t..T (SPM
    spm_MDP_VB_X.m:900-925, `for j = t:S`). It is computed by the caller
    (piece 5) and passed in as G-AT-T {policy-id G}; a policy with none
    refuses :g-at-t-absent. The trial's click-1 :G is never used.
  * ln E: the trial's pinned :ln-E (E is updated at trial end, piece 6).
  * beta prior: the trial's :precision :beta-prior. SPM initialises qb once
    per trial (spm_MDP_VB_X.m:433) and iterates toward the fixed point
    relative to that prior (:972-973); task-posterior/posterior's solver
    finds the fixed point from it.
  * beta previous (R14 piece 5d): the beta of the trial's last :choices
    entry, the click t-1 update (SPM carries qb from one time step to the
    next within a trial). It is read from the trial, never from an
    argument; a trial whose last choice is not epoch t-1 refuses
    :beta-previous-absent (no default), and one that already holds epoch
    t's choice refuses :epoch-already-chosen. It is recorded as
    :beta-previous; the fixed point is still solved relative to the beta
    prior (unchanged by this piece).

  ENACTABLE? says which t-th actions can be enacted now (claude-11 ruling
  (i)): the argmax runs over those, and pi and the masses are untouched.
  :stop is always enactable; :stop winning is the empty action for this
  epoch (the trial continues), returned as {:status :chosen :action :stop},
  not as a no-task case. An exact tie abstains as task-posterior/action
  returns it.

  Refusals are ex-info with a typed :kind, as task-posterior's are."
  (:require [futon2.aif.task-policy-free-energy :as policy-f]
            [futon2.aif.task-posterior :as task-posterior]
            [futon2.aif.task-trial :as task-trial]))

(defn- refuse! [kind data]
  (throw (ex-info (str "Epoch choice refused: " (name kind))
                  (merge {:status :refused :kind kind} data))))

(defn- trial-f
  "[{policy-id F} f-source] from the trial's observed epochs."
  [trial]
  (let [{:keys [status by-policy]} (policy-f/trial-free-energy trial)]
    (if (= :no-observed-epoch status)
      [(zipmap (map :id (:policies trial)) (repeat 0.0)) :trial-epoch-1-common]
      [(into {} (map (fn [[id f]] [id (if (= :infinite f) ##Inf (double f))]))
             by-policy)
       :trial-observed-epochs])))

(defn epoch-action
  "Policy P's action at click T-EPOCH (1-based)."
  [p t-epoch]
  (nth (:actions p) (dec t-epoch)))

(defn choose-at-epoch
  "The choice for click t = (:epoch TRIAL) of an open trial, t >= 2.
  G-AT-T: {policy-id G}, G re-evaluated over epochs t..T. ENACTABLE?: a
  predicate on t-th actions. :beta-previous is the beta of the trial's last
  :choices entry (see the ns doc).

  Returns {:status :chosen :action u-or-:stop ...} or {:status :abstained
  :abstain {:abstain :tie :tasks :mass} ...}, with :epoch :candidates
  :terms {id {:G :F :ln-E :pi :pi-0 :epoch-action}} :beta :beta-prior
  :beta-previous :gamma :masses :enactable-actions :eq11 :f-source."
  [trial g-at-t enactable?]
   (when-let [r (task-trial/trial-refusal trial)]
     (refuse! :trial-invalid {:refusal r}))
   (let [{t :epoch T :T :keys [policies precision]} trial]
     (when (= 1 t)
       (refuse! :epoch-1-is-click-1-choice {:epoch t}))
     (when (> t T)
       (refuse! :trial-complete {:epoch t :T T}))
     (let [choices (:choices trial)
           last-epoch (:epoch (peek choices))
           _ (when (= t last-epoch)
               (refuse! :epoch-already-chosen {:epoch t}))
           _ (when-not (= (dec t) last-epoch)
               (refuse! :beta-previous-absent {:epoch t :last-choice-epoch last-epoch}))
           beta-previous (:beta (peek choices))
           beta-prior (:beta-prior precision)
           _ (when-not (number? beta-prior)
               (refuse! :beta-prior-absent {:precision precision}))
           [f-by f-source] (trial-f trial)
           cands (mapv (fn [p]
                         (let [id (:id p)
                               g (get g-at-t id)]
                           (when-not (number? g)
                             (refuse! :g-at-t-absent {:policy id :epoch t}))
                           (when-not (contains? f-by id)
                             (refuse! :missing-f {:policy id :epoch t}))
                           {:id id
                            :first-task (first (:actions p))
                            :epoch-action (epoch-action p t)
                            :G (double g)
                            :F (get f-by id)
                            :ln-E (:ln-E p)}))
                       policies)
           post (task-posterior/posterior cands beta-prior)
           pi (:pi post)
           masses (task-posterior/masses-by-task cands pi :epoch-action)
           enactable (into #{task-trial/stop-action} (filter enactable?)
                           (distinct (map :epoch-action cands)))
           pairs (filterv (fn [[c _]] (contains? enactable (:epoch-action c)))
                          (map vector cands pi))
           eq11 (task-posterior/action (mapv first pairs) (mapv second pairs) :epoch-action)
           base {:rule :da-costa-2020-eq-11-at-epoch
                 :epoch t
                 :candidates (mapv #(select-keys % [:id :first-task :epoch-action]) cands)
                 :terms (into {} (map (fn [c] [(:id c) (assoc (get (:terms post) (:id c))
                                                              :epoch-action (:epoch-action c))]))
                              cands)
                 :beta (:beta post)
                 :beta-prior (:beta-prior post)
                 :beta-previous beta-previous
                 :gamma (:gamma post)
                 :solver (select-keys (:solver-result post)
                                      [:solver :converged? :bracketed? :iterations])
                 :masses masses
                 :enactable-actions (vec (sort-by pr-str enactable))
                 :eq11 eq11
                 :f-source f-source
                 :g-source :g-at-t-argument
                 :e-source :trial-pinned}]
       (if (:abstain eq11)
         (assoc base :status :abstained
                :abstain (select-keys eq11 [:abstain :tasks :mass]))
         (assoc base :status :chosen :action (:task eq11))))))

(defn choice-entry
  "The trial's :choices entry for CHOICE, a :chosen choose-at-epoch result:
  {:epoch :beta :gamma :masses :action :G-at-t}. Refuses :choice-not-chosen
  for an abstained choice (nothing is enacted, so no choice is recorded)."
  [choice]
  (when-not (= :chosen (:status choice))
    (refuse! :choice-not-chosen {:status (:status choice) :epoch (:epoch choice)}))
  {:epoch (:epoch choice)
   :beta (:beta choice)
   :gamma (:gamma choice)
   :masses (:masses choice)
   :action (:action choice)
   :G-at-t (into {} (map (fn [[id term]] [id (:G term)])) (:terms choice))})

(defn record-choice
  "TRIAL with CHOICE's entry appended to :choices. Refuses :trial-invalid
  when the result is not a valid trial (task-trial/trial-refusal). Not
  called on the live path yet."
  [trial choice]
  (let [tr (update trial :choices conj (choice-entry choice))]
    (when-let [r (task-trial/trial-refusal tr)]
      (refuse! :trial-invalid {:refusal r}))
    tr))
