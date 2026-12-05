(ns futon2.aif.selection-walkthrough
  "One plain-English line per step of outer selection, for an observer.

  PC-O1 (Joe: watch the machine go through the steps up to selection on
  a real field, outside a click). Pure: `lines` turns the values the
  caller built before `select` (INPUTS) plus the map `select` returned
  (SELECTION — success or refusal) into a vector of
  {:step n :name kw :line \"...\"} in the step order 0..15 of PC-D10 §1.
  No invented figures: a number a step does not retain in the evidence
  prints as \"not retained\" with the step name, never guessed, never a
  silent 0 or nil.

  Steps 11–14 reuse the :rendered rows already under SELECTION's :why
  (render-selection-why, outer_select.clj:67) rather than re-wording
  them.

  With :selection nil, only the pre-selection steps 0–4 are returned —
  the caller prints those before `select` runs so a watcher sees
  progress during the long scoring, then calls again with the result.

  INPUTS keys (all optional; each prints \"not retained\" when absent):
    :giraffe/run-id, :giraffe/manifest-sha256, :giraffe/run-count,
    :giraffe/root, :makeup/sha256, :makeup/kernel, :focus (set),
    :focus/source {:path :as-of :age-minutes :note}, :focus/manifest-sha256,
    :observation/enumerated-count, :observation/excluded (vector of
    {:target :reason …}), :run-history/row-count, :c1-exclusion-count."
  (:require [clojure.string :as str]))

(defn- evidence-of
  "SELECTION as evidence: a refusal carries its evidence under
  :selection-evidence; merge that up so the step readers see one shape."
  [selection]
  (if (:selection-evidence selection)
    (merge (:selection-evidence selection)
           (dissoc selection :selection-evidence))
    selection))

(defn- refused?
  [selection]
  (and (map? selection)
       (or (= :refused (get-in selection [:outcome :status]))
           (contains? selection :kind))))

(defn- value-or
  "x when present, else the not-retained wording naming STEP and FIELD."
  [step field x]
  (if (nil? x)
    (str "not retained (" step ": " field " absent from the evidence)")
    x))

(defn- excluded-by
  [evidence reason]
  (filterv #(= reason (:reason %)) (vec (:outer-score/excluded evidence))))

(defn- fmt-g [x]
  (if (number? x) (format "%.4f" (double x)) (str x)))

(defn- sha8 [x]
  (if (string? x) (subs x 0 (min 8 (count x))) (str x)))

(defn- first-three
  "The first three set-aside targets with their :why, for step 7."
  [entries]
  (str/join "; " (map (fn [e] (str (:target e) " — " (or (:why e) "why not retained")))
                      (take 3 entries))))

(defn- pre-selection-lines
  "Steps 0–4, from INPUTS only."
  [inputs]
  [{:step 0 :name :giraffe-run
    :line (str "Giraffe run "
               (value-or :giraffe-run "run id" (:giraffe/run-id inputs))
               " verified (manifest sha "
               (value-or :giraffe-run "manifest sha" (sha8 (:giraffe/manifest-sha256 inputs)))
               "); newest of "
               (value-or :giraffe-run "run count" (:giraffe/run-count inputs))
               " runs under "
               (value-or :giraffe-run "root" (:giraffe/root inputs)) ".")}
   {:step 1 :name :makeup
    :line (str "Makeup " (value-or :makeup "sha" (sha8 (:makeup/sha256 inputs)))
               " loaded; kernel parameters "
               (if (map? (:makeup/kernel inputs)) "retained" "not retained (makeup: kernel status)") ".")}
   {:step 2 :name :operator-focus
    :line (let [source (:focus/source inputs)]
            (str "Focus pinned: " (value-or :operator-focus "focus set" (:focus inputs))
                 " from operator manifest "
                 (value-or :operator-focus "manifest sha" (sha8 (:focus/manifest-sha256 inputs)))
                 " (" (value-or :operator-focus "age" (:age-minutes source)) " min old)"
                 (when-let [note (:note source)] (str "; " note)) "."))}
   {:step 3 :name :observation
    :line (let [excluded (vec (:observation/excluded inputs))
                top-reason (some->> (frequencies (map :reason excluded))
                                    (sort-by (fn [[reason n]] [(- n) (str reason)]))
                                    ffirst)]
            (str (value-or :observation "open item count" (:observation/enumerated-count inputs))
                 " open items enumerated; "
                 (value-or :observation "exclusion count" (count excluded))
                 " typed exclusions"
                 (if top-reason (str ", top reason " (name top-reason)) "")
                 (when (seq excluded)
                   (str ", first three: "
                        (str/join ", " (map (comp str :target) (take 3 excluded))))) "."))}
   {:step 4 :name :annotations
    :line (str (value-or :annotations "historical row count" (:run-history/row-count inputs))
               " historical rows read; "
               (value-or :annotations "C1 exclusion count" (:c1-exclusion-count inputs))
               " C1/C2/C3 exclusions applied.")}])

(defn- selection-lines
  "Steps 5–15, from the merged SELECTION evidence."
  [evidence]
  (let [admitted (vec (:outer-score/admitted evidence))
        no-benefit (excluded-by evidence :no-benefit-path)
        unrecognised (excluded-by evidence :relation-unrecognised)
        refusal? (or (:kind evidence)
                     (= :refused (get-in evidence [:outcome :status])))
        scores (vec (:cascade-scores evidence))
        classes (vec (:classes evidence))
        stopping (vec (:stopping-equivalent evidence))
        abstention-g (get-in evidence [:abstention :G])
        why (:why evidence)
        class-rows (vec (:classes why))
        decision-row (:decision why)
        cascade-count (count (:cascades evidence))
        base-count (count (get-in evidence [:construction :cascades]))]
    [{:step 5 :name :known-term-field
      :line (str (+ (count admitted) (count no-benefit))
                 " items with a recognised relation reached admission (linked plus :no-benefit-path); "
                 (count unrecognised)
                 " set aside :relation-unrecognised"
                 (when-let [first-excluded (first unrecognised)]
                   (str " (first: " (:target first-excluded) " → "
                        (or (:class first-excluded) (:relation first-excluded) "class not retained") ")")) ".")}
     {:step 6 :name :c1-exclusions
      :line (str (value-or :c1-exclusions "C1 exclusion count"
                           (count (:c1-exclusions evidence)))
                 " C1 exclusions applied at admission (folded into the field counts).")}
     {:step 7 :name :benefit-partition
      :line (str (count admitted)
                 " linked to a benefit; "
                 (count no-benefit)
                 " set aside :no-benefit-path"
                 (when (seq no-benefit)
                   (str ", first three why: " (first-three no-benefit)))
                 "; " (if refusal? "refusal: see the refusal line" "no refusal") ".")}
     {:step 8 :name :giraffe-ordered
      :line (let [facts (get-in evidence [:field-facts :admitted])]
              (if (map? facts)
                (let [ranked (count (filter #(some? (:rank %)) (vals facts)))]
                  (str ranked " ranked tasks lead the field; "
                       (- (count facts) ranked) " unranked follow."))
                "not retained (giraffe-ordered: field facts absent from the evidence)"))}
     {:step 9 :name :menu-construction
      :line (str (value-or :menu-construction "base cascade count" base-count)
                 " cascades from library "
                 (value-or :menu-construction "library manifest sha"
                           (sha8 (get-in evidence [:construction :library :manifest-sha256])))
                 "; pattern inclusion counts not retained (retrieval: pattern inclusion counts absent from the evidence).")}
     {:step 10 :name :chain-variants
      :line (str "+"
                 (value-or :chain-variants "chain variant count"
                           (when (and (pos? cascade-count) base-count (>= cascade-count base-count))
                             (- cascade-count base-count)))
                 " chain variants (depth 2–3) over "
                 (value-or :chain-variants "base cascade count" base-count) " base cascades.")}
     {:step 11 :name :cascade-picks
      :line (if (seq class-rows)
              (str (count class-rows) " prediction classes, one row each:\n      "
                   (str/join "\n      " (map :rendered class-rows)))
              "not retained (cascade-picks: no rendered class rows under :why)")}
     {:step 12 :name :scoring
      :line (str (if (seq scores)
                   (str (count scores) " cascades scored; G range "
                        (fmt-g (reduce min scores)) "–" (fmt-g (reduce max scores)))
                   "not retained (scoring: cascade scores absent from the evidence)")
                 "; stopping G " (value-or :scoring "abstention G" (fmt-g abstention-g))
                 (when-let [rendered (get-in why [:abstention :rendered])]
                   (str "; " rendered))
                 ".")}
     {:step 13 :name :prediction-classes
      :line (str (count classes) " prediction classes; "
                 (count stopping) " predicts stopping (retained, never chosen).")}
     {:step 14 :name :choice
      :line (or (:rendered decision-row)
                "not retained (choice: no decision row under :why — no choice was made)")}
     {:step 15 :name :record
      :line "no selection record written (walk-through: retain-selection! / write-decision! not called)."}]))

(defn lines
  "The observer lines for one selection walk-through.
  {:inputs I :selection S}: S is the map `select` returned (success or
  the ex-data of a refusal — a refusal still gives lines for the steps
  that ran, plus a final line stating the refusal kind). S nil returns
  only steps 0–4 (pre-selection), for printing while `select` runs."
  [{:keys [inputs selection]}]
  (let [pre (pre-selection-lines inputs)]
    (if (nil? selection)
      pre
      (let [evidence (evidence-of selection)
            body (if (and (refused? selection) (empty? (:outer-score/admitted evidence))
                          (nil? (:cascade-scores evidence)))
                   ;; a refusal before the field was partitioned: only the
                   ;; steps that ran, then the refusal line
                   []
                   (selection-lines evidence))
            refusal (when (refused? selection)
                      [{:step :refusal
                        :name :refusal
                        :line (str "selection refused: " (pr-str (:kind selection))
                                   (when-let [reason (:reason selection)]
                                     (str " — " reason))
                                   (let [detail (select-keys selection [:count :bound :pick :detail])]
                                     (when (seq detail) (str " " (pr-str detail))))
                                   "; no choice was made.")}])]
        (vec (concat pre body refusal))))))
