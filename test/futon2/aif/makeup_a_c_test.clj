(ns futon2.aif.makeup-a-c-test
  "Makeup pieces A1 (the four learned-A rates), C1 (the null-outcome C
  count) and omega-c (C without forgetting), with the pin migration each
  needs. Old makeup: futon2 main 09a37f3ea's outer-makeup.edn, kept as a
  fixture; new makeup: this checkout's data/wm-learning/outer-makeup.edn."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-select :as select]
            [futon2.aif.outer-select-test :as ost]
            [futon2.aif.outer-state :as state]
            [futon2.aif.task-learned-model :as learned]
            [futon2.aif.task-learned-model-test :as lm-test]))

(clojure.test/use-fixtures :each menu-fixture/with-fixture-constructor)

(def old-makeup-file "test/fixtures/makeup-a-c/outer-makeup-main-09a37f3ea.edn")
(def new-makeup-file "data/wm-learning/outer-makeup.edn")

(defn- old-makeup [] (state/load-makeup old-makeup-file))
(defn- new-makeup [] (state/load-makeup new-makeup-file))

(defn- kind [f]
  (try (f) nil (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))

(defn- temp-dir []
  (.toFile (java.nio.file.Files/createTempDirectory
            "c8-makeup-a-c" (make-array java.nio.file.attribute.FileAttribute 0))))

(defn- makeup-from
  "Load VALUES as a makeup file in a temp directory (load-makeup pins the
  file's bytes)."
  [values]
  (let [f (io/file (temp-dir) "outer-makeup.edn")]
    (spit f (pr-str values))
    (state/load-makeup f)))

(defn- values [makeup] (dissoc makeup :makeup/sha256 :makeup/path))

(def a-rates {:a-kappa 100 :a-seed 1 :eta-a 1 :omega-a 9/10})

(defn- pending-state
  "A state pinned to OLD with a pending whose selection is pinned to OLD."
  [old]
  (assoc (state/init-state old)
         :pending {:run-id "r-old" :selection {:makeup/sha256 (:makeup/sha256 old)}}))

(defn- migrates-and-checks
  "Migrate a pending state from OLD to NEW; the receipt passes
  checked-migration?, the old-pinned pending passes check-pending-makeup!,
  and the written migration reads back through read-state."
  [old new]
  (let [before (pending-state old)
        m (state/migrate-makeup-pin before old new)
        dir (temp-dir)
        path (io/file dir "outer-state.edn")]
    (state/write-state! path before)
    (let [written (state/write-makeup-migration! path (state/migrate-makeup-pin
                                                       (state/read-state old path) old new))
          after (state/read-state new path)]
      {:receipt (:receipt m)
       :checked? (#'state/checked-migration? (:state m) new (:receipt m))
       :pending-ok? (nil? (#'state/check-pending-makeup!
                           new (:state m) (get-in before [:pending :selection])))
       :written (:status written)
       :read-back (dissoc after :source)
       :before before})))

;;; ---------------------------------------------------------------------------
;;; A1: the four A rates
;;; ---------------------------------------------------------------------------

(deftest a1-makeup-carries-the-four-a-rates
  (is (= {:a-kappa 100 :a-seed 1 :eta-a 1 :omega-a 9/10}
         (select-keys (new-makeup) [:a-kappa :a-seed :eta-a :omega-a])))
  (is (not-any? #(contains? (old-makeup) %) [:a-kappa :a-seed :eta-a :omega-a])))

(deftest a1-learned-model-no-longer-missing-a-rate
  (let [opts {:replay-one lm-test/stub-replay-one
              :selection-of lm-test/no-posterior-selection-of}]
    (testing "main's makeup: learned-model throws :missing-rate"
      (is (= :missing-rate (kind #(learned/learned-model (old-makeup) (lm-test/fixture-state) opts)))))
    (testing "this makeup: the A fold runs over a fixture trial (reads all four rates)"
      (let [m (learned/learned-model (new-makeup) (lm-test/fixture-state) opts)]
        (is (map? (:a-counts m)))
        (is (pos? (:trials m)))))))

;;; ---------------------------------------------------------------------------
;;; Behaviour-neutral for every scorer: select's G under the old and the new
;;; makeup (each with outer-select-test's two cascades, the menu fixture
;;; constructor, the unstubbed selector and scorer).
;;; ---------------------------------------------------------------------------

(defn- g-view [r]
  {:rows (mapv #(select-keys % [:id :G :terms :pick :status]) (:cascades r))
   :abstention (get-in r [:abstention :G])
   :posterior (get-in r [:policy-posterior :terms])
   :choice (get-in r [:selection :selected :target])})

(deftest every-g-unchanged-by-the-makeup-change
  (let [with-menu #(merge % (select-keys ost/base-makeup [:cascades]))
        old (with-menu (old-makeup)) new (with-menu (new-makeup))
        r-old (select/select old (state/init-state old) ost/base-observation)
        r-new (select/select new (state/init-state new) ost/base-observation)]
    (is (seq (:cascades r-old)))
    (is (every? number? (map :G (:cascades r-old))))
    (is (= (g-view r-old) (g-view r-new)))
    (println "makeup-a-c: rows" (count (:cascades r-old))
             "G" (mapv (juxt :id :G) (:cascades r-new))
             "abstention" (get-in r-new [:abstention :G])
             "kernel digest equal?" (= (get-in r-old [:construction :kernel])
                                       (get-in r-new [:construction :kernel])))))

(deftest a1-migration-is-a-learned-rate-extension
  (let [old (old-makeup)
        {:keys [receipt checked? pending-ok? written read-back before]}
        (migrates-and-checks old (makeup-from (merge (values old) a-rates)))]
    (is (true? (:learning-parameters-equal receipt)))
    (is (= [] (:changed-learning-parameters receipt)))
    (is checked?)
    (is pending-ok?)
    (is (= :migrated written))
    (is (= (dissoc before :makeup/sha256) (dissoc read-back :makeup/sha256)))))

;;; ---------------------------------------------------------------------------
;;; C1: :c-kit :not-yet-evaluated 0 -> 15/100 (R19 piece 1)
;;; ---------------------------------------------------------------------------

(def nye [:c-kit :not-yet-evaluated])

(defn- refusal [old new]
  (kind #(state/migrate-makeup-pin (state/init-state old) old new)))

(deftest c1-makeup-null-preference
  (is (= 0 (get-in (old-makeup) nye)))
  (is (= 15/100 (get-in (new-makeup) nye))))

(deftest c1-null-preference-migration-is-accepted
  (let [old (old-makeup)]
    (testing "the C null change alone"
      (let [{:keys [receipt checked? pending-ok? written read-back before]}
            (migrates-and-checks old (makeup-from (assoc-in (values old) nye 15/100)))]
        (is (= [nye] (:changed-learning-parameters receipt)))
        (is (false? (:learning-parameters-equal receipt)))
        (is checked?)
        (is pending-ok?)
        (is (= :migrated written))
        (is (= (dissoc before :makeup/sha256) (dissoc read-back :makeup/sha256)))))
    (testing "A rates and the C null change in one step: accepted, the receipt names only the change"
      (let [{:keys [receipt checked? pending-ok?]}
            (migrates-and-checks old (makeup-from (-> (values old) (merge a-rates)
                                                      (assoc-in nye 15/100))))]
        (is (= [nye] (:changed-learning-parameters receipt)))
        (is checked?)
        (is pending-ok?)))))

(deftest c1-other-c-kit-changes-refuse
  (let [old (old-makeup) v (values old)]
    (testing "the bad case: :focused 55/100 -> 54/100"
      (is (= :makeup-migration-not-precision-only
             (refusal old (makeup-from (assoc-in v [:c-kit :focused] 54/100))))))
    (testing "the null change together with any other change"
      (doseq [other [#(assoc-in % [:c-kit :focused] 54/100)
                     #(assoc % :eta-c 1/2)
                     #(assoc % :kappa 99)
                     #(assoc % :default-reach 1/4)]]
        (is (= :makeup-migration-not-precision-only
               (refusal old (makeup-from (other (assoc-in v nye 15/100))))))))
    (testing "a null preference that was already positive does not move"
      (let [from (makeup-from (assoc-in v nye 15/100))]
        (is (= :makeup-migration-not-precision-only
               (refusal from (makeup-from (assoc-in v nye 20/100)))))))))

(deftest c1-receipt-must-name-the-change
  (let [old (old-makeup)
        new (makeup-from (assoc-in (values old) nye 15/100))
        {:keys [state receipt]} (state/migrate-makeup-pin (state/init-state old) old new)
        checked? #(#'state/checked-migration? state new %)]
    (is (checked? receipt))
    (testing "claiming equal learning parameters with a changed c-kit"
      (is (not (checked? (assoc receipt :learning-parameters-equal true)))))
    (testing "naming no change, or the wrong one"
      (is (not (checked? (assoc receipt :changed-learning-parameters []))))
      (is (not (checked? (dissoc receipt :changed-learning-parameters))))
      (is (not (checked? (assoc receipt :changed-learning-parameters [[:omega-c]])))))
    (testing "through read-state: the altered receipt file refuses"
      (let [path (io/file (temp-dir) "outer-state.edn")
            _ (state/write-state! path (state/init-state old))
            written (state/write-makeup-migration!
                     path (state/migrate-makeup-pin (state/read-state old path) old new))
            rp (:receipt-path written)]
        (spit rp (pr-str (assoc (edn/read-string (slurp rp))
                                :learning-parameters-equal true)))
        (is (= :invalid-migration-receipt (kind #(state/read-state new path))))))))

;;; ---------------------------------------------------------------------------
;;; omega-c 9/10 -> 1: C without forgetting (R19, SPM spm_MDP_VB_X.m:1146-1159)
;;; ---------------------------------------------------------------------------

(deftest omega-c-makeup-value
  (is (= 9/10 (:omega-c (old-makeup))))
  (is (= 1 (:omega-c (new-makeup)))))

(deftest omega-c-migration-is-accepted-and-named
  (let [old (old-makeup)]
    (testing "omega-c alone"
      (let [{:keys [receipt checked? pending-ok? written]}
            (migrates-and-checks old (makeup-from (assoc (values old) :omega-c 1)))]
        (is (= [[:omega-c]] (:changed-learning-parameters receipt)))
        (is (false? (:learning-parameters-equal receipt)))
        (is checked?)
        (is pending-ok?)
        (is (= :migrated written))))
    (testing "main's makeup to this checkout's: A rates, C null and omega-c in one step"
      (let [{:keys [receipt checked? pending-ok? written read-back before]}
            (migrates-and-checks old (new-makeup))]
        (is (= [nye [:omega-c]] (:changed-learning-parameters receipt)))
        (is checked?)
        (is pending-ok?)
        (is (= :migrated written))
        (is (= (dissoc before :makeup/sha256) (dissoc read-back :makeup/sha256)))))))

(deftest other-c-rate-changes-still-refuse
  (let [old (old-makeup) v (values old)]
    (doseq [[label changed] [["omega-c 9/10 -> 8/10" (assoc v :omega-c 8/10)]
                             ["omega-c 9/10 -> 1/2" (assoc v :omega-c 1/2)]
                             ["eta-c 1 -> 2" (assoc v :eta-c 2)]
                             ["omega-c -> 1 with eta-c 1 -> 2" (assoc v :omega-c 1 :eta-c 2)]
                             ["omega-c -> 1 with kappa 100 -> 99" (assoc v :omega-c 1 :kappa 99)]]]
      (testing label
        (is (= :makeup-migration-not-precision-only (refusal old (makeup-from changed))))))
    (testing "and a receipt naming omega-c for a C-null-only migration fails"
      (let [new (makeup-from (assoc-in v nye 15/100))
            {:keys [state receipt]} (state/migrate-makeup-pin (state/init-state old) old new)]
        (is (not (#'state/checked-migration?
                  state new (assoc receipt :changed-learning-parameters [nye [:omega-c]]))))))))
