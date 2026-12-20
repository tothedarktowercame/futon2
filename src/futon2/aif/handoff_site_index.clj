(ns futon2.aif.handoff-site-index
  "Executable index of independently represented production WM handoffs."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str])
  (:import [java.security MessageDigest]))

(def resource "wm/handoff-sites.edn")

(def source-declaration-pattern
  #"HANDOFF-SITE\s+(:[A-Za-z0-9._/-]+)")

(defn sha256-bytes [bytes]
  (let [digest (.digest (MessageDigest/getInstance "SHA-256") bytes)]
    (apply str (map #(format "%02x" (bit-and 0xff %)) digest))))

(defn read-index []
  (-> resource io/resource slurp edn/read-string))

(defn source-declared-sites
  "Discover internal handoffs declared beside their producer.  A declaration
  is independently readable from source, so deleting its registry row cannot
  make the handoff disappear from the completeness census."
  [repo]
  (let [root (io/file repo "src/futon2/aif")]
    (->> (file-seq root)
         (filter #(and (.isFile %) (str/ends-with? (.getName %) ".clj")))
         (mapcat (fn [file]
                   (let [relative (str (.relativize (.toPath (io/file repo))
                                                   (.toPath file)))]
                     (for [[_ id] (re-seq source-declaration-pattern (slurp file))]
                       {:id (keyword (subs id 1)) :source relative}))))
         distinct
         vec)))

(defn- resolve-site-repo
  "Resolve the checkout root a site row's :source is relative to. A row
  without :repo lives in REPO (the futon2 checkout). A row naming :repo is
  resolved from REPOS (name -> root), then from a sibling checkout of REPO;
  nil when no checkout can be found."
  [repo repos site-repo]
  (if (nil? site-repo)
    repo
    (or (get repos site-repo)
        (let [sibling (io/file repo ".." site-repo)]
          ;; ~/worktrees/<repo> is a directory of worktrees, not a checkout.
          (when (.exists (io/file sibling ".git"))
            (.getCanonicalPath sibling))))))

(defn audit
  "Check index structure and that every stable source anchor still names one
  real production call site. REPO is the futon2 checkout root. REPOS maps a
  site row's :repo name to that checkout's root; absent entries fall back to
  sibling directories of REPO."
  ([repo] (audit repo {}))
  ([repo repos]
   (let [{:keys [schema sites]} (read-index)
         ids (map :id sites)
         declared (source-declared-sites repo)
         declared-ids (set (map :id declared))
         registered-ids (set ids)
         problems
         (concat
          (when-not (= :wm/handoff-site-index-v1 schema)
            [{:reason :schema-mismatch :actual schema}])
          (when-not (= (count ids) (count (distinct ids)))
            [{:reason :duplicate-site-id}])
          (for [{:keys [id source]} declared
                :when (not (contains? registered-ids id))]
            {:site id :reason :source-declaration-unregistered :source source})
          (for [{:keys [id source]} sites
                :when (and (= :typed-carrier (:kind (some #(when (= id (:id %)) %) sites)))
                           (not (contains? declared-ids id)))]
            {:site id :reason :registered-carrier-undiscoverable :source source})
          (mapcat
           (fn [{:keys [id source anchor kind contract transport status exception
                        representation decoder retention admission-adapter
                        lean-contract] site-repo :repo}]
             (let [root (resolve-site-repo repo repos site-repo)
                   file (when root (io/file root source))
                   text (when (and file (.isFile file)) (slurp file))]
               (cond-> []
                 (and site-repo (nil? root))
                 (conj {:site id :reason :repo-unresolved :repo site-repo})
                 (and root (not (.isFile file)))
                 (conj {:site id :reason :source-missing :source source})
                 (and text (not (str/includes? text anchor)))
                 (conj {:site id :reason :anchor-missing :source source :anchor anchor})
                 (not (and kind contract transport status))
                 (conj {:site id :reason :classification-incomplete})
                 (and (= :agent-reply kind)
                      (not (and representation decoder)))
                 (conj {:site id :reason :representation-contract-missing})
                 (and (= :registered-exception status) (str/blank? exception))
                 (conj {:site id :reason :exception-unexplained})
                 ;; A declared retention schema must name one durable
                 ;; replay-input store, the same shape as :contract. Declaring
                 ;; retention is a claim the site's failure boundary retains
                 ;; the exact refused input, not a response-format rule.
                 (and retention (not (keyword? retention)))
                 (conj {:site id :reason :retention-schema-invalid
                        :retention retention})
                 (not= (some? admission-adapter) (some? lean-contract))
                 (conj {:site id :reason :proof-carrying-binding-incomplete})
                 (and admission-adapter (not (symbol? admission-adapter)))
                 (conj {:site id :reason :admission-adapter-invalid
                        :admission-adapter admission-adapter})
                 (and lean-contract
                      (not (and (string? lean-contract)
                                (not (str/blank? lean-contract)))))
                 (conj {:site id :reason :lean-contract-invalid
                        :lean-contract lean-contract}))))
           sites))]
     {:schema :wm/handoff-site-audit-v1
      :status (if (seq problems) :refused :verified)
      :site-count (count sites)
      :source-declared-count (count declared)
      :problems (vec problems)})))

(defn certificate
  "Digest-bound finite populations for the generic Lean handoff census.
  Discovery is deliberately the source-declaration scanner's population;
  the registry and verification populations come from the independently
  parsed index and audit. A consumer must reject unless :status is :verified."
  ([repo] (certificate repo {}))
  ([repo repos]
   (let [declared (source-declared-sites repo)
         registered (read-index)
         result (audit repo repos)
         source-rows (for [{:keys [source]} (sort-by :source declared)
                           :let [file (io/file repo source)]]
                       [source (sha256-bytes
                                (java.nio.file.Files/readAllBytes (.toPath file)))])
         registry-bytes (with-open [in (io/input-stream (io/resource resource))]
                          (.readAllBytes in))
         registered-ids (vec (sort (map (comp str :id) (:sites registered))))]
     {:schema :wm/handoff-census-certificate-v1
      :status (:status result)
      :source-digest (sha256-bytes (.getBytes (pr-str (vec source-rows)) "UTF-8"))
      :registry-digest (sha256-bytes registry-bytes)
      :discovered (vec (sort (map (comp str :id) declared)))
      :registered registered-ids
      :verified (if (= :verified (:status result)) registered-ids [])
      :unregistered (vec (sort (remove (set registered-ids)
                                       (map (comp str :id) declared))))
      :unverified (if (= :verified (:status result)) [] registered-ids)
      :audit result})))
