(ns futon2.aif.wm.click-entry
  "One click in a fresh directory. The mission is chosen once. The repeated
   moves follow WholeClick.drive. Layer 1's record is checked before any seat is asked.
   Each move checks and saves the state and ordered patterns before the next choice.
   The files, the seats and the page are outside Lean."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.wm.click-ending :as ending-page]
            [futon2.aif.wm.click-steps :as steps]
            [futon2.aif.wm.condition-requests :as conditions]
            [futon2.aif.wm.cost-store :as ledger]
            [futon2.aif.wm.hole-steps :as hole-page]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.learned-preferences :as preferences]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.step-cost :as meter]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.pattern-catalogue :as catalogue]
            [futon2.aif.wm.pattern-requests :as patterns]
            [futon2.aif.wm.plan-move :as plan]
            [futon2.aif.wm.plan-steps :as plan-page]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.seat-jobs :as jobs]
            [futon2.aif.wm.seat-requests :as seats]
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

(defn- ask-adequacy! [input {:keys [view before row action patterns]} hole-row text
                      {:keys [judge base deadline-ms pause-ms]}]
  ;; LifecycleClick.heldFit at c409f86ef3 retains the original fit judge.
  ;; Ask this click's judge and use the answering seat for the typing.
  (let [[_ id key] action
        offered (plan/catalogue view before patterns)
        fitted (when-not (:refusal offered)
                 (some (fn [[p _]] (when (= [id key] [(:row-id p) (:pattern p)]) p)) offered))
        note (when fitted (lifecycle/full-note view before hole-row key))]
    (cond
      (:refusal offered) offered
      (nil? note) {:refusal :no-fit-in-hand}
      (:refusal note) note
      :else
      (let [statement (:statement note)
            wanted (get-in before [:mission :want-of (second action)])
            request (seats/adequacy-request (:id row) (:kind row) (:titles input) text hole-row
                                            wanted @(:catalogue input) fitted statement judge
                                            (lifecycle/owed before hole-row))
            result (jobs/adequacy! request (or base jobs/default-base)
                                   (or deadline-ms jobs/default-deadline-ms)
                                   (or pause-ms jobs/default-pause-ms))]
        (if (:refusal result)
          result
          (assoc result :answer [:typing (assoc fitted :judge (:judge result))
                                 statement (:receipt result) (:adequacy result) (:omitted result) (:words result)]))))))

(defn- ask-fill! [{:keys [work-judge base deadline-ms worker-deadline-ms pause-ms]} request]
  (jobs/fill! request work-judge (or base jobs/default-base)
              (or worker-deadline-ms jobs/default-deadline-ms)
              (or deadline-ms jobs/default-deadline-ms)
              (or pause-ms jobs/default-pause-ms)))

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
                          (ask-fill! options request)))))))

(defn- job-ids [{:keys [fit judges judge work writer draft]}]
  (cond-> {}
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

(defn- outcome [answer]
  (let [{:keys [kind refusal record observation]} answer
        exchange (:work record)
        work (when-let [artifact (:artifact exchange)]
               (merge artifact (select-keys exchange [:branches :changed :closed-set :merged])))]
    (cond
      refusal (merge {:kind :no-verdict :outside-lean true :refusal refusal}
                     (select-keys answer [:writer-judged]) work)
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

(defn- save-step! [dir phase input {:keys [before action decision row view patterns]} verdict stepped measured]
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
                   (not (plan/check view before patterns (:value whole/planned-length) decision))
                   (conj :decision)
                   (not= stepped (whole/step before view decision verdict))
                   (conj :step))
        checked {:valid? (empty? failures) :failures failures}]
    (vreset! phase :record)
    (write-edn! dir "record.edn" record)
    (vreset! phase :check-result)
    (write-edn! dir "check.edn" checked)
    (if-not (:valid? checked)
      {:kind :refused :refusal :invalid-check}
      (do
        (vreset! phase :save)
        (let [written (store/write! (:saved-dir input) input {:record (assoc record :after (cost/persisted after))})]
          (vreset! phase :write-result)
          (write-edn! dir "write.edn" written)
          (if (:refusal written)
            (select-keys (assoc written :kind :refused) [:kind :refusal :file :entry])
            (or (save-costs! phase input (:costs measured) (:file written))
                (save-preferences! phase input (:previous-preferences input)
                                   (:preferences measured) (:file written))
                {:after (:next-saved measured) :patterns supply :step measured :saved (:file written)})))))))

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

(defn- apply-verdict! [dir phase input {:keys [before decision view measurement] :as choice} answer root verdict]
  (vreset! phase :complete)
  (let [stepped (whole/step before view decision verdict)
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

(defn- choice-pages!
  "Write the pages of one choice inside the mission, for reading a click a
   step at a time. There is no layer 3 page when the plan did not hand over.
   Outside Lean. A page that cannot be made says so and stops no work."
  [dir phase decision note]
  (vreset! phase :choice-pages)
  (doseq [[file make] [["layer-2.txt" plan-page/steps] ["layer-3.txt" hole-page/steps]]
          :let [text (try
                       (let [parts (make decision)]
                         (when (seq parts) (str note (steps/page parts))))
                       (catch Exception e
                         (str "This page could not be made from the record. "
                              (.getName (class e)) ": " (ex-message e) "\n")))]
          :when text]
    (write-text! dir file text)))

(defn- last-choice!
  "The choice the click ends on leads to no move, so it has no move directory.
   When it is a move, the page says first that the click did not make it."
  [^Path dir phase decision view]
  (choice-pages! (Files/createDirectories (.resolve dir "last-choice") (make-array FileAttribute 0))
                 phase (assoc decision :view view)
                 (when (= :act (:kind decision))
                   "The click ended here. It did not make the move chosen below.\n\n")))

(defn- step-id [^Path dir suffix]
  (str (.getFileName dir) "/" suffix))

(defn- move! [^Path dir phase input decision options n]
  (vreset! phase :move-directory)
  (let [path (Files/createDirectories (.resolve dir (str "moves/" n)) (make-array FileAttribute 0))]
    (vreset! phase :move-decision)
    (write-edn! path "decision.edn" (disk-decision (select-keys decision [:action :decision :before :view :patterns])))
    (choice-pages! path phase (:decision decision) nil)
    (let [response (ask-seats! phase input decision options)
          root (:library-root options)
          answer (cond-> response
                   (:file response) (assoc :pattern-file (str (io/file root (get-in response [:file :path])))))
          ids (job-ids (:record answer))
          result (outcome answer)]
      (vreset! phase :exchanges)
      (write-edn! path "seats.edn" answer)
      (when-let [conflict (:writer-judged answer)]
        (replace-text! (.toFile (.resolve path "layer-2.txt"))
                       (steps/page (plan-page/steps (assoc (:decision decision) :writer-judged conflict)))))
      (assoc (if-let [verdict (:verdict result)]
               (let [limits (settings options)
                     mark (meter/mark (:record answer) (get-in limits [:low :value])
                                     (get-in limits [:medium :value]))]
                 (apply-verdict! path phase input (assoc decision :measurement [(step-id dir n) mark])
                                 answer root verdict))
               result)
             :jobs ids))))

(defn- next-choice! [^Path dir phase n view after patterns]
  (vreset! phase :next-choice)
  (let [decision (if (lifecycle/delivered after)
                   {:kind :held-already}
                   (whole/plan after view patterns))
        action (case (:kind decision)
                 :held-already :done
                 :returned [:returned (:reasons decision)]
                 :missing-pattern [:missing-pattern (:row decision) (:key decision)]
                 (:action decision))]
    (write-edn! (.resolve dir (str "moves/" n)) "next.edn"
                (cond-> {:decision decision :action action}
                  (= :act (:kind decision)) (assoc :prior (lifecycle/prior after action))))
    {:decision decision :action action}))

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

(defn- check-run!
  "Replay the recorded verdicts from the original supply before closing
   the trace. The move files already hold the completed prefix."
  [dir phase input length {:keys [before view patterns row]} trace ending]
  (vreset! phase :run-check)
  (let [checked (whole/check-trace length before view patterns trace (:list-issue ending)
                                   (:costs input) (:preferences input))
        ending (with-waiting-drafts ending trace)]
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

(defn- work!
  "WholeClick.drive at 10cdf1a1fb. Only the run limit varies. The plan
   always uses the full horizon. Count ties on completed moves only,
   including on interruption. The last next.edn is outside the trace."
  [dir phase input first-choice options limits ties issue]
  (let [length (get-in limits [:length :value])
        row (:row first-choice)
        id (:id row)]
    (loop [input input table (:costs input) book (:preferences input) choice first-choice ending {:moves 0 :jobs [] :list-issue issue}
           trace (cond-> {:moves [] :decisions [] :last (:before first-choice) :view (:view first-choice)
                          :patterns (:patterns first-choice) :list-issue issue}
                   (not= (:preferences input) (preferences/initial-book))
                   (assoc :starting-preferences (:preferences input)))]
      (let [{:keys [action before decision]} choice
            n (:moves ending)
            ending (assoc ending :action action)
            trace (cond-> (merge trace @ties {:tie-order :listed-order})
                    (pos? (+ (:plan-ties @ties) (:hole-ties @ties)))
                    (assoc :tie-note "Tied, taken in listed order."))
            unwritable? (and (vector? action) (= :write-pattern (first action)) (not (private-library? (:library-root options))))
            _ (when (or (lifecycle/delivered before) (>= n length) (not= :act (:kind decision)) unwritable?)
                (last-choice! dir phase decision (:view choice)))
            finish (fn [result fields]
                     (check-run! dir phase input length first-choice
                                 (cond-> (assoc trace :ending result)
                                   (#{:returned :missing-pattern} (:kind fields))
                                   (assoc :end-decision decision))
                                 (merge ending fields)))]
        (cond
          (lifecycle/delivered before)
          (finish :delivered {:kind :delivered})
          (>= n length)
          (finish [:length-reached length] {:kind :length-reached :length length
                                           :reason (str "ended at planned length " length)})
          (:refusal decision)
          (with-waiting-drafts (assoc ending :kind :outside-lean :reason [:plan-refusal (:refusal decision)]) trace)
          (= :missing-pattern (:kind decision))
          (finish action (select-keys decision [:kind :row :key]))
          (= :returned (:kind decision))
          (let [wait (whole/receipt-for :stop [(step-id dir "wait") [:whole :low]])]
            (if (= :refused (:status wait))
              (assoc ending :kind :outside-lean :reason (:reason wait))
              (check-run! dir phase input length first-choice
                          (assoc trace :ending action :end-decision decision :wait wait)
                          (merge ending (select-keys decision [:kind :reasons]) {:wait wait}))))
          unwritable?
          (with-waiting-drafts (assoc ending :kind :not-built :reason :write-pattern) trace)
          :else
          (let [move (move! dir phase (assoc (assoc input :costs table) :preferences book) choice options (inc n))
                progress (-> ending (assoc :moves (inc n)) (update :jobs conj (:jobs move)))]
            (if-let [after (:after move)]
              (let [{step :move view :view costs :costs learned :preferences cut :cut} (:step move)
                    supply (:patterns move)
                    _ (vswap! ties count-ties step)
                    progress (assoc progress :saved (:saved move))
                    advanced (-> trace (update :moves conj step) (update :decisions conj decision)
                                 (assoc :last after :view view :patterns supply)
                                 (merge @ties))]
                (if cut
                  (check-run! dir phase (assoc input :previous-preferences learned) length first-choice
                              (cond-> (assoc advanced :ending cut)
                                (pos? (+ (:plan-ties @ties) (:hole-ties @ties)))
                                (assoc :tie-note "Tied, taken in listed order."))
                              (assoc progress :kind :unmeasured :mark (second cut)))
                  (let [next (next-choice! dir phase (inc n) view after supply)]
                    (recur (cond-> (-> input (assoc :previous-costs costs :previous-preferences learned)
                                       (assoc-in [:saved id] (cost/persisted after))
                                       (assoc-in [:patterns id] supply))
                             (:catalogue move) (assoc :catalogue (delay (:catalogue move))))
                           costs learned (assoc next :row row :view view :before after :patterns supply)
                           progress advanced))))
              (with-waiting-drafts (merge progress (dissoc move :jobs :catalogue)) trace))))))))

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
  "claude-67, item 30. A settled list is saved with the mission's first
   move. Without one, the next click pays for the list again."
  [root {:keys [mission] judged :list}]
  (when (and judged (not (.isFile (io/file root "saved" (str mission ".edn")))))
    {:list-not-saved true}))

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
                               (assoc :costs (:costs recovery) :previous-costs (:previous-costs recovery)
                                      :preferences (:preferences recovery)
                                      :previous-preferences (:previous-preferences recovery)
                                      :click-id (str (.getFileName ^Path dir))
                                      :patterns (:patterns previous) :saved-dir saved-dir :date (subs (str (.getFileName ^Path dir)) 0 10)
                                      :published published))
              input (cond-> initial
                      (:conditions options) (assoc :conditions (memoize (:conditions options)))
                      (:lister options) (assoc :conditions
                                               (memoize (partial ask-conditions! dir phase initial
                                                                 options limits listing))))
              _ (vreset! phase :decide)
              decision (whole/decide input)
              list-refusal (when (and (:refusal @listing) (not= :still-left-out (:refusal @listing)))
                             (select-keys @listing [:refusal :role :round]))
              id (get-in decision [:row :id])
              issue (when (= :work (:kind decision)) (whole/start-issue input id))
              changed (when (= :work (:kind decision))
                        (text-change (get-in previous [:saved id]) (get-in decision [:start :text])))
              moved (when (= :work (:kind decision))
                      (text-move (get-in previous [:saved id]) (get-in decision [:start :text])))]
          (vreset! phase :decision)
          (write-edn! dir "decision.edn" (disk-decision decision))
          (vreset! phase :page)
          (write-text! dir "layer-1.txt" (steps/page (steps/steps (:run decision))))
          (vreset! phase :settings)
          (write-edn! dir "provisional.edn" limits)
          (write-edn! dir "costs-before.edn" (:costs input))
          (write-edn! dir "preferences-before.edn" (:preferences input))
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
            (= :none (get-in decision [:row :kind]))
            (do (last-choice! dir phase (:decision decision) (:view decision))
                {:kind :not-built :reason :name-benefit :mission (get-in decision [:row :id])
                 :action (:action decision) :list-issue issue})
            :else
            (assoc (if (:valid? (check-choice! dir phase input decision))
                     (work! dir phase input decision options limits ties issue)
                     {:kind :refused :refusal :invalid-layer-1-check :list-issue issue})
                   :mission id))
            (seq (:not-carried recovery)) (assoc :not-carried (:not-carried recovery))
            @listing (assoc :conditions (list-summary @listing))
            changed (assoc :text-changed changed)
            moved (assoc :text-moved moved)))))))

(defn argument-refusal
  "Check the click arguments before any I/O. Return nil when usable."
  [{:keys [fitter judge worker work-judge lister] :as options}]
  (if-let [missing (some #(when (nil? (get options %)) %) [:root :paths :fitter :judge :worker :work-judge])]
    {:kind :refused :refusal :missing-argument :key missing}
    (if-let [reason (cond
                      (not-every? #(and (string? %) (not (str/blank? %)))
                                  [fitter judge worker work-judge]) :unnamed-seat
                      (and (contains? options :lister) (not (seats/written? lister))) :unnamed-seat
                      (or (= fitter judge) (= worker work-judge) (= lister judge)) :same-seat
                      (and lister (contains? options :conditions)) :conflicting-conditions
                      (and lister (contains? options :returns)
                           (not (and (integer? (:returns options)) (<= 0 (:returns options))))) :invalid-returns)]
      {:kind :refused :refusal reason}
      nil)))

(defn click!
  "Run one click and return the ending also written to ending.edn.
   Optional :on-start receives the new directory as a string before any read.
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
        (let [ending (merge {:directory (str dir) :jobs [] :moves 0}
                            (run-click! dir phase options ties published listing)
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
                          true (merge (list-not-saved root @listing))))
            (write-text! dir "ending.txt" (ending-page/read-page (str dir)))
            (catch Throwable secondary (.addSuppressed e secondary)))
          (throw e))))))
