(ns futon2.aif.wm.saved-store
  "Provisional disk representation for WholeClick.Store, LifecycleClick.Saved
   and resume, and the saved-id clause of WholeClickTotal.Consistent.
   WholeClick.store' replaces only the chosen entry on work. Lean says nothing
   about disk, locks, temporary files or stale writers. The directory is
   always supplied by the caller. Compare only the chosen mission with its
   previous state and ordered full pattern supply, so unrelated work cannot
   discard a completed step. WholeClick.extend keeps repeats. The supply and
   the state are published together because a note cannot restore predicates.
   On 2026-12-31 the live mission field had 375 IDs, of which 0 failed the
   filename checks with the .edn suffix.
   A fill must carry its ordered assumptions. A typing must carry the
   judge's omissions and stated verdict, the omissions found by comparison
   and the covered facts, with the judge's words. A fitted entry needs a
   readable FitReply and the comparison made when the fit was recorded.
   LifecycleClick.refused handles a difference between the entry verdict
   and the judgment."
  (:require [clojure.edn :as edn]
            [clojure.set :as set]
            [clojure.string :as str]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-skim :as skim]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.saved-name :as saved-name])
  (:import [java.io IOException PushbackReader StringReader]
           [java.util IdentityHashMap]
           [java.nio ByteBuffer]
           [java.nio.channels FileChannel]
           [java.nio.charset CharacterCodingException StandardCharsets]
           [java.nio.file DirectoryIteratorException Files LinkOption NoSuchFileException
            Path StandardCopyOption StandardOpenOption]
           [java.nio.file.attribute FileAttribute]))

(def ^:private marker :wm/saved-mission-provisional-2)

(defn valid-id?
  "Can this mission id name a file in the store?"
  [id]
  {:pre []}
  (and (string? id)
       (not (empty? id))
       (not (str/starts-with? id "."))
       (not (re-find #"[/\\\x00]" id))
       (.canEncode (.newEncoder StandardCharsets/UTF_8) id)
       (<= (alength (.getBytes ^String (str id ".edn") StandardCharsets/UTF_8)) 255)))

(defn- not-done? [entry]
  (let [report (second entry)]
    (and (vector? entry) (= 2 (count entry)) (map? report)
         (string? (:text-hash report))
         (every? #(or (ratio? %) (integer? %)) [(:prior report) (:posterior report)])
         (lifecycle/verdict? [:not-done (dissoc report :prior :posterior :text-hash)]))))

(defn- operator-answer?
  "LifecycleClick.EntryOn.operatorAnswer at 9070fea54d. Words may be
   empty. The file requires a written receipt and checks the reference,
   not whether this was the right ending or which beliefs to restore."
  [index [_ at words receipt can-now restored :as entry]]
  (and (vector? entry) (= 6 (count entry))
       (integer? at) (<= 0 at) (< at index)
       (string? words) (string? receipt) (not (str/blank? receipt))
       (boolean? can-now) (vector? restored)
       (every? #(and (string? %) (not (str/blank? %))) restored)
       (= (count restored) (count (set restored)))
       (or can-now (empty? restored))))

(defn- decline-entry? [[_ data :as entry]]
  (and (vector? entry) (= 2 (count entry))
       (map? data) (= #{:request :row :text-hash :who :words} (set (keys data)))
       (#{:write :split} (:request data))
       (every? string? ((juxt :row :text-hash :who :words) data))))

(defn- malformed-decline? [reasons]
  ;; SituatedMove.given at 53effdc754. Only this cause has a file check.
  (some (fn [row]
          (when (sequential? row)
            (let [causes (second row)]
              (when (sequential? causes)
                (some (fn [cause]
                        (and (sequential? cause) (= :no-answer (first cause))
                             (not (and (vector? cause) (= 5 (count cause))
                                       (#{:write :split} (second cause))
                                       (every? string? (drop 2 cause))))))
                      causes)))))
        reasons))

(defn- writer-pair? [pair]
  {:pre []}
  (and (vector? pair) (= 2 (count pair))
       (vector? (get pair 0)) (= 2 (count (get pair 0)))
       (string? (get-in pair [0 0])) (string? (get-in pair [0 1]))
       (string? (get pair 1))))

(defn- written-entry?
  "EntryOn.written. The file requires at least one pair, as supplyTrail
   only writes when additions is nonempty. Empty strings are allowed."
  [entry]
  {:pre []}
  (let [data (get entry 1)]
    (and (vector? entry) (= 2 (count entry))
         (map? data) (= #{:row :text-hash :patterns} (set (keys data)))
         (string? (:row data)) (string? (:text-hash data))
         (vector? (:patterns data)) (pos? (count (:patterns data)))
         (every? writer-pair? (:patterns data)))))

(defn- fit-comparison?
  "LifecycleClick.EntryOn.fitted at 8bb263321b. The comparison belongs
   to the goal at the time of the fit. Only the note's THEN is fixed."
  [entry]
  {:pre []}
  (let [comparison (get entry 3)
        given (get-in entry [1 :then])]
    (and (vector? entry) (= 4 (count entry))
         (or (nil? comparison)
             (and (set? comparison) (set? given)
                  (empty? (set/intersection comparison given)))))))

(defn- supplied-fill-review [audit review]
  {:pre []}
  (if (contains? audit :omitted)
    (let [omitted (get audit :omitted)
          diagnosis (get omitted 0)]
      (when (and (vector? omitted) (= 2 (count omitted))
                 (map? diagnosis) (nil? (get review :diagnosis))
                 (nil? (get audit :typing-after)))
        (assoc review :diagnosis diagnosis)))
    review))

(defn- fill-audit?
  "LifecycleClick.auditOf, suppliedReview and validReview at c5c3bba5c1.
   The run checker checks the value of a recorded typing belief."
  [final audit]
  {:pre []}
  (or (nil? audit)
      (and (map? audit)
           (= (if (contains? audit :omitted) 5 4) (count audit))
           (string? (get audit :text-hash))
           (contains? audit :typing-after)
           (let [initial (get audit :first)
                 review (get audit :review)
                 belief (get audit :typing-after)]
             (and (lifecycle/fill-observation? initial)
                  (map? review) (lifecycle/review? review)
                  (let [supplied (supplied-fill-review audit review)]
                    (and (map? supplied) (lifecycle/review? supplied)
                         (= (get audit :omitted) (lifecycle/omitted-fault initial supplied))
                         (= final (lifecycle/final-verdict initial supplied))
                         (lifecycle/valid-review? initial final supplied)
                         (if (= :statement (get-in review [:diagnosis :fault]))
                           (ratio? belief)
                           (nil? belief)))))))))

(defn- length-word? [value]
  {:pre []}
  (and (string? value) (not (str/blank? value))))

(defn- length-work? [item]
  {:pre []}
  (let [tag (get item 0)
        name (get item 3)]
    (and (vector? item) (= 4 (count item))
         (length-word? (get item 1)) (length-word? (get item 2))
         (case tag
           :draft (length-word? name)
           (:written :fitted) (and (vector? name) (= 2 (count name))
                                  (every? length-word? name))
           false))))

(defn- length-ending?
  "WholeClick.previousBare at 944b9ed128 checks the preceding trail.
   Only the trace can establish typed, held-result and the items left.
   Check their form here. Repeated items are permitted."
  [entry prefix]
  {:pre [(vector? prefix)]}
  (let [n (get entry 1)
        left (get entry 4)
        previous (get entry 5)]
    (and (vector? entry) (= 6 (count entry))
         (integer? n) (<= 0 n)
         (boolean? (get entry 2)) (boolean? (get entry 3)) (boolean? previous)
         (vector? left) (every? length-work? left)
         (= previous (lifecycle/previous-bare? prefix)))))

(defn- draft-name [draft]
  {:pre [(map? draft)]}
  (:name draft))

(defn- distinct-items? [items]
  {:pre []}
  (= (count items) (count (set items))))

(defn- proposal-level-error [proposal]
  {:pre []}
  (let [form (split/review-level-form proposal)]
    (when (contains? #{:invalid-split-cost-level :mixed-split-cost-levels} form)
      form)))

(defn- proposal-level-errors [drafts]
  ;; The batch is ordered. An invalid level or mixture is local to
  ;; one proposal, even when the batch itself was rejected.
  {:pre []}
  (when (vector? drafts)
    (some proposal-level-error drafts)))

(defn- proposal-batch?
  "Check the names and ids that LifecycleSplit.draftBatch keeps distinct.
   A rejected batch follows a separate trail check."
  [entry]
  {:pre []}
  (let [row (get entry 1)
        hash (get entry 2)
        drafts (get entry 3)]
    (and (vector? entry) (= 4 (count entry))
         (length-word? row) (length-word? hash)
         (vector? drafts) (not (empty? drafts)) (every? split/proposal? drafts)
         (distinct-items? (mapv draft-name drafts))
         (distinct-items? (vec (split/draft-ids drafts))))))

(defn- natural? [value]
  {:pre []}
  (and (integer? value) (<= 0 value)))

(defn- earlier-position? [value index]
  {:pre [(integer? index)]}
  (and (natural? value) (< value index)))

(defn- exact-number? [value]
  {:pre []}
  (or (integer? value) (ratio? value)))

(defn- score-interval? [value]
  {:pre []}
  (and (map? value) (= #{:lo :hi} (set (keys value)))
       (exact-number? (:lo value)) (exact-number? (:hi value))
       (<= (:lo value) (:hi value))))

(defn- ranked-mission? [value]
  {:pre []}
  (and (vector? value) (= 2 (count value))
       (string? (get value 0)) (natural? (get value 1))))

(defn- skim-key? [id key]
  {:pre [(string? id)]}
  (let [question (get key 1)]
    (and (vector? key) (= 3 (count key))
         (= id (get key 0)) (string? (get key 2))
         (vector? question) (= 2 (count question))
         (= :only-what-can-start-now (get question 0)) (string? (get question 1)))))

(defn- skim-word-character? [character]
  ;; Read the saved explanation with the same four whitespace characters
  ;; as Lean's blank test. Other Unicode whitespace is part of the text.
  {:pre []}
  (not (contains? #{\space \tab \return \newline} character)))

(defn- raised-skim? [raised reply refusal trail index]
  {:pre [(map? reply) (vector? trail) (integer? index)]}
  (let [position (get raised 0)
        id (:row reply)]
    (or (nil? raised)
        (and (vector? raised) (= 3 (count raised))
             (nil? refusal) (= :yes (:answer reply)) (string? id)
             (some skim-word-character? (:words reply))
             (earlier-position? position index)
             (ratio? (get raised 1)) (ratio? (get raised 2))
             (let [failure (get trail position)]
               (case (get failure 0)
                 :not-done (= id (get-in failure [1 :row]))
                 :fill (and (= id (get-in failure [2 :hole-id]))
                            (= :recorded-mismatch (get-in failure [2 :value])))
                 false))))))

(defn- skim-entry?
  "Check the carrier and its backward references. Preserve the refusal
   and beliefs as saved, without redoing the reading."
  [id trail index entry]
  {:pre [(string? id) (vector? trail) (integer? index)]}
  (let [note (get entry 1)
        reply (:reply note)
        failure (:failure note)
        refusal (:refusal note)]
    (and (vector? entry) (= 2 (count entry))
         (map? note) (= #{:key :failure :reply :refusal :before :if-yes :if-no :price :tied :rank :raised}
                        (set (keys note)))
         (skim-key? id (:key note))
         (skim/skim-reply? reply)
         (or (nil? failure) (earlier-position? failure index))
         (contains? #{nil :wrong-hash :outside-text :not-independent :missing-receipt
                      :already-read :missing-explanation} refusal)
         (or (not= :missing-explanation refusal)
             (and (= :yes (:answer reply)) (string? (:row reply))))
         (ratio? (:before note))
         (score-interval? (:if-yes note)) (score-interval? (:if-no note)) (score-interval? (:price note))
         (natural? (:rank note)) (vector? (:tied note)) (every? ranked-mission? (:tied note))
         (raised-skim? (:raised note) reply refusal trail index))))

(defn- list-at-preamble? [trail index]
  {:pre [(vector? trail) (integer? index)]}
  (let [prefix (mapv (fn [i] (get trail i)) (range index))]
    (and (every? vector? prefix) (= index (lifecycle/preamble-size prefix)))))

(defn- rejected-typing-observation? [citation]
  (let [observation (:observation citation)]
    (or (not (and (map? citation) (contains? citation :observation)))
        (lifecycle/fill-observation?
         (if (and (map? observation) (contains? observation :proposal))
           (:evidence observation)
           observation)))))

(defn- row-ids? [ids]
  (and (vector? ids) (every? string? ids)))

(defn- needs? [ids]
  (or (nil? ids) (and (sequential? ids) (every? string? ids))))

(defn- note-pin? [pin]
  (and (map? pin) (= #{:path :sha256} (set (keys pin)))
       (string? (:path pin)) (string? (:sha256 pin))))

(defn- noted-place? [place]
  (let [reading (:reading place) span (:span place)]
    (and (map? place) (= #{:reading :span} (set (keys place)))
         (map? reading) (= #{:source :content-sha256 :receipt} (set (keys reading)))
         (note-pin? (:source reading)) (string? (:content-sha256 reading))
         (or (string? (:receipt reading)) (note-pin? (:receipt reading)))
         (vector? span) (= 2 (count span)) (every? natural? span))))

(defn- noted-row? [row]
  (let [hole (:hole row) resolver (:resolver hole) typing (:typing hole)]
    (and (map? row) (= #{:hole :scope :needs :belief} (set (keys row)))
         (contains? #{:in-scope :set-aside} (:scope row))
         (needs? (:needs row)) (or (nil? (:belief row)) (exact-number? (:belief row)))
         (map? hole) (= #{:id :place :resolver :typing} (set (keys hole)))
         (string? (:id hole)) (noted-place? (:place hole))
         (or (= {:kind :operator} resolver)
             (and (map? resolver) (= #{:kind :identity} (set (keys resolver)))
                  (= :agent (:kind resolver)) (string? (:identity resolver))))
         (case (:kind typing)
           :untyped (= {:kind :untyped} typing)
           (:typed :filled) (and (map? typing) (= #{:kind :statement} (set (keys typing)))
                                 (string? (:statement typing)))
           false))))

(defn- missing-need? [pair]
  (and (vector? pair) (= 2 (count pair)) (string? (get pair 0)) (set? (get pair 1))))

(defn- withdrawn-row? [item]
  (let [causes (get item 1)]
    (and (vector? item) (= 2 (count item)) (noted-row? (get item 0))
         (vector? causes) (every? missing-need? causes))))

(defn- discharged-need? [item]
  (and (vector? item) (= 3 (count item)) (noted-row? (get item 0))
       (string? (get item 1)) (set? (get item 2))))

(defn- redirected-row? [item]
  (and (vector? item) (= 3 (count item)) (string? (get item 0))
       (needs? (get item 1)) (needs? (get item 2))))

(defn- failed-row
  "The row whose failed attempt is the entry before this position, or nil."
  [trail position]
  (let [entry (get trail (-' position 1))]
    (case (get entry 0)
      :fill (if (= :recorded-mismatch (get-in entry [2 :value])) (get-in entry [2 :hole-id]) nil)
      :not-done (get-in entry [1 :row])
      nil)))

(defn- part-refuted?
  "LifecycleClick.Refuted.Note at 6c69a2b116. Check the carrier and its
   references. The layer determines the withdrawal, credit and refusal.
   A reading about another row than the attempted one is saved only as
   :not-open (PartRefutedClick.refusedReading)."
  [entry trail position splits]
  (let [note (get entry 1)
        ended (:ended note)
        index (:index note)
        reading (:reading note)
        reason (:reason note)
        attempted (failed-row trail position)]
    (and (vector? entry) (= 2 (count entry))
         (map? note) (= #{:index :reading :reason :parent :stayed :removed :withdrawn
                         :ended :discharged :redirected :reopened :credited} (set (keys note)))
         (natural? index) (lifecycle/fill-observation? reading)
         (row-ids? (:stayed note)) (row-ids? (:removed note))
         (row-ids? (:reopened note)) (row-ids? (:credited note))
         (vector? (:withdrawn note)) (every? withdrawn-row? (:withdrawn note))
         (vector? (:discharged note)) (every? discharged-need? (:discharged note))
         (vector? (:redirected note)) (every? redirected-row? (:redirected note))
         (vector? ended)
         (string? attempted)
         (or (= attempted (:hole-id reading)) (= :not-open reason))
         (if (nil? reason)
           (and (string? (:parent note)) (contains? (set ended) index)
                (every? (fn [place] (and (natural? place) (true? (:accepted (get splits place))))) ended))
           (and (contains? #{:no-standing-split :not-open :not-independent :not-mismatch :used-revision} reason)
                (nil? (:parent note)) (empty? ended)
                (empty? (:stayed note)) (empty? (:removed note)) (empty? (:withdrawn note))
                (empty? (:discharged note)) (empty? (:redirected note))
                (empty? (:reopened note)) (empty? (:credited note)))))))

(defn- trail-error [id trail index entry splits]
  (when (sequential? entry)
    (case (first entry)
      :fill (let [ids (nth entry 5 nil)
                  final (get entry 2)]
              (cond
                (not (and (vector? ids) (every? string? ids))) :fill-assumptions
                (not (and (vector? entry) (= 7 (count entry)))) :fill-review
                (not (string? (get entry 1))) :fill-statement
                (not (lifecycle/fill-observation? final)) :fill-observation
                (and (map? (get entry 6)) (contains? (get entry 6) :first)
                     (not (lifecycle/fill-observation? (get-in entry [6 :first])))) :fill-observation
                (not (fill-audit? final (get entry 6))) :fill-review))
      :length-reached (when-not (length-ending? entry (vec (take index trail))) :length-ending)
      :part-refuted (when-not (part-refuted? entry trail index splits) :part-refuted)
      :skim (when-not (skim-entry? id trail index entry) :skim)
      :not-done (when-not (not-done? entry) :not-done)
      :operator-answer (when-not (operator-answer? index entry) :operator-answer)
      :naming (when-not (saved-name/naming-entry? entry) :naming)
      :fitted (cond
                (not (fit-comparison? entry)) :fit-comparison
                (not (lifecycle/read-fit-reply (get-in entry [1 :judgment]))) :fit-judgment)
      :typing (cond
                (not (and (vector? entry) (<= 6 (count entry))
                          (set? (nth entry 2)) (#{:adequate :inadequate} (nth entry 3))
                          (set? (nth entry 4)) (set? (nth entry 5)))) :typing-omissions
                (not (and (= 7 (count entry)) (string? (nth entry 6)))) :judge-words
                (not (lifecycle/fill-observation? (get-in entry [1 :observation :evidence]))) :typing-observation)
      :rejected (let [answer (nth entry 3 nil)]
                  (cond
                    (and (sequential? answer) (= :typing (first answer))
                         (not (and (vector? answer) (= 9 (count answer))
                                   (string? (nth answer 8))))) :judge-words
                    (and (vector? answer) (= :typing (get answer 0))
                         (not (rejected-typing-observation? (get answer 1)))) :typing-observation
                    (and (vector? answer) (= :review (get answer 0)))
                    (proposal-level-error (get answer 1))
                    (and (vector? answer) (= :proposals (get answer 0)))
                    (proposal-level-errors (get answer 1))
                    (and (sequential? answer) (= :fill (first answer))
                         (not (lifecycle/verdict? answer))) :fill-review))
      :written (when-not (written-entry? entry) :pattern-writer)
      :no-answer (when-not (decline-entry? entry) :no-answer)
      ;; The bit distinguishes a return after work from an immediate return.
      :returned (cond
                  (not (and (vector? entry) (= 3 (count entry))
                            (vector? (nth entry 1)) (boolean? (nth entry 2)))) :return-held-result
                  (malformed-decline? (second entry)) :no-answer)
      :proposals (or (proposal-level-errors (get entry 3))
                     (when-not (proposal-batch? entry) :proposals))
      :conditions (let [judged (second entry)]
                    (when-not (and (list-at-preamble? trail index) (vector? entry) (= 2 (count entry))
                                   (nil? (lifecycle/list-issue judged (:text-hash judged))))
                      :conditions))
      nil)))

(defn- stamp-place
  "Where SituatedRetyping.stamp at 761fc87acf can write a FitQuestion:
   :data for a fit or none-fits note, :answer for the fourth place of an
   unjudged answer, nil when the entry holds none."
  [entry]
  {:pre []}
  (let [data (get entry 1)
        answer (get entry 3)]
    (case (get entry 0)
      :fitted (if (and (map? data) (contains? data :asked)) :data nil)
      :none-fits (if (and (map? data) (contains? data :asked)) :data nil)
      :rejected (if (and (vector? answer) (= 4 (count answer)) (= :unjudged (get answer 0))) :answer nil)
      nil)))

(defn- stamp-at [entry place]
  {:pre []}
  (case place
    :data (get (get entry 1) :asked)
    :answer (get (get entry 3) 3)
    nil))

(defn- with-stamp [entry place stamp]
  {:pre [(vector? entry)]}
  (case place
    :data (assoc entry 1 (assoc (get entry 1) :asked stamp))
    :answer (assoc entry 3 (assoc (get entry 3) 3 stamp))
    entry))

(defn- note-asks? [note]
  {:pre []}
  (and (map? note) (contains? note :asked)))

(defn- batch-asks? [pairs]
  {:pre []}
  (let [notes (if (sequential? pairs) (vec pairs) [])
        i 0]
    ^{:decreases (-' (count notes) i)}
    (loop [i i]
      (and (< i (count notes))
           (or (note-asks? (get (get notes i) 0)) (recur (inc' i)))))))

(defn- misplaced-question?
  "A FitQuestion outside the three places that SituatedRetyping.stamp
   writes. A fit note inside a rejected answer is never stamped."
  [entry]
  {:pre []}
  (let [tag (get entry 0)
        action (get entry 1)
        answer (get entry 3)]
    (cond
      (and (not (contains? #{:fitted :none-fits} tag)) (note-asks? (get entry 1))) true
      (not= :rejected tag) false
      (and (vector? answer) (= :fit (get answer 0))) (note-asks? (get answer 1))
      (and (vector? answer) (= :batch (get answer 0))) (batch-asks? (get answer 1))
      (and (vector? answer) (= :unjudged (get answer 0)) (< 3 (count answer)))
      (not (and (= 4 (count answer)) (vector? action) (= :fit-row (get action 0))
                (= :refused-before (get entry 2))))
      :else false)))

(defn- question-pair? [pair]
  {:pre []}
  (and (vector? pair) (= 2 (count pair)) (string? (get pair 0)) (string? (get pair 1))))

(defn- pairs-once?
  "No pair twice. The pairs are read by name, then by hash, so that no set
   holds a vector."
  [pairs]
  {:pre [(vector? pairs) (every? question-pair? pairs)]}
  (let [i 0]
    ^{:decreases (-' (count pairs) i)}
    (loop [i i seen {}]
      (if (= i (count pairs))
        true
        (let [pattern-name (get (get pairs i) 0)
              pattern-hash (get (get pairs i) 1)
              hashes (if (contains? seen pattern-name) (get seen pattern-name) #{})]
          (if (contains? hashes pattern-hash)
            false
            (recur (inc' i) (assoc seen pattern-name (conj hashes pattern-hash)))))))))

(defn- statement-fault-fill?
  "SituatedRetyping.fault at 761fc87acf on a saved fill: this row, the
   audit's text, a recorded mismatch and a diagnosis of the statement."
  [entry id text-hash]
  {:pre []}
  (and (vector? entry) (= :fill (get entry 0))
       (= id (get (get entry 2) :hole-id))
       (= :recorded-mismatch (get (get entry 2) :value))
       (= text-hash (get (get entry 6) :text-hash))
       (= :statement (get (get (get (get entry 6) :review) :diagnosis) :fault))))

(defn- latest-fault
  "SituatedRetyping.faultEpoch over the entries before position index."
  [trail index id text-hash]
  {:pre [(vector? trail) (integer? index) (<= 0 index) (<= index (count trail))]}
  (let [i index]
    ^{:decreases i}
    (loop [i i]
      (if (pos? i)
        (if (statement-fault-fill? (get trail (-' i 1)) id text-hash) (-' i 1) (recur (-' i 1)))
        nil))))

(defn- stamp-row [entry]
  {:pre []}
  (if (= :rejected (get entry 0))
    (get (get entry 1) 1)
    (get (get entry 1) :row)))

(defn- stamp-hash [entry]
  {:pre []}
  (if (= :rejected (get entry 0))
    (get (get (get entry 3) 1) :text-hash)
    (get (get entry 1) :text-hash)))

(defn- stamp-error
  "LifecycleClick.FitQuestion as saved: the unjudged pairs in library
   order, no pair twice, and the latest statement fault before the entry."
  [trail index entry stamp]
  {:pre [(vector? trail) (integer? index)]}
  (let [pairs (get stamp :unjudged)]
    (cond
      (nil? stamp) :question-nil
      (not (map? stamp)) :question-form
      (not (contains? stamp :fault)) :question-fault-missing
      (not= #{:unjudged :fault} (set (keys stamp))) :question-form
      (not (and (vector? pairs) (every? question-pair? pairs))) :question-text
      (not (pairs-once? pairs)) :question-pair-twice
      (not= (get stamp :fault) (latest-fault trail index (stamp-row entry) (stamp-hash entry))) :question-fault
      :else nil)))

(defn- question-error
  "SituatedRetyping.stamp at 761fc87acf writes only on a fit judged not to
   fit, a none-fits and a repeated request's unjudged answer. No stamp is
   accepted: it is unknown, never filled in."
  [trail index entry]
  {:pre [(vector? trail) (integer? index)]}
  (let [place (stamp-place entry)]
    (cond
      (misplaced-question? entry) :question-place
      (nil? place) nil
      (and (= :fitted (get entry 0)) (= :fits (get entry 2))) :question-on-fits
      (and (= :fitted (get entry 0)) (not= :does-not (get entry 2))) :question-place
      :else (stamp-error trail index entry (stamp-at entry place)))))

(defn- first-trail-error [id saved]
  ;; Keep the existing precedence across checks, then the earliest entry
  ;; failing that check. Report the same zero-based position on both paths.
  (let [errors (keep-indexed (fn [index entry]
                               (when-let [reason (or (trail-error id (:trail saved) index entry (:splits saved))
                                                     (question-error (:trail saved) index entry))]
                                 {:refusal reason :entry index}))
                             (:trail saved))
        by-check (group-by :refusal errors)]
    (some #(first (get by-check %))
          [:fill-assumptions :fill-statement :fill-observation :fill-review :not-done :fit-comparison :fit-judgment
           :typing-omissions :judge-words :typing-observation :return-held-result :length-ending :part-refuted :skim :conditions :invalid-split-cost-level :mixed-split-cost-levels :proposals :operator-answer :no-answer :pattern-writer :naming
           :question-place :question-on-fits :question-nil :question-form :question-fault-missing :question-text
           :question-pair-twice :question-fault])))

(defn- saved-error [id saved]
  (let [mission (:mission saved)]
    (cond
      (and (map? saved) (contains? saved :current)) :current
      (not (map? mission)) :mission
      (not= id (get-in mission [:entry :id])) :entry-id
      (not (vector? (:rows mission))) :rows
      ;; LifecycleClick's account of settled rows assumes unique IDs, and
      ;; resume does not check them.
      (not (or (empty? (:rows mission))
               (apply distinct? (map #(get-in % [:hole :id]) (:rows mission))))) :row-ids
      (not (vector? (:trail saved))) :trail
      (not (vector? (:splits saved []))) :splits
      :else (first-trail-error id saved))))

(defn- patterns? [patterns]
  (and (vector? patterns)
       (every? (fn [{:keys [pattern row-id] :as p}]
                 (and (map? p) (string? row-id)
                      (vector? pattern) (= 2 (count pattern)) (every? string? pattern)))
               patterns)))

(defn- read-form [text]
  (let [eof (Object.)
        opts {:eof eof}]
    (with-open [reader (PushbackReader. (StringReader. text))]
      (let [value (edn/read opts reader)]
        (if (or (identical? eof value)
                (not (identical? eof (edn/read opts reader))))
          {:refusal :one-form}
          {:value value})))))

(defn- shape
  "Compare EDN values including collection kinds, even inside keys and sets.
   Clojure equality alone would equate lists with vectors."
  [x]
  (cond
    (map? x) [:map (into {} (map (fn [[k v]] [(shape k) (shape v)])) x)]
    (set? x) [:set (into #{} (map shape) x)]
    (vector? x) [:vector (mapv shape x)]
    (list? x) [:list (mapv shape x)]
    :else [(class x) x]))

(defn- same-saved?
  "Compare the full histories without expanding shared prefixes. A pair
   of entries already compared can be skipped only for those same objects."
  [left right]
  (let [seen (IdentityHashMap.)]
    (letfn [(same-entry? [x y]
              (or (identical? x y)
                  (and (some? y) (identical? y (.get seen x)))
                  (and (map? x) (map? y)
                       (= (shape (dissoc x :original)) (shape (dissoc y :original)))
                       (same-state? (:original x) (:original y))
                       (do (.put seen x y) true))))
            (same-state? [a b]
              (or (identical? a b)
                  (and (map? a) (map? b)
                       (= (shape (dissoc a :splits)) (shape (dissoc b :splits)))
                       (= (contains? a :splits) (contains? b :splits))
                       (vector? (:splits a [])) (vector? (:splits b []))
                       (= (count (:splits a)) (count (:splits b)))
                       (every? true? (map same-entry? (:splits a) (:splits b))))))]
      (same-state? left right))))

(defn- same-value? [left right]
  (and (= (shape (dissoc left :saved)) (shape (dissoc right :saved)))
       (same-saved? (:saved left) (:saved right))))

(defn- split-error
  "ended-at is the position of the first accepted note that lists this
   split, or nil. A note can only end a split made before it."
  [id trail entry ended-at]
  (let [{:keys [original proposal accepted posteriors]} entry
        {:keys [mission trail-count]} original
        level-error (proposal-level-error proposal)]
    (cond
      (and (map? entry) (not (boolean? (:ended entry)))) :split-ended
      (not (and (map? entry) (= #{:original :proposal :accepted :posteriors :ended} (set (keys entry)))
                (map? original) (= #{:mission :trail-count} (set (keys original))))) :split-form
      (not (and (integer? trail-count) (<= 0 trail-count (count trail)))) :split-trail-count
      ;; The same checks as the saved mission itself.
      (saved-error id {:mission mission :trail []}) :split-mission
      level-error level-error
      (not (split/proposal? proposal)) :split-proposal
      (not (boolean? accepted)) :split-accepted
      (not= (some? ended-at) (:ended entry)) :split-ended
      (and (some? ended-at) (< ended-at trail-count)) :split-ended
      (not (and (vector? posteriors) (= (count posteriors) (count (:parts proposal)))
                (every? rational? posteriors))) :split-posteriors)))

(defn- record-mark-positions [first-ended places position]
  (let [i 0]
    ^{:decreases (-' (count places) i)}
    (loop [i i first-ended first-ended]
      (if (= i (count places))
        first-ended
        (let [place (get places i)]
          (recur (inc' i) (if (contains? first-ended place)
                            first-ended
                            (assoc first-ended place position))))))))

(defn- first-ended-at [trail]
  (let [i 0]
    ^{:decreases (-' (count trail) i)}
    (loop [i i positions {}]
      (if (= i (count trail))
        positions
        (let [entry (get trail i)
              note (get entry 1)
              accepted (and (= :part-refuted (get entry 0)) (nil? (:reason note)))]
          (recur (inc' i) (if accepted (record-mark-positions positions (:ended note) i) positions)))))))

(defn- ended-before? [first-ended split trail-count]
  (let [position (get first-ended split)]
    (and (some? position) (< position trail-count))))

(defn- restore-prefix [variants first-ended trail-count]
  ;; Each split has at most two immutable objects. All versions share
  ;; its original, which is reconstructed once at its own trail length.
  (let [i 0]
    ^{:decreases (-' (count variants) i)}
    (loop [i i restored []]
      (if (= i (count variants))
        restored
        (recur (inc' i) (conj restored (get-in variants [i (if (ended-before? first-ended i trail-count) 1 0)])))))))

(defn- restore-original [trail variants first-ended {:keys [mission trail-count]}]
  {:mission mission :trail (mapv (fn [i] (get trail i)) (range trail-count))
   :splits (restore-prefix variants first-ended trail-count)})

(defn- split-history
  "Keep original missions by reference. An original uses only earlier
   splits and marks strictly before its own trail length (Refuted.recorded
   at 6c69a2b116). Verify the complete in-memory originals before writing."
  [id saved writing?]
  (let [trail (:trail saved)
        entries (:splits saved)
        first-ended (first-ended-at trail)
        i 0]
    ^{:decreases (-' (count entries) i)}
    (loop [i i variants [] compacted []]
      (if (= i (count entries))
        {:saved (if (zero? i) saved
                    (assoc saved :splits (if writing? compacted
                                            (restore-prefix variants first-ended (count trail)))))}
        (let [entry (get entries i)
              original (:original entry)
              reference (if writing?
                          {:mission (:mission original)
                           :trail-count (when (vector? (:trail original)) (count (:trail original)))}
                          original)
              compact (if (and writing? (map? entry) (contains? entry :original))
                        (assoc entry :original reference)
                        entry)
              invalid-original (and writing? (map? entry) (contains? entry :original)
                                    (not (and (map? original)
                                              (= #{:mission :trail :splits} (set (keys original)))
                                              (vector? (:trail original)))))
              invalid (if invalid-original :split-history
                          (split-error id trail compact (get first-ended i)))]
          (if invalid
            {:refusal invalid :split i}
            (let [restored (restore-original trail variants first-ended reference)]
              (if (and writing? (not (same-saved? original restored)))
                {:refusal :split-history :split i}
                (let [standing (assoc (assoc compact :original restored) :ended false)
                      ended (assoc standing :ended true)]
                  (recur (inc' i) (conj variants [standing ended])
                         (if writing? (conj compacted compact) compacted)))))))))))

;; The unjudged pairs of a FitQuestion on disk (SHAPE-item4 section 1, as
;; answered). :questions holds {:pairs whole} or {:of n :without positions},
;; n being an earlier whole list and the positions ascending. A stamp in
;; the trail holds {:list n :fault f}. Split histories keep trail lengths,
;; not entries, so the stamps they hold are those of the trail itself.

(defn- left-out
  "The positions of whole missing from part, when part is whole with some
   pairs left out in the same order, otherwise nil. Pairs do not repeat."
  [whole part]
  {:pre [(vector? whole) (vector? part)]}
  (let [i 0 j 0]
    ^{:decreases (-' (count whole) i)}
    (loop [i i j j out []]
      (cond
        (= i (count whole)) (if (and (= j (count part)) (pos? (count out))) out nil)
        (and (< j (count part)) (= (get whole i) (get part j))) (recur (inc' i) (inc' j) out)
        :else (recur (inc' i) j (conj out i))))))

(defn- equal-list [lists part]
  {:pre [(vector? lists)]}
  (let [k 0]
    ^{:decreases (-' (count lists) k)}
    (loop [k k]
      (cond
        (= k (count lists)) nil
        (= part (get lists k)) k
        :else (recur (inc' k))))))

(defn- shortened [records lists part]
  {:pre [(vector? records) (vector? lists)]}
  (let [k 0]
    ^{:decreases (-' (count records) k)}
    (loop [k k]
      (if (= k (count records))
        nil
        (let [out (if (contains? (get records k) :pairs) (left-out (get lists k) part) nil)]
          (if (some? out) {:of k :without out} (recur (inc' k))))))))

(defn- add-list [written record part]
  {:pre [(map? written)]}
  (let [n (count (get written :lists))
        listed (assoc written :lists (conj (get written :lists) part))]
    (assoc (assoc listed :records (conj (get written :records) record)) :number n)))

(defn- file-list
  "The number of part on disk. An equal list is written once; a list that
   an earlier whole list holds in order is written as its number and the
   positions left out; any other list is written whole."
  [written part]
  {:pre [(map? written) (vector? part)]}
  (let [same (equal-list (get written :lists) part)
        trimmed (if (nil? same) (shortened (get written :records) (get written :lists) part) nil)]
    (cond
      (some? same) (assoc written :number same)
      (some? trimmed) (add-list written trimmed part)
      :else (add-list written {:pairs part} part))))

(defn- filed-trail
  "The trail with each stamp's pairs replaced by their list's number, and
   the lists. The stamps were checked before."
  [trail]
  {:pre [(vector? trail)]}
  (let [i 0]
    ^{:decreases (-' (count trail) i)}
    (loop [i i written {:records [] :lists [] :number nil} out []]
      (if (= i (count trail))
        {:trail out :questions (get written :records)}
        (let [entry (get trail i)
              place (stamp-place entry)
              stamp (stamp-at entry place)
              filed (if (some? place) (file-list written (get stamp :unjudged)) written)]
          (recur (inc' i) filed
                 (if (some? place)
                   (conj out (with-stamp entry place {:list (get filed :number) :fault (get stamp :fault)}))
                   (conj out entry))))))))

(defn- ascending-positions? [positions]
  {:pre [(vector? positions)]}
  (let [i 1]
    ^{:decreases (-' (count positions) i)}
    (loop [i i]
      (or (>= i (count positions))
          (and (< (get positions (-' i 1)) (get positions i)) (recur (inc' i)))))))

(defn- kept-pairs [whole positions]
  ;; positions are ascending and inside whole.
  {:pre [(vector? whole) (vector? positions)]}
  (let [i 0 j 0]
    ^{:decreases (-' (count whole) i)}
    (loop [i i j j kept []]
      (cond
        (= i (count whole)) kept
        (and (< j (count positions)) (= i (get positions j))) (recur (inc' i) (inc' j) kept)
        :else (recur (inc' i) j (conj kept (get whole i)))))))

(defn- short-list-error [records lists k record]
  {:pre [(vector? records) (vector? lists) (integer? k)]}
  (let [base (get record :of)
        positions (get record :without)]
    (cond
      (not (and (natural? base) (< base k))) :question-number
      (not (contains? (get records base) :pairs)) :question-base
      (not (and (vector? positions) (every? natural? positions))) :questions
      (not (ascending-positions? positions)) :question-order
      (not (every? (fn [position] (< position (count (get lists base)))) positions)) :question-position
      (= 0 (count positions)) :question-list-twice
      :else nil)))

(defn- file-lists
  "The lists of :questions, whole, or a refusal naming the list."
  [records]
  {:pre [(vector? records)]}
  (let [k 0]
    ^{:decreases (-' (count records) k)}
    (loop [k k lists []]
      (if (= k (count records))
        {:lists lists}
        (let [record (get records k)
              whole (and (map? record) (= #{:pairs} (set (keys record))) (vector? (get record :pairs)))
              trimmed (and (map? record) (= #{:of :without} (set (keys record))))
              error (cond
                      whole nil
                      trimmed (short-list-error records lists k record)
                      :else :questions)
              part (cond
                     (some? error) nil
                     whole (get record :pairs)
                     :else (kept-pairs (get lists (get record :of)) (get record :without)))]
          (cond
            (some? error) {:refusal error :question k}
            (some? (equal-list lists part)) {:refusal :question-list-twice :question k}
            :else (recur (inc' k) (conj lists part))))))))

(defn- opened-stamp
  "A stamp as the file holds it, with its list put back, or a refusal."
  [lists stamp]
  {:pre [(vector? lists)]}
  (let [n (get stamp :list)]
    (cond
      (nil? stamp) {:refusal :question-nil}
      (not (map? stamp)) {:refusal :question-form}
      (not (contains? stamp :fault)) {:refusal :question-fault-missing}
      (not= #{:list :fault} (set (keys stamp))) {:refusal :question-form}
      (not (and (natural? n) (< n (count lists)))) {:refusal :question-number}
      :else {:stamp {:unjudged (get lists n) :fault (get stamp :fault)} :number n})))

(defn- unused-list [lists used]
  {:pre [(vector? lists) (set? used)]}
  (let [k 0]
    ^{:decreases (-' (count lists) k)}
    (loop [k k]
      (cond
        (= k (count lists)) nil
        (contains? used k) (recur (inc' k))
        :else k))))

(defn- opened-trail
  "The trail with each stamp's list put back and whether it held a stamp,
   or a refusal naming the entry or the list."
  [trail lists]
  {:pre [(vector? trail) (vector? lists)]}
  (let [i 0]
    ^{:decreases (-' (count trail) i)}
    (loop [i i used #{} out []]
      (if (= i (count trail))
        (let [unused (unused-list lists used)]
          (cond
            (some? unused) {:refusal :question-unused :question unused}
            :else {:trail out :stamped (pos? (count used))}))
        (let [entry (get trail i)
              place (stamp-place entry)
              opened (if (some? place) (opened-stamp lists (stamp-at entry place)) nil)]
          (cond
            (nil? place) (recur (inc' i) used (conj out entry))
            (contains? opened :refusal) {:refusal (get opened :refusal) :entry i}
            :else (recur (inc' i) (conj used (get opened :number))
                         (conj out (with-stamp entry place (get opened :stamp))))))))))

(defn- opened-saved
  "The saved value with its stamps' lists put back from :questions, or a
   refusal. Without stamps the value is returned unchanged."
  [value]
  {:pre [(map? value)]}
  (let [saved (get value :saved)
        records (get value :questions)
        listed (cond
                 (not (contains? value :questions)) {:lists []}
                 (and (vector? records) (pos? (count records))) (file-lists records)
                 :else {:refusal :questions})
        opened (if (and (contains? listed :lists) (map? saved) (vector? (get saved :trail)))
                 (opened-trail (get saved :trail) (get listed :lists))
                 nil)]
    (cond
      (contains? listed :refusal) listed
      (nil? opened) {:saved saved}
      (contains? opened :refusal) opened
      (not (get opened :stamped)) {:saved saved}
      :else {:saved (assoc saved :trail (get opened :trail))})))

(defn decode
  "Return the saved state and patterns or {:file filename :refusal check}.
   A fill with a non-string statement gives :fill-statement and its
   zero-based :entry position on decode and encode."
  [filename text]
  (let [failure (fn [check] {:file filename :refusal check})]
    (try
      (let [{:keys [value refusal]} (read-form text)
            {:keys [form mission-id patterns]} value]
        (cond
          refusal (failure refusal)
          (not (map? value)) (failure :envelope)
          (not= marker form) (failure :form)
          (not= #{:form :mission-id :saved :patterns} (set (keys (dissoc value :questions)))) (failure :envelope)
          (not (valid-id? mission-id)) (failure :mission-id)
          (not= filename (str mission-id ".edn")) (failure :filename)
          (not (patterns? patterns)) (failure :patterns)
          :else (let [opened (opened-saved value)
                      saved (:saved opened)]
                  (if (:refusal opened)
                    (assoc opened :file filename)
                    (if-let [check (saved-error mission-id saved)]
                      (if (map? check) (assoc check :file filename) (failure check))
                      (let [result (split-history mission-id saved false)]
                        (if (:refusal result)
                          (assoc result :file filename)
                          (assoc result :patterns patterns))))))))
      (catch Exception _ (failure :edn)))))

(defn- print-form [value]
  (binding [*print-length* nil *print-level* nil *print-meta* false
            *print-namespace-maps* false *print-dup* false *print-readably* true]
    (pr-str value)))

(defn encode
  "Return EDN text or {:mission-id id :refusal check}. Verify the text using
   the same decoder as the directory reader before returning it."
  [id saved patterns]
  (let [failure (fn [check] {:mission-id id :refusal check})
        check (saved-error id saved)]
    (cond
      (not (valid-id? id)) (failure :mission-id)
      check (if (map? check) (assoc check :mission-id id) (failure check))
      (not (patterns? patterns)) (failure :patterns)
      :else
      (try
        (let [compact (split-history id saved true)]
          (if (:refusal compact)
            (assoc compact :mission-id id)
            (let [filed (filed-trail (:trail (:saved compact)))
                  envelope {:form marker :mission-id id :saved (:saved compact) :patterns patterns}
                  text (print-form (if (empty? (:questions filed))
                                     envelope
                                     (assoc (assoc envelope :saved (assoc (:saved compact) :trail (:trail filed)))
                                            :questions (:questions filed))))]
              (if (and (.canEncode (.newEncoder StandardCharsets/UTF_8) text)
                       (same-value? {:saved saved :patterns patterns} (decode (str id ".edn") text)))
                text
                (failure :round-trip)))))
        (catch Exception _ (failure :round-trip))))))

(defn- read-decoded [^Path path filename decoder]
  (try
    (let [bytes (Files/readAllBytes path)
          text (str (.decode (.newDecoder StandardCharsets/UTF_8) (ByteBuffer/wrap bytes)))]
      (decoder filename text))
    (catch CharacterCodingException _ {:file filename :refusal :utf-8})
    (catch IOException _ {:file filename :refusal :read})))

(defn- read-file [path filename]
  (read-decoded path filename decode))

(defn- collect-file [store ^Path path]
  (let [filename (str (.getFileName path))]
    (cond
      (str/starts-with? filename ".") store
      (not (str/ends-with? filename ".edn")) (update store :ignored conj filename)
      :else
      (let [result (read-file path filename)]
        (if-let [saved (:saved result)]
          (let [id (get-in saved [:mission :entry :id])]
            (-> store
                (assoc-in [:saved id] saved)
                (assoc-in [:patterns id] (:patterns result))))
          (update store :failures conj result))))))

(defn read-store
  "Read all visible .edn entries, or an empty store for a missing directory.
   Return :ignored names in order. On any failure return all :failures and
   neither :saved nor :patterns."
  [dir]
  (let [empty-store {:saved {} :patterns {} :ignored []}
        directory (Path/of (str dir) (make-array String 0))]
    (try
      (with-open [stream (Files/newDirectoryStream directory)]
        (let [result (reduce collect-file (assoc empty-store :failures [])
                             (sort (iterator-seq (.iterator stream))))]
          (if (seq (:failures result))
            (assoc (dissoc result :saved :patterns) :refusal :saved-store)
            (dissoc result :failures))))
      (catch NoSuchFileException _ empty-store)
      (catch IOException _ {:refusal :saved-store :failures [{:file (str dir) :refusal :directory}]})
      (catch DirectoryIteratorException _
        {:refusal :saved-store :failures [{:file (str dir) :refusal :directory}]}))))

;; FileLock rejects overlapping locks in one JVM instead of waiting for them.
(defonce ^:private writer-lock (Object.))

(defn- write-temp! [^Path temp ^String text]
  (with-open [channel (FileChannel/open temp (into-array StandardOpenOption
                                                         [StandardOpenOption/WRITE]))]
    (let [buffer (ByteBuffer/wrap (.getBytes text StandardCharsets/UTF_8))]
      (while (.hasRemaining buffer)
        (.write channel buffer))
      (.force channel true))))

(defn- force-directory! [^Path dir]
  (with-open [channel (FileChannel/open dir (into-array StandardOpenOption
                                                        [StandardOpenOption/READ]))]
    (.force channel true)))

(defn- publish! [^Path dir ^Path target filename text value phase reader same?]
  (vreset! phase :temporary-file)
  (let [temp (Files/createTempFile dir ".saved-" ".tmp" (make-array FileAttribute 0))]
    (try
      (vreset! phase :write)
      (write-temp! temp text)
      (vreset! phase :read-back)
      (if (same? value (reader temp filename))
        (do
          (vreset! phase :move)
          (Files/move temp target (into-array StandardCopyOption
                                              [StandardCopyOption/ATOMIC_MOVE
                                               StandardCopyOption/REPLACE_EXISTING]))
          (vreset! phase :force-directory)
          (force-directory! dir)
          (vreset! phase :after-move)
          {:status :written :file filename})
        {:refusal :read-back})
      (finally
        (when-not (#{:force-directory :after-move} @phase)
          (Files/deleteIfExists temp))))))

(defn- compare-and-write! [^Path dir filename old value text phase reader same?]
  (vreset! phase :read)
  (let [target (.resolve dir filename)
        absent? (Files/notExists target (into-array LinkOption [LinkOption/NOFOLLOW_LINKS]))
        current (when-not absent? (reader target filename))]
    (cond
      (:refusal current) current
      (not (same? old current)) {:refusal :stale}
      (same? old value) {:status :unchanged :file filename}
      :else (publish! dir target filename text value phase reader same?))))

(defn- locked-write! [^Path lock-dir ^Path dir filename old value text phase reader same?]
  (vreset! phase :directory)
  (Files/createDirectories lock-dir (make-array FileAttribute 0))
  (vreset! phase :lock)
  (locking writer-lock
    (with-open [channel (FileChannel/open (.resolve lock-dir ".saved-store.lock")
                                          (into-array StandardOpenOption
                                                      [StandardOpenOption/CREATE
                                                       StandardOpenOption/WRITE]))
                _lock (.lock channel)]
      (compare-and-write! dir filename old value text phase reader same?))))

(defn- checked-reader [check]
  (fn [path filename]
    (read-decoded path filename
                  (fn [_ text]
                    (try
                      (let [result (read-form text)
                            invalid (when-not (:refusal result) (check (:value result)))]
                        (if invalid {:refusal (:reason invalid)} result))
                      (catch Exception _ {:refusal :edn}))))))

(defn read-checked
  "Read one UTF-8 EDN value. The check returns nil or a refusal with
   :reason. A missing file is distinct from an unreadable one."
  [file check]
  (let [path (Path/of (str file) (make-array String 0))]
    (if (Files/notExists path (into-array LinkOption [LinkOption/NOFOLLOW_LINKS]))
      {:missing true}
      ((checked-reader check) path (str (.getFileName path))))))

(defn- same-checked? [left right]
  (= (shape left) (shape right)))

(defn write-checked!
  "Publish a checked machine table beside saved/. The frame chooses the
   file's place. Use the mission store's lock and the same atomic write.
   Previous is the value read, or nil for an absent file. Compare the
   classes on read-back, including integers inside collections."
  [root filename previous value check]
  (let [phase (volatile! :encode)
        reader (checked-reader check)]
    (try
      (let [invalid (check value)
            dir (Path/of (str root) (make-array String 0))
            old (when (some? previous) {:value previous})]
        (if invalid
          {:status :refused :refusal (:reason invalid)}
          (let [result (locked-write! (.resolve dir "saved") dir filename old {:value value}
                                      (print-form value) phase reader same-checked?)]
            (if (:refusal result) (assoc result :status :refused) result))))
      (catch Exception _ {:status :refused :refusal @phase}))))

(defn write!
  "Publish the work record's after value and patterns under its ID. A refusal returns the
   entire unsaved value. A :force-directory or :after-move refusal means the
   replacement already happened. Only the chosen entry is compared."
  [dir previous result]
  (let [{:keys [kind id after patterns]} (:record result)]
    (if (not= :work kind)
      {:status :nothing-to-save}
      (let [filename (str id ".edn")
            phase (volatile! :encode)
            refuse (fn [check] {:status :refused :file filename :refusal check :unsaved after :patterns patterns})]
        (try
          (let [text (encode id after patterns)]
            (if-not (string? text)
              (merge (refuse (:refusal text)) (select-keys text [:entry :split]))
              (let [directory (Path/of (str dir) (make-array String 0))
                    old (when (contains? (:saved previous) id)
                          {:saved (get-in previous [:saved id]) :patterns (get-in previous [:patterns id])})
                    outcome (locked-write! directory directory filename old
                                           {:saved after :patterns patterns} text phase read-file same-value?)]
                (if-let [check (:refusal outcome)]
                  (merge (refuse check) (select-keys outcome [:entry :split]))
                  outcome))))
          (catch Exception _ (refuse @phase)))))))
