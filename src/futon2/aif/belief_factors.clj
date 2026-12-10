(ns futon2.aif.belief-factors
  "R4 B6: a factorised belief over a co-application candidate's units
  (E-kimi-task-600 design, option (a) decided by claude-11 2026-12-10;
  build requisition E-kimi-task-603).

  Factors are the connected components of the producer->reader graph among
  a candidate's :co-apply units (unit u reads a guard token unit v
  produces), plus one singleton binary factor per R1 benefit-below token
  (selection-canonical-g/benefit-below-token: no pattern consumes, forbids
  or produces it, so its mass is carried unchanged).  This is SPM's own
  grouping move (spm_MDP_VB_X.m:98, a factor is a \"subset of hidden
  states\"; B{f} acts within a factor only, :11-12, :848/:855): states
  whose transitions depend on each other sit in one factor, where the
  co-application kernel is exact.

  Why the product form is exact here: a unit's guard reads only tokens its
  own component produces, deterministic fact tokens (fixed at click, in the
  shared constants) and benefit-below tokens (never written, no guard reads
  them).  So the enabled frontier and the co-apply kernel of a component
  depend only on the component's local state plus the constants, the
  descent relation is contained inside components (descent pairs are graph
  edges), and one push-forward epoch preserves the product measure at any
  theta.  cascade-model-manifest/co-apply-kernel stays the per-component
  transition authority (Lean Proof2.CoApplicationKernel.coApplyKernel);
  this namespace never reimplements the kernel, it scopes it.

  Nothing here is wired into scoring (B6-4/B6-5 are separate pieces)."
  (:require [clojure.set :as set]
            [futon2.aif.cascade-model-manifest :as model]))

;; ---------------------------------------------------------------------
;; B6-1: the factor graph

(defn- produces-of
  "Same field preference as cascade-model-manifest (top-level :produces,
   then :transition :produces): the two spellings must never disagree."
  [pattern]
  (or (:produces pattern) (get-in pattern [:transition :produces]) #{}))

(defn- guard-tokens
  "Every token a pattern's guard reads: present and absent clauses alike
   (a guard on a token's ABSENCE still couples the unit to the token's
   producer), plus the pattern's own produces, which guard-holds? also
   reads (a unit whose produces already hold is disabled), so two units
   that write a common token are coupled."
  [pattern]
  (apply set/union (produces-of pattern)
         (map (fn [clause] (set/union (:present clause) (:absent clause)))
              (get-in pattern [:guard :clauses]))))

(defn- adjacency
  "Undirected neighbour map over UNITS: producer<->reader for every live
   edge, plus both directions of every descent pair (a shared frontier
   computation couples the two units' firing sets even when no token is
   read)."
  [units edges descent]
  (let [pairs (concat (map (fn [{:keys [reader producer]}] [reader producer]) edges)
                      descent)]
    (reduce (fn [adj [a b]]
              (-> adj
                  (update a (fnil conj #{}) b)
                  (update b (fnil conj #{}) a)))
            (zipmap units (repeat #{}))
            pairs)))

(defn- connected-components
  "The connected components of ADJ over UNITS, each a set of units."
  [units adj]
  (loop [remaining (set units) comps []]
    (if-let [u (first remaining)]
      (let [members (loop [todo [u] seen #{}]
                      (if-let [v (peek todo)]
                        (if (contains? seen v)
                          (recur (pop todo) seen)
                          (recur (into (pop todo) (get adj v)) (conj seen v)))
                        seen))]
        (recur (set/difference remaining members) (conj comps members)))
      comps)))

(defn factor-table
  "The factor table of one candidate's co-application structure.

   CO-APPLY is the candidate's :precedence :co-apply map ({:units :descent
   :patterns}).  BENEFIT-TOKENS are the R1 benefit-below tokens in the
   initial belief (one singleton factor each; shared across candidates).

   Returns {:factors [...] :edges [...] :inert-edges [...]
            :component-of {unit factor-id}} where each factor is

     {:id [:component k] | [:benefit pick]
      :kind :component | :benefit
      :units [...]        ;; sorted, components only
      :patterns {...}     ;; unit -> pattern, components only
      :descent [...]      ;; intra-component descent pairs
      :produces #{token}  ;; the factor's scope: tokens its units write,
                          ;; or the single benefit token
      :token t}           ;; benefit factors only

   :edges are the live producer->reader edges ({:reader :producer
   :tokens}); :inert-edges are guard reads of ANOTHER unit's target that no
   unit produces ({:reader :token}) -- the chain token of a chain whose
   earlier pick's patterns never emit it (12-04: the
   find-out-before-building chains read [previous-pick :can-begin], which
   only only-what-can-start-now units produce).  Inert reads create no
   factor coupling: such a token is a constant of the belief.

   Refuses with {:status :missing :kind :guard-reads-benefit-token} when
   some unit's guard reads a benefit token: the benefit factors are carried
   unchanged and a component's kernel is evaluated without them, so the
   product form would no longer be exact."
  [co-apply benefit-tokens]
  (let [{:keys [units descent patterns]} co-apply
        units (vec units)
        benefit (set benefit-tokens)
        reads (into {} (map (fn [u] [u (guard-tokens (patterns u))])) units)
        writes (into {} (map (fn [u] [u (produces-of (patterns u))])) units)
        benefit-reads (vec (for [u units
                                 t (sort-by pr-str (set/intersection (reads u) benefit))]
                             {:reader u :token t}))]
    (if (seq benefit-reads)
      {:status :missing :kind :guard-reads-benefit-token :reads benefit-reads}
      (let [all-produced (apply set/union #{} (vals writes))
            targets (set (map second units))
            edges (vec (for [a units b units
                             :when (not= a b)
                             :let [shared (set/intersection (reads a) (writes b))]
                             :when (seq shared)]
                         {:reader a :producer b :tokens shared}))
            inert (vec (for [u units
                             t (sort-by pr-str (reads u))
                             :when (and (vector? t) (= 2 (count t))
                                        (not= (second u) (first t))
                                        (contains? targets (first t))
                                        (not (contains? all-produced t)))]
                         {:reader u :token t}))
            adj (adjacency units edges descent)
            comps (sort-by (fn [c] (pr-str (sort-by pr-str c)))
                           (connected-components units adj))
            component-factors
            (into []
                  (map-indexed
                   (fn [k members]
                     (let [us (vec (sort-by pr-str members))]
                       {:id [:component k]
                        :kind :component
                        :units us
                        :patterns (into {} (map (fn [u] [u (patterns u)])) us)
                        :descent (vec (filter (fn [[a b]] (and (members a) (members b))) descent))
                        :produces (apply set/union #{} (map writes us))})))
                  comps)
            benefit-factors
            (into []
                  (map (fn [t] {:id [:benefit (first t)]
                                :kind :benefit
                                :token t
                                :units []
                                :patterns {}
                                :descent []
                                :produces #{t}}))
                  (sort-by pr-str benefit))]
        {:factors (into component-factors benefit-factors)
         :edges edges
         :inert-edges inert
         :component-of (into {}
                             (mapcat (fn [f] (map (fn [u] [u (:id f)]) (:units f))))
                             component-factors)}))))

;; ---------------------------------------------------------------------
;; Factored beliefs
;;
;; A factored belief is {:constants #{token} :factors {factor-id
;; {local-state mass}}}.  A local state is the subset of the factor's
;; :produces tokens that holds; the joint state is the constants plus the
;; union of the factors' local states.  Masses are exact rationals.

(defn- refusal-map? [x] (and (map? x) (contains? x :status)))

(defn- project-belief* [table joint]
  (let [scopes (into {} (map (fn [f] [(:id f) (:produces f)])) (:factors table))
        scoped (apply set/union #{} (vals scopes))
        states (keys joint)
        constants (set/difference (first states) scoped)]
    (if-not (every? (fn [s] (= constants (set/difference s scoped))) states)
      {:status :missing :kind :non-product-belief
       :detail :unscoped-tokens-vary-across-support}
      {:constants constants
       :factors (into {}
                      (map (fn [[fid scope]]
                             [fid (reduce (fn [m [s mass]]
                                            (update m (set/intersection s scope)
                                                    (fnil +' 0) mass))
                                          {} joint)]))
                      scopes)})))

(defn project-belief
  "Project a joint belief (map token-set -> mass, as
   cascade-model-manifest/rollout carries) onto TABLE's factors by
   marginalisation.  Tokens outside every factor's scope must be constant
   across the support (they are the deterministic fact tokens); a joint
   belief whose unscoped tokens vary refuses with
   :non-product-belief (such a belief cannot be this product of these
   factors)."
  [table joint]
  (if (refusal-map? table)
    table
    (project-belief* table joint)))

(defn expand-belief
  "The joint belief (map token-set -> mass) a factored belief stands for:
   the constants union each combination of local states, mass the product.
   Exact rationals; the product of the factors' masses."
  [fb]
  (let [{:keys [constants factors]} fb]
    (reduce (fn [joint [_fid marginal]]
              (into {}
                    (for [[s m] joint
                          [local lm] marginal]
                      [(set/union s local) (*' m lm)])))
            {constants 1}
            factors)))

;; ---------------------------------------------------------------------
;; B6-2: the factored push-forward

(defn- component-push-forward
  "One epoch of one component factor's marginal: each local state's mass
   pushed through the co-apply kernel of the component's own units,
   evaluated at the constants union the local state (the component's
   guards read nothing else -- the factor-table construction guarantees
   it).  Kernel refusals propagate."
  [factor constants marginal]
  (let [result
        (reduce
         (fn [acc [local mass]]
           (let [state (set/union constants local)
                 kernel (model/co-apply-kernel (:units factor) (:descent factor)
                                               (:patterns factor) state)]
             (if (refusal-map? kernel)
               (reduced kernel)
               (reduce-kv
                (fn [a s' p]
                  (update a (set/intersection s' (:produces factor))
                          (fnil +' 0) (*' mass p)))
                acc kernel))))
         {} marginal)]
    (if (reduced? result) @result result)))

(defn push-forward
  "One epoch of the factored belief: every component factor transitions on
   its own marginal (synchronously -- every kernel is computed from the
   epoch-start belief); benefit factors are carried unchanged (nothing
   writes the benefit token; selection_canonical_g.clj scoring-context
   comment).  Returns the new factored belief, or the kernel's typed
   refusal map."
  [table fb]
  (let [result
        (if (refusal-map? table)
         (reduced table)
        (reduce
         (fn [fb' f]
           (if (= :benefit (:kind f))
             fb'
             (let [marginal (get-in fb [:factors (:id f)])
                   m' (component-push-forward f (:constants fb) marginal)]
               (if (refusal-map? m')
                 (reduced m')
                 (assoc-in fb' [:factors (:id f)] m')))))
         fb (:factors table)))]
    (if (reduced? result) @result result)))

(defn rollout-beliefs
  "The factored beliefs at taus 0..N: [fb0 (push-forward fb0) ...].
   Stops at a refusal, which is the last entry."
  [table fb n]
  (loop [k 0 fb fb beliefs [fb]]
    (if (= k n)
      beliefs
      (let [fb' (push-forward table fb)]
        (if (refusal-map? fb')
          (conj beliefs fb')
          (recur (inc k) fb' (conj beliefs fb')))))))
