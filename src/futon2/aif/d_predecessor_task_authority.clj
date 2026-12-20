(ns futon2.aif.d-predecessor-task-authority
  "D-only executed-with-artifacts authority. Does not establish E1 portfolio
   membership, the R6-R11 domain, or broader machine-enactment correspondence."
  (:require [futon2.data-paths :as data-paths]
            [futon2.aif.load-identity :as load-identity]
            [clojure.edn :as edn]
            [clojure.set :as set]
            [babashka.http-client :as http]
            [cheshire.core :as json]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [futon2.aif.choice-facts :as choice-facts]
            [futon2.aif.close-retention :as retention]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.cascade-sources :as cascade-sources]
            [futon2.aif.policy-precision-carry :as precision-carry]
            [futon2.aif.interpretation-evidence :as evidence]
            [futon2.aif.observation-checks :as observation]
            [futon2.aif.task-execution-evidence :as execution])
  (:import (java.time Instant)
           (java.nio.file Files StandardOpenOption)
           (java.io PushbackReader StringReader)))

(load-identity/register! *ns* *file*)

(def authority :d-predecessor-task-authority-v1)
;; The serving JVM runs from futon3c; never resolve evidence against its cwd.
(def default-root (data-paths/path "wm-d-task-enactment"))
(def scope {:certifies :executed-with-artifacts
            :does-not-establish #{:e1-portfolio-membership :r6-r11-domain
                                  :machine-enactment-correspondence}})
(def verified-scope
  (update scope :does-not-establish disj :machine-enactment-correspondence))
(defn- refuse! [kind data]
  (throw (ex-info "D task predecessor refused" (assoc data :d-predecessor/refusal kind))))
(defn- require! [p kind data] (when-not p (refuse! kind data)))
(defn- sha [bytes] (evidence/sha256 bytes))
(defn- file-bytes [path] (Files/readAllBytes (.toPath (io/file path))))

(def prospective-carry-schema :wm/prospective-carry-receipt-v1)

(defn- prospective-carry-receipt [carry]
  (cond
    (and (string? (:occurrence-id carry)) (set? (:universe carry)))
    {:schema prospective-carry-schema :status :present
     :occurrence-id (:occurrence-id carry) :universe (:universe carry)}

    (nil? carry)
    {:schema prospective-carry-schema :status :absent
     :reason :prospective-carry-not-retained}

    :else
    {:schema prospective-carry-schema :status :absent
     :reason :prospective-carry-incomplete}))

(def ^:private want-carry-receipt
  "The carry receipt of a want decision's dispatch: not an absent judge carry
  but a carry the want selection does not have (shot 5, S1 part 3f)."
  {:schema prospective-carry-schema :status :not-applicable
   :reason choice-facts/want-selection-keeps-no-prospective-carry})

(defn- valid-prospective-carry-receipt? [carry]
  (and (= prospective-carry-schema (:schema carry))
       (case (:status carry)
         :present (and (string? (:occurrence-id carry)) (set? (:universe carry)))
         (:absent :not-applicable) (keyword? (:reason carry))
         false)))
(defn- read-one [bytes]
  (with-open [r (PushbackReader. (StringReader. (String. ^bytes bytes "UTF-8")))]
    (let [eof (Object.) value (edn/read {:eof eof} r)]
      (require! (and (not (identical? value eof)) (identical? eof (edn/read {:eof eof} r)))
                :record-not-one-form {})
      value)))
(defn- git! [repo & args]
  (let [r (apply shell/sh "git" "-C" repo args)]
    (require! (zero? (:exit r)) :git-evidence-unavailable {:repository repo :arguments (vec args)})
    (str/trim (:out r))))
(defn- canonical [path] (.getCanonicalPath (io/file path)))

(defn token-observation-verification
  "Classify retained after-work measurements without conflating measured false
   with missing evidence. This diagnostic does not decide execution admission."
  [measurements]
  (let [measured (filter #(boolean? (get-in % [:result :observed])) measurements)
        present (filter #(true? (get-in % [:result :observed])) measured)]
    (cond
      (seq present) {:status :verified}
      (seq measured) {:status :refused :kind :after-token-not-observed
                      :measured-token-count (count measured)}
      :else {:status :refused :kind :after-token-evidence-unavailable})))

(defn capture
  "Retain the minted occurrence and declaration bytes before dispatch.
   No pre-side token mapping is inferred from interpretation facts."
  [{:keys [occurrence carry-occurrence-id universe prospective-carry declaration-reads before candidate-id
           precision-family selected-action]}]
  (retention/validate-occurrence occurrence)
  (require! (= selected-action (:action/value occurrence))
            :selected-enacted-action-mismatch {})
  (let [carry (or prospective-carry
                  (prospective-carry-receipt
                   {:occurrence-id carry-occurrence-id :universe universe}))
        _ (require! (valid-prospective-carry-receipt? carry)
                    :prospective-carry-receipt-invalid {})
        action-sha256 (identity/digest selected-action)
        action-identity (select-keys selected-action [:kind :id :target])
        observation-carrier
        {:schema :wm/selected-action-observation-carrier-v1
         :target (:target selected-action)
         :selected-action-sha256 action-sha256
         :observation-locators (or (:observation-locators selected-action) {})}]
    (cond-> {:schema :wm/d-task-dispatch-v1 :occurrence occurrence
     :prospective-carry carry
     :r6-candidate-occurrence candidate-id
     :candidate-to-minted-join
     {:schema :wm/selected-enacted-action-correspondence-v1
      :status :verified :identity action-identity
      :selected-action-sha256 action-sha256 :enacted-action-sha256 action-sha256}
     :selected-action-observation-carrier observation-carrier
     :before before :before-evidence :not-measured
     :precision-family (when precision-family
                         (precision-carry/validate-binding! precision-family occurrence))
     :declarations
     (mapv (fn [{:keys [path sha256]}]
             (let [bytes (file-bytes path)]
               (require! (= sha256 (sha bytes)) :declaration-changed-before-dispatch {:path path})
               {:path path :sha256 sha256 :snapshot-edn (String. bytes "UTF-8") :snapshot (read-one bytes)}))
           (distinct (map #(select-keys % [:path :sha256]) declaration-reads)))}
      (= :present (:status carry))
      (assoc :carry-occurrence-id (:occurrence-id carry)
             :universe (:universe carry)))))

(defn- token-authorities
  "Return declaration authorities first, using the selected-action carrier only
   where no declaration binds the same qualified token."
  [dispatch]
  (let [declared
        (vec
         (for [{:keys [snapshot sha256]} (:declarations dispatch)
               [token locator] (:locators snapshot)]
           {:token [(:target snapshot) token]
            :target (:target snapshot)
            :locator locator
            :declaration-sha256 sha256
            :schedule (cascade-sources/observation-schedule snapshot)}))
        declared-tokens (set (map :token declared))
        {:keys [target observation-locators selected-action-sha256]}
        (:selected-action-observation-carrier dispatch)
        carried
        (for [[qualified locator] observation-locators
              :when (and (= target (first qualified))
                         (not (contains? declared-tokens qualified)))]
          {:token qualified :target target :locator locator
           :selected-action-sha256 selected-action-sha256
           :schedule {:status :held :reason :observation-placement-not-declared}})]
    (concat declared carried)))

(defn artifact-tokens
  "Revision-pair C3/C4 affirmations. Other check classes remain explicit
   unavailable measurements; their declared locators are never modified."
  [dispatch repo commit]
  (vec
   (for [{:keys [token locator declaration-sha256 selected-action-sha256]}
         (token-authorities dispatch)
         :when (contains? (:universe dispatch) token)]
     (let [same-repo? (= (canonical repo) (canonical (io/file observation/repo-root (:repo locator))))
           class (:class locator)
           after-locator (assoc locator :sha commit)
           result (if (and same-repo? (#{:C3 :C4} class))
                    ((if (= class :C3) observation/check-path-exists observation/check-decl-in-file)
                     after-locator)
                    {:status :missing :kind (if same-repo? :revision-pair-reader-unavailable
                                                :different-artifact-repository)})]
       (cond-> {:token token
                :declared-locator locator
                :after-locator (when (and same-repo? (#{:C3 :C4} class)) after-locator)
                :result result}
         declaration-sha256 (assoc :declaration-sha256 declaration-sha256)
         selected-action-sha256 (assoc :selected-action-sha256 selected-action-sha256))))))

(defn prompt-binding [dispatch]
  (str "D_TASK_DISPATCH_SHA256: " (evidence/value-digest dispatch)))

(defn claim
  "Assemble a task claim from final artifact/review inputs. This is not admission."
  [{:keys [dispatch artifact-binding author-job review-job files repository route]}]
  (let [measurements (when (and (= route :fresh-author) (:commit artifact-binding))
                       (artifact-tokens dispatch repository (:commit artifact-binding)))
        observed-at (str (Instant/now))]
  {:schema :wm/d-task-enactment-v1 :authority authority :scope scope
   :enactment-grain :task :b-authority :declared-kernel-of-verified-macro-action
   :causal-attribution :independent-check-required
   :route (case route :recovery :deferred-completion route)
   :dispatch dispatch :artifact-binding artifact-binding
   :author-job author-job :review-job review-job :files (vec files)
   :repository repository
   :revision-pair {:before (get-in dispatch [:before :head])
                   :after (:commit artifact-binding) :before-evidence :not-measured}
   :after-token-evidence measurements
   ;; Completion time of this artifact measurement pass, not the build clock.
   :observed-at observed-at}))

(defn- verify-execution!
  "Verify minted identity, corroborated fresh artifact, independent review and
   revision-bound token affirmations. Must not transform model-misfit or unknown
   evidence into successful execution. Portfolio approval is not established.
   READ-JOB resolves the independently owned Agency job by its exact ID."
  [record expected read-job]
  (require! (= :wm/d-task-enactment-v1 (:schema record)) :record-schema-mismatch {})
  (require! (= (:authority record) authority) :authority-mismatch {})
  (require! (= (:scope record) scope) :authority-scope-mismatch {})
  (case (:route record)
    ;; Legacy claims remain readable, but neither spelling certifies execution.
    (:recovery :deferred-completion) (refuse! :deferred-artifact-not-fresh-execution {})
    :historical (refuse! :historical-verification-not-execution {})
    :binding-not-retained (refuse! :binding-not-retained {})
    :dispatch-not-retained (refuse! :dispatch-not-retained {})
    :fresh-author nil
    (refuse! :task-execution-incomplete {}))
  (let [{:keys [dispatch repository artifact-binding files revision-pair]} record
        occurrence (retention/validate-occurrence (:occurrence dispatch))
        enacted-action (:action/value occurrence)
        correspondence (:candidate-to-minted-join dispatch)
        author (read-job (get-in record [:author-job :job-id]))
        reviewer (read-job (get-in record [:review-job :job-id]))
        before (:before dispatch)
        final (:commit artifact-binding)]
    (require! (= occurrence (:occurrence expected)) :occurrence-mismatch {})
    (require! (= (:selected-action expected) enacted-action)
              :selected-enacted-action-mismatch {})
    ;; A judge dispatch carries the prospective token-belief domain and must
    ;; reproduce it exactly.  A want dispatch has no such carry, but it still
    ;; has a selected action, an implementation artifact and an independent
    ;; review.  Absence of the judge-only carrier must not erase that
    ;; selected/enacted correspondence.
    (when (= :present (get-in dispatch [:prospective-carry :status]))
      (require! (= (:carry-occurrence-id expected) (:carry-occurrence-id dispatch))
                :carry-occurrence-mismatch {})
      (require! (= (:universe expected) (:universe dispatch))
                :carry-domain-changed {}))
    (let [action-sha256 (identity/digest enacted-action)]
      (require! (and (= :wm/selected-enacted-action-correspondence-v1
                        (:schema correspondence))
                     (= :verified (:status correspondence))
                     (= (select-keys enacted-action [:kind :id :target])
                        (:identity correspondence))
                     (= action-sha256 (:selected-action-sha256 correspondence)
                                      (:enacted-action-sha256 correspondence)))
                :selected-enacted-correspondence-invalid {})
      ;; Pre-carrier retained records remain replayable. Every newly captured
      ;; dispatch contains the carrier and must reproduce it exactly.
      (when (contains? dispatch :selected-action-observation-carrier)
        (require! (= {:schema :wm/selected-action-observation-carrier-v1
                      :target (:target enacted-action)
                      :selected-action-sha256 action-sha256
                      :observation-locators (or (:observation-locators enacted-action) {})}
                     (:selected-action-observation-carrier dispatch))
                  :selected-action-observation-carrier-invalid {})))
    (require! (and (= :task (:enactment-grain record))
                   (= :declared-kernel-of-verified-macro-action (:b-authority record)))
              :kernel-authority-mismatch {})
    (require! (and (string? (:job-id author)) (string? (:job-id reviewer))
                   (= (:job-id author) (get-in record [:author-job :job-id]))
                   (= (:job-id reviewer) (get-in record [:review-job :job-id]))
                   (= "done" (:state author)) (= "done" (:state reviewer))
                   (string? (:agent-id author)) (string? (:agent-id reviewer))
                   (not= (:agent-id author) (:agent-id reviewer))
                   (not= (:job-id author) (:job-id reviewer))) :independent-jobs-unestablished {})
    (doseq [job [author reviewer]]
      (let [prompts (str/join "\n" (keep :text (filter #(= "prompt" (:type %)) (:events job))))]
        (require! (str/includes? prompts (prompt-binding dispatch))
                  :job-occurrence-binding-unestablished {:job-id (:job-id job)})))
    (let [prompts (str/join "\n" (keep :text (filter #(= "prompt" (:type %)) (:events reviewer))))]
      (require! (and (string? final) (str/includes? prompts final)
                     (str/includes? prompts (str "Repository: " repository)))
                :review-artifact-binding-unestablished {}))
    (require! (:valid? (execution/independent-review-evidence files reviewer))
              :independent-review-not-passed {})
    (require! (and (string? final) (re-matches #"[0-9a-f]{40}" final)
                   (= final (git! repository "rev-parse" (str final "^{commit}")))
                   (= repository (:repo before))
                   (= (:head before) (:before revision-pair))
                   (= final (:after revision-pair))
                   (= :not-measured (:before-evidence revision-pair))) :revision-pair-invalid {})
    (git! repository "merge-base" "--is-ancestor" (:head before) final)
    ;; Reuse the runner's check with the retained post-dispatch observation,
    ;; while independently re-resolving Git ancestry, commit and timestamps.
    (let [actual (execution/fresh-artifact-binding
                  {:repo-head-observation-fn
                   (fn [_] {:repo repository :head (:observed-head artifact-binding)
                            :observed-at-ms (:author-window-end-ms artifact-binding)})}
                  repository
                  {:repo repository :head (:pre-dispatch-head artifact-binding)
                   :observed-at-ms (:author-window-start-ms artifact-binding)} author)]
      (require! (and (:corroborates? actual) (= final (:commit actual))
                     (= (select-keys artifact-binding [:pre-dispatch-head :observed-head :commit
                                                      :author-window-start-ms :author-window-end-ms])
                        (select-keys actual [:pre-dispatch-head :observed-head :commit
                                            :author-window-start-ms :author-window-end-ms])))
                :fresh-artifact-unverified {}))
    (require! (= (:declaration-pins expected)
                 (mapv #(select-keys % [:path :sha256]) (:declarations dispatch)))
              :declaration-pins-mismatch {})
    (doseq [{:keys [sha256 snapshot snapshot-edn]} (:declarations dispatch)]
      (require! (and (string? snapshot-edn)
                     (= sha256 (sha (.getBytes ^String snapshot-edn "UTF-8")))
                     (= snapshot (read-one (.getBytes ^String snapshot-edn "UTF-8"))))
                :declaration-snapshot-mismatch {}))
    (let [precision-verification
          (when-let [family (:precision-family dispatch)]
            (precision-carry/validate-binding! family occurrence)
            (let [target (get-in family [:selected-action :target])
                  declarations (filter #(= target (get-in % [:snapshot :target]))
                                       (:declarations dispatch))]
              (cond
                (empty? declarations)
                {:status :refused :kind :precision-selected-declaration-unestablished}

                (not= 1 (count declarations))
                {:status :refused :kind :precision-selected-declaration-ambiguous}

                (not= (cascade-sources/observation-schedule
                       (:snapshot (first declarations)))
                      (get-in family [:observation-schedules target]))
                {:status :refused :kind :precision-observation-schedule-mismatch}

                :else {:status :verified :target target})))
          replayed (artifact-tokens dispatch repository final)
          affirmations (filter #(true? (get-in % [:result :observed])) replayed)
          present (set (map :token affirmations))
          observation-verification (token-observation-verification replayed)]
      (require! (= replayed (:after-token-evidence record)) :after-token-evidence-mismatch {})
      ;; A retained selected-target declaration makes its failed artifact
      ;; observation an execution failure. When no such declaration was
      ;; retained, preserve that independent precision/observation refusal
      ;; without erasing the verified action, artifact and review authority.
      (when (and (not= :not-applicable
                        (get-in dispatch [:prospective-carry :status]))
                 (not= :precision-selected-declaration-unestablished
                       (:kind precision-verification))
                 (empty? present))
        (refuse! :after-token-evidence-unavailable {}))
      {:status :admitted :authority authority :scope verified-scope
       :occurrence occurrence :carry-occurrence-id (:carry-occurrence-id dispatch)
       :candidate-to-minted-join correspondence
       :r6-candidate-occurrence (:r6-candidate-occurrence dispatch)
       :enactment-grain :task :b-authority :declared-kernel-of-verified-macro-action
       :declared-action (:action/value occurrence)
       :revision-pair revision-pair :before-evidence :not-measured
       :present present :absent #{} :unknown (set/difference (:universe dispatch) present)
       :precision-verification precision-verification
       :token-observation-verification observation-verification
       :causal-attribution :independent-check-required
       :precision-family (when-let [family (:precision-family dispatch)]
                           (precision-carry/validate-binding! family occurrence))
       :record-sha256 (evidence/value-digest record)})))

(defn- verify-with-identity! [record expected read-job]
  (let [receipt (retention/occurrence-identity-receipt (get-in record [:dispatch :occurrence]))
        modes (:matched-print-namespace-maps receipt)]
    (if (seq modes)
      ;; Legacy prompt/dispatch hashes used the same ambient printer as the
      ;; occurrence. Replay only recognized modes that match the stored action
      ;; digest, and require ALL existing execution checks in the chosen mode.
      (loop [[mode & more] modes]
        (let [result (try {:verification (identity/with-printer
                                         mode #(verify-execution! record expected read-job))}
                          (catch clojure.lang.ExceptionInfo e {:error e}))]
          (if-let [error (:error result)]
            (if (seq more) (recur more) (throw error))
            (assoc result :identity-verification
                   (assoc receipt :execution-print-namespace-maps mode)))))
      {:verification (verify-execution! record expected read-job)
       :identity-verification receipt})))

(defn verify!
  "Verify execution unchanged; legacy records replay their verified printer
   mode rather than inheriting the reader's CLI/server print settings."
  [record expected read-job]
  (:verification (verify-with-identity! record expected read-job)))

(defn verify [record expected read-job]
  (try (verify! record expected read-job)
       (catch clojure.lang.ExceptionInfo e
         (if-let [kind (:d-predecessor/refusal (ex-data e))]
           {:status :refused :authority authority :scope scope :kind kind}
           {:status :invalid :authority authority :scope scope
            :kind :verification-input-invalid :detail (ex-data e)}))))

(defn- record-file [root occurrence]
  (retention/validate-occurrence occurrence)
  (io/file root (str (:action/id occurrence) ".edn")))
(defn write-claim! [root record]
  (let [f (record-file root (get-in record [:dispatch :occurrence]))
        text (str (pr-str record) "\n")]
    (io/make-parents f)
    (Files/write (.toPath f) (.getBytes text "UTF-8")
                 (into-array StandardOpenOption [StandardOpenOption/CREATE_NEW StandardOpenOption/WRITE]))
    {:path (.getCanonicalPath f) :sha256 (sha (.getBytes text "UTF-8"))}))
(defn read-predecessor [root expected read-job]
  (if-not (:occurrence expected)
    {:status :refused :authority authority :scope scope :kind :carry-no-predecessor}
    (let [f (record-file root (:occurrence expected))]
      (if-not (.isFile f)
        {:status :refused :authority authority :scope scope :kind :carry-no-predecessor}
        (try (let [bytes (file-bytes f)]
               (assoc (verify (read-one bytes) expected read-job)
                      :source {:path (.getCanonicalPath f) :sha256 (sha bytes)}))
             (catch Exception _ {:status :invalid :authority authority :scope scope
                                 :kind :predecessor-record-unreadable}))))))

(defn agency-job [job-id]
  (require! (and (string? job-id) (re-matches #"[A-Za-z0-9_-]+" job-id))
            :job-id-invalid {})
  (let [r (http/get (str "http://localhost:7070/api/alpha/invoke/jobs/" job-id)
                    {:timeout 10000 :throw false})]
    (require! (= 200 (:status r)) :agency-job-unavailable {:job-id job-id})
    (:job (json/parse-string (:body r) true))))

(defn context
  "The D-task context of DECISION's selected action. A meta-algorithm action is
   refused first (it reads only the action). A want decision is answered next,
   before any judge key is read: its carry receipt is `want-carry-receipt`
   and it has no :precision-family (the want :beta is not a precision family
   binding). A judge decision reads its certificate's prospective carry and
   precision family as before."
  [decision occurrence declaration-reads]
  (let [candidate-id (or (:r6-candidate-occurrence decision)
                         (:selected/occurrence-id decision))
        pins (vec (distinct (map #(select-keys % [:path :sha256]) declaration-reads)))]
    (cond
      (= :algorithm (get-in decision [:action :kind]))
      {:status :refused :reason :meta-algorithm-wrong-route
       :required-route :dedicated-meta-self-heal}

      (choice-facts/want-decision? decision)
      {:occurrence occurrence :selected-action (:action decision)
       :prospective-carry want-carry-receipt
       :candidate-id candidate-id
       :candidate-to-minted-join :not-established
       :declaration-pins pins}

      :else
      (let [carry-receipt (prospective-carry-receipt
                           (get-in decision [:selection-certificate :token-belief-stage
                                             :prospective-carry]))]
        ;; key order as before part 3f, so a judge context prints identically
        (cond->
         {:occurrence occurrence :selected-action (:action decision)
          :prospective-carry carry-receipt
          :precision-family (get-in decision [:selection-certificate :precision-family])
          :candidate-id candidate-id
          :candidate-to-minted-join :not-established
          :declaration-pins pins}
          (= :present (:status carry-receipt))
          (assoc :carry-occurrence-id (:occurrence-id carry-receipt)
                 :universe (:universe carry-receipt)))))))

(defn produce! [root inputs expected read-job]
  (let [record (claim inputs)
        verification (verify record expected read-job)
        source (write-claim! root record)]
    {:authority authority :scope (:scope verification)
     :verification verification :source source}))

(defn capture-result [inputs]
  (try {:status :captured :dispatch (capture inputs)}
       (catch Exception e
         {:status :refused :authority authority :scope scope
          :kind (or (:d-predecessor/refusal (ex-data e)) :dispatch-evidence-unavailable)})))

(defn complete! [root captured expected data read-job]
  (if (:historical? data)
    {:status :refused :authority authority :scope scope
     :kind :historical-verification-not-execution}
    (if-not (= :captured (:status captured))
      (or captured {:status :refused :authority authority :scope scope
                    :kind :dispatch-evidence-unavailable})
      (case (get-in captured [:dispatch :prospective-carry :status])
        :absent
        {:status :unavailable :authority authority :scope scope
         :kind :prospective-carry-unavailable
         :prospective-carry (get-in captured [:dispatch :prospective-carry])}
        ;; A want dispatch has no judge-only prospective carry.  That makes
        ;; token-carrier measurement inapplicable; it does not make the
        ;; selected action, fresh artifact and independent review
        ;; unverifiable.  Produce the ordinary enactment record below.
        :not-applicable
        (let [inputs {:dispatch (:dispatch captured)
                      :artifact-binding (:artifact-binding data)
                      :author-job (:author-job data) :review-job (:review-job data)
                      :files (:files data) :repository (get-in data [:artifact-binding :repo])
                      :route (cond
                               (#{:recovery :deferred-completion} (:dispatch-route data)) :deferred-completion
                               (nil? (:commit data)) :incomplete
                               (nil? (:artifact-binding data)) :binding-not-retained
                               (= :fresh-author (:dispatch-route data)) :fresh-author
                               :else :dispatch-not-retained)}]
          (try (produce! root inputs expected read-job)
               (catch Exception e
                 {:status :refused :authority authority :scope scope
                  :kind (or (:d-predecessor/refusal (ex-data e))
                            :task-evidence-unavailable)})))
        (let [inputs {:dispatch (:dispatch captured)
                    :artifact-binding (:artifact-binding data)
                    :author-job (:author-job data) :review-job (:review-job data)
                    :files (:files data) :repository (get-in data [:artifact-binding :repo])
                    :route (cond
                             (#{:recovery :deferred-completion} (:dispatch-route data)) :deferred-completion
                             (nil? (:commit data)) :incomplete
                             (nil? (:artifact-binding data)) :binding-not-retained
                             (= :fresh-author (:dispatch-route data)) :fresh-author
                             :else :dispatch-not-retained)}]
          (try (produce! root inputs expected read-job)
               (catch Exception e
                 {:status :refused :authority authority :scope scope
                  :kind (or (:d-predecessor/refusal (ex-data e)) :task-evidence-unavailable)})))))))

(def observation-authority :d-task-token-observations-v2)
(def observation-scope
  {:certifies :revision-bound-checkable-observations
   :does-not-establish #{:causal-attribution :mission-completion
                        :belief-conditioning :machine-enactment-correspondence}})

(defn- checked-observation [locator]
  (case (:class locator)
    :C3 (observation/check-path-exists locator)
    :C4 (observation/check-decl-in-file locator)
    {:status :missing :kind :revision-pair-reader-unavailable}))

(defn- observation-value [result]
  (if (boolean? (:observed result))
    (:observed result)
    {:status :missing :kind (or (:kind result) :observation-unavailable)}))

(defn- signed-observations [record]
  (let [dispatch (:dispatch record)
        rows (group-by :token (:after-token-evidence record))
        authorities (group-by :token (token-authorities dispatch))
        final (get-in record [:revision-pair :after])]
    (into
     (sorted-map-by #(compare (pr-str %1) (pr-str %2)))
     (for [[_ _ :as qualified] (sort-by pr-str (:universe dispatch))]
       (let [matches-authority (get authorities qualified)
             _ (require! (seq matches-authority)
                         :observation-token-unbound {:token qualified})
             _ (require! (= 1 (count matches-authority))
                         :observation-declaration-ambiguous {:token qualified})
             {:keys [locator declaration-sha256 selected-action-sha256 schedule]}
             (first matches-authority)
             matches (get rows qualified)
             _ (require! (<= (count matches) 1) :observation-token-ambiguous {:token qualified})
             measurement (first matches)
             result (or (:result measurement) {:status :missing :kind :no-locator})
             _ (when (boolean? (:observed result))
                 (require! (and (= final (get-in result [:evidence :resolved-sha]))
                                (if declaration-sha256
                                  (= declaration-sha256 (:declaration-sha256 measurement))
                                  (= selected-action-sha256
                                     (:selected-action-sha256 measurement)
                                     (get-in dispatch
                                             [:candidate-to-minted-join
                                              :selected-action-sha256])))
                                (= locator (:declared-locator measurement)))
                           :observation-artifact-binding-mismatch {:token qualified}))
             ;; A revision-pair measurement is NOT the pinned historical proposition.
             ;; Preserve both questions, including missing historical revisions.
             historical? (and (string? (:sha locator)) (not= "HEAD" (:sha locator)))
             meaning (cond-> {:token qualified :locator locator}
                       declaration-sha256 (assoc :declaration-sha256 declaration-sha256)
                       selected-action-sha256
                       (assoc :selected-action-sha256 selected-action-sha256))]
         [qualified
          (cond-> {:meaning meaning :meaning-sha256 (evidence/value-digest meaning)
                   :schedule schedule :schedule-sha256 (evidence/value-digest schedule)
                   :artifact-observation {:temporal-scope :artifact-revision
                                          :artifact-sha final :observed (observation-value result)
                                          :measurement measurement
                                          :evidence-sha256 (evidence/value-digest result)}
                   :consumption :not-authorized}
            historical?
            (assoc :declared-revision-observation
                   (let [historical (checked-observation locator)]
                     {:temporal-scope :declared-revision :locator locator
                      :observed (observation-value historical) :result historical
                      :evidence-sha256 (evidence/value-digest historical)})))])))))

(defn verify-observations-v2
  "Opt-in signed observations, with unchanged v1 execution verification first.
   V1 producers/readers and their byte representation remain untouched. This
   projection grants no scheduled conditioning or causal authority."
  [record expected read-job]
  (try
    (let [{execution :verification identity-receipt :identity-verification}
          (verify-with-identity! record expected read-job)]
      {:schema :wm/d-task-token-observations-v2
       :occurrence-identity-verification identity-receipt :status :admitted
       :authority observation-authority :scope observation-scope
       :execution-verification execution
       :occurrence (:occurrence execution)
       :carry-occurrence-id (:carry-occurrence-id execution)
       :universe (get-in record [:dispatch :universe])
       :revision-pair (:revision-pair record)
       :record-sha256 (evidence/value-digest record)
       :observations (signed-observations record)
       :causal-attribution :independent-check-required
       :consumption :not-authorized})
    (catch clojure.lang.ExceptionInfo e
      {:schema :wm/d-task-token-observations-v2
       :status :refused :authority observation-authority :scope observation-scope
       :kind (or (:d-predecessor/refusal (ex-data e)) :observation-input-invalid)
       :detail (ex-data e)})))

(defn read-observations-v2
  "Read only the previous attempt's exact action file; keep the v1 reader unchanged."
  [root expected read-job]
  (let [missing {:schema :wm/d-task-token-observations-v2 :status :refused
                 :authority observation-authority :scope observation-scope
                 :kind :carry-no-predecessor}]
    (if-not (:occurrence expected)
      missing
      (try
        (let [f (record-file root (:occurrence expected))]
          (if-not (.isFile f) missing
            (let [bytes (file-bytes f)]
              (assoc (verify-observations-v2 (read-one bytes) expected read-job)
                     :source {:path (.getCanonicalPath f) :sha256 (sha bytes)}))))
        (catch Exception _ (assoc missing :status :invalid :kind :predecessor-record-unreadable))))))
