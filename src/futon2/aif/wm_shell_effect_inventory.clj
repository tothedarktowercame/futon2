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

(defn candidates-in-text [path source-sha text]
  (->> (str/split-lines text)
       (map-indexed vector)
       (mapcat
        (fn [[index line]]
          (let [line-number (inc index)
                line-sha (sha256-text line)
                base {:path path :source-sha256 source-sha
                      :line line-number :line-sha256 line-sha :source line}
                named-commands (for [[_ command] (re-seq command-pattern line)] command)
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
            (concat commands network writes))))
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

(defn reviewed-decisions [inventory]
  (into {}
        (keep (fn [{:keys [effect/id path line effect/class]}]
                (when (= "scripts/wm_qualified_click.sh" path)
                  (when-let [policy (or (get qualified-wrapper-policies
                                             [line class])
                                        (get qualified-wrapper-policies line))]
                    [id (assoc policy
                               :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P01-P05"
                               :reviewed-source-sha256 qualified-wrapper-source)]))))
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
