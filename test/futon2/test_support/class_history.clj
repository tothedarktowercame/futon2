(ns futon2.test-support.class-history
  "Shared hermetic class-history fixture for tests whose route scores reading
  policies through class F (reading-policy-class-free-energy)."
  (:require [clojure.java.io :as io]
            [futon2.aif.reading-policy-class-history-index :as class-history]
            [futon2.data-paths :as data-paths]))

(defn with-class-history
  "Since bfcb2484b class F reads the reading-policy class-history index from
  the data root's wm-runs, which under -Dfuton2.data-root.test=true is a
  fresh empty directory, so class F answers :history-index-absent, every
  policy refuses :class-free-energy-unavailable and the tick abstains
  before the selector. Copy the retained run-record fixture(s) at
  RECORD-PATHS into the test root's wm-runs and build their index with the
  production writer (reading-policy-class-history-index/backfill!), so
  class F is computed from real class observations; the index and the copied
  records are removed afterwards. Refuses to run when the resolved wm-runs
  directory is not under the hermetic test data root."
  [record-paths f]
  (let [dir (io/file (data-paths/path "wm-runs"))
        records (mapv #(io/file dir (.getName (io/file %))) record-paths)
        index (io/file dir class-history/index-name)]
    (when-not (and data-paths/test-mode?
                   (.startsWith (.getCanonicalPath dir)
                                (.getCanonicalPath (io/file data-paths/test-data-root))))
      (throw (ex-info "class history fixture outside the test data root"
                      {:path (str dir)})))
    (.mkdirs dir)
    (run! (fn [[src dst]] (io/copy (io/file src) dst))
          (map vector record-paths records))
    (class-history/backfill! dir index)
    (try (f) (finally (io/delete-file index true)
                      (run! #(io/delete-file % true) records)))))
