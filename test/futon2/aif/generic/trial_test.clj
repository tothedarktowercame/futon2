(ns futon2.aif.generic.trial-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.trial :as trial]))

(def small-model
  {:states [:s0 :s1]
   :observations [:o0 :o1]
   :actions [:u0 :u1]
   :A [[4/5 1/5] [1/10 9/10]]
   :B [[[9/10 1/10] [1/5 4/5]]
       [[1/10 9/10] [4/5 1/5]]]
   :D [3/5 2/5]
   :C [[1/2 1/2] [2/5 3/5] [1/5 4/5]]
   :preference-extension :repeat-last
   :E {:policies [[0 0] [0 1] [1 0] [1 1]]
       :weights [1 1 1 1]}
   :beta-prior 1
   :horizon 2})

(deftest begin-constructs-finite-trial-and-record
  (let [state (trial/begin small-model)]
    (is (= :ok (:status state)))
    (is (= 4 (count (:policies state))))
    (is (= (model/enumerate-policies (:actions small-model) (:horizon small-model))
           (:policies state)))
    (is (every? #(= [3/5 2/5] %) (:beliefs state)))
    (is (= trial/required-record-keys (set (keys (:record state)))))
    (is (= 3 (count (get-in state [:record :step]))))))

(deftest step-refuses-missing-generic-pieces
  (let [state (trial/begin small-model)]
    (testing "nothing does not invent an observation or action"
      (let [result (trial/step 20 state (model/received :nothing))]
        (is (= :generic-kernel-unavailable (:reason result)))
        (is (= :learning (:piece result)))
        (is (= 1 (get-in result [:state :t])))
        (is (= 4 (count (get-in result [:state :F]))))
        (is (= 4 (count (get-in result [:state :G]))))
        (is (map? (get-in result [:state :precision])))
        (is (map? (get-in result [:state :action])))
        (is (= (model/received :nothing) (get-in result [:state :record :rcv 0])))))
    (testing "said updates perception and scores before the posterior refusal"
      (let [result (trial/step 20 state (model/received :said 0))]
        (is (= :generic-kernel-unavailable (:reason result)))
        (is (= :learning (:piece result)))
        (is (not= (:beliefs state) (get-in result [:state :beliefs])))))
    (testing "could-not-say needs its explicit likelihood row"
      (is (= :could-not-say-unmodeled
             (:reason (trial/step 20 state (model/received :could-not-say))))))))

(deftest every-missing-piece-is-typed-and-cited
  (is (= #{:learning :record-validity}
         (set (map :piece trial/missing-pieces))))
  (is (every? #(and (keyword? (:piece %)) (string? (:lean %)))
              trial/missing-pieces))
  (doseq [{:keys [piece lean]} trial/missing-pieces]
    (let [result (trial/missing-piece-refusal piece)]
      (is (= :refused (:status result)))
      (is (= :generic-kernel-unavailable (:reason result)))
      (is (= piece (:piece result)))
      (is (= lean (:lean result)))))
  (is (= :unknown-missing-piece
         (:reason (trial/missing-piece-refusal :not-declared)))))

(deftest finish-emits-record-with-learning-refusal
  (let [result (trial/finish (trial/begin small-model))]
    (is (= :generic-learning-unavailable (:reason result)))
    (is (= :learning (:piece result)))
    (is (= 0 (get-in result [:record :stop])))
    (is (= :stopped (get-in result [:state :phase])))
    (let [checked (trial/check-record (:record result))]
      (is (= :invalid-record (:reason checked)))
      (is (some #(= :step_iff (:clause %)) (:errors checked))))))

(deftest finish-converts-step-count-to-last-index
  (let [begun (trial/begin small-model)
        stepped (:state (trial/step 20 begun (model/received :nothing)))
        result (trial/finish stepped)
        checked (trial/check-record (:record result))
        clauses (set (map :clause (:errors checked)))]
    (is (= 1 (:t stepped)))
    (is (= 0 (get-in result [:record :stop])))
    (is (not (contains? clauses :stop)))
    (is (= #{:step_iff :smoothed_iff :test_iff} clauses))))

(deftest check-record-separates-malformed-from-unproved
  (let [record (-> (:record (trial/begin small-model))
                   (assoc :stop 0)
                   (assoc-in [:step 0] {:step 0})
                   (assoc-in [:rcv 0] {:kind :nothing})
                   (assoc-in [:smoothed 0] [3/5 2/5])
                   (assoc-in [:testValue 0] 1))
        checked (trial/check-record record)]
    (is (= :record-validation-incomplete (:reason checked)))
    (is (= :record-validity (:piece checked)))
    (is (seq (:unchecked checked))))
  (let [bad (-> (:record (trial/begin small-model))
                (assoc :stop 0)
                (assoc-in [:step 0] {:step 0})
                (assoc-in [:rcv 0] {:kind :nothing})
                (assoc-in [:smoothed 0] [3/5 2/5])
                (assoc-in [:testValue 0] 1)
                (update :testValue pop))
        checked (trial/check-record bad)]
    (is (= :invalid-record (:reason checked)))
    (is (some #(= :test_iff (:clause %)) (:errors checked)))))

(defn- lean-structure-fields [source structure-name]
  (let [start (str "\nstructure " structure-name " (ε : ℝ)")
        start-at (str/index-of source start)
        body (subs source start-at)
        end-token (if (= structure-name "RunValid")
                    "\nstructure CountsValid"
                    "\ndef Valid.runValid")
        body (subs body 0 (str/index-of body end-token))]
    (set (map (comp keyword second)
              (re-seq #"(?m)^  ([A-Za-z][A-Za-z0-9_]*)\s*:" body)))))

(defn- run-record-lean-file
  "RunRecord.lean under FUTON_MATHLIB4_ROOT, else ~/code/mathlib4; nil when
  absent (an adopter without a mathlib4 checkout)."
  []
  (let [root (or (not-empty (System/getenv "FUTON_MATHLIB4_ROOT"))
                 (str (System/getProperty "user.home") "/code/mathlib4"))
        f (java.io.File. (str root "/DarkTower/AIF/RunRecord.lean"))]
    (when (.isFile f) f)))

(deftest checker-inventory-matches-lean-structures
  (let [record (-> (:record (trial/begin small-model))
                   (assoc :stop 0)
                   (assoc-in [:step 0] {:step 0})
                   (assoc-in [:rcv 0] {:kind :nothing})
                   (assoc-in [:smoothed 0] [3/5 2/5])
                   (assoc-in [:testValue 0] 1))
        result (trial/check-record record)]
    (testing "every clause of the shipped inventory is reported checked or unchecked"
      (is (= trial/lean-valid-clauses
             (into (:checked result) (:unchecked result)))))
    (if-let [f (run-record-lean-file)]
      (let [source (slurp f)
            lean-fields (into (lean-structure-fields source "RunValid")
                              (lean-structure-fields source "Valid"))]
        (testing "the shipped inventory equals RunValid + Valid in the Lean source"
          (is (= lean-fields trial/lean-valid-clauses))))
      (println "NOTE: RunRecord.lean not found (set FUTON_MATHLIB4_ROOT);"
               "inventory not compared with Lean in this run."))))

(deftest record-time-domain-bad-cases-name-lean-clauses
  (let [base (-> (:record (trial/begin small-model))
                 (assoc :stop 0)
                 (assoc-in [:step 0] {:step 0})
                 (assoc-in [:rcv 0] {:kind :nothing})
                 (assoc-in [:smoothed 0] [3/5 2/5])
                 (assoc-in [:testValue 0] 1))
        clause? (fn [record clause]
                  (some #(= clause (:clause %)) (:errors (trial/check-record record))))]
    (is (clause? (assoc base :stop nil) :stop))
    (is (clause? (assoc base :stop 3) :stop))
    (is (clause? (assoc-in base [:step 2] {:step 2}) :step_iff))
    (is (clause? (assoc-in base [:rcv 0] nil) :rcv_iff))
    (is (clause? (update base :testValue pop) :test_iff))))

(defn- forbidden-dependency? [sym]
  (let [s (str sym)]
    (and (.startsWith s "futon2.aif.")
         (not (.startsWith s "futon2.aif.generic.")))))

(deftest trial-requires-only-the-generic-tree
  (let [direct (map ns-name (vals (ns-aliases 'futon2.aif.generic.trial)))]
    (is (not-any? forbidden-dependency? direct))
    (is (= #{'futon2.aif.generic.model 'futon2.aif.generic.action
             'futon2.aif.generic.belief 'futon2.aif.generic.posterior
             'futon2.aif.generic.efe 'futon2.aif.generic.free-energy
             'futon2.aif.generic.precision}
           (set direct)))))
