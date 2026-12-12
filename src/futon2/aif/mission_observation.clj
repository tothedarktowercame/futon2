(ns futon2.aif.mission-observation
  "Exact pre/post selected-mission observations. This namespace performs the
   C3/C4 reads; labels supplied by callers are never authority."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.d-predecessor-task-authority :as d-task]
            [futon2.aif.interpretation-evidence :as evidence]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def schema :wm/mission-observation-baseline-v1)
(def projection-schema :wm/mission-observation-projection-v1)

(defn- refusal [reason details]
  {:schema projection-schema :status :refused :reason reason :details details})

(defn- qualified-wants [action]
  (mapv #(if (vector? %) % [(:target action) %]) (:want action)))

(defn selected-wants-located?
  "Whether every selected want has an observation authority for the census
   performed by capture-before.  This is the structural admission half of
   capture-before's measurement-missing refusal: token-authorities can only
   produce a row for selected-action locators keyed by the qualified want."
  [action]
  (let [wants (qualified-wants action)
        locators (:observation-locators action)]
    (and (seq wants)
         (map? locators)
         (every? #(map? (get locators %)) wants))))

(defn- canonical [path] (.getCanonicalPath (io/file path)))

(defn- selected-dispatch [dispatch wants]
  ;; The mission observation universe is the selected wants, not every token
  ;; carried by the pattern action. The untouched dispatch is retained below
  ;; as the immutable request binding.
  (cond-> (-> dispatch
              (assoc-in [:occurrence :action/value :want] wants)
              (update-in [:occurrence :action/value :observation-locators]
                         #(select-keys % wants)))
    (get-in dispatch [:occurrence :action/value :mission-want-source])
    ;; The source-derived mission census is independent of the retired
    ;; pattern prediction universe. Legacy declaration-backed callers retain
    ;; their existing authority path.
    (assoc :universe (set wants) :declarations []
           :selected-action-observation-carrier
           (assoc (:selected-action-observation-carrier dispatch)
                  :observation-locators
                  (select-keys (get-in dispatch [:occurrence :action/value :observation-locators])
                               wants)))))

(defn- read-selected [dispatch wants repository revision]
  (->> (d-task/artifact-tokens (selected-dispatch dispatch wants)
                               repository revision)
       (filter #(contains? (set wants) (:token %)))
       vec))

(defn- validate-census [wants rows]
  (let [groups (group-by :token rows)
        extras (vec (remove (set wants) (keys groups)))
        duplicates (vec (for [[token matches] groups :when (> (count matches) 1)] token))
        missing (vec (remove #(contains? groups %) wants))]
    (cond
      (empty? wants) {:reason :selected-wants-empty}
      (not= (count wants) (count (distinct wants))) {:reason :selected-wants-duplicate}
      (seq extras) {:reason :measurement-extra :tokens extras}
      (seq duplicates) {:reason :measurement-ambiguous :tokens duplicates}
      (seq missing) {:reason :measurement-missing :tokens missing}
      :else {:rows (mapv #(first (get groups %)) wants)})))

(defn capture-before
  "Run the existing C3/C4 readers at the immutable pre-author revision.
   Unsupported readers remain explicit missing results."
  [{:keys [dispatch repository revision]}]
  (let [action (get-in dispatch [:occurrence :action/value])
        wants (qualified-wants action)
        occurrence-id (get-in dispatch [:occurrence :action/id])
        bound-revision (get-in dispatch [:before :head])]
    (cond
      (not (and (string? occurrence-id) (string? repository) (string? revision)))
      (refusal :request-binding-missing {})
      (not= bound-revision revision)
      (refusal :before-revision-mismatch {:expected bound-revision :actual revision})
      :else
      (let [rows (read-selected dispatch wants repository bound-revision)
            census (validate-census wants rows)]
        (if (:reason census)
          (refusal (:reason census) (dissoc census :reason))
          (let [unobserved
                (vec (filter #(not (boolean? (get-in % [:result :observed])))
                             (:rows census)))]
            (if (seq unobserved)
              ;; Absence must not read as a value: false means the token was
              ;; looked for and is not there (an observation); nil means it
              ;; was not looked at. A baseline with any unobserved row is not
              ;; captured.
              (refusal :baseline-row-unobserved
                       {:tokens (mapv :token unobserved)
                        :rows (mapv #(select-keys % [:token :result]) unobserved)})
              (let [normalized
                (mapv (fn [row]
                        (let [result (:result row)
                              observed (:observed result)]
                          {:occurrence-id occurrence-id
                           :action-sha256 (identity/digest action)
                           :target (:target action)
                           :token (:token row)
                           :locator (:declared-locator row)
                           :repository (canonical repository)
                           :revision revision
                           :observed observed
                           :result result
                           :evidence-sha256 (evidence/value-digest result)}))
                      (:rows census))
                request {:dispatch dispatch
                         :dispatch-sha256 (evidence/value-digest dispatch)
                         :repository (canonical repository)
                         :before-revision revision}
                base {:schema schema :status :captured :occurrence-id occurrence-id
                      :action-sha256 (identity/digest action) :target (:target action)
                      :repository (canonical repository) :revision revision
                      :request request :wants wants :rows normalized}]
                (assoc base :baseline-sha256 (evidence/value-digest base))))))))))

(defn capture-after
  "Run the selected-mission C3/C4 readers at the reviewed artifact revision.
   This census is deliberately independent of the pattern/attempt universe."
  [{:keys [dispatch repository revision]}]
  (let [action (get-in dispatch [:occurrence :action/value])
        wants (qualified-wants action)]
    (when (and (string? repository) (string? revision))
      (read-selected dispatch wants repository revision))))

(defn mission-text-locators
  "The selected wants whose observation locator is the mission's own text —
   exactly the wants an already-satisfied claim cannot measure, because the
   completion definition can never be its own artifact. Returns a map of
   want -> locator for the dispatch's locators that resolve to the mission
   source path. UNMEASURED-CLAIM-NO-WAY-OUT (runs 4955b6e6, e71c7380,
   f4b95abf): this is the list the author is told about in the one
   correction round."
  [dispatch mission-source-path]
  (let [locators (get-in dispatch [:occurrence :action/value :observation-locators])]
    (into {}
          (filter (fn [[_ locator]]
                    (let [p (:path locator)]
                      (and (string? p) (string? mission-source-path)
                           (or (= (canonical mission-source-path) (canonical p))
                               (str/ends-with? (canonical mission-source-path) p)))))
                  locators))))

(defn project
  "Admit the exact retained before baseline and post-build reader rows.
   Before=true is a typed refusal under the current selected-want policy.

   Claim mode (opts :claim {:mission-source-path p}) exists for
   already-satisfied claims, where the selection's pre-author baseline is
   compared against the CLAIMED existing commit. There a want that was
   already true before is the claim's own assertion, so
   :selected-want-true-before is admitted instead of refused — but a want
   whose only locator is the mission's own text (the completion definition
   itself) is explicitly refused :claim-mission-text-not-an-artifact:
   the definition cannot be its own artifact (run 4955b6e6, 2026-10-31:
   the reviewer approved a claim whose sole evidence was the mission
   markdown's own check strings)."
  [{:keys [baseline dispatch repository after-revision after-rows claim]}]
  (let [action (get-in dispatch [:occurrence :action/value])
        occurrence-id (get-in dispatch [:occurrence :action/id])
        wants (qualified-wants action)
        claim? (some? claim)
        mission-source-path (:mission-source-path claim)
        mission-text-locator?
        (fn [row]
          ;; baseline rows carry the locator under :locator; after rows under
          ;; :declared-locator
          (let [loc (or (:declared-locator row) (:locator row))
                p (cond (string? loc) loc
                        (and (map? loc) (string? (:path loc))) (:path loc))]
            (and claim? (string? mission-source-path) (string? p)
                 (or (= (canonical mission-source-path) (canonical p))
                     ;; locators are repository-relative; the mission source
                     ;; pin is absolute
                     (str/ends-with? (canonical mission-source-path) p)))))
        trusted-before (capture-before {:dispatch dispatch :repository repository
                                        :revision (get-in dispatch [:before :head])})
        trusted-after (capture-after {:dispatch dispatch :repository repository
                                      :revision after-revision})
        supplied-after after-rows
        after-rows (mapv (fn [row]
                           (if (contains? row :observed)
                             row
                             (assoc row :observed (get-in row [:result :observed]))))
                         after-rows)
        before-census (validate-census wants (:rows baseline))
        after-census (validate-census wants after-rows)
        unsigned (dissoc baseline :baseline-sha256)]
    (cond
      (not= :captured (:status trusted-before))
      (refusal :before-authority-unavailable {:trusted-result trusted-before})
      (not= schema (:schema baseline)) (refusal :baseline-missing {})
      (not= (:baseline-sha256 baseline) (evidence/value-digest unsigned))
      (refusal :baseline-payload-mismatch {})
      (not= trusted-before baseline)
      (refusal :before-authority-mismatch
               {:differing-keys
                (vec (for [k (set (concat (keys trusted-before) (keys baseline)))
                           :when (not= (get trusted-before k) (get baseline k))]
                       k))
                :trusted-repository (:repository trusted-before)
                :retained-repository (:repository baseline)})
      (not= trusted-after supplied-after) (refusal :after-authority-mismatch {})
      (not= occurrence-id (:occurrence-id baseline)) (refusal :occurrence-mismatch {})
      (not= (identity/digest action) (:action-sha256 baseline)) (refusal :action-mismatch {})
      (not= (:target action) (:target baseline)) (refusal :target-mismatch {})
      (not= (canonical repository) (:repository baseline)) (refusal :repository-mismatch {})
      (:reason before-census) (refusal (:reason before-census) (dissoc before-census :reason))
      (:reason after-census) (refusal (:reason after-census) (dissoc after-census :reason))
      :else
      (let [pairs (mapv vector (:rows before-census) (:rows after-census))
            problem
            (some (fn [[before after]]
                    (cond
                      (not= (:token before) (:token after)) :token-mismatch
                      (not= (:locator before) (:declared-locator after)) :locator-mismatch
                      (not= (:revision baseline) (get-in before [:result :evidence :resolved-sha]))
                      {:reason :before-revision-mismatch :token (:token before)
                       :expected (:revision baseline)
                       :actual (get-in before [:result :evidence :resolved-sha])}
                      (not= after-revision (get-in after [:result :evidence :resolved-sha]))
                      :after-revision-mismatch
                      (not= (:observed before) (get-in before [:result :observed]))
                      :before-payload-result-mismatch
                      (not= (:observed after) (get-in after [:result :observed]))
                      :after-payload-result-mismatch
                      (not (boolean? (:observed before))) :before-observation-missing
                      (and (not claim?) (true? (:observed before)))
                      :selected-want-true-before
                      ;; claim mode: the mission text can ground neither the
                      ;; before nor the after side of a want's measurement
                      (and claim? (mission-text-locator? before))
                      {:reason :claim-mission-text-not-an-artifact
                       :token (:token before)
                       :locator (let [loc (or (:declared-locator before) (:locator before))]
                                  (if (map? loc) (:path loc) loc))}
                      (not (boolean? (:observed after))) :after-observation-missing
                      ;; a claim says the want already holds, so a false
                      ;; measurement at the claimed commit refutes it
                      (and claim? (false? (:observed after)))
                      {:reason :claim-want-false-at-reviewed-commit
                       :token (:token before)}))
                  pairs)]
        (if problem
          (refusal (if (map? problem) (:reason problem) problem)
                   (if (map? problem) (dissoc problem :reason) {}))
          {:schema projection-schema :status :admitted
           :occurrence-id occurrence-id :before-revision (:revision baseline)
           :after-revision after-revision
           :rows (mapv (fn [[before after]]
                         {:token (:token before) :before before
                          :after {:observed (:observed after) :measurement after}})
                       pairs)})))))
