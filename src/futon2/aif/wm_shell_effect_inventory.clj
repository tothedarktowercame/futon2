(ns futon2.aif.wm-shell-effect-inventory
  "Fail-visible syntactic inventory for effects in the sanctioned shell
  launcher chain.  This complements, and does not widen, the Clojure census."
  (:require [clojure.set :as set]
            [clojure.string :as str])
  (:import [java.security MessageDigest]))

(def command-pattern
  #"(?:^|[;&|()]\s*)(curl|python3|clojure|bb|java|git|jcmd|emacsclient|nice|lake|tee|rm|mkdir|tail|sed)\b")

(def script-command-pattern
  #"(?:^\s*|[;&|()]\s*)(\"\$[A-Z_]+/[^\"]+\.sh\"|\./[^\s]+\.sh)")

(defn- sha256-text [text]
  (let [digest (MessageDigest/getInstance "SHA-256")]
    (.update digest (.getBytes ^String text "UTF-8"))
    (apply str (map #(format "%02x" (bit-and 255 %)) (.digest digest)))))

(defn- inside-simple-quotes? [line index]
  (let [prefix (subs line 0 index)
        unescaped (fn [ch]
                    (count (re-seq (re-pattern (str "(?<!\\\\)" ch)) prefix)))
        double-open? (odd? (unescaped "\\\""))
        after-double (subs prefix (inc (.lastIndexOf prefix "\"")))]
    (or (odd? (unescaped "'"))
        (and double-open? (not (str/includes? after-double "$("))))))

(defn- command-matches [line]
  (let [matcher (re-matcher command-pattern line)]
    (loop [out []]
      (if (.find matcher)
        (recur (cond-> out
                 (not (inside-simple-quotes? line (.start matcher)))
                 (conj (.group matcher 1))))
        out))))

(defn candidates-in-text [path source-sha text]
  (->> (str/split-lines text)
       (map-indexed vector)
       (mapcat
        (fn [[index line]]
          (when-not (str/starts-with? (str/triml line) "#")
           (let [line-number (inc index)
                line-sha (sha256-text line)
                base {:path path :source-sha256 source-sha
                      :line line-number :line-sha256 line-sha :source line}
                named-commands (command-matches line)
                script-commands (for [[_ command] (re-seq script-command-pattern line)] command)
                commands (for [command (concat named-commands script-commands)]
                           (assoc base
                                  :effect/id [path line-number :process-launch
                                              command line-sha]
                                  :effect/class :process-launch
                                  :command command))
                network (when (and (str/includes? line "curl")
                                   (re-find #"(?:-X|--request)\s+POST" line))
                          [(assoc base
                                  :effect/id [path line-number :network-write line-sha]
                                  :effect/class :network-write)])
                writes (when (and (not (re-find #">\s*/dev/null\b" line))
                                  (or (re-find #"(?<![0-9])>(?!&)\s*[^&]" line)
                                      (re-find #"\btee\s+[^|]" line)
                                      (re-find #"\brm\s+-[^\s]*f" line)))
                         [(assoc base
                                 :effect/id [path line-number :filesystem-write line-sha]
                                 :effect/class :filesystem-write)])]
            (concat commands network writes)))))
       vec))

(defn produce [root paths]
  (let [candidates
        (mapcat (fn [path]
                  (let [file (java.io.File. root path)
                        text (slurp file)]
                    (candidates-in-text path (sha256-text text) text)))
                paths)]
    {:schema/id :wm.aligned-build/shell-effect-candidate-inventory-v1
     :entrypoint-chain (vec paths)
     :boundary {:included :named-commands-redirections-and-literal-posts
                :not-included [:general-shell-expansion :eval-generated-commands
                               :effects-inside-invoked-programs]}
     :candidates (vec candidates)
     :counts {:total (count candidates)
              :by-class (frequencies (map :effect/class candidates))}
     :coverage {:status :incomplete
                :reason :shell-candidates-not-yet-dispositioned}}))

(defn check [inventory]
  (let [rows (:candidates inventory)
        ids (map :effect/id rows)
        clauses {:schema (= :wm.aligned-build/shell-effect-candidate-inventory-v1
                            (:schema/id inventory))
                 :nonempty (boolean (seq rows))
                 :unique-identities (= (count ids) (count (set ids)))
                 :sources-pinned (every? #(re-matches #"[0-9a-f]{64}"
                                                      (:source-sha256 %)) rows)
                 :all-gateways-named (every? (comp some? :gateway/id) rows)
                 :all-dispositions-assigned (every? (comp some? :disposition) rows)
                 :coverage-complete (= :complete (get-in inventory [:coverage :status]))}]
    {:valid? (every? true? (vals clauses)) :clauses clauses
     :counts (:counts inventory)}))

(def dispositions
  #{:preserve :build :retract :infrastructure :residual})

(def ^:private qualified-wrapper-source
  "86e3ab748b3aefc48dbb1986503566edf50ba33c93e716f85f1bb754f0056604")

(def qualified-wrapper-policies
  {36 {:gateway/id :wm.gateway/runtime-preflight :disposition :infrastructure
       :reason "checks runtime makeup and the disabled self-heal condition"}
   46 {:gateway/id :wm.gateway/lean-preflight :disposition :infrastructure
       :reason "kernel-checks the operational evidence module before execution"}
   47 {:gateway/id :wm.gateway/clojure-preflight :disposition :infrastructure
       :reason "runs the bounded qualification tests before execution"}
   61 {:gateway/id :wm.gateway/runtime-preflight :disposition :infrastructure
       :reason "rechecks runtime makeup immediately before delegated execution"}
   63 {:gateway/id :wm.gateway/roster-evidence-write :disposition :infrastructure
       :reason "captures the pre-run Agency roster in the evidence directory"}
   64 {:gateway/id :wm.gateway/source-head-evidence-write :disposition :infrastructure
       :reason "captures the exact futon2 source head in the evidence directory"}
   66 {:gateway/id :wm.gateway/authorized-click-execution :disposition :preserve
       :reason "delegates the one operator-authorized click to the canonical launcher"}
   [67 :process-launch]
   {:gateway/id :wm.gateway/transcript-capture :disposition :infrastructure
    :reason "copies delegated output into the evidence transcript"}
   [67 :filesystem-write]
   {:gateway/id :wm.gateway/transcript-capture :disposition :infrastructure
    :reason "persists the delegated output transcript"}
   70 {:gateway/id :wm.gateway/exit-code-evidence-write :disposition :infrastructure
       :reason "persists the delegated click exit code"}})

(def ^:private delegated-launcher-source
  "ddffabbf3ed94efad2b8cf2f8b1996c4c75ce1e30cdfb31d779077f4243eac42")

(def delegated-launcher-policies
  {71 {:gateway/id :wm.gateway/operator-help :disposition :infrastructure
       :reason "prints the launcher's bounded operator help"}
   112 {:gateway/id :wm.gateway/agency-readiness-probe :disposition :infrastructure
        :reason "checks that the Agency service is reachable before admission"}
   129 {:gateway/id :wm.gateway/park-contract-probe :disposition :infrastructure
        :reason "posts deliberately invalid input to verify fail-closed parking"}
   143 {:gateway/id :wm.gateway/click-budget-probe :disposition :infrastructure
        :reason "reads and parses the click service budget before admission"}
   214 {:gateway/id :wm.gateway/provenance-freshness-probe :disposition :infrastructure
        :reason "runs the bounded Giraffe provenance freshness probe"}
   222 {:gateway/id :wm.gateway/provenance-probe-parser :disposition :infrastructure
        :reason "extracts freshness from the provenance probe output"}
   223 {:gateway/id :wm.gateway/provenance-probe-parser :disposition :infrastructure
        :reason "extracts the newest verified run from the provenance probe output"}
   224 {:gateway/id :wm.gateway/provenance-probe-parser :disposition :infrastructure
        :reason "extracts the adapter digest from the provenance probe output"}
   260 {:gateway/id :wm.gateway/jvm-readiness-probe :disposition :infrastructure
        :reason "locates the bounded runtime JVM before admission"}
   279 {:gateway/id :wm.gateway/jvm-readiness-probe :disposition :infrastructure
        :reason "requests garbage collection before measuring JVM headroom"}
   284 {:gateway/id :wm.gateway/jvm-readiness-probe :disposition :infrastructure
        :reason "reads JVM heap information for the admission check"}
   289 {:gateway/id :wm.gateway/jvm-readiness-parser :disposition :infrastructure
        :reason "parses JVM headroom from the bounded readiness output"}
   392 {:gateway/id :wm.gateway/roster-readiness-probe :disposition :infrastructure
        :reason "reads the Agency roster used by seat admission"}
   413 {:gateway/id :wm.gateway/roster-readiness-parser :disposition :infrastructure
        :reason "parses required seat readiness from the roster"}
   424 {:gateway/id :wm.gateway/click-idle-probe :disposition :infrastructure
        :reason "refuses admission while another click is running"}
   465 {:gateway/id :wm.gateway/wiring-proof-input :disposition :infrastructure
        :reason "writes the temporary source for the bounded wiring proof"}
   505 {:gateway/id :wm.gateway/wiring-proof-evaluation :disposition :infrastructure
        :reason "evaluates and selects the result of the bounded wiring proof"}
   506 {:gateway/id :wm.gateway/wiring-proof-input :disposition :infrastructure
        :reason "removes the temporary wiring proof source after evaluation"}
   550 {:gateway/id :wm.gateway/stop-line-evidence-parser :disposition :infrastructure
        :reason "extracts the stop-line count reported as admission evidence"}
   564 {:gateway/id :wm.gateway/seat-quota-probe :disposition :infrastructure
        :reason "selects the bounded response from an optional seat quota probe"}
   623 {:gateway/id :wm.gateway/click-payload-construction :disposition :infrastructure
        :reason "constructs the typed payload for the authorized click"}
   637 {:gateway/id :wm.gateway/authorized-click-execution :disposition :preserve
        :reason "submits the one operator-authorized click payload"}
   647 {:gateway/id :wm.gateway/click-recovery-parser :disposition :infrastructure
        :reason "recovers the click identity after an interrupted response"}
   656 {:gateway/id :wm.gateway/click-recovery-probe :disposition :infrastructure
        :reason "reads click service state after an interrupted response"}
   657 {:gateway/id :wm.gateway/click-recovery-parser :disposition :infrastructure
        :reason "parses running state during click recovery"}
   658 {:gateway/id :wm.gateway/click-recovery-parser :disposition :infrastructure
        :reason "parses click identity during click recovery"}
   677 {:gateway/id :wm.gateway/click-response-parser :disposition :infrastructure
        :reason "parses a typed admission refusal from the click response"}
   684 {:gateway/id :wm.gateway/click-response-parser :disposition :infrastructure
        :reason "parses the admitted click identity"}
   699 {:gateway/id :wm.gateway/click-progress-probe :disposition :infrastructure
        :reason "polls the admitted click's progress"}
   700 {:gateway/id :wm.gateway/click-progress-parser :disposition :infrastructure
        :reason "parses running state from a progress response"}
   701 {:gateway/id :wm.gateway/click-progress-parser :disposition :infrastructure
        :reason "parses click identity from a progress response"}
   705 {:gateway/id :wm.gateway/click-progress-parser :disposition :infrastructure
        :reason "parses the current phase from a progress response"}
   726 {:gateway/id :wm.gateway/click-status-report :disposition :infrastructure
        :reason "formats the final click service state for the operator"}
   730 {:gateway/id :wm.gateway/repair-obligation-report :disposition :infrastructure
        :reason "reports unresolved external repair obligations"}
   758 {:gateway/id :wm.gateway/evidence-binding-id :disposition :infrastructure
        :reason "normalizes the click identity for its evidence binding path"}
   765 {:gateway/id :wm.gateway/click-record-lookup :disposition :infrastructure
        :reason "retrieves the admitted click record for ownership checking"}
   783 {:gateway/id :wm.gateway/run-ownership-check :disposition :infrastructure
        :reason "checks that run, click, binding, and record ownership agree"}
   909 {:gateway/id :wm.gateway/incident-alert :disposition :infrastructure
        :reason "renders the final incident alert from the owned run record"}})

(defn reviewed-decisions [inventory]
  (into {}
        (keep (fn [{:keys [effect/id path line effect/class]}]
                (let [[policies source]
                      (case path
                        "scripts/wm_qualified_click.sh"
                        [qualified-wrapper-policies qualified-wrapper-source]

                        "scripts/wm_click.sh"
                        [delegated-launcher-policies delegated-launcher-source]

                        nil)]
                  (when-let [policy (and policies
                                         (or (get policies [line class])
                                             (get policies line)))]
                    [id (assoc policy
                               :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P01-P05"
                               :reviewed-source-sha256 source)]))))
        (:candidates inventory)))

(defn review-ledger [inventory decisions]
  (let [candidate-ids (set (map :effect/id (:candidates inventory)))
        decision-ids (set (keys decisions))
        rows (mapv (fn [candidate]
                     (let [decision (get decisions (:effect/id candidate))]
                       (merge candidate decision
                              {:review/status (if decision :decided :pending)})))
                   (:candidates inventory))]
    {:schema/id :wm.aligned-build/shell-effect-review-ledger-v1
     :inventory-digest
     (sha256-text (pr-str (mapv #(select-keys % [:effect/id
                                                 :source-sha256
                                                 :line-sha256])
                                 (:candidates inventory))))
     :rows rows
     :missing-decision-ids (vec (sort (set/difference candidate-ids decision-ids)))
     :surplus-decision-ids (vec (sort (set/difference decision-ids candidate-ids)))}))

(defn check-review-ledger [ledger]
  (let [rows (:rows ledger)
        clauses
        {:schema (= :wm.aligned-build/shell-effect-review-ledger-v1
                    (:schema/id ledger))
         :inventory-digest-pinned (boolean
                                   (re-matches #"[0-9a-f]{64}"
                                               (:inventory-digest ledger)))
         :no-missing-decisions (empty? (:missing-decision-ids ledger))
         :no-surplus-decisions (empty? (:surplus-decision-ids ledger))
         :all-gateways-named (every? (comp some? :gateway/id) rows)
         :all-dispositions-allowed (every? #(contains? dispositions
                                                       (:disposition %)) rows)
         :reviewed-source-current
         (every? #(or (nil? (:reviewed-source-sha256 %))
                      (= (:reviewed-source-sha256 %) (:source-sha256 %)))
                 rows)
         :all-reasons-present (every? #(and (string? (:reason %))
                                            (not (str/blank? (:reason %))))
                                      rows)}]
    {:valid? (every? true? (vals clauses))
     :clauses clauses
     :counts {:rows (count rows)
              :pending (count (filter #(= :pending (:review/status %)) rows))
              :decided (count (filter #(= :decided (:review/status %)) rows))}}))
