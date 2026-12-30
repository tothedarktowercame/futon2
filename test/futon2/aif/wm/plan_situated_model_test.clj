(ns futon2.aif.wm.plan-situated-model-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.plan-generated-end :as end]
            [futon2.aif.wm.plan-observation :as plan]
            [futon2.aif.wm.plan-situated-model :as situated]))

(def readers (get-in settings/settings [:plan :readers]))
(def certain {:unit {:needs #{} :yields #{:unit} :in-effect 1}})
(def two-squares (assoc certain :other {:needs #{:unit} :yields #{:other} :in-effect 1}))
(def facts #{:unit :other :third})

(defn- input [facts squares capacity]
  {:facts facts :squares squares :sigma0 #{} :capacity capacity :readers readers
   :q (fn [partial start] (end/end-row squares partial start 1))})

(defn- index-of [support item]
  (.indexOf ^java.util.List support item))

(deftest full-product-counts
  (doseq [[squares n m] [[{} 192 384] [certain 1536 1536] [two-squares 9216 4608]]]
    (is (= {:states n :outcomes m} (situated/space-counts facts squares)))
    (is (= n (count (set (situated/states facts squares)))))
    (is (= m (count (set (situated/outcomes facts squares))))))
  (is (= {:states 48 :outcomes 192} (situated/space-counts #{:a :b} {}))))

(deftest capacity-before-allocation
  (is (= {:status :refused :reason :state-space-too-large :states 9216
          :retained-states 140 :outcomes 4608}
         (situated/model (input facts two-squares 139))))
  (is (= :invalid-capacity (:reason (situated/model (dissoc (input facts certain 1536) :capacity))))))

(deftest independent-partial-and-verdict-fields
  (let [partial {:squares #{} :joinings #{} :phase :done :last :unit}
        state {:start #{:unit} :finish #{} :partial partial :hidden {:unit false}}
        outcome {:snapshot [#{:unit} partial] :fit :fits :review :does-not}]
    (is (some #(= state %) (situated/states #{:unit} certain)))
    (is (some #(= outcome %) (situated/outcomes #{:unit} certain)))))

(deftest s3-fixture-initial-masses
  ;; S3:133–164 uses X = Bool and J = Fin 2. At the empty partial,
  ;; the extra X bit halves the Unit mass. Exercise the same q0 formula
  ;; with the fixture's d = 1/8 and compare the Unit model separately.
  (let [q (fn [_ _] {#{} 1/4 #{false} 1/4 #{true} 1/4 #{false true} 1/4})
        squares {0 {} 1 {}}
        model (situated/model (assoc (input #{false true} squares 2304) :q q))
        state {:start #{} :finish #{} :partial plan/partial-start :hidden {0 false 1 false}}
        wrong (assoc state :start #{false})
        row (q #{} #{})]
    (is (= 1/32 (#'situated/initial-mass #{} row 1/8 state)))
    (is (= 0 (#'situated/initial-mass #{} row 1/8 wrong)))
    (is (= 1/16 (get (:D model) (index-of (:states model) state))))
    (is (= 0 (get (:D model) (index-of (:states model) wrong) 0)))
    (is (= 1 (reduce + (:D model))))))

(deftest old-finish-becomes-new-start
  (let [args (assoc (input #{:unit} certain 96) :sigma0 #{:unit}
                    :q (fn [selected _] (if (empty? selected) {#{} 1} {#{} 1/2 #{:unit} 1/2})))
        {:keys [states actions B]} (situated/model args)
        move [:add-square :unit]
        source {:start #{:unit} :finish #{} :partial plan/partial-start :hidden {:unit true}}
        target (assoc source :start #{} :partial (plan/step move plan/partial-start))
        row (get-in B [(index-of actions move) (index-of states source)])]
    (is (= 1/2 (get row (index-of states target))))
    (is (= 1/2 (get row (index-of states (assoc target :finish #{:unit})))))
    (is (= 0 (get row (index-of states (assoc target :start #{:unit})) 0)))
    (is (= 0 (get row (index-of states (assoc target :partial plan/partial-start)) 0)))
    (is (= 0 (get row (index-of states (assoc target :hidden {:unit false})))))))

(deftest visible-snapshot-only
  (let [{:keys [states outcomes A]} (situated/model (input #{:unit} certain 96))
        partial (plan/step [:add-square :unit] plan/partial-start)
        state {:start #{} :finish #{} :partial partial :hidden {:unit true}}
        row (get A (index-of states state))
        outcome {:snapshot [#{} partial] :fit :fits :review nil}]
    (is (= row (get A (index-of states (assoc state :finish #{:unit})))))
    (is (= 1/3 (get row (index-of outcomes outcome))))
    (is (= 0 (get row (index-of outcomes (assoc outcome :snapshot [#{:unit} partial])))))
    (is (= 0 (get row (index-of outcomes (assoc outcome :review :fits)))))))

(deftest certain-square-initial-finish
  (let [{:keys [states D]} (situated/model (input #{:unit} certain 96))
        by-finish (reduce (fn [totals [state mass]]
                            (update totals (:finish state) (fnil + 0) mass))
                          {} (map vector states D))]
    (is (= {#{} 1 #{:unit} 0} by-finish))
    (is (= [1/2 1/2] (filterv pos? D)))))

(deftest full-model-normalization
  (let [{:keys [states outcomes actions A B D]} (situated/model (input facts two-squares 9216))]
    (is (= [140 4608 3] (mapv count [states outcomes actions])))
    (is (= 1 (reduce + D)))
    (is (= (count states) (count A) (count D)))
    (is (= (count actions) (count B)))
    (is (every? #(= (count states) (count %)) B))
    (is (every? #(and (= 4608 (count %)) (= 1 (reduce + %))) A))
    (is (every? #(and (= 140 (count %)) (= 1 (reduce + %))) (mapcat identity B)))))

(deftest empty-support-and-changed-q
  ;; SituatedEmptySupport.kept, three, apparatus, noOp, Example.first
  ;; and Example.control. Keep every outcome even where cut would omit it.
  (let [args (assoc (input #{:unit} {} 3) :pin {:sha256 "fixture"})
        expected (mapv (fn [phase] {:start #{} :finish #{} :hidden {}
                                    :partial (assoc plan/partial-start :phase phase)})
                       [:building :just-handed :done])
        model (situated/model args)
        changed (assoc args :capacity 4 :q (constantly {#{:unit} 1}))
        other (situated/model changed)]
    (is (= expected (situated/closed-states args) (:states model)))
    (is (= [1 0 0] (:D model)))
    (is (= 96 (count (:outcomes model))))
    (is (= (:pin args) (:closure-pin (meta model))))
    (is (= {:start #{} :finish #{:unit} :hidden {} :partial plan/partial-start}
           (first (:states other))))
    (is (= [1 0 0] (:D other)))
    (is (= 3 (count (:states other))))
    (is (= (:outcomes model) (:outcomes other)))))

(deftest reject-incomplete-support
  ;; ClosedTrial.Example.retainsInitial, escapes, notClosed. Removing the
  ;; last destination retains q0 but violates step. Removing q0 violates initial.
  (let [args (input #{:unit} {} 3)
        support (situated/closed-states args)]
    (doseq [[bad clause] [[(pop support) :step] [(subvec support 1) :initial]]]
      (with-redefs [situated/closed-states (constantly bad)]
        (is (= [:refused :not-closed clause]
               ((juxt :status :reason :clause) (situated/model args))))))))

(deftest closure-without-product-enumeration
  (let [args (input facts certain 24)
        visited (atom [])
        q (:q args)]
    (with-redefs [situated/states (fn [& _] (throw (ex-info "Full product" {})))]
      (let [model (situated/model (assoc args :q (fn [s start]
                                                   (swap! visited conj [s start])
                                                   (q s start))))]
        (is (= 24 (count (:states model))))
        (is (= 1536 (count (:outcomes model))))
        (is (= (count @visited) (count (set @visited))))
        (is (every? #(not (contains? (second %) :third)) @visited))))))

(deftest invalid-distributions
  (let [args (input #{:unit} certain 96)]
    (is (= :invalid-q (:reason (situated/model (dissoc args :q)))))
    (is (= :invalid-domain (:reason (situated/model (assoc args :squares {nil {}})))))
    (doseq [row [{#{} 0.5 #{:unit} 0.5} {#{} 2 #{:unit} -1} {#{} 1/2} {#{:outside} 1}]]
      (is (= :invalid-q (:reason (situated/model (assoc args :q (constantly row)))))))
    (is (= :invalid-readers (:reason (situated/model (assoc-in args [:readers :fit :fits] 0.5)))))
    (is (= :invalid-start (:reason (situated/model (assoc args :sigma0 #{:outside})))))))
