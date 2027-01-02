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
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.pattern-catalogue :as library]
            [futon2.aif.wm.seat-requests :as seats])
  (:import [java.nio.charset StandardCharsets]))

(defn- new-item-text [saved proposal]
  (let [items (split/new-names saved proposal)]
    (when (seq items)
      (str "New items, not in the mission file:\n"
           (str/join "\n" (sort-by str items)) "\n"))))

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

(defn- statement-reason? [saved source]
  (and (= :reason (first source))
       (= :fill (get-in saved [:trail (get source 1) 0]))))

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
               :reason (if (statement-reason? saved place)
                         "in a judge's reason for finding the statement at fault"
                         "in a worker's reason for not doing it"))
             ":\n" passage)
        {:refusal :citation :fact fact}))))

(defn- question [{:keys [proposal to blueprints] :as request} passages saved]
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
       (new-item-text saved proposal)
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
            (assoc request :prompt (question request passages saved)))))))

(defn- part-error [part]
  {:pre []}
  (cond
    (not (map? part)) {:refusal :invalid-part}
    (not= (set (keys part)) #{:id :adequacy :can-be-done})
    (seats/key-reason part #{:id :adequacy :can-be-done})
    (not (contains? #{:adequate :inadequate} (:adequacy part))) {:refusal :invalid-adequacy}
    (not (boolean? (:can-be-done part))) {:refusal :invalid-can-be-done}
    :else nil))

(defn- part-id [part]
  (:id part))

(defn- review-error [proposal {:keys [assembly parts receipt]}]
  {:pre [(map? proposal)]}
  (cond
    (not (contains? #{:adequate :inadequate} assembly)) {:refusal :invalid-assembly}
    (not (seats/written? receipt)) {:refusal :blank-receipt}
    (not (vector? parts)) {:refusal :wrong-parts}
    :else
    (or (some part-error parts)
        (when (not= (mapv part-id (:parts proposal)) (mapv part-id parts))
          {:refusal :wrong-parts}))))

(defn- failure-error [ids failure]
  {:pre [(set? ids)]}
  (cond
    (not (map? failure)) {:refusal :invalid-failure}
    (not= (set (keys failure)) #{:pattern :words})
    (seats/key-reason failure #{:pattern :words})
    (not (contains? ids (:pattern failure)))
    {:refusal :unknown-pattern :pattern-id (:pattern failure)}
    (not (seats/written? (:words failure))) {:refusal :blank-words}
    :else nil))

(defn- blueprint-id [pattern]
  (:id pattern))

(defn- blueprint-error [reading fails]
  {:pre [(vector? reading)]}
  (if (not (vector? fails))
    {:refusal :invalid-fails}
    (let [ids (set (mapv blueprint-id reading))]
      (some (fn [failure] (failure-error ids failure)) fails))))

(defn- vote [evidence text pattern verdict]
  {:proposal text :pattern pattern :verdict verdict
   :evidence (assoc evidence :value (if (= :adequate verdict)
                                      :passing-witness :recorded-mismatch))})

(defn- reviewed-part [evidence part answer]
  {:pre [(map? evidence) (map? part) (map? answer)]}
  (let [observation (assoc evidence :hole-id (:id part))
        judgment (vote observation (:statement part) nil (:adequacy answer))
        feasibility (assoc observation :value (if (:can-be-done answer)
                                               :passing-witness :recorded-mismatch))]
    (assoc (assoc part :vote judgment) :feasibility feasibility)))

(defn- reviewed-parts [evidence parts answers]
  {:pre [(vector? parts) (vector? answers) (= (count parts) (count answers))]}
  (let [i 0]
    ^{:decreases (-' (count parts) i)}
    (loop [i i result []]
      (if (= i (count parts))
        result
        (recur (inc' i) (conj result (reviewed-part evidence (get parts i) (get answers i))))))))

(defn- blueprint-key [pattern]
  (select-keys pattern [:id :hash]))

(defn- failure-line [failure]
  (str (:pattern failure) ": " (:words failure)))

(defn- review-refusal [request proposal response cost]
  {:pre [(map? request) (map? proposal) (map? response)]}
  (let [report (:report response)]
    (cond
      (or (not= :split-review (:kind request)) (not= proposal (:proposal request)))
      {:refusal :wrong-request}
      (= (:proposer proposal) (get-in response [:exchange :agent-id])) {:refusal :same-seat}
      (:refusal response) response
      (not (map? report)) {:refusal :unreadable}
      (not= (set (keys report)) #{:text-sha256 :assembly :parts :receipt :fails})
      (assoc (seats/key-reason report #{:text-sha256 :assembly :parts :receipt :fails}) :report report)
      (not= (:text-sha256 report) (get-in request [:reading :content-sha256]))
      {:refusal :text-hash :report report}
      :else
      (or (review-error proposal report)
          (blueprint-error (:blueprints request) (:fails report))
          (when (and (some? cost) (not (contains? (:cost step/provisional) cost)))
            {:refusal :invalid-cost})))))

(defn reviewed-proposal
  "Return the proposal and exchange, or a named refusal. A negative judgment
   is evidence. LifecycleFillCostLabel at 3335d493f1 and the ruling of
   15:02 UTC 1 January 2027: the review job supplies one level or none.
   Proposal.failures at dd80d94311 records comments outside approval."
  [request proposal reply cost]
  {:pre [(map? request) (map? proposal) (map? reply)]}
  (let [response (seats/read-reply request reply)
        exchange (:exchange response)
        report (:report response)
        error (review-refusal request proposal response cost)]
    (if error
      (assoc error :exchange exchange)
      ;; Do not let anything new read these levels without revisiting
      ;; claude-67's ruling of 15:02 UTC 1 January 2027. For the votes and
      ;; assembly review there is no theorem, only V-LEAN-152 and V-LEAN-153.
      ;; Keep the measured record's existing field order on disk.
      (let [base {:instrument (:instrument step/provisional)}
            labelled (if (nil? cost) base (assoc base :cost cost))
            author (assoc labelled :author (:proposer proposal))
            judge (assoc author :judge (:agent-id exchange))
            revision (assoc judge :artifact-revision (:text-sha256 report))
            evidence (assoc revision :evidence [:external-judgment (:receipt report)])
            review (vote (assoc evidence :hole-id (get-in proposal [:parent :hole :id]))
                         (:assembly proposal) (:pattern (first (:fit proposal))) (:assembly report))
            parts (reviewed-parts evidence (:parts proposal) (:parts report))
            failures (str/join "\n" (mapv failure-line (:fails report)))
            judged (assoc (assoc (assoc proposal :review review) :failures failures) :parts parts)]
        {:exchange exchange
         :blueprints {:given (mapv blueprint-key (:blueprints request)) :fails (:fails report)}
         :proposal judged}))))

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

(defn- allowance-text [saved]
  (let [limit (split/spare-names)
        left (-' limit (count (split/reserved-names saved)))]
    (if (pos? left)
      (str "This mission may still add " left (if (= left 1) " new item. " " new items. ")
           "For an intermediate result on no list, use :new alone as :delivers. "
           "The part's own statement is the new item. ")
      (str "This mission has already added its "
           (if (= limit 1) "one new item" (str limit " new items"))
           ". Do not use :new. If the hole cannot be divided without one, say so. "))))

(defn- whole-goal-text [saved row-id]
  (let [goal (get-in saved [:mission :want-of row-id])
        ancestors (split/ancestral-goals {:saved saved} row-id)]
    (if (contains? (set ancestors) goal)
      "No item may deliver exactly what the whole hole delivers, because a hole above this one was to deliver the same. "
      "Only the last part may deliver exactly what the whole hole delivers, and only if it needs an earlier part of this division. ")))

(defn- draft-task [whole saved row-id]
  (str "Divide this hole into parts that can be done and checked one at a time. "
       "Together the parts must deliver every listed item. "
       "Do not divide for its own sake: each part must be easier to do or to check than the whole. "
       "For each part write what is true when it is done, so that a seat other than the worker can check it. "
       "Say which earlier parts it needs, if any. No two parts may deliver exactly the same items, "
       "and none may deliver exactly what another open hole delivers. "
       (whole-goal-text saved row-id)
       (allowance-text saved)
       "A different seat will judge whether the parts together meet " whole ", "
       "whether each is adequate, and whether each can be done now with what exists. "
       "If you see no such division, say so."))

(defn- operator? [parent]
  (= :operator (get-in parent [:hole :resolver :kind])))

(defn- draft-ending [{:keys [parent used blueprints row-id]} whole fit-fields saved]
  (str "Names already taken: " (str/join ", " used) ". Give the parts new names.\n\n"
       (blueprint-text blueprints "Read these patterns about splitting before you draft.")
       (draft-task whole saved row-id) "\n\n"
       (when (operator? parent) "Every part is the operator's.\n")
       seats/collected
       "Reply with exactly one fenced edn block containing one map with exactly these keys:\n"
       ":text-sha256 the hash of the mission bytes you read, a string\n"
       fit-fields
       ":name a short name for this division, a nonblank string\n"
       ":assembly why the parts together meet " whole ", in words\n"
       ":parts a vector in order, one map per part with exactly these keys:\n"
       "  :id a new name, a string\n"
       "  :statement what is true when this part is done, a string\n"
       "  :delivers a vector of numbers from the list, at least one, or :new alone if allowed\n"
       (when-not (operator? parent) "  :who :seat or :operator\n")
       "  :needs a vector of earlier part ids, [] if none\n"
       "If there is no such division, give only :text-sha256 and :no-split, your reason in words."))

(defn- draft-question [{:keys [mission-id row-id text fit facts] :as request}
                       pattern saved]
  (let [earlier (earlier-statements mission-id row-id (:trail saved))]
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
         (draft-ending request "the hole's statement" nil saved))))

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
      (nil? (:belief parent)) {:refusal :missing-belief}
      :else
      (let [request (assoc (seats/row-context mission-id benefits titles reading parent)
                           :kind :split-draft :to (:fitter fitted) :text text :parent parent
                           :fit fit :facts (vec (sort-by pr-str facts))
                           :used (vec (distinct (split/used ledger)))
                           :blueprints (blueprint-reading catalogue))]
        (assoc request :prompt (draft-question request pattern saved))))))

(defn- draft-part-error [{:keys [parent facts]} part]
  (let [operator (operator? parent)
        {:keys [id statement delivers who needs]} part]
    (if-not (map? part)
      {:refusal :invalid-part}
      (or (when-not (if operator
                      (= (set (keys part)) #{:id :statement :delivers :needs})
                      (= (set (keys part)) #{:id :statement :delivers :needs :who}))
            (seats/key-reason part (if operator #{:id :statement :delivers :needs}
                                       #{:id :statement :delivers :needs :who})))
          (cond
            (not (seats/written? id)) {:refusal :blank-id}
            (not (seats/written? statement)) {:refusal :blank-statement}
            (not (or (= :new delivers)
                     (and (vector? delivers) (seq delivers)
                          (every? #(and (integer? %) (<= 1 % (count facts))) delivers))))
            {:refusal :invalid-delivers}
            (and (not operator) (not (#{:seat :operator} who))) {:refusal :invalid-who}
            (not (and (vector? needs) (every? string? needs))) {:refusal :invalid-needs})))))

(defn- drafted-part [{:keys [parent facts]} {:keys [id statement delivers who needs]} share]
  {:id id :statement statement :needs needs :share share
   :resolver (if (= :seat who) (get-in parent [:hole :resolver]) {:kind :operator})
   :goal (if (= :new delivers) #{statement}
             (into #{} (map #(nth facts (dec' %))) delivers))
   :vote nil :feasibility nil :built nil})

(defn- read-draft [request reply first?]
  (let [response (seats/read-reply request reply)
        declined? (contains? (:report response) :no-split)
        none? (and (seq (:in-hand request)) (contains? (:report response) :none-fits))
        {:keys [report exchange]} response
        checked (cond
                  (:refusal response) response
                  (not (and (map? report)
                            (cond
                              declined? (= (set (keys report)) #{:text-sha256 :no-split})
                              none? (= (set (keys report)) #{:text-sha256 :none-fits})
                              first? (= (set (keys report))
                                        #{:text-sha256 :name :assembly :parts :pattern-id :square :cite})
                              :else (= (set (keys report)) #{:text-sha256 :name :assembly :parts}))))
                  (merge response
                         (seats/key-reason report
                                           (cond
                                             declined? #{:text-sha256 :no-split}
                                             none? #{:text-sha256 :none-fits}
                                             first? #{:text-sha256 :name :assembly :parts
                                                      :pattern-id :square :cite}
                                             :else #{:text-sha256 :name :assembly :parts})))
                  (not= (:text-sha256 report) (get-in request [:reading :content-sha256]))
                  (assoc response :refusal :text-hash)
                  :else response)
        refusal (:refusal checked)
        {:keys [name assembly parts no-split]} report]
    (cond
      refusal checked
      none? (if (seats/written? (:none-fits report))
              {:answer [:none-fits {:tension (:none-fits report) :fitter (:agent-id exchange)
                                    :text-hash (:text-sha256 report)}]
               :exchange exchange}
              (assoc checked :refusal :blank-tension))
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
          (assoc checked :draft
                 (assoc (select-keys request [:parent :text])
                        :proposer (:agent-id exchange) :name name :assembly assembly :review nil
                        :blueprints (mapv :id (:blueprints request)) :failures ""
                        :parts (mapv (partial drafted-part request) parts shares))))))))

(defn drafted-proposal
  "Read one draft or a reason for declining. Check the reply's form only.
   LifecycleSplit.Valid checks availability, typing, prior, size, reused
   and duplicate names, repeated goals, resolver restrictions, coverage,
   fit, allocation, built work and the order of dependencies.
   Proposal at dd80d94311 names the division and its reading. On this
   route each cited fact comes from the mission, with no review yet."
  [request reply]
  (let [{:keys [draft exchange] :as result} (read-draft request reply false)
        fit (:fit request)]
    (if draft
      {:proposal (assoc draft :fit fit
                        :source (zipmap (keys (:cite (first fit))) (repeat [:mission])))
       :exchange exchange}
      result)))

(defn- trail-sources [index entry]
  (case (first entry)
    :conditions (map #(vector :condition index %) (range (count (:conditions (get entry 1)))))
    :typing [[:statement index] [:words index]]
    :not-done [[:reason index]]
    :fill (if (= :statement (get-in entry [6 :review :diagnosis :fault]))
            [[:reason index]] [])
    []))

(defn- ticked-source? [saved source]
  (and (= :condition (first source))
       (true? (get-in saved [:trail (get source 1) 1 :conditions (get source 2) :ticked]))))

(defn- source-list [saved row text singleton?]
  (let [sources (into [] cat (map-indexed trail-sources (:trail saved)))]
    (into [{:source [:mission] :text text}]
          (keep (fn [source]
                  (let [content (split/source-text saved row text source)]
                    (when (and (not (and singleton? (ticked-source? saved source)))
                               (or (seats/written? content)
                                   (and (string? content) (statement-reason? saved source))))
                      {:source source :text content}))))
          sources)))

(defn- source-label [saved [kind _ index :as source] singleton?]
  (case kind
    :statement (if singleton? "an earlier statement of this hole, judged inadequate"
                   "an earlier statement of this hole, judged too narrow")
    :words "the judge's words about it"
    :condition (str "item " (inc index) " of the list of conditions")
    :reason (if (statement-reason? saved source)
              "a judge's reason for finding the statement at fault"
              "a worker's reason for not doing it")))

(defn- source-lines [saved texts singleton?]
  (str "Text 1: the mission file named above. Read it there.\n"
       (apply str
              (for [[i {:keys [source text]}] (map-indexed vector (rest texts))]
                (let [n (+ i 2)]
                  (str "Text " n ": " (source-label saved source singleton?) "\n"
                       text "\nEnd of text " n ".\n"))))))

(def ^:private first-fit-fields
  (str ":pattern-id the id of one pattern from the library, a string\n"
       ":square a map with exactly :if, :however and :because, each a set of short strings. "
       "Give at least one fact under :however. Leave out :then.\n"
       ":cite a map from every fact in those three sets, and no other, to "
       "{:text n :words \"the passage exactly as it stands\"}. "
       "Use the text number and quote enough that the passage stands only once in that text.\n"))

(defn- reviewed-names [saved row-id]
  (let [names (concat (map #(get-in % [:proposal :name]) (:splits saved))
                      (keep (fn [[tag action]]
                              (when (and (= :rejected tag) (vector? action) (= :split-by (first action)))
                                (nth action 2 nil)))
                            (:trail saved)))]
    (filter #(split/reviewed-name? saved row-id %) (distinct names))))

(defn- request-row [rows row-id i]
  {:pre [(vector? rows) (integer? i) (<= 0 i)]}
  (when (< i (count rows))
    (let [row (nth rows i)]
      (if (= row-id (get-in row [:hole :id]))
        row
        (recur rows row-id (inc' i))))))

(defn- ask-parent [saved row]
  {:pre [(map? saved) (map? row)]}
  (if (= :typed (get-in row [:hole :typing :kind]))
    row
    (split/from-list row (split/parent-statement saved row))))

(defn- goal-line [n fact mission-id met]
  (str n ". " (seats/wanted-fact-text mission-id fact)
       (if (contains? met fact) " (already met)" " (still owed)")))

(defn- numbered-goal [{:keys [mission-id typing met]} facts]
  (if (= :typed (:kind typing))
    (let [size (count facts)]
      (str "What this hole has to deliver:\n"
           (str/join "\n" (mapv goal-line (range 1 (inc' size)) facts
                               (repeat size mission-id) (repeat size met)))
           "\n\n"))
    (seats/wanted-text mission-id facts)))

(defn- fact-words [mission-id facts]
  (str/join "; " (mapv seats/wanted-fact-text (repeat (count facts) mission-id)
                       (sort-by pr-str facts))))

(defn- fit-in-hand-text [mission-id owed pair]
  (let [note (get pair 0)
        given (get pair 1)]
    (str "Pattern " (get-in note [:pattern 0]) "\n"
         "Proposed statement: " (:statement note) "\n"
         "It would give: " (fact-words mission-id given) ".\n"
         "Still owed and left out: " (fact-words mission-id (set/difference owed given)) ".\n")))

(defn- in-hand-text [{:keys [mission-id in-hand owed]}]
  (when (seq in-hand)
    (let [n (count in-hand)]
      (str "Another seat judged that each of these patterns fits this hole. "
           "Nobody has judged the statement. A fit like this can serve as one part. "
           "You need not use it. These notes are not texts you may cite.\n\n"
           (str/join "\n" (mapv fit-in-hand-text (repeat n mission-id) (repeat n owed) in-hand))
           "\n"))))

(defn- statement-reason-present? [saved texts i]
  {:pre [(vector? texts) (integer? i) (<= 0 i) (<= i (count texts))]
   :decreases (-' (count texts) i)}
  (and (< i (count texts))
       (or (statement-reason? saved (get-in texts [i :source]))
           (recur saved texts (inc' i)))))

(defn- first-question [{:keys [typing facts texts] :as request} reviewed saved single-miss?]
  (let [typed? (= :typed (:kind typing))
        singleton? (and (not typed?) (= 1 (count facts)))]
    (str (if (or singleton? (seq (:in-hand request)))
           (str (seats/mission-context request) "The hole is " (:row-id request) ".\n")
           (seats/context request))
         "Read only. Change nothing.\n\n"
         (cond
           typed? (str "The whole is the statement above. "
                (if (statement-reason-present? saved texts 0)
                  "A judge found the statement at fault. "
                  "A worker reported \"not done\". You may cite the worker's reason below. ")
                "All the numbered facts are needed, "
                "including those already met. A part may carry a fact already met.\n")
           singleton? "The mission file states one condition that is still open. It is the statement of this hole.\n"
           :else (str "There is no accepted statement for this hole. The whole is the list of conditions "
                "from the mission file, including those marked done. The numbered items below "
                "are the ones still to be met.\n"))
         (when single-miss?
           "What was tried gives nothing of what this hole has to deliver.\n")
         (numbered-goal request facts)
         (in-hand-text request)
         "You may cite these texts.\n" (source-lines saved texts singleton?) "\n"
         "Pattern library: " library/default-library-root "\n"
         "Find one pattern that fits this hole. Show how the passages speak to IF, HOWEVER and BECAUSE. "
         "Here THEN stands for everything in the numbered list. Take a pattern only if its THEN, "
         (if (or typed? singleton?)
           "read for this hole, says that the statement would be true once the parts are done. "
           "read for this hole, says that the whole list would be so once the parts are done. ")
         "One other seat will judge whether the pattern fits on these passages.\n\n"
         (when (seq reviewed)
           (str "Do not reuse these names of divisions already reviewed for this hole: "
                (str/join ", " (map pr-str reviewed)) ".\n"))
         (draft-ending request (if (or typed? singleton?) "the whole statement" "the whole list of conditions")
                       first-fit-fields saved)
         (when (seq (:in-hand request))
           (str "\nIf no pattern fits the whole hole, give only :text-sha256 and :none-fits, "
                "a nonblank string stating the tension in the mission in words.")))))

(defn first-split-request
  "Ask for a division under LifecycleSplit.canAsk and askParent at 0ddd4f56ba.
   Offer only texts read by sourceText.
   The question and the way a seat quotes a passage are outside Lean."
  [mission-id benefits titles text ledger row-id view catalogue seat-id]
  {:pre [(map? ledger) (map? view)]}
  (let [saved (:saved ledger)
        row (request-row (get-in saved [:mission :rows] []) row-id 0)
        reading (get-in row [:hole :place :reading])
        facts (get-in saved [:mission :want-of row-id])
        allowed (when row (split/can-ask? view saved row))
        in-hand (when row (click/in-hand-parts view saved row))]
    (cond
      (nil? row) {:refusal :unknown-row :row-id row-id}
      (not (seats/written? seat-id)) {:refusal :unnamed-seat}
      (or (not (string? text))
          (not= (:content-sha256 reading) (:text-hash view)
                (host/sha256 (.getBytes ^String text StandardCharsets/UTF_8)))) {:refusal :text-hash}
      (:refusal allowed) allowed
      (not allowed) {:refusal :cannot-ask}
      (:refusal in-hand) in-hand
      :else
      (let [singleton? (and (= :untyped (get-in row [:hole :typing :kind])) (= 1 (count facts)))
            request (assoc (seats/row-context mission-id benefits titles reading row)
                           :kind :first-split :to seat-id :text text
                           :parent (ask-parent saved row)
                           :facts (vec (sort-by pr-str facts))
                           :texts (source-list saved row text singleton?)
                           :in-hand in-hand
                           :owed (click/owed saved row)
                           :used (vec (distinct (split/used ledger)))
                           :patterns (into {} (map (juxt :id :hash)) (:patterns catalogue))
                           :blueprints (blueprint-reading catalogue))
            request (if (= :typed (get-in row [:hole :typing :kind]))
                      (assoc request :met (click/finish saved))
                      request)]
        (assoc request :prompt (first-question request (reviewed-names saved row-id) saved
                                               (and singleton? (split/single-miss? view saved row))))))))

(defn- cited-passage [texts fact citation]
  (let [{n :text words :words} citation
        error (when (and (map? citation) (not (= (set (keys citation)) #{:text :words})))
                (seats/key-reason citation #{:text :words}))]
    (cond
      (not (map? citation)) {:refusal :invalid-citation :fact fact}
      error (assoc error :fact fact)
      (not (and (integer? n) (<= 1 n (count texts)))) {:refusal :invalid-text :fact fact}
      (not (seats/written? words)) {:refusal :blank-words :fact fact}
      :else
      (let [{:keys [source text]} (nth texts (dec n))
            start (str/index-of text words)]
        (cond
          (nil? start) {:refusal :words-not-found :fact fact}
          (str/index-of text words (inc start)) {:refusal :words-repeated :fact fact}
          :else
          ;; A long, as the saved file reads back. alength gives an Integer.
          (let [offset (long (alength (.getBytes ^String (subs text 0 start) StandardCharsets/UTF_8)))]
            {:source source
             :span {:start-byte offset
                    :end-byte (+ offset (alength (.getBytes ^String words StandardCharsets/UTF_8)))}}))))))

(defn- first-fit-error [request {:keys [pattern-id square cite]}]
  (let [facts (set (:facts request))
        ;; The Bool example uses its existing fact true. New facts are strings.
        valid? #(or (seats/written? %) (and (boolean? %) (contains? facts %)))
        error (when (and (map? square) (not (= (set (keys square)) #{:if :however :because})))
                (seats/key-reason square #{:if :however :because}))]
    (cond
      (not (contains? (:patterns request) pattern-id)) {:refusal :unknown-pattern :pattern-id pattern-id}
      (not (map? square)) {:refusal :invalid-square}
      error error
      (not (every? #(and (set? %) (every? valid? %)) (vals square))) {:refusal :invalid-square}
      (empty? (:however square)) {:refusal :empty-however}
      (not (map? cite)) {:refusal :invalid-cite}
      :else
      (let [required (apply set/union (vals square))
            supplied (set (keys cite))]
        (cond
          (not (set/subset? required supplied)) {:refusal :missing-citation :facts (set/difference required supplied)}
          (not (set/subset? supplied required)) {:refusal :extra-citation :facts (set/difference supplied required)})))))

(defn read-first-split
  "Read a draft on the list parent in LifecycleSplit.offeredDraft at dd80d94311.
   The fit has no judge, joint answers or verdict. It is not yet a Proposal
   for the checker. A decline is LifecycleClick.VerdictOn.noAnswer at
   53effdc754. A refusal retains the exchange and gives no draft."
  [request reply]
  (let [{:keys [report draft exchange] :as result} (read-draft request reply true)
        {:keys [pattern-id square cite]} report]
    (cond
      (:no-split result) {:answer [:no-answer {:who (:agent-id exchange) :words (:no-split result)}]
                          :exchange exchange}
      (nil? draft) result
      :else
      (if-let [error (first-fit-error request report)]
        (assoc error :exchange exchange)
        (let [passages (into {} (map (fn [[fact citation]]
                                       [fact (cited-passage (:texts request) fact citation)])) cite)]
          (if-let [error (some #(when (:refusal %) %) (vals passages))]
            (assoc error :exchange exchange)
            {:draft (assoc draft
                           :fit {:pattern [pattern-id (get-in request [:patterns pattern-id])]
                                 :reading (:reading request) :row-id (:row-id request)
                                 :fitter (:agent-id exchange)
                                 :square (assoc square :then (set (:facts request)))
                                 :cite (update-vals passages :span)}
                           :source (update-vals passages :source))
             :exchange exchange}))))))

(defn- first-fit-subject [{:keys [draft exchange]}]
  (assoc (select-keys (:request exchange) [:mission-id :benefits :titles :reading :row-id :typing :met])
         :draft-job-id (:job-id exchange) :draft draft))

(defn- first-fit-question [{:keys [to draft] :as request} pattern passages saved]
  (let [square (get-in draft [:fit :square])]
    (str (seats/context request)
         "Read only. Change nothing except one new note of your own under "
         "/home/joe/storage/" to "/ explaining your judgment. A no is as good an answer as a yes.\n\n"
         "Pattern " (:id pattern) "\n"
         "IF: " (:if pattern) "\nHOWEVER: " (:however pattern)
         "\nBECAUSE: " (:because pattern) "\nTHEN: " (:then pattern)
         "\n\nThe drafter's facts for this hole:\n"
         "IF: " (pr-str (:if square)) "\nHOWEVER: " (pr-str (:however square))
         "\nBECAUSE: " (pr-str (:because square)) "\n\n"
         "Cited passages:\n" (str/join "\n" passages) "\n\n"
         (numbered-goal request (sort-by pr-str (:then square)))
         "THEN is taken here to give the whole numbered list.\n"
         (new-item-text saved draft)
         "Does the pattern fit? Do the cited passages say these facts, and are the "
         "facts what the pattern's IF, HOWEVER and BECAUSE speak of? "
         "Another question will judge the division into parts.\n\n"
         seats/collected
         "Reply with exactly one fenced edn block containing one map with exactly these keys:\n"
         ;; Proposal has no place for these words, so they are not saved with the mission.
         (seats/fit-judgment-fields
          ":words your reason in one or two sentences, a nonblank string; it is kept with your answer as you write it\n"))))

(defn first-fit-judge-request
  "Ask an independent judge about the fit in a first draft. LifecycleSplit
   at dd80d94311 checks each passage on its named source. The draft and job
   identify the subject. Only new items are shown from the parts. No seat is called."
  [{:keys [draft] :as drafted} saved catalogue seat-id]
  (let [key (get-in draft [:fit :pattern])
        pattern (some #(when (= key [(:id %) (:hash %)]) %) (:patterns catalogue))]
    (cond
      (nil? draft) {:refusal :no-draft}
      (not (seats/written? seat-id)) {:refusal :unnamed-seat}
      (= seat-id (:proposer draft)) {:refusal :same-seat}
      (nil? pattern) {:refusal :unknown-pattern}
      :else
      (let [subject (first-fit-subject drafted)
            passages (mapv (partial passage-line (:mission-id subject) saved draft)
                           (get-in draft [:fit :cite]))]
        (or (some #(when (:refusal %) %) passages)
            (assoc subject :kind :first-fit-judge :to seat-id
                   :prompt (first-fit-question (assoc subject :to seat-id) pattern passages saved)))))))

(defn judged-draft
  "Join read-first-split and read-fit-judgment for LifecycleSplit.Proposal
   at dd80d94311. Preserve the verdict and joint answers as given. The
   checker decides whether they fit. The judge's words stay in the exchange."
  [{:keys [draft] :as drafted} judgment]
  (let [judge (:exchange judgment)
        agent (:agent-id judge)
        {:keys [joint verdict]} (:report judgment)
        record (cond-> {}
                 (:exchange drafted) (assoc :draft (update (:exchange drafted) :request dissoc :patterns))
                 judge (assoc :judge judge))
        result {:record record}]
    (cond
      (nil? draft) (assoc result :refusal :no-draft)
      (:refusal judgment) (merge result (select-keys judgment [:refusal :keys]))
      (not= :fit-judgment (:kind judgment)) (assoc result :refusal :no-judgment)
      (= agent (:proposer draft)) (assoc result :refusal :same-seat)
      (or (not= :first-fit-judge (get-in judge [:request :kind]))
          (not= (first-fit-subject drafted) (dissoc (:request judge) :kind :to :prompt)))
      (assoc result :refusal :wrong-request)
      :else
      (assoc result :proposal (assoc draft :fit [(assoc (:fit draft) :judge agent :joint joint) verdict])))))
