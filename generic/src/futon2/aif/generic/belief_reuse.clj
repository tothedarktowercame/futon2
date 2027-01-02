(ns futon2.aif.generic.belief-reuse
  "Producer-only reuse. The checker reads futon2.aif.generic.belief directly."
  (:require [futon2.aif.generic.belief :as belief]))

(def ^:dynamic ^:private *rollouts* nil)

(defn with-rollouts
  "Share prepared matrices and prefixes for the duration of a producer call."
  [model fresh? thunk]
  {:pre [(or (nil? model) (map? model)) (boolean? fresh?) (ifn? thunk)]}
  (if (and (not fresh?) *rollouts* (identical? (:B model) (:B *rollouts*)))
    (thunk)
    (binding [*rollouts* {:B (:B model) :prefixes (volatile! {})
                          :transitions (java.util.IdentityHashMap.)
                          :validated-transitions (java.util.IdentityHashMap.)
                          :projections (java.util.IdentityHashMap.)
                          :novelty (java.util.IdentityHashMap.)}]
      (thunk))))

(defn- prepared [matrix width kind]
  {:pre [(vector? matrix) (integer? width) (>= width 0)
         (contains? #{:transitions :projections} kind)]}
  (let [cache (get *rollouts* kind)
        entry (when cache (.get cache matrix))]
    (if (and entry (= width (:width entry)))
      entry
      (let [result (belief/prepare matrix width)]
        (when cache (.put cache matrix result))
        result))))

(defn- validated-transition? [B-u]
  {:pre [(vector? B-u)]}
  (let [checked (:validated-transitions *rollouts*)]
    (if (and checked (.containsKey checked B-u))
      true
      (let [valid (belief/stochastic? B-u)]
        (when (and checked valid) (.put checked B-u true))
        valid))))

(defn predicted-state [B-u p]
  {:pre [(vector? B-u) (vector? p)
         (belief/distribution? p (count p)) (= (count B-u) (count p))
         (validated-transition? B-u)]}
  (belief/prefix-step B-u p false (prepared B-u (count p) :transitions)))

(defn q-predicted-state [B-u p]
  {:pre [(vector? B-u) (vector? p)]}
  (belief/prefix-step B-u p true (prepared B-u (count p) :transitions)))

(defn novelty-rows [model w]
  {:pre [(map? model) (vector? (:states model)) (vector? (:observations model))
         (vector? (:A model)) (vector? w)]}
  (let [cache (:novelty *rollouts*)
        a (:A model)
        dimensions [(count (:states model)) (count (:observations model))]
        rows (when cache (.get cache a))]
    (if (and rows (identical? w (:w rows)) (= dimensions (:dimensions rows)))
      (:values rows)
      (let [values (belief/novelty-rows model w)]
        (when cache (.put cache a {:w w :dimensions dimensions :values values}))
        values))))

(defn- shared-rollout [model policy n push step prefix law]
  {:pre [(map? model) (vector? (:D model)) (vector? (:B model))
         (vector? policy) (integer? n) (integer? step) (<= 0 step n)
         (ifn? push) (vector? prefix) (vector? law) (some? (:prefixes *rollouts*))]
   :decreases (-' n step)}
  (if (= step n)
    law
    (let [cache (:prefixes *rollouts*)
          move (belief/policy-action policy step)
          next-prefix (conj prefix move)
          key [push (:D model) next-prefix]
          next-law (or (get @cache key)
                       (let [value (push (get (:B model) move) law)]
                         (vswap! cache assoc key value)
                         value))]
      (recur model policy n push (inc' step) next-prefix next-law))))

(defn q-rollout-state [model policy n]
  {:pre [(map? model) (vector? (:D model)) (vector? (:B model))
         (vector? policy) (int? n) (<= 0 n (count policy))
         (belief/valid-prefix? policy (count (:B model)) n 0)]}
  (if (and *rollouts* (identical? (:B model) (:B *rollouts*)))
    (shared-rollout model policy n q-predicted-state 0 [] (:D model))
    (belief/q-rollout-state model policy n)))

(defn rollout-state [model policy n]
  {:pre [(map? model) (vector? policy) (int? n) (>= n 0)]}
  (if (and *rollouts* (identical? (:B model) (:B *rollouts*)))
    (shared-rollout model policy n predicted-state 0 [] (:D model))
    (belief/rollout-state model policy n)))

(defn q-predicted-outcomes [model state-mass]
  {:pre [(map? model) (vector? (:observations model)) (vector? (:A model))
         (vector? state-mass)]}
  (belief/q-predicted-outcomes model state-mass
                               (prepared (:A model) (count (:observations model)) :projections)))

(defn predicted-outcomes
  ([model policy n]
   {:pre [(map? model) (vector? policy) (int? n) (>= n 0)]}
   (predicted-outcomes model (rollout-state model policy n)))
  ([model state-mass]
   {:pre [(map? model) (vector? (:A model)) (vector? (:observations model)) (vector? state-mass)]}
   (belief/project model state-mass
                              (prepared (:A model) (count (:observations model)) :projections))))
