(ns futon2.aif.wm.click-entry
  "One click in a fresh directory. The choice is recorded before the seats
   are asked. Only the check replays it, using the same field input.
   The disk layout and the endings outside WholeClick belong to the frame."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.set :as set]
            [clojure.string :as str]
            [futon2.aif.wm.click-steps :as steps]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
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

(defn- apply-verdict! [dir phase input decision verdict]
  (vreset! phase :complete)
  (let [record (whole/complete decision verdict)
        result {:record record :decision (:decision decision)
                :store (assoc (:saved input) (:id record) (:after record))}
        _ (vreset! phase :check)
        checked (whole/check input verdict result)]
    (vreset! phase :record)
    (write-edn! dir "record.edn" record)
    (vreset! phase :check-result)
    (write-edn! dir "check.edn" checked)
    (if-not (:valid? checked)
      {:kind :refused :refusal :invalid-check}
      (do
        (vreset! phase :save)
        (let [written (store/write! (:saved-dir input) (:saved input) result)
              [tag crumb] (peek (get-in record [:after :trail]))]
          (vreset! phase :write-result)
          (write-edn! dir "write.edn" written)
          (if (:refusal written)
            (select-keys (assoc written :kind :refused) [:kind :refusal :file])
            {:kind (cond
                     (= tag :rejected) :rejected
                     (= :inadequate (get-in crumb [:observation :verdict])) :inadequate
                     :else :accepted)
             :saved (:file written) :status (:status written)}))))))

(defn- ask-seats! [dir phase input decision options request]
  (vreset! phase :typing)
  (let [answer (ask! request options)
        ids (into {} (keep (fn [role]
                             (when-let [id (get-in answer [:record role :job-id])]
                               [role id]))) [:fit :judge])]
    (vreset! phase :exchanges)
    (write-edn! dir "seats.edn" answer)
    ;; "None fits" is the fitter's answer, not a failure. The Lean records it
    ;; as :nothing, one rejected entry. The words stay in seats.edn.
    (assoc (cond
             (:verdict answer) (apply-verdict! dir phase input decision (:verdict answer))
             (= :none-fits (:kind answer))
             (let [ending (apply-verdict! dir phase input decision :nothing)]
               (assoc (if (= :rejected (:kind ending)) (assoc ending :kind :none-fits) ending)
                      :none-fits (:none-fits answer)))
             :else (select-keys (assoc answer :kind :refused) [:kind :refusal]))
           :jobs ids)))

(defn- type-hole! [dir phase input decision options]
  (let [row-id (second (:action decision))
        row (some #(when (= row-id (get-in % [:hole :id])) %) (get-in decision [:before :mission :rows]))
        reading (get-in row [:hole :place :reading])]
    (vreset! phase :read-text)
    (let [{:keys [text refusal]} (read-mission reading)]
      (if refusal
        {:kind :refused :refusal refusal}
        (do
          (vreset! phase :catalogue)
          (let [library (if-let [root (:library-root options)]
                          (catalogue/read-library root)
                          (catalogue/read-library))]
            (if (:refusal library)
              {:kind :refused :refusal (:refusal library)}
              (do
                (vreset! phase :request)
                (ask-seats! dir phase input decision options
                            (fit-request input decision row reading text library options))))))))))

(defn- work! [dir phase input decision options]
  (let [action (:action decision)]
    (cond
      (not= :work (:kind decision))
      (select-keys decision [:kind :why :reason])
      (= :none (get-in decision [:row :kind])) {:kind :not-built :reason :name-benefit}
      (= :attempt-fill (first (when (vector? action) action)))
      {:kind :not-built :reason :fill-cost-level}
      (= :type-hole (first (when (vector? action) action)))
      (type-hole! dir phase input decision options)
      :else {:kind :no-work :reason action})))

(defn- run-click! [dir phase {:keys [paths root] :as options}]
  (let [saved-dir (io/file root "saved")
        previous (store/read-store saved-dir)]
    (if (:refusal previous)
      (assoc previous :kind :refused)
      (do
        (vreset! phase :read-field)
        (let [input (-> (whole/read-input! paths (:saved previous))
                        ;; One reading per mission for the whole click, so that
                        ;; an edit while the seats work cannot fail the check.
                        (update :text memoize)
                        (assoc :saved-dir saved-dir))
              _ (vreset! phase :decide)
              decision (whole/decide input)]
          (vreset! phase :decision)
          (write-edn! dir "decision.edn" decision)
          (vreset! phase :page)
          (write-text! dir "layer-1.txt" (steps/page (steps/steps (:run decision))))
          (merge {:mission (get-in decision [:row :id]) :action (:action decision)}
                 (work! dir phase input decision options)))))))

(defn click!
  "Run one click and return the ending also written to ending.edn.
   Missing arguments and a repeated seat are refused before any I/O."
  [{:keys [root fitter judge] :as options}]
  (if-let [missing (some #(when (nil? (get options %)) %) [:root :paths :fitter :judge])]
    {:kind :refused :refusal :missing-argument :key missing}
    (if (= fitter judge)
      {:kind :refused :refusal :same-seat}
      (let [dir (new-directory root)
            phase (volatile! :read-store)]
        (try
          (let [ending (merge {:directory (str dir) :jobs {}} (run-click! dir phase options))]
            (vreset! phase :ending)
            (write-edn! dir "ending.edn" ending)
            ending)
          (catch Throwable e
            (try
              (write-edn! dir "ending.edn" {:kind :exception :step @phase :directory (str dir)
                                            :class (.getName (class e)) :message (ex-message e)})
              (catch Throwable secondary (.addSuppressed e secondary)))
            (throw e)))))))
