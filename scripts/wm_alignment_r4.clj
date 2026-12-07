;; Same inputs, same number: one step of the cascade transition (R4), in Lean and in Clojure.
;;
;;   clojure -M scripts/wm_alignment_r4.clj          prints the table, exit 0 only if every row agrees
;;   clojure -M scripts/wm_alignment_r4.clj --edn    the same as data
;;
;; Lean: DarkTower.WarMachine.Proof2.CoApplicationAtMachine. Its fixture has two patterns p and q,
;; each succeeding with chance 4/5, each consuming nothing; p produces token a and forbids b,
;; q produces b and forbids a. `fixture_no_containment_edges` proves neither is above the other,
;; and `machineKernel_fixture_both` proves that from the empty state the chance of reaching
;; {a, b} is (4/5) * (4/5).
;; Clojure: futon2.aif.cascade-model-manifest/co-apply-kernel, which a click reaches through
;; compare-at-horizon -> rollout-evaluation (reading RD-R4, 2026-12-07).
;; Only the {a, b} mass is a value a Lean theorem states. The other three masses are printed with
;; the value independence gives, marked as not stated by a theorem. This is a check of the
;; transition step only: the row's Lean for the whole forward model differs from the click
;; (starting belief, where the success chances come from, and the outcome model).
(require '[clojure.pprint :as pp]
         '[futon2.aif.cascade-model-manifest :as manifest])

(def patterns
  {:p {:id :p
       :guard {:status :interpreted :operator :and :clauses [{:present #{} :absent #{:b}}]}
       :produces #{:a} :theta 4/5}
   :q {:id :q
       :guard {:status :interpreted :operator :and :clauses [{:present #{} :absent #{:a}}]}
       :produces #{:b} :theta 4/5}})

(def kernel (manifest/co-apply-kernel [:p :q] [] patterns #{}))

(def rows
  [{:state #{:a :b} :lean (* 4/5 4/5) :lean-source "machineKernel_fixture_both" :stated-by-theorem? true}
   {:state #{:a} :lean (* 4/5 1/5) :lean-source "ValueCheckInstances.coapplication_fixture_a" :stated-by-theorem? true}
   {:state #{:b} :lean (* 1/5 4/5) :lean-source "ValueCheckInstances.coapplication_fixture_b" :stated-by-theorem? true}
   {:state #{} :lean (* 1/5 1/5) :lean-source "ValueCheckInstances.coapplication_fixture_empty" :stated-by-theorem? true}])

(def checked (mapv #(assoc % :clojure (get kernel (:state %)) :agree? (= (:lean %) (get kernel (:state %)))) rows))
(def result {:quantity "chance of each next token state after one co-application step from the empty state"
             :lean "DarkTower.WarMachine.Proof2.CoApplicationAtMachine (fixturePat)"
             :clojure "futon2.aif.cascade-model-manifest/co-apply-kernel"
             :rows checked
             :total-mass (reduce + (vals kernel))
             :all-agree? (and (every? :agree? checked) (= 1 (reduce + (vals kernel))))})

(if (some #{"--edn"} *command-line-args*)
  (pp/pprint result)
  (do (doseq [{:keys [state lean clojure agree? lean-source]} checked]
        (println (format "%-12s Lean %-6s Clojure %-6s %s  (%s)" (pr-str state) lean clojure
                         (if agree? "agree" "DIFFER") lean-source)))
      (println "total mass" (:total-mass result))
      (println (if (:all-agree? result) "all agree" "DISAGREEMENT"))))
(shutdown-agents)
(System/exit (if (:all-agree? result) 0 1))
