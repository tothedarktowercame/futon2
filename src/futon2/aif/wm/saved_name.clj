(ns futon2.aif.wm.saved-name
  "WholeClickNaming at d05413fffe. Read the saved trail and original file
   row without the choice engine or any turn writer.")

(def purpose
  "LifecycleClick.purpose."
  [["initial" [[:purpose "what is this mission for?"]]]])

(defn- saved-link [saved]
  (get-in saved [:mission :entry :link]))

(defn- own-save? [row saved]
  (and (some? saved) (= (:id row) (get-in saved [:mission :entry :id]))))

(defn- named-words?
  "WholeClickNaming.canName and backs use Lean Char.isWhitespace."
  [words]
  (if (string? words)
    (let [index 0]
      ^{:decreases (-' (count words) index)}
      (loop [index index]
        (cond
          (= (count words) index) false
          (contains? #{\space \tab \return \newline} (get words index))
          (recur (inc' index))
          :else true)))
    false))

(defn- natural? [x]
  (and (integer? x) (<= 0 x)))

(defn- pin? [pin]
  (and (map? pin) (= 2 (count pin)) (string? (:path pin)) (string? (:sha256 pin))))

(defn- reading?
  "LifecycleTurn.MissionReading. Clojure also carries a publication pin as a receipt."
  [reading]
  (and (map? reading) (= 3 (count reading))
       (pin? (:source reading)) (string? (:content-sha256 reading))
       (or (string? (:receipt reading)) (pin? (:receipt reading)))))

(defn- passage? [passage]
  (let [span (:span passage)]
    (and (map? passage) (= 2 (count passage)) (reading? (:reading passage))
         (map? span) (= 2 (count span))
         (natural? (:start-byte span)) (natural? (:end-byte span)))))

(defn- judgment?
  "LifecycleClick.NamingJudgment. Mechanical faults can be saved as judgments."
  [answer]
  (and (map? answer) (= 6 (count answer))
       (string? (:benefit answer)) (passage? (:passage answer))
       (string? (:proposer answer)) (string? (:judge answer)) (string? (:receipt answer))
       (contains? #{:stated :not-stated} (:verdict answer))))

(defn- reviewed-judgment?
  "Check the consequences of WholeClickNaming.reviewed visible in the entry.
   The original view and the citation's upper byte bound are checked by the turn."
  [answer hash]
  (let [span (get-in answer [:passage :span])]
    (and (= hash (get-in answer [:passage :reading :content-sha256]))
         (< (:start-byte span) (:end-byte span))
         (not (empty? (:proposer answer))) (not (empty? (:judge answer)))
         (not= (:proposer answer) (:judge answer))
         (named-words? (:benefit answer)) (named-words? (:receipt answer)))))

(defn- naming-entry?
  "LifecycleClick.NamingAnswer as emitted by WholeClickNaming.asked."
  [entry]
  (let [data (get entry 1)]
    (and (vector? entry) (= 2 (count entry)) (map? data)
         (case (:kind data)
           :judged (let [{:keys [answer accepted asked-hash reviewed]} data]
                     (and (= 5 (count data)) (judgment? answer)
                          (boolean? accepted) (boolean? reviewed) (string? asked-hash)
                          (= accepted (and reviewed (= :stated (:verdict answer))))
                          (or (not reviewed) (reviewed-judgment? answer asked-hash))))
           :none-stated (and (= 4 (count data)) (reading? (:reading data))
                             (named-words? (:proposer data)) (named-words? (:receipt data)))
           false))))

(defn- operator-entry?
  "LifecycleClick.EntryOn.operatorAnswer, including the disk index and restoration checks."
  [entry index]
  (and (vector? entry) (= 6 (count entry))
       (let [[_ at words receipt can-now restored] entry]
         (and (natural? at) (< at index) (string? words) (named-words? receipt)
              (boolean? can-now) (vector? restored) (every? named-words? restored)
              (= (count restored) (count (set restored)))
              (or can-now (empty? restored))))))

(defn- trail-error
  "Check the representations read here, returning the first malformed entry in trail order."
  [trail]
  (if (vector? trail)
    (let [index 0]
      ^{:decreases (-' (count trail) index)}
      (loop [index index]
        (when (< index (count trail))
          (let [entry (get trail index)
                tag (when (sequential? entry) (first entry))
                reason (case tag
                         :naming (when-not (naming-entry? entry) :malformed-naming)
                         :operator-answer (when-not (operator-entry? entry index) :malformed-operator-answer)
                         nil)]
            (if reason
              {:status :refused :reason reason :index index}
              (recur (inc' index)))))))
    {:status :refused :reason :malformed-trail}))

(defn retained
  "WholeClickNaming.retained. A typed or filled row keeps its original reading."
  [saved hash]
  {:pre [(map? saved) (string? hash)]}
  (let [rows (get-in saved [:mission :rows])
        index 0]
    ^{:decreases (-' (count rows) index)}
    (loop [index index]
      (if (= (count rows) index)
        false
        (let [hole (:hole (get rows index))]
          (if (and (contains? #{:typed :filled} (get-in hole [:typing :kind]))
                   (= hash (get-in hole [:place :reading :content-sha256])))
            true
            (recur (inc' index))))))))

(defn- pin-holds? [row hash]
  (and (some? (:pin row)) (= hash (get-in row [:pin :sha256]))))

(defn holds-for
  "WholeClickNaming.holdsFor."
  [saved row hash]
  {:pre [(map? saved) (map? row) (string? hash)]}
  (or (pin-holds? row hash) (retained saved hash)))

(defn- finding? [entry]
  (and (= :naming (get entry 0)) (= :none-stated (get-in entry [1 :kind]))))

(defn- purpose-reading [trail index]
  (when (and (< 0 index) (< index (count trail)) (= [:returned purpose false] (get trail index)))
    (let [previous (get trail (-' index 1))]
      (when (finding? previous) (get-in previous [1 :reading])))))

(defn purpose-at
  "WholeClickNaming.purposeAt. Return the reading, nil, or a disk refusal."
  [saved index]
  {:pre [(map? saved) (natural? index)]}
  (let [trail (:trail saved)]
    (or (trail-error trail) (purpose-reading trail index))))

(defn- supports-link? [saved row benefit entry]
  (let [data (get entry 1)]
    (case (get entry 0)
      :naming (let [answer (:answer data)
                    hash (:asked-hash data)]
                (and (= :judged (:kind data)) (true? (:accepted data)) (true? (:reviewed data))
                     (= benefit (:benefit answer))
                     (= hash (get-in answer [:passage :reading :content-sha256]))
                     (holds-for saved row hash)))
      :operator-answer
      (let [reading (purpose-reading (:trail saved) data)]
        (and (true? (get entry 4)) (= benefit (get entry 2))
             (named-words? (get entry 2)) (named-words? (get entry 3))
             (some? reading) (holds-for saved row (:content-sha256 reading))))
      false)))

(defn backs
  "WholeClickNaming.backs at a zero-based place in the saved trail.
   Return a boolean or the first malformed-entry refusal."
  [saved row benefit index]
  {:pre [(map? saved) (map? row) (string? benefit) (natural? index)]}
  (or (trail-error (:trail saved))
      (and (< index (count (:trail saved)))
           (supports-link? saved row benefit (get (:trail saved) index)))))

(defn- current-finding? [row trail]
  (let [index 0]
    ^{:decreases (-' (count trail) index)}
    (loop [index index]
      (if (= (count trail) index)
        false
        (let [entry (get trail index)]
          (if (and (finding? entry) (pin-holds? row (get-in entry [1 :reading :content-sha256])))
            true
            (recur (inc' index))))))))

(defn- waiting-on-text? [row saved]
  (and (= :none (:kind row)) (own-save? row saved) (nil? (saved-link saved))
       (current-finding? row (:trail saved))))

(defn waiting?
  "WholeClickNaming.waiting. Counts a finding on the current text once."
  [row saved]
  {:pre [(map? row) (or (nil? saved) (map? saved))]}
  (if (own-save? row saved)
    (or (trail-error (:trail saved)) (waiting-on-text? row saved))
    false))

(defn- saved-origin [row saved benefit]
  (let [trail (:trail saved)
        index (-' (count trail) 1)]
    ^{:decreases (+' index 1)}
    (loop [index index]
      (when (<= 0 index)
        (let [entry (get trail index)]
          (if (supports-link? saved row benefit entry)
            [(if (= :naming (get entry 0)) :naming :operator) index]
            (recur (-' index 1))))))))

(defn origin
  "WholeClickNaming.origin. Return :file, [:naming index], [:operator index],
   nil for an unbacked link, or a disk refusal. A file name is the origin of
   a saved link only when that link agrees with the file."
  [row saved]
  {:pre [(map? row) (or (nil? saved) (map? saved))]}
  (when (own-save? row saved)
    (let [link (saved-link saved)
          kind (:kind row)]
      (or (trail-error (:trail saved))
          (if (= :none kind)
            (when (= :single (get link 0)) (saved-origin row saved (get link 1)))
            (when (= link kind) :file))))))

(defn read-row
  "WholeClickNaming.readRow and origin kept beside one another.
   Return {:row row :origin origin} or a disk refusal."
  [row saved]
  {:pre [(map? row) (or (nil? saved) (map? saved))]}
  (let [source (origin row saved)]
    (if (= :refused (:status source))
      source
      {:origin source
       :row (if (vector? source)
              (let [link (saved-link saved)]
                (assoc (assoc row :kind link) :link (get link 1)))
              row)})))

(defn- still-open? [hash entry]
  (case (get entry 0)
    :naming (let [data (get entry 1)]
              (and (= :judged (:kind data)) (false? (:accepted data)) (= hash (:asked-hash data))))
    :length-reached (or (= [:length-reached 1 false false [] false] entry)
                        (= [:length-reached 1 false false [] true] entry))
    :skim true
    :operator-answer (false? (get entry 4))
    false))

(defn- open-purpose-index [row saved]
  (when (and (= :none (:kind row)) (own-save? row saved)
             (nil? (saved-link saved)) (some? (:pin row)))
    (let [hash (get-in row [:pin :sha256])
          trail (:trail saved)
          index (-' (count trail) 1)]
      ^{:decreases (+' index 1)}
      (loop [index index]
        (when (<= 0 index)
          (let [reading (purpose-reading trail index)]
            (cond
              (some? reading) (when (= hash (:content-sha256 reading)) index)
              (still-open? hash (get trail index)) (recur (-' index 1))
              :else nil)))))))

(defn open-purpose
  "WholeClickNaming.canName without the proposed words and receipt. The
   newest purpose return can be open because any return closes its predecessors
   under stillOpen. Return its index, nil, or a disk refusal."
  [row saved]
  {:pre [(map? row) (or (nil? saved) (map? saved))]}
  (when saved
    (or (trail-error (:trail saved)) (open-purpose-index row saved))))

(defn can-name?
  "WholeClickNaming.canName. Test a purpose answer without writing it.
   Return a boolean or a disk refusal."
  [row saved index words receipt]
  {:pre [(map? row) (map? saved) (natural? index) (string? words) (string? receipt)]}
  (let [open (open-purpose row saved)]
    (if (= :refused (:status open))
      open
      (and (= index open) (named-words? words) (named-words? receipt)))))

(defn- barred-name [entry hash]
  (let [data (get entry 1)
        answer (:answer data)]
    (when (and (= :naming (get entry 0)) (= :judged (:kind data))
               (false? (:accepted data)) (true? (:reviewed data))
               (= hash (:asked-hash data)) (= :not-stated (:verdict answer)))
      (:benefit answer))))

(defn refused-on
  "WholeClickNaming.refusedOn. Return each barred name in order of its
   first refusal on this text, or the first malformed-entry refusal."
  [saved hash]
  {:pre [(map? saved) (string? hash)]}
  (let [trail (:trail saved)
        problem (trail-error trail)
        index 0]
    (if problem
      problem
      ^{:decreases (-' (count trail) index)}
      (loop [index index seen #{} names []]
        (if (= index (count trail))
          names
          (let [benefit (barred-name (get trail index) hash)]
            (if (or (nil? benefit) (contains? seen benefit))
              (recur (inc' index) seen names)
              (recur (inc' index) (conj seen benefit) (conj names benefit)))))))))
