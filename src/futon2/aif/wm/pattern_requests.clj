(ns futon2.aif.wm.pattern-requests
  "Pure questions and replies for LifecycleClick.writePattern and VerdictOn.supply
   (0fd1e0d027). Delivery to a seat, prose and files are outside Lean. The frame
   renders proposed text only. A supply is not a judgment: its judge is empty
   and all three joint answers are false. A later fit must be judged separately.
   LifecycleClick.Draft and supplyTrail at 53effdc754 leave copies to the click."
  (:require [clojure.string :as str]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.pattern-catalogue :as catalogue]
            [futon2.aif.wm.seat-requests :as seats])
  (:import [java.nio.charset StandardCharsets]))

(defn- bytes-of [^String text]
  (.getBytes text StandardCharsets/UTF_8))

(defn- sections
  "The sections a new id can name: those in use whose name id-error accepts."
  [catalogue]
  (into #{}
        (comp (map #(first (str/split (:id %) #"/" 2)))
              (filter #(re-matches #"[a-z0-9-]+" %)))
        (:patterns catalogue)))

(defn- latest-tension [trail row-id hash]
  (some (fn [[tag data]]
          (when (and (= :none-fits tag) (= row-id (:row data)) (= hash (:text-hash data)))
            (:tension data)))
        (rseq trail)))

(defn- copy-names
  ([names citations hash]
   {:pre [(vector? names) (vector? citations) (string? hash)]}
   (copy-names names citations hash 0 names))
  ([names citations hash i result]
   {:pre [(vector? names) (vector? citations) (string? hash) (<= 0 i (count citations))]
    :decreases (- (count citations) i)}
    (if (= i (count citations))
      result
      (let [citation (get citations i)
            id (get-in citation [:pattern 0])]
        (recur names citations hash (inc' i)
               (if (and (= hash (:text-hash citation)) (not (contains? (set result) id)))
                 (conj result id)
                 result))))))

(defn- refused-copies
  "Read LifecycleClick.Rejection.copy in trail order, once per id."
  ([trail row-id hash]
   {:pre [(vector? trail) (string? row-id) (string? hash)]}
   (refused-copies trail row-id hash 0 []))
  ([trail row-id hash i names]
   {:pre [(vector? trail) (string? row-id) (string? hash) (<= 0 i (count trail))]
    :decreases (- (count trail) i)}
    (if (= i (count trail))
      names
      (let [entry (get trail i)]
        (recur trail row-id hash (inc' i)
               (if (and (= :rejected (get entry 0)) (= [:write-pattern row-id] (get entry 1))
                        (= :copy (get entry 2)) (= :supply (get-in entry [3 0])))
                 (copy-names names (get-in entry [3 1]) hash)
                 names))))))

(defn- prompt [{:keys [mission-id wanted tension catalogue answered-hashes copies] :as request}]
  (str (seats/context request)
       "Read only. Change nothing.\n\n"
       "The fitter's words about the tension:\n" tension "\n\n"
       (seats/wanted-text mission-id wanted)
       (seats/library-text catalogue answered-hashes)
       "Library sections: " (str/join ", " (sort (sections catalogue))) "\n\n"
       (when (seq copies)
         (str "The click refused these patterns for this hole and text: "
              (str/join ", " copies) ". Their four parts equalled those of a pattern already in the library.\n\n"))
       "A seat that searched the library found no pattern that fits this hole. Write one that does. "
       "Look first at the patterns nearest to this tension, so that you do not repeat one. "
       "Write it so that it can be used again on another mission: IF, HOWEVER, BECAUSE and THEN "
       "say in general what holds, and do not name this mission. IF and HOWEVER are two things "
       "that pull against each other, BECAUSE explains why they do, and THEN says what to do about it. "
       "Then show how this mission's text speaks to IF, HOWEVER and BECAUSE. "
       "A different seat will judge whether it fits, and may refuse it.\n\n"
       seats/collected
       "Reply with exactly one fenced edn block containing one map. "
       "Give :text-sha256, the hash of the bytes you read, as a string.\n"
       "If you did not write a pattern, give only :text-sha256 and :not-written, "
       "a nonblank string giving the reason in words.\n"
       "Otherwise give exactly :text-sha256 and these keys:\n"
       ":pattern-id a new string \"section/name\" in an existing section, "
       "using lowercase letters, digits and hyphens\n"
       ":title a title on one line, and :if, :however, :because, :then the four parts, "
       "each a nonblank string without headings\n"
       seats/fit-fields-text))

(defn write-pattern-request [mission-id benefits titles text saved row-id catalogue seat-id]
  (let [row (some #(when (= row-id (get-in % [:hole :id])) %) (get-in saved [:mission :rows]))
        reading (get-in row [:hole :place :reading])
        hash (:content-sha256 reading)
        trail (:trail saved)]
    (cond
      (nil? row) {:refusal :unknown-row :row-id row-id}
      (not (click/needs-write? row-id hash trail)) {:refusal :no-tension}
      (not (and (string? text) (= hash (host/sha256 (bytes-of text))))) {:refusal :text-hash}
      (not (seats/written? seat-id)) {:refusal :unnamed-seat}
      :else
      (let [request (assoc (seats/row-context mission-id benefits titles reading row)
                           :kind :write-pattern :to seat-id :text text :catalogue catalogue
                           :wanted (vec (sort-by pr-str (get-in saved [:mission :want-of row-id])))
                           :tension (latest-tension trail row-id hash)
                           :answered-hashes (set (click/answered row-id hash saved)))]
        (assoc request :prompt (prompt (assoc request :copies (refused-copies trail row-id hash))))))))

(def ^:private parts [:if :however :then :because])

(defn- render-pattern [{:keys [mission-id row-id]} {:keys [agent-id job-id]} report date]
  (str "@flexiarg " (:pattern-id report) "\n"
       "@title " (str/trim (:title report)) "\n"
       "@status proposed (" date "; written by " agent-id " in job " job-id
       " for mission " mission-id ", hole " row-id "; not yet judged)\n"
       (apply str (for [part parts]
                    (str "\n  + " (str/upper-case (name part)) ":\n    "
                         (str/trim (get report part)) "\n")))))

(defn- id-error [catalogue id]
  (cond
    (not (and (string? id) (re-matches #"[a-z0-9-]+/[a-z0-9-]+" id))) :invalid-id
    (not (contains? (sections catalogue) (first (str/split id #"/")))) :unknown-section
    (or (some #(= id (:id %)) (:patterns catalogue))
        (some #(= (str id ".flexiarg") (:path %)) (concat (:patterns catalogue) (:unread catalogue)))
        ;; Files that share an id are unread at other paths; one more would be too.
        (some (fn [reason] (and (vector? reason) (= [:duplicate-id id] (take 2 reason))))
              (mapcat :unread (:unread catalogue))))
    :id-in-use))

(defn- proposed [request exchange report date]
  (let [id (:pattern-id report)
        path (str id ".flexiarg")
        text (render-pattern request exchange report date)
        parsed (catalogue/parse path (bytes-of text))
        prose (select-keys parsed parts)
        original (into {} (map (fn [k] [k (str/trim (get report k))]) parts))]
    (cond
      (or (not= id (:id parsed)) (not= original prose)
          (some #(re-find #"[\r\n]" (str %))
                [(:title report) date (:agent-id exchange) (:job-id exchange)
                 (:mission-id request) (:row-id request)])
          (some #(re-find #"(?m)^[ \t]*@" %) (vals original)))
      {:refusal :unreadable-pattern}

      :else
      (let [hash (:hash parsed)
            fitted (merge (select-keys request [:reading :row-id])
                          (select-keys report [:square :cite])
                          {:pattern [id hash] :fitter (:agent-id exchange) :judge ""
                           :joint {:tension false :ground false :result false}})]
        {:answer [:supply [{:pattern fitted :parts prose :writer (:agent-id exchange)}]]
         :file {:path path :text text :hash hash}}))))

(defn written-pattern
  "Read one job. A decline is LifecycleClick.VerdictOn.noAnswer at 53effdc754.
   The date comes from the caller. Keep the exchange without the catalogue,
   including on refusal."
  [request reply date]
  (let [response (seats/read-reply request reply)
        not-written? (contains? (:report response) :not-written)
        report (:report response)
        checked (cond
                  (:refusal response) response
                  (not (and (map? report)
                            (if not-written?
                              (= (set (keys report)) #{:text-sha256 :not-written})
                              (= (set (keys report))
                                 #{:text-sha256 :pattern-id :title :if :however :because :then :square :cite}))))
                  (merge response
                         (seats/key-reason report (if not-written? #{:text-sha256 :not-written}
                                                      #{:text-sha256 :pattern-id :title :if :however
                                                        :because :then :square :cite})))
                  (not= (:text-sha256 report) (get-in request [:reading :content-sha256]))
                  (assoc response :refusal :text-hash)
                  :else response)
        refusal (:refusal checked)
        exchange (:exchange checked)
        exchange (update exchange :request dissoc :catalogue)]
    (assoc
     (cond
       refusal checked
       not-written? (if (seats/written? (:not-written report))
                {:answer [:no-answer {:who (:agent-id exchange) :words (:not-written report)}]}
                {:refusal :blank-not-written})
       :else
       (let [id (:pattern-id report)
             error (id-error (:catalogue request) id)
             bad (filterv #(not (seats/written? (get report %))) (conj parts :title))
             fields (seats/fit-errors (assoc report :statement ""))]
         (cond
           error {:refusal error :pattern-id id}
           (seq bad) {:refusal :invalid-prose :fields bad}
           (seq fields) {:refusal :malformed-fit :fields fields}
           :else (proposed request exchange report date))))
     :exchange exchange)))
