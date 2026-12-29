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
  "Find the only current run with the recorded length and SHA-256.
  The old offset carries no information about the current position."
  [^bytes bytes {:keys [start end sha256]}]
  (let [length (- end start)
        size (alength bytes)]
    (when (<= length size)
      (let [length (int length)
            limit (- size length)
            digest (MessageDigest/getInstance "SHA-256")
            target (.parseHex (HexFormat/of) ^String sha256)
            buffer (byte-array 32)]
        (loop [offset 0 found nil]
          (if (> offset limit)
            found
            (do
              (.update digest bytes (int offset) length)
              (.digest digest buffer 0 32)
              (if (Arrays/equals target buffer)
                (when-not found
                  (recur (inc offset) [offset (+ offset length)]))
                (recur (inc offset) found)))))))))

(defn statement-span
  "Return the current UTF-8 byte range of the Statement payload in a P1 row."
  [^bytes bytes row]
  ;; P1 validates the single Statement line and bounds the search to this
  ;; block. The line's terminating newline is outside the fact.
  (let [{:keys [start-byte end-byte]} (:span row)
        block (String. bytes (int start-byte) (int (- end-byte start-byte)) StandardCharsets/UTF_8)
        matcher (re-matcher #"(?m)^Statement: ([^\r\n]+)" block)]
    ;; The fact is the text after the label (claude-67, 2026-12-29): the
    ;; label and the newline are outside it. The Fit writer must agree.
    (when (.find matcher)
      (let [start (+ start-byte (alength (.getBytes (subs block 0 (.start matcher 1)) StandardCharsets/UTF_8)))]
        [start (+ start (alength (.getBytes (.group matcher 1) StandardCharsets/UTF_8)))]))))

(defn- overlaps? [[s e] [ws we]]
  (and (< s we) (< ws e)))

(defn citations [line]
  (for [corner [:if :however :because]
        span (get-in line [:fields corner])]
    {:corner corner :span span}))

(defn- not-fit [reason]
  {:status :not-fit :reason reason})

(defn context-of
  "Whole-file K25 context. Supply the P1 rows, current bytes, all parsed
  Fit lines and a span resolver for those bytes."
  [rows bytes fits resolve]
  ;; A resolved citation remains a fact even when its record is rejected.
  ;; Keep the first citation if several records name the same current run.
  (let [stated (for [entry fits
                     {:keys [span]} (citations entry)
                     :let [fact (resolve span)]
                     :when fact]
                 [fact (str (:path entry) ":" (get-in entry [:fields :pin :content-sha256])
                            ":" (:start span) "-" (:end span))])
        filled (for [row rows :when (context/filled? row)]
                 [(statement-span bytes row) (:id row)])
        cite (into {} (reverse (concat stated filled)))]
    {:holds (set (keys cite)) :cite cite}))

(defn- fit-square [fields want resolve]
  (let [corner #(into #{} (map resolve) (fields %))]
    (assoc (select-keys provisional/settings [:spoiled-by :in-effect])
           :if (corner :if) :however (corner :however) :because (corner :because)
           :then want)))

(defn- judgments [fields]
  (into {} (for [key [:tension :ground :result]]
             [key (constantly (= :yes (get-in fields [key :answer])))])))

(defn- line-status [result row]
  (let [failed (:failed result)
        denied (filterv #{:tension :ground :result} failed)]
    (cond
      (seq denied) (assoc (not-fit :judged-no) :judgments denied)
      (some #{:want-not-held} failed)
      (assoc (not-fit :already-held) :source (if (context/filled? row) :filled :cited))
      :else result)))

(defn fit-status
  "Check one parsed Fit line with all the file's parsed Fit lines supplied.
  The table and bytes must be from the same current reading. The context
  includes each resolving input even if its own record does not count."
  [table bytes fits line]
  (let [row (first (filter #(= (:id %) (:hole-id line)) (:holes table)))
        fields (:fields line)]
    (cond
      (nil? row) (not-fit :unknown-hole)
      (nil? (get-in row [:typing :statement])) (not-fit :no-statement)
      (= (:fitter fields) (:judge fields)) (not-fit :same-seat)
      :else
      (let [resolve (memoize #(resolve-span bytes %))
            stale (first (remove #(resolve (:span %)) (citations line)))
            want (statement-span bytes row)]
        (cond
          stale (merge (not-fit :stale-span) stale)
          (nil? want) (not-fit :no-statement)
          ;; claude-67: a line citing any part of its own hole's want as an
          ;; input is refused, even when the spans are not equal.
          (some #(overlaps? (resolve (:span %)) want) (citations line))
          (not-fit :cites-own-want)
          :else
          (let [ctx (context-of (:holes table) bytes fits resolve)
                wanted #{want}
                square (fit-square fields wanted resolve)]
            (line-status (fit/hole-fit ctx wanted square (judgments fields) row) row)))))))
