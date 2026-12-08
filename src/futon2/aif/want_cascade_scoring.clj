(ns futon2.aif.want-cascade-scoring
  "Adapt checked want-recruitment cascades to the shared co-application scorer.

  The interpreted operation is the checked recruitment's test: with no token
  precondition, running it produces the claim that the regularity stands for
  this target and want. Reader judgements are provenance only and never enter
  the Beta counts."
  (:require [futon2.aif.cascade-coapply-g :as coapply-g]
            [futon2.aif.cascade-shape-g :as shape-g]))

(def horizon 1)

(defn- unit-id
  "A unit names its want by row-id, not by line (item 21 slice 6b):
  want-reading-policies/policies refuses a want without one before any
  cascade exists."
  [{:keys [row-id pattern]}]
  [row-id pattern])

(defn- stands-token [target {:keys [row-id pattern]}]
  [target :regularity-stands row-id pattern])

(defn candidate
  "Turn one want cascade (including :target) into a scorer candidate.

  COUNTS is unit -> [a b]. The chance a unit's test leaves the regularity
  standing is the mean of those counts, a/(a+b), as an exact ratio: 1/2 for a
  regularity never tested, lower for one that has been refuted. Without this
  the scorer takes its documented default of 1, and a regularity refuted five
  times would promise as much as one that stood five times."
  ([cascade] (candidate cascade nil))
  ([cascade counts]
  (let [target (:target cascade)
        units (mapv unit-id (:nodes cascade))
        patterns
        (into {}
              (map (fn [node]
                     (let [unit (unit-id node)
                           produces #{(stands-token target node)}]
                       [unit {:id unit
                              :pattern-id (:pattern node)
                              :target target
                              :guard {:status :interpreted
                                      :operator :and
                                      :clauses [{:status :interpreted
                                                 :present #{}
                                                 :absent #{}}]}
                              :produces produces
                              :theta (let [[a b] (get counts unit [1 1])] (/ a (+ a b)))
                              :theta-source (if (contains? counts unit)
                                              :test-history-mean :bare-prior-mean)
                              :transition {:status :interpreted
                                           :operator :union
                                           :produces produces
                                           :authority :checked-recruitment}}]))
                   (:nodes cascade)))]
    {:kind :cascade-candidate
     :id (:id cascade)
     :target target
     :precedence {:co-apply {:units units
                             :descent []
                             :patterns patterns}}})))

(defn pattern-counts
  "Build candidate/unit Beta counts. Metadata names units using the bare prior."
  [cascades test-history]
  (let [bare (volatile! {})
        counts
        (into {}
              (map (fn [cascade]
                     [(:id cascade)
                      (into {}
                            (map (fn [node]
                                   (let [unit (unit-id node)
                                         history (get test-history (:pattern node))]
                                     (when-not history
                                       (vswap! bare update (:id cascade) (fnil conj []) unit))
                                     [unit [(inc (or (:stood history) 0))
                                            (inc (or (:refuted history) 0))]]))
                                 (:nodes cascade)))])
                   cascades))]
    (with-meta counts {:bare-prior-units @bare})))

(defn- candidate-tokens [candidate]
  (let [{:keys [units patterns]} (get-in candidate [:precedence :co-apply])]
    (into #{} (mapcat #(get-in patterns [% :produces])) units)))

(defn compare-cascades
  "Compare the cascades in WANT-CASCADES at H=1 through the existing scorer.

  OPTS are passed through, except for the canonical state/model/count inputs
  owned by this adapter. Each result names the units whose counts used [1 1]."
  [want-cascades test-history opts]
  (let [target (:target want-cascades)
        cascades (mapv #(assoc % :target target) (:cascades want-cascades))
        counts (pattern-counts cascades test-history)
        candidates (mapv #(candidate % (get counts (:id %))) cascades)
        bare (:bare-prior-units (meta counts))
        universe (into #{} (mapcat candidate-tokens) candidates)
        models (into {}
                     (map (fn [c]
                            [(:id c)
                             (shape-g/class-emission-model
                              target universe (candidate-tokens c) horizon :focused
                              {:status :synthetic
                               :source "checked want-recruitment acceptance"})])
                          candidates))
        scorer-opts (merge opts
                           {:horizon-steps horizon
                            :pattern-counts counts
                            :observation-model-of models
                            :prediction-context {:occurrence-id (:mission-sha256 want-cascades)
                                                 :tau horizon}})
        result (coapply-g/compare-at-horizon {:cascade-belief {#{} 1}}
                                             candidates scorer-opts)]
    (if (vector? result)
      (with-meta
        (mapv #(assoc % :bare-prior-units (get bare (:cascade-id %) [])) result)
        (meta result))
      result)))
