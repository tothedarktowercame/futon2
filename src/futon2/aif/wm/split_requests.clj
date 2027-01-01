(ns futon2.aif.wm.split-requests
  "Pure draft and review questions for LifecycleSplit at dd80d94311.
   Lean does not specify how a question reaches a seat. Nothing is sent
   or applied here. LifecycleSplit.Valid and the rise test belong to the
   split checker, which also decides what to do with a negative answer.
   Claude-67's provisional ruling 53 (2026-12-31) adds blueprint reading
   and the judge's comments outside Lean. Neither enters approval or scoring."
  (:require [clojure.set :as set]
            [clojure.string :as str]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.pattern-catalogue :as library]
            [futon2.aif.wm.seat-requests :as seats])
  (:import [java.nio.charset StandardCharsets]))

(defn- part-text [{:keys [id statement goal resolver needs]}]
  (str "Part " id "\n"
       "Statement: " statement "\n"
       "Facts to deliver: " (str/join ", " (map pr-str goal)) "\n"
       "Who is to do it: " (if (= :operator (:kind resolver)) "the operator" (:identity resolver)) "\n"
       (when (seq needs) (str "Needs: " (str/join ", " needs) "\n"))))

(defn- blueprint-reading [catalogue]
  (->> (:patterns catalogue)
       (filter #(str/starts-with? (:id %) "blueprints/"))
       (sort-by :id)
       (mapv #(select-keys % [:id :hash :path]))))

(defn- blueprint-text [reading instruction]
  (when (seq reading)
    (str instruction "\n"
         "Pattern library: " library/default-library-root "\n"
         "Each pattern and its file in that directory:\n"
         (str/join "\n" (map (fn [{:keys [id path]}] (str id " — " path)) reading))
         "\n\n")))

(defn- review-reading [ids catalogue]
  (let [by-id (into {} (map (juxt :id identity)) (:patterns catalogue))]
    (if-let [missing (some #(when-not (contains? by-id %) %) ids)]
      {:refusal :missing-blueprint :pattern-id missing}
      (mapv #(select-keys (by-id %) [:id :hash :path]) ids))))

(defn- passage-line
  "LifecycleSplit.sourceText and citedAt at dd80d94311. Each span is
   relative to the selected source. Keep the saved trail out of the request."
  [mission-id saved {:keys [parent text source]} [fact span]]
  (let [place (get source fact)
        content (split/source-text saved parent text place)]
    (if-not (string? content)
      {:refusal :source-text :fact fact}
      (if-let [passage (seats/passage (.getBytes ^String content StandardCharsets/UTF_8) span)]
        (str (seats/wanted-fact-text mission-id fact) " — "
             (case (first place)
               :mission "in the mission"
               :statement "in an earlier statement of this hole"
               :words "in the judge's words about an earlier statement"
               :condition "in the list of conditions"
               :reason "in a worker's reason for not doing it")
             ":\n" passage)
        {:refusal :citation :fact fact}))))

(defn- question [{:keys [proposal to blueprints] :as request} passages]
  (str (seats/context request)
       "Read only. Change nothing except one new note of your own under /home/joe/storage/"
       to "/ explaining your judgment. A no is as good an answer as a yes.\n\n"
       "Assembly: " (:assembly proposal) "\n"
       ;; approved asks that the review name this pattern, so the judge is told it.
       (when-let [[id] (:pattern (first (:fit proposal)))]
         (str "The pattern this split was drafted from: " id
              ". Whether it fits is a separate question; do not judge it here.\n"))
       "If every part were done as stated, would the hole's present statement be met, "
       "in the way this text says?\n\n"
       (when (seq passages)
         (str "Passages this split rests on:\n" (str/join "\n" passages) "\n\n"))
       (str/join "\n" (map part-text (:parts proposal))) "\n"
       (blueprint-text blueprints
                       (str "Read these patterns about splitting before you answer. "
                            "Say in words which of them this split fails, if any. "
                            "This does not decide your other answers."))
       "For each part, answer both questions in order.\n"
       seats/adequacy-question
       "Can this part be done as it is stated, now, with what exists? Look before you answer. "
       "If it needs other parts, take those as done.\n\n"
       seats/collected
       "Reply with exactly one fenced edn block containing one map with exactly these keys:\n"
       ":text-sha256 the hash of the mission bytes you read, a string\n"
       ":assembly :adequate or :inadequate\n"
       ":parts a vector in the order listed, one map per part with exactly these keys:\n"
       "  :id the part's id, a string\n"
       "  :adequacy :adequate or :inadequate\n"
       "  :can-be-done true or false\n"
       ":fails a vector of {:pattern id :words reason} maps, one per listed pattern the split fails. "
       "Use the pattern id and a nonblank string in your own words. Give [] if none.\n"
       ":receipt the path of your note, a nonblank string"))

(defn split-review-request
  "Ask one independent seat about an unreviewed assembly and its parts.
   The saved state supplies the texts named by Proposal.source at dd80d94311.
   Only the blueprints given to the drafter are shown to the judge."
  [mission-id benefits titles reading saved {:keys [parent proposer review parts] :as proposal}
   catalogue seat-id]
  (cond
    (not (and (seats/written? seat-id) (seats/written? proposer))) {:refusal :unnamed-seat}
    (= proposer seat-id) {:refusal :same-seat}
    (or (some? review) (some #(or (some? (:vote %)) (some? (:feasibility %))) parts))
    {:refusal :already-reviewed}
    :else
    (let [blueprints (review-reading (:blueprints proposal) catalogue)
          passages (mapv (partial passage-line mission-id saved proposal) (:cite (first (:fit proposal))))]
      (or (when (:refusal blueprints) blueprints)
          (some #(when (:refusal %) %) passages)
          (let [request (assoc (seats/row-context mission-id benefits titles reading parent)
                               :kind :split-review :to seat-id :proposal proposal :blueprints blueprints)]
            (assoc request :prompt (question request passages)))))))

(defn- part-error [part]
  (if-not (map? part)
    {:refusal :invalid-part}
    (or (seats/field-error part #{:id :adequacy :can-be-done})
        (cond
          (not (#{:adequate :inadequate} (:adequacy part))) {:refusal :invalid-adequacy}
          (not (boolean? (:can-be-done part))) {:refusal :invalid-can-be-done}))))

(defn- review-error [proposal {:keys [assembly parts receipt]}]
  (cond
    (not (#{:adequate :inadequate} assembly)) {:refusal :invalid-assembly}
    (not (seats/written? receipt)) {:refusal :blank-receipt}
    (not (vector? parts)) {:refusal :wrong-parts}
    :else
    (or (some part-error parts)
        (when (not= (mapv :id (:parts proposal)) (mapv :id parts))
          {:refusal :wrong-parts}))))

(defn- failure-error [ids failure]
  (if-not (map? failure)
    {:refusal :invalid-failure}
    (or (seats/field-error failure #{:pattern :words})
        (cond
          (not (contains? ids (:pattern failure)))
          {:refusal :unknown-pattern :pattern-id (:pattern failure)}
          (not (seats/written? (:words failure))) {:refusal :blank-words}))))

(defn- blueprint-error [reading fails]
  (if-not (vector? fails)
    {:refusal :invalid-fails}
    (let [ids (set (map :id reading))]
      (some (partial failure-error ids) fails))))

(defn- vote [evidence text pattern verdict]
  {:proposal text :pattern pattern :verdict verdict
   :evidence (assoc evidence :value (if (= :adequate verdict)
                                      :passing-witness :recorded-mismatch))})

(defn- reviewed-part [evidence part {:keys [adequacy can-be-done]}]
  (let [observation (assoc evidence :hole-id (:id part))]
    (assoc part
           :vote (vote observation (:statement part) nil adequacy)
           :feasibility (assoc observation :value (if can-be-done
                                                    :passing-witness :recorded-mismatch)))))

(defn reviewed-proposal
  "Return the proposal and exchange, or a named refusal. The measured
   cost level is supplied by the caller. A negative judgment is evidence.
   Proposal.failures at dd80d94311 records the comments, outside approval."
  [request proposal reply cost]
  (let [{:keys [proposer parent fit parts]} proposal
        {:keys [report exchange refusal] :as checked}
        (seats/checked-report request (seats/read-reply request reply)
                              #{:text-sha256 :assembly :parts :receipt :fails})]
    (cond
      (or (not= :split-review (:kind request)) (not= proposal (:proposal request)))
      {:refusal :wrong-request :exchange exchange}
      (= proposer (:agent-id exchange)) {:refusal :same-seat :exchange exchange}
      refusal checked
      :else
      ;; An invalid answer remains invalid even when the job has no measured cost.
      (if-let [error (or (review-error proposal report)
                         (blueprint-error (:blueprints request) (:fails report))
                         (cond
                           (nil? cost) {:refusal :missing-cost}
                           (not (contains? (:cost step/provisional) cost)) {:refusal :invalid-cost}))]
        (assoc error :exchange exchange)
        (let [evidence {:instrument (:instrument step/provisional)
                        :cost cost :author proposer :judge (:agent-id exchange)
                        :artifact-revision (:text-sha256 report)
                        :evidence [:external-judgment (:receipt report)]}
              review (vote (assoc evidence :hole-id (get-in parent [:hole :id]))
                           (:assembly proposal) (:pattern (first fit)) (:assembly report))]
          {:exchange exchange
           :blueprints {:given (mapv #(select-keys % [:id :hash]) (:blueprints request))
                        :fails (:fails report)}
           :proposal (assoc proposal :review review
                            :failures (str/join "\n" (for [{:keys [pattern words]} (:fails report)]
                                                        (str pattern ": " words)))
                            :parts (mapv (partial reviewed-part evidence) parts (:parts report)))})))))

(defn- earlier-statements [mission-id row-id trail]
  (let [facts-text (fn [facts]
                     (str/join "; " (map #(seats/wanted-fact-text mission-id %) (sort-by pr-str facts))))]
    (for [[tag crumb omitted _said found covered] trail
          :when (and (= :typing tag) (= row-id (get-in crumb [:before :id]))
                     (= :inadequate (get-in crumb [:observation :verdict])))
          :let [missing (set/union omitted found)]
          :when (seq missing)]
      (str "Earlier statement, judged too narrow: " (get-in crumb [:observation :proposal])
           " It left out: " (facts-text missing) "."
           (when (seq covered) (str " It would give: " (facts-text covered) "."))
           "\n"))))

(def ^:private draft-task
  (str "Divide this hole into parts that can be done and checked one at a time. "
       "Together the parts must deliver every listed item. "
       "Do not divide for its own sake: each part must be easier to do or to check than the whole. "
       "For each part write what is true when it is done, so that a seat other than the worker can check it. "
       "Say which earlier parts it needs, if any. No two parts may deliver exactly the same items, "
       "and none may deliver exactly what the whole hole or another open hole delivers. "
       "A different seat will judge whether the parts together meet the hole's statement, "
       "whether each is adequate, and whether each can be done now with what exists. "
       "If you see no such division, say so."))

(defn- operator? [parent]
  (= :operator (get-in parent [:hole :resolver :kind])))

(defn- draft-question [{:keys [mission-id row-id text parent fit facts used blueprints] :as request}
                       pattern trail]
  (let [earlier (earlier-statements mission-id row-id trail)]
    (str (seats/context request)
         "Read only. Change nothing.\n\n"
         "You fitted this pattern to this hole, and a judge agreed that it fits. "
         "It is the reason for dividing the hole.\n"
         "Pattern " (:id pattern) "\n"
         "IF: " (:if pattern) "\nHOWEVER: " (:however pattern)
         "\nBECAUSE: " (:because pattern) "\nTHEN: " (:then pattern)
         "\n\nCited passages (UTF-8 byte offsets, end exclusive):\n"
         (seats/citations text (:cite (first fit))) "\n\n"
         (seats/wanted-text mission-id facts)
         (when (seq earlier)
           (str (apply str earlier) "You may use an earlier statement for a part.\n\n"))
         "Names already taken: " (str/join ", " used) ". Give the parts new names.\n\n"
         (blueprint-text blueprints "Read these patterns about splitting before you draft.")
         draft-task "\n\n"
         (when (operator? parent) "Every part is the operator's.\n")
         seats/collected
         "Reply with exactly one fenced edn block containing one map with exactly these keys:\n"
         ":text-sha256 the hash of the mission bytes you read, a string\n"
         ":name a short name for this division, a nonblank string\n"
         ":assembly why the parts together meet the hole's statement, in words\n"
         ":parts a vector in order, one map per part with exactly these keys:\n"
         "  :id a new name, a string\n"
         "  :statement what is true when this part is done, a string\n"
         "  :delivers a vector of numbers from the list, at least one\n"
         (when-not (operator? parent) "  :who :seat or :operator\n")
         "  :needs a vector of earlier part ids, [] if none\n"
         "If there is no such division, give only :text-sha256 and :no-split, your reason in words.")))

(defn split-draft-request
  "Ask the fitter to divide a row with a statement. The ledger supplies
   the parent, goals, earlier statements and reserved names. The request
   keeps only what the draft needs, outside the transport protocol.
   This route uses mission citations only, as in Example.initial."
  [mission-id benefits titles text ledger row-id fit catalogue]
  (let [saved (:saved ledger)
        parent (first (filter #(= row-id (get-in % [:hole :id])) (get-in saved [:mission :rows])))
        reading (get-in parent [:hole :place :reading])
        [fitted verdict] fit
        pattern (some #(when (= (:pattern fitted) [(:id %) (:hash %)]) %) (:patterns catalogue))
        facts (set/union (get-in saved [:mission :want-of row-id] #{}) (get-in fitted [:square :then]))]
    (cond
      (nil? parent) {:refusal :unknown-row :row-id row-id}
      (not (seats/written? (get-in parent [:hole :typing :statement]))) {:refusal :missing-statement}
      (or (nil? fitted) (not= :fits verdict)) {:refusal :no-fit}
      (not= row-id (:row-id fitted)) {:refusal :wrong-row}
      (or (not (string? text))
          (not= (:content-sha256 reading) (get-in fitted [:reading :content-sha256])
                (host/sha256 (.getBytes ^String text StandardCharsets/UTF_8)))) {:refusal :text-hash}
      (nil? pattern) {:refusal :unknown-pattern}
      (not (seats/written? (:fitter fitted))) {:refusal :unnamed-fitter}
      (< (count facts) 2) {:refusal :too-few-facts}
      (nil? (:belief parent)) {:refusal :missing-belief}
      :else
      (let [request (assoc (seats/row-context mission-id benefits titles reading parent)
                           :kind :split-draft :to (:fitter fitted) :text text :parent parent
                           :fit fit :facts (vec (sort-by pr-str facts))
                           :used (vec (distinct (split/used ledger)))
                           :blueprints (blueprint-reading catalogue))]
        (assoc request :prompt (draft-question request pattern (:trail saved)))))))

(defn- draft-part-error [{:keys [parent facts]} part]
  (let [operator (operator? parent)
        fields (cond-> #{:id :statement :delivers :needs} (not operator) (conj :who))
        {:keys [id statement delivers who needs]} part]
    (if-not (map? part)
      {:refusal :invalid-part}
      (or (seats/field-error part fields)
          (cond
            (not (seats/written? id)) {:refusal :blank-id}
            (not (seats/written? statement)) {:refusal :blank-statement}
            (not (and (vector? delivers) (seq delivers)
                      (every? #(and (integer? %) (<= 1 % (count facts))) delivers)))
            {:refusal :invalid-delivers}
            (and (not operator) (not (#{:seat :operator} who))) {:refusal :invalid-who}
            (not (and (vector? needs) (every? string? needs))) {:refusal :invalid-needs})))))

(defn- drafted-part [{:keys [parent facts]} {:keys [id statement delivers who needs]} share]
  {:id id :statement statement :needs needs :share share
   :resolver (if (= :seat who) (get-in parent [:hole :resolver]) {:kind :operator})
   :goal (into #{} (map #(nth facts (dec %))) delivers)
   :vote nil :feasibility nil :built nil})

(defn drafted-proposal
  "Read one draft or a reason for declining. Check the reply's form only.
   LifecycleSplit.Valid checks availability, typing, prior, size, reused
   and duplicate names, repeated goals, resolver restrictions, coverage,
   fit, allocation, built work and the order of dependencies.
   Proposal at dd80d94311 names the division and its reading. On this
   route each cited fact comes from the mission, with no review yet."
  [request reply]
  (let [response (seats/read-reply request reply)
        declined? (contains? (:report response) :no-split)
        required (if declined? #{:text-sha256 :no-split} #{:text-sha256 :name :assembly :parts})
        {:keys [report refusal exchange] :as checked} (seats/checked-report request response required)
        {:keys [name assembly parts no-split]} report]
    (cond
      refusal checked
      declined? (if (seats/written? no-split)
                  {:no-split no-split :exchange exchange}
                  (assoc checked :refusal :blank-no-split))
      (not (seats/written? name)) (assoc checked :refusal :blank-name)
      (not (seats/written? assembly)) (assoc checked :refusal :blank-assembly)
      (not (vector? parts)) (assoc checked :refusal :invalid-parts)
      :else
      (if-let [error (some (partial draft-part-error request) parts)]
        (merge checked error)
        (let [shares (split/shares (get-in request [:parent :belief]) (count parts))]
          {:proposal (assoc (select-keys request [:parent :text :fit])
                            :proposer (:agent-id exchange) :name name :assembly assembly :review nil
                            :source (zipmap (keys (:cite (first (:fit request)))) (repeat [:mission]))
                            :blueprints (mapv :id (:blueprints request)) :failures ""
                            :parts (mapv (partial drafted-part request) parts shares))
           :exchange exchange})))))
