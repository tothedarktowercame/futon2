(ns futon2.aif.wm.click-briefing
  "One morning page for the directories the caller supplies. Outside Lean.
   Read only click files. The page uses saved changes, not the current
   mission file, and never asks a seat, Git, the field or the clock."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.set :as set]
            [clojure.string :as str]
            [futon2.aif.wm.click-ending :as ending]
            [futon2.aif.wm.click-review :as review]
            [futon2.aif.wm.click-steps :as steps]
            [futon2.aif.wm.fuel-steps :as fuel-page]
            [futon2.aif.wm.learned-preferences :as preferences]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.occasion-record :as occasion]
            [futon2.aif.wm.pattern-use :as pattern-use]
            [futon2.aif.wm.saved-name :as saved-name]
            [futon2.aif.wm.selection-feasibility :as feasibility]
            [futon2.aif.wm.step-cost :as meter]
            [futon2.aif.wm.whole-click :as whole])
  (:import [java.io PushbackReader]
           [java.time Instant]))

(defn- read-file [dir path errors]
  (let [file (io/file dir path)]
    (when (.exists file)
      (try
        (with-open [r (PushbackReader. (io/reader file :encoding "UTF-8"))]
          (let [value (edn/read r)]
            (if (and (map? value) (= ::end (edn/read {:eof ::end} r)))
              value
              (do (swap! errors conj path) nil))))
        (catch Exception _
          (swap! errors conj path)
          nil)))))

(defn- read-move [dir n errors]
  (let [path (str "moves/" n "/")
        read-it #(read-file dir (str path % ".edn") errors)
        record (read-it "record")
        comparison (read-it "comparison")
        offers (ending/read-offers (io/file dir (str path "offers.edn")))
        move {:n n :decision (read-it "decision") :seats (read-it "seats")
              :record (if (and record comparison) (assoc record :comparison comparison) record)
              :check (read-it "check") :write (read-it "write")}]
    (if (nil? offers) move (assoc move :offers offers))))

(defn- read-click [directory]
  (let [dir (io/file directory)
        errors (atom [])
        decision (read-file dir "decision.edn" errors)
        ending (read-file dir "ending.edn" errors)
        terminal (:terminal (read-file dir "trace.edn" errors))
        skim (read-file dir "skim.edn" errors)
        naming (read-file dir "naming.edn" errors)
        ;; WholeClick's work decision now always carries the pattern supply.
        ;; Older decisions have different trail and answer shapes.
        old? (review/old-work? decision)
        numbers (when-not old?
                  (->> (.listFiles (io/file dir "moves"))
                       (map #(.getName %))
                       (filter #(re-matches #"[1-9][0-9]*" %))
                       (keep parse-long)
                       sort))
        moves (mapv #(read-move dir % errors) numbers)]
    (cond-> {:directory (str dir) :decision decision :ending ending :moves moves
     :review (when (and (not old?) (= :work (:kind decision)) (get-in decision [:row :id]))
               (review/read-review dir decision))
     :old? old? :errors @errors}
      terminal (assoc :terminal terminal)
      skim (assoc :skim skim)
      naming (assoc :naming naming)
      (not old?) (assoc :learning (ending/learning-files
                                   (fn [^java.io.File file]
                                     (read-file dir (.getName file) errors))
                                   dir)))))

(defn read-clicks
  "Keep the caller's order. No search for neighbouring clicks or saves."
  [directories]
  {:clicks (mapv read-click directories)})

(defn- saved? [move]
  (and (:record move) (= :written (get-in move [:write :status]))))

(defn- added [before after]
  (drop (count (:trail before)) (:trail after)))

(defn- artifact [move]
  (let [work (get-in move [:seats :record :work])
        revision (or (:artifact work) (get-in move [:seats :record :judge :request :artifact]))]
    (when revision
      (merge revision (select-keys work [:branches :merged])))))

(defn- reversed-reading? [entry]
  (and (= :fill (first entry))
       (some? (get-in entry [6 :review :rebuttal 1]))
       (not= (get-in entry [6 :first :value]) (get-in entry [2 :value]))))

(defn- reversal-count [click]
  (:reversals click))

(defn- drafted-and-waiting? [ending entries]
  (boolean (some (fn [item] (ending/listed? (:pending-drafts ending) item))
                 (for [entry entries
                       :when (= :proposals (get entry 0))
                       draft (get entry 3)]
                   [:draft (get entry 1) (get entry 2) (:name draft)]))))

(defn- skim-entry? [entry]
  (= :skim (get entry 0)))

(defn- skim-only-save? [saved]
  (and (map? saved) (vector? (:trail saved))
       (some skim-entry? (:trail saved))
       (not (lifecycle/begun? saved))))

(defn changes [{:keys [moves decision ending naming]}]
  (let [kept (take-while saved? moves)
        before (get-in (first moves) [:record :before])
        after (get-in (last kept) [:record :after])
        entries (when (and decision before after) (added before after))
        typed (set (for [[tag crumb :as entry] entries
                         :when (and (= :typing tag) (whole/pending {:trail [entry]}))]
                     (get-in crumb [:before :id])))
        filled (set (for [row (get-in after [:mission :rows])
                          :when (fit/filled? row)
                          :let [id (get-in row [:hole :id])]
                          :when (some #(and (= :fill (first %)) (= id (get-in % [2 :hole-id]))) entries)]
                      id))
        delivered? (and after (lifecycle/delivered after))]
    {:mission (get-in decision [:row :id])
     :typed typed :filled filled :delivered? delivered?
     :skim-only? (boolean (and (skim-only-save? (or after before (:before decision)))
                               (not (and (:saved ending)
                                         (contains? #{:returned :length-reached} (:kind ending))))))
     :reversals (count (filter reversed-reading? entries))
     :divided (when decision (count (filter :accepted (drop (count (:splits before)) (:splits after)))))
     :declined? (boolean (some #(= :no-answer (first %)) entries))
     :drafted? (drafted-and-waiting? ending entries)
     :judgments? (boolean (or (some #(#{:typing :fitted :fill} (first %)) entries)
                              (> (count (:splits after)) (count (:splits before)))
                              (and (= :naming (:kind ending))
                                   (= :judged (get-in naming [:entries 0 1 :kind])))))
     :work (when delivered?
             (for [move kept :when (and (= :fill (get-in move [:record :verdict 0]))
                                        (contains? filled (get-in move [:record :verdict 2 :hole-id])))
                   :let [item (artifact move)] :when item]
               item))}))

;; Parts found impossible as stated (LifecycleClick EntryOn.partRefuted,
;; Refuted.Note at 6c69a2b116), read from the entries each saved move
;; appended. Page text, the edge.
(defn- part-refuted-entry? [entry]
  (= :part-refuted (get entry 0)))

(defn- move-notes [move]
  (let [record (:record move)]
    (mapv second (filterv part-refuted-entry? (vec (added (:before record) (:after record)))))))

(defn- refuted-notes [click]
  (vec (mapcat move-notes (take-while saved? (:moves click)))))

(defn- refused-note? [note]
  (some? (:reason note)))

(defn- handed-back-only?
  "A click after a part was found impossible that made no move and handed
   the mission back (PartRefutedClick, the click after threeClicks). The
   totals count it with every other click that got nowhere."
  [click]
  (and (empty? (:moves click))
       (= :returned (get-in click [:ending :kind]))
       (boolean (some part-refuted-entry? (get-in click [:decision :before :trail])))))

(defn- refuted-totals [clicks]
  (let [notes (vec (mapcat refuted-notes clicks))
        refused (count (filterv refused-note? notes))
        found (- (count notes) refused)]
    (str (when (pos? found) (str " " (ending/counted found "part") " found impossible as stated."))
         (when (pos? refused) (str " " (ending/counted refused "reading") " of a part as impossible "
                                   (if (= 1 refused) "was" "were") " refused.")))))

(defn- handed-back-text [click]
  (when (handed-back-only? click)
    "This click made no move and tried no work. It only handed the mission back to you."))

(defn- two-writers? [click]
  (= :two-writers (get-in click [:ending :refusal])))

(defn- naming-click? [click]
  (= :naming (get-in click [:ending :kind])))

(defn- naming-return? [click]
  (and (naming-click? click)
       (= :returned (first (peek (get-in click [:naming :entries]))))))

(defn- named-click? [click]
  (and (naming-click? click) (some? (get-in click [:ending :benefit]))))

(defn- naming-counts [clicks]
  (let [turns (filter naming-click? clicks)]
    (when (seq turns)
      (str " " (count (filter named-click? turns)) " named, "
           (count (filter (fn [click] (some? (get-in click [:ending :why]))) turns))
           " not named, " (count (filter naming-return? turns)) " returned for a name."))))

(defn- totals [clicks]
  (let [died? (fn [{:keys [timing]}] (and timing (not (:end timing))))
        died (count (filter died? clicks))
        divided (reduce + (keep :divided clicks))
        ;; A draft still to be reviewed is something new for the next click.
        drafted (count (filter #(and (:drafted? %) (not (died? %))) clicks))
        declines (count (filter #(and (:declined? %) (not (died? %))) clicks))
        nowhere (remove #(or (seq (:typed %)) (seq (:filled %)) (pos? (or (:divided %) 0))
                             (:drafted? %) (:declined? %) (:skim-only? %) (died? %)
                             (named-click? %) (naming-return? %)
                             (and (not (naming-click? %)) (empty? (:moves %))
                                  (some (fn [item] (:file item)) (get-in % [:skim :questions])))) clicks)
        judgments (count (filter :judgments? nowhere))
        reversals (reduce +' 0 (map reversal-count clicks))
        lists (count (filter #(get-in % [:ending :list-not-saved]) clicks))
        conflicts (count (filter two-writers? clicks))
        cuts (filter #(and (= :unmeasured (get-in % [:ending :kind]))
                           (not= :skim (get-in % [:ending :phase]))) clicks)]
    (str (ending/counted (count clicks) "click") " run. "
         (ending/counted (reduce + (map (comp count :typed) clicks)) "hole") " got an accepted statement. "
         (ending/counted (reduce + (map (comp count :filled) clicks)) "hole") " filled. "
         (ending/counted (count (filter :delivered? clicks)) "mission") " delivered."
         (naming-counts clicks)
         (when (seq cuts)
           (str " " (ending/counted (count cuts) "click") " stopped at an unmeasured step. "
                (count (filter :delivered? cuts)) " of those delivered the mission."))
         (when (pos? reversals)
           (str " " (ending/counted reversals "first reading")
                (if (= 1 reversals) " was" " were") " reversed."))
         (when (pos? divided) (str " " (ending/counted divided "hole") " divided into parts."))
         (refuted-totals clicks)
         (when (pos? drafted) (str " " (ending/counted drafted "click") " left a division waiting for review."))
         (when (pos? declines) (str " " (ending/counted declines "click") " saved a seat's decision to decline."))
         "\n"
         (ending/counted (count nowhere) "click") " got nowhere. "
         judgments " of those still saved judgments."
         (when (pos? died) (str " " (ending/counted died "click") " did not end."))
         (when (pos? lists)
           (str " " (ending/counted lists "settled list")
                (if (some (fn [click] (and (get-in click [:ending :list-not-saved])
                                          (get-in click [:ending :skim-saved]))) clicks)
                  " not saved with the mission."
                  " not saved because the click saved nothing.")))
         (when (pos? conflicts) (str " " (ending/counted conflicts "click")
                                     " refused because saved missions name two writers for one pattern.")))))

(defn- status [merge-status {:keys [repo commit merged]}]
  (get merge-status [repo commit]
       (case merged true :merged false :not-merged nil)))

(defn- work-text [merge-status {:keys [repo commit branches] :as work}]
  (let [current (get merge-status [repo commit])]
    (str "Commit " commit " in " repo ", " (ending/branch-text branches) ". "
         (case current
           :merged "Now merged."
           :not-merged "Still unmerged."
           :unknown "Whether it is merged now is not known."
           (str (case (:merged work)
                  true "Merged when judged."
                  false "Unmerged when judged."
                  "Merge status was unknown when judged.")
                " It has not been checked since.")))))

(defn- open-returns
  "Newest first. A mission delivered or returned again by a later click no
   longer stands as this click returned it."
  [clicks]
  (->> clicks
       (filter #(or (naming-click? %)
                    (and (not (:skim-only? %))
                         (or (:delivered? %) (= :returned (get-in % [:ending :kind]))))))
       (reduce (fn [[seen kept] {:keys [mission] :as click}]
                 [(conj seen mission) (if (seen mission) kept (conj kept click))])
               [#{} []])
       second
       (filter #(or (naming-return? %) (= :returned (get-in % [:ending :kind]))))))

(defn- decisions [clicks merge-status]
  (let [work (->> clicks (mapcat :work)
                  (remove #(= :merged (status merge-status %)))
                  (reduce (fn [items item] (assoc items (select-keys item [:repo :commit]) item)) {})
                  vals (sort-by (juxt :repo :commit)))
        unknown (count (remove #(= :not-merged (status merge-status %)) work))
        checked? (some #(= :unknown (status merge-status %)) work)
        returns (open-returns clicks)]
    (str/join "\n"
              (concat ["Yours to decide"]
                      (when (seq work)
                        (cons (str (ending/counted (count work) "delivered commit")
                                   (if checked? " to review." " awaiting merge.")
                                   (when (pos? unknown)
                                     (str " For " unknown " of them it is not known whether it is merged.")))
                              (map #(work-text merge-status %) work)))
                      (for [{:keys [mission ending directory decision] :as click} returns]
                        (str mission ". " (if (naming-return? click)
                                            "What is this mission for?"
                                            (ending/return-text (:reasons ending) (get-in decision [:view :text-hash])))
                             "\nSee " directory "/ending.edn."))
                      [(when (and (empty? work) (empty? returns))
                         "Nothing needs your decision.")
                       "The machine can go on without waiting for you."]))))

(defn- benefit [decision moves]
  (let [codes (get-in decision [:row :kind])
        names (case (first (when (vector? codes) codes))
                :single [(second codes)]
                :set (second codes)
                nil)
        titles (some (fn [{:keys [seats]}]
                       (let [r (:record seats)]
                         (some #(get-in % [:request :titles])
                               [(:fit r) (:judge r) (:work r) (:writer r) (first (:judges r))])))
                     moves)]
    (cond
      (= :none codes) "No benefit named."
      (seq names) (str "Benefit: " (str/join ", " (map #(get titles % "title not in the record") names)) ".")
      :else "The benefit is not in the record.")))

(defn- choice-text [{:keys [run target]}]
  (let [{:keys [alternatives account outcome comparison stop-g]} (:record run)
        names (steps/mission-names account)
        winner (get alternatives (first (:indices outcome)))
        others (->> alternatives
                    (filter #(number? (get-in % [:g :lo])))
                    (remove #(= target (second (:pair %))))
                    (sort-by #(get-in % [:g :lo])))
        best (:g (first others))
        runners (filter #(= best (:g %)) others)
        tied (:tied comparison)
        missions (distinct (map #(steps/mission names (first %)) (sort tied)))]
    (if-not winner
      (when (< 1 (count missions))
        (str "Tied for first, so none was chosen: " (str/join ", " missions) "."))
      (str "Patterns that chose it: " (steps/pattern-text (second (:alternative outcome))) ". "
           "Score " (steps/number-text (:g winner)) ". "
           (if best
             (str "Next: " (str/join ", " (distinct (map #(steps/mission names (second (:pair %))) runners)))
                  " at " (steps/number-text best) ". ")
             "No other mission was scored. ")
           "Stopping scored " (or (steps/number-text stop-g) "unknown") ". Lower is better."
           (when (< 1 (count missions))
             (str " Tied for first: " (str/join ", " missions) "."))))))

(defn- failed-missions [run]
  (let [{:keys [account alternatives comparison]} (:record run)
        names (steps/mission-names account)
        scores (group-by #(steps/mission names (second (:pair (second %))))
                         (map-indexed vector alternatives))
        failed (filter #(some (fn [r] (= :recorded-mismatch (:value r))) (:readings %))
                       (get-in run [:outside-lean-record :feasibility]))]
    (group-by (fn [id]
                (let [rows (get scores id)]
                  (cond
                    (empty? rows) :unscored
                    (and (:eligible comparison)
                         (not-any? (comp (:eligible comparison) first) rows)) :stopped)))
              (map :id failed))))

(defn field-text
  "The last layer 1 reading, outside Lean. Use the recorded strict comparison
   with stopping. A candidate absent from the alternatives had no score."
  [{:keys [run target before-readings] :as field}]
  (let [{:keys [account outcome]} (:record run)
        {:keys [stopped unscored]} (failed-missions run)
        n (count stopped)]
    (str/join
     "\n"
     (remove nil?
             ["On today's field"
              (when (pos? n)
                (str (if before-readings
                       "These missions scored no better than stopping on the ordinary list before further readings: "
                       "As things stand, no click will choose these missions again by itself. None scored better than stopping: ")
                     (str/join ", " (take 10 stopped))
                     (when (> n 10) (str ", " (- n 10) " more")) "."))
              (when (seq unscored)
                (str "These missions had a failed result but were not in first place for any pattern: "
                     (str/join ", " unscored) "."))
              (cond
                (not= :finished (:stage run))
                (str "The field could not be read for the next choice."
                     (when-let [message (:message field)] (str " [" message "]")))
                (= :draw (first (:refusal outcome))) (choice-text field)
                target (str (if before-readings "The ordinary list before further readings points to "
                                "The next click would choose ")
                            (steps/mission (steps/mission-names account) target) ".")
                before-readings "The ordinary list before further readings chose no mission."
                (= :stop-epoch (:outcome outcome)) "No mission beat stopping."
                :else "No mission was chosen.")]))))

(defn- quotation [statement n]
  (when (string? statement)
    (let [cut (re-find #"(?s)^\s*(?:\S+\s+){39}\S+(?=\s+\S)" statement)]
      (str "“" (or cut statement) "”"
           (when cut (str " [cut. Full statement in moves/" n "/record.edn]"))))))

(defn- entry-line [{:keys [n record seats decision]} [tag data result :as entry]]
  (let [{:keys [before after]} record
        answer (ending/entry-text before after entry (:limit-words record))]
    (case tag
      :fitted (str (:fitter data) " proposed " (quotation (:statement data) n)
                   "\n" (:judge data) " judged the fit. " answer)
      :typing (let [obs (:observation data)
                    proposal (:evidence obs)]
                (str (:author proposal) " proposed " (quotation (:proposal obs) n)
                     "\n" (:judge proposal) " judged it. " answer
                     (when-let [receipt (:receipt seats)] (str " Note: " receipt "."))))
      :fill (str (:author result) " submitted work. " (:judge result) " judged it. " answer
                 (when-let [note (second (:evidence result))] (str " Note: " note ".")))
      :not-done (str (:worker data) " reported “not done”. " (:reason data))
      :none-fits (str (:fitter data) " searched. " answer)
      :written (ending/pattern-text entry seats)
      :proposals answer
      :skim (ending/skim-text data (:view decision) (:trail before))
      :operator-answer answer
      :no-answer answer
      :rejected (case result
                  :reused-revision (if (get-in entry [3 4]) answer
                                     "The click refused the answer: this commit had already been counted for this hole.")
                  :reused-receipt "The click refused the answer: this worker's report had already been counted for this hole."
                  answer)
      (when-not (contains? #{:conditions :returned :length-reached} tag) answer))))

(def ^:private cost-causes
  "Why seat-jobs/token-cost has no number, for a reader."
  {:no-usage "the seat reported no token count"
   :no-session "the job named no session"
   :unsupported-source "the seat's count is not of a kind this can read"
   :list-unread "the list of jobs could not be read"
   :missing-times "the job's times were missing"
   :overlap "another job ran in the same session at the same time"
   :no-earlier-job "the seat's job before it was not in the list"
   :intervening-job "another job came between"
   :earlier-no-usage "the seat's job before it reported no token count"
   :earlier-source "the count of the job before it is not of a kind this can read"
   :invalid-usage "the token count was incomplete"
   :total-decreased "the seat's running total went down"})

(defn- cost-reason [record role]
  (let [exchange (cond
                   (vector? role) (get (:judges record) (second role))
                   (= role :author) (or (:work record) (:fit record))
                   :else (get record role))
        cause (get-in exchange [:cost :unknown])]
    (cond
      cause (get cost-causes cause (steps/words cause))
      (nil? exchange) "no job was recorded"
      :else "the cause is not in the record")))

(defn- known-step-tokens [move]
  (let [record (get-in move [:seats :record])]
    (if (get-in move [:record :receipt])
      [(:tokens (meter/counted record))]
      (let [step (:step-cost record)]
        (if (number? (:tokens step))
          [(:tokens step)]
          (keep #(get step %) [:author :judge :writer :draft :lister]))))))

(defn- costs [moves list-cost]
  (let [list-amounts (if (number? (:tokens list-cost)) [(:tokens list-cost)] (vals (:known list-cost)))
        amounts (concat list-amounts (remove nil? (mapcat known-step-tokens moves)))
        reasons (distinct (concat
                           (for [[_ cause] (:unknown list-cost)]
                             (get cost-causes cause (steps/words cause)))
                           (for [move moves
                                 :let [r (get-in move [:seats :record])]
                                 role (get-in r [:step-cost :unknown])
                                 :when (or (not (get-in move [:record :receipt]))
                                           (not= :judge role) (contains? r :judge))]
                             (cost-reason r role))))
        incomplete? (some #(and (nil? (:seats %)) (or (:record %) (:decision %))) moves)
        unknown? (or (seq reasons) incomplete?)]
    (when (or (seq amounts) unknown?)
      (str "Tokens: " (if (seq amounts)
                        (str (when unknown? "at least ") (reduce +' 0 amounts))
                        "unknown")
           (when (seq reasons) (str ". Part is unknown: " (str/join ", " reasons)))
           (when incomplete? ". A seat record is missing")
           "."))))

(defn- move-lines [move merge-status]
  (let [{:keys [n decision record seats write]} move
        action (or (:action record) (:action decision))
        {:keys [before after]} record
        entries (added before after)
        work (artifact move)]
    (concat [(str "Move " n ". " (when action (str "Asked to " (ending/action-text action) ".")))]
            (for [entry (get-in seats [:record :work :request :history])
                  :when (= :operator-answer (first entry))]
              (entry-line move entry))
            (keep #(entry-line move %) entries)
            (when record (ending/split-results record))
            (when (and (nil? record) (= :not-done (:kind seats)))
              [(str (get-in seats [:record :work :agent-id]) " reported “not done”. " (:not-done seats))])
            (when (and before after) (ending/newly-settled-text before after))
            [(ending/tie-text "plan" (:plan-ties record))
             (ending/tie-text "hole" (:hole-ties record))
             (ending/step-cost-text (:receipt record) (:record seats))
             (when work (work-text merge-status work))
             (when-let [cause (when-not (:writer-judged seats) (:refusal seats))]
               (str "Question refused: " (case cause
                                           :no-block "the seat sent no answer block"
                                           :text-hash "the text did not match"
                                           :same-seat "the proposer and judge were the same seat"
                                           :wrong-seat "another seat answered"
                                           (if (keyword? cause) (steps/words cause) "no usable answer")) "."))
             (cond
               (nil? write) "This move is not known to be saved."
               (= :refused (:status write)) "The save was refused."
               (nil? record) "The move record is missing.")])))

(defn- ending-line [{:keys [kind step length reason refusal row key role] :as ending}]
  (cond
    (= :skim (:phase ending)) (ending/skim-ending-text ending)
    (or (= :naming kind) (= :naming (:phase ending))) (ending/naming-text ending)
    :else (case kind
    nil "No ending was written. It cannot be told whether the click was still running."
    :exception (str "The click failed at " (if step (steps/words step) "an unrecorded step") ".")
    :returned (str "The mission came back to you. The reasons are above."
                   (when-let [cost (ending/step-cost-text (:wait ending) nil)] (str " " cost)))
    :unmeasured (str (ending/unmeasured-text (:mark ending) (:last-action ending))
                     (when (:delivered? ending) " The mission was delivered."))
    :delivered "The mission was delivered."
    :length-reached (str "The click reached its planned length of " (ending/counted length "move") "."
                         (ending/length-ending-text ending))
    :missing-pattern (str "The full text of pattern " (first key) " is missing for the hole “" row "”.")
    :no-mission "No mission was chosen."
    :unknown-cost "The cost was unknown, so the work was not saved as a fill."
    :not-built (case reason
                 :name-benefit (if (:skim-handoff ending)
                                 "The wide list chose this mission for a naming turn. Naming is not built yet."
                                 "The mission needs a named benefit.")
                 :write-pattern "A pattern cannot yet be written to the live library."
                 "The next step is not built yet.")
    :no-verdict (if-let [conflict (:writer-judged ending)]
                  (ending/writer-judged-text conflict)
                  (case refusal
                  :two-writers (ending/two-writers-text ending)
                  :same-seat "The same seat could not propose and judge. No question was sent."
                  (if role
                    "No usable answer came back about the mission's list of conditions."
                    "No usable answer came back.")))
    :refused (str (cond
                    (= :preferences refusal) (ending/preference-refusal-text reason (:saved ending))
                    (= :costs refusal)
                    (str "The click stopped because the cost table could not be "
                         (if (:saved ending) "written" "read") " (" (name reason) ")."
                         (when (:saved ending) " The mission was saved."))
                    :else (str "The click stopped: " (if (keyword? refusal) (steps/words refusal) "a refusal") "."))
                  (ending/length-ending-text ending))
    "The click stopped without a result.")))

(defn- verdict-text [{:keys [decision mission old? review]}]
  (when (and mission (not old?) (= :work (:kind decision)))
    (cond
      (:refusal review) "Your verdict could not be read."
      (nil? review) "You have not given a verdict. None is needed."
      :else (str "Your verdict: " (name (:verdict review)) "."
                 (when (not= "" (:words review)) (str "\n" (:words review)))))))

(defn- verdict-shown? [{:keys [decision mission old? review]}]
  (and mission (not old?) (= :work (:kind decision)) (:verdict review)))

(defn- missing-history-file? [path]
  (or (= path "decision.edn") (str/ends-with? path "/record.edn")
      (str/ends-with? path "/write.edn")))

(defn- written-history [{:keys [mission moves old? errors skim-only? decision]}]
  (let [after (or (get-in (last (filter saved? moves)) [:record :after])
                  (when skim-only? (:before decision)))]
    (when (and mission (not old?) (not (some missing-history-file? errors))
               (map? after) (vector? (:trail after)) (vector? (get after :splits [])))
      {:mission mission :after after})))

(defn- move-record [move]
  (:record move))

(defn- answer-history [{:keys [mission moves old? errors decision ending naming]}]
  ;; Move records precede the terminal save. The ending receipt confirms
  ;; that the closing entry was saved. For returns use WholeClick.closeStore
  ;; to recover that entry, including its held-result bit.
  (let [records (mapv move-record (filter saved? moves))
        closed? (and (string? (:saved ending)) (= (:moves ending) (count records)))
        after (if (seq records)
                (:after (peek records))
                (when closed? (:before decision)))]
    (when (and mission (not old?) (not (some missing-history-file? errors))
               (map? after) (vector? (:trail after)))
      {:mission mission
       :after (cond
                (and closed? (= :naming (:kind ending)) (vector? (:entries naming)))
                (-> after
                    (assoc-in [:mission :entry :link] (:link naming))
                    (assoc :trail (into (:trail after) (:entries naming))))
                (and closed? (= :returned (:kind ending)))
                (get (whole/close-store {} mission {:moves records :last after
                                                   :ending [:returned (:reasons ending)]}
                                        (count records))
                     mission)
                (and closed? (= :length-reached (:kind ending)) (vector? (:length-entry ending)))
                (lifecycle/append-passive after (:length-entry ending))
                :else after)})))

(defn- missing-history-text [{:keys [mission ending errors old?]}]
  (when (and (not old?) (some missing-history-file? errors))
    (str "This click was left out of the pattern history for "
         (or mission (:mission ending) "its mission") ", which may be incomplete.")))

(defn- move-with-fuel-lines [move merge-status fuel]
  (let [lines (move-lines move merge-status)
        comparison (ending/fuel-choice-text (:record move) fuel)]
    (if comparison (conj (vec lines) comparison) lines)))

(defn- click-text [{:keys [directory decision ending moves errors old? mission timing] :as click} merge-status]
  (let [start (or (:start timing) (.getName (io/file directory)))]
    (str/join "\n"
              (remove nil?
                      (concat [(str (when timing "Click started ") start (when mission (str " · " mission)))
                               (when timing
                                 (if-let [end (:end timing)]
                                   (str "Click ended " end ".")
                                   "This click did not end."))
                               (when old? "Older provisional form. Its results cannot be counted here.")]
                              (when-not old?
                                (concat [(when-not decision "No decision is recorded.")
                                         (when (and mission (not= :naming (:kind decision)))
                                           (benefit decision moves))
                                         (verdict-text click)
                                         (choice-text decision)]
                                        (mapcat #(move-with-fuel-lines % merge-status (:fuel ending)) moves)
                                        [(ending/fuel-choice-text {:comparison (:terminal click)} (:fuel ending))
                                         (handed-back-text click)
                                         (if (some #{"ending.edn"} errors)
                                           "The ending could not be read."
                                           (if (and (:skim-only? click) (nil? (:skim click)))
                                             "The mission was read. Its work has not begun."
                                             (when (or ending (not timing)) (ending-line (assoc ending :naming (:naming click) :delivered? (:delivered? click)
                                                                 :last-action (get-in (last (filter saved? moves)) [:record :action]))))))
                                         (ending/waiting-drafts-text ending)
                                         (ending/unsaved-list-text ending)
                                         (when-let [line (costs moves (get-in ending [:conditions :step-cost]))]
                                           (if (or (:skim click) (:naming click))
                                             (str/replace-first line "Tokens:" "Tokens for work and the list:")
                                             line))]))
                              (map #(str "Could not read " % ".") errors)
                              [(missing-history-text click)]
                              [(str "See " directory ".")])))))

;; PatternUse.uses and joined at 874f74f81d. The page joins histories
;; only across missions. The same mission's next save already includes its past.
(defn- latest-saves [newest-first]
  {:pre [(vector? newest-first)]}
  (let [i 0]
    ^{:decreases (- (count newest-first) i)}
    (loop [i i seen #{} saves []]
      (if (= i (count newest-first))
        saves
        (let [candidate (get newest-first i)
              id (:mission candidate)]
          (if (contains? seen id)
            (recur (inc' i) seen saves)
            (recur (inc' i) (conj seen id) (conj saves (:after candidate)))))))))

(defn- pattern-key [entry]
  (get-in entry [:use :pattern]))

(defn- pattern-id [group]
  (get (pattern-key (first group)) 0))

(defn- group-vector [group]
  (vec group))

(defn- use-groups [entries]
  {:pre [(vector? entries)]}
  ;; Sort by id and then content hash. A key is a value, never a map key.
  (let [ordered (sort-by pattern-key entries)]
    (mapv group-vector (partition-by pattern-key ordered))))

(defn- accepted-use? [entry]
  (not= :refused (:status entry)))

(defn- no-result? [entry]
  (= :accepted-without-result (:status entry)))

(defn- refusal-word [entry]
  (let [purpose (get-in entry [:use :purpose])]
    (if (= :typing (:kind purpose)) (:said purpose) (:review purpose))))

(defn- result-kind [work]
  (let [result (:result work)]
    (if (= :not-done (:kind result)) :not-done (:value result))))

(defn- shared-revisions [work]
  {:pre [(vector? work)]}
  ;; A revision can be judged for a whole and for a part. Compare the
  ;; recorded claims, keeping the first claim for each revision.
  (let [i 0]
    ^{:decreases (- (count work) i)}
    (loop [i i claims {} shared #{}]
      (if (= i (count work))
        shared
        (let [item (get work i)
              revision (get-in item [:result :revision])
              claim [(:row item) (:statement item)]
              prior (get claims revision)]
          (cond
            (nil? revision) (recur (inc' i) claims shared)
            (nil? prior) (recur (inc' i) (assoc claims revision claim) shared)
            (= prior claim) (recur (inc' i) claims shared)
            :else (recur (inc' i) claims (conj shared revision))))))))

(defn- revision [work]
  (get-in work [:result :revision]))

(defn- results-of [entry]
  (:results entry))

(defn- group-counts [group]
  {:pre [(vector? group)]}
  (let [accepted (filter accepted-use? group)
        work (vec (mapcat results-of accepted))]
    {:id (pattern-id group)
     :accepted (count accepted)
     :without (count (filter no-result? accepted))
     :refused (frequencies (map refusal-word (remove accepted-use? group)))
     :results (frequencies (map result-kind work))
     :revisions (set (keep revision work))}))

(defn- refusal-text [refused]
  (let [words (sort (keys refused))]
    (when (seq words)
      (str " " (ending/counted (reduce +' (vals refused)) "refused use")
           ". The judge said "
           (str/join ", " (for [word words]
                            (str (get refused word) " “" (if word (name word) "missing") "”")))
           "."))))

(defn- pattern-line [group text-number shared]
  (let [{:keys [id accepted without refused results revisions]} (group-counts group)
        common (sort (set/intersection shared revisions))]
    (str (or id "No pattern named") (when text-number (str " (text " text-number " of this pattern)"))
         ". " (ending/counted accepted "accepted use") "."
         (when (seq results)
           (str " Work on the statements: " (get results :passing-witness 0) " passed, "
                (get results :recorded-mismatch 0) " did not match, "
                (get results :not-done 0) " “not done”."))
         (when (pos? without)
           (if (= without 1)
             " For one accepted use, no result counted under this use."
             (str " For each of " without " uses, no result counted under this use.")))
         (when (seq common)
           (str " " (str/join ", " common) " (the same commit, judged for two statements)."))
         (refusal-text refused))))

(defn- pattern-lines [groups shared]
  (let [sizes (frequencies (map pattern-id groups))
        remaining groups]
    ^{:decreases (count remaining)}
    (loop [remaining remaining number 1 lines []]
      (if (empty? remaining)
        lines
        (let [group (first remaining)
              id (pattern-id group)
              more (rest remaining)
              text-number (when (> (get sizes id) 1) number)]
          (recur more (if (= id (pattern-id (first more))) (inc' number) 1)
                 (conj lines (pattern-line group text-number shared))))))))

(defn- uses-of [report]
  (:uses report))

(defn- unlinked-of [report]
  (:unlinked report))

(defn- pattern-section [reports]
  (let [entries (vec (mapcat uses-of reports))
        unlinked (count (mapcat unlinked-of reports))
        shared (shared-revisions (vec (mapcat results-of entries)))]
    (when (or (seq entries) (pos? unlinked))
      (str/join "\n"
                (concat ["What came of the patterns used"
                         "This covers the whole saved history of each mission, including earlier clicks."]
                        (pattern-lines (use-groups entries) shared)
                        (when (pos? unlinked)
                          [(str (ending/counted unlinked "case") " of work on statements that no recorded pattern use supplied.")])
                        ["No choice reads this yet."])))))

(defn- patterns-text [saves]
  (pattern-section (mapv pattern-use/uses saves)))

(defn- counted-batch? [entry]
  {:pre []}
  (> (split/over-limit-count {:trail [entry]}) 1))

(defn- draft-limit-line [saved]
  (let [n (split/over-limit-count saved)]
    (when (pos? n)
      (str (get-in saved [:mission :entry :id]) " had " (ending/counted n "draft")
           " refused for adding too many new items"
           (when (some counted-batch? (:trail saved))
             ", counting every draft of a batch in which one did")
           "."))))

(defn- unlevelled-review-line [saved]
  (when-let [line (ending/unlevelled-review-text saved)]
    (str (get-in saved [:mission :entry :id]) ". " line)))

(defn- unlevelled-reviews-text [saves]
  (when-let [lines (seq (keep unlevelled-review-line saves))]
    (str/join "\n" lines)))

(defn- draft-limit-text [saves]
  (when-let [lines (seq (keep draft-limit-line saves))]
    (str/join "\n" lines)))

(defn- refused-skim? [entry]
  (and (skim-entry? entry) (some? (get-in entry [1 :refusal]))))

(defn- disagreed-skim? [entry]
  (and (skim-entry? entry) (not (refused-skim? entry))
       (some? (get-in entry [1 :reply :disagreed]))))

(defn- skim-summary [saved]
  (let [refused (count (filter refused-skim? (:trail saved)))
        disagreed (count (filter disagreed-skim? (:trail saved)))
        only? (skim-only-save? saved)]
    (when (or (pos? refused) (pos? disagreed) only?)
      (str (get-in saved [:mission :entry :id]) "."
           (when (pos? refused) (str " Refused readings: " refused "."))
           (when (pos? disagreed) (str " Readings on which the judge disagreed: " disagreed "."))
           (when only? " Read, with work still to begin.")))))

(defn- skim-history [summary]
  (or (answer-history summary) (written-history summary)))

(defn- skim-summaries [summaries]
  (let [saves (latest-saves (vec (keep skim-history summaries)))]
    (when-let [lines (seq (keep skim-summary saves))]
      (str/join "\n" lines))))

(defn- newest-answer-index
  "Locate the saved entry for the notice even when the machine tables
   could not be read. Only answer-machine decides the effect of a yes."
  [trail]
  {:pre [(vector? trail)]}
  (let [n (count trail)]
    ^{:decreases n}
    (loop [n n]
      (when (pos? n)
        (let [index (dec' n)
              entry (get trail index)]
          (case (get entry 0)
            :skim (recur index)
            :operator-answer (when (false? (get entry 4)) (recur index))
            :naming nil
            index))))))

(defn- newest-answer [machine saved]
  (let [index (newest-answer-index (:trail saved))]
    ;; A yes to a purpose return is a naming answer. Leave that turn
    ;; out of the ordinary preview, which has no original field row.
    (when (and (some? index) (nil? (saved-name/purpose-at saved index)))
      (cond
        (:refusal machine) {:index index :unavailable machine}
        (not (and (map? (:costs machine)) (map? (:preferences machine))))
        {:index index :unavailable {:reason :tables-not-supplied}}
        :else
        (let [id (get-in saved [:mission :entry :id])
              before (cost/persisted saved)
              result (whole/answer-machine (assoc machine :saved {id before})
                                           id index "A preview of yes" "briefing preview" true)
              after (get-in result [:saved id])]
          (cond
            (or (:refusal result) (= :refused (:status result)))
            {:index index :unavailable result}
            (not= before after) {:index index :after after}))))))

(defn- changed-answer-row [after row]
  (let [id (get-in row [:hole :id])
        new-row (lifecycle/find-row after id)
        before-belief (:belief row)
        after-belief (:belief new-row)]
    (when (not= row new-row)
      (str (pr-str id)
           (if (not= before-belief after-belief)
             (str " from " before-belief " to " after-belief)
             " back to work")))))

(defn- unavailable-answer-text [{:keys [refusal reason]}]
  (str "The effect of a yes was not worked out because "
       (case refusal
         :costs "the cost table could not be read"
         :preferences "the preference book could not be read"
         (if (= :tables-not-supplied reason)
           "the cost table and preference book were not both supplied"
           "the machine could not check the answer"))
       (when (and reason (not= :tables-not-supplied reason))
         (str " (" (if (keyword? reason) (name reason) (pr-str reason)) ")"))
       "."))

(defn- answer-paragraph [machine saved]
  (when-let [{:keys [index after unavailable]} (newest-answer machine saved)]
    (let [prefix (str (get-in saved [:mission :entry :id]) ", saved entry " index ". ")]
      (if unavailable
        (str prefix (unavailable-answer-text unavailable))
        (let [old-chance (:chance (feasibility/from-save saved))
              new-chance (:chance (feasibility/from-save after))
              rows (get-in saved [:mission :rows])
              changes (keep (fn [row] (changed-answer-row after row)) rows)]
          (when (or (seq changes) (not= old-chance new-chance))
            (str prefix
                 (when (seq changes)
                   (str "A yes would restore " (str/join ", " changes) ". "))
                 "The mission's chance of useful work is " (or old-chance "unknown")
                 " now and would be " (or new-chance "unknown") " after a yes.")))))))

(defn- answers-text [machine summaries]
  (let [saves (latest-saves (vec (keep answer-history summaries)))
        paragraphs (keep (fn [saved] (answer-paragraph machine saved)) saves)]
    (when (seq paragraphs)
      (str/join "\n\n" (cons "The machine goes on without an answer." paragraphs)))))

(defn- guarded-entry? [entry]
  (true? (get entry :guarded)))

(defn- readings-text [label table]
  (let [history (get table :history)
        guarded (count (filterv guarded-entry? history))]
    (str label " preference rests on " (ending/counted (count history) "reading")
         (when (pos? guarded) (str ", " guarded " of them read but moving no weight")) ".")))

(defn machine-learning-text
  "LifecycleCostLearning.Table and LifecyclePreferenceTable.Book as published.
   Each fresh receipt id is seen once and counted in exactly one of whole,
   partial or unknown (LifecycleCostLearning.update). TABLES are those the
   newest click left (click-ending/tables-after), not the machine's of today,
   so that a briefing made again says the same. Nil without them."
  [tables]
  {:pre []}
  (let [table (get tables :costs)
        book (get tables :preferences)
        drift (when (nil? (preferences/book-error book)) (preferences/drift book))]
    (cond
      (nil? tables) nil
      (or (some? (cost/table-error table)) (nil? drift))
      "The cost table or the preference book is malformed, so what they hold is missing here."
      :else
      (let [partly (get table :partial)
            unknown (get table :unknown)
            upper (ending/drift-cells :upper (get drift :upper))
            lower (ending/drift-cells :lower (get drift :lower))]
        (str "What the machine had learned when the newest of these clicks ended\nCosts so far: " (-' (count (get table :seen)) partly unknown) " whole, "
             partly " in part, " unknown " unknown.\n"
             "Preference tallies: " (ending/counted (get book :unclassified) "click") " taught no class; "
             (ending/counted (get book :unmeasured-attempts) "attempt") " and "
             (ending/counted (get book :unmeasured-waits) "wait") " were not measured.\n"
             (readings-text "Layer 1's" (get book :upper)) " "
             (readings-text "Layer 3's" (get book :lower)) "\n"
             (if (and (empty? upper) (empty? lower))
               "No weight has moved since the start."
               (str "Weights moved since the start: " (str/join "; " (into upper lower)) "."))
             "\nThe starting weights are provisional, with strength "
             (get settings/settings :start-strength) ".")))))

(defn- newest-tables
  "The tables left by the first of SUMMARIES (newest first) that holds any."
  [summaries]
  (first (keep (fn [click]
                 (ending/tables-after (merge (:ending click) (:learning click))
                                      (filterv :record (:moves click))))
               summaries)))

(defn- start-time [{:keys [directory]}]
  (try (Instant/parse (.getName (io/file directory)))
       (catch java.time.format.DateTimeParseException _ Instant/MIN)))

(defn- skim-records [click]
  (mapv (fn [item] (:record item)) (get-in click [:skim :questions])))

(defn- naming-record [click]
  (get-in click [:naming :record]))

(defn- sent-exchange? [exchange]
  (some? (:job-id exchange)))

(defn- question-jobs [records first-role]
  {:pre [(vector? records)]}
  (let [n (count records)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i questions 0 jobs 0 tokens 0 missing 0]
      (if (= i n)
        {:questions questions :jobs jobs :tokens tokens :missing missing}
        (let [record (get records i)
              first-job (get record first-role)
              exchanges (filterv sent-exchange? [first-job (:judge record)])
              measured (keep (fn [exchange] (get-in exchange [:cost :tokens])) exchanges)]
          (recur (inc' i) (if (sent-exchange? first-job) (inc' questions) questions)
                 (+' jobs (count exchanges)) (+' tokens (reduce +' 0 measured))
                 (+' missing (-' (count exchanges) (count measured)))))))))

(defn- added-asked [clicks role]
  (count (for [click clicks
               move (:moves click)
               :when (contains? (get-in move [:seats :record]) role)]
           move)))

(defn- accepted-note? [move]
  ;; The click took the reading when its note, with no refusal, was added.
  (boolean (some (fn [entry] (and (= :part-refuted (get entry 0)) (nil? (get-in entry [1 :reason]))))
                 (added (get-in move [:record :before]) (get-in move [:record :after])))))

(defn- part-questions-text
  "Whether a part of a divided hole can be done as stated: the questions
   asked, the answers \"cannot be done\", the answers that could not be used
   or did not come, and those sent to the click that it did not take."
  [clicks]
  (let [questions (for [click clicks move (:moves click)
                        :let [question (get-in move [:seats :question])]
                        :when (some? question)]
                    [question move])
        n (count questions)]
    (when (pos? n)
      (str "Asked whether a part can be done as stated: " n ". Answered \"cannot be done\": "
           (count (filter (fn [[q _]] (= :cannot-be-done (get q :answer))) questions))
           ". Unusable or unanswered: "
           (count (filter (fn [[q _]] (contains? #{:unusable :no-answer} (get q :reason))) questions))
           ". Sent with the failed attempt but not taken by the click: "
           (count (filter (fn [[q move]] (and (= :attached (get q :effect)) (not (accepted-note? move))))
                          questions))
           "."))))

(defn- review-questions-text
  "The questions a fill adds after a failed reading. Asked means sent,
   whether or not a usable answer came back."
  [clicks]
  (let [arguments (added-asked clicks :rebuttal)
        seconds (added-asked clicks :second-judge)]
    (when (pos? arguments)
      (str "After a failed reading the clicks asked the worker for "
           (ending/counted arguments "argument") " and the judge for "
           (ending/counted seconds "second reading") "."))))

(defn- questions-text [label {:keys [questions jobs tokens missing]}]
  (when (pos? jobs)
    (str (ending/counted questions (str label " question")) ", "
         (ending/counted jobs "seat job") ", "
         (when (pos? missing) "at least ") tokens " tokens. "
         (ending/counted missing "job") " not counted.")))

(defn- question-ending [click]
  (let [{:keys [kind phase refusal]} (:ending click)]
    (when (contains? #{:skim :naming} phase)
      (case kind
        :no-verdict :unanswered
        :unmeasured :unmeasured
        :refused (if (contains? #{:invalid-skim-check :invalid-naming-check} refusal)
                   :check-refused :other-refusal)
        nil))))

(defn- different-lists? [click]
  (let [{:keys [wide ordinary]} (:skim click)]
    (and wide ordinary
         (not= (select-keys wide [:kind :mission]) (select-keys ordinary [:kind :mission])))))

(defn- recorded-purpose-count? [click]
  (let [n (get-in click [:naming :awaiting-purpose])]
    (and (naming-click? click) (integer? n) (<= 0 n))))

(defn- purpose-count-text [click]
  ;; The current original field rows are not in a briefing. Use the latest
  ;; completed naming click's recorded count, with that click's date.
  (let [n (get-in click [:naming :awaiting-purpose])
        when-recorded (start-time click)]
    (str "The latest naming click recorded " (ending/counted n "mission")
         " waiting for the operator to say what "
         (if (= 1 n) "it is for" "they are for")
         (if (= Instant/MIN when-recorded) ". Its date is missing."
             (str " at " when-recorded ".")))))

(defn- questions-summary [clicks]
  (let [skims (vec (mapcat skim-records clicks))
        names (vec (keep naming-record clicks))
        stops (frequencies (keep question-ending clicks))
        disagreements (count (filter different-lists? clicks))
        latest (some (fn [click] (when (recorded-purpose-count? click) click)) clicks)
        lines [(questions-text "skim" (question-jobs skims :reader))
               (questions-text "naming" (question-jobs names :proposer))
               (when (seq stops)
                 (str "Clicks that stopped at a question before work. "
                      (get stops :unanswered 0) " without an answer, "
                      (get stops :unmeasured 0) " with unmeasured cost, "
                      (get stops :check-refused 0) " with a refused check."
                      (when (contains? stops :other-refusal)
                        (str " Other refusals " (:other-refusal stops) "."))))
               (when (pos? disagreements)
                 (str "The two mission lists differed in " (ending/counted disagreements "click") "."))
               (when latest (purpose-count-text latest))]]
    (when-let [lines (seq (remove nil? lines))]
      (str/join "\n" (cons "Questions before work" lines)))))

(defn- run-text [{:keys [start end clicks reason class message] limit :count}]
  (str "Run started " start (when end (str " and ended " end)) ".\n"
       (ending/counted limit "click") " requested. " (count clicks) " ran. "
       (case reason
         :count "The run reached the requested count."
         :no-save (let [left (- limit (count clicks))]
                    (str "The click started " (:start (peek clicks)) " saved nothing; its ending is below. "
                         "The next one would start from the same saves and make the same choice, so the run stopped. "
                         (when (pos? left) (str (ending/counted left "click") " not run. "))
                         "This rule belongs to the launcher, not to the Lean."))
         :unreadable-saves "The run stopped because the saves could not be read after the click."
         :exception (str "The run stopped after an exception. " class (when message (str " [" message "]")))
         (if (empty? clicks)
           "The run ended before its first click. It did not end by itself."
           "The run did not end by itself."))))

(defn- ending-fuel [click]
  (get-in click [:ending :fuel]))

(defn- ending-plans-compared [click]
  (get-in click [:ending :plans-compared]))

(defn- fuel-summary-text [clicks]
  (let [given (vec (sort (distinct (keep ending-fuel clicks))))
        largest (reduce max -1 (keep ending-plans-compared clicks))]
    (when (seq given)
      (let [single? (= 1 (count given))
            lines (:lines (fuel-page/fuel-lines (get given 0) []))]
        (str (if single? (get lines 0)
                 (str "The numbers of plans allowed were " (str/join ", " given) "."))
             "\n"
             (if (neg? largest) "None of these clicks searched plans."
                 (str "The most plans any choice in these clicks compared was " largest "."))
             "\n"
             (if single? (get lines 2)
                 "No count yet comes from a mission really worked on. The allowances are provisional."))))))

(defn- occasion-count-text [counts]
  (str (ending/counted (get counts :needed) "step") " needed.\n"
       (str/join "\n"
                 (for [outcome [:alone :with-help :still-open :withdrawn-or-superseded :help-unknown]]
                   (str "- " (get counts outcome) " — " (occasion/outcome-words outcome))))))

(defn- occasion-total [missions]
  {:pre [(vector? missions)]}
  (let [n (count missions)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i needed 0 alone 0 helped 0 open 0 ended 0 unknown 0]
      (if (= n i)
        {:needed needed :alone alone :with-help helped :still-open open
         :withdrawn-or-superseded ended :help-unknown unknown}
        (let [counts (get (get missions i) :counts)]
          (recur (inc' i) (+' needed (get counts :needed))
                 (+' alone (get counts :alone)) (+' helped (get counts :with-help))
                 (+' open (get counts :still-open)) (+' ended (get counts :withdrawn-or-superseded))
                 (+' unknown (get counts :help-unknown))))))))

(defn- occasion-step-text [need]
  (let [scope (get need :scope)
        step (case (get need :kind)
               :fit "A fit was needed"
               :typing "A statement was needed"
               :work "Work was needed"
               "A step was needed")]
    (if (= :row (get scope 0))
      (str step " for hole “" (get scope 1) "”")
      step)))

(defn- occasion-detail-text [log period id]
  (let [o (occasion/first-opening log id)
        closing (occasion/first-close log o (get period :cutoff))
        disposition (get closing :disposition)]
    (cond
      (nil? closing) (str "- " (occasion-step-text (get o :need)) " and is still open.")
      (= :superseded (get disposition 0))
      (str "- " (occasion-step-text (get o :need)) " and was superseded. " (get disposition 1))
      :else nil)))

(defn- occasions-text [{:keys [date missions]}]
  (when (seq missions)
    (let [period {:start 0 :end-exclusive (inc' date) :cutoff date}
          exclusions (filterv (fn [item] (some? (get item :refusal))) missions)
          readable (filterv (fn [item] (some? (get item :value))) missions)
          by-mission (mapv (fn [item]
                             (let [log (get-in item [:value :log])]
                               {:mission (get item :mission)
                                :counts (occasion/counts log period)
                                :details (into [] (keep #(occasion-detail-text log period %))
                                               (occasion/cohort log period))}))
                           readable)
          totals (when (seq by-mission) (occasion-total by-mission))]
      (str/join
       "\n"
       (concat ["## Needed steps"
                "These counts cover the whole record up to the time of this briefing."
                "The record covers only missions that clicks worked on."
                ;; The keeper leaves coverage unknown. Lean allows the caller
                ;; to supply a check, but progress never waits for one here.
                "Nobody has checked which steps were done without help. You may check, and nothing waits for that."
                (if totals
                  (str "\n**Total**"
                       (when (seq exclusions) " (excluding unreadable records)")
                       "\n" (occasion-count-text totals))
                  "\nThere are no readable occasion records to total.")]
               (for [{:keys [mission counts details]} by-mission]
                 (str "\n**" mission "**\n" (occasion-count-text counts)
                      (when (seq details) (str "\n" (str/join "\n" details)))
                      (when (pos? (get counts :still-open))
                        "\nThe record does not say whether these open steps are still offered.")))
               (for [{:keys [mission refusal]} exclusions]
                 (str "\nCould not read the needed steps for " mission " (" (pr-str refusal) ").")))))))

(defn- moves-of [click]
  (get click :moves))

(defn- offers-total [moves]
  {:pre [(vector? moves)]}
  (let [n (count moves)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i requests 0 judged 0 not-judged 0 refused 0]
      (if (= i n)
        {:requests requests :judged judged :not-judged not-judged :refused refused}
        (let [report (get (get moves i) :offers)]
          (cond
            (nil? report) (recur (inc' i) requests judged not-judged refused)
            (= :refused (get report :status))
            (recur (inc' i) (inc' requests) judged not-judged (inc' refused))
            :else (recur (inc' i) (inc' requests) (+' judged (count (get report :judged)))
                         (+' not-judged (count (get report :not-judged))) refused)))))))

(defn- offers-total-text [clicks]
  (let [counts (offers-total (into [] (mapcat moves-of) clicks))
        requests (get counts :requests)
        refused (get counts :refused)]
    (when (pos? requests)
      (str (ending/counted requests "fit request") " with an offers file. "
           (ending/counted (get counts :judged) "pattern") " judged. "
           (ending/counted (get counts :not-judged) "pattern") " offered but not judged. "
           "Offered but not judged counts a pattern again at each request."
           (when (pos? refused)
             (str " The pattern counts exclude " (ending/counted refused "unreadable or refused record") "."))))))

(defn page
  "Render only the supplied clicks, newest first. Outside Lean. Optional :run
   supplies the checkpoint and :field the final reading. Optional :merge-status
   maps [repository commit] to :merged, :not-merged or :unknown at briefing time.
   Optional :machine supplies costs and preferences for answerMachine.
   Optional :occasions supplies a date and per-mission occasion file reads."
  [{:keys [clicks merge-status field run machine occasions]}]
  (if (and (empty? clicks) (nil? run))
    "No clicks were supplied for this briefing."
    (let [ordered (sort-by (juxt start-time :directory) #(compare %2 %1) clicks)
          times (into {} (map (juxt :directory identity)) (:clicks run))
          summaries (mapv #(merge % (changes %) {:timing (get times (:directory %))}) ordered)
          current (remove :old? summaries)
          saves (latest-saves (vec (keep written-history summaries)))]
      (str/join "\n\n"
                (remove nil? (concat [(when run (run-text run))
                                      (when (seq clicks)
                                        (if (seq current)
                           (str (totals current)
                                (when (not= (count current) (count clicks))
                                  "\nOlder forms are excluded from these counts."))
                           (str (ending/counted (count clicks) "click") " in older forms. Results cannot be counted.")))
                         (when (seq current) (decisions current merge-status))
                         (when (some verdict-shown? current) "No choice reads your verdict yet.")
                         (patterns-text saves)
                         (draft-limit-text saves)
                         (unlevelled-reviews-text saves)
                         (skim-summaries summaries)
                         (questions-summary current)
                         (offers-total-text current)
                         (fuel-summary-text current)
                         (review-questions-text current)
                         (part-questions-text current)
                         (answers-text machine summaries)
                         (occasions-text occasions)
                         (machine-learning-text (newest-tables summaries))]
                        (map #(click-text % merge-status) summaries)
                        [(when field (field-text field))
                         (if run
                           "The records do not say how old the mission field and ranking were."
                           "The records do not say when each click ended or how old the mission field and ranking were.")]))))))
