#!/usr/bin/env bb

(ns wm-demo-sheet-test
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.test :refer [deftest is run-tests]]))

(def repo-root (str (fs/canonicalize (fs/path (fs/parent *file*) "../.."))))
(def script (str (fs/path repo-root "scripts/wm_demo_sheet.bb")))
(def fixtures (str (fs/path repo-root "test/fixtures/wm-demo-sheet")))

(defn run-sheet [item-id out]
  (let [p (process/process {:out :string :err :string}
                           "bb" script item-id "--items-root" fixtures "--out" (str out))]
    @p))

(defn packet [out]
  (edn/read-string (slurp (str (fs/path out "demo-sheet.edn")))))

(deftest command-and-reading
  (let [out (fs/create-temp-dir {:prefix "wm-demo-cd-"})
        result (run-sheet "command-with-cd" out)
        data (packet out)]
    (is (zero? (:exit result)))
    (is (= :command (get-in data [:steps 0 :kind])))
    (is (= "/abs/path" (get-in data [:steps 0 :where])))
    (is (= "- [ ] The demo works." (get-in data [:reading 0 :decl])))))

(deftest relative-command-and-first-arrow
  (let [out (fs/create-temp-dir {:prefix "wm-demo-relative-"})
        result (run-sheet "relative-command" out)
        data (packet out)
        text (slurp (str (fs/path out "demo-sheet.txt")))]
    (is (zero? (:exit result)))
    (is (= :command (get-in data [:steps 0 :kind])))
    (is (= {:absent :step-names-no-directory} (get-in data [:steps 0 :where])))
    (is (= "first -> second" (get-in data [:steps 0 :expect])))
    (is (str/includes? text "the step does not say where to run this"))
    (is (= {:absent :click-id-not-recorded} (:click-id data)))
    (is (= {:absent :run-id-not-recorded} (:run-id data)))))

(deftest placeholders-and-ellipsis-are-prose
  (let [out (fs/create-temp-dir {:prefix "wm-demo-prose-"})
        result (run-sheet "prose-steps" out)
        data (packet out)]
    (is (zero? (:exit result)))
    (is (= [:prose :prose] (mapv :kind (:steps data))))))

(deftest missing-card-writes-nothing
  (let [parent (fs/create-temp-dir {:prefix "wm-demo-no-card-"})
        out (fs/path parent "output")
        result (run-sheet "no-card" out)]
    (is (not (zero? (:exit result))))
    (is (str/includes? (:err result) "no-card: no feature card"))
    (is (not (fs/exists? out)))))


;; Review of 4dadd7409 (claude-27): a sentence is not a command, an absolute
;; path argument is not the directory to run in, and a card with no steps says so.
(deftest review-cases
  (let [out (fs/create-temp-dir {:prefix "wm-demo-review-"})
        result (run-sheet "review-cases" out)
        data (packet out)]
    (is (zero? (:exit result)))
    (is (= :prose (get-in data [:steps 0 :kind])))
    (is (= {:absent :step-names-no-expectation} (get-in data [:steps 0 :expect])))
    (is (= :command (get-in data [:steps 1 :kind])))
    (is (= {:absent :step-names-no-directory} (get-in data [:steps 1 :where])))
    (is (= :prose (get-in data [:steps 2 :kind])))))

(deftest card-with-no-steps
  (let [out (fs/create-temp-dir {:prefix "wm-demo-empty-"})
        result (run-sheet "no-steps" out)]
    (is (zero? (:exit result)))
    (is (str/includes? (slurp (str (fs/path out "demo-sheet.txt")))
                       "The card lists no steps"))))

(let [{:keys [fail error]} (run-tests 'wm-demo-sheet-test)]
  (System/exit (if (zero? (+ fail error)) 0 1)))
