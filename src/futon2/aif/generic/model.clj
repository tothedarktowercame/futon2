(ns futon2.aif.generic.model
  "Finite generic active-inference model values.

  Mirrors GenerativeModel (DarkTower/AIF/TermsRemaining.lean:120),
  ForwardModel (DarkTower/WarMachine/PolicyRollout.lean:23), likelihood,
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
  canonical policies are lexicographic action-index sequences of length T."
  )

(def numeric-tolerance
  "Runtime admission tolerance for distribution sums. This is weaker than
  Lean's exact equality and does not by itself prove Preference.IsCanonical.
  Entries themselves must be finite and nonnegative."
  1.0e-9)

(defn enumerate-policies
  "Return every length-HORIZON sequence of action indices in lexicographic
  order (last position varies fastest), i.e. the finite Policy U T order."
  [actions horizon]
  (when (and (vector? actions) (seq actions) (integer? horizon) (not (neg? horizon)))
    (let [indices (vec (range (count actions)))]
      (letfn [(enumerate [n]
                (if (zero? n)
                  [[]]
                  (for [prefix (enumerate (dec n))
                        index indices]
                    (conj (vec prefix) index))))]
        (vec (enumerate horizon))))))

(defn preference-at
  "Return C at natural step TAU under the declared :repeat-last reduction."
  [model tau]
  (when (and (= :repeat-last (:preference-extension model))
             (integer? tau) (not (neg? tau)) (seq (:C model)))
    (get (:C model) (min tau (dec (count (:C model)))))))

(defn- finite-number? [x]
  (and (number? x)
       (let [d (double x)]
         (and (not (Double/isNaN d))
              (not (Double/isInfinite d))))))

(defn- nonnegative-number? [x]
  (and (finite-number? x) (not (neg? x))))

(defn- distribution? [xs n]
  (and (vector? xs)
       (= n (count xs))
       (every? nonnegative-number? xs)
       (<= (Math/abs (- (double (reduce + 0 xs)) 1.0)) numeric-tolerance)))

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

(defn- validate-model
  [{:keys [states observations actions A B D C E beta-prior horizon novelty
           preference-extension] :as model}]
  (let [n-states (count states)
        n-observations (count observations)
        n-actions (count actions)
        policy-order (enumerate-policies actions horizon)
        novelty (or novelty
                    (vec (repeat n-observations
                                 (vec (repeat n-states 0.0)))))]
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
      (not (and (map? E)
                (= policy-order (:policies E))
                (= (count policy-order) (count (set (:policies E))))
                (vector? (:weights E))
                (= (count policy-order) (count (:weights E)))
                (every? nonnegative-number? (:weights E))
                (some pos? (:weights E))))
      (refuse :invalid-e {:expected-policies policy-order
                          :value E})

      (not (and (finite-number? beta-prior) (pos? beta-prior)))
      (refuse :invalid-beta-prior {:value beta-prior})

      (not (novelty? novelty n-observations n-states))
      (refuse :invalid-novelty {:expected [n-observations n-states]
                                :value novelty})

      :else
      (assoc model
             :status :ok
             :novelty novelty
             :policy-order policy-order
             :sizes {:states n-states
                     :observations n-observations
                     :actions n-actions
                     :policies (count policy-order)}))))

(defn- normalise-row [row]
  (let [total (reduce + 0 row)]
    (mapv #(/ % total) row)))

(declare make-model)

(defn normalised-model
  "Return an admitted model with A, B, D and every supplied C row divided by
  its sum exactly once. Returns the model's typed refusal when it is not
  admitted. Later Clojure/Lean correspondence must use this value or refuse;
  admission tolerance alone is not an exact-equality proof."
  [input]
  (let [admitted (if (= :ok (:status input)) input (make-model input))]
    (cond
      (= :refused (:status admitted))
      admitted

      (:normalised? admitted)
      admitted

      :else
      (-> admitted
          (update :A #(mapv normalise-row %))
          (update :B #(mapv (fn [action] (mapv normalise-row action)) %))
          (update :D normalise-row)
          (update :C #(mapv normalise-row %))
          (assoc :normalised? true)))))

(defn make-model
  "Validate and return MODEL, or a typed refusal. Bad input never throws and
  is never repaired. A, B and novelty use index order from the support vectors;
  E is indexed by the adapter's finite policy vector."
  [model]
  (try
    (if (map? model)
      (validate-model model)
      (refuse :invalid-model {:value model}))
    (catch Throwable t
      (refuse :invalid-model
              {:class (.getName (class t)) :message (.getMessage t)}))))

(defn received
  "Construct a Received value. KIND is :said, :could-not-say, or :nothing.
  :said requires a supplied observation VALUE."
  ([kind] (received kind nil))
  ([kind value]
   (case kind
     :said (if (some? value)
             {:kind :said :value value}
             (refuse :invalid-received {:kind kind :value value}))
     :could-not-say {:kind :could-not-say}
     :nothing {:kind :nothing}
     (refuse :invalid-received {:kind kind :value value}))))

(defn received?
  "True exactly for the three plain-data Received representations."
  [x]
  (and (map? x)
       (case (:kind x)
         :said (and (= #{:kind :value} (set (keys x))) (some? (:value x)))
         :could-not-say (= #{:kind} (set (keys x)))
         :nothing (= #{:kind} (set (keys x)))
         false)))
