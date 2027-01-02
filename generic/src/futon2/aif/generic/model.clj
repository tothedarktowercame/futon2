(ns futon2.aif.generic.model
  "Finite generic active-inference model values.

  Mirrors GenerativeModel (DarkTower/AIF/TermsRemaining.lean:120),
  ForwardModel (DarkTower/AIF/PolicyRollout.lean:23), likelihood,
  transition and initialBelief (DarkTower/AIF/Terms.lean:112-130), Preference
  and Preference.IsCanonical (Terms.lean:157-165), Habit (Terms.lean:183),
  Trial (DarkTower/AIF/Turn.lean:350), Received
  (DarkTower/AIF/Received.lean:72), and the finite-index view of TrialRecord
  (DarkTower/AIF/RunRecord.lean:386).

  Supports are vectors: their positions are the model's finite indices and
  their values are optional display labels. No War Machine meaning is attached
  to them. C uses the explicit reduction `:preference-extension :repeat-last`:
  rows 0..T are supplied and every later natural-numbered row is row T.
  E carries `{:policies canonical-index-policies :weights habit-weights}`;
  canonical policies are lexicographic action-index sequences of length T.
  With :left-out, E instead names distinct policies in submitted order with
  positive weights. The engine can count omissions but cannot know which
  policies the caller allows. The caller must verify that support.
  Every numeric vector entry is an integer or ratio representing ℚ, embedded
  into the Lean ℝ; position i corresponds to Fin n value i."
  (:require [futon2.aif.generic.likelihood-precision :as lp]
            [futon2.aif.generic.transition-counts :as transitions]))

(defn ^{:spec/lean "DarkTower.AIF.Policy"} enumerate-policies
  "Return every length-HORIZON sequence of action indices in lexicographic
  order (last position varies fastest). Vector positions map to Fin T and
  entries are natural-number representatives of Fin |U|."
  [actions horizon]
  {:pre [(vector? actions) (seq actions) (int? horizon) (>= horizon 0)]
   :post [(vector? %) (every? vector? %)
          (every? (fn [policy] (= horizon (count policy))) %)]
   :decreases horizon}
  (if (zero? horizon)
    [[]]
    (let [prefixes (enumerate-policies actions (dec' horizon))
          width (count actions)
          size (*' (count prefixes) width)]
      (mapv (fn [i]
              (conj (get prefixes (quot i width)) (rem i width)))
            (range size)))))

(defn ^:no-doc policy-suffix [policy t]
  {:pre [(vector? policy) (integer? t) (<= 0 t (count policy))]}
  (mapv (fn [i] (get policy i)) (range t (count policy))))

(defn ^{:spec/lean "DarkTower.AIF.Preference"} preference-at
  "Return C at natural step TAU under the declared :repeat-last reduction."
  [model tau]
  {:pre [(map? model) (int? tau) (>= tau 0)
         (vector? (:C model)) (every? vector? (:C model))]
   :post [(or (nil? %) (vector? %))]}
  (when (and (= :repeat-last (:preference-extension model))
             (integer? tau) (not (neg? tau)) (seq (:C model)))
    (get (:C model) (min tau (dec (count (:C model)))))))

(defn- exact-number? [x]
  ;; Integers and ratios only. clojure.core/rational? also admits decimals (M),
  ;; which has no place in the exact core: decimals enter via the shell.
  (or (integer? x) (ratio? x)))

(defn- nonnegative-number? [x]
  (and (exact-number? x) (not (neg? x))))

(defn- distribution? [xs n]
  (and (vector? xs)
       (= n (count xs))
       (every? nonnegative-number? xs)
       (= 1 (reduce +' 0 xs))))

(defn- first-inexact-vector [field value path]
  (when (vector? value)
    (reduce-kv (fn [found index item]
                 (if found
                   found
                   (if (vector? item)
                     (first-inexact-vector field item (conj path index))
                     (when-not (exact-number? item)
                       {:field field :index (conj path index) :value item}))))
               nil value)))

(defn- first-inexact [{:keys [A B D C E beta-prior novelty]}]
  (or (first-inexact-vector :A A []) (first-inexact-vector :B B [])
      (first-inexact-vector :D D []) (first-inexact-vector :C C [])
      (first-inexact-vector :E (:weights E) [])
      (when-not (exact-number? beta-prior)
        {:field :beta-prior :index [] :value beta-prior})
      (when (some? novelty) (first-inexact-vector :novelty novelty []))))

(defn- matrix? [rows row-count col-count]
  (and (vector? rows)
       (= row-count (count rows))
       (every? #(distribution? % col-count) rows)))

(defn- novelty? [novelty n-observations n-states]
  (and (vector? novelty)
       (= n-observations (count novelty))
       (every? (fn [row]
                 (and (vector? row)
                      (= n-states (count row))
                      (every? nonnegative-number? row)))
               novelty)))

(defn- refuse [reason detail]
  {:status :refused :reason reason :detail detail})

(defn- positive-exact? [x]
  (and (exact-number? x) (pos? x)))

(defn- normalise [xs]
  (let [total (reduce + 0 xs)]
    (mapv (fn [x] (/ x total)) xs)))

(def required-rate-keys
  [:eta-a :eta-c :eta-e :omega-a :omega-c :omega-d :omega-e])

(defn learned-transitions?
  "Raw inputs opt in with any b field. A carried input also declares its mode."
  [input]
  {:pre [(map? input)]}
  (let [counts (:counts input)
        rates (:rates input)]
    (or (= :learned (:carry/b input))
        (and (map? counts) (contains? counts :b))
        (and (map? rates) (or (contains? rates :eta-b) (contains? rates :omega-b))))))

(defn- transition-input-error [input]
  {:pre [(map? input)]}
  (let [counts (:counts input)
        rates (:rates input)
        acts (:actions input)
        states (:states input)]
    (cond
      (not (and (map? counts) (contains? counts :b)
                (map? rates) (contains? rates :eta-b) (contains? rates :omega-b)))
      (refuse :QTransitions/group-required {:fields [:b :eta-b :omega-b]})
      (not (and (vector? acts) (seq acts) (vector? states) (seq states)))
      (refuse :QTransitions/dimensions {:actions acts :states states})
      :else
      (let [tensor (:b counts)
            error (transitions/tensor-error tensor :bBefore_pos (count acts) (count states) true)
            rate-error (transitions/rates-error (:eta-b rates) (:omega-b rates))]
        (cond
          error (refuse :QTransitions/b_pos error)
          rate-error (refuse :QTransitions/rates rate-error)
          (and (contains? input :B) (not= (:B input) (transitions/normalise-b tensor)))
          (refuse :QTransitions/model_B {:field :B}))))))

(defn learned-precision?
  "The likelihood-precision group is explicit. A carried input also names its mode."
  [input]
  {:pre [(map? input)]}
  (or (contains? input :likelihood-precision) (contains? input :carry/precision)))

(defn precision-options? [options]
  {:pre []}
  (and (map? options)
                (= #{:delta :delta-l :exponent-bound :n :epsilon :fuel :bisect-fuel}
                   (set (keys options)))
                (every? nonnegative-number? [(:delta options) (:delta-l options)
                                             (:exponent-bound options) (:epsilon options)])
                (int? (:n options)) (pos? (:n options)) (<= (:n options) Integer/MAX_VALUE)
                (int? (:fuel options)) (>= (:fuel options) 0)
                (int? (:bisect-fuel options)) (>= (:bisect-fuel options) 0)
                (<= (:delta options) 1)
                (<= (*' 5 (:delta options)) (:epsilon options))
                (<= (*' 4 (+' (:exponent-bound options) 1) (:delta-l options))
                    (:delta options))))

(defn- precision-input-error [input]
  {:pre [(map? input)]}
  (let [config (:likelihood-precision input)
        options (:options config)
        rate (:rate0 config)
        first-rate (get config :rate1 rate)
        omega (:omega config)
        floor (:floor config)
        counts (:counts input)
        record-options (:record-options input)]
    (cond
      (learned-transitions? input)
      (refuse :QKinds/no-joint-transition-check {:field :b})
      (not (and (map? counts) (map? (:rates input))))
      (refuse :QKinds/counted-model-required {:field :counts})
      (not (and (map? config)
                (or (not (contains? input :carry/precision)) (= :learned (:carry/precision input)))
                (= (set (keys config))
                   (if (= :learned (:carry/precision input))
                     #{:rate0 :rate1 :floor :omega :muted :options}
                     #{:rate0 :floor :omega :muted :options}))))
      (refuse :QKinds/group-required {:field :likelihood-precision})
      (not (and (positive-exact? rate) (positive-exact? first-rate)))
      (refuse :QKinds/rate {:field :rate0})
      (not (positive-exact? floor)) (refuse :QKinds/floor {:field :floor})
      (not (and (positive-exact? omega) (<= omega 1))) (refuse :QKinds/omega {:field :omega})
      (not (boolean? (:muted config))) (refuse :QKinds/muted {:field :muted})
      (not (precision-options? options))
      (refuse :QKinds/options {:field :options})
      (not (and (map? record-options) (= (:n options) (:n record-options))
                (int? (:fuel record-options)) (>= (:fuel record-options) 0)))
      (refuse :QKinds/record-options {:field :record-options})
      (not (and (vector? (:states input)) (seq (:states input))
                (vector? (:observations input)) (seq (:observations input))
                (vector? (:actions input)) (seq (:actions input))
                (int? (:horizon input)) (>= (:horizon input) 0)
                (vector? (:a counts)) (= (count (:a counts)) (count (:states input)))
                (vector? (:c counts)) (= (count (:c counts)) (count (:observations input)))))
      (refuse :QKinds/dimensions {:field :counts})
      (not (and (vector? (:d counts)) (= (count (:d counts)) (count (:states input)))))
      (refuse :QKinds/dimensions {:field :d})
      (not (every? (fn [row] (and (vector? row) (= (count row) (count (:c counts)))))
                   (:a counts)))
      (refuse :QKinds/dimensions {:field :a}))))

(defn- kind-normalise [row]
  {:pre [(vector? row) (seq row) (every? positive-exact? row)]}
  (let [total (reduce +' 0 row)]
    (mapv (fn [x] (/ x total)) row)))

(defn ^{:spec/lean "DarkTower.AIF.KindCounts.noveltyWhole"} kind-novelty
  "One kind's half inverse-count difference in W's [outcome][state] order."
  [a width]
  {:pre [(vector? a) (integer? width) (pos? width)
         (every? (fn [row] (and (vector? row) (= width (count row))
                               (every? positive-exact? row))) a)]}
  (let [rows {:counts a :totals (mapv (fn [row] (reduce +' 0 row)) a)}]
    (mapv (fn [o]
            (mapv (fn [s]
                    (/ (-' (/ 1 (get-in rows [:counts s o]))
                           (/ 1 (get-in rows [:totals s])))
                       2))
                  (range (count (:counts rows)))))
          (range width))))

(defn- install-precision [model config]
  {:pre [(map? model) (map? config) (positive-exact? (:rate0 config)) (map? (:options config))]}
  (let [a (get-in model [:counts-source :a])
        Ak (:A model)
        rate (:rate0 config)
        zeta (if (:muted config) 0 (/ 1 rate))
        options (:options config)
        result (lp/temper-table Ak zeta options)]
    (if (not= :ok (:status result))
      (assoc result :reason :QKinds/prior)
      (let [initial {:Ak Ak :Az (:Az result) :Ck (first (:C model))
                     :rate0 rate :muted (:muted config) :zeta zeta}
            settings {:rate1 (get config :rate1 rate) :floor (:floor config) :omega (:omega config)}
            prior {:initial initial :settings settings :options options :flatten (:certificate result)}]
        (-> model
            (assoc :A (:Az result))
            (assoc :novelty (kind-novelty a (count (:Ck initial))))
            (assoc :carry/precision :learned)
            (assoc :kind-prior prior)
            (assoc :likelihood-precision (assoc config :rate1 (:rate1 settings))))))))

(declare make-model)

(defn ^{:spec/lean "DarkTower.AIF.QTrialRecord.QCounts"} model-from-counts
  "Derive A, constant C, default D, and E from QWholeCounts before-values.
  A handed D overrides the default prior, not the positive d counts retained
  for QLearn. C is the same normalized c row at every tau=0..H; a caller-supplied
  preference extension may therefore only be :repeat-last. Rates are required
  Makeup fields: eta is nonnegative and omega lies in (0,1]."
  [input]
  {:pre [(map? input)] :post [(map? %) (keyword? (:status %))]}
  (let [counts (:counts input)
        rates (:rates input)
        a (:a counts) c (:c counts) d (:d counts) e (:e counts)
        precision? (learned-precision? input)
        precision-error (when precision? (precision-input-error input))
        learned? (learned-transitions? input)
        b-error (when learned? (transition-input-error input))
        missing-rate (when-not (or precision-error b-error)
                       (first (filterv (fn [key] (not (contains? rates key)))
                                       required-rate-keys)))
        bad-eta (first (filterv (fn [key]
                                  (let [value (get rates key)]
                                    (not (and (exact-number? value) (>= value 0)))))
                                [:eta-a :eta-c :eta-e]))
        bad-omega (first (filterv (fn [key]
                                    (let [value (get rates key)]
                                      (not (and (exact-number? value)
                                                (pos? value) (<= value 1)))))
                                  [:omega-a :omega-c :omega-d :omega-e]))]
    (cond
      precision-error precision-error
      b-error b-error
      (or (not (vector? a)) (not (every? vector? a))
          (not (every? (fn [row] (every? positive-exact? row)) a)))
      (refuse :QCounts/a_pos {:value a})
      (or (not (vector? c)) (not (every? positive-exact? c)))
      (refuse :QCounts/c_pos {:value c})
      (or (not (vector? d)) (not (every? positive-exact? d)))
      (refuse :QCounts/d_pos {:value d})
      (or (not (vector? e)) (not (every? nonnegative-number? e))
          (not (some pos? e)))
      (refuse :QCounts/e_nonneg {:value e})
      (some? missing-rate)
      (refuse :QLearn/rates-required {:missing missing-rate})
      (some? bad-eta)
      (refuse :QLearn/eta_nonneg {:rate bad-eta :value (get rates bad-eta)})
      (some? bad-omega)
      (refuse :QLearn/omega_rate {:rate bad-omega :value (get rates bad-omega)})
      (not (or (nil? (:preference-extension input))
               (= :repeat-last (:preference-extension input))))
      (refuse :QCounts/constant-preference-required
              {:preference-extension (:preference-extension input)})
      :else
      (let [horizon (:horizon input)
            policies (enumerate-policies (:actions input) horizon)
            c-row (if precision? (kind-normalise c) (normalise c))
            derived (assoc input
                           :A (if precision? (mapv kind-normalise a) (mapv normalise a))
                           :C (vec (repeat (inc' horizon) c-row))
                           :D (if precision? (kind-normalise d) (normalise d))
                           :E {:policies policies :weights e}
                           :preference-extension :repeat-last)
            direct (if precision?
                     (dissoc derived :counts :rates :likelihood-precision :carry/precision :novelty)
                     (dissoc derived :counts :rates))
            validated (make-model (if learned?
                                    (assoc (dissoc direct :carry/b)
                                           :B (transitions/normalise-b (:b counts)))
                                    direct))]
        (if (= :refused (:status validated))
          validated
          (let [sourced (assoc (assoc validated :counts-source counts) :rates-source rates)]
            (cond
              learned? (assoc sourced :carry/b :learned)
              precision? (install-precision sourced (:likelihood-precision input))
              :else sourced)))))))

(defn policy-count
  "Size of the complete policy space, without constructing its members."
  [actions horizon]
  (reduce *' 1 (repeat horizon (count actions))))

(defn- valid-short-habit? [actions horizon {:keys [policies weights left-out]}]
  (and (vector? policies) (seq policies)
       (= (count policies) (count (set policies)))
       (every? (fn [policy]
                 (and (vector? policy)
                      (= horizon (count policy))
                      (every? #(and (integer? %) (<= 0 % (dec (count actions)))) policy)))
               policies)
       (vector? weights) (= (count policies) (count weights))
       (every? #(and (exact-number? %) (pos? %)) weights)
       (integer? left-out) (not (neg? left-out))
       (= left-out (- (policy-count actions horizon) (count policies)))))

(defn- validate-model
  [{:keys [states observations actions A B D C E beta-prior horizon novelty
           preference-extension handed-D] :as model}]
  (let [n-states (count states)
        n-observations (count observations)
        n-actions (count actions)
        short? (and (map? E) (contains? E :left-out))
        policy-order (if short? (:policies E) (enumerate-policies actions horizon))
        novelty (or novelty
                    (vec (repeat n-observations
                                 (vec (repeat n-states 0)))))]
    (cond
      (not (and (vector? states) (seq states)
                (vector? observations) (seq observations)
                (vector? actions) (seq actions)))
      (refuse :invalid-support
              {:states states :observations observations :actions actions})

      (not (matrix? A n-states n-observations))
      (refuse :invalid-a {:expected [n-states n-observations] :value A})

      (not (and (vector? B)
                (= n-actions (count B))
                (every? #(matrix? % n-states n-states) B)))
      (refuse :invalid-b {:expected [n-actions n-states n-states] :value B})

      (and (contains? model :handed-D) (not (distribution? handed-D n-states)))
      (refuse :invalid-handed-d {:field :handed-D :expected n-states :value handed-D})

      (not (distribution? D n-states))
      (refuse :invalid-d {:expected n-states :value D})

      (not (and (integer? horizon) (pos? horizon)))
      (refuse :invalid-horizon {:value horizon})

      ;; A trial reads observations 0..T. C is canonical at every one of those
      ;; steps: each row is exactly a distribution, as Preference.IsCanonical.
      (not (and (vector? C)
                (= :repeat-last preference-extension)
                (integer? horizon)
                (= (inc horizon) (count C))
                (every? #(distribution? % n-observations) C)))
      (refuse :invalid-c {:expected [(when (integer? horizon) (inc horizon))
                                     n-observations]
                          :preference-extension preference-extension
                          :value C})

      ;; Habit itself requires nonnegativity. The nonzero condition ensures the
      ;; finite policy prior can be normalized by the engine.
      (not (if short?
             (valid-short-habit? actions horizon E)
             (and (map? E)
                  (= policy-order (:policies E))
                  (= (count policy-order) (count (set (:policies E))))
                  (vector? (:weights E))
                  (= (count policy-order) (count (:weights E)))
                  (every? nonnegative-number? (:weights E))
                  (some pos? (:weights E)))))
      (refuse :invalid-e (if short? {:value E}
                           {:expected-policies policy-order :value E}))

      (not (and (exact-number? beta-prior) (pos? beta-prior)))
      (refuse :invalid-beta-prior {:value beta-prior})

      (not (novelty? novelty n-observations n-states))
      (refuse :invalid-novelty {:expected [n-observations n-states]
                                :value novelty})

      :else
      (assoc (cond-> model (contains? model :handed-D) (assoc :D handed-D))
             :status :ok
             :novelty novelty
             :policy-order policy-order
             :sizes {:states n-states
                     :observations n-observations
                     :actions n-actions
                     :policies (count policy-order)}))))

(defn ^{:spec/lean "DarkTower.AIF.GenerativeModel"} make-model
  "Validate and return MODEL, or a typed refusal. Bad input never throws and
  is never repaired. A, B and novelty use index order from the support vectors;
  E is indexed by the adapter's finite policy vector. Nested vector positions
  correspond to Fin indices; integers and ratios represent ℚ embedded in ℝ."
  [model]
  {:pre [(or (map? model) (vector? model))]
   :post [(map? %) (keyword? (:status %))]}
  (cond
    (not (map? model)) (refuse :invalid-model {:value model})
    (learned-precision? model) (refuse :QKinds/counted-model-required {:field :counts})
    (learned-transitions? model) (refuse :QTransitions/counted-model-required {:field :counts})
    :else
    (if-let [detail (first-inexact model)]
      (if (and (= :E (:field detail)) (map? (:E model)) (contains? (:E model) :left-out))
        (refuse :invalid-e {:value (:E model)})
        (refuse :inexact-number detail))
      (validate-model model))))

(defn soft-likelihood-error
  "Check the state vector independently of a receipt, including during replay."
  [likelihood state-count]
  (let [detail (cond
                 (not (vector? likelihood)) :not-vector
                 (or (empty? likelihood)
                     (and (some? state-count) (not= state-count (count likelihood)))) :length
                 (some nil? likelihood) :missing-entry
                 (not-every? exact-number? likelihood) :inexact-entry
                 (some neg? likelihood) :negative-entry)]
    (when detail
      {:status :refused :reason :invalid-soft-likelihood :detail detail})))

(defn- soft-input-error [{:keys [K xi likelihood]}]
  ;; A point reads a column exactly. For a general vector the checker
  ;; certifies the weighted log, which need not give a rational value.
  (let [active (keep-indexed (fn [omega weight] (when (pos? weight) omega)) xi)
        point (when (and (= 1 (count active)) (= 1 (xi (first active))))
                (first active))]
    (some (fn [s]
            (let [row (K s)]
              (cond
                (and (some #(zero? (row %)) active) (not (zero? (likelihood s))))
                (refuse :soft-weighted-zero {:state s})
                (and (some? point) (not= (likelihood s) (row point)))
                (refuse :soft-point-mismatch {:state s :omega point}))))
          (range (count likelihood)))))

(defn soft-error
  "Validate a soft reading before stepping. The outcome vector :l is for
  learning. The constructor supplies no log certificates."
  [{:keys [K xi likelihood l] :as received} state-count]
  (let [detail (cond
                 (not (and (vector? xi) (every? nonnegative-number? xi)
                           (<= (reduce + 0 xi) 2))) :xi
                 (not (and (vector? K) (vector? likelihood) (= (count K) (count likelihood))
                           (every? #(and (vector? %) (= (count %) (count xi))
                                        (every? nonnegative-number? %)) K))) :kernel
                 (not (and (vector? l) (every? nonnegative-number? l))) :outcome-vector)]
    (or (when-not (and (= :soft (:kind received))
                       (= #{:kind :K :xi :likelihood :l} (set (keys received))))
          (refuse :invalid-soft-likelihood :fields))
        (soft-likelihood-error likelihood state-count)
        (when detail (refuse :invalid-soft-likelihood detail))
        (soft-input-error received))))

(defn ^{:spec/lean "DarkTower.AIF.Received"} received
  "Construct a Received value. :said takes an observation index. The runtime
  extension :soft takes {:K :xi :likelihood :l} (SoftPerception.lean:75).
  :could-not-say and :nothing take no value."
  ([kind] {:pre [(keyword? kind)] :post [(map? %)]} (received kind nil))
  ([kind value]
   {:pre [(keyword? kind)] :post [(map? %)]}
   (cond
     (= kind :said) (if (and (int? value) (>= value 0))
                      {:kind :said :value value}
                      (refuse :invalid-received {:kind kind :value value}))
     (= kind :soft) (if (map? value)
                      (let [entry (assoc value :kind :soft)]
                        (or (soft-error entry nil) entry))
                      (refuse :invalid-soft-likelihood :fields))
     (= kind :could-not-say) {:kind :could-not-say}
     (= kind :nothing) {:kind :nothing}
     :else (refuse :invalid-received {:kind kind :value value}))))

(defn ^{:spec/lean "DarkTower.AIF.Received"} received?
  "Check the plain-data representation. A soft likelihood's length is
  checked against the state count when the model is available."
  [x]
  {:pre [(some? x)] :post [(or (= true %) (= false %))]}
  (and (map? x)
       (cond
         (= (:kind x) :said) (and (= #{:kind :value} (set (keys x)))
                                  (int? (:value x)) (>= (:value x) 0))
         (= (:kind x) :soft) (nil? (soft-error x nil))
         (= (:kind x) :could-not-say) (= #{:kind} (set (keys x)))
         (= (:kind x) :nothing) (= #{:kind} (set (keys x)))
         :else false)))
