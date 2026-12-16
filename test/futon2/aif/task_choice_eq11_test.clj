(ns futon2.aif.task-choice-eq11-test
  "R14 piece 0: the task choice reads the policy posterior and Da Costa 2020
  eq. 11 (R6; futon2 CLAUDE.md I-AIF), not the least G alone."
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-select-test :as outer-select-test]
            [futon2.aif.task-learned-model :as task-learned-model]
            [futon2.aif.task-learning :as task-learning]
            [futon2.aif.task-policy-free-energy :as policy-f]))

(clojure.test/use-fixtures :each menu-fixture/with-fixture-constructor)

(def two-chains-and-a-single
  ;; :single has the least G. :c--chain-2 and :c--chain-3 both start with
  ;; T-b, each with a higher G than :single, so argmin-G takes T-a while the
  ;; summed posterior mass of T-b is larger.
  [{:id :single :cascade-id :single :pick "T-a" :G 1.0}
   {:id :c--chain-2 :cascade-id :c--chain-2 :pick "T-b" :G 1.2}
   {:id :c--chain-3 :cascade-id :c--chain-3 :pick "T-b" :G 1.2}])

(def all-enactable (constantly true))

(def e-makeup
  "The three E rates policy-posterior-choice's ln E reads; eta/omega are
  not reached by these fixtures (no advance), but the makeup carries them
  because the rates come only from the makeup."
  {:eta-e 1 :omega-e 9/10 :e-seed 1})

(def uniform-learned-e
  "An empty learned E: every candidate id falls back to the makeup's
  :e-seed, so ln E is uniform — the pre-587 behaviour, now explicit."
  {:e-counts {}
   :e-source {:step :task-learning/advance-e-trial
              :pi :policy-posterior-terms-last-per-trial
              :selection-of :task-a-replay/pinned-selection
              :rates [:eta-e :omega-e :e-seed]}})

(deftest two-chains-sharing-a-first-task-beat-a-single-lower-g-cascade
  (let [r (outer-select/policy-posterior-choice two-chains-and-a-single 3.0 all-enactable
                                                e-makeup uniform-learned-e)
        pi (into {} (map (fn [[id t]] [id (:pi t)])) (:terms r))]
    (println :r14-p0-fixture {:pi pi :masses (:masses r) :action (:action r)
                              :beta (:beta r) :gamma (:gamma r)})
    (is (= (set (map :id (:candidates r)))
           (set (keys (:e-counts-effective r)))))
    (testing "the single cascade is the mode of pi and the least G"
      (is (> (pi :single) (pi :c--chain-2)))
      (is (= (pi :c--chain-2) (pi :c--chain-3))))
    (testing "eq. 11: the summed mass of T-b exceeds T-a's, so T-b is taken"
      (is (> (get-in r [:masses "T-b"]) (get-in r [:masses "T-a"])))
      (is (= "T-b" (get-in r [:action :task]))))))

(deftest posterior-terms-and-sources-are-recorded
  (let [r (outer-select/policy-posterior-choice two-chains-and-a-single 3.0 all-enactable
                                                e-makeup uniform-learned-e)]
    (is (= #{:single :c--chain-2 :c--chain-3 policy-f/stopping-id} (set (keys (:terms r)))))
    (is (= :stop (get-in r [:terms policy-f/stopping-id :first-task])))
    (is (every? #(= 0.0 (:F %)) (vals (:terms r))) "click 1: F common, recorded as 0.0")
    (is (= :trial-epoch-1-common (:f-source r)))
    (is (= (:e-source uniform-learned-e)
           (dissoc (:e-source r) :e-seed-fallbacks))
        "e-source is the learned-e map, not :uniform-start")
    (is (= 4 (:e-seed-fallbacks (:e-source r)))
        "empty counts: every id falls back to :e-seed")
    (is (apply = (map :ln-E (vals (:terms r)))) "uniform E from the seed")
    (is (= 1.0 (:beta-prior r)))
    (is (< (Math/abs (- 1.0 (reduce + (map :pi (vals (:terms r)))))) 1e-9))
    (testing "F common: pi equals pi-0"
      (doseq [t (vals (:terms r))]
        (is (< (Math/abs (- (:pi t) (:pi-0 t))) 1e-12))))))

(deftest argmax-runs-over-enactable-tasks-only
  (let [r (outer-select/policy-posterior-choice two-chains-and-a-single 3.0 #(= "T-a" %)
                                                e-makeup uniform-learned-e)]
    (testing "T-b is not enactable: T-a is taken; pi and the masses are unchanged"
      (is (= "T-a" (get-in r [:action :task])))
      (is (> (get-in r [:masses "T-b"]) (get-in r [:masses "T-a"]))))))

(deftest stopping-can-win-and-ties-abstain
  (let [r (outer-select/policy-posterior-choice
           [{:id :a :pick "T-a" :G 5.0}] 1.0 all-enactable e-makeup uniform-learned-e)]
    (is (= :stop (get-in r [:action :task]))))
  (let [r (outer-select/policy-posterior-choice
           [{:id :a :pick "T-a" :G 2.0} {:id :b :pick "T-b" :G 2.0}] 9.0 all-enactable
           e-makeup uniform-learned-e)]
    (is (= :tie (get-in r [:action :abstain])))))

(deftest select-enacts-the-eq11-choice-and-records-argmin-g-beside-it
  (let [r (outer-select/select outer-select-test/base-makeup outer-select-test/base-state
                               outer-select-test/base-observation)
        post (:policy-posterior r)]
    (println :r14-p0-select {:outcome (:outcome r) :pick (get-in r [:selection :selected :target])
                             :masses (:masses post) :action (:action post)
                             :argmin-g-choice (:argmin-g-choice r)})
    (is (map? post))
    (is (contains? r :argmin-g-choice))
    (is (= (get-in post [:action :task]) (get-in r [:selection :selected :target])))
    (is (= (:chosen-policy r) (some #(when (= (:id %) (:chosen-policy r)) (:id %))
                                    (:candidates post))))
    (is (contains? (get-in r [:choice-input-digest :covers]) :policy-posterior))))

(deftest a-pickless-entry-is-stopping-not-a-second-stop-policy
  ;; A cascade whose pick left the field scores as the empty policy; it must
  ;; not add a second share of mass to :stop.
  (let [r (outer-select/policy-posterior-choice
           [{:id :a :pick nil :G 3.0} {:id :b :pick "T-b" :G 2.0}] 3.0 all-enactable
           e-makeup uniform-learned-e)]
    (is (= [:a] (:same-as-stopping r)))
    (is (= #{:b policy-f/stopping-id} (set (keys (:terms r)))))
    (is (= "T-b" (get-in r [:action :task])))))

;;; ---------------------------------------------------------------------------
;;; E-kimi-task-587: ln E is the learned E, with :e-seed fallback
;;; ---------------------------------------------------------------------------

(deftest learned-e-counts-give-the-hand-ln-e
  ;; The acceptance fixture: counts {:a 2, :stopping 1/2} read under a
  ;; makeup with eta-e 1, omega-e 9/10, e-seed 1.  :b is never counted, so
  ;; it falls back to the seed.  Hand: seeded total = 2 + 1/2 + 1 = 7/2,
  ;; ln E = ln(count / total): a = ln(4/7), b = ln(2/7), stopping = ln(1/7).
  ;; (The counts are constructed directly: with seed 1 and advance-e-trial's
  ;; seeding rule no replay of these rates yields exactly {:a 2 :stopping
  ;; 1/2}; the replay side is checked by learned-e-replays-the-e-fold in
  ;; task-learned-model-test.)
  (let [counts {:a 2 policy-f/stopping-id 1/2}
        learned-e {:e-counts counts :e-source {:step :test/fixture}}
        entries [{:id :a :pick "T-a" :G 1.0} {:id :b :pick "T-b" :G 1.0}]
        r (outer-select/policy-posterior-choice entries 3.0 all-enactable
                                                e-makeup learned-e)
        hand {:a (Math/log (/ 2.0 (/ 7 2)))
              :b (Math/log (/ 1.0 (/ 7 2)))
              policy-f/stopping-id (Math/log (/ 0.5 (/ 7 2)))}
        printed (into {} (map (fn [[id t]] [id (:ln-E t)]) (:terms r)))]
    (println :e-fixture {:e-counts counts :ln-E printed :hand hand})
    (doseq [[id h] hand]
      (is (< (Math/abs (- (get printed id) h)) 1e-12)
          (str id " ln E is the hand normalised count")))
    (is (= 1 (:e-seed-fallbacks (:e-source r))) "only :b falls back to the seed")))

(deftest missing-e-rate-refuses-the-choice
  ;; Each of the three E rates absent: the choice throws :missing-rate, no
  ;; default, no uniform fallback.  learned-e validates the rates up front
  ;; (before the menu is built), so select refuses on the state read.
  (doseq [rate-key [:eta-e :omega-e :e-seed]]
    (let [e (try (outer-select/select (dissoc outer-select-test/base-makeup rate-key)
                                      outer-select-test/base-state
                                      outer-select-test/base-observation)
                 (catch clojure.lang.ExceptionInfo e (ex-data e)))]
      (is (= :missing-rate (:kind e)) (str rate-key))
      (is (= rate-key (:rate e))))))

(deftest live-copy-e-is-the-seed-so-pi-is-byte-identical-to-uniform
  ;; Byte-identical acceptance: the live outer-state copy has no recorded
  ;; :policy-posterior yet, so learned-e gives empty counts and every
  ;; candidate id reads :e-seed 1 — ln E uniform, pi exactly what the
  ;; pre-587 uniform counts gave.  Here the check is against the same
  ;; candidates: identical pi for identical G with empty counts and seed 1.
  (let [state {:outer/consumptions {}}
        makeup (merge outer-select-test/base-makeup e-makeup)
        e (task-learned-model/learned-e makeup state {})
        empty-expected {:e-counts {} :trials 0}]
    (is (= (:e-counts empty-expected) (:e-counts e)))
    (is (= 0 (:trials e)))
    (let [r (outer-select/policy-posterior-choice
             two-chains-and-a-single 3.0 all-enactable makeup e)
          ids (mapv :id (:candidates r))
          ;; The legacy pre-587 ln E: uniform counts of 1 per id, no makeup
          ;; seed read.  Empty learned counts + e-seed 1 must give the same
          ;; doubles; task-posterior/posterior is pure in (G, F, ln-E), so
          ;; equal ln-E gives equal pi byte-for-byte.
          legacy (task-learning/ln-e-normalised {} (zipmap ids (repeat 1)) ids)
          printed (into {} (map (fn [[id t]] [id (:ln-E t)]) (:terms r)))
          pi (into {} (map (fn [[id t]] [id (:pi t)])) (:terms r))]
      (println :e-byte-identical {:ln-E printed :legacy-uniform-ln-E legacy :pi pi})
      (is (= legacy printed)
          "empty learned counts + e-seed 1 = the pre-587 uniform counts"))))
