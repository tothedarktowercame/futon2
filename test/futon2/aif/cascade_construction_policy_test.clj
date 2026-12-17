(ns futon2.aif.cascade-construction-policy-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.cascade-construction-policy :as sut]))

(defn node [row pattern]
  {:row-id row :row 1 :pattern pattern :judgement "strong"
   :relation "explains-why-open" :pool {:status :known :value "library"}})

(def exact-live-g 0.4044927470625663)

(def exact-live-family
  ;; Same row/pattern incidence as the retained M-usage-hacking tie.  Names
  ;; are the source pattern ids so a proposed observation is executable.
  [{:cascade-id "M-usage-hacking#c-4a094fde51cb"
    :nodes [(node "reset" "sci-replay/a-replay-is-artifacts-not-memory")
            (node "reset" "usage/capture-one-full-reset-window")
            (node "burndown" "operator/ui-complete-only-when-history-explorable")
            (node "burndown" "sci-replay/a-replay-is-artifacts-not-memory")]}
   {:cascade-id "M-usage-hacking#c-79d190b74f89"
    :nodes [(node "decision" "operator/ask-what-decision-is-owed")
            (node "decision" "orchestration/consent-gate")
            (node "rearm" "orchestration/consent-gate")
            (node "rearm" "war-room/wr-26-a-capability-switched-off-carries-its-re-arm-condition-in-writing-at-the-switch")]}])

(deftest exact-live-tie-asks-for-a-discriminating-observation
  (let [tie (sut/evaluate-family exact-live-family {})
        result (sut/construct {:target "M-usage-hacking"
                               :policies exact-live-family
                               :test-history {} :budget 2})
        probes (get-in result [:receipt :probes])]
    (is (= :tie (:status tie)))
    (is (= exact-live-g (:G tie)))
    (is (= :no-legal-refinement (:status result)))
    (is (= :discriminating-observation-required
           (get-in result [:receipt :reason])))
    (is (seq probes))
    (is (every? :distinguishes? probes))))

(deftest exact-live-tie-breaks-only-after-the-observation-arrives
  (let [pattern "usage/capture-one-full-reset-window"
        result (sut/construct {:target "M-usage-hacking"
                               :policies exact-live-family
                               :test-history {pattern {:stood 1}}
                               :budget 2})]
    (is (= :chosen (:status result)))
    ;; A stood result makes the observed arm more expensive under this
    ;; acceptance/novelty model, so the other retained cascade wins.  The
    ;; important fact is that observed evidence, not lexical order, decides.
    (is (= "M-usage-hacking#c-79d190b74f89" (:choice result)))
    (is (= exact-live-g (:G result)))
    (is (= 2 (:remaining-budget result)))))

(deftest retained-0-495-tie-also-yields-executable-probes
  (let [family [{:cascade-id "M-emacs-cursor-peripheral#c-005c0f589e2f"
                 :nodes [(node "diagnosis" "futon-theory/rapid-debugging")
                         (node "diagnosis" "futon1a-rebuild/diagnosability-is-measured-not-asserted")]}
                {:cascade-id "M-emacs-cursor-peripheral#c-19fec88d0b81"
                 :nodes [(node "live-run" "apparatus/recorded-failures-before-live-runs")
                         (node "live-run" "operator/debug-through-the-live-system-not-around-it")]}
                {:cascade-id "M-emacs-cursor-peripheral#c-a242ede52cb1"
                 :nodes [(node "lineage" "translation/carry-provenance-into-successor-form")
                         (node "lineage" "writing-coherence/section-bridge-missing")]}
                {:cascade-id "M-emacs-cursor-peripheral#c-faf3e4ddaa94"
                 :nodes [(node "owner" "agency/dedicated-agent-per-standing-role")
                         (node "owner" "futon-theory/mission-scoping")]}]
        tie (sut/evaluate-family family {})
        probes (sut/discriminating-observations family {} tie)]
    (is (= :tie (:status tie)))
    (is (= 0.495428052432879 (:G tie)))
    (is (= 8 (count probes)))
    (is (every? #(pos? (:worst-case-eliminated %)) probes))))

(deftest producer-exposes-all-four-operations-when-witnessed
  (let [a {:cascade-id "a" :nodes [(node "r1" "p1") (node "r2" "p2")]}
        b {:cascade-id "b" :nodes [(node "r3" "p3")]}
        c {:cascade-id "c" :nodes [(node "r1" "p4")]}
        ps (sut/proposals "M" [a b c]
                          {:tied-cascade-ids ["a" "b"]})]
    (is (= #{:extend :replace :split :reconnect}
           (set (map :construction-operation ps))))))

(deftest no-witness-is-a-typed-no-legal-refinement
  (let [only {:cascade-id "a" :nodes [(node "r1" "p1")]}
        result (with-redefs [sut/evaluate-family
                             (fn [_ _] {:status :tie :G exact-live-g
                                        :tied-cascade-ids ["a"]})]
                 (sut/construct {:target "M" :policies [only]
                                 :test-history {} :budget 2}))]
    (is (= :no-legal-refinement (:status result)))
    (is (= sut/operations (get-in result [:receipt :searched-operations])))))
