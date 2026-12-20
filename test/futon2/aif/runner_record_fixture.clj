(ns futon2.aif.runner-record-fixture
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [futon2.aif.full-loop-runner :as runner]))

(defn with-dir [f]
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory
                     "runner-record-fixture"
                     (make-array java.nio.file.attribute.FileAttribute 0)))]
    (try
      (f dir)
      (finally
        (doseq [file (reverse (file-seq dir))]
          (io/delete-file file true))))))

(defn record-run [during-run]
  (with-dir
    (fn [dir]
      (with-redefs-fn
        {#'runner/ensure-dispatch-seat! (constantly nil)
         #'runner/refuse-on-runner-source-drift! (constantly {:test-only true})
         #'runner/post-wm-status! (fn [& _] nil)
         #'runner/run-opportunity-core!
         (fn [_]
           (during-run)
           {:outcome :incomplete :checkpoints {}})}
        (fn []
          (edn/read-string
           (slurp (:run-record
                   (runner/run-opportunity!
                    {:run-record-dir (.getPath dir)
                     :scan-render-fn (fn [& _] nil)})))))))))
