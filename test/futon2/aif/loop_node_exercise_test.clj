(ns futon2.aif.loop-node-exercise-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.loop-node-exercise :as exercise]))

(def exercised
  {:abstention {:status :not-abstained}
   :selection-law {:policy-comparison {:status :compared}}
   :selection-certificate
   {:candidates [{:policy {:target "M-x" :precedence [:p1 :p2]
                           :enacted-steps {:p1 :p1 :p2 :p2}}
                  :class-emission {:status :computed :consumed-in-g? true :risk 1.0
                                   :model {:kind :class-emission :horizon 4
                                           :class-preference {4 {:focused 1}}}}}
                 {:policy {:target "M-y" :precedence [:p3 :p4]
                           :enacted-steps {:p3 :p3 :p4 :p4}}
                  :class-emission {:status :computed :consumed-in-g? true :risk 1.0
                                   :model {:kind :class-emission :horizon 4
                                           :class-preference {4 {:focused 1}}}}}]
    :policies [{:id :C1} {:id :C2}]
    :policy-precision-state {:temperature 0.75
                             :probabilities {:C1 0.6 :C2 0.4}}}})

(deftest distinguishes-exercised-nodes-from-declared-machinery
  (let [r (exercise/receipt exercised)]
    (is (= :complete (:status r)))
    (is (= {:present 4 :bypassed 0 :refused 0} (:counts r)))
    (is (every? #(= :present (:status %)) (vals (:by-node r))))))

(deftest live-selected-shape-continues-with-four-absences
  ;; Verbatim selected target/policy from f9abc990's debugger stop.
  (let [decision {:status :selected
                  :action {:kind :cascade-candidate :target "M-custom-harness"
                           :id "M-custom-harness/policy-e22941ff9f6a8f30c06a"}}
        measured (exercise/require-complete! decision)
        r (get-in measured [:selection-certificate :loop-node-exercise])]
    (is (= (:action decision) (:action measured)))
    (is (= :selected (:status measured)))
    (is (= {:present 0 :bypassed 0 :refused 4} (:counts r)))
    (is (= {:R6 :candidate-space-not-retained
            :R13 :policy-rollout-evidence-not-retained
            :R14 :selection-posterior-not-retained
            :CTAU-CLASS :class-preference-evidence-not-retained}
           (update-vals (:by-node r) :reason)))
    (is (= :incomplete (:status r)))))

(deftest complete-exercise-crosses-the-launch-gate
  (let [measured (exercise/require-complete! exercised)]
    (is (= (exercise/receipt exercised)
           (get-in measured [:selection-certificate :loop-node-exercise])))
    (is (= (:selection-law exercised) (:selection-law measured)))))

(deftest meta-repair-selection-records-ordinary-node-absence
  (let [decision {:status :selected :action {:target "A-self-heal"}
                  :selection-law {:applied :meta-algorithm-selection
                                  :source :outer-task-selection
                                  :algorithm-id "A-self-heal"}}
        r (get-in (exercise/require-complete! decision)
                  [:selection-certificate :loop-node-exercise])]
    (is (= :incomplete (:status r)))
    (is (= {:present 0 :bypassed 0 :refused 4} (:counts r)))
    (is (every? #(= :meta-algorithm-wrong-route (:reason %)) (vals (:by-node r))))))

(deftest abstention-rationale-is-measured-not-invented
  (doseq [refusals [[{:kind :no-problems :target "E-x"}] []]]
    (let [decision {:status :abstained :refusals refusals}
          r (get-in (exercise/require-complete! decision)
                    [:selection-certificate :loop-node-exercise])]
      (is (= (if (seq refusals) :complete :incomplete) (:status r)))
      (is (= 4 (get-in r [:counts (if (seq refusals) :bypassed :refused)]))))))

(deftest a-want-decision-keeps-its-receipt-beside-it
  ;; shot 5, S1 part 3a: no certificate is made for a want decision
  (let [decision {:selection-boundary :outer-selection
                  :action {:id "M-w#c-1" :kind :want-cascade}}
        measured (exercise/require-complete! decision)]
    (is (not (contains? measured :selection-certificate)))
    (is (= (exercise/receipt decision) (:loop-node-exercise measured)))
    (is (= decision (dissoc measured :loop-node-exercise)))))

;; ---------------------------------------------------------------------------
;; Shot 5, S1 part 3c: a want decision's receipt, read from choice-facts only

(def ^:private want-menu
  {:target "M-w" :rule {} :score-law {}
   :policies [{:cascade-id "M-w#a" :score {:G 0.1}}
              {:cascade-id "M-w#b" :score {:G 0.2}}]})

(def ^:private want
  {:selection-boundary :outer-selection
   :action {:id "M-w#a" :kind :want-cascade}
   :want-selection/scored-menu want-menu})

(def want-reasons
  {:R13 [:not-applicable :want-policy-is-one-co-application-no-horizon]
   :R14 [:refused :want-beta-not-recorded]
   :CTAU-CLASS [:refused :want-class-preference-not-kept]})

(defn- status-and-reason [node] [(:status node) (:reason node)])

(deftest a-want-receipt-names-what-does-not-apply
  (let [r (exercise/receipt want)]
    (println "want receipt ->" (pr-str r))
    (is (= {:node :R6 :status :present
            :evidence {:candidate-count 2 :policy-count 2 :choice :want-selection}}
           (get-in r [:by-node :R6])))
    (is (= want-reasons (update-vals (dissoc (:by-node r) :R6) status-and-reason)))
    (is (= {:present 1 :bypassed 0 :refused 2 :not-applicable 1} (:counts r)))
    (is (= :incomplete (:status r)))))

(deftest a-want-receipt-keeps-a-computed-beta
  ;; R14 B2b: the beta want-selection-precision computes, kept on the decision
  (let [beta {:value 1.25 :status :r20-computed
              :menu {:policy-ids ["M-w#a" "M-w#b"] :menu-sha256 "abc"}
              :habit {:source :uniform}}
        r (exercise/receipt (assoc want :beta beta))]
    (println "want receipt with beta ->" (pr-str (get-in r [:by-node :R14])))
    (is (= {:node :R14 :status :present
            :evidence {:beta 1.25 :beta-status :r20-computed :menu-sha256 "abc"
                       :habit :uniform :choice :want-selection}}
           (get-in r [:by-node :R14])))
    (is (= {:present 2 :bypassed 0 :refused 1 :not-applicable 1} (:counts r)))))

(deftest bad-case-an-absent-beta-refuses-r14-with-its-reason
  (let [r (exercise/receipt (assoc want :beta {:status :absent :reason :missing-f
                                               :missing [:missing-f]}))]
    (println "bad case 4 ->" (pr-str (get-in r [:by-node :R14])))
    (is (= {:node :R14 :status :refused :reason :missing-f}
           (get-in r [:by-node :R14])))
    (is (= {:present 1 :bypassed 0 :refused 2 :not-applicable 1} (:counts r)))))

(deftest a-want-typed-abstention-keeps-its-receipt
  (let [refusals [{:kind :no-problems :target "E-x"}]
        r (exercise/receipt (assoc want :status :abstained :refusals refusals))]
    (println "want typed abstention ->" (pr-str r))
    (is (= (exercise/receipt {:status :abstained :refusals refusals}) r)
        "the same receipt a judge-side typed abstention gets, as before part 3c")
    (is (= {:present 0 :bypassed 4 :refused 0} (:counts r)))
    (is (= :complete (:status r)))))

(deftest bad-case-a-not-applicable-node-is-not-complete
  (let [tally @#'exercise/tally
        present {:node :R6 :status :present :evidence {}}
        by-node {:R6 present :R13 present :R14 present
                 :CTAU-CLASS {:node :CTAU-CLASS :status :not-applicable :reason :x}}
        r (tally by-node {:present 0 :bypassed 0 :refused 0 :not-applicable 0})]
    (println "bad case 1 ->" (pr-str (select-keys r [:status :counts])))
    (is (= {:present 3 :bypassed 0 :refused 0 :not-applicable 1} (:counts r)))
    (is (= :incomplete (:status r)))
    (is (= :complete (:status (tally (assoc by-node :CTAU-CLASS present)
                                     {:present 0 :bypassed 0 :refused 0}))))))

(deftest bad-case-a-judge-decision-without-its-posterior-is-still-refused
  (let [decision (update exercised :selection-certificate dissoc :policy-precision-state)
        r (exercise/receipt decision)]
    (println "bad case 2 ->" (pr-str (get-in r [:by-node :R14])))
    (is (= {:node :R14 :status :refused :reason :selection-posterior-not-retained}
           (get-in r [:by-node :R14])))
    (is (not (contains? (:counts r) :not-applicable))
        "a judge receipt keeps its three counts")))

(deftest bad-case-a-want-decision-without-its-menu-refuses-r6
  (let [r (exercise/receipt (dissoc want :want-selection/scored-menu))]
    (println "bad case 3 ->" (pr-str (get-in r [:by-node :R6])))
    (is (= {:node :R6 :status :refused :reason :want-selection-scored-policies-not-kept}
           (get-in r [:by-node :R6])))
    (is (= {:present 0 :bypassed 0 :refused 3 :not-applicable 1} (:counts r)))))
