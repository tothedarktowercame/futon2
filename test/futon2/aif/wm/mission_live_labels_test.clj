(ns futon2.aif.wm.mission-live-labels-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.mission-files :as files]))

(defn- rob's?
  "mfuton-share is Rob's repository and we do not edit it, so an unlabelled
   file there is listed and does not fail this test (claude-67, 2026-12-31).
   The field still treats that file as open."
  [root path]
  (str/starts-with? path (str root "/mfuton-share/")))

(defn- unlabelled [root]
  (group-by #(if (rob's? root %) :listed :failing)
            (sort (map #(get-in % [:source :path])
                       (filter :unlabelled? (:missions (files/load-missions-from-files root)))))))

(deftest live-labels
  (let [root files/default-code-root
        {:keys [listed failing]} (unlabelled root)]
    (is (seq (:missions (files/load-missions-from-files root)))
        (str "No mission files read under " root))
    (println "Unlabelled in mfuton-share, open and not edited here:" (pr-str (vec listed)))
    (is (empty? failing) (str "Expected OPEN or CLOSED in " (pr-str failing)))))

(deftest one-repository-is-only-listed
  (let [root (.toFile (java.nio.file.Files/createTempDirectory
                       "wm-live-labels" (make-array java.nio.file.attribute.FileAttribute 0)))
        path (fn [repo & names] (str (apply io/file root repo "holes" names)))]
    (try
      (doseq [repo ["ours" "mfuton-share" "mfuton-share-2"]]
        (.mkdirs (io/file root repo ".git"))
        (io/make-parents (path repo "M-a.md"))
        (spit (path repo (str "M-" repo ".md")) "Status: DRAFT")
        (spit (path repo (str "M-" repo "-good.md")) "Status: OPEN"))
      (is (= {:listed [(path "mfuton-share" "M-mfuton-share.md")]
              :failing [(path "mfuton-share-2" "M-mfuton-share-2.md") (path "ours" "M-ours.md")]}
             (unlabelled (str root))))
      (finally
        (doseq [file (reverse (file-seq root))] (io/delete-file file))))))
