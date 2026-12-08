(ns futon2.aif.choice-facts-test
  "Shot 5, box S1, part 1: the facts of a choice come from one function,
  choice-facts/facts, for the judge's decision and the want decision alike;
  g-term-decomposition/from-result and selection-world's enumerated targets
  read through it.

  T1 and T2 run a real want click (want-after-selection-click-test's click!:
  the real run-want-selection and want-execution/after-selection, recruitment
  and execution stubbed). T3 reads the fixture judge's decision (the stub
  runner-fixture hands every click's judge). T4 is the function alone."
  (:require [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.choice-facts :as choice-facts]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.g-term-decomposition :as decomposition]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.selection-world :as selection-world]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.want-after-selection-click-test :as click-test]
            [futon2.aif.want-cascade-acceptance :as acceptance]
            [futon2.aif.want-execution :as want-execution]
            [futon2.aif.wm.debugger :as debugger]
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
(def ^:private enumerated @#'selection-world/live-enumerated-targets)

(defn- ready [entry] {:status :cascade-ready :cascade-digest (canonical entry)})

(defn- want-decision [result]
  (get-in result [:checkpoints :selection :judgment :controller-decision]))

(defn- with-decision [result decision]
  (assoc-in result [:checkpoints :selection :judgment :controller-decision] decision))

(deftest t1-a-want-click-records-its-chosen-policy-and-enumerates-its-mission
  (let [{:keys [result record]} (click! "choice-facts-t1" ready)
        decision (want-decision result)
        g (get-in record [:decision :g-term-decomposition])
        chosen (get-in record [:decision :chosen :id])]
    (is (nil? (:thrown result)) (pr-str (:thrown result)))
    (testing "the decision keeps its scored menu under its own key"
      (is (= #{:action :beta :controller-score :selection-boundary
               choice-facts/scored-menu-key}
             (set (keys decision))))
      (is (= runner/want-selection-tie-rule
             (get-in decision [choice-facts/scored-menu-key :rule]))))
    (testing "the record's decomposition is present with the chosen policy's want terms"
      (is (= :present (:status g)) (pr-str g))
      (is (= :want-selection (:choice g)))
      (is (= chosen (:chosen g)))
      (let [policy (first (filter #(= chosen (:id %)) (:policies g)))]
        (is (= (:controller-score decision) (:G policy)))
        (is (contains? (:terms policy) :want-term)
            "terms in the want score law's names")
        (is (not-any? (set (keys (:terms policy))) [:A :C :D :E :F :Q])
            "never the judge's census names"))
      (is (= {:status :not-applicable :reason :want-selection-computes-no-posterior}
             (:posterior g))))
    (testing "the enumerated targets contain the mission"
      (is (= ["M-test"] (vec (enumerated decision))))
      (is (= ["M-test"] (get-in record [:world-at-selection :enumerated-tasks :ids]))))
    (testing "bad case: the kept policies removed from the decision"
      (let [stripped (dissoc decision choice-facts/scored-menu-key)
            g (decomposition/from-result (with-decision result stripped))
            e (enumerated stripped)
            world (selection-world/capture stripped nil nil nil
                                           {:world-task-sets-fn
                                            (fn [_] {:missions ["M-test"]
                                                     :excursions [] :tickets []})
                                            :world-pattern-manifest-fn (fn [_] {})})]
        (println "T1 bad case: from-result ->" (pr-str g))
        (println "T1 bad case: enumerated ->" (pr-str e))
        (println "T1 bad case: capture :enumerated-tasks ->" (pr-str (:enumerated-tasks world))
                 ":q1-diagnostic ->" (pr-str (:q1-diagnostic world)))
        (is (= {:schema :wm/g-term-decomposition-v1 :status :missing
                :choice :want-selection
                :reason :want-selection-scored-policies-not-kept}
               g))
        (is (= :want-selection-scored-policies-not-kept (:reason e)))
        (is (map? e) "a named absence, not ()")
        (is (= :absent (get-in world [:enumerated-tasks :status])))
        (is (nil? (:q1-diagnostic world))
            "the absence is not counted as zero enumerated tasks")))))

(defn- with-a-second-policy
  "The real after-selection, with one more scored policy appended to its
  menu: the bound cascade cut to its first node, scored by the real want
  scorer. Its G is larger, so the bound policy stays the unique minimum."
  [opts selection]
  (let [result (want-execution/after-selection opts selection)
        p (first (:policies result))
        variant {:id (str (:cascade-id p) "-one-node")
                 :wants (:wants p) :nodes [(first (:nodes p))]}]
    (update result :policies conj
            {:cascade-id (:id variant) :wants (:wants p) :nodes (:nodes variant)
             :score (acceptance/score variant {})})))

(deftest t2-every-scored-policy-of-a-two-policy-menu-reaches-the-record
  (let [{:keys [result record]}
        (click! "choice-facts-t2" ready {:want-execution-fn with-a-second-policy})
        g (get-in record [:decision :g-term-decomposition])
        gs (into {} (map (juxt :id :G)) (:policies g))]
    (is (nil? (:thrown result)) (pr-str (:thrown result)))
    (println "T2 record policies:" (pr-str (mapv #(select-keys % [:id :G]) (:policies g))))
    (is (= 2 (count gs)) (pr-str g))
    (is (every? number? (vals gs)) "both policies' G are in the record")
    (is (= (:chosen g) (key (apply min-key val gs)))
        "the bound policy has the smaller G")
    (is (< (gs (:chosen g)) (gs (str (:chosen g) "-one-node"))))))

(deftest t3-the-judge-decision-reads-as-before
  (let [decision (get-in ((:judge-fn (fixture/isolated-runner-opts)) nil)
                         [:judgement :decision])
        certified (get-in decision [:selection-certificate :g-term-decomposition])]
    (is (map? certified))
    (is (= certified (decomposition/from-result (with-decision {} decision)))
        "from-result returns the certificate's decomposition, as on main")
    (is (= certified (decomposition/from-result
                      {:checkpoints {:selection {:judgment {:decision decision}}}})))
    (is (= ["M-selected"] (vec (enumerated decision))) "as on main")
    (let [f (choice-facts/facts decision)]
      (is (= :judge-law (:choice f)))
      (is (= (:id (:action decision)) (:chosen f)))
      (is (= [-2.0 -1.0] (mapv :G (:candidates f))))
      (is (= (get-in decision [:selection-law :posterior]) (get-in f [:posterior :value]))
          "the judge's posterior is the judge's own"))))

(deftest t4-a-decision-of-neither-shape-is-a-named-absence
  (doseq [[decision reason] [[{:action {:id :x :target "M-x"}}
                              :decision-is-neither-judge-law-nor-want-selection]
                             [nil :no-decision]]]
    (let [f (choice-facts/facts decision)]
      (println "T4" (pr-str decision) "->" (pr-str f))
      (is (= :absent (:status f)))
      (is (= reason (:reason f)))
      (is (not (contains? f :candidates)) "no empty candidate list")))
  (testing "the two readers keep their old answers for it"
    (is (= :no-recorded-cascade-selection
           (:reason (decomposition/from-result (with-decision {} {:action {:id :x}})))))
    (is (= [] (vec (enumerated {:action {:id :x}}))))))
