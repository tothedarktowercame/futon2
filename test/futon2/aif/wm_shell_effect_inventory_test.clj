(ns futon2.aif.wm-shell-effect-inventory-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm-shell-effect-inventory :as shell]))

(def pin (apply str (repeat 64 "a")))

(deftest detects-shell-process-network-and-file-effects
  (let [text (str "curl -s -X POST http://localhost/run > \"$out\"\n"
                  "python3 checker.py | tee \"$log\"\n"
                  "rm -f -- \"$tmp\"\n"
                  "echo harmless\n")
        rows (shell/candidates-in-text "scripts/run.sh" pin text)]
    (is (= {:process-launch 4 :network-write 1 :filesystem-write 3}
           (frequencies (map :effect/class rows))))
    (is (= 8 (count rows)))))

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
