(ns futon2.aif.wm.cost-store
  "One cost table per root. WholeClick.machineAt at 10cdf1a1fb specifies
   the table, while the frame places it beside saved/ and clicks/."
  (:require [clojure.java.io :as io]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.saved-store :as store])
  (:import [java.io IOException]
           [java.nio.file Files LinkOption NoSuchFileException]
           [java.time Instant DateTimeException]))

(defn read-costs [root]
  (store/read-checked (io/file (str root) "costs.edn") cost/table-error))

(defn write-costs! [root previous table]
  (store/write-checked! root "costs.edn" previous table cost/table-error))

(defn- move-number [move]
  (:number move))

(defn- click-time [click]
  (:time click))

(defn- click-name [click]
  (:name click))

(defn- ordered-steps [click]
  (let [moves (vec (sort-by move-number (:moves click)))]
    (if (:wait click) (conj moves (:wait click)) moves)))

(defn ordered-receipts
  "The frame orders simultaneous clicks by their directory names only
   when their instants agree. The store compares the old table under its
   lock, so a competing publication can refuse as stale. Within a click,
   numeric move order precedes the return."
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

(defn carry
  "LifecycleCostLearning.carry, once and firstReceipt at 10cdf1a1fb.
   A missing table beside a saved receipt is a refusal, even if the
   receipt would have been sufficient to rebuild the initial table."
  [previous missions clicks]
  {:pre [(or (nil? previous) (map? previous)) (map? missions) (vector? clicks)]}
  (let [steps (ordered-receipts clicks)
        start (or previous (cost/initial-costs))
        i 0]
    ^{:decreases (-' (count steps) i)}
    (loop [i i table start skipped []]
      (if (= i (count steps))
        {:costs table :not-carried skipped}
        (let [step (get steps i)
              receipt (get-in step [:record :receipt])
              id (:id receipt)
              error (cost/receipt-error receipt)]
          (cond
            error {:refusal :costs :reason (:reason error)}
            (contains? (:seen table) id) (recur (inc' i) table skipped)
            (not (saved-step? missions step)) (recur (inc' i) table (conj skipped id))
            (nil? previous) {:refusal :costs :reason :missing :not-carried skipped}
            :else (recur (inc' i) (cost/update-costs table receipt) skipped)))))))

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
          {:record (:value record) :write (:value written)})))))

(defn- directories [dir]
  (try
    (with-open [paths (Files/newDirectoryStream (.toPath dir))]
      (let [options (into-array LinkOption [LinkOption/NOFOLLOW_LINKS])]
        (vec (for [path paths :when (Files/isDirectory path options)] (.toFile path)))))
    (catch NoSuchFileException _ [])))

(defn- read-move [dir]
  (let [name (.getName dir)]
    (when (re-matches #"[1-9][0-9]*" name)
      (when-let [step (step-files dir "record.edn" "write.edn")]
        (assoc step :number (bigint name))))))

(defn- instant-number [name]
  (let [time (Instant/parse name)]
    (+' (*' (.getEpochSecond time) 1000000000) (.getNano time))))

(defn- read-click [dir]
  (let [moves (vec (keep read-move (directories (io/file dir "moves"))))
        wait (step-files dir "wait.edn" "return.edn")
        name (.getName dir)]
    (when (or (seq moves) wait)
      {:time (instant-number name) :name name :moves moves :wait wait})))

(defn- read-clicks [root]
  (vec (keep read-click (directories (io/file (str root) "clicks")))))

(defn start!
  "Recover saved receipts before the field is read. A recovered table is
   published against the snapshot read here. An empty root has no table
   until its first step is saved."
  [root missions]
  (try
    (let [file (read-costs root)
          previous (:value file)]
      (if (:refusal file)
        {:refusal :costs :reason (:refusal file)}
        (let [result (carry previous missions (read-clicks root))
              table (:costs result)]
          (if (or (:refusal result) (= previous table) (nil? previous))
            (assoc result :previous-costs previous)
            (let [written (write-costs! root previous table)]
              (if (:refusal written)
                {:refusal :costs :reason (:refusal written) :not-carried (:not-carried result)}
                (assoc result :previous-costs table)))))))
    (catch DateTimeException _ {:refusal :costs :reason :click-time})
    (catch IOException _ {:refusal :costs :reason :read})
    (catch clojure.lang.ExceptionInfo e {:refusal :costs :reason (:reason (ex-data e))})))
