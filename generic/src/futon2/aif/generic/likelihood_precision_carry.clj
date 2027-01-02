(ns futon2.aif.generic.likelihood-precision-carry
  "The precision side of the seam. Count carry remains the engine's own
  operation. Rate rounding has its own switch and never rounds a muted rate."
  (:require [futon2.aif.generic.likelihood-precision :as precision]
            [futon2.aif.generic.run-record :as run-record]))

(defn- verdict [error]
  {:pre [(or (nil? error) (map? error))]}
  {:valid (nil? error) :errors (if error [error] [])})

(defn ^{:spec/lean "DarkTower.AIF.QPrecisionMode"} check-mode [left right]
  {:pre []}
  (verdict
   (cond
     (not= (some? left) (some? right)) {:part :precision_mode}
     (and (some? left) (not (and (map? left) (map? right)))) {:part :precision_shape})))

(defn ^{:spec/lean "DarkTower.AIF.QPrecisionFirst"} check-first [initial precision]
  {:pre []}
  (let [rate0 (:rate0 initial)
        rate1 (:rate1 precision)]
    (verdict
     (cond
       (not (map? initial)) {:part :kind_table_shape}
       (not (map? precision)) {:part :precision_shape}
       (not (and (precision/exact? rate0) (precision/exact? rate1) (= rate0 rate1)))
       {:part :first_rate :recorded rate0 :expected rate1}))))

(defn- scale-of [p]
  {:pre [(int? p) (>= p 0) (< p Integer/MAX_VALUE)]}
  (let [left p]
    ^{:decreases left}
    (loop [left left base 2 scale 1]
      (cond
        (zero? left) scale
        (= left 1) (*' scale base)
        :else (recur (quot left 2) (*' base base)
                     (if (odd? left) (*' scale base) scale))))))

(defn- upward-rate [q p]
  {:pre [(precision/exact? q) (int? p) (>= p 0) (< p Integer/MAX_VALUE)]}
  (if (integer? q)
    q
    (let [scale (scale-of p)
          scaled (*' q scale)]
      (if (integer? scaled)
        q
        (let [n (numerator scaled)
              d (denominator scaled)
              trunc (quot n d)]
          (/ (if (pos? n) (inc' trunc) trunc) scale))))))

(defn- mode-options-error [options]
  {:pre [(map? options)]}
  (let [p (:grid-exponent options)]
    (cond
      (= {:mode :exact} options) nil
      (not= :rounded (:mode options)) {:part :carry_mode}
      (not (and (int? p) (>= p 0) (< p Integer/MAX_VALUE))) {:part :grid_exponent}
      (not (boolean? (:round-rate options))) {:part :round_rate})))

(defn- followed-rate [initial precision options]
  {:pre [(map? initial) (map? precision) (map? options)
         (precision/exact? (:next precision)) (boolean? (:muted initial))]}
  (let [rate (:next precision)]
    (if (and (= :rounded (:mode options)) (:round-rate options) (not (:muted initial)))
      (upward-rate rate (:grid-exponent options))
      rate)))

(defn carry-rate
  "Produce the new initial rate from our saved floored next. A tolerant
  external record below the floor can satisfy QPrecision but is not a
  producer's saved next. Refuse it instead of silently changing the seam."
  [initial precision options]
  {:pre [(map? options)]}
  (let [error (or (when-not (map? initial) {:part :kind_table_shape})
                  (when-not (map? precision) {:part :precision_shape})
                  (mode-options-error options))
        recorded (:next precision)
        muted (:muted initial)
        floor (:floor precision)]
    (cond
      error {:status :refused :errors [error]}
      (not (boolean? muted)) {:status :refused :errors [{:part :muted}]}
      (and muted (not (precision/exact? (:rate0 initial))))
      {:status :refused :errors [{:part :rate0}]}
      (not (precision/exact? recorded)) {:status :refused :errors [{:part :next_rate}]}
      (and muted (not= recorded (:rate0 initial))) {:status :refused :errors [{:part :muted_next}]}
      (and (not muted) (not (and (precision/exact? floor) (pos? floor) (>= recorded floor))))
      {:status :refused :errors [{:part :next_below_floor :recorded recorded :floor floor}]}
      :else {:status :ok :rate0 (followed-rate initial precision options)})))

(def ^:private precision-settings [:rate1 :omega :floor])

(defn- setting-error [left right]
  {:pre [(map? left) (map? right)]}
  (let [field (some (fn [key]
                     (let [value (get left key)]
                       (when-not (and (precision/exact? value) (= value (get right key))) key)))
                   precision-settings)]
    (when field {:part :precision_settings :field field})))

(defn ^{:spec/lean "DarkTower.AIF.QPrecisionFollowsRounded"} check-follows
  "Check the literal exact or rounded precision seam on two bundles,
  each containing :initial and :precision. Counts and record validity
  are separate. Two absent bundles are the fixed mode."
  [left right options]
  {:pre [(map? options)]}
  (let [mode (check-mode left right)
        x (:initial left)
        y (:initial right)
        p (:precision left)
        q (:precision right)]
    (if (not (:valid mode))
      mode
      (verdict
       (cond
         (nil? left) nil
         (not (and (map? x) (map? y) (map? p) (map? q))) {:part :precision_shape}
         :else
         (or (mode-options-error options)
             (when-not (and (boolean? (:muted x)) (= (:muted x) (:muted y)))
               {:part :precision_settings :field :muted})
             (setting-error p q)
             (when-not (and (precision/exact? (:next p)) (precision/exact? (:rate0 y)))
               {:part :followed_rate})
             (let [expected (followed-rate x p options)
                   recorded (:rate0 y)]
               (when-not (= expected recorded)
                 {:part :followed_rate :recorded recorded :expected expected}))))))))

(defn ^{:spec/lean "DarkTower.AIF.checkKinds"} check-kinds
  "Check the ordinary run at epsilon/3 and the one-kind bundle. This is a
  standalone boundary. Neither ordinary checking nor carry dispatches here."
  [record bundle options]
  {:pre [(map? options)]}
  (let [initial (:initial bundle)
        tables (:tables bundle)
        p (:precision bundle)
        counts (:counts bundle)]
    (cond
      (not (map? record)) (verdict {:part :record_shape})
      (not (and (map? bundle) (map? initial) (map? p) (map? counts))) (verdict {:part :kind_bundle})
      :else
      (let [kind (precision/check-trial-kinds record initial tables p (:certificates bundle) options)]
        (if (not (:valid kind))
          (assoc kind :kind-check kind)
          (let [eps (:epsilon options)
                count-check (precision/check-kind-counts record initial tables counts eps)]
            (if (not (:valid count-check))
              (assoc (assoc count-check :kind-check kind) :count-check count-check)
              (let [run (run-record/check-run-at record (/ eps 3) (:delta-l options) (:n options))]
                {:valid (= :valid (:run run)) :errors (:errors run) :run-verdict run
                 :kind-check kind :count-check count-check}))))))))
