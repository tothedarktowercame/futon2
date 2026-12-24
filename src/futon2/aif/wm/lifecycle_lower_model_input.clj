(ns futon2.aif.wm.lifecycle-lower-model-input
  "A06 / WM-P2: exact count-sourced lower model input for the H=1 lifecycle slice.

  Pure and offline. From explicitly supplied lifecycle count declarations and a
  separately supplied, caller-authoritative handed claim prior b, build the
  exact generic model input for the 4-state (ClaimTruth × Probe) × 12
  joint-observation (Option ObservationValue × CostBucket) × 2-action slice,
  or a typed refusal. Mirrors DarkTower/WarMachine/LifecycleCountSlice.lean
  (aCount, bCount, handedPrior) at pin 934c6822794404e08aad04f1901595f67e1cf626
  against the generic contract of futon2.aif.generic.model.

  A rows are per-state normalizations of instrument×attempt-cost on probed
  truth states, leak on idealised-impossible cells, and the shared return-cost
  row on both not-probed truth states. B is the fixed intended-successor table
  with leak on every wrong successor, normalized exactly — never learned. C is
  the normalized preference row at steps 0..H. The handed D places mass b on
  (holds,not-probed) and 1-b on (fails,not-probed) with zero on probed states;
  distinct raw D counts are retained for learning. E aligns declared one-action
  policy counts to the canonical policy order of the declared action order.
  beta-prior is exact positive; delta-beta is exactly beta-prior/4096. Supports
  come only from the caller's declared order; each must be a complete bijection
  onto its finite domain — no inferred collation or iteration order. Exact
  integers and ratios only; no fallback, default, or rounding.")

(def ^:private truths [:holds :fails])
(def ^:private probes [:probed :not-probed])
(def ^:private observation-values [nil :passing-witness :recorded-mismatch])
(def ^:private cost-buckets [:low :medium :high :over-budget])
(def ^:private slice-actions [:attempt :return-to-operator])

(def ^:private rate-keys
  [:eta-a :eta-c :eta-e :omega-a :omega-c :omega-d :omega-e])

(defn- refuse [reason detail]
  {:status :refused :reason reason :detail detail})

(defn- exact-number? [x]
  ;; Integers and ratios only — matches the generic exact core.
  (or (integer? x) (ratio? x)))

(defn- positive-exact? [x]
  (and (exact-number? x) (pos? x)))

(defn- bijection?
  "The declared order is exactly the finite domain: right size, no
  duplicates, every entry in the domain and covering it."
  [declared domain]
  (and (vector? declared)
       (= (count domain) (count declared))
       (= (set domain) (set declared))))

(defn- first-bad-count
  "First [key value] in entries of TABLE at KEYS that is absent or not a
  positive exact count, else nil. Absence is never defaulted."
  [table keys]
  (first (keep (fn [k]
                 (let [v (get table k ::absent)]
                   (when-not (positive-exact? v)
                     {:key k :value (when-not (= ::absent v) v)})))
               keys)))

(defn- a-count
  "Raw likelihood count for OBSERVATION at STATE per LifecycleCountSlice.aCount."
  [counts [value cost] [truth probe]]
  (let [{:keys [instrument attempt-cost return-cost leak]} counts]
    (case probe
      :probed (if (nil? value)
                leak
                (* (get-in instrument [truth value]) (get attempt-cost cost)))
      :not-probed (if (nil? value)
                    (get return-cost cost)
                    leak))))

(defn- b-count
  "Raw transition count: 1 on the fixed intended successor, leak elsewhere."
  [leak action [truth _probe] next]
  (let [intended [truth (case action
                          :attempt :probed
                          :return-to-operator :not-probed)]]
    (if (= next intended) 1 leak)))

(defn- normalise [xs]
  (let [total (reduce + 0 xs)]
    (mapv (fn [x] (/ x total)) xs)))

(defn lower-model-input
  "Build the exact generic model input from DECLARATIONS, or a typed refusal.

  DECLARATIONS:
  {:counts {:instrument {:holds {:passing-witness c :recorded-mismatch c}
                         :fails  {:passing-witness c :recorded-mismatch c}}
            :attempt-cost {:low c :medium c :high c :over-budget c}
            :return-cost {:low c :medium c :high c :over-budget c}
            :leak c
            :preference {observation -> c}     ; all 12
            :d {state -> c}                    ; raw learning counts, all 4
            :e {policy -> c}}                  ; both one-action policies
   :handed-prior b                             ; exact, 0 <= b <= 1
   :rates {:eta-a .. :eta-c .. :eta-e ..
           :omega-a .. :omega-c .. :omega-d .. :omega-e ..}
   :beta-prior exact-positive
   :order {:states [4] :observations [12] :actions [2]}}
  All counts positive exact; no key may be absent."
  [declarations]
  (let [{:keys [counts handed-prior rates beta-prior order]} declarations
        {:keys [states observations actions]} order]
    (cond
      (not (and (map? declarations) (map? counts) (map? order)))
      (refuse :missing-input {:value declarations})

      (not (bijection? states (for [t truths p probes] [t p])))
      (refuse :invalid-order {:field :states :value states})

      (not (bijection? observations (for [v observation-values c cost-buckets] [v c])))
      (refuse :invalid-order {:field :observations :value observations})

      (not (bijection? actions slice-actions))
      (refuse :invalid-order {:field :actions :value actions})

      (not (and (exact-number? handed-prior)
                (not (neg? handed-prior))
                (<= handed-prior 1)))
      (refuse :invalid-handed-prior {:value handed-prior})

      (not (and (map? rates)
                (every? #(contains? rates %) rate-keys)
                (every? (fn [k] (and (exact-number? (get rates k))
                                     (not (neg? (get rates k)))))
                        [:eta-a :eta-c :eta-e])
                (every? (fn [k] (and (exact-number? (get rates k))
                                     (pos? (get rates k))
                                     (<= (get rates k) 1)))
                        [:omega-a :omega-c :omega-d :omega-e])))
      (refuse :invalid-rates {:value rates})

      (not (positive-exact? beta-prior))
      (refuse :invalid-beta-prior {:value beta-prior})

      :else
      (let [count-table (fn [table keys] (first-bad-count table keys))
            bad (or (first (keep (fn [[t v]]
                                   (let [x (get-in (:instrument counts) [t v])]
                                     (when-not (positive-exact? x)
                                       {:key [t v] :value x})))
                                 (for [t truths v [:passing-witness :recorded-mismatch]] [t v])))
                    (count-table (:attempt-cost counts) cost-buckets)
                    (count-table (:return-cost counts) cost-buckets)
                    (first-bad-count {:leak (:leak counts)} [:leak])
                    (count-table (:preference counts) observations)
                    (count-table (:d counts) states)
                    (count-table (:e counts) (mapv vector actions)))]
        (if bad
          (refuse :unsigned-count bad)
          (let [a-raw (mapv (fn [state]
                              (mapv (fn [obs] (a-count counts obs state))
                                    observations))
                            states)
                b-raw (mapv (fn [action]
                              (mapv (fn [state]
                                      (mapv (fn [next]
                                              (b-count (:leak counts) action state next))
                                            states))
                                    states))
                            actions)
                c-row (normalise (mapv (:preference counts) observations))
                handed (mapv (fn [[truth probe]]
                               (case [truth probe]
                                 [:holds :not-probed] handed-prior
                                 [:fails :not-probed] (- 1 handed-prior)
                                 0))
                             states)]
            {:status :ok
             :input {:states states
                     :observations observations
                     :actions actions
                     :horizon 1
                     :A (mapv normalise a-raw)
                     :B (mapv (fn [table] (mapv normalise table)) b-raw)
                     :C [c-row c-row]
                     :D handed
                     :handed-D handed
                     :E {:policies (mapv vector (range (count actions)))
                         :weights (mapv (:e counts) (mapv vector actions))}
                     :beta-prior beta-prior
                     :delta-beta (/ beta-prior 4096)
                     :preference-extension :repeat-last
                     :counts-source {:a a-raw
                                     :b b-raw
                                     :c (mapv (:preference counts) observations)
                                     :d (mapv (:d counts) states)
                                     :e (mapv (:e counts) (mapv vector actions))}
                     :rates rates}}))))))
