(ns futon2.aif.wm-var-surface-inventory
  "Derive the statically reachable Clojure var candidates for a WM root.

  The input is clj-kondo analysis data.  This producer does not claim that
  static var usages cover protocol, multimethod, reflection, eval, or other
  dynamic dispatch; those boundaries remain explicit residuals."
  (:require [clojure.java.io :as io])
  (:import [java.security MessageDigest]))

(def dynamic-boundaries
  [:protocol-dispatch :multimethod-dispatch :reflection :eval-generated-calls
   :runtime-var-resolution])

(defn- sha256-file [path]
  (with-open [in (io/input-stream path)]
    (let [digest (MessageDigest/getInstance "SHA-256")
          buffer (byte-array 8192)]
      (loop []
        (let [n (.read in buffer)]
          (when (pos? n)
            (.update digest buffer 0 n)
            (recur))))
      (apply str (map #(format "%02x" (bit-and 255 %)) (.digest digest))))))

(defn var-id [{:keys [ns name]}]
  [ns name])

(defn call-graph [analysis]
  (let [definitions (set (map var-id (:var-definitions analysis)))]
    (reduce (fn [graph {:keys [from from-var to name]}]
              (if (and from-var (contains? definitions [to name]))
                (update graph [from from-var] (fnil conj #{}) [to name])
                graph))
            {}
            (:var-usages analysis))))

(defn transitive-vars [graph roots]
  (loop [pending (vec roots) seen #{}]
    (if-let [current (peek pending)]
      (if (contains? seen current)
        (recur (pop pending) seen)
        (recur (into (pop pending) (get graph current #{}))
               (conj seen current)))
      seen)))

(defn produce
  ([analysis roots] (produce analysis roots sha256-file))
  ([analysis roots digest-file]
   (let [definitions (into {} (map (juxt var-id identity))
                           (:var-definitions analysis))
         graph (call-graph analysis)
         reachable (filter #(contains? definitions %)
                           (transitive-vars graph roots))
         missing-roots (remove #(contains? definitions %) roots)
         rows (mapv (fn [id]
                      (let [{:keys [filename row]} (get definitions id)]
                        {:surface/id id
                         :kind :var
                         :path filename
                         :line row
                         :sha256 (digest-file filename)
                         :reachability (if (contains? (set roots) id)
                                         :direct :transitive)}))
                    (sort reachable))]
     {:schema/id :wm.aligned-build/static-var-candidate-inventory-v1
      :roots (vec roots)
      :surfaces rows
      :counts {:reachable-vars (count rows)
               :reachable-namespaces (count (set (map (comp first :surface/id)
                                                       rows)))}
      :missing-roots (vec missing-roots)
      :coverage {:status :incomplete
                 :boundary :clj-kondo-static-var-usages
                 :unknown-reachability true
                 :not-covered dynamic-boundaries}})))

(defn check [inventory]
  (let [rows (:surfaces inventory)
        ids (map :surface/id rows)
        clauses {:schema (= :wm.aligned-build/static-var-candidate-inventory-v1
                            (:schema/id inventory))
                 :roots-found (empty? (:missing-roots inventory))
                 :nonempty (boolean (seq rows))
                 :unique-identities (= (count ids) (count (set ids)))
                 :sources-pinned (every? #(re-matches #"[0-9a-f]{64}"
                                                      (:sha256 %)) rows)
                 :dynamic-boundary-declared (= dynamic-boundaries
                                                (get-in inventory
                                                        [:coverage :not-covered]))}]
    {:valid? (every? true? (vals clauses))
     :clauses clauses
     :counts (:counts inventory)
     :coverage (:coverage inventory)}))
