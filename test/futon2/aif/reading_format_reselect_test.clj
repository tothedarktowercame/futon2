(ns futon2.aif.reading-format-reselect-test
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [clojure.java.io :as io]
            [futon2.data-paths :as data-paths]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.selected-target-reading :as reading]
            [futon2.aif.selected-target-reading-test :as existing]
            [futon2.aif.target-reading-registry :as registry]
            [futon2.test-support.runner-fixture :as fixture]
            [futon2.aif.hermetic-repair-fixture :as hermetic]))

(defn- with-committed-makeup
  "Since bb58b21b7 the makeup is read from the data root, which under
  -Dfuton2.data-root.test=true is a fresh empty directory, so load-makeup
  refuses :makeup-unavailable. Copy the committed makeup
  (data/wm-learning/outer-makeup.edn) to the test root's makeup path
  (claude-8's guard: never outside this JVM's fresh test root)."
  [f]
  (let [target (io/file outer-state/default-makeup-path)]
    (when-not (and data-paths/test-mode?
                   (.startsWith (.getCanonicalPath target)
                                (.getCanonicalPath (io/file data-paths/test-data-root))))
      (throw (ex-info "makeup fixture outside the test data root"
                      {:path (str target)})))
    (io/make-parents target)
    (io/copy (io/file "data/wm-learning/outer-makeup.edn") target)
    (try (f) (finally (.delete target)))))

(use-fixtures :once fixture/with-hermetic-traces hermetic/with-hermetic-stores
  with-committed-makeup)
(def raw (slurp (io/resource "fixtures/reading-format-reselect/response.txt")))
(def real-response {:state "done" :job-id "invoke-1793315962107-7916-14ee8762" :result raw})

(deftest retained-response-receives-one-format-correction-and-publishes
  (let [work (#'existing/temp-dir "reading-format-")
        source (io/file work "M-selected.md")
        _ (spit source "# M-selected\n\n## HEAD\nOPEN work.\n")
        excerpt (registry/excerpt-digest source)
        contacts (atom [])
        result (reading/repair!
                {:run-id "format" :author "wm-author" :request-root (str work)
                 :target-reading-root (str (io/file work "readings"))
                 :answer-fn (fn [request]
                              (swap! contacts conj request)
                              (if (= 1 (count @contacts)) real-response
                                  {:analysis (#'existing/analysis-for (:request request))}))}
                (#'existing/judgement "M-selected" (str source) excerpt))]
    (is (= 2 (count @contacts)))
    (is (= :published (:status result)))
    (is (re-find #"No JSON object was found" (reading/prompt (second @contacts))))
    (is (= 1 (get-in result [:format-correction :limit])))
    (is (re-find #"Unrecognized token 'Good'" (get-in @contacts [1 :format-correction :parser-error])))))
