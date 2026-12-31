(ns futon2.aif.wm.lifecycle-first-fit-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-start :as start]))

;; LifecycleFirstFit.Example and LifecycleStart.Example.single.
(def text "Press busy.\nJobs clash.")
(def reading {:source {:path "a" :sha256 "hash"} :content-sha256 "hash" :receipt "receipt"})
(def hole {:id "initial" :place {:reading reading :span [0 0]}
           :resolver {:kind :agent :identity "agent"} :typing {:kind :untyped}})
(def row {:hole hole :scope :in-scope :needs [] :belief 1/2})
(def mission {:entry {:id "a" :link [:single "x"] :needs [] :delivered false :in-scope true}
              :rows [row] :stated #{} :want-of {"initial" #{2}}})
(def statement "Schedule the jobs in separate slots.")
(def pattern {:pattern ["press" "press-v1"] :reading reading :row-id "initial"
              :square {:if #{0} :however #{1} :because #{0} :then #{2}}
              :cite {0 {:start-byte 0 :end-byte 11} 1 {:start-byte 12 :end-byte 23}}
              :statement statement :fitter "writer" :judge "reader" :verdict :fits
              :joint {:tension true :ground true :result true}})
(def receipt "synthetic:adequacy-review")
(defn verdict [judgment]
  [:typing {:text text :fit pattern :verdict judgment :receipt receipt}])

(def typed-hole (assoc hole :typing {:kind :typed :statement statement}))
(def typed-row (assoc row :hole typed-hole))
(def observation
  {:proposal statement :pattern ["press" "press-v1"] :verdict :adequate
   :evidence {:hole-id "initial" :instrument {:modality "test" :revision "tool"
                                              :code-hash "code" :reliability 9/10}
              :value :passing-witness :cost :low :artifact-revision "hash"
              :author "writer" :judge "reader" :evidence [:external-judgment receipt]}})
(def accepted {:before hole :observation observation :prior-adequate 1/2
               :posterior-adequate 9/10 :threshold {:owner "joe" :value 4/5} :after typed-hole})
(def refused {:before hole :observation (-> observation
                                            (assoc :verdict :inadequate)
                                            (assoc-in [:evidence :value] :recorded-mismatch))
              :prior-adequate 1/2 :posterior-adequate 1/10
              :threshold {:owner "joe" :value 4/5} :after hole})

(deftest passages-and-fit
  ;; passages, cited, joint, fit, emptyFails, shorterText and added.
  (is (= 23 (alength (.getBytes text "UTF-8"))))
  (is (= "Press busy." (subs text 0 11)))
  (is (= "Jobs clash." (subs text 12 23)))
  (is (= {:failed #{} :row row} (fit/eligibility mission text [] pattern)))
  (is (true? (fit/no-eligible? mission text [] [])))
  (is (false? (fit/no-eligible? mission text [] [pattern])))
  (let [empty-span (assoc pattern :cite {0 {:start-byte 0 :end-byte 0}
                                        1 {:start-byte 0 :end-byte 0}})]
    (is (= #{:citation} (:failed (fit/eligibility mission text [] empty-span))))
    (is (true? (fit/no-eligible? mission text [] [empty-span])))
    (is (false? (fit/no-eligible? mission text [] [pattern empty-span]))))
  (is (= #{:citation} (:failed (fit/eligibility mission "Press busy." [] pattern))))
  (is (= #{:citation} (:failed (fit/eligibility mission text [] (assoc-in pattern [:cite 1 :end-byte] 12)))))
  ;; A 21-character text with 23 bytes still admits [12,23).
  (is (= #{} (:failed (fit/eligibility mission "Press busy.\nJobs cl★." [] pattern)))))

(deftest written-and-rejected
  ;; written, rejected, rejected_pattern and fresh_agrees.
  (is (= {:mission (assoc mission :rows [typed-row]) :breadcrumbs [accepted]}
         (fit/write mission [] (verdict :adequate))))
  (is (= {:mission mission :breadcrumbs [refused]}
         (fit/write mission [] (verdict :inadequate))))
  (is (= ["initial" ["press" "press-v1"] "hash"]
         (fit/question pattern) (fit/asked refused) (fit/asked accepted))))

(def other (assoc-in row [:hole :id] "other"))
(def two (assoc mission :rows [row other] :want-of {"initial" #{0} "other" #{1}}))
(def alt (assoc pattern :pattern ["press-alt" "press-v1"]))
(def second-pattern (assoc pattern :row-id "other" :pattern ["other-press" "press-v1"]))
(def catalogue [pattern alt second-pattern])
(def typed-two (assoc two :rows [typed-row other] :want-of {"initial" #{2} "other" #{1}}))

(deftest two-rows
  ;; eligible0, eligible1, eligible2, acceptedValues, refusedValues.
  (is (= [{:row row :failed #{}} {:row row :failed #{}} {:row other :failed #{}}]
         (mapv #(fit/eligibility two text [] %) catalogue)))
  (is (= {:mission typed-two :breadcrumbs [accepted]} (fit/write two [] (verdict :adequate))))
  (is (= {:mission two :breadcrumbs [refused]} (fit/write two [] (verdict :inadequate))))
  (is (= {:mission (assoc typed-two :rows [typed-row typed-row other]) :breadcrumbs [accepted]}
         (fit/write (assoc two :rows [row row other]) [] (verdict :adequate))))
  (is (= {:mission two :failed #{:fresh} :breadcrumbs []}
         (fit/write two [refused] (verdict :adequate))))
  (is (= {:mission typed-two :failed #{:untyped :work} :breadcrumbs []}
         (fit/write typed-two [accepted] (assoc-in (verdict :adequate) [1 :fit] alt))))
  (is (= [:partial #{"initial" "other"}] (start/report typed-two #{}))))

(deftest latest-question
  ;; alternativeBlocked, trailExample, duplicateBlocked, laterAdequate.
  (is (= #{:untyped :work} (:failed (fit/eligibility typed-two text [accepted] alt))))
  (is (= [#{:fresh} #{} #{}] (mapv #(:failed (fit/eligibility two text [refused] %)) catalogue)))
  (is (true? (fit/no-eligible? two text [refused] [pattern pattern])))
  (is (false? (fit/no-eligible? two text [refused] catalogue)))
  (is (= #{} (:failed (fit/eligibility two text [refused accepted] pattern))))
  (is (= #{:fresh} (:failed (fit/eligibility two text [accepted refused] pattern))))
  (is (= #{} (:failed (fit/eligibility two text [refused] (assoc pattern :pattern ["press" "v2"])))))
  (let [changed (assoc reading :content-sha256 "new")
        updated (assoc-in two [:rows 0 :hole :place :reading] changed)]
    (is (= #{} (:failed (fit/eligibility updated text [refused] (assoc pattern :reading changed)))))
    (is (= #{:reading} (:failed (fit/eligibility updated text [] pattern))))))

(deftest distinct-goals
  ;; DistinctGoals, EligibleIndex.distinct, keepsGoals and secondBlocked.
  (is (fit/distinct-goals? two))
  (is (fit/distinct-goals? typed-two))
  (is (fit/distinct-goals? (assoc two :rows [row row other])))
  (is (false? (fit/distinct-goals? (assoc two :rows [row (assoc row :belief 1/3)]))))
  (is (false? (fit/distinct-goals? (assoc two :want-of {}))))
  (is (= {:row other :failed #{:distinct}}
         (fit/eligibility typed-two text [accepted] second-pattern)))
  (is (= {:mission typed-two :failed #{:distinct} :breadcrumbs []}
         (fit/write typed-two [accepted] (assoc-in (verdict :adequate) [1 :fit] second-pattern))))
  (let [same-goal (assoc-in two [:want-of "other"] #{2})
        aside (assoc-in same-goal [:rows 1 :scope] :set-aside)
        overlap (assoc-in two [:want-of "other"] #{1 2})]
    (is (= #{:distinct} (:failed (fit/eligibility same-goal text [] pattern))))
    (is (= #{} (:failed (fit/eligibility aside text [] pattern))))
    (is (= #{} (:failed (fit/eligibility overlap text [] pattern))))
    (is (= #{} (:failed (fit/eligibility mission text [] pattern))))
    (is (fit/distinct-goals? (assoc-in aside [:want-of "initial"] #{2})))
    (is (= #{:outstanding :distinct}
           (:failed (fit/eligibility (update two :want-of dissoc "other") text []
                                     (assoc-in pattern [:square :then] #{})))))))

(deftest outstanding-goals
  ;; premature, CitedFit, EligibleIndex.outstanding and contextOf. The two
  ;; outstanding tests can fail separately. LifecycleHoleContext.Filled needs
  ;; an in-scope row, so a set-aside row contributes nothing.
  (let [empty-then (assoc-in pattern [:square :then] #{})
        filled (assoc-in other [:hole :typing] {:kind :filled :statement "done"})
        held (assoc two :rows [row filled] :stated #{:known})
        aside (assoc-in held [:rows 1 :scope] :set-aside)
        moved (assoc aside :want-of {"initial" #{1} "other" #{1}})]
    (is (= #{:outstanding} (:failed (fit/eligibility mission text [] empty-then))))
    (is (= #{1 :known} (fit/facts held)))
    (is (= #{:known} (fit/facts aside)))
    ;; The set-aside row owes the same fact, which is therefore still outstanding.
    (is (= #{} (:failed (fit/row-conditions moved "initial"))))
    (is (= #{:goal-outstanding}
           (:failed (fit/row-conditions (assoc-in moved [:rows 1 :scope] :in-scope) "initial"))))
    (is (= #{:untyped :in-scope :work} (:failed (fit/row-conditions (assoc aside :want-of {"other" #{5}}) "other"))))
    (is (= #{:goal-outstanding} (:failed (fit/eligibility (assoc held :stated #{0}) text [] pattern))))
    (is (= #{:outstanding} (:failed (fit/eligibility (assoc held :stated #{2}) text [] pattern))))
    (is (= #{} (fit/facts two)))))

(deftest conditions
  ;; Cited, JointFit, CanWork and EligibleIndex.unique.
  (doseq [[entry failure] [[(assoc pattern :judge "writer") :independent]
                           [(assoc pattern :judge "") :judge]
                           [(assoc pattern :fitter "") :fitter]
                           [(assoc pattern :verdict :does-not) :fits]
                           [(assoc pattern :verdict :could-not-say) :fits]
                           [(-> pattern (assoc-in [:square :however] #{}) (update :cite dissoc 1)) :however]
                           [(assoc-in pattern [:joint :tension] false) :tension]
                           [(assoc-in pattern [:joint :ground] false) :ground]
                           [(assoc-in pattern [:joint :result] false) :result]
                           [(-> pattern (assoc :row-id "missing") (assoc-in [:square :then] #{3})) :listed]]]
    (is (= #{failure} (:failed (fit/eligibility mission text [] entry)))))
  (doseq [[r expected] [[(assoc row :scope :set-aside) #{:in-scope :work}]
                        [(assoc-in row [:hole :resolver] {:kind :operator}) #{:work}]
                        [(assoc-in row [:hole :typing] {:kind :filled :statement "done"})
                         #{:untyped :unfilled :work :goal-outstanding :outstanding}]]]
    (is (= expected (:failed (fit/eligibility (assoc mission :rows [r]) text [] pattern)))))
  (is (= #{:unique} (:failed (fit/eligibility (assoc mission :rows [row (assoc row :belief 1/3)])
                                             text [] pattern)))))

(deftest facts-are-edn
  (let [entry (assoc pattern :square {:if #{nil} :however #{{:x [1 2]}} :because #{nil} :then #{'done}}
                             :cite {nil {:start-byte 0 :end-byte 11} {:x [1 2]} {:start-byte 12 :end-byte 23}})]
    (is (= #{} (:failed (fit/eligibility mission text [] entry))))
    (is (= #{{:x [1 2]}} (fit/facts (assoc mission :stated #{{:x [1 2]}}))))))

(deftest malformed
  (doseq [[bad paths] [[(dissoc pattern :statement) #{[:statement]}]
                       [(assoc pattern :extra true :judge 3 :verdict :unknown) #{[:extra] [:judge] [:verdict]}]
                       [(assoc pattern :pattern ["p"]) #{[:pattern]}]
                       [(assoc-in pattern [:reading :content-sha256] nil) #{[:reading :content-sha256]}]
                       [(assoc-in pattern [:square :if] [0]) #{[:square :if]}]
                       [(assoc-in pattern [:square :then] #{identity}) #{[:square :then]}]
                       [(assoc-in pattern [:joint :ground] 1) #{[:joint :ground]}]
                       [(assoc-in pattern [:cite 1 :start-byte] -1) #{[:cite 1 :start-byte]}]
                       [(assoc pattern :cite {2 {:start-byte 0 :end-byte 2}}) #{[:cite 0] [:cite 1] [:cite 2]}]]]
    (is (= {:error :malformed-entry :fields paths} (fit/eligibility mission text [] bad))))
  (is (= {:error :malformed-entry :fields #{[:judge]} :index 1}
         (fit/no-eligible? mission text [] [pattern (dissoc pattern :judge)])))
  (doseq [[bad paths] [[:nothing #{[:typing]}]
                       [(assoc-in (verdict :adequate) [1 :verdict] :fits) #{[:verdict]}]
                       [(assoc-in (verdict :adequate) [1 :text] nil) #{[:text]}]
                       [(update (verdict :adequate) 1 dissoc :receipt) #{[:receipt]}]
                       [(assoc-in (verdict :adequate) [1 :extra] true) #{[:extra]}]
                       [(update-in (verdict :adequate) [1 :fit :cite] dissoc 1) #{[:fit :cite 1]}]]]
    (is (= {:error :malformed-verdict :fields paths} (fit/write mission [] bad)))))
