(ns futon2.aif.preclick-author-reach-test
  (:require [clojure.test :refer [deftest is testing]]
            [clojure.string :as str]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.cascade-sources :as cascade-sources]
            [futon2.aif.area-focus :as area-focus]
            [futon2.aif.c1-exclusion :as c1-exclusion]
            [futon2.aif.effective-run-history :as effective-run-history]
            [futon2.aif.outer-observation :as outer-observation]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.placement-adapter :as placement-adapter]
            [futon2.aif.previous-run :as previous-run]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.aif.selected-mission-contract :as mission-contract])
  (:import [java.time Instant]))

(def selection
  {:cascade-id "c"
   :cascade-digest "d"
   :chosen-class :implement
   :selection {:selected {:target "M-ready"}}})

(deftest preview-and-click-share-the-real-selector-var
  (let [seen (atom nil)]
    (with-redefs [outer-select/select
                  (fn [makeup state observation]
                    (reset! seen [makeup state observation])
                    selection)]
      (is (= selection
             (runtime/select-outer-action {:m 1} {:s 2} {:o 3})))
      (is (= [{:m 1} {:s 2} {:o 3}] @seen)))))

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

(deftest target-without-acceptance-never-produces-a-ready-preview
  (with-redefs [cascade-sources/acceptances-of (constantly [])
                cascade-sources/target-declared? (constantly true)]
    (let [receipt (runtime/author-reach-preview-receipt
                   {:selection selection :retained-selection selection
                    :makeup {} :state {} :observation {} :focus-pin {}
                    :decision-as-of (str (Instant/now))})]
      (is (= :refused (:status receipt)))
      (is (= :acceptance-declaration-absent (:boundary receipt)))
      (is (= :target-has-no-mechanical-acceptance-declaration
             (:reason receipt))))))

(deftest live-field-target-outside-cascade-sources-is-record-only
  (with-redefs [cascade-sources/acceptances-of (constantly [])
                cascade-sources/target-declared? (constantly false)]
    (let [receipt (runtime/author-reach-preview-receipt
                   {:selection selection :retained-selection selection
                    :makeup {} :state {} :observation {} :focus-pin {}
                    :decision-as-of (str (Instant/now))})]
      (is (= :ready (:status receipt)))
      (is (= :outer-target-selected (:boundary receipt)))
      (is (= :not-declared-in-cascade-sources
             (get-in receipt [:target-acceptance-declarations :status]))))))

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
    (is (= :ready (:status receipt)))
    (is (= [:present :present :absent] (mapv :status (:by-want receipt))))
    (is (= [{:class :C4 :line 1} {:class :C4 :line 2}]
           (mapv #(get-in % [:acceptance :locator])
                 (take 2 (:by-want receipt)))))))

(deftest preview-lists-every-declared-want-token
  (let [declarations [{:token :hole/a :locator {:line 1} :provenance {:sha "a"}}
                      {:token :hole/b :locator {:line 2} :provenance {:sha "b"}}]]
    (with-redefs [cascade-sources/acceptances-of (constantly declarations)]
      (let [receipt (runtime/author-reach-preview-receipt
                     {:selection selection :retained-selection selection
                      :makeup {} :state {} :observation {} :focus-pin {}
                      :decision-as-of (str (Instant/now))})]
        (is (= [:hole/a :hole/b]
               (get-in receipt [:target-acceptance-declarations
                                :declared-want-tokens])))
        (is (= [{:line 1} {:line 2}]
               (mapv :locator
                     (get-in receipt [:target-acceptance-declarations
                                      :declarations]))))))))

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

(deftest uncovered-want-is-pretyped-blocked-and-cannot-be-reached
  (let [action {:target "M" :want [["M" :hole/a] ["M" :hole/b]]}
        acceptance {:token :hole/a :locator {:class :C4}
                    :provenance {:source-file "/tmp/M.md"
                                 :source-sha256 "abc"}}
        good (str "FULL_LOOP_WANT: "
                  (pr-str {:want ["M" :hole/a] :status :reached :demo {}}) "\n"
                  "FULL_LOOP_WANT: "
                  (pr-str {:want ["M" :hole/b] :status :blocked
                           :kind :target-has-no-mechanical-acceptance-declaration
                           :source {:path "/tmp/M.md" :sha256 "abc"}}))
        bad (str/replace good ":status :blocked" ":status :reached")]
    (with-redefs [cascade-sources/acceptances-of (constantly [acceptance])
                  cascade-sources/target-declared? (constantly true)]
      (is (empty? (runner/author-want-report-errors action good)))
      (is (some #(= :author-want-uncovered-claimed-reached (:kind %))
                (runner/author-want-report-errors action bad))))))

(deftest author-prompt-spells-out-uncovered-want-row
  (let [action {:target "M" :want [["M" :hole/a] ["M" :hole/b]]}
        acceptance {:token :hole/a :locator {:class :C4}
                    :provenance {:source-file "/tmp/M.md"
                                 :source-sha256 "abc"}}]
    (with-redefs [cascade-sources/acceptances-of (constantly [acceptance])
                  cascade-sources/target-declared? (constantly true)]
      (let [prompt (#'runner/author-prompt
                    {:author "a" :reviewer "r" :target-repository "/tmp"
                     :repository-plan {:allowed []}}
                    "M" {:id "M"} {:selected-action action} [])]
        (is (str/includes? prompt "PRE-TYPED BLOCKED WANTS"))
        (is (str/includes? prompt ":want [\"M\" :hole/b]"))
        (is (str/includes? prompt
                           ":kind :target-has-no-mechanical-acceptance-declaration"))))))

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

(deftest preview-author-reach-calls-the-production-selector-seam-once
  (let [calls (atom 0)
        observation {:giraffe/run-id "g"
                     :giraffe/manifest-sha256 "gm"
                     :field [] :outer-field/excluded []
                     :focus :f :focus/source {:path "focus"}
                     :relation (fn [_ _] :related)
                     :source-by-target {"M-ready" {:path "mission"}}}]
    (with-redefs-fn
      {#'runtime/find-giraffe-run (constantly "/tmp/g")
       #'outer-state/load-makeup (constantly {:makeup/sha256 "m"})
       #'outer-state/read-state (constantly {})
       #'area-focus/load-corpus (constantly [])
       #'area-focus/newest-retained
       (constantly {:path "focus" :sha256 "f" :manifest {}})
       #'outer-observation/outer-observation (constantly observation)
       #'runtime/observe-bracketed! (fn [_ _ f] (f))
       #'placement-adapter/load-placements (constantly {})
       #'placement-adapter/annotate (fn [o _] o)
       #'runtime/resolve-pending-learning
       (fn [_ _ state _ _] {:status :none :state state})
       #'outer-state/discharge-absent-ending identity
       #'outer-state/retire-stale-trial (fn [state] {:status :unchanged :state state})
       #'runtime/close-or-refuse-trial (fn [state _] {:status :open :state state})
       #'effective-run-history/index-rows (constantly [])
       #'c1-exclusion/field-exclusions (constantly [])
       #'previous-run/selection-predecessor (constantly nil)
       #'runtime/open-incomplete-trial (constantly nil)
       #'runtime/select-outer-action
       (fn [_ _ _] (swap! calls inc) selection)
       #'cascade-sources/acceptances-of
       (constantly [{:token :hole/x :locator {:class :C4}
                     :provenance {:source-file "m" :source-sha256 "s"}}])}
      #(let [receipt (runtime/preview-author-reach
                      {:selection-record/census (delay {})
                       :operator-focus/manifest-dir "/tmp"})]
         (is (= 1 @calls) (pr-str receipt))
         (is (= :ready (:status receipt)) (pr-str receipt))))))
