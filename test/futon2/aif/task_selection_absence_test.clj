(ns futon2.aif.task-selection-absence-test
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.wm.cascade-decision :as decision]
            [futon2.test-support.class-history :as class-history]
            [futon2.test-support.reading-route :as route]))

(use-fixtures :once
              ;; CONSTRUCTED fixture (see test/fixtures/task-selection-absence/):
              ;; a retained terminal run record for the M-current reading
              ;; policy supplied-task-still-enters-inner-family-selection
              ;; scores, ended :focused so class F's observation is possible
              ;; and the decision computes instead of abstaining on
              ;; :class-free-energy-unavailable (a8a4caec6 / bfcb2484b).
              (partial class-history/with-class-history
                       ["test/fixtures/task-selection-absence/tick-run-record-2026-12-12-class-history-fixture-ab.edn"]))
(use-fixtures :each route/with-empty-learning-ledger)

(deftest no-verified-giraffe-run-does-not-enter-the-runner
  (let [calls (atom 0)
        touched (fn [& _] (swap! calls inc) {:status :ready})
        ordinary #'runtime/run-ordinary-opportunity!]
    ;; Keep the mutation check hermetic even if the no-task guard is deleted.
    (with-redefs-fn {#'runtime/find-giraffe-run (constantly nil)
                     #'runtime/production-defaults touched
                     #'runner/run-opportunity! touched}
      (fn []
        ;; 0c513020a ("Retain selection decision chains including refused
        ;; clicks") and 348ebf176 ("Project refused selections consistently
        ;; and retain their learning status") made the absent result carry a
        ;; retained :selection-record ({:path ... :sha256 ...}) alongside the
        ;; pinned :absent key; the pin is restated to the current shape, and
        ;; the guard that matters — the runner is never entered — is kept.
        (doseq [result [(ordinary {}) (ordinary {:outer-task-selection-fn touched})]]
          (is (= :no-verified-giraffe-run (:absent result)))
          (is (and (string? (get-in result [:selection-record :path]))
                   (string? (get-in result [:selection-record :sha256])))
              "the refused selection is retained (0c513020a, 348ebf176)"))
        (is (zero? @calls))))))

(deftest disabled-self-heal-never-reaches-meta-injury-arbitration
  (let [arbitrated (atom 0)]
    (with-redefs-fn {#'runtime/self-heal-enabled? (constantly false)
                     #'runtime/resolve-medic-authority
                     (fn [_] (swap! arbitrated inc) (throw (ex-info "must not run" {})))
                     #'runtime/run-opportunity-with-authority!
                     (fn [_ _] (swap! arbitrated inc) (throw (ex-info "must not run" {})))}
      (fn []
        (let [result (runtime/run-opportunity! {})]
          (is (= :no-verified-giraffe-run (:absent result)))
          (is (= :refused (get-in result [:runtime-alignment :status])))
          (is (false? (get-in result [:runtime-alignment :clauses
                                      :aligned-carrier-accepted])))
          (is (= :input-absent (get-in result [:aligned-runtime :status])))
          (is (= :runtime/wm-profile-input-absent
                 (get-in result [:aligned-runtime :reason])))
          (is (= :written (get-in result [:incident-report :status])))
          (let [completion (futon2.aif.selection-record/read-completion
                            (:selection-record result))]
            (is (= (:runtime-alignment result) (:runtime-alignment completion)))
            (is (= (:aligned-runtime result) (:aligned-runtime completion)))
            (is (= (:incident-report result) (:incident-report completion))))
          (is (and (string? (get-in result [:selection-record :path]))
                   (string? (get-in result [:selection-record :sha256]))
                   (string? (get-in result [:selection-completion :path]))
                   (string? (get-in result [:selection-completion :sha256])))
              "ordinary refusal and completion remain retained"))
        (is (zero? @arbitrated))))))

(deftest explicitly-enabled-self-heal-retains-the-deferred-route
  (let [arbitrated (atom 0)]
    (with-redefs-fn {#'runtime/self-heal-enabled? (constantly true)
                     #'runtime/resolve-medic-authority (fn [_] {:status :ready})
                     #'runtime/run-opportunity-with-authority!
                     (fn [_ _] (swap! arbitrated inc) {:route :dedicated-meta-self-heal})}
      #(do (is (= :dedicated-meta-self-heal (:route (runtime/run-opportunity! {}))))
           (is (= 1 @arbitrated))))))

(deftest removed-outer-handoff-does-not-select
  (is (= {:absent :no-task-selection-policy}
         (decision/cascade-decision
          {} {:selected-outer-cascade-policy {:status :sealed}
              :outer-policy-selection-claimed? true}))))

(deftest supplied-task-still-enters-inner-family-selection
  (let [result (route/decide (route/fixture))]
    (is (= 1 (:selector-calls result)))
    (is (= route/target (get-in result [:decision :action :target])))))
