(ns futon2.aif.generic.logcert-reuse
  "Producer-only reuse for exact exponential enclosures and certificates.
  Checkers call futon2.aif.generic.logcert directly."
  (:require [futon2.aif.generic.logcert :as logcert]))

(defn- exact-rational? [value]
  {:pre []}
  (or (integer? value) (ratio? value)))

(def ^:dynamic ^:private *exp-taylor-cache* nil)

(defn ^:no-doc with-exp-taylor-cache
  "Compute one synchronous precision-search cell or point witness with a fresh table."
  [compute]
  {:pre [(ifn? compute)]}
  (binding [*exp-taylor-cache* (volatile! {})]
    (compute)))

(defn- exp-taylor-key [m k p x]
  {:pre []}
  (binding [*print-dup* true *print-readably* true *print-level* nil *print-length* nil]
    (pr-str [m k p x])))

(defn exp-taylor
  "Read or compute a producer's exponential enclosure."
  [m k p x]
  {:pre [(int? m) (pos? m) (int? k) (>= k 0) (int? p) (pos? p)
         (number? x) (exact-rational? x)]
   :post [(map? %)]}
  (if-let [cache *exp-taylor-cache*]
    (let [key (exp-taylor-key m k p x)]
      (if-some [result (get @cache key)]
        result
        (let [result (logcert/exp-taylor m k p x)]
          (vswap! cache assoc key result)
          result)))
    (logcert/exp-taylor m k p x)))

(def ^:dynamic ^:private *certificate-cache* nil)

(defn with-certificate-cache
  "Call ASSEMBLE synchronously with a fresh cache for a single record."
  [assemble]
  {:pre [(ifn? assemble)]}
  (binding [*certificate-cache* (volatile! {})]
    (assemble)))

(defn- print-cache-key [arguments]
  {:pre [(vector? arguments)]}
  (try
    (binding [*print-dup* true *print-readably* true *print-meta* true
              *print-level* nil *print-length* nil *print-namespace-maps* false]
      (apply pr-str arguments))
    (catch IllegalArgumentException _
      ;; An opaque extra option may have no print-dup method. Certify as usual.
      nil)))

(defn- certificate-key
  "Print v and all options without truncation, retaining numeric types.
  A different map print order only costs a cache miss. Include the effective
  option lookups too: a sorted map's comparator does not appear in its print."
  [v options]
  {:pre [(map? options)]}
  (print-cache-key [v options [(:n options) (:fuel options) (:delta-max options)
                               (get options :l-bits 24)]]))

(defn cached-tightening
  "Return the tightened delta for an initial bracket [0, delta], using the
  current record's certificate cache if bound. BISECT computes the delta on
  a miss; callers retain the original certificate fields and request path."
  [fuel n l value delta bisect]
  {:pre [(ifn? bisect)]}
  (if-let [printed (when *certificate-cache* (print-cache-key [n l value delta fuel]))]
    (let [key [:tightening printed]]
      (if-let [entry (find @*certificate-cache* key)]
        (val entry)
        (let [result (bisect)]
          (vswap! *certificate-cache* assoc key result)
          result)))
    (bisect)))

(defn certify-log
  "Read or compute a producer's logarithm certificate."
  [v options]
  {:pre [(number? v) (exact-rational? v) (>= v 0) (map? options)]
   :post [(map? %)]}
  (if-let [key (when *certificate-cache* (certificate-key v options))]
    (if-let [entry (find @*certificate-cache* key)]
      (val entry)
      (let [result (logcert/certify-log v options)]
        (vswap! *certificate-cache* assoc key result)
        result))
    (logcert/certify-log v options)))
