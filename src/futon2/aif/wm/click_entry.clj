(ns futon2.aif.wm.click-entry
  "One click in a fresh directory. The mission is chosen once. The repeated
   moves follow WholeClick.drive. Layer 1's record is checked before any seat is asked.
   Each move checks and saves the state and ordered patterns before the next choice.
   The files, the seats and the page are outside Lean."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.wm.click-dispatch :as dispatch]
            [futon2.aif.wm.click-ending :as ending-page]
            [futon2.aif.wm.click-steps :as steps]
            [futon2.aif.wm.condition-requests :as conditions]
            [futon2.aif.wm.cost-store :as ledger]
            [futon2.aif.wm.fuel-steps :as fuel-page]
            [futon2.aif.wm.hole-steps :as hole-page]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.learned-preferences :as preferences]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-retype :as retype]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.step-cost :as meter]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.naming-requests :as naming]
            [futon2.aif.wm.occasion-log :as occasion-log]
            [futon2.aif.wm.occasion-store :as occasions]
            [futon2.aif.wm.pattern-catalogue :as catalogue]
            [futon2.aif.wm.pattern-offers :as offers]
            [futon2.aif.wm.pattern-requests :as patterns]
            [futon2.aif.wm.plan-move :as plan]
            [futon2.aif.wm.plan-replan :as replan]
            [futon2.aif.wm.plan-steps :as plan-page]
            [futon2.aif.wm.saved-name :as saved-name]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.seat-jobs :as jobs]
            [futon2.aif.wm.seat-requests :as seats]
            [futon2.aif.wm.selection-feasibility :as feasibility]
            [futon2.aif.wm.selection-skim :as skim]
            [futon2.aif.wm.skim-requests :as skim-requests]
            [futon2.aif.wm.split-requests :as splits]
            [futon2.aif.wm.click-readings :as readings]
            [futon2.aif.wm.whole-click :as whole])
  (:import [java.io IOException]
           [java.nio ByteBuffer]
           [java.nio.channels FileChannel]
           [java.nio.charset StandardCharsets]
           [java.nio.file FileAlreadyExistsException Files Path StandardCopyOption StandardOpenOption]
           [java.nio.file.attribute FileAttribute]
           [java.time Instant]
           [java.util.regex Matcher]))

(defn provisional []
  {:length whole/planned-length
   :fuel {:value 260 :reason "Provisional ruling, claude-67, 05:19 UTC 2 January 2027. Fresh open missions each had two plans. The allowance matches the count on a prepared save with seven fits in hand on seven rows."}
   :returns {:value 1 :reason "claude-67, 2026-12-31 21:24 UTC, item 25. Return a named omission to the lister once."}
   :low {:value 60000 :reason "claude-67, 2026-12-31 15:11 UTC. Rounded first tercile (57,099) of 83 measured single-seat Codex jobs, none a fill. A fill's cost adds its worker and its judge. Replace with measured fills."}
   :medium {:value 130000 :reason "claude-67, 2026-12-31 15:11 UTC. Rounded second tercile (131,475) of the same 83 jobs. Replace with measured fills."}})

(defn- settings [options]
  (let [defaults (provisional)]
    (reduce-kv (fn [table key value]
                 (assoc table key (assoc (get table key) :value value :source :caller)))
               defaults (select-keys options (keys defaults)))))

(defn- new-directory [root]
  (let [parent (.toPath (io/file root "clicks"))
        attrs (make-array FileAttribute 0)]
    (Files/createDirectories parent attrs)
    (loop []
      (let [path (.resolve parent (str (Instant/now)))]
        (if (try (Files/createDirectory path attrs)
                 (catch FileAlreadyExistsException _ nil))
          path
          (recur))))))

(defn replace-text!
  "Publish a whole UTF-8 file by atomic replacement in its own directory.
   The original file is untouched if writing or forcing the temporary fails."
  [file ^String text]
  (let [target (.toAbsolutePath (.toPath (io/file file)))
        dir (.getParent target)
        temp (Files/createTempFile dir ".click-" ".tmp" (make-array FileAttribute 0))]
    (try
      (with-open [channel (FileChannel/open temp (into-array StandardOpenOption [StandardOpenOption/WRITE]))]
        (let [bytes (ByteBuffer/wrap (.getBytes text StandardCharsets/UTF_8))]
          (while (.hasRemaining bytes)
            (.write channel bytes))
          (.force channel true)))
      (Files/move temp target (into-array StandardCopyOption [StandardCopyOption/ATOMIC_MOVE
                                                              StandardCopyOption/REPLACE_EXISTING]))
      (finally
        (Files/deleteIfExists temp)))))

(defn- write-text! [^Path dir filename text]
  (let [path (.resolve dir filename)]
    (Files/writeString path text StandardCharsets/UTF_8
                       (into-array StandardOpenOption [StandardOpenOption/CREATE_NEW
                                                       StandardOpenOption/WRITE]))
    path))

(defn- edn-text [value]
  (binding [*print-length* nil *print-level* nil *print-meta* false
            *print-namespace-maps* false *print-dup* false *print-readably* true]
    (pr-str value)))

(defn- write-edn! [dir filename value]
  (let [path (write-text! dir filename (edn-text value))]
    (when-not (= value (edn/read-string (Files/readString path StandardCharsets/UTF_8)))
      (throw (ex-info "Click file did not round-trip" {:file filename})))))

(defn- read-mission [reading]
  (try
    (let [path (.toPath (io/file (get-in reading [:source :path])))
          bytes (Files/readAllBytes path)]
      (if (= (host/sha256 bytes) (:content-sha256 reading))
        {:text (String. bytes StandardCharsets/UTF_8)}
        {:refusal :text-hash}))
    (catch IOException _ {:refusal :mission-reading-unavailable})))

(defn- writer-for
  ([authors id hash]
   {:pre [(vector? authors) (string? id) (string? hash)]}
   (writer-for authors id hash 0))
  ([authors id hash i]
   {:pre [(vector? authors) (string? id) (string? hash) (<= 0 i (count authors))]
    :decreases (- (count authors) i)}
    (if (= i (count authors))
      nil
      (let [author (get authors i)]
        (if (and (= id (:id author)) (= hash (:hash author)))
          (:writer author)
          (recur authors id hash (inc' i)))))))

(defn- writers
  "Read checked writer pairs in mission id, trail and pair order. A conflict
   is a refusal even if the corresponding file has since disappeared.
   :two-writers is a refusal at the boundary of the specification, not a Lean
   statement: a Listing has one writer, and the Lean does not say how two saves
   come to disagree (claude-67, 2027-01-01). Neither writer is picked."
  ([pairs]
   {:pre [(vector? pairs)]}
   (writers pairs 0 []))
  ([pairs i authors]
   {:pre [(vector? pairs) (<= 0 i (count pairs))]
    :decreases (- (count pairs) i)}
    (if (= i (count pairs))
      authors
      (let [pair (get pairs i)
            key (get pair 0)
            id (get key 0)
            hash (get key 1)
            writer (get pair 1)
            prior (writer-for authors id hash)]
        (cond
          (nil? prior) (recur pairs (inc' i) (conj authors {:id id :hash hash :writer writer}))
          (= prior writer) (recur pairs (inc' i) authors)
          :else {:refusal :two-writers :pattern key :writers [prior writer]})))))

(defn- entry-writings [entry]
  (when (= :written (get entry 0))
    (:patterns (get entry 1))))

(defn- mission-writings [mission]
  (mapcat entry-writings (:trail mission)))

(defn- written-pairs [saved]
  ;; The store has already validated each pair. The map is a file index.
  (let [missions (mapv saved (sort (keys saved)))]
    (vec (mapcat mission-writings missions))))

(defn- listings
  "LifecycleClick.Listing at 53effdc754. Keep the catalogue's order and
   the four texts as read. Only an exact key can supply a writer."
  ([patterns authors]
   {:pre [(vector? patterns) (vector? authors)]}
   (listings patterns authors 0 []))
  ([patterns authors i result]
   {:pre [(vector? patterns) (vector? authors) (<= 0 i (count patterns))]
    :decreases (- (count patterns) i)}
    (if (= i (count patterns))
      result
      (let [pattern (get patterns i)
            id (:id pattern)
            hash (:hash pattern)]
        (recur patterns authors (inc' i)
               (conj result {:key [id hash] :writer (writer-for authors id hash)
                             :parts (select-keys pattern [:if :however :because :then])}))))))

(defn- ordered-parts [{:keys [parts]}]
  [(:if parts) (:however parts) (:because parts) (:then parts)])

(defn- disk-decision
  "Keep the ordered keys and writers and one digest of the ordered parts.
   The full view stays in memory for the move and run checks."
  [decision]
  (if-let [library (get-in decision [:view :library])]
    (assoc-in decision [:view :library]
              {:listings (mapv (juxt :key :writer) library)
               :parts-sha256 (host/sha256 (.getBytes (edn-text (mapv ordered-parts library)) StandardCharsets/UTF_8))})
    decision))

(defn- with-view [input phase root]
  ;; WholeClick's default view has its own library delay. Use the same
  ;; catalogue for the view and the questions, including a caller's root.
  (let [text (memoize (:text input))
        library (delay (do (vreset! phase :catalogue)
                           (if root (catalogue/read-library root) (catalogue/read-library))))
        authors (writers (written-pairs (:saved input)))
        view (fn [id]
               (let [reading (text id)
                     mission (read-mission reading)]
                 (cond
                   (:refusal authors) authors
                   (:refusal mission) mission
                   (:refusal @library) @library
                   :else {:text (:text mission) :text-hash (:content-sha256 reading)
                          :library (listings (vec (:patterns @library)) authors)})))]
    (assoc input :text text :view (memoize view) :catalogue library
           :writer-conflict (when (:refusal authors) authors))))

(defn- for-library [request root]
  (if (and root (:prompt request))
    ;; The first split names the library for both the pattern and the blueprints.
    (update request :prompt (if (= :first-split (:kind request)) str/replace str/replace-first)
            (re-pattern (str "(?m)^Pattern library: "
                             (java.util.regex.Pattern/quote (str catalogue/default-library-root)) "$"))
            (Matcher/quoteReplacement (str "Pattern library: " root)))
    request))

(defn- ask-fits! [input {:keys [row before view]} hole-row reading text
                  {:keys [fitter judge library-root base deadline-ms pause-ms]}]
  (let [answered (set (lifecycle/answered (get-in hole-row [:hole :id])
                                          (:content-sha256 reading) before))
        request (seats/fits-request (:id row) (:kind row) (:titles input) text reading
                                    hole-row (lifecycle/owed before hole-row)
                                    @(:catalogue input) answered fitter)
        question (for-library request library-root)]
    (jobs/fits! question judge (or base jobs/default-base)
                (or deadline-ms jobs/default-deadline-ms)
                (or pause-ms jobs/default-pause-ms) view before)))

(defn- ask-writer! [input {:keys [row before action]} text
                    {:keys [fitter library-root base deadline-ms pause-ms]}]
  (let [request (patterns/write-pattern-request (:id row) (:kind row) (:titles input)
                                                text before (second action)
                                                @(:catalogue input) fitter)]
    (jobs/write-pattern! (for-library request library-root) (:date input)
                         (or base jobs/default-base)
                         (or deadline-ms jobs/default-deadline-ms)
                         (or pause-ms jobs/default-pause-ms))))

(defn- replacement-fit [view before hole-row patterns {:keys [fit statement]}]
  ;; The withdrawal names the key and text. Recover the first eligible
  ;; full pattern in supply order, as SituatedRetyping.withdrawals does.
  (let [n (count patterns) i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (when (< i n)
        (let [pattern (get patterns i)
              candidate (and (= fit (:pattern pattern))
                             (retype/candidate? view before hole-row pattern statement))]
          (cond
            (:refusal candidate) candidate
            candidate pattern
            :else (recur (inc' i))))))))

(defn- replacement-prompt [request before withdrawal]
  (if (or (:refusal request) (nil? withdrawal))
    request
    (let [diagnosis (get-in before [:trail (:position withdrawal) 6 :review :diagnosis])]
      (assoc request :prompt
             (str "The previous statement was:\n" (:old withdrawal)
                  "\n\nThe judge of the work found that statement at fault and wrote:\n"
                  (:words diagnosis) "\n\n"
                  "The question below is about the proposed replacement.\n\n"
                  (:prompt request))))))

(defn- ask-adequacy! [input {:keys [view before row action patterns withdrawal]} hole-row text
                      {:keys [judge base deadline-ms pause-ms]}]
  ;; LifecycleClick.heldFit at c409f86ef3 retains the original fit judge.
  ;; Ask this click's judge and use the answering seat for the typing.
  (let [[_ id key] action
        offered (when-not withdrawal (plan/catalogue view before patterns))
        fitted (cond
                 withdrawal (replacement-fit view before hole-row patterns withdrawal)
                 (:refusal offered) offered
                 :else (some (fn [[p _]] (when (= [id key] [(:row-id p) (:pattern p)]) p)) offered))
        note (when (and (nil? withdrawal) fitted (not (:refusal fitted)))
               (lifecycle/full-note view before hole-row key))]
    (cond
      (:refusal fitted) fitted
      (:refusal note) note
      (or (nil? fitted) (and (nil? withdrawal) (nil? note))) {:refusal :no-fit-in-hand}
      :else
      (let [statement (:statement (or withdrawal note))
            wanted (get-in before [:mission :want-of id])
            request (seats/adequacy-request (:id row) (:kind row) (:titles input) text hole-row
                                            wanted @(:catalogue input) fitted statement judge
                                            (lifecycle/owed before hole-row))
            result (jobs/adequacy! (replacement-prompt request before withdrawal) (or base jobs/default-base)
                                   (or deadline-ms jobs/default-deadline-ms)
                                   (or pause-ms jobs/default-pause-ms))]
        (if (:refusal result)
          result
          (assoc result :answer [:typing (assoc fitted :judge (:judge result))
                                 statement (:receipt result) (:adequacy result) (:omitted result) (:words result)]))))))

(defn- ask-fill! [{:keys [work-judge base deadline-ms worker-deadline-ms pause-ms]} request before]
  ;; The saved mission lets fill! leave out questions about a repeated commit.
  (jobs/fill! request work-judge (or base jobs/default-base)
              (or worker-deadline-ms jobs/default-deadline-ms)
              (or deadline-ms jobs/default-deadline-ms)
              (or pause-ms jobs/default-pause-ms)
              before))

(defn- ask-split!
  "LifecycleClick.askReply at 6eb3288f90 checks the draft after the seats
   answer. A declined division is a no-answer verdict. Questions, deadlines
   and token counts are outside Lean."
  [input {:keys [row before action view]} text
   {:keys [fitter judge library-root base deadline-ms pause-ms]}]
  (let [catalogue @(:catalogue input)
        request (splits/first-split-request (:id row) (:kind row) (:titles input)
                                            text {:saved before} (second action) view catalogue fitter)
        result (jobs/first-split! (for-library request library-root) before catalogue judge
                                  (or base jobs/default-base)
                                  (or deadline-ms jobs/default-deadline-ms)
                                  (or pause-ms jobs/default-pause-ms) view)]
    (cond
      (:proposal result) (assoc result :answer [:proposals [(:proposal result)]])
      :else result)))

(defn- ask-split-review!
  "LifecycleClick.pending and reviewReply at 6eb3288f90. Send only the
   waiting draft. The seat and the cost limits are outside Lean."
  [input {:keys [row before action view]} reading
   {:keys [judge library-root base deadline-ms pause-ms] :as options}]
  (let [[_ id name] action
        draft (some #(when (= name (:name %)) %) (split/pending view before id))]
    (if-not draft
      {:refusal :no-draft}
      (let [request (splits/split-review-request (:id row) (:kind row) (:titles input)
                                                 reading before draft @(:catalogue input) judge)
            {:keys [low medium]} (settings options)
            result (jobs/split-review! (for-library request library-root) (:value low) (:value medium)
                                       (or base jobs/default-base)
                                       (or deadline-ms jobs/default-deadline-ms)
                                       (or pause-ms jobs/default-pause-ms))]
        (if (:proposal result)
          (assoc result :answer [:review (:proposal result)])
          result)))))

(defn- ask-seats! [phase input {:keys [row before action] :as decision} options]
  (let [[kind row-id] action
        rows (get-in before [:mission :rows])
        hole-row (some #(when (= row-id (get-in % [:hole :id])) %) rows)
        ;; A typed row can retain an earlier statement reading. Reopen
        ;; today's pinned file for work, even when the row still names the old one.
        reading (if (= :attempt-fill kind)
                  ((:text input) (:id row))
                  (get-in hole-row [:hole :place :reading]))]
    (vreset! phase :read-text)
    (let [{:keys [text refusal]} (read-mission reading)]
      (if refusal
        {:refusal refusal}
        (case kind
          :ask-split (do (vreset! phase :ask-split)
                         (ask-split! input decision text options))
          :split-by (do (vreset! phase :split-by)
                        (ask-split-review! input decision reading options))
          :fit-row (do (vreset! phase :fit)
                       (ask-fits! input decision hole-row reading text options))
          :write-pattern (do (vreset! phase :write-pattern)
                             (ask-writer! input decision text options))
          :type-hole (do (vreset! phase :typing)
                         (ask-adequacy! input decision hole-row text options))
          :attempt-fill (let [request (seats/work-request (:id row) (:kind row) (:titles input)
                                                          text reading before row-id (:worker options))]
                          (vreset! phase :fill)
                          (ask-fill! options request before)))))))

(defn- added-job [exchange]
  ;; The worker's argument and the second reading, each with its seat.
  (when (:job-id exchange)
    {:job-id (:job-id exchange) :seat (or (:agent-id exchange) (get-in exchange [:request :to]))}))

(defn- job-ids [{:keys [fit judges judge work writer draft rebuttal second-judge part-judge]}]
  (cond-> {}
    (added-job part-judge) (assoc :part-judge (added-job part-judge))
    (added-job rebuttal) (assoc :rebuttal (added-job rebuttal))
    (added-job second-judge) (assoc :second-judge (added-job second-judge))
    (:job-id fit) (assoc :fit (:job-id fit))
    (:job-id draft) (assoc :draft (:job-id draft))
    (:job-id work) (assoc :work (:job-id work))
    (:job-id writer) (assoc :writer (:job-id writer))
    (:job-id judge) (assoc :judge (:job-id judge))
    (seq judges) (assoc :judges (vec (keep :job-id judges)))))

(defn- report-outcome [answer]
  ;; LifecycleClick.seenReport at 164c727567 belongs to the attempt.
  ;; Hand it the entire reply, including the worker and the row.
  (let [verdict (seats/not-done-verdict answer)]
    (if (:refusal verdict)
      {:kind :no-verdict :outside-lean true :refusal (:refusal verdict)}
      {:verdict verdict})))

(defn- refused-judge-report
  "What the first judge reported when its fault could not be read (P-A9-45).
   The whole reading is refused; the ending page tells it."
  [answer]
  (when (= :invalid-fault (:refusal answer))
    {:judge-report (select-keys (:report answer) [:value :receipt :fault])
     :fault-judge (get-in answer [:record :judge :agent-id])
     :fault-reason (:reason answer)}))

(defn- with-question
  "LifecycleClick.VerdictOn.withReading through seats/with-reading, when
   the row was an open part of a standing split. :question says what was
   sent; whether the click took the reading is read from the save."
  [answer result]
  (if (and (contains? answer :split-index) (contains? result :verdict))
    (let [{:keys [reply question]} (seats/with-reading (:verdict result) (:split-index answer)
                                                       (:part-answer answer))]
      (assoc (assoc result :verdict reply) :question question))
    result))

(defn- outcome [answer]
  (let [{:keys [kind refusal record observation]} answer
        exchange (:work record)
        work (when-let [artifact (:artifact exchange)]
               (merge artifact (select-keys exchange [:branches :changed :closed-set :merged])))]
    (cond
      refusal (merge {:kind :no-verdict :outside-lean true :refusal refusal}
                     (select-keys answer [:writer-judged]) work (refused-judge-report answer))
      (:answer answer) {:verdict (:answer answer)}
      (= :not-done kind) (report-outcome answer)
      observation {:verdict (seats/fill-verdict answer)}
      :else {:kind :no-verdict :outside-lean true :refusal :missing-verdict})))

(defn- beliefs [saved id]
  {:typing (lifecycle/typing-belief saved id)
   :fill (lifecycle/prior saved [:attempt-fill id])})

(defn- save-costs! [phase input table saved]
  ;; The frame writes the table only after the mission. If the table
  ;; refuses, the saved move and its write result are recovery evidence.
  (vreset! phase :save-costs)
  (let [root (.getParentFile (io/file (str (:saved-dir input))))
        result (ledger/write-costs! root (:previous-costs input) table)]
    (when (:refusal result)
      {:kind :refused :refusal :costs :reason (:refusal result) :saved saved})))

(defn- save-preferences! [phase input previous book saved]
  ;; The frame publishes the book after costs. A saved step can be
  ;; recovered for either table independently.
  (vreset! phase :save-preferences)
  (let [root (.getParentFile (io/file (str (:saved-dir input))))
        result (ledger/write-preferences! root previous book)]
    (when (:refusal result)
      (cond-> {:kind :refused :refusal :preferences :reason (:refusal result)}
        saved (assoc :saved saved)))))

(defn- perform-step [input {:keys [before view decision] :as choice} verdict]
  ;; WholeClick.complete on an already chosen move, with a single supplied
  ;; verdict. The layer applies its compared move before the frame measures it.
  (if (contains? input :fuel)
    (let [record (whole/complete (assoc choice :kind :work) (constantly verdict)
                                 1 (:preferences input) (:fuel input))
          trace (:trace record)
          move (get (:moves trace) 0)]
      (if move {:move move :decision decision :view (:view trace)}
          {:reason (:reason record)}))
    (whole/step before view decision verdict)))

(defn- choice-valid? [input {:keys [view before patterns decision comparison]}]
  (let [horizon (:value whole/planned-length)]
    (if (contains? input :fuel)
      (and (map? comparison) (replan/check view before patterns horizon (:fuel input) comparison))
      (plan/check view before patterns horizon decision))))

(defn- occasion-coverage []
  ;; The keeper's ruling: the frame has no checked help coverage yet.
  :unknown)

(defn- occasion-reading [click date move]
  {:date date :place {:click click :move move :trail nil}})

(defn- occasion-boundary [state view saved at]
  (let [{:keys [click move]} (:place at)
        number (if (nil? move) 0 (inc' move))
        trigger (if (nil? move) (str "Start of click " click ".")
                    (str "After move " number " of click " click "."))]
    (occasion-log/at-boundary state view saved at (str click "/" number "/")
                              trigger (occasion-coverage))))

(defn- occasion-value [id state saved at]
  {:form 1 :mission-id id :log (:log state) :pending (:pending state)
   :trail (+' 0 (count (:trail saved))) :through (select-keys (:place at) [:click :move])})

(defn- occasion-refused [stage reason]
  {:kind :refused :refusal :occasions :occasion-stage stage :reason reason})

(defn- start-occasion! [dir phase root first-choice problem]
  (vreset! phase :occasion-start)
  (if problem
    (merge (occasion-refused :recovery (:reason problem)) (select-keys problem [:place]))
    (let [id (get-in first-choice [:row :id])
          saved (:before first-choice)
          old (occasions/read-occasion root id)
          click (str (.getFileName ^Path dir))
          date (ledger/instant-number click)
          at (occasion-reading click date nil)]
      (if (:refusal old)
        (occasion-refused :read (:refusal old))
        ;; An answer whose help was not written when it was given is read
        ;; here, before this click's trail count passes it.
        (let [state (or (:value old) {:log [] :pending []})
              answered (occasion-log/after-operator-answers state (:trail saved) (get state :trail 0) date)
              boundary (if (= :refused (:status answered)) answered
                           (occasion-boundary (:state answered) (:view first-choice) saved at))]
          (if (= :refused (:status boundary))
            (occasion-refused (if (= :refused (:status answered)) :answers :boundary)
                              (or (:menu boundary) (:reason boundary)))
            (let [value (occasion-value id (:state boundary) saved at)
                  result (occasions/write-occasion! root id (:value old) value)]
              (if (:refusal result)
                (occasion-refused :write (:refusal result))
                {:occasion-value value :occasion-date date}))))))))

(defn- prepare-occasion! [dir phase input view after-view record saved]
  (when-let [previous (:occasion-value input)]
    (vreset! phase :occasion-prepare)
    (let [move (dec' (parse-long (str (.getFileName ^Path dir))))
          at (occasion-reading (get-in previous [:through :click]) (:occasion-date input) move)
          checked (occasion-log/after-move (select-keys previous [:log :pending]) view record at)
          read-refusal (when (= :refused (:status checked)) (or (:menu checked) (:reason checked)))
          boundary (when-not read-refusal (occasion-boundary (:state checked) after-view saved at))
          boundary-refusal (when (= :refused (:status boundary)) (or (:menu boundary) (:reason boundary)))
          value (if read-refusal {:refusal read-refusal}
                    (occasion-value (:id record) (:state (if boundary-refusal checked boundary)) saved at))]
      ;; The keeper's prospect belongs to the move journal before the
      ;; mission write. Recovery publishes it only for a saved step.
      (write-edn! dir "occasions.edn" value)
      {:value value :refusal (or read-refusal boundary-refusal)
       :stage (if read-refusal :after-move :boundary)})))

(defn- publish-occasion! [phase input id prepared saved]
  (when prepared
    (vreset! phase :occasion-publish)
    (let [value (:value prepared)
          root (.getParentFile (io/file (str (:saved-dir input))))
          written (when-not (:refusal value)
                    (occasions/write-occasion! root id (:occasion-value input) value))
          refusal (if (:refusal written)
                    (occasion-refused :write (:refusal written))
                    (when (:refusal prepared) (occasion-refused (:stage prepared) (:refusal prepared))))]
      (when refusal (assoc refusal :saved saved)))))

(defn- write-offers! [^Path dir view before after action]
  (when (= :fit-row (get action 0))
    (let [click (str (.getFileName (.getParent (.getParent dir))))
          move (parse-long (str (.getFileName dir)))
          report (offers/from-move click move view before after action)]
      ;; The frame keeps a reader refusal as evidence. Neither the report
      ;; nor an unavailable report file decides how the click ends.
      (try
        (write-edn! dir "offers.edn"
                    (if (= :refused (get report :status)) report (dissoc report :not-judged)))
        (catch IOException _ nil)
        (catch clojure.lang.ExceptionInfo _ nil)))))

(defn- save-step! [dir phase input {:keys [before action row view patterns] :as choice} verdict stepped measured]
  (let [after (get-in measured [:move :after])
        id (:id row)
        hole-id (second action)
        supply (whole/extend-patterns patterns before view action verdict)
        entry (peek (:trail after))
        record (assoc (:move measured) :kind :work :id id :patterns supply
                :delivered (lifecycle/delivered after)
                :beliefs {:before (beliefs before hole-id) :after (beliefs after hole-id)
                          :used (lifecycle/prior before action)})
        record (if (and (#{:ask-split :split-by} (first action))
                        (= :rejected (first entry))
                        (< (count (:trail before)) (count (:trail after))))
                 (assoc record :limit-words (split/limit-words before entry))
                 record)
        _ (vreset! phase :check)
        failures (cond-> #{}
                   (not (choice-valid? input choice))
                   (conj :decision)
                   (not= stepped (perform-step input choice verdict))
                   (conj :step))
        checked {:valid? (empty? failures) :failures failures}]
    (vreset! phase :record)
    (write-edn! dir "record.edn" (dissoc record :comparison))
    (vreset! phase :check-result)
    (write-edn! dir "check.edn" checked)
    (if-not (:valid? checked)
      {:kind :refused :refusal :invalid-check}
      (do
        (vreset! phase :save)
        (let [prepared (prepare-occasion! dir phase input view (:view stepped) record (:next-saved measured))
              _ (vreset! phase :save)
              written (store/write! (:saved-dir input) input {:record (assoc record :after (cost/persisted after))})]
          (vreset! phase :write-result)
          (write-edn! dir "write.edn" written)
          (if (:refusal written)
            (select-keys (assoc written :kind :refused) [:kind :refusal :file :entry])
            (let [published (or (save-costs! phase input (:costs measured) (:file written))
                                (save-preferences! phase input (:previous-preferences input)
                                                   (:preferences measured) (:file written))
                                (publish-occasion! phase input id prepared (:file written)))]
              (when (= :written (get written :status))
                (write-offers! dir view before after action))
              (or published
                  (cond-> {:after (:next-saved measured) :patterns supply :step measured :saved (:file written)}
                    prepared (assoc :occasion-value (:value prepared)))))))))))

(defn- canonical [root]
  (.toPath (.getCanonicalFile (io/file root))))

(defn- private-library? [root]
  ;; claude-67, 20:23 UTC: no proposed file in the live library or below it.
  (and root (not (.startsWith (canonical root) (canonical catalogue/default-library-root)))))

(defn- publish-pattern!
  "File publication is outside Lean. Keep the original catalogue and add
   only the verified entry. A failed check never removes a proposed file."
  [input root {:keys [file pattern-file answer]}]
  (let [target (io/file pattern-file)
        path (:path file)
        id (get-in answer [1 0 :pattern :pattern 0])
        failure {:kind :refused :pattern-file pattern-file}]
    (try
      (if-not (private-library? (.getParentFile target))
        (assoc failure :refusal :live-library)
        (do
          (write-text! (.toPath (io/file root)) path (:text file))
          (vreset! (:published input) pattern-file)
          (let [verified (catalogue/read-library root)
                entry (some #(when (and (= id (:id %)) (= path (:path %)) (= (:hash file) (:hash %))) %)
                            (:patterns verified))]
            (if entry
              {:catalogue (update @(:catalogue input) :patterns conj entry)}
              (assoc failure :refusal :pattern-not-readable)))))
      (catch FileAlreadyExistsException _ (assoc failure :refusal :pattern-exists))
      (catch IOException _ (assoc failure :refusal :pattern-write)))))

(defn- measured-step [{:keys [costs preferences]} stepped measurement]
  (let [receipt (whole/receipt-for (get-in stepped [:move :action]) measurement)]
    (if (= :refused (:status receipt))
      receipt
      (let [result (whole/after-receipt costs preferences stepped receipt)]
        ;; A cut retains the old mission projection. The enacted event
        ;; still consumes its receipt in WholeClick.replayPreferences.
        (if (:cut result)
          (assoc result :preferences (whole/learn-move preferences (:move result)))
          result)))))

(defn- apply-verdict! [dir phase input {:keys [measurement] :as choice} answer root verdict]
  (vreset! phase :complete)
  (let [stepped (perform-step input choice verdict)
        entry (peek (get-in stepped [:move :after :trail]))
        measured (when (:move stepped) (measured-step input stepped measurement))]
    (cond
      (not (:move stepped)) {:kind :no-verdict :outside-lean true :refusal (:reason stepped)}
      (= :refused (:status measured)) {:kind :outside-lean :reason (:reason measured)}
      (not (:move measured)) measured
      :else
      (let [published (when (and (:file answer) (= :written (first entry))
                                 (some #{(get-in verdict [1 0 :pattern :pattern])}
                                       (map first (get-in entry [1 :patterns]))))
                        (vreset! phase :publish-pattern)
                        (publish-pattern! input root answer))]
        (if (:refusal published)
          published
          (merge (save-step! dir phase input choice verdict stepped measured) published))))))

(defn- comparison-text [comparison fuel]
  (str (str/join "\n" (fuel-page/decision-lines comparison fuel nil))
       "\nNo count yet comes from a mission really worked on. The allowance is provisional.\n"))

(defn- choice-pages!
  "Write the pages of one choice inside the mission, for reading a click a
   step at a time. There is no layer 3 page when the plan did not hand over.
   Outside Lean. A page that cannot be made says so and stops no work."
  [dir phase {:keys [decision comparison]} fuel note]
  (vreset! phase :choice-pages)
  (doseq [[file make] [["layer-2.txt" plan-page/steps] ["layer-3.txt" hole-page/steps]]
          :let [text (try
                       (if (and comparison (= "layer-2.txt" file))
                         (str note (comparison-text comparison fuel)
                              (when (and (= :complete (get-in comparison [:record :label 0]))
                                         (get-in decision [:decision :plan]))
                                (str "\n" (steps/page (make decision)))))
                         (let [parts (make decision)]
                           (when (seq parts) (str note (steps/page parts)))))
                       (catch Exception e
                         (str "This page could not be made from the record. "
                              (.getName (class e)) ": " (ex-message e) "\n")))]
          :when text]
    (write-text! dir file text)))

(defn- last-choice!
  "A choice or preview at the end leads to no move directory."
  [^Path dir phase {:keys [decision view comparison] :as choice} fuel]
  (let [path (Files/createDirectories (.resolve dir "last-choice") (make-array FileAttribute 0))]
    (when comparison (write-edn! path "comparison.edn" comparison))
    (choice-pages! path phase (assoc choice :decision (assoc decision :view view)) fuel
                   (when (= :act (:kind decision))
                     "The click ended here. It did not make the move chosen below.\n\n"))))

(defn- step-id [^Path dir suffix]
  (str (.getFileName dir) "/" suffix))

(defn- move! [^Path dir phase input decision options n]
  (vreset! phase :move-directory)
  (let [path (Files/createDirectories (.resolve dir (str "moves/" n)) (make-array FileAttribute 0))]
    (vreset! phase :move-decision)
    (write-edn! path "decision.edn" (disk-decision (select-keys decision [:action :decision :before :view :patterns])))
    (when-let [comparison (:comparison decision)]
      (write-edn! path "comparison.edn" comparison))
    (choice-pages! path phase decision (:fuel input) nil)
    (let [response (ask-seats! phase input decision options)
          root (:library-root options)
          answer (cond-> response
                   (:file response) (assoc :pattern-file (str (io/file root (get-in response [:file :path])))))
          ids (job-ids (:record answer))
          result (with-question answer (outcome answer))]
      (vreset! phase :exchanges)
      (write-edn! path "seats.edn" (cond-> answer (:question result) (assoc :question (:question result))))
      (when-let [conflict (:writer-judged answer)]
        (replace-text! (.toFile (.resolve path "layer-2.txt"))
                       (str (when-let [comparison (:comparison decision)]
                              (comparison-text comparison (:fuel input)))
                            (steps/page (plan-page/steps (assoc (:decision decision) :writer-judged conflict))))))
      (assoc (if-let [verdict (:verdict result)]
               (let [limits (settings options)
                     mark (meter/mark (:record answer) (get-in limits [:low :value])
                                     (get-in limits [:medium :value]))]
                 (apply-verdict! path phase input (assoc decision :measurement [(step-id dir n) mark])
                                 answer root verdict))
               result)
             :jobs ids))))

(defn- next-choice! [^Path dir phase n view after patterns fuel]
  (vreset! phase :next-choice)
  (let [comparison (when (some? fuel)
                     (replan/decide view after patterns (:value whole/planned-length) fuel))
        decision (cond
                   (:refusal comparison) comparison
                   comparison (:move comparison)
                   (lifecycle/delivered after) {:kind :held-already}
                   :else (whole/plan after view patterns))
        action (case (:kind decision)
                 :held-already :done
                 :returned [:returned (:reasons decision)]
                 :missing-pattern [:missing-pattern (:row decision) (:key decision)]
                 (:action decision))
        choice {:decision decision :action action}]
    ;; next.edn is a preview, including at the length. The comparison will
    ;; be recorded separately if this is a move or a terminal decision.
    (write-edn! (.resolve dir (str "moves/" n)) "next.edn"
                (cond-> choice
                  (= :act (:kind decision)) (assoc :prior (lifecycle/prior after action))))
    (if comparison (assoc choice :comparison comparison) choice)))

(defn- save-ending!
  "Close the checked trace with WholeClick.closeStore. Return write receipts
   stay in return.edn. A length ending goes in the enclosing ending.edn."
  [dir phase input id trace ending]
  (let [kind (:kind ending)
        returned? (= :returned kind)]
    (vreset! phase (if returned? :save-return :save-length-ending))
    (let [closed (whole/close-store (:saved input) id trace (count (:moves trace)))
          after (get closed id)
          record {:kind :work :id id :after after :patterns (:patterns trace)}
          _ (when returned?
              ;; The frame needs the intended persistent state as well
              ;; as the receipt if the process dies before return.edn.
              (write-edn! dir "wait.edn" {:id id :receipt (:wait trace) :after after}))
          written (store/write! (:saved-dir input) input {:record record})]
      (when returned?
        (write-edn! dir "return.edn" written))
      (if (:refusal written)
        (cond-> (merge ending {:kind :refused :ended kind} (select-keys written [:refusal :file :entry]))
          (not returned?) (assoc :length-entry nil))
        (if returned?
          (let [table (cost/update-costs (or (:previous-costs input) (:costs input)) (:wait trace))]
            (or (when-let [error (or (save-costs! phase input table (:file written))
                                      (save-preferences! phase input (:previous-preferences input)
                                                         (whole/learn-wait trace (:previous-preferences input))
                                                         (:file written)))]
                  (assoc (merge ending error) :ended :returned))
                (assoc ending :saved (:file written))))
          (assoc ending :saved (:file written) :length-entry (peek (:trail after))))))))

(defn- with-waiting-drafts
  "Hand the pages names from LifecycleSplit.pending at the completed checkpoint."
  [ending {:keys [last view]}]
  (let [hash (:text-hash view)
        waiting (into []
                      (for [row (get-in last [:mission :rows])
                            :let [id (get-in row [:hole :id])]
                            proposal (split/pending view last id)]
                        [:draft id hash (:name proposal)]))]
    (if (seq waiting)
      (assoc ending :pending-drafts waiting)
      ending)))

(defn- close-preferences! [dir phase input record book ending]
  (let [id (:click-id input)
        relation (when (= :work (:kind record))
                   (get (run/supplied-relations (:raw input) [(:id record)]) (:id record)))
        class (whole/record-class record relation)
        expected (whole/preference-at input record (count (get-in record [:trace :moves])))
        actual (when-not (:refusal class) (preferences/close-click book id class))]
    (if (or (:refusal class) (= :refused (:status actual)) (not= expected actual))
      (assoc ending :kind :refused :ended (:kind ending) :refusal :preferences
                    :reason (or (:refusal class) (:reason actual) :preference-replay))
      (do
        ;; The frame writes a durable witness of the checked close before
        ;; publishing its book. Recovery uses the class read here.
        (vreset! phase :preference-close)
        (write-edn! dir "close.edn" {:id id :class class :relation relation})
        (if-let [error (save-preferences! phase input book actual (:saved ending))]
          (assoc (merge ending error) :ended (:kind ending))
          ending)))))

(defn- check-fuel-run [input length first-choice trace]
  (let [record (merge {:kind :work :id (get-in first-choice [:row :id]) :run (:run first-choice)
                       :action (:action first-choice) :length length :fuel (:fuel input) :trace trace}
                      (select-keys trace [:plan-ties :hole-ties :tie-order :tie-note :conventions]))]
    (whole/check input length {:record record :store (whole/store-at (:saved input) record length)})))

(defn- fuel-summary [ending fuel trace pending]
  (if (nil? fuel)
    ending
    (let [comparisons (mapv (fn [move] (:comparison move)) (:moves trace))
          decisions (conj comparisons (or (:terminal trace) pending))
          summary (fuel-page/fuel-lines fuel decisions)]
      (merge ending {:fuel fuel :plans-compared (:largest summary) :fuel-lines (:lines summary)}))))

(defn- write-fuel-trace! [dir trace fuel]
  (when (some? fuel)
    ;; Move comparisons live next to their move files. A terminal choice is
    ;; the only comparison in this trace header and belongs to no move.
    (write-edn! dir "trace.edn"
                (assoc (select-keys trace [:ending :terminal :wait :list-issue :conventions])
                       :fuel fuel))))

(defn- check-run!
  "Replay the recorded verdicts from the original supply before closing
   the trace. The move files already hold the completed prefix."
  [dir phase input starting length {:keys [before view patterns row] :as first-choice} trace ending]
  (vreset! phase :run-check)
  (let [fuel (:fuel input)
        checked (if (some? fuel)
                  (check-fuel-run starting length first-choice trace)
                  (whole/check-trace length before view patterns trace (:list-issue ending)
                                     (:costs input) (:preferences input)))
        ending (fuel-summary (with-waiting-drafts ending trace) fuel trace nil)]
    (write-fuel-trace! dir trace fuel)
    (write-edn! dir "run-check.edn" checked)
    (cond
      (not (:valid? checked))
      (cond-> (assoc ending :kind :refused :refusal :invalid-run-check :ended (:kind ending))
        (= :length-reached (:kind ending)) (assoc :length-entry nil))
      :else
      (let [result (if (#{:returned :length-reached} (:kind ending))
                     (save-ending! dir phase input (:id row) trace ending)
                     ending)]
        (if (= :refused (:kind result))
          result
          (let [book (:previous-preferences input)
                book (if (= :returned (:kind result)) (whole/learn-wait trace book) book)]
            (close-preferences! dir phase input {:kind :work :id (:id row) :trace trace}
                                book result)))))))

(defn- count-ties [counts move]
  (cond-> counts
    (seq (:plan-ties move)) (update :plan-ties inc)
    (seq (:hole-ties move)) (update :hole-ties inc)))

(defn- trace-counts [trace ties fuel]
  (let [counted (merge trace ties {:tie-order :listed-order})
        noted (if (or (pos? (:plan-ties ties)) (pos? (:hole-ties ties)))
                (assoc counted :tie-note "Tied, taken in listed order.") counted)]
    (if (some? fuel)
      (assoc noted :conventions (count (filter (fn [move] (some? (:convention move))) (:moves trace))))
      noted)))

(declare work-with-occasion!)

(defn- work!
  "WholeClick.drive at 761fc87acf. Every comparison gets the allowance
   afresh and uses the full planning horizon. Count ties on completed
   moves. The final next.edn is a preview outside the trace.
   The keeper starts the occasion record after comparison and before any
   move question. Skim and list questions can already have been asked."
  [dir phase input first-choice options limits ties issue]
  (let [occasion (start-occasion! dir phase (:root options) first-choice (:occasion-refusal options))]
    (if (:refusal occasion)
      (fuel-summary occasion (:fuel input) {} (:comparison first-choice))
      (work-with-occasion! dir phase (merge input occasion) first-choice options limits ties issue))))

(defn- work-with-occasion! [dir phase input first-choice options limits ties issue]
  (let [length (get-in limits [:length :value])
        row (:row first-choice)
        id (:id row)
        fuel (:fuel input)
        starting input
        ending {:moves 0 :jobs [] :list-issue issue}
        trace (cond-> {:moves [] :last (:before first-choice) :view (:view first-choice)
                       :patterns (:patterns first-choice) :list-issue issue}
                (nil? fuel) (assoc :decisions [])
                (not= (:preferences input) (preferences/initial-book))
                (assoc :starting-preferences (:preferences input)))]
    ^{:decreases (-' length (:moves ending))}
    (loop [input input table (:costs input) book (:preferences input) choice first-choice ending ending trace trace]
      (let [{:keys [action before decision comparison]} choice
            n (:moves ending)
            ending (assoc ending :action action)
            trace (trace-counts trace @ties fuel)
            length-entry (when (and (some? fuel) (>= n length) (not (lifecycle/delivered before)))
                           (whole/length-entry trace length))
            withdrawal (when (and (some? fuel) (< n length) (= :type-hole (get action 0)))
                         (retype/withdrawal (:view choice) before (:patterns choice) action))
            unwritable? (and (vector? action) (= :write-pattern (first action)) (not (private-library? (:library-root options))))
            _ (when (or (lifecycle/delivered before) (>= n length) (not= :act (:kind decision)) unwritable?)
                (last-choice! dir phase choice fuel))
            finish (fn [result fields]
                     (check-run! dir phase input starting length first-choice
                                 (let [ended (assoc trace :ending result)]
                                   (cond
                                     (and (some? fuel) (< n length)) (assoc ended :terminal comparison)
                                     (and (nil? fuel) (contains? #{:returned :missing-pattern} (:kind fields)))
                                     (assoc ended :end-decision decision)
                                     :else ended))
                                 (merge ending fields)))]
        (cond
          (:refusal length-entry)
          (fuel-summary (with-waiting-drafts
                          (merge ending {:kind :outside-lean :reason [:plan-refusal (:refusal length-entry)]})
                          trace) fuel trace nil)
          (lifecycle/delivered before)
          (finish :delivered {:kind :delivered})
          (>= n length)
          (finish [:length-reached length] {:kind :length-reached :length length
                                           :reason (str "ended at planned length " length)})
          (:refusal decision)
          (fuel-summary
           (with-waiting-drafts (merge ending {:kind :outside-lean :reason [:plan-refusal (:refusal decision)]}) trace)
           fuel trace comparison)
          (= :missing-pattern (:kind decision))
          (finish action (select-keys decision [:kind :row :key]))
          (= :returned (:kind decision))
          (let [wait (whole/receipt-for :stop [(step-id dir "wait") [:whole :low]])]
            (if (= :refused (:status wait))
              (fuel-summary (merge ending {:kind :outside-lean :reason (:reason wait)}) fuel trace comparison)
              (check-run! dir phase input starting length first-choice
                          (merge trace {:ending action :wait wait}
                                 (if (some? fuel) {:terminal comparison} {:end-decision decision}))
                          (merge ending (select-keys decision [:kind :reasons]) {:wait wait}))))
          (:refusal withdrawal)
          (fuel-summary (merge ending {:kind :outside-lean :reason [:withdrawal-refusal (:refusal withdrawal)]})
                        fuel trace comparison)
          unwritable?
          (fuel-summary (with-waiting-drafts (merge ending {:kind :not-built :reason :write-pattern}) trace)
                        fuel trace comparison)
          :else
          (let [question-choice (if withdrawal (assoc choice :withdrawal withdrawal) choice)
                move (move! dir phase (assoc (assoc input :costs table) :preferences book)
                            question-choice options (inc n))
                progress (-> ending (assoc :moves (inc n)) (update :jobs conj (:jobs move)))]
            (if-let [after (:after move)]
              (let [{step :move view :view costs :costs learned :preferences cut :cut} (:step move)
                    supply (:patterns move)
                    _ (vswap! ties count-ties step)
                    progress (assoc progress :saved (:saved move))
                    advanced (merge trace {:moves (conj (:moves trace) step) :last after :view view :patterns supply})
                    advanced (if (nil? fuel)
                               (assoc advanced :decisions (conj (:decisions trace) decision))
                               advanced)]
                (if cut
                  (check-run! dir phase (assoc input :previous-preferences learned) starting length first-choice
                              (assoc (trace-counts advanced @ties fuel) :ending cut)
                              (assoc progress :kind :unmeasured :mark (second cut)))
                  (let [next (next-choice! dir phase (inc n) view after supply fuel)]
                    (recur (cond-> (-> input (assoc :previous-costs costs :previous-preferences learned)
                                       (assoc-in [:saved id] (cost/persisted after))
                                       (assoc-in [:patterns id] supply))
                             (:catalogue move) (assoc :catalogue (delay (:catalogue move)))
                             (:occasion-value move) (assoc :occasion-value (:occasion-value move)))
                           costs learned (assoc next :row row :view view :before after :patterns supply)
                           progress advanced))))
              (fuel-summary (with-waiting-drafts (merge progress (dissoc move :jobs :catalogue)) trace)
                            fuel trace comparison))))))))

(defn- check-choice!
  "SelectionRunRecord.Valid on the run that chose this mission. The check
   replays layer 1 from the same reading of the field. It chooses nothing."
  [dir phase input decision]
  (vreset! phase :layer-1-check)
  (let [checked (run/check (:raw (whole/ready input)) (:run decision))]
    (write-edn! dir "layer-1-check.edn" checked)
    checked))

(defn- text-change
  "Compare the disk rows before LifecycleClick.refresh with the reading
   pinned for this click. The report is outside Lean."
  [saved reading]
  (let [now (:content-sha256 reading)
        rows (vec (for [{:keys [hole]} (get-in saved [:mission :rows])
                        :let [old (get-in hole [:place :reading :content-sha256])]
                        :when (not= old now)]
                    {:row (:id hole) :hash old :kind (get-in hole [:typing :kind])}))]
    (when (seq rows) {:now now :rows rows})))

(defn- text-move
  "The disk rows whose text is unchanged and whose file is now at another
   path (LifecycleClick.reanchorMoved). Changed bytes are text-change's.
   The report is outside Lean."
  [saved reading]
  (let [now (get-in reading [:source :path])
        rows (vec (for [{:keys [hole]} (get-in saved [:mission :rows])
                        :let [old (get-in hole [:place :reading])
                              path (get-in old [:source :path])]
                        :when (and (= (:content-sha256 old) (:content-sha256 reading)) (not= path now))]
                    {:row (:id hole) :path path :kind (get-in hole [:typing :kind])}))]
    (when (seq rows) {:now now :rows rows})))

(defn read-saves [root]
  (store/read-store (io/file root "saved")))

(defn- list-summary [{:keys [kind refusal left-out record]}]
  (cond-> {:kind (or kind refusal)
           :step-cost (:step-cost record)
           :jobs (mapv (fn [round]
                         (into {} (keep (fn [[role exchange]]
                                          (when-let [id (:job-id exchange)] [role id])))
                               round))
                       (:rounds record))}
    (seq left-out) (assoc :left-out (mapv :words left-out))))

(defn- ask-conditions!
  "WholeClick.startIssue and LifecycleClick.JudgedList.issue at 6eb3288f90.
   The seats, questions, deadlines, token counts and returns are outside
   Lean. Only the chosen fresh row can ask. Before posting, check the
   ordinary start without a list and the same pinned view it will use."
  [dir phase {:keys [raw saved text view fact titles]} options limits result id]
  (when-not (lifecycle/begun? (get saved id))
    (let [row (some #(when (= id (:id %)) %) (:roster raw))
          reading (text id)]
      (when (and row (not= :none (:kind row))
                 (= :work (:kind (whole/row-to-start row reading saved (fact id))))
                 (let [current (view id)]
                   (and (not (:refusal current))
                        (= (:content-sha256 reading) (:text-hash current)))))
        (vreset! phase :conditions)
        (let [request (conditions/conditions-request id (:kind row) titles (:text (view id))
                                                     reading (:lister options))
              answer (jobs/settle-conditions! request (:judge options) (get-in limits [:returns :value])
                                              (or (:base options) jobs/default-base)
                                              (or (:deadline-ms options) jobs/default-deadline-ms)
                                              (or (:pause-ms options) jobs/default-pause-ms))]
          (write-edn! dir "conditions.edn" answer)
          (vreset! result (assoc answer :mission id))
          (:list answer))))))

(defn- list-not-saved
  "A settled list is saved with the first move. A skim file alone does
   not save the list. A refused store read cannot establish its absence."
  [root {:keys [mission] judged :list}]
  (when judged
    (let [store (read-saves root)]
      (when (and (not (:refusal store))
                 (not-any? (fn [entry] (= [:conditions judged] entry))
                           (get-in store [:saved mission :trail])))
        {:list-not-saved true}))))

(defn- capture-reading [input key ids]
  (let [read-value (get input key)]
    (into {} (map (fn [id] [id (read-value id)])) ids)))

(defn- capture-skim-input [input]
  ;; The same pins and memoized readers are used by the skim and the work.
  (let [ids (get-in input [:raw :pub :candidates])
        texts (capture-reading input :text ids)
        view (:view input)
        views (into {} (map (fn [id]
                              (let [reading (get texts id)]
                                [id (if (get-in reading [:source :path])
                                      (view id)
                                      (or (when (:refusal reading) reading)
                                          {:refusal :mission-reading-unavailable}))]))) ids)]
    (assoc input :text texts :view views :fact (capture-reading input :fact ids))))

(defn- skim-refusal? [result]
  (or (:refusal result) (= :refused (:status result)) (= :outside-lean (:kind result))))

(defn- skim-decision [decision]
  (when decision
    (assoc (select-keys decision [:kind :action :reason :why]) :mission (get-in decision [:row :id]))))

(defn- skim-handoff [initial handoff]
  ;; WholeClickNaming.origin needs the original field row, before the saved
  ;; name was applied. A nil origin and an absent record have different meanings.
  (let [ordinary (:ordinary handoff)
        id (get-in ordinary [:row :id])
        row (when id (first (filter (fn [candidate] (= id (:id candidate)))
                                    (get-in initial [:raw :roster]))))]
    (cond-> {:kind (:kind handoff) :tie (:tie handoff) :skipped (:skipped handoff)
             :wide (skim-decision (:wide handoff)) :ordinary (skim-decision ordinary)}
      (and (= :work (:kind ordinary)) row)
      (assoc :origin (saved-name/origin row (:before ordinary))))))

(defn- skim-history-item [asked]
  (assoc (select-keys asked [:leaders :by-rank :best :after])
         :mission (:id asked) :key (get-in asked [:request :key])
         :before (get-in asked [:note :before]) :note (:note asked)))

(defn- record-skim! [dir record]
  (replace-text! (.toFile (.resolve ^Path dir "skim.edn")) (edn-text record)))

(defn- read-click-record [^Path dir filename]
  (try
    (with-open [reader (java.io.PushbackReader. (io/reader (.toFile (.resolve dir filename)) :encoding "UTF-8"))]
      (let [record (edn/read {:eof nil} reader)]
        (when (and (map? record) (= ::end (edn/read {:eof ::end} reader)))
          record)))
    (catch Exception _ nil)))

(defn- check-skim [initial handoff recorded]
  ;; WholeClickSkim.dispatch and checkpoint at d05413fffe. Reuse the same
  ;; pure handoff and read no seat, list, disk save or field again.
  (let [questions (:questions recorded)]
    (when (vector? questions)
      (let [size (count questions)
            i 0]
        ^{:decreases (-' size i)}
        (loop [state (dispatch/begin initial) i i]
          (cond
            (skim-refusal? state) nil
            (= i size)
            (let [replayed (dispatch/after-readings state)]
              (when (and (not (skim-refusal? replayed))
                         (= (:history handoff) (:history replayed))
                         (= (skim-handoff initial handoff) (skim-handoff initial replayed)
                            (select-keys recorded [:kind :tie :skipped :wide :ordinary :origin])))
                replayed))
            :else
            (let [item (get questions i)
                  advanced (dispatch/take-reading state (:reply item))
                  replayed-item (skim-history-item (peek (:history advanced)))]
              (when (and (not (skim-refusal? advanced))
                         (= replayed-item (select-keys item (keys replayed-item))))
                (recur advanced (inc' i))))))))))

(defn- invalid-skim-check []
  {:kind :refused :refusal :invalid-skim-check :phase :skim :outside-lean true})

(defn- skim-question [input {:keys [id request]} reader]
  (let [saved (get (:saved input) id)
        rows (get-in saved [:mission :rows])
        ids (when saved (mapv (fn [row] (get-in row [:hole :id])) rows))]
    (skim-requests/skim-request id (:text request) (get (:text input) id)
                                reader (:failure request) (:rows request) ids)))

(defn- unknown-jobs [answer roles]
  (let [record (:record answer)
        unknown (get-in record [:step-cost :unknown])]
    (vec (keep (fn [role]
                 (when (contains? unknown role)
                   (or (get-in record [role :job-id]) (name role))))
               roles))))

(defn- write-passive! [input id after]
  ;; Skims and naming turns have no receipt. The store's existing write
  ;; carrier compares and preserves the pattern supply with the mission.
  (store/write! (:saved-dir input) input
                {:record {:kind :work :id id :after after :patterns (get (:patterns input) id [])}}))

(defn- take-skim! [phase state {:keys [id request] :as ask} options]
  (vreset! phase :skim-question)
  (let [input (:input state)
        question (skim-question input ask (:reader options))
        answer (jobs/skim! question (:judge options) (or (:base options) jobs/default-base)
                           (or (:deadline-ms options) jobs/default-deadline-ms)
                           (or (:pause-ms options) jobs/default-pause-ms))
        record (assoc (select-keys ask [:leaders :by-rank :best])
                      :mission id :key (:key request) :record (:record answer)
                      :reply (:reply answer) :file nil :asked? (some? (get-in answer [:record :reader :job-id]))
                      :before (:chance (feasibility/from-save (get (:saved input) id)))
                      :after nil)
        ending {:mission id :phase :skim :outside-lean true}]
    (if-not (:reply answer)
      {:item (assoc record :refusal (:refusal answer))
       :ending (assoc ending :kind :no-verdict :refusal (:refusal answer)
                      :seat (or (:seat answer) (:reader options)))}
      (let [advanced (dispatch/take-reading state (:reply answer))]
        (if (skim-refusal? advanced)
          {:item (assoc record :refusal (or (:refusal advanced) (:reason advanced)))
           :ending (assoc ending :kind :refused :refusal :skim-save
                          :reason (or (:refusal advanced) (:reason advanced)))}
          (do
            (vreset! phase :skim-save)
            (let [written (write-passive! input id (get-in advanced [:input :saved id]))
                  kept? (= :written (:status written))
                  item (if kept?
                         (assoc (merge record (skim-history-item (peek (:history advanced))))
                                :file (:file written))
                         (assoc record :refusal (:refusal written)))]
              (cond
                (not kept?)
                {:item item
                 :ending (merge ending {:kind :refused :refusal (:refusal written) :reason :skim-write}
                                (select-keys written [:file :entry]))}

                (nil? (get-in answer [:record :step-cost :tokens]))
                {:item item
                 :ending (assoc ending :kind :unmeasured :saved (:file written)
                                :unknown-jobs (unknown-jobs answer [:reader :judge]))}

                :else {:item item
                       :state (assoc-in advanced [:input :patterns id] (get (:patterns input) id []))}))))))))

(defn- skim-stop [result]
  (assoc (select-keys result [:reason :refusal :why :id :entry])
         :phase :skim :outside-lean true
         :kind (if (or (:refusal result) (= :refused (:status result))) :refused :outside-lean)))

(defn- skim-click! [dir phase initial options]
  ;; WholeClickSkim.drive at f80f00d402. The layer owns the remaining pool;
  ;; each completed question is persisted before taking its next offer.
  (loop [state (dispatch/begin initial) questions []]
    (if (skim-refusal? state)
      (let [record {:questions questions :refusal (skim-stop state)}]
        (record-skim! dir record)
        {:ending (:refusal record) :skim record})
      (let [round (skim/skim-next (:input state) (:left state))
            record {:questions questions :skipped (:skipped state)}]
        (if-let [ask (:ask round)]
          (let [{:keys [item ending] next-state :state} (take-skim! phase state ask options)
                next-questions (conj questions item)
                next-record (assoc record :questions next-questions)]
            (record-skim! dir next-record)
            (if ending
              {:ending ending :skim next-record}
              (recur next-state next-questions)))
          (let [handoff (dispatch/after-readings state)
                final-record (merge record (skim-handoff initial handoff))]
            (record-skim! dir final-record)
            (if (skim-refusal? handoff)
              {:ending (skim-stop handoff) :skim final-record}
              (if-let [replayed (check-skim initial handoff (read-click-record dir "skim.edn"))]
                {:handoff handoff :replayed replayed :skim final-record}
                {:ending (invalid-skim-check) :skim final-record}))))))))

(defn- with-conditions [input dir phase options limits listing]
  (cond-> input
    (:conditions options) (assoc :conditions (memoize (:conditions options)))
    (:lister options) (assoc :conditions (memoize (partial ask-conditions! dir phase input
                                                           options limits listing)))))

(defn- write-starting-settings! [dir phase input limits]
  (vreset! phase :settings)
  (write-edn! dir "provisional.edn" limits)
  (write-edn! dir "costs-before.edn" (:costs input))
  (write-edn! dir "preferences-before.edn" (:preferences input)))

(defn- write-layer-one! [dir phase decision opening]
  (vreset! phase :decision)
  (write-edn! dir "decision.edn" (disk-decision (dissoc decision :comparison)))
  (vreset! phase :page)
  (write-text! dir "layer-1.txt" (str opening "\n\n" (steps/page (steps/steps (:run decision))))))

(defn- continue-click! [dir phase input decision options limits ties listing recovery opening]
  (let [list-refusal (when (and (:refusal @listing) (not= :still-left-out (:refusal @listing)))
                       (select-keys @listing [:refusal :role :round]))
        id (get-in decision [:row :id])
        issue (when (= :work (:kind decision)) (whole/start-issue input id))
        changed (when (= :work (:kind decision))
                  (text-change (get-in input [:saved id]) (get-in decision [:start :text])))
        moved (when (= :work (:kind decision))
                (text-move (get-in input [:saved id]) (get-in decision [:start :text])))]

    (write-layer-one! dir phase decision opening)
    (write-starting-settings! dir phase input limits)
    (cond->
     (cond
      list-refusal
      (merge {:kind :no-verdict :outside-lean true :mission id} list-refusal)
      (and (= :outside-lean (:kind decision)) (= :two-writers (:reason decision)))
      (assoc (:writer-conflict input) :kind :no-verdict :outside-lean true)
      (and (= :outside-lean (:kind decision)) (realized? (:catalogue input))
           (:refusal @(:catalogue input)))
      {:kind :no-verdict :outside-lean true :refusal (:refusal @(:catalogue input))}
      (= :no-mission (:kind decision))
      (if (:valid? (check-choice! dir phase input decision))
        (close-preferences! dir phase input {:kind :no-mission}
                            (:previous-preferences input) {:kind :no-mission})
        {:kind :refused :refusal :invalid-layer-1-check})
      (not= :work (:kind decision)) (select-keys decision [:kind :why :reason])
      :else
      (assoc (if (:valid? (check-choice! dir phase input decision))
               (work! dir phase input decision
                      (assoc options :occasion-refusal (get-in recovery [:occasion-refusals id]))
                      limits ties issue)
               {:kind :refused :refusal :invalid-layer-1-check :list-issue issue})
             :mission id))
      (seq (:not-carried recovery)) (assoc :not-carried (:not-carried recovery))
      @listing (assoc :conditions (list-summary @listing))
      changed (assoc :text-changed changed)
      moved (assoc :text-moved moved))))

(defn- skim-work-choice [input ordinary replayed]
  (if (and (= :work (:kind ordinary)) (:conditions input))
    (let [id (get-in ordinary [:row :id])
          decision (whole/decision-for-target input (:run ordinary) (:target ordinary))
          ;; decision-for-target has already read the list when needed.
          ;; Pass that value, never the callback, to the replayed choice.
          judged (when-not (lifecycle/begun? (get (:saved input) id))
                   ((:conditions input) id))
          checked (whole/decision-for-target (assoc (:input replayed) :conditions {id judged})
                                             (get-in replayed [:ordinary :run])
                                             (get-in replayed [:ordinary :target]))]
      (when (= (skim-decision decision) (skim-decision checked))
        decision))
    ordinary))

(defn- titled-benefits [titles]
  ;; The field gives the titles beside the raw record. Keep Lean String order.
  (mapv (fn [code] [code (get titles code)]) (menu/sort-ids (keys titles))))

(defn- naming-question [handoff reader]
  (let [id (:id handoff)
        start (:start handoff)
        input (:input handoff)]
    (naming/naming-request (assoc start :kind (:benefits start))
                           (get-in input [:view id :text]) (:text start)
                           (titled-benefits (:titles input)) (get (:store handoff) id) reader)))

(defn- naming-fault [id fault]
  (merge {:kind :refused :phase :naming :mission id :outside-lean true
          :refusal (or (:refusal fault) (:reason fault))}
         (select-keys fault [:entry :file :reason])))

(defn- recorded-skim-reply [item]
  (:reply item))

(defn- naming-checked? [initial record skim-file naming-file]
  (and (vector? (:questions skim-file))
       (contains? naming-file :proposal)
       (= (get-in record [:turn :id]) (:mission naming-file))
       (:valid? (dispatch/check-naming initial (mapv recorded-skim-reply (:questions skim-file))
                                        (:proposal naming-file) record))))

(defn- naming-entries [turn]
  ;; Keep the actual new entries for the briefing, without a second store.
  (let [trail (get-in turn [:closed :trail])
        start (count (get-in turn [:before :trail]))]
    (mapv (fn [index] (get trail index)) (range start (count trail)))))

(defn- save-naming! [dir phase initial handoff answer]
  ;; WholeClickNaming.Turn.closed and storeAt, WholeClickSkim.dispatch
  ;; and checkpoint at d05413fffe. Only the closed mission is published.
  (let [id (:id handoff)
        turn (dispatch/naming-turn handoff (:proposal answer))
        record (if (skim-refusal? turn) turn
                   (dispatch/dispatch-record initial handoff (:proposal answer)))]
    (if (skim-refusal? record)
      (naming-fault id record)
      (let [closed (get-in record [:store id])
            unknown (unknown-jobs answer [:proposer :judge])
            benefit (get-in closed [:mission :entry :link 1])
            previous (get-in handoff [:store id :mission :entry :link 1])
            note {:mission id :proposal (:proposal answer) :record (:record answer)
                  :why (:why turn) :awaiting-purpose (:awaiting-purpose record)
                  :cost-known? (some? (get-in answer [:record :step-cost :tokens]))
                  :entries (naming-entries turn) :previous-name previous
                  :link (get-in closed [:mission :entry :link])}]
        (vreset! phase :naming-record)
        (write-edn! dir "naming.edn" note)
        (vreset! phase :naming-check)
        (if-not (naming-checked? initial record (read-click-record dir "skim.edn")
                                 (read-click-record dir "naming.edn"))
          (naming-fault id {:refusal :invalid-naming-check})
          (do
            (vreset! phase :naming-save)
            (let [written (write-passive! (:input handoff) id closed)]
              (if (:refusal written)
                (naming-fault id written)
                (cond-> {:kind :naming :mission id :why (:why turn)
                         :benefit benefit :saved (:file written)}
                  (seq unknown) (assoc :unknown-jobs unknown))))))))))

(defn- name-mission! [dir phase initial handoff options]
  ;; The frame handles transport separately from WholeClickNaming.asked.
  ;; A present nil is the turn's silence. A missing reply makes no turn.
  (vreset! phase :naming-question)
  (let [id (:id handoff)
        question (naming-question handoff (:reader options))]
    (if (:refusal question)
      (naming-fault id question)
      (let [answer (jobs/name! question (:judge options) (or (:base options) jobs/default-base)
                               (or (:deadline-ms options) jobs/default-deadline-ms)
                               (or (:pause-ms options) jobs/default-pause-ms))]
        (if (contains? answer :proposal)
          (save-naming! dir phase initial handoff answer)
          (do
            (write-edn! dir "naming.edn" (assoc (select-keys answer [:refusal :seat :record]) :mission id))
            {:kind :no-verdict :phase :naming :outside-lean true :mission id
             :seat (:seat answer) :refusal (:refusal answer)}))))))

(defn- start-skim-click! [dir phase initial options limits ties listing recovery]
  (let [captured (capture-skim-input initial)
        catalogue (:catalogue initial)
        refused (or (:writer-conflict initial)
                    (when (and (realized? catalogue) (:refusal @catalogue))
                      {:refusal (:refusal @catalogue)}))]
    (if refused
      (do (write-text! dir "layer-1.txt" (steps/skim-opening {:questions []}))
          (write-starting-settings! dir phase initial limits)
          (assoc refused :kind :no-verdict :outside-lean true))
      (let [{:keys [handoff replayed ending skim]} (skim-click! dir phase captured options)
            opening (if-let [record (read-click-record dir "skim.edn")]
                      (steps/skim-opening record (get-in handoff [:ordinary :run]))
                      "The record of questions before choosing could not be read.")]
        (cond
          ending
          (do (write-text! dir "layer-1.txt" opening)
              (write-starting-settings! dir phase initial limits)
              ending)

          (= :naming (:kind handoff))
          (do (write-layer-one! dir phase (assoc (:wide handoff) :kind :naming) opening)
              (write-starting-settings! dir phase initial limits)
              (name-mission! dir phase captured handoff options))

          :else
          (let [input (with-conditions (:input handoff) dir phase options limits listing)
                ;; Keep the verified ordinary target. A wide-only winner
                ;; never supplies conditions to this call.
                decision (skim-work-choice input (:ordinary handoff) replayed)
                result (if decision
                         (continue-click! dir phase input decision options limits ties listing recovery opening)
                         (do (write-text! dir "layer-1.txt" opening)
                             (write-starting-settings! dir phase initial limits)
                             (invalid-skim-check)))]
            (if (some (fn [item] (:file item)) (:questions skim))
              (assoc result :skim-saved true)
              result)))))))

(defn- fuel-input [limits]
  (if (contains? limits :fuel) {:fuel (get-in limits [:fuel :value])} {}))

(defn- run-click! [dir phase {:keys [paths root] :as options} ties published listing]
  (let [saved-dir (io/file root "saved")
        previous (read-saves root)
        recovery (when-not (:refusal previous)
                   (vreset! phase :read-costs)
                   (ledger/start! root (:saved previous)))]
    (cond
      (:refusal previous) (assoc previous :kind :refused)
      (:refusal recovery) (assoc recovery :kind :refused)
      :else
      (do
        (vreset! phase :read-field)
        (let [limits (settings options)
              initial (-> (readings/read-input! paths (:saved previous))
                          (with-view phase (:library-root options))
                          (into (fuel-input limits))
                          (assoc :costs (:costs recovery) :previous-costs (:previous-costs recovery)
                                 :preferences (:preferences recovery)
                                 :previous-preferences (:previous-preferences recovery)
                                 :click-id (str (.getFileName ^Path dir))
                                 :patterns (:patterns previous) :saved-dir saved-dir :date (subs (str (.getFileName ^Path dir)) 0 10)
                                 :published published))]
          (vreset! phase :decide)
          (let [result (if (:reader options)
                         (start-skim-click! dir phase initial options limits ties listing recovery)
                         (let [input (with-conditions initial dir phase options limits listing)]
                           ;; Lean always has a reader. Omitting it is an option of the frame.
                           (continue-click! dir phase input (whole/decide input) options limits ties listing recovery
                                            "No reader seat was given, so no question was asked before choosing.")))]
            (if-let [refusals (:occasion-refusals recovery)]
              (assoc result :occasion-refusals refusals)
              result)))))))

(defn argument-refusal
  "Check the click arguments before any I/O. Return nil when usable."
  [{:keys [fitter judge worker work-judge lister reader] :as options}]
  (if-let [missing (some #(when (nil? (get options %)) %) [:root :paths :fitter :judge :worker :work-judge])]
    {:kind :refused :refusal :missing-argument :key missing}
    (if-let [reason (or (:refusal (whole/fuel-refusal (fuel-input (settings options))))
                        (cond
                      (not-every? #(and (string? %) (not (str/blank? %)))
                                  [fitter judge worker work-judge]) :unnamed-seat
                      (and (contains? options :lister) (not (seats/written? lister))) :unnamed-seat
                      (and (contains? options :reader) (not (seats/written? reader))) :unnamed-seat
                      (or (= fitter judge) (= worker work-judge) (= lister judge) (= reader judge)) :same-seat
                      (and lister (contains? options :conditions)) :conflicting-conditions
                      (and lister (contains? options :returns)
                           (not (and (integer? (:returns options)) (<= 0 (:returns options))))) :invalid-returns
                      :else nil))]
      {:kind :refused :refusal reason}
      nil)))

(defn- interrupted-fuel-summary [dir options]
  (let [fuel (:fuel (fuel-input (settings options)))]
    (when (some? fuel)
      (let [moves (.listFiles (io/file (str dir) "moves"))
            decisions (mapv (fn [^java.io.File move]
                              (read-click-record (.toPath move) "comparison.edn"))
                            moves)
            terminal (:terminal (read-click-record dir "trace.edn"))
            summary (fuel-page/fuel-lines fuel (conj decisions terminal))]
        {:fuel fuel :plans-compared (:largest summary)
         :fuel-lines (conj (:lines summary) "These counts cover the comparisons recorded before the click failed.")}))))

(defn click!
  "Run one click and return the ending also written to ending.edn.
   Optional :on-start receives the new directory as a string before any read.
   Optional :reader asks questions before choosing a mission.
   Optional :fuel sets the allowance for each comparison of plans.
   Optional :conditions supplies a judged list by mission id. Alternatively
   :lister asks for it once, with :judge and the provisional :returns limit.
   The decision,
   start issue and replay share one reading before any save.
   Missing arguments, a seat with no name and a repeated seat are refused
   before any I/O. LifecycleClick's invalidFitJudge (25f9208733) rejects an
   unnamed fit judge, and the same bad answer could use up every move."
  [{:keys [root on-start] :as options}]
  (or (argument-refusal options)
    (let [dir (new-directory root)
          phase (volatile! :read-store)
          ties (volatile! {:plan-ties 0 :hole-ties 0})
          published (volatile! nil)
          listing (volatile! nil)]
      (try
        (when on-start (on-start (str dir)))
        (let [result (run-click! dir phase options ties published listing)
              ending (merge {:directory (str dir) :jobs [] :moves 0}
                            (if (contains? result :fuel) result
                                (fuel-summary result (:fuel (fuel-input (settings options))) {} nil))
                            (when @published {:pattern-file @published})
                            (list-not-saved root @listing)
                            @ties)]
          (vreset! phase :ending)
          (write-edn! dir "ending.edn" ending)
          (vreset! phase :ending-page)
          (write-text! dir "ending.txt" (ending-page/read-page (str dir)))
          ending)
        (catch Throwable e
          (try
            (write-edn! dir "ending.edn"
                        (cond-> (assoc @ties :kind :exception :step @phase :directory (str dir)
                                      :class (.getName (class e)) :message (ex-message e))
                          @published (assoc :pattern-file @published)
                          true (merge (list-not-saved root @listing)
                                      (interrupted-fuel-summary dir options))))
            (write-text! dir "ending.txt" (ending-page/read-page (str dir)))
            (catch Throwable secondary (.addSuppressed e secondary)))
          (throw e))))))
