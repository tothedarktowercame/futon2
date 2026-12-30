(ns futon2.aif.progress-read
  "Read candidate needs from a persisted run record."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]))

(defn- read-edn [path]
  (try
    (edn/read-string {:default tagged-literal} (slurp path))
    (catch Exception _ ::unreadable)))

(defn- candidate-needs [candidate target]
  (let [need-sets (map #(get-in % [:guard :needs] ::missing)
                       (get-in candidate [:id :precedence]))
        valid-set? #(and (set? %) (every? (fn [need]
                                            (and (vector? need)
                                                 (= 2 (count need))
                                                 (= target (first need))))
                                          %))]
    (if (and (sequential? (get-in candidate [:id :precedence]))
             (every? valid-set? need-sets))
      (into #{} (map second) (mapcat identity need-sets))
      {:absent :candidate-guard-needs-malformed})))

(defn- needs-for [run-record-dir click-id target]
  (let [path (io/file run-record-dir (str "tick-run-record-" click-id ".edn"))]
    (if-not (.isFile path)
      {:absent :run-record-missing}
      (let [record (read-edn path)
            chosen (when (map? record) (get-in record [:decision :chosen]))]
        (cond
          (= ::unreadable record) {:absent :run-record-unreadable}
          (or (nil? chosen) (= :absent (:status chosen)))
          {:absent :no-chosen-action}
          (not (contains? chosen :candidate))
          {:absent :no-candidate-on-run-record}
          ;; a want selection keeps no certificate; its needs are not read
          ;; here yet (shot 5, S1 part 2b)
          (= :want-selection (get-in record [:decision :g-term-decomposition :choice]))
          {:absent :want-selection-record-has-no-certificate}
          :else
          (let [candidate-id (:candidate chosen)
                candidate (first
                           (filter #(= candidate-id (get-in % [:id :id]))
                                   (get-in record [:decision :selection-certificate
                                                   :candidates])))]
            (if candidate
              (candidate-needs candidate target)
              {:absent :chosen-candidate-not-in-certificate})))))))
