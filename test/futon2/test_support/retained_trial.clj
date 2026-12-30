(ns futon2.test-support.retained-trial
  "Reader projections of the indexed 2026-12-15 trial. Each file names
  its source record and SHA-256. The index pins the projected bytes."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.selection-record :as selection-record]))

(defn read-epoch [epoch]
  (let [index (io/file "test/fixtures/retained-trial-2026-12-15" selection-record/index-name)
        {:keys [reference]} (nth (mapv edn/read-string (str/split-lines (slurp index)))
                                 (dec epoch))]
    [(selection-record/read-reference reference) (:path reference)]))
