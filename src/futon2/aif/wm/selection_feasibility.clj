(ns futon2.aif.wm.selection-feasibility
  "SelectionFeasibilityCore and SelectionFeasibilityTrail at mathlib4 f80f00d402.
   A useful part counts as useful work. The first result for each key counts.
   A failed part confined to the split ledger gives no reading.
   A fill key is row and revision. The later statement component from
   d2f41b9ea2 belongs in observation once that change is verified."
  (:require [clojure.string :as str]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-first-step :as step]))

(def prior
  "SelectionFeasibility.prior."
  {:nothing 1/3 :part 1/3 :all 1/3})

(defn likelihood
  "SelectionFeasibility.likelihood uses the hole trial's provisional instrument."
  [state value]
  {:pre [(#{:nothing :part :all} state)
         (#{:passing-witness :recorded-mismatch} value)]}
  (step/instrument-likelihood (:instrument step/provisional)
                              (if (= state :nothing) :fails :holds) value))

(defn- channel-row
  "SelectionFeasibility.channel at one state."
  [state]
  {:pre [(#{:nothing :part :all} state)]}
  {:passing-witness (likelihood state :passing-witness)
   :recorded-mismatch (likelihood state :recorded-mismatch)})

(defn- make-channel
  "SelectionFeasibility.channel in nothing, part, all order."
  []
  {:pre []}
  {:nothing (channel-row :nothing) :part (channel-row :part) :all (channel-row :all)})

(def channel (make-channel))

(defn- reading-value?
  "LifecycleTurn.ObservationValue."
  [value]
  {:pre []}
  (contains? #{:passing-witness :recorded-mismatch} value))

(defn- joint-weight
  "SelectionFeasibility.belief before normalisation, in trail order."
  [state values index weight]
  {:pre [(#{:nothing :part :all} state) (vector? values) (every? reading-value? values)
         (integer? index) (<= 0 index (count values))
         (or (integer? weight) (ratio? weight))]
   :decreases (- (count values) index)}
  (if (= index (count values))
    weight
    (recur state values (inc' index) (*' weight (get-in channel [state (values index)])))))

(defn belief
  "SelectionFeasibility.belief. Normalize the three exact joint weights."
  [values]
  {:pre [(vector? values) (every? reading-value? values)]}
  (let [none-weight (joint-weight :nothing values 0 (:nothing prior))
        part-weight (joint-weight :part values 0 (:part prior))
        all-weight (joint-weight :all values 0 (:all prior))
        total (+' none-weight part-weight all-weight)]
    {:nothing (/ none-weight total) :part (/ part-weight total) :all (/ all-weight total)}))

(defn chance
  "SelectionFeasibility.chance."
  [b]
  {:pre [(map? b) (or (integer? (:part b)) (ratio? (:part b)))
         (or (integer? (:all b)) (ratio? (:all b)))]}
  (+' (:part b) (:all b)))

(def nowhere 3/10)

(defn- preference-vector
  "SelectionFeasibility.preference in CTauClassPreference.EndingClass order."
  []
  {:pre []}
  (let [total (+' 11 7 1 nowhere 3)]
    [(/ 11 total) (/ 7 total) (/ 1 total) (/ nowhere total) (/ 3 total)]))

(def preference (preference-vector))

(defn- saved-report?
  "EntryOn.notDone at mathlib4 dd80d94311 adds the two beliefs and the hash
   of the row's reading to the worker's verdict."
  [entry report]
  {:pre [(vector? entry)]}
  (and (= 2 (count entry)) (map? report) (string? (:text-hash report))
       (or (integer? (:prior report)) (ratio? (:prior report)))
       (or (integer? (:posterior report)) (ratio? (:posterior report)))
       (lifecycle/verdict? [:not-done (dissoc report :prior :posterior :text-hash)])))

(defn- key-part?
  "LifecycleClick.LengthWork, a string component of a pattern key."
  [value]
  {:pre []}
  (string? value))

(defn- length-work?
  "LifecycleClick.LengthWork. A draft names its part, a write or fit its key."
  [work]
  {:pre []}
  (and (vector? work) (= 4 (count work))
       (string? (work 1)) (string? (work 2))
       (case (work 0)
         :draft (string? (work 3))
         (:written :fitted) (and (vector? (work 3)) (= 2 (count (work 3)))
                                 (every? key-part? (work 3)))
         false)))

(defn- length-observation
  "LifecycleClick.EntryOn.lengthReached, oneLengthGrace and
   SelectionFeasibility.lengthReading. The store checks the history of previous."
  [entry]
  {:pre [(vector? entry)]}
  (let [[_ n typed held-result left previous] entry]
    (cond
      (not (and (= 6 (count entry)) (integer? n) (<= 0 n)
                (boolean? typed) (boolean? held-result)
                (vector? left) (every? length-work? left) (boolean? previous)))
      {:refusal :malformed-length-reached}

      (or typed held-result (and (not (empty? left)) (not previous))) nil
      :else {:kind :length-reached :value :recorded-mismatch})))

(defn- skim-observation
  "LifecycleClick.SkimNote.observed and SelectionSkim.observe.
   The store checks the rest of the note. The frame's :disagreed is unread."
  [entry]
  {:pre [(vector? entry)]}
  (let [note (second entry)
        refusal (:refusal note)
        answer (get-in note [:reply :answer])]
    (cond
      (not (and (= 2 (count entry)) (map? note) (contains? note :refusal)
                (or (nil? refusal)
                    (#{:wrong-hash :outside-text :not-independent :missing-receipt
                       :already-read :missing-explanation} refusal))
                (map? (:reply note)) (#{:yes :no :cannot-tell} answer)))
      {:refusal :malformed-skim}

      (some? refusal) nil
      (= :yes answer) {:kind :skim :value :passing-witness}
      (= :no answer) {:kind :skim :value :recorded-mismatch}
      :else nil)))

(defn observation
  "SelectionFeasibility.observation. Reject unreadable entries outside the
   Lean carrier before scoring. A rejected answer is never a reading."
  [entry]
  {:pre []}
  (if-not (and (vector? entry) (keyword? (first entry)))
    {:refusal :malformed-trail-entry}
    (let [[tag data result] entry]
      (case tag
        :fill (if (and (map? result) (lifecycle/fill-observation? result))
                {:kind :fill :key [:fill (:hole-id result) (:artifact-revision result)]
                 :value (:value result)}
                {:refusal :malformed-fill})
        :not-done (if (saved-report? entry data)
                    {:kind :not-done :key [:report (:row data) (:worker data) (:receipt data)]
                     :value :recorded-mismatch}
                    {:refusal :malformed-not-done})
        :length-reached (length-observation entry)
        :skim (skim-observation entry)
        :returned (cond
                    (false? result) {:kind :return-without-attempt :value :recorded-mismatch}
                    (true? result) nil
                    :else {:refusal :missing-held-result})
        nil))))

(defn- restored-id?
  "LifecycleClick.EntryOn.operatorAnswer, a row name on disk."
  [value]
  {:pre []}
  (and (string? value) (not (str/blank? value))))

(defn- operator-answer?
  "LifecycleClick.EntryOn.operatorAnswer. Mirror the disk reader's
   predicate without requiring the store."
  [index entry]
  {:pre [(integer? index) (<= 0 index) (sequential? entry)]}
  (and (vector? entry) (= 6 (count entry))
       (let [[_ at words receipt can-now restored] entry]
         (and (integer? at) (<= 0 at) (< at index)
              (string? words) (restored-id? receipt)
              (boolean? can-now) (vector? restored)
              (every? restored-id? restored)
              (= (count restored) (count (set restored)))
              (or can-now (empty? restored))))))

(defn- reset?
  "SelectionFeasibility.reset, on a validated entry."
  [entry]
  {:pre [(vector? entry)]}
  (and (= :operator-answer (first entry)) (true? (nth entry 4))))

(defn- keep-reading?
  "SelectionFeasibility.keep at a positive answer."
  [reading]
  {:pre [(map? reading)]}
  (= :passing-witness (:value reading)))

(defn- attempt-key?
  "SelectionFeasibility.Attempt as a tagged vector."
  [key]
  {:pre []}
  (vector? key))

(defn- seen?
  "SelectionFeasibility.repeatScan. Compare keys in their first-seen order."
  [seen key index]
  {:pre [(vector? seen) (integer? index) (<= 0 index (count seen))]
   :decreases (- (count seen) index)}
  (cond
    (= index (count seen)) false
    (= (seen index) key) true
    :else (recur seen key (inc' index))))

(defn- set-aside
  "SelectionFeasibility.keep. Label each discarded mismatch by the answer
   that removed it, preserving the original order for the record."
  [readings index i discarded]
  {:pre [(vector? readings) (integer? index) (<= 0 index)
         (integer? i) (<= 0 i (count readings)) (vector? discarded)]
   :decreases (- (count readings) i)}
  (if (= i (count readings))
    discarded
    (let [reading (readings i)]
      (recur readings index (inc' i)
             (if (keep-reading? reading)
               discarded
               (conj discarded (assoc reading :set-aside-by index)))))))

(defn- scan-from
  "SelectionFeasibility.scan. Read the next entry at its zero-based index."
  [seen entries index readings aside]
  {:pre [(vector? seen) (vector? entries) (integer? index) (<= 0 index (count entries))
         (vector? readings) (vector? aside)]
   :decreases (- (count entries) index)}
  (if (= index (count entries))
    (if (empty? aside) {:readings readings} {:readings readings :set-aside aside})
    (let [entry (entries index)
          {:keys [key refusal] :as reading} (observation entry)]
      (cond
        (and (sequential? entry) (= :operator-answer (first entry))
             (not (operator-answer? index entry)))
        {:refusal [:malformed-operator-answer index]}

        refusal {:refusal [refusal index]}

        (reset? entry)
        (recur seen entries (inc' index)
               (filterv keep-reading? readings)
               (into aside (set-aside readings index 0 [])))

        (or (nil? reading) (seen? seen key 0))
        (recur seen entries (inc' index) readings aside)

        :else
        (recur (if key (conj seen key) seen) entries (inc' index)
               (conj readings reading) aside)))))

(defn scan
  "SelectionFeasibility.scan and resetScan. A yes filters the prefix
   to passes, retaining the seen keys. A no adds no observation.
   Keep the discarded evidence separately, with the answer's trail index."
  [seen entries]
  {:pre [(vector? seen) (every? attempt-key? seen) (vector? entries)]}
  (scan-from seen entries 0 [] []))

(defn readings
  "SelectionFeasibility.readings, with source details beside the values."
  [saved]
  {:pre [(or (nil? saved) (map? saved))]}
  (scan [] (or (:trail saved) [])))

(defn- reading-value
  "SelectionFeasibility.readings without the record's source details."
  [reading]
  {:pre [(map? reading)]}
  (:value reading))

(defn from-save
  "SelectionFeasibility.fromSave. Score only the surviving readings.
   Feed carries one evidence vector per id, so append the marked readings
   for the record after computing the chance."
  [saved]
  {:pre [(or (nil? saved) (map? saved))]}
  (let [result (readings saved)]
    (if (:refusal result)
      result
      {:chance (chance (belief (mapv reading-value (:readings result))))
       :readings (into (:readings result) (:set-aside result))})))
