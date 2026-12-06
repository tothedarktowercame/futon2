(ns futon2.align.lean-declaration-pointer
  "Resolve a named top-level Lean declaration inside one named module.

  This intentionally recognizes column-zero declarations and namespace
  structure, not the full Lean grammar. See `declarations` for the supported
  declaration keywords and unit-boundary rule."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]))

(def ^:private declaration-line
  #"^(?:@\[[^\]]*\]\s*)*(?:(?:private|protected|noncomputable|unsafe|partial)\s+)*(theorem|lemma|def|abbrev|structure|inductive|class|instance)\s+([^\s:(]+)")
;; A unit also stops at the next column-zero comment, attribute or command, so
;; the following declaration's doc comment is not part of this unit.
(def ^:private boundary-line
  #"^(?:/-|--|@\[|#|(?:namespace|(?:noncomputable\s+)?section|end|open|variable|omit|include|example|universe|set_option|attribute|local|scoped|notation|macro|syntax|mutual|export|deriving)(?:\s|$))")

(defn- sha256 [text]
  (let [bytes (.digest (java.security.MessageDigest/getInstance "SHA-256")
                       (.getBytes text "UTF-8"))]
    (apply str (map #(format "%02x" (bit-and % 0xff)) bytes))))

(defn- normalized-unit [lines]
  (str (->> lines
            (map #(str/replace % #"[ \t]+$" ""))
            (str/join "\n"))
       "\n"))

(defn- attached-prefix [lines declaration-index]
  (let [block-start (loop [i (dec declaration-index)]
                      (if (or (neg? i) (str/blank? (nth lines i)))
                        (inc i)
                        (recur (dec i))))
        block (subvec lines block-start declaration-index)
        attached? (or (some #(str/includes? % "/--") block)
                      (some #(str/starts-with? (str/trim %) "@[") block))]
    (if attached? block-start declaration-index)))

(defn- trim-end [lines start end]
  (loop [i end]
    (if (and (> i start) (str/blank? (nth lines (dec i))))
      (recur (dec i))
      i)))

(defn declarations
  "Return recognized declarations with namespace-qualified names and extents.

  A unit starts at its contiguous attached doc-comment/attribute block, when
  present, otherwise at the declaration line. It ends at the last nonblank
  line before the next recognized column-zero declaration, namespace,
  section, or end line, or at EOF. Commands, declarations hidden in syntax,
  `example`, `mutual`, `where`-generated names, and non-column-zero declarations
  are deliberately not parsed."
  [text]
  (let [lines (vec (str/split-lines text))
        scanned
        (loop [i 0 namespaces [] found [] boundaries []]
          (if (= i (count lines))
            {:found found :boundaries boundaries}
            (let [line (nth lines i)]
              (cond
                (re-matches #"^namespace\s+([^\s]+)\s*$" line)
                (let [[_ n] (re-matches #"^namespace\s+([^\s]+)\s*$" line)]
                  (recur (inc i) (conj namespaces n) found (conj boundaries i)))

                (re-matches #"^end(?:\s+[^\s]+)?\s*$" line)
                (recur (inc i) (vec (butlast namespaces)) found (conj boundaries i))

                ;; A section is pushed too, so that its `end` closes the
                ;; section and not the enclosing namespace.
                (re-find #"^(?:noncomputable\s+)?section(?:\s|$)" line)
                (recur (inc i) (conj namespaces ::section) found (conj boundaries i))

                :else
                (if-let [[_ kind name] (re-find declaration-line line)]
                  (recur (inc i) namespaces
                         (conj found {:declaration name
                                      :full-name (str/join "." (concat (filter string? namespaces) [name]))
                                      :kind (keyword kind) :declaration-index i})
                         (conj boundaries i))
                  (recur (inc i) namespaces found
                         (cond-> boundaries (re-find boundary-line line) (conj i))))))))]
    (mapv
     (fn [{:keys [declaration-index] :as declaration}]
       (let [start (attached-prefix lines declaration-index)
             next-boundary (or (some #(when (> % declaration-index) %) (:boundaries scanned))
                               (count lines))
             end (trim-end lines start next-boundary)
             unit-lines (subvec lines start end)]
         (assoc declaration
                :line (inc start) :end-line end
                :source (str/join "\n" unit-lines)
                :unit-sha256 (sha256 (normalized-unit unit-lines)))))
     (:found scanned))))

(defn resolve-declaration
  [{:keys [repo-root module declaration unit-sha256]}]
  (let [relative (str (str/replace module "." "/") ".lean")
        file (io/file repo-root relative)]
    (if-not (.isFile file)
      {:status :missing :module module :declaration declaration}
      (let [matches (filterv #(or (= declaration (:declaration %))
                                  (= declaration (:full-name %)))
                             (declarations (slurp file)))]
        (cond
          (empty? matches) {:status :missing :module module :declaration declaration
                            :file relative}
          (> (count matches) 1) {:status :ambiguous :module module :declaration declaration
                                 :file relative :count (count matches)
                                 :matches (mapv #(select-keys % [:full-name :line :end-line]) matches)}
          :else (let [match (first matches)
                      common (merge (select-keys match [:full-name :line :end-line :unit-sha256])
                                    {:module module :declaration declaration :file relative})]
                  (if (or (nil? unit-sha256) (= unit-sha256 (:unit-sha256 match)))
                    (assoc common :status :ok)
                    (assoc common :status :changed :expected unit-sha256
                           :found (:unit-sha256 match)))))))))
