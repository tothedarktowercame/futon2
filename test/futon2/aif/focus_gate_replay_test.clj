(ns futon2.aif.focus-gate-replay-test
  "Rehearsal defect D1 (c8-first-clicks-rehearsal-report.md): a pending chosen
  from an :operator-focus cascade must replay at consumption. The replay's
  step allowlist is the menu's own (outer-menu/step-types)."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.outer-menu :as menu]
            [futon2.aif.outer-state :as state]))

(def fixture
  (edn/read-string (slurp (io/file "test/fixtures/focus-gate-replay/operator-focus-chain-2-row.edn"))))
(def row (:row fixture))

(defn- makeup [] (state/load-makeup "data/wm-learning/outer-makeup.edn"))

(defn- selection [r]
  {:cascade-id (:id r) :cascade-digest (:digest r) :cascade-index 0
   :cascades [r] :selection {:selected {:target "M-fixture"}}})

(defn- kind [f]
  (try (f) nil (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))

(deftest fixture-row-is-an-operator-focus-cascade-whose-digest-replays
  (is (= [:ready-gate :focus-gate :by-cone :by-unblocks] (:steps row)))
  (is (= (:digest row) (state/replayed-cascade-digest row))))

(deftest operator-focus-pending-is-consumed
  (let [m (makeup) s (state/init-state m)
        ending {:ending-class :focused :observed-gain :several}
        out (state/next-state m s (selection row) {} ending)]
    (testing "digest-pinned pending advances the click"
      (is (= (inc (:click-count s)) (:click-count out))))
    (testing "legacy pending (no digest) with retained focus-gate steps also replays"
      (is (= (inc (:click-count s))
             (:click-count (state/next-state m s {:steps (:steps row) :selection {}} {} ending)))))))

(deftest step-type-the-menu-never-produces-still-refuses
  (let [m (makeup) s (state/init-state m)
        ending {:ending-class :focused :observed-gain :several}
        ;; The replayed digest does not cover :steps, so the digest still
        ;; matches: the refusal below comes from the step allowlist alone.
        bad (assoc row :steps [:ready-gate :by-hunch :by-cone])]
    (is (not (contains? menu/step-types :by-hunch)))
    (is (= (:digest bad) (state/replayed-cascade-digest bad)))
    (is (= :pending-steps-unrecoverable
           (kind #(state/next-state m s (selection bad) {} ending))))
    (is (= :pending-steps-unrecoverable
           (kind #(state/next-state m s {:steps [:focus-gate :by-hunch] :selection {}} {} ending))))))

(deftest replay-allowlist-is-the-menu-step-set
  (is (contains? menu/step-types :focus-gate))
  (is (= #{:ready-gate :focus-gate :placed-gate :by-cone :by-unblocks :by-rank} menu/step-types)))
