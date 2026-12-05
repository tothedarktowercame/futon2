(require '[futon3c.diagramprover.causal.open-theory :as ot]
         '[clojure.pprint :as pp])

(def theories
  [(ot/theory :read-first {"inventory-observed" "formal-reading-source-done"
                           "w1-closed" "inventory-observed"}
              :interface [:inventory-observed])
   (ot/theory :grain {"same-grain" "fitted-bridge-done and canonical-score-certificate-done"
                      "w2-closed" "same-grain" "w3-closed" "same-grain"}
              :interface [:same-grain])
   (ot/theory :replacement-before-delete
              {"safe-to-delete" "reading-path-done and replacement-validated"
               "w4-closed" "safe-to-delete"
               "w5-closed" "safe-to-delete and old-path-removed"}
              :inputs [:inventory-observed]
              :interface [:inventory-observed])
   (ot/theory :falsifier
              {"wrong-implementation-ruled-out" "runtime-witnesses-done and same-grain"
               "w6-closed" "wrong-implementation-ruled-out and fixture-ran"}
              :interface [:same-grain :fixture-ran])
   (ot/theory :benefits-remain-factored
              {"w7-closed" "factored-benefits-done"
               "w8-closed" "admission-rulings-done"})
   (ot/theory :retry-boundary
              {"bounded-control-flow-witness" "retry-done and passing-failure-observed"
               "w9-closed" "bounded-control-flow-witness and fixture-ran"}
              :interface [:fixture-ran])
   (ot/theory :run-real {"fixture-ran" "breakpoint-fixture-done"
                         "w10-closed" "fixture-ran"}
              :interface [:fixture-ran])])

(def glued (ot/glue theories))
(def refusals
  {:undeclared (select-keys
                (ot/glue (conj theories (ot/theory :bad-reader {"uses-inventory" "inventory-observed"})))
                [:glued? :reason :details])
   :two-makers (select-keys
                (ot/glue (conj theories (ot/theory :rival {"fixture-ran" "rival-trigger"}
                                                    :interface [:fixture-ran])))
                [:glued? :reason :details])
   :cycle (select-keys
           (ot/glue [(ot/theory :cycle-a {"a" "b"} :interface [:a :b])
                     (ot/theory :cycle-b {"b" "a"} :interface [:a :b])])
           [:glued? :reason :details])})

(def order-edges
  [{:from :read-first :to :replacement-before-delete :on :inventory-observed}
   {:from :grain :to :falsifier :on :same-grain}
   {:from :run-real :to :falsifier :on :fixture-ran}
   {:from :run-real :to :retry-boundary :on :fixture-ran}])

(def out {:schema :wm/glued-squares-stop-5c-v0
          :sealed-squares-sha256 "2c9fd6a22f92fb86a26f1405eacbf1024f4b08ec2ce64016b08859fd9f19a07c"
          :glued (select-keys glued [:glued? :owners :inputs])
          :order-edges order-edges
          :refusals-on-the-way [{:attempt 1 :reason :undeclared-sharing
                                 :details {:fixture-ran [:falsifier]}
                                 :repair "declared fixture-ran at falsifier interface"}]
          :refusals refusals})
(spit (first *command-line-args*) (with-out-str (pp/pprint out)))
(pp/pprint out)
