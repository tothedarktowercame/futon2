(ns futon2.aif.wm.reviewer-trust
  "LifecycleReviewerTrust at fa75aae1de. One precision for both verdicts.
   No choice reads it and no click changes. The joining unit must fix the
   word-table audit before verdicts and keep its results out of trust learning.
   This learner checks receipt identity within its own stream."
  (:refer-clojure :exclude [update])
  (:require [futon2.aif.generic.likelihood-precision :as engine]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.wm.reviewer-table :as table]))

(def provisional
  "LifecycleReviewerTrust.provisional. Floor, first rate and retention are one."
  {:floor 1 :rate1 1 :omega 1 :muted false})

(defn- refused [reason]
  {:status :refused :reason reason})

(defn- exact? [x]
  (or (integer? x) (ratio? x)))

(defn- positive? [x]
  (and (exact? x) (pos? x)))

(defn- nonnegative? [x]
  (and (exact? x) (<= 0 x)))

(defn- precision-budget? [options]
  (let [delta (:delta options)
        dl (:delta-l options)
        bound (:exponent-bound options)
        epsilon (:epsilon options)]
    (and (nonnegative? delta) (nonnegative? dl)
         (nonnegative? epsilon) (nonnegative? bound)
         (<= delta 1) (<= delta epsilon)
         (<= (*' 4 (+' bound 1) dl) delta))))

(defn- exponent-contained? [box options]
  (let [bound (:exponent-bound options)]
    (and (nonnegative? bound) (<= (-' bound) (:lo box)) (<= (:hi box) bound))))

(defn- settings? [s]
  (and (map? s) (positive? (:floor s)) (positive? (:rate1 s))
       (positive? (:omega s)) (<= (:omega s) 1) (boolean? (:muted s))))

(defn- point [x]
  {:lo x :hi x})

(defn- bounds [x]
  (cond
    (exact? x) (point x)
    (and (map? x) (exact? (:lo x)) (exact? (:hi x)) (<= (:lo x) (:hi x)))
    (select-keys x [:lo :hi])
    :else nil))

(defn- positive-box? [b]
  (and (some? b) (positive? (:lo b))))

(defn- inverse [b]
  {:lo (/ 1 (:hi b)) :hi (/ 1 (:lo b))})

(defn word
  "LifecycleReviewerTrust.word."
  [a]
  {:pre []}
  (case a true :adequate false :inadequate (refused :word)))

(defn reviewer
  "LifecycleReviewerTrust.reviewer as Ak. State and word indices are false, true."
  [c]
  {:pre []}
  (if (table/counts? c)
    [[(table/law c false :inadequate) (table/law c false :adequate)]
     [(table/law c true :inadequate) (table/law c true :adequate)]]
    (refused :counts)))

(defn- tempered-point [p z]
  (cond
    (or (zero? z) (= p 1/2)) (point 1/2)
    (= z 1) (point p)
    :else (let [odds (/ (-' 1 p) p)
                log-box (real/ln-interval 16 odds)]
            (if (:status log-box)
              log-box
              (let [powered (real/exp-of-interval 16 (real/signed-product (point z) log-box))]
                (if (:status powered)
                  powered
                  {:lo (/ 1 (+' 1 (:hi powered))) :hi (/ 1 (+' 1 (:lo powered)))}))))))

(defn tempered
  "LifecycleReviewerTrust.tempered. Binary normalisation via the engine's
   log and exp bounds, within the supplied engine exponent bound.
   The endpoint order follows the sign of the log odds."
  [c z b a options]
  {:pre []}
  (let [box (bounds z)]
    (cond
      (not (table/counts? c)) (refused :counts)
      (nil? box) (refused :precision)
      (not (exponent-contained? box options)) (refused :exponent-bound)
      (not (boolean? b)) (refused :state)
      (not (boolean? a)) (refused :word)
      :else (let [p (table/law c b (word a))
                  rising? (>= p 1/2)
                  l (tempered-point p (if rising? (:lo box) (:hi box)))
                  h (if (= (:lo box) (:hi box))
                      l
                      (tempered-point p (if rising? (:hi box) (:lo box))))]
              (cond
                (:status l) l
                (:status h) h
                :else {:lo (:lo l) :hi (:hi h)})))))

(defn verdict-law
  "LifecycleReviewerTrust.verdictLaw. A missing question has only the no-due outcome."
  [c z last-question bits options]
  {:pre []}
  (cond
    (not (table/counts? c)) (refused :counts)
    (nil? (bounds z)) (refused :precision)
    (nil? last-question) {:none-due (point 1) :adequate (point 0) :inadequate (point 0)}
    (not (or (map? bits) (vector? bits))) (refused :bits)
    :else (let [b (table/state-bit bits last-question)
                yes (tempered c z b true options)
                no (tempered c z b false options)]
            (cond (:status yes) yes
                  (:status no) no
                  :else {:none-due (point 0) :adequate yes :inadequate no}))))

(defn posterior
  "LifecycleReviewerTrust.posterior. Binary Bayes is increasing in the
   true-state likelihood and decreasing in the false-state likelihood."
  [c z p a options]
  {:pre []}
  (if (not (table/chance? p))
    (refused :prior)
    (let [yes (tempered c z true a options)
          no (tempered c z false a options)]
      (cond
        (:status yes) yes
        (:status no) no
        :else (let [x (real/scale-interval p yes)
                    y (real/scale-interval (-' 1 p) no)]
                {:lo (/ (:lo x) (+' (:lo x) (:hi y)))
                 :hi (/ (:hi x) (+' (:hi x) (:lo y)))})))))

(defn observed
  "LifecycleReviewerTrust.observed. One point verdict in false, true order."
  [r]
  {:pre []}
  (if (table/receipt? r)
    (if (= :adequate (get-in r [:judgment :word])) [0 1] [1 0])
    (refused :receipt)))

(defn estimate
  "LifecycleReviewerTrust.estimate. State weights depend on the independent check alone."
  [r]
  {:pre []}
  (if (table/receipt? r)
    [(table/estimate (:result r) false) (table/estimate (:result r) true)]
    (refused :receipt)))

(defn- tick [r]
  [{:rcvK true :vecK (observed r)}])

(defn- engine-initial [c prior]
  {:Ak (reviewer c) :rate0 prior :muted false})

(defn raw-rate
  "LifecycleReviewerTrust.rawRate at a rational precision. Return a
   certified real interval and the engine's tempering certificate."
  [c prior r z options]
  {:pre []}
  (cond
    (not (table/counts? c)) (refused :counts)
    (not (positive? prior)) (refused :rate)
    (not (table/receipt? r)) (refused :receipt)
    (not (exact? z)) (refused :precision)
    (not (map? options)) (refused :options)
    (not (precision-budget? options)) (refused :temper-budget)
    :else (let [initial (engine-initial c prior)
                t (engine/temper-table (:Ak initial) z options)]
            (if (not= :ok (:status t))
              t
              (let [cert {:temper (:certificate t) :Tz (:Az t)}
                    raw (engine/raw-rate initial [(estimate r)] (tick r) cert
                                         (:delta options) (:delta-l options))]
                (if (:status raw)
                  raw
                  {:status :ok :certificate cert
                   :rate {:lo (-' (:rate raw) (:slack raw))
                          :hi (+' (:rate raw) (:slack raw))}}))))))

(defn- seed-pass-at-floor? [s c prior r]
  ;; firstPass, and its symmetric matching-inadequate case via seedRate.
  (and (= 1 (:floor s)) (= c table/seed) (= 1 prior)
       (= (= :adequate (get-in r [:judgment :word])) (= :passing-witness (:result r)))))

(defn- root-box [floor result]
  ;; rawRate is nondecreasing in z: its derivative is a weighted sum of
  ;; variances of log A. Hence z*max(floor,rawRate(z))-1 grows by at least
  ;; floor times the change in z. Use the certified residual to tighten
  ;; the engine's sign bracket at its returned point.
  (let [z (get-in result [:precision :zeta])
        rate (:rate-bound result)
        bracket (:bracket result)
        low (-' (*' z (max floor (get rate 0))) 1)
        high (-' (*' z (max floor (get rate 1))) 1)]
    {:lo (max (get bracket 0) (-' z (/ (max 0 high) floor)))
     :hi (min (get bracket 1) (-' z (/ (min 0 low) floor)))}))

(defn- settle-point [s c prior r options]
  (let [initial (engine-initial c prior)
        masses [(estimate r)]
        tables (tick r)
        inputs {:initial initial :smoothed masses :tables tables :options options}]
    (if (and (seed-pass-at-floor? s c prior r)
             (precision-budget? options) (exponent-contained? (point 1) options))
      {:status :ok :zeta (point 1)
       :certificate (assoc inputs :method :seed-match-at-floor)}
      (let [result (engine/settle initial masses tables s options)]
        (if (not= :ok (:status result))
          result
          {:status :ok :zeta (root-box (:floor s) result)
           :certificate (assoc inputs :settlement result)})))))

(defn settled
  "LifecycleReviewerTrust.settled. The active root decreases with the
   prior rate. Each endpoint carries an engine settlement or the exact
   seed-match witness."
  [s c prior r options]
  {:pre []}
  (let [b (bounds prior)]
    (cond
      (not (settings? s)) (refused :settings)
      (not (table/counts? c)) (refused :counts)
      (not (positive-box? b)) (refused :rate)
      (not (table/receipt? r)) (refused :receipt)
      (not (map? options)) (refused :options)
      :else (let [small (settle-point s c (:lo b) r options)
                  large (if (= (:lo b) (:hi b)) small (settle-point s c (:hi b) r options))]
              (cond
                (not= :ok (:status small)) small
                (not= :ok (:status large)) large
                :else {:status :ok :zeta {:lo (get-in large [:zeta :lo])
                                          :hi (get-in small [:zeta :hi])}
                       :certificates [(:certificate small) (:certificate large)]})))))

(defn- carried [s raw]
  (max (:floor s) (+' (*' (:omega s) raw) (*' (-' 1 (:omega s)) (:rate1 s)))))

(defn- step-active [s c prior r options]
  (let [root (settled s c prior r options)
        z (:zeta root)]
    (cond
      (not= :ok (:status root)) root
      (and (= 1 (:omega s)) (positive-box? z)) (assoc root :rate (inverse z))
      :else
      (let [low (raw-rate c (:lo prior) r (:lo z) options)
            high (raw-rate c (:hi prior) r (:hi z) options)]
        (cond
          (not= :ok (:status low)) low
          (not= :ok (:status high)) high
          :else (assoc (assoc root :rate {:lo (carried s (get-in low [:rate :lo]))
                                         :hi (carried s (get-in high [:rate :hi]))})
                       :raw-certificates [(:certificate low) (:certificate high)]))))))

(defn step
  "LifecycleReviewerTrust.step. Carry the entire rate enclosure, using
   the reciprocal equation directly at retention one."
  [s c prior r options]
  {:pre []}
  (let [b (bounds prior)]
    (cond
      (not (settings? s)) (refused :settings)
      (not (table/counts? c)) (refused :counts)
      (not (positive-box? b)) (refused :rate)
      (not (table/receipt? r)) (refused :receipt)
      (not (map? options)) (refused :options)
      (:muted s) {:status :ok :rate b :certificates []}
      :else (step-active s c b r options))))

(defn precision
  "LifecycleReviewerTrust.precision. Reciprocate the stored rate, or read zero when muted."
  [s rate]
  {:pre []}
  (let [b (bounds rate)]
    (cond
      (not (settings? s)) (refused :settings)
      (not (positive-box? b)) (refused :rate)
      (:muted s) (point 0)
      :else (inverse b))))

(defn- table?
  "LifecycleReviewerTrust.Table. Seen keys are in first-receipt order."
  [t]
  (and (map? t) (positive-box? (bounds (:rate t)))
       (vector? (:seen t)) (every? table/key? (:seen t))))

(defn initial
  "LifecycleReviewerTrust.initial."
  [s]
  {:pre []}
  (if (settings? s)
    {:rate (point (:rate1 s)) :seen []}
    (refused :settings)))

(defn update
  "LifecycleReviewerTrust.update. Deduplicate before settling and save
   certificates with the returned enclosure. A refusal adds no key."
  [s c t r options]
  {:pre []}
  (cond
    (not (settings? s)) (refused :settings)
    (not (table/counts? c)) (refused :counts)
    (not (table? t)) (refused :table)
    (not (table/receipt? r)) (refused :receipt)
    (not (map? options)) (refused :options)
    :else (let [id (table/receipt-id r)]
            (if (table/seen? (:seen t) id)
              t
              (let [result (step s c (:rate t) r options)]
                (if (= :ok (:status result))
                  {:rate (:rate result) :seen (conj (:seen t) id) :last-step result}
                  result))))))

(defn carry
  "LifecycleReviewerTrust.carry. Consume receipts in order. A failed
   receipt identifies its index, its key when readable, and the prefix table."
  [s c t rs options]
  {:pre []}
  (cond
    (not (settings? s)) (refused :settings)
    (not (table/counts? c)) (refused :counts)
    (not (table? t)) (refused :table)
    (not (vector? rs)) (refused :receipts)
    (not (map? options)) (refused :options)
    :else (let [i 0]
            ^{:decreases (-' (count rs) i)}
            (loop [i i acc t]
              (if (= i (count rs))
                acc
                (let [receipt (get rs i)
                      key (get-in receipt [:judgment :id])
                      t1 (update s c acc receipt options)]
                  (if (:status t1)
                    (assoc (assoc (assoc t1 :table acc) :index i)
                           :key (when (table/key? key) key))
                    (recur (inc' i) t1))))))))
