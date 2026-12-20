(ns futon2.aif.live-cascade-values
  "Value-level helpers for cascades constructed from the live field.

  This namespace deliberately has no filesystem loader and no prepared-target
  directory.  It is safe on the click and preview require closure."
  (:require [clojure.string :as str]))

(defn observation-schedule
  "A source-stated observation clock. Omission is a typed held value."
  [source]
  (if-not (contains? source :observation-schedule)
    {:status :held :reason :observation-placement-not-declared}
    (let [schedule (:observation-schedule source)
          tau (:tau schedule)]
      (when-not (and (map? schedule) (= #{:tau} (set (keys schedule)))
                     (map? tau) (= #{:value :status} (set (keys tau)))
                     (= :declared (:status tau))
                     (integer? (:value tau)) (<= 0 (:value tau)))
        (throw (ex-info "invalid live observation schedule"
                        {:kind :invalid-observation-schedule :value schedule})))
      schedule)))

(defn canonical-pattern-id [id path field]
  (let [canonical (cond
                    (keyword? id) (when (namespace id) id)
                    (symbol? id) (when (namespace id) (keyword (namespace id) (name id)))
                    (string? id) (let [slash (str/index-of id "/")]
                                   (when (and slash (pos? slash) (< slash (dec (count id))))
                                     (keyword (subs id 0 slash) (subs id (inc slash)))))
                    :else nil)]
    (when-not canonical
      (throw (ex-info "invalid live pattern id"
                      {:kind :invalid-pattern-id :path path :field field :value id})))
    canonical))

(defn with-context-fn [sources]
  (when sources
    (assoc sources :context-of (fn [target] (get-in sources [:context-by-target target])))))

