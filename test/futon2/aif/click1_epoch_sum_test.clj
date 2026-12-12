(ns futon2.aif.click1-epoch-sum-test
  "R14 H2 (claude-11, 2026-12-10; SPM spm_MDP_VB_X.m:900-925): the click-1
  G that outer-select reads is the sum of the epoch Gs over 1..T, for every
  policy and for the abstention; a selection pinned before the cut keeps the
  F its own pinned predictions give."
  (:require [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-select-test :as ost]
            [futon2.aif.outer-state :as state]
            [futon2.aif.selection-canonical-g :as sg]
            [futon2.aif.selection-canonical-g-test :as sg-test]
            [futon2.aif.selection-remaining-g :as remaining-g]
            [futon2.aif.task-policy-free-energy :as policy-f]
            [futon2.aif.task-policy-free-energy-test :as pf-test]
            [futon2.aif.task-trial :as task-trial]))

(use-fixtures :each menu-fixture/with-fixture-constructor)

(def ^:private click-1-epoch-sum @#'outer-select/click-1-epoch-sum)
(def ^:private epoch-sum-g-record @#'outer-select/epoch-sum-g-record)
(def ^:private record-12-04-args @#'sg-test/record-12-04-args)

(defn- close? [a b eps] (< (Math/abs (- (double a) (double b))) eps))

(defn- epochs-by-hand
  "Policy ID's epoch Gs over 1..T, driven with epoch-step alone (not
  remaining-g): its own action at epoch 1, then the held epochs under the
  last real epoch's model and target (H1)."
  [ctx id T]
  (loop [k 1 b (:belief ctx) held nil acc []]
    (if (> k T)
      acc
      (let [step (sg/epoch-step ctx b (if (= 1 k)
                                        {:policy id :epoch 1}
                                        (cond-> {:policy :stop :epoch k}
                                          held (assoc :held held))))]
        (recur (inc k) (:belief-after step)
               (if (and (:model step) (:target step))
                 {:model (:model step) :target (:target step)}
                 held)
               (conj acc (:G step)))))))

(deftest click-1-g-is-the-epoch-sum-on-12-04
  (let [{:keys [entries facts r1-of]} (record-12-04-args)
        T outer-select/max-chain-depth
        ctx (sg/scoring-context entries facts sg/interpretations r1-of)
        scored (sg/score entries facts sg/interpretations r1-of T)
        es (click-1-epoch-sum entries facts sg/interpretations r1-of)
        focus-hand (epochs-by-hand ctx :operator-focus T)
        stop-hand (loop [k 1 b (:belief ctx) acc []]
                    (if (> k T)
                      acc
                      (let [s (sg/epoch-step ctx b {:policy :stop :epoch k})]
                        (recur (inc k) (:belief-after s) (conj acc (:G s))))))
        focus (epoch-sum-g-record {} (get-in scored [:by-id :operator-focus])
                                  (get es :operator-focus) nil)
        stop (epoch-sum-g-record {} (:stopping scored) (get es policy-f/stopping-id) nil)]
    (println "12-04 :operator-focus epoch Gs (epoch-step by hand)" focus-hand
             "sum" (reduce + focus-hand) "; click-1 G" (:G focus))
    (println "12-04 stopping epoch Gs" stop-hand "sum" (reduce + stop-hand)
             "; abstention G" (:G stop))
    (is (= 3 T (count focus-hand)))
    (testing "H1's epoch Gs: epoch 1, then the held epoch twice (0.5 novelty not re-earned)"
      ;; Q9 build 3: the want term sums the two modalities; the held G is
      ;; ln(61061/11660) = 1.6557 and epoch 1 is that less the 0.5 novelty,
      ;; 1.1557 (were 0.7784 and 0.2784; derivation in
      ;; selection-canonical-g-test/held-epoch-after-a-pick-emits-under-the-last-picks-model).
      (is (close? (- (Math/log (/ 61061.0 11660.0)) 0.5) (nth focus-hand 0) 1e-9))
      (is (close? (Math/log (/ 61061.0 11660.0)) (nth focus-hand 1) 1e-9))
      (is (close? (Math/log (/ 61061.0 11660.0)) (nth focus-hand 2) 1e-9)))
    (testing "the click-1 G is the sum of all T epochs, not epoch 1, not 2..T"
      (is (close? (reduce + focus-hand) (:G focus) 1e-12))
      (is (not (close? (first focus-hand) (:G focus) 1e-6)))
      (is (not (close? (reduce + (rest focus-hand)) (:G focus) 1e-6)))
      (is (= :selection-epoch-sum-g (:g-law focus))))
    (testing "the record keeps each epoch's G and terms, and the summed terms"
      (is (= [1 2 3] (mapv :epoch (:epoch-terms focus))))
      (is (= ["M-joe-told-me-about-futon" :stop :stop] (mapv :action (:epoch-terms focus))))
      (is (every? true? (map #(close? %1 %2 1e-12) focus-hand (map :G (:epoch-terms focus)))))
      (doseq [k [:risk :ambiguity :novelty :want-term]]
        (is (close? (reduce + (map k (:epoch-terms focus))) (get-in focus [:terms k]) 1e-12)))
      (is (= :want-term-plus-ambiguity-minus-information-gain (get-in focus [:terms :combination])))
      (testing "the summed terms rebuild the G (want-term + ambiguity - novelty)"
        (doseq [rec [focus stop]]
          (let [{:keys [want-term ambiguity novelty]} (:terms rec)]
            (is (close? (:G rec) (- (+ want-term ambiguity) novelty) 1e-9))))))
    (testing "the abstention is the stopping row summed over T epochs (ln(122/11) = 2.4061 each)"
      ;; Q9 build 3: was ln(23/3) = 2.0369; the null epoch now pays both
      ;; modality costs, -ln(11/61) - ln(1/2).
      (is (every? #(close? (Math/log (/ 122.0 11.0)) % 1e-9) stop-hand))
      (is (close? (reduce + stop-hand) (:G stop) 1e-12))
      (is (= 3 (count (:epoch-terms stop)))))
    (testing "every policy's G is its own epoch sum"
      (doseq [e entries]
        (let [r (get es (:id e))]
          (is (= :scored (:status r)) (str (:id e)))
          (is (close? (reduce + (map :G (:epochs r)))
                      (:G (epoch-sum-g-record {} (get-in scored [:by-id (:id e)]) r nil))
                      1e-12)
              (str (:id e))))))))

(deftest select-records-the-epoch-sum-for-every-policy
  (let [r (outer-select/select ost/base-makeup ost/base-state ost/base-observation)
        T outer-select/max-chain-depth
        sum-of (fn [rec] (reduce + (map :G (:epoch-terms rec))))]
    (is (seq (:cascades r)))
    (doseq [c (filter #(number? (:G %)) (:cascades r))]
      (is (= :selection-epoch-sum-g (:g-law c)))
      (is (= T (count (:epoch-terms c))) (str (:id c)))
      (is (close? (sum-of c) (:G c) 1e-12) (str (:id c))))
    (testing "the abstention G is stopping's epoch sum"
      (is (= T (count (get-in r [:abstention :epoch-terms]))))
      (is (close? (sum-of (:abstention r)) (get-in r [:abstention :G]) 1e-12)))
    (testing "each benefit entry (the trial's policy grain) carries its epochs"
      (doseq [e (:benefit-entries r) :when (number? (:G e))]
        (is (= T (count (:epoch-terms e))) (str (:entry-id e)))
        (is (close? (sum-of e) (:G e) 1e-12) (str (:entry-id e)))))
    (testing "the choice-input digest names the G law it covers (the cut)"
      (is (= :selection-epoch-sum-g (get-in r [:choice-input-digest :covers :g-law]))))
    (testing "pi reads the summed G"
      (doseq [e (:benefit-entries r) :when (number? (:G e))]
        (is (= (:G e) (get-in r [:policy-posterior :terms (:entry-id e) :G])))))))

(def ^:private pre-cut-q
  "The 12-04 :operator-focus predictions as a selection pinned BEFORE the
  cut recorded them: the held epochs emitted {:stop-the-line 1} (pre-H1);
  the stopping policy {:stop-the-line 1} at every epoch."
  [{:focused 87/91 :unrelated 4/91} {:stop-the-line 1} {:stop-the-line 1}])

(def ^:private pre-cut-selection
  (-> pf-test/two-candidate-selection
      (assoc :benefit-entries [{:entry-id :operator-focus :cascade-id :c-a
                                :G 0.1386173711005485
                                :ending-prediction (first pre-cut-q)
                                :ending-predictions pre-cut-q}]
             :abstention {:G 2.995732273553991
                          :prediction {:trajectory {:status :ok
                                                    :ending-prediction {:stop-the-line 1}
                                                    :ending-predictions (vec (repeat 3 {:stop-the-line 1}))}}}
             :selection {:selected {:target "M-joe-told-me-about-futon"}})))

(def ^:private pre-cut-trial
  {:schema task-trial/trial-schema :trial-id "run-1" :T 3 :epoch 1
   :opened-by {:run-id "run-1" :selection-id "sel-1" :selection-sha "abc"
               :chosen-task "M-joe-told-me-about-futon"}
   :precision {} :f-source :trial-epoch-1-common :e-source :uniform
   :policies [{:id :operator-focus :cascade-id :c-a :enactment-mode :implementation
               :row {:id :c-a :digest "digest-c-a" :enactment-mode :implementation}
               :scoring-entry {:id :operator-focus :pick "M-joe-told-me-about-futon"}
               :actions ["M-joe-told-me-about-futon" :stop :stop] :G 0.1386173711005485
               :q pre-cut-q}
              {:id :stopping :actions [:stop :stop :stop] :G 2.995732273553991
               :q (vec (repeat 3 {:stop-the-line 1}))}]
   :same-as-stopping [] :unscored [] :observed [] :choices []})

(defn- consume [s run-id action ending-class]
  (let [pending {:run-id run-id
                 :selection (assoc-in pre-cut-selection [:selection :selected :target] action)}]
    (state/consume-observation
     {:makeup/sha256 pf-test/makeup-sha} (assoc s :pending pending) pending {:observed :fixture}
     {:status :ready :run-id run-id :record-pin "pin" :ending-class ending-class})))

(deftest a-selection-pinned-before-the-cut-keeps-its-f
  (let [boom (fn [& _] (throw (ex-info "re-scored at consumption" {:kind :rescored})))
        base {:schema state/state-schema :makeup/sha256 pf-test/makeup-sha :click-count 3
              :outer/trial pre-cut-trial}]
    (with-redefs [sg/score boom
                  sg/scoring-context boom
                  sg/epoch-step boom
                  remaining-g/remaining-g boom]
      (let [r1 (consume base "run-1" "M-joe-told-me-about-futon" :stop-the-line)
            by (get-in r1 [:receipt :policy-free-energy :by-candidate])
            r2 (consume (:state r1) "run-2" "T-x" :stop-the-line)
            tr (get-in r2 [:state :outer/trial])]
        (is (= :applied (:status r1)) "no scorer runs at consumption")
        (testing "the click-1 F receipt reads the pinned epoch-1 predictions"
          (is (= :infinite (get-in by [:operator-focus :F])))
          (is (close? 0.0 (get-in by [:stopping :F]) 1e-12)
              "pinned stopping q {:stop-the-line 1}: F 0 (under the new law q is the null outcome and F would be infinite)"))
        (testing "the trial's epoch-2 term reads the pinned held prediction"
          (is (close? 0.0 (get-in tr [:observed 1 :F :operator-focus]) 1e-12)
              "pinned q[1] {:stop-the-line 1}; recomputed under H1 it would be {:focused 87/91 :unrelated 4/91}, F infinite"))
        (testing "the pinned click-1 G is not replaced by the epoch sum"
          (is (= [0.1386173711005485 2.995732273553991] (mapv :G (:policies tr)))))))))
