(ns futon2.aif.wm.plan-move
  "SituatedMove at 53effdc754. Scan the supplied patterns before planning
   one move. A filled row reports every unmet need, including those it
   could assume, because its work earns credit only when they are met."
  (:require [clojure.string :as str]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-move :as split-move]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-first-step :as first-step]
            [futon2.aif.wm.plan-next-move :as move]
            [futon2.aif.wm.plan-typing-choice :as plan]))

(defn- seen-before?
  "SituatedMove.needed. Ask whether an earlier kept entry equals this one."
  [kept entry i]
  {:pre [(vector? kept) (integer? i) (<= 0 i) (<= i (count kept))]
   :decreases (-' (count kept) i)}
  (if (< i (count kept))
    (if (= (get kept i) entry) true (recur kept entry (inc' i)))
    false))

(defn- after-tag
  "SituatedMove.naming. The parts of a type-hole action after its tag."
  [action]
  {:pre [(vector? action)]}
  (let [n (count action) i 1]
    ^{:decreases (-' n i)}
    (loop [i i parts []]
      (if (< i n)
        (recur (inc' i) (conj parts (get action i)))
        parts))))

(defn names
  "SituatedMove.names and needed. Keep the first occurrence in menu order."
  [view saved]
  (let [menu (click/actions view saved)]
    (if (:refusal menu)
      menu
      (let [actions (vec menu) i 0]
        ^{:decreases (-' (count actions) i)}
        (loop [i i kept []]
          (if (< i (count actions))
            (let [action (get actions i)
                  name (when (and (vector? action) (= :type-hole (first action)))
                         (after-tag action))]
              (recur (inc' i)
                     (if (and name (not (seen-before? kept name 0))) (conj kept name) kept)))
            kept))))))

(defn- matches-note? [view saved id pattern trail i]
  {:pre [(vector? trail) (integer? i) (<= 0 i) (<= i (count trail))]
   :decreases (-' (count trail) i)}
  (if (< i (count trail))
    (let [entry (nth trail i)
          note (get entry 1)
          held (and (= :fitted (first entry)) (= :fits (get entry 2))
                    (= id (:row note)) (= (:pattern pattern) (:pattern note))
                    (click/held-fit? view saved id pattern (:statement note)))]
      (cond
        (:refusal held) held
        (and held (click/eligible-row view saved pattern (:statement note))) true
        :else (recur view saved id pattern trail (inc' i))))
    false))

(defn matches-fit?
  "Check the supplied pattern against the ordinary name and a held fit."
  [view saved name pattern]
  {:pre [(map? view) (map? saved) (vector? name)]}
  (let [id (first name)]
    (and (= name [(:row-id pattern) (:pattern pattern)])
         (click/fitted? pattern)
         (empty? (click/missing saved id pattern))
         (matches-note? view saved id pattern (vec (:trail saved)) 0))))

(defn- matching-pattern [view saved name patterns i]
  {:pre [(map? view) (map? saved) (vector? patterns) (integer? i) (<= 0 i) (<= i (count patterns))]
   :decreases (-' (count patterns) i)}
  (when (< i (count patterns))
    (let [pattern (get patterns i)
          matches (matches-fit? view saved name pattern)]
      (cond
        (:refusal matches) matches
        matches pattern
        :else (recur view saved name patterns (inc' i))))))

(defn catalogue
  "SituatedMove.scan and catalogue. Return the ordered [pattern :fits]
   entries or the first missing name. Never substitute a later name."
  [view saved patterns]
  {:pre [(map? view) (map? saved)]}
  (let [needed (names view saved) supply (vec patterns) i 0]
    ^{:decreases (-' (count needed) i)}
    (loop [i i entries []]
      (cond
        (:refusal needed) needed
        (= i (count needed)) entries
        :else (let [name (get needed i)
                    pattern (matching-pattern view saved name supply 0)]
                (cond
                  (:refusal pattern) pattern
                  (nil? pattern) {:missing-pattern name}
                  :else (recur (inc' i) (conj entries [pattern :fits]))))))))

(defn- span-bound [spans bound]
  {:pre [(or (nil? spans) (set? spans) (seq? spans))]
   :decreases (count spans)}
  (if (empty? spans)
    bound
    (let [end (get (first spans) 2)]
      (recur (rest spans) (if (and (integer? end) (> end bound)) end bound)))))

(defn- saved-library [trail id hash i library bound]
  {:pre [(vector? trail) (integer? i) (<= 0 i) (<= i (count trail))]
   :decreases (-' (count trail) i)}
  (if (< i (count trail))
    (let [entry (nth trail i)
          note (get entry 1)]
      (if (and (= :fitted (first entry)) (= id (:row note)) (= hash (:text-hash note)))
        (let [spans (:spans note)
              size (span-bound (:because spans) (span-bound (:however spans)
                                                          (span-bound (:if spans) bound)))]
          (recur trail id hash (inc' i) (conj library {:key (:pattern note) :writer nil}) size))
        (recur trail id hash (inc' i) library bound)))
    {:text-hash hash :library library :text (str/join (repeat bound " "))}))

(defn lacking-list?
  "SituatedMove.lackingList. Ask whether any view permits the division.
   The row's own keys and a text spanning its citations witness that view."
  [saved row]
  {:pre [(map? saved) (map? row)]}
  (and (nil? (split/parent-statement saved row))
       (let [hash (get-in row [:hole :place :reading :content-sha256])
             view (saved-library (vec (:trail saved)) (get-in row [:hole :id]) hash 0 [] 0)]
         (click/may-split? view saved row))))

(defn given
  "SituatedMove.given. Keep every negative answer for this row in trail
   order, including the text hash of an earlier reading."
  [saved row]
  (let [id (get-in row [:hole :id]) trail (vec (:trail saved)) i 0]
    ^{:decreases (-' (count trail) i)}
    (loop [i i answers []]
      (if (< i (count trail))
        (let [entry (get trail i)
              tag (nth entry 0 nil)
              data (nth entry 1 nil)]
          (recur (inc' i)
                 (if (and (= :no-answer tag) (= id (:row data)))
                   (conj answers [:no-answer (:request data) (:text-hash data) (:who data) (:words data)])
                   answers)))
        answers))))

(defn- unmet-needs
  "SituatedMove.why. The needs of a filled row that the credit has not met."
  [met needs]
  (let [needs (vec needs) i 0]
    ^{:decreases (-' (count needs) i)}
    (loop [i i unmet []]
      (if (< i (count needs))
        (let [need (get needs i)]
          (recur (inc' i) (if (get met need) unmet (conj unmet need))))
        unmet))))

(defn- waiting-entries
  "SituatedMove.why. One waiting cause per unmet need, in order."
  [causes unmet]
  (let [unmet (vec unmet) i 0]
    ^{:decreases (-' (count unmet) i)}
    (loop [i i causes causes]
      (if (< i (count unmet))
        (recur (inc' i) (conj causes [:waiting (get unmet i)]))
        causes))))

(defn why
  "SituatedMove.why and trueWhy. A losing attempt must actually be
   available. An operator can also be waiting."
  ([saved row]
   {:pre [(map? saved) (map? row)]}
   (why saved row nil))
  ([saved row fill]
   {:pre [(map? saved) (map? row)]}
   (let [id (get-in row [:hole :id])
         operator? (= :operator (get-in row [:hole :resolver :kind]))
         waiting (click/waiting-needs saved row)
         filled? (fit/filled? row)
         met (when filled? (:met (fit/credit (:mission saved))))
         fill? (and (not (:refusal waiting)) (empty? waiting) (click/can-fill? saved row id))
         win (when (and (not (:refusal fill?)) fill?)
               (if (contains? fill id)
                 (click/beats saved id (get fill id))
                 (click/beats saved id)))
         lacking (when (and (not (:refusal waiting)) (not (:refusal fill?)) (not (:refusal win)))
                   (lacking-list? saved row))]
     (cond
       (:refusal waiting) waiting
       (:refusal fill?) fill?
       (:refusal win) win
       (:refusal lacking) lacking
       :else
       (let [causes (given saved row)
             unmet (if filled? (unmet-needs met (:needs row)) waiting)
             causes (if lacking (conj causes :no-judged-list) causes)
             causes (if operator? (conj causes :operator) causes)
             causes (if (seq unmet) (waiting-entries causes unmet) causes)
             causes (if (and fill? (false? win)) (conj causes :not-better) causes)]
         (if (and (not operator?) (empty? waiting) (not filled?) (not fill?)
                  (not (first-step/can-work? (get-in saved [:mission :rows]) row)))
           (conj causes :nothing-to-ask)
           causes))))))

(defn reasons
  "SituatedMove.reasons. Explain every open row in table order."
  ([saved]
   {:pre [(map? saved)]}
   (reasons saved nil))
  ([saved readings]
   {:pre [(map? saved)]}
   (let [chances (plan/chances-from-readings saved [] readings)
         rows (vec (get-in saved [:mission :rows])) i 0]
     (if (:refusal chances)
       chances
       ^{:decreases (-' (count rows) i)}
       (loop [i i results []]
         (if (= i (count rows))
           results
           (let [row (get rows i)]
             (if (and (= :in-scope (:scope row)) (not (click/settled? saved row)))
               (let [causes (why saved row (get chances :fill))]
                 (if (:refusal causes)
                   causes
                   (recur (inc' i) (conj results [(get-in row [:hole :id]) causes]))))
               (recur (inc' i) results)))))))))

(defn- ties
  "SituatedMove.ties. The distinct tied moves, when more than one."
  [ordered]
  (let [moves (vec ordered) i 0
        tied ^{:decreases (-' (count moves) i)}
             (loop [i i kept []]
               (if (< i (count moves))
                 (let [move (get moves i)]
                   (recur (inc' i) (if (seen-before? kept move 0) kept (conj kept move))))
                 kept))]
    (if (< 1 (count tied)) tied [])))

(defn- result-for [saved {:keys [selected plan hole refusal] :as decision} readings]
  (cond
    refusal {:refusal refusal :decision decision}
    (= :stop selected)
    (let [causes (reasons saved readings)]
      (if (:refusal causes)
        (assoc causes :decision decision)
        {:kind :returned :reasons causes :decision decision}))
    :else
    {:kind :act :action selected :decision decision
     :plan-ties (ties (:tied plan))
     :hole-ties (if (= [:hand-over] (:tied plan)) (ties (:tied hole)) [])}))

(defn decision-chances
  "Index a validated reading against the live plan's catalogue."
  [view saved readings]
  {:pre [(map? view) (map? saved)]}
  (when (some? readings)
    (let [validated (plan/chances-from-readings saved [] readings)]
      (if (:refusal validated)
        validated
        (let [entries (plan/mission-entries view saved (click/actions view saved))]
          (if (:refusal entries)
            entries
            (plan/chances-from-readings saved entries readings)))))))

(defn decide-move
  "SituatedMove.decideMove. Delivery and a missing pattern end the scan
   before scoring. Retain the complete decision for replay. Readings are
   supplied by the caller and are not written into the record."
  ([view saved patterns horizon]
   {:pre [(map? view) (map? saved)]}
   (decide-move view saved patterns horizon nil))
  ([view saved patterns horizon readings]
   {:pre [(map? view) (map? saved)]}
   (if (and (click/delivered saved) (nil? (click/save-error saved)))
     {:kind :held-already}
     (let [validated (plan/chances-from-readings saved [] readings)
           scan (if (:refusal validated) validated (catalogue view saved patterns))]
       (cond
         (:refusal scan) scan
         (:missing-pattern scan)
         (let [[row key] (:missing-pattern scan)]
           {:kind :missing-pattern :row row :key key})
         :else
         (let [chances (decision-chances view saved readings)]
           (if (:refusal chances)
             chances
             (result-for saved (move/choose view saved horizon chances) readings))))))))

(defn step
  "SituatedMove.step. Apply the given action and use it for the next view.
   A malformed answer is an error, as in lifecycle-click/click."
  [view saved action verdict]
  (if-not (split-move/verdict? verdict)
    {:error (or (split/review-verdict-error verdict) (split-move/malformed-verdict-reason verdict)) :saved saved}
    (let [after (split-move/apply view saved action verdict)]
      (cond
        (:refusal after) {:error (:refusal after) :saved saved}
        (:build-error after) {:error (:build-error after) :saved saved}
        :else {:saved after :view (click/next view saved action verdict)}))))

(defn certificates-valid?
  "Check the stored trials against the caller's pre-decision inputs.
   The caller separately compares the complete recomputed choice."
  ([view saved horizon result]
   {:pre [(map? view) (map? saved)]}
   (certificates-valid? view saved horizon result nil))
  ([view saved horizon {:keys [kind decision refusal]} readings]
   {:pre [(map? view) (map? saved)]}
   (boolean
    (and (nil? refusal)
         (case kind
           (:held-already :missing-pattern) (nil? decision)
           (:act :returned)
           (let [{:keys [plan hole]} decision
                 record (:record plan)
                 trial (:trial hole)
                 chances (decision-chances view saved readings)
                 intended (when-not (:refusal chances)
                            (move/decision-settings view saved horizon (some? hole) chances))
                 plan-settings (:plan intended)
                 hole-settings (:hole intended)]
             (and (= :valid (get-in plan [:certificate :run]))
                  (first-step/checkable-record? record)
                  (map? plan-settings) (nil? (:refusal plan-settings))
                  (= :valid (:run (engine/check-record record plan-settings)))
                  (or (nil? hole)
                      (and (= :valid (get-in hole [:certificate :run]))
                           (first-step/checkable-record? trial)
                           (map? hole-settings) (nil? (:refusal hole-settings))
                           (= :valid (:run (engine/check-record trial hole-settings)))))))
           false)))))

(defn check
  "Recompute the result and independently check any stored decision.
   Rebuild settings from the caller's readings, which the record omits."
  ([view saved patterns horizon result]
   {:pre [(map? view) (map? saved)]}
   (check view saved patterns horizon result nil))
  ([view saved patterns horizon result readings]
   {:pre [(map? view) (map? saved)]}
   (let [validated (when-not (and (click/delivered saved) (nil? (click/save-error saved)))
                     (plan/chances-from-readings saved [] readings))]
     (if (:refusal validated)
       validated
       (and (certificates-valid? view saved horizon result readings)
            (= (decide-move view saved patterns horizon readings) result))))))
