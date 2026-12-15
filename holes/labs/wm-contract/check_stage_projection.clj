(ns check-stage-projection
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.set :as set])
  (:import [java.security MessageDigest]
           [java.math BigInteger]))

(defn sha256-file [path]
  (let [digest (MessageDigest/getInstance "SHA-256")]
    (with-open [in (io/input-stream path)]
      (let [buf (byte-array 65536)]
        (loop []
          (let [n (.read in buf)]
            (when (pos? n) (.update digest buf 0 n) (recur))))))
    (format "%064x" (BigInteger. 1 (.digest digest)))))

(defn inverse-map [spec]
  (into {} (for [[station stages] (:mapped spec), stage stages] [stage station])))

(defn project [spec stage]
  (cond
    (some #{stage} (:outside-trial spec)) {:refusal :stage/outside-trial}
    (contains? (inverse-map spec) stage) {:status :mapped :runtime-stage stage
                                          :task-station ((inverse-map spec) stage)}
    :else {:refusal :stage/unmapped}))

(defn check-structure [spec]
  (let [groups (concat (vals (:mapped spec)) [(:outside-trial spec)])
        flat (mapcat identity groups)]
    {:count-ok? (= (:inventory/count spec) (count flat))
     :unique? (= (count flat) (count (set flat)))
     :stations-ok? (= (set (keys (:mapped spec)))
                      (disj (set (:task-stations spec)) :no-jam))}))

(defn run-real [root spec c]
  (let [path (io/file root (:path c))
        hash (when (.isFile path) (sha256-file path))
        record (when (= hash (:sha256 c)) (edn/read-string (slurp path)))
        stage (get-in record [:failure :stage])
        actual (when record (project spec stage))
        expected (:expect c)]
    {:id (:id c) :passes? (and (= (:sha256 c) hash)
                                (= (:runtime-stage expected) stage)
                                (= (:task-station expected) (:task-station actual)))
     :hash hash :stage stage :actual actual}))

(defn run-synthetic [spec c]
  (let [actual (project spec (:runtime-stage c))]
    {:id (:id c) :passes? (= (:expect c) actual) :actual actual}))

(defn hazel [structure cases]
  (let [real (filter #(= "real" (namespace (:id %))) cases)
        false-cases (filter #(= "false" (namespace (:id %))) cases)]
    (str "let inventory_count = " (:inventory/count structure) " in\n"
         "let inventory_count_ok = " (:count-ok? structure) " in\n"
         "let inventory_unique = " (:unique? structure) " in\n"
         "let stations_covered = " (:stations-ok? structure) " in\n"
         "let real_case_count = " (count real) " in\n"
         "let real_cases_pass = " (every? :passes? real) " in\n"
         "let falsifier_count = " (count false-cases) " in\n"
         "let falsifiers_caught = " (every? :passes? false-cases) " in\n"
         "let projection_contract_passes = inventory_count_ok && inventory_unique && stations_covered && real_cases_pass && falsifiers_caught in\n"
         "(inventory_count, inventory_count_ok, inventory_unique, stations_covered, real_case_count, real_cases_pass, falsifier_count, falsifiers_caught, projection_contract_passes)\n")))

(defn -main [& [spec-path root hazel-path]]
  (when-not (and spec-path root)
    (throw (ex-info "usage: bb check_stage_projection.clj SPEC REPO-ROOT [HAZEL-OUT]" {})))
  (let [spec (edn/read-string (slurp spec-path))
        structure (merge spec (check-structure spec))
        cases (vec (concat (map #(run-real root spec %) (:real-cases spec))
                           (map #(run-synthetic spec %) (:synthetic-cases spec))))
        valid? (and (:count-ok? structure) (:unique? structure)
                    (:stations-ok? structure) (every? :passes? cases))]
    (when hazel-path (spit hazel-path (hazel structure cases)))
    (prn {:valid? valid? :structure (select-keys structure [:inventory/count :count-ok? :unique? :stations-ok?])
          :cases cases})
    (when-not valid? (System/exit 1))))

(apply -main *command-line-args*)
