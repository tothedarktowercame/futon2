;; Apply a reading (a proposed row from a RD-*.edn report) to the checklist.
;;
;;   clojure -M scripts/wm_apply_reading.clj ROW-ID READING.edn [--todo "text"]... [--keep-clojure]
;;
;; Replaces the row's :lean pointers with the reading's (and its :clojure
;; pointers unless --keep-clojure), computes each pointer's unit hash from the
;; named unit as it is now, and rewrites the checklist. A pointer that does not
;; resolve stops the run: nothing is written.
(require '[clojure.edn :as edn]
         '[clojure.pprint :as pp]
         '[clojure.string :as str]
         '[futon2.align.lean-declaration-pointer :as decl]
         '[futon2.align.module-pointer :as module]
         '[futon2.align.var-pointer :as var-pointer])

(def checklist-path "holes/labs/wm-contract/wm-r-checklist.edn")
(def roots {"mathlib4" "/home/joe/code/mathlib4" "futon2" "/home/joe/code/futon2"
            "futon3c" "/home/joe/code/futon3c"})

(defn- found-hash [result]
  (or (:found result) (:found-sha256 result) (:unit-sha256 result)))

(defn- pin-lean [p]
  (let [args {:repo-root (roots (:repo p)) :module (:module p)
              :declaration (:declaration p) :unit-sha256 "unset"}
        r (if (:declaration p) (decl/resolve-declaration args) (module/resolve-module args))]
    (when (#{:missing :ambiguous} (:status r))
      (throw (ex-info "Lean pointer does not resolve" {:pointer p :result (dissoc r :source)})))
    (assoc p :unit-sha256 (found-hash r))))

(defn- pin-clojure [p]
  (let [r (var-pointer/resolve-var {:repo-root (roots (:repo p)) :ns (:ns p) :var (:var p)
                                    :unit-sha256 "unset"})]
    (if (#{:missing :ambiguous} (:status r))
      (dissoc p :unit-sha256)
      (assoc p :unit-sha256 (found-hash r)))))

(let [[row-id reading-path & more] *command-line-args*
      todos (->> (partition-all 2 1 more) (keep (fn [[a b]] (when (= a "--todo") b))))
      keep-clojure? (some #{"--keep-clojure"} more)
      reading (edn/read-string (slurp reading-path))
      checklist (edn/read-string (slurp checklist-path))
      id (keyword "wm-r" row-id)
      hit? (some #(= id (:id %)) (:rows checklist))
      _ (when-not hit? (throw (ex-info "no such row" {:id id})))
      lean (mapv pin-lean (:lean reading))
      clj (when-not keep-clojure? (mapv pin-clojure (:clojure reading)))
      rows (mapv (fn [row]
                   (if (= id (:id row))
                     (cond-> (assoc row :lean lean)
                       clj (assoc :clojure clj)
                       (seq todos) (assoc :todo (vec todos)))
                     row))
                 (:rows checklist))]
  (spit checklist-path (with-out-str (pp/pprint (assoc checklist :rows rows))))
  (println "applied" (str id) "lean" (count lean) "clojure" (if clj (count clj) "kept")))
(shutdown-agents)
