(ns futon2.aif.wm-var-surface-inventory
  "Derive the statically reachable Clojure var candidates for a WM root.

  The input is clj-kondo analysis data.  This producer does not claim that
  static var usages cover protocol, multimethod, reflection, eval, or other
  dynamic dispatch; those boundaries remain explicit residuals."
  (:require [clojure.java.io :as io]
            [clojure.set :as set]
            [clojure.string :as str])
  (:import [java.security MessageDigest]))

(def dynamic-boundaries
  [:protocol-dispatch :multimethod-dispatch :reflection :eval-generated-calls
   :runtime-var-resolution])

(def dispositions
  #{:preserve :build :retract :infrastructure :residual})

(def reviewed-namespace-policies
  {'futon2.aif.meta-self-heal-production
   {:gateway/id :wm.gateway/dark-self-heal
    :disposition :retract
    :reason "autonomous self-heal remains dark and unreachable from ordinary clicks"}
   'futon2.aif.meta-repair-coordinator
   {:gateway/id :wm.gateway/dark-self-heal
    :disposition :retract
    :reason "autonomous repair coordination is excluded from ordinary clicks"}
   'futon2.aif.meta-medic-authority
   {:gateway/id :wm.gateway/dark-self-heal
    :disposition :retract
    :reason "automatic medic authority is excluded from ordinary clicks"}
   'futon2.aif.out-of-band-fix
   {:gateway/id :wm.gateway/external-repair-only
    :disposition :retract
    :reason "out-of-band source and dependency edits require external repair authority"}
   'futon2.aif.repair-evaluators
   {:gateway/id :wm.gateway/external-repair-only
    :disposition :retract
    :reason "automatic repair driver evaluation is excluded from ordinary clicks"}
   'futon2.aif.medic-ticket-closure
   {:gateway/id :wm.gateway/external-repair-only
    :disposition :retract
    :reason "automatic source staging and commit are excluded from ordinary clicks"}})

(defn- sha256-text [text]
  (let [digest (MessageDigest/getInstance "SHA-256")]
    (.update digest (.getBytes ^String text "UTF-8"))
    (apply str (map #(format "%02x" (bit-and 255 %)) (.digest digest)))))

(defn- sha256-file [path]
  (with-open [in (io/input-stream path)]
    (let [digest (MessageDigest/getInstance "SHA-256")
          buffer (byte-array 8192)]
      (loop []
        (let [n (.read in buffer)]
          (when (pos? n)
            (.update digest buffer 0 n)
            (recur))))
      (apply str (map #(format "%02x" (bit-and 255 %)) (.digest digest))))))

(defn var-id [{:keys [ns name]}]
  [ns name])

(defn call-graph [analysis]
  (let [definitions (set (map var-id (:var-definitions analysis)))]
    (reduce (fn [graph {:keys [from from-var to name]}]
              (if (and from-var (contains? definitions [to name]))
                (update graph [from from-var] (fnil conj #{}) [to name])
                graph))
            {}
            (:var-usages analysis))))

(defn transitive-vars [graph roots]
  (loop [pending (vec roots) seen #{}]
    (if-let [current (peek pending)]
      (if (contains? seen current)
        (recur (pop pending) seen)
        (recur (into (pop pending) (get graph current #{}))
               (conj seen current)))
      seen)))

(defn produce
  ([analysis roots] (produce analysis roots sha256-file))
  ([analysis roots digest-file]
   (let [definitions (into {} (map (juxt var-id identity))
                           (:var-definitions analysis))
         graph (call-graph analysis)
         reachable (filter #(contains? definitions %)
                           (transitive-vars graph roots))
         missing-roots (remove #(contains? definitions %) roots)
         rows (mapv (fn [id]
                      (let [{:keys [filename row]} (get definitions id)]
                        {:surface/id id
                         :kind :var
                         :path filename
                         :line row
                         :sha256 (digest-file filename)
                         :reachability (if (contains? (set roots) id)
                                         :direct :transitive)}))
                    (sort reachable))]
     {:schema/id :wm.aligned-build/static-var-candidate-inventory-v1
      :roots (vec roots)
      :surfaces rows
      :counts {:reachable-vars (count rows)
               :reachable-namespaces (count (set (map (comp first :surface/id)
                                                       rows)))}
      :missing-roots (vec missing-roots)
      :coverage {:status :incomplete
                 :boundary :clj-kondo-static-var-usages
                 :unknown-reachability true
                 :not-covered dynamic-boundaries}})))

(defn check [inventory]
  (let [rows (:surfaces inventory)
        ids (map :surface/id rows)
        clauses {:schema (= :wm.aligned-build/static-var-candidate-inventory-v1
                            (:schema/id inventory))
                 :roots-found (empty? (:missing-roots inventory))
                 :nonempty (boolean (seq rows))
                 :unique-identities (= (count ids) (count (set ids)))
                 :sources-pinned (every? #(re-matches #"[0-9a-f]{64}"
                                                      (:sha256 %)) rows)
                 :dynamic-boundary-declared (= dynamic-boundaries
                                                (get-in inventory
                                                        [:coverage :not-covered]))}]
    {:valid? (every? true? (vals clauses))
     :clauses clauses
     :counts (:counts inventory)
     :coverage (:coverage inventory)}))

(defn review-ledger
  "Join reviewed decisions to exact, source-pinned var identities."
  [inventory decisions]
  (let [candidate-ids (set (map :surface/id (:surfaces inventory)))
        decision-ids (set (keys decisions))
        rows (mapv (fn [candidate]
                     (let [decision (get decisions (:surface/id candidate))]
                       (merge candidate decision
                              {:review/status (if decision :decided :pending)})))
                   (:surfaces inventory))]
    {:schema/id :wm.aligned-build/static-var-review-ledger-v1
     :inventory-digest
     (sha256-text (pr-str (mapv #(select-keys % [:surface/id :sha256 :line])
                                (:surfaces inventory))))
     :rows rows
     :missing-decision-ids (vec (sort (set/difference candidate-ids decision-ids)))
     :surplus-decision-ids (vec (sort (set/difference decision-ids candidate-ids)))}))

(defn reviewed-decisions
  "Return only decisions supported by an explicit namespace policy.
  Every decision is bound to the candidate's exact source digest."
  [inventory]
  (into {}
        (keep (fn [{:keys [surface/id sha256]}]
                (when-let [policy (get reviewed-namespace-policies (first id))]
                  [id (assoc policy
                             :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md P03,P08"
                             :reviewed-source-sha256 sha256)])))
        (:surfaces inventory)))

(defn check-review-ledger [ledger]
  (let [rows (:rows ledger)
        clauses
        {:schema (= :wm.aligned-build/static-var-review-ledger-v1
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
         (every? #(= (:reviewed-source-sha256 %) (:sha256 %)) rows)
         :all-reasons-present (every? #(and (string? (:reason %))
                                            (not (str/blank? (:reason %))))
                                      rows)}]
    {:valid? (every? true? (vals clauses))
     :clauses clauses
     :counts {:rows (count rows)
              :pending (count (filter #(= :pending (:review/status %)) rows))
              :decided (count (filter #(= :decided (:review/status %)) rows))}}))
