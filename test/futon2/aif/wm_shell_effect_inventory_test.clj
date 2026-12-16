(ns futon2.aif.wm-shell-effect-inventory-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm-shell-effect-inventory :as shell]))

(def pin (apply str (repeat 64 "a")))

(deftest detects-shell-process-network-and-file-effects
  (let [text (str "curl -s -X POST http://localhost/run > \"$out\"\n"
                  "python3 checker.py | tee \"$log\"\n"
                  "rm -f -- \"$tmp\"\n"
                  "\"$ROOT/scripts/child.sh\" --run\n"
                  "echo ignored > /dev/null\n"
                  "echo harmless\n")
        rows (shell/candidates-in-text "scripts/run.sh" pin text)]
    (is (= {:process-launch 5 :network-write 1 :filesystem-write 3}
           (frequencies (map :effect/class rows))))
    (is (= 9 (count rows)))))

(deftest undispositioned-shell-surface-refuses
  (let [rows (shell/candidates-in-text "scripts/run.sh" pin
                                       "curl -X POST url > \"$out\"")
        result (shell/check
                {:schema/id :wm.aligned-build/shell-effect-candidate-inventory-v1
                 :candidates rows :counts {:total (count rows)}
                 :coverage {:status :incomplete}})]
    (is (false? (:valid? result)))
    (is (false? (get-in result [:clauses :all-gateways-named])))
    (is (false? (get-in result [:clauses :all-dispositions-assigned])))
    (is (false? (get-in result [:clauses :coverage-complete])))))

(deftest shell-review-ledger-is-an-exact-identity-join
  (let [row (first (shell/candidates-in-text "scripts/run.sh" pin
                                             "curl -X POST url"))
        inventory {:candidates [row]}
        decision {:gateway/id :wm.gateway/click-admission
                  :disposition :preserve
                  :reason "posts the one authorized click"}
        good (shell/review-ledger inventory {(:effect/id row) decision})
        missing (shell/review-ledger inventory {})
        surplus (shell/review-ledger
                 inventory {(:effect/id row) decision
                            ["invented.sh" 1 :network-write "x"] decision})]
    (is (:valid? (shell/check-review-ledger good)))
    (is (= {:rows 1 :pending 0 :decided 1}
           (:counts (shell/check-review-ledger good))))
    (is (false? (get-in (shell/check-review-ledger missing)
                        [:clauses :no-missing-decisions])))
    (is (false? (get-in (shell/check-review-ledger surplus)
                        [:clauses :no-surplus-decisions])))))

(deftest qualified-wrapper-decisions-distinguish-execution-from-evidence
  (let [source "86e3ab748b3aefc48dbb1986503566edf50ba33c93e716f85f1bb754f0056604"
        candidate (fn [line class command digest]
                    {:effect/id (cond-> ["scripts/wm_qualified_click.sh" line class]
                                 command (conj command)
                                 true (conj digest))
                     :path "scripts/wm_qualified_click.sh" :line line
                     :effect/class class :source-sha256 source})
        execute (candidate 66 :process-launch "\"$ROOT/scripts/wm_click.sh\"" "x")
        transcript (candidate 67 :filesystem-write nil "y")
        inventory {:candidates [execute transcript]}
        decisions (shell/reviewed-decisions inventory)
        stale (shell/review-ledger
               {:candidates [(assoc execute :source-sha256 pin)]}
               {(get execute :effect/id) (get decisions (:effect/id execute))})]
    (is (= :preserve (get-in decisions [(:effect/id execute) :disposition])))
    (is (= :infrastructure
           (get-in decisions [(:effect/id transcript) :disposition])))
    (is (false? (get-in (shell/check-review-ledger stale)
                        [:clauses :reviewed-source-current])))))
