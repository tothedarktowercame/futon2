;; Stop 5a.2 (claude-27, 2026-12-05, by hand): the stop-5a squares with a
;; chance on each mechanism, scored by the existing co-application scorer.
;;   cd ~/code/futon2 && clojure -M <this file> <out.edn>
(require '[futon2.aif.cascade-coapply-g :as coapply-g]
         '[futon2.aif.cascade-shape-g :as shape-g]
         '[clojure.pprint :as pp])
(def target "M-typed-memories")
(def strong [3 1]) (def moderate [1 1]) (def likely-done [9 1]) (def must-turn-out [1 1])
(def certain [999 1])
;; unit id, needs, must-be-absent, makes, counts [stood failed]
(def squares
  [[[:declared-skeleton :edges-witnessable] #{:star-declared} #{} #{:edges-witnessable} strong]
   [[:name-a-reusable-artifact :attached-by-id] #{:edges-witnessable :memories-attached} #{} #{:attached-by-id} strong]
   [[:name-a-reusable-artifact :use-leaves-trace] #{:attached-by-id :handoff-by-id} #{} #{:use-leaves-trace} strong]
   [[:local-gain-persistence :promoted] #{:basin-crosses-bar :handoff-by-id} #{} #{:promoted} moderate]
   [[:fill-forward-not-sweep :time-to-fill-measures-fill] #{:promoted} #{:retroactive-attachment} #{:time-to-fill-measures-fill} moderate]
   [[:mission-row-P4 :p4-closed] #{:attached-by-id :promoted :time-to-fill-measures-fill} #{} #{:p4-closed} certain]])
(def work-common
  [[[:work :declare-star] #{} #{} #{:star-declared} likely-done]
   [[:work :handoff-by-id] #{} #{} #{:handoff-by-id} likely-done]
   [[:work :basin-crosses-bar] #{} #{} #{:basin-crosses-bar} must-turn-out]])
(def plans
  {:plan-as-written (conj work-common [[:work :attach-the-eight-after-the-fact] #{} #{} #{:memories-attached :retroactive-attachment} likely-done])
   :plan-adjusted (conj work-common [[:work :attach-only-memories-written-after-declaring] #{} #{} #{:memories-attached} likely-done])
   :handoff-by-prose (-> (vec (remove #(= [:work :handoff-by-id] (first %)) work-common))
                         (conj [[:work :attach-only-memories-written-after-declaring] #{} #{} #{:memories-attached} likely-done]))})
(defn q [toks] (into #{} (map (fn [t] [target t])) toks))
(defn candidate [id units]
  {:kind :cascade-candidate :id id :target target
   :precedence {:co-apply
                {:units (mapv first units) :descent []
                 :patterns (into {} (for [[u needs absent makes [a b]] units]
                                      [u {:id u :pattern-id (str u) :target target
                                          :guard {:status :interpreted :operator :and
                                                  :clauses [{:status :interpreted :present (q needs) :absent (q absent)}]}
                                          :produces (q makes) :theta (/ a (+ a b))
                                          :transition {:status :interpreted :operator :union :produces (q makes)}}]))}}})
(def horizon (Long/parseLong (or (second *command-line-args*) "5")))
(def candidates (mapv (fn [[id work]] (candidate id (into (vec work) squares))) plans))
(def counts (into {} (for [[id work] plans] [id (into {} (for [[u _ _ _ c] (into (vec work) squares)] [u c]))])))
(def universe (into #{} (mapcat (fn [c] (mapcat :produces (vals (get-in c [:precedence :co-apply :patterns]))))) candidates))
(def models (into {} (for [c candidates]
                       [(:id c) (shape-g/class-emission-model target universe (q #{:p4-closed}) horizon :focused
                                                              {:status :synthetic :source "stop 5a.2 by hand"})])))
(def result (coapply-g/compare-at-horizon {:cascade-belief {#{} 1}} candidates
                                          {:horizon-steps horizon :pattern-counts counts
                                           :observation-model-of models
                                           :prediction-context {:occurrence-id "stop-5a.2" :tau horizon}}))
(def out
  (if (vector? result)
    (mapv (fn [r]
            (let [belief (get-in r [:prediction :belief])
                  terms (get-in r [:certificate :g-terms])]
              {:plan (:cascade-id r) :rank (:rank r) :G (:G-cascade r)
               :chance-row-closed-by-horizon
               (double (reduce + (for [[state p] belief
                                       :when (contains? state [target :p4-closed])] p)))
               :want-term (:want-term terms)
               :ambiguity (:ambiguity terms)
               :expected-information-gain (double (:expected-information-gain terms))
               :g-law (:g-law terms)}))
          result)
    result))
(spit (first *command-line-args*) (with-out-str (pp/pprint {:schema :wm/glued-squares-scored-v0 :stop "5a.2" :by "claude-27" :by-hand true :horizon horizon :counts-stood-failed {:strong strong :moderate moderate :likely-done likely-done :must-turn-out must-turn-out :certain certain} :plans out})))
(pp/pprint out)

