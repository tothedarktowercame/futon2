(ns futon2.aif.flight-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.flight :as flight]
            [futon2.aif.wm.construction-inputs :as construction-inputs]))

(def target "M-test")
(def wants [:a :b :c])

(def sources {:wants {target wants "M-other" [:z]}})

(defn- new-flight [& [ws]]
  (flight/start {:target target}
                (or ws {:kind :checkbox}) {:id "flight-t"}))

(deftest abstention-missing-input-is-recorded-as-a-need
  (let [f (flight/record-click (new-flight)
                               {:click-id "c1" :wants wants
                                :before {:a false} :after {:a true}
                                :abstention {:kind :no-admitted-interpretation
                                             :missing :interpretations}})]
    (is (= [{:click-id "c1" :kind :no-admitted-interpretation :missing :interpretations}]
           (:needs f)))))

(deftest operator-declared-wants-are-typed
  (let [f (new-flight {:kind :operator-declared :wants [:x] :declared-by "test"})
        {:keys [wants source]} (flight/click-wants f sources)]
    (is (= [:x] wants))
    (is (= :operator-declared (:kind source)))))

(deftest judge-assembles-only-the-flight-target
  (let [input {:targets [target "M-other" "T-occ-z"]
               :sources {:wants {target [:a] "M-other" [:z]} :horizon-steps 2}}
        f {:target target :wants [:a :b :c :d]}
        out (construction-inputs/flight-assembly-input f input)]
    (is (= [target] (:targets out)))
    (is (= [:a :b :c :d] (get-in out [:sources :wants target])))
    (is (= input (construction-inputs/flight-assembly-input nil input)) "no flight: unchanged")))

(deftest a-want-the-flight-already-observed-true-is-not-declared-open
  ;; Held run 2026-11-07-ebaa2c4f (repair wm-click-loop-repair-71d22b03):
  ;; the dispatched action carried a want already observed true at the
  ;; pre-author baseline (a criterion stated **Met.** by an earlier
  ;; attempt's tick), the selected-want policy refused it
  ;; :selected-want-true-before, and no target-repo commit could cure the
  ;; refusal — guardrail refusal, illegal-refusal close hold. A
  ;; universe-true want is a fact, not open work: it is not declared to
  ;; the tick, and its observed value rides :universes.
  (let [input {:targets [target] :sources {:wants {target [:a]}}}
        f {:target target :wants [:a :b :c :d]
           :universe {:a true :b false}}
        out (construction-inputs/flight-assembly-input f input)]
    (is (= [:b :c :d] (get-in out [:sources :wants target]))
        "the observed-true want is not declared; false and unknown ones stay")
    (is (= {:a true :b false} (get-in out [:sources :universes target]))
        "the met want remains a universe fact")))

(deftest a-flight-target-the-sources-never-declared-gets-a-context
  ;; bad case: M-futon-seams has no hand source and no checkbox, so the
  ;; tick's :context-of knows nothing of it and assembly refused it
  ;; :beta-not-declared
  (let [input {:targets ["M-other"] :sources {:context-of (fn [t] (when (= t "M-other") :OTHER))}}
        out (construction-inputs/flight-assembly-input {:target "M-seams" :wants []} input)
        cf (get-in out [:sources :context-of])]
    (is (= :WM (cf "M-seams")))
    (is (= :OTHER (cf "M-other")) "a context the sources give still wins")
    (is (= :X ((get-in (construction-inputs/flight-assembly-input {:target "M-seams" :wants [] :context :X} input)
                       [:sources :context-of]) "M-seams")))))
