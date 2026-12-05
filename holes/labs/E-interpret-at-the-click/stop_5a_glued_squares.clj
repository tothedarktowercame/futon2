;; Stop 5a (claude-27, 2026-12-05, by hand): four recruited patterns and one
;; open row of M-typed-memories, each written as a small open causal theory
;; whose mechanism is the pattern's BECAUSE read for this mission, glued with
;; futon3c.diagramprover.causal.open-theory. Run in its own process:
;;   cd ~/code/futon3c && clojure -M <this file> <out.edn>
(require '[futon3c.diagramprover.causal.open-theory :as ot]
         '[futon3c.diagramprover.causal.scm :as scm]
         '[clojure.pprint :as pp]
         '[clojure.set :as set])

(def squares
  [{:id :declared-skeleton
    :pattern "cascades/declared-skeleton"
    :because "Declaration is what makes an edge witnessable, versionable, and refusable"
    :here "No star has been declared, so there is nothing for memories to be attached to and no arc to measure."
    :mechanisms {"edges-witnessable" "star-declared"}
    :inputs ["star-declared"]
    :interface [:edges-witnessable]}
   {:id :name-a-reusable-artifact
    :pattern "memory/name-a-reusable-artifact"
    :because "A memory that NAMES a reusable artifact converts, at the moment of use, into a mechanical dependency"
    :here "Attach the eight memories to the star as edges; hand the star to the ratchet by its id."
    :mechanisms {"attached-by-id" "edges-witnessable and memories-attached"
                 "use-leaves-trace" "attached-by-id and handoff-by-id"}
    :inputs ["memories-attached" "handoff-by-id"]
    :interface [:edges-witnessable :attached-by-id :use-leaves-trace :handoff-by-id]}
   {:id :local-gain-persistence
    :pattern "futon-theory/local-gain-persistence"
    :because "If capabilities exist but aren't captured, the product is ephemeral."
    :here "The technique the memories add up to persists only if the filled star is promoted and that use is traceable."
    :mechanisms {"promoted" "basin-crosses-bar and handoff-by-id"
                 "gain-persistent" "promoted and use-leaves-trace"}
    :inputs ["basin-crosses-bar"]
    :interface [:handoff-by-id :use-leaves-trace :promoted]}
   {:id :fill-forward-not-sweep
    :pattern "test-registry/fill-forward-not-sweep"
    :because "An entry nobody brought is either recomputable on demand or unattested"
    :here "Attaching the eight catalogued memories after the fact would make time-to-fill a figure nobody brought."
    :mechanisms {"fill-attested" "not retroactive-attachment"
                 "time-to-fill-measures-fill" "fill-attested and promoted"}
    :inputs ["retroactive-attachment"]
    :interface [:promoted :time-to-fill-measures-fill]}
   {:id :mission-row-P4
    :pattern nil
    :because nil
    :here "- [ ] P4 records a real declare -> record -> attach -> fill -> promote arc and its measured time-to-fill. (mission row 89)"
    :mechanisms {"arc-recorded" "attached-by-id and promoted"
                 "p4-closed" "arc-recorded and time-to-fill-measures-fill"}
    :inputs []
    :interface [:attached-by-id :promoted :time-to-fill-measures-fill]}])

(defn theory [{:keys [id mechanisms inputs interface]}]
  (ot/theory id mechanisms :inputs inputs :interface interface))

(def theories (mapv theory squares))
(def glued (ot/glue theories))
(assert (:glued? glued) (pr-str glued))
(def model (scm/validate (:dag glued)))
(def owners (:owners glued))

;; 1. What each applied square needs and makes (the applied pattern's tokens).
(def applied
  (vec (for [t theories
             :let [makes (set (keys (:mechanisms t)))
                   reads (set (map :from (:arrows t)))]]
         {:square (:id t)
          :needs (into (sorted-set) (set/difference reads makes))
          :makes (into (sorted-set) makes)})))

;; 2. The order between squares that the sharing gives.
(def order-edges
  (vec (distinct (for [a applied, n (:needs a)
                       :let [from (owners n)] :when (and from (not= from (:square a)))]
                   {:from from :to (:square a) :on n}))))

;; 3. Worlds: an assignment of the things done (the glued model's inputs).
(defn world [m] (scm/evaluate model (merge (zipmap (:exogenous model) (repeat false)) m)))
(def plan-as-written {:star-declared true :memories-attached true :handoff-by-id true
                      :basin-crosses-bar true :retroactive-attachment true})
(def plan-adjusted (assoc plan-as-written :retroactive-attachment false))
(def handoff-by-prose (assoc plan-adjusted :handoff-by-id false))

;; 4. In the adjusted plan: the path from what is done to the row closing,
;; with the square whose mechanism carries each step.
(defn parents [v] (sort (map :from (filter #(= v (:to %)) (get-in glued [:dag :arrows])))))
(defn trace [v]
  (if-let [o (owners v)]
    {:var v :by o :because (:because (first (filter #(= o (:id %)) squares)))
     :from (mapv trace (parents v))}
    {:var v :done-by-the-work true}))

;; 5. But-for: switch one thing off in the adjusted plan; does the row still close?
(def but-for-action
  (into (sorted-map) (for [a (keys plan-adjusted)]
                       [a (:p4-closed (world (update plan-adjusted a not)))])))
(def but-for-square
  (into (sorted-map)
        (for [s squares :when (:pattern s)
              :let [off (zipmap (map keyword (keys (:mechanisms s))) (repeat false))]]
          [(:id s) (:p4-closed (scm/evaluate model
                                             (merge (zipmap (:exogenous model) (repeat false)) plan-adjusted)
                                             off))])))

;; 6. Joins the gluing refuses.
(def refused
  {:two-makers (select-keys (ot/glue (conj theories (ot/theory :rival {"promoted" "rival-says-so"}
                                                              :interface [:promoted])))
                            [:glued? :reason :details])
   :undeclared (select-keys (ot/glue (conj theories (ot/theory :eager {"announced" "promoted"})))
                            [:glued? :reason :details])
   :cycle (select-keys (ot/glue (conj theories (ot/theory :loop {"handoff-by-id" "use-leaves-trace"}
                                                         :interface [:handoff-by-id :use-leaves-trace])))
                       [:glued? :reason])})

(def out
  {:schema :wm/glued-squares-example-v0 :stop "5a" :by "claude-27" :by-hand true
   :mission "M-typed-memories" :row 89
   :squares (mapv #(select-keys % [:id :pattern :because :here :mechanisms]) squares)
   :glued {:owners owners :inputs (:inputs glued)}
   :applied applied
   :order-edges order-edges
   :worlds {:plan-as-written (world plan-as-written)
            :plan-adjusted (world plan-adjusted)
            :handoff-by-prose (world handoff-by-prose)}
   :trace-of-p4-closed (trace :p4-closed)
   :but-for-action but-for-action
   :but-for-square but-for-square
   :refused-joins refused})
(spit (first *command-line-args*) (with-out-str (pp/pprint out)))
(pp/pprint (dissoc out :squares :trace-of-p4-closed))
