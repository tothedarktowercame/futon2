(ns check-aligned-build-witnesses
  (:require [clojure.edn :as edn]
            [clojure.set :as set]))

(def standings #{:breadcrumb :candidate :accepted})
(def ports #{:producer :validator :positive :falsifiers :receipt})

(defn refs-of [w]
  (set (concat (when-let [r (:obligation/ref w)] [r]) (:obligation/refs w))))

(defn duplicates [xs]
  (->> xs frequencies (keep (fn [[x n]] (when (> n 1) x))) set))

(defn validate [manifest wm]
  (let [obs (:obligations manifest)
        obligation-ids (set (map :obligation/id obs))
        ws (:witnesses wm)
        accepted-by-obligation
        (group-by first
                  (for [w ws :when (= :accepted (:standing w)) r (refs-of w)] [r w]))
        violations
        (concat
         (when-not (= :wm.aligned-build/witness-map-v1 (:schema/id wm))
           [{:clause :schema/id}])
         (for [id (duplicates (map :witness/id ws))]
           {:clause :witness/unique :id id})
         (for [w ws r (refs-of w) :when (not (contains? obligation-ids r))]
           {:clause :witness/obligation-exists :id (:witness/id w) :obligation/ref r})
         (for [w ws :when (empty? (refs-of w))]
           {:clause :witness/obligation-required :id (:witness/id w)})
         (for [w ws :when (not (contains? standings (:standing w)))]
           {:clause :witness/standing :id (:witness/id w)})
         (for [w ws :when (= :accepted (:standing w))
               :let [missing (set/difference ports (set (keys (:ports w))))]
               :when (seq missing)]
           {:clause :accepted/ports :id (:witness/id w) :missing missing})
         (for [w ws :when (and (= :accepted (:standing w)) (seq (:missing w)))]
           {:clause :accepted/no-missing-work :id (:witness/id w) :missing (:missing w)})
         (for [o obs :when (= :discharged (:state o))
               :when (empty? (get accepted-by-obligation (:obligation/id o)))]
           {:clause :discharged/accepted-witness :id (:obligation/id o)}))]
    {:valid? (empty? violations)
     :counts {:witnesses (count ws)
              :standings (frequencies (map :standing ws))
              :phases (frequencies (map :phase ws))
              :obligations-with-witnesses (count (set (mapcat refs-of ws)))}
     :violations (vec violations)}))

(defn assert-invalid! [label manifest wm clause]
  (let [r (validate manifest wm)]
    (assert (not (:valid? r)) label)
    (assert (some #(= clause (:clause %)) (:violations r)) label)))

(defn self-test! [manifest wm]
  (assert (:valid? (validate manifest wm)))
  (assert-invalid! "duplicate witness" manifest
                   (update wm :witnesses conj (first (:witnesses wm))) :witness/unique)
  (assert-invalid! "unknown obligation" manifest
                   (assoc-in wm [:witnesses 0 :obligation/ref] :missing/id) :witness/obligation-exists)
  (assert-invalid! "incomplete accepted witness" manifest
                   (assoc-in wm [:witnesses 6 :standing] :accepted) :accepted/ports)
  (assert-invalid! "accepted witness with declared missing work" manifest
                   (assoc-in wm [:witnesses 8 :standing] :accepted) :accepted/no-missing-work)
  (let [target (get-in manifest [:obligations 0 :obligation/id])
        wm' (update wm :witnesses
                    (fn [ws]
                      (vec (remove #(and (= :accepted (:standing %))
                                         (contains? (refs-of %) target)) ws))))]
    (assert-invalid! "discharged without accepted witness" manifest wm'
                     :discharged/accepted-witness))
  true)

(defn hazel [report]
  (let [s (:standings (:counts report))]
    (str "let schema_valid = " (:valid? report) " in\n"
         "let witness_count = " (:witnesses (:counts report)) " in\n"
         "let breadcrumb_count = " (get s :breadcrumb 0) " in\n"
         "let candidate_count = " (get s :candidate 0) " in\n"
         "let accepted_count = " (get s :accepted 0) " in\n"
         "let obligations_with_witnesses = " (:obligations-with-witnesses (:counts report)) " in\n"
         "let implementation_discharge_started = accepted_count > 0 in\n"
         "(schema_valid, witness_count, breadcrumb_count, candidate_count, accepted_count, obligations_with_witnesses, implementation_discharge_started)\n")))

(defn -main [& [manifest-path witness-path hazel-path]]
  (when-not (and manifest-path witness-path)
    (throw (ex-info "usage: bb check_aligned_build_witnesses.clj MANIFEST WITNESS-MAP" {})))
  (let [manifest (edn/read-string (slurp manifest-path))
        wm (edn/read-string (slurp witness-path))
        report (validate manifest wm)]
    (self-test! manifest wm)
    (when hazel-path (spit hazel-path (hazel report)))
    (prn report)
    (when-not (:valid? report) (System/exit 1))))

(apply -main *command-line-args*)
