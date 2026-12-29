(ns futon2.aif.wm.lifecycle-hole-table
  "Read the Breadcrumbs section of one mission, with citations into its UTF-8 bytes."
  (:require [clojure.string :as str])
  (:import [java.nio.charset StandardCharsets]
           [java.nio.file Files Path]
           [java.security MessageDigest]
           [java.util HexFormat]))

(defn- utf8 [^String text]
  (.getBytes text StandardCharsets/UTF_8))

(defn- lines [text]
  (loop [raw (re-seq #"[^\r\n]*(?:\r\n|\r|\n)|[^\r\n]+" text)
         number 1 offset 0 result []]
    (if-let [line (first raw)]
      (let [end (+ offset (alength (utf8 line)))]
        (recur (next raw) (inc number) end
               (conj result {:line number :text (str/replace line #"[\r\n]+$" "")
                             :start-byte offset :end-byte end})))
      result)))

(defn- refusal [reason line]
  {:status :refused :reason reason :line line})

(defn- labelled [body label]
  (filter #(re-find (re-pattern (str "^" label "(?:\\s|:|$)")) (:text %)) body))

(defn- resolver [text]
  (cond
    (= "Resolver: operator" text) {:kind :operator}
    :else (when-let [[_ identity] (re-matches #"Resolver: agent (\S+)" (or text ""))]
            {:kind :agent :identity identity})))

(defn- scope [text]
  (cond
    (= "Scope: in scope" text) :in-scope
    (re-matches #"Scope: set aside(?:\s+\S.*)?" (or text "")) :set-aside))

(defn- belief-value [text]
  (when-let [[_ p q] (re-matches #"Belief: (-?[0-9]+)(?:/([0-9]+))?" text)]
    (cond
      (nil? q) (bigint p)
      (pos? (bigint q)) (/ (bigint p) (bigint q)))))

(defn- needs-value [text]
  (when-let [[_ ids] (re-matches #"Needs: ([^,\s]+(?:,\s*[^,\s]+)*)" text)]
    (if (= "none" ids) [] (str/split ids #",\s*"))))

(defn- read-block [[heading & body :as block] seen]
  (let [{:keys [line text start-byte]} heading
        [_ id state name] (re-matches #"### Breadcrumb (\S+) — (\S+) — (\S.*)" text)
        resolvers (labelled body "Resolver")
        scopes (labelled body "Scope")
        statements (labelled body "Statement")
        needs-lines (labelled body "Needs")
        needs (when-let [line (first needs-lines)] (needs-value (:text line)))
        beliefs (labelled body "Belief")
        belief-text (:text (first beliefs))
        belief (when belief-text (belief-value belief-text))
        r (resolver (:text (first resolvers)))
        s (scope (:text (first scopes)))
        statement (second (re-matches #"Statement: (\S.*)" (or (:text (first statements)) "")))]
    (cond
      (nil? id) (refusal :malformed-breadcrumb line)
      (not (#{"untyped" "typed" "filled"} state)) (refusal :invalid-state line)
      (contains? seen id) (assoc (refusal :duplicate-id line) :id id)
      (empty? resolvers) (refusal :missing-resolver line)
      (or (nil? r) (next resolvers)) (refusal :malformed-resolver (:line (first resolvers)))
      (empty? scopes) (refusal :missing-scope line)
      (or (nil? s) (next scopes)) (refusal :malformed-scope (:line (first scopes)))
      (and (= state "untyped") (seq statements))
      (refusal :unexpected-statement (:line (first statements)))
      (and (not= state "untyped") (empty? statements)) (refusal :missing-statement line)
      (and (seq statements) (or (nil? statement) (next statements)))
      (refusal :malformed-statement (:line (first statements)))
      (next needs-lines) (refusal :duplicate-needs (:line (first needs-lines)))
      (and (seq needs-lines) (nil? needs)) (refusal :malformed-needs (:line (first needs-lines)))
      (next beliefs) (refusal :duplicate-belief (:line (first beliefs)))
      (and (seq beliefs) (nil? belief)) (refusal :malformed-belief (:line (first beliefs)))
      (and belief (not (<= 0 belief 1))) (refusal :belief-out-of-range (:line (first beliefs)))
      :else
      (cond-> {:id id :name name :resolver r :scope s
               :needs needs :needs-line (:line (first needs-lines))
               :typing (cond-> {:kind (keyword state)} statement (assoc :statement statement))
               :span {:start-byte start-byte :end-byte (:end-byte (last block))}}
        belief (assoc :belief belief)))))

(defn- unknown-need [holes ids]
  ;; Check the complete table so forward references and cycles are allowed.
  (some (fn [{:keys [needs needs-line]}]
          (when-let [id (first (remove ids needs))]
            (assoc (refusal :unknown-need needs-line) :id id)))
        holes))

(defn read-hole-table
  "Return the complete table or the first refusal. Missing fields cite the
  block heading. A missing section cites the first line of the document."
  [{:keys [path text]}]
  (let [section (drop-while #(not= "## Breadcrumbs" (:text %)) (lines text))]
    (if (empty? section)
      (refusal :missing-breadcrumbs 1)
      (let [body (take-while #(not (str/starts-with? (:text %) "## ")) (rest section))]
        (loop [remaining body seen #{} holes []]
          (if-let [heading (first remaining)]
            (if (str/starts-with? (:text heading) "### Breadcrumb")
              (let [[block tail] (split-with #(not (str/starts-with? (:text %) "### "))
                                             (rest remaining))
                    hole (read-block (cons heading block) seen)]
                (if (= :refused (:status hole))
                  hole
                  (recur tail (conj seen (:id hole)) (conj holes hole))))
              (recur (next remaining) seen holes))
            (if (empty? holes)
              (refusal :missing-breadcrumb-headings (:line (first section)))
              (or (unknown-need holes seen)
                  {:status :ok
                   :reading {:path path
                             :content-sha256 (.formatHex (HexFormat/of)
                                                         (.digest (MessageDigest/getInstance "SHA-256")
                                                                  (utf8 text)))}
                   :holes (mapv #(dissoc % :needs-line) holes)}))))))))

(defn read-hole-file [path]
  (read-hole-table {:path path
                    :text (Files/readString (Path/of path (make-array String 0))
                                            StandardCharsets/UTF_8)}))
