(ns futon2.aif.policy-precision-carry-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.set :as set]
            [clojure.string :as str]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.cascade-model-manifest :as m]
            [futon2.aif.cascade-shape-g :as shape-g]
            [futon2.aif.d-predecessor-task-authority :as task]
            [futon2.aif.d-predecessor-task-authority-test :as task-fixture]
            [futon2.aif.policy :as policy]
            [futon2.aif.trace :as trace]
            [futon2.aif.policy-precision-carry :as carry]
            [futon2.aif.reading-policy-precision :as precision]
            [futon2.aif.reading-policy-class-history-index :as class-history]
            [futon2.data-paths :as data-paths]
            [futon2.test-support.reading-route :as route]))

(def class-history-record
  "One retained terminal run record for the route fixture's one reading
  policy (M-current, p/a then p/b), ended :focused: the class observation
  class F scores. Only the fields class F and its index read."
  "test/fixtures/policy-precision-carry/tick-run-record-2026-12-10-class-history-fixture.edn")

(defn- with-class-history
  "Since bfcb2484b class F reads the reading-policy class-history index from
  the data root's wm-runs, which under -Dfuton2.data-root.test=true is a
  fresh empty directory, so class F answers :history-index-absent, every
  policy refuses :class-free-energy-unavailable and the tick abstains
  before the selector. Copy the one-record fixture into the test root's
  wm-runs and build its index with the production writer
  (reading-policy-class-history-index/backfill!), so class F is computed
  from a real class observation; both files are removed afterwards."
  [f]
  (let [dir (io/file (data-paths/path "wm-runs"))
        record (io/file dir (.getName (io/file class-history-record)))
        index (io/file dir class-history/index-name)]
    (when-not (and data-paths/test-mode?
                   (.startsWith (.getCanonicalPath dir)
                                (.getCanonicalPath (io/file data-paths/test-data-root))))
      (throw (ex-info "class history fixture outside the test data root"
                      {:path (str dir)})))
    (.mkdirs dir)
    (io/copy (io/file class-history-record) record)
    (class-history/backfill! dir index)
    (try (f) (finally (io/delete-file index true) (io/delete-file record true)))))

(use-fixtures :once hermetic/with-hermetic-stores with-class-history)
(use-fixtures :each route/with-empty-learning-ledger)

(def token ["target" :artifact])
(def rates {token {:false-neg 0 :false-pos 0}})
(def model {:q0 {#{} 1} :rates rates :horizon 2})
(def clock {"target" {:tau {:value 1 :status :declared}}})
(defn policy-action [id theta]
  {:kind :cascade-candidate :id id :target "target"
   :precedence [{:id id :theta theta :guard {:status :interpreted :clauses [{:present #{} :absent #{}}]}
                 :produces #{token}}]})
(def low (policy-action :low 1/2))
(def high (policy-action :high 1/4))
(def candidates [{:id low :g 0.0 :habit 1.0} {:id high :g 1.0 :habit 1.0}])
(def family (carry/family {:action low :selection-certificate {:candidates candidates}} model clock))
(def admission {:status :admitted :record-sha256 "record" :occurrence {:action/value low}
                :present #{token} :absent #{} :unknown #{}})
(defn advance [prior a f]
  (carry/advance {:previous prior :initialized-beta 1 :model-id (:model-id family)
                  :admission a :family f}))

(deftest partial-event-corresponds-to-full-enumeration
  ;; Seven tokens: the measured production carrier size; six unmeasured here.
  (let [universe (set (range 7))
        rs (zipmap universe (repeat {:false-neg 1/5 :false-pos 1/10}))
        state #{0 2 4}]
    (doseq [event [{:present #{0} :absent #{}}
                  {:present #{1 2} :absent #{4}}
                  {:present #{} :absent #{0 1}}]]
      (let [expected (reduce + 0 (for [[obs p] (m/observation-distribution rs state)
                                     :when (and (set/subset? (:present event) obs)
                                                (empty? (set/intersection (:absent event) obs)))] p))]
        (is (= expected (carry/event-probability rs state event)))))))

(deftest retrospective-clock-and-unknowns
  (let [f (carry/retrospective-f family (assoc admission :tau 1))]
    (is (= 1/2 (get-in f [low :probability])))
    (is (= 1/4 (get-in f [high :probability])))
    (is (not= f (carry/retrospective-f family (assoc admission :tau 2)))))
  (is (thrown? clojure.lang.ExceptionInfo (carry/retrospective-f family (assoc admission :tau 3))))
  (is (thrown? clojure.lang.ExceptionInfo
               (carry/retrospective-f family {:tau 1 :present #{} :absent #{}}))))

(deftest exactly-once-restart-tamper-and-holds
  (let [learned (advance nil admission family)
        reread (edn/read-string (pr-str learned))
        replay (advance reread admission family)
        reordered (carry/seal (assoc (dissoc family :sha256) :candidates (vec (reverse candidates))))]
    (is (= :updated (:status learned)))
    (is (< (:beta learned) 1))
    (is (= :learned (:beta-status learned)))
    (is (= :precision-observation-already-consumed (:reason replay)))
    (is (= (:beta learned) (:beta replay)))
    (is (= (:beta learned) (:beta (advance nil admission reordered))))
    (is (thrown? clojure.lang.ExceptionInfo (advance (assoc reread :beta 99) admission family)))
    (is (= :precision-family-tampered (:reason (advance nil admission (assoc family :selected-action high)))))
    (is (= :precision-selected-action-mismatch
           (:reason (advance nil (assoc-in admission [:occurrence :action/value] high) family))))
    (let [changed (carry/advance {:previous learned :initialized-beta 1 :model-id "changed"})]
      (is (= :precision-model-changed (:reason changed)))
      (is (= (:beta learned) (:beta changed)))
      (is (= :retain-last-valid-rate (get-in changed [:reinitialization :policy])))))
  (is (= :precision-no-admitted-predecessor (:reason (advance nil {:status :refused} nil))))
  (let [f (carry/family {:action low :selection-certificate {:candidates candidates}} model {})]
    (is (= :observation-placement-not-declared
           (:reason (carry/advance {:initialized-beta 1 :model-id (:model-id f)
                                   :admission admission :family f}))))))

(deftest selector-consumes-carried-beta-with-provenance
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory "precision-selection" (make-array java.nio.file.attribute.FileAttribute 0)))
        path (str (io/file dir "habit.edn"))
        ranked (mapv (fn [{:keys [id g]}] {:action id :controller-score g}) candidates)
        state (advance nil admission family)]
    (try
      (let [before (policy/select-action-cascades ranked {:beta 1 :cascade-habit-path path})
            after (policy/select-action-cascades ranked {:beta (:beta state) :beta-state state :cascade-habit-path path})]
        (is (= :carry-beta (get-in after [:selection-law :tau-source])))
        (is (= :learned (get-in after [:beta :status])))
        (is (= (:beta state) (get-in after [:selection-law :tau])))
        (is (= (/ 1.0 (:beta state)) (get-in after [:selection-law :gamma])))
        (is (not= (get-in before [:selection-law :posterior]) (get-in after [:selection-law :posterior]))))
      (is (thrown? clojure.lang.ExceptionInfo
                   (policy/select-action-cascades ranked {:beta 1 :beta-state state :cascade-habit-path path})))
      (finally (doseq [f (reverse (file-seq dir))] (io/delete-file f true))))))

(deftest real-task-producer-binds-frozen-family-through-persistence
  (task-fixture/with-artifact
   {:action (policy-action :executed 1) :observation-schedule (get clock "target")}
   (fn [{:keys [inputs expected jobs root]}]
     (let [selected (get-in inputs [:dispatch :occurrence :action/value])
           menu [{:id selected :g 0.0 :habit 1.0} {:id high :g 1.0 :habit 1.0}]
           frozen (carry/family {:action selected :selection-certificate {:candidates menu}} model clock)
           dispatch (assoc (:dispatch inputs) :precision-family frozen)
           prompt-old (task/prompt-binding (:dispatch inputs))
           prompt-new (task/prompt-binding dispatch)
           bound-jobs (update-vals jobs
                                  #(update % :events (fn [events]
                                                       (mapv (fn [e] (if (:text e)
                                                                       (update e :text str/replace prompt-old prompt-new) e)) events))))
           produced (task/produce! root (assoc inputs :dispatch dispatch) expected bound-jobs)
           admitted (task/read-predecessor root expected bound-jobs)
           state (carry/advance {:initialized-beta 1 :model-id (:model-id frozen)
                                 :admission admitted :family (:precision-family admitted)})]
       (is (= :admitted (get-in produced [:verification :status])))
       (is (= frozen (:precision-family admitted)))
       (is (= :updated (:status state)))
       (is (< (:beta state) 1))
        (is (= :verified (get-in admitted [:candidate-to-minted-join :status])))
       (is (not= :admitted (:status (task/verify (task/claim (assoc inputs :dispatch dispatch)) expected jobs)))
           "Original job prompts cannot authenticate a retrospectively added family")))))

;; Migrated 2026-10-15 (Q5 route ledger). The production tick now consumes
;; reading-policy-precision's carry: the old q0/class precision family
;; (rates, q0, precision-carry/advance) is retired from selection, and its
;; module tests above stay as the module's own controls.

(deftest default-joint-tick-computes-and-consumes-the-r20-carry
  ;; 6a36b6006 (2026-10-30): the declared beta is no longer consumed; the
  ;; tick computes the R20 betaPosterior from carried valence on the prepared
  ;; E/G/F menu and seals it as the reading-precision carry.
  (let [fx (route/fixture)
        result (route/decide fx)
        decision (:decision result)
        carry (get-in decision [:selection-certificate :reading-precision-carry])]
    (is (= 1 (:selector-calls result)))
    (is (= :computed (:status carry)))
    (is (= :r20-beta-from-valence (:authority carry)))
    (is (precision/intact? carry) "the consumed receipt is sealed")
    (is (= :r20-computed (get-in decision [:beta :status])))
    (is (number? (:beta-posterior carry)))
    (is (= (:beta-posterior carry)
           (get-in decision [:selection-law :beta])
           (get-in decision [:beta :value]))
        "the selector's beta is the receipt's posterior")
    (is (= (:identity carry) (get-in decision [:selection-certificate :reading-precision-identity])))
    (is (nil? (get-in decision [:selection-certificate :policy-precision-state]))
        "the retired q0/class carry is not consumed")
    (let [class-f (get-in decision [:selection-certificate :candidates 0
                                    :class-emission :certificate :f])]
      (is (= :computed (:status class-f)))
      (is (= ["class-history-fixture"] (mapv #(get-in % [:pin :run-id]) (:history class-f)))
          "class F is computed from the supplied class observation, not an empty history"))))

(deftest abstention-does-not-drop-a-learned-rate
  ;; tick 1 selects; tick 2 abstains (every policy unscorable, so no declared
  ;; beta could rescue it: since 6a36b6006 a missing declared beta no longer
  ;; abstains, the posterior is computed from carried valence); tick 3 must
  ;; still compute the same rate under the same identity, reading tick 2 as
  ;; its predecessor.
  (let [fx (route/fixture)
        tick-1 (:decision (route/decide fx))
        carry-1 (get-in tick-1 [:selection-certificate :reading-precision-carry])
        tick-2 (with-redefs [shape-g/score-policy
                             (fn [p] {:status :refused :reason :fixture-unscorable
                                      :policy-id (:policy-id p)})]
                 (route/decide fx 1 {:token-belief-predecessor-trace {:decision tick-1}}))
        carry-2 (get-in tick-2 [:decision :selection-certificate :reading-precision-carry])
        tick-3 (route/decide fx 1 {:token-belief-predecessor-trace {:decision (:decision tick-2)}})
        carry-3 (get-in tick-3 [:decision :selection-certificate :reading-precision-carry])]
    (is (= :abstained (get-in tick-2 [:decision :status])))
    (is (= 0 (:selector-calls tick-2)))
    (is (= (:identity carry-1) (:identity carry-2))
        "the abstention still records the rate under the predecessor's identity")
    (is (= :computed (:status carry-3)))
    (is (= (:beta-posterior carry-1) (:beta-posterior carry-3)))
    (is (= (:identity carry-1) (:identity carry-3)))
    (is (= (:identity carry-2) (:previous-identity carry-3)))
    (is (false? (:identity-changed carry-3)))))

(deftest evidence-boundaries-never-invent-a-successful-update
  (let [state (advance nil admission family)
        changed-record (advance state (assoc admission :record-sha256 "different-record") family)
        zero-model (assoc model :q0 {#{token} 1})
        contradiction-family (carry/family {:action low :selection-certificate {:candidates candidates}} zero-model clock)
        contradiction (carry/advance {:initialized-beta 1 :model-id (:model-id contradiction-family)
                                      :family contradiction-family
                                      :admission (assoc admission :present #{} :absent #{token})})]
    (is (= :precision-observation-already-consumed (:reason changed-record)))
    (is (= :held (:status contradiction)))
    (is (= :no-finite-f-candidates (:reason contradiction)))
    (is (= :model-contradiction (get-in contradiction [:update :solve :finding])))
    (is (== 1 (:beta contradiction)))
    (is (= :no-measured-observation
           (:reason (advance nil (assoc admission :present #{} :absent #{}) family)))))
  (is (thrown? clojure.lang.ExceptionInfo
               (carry/event-probability {token {:false-neg 0 :false-pos 0}
                                         :unknown {:false-neg 0.2 :false-pos 0}}
                                        #{} {:present #{token} :absent #{}})))
  (let [tiny (/ 1 (bigint (.pow (biginteger 10) 400)))
        p (carry/event-probability {token {:false-neg 0 :false-pos tiny}}
                                  #{} {:present #{token} :absent #{}})]
    (is (= tiny p))
    (is (pos? p))))

(deftest actual-trace-write-read-preserves-rate-and-consumption-set
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory "precision-trace" (make-array java.nio.file.attribute.FileAttribute 0)))
        state (advance nil admission family)]
    (try
      (let [path (trace/write-trace! {:decision {:selection-certificate {:policy-precision-state state}}}
                                    :dir (str dir))
            record (edn/read-string (slurp path))
            retained (get-in record [:decision :selection-certificate :policy-precision-state])]
        (is (= state retained))
        (is (= :precision-observation-already-consumed (:reason (advance retained admission family)))))
      (finally (doseq [f (reverse (file-seq dir))] (io/delete-file f true))))))
