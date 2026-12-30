(ns futon2.aif.generic.test-source
  (:require [clojure.java.io :as io]))

(defn source-root []
  ;; Scan the source used on this classpath, independent of the working directory.
  (let [url (io/resource "futon2/aif/generic/model.clj")]
    (when-not (and url (= "file" (.getProtocol url)))
      (throw (ex-info "Generic source scans require a source checkout" {:resource url})))
    (.getParentFile (io/file url))))

(defn source-files []
  (let [root (source-root)
        files (filterv #(and (.isFile %) (.endsWith (.getName %) ".clj")) (file-seq root))]
    (when-not (seq files)
      (throw (ex-info "No generic source files to scan" {:source-root root})))
    files))

(defn point-receipt
  "A one-column test kernel with a point message and no learned outcomes."
  [likelihood outcome-count]
  {:K (mapv vector likelihood) :xi [1] :likelihood likelihood
   :l (vec (repeat outcome-count 0))})
