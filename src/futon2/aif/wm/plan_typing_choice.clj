(ns futon2.aif.wm.plan-typing-choice
  "SituatedFitRow, SituatedMissionTrial, SituatedTypingChoice.Example and Forecast. The reader supplies :fit
   (index, fit bit) and :review (square set, hidden pair) distributions.
   The outcome pairs a situated observation with an optional adequacy verdict.
   SituatedHandOver forecasts independent successes for offered fills
   that strictly beat stopping, and for added squares. A failed fill at
   belief 1/10 loses to stop and contributes nothing.
   Mission entries come from offered notes and requests, with no supplied
   catalogue. A request stands for finding, typing and filling its goal.
   Both a request and a fit in hand use their own row's saved typing
   belief on its current text (SituatedFitRow.chanceOf).
   SituatedSmallState.sameChoice is for the initial reading only. A click
   plans afresh at each move. After an adequate reading, repeating the
   square predicts 41/50 in the full model and 1/2 with a fresh draw.
   SituatedReachableStates and SituatedReachableOutcomes keep only
   positive prefixes and the readings they can emit at the first decision.
   SituatedAllowedRecord covers only allowed plans. The run check does
   not identify a mission, so replay compares the rebuilt trial. Ties use
   exact signatures from the trial, not the record. This checks the first
   decision only, not learned counts. No learning may read a short record
   until that is proved.
   The older Forecast examples use a marginal chance for a singleton.
   trialStrict compares the trial's own expected free energy over all three
   steps, for the example's two typings at the prior. typingG and handScore
   give their totals. That both beat handing over, and the masses, are
   calculations, not theorems (mathlib4 b719c835d2)."
  (:require [clojure.set :as set]
            [futon2.aif.generic.action :as action]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.model :as generic]
            [futon2.aif.generic.rollout-record :as rollout]
            [futon2.aif.generic.run-record :as run-record]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.plan-habit :as habit]
            [futon2.aif.wm.plan-observation :as observation]
            [futon2.aif.wm.plan-preference :as preference]
            [futon2.aif.wm.plan-situated-model :as situated]))

(defn- two-moves
  "Provisional settings: Example.trial's horizon."
  []
  (get-in settings/settings [:plan :T2]))

(defn- three-moves
  "Provisional settings: Forecast.trial3's horizon."
  []
  (get-in settings/settings [:typing-forecast :horizon]))
(def ^:private fuel 12)
(def ^:private adequacy-values [nil :adequate :inadequate])

(def reader
  "SituatedMissionTrial.Provisional.reader. Both bits report fits."
  {:fit (fn [_ _] {:fits 1}) :review (fn [_ _] {:fits 1})})

(defn- true-bit? [bit]
  (true? bit))

(defn settled
  "Example.settled. The point at the all-true fit assignment."
  [bits]
  (if (every? true-bit? (vals bits)) 1 0))

(defn uniform
  "Provisional.hidden and independent. Fair fit bits, independent of adequacy."
  [bits]
  (/ 1 (reduce *' 1 (repeat (count bits) 2))))

(defn credit
  "SituatedMissionTrial.credit. An incomplete named typing earns no facts."
  [saved entry]
  {:pre [(map? saved) (map? entry)]}
  (if (empty? (click/missing saved (:row-id entry) entry))
    (get-in entry [:square :then])
    #{}))

(defn- distinct-entry? [seen id facts i]
  {:pre [(vector? seen) (integer? i) (<= 0 i) (<= i (count seen))]
   :decreases (-' (count seen) i)}
  (if (< i (count seen))
    (let [prior (nth seen i)]
      (if (or (= id (first prior)) (= facts (get prior 1)))
        false
        (recur seen id facts (inc' i))))
    true))

(defn- allowed-entries? [saved catalogue eligibility indices i seen]
  {:pre [(vector? catalogue) (integer? i) (<= 0 i) (<= i (count catalogue))]
   :decreases (-' (count catalogue) i)}
  (if (< i (count catalogue))
    (if (contains? indices i)
      (let [entry (get catalogue i)
            id (:row-id entry)
            facts (if (and saved (or (nil? (:kind entry)) (= :fit (:kind entry))))
                    (credit saved entry)
                    (get-in entry [:square :then]))]
        (if (and (or (= :request (:kind entry)) (empty? (:failed (get eligibility i))))
                 (distinct-entry? seen id facts 0))
          (recur saved catalogue eligibility indices (inc' i) (conj seen [id facts]))
          false))
      (recur saved catalogue eligibility indices (inc' i) seen))
    true))

(defn good?
  "SituatedMissionTrial.allowed. Distinct owners and credited fact sets.
   Standalone examples without a save use their declared THEN sets."
  ([catalogue eligibility squares joinings]
   {:pre [(vector? catalogue)]}
   (good? nil catalogue eligibility squares joinings))
  ([saved catalogue eligibility squares joinings]
   {:pre [(vector? catalogue)]}
   (and (empty? joinings)
        (allowed-entries? saved catalogue eligibility squares 0 []))))

(defn- stay
  "SituatedTypingChoice.stay. The finish is the point at the start."
  [_ start]
  {start 1})

(defn- extend-assignments [maps i]
  ;; Each earlier assignment, in order, with i false and then true.
  {:pre [(vector? maps)]}
  (let [j 0]
    ^{:decreases (-' (count maps) j)}
    (loop [j j built []]
      (if (= j (count maps))
        built
        (let [m (get maps j)]
          (recur (inc' j) (conj (conj built (assoc m i false)) (assoc m i true))))))))

(defn- assignments [ids]
  (let [ids (into [] ids)
        k 0]
    ^{:decreases (-' (count ids) k)}
    (loop [k k maps [{}]]
      (if (= k (count ids))
        maps
        (recur (inc' k) (extend-assignments maps (get ids k)))))))

(defn- full-states
  "Example.mass and ClosedTrial.Closed. The worked examples retain every
   adequacy assignment and the fit assignments with positive prior mass."
  [{:keys [squares] :as closure} prior]
  (let [base (situated/closed-states (assoc closure :capacity Long/MAX_VALUE))
        adequate (assignments (keys squares))]
    (if (= :refused (:status base))
      base
      (vec (for [s base :when (pos? (prior (:hidden s)))
                 bits adequate]
             (assoc s :adequacy bits))))))

(defn- initial-mass
  "Provisional.independent and startsAt. Independent adequacy bits at the initial build."
  [prior {:keys [partial hidden adequacy]}]
  (if (= partial observation/partial-start)
    (*' (prior hidden) (reduce *' 1 (repeat (count adequacy) (:adequacy step/provisional))))
    0))

(defn- verdict-channel [bit law]
  {:pre [(boolean? bit) (or (nil? law) (map? law))]}
  (if (nil? law)
    (let [truth (if bit :holds :fails)
          instrument (:instrument step/provisional)]
      {:adequate (step/instrument-likelihood instrument truth :passing-witness)
       :inadequate (step/instrument-likelihood instrument truth :recorded-mismatch)})
    (let [mass (get law bit)]
      {:adequate mass :inadequate (-' 1 mass)})))

(defn adequacy
  "SituatedTypingChoice.adequacy and ReviewLaw.verdict. Only the last
   added square has a due judgment."
  ([state]
   {:pre [(map? state)]}
   (adequacy state nil))
  ([{:keys [partial adequacy] :as state} law]
   {:pre [(map? state)]}
   (let [i (:last partial)]
     (if (nil? i)
       {nil 1}
       (verdict-channel (boolean (get adequacy i)) law)))))

(defn pass
  "Forecast.pass and passing. Marginal passing witness at low cost."
  [b]
  (+' (*' b (step/likelihood [:holds :probed] [:passing-witness :low]))
      (*' (-' 1 b) (step/likelihood [:fails :probed] [:passing-witness :low]))))

(defn- adequate-channel
  "Forecast.adequateValue. The adequate judgment for one adequacy bit."
  [bit]
  (get (adequacy {:partial {:last 0} :adequacy {0 bit}}) :adequate))

(defn adequate
  "Forecast.adequate and adequateValue. Marginal adequate judgment."
  [a]
  (+' (*' a (adequate-channel true)) (*' (-' 1 a) (adequate-channel false))))

(defn chance
  "Forecast.chance and fresh. Multiply three independent predictions."
  [fits a b]
  (*' (*' fits (adequate a)) (pass b)))

(defn- chances
  "Predict fits under the supplied prior before any verdict is observed."
  [mission squares prior reader]
  (let [bits (filter #(pos? (prior %)) (assignments (keys squares)))]
    (into {}
          (for [[i entry] squares
                :let [fits (reduce + (for [b bits]
                                       (* (prior b) (get ((:fit reader) i (b i)) :fits 0))))
                      belief (click/prior {:mission mission} [:attempt-fill (:row-id entry)])]]
            [i (chance fits (:adequacy step/provisional) belief)]))))

(defn mix
  "Forecast.mix. Combine coincident destinations, including a no-change yield."
  [q start yields]
  (merge-with + {start (- 1 q)} {(set/union start yields) q}))

(defn example-forecast
  "Forecast.forecast, noSlot, slot and timing. Only a just-handed singleton
   predicts a new finish. The next transition makes that finish visible."
  [squares probabilities {:keys [phase] selected :squares} start]
  (if (and (= :just-handed phase) (= 1 (count selected)))
    (let [i (first selected)]
      (mix (probabilities i) start (get-in squares [i :square :then])))
    (stay nil start)))

(defn- attempt-ids
  "SituatedHandOver.attempts. Walk the menu in order; the first refused
   comparison ends the walk."
  [saved actions fill i ids]
  {:pre [(vector? actions) (integer? i) (<= 0 i) (<= i (count actions))]
   :decreases (-' (count actions) i)}
  (if (< i (count actions))
    (let [action (get actions i)]
      (if (and (vector? action) (= :attempt-fill (get action 0)))
        (let [id (get action 1)
              given (get fill id)
              win (if (nil? given) (click/beats saved id) (click/beats saved id given))]
          (cond
            (:refusal win) win
            win (recur saved actions fill (inc' i) (conj ids id))
            :else (recur saved actions fill (inc' i) ids)))
        (recur saved actions fill (inc' i) ids)))
    ids))

(defn attempts-for
  "SituatedHandOver.attempts and offered, on a menu already built."
  ([saved menu]
   {:pre [(map? saved)]}
   (attempts-for saved menu nil))
  ([saved menu chances]
   {:pre [(map? saved)]}
   (if (:refusal menu)
     menu
     (attempt-ids saved (into [] menu) (get chances :fill) 0 #{}))))

(defn attempts
  "SituatedHandOver.attempts and offered. Score each offered fill once
   against stop, using LifecycleClick.beats. Propagate a refused menu."
  [view saved]
  (attempts-for saved (click/actions view saved)))

(defn bound
  "SituatedHandOver.bound. Clamp a belief only for prediction."
  [b]
  (max 0 (min 1 b)))

(defn rate
  "SituatedHandOver.rate and bound. Use the click's default for an absent
   belief and clamp only the value used for the forecast."
  ([saved id]
   {:pre [(map? saved)]}
   (rate saved id nil))
  ([saved id chances]
   {:pre [(map? saved)]}
   (let [given (get (get chances :fill) id)
         belief (if (nil? given) (click/prior saved [:attempt-fill id]) given)]
     (pass (bound belief)))))

(defn added
  "SituatedHandOver.added. Average over the judgment of a fresh square."
  []
  (chance 1 (:adequacy step/provisional) 1/2))

(defn- request-ids [actions i ids]
  ;; SituatedFitRow.requests. A fit-row offer names its row; nil is dropped.
  {:pre [(vector? actions) (integer? i) (<= 0 i) (<= i (count actions))]
   :decreases (-' (count actions) i)}
  (if (< i (count actions))
    (let [action (get actions i)
          id (when (and (vector? action) (= :fit-row (first action)))
               (second action))]
      (recur actions (inc' i) (if (nil? id) ids (conj ids id))))
    ids))

(defn- requests-for [menu]
  (if (:refusal menu)
    menu
    (request-ids (into [] menu) 0 #{})))

(defn requests
  "SituatedFitRow.requests and offered. A write is not a request."
  [view saved]
  (requests-for (click/actions view saved)))

(defn- typing-order [action]
  (if (vector? action) (get action 1) ""))

(defn- entries-in-hand [view saved actions i entries]
  {:pre [(vector? actions) (integer? i) (<= 0 i) (<= i (count actions))]
   :decreases (-' (count actions) i)}
  (if (< i (count actions))
    (let [action (nth actions i)]
      (if (and (vector? action) (= :type-hole (first action)))
        (let [id (get action 1)
              key (get action 2)
              row (click/find-row saved id)
              note (click/full-note view saved row key)]
          (if (:refusal note)
            note
            (recur view saved actions (inc' i)
                   (conj entries (assoc (click/rebuild note row)
                                       :statement (:statement note) :verdict :fits)))))
        (recur view saved actions (inc' i) entries)))
    entries))

(defn- in-hand
  "SituatedFitRow.InHand. Use the first eligible covering note of each
   offered key, keeping the catalogue indexed by row id."
  [view saved actions]
  (entries-in-hand view saved (vec (sort-by typing-order actions)) 0 []))

(defn- want-of
  "SituatedMissionTrial.wants. The saved want of a row, or the empty set
   when the save names none (as get-in with a default)."
  [saved id]
  (let [want (get (get (get saved :mission) :want-of) id ::absent)]
    (if (= ::absent want) #{} want)))

(defn- request-entries [saved ids i entries]
  {:pre [(vector? ids) (integer? i) (<= 0 i) (<= i (count ids))]
   :decreases (-' (count ids) i)}
  (if (< i (count ids))
    (let [id (get ids i)]
      (recur saved ids (inc' i)
             (conj entries {:kind :request :row-id id :square {:then (want-of saved id)}})))
    entries))

(defn mission-entries
  "SituatedFitRow.Entry. Fit indices precede the requests, whose only
   square data is the goal they would deliver."
  [view saved actions]
  (if (:refusal actions)
    actions
    (let [held (in-hand view saved actions)]
      (if (:refusal held)
        held
        (request-entries saved (vec (sort (requests-for actions))) 0 held)))))

(defn owner "SituatedFitRow.owner." [entry] (:row-id entry))

(defn yields
  "SituatedFitRow.yields. The saved THEN or the requested row's whole want."
  [entries index]
  (get-in entries [index :square :then]))

(defn request-chance
  "SituatedHandOver.requestChance. Bound the last typing belief for this
   row and use the fresh fill prior."
  [saved id]
  (chance 1 (bound (click/typing-belief saved id)) 1/2))

(defn fit-entry?
  "Named fits in the live catalogue have no explicit tag."
  [entry]
  {:pre [(map? entry)]}
  (let [kind (get entry :kind)]
    (or (nil? kind) (= :fit kind))))

(defn- fit-chances [saved entries i values]
  {:pre [(vector? entries) (integer? i) (<= 0 i) (<= i (count entries))]
   :decreases (-' (count entries) i)}
  (if (< i (count entries))
    (let [entry (get entries i)]
      (recur saved entries (inc' i)
             (if (fit-entry? entry)
               (conj values (request-chance saved (owner entry)))
               values)))
    values))

(defn- row-chances [saved rows i chances]
  {:pre [(vector? rows) (integer? i) (<= 0 i) (<= i (count rows))]
   :decreases (-' (count rows) i)}
  (if (< i (count rows))
    (let [id (get-in rows [i :hole :id])]
      (recur saved rows (inc' i)
             (-> chances
                 (assoc :request (assoc (get chances :request) id (request-chance saved id)))
                 (assoc :fill (assoc (get chances :fill) id (click/prior saved [:attempt-fill id])))
                 (assoc :question (assoc (get chances :question) id (added))))))
    chances))

(defn today
  "Read the provisional chances in the order of the mission's fits."
  [saved entries]
  {:pre [(map? saved) (vector? entries)]}
  (row-chances saved (vec (get-in saved [:mission :rows])) 0
               {:request {} :typing (fit-chances saved entries 0 []) :fill {} :question {}}))

(defn- exact-chance? [value]
  {:pre []}
  (or (integer? value) (ratio? value)))

(defn- probability? [value]
  {:pre []}
  (and (exact-chance? value) (<= 0 value) (<= value 1)))

(defn- strict-enclosure? [value]
  {:pre []}
  (and (map? value)
       (= 2 (count value))
       (let [lo (get value :lo)
             hi (get value :hi)]
         (and (exact-chance? lo) (exact-chance? hi) (< lo hi)))))

(defn- review-law-error [law]
  {:pre []}
  (cond
    (nil? law) nil
    (not (and (map? law) (= 2 (count law))
              (contains? law true) (contains? law false))) :invalid-review-law
    :else (let [g1 (get law true)
                g0 (get law false)
                wide1 (strict-enclosure? g1)
                wide0 (strict-enclosure? g0)]
            (cond
              (not (and (or wide1 (probability? g1))
                        (or wide0 (probability? g0)))) :invalid-review-law
              (or wide1 wide0) :inexact-review-law
              :else nil))))

(defn- row-values [defaults supplied]
  {:pre [(map? defaults) (map? supplied)]}
  (merge defaults (select-keys supplied (keys defaults))))

(defn on-save
  "Check supplied chances before scoring, fill in missing saved IDs and
   discard values for IDs no longer present."
  [saved entries supplied]
  {:pre [(map? saved) (vector? entries)]}
  (let [defaults (today saved entries)
        request (get supplied :request)
        typing (get supplied :typing)
        fill (get supplied :fill)
        question (get supplied :question)
        review (get supplied :review)
        review-error (review-law-error review)]
    (cond
      (nil? supplied) defaults
      (not (map? supplied)) {:refusal :invalid-chances}
      (not (and (map? request) (every? probability? (vec (vals request)))))
      {:refusal :invalid-request-chance}
      (not (and (vector? typing) (= (count typing) (count (get defaults :typing)))
                (every? probability? typing)))
      {:refusal :invalid-typing-chance}
      (not (and (map? fill) (every? exact-chance? (vec (vals fill)))))
      {:refusal :invalid-fill-belief}
      (not (and (map? question) (every? probability? (vec (vals question)))))
      {:refusal :invalid-question-chance}
      review-error {:refusal review-error}
      :else (let [uses {:request (row-values (get defaults :request) request)
                       :typing typing
                       :fill (row-values (get defaults :fill) fill)
                       :question (row-values (get defaults :question) question)}]
              (if (nil? review) uses (assoc uses :review review))))))

(defn chances-from-readings
  "Validate row readings and index the typing chances in catalogue order.
   An empty catalogue checks the readings before resolving any fits."
  [saved entries readings]
  {:pre [(map? saved) (vector? entries)]}
  (if (nil? readings)
    nil
    (let [request (get readings :request {})
          typing-row (get readings :typing-row {})
          fill (get readings :fill {})
          question (get readings :question {})]
      (cond
        (not (map? readings)) {:refusal :invalid-chances}
        (not (and (map? request) (every? probability? (vec (vals request)))))
        {:refusal :invalid-request-chance}
        (not (and (map? typing-row) (every? probability? (vec (vals typing-row)))))
        {:refusal :invalid-typing-chance}
        (not (and (map? fill) (every? probability? (vec (vals fill)))))
        {:refusal :invalid-fill-belief}
        (not (and (map? question) (every? probability? (vec (vals question)))))
        {:refusal :invalid-question-chance}
        :else
        (let [n (count entries) i 0]
          ^{:decreases (-' n i)}
          (loop [i i typing []]
            (if (= i n)
              (on-save saved entries {:request request :typing typing :fill fill
                                     :question question :review (get readings :review)})
              (let [entry (get entries i)]
                (if (fit-entry? entry)
                  (let [id (owner entry)
                        p (get typing-row id)]
                    (recur (inc' i) (conj typing (if (nil? p) (request-chance saved id) p))))
                  (recur (inc' i) typing))))))))))

(defn chance-of
  "SituatedFitRow.entryChance. The catalogue puts fit indices first."
  ([saved entry]
   {:pre [(map? saved)]}
   (request-chance saved (owner entry)))
  ([saved entry index chances]
   {:pre [(map? saved) (map? entry)]}
   (cond
     (nil? chances) (chance-of saved entry)
     (fit-entry? entry) (get (get chances :typing) index)
     :else (get (get chances :request) (owner entry)))))

(defn- entry-name [entry]
  ;; SituatedFitRow.Entry, as named in a plan result.
  (let [named {:kind (or (:kind entry) :fit) :row (owner entry) :pattern (:pattern entry)
               :yield (get-in entry [:square :then])}]
    (if (= :split (:kind entry))
      (assoc named :proposal (:proposal entry))
      named)))

(defn- entry-names [entries]
  (mapv entry-name entries))

(defn units
  "SituatedHandOver.units. Tag the two kinds of independent contributions."
  ([view saved partial]
   {:pre [(map? view) (map? saved)]}
   (let [menu (click/actions view saved)]
     (units (mission-entries view saved menu) saved partial (attempts-for saved menu))))
  ([entries saved partial ids]
   {:pre [(map? saved)]}
   (units entries saved partial ids chance-of))
  ([entries saved partial ids entry-chance]
   {:pre [(map? saved)]}
   (units entries saved partial ids entry-chance nil))
  ([entries saved partial ids entry-chance supplied]
   {:pre [(map? saved)]}
   (if (or (:refusal entries) (:refusal ids))
     (if (:refusal entries) entries ids)
     (into {}
           (concat (for [id ids]
                     [[:row id] {:rate (rate saved id supplied)
                                 :goal (get-in saved [:mission :want-of id] #{})}])
                   (for [index (:squares partial)]
                     [[:square index] {:rate (if (nil? supplied)
                                             (entry-chance saved (get entries index))
                                             (chance-of saved (get entries index) index supplied))
                                       :goal (yields entries index)}]))))))

(defn weight
  "SituatedHandOver.weight. The successful units pass and all others fail."
  [units successes]
  (let [ids (vec (keys units))
        i 0]
    ^{:decreases (-' (count ids) i)}
    (loop [i i product 1]
      (if (= i (count ids))
        product
        (let [id (get ids i)
              rate (get (get units id) :rate)]
          (recur (inc' i) (*' product (if (contains? successes id) rate (-' 1 rate)))))))))

(defn- self-contained? [rows id i]
  {:pre [(vector? rows) (integer? i) (<= 0 i) (<= i (count rows))]
   :decreases (-' (count rows) i)}
  (if (= i (count rows))
    false
    (let [row (get rows i)]
      (if (and (= id (get-in row [:hole :id])) (fit/filled? row) (empty? (:needs row)))
        true
        (recur rows id (inc' i))))))

(defn- free-needs? [rows needs i]
  {:pre [(vector? rows) (vector? needs) (integer? i) (<= 0 i) (<= i (count needs))]
   :decreases (-' (count needs) i)}
  (or (= i (count needs))
      (and (self-contained? rows (get needs i) 0)
           (recur rows needs (inc' i)))))

(defn free?
  "SituatedHandOver.free. Every named need has a filled, in-scope
   source that needs nothing itself. Check all rows, even those not offered."
  [saved]
  {:pre [(map? saved)]}
  (let [rows (vec (get-in saved [:mission :rows]))
        i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i]
      (or (= i (count rows))
          (and (free-needs? rows (vec (:needs (get rows i))) 0)
               (recur (inc' i)))))))

(defn- mark
  "SituatedHandOver.mark. A future typing fills its owner even if the
   current hole is untyped. An existing hit fills only a typed hole."
  [row hit extra]
  {:pre [(map? row) (set? hit) (map? extra)]}
  (let [hole (:hole row)
        id (:id hole)
        typing (:typing hole)]
    (cond
      (contains? extra id)
      (assoc row :hole (assoc hole :typing {:kind :filled :statement (get typing :statement "")}))
      (and (contains? hit id) (= :typed (:kind typing)))
      (assoc row :hole (assoc hole :typing (assoc typing :kind :filled)))
      :else row)))

(defn written
  "SituatedHandOver.written. Only hypothetical passes change the table.
   The extra goals are keyed by the owners of successful future typings."
  [saved hit extra]
  {:pre [(map? saved) (set? hit) (map? extra)]}
  (let [mission (:mission saved)
        rows (vec (:rows mission))
        i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i marked []]
      (if (= i (count rows))
        (assoc saved :mission (assoc (assoc mission :rows marked)
                                     :want-of (into (:want-of mission) extra)))
        (recur (inc' i) (conj marked (mark (get rows i) hit extra)))))))

(defn result
  "SituatedHandOver.result. Keep the start and add only newly credited
   facts, measured against the original save before any installation."
  ([saved hit extra start]
   (result saved saved hit extra start))
  ([saved installed hit extra start]
   {:pre [(map? saved) (map? installed) (set? hit) (map? extra) (set? start)]}
   (let [after (click/finish (written installed hit extra))]
     (into start (set/difference after (click/finish saved))))))

(defn- endpoint
  "SituatedHandOver.endpoint. A hit fills its existing row. A successful
   square installs its yield on its owner. Allowed plans use each owner once."
  [saved installed draws start grants successes]
  {:pre [(map? saved) (map? draws) (set? start) (set? successes)]}
  (let [indices (vec (sort successes))
        i 0]
    ^{:decreases (-' (count indices) i)}
    (loop [i i hit #{} extra grants]
      (if (= i (count indices))
        (result saved installed hit extra start)
        (let [unit (get draws (get indices i))
              id (:id unit)]
          (cond
            (= :row (:kind unit)) (recur (inc' i) (conj hit id) extra)
            (contains? grants id) (recur (inc' i) hit extra)
            :else (recur (inc' i) hit (assoc extra id (:goal unit)))))))))

(defn subsets
  "Enumerate all subsets of the supplied distinct unit keys."
  [ids]
  (let [ids (vec ids)
        i 0]
    ^{:decreases (-' (count ids) i)}
    (loop [i i choices [#{}]]
      (if (= i (count ids))
        choices
        (let [id (get ids i)
              j 0
              extended
              ^{:decreases (-' (count choices) j)}
              (loop [j j built choices]
                (if (= j (count choices))
                  built
                  (recur (inc' j) (conj built (conj (get choices j) id)))))]
          (recur (inc' i) extended))))))

(defn mass
  "SituatedHandOver.mass and massBy. Keep the existing subset weights
   and fact-set law. Only the endpoint changes for a dependent table."
  ([units start]
   {:pre [(map? units) (set? start)]}
   (mass units start nil))
  ([units start saved]
   {:pre [(map? units) (set? start) (or (nil? saved) (map? saved))]}
   (mass units start saved {:table saved :grants {} :law {} :scale 1}))
  ([units start saved context]
   {:pre [(map? units) (set? start) (map? context)]}
   (let [context (assoc (assoc context :basis saved) :start start)
         subsets (subsets (keys units))]
     (reduce (fn [law successes]
               (let [finish (if (:basis context)
                              (endpoint (:basis context) (:table context) units (:start context) (:grants context) successes)
                              (reduce set/union (:start context) (map #(get-in units [% :goal]) successes)))]
                 (update law finish (fnil +' 0) (*' (:scale context) (weight units successes)))))
             (:law context) subsets))))


(defn- unit-order [entry]
  {:pre [(vector? entry)]}
  (first entry))

(defn- draws-for [entries units]
  ;; Decode the existing tagged units once. Row names and square indices
  ;; have separate tags, and the same owner cannot be selected twice.
  {:pre [(vector? entries) (vector? units)]}
  (let [i 0]
    ^{:decreases (-' (count units) i)}
    (loop [i i draws {}]
      (if (= i (count units))
        draws
        (let [entry (get units i)
              key (first entry)
              unit (second entry)
              kind (first key)
              index (second key)
              id (if (= :row kind) index (owner (get entries index)))]
          (recur (inc' i) (assoc draws i (assoc unit :kind kind :id id))))))))

(defn mass-by
  "SituatedHandOver.massBy. Draw once per scalar unit key and group
   outcomes by credited facts. For a split branch, context carries
   the installed table, question grants and its approval weight."
  ([saved entries tagged start]
   {:pre [(map? saved) (vector? entries) (vector? tagged) (set? start)]}
   (mass (draws-for entries tagged) start saved))
  ([saved installed draws start context]
   {:pre [(map? saved) (map? installed) (map? draws) (set? start) (map? context)]}
   (mass draws start saved (assoc context :table installed))))

(defn hand-over
  "SituatedHandOver.predict. The caller supplies the chance of each
   ordinary entry. Only the just-handed phase can change the finish."
  ([saved entries ids entry-chance partial start]
   {:pre [(map? saved) (vector? entries) (map? partial) (set? start)]}
   (hand-over saved entries ids entry-chance nil partial start))
  ([saved entries ids entry-chance supplied partial start]
   {:pre [(map? saved) (vector? entries) (map? partial) (set? start)]}
   (if (= :just-handed (:phase partial))
     (let [tagged (units entries saved partial ids entry-chance supplied)]
       (if (free? saved)
         (mass tagged start)
         (mass-by saved entries (vec (sort-by unit-order tagged)) start)))
     (stay partial start))))

(defn- forecast-for [saved entries menu supplied]
  (let [used (when (and (some? supplied) (not (:refusal entries)))
               (on-save saved entries supplied))
        ids (when-not (:refusal used) (attempts-for saved menu used))]
    (cond
      (:refusal entries) entries
      (:refusal used) used
      (:refusal ids) ids
      :else (partial hand-over saved entries ids chance-of used))))

(defn forecast
  "SituatedHandOver.forecast. Resolve the offered fills before closing the
   state space. Every build uses the same certified comparison."
  ([view saved]
   (let [menu (click/actions view saved)]
     (forecast-for saved (mission-entries view saved menu) menu nil)))
  ([view saved entries]
   (forecast-for saved entries (click/actions view saved) nil)))

(defn predict
  "SituatedHandOver.predict. Only a just-handed build predicts new facts."
  [view saved partial start]
  (let [q (forecast view saved)]
    (if (:refusal q) q (q partial start))))

(defn- emissions
  "SituatedTypingChoice.likelihood. Enumerate the support of the product
   of situatedOpenA and the independent adequacy channel."
  ([reader state]
   {:pre [(map? reader) (map? state)]}
   (emissions reader state nil))
  ([{:keys [fit review] :as reader} {:keys [start partial hidden] :as state} law]
   {:pre [(map? reader) (map? state)]}
   (let [i (:last partial)
         fits (if (observation/fit-due? partial) (fit i (hidden i)) {nil 1})
         reviews (if (observation/review-due? partial)
                   (review (:squares partial) [hidden (:adequacy state)]) {nil 1})
         readers {:fit (constantly fits) :review (constantly reviews)}]
     (into {} (for [v (keys fits), w (keys reviews), [d p] (adequacy state law)
                    :let [outcome (observation/observation start partial v w)
                          probability (* (observation/situated-open-a readers state outcome) p)]
                    :when (pos? probability)]
                [[outcome d] probability])))))

(defn- full-state [closure moves {:keys [prior reader review-law] :as input}]
  {:pre [(map? input)]}
  (let [states (full-states closure prior)]
    (if (= :refused (:status states))
      states
      (let [i 0]
        ^{:decreases (-' (count states) i)}
        (loop [i i rows [] initial []]
          (if (= i (count states))
            {:states states :rows rows :D initial
             :B (situated/transitions states moves (:end-prediction closure) (:facts closure))}
            (let [state (get states i)]
              (recur (inc' i) (conj rows (emissions reader state review-law))
                     (conj initial (initial-mass prior state))))))))))

(defn- draw
  "SituatedSmallState.draw. Without a last square only false has mass.
   Agreement requires the same fair 1/2 marginal as the uniform hidden
   assignment. A 2/3 draw would give 19/30 for the first adequate reading."
  [partial]
  {:pre [(map? partial)]}
  (if (nil? (:last partial))
    [[false 1]]
    (let [p (:adequacy step/provisional)]
      [[false (-' 1 p)] [true p]])))

(defn- position [values item]
  {:pre [(vector? values)]}
  (let [i 0]
    ^{:decreases (-' (count values) i)}
    (loop [i i]
      (cond
        (= (count values) i) i
        (= item (get values i)) i
        :else (recur (inc' i))))))

(defn- fact-order [x]
  {:pre []}
  ;; Facts are scalars. Compare within each kind, including exact numbers.
  (cond
    (nil? x) [0 0]
    (boolean? x) [1 x]
    (number? x) [2 x]
    (keyword? x) [3 x]
    :else [4 x]))

(defn- finish-order [entry]
  {:pre [(vector? entry)]}
  (mapv fact-order (sort-by fact-order (first entry))))

(defn- fact-set? [x]
  {:pre []}
  (set? x))

(defn- valid-finish? [facts finish]
  {:pre [(set? facts)]}
  (and (set? finish) (= finish (set/intersection facts finish))))

(defn- destinations [facts start partial law]
  ;; The existing forecaster supplies a finite law. Consume it at this
  ;; boundary as ordered pairs. Only positive edges receive a state index.
  {:pre [(set? facts) (set? start) (map? partial) (vector? law)]}
  (let [i 0]
    ^{:decreases (-' (count law) i)}
    (loop [i i total 0 edges []]
      (if (= i (count law))
        (if (= 1 total)
          edges
          {:status :refused :reason :invalid-q})
        (let [entry (get law i)
              finish (first entry)
              mass (second entry)]
          (cond
            (not (and (valid-finish? facts finish)
                      (or (integer? mass) (ratio? mass)) (<= 0 mass)))
            {:status :refused :reason :invalid-q}
            (zero? mass) (recur (inc' i) total edges)
            :else
            (let [target {:start start :finish finish :partial partial}
                  draws (draw partial)
                  first-draw (first draws)
                  other (second draws)
                  added (conj edges [(assoc target :adequacy (first first-draw))
                                     (*' mass (second first-draw))])]
              (recur (inc' i) (+' total mass)
                     (if other
                       (conj added [(assoc target :adequacy (first other))
                                    (*' mass (second other))])
                       added)))))))))

(defn- index-edges [states edges]
  {:pre [(vector? states) (vector? edges)]}
  (let [i 0]
    ^{:decreases (-' (count edges) i)}
    (loop [i i names states row []]
      (if (= i (count edges))
        {:states names :row row}
        (let [edge (get edges i)
              target (first edge)
              j (position names target)]
          (recur (inc' i) (if (= j (count names)) (conj names target) names)
                 (conj row [j (second edge)])))))))

(defn- join-frontier [frontier row]
  {:pre [(set? frontier) (vector? row)]}
  (let [i 0]
    ^{:decreases (-' (count row) i)}
    (loop [i i ids frontier]
      (if (= i (count row))
        ids
        (recur (inc' i) (conj ids (first (get row i))))))))

(defn- visit [graph action source edges]
  {:pre [(map? graph) (integer? action) (integer? source) (vector? edges)]}
  (let [indexed (index-edges (:states graph) edges)]
    (assoc (assoc graph :states (:states indexed))
           :rows (assoc-in (:rows graph) [action source] (:row indexed)))))

(defn- complete-row [empty-row id edges]
  {:pre [(vector? empty-row) (integer? id) (or (nil? edges) (vector? edges))]}
  (if (nil? edges)
    (assoc empty-row id 1)
    (let [i 0]
      ^{:decreases (-' (count edges) i)}
      (loop [i i row empty-row]
        (if (= i (count edges))
          row
          (let [edge (get edges i)]
            (recur (inc' i) (assoc row (first edge) (second edge)))))))))

(defn- complete-matrix [empty-row rows]
  {:pre [(vector? empty-row) (or (map? rows) (nil? rows))]}
  (let [i 0]
    ^{:decreases (-' (count empty-row) i)}
    (loop [i i matrix []]
      (if (= i (count empty-row))
        matrix
        (recur (inc' i) (conj matrix (complete-row empty-row i (get rows i))))))))

(defn- complete-steps [graph action-count]
  {:pre [(map? graph) (integer? action-count) (<= 0 action-count)]}
  (let [empty-row (vec (repeat (count (:states graph)) 0))
        i 0]
    ^{:decreases (-' action-count i)}
    (loop [i i matrices []]
      (if (= i action-count)
        matrices
        (recur (inc' i) (conj matrices (complete-matrix empty-row (get (:rows graph) i))))))))

(defn- small
  "SituatedReachableStates.prefixSet and used. Start each positive plan
   at D, keeping only that plan's frontier at each step. The sparse rows
   are indexed by move and source. Complete missing pairs with stay."
  [closure moves input]
  {:pre [(map? closure) (vector? moves) (map? input)]}
  (let [start (:sigma0 closure)
        seed {:start start :finish start :partial observation/partial-start :adequacy false}
        policies (:policies input)
        q (:end-prediction closure)
        graph {:states [seed] :rows {}}
        k 0]
    ^{:decreases (-' (count policies) k)}
    (loop [k k graph graph]
      (if (= k (count policies))
        {:states (:states graph)
         :D (assoc (vec (repeat (count (:states graph)) 0)) 0 1)
         :B (complete-steps graph (count moves))}
        (let [policy (get policies k)
              t 0
              result
              ^{:decreases (-' (count policy) t)}
              (loop [t t current graph frontier [0]]
                (if (= t (count policy))
                  current
                  (let [action (get policy t)
                        move (get moves action)
                        i 0
                        step
                        ^{:decreases (-' (count frontier) i)}
                        (loop [i i current current reached #{}]
                          (if (= i (count frontier))
                            {:graph current :frontier (vec (sort reached))}
                            (let [id (get frontier i)
                                  known (get-in current [:rows action id])
                                  state (get (:states current) id)
                                  partial (observation/step move (:partial state))
                                  finish (:finish state)
                                  law (when-not known (q partial finish))
                                  edges (cond
                                          known nil
                                          (= :refused (:status law)) law
                                          (and (map? law) (every? fact-set? (keys law)))
                                          (destinations (:facts closure) finish partial
                                                        (vec (sort-by finish-order law)))
                                          :else {:status :refused :reason :invalid-q})]
                              (if (:status edges)
                                edges
                                (let [next-graph (if known current (visit current action id edges))
                                      row (get-in next-graph [:rows action id])]
                                  (recur (inc' i) next-graph (join-frontier reached row)))))))]
                    (if (:status step)
                      step
                      (recur (inc' t) (:graph step) (:frontier step))))))]
          (if (:status result)
            result
            (recur (inc' k) result)))))))

(defn- outcome-row [state law]
  ;; SituatedReachableOutcomes.fromRows. The provisional reader always
  ;; says fits when due. Only the last square can give an adequacy verdict.
  {:pre [(map? state)]}
  (let [partial (:partial state)
        outcome (observation/observation (:start state) partial
                                         (when (observation/fit-due? partial) :fits)
                                         (when (observation/review-due? partial) :fits))]
    (if (nil? (:last partial))
      [[[outcome nil] 1]]
      (let [channel (verdict-channel (:adequacy state) law)]
        [[[outcome :adequate] (get channel :adequate)]
         [[outcome :inadequate] (get channel :inadequate)]]))))

(defn- outcome-rows [states law]
  {:pre [(vector? states)]}
  (let [i 0]
    ^{:decreases (-' (count states) i)}
    (loop [i i rows []]
      (if (= i (count states))
        rows
        (recur (inc' i) (conj rows (outcome-row (get states i) law)))))))

(defn- include-outcomes [names row]
  {:pre [(vector? names) (vector? row)]}
  (let [i 0]
    ^{:decreases (-' (count row) i)}
    (loop [i i names names]
      (if (= i (count row))
        names
        (let [edge (get row i)
              outcome (first edge)]
          (recur (inc' i)
                 (if (and (pos? (second edge)) (= (count names) (position names outcome)))
                   (conj names outcome)
                   names)))))))

(defn- outcome-names [rows]
  {:pre [(vector? rows)]}
  (let [i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i names []]
      (if (= (count rows) i)
        names
        (recur (inc' i) (include-outcomes names (get rows i)))))))

(defn- likelihood-row [names row]
  {:pre [(vector? names) (vector? row)]}
  (let [i 0]
    ^{:decreases (-' (count row) i)}
    (loop [i i values (vec (repeat (count names) 0))]
      (if (= i (count row))
        values
        (let [edge (get row i)]
          (recur (inc' i) (if (pos? (second edge))
                            (assoc values (position names (first edge)) (second edge))
                            values)))))))

(defn- likelihoods [names rows]
  {:pre [(vector? names) (vector? rows)]}
  (let [i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i matrix []]
      (if (= i (count rows))
        matrix
        (recur (inc' i) (conj matrix (likelihood-row names (get rows i))))))))

(defn- initial-law? [D A]
  {:pre [(vector? D) (vector? A)]}
  (let [i 0]
    ^{:decreases (-' (count D) i)}
    (loop [i i]
      (cond
        (= (count D) i) true
        (and (pos? (get D i)) (not= 1 (get-in A [i 0]))) false
        :else (recur (inc' i))))))

(defn- zero-value? [x]
  {:pre []}
  (and (or (integer? x) (ratio? x)) (zero? x)))

(defn- zero-row? [row]
  {:pre []}
  (and (vector? row) (every? zero-value? row)))

(defn- positive-price? [x]
  {:pre []}
  (and (or (integer? x) (ratio? x)) (pos? x)))

(defn- unchanged-prices? [prices]
  {:pre [(vector? prices)]}
  (let [row (first prices)
        i 0]
    ^{:decreases (-' (count prices) i)}
    (loop [i i]
      (cond
        (= i (count prices)) true
        (not= row (get prices i)) false
        :else (recur (inc' i))))))

(defn reduction-refusal
  "Check the original trial before dropping hidden bits or outcomes.
   Absent novelty means the engine's zero table. The click's implicit
   full preference is the constant fact price, positive by fact-base."
  [trial]
  {:pre [(map? trial)]}
  (let [horizon (:horizon trial)
        novelty (:novelty trial)
        prices (:C trial)]
    (cond
      (not (and (integer? horizon) (<= 2 horizon))) {:refusal :invalid-horizon}
      (and (some? novelty) (not (and (vector? novelty) (every? zero-row? novelty))))
      {:refusal :nonzero-novelty}
      (nil? prices) (when (map? (preference/fact-base)) {:refusal :invalid-plan-weights})
      (not (and (vector? prices) (seq prices) (vector? (first prices))
                (seq (first prices)) (every? positive-price? (first prices))))
      {:refusal :nonpositive-preference}
      (not (unchanged-prices? prices)) {:refusal :varying-preference}
      :else nil)))

(defn- full-price
  "SituatedTypingChoice.preference, Example.price and Forecast.price3.
   Count the full alphabet without allocating it. The product over
   unwanted facts counts both choices of presence. Each wanted fact
   contributes one for absence and the base for presence."
  [facts squares wanted]
  (let [base (preference/fact-base)
        other (situated/space-counts (set/difference facts wanted) squares)
        wanted-total (reduce *' 1 (repeat (count wanted) (+' 1 base)))
        scale (*' (count adequacy-values) (:outcomes other) wanted-total)]
    (fn [outcome] (/ (preference/plan-preference wanted outcome) scale))))

(defn- domain
  "Include every supplied fact, also those mentioned only in THEN."
  [{:keys [mission catalogue wanted facts]}]
  (reduce set/union (set/union facts wanted (:stated mission))
          (concat (vals (:want-of mission)) (mapcat #(vals (:square %)) catalogue))))

(defn wanted
  "SituatedMissionTrial.wanted and wants. Include all in-scope goals,
   even when filled or reserved for the operator."
  [{:keys [mission]}]
  (let [{:keys [rows want-of]} mission]
    (reduce set/union #{}
            (for [row rows :when (= :in-scope (:scope row))]
              (get want-of (get-in row [:hole :id]) #{})))))

(defn initial
  "SituatedMissionTrial.initial and firstReading. Nothing is due."
  [saved]
  [{:snapshot [(click/finish saved) observation/partial-start] :fit nil :review nil} nil])

(defn- last-index
  "The index zipmap over moves would give a move: its last position, or nil."
  [moves move]
  {:pre [(vector? moves)]}
  (let [i (count moves)]
    ^{:decreases i}
    (loop [i i]
      (cond
        (= 0 i) nil
        (= move (get moves (dec' i))) (dec' i)
        :else (recur (dec' i))))))

(defn- policy-indices [moves policy]
  {:pre [(vector? moves) (vector? policy)]}
  (let [i 0]
    ^{:decreases (-' (count policy) i)}
    (loop [i i indices []]
      (if (= i (count policy))
        indices
        (recur (inc' i) (conj indices (last-index moves (get policy i))))))))

(defn- plan-indices [moves plans]
  {:pre [(vector? moves) (vector? plans)]}
  (let [i 0]
    ^{:decreases (-' (count plans) i)}
    (loop [i i policies []]
      (if (= i (count plans))
        policies
        (recur (inc' i) (conj policies (policy-indices moves (into [] (get plans i)))))))))

(defn- short-habit
  "Provisional.habit on the allowable plans: unit weights, columns as move indices."
  [moves horizon plans]
  {:policies (plan-indices (into [] moves) (into [] plans))
   :weights (vec (repeat (count plans) 1))
   :left-out (-' (generic/policy-count moves horizon) (count plans))})

(defn- trial-eligibility [mission text trail entries]
  {:pre [(vector? entries)]}
  (let [n (count entries) i 0]
    ^{:decreases (-' n i)}
    (loop [i i result []]
      (if (= i n)
        result
        (let [entry (get entries i)]
          (recur (inc' i)
                 (conj result (when-not (contains? #{:request :question :split} (:kind entry))
                                (fit/eligibility mission text trail entry)))))))))

(defn- build-model
  "SituatedMissionTrial.model, trial and lawful on the retained alphabet.
   Provisional.habit has unit weight on each allowable plan. The initial
   state is independent of the supplied end prediction."
  [{:keys [mission text trail catalogue wanted allowed looked review-law] :as input}
   alphabet horizon prediction-for state-builder & [allowed-only?]]
  (let [indices (vec (range (count catalogue)))
        entries (vec catalogue)
        eligibility (if (contains? input :eligibility)
                      (:eligibility input)
                      (trial-eligibility mission text trail entries))
        base (preference/fact-base)
        law-error (review-law-error review-law)
        error (or (when law-error {:refusal law-error})
                  (first (filter :error eligibility))
                  (when (map? base) {:refusal (:reason base)}))]
    (if error
      error
      (let [facts (domain input)
            squares (zipmap indices entries)
            start (click/finish input)
            moves (conj (mapv #(vector :add-square %) indices) [:hand-over])
            good (partial (or allowed good?) entries eligibility)
            index (zipmap moves (range))
            plans (cond
                    (some? looked) looked
                    ;; Keep the full table's relative order. The posterior
                    ;; uses the first supported exponent as its reference.
                    allowed-only? (vec (sort-by #(mapv index %)
                                               (habit/orders indices horizon good)))
                    :else (habit/policies indices [] horizon))
            habit (if allowed-only?
                    (short-habit moves horizon plans)
                    (let [weights (habit/build-habit indices [] horizon good (zipmap plans (repeat 1)))]
                      {:policies (generic/enumerate-policies moves horizon)
                       :weights (mapv weights plans)}))
            {:keys [prediction probabilities]} (prediction-for squares)
            ;; The initial finish equals the held set, independently of Q.
            seed-or-step (fn [partial facts]
                           (if (= observation/partial-start partial)
                             (stay partial facts)
                             (prediction partial facts)))
            closure {:facts facts :squares squares :sigma0 start :end-prediction seed-or-step}
            cut? (= :reachable alphabet)
            source (if cut? {:policies (:policies habit)} input)
            {:keys [states rows B D status reason] :as space} (state-builder closure moves source)]
        (if (= :refused status)
          {:refusal [:model reason] :input (:input space)}
          (let [positive (when cut? (outcome-rows states review-law))
                outcomes (cond
                           cut? (outcome-names positive)
                           (= :full alphabet) (vec (for [o (situated/outcomes facts squares), d adequacy-values] [o d]))
                           :else (vec (distinct (mapcat keys rows))))
                A (if cut? (likelihoods outcomes positive)
                      (mapv (fn [row] (mapv #(get row % 0) outcomes)) rows))
                ;; Every full price is the kept price times retained.
                price (full-price facts squares wanted)
                prices (mapv (comp price first) outcomes)
                retained (reduce +' prices)
                c (mapv #(/ % retained) prices)]
            (if (and cut? (not (initial-law? D A)))
              {:refusal :invalid-initial-law}
              {:states states :observations outcomes :actions moves
               :A A :B B :D D
               :C (vec (repeat (inc' horizon) c)) :preference-extension :repeat-last
               :E habit
               :plans plans :chances probabilities :eligibility eligibility
               :price (price {:snapshot [start nil]}) :retained-mass retained
               :horizon horizon :beta-prior (get-in settings/settings [:plan :beta2-prior])
               :delta-beta (get-in settings/settings [:plan :delta-beta]) :record-options {:fuel fuel :n 256}})))))))

(defn model
  "Example.model and trial, Forecast.model3 and trial3. The examples
   supply their own stay or forecast prediction. :full keeps all outcomes
   for small controls."
  ([input] (model input :kept))
  ([input alphabet] (model input alphabet (three-moves)))
  ([{:keys [mission prior reader] :as input} alphabet horizon]
   (build-model input alphabet horizon
                (fn [squares]
                  (if (= horizon (three-moves))
                    (let [probabilities (chances mission squares prior reader)]
                      {:prediction (partial example-forecast squares probabilities)
                       :probabilities probabilities})
                    {:prediction stay}))
                full-state)))

(defn- prepare-error [view horizon]
  (cond
    (contains? view :catalogue) {:refusal :unexpected-catalogue}
    (not (and (integer? horizon) (<= 2 horizon))) {:refusal :invalid-horizon}
    :else nil))

(defn trial-from
  "Build the same listing or trial from prepared entries and prediction.
   Supplied eligibility is indexed in catalogue order."
  [view saved search menu {:keys [entries prediction allowed facts] :as original}]
  {:pre [(map? view) (map? saved) (vector? menu) (map? original)]}
  (let [horizon (if (map? search) (:horizon search) search)
        refusal (or (prepare-error view horizon)
                    (reduction-refusal (assoc original :horizon horizon)))
        mission (:mission saved)
        trail (click/judgments (:trail saved))]
    (cond
      refusal refusal
      (some? (:C original)) {:refusal :unsupported-preference}
      (= :listing (:stage search))
      {:entries entries :menu menu
       :eligibility (if (contains? original :eligibility)
                      (:eligibility original)
                      (trial-eligibility mission (:text view) trail entries))}
      (:refusal prediction) prediction
      (not (ifn? prediction)) {:refusal :missing-prediction}
      :else
      (let [input {:text (:text view) :catalogue entries :mission mission
                   :trail trail :wanted (wanted saved) :facts facts
                   :review-law (get original :review-law)
                   :looked (:looked search) :allowed (or allowed (partial good? saved))}
            input (if (contains? original :eligibility)
                    (assoc input :eligibility (:eligibility original))
                    input)]
        {:entries (entry-names entries)
         :menu menu
         :model (build-model input :reachable horizon
                             (constantly {:prediction prediction}) small true)}))))

(defn trial-for
  "SituatedFitRow.buildTrial. Prepare entries against one live menu.
   Search supplies :horizon and either :stage :listing or :looked."
  [view saved search prepare]
  (let [horizon (if (map? search) (:horizon search) search)
        error (prepare-error view horizon)]
    (if error
      error
      (let [menu (click/actions view saved)
            base (mission-entries view saved menu)]
        (if (:refusal base)
          base
          (trial-from view saved search menu (prepare menu base)))))))

(defn- mission-trial
  "SituatedFitRow.trialFor, noRequests and expanded."
  ([view saved horizon prediction]
   {:pre [(map? view) (map? saved)]}
   (mission-trial view saved horizon prediction nil))
  ([view saved horizon prediction supplied]
   {:pre [(map? view) (map? saved)]}
   (if (= :forecast prediction)
     (trial-for view saved horizon
                (fn [menu entries]
                  {:entries entries
                   :review-law (get supplied :review)
                   :prediction (forecast-for saved entries menu supplied)}))
     (trial-for view saved horizon
                (fn [_ entries] {:entries entries :prediction prediction})))))

(defn mission-model
  "SituatedSmallState.trialCases. Only the initial decision is supported.
   The four-argument form supplies Q for trial controls."
  ([view saved horizon]
   (mission-model view saved :forecast horizon))
  ([view saved prediction horizon]
   (let [trial (mission-trial view saved horizon prediction nil)]
     (or (:model trial) trial))))

(defn- score-signature
  "Exact risk and ambiguity inputs up to permutation. The generic engine
   distinguishes state labels, whereas a permutation of equivalent outcomes
   leaves both terms unchanged. No interval overlap is used as equality."
  [model policy]
  (mapv
   (fn [n]
     (let [state (belief/rollout-state model policy n)
           predicted (belief/predicted-outcomes model state)
           pref (generic/preference-at model n)]
       [(frequencies (map vector predicted pref))
        (frequencies (map (fn [p row] [p (frequencies row)]) state (:A model)))]))
   (range 1 (inc (:horizon model)))))

(defn- certify-tie
  "Use the engine's exact signature test on supported policies. The first
   observation has likelihood one on every initially supported state, so F
   is common. All policies share the same precision. trial-for checks
   zero novelty on the original trial before the one-bit reduction."
  [{:keys [model policies action] :as state}]
  (if (= :action-masses-overlap (:reason action))
    (let [weights (get-in model [:E :weights])
          signatures (into {} (for [i (range (count policies)) :when (pos? (weights i))]
                                [i [0 (score-signature model (policies i)) (weights i)]]))
          selected (assoc (action/certify-tie action policies 0 signatures) :masses (:masses action))]
      (-> state
          (assoc :action selected)
          (assoc-in [:record :step 0 :engine-action] selected)))
    state))

(defn- finish-initial-tie
  "The engine needs a certified action before it can evaluate a stop test.
   For an overlap, supply the exact permutation witness to certify-tie,
   then use the engine's own step assembly and stopping statistic."
  [{:keys [model observations record-options stop-test] :as state}]
  (let [tied (certify-tie state)]
    (if (= :selected-tied (get-in tied [:action :status]))
      (let [step (rollout/assemble-step fuel model (get-in tied [:record :step 0])
                                        observations record-options)
            value (when (:stateEstimate step)
                    (run-record/stopping-statistic (:statistic stop-test) step))]
        (if (and (number? value) (<= value (:bound stop-test)))
          (assoc tied :phase :stopped-by-test :stop 0 :test-values [value])
          {:reason (or (:reason step) :initial-stop-not-certified)}))
      {:reason :action-masses-overlap})))

(defn- score-plans
  "ClosedTrialScores.hard. At time zero the full G is the kept G minus
   horizon times log of the retained preference mass. Posterior is shared.
   SituatedReachableOutcomes.score applies to positive habit weights only."
  [model state]
  (let [shift (real/scale-interval (:horizon model) (real/ln-interval fuel (/ 1 (:retained-mass model))))
        plans (into [] (:plans model))
        weights (into [] (get-in model [:E :weights]))
        gs (into [] (:G state))
        masses (into [] (get-in state [:posterior-enclosure :posterior]))
        ;; Stop at the shortest input, as mapv over four collections does.
        n (min (min (count plans) (count weights)) (min (count gs) (count masses)))
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i scores []]
      (if (= i n)
        scores
        (let [g (get gs i)]
          (recur (inc' i)
                 (conj scores {:plan (get plans i) :allowable? (pos? (get weights i))
                               :kept-g (select-keys g [:lo :hi])
                               :full-g (real/add-interval g shift)
                               :mass (select-keys (get masses i) [:lo :hi])})))))))

(defn- trial-input [model]
  {:pre [(map? model)]}
  (assoc model :stop-test {:statistic :estimate-uncertainty :bound 1}))

(defn settings-for
  "The model and stop test of the plan's initial decision, ties included."
  [model]
  {:pre []}
  (step/settings-for (if (map? model) (trial-input model) model)))

(defn- decide
  "Complete the engine record at the initial decision. Leave ties intact."
  [{:keys [horizon] :as model}]
  (if (or (:error model) (:refusal model))
      model
      (let [;; Record just the initial choice. Estimate uncertainty is at most
            ;; one for any distribution. Score the entire horizon.
            started (engine/begin (trial-input model))
            first-step (when (= :ok (:status started))
                         (engine/step fuel started {:kind :said :value 0}))]
        (cond
          (not= :ok (:status started)) started
          (and (not= :ok (:status first-step))
               (not= :action-masses-overlap (:reason first-step))) first-step
          :else
          (let [state (if (= :action-masses-overlap (:reason first-step))
                        (finish-initial-tie (:state first-step))
                        (:state first-step))
                finished (if (:reason state) state (engine/finish state))
                selection (:action state)]
            (if (= :valid (get-in finished [:verdict :run]))
              {:plans (score-plans model state)
               :selected (case (:status selection)
                           :selected (get (:actions model) (:action selection))
                           :selected-tied (set (map (:actions model) (:actions selection))))
               :horizon horizon :chances (:chances model)
               :price (:price model) :retained-mass (:retained-mass model)
               :states (count (:states model)) :outcomes (count (:observations model))
               :record (:record finished) :certificate (:verdict finished)}
              {:refusal [:trial (or (:reason finished) :invalid-certificate)]}))))))

(defn- scale-habit [weights]
  {:pre [(vector? weights)]}
  (let [n (count weights)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i scaled []]
      (if (= i n)
        scaled
        (recur (inc' i) (conj scaled (/ (get weights i) n)))))))

(defn- example-model
  "Keep the original examples' recorded uniform base mass. The common
   scale cancels in the posterior. Mission trials use Lean's unit weights."
  [input horizon]
  {:pre [(map? input)]}
  (let [trial (model input :kept horizon)]
    (if (or (:error trial) (:refusal trial))
      trial
      (let [habit (:E trial)]
        (assoc trial :E (assoc habit :weights (scale-habit (:weights habit))))))))

(defn choose
  "Forecast.trial3. Score the three-move forecast at the initial snapshot."
  [input]
  {:pre [(map? input)]}
  (decide (example-model input (three-moves))))

(defn choose-two
  "Example.trial, retained for the Forecast.failComparison control."
  [input]
  {:pre [(map? input)]}
  (decide (example-model input (two-moves))))

(defn choose-trial
  "Score a prepared mission trial. Keep the small state's EDN names and
   the observation pairs in the model's index order, outside the engine
   record. Full states carry hidden functions and have no saved names."
  [saved {:keys [model entries] :as trial}]
  (if-not model
    trial
    (let [result (decide model)]
      (if (:certificate result)
        (let [covered (assoc (assoc (assoc (assoc result :entries entries) :saved saved)
                                    :coverage :allowed-plans-only)
                             :left-out (get-in model [:E :left-out]))]
          (if (boolean? (get-in model [:states 0 :adequacy]))
            (assoc (assoc covered :state-names (:states model))
                   :observation-names (:observations model))
            covered))
        result))))

(defn prepare
  "Build the same ordinary mission trial for scoring and checking."
  ([view saved horizon]
   {:pre [(map? view) (map? saved)]}
   (prepare view saved horizon nil))
  ([view saved horizon supplied]
   {:pre [(map? view) (map? saved)]}
   (mission-trial view saved horizon :forecast supplied)))

(defn choose-with-menu
  "Return the plan and the same click menu used to prepare its entries
   and forecast. The next-move chooser uses that order for ties."
  ([view saved horizon]
   {:pre [(map? view) (map? saved)]}
   (choose-with-menu view saved horizon nil))
  ([view saved horizon supplied]
   {:pre [(map? view) (map? saved)]}
   (let [trial (prepare view saved horizon supplied)]
     {:menu (:menu trial) :plan (choose-trial saved trial)})))

(defn choose-mission
  "SituatedSmallState.agrees and sameTies. Score the saved mission at
   turn zero with its own hand-over forecast and the provisional reader."
  [view saved horizon]
  (:plan (choose-with-menu view saved horizon)))

(defn- column-plan [column]
  (get column :plan))

(defn- column-plans [columns]
  (mapv column-plan columns))

(defn- member? [xs x i]
  {:pre [(vector? xs) (integer? i) (<= 0 i) (<= i (count xs))]
   :decreases (-' (count xs) i)}
  (cond
    (= i (count xs)) false
    (= x (get xs i)) true
    :else (recur xs x (inc' i))))

(defn- all-members?
  "Every element of xs occurs in ys, as (subset? (set xs) (set ys))."
  [xs ys i]
  {:pre [(vector? xs) (vector? ys) (integer? i) (<= 0 i) (<= i (count xs))]
   :decreases (-' (count xs) i)}
  (cond
    (= i (count xs)) true
    (member? ys (get xs i) 0) (recur xs ys (inc' i))
    :else false))

(defn- distinct-from?
  "No element of xs from i on equals a later one, as (= (count xs) (count (set xs)))."
  [xs i]
  {:pre [(vector? xs) (integer? i) (<= 0 i) (<= i (count xs))]
   :decreases (-' (count xs) i)}
  (cond
    (= i (count xs)) true
    (member? xs (get xs i) (inc' i)) false
    :else (recur xs (inc' i))))

(defn check-list
  "SituatedAllowedRecord.checkList. The model comes from the current
   mission, not the submitted record. Compare the list in any order.
   This checks plans and the omitted count only. check-trial compares
   state and observation names. The click menu belongs to the chooser."
  [{:keys [actions horizon plans]} result]
  (and (vector? (:plans result))
       (let [submitted (column-plans (:plans result))]
         (and (distinct-from? submitted 0)
              (let [listed (into [] plans)]
                (and (all-members? listed submitted 0) (all-members? submitted listed 0)))
              (= (:left-out result) (-' (generic/policy-count actions horizon) (count submitted)))))))

(defn bound-to
  "SituatedAllowedRecord.boundTo. Decode every present step using the
   rebuilt alphabet and compare each column's exact habit weight.
   This binds policy columns only, not the state or observation names."
  [{:keys [actions plans E]} result]
  (let [submitted (mapv :plan (:plans result))
        weights (zipmap plans (:weights E))
        steps (get-in result [:record :step])
        decode (fn [policy] (mapv #(get actions %) policy))]
    (and (vector? steps) (some some? steps)
         (every? (fn [{:keys [policy E]}]
                   (and (vector? policy) (every? vector? policy) (vector? E)
                        (= submitted (mapv decode policy))
                        (= (mapv weights submitted) (mapv :value E))))
                 (remove nil? steps)))))

(defn- submitted-plan [column]
  {:pre [(map? column)]}
  (:plan column))

(defn check-trial
  "Check the allowed list, then replay in the submitted column order.
   Compare the stored engine record with the independently rebuilt model."
  [saved {:keys [model] :as rebuilt} result]
  {:pre [(map? saved) (map? result)]}
  (let [record (:record result)]
    (and model (step/checkable-record? record) (check-list model result)
         (let [plans (mapv submitted-plan (:plans result))
               ordered (assoc model :plans plans
                              :E (short-habit (:actions model) (:horizon model) plans))
               settings (settings-for ordered)]
           (and (nil? (:refusal settings))
                (= :valid (:run (engine/check-record record settings)))
                (bound-to model result)
                (= (choose-trial saved (assoc rebuilt :model ordered)) result)
                (= :valid (get-in result [:certificate :run])))))))

(defn check
  "Recompute the choice and full-alphabet shift before checking the
   engine certificate. Mission trials replay their original inputs."
  ([input horizon result]
   {:pre [(map? input) (map? result)]}
   (let [record (:record result)]
     (and (or (= (two-moves) horizon) (= (three-moves) horizon))
          (step/checkable-record? record)
          (let [model (example-model input horizon)
                settings (settings-for model)]
            (and (nil? (:refusal settings))
                 (= :valid (:run (engine/check-record record settings)))
                 (= (decide model) result))))))
  ([view saved horizon result]
   {:pre [(map? view) (map? saved) (map? result)]}
   (check-trial saved (prepare view saved horizon) result)))
