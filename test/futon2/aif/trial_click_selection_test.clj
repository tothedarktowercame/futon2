(ns futon2.aif.trial-click-selection-test
  "R14 piece 5e: the click-t selection map (task-epoch-choice/
  trial-click-selection) passes the existing enactment-pin and step-replay
  checks, built from the representative policy's click-1 pin."
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-state :as state]
            [futon2.aif.task-epoch-choice :as ec]
            [futon2.aif.task-policy-free-energy :as policy-f]
            [futon2.aif.task-trial :as task-trial]))

(defn- kind-of [f]
  (try (f) nil (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))

(defn- row
  "A pinned cascade row whose :digest is the digest outer-state replays."
  [id mode pattern]
  (let [r {:id id :readme-cascade (str "readme " (name id))
           :units [{:pattern pattern :sha256 (str "sha-" pattern) :index 0}]
           :edges []
           :steps [:ready-gate :by-cone :by-unblocks]
           :enactment-mode mode}]
    (assoc r :digest (state/replayed-cascade-digest r))))

(defn- trial
  "A T-3 trial at epoch 1 over POLICIES [[id actions q0-focused mode] ...];
  every policy has G 1.0 and the same ln E, and stopping is appended."
  [policies]
  (let [ln-e (Math/log (/ 1.0 (inc (count policies))))
        q (fn [f] [{:focused f :unrelated (- 1 f)}
                   {:focused 1/2 :unrelated 1/2}
                   {:stop-the-line 1}])
        ps (conj (mapv (fn [[id actions f mode]]
                         (let [cid (keyword (str "cascade-" id))]
                           {:id id :actions actions :q (q f) :G 1.0 :ln-E ln-e
                            :cascade-id cid :enactment-mode mode
                            :row (row cid mode (str "pattern/" id))
                            :scoring-entry {:id cid :pick (first actions)}}))
                       policies)
                 {:id :stopping :actions [:stop :stop :stop] :q (q 1/2) :G 1.0 :ln-E ln-e})]
    {:schema task-trial/trial-schema
     :likelihood-contract task-trial/likelihood-contract
     :trial-id "run-1" :T 3 :epoch 1
     :opened-by {:run-id "run-1" :selection-id "s" :selection-sha "click-1-sha" :chosen-task "T-1"}
     :precision {:beta-prior 1.0 :beta 0.9 :gamma (/ 1.0 0.9)}
     :f-source :trial-epoch-1-common :e-source :uniform-start
     :policies ps :same-as-stopping [] :unscored [] :observed []
     :choices [{:epoch 1 :beta 0.9 :gamma (/ 1.0 0.9)
                :masses {"T-1" 0.9 :stop 0.1} :action "T-1"
                :G-at-t (zipmap (map :id ps) (repeat 1.0))}]}))

(defn- at-2 [tr]
  (policy-f/trial-observe tr {:run-id "run-1" :ending-class :focused :action "T-1"}))

(defn- choose [tr]
  (ec/choose-at-epoch tr (zipmap (map :id (:policies tr)) (repeat 1.0)) (constantly true)))

(def field-row {:target "T-2" :relation :associated :rank 3})

(defn- policy [tr id] (some #(when (= id (:id %)) %) (:policies tr)))

(def shared-trial
  "A and B share the t = 2 action T-2 and differ in pi (A predicted the
  observed :focused at 9/10, B at 1/2); their rows differ in digest and mode."
  (at-2 (trial [["A" ["T-1" "T-2" :stop] 9/10 :implementation]
                ["B" ["T-1" "T-2" :stop] 1/2 :discovery]
                ["C" ["T-1" "T-3" :stop] 1/2 :implementation]])))

(deftest the-click-t-map-passes-the-pin-and-replay-checks
  (let [tr shared-trial
        c (choose tr)
        sel (ec/trial-click-selection tr c field-row)
        a (policy tr "A")]
    (println "piece 5e choice at t=2:" (:action c) "masses" (:masses c)
             "pi" (into {} (map (fn [[id t]] [id (:pi t)])) (:terms c)))
    (println "piece 5e selection:" (pr-str (dissoc sel :cascades)))
    (is (= :chosen (:status c)))
    (is (= "T-2" (:action c)))
    (testing "the representative's pinned row, never another policy's"
      (is (= "A" (get-in sel [:trial :policy])))
      (is (= :cascade-A (:cascade-id sel)))
      (is (= (get-in a [:row :digest]) (:cascade-digest sel)))
      (is (= [(:row a)] (:cascades sel)))
      (is (= :implementation (get-in sel [:enactment :mode])))
      (is (= {:selected field-row} (:selection sel))))
    (testing "validate-enactment-pin! accepts the map"
      (let [pin (outer-select/validate-enactment-pin! sel)]
        (println "piece 5e validate-enactment-pin! returned" (pr-str pin))
        (is (= (:enactment sel) pin))))
    (testing "next-state replays the pinned row's steps"
      (let [makeup {:makeup/sha256 "makeup-sha"}
            ;; the runtime adds :makeup/sha256 to the retained selection, as at click 1
            pending-sel (assoc sel :makeup/sha256 "makeup-sha")
            st {:schema state/state-schema :makeup/sha256 "makeup-sha" :click-count 1
                :pending {:run-id "run-2" :selection pending-sel}}
            st' (state/next-state makeup st pending-sel nil {:ending-class :focused})]
        (println "piece 5e next-state click-count" (:click-count st) "->" (:click-count st'))
        (is (= 2 (:click-count st')))))
    (testing "the :trial block is outside the enactment sha"
      (is (some? (outer-select/validate-enactment-pin! (assoc-in sel [:trial :policy] "B")))))))

(deftest the-representative-is-the-max-pi-policy-of-the-t-th-action
  (testing "A has the larger pi"
    (let [c (choose shared-trial)
          sel (ec/trial-click-selection shared-trial c field-row)]
      (is (> (get-in c [:terms "A" :pi]) (get-in c [:terms "B" :pi])))
      (is (= "A" (get-in sel [:trial :policy])))
      (is (= ["A"] (get-in sel [:trial :tied-policies])))))
  (testing "B has the larger pi: B is named although it is later in trial order"
    (let [tr (at-2 (trial [["A" ["T-1" "T-2" :stop] 1/2 :implementation]
                           ["B" ["T-1" "T-2" :stop] 9/10 :discovery]
                           ["C" ["T-1" "T-3" :stop] 1/2 :implementation]]))
          c (choose tr)
          sel (ec/trial-click-selection tr c field-row)]
      (is (= "T-2" (:action c)))
      (is (= "B" (get-in sel [:trial :policy])))
      (is (= (get-in (policy tr "B") [:row :digest]) (:cascade-digest sel)))
      (is (= :discovery (get-in sel [:enactment :mode])))
      (is (some? (outer-select/validate-enactment-pin! sel)))))
  (testing "a tie at the max pi: the first in trial order, with the rule and the tie recorded"
    (let [tr (at-2 (trial [["A" ["T-1" "T-2" :stop] 9/10 :implementation]
                           ["B" ["T-1" "T-2" :stop] 9/10 :discovery]
                           ["C" ["T-1" "T-3" :stop] 1/2 :implementation]]))
          c (choose tr)
          sel (ec/trial-click-selection tr c field-row)]
      (is (= (get-in c [:terms "A" :pi]) (get-in c [:terms "B" :pi])))
      (is (= :chosen (:status c)) "the tie is between policies, not tasks")
      (is (= "A" (get-in sel [:trial :policy])))
      (is (= ["A" "B"] (get-in sel [:trial :tied-policies])))
      (is (= :max-pi-then-first-in-trial-order (get-in sel [:trial :representative-rule]))))))

(deftest click-t-selection-refusals
  (let [tr shared-trial
        c (choose tr)]
    (is (= :field-row-mismatch
           (kind-of #(ec/trial-click-selection tr c {:target "T-3"}))))
    (is (= :choice-is-stop
           (kind-of #(ec/trial-click-selection tr (assoc c :action :stop) {:target :stop}))))
    (is (= :choice-not-chosen
           (kind-of #(ec/trial-click-selection tr (assoc c :status :abstained) field-row))))
    (is (= :choice-epoch-mismatch
           (kind-of #(ec/trial-click-selection tr (assoc c :epoch 3) field-row))))
    (is (= :representative-absent
           (kind-of #(ec/trial-click-selection tr (assoc c :action "T-9") {:target "T-9"}))))
    (is (= :trial-invalid
           (kind-of #(ec/trial-click-selection (assoc tr :epoch 0) c field-row))))))
