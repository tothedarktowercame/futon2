(ns futon2.align.var-pointer
  "Resolve a named top-level Clojure var in src/ or scripts/ at HEAD.

  Supported defining forms are def, defn, defn-, defmulti, defmacro and
  defonce. defmethod defines a dispatch method, not a var, and is deliberately
  not resolved. Results are data; missing, ambiguous, changed and unreadable
  pointers do not throw. A file that cannot be read as Clojure text gives
  :unreadable for every var in it, never :missing."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.tools.reader :as reader]
            [clojure.tools.reader.reader-types :as reader-types]))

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

(defn- top-level-forms
  "Read every top-level form of TEXT with its source text and line, using
  tools.reader's source-logging reader. Returns {:forms [...]} or
  {:unreadable message}. Auto-resolved keywords with an alias (::a/b) are read
  without their namespace's aliases, tagged literals are passed through, and
  reader conditionals are preserved, so a file is read as text, not loaded."
  [text]
  (try
    (let [rdr (reader-types/source-logging-push-back-reader text)]
      (binding [reader/*alias-map* (fn [alias] alias)
                reader/*default-data-reader-fn* (fn [_tag value] value)
                reader/*read-eval* false]
        (loop [forms []]
          (let [form (reader/read {:eof ::eof :read-cond :preserve} rdr)]
            (if (= ::eof form)
              {:forms forms}
              (recur (conj forms form)))))))
    (catch Exception e
      {:unreadable (ex-message e)})))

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
    (let [{:keys [forms unreadable]} (top-level-forms (slurp file))
          matches (->> forms
                       (keep (fn [form]
                               (when (definition? form var)
                                 {:file relative
                                  :line (:line (meta form))
                                  :source (str/trim (:source (meta form)))}))))
          count-found (count matches)]
      (cond
        unreadable {:status :unreadable :ns ns :var var :file relative :error unreadable}
        (zero? count-found) {:status :missing :ns ns :var var :file relative}
        (> count-found 1) {:status :ambiguous :ns ns :var var :file relative :count count-found
                           :lines (mapv :line matches)}
        :else (let [{:keys [file line source]} (first matches)
                    found (sha256 (normalize-unit source))
                    end-line (+ line (dec (count (str/split-lines source))))
                    common {:ns ns :var var :file file :line line :end-line end-line
                            :unit-sha256 found}]
                (if (or (nil? unit-sha256) (= unit-sha256 found))
                  (assoc common :status :ok)
                  (assoc common :status :changed :expected unit-sha256 :found found)))))
    {:status :missing :ns ns :var var}))
