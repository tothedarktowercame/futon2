(ns futon2.aif.want-reader-rates
  "The want reader's error rates, counted from paired records, or the typed
  absence of a rate (R8 piece 4, first half).

  A pair puts the reader's verdict on one pattern occurrence of one click
  beside an admitted reference verdict for the same occurrence:
  {:run-id :row-id :pattern :verdict :stood|:refuted :reference :stood|:refuted
  :reference-source s}, named [run-id row-id pattern]. Who supplies the
  reference is not decided here; the pairs are given.

  Lean, read together:
  - Proof2/ChannelIdentity.lean `exclusionReason`: a class with an empty cell
    is excluded as oneCellUnobserved, before the minimum is looked at; a class
    with a cell under `readerMinimum` (5) is excluded as belowMinimum.
  - Proof2/AdjudicationCounts.lean `cellOf`, `Cell.rate`: a cell's rate is
    errors over paired records, exact, and an empty cell has no rate;
    `kernelSupply` gives `.measured fn fp` only when both cells have a rate,
    and a judgement class (the want reader's) otherwise gets `.unsupported`.
  - WantStep.lean `wantStep` takes `supply := .measured fn fp`.

  false-neg = verdict :refuted among pairs whose reference is :stood;
  false-pos = verdict :stood among pairs whose reference is :refuted.
  No smoothing and no prior. Pure; nothing throws."
  (:require [clojure.string :as str]
            [futon2.aif.observation-label-reader :as label-reader]))

(def schema :wm/want-reader-rates-v1)

(def ^:private verdicts #{:stood :refuted})

(defn- refused [reason & {:as data}]
  (merge {:status :refused :reason reason} data))

(defn- named? [x] (and (string? x) (not (str/blank? x))))

(defn pair-name [pair] [(:run-id pair) (:row-id pair) (:pattern pair)])

(defn- pair-defect
  "nil for a well-formed PAIR, else {:reason kw :field k}."
  [pair]
  (cond
    (not (map? pair)) {:reason :pair-not-a-map}
    :else
    (or (first (for [k [:run-id :row-id :pattern]
                     :when (not (named? (get pair k)))]
                 {:reason :pair-field-missing :field k}))
        (first (for [k [:verdict :reference]
                     :when (not (contains? verdicts (get pair k)))]
                 {:reason :pair-value-not-stood-or-refuted :field k :value (get pair k)}))
        (when-not (named? (:reference-source pair))
          ;; a reference with no source is not admitted
          {:reason :reference-source-blank :field :reference-source}))))

(defn- cell
  "AdjudicationCounts.cellOf for one reference value: the pairs with that
  reference, and those whose verdict is the other value. observation-rates'
  cell is private and reads the label shape (:recorded true/false,
  :admitted :present/:absent), so it is not called here."
  [pairs reference]
  (let [paired (filter #(= reference (:reference %)) pairs)]
    {:pairs (count paired)
     :errors (count (remove #(= reference (:verdict %)) paired))}))

(defn rates
  "The want reader's error rates from PAIRS (see the namespace doc).

  Both cells with at least observation-label-reader/minimum pairs:
    {:schema :wm/want-reader-rates-v1 :status :measured :false-neg q
     :false-pos q :counts {:reference-stood {:pairs n :errors n}
     :reference-refuted ...} :minimum m}, q exact rationals (errors / pairs).
  Otherwise {:schema :status :unmeasured :reason kw :counts :minimum}, with no
  rate key: :no-pairs; :one-cell-unobserved (a cell with no pair, checked
  first, as ChannelIdentity does); :below-minimum.
  A refusal {:status :refused :reason kw ...} for PAIRS not sequential, a
  pair with a missing field, a :verdict or :reference other than :stood or
  :refuted, a blank :reference-source, or two pairs with one name
  (:duplicate-pair with the :names)."
  [pairs]
  (if-not (sequential? pairs)
    (refused :pairs-not-sequential)
    (let [bad (first (keep-indexed (fn [i p] (when-let [d (pair-defect p)]
                                               (assoc d :index i)))
                                   pairs))
          dups (when-not bad
                 (vec (sort (keep (fn [[n c]] (when (< 1 c) n))
                                  (frequencies (map pair-name pairs))))))]
      (cond
        bad (merge {:status :refused} bad)
        (seq dups) (refused :duplicate-pair :names dups)
        :else
        (let [stood (cell pairs :stood)
              refuted (cell pairs :refuted)
              m label-reader/minimum
              base {:schema schema
                    :counts {:reference-stood stood :reference-refuted refuted}
                    :minimum m}
              reason (cond
                       (empty? pairs) :no-pairs
                       (some zero? [(:pairs stood) (:pairs refuted)]) :one-cell-unobserved
                       (some #(< % m) [(:pairs stood) (:pairs refuted)]) :below-minimum)]
          (if reason
            (assoc base :status :unmeasured :reason reason)
            (assoc base :status :measured
                   :false-neg (/ (:errors stood) (:pairs stood))
                   :false-pos (/ (:errors refuted) (:pairs refuted)))))))))
