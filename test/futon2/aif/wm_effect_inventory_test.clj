(ns futon2.aif.wm-effect-inventory-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm-effect-inventory :as effects]))

(def pin (apply str (repeat 64 "a")))

(deftest detects-representative-state-changing-candidates
  (let [text (str "(spit path body)\n"
                  "(shell/sh \"git\" \"status\")\n"
                  "(http/post url request)\n"
                  "(ask-agent seat prompt)\n"
                  "(slurp path)\n")
        rows (effects/candidates-in-text 'wm.entry "src/wm/entry.clj" pin text)]
    (is (= #{:filesystem-write :process-launch :network-write :agent-dispatch}
           (set (map :effect/class rows))))
    (is (= 4 (count rows)))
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
