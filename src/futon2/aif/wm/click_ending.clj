(ns futon2.aif.wm.click-ending
  "The last page of a click in plain words: which mission was chosen, what each
   move did, and how the click ended (WholeClick.Ending). Every statement is
   drawn from the click's files. The page is outside Lean. It asks LifecycleClick
   which rows are settled and scores or decides nothing."
  (:require [clojure.edn :as edn]
            [clojure.set :as set]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.wm.click-steps :as steps]
            [futon2.aif.wm.fuel-steps :as fuel-page]
            [futon2.aif.wm.learned-preferences :as preferences]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.pattern-offers :as offers]
            [futon2.aif.wm.seat-requests :as seats]
            [futon2.aif.wm.step-cost :as meter]
            [futon2.aif.wm.whole-click :as whole])
  (:import [java.io PushbackReader]
           [java.nio.charset StandardCharsets]))

(defn counted [n noun]
  (str n " " noun (when (not= 1 n) "s")))

(defn action-text [action]
  (let [[kind id] (when (vector? action) action)]
    (case kind
      :fit-row (str "find patterns that fit the hole \"" id "\"")
      :type-hole (str "judge the statement for the hole \"" id "\" from pattern " (first (nth action 2)))
      :write-pattern (str "write a pattern for the hole \"" id "\"")
      :ask-split (str "get a division of the hole " (pr-str id) " into parts")
      :split-by (str "judge the division " (pr-str (nth action 2 nil)) " of the hole " (pr-str id))
      :attempt-fill (str "do the work for the hole \"" id "\"")
      :returned "return the mission to you"
      :missing-pattern (str "stop because the full pattern for the hole \"" id "\" is missing")
      (case action
        :hand-over "hand the choice to the hole"
        :stop "stop, and hand the mission back to the operator"
        :done "nothing, the mission is delivered"
        (pr-str action)))))

(def ^:private reasons
  {:wrong-action "the answer was for a different action"
   :outside-library "the pattern and its hash were not in the library"
   :no-usable-pattern "no usable pattern was supplied"
   :invalid-drafts "the drafts did not meet the requirements for this hole"
   :too-many-names "the division adds more new items than this mission may still add"
   :used-name "the division uses again an item that an earlier division added"
   :shared-part-ids "a part name was used more than once in the drafts"
   :no-draft "no draft of that name was waiting for this hole"
   :wrong-draft "the review changed the draft it was meant to judge"
   :invalid-split "the division did not meet the requirements for splitting this hole"
   :split-review "the review did not approve the whole division or all its parts"
   :no-rise "the division did not improve the chance of success"
   :reused-revision "this commit had already been counted for this hole"
   :reused-receipt "this worker's report had already been counted for this hole"
   :wrong-row "the answer concerned a different hole"
   :invalid-fill "the work observation was invalid"
   :invalid-omission "the judge named something this hole does not have to deliver"
   :refused-before "this pattern had already been answered for this text and hole"
   :invalid-reading "the answer did not match the reading or lacked the required details"
   :invalid-fit-judge "the judge of the fit was not named, or was the seat that proposed it"
   :no-fit-in-hand "there was no matching accepted fit in hand"
   :empty-fit "the list of fits was empty"})

(defn- judge-reason [words]
  (when (seq words) (str "\nThe judge's reason: " words)))

(defn- judgment-text
  "The judge's words and any disagreement between its verdict and answers.
   COUNTS? is false for a judge the click does not accept: LifecycleClick's
   invalidFitJudge is no judgment and does not stop the pattern."
  [counts? {:keys [words said] :as judgment}]
  (let [[_ disagreed?] (lifecycle/read-fit-reply judgment)]
    (str (judge-reason words)
         (when disagreed?
           (case said
             :fits (let [questions [[:tension "is there a tension here"]
                                   [:ground "do the grounds explain it"]
                                   [:result "does THEN follow"]]
                         denied (for [[key question] questions :when (false? (key judgment))]
                                  question)]
                     (str "\nThe judge said it fits, but answered no to: "
                          (str/join "; " denied) "."
                          (when counts? " It counts as not fitting.")))
             :does-not "\nThe judge answered yes to all three questions, but said that it does not fit."
             :could-not-say "\nThe judge answered yes to all three questions, but could not say whether it fits.")))))

(defn- row-id [row]
  (get-in row [:hole :id]))

(defn- row-for [saved id]
  (first (filter #(= id (row-id %)) (get-in saved [:mission :rows]))))

(defn- pending-text [after id assumptions]
  (when (and (seq assumptions) (not (lifecycle/settled? after (row-for after id))))
    (let [open (remove #(lifecycle/settled? after (row-for after %)) (distinct assumptions))
          one? (= 1 (count open))]
      (when (seq open)
        (str "\nIt is done, and not counted yet: it takes " (if one? "the hole " "the holes ")
             (str/join ", " (map pr-str open)) " for granted, and "
             (if one? "that hole is not settled." "those holes are not settled."))))))

(defn- names-text [ids]
  (if (seq ids) (str/join ", " (map pr-str ids)) "no holes"))

(defn- assumption-error [before action answer]
  (when (and (vector? answer) (= :fill (first answer)))
    (let [expected (lifecycle/assumed before (row-for before (second action)))
          named (nth answer 3 nil)]
      (cond
        (:refusal expected)
        (str "Which holes this work may take for granted could not be told: "
             (pr-str (:refusal expected)) ".")
        (not= expected named)
        (str "The judge was to name " (names-text expected) " and named " (names-text named) ".")))))

(defn newly-settled-text [before after]
  (for [row (get-in before [:mission :rows])
        :when (and (= :filled (get-in row [:hole :typing :kind]))
                   (not (lifecycle/settled? before row))
                   (lifecycle/settled? after (row-for after (row-id row))))]
    ;; Settled by its own credit or by facts held from another row, so this
    ;; speaks of the hole and not of whose work supplied it.
    (str "The hole " (pr-str (row-id row)) ", filled earlier, now counts as done.")))

(defn- facts-text [mission-id facts]
  (str/join "; " (mapv seats/wanted-fact-text (repeat (count facts) mission-id)
                       (sort-by pr-str facts))))

(defn- comparison-text [after note verdict comparison]
  ;; The saved comparison describes the fit. Only the sentence about a
  ;; future judgment depends on what the hole still owes after this move.
  (cond
    (nil? comparison) "\nNot compared."
    (not= :fits verdict) nil
    (empty? comparison) "\nNothing the hole still owes is left out."
    :else
    (let [mission-id (get-in after [:mission :entry :id])
          row (lifecycle/find-row after (:row note))
          missing (when row (set/difference (lifecycle/owed after row) (:then note)))]
      (str "\nIt leaves out: " (facts-text mission-id comparison)
           ". The click found this by comparing what the hole still owes with what the pattern gives. "
           "The judge was not asked."
           (when (and row (seq (set/intersection comparison missing)))
             " Its statement is not put to a judge while something is left out.")))))

(defn- typing-text [mission-id breadcrumb omitted said found covered]
  (if (= :adequate (get-in breadcrumb [:observation :verdict]))
    "The statement was judged adequate, and is now the hole's statement."
    (str "The statement was judged inadequate, so the hole still has no accepted statement."
         (when (seq omitted)
           (str "\nThe judge named as left out: " (facts-text mission-id omitted) "."))
         (when (seq found)
           (str "\nLeft out by comparison, because the pattern does not give it: "
                (facts-text mission-id found) "."))
         (when (seq covered)
           (str "\nIt would give: " (facts-text mission-id covered) "."))
         (when (= :adequate said)
           (cond
             (seq omitted) "\nThe judge said adequate, but named what is left out. It counts as inadequate."
             (seq found) "\nThe judge said adequate. It counts as inadequate, because the hole still owes what was found by comparison.")))))

(defn- report-text [{:keys [worker reason]} belief]
  (str worker " reported that the work was not done. In the worker's words:\n"
       reason "\nBelief that this work can be done: now " belief "."))

(defn- history-text [history]
  (apply str
         (for [[tag data evidence :as entry] history]
           (case tag
             :operator-answer (str "\nThe worker was told the operator's answer.\n"
                                   (seats/operator-answer-text entry))
             :not-done (str "\nThis attempt follows a \"not done\". The worker was told the earlier reason:\n"
                            (:reason data))
             :fill (if (get entry 6)
                     (str "\nThe worker was told about the earlier attempt. "
                          (seats/fill-history-text entry))
                     (str "\nThis attempt follows a failed attempt. The worker was told that the work "
                          "did not match the statement, with commit " (:artifact-revision evidence)
                          " and the judge's note " (second (:evidence evidence)) "."))
             :skim (str "\nThe worker was told about the reading before this work.\n"
                        (seats/skim-history-text data))
             (str "\n" (seats/unknown-history-text tag))))))

(defn- reading-text [observation]
  (str (case (:value observation)
         :passing-witness "the work matched the statement"
         :recorded-mismatch "the work did not match the statement"
         "the result is missing")
       (if (= :author-assertion (:evidence observation))
         ". The author said so. There is no judge's note."
         (str ". Judge's note: " (get-in observation [:evidence 1]) "."))))

(defn- fill-review-text [initial review counted?]
  (when review
    (let [second-reading (get-in review [:rebuttal 1])]
      (str "\nFirst reading: " (reading-text initial)
           (seats/argument-text review)
           (cond
             second-reading (str "\nSecond reading: " (reading-text second-reading)
                                 (when counted? "\nThe second reading replaces the first. It counts once."))
             (:rebuttal review) "\nThe first reading stands.")
           (seats/diagnosis-text review)
           (when-not counted? "\nThis review was not counted.")))))

(defn- audit-text [audit]
  (when audit
    (let [omitted (seats/omitted-fault-text (get audit :omitted))]
      (str (fill-review-text (:first audit) (:review audit) true)
           (when omitted (str "\n" omitted))
           (when (= :statement (get-in audit [:review :diagnosis :fault]))
             (str "\nBelief in the statement afterwards: " (:typing-after audit)
                  ". This lets a split be asked for, if anything is still owed."))))))

(defn- shown [value]
  (if (nil? value) "missing" value))

(defn- draft-text [mission-id {:keys [proposer name fit assembly parts]}]
  (str (shown proposer) " drafted the division " (pr-str (shown name))
       " using pattern " (shown (get-in fit [0 :pattern 0])) ". Nobody has approved it yet."
       "\nHow the parts go together: " (shown assembly)
       (if (seq parts)
         (apply str
                (for [{:keys [id statement goal needs]} parts]
                  (str "\nPart " (pr-str (shown id)) ": " (shown statement)
                       "\nIt is to deliver: " (if (seq goal) (facts-text mission-id goal) "missing") "."
                       (cond
                         (nil? needs) "\nIts needs are missing."
                         (seq needs) (str "\nIt needs " (names-text needs) ".")))))
         "\nThe parts are missing.")))

(defn- review-text [{:keys [review parts failures]}]
  (let [evidence (:evidence review)
        note (second (:evidence evidence))]
    (str "The judge was " (shown (:judge evidence)) ". The judge's note: " (shown note) "."
         (case (:verdict review)
           :inadequate "\nThe judge found the division as a whole inadequate."
           :adequate ""
           "\nThe judgment of the whole is missing.")
         (apply str
                (for [{:keys [id vote feasibility]} parts]
                  (str (case (:verdict vote)
                         :inadequate (str "\nThe judge found the statement for part " (pr-str id) " inadequate.")
                         :adequate ""
                         (str "\nThe judgment of part " (pr-str id) " is missing."))
                       (case (:value feasibility)
                         :recorded-mismatch (str "\nThe judge said part " (pr-str id) " cannot be done now.")
                         :passing-witness ""
                         (str "\nThe answer about doing part " (pr-str id) " now is missing.")))))
         (cond
           (nil? failures) "\nThe judge's words about the blueprints are missing."
           (seq failures) (str "\nThe judge's words about the blueprints:\n" failures)))))

(defn- added-items-text [before proposal]
  (when (map? before)
    (let [items (sort-by pr-str (split/new-names before proposal))]
      (when (seq items)
        (str "\n" (if (= 1 (count items)) "New item: " "New items: ")
             (str/join ", " (mapv pr-str items))
             ". " (if (= 1 (count items)) "It was" "They were") " not in the mission file.")))))

(defn- accepted-split-text [before {:keys [proposal posteriors]}]
  (str "The division " (pr-str (shown (:name proposal))) " was accepted. "
       "These parts are now open in place of the hole "
       (pr-str (shown (row-id (:parent proposal)))) ".\n"
       (review-text proposal)
       (apply str
              (map-indexed (fn [n part]
                             (str "\nPart " (pr-str (shown (:id part))) ": "
                                  (shown (:statement part)) " Chance of success: "
                                  (shown (nth posteriors n nil)) "."))
                           (:parts proposal)))
       (added-items-text before proposal)))

(defn- limit-sentence [reason]
  (case reason
    :too-many-names "The mission has used its spare items. This draft needs more, so it was refused."
    :ancestor-goal "A part would deliver exactly what a hole above it was to deliver. That is not allowed."
    nil))

(defn- split-refusal [mission-id action reason answer limits]
  (str (when-not (some #{reason} limits)
         (str "The click refused the " (if (= :ask-split (first action)) "draft" "division")
              " because " (if (= :outside-library reason)
                            "the pattern was outside the library for this hole and text"
                            (get reasons reason "the reason is missing")) "."
              (when (seq limits) "\n")))
       (str/join "\n" (keep limit-sentence limits))
       (case (when (vector? answer) (first answer))
         :proposals (apply str (map #(str "\n" (draft-text mission-id %)) (second answer)))
         :review (str "\n" (review-text (second answer)))
         "")))

(defn decline-text [request who words]
  (str (if (str/blank? who) "An unnamed seat" who)
       (case request
         :write " declined to write a pattern"
         :split " saw no division of the hole into parts")
       (if (empty? words) ". No reason was given"
           (str ". In the seat's words: “" words "”"))))

(defn decline-cause [current-hash [_ request hash who words]]
  (str (decline-text request who words)
       (cond
         (nil? current-hash) ". The current text hash is missing"
         (not= hash current-hash) ". This answer was about an earlier text")))

(defn two-writers-text [{:keys [pattern writers]}]
  (str "The saved missions name both " (first writers) " and " (second writers)
       " as the writer of pattern " (first pattern) " at the same revision. "
       "The click refused the library view before asking any seat."))

(defn writer-judged-text [{:keys [writer pattern]}]
  (str writer " wrote pattern " (first pattern) ". The writer cannot judge its fit. "
       "No fit judgment was requested. Another seat may be asked."))

(defn- recorded-limits [before entry limits]
  ;; Older move records still have their before state, but may predate
  ;; the checked proposal shape.
  (let [answer (get entry 3)]
    (or limits (when (and (map? before) (vector? answer)
                          (case (first answer)
                            :proposals (and (vector? (second answer))
                                            (every? split/proposal? (second answer)))
                            :review (split/proposal? (second answer))
                            false))
                 (split/limit-words before entry)))))

(declare return-text)

(defn- skim-answer-text [answer]
  (case answer
    :yes "yes"
    :no "no"
    :cannot-tell "cannot tell"
    "missing"))

(defn- skim-refusal-words [reason]
  (case reason
    :wrong-hash "the text did not match"
    :outside-text "the passage was outside the text"
    :not-independent "the reader and judge were the same seat"
    :missing-receipt "the receipt was missing"
    :already-read "this question had already been answered for this situation"
    :missing-explanation "the reader did not explain what changed"
    "the reason is not understood"))

(defn- skim-failure-text [trail index]
  (let [entry (get trail index)]
    (case (get entry 0)
      (:fill :not-done) (seats/work-failure-text entry)
      :returned (return-text (get entry 1))
      :length-reached (str "A click reached its planned length of " (counted (get entry 1) "move")
                           " without a result.")
      nil)))

(defn skim-text
  "Tell the saved reading. Quote a passage only from the same pinned text."
  [{:keys [key reply refusal before raised failure]} view trail]
  (let [{:keys [answer reader judge passage text-hash words disagreed row]} reply
        text (:text view)
        quote (when (and (string? text) (string? text-hash) (= text-hash (:text-hash view)))
                (seats/passage (.getBytes ^String text StandardCharsets/UTF_8) passage))
        failure-index (if raised (get raised 0) failure)
        reason (when (some? failure-index) (skim-failure-text trail failure-index))]
    (str "Skim question: " (get-in key [1 1]) "\n"
         reader " read the mission. " judge " judged the answer.\n"
         "Saved answer: " (skim-answer-text answer) ".\n"
         (if quote (str "Passage:\n" quote) "The cited passage is unavailable in this record.") "\n"
         "Chance of useful work before the reading: " before "."
         (when reason (str "\nThe reading followed this failure at entry " failure-index ":\n" reason))
         (if disagreed
           (str "\nThe two seats did not agree, so this is saved as 'cannot tell'."
                "\nThe reader answered " (skim-answer-text (:answer disagreed)) ". In the reader's words:\n"
                words "\nIn the judge's words:\n" (:judge-words disagreed))
           (when (seq words) (str "\nIn the reader's words:\n" words)))
         (cond
           refusal (str "\nThis answer was refused (" (skim-refusal-words refusal)
                        "). It changed nothing, and "
                        (if (= :already-read refusal)
                          "the earlier answer stands."
                          "the question may be asked again."))
           (= :cannot-tell answer) "\nIt changed nothing, and it uses up this reading."
           raised (str "\nThe chance of success for " (pr-str row) " rose from "
                       (get raised 1) " to " (get raised 2) ".")
           :else nil))))

;; A part found impossible as it is stated (LifecycleClick Refuted.Note,
;; EntryOn.partRefuted, Refuted.recorded at 6c69a2b116). Page text, the
;; edge: every sentence is read from the saved note, nothing is worked out again.
(def ^:private refuted-reasons
  {:no-standing-split "no standing division was found at the place it named"
   :not-open "it named a part that was not an open part of that division"
   :not-independent "the judge was not named, was the author of the work, or did not use the agreed instrument"
   :not-mismatch "the reading did not say that the work failed to match the statement"
   :used-revision "the judge's note had no revision, or its revision had already been used for this hole"})

(defn- among? [ids id]
  (boolean (some (fn [other] (= id other)) ids)))

(defn- needs-text [needs]
  (if (nil? needs) "no list of needs" (names-text needs)))

(defn- refuted-reading-text [reading]
  (str (if (str/blank? (:judge reading)) "An unnamed judge" (:judge reading))
       " found that the part " (pr-str (shown (:hole-id reading)))
       " cannot be done as it is stated. Judge's note: " (shown (get-in reading [:evidence 1]))
       " (revision " (shown (:artifact-revision reading)) ")."))

(defn- refuted-ended-text [after place]
  (let [entry (get (vec (:splits after)) place)
        division (get-in entry [:proposal :name])]
    (str (if (str/blank? division) "\nA division without a name," (str "\nThe division " (pr-str division)))
         " of the hole " (pr-str (shown (row-id (get-in entry [:proposal :parent]))))
         " ended. Its part names stay used.")))

(defn- refuted-stayed-text [credited id]
  (str "\nThe part " (pr-str id) " stayed. "
       (if (among? credited id) "Its result counts now." "Its result does not count yet.")))

(defn- refuted-lost-text [mission-id [need facts]]
  (str (pr-str need) (when (seq facts) (str " (" (facts-text mission-id facts) ")"))))

(defn- refuted-withdrawn-text [mission-id reopened [row lost]]
  (str "\nThe result for the hole " (pr-str (row-id row)) " was withdrawn."
       (when (seq lost)
         (str " The needs it lost, with what is now missing: " (str/join "; " (mapv (fn [item] (refuted-lost-text mission-id item)) lost)) "."))
       (if (among? reopened (row-id row)) " The hole stays, open again." " The hole left.")))

(defn- refuted-discharged-text [mission-id [row need facts]]
  (str "\nThe hole " (pr-str (row-id row)) " no longer needs " (pr-str need)
       ": what that was to deliver is held otherwise"
       (when (seq facts) (str " (" (facts-text mission-id facts) ")")) "."))

(defn- refuted-redirected-text [[id old new]]
  (str "\nThe hole " (pr-str id) " needed " (needs-text old) ". It now needs " (needs-text new) "."))

(defn- refused-reading-text [{:keys [reading reason]}]
  (str (refuted-reading-text reading)
       "\nThe click refused this reading, because " (get refuted-reasons reason "the reason is not understood") "."
       "\nNo row changed. The reading is kept, and its revision cannot be used again."))

(defn- accepted-reading-text [before after {:keys [reading parent stayed removed withdrawn ended discharged redirected reopened credited]}]
  (let [mission-id (get-in before [:mission :entry :id])]
    (str (refuted-reading-text reading)
         (apply str (mapv (fn [place] (refuted-ended-text after place)) ended))
         "\nThe hole " (pr-str parent) " came back without a statement."
         (apply str (mapv (fn [id] (refuted-stayed-text credited id)) stayed))
         (apply str (mapv (fn [id] (str "\nThe part " (pr-str id) " left.")) removed))
         (apply str (mapv (fn [item] (refuted-withdrawn-text mission-id reopened item)) withdrawn))
         (apply str (mapv (fn [item] (refuted-discharged-text mission-id item)) discharged))
         (apply str (mapv refuted-redirected-text redirected))
         "\nThis counts as one failed attempt.")))

(defn part-refuted-text
  "Tell a saved [:part-refuted note]. A refused reading has a reason and no parent."
  [before after note]
  {:pre [(map? note)]}
  (if (some? (:reason note))
    (refused-reading-text note)
    (accepted-reading-text before after note)))

(defn- fit-verdict-text [pattern verdict]
  (str "Pattern " (get pattern 0)
       (case verdict
         :fits " was judged to fit."
         :does-not " was judged not to fit."
         :could-not-say " — the judge could not say whether it fits."
         (str " received " (pr-str verdict) "."))))

(defn- entry-text-with-limits
  [before after [tag value verdict answer posterior assumptions words :as entry] limits]
  (case tag
    :part-refuted (part-refuted-text before after value)
    :fitted (str (fit-verdict-text (get value :pattern) verdict)
                 (judgment-text true (:judgment value))
                 (comparison-text after value verdict (get entry 3)))
    :none-fits (str "The fitter found no pattern that fits. The tension: " (:tension value))
    :typing (str (typing-text (get-in before [:mission :entry :id]) value verdict answer posterior assumptions)
                 (judge-reason words))
    :not-done (report-text value (:posterior value))
    :operator-answer (seats/operator-answer-text entry)
    :skim (skim-text value nil (:trail before))
    :no-answer (str (decline-text (:request value) (:who value) (:words value)) ".")
    :fill (str (audit-text words) (when words "\n") "The work was judged " (if (= :passing-witness (:value verdict))
                                        "to match the statement, and the hole is filled."
                                        "not to match the statement, so the hole is still unfilled.")
               " Belief that this work can be done: now " posterior "."
               (when (= :passing-witness (:value verdict))
                 (pending-text after (:hole-id verdict) assumptions)))
    :proposals (if (seq answer)
                 (str/join "\n" (map (partial draft-text (get-in before [:mission :entry :id])) answer))
                 "The drafts are missing.")
    :rejected (let [pattern (when (vector? answer) (get-in answer [1 :pattern 0]))]
                (cond
                  (= :copy verdict)
                  (str "The click refused the answer because the four parts of "
                       (str/join ", " (map (comp first :pattern) (second answer)))
                       " equalled those of a pattern already in the library. It was not put in.")
                  (= :writer-judged verdict)
                  (str "The judge of the fit, " (get-in answer [1 :judge]) ", wrote pattern " pattern
                       ", so its judgment does not count. "
                       "Another seat may be asked."
                       (judge-reason (get-in answer [1 :judgment :words])))
                  (#{:ask-split :split-by} (first value))
                  (split-refusal (get-in before [:mission :entry :id]) value verdict answer
                                 (recorded-limits before entry limits))
                  (and (= :attempt-fill (first value)) (= :nothing answer))
                  "No answer was given for this attempt."
                  (and (vector? answer) (= :not-done (first answer)))
                  (str "The click refused the worker's report: " (get reasons verdict (pr-str verdict)) ".\n"
                       (report-text (second answer) (get-in (row-for after (second value)) [:belief])))
                  :else
                  (str (when pattern (str "Pattern " pattern ". "))
                       "The click refused the answer because "
                       (if-let [difference (when (= :invalid-fill verdict)
                                             (assumption-error before value answer))]
                         (str "the judge's answer did not fit the work: " difference)
                         (str (get reasons verdict (pr-str verdict)) "."))
                       (when (and (= :invalid-fit-judge verdict) (vector? answer) (= :fit (first answer)))
                         (judgment-text false (get-in answer [1 :judgment])))
                       (when (and (vector? answer) (= :fill (first answer)))
                         (fill-review-text (get answer 2) (get answer 4) false))
                       (when (and (vector? answer) (= :typing (first answer)))
                         (judge-reason (get answer 8))))))
    (:conditions :written :returned :length-reached) "No result is recorded."
    (seats/unknown-history-text tag)))

(defn entry-text
  ([before after entry] (entry-text-with-limits before after entry nil))
  ([before after entry limits] (entry-text-with-limits before after entry limits)))

(defn- appended-items [before after]
  (let [items (if (vector? after) after (vec after))]
    (mapv (fn [index] (get items index)) (range (count before) (count items)))))

;; SplitEntry.active at 6c69a2b116: an accepted division a note has ended
;; is history. An entry ended by this move is not restored (endedRestored);
;; its parent's return is told by the move's [:part-refuted note].
(defn- ended-at? [saved place]
  (true? (get (get (vec (:splits saved)) place) :ended)))

(defn- not-ended-splits [before after]
  (let [entries (vec (:splits before)) i 0]
    ^{:decreases (-' (count entries) i)}
    (loop [i i kept []]
      (if (= i (count entries))
        kept
        (recur (inc' i) (if (or (ended-at? before i) (ended-at? after i)) kept (conj kept (get entries i))))))))

(defn split-results
  "LifecycleClick.reviewReply and restoreCompleted at 6eb3288f90.
   An accepted review appends a split alone. A refusal is told by its
   trail entry. A returning parent is visible in the two row tables."
  [{:keys [action before after]}]
  (case (when (vector? action) (first action))
    :split-by (let [added (appended-items (:splits before) (:splits after))]
                (cond
                  (some :accepted added) (map (partial accepted-split-text before) (filter :accepted added))
                  (= (count (:trail before)) (count (:trail after))) ["The result of the review is missing."]))
    :attempt-fill
    (for [{:keys [accepted proposal]} (not-ended-splits before after)
          :let [id (row-id (:parent proposal))
                parent (row-for after id)]
          :when (and accepted (nil? (row-for before id)) parent)]
      (str "The hole " (pr-str id)
           (case (get-in parent [:hole :typing :kind])
             :filled " is done through its parts."
             (:typed :untyped) " itself is open again."
             " is back, but its state is missing.")))
    nil))

(defn tie-text [layer tied]
  (when (seq tied)
    (let [label (fn [action]
                  (if (and (vector? action) (= :type-hole (first action)))
                    (first (nth action 2))
                    (action-text action)))]
      (str "The " layer " choice was tied, taken in listed order: "
           (str/join ", " (map label tied)) "."))))

(defn branch-text [branches]
  (cond
    (not (vector? branches)) "branches could not be determined"
    (empty? branches) "on no local branch"
    :else (str (if (= 1 (count branches)) "on branch " "on branches ")
               (str/join ", " branches))))

(defn- location-text [{:keys [branches changed merged closed-set]}]
  (str "The work is " (branch-text branches) ". "
       (if (vector? changed)
         (str (counted (count changed) "file") " changed.")
         "The number of files changed could not be determined.")
       " " (case merged
             true "Already merged at the time of the check."
             false "Not merged at the time of the check."
             "Whether it was merged could not be determined.")
       (when (and (vector? closed-set) (seq closed-set))
         (str "\nThis work changes the War Machine's own code: " (str/join ", " closed-set) "."))
       (when (map? closed-set)
         "\nWhether this work changes the War Machine's own code could not be determined.")))

(defn- passing-work? [record]
  ;; The reply holds the first reading. A reviewed result is counted
  ;; from the saved fill, never from that first reading.
  (if (get-in record [:verdict 4])
    (let [entry (get-in record [:after :trail (count (get-in record [:before :trail]))])]
      (and (= :fill (first entry)) (= :passing-witness (get-in entry [2 :value]))))
    (= :passing-witness (get-in record [:verdict 2 :value]))))

(defn- delivery-text [moves]
  (let [artifacts (for [{:keys [artifact record saved?]} moves
                        :when (and saved? (passing-work? record))]
                    artifact)
        unmerged (map :branches (filter (comp false? :merged) artifacts))]
    (str (if (seq unmerged)
           (str "The mission is delivered " (str/join " and " (distinct (map branch-text unmerged)))
                ", not merged.")
           "The mission is delivered.")
         (when (some (comp map? :merged) artifacts)
           " Whether all its work is merged could not be determined.")
         " No hole in it needs more work.")))

(defn pattern-text
  "What the writer did, when the click took its answer. A pattern the click
   rejected was not put into the library: that move is told by its own entry."
  [taken {:keys [pattern-file record answer]}]
  (when (and pattern-file (= :written (first taken)))
    (str (get-in record [:writer :agent-id]) " wrote pattern "
         (get-in answer [1 0 :pattern :pattern 0]) " in " pattern-file
         ". Nobody has judged it yet.")))

(defn- missing-jobs [mark]
  ;; LifecycleCostLearning.Measurement: an empty list means no ids were
  ;; supplied. It never means that everything was measured.
  (let [jobs (if (= :unknown (first mark)) (second mark) (get mark 2))]
    (if (empty? jobs) "a job (no job was named)" (str/join ", " jobs))))

(defn step-cost-text [receipt exchanges]
  (when receipt
    (let [mark (:mark receipt)
          tokens (if (= :stop (:kind receipt)) 0 (:tokens (meter/counted exchanges)))]
      (case (first mark)
        :whole (str "This step cost " tokens " tokens (" (name (second mark)) ").")
        :incomplete (str tokens " tokens were counted; the cost of " (missing-jobs mark)
                         " could not be measured. The step was partly measured.")
        :unknown (str "The cost of " (missing-jobs mark) " could not be measured.")
        nil))))

(defn unmeasured-text [mark action]
  (str (if (= :split-by (get action 0)) "The review" "The work")
       " was saved. The click stopped because the cost of "
       (missing-jobs mark) " could not be measured."
       (when (= :incomplete (get mark 0)) " The step was partly measured.")))

(defn unlevelled-review-text [saved]
  (when (map? saved)
    (let [n (split/unlevelled-reviews saved)]
      (when (pos? n)
        (str (counted n "saved review") (if (= 1 n) " has" " have") " no cost level.")))))

(defn- move-receipts
  "The receipts of the first N recorded moves, in move order (TraceOn.receiptsAt)."
  [moves n]
  {:pre [(vector? moves) (integer? n) (<= 0 n)]}
  (let [limit (min n (count moves))
        i 0]
    ^{:decreases (-' limit i)}
    (loop [i i found []]
      (if (= i limit)
        found
        (let [receipt (get (get (get moves i) :record) :receipt)]
          (recur (inc' i) (if (some? receipt) (conj found receipt) found)))))))

(defn- column-total [column]
  {:pre [(map? column)]}
  (+' (get column :low) (get column :medium) (get column :high) (get column :over-budget)))

(defn- measurements
  "LifecycleCostLearning.countsAfter and seedTotal: a column holds the seed's
   strength plus one for each whole reading of its kind."
  [counts kind]
  {:pre [(map? counts)]}
  (-' (column-total (get counts kind)) (column-total (get (get (cost/initial-costs) :counts) kind))))

(defn- expected-cost-text [counts kind]
  (let [forecast (cost/cost-forecast counts kind)
        n (measurements counts kind)]
    (str "low " (steps/number-text (get forecast :low))
         ", medium " (steps/number-text (get forecast :medium))
         ", high " (steps/number-text (get forecast :high))
         ", over budget " (steps/number-text (get forecast :over-budget)) ", from " (counted n "measurement"))))

(defn choice-cost-text
  "LifecycleCostLearning.usedForChoice and WholeClick.costAt. START is
   costs-before.edn; the table in force at move N carries the receipts of the
   moves before it. Nil for a click without a starting table."
  [start moves n]
  {:pre []}
  (when (some? start)
    (let [items (vec moves)
          record (get (get items (dec n)) :record)
          kind (cost/cost-kind (get record :action))
          table (cost/carry-costs start (move-receipts items (dec n)))]
      (cond
        (= :refused (get table :status))
        "The cost table in force at this choice could not be read."
        (= :attempt-fill kind)
        (str "The choice between attempting and stopping read these expected costs. Of an attempt: "
             (expected-cost-text (get table :counts) :attempt-fill) ". Of stopping: "
             (expected-cost-text (get table :counts) :stop) ".")
        (nil? (get record :receipt)) "The cost receipt of this move is missing."
        (and (some? kind) (not (cost/used-for-choice? kind))
             (= :whole (get (get (get record :receipt) :mark) 0)))
        "Measured; no choice reads it yet."
        :else nil))))

(defn- not-better? [reasons]
  {:pre []}
  (boolean (some (fn [pair] (boolean (some (fn [cause] (= :not-better cause)) (get pair 1)))) reasons)))

(defn return-cost-text
  "LifecycleClick.beats and liveWins: a return for :not-better compared an
   attempt with stopping on both cost columns of the table in force after
   every recorded move (WholeClick.costAt). Nil otherwise."
  [ending moves]
  {:pre []}
  (let [start (get ending :costs-before)
        items (vec moves)
        table (when (and (some? start) (= :returned (or (get ending :ended) (get ending :kind)))
                         (not-better? (get ending :reasons)))
                (cost/carry-costs start (move-receipts items (count items))))]
    (cond
      (nil? table) nil
      (= :refused (get table :status)) "The cost table in force at the return could not be read."
      :else (str "The choice to stop rather than attempt again read these expected costs. Of an attempt: "
                 (expected-cost-text (get table :counts) :attempt-fill) ". Of stopping: "
                 (expected-cost-text (get table :counts) :stop) "."))))

(def ^:private upper-cells
  "learned-preferences upper-weights order (CTauClassPreference.EndingClass)."
  ["focused" "related" "unrelated" "stop the line" "not yet evaluated"])

(def ^:private lower-cells
  "learned-preferences lower-weights order: verdict, then cost."
  ["a pass at low cost" "a pass at medium cost" "a pass at high cost" "a pass at over-budget cost"
   "a mismatch at low cost" "a mismatch at medium cost" "a mismatch at high cost" "a mismatch at over-budget cost"
   "no result at low cost" "no result at medium cost" "no result at high cost" "no result at over-budget cost"])

(defn- returned-ending?
  "WholeClick.TraceOn.learnWait: a return reads its wait, also one whose
   receipt is absent. An ending without the key was written before waits were."
  [ending]
  (and (= :returned (or (get ending :ended) (get ending :kind))) (contains? ending :wait)))

(defn- move-event [move]
  {:pre [(map? move)]}
  (let [record (get move :record)]
    [:move (get record :receipt) (cost/cost-kind (get record :action)) (whole/outcome record)]))

(defn- preference-events
  "WholeClick.preferenceAt and replayPreferences: the moves, then a return's
   wait, then the close, as events for learned-preferences/carry."
  [moves ending]
  {:pre [(vector? moves) (map? ending)]}
  (let [close (get ending :close-record)
        steps (mapv move-event moves)
        waited (if (returned-ending? ending) (conj steps [:move (get ending :wait) :stop nil]) steps)]
    (if (map? close) (conj waited [:close (get close :id) (get close :class)]) waited)))

(defn- class-words [class]
  (str "“" (str/replace (name class) "-" " ") "”"))

(defn- no-class-reason
  "WholeClick.TraceOn.endingClass: partial progress, a missing pattern and no
   pick supply no class."
  [ending]
  (case (or (get ending :ended) (get ending :kind))
    :unmeasured "the click was cut by an unmeasured cost before the mission was delivered"
    :returned "the mission came back after some progress"
    :length-reached "the click reached its length after some progress, or with work left that can still be used"
    :missing-pattern "a full pattern was missing"
    "this ending gives no class"))

(defn- class-line [ending before after]
  (let [close (get ending :close-record)
        class (get close :class)
        read? (< (count (get-in before [:upper :history])) (count (get-in after [:upper :history])))]
    (cond
      (not (map? close)) "Layer 1: the class is missing from the record."
      (nil? class) (str "Layer 1: no class, because " (no-class-reason ending) ".")
      (not read?) (str "Layer 1: the class " (class-words class) " had already been read, so nothing was learned.")
      (= :stop-the-line class) (str "Layer 1: the class " (class-words class) ". It is read, but moves no weight.")
      :else (str "Layer 1: the class " (class-words class) "."))))

(defn- entry-for [history start id]
  {:pre [(vector? history) (integer? start)]}
  (let [i start]
    ^{:decreases (-' (count history) i)}
    (loop [i i]
      (cond
        (<= (count history) i) nil
        (= id (get (get history i) :id)) (get history i)
        :else (recur (inc' i))))))

(defn- result-words [verdict]
  (case verdict
    :passing-witness "a pass"
    :recorded-mismatch "a recorded mismatch"
    "no result"))

(defn- reading-line [label verdict receipt entry]
  (let [level (get (get entry :outcome) 1)]
    (str label ": " (result-words verdict)
         (cond
           (nil? receipt) "; its cost receipt is missing, so nothing was learned."
           (some? entry) (str " at " (str/replace (name level) "-" " ") " cost. "
                              (if (get entry :guarded)
                                "Read, but moves no weight."
                                "It moves the weight of that cell."))
           (not= :whole (get (get receipt :mark) 0)) "; its cost was not measured, so nothing was learned."
           :else "; this reading had already been read, so nothing was learned."))))

(defn- reading-lines [moves ending before after]
  {:pre [(vector? moves)]}
  (let [history (get-in after [:lower :history])
        start (count (get-in before [:lower :history]))
        i 0]
    ^{:decreases (-' (count moves) i)}
    (loop [i i lines []]
      (if (= i (count moves))
        (let [wait (get ending :wait)
              all (if (returned-ending? ending)
                    (conj lines (reading-line "The wait before the return" nil wait (entry-for history start (get wait :id))))
                    lines)]
          (if (empty? all) ["Layer 3: no attempt was read."] all))
        (let [record (get (get moves i) :record)
              receipt (get record :receipt)]
          (recur (inc' i)
                 (if (= :attempt-fill (cost/cost-kind (get record :action)))
                   (conj lines (reading-line (str "Layer 3, the attempt at move " (inc' i)) (whole/outcome record)
                                             receipt (entry-for history start (get receipt :id))))
                   lines)))))))

(defn- moved-cells [labels old-drift new-drift old-mass new-mass]
  {:pre [(vector? labels)]}
  (let [i 0]
    ^{:decreases (-' (count labels) i)}
    (loop [i i found []]
      (if (= i (count labels))
        found
        (recur (inc' i) (if (= (get old-drift i) (get new-drift i))
                          found
                          (conj found (str (get labels i) " " (steps/number-text (get old-mass i))
                                           " to " (steps/number-text (get new-mass i))))))))))

(defn- change-words [change]
  (if (neg? change) (str "down by " (steps/number-text (-' change))) (str "up by " (steps/number-text change))))

(defn drift-cells
  "The cells of LAYER (:upper or :lower) whose learned-preferences/drift
   change is not zero, with the change."
  [layer changes]
  {:pre [(vector? changes)]}
  (let [labels (if (= :upper layer) upper-cells lower-cells)
        limit (min (count labels) (count changes))
        i 0]
    ^{:decreases (-' limit i)}
    (loop [i i found []]
      (if (= i limit)
        found
        (recur (inc' i) (if (zero? (get changes i))
                          found
                          (conj found (str (get labels i) " " (change-words (get changes i))))))))))

(defn tables-after
  "WholeClick.costAt and preferenceAt past the last move: the cost table and
   preference book as this click left them, from its own starting tables, its
   moves, a return's wait and its close. Nil when it holds no starting tables."
  [ending moves]
  {:pre []}
  (let [costs (get ending :costs-before)
        book (get ending :preferences-before)
        items (vec moves)
        receipts (move-receipts items (count items))
        wait (when (returned-ending? ending) (get ending :wait))]
    (when (and (some? costs) (some? book))
      {:costs (cost/carry-costs costs (if (some? wait) (conj receipts wait) receipts))
       :preferences (preferences/carry book (preference-events items ending))})))

(defn- weights-moved-text [before after]
  (let [earlier (preferences/drift before)
        later (preferences/drift after)
        upper (moved-cells upper-cells (get earlier :upper) (get later :upper)
                           (preferences/upper-preference before) (preferences/upper-preference after))
        lower (moved-cells lower-cells (get earlier :lower) (get later :lower)
                           (preferences/lower-preference before) (preferences/lower-preference after))]
    (str (if (empty? upper) "No layer 1 weight moved."
             (str "Layer 1 weights that moved, old to new: " (str/join "; " upper) "."))
         "\n"
         (if (empty? lower) "No layer 3 weight moved."
             (str "Layer 3 weights that moved, old to new: " (str/join "; " lower) "."))
         (when (or (seq upper) (seq lower))
           "\nA layer's weights always add to 1, so when one goes up the others go down."))))

(defn taught-text
  "What this click taught, from preferences-before.edn, each move's receipt,
   a return's wait and close.edn, carried by learned-preferences/carry as
   WholeClick.preferenceAt does. Nil for a click without a starting book, and
   for one with no move, wait or close (a reading or naming turn teaches neither table)."
  [ending moves]
  {:pre []}
  (let [before (get ending :preferences-before)
        items (vec moves)
        worked? (or (seq items) (map? (get ending :close-record)) (returned-ending? ending))
        after (when (and (some? before) worked?) (preferences/carry before (preference-events items ending)))]
    (cond
      (nil? after) nil
      (= :refused (get after :status))
      (str "What this click taught could not be worked out: the preference book refused its readings ("
           (name (get after :reason)) ").")
      :else (str "What this click taught:\n" (class-line ending before after) "\n"
                 (str/join "\n" (reading-lines items ending before after)) "\n"
                 (weights-moved-text before after)))))

(defn fuel-choice-text
  "Read a move or terminal comparison and any recorded withdrawal as words."
  [{:keys [comparison withdrawal convention] :as choice} fuel]
  {:pre [(or (nil? choice) (map? choice))]}
  (when comparison
    (str/join "\n"
              (into (fuel-page/decision-lines comparison fuel nil)
                    (when withdrawal (fuel-page/withdrawal-lines withdrawal convention nil))))))

(defn- coverage-text [coverage after entry verdict]
  (case coverage
    :full "\nNothing the hole still owes is left out."
    :part (str "\nIt covers part of what the hole owed."
               (when (= :fitted (get entry 0)) (comparison-text after (get entry 1) verdict (get entry 3))))
    :nothing (str "\nIt covers none of what the hole owed."
                  (when (and (= :fits verdict) (= :fitted (get entry 0)))
                    (comparison-text after (get entry 1) verdict (get entry 3))))
    nil))

(defn- reported-judgment-text [after judgment]
  (let [found (get (get after :trail) (get judgment :place))
        entry (when (and (= :fitted (get found 0))
                         (= (get judgment :pattern) (get-in found [1 :pattern])))
                found)
        original (get-in entry [1 :judgment])
        said (get judgment :said)
        verdict (get judgment :verdict)
        answers (assoc (assoc (if (map? original) original {}) :said said) :words (get judgment :words))
        disagreed (get (lifecycle/read-fit-reply answers) 1)]
    (str (fit-verdict-text (get judgment :pattern) verdict)
         " Judge: " (get judgment :judge) "."
         (when (and (not= said verdict) (not disagreed))
           (str " The judge "
                (case said
                  :fits "said it fits."
                  :does-not "said it does not fit."
                  :could-not-say "could not say whether it fits."
                  "gave no word.")))
         (judgment-text (= :does-not verdict) answers)
         (coverage-text (get judgment :coverage) after entry verdict))))

(defn- report-covers-entry? [report entry place]
  (and (some? report) (not= :refused (get report :status))
       (case (get entry 0)
         :fitted (some (fn [judgment]
                         (and (= place (get judgment :place))
                              (= (get-in entry [1 :pattern]) (get judgment :pattern))))
                       (get report :judged))
         :none-fits (let [note (get entry 1)
                         answer (get report :answer)]
                     (and (some? answer) (= (get report :row) (get note :row))
                          (= (get report :text-hash) (get note :text-hash))
                          (= (get answer :fitter) (get note :fitter))
                          (= (get answer :tension) (get note :tension))))
         false)))

(defn- offers-text [report after missing?]
  (cond
    missing? "The pattern offers file for this fit request was not written."
    (nil? report) nil
    (= :refused (get report :status))
    (str "The pattern offers record could not be read: " (pr-str (get report :reason)) ".")
    :else
    (let [judged (get report :judged)
          unanswered (count (get report :not-judged))
          current (get report :in-use)
          answer (get report :answer)]
      (str "This fit request offered " (counted (count (get report :offered)) "pattern") "."
           (when current (str "\nThe row's current statement came from pattern " (get current 0) "."))
           (when (seq judged)
             (str "\n" (str/join "\n" (mapv (fn [j] (reported-judgment-text after j)) judged))))
           (when (pos? unanswered)
             (str "\n" (counted unanswered "offered pattern")
                  (if (= 1 unanswered) " was" " were")
                  " not judged. That says nothing against any of them."))
           (when answer
             (str "\nThe fitter found no pattern that fits. This answers the whole request. The tension: "
                  (get answer :tension)))))))

(defn- move-text [n {:keys [record artifact history saved? pattern seats offers missing-offers?]} view choice fuel]
  (let [before (get-in record [:before :trail])
        entries (appended-items before (get-in record [:after :trail]))
        indexed (keep-indexed (fn [i entry]
                                (when-not (report-covers-entry? offers entry (+' (count before) i))
                                  entry))
                              entries)
        reporting (offers-text offers (get record :after) missing-offers?)]
    (str "Move " n ": " (action-text (:action record)) "."
         (history-text history) "\n"
         (str/join "\n" (concat (for [entry indexed]
                                    (cond
                                      (and pattern (= :written (first entry))) pattern
                                      (= :skim (first entry)) (skim-text (second entry) view (get-in record [:before :trail]))
                                      :else (entry-text (:before record) (:after record) entry (:limit-words record))))
                                 (split-results record)
                                 (newly-settled-text (:before record) (:after record))))
         (when-let [tie (tie-text "plan" (:plan-ties record))] (str "\n" tie))
         (when-let [tie (tie-text "hole" (:hole-ties record))] (str "\n" tie))
         (when artifact
           (str "\nCommit judged: " (:commit artifact) " in " (:repo artifact) ".\n"
                (location-text artifact)))
         (when-let [cost (step-cost-text (:receipt record) seats)] (str "\n" cost))
         (when choice (str "\n" choice))
         (when-let [search (fuel-choice-text record fuel)] (str "\n" search))
         (when-not saved? "\nThis result is not recorded as saved.")
         (when reporting (str "\n\n" reporting)))))

(defn- earlier-results [before]
  (remove #(#{:conditions :returned :operator-answer :length-reached :skim} (first %)) (:trail before)))

;; Display only. The saved list keeps the file's words with their markers.
(defn- one-line [words]
  (-> words
      (str/replace #"^\s*(?:[-*+]|\d+[.)])\s+(?:\[[ xX]\]\s+)?" "")
      (str/replace #"\s*\R\s*" " ")))

(defn- list-text [{:keys [lister judge conditions]}]
  (let [open (remove :ticked conditions)
        n (count open)
        marked (- (count conditions) n)]
    (str "This mission starts from a list of " (counted (count conditions) "condition")
         " quoted from its file by " lister " and judged by " judge ". "
         n (if (= n 1) " is" " are") " still to be met."
         (when (pos? marked)
           (str " The file marks " marked " as done; nobody has checked that."))
         (apply str (map-indexed (fn [i {:keys [words]}]
                                   (str "\n" (inc i) ". " (one-line words)))
                                 open)))))

(def ^:private list-reasons
  {:wrong-text "it was made for a different version of the file"
   :unnamed-lister "the seat that listed the conditions was not named"
   :unnamed-judge "the judge was not named"
   :same-seat "the same seat listed and judged the conditions"
   :duplicate-fact "two conditions name the same fact"
   :no-open-condition "no condition is still open"})

(defn- list-opening [ending before]
  (let [{:keys [kind left-out]} (:conditions ending)
        issue (:list-issue ending)]
    (cond
      (= :still-left-out kind)
      (str "Two seats were asked, but no list was settled. The judge said the list left out:\n"
           (str/join "\n" (map #(str "“" % "”") left-out))
           "\nThe mission starts as one thing to deliver, the whole of the mission.")

      (:role ending)
      (str "The question about the list of conditions failed in round " (:round ending)
           ". The " (if (= :lister (:role ending)) "lister" "judge")
           " gave no usable answer. Nothing was saved.")

      (contains? ending :list-issue)
      (if (nil? issue)
        (let [trail (vec (:trail before))
              entry (get trail (lifecycle/preamble-size trail))]
          (when (= :conditions (first entry)) (list-text (second entry))))
        (if-let [reason (list-reasons issue)]
          (str "The list of conditions given for this mission was not used: " reason
               ". It starts as one thing to deliver, the whole of the mission.")
          ;; :no-list is also the issue of a saved mission given no list.
          (when (and (= :no-list issue) before (empty? (:trail before)))
            (str "No list of this mission's conditions was supplied, "
                 "so it runs as one thing to deliver, the whole of the mission.")))))))

(defn return-text
  ([reasons] (return-text reasons nil))
  ([reasons current-hash]
   (let [cause (fn [reason]
                (case reason
                  :no-judged-list (str "a pattern was refused for leaving something out, and a split "
                                       "needs a current judged list of conditions, which there is not")
                  :operator "it needs you"
                  :not-better "another attempt is judged not better than stopping"
                  :nothing-to-ask "there is nothing to ask about it"
                  (if (= :no-answer (first reason))
                    (decline-cause current-hash reason)
                    (str "it waits for the hole " (pr-str (second reason))))))]
    (str "The click returned the mission to you."
         (apply str (for [[id causes] reasons]
                      (str "\nThe hole " (pr-str id) ": " (str/join "; " (map cause causes)) ".")))))))

(defn- unattempted-text
  "claude-67, 21:25 UTC 2026-12-31. A click that spends its moves on a new
   pattern says that no work was attempted on that hole."
  [moves]
  (let [actions (map (comp :action :record) moves)
        attempted (set (keep (fn [[kind id]] (when (= :attempt-fill kind) id)) actions))
        after (get-in (last moves) [:record :after])
        written (distinct (mapcat (fn [{:keys [record]}]
                                    (for [entry (appended-items (get-in record [:before :trail])
                                                   (get-in record [:after :trail]))
                                          :when (= :written (first entry))]
                                      (second (:action record))))
                                  moves))]
    (apply str
           (for [id written
                 :when (not (attempted id))
                 :let [row (some #(when (= id (get-in % [:hole :id])) %)
                                 (get-in after [:mission :rows]))]]
             (str "\nA pattern was written for the hole " (pr-str id) " in this click. "
                  (if (= :typed (get-in row [:hole :typing :kind]))
                    "The hole has an accepted statement, but its work is still pending: no attempt was made."
                    "The hole has no accepted statement yet, and no attempt at its work was made."))))))

(defn- left-item-text [item]
  (let [row (pr-str (get item 1))
        name (get item 3)]
    (case (first item)
      :written (str "The pattern " (pr-str (first name)) " was written for the hole " row " and has not been tried.")
      :fitted (str "The fit of " (pr-str (first name)) " for the hole " row " was judged and the hole has not yet been typed with it.")
      :draft (str "The division " (pr-str name) " of the hole " row " has not been reviewed.")
      "")))

(defn- draft-left? [item]
  (= :draft (first item)))

(defn listed? [items item]
  (boolean (some (fn [other] (= item other)) items)))

(defn- free-length? [entry]
  (and (seq (get entry 4)) (false? (get entry 2)) (false? (get entry 3))
       (false? (get entry 5))))

(defn waiting-drafts-text [{:keys [pending-drafts length-entry]}]
  (let [told (if (free-length? length-entry)
               (filterv draft-left? (get length-entry 4))
               [])
        waiting (filterv (fn [item] (not (listed? told item))) pending-drafts)]
    (when (seq waiting)
      (str/join "\n" (mapv left-item-text waiting)))))

(defn length-ending-text
  "Tell the saved length entry. An older ending has no entry."
  [ending]
  (let [entry (:length-entry ending)
        left (get entry 4)
        previous (get entry 5)]
    (cond
      (not (contains? ending :length-entry)) nil
      (nil? entry) "\nThis ending was not saved."
      (or (get entry 2) (get entry 3)) "\nThis ending does not count as a failure of the mission."
      (free-length? entry)
      (str "\nThis ending does not count as a failure this once. The one free ending is a provisional rule.\n"
           (str/join "\n" (mapv left-item-text left)))
      :else (str "\nThis ending counts as one failed click of this mission."
                 (when (and previous (seq left)) " The one free ending was already used.")))))

(defn preference-refusal-text [reason saved]
  (str "The click stopped because the preference book was refused ("
       (if (keyword? reason) (name reason) (pr-str reason)) ")."
       (when saved " The mission was saved.")))

(defn skim-ending-text [{:keys [kind mission seat refusal reason file unknown-jobs]}]
  (case kind
    :unmeasured (str "The reading of " mission " was saved. The click stopped before choosing because "
                     "the cost of " (if (seq unknown-jobs) (str/join ", " unknown-jobs) "the reading")
                     " could not be measured.")
    :no-verdict (str "The click stopped before choosing. " seat " gave no usable answer about "
                     mission " (" (if (keyword? refusal) (str/replace (name refusal) "-" " ") (pr-str refusal)) ").")
    :refused (case refusal
               :invalid-skim-check "The click stopped before choosing because the saved reading record did not pass its check."
               :skim-save (str "The reading of " mission " could not be applied [" reason "].")
               (str "The click stopped before choosing [" (or refusal reason) "]."
                    (when file (str " The save " file " was refused."))))
    (str "The click stopped before choosing [" (or reason refusal kind) "].")))

(defn- naming-details [{:keys [proposal record]}]
  (when proposal
    (let [proposer (get-in record [:proposer :agent-id])
          judge (get-in record [:judge :agent-id])]
      (str (when (= :none-stated (first proposal))
             (str " " proposer " said “" (or (:none record) "missing") "”."))
           (when (contains? #{:propose :repeat-name} (first proposal))
             (str " " proposer " cited “" (or (:proposer-words record) "missing") "”."))
           (when judge (str " " judge " said “" (or (:judge-words record) "missing") "”."))))))

(defn naming-text
  "Tell the recorded result of a naming turn, or the frame's reason for stopping."
  [{:keys [kind why benefit seat refusal file unknown-jobs naming]}]
  (let [proposal (:proposal naming)
        answer (second proposal)
        previous (:previous-name naming)
        line (cond
               (= :no-verdict kind)
               (str seat " gave no usable answer to the naming question [" refusal
                    "]. No naming turn was saved.")
               (= :refused kind)
               (str "The naming turn stopped [" refusal "]."
                    (when file (str " The save " file " was refused.")))
               (some? benefit)
               (str "The benefit “" benefit "” proposed by " (:proposer answer)
                    " and judged by " (:judge answer)
                    " was accepted, and work on the mission starts with a later click.")
               (= :not-stated why)
               (str "The judge did not find “" (:benefit answer) "” stated in the mission.")
               (= :repeat-name why)
               (str "The name “" (:benefit answer) "” was refused before on this text.")
               (and (= :fault why) (nil? proposal)) "The naming reply could not be used."
               (= :fault why) "The naming reply failed the click's own checks."
               (= :none-stated (first proposal))
               "The text states no benefit, so the mission goes back to the operator with the question “what is this mission for?”"
               :else "The naming record is missing.")]
    (str line
         (naming-details naming)
         (when (and (= :naming kind) previous)
           (str " The earlier saved name “" previous "” was cleared."))
         (when (seq unknown-jobs)
           (str " The cost of " (str/join ", " unknown-jobs) " could not be measured.")))))

(defn- refused-fault-text
  "P-A9-45 refuses a first reading whose fault cannot be read, whole."
  [{:keys [judge-report fault-judge fault-reason]}]
  (str "The judge " (shown fault-judge) " answered " (pr-str (shown (:value judge-report)))
       " with the note " (shown (:receipt judge-report))
       " and reported a fault in a form that cannot be read: " (pr-str (:fault judge-report))
       " (" (if (keyword? fault-reason) (str/replace (name fault-reason) "-" " ") (pr-str fault-reason)) ")."
       " The reading was not counted."))

(defn- occasion-refusal-text [{:keys [occasion-stage reason saved place]}]
  (str (case occasion-stage
         :read "The click could not read this mission's occasion file"
         :recovery "The click could not recover this mission's occasions"
         :answers "The click could not read the operator's answers for this mission's occasions"
         :boundary "The occasion boundary refused this save"
         :after-move "The recorder could not read this saved move for its occasions"
         :write "The click could not write this mission's occasion file"
         "The occasion record was refused")
       " (" (pr-str reason) ")."
       (when place (str " The unread move was " (pr-str place) "."))
       (when saved " The move was saved.")))

(defn- other-occasion-refusals [ending]
  (let [refusals (:occasion-refusals ending)]
    (for [id (sort (keys refusals))
          :when (or (not= id (:mission ending)) (not= :occasions (:refusal ending)))]
      (str "The occasion record for " id " could not be recovered ("
           (pr-str (get-in refusals [id :reason])) ")."))))

(defn- ending-text
  "The four WholeClick endings and the frame's other outcomes."
  [{:keys [kind length action refusal reason why unknown commit step class message] :as ending}]
  (let [outside " This ending is not one of the Lean's."]
    (cond
      (= :skim (:phase ending)) (skim-ending-text ending)
      (or (= :naming kind) (= :naming (:phase ending))) (naming-text ending)
      :else (case kind
      :delivered (delivery-text (:recorded-moves ending))
      :unmeasured (let [moves (:recorded-moves ending)
                        saved (last (filter :saved? moves))]
                    (str (unmeasured-text (:mark ending) (get-in saved [:record :action]))
                         (when (and saved (lifecycle/delivered (get-in saved [:record :after])))
                           (str " " (delivery-text moves)))))
      :missing-pattern (str "The mission has an accepted fit whose full pattern was not kept, "
                            "so the click stopped before asking about " (first (:key ending))
                            " for the hole " (pr-str (:row ending)) ".")
      :returned (str (return-text (:reasons ending) (:current-hash ending))
                     (when-let [cost (step-cost-text (:wait ending) nil)] (str "\n" cost)))
      :length-reached (str "The click reached its planned length of " (counted length "move")
                           ". Its next choice would have been: " (action-text action) "."
                           (unattempted-text (:recorded-moves ending))
                           (length-ending-text ending))
      :no-mission "Layer 1 chose no mission. No move was made."
      ;; Historical unmeasured fills predate receipts.
      :unknown-cost (str "The work was judged, but what it cost could not be measured (" (pr-str unknown)
                         "), so no result was recorded. The work is kept: commit " commit
                         ". " (location-text ending) outside)
      :no-verdict (str (cond
                         (= :two-writers refusal)
                         (two-writers-text ending)
                         (:writer-judged ending)
                         (writer-judged-text (:writer-judged ending))
                         (= :invalid-fault refusal)
                         (refused-fault-text ending)
                         (and (= :same-seat refusal) (vector? action) (= :type-hole (first action)))
                         "The judge for this click was the fitter of the saved pattern. A different seat must judge the statement. No question was sent."
                         :else (str "No usable answer came back: "
                                    (if (and (keyword? refusal) (not (:role ending)))
                                      (str/replace (name refusal) "-" " ")
                                      (pr-str refusal)) "."))
                       (when commit (str " The work is kept: commit " commit ". " (location-text ending))) outside)
      :refused (str (cond
                      (= :occasions refusal) (occasion-refusal-text ending)
                      (= :preferences refusal) (preference-refusal-text reason (:saved ending))
                      (= :costs refusal)
                      (str "The click stopped because the cost table could not be "
                           (if (:saved ending) "written" "read") " (" (name reason) ")."
                           (when (:saved ending) " The mission was saved."))
                      :else (str "The click refused to go on: " (pr-str refusal) "." outside))
                    (length-ending-text ending)
                    (when (and (= :returned (:ended ending)) (:reasons ending) (not (contains? #{:costs :preferences} refusal)))
                      (str "\n" (return-text (:reasons ending) (:current-hash ending))
                           "\nThis return is not recorded as saved.")))
      :not-built (case reason
                   :write-pattern (str "The mission needs a new pattern. A written pattern may not go into the live library yet." outside)
                   :name-benefit (if (:skim-handoff ending)
                                   "The wide list chose this mission for a naming turn. Naming is not built yet."
                                   (str "The mission needs a step that is not built yet: " (pr-str reason) "." outside))
                   (str "The mission needs a step that is not built yet: " (pr-str reason) "." outside))
      :exception (str "The click failed at the step " (pr-str step) ": " class
                      (when message (str ", " message)) "." outside)
      (str "The click ended without a result: " (pr-str (or why reason kind)) "." outside)))))

(defn- changed-text [{:keys [rows]}]
  (str "The mission's file has changed since these holes were last read."
       (apply str
              (for [{:keys [row kind]} rows]
                (str "\nThe hole " (pr-str row) " "
                     (case kind
                       :untyped "is read again from the new text. Patterns judged on the old text are not used for it."
                       :typed "keeps its accepted statement."
                       :filled "keeps its finished work."))))))

(defn- moved-text [{:keys [now rows]}]
  (str "The mission's file is now at " now ". Its text is the same."
       (apply str
              (for [{:keys [row path kind]} rows]
                (str "\nThe hole " (pr-str row) ", last read at " path ", "
                     (case kind
                       :untyped "is now read at the new place."
                       :typed "keeps its accepted statement."
                       :filled "keeps its finished work."))))))

(def list-not-saved-text "A settled list was not saved because the click saved nothing.")

(defn unsaved-list-text [ending]
  (when (:list-not-saved ending)
    (if (:skim-saved ending)
      "A settled list was not saved with the mission. The reading was saved."
      list-not-saved-text)))

(defn page
  "ENDING is ending.edn. BEFORE is the chosen mission's saved pair at the start,
   or nil. MOVES holds each recorded move's record, any commit judged and
   whether its save was confirmed."
  [{:keys [mission saved] :as ending} before moves]
  (let [earlier (count (earlier-results before))
        kept (filter :saved? moves)
        offers? (some (fn [move] (some? (get move :offers))) moves)
        skim (:skim ending)
        naming? (or (= :naming (:kind ending)) (= :naming (:phase ending)))
        questions (cond
                    (= :unreadable skim) ["The record of questions before choosing could not be read."]
                    skim [(steps/skim-opening skim (:run ending))])]
    (str/join
     "\n\n"
     (concat
      (when-not naming? questions)
      [(cond
         (and mission naming?)
         (str "Mission chosen for a name: " mission)
         (and mission (= :skim (:phase ending))) (str "Mission read before choosing: " mission)
         mission (str "Mission chosen: " mission)
         :else "No mission is recorded for this click.")]
      (when naming? questions)
      (when-let [change (:text-changed ending)] [(changed-text change)])
      (when-let [move (:text-moved ending)] [(moved-text move)])
      (when-let [opening (list-opening ending before)] [opening])
      (when (seq (:fuel-lines ending)) [(str/join "\n" (:fuel-lines ending))])
      (when (pos? earlier)
        [(str "Earlier clicks had already saved " (counted earlier "result") " for this mission.")])
      (for [entry (:trail before)
            :when (and (= :skim (first entry))
                       (not (some (fn [item] (= (:note item) (second entry))) (:questions skim))))]
        (skim-text (second entry) (:view ending) (:trail before)))
      (map-indexed (fn [i move]
                     (let [n (inc' i)
                           missing? (and offers? (nil? (get move :offers))
                                         (= :fit-row (get-in move [:record :action 0])))]
                       (move-text n (assoc move :missing-offers? missing?) (:view ending)
                                  (choice-cost-text (:costs-before ending) moves n) (:fuel ending))))
                   moves)
      (when-let [terminal (fuel-choice-text {:comparison (:terminal ending)} (:fuel ending))] [terminal])
      (when-let [{:keys [action history]} (:unrecorded ending)]
        [(str "Move " (inc (count moves)) ": " (action-text action) "." (history-text history))])
      [(str "How it ended: " (ending-text (assoc ending :recorded-moves moves))
            (when-let [waiting (waiting-drafts-text ending)] (str "\n" waiting)))]
      (other-occasion-refusals ending)
      (when-let [line (return-cost-text ending moves)] [line])
      (when-let [line (taught-text ending moves)] [line])
      (when-let [line (unlevelled-review-text (or (get-in (last kept) [:record :after]) before))]
        [line])
      (when-let [line (unsaved-list-text ending)] [line])
      (when (and (:pattern-file ending) (not-any? :pattern moves))
        [(str "Pattern file: " (:pattern-file ending) ".")])
      (cond
        (and (seq kept) (= (:mission before) (get-in (last kept) [:record :after :mission])))
        [(if skim
           "The moves above are saved with the mission. None of its holes changed during those moves."
           "The answers above are saved with the mission. None of its holes changed.")]
        (and mission before (empty? kept) (nil? saved)
             (not (some (fn [item] (and (= mission (:mission item)) (:file item))) (:questions skim))))
        ["Nothing was saved for this mission, so the next click starts from the same record of it."])))))

(defn learning-files
  "The starting cost table and preference book, and the close record. A
   file that is absent is left out, so an older click reads as before."
  [read-edn dir]
  (let [costs (read-edn (io/file dir "costs-before.edn"))
        book (read-edn (io/file dir "preferences-before.edn"))
        close (read-edn (io/file dir "close.edn"))]
    (cond-> {}
      (some? costs) (assoc :costs-before costs)
      (some? book) (assoc :preferences-before book)
      (some? close) (assoc :close-record close))))

(defn read-offers
  "Read and restore a move's optional offers file. Keep read errors and
   the frame's recorded refusals distinct from an absent file."
  [file]
  (when (.exists (io/file file))
    (try
      (with-open [r (PushbackReader. (io/reader file :encoding "UTF-8"))]
        (let [value (edn/read r)]
          (if (= ::end (edn/read {:eof ::end} r))
            (offers/restore value)
            {:status :refused :reason :invalid-offers-file})))
      (catch Exception _ {:status :refused :reason :unreadable-offers-file}))))

(defn read-page
  "Read a click directory and build its page. An attempt can have a sent
   question and history even when it ended before a move record was written.
   An exception names no mission, so the mission is then the decision's."
  [dir]
  (let [read-edn (fn [file]
                   (when (.isFile (io/file file))
                     (edn/read-string (slurp file))))
        [moves unrecorded]
        (loop [n 1 found []]
          (let [path (io/file dir "moves" (str n))
                answer (read-edn (io/file path "seats.edn"))
                history (get-in answer [:record :work :request :history])]
            (if-let [record (read-edn (io/file path "record.edn"))]
              (let [seats (:record answer)
                    work (:work seats)
                    artifact (or (:artifact work) (get-in seats [:judge :request :artifact]))]
                (recur (inc n)
                       (conj found {:record (if-let [comparison (read-edn (io/file path "comparison.edn"))]
                                              (assoc record :comparison comparison) record)
                                    :seats seats
                                    :offers (read-offers (io/file path "offers.edn"))
                                    :history history
                                    :pattern (when (= :write-pattern (first (:action record)))
                                               (pattern-text (peek (get-in record [:after :trail])) answer))
                                    :saved? (= :written (:status (read-edn (io/file path "write.edn"))))
                                    :artifact (when artifact
                                                (merge artifact (select-keys work [:branches :changed :closed-set :merged])))})))
              [found (when (seq history)
                       {:action (:action (read-edn (io/file path "decision.edn"))) :history history})])))
        decision (read-edn (io/file dir "decision.edn"))
        skim (try
               (read-edn (io/file dir "skim.edn"))
               (catch Exception _ :unreadable))]
    (page (merge {:current-hash (get-in decision [:view :text-hash]) :view (:view decision)}
                 (when-let [id (get-in decision [:row :id])] {:mission id})
                 (read-edn (io/file dir "ending.edn"))
                 (when skim {:skim skim :run (:run decision)})
                 (when-let [record (read-edn (io/file dir "naming.edn"))] {:naming record})
                 (select-keys (read-edn (io/file dir "trace.edn")) [:terminal])
                 (learning-files read-edn dir)
                 (when unrecorded {:unrecorded unrecorded}))
          (:before decision) moves)))
