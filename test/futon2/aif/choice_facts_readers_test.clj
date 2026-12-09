(ns futon2.aif.choice-facts-readers-test
  "Shot 5, box S1, part 2a: the readers that write on every click read a want
  choice through choice-facts/facts. Selection reasons' :rank, the click's
  :chosen :candidate (run record and flight-runner/click-summary), the
  terminal receipt's G row, and the Q6 valence carry's precision row.

  The want clicks are want-after-selection-click-test's click!: the real
  run-want-selection and after-selection, recruitment and execution stubbed.
  The two-policy click appends a second policy scored by the real want
  scorer and gives every policy a habit, so beta is computed."
  (:require [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.affective-level :as affective-level]
            [futon2.aif.choice-facts :as choice-facts]
            [futon2.aif.flight-runner :as flight-runner]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.g-term-decomposition :as decomposition]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.want-after-selection-click-test :as click-test]
            [futon2.aif.want-cascade-acceptance :as acceptance]
            [futon2.aif.want-execution :as want-execution]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.aif.wm.terminal-receipt :as terminal-receipt]
            [futon2.test-support.runner-fixture :as fixture]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)

(use-fixtures
 :each
 (fn [f]
   (debugger/detach!)
   (try
     (binding [runner/*wm-status-reporting?* false]
       (with-redefs [tripwire/observe! (fn [& _])
                     runner/refuse-on-runner-source-drift! (fn [] nil)]
         (f)))
     (finally (debugger/detach!)))))

(def ^:private click! @#'click-test/click!)
(def ^:private canonical @#'click-test/canonical)
(defn- ready [entry] {:status :cascade-ready :cascade-digest (canonical entry)})

(defn- two-policies-with-habits [opts selection]
  (let [result (want-execution/after-selection opts selection)
        p (first (:policies result))
        variant {:id (str (:cascade-id p) "-one-node")
                 :wants (:wants p) :nodes [(first (:nodes p))]}]
    (-> result
        (update :policies conj {:cascade-id (:id variant) :wants (:wants p)
                                :nodes (:nodes variant)
                                :score (acceptance/score variant {})})
        (update :policies (fn [ps] (mapv #(assoc % :habit 0.5 :f-status :not-applicable) ps))))))

(def ^:private clicks
  (delay {:one (click! "readers-one" ready)
          :two (click! "readers-two" ready {:want-execution-fn two-policies-with-habits})}))

(defn- decision-of [{:keys [result]}]
  (get-in result [:checkpoints :selection :judgment :controller-decision]))

(defn- stripped [click] (dissoc (decision-of click) choice-facts/scored-menu-key))

(def ^:private absence
  {:schema :wm/choice-facts-v1 :status :absent :choice :want-selection
   :reason :want-selection-scored-policies-not-kept})

(def ^:private judge-decision
  (delay (get-in ((:judge-fn (fixture/isolated-runner-opts)) nil) [:judgement :decision])))

(deftest rank-is-the-chosen-policys-position-in-the-rule-order
  (let [{:keys [one two]} @clicks]
    (doseq [[label click] [[:one one] [:two two]]]
      (is (nil? (get-in click [:result :thrown])) (pr-str label))
      (is (= 1 (get-in click [:result :checkpoints :selection :judgment
                              :selection-reasons :rank]))
          (str label ": the bound policy is first under the rule")))
    (is (= [1 2] (mapv :rank (:candidates (choice-facts/facts (decision-of two))))))
    (testing "bad case: menu removed"
      (let [r (runner/want-choice-rank (stripped one))]
        (println "rank, menu removed ->" (pr-str r))
        (is (= {:rank absence} r))))
    (testing "bad case: a menu out of the rule's order is no rank at all"
      (let [d (update-in (decision-of two) [choice-facts/scored-menu-key :policies]
                         (comp vec reverse))
            f (choice-facts/facts d)]
        (println "facts, menu reversed ->" (pr-str f))
        (is (= :want-menu-not-in-rule-order (:reason f)))
        (is (= :absent (get-in (runner/want-choice-rank d) [:rank :status])))))
    (testing "judge: :rank stays the decision's own"
      (is (= {} (runner/want-choice-rank @judge-decision))))))

(deftest the-chosen-candidate-is-the-want-policy-id
  (let [{:keys [one]} @clicks
        record (:record one)
        id (get-in record [:decision :chosen :id])]
    (is (= id (get-in record [:decision :chosen :candidate])))
    (is (= id (get-in (flight-runner/click-summary "M-test" "r" (:result one))
                      [:chosen :candidate])))
    (is (= id (get-in (flight-runner/record-summary "M-test" "r" record)
                      [:chosen :candidate])))
    (testing "bad case: menu removed"
      (let [s (runner/chosen-summary (stripped one))
            c (flight-runner/click-summary
               "M-test" "r" (assoc-in (:result one)
                                      [:checkpoints :selection :judgment :controller-decision]
                                      (stripped one)))]
        (println "chosen-summary, menu removed ->" (pr-str (select-keys s [:id :candidate :candidate-finding])))
        (is (not (contains? s :candidate)) "never the absence under :candidate")
        (is (= absence (:candidate-finding s)))
        (is (not (contains? (:chosen c) :candidate)))))
    (testing "bad case: the action's id is not in the kept menu"
      (let [s (runner/chosen-summary
               (assoc-in (decision-of one) [:action :id] "M-test#not-in-menu"))]
        (is (not (contains? s :candidate)) "the action id alone is not a candidate")
        (is (= :chosen-policy-not-in-kept-menu (get-in s [:candidate-finding :reason])))))
    (testing "judge: unchanged"
      (let [d @judge-decision
            with-law (assoc-in d [:selection-law :candidate] :test/law-candidate)]
        (is (not (contains? (runner/chosen-summary d) :candidate)))
        (is (= :test/law-candidate (:candidate (runner/chosen-summary with-law))))
        (is (not (contains? (runner/chosen-summary d) :candidate-finding)))))))

(deftest the-terminal-receipt-g-row-is-the-want-policys
  (let [{:keys [one two]} @clicks]
    (doseq [click [one two]]
      (let [row (terminal-receipt/selected-g-decomposition (:record click))
            d (decision-of click)]
        (is (= :present (:status row)) (pr-str row))
        (is (= (:controller-score d) (:g row)))
        (is (contains? (:terms row) :want-term))
        (is (= (get-in d [choice-facts/scored-menu-key :score-law]) (:score-law row)))))
    (testing "bad case: the record's decomposition from a decision without its menu"
      (let [record (assoc-in (:record one) [:decision :g-term-decomposition]
                             (decomposition/from-result
                              (assoc-in (:result one)
                                        [:checkpoints :selection :judgment :controller-decision]
                                        (stripped one))))
            row (terminal-receipt/selected-g-decomposition record)]
        (println "terminal G row, menu removed ->" (pr-str row))
        (is (= {:schema :wm/g-term-decomposition-v1 :status :missing
                :choice :want-selection
                :reason :want-selection-scored-policies-not-kept}
               row))))))

(deftest the-valence-carry-reads-the-want-beta
  (let [{:keys [one two]} @clicks]
    (testing "beta computed: the carry has the want beta as its posterior"
      (let [carry (get-in two [:record :valence-carry])]
        (is (= (get-in (decision-of two) [:beta :value]) (:beta-posterior carry)))
        (is (= :performed (get-in carry [:update :status])) (pr-str carry))))
    ;; re-pointed (R8 piece 5b): the one-policy click no longer has an absent
    ;; beta (F is not read at the choice), so the absent case is a decision
    ;; whose beta is absent for a reason that remains, :missing-g
    (testing "beta computed on the one-policy click as well"
      (is (= (get-in (decision-of one) [:beta :value])
             (get-in one [:record :valence-carry :beta-posterior])))
      (is (number? (get-in one [:record :valence-carry :beta-posterior]))))
    (testing "beta absent: the carry names beta's own reason"
      (is (= {:status :absent :choice :want-selection :reason :missing-g :beta-status :absent}
             (:beta-posterior
              (runner/choice-precision-row
               (assoc (decision-of one) :beta {:status :absent :reason :missing-g}))))))
    (testing "bad case: menu removed"
      (let [row (runner/choice-precision-row (stripped two))
            carry (affective-level/valence-carry
                   {:status :absent :reason :no-earlier-started-run} row)]
        (println "valence carry, menu removed ->" (pr-str (select-keys carry [:beta-posterior :update])))
        (is (= absence (:beta-posterior row)))
        (is (= {:status :not-performed :reason :beta-posterior-absent} (:update carry)))))
    (testing "judge: the certificate's row, as before"
      (is (= (get-in @judge-decision [:selection-certificate :precision-row])
             (runner/choice-precision-row @judge-decision))))))
