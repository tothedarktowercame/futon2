(ns check-runtime-boundaries
  (:require [clojure.edn :as edn]
            [clojure.set :as set]))

(def sha256-pattern #"[0-9a-f]{64}")
(def required-report-sections #{:station :cause :needed-outside :paths})
(def stage->station {:selection :selection
                     :occurrence-square-authoring :authoring
                     :reviewer-dispatch :review})

(defn pin? [x]
  (and (map? x) (string? (:path x)) (not-empty (:path x))
       (string? (:sha256 x)) (re-matches sha256-pattern (:sha256 x))))

(defn finite-nonnegative? [x]
  (and (number? x) (Double/isFinite (double x)) (not (neg? x))))

(defn validate [{:keys [lower incident installation]}]
  (let [violations
        (vec
         (concat
          (when-not (= :wm/lower-producer-receipt-v1 (:schema/id lower))
            [{:clause :lower/schema}])
          (when-not (and (pin? (:model-pin lower)) (pin? (:record-pin lower)))
            [{:clause :lower/source-pins}])
          (when-not (pin? (:checker-receipt-pin lower))
            [{:clause :lower/checker-receipt}])
          (when-not (and (= (count (:outcomes lower)) (count (:vector lower)))
                         (every? finite-nonnegative? (:vector lower)))
            [{:clause :lower/vector}])
          (when (and (false? (:received? lower))
                     (some #(not= 0 %) (:vector lower)))
            [{:clause :lower/masked-zero}])
          (when-not (and (= :smoothed-at-stop (get-in lower [:estimate :kind]))
                         (nat-int? (get-in lower [:estimate :stop]))
                         (pos? (get-in lower [:estimate :temperature] 0)))
            [{:clause :lower/stopped-estimate}])

          (when-not (= :wm/incident-report-receipt-v1 (:schema/id incident))
            [{:clause :incident/schema}])
          (when-not (and (pin? (:report-pin incident))
                         (pin? (:source-record-pin incident)))
            [{:clause :incident/pins}])
          (when-not (= (:task-station incident)
                       (stage->station (:runtime-stage incident)))
            [{:clause :incident/station-projection}])
          (when-not (set/subset? required-report-sections
                                 (set (:readable-sections incident)))
            [{:clause :incident/readable-sections}])

          (when-not (= :wm/adapter-installation-receipt-v1 (:schema/id installation))
            [{:clause :installation/schema}])
          (when-not (pin? (:code-pin installation))
            [{:clause :installation/code-pin}])
          (when-not (pin? (:test-receipt-pin installation))
            [{:clause :installation/test-receipt}])
          (when-not (= (:run/id installation)
                       (get-in installation [:consumption :run/id]))
            [{:clause :installation/run-identity}])
          (when-not (= (:output-digest installation)
                       (get-in installation [:consumption :observation-digest]))
            [{:clause :installation/output-identity}])
          (when-not (= 1 (get-in installation [:consumption :count]))
            [{:clause :installation/exactly-once}])))]
    {:valid? (empty? violations) :violations violations}))

(defn dissoc-in [m [k & ks]]
  (if ks (update m k dissoc-in ks) (dissoc m k)))

(defn apply-change [base [op path value]]
  (case op
    :assoc-in (assoc-in base path value)
    :dissoc-in (dissoc-in base path)
    base))

(defn run-case [base c]
  (let [actual (validate (apply-change base (:change c)))
        expected (:expect c)
        clause (:clause expected)]
    {:id (:id c)
     :passes? (boolean
               (and (= (:valid? expected) (:valid? actual))
                    (or (nil? clause)
                        (some #(= clause (:clause %)) (:violations actual)))))
     :expected expected :actual actual}))

(defn hazel [results]
  (let [positive (filter #(= "positive" (namespace (:id %))) results)
        false-cases (remove #(= "positive" (namespace (:id %))) results)]
    (str "let case_count = " (count results) " in\n"
         "let positive_count = " (count positive) " in\n"
         "let falsifier_count = " (count false-cases) " in\n"
         "let positive_passes = " (every? :passes? positive) " in\n"
         "let falsifiers_caught = " (every? :passes? false-cases) " in\n"
         "let lower_contract_inhabited = positive_passes in\n"
         "let incident_contract_inhabited = positive_passes in\n"
         "let installation_contract_inhabited = positive_passes in\n"
         "let runtime_boundaries_specified = positive_passes && falsifiers_caught in\n"
         "(case_count, positive_count, falsifier_count, positive_passes, falsifiers_caught, lower_contract_inhabited, incident_contract_inhabited, installation_contract_inhabited, runtime_boundaries_specified)\n")))

(defn -main [& [fixture-path hazel-path]]
  (when-not fixture-path
    (throw (ex-info "usage: bb check_runtime_boundaries.clj FIXTURES [HAZEL-OUT]" {})))
  (let [fixture (edn/read-string (slurp fixture-path))
        results (mapv #(run-case (:base fixture) %) (:cases fixture))
        valid? (every? :passes? results)]
    (when hazel-path (spit hazel-path (hazel results)))
    (prn {:valid? valid?
          :cases (mapv #(select-keys % [:id :passes? :expected]) results)
          :failures (vec (remove :passes? results))})
    (when-not valid? (System/exit 1))))

(apply -main *command-line-args*)
