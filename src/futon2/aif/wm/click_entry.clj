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
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.pattern-catalogue :as catalogue]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.seat-jobs :as jobs]
            [futon2.aif.wm.seat-requests :as seats]
            [futon2.aif.wm.whole-click :as whole])
  (:import [java.io IOException]
           [java.nio.charset StandardCharsets]
           [java.nio.file FileAlreadyExistsException Files Path StandardOpenOption]
           [java.nio.file.attribute FileAttribute]
           [java.time Instant]))

(def provisional
  {:length {:value 3 :reason "claude-67, 2026-12-31 15:10 UTC. A typing, a fill and one further attempt."}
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

(defn- refused-ids
  "The fitter sees earlier judgments of this question. An independent
   negative fit may also have negative joint answers. A defective citation
   or a non-independent judgment supplies no such refusal."
  [{:keys [mission trail]} row-id hash]
  (let [same? (fn [[id _ revision]] (and (= row-id id) (= hash revision)))]
    (->> trail
         (keep (fn [[tag value verdict]]
                 (case tag
                   :typing (when (and (= :inadequate (get-in value [:observation :verdict]))
                                      (same? (fit/asked value)))
                             (first (get-in value [:observation :pattern])))
                   ;; A verdict of :nothing names no pattern.
                   :rejected (let [[kind body] (when (vector? verdict) verdict)
                                   entry (:fit body)]
                               (when (and (= [:type-hole row-id] value) (= :typing kind)
                                          (= :does-not (:verdict entry)) (same? (fit/question entry)))
                                 (let [{:keys [failed error]} (fit/eligibility mission (:text body) [] entry)]
                                   (when (and (not error)
                                              (empty? (set/intersection failed #{:citation :independent
                                                                                 :reading :fitter :judge})))
                                     (first (:pattern entry))))))
                   nil)))
         distinct
         vec)))

(defn- read-mission [reading]
  (try
    (let [path (.toPath (io/file (get-in reading [:source :path])))
          bytes (Files/readAllBytes path)]
      (if (= (host/sha256 bytes) (:content-sha256 reading))
        {:text (String. bytes StandardCharsets/UTF_8)}
        {:refusal :text-hash}))
    (catch IOException _ {:refusal :mission-reading-unavailable})))

(defn- ask! [request {:keys [judge base deadline-ms pause-ms]}]
  (if (or base deadline-ms pause-ms)
    (jobs/typing! request judge (or base @#'jobs/default-base)
                  (or deadline-ms @#'jobs/default-deadline-ms)
                  (or pause-ms @#'jobs/default-pause-ms))
    (jobs/typing! request judge)))

(defn- fit-request [input decision row reading text library {:keys [fitter library-root]}]
  (let [{:keys [id kind]} (:row decision)
        refused (refused-ids (:before decision) (get-in row [:hole :id]) (:content-sha256 reading))
        request (seats/fit-request id kind (:titles input) text reading row library refused fitter)]
    (if library-root
      (update request :prompt str/replace-first
              (str "Pattern library: " catalogue/default-library-root)
              (str "Pattern library: " library-root))
      request)))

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
      (cond
        refusal {:refusal refusal}
        (= kind :attempt-fill)
        (let [request (seats/work-request (:id row) (:kind row) (:titles input)
                                          text reading rows row-id (:worker options))]
          (vreset! phase :fill)
          (ask-fill! options request))
        :else
        (do
          (vreset! phase :catalogue)
          (let [library (if-let [root (:library-root options)]
                          (catalogue/read-library root)
                          (catalogue/read-library))]
            (if (:refusal library)
              library
              (do
                (vreset! phase :request)
                (let [request (fit-request input decision hole-row reading text library options)]
                  (vreset! phase :typing)
                  (ask! request options))))))))))

(defn- cost-failure [record]
  (let [unknown (get-in record [:step-cost :unknown])]
    (into {} (for [role unknown
                   :let [seat (if (= role :author) :work role)]]
               [role (get-in record [seat :cost :unknown])]))))

(defn- outcome [answer limits]
  (let [{:keys [kind refusal record verdict observation]} answer
        artifact (get-in record [:judge :request :artifact])
        work (when artifact
               (assoc artifact :branches (get-in record [:work :branches])))]
    (cond
      refusal (merge {:kind :no-verdict :outside-lean true :refusal refusal} work)
      verdict {:verdict verdict}
      (#{:none-fits :not-done} kind) {:verdict :nothing}
      observation
      (if-let [fill (seats/fill-verdict answer (get-in limits [:low :value]) (get-in limits [:medium :value]))]
        {:verdict fill}
        (merge {:kind :unknown-cost :outside-lean true :unknown (cost-failure record)} work))
      :else {:kind :no-verdict :outside-lean true :refusal :missing-verdict})))

(defn- beliefs [saved id]
  {:typing (lifecycle/typing-belief saved id)
   :fill (lifecycle/prior saved [:attempt-fill id])})

(defn- apply-verdict! [dir phase input {:keys [before action decision row]} verdict]
  (vreset! phase :complete)
  (let [after (lifecycle/apply before action verdict)
        id (:id row)
        hole-id (second action)
        record {:kind :work :id id :action action :verdict verdict :before before :after after
                :delivered (lifecycle/delivered after)
                :beliefs {:before (beliefs before hole-id) :after (beliefs after hole-id)
                          :used (lifecycle/prior before action)}}
        _ (vreset! phase :check)
        checked (lifecycle/check before verdict {:decision decision :saved after})]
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
            {:after after :saved (:file written)}))))))

(defn- move! [^Path dir phase input decision options limits n]
  (vreset! phase :move-directory)
  (let [path (Files/createDirectories (.resolve dir (str "moves/" n)) (make-array FileAttribute 0))]
    (vreset! phase :move-decision)
    (write-edn! path "decision.edn" (select-keys decision [:action :decision :before]))
    (let [answer (ask-seats! phase input decision options)
          ids (into {} (keep (fn [role]
                               (when-let [id (get-in answer [:record role :job-id])]
                                 [role id]))) [:fit :work :judge])
          result (outcome answer limits)]
      (vreset! phase :exchanges)
      (write-edn! path "seats.edn" answer)
      (assoc (if-let [verdict (:verdict result)]
               (apply-verdict! path phase input decision verdict)
               result)
             :jobs ids))))

(defn- next-choice! [^Path dir phase n after]
  (vreset! phase :next-choice)
  (let [decision (lifecycle/choose after)
        action (:selected decision)]
    (write-edn! (.resolve dir (str "moves/" n)) "next.edn"
                (cond-> {:decision decision :action action}
                  (and action (not= :done action)) (assoc :prior (lifecycle/prior after action))))
    decision))

(defn- work!
  "WholeClick.drive, with the seats' answers as its replies. As WholeClick.bounded
   says, a run is stopped only with moves left. At the planned length it ends there,
   whatever the next choice would be; that choice is kept in the last next.edn."
  [dir phase input first-choice options limits]
  (let [length (get-in limits [:length :value])]
    (loop [input input choice first-choice n 0 ending {:moves 0 :jobs []}]
      (let [{:keys [action before row decision]} choice
            ending (assoc ending :action action)]
        (cond
          (lifecycle/delivered before) (assoc ending :kind :delivered)
          (>= n length) (assoc ending :kind :planned-length :length length
                              :reason (str "ended at planned length " length))
          (:build-error decision) (assoc ending :kind :outside-lean :reason (:build-error decision))
          (= :stop action) (assoc ending :kind :stop :channel (lifecycle/channel action))
          :else
          (let [move (move! dir phase input choice options limits (inc n))
                progress (-> ending (assoc :moves (inc n)) (update :jobs conj (:jobs move)))]
            (if-let [after (:after move)]
              (let [next (next-choice! dir phase (inc n) after)]
                (recur (assoc-in input [:saved (:id row)] after)
                       {:row row :before after :decision next :action (:selected next)}
                       (inc n) (assoc progress :saved (:saved move))))
              (merge progress (dissoc move :jobs)))))))))

(defn- check-choice!
  "SelectionRunRecord.Valid on the run that chose this mission. The check
   replays layer 1 from the same reading of the field. It chooses nothing."
  [dir phase input decision]
  (vreset! phase :layer-1-check)
  (let [checked (run/check (:raw (whole/ready input)) (:run decision))]
    (write-edn! dir "layer-1-check.edn" checked)
    checked))

(defn- run-click! [dir phase {:keys [paths root] :as options}]
  (let [saved-dir (io/file root "saved")
        previous (store/read-store saved-dir)]
    (if (:refusal previous)
      (assoc previous :kind :refused)
      (do
        (vreset! phase :read-field)
        (let [input (-> (whole/read-input! paths (:saved previous))
                        (update :text memoize)
                        (assoc :saved-dir saved-dir))
              _ (vreset! phase :decide)
              decision (whole/decide input)
              limits (settings options)]
          (vreset! phase :decision)
          (write-edn! dir "decision.edn" decision)
          (vreset! phase :page)
          (write-text! dir "layer-1.txt" (steps/page (steps/steps (:run decision))))
          (vreset! phase :settings)
          (write-edn! dir "provisional.edn" limits)
          (cond
            (not= :work (:kind decision)) (select-keys decision [:kind :why :reason])
            (= :none (get-in decision [:row :kind]))
            {:kind :not-built :reason :name-benefit :mission (get-in decision [:row :id])
             :action (:action decision)}
            :else
            (assoc (if (:valid? (check-choice! dir phase input decision))
                     (work! dir phase input decision options limits)
                     {:kind :refused :refusal :invalid-layer-1-check})
                   :mission (get-in decision [:row :id]))))))))

(defn click!
  "Run one click and return the ending also written to ending.edn.
   Missing arguments and a repeated seat are refused before any I/O."
  [{:keys [root fitter judge worker work-judge] :as options}]
  (if-let [missing (some #(when (nil? (get options %)) %) [:root :paths :fitter :judge :worker :work-judge])]
    {:kind :refused :refusal :missing-argument :key missing}
    (if (or (= fitter judge) (= worker work-judge))
      {:kind :refused :refusal :same-seat}
      (let [dir (new-directory root)
            phase (volatile! :read-store)]
        (try
          (let [ending (merge {:directory (str dir) :jobs [] :moves 0} (run-click! dir phase options))]
            (vreset! phase :ending)
            (write-edn! dir "ending.edn" ending)
            (vreset! phase :ending-page)
            (write-text! dir "ending.txt" (ending-page/read-page (str dir)))
            ending)
          (catch Throwable e
            (try
              (write-edn! dir "ending.edn" {:kind :exception :step @phase :directory (str dir)
                                            :class (.getName (class e)) :message (ex-message e)})
              (write-text! dir "ending.txt" (ending-page/read-page (str dir)))
              (catch Throwable secondary (.addSuppressed e secondary)))
            (throw e)))))))
