(ns futon2.aif.wm.click-entry
  "One click in a fresh directory. The mission is chosen once. The repeated
   moves follow WholeClick.drive. Layer 1's record is checked before any seat is asked.
   Each move checks and saves its own result before the next choice. Only the saved beliefs carry learning between moves."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.set :as set]
            [clojure.string :as str]
            [futon2.aif.wm.click-ending :as ending-page]
            [futon2.aif.wm.click-steps :as steps]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.pattern-catalogue :as catalogue]
            [futon2.aif.wm.pattern-requests :as patterns]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.seat-jobs :as jobs]
            [futon2.aif.wm.seat-requests :as seats]
            [futon2.aif.wm.whole-click :as whole])
  (:import [java.io IOException]
           [java.nio.charset StandardCharsets]
           [java.nio.file FileAlreadyExistsException Files Path StandardOpenOption]
           [java.nio.file.attribute FileAttribute]
           [java.time Instant]
           [java.util.regex Matcher]))

(def provisional
  {:length whole/planned-length
   :low {:value 60000 :reason "claude-67, 2026-12-31 15:11 UTC. Rounded first tercile (57,099) of 83 measured single-seat Codex jobs, none a fill. A fill's cost adds its worker and its judge. Replace with measured fills."}
   :medium {:value 130000 :reason "claude-67, 2026-12-31 15:11 UTC. Rounded second tercile (131,475) of the same 83 jobs. Replace with measured fills."}})

(defn- settings [options]
  (reduce-kv (fn [table key value]
               (assoc table key (assoc (get table key) :value value :source :caller)))
             provisional (select-keys options (keys provisional))))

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

(defn- write-text! [^Path dir filename text]
  (let [path (.resolve dir filename)]
    (Files/writeString path text StandardCharsets/UTF_8
                       (into-array StandardOpenOption [StandardOpenOption/CREATE_NEW
                                                       StandardOpenOption/WRITE]))
    path))

(defn- write-edn! [dir filename value]
  (let [text (binding [*print-length* nil *print-level* nil *print-meta* false
                       *print-namespace-maps* false *print-dup* false *print-readably* true]
               (pr-str value))
        path (write-text! dir filename text)]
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

(defn- with-view [input phase root]
  ;; WholeClick's default view has its own library delay. Use the same
  ;; catalogue for the view and the questions, including a caller's root.
  (let [text (memoize (:text input))
        library (delay (do (vreset! phase :catalogue)
                           (if root (catalogue/read-library root) (catalogue/read-library))))
        view (fn [id]
               (let [reading (text id)
                     mission (read-mission reading)]
                 (cond
                   (:refusal mission) mission
                   (:refusal @library) @library
                   :else {:text (:text mission) :text-hash (:content-sha256 reading)
                          :library (mapv (juxt :id :hash) (:patterns @library))})))]
    (assoc input :text text :view (memoize view) :catalogue library)))

(defn- for-library [request root]
  (if (and root (:prompt request))
    (update request :prompt str/replace-first
            (re-pattern (str "(?m)^Pattern library: "
                             (java.util.regex.Pattern/quote (str catalogue/default-library-root)) "$"))
            (Matcher/quoteReplacement (str "Pattern library: " root)))
    request))

(defn- owed [saved id]
  (set/difference (get-in saved [:mission :want-of id]) (lifecycle/finish saved)))

(defn- ask-fits! [input {:keys [row before]} hole-row reading text
                  {:keys [fitter judge library-root base deadline-ms pause-ms]}]
  (let [answered (set (lifecycle/answered (get-in hole-row [:hole :id])
                                          (:content-sha256 reading) before))
        request (seats/fits-request (:id row) (:kind row) (:titles input) text reading
                                    hole-row (owed before (get-in hole-row [:hole :id]))
                                    @(:catalogue input) answered fitter)
        question (for-library request library-root)]
    (jobs/fits! question judge (or base @#'jobs/default-base)
                (or deadline-ms @#'jobs/default-deadline-ms)
                (or pause-ms @#'jobs/default-pause-ms))))

(defn- ask-writer! [input {:keys [row before action]} text
                    {:keys [fitter library-root base deadline-ms pause-ms]}]
  (let [request (patterns/write-pattern-request (:id row) (:kind row) (:titles input)
                                                text before (second action)
                                                @(:catalogue input) fitter)]
    (jobs/write-pattern! (for-library request library-root) (:date input)
                         (or base @#'jobs/default-base)
                         (or deadline-ms @#'jobs/default-deadline-ms)
                         (or pause-ms @#'jobs/default-pause-ms))))

(defn- held-note
  "The saved fit behind an offered typing, by the rule that offered it."
  [view before row key]
  (some #(when (= key (:pattern %)) %) (lifecycle/fit-notes view before row)))

(defn- ask-adequacy! [input {:keys [view before row action]} hole-row text
                      {:keys [judge base deadline-ms pause-ms]}]
  ;; LifecycleClick.heldFit at c409f86ef3 retains the original fit judge.
  ;; Ask this click's judge and use the answering seat for the typing.
  (if-let [note (held-note view before hole-row (nth action 2))]
    (let [fitted (lifecycle/rebuild note hole-row)
          statement (:statement note)
          wanted (get-in before [:mission :want-of (second action)])
          request (seats/adequacy-request (:id row) (:kind row) (:titles input) text hole-row
                                          wanted @(:catalogue input) fitted statement judge
                                          (owed before (second action)))
          result (jobs/adequacy! request (or base @#'jobs/default-base)
                                 (or deadline-ms @#'jobs/default-deadline-ms)
                                 (or pause-ms @#'jobs/default-pause-ms))]
      (if (:refusal result)
        result
        (assoc result :answer [:typing (assoc fitted :judge (:judge result))
                               statement (:receipt result) (:adequacy result) (:omitted result)])))
    {:refusal :no-fit-in-hand}))

(defn- ask-fill! [{:keys [work-judge base deadline-ms worker-deadline-ms pause-ms]} request]
  (jobs/fill! request work-judge (or base @#'jobs/default-base)
              (or worker-deadline-ms @#'jobs/default-deadline-ms)
              (or deadline-ms @#'jobs/default-deadline-ms)
              (or pause-ms @#'jobs/default-pause-ms)))

(defn- ask-seats! [phase input {:keys [row before action] :as decision} options]
  (let [[kind row-id] action
        rows (get-in before [:mission :rows])
        hole-row (some #(when (= row-id (get-in % [:hole :id])) %) rows)
        reading (get-in hole-row [:hole :place :reading])]
    (vreset! phase :read-text)
    (let [{:keys [text refusal]} (read-mission reading)]
      (if refusal
        {:refusal refusal}
        (case kind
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

(defn- job-ids [{:keys [fit judges judge work writer]}]
  (cond-> {}
    (:job-id fit) (assoc :fit (:job-id fit))
    (:job-id work) (assoc :work (:job-id work))
    (:job-id writer) (assoc :writer (:job-id writer))
    (:job-id judge) (assoc :judge (:job-id judge))
    (seq judges) (assoc :judges (vec (keep :job-id judges)))))

(defn- cost-failure [record]
  (let [unknown (get-in record [:step-cost :unknown])]
    (into {} (for [role unknown
                   :let [seat (if (= role :author) :work role)]]
               [role (get-in record [seat :cost :unknown])]))))

(defn- outcome [answer limits]
  (let [{:keys [kind refusal record observation]} answer
        exchange (:work record)
        work (when-let [artifact (:artifact exchange)]
               (merge artifact (select-keys exchange [:branches :changed :closed-set :merged])))]
    (cond
      refusal (merge {:kind :no-verdict :outside-lean true :refusal refusal} work)
      (:answer answer) {:verdict (:answer answer)}
      (= :not-done kind) {:verdict :nothing}
      observation
      (if-let [fill (seats/fill-verdict answer (get-in limits [:low :value]) (get-in limits [:medium :value]))]
        {:verdict fill}
        (merge {:kind :unknown-cost :outside-lean true :unknown (cost-failure record)} work))
      :else {:kind :no-verdict :outside-lean true :refusal :missing-verdict})))

(defn- beliefs [saved id]
  {:typing (lifecycle/typing-belief saved id)
   :fill (lifecycle/prior saved [:attempt-fill id])})

(defn- save-step! [dir phase input {:keys [before action decision row view]} verdict stepped]
  (let [after (get-in stepped [:move :after])
        id (:id row)
        hole-id (second action)
        record {:kind :work :id id :action action :verdict verdict :before before :after after
                :delivered (lifecycle/delivered after)
                :beliefs {:before (beliefs before hole-id) :after (beliefs after hole-id)
                          :used (lifecycle/prior before action)}}
        _ (vreset! phase :check)
        checked (lifecycle/check view before verdict {:decision decision :saved after})]
    (vreset! phase :record)
    (write-edn! dir "record.edn" record)
    (vreset! phase :check-result)
    (write-edn! dir "check.edn" checked)
    (if-not (:valid? checked)
      {:kind :refused :refusal :invalid-check}
      (do
        (vreset! phase :save)
        (let [written (store/write! (:saved-dir input) (:saved input) {:record record})]
          (vreset! phase :write-result)
          (write-edn! dir "write.edn" written)
          (if (:refusal written)
            (select-keys (assoc written :kind :refused) [:kind :refusal :file])
            {:after after :step stepped :saved (:file written)}))))))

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
        id (get-in answer [1 0 :pattern 0])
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

(defn- apply-verdict! [dir phase input {:keys [before decision view] :as choice} answer root verdict]
  (vreset! phase :complete)
  (let [stepped (whole/step before view decision verdict)
        entry (peek (get-in stepped [:move :after :trail]))]
    (if-not (:move stepped)
      {:kind :no-verdict :outside-lean true :refusal (:reason stepped)}
      (let [published (when (and (:file answer) (= :written (first entry)))
                        (vreset! phase :publish-pattern)
                        (publish-pattern! input root answer))]
        (if (:refusal published)
          published
          (merge (save-step! dir phase input choice verdict stepped) published))))))

(defn- move! [^Path dir phase input decision options limits n]
  (vreset! phase :move-directory)
  (let [path (Files/createDirectories (.resolve dir (str "moves/" n)) (make-array FileAttribute 0))]
    (vreset! phase :move-decision)
    (write-edn! path "decision.edn" (select-keys decision [:action :decision :before :view]))
    (let [response (ask-seats! phase input decision options)
          root (:library-root options)
          answer (cond-> response
                   (:file response) (assoc :pattern-file (str (io/file root (get-in response [:file :path])))))
          ids (job-ids (:record answer))
          result (outcome answer limits)]
      (vreset! phase :exchanges)
      (write-edn! path "seats.edn" answer)
      (assoc (if-let [verdict (:verdict result)]
               (apply-verdict! path phase input decision answer root verdict)
               result)
             :jobs ids))))

(defn- next-choice! [^Path dir phase n view after]
  (vreset! phase :next-choice)
  (let [decision (lifecycle/choose view after)
        action (:selected decision)]
    (write-edn! (.resolve dir (str "moves/" n)) "next.edn"
                (cond-> {:decision decision :action action}
                  (and action (not= :done action)) (assoc :prior (lifecycle/prior after action))))
    decision))

(defn- check-run!
  "WholeClick.replay. The entry asks seats and saves between moves, so it
   cannot call whole/drive itself. This replays the recorded verdicts through
   whole/drive and compares every move, choice, view and the ending. It cannot
   tell who gave a verdict. The compared run is kept in decision.edn and moves/."
  [dir phase length {:keys [before view]} trace ending]
  (vreset! phase :run-check)
  (let [checked (whole/check-trace length before view trace (:list-issue ending))]
    (write-edn! dir "run-check.edn" checked)
    (if (:valid? checked)
      ending
      (assoc ending :kind :refused :refusal :invalid-run-check :ended (:kind ending)))))

(defn- work!
  "WholeClick.drive, with the seats' answers as its replies. As WholeClick.bounded
   says, a run is stopped only with moves left. At the planned length it ends there,
   whatever the next choice would be; that choice is kept in the last next.edn.
   Count ties from the first decision through the last, including a choice
   left untaken because the run reached its planned length."
  [dir phase input first-choice options limits ties issue]
  (let [length (get-in limits [:length :value])
        finish (partial check-run! dir phase length first-choice)]
    (loop [input input choice first-choice n 0 ending {:moves 0 :jobs [] :list-issue issue}
           trace {:moves [] :decisions [] :last (:before first-choice) :view (:view first-choice)
                  :list-issue issue}]
      (let [{:keys [action before row decision]} choice
            ending (assoc ending :action action)]
        (when (seq (:tied decision)) (vswap! ties inc))
        (cond
          (lifecycle/delivered before)
          (finish (assoc trace :ending :delivered) (assoc ending :kind :delivered))
          (>= n length)
          (finish (assoc trace :ending [:length-reached length])
                  (assoc ending :kind :planned-length :length length
                         :reason (str "ended at planned length " length)))
          (:build-error decision) (assoc ending :kind :outside-lean :reason (:build-error decision))
          (and (vector? action) (= :write-pattern (first action))
               (not (private-library? (:library-root options))))
          (assoc ending :kind :not-built :reason :write-pattern)
          (= :stop action)
          (finish (assoc trace :ending :stopped :stop-decision decision)
                  (assoc ending :kind :stop :channel (lifecycle/channel action)))
          :else
          (let [move (move! dir phase input choice options limits (inc n))
                progress (-> ending (assoc :moves (inc n)) (update :jobs conj (:jobs move)))]
            (if-let [after (:after move)]
              (let [{step :move view :view} (:step move)
                    next (next-choice! dir phase (inc n) view after)]
                (recur (cond-> (assoc-in input [:saved (:id row)] after)
                         (:catalogue move) (assoc :catalogue (delay (:catalogue move))))
                       {:row row :view view :before after :decision next :action (:selected next)}
                       (inc n) (assoc progress :saved (:saved move))
                       (-> trace (update :moves conj step) (update :decisions conj decision)
                           (assoc :last after :view view))))
              (merge progress (dissoc move :jobs :catalogue)))))))))

(defn- check-choice!
  "SelectionRunRecord.Valid on the run that chose this mission. The check
   replays layer 1 from the same reading of the field. It chooses nothing."
  [dir phase input decision]
  (vreset! phase :layer-1-check)
  (let [checked (run/check (:raw (whole/ready input)) (:run decision))]
    (write-edn! dir "layer-1-check.edn" checked)
    checked))

(defn- run-click! [dir phase {:keys [paths root] :as options} ties published]
  (let [saved-dir (io/file root "saved")
        previous (store/read-store saved-dir)]
    (if (:refusal previous)
      (assoc previous :kind :refused)
      (do
        (vreset! phase :read-field)
        (let [input (cond-> (-> (whole/read-input! paths (:saved previous))
                               (with-view phase (:library-root options))
                               (assoc :saved-dir saved-dir :date (subs (str (.getFileName ^Path dir)) 0 10)
                                      :published published))
                      (:conditions options) (assoc :conditions (memoize (:conditions options))))
              _ (vreset! phase :decide)
              decision (whole/decide input)
              issue (when (= :work (:kind decision))
                      (whole/start-issue input (get-in decision [:row :id])))
              limits (settings options)]
          (vreset! phase :decision)
          (write-edn! dir "decision.edn" decision)
          (vreset! phase :page)
          (write-text! dir "layer-1.txt" (steps/page (steps/steps (:run decision))))
          (vreset! phase :settings)
          (write-edn! dir "provisional.edn" limits)
          (cond
            (and (= :outside-lean (:kind decision)) (realized? (:catalogue input))
                 (:refusal @(:catalogue input)))
            {:kind :no-verdict :outside-lean true :refusal (:refusal @(:catalogue input))}
            (not= :work (:kind decision)) (select-keys decision [:kind :why :reason])
            (= :none (get-in decision [:row :kind]))
            {:kind :not-built :reason :name-benefit :mission (get-in decision [:row :id])
             :action (:action decision) :list-issue issue}
            :else
            (assoc (if (:valid? (check-choice! dir phase input decision))
                     (work! dir phase input decision options limits ties issue)
                     {:kind :refused :refusal :invalid-layer-1-check :list-issue issue})
                   :mission (get-in decision [:row :id]))))))))

(defn click!
  "Run one click and return the ending also written to ending.edn.
   Optional :conditions supplies a judged list by mission id. The decision,
   start issue and replay share one reading before any save.
   Missing arguments, a seat with no name and a repeated seat are refused
   before any I/O. LifecycleClick's invalidFitJudge (25f9208733) rejects an
   unnamed fit judge, and the same bad answer could use up every move."
  [{:keys [root fitter judge worker work-judge] :as options}]
  (if-let [missing (some #(when (nil? (get options %)) %) [:root :paths :fitter :judge :worker :work-judge])]
    {:kind :refused :refusal :missing-argument :key missing}
    (if-let [reason (cond
                      (not-every? #(and (string? %) (not (str/blank? %)))
                                  [fitter judge worker work-judge]) :unnamed-seat
                      (or (= fitter judge) (= worker work-judge)) :same-seat)]
      {:kind :refused :refusal reason}
      (let [dir (new-directory root)
            phase (volatile! :read-store)
            ties (volatile! 0)
            published (volatile! nil)]
        (try
          (let [ending (merge {:directory (str dir) :jobs [] :moves 0}
                              (run-click! dir phase options ties published)
                              (when @published {:pattern-file @published})
                              {:ties @ties})]
            (vreset! phase :ending)
            (write-edn! dir "ending.edn" ending)
            (vreset! phase :ending-page)
            (write-text! dir "ending.txt" (ending-page/read-page (str dir)))
            ending)
          (catch Throwable e
            (try
              (write-edn! dir "ending.edn"
                          (cond-> {:kind :exception :step @phase :directory (str dir) :ties @ties
                                   :class (.getName (class e)) :message (ex-message e)}
                            @published (assoc :pattern-file @published)))
              (write-text! dir "ending.txt" (ending-page/read-page (str dir)))
              (catch Throwable secondary (.addSuppressed e secondary)))
            (throw e)))))))
