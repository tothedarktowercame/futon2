(ns futon2.aif.cascade-revision
  "Typed, append-only revision of a provisional cascade after a mid-run
   blocker. The original cascade is retained; a broader whole-mission skim
   may propose a different cascade, but never installs a declaration."
  (:require [clojure.java.io :as io]
            [clojure.set :as set]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.cascade-feedback :as feedback]
            [futon2.aif.learning-trial :as learning-trial]
            [futon2.aif.load-identity :as load-identity])
  (:import [java.nio.file Files]))

(load-identity/register! *ns* *file*)

(def blocker-schema :wm/mid-run-cascade-blocker-v1)
(def context-schema :wm/whole-mission-context-v1)
(def revision-schema :wm/provisional-cascade-revision-v1)

(defn candidate-identity [candidate]
  (identity/digest
   (select-keys candidate [:kind :id :target :precedence :want
                           :construction-receipt :interpretation-receipts])))

(defn head-seed
  "Retain the HEAD-scoped locators that seeded the selected cascade."
  [candidate]
  {:schema :wm/cascade-head-seed-v1
   :scope :head
   :target (:target candidate)
   :candidate-sha256 (candidate-identity candidate)
   :locators (into (sorted-map-by #(compare (pr-str %1) (pr-str %2)))
                   (:observation-locators candidate))})

(defn whole-mission-context
  "Read and pin the entire current mission file. :content is supplied to the
   injected broader-skimming port but is removed from durable receipts."
  [mission]
  (let [file (some-> (:path mission) io/file)]
    (if-not (and file (.isFile file))
      {:status :refused :kind :whole-mission-source-unavailable
       :path (some-> file str)}
      (let [bytes (Files/readAllBytes (.toPath file))]
        {:schema context-schema
         :scope :whole-mission
         :target (:id mission)
         :path (.getCanonicalPath file)
         :sha256 (load-identity/sha256 bytes)
         :byte-count (alength bytes)
         :content (String. bytes "UTF-8")}))))

(defn blocker
  [target stage kind evidence]
  {:schema blocker-schema :status :present :target target
   :stage stage :kind kind :evidence evidence})

(defn- pattern-ids
  "CANDIDATE's pattern ids in declared order, read through
  learning-trial/pattern-ids-of (a want cascade's co-apply map or a legacy
  vector). A precedence that cannot be read gives its typed absent/held
  value, which the receipts carry under :patterns in place of a list."
  [candidate]
  (let [r (learning-trial/pattern-ids-of (:precedence candidate))]
    (if (= :present (:status r))
      (vec (remove nil? (:ids r)))
      r)))

(defn- pattern-set
  "The set of CANDIDATE's pattern ids, or nil when its precedence cannot be
  read (see pattern-ids)."
  [candidate]
  (let [ids (pattern-ids candidate)]
    (when (vector? ids) (set ids))))

(defn revise
  "Choose a blocker-responsive proposal using recorded pattern evidence.
   PROPOSALS come from the injected whole-mission skim. The revision history
   is append-only and retains both identities; patterns may be added, removed
   or replaced. A failed/no-op extension is typed repair evidence."
  [{:keys [original head-context whole-context blocker proposals
           pattern-feedback]}]
  (let [original-id (when (map? original) (candidate-identity original))
        invalid (cond
                  (not= blocker-schema (:schema blocker)) :typed-blocker-required
                  (not= :present (:status blocker)) :typed-blocker-required
                  (not= :wm/cascade-head-seed-v1 (:schema head-context)) :head-seed-required
                  (not= :head (:scope head-context)) :head-seed-required
                  (not= context-schema (:schema whole-context)) :whole-mission-context-required
                  (not= :whole-mission (:scope whole-context)) :whole-mission-context-required
                  (not (and (string? (:path whole-context))
                            (string? (:sha256 whole-context))))
                  :whole-mission-context-required
                  (not= (:target original)
                        (:target blocker)
                        (:target head-context)
                        (:target whole-context)) :target-mismatch
                  :else nil)
        viable (when-not invalid
                 (->> proposals
                      (filter map?)
                      (filter #(= (:target original) (:target %)))
                      (remove #(= original-id (candidate-identity %)))
                      ;; A content no-op is not a way out. candidate-identity
                      ;; digests receipts too, so re-admitting the SAME
                      ;; pattern set (fresh receipts, or reordered) counts as
                      ;; a distinct candidate while changing nothing the
                      ;; cascade thinks with — exactly the one "successful"
                      ;; revision before this (2026-10-02-1790901017: same
                      ;; four patterns, empty :added/:removed). The pattern
                      ;; SET must differ for a revision to count.
                      (remove #(= (pattern-set original)
                                  (pattern-set %)))
                      vec))]
    (if (or invalid (empty? viable))
      {:schema revision-schema :status :refused
       :kind (or invalid :no-distinct-whole-mission-proposal)
       :target (:target original)
       :original {:identity original-id :patterns (pattern-ids original)}
       :blocker blocker
       :whole-context (dissoc whole-context :content)
       :repair-evidence {:status :present
                         :reason (or invalid :whole-mission-skim-found-no-extension)}}
      (let [scored (mapv (fn [candidate]
                           {:candidate candidate
                            :evidence-prior
                            (feedback/pattern-evidence-prior pattern-feedback candidate)})
                         viable)
            chosen (->> scored
                        (sort-by (fn [{:keys [candidate evidence-prior]}]
                                   [(- (:log-factor evidence-prior))
                                    (pr-str (pattern-ids candidate))]))
                        first)
            revised (:candidate chosen)
            revised-id (candidate-identity revised)
            before (pattern-set original)
            after (pattern-set revised)]
        {:schema revision-schema
         :status :revised
         :target (:target original)
         :provisional? true
         :blocker blocker
         :head-context head-context
         :whole-context (dissoc whole-context :content)
         :history [{:ordinal 0 :identity original-id
                    :patterns (pattern-ids original) :scope :head}
                   {:ordinal 1 :identity revised-id
                    :patterns (pattern-ids revised) :scope :whole-mission}]
         :delta {:added (vec (sort-by pr-str (set/difference after before)))
                 :removed (vec (sort-by pr-str (set/difference before after)))
                 :retained (vec (sort-by pr-str (set/intersection before after)))}
         :selection {:basis :pattern-evidence-prior
                     :evidence-prior (:evidence-prior chosen)
                     :proposal-count (count viable)}
         :original original
         :revised revised}))))

(defn revise-from-blocker
  "Runner adapter. PROPOSALS-FN receives the pinned whole mission including
   :content and returns candidate maps. Absent ports refuse honestly."
  [{:keys [mission construction blocker proposals-fn pattern-feedback
           producer-context]}]
  (let [original (:selected-action construction)
        whole (whole-mission-context mission)]
    (try
      (let [produced (cond
                       ;; A want cascade is bound to its canonical digest at
                       ;; selection (want-execution/build-entry) and checked
                       ;; against its recomputed precedence; it is not a
                       ;; provisional cascade, so there is nothing here to
                       ;; revise. The author revision and re-review that
                       ;; follow in run-revision-round still run (shot 3,
                       ;; box S2).
                       (= :want-cascade (:kind original))
                       {:status :refused :kind :want-cascade-is-bound-not-provisional}

                       (not= :cascade-candidate (:kind original))
                       {:status :refused :kind :selected-action-not-provisional-cascade}

                       (and (= context-schema (:schema whole)) (fn? proposals-fn))
                       (proposals-fn
                        (merge producer-context
                               {:target (:target original)
                                :original original
                                :blocker blocker
                                :whole-mission whole})))
            production-refusal (when (and (map? produced)
                                          (= :refused (:status produced)))
                                 produced)
            proposals (if (map? produced) (:candidates produced) produced)
            result (revise {:original original
                            :head-context (head-seed original)
                            :whole-context whole
                            :blocker blocker
                            :proposals (or proposals [])
                            :pattern-feedback pattern-feedback})]
        (cond-> result
          (map? produced)
          (assoc :proposal-production
                 (or (:receipt produced)
                     (select-keys produced [:status :kind :detail :validation])))
          production-refusal
          (assoc :kind (:kind production-refusal)
                 :repair-evidence
                 {:status :present :reason (:kind production-refusal)
                  :producer (dissoc production-refusal :candidates)})))
      (catch Exception e
        {:schema revision-schema :status :refused
         :kind :whole-mission-skim-failed
         :target (:target original)
         :original {:identity (candidate-identity original)
                    :patterns (pattern-ids original)}
         :blocker blocker
         :whole-context (dissoc whole :content)
         :repair-evidence {:status :present :reason :whole-mission-skim-failed
                           :exception-class (.getName (class e))
                           :message (.getMessage e)}}))))

(defn apply-to-construction
  "Present a validated revised action to the existing revision author/reviewer
   prompts. The original remains in the revision receipt; this only changes
   the effective contract for the amendment round."
  [construction revision]
  (if-not (= :revised (:status revision))
    construction
    (let [action (:revised revision)]
      (assoc construction
             :selected-action action
             :precedence (vec (:precedence action))
             :construction-receipt (:construction-receipt action)
             :interpretation-receipts (:interpretation-receipts action)
             :shown (mapv (fn [p] (str (if (map? p) (:id p) p)))
                          (:precedence action))))))
