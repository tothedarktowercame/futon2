(ns futon2.aif.wm.fuel-steps
  "Words for a choice made within a number of plans, and for a statement
   written again. Read at mathlib4 761fc87acf: SituatedPlanFuel Record,
   Exit and Decision; LifecycleRetype Withdrawal; SituatedRetyping
   byConvention and write; WholeClick MoveOn and TraceOn.terminal.

   It makes text from values and does nothing else: it does not rerun a
   search, settle a tie or draw between leaders. The click's pages
   and the briefing print these lines (P-A9-67B).

   Edge: every function that returns text (`decision-lines`, `fuel-lines`,
   `withdrawal-lines` and the private helpers they call). The one checked
   calculation is `largest-compared`."
  (:require [clojure.string :as str]))

(def missing-text "missing")

(defn- shown
  "A scalar for display; a key that is not there is said to be missing."
  [x]
  (cond
    (nil? x) missing-text
    (string? x) x
    (keyword? x) (name x)
    (integer? x) (str x)
    (ratio? x) (str x)
    :else "a value of another kind"))

(defn- quoted [x]
  (if (nil? x) missing-text (str "“" (shown x) "”")))

(defn- joined
  "Texts joined with a separator; an empty vector says none."
  [texts separator]
  {:pre [(vector? texts) (string? separator)]}
  (if (empty? texts) "none" (str/join separator texts)))

(defn- row-text
  "A row by its name when the names hold it, else by its id. Without a map
   of names the id is how the page calls the row, and nothing is missing."
  [names id]
  (cond
    (nil? id) "a hole whose id is missing"
    (nil? names) (quoted id)
    (and (map? names) (contains? names id) (some? (get names id))) (quoted (get names id))
    :else (str (quoted id) " (its name is missing)")))

(defn- pattern-text [key]
  (if (vector? key)
    (str "pattern " (quoted (get key 0)) " (hash " (shown (get key 1)) ")")
    (str "a pattern whose name is " missing-text)))

(defn- action-text
  "An action of the click, or hand-over, as words."
  [names action]
  (cond
    (nil? action) "a missing action"
    (= :hand-over action) "hand over"
    (= :stop action) "stop"
    (= :done action) "done"
    (not (vector? action)) (str "an unknown action " (quoted action))
    :else
    (let [kind (get action 0)
          row (row-text names (get action 1))]
      (case kind
        :fit-row (str "ask for a pattern that fits " row)
        :type-hole (str "write the statement of " row " from " (pattern-text (get action 2)))
        :ask-split (str "ask for a division of " row " into parts")
        :split-by (str "judge the division " (quoted (get action 2)) " of " row)
        :attempt-fill (str "attempt the work for " row)
        :write-pattern (str "write a pattern for " row)
        (str "an unknown action " (quoted kind))))))

(defn- actions-text [names actions]
  (if (vector? actions)
    (joined (mapv (fn [a] (action-text names a)) actions) "; ")
    missing-text))

(defn- cause-text [cause]
  (cond
    (= :no-judged-list cause) "no judged list of its parts"
    (= :operator cause) "it is the operator's to resolve"
    (= :not-better cause) "attempting the work does not beat stopping"
    (= :nothing-to-ask cause) "nothing is left to ask"
    (and (vector? cause) (= :waiting (get cause 0))) (str "waiting for " (quoted (get cause 1)))
    (and (vector? cause) (= :no-answer (get cause 0)))
    (str (quoted (get cause 3)) " answered no to the request " (quoted (get cause 1))
         (if (= "" (get cause 4)) ", without words" (str ", in these words: " (quoted (get cause 4)))))
    (vector? cause) (str "an unknown reason " (quoted (get cause 0)))
    :else (str "an unknown reason " (quoted cause))))

(defn- reason-text
  "SituatedMove.why of one row. No cause means that something could still
   be asked about it, as when the number of plans ran out first."
  [names pair]
  (if (and (vector? pair) (vector? (get pair 1)))
    (let [causes (get pair 1)]
      (str (row-text names (get pair 0)) ": "
           (if (empty? causes) "nothing recorded blocks it" (joined (mapv cause-text causes) ", "))))
    "a reason whose row or causes are missing"))

(defn- reasons-text [names reasons]
  (cond
    (not (vector? reasons)) (str "the reasons are " missing-text)
    (empty? reasons) "no open hole is named"
    :else (joined (mapv (fn [pair] (reason-text names pair)) reasons) "; ")))

(defn- plans-text [n]
  (str n (if (= 1 n) " plan" " plans")))

(defn- ties-line
  "Tied actions, taken in the listed order (WholeClick.step)."
  [names what ties]
  (when (and (vector? ties) (seq ties))
    (str what " tied: " (actions-text names ties) ". The first in the listed order is taken.")))

(defn- entry-text
  "Entry by its NUMBER, read through :actions (SituatedPlanFuel.Record.action)."
  [names actions number]
  (str "entry " (shown number) ", to "
       (if (and (map? actions) (contains? actions number))
         (action-text names (get actions number))
         (str "an action that is " missing-text))))

(defn- entries-line [names record]
  (let [entries (get record :entries)
        actions (get record :actions)]
    (if (vector? entries)
      (str "The plans are built from " (count entries) " "
           (if (= 1 (count entries)) "entry" "entries")
           (if (empty? entries)
             "."
             (str ", in the order listed: "
                  (joined (mapv (fn [n] (entry-text names actions n)) entries) "; ") ".")))
      (str "The entries of the plans are " missing-text "."))))

(defn- chosen-lines
  "SituatedPlanFuel.completeMove: the ordinary choice on a complete comparison."
  [names move]
  (let [kind (get move :kind)]
    (cond
      (= :act kind)
      (filterv some? [(str "The move chosen: " (action-text names (get move :action)) ".")
                      (ties-line names "Plans" (get move :plan-ties))
                      (ties-line names "On handing over, attempts" (get move :hole-ties))])
      (= :returned kind)
      [(str "The choice is to stop and return to the operator. Reasons: "
            (reasons-text names (get move :reasons)) ".")]
      :else [(str "The move is of an unknown kind: " (quoted kind) ".")])))

(defn- exit-lines
  "SituatedPlanFuel.exit: what the machine does when the number ran out."
  [names move]
  (let [kind (get move :kind)
        action (get move :action)]
    (cond
      (and (= :act kind) (vector? action) (= :attempt-fill (get action 0)))
      (filterv some? [(str "Instead it attempts the work for " (row-text names (get action 1))
                           ", because attempting beats stopping.")
                      (ties-line names "Attempts" (get move :hole-ties))])
      (= :returned kind)
      [(str "Instead it returns to the operator. Reasons: "
            (reasons-text names (get move :reasons)) ".")]
      (= :act kind)
      [(str "Instead it does something the exit does not state: "
            (action-text names action) ".")]
      :else [(str "What it does instead is of an unknown kind: " (quoted kind) ".")])))

(defn- leaders-line
  "Record.leaders of an unfinished search: evidence, never the choice."
  [names looked total leaders]
  (cond
    (not (vector? leaders)) (str "The best found is " missing-text ".")
    (empty? leaders) (str "No best was found in " looked " of " (plans-text total) ".")
    (= 1 (count leaders))
    (str "The best found in " looked " of " (plans-text total) " was: "
         (action-text names (get leaders 0)) ". This is evidence; it is not what the machine chose.")
    :else
    (str "The best found in " looked " of " (plans-text total) " were " (count leaders) ", tied: "
         (actions-text names leaders) ". No draw is made between them. This is evidence; "
         "it is not what the machine chose.")))

(defn- given-lines [fuel record]
  (let [recorded (get record :fuel)]
    (filterv some? [(str "The number of plans allowed was " (shown fuel) ".")
                     (when (not= fuel recorded)
                       (str "The comparison's own number is " (shown recorded) ", not " (shown fuel) "."))])))

(defn- search-lines [decision fuel names]
  (let [record (get decision :record)
        move (get decision :move)
        looked (get record :looked)
        left (get record :left)
        label (get record :label)
        tag (when (vector? label) (get label 0))]
    (cond
      (not (map? record)) [(str "The comparison of plans is " missing-text ".")]
      (not (and (vector? looked) (vector? left)))
      (into (given-lines fuel record) [(str "The plans looked at or left are " missing-text ".")])
      :else
      (let [n (count looked)
            total (+' (count looked) (count left))]
        (case tag
          :complete
          (into (into (into (given-lines fuel record)
                            [(if (= 1 total) "Every plan was compared: the one there is." (str "Every plan was compared: all " total " of them."))])
                      [(entries-line names record)])
                (chosen-lines names move))
          :nothing-looked-at
          (into (into (into (given-lines fuel record)
                            [(str "No plan was looked at, of " (plans-text total) ". So no plan was chosen.")])
                      [(entries-line names record)])
                (exit-lines names move))
          :best-found-within
          (into (into (into (given-lines fuel record)
                            [(str "The number ran out: " n " of " (plans-text total) " " (if (= 1 n) "was" "were") " looked at.")
                             (entries-line names record)])
                      [(leaders-line names n total (get record :leaders))])
                (exit-lines names move))
          (into (given-lines fuel record)
                [(str "The comparison ended in an unknown way: " (quoted tag) ".")]))))))

(defn decision-lines
  "A decision of `plan-fuel/decide`, the number given and the rows' names
   (id -> name) as sentences. SituatedPlanFuel.Decision: held already and
   a missing pattern precede any search; complete holds the ordinary move;
   exhausted holds the exit, and its leaders are evidence only."
  [decision fuel names]
  {:pre [(or (nil? names) (map? names))]}
  (let [move (get decision :move)
        kind (get move :kind)]
    (cond
      (not (map? decision)) [(str "The decision is " missing-text ".")]
      (contains? decision :refusal) [(str "The choice was refused: " (quoted (get decision :refusal)) ".")]
      (not (map? move)) [(str "The move is " missing-text ".")]
      (= :held-already kind) ["What the mission wants is already held, so no plans were searched."]
      (= :missing-pattern kind)
      [(str "The " (pattern-text (get move :key)) " named for " (row-text names (get move :row))
            " is missing, so no plans were searched.")]
      :else (search-lines decision fuel names))))

(defn- compared-count
  "Plans compared by one decision; nil when it made no search."
  [decision]
  (let [looked (get (get decision :record) :looked)]
    (when (vector? looked) (count looked))))

(defn- larger [best decision]
  (let [n (compared-count decision)]
    (cond
      (nil? n) best
      (nil? best) n
      (< best n) n
      :else best)))

(defn largest-compared
  "The largest number of plans any of the decisions compared (Record looked);
   nil when none made a search."
  [decisions]
  {:pre [(vector? decisions)]}
  (reduce larger nil decisions))

(defn fuel-lines
  "The numbers a click record shows: the number given and the largest
   number of plans any of its choices compared (WholeClick ClickInputOn.fuel,
   MoveOn.comparison, TraceOn.terminal)."
  [fuel decisions]
  {:pre [(vector? decisions)]}
  (let [largest (largest-compared decisions)]
    {:fuel fuel
     :largest largest
     :lines [(str "The number of plans allowed at each choice was " (shown fuel) ".")
             (if (nil? largest)
               "No choice of this click searched plans."
               (str "The most plans any choice of this click compared was " largest "."))
             (str "No count yet comes from a mission really worked on, so the number "
                  (shown fuel) " is provisional.")]}))

(defn withdrawal-lines
  "LifecycleRetype.Withdrawal `{:row :old :position :fit :statement}` and
   SituatedRetyping.byConvention (`:by-convention` or nil) as sentences.
   retype: the old statement is taken off, then the ordinary typing is
   written; the row's chance starts again only if the judge accepts it."
  [withdrawal convention names]
  {:pre [(or (nil? names) (map? names))]}
  (if (not (map? withdrawal))
    [(str "The statement written again is " missing-text ".")]
    (let [row (row-text names (get withdrawal :row))]
      (filterv some?
               [(str "The judge found the statement of " row " at fault, in the fill at place "
                     (shown (get withdrawal :position)) " of the trail.")
                (str "The old statement: " (quoted (get withdrawal :old)) ".")
                (str "The new statement: " (quoted (get withdrawal :statement)) ", from "
                     (pattern-text (get withdrawal :fit)) ".")
                "The old statement was taken off the row."
                "The row's chance starts again only if the new statement is accepted."
                (cond
                  (nil? convention) nil
                  (= :by-convention convention)
                  (str "By convention: asking for a division of " row
                       " was tied with writing the statement again.")
                  :else (str "The convention is of an unknown kind: " (quoted convention) "."))]))))
