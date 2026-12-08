(ns futon2.aif.want-held-selection-record-test
  "Shot 5, box S1, part 3b2: a held want click's run record names the want
  selection. The held open-cascade cell keeps, from the pending selection
  cell's judgment, what the want selection retained (after-selection's
  result, :validated?, a retention error) and the judgement's outer
  selection, through full-loop-runner/want-selection-carried, as the
  selected cell does. The clicks are want-after-selection-click-test's
  click!."
  (:require [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.choice-facts :as choice-facts]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.want-after-selection-click-test :as click-test]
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
(defn- ready [entry] {:status :cascade-ready :cascade-digest (canonical entry)})
(defn- held [entry]
  {:status :cascade-enactment-open :kind :wm/open-cascade-execution-error
   :cascade-digest (canonical entry) :open-cascade true :repairable true})

(defn- cell [click] (get-in click [:result :checkpoints :selection]))

(defn- retention-fails [& _]
  (throw (ex-info "retention fails (part 3b2 bad case)" {})))

(def ^:private clicks
  (delay {:held (click! "held-selection-record" held)
          :ready (click! "held-selection-record-ready" ready)}))

(deftest a-held-want-click-record-names-the-want-selection
  (let [{:keys [held ready]} @clicks
        ws (:want-selection (:record held))
        ready-ws (:want-selection (:record ready))]
    (is (get-in (cell held) [:sorry :held-phase]) "the click is held")
    (println "held record :want-selection keys ->" (pr-str (sort (keys ws))))
    (println "ready record :want-selection keys ->" (pr-str (sort (keys ready-ws))))
    (is (= (set (keys ready-ws)) (set (keys ws))))
    (is (map? (:after-selection ws)))
    (is (= :entry (get-in ws [:after-selection :status])))
    (is (= (select-keys (:after-selection ready-ws) [:status :policy-ids :refusal])
           (select-keys (:after-selection ws) [:status :policy-ids :refusal]))
        "the same after-selection result as the ready click's (its per-click
        paths and run id aside)")
    (is (= (get-in ready-ws [:after-selection :entry :canonical-cascade :digest])
           (get-in ws [:after-selection :entry :canonical-cascade :digest])))
    (is (some? (:selection-id ws)))
    (is (= (get-in (cell held) [:sorry :outer-task-selection :id]) (:selection-id ws))
        "the checkpoint's outer selection")
    (is (= (get-in (cell held) [:judgment :outer-task-selection :id]) (:selection-id ws)))
    (is (= (:selection-id ready-ws) (:selection-id ws)))
    (is (= (:validated? ready-ws) (:validated? ws) true))
    (testing "record-facts on the held record"
      (let [f (choice-facts/record-facts (:record held))]
        (println "record-facts, held want record ->"
                 (pr-str (select-keys f [:status :choice :chosen :route :reason])))
        (is (= {:status :present :choice :want-selection :route :outer-selection}
               (select-keys f [:status :choice :route])))))))

(deftest bad-case-without-the-carried-keys-the-held-record-says-absent
  ;; the held cell as it was before part 3b2: nothing carried over
  (let [c (with-redefs [runner/want-selection-carried (constantly {})]
            (click! "held-selection-record-reverted" held))
        ws (:want-selection (:record c))]
    (println "bad case 1, held record without the carried keys ->" (pr-str ws))
    (is (get-in (cell c) [:sorry :held-phase]))
    (is (= {:schema :wm/want-selection-v1 :status :absent
            :reason :no-want-selection-retained}
           ws))))

(deftest bad-case-a-retention-error-survives-a-held-click
  (doseq [[label execution] [[:held held] [:ready ready]]]
    (testing (str label)
      (let [c (with-redefs [runner/want-selection-cell retention-fails]
                (click! (str "held-selection-record-error-" (name label)) execution))
            ws (:want-selection (:record c))]
        (println "bad case 2," label "record :want-selection ->" (pr-str ws))
        (is (= {:class "clojure.lang.ExceptionInfo"
                :message "retention fails (part 3b2 bad case)"}
               (:retention-error ws)))
        (is (not (contains? ws :after-selection)))
        (is (false? (:validated? ws)))
        (is (some? (:selection-id ws)))))))
