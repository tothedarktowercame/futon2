(ns futon2.aif.wm-effect-inventory
  "Syntactic candidate inventory for state-changing calls in the reachable WM
  namespace surface.  Detection is intentionally broader than admission:
  every candidate still needs a gateway identity and disposition."
  (:require [clojure.set :as set]
            [clojure.string :as str])
  (:import [java.security MessageDigest]))

(def candidate-patterns
  [[:filesystem-write
    #"\((spit|io/writer|io/output-stream|Files/write|Files/move|Files/delete|Files/deleteIfExists)(?:\s|\.)"]
   [:process-launch
    #"\((shell/sh|clojure\.java\.shell/sh|ProcessBuilder\.)(?:\s|\))"]
   [:network-write
    #"\((http/post|http/put|http/delete|client/post|client/put|client/delete)(?:\s|\))"]
   [:agent-dispatch
    #"\((ask-agent|ask-agent-async|dispatch!|invoke-agent)(?:\s|\))"]])

(def dispositions
  #{:preserve :build :retract :infrastructure :residual})

(def reviewed-namespace-policies
  {'futon2.aif.meta-self-heal-production
   {:gateway/id :wm.gateway/dark-self-heal
    :disposition :retract
    :condition :self-heal-disabled?
    :reason "autonomous repair effects are dark and unreachable from ordinary clicks"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P08"}
   'futon2.aif.tripwire
   {:gateway/id :wm.gateway/tripwire-infrastructure
    :disposition :infrastructure
    :reason "tripwire probes, stop-line parking, and notices observe or halt but do not select work"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P01-P03"}
   'futon2.aif.incident-report
   {:gateway/id :wm.gateway/incident-evidence-write :disposition :infrastructure
    :reason "persists the bounded human-readable report after a stop"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P03"}
   'futon2.aif.realized-recording
   {:gateway/id :wm.gateway/realized-evidence-write :disposition :infrastructure
    :reason "persists the realized-outcome evidence envelope"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P05"}
   'futon2.aif.registered-run-telemetry
   {:gateway/id :wm.gateway/provenance-read :disposition :infrastructure
    :reason "reads repository provenance for registered run telemetry"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P05"}
   'futon2.aif.repair-discharge-receipt
   {:gateway/id :wm.gateway/discharge-evidence-write :disposition :infrastructure
    :reason "publishes a deterministic receipt derived from the immutable resolution store"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P03"}
   'futon2.aif.run-record-io
   {:gateway/id :wm.gateway/run-record-write :disposition :infrastructure
    :reason "atomically persists the production run record"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P05"}
   'futon2.aif.terminal-publication-receipt
   {:gateway/id :wm.gateway/terminal-receipt-write :disposition :infrastructure
    :reason "writes a post-run sidecar without modifying the run record"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P05"}
   'futon2.aif.wm.delivery-failure-evidence
   {:gateway/id :wm.gateway/delivery-failure-write :disposition :infrastructure
    :reason "retains content-addressed delivery-failure evidence"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P04-P05"}
   'futon2.aif.wm.execution-journal
   {:gateway/id :wm.gateway/execution-journal-write :disposition :infrastructure
    :reason "appends identity-bound cascade execution evidence"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P04-P05"}
   'futon2.aif.write-stamp
   {:gateway/id :wm.gateway/write-attribution :disposition :infrastructure
    :reason "appends click ownership for an already occurring write"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P05"}
   'futon2.aif.outer-state
   {:gateway/id :wm.gateway/task-state-store :disposition :preserve
    :reason "persists the outer task trial and learning state"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md A02,A11"}
   'futon2.aif.kinds.store
   {:gateway/id :wm.gateway/kinds-state-store :disposition :build
    :reason "persists the aligned kinds state under checked updates"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md A01-A11"}
   'futon2.aif.cascade-habit-store
   {:gateway/id :wm.gateway/cascade-learning-store :disposition :preserve
    :reason "persists learned cascade habit counts without selecting an action"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md A11"}
   'futon2.aif.temporal-update
   {:gateway/id :wm.gateway/temporal-update-store :disposition :preserve
    :reason "persists a source-pinned temporal model update"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md A11"}
   'futon2.aif.outer-learning-manifest
   {:gateway/id :wm.gateway/learning-manifest-write :disposition :preserve
    :reason "persists the versioned outer-learning manifest"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md A11"}
   'futon2.aif.meta-injury-store
   {:gateway/id :wm.gateway/injury-observation-store :disposition :infrastructure
    :reason "retains typed injury observations for external repair"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P03"}
   'futon2.aif.observation-label-store
   {:gateway/id :wm.gateway/observation-label-store :disposition :infrastructure
    :reason "retains independently reviewable observation labels"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md A09,P05"}
   'futon2.aif.outer-refusal-index
   {:gateway/id :wm.gateway/refusal-index-write :disposition :infrastructure
    :reason "indexes typed refusals without changing the selected policy"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P05"}
   'futon2.aif.pattern-graph-pin
   {:gateway/id :wm.gateway/pattern-graph-pin-write :disposition :infrastructure
    :reason "pins retrieval input bytes and graph provenance"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P06"}
   'futon2.aif.reading-policy-class-history-index
   {:gateway/id :wm.gateway/reading-history-index-write :disposition :infrastructure
    :reason "indexes prior reading-policy classes for observation"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P06"}
   'futon2.aif.selected-target-reading
   {:gateway/id :wm.gateway/selected-reading-evidence :disposition :infrastructure
    :reason "runs the reading validator and retains its source-pinned evidence"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P06"}
   'futon2.aif.target-reading-registry
   {:gateway/id :wm.gateway/target-reading-registry :disposition :infrastructure
    :reason "persists the target-reading registry; matcher offsets are not effects"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P06"}
   'futon2.aif.selection-record
   {:gateway/id :wm.gateway/selection-record-write :disposition :infrastructure
    :reason "records an already-computed selection and its index"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P05"}
   'futon2.aif.trace
   {:gateway/id :wm.gateway/trace-provenance-read :disposition :infrastructure
    :reason "reads repository identity while constructing the trace"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P05"}
   'futon2.aif.flight-runner
   {:gateway/id :wm.gateway/selected-handoff-dispatch :disposition :preserve
    :reason "dispatches and checks the selected handoff process"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P04"}
   'futon2.aif.full-loop-cohort
   {:gateway/id :wm.gateway/cohort-evidence-write :disposition :infrastructure
    :reason "retains cohort receipts and human-readable reports"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P04-P05"}
   'futon2.aif.interpretation-job
   {:gateway/id :wm.gateway/interpretation-job :disposition :infrastructure
    :reason "dispatches and retains bounded pattern-interpretation work"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P06"}
   'futon2.aif.interpretation-request
   {:gateway/id :wm.gateway/interpretation-request :disposition :infrastructure
    :reason "pins source provenance and exchanges one bounded interpretation request"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P06"}
   'futon2.aif.ticket-readiness
   {:gateway/id :wm.gateway/ticket-readiness-evidence :disposition :infrastructure
    :reason "reads source provenance and persists ticket-readiness evidence"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P02,P06"}
   'futon2.aif.want-interpretation
   {:gateway/id :wm.gateway/want-interpretation-write :disposition :infrastructure
    :reason "persists the bounded interpretation used to form candidates"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P06"}
   'futon2.aif.wm.cascade-continuation
   {:gateway/id :wm.gateway/cascade-continuation-evidence :disposition :infrastructure
    :reason "seals continuation attempt and discharge evidence"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P04-P05"}
   'futon2.aif.ticket-publication-io
   {:gateway/id :wm.gateway/ticket-publication-write :disposition :infrastructure
    :reason "atomically publishes the selected ticket artefact"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P04"}
   'futon2.aif.medic-ticket-closure
   {:gateway/id :wm.gateway/external-repair-only :disposition :retract
    :reason "automatic source staging and commit are excluded from ordinary clicks"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P03,P08"}
   'futon2.aif.out-of-band-fix
   {:gateway/id :wm.gateway/external-repair-only :disposition :retract
    :reason "out-of-band source and dependency edits require external repair authority"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P03,P08"}
   'futon2.aif.repair-evaluators
   {:gateway/id :wm.gateway/external-repair-only :disposition :retract
    :reason "repair driver construction and evaluation are excluded from ordinary clicks"
    :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P03,P08"}})

(defn- sha256-text [text]
  (let [digest (MessageDigest/getInstance "SHA-256")]
    (.update digest (.getBytes ^String text "UTF-8"))
    (apply str (map #(format "%02x" (bit-and 255 %)) (.digest digest)))))

(defn candidates-in-text [namespace path source-sha text]
  (->> (str/split-lines text)
       (map-indexed vector)
       (mapcat
        (fn [[index line]]
          (for [[effect-class pattern] candidate-patterns
                :when (re-find pattern line)]
            {:effect/id [namespace (inc index) effect-class (sha256-text line)]
             :effect/class effect-class
             :namespace namespace
             :path path
             :source-sha256 source-sha
             :line (inc index)
             :line-sha256 (sha256-text line)
             :source line
             :gateway/id nil
             :disposition nil})))
       vec))

(defn produce [root namespace-surfaces]
  (let [candidates
        (mapcat (fn [{:keys [surface/id path sha256]}]
                  (candidates-in-text id path sha256
                                      (slurp (java.io.File. root path))))
                namespace-surfaces)]
    {:schema/id :wm.aligned-build/effect-candidate-inventory-v1
     :boundary {:included :syntactic-candidates-in-reachable-clojure-namespaces
                :not-included [:macroexpansion :reflective-jvm-effects
                               :shell-launcher-effects :transitive-library-effects]}
     :candidates (vec candidates)
     :counts {:total (count candidates)
              :by-class (frequencies (map :effect/class candidates))}
     :coverage {:status :incomplete
                :all-candidates-classified false
                :reason :gateway-identities-and-dispositions-not-yet-assigned}}))

(defn check [inventory]
  (let [candidates (:candidates inventory)
        ids (map :effect/id candidates)
        clauses {:schema (= :wm.aligned-build/effect-candidate-inventory-v1
                            (:schema/id inventory))
                 :unique-identities (= (count ids) (count (set ids)))
                 :source-pinned (every? #(re-matches #"[0-9a-f]{64}"
                                                     (:source-sha256 %))
                                        candidates)
                 :gateway-assigned (every? (comp some? :gateway/id) candidates)
                 :disposition-assigned (every? (comp some? :disposition) candidates)
                 :coverage-complete (= :complete (get-in inventory [:coverage :status]))}]
    {:valid? (every? true? (vals clauses))
     :clauses clauses
     :counts (:counts inventory)}))

(defn review-ledger
  "Join decisions to candidates by exact effect identity.  Missing and surplus
  decisions are both visible; neither is silently dropped."
  [inventory decisions]
  (let [candidate-ids (set (map :effect/id (:candidates inventory)))
        decision-ids (set (keys decisions))
        rows (mapv (fn [candidate]
                     (let [decision (get decisions (:effect/id candidate))]
                       (merge candidate decision
                              {:review/status (if decision :decided :pending)})))
                   (:candidates inventory))]
    {:schema/id :wm.aligned-build/effect-review-ledger-v1
     :inventory-digest (sha256-text
                        (pr-str (mapv #(select-keys % [:effect/id
                                                      :source-sha256
                                                      :line-sha256])
                                      (:candidates inventory))))
     :rows rows
     :missing-decision-ids (vec (sort (set/difference candidate-ids decision-ids)))
     :surplus-decision-ids (vec (sort (set/difference decision-ids candidate-ids)))}))

(defn reviewed-namespace-decisions [inventory facts]
  (into {}
        (keep (fn [{:keys [effect/id namespace]}]
                (when-let [{:keys [condition] :as policy}
                           (get reviewed-namespace-policies namespace)]
                  (when (or (nil? condition) (true? (get facts condition)))
                    [id (dissoc policy :condition)]))))
        (:candidates inventory)))

(defn check-review-ledger [ledger]
  (let [rows (:rows ledger)
        clauses
        {:schema (= :wm.aligned-build/effect-review-ledger-v1
                    (:schema/id ledger))
         :inventory-digest-pinned (boolean
                                   (re-matches #"[0-9a-f]{64}"
                                               (:inventory-digest ledger)))
         :no-missing-decisions (empty? (:missing-decision-ids ledger))
         :no-surplus-decisions (empty? (:surplus-decision-ids ledger))
         :all-gateways-named (every? (comp some? :gateway/id) rows)
         :all-dispositions-allowed (every? #(contains? dispositions
                                                       (:disposition %))
                                            rows)
         :all-reasons-present (every? #(and (string? (:reason %))
                                            (not (str/blank? (:reason %))))
                                      rows)}]
    {:valid? (every? true? (vals clauses))
     :clauses clauses
     :counts {:rows (count rows)
              :pending (count (filter #(= :pending (:review/status %)) rows))
              :decided (count (filter #(= :decided (:review/status %)) rows))}}))
