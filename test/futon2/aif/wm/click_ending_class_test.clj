(ns futon2.aif.wm.click-ending-class-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.click-ending-class :as ending]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-split-move-test :as division]
            [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.selection-feasibility :as feasibility]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as fixture]))

(defn- actions [trace]
  (mapv (comp first :action) (:moves trace)))

(defn- returned [trace]
  (assoc trace :ending [:returned [["initial" [:not-better]]]]))

(deftest delivered-and-records
  ;; Verifier's table and scorerClass. The unmeasured ending is synthetic.
  (let [trace (whole/drive fixture/replies 4 fixture/fresh ex/view)
        unmeasured (assoc trace :ending [:unmeasured :unknown])]
    (is (= [:fit-row :type-hole :attempt-fill] (actions trace)))
    (is (= :delivered (:ending trace)))
    (doseq [[relation expected] [[:focus :focused] [:associated :related]
                                 [:useful-elsewhere :unrelated] [nil nil]]]
      (is (= expected (choice/outcome-class 1 (constantly relation) "a")))
      (let [class (or expected :not-yet-evaluated)]
        (is (= class (ending/ending-class trace relation)))
        (is (= class (ending/ending-class unmeasured relation)))
        (is (= class (ending/record-class {:kind :work :id "a" :trace trace} relation))))))
  (doseq [kind [:no-mission :error]]
    (is (nil? (ending/record-class {:kind kind} :focus)))))

(deftest typed-return
  ;; Wait.typedReturn and progressReturn use a prepared return after typing.
  (let [trace (returned (whole/drive fixture/replies 2 fixture/fresh ex/view))
        saved (get (whole/close-store {} "a" trace 2) "a")]
    (is (= [:fit-row :type-hole] (actions trace)))
    (is (some whole/typed? (:moves trace)))
    (is (not-any? whole/held-result? (:moves trace)))
    (is (nil? (ending/ending-class trace :focus)))
    (is (= :returned (first (peek (:trail saved)))))
    (is (= {:chance 2/11 :values [:recorded-mismatch]}
           (let [{:keys [chance readings]} (feasibility/from-save saved)]
             {:chance chance :values (mapv :value readings)})))))

(defn- failed-trace []
  (whole/drive (constantly ex/failing) 2 ex/typed ex/view))

(deftest held-failure-and-other-endings
  ;; Verifier's table. Missing-pattern and unmeasured after failure are
  ;; synthetic endings over a real recorded mismatch.
  (let [trace (failed-trace)
        missing (whole/drive fixture/replies 1 fixture/fitted ex/view)
        stopped (whole/drive (constantly nil) 1
                             (assoc-in ex/typed [:mission :rows 0 :belief] 1/10) ex/view)]
    (is (= [:attempt-fill] (actions trace)))
    (is (= :returned (first (:ending trace))))
    (is (= [:recorded-mismatch] (mapv ending/outcome (:moves trace))))
    (is (= :stop-the-line (ending/ending-class trace :focus)))
    (is (= :missing-pattern (first (:ending missing))))
    (is (nil? (ending/ending-class missing :focus)))
    (is (= :returned (first (:ending stopped))))
    (is (empty? (:moves stopped)))
    (is (= :stop-the-line (ending/ending-class stopped nil)))
    (is (nil? (ending/ending-class (assoc stopped :ending [:unmeasured :unknown]) :focus)))
    (doseq [tag [:missing-pattern :unmeasured :length-reached]]
      (is (= :stop-the-line (ending/ending-class (assoc trace :ending [tag]) :focus))))))

(deftest worker-report
  ;; A supplied worker's report is a held result without a fill outcome.
  ;; The fifth step of the drive gives the return after the drafter declines.
  (let [reply (fn [saved view [tag :as action]]
                (case tag
                  :attempt-fill fixture/worker-report
                  :ask-split [:no-answer {:who "drafter" :words "No division"}]
                  (fixture/replies saved view action)))
        trace (whole/drive reply 5 fixture/fresh ex/view)
        move (get (:moves trace) 2)]
    (is (= [:fit-row :type-hole :attempt-fill :ask-split] (actions trace)))
    (is (= :returned (first (:ending trace))))
    (is (some whole/typed? (:moves trace)))
    (is (= :not-done (first (peek (get-in move [:after :trail])))))
    (is (whole/held-result? move))
    (is (nil? (ending/outcome move)))
    (is (= :stop-the-line (ending/ending-class trace nil)))))

(defn- split-replies [saved _ [tag id]]
  (case tag
    :split-by [:review division/answer]
    :attempt-fill
    (let [row (first (filter #(= id (get-in % [:hole :id])) (get-in saved [:mission :rows])))]
      [:fill (get-in row [:hole :typing :statement])
       (assoc ex/mismatch :hole-id id :artifact-revision "failed part") [] nil])
    nil))

(deftest split-progress-and-failure
  ;; Verifier's table. The click continues after the accepted split, so the
  ;; split-only return combines the real first move with a prepared ending.
  (let [accepted (whole/drive split-replies 1 division/drafted division/written-view)
        failed (whole/drive split-replies 2 division/drafted division/written-view)]
    (is (= [:split-by] (actions accepted)))
    (is (whole/typed? (first (:moves accepted))))
    (is (nil? (ending/ending-class (returned accepted) :focus)))
    (is (= [:split-by :attempt-fill] (actions failed)))
    (is (= [nil :recorded-mismatch] (mapv ending/outcome (:moves failed))))
    (is (= :stop-the-line (ending/ending-class failed :focus)))))

(defn- after-two-attempts [other-goal]
  (let [row (-> (get-in ex/typed [:mission :rows 0])
                (assoc-in [:hole :id] "other")
                (assoc-in [:hole :typing :statement] "other statement"))
        saved (-> ex/typed
                  (update-in [:mission :rows] conj row)
                  (assoc-in [:mission :want-of "other"] other-goal))]
    (whole/drive (fn [_ _ [_ id]]
                   (if (= id "initial")
                     ex/failing
                     [:fill "other statement"
                      (assoc ex/pass :hole-id id :artifact-revision "other passed") [] nil]))
                 2 saved ex/view)))

(deftest pass-and-delivery-precedence
  ;; Supplied replies over two typed rows. Overlapping goals allow the
  ;; second pass to settle the first row as well.
  (let [partial (after-two-attempts #{:other})
        delivered (after-two-attempts #{:unit :other})]
    (doseq [trace [partial delivered]]
      (is (= [[:attempt-fill "initial"] [:attempt-fill "other"]]
             (mapv :action (:moves trace))))
      (is (= [:recorded-mismatch :passing-witness] (mapv ending/outcome (:moves trace)))))
    (is (not (click/delivered (:last partial))))
    (is (nil? (ending/ending-class partial :focus)))
    (is (= :delivered (:ending delivered)))
    (is (= :focused (ending/ending-class delivered :focus)))))

(deftest length-grace-and-return
  ;; Verifier's table. On click two a changed library still leaves a usable
  ;; fit. The fit-only return is prepared since the next typing is on offer.
  (let [fit (whole/drive (constantly ex/fit-reply) 1 ex/fresh ex/view)
        saved (get (whole/close-store {} "a" fit 1) "a")
        view (assoc ex/view :library [(ex/listing (:pattern ex/alt))])
        again (whole/drive (constantly [:fit [[ex/alt "Alternate" click/fit-yes]]]) 1 saved view)
        empty (whole/drive (constantly nil) 0 ex/fresh ex/view)
        typed (whole/drive fixture/replies 2 fixture/fresh ex/view)]
    (doseq [trace [fit again]]
      (is (= [:fit-row] (actions trace)))
      (is (= [:length-reached 1] (:ending trace)))
      (is (seq (whole/left trace))))
    (is (nil? (ending/ending-class fit :focus)))
    (is (click/previous-bare? (get-in again [:last :trail])))
    (is (= :stop-the-line (ending/ending-class again :focus)))
    (is (= :stop-the-line (ending/ending-class (returned fit) :focus)))
    (is (= :stop-the-line (ending/ending-class empty :focus)))
    (is (nil? (ending/ending-class typed :focus)))))

(deftest outcome-reads-the-new-fill
  ;; A synthetic separate audit entry tests the index rule. Main embeds
  ;; the audit in the fill. An old pass is present on both sides.
  (let [move (first (:moves (failed-trace)))
        audited (update-in move [:after :trail] conj [:audit :later])
        old-pass [:fill "earlier" ex/pass]
        with-history (-> audited
                         (update-in [:before :trail] #(into [old-pass] %))
                         (update-in [:after :trail] #(into [old-pass] %)))
        rejected (assoc-in with-history [:after :trail] [old-pass [:rejected :wrong-row]])
        no-entry (assoc with-history :after (:before with-history))]
    (is (= :recorded-mismatch (ending/outcome audited) (ending/outcome with-history)))
    (is (nil? (ending/outcome rejected)))
    (is (nil? (ending/outcome no-entry)))
    (is (nil? (ending/outcome (assoc move :action ex/fitting))))))

(deftest outside-model-is-a-refusal
  (let [trace (whole/drive (constantly [:typing {}]) 1 ex/fresh ex/view)]
    (is (= :outside-lean (get-in trace [:ending :kind])))
    (is (= {:refusal :outside-lean} (ending/ending-class trace :focus)
           (ending/record-class {:kind :work :trace trace} :focus)
           (ending/record-class {:kind :outside-lean :trace trace} :focus)))))
