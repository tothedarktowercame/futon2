(ns futon2.aif.wm.lifecycle-hole-quotes
  (:require [clojure.string :as str])
  (:import [java.nio.charset StandardCharsets]
           [java.security MessageDigest]
           [java.util HexFormat]
           [java.util.regex Pattern]))

(defn- byte-offset [text index]
  (alength (.getBytes (subs text 0 index) StandardCharsets/UTF_8)))

(defn- citation [^bytes bytes text from to]
  (let [start (byte-offset text from)
        end (byte-offset text to)
        digest (MessageDigest/getInstance "SHA-256")]
    (.update digest bytes start (- end start))
    {:status :ok :start start :end end
     :span (str start "-" end "#" (.formatHex (HexFormat/of) (.digest digest)))}))

(defn resolve-quote
  "Locate a nonblank quote in current UTF-8 bytes. Ignore outer whitespace
  and match each interior whitespace run against one or more Unicode
  whitespace characters. All other characters are literal and case-sensitive.
  Count overlapping occurrences. A unique match yields the span part of
  Context.cite, with the original bytes hashed and the end exclusive."
  [^bytes bytes quote]
  (if-let [parts (seq (re-seq #"(?U)\S+" quote))]
    (let [text (String. bytes StandardCharsets/UTF_8)
          pattern (re-pattern (str "(?U)" (str/join "\\s+" (map #(Pattern/quote %) parts))))
          matcher (re-matcher pattern text)]
      (loop [offset 0 matches 0 first-range nil]
        (if (.find matcher offset)
          (recur (inc (.start matcher)) (inc matches)
                 (or first-range [(.start matcher) (.end matcher)]))
          (if (= 1 matches)
            (citation bytes text (first first-range) (second first-range))
            {:status :refused :reason (if (zero? matches) :absent :ambiguous)
             :count matches}))))
    {:status :refused :reason :absent :count 0}))
