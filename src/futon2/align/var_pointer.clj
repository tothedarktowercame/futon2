(ns futon2.align.var-pointer
  "Resolve a named top-level Clojure var in src/ or scripts/ at HEAD.

  Supported defining forms are def, defn, defn-, defmulti, defmacro and
  defonce. defmethod defines a dispatch method, not a var, and is deliberately
  not resolved. Results are data; missing, ambiguous and changed pointers do
  not throw."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]))

(def ^:private defining-ops
  '#{def defn defn- defmulti defmacro defonce})

(defn- namespace-relative-path [namespace]
  (str (-> namespace (str/replace "." "/") (str/replace "-" "_")) ".clj"))

(defn- source-file [repo-root namespace]
  (let [relative (namespace-relative-path namespace)]
    (some (fn [base]
            (let [relative-path (str base "/" relative)
                  file (io/file repo-root relative-path)]
              (when (.isFile file) [relative-path file])))
          ["src" "scripts"])))

(defn- top-level-spans
  "Return [start end line] spans for top-level forms, preserving their source."
  [text]
  (let [n (count text)]
    (loop [i 0 line 1 depth 0 start nil start-line nil string? false escape? false comment? false spans []]
      (if (= i n)
        (cond-> spans start (conj [start n start-line]))
        (let [c (.charAt text i)
              newline? (= c \newline)]
          (cond
            comment?
            (recur (inc i) (if newline? (inc line) line) depth start start-line
                   false false (not newline?) spans)

            string?
            (recur (inc i) (if newline? (inc line) line) depth start start-line
                   (not (and (= c \" ) (not escape?)))
                   (and (= c \\) (not escape?)) false spans)

            (= c \;)
            (recur (inc i) line depth start start-line false false true spans)

            (= c \" )
            (recur (inc i) line depth (or start i) (or start-line line) true false false spans)

            (#{\( \[ \{} c)
            (recur (inc i) line (inc depth) (or start i) (or start-line line) false false false spans)

            (#{\) \] \}} c)
            (let [next-depth (dec depth)
                  done? (and start (zero? next-depth))]
              (recur (inc i) line next-depth (when-not done? start) (when-not done? start-line)
                     false false false (cond-> spans done? (conj [start (inc i) start-line]))))

            (and (nil? start) (Character/isWhitespace c))
            (recur (inc i) (if newline? (inc line) line) depth nil nil false false false spans)

            :else
            ;; Top-level reader atoms and reader prefixes are retained until whitespace.
            (let [s (or start i) sl (or start-line line)
                  done? (and (zero? depth) start (Character/isWhitespace c))]
              (recur (inc i) (if newline? (inc line) line) depth (when-not done? s)
                     (when-not done? sl) false false false
                     (cond-> spans done? (conj [s i sl]))))))))))

(defn- readable-form [source]
  (try (read-string source) (catch Exception _ ::unreadable)))

(defn- definition? [form var-name]
  (and (seq? form)
       (contains? defining-ops (first form))
       (= var-name (some-> (second form) name))))

(defn- normalize-unit [source]
  (str (->> (str/split-lines source)
            (map #(str/replace % #"[ \t]+$" ""))
            (str/join "\n"))
       "\n"))

(defn- sha256 [text]
  (let [digest (.digest (java.security.MessageDigest/getInstance "SHA-256")
                        (.getBytes text "UTF-8"))]
    (apply str (map #(format "%02x" (bit-and % 0xff)) digest))))

(defn resolve-var
  "Resolve {:repo-root R :ns namespace :var name :unit-sha256 expected-or-nil}.
  See the namespace docstring for supported forms and the defmethod exclusion."
  [{:keys [repo-root ns var unit-sha256]}]
  (if-let [[relative file] (source-file repo-root ns)]
    (let [text (slurp file)
          matches (->> (top-level-spans text)
                       (keep (fn [[start end line]]
                               (let [source (subs text start end)
                                     form (readable-form source)]
                                 (when (definition? form var)
                                   {:file relative :line line :source source})))))
          count-found (count matches)]
      (cond
        (zero? count-found) {:status :missing :ns ns :var var :file relative}
        (> count-found 1) {:status :ambiguous :ns ns :var var :file relative :count count-found
                           :lines (mapv :line matches)}
        :else (let [{:keys [file line source]} (first matches)
                    found (sha256 (normalize-unit source))
                    common {:ns ns :var var :file file :line line :unit-sha256 found}]
                (if (or (nil? unit-sha256) (= unit-sha256 found))
                  (assoc common :status :ok)
                  (assoc common :status :changed :expected unit-sha256 :found found)))))
    {:status :missing :ns ns :var var}))
