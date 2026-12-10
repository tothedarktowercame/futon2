(ns futon2.aif.task-epoch-choice-test
  "R14 piece 4: the task choice at click t >= 2 of a trial
  (task-epoch-choice/choose-at-epoch)."
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.task-epoch-choice :as ec]
            [futon2.aif.task-policy-free-energy :as policy-f]
            [futon2.aif.task-trial :as task-trial]))

(defn- close? [a b] (< (Math/abs (- (double a) (double b))) 1e-12))

(defn- kind-of [f]
  (try (f) nil (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))

(defn- trial
  "A T-3 trial at epoch 1 over POLICIES [[id actions q0-focused] ...]; every
  policy has G 1.0 and the same ln E, and stopping is appended. q[0] puts
  q0-focused on :focused, the rest on :unrelated; q[1] and q[2] are fixed."
  [policies & {:keys [stop-q0] :or {stop-q0 1/2}}]
  (let [n (inc (count policies))
        ln-e (Math/log (/ 1.0 n))
        q (fn [f] [{:focused f :unrelated (- 1 f)}
                   {:focused 1/2 :unrelated 1/2}
                   {:stop-the-line 1}])
        ps (conj (mapv (fn [[id actions f]]
                         {:id id :actions actions :q (q f) :G 1.0 :ln-E ln-e
                          ;; R14 piece 5d: the click-1 pin
                          :cascade-id id :enactment-mode :implementation
                          :row {:id id :digest (str "digest-" id) :enactment-mode :implementation}
                          :scoring-entry {:id id :pick (first actions)}})
                       policies)
                 {:id :stopping :actions [:stop :stop :stop] :q (q stop-q0) :G 1.0 :ln-E ln-e})]
    {:schema task-trial/trial-schema :trial-id "run-1" :T 3 :epoch 1
     :opened-by {:run-id "run-1" :selection-id "s" :selection-sha "abc" :chosen-task "T-1"}
     :precision {:beta-prior 1.0 :beta 0.9 :gamma (/ 1.0 0.9)}
     :f-source :trial-epoch-1-common :e-source :uniform-start
     :policies ps :same-as-stopping [] :unscored [] :observed []
     ;; click 1's choice (R14 piece 5d): beta 0.9, as :precision records it
     :choices [{:epoch 1 :beta 0.9 :gamma (/ 1.0 0.9)
                :masses {(first (second (first policies))) 0.9 :stop 0.1}
                :action (first (second (first policies)))
                :G-at-t (zipmap (map :id ps) (repeat 1.0))}]}))

(defn- at-2 [tr ending-class]
  (policy-f/trial-observe tr {:run-id "run-1" :ending-class ending-class :action "T-1"}))

(def g-flat (constantly 1.0))

(defn- g-map [tr g] (zipmap (map :id (:policies tr)) (map g (:policies tr))))

(def all-enactable (constantly true))

(def grouping-trial
  "A and B share first task T-1 and differ at t = 2; A, C and D differ at
  the first task and share T-2 at t = 2."
  (at-2 (trial [["A" ["T-1" "T-2" :stop] 1/2]
                ["B" ["T-1" "T-3" :stop] 1/2]
                ["C" ["T-4" "T-2" :stop] 1/2]
                ["D" ["T-5" "T-2" :stop] 1/2]])
        :focused))

(deftest masses-are-grouped-by-the-t-th-action
  (let [c (ec/choose-at-epoch grouping-trial (g-map grouping-trial g-flat) all-enactable)
        m (:masses c)]
    ;; equal F, G and ln E: pi is 1/5 for each of A B C D stopping
    (println "piece 4 masses at t=2 (hand: T-2 = A+C+D = 3/5, T-3 = B = 1/5, :stop = 1/5):" m)
    (doseq [id ["A" "B" "C" "D" :stopping]]
      (is (close? 0.2 (get-in c [:terms id :pi]))))
    (is (= #{"T-2" "T-3" :stop} (set (keys m))))
    (is (close? 0.6 (get m "T-2")))
    (is (close? 0.2 (get m "T-3")))
    (is (close? 0.2 (get m :stop)))
    (is (not (contains? m "T-1")) "the first task is not the grouping key")
    (is (= :chosen (:status c)))
    (is (= "T-2" (:action c)))
    (is (= 2 (:epoch c)))
    (is (= "T-3" (get-in c [:terms "B" :epoch-action])))))

(deftest a-policy-whose-past-action-differed-stays-and-its-higher-f-lowers-pi
  ;; T-1 was enacted; C started with T-4 and predicted :focused at 1/10.
  ;; Equal G and ln E: pi_i = q_i(o) / sum_j q_j(o) = 0.1 / 1.6 for C.
  (let [tr (at-2 (trial [["A" ["T-1" "T-2" :stop] 1/2]
                         ["B" ["T-1" "T-3" :stop] 1/2]
                         ["C" ["T-4" "T-2" :stop] 1/10]])
                 :focused)
        c (ec/choose-at-epoch tr (g-map tr g-flat) all-enactable)]
    (println "piece 4 past-action pi (hand: C = 0.1/1.6 = 0.0625, others 0.5/1.6 = 0.3125):"
             (into {} (map (fn [[k v]] [k (:pi v)])) (:terms c)))
    (is (contains? (:terms c) "C"))
    (is (close? (- (Math/log 0.1)) (get-in c [:terms "C" :F])))
    (is (close? 0.0625 (get-in c [:terms "C" :pi])))
    (is (close? 0.3125 (get-in c [:terms "A" :pi])))
    (is (= :trial-observed-epochs (:f-source c)))))

(deftest an-inadmissible-t-th-action-cannot-win
  (let [g (g-map grouping-trial g-flat)
        open (ec/choose-at-epoch grouping-trial g all-enactable)
        c (ec/choose-at-epoch grouping-trial g #(not= "T-2" %))]
    (is (= "T-2" (:action open)))
    (testing "T-2 has the largest mass but is not enactable; T-3 and :stop tie at 1/5"
      (is (= :abstained (:status c)))
      (is (= #{"T-3" :stop} (set (get-in c [:abstain :tasks])))))
    (testing "with B's G lowered, T-3 is the next enactable action"
      (let [g2 (assoc g "B" 0.5)
            open2 (ec/choose-at-epoch grouping-trial g2 all-enactable)
            c2 (ec/choose-at-epoch grouping-trial g2 #(not= "T-2" %))]
        (is (> (get-in open2 [:masses "T-2"]) (get-in open2 [:masses "T-3"])))
        (is (= "T-2" (:action open2)))
        (is (= "T-3" (:action c2)))
        (is (= (:terms open2) (:terms c2)) "pi and F are untouched by enactability")
        (is (= (:masses open2) (:masses c2)))
        (is (= ["T-3" :stop] (:enactable-actions c2)))))))

(deftest ties-infinities-and-the-common-f
  (testing "an exact tie abstains"
    (let [tr (at-2 (trial [["A" ["T-1" "T-2" :stop] 1/2]
                           ["B" ["T-1" "T-3" :stop] 1/2]])
                   :focused)
          c (ec/choose-at-epoch tr (g-map tr g-flat) all-enactable)]
      (is (= :abstained (:status c)))
      (is (= :tie (get-in c [:abstain :abstain])))
      (is (= #{"T-2" "T-3" :stop} (set (get-in c [:abstain :tasks]))))
      (is (not (contains? c :action)))))
  (testing "every policy :infinite refuses typed"
    (let [tr (at-2 (trial [["A" ["T-1" "T-2" :stop] 1/2]] :stop-q0 1/2) :stop-the-line)]
      (is (every? #{:infinite} (vals (get-in tr [:observed 0 :F]))))
      (is (= :observation-impossible-under-every-policy
             (kind-of #(ec/choose-at-epoch tr (g-map tr g-flat) all-enactable))))))
  (testing "one :infinite policy stays a candidate with pi 0"
    (let [tr (at-2 (trial [["A" ["T-1" "T-2" :stop] 1/2]
                           ["B" ["T-1" "T-3" :stop] 0]])
                   :focused)
          c (ec/choose-at-epoch tr (g-map tr g-flat) all-enactable)]
      (is (= ##Inf (get-in c [:terms "B" :F])))
      (is (zero? (get-in c [:terms "B" :pi])))))
  (testing "no observed epoch: the common F, 0.0, with its :f-source"
    (let [tr (policy-f/trial-observe (trial [["A" ["T-1" "T-2" :stop] 1/2]
                                             ["B" ["T-1" "T-3" :stop] 1/10]])
                                     {:action :stop})
          c (ec/choose-at-epoch tr (g-map tr g-flat) all-enactable)]
      (is (= :trial-epoch-1-common (:f-source c)))
      (is (every? #(= 0.0 (:F %)) (vals (:terms c)))))))

(deftest g-at-t-is-the-argument-not-the-click-1-g
  (let [tr (at-2 (trial [["A" ["T-1" "T-2" :stop] 1/2]
                         ["B" ["T-1" "T-3" :stop] 1/2]
                         ["C" ["T-4" "T-2" :stop] 1/10]])
                 :focused)
        tr (update tr :policies (fn [ps] (mapv #(assoc %2 :G %1) [1.0 2.0 3.0 4.0] ps)))
        click-1-g (zipmap (map :id (:policies tr)) (map :G (:policies tr)))
        remaining-g {"A" 4.0 "B" 1.0 "C" 2.0 :stopping 3.0}
        c1 (ec/choose-at-epoch tr click-1-g all-enactable)
        ct (ec/choose-at-epoch tr remaining-g all-enactable)]
    (is (not= (map #(get-in c1 [:terms % :pi]) ["A" "B" "C" :stopping])
              (map #(get-in ct [:terms % :pi]) ["A" "B" "C" :stopping])))
    (is (= 1.0 (get-in ct [:terms "B" :G])))
    (is (> (get-in ct [:terms "B" :pi]) (get-in ct [:terms "A" :pi])))
    (is (> (get-in c1 [:terms "A" :pi]) (get-in c1 [:terms "B" :pi])))
    (testing "a policy with no G at t refuses; the trial's :G is not a fallback"
      (is (= :g-at-t-absent
             (kind-of #(ec/choose-at-epoch tr (dissoc remaining-g "C") all-enactable)))))))

(deftest refusals-at-the-trial-ends-and-the-beta-record
  (let [tr (trial [["A" ["T-1" "T-2" :stop] 1/2]])]
    (is (= :epoch-1-is-click-1-choice
           (kind-of #(ec/choose-at-epoch tr (g-map tr g-flat) all-enactable))))
    (let [full (reduce policy-f/trial-observe tr (repeat 3 {:action :stop}))]
      (is (= 4 (:epoch full)))
      (is (= :trial-complete
             (kind-of #(ec/choose-at-epoch full (g-map full g-flat) all-enactable)))))
    (let [c (ec/choose-at-epoch (at-2 tr :focused) (g-map tr g-flat) all-enactable)]
      (is (= 1.0 (:beta-prior c)))
      (is (= 0.9 (:beta-previous c)) "click t-1 beta, recorded only")
      (is (= :stop (get-in c [:terms :stopping :epoch-action]))))
    (testing ":stop winning is the empty action for the epoch, typed"
      (let [tr2 (at-2 tr :focused)
            c (ec/choose-at-epoch tr2 {"A" 5.0 :stopping 0.0} all-enactable)]
        (is (= {:status :chosen :action :stop} (select-keys c [:status :action])))))))

;;; R14 piece 5d: :beta-previous is read from the trial's last :choices entry

(deftest beta-previous-is-the-last-recorded-choice
  (let [tr1 (trial [["A" ["T-1" "T-2" "T-4"] 1/2]
                    ["B" ["T-1" "T-3" :stop] 1/10]])
        tr2 (at-2 tr1 :focused)
        c2 (ec/choose-at-epoch tr2 {"A" 0.5 "B" 2.0 :stopping 3.0} all-enactable)
        tr2' (ec/record-choice tr2 c2)
        tr3 (policy-f/trial-observe tr2' {:run-id "run-2" :ending-class :focused
                                          :action (:action c2)})
        c3 (ec/choose-at-epoch tr3 {"A" 0.5 "B" 2.0 :stopping 3.0} all-enactable)]
    (println "piece 5d beta: click 1" (:beta (first (:choices tr1))) "click 2" (:beta c2)
             "beta-previous at t=3" (:beta-previous c3))
    (is (= :chosen (:status c2)))
    (is (not= 0.9 (:beta c2)) "the click-2 beta differs from click 1's, so the test can tell them apart")
    (is (= [1 2] (mapv :epoch (:choices tr2'))))
    (is (= (:beta c2) (get-in tr2' [:choices 1 :beta])))
    (testing "at t = 3 the click-2 beta, not click 1's"
      (is (= 3 (:epoch c3)))
      (is (= (:beta c2) (:beta-previous c3))))
    (testing "at t = 2 the click-1 beta"
      (is (= 0.9 (:beta-previous c2))))))

(deftest beta-previous-is-never-a-default
  (let [tr2 (at-2 (trial [["A" ["T-1" "T-2" :stop] 1/2]]) :focused)
        g (g-map tr2 g-flat)]
    (is (= :beta-previous-absent
           (kind-of #(ec/choose-at-epoch (assoc tr2 :choices []) g all-enactable)))
        "no :choices entry: refused, not the click-1 :precision :beta")
    (let [c2 (ec/choose-at-epoch tr2 {"A" 0.5 :stopping 3.0} all-enactable)
          tr2' (ec/record-choice tr2 c2)]
      (is (= :epoch-already-chosen
             (kind-of #(ec/choose-at-epoch tr2' g all-enactable))))
      (testing "a missing click-2 choice at t = 3 is refused, not read from click 1"
        (let [tr3 (policy-f/trial-observe tr2 {:action :stop})]
          (is (= :beta-previous-absent (kind-of #(ec/choose-at-epoch tr3 g all-enactable)))))))
    (testing "an abstained choice is not recorded"
      (let [tie (at-2 (trial [["A" ["T-1" "T-2" :stop] 1/2] ["B" ["T-1" "T-3" :stop] 1/2]]) :focused)
            c (ec/choose-at-epoch tie (g-map tie g-flat) all-enactable)]
        (is (= :abstained (:status c)))
        (is (= :choice-not-chosen (kind-of #(ec/record-choice tie c))))))))
