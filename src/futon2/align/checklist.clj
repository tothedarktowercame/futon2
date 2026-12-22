(ns futon2.align.checklist
  "Check rows of the per-R-node checklist. Each end of a row is a vector of
  named, hashed pointers; this namespace resolves them and returns data."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [futon2.align.arxana-edge :as arxana-edge]
            [futon2.align.lean-declaration-pointer :as lean-declaration]
            [futon2.align.module-pointer :as module]
            [futon2.align.tex-paragraph-pointer :as paragraph]
            [futon2.align.var-pointer :as var-pointer]))

(def ends [:catalogue :lean :clojure :hazel :arxana])

(def default-repo-roots
  ;; A moved checkout is repointed here; the ledger stays repository-relative.
  {"futon2" "/home/joe/code/futon2"
   "futon3c" "/home/joe/code/futon3c"
   "mathlib4" "/home/joe/code/mathlib4"
   "p4ng" "/home/joe/code/p4ng"
   ;; The WM's Hazel rooms live in futon2 (Joe, 2026-12-22); ~/hazel is the
   ;; engine only. The ledger's :hazel pointers name rooms relative to here.
   "hazel" "/home/joe/code/futon2/holes/types/wm"})

(defn resolve-pointer
  "Resolve one pointer of `end`. The result always has :status; :ok is the
  only status that counts as found."
  ([repo-roots end pointer]
   (resolve-pointer repo-roots end pointer nil))
  ([repo-roots end pointer checked-row]
   (case end
     :catalogue (paragraph/resolve-paragraph
                 (assoc pointer :repo-root (repo-roots (:repo pointer))))
     ;; A module that exists unchanged says nothing about the click. Each Lean
     ;; pointer carries the recorded result of reading it against the function
     ;; a click calls: {:verdict :matches | :differs | :no-counterpart |
     ;; :old-path, :against ..., :audit ...}. Only :matches counts; no record
     ;; reads :reading-unrecorded.
     :lean (let [resolver (if (:declaration pointer)
                            lean-declaration/resolve-declaration
                            module/resolve-module)
                 resolved (resolver
                           (assoc pointer :repo-root (repo-roots (:repo pointer))))
                 reading (:read-against-click pointer)]
             (cond
               (not= :ok (:status resolved)) resolved
               (= :matches (:verdict reading)) (assoc resolved :reading reading)
               (= :differs (:verdict reading))
               (assoc resolved :status :differs-from-click :reading reading)
               (= :no-counterpart (:verdict reading))
               (assoc resolved :status :no-click-counterpart :reading reading)
               (= :old-path (:verdict reading))
               (assoc resolved :status :about-old-path :reading reading)
               :else (assoc resolved :status :reading-unrecorded)))
     ;; A function that exists unchanged but that no click calls does not carry
     ;; the node. :reached-from-click is the recorded result of a call-path
     ;; audit: {:verdict :reached | :conditional | :not-reached, :audit ...}.
     ;; No record reads :reach-unrecorded, never as reached.
     :clojure (let [resolved (var-pointer/resolve-var
                              (assoc pointer :repo-root (repo-roots (:repo pointer))))
                    reach (:reached-from-click pointer)
                    verdict (:verdict reach)]
                (cond
                  (not= :ok (:status resolved)) resolved
                  (#{:reached :conditional} verdict) (assoc resolved :reach reach)
                  (= :not-reached verdict)
                  (assoc resolved :status :not-on-click-path :reach reach)
                  :else (assoc resolved :status :reach-unrecorded)))
     :hazel (module/resolve-room
             (assoc pointer :repo-root (repo-roots "hazel")))
     ;; The store is not read here. A row-keyed edge is current only while the
     ;; row still gives the digest the edge was built from.
     ;; An edge must be a map with :edge; a bare id carries no freshness and
     ;; is refused rather than read as present.
     :arxana (cond
               (not (and (map? pointer) (string? (:edge pointer))))
               {:status :malformed :edge pointer}
               (= :stale (:recorded-state pointer))
               {:status :recorded-stale :edge (:edge pointer) :why (:why pointer)}
               (str/starts-with? (:edge pointer) "hx:arxana/wm-r-checklist:")
               (let [expected (:row-digest pointer)
                     found (arxana-edge/row-digest checked-row)]
                 (if (and found (= expected found))
                   {:status :ok :edge (:edge pointer) :row-digest found}
                   {:status :stale :edge (:edge pointer)
                    :expected-row-digest expected :found-row-digest found}))
               ;; Any other edge carries nothing to check it against.
               :else {:status :unverifiable :edge (:edge pointer)}))))

(defn check-end
  ([repo-roots row end] (check-end repo-roots row end nil))
  ([repo-roots row end checked-row]
   (let [pointers (get row end)
         results (mapv #(assoc (resolve-pointer repo-roots end % checked-row) :pointer %) pointers)
         bad (filterv #(not= :ok (:status %)) results)]
     (cond
       (empty? pointers) {:state :absent :results []}
       (seq bad) {:state :stale :results results :bad bad}
       :else {:state :present :results results}))))

(defn check-row
  "Row plus :states (per end) and :done?. A row is done only if it requires at
  least one end and every required end is :present. :failed lists the required
  ends that are not, with their state."
  ([row] (check-row default-repo-roots row))
  ([repo-roots row]
   (let [unit-ends (remove #{:arxana} ends)
         unit-states (into {} (map (fn [end] [end (check-end repo-roots row end)]) unit-ends))
         partly-checked (assoc row :states unit-states)
         states (assoc unit-states :arxana (check-end repo-roots row :arxana partly-checked))
         required (:required row)
         failed (vec (for [end required
                           :let [state (get-in states [end :state])]
                           :when (not= :present state)]
                       {:end end :state (or state :unknown-end)}))]
     (assoc row :states states :failed failed
            :done? (boolean (and (seq required) (empty? failed)))))))

(defn read-checklist [path] (edn/read-string (slurp path)))

(defn find-row [checklist id]
  (first (filter #(= id (:id %)) (:rows checklist))))
