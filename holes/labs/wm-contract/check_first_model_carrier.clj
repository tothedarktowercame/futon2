(ns check-first-model-carrier
  (:require [clojure.edn :as edn]))

(def kind-order
  [:lower/eased-tension :task/completion-station :task/relevance :task/ready-gain])
(def sha256-pattern #"[0-9a-f]{64}")

(defn pin-valid? [p]
  (and (map? p) (string? (:path p)) (not (empty? (:path p)))
       (string? (:sha256 p)) (boolean (re-matches sha256-pattern (:sha256 p)))))
(defn finite-nonnegative? [x]
  (and (number? x) (Double/isFinite (double x)) (not (neg? x))))
(defn point-index [v]
  (when (and (every? #(or (= 0 %) (= 1 %)) v) (= 1 (count (filter #{1} v))))
    (first (keep-indexed #(when (= 1 %2) %1) v))))
(defn kind-row [o id] (first (filter #(= id (:id %)) (:kinds o))))

(defn apply-change [o change]
  (let [[op a b] change]
    (case op
      :kind-order (assoc o :kind-order a)
      :kind-vector (update o :kinds
                           (fn [ks] (mapv #(if (= a (:id %)) (merge % b) %) ks)))
      :abstained-without-report (-> o (assoc :run/status :abstained)
                                    (update :incident dissoc :report-pin))
      :lower-pin (update o :kinds
                         (fn [ks] (mapv #(if (= :lower/eased-tension (:id %))
                                          (assoc % :source-pin a) %) ks)))
      o)))

(defn validate [model o]
  (let [outcomes (:outcomes model)
        rows (into {} (map (juxt :id identity) (:kinds o)))
        completion-row (rows :task/completion-station)
        relevance-row (rows :task/relevance)
        completion-i (point-index (:vector completion-row))
        relevance-i (point-index (:vector relevance-row))
        [completion station] (when completion-i
                               (get (:task/completion-station outcomes) completion-i))
        relevance (when relevance-i (get (:task/relevance outcomes) relevance-i))
        violations
        (concat
         (when-not (= :wm/kinds-observation-v1 (:schema o))
           [{:clause :carrier/schema}])
         (when-not (= kind-order (:kind-order o))
           [{:clause :carrier/kind-order}])
         (when-not (= kind-order (mapv :id (:kinds o)))
           [{:clause :carrier/kind-rows}])
         (for [{:keys [id vector]} (:kinds o)
               :when (not= (count vector) (count (get outcomes id)))]
           {:clause :carrier/dimension :kind id})
         (for [{:keys [id received? vector]} (:kinds o)
               :when (and (false? received?) (some #(not= 0 %) vector))]
           {:clause :masked/false-nonzero :kind id})
         (for [{:keys [id received? vector]} (:kinds o)
               :when (and received? (not-every? finite-nonnegative? vector))]
           {:clause :masked/nonnegative :kind id})
         (when-not (pin-valid? (:source-pin (rows :lower/eased-tension)))
           [{:clause :pin/sha256 :kind :lower/eased-tension}])
         (when (or (nil? completion-i) (nil? relevance-i))
           [{:clause :outcome/point-required}])
         (when (and (= completion :stopped) (= station :no-jam))
           [{:clause :outcome/stopped-no-jam}])
         (when (and (= completion :completed) (not= station :no-jam))
           [{:clause :outcome/completed-jam}])
         (when (and (= completion :stopped) (not= relevance :pending))
           [{:clause :outcome/stopped-relevance}])
         (when (and (= completion :completed) (= relevance :pending))
           [{:clause :outcome/completed-pending}])
         (when (and (#{:stopped :abstained} (:run/status o))
                    (not (map? (:incident o))))
           [{:clause :incident/required}])
         (when (and (= :abstained (:run/status o))
                    (not (pin-valid? (get-in o [:incident :report-pin]))))
           [{:clause :incident/report-required}]))]
    {:valid? (empty? violations) :violations (vec violations)
     :projection {:completion completion :station station :relevance relevance}}))

(defn run-case [fixture c]
  (let [base (get-in fixture [:base (:base c)])
        observation (if-let [change (:change c)] (apply-change base change) base)
        result (validate (:model fixture) observation)
        expected (:expect c)
        expected-clause (:clause expected)
        passes? (and (= (:valid? expected) (:valid? result))
                     (or (nil? expected-clause)
                         (some #(= expected-clause (:clause %)) (:violations result))))]
    {:id (:id c) :passes? passes? :expected expected :actual result}))

(defn hazel [results]
  (let [positives (filter #(= "positive" (namespace (:id %))) results)
        falsifiers (remove #(= "positive" (namespace (:id %))) results)]
    (str "let case_count = " (count results) " in\n"
         "let positive_count = " (count positives) " in\n"
         "let falsifier_count = " (count falsifiers) " in\n"
         "let positives_pass = " (every? :passes? positives) " in\n"
         "let falsifiers_caught = " (every? :passes? falsifiers) " in\n"
         "let carrier_contract_passes = positives_pass && falsifiers_caught in\n"
         "(case_count, positive_count, falsifier_count, positives_pass, falsifiers_caught, carrier_contract_passes)\n")))

(defn -main [& [fixture-path hazel-path]]
  (when-not fixture-path
    (throw (ex-info "usage: bb check_first_model_carrier.clj FIXTURES [HAZEL-OUT]" {})))
  (let [fixture (edn/read-string (slurp fixture-path))
        results (mapv #(run-case fixture %) (:cases fixture))]
    (when hazel-path (spit hazel-path (hazel results)))
    (prn {:valid? (every? :passes? results)
          :cases (mapv #(select-keys % [:id :passes? :expected]) results)
          :failures (vec (remove :passes? results))})
    (when-not (every? :passes? results) (System/exit 1))))

(apply -main *command-line-args*)
