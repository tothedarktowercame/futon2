(ns check-aligned-build-manifest
  (:require [clojure.edn :as edn]
            [clojure.set :as set]))

(def expected-families
  #{:F-model :F-kinds :F-trial :F-stack :F-roster :F-record :F-operation})
(def states #{:discharged :reduced :residual :blocked})
(def residual-required
  #{:residual/id :obligation/ref :class :not-preserved :runtime-consequence
    :guard :evidence-needed :owner :reopen-when})
(def reduction-required #{:preserved :not-preserved :agreement-when})
(def runtime-gate-required #{:gate/id :state :claim :evidence})
(def runtime-gate-states #{:witnessed :missing})

(defn duplicates [xs]
  (->> xs frequencies (keep (fn [[x n]] (when (> n 1) x))) set))
(defn missing-keys [m ks] (set/difference ks (set (keys m))))

(defn validate [m]
  (let [obs (:obligations m)
        residuals (:residuals m)
        runtime-gates (:runtime-gates m)
        ids (map :obligation/id obs)
        id-set (set ids)
        residual-by-id (into {} (map (juxt :residual/id identity) residuals))
        violations
        (concat
         (when-not (= :wm.aligned-build/manifest-v1 (:schema/id m))
           [{:clause :schema/id}])
         (when-not (= expected-families (set (:families m)))
           [{:clause :families :actual (set (:families m))}])
         (for [id (duplicates ids)] {:clause :obligation/unique :id id})
         (for [o obs :when (not (contains? expected-families (:family o)))]
           {:clause :obligation/family :id (:obligation/id o)})
         (for [o obs :when (not (contains? states (:state o)))]
           {:clause :obligation/state :id (:obligation/id o)})
         (for [o obs, dep (:depends o), :when (not (contains? id-set dep))]
           {:clause :dependency/exists :id (:obligation/id o) :dependency dep})
         (for [o obs :when (some #{(:obligation/id o)} (:depends o))]
           {:clause :dependency/not-self :id (:obligation/id o)})
         (for [o obs :when (= :reduced (:state o))
               :let [missing (missing-keys (:reduction o) reduction-required)]
               :when (seq missing)]
           {:clause :reduced/declaration :id (:obligation/id o) :missing missing})
         (for [o obs :when (= :residual (:state o))
               :let [r (get residual-by-id (:residual/ref o))]
               :when (or (nil? r)
                         (not= (:obligation/id o) (:obligation/ref r))
                         (seq (missing-keys r residual-required)))]
           {:clause :residual/declaration :id (:obligation/id o) :ref (:residual/ref o)})
         (for [r residuals :when (not (contains? id-set (:obligation/ref r)))]
           {:clause :residual/obligation-exists :id (:residual/id r)})
         (for [r residuals
               :let [o (first (filter #(= (:obligation/id %) (:obligation/ref r)) obs))]
               :when (and o (not= :residual (:state o)))]
           {:clause :residual/state :id (:residual/id r)})
         (when-not (seq runtime-gates)
           [{:clause :runtime-gates/present}])
         (for [id (duplicates (map :gate/id runtime-gates))]
           {:clause :runtime-gate/unique :id id})
         (for [g runtime-gates
               :let [missing (missing-keys g runtime-gate-required)]
               :when (seq missing)]
           {:clause :runtime-gate/declaration :id (:gate/id g) :missing missing})
         (for [g runtime-gates :when (not (contains? runtime-gate-states (:state g)))]
           {:clause :runtime-gate/state :id (:gate/id g) :state (:state g)}))
        runtime-ready? (and (seq runtime-gates)
                            (every? #(= :witnessed (:state %)) runtime-gates))]
    {:valid? (empty? violations)
     :greenlight? (and (empty? violations)
                       (not-any? #(= :blocked (:state %)) obs)
                       runtime-ready?)
     :runtime-ready? runtime-ready?
     :counts {:obligations (count obs)
              :families (frequencies (map :family obs))
              :states (frequencies (map :state obs))
              :runtime-gates (frequencies (map :state runtime-gates))}
     :violations (vec violations)}))

(defn assert-invalid! [label m clause]
  (let [r (validate m)]
    (assert (not (:valid? r)) label)
    (assert (some #(= clause (:clause %)) (:violations r)) label)))

(defn self-test! [m]
  (assert (:valid? (validate m)))
  (assert-invalid! "missing family"
                   (update m :families #(vec (remove #{:F-stack} %))) :families)
  (assert-invalid! "duplicate id"
                   (update m :obligations conj (first (:obligations m))) :obligation/unique)
  (assert-invalid! "bad dependency"
                   (assoc-in m [:obligations 0 :depends] [:missing/id]) :dependency/exists)
  (assert-invalid! "unguarded residual"
                   (update-in m [:residuals 0] dissoc :guard) :residual/declaration)
  (let [rid (:obligation/ref (first (:residuals m)))
        i (first (keep-indexed #(when (= rid (:obligation/id %2)) %1) (:obligations m)))]
    (assert-invalid! "residual hidden as blocked"
                     (assoc-in m [:obligations i :state] :blocked) :residual/state))
  (assert-invalid! "runtime gates absent"
                   (dissoc m :runtime-gates) :runtime-gates/present)
  (assert-invalid! "runtime gate declaration incomplete"
                   (update-in m [:runtime-gates 0] dissoc :evidence)
                   :runtime-gate/declaration)
  (let [all-witnessed (update m :runtime-gates
                              #(mapv (fn [g] (assoc g :state :witnessed)) %))]
    (assert (:greenlight? (validate all-witnessed)))
    (assert (not (:greenlight? (validate m)))))
  true)

(defn hazel [report]
  (let [state (:states (:counts report))
        runtime (:runtime-gates (:counts report))]
    (str "let schema_valid = " (:valid? report) " in\n"
         "let expected_family_count = 7 in\n"
         "let represented_family_count = " (count (:families (:counts report))) " in\n"
         "let obligation_count = " (:obligations (:counts report)) " in\n"
         "let discharged_count = " (get state :discharged 0) " in\n"
         "let reduced_count = " (get state :reduced 0) " in\n"
         "let residual_count = " (get state :residual 0) " in\n"
         "let blocked_count = " (get state :blocked 0) " in\n"
         "let runtime_witnessed_count = " (get runtime :witnessed 0) " in\n"
         "let runtime_missing_count = " (get runtime :missing 0) " in\n"
         "let partition_count = discharged_count + reduced_count + residual_count + blocked_count in\n"
         "let denominator_accounted = partition_count == obligation_count in\n"
         "let runtime_ready = runtime_missing_count == 0 && runtime_witnessed_count > 0 in\n"
         "let greenlight = schema_valid && represented_family_count == expected_family_count && denominator_accounted && blocked_count == 0 && runtime_ready in\n"
         "(schema_valid, represented_family_count, obligation_count, discharged_count, reduced_count, residual_count, blocked_count, runtime_witnessed_count, runtime_missing_count, denominator_accounted, runtime_ready, greenlight)\n")))

(defn -main [& [manifest-path hazel-path]]
  (when-not manifest-path
    (throw (ex-info "usage: bb check_aligned_build_manifest.clj MANIFEST [HAZEL-OUT]" {})))
  (let [m (edn/read-string (slurp manifest-path))
        report (validate m)]
    (self-test! m)
    (when hazel-path (spit hazel-path (hazel report)))
    (prn report)
    (when-not (:valid? report) (System/exit 1))))

(apply -main *command-line-args*)
