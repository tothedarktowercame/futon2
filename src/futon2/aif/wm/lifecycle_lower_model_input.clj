(ns futon2.aif.wm.lifecycle-lower-model-input
  "A06 / WM-P2 round 2: exact counted lower model input at the stock boundary.

  Pure and offline. From {:declaration .. :authority ..} — a separately
  supplied caller-authoritative expected value (expected ordered supports and
  handed b for the prepared site) and a declaration that must agree with it —
  build the exact stock generic counted input for the H=1, 4-state
  (ClaimTruth × Probe) × 12 joint-observation (Option ObservationValue ×
  CostBucket) × 2-action lifecycle slice, or a typed refusal. Mirrors
  DarkTower/WarMachine/LifecycleCountSlice.lean at pin
  934c6822794404e08aad04f1901595f67e1cf626 against
  futon2.aif.generic.model/model-from-counts and futon2.aif.generic.trial/begin
  at the base Clojure pin.

  The emitted map carries top-level stock :counts {:a :c :d :e} (raw, exact,
  integer-promoted so stock normalisers neither overflow nor round) and
  :rates; the fixed intended-successor B with leak is supplied normalized
  (never a learning field); handed D from b on not-probed truth states is
  separate from retained raw D counts; novelty is the exact count-derived
  W[o,s] = (1/a[o,s] − 1/sum_o a[·,s])/2 in observation×state orientation
  (TrialLearning.lean:191–209), never the zero default. Exact integers and
  ratios only; malformed containers refuse typed at every lookup boundary; no
  fallback, default, or rounding. No declaration authentication, live
  authority, trial step/finish, or generic API change.")

(def ^:private truths [:holds :fails])
(def ^:private probes [:probed :not-probed])
(def ^:private observation-values [nil :passing-witness :recorded-mismatch])
(def ^:private cost-buckets [:low :medium :high :over-budget])
(def ^:private slice-actions [:attempt :return-to-operator])

(def ^:private rate-keys
  [:eta-a :eta-c :eta-e :omega-a :omega-c :omega-d :omega-e])

(defn- refuse [reason detail]
  {:status :refused :reason reason :detail detail})

(defn- kw-map?
  "An ordinary data map with keyword keys; checked before any keyword lookup
  so hostile comparators cannot throw inside destructuring."
  [x]
  (and (map? x) (every? keyword? (keys x))))

(defn- exact-number? [x]
  ;; Integers and ratios only — matches the generic exact core.
  (or (integer? x) (ratio? x)))

(defn- positive-exact? [x]
  (and (exact-number? x) (pos? x)))

(defn- promote
  "Promote integers to BigInt so exact products and sums at the stock
  boundary neither throw nor round. Ratios pass through unchanged."
  [x]
  (if (integer? x) (bigint x) x))

(defn- bijection?
  "The declared order is exactly the finite domain: right size, no
  duplicates, every entry in the domain and covering it."
  [declared domain]
  (and (vector? declared)
       (= (count domain) (count declared))
       (= (set domain) (set declared))))

(defn- keyed-table?
  "A map with no keys outside the expected domain values; checked before any
  value lookup so sorted/hostile maps refuse instead of throwing. Absence is
  diagnosed separately by first-bad-count."
  [table domain]
  (and (map? table)
       (let [domain-set (set domain)]
         (every? #(contains? domain-set %) (keys table)))))

(defn- first-bad-count
  "First entry of KEYS that is absent or not a positive exact count in TABLE
  (already shape-checked), else nil. Absence is never defaulted."
  [table keys]
  (first (keep (fn [k]
                 (let [v (get table k ::absent)]
                   (when-not (positive-exact? v)
                     {:key k :value (when-not (= ::absent v) v)})))
               keys)))

(defn- a-count
  "Raw likelihood count for OBSERVATION at STATE per LifecycleCountSlice.aCount.
  Auto-promoting arithmetic keeps the exact integer domain total."
  [counts [value cost] [truth probe]]
  (let [{:keys [instrument attempt-cost return-cost leak]} counts]
    (case probe
      :probed (if (nil? value)
                leak
                (*' (get-in instrument [truth value]) (get attempt-cost cost)))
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
  (let [total (reduce +' 0 xs)]
    (mapv (fn [x] (/ x total)) xs)))

(defn- novelty-cell
  "Exact count-derived novelty W[o,s] = (1/a[o,s] − 1/sum_o a[·,s])/2."
  [a column-sum]
  (/ (- (/ 1 a) (/ 1 column-sum)) 2))

(defn lower-model-input
  "Build the exact stock counted model input from {:declaration .. :authority ..},
  or a typed refusal.

  :authority is the separately supplied caller-authoritative expected value for
  the prepared site: {:order {:states [4] :observations [12] :actions [2]}
                      :handed-prior b}.
  :declaration must supply vector supports and carries
    {:counts {:instrument {:holds {v c} :fails {v c}}
                                 :attempt-cost {bucket c} :return-cost {bucket c}
                                 :leak c :preference {obs c} :d {state c}
                                 :e {policy c}}
                        :handed-prior b :rates {..7 keys..} :beta-prior exact-positive
                        :order ..}. The declaration's order and handed prior must
  equal the authority's exactly; neither is derived from the other."
  [arg]
  (cond
    (not (and (kw-map? arg)
              (kw-map? (:declaration arg))
              (kw-map? (:authority arg))))
    (refuse :malformed-input {:field :envelope})

    (not (and (kw-map? (:order (:authority arg)))
              (kw-map? (:order (:declaration arg)))))
    (refuse :malformed-input {:field :order})

    :else
    (let [declaration (:declaration arg)
          authority (:authority arg)
          {auth-states :states auth-observations :observations
           auth-actions :actions} (:order authority)
          {:keys [states observations actions]} (:order declaration)
          {:keys [counts handed-prior rates beta-prior]} declaration]
      (cond
        (not (and (bijection? auth-states (for [t truths p probes] [t p]))
                  (bijection? auth-observations
                              (for [v observation-values c cost-buckets] [v c]))
                  (bijection? auth-actions slice-actions)))
        (refuse :invalid-order {:field :authority-order :value (:order authority)})

        ;; Sequential equality does not establish the stock vector shape.
        (not (every? vector? [states observations actions]))
        (refuse :invalid-order {:field :declaration-order :value (:order declaration)})

        (not (= (:order authority) (:order declaration)))
        (refuse :declaration-mismatch {:field :order
                                       :authority (:order authority)
                                       :declaration (:order declaration)})

        (not (and (exact-number? (:handed-prior authority))
                  (not (neg? (:handed-prior authority)))
                  (<= (:handed-prior authority) 1)
                  (exact-number? handed-prior)
                  (not (neg? handed-prior))
                  (<= handed-prior 1)))
        (refuse :invalid-handed-prior {:value handed-prior})

        (not= (:handed-prior authority) handed-prior)
        (refuse :declaration-mismatch {:field :handed-prior
                                       :authority (:handed-prior authority)
                                       :declaration handed-prior})

        (not (kw-map? counts))
        (refuse :malformed-input {:field :counts})

        (not (and (kw-map? (:instrument counts))
                  (kw-map? (:holds (:instrument counts)))
                  (kw-map? (:fails (:instrument counts)))))
        (refuse :malformed-input {:field :instrument})

        (not (and (keyed-table? (:attempt-cost counts) cost-buckets)
                  (keyed-table? (:return-cost counts) cost-buckets)
                  (keyed-table? (:preference counts) observations)
                  (keyed-table? (:d counts) states)
                  (keyed-table? (:e counts) (mapv vector actions))))
        (refuse :malformed-input {:field :count-tables})

        (not (and (kw-map? rates)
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
        (let [bad (or (first (keep (fn [[t v]]
                                     (let [x (get-in counts [:instrument t v])]
                                       (when-not (positive-exact? x)
                                         {:key [t v] :value x})))
                                   (for [t truths v [:passing-witness :recorded-mismatch]]
                                     [t v])))
                      (first-bad-count (:attempt-cost counts) cost-buckets)
                      (first-bad-count (:return-cost counts) cost-buckets)
                      (first-bad-count {:leak (:leak counts)} [:leak])
                      (first-bad-count (:preference counts) observations)
                      (first-bad-count (:d counts) states)
                      (first-bad-count (:e counts) (mapv vector actions)))]
          (if bad
            (refuse :unsigned-count bad)
            (let [a-raw (mapv (fn [state]
                                (mapv (fn [obs] (promote (a-count counts obs state)))
                                      observations))
                              states)
                  b-raw (mapv (fn [action]
                                (mapv (fn [state]
                                        (mapv (fn [next]
                                                (b-count (:leak counts) action state next))
                                              states))
                                      states))
                              actions)
                  column-sums (mapv (fn [s] (reduce +' 0 (nth a-raw s)))
                                    (range (count states)))
                  c-raw (mapv (comp promote (:preference counts)) observations)
                  d-raw (mapv (comp promote (:d counts)) states)
                  e-raw (mapv (comp promote (:e counts)) (mapv vector actions))
                  handed (mapv (fn [[truth probe]]
                                 (case [truth probe]
                                   [:holds :not-probed] handed-prior
                                   [:fails :not-probed] (- 1 handed-prior)
                                   0))
                               states)
                  novelty (mapv (fn [o]
                                  (mapv (fn [s]
                                          (novelty-cell (get-in a-raw [s o])
                                                        (nth column-sums s)))
                                        (range (count states))))
                                (range (count observations)))]
              {:status :ok
               :input {:states states
                       :observations observations
                       :actions actions
                       :horizon 1
                       :B (mapv (fn [table] (mapv normalise table)) b-raw)
                       :beta-prior beta-prior
                       :delta-beta (/ beta-prior 4096)
                       :handed-D handed
                       :novelty novelty
                       :preference-extension :repeat-last
                       :counts {:a a-raw :c c-raw :d d-raw :e e-raw}
                       :rates rates}})))))))
