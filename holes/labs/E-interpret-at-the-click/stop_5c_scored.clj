(require '[futon2.aif.cascade-coapply-g :as coapply-g]
         '[futon2.aif.cascade-shape-g :as shape-g]
         '[clojure.pprint :as pp])
(def target "E-final-plop-before-next-click")
(def prior [1 1])
(def certain [999 1])
(def squares
  [[[:sq :read-first] #{:formal-reading-source-done} #{} #{:inventory-observed :w1-closed} prior]
   [[:sq :grain] #{:fitted-bridge-done :canonical-score-certificate-done} #{} #{:same-grain :w2-closed :w3-closed} prior]
   [[:sq :replacement] #{:reading-path-done :replacement-validated :inventory-observed :old-path-removed} #{} #{:safe-to-delete :w4-closed :w5-closed} prior]
   [[:sq :falsifier] #{:runtime-witnesses-done :same-grain :fixture-ran} #{} #{:wrong-implementation-ruled-out :w6-closed} prior]])
(def work
  [[[:work :formal-reading-source] #{} #{} #{:formal-reading-source-done} prior]
   [[:work :fitted-bridge] #{} #{} #{:fitted-bridge-done} prior]
   [[:work :canonical-score-certificate] #{} #{} #{:canonical-score-certificate-done} prior]
   [[:work :reading-path] #{} #{} #{:reading-path-done} prior]
   [[:work :remove-old-path] #{} #{} #{:old-path-removed} prior]
   [[:work :runtime-witnesses] #{} #{} #{:runtime-witnesses-done} prior]])
(def observations
  [[[:observe :inventory] #{} #{} #{:inventory-observed} prior]
   [[:observe :replacement-validation] #{:reading-path-done} #{} #{:replacement-validated} prior]
   [[:observe :run-fixture] #{} #{} #{:fixture-ran} prior]])
(def plans {:target-own work
            :squares-suggested (into (vec work) observations)})
(defn q [xs] (into #{} (map (fn [x] [target x])) xs))
(defn candidate [id units]
  {:kind :cascade-candidate :id id :target target
   :precedence {:co-apply {:units (mapv first units) :descent []
                           :patterns (into {} (for [[u n a m [s f]] units]
                                                [u {:id u :pattern-id (str u) :target target
                                                    :guard {:status :interpreted :operator :and
                                                            :clauses [{:status :interpreted :present (q n) :absent (q a)}]}
                                                    :produces (q m) :theta (/ s (+ s f))
                                                    :transition {:status :interpreted :operator :union :produces (q m)}}]))}}})
(def all-wants (q (map #(keyword (str "w" % "-closed")) (range 1 7))))
(def horizon 5)
(def candidates (mapv (fn [[id ws]] (candidate id (into (vec ws) squares))) plans))
(def counts (into {} (for [[id ws] plans] [id (into {} (for [[u _ _ _ c] (into (vec ws) squares)] [u c]))])))
(def universe (into #{} (mapcat (fn [c] (mapcat :produces (vals (get-in c [:precedence :co-apply :patterns]))))) candidates))
(def models (into {} (for [c candidates] [(:id c) (shape-g/class-emission-model target universe all-wants horizon :focused {:status :synthetic :source "stop-5c bare priors"})])))
(def result (coapply-g/compare-at-horizon {:cascade-belief {#{} 1}} candidates
                                          {:horizon-steps horizon :pattern-counts counts :observation-model-of models
                                           :prediction-context {:occurrence-id "stop-5c" :tau horizon}}))
(def out {:schema :wm/scored-plans-stop-5c-v0 :horizon horizon :scope "cut to wants 1-6 after full ten-want scoring was computationally intractable"
          :chance-basis {:all-untried prior :note "No stood/refuted record exists for these target-specific units; bare Beta(1,1) prior used and named."}
          :plans (if (vector? result)
                   (mapv (fn [r] (let [belief (get-in r [:prediction :belief]) t (get-in r [:certificate :g-terms])]
                                   {:plan (:cascade-id r) :rank (:rank r) :G (:G-cascade r)
                                    :chance-all-wants-closed (double (reduce + (for [[st p] belief :when (every? st all-wants)] p)))
                                    :want-term (:want-term t) :ambiguity (:ambiguity t)
                                    :expected-information-gain (double (:expected-information-gain t))})) result)
                   result)})
(spit (first *command-line-args*) (with-out-str (pp/pprint out)))
(pp/pprint out)
