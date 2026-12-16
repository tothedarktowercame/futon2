(ns futon2.aif.wm-effect-inventory-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm-effect-inventory :as effects]))

(def pin (apply str (repeat 64 "a")))

(deftest detects-representative-state-changing-candidates
  (let [text (str "(spit path body)\n"
                  "(shell/sh \"git\" \"status\")\n"
                  "(ProcessBuilder. [\"bb\" \"script.clj\"])\n"
                  "(http/post url request)\n"
                  "(ask-agent seat prompt)\n"
                  "(.start regex-matcher)\n"
                  "(slurp path)\n")
        rows (effects/candidates-in-text 'wm.entry "src/wm/entry.clj" pin text)]
    (is (= #{:filesystem-write :process-launch :network-write :agent-dispatch}
           (set (map :effect/class rows))))
    (is (= 5 (count rows)))
    (is (= 2 (count (filter #(= :process-launch (:effect/class %)) rows))))
    (is (every? #(re-matches #"[0-9a-f]{64}" (:line-sha256 %)) rows))))

(deftest unassigned-candidate-refuses-closure
  (let [row (first (effects/candidates-in-text
                    'wm.entry "src/wm/entry.clj" pin "(spit path body)"))
        inventory {:schema/id :wm.aligned-build/effect-candidate-inventory-v1
                   :candidates [row]
                   :counts {:total 1 :by-class {:filesystem-write 1}}
                   :coverage {:status :incomplete}}
        result (effects/check inventory)]
    (is (false? (:valid? result)))
    (is (false? (get-in result [:clauses :gateway-assigned])))
    (is (false? (get-in result [:clauses :disposition-assigned])))
    (is (false? (get-in result [:clauses :coverage-complete])))))

(deftest duplicate-candidate-identity-refuses
  (testing "copying one detected effect cannot inflate or disguise the census"
    (let [row (assoc (first (effects/candidates-in-text
                             'wm.entry "src/wm/entry.clj" pin
                             "(spit path body)"))
                     :gateway/id :wm.gateway/file-write
                     :disposition :infrastructure)
          result (effects/check
                  {:schema/id :wm.aligned-build/effect-candidate-inventory-v1
                   :candidates [row row]
                   :counts {:total 2}
                   :coverage {:status :complete}})]
      (is (false? (:valid? result)))
      (is (false? (get-in result [:clauses :unique-identities]))))))

(deftest review-ledger-is-an-exact-identity-join
  (let [row (first (effects/candidates-in-text
                    'wm.entry "src/wm/entry.clj" pin "(spit path body)"))
        inventory {:candidates [row]}
        decision {:gateway/id :wm.gateway/evidence-write
                  :disposition :infrastructure
                  :reason "writes the source-pinned evidence envelope"}
        good (effects/review-ledger inventory {(:effect/id row) decision})
        missing (effects/review-ledger inventory {})
        surplus (effects/review-ledger
                 inventory {(:effect/id row) decision
                            [:invented 1 :network-write "x"] decision})]
    (is (:valid? (effects/check-review-ledger good)))
    (is (= {:rows 1 :pending 0 :decided 1}
           (:counts (effects/check-review-ledger good))))
    (is (false? (:valid? (effects/check-review-ledger missing))))
    (is (false? (get-in (effects/check-review-ledger missing)
                        [:clauses :no-missing-decisions])))
    (is (false? (:valid? (effects/check-review-ledger surplus))))
    (is (false? (get-in (effects/check-review-ledger surplus)
                        [:clauses :no-surplus-decisions])))))

(deftest dark-self-heal-decisions-require-the-disabled-fact
  (let [self-heal (assoc (first (effects/candidates-in-text
                                 'futon2.aif.meta-self-heal-production
                                 "src/self_heal.clj" pin
                                 "(spit path body)"))
                         :namespace 'futon2.aif.meta-self-heal-production)
        tripwire (assoc (first (effects/candidates-in-text
                               'futon2.aif.tripwire "src/tripwire.clj" pin
                               "(http/post url body)"))
                        :namespace 'futon2.aif.tripwire)
        inventory {:candidates [self-heal tripwire]}
        disabled (effects/reviewed-namespace-decisions
                  inventory {:self-heal-disabled? true})
        enabled (effects/reviewed-namespace-decisions
                 inventory {:self-heal-disabled? false})]
    (is (= :retract (get-in disabled [(:effect/id self-heal) :disposition])))
    (is (= :wm.gateway/dark-self-heal
           (get-in disabled [(:effect/id self-heal) :gateway/id])))
    (is (nil? (get enabled (:effect/id self-heal))))
    (is (= :infrastructure
           (get-in enabled [(:effect/id tripwire) :disposition])))))

(deftest evidence-writers-are-infrastructure-not-decision-authorities
  (let [row (assoc (first (effects/candidates-in-text
                           'futon2.aif.incident-report "src/incident.clj" pin
                           "(spit path report)"))
                   :namespace 'futon2.aif.incident-report)
        decision (get (effects/reviewed-namespace-decisions
                       {:candidates [row]} {})
                      (:effect/id row))]
    (is (= :infrastructure (:disposition decision)))
    (is (= :wm.gateway/incident-evidence-write (:gateway/id decision)))
    (is (string? (:authority decision)))
    (is (string? (:reason decision)))))

(deftest state-stores-and-observation-registries-have-distinct-dispositions
  (let [row (fn [namespace]
              (assoc (first (effects/candidates-in-text
                             namespace "src/store.clj" pin
                             "(spit path value)"))
                     :namespace namespace))
        outer (row 'futon2.aif.outer-state)
        kinds (row 'futon2.aif.kinds.store)
        reading (row 'futon2.aif.target-reading-registry)
        decisions (effects/reviewed-namespace-decisions
                   {:candidates [outer kinds reading]} {})]
    (is (= :preserve (get-in decisions [(:effect/id outer) :disposition])))
    (is (= :build (get-in decisions [(:effect/id kinds) :disposition])))
    (is (= :infrastructure
           (get-in decisions [(:effect/id reading) :disposition])))))

(deftest selected-dispatch-is-preserved-but-repair-actuation-is-retracted
  (let [row (fn [namespace source]
              (assoc (first (effects/candidates-in-text
                             namespace "src/effect.clj" pin source))
                     :namespace namespace))
        dispatch (row 'futon2.aif.flight-runner
                      "(dispatch! opts seat caller target prompt)")
        repair (row 'futon2.aif.medic-ticket-closure
                    "(shell/sh \"git\" \"commit\")")
        decisions (effects/reviewed-namespace-decisions
                   {:candidates [dispatch repair]} {})]
    (is (= :preserve (get-in decisions [(:effect/id dispatch) :disposition])))
    (is (= :wm.gateway/selected-handoff-dispatch
           (get-in decisions [(:effect/id dispatch) :gateway/id])))
    (is (= :retract (get-in decisions [(:effect/id repair) :disposition])))
    (is (= :wm.gateway/external-repair-only
           (get-in decisions [(:effect/id repair) :gateway/id])))))

(deftest model-inputs-and-built-cascade-are-not-flattened-to-infrastructure
  (let [row (fn [namespace]
              (assoc (first (effects/candidates-in-text
                             namespace "src/effect.clj" pin
                             "(spit path value)"))
                     :namespace namespace))
        focus (row 'futon2.aif.operator-focus)
        cascade (row 'futon2.aif.wm.executable-cascade)
        report (row 'futon2.aif.scan-report)
        decisions (effects/reviewed-namespace-decisions
                   {:candidates [focus cascade report]} {})]
    (is (= :preserve (get-in decisions [(:effect/id focus) :disposition])))
    (is (= :build (get-in decisions [(:effect/id cascade) :disposition])))
    (is (= :infrastructure
           (get-in decisions [(:effect/id report) :disposition])))))

(deftest recruitment-does-not-become-selection-authority
  (let [row (fn [namespace source]
              (assoc (first (effects/candidates-in-text
                             namespace "src/effect.clj" pin source))
                     :namespace namespace))
        recruitment (row 'futon2.aif.want-recruitment-reading
                         "(dispatch! contact seat target prompt)")
        futility (row 'futon2.aif.lane-futility "(spit path state)")
        decisions (effects/reviewed-namespace-decisions
                   {:candidates [recruitment futility]} {})]
    (is (= :infrastructure
           (get-in decisions [(:effect/id recruitment) :disposition])))
    (is (= :preserve (get-in decisions [(:effect/id futility) :disposition])))))

(deftest exact-runner-decisions-bind-the-reviewed-whole-source
  (let [id ['futon2.aif.full-loop-runner 2365 :network-write
            "41b33bd30ed6c1e79fd2076ced8b8eda412342e24737db532b38f84efd921682"]
        candidate {:effect/id id :namespace 'futon2.aif.full-loop-runner
                   :source-sha256 "ac58f28c9afea937eecf527c3a5485b62e6d5ad2cc464fabdeb200627952832f"}
        decision (get (effects/reviewed-namespace-decisions
                       {:candidates [candidate]} {}) id)
        stale-ledger (effects/review-ledger
                      {:candidates [(assoc candidate :source-sha256 pin)]}
                      {id decision})]
    (is (= :preserve (:disposition decision)))
    (is (= :wm.gateway/selected-handoff-dispatch (:gateway/id decision)))
    (is (false? (get-in (effects/check-review-ledger stale-ledger)
                        [:clauses :reviewed-source-current])))))
