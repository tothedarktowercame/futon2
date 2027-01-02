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
            [futon2.aif.wm.plan-next-move :as move]))

(defn names
  "SituatedMove.names and needed. Keep the first occurrence in menu order."
  [view saved]
  (let [menu (click/actions view saved)]
    (if (:refusal menu)
      menu
      (into [] (comp (filter #(and (vector? %) (= :type-hole (first %))))
                     (map #(subvec % 1))
                     (distinct))
            menu))))

(defn- matches-note? [view saved id pattern trail i]
  {:pre [(vector? trail) (integer? i) (<= 0 i) (<= i (count trail))]
   :decreases (-' (count trail) i)}
  (if (< i (count trail))
    (let [entry (nth trail i)
          note (get entry 1)]
      (if (and (= :fitted (first entry)) (= :fits (get entry 2))
               (= id (:row note)) (= (:pattern pattern) (:pattern note))
               (click/held-fit? view saved id pattern (:statement note))
               (click/eligible-row view saved pattern (:statement note)))
        true
        (recur view saved id pattern trail (inc' i))))
    false))

(defn- matches-fit? [view saved name pattern]
  (let [id (first name)]
    (and (= name [(:row-id pattern) (:pattern pattern)])
         (click/fitted? pattern)
         (empty? (click/missing saved id pattern))
         (matches-note? view saved id pattern (vec (:trail saved)) 0))))

(defn catalogue
  "SituatedMove.scan and catalogue. Return the ordered [pattern :fits]
   entries or the first missing name. Never substitute a later name."
  [view saved patterns]
  (let [needed (names view saved)]
    (if (:refusal needed)
      needed
      (reduce (fn [entries name]
                (if-let [pattern (first (filter #(matches-fit? view saved name %) patterns))]
                  (conj entries [pattern :fits])
                  (reduced {:missing-pattern name})))
              [] needed))))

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
  (let [id (get-in row [:hole :id])]
    (into [] (keep (fn [[tag data]]
                     (when (and (= :no-answer tag) (= id (:row data)))
                       [:no-answer (:request data) (:text-hash data) (:who data) (:words data)])))
          (:trail saved))))

(defn why
  "SituatedMove.why and trueWhy. A losing attempt must actually be
   available. An operator can also be waiting."
  [saved row]
  (let [id (get-in row [:hole :id])
        operator? (= :operator (get-in row [:hole :resolver :kind]))
        waiting (click/waiting-needs saved row)
        filled? (fit/filled? row)
        unmet (if filled?
                (remove (:met (fit/credit (:mission saved))) (:needs row))
                waiting)
        fill? (and (empty? waiting) (click/can-fill? saved row id))
        win (when fill? (click/beats saved id))]
    (if (:refusal win)
      win
      (cond-> (given saved row)
        (lacking-list? saved row) (conj :no-judged-list)
        operator? (conj :operator)
        (seq unmet) (into (map #(vector :waiting %) unmet))
        (and fill? (false? win)) (conj :not-better)
        (and (not operator?) (empty? waiting) (not filled?) (not fill?)
             (not (first-step/can-work? (get-in saved [:mission :rows]) row)))
        (conj :nothing-to-ask)))))

(defn reasons
  "SituatedMove.reasons. Explain every open row in table order."
  [saved]
  (try
    (reduce (fn [rows row]
              (if (and (= :in-scope (:scope row)) (not (click/settled? saved row)))
                (let [causes (why saved row)]
                  (if (:refusal causes)
                    (reduced causes)
                    (conj rows [(get-in row [:hole :id]) causes])))
                rows))
            [] (get-in saved [:mission :rows]))
    (catch clojure.lang.ExceptionInfo e
      (if (:refusal (ex-data e)) (ex-data e) (throw e)))))

(defn- ties [ordered]
  (let [tied (vec (distinct ordered))]
    (if (< 1 (count tied)) tied [])))

(defn- result-for [saved {:keys [selected plan hole refusal] :as decision}]
  (cond
    refusal {:refusal refusal :decision decision}
    (= :stop selected)
    (let [causes (reasons saved)]
      (if (:refusal causes)
        (assoc causes :decision decision)
        {:kind :returned :reasons causes :decision decision}))
    :else
    {:kind :act :action selected :decision decision
     :plan-ties (ties (:tied plan))
     :hole-ties (if (= [:hand-over] (:tied plan)) (ties (:tied hole)) [])}))

(defn decide-move
  "SituatedMove.decideMove. Delivery and a missing pattern end the scan
   before scoring. The chooser reads the same offered notes by name.
   Retain its complete decision for replay."
  [view saved patterns horizon]
  (if (and (click/delivered saved) (nil? (click/save-error saved)))
    {:kind :held-already}
    (let [scan (catalogue view saved patterns)]
      (cond
        (:refusal scan) scan
        (:missing-pattern scan)
        (let [[row key] (:missing-pattern scan)]
          {:kind :missing-pattern :row row :key key})
        :else (result-for saved (move/choose view saved horizon))))))

(defn step
  "SituatedMove.step. Apply the given action and use it for the next view.
   A malformed answer is an error, as in lifecycle-click/click."
  [view saved action verdict]
  (if-not (split-move/verdict? verdict)
    {:error (or (split/review-verdict-error verdict) (split-move/malformed-verdict-reason verdict)) :saved saved}
    {:saved (split-move/apply view saved action verdict)
     :view (click/next view saved action verdict)}))

(defn certificates-valid?
  "Check the stored trials against the caller's pre-decision inputs.
   The caller separately compares the complete recomputed choice."
  [view saved horizon {:keys [kind decision refusal]}]
  {:pre [(map? view) (map? saved)]}
  (boolean
   (and (nil? refusal)
        (case kind
          (:held-already :missing-pattern) (nil? decision)
          (:act :returned)
          (let [{:keys [plan hole]} decision
                record (:record plan)
                trial (:trial hole)
                intended (move/decision-settings view saved horizon (some? hole))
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
          false))))

(defn check
  "Recompute the result and independently check any stored decision."
  [view saved patterns horizon result]
  {:pre [(map? view) (map? saved)]}
  (and (certificates-valid? view saved horizon result)
       (= (decide-move view saved patterns horizon) result)))
