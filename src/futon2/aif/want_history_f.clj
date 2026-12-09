(ns futon2.aif.want-history-f
  "R8 piece 5c: one F over every reader verdict the want path has had,
  across all clicks and all want cascades, for R9 and R17 to read later.
  Computed off the click (want-history-f-main); nothing on the click calls
  this and nothing reads the result yet.

  F is the sum over steps of -log chance(verdict), the chance being
  `verdictChance θ fn fp o` of the Lean `DarkTower.WarMachine.WantStep`.
  NOT PROVED: that this F is the sum of the single-verdict F of `wantStep_F`;
  the Lean for more than one verdict is owed by claude-11. `prefix-f` takes
  the sum on that reading (see want-prefix-f).

  How the cascades are joined. `want-prefix-f/prefix-f` does not check the
  steps' :policy-key: it copies it into its result and names a step
  [run-id row-id pattern]. So the steps of every policy key in the census
  are merged into ONE steps result (:policy-key :all-want-cascades; :status
  :incomplete when any key's is; steps and without-observation concatenated
  in key order) and `prefix-f` is called once. A run id names one census
  selection (want-step-record refuses a repeated one), so no two merged steps
  share a name.

  Pure: the census, the two readers and the rates result are given; no file
  is read here. Refusals are data; nothing throws. No result other than
  :supplied has an :F key: an absence is never F = 0."
  (:require [futon2.aif.want-prefix-f :as prefix]
            [futon2.aif.want-selection-census :as census]
            [futon2.aif.want-step-record :as step-record]))

(def schema :wm/want-history-f-v1)

(def merged-policy-key
  "The :policy-key of the merged steps result: every want cascade at once."
  :all-want-cascades)

(defn- base [c rates-result]
  {:schema schema
   :census-digest (:digest c)
   :rates-status (:status rates-result)})

(defn- merge-steps
  "One steps result of want-step-record's schema from the per-key RESULTS."
  [c results]
  {:schema step-record/schema
   :policy-key merged-policy-key
   :status (if (every? #(= :complete (:status %)) results) :complete :incomplete)
   :clicks (reduce + 0 (map :clicks results))
   :steps (vec (mapcat :steps results))
   :without-observation (vec (mapcat :without-observation results))
   :census-digest (:digest c)})

(defn history-f
  "F over every want verdict in CENSUS (a want-selection-census/census
  result), reading each selection's run record with READ-RECORD and its
  click-test file with READ-CLICK-TEST (as want-step-record/steps takes
  them), under RATES-RESULT (want-reader-rates/rates).

  Returns {:schema :wm/want-history-f-v1 :status :keys :clicks :steps
  :without-observation :census-digest :rates-status ...}:
  - CENSUS not a census: :refused :not-a-census.
  - CENSUS not :complete: :not-supplied :census-incomplete (the census's
    status and reason carried).
  - a key whose steps are refused: :refused :steps-refused, the key and the
    refusal carried.
  - otherwise prefix-f's answer over the merged steps: its :status and
    :reason, with :whys, :rates-reason, :step or :cause when it gives them;
    :supplied adds :F and :per-step. A census with no selection is
    :not-applicable :no-history (prefix-f's answer for no steps).
  :keys counts the distinct policy keys, :clicks the selections, :steps and
  :without-observation the merged entries."
  [c read-record read-click-test rates-result]
  (cond
    (not (and (map? c) (= census/schema (:schema c))))
    (assoc (base c rates-result) :status :refused :reason :not-a-census)

    (not= :complete (:status c))
    (assoc (base c rates-result) :status :not-supplied :reason :census-incomplete
           :census-status (:status c) :census-reason (:reason c))

    :else
    (let [ks (vec (sort (distinct (map :policy-key (:selections c)))))
          sources {:census c :read-record read-record :read-click-test read-click-test}
          results (mapv #(step-record/steps sources %) ks)
          counts {:keys (count ks)}]
      (if-let [[k bad] (first (filter #(not= step-record/schema (:schema (second %)))
                                      (map vector ks results)))]
        (merge (base c rates-result) counts
               {:status :refused :reason :steps-refused :policy-key k :cause bad})
        (let [merged (merge-steps c results)
              pf (prefix/prefix-f merged rates-result)]
          (cond-> (merge (base c rates-result) counts
                         {:status (:status pf)
                          :clicks (:clicks merged)
                          :steps (count (:steps merged))
                          :without-observation (count (:without-observation merged))}
                         (select-keys pf [:reason :whys :rates-reason :step :cause]))
            (= :supplied (:status pf))
            (assoc :F (:F pf) :per-step (:per-step pf) :rates (:rates pf))))))))
