(ns futon2.aif.wm.lifecycle-click
  "LifecycleClick.SavedOn carries a mission, trail and split history as EDN.
   A click can use several facts with separate citations. Typing goes
   only through LifecycleFirstFit.write. The view is supplied afresh.
   FitNote keeps the full reading and three separate sets of spans.
   The fit judge and the statement judge may differ. A saved fit keeps
   the judge's reply. Only an independent positive judgment can support
   typing. A typing records the judge's stated verdict and omissions
   beside the breadcrumb's effective verdict, the missing facts and the
   partial coverage and the judge's exact words. A typing cannot drop
   an outstanding fact. A fill names its assumptions in order and earns
   credit only when its needs are settled. A worker's not-done report lowers belief
   once per application and keeps the hash of the row's saved reading.
   The caller must not submit one report twice:
   the receipt is retained without checking for reuse."
  (:refer-clojure :exclude [apply next update])
  (:require [clojure.set :as set]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.learned-preferences :as preferences]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.saved-name :as name]))

(defn append-passive
  "LifecycleClick.appendPassive. Keep all earlier indices and the mission."
  [saved entry]
  {:pre [(map? saved) (vector? (:trail saved)) (vector? entry)]}
  (assoc saved :trail (conj (:trail saved) entry)))

(defn append-return
  "LifecycleClick.appendReturn at 82cecabe99. Each return records whether
   this click held an attempt result, even if the reasons repeat."
  [saved reasons held-result]
  (append-passive saved [:returned reasons held-result]))

(defn goals
  "JudgedList.goals. A tick records what the file says, not a held fact."
  [judged]
  (let [conditions (vec (:conditions judged)) i 0]
    ^{:decreases (-' (count conditions) i)}
    (loop [i i facts #{}]
      (if (= i (count conditions))
        facts
        (let [condition (get conditions i)]
          (recur (inc' i) (if (:ticked condition) facts (conj facts (:fact condition)))))))))

(defn- quoted-condition? [{:keys [words place ticked] :as condition}]
  (and (map? condition) (= #{:words :place :ticked :fact} (set (keys condition)))
       (string? words) (boolean? ticked)
       (vector? place) (= 2 (count place)) (every? integer? place)))

(defn- judged-list? [{:keys [text-hash lister judge receipt conditions] :as judged}]
  (and (map? judged) (= #{:text-hash :lister :judge :receipt :conditions} (set (keys judged)))
       (every? string? [text-hash lister judge receipt])
       (vector? conditions) (every? quoted-condition? conditions)))

(defn- quoted-fact [condition]
  (:fact condition))

(defn list-issue
  "JudgedList.issue and enough. Only the carrier is checked here beyond
   the Lean's tests. The seats own the quotations and their byte spans."
  [{:keys [lister judge conditions] :as judged} text-hash]
  {:pre [(string? text-hash)]}
  (cond
    (not (judged-list? judged)) :invalid-conditions
    (not= text-hash (:text-hash judged)) :wrong-text
    (empty? lister) :unnamed-lister
    (empty? judge) :unnamed-judge
    (= lister judge) :same-seat
    (not= (count conditions) (count (set (mapv quoted-fact conditions)))) :duplicate-fact
    (empty? (goals judged)) :no-open-condition
    :else nil))

(defn fresh-for
  "LifecycleClick.freshFor. Start with one row and no held facts."
  [input goal]
  (let [mission (start/start input)]
    (if (:refusal mission)
      mission
      (let [id (get-in mission [:rows 0 :hole :id])]
        {:mission (assoc mission :want-of {id goal}) :trail [] :splits []}))))

(defn fresh
  "LifecycleClick.fresh and freshGoal. Start with the caller's single fact."
  [input fact]
  (fresh-for input #{fact}))

(defn reanchor
  "LifecycleClick.reanchor. New bytes reset an untyped row's place.
   A move alone replaces its reading and keeps the span. Typed and
   filled rows retain their place, as does a receipt change alone."
  [input row]
  (let [reading (get-in row [:hole :place :reading])
        incoming (:text input)]
    (cond
      (not= :untyped (get-in row [:hole :typing :kind])) row
      (not= (:content-sha256 reading) (:content-sha256 incoming))
      (assoc-in row [:hole :place] (get-in (start/row input) [:hole :place]))
      (not= (get-in reading [:source :path]) (get-in incoming [:source :path]))
      (assoc-in row [:hole :place :reading] incoming)
      :else row)))

(defn- reanchor-rows [input rows]
  (let [rows (vec rows) i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i out []]
      (if (= i (count rows))
        out
        (recur (inc' i) (conj out (reanchor input (get rows i))))))))

(defn refresh
  "LifecycleClick.refresh at 76b03d7271. Compare each row with the
   incoming reading. Keep the goals and the whole trail. A re-anchored
   row reads only judgments on its current text."
  [input saved]
  (let [mission (get saved :mission)]
    (assoc saved :mission (assoc mission :rows (reanchor-rows input (get mission :rows))))))

(defn- pattern-writer-pair? [pair]
  (and (vector? pair) (= 2 (count pair))
       (vector? (first pair)) (= 2 (count (first pair)))
       (every? string? (first pair)) (string? (second pair))))

(defn- unwritten-entry? [entry]
  (let [tag (nth entry 0 nil) data (nth entry 1 nil)]
    (and (= :written tag)
         (not (and (vector? (:patterns data))
                   (every? pattern-writer-pair? (:patterns data)))))))

(defn writing-error
  "A bare key in an old :written entry cannot establish who wrote it.
   Refuse the save by trail position before making a decision."
  [saved]
  (let [trail (vec (:trail saved)) i 0]
    ^{:decreases (-' (count trail) i)}
    (loop [i i]
      (cond
        (= i (count trail)) nil
        (unwritten-entry? (get trail i)) [:missing-pattern-writer i]
        :else (recur (inc' i))))))

(defn- nil-fit-question? [entry]
  (case (first entry)
    (:fitted :none-fits)
    (let [data (get entry 1)]
      (and (map? data) (contains? data :asked) (nil? (:asked data))))
    :rejected
    (let [answer (get entry 3)]
      (and (vector? answer) (= :unjudged (first answer))
           (contains? answer 3) (nil? (get answer 3))))
    false))

(defn- question-error [trail]
  (let [entries (vec trail) n (count entries) i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (when (< i n)
        (if (nil-fit-question? (get entries i))
          [:invalid-fit-question i]
          (recur (inc' i)))))))

(defn save-error
  "Check split end marks, saved pattern writers and explicit question stamps."
  [saved]
  {:pre [(map? saved)]}
  (let [entries (:splits saved) n (count entries) i 0]
    ^{:decreases (-' n i)}
    (loop [i 0]
      (cond
        (= i n) (or (writing-error saved) (question-error (:trail saved)))
        (boolean? (:ended (get entries i))) (recur (inc' i))
        :else [:split-ended i]))))

(defn- preamble? [entry named?]
  {:pre [(vector? entry) (boolean? named?)]}
  (case (first entry)
    (:skim :operator-answer :naming) true
    :length-reached (or (= [:length-reached 1 false false [] false] entry)
                        (= [:length-reached 1 false false [] true] entry))
    :returned (and named? (= [:returned name/purpose false] entry))
    false))

(defn preamble-size
  "LifecycleClick.preamble. Skip leading readings and naming turns."
  [trail]
  {:pre [(vector? trail)]}
  (let [i 0]
    ^{:decreases (-' (count trail) i)}
    (loop [i i named? false]
      (let [entry (get trail i)]
        (if (and (< i (count trail)) (preamble? entry named?))
          (recur (inc' i) (or named? (= :naming (first entry))))
          i)))))

(defn begun?
  "LifecycleClick.begun. An empty saved trail retains its original meaning."
  [saved]
  {:pre [(or (nil? saved) (and (map? saved) (vector? (:trail saved))))]}
  (and (some? saved)
       (let [trail (:trail saved)]
         (or (empty? trail) (< (preamble-size trail) (count trail))))))

(defn resume
  "LifecycleClick.resumeOn. A usable list may start a mission after its
   preamble. A begun save retains its original goals."
  ([input fact saved]
   {:pre [(map? input)]}
   (resume input fact saved nil))
  ([input fact saved judged]
   {:pre [(map? input)]}
   (let [error (when saved (save-error saved))
         issue (cond
                 (nil? judged) :no-list
                 (begun? saved) :already-saved
                 :else (list-issue judged (get-in input [:text :content-sha256])))
         initial (cond
                   error {:refusal error}
                   (nil? issue) (assoc (fresh-for input (goals judged))
                                       :trail (conj (get saved :trail []) [:conditions judged]))

                   saved (refresh input (assoc saved :splits (or (:splits saved) [])))

                   (= :invalid-conditions issue) {:refusal issue}
                   (nil? fact) {:refusal [:missing-fact (:id input)]}
                   :else (fresh input fact))]
     (if (:refusal initial)
       initial
       {:saved initial}))))

(defn finish
  "LifecycleClick.finish. Credit precisely the facts held now, including
   stated facts and shared goals of credited rows."
  [saved]
  (fit/facts (:mission saved)))

(defn- goal [saved row]
  (get-in saved [:mission :want-of (get-in row [:hole :id])] #{}))

(defn settled?
  "LifecycleClick.settled. A row is credited or its nonempty goal is held."
  ([saved row] (settled? saved row (fit/credit (:mission saved))))
  ([_saved row credit] (contains? (:settled credit) row)))

(defn- all-settled? [saved rows credit]
  {:pre [(vector? rows)]}
  (let [i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i]
      (cond
        (= i (count rows)) true
        (let [r (get rows i)]
          (or (not= :in-scope (:scope r)) (settled? saved r credit))) (recur (inc' i))
        :else false))))

(defn delivered
  "LifecycleClick.delivered. Every in-scope row must be settled."
  [saved]
  (all-settled? saved (vec (get-in saved [:mission :rows])) (fit/credit (:mission saved))))

(defn- witness-ids [saved rows credit fact]
  {:pre [(vector? rows)]}
  (let [i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i ids []]
      (if (= i (count rows))
        ids
        (let [r (get rows i)]
          (recur (inc' i)
                 (if (and (contains? (:credited credit) r) (contains? (goal saved r) fact))
                   (conj ids (get-in r [:hole :id]))
                   ids)))))))

(defn sources
  "LifecycleClick.sources for a listed, settled row. Give each wanted fact
   its stated source first, otherwise the ids of all credited witnesses in
   row order. Return nil outside the theorem's premises. Store nothing."
  [saved row]
  (let [mission (:mission saved)
        credit (fit/credit mission)]
    (when (settled? saved row credit)
      (let [stated (:stated mission) rows (vec (:rows mission))
            facts (vec (goal saved row)) i 0]
        ^{:decreases (-' (count facts) i)}
        (loop [i i out {}]
          (if (= i (count facts))
            out
            (let [fact (get facts i)]
              (recur (inc' i)
                     (assoc out fact (if (contains? stated fact)
                                       :stated
                                       (witness-ids saved rows credit fact)))))))))))

(declare beats)

(defn- row-position
  "Index of the first row with this id, or the row count when none has it."
  [rows id]
  {:pre [(vector? rows)]}
  (let [i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i]
      (cond
        (= i (count rows)) i
        (= id (get-in (get rows i) [:hole :id])) i
        :else (recur (inc' i))))))

(defn- candidate-ids
  "Ids of the first n rows that are in scope and typed."
  [rows n]
  {:pre [(vector? rows) (integer? n) (<= 0 n) (<= n (count rows))]}
  (let [i 0]
    ^{:decreases (-' n i)}
    (loop [i i ids #{}]
      (if (= i n)
        ids
        (let [r (get rows i)]
          (recur (inc' i)
                 (if (and (= :in-scope (:scope r))
                          (not= :untyped (get-in r [:hole :typing :kind])))
                   (conj ids (get-in r [:hole :id]))
                   ids)))))))

(defn- filled-ids
  "Ids of the filled rows among the first n rows."
  [rows n]
  {:pre [(vector? rows) (integer? n) (<= 0 n) (<= n (count rows))]}
  (let [i 0]
    ^{:decreases (-' n i)}
    (loop [i i ids #{}]
      (if (= i n)
        ids
        (let [r (get rows i)]
          (recur (inc' i) (if (fit/filled? r) (conj ids (get-in r [:hole :id])) ids)))))))

(defn- needed-ids
  "The needs, in order, that are not met and are candidates."
  [needs met candidates]
  {:pre [(vector? needs)]}
  (let [i 0]
    ^{:decreases (-' (count needs) i)}
    (loop [i i ids []]
      (if (= i (count needs))
        ids
        (let [id (get needs i)]
          (recur (inc' i)
                 (if (and (not (contains? met id)) (contains? candidates id)) (conj ids id) ids)))))))

(defn- assumptions [saved row met]
  (let [rows (vec (get-in saved [:mission :rows]))
        position (row-position rows (get-in row [:hole :id]))
        candidates (candidate-ids rows position)
        filled (filled-ids rows position)
        needed (needed-ids (vec (:needs row)) met candidates)
        i 0]
    ^{:decreases (-' (count needed) i)}
    (loop [i i seen #{} allowed #{} result []]
      (if (= i (count needed))
        result
        (let [id (get needed i)
              win (if (contains? seen id)
                    (contains? allowed id)
                    (or (contains? filled id) (beats saved id)))]
          (cond
            (:refusal win) win
            win (recur (inc' i) (conj seen id) (conj allowed id) (conj result id))
            :else (recur (inc' i) (conj seen id) allowed result)))))))

(defn assumed
  "LifecycleClick.assumed and assumeWhen. Preserve order and repetitions.
   An earlier, in-scope, unmet need must be filled or have a typed attempt
   that beats stop. A failed comparison has no Boolean answer."
  [saved row]
  (if (seq (:needs row))
    (assumptions saved row (:met (fit/credit (:mission saved))))
    []))

(defn- unavailable-ids
  "The needs, in order, that are not available."
  [needs available]
  {:pre [(vector? needs)]}
  (let [i 0]
    ^{:decreases (-' (count needs) i)}
    (loop [i i ids []]
      (if (= i (count needs))
        ids
        (let [id (get needs i)]
          (recur (inc' i) (if (contains? available id) ids (conj ids id))))))))

(defn waiting-needs
  "LifecycleClick.waitingNeed. List the unmet, unassumed needs in order."
  [saved row]
  (if (seq (:needs row))
    (let [met (:met (fit/credit (:mission saved)))
          assumed (assumptions saved row met)]
      (if (:refusal assumed)
        assumed
        (unavailable-ids (vec (:needs row)) (into met assumed))))
    []))

(defn- row-in
  "True when the row is one of the rows, otherwise nil, as `some` answers."
  [rows row]
  {:pre [(vector? rows)]}
  (let [i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i]
      (cond
        (= i (count rows)) nil
        (= row (get rows i)) true
        :else (recur (inc' i))))))

(defn can-fill?
  "LifecycleClick.canFill. Every need must be met or assumable.
   An absent scalar takes the default prior."
  [saved {:keys [scope hole] :as row} id]
  (and (row-in (vec (get-in saved [:mission :rows])) row)
       (= :in-scope scope)
       (not= :operator (get-in hole [:resolver :kind]))
       (= id (:id hole))
       (= :typed (get-in hole [:typing :kind]))
       (let [waiting (waiting-needs saved row)]
         (if (:refusal waiting) waiting (empty? waiting)))))

(declare judgments)

(defn citation
  "LifecycleClick.citation. Keep only the row, key and content hash."
  [{:keys [row-id pattern reading]}]
  {:row row-id :pattern pattern :text-hash (:content-sha256 reading)})

(def fit-yes
  "FitReply.fits, the empty-words shorthand used in the Lean examples."
  {:tension true :ground true :result true :words "" :said :fits})

(defn- fit-reply? [reply]
  (and (map? reply) (not (record? reply))
       (= #{:tension :ground :result :words :said} (set (keys reply)))
       (boolean? (:tension reply)) (boolean? (:ground reply)) (boolean? (:result reply))
       (string? (:words reply))
       (get #{:fits :does-not :could-not-say} (:said reply))))

(defn read-fit-reply
  "FitReply.read. Return [effective verdict, disagreement?] for display.
   A missing or malformed judgment supplies no positive reading."
  [{:keys [tension ground result said] :as reply}]
  (when (fit-reply? reply)
    (let [yes (and tension ground result)]
      (if (= :fits said)
        (if yes [:fits false] [:does-not true])
        [said yes]))))

(defn typing-read
  "LifecycleClick.typingRead. Return [effective verdict, disagreement?].
   For a typing, pass the union of named and compared omissions."
  [said omitted]
  (if (empty? omitted)
    [said false]
    [:inadequate (= :adequate said)]))

(defn independent-seats?
  "LifecycleClick.independentSeats. The two named seats must differ."
  [reader judge]
  {:pre []}
  (and (string? reader) (string? judge) (not= "" reader) (not= "" judge)
       (not= reader judge)))

(defn- independent-fit-judge? [{:keys [fitter judge]}]
  (independent-seats? fitter judge))

(defn positive? [data]
  (and (independent-fit-judge? data)
       (= :fits (first (read-fit-reply (:judgment data))))))

(defn- corner-spans
  "The set of [fact start-byte end-byte] for the facts of one corner."
  [cite facts]
  (let [facts (vec facts) i 0]
    ^{:decreases (-' (count facts) i)}
    (loop [i i spans #{}]
      (if (= i (count facts))
        spans
        (let [fact (get facts i)
              span (get cite fact)]
          (recur (inc' i) (conj spans [fact (:start-byte span) (:end-byte span)])))))))

(defn note
  "LifecycleClick.note. Keep the exact judgment and the three sets of
   citations. The two-argument form is the Lean's defaultFits shorthand."
  ([fitted statement] (note fitted statement fit-yes))
  ([{:keys [square cite reading fitter judge] :as fitted} statement judgment]
   (assoc (citation fitted) :reading reading :fitter fitter :judge judge :statement statement
          :judgment judgment :then (:then square)
          :spans (assoc (assoc (assoc {} :if (corner-spans cite (get square :if)))
                               :however (corner-spans cite (get square :however)))
                        :because (corner-spans cite (get square :because))))))

(defn- span-facts
  "The facts of one corner's spans, in the set's own order."
  [spans]
  (let [spans (vec spans) i 0]
    ^{:decreases (-' (count spans) i)}
    (loop [i i facts #{}]
      (if (= i (count spans))
        facts
        (recur (inc' i) (conj facts (first (get spans i))))))))

(defn- corner-facts
  "Each corner's facts under its own key, as update-vals gives them."
  [spans]
  (let [corners (vec (keys spans)) i 0]
    ^{:decreases (-' (count corners) i)}
    (loop [i i out (if (map? spans) spans {})]
      (if (= i (count corners))
        out
        (let [corner (get corners i)]
          (recur (inc' i) (assoc out corner (span-facts (get spans corner)))))))))

(defn- cite-spans
  "Add one corner's spans to the citation map; a later span of a fact wins."
  [cite spans]
  (let [spans (vec spans) i 0]
    ^{:decreases (-' (count spans) i)}
    (loop [i i cite cite]
      (if (= i (count spans))
        cite
        (let [span (get spans i)]
          (recur (inc' i)
                 (assoc cite (nth span 0 nil)
                        {:start-byte (nth span 1 nil) :end-byte (nth span 2 nil)})))))))

(defn- span-cite
  "The citation map of all corners, in the map's own order of corners."
  [spans]
  (let [corners (vec (vals spans)) i 0]
    ^{:decreases (-' (count corners) i)}
    (loop [i i cite {}]
      (if (= i (count corners))
        cite
        (recur (inc' i) (cite-spans cite (get corners i)))))))

(defn rebuild
  "LifecycleClick.sameEligibility. The saved reading must still match the
   row at eligibility time. The witness assumes true joint judgments.
   Typing checks the supplied predicates afresh."
  [{:keys [row pattern reading spans then fitter judge]} _current-row]
  {:row-id row :pattern pattern :reading reading
   :fitter fitter :judge judge :joint {:tension true :ground true :result true}
   :square (assoc (corner-facts spans) :then then)
   :cite (span-cite spans)})

(defn- closing-entry? [entry id hash request]
  (let [tag (nth entry 0 nil) data (nth entry 1 nil)]
    (and (= :no-answer tag) (= request (:request data))
         (= id (:row data)) (= hash (:text-hash data)))))

(defn closed?
  "LifecycleClick.closed. A negative answer closes only this request on
   this row and text, even when later entries have been added."
  [saved id hash request]
  (let [trail (vec (:trail saved)) i 0]
    ^{:decreases (-' (count trail) i)}
    (loop [i i]
      (cond
        (= i (count trail)) false
        (closing-entry? (get trail i) id hash request) true
        :else (recur (inc' i))))))

(defn- write-entry? [entry id hash]
  (let [tag (nth entry 0 nil) data (nth entry 1 nil)]
    (and (= id (:row data)) (= hash (:text-hash data))
         (or (= :none-fits tag) (= :written tag)
             (and (= :no-answer tag) (= :write (:request data)))))))

(defn needs-write?
  "LifecycleClick.needsWrite. A declined write consumes the request.
   A declined division has no bearing on writing."
  [id hash trail]
  {:pre [(vector? trail)]}
  (let [n (count trail)]
    ^{:decreases n}
    (loop [n n]
      (if (zero? n)
        false
        (let [entry (get trail (dec n))]
          (if (write-entry? entry id hash)
            (= :none-fits (nth entry 0 nil))
            (recur (dec n))))))))

(defn- cited-hash [id hash data]
  (when (and (= id (:row data)) (= hash (:text-hash data)))
    (second (:pattern data))))

(defn- refused-hash [id hash entry]
  (let [tag (nth entry 0 nil) data (nth entry 1 nil) reason (nth entry 2 nil)]
    (case tag
      :typing (let [obs (:observation data)]
                (when (and (= id (get-in data [:before :id]))
                           (= hash (get-in obs [:evidence :artifact-revision]))
                           (= :inadequate (:verdict obs)))
                  (second (:pattern obs))))
      :fitted (when (and (independent-fit-judge? data)
                         (or (not= :fits reason) (not (positive? data))))
                (cited-hash id hash data))
      nil)))

(defn refused
  "LifecycleClick.refused. A refusal follows a hash through renaming."
  [id hash saved]
  (let [trail (vec (:trail saved)) i 0]
    ^{:decreases (-' (count trail) i)}
    (loop [i i hashes []]
      (if (= i (count trail))
        hashes
        (let [refusal (refused-hash id hash (get trail i))]
          (recur (inc' i) (if (nil? refusal) hashes (conj hashes refusal))))))))

(defn- fitted-hash [id hash entry]
  (let [tag (nth entry 0 nil) data (nth entry 1 nil) verdict (nth entry 2 nil)]
    (when (and (= :fitted tag) (= :fits verdict) (positive? data))
      (cited-hash id hash data))))

(defn answered
  "LifecycleClick.answered. Include previous positive fits as well as refusals."
  [id hash saved]
  (let [trail (vec (:trail saved)) i 0]
    ^{:decreases (-' (count trail) i)}
    (loop [i i hashes (refused id hash saved)]
      (if (= i (count trail))
        hashes
        (let [fit (fitted-hash id hash (get trail i))]
          (recur (inc' i) (if (nil? fit) hashes (conj hashes fit))))))))

(defn- writer-in? [patterns hash judge i]
  {:pre [(vector? patterns) (integer? i) (<= 0 i) (<= i (count patterns))]
   :decreases (-' (count patterns) i)}
  (if (= i (count patterns))
    false
    (let [pair (get patterns i)]
      (if (and (= hash (get-in pair [0 1])) (= judge (get pair 1)))
        true
        (recur patterns hash judge (inc' i))))))

(defn written-by?
  "LifecycleClick.writtenBy. A writer follows the hash across rows and texts.
   Validate the whole trail before accepting even an early match."
  [saved hash judge]
  {:pre []}
  (let [error (writing-error saved)
        trail (vec (:trail saved)) i 0]
    ^{:decreases (-' (count trail) i)}
    (loop [i i]
      (cond
        error {:refusal error}
        (= i (count trail)) false
        :else (let [entry (get trail i)]
                (if (and (= :written (first entry))
                         (writer-in? (get-in entry [1 :patterns]) hash judge 0))
                  true
                  (recur (inc' i))))))))

(defn listed-writer? [view hash judge]
  {:pre [(map? view)]}
  (let [library (vec (:library view)) i 0]
    ^{:decreases (-' (count library) i)}
    (loop [i i]
      (if (= i (count library))
        false
        (let [listing (get library i)]
          (if (and (= hash (get-in listing [:key 1])) (= judge (:writer listing)))
            true
            (recur (inc' i))))))))

(defn may-judge? [view saved hash judge]
  {:pre [(map? view)]}
  (if (listed-writer? view hash judge)
    false
    (let [written (written-by? saved hash judge)]
      (if (:refusal written) written (not written)))))

(defn- listed-key
  "True when a listing has this key, otherwise nil, as `some` answers."
  [library key]
  {:pre [(vector? library)]}
  (let [i 0]
    ^{:decreases (-' (count library) i)}
    (loop [i i]
      (cond
        (= i (count library)) nil
        (= key (:key (get library i))) true
        :else (recur (inc' i))))))

(defn listed-pattern?
  "LifecycleClick.listedPattern. Match the row, current text and whole key."
  [view id fitted]
  (and (= id (:row-id fitted))
       (= (:text-hash view) (get-in fitted [:reading :content-sha256]))
       (listed-key (vec (:library view)) (:pattern fitted))))

(defn includes-key? [keys key i]
  {:pre [(vector? keys) (integer? i) (<= 0 i) (<= i (count keys))]
   :decreases (-' (count keys) i)}
  (if (< i (count keys))
    (if (= key (nth keys i)) true (recur keys key (inc' i)))
    false))

(defn- member?
  "Whether `(some #{x} xs)` is truthy: x is truthy and among the xs."
  [xs x]
  {:pre [(vector? xs)]}
  (boolean (and x (includes-key? xs x 0))))

(defn askable?
  "LifecycleClick.askable. A new name does not reopen a judged hash."
  [view saved id fitted]
  (and (listed-pattern? view id fitted)
       (not (member? (answered id (:text-hash view) saved) (second (:pattern fitted))))))

(defn- entry [fitted statement]
  (assoc fitted :statement statement :verdict :fits))

(defn eligible-row
  "LifecycleFirstFit.EligibleIndex for this supplied pattern and statement."
  [view saved fitted statement]
  (let [{:keys [row failed]} (fit/eligibility (:mission saved) (:text view)
                                               (judgments (:trail saved)) (entry fitted statement))]
    (when (and row (empty? failed)) row)))

(defn- usable-note? [view saved row data]
  {:pre [(map? view) (map? saved) (map? row) (map? data)]}
  (let [judge (may-judge? view saved (second (:pattern data)) (:judge data))]
    (if (:refusal judge)
      judge
      (and judge
           (let [fitted (rebuild data row)]
             (and (listed-pattern? view (get-in row [:hole :id]) fitted)
                  (= data (note fitted (:statement data) (:judgment data)))
                  (= row (eligible-row view saved fitted (:statement data)))))))))

(defn fit-notes
  "LifecycleClick.fitsInHand. Recheck each positive note against the current
   view, row, trail and goal. The three separate corners fix the witness."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row)]}
  (let [id (get-in row [:hole :id])
        blocked (set (refused id (:text-hash view) saved))
        trail (vec (:trail saved)) i 0]
    ^{:decreases (-' (count trail) i)}
    (loop [i i notes []]
      (if (= i (count trail))
        notes
        (let [entry (get trail i)
              data (get entry 1)
              keep? (and (= :fitted (first entry)) (= :fits (get entry 2))
                         (positive? data)
                         (= id (:row data)) (= (:text-hash view) (:text-hash data))
                         (not (contains? blocked (second (:pattern data))))
                         (usable-note? view saved row data))]
          (cond
            (:refusal keep?) keep?
            keep? (recur (inc' i) (conj notes data))
            :else (recur (inc' i) notes)))))))

(defn- note-key [data]
  {:pre [(map? data)]}
  (:pattern data))

(defn fits-in-hand
  "LifecycleClick.fitsInHand. Preserve the offered keys in trail order."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row)]}
  (let [notes (fit-notes view saved row)]
    (if (:refusal notes) notes (mapv note-key notes))))

(defn- remaining [facts held]
  (set/difference facts held))

(defn owed
  "LifecycleClick.owed. Compare this row with the facts credited now."
  [saved row]
  {:pre [(map? saved) (map? row)]}
  (remaining (goal saved row) (finish saved)))

(defn missing
  "LifecycleClick.missing. What the row still owes that THEN does not give."
  [saved id pattern]
  (remaining (remaining (get-in saved [:mission :want-of id] #{}) (finish saved))
             (get-in pattern [:square :then])))

(defn part-facts
  "LifecycleClick.partFacts and partGiven. Only a partial statement has
   coverage here. Its share of the old goal can include held facts."
  ([saved id pattern omitted]
   (part-facts saved id pattern omitted (missing saved id pattern)))
  ([saved id pattern omitted found]
   (if (and (empty? omitted) (empty? found))
     #{}
     (remaining (set/intersection (get-in saved [:mission :want-of id] #{})
                                  (get-in pattern [:square :then]))
                omitted))))

(defn- hand-parts [trail id hash keys wanted i parts]
  {:pre [(vector? trail) (integer? i) (<= 0 i) (<= i (count trail))]
   :decreases (-' (count trail) i)}
  (if (< i (count trail))
    (let [entry (nth trail i)
          note (get entry 1)
          eligible (and (= :fitted (first entry)) (= :fits (get entry 2))
                        (= id (:row note)) (= hash (:text-hash note))
                        (positive? note) (includes-key? keys (:pattern note) 0))
          given (when eligible (remaining wanted (remaining wanted (:then note))))]
      (recur trail id hash keys wanted (inc' i)
             (if (and (seq given) (not= wanted given))
               (conj parts [note given])
               parts)))
    parts))

(defn in-hand-parts
  "LifecycleClick.inHandParts. Keep the note and only the outstanding facts
   it gives, in trail order. The fitting judgment is not a typing judgment."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row)]}
  (let [keys (fits-in-hand view saved row)]
    (cond
      (:refusal keys) keys
      (seq keys) (hand-parts (vec (:trail saved)) (get-in row [:hole :id]) (:text-hash view)
                  keys (owed saved row) 0 [])
      :else [])))

(defn- covering-note [notes key wanted i]
  {:pre [(vector? notes) (integer? i) (<= 0 i) (<= i (count notes))]
   :decreases (-' (count notes) i)}
  (when (< i (count notes))
    (let [note (nth notes i)]
      (if (and (= key (:pattern note)) (= (:then note) (into (:then note) wanted)))
        note
        (recur notes key wanted (inc' i))))))

(defn full-note
  "First eligible note of this key that covers the row's outstanding facts."
  [view saved row key]
  {:pre [(map? view) (map? saved) (map? row)]}
  (let [notes (fit-notes view saved row)]
    (if (:refusal notes) notes (covering-note notes key (owed saved row) 0))))

(defn- typing-actions [notes wanted id i keys actions]
  {:pre [(vector? notes) (integer? i) (<= 0 i) (<= i (count notes))]
   :decreases (-' (count notes) i)}
  (if (< i (count notes))
    (let [key (:pattern (nth notes i))]
      (if (or (includes-key? keys key 0) (nil? (covering-note notes key wanted 0)))
        (recur notes wanted id (inc' i) keys actions)
        (recur notes wanted id (inc' i) (conj keys key) (conj actions [:type-hole id key]))))
    actions))

(defn offer
  "LifecycleClick.offer. Only a covering key suppresses the fit or write request."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row)]}
  (let [id (get-in row [:hole :id])
        notes (fit-notes view saved row)
        typings (when (and (not (:refusal notes)) (seq notes))
                  (typing-actions notes (owed saved row) id 0 [] []))]
    (cond
      (:refusal notes) notes
      (seq typings) typings
      (closed? saved id (:text-hash view) :write) []
      (needs-write? id (:text-hash view) (:trail saved)) [[:write-pattern id]]
      :else [[:fit-row id]])))

(defn- distinct-actions
  "The actions without repeats, each kept at its first place, as distinct."
  [offered]
  {:pre [(vector? offered)]}
  (let [i 0]
    ^{:decreases (-' (count offered) i)}
    (loop [i i kept []]
      (if (= i (count offered))
        kept
        (let [action (get offered i)]
          (recur (inc' i) (if (includes-key? kept action 0) kept (conj kept action))))))))

(defn menu
  "LifecycleClick.menu. Preserve row and trail order for this build's ties.
   A comparison without a result prevents construction of the menu."
  [saved skip? ask]
  (let [rows (vec (get-in saved [:mission :rows])) i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i offered []]
      (if (= i (count rows))
        (conj (distinct-actions offered) :stop)
        (let [row (get rows i)
              id (get-in row [:hole :id])
              choices (cond
                        (skip? row) []
                        (step/can-work? rows row) (ask row)
                        :else (let [fill? (can-fill? saved row id)]
                                (cond
                                  (:refusal fill?) fill?
                                  fill? [[:attempt-fill id]]
                                  :else [])))]
          (if (:refusal choices)
            choices
            (recur (inc' i) (into offered choices))))))))

(defn- work-menu
  "LifecycleClick.menu as actions calls it: a settled row is skipped and an
   open row is asked for its offer. The same loop as menu, without callbacks."
  [view saved credit]
  (let [rows (vec (get-in saved [:mission :rows])) i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i offered []]
      (if (= i (count rows))
        (conj (distinct-actions offered) :stop)
        (let [row (get rows i)
              id (get-in row [:hole :id])
              choices (cond
                        (settled? saved row credit) []
                        (step/can-work? rows row) (offer view saved row)
                        :else (let [fill? (can-fill? saved row id)]
                                (cond
                                  (:refusal fill?) fill?
                                  fill? [[:attempt-fill id]]
                                  :else [])))]
          (if (:refusal choices)
            choices
            (recur (inc' i) (into offered choices))))))))

(defn actions
  "LifecycleClick.actions, offers and noWork. The latter assumes unique ids."
  [view saved]
  (let [error (save-error saved)]
    (if error
      {:refusal error}
      (work-menu view saved (fit/credit (:mission saved))))))

(defn- row-at [rows id i]
  {:pre [(vector? rows) (integer? i) (<= 0 i) (<= i (count rows))]
   :decreases (-' (count rows) i)}
  (when (< i (count rows))
    (let [row (nth rows i)]
      (if (= id (get-in row [:hole :id]))
        row
        (recur rows id (inc' i))))))

(defn find-row [saved id]
  {:pre [(map? saved)]}
  (row-at (vec (get-in saved [:mission :rows])) id 0))

(defn prior
  "LifecycleClick.prior. Only a fill reads the scalar on its own row."
  [saved action]
  (or (when (vector? action)
        (let [[kind id] action]
          (when (= :attempt-fill kind) (:belief (find-row saved id)))))
      (:adequacy step/provisional)))

(defn direct
  "LifecycleClick.direct and half. Clamp only the scoring prior."
  [b]
  (let [offered [:attempt :stop]]
    (step/trial-model offered (mapv step/transition-matrix offered) (max 0 (min 1 b)))))

(defn channel
  "LifecycleClick.channel. All four work actions use the attempt channel."
  [action]
  (if (and (vector? action) (contains? #{:fit-row :type-hole :write-pattern :attempt-fill} (first action)))
    :attempt :return-to-operator))

(defn- forecast-at [b index]
  (belief/rollout-state (direct b) [index] 1))

(defn forecast
  "LifecycleClick.forecast and PolicyRollout.rolloutState at one step."
  [saved action]
  (forecast-at (prior saved action) (if (= :attempt (channel action)) 0 1)))

(defn starting-readout
  "Project a cost table with no learned book yet."
  [counts]
  {:pre [(map? counts)]}
  (preferences/project counts (preferences/initial-book)))

(defn- trial-with [offered forecasts current]
  {:pre [(vector? offered) (vector? forecasts)]}
  (let [belief (:adequacy step/provisional)]
    (if (nil? current)
      (step/trial-model offered forecasts belief)
      (let [work (cost/cost-forecast (:costs current) :attempt-fill)
            back (cost/cost-forecast (:costs current) :stop)]
        (cond
          (:reason work) {:refusal (:reason work)}
          (:reason back) {:refusal (:reason back)}
          :else (step/trial-model offered forecasts belief {:probed work :not-probed back}
                                  (preferences/readout-preference current step/observations)))))))

(defn- transition-for [prediction]
  {:pre [(vector? prediction)]}
  (vec (repeat (count step/states) prediction)))

(defn- forecasts [saved offered fill]
  {:pre [(map? saved) (vector? offered)]}
  (let [i 0]
    ^{:decreases (-' (count offered) i)}
    (loop [i i rows []]
      (if (= i (count offered))
        rows
        (let [action (get offered i)
              given (when (= :attempt-fill (get action 0))
                      (get fill (get action 1)))
              predicted (if (nil? given) (forecast saved action) (forecast-at given 0))]
          (recur (inc' i) (conj rows (transition-for predicted))))))))

(defn trial-on
  "LifecycleClick.holeScore. Every listed action installs its own forecast
   from every source state. An unmarked save uses the starting cost law."
  ([saved offered]
   {:pre [(map? saved) (vector? offered)]}
   (trial-on saved offered nil))
  ([saved offered fill]
   {:pre [(map? saved) (vector? offered)]}
   (let [current (:current saved)]
     (trial-with offered (forecasts saved offered fill)
                 (if (nil? current) (starting-readout (:counts (cost/initial-costs))) current)))))

(defn wins
  "LifecycleClick.liveWins. Without a readout, use the fixed comparison.
   Otherwise use both cost columns and the readout preference. Only a certified equality can
   settle overlapping G."
  [current b]
  {:pre [(or (integer? b) (ratio? b))]}
  (let [model (trial-with [:attempt :stop]
                          [(transition-for (forecast-at b 0))
                           (transition-for (forecast-at (:adequacy step/provisional) 1))]
                          current)
        decision (if (:refusal model) model (step/run-trial model))
        actions (:actions decision)
        attempt (:g (get actions 0))
        stop (:g (get actions 1))]
    (cond
      (= [:trial :action-masses-overlap] (:refusal decision)) {:refusal :unseparated-attempt}
      (:refusal decision) {:refusal [:attempt-trial (:refusal decision)]}
      :else
      (case (real/interval-compare attempt stop)
        :lt true
        :gt false
        :overlap (if (or (and (= (:lo attempt) (:hi attempt)) (= (:hi attempt) (:lo stop))
                              (= (:lo stop) (:hi stop)))
                         (= #{:attempt :stop} (:selected decision)))
                   false
                   {:refusal :unseparated-attempt})
        {:refusal :unseparated-attempt}))))

(defn- beats-belief [saved id belief]
  {:pre [(map? saved) (string? id)]}
  (let [result (wins (:current saved) belief)]
    (if (= :unseparated-attempt (:refusal result))
      {:refusal [:unseparated-attempt id]}
      result)))

(defn beats
  "LifecycleClick.beats and SituatedHandOver.comparison. The needed row's
   own belief is scored even when its own needs block an attempt."
  ([saved id]
   {:pre [(map? saved) (string? id)]}
   (beats-belief saved id (prior saved [:attempt-fill id])))
  ([saved id belief]
   {:pre [(map? saved) (string? id)]}
   (beats-belief saved id belief)))

(defn trial
  "LifecycleClick.trial, sameTrial and directG on the full menu.
   sameTrial assumes equal rows and matching settlement flags."
  [view saved]
  (let [offered (actions view saved)]
    (if (:refusal offered) offered (trial-on saved offered))))

(defn- first-selected
  "The first action that the selected set holds, as (first (filter selected ...))."
  [actions selected]
  {:pre [(vector? actions) (set? selected)]}
  (let [i 0]
    ^{:decreases (-' (count actions) i)}
    (loop [i i]
      (cond
        (= i (count actions)) nil
        (let [action (get actions i)] (and (contains? selected action) action)) (get actions i)
        :else (recur (inc' i))))))

(defn choose
  "LifecycleClick.minimum, best, choose, selected and chooses. Common F,
   uniform habit and unit temperature equate least G with largest mass.
   Ties use this build's row order, not a Lean preference."
  [view saved]
  (if (and (delivered saved) (nil? (save-error saved)))
    {:selected :done :actions []}
    (let [model (trial view saved)
          decision (if (:refusal model) model (step/run-trial model))
          selected (:selected decision)]
      (cond
        (:refusal decision) {:build-error (:refusal decision) :saved saved}
        (set? selected) (assoc decision :selected (first-selected (vec (:actions model)) selected)
                               :tied selected :tie-order :build-row-order)
        :else decision))))

(defn judgments
  "LifecycleClick.judgments. Only typing entries are judgments, in trail order."
  [trail]
  (let [trail (vec trail) i 0]
    ^{:decreases (-' (count trail) i)}
    (loop [i i found []]
      (if (= i (count trail))
        found
        (let [kind (nth (get trail i) 0 nil) entry (nth (get trail i) 1 nil)]
          (recur (inc' i) (if (and (= :typing kind) (some? entry)) (conj found entry) found)))))))

(defn- current-reading?
  [rows id hash statement]
  {:pre [(vector? rows)]}
  (let [i 0]
    ^{:decreases (- (count rows) i)}
    (loop [i i]
      (if (= i (count rows))
        false
        (let [hole (:hole (get rows i))]
          (if (and (= id (:id hole))
                   (= hash (get-in hole [:place :reading :content-sha256]))
                   (or (nil? statement)
                       (= {:kind :typed :statement statement} (:typing hole))))
            true
            (recur (inc' i))))))))

(defn- typing-reading [rows id entry]
  {:pre [(vector? rows) (vector? entry)]}
  (case (first entry)
    :typing (let [crumb (get entry 1)]
              (when (and (= id (get-in crumb [:before :id]))
                         (current-reading? rows id
                                           (get-in crumb [:observation :evidence :artifact-revision])
                                           nil))
                (:posterior-adequate crumb)))
    :fill (let [audit (get entry 6)]
            (when (and (some? (:typing-after audit))
                       (= id (get-in entry [2 :hole-id]))
                       (current-reading? rows id (:text-hash audit) (get entry 1)))
              (:typing-after audit)))
    nil))

(defn typing-belief
  "LifecycleClick.typingBelief. Read the newest matching judgment or
   statement diagnosis. A review without a typing update supplies no reading."
  [saved id]
  {:pre [(map? saved)]}
  (let [rows (vec (get-in saved [:mission :rows]))
        trail (:trail saved)
        remaining (count trail)]
    ^{:decreases remaining}
    (loop [remaining remaining]
      (if (zero? remaining)
        (:adequacy step/provisional)
        (let [i (dec remaining)
              value (typing-reading rows id (get trail i))]
          (if (nil? value) (recur i) value))))))

(defn- adequate-typing? [id entry]
  (let [tag (nth entry 0 nil) crumb (nth entry 1 nil)]
    (and (= :typing tag)
         (= id (get-in crumb [:before :id]))
         (= :adequate (get-in crumb [:observation :verdict])))))

(defn- entries-after
  "The entries of the trail after index start, oldest first, as a list, as
   reverse of the newest-first scan gave them."
  [trail start]
  {:pre [(vector? trail) (integer? start) (<= -1 start) (< start (count trail))]}
  (let [n (count trail)]
    ^{:decreases (-' n start)}
    (loop [n n entries ()]
      (if (= n (inc' start))
        entries
        (recur (dec n) (conj entries (get trail (dec n))))))))

(defn- since-adequate
  "The trail after this row's newest adequate typing, oldest first."
  [saved id]
  {:pre [(vector? (:trail saved))]}
  (let [trail (:trail saved) n (count trail)]
    ^{:decreases n}
    (loop [n n]
      (cond
        (zero? n) (entries-after trail -1)
        (adequate-typing? id (get trail (dec n))) (entries-after trail (dec n))
        :else (recur (dec n))))))

(defn leaves-out?
  "LifecycleClick.leavesOut. Use the effective verdict and the omissions
   recorded at judgment time, including those found by comparison."
  [crumb omitted covered]
  (and (= :inadequate (get-in crumb [:observation :verdict]))
       (boolean (seq omitted))
       (empty? (set/intersection omitted covered))))

(defn- narrow-entries [trail id hash held i parts]
  {:pre [(vector? trail) (integer? i) (<= 0 i) (<= i (count trail))]
   :decreases (-' (count trail) i)}
  (if (< i (count trail))
    (let [entry (nth trail i)
          crumb (get entry 1)
          observation (:observation crumb)
          evidence (:evidence observation)
          pattern (:pattern observation)
          revision (:artifact-revision evidence)
          covered (get entry 5)
          given (when (and (= :typing (first entry)) (= id (get-in crumb [:before :id]))
                           pattern (= hash revision)
                           (leaves-out? crumb (into (get entry 2) (get entry 4)) covered))
                  (remaining covered held))]
      (recur trail id hash held (inc' i)
             (if (seq given)
               (conj parts [(:proposal observation)
                            {:row id :name (first pattern) :hash (second pattern) :text-hash revision}
                            (:judge evidence) given])
               parts)))
    parts))

(defn narrow
  "LifecycleClick.narrow. Re-read refusals since the last adequate typing.
   Only facts still outstanding can form a candidate part."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row)]}
  (let [id (get-in row [:hole :id])]
    (narrow-entries (vec (since-adequate saved id)) id (:text-hash view) (finish saved) 0 [])))

(defn- missed-entry? [entry id hash wanted]
  (let [data (get entry 1)
        compared (get entry 3)
        found (get entry 4)]
    (cond
      (= :fitted (first entry))
      (and (= :fits (get entry 2)) (positive? data)
           (= id (:row data)) (= hash (:text-hash data))
           (= compared wanted) (seq compared)
           (= compared (remaining wanted (:then data))))
      (= :typing (first entry))
      (and (= id (get-in data [:before :id]))
           (= hash (get-in data [:observation :evidence :artifact-revision]))
           (= :inadequate (get-in data [:observation :verdict]))
           (= found wanted) (seq found))
      :else false)))

(defn- missed-in-trail? [trail id hash wanted i]
  {:pre [(vector? trail) (integer? i) (<= 0 i) (<= i (count trail))]
   :decreases (-' (count trail) i)}
  (if (< i (count trail))
    (if (missed-entry? (nth trail i) id hash wanted)
      true
      (recur trail id hash wanted (inc' i)))
    false))

(defn single-miss-witness?
  "LifecycleClick.singleMiss. A positive saved comparison or an inadequate
   typing found the entire outstanding singleton missing on this reading.
   The listed route also checks the row and its current judged list."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row)]}
  (and (= 1 (count (goal saved row)))
       (missed-in-trail? (vec (:trail saved)) (get-in row [:hole :id])
                         (:text-hash view) (owed saved row) 0)))

(defn may-split?
  "LifecycleClick.maySplit. An open untyped row on this text needs a
   partial statement from a refusal or a fit in hand."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row)]}
  (and (includes-key? (vec (get-in saved [:mission :rows])) row 0)
       (= (get-in row [:hole :place :reading :content-sha256]) (:text-hash view))
       (= :untyped (get-in row [:hole :typing :kind]))
       (not (settled? saved row))
       (or (not (empty? (narrow view saved row)))
           (let [parts (in-hand-parts view saved row)]
             (if (:refusal parts) parts (not (empty? parts)))))))

(defn- names-cause? [causes cause]
  (let [causes (vec causes) i 0]
    ^{:decreases (-' (count causes) i)}
    (loop [i i]
      (cond
        (= i (count causes)) false
        (and cause (= cause (get causes i))) true
        :else (recur (inc' i))))))

(defn- named-cause? [reasons id cause]
  (let [reasons (vec reasons) i 0]
    ^{:decreases (-' (count reasons) i)}
    (loop [i i]
      (cond
        (= i (count reasons)) false
        (let [reason (get reasons i)]
          (and (= (nth reason 0 nil) id) (names-cause? (nth reason 1 nil) cause))) true
        :else (recur (inc' i))))))

(defn answer-for?
  "LifecycleClick.answerFor. A raised skim reaches its own row. An
   operator yes reaches restored rows and those returned to the operator."
  [saved id entry]
  {:pre [(map? saved) (vector? entry)]}
  (case (first entry)
    :skim (and (some? (get-in entry [1 :raised]))
               (= id (get-in entry [1 :reply :row])))
    :operator-answer
    (and (true? (get entry 4))
         (or (includes-key? (or (get entry 5) []) id 0)
             (let [target (get (:trail saved) (get entry 1))]
               (and (= :returned (first target))
                    (named-cause? (second target) id :operator)))))
    false))

(defn- worker-entry? [saved id statement entry]
  {:pre [(map? saved) (string? id) (vector? entry)]}
  (let [data (get entry 1)
        evidence (get entry 2)]
    (case (first entry)
      :not-done (and (some? statement) (= id (:row data)) (= statement (:statement data)))
      :fill (and (some? statement) (= id (:hole-id evidence)) (= statement data)
                 (or (= :recorded-mismatch (:value evidence)) (some? (get entry 6))))
      (answer-for? saved id entry))))

(defn worker-history
  "LifecycleClick.workerHistory. A typed row sees its failures and audited
   fills since the last adequate typing, with operator answers and skims
   that raised this row."
  [saved row]
  {:pre [(map? saved) (map? row)]}
  (let [id (get-in row [:hole :id])
        typing (get-in row [:hole :typing])
        statement (when (= :typed (:kind typing)) (:statement typing))
        entries (if statement (vec (since-adequate saved id)) (:trail saved))
        i 0]
    ^{:decreases (- (count entries) i)}
    (loop [i i history []]
      (if (= i (count entries))
        history
        (let [entry (get entries i)]
          (recur (inc' i) (if (worker-entry? saved id statement entry)
                            (conj history entry)
                            history)))))))

(defn- reported? [history hash i]
  {:pre [(vector? history) (string? hash) (integer? i) (<= 0 i) (<= i (count history))]
   :decreases (- (count history) i)}
  (if (< i (count history))
    (let [entry (nth history i)]
      (if (or (and (= :not-done (first entry))
                   (= hash (get-in entry [1 :text-hash])))
              (and (= :fill (first entry))
                   (= :recorded-mismatch (get-in entry [2 :value]))
                   (= hash (get-in entry [6 :text-hash]))
                   (= :statement (get-in entry [6 :review :diagnosis :fault]))))
        true
        (recur history hash (inc' i))))
    false))

(defn worker-ready?
  "LifecycleClick.workerReady. A typed parent can be divided on the
   worker's report for this statement and reading, with a fact still owed."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row)]}
  (let [id (get-in row [:hole :id])
        hash (:text-hash view)
        fill? (can-fill? saved row id)]
    (if (:refusal fill?)
      fill?
      (and fill?
           (not (settled? saved row))
           (string? hash)
           (= hash (get-in row [:hole :place :reading :content-sha256]))
           (not (empty? (owed saved row)))
           (reported? (worker-history saved row) hash 0)))))

(defn puts-back? [reasons id]
  (and (not (named-cause? reasons id :operator))
       (named-cause? reasons id :not-better)))

(defn- closes-by? [id tag data evidence can-now restored]
  (case tag
    :operator-answer (and can-now (contains? (set restored) id))
    :part-refuted (or (= id (:parent data)) (contains? (set (:reopened data)) id))
    :fill (and (= id (:hole-id evidence)) (= :passing-witness (:value evidence)))
    false))

(defn- closes-failures? [id entry]
  {:pre []}
  (let [tag (nth entry 0 nil) data (nth entry 1 nil) evidence (nth entry 2 nil)
        can-now (nth entry 4 nil) restored (nth entry 5 nil)]
    (closes-by? id tag data evidence can-now restored)))

(defn- failure-prior [id entry]
  (let [tag (nth entry 0 nil) data (nth entry 1 nil) evidence (nth entry 2 nil)
        prior (nth entry 3 nil)]
    (case tag
      :fill (when (and (= id (:hole-id evidence)) (= :recorded-mismatch (:value evidence))) prior)
      :not-done (when (= id (:row data)) (:prior data))
      nil)))

(defn- oldest-prior
  "The first truthy failure prior from index start on, otherwise nil, as `some`."
  [id trail start]
  {:pre [(vector? trail) (integer? start) (<= 0 start) (<= start (count trail))]}
  (let [i start]
    ^{:decreases (-' (count trail) i)}
    (loop [i i]
      (if (= i (count trail))
        nil
        (let [prior (failure-prior id (get trail i))]
          (if prior prior (recur (inc' i))))))))

(defn before-failures
  "LifecycleClick.beforeFailures. Read the oldest failed prior since
   this row's last pass or a yes that restored this row."
  [id trail]
  {:pre [(vector? trail)]}
  (let [n (count trail)]
    ^{:decreases n}
    (loop [n n]
      (cond
        (zero? n) (oldest-prior id trail 0)
        (closes-failures? id (get trail (dec n))) (oldest-prior id trail n)
        :else (recur (dec n))))))

(defn- reset-row
  "Read all tests on the original save. Only a restored belief contributes
   an id, even when the new value equals the old one."
  [saved reasons row]
  (let [id (get-in row [:hole :id])]
    (cond
      (fit/filled? row) {:row row}
      (named-cause? reasons id :operator)
      {:row (assoc-in row [:hole :resolver] {:kind :agent :identity "agent"})}
      (or (not (puts-back? reasons id)) (= :operator (get-in row [:hole :resolver :kind])))
      {:row row}
      :else
      (let [win (beats saved id)]
        (cond
          (:refusal win) win
          win {:row row}
          :else (let [prior (before-failures id (:trail saved))]
                  (if (some? prior)
                    {:row (assoc row :belief prior) :restored id}
                    {:row row})))))))

(defn restore
  "LifecycleClick.restore and restoredIds. Read each row in the original
   save and retain the ids whose old failure priors are restored."
  [saved reasons]
  {:pre [(map? saved)]}
  (let [mission (:mission saved) rows (:rows mission) i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i revised [] restored []]
      (if (= i (count rows))
        {:saved (assoc saved :mission (assoc mission :rows revised)) :restored restored}
        (let [change (reset-row saved reasons (get rows i))]
          (if (:refusal change)
            change
            (recur (inc' i) (conj revised (:row change))
                   (if (:restored change) (conj restored (:restored change)) restored))))))))

(defn- retry-reasons [saved]
  {:pre [(map? saved)]}
  (let [rows (vec (get-in saved [:mission :rows])) i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i reasons []]
      (if (= i (count rows))
        reasons
        (let [row (get rows i)
              id (get-in row [:hole :id])
              fill? (and (= :in-scope (:scope row)) (not (settled? saved row))
                         (can-fill? saved row id))
              win (when (and (not (:refusal fill?)) fill?) (beats saved id))]
          (cond
            (:refusal fill?) fill?
            (:refusal win) win
            (and fill? (not win) (some? (before-failures id (:trail saved))))
            (recur (inc' i) (conj reasons [id [:not-better]]))
            :else (recur (inc' i) reasons)))))))

(defn previous-bare?
  "WholeClick.previousBare. Walk the trail before a new ending. A return
   or a yes starts again. Noes and intervening work leave the flag alone."
  [trail]
  {:pre [(vector? trail)]}
  (let [n (count trail)]
    ^{:decreases n}
    (loop [n n]
      (if (zero? n)
        false
        (let [entry (get trail (dec n))]
          (case (first entry)
            :length-reached (and (false? (get entry 2)) (false? (get entry 3)))
            :returned false
            :operator-answer (if (true? (get entry 4)) false (recur (dec n)))
            (recur (dec n))))))))

(defn- may-answer? [words receipt can-now entry]
  {:pre [(vector? entry)]}
  (case (first entry)
    :skim true
    :naming false
    :operator-answer (and (false? (get entry 4))
                          (or can-now (not (and (= (get entry 2) words) (= (get entry 3) receipt)))))
    false))

(defn- answerable-suffix? [trail index words receipt can-now]
  {:pre [(vector? trail) (integer? index) (<= 0 index) (< index (count trail))]}
  (let [i (inc' index)]
    ^{:decreases (-' (count trail) i)}
    (loop [i i]
      (cond
        (= i (count trail)) true
        (may-answer? words receipt can-now (get trail i)) (recur (inc' i))
        :else false))))

(defn answer-target
  "LifecycleClick.answerTarget at c32ed1a744. A return supplies its own
   reasons. A length ending supplies current retry reasons at any index.
   Other work remains a target through negative answers and skims."
  [saved index]
  {:pre [(map? saved) (vector? (:trail saved)) (integer? index) (<= 0 index)]}
  (let [trail (:trail saved)
        entry (get trail index)]
    (case (first entry)
      :returned (second entry)
      :length-reached (retry-reasons saved)
      (:operator-answer :skim :naming nil) nil
      (when (answerable-suffix? trail index "" "" true)
        (retry-reasons saved)))))

(defn answer
  "LifecycleClick.answer. A yes closes the target. A return may receive
   different negative answers, followed by a yes. Keep all trail positions."
  [saved index words receipt can-now]
  (let [trail (:trail saved)]
    (if (and (integer? index) (<= 0 index) (< index (count trail))
             (answerable-suffix? trail index words receipt can-now))
      (let [reasons (answer-target saved index)]
        (cond
          (:refusal reasons) reasons
          (nil? reasons) saved
          :else
          (let [result (if can-now (restore saved reasons) {:saved saved :restored []})]
            (if (:refusal result)
              result
              (append-passive (:saved result)
                              [:operator-answer index words receipt can-now (:restored result)])))))
      saved)))

(defn update
  "LifecycleClick.update and marginal. Exact binary Bayes using the
   provisional instrument and the unclamped claim prior."
  [b value]
  (let [k (step/instrument-likelihood (:instrument step/provisional) :holds value)
        yes (*' k b)
        total (+' yes (*' (-' 1 k) (-' 1 b)))]
    (if (zero? total) 0 (/ yes total))))

(defn fill-observation?
  "The seven-key observation carried by fills and typing evidence.
   Independence, the named hole and the instrument are judged later."
  [{:keys [hole-id instrument value artifact-revision author judge evidence] :as o}]
  {:pre []}
  (and (map? o)
       (= #{:hole-id :instrument :value :artifact-revision :author :judge :evidence}
          (set (keys o)))
       (string? hole-id) (string? artifact-revision) (string? author) (string? judge)
       (contains? #{:passing-witness :recorded-mismatch} value)
       (map? instrument)
       (= #{:modality :revision :code-hash :reliability} (set (keys instrument)))
       (string? (:modality instrument))
       (string? (:revision instrument))
       (string? (:code-hash instrument))
       (or (ratio? (:reliability instrument)) (integer? (:reliability instrument)))
       (< (:adequacy step/provisional) (:reliability instrument))
       (<= (:reliability instrument) 1)
       (or (= :author-assertion evidence)
           (and (vector? evidence) (= 2 (count evidence))
                (contains? #{:independent-replay :external-judgment} (first evidence))
                (string? (second evidence))))))

(defn observation?
  "The cost-bearing observation carried by split reviews, votes,
   feasibility readings and already-built parts."
  [observation]
  {:pre []}
  (and (map? observation)
       (contains? (:cost step/provisional) (:cost observation))
       (fill-observation? (dissoc observation :cost))))

(defn belief
  "LifecycleSplit.belief. Use the click's fill prior, including its fallback."
  [saved p]
  (let [parts (vec (:parts p)) i 0]
    ^{:decreases (-' (count parts) i)}
    (loop [i i product 1]
      (if (= i (count parts))
        product
        (recur (inc' i) (*' product (prior saved [:attempt-fill (:id (get parts i))])))))))

(defn- settled-ids
  "Ids of the in-scope settled rows."
  [saved rows credit]
  {:pre [(vector? rows)]}
  (let [i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i ids #{}]
      (if (= i (count rows))
        ids
        (let [r (get rows i)]
          (recur (inc' i)
                 (if (and (= :in-scope (:scope r)) (settled? saved r credit))
                   (conj ids (get-in r [:hole :id]))
                   ids)))))))

(defn- all-parts-in?
  "Every part's id is in ids."
  [parts ids]
  {:pre [(vector? parts)]}
  (let [i 0]
    ^{:decreases (-' (count parts) i)}
    (loop [i i]
      (cond
        (= i (count parts)) true
        (contains? ids (:id (get parts i))) (recur (inc' i))
        :else false))))

(defn complete?
  "LifecycleSplit.complete. Every direct part must have an in-scope settled row."
  [saved p]
  (let [credit (fit/credit (:mission saved))
        settled (settled-ids saved (vec (get-in saved [:mission :rows])) credit)]
    (all-parts-in? (vec (:parts p)) settled)))

(defn active?
  "LifecycleClick.SplitEntry.active. An ended split is retained as history."
  [entry]
  {:pre []}
  (and (true? (:accepted entry)) (false? (:ended entry))))

(defn- parent-id [proposal]
  {:pre [(map? proposal)]}
  (get-in proposal [:parent :hole :id]))

(defn part-id [part]
  {:pre [(map? part)]}
  (:id part))

(defn route
  "LifecycleSplit.route. Expand each occurrence of the parent in the needs."
  [proposal row]
  {:pre [(map? proposal) (map? row)]}
  (let [needs (:needs row) parent (parent-id proposal) parts (mapv part-id (:parts proposal)) i 0]
    ^{:decreases (-' (count needs) i)}
    (loop [i i routed []]
      (if (= i (count needs))
        (if (nil? needs) row (assoc row :needs routed))
        (let [need (get needs i)]
          (recur (inc' i) (if (= need parent) (into routed parts) (conj routed need))))))))

(defn- present-needs? [saved needs]
  {:pre [(map? saved)]}
  (let [i 0]
    ^{:decreases (-' (count needs) i)}
    (loop [i i]
      (cond
        (= i (count needs)) true
        (find-row saved (get needs i)) (recur (inc' i))
        :else false))))

(defn- last-active [entries parent]
  {:pre [(vector? entries)]}
  (let [n (count entries)]
    ^{:decreases n}
    (loop [n n]
      (when (pos? n)
        (let [i (dec n) entry (get entries i)]
          (if (and (active? entry) (= parent (parent-id (:proposal entry))))
            entry
            (recur i)))))))

(defn redirect-names
  "LifecycleSplit.Refuted.redirect. Replace the division's names in place,
   keeping the first occurrence of every name if any was redirected."
  [parent part-ids row]
  {:pre [(vector? part-ids) (map? row)]}
  (let [parts (set part-ids) needs (:needs row) i 0]
    ^{:decreases (-' (count needs) i)}
    (loop [i i routed [] seen #{} changed? false]
      (if (= i (count needs))
        (if changed? (assoc row :needs routed) row)
        (let [need (get needs i)
              in-part? (contains? parts need)
              name (if in-part? parent need)]
          (recur (inc' i) (if (contains? seen name) routed (conj routed name))
                 (conj seen name) (or changed? in-part?)))))))

(defn- absent-parts [saved proposal]
  {:pre [(map? saved) (map? proposal)]}
  (let [parts (:parts proposal) i 0]
    ^{:decreases (-' (count parts) i)}
    (loop [i i ids []]
      (if (= i (count parts)) ids
          (let [id (:id (get parts i))]
            (recur (inc' i) (if (find-row saved id) ids (conj ids id))))))))

(defn- turn-back [saved entry row]
  {:pre [(map? saved) (map? entry) (map? row)]}
  (if (and (true? (:accepted entry)) (true? (:ended entry)))
    (let [proposal (:proposal entry)]
      ;; A previously retained part can be absent because it was divided
      ;; again. Its need then points at the returned parent and can count
      ;; before the newer parts supply that part's goal, as in PartReturn.
      (redirect-names (parent-id proposal) (absent-parts saved proposal) row))
    row))

(defn- turn-back-all [saved entries row]
  {:pre [(map? saved) (vector? entries) (map? row)]}
  (let [n (count entries)]
    ^{:decreases n}
    (loop [n n current row]
      (if (zero? n) current
          (let [i (dec n)]
            (recur i (turn-back saved (get entries i) current)))))))

(defn return-needs
  "LifecycleSplit.returnNeeds. Turn departed parts back into their parent
   newest first, then expand absent parents in installation order using
   their latest active entry. Both scans consult the same saved table."
  [saved row]
  {:pre [(map? saved) (map? row)]}
  (if (present-needs? saved (:needs row))
    row
    (let [entries (vec (:splits saved)) i 0]
      ^{:decreases (-' (count entries) i)}
      (loop [i i current (turn-back-all saved entries row)]
        (if (= i (count entries))
          current
          (let [entry (get entries i) proposal (:proposal entry) id (parent-id proposal)]
            (recur (inc' i)
                   (if (and (active? entry) (nil? (find-row saved id))
                            (= entry (last-active entries id)))
                     (route proposal current)
                     current))))))))

(defn parent-now
  "LifecycleSplit.parentNow and filled_iff."
  [saved {:keys [parent] :as p}]
  {:pre [(map? saved) (map? p)]}
  (if (complete? saved p)
    (let [row (assoc parent :belief (belief saved p))
          hole (:hole row)]
      (return-needs saved
                    (if (= :typed (get-in hole [:typing :kind]))
                      (assoc row :hole (assoc hole :typing (assoc (:typing hole) :kind :filled)))
                      row)))
    parent))

(defn- part-id-set
  "The set of the parts' ids."
  [parts]
  (let [parts (vec parts) i 0]
    ^{:decreases (-' (count parts) i)}
    (loop [i i ids #{}]
      (if (= i (count parts))
        ids
        (recur (inc' i) (conj ids (:id (get parts i))))))))

(defn- collapsed-needs
  "Each need that names a part becomes the parent; each name is kept once,
   at its first place."
  [needs ids parent]
  {:pre [(vector? needs)]}
  (let [i 0]
    ^{:decreases (-' (count needs) i)}
    (loop [i i out []]
      (if (= i (count needs))
        out
        (let [need (get needs i)
              name (if (and need (contains? ids need)) parent need)]
          (recur (inc' i) (if (includes-key? out name 0) out (conj out name))))))))

(defn back
  "LifecycleSplit.back and restoredNeeds. Collapse the parts to their
   parent and keep the first occurrence of every name, including others."
  [{:keys [parent parts]} row]
  (if (nil? (:needs row))
    row
    (assoc row :needs (collapsed-needs (vec (:needs row)) (part-id-set parts)
                                       (get-in parent [:hole :id])))))

(defn- subset-of?
  "clojure.set/subset? by explicit membership: no more elements, and each
   element of small is contained in big."
  [small big]
  (and (<= (count small) (count big))
       (let [elements (vec small) i 0]
         ^{:decreases (-' (count elements) i)}
         (loop [i i]
           (cond
             (= i (count elements)) true
             (contains? big (get elements i)) (recur (inc' i))
             :else false)))))

(defn- parts-goal
  "The union of the parts' goals, in part order, as the reduce of set/union gave it."
  [saved parts]
  {:pre [(vector? parts)]}
  (let [i 0]
    ^{:decreases (-' (count parts) i)}
    (loop [i i facts #{}]
      (if (= i (count parts))
        facts
        (recur (inc' i)
               (set/union facts (get-in saved [:mission :want-of (:id (get parts i))] #{})))))))

(defn can-rejoin?
  "LifecycleSplit.canRejoin. The parts must cover a nonempty parent goal."
  [saved {:keys [parent parts]}]
  (let [wanted (goal saved parent)]
    (and (seq wanted)
         (subset-of? wanted (parts-goal saved (vec parts))))))

(defn joined
  "LifecycleSplit.joined. Only an outside row needing every part can
   replace those dependencies with the parent."
  [saved p row]
  (let [ids (part-id-set (:parts p))]
    (if (and (not (contains? ids (get-in row [:hole :id])))
             (subset-of? ids (set (:needs row)))
             (can-rejoin? saved p))
      (back p row)
      row)))

(defn absent?
  "LifecycleSplit.absent. A parent already in the table cannot return twice."
  [saved p]
  (nil? (find-row saved (get-in p [:parent :hole :id]))))

(defn restore-rows
  "LifecycleSplit.restoreRows. Restore a completed parent without rewriting
   the split entries. Entry-based readers already checked activity."
  [saved p]
  {:pre [(map? saved) (map? p)]}
  (if (and (complete? saved p) (absent? saved p))
    (let [mission (:mission saved) rows (:rows mission) i 0]
      ^{:decreases (-' (count rows) i)}
      (loop [i i result [(parent-now saved p)]]
        (if (= i (count rows))
          (assoc saved :mission (assoc mission :rows result))
          (recur (inc' i) (conj result (joined saved p (get rows i)))))))
    saved))

(defn restored
  "LifecycleSplit.restored. An ended proposal cannot restore its parent."
  [saved p]
  {:pre [(map? saved) (map? p)]}
  (let [entries (:splits saved) i 0]
    ^{:decreases (-' (count entries) i)}
    (loop [i i]
      (if (= i (count entries))
        (restore-rows saved p)
        (let [entry (get entries i)]
          (if (and (true? (:ended entry)) (= p (:proposal entry)))
            saved
            (recur (inc' i))))))))

(defn- reserves? [part id revision]
  (let [feasibility (:feasibility part) built (:built part)]
    (and (= id (:id part))
         (or (and feasibility (= revision (:artifact-revision feasibility)))
             (and built (= revision (:artifact-revision (second built))))))))

(defn- part-reserves?
  "Some part with this id reserves the revision."
  [parts id revision]
  {:pre [(vector? parts)]}
  (let [i 0]
    ^{:decreases (-' (count parts) i)}
    (loop [i i]
      (cond
        (= i (count parts)) false
        (reserves? (get parts i) id revision) true
        :else (recur (inc' i))))))

(defn repeated-revision?
  "LifecycleSplit.repeatedRevision. Only an accepted split's own part
   reserves the revision of its feasibility reading or its build."
  [saved id observation]
  (let [revision (:artifact-revision observation)
        splits (vec (:splits saved)) i 0]
    ^{:decreases (-' (count splits) i)}
    (loop [i i]
      (cond
        (= i (count splits)) false
        (let [split (get splits i)]
          (and (:accepted split)
               (part-reserves? (vec (:parts (:proposal split))) id revision))) true
        :else (recur (inc' i))))))

(defn seen-fill?
  "LifecycleClick.seenFill. Only a recorded fill reserves this statement and revision."
  [saved id statement revision]
  {:pre [(map? saved) (vector? (:trail saved)) (string? id)
         (string? statement) (string? revision)]}
  (let [trail (:trail saved)
        i 0]
    ^{:decreases (- (count trail) i)}
    (loop [i i]
      (if (= i (count trail))
        false
        (let [entry (get trail i)]
          (if (and (= :fill (first entry))
                   (= id (get-in entry [2 :hole-id]))
                   (= statement (get entry 1))
                   (= revision (get-in entry [2 :artifact-revision])))
            true
            (recur (inc' i))))))))

(defn seen-report?
  "LifecycleClick.seenReport. A worker's receipt belongs to a row across statements."
  [saved id worker receipt]
  {:pre [(map? saved) (vector? (:trail saved)) (string? id)
         (string? worker) (string? receipt)]}
  (let [trail (:trail saved)
        i 0]
    ^{:decreases (- (count trail) i)}
    (loop [i i]
      (if (= i (count trail))
        false
        (let [entry (get trail i)]
          (if (and (= :not-done (first entry))
                   (= id (get-in entry [1 :row]))
                   (= worker (get-in entry [1 :worker]))
                   (= receipt (get-in entry [1 :receipt])))
            true
            (recur (inc' i))))))))

(defn restore-completed
  "LifecycleSplit.restoreCompleted. Restore active entries newest first."
  [saved]
  {:pre [(map? saved)]}
  (let [entries (:splits saved) n (count entries)]
    ^{:decreases n}
    (loop [n n state saved]
      (if (zero? n)
        state
        (let [i (dec n) entry (get entries i)]
          (recur i (if (active? entry) (restore-rows state (:proposal entry)) state)))))))

(defn- replace-rows
  "Every row with the new row's id becomes the new row."
  [rows row]
  {:pre [(vector? rows)]}
  (let [id (get-in row [:hole :id]) i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i out []]
      (if (= i (count rows))
        out
        (let [r (get rows i)]
          (recur (inc' i) (conj out (if (= id (get-in r [:hole :id])) row r))))))))

(defn- write-fill
  "LifecycleClick.writeFill. Replace matching rows and append the fill,
   preserving the roster, goals and earlier trail."
  [saved row entry]
  (let [mission (get saved :mission)
        written (assoc saved :mission
                       (assoc mission :rows (replace-rows (vec (get mission :rows)) row)))]
    (assoc written :trail (conj (get written :trail) entry))))

(defn- diagnosis? [d]
  {:pre []}
  (or (nil? d)
      (and (map? d) (= 4 (count d))
           (contains? #{:work :statement} (:fault d))
           (string? (:judge d)) (string? (:receipt d)) (string? (:words d)))))

(defn review? [review]
  {:pre []}
  (or (nil? review)
      (and (map? review) (= 2 (count review))
           (contains? review :rebuttal) (contains? review :diagnosis)
           (diagnosis? (:diagnosis review))
           (let [argument (:rebuttal review)]
             (or (nil? argument)
                 (and (vector? argument) (= 2 (count argument))
                      (string? (first argument))
                      (or (nil? (second argument)) (fill-observation? (second argument)))))))))

(defn final-verdict
  "LifecycleClick.finalVerdict. Words alone do not replace the first observation."
  [observation review]
  {:pre [(map? observation) (or (nil? review) (map? review))]}
  (or (get-in review [:rebuttal 1]) observation))

(defn valid-review? [observation final review]
  {:pre [(map? observation) (map? final) (or (nil? review) (map? review))]}
  (or (nil? review)
      (and (= :recorded-mismatch (:value observation))
           (= (:hole-id observation) (:hole-id final))
           (= (:artifact-revision observation) (:artifact-revision final))
           (= (:author observation) (:author final))
           (= (:judge observation) (:judge final))
           (step/independent? final)
           (= (:instrument step/provisional) (:instrument final))
           (or (nil? (:diagnosis review))
               (= :recorded-mismatch (:value final))))))

(defn omitted-fault
  "LifecycleClick.omittedFault. Given the first observation and the review
   as it was supplied, [diagnosis reason] with the first reason the
   diagnosis cannot be used, or nil. The saved store reads a save by it."
  [observation review]
  {:pre [(map? observation) (map? review)]}
  (let [diagnosis (:diagnosis review)]
    (cond
      (nil? diagnosis) nil
      (not= (:judge observation) (:judge diagnosis)) [diagnosis :wrong-judge]
      (= (:author observation) (:judge diagnosis)) [diagnosis :judge-is-worker]
      (= "" (:receipt diagnosis)) [diagnosis :missing-receipt]
      :else nil)))

(defn- audit-of [saved row observation review]
  {:pre [(map? saved) (map? row) (map? observation) (or (nil? review) (map? review))]}
  (when (some? review)
    (let [omitted (omitted-fault observation review)
          effective (if omitted (assoc review :diagnosis nil) review)
          audit {:first observation :review effective
                 :text-hash (get-in row [:hole :place :reading :content-sha256])
                 :typing-after (when (= :statement (get-in effective [:diagnosis :fault]))
                                 (update (typing-belief saved (get-in row [:hole :id]))
                                         :recorded-mismatch))}]
      (if omitted (assoc audit :omitted omitted) audit))))

(defn- attempt-prior
  "LifecycleClick.apply's reading of the accepted attempt's own row."
  [saved id beliefs]
  {:pre [(map? saved) (string? id)]}
  (cond
    (nil? beliefs) (prior saved [:attempt-fill id])
    (not (and (map? beliefs) (not (record? beliefs)) (not (sorted? beliefs))))
    {:refusal :invalid-fill-priors}
    (not (contains? beliefs id)) {:refusal :missing-fill-prior}
    :else (let [b (get beliefs id)]
            (if (and (or (integer? b) (ratio? b)) (<= 0 b) (<= b 1))
              b
              {:refusal :invalid-fill-prior}))))

(defn- record-attempt [saved row id verdict beliefs]
  {:pre [(map? saved) (map? row) (string? id) (vector? verdict)]}
  (let [report? (= :not-done (first verdict))
        data (get verdict 1)
        statement (if report? (:statement data) data)
        assumptions (if report? (:assumptions data) (get verdict 3))
        evidence (get verdict 2)
        review (get verdict 4)
        final (when-not report? (final-verdict evidence review))
        fill? (can-fill? saved row id)
        expected (when (and (not (:refusal fill?)) fill?
                            (= statement (get-in row [:hole :typing :statement]))
                            (if report?
                              (not (settled? saved row))
                              (and (step/independent? evidence)
                                   (= (:instrument step/provisional) (:instrument evidence))
                                   (valid-review? evidence final review))))
                   (assumed saved row))]
    (cond
      (:refusal fill?) fill?
      (:refusal expected) expected
      (and (some? expected) (= assumptions expected))
      (let [b (attempt-prior saved id beliefs)]
        (if (:refusal b)
          b
          (let [posterior (update b (if report? :recorded-mismatch (:value final)))
                passed (= :passing-witness (:value final))
                believed (assoc row :belief posterior)
                hole (:hole row)
                next-row (if passed
                           (assoc believed :hole (assoc hole :typing (assoc (:typing hole) :kind :filled)))
                           believed)
                entry (if report?
                        [:not-done (-> data
                                       (assoc :prior b)
                                       (assoc :posterior posterior)
                                       (assoc :text-hash (get-in hole [:place :reading :content-sha256])))]
                        [:fill statement final b posterior assumptions (audit-of saved row evidence review)])
                written (write-fill saved next-row entry)]
            (if passed (restore-completed written) written))))
      :else nil)))

(defn fitted?
  "Check the FittedPattern carrier with the existing first-fit validator."
  [p]
  (and (map? p) (not (record? p))
       (not (contains? p :statement)) (not (contains? p :verdict))
       (empty? (fit/verdict-errors
                [:typing {:text "" :fit (entry p "") :receipt "" :verdict :adequate}]))))

(defn draft?
  "LifecycleClick.Draft. An empty writer is well formed but cannot publish."
  [{:keys [pattern parts writer] :as draft}]
  (and (map? draft) (not (record? draft))
       (= #{:pattern :parts :writer} (set (keys draft)))
       (fitted? pattern) (string? writer)
       (map? parts) (not (record? parts))
       (= #{:if :however :because :then} (set (keys parts)))
       (every? string? (vals parts))))

(defn- fit-answer? [answer]
  (boolean (and (vector? answer) (= 3 (count answer))
                (fitted? (first answer)) (string? (second answer))
                (fit-reply? (get answer 2)))))

(defn verdict?
  "LifecycleClick.VerdictOn. Separate malformed answers from judged refusals."
  [v]
  (or (= :nothing v)
      (and (vector? v)
           (case (first v)
             :typing (and (= 7 (count v)) (fitted? (second v))
                          (string? (get v 2)) (string? (get v 3))
                          (get #{:adequate :inadequate} (get v 4))
                          (set? (get v 5)) (string? (get v 6)))
             :fit (and (= 2 (count v)) (vector? (second v))
                       (every? fit-answer? (second v)))
             :no-answer (let [data (second v)]
                          (and (= 2 (count v)) (map? data) (not (record? data))
                               (= #{:who :words} (set (keys data)))
                               (every? string? (vals data))))
             :none-fits (let [data (second v)]
                          (and (= 2 (count v)) (map? data)
                               (= #{:tension :fitter :text-hash} (set (keys data)))
                               (every? string? (vals data))))
             :supply (and (= 2 (count v)) (vector? (second v)) (every? draft? (second v)))
             :not-done (let [report (second v)]
                         (and (= 2 (count v)) (map? report) (not (record? report))
                              (= #{:row :statement :worker :reason :receipt :assumptions} (set (keys report)))
                              (every? string? (vals (dissoc report :assumptions)))
                              (vector? (:assumptions report)) (every? string? (:assumptions report))))
             :fill (and (= 5 (count v)) (string? (second v)) (fill-observation? (get v 2))
                        (vector? (get v 3)) (every? string? (get v 3)) (review? (get v 4)))
             false))))

(defn malformed-verdict-reason
  "Name a legacy cost label on a malformed fill or its second verdict."
  [verdict]
  {:pre []}
  (if (and (vector? verdict) (= :fill (first verdict))
           (let [initial (get verdict 2)
                 second-verdict (get-in verdict [4 :rebuttal 1])]
             (or (and (map? initial) (contains? initial :cost))
                 (and (map? second-verdict) (contains? second-verdict :cost)))))
    :observation-cost-label
    :invalid-verdict))

(defn- described-fit [answer]
  (let [p (nth answer 0 nil) q (nth answer 1 nil) d (nth answer 2 nil)]
    [(note p q d) (first (read-fit-reply d))]))

(defn- draft-citation [draft]
  (citation (:pattern draft)))

(defn describe
  "LifecycleClick.describe, rendered and supplied. Rejections hold only
   the plain Answer, with no fitted patterns or reading functions."
  [v]
  (case (if (vector? v) (first v) v)
    :typing (let [p (nth v 1 nil) statement (nth v 2 nil) receipt (nth v 3 nil)
                  said (nth v 4 nil) omitted (nth v 5 nil) words (nth v 6 nil)]
              [:typing (citation p) statement (:fitter p) (:judge p) receipt said omitted words])
    :fit [:batch (mapv described-fit (second v))]
    :supply [:supply (mapv draft-citation (second v))]
    v))

(defn- append-entry
  "Conj one entry onto the trail, as (update-in saved [:trail] conj entry)."
  [saved entry]
  (assoc saved :trail (conj (get saved :trail) entry)))

(defn- reject [saved action reason answer]
  (append-entry saved [:rejected action reason answer]))

(defn- apply-attempt [saved action id verdict beliefs]
  {:pre [(map? saved) (vector? verdict)]}
  (let [tag (get verdict 0)
        data (get verdict 1)
        evidence (get verdict 2)
        named (if (= :not-done tag) (:row data) (:hole-id evidence))]
    (cond
      (not= id named) (reject saved action :wrong-row verdict)
      (and (= :fill tag)
           (or (repeated-revision? saved id evidence)
               (seen-fill? saved id data (:artifact-revision evidence))))
      (reject saved action :reused-revision verdict)
      (and (= :not-done tag) (seen-report? saved id (:worker data) (:receipt data)))
      (reject saved action :reused-receipt verdict)
      :else
      (let [row (find-row saved id)]
        (if row
          (let [result (record-attempt saved row id verdict beliefs)]
            (cond
              (:refusal result) {:build-error (:refusal result) :saved saved}
              result result
              :else (reject saved action :invalid-fill verdict)))
          (reject saved action :wrong-row verdict))))))

(defn- unjudged [p]
  [:unjudged (citation p) (:fitter p)])

(defn listing [{:keys [pattern parts writer]}]
  {:key (:pattern pattern) :parts parts :writer writer})

(defn copied?
  "LifecycleClick.copied. Compare all four texts with the pre-answer library."
  [view draft]
  (let [library (vec (:library view)) i 0]
    ^{:decreases (-' (count library) i)}
    (loop [i i]
      (cond
        (= i (count library)) false
        (= (:parts draft) (:parts (get library i))) true
        :else (recur (inc' i))))))

(defn- row-reading
  "True when a row has this id and reading, otherwise nil, as `some` answers."
  [rows id reading]
  {:pre [(vector? rows)]}
  (let [i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i]
      (cond
        (= i (count rows)) nil
        (let [r (get rows i)]
          (and (= id (get-in r [:hole :id])) (= reading (get-in r [:hole :place :reading])))) true
        :else (recur (inc' i))))))

(defn usable?
  "LifecycleClick.usable. A new pattern needs a writer, distinct texts,
   the current reading and an unanswered hash."
  [view saved id {:keys [pattern writer] :as draft}]
  (and (= (:text-hash view) (get-in pattern [:reading :content-sha256]))
       (= id (:row-id pattern))
       (row-reading (vec (get-in saved [:mission :rows])) id (:reading pattern))
       (not (member? (answered id (:text-hash view) saved) (second (:pattern pattern))))
       (not (copied? view draft))
       (not (empty? writer))))

(defn additions
  "LifecycleClick.additions. Preserve the order of usable drafts."
  [view saved id drafts]
  (let [drafts (vec drafts) i 0]
    ^{:decreases (-' (count drafts) i)}
    (loop [i i kept []]
      (if (= i (count drafts))
        kept
        (let [draft (get drafts i)]
          (recur (inc' i) (if (usable? view saved id draft) (conj kept draft) kept)))))))

(defn- copied-drafts
  "The drafts, in order, whose four texts are already in the library."
  [view drafts]
  {:pre [(vector? drafts)]}
  (let [i 0]
    ^{:decreases (-' (count drafts) i)}
    (loop [i i copies []]
      (if (= i (count drafts))
        copies
        (let [draft (get drafts i)]
          (recur (inc' i) (if (copied? view draft) (conj copies draft) copies)))))))

(defn- written-pair [draft]
  [(get-in draft [:pattern :pattern]) (:writer draft)])

(defn- supply-trail
  "LifecycleClick.supplyTrail. One rejection names only the copies, then
   one write records the usable keys and their authors."
  [view saved id drafts]
  (let [action [:write-pattern id]
        copies (copied-drafts view (vec drafts))
        good (additions view saved id drafts)
        rejected (if (seq copies) [[:rejected action :copy (describe [:supply copies])]] [])
        written (if (seq good)
                  (conj rejected [:written {:row id :text-hash (:text-hash view)
                                            :patterns (mapv written-pair good)}])
                  rejected)]
    (if (and (empty? copies) (empty? good))
      (conj written [:rejected action :no-usable-pattern (describe [:supply drafts])])
      written)))

(defn record-fit
  "LifecycleClick.recordFit. Test each answer against the trail so far.
   Each recorded judgment carries the click's own missing facts from the
   preceding save. An empty set means complete, nil means never compared.
   Offers, eligibility, refusals and scores ignore this historical comparison.
   Current coverage is computed afresh."
  [view id saved [p q d :as reply]]
  {:pre [(map? view) (string? id) (map? saved) (vector? reply)]}
  (let [action [:fit-row id]
        data (note p q d)
        verdict (first (read-fit-reply d))
        answer [:fit data verdict]]
    (cond
      (includes-key? (answered id (:text-hash view) saved) (second (:pattern p)) 0)
      (reject saved action :refused-before (unjudged p))

      (not (listed-pattern? view id p))
      (reject saved action (if (= id (:row-id p)) :outside-library :wrong-row) answer)

      (not (independent-fit-judge? data))
      (reject saved action :invalid-fit-judge answer)

      :else
      (let [judge (may-judge? view saved (second (:pattern p)) (:judge p))]
        (cond
          (:refusal judge) judge
          (not judge) (reject saved action :writer-judged answer)
          :else (assoc saved :trail (conj (:trail saved) [:fitted data verdict (missing saved id p)])))))))

(defn- matching-fit? [view saved p q i]
  {:pre [(map? view) (map? saved) (map? p) (integer? i) (<= 0 i) (<= i (count (:trail saved)))]
   :decreases (-' (count (:trail saved)) i)}
  (if (= i (count (:trail saved)))
    false
    (let [entry (nth (:trail saved) i)
          data (get entry 1)
          judge (and (= :fitted (first entry)) (= :fits (get entry 2))
                     (positive? data)
                     (may-judge? view saved (second (:pattern data)) (:judge data)))]
      (cond
        (:refusal judge) judge
        (and judge (= data (note (assoc p :judge (:judge data)) q (:judgment data)))) true
        :else (recur view saved p q (inc' i))))))

(defn held-fit?
  "LifecycleClick.heldFit. Match the entire positive note using its own
   fit judge. The supplied statement judge is checked by eligibility."
  [view saved id p q]
  {:pre [(map? view) (map? saved) (map? p)]}
  (let [matched (and (listed-pattern? view id p) (matching-fit? view saved p q 0))]
    (if (:refusal matched)
      matched
      (and matched (not (member? (refused id (:text-hash view) saved) (second (:pattern p))))))))

(defn- type-hole [view saved [_ id key :as action] [_ p q receipt said omitted words :as v]]
  (let [held (and (= key (:pattern p)) (held-fit? view saved id p q))]
    (cond
      (:refusal held) held
      (and held (eligible-row view saved p q))
      (if (subset-of? omitted (get-in saved [:mission :want-of id] #{}))
        (let [found (missing saved id p)
              covered (part-facts saved id p omitted found)
              [effective _] (typing-read said (set/union omitted found))
              {:keys [mission breadcrumbs]}
              (fit/write (:mission saved) (judgments (:trail saved))
                         [:typing {:text (:text view) :fit (entry p q) :receipt receipt :verdict effective}])]
          (append-entry (assoc saved :mission mission)
                        [:typing (first breadcrumbs) omitted said found covered words]))
        (reject saved action :invalid-omission (describe v)))

      (member? (refused id (:text-hash view) saved) (second (:pattern p)))
      (reject saved action :refused-before (describe v))

      :else (reject saved action :no-fit-in-hand (describe v)))))

(defn apply
  "LifecycleClick.apply. Malformed input leaves even the trail intact.
   A well-formed refusal records the reason and the rendered answer.
   For an accepted attempt, supply the same bounded fill belief used
   for scoring, read from the save before the write. Nil uses today's prior."
  ([view saved action verdict]
   {:pre []}
   (apply view saved action verdict nil))
  ([view saved action verdict beliefs]
   {:pre []}
   (cond
     (not (verdict? verdict)) {:error (malformed-verdict-reason verdict) :saved saved}
     (save-error saved) {:build-error (save-error saved) :saved saved}
     (or (= :done action) (and (= :stop action) (= :nothing verdict))) saved
     :else
     (let [[kind id] (when (vector? action) action)
           [tag data] (when (vector? verdict) verdict)]
       (case [kind tag]
         [:fit-row :fit]
         (if (empty? data)
           (reject saved action :empty-fit (describe verdict))
           (let [i 0]
             ^{:decreases (-' (count data) i)}
             (loop [i i state saved]
               (if (or (:refusal state) (= i (count data)))
                 state
                 (recur (inc' i) (record-fit view id state (get data i)))))))

         [:type-hole :typing] (type-hole view saved action verdict)

         [:fit-row :none-fits]
         (if (and (= (:text-hash data) (:text-hash view))
                  (seq (:tension data)) (seq (:fitter data)))
           (append-entry saved [:none-fits (assoc data :row id)])
           (reject saved action :invalid-reading (describe verdict)))

         ([:write-pattern :no-answer] [:ask-split :no-answer])
         (let [request (if (= :write-pattern kind) :write :split)]
           (append-entry saved
                         [:no-answer (assoc data :request request :row id :text-hash (:text-hash view))]))

         [:write-pattern :supply]
         (assoc saved :trail (into (get saved :trail) (supply-trail view saved id data)))

         ([:attempt-fill :fill] [:attempt-fill :not-done])
         (apply-attempt saved action id verdict beliefs)

         (reject saved action :wrong-action (describe verdict)))))))

(defn- drafts
  [view saved action verdict]
  (if (and (vector? action) (= :write-pattern (first action))
           (verdict? verdict) (vector? verdict) (= :supply (first verdict)))
    (additions view saved (second action) (second verdict))
    []))

(defn- draft-pattern [draft]
  (:pattern draft))

(defn proposed
  "LifecycleClick.proposed. Give the planner only the fitted maps."
  [view saved action verdict]
  (mapv draft-pattern (drafts view saved action verdict)))

(defn next
  "LifecycleClick.publish. Prepend the usable listings of a chosen
   write to the view, without saving that view or assuming a positive fit."
  ([view saved verdict]
   (next view saved (:selected (choose view saved)) verdict))
  ([view saved action verdict]
   (let [published (drafts view saved action verdict)]
     (if (seq published)
       (assoc view :library (into (mapv listing published) (get view :library)))
       view))))

(defn click
  "LifecycleClick.click, clickKeeps, clickPattern and click_total. The decision sees the view and Saved before the answer."
  [view saved verdict]
  (if-not (verdict? verdict)
    {:error (malformed-verdict-reason verdict) :saved saved}
    (let [decision (choose view saved)]
      (if (:build-error decision)
        decision
        {:decision decision :saved (apply view saved (:selected decision) verdict)}))))

(defn- different-preference? [error]
  {:pre [(map? error)]}
  (and (= :settings-mismatch (:part error)) (= :C (:field error))))

(defn check
  "Rebuild the decision and the next Saved from the original pair and
   verdict. Verify the engine's stored certificate for a scored decision."
  [view saved verdict result]
  {:pre [(map? view) (map? saved) (or (map? result) (nil? result))]}
  (let [expected (click view saved verdict)
        failures (step/decision-failures expected result)
        trial-record (get-in result [:decision :trial])
        done? (= :done (get-in expected [:decision :selected]))
        settings (when (and (not done?) (step/checkable-record? trial-record))
                   (step/settings-for (trial view saved)))
        certificate (when (and (map? settings) (nil? (:refusal settings)))
                      (engine/check-record trial-record settings))
        certified? (or done? (= :valid (:run certificate)))]
    {:valid? (and (empty? failures) (contains? expected :decision) certified?)
     :failures (if (some different-preference? (:errors certificate))
                 (conj failures :C)
                 failures)}))
