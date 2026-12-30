(ns futon2.aif.runner-record-fixture
  (:require [clojure.java.io :as io]))

(defn with-dir [f]
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory
                     "runner-record-fixture"
                     (make-array java.nio.file.attribute.FileAttribute 0)))]
    (try
      (f dir)
      (finally
        (doseq [file (reverse (file-seq dir))]
          (io/delete-file file true))))))
