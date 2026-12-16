(ns check-aligned-convergence
  (:require [clojure.edn :as edn]
            [clojure.set :as set]))

(def dispositions #{:preserve :build :retract :infrastructure :residual})
(def attribution-layers #{:lean :hazel :clojure :fixture :reduction})

(defn sha256 [path]
  (let [digest (java.security.MessageDigest/getInstance "SHA-256")]
    (with-open [in (java.io.FileInputStream. path)]
      (let [buf (byte-array 8192)]
        (loop []
          (let [n (.read in buf)]
            (when (pos? n)
              (.update digest buf 0 n)
              (recur))))))
    (format "%064x" (java.math.BigInteger. 1 (.digest digest)))))

(defn validate-transaction [t]
  (let [actual-add (set/difference (:after t) (:before t))
        actual-retract (set/difference (:before t) (:after t))]
    (vec
     (concat
      (when-not (= (:after t) (:desired t)) [{:clause :closure/after-equals-desired}])
      (when-not (= actual-add (:change/add t)) [{:clause :change/add-exact}])
      (when-not (= actual-retract (:change/retract t)) [{:clause :change/retract-exact}])
      (for [x (get-in t [:tests :positive]) :when (not (:pass? x))]
        {:clause :tests/positive :id (:id x)})
      (for [x (get-in t [:tests :falsifiers]) :when (not (:caught? x))]
        {:clause :tests/falsifier :id (:id x)})
      (for [x (:disagreements t)
            :when (not (contains? attribution-layers (:attributed-to x)))]
        {:clause :disagreement/attributed :id (:id x)})
      (when-not (every? #(seq (get-in t [:authority-pins %])) [:lean :hazel])
        [{:clause :authority/pins}])
      (when-not (seq (:rollback-commit t)) [{:clause :rollback/commit}])
      (when-not (every? #(seq (get-in t [:cascade-live %])) [:holder-id :event-id])
        [{:clause :cascade-live/identity}])))))

(defn validate-prep [denominator surface fixtures]
  (let [fixture-map (into {} (map (juxt :fixture/id identity) (:fixtures fixtures)))
        conforming (validate-transaction (:conforming fixture-map))
        missing (validate-transaction (:missing-addition fixture-map))
        surplus (validate-transaction (:unretracted-surplus fixture-map))
        base (:extends denominator)
        denominator-errors
        (vec (when-not (= (:sha256 base) (sha256 (:path base)))
               [{:clause :denominator/base-digest}]))
        surface-errors
        (vec (concat
              (when-not (= :incomplete (get-in surface [:coverage :status]))
                [{:clause :surface/honest-incomplete}])
              (for [s (:surfaces surface)
                    :when (not (contains? dispositions (:disposition s)))]
                {:clause :surface/disposition :id (:surface/id s)})))]
    {:contract-valid? (and (= :wm.aligned-build/denominator-v2 (:schema/id denominator))
                           (empty? denominator-errors)
                           (empty? surface-errors)
                           (empty? conforming)
                           (some #(= :closure/after-equals-desired (:clause %)) missing)
                           (some #(= :closure/after-equals-desired (:clause %)) surplus))
     :autorunner-greenlight false
     :real-residuals (mapv :residual/id (:residuals denominator))
     :denominator-errors denominator-errors
     :surface-errors surface-errors
     :fixture-results {:conforming conforming
                       :missing-addition missing
                       :unretracted-surplus surplus}}))

(defn -main [& [denominator-path surface-path fixtures-path]]
  (when-not (and denominator-path surface-path fixtures-path)
    (throw (ex-info "usage: bb check_aligned_convergence.clj DENOMINATOR SURFACE FIXTURES" {})))
  (let [read-edn #(edn/read-string (slurp %))
        report (validate-prep (read-edn denominator-path)
                              (read-edn surface-path)
                              (read-edn fixtures-path))]
    (prn report)
    (when-not (:contract-valid? report) (System/exit 1))))

(apply -main *command-line-args*)
