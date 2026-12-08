(ns futon2.aif.want-recruitment-analysis
  "A recruitment record as a target-reading analysis.

  Pure: turns one :wm/want-recruitment-v1 record plus the mission text it was
  read from into the analysis shape `futon2.aif.analysis-cascade` consumes —
  one fragment per served open row, one pattern ref per recruited pattern, and
  the machine-side sha checks of the reading seam. No reader call, no IO, and
  nothing here is on the click path.

  Offsets are Unicode-codepoint offsets into the whole mission text, the unit
  `selected-target-reading` derives its fragment offsets in (Python's
  validator interprets offsets as codepoints; Java's substring does not).

  The recruited entry's :relation is NOT copied into the fragment's
  :relations: the analysis vocabulary there is the structural-role set
  (context/condition/contrast/action/rationale/goal/dependency), and the
  recruitment relations (explains-why-open, says-why-it-should-close,
  bears-against-the-plan) are not in it. Relations are left empty and the
  relation stays on the recruitment record."
  (:require [clojure.string :as str]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.mission-hole-wants :as mhw]))

(defn- codepoint-count
  [^String s]
  (.codePointCount s 0 (.length s)))

(defn- line-span
  "The [start end] codepoint span of 1-based LINE within TEXT."
  [^String text line]
  (let [lines (str/split-lines text)
        n (count lines)]
    (when (<= 1 line n)
      (let [prefix (str/join "\n" (subvec lines 0 (dec line)))
            row (nth lines (dec line))
            ;; join of n-1 lines supplies only n-2 separators; line n starts
            ;; after those lines plus n-1 newlines (0 for line 1)
            start (+ (codepoint-count prefix)
                     (if (= line 1) 0 1))]
        [start (+ start (codepoint-count row))]))))

(defn- refusals
  [{:keys [record mission-text pattern-sha256]}]
  (let [text-sha (identity/sha256 (.getBytes ^String mission-text "UTF-8"))]
    (cond
      (not= (:mission-sha256 record) text-sha)
      {:refusal :mission-text-changed}

      :else
      (let [rows (mhw/checkbox-rows (:target record) mission-text)
            by-line (into {} (map (juxt :line identity)) rows)
            served (filter (comp seq :recruited) (:wants record))]
        (or (first (keep
                    (fn [want]
                      (let [row (get by-line (:row want))]
                        (when (nil? row)
                          {:refusal :row-not-in-text :row (:row want)})))
                    served))
            ;; a sentence is named by its row's row-id (item 21 slice 5),
            ;; never by its line
            (first (keep
                    (fn [want]
                      (when-not (string? (:row-id want))
                        {:refusal :row-id-absent :row (:row want)}))
                    served))
            (first (keep
                    (fn [want]
                      (first (keep
                              (fn [entry]
                                (when (nil? (pattern-sha256 (:pattern entry)))
                                  {:refusal :pattern-not-in-library
                                   :pattern (:pattern entry)}))
                              (:recruited want))))
                    served)))))))

(defn- fragment
  [mission-text row recruited pattern-sha256]
  (let [[start end] (line-span mission-text (:line row))]
    {:start start
     :end end
     :text (:text row)
     :relations []
     :pattern_refs (vec (for [entry recruited]
                          {:id (:pattern entry)
                           :rationale (:because entry)
                           :status "candidate"
                           :source_sha256 (pattern-sha256 (:pattern entry))}))}))

(defn analysis
  "RECORD is a :wm/want-recruitment-v1 record; MISSION-TEXT the mission
   document it was read from; PATTERN-SHA256 a function pattern-id -> hex64
   sha of the pattern's library file, or nil when the pattern is not in the
   library. Returns {:schema :wm/want-recruitment-analysis-v1 :sentences [...]}
   in the analysis-cascade shape — one fragment per open row with a non-empty
   :recruited, in row order, one pattern_ref per recruited pattern — or a
   typed refusal: :mission-text-changed, :row-not-in-text (with :row),
   :row-id-absent (with :row), or :pattern-not-in-library (with :pattern).
   A sentence's :id is its want's :row-id, so it does not change when the
   row moves to another line."
  [{:keys [record mission-text pattern-sha256]}]
  (or (refusals {:record record :mission-text mission-text
                 :pattern-sha256 pattern-sha256})
      (let [rows (mhw/checkbox-rows (:target record) mission-text)
            by-line (into {} (map (juxt :line identity)) rows)
            served (filter (comp seq :recruited) (:wants record))]
        {:schema :wm/want-recruitment-analysis-v1
         :target (:target record)
         :mission-sha256 (:mission-sha256 record)
         :sentences
         (vec (for [want served
                    :let [row (get by-line (:row want))]]
                {:id (:row-id want)
                 :fragments [(fragment mission-text row (:recruited want)
                                       pattern-sha256)]}))})))
