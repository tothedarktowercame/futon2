(ns futon2.aif.wm.seat-requests
  "Pure requests and replies for LifecycleClick.VerdictOn.typing, over any
   finite set of facts (mathlib4 6dd29103ce). The fitter names the facts.
   WholeClick is still stated for one fact there, so it has one row.
   The seats supply the judgments. LifecycleFirstFit checks the verdict
   and decides eligibility. Work and judgment supply a partial fill
   observation. The frame still owes the cost and must ground the commit
   before asking a judge. LifecycleClick.assumed supplies the rows and the
   judge names them in LifecycleClick.VerdictOn.fill at 1a1bc4ca06.

   The separate fitRow functions implement LifecycleClick.VerdictOn.fit
   and noneFits at f081619236. They only construct requests and read replies.
   LifecycleClick.missing at b000c54228 compares owed facts with THEN.
   Numbering those facts for a seat is outside Lean.
   The separate adequacy question reads the two cases of TypingVerdict at
   dd1120b2f7. Lean does not specify how a question reaches a seat."
  (:require [clojure.edn :as edn]
            [clojure.set :as set]
            [clojure.string :as str]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-fit :as first-fit]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.pattern-catalogue :as catalogue])
  (:import [java.io File PushbackReader StringReader]
           [java.nio ByteBuffer]
           [java.nio.charset CharacterCodingException StandardCharsets]))

(defn- codes [benefits]
  (case (first (when (vector? benefits) benefits))
    :single [(second benefits)]
    :set (second benefits)
    []))

(defn- purpose
  "LifecycleStart.StartInput.benefits in words. The titles are outside Lean."
  [benefits titles]
  (if (= :none benefits)
    "The mission names no benefit.\n"
    (str "The benefit it is for: "
         (str/join "\n" (for [code (codes benefits)]
                          (str code ", " (if-let [title (get titles code)]
                                           (str "\"" title "\"")
                                           "the store gives no single wording for it"))))
         "\n")))

(defn mission-context [{:keys [mission-id benefits titles reading]}]
  (str "Mission " mission-id "\n"
       (purpose benefits titles)
       "Read " (get-in reading [:source :path]) "\n"
       "SHA-256 of the bytes: " (:content-sha256 reading) "\n"))

(defn context [{:keys [row-id typing statement-reading] :as request}]
  (str (mission-context request)
       "A hole is a part of the mission's work that is not done yet. This one is " row-id ". "
       (if-let [statement (:statement typing)]
         (str "Its present statement: " statement)
         "Nothing has yet been written down about what filling it would mean.")
       "\n"
       (when statement-reading
         (str "This statement was accepted on an earlier text of the mission file, SHA-256 "
              (:content-sha256 statement-reading)
              ". The file has changed since. The statement stands as it is written; "
              "the file is there for context.\n"))))

(def collected
  "Agency's caller here is not a seat, so a bell to it fails."
  "Your answer is read from this job when it ends. Send no bell or whistle.\n")

(defn row-context
  ([mission-id benefits titles reading]
   {:mission-id mission-id :benefits benefits :titles (select-keys titles (codes benefits))
    :reading reading})
  ([mission-id benefits titles reading row]
   (assoc (row-context mission-id benefits titles reading)
          :row-id (get-in row [:hole :id]) :typing (get-in row [:hole :typing]))))

(defn- read-one [text]
  (let [eof (Object.)
        opts {:eof eof}]
    (with-open [reader (PushbackReader. (StringReader. text))]
      (let [value (edn/read opts reader)]
        (when (and (map? value) (identical? eof (edn/read opts reader)))
          {:report value})))))

(defn- block [text]
  (let [starts (re-matcher #"(?m)^[ \t]*(\x60{3,}|~{3,})[ \t]*edn[ \t]*\r?$" text)]
    (if-not (.find starts)
      {:refusal :no-block}
      (let [fence (.group starts 1)
            offset (.end starts)]
        (if (.find starts)
          {:refusal :multiple-blocks}
          (let [close (re-pattern (str "(?m)^[ \t]*" fence "[ \t]*\r?$"))
                end (re-matcher close text)]
            (try
              (or (when (.find end offset)
                    (read-one (subs text offset (.start end))))
                  {:refusal :unreadable})
              (catch Exception _ {:refusal :unreadable}))))))))

(defn key-reason
  "Why a reply's keys are not the set: every unknown key, or if there is
   none, every missing key, as a set. It decides nothing; the caller has
   already refused the reply with its own test of the key set."
  [report required]
  {:pre [(map? report) (set? required)]}
  (let [unknown (set (filterv (fn [key] (not (contains? required key))) (keys report)))]
    (if (empty? unknown)
      {:refusal :missing-key
       :keys (set (filterv (fn [key] (not (contains? report key))) required))}
      {:refusal :unknown-key :keys unknown})))

(defn read-reply [request {:keys [job-id agent-id state result]}]
  (let [exchange {:request request :reply result :job-id job-id :agent-id agent-id}
        response (cond
                   (not (#{"done" :done} state)) {:refusal :job-not-done}
                   (not= agent-id (:to request)) {:refusal :wrong-seat}
                   (nil? job-id) {:refusal :missing-key :keys #{:job-id}}
                   (not (string? result)) {:refusal :unreadable}
                   :else (block result))]
    (assoc response :exchange exchange)))

(defn- pattern-for [request id]
  (some #(when (= id (:id %)) %) (get-in request [:catalogue :patterns])))

(defn fit-errors
  "What the fitter owes, checked by the verdict's own reader before a judge
   is asked. The judge's fields are absent here and are not reported."
  [report]
  (into #{} (filter #(#{:square :cite :statement} (second %)))
        (first-fit/verdict-errors
         [:typing {:fit (select-keys report [:square :cite :statement])}])))

(defn passage
  "Decode one nonempty half-open UTF-8 byte span, or nil if it cannot be read."
  [^bytes bytes {:keys [start-byte end-byte]}]
  (when (and (integer? start-byte) (integer? end-byte)
             (<= 0 start-byte) (< start-byte end-byte) (<= end-byte (alength bytes)))
    (try
      (str (.decode (.newDecoder StandardCharsets/UTF_8)
                    (ByteBuffer/wrap bytes start-byte (- end-byte start-byte))))
      (catch CharacterCodingException _ nil))))

(defn citations [^String text cite]
  (let [bytes (.getBytes text StandardCharsets/UTF_8)]
    (str/join "\n" (for [[fact span] cite]
                     (str (pr-str fact) " " (pr-str span) ": " (or (passage bytes span) "span does not name readable text"))))))

(def adequacy-question
  (str "Is the statement adequate? Would work that does what this statement says realise "
       "the benefit this hole stands for (for a part of a split: its share of the parent's "
       "statement), and could a seat other than the worker check that it had been done?\n\n"))

(defn wanted-fact-text [mission-id fact]
  (if (= mission-id fact)
    "the whole of this mission, as its file states it"
    (pr-str fact)))

(defn wanted-text [mission-id wanted]
  (str "What this hole has to deliver:\n"
       (str/join "\n"
                 (map-indexed (fn [n fact]
                                (str (inc n) ". " (wanted-fact-text mission-id fact)))
                              wanted))
       "\n\n"))

(defn- claim-line [mission-id owed square]
  (let [claimed (filter #(contains? (:then square) %) owed)]
    (when (seq claimed)
      (str "\nThe fitter says THEN gives: "
           (str/join "; " (map #(wanted-fact-text mission-id %) claimed))))))

(defn- statement-proposal [pattern square text cite statement claim]
  (str "Pattern " (:id pattern) "\n"
       "IF: " (:if pattern) "\nHOWEVER: " (:however pattern)
       "\nBECAUSE: " (:because pattern) "\nTHEN: " (:then pattern)
       "\n\nThe proposal. Facts about this mission under each part: " (pr-str square) claim
       "\nCited passages (UTF-8 byte offsets, end exclusive):\n"
       (citations text cite)
       "\nProposed statement: " statement "\n"))

(def ^:private provisional-work-instructions
  "Work on a new branch in a worktree under /home/joe/worktrees/<repo>/. Commit there. Push nothing, merge nothing and do not edit the mission file. Reload or restart nothing that is running.\n")

(defn- assumed-rows [saved row]
  (let [rows (get-in saved [:mission :rows])
        statements (into {} (map (fn [r] [(get-in r [:hole :id]) (get-in r [:hole :typing :statement])])) rows)
        assumed (click/assumed saved row)]
    (if (:refusal assumed)
      assumed
      (mapv (fn [id] {:id id :statement (get statements id)}) assumed))))

(defn- assumed-text [assumed]
  (when (seq assumed)
    (str "This work may take the following for granted. Their work is not counted as done yet:\n"
         (str/join "\n" (map (fn [{:keys [id statement]}] (str id ": " statement)) assumed))
         "\n")))

(defn operator-answer-text
  "The recorded answer, in the operator's own words. LifecycleClick.answer
   at 9070fea54d supplies the restored ids. A handoff can restore none."
  [[_ _ words _receipt can-now restored]]
  (str "The operator said the work " (if can-now "can" "cannot") " be done now."
       (when (seq restored)
         (str "\nThe chance of success was put back for "
              (str/join ", " (map pr-str restored)) "."))
       (if (empty? words)
         "\nThe operator gave no words."
         (str "\nIn the operator's words:\n" words))))

(defn argument-text [review]
  {:pre []}
  (when (:rebuttal review)
    (str "\nIn the worker's words:\n" (get-in review [:rebuttal 0]))))

(defn diagnosis-text [review]
  {:pre []}
  (let [diagnosis (:diagnosis review)]
    (when diagnosis
      (str "\nThe judge found the " (if (= :statement (:fault diagnosis)) "statement" "work")
           " at fault. In the judge's words:\n" (:words diagnosis)))))

(defn omitted-fault-text
  "Explain a saved but unused fault note for the pages and seat prompts."
  [omitted]
  {:pre []}
  (let [reason (case (get omitted 1)
                 :wrong-judge "it named the wrong judge"
                 :judge-is-worker "the judge is the worker"
                 :missing-receipt "it had no receipt"
                 nil)]
    (when reason
      (str "The judge's fault note was left out because " reason
           " (“" (get-in omitted [0 :words]) "”), and the failure still counted once."))))

(defn fill-history-text [entry]
  {:pre []}
  (let [final (get entry 2)
        review (get-in entry [6 :review])
        omitted (omitted-fault-text (get-in entry [6 :omitted]))]
    (str (if (= :passing-witness (:value final))
           "The work was judged to match after the worker argued. Commit "
           "The work did not match the statement. Commit ")
         (:artifact-revision final) ". Judge's note: " (second (:evidence final))
         (diagnosis-text review) (argument-text review)
         (when omitted (str " " omitted)))))

(defn unknown-history-text [tag]
  (str "The saved entry " (pr-str tag) " was not understood."))

(defn work-failure-text
  "The same words in the worker's next question and in a skim question."
  [entry]
  (case (get entry 0)
    :not-done (str "Another worker did not do it. In that worker's words:\n"
                   (get-in entry [1 :reason]))
    :fill (fill-history-text entry)
    (unknown-history-text (get entry 0))))

(defn skim-history-text
  ([note] (skim-history-text note nil))
  ([note failure]
   (str "After the failure at saved entry " (get (:raised note) 0)
        ", " (get-in note [:reply :reader]) " read the mission again."
        (when failure (str "\nThe earlier failure:\n" (work-failure-text failure)))
        "\nIn the reader's words:\n" (get-in note [:reply :words]))))

(defn- skim-citation [history trail entry]
  (some (fn [later]
          (when (= :skim (get later 0))
            (let [index (get-in later [1 :raised 0])]
              (when (= entry (get trail index)) index))))
        history))

(defn- history-text
  ([history] (history-text history nil))
  ([history trail]
  (when (seq history)
    (let [answers? (some #(= :operator-answer (first %)) history)
          attempts? (some #(#{:not-done :fill} (first %)) history)
          skims? (some #(= :skim (first %)) history)]
      (str (cond
             skims? "Earlier work and readings on this statement, oldest first:\n"
             (not answers?) "Earlier attempts on this statement, oldest first:\n"
             attempts? "Earlier attempts and the operator's answers, oldest first:\n"
             :else "The operator's answers, oldest first:\n")
           (apply str
                  (for [[tag data :as entry] history]
                    (str (case tag
                           (:not-done :fill) (let [index (when skims? (skim-citation history trail entry))]
                                               (str (when (some? index) (str "Saved entry " index ". "))
                                                    (work-failure-text entry)))
                           :operator-answer (operator-answer-text entry)
                           :skim (let [failure (get trail (get-in data [:raised 0]))]
                                   (skim-history-text data
                                                      (when-not (some (fn [earlier] (= earlier failure)) history)
                                                        failure)))
                           (unknown-history-text tag))
                         "\n")))
           (if attempts?
             "Say whether anything has changed that makes it possible now. Not done is still a good answer.\n"
             "Say whether the work can be done now. Not done is a good answer.\n"))))))

(defn work-request
  "Ask about the saved row's statement when LifecycleClick.canFill holds.
   Read LifecycleClick.assumed and workerHistory from the same saved state.
   LifecycleClick.reanchorTyped keeps the statement and its reading. When
   the content changed, name both readings and check replies against today's.
   The worker's question and its transport are outside Lean."
  [mission-id benefits titles text reading saved row-id seat-id]
  (let [rows (get-in saved [:mission :rows])
        row (first (filter #(= row-id (get-in % [:hole :id])) rows))
        typed? (= :typed (get-in row [:hole :typing :kind]))
        allowed (when typed? (click/can-fill? saved row row-id))
        assumptions (when typed? (assumed-rows saved row))]
    (cond
      (nil? row) {:refusal :unknown-row :row-id row-id}
      (not typed?) {:refusal :not-typed :row-id row-id}
      (:refusal allowed) allowed
      (not allowed) {:refusal :cannot-fill :row-id row-id}
      (:refusal assumptions) assumptions
      (not (string? (get-in row [:hole :typing :statement]))) {:refusal :missing-statement :row-id row-id}
      :else
      (let [history (click/worker-history saved row)
            original (get-in row [:hole :place :reading])
            changed? (not= (:content-sha256 original) (:content-sha256 reading))
            ;; The same bytes at another path are the text the statement was
            ;; accepted on. Send the seat to the file as it is now.
            moved? (not= (get-in original [:source :path]) (get-in reading [:source :path]))
            named (if (or changed? moved?) reading original)
            request (cond-> (assoc (row-context mission-id benefits titles named row)
                                   :kind :work :to seat-id :text text :assumed assumptions :history history)
                      changed? (assoc :statement-reading original))]
        (assoc request :prompt
               (str (context request)
                    (assumed-text assumptions)
                    (history-text history (:trail saved))
                    "Do the work this statement calls for. Another seat will judge your commit "
                    "against the statement. It sees the commit, with its message, and not your reply here.\n"
                    "Not done, and why, is as good an answer as a commit.\n"
                    provisional-work-instructions "\n"
                    collected
                    "Reply with exactly one fenced edn block containing one map. "
                    "For :text-sha256 give the hash of the mission bytes you read.\n"
                    "If done, give exactly {:text-sha256 \"hash\" :artifact {:repo \"absolute path\" "
                    ":commit \"full 40-character lower-case SHA\"} :what \"one sentence\"}.\n"
                    "Otherwise give exactly {:text-sha256 \"hash\" :not-done \"why\"}."))))))

(defn- artifact-error [artifact]
  (let [{:keys [repo commit]} artifact]
    (if-not (map? artifact)
      {:refusal :invalid-artifact}
      (or (when-not (= (set (keys artifact)) #{:repo :commit})
            (key-reason artifact #{:repo :commit}))
          (when-not (and (string? repo) (.isAbsolute (File. ^String repo))
                         ;; The path goes into the judge's prompt. A line break
                         ;; would let the worker add words of its own there.
                         (not (re-find #"[\p{Cntrl}\u2028\u2029]" repo)))
            {:refusal :invalid-repo})
          (when-not (and (string? commit) (re-matches #"[0-9a-f]{40}" commit))
            {:refusal :invalid-commit})))))

(defn written? [value]
  (and (string? value) (not (str/blank? value))))

(defn read-work
  "Read a commit or a reason for stopping. Checking that the revision exists
   belongs to the frame, outside this pure reader."
  [request reply]
  (let [response (read-reply request reply)
        stopped? (contains? (:report response) :not-done)
        report (:report response)
        checked (cond
                  (:refusal response) response
                  (not (and (map? report)
                            (if stopped?
                              (= (set (keys report)) #{:text-sha256 :not-done})
                              (= (set (keys report)) #{:text-sha256 :artifact :what}))))
                  (merge response (key-reason report (if stopped? #{:text-sha256 :not-done}
                                                         #{:text-sha256 :artifact :what})))
                  (not= (:text-sha256 report) (get-in request [:reading :content-sha256]))
                  (assoc response :refusal :text-hash)
                  :else response)
        refusal (:refusal checked)]
    (cond
      refusal checked
      stopped? (if (written? (:not-done report))
                 (assoc checked :kind :not-done :not-done (:not-done report))
                 (assoc checked :refusal :blank-not-done))
      (not (written? (:what report))) (assoc checked :refusal :blank-what)
      :else (if-let [error (artifact-error (:artifact report))]
              (merge checked error)
              (assoc checked :kind :work)))))

(defn not-done-verdict
  "LifecycleClick.VerdictOn.notDone at 5a84f8e2e8. Use the sent question,
   including its ordered assumptions, and the worker's own words. Agency's
   job identity and its use as a receipt are outside Lean."
  [{:keys [kind refusal not-done exchange record]}]
  (let [{:keys [request agent-id job-id]} (or exchange (:work record))]
    (cond
      refusal {:refusal refusal}
      (not= :not-done kind) {:refusal :no-not-done}
      (not (written? job-id)) {:refusal :missing-job-id}
      (not (written? agent-id)) {:refusal :missing-worker}
      :else [:not-done {:row (:row-id request)
                        :statement (get-in request [:typing :statement])
                        :worker agent-id :reason not-done :receipt job-id
                        :assumptions (mapv :id (:assumed request))}])))

(defn- judgment-subject [request work]
  (assoc (select-keys request [:mission-id :benefits :titles :reading :statement-reading :row-id :typing :assumed])
         :artifact (get-in work [:report :artifact])))

(defn- fault-question []
  (str "\nFor :recorded-mismatch, also give :fault, a map with :at (:work or :statement) and :words (your reason).\n"
       "Use :work if the statement is sound and this commit does not do it. "
       "Use :statement if the statement is itself wrong or cannot be judged. "
       "Say what in the statement is wrong so a later division can quote your words. "
       "Neither fault is preferred. The path of your judgment note is the receipt for the reading and the fault."))

(defn work-judge-request
  "Ask about the committed revision, without passing on the worker's account."
  [request work seat-id]
  (cond
    (= seat-id (get-in work [:exchange :agent-id])) {:refusal :same-seat}
    (not= request (get-in work [:exchange :request])) {:refusal :wrong-request}
    (= :not-done (:kind work)) {:refusal :not-done}
    (not= :work (:kind work)) {:refusal :no-work}
    :else
    (let [{:keys [artifact assumed] :as subject} (judgment-subject request work)]
      (assoc subject :kind :work-judge :to seat-id
             :prompt
             (str (context subject)
                  (assumed-text assumed)
                  (when (seq assumed) "Judge the work as if they were done.\n")
                  "Repository: " (:repo artifact) "\nCommit: " (:commit artifact) "\n"
                  "Inspect the revision itself with git show, never the checkout. "
                  "To run it, use a copy of that revision in a scratch directory under /tmp, "
                  "and delete the copy afterwards. Reload or restart nothing that is running. "
                  "Otherwise change nothing except one new note of your own under /home/joe/storage/"
                  seat-id "/ explaining your judgment.\n\n"
                  "Does the work at this revision do what the statement says? "
                  "A mismatch is as good an answer as a pass.\n\n"
                  collected
                  "Reply with exactly one fenced edn block containing one map with exactly these keys:\n"
                  ":text-sha256 the hash of the mission bytes you read, a string\n"
                  ":value :passing-witness or :recorded-mismatch\n"
                  ":evidence :external-judgment if you read and reasoned about the work, "
                  "or :independent-replay if you ran it again yourself\n"
                  ":receipt the path of your note, a nonblank string\n"
                  ":assumed the ids of the holes you were told to take for granted, in the order listed, "
                  "as a vector of strings; [] if none were listed"
                  (fault-question))))))

(defn- fault-diagnostic [report]
  (let [fault (:fault report)]
    (cond
      (not (map? fault)) {:refusal :invalid-fault :reason :not-a-map}
      (not (and (map? fault) (= (set (keys fault)) #{:at :words})))
      (let [details (key-reason fault #{:at :words})]
        (assoc (assoc (dissoc details :refusal) :refusal :invalid-fault) :reason (:refusal details)))
      (not (contains? #{:work :statement} (:at fault))) {:refusal :invalid-fault :reason :unknown-fault}
      (not (string? (:words fault))) {:refusal :invalid-fault :reason :invalid-words}
      :else nil)))

(defn- judgment-key-diagnostic [report]
  (key-reason report (if (contains? report :fault)
                           #{:text-sha256 :value :evidence :receipt :assumed :fault}
                           #{:text-sha256 :value :evidence :receipt :assumed})))

;; P-A9-54. WHEN a judge is asked whether a part can be done as it is stated
;; is the frame's choice, not a Lean statement (claude-67, 13:55 and 13:59 UTC
;; 2027-01-01, item 37). The choices of that kind made here: the question is
;; asked only with a split index (LifecycleSplit.Refuted standing-split gives
;; it); with a judged commit it is part of the work judge's own reply; after
;; a worker's "not done" it goes to one judge who is not the worker; never
;; after a pass has effect; only :cannot-be-done becomes a reading; the
;; reading's revision is the SHA-256 of the judge's note and its author is
;; the worker. The Lean states the reply (VerdictOn.withReading) and its five
;; refusals (Refuted.refusal), which the click makes, not this file.

(def ^:private as-stated-question
  "can the part be done as it is stated? All three answers are equally useful. 'Cannot be done' means that no work could produce it, not that this attempt failed or that it is hard.")

(def ^:private as-stated-field
  ":as-stated your answer to the question below: :cannot-be-done, :can-be-done or :cannot-tell")

(defn as-stated-judge-request
  "Add the question to a work judge's request when the row is an open part
   of the standing split at split-index. With a nil index, or a refused
   request, the request is returned as it is. The prompt is the edge."
  [judge-request split-index]
  (if (or (nil? split-index) (contains? judge-request :refusal))
    judge-request
    (assoc (assoc judge-request :split-index split-index)
           :prompt (str (:prompt judge-request) "\n\n"
                        "This statement is one part of a divided hole, so your map has one more key besides those above:\n"
                        as-stated-field "\n\n"
                        "Whatever you answered about this commit and its fault: " as-stated-question
                        " A fault at :statement does not by itself mean that the part cannot be done: "
                        "a vague statement can still be doable."))))

(defn as-stated-reading
  "The answer to the question, decided on an inline literal set of answers.
   An unusable answer is a refusal of the answer only."
  [report]
  {:pre [(map? report)]}
  (cond
    (not (contains? report :as-stated)) {:refusal :missing-as-stated}
    (contains? #{:cannot-be-done :can-be-done :cannot-tell} (get report :as-stated))
    {:answer (get report :as-stated)}
    :else {:refusal :invalid-as-stated}))

(defn- as-stated-apart
  "Take the answer out of the work judge's report before its own keys are
   checked, so that an unusable answer leaves the verdict alone."
  [request response]
  (if (and (contains? request :split-index) (map? (get response :report)))
    (assoc (assoc response :report (dissoc (get response :report) :as-stated))
           :as-stated (as-stated-reading (get response :report)))
    response))

(defn read-work-judgment
  "Keep the judge's ordered assumptions and any well-formed fault. The
   pinned Lean allows blank fault words and checks fault with pass in apply."
  [request reply]
  (let [{:keys [report refusal] :as response} (as-stated-apart request (read-reply request reply))
        fault-error (when (contains? report :fault) (fault-diagnostic report))]
    (cond
      refusal response
      (not (or (and (map? report) (= (set (keys report)) #{:text-sha256 :value :evidence :receipt :assumed}))
               (and (map? report) (= (set (keys report)) #{:text-sha256 :value :evidence :receipt :assumed :fault}))))
      (merge response (judgment-key-diagnostic report))
      (not= (:text-sha256 report) (get-in request [:reading :content-sha256]))
      (assoc response :refusal :text-hash)
      (some? fault-error) (merge response fault-error)
      (not (and (vector? (:assumed report)) (every? string? (:assumed report))))
      (assoc response :refusal :invalid-assumed)
      (not (contains? #{:passing-witness :recorded-mismatch} (:value report)))
      (assoc response :refusal :invalid-value)
      (not (contains? #{:external-judgment :independent-replay} (:evidence report)))
      (assoc response :refusal :invalid-evidence)
      (not (written? (:receipt report))) (assoc response :refusal :blank-receipt)
      :else (assoc response :kind :work-judgment))))

(defn- diagnosis [judgment]
  (let [{:keys [fault receipt]} (:report judgment)]
    (when fault
      {:fault (:at fault) :judge (get-in judgment [:exchange :agent-id])
       :receipt receipt :words (:words fault)})))

(defn- review-of [rebuttal diagnosis]
  (when (or rebuttal diagnosis)
    {:rebuttal rebuttal :diagnosis diagnosis}))

(defn fill-observation
  "LifecycleTurn.HoleObservation without a cost label. Keep both exchanges
   and identify the provisional instrument. The frame records tokens separately."
  [work judgment]
  (let [worker (:exchange work)
        judge (:exchange judgment)
        request (:request worker)
        asked (:request judge)
        report (:report judgment)]
    (cond
      (:refusal work) work
      (:refusal judgment) judgment
      (= :not-done (:kind work)) {:refusal :not-done}
      (not= :work (:kind work)) {:refusal :no-work}
      (not= :work-judgment (:kind judgment)) {:refusal :no-judgment}
      (= (:agent-id worker) (:agent-id judge)) {:refusal :same-seat}
      (not= (judgment-subject request work) (dissoc asked :kind :to :prompt :split-index))
      {:refusal :wrong-request}
      :else
      (let [result {:record {:work worker :judge judge :provisional #{:instrument}}
                    :statement (get-in request [:typing :statement])
                    :assumed (:assumed report)
                    :observation {:hole-id (:row-id request)
                                  :instrument (:instrument step/provisional)
                                  :value (:value report)
                                  :artifact-revision (get-in work [:report :artifact :commit])
                                  :author (:agent-id worker) :judge (:agent-id judge)
                                  :evidence [(:evidence report) (:receipt report)]}}
            review (review-of nil (diagnosis judgment))]
        (if review (assoc result :review review) result)))))

(defn fill-verdict
  "A judged fill is a verdict even when its cost is unknown. The frame
   records the measurement separately and cuts only after the save."
  [{:keys [statement observation assumed review]}]
  (when observation
    [:fill statement observation assumed review]))

(defn- mismatch-judgment? [judgment]
  (and (not (:refusal judgment))
       (= :work-judgment (:kind judgment))
       (= :recorded-mismatch (get-in judgment [:report :value]))))

(defn- rebuttal-subject [first-reading]
  (let [asked (get-in first-reading [:exchange :request])]
    {:artifact (:artifact asked) :reading (:reading asked)
     :statement (get-in asked [:typing :statement])
     :first-receipt (get-in first-reading [:report :receipt])
     :fault (get-in first-reading [:report :fault])}))

(defn- rebuttal-prompt [{:keys [statement artifact first-receipt fault reading]}]
  (str "The statement you worked on: " statement "\n"
       "Repository: " (:repo artifact) "\nCommit: " (:commit artifact) "\n"
       "The judge's note: " first-receipt "\n"
       (if fault
         (str "The judge found the " (name (:at fault)) " at fault and said:\n" (:words fault) "\n")
         "The judge reported a mismatch without naming a fault.\n")
       "You may answer once. Your answer is an argument and not new work: "
       "the same commit will be read again. Agreeing is as good an answer.\n"
       collected
       "Reply in one fenced edn block with {:text-sha256 \"hash\" :argument \"your argument\"} "
       "or {:text-sha256 \"hash\" :accepted \"why you agree\"}. "
       "The hash is " (:content-sha256 reading) "."))

(defn rebuttal-request
  "Offer one argument after a mismatch. A caller sends at most one such
   question. Transport and the number of questions sent belong to the frame."
  [work first-reading]
  {:pre [(or (nil? work) (map? work))
         (or (nil? first-reading) (map? first-reading))]}
  (let [fill (fill-observation work first-reading)]
    (cond
      (:refusal fill) fill
      (not (mismatch-judgment? first-reading)) {:refusal :no-mismatch}
      :else (let [subject (rebuttal-subject first-reading)]
              (merge subject {:kind :rebuttal :to (get-in work [:exchange :agent-id])
                              :prompt (rebuttal-prompt subject)})))))

(defn read-rebuttal
  "Keep an acceptance or a refusal with its exchange, for the frame. Only
   an argument makes a second judgment possible. Blank words are refused here."
  [request reply]
  {:pre [(or (nil? request) (map? request))
         (or (nil? reply) (map? reply))]}
  (let [{:keys [report refusal] :as response} (read-reply request reply)]
    (cond
      (:refusal request) request
      refusal response
      (not (or (and (map? report) (= (set (keys report)) #{:text-sha256 :argument}))
               (and (map? report) (= (set (keys report)) #{:text-sha256 :accepted}))))
      (merge response (key-reason report (if (contains? report :accepted)
                                               #{:text-sha256 :accepted}
                                               #{:text-sha256 :argument})))
      (not= (:text-sha256 report) (get-in request [:reading :content-sha256]))
      (assoc response :refusal :text-hash)
      (contains? report :accepted)
      (if (string? (:accepted report)) (assoc response :kind :accepted)
          (assoc response :refusal :invalid-accepted))
      (not (written? (:argument report))) (assoc response :refusal :blank-argument)
      :else (assoc response :kind :argument))))

(defn- argument-for? [first-reading argument]
  (and (not (:refusal argument))
       (= :argument (:kind argument))
       (= (rebuttal-subject first-reading)
          (dissoc (get-in argument [:exchange :request]) :kind :to :prompt))))

(defn- second-judge-prompt [asked first-reading argument]
  (str (:prompt asked) "\n\nThe first judgment is in " (get-in first-reading [:report :receipt]) ".\n"
       "In the worker's words (an argument, not evidence):\n" (get-in argument [:report :argument]) "\n"
       "Read the same revision again and answer the same question. Your answer replaces the first. "
       "Neither keeping nor changing it is expected. Write a new judgment note."))

(defn second-judge-request
  "Ask the first judge to read the first question again, including the
   worker's argument. The seat and revision come from the first exchange."
  [first-reading argument]
  {:pre [(or (nil? first-reading) (map? first-reading))
         (or (nil? argument) (map? argument))]}
  (cond
    (not (mismatch-judgment? first-reading)) {:refusal :no-mismatch}
    (not (argument-for? first-reading argument)) {:refusal :no-argument}
    :else (let [asked (get-in first-reading [:exchange :request])]
            (merge asked {:kind :second-judge
                          :to (get-in first-reading [:exchange :agent-id])
                          :prompt (second-judge-prompt asked first-reading argument)}))))

(defn- second-request-error [first-reading request]
  (let [first-question (get-in first-reading [:exchange :request])]
    (cond
      (not (mismatch-judgment? first-reading)) :no-mismatch
      (not= :second-judge (:kind request)) :wrong-request
      (not= (:to request) (get-in first-reading [:exchange :agent-id])) :wrong-seat
      (not= (dissoc first-question :kind :to :prompt) (dissoc request :kind :to :prompt)) :wrong-request
      :else nil)))

(defn- second-exchange [response first-reading]
  (let [exchange (:exchange response)
        fault (get-in first-reading [:report :fault])]
    (cond
      (:refusal response) (merge exchange (select-keys response [:refusal :reason :keys]))
      fault (assoc exchange :replaced-fault {:fault fault :reason :second-reading})
      :else exchange)))

(defn read-second-judgment
  "Keep any refusal, or the fault a replacement displaces, in the
   exchange. Read the same form as the first judgment."
  [first-reading request reply]
  {:pre [(or (nil? first-reading) (map? first-reading))
         (or (nil? request) (map? request))
         (or (nil? reply) (map? reply))]}
  (let [response (read-work-judgment request reply)
        error (or (:refusal request) (second-request-error first-reading request))
        checked (if error (assoc response :refusal error) response)]
    (assoc checked :exchange (second-exchange checked first-reading))))

(defn fill-review
  "Return [first observation, optional review]
   for the frame. LifecycleClick.finalVerdict, argumentOnly and onRebuttal.
   Keep the supplied parsed replies separately as the exchange record,
   including a refused second reply or the fault displaced by a new reading."
  [work first-reading argument second-reading]
  {:pre [(or (nil? work) (map? work))
         (or (nil? first-reading) (map? first-reading))
         (or (nil? argument) (map? argument))
         (or (nil? second-reading) (map? second-reading))]}
  (let [first-fill (fill-observation work first-reading)]
    (if (:refusal first-fill)
      first-fill
      (let [words (when (and (mismatch-judgment? first-reading)
                            (argument-for? first-reading argument)
                            (= (get-in argument [:exchange :agent-id]) (get-in work [:exchange :agent-id])))
                    (get-in argument [:report :argument]))
            second-fill (when (and words
                                   (not (second-request-error first-reading (get-in second-reading [:exchange :request])))
                                   (= (get-in first-reading [:exchange :agent-id])
                                      (get-in second-reading [:exchange :agent-id])))
                          (fill-observation work second-reading))
            final-reading (if (:observation second-fill) second-reading first-reading)
            rebuttal (when words [words (:observation second-fill)])]
        ;; A fault explicitly supplied with a pass must reach validReview;
        ;; only an earlier fault is displaced by the new reading.
        [(:observation first-fill) (review-of rebuttal (diagnosis final-reading))]))))

(defn not-done-judge-request
  "After a worker's not done, ask one judge who is not the worker whether
   the part can be done as it is stated. The worker's reason is passed on
   as the worker's words, not as evidence. No verdict on the attempt is
   asked for. The prompt is the edge."
  [request work split-index seat-id]
  (cond
    (nil? split-index) {:refusal :no-split-index}
    (= seat-id (get-in work [:exchange :agent-id])) {:refusal :same-seat}
    (not= request (get-in work [:exchange :request])) {:refusal :wrong-request}
    (not= :not-done (:kind work)) {:refusal :no-not-done}
    :else
    (let [{:keys [assumed] :as subject}
          (select-keys request [:mission-id :benefits :titles :reading :statement-reading :row-id :typing :assumed])]
      (assoc subject :kind :not-done-judge :to seat-id :split-index split-index
             :reason (:not-done work)
             :prompt
             (str (context subject)
                  (assumed-text assumed)
                  "A worker was asked to do the work this statement calls for and did not do it. "
                  "The worker's reason follows, in the worker's own words. It is the worker's account, "
                  "not evidence.\n" (:not-done work) "\n\n"
                  "You are not asked to judge that attempt. Change nothing except one new note of your own "
                  "under /home/joe/storage/" seat-id "/ explaining your answer.\n\n"
                  "This statement is one part of a divided hole. Whatever you think of that attempt: "
                  as-stated-question "\n\n"
                  collected
                  "Reply with exactly one fenced edn block containing one map with exactly these keys:\n"
                  ":text-sha256 the hash of the mission bytes you read, a string\n"
                  ":as-stated :cannot-be-done, :can-be-done or :cannot-tell\n"
                  ":evidence :external-judgment if you read and reasoned about the statement, "
                  "or :independent-replay if you tried the work yourself\n"
                  ":receipt the path of your note, a nonblank string")))))

(defn read-not-done-judgment
  "Read {:text-sha256 :as-stated :evidence :receipt}. An unusable answer is
   kept as the answer's refusal; the worker's report stands as it is."
  [request reply]
  (let [response (read-reply request reply)
        report (get response :report)]
    (cond
      (contains? response :refusal) response
      (not (and (map? report) (= (set (keys report)) #{:text-sha256 :as-stated :evidence :receipt})))
      (merge response (key-reason report #{:text-sha256 :as-stated :evidence :receipt}))
      (not= (get report :text-sha256) (get-in request [:reading :content-sha256]))
      (assoc response :refusal :text-hash)
      (not (contains? #{:external-judgment :independent-replay} (get report :evidence)))
      (assoc response :refusal :invalid-evidence)
      (not (written? (get report :receipt))) (assoc response :refusal :blank-receipt)
      :else (assoc (assoc response :kind :not-done-judgment)
                   :as-stated (as-stated-reading report)))))

(defn judge-answer
  "The answer to hand to with-reading: from a read judgment that was asked
   the question, with the SHA-256 of the bytes of the judge's note, which
   the frame reads at the receipt. Nil or a refusal is an unusable answer."
  [judgment note-sha256]
  {:pre [(or (nil? judgment) (map? judgment))]}
  (cond
    (nil? judgment) nil
    (contains? judgment :refusal) {:refusal (get judgment :refusal)}
    (not (contains? judgment :as-stated)) {:refusal :not-asked}
    (contains? (get judgment :as-stated) :refusal) {:refusal (get-in judgment [:as-stated :refusal])}
    (not (written? note-sha256)) {:refusal :no-note-hash}
    :else {:as-stated (get-in judgment [:as-stated :answer])
           :beside (get judgment :kind)
           :judge (get-in judgment [:exchange :agent-id])
           :evidence [(get-in judgment [:report :evidence]) (get-in judgment [:report :receipt])]
           :note-sha256 note-sha256}))

(defn- failed-attempt?
  "LifecycleClick.failedAttempt on the reply: a not done, or a fill whose
   final value (LifecycleClick.finalVerdict) is a mismatch."
  [reply]
  {:pre [(or (nil? reply) (vector? reply))]}
  (and (vector? reply)
       (case (get reply 0)
         :not-done true
         :fill (and (map? (get reply 2))
                    (= :recorded-mismatch (:value (click/final-verdict (get reply 2) (get reply 4)))))
         false)))

(defn- reading-question
  "What became of the one question asked beside the reading that stands."
  [reply index answer]
  {:pre [(or (nil? reply) (vector? reply)) (or (nil? index) (integer? index)) (or (nil? answer) (map? answer))]}
  (cond
    (nil? index) nil
    (nil? answer) {:index index :effect :none :reason :no-answer}
    (contains? answer :refusal) {:index index :effect :none :reason :unusable
                                 :refusal (get answer :refusal)}
    (not (failed-attempt? reply)) {:index index :answer (get answer :as-stated)
                                   :effect :none :reason :not-a-failure}
    ;; The frame's choice: a fill's answer must come from the reading that
    ;; stands (LifecycleClick.finalVerdict). Its evidence pair names the
    ;; judge's note, which a second reading writes anew. After a not done
    ;; the answer must come from the question asked about that not done.
    (if (= :fill (get reply 0))
      (not (and (= :work-judgment (get answer :beside))
                (= (get answer :evidence) (:evidence (click/final-verdict (get reply 2) (get reply 4))))))
      (not= :not-done-judgment (get answer :beside)))
    {:index index :answer (get answer :as-stated) :effect :none :reason :not-the-standing-reading}
    (not= :cannot-be-done (get answer :as-stated)) {:index index :answer (get answer :as-stated)
                                                    :effect :none :reason (get answer :as-stated)}
    :else {:index index :answer :cannot-be-done :effect :attached}))

(defn- reading-observation
  "A fill's observation without :cost (V-LEAN-152). The row's id and the
   worker come from the attempt, never from the judge's seat."
  [reply answer]
  {:pre [(vector? reply) (map? answer)]}
  (let [fill? (= :fill (get reply 0))
        hole-id (if fill? (get-in reply [2 :hole-id]) (get-in reply [1 :row]))
        author (if fill? (get-in reply [2 :author]) (get-in reply [1 :worker]))]
    {:hole-id hole-id
     :instrument (:instrument step/provisional)
     :value :recorded-mismatch
     :artifact-revision (get answer :note-sha256)
     :author author
     :judge (get answer :judge)
     :evidence (get answer :evidence)}))

(defn with-reading
  "LifecycleClick.VerdictOn.withReading: the reply to send, and what became
   of the question. The answer is the one given beside the reading that
   STANDS (with a rebuttal, the merge joins that choice in). Only a failed
   attempt with :cannot-be-done gets a reading; everything else sends the
   attempt's reply unchanged. LifecycleSplit.Refuted.refusal is made by
   the click."
  [reply index answer]
  {:pre [(or (nil? reply) (vector? reply)) (or (nil? index) (integer? index)) (or (nil? answer) (map? answer))]}
  (let [question (reading-question reply index answer)]
    {:reply (if (= :attached (get question :effect))
              [:with-reading reply index (reading-observation reply answer)]
              reply)
     :question question}))

(defn library-text [catalogue answered-hashes]
  (let [ids (sort (for [{:keys [id hash]} (:patterns catalogue)
                        :when (contains? answered-hashes hash)]
                    id))]
    (str "Pattern library: " catalogue/default-library-root "\n"
         "Already answered for this row and text: "
         (if (seq ids) (str/join ", " ids) "none") "\n")))

(def fit-fields-text
  (str ":square a map of :if, :however, :because and :then, each a set of facts. "
       "Write each fact as a short string. For the first three give what the text says. "
       "For :then give what would be so once the hole is filled. "
       ":however and :then need at least one fact each.\n"
       ":cite a map from every fact in :if, :however and :because, and no other, "
       "to {:start-byte n :end-byte m}, the passage that says it. Count UTF-8 bytes "
       "from zero, end exclusive. Cut the bytes to check them.\n"))

(defn fits-request
  "Ask for every fit of this row. Answered hashes include accepted fits
   (LifecycleClick.answered). Keep hashes that have no current catalogue ID."
  [mission-id benefits titles text reading row owed catalogue answered-hashes seat-id]
  (let [request (assoc (row-context mission-id benefits titles reading row)
                       :kind :fits :to seat-id :text text :catalogue catalogue
                       :owed (vec (sort-by pr-str owed))
                       :answered-hashes answered-hashes)]
    (assoc request :prompt
           (str (context request)
                (library-text catalogue answered-hashes)
                (wanted-text mission-id (:owed request))
                "Read only. Change nothing.\n\n"
                "Read the mission and the library. Give every pattern that fits this hole, "
                "except those already answered. One fit is a full answer if only one fits. "
                "For each, show how the text speaks to IF, HOWEVER and BECAUSE. "
                "Read THEN here as your proposed statement of what filling the hole would mean. "
                "A different seat will judge each fit, by these questions: do the cited passages say "
                "your facts, are the facts what the pattern's own IF, HOWEVER and BECAUSE speak of, "
                "and does THEN follow here from those three parts?\n"
                "Use the ID on the pattern's @flexiarg or @arg line. The file must have "
                "exactly one each of IF, HOWEVER, BECAUSE and THEN.\n\n"
                collected
                "Reply with exactly one fenced edn block containing one map. "
                "Give :text-sha256, the hash of the bytes you read, as a string.\n"
                "If none fits, give only :text-sha256 and :none-fits, a nonblank string "
                "stating the tension in the mission in words.\n"
                "Otherwise give only :text-sha256 and :fits, a nonempty vector of maps. "
                "Each map has exactly these keys:\n"
                ":pattern-id the pattern's ID, a string\n"
                fit-fields-text
                ":gives a vector of the numbers of those things that would be so once THEN holds here; "
                "[] if none. Claim only what THEN itself gives. A judge will check this.\n"
                ":statement your proposed statement, a string"))))

(defn- valid-numbers? [numbers facts]
  (and (vector? numbers)
       (every? #(and (integer? %) (<= 1 % (count facts))) numbers)))

(defn- numbered-facts [numbers facts]
  (into #{} (map #(nth facts (dec %))) numbers))

(defn- read-proposal [request position proposal]
  (let [id (:pattern-id proposal)
        pattern (pattern-for request id)
        owed (:owed request)
        gives (:gives proposal)
        fields (if (map? proposal)
                 (into (fit-errors proposal)
                       (for [key (keys proposal)
                             :when (not (#{:pattern-id :square :cite :statement :gives} key))]
                         [:fit key]))
                 #{[:fit]})
        fields (cond-> fields
                 (not (string? id)) (conj [:fit :pattern-id])
                 (and (map? proposal) (not (contains? proposal :gives))) (conj [:fit :gives]))]
    (cond
      (seq fields) {:refusal :malformed-fit :position position :pattern-id id :fields fields}
      (not (valid-numbers? gives owed))
      {:refusal :invalid-gives :position position :pattern-id id :fields #{[:fit :gives]}}
      (nil? pattern) {:refusal :unknown-pattern :position position :pattern-id id
                      :fields #{[:fit :pattern-id]}}
      :else (-> proposal
                (dissoc :pattern-id :gives)
                (assoc :pattern [id (:hash pattern)])
                (update-in [:square :then] set/union (numbered-facts gives owed))))))

(defn read-fits
  "Read all proposals in the seat's order, preserving repeated patterns.
   A bad proposal refuses the whole reply. Positions are zero-based."
  [request reply]
  (let [response (read-reply request reply)
        none? (contains? (:report response) :none-fits)
        report (:report response)
        checked (cond
                  (:refusal response) response
                  (not (and (map? report)
                            (if none?
                              (= (set (keys report)) #{:text-sha256 :none-fits})
                              (= (set (keys report)) #{:text-sha256 :fits}))))
                  (merge response (key-reason report (if none? #{:text-sha256 :none-fits}
                                                         #{:text-sha256 :fits})))
                  (not= (:text-sha256 report) (get-in request [:reading :content-sha256]))
                  (assoc response :refusal :text-hash)
                  :else response)
        refusal (:refusal checked)
        proposals (:fits report)]
    (cond
      refusal checked
      none? (if (written? (:none-fits report))
              (assoc checked :kind :none-fits :none-fits (:none-fits report))
              (assoc checked :refusal :blank-tension))
      (not (vector? proposals)) (assoc checked :refusal :unreadable)
      (empty? proposals) (assoc checked :refusal :empty-fit)
      :else
      (let [fits (mapv (partial read-proposal request) (range) proposals)]
        (if-let [bad (some #(when (:refusal %) %) fits)]
          (merge checked bad)
          (assoc checked :kind :fits :fits fits))))))

(defn- fit-subject [fits position]
  (let [{:keys [request job-id]} (:exchange fits)]
    (assoc (select-keys request [:mission-id :benefits :titles :reading :row-id :typing])
           :fit-job-id job-id :position position :proposal (get (:fits fits) position))))

(def ^:private judge-words
  ":words your reason in one or two sentences, a nonblank string; it is saved with the mission as you write it\n")

(defn fit-judgment-fields
  "The keys of a fit judgment. The caller says where the judge's words go."
  [words-line]
  (str ":text-sha256 the hash of the bytes you read, a string\n"
       ":verdict :fits, :does-not or :could-not-say\n"
       ":joint a map of three booleans, whatever your verdict. "
       ":tension, is there a tension here between the facts under IF and HOWEVER? "
       ":ground, do the facts under BECAUSE explain that tension? "
       ":result, does THEN follow here from those three parts?\n"
       words-line
       ":receipt the path of your note, a string"))

(defn fit-judge-request
  "Ask a different seat about one proposal from read-fits, by zero-based position."
  [fits position seat-id]
  (cond
    (= seat-id (get-in fits [:exchange :agent-id])) {:refusal :same-seat}
    (not= :fits (:kind fits)) {:refusal :no-fit}
    (not (contains? (:fits fits) position)) {:refusal :unknown-fit :position position}
    :else
    (let [{:keys [proposal] :as subject} (fit-subject fits position)
          {:keys [pattern square cite statement]} proposal
          request (get-in fits [:exchange :request])
          entry (pattern-for request (first pattern))
          claim (claim-line (:mission-id request) (:owed request) square)]
      (assoc subject :kind :fit-judge :to seat-id
             :prompt
             (str (context subject)
                  "Read only. Change nothing except one new note of your own under "
                  "/home/joe/storage/" seat-id "/ explaining your judgment.\n\n"
                  "Pattern " (first pattern) "\n"
                  "IF: " (:if entry) "\nHOWEVER: " (:however entry)
                  "\nBECAUSE: " (:because entry) "\nTHEN: " (:then entry)
                  "\n\nFacts proposed for this mission: " (pr-str square) claim
                  "\nCited passages (UTF-8 byte offsets, end exclusive):\n"
                  (citations (:text request) cite)
                  "\nProposed reading of THEN: " statement "\n\n"
                  "Does the pattern fit? Do the cited passages say these facts, and are the "
                  "facts what the pattern's IF, HOWEVER and BECAUSE speak of? "
                  "Another question will ask whether the statement is adequate"
                  (when claim ", and whether it gives what the fitter says; do not judge that here")
                  ".\n\n"
                  collected
                  "Reply with exactly one fenced edn block containing one map with exactly these keys:\n"
                  (fit-judgment-fields judge-words))))))

(defn adequacy-request
  "Ask only about the statement of an accepted fit. The fit judge may answer,
   but the fitter may not. LifecycleClick.VerdictOn.typing at 011bd50417
   carries the judge's verdict and omissions. Lean does not specify how
   the question reaches a seat."
  [mission-id benefits titles text row wanted catalogue fitted statement seat-id & [owed]]
  (let [{:keys [pattern reading square cite fitter row-id]} fitted
        entry (some #(when (= pattern [(:id %) (:hash %)]) %) (:patterns catalogue))]
    (cond
      (= seat-id fitter) {:refusal :same-seat}
      (not (written? statement)) {:refusal :blank-statement}
      (not (and (set? wanted) (seq wanted))) {:refusal :no-wanted-facts}
      (not= row-id (get-in row [:hole :id])) {:refusal :wrong-row}
      (or (not (string? text))
          (not= (:content-sha256 reading) (host/sha256 (.getBytes ^String text StandardCharsets/UTF_8))))
      {:refusal :text-hash}
      (nil? entry) {:refusal :unknown-pattern}
      :else
      (let [request (assoc (row-context mission-id benefits titles reading row)
                           :kind :adequacy :to seat-id :pattern pattern :statement statement
                           :wanted (vec (sort-by pr-str wanted)))]
        (assoc request :prompt
               (str (context request)
                    "Read only. Change nothing except one new note of your own under "
                    "/home/joe/storage/" seat-id "/, holding your reasons.\n\n"
                    "Take the pattern as fitting this mission. The only question is whether "
                    "the statement is adequate. Judge it against the mission's text.\n\n"
                    (statement-proposal entry square text cite statement
                                        (claim-line mission-id (sort-by pr-str (or owed wanted)) square))
                    "\n" (wanted-text mission-id (:wanted request))
                    adequacy-question
                    "Which of the numbered things would still be missing if work did exactly "
                    "what this statement says? Compare the statement with each one. "
                    "Answer this whatever your verdict.\n\n"
                    collected
                    "Reply with exactly one fenced edn block containing one map with exactly these keys:\n"
                    ":text-sha256 the hash of the bytes you read, a string\n"
                    ":adequacy :adequate or :inadequate\n"
                    ":leaves-out a vector of the numbers of those things; [] if none\n"
                    judge-words
                    ":receipt the path of your note, a string"))))))

(defn read-adequacy
  "Keep the judge's verdict and resolve its numbered omissions against the
   request. LifecycleClick.typingRead handles any disagreement later."
  [request reply]
  (let [response (read-reply request reply)
        {:keys [report exchange]} response
        checked (cond
                  (:refusal response) response
                  (not (and (map? report)
                            (= (set (keys report)) #{:text-sha256 :adequacy :receipt :leaves-out :words})))
                  (merge response (key-reason report #{:text-sha256 :adequacy :receipt :leaves-out :words}))
                  (not= (:text-sha256 report) (get-in request [:reading :content-sha256]))
                  (assoc response :refusal :text-hash)
                  :else response)
        refusal (:refusal checked)
        {:keys [adequacy receipt leaves-out words]} report
        wanted (:wanted request)]
    (cond
      refusal checked
      (not (#{:adequate :inadequate} adequacy)) (assoc checked :refusal :invalid-adequacy)
      (not (written? receipt)) (assoc checked :refusal :blank-receipt)
      (not (written? words)) (assoc checked :refusal :blank-words)
      (not (valid-numbers? leaves-out wanted))
      (assoc checked :refusal :invalid-leaves-out)
      :else {:kind :adequacy-judgment :adequacy adequacy :receipt receipt :words words
             :omitted (numbered-facts leaves-out wanted)
             :judge (:agent-id exchange) :exchange exchange})))

(defn read-fit-judgment
  "Keep the judge's verdict, words and three answers as given. Even when
   they disagree, only LifecycleClick.FitReply.read interprets the verdict."
  [request reply]
  (let [response (read-reply request reply)
        report (:report response)
        checked (cond
                  (:refusal response) response
                  (not (and (map? report)
                            (= (set (keys report)) #{:text-sha256 :verdict :joint :words :receipt})))
                  (merge response (key-reason report #{:text-sha256 :verdict :joint :words :receipt}))
                  (not= (:text-sha256 report) (get-in request [:reading :content-sha256]))
                  (assoc response :refusal :text-hash)
                  :else response)
        refusal (:refusal checked)
        joint (:joint report)]
    (cond
      refusal checked
      (not (#{:fits :does-not :could-not-say} (:verdict report))) (assoc checked :refusal :invalid-verdict)
      (not (written? (:receipt report))) (assoc checked :refusal :blank-receipt)
      (not (written? (:words report))) (assoc checked :refusal :blank-words)
      (not (map? joint)) (assoc checked :refusal :unreadable)
      (not (= (set (keys joint)) #{:tension :ground :result}))
      (merge checked (key-reason joint #{:tension :ground :result}))
      (every? boolean? (vals joint)) (assoc checked :kind :fit-judgment)
      :else (assoc checked :refusal :invalid-joint))))

(defn- judgment-error [fits position judgment]
  (let [{:keys [request agent-id]} (:exchange judgment)]
    (cond
      (:refusal judgment) (select-keys judgment [:refusal :keys])
      (not= :fit-judgment (:kind judgment)) {:refusal :no-judgment}
      (= agent-id (get-in fits [:exchange :agent-id])) {:refusal :same-seat}
      (not= (fit-subject fits position) (dissoc request :kind :to :prompt))
      {:refusal :wrong-request})))

(defn- fitted-answer [fits proposal judgment]
  (let [fitter (:exchange fits)
        judge (:exchange judgment)
        {:keys [joint words verdict]} (:report judgment)
        fitted (merge (dissoc proposal :statement)
                      (select-keys (:request fitter) [:reading :row-id])
                      {:fitter (:agent-id fitter) :judge (:agent-id judge)
                       :joint joint})]
    [fitted (:statement proposal) (assoc joint :words words :said verdict)]))

(defn fits-answer
  "Return the whole fitRow answer and its exchanges, or a refusal with the
   exchanges so far. The click alone records or refuses each fit in order."
  [fits judgments]
  (let [fitter (:exchange fits)
        record {:fit (update fitter :request dissoc :catalogue)
                :judges (mapv :exchange judgments)}
        proposals (:fits fits)
        result (cond
                 (:refusal fits) (dissoc fits :exchange)
                 (not (#{:fits :none-fits} (:kind fits))) {:refusal :no-fit}
                 (< (count judgments) (count proposals))
                 {:refusal :missing-judgment :position (count judgments)}
                 (> (count judgments) (count proposals))
                 {:refusal :extra-judgment :position (count proposals)}
                 (= :none-fits (:kind fits))
                 {:answer [:none-fits {:tension (:none-fits fits) :fitter (:agent-id fitter)
                                       :text-hash (get-in fits [:report :text-sha256])}]}
                 :else
                 (or (some (fn [[position judgment]]
                             (when-let [error (judgment-error fits position judgment)]
                               (assoc error :position position)))
                           (map-indexed vector judgments))
                     {:answer [:fit (mapv (partial fitted-answer fits) proposals judgments)]}))]
    (assoc result :record record)))
