(ns futon2.aif.wm.seat-requests
  "Pure requests and replies for LifecycleClick.VerdictOn.typing, over any
   finite set of facts (mathlib4 6dd29103ce). The fitter names the facts.
   WholeClick is still stated for one fact there, so it has one row.
   The seats supply the judgments. LifecycleFirstFit checks the verdict
   and decides eligibility. Work and judgment supply a partial fill
   observation. The frame still owes the cost and must ground the commit
   before asking a judge.

   The separate fitRow functions implement LifecycleClick.VerdictOn.fit
   and noneFits at dd1120b2f7. They only construct requests and read replies.
   The separate adequacy question reads the two cases of TypingVerdict at
   the same pin. No click calls these functions yet. Lean does not specify
   how a question reaches a seat."
  (:require [clojure.edn :as edn]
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

(defn- context [{:keys [mission-id benefits titles reading row-id typing]}]
  (str "Mission " mission-id "\n"
       (purpose benefits titles)
       "Read " (get-in reading [:source :path]) "\n"
       "SHA-256 of the bytes: " (:content-sha256 reading) "\n"
       "A hole is a part of the mission's work that is not done yet. This one is " row-id ". "
       (if-let [statement (:statement typing)]
         (str "Its present statement: " statement)
         "Nothing has yet been written down about what filling it would mean.")
       "\n"))

(def ^:private collected
  "Agency's caller here is not a seat, so a bell to it fails."
  "Your answer is read from this job when it ends. Send no bell or whistle.\n")

(defn- row-context [mission-id benefits titles reading row]
  {:mission-id mission-id :benefits benefits :titles (select-keys titles (codes benefits))
   :reading reading :row-id (get-in row [:hole :id]) :typing (get-in row [:hole :typing])})

(defn fit-request
  "Keep the text and catalogue for the verdict, outside the prompt. The
   benefits are those of the mission's roster row, as StartInput has them.
   Keep only this mission's titles, outside the Lean verdict."
  [mission-id benefits titles text reading row catalogue refused-ids seat-id]
  (let [request (assoc (row-context mission-id benefits titles reading row)
                       :kind :fit :to seat-id :text text
                       :catalogue catalogue :refused-ids refused-ids)]
    (assoc request :prompt
           (str (context request)
                "Pattern library: " catalogue/default-library-root "\n"
                "Already refused for this question: "
                (if (seq refused-ids) (str/join ", " (sort refused-ids)) "none") "\n"
                "Read only. Change nothing.\n\n"
                "Read the mission. Look in the library for a pattern whose IF and HOWEVER are "
                "things this mission's text says. Its THEN, read in this mission, is your "
                "proposed statement of what filling the hole would mean. Another seat will judge both. "
                "That no pattern fits is as good an answer as a pattern.\n"
                "The pattern file must have exactly one each of IF, HOWEVER, BECAUSE and THEN. "
                "Its ID is on its @flexiarg or @arg line.\n\n"
                collected
                "Reply with exactly one fenced edn block containing one map with exactly these keys:\n"
                ":text-sha256 the hash of the bytes you read, a string\n"
                ":pattern-id the pattern's ID, a string\n"
                ":square a map of :if, :however, :because and :then, each a set of facts. "
                "A fact is a short string you write, saying one thing about this mission. "
                "Under :if, :however and :because put what the text says that answers to that "
                "part of the pattern, and under :then what would be so once the hole is filled. "
                ":however and :then need at least one fact each.\n"
                ":cite a map from every fact in :if, :however and :because, and no other, to "
                "{:start-byte n :end-byte m}, the passage that says it. Offsets count UTF-8 bytes "
                "of the mission file from zero, end exclusive. Cut the bytes to check them.\n"
                ":statement the proposed statement, a string\n"
                "If no pattern fits, give only :text-sha256 and :none-fits, "
                "a string that says what the tension in the mission is."))))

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

(defn- field-error [report required]
  (or (some (fn [key] (when-not (contains? required key)
                        {:refusal :unknown-key :key key}))
            (keys report))
      (some (fn [key] (when-not (contains? report key)
                        {:refusal :missing-key :key key}))
            required)))

(defn- read-reply [request {:keys [job-id agent-id state result]}]
  (let [exchange {:request request :reply result :job-id job-id :agent-id agent-id}
        response (cond
                   (not (#{"done" :done} state)) {:refusal :job-not-done}
                   (not= agent-id (:to request)) {:refusal :wrong-seat}
                   (nil? job-id) {:refusal :missing-key :key :job-id}
                   (not (string? result)) {:refusal :unreadable}
                   :else (block result))]
    (assoc response :exchange exchange)))

(defn- checked-report [request response required]
  (let [report (:report response)]
    (if (:refusal response)
      response
      (merge response
             (or (field-error report required)
                 (when (not= (:text-sha256 report) (get-in request [:reading :content-sha256]))
                   {:refusal :text-hash}))))))

(defn- pattern-for [request id]
  (some #(when (= id (:id %)) %) (get-in request [:catalogue :patterns])))

(defn- fit-errors
  "What the fitter owes, checked by the verdict's own reader before a judge
   is asked. The judge's fields are absent here and are not reported."
  [report]
  (into #{} (filter #(#{:square :cite :statement} (second %)))
        (first-fit/verdict-errors
         [:typing {:fit (select-keys report [:square :cite :statement])}])))

(defn read-fit
  "Keep the complete exchange. A report of no fit is a distinct outcome."
  [request reply]
  (let [response (read-reply request reply)
        none? (contains? (:report response) :none-fits)
        required (if none? #{:text-sha256 :none-fits}
                     #{:text-sha256 :pattern-id :square :cite :statement})
        {:keys [report refusal] :as checked} (checked-report request response required)]
    (cond
      refusal checked
      none? (if (and (string? (:none-fits report)) (not (str/blank? (:none-fits report))))
              (assoc checked :kind :none-fits :none-fits (:none-fits report))
              (assoc checked :refusal :unreadable))
      (seq (fit-errors report)) (assoc checked :refusal :malformed-fit
                                       :fields (fit-errors report))
      :else
      (if-let [pattern (pattern-for request (:pattern-id report))]
        (assoc checked :kind :fit :pattern [(:id pattern) (:hash pattern)])
        (assoc checked :refusal :unknown-pattern)))))

(defn- passage [^bytes bytes {:keys [start-byte end-byte]}]
  (let [unreadable "span does not name readable text"]
    (if (and (integer? start-byte) (integer? end-byte)
             (<= 0 start-byte) (< start-byte end-byte) (<= end-byte (alength bytes)))
      (try
        (str (.decode (.newDecoder StandardCharsets/UTF_8)
                      (ByteBuffer/wrap bytes start-byte (- end-byte start-byte))))
        (catch CharacterCodingException _ unreadable))
      unreadable)))

(defn- citations [^String text cite]
  (let [bytes (.getBytes text StandardCharsets/UTF_8)]
    (str/join "\n" (for [[fact span] cite]
                     (str (pr-str fact) " " (pr-str span) ": " (passage bytes span))))))

(def ^:private adequacy-question
  (str "Is the statement adequate? Would work that does what this statement says realise "
       "the benefit this hole stands for (for a part of a split: its share of the parent's "
       "statement), and could a seat other than the worker check that it had been done?\n\n"))

(defn- statement-proposal [pattern square text cite statement]
  (str "Pattern " (:id pattern) "\n"
       "IF: " (:if pattern) "\nHOWEVER: " (:however pattern)
       "\nBECAUSE: " (:because pattern) "\nTHEN: " (:then pattern)
       "\n\nThe proposal. Facts about this mission under each part: " (pr-str square)
       "\nCited passages (UTF-8 byte offsets, end exclusive):\n"
       (citations text cite)
       "\nProposed statement: " statement "\n"))

(defn judge-request
  "Ask a different seat to judge the fit and the proposed statement."
  [request fit seat-id]
  (cond
    (= seat-id (get-in fit [:exchange :agent-id])) {:refusal :same-seat}
    (not= :fit (:kind fit)) {:refusal :no-fit}
    (not= request (get-in fit [:exchange :request])) {:refusal :wrong-request}
    :else
    (let [{:keys [pattern-id square cite statement]} (:report fit)
          pattern (pattern-for request pattern-id)]
      (if-not pattern
        {:refusal :unknown-pattern}
        (assoc (select-keys request [:mission-id :benefits :titles :reading :row-id :typing])
               :kind :judge :to seat-id :pattern (:pattern fit) :proposal (:report fit)
               :prompt
               (str (context request)
                    "Read only. Change nothing except one new note of your own under "
                    "/home/joe/storage/" seat-id "/, holding your reasons.\n\n"
                    "It is proposed that the pattern below fits this mission, and that its THEN, "
                    "read here, gives the hole's statement. Judge the proposal against the mission's text.\n\n"
                    (statement-proposal pattern square (:text request) cite statement)
                    "\nThere are two questions. Answer both, whatever the first answer is.\n"
                    "1. Does the pattern fit? Do the cited passages say these facts, and are the "
                    "facts what the pattern's IF, HOWEVER and BECAUSE speak of?\n"
                    "2. " adequacy-question
                    collected
                    "Reply with exactly one fenced edn block containing one map with exactly these keys:\n"
                    ":text-sha256 the hash of the bytes you read, a string\n"
                    ":verdict :fits, :does-not or :could-not-say (question 1)\n"
                    ":joint a map of three booleans. :tension, is there a tension here between the "
                    "facts under IF and those under HOWEVER? :ground, do the facts under BECAUSE "
                    "explain that tension? :result, does THEN follow here from those three parts?\n"
                    ":adequacy :adequate or :inadequate (question 2)\n"
                    ":receipt the path of your note, a string"))))))

(defn read-judgment
  "Require both answers and all three joint judgments, even for a non-fit."
  [request reply]
  (let [response (read-reply request reply)
        checked (checked-report request response #{:text-sha256 :verdict :joint :adequacy :receipt})
        joint (get-in checked [:report :joint])]
    (cond
      (:refusal checked) checked
      (not (map? joint)) (assoc checked :refusal :unreadable)
      :else (if-let [error (field-error joint #{:tension :ground :result})]
              (merge checked error)
              (assoc checked :kind :judgment)))))

(defn typing-verdict
  "Combine the accepted read-fit and read-judgment results. Preserve both
   exchanges beside the verdict, where the citations and fit remain visible."
  [fit judgment]
  (let [f (:exchange fit)
        j (:exchange judgment)
        request (:request f)
        report (:report judgment)
        ;; The pattern's hash and texts are kept. The whole library is not.
        record {:fit (update f :request dissoc :catalogue) :judge j}]
    (cond
      (:refusal fit) fit
      (:refusal judgment) judgment
      (not= :fit (:kind fit)) {:refusal :no-fit}
      (not= :judgment (:kind judgment)) {:refusal :no-judgment}
      (= (:agent-id f) (:agent-id j)) {:refusal :same-seat}
      (not= (:report fit) (get-in j [:request :proposal])) {:refusal :wrong-request}
      (not= (:pattern fit) (get-in j [:request :pattern])) {:refusal :wrong-request}
      (not= (:reading request) (get-in j [:request :reading])) {:refusal :wrong-request}
      (not= (:row-id request) (get-in j [:request :row-id])) {:refusal :wrong-request}
      :else
      {:record record
       :verdict [:typing {:text (:text request)
                          :fit (merge (select-keys (:report fit) [:square :cite :statement])
                                      (select-keys report [:verdict :joint])
                                      {:pattern (:pattern fit) :reading (:reading request)
                                       :row-id (:row-id request)
                                       :fitter (:agent-id f) :judge (:agent-id j)})
                          :verdict (:adequacy report) :receipt (:receipt report)}]})))

(def ^:private provisional-work-instructions
  "Work on a new branch in a worktree under /home/joe/worktrees/<repo>/. Commit there. Push nothing, merge nothing and do not edit the mission file. Reload or restart nothing that is running.\n")

(defn work-request
  "Ask about the saved row's statement only when LifecycleClick.canFill holds."
  [mission-id benefits titles text reading rows row-id seat-id]
  (let [row (first (filter #(= row-id (get-in % [:hole :id])) rows))]
    (cond
      (nil? row) {:refusal :unknown-row :row-id row-id}
      (not= :typed (get-in row [:hole :typing :kind])) {:refusal :not-typed :row-id row-id}
      (not (click/can-fill? rows row row-id)) {:refusal :cannot-fill :row-id row-id}
      (not (string? (get-in row [:hole :typing :statement]))) {:refusal :missing-statement :row-id row-id}
      :else
      (let [request (assoc (row-context mission-id benefits titles reading row)
                           :kind :work :to seat-id :text text)]
        (assoc request :prompt
               (str (context request)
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
      (or (field-error artifact #{:repo :commit})
          (when-not (and (string? repo) (.isAbsolute (File. ^String repo))
                         ;; The path goes into the judge's prompt. A line break
                         ;; would let the worker add words of its own there.
                         (not (re-find #"[\p{Cntrl}\u2028\u2029]" repo)))
            {:refusal :invalid-repo})
          (when-not (and (string? commit) (re-matches #"[0-9a-f]{40}" commit))
            {:refusal :invalid-commit})))))

(defn- written? [value]
  (and (string? value) (not (str/blank? value))))

(defn read-work
  "Read a commit or a reason for stopping. Checking that the revision exists
   belongs to the frame, outside this pure reader."
  [request reply]
  (let [response (read-reply request reply)
        stopped? (contains? (:report response) :not-done)
        required (if stopped? #{:text-sha256 :not-done} #{:text-sha256 :artifact :what})
        {:keys [report refusal] :as checked} (checked-report request response required)]
    (cond
      refusal checked
      stopped? (if (written? (:not-done report))
                 (assoc checked :kind :not-done :not-done (:not-done report))
                 (assoc checked :refusal :blank-not-done))
      (not (written? (:what report))) (assoc checked :refusal :blank-what)
      :else (if-let [error (artifact-error (:artifact report))]
              (merge checked error)
              (assoc checked :kind :work)))))

(defn- judgment-subject [request work]
  (assoc (select-keys request [:mission-id :benefits :titles :reading :row-id :typing])
         :artifact (get-in work [:report :artifact])))

(defn work-judge-request
  "Ask about the committed revision, without passing on the worker's account."
  [request work seat-id]
  (cond
    (= seat-id (get-in work [:exchange :agent-id])) {:refusal :same-seat}
    (not= request (get-in work [:exchange :request])) {:refusal :wrong-request}
    (= :not-done (:kind work)) {:refusal :not-done}
    (not= :work (:kind work)) {:refusal :no-work}
    :else
    (let [{:keys [artifact] :as subject} (judgment-subject request work)]
      (assoc subject :kind :work-judge :to seat-id
             :prompt
             (str (context subject)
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
                  ":receipt the path of your note, a nonblank string")))))

(defn read-work-judgment
  "Read the judge's answer and the origin of its evidence."
  [request reply]
  (let [response (read-reply request reply)
        {:keys [report refusal] :as checked}
        (checked-report request response #{:text-sha256 :value :evidence :receipt})]
    (cond
      refusal checked
      (not (#{:passing-witness :recorded-mismatch} (:value report)))
      (assoc checked :refusal :invalid-value)
      (not (#{:external-judgment :independent-replay} (:evidence report)))
      (assoc checked :refusal :invalid-evidence)
      (not (written? (:receipt report))) (assoc checked :refusal :blank-receipt)
      :else (assoc checked :kind :work-judgment))))

(defn fill-observation
  "LifecycleTurn.HoleObservation up to the missing cost. Keep both exchanges
   and identify the provisional instrument. No fill verdict can be made yet."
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
      (not= (judgment-subject request work) (dissoc asked :kind :to :prompt))
      {:refusal :wrong-request}
      :else
      {:record {:work worker :judge judge :provisional #{:instrument}}
       :statement (get-in request [:typing :statement])
       :observation {:hole-id (:row-id request)
                     :instrument (:instrument step/provisional)
                     :value (:value report)
                     :artifact-revision (get-in work [:report :artifact :commit])
                     :author (:agent-id worker) :judge (:agent-id judge)
                     :evidence [(:evidence report) (:receipt report)]}
       :missing #{:cost}})))

(defn fill-verdict
  "Add the measured step cost to a complete fill observation. Only a
   measured total can supply a level. The limits belong to the caller."
  [{:keys [statement observation record]} low medium]
  (when-let [tokens (get-in record [:step-cost :tokens])]
    [:fill statement (assoc observation :cost (cond
                                                 (<= tokens low) :low
                                                 (<= tokens medium) :medium
                                                 :else :high))]))

(defn fits-request
  "Ask for every fit of this row. Answered hashes include accepted fits
   (LifecycleClick.answered). Keep hashes that have no current catalogue ID."
  [mission-id benefits titles text reading row catalogue answered-hashes seat-id]
  (let [request (assoc (row-context mission-id benefits titles reading row)
                       :kind :fits :to seat-id :text text :catalogue catalogue
                       :answered-hashes answered-hashes)
        ids (sort (for [{:keys [id hash]} (:patterns catalogue)
                        :when (contains? answered-hashes hash)]
                    id))]
    (assoc request :prompt
           (str (context request)
                "Pattern library: " catalogue/default-library-root "\n"
                "Already answered for this row and text: "
                (if (seq ids) (str/join ", " ids) "none") "\n"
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
                ":square a map of :if, :however, :because and :then, each a set of facts. "
                "Write each fact as a short string. For the first three give what the text says. "
                "For :then give what would be so once the hole is filled. "
                ":however and :then need at least one fact each.\n"
                ":cite a map from every fact in :if, :however and :because, and no other, "
                "to {:start-byte n :end-byte m}, the passage that says it. Count UTF-8 bytes "
                "from zero, end exclusive. Cut the bytes to check them.\n"
                ":statement your proposed statement, a string"))))

(defn- read-proposal [request position proposal]
  (let [id (:pattern-id proposal)
        pattern (pattern-for request id)
        fields (if (map? proposal)
                 (into (fit-errors proposal)
                       (for [key (keys proposal)
                             :when (not (#{:pattern-id :square :cite :statement} key))]
                         [:fit key]))
                 #{[:fit]})
        fields (cond-> fields (not (string? id)) (conj [:fit :pattern-id]))]
    (cond
      (seq fields) {:refusal :malformed-fit :position position :pattern-id id :fields fields}
      (nil? pattern) {:refusal :unknown-pattern :position position :pattern-id id
                      :fields #{[:fit :pattern-id]}}
      :else (assoc (dissoc proposal :pattern-id) :pattern [id (:hash pattern)]))))

(defn read-fits
  "Read all proposals in the seat's order, preserving repeated patterns.
   A bad proposal refuses the whole reply. Positions are zero-based."
  [request reply]
  (let [response (read-reply request reply)
        none? (contains? (:report response) :none-fits)
        required (if none? #{:text-sha256 :none-fits} #{:text-sha256 :fits})
        {:keys [report refusal] :as checked} (checked-report request response required)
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
          entry (pattern-for request (first pattern))]
      (assoc subject :kind :fit-judge :to seat-id
             :prompt
             (str (context subject)
                  "Read only. Change nothing except one new note of your own under "
                  "/home/joe/storage/" seat-id "/ explaining your judgment.\n\n"
                  "Pattern " (first pattern) "\n"
                  "IF: " (:if entry) "\nHOWEVER: " (:however entry)
                  "\nBECAUSE: " (:because entry) "\nTHEN: " (:then entry)
                  "\n\nFacts proposed for this mission: " (pr-str square)
                  "\nCited passages (UTF-8 byte offsets, end exclusive):\n"
                  (citations (:text request) cite)
                  "\nProposed reading of THEN: " statement "\n\n"
                  "Does the pattern fit? Do the cited passages say these facts, and are the "
                  "facts what the pattern's IF, HOWEVER and BECAUSE speak of? "
                  "Another question will ask whether the statement is adequate.\n\n"
                  collected
                  "Reply with exactly one fenced edn block containing one map with exactly these keys:\n"
                  ":text-sha256 the hash of the bytes you read, a string\n"
                  ":verdict :fits, :does-not or :could-not-say\n"
                  ":joint a map of three booleans, whatever your verdict. "
                  ":tension, is there a tension here between the facts under IF and HOWEVER? "
                  ":ground, do the facts under BECAUSE explain that tension? "
                  ":result, does THEN follow here from those three parts?\n"
                  ":receipt the path of your note, a string")))))

(defn adequacy-request
  "Ask only about the statement of an accepted fit. The fit judge may answer,
   but the fitter may not. No click calls this yet. Lean specifies the judgment,
   not how the question reaches a seat."
  [mission-id benefits titles text row catalogue fitted statement seat-id]
  (let [{:keys [pattern reading square cite fitter row-id]} fitted
        entry (some #(when (= pattern [(:id %) (:hash %)]) %) (:patterns catalogue))]
    (cond
      (= seat-id fitter) {:refusal :same-seat}
      (not (written? statement)) {:refusal :blank-statement}
      (not= row-id (get-in row [:hole :id])) {:refusal :wrong-row}
      (or (not (string? text))
          (not= (:content-sha256 reading) (host/sha256 (.getBytes ^String text StandardCharsets/UTF_8))))
      {:refusal :text-hash}
      (nil? entry) {:refusal :unknown-pattern}
      :else
      (let [request (assoc (row-context mission-id benefits titles reading row)
                           :kind :adequacy :to seat-id :pattern pattern :statement statement)]
        (assoc request :prompt
               (str (context request)
                    "Read only. Change nothing except one new note of your own under "
                    "/home/joe/storage/" seat-id "/, holding your reasons.\n\n"
                    "Take the pattern as fitting this mission. The only question is whether "
                    "the statement is adequate. Judge it against the mission's text.\n\n"
                    (statement-proposal entry square text cite statement)
                    "\n" adequacy-question
                    collected
                    "Reply with exactly one fenced edn block containing one map with exactly these keys:\n"
                    ":text-sha256 the hash of the bytes you read, a string\n"
                    ":adequacy :adequate or :inadequate\n"
                    ":receipt the path of your note, a string"))))))

(defn read-adequacy
  "Read the two cases of TypingVerdict and the judge's receipt. Return the
   pieces only. No click calls this reader yet."
  [request reply]
  (let [response (read-reply request reply)
        {:keys [report refusal exchange] :as checked}
        (checked-report request response #{:text-sha256 :adequacy :receipt})
        {:keys [adequacy receipt]} report]
    (cond
      refusal checked
      (not (#{:adequate :inadequate} adequacy)) (assoc checked :refusal :invalid-adequacy)
      (not (written? receipt)) (assoc checked :refusal :blank-receipt)
      :else {:kind :adequacy-judgment :adequacy adequacy :receipt receipt
             :judge (:agent-id exchange) :exchange exchange})))

(defn read-fit-judgment
  "Read only the fit verdict and its three joint judgments."
  [request reply]
  (let [response (read-reply request reply)
        {:keys [report refusal] :as checked}
        (checked-report request response #{:text-sha256 :verdict :joint :receipt})
        joint (:joint report)]
    (cond
      refusal checked
      (not (#{:fits :does-not :could-not-say} (:verdict report))) (assoc checked :refusal :invalid-verdict)
      (not (written? (:receipt report))) (assoc checked :refusal :blank-receipt)
      (not (map? joint)) (assoc checked :refusal :unreadable)
      :else (if-let [error (field-error joint #{:tension :ground :result})]
              (merge checked error)
              (if (every? boolean? (vals joint))
                (assoc checked :kind :fit-judgment)
                (assoc checked :refusal :invalid-joint))))))

(defn- judgment-error [fits position judgment]
  (let [{:keys [request agent-id]} (:exchange judgment)]
    (cond
      (:refusal judgment) (select-keys judgment [:refusal :key])
      (not= :fit-judgment (:kind judgment)) {:refusal :no-judgment}
      (= agent-id (get-in fits [:exchange :agent-id])) {:refusal :same-seat}
      (not= (fit-subject fits position) (dissoc request :kind :to :prompt))
      {:refusal :wrong-request})))

(defn- fitted-answer [fits proposal judgment]
  (let [fitter (:exchange fits)
        judge (:exchange judgment)
        fitted (merge (dissoc proposal :statement)
                      (select-keys (:request fitter) [:reading :row-id])
                      {:fitter (:agent-id fitter) :judge (:agent-id judge)
                       :joint (get-in judgment [:report :joint])})]
    [fitted (:statement proposal) (get-in judgment [:report :verdict])]))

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
