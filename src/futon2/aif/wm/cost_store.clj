(ns futon2.aif.wm.cost-store
  "The machine tables and their shared publication journal.
   WholeClick.machineAt and replayPreferences at 58c9dbb474 specify the
   tables. The frame places them beside saved/ and clicks/."
  (:require [clojure.java.io :as io]
            [futon2.aif.wm.learned-preferences :as preferences]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.occasion-store :as occasions]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.whole-click :as whole])
  (:import [java.io IOException]
           [java.nio.file Files LinkOption NoSuchFileException]
           [java.time Instant DateTimeException]))

(defn read-costs [root]
  (store/read-checked (io/file (str root) "costs.edn") cost/table-error))

(defn write-costs! [root previous table]
  (store/write-checked! root "costs.edn" previous table cost/table-error))

(defn- history-key [layer outcome]
  {:pre []}
  (if (= layer :upper)
    outcome
    (when (= :passing-witness (get outcome 0)) (get outcome 1))))

(defn- history-matches? [layer start table]
  {:pre [(map? start) (map? table)]}
  (let [history (:history table)
        i 0]
    ^{:decreases (-' (count history) i)}
    (loop [i i ids #{} expected (:counts start)]
      (if (= i (count history))
        (= expected (:counts table))
        (let [entry (get history i)
              id (:id entry)
              key (history-key layer (:outcome entry))
              guarded (not (contains? expected key))]
          (if (or (contains? ids id) (not (contains? (:seen table) id))
                  (not= guarded (:guarded entry)))
            false
            (recur (inc' i) (conj ids id)
                   (if guarded expected (assoc expected key (inc' (get expected key)))))))))))

(defn book-file-error
  "LifecycleGuardedPreference.counts, once and recorded at 58c9dbb474.
   A machine history begins at LifecyclePreferenceTable.initial."
  [book]
  {:pre []}
  (or (preferences/book-error book)
      (let [start (preferences/initial-book)]
        (when-not (and (history-matches? :upper (:upper start) (:upper book))
                       (history-matches? :lower (:lower start) (:lower book)))
          {:status :refused :reason :preference-history}))))

(defn read-preferences [root]
  (store/read-checked (io/file (str root) "preferences.edn") book-file-error))

(defn write-preferences! [root previous book]
  (store/write-checked! root "preferences.edn" previous book book-file-error))

(defn- move-number [move]
  (:number move))

(defn- click-time [click]
  (:time click))

(defn- click-name [click]
  (:name click))

(defn- ordered-steps [click]
  (let [moves (vec (sort-by move-number (:moves click)))
        steps (if (:wait click) (conj moves (:wait click)) moves)]
    (if (:close click) (conj steps {:close (:close click)}) steps)))

(defn ordered-receipts
  "The frame orders simultaneous clicks by their directory names only
   when their instants agree. The store compares the old table under its
   lock, so a competing publication can refuse as stale. Within a click,
   numeric move order precedes the return and the close."
  [clicks]
  {:pre [(vector? clicks)]}
  (let [ordered (sort-by click-time (sort-by click-name clicks))]
    (vec (mapcat ordered-steps ordered))))

(defn- saved-step? [missions step]
  ;; The frame has two witnesses. An explicit refusal never falls back
  ;; to equality, even if a different click left the same state.
  (let [record (:record step)
        written (:write step)
        after (:after record)]
    (or (= :written (:status written))
        (and (nil? written) (map? after)
             (= (cost/persisted after) (get missions (:id record)))))))

(defn- read-preference-step [book record]
  {:pre [(map? book) (map? record)]}
  (let [receipt (:receipt record)]
    (cond
      (contains? (get-in book [:lower :seen]) (:id receipt)) book
      (= :stop (:kind receipt)) (whole/learn-wait {:ending [:returned] :wait receipt} book)
      :else (whole/learn-move book record))))

(defn- carry-event [previous-costs previous-book missions state item]
  {:pre [(map? missions) (map? state) (map? item)]}
  (let [table (:costs state)
        book (:preferences state)
        close (:close item)]
    (if close
      (cond
        (nil? previous-book) {:refusal :preferences :reason :missing}
        (contains? (get-in book [:upper :seen]) (:id close)) state
        :else (let [learned (preferences/close-click book (:id close) (:class close))]
                (if (= :refused (:status learned))
                  {:refusal :preferences :reason (:reason learned)}
                  (assoc state :preferences learned))))
      (let [record (:record item)
            receipt (:receipt record)
            id (:id receipt)
            error (cost/receipt-error receipt)
            counted (contains? (:seen table) id)]
        (cond
          error {:refusal :costs :reason (:reason error)}
          (and counted (contains? (get-in book [:lower :seen]) id)) state
          (not (saved-step? missions item))
          (assoc state :not-carried (conj (:not-carried state) id))
          (nil? previous-costs) {:refusal :costs :reason :missing}
          (nil? previous-book) {:refusal :preferences :reason :missing}
          :else (let [learned (read-preference-step book record)]
                  (if (= :refused (:status learned))
                    {:refusal :preferences :reason (:reason learned)}
                    (assoc (assoc state :costs (if counted table (cost/update-costs table receipt)))
                           :preferences learned))))))))

(defn carry
  "WholeClick.replayPreferences and LifecycleCostLearning.carry.
   Share the order and saved-step proof. The tables consume ids separately."
  [previous-costs previous-book missions clicks]
  {:pre [(or (nil? previous-costs) (map? previous-costs))
         (or (nil? previous-book) (map? previous-book)) (map? missions) (vector? clicks)]}
  (let [events (ordered-receipts clicks)
        i 0]
    ^{:decreases (-' (count events) i)}
    (loop [i 0 state {:costs (or previous-costs (cost/initial-costs))
                      :preferences (or previous-book (preferences/initial-book))
                      :not-carried []}]
      (if (or (= i (count events)) (:refusal state))
        state
        (recur (inc' i) (carry-event previous-costs previous-book missions state (get events i)))))))

(defn- read-map [file]
  (store/read-checked file (fn [value] (when-not (map? value) {:reason :record}))))

(defn- step-files [dir record-name write-name]
  (let [record (read-map (io/file dir record-name))]
    (cond
      (:refusal record) (throw (ex-info "Cannot read a click record" {:reason (:refusal record)}))
      (contains? (:value record) :receipt)
      (let [written (read-map (io/file dir write-name))]
        (if (:refusal written)
          (throw (ex-info "Cannot read a write result" {:reason (:refusal written)}))
          (let [step {:record (:value record) :write (:value written)}
                prepared (when (= record-name "record.edn") (read-map (io/file dir "occasions.edn")))]
            (if (or (nil? prepared) (:missing prepared))
              step
              (assoc step :occasions prepared))))))))

(defn- directories [dir]
  (try
    (with-open [paths (Files/newDirectoryStream (.toPath dir))]
      (let [options (into-array LinkOption [LinkOption/NOFOLLOW_LINKS])]
        (vec (for [path paths :when (Files/isDirectory path options)] (.toFile path)))))
    (catch NoSuchFileException _ [])))

(defn- read-move [click dir]
  (let [name (.getName dir)]
    (when (re-matches #"[1-9][0-9]*" name)
      (when-let [step (step-files dir "record.edn" "write.edn")]
        (let [n (bigint name)]
          (cond-> (assoc step :number n)
            (:occasions step) (assoc :occasion-place {:click click :move (dec' n)})))))))

(defn instant-number
  "A click directory name as epoch nanoseconds."
  [name]
  {:pre [(string? name)]}
  (let [time (Instant/parse name)]
    (+' (*' (.getEpochSecond time) 1000000000) (.getNano time))))

(defn- close-error [id value]
  (let [relation (:relation value)]
    (when-not (and (map? value) (= #{:id :class :relation} (set (keys value)))
                   (= id (:id value))
                   (or (nil? relation) (keyword? relation)
                       (and (vector? relation) (= 2 (count relation)) (= :other (get relation 0))
                            (integer? (get relation 1)) (<= 0 (get relation 1))))
                   (not= :refused (:status (preferences/close-click (preferences/initial-book)
                                                                    id (:class value)))))
      {:reason :close-record})))

(defn- read-close [dir name]
  (let [result (store/read-checked (io/file dir "close.edn") (partial close-error name))]
    (when (:refusal result)
      (throw (ex-info "Cannot read a close record" {:refusal :preferences :reason (:refusal result)})))
    (:value result)))

(defn- read-click [dir]
  (let [name (.getName dir)
        moves (vec (keep (fn [move] (read-move name move)) (directories (io/file dir "moves"))))
        wait (step-files dir "wait.edn" "return.edn")
        close (read-close dir name)]
    (when (or (seq moves) wait close)
      {:time (instant-number name) :name name :moves moves :wait wait :close close})))

(defn- read-clicks [root]
  (vec (keep read-click (directories (io/file (str root) "clicks")))))

(defn- publish-recovery! [root old-costs old-book result]
  ;; The frame creates both starting files before consulting layer 1.
  ;; It publishes costs first, including during recovery. Each table
  ;; keeps its own seen ids. Partial initialization is a missing file.
  (let [costs (:costs result)
        book (:preferences result)
        costs-written (when (not= old-costs costs) (write-costs! root old-costs costs))]
    (if (:refusal costs-written)
      {:refusal :costs :reason (:refusal costs-written) :not-carried (:not-carried result)}
      (let [book-written (when (not= old-book book) (write-preferences! root old-book book))]
        (if (:refusal book-written)
          {:refusal :preferences :reason (:refusal book-written) :not-carried (:not-carried result)}
          (assoc result :previous-costs costs :previous-preferences book))))))

(defn- place-key [{:keys [click move]}]
  [(instant-number click) click (if (nil? move) -1 move)])

(defn- log-prefix? [old new]
  (let [n (count old) i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (or (= i n)
          (and (< i (count new)) (= (get old i) (get new i))
               (recur (inc' i)))))))

(defn- stage-occasion [known step]
  (let [place (:occasion-place step)
        prepared (:occasions step)
        value (:value prepared)
        previous (or (:next known) (:value known))
        error (cond
                (:refusal prepared) (:refusal prepared)
                (:refusal value) (:refusal value)
                (not= place (:through value)) :occasion-through
                :else (get (occasions/file-error (get-in step [:record :id]) value) :reason))]
    (try
      (cond
        (:refusal known) known
        (and previous (not (neg? (compare (place-key (:through previous)) (place-key place))))) known
        error (assoc (assoc known :refusal error) :place place)
        (not (log-prefix? (:log previous) (:log value)))
        (assoc (assoc known :refusal :occasion-log-prefix) :place place)
        :else (assoc known :next value))
      (catch DateTimeException _ (assoc (assoc known :refusal :occasion-through) :place place)))))

(defn- stage-occasions [root missions steps]
  (let [n (count steps) i 0]
    ^{:decreases (-' n i)}
    (loop [i i staged {}]
      (if (= i n)
        staged
        (let [step (get steps i)
              id (get-in step [:record :id])]
          (recur (inc' i)
                 (if (and (:occasions step) (saved-step? missions step))
                   (let [known (if (contains? staged id) (get staged id)
                                   (occasions/read-occasion root id))]
                     (assoc staged id (stage-occasion known step)))
                   staged)))))))

(defn- recover-occasions! [root missions clicks]
  ;; The keeper publishes only the last saved prospect for each mission.
  ;; The click files are candidates, never a second occasion record.
  (let [staged (stage-occasions root missions (ordered-receipts clicks))
        ids (vec (sort (keys staged)))
        n (count ids) i 0]
    ^{:decreases (-' n i)}
    (loop [i i refusals {}]
      (if (= i n)
        refusals
        (let [id (get ids i)
              candidate (get staged id)
              problem (or (:refusal candidate)
                          (when (:next candidate)
                            (:refusal (occasions/write-occasion! root id (:value candidate) (:next candidate)))))]
          (recur (inc' i)
                 (if problem
                   (assoc refusals id {:reason problem :place (:place candidate)})
                   refusals)))))))

(defn start!
  "Recover both machine tables before the field is read. An absent pair
   is a fresh start only without a saved step or close."
  [root missions]
  (try
    (let [cost-file (read-costs root)
          book-file (read-preferences root)
          table (:value cost-file)
          book (:value book-file)]
      (cond
        (:refusal cost-file) {:refusal :costs :reason (:refusal cost-file)}
        (:refusal book-file) {:refusal :preferences :reason (:refusal book-file)}
        (and book (nil? table)) {:refusal :costs :reason :missing}
        (and table (nil? book)) {:refusal :preferences :reason :missing}
        :else (let [clicks (read-clicks root)
                    result (carry table book missions clicks)
                    tables (if (:refusal result) result (publish-recovery! root table book result))]
                (if (:refusal tables)
                  tables
                  (let [refusals (recover-occasions! root missions clicks)]
                    (if (empty? refusals) tables (assoc tables :occasion-refusals refusals)))))))
    (catch DateTimeException _ {:refusal :costs :reason :click-time})
    (catch IOException _ {:refusal :costs :reason :read})
    (catch clojure.lang.ExceptionInfo e
      (if (:reason (ex-data e))
        (merge {:refusal :costs} (ex-data e))
        (throw e)))))
