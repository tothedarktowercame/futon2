(ns futon2.aif.wm.click-ending
  "The last page of a click in plain words: which mission was chosen, what each
   move did, and how the click ended (WholeClick.Ending). Every statement is
   copied from the click's files. Nothing is scored or decided here."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]))

(defn- counted [n noun]
  (str n " " noun (when (not= 1 n) "s")))

(defn- action-text [action]
  (let [[kind id] (when (vector? action) action)]
    (case kind
      :type-hole (str "say what would fill the hole \"" id "\"")
      :attempt-fill (str "do the work for the hole \"" id "\"")
      (case action
        :stop "stop, and hand the mission back to the operator"
        :done "nothing, the mission is delivered"
        (pr-str action)))))

(defn- result-text
  "Read the trail entry the move appended, not the seats' own words. A
   rejected entry says why only where the verdict itself says it."
  [{:keys [action after]}]
  (let [[tag value verdict _ posterior] (peek (:trail after))
        typing? (= :type-hole (first action))]
    (case tag
      :typing (str "Pattern " (first (get-in value [:observation :pattern])) " was judged to fit. The statement was judged "
                   (if (= :adequate (get-in value [:observation :verdict]))
                     "adequate, and is now the hole's statement."
                     "inadequate, so the hole still has no accepted statement."))
      :fill (str "The work was judged " (if (= :passing-witness (:value verdict))
                                          "to match the statement, and the hole is filled."
                                          "not to match the statement, so the hole is still unfilled.")
                 " Cost: " (name (:cost verdict)) ". Belief that this work can be done: now " posterior ".")
      :rejected (cond
                  (and (= :nothing verdict) typing?) "The fitter found no pattern that fits. Nothing was accepted."
                  (= :nothing verdict) "The worker reported that the work was not done. Nothing was accepted."
                  (= :does-not (get-in verdict [1 :fit :verdict]))
                  (str "Pattern " (first (get-in verdict [1 :fit :pattern])) " was judged not to fit. Nothing was accepted.")
                  :else "The answer did not meet the conditions for being accepted.")
      "No result is recorded.")))

(defn- move-text [n {:keys [record artifact saved?]}]
  (str "Move " n ": " (action-text (:action record)) ".\n" (result-text record)
       (when artifact
         (str "\nCommit judged: " (:commit artifact) " in " (:repo artifact) "."))
       (when-not saved? "\nThis result is not recorded as saved.")))

(defn- ending-text
  "One sentence per ending. Endings outside the Lean's three say so.
   AGAIN? means an earlier click saved a result for this mission."
  [again? {:keys [kind moves length action refusal reason why unknown commit branches step class message]}]
  (let [outside " This ending is not one of the Lean's."]
    (case kind
      :delivered "The mission is delivered: no hole in it needs more work."
      :stop (if (zero? moves)
              (str (if again? "Chosen again" "Chosen")
                   ", no move made, stopped. The click judged that stopping was better than any work on this mission.")
              "Stopped. The click judged that stopping was better than any further work on this mission.")
      :planned-length (str "The click reached its planned length of " (counted length "move")
                           ". Its next choice would have been: " (action-text action) ".")
      :no-mission "Layer 1 chose no mission. No move was made."
      :unknown-cost (str "The work was judged, but what it cost could not be measured (" (pr-str unknown)
                         "), so no result was recorded. The work is kept: commit " commit
                         (when (seq branches) (str " on " (str/join ", " branches))) "." outside)
      :no-verdict (str "No usable answer came back: " (pr-str refusal) "."
                       (when commit (str " The work is kept: commit " commit ".")) outside)
      :refused (str "The click refused to go on: " (pr-str refusal) "." outside)
      :not-built (str "The mission needs a step that is not built yet: " (pr-str reason) "." outside)
      :exception (str "The click failed at the step " (pr-str step) ": " class
                      (when message (str ", " message)) "." outside)
      (str "The click ended without a result: " (pr-str (or why reason kind)) "." outside))))

(defn page
  "ENDING is ending.edn. BEFORE is the chosen mission's saved pair at the start,
   or nil. MOVES holds each recorded move's record, any commit judged and
   whether its save was confirmed."
  [{:keys [mission saved] :as ending} before moves]
  (let [earlier (count (:trail before))
        made (or (:moves ending) (count moves))
        kept (filter :saved? moves)]
    (str/join
     "\n\n"
     (concat
      [(if mission (str "Mission chosen: " mission) "No mission is recorded for this click.")]
      (when (pos? earlier)
        [(str "Earlier clicks had already saved " (counted earlier "result") " for this mission.")])
      (map-indexed #(move-text (inc %1) %2) moves)
      [(str "How it ended: " (ending-text (pos? earlier) (assoc ending :moves made)))]
      (cond
        (and (seq kept) (= (:mission before) (get-in (last kept) [:record :after :mission])))
        ["The answers above are saved with the mission. None of its holes changed."]
        (and mission before (empty? kept) (nil? saved))
        ["Nothing was saved for this mission, so the next click starts from the same record of it."])))))

(defn read-page
  "Read a click directory and build its page. A move without a record is
   described by the ending alone. An exception names no mission, so the
   mission is then the decision's."
  [dir]
  (let [read-edn (fn [file]
                   (when (.isFile (io/file file))
                     (edn/read-string (slurp file))))
        moves (loop [n 1 found []]
                (let [path (io/file dir "moves" (str n))]
                  (if-let [record (read-edn (io/file path "record.edn"))]
                    (recur (inc n)
                           (conj found {:record record
                                        :saved? (= :written (:status (read-edn (io/file path "write.edn"))))
                                        :artifact (get-in (read-edn (io/file path "seats.edn"))
                                                          [:record :judge :request :artifact])}))
                    found)))
        decision (read-edn (io/file dir "decision.edn"))]
    (page (merge (when-let [id (get-in decision [:row :id])] {:mission id})
                 (read-edn (io/file dir "ending.edn")))
          (:before decision) moves)))
