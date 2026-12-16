(ns futon2.aif.wm-surface-census
  "Fail-closed checker for the sanctioned War Machine runtime surface.

  Enumeration is a separate producer responsibility.  This checker ensures
  that a claimed complete census contains no duplicate or unclassified item,
  no unknown reachability, and no unpinned reachable source."
  (:require [clojure.string :as str]))

(def schema :wm.aligned-build/runtime-surface-v1)
(def dispositions #{:preserve :build :retract :infrastructure :residual})
(def reachabilities #{:direct :transitive :dynamic-resolved :unreachable})

(defn- pin? [x]
  (and (string? x) (re-matches #"[0-9a-f]{64}" x)))

(defn check [census]
  (let [surfaces (:surfaces census)
        ids (mapv :surface/id surfaces)
        reachable (remove #(= :unreachable (:reachability %)) surfaces)
        clauses
        {:schema (= schema (:schema/id census))
         :nonempty (boolean (and (vector? surfaces) (seq surfaces)))
         :unique-identities (= (count ids) (count (set ids)))
         :all-classified (every? #(contains? dispositions (:disposition %)) surfaces)
         :reachability-decided (every? #(contains? reachabilities (:reachability %)) surfaces)
         :reachable-sources-pinned (every? #(and (string? (:path %))
                                                  (not (str/blank? (:path %)))
                                                  (pin? (:sha256 %)))
                                            reachable)
         :coverage-complete (= :complete (get-in census [:coverage :status]))
         :no-unknown-reachability (false? (get-in census [:coverage :unknown-reachability]))}]
    {:schema/id :wm.aligned-build/runtime-surface-check-v1
     :valid? (every? true? (vals clauses))
     :clauses clauses
     :counts {:surfaces (count surfaces)
              :reachable (count reachable)
              :by-disposition (frequencies (map :disposition surfaces))}}))
