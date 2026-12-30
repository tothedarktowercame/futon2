(ns futon2.aif.preclick-author-reach-test
  (:require [clojure.test :refer [deftest is testing]]
            [clojure.string :as str]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.aif.selected-mission-contract :as mission-contract])
  (:import [java.time Instant]))

(def selection
  {:cascade-id "c"
   :cascade-digest "d"
   :chosen-class :implement
   :selection {:selected {:target "M-ready"}}})

(deftest preview-divergence-refuses-before-recruitment
  (let [good {:schema :wm/preclick-author-reach-preview-v2
              :status :ready
              :target "M-ready"
              :selected-action-digest
              (outer-select/enactment-selection-sha selection)
              :expires-at (str (.plusSeconds (Instant/now) 120))}]
    (is (= good (runner/validate-author-reach-preview! good selection)))
    (testing "a stale action digest is a typed refusal"
      (let [failure (try
                      (runner/validate-author-reach-preview!
                       (assoc good :selected-action-digest "wrong") selection)
                      nil
                      (catch clojure.lang.ExceptionInfo e e))]
        (is (some? failure))
        (is (= :want-execution/preclick-author-reach-diverged
               (:failure-kind (ex-data failure))))))))

(deftest preview-does-not-read-prepared-acceptance
  (let [receipt (runtime/author-reach-preview-receipt
                 {:selection selection :retained-selection selection
                  :makeup {} :state {} :observation {} :focus-pin {}
                  :decision-as-of (str (Instant/now))})]
    (is (= :ready (:status receipt)))
    (is (= :outer-target-selected (:boundary receipt)))
    (is (not (contains? receipt :target-acceptance-declarations)))))

(deftest live-field-target-needs-no-prepared-acceptance
  (let [receipt (runtime/author-reach-preview-receipt
                 {:selection selection :retained-selection selection
                  :makeup {} :state {} :observation {} :focus-pin {}
                  :decision-as-of (str (Instant/now))})]
    (is (= :ready (:status receipt)))
    (is (= :outer-target-selected (:boundary receipt)))
    (is (not (contains? receipt :target-acceptance-declarations)))))

(deftest missing-production-verifier-is-a-preview-environment-refusal
  (with-redefs [clojure.core/requiring-resolve
                (fn [_] (throw (java.io.FileNotFoundException. "not on classpath")))]
    (let [failure (try
                    (#'runtime/verified-giraffe-run?
                     {:preclick/preview? true} (java.io.File. "/tmp"))
                    nil
                    (catch clojure.lang.ExceptionInfo e e))]
      (is (= :preview-environment (:kind (ex-data failure))))
      (is (= :futon3c.giraffe.run/verify-run
             (:component (ex-data failure)))))))

(deftest preview-refusals-never-enter-the-restart-debugger
  (let [waited? (atom false)
        failure (ex-info "preview failure" {:kind :preview-test})]
    (with-redefs [debugger/attached? (constantly true)
                  debugger/stoppable-failure? (constantly true)
                  debugger/await-restart! (fn [& _] (reset! waited? true))]
      (is (= :preview-test
             (:reason (#'runtime/outer-selection-failure
                       {:preclick/preview? true} failure))))
      (is (false? @waited?)))))

(deftest declarations-are-matched-per-selected-want
  (let [receipt (mission-contract/acceptance-readiness
                 {:target "M" :want [["M" :hole/a] ["M" :hole/b] ["M" :hole/c]]}
                 [{:token :hole/a :locator {:class :C4 :line 1}
                   :provenance {:source-file "m" :source-sha256 "s"}}
                  {:token :hole/b :locator {:class :C4 :line 2}
                   :provenance {:source-file "m" :source-sha256 "s"}}])]
    (is (= :record-only (:status receipt)))
    (is (= [:present :present :absent] (mapv :status (:by-want receipt))))
    (is (= [{:class :C4 :line 1} {:class :C4 :line 2}]
           (mapv #(get-in % [:acceptance :locator])
                 (take 2 (:by-want receipt)))))))

(deftest preview-ignores-declared-want-tokens
  (let [receipt (runtime/author-reach-preview-receipt
                 {:selection selection :retained-selection selection
                  :makeup {} :state {} :observation {} :focus-pin {}
                  :decision-as-of (str (Instant/now))})]
    (is (not (contains? receipt :target-acceptance-declarations)))))

(deftest want-census-is-retained-at-the-selection-stage
  (let [selected {:id "outer/1"}
        cell (#'runner/want-selection-cell selected {:entry {:id "entry/1"
                                                             :action {:target "M"
                                                                      :want [["M" :hole/a]
                                                                             ["M" :hole/b]]}}
                                                     :policies []})
        judgment (:judgment cell)
        record (runner/want-selection-record judgment)]
    (is (= {:schema :wm/selected-want-census-v1
            :status :recorded
            :target "M"
            :wants [["M" :hole/a] ["M" :hole/b]]}
           (:selected-want-census record)))
    (is (= (:selected-want-census judgment)
           (:selected-want-census (runner/want-selection-carried judgment))))))

(deftest historical-acceptance-does-not-control-author-want-report
  (let [action {:target "M" :want [["M" :hole/a] ["M" :hole/b]]}
        good (str "FULL_LOOP_WANT: "
                  (pr-str {:want ["M" :hole/a] :status :reached :demo {}}) "\n"
                  "FULL_LOOP_WANT: "
                  (pr-str {:want ["M" :hole/b] :status :blocked
                           :kind :target-has-no-mechanical-acceptance-declaration
                           :source {:path "/tmp/M.md" :sha256 "abc"}}))
        bad (str/replace good ":status :blocked" ":status :reached")]
    (is (empty? (runner/author-want-report-errors action good)))
    (is (empty? (runner/author-want-report-errors action bad)))))

(deftest author-prompt-does-not-pretype-from-historical-acceptance
  (let [action {:target "M" :want [["M" :hole/a] ["M" :hole/b]]}]
    (let [prompt (#'runner/author-prompt
                  {:author "a" :reviewer "r" :target-repository "/tmp"
                   :repository-plan {:allowed []}}
                  "M" {:id "M"} {:selected-action action} [])]
      (is (not (str/includes? prompt "PRE-TYPED BLOCKED WANTS")))
      (is (str/includes? prompt "diagnostics only")))))

(deftest no-actionable-want-replacement-is-an-explicit-allowed-transition
  (let [replacement (assoc-in selection [:selection :selected :target]
                              "M-replacement")
        transition (runner/preclick-replacement-transition
                    {:selected-action-digest
                     (outer-select/enactment-selection-sha selection)}
                    selection replacement)]
    (is (= :allowed (:status transition)))
    (is (= :no-actionable-want (:reason transition)))
    (is (not= (:from-selected-action-digest transition)
              (:to-selected-action-digest transition)))))
