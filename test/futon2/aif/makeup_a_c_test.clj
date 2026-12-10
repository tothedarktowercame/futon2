(ns futon2.aif.makeup-a-c-test
  "Makeup pieces A1 (the four learned-A rates), C1 (the null-outcome C
  count) and omega-c (C without forgetting), with the pin migration each
  needs. Old makeup: futon2 main 09a37f3ea's outer-makeup.edn, kept as a
  fixture; new makeup: this checkout's data/wm-learning/outer-makeup.edn."
  (:require [clojure.java.io :as io]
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
  (let [{:keys [receipt checked? pending-ok? written read-back before]}
        (migrates-and-checks (old-makeup) (new-makeup))]
    (is (true? (:learning-parameters-equal receipt)))
    (is checked?)
    (is pending-ok?)
    (is (= :migrated written))
    (is (= (dissoc before :makeup/sha256) (dissoc read-back :makeup/sha256)))))
