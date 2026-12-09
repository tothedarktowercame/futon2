(ns futon2.aif.want-history-f-main
  "R8 piece 5c, out of process: the summed F over every want verdict.

    clojure -M -m futon2.aif.want-history-f-main <census-dir> <cache-file> <out.edn> [pairs.edn]

  Runs the census of CENSUS-DIR with CACHE-FILE and no byte limit (the census
  writes the cache, as want-selection-census-main does), reads each
  selection's run record and click-test file with want-click-trial-main's
  reader, takes reader/reference pairs from PAIRS.edn (absent: no pairs),
  writes want-history-f/history-f's result to OUT and prints a one-line
  summary. OUT must not exist: an existing file is refused, never replaced.
  Nothing else is written; no store is touched."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [futon2.aif.want-click-trial-main :as click-trial-main]
            [futon2.aif.want-history-f :as history-f]
            [futon2.aif.want-reader-rates :as rates]
            [futon2.aif.want-selection-census :as census])
  (:import [java.nio.file Files OpenOption StandardOpenOption]))

(defn readers
  "The run-record and click-test readers want-step-record/steps takes, over
  the census directory DIR and the click-test directory CLICK-TEST-DIR. Both
  read with want-click-trial-main/read-run-record (EDN, tagged literals kept)."
  [dir click-test-dir]
  {:read-record
   (fn [item]
     (let [f (io/file (str dir) (str (:file item)))]
       (or (click-trial-main/read-run-record f)
           {:status :refused :reason :run-record-unreadable :file (str f)})))
   :read-click-test
   (fn [run-id]
     (let [f (io/file (str click-test-dir) (str run-id ".edn"))]
       (when (.exists f)
         (or (click-trial-main/read-run-record f)
             {:status :refused :reason :click-test-unreadable :file (str f)}))))})

(defn read-pairs
  "The pairs in PAIRS-FILE, or [] when no file is named."
  [pairs-file]
  (if pairs-file
    (edn/read-string (slurp (str pairs-file)))
    []))

(defn run
  "The history F of DIR with CACHE-FILE, CLICK-TEST-DIR and PAIRS-FILE (nil
  for none), with what it read, as data."
  [dir cache-file click-test-dir pairs-file]
  (let [t0 (System/nanoTime)
        c (census/census dir {:cache-file cache-file :max-uncached-bytes Long/MAX_VALUE})
        {:keys [read-record read-click-test]} (readers dir click-test-dir)
        r (rates/rates (read-pairs pairs-file))
        out (history-f/history-f c read-record read-click-test r)]
    (assoc out :inputs
           {:census {:dir (:dir c) :status (:status c) :reason (:reason c)
                     :records (:records c) :selections (count (:selections c))
                     :cache (:cache c)}
            :click-test-dir (str click-test-dir)
            :click-test-dir-exists? (.isDirectory (io/file (str click-test-dir)))
            :pairs-file (some-> pairs-file str)
            :rates (dissoc r :schema)
            :wall-ms (quot (- (System/nanoTime) t0) 1000000)})))

(defn write-new!
  "Write VALUE to OUT, which must not exist. Returns nil, or a refusal."
  [out value]
  (let [f (io/file (str out))]
    (if (.exists f)
      {:status :refused :reason :out-exists :file (str f)}
      (do (some-> (.getParentFile f) .mkdirs)
          (Files/write (.toPath f) (.getBytes (str (pr-str value) "\n") "UTF-8")
                       ^"[Ljava.nio.file.OpenOption;"
                       (into-array OpenOption [StandardOpenOption/CREATE_NEW
                                               StandardOpenOption/WRITE]))
          nil))))

(defn summary [out]
  (select-keys out [:status :reason :keys :clicks :steps :without-observation :whys
                    :rates-status :rates-reason :F]))

(defn -main [& args]
  (if-not (<= 3 (count args) 4)
    (do (binding [*out* *err*]
          (println "usage: want-history-f-main <census-dir> <cache-file> <out.edn> [pairs.edn]"))
        (System/exit 2))
    (let [[dir cache-file out pairs-file] args]
      (if (.exists (io/file out))
        (do (binding [*out* *err*] (println "refused: out exists" out))
            (System/exit 2))
        (let [result (run dir cache-file (click-trial-main/record-dir) pairs-file)
              refusal (write-new! out result)]
          (if refusal
            (do (binding [*out* *err*] (prn refusal)) (System/exit 2))
            (do (prn (assoc (summary result) :out out))
                (shutdown-agents)
                (System/exit 0))))))))
