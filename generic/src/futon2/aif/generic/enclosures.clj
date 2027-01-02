(ns futon2.aif.generic.enclosures
  "Independent score enclosures over the checked rollout and belief rows.
  The raw gaps precede the QRolloutValid division by beta."
  (:require [futon2.aif.generic.efe :as efe]
            [futon2.aif.generic.free-energy :as free]
            [futon2.aif.generic.posterior :as posterior]
            [futon2.aif.generic.rollout-record :as rollout]
            [futon2.aif.generic.transcendental :as real]))

(defn- exact? [x]
  {:pre []}
  (or (integer? x) (ratio? x)))

(defn- sum-box [a b]
  {:pre [(map? a) (map? b) (exact? (:lo a)) (exact? (:hi a))
         (exact? (:lo b)) (exact? (:hi b))]}
  {:lo (+' (:lo a) (:lo b)) :hi (+' (:hi a) (:hi b))})

(defn- subtract-box [a b]
  {:pre [(map? a) (map? b) (exact? (:lo a)) (exact? (:hi a))
         (exact? (:lo b)) (exact? (:hi b))]}
  {:lo (-' (:lo a) (:hi b)) :hi (-' (:hi a) (:lo b))})

(defn- residual [part p value point gap box]
  {:pre [(keyword? part) (integer? p) (exact? value) (exact? point) (exact? gap) (map? box)
         (exact? (:lo box)) (exact? (:hi box))]}
  ;; The stored point may be anywhere in the reconstructed interval.
  ;; The farthest endpoint from the log sum bounds its raw discrepancy.
  (let [bound (max (abs (-' (:lo box) point)) (abs (-' (:hi box) point)))]
    {:part part :policy p :measured gap :bound bound
     :valid (<= (:lo box) value (:hi box))}))

(defn- retain [result check]
  {:pre [(map? result) (map? check) (keyword? (:part check))
         (exact? (:measured check)) (exact? (:bound check))]}
  (let [part (:part check)
        old (get-in result [:ratios part])
        larger (or (nil? old)
                   (> (*' (:measured check) (:bound old))
                      (*' (:measured old) (:bound check)))
                   (and (zero? (:bound old)) (pos? (:bound check))))
        ratios (if larger (assoc (:ratios result) part check) (:ratios result))]
    (-> result
        (assoc :ratios ratios)
        (assoc part (max (get result part 0) (:measured check)))
        (assoc :errors (if (:valid check) (:errors result) (conj (:errors result) check))))))

(defn- entropies [model fuel s rows]
  {:pre [(map? model) (vector? (:A model)) (int? fuel) (>= fuel 0)
         (integer? s) (<= 0 s (count (:A model))) (vector? rows)]
   :decreases (-' (count (:A model)) s)}
  (if (= s (count (:A model)))
    rows
    (recur model fuel (inc' s) (conj rows (real/q-entropy fuel (get (:A model) s))))))

(defn- horizon [model fuel t rows paths i risk ambiguity]
  {:pre [(map? model) (vector? (:C model)) (int? fuel) (>= fuel 0)
         (integer? t) (>= t 0) (vector? rows) (map? paths)
         (vector? (:state-rollouts paths)) (vector? (:outcome-rollouts paths))
         (= (count (:state-rollouts paths)) (count (:outcome-rollouts paths)))
         (integer? i) (<= 0 i (count (:state-rollouts paths)))
         (map? risk) (map? ambiguity)]
   :decreases (-' (count (:state-rollouts paths)) i)}
  (if (= i (count (:state-rollouts paths)))
    {:risk risk :ambiguity ambiguity}
    (let [q (get (:outcome-rollouts paths) i)
          states (get (:state-rollouts paths) i)
          c (get (:C model) (+' t i 1))]
      (recur model fuel t rows paths (inc' i)
             (sum-box risk (real/q-kl fuel q c))
             (sum-box ambiguity (efe/ambiguity-with-rows fuel states rows))))))

(defn- likelihood [step s values]
  {:pre [(map? step) (vector? (:A step)) (integer? s) (<= 0 s (count (:A step)))
         (vector? values)]
   :decreases (-' (count (:A step)) s)}
  (if (= s (count (:A step)))
    values
    (recur step (inc' s) (conj values (rollout/likelihood-at step s)))))

(defn- score-boxes [step prepared fuel rows lik policies previous p result]
  {:pre [(map? step) (map? prepared) (int? fuel) (>= fuel 0)
         (vector? rows) (vector? lik) (vector? policies) (vector? previous)
         (integer? p) (<= 0 p (count policies)) (map? result)]
   :decreases (-' (count policies) p)}
  (if (= p (count policies))
    result
    (let [paths (get (:rollouts prepared) p)
          points (get policies p)
          zero {:lo 0 :hi 0}
          weight (get-in step [:E p :value])
          weighted (assoc result :weights (conj (:weights result) weight))]
      (if (nil? paths)
        (recur step prepared fuel rows lik policies previous (inc' p)
               (assoc weighted :fs (conj (:fs result) {:top true})
                       :gs (conj (:gs result) {:top true})))
        (let [boxes (horizon (:model prepared) fuel (:step step) rows paths 0 zero zero)
              risk (:risk boxes)
              ambiguity (:ambiguity boxes)
              novelty (:novelty-point points)
              g (subtract-box (sum-box risk ambiguity) {:lo novelty :hi novelty})
              before (if (zero? (:step step)) zero (get previous p))
              nothing (= :nothing (:received-kind step))
              term (if nothing zero
                       (free/variational-free-energy fuel lik (get (:priorUnder step) p)
                                                      (vec (take (count lik) (get (:belief step) p)))))
              f (sum-box before term)
              checked (-> weighted
                          (retain (residual :risk p (get-in step [:risk p :value])
                                            (:risk-point points) (:risk-gap points) risk))
                          (retain (residual :ambiguity p (get-in step [:ambiguity p :value])
                                            (:ambiguity-point points) (:ambiguity-gap points) ambiguity)))
              ;; QBelief compares this increment with minus log evidence.
              ;; The preceding F cancels, including its rounding error.
              current (if nothing checked
                          (let [increment (-' (get-in step [:F p :value]) (get (:FBefore step) p))
                                point (-' (get (:logEvidence step) p))]
                            (retain checked (residual :free-energy p increment point
                                                      (abs (-' increment point)) term))))]
          (recur step prepared fuel rows lik policies previous (inc' p)
                 (assoc current :fs (conj (:fs result) f) :gs (conj (:gs result) g))))))))

(defn- log-box [fuel mass]
  {:pre [(int? fuel) (>= fuel 0) (map? mass)
         (exact? (:lo mass)) (exact? (:hi mass)) (<= 0 (:lo mass) (:hi mass))]}
  ;; LogCert floors the log midpoint to the 24-bit grid. Monotonicity
  ;; gives the two endpoint logs. Only the lower end needs one grid unit.
  (when (pos? (:lo mass))
    (let [lo (real/ln-interval fuel (:lo mass))
          hi (if (= (:lo mass) (:hi mass)) lo (real/ln-interval fuel (:hi mass)))]
      {:lo (-' (:lo lo) 1/16777216) :hi (:hi hi)})))

(defn- span [limits value box]
  {:pre [(map? limits) (exact? value) (map? box)
         (exact? (:lo box)) (exact? (:hi box))]}
  {:lo (min (:lo box) (get limits :lo (:lo box)))
   :hi (max (:hi box) (get limits :hi (:hi box)))
   :least (min value (get limits :least value))
   :greatest (max value (get limits :greatest value))
   :valid (and (get limits :valid true) (<= (:lo box) value (:hi box)))})

(defn- finish-odds [limits column]
  {:pre [(map? limits) (keyword? column)]}
  ;; QPosterior takes all pairwise differences. Their largest absolute
  ;; value is the range of log mass minus score, bounded by the outer
  ;; endpoints over the same live policies. The shared shift cancels.
  {:part :odds :column column
   :measured (-' (get limits :greatest 0) (get limits :least 0))
   :bound (-' (get limits :hi 0) (get limits :lo 0))
   :valid (get limits :valid true)})

(defn- odds [step fuel scores boxes column p limits]
  {:pre [(map? step) (int? fuel) (>= fuel 0) (map? scores) (vector? boxes)
         (keyword? column) (integer? p) (<= 0 p (count boxes)) (map? limits)
         (exact? (:beta step)) (pos? (:beta step))]
   :decreases (-' (count boxes) p)}
  (if (= p (count boxes))
    (finish-odds limits column)
    (let [mass (get boxes p)
          l (get (get step column) p)
          habit (get (:weights scores) p)]
      (if (or (nil? l) (not (pos? habit)))
        (recur step fuel scores boxes column (inc' p) limits)
        (let [log-mass (log-box fuel mass)
              log-habit (log-box fuel {:lo habit :hi habit})
              g (get (:gs scores) p)
              post? (= :logPosterior column)
              f (if post? (get (:fs scores) p) {:lo 0 :hi 0})
              point (+' (-' l (get (:logE step) p))
                        (if post? (get-in step [:F p :value]) 0)
                        (/ (get (:G step) p) (:beta step)))]
          (if (nil? log-mass)
            {:part :odds :column column :policy p :reason :nonpositive-log-endpoint
             :measured 0 :bound 0 :valid false}
            (let [energy (sum-box f (real/scale-interval (/ 1 (:beta step)) g))
                  interval (sum-box (subtract-box log-mass log-habit) energy)]
              (recur step fuel scores boxes column (inc' p) (span limits point interval)))))))))

(defn ^:no-doc check-step
  "QRolloutValid, QBelief and QPosterior. Rebuild score intervals from the
  checked paths and likelihood. Use the same weight normalization as the
  producer, without selecting its midpoint or trusting a cached interval."
  [step prepared fuel policies previous]
  {:pre [(map? step) (map? prepared) (int? fuel) (>= fuel 0)
         (vector? policies) (vector? previous) (pos? (:beta step))]}
  (let [rows (if (< (:step step) (get-in prepared [:model :horizon]))
               (entropies (:model prepared) fuel 0 []) [])
        lik (if (= :nothing (:received-kind step)) [] (likelihood step 0 []))
        scores (score-boxes step prepared fuel rows lik policies previous 0
                            {:weights [] :fs [] :gs [] :errors [] :ratios {}})
        model {:E {:weights (:weights scores)}}
        beta (:beta step)
        post (posterior/policy-posterior fuel model beta (:fs scores) (:gs scores))
        prior (posterior/policy-prior fuel model beta (:gs scores))
        post-odds (odds step fuel scores (:posterior post) :logPosterior 0 {})
        prior-odds (odds step fuel scores (:posterior prior) :logPrior 0 {})
        result (retain (retain scores post-odds) prior-odds)]
    {:free-energy (get scores :free-energy 0) :fs (:fs scores) :ratios (:ratios result) :errors (:errors result)
     :posterior-odds (:measured post-odds) :prior-odds (:measured prior-odds)}))
