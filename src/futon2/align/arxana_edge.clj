(ns futon2.align.arxana-edge
  "Build immutable Arxana manifests from resolved checklist rows."
  (:require [cheshire.core :as json]))

(def named-unit-ends [:catalogue :lean :clojure :hazel])

(defn- sha256 [text]
  (let [bytes (.digest (java.security.MessageDigest/getInstance "SHA-256")
                       (.getBytes text "UTF-8"))]
    (apply str (map #(format "%02x" (bit-and % 0xff)) bytes))))

(defn- row-id [row]
  (let [id (:id row)]
    (if (keyword? id)
      (subs (str id) 1)
      (str id))))

(defn pointer-key
  "Return the stable named key of a checklist pointer."
  [end pointer]
  (case end
    :catalogue {:title (:title pointer)}
    :lean (cond-> {:module (:module pointer)}
            (:declaration pointer) (assoc :declaration (:declaration pointer)))
    :clojure {:ns (:ns pointer) :var (:var pointer)}
    :hazel (cond-> {:room (:room pointer)}
             (:adapter pointer) (assoc :adapter (:adapter pointer)))))

;; An end with pointers must be :present. An empty end is allowed only when
;; the row does not require it, and at least one end must have pointers.
(defn- end-usable? [checked-row end]
  (let [state (get-in checked-row [:states end :state] :absent)]
    (or (= :present state)
        (and (= :absent state)
             (not (contains? (set (:required checked-row)) end))))))

(defn- ends-usable? [checked-row]
  (and (every? #(end-usable? checked-row %) named-unit-ends)
       (some #(= :present (get-in checked-row [:states % :state])) named-unit-ends)))

(defn- digest-tuples [checked-row]
  (when (ends-usable? checked-row)
    (->> named-unit-ends
         (mapcat (fn [end]
                   (map (fn [{:keys [pointer unit-sha256]}]
                          [(name end) (pointer-key end pointer) unit-sha256])
                        (get-in checked-row [:states end :results]))))
         (sort-by pr-str)
         vec)))

(defn row-digest
  "Hash the row id and its resolved named-unit pointer keys and hashes.
  Returns nil unless every pointer on all four named-unit ends resolved."
  [checked-row]
  (when-let [tuples (digest-tuples checked-row)]
    (sha256 (pr-str [(row-id checked-row) tuples]))))

(defn- pointer-name [end pointer]
  (case end
    :catalogue (:title pointer)
    :lean (if-let [declaration (:declaration pointer)]
            (str (:module pointer) "/" declaration)
            (:module pointer))
    :clojure (str (:ns pointer) "/" (:var pointer))
    :hazel (:room pointer)))

(defn- entity-id [row end unit-name]
  (str "arxana:wm-r-checklist:" (row-id row) ":" (name end) ":"
       (subs (sha256 (pr-str [(row-id row) (name end) unit-name])) 0 20)))

(defn- source-json [end pointer unit-sha256]
  (let [reading (:read-against-click pointer)
        reach (:reached-from-click pointer)]
    (json/generate-string
     (cond-> {:schema "wm/named-unit-source-v1"
              :repo (:repo pointer)
              :kind (name end)
              :key (pointer-key end pointer)
              :unit-sha256 unit-sha256}
       ;; What a reader needs to see why this end is on the row: the Lean
       ;; declarations read, against which function, and how to rerun the check.
       reading (assoc :reading (select-keys reading [:verdict :against :against-unit-sha256
                                                     :lean-decl :note :check :audit]))
       reach (assoc :reach (select-keys reach [:verdict :root :chain :condition :audit]))))))

(defn- pointer-entity [row end {:keys [pointer unit-sha256]}]
  (let [unit-name (pointer-name end pointer)]
    {:entity/id (entity-id row end unit-name)
     :entity/name (str (row-id row) " " (name end) " — " unit-name)
     :entity/type :arxana/alignment-source
     :entity/source (source-json end pointer unit-sha256)}))

(defn- failed-ends [checked-row]
  (vec (for [end named-unit-ends
             :let [state (get-in checked-row [:states end :state])]
             :when (not (end-usable? checked-row end))]
         {:end end
          :state (or state :absent)
          :bad (get-in checked-row [:states end :bad])})))

(defn row->manifest
  "Build a complete checklist alignment manifest, or refusal data.
  A partial manifest is never returned."
  [checked-row {:keys [checklist-commit]}]
  (let [failures (failed-ends checked-row)]
    (if (or (seq failures) (not (ends-usable? checked-row)))
      {:status :refused :reason :named-unit-ends-not-present :ends failures}
      (let [digest (row-digest checked-row)
            row-entity {:entity/id (entity-id checked-row :row (row-id checked-row))
                        :entity/name (row-id checked-row)
                        :entity/type :arxana/checklist-row
                        :entity/source
                        (json/generate-string
                         {:schema "wm/checklist-row-source-v1"
                          :row-id (row-id checked-row)
                          :checklist-commit checklist-commit
                          :row-digest digest})}
            units (vec
                   (for [end named-unit-ends
                         result (get-in checked-row [:states end :results])]
                     [end (pointer-entity checked-row end result)]))
            entities (into [row-entity] (map second units))
            supersedes (->> (:arxana checked-row) (keep :edge) vec)
            edge {:hx/id (str "hx:arxana/wm-r-checklist:"
                              (row-id checked-row) ":" (subs digest 0 20))
                  :hx/type :arxana/checklist-alignment
                  :hx/ends (into [{:role :row :entity-id (:entity/id row-entity)}]
                                 (map (fn [[end entity]]
                                        {:role end :entity-id (:entity/id entity)})
                                      units))
                  :hx/props {:schema "wm/r-checklist-alignment-v1"
                             :about (:about checked-row)
                             :row-id (row-id checked-row)
                             :checklist-commit checklist-commit
                             :row-digest digest
                             :supersedes supersedes}}]
        {:status :ok :manifest {:entities entities :hyperedges [edge]}}))))
