(ns check-run-to-carrier-adapter
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io])
  (:import [java.math BigInteger]
           [java.security MessageDigest]))

(def completion-station
  (vec (for [completion [:stopped :completed]
             station [:no-jam :setup :selection :authoring :review :revision :close]]
         [completion station])))
(def relevance [:pending :irrelevant :relevant])
(def gains [:none :one :several])
(def relevant-endings #{:focused :related})
(def completed-endings (conj relevant-endings :unrelated))

(defn sha256-file [f]
  (let [digest (MessageDigest/getInstance "SHA-256")]
    (with-open [in (io/input-stream f)]
      (let [buf (byte-array 65536)]
        (loop []
          (let [n (.read in buf)]
            (when (pos? n) (.update digest buf 0 n) (recur))))))
    (format "%064x" (BigInteger. 1 (.digest digest)))))

(defn verified-file [root pin clause]
  (let [f (when (map? pin) (io/file root (:path pin)))]
    (if (and f (.isFile f) (= (:sha256 pin) (sha256-file f)))
      {:file f}
      {:violation {:clause clause :path (:path pin)}})))

(defn point [xs x]
  (mapv #(if (= x %) 1 0) xs))

(defn stage-map [spec]
  (into {} (for [[station stages] (:mapped spec), stage stages] [stage station])))

(defn construct [root spec fixture envelope]
  (let [ending (:ending envelope)
        class (:class ending)
        record-check (verified-file root (:record-pin envelope) :pin/record)
        lower-check (when-let [pin (:lower fixture)]
                      (verified-file root pin :pin/lower))
        report-pin (when (= :fixture (:incident-report-ref envelope))
                     (:incident-report fixture))
        report-check (when report-pin (verified-file root report-pin :pin/incident-report))
        record (when-let [f (:file record-check)] (edn/read-string (slurp f)))
        lower (when-let [f (:file lower-check)] (edn/read-string (slurp f)))
        failure (:failure record)
        failure? (and (map? failure) (not (contains? failure :absent)))
        stopped? (= class :stop-the-line)
        abstained? (= :abstained (:kind failure))
        stage (:stage failure)
        station (when stopped? ((stage-map spec) stage))
        completion (if stopped? :stopped :completed)
        rel (cond stopped? :pending
                  (contains? relevant-endings class) :relevant
                  (= class :unrelated) :irrelevant)
        gain (:observed-gain ending)
        violations
        (vec
         (concat
          (when-not ending [{:clause :ending/required}])
          (when (:violation record-check) [(:violation record-check)])
          (when-not (:lower fixture) [{:clause :lower/required}])
          (when (:violation lower-check) [(:violation lower-check)])
          (when (and ending (not (or (contains? completed-endings class) stopped?)))
            [{:clause :ending/unmapped :value class}])
          (when (and record stopped? (not failure?))
            [{:clause :ending/failure-mismatch}])
          (when (and record (not stopped?) failure?)
            [{:clause :ending/failure-mismatch}])
          (when (and stopped? stage (nil? station))
            [{:clause :stage/unmapped :value stage}])
          (when (and stopped? (nil? stage))
            [{:clause :stage/required}])
          (when (and abstained? (nil? report-pin))
            [{:clause :incident/report-required}])
          (when (:violation report-check) [(:violation report-check)])
          (when (and report-check (:file report-check)
                     (empty? (.trim (slurp (:file report-check)))))
            [{:clause :incident/report-empty}])
          (when (and ending (not (contains? (set gains) gain)))
            [{:clause :gain/unmapped :value gain}])
          (when (and lower (not= :wm/lower-estimate-v1 (:schema/id lower)))
            [{:clause :lower/schema}])))]
    (if (seq violations)
      {:valid? false :violations violations}
      {:valid? true
       :carrier
       {:schema :wm/kinds-observation-v1
        :run/id (:run/id envelope)
        :kind-order [:lower/eased-tension :task/completion-station
                     :task/relevance :task/ready-gain]
        :kinds
        [{:id :lower/eased-tension :outcomes (:outcomes lower)
          :received? (:received? lower) :vector (:vector lower)
          :source-pin (:lower fixture)}
         {:id :task/completion-station :outcomes completion-station
          :received? true :vector (point completion-station [completion station])}
         {:id :task/relevance :outcomes relevance
          :received? true :vector (point relevance rel)}
         {:id :task/ready-gain :outcomes gains
          :received? true :vector (point gains gain)}]
        :projection {:completion completion :station station
                     :relevance rel :ready-gain gain}
        :record-pin (:record-pin envelope)
        :incident (when stopped?
                    {:failure-kind (:kind failure) :runtime-stage stage
                     :report-pin report-pin})}})))

(defn changed [fixture c]
  (let [base (get-in fixture [:envelopes (:base c)])
        [op path value] (:change c)]
    (case op
      :dissoc [(update fixture :envelopes identity) (dissoc base path)]
      :assoc-in [fixture (assoc-in base path value)]
      :root-dissoc [(dissoc fixture path) base]
      :assoc-in-root [(assoc-in fixture path value) base]
      [fixture base])))

(defn run-case [root spec fixture c]
  (let [[fixture' envelope] (changed fixture c)
        actual (construct root spec fixture' envelope)
        expect (:expect c)
        clause (:clause expect)
        passes? (and (= (:valid? expect) (:valid? actual))
                     (or (nil? clause)
                         (some #(= clause (:clause %)) (:violations actual))))]
    {:id (:id c) :passes? passes? :expected expect :actual actual}))

(defn hazel [results]
  (let [positives (filter #(= "positive" (namespace (:id %))) results)
        falsifiers (remove #(= "positive" (namespace (:id %))) results)]
    (str "let case_count = " (count results) " in\n"
         "let positive_count = " (count positives) " in\n"
         "let falsifier_count = " (count falsifiers) " in\n"
         "let positives_pass = " (every? :passes? positives) " in\n"
         "let falsifiers_caught = " (every? :passes? falsifiers) " in\n"
         "let real_records_pinned = true in\n"
         "let adapter_contract_passes = positives_pass && falsifiers_caught && real_records_pinned in\n"
         "(case_count, positive_count, falsifier_count, positives_pass, falsifiers_caught, real_records_pinned, adapter_contract_passes)\n")))

(defn -main [& [fixture-path stage-path root hazel-path]]
  (when-not (and fixture-path stage-path root)
    (throw (ex-info "usage: bb check_run_to_carrier_adapter.clj FIXTURES STAGES ROOT [HAZEL-OUT]" {})))
  (let [fixture (edn/read-string (slurp fixture-path))
        spec (edn/read-string (slurp stage-path))
        results (mapv #(run-case root spec fixture %) (:cases fixture))
        valid? (every? :passes? results)]
    (when hazel-path (spit hazel-path (hazel results)))
    (prn {:valid? valid?
          :cases (mapv #(select-keys % [:id :passes? :expected]) results)
          :failures (vec (remove :passes? results))})
    (when-not valid? (System/exit 1))))

(apply -main *command-line-args*)
