(ns futon2.aif.want-step-record
  "The observed steps a want cascade has had, joined from the run records and
  the click-test files (R8 piece 3).

  Lean: DarkTower/WarMachine/WantStep.lean, `wantStep`: one step of a want
  cascade is one reader answer about one pattern occurrence `(row-id,
  pattern)` of the chosen cascade, read against the chance the want scorer
  used for that pattern when the cascade was chosen. Here a step is that
  answer (:verdict) with the counts the scorer read for the pattern on that
  click (:counts), copied from the run record's [:want-selection :scored-from]
  (R8 piece 2). No count is read from the pattern-trial store and none is
  recomputed from verdicts.

  The cascade is named by its policy key (want-selection-census/policy-key).
  Only the census's validated selections of that key are read.

  Pure: the census, the run records and the click-test files are given; no
  file is read here. Refusals are data; nothing throws."
  (:require [futon2.aif.want-selection-census :as census]))

(def schema :wm/want-step-record-v1)

(def click-test-schema
  "want-click-trial/click-test-schema, restated so this namespace reads no
  code that writes files."
  :wm/click-test-v1)

(defn- refused [reason & {:as data}]
  (merge {:status :refused :reason reason} data))

(defn- refusal? [x] (and (map? x) (= :refused (:status x))))

(defn- named? [x] (and (string? x) (not= "" x)))

(def verdicts {"stood" :stood "refuted" :refuted})

(defn- occurrences
  "The distinct [row-id pattern] occurrences of RECORD's executed want entry,
  first occurrence kept, or {:why kw} when they cannot be named."
  [record]
  (let [nodes (get-in record [:want-selection :after-selection :entry :action :nodes])]
    (cond
      (not (and (sequential? nodes) (seq nodes))) {:why :no-nodes}
      (not-every? #(and (map? %) (named? (:row-id %)) (named? (:pattern %))) nodes)
      {:why :node-without-row-id}
      :else {:occurrences (vec (distinct (map (juxt :row-id :pattern) nodes)))})))

(defn- entry-for [entries [row-id pattern]]
  (first (filter #(and (= row-id (:row-id %)) (= pattern (:pattern %))) entries)))

(defn- dropped-for [dropped occ]
  (first (filter #(= occ [(get-in % [:entry :row-id]) (get-in % [:entry :pattern])]) dropped)))

(defn- click-test-why
  "Why CLICK-TEST (read-click-test's answer for RUN-ID) gives no verdict for
  any occurrence of the click, or nil when it is an answered single-cascade
  file."
  [click-test run-id]
  (cond
    (nil? click-test) {:why :no-click-test-file}
    (refusal? click-test) {:why :click-test-file-unreadable :refusal click-test}
    (not (and (map? click-test) (= click-test-schema (:schema click-test))))
    {:why :not-a-click-test-file}
    (not= run-id (:run-id click-test))
    {:why :click-test-run-id-differs :found (:run-id click-test)}
    (not= :answered (:state click-test))
    {:why :click-test-not-answered :state (:state click-test)}
    (not (map? (:record click-test)))
    ;; a tied click's file holds :records; a census selection has an entry
    ;; action, so its test is never the tied branch
    {:why :click-test-without-record}
    :else nil))

(defn- occurrence-result
  "A step for OCC of the click, or {:why ...}."
  [occ scored-from click-test]
  (let [[_ pattern] occ
        counts (get-in scored-from [:counts pattern])
        test-record (:record click-test)
        kept (entry-for (:kept test-record) occ)]
    (cond
      (not (map? counts)) {:why :pattern-not-in-scored-from}
      (some? kept)
      (if-let [verdict (verdicts (:outcome kept))]
        {:step {:counts {:stood (:stood counts) :refuted (:refuted counts)}
                :verdict verdict
                :reader-seat (:reader-seat test-record)
                :job-id (:job-id test-record)}}
        {:why (if (= "not-testable" (:outcome kept)) :not-testable :unknown-outcome)})
      :else
      (if-let [d (dropped-for (:dropped test-record) occ)]
        {:why :dropped :dropped-reason (:reason d)}
        {:why :no-reader-entry}))))

(defn- click-results
  "Steps and unobserved occurrences of one census selection ITEM."
  [item read-record read-click-test policy-key repeated-run-ids]
  (let [run-id (:run-id item)
        record (try (read-record item)
                    (catch Throwable t (refused :read-record-threw :message (ex-message t))))
        whole (fn [m] [{:without [(merge {:run-id run-id :row-id nil :pattern nil} m)]}])]
    (cond
      (not (and (map? record) (not (refusal? record))))
      (whole {:why :run-record-unreadable :refusal record})

      (not= policy-key (census/policy-key
                        (get-in record [:want-selection :after-selection :entry :action])))
      (whole {:why :policy-key-differs-from-census})

      :else
      (let [occ (occurrences record)
            scored-from (get-in record [:want-selection :scored-from])]
        (cond
          (:why occ) (whole occ)
          :else
          (let [without (fn [o m] {:without [(merge {:run-id run-id :row-id (first o)
                                                    :pattern (second o)} m)]})
                every-occ (fn [m] (mapv #(without % m) (:occurrences occ)))]
            (cond
              (not (named? run-id)) (every-occ {:why :no-run-id})
              (contains? repeated-run-ids run-id)
              (every-occ {:why :run-id-repeated-in-census :files (get repeated-run-ids run-id)})
              (not (map? scored-from)) (every-occ {:why :no-scored-from})
              :else
              (let [click-test (try (read-click-test run-id)
                                    (catch Throwable t
                                      (refused :read-click-test-threw :message (ex-message t))))]
                (if-let [why (click-test-why click-test run-id)]
                  (every-occ why)
                  (mapv (fn [o]
                          (let [r (occurrence-result o scored-from click-test)]
                            (if-let [step (:step r)]
                              {:steps [(merge {:run-id run-id :row-id (first o) :pattern (second o)}
                                              step)]}
                              (without o r))))
                        (:occurrences occ)))))))))))

(defn- order-key [m] [(str (:run-id m)) (str (:row-id m)) (str (:pattern m))])

(defn steps
  "The observed steps of the want cascade POLICY-KEY (a census policy key),
  from CENSUS (a want-selection-census/census result), READ-RECORD (a census
  selection item -> the parsed run record, or a refusal map) and
  READ-CLICK-TEST (a run id -> the parsed :wm/click-test-v1 file, nil when
  there is none, or a refusal map).

  Only the census's :selections with this :policy-key are read. For each,
  each distinct [row-id pattern] of the record's executed entry
  ([:want-selection :after-selection :entry :action :nodes]) is either a step

    {:run-id :row-id :pattern :counts {:stood :refuted} :verdict :stood|:refuted
     :reader-seat :job-id}

  (the counts copied from [:want-selection :scored-from :counts pattern], the
  verdict from the answered click-test file's kept entry for that row and
  pattern), or an entry {:run-id :row-id :pattern :why ...} in
  :without-observation. A step's name is [policy-key run-id row-id pattern].

  :why, the first that applies, in this order:
    :run-record-unreadable (row-id and pattern nil, read-record's refusal
      carried), :policy-key-differs-from-census (the record read is not the
      one the census keyed; row-id and pattern nil), :no-nodes,
      :node-without-row-id (both whole-click, row-id and pattern nil);
    :no-run-id; :run-id-repeated-in-census (the run id names more than one
      census selection, so its click-test file cannot be told apart; no step
      is made for any of them); :no-scored-from (a record written before the
      scorer's counts were kept);
    :no-click-test-file; :click-test-file-unreadable (refusal carried);
      :not-a-click-test-file; :click-test-run-id-differs;
      :click-test-not-answered (:state carried); :click-test-without-record;
    :pattern-not-in-scored-from; :not-testable; :unknown-outcome;
      :dropped (the checker's reason as :dropped-reason); :no-reader-entry.

  Returns {:schema :wm/want-step-record-v1 :policy-key :status
  :complete|:incomplete :clicks :steps :without-observation :census-digest}.
  :clicks counts the selections of the key. :complete only when the census
  is :complete and :without-observation is empty; a complete census with no
  selection of the key is :complete with no steps (the census's certified
  zero history). :steps and :without-observation are ordered by [run-id
  row-id pattern]: a naming order, not the order of the clicks in time.

  A POLICY-KEY that is not a string, a census that is not :complete, or a
  reader that is not a function is a refusal, not an empty list."
  [{:keys [census read-record read-click-test] :as _sources} policy-key]
  (cond
    (not (string? policy-key)) (refused :policy-key-not-a-string :policy-key policy-key)
    (not (and (map? census) (= census/schema (:schema census))))
    (refused :not-a-census)
    (not= :complete (:status census))
    (refused :census-not-complete :census-status (:status census)
             :census-reason (:reason census))
    (not (ifn? read-record)) (refused :no-read-record)
    (not (ifn? read-click-test)) (refused :no-read-click-test)
    :else
    (let [all (:selections census)
          mine (filterv #(= policy-key (:policy-key %)) all)
          repeated (into {}
                         (keep (fn [[run-id items]]
                                 (when (and (some? run-id) (< 1 (count items)))
                                   [run-id (mapv :file items)])))
                         (group-by :run-id all))
          results (mapcat #(click-results % read-record read-click-test policy-key repeated) mine)
          steps (vec (sort-by order-key (mapcat :steps results)))
          without (vec (sort-by order-key (mapcat :without results)))]
      {:schema schema
       :policy-key policy-key
       :status (if (empty? without) :complete :incomplete)
       :clicks (count mine)
       :steps steps
       :without-observation without
       :census-digest (:digest census)})))
