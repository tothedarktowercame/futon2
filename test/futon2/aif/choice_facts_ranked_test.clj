(ns futon2.aif.choice-facts-ranked-test
  "Shot 5, box S1, part 2b: on a want click the checkpoint's ranked
  candidates are the kept scored menu, and the selection discrimination is a
  check on G by the want rule that can come out false. The record's :chosen
  names the action's kind, and the terminal receipt reads it.

  The want clicks are want-after-selection-click-test's click!, as in
  choice-facts-readers-test."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.choice-facts :as choice-facts]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.progress-read :as progress-read]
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

(defn- with-second-policy [opts selection]
  (let [result (want-execution/after-selection opts selection)
        p (first (:policies result))
        variant {:id (str (:cascade-id p) "-one-node")
                 :wants (:wants p) :nodes [(first (:nodes p))]}]
    (update result :policies conj {:cascade-id (:id variant) :wants (:wants p)
                                   :nodes (:nodes variant)
                                   :score (acceptance/score variant {})})))

(def ^:private clicks
  (delay {:one (click! "ranked-one" ready)
          :two (click! "ranked-two" ready {:want-execution-fn with-second-policy})}))

(defn- selection [click] (get-in click [:result :checkpoints :selection :judgment]))
(defn- decision-of [click] (:controller-decision (selection click)))
(defn- menu [decision] (get-in decision [choice-facts/scored-menu-key :policies]))
(defn- ranked [decision] (runner/ranked-candidates {:decision decision}))
(defn- discrimination [decision]
  (runner/selection-discrimination (ranked decision)
                                   {:choice-facts (choice-facts/facts decision)}))

(def ^:private judge-judgement
  (delay (:judgement ((:judge-fn (fixture/isolated-runner-opts)) nil))))

(deftest want-rows-are-the-kept-menu-in-rule-order
  (let [{:keys [one two]} @clicks]
    (doseq [[label click] [[:one one] [:two two]]]
      (let [rows (:ranked-candidates (selection click))
            d (decision-of click)]
        (is (= (mapv :cascade-id (menu d)) (mapv :cascade-id rows)) (pr-str label))
        (is (= (mapv #(get-in % [:score :G]) (menu d)) (mapv :G rows)))
        (is (= (range 1 (inc (count rows))) (map :rank rows)))
        (is (every? #(contains? (:terms %) :want-term) rows) "terms in the want law's names")
        (is (every? #(= (get-in d [choice-facts/scored-menu-key :score-law]) (:score-law %)) rows))
        (is (not-any? #(some (partial contains? %) [:posterior :mass :F :habit :action]) rows)
            "no posterior, mass or F column on a want row")))
    (is (= 2 (count (:ranked-candidates (selection two)))))
    (testing "bad case: menu removed"
      (let [d (dissoc (decision-of one) choice-facts/scored-menu-key)
            r (ranked d)
            disc (discrimination d)]
        (println "ranked-candidates, menu removed ->" (pr-str r))
        (println "discrimination, menu removed ->" (pr-str (dissoc disc :basis)))
        (is (= {:schema :wm/choice-facts-v1 :status :absent :choice :want-selection
                :reason :want-selection-scored-policies-not-kept}
               r)
            "the named absence, not []")
        (is (false? (:passes? disc)))
        (is (= :want-selection-scored-policies-not-kept (:reason disc)))
        (is (not (contains? disc :candidate-count)) "not \"0 candidates, passes\"")))))

(defn- tie-at-minimum
  "The two-policy menu with the second policy's G set to the bound's: in the
  rule's order still (equal G, cascade-id ascending)."
  [decision]
  (let [g (get-in (first (menu decision)) [:score :G])]
    (assoc-in decision [choice-facts/scored-menu-key :policies 1 :score :G] g)))

(deftest want-discrimination-is-on-g-by-the-rule
  (let [{:keys [one two]} @clicks
        disc (get-in (selection two) [:selection-reasons :discrimination])]
    (println "discrimination, two policies ->" (pr-str (dissoc disc :basis)))
    (is (true? (:passes? disc)))
    (is (= :G (get-in disc [:basis :quantity])))
    (is (= :unique-minimum-G (get-in disc [:basis :rule :binds])))
    (is (= (mapv #(get-in % [:score :G]) (menu (decision-of two))) (:leading-G disc)))
    (is (apply < (:leading-G disc)))
    (is (true? (get-in (selection one) [:selection-reasons :discrimination :passes?]))
        "one unrefused candidate passes")
    (testing "bad case: a tie at the minimum G fails"
      (let [d (tie-at-minimum (decision-of two))
            disc (discrimination d)]
        (println "discrimination, tie at minimum ->" (pr-str (dissoc disc :basis)))
        (is (= :present (:status (choice-facts/facts d))))
        (is (= 2 (count (ranked d))))
        (is (false? (:passes? disc)))))
    (testing "a refused policy is not a rival, even at the bound's G"
      (let [d (-> (decision-of one)
                  (update-in [choice-facts/scored-menu-key :policies] conj
                             {:cascade-id "M-test#zz-refused"
                              :score {:G (get-in (first (menu (decision-of one))) [:score :G])
                                      :refusal :test-refused}}))
            disc (discrimination d)]
        (println "discrimination, one + refused at the same G ->" (pr-str (dissoc disc :basis)))
        (is (= 2 (count (ranked d))))
        (is (= 1 (:unrefused-count disc)))
        (is (= 1 (:refused-count disc)))
        (is (true? (:passes? disc)))))
    (testing "judge rows: the posterior check as before"
      (let [j @judge-judgement
            rows (runner/ranked-candidates j)
            flat (mapv #(assoc % :posterior 0.5) rows)]
        (is (= (runner/selection-discrimination rows)
               (runner/selection-discrimination
                rows {:choice-facts (choice-facts/facts (:decision j))})))
        (is (true? (:passes? (runner/selection-discrimination rows))))
        (is (false? (:passes? (runner/selection-discrimination
                               flat {:choice-facts (choice-facts/facts (:decision j))})))
            "a flat posterior fails")))))

(deftest both-want-clicks-reach-the-close
  (doseq [[label click] (sort-by key @clicks)]
    (is (nil? (get-in click [:result :thrown])) (pr-str label))
    (is (some #(= "FULL_LOOP_CLOSE" (:toNode %)) (get-in click [:record :route]))
        (pr-str label))))

(deftest the-record-names-the-action-kind
  (let [{:keys [one]} @clicks
        record (:record one)]
    (is (= :want-cascade (get-in record [:decision :chosen :kind])))
    (is (= :want-cascade (:action-kind (terminal-receipt/action-receipt record))))
    (testing "bad case: kind removed from the action"
      (let [d (update (decision-of one) :action dissoc :kind)
            chosen (runner/chosen-summary d)
            row (:action-kind (terminal-receipt/action-receipt
                               (assoc-in record [:decision :chosen] chosen)))]
        (println "receipt action-kind, kind removed ->" (pr-str row))
        (is (not (contains? chosen :kind)))
        (is (= {:absent :no-recorded-action-kind} row))))
    (testing "judge: the receipt reads the enacted action first, as before"
      (let [d (:decision @judge-judgement)]
        (is (= (get-in d [:action :kind]) (:kind (runner/chosen-summary d))))
        (is (= (get-in d [:action :kind])
               (:action-kind (terminal-receipt/action-receipt
                              {:decision (assoc d :chosen (runner/chosen-summary d))}))))))))

(deftest progress-read-names-the-want-record
  (let [{:keys [one]} @clicks
        dir (doto (io/file (System/getProperty "java.io.tmpdir")
                           (str "c8-ranked-" (System/nanoTime)))
              (.mkdirs))
        needs-for @#'progress-read/needs-for
        put! (fn [id record]
               (spit (io/file dir (str "tick-run-record-" id ".edn")) (pr-str record)))]
    (put! "want" (:record one))
    (is (= {:absent :want-selection-record-has-no-certificate}
           (needs-for (.getPath dir) "want" "M-test")))
    (testing "judge record: unchanged"
      (let [d (:decision @judge-judgement)]
        (put! "judge" {:decision (assoc d :chosen (runner/chosen-summary d))})
        (is (= {:absent :no-candidate-on-run-record}
               (needs-for (.getPath dir) "judge" "M-selected")))))))
