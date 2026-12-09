(ns futon2.aif.want-selection-census
  "A census of validated want selections, read from the run records in one
  directory, and the certificate of zero history it can give a want action.

  Lean: DarkTower/WarMachine/Proof2/PrefixFreeEnergyPosterior.lean, section
  \"Certified zero history\": `CertifiedZeroHistory complete ledger pi` holds
  when `complete = true` and `historyOf ledger pi = []`.

  The ledger here is the validated selections, not the enactments. A run
  record does not say whether the chosen cascade was executed (R8 step 1,
  premise P1), and every step of a cascade comes from a click that validly
  selected it, so the validated selections of a key are a superset of its
  steps. A complete census with no validated selection of a key therefore
  holds no step of it. The error this definition makes goes the safe way: a
  cascade selected and never executed counts as history and gets no
  certificate.

  The key is the cascade's structure, after the Lean's PolicyKey: the target,
  the arrangement's patterns in order, and its edges. It carries no theta, no
  theta source, no row-id and no row number, so it does not move when test
  history moves theta, and it is not the `:cascade-id` (a hash of row-ids).

  Pure apart from reading the directory it is given. It reads no env var and
  has no default directory. Refusals are data; nothing throws."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.interpretation-evidence :as evidence]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def schema :wm/want-selection-census-v1)
(def key-schema :wm/want-policy-key-v1)

(def record-file-pattern
  "Run-record file names the census reads: `tick-run-record-<run-id>.edn`,
  as full_loop_runner writes them. Other names are not read and not listed."
  #"tick-run-record-.*\.edn")

;; ---------------------------------------------------------------------------
;; The key

(defn- refused [reason & {:as data}]
  (merge {:status :refused :reason reason} data))

(defn policy-key-form
  "The canonical form of ACTION's key: `[key-schema {:target :patterns
  :edges}]`, where :patterns are the pattern ids of the arrangement's
  occurrences in its :precedence order and :edges are `[from to kind]` over
  occurrence ids, sorted. Or a refusal: no action, no target, no
  arrangement, no patterns, or an ordered occurrence with no node."
  [action]
  (let [{:keys [target arrangement]} action
        {:keys [nodes edges precedence]} arrangement
        pattern-of (into {} (map (juxt :occurrence-id :pattern)) nodes)]
    (cond
      (not (map? action)) (refused :no-action)
      (not (and (string? target) (not (str/blank? target)))) (refused :no-target)
      (not (map? arrangement)) (refused :no-arrangement)
      (empty? precedence) (refused :no-patterns)
      (not-every? #(string? (pattern-of %)) precedence)
      (refused :arrangement-node-missing
               :occurrences (vec (remove #(string? (pattern-of %)) precedence)))
      :else
      [key-schema {:target target
                   :patterns (mapv pattern-of precedence)
                   :edges (vec (sort-by pr-str (map (juxt :from :to :kind) edges)))}])))

(defn policy-key
  "The hash of ACTION's canonical key form, or the refusal."
  [action]
  (let [form (policy-key-form action)]
    (if (vector? form) (evidence/value-digest form) form)))

(defn- key? [k] (string? k))

;; ---------------------------------------------------------------------------
;; Reading the directory

(defn- record-files [^java.io.File dir]
  (->> (.listFiles dir)
       (filter #(and (.isFile ^java.io.File %)
                     (re-matches record-file-pattern (.getName ^java.io.File %))))
       (sort-by #(.getName ^java.io.File %))
       vec))

(defn- read-file
  "{:file :sha256 :record} or {:file :sha256 :why :message}. The content hash
  is taken from the bytes, so it is there for a file that does not parse."
  [^java.io.File f]
  (let [file (.getName f)]
    (try
      (let [bytes (java.nio.file.Files/readAllBytes (.toPath f))
            sha (evidence/sha256 bytes)]
        (try
          (let [value (edn/read-string {:default tagged-literal}
                                       (String. ^bytes bytes "UTF-8"))]
            (if (map? value)
              {:file file :sha256 sha :record value}
              {:file file :sha256 sha :why :not-a-map}))
          (catch Throwable t
            {:file file :sha256 sha :why :parse-error :message (ex-message t)})))
      (catch Throwable t
        {:file file :sha256 nil :why :read-error :message (ex-message t)}))))

(defn- classify
  "One read record: a selection, a not-selection, or unattributed (a
  validated selection whose action has no key)."
  [{:keys [file record]}]
  (let [ws (:want-selection record)
        run-id (:run/id record)]
    (cond
      (not (map? ws))
      [:not-selections {:file file :run-id run-id :why :no-want-selection}]

      (not (true? (:validated? ws)))
      [:not-selections {:file file :run-id run-id :why :selection-not-validated}]

      :else
      (let [action (get-in ws [:after-selection :entry :action])
            k (policy-key action)]
        (if (key? k)
          [:selections {:file file :run-id run-id
                        :cascade-id (or (:cascade-id action) (:id action))
                        :policy-key k}]
          [:unattributed {:file file :run-id run-id :why k}])))))

(defn census
  "The census of DIR's top-level `tick-run-record-*.edn` files.
  :complete only when every such file was read and parsed and every
  validated selection was given a key. An absent directory is
  `:incomplete :dir-absent`, never an empty complete census."
  [dir]
  (let [f (when dir (io/file (str dir)))]
    (if-not (and f (.isDirectory ^java.io.File f))
      {:schema schema :status :incomplete :reason :dir-absent :dir (some-> dir str)
       :records 0 :selections [] :not-selections [] :unreadable [] :unattributed []
       :digest nil}
      (let [read (mapv read-file (record-files f))
            {readable true unreadable false} (group-by #(contains? % :record) read)
            classified (group-by first (map classify readable))
            part (fn [k] (mapv second (get classified k)))
            unreadable (mapv #(dissoc % :sha256) unreadable)
            unattributed (part :unattributed)]
        {:schema schema
         :status (if (and (empty? unreadable) (empty? unattributed)) :complete :incomplete)
         :dir (.getPath ^java.io.File f)
         :records (count read)
         :selections (part :selections)
         :not-selections (part :not-selections)
         :unreadable unreadable
         :unattributed unattributed
         :digest (evidence/value-digest [schema (mapv (juxt :file :sha256) read)])}))))

;; ---------------------------------------------------------------------------
;; History and the certificate

(defn history-count
  "How many validated selections in CENSUS have key K. Nil for an
  incomplete census: its count is only a lower bound."
  [census k]
  (when (= :complete (:status census))
    (count (filter #(= k (:policy-key %)) (:selections census)))))

(defn certified-zero-history
  "The certificate that ACTION's policy has no history, or nil. Given only
  when CENSUS is complete, ACTION has a key, and no validated selection in
  the census has that key."
  [census action]
  (let [k (policy-key action)]
    (when (and (key? k) (= 0 (history-count census k)))
      {:status :not-applicable
       :reason :certified-zero-history
       :basis :no-validated-selection-in-complete-census
       :policy-key k
       :history-count 0
       :ledger {:digest (:digest census) :dir (:dir census) :records (:records census)}})))
