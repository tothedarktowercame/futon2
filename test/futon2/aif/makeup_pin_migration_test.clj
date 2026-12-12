(ns futon2.aif.makeup-pin-migration-test
  (:require [clojure.test :refer [deftest is testing]]
            [clojure.java.io :as io]
            [clojure.edn :as edn]
            [futon2.aif.outer-state :as state]
            [futon2.aif.outer-refusal-index :as durable]
            [futon2.aif.full-loop-runtime :as runtime]))

(defn fixture []
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory "makeup-migration" (make-array java.nio.file.attribute.FileAttribute 0)))]
    (doseq [f ["old-makeup.edn" "new-makeup.edn" "state.edn"]]
      (io/copy (io/file (io/resource (str "fixtures/makeup-pin-migration/" f))) (io/file dir f)))
    (let [old (state/load-makeup (io/file dir "old-makeup.edn"))
          new (state/load-makeup (io/file dir "new-makeup.edn"))
          path (io/file dir "state.edn")]
      {:dir dir :old old :new new :path path :before (state/read-state old path)})))

(defn- verified-ending
  "The ending outer-pending-observation/observe returns for a ready run:
  run identity, the record pin and the completion pin (7ec89be6a made
  consume-observation refuse :outer-observation-unverified without them).
  The record is the f74df9cc record checked in beside the consumption
  witness; the ending class is this test's choice, not the record's."
  [run-id ending-class]
  (let [file (io/file (io/resource (str "fixtures/outer-consumption/tick-run-record-"
                                        run-id ".edn")))
        record (edn/read-string (slurp file))]
    {:run-id (:run/id record) :status :ready :ending-class ending-class
     :record-pin {:path (str file) :sha256 (durable/sha256-file file)}
     :completion-pin (get-in record [:q6 :terminal :sha256])}))

(deftest live-state-roundtrip-and-pending-consumption
  (let [{:keys [old new path before dir]} (fixture)
        original (slurp path)
        ;; M1 (claude-32 rehearsal migrate.log): unmigrated, the new makeup is refused.
        unmigrated (try (state/read-state new path) (catch clojure.lang.ExceptionInfo e e))
        run-id (get-in before [:pending :run-id])
        ending (verified-ending run-id :related)
        migration (state/migrate-makeup-pin before old new)
        written (state/write-makeup-migration! path migration)
        after (state/read-state new path)
        target (get-in before [:pending :selection :selection :selected :target])
        observation {:focus "WM" :relation (fn [_ _] :associated)
                     :field [{:target target :reach 1/2}]
                     :facts {target {:status :ready :unblocks 1 :cone 1}}}
        learned (with-redefs-fn
                  {#'runtime/pending-run-ending (fn [_ _] ending)
                   #'runtime/previous-giraffe-observation (fn [& _] observation)}
                  #(#'runtime/resolve-pending-learning {} new after dir observation))]
    (is (= :makeup-changed (:kind (ex-data unmigrated))))
    ;; The pending's :steps (required of a legacy record since c70b31779) are
    ;; the pinned makeup's own entry, not today's configuration.
    (let [sel (get-in before [:pending :selection])
          entry (nth (:cascades old) (:cascade-index sel))]
      (is (= (:makeup/sha256 old) (:makeup/sha256 sel)))
      (is (= (:cascade-id sel) (:id entry)))
      (is (= (:steps entry) (:steps sel))))
    (is (= run-id (:run-id ending)))
    (is (string? (:completion-pin ending)))
    (is (= :migrated (:status written)))
    (is (= original (slurp (:backup written))))
    (is (= (dissoc before :makeup/sha256) (dissoc after :makeup/sha256)))
    (doseq [k [:c :state-counts :gain-counts :click-count :pending]]
      (is (= (pr-str (get before k)) (pr-str (get after k))) (str k)))
    (is (= (:makeup/sha256 old) (get-in after [:pending :selection :makeup/sha256])))
    (is (= :applied (:status learned)))
    (is (nil? (get-in learned [:state :pending])))
    (is (= (inc (:click-count before)) (get-in learned [:state :click-count])))
    (is (not= (:c before) (get-in learned [:state :c])))
    ;; Since cbebb69bd (step 2b) next-state drops :c, so the line above holds
    ;; for any input; what a consumption leaves is its receipt in the state.
    (is (= run-id (get-in learned [:state :outer/consumptions run-id :run-id])))
    ;; The original immutable selection receipt has not been relabelled.
    (is (= (get-in before [:pending :selection]) (get-in after [:pending :selection])))
    ;; A pin change alone cannot authorize learning of an old-pinned receipt.
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"Outer state refused"
          (state/next-state new (with-meta after nil) (get-in after [:pending :selection])
                            observation {:ending-class :related :observed-gain :none})))
    ;; The same bad case, by kind (claude-32 rehearsal migrate.log BAD CASE).
    (is (= :pending-makeup-migration-required
           (:kind (ex-data (try (state/next-state new (with-meta after nil)
                                                  (get-in after [:pending :selection])
                                                  observation {:ending-class :related
                                                               :observed-gain :none})
                                (catch clojure.lang.ExceptionInfo e e))))))
    ;; The 7ec89be6a gate still refuses an ending with no record pin.
    (is (= :outer-observation-unverified
           (:kind (ex-data (try (state/consume-observation
                                 new after (:pending after) observation
                                 (assoc (dissoc ending :record-pin) :observed-gain :none))
                                (catch clojure.lang.ExceptionInfo e e))))))
    (is (thrown? clojure.lang.ExceptionInfo
          (state/write-makeup-migration! path migration)))))

(deftest changed-learning-parameters-refuse
  (let [{:keys [old new before]} (fixture)]
    (doseq [key [:eta-c :omega-c :eta-gain :omega-gain :eta-state :omega-state]]
      (is (= :makeup-migration-not-precision-only
             (:kind (ex-data (try
                               (state/migrate-makeup-pin before old (assoc new key 1/2))
                               (catch clojure.lang.ExceptionInfo e e)))))))
    (is (thrown? clojure.lang.ExceptionInfo
          (state/migrate-makeup-pin before new new)))))

;;; ---------------------------------------------------------------------------
;;; :learned-rate-extension (E-kimi-task-584): the seven learned-A/E rate keys
;;; may be added in one migration — each absent from the old makeup, valid in
;;; the new, every other value unchanged.
;;; ---------------------------------------------------------------------------

(def ^:private learned-rate-values
  {:a-kappa 1 :a-seed 1/10 :eta-a 1 :omega-a 1
   :eta-e 1 :omega-e 1 :e-seed 1})

(deftest learned-rate-extension-is-accepted
  (let [{:keys [old before]} (fixture)
        new (merge old learned-rate-values)
        migration (state/migrate-makeup-pin before old new)]
    (is (= :wm/makeup-pin-migration-v1 (get-in migration [:receipt :schema])))
    (is (true? (get-in migration [:receipt :learning-parameters-equal])))
    (is (= new (get-in migration [:receipt :new-makeup])))
    (testing "a partial extension — one or more of the seven keys — is also accepted"
      (is (= :wm/makeup-pin-migration-v1
             (get-in (state/migrate-makeup-pin before old (assoc old :e-seed 1))
                     [:receipt :schema]))))))

(deftest learned-rate-extension-refuses-anything-else
  (let [{:keys [old before]} (fixture)]
    (testing "adding the seven keys AND changing :eta-c is refused"
      (is (= :makeup-migration-not-precision-only
             (:kind (ex-data (try
                               (state/migrate-makeup-pin
                                before old (merge old learned-rate-values {:eta-c 1/2}))
                               (catch clojure.lang.ExceptionInfo e e)))))))
    (testing "adding an unknown key alongside the seven is refused"
      (is (= :makeup-migration-not-precision-only
             (:kind (ex-data (try
                               (state/migrate-makeup-pin
                                before old (merge old learned-rate-values {:beta-prior 1}))
                               (catch clojure.lang.ExceptionInfo e e)))))))
    (testing "an invalid new rate value is refused by the validator, not migrated"
      (is (= :invalid-makeup
             (:kind (ex-data (try
                               (state/migrate-makeup-pin
                                before old (assoc old :omega-a 2))
                               (catch clojure.lang.ExceptionInfo e e)))))))
    (testing "the refusal's :allowed list names the new class"
      (is (= [:precision-extension :menu-removal-only :learned-rate-extension
              :learning-parameter-change]
             (:allowed (ex-data (try
                                  (state/migrate-makeup-pin
                                   before old (merge old learned-rate-values {:eta-c 1/2}))
                                  (catch clojure.lang.ExceptionInfo e e)))))))))

(deftest altered-receipt-refuses-and-old-pin-alone-is-insufficient
  (let [{:keys [old new path before]} (fixture)
        result (state/write-makeup-migration! path (state/migrate-makeup-pin before old new))
        receipt-path (:receipt-path result)
        receipt (edn/read-string (slurp receipt-path))]
    (spit receipt-path (pr-str (assoc receipt :learning-parameters-equal false)))
    (is (= :invalid-migration-receipt
           (:kind (ex-data (try (state/read-state new path)
                                (catch clojure.lang.ExceptionInfo e e))))))
    (is (= (:makeup/sha256 old) (get-in before [:pending :selection :makeup/sha256])))))
