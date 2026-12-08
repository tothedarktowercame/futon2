(ns futon2.aif.choice-facts-record-test
  "Shot 5, box S1, part 2c: readers that have only a persisted run record
  (or the click's result) get a want choice's candidates, G, terms, rule and
  route from choice-facts/record-facts, in the shape choice-facts/facts gives
  for the decision. Readers: run-narrative's candidate rows and selection
  text, loop-node-exercise's R6, the report card's why-it-won, and the
  terminal receipt's G row.

  The want clicks are want-after-selection-click-test's click!, as in
  choice-facts-readers-test."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.choice-facts :as choice-facts]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.g-term-decomposition :as decomposition]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.run-narrative :as narrative]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.want-after-selection-click-test :as click-test]
            [futon2.aif.want-cascade-acceptance :as acceptance]
            [futon2.aif.want-execution :as want-execution]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.aif.wm.loop-node-exercise :as loop-node-exercise]
            [futon2.aif.wm.terminal-receipt :as terminal-receipt]
            [futon2.test-support.runner-fixture :as fixture]
            [wm-report-card]))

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
  (delay {:one (click! "record-one" ready)
          :two (click! "record-two" ready {:want-execution-fn with-second-policy})}))

(defn- decision-of [click]
  (get-in click [:result :checkpoints :selection :judgment :controller-decision]))

(def ^:private selection-text @#'narrative/selection-text)
(def ^:private why-it-won (comp :why-it-won @#'wm-report-card/cascade-section))
(defn- bundle [record] {:record record :record-path "r"})
(defn- r6 [decision] (get-in (loop-node-exercise/receipt decision) [:by-node :R6]))

(defn- policies-removed [record]
  (update-in record [:decision :g-term-decomposition] dissoc :policies))

(defn- pre-part-1
  "A want record as written before part 1: the decomposition said no
  selection; :chosen has no :kind and no :candidate."
  [record]
  (-> record
      (assoc-in [:decision :g-term-decomposition]
                {:schema :wm/g-term-decomposition-v1 :status :missing
                 :reason :no-recorded-cascade-selection :policies []})
      (update-in [:decision :chosen] dissoc :kind :candidate)))

(def ^:private judge-decision
  (delay (:decision (:judgement ((:judge-fn (fixture/isolated-runner-opts)) nil)))))

(def ^:private judge-record
  (delay
    (let [d @judge-decision]
      {:run/id "judge"
       :decision (merge (select-keys d [:selection-law :selection-certificate])
                        {:chosen (runner/chosen-summary d)
                         :g-term-decomposition
                         (decomposition/from-result
                          {:checkpoints {:selection {:judgment {:controller-decision d}}}})})})))

(deftest record-facts-equal-the-decisions-facts
  (doseq [[label click] (sort-by key @clicks)]
    (let [live (choice-facts/facts (decision-of click))
          kept (choice-facts/record-facts (:record click))]
      (doseq [k (sort (set (concat (keys live) (keys kept))))]
        (is (= (get live k) (get kept k)) (str label " " k)))
      (is (= :outer-selection (:route kept)) "the route is on the record")))
  (is (= 2 (count (:candidates (choice-facts/record-facts (:record (:two @clicks)))))))
  (testing "a judge record: facts of its decision, the chosen id from :chosen"
    (let [f (choice-facts/record-facts @judge-record)]
      (is (= :judge-law (:choice f)))
      (is (= (get-in @judge-decision [:action :id]) (:chosen f)))
      (is (= (dissoc (choice-facts/facts @judge-decision) :chosen) (dissoc f :chosen)))))
  (testing "a judge record that also retained a want selection stays the judge's"
    (let [f (choice-facts/record-facts
             (assoc @judge-record :want-selection
                    {:schema :wm/want-selection-v1 :selection-id "s" :validated? true}))]
      (println "record-facts, judge decision + want carrier ->" (pr-str (select-keys f [:status :choice])))
      (is (= :judge-law (:choice f)))
      (is (= :present (:status f)))))
  (testing "bad cases"
    (let [one (:record (:one @clicks))
          removed (choice-facts/record-facts (policies-removed one))
          old (choice-facts/record-facts (pre-part-1 one))
          old-kind-only (choice-facts/record-facts
                         (-> (pre-part-1 one) (dissoc :want-selection)
                             (assoc-in [:decision :chosen :kind] :want-cascade)))
          neither (choice-facts/record-facts
                   (-> (pre-part-1 one) (dissoc :want-selection)))]
      (println "record-facts, policies removed ->" (pr-str removed))
      (println "record-facts, pre-part-1 want record ->" (pr-str old))
      (println "record-facts, pre-part-1 with :kind only ->" (pr-str old-kind-only))
      (println "record-facts, no want sign at all ->" (pr-str neither))
      (is (= {:schema :wm/choice-facts-v1 :status :absent :choice :want-selection
              :reason :want-record-kept-no-menu}
             removed old old-kind-only))
      (is (= :record-is-neither-judge-law-nor-want-selection (:reason neither))
          "a record older than every want sign cannot be told from no selection"))))

(deftest run-narrative-rows-are-the-rule-order
  (let [{:keys [one two]} @clicks]
    (doseq [record [(:record one) (:record two)]]
      (let [rows (narrative/candidate-rows (bundle record))
            menu (:policies (get-in record [:decision :g-term-decomposition]))]
        (is (= (mapv :id menu) (mapv :cascade-id rows)))
        (is (= (mapv :G menu) (mapv :G rows)))
        (is (every? #(= :not-applicable (:posterior %)) rows))))
    (let [rows (narrative/candidate-rows (bundle (:record two)))]
      (is (apply < (map :G rows)) "both candidates, G in rule order")
      (is (= [1 2] (map :rank rows))))
    (is (str/includes? (selection-text (bundle (:record two))) "not applicable"))
    (testing "bad cases name the absence"
      (doseq [[label record] [[:policies-removed (policies-removed (:record one))]
                              [:pre-part-1 (pre-part-1 (:record one))]]]
        (let [text (selection-text (bundle record))]
          (println "narrative," label "->"
                   (re-find #"Not recorded in this run: the want selection's candidates[^\n]*" text))
          (is (= [] (narrative/candidate-rows (bundle record))))
          (is (str/includes? text "want-record-kept-no-menu")))))
    (testing "judge: the old rows"
      (let [rows (narrative/candidate-rows (bundle @judge-record))]
        (is (= [[:test/selected -2.0 0.6224593312018546] ["M-rank-head" -1.0 0.3775406687981454]]
               (mapv (juxt :cascade-id :G :posterior) rows)))
        (is (not-any? #(contains? % :rank) rows))
        (is (not (str/includes? (selection-text (bundle @judge-record)) "want selection")))))))

(deftest loop-node-r6-reads-the-kept-menu
  (let [{:keys [one two]} @clicks]
    (is (= :bypassed (:status (r6 (decision-of one)))))
    (is (= :singleton-admissible-candidate (:because (r6 (decision-of one)))))
    (is (= {:status :present :candidate-count 2}
           {:status (:status (r6 (decision-of two)))
            :candidate-count (get-in (r6 (decision-of two)) [:evidence :candidate-count])}))
    (testing "bad case: a want decision without its menu"
      (let [r (r6 (dissoc (decision-of one) choice-facts/scored-menu-key))]
        (println "R6, menu removed ->" (pr-str r))
        (is (= {:node :R6 :status :refused :reason :want-selection-scored-policies-not-kept} r))))
    (testing "judge: as before"
      (is (= {:node :R6 :status :present :evidence {:candidate-count 2 :policy-count 2}}
             (r6 @judge-decision))))))

(deftest report-card-why-it-won-reads-record-facts
  (let [{:keys [one two]} @clicks
        why (why-it-won (:record two))]
    (is (= :want-selection (:choice why)))
    (is (= [1 2] (mapv :rank (take 2 (:comparison why)))))
    (is (apply < (map :G (take 2 (:comparison why)))))
    (is (every? #(contains? (:terms %) :want-term) (take 2 (:comparison why))))
    (is (= :not-applicable (get-in why [:posterior :status])))
    (testing "bad cases"
      (doseq [[label record] [[:policies-removed (policies-removed (:record one))]
                              [:pre-part-1 (pre-part-1 (:record one))]]]
        (let [w (why-it-won record)]
          (println "report card why-it-won," label "->" (pr-str w))
          (is (= {:status :absent :choice :want-selection :reason :want-record-kept-no-menu} w)))))
    (testing "judge: the old comparison"
      (let [w (why-it-won @judge-record)]
        (is (= [-2.0 -1.0] (mapv :G (take 2 (:comparison w)))))
        (is (not (contains? w :choice)))))))

(deftest terminal-g-row-reads-record-facts
  (let [{:keys [one two]} @clicks]
    (doseq [click [one two]]
      (let [row (terminal-receipt/selected-g-decomposition (:record click))]
        (is (= :present (:status row)))
        (is (= (:controller-score (decision-of click)) (:g row)))))
    (testing "bad cases"
      (doseq [[label record] [[:policies-removed (policies-removed (:record one))]
                              [:pre-part-1 (pre-part-1 (:record one))]]]
        (let [row (terminal-receipt/selected-g-decomposition record)]
          (println "terminal G row," label "->" (pr-str row))
          (is (= {:schema :wm/g-term-decomposition-v1 :status :missing
                  :choice :want-selection :reason :want-record-kept-no-menu}
                 row)
              "never :present with a nil G"))))
    (testing "judge: as before"
      (is (= {:schema :wm/g-term-decomposition-v1 :status :missing
              :reason :selected-candidate-g-not-recorded}
             (terminal-receipt/selected-g-decomposition @judge-record))))))

;; ---------------------------------------------------------------------------
;; Part 3a: a held want decision, and its record, is never the judge's.

(defn- held [entry]
  {:status :cascade-enactment-open :kind :wm/open-cascade-execution-error
   :cascade-digest (canonical entry) :open-cascade true :repairable true})

(def ^:private held-clicks
  (delay {:stub (click! "record-held-stub" held)
          :real (click! "record-held-real" nil (@#'click-test/temp-roots))}))

(defn- held-decision
  "The held open-cascade cell's decision: the one require-complete! measured."
  [click]
  (get-in click [:result :checkpoints :selection :judgment :decision]))

(deftest a-held-want-decision-is-not-the-judges
  (doseq [[label click] @held-clicks]
    (testing (str label)
      (let [d (held-decision click)
            plain (get-in click [:result :checkpoints :selection :sorry :decision])
            record (:record click)
            rd (:decision record)]
        (is (get-in click [:result :checkpoints :selection :sorry :held-phase])
            "the click is held, so require-complete! ran")
        (is (choice-facts/want-decision? d))
        (println "held" label "checkpoint decision keys ->" (pr-str (sort (keys d))))
        (println "held" label "record :decision keys ->" (pr-str (sort (keys rd))))
        (is (not (choice-facts/judge-decision? d)))
        (is (not (choice-facts/judge-decision? rd)))
        (is (not (contains? d :selection-certificate)))
        (is (not (contains? rd :selection-certificate)))
        (is (= (loop-node-exercise/receipt plain) (:loop-node-exercise d))
            "the receipt is kept beside the decision")
        (is (= (:loop-node-exercise d) (:loop-node-exercise record))
            "and it is the receipt the record keeps at its top level")
        (is (= {:status :present :choice :want-selection :route :outer-selection}
               (select-keys (choice-facts/facts d) [:status :choice :route])))
        (is (= {:status :present :choice :want-selection :route :outer-selection}
               (select-keys (choice-facts/record-facts record) [:status :choice :route])))))))

(deftest a-receipt-only-certificate-is-not-the-judges
  (let [record (:record (:stub @held-clicks))
        receipt-only {:loop-node-exercise (:loop-node-exercise record)}
        ;; a want record written before part 1, with the :want-selection
        ;; carrier and the receipt-only certificate require-complete! made
        ;; before part 3a
        old-held (assoc-in (pre-part-1 (:record (:one @clicks)))
                           [:decision :selection-certificate] receipt-only)
        no-want-sign (dissoc old-held :want-selection)
        ;; a held record written before part 3b2 kept no carrier (its
        ;; :want-selection was an absence), so a held record from before
        ;; part 1 has no want sign
        old-held-as-kept (-> (pre-part-1 record)
                             (assoc-in [:decision :selection-certificate] receipt-only)
                             (assoc :want-selection
                                    {:schema :wm/want-selection-v1 :status :absent
                                     :reason :no-want-selection-retained}))]
    (println "held record :want-selection ->" (pr-str (:want-selection record)))
    (is (not (choice-facts/judge-decision? (:decision old-held))))
    (let [f (choice-facts/record-facts old-held-as-kept)]
      (println "record-facts, pre-part-1 held record as a held click keeps it ->" (pr-str f))
      (is (= {:status :absent :reason :record-is-neither-judge-law-nor-want-selection}
             (select-keys f [:status :reason]))
          "not the judge's"))
    (let [f (choice-facts/record-facts old-held)]
      (println "record-facts, pre-part-1 held want record ->" (pr-str f))
      (is (= {:status :absent :choice :want-selection :reason :want-record-kept-no-menu}
             (select-keys f [:status :choice :reason]))))
    (let [f (choice-facts/record-facts no-want-sign)]
      (println "record-facts, receipt-only certificate, no want sign ->" (pr-str f))
      (is (= {:status :absent :reason :record-is-neither-judge-law-nor-want-selection}
             (select-keys f [:status :reason]))))
    (testing "a judge certificate that also holds the receipt is still the judge's"
      (let [judge {:action {:id :C1}
                   :selection-certificate {:policies [{:id :C1} {:id :C2}]
                                           :loop-node-exercise (:loop-node-exercise record)}}]
        (is (choice-facts/judge-decision? judge))
        (is (choice-facts/judge-decision? (loop-node-exercise/require-complete! @judge-decision)))
        (is (= (loop-node-exercise/receipt @judge-decision)
               (get-in (loop-node-exercise/require-complete! @judge-decision)
                       [:selection-certificate :loop-node-exercise]))
            "a judge decision keeps the receipt in its certificate")))))
