(ns futon2.aif.wm.lifecycle-hole-fit-lines
  "Evaluate parsed Fit lines against the current UTF-8 bytes and their P1 table.

  DarkTower.AIF.Context holds and cites the resolved facts. DoubleSquare
  ifHolds, howeverHolds and becauseHolds are the respective span sets.
  The Statement line is the singleton wantOf and thenYields. JointFit
  requires nonempty HOWEVER and the supplied tension, ground and result
  judgments. HoleFit requires all three inputs held, THEN equal to want,
  and want not already held. LifecycleHoleContext.contextOf and held add
  the wants of in-scope Filled rows to the stated facts.

  Under claude-75's reading, confirmed by claude-67 (2026-12-29), stated is the union of
  uniquely resolved citations across the file, including negative judgments
  and same-seat records. Only exact current byte ranges identify facts.
  Spoilers and inEffect come from provisional settings."
  (:require [futon2.aif.wm.hole-fit :as fit]
            [futon2.aif.wm.lifecycle-hole-context :as context]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional])
  (:import [java.nio.charset StandardCharsets]
           [java.security MessageDigest]
           [java.util Arrays HexFormat]))

(defn resolve-span
  "DarkTower.AIF.Context: the fact a citation names. Find the only current
  run with the recorded length and SHA-256. The old offset carries no
  information about the current position."
  [^bytes bytes {:keys [start end sha256]}]
  (let [length (- end start)
        size (alength bytes)]
    (when (<= length size)
      (let [length (int length)
            limit (- size length)
            digest (MessageDigest/getInstance "SHA-256")
            target (.parseHex (HexFormat/of) ^String sha256)
            offset 0]
        ^{:decreases (-' (inc' limit) offset)}
        (loop [offset offset found nil]
          (if (> offset limit)
            found
            (do
              (.update digest bytes (int offset) length)
              (if (Arrays/equals target (.digest digest))
                (when-not found
                  (recur (inc offset) [offset (+ offset length)]))
                (recur (inc offset) found)))))))))

(defn statement-span
  "LifecycleHoleContext.contextOf: the want of a P1 row. Return the current
  UTF-8 byte range of the Statement payload in the row."
  [^bytes bytes row]
  ;; P1 validates the single Statement line and bounds the search to this
  ;; block. The line's terminating newline is outside the fact.
  (let [{:keys [start-byte end-byte]} (:span row)
        block (String. bytes (int start-byte) (int (-' end-byte start-byte)) StandardCharsets/UTF_8)
        matcher (re-matcher #"(?m)^Statement: ([^\r\n]+)" block)]
    ;; The fact is the text after the label (claude-67, 2026-12-29): the
    ;; label and the newline are outside it. The Fit writer must agree.
    (when (.find matcher)
      (let [start (+ start-byte (alength (.getBytes (subs block 0 (.start matcher 1)) StandardCharsets/UTF_8)))]
        [start (+ start (alength (.getBytes (.group matcher 1) StandardCharsets/UTF_8)))]))))

(defn- overlaps?
  "DarkTower.AIF.Context: two byte ranges share a byte."
  [span want]
  (and (< (get span 0) (get want 1)) (< (get want 0) (get span 1))))

(defn- corner-citations
  "Append a citation for each span of one corner, in the corner's order."
  [result corner spans]
  (let [pending (seq spans)]
    ^{:decreases (count pending)}
    (loop [pending pending result result]
      (if (nil? pending)
        result
        (recur (next pending) (conj result {:corner corner :span (first pending)}))))))

(defn citations
  "DoubleSquare ifHolds, howeverHolds and becauseHolds: the line's cited
  spans, IF before HOWEVER before BECAUSE, as a list."
  [line]
  (let [fields (:fields line)
        cited (corner-citations
               (corner-citations
                (corner-citations [] :if (get fields :if))
                :however (get fields :however))
               :because (get fields :because))]
    (into () (rseq cited))))

(defn- not-fit [reason]
  {:status :not-fit :reason reason})

(defn- stated-pairs
  "LifecycleHoleContext.contextOf, stated: each resolving citation of each
  line, with its citation text, in line and citation order."
  [fits resolve]
  (let [pending (seq fits)]
    ^{:decreases (count pending)}
    (loop [pending pending result []]
      (if (nil? pending)
        result
        (let [entry (first pending)
              spans (seq (citations entry))
              result ^{:decreases (count spans)}
              (loop [spans spans result result]
                (if (nil? spans)
                  result
                  (let [span (:span (first spans))
                        fact (resolve span)]
                    (recur (next spans)
                           (if fact
                             (conj result
                                   [fact (str (:path entry) ":" (get-in entry [:fields :pin :content-sha256])
                                              ":" (:start span) "-" (:end span))])
                             result)))))]
          (recur (next pending) result))))))

(defn- filled-pairs
  "LifecycleHoleContext.contextOf: the want of each Filled row, with its id."
  [result rows bytes]
  (let [pending (seq rows)]
    ^{:decreases (count pending)}
    (loop [pending pending result result]
      (if (nil? pending)
        result
        (let [row (first pending)]
          (recur (next pending)
                 (if (context/filled? row)
                   (conj result [(statement-span bytes row) (:id row)])
                   result)))))))

(defn context-of
  "LifecycleHoleContext.contextOf. Whole-file K25 context. Supply the P1
  rows, current bytes, all parsed Fit lines and a span resolver for those
  bytes."
  [rows bytes fits resolve]
  ;; A resolved citation remains a fact even when its record is rejected.
  ;; Keep the first citation if several records name the same current run.
  (let [pairs (filled-pairs (stated-pairs fits resolve) rows bytes)
        cite (into {} (reverse pairs))]
    {:holds (set (keys cite)) :cite cite}))

(defn- resolved-corner
  "DoubleSquare: the facts one corner of the fields cites."
  [fields corner resolve]
  (let [pending (seq (get fields corner))]
    ^{:decreases (count pending)}
    (loop [pending pending result #{}]
      (if (nil? pending)
        result
        (recur (next pending) (conj result (resolve (first pending))))))))

(defn- fit-square
  "DoubleSquare of a Fit line; THEN is the want."
  [fields want resolve]
  (let [square (select-keys provisional/settings [:spoiled-by :in-effect])
        square (assoc square :if (resolved-corner fields :if resolve))
        square (assoc square :however (resolved-corner fields :however resolve))
        square (assoc square :because (resolved-corner fields :because resolve))]
    (assoc square :then want)))

(defn- judgments
  "JointFit: the supplied tension, ground and result judgments."
  [fields]
  (let [judged (assoc {} :tension (constantly (= :yes (get-in fields [:tension :answer]))))
        judged (assoc judged :ground (constantly (= :yes (get-in fields [:ground :answer]))))]
    (assoc judged :result (constantly (= :yes (get-in fields [:result :answer]))))))

(defn- judgment-clause?
  "JointFit: a failed clause that is one of the three judgments."
  [clause]
  (contains? #{:tension :ground :result} clause))

(defn- want-held-failed?
  "HoleFit: the failed clauses include want not held."
  [failed]
  (let [pending (seq failed)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) false
        (= :want-not-held (first pending)) true
        :else (recur (next pending))))))

(defn- line-status
  "HoleFit and JointFit: the refusal a failed fit reports."
  [result row]
  (let [failed (:failed result)
        denied (filterv judgment-clause? failed)]
    (cond
      (seq denied) (assoc (not-fit :judged-no) :judgments denied)
      (want-held-failed? failed)
      (assoc (not-fit :already-held) :source (if (context/filled? row) :filled :cited))
      :else result)))

(defn- row-with-id
  "The first P1 row with id."
  [rows id]
  (let [pending (seq rows)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) nil
        (= (:id (first pending)) id) (first pending)
        :else (recur (next pending))))))

(defn- first-stale
  "DarkTower.AIF.Context: the first citation that names no current fact."
  [cited resolve]
  (let [pending (seq cited)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) nil
        (resolve (:span (first pending))) (recur (next pending))
        :else (first pending)))))

(defn- cites-want?
  "A citation's fact overlaps the hole's own want."
  [cited resolve want]
  (let [pending (seq cited)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) false
        (overlaps? (resolve (:span (first pending))) want) true
        :else (recur (next pending))))))

(defn fit-status
  "HoleFit and JointFit for one parsed Fit line, with all the file's parsed
  Fit lines supplied. The table and bytes must be from the same current
  reading. The context includes each resolving input even if its own
  record does not count."
  [table bytes fits line]
  (let [row (row-with-id (:holes table) (:hole-id line))
        fields (:fields line)]
    (cond
      (nil? row) (not-fit :unknown-hole)
      (nil? (get-in row [:typing :statement])) (not-fit :no-statement)
      (= (:fitter fields) (:judge fields)) (not-fit :same-seat)
      :else
      (let [resolve (memoize #(resolve-span bytes %))
            cited (citations line)
            stale (first-stale cited resolve)
            want (statement-span bytes row)]
        (cond
          stale (assoc (assoc (not-fit :stale-span) :corner (:corner stale)) :span (:span stale))
          (nil? want) (not-fit :no-statement)
          ;; claude-67: a line citing any part of its own hole's want as an
          ;; input is refused, even when the spans are not equal.
          (cites-want? cited resolve want)
          (not-fit :cites-own-want)
          :else
          (let [ctx (context-of (:holes table) bytes fits resolve)
                wanted #{want}
                square (fit-square fields wanted resolve)]
            (line-status (fit/hole-fit ctx wanted square (judgments fields) row) row)))))))
