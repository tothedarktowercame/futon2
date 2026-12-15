(ns futon2.aif.kinds.qualified-finalize-test
  (:require [clojure.test :refer [deftest is]]
            [wm-qualified-finalize :as finalize])
  (:import [java.nio.file Files]))

(defn temp-dir [] (.toFile (Files/createTempDirectory "wm-qualified" (make-array java.nio.file.attribute.FileAttribute 0))))

(deftest identities-come-from-the-retained-transcript
  (is (= {:run/id "2026-12-15-run" :click/id "wm-click-123"}
         (finalize/identities
          "firing click, run-id 2026-12-15-run\ntracking our click: wm-click-123\n"
          "fallback"))))

(deftest missing-admission-is-explicit-not-empty
  (is (= {:run/id "not-admitted-session-1" :click/id "not-admitted-session-1"}
         (finalize/identities "preflight failed before POST" "session-1"))))

(deftest artifact-references-are-content-addressed
  (let [dir (temp-dir)
        path (java.io.File. dir "artifact.edn")]
    (spit path "{:a 1}\n")
    (let [r (finalize/evidence-ref path)]
      (is (= (.getCanonicalPath path) (:path r)))
      (is (= 64 (count (:sha256 r)))))))

(deftest lake-command-does-not-depend-on-emacs-path
  (is (= "/home/joe/.elan/bin/lake" (finalize/lake-command nil)))
  (is (= "/opt/elan/bin/lake" (finalize/lake-command "/opt/elan/bin/lake"))))

(deftest artifact-discovery-does-not-confuse-selection-sidecars
  (let [root (temp-dir)
        evidence-dir (temp-dir)
        runs (java.io.File. root "data/wm-runs")
        click "wm-click-sidecars"
        record (java.io.File. runs (str "selection-record-2026-12-15-" click ".edn"))
        completion (java.io.File. (str (.getPath record) ".completion.edn"))
        verdict (java.io.File. (str (.getPath record) ".requirements.edn"))]
    (.mkdirs runs)
    (spit record "{:schema :selection}\n")
    (spit completion "{:schema :completion}\n")
    (spit verdict "{:schema :verdict}\n")
    (let [found (finalize/locate-artifacts!
                 root evidence-dir {:run/id "run-sidecars" :click/id click})]
      (is (= (.getCanonicalPath record) (get-in found [:record :path])))
      (is (= (.getCanonicalPath verdict) (get-in found [:verdict :path]))))))
