(ns futon2.aif.generic.shell.convert
  "Boundary conversion from user numeric syntax to the exact rational core.

  This is deliberately a shell namespace: it may inspect IEEE representations
  and parse decimal text. It never normalises a row and never calls make-model."
  (:require [clojure.string :as str]))

(defn- ten-power [n]
  (reduce (fn [value _] (*' value 10N)) 1N (vec (range n))))

(defn- bigdecimal->ratio [value]
  (let [unscaled (bigint (.unscaledValue ^java.math.BigDecimal value))
        scale (.scale ^java.math.BigDecimal value)]
    (if (neg? scale)
      (* unscaled (ten-power (- scale)))
      (/ unscaled (ten-power scale)))))

(defn decimal-string->ratio
  "Parse an unpadded plain decimal or ratio literal by its written meaning."
  [lexeme]
  {:pre [(string? lexeme)] :post [(map? %)]}
  (cond
    (re-matches #"-?\d+/\d+" lexeme)
    (let [[numerator denominator] (str/split lexeme #"/")
          n (bigint numerator)
          d (bigint denominator)]
      (if (zero? d)
        {:status :refused :reason :unparseable-number :lexeme lexeme}
        (let [ratio (/ n d)]
          {:status :ok :value ratio
           :receipt {:lexeme lexeme :ratio ratio :method :ratio-literal}})))

    (re-matches #"-?\d+(\.\d+)?" lexeme)
    (let [negative? (str/starts-with? lexeme "-")
          unsigned (if negative? (subs lexeme 1) lexeme)
          pieces (str/split unsigned #"\." -1)
          whole (get pieces 0)
          fraction (get pieces 1 "")
          numerator (bigint (str (if negative? "-" "") whole fraction))
          ratio (/ numerator (ten-power (count fraction)))]
      {:status :ok :value ratio
       :receipt {:lexeme lexeme :ratio ratio :method :decimal-literal}})

    :else
    {:status :refused :reason :unparseable-number :lexeme lexeme}))

(defn- ieee-bits [x]
  (format "%016x" (Double/doubleToRawLongBits x)))

(defn double->ratio
  "Convert a finite IEEE value under an explicit semantic policy."
  [policy x]
  {:pre [(or (nil? policy) (keyword? policy)) (double? x)] :post [(map? %)]}
  (cond
    (not (or (= policy :exact-binary) (= policy :shortest-decimal)))
    {:status :refused :reason :conversion-policy-required :policy policy}

    (or (Double/isNaN x) (Double/isInfinite x))
    {:status :refused :reason :non-finite :policy policy}

    :else
    (let [rendered (Double/toString x)
          ratio (if (= policy :exact-binary)
                  (bigdecimal->ratio (java.math.BigDecimal. x))
                  (bigdecimal->ratio (java.math.BigDecimal. rendered)))]
      {:status :ok :value ratio
       :receipt {:ieee-bits (ieee-bits x) :rendered rendered
                 :ratio ratio :method policy}})))

(defn- exact-core-number? [value]
  (or (integer? value) (ratio? value)))

(defn- convert-leaf [policy path value]
  (cond
    (string? value)
    (let [result (decimal-string->ratio value)]
      (if (= :ok (:status result))
        {:status :ok :value (:value result) :receipts {path (:receipt result)}}
        (assoc result :path path)))

    (double? value)
    (if (= policy :strings)
      {:status :refused :reason :conversion-policy-required :path path :policy policy}
      (let [result (double->ratio policy value)]
        (if (= :ok (:status result))
          {:status :ok :value (:value result) :receipts {path (:receipt result)}}
          (assoc result :path path))))

    (exact-core-number? value)
    {:status :ok :value value :receipts {}}

    :else
    {:status :refused :reason :unparseable-number :path path :value value}))

(defn- convert-value [policy path value]
  (if (vector? value)
    (reduce-kv
     (fn [state index item]
       (if (= :refused (:status state))
         (reduced state)
         (let [converted (convert-value policy (conj path index) item)]
           (if (= :refused (:status converted))
             (reduced converted)
             {:status :ok
              :value (conj (:value state) (:value converted))
              :receipts (merge (:receipts state) (:receipts converted))}))))
     {:status :ok :value [] :receipts {}} value)
    (convert-leaf policy path value)))

(defn- convert-field [state policy path]
  (if (= :refused (:status state))
    state
    (let [converted (convert-value policy path (get-in (:model state) path))]
      (if (= :refused (:status converted))
        converted
        {:status :ok
         :model (assoc-in (:model state) path (:value converted))
         :receipts (merge (:receipts state) (:receipts converted))}))))

(defn convert-model
  "Convert only numeric model fields. Receipt keys are [field & index] paths.
  The result is not normalised or admitted; pass :model to make-model next."
  [policy model]
  {:pre [(or (nil? policy) (keyword? policy)) (map? model)] :post [(map? %)]}
  (if-not (or (= policy :strings) (= policy :exact-binary)
              (= policy :shortest-decimal))
    {:status :refused :reason :conversion-policy-required :policy policy}
    (let [paths (cond-> [[:A] [:B] [:C] [:D] [:E :weights] [:beta-prior]]
                  (contains? model :novelty) (conj [:novelty]))]
      (reduce (fn [state path] (convert-field state policy path))
              {:status :ok :model model :receipts {}} paths))))
