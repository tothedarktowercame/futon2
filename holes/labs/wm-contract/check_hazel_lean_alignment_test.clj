(ns check-hazel-lean-alignment-test
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [clojure.test :refer [deftest is run-tests testing]]))

(def contract-dir (fs/parent *file*))
(def checker (str (fs/path contract-dir "check_hazel_lean_alignment.clj")))
(load-file checker)

(def revision-available?
  (ns-resolve 'check-hazel-lean-alignment 'revision-available?))

(defn git! [repo & args]
  (let [{:keys [exit out err]} (apply shell/sh "git" "-C" (str repo) args)]
    (when-not (zero? exit)
      (throw (ex-info err {:command args :exit exit})))
    (str/trim out)))

(deftest real-crosswalk
  (let [crosswalk (str (fs/path contract-dir "hazel-lean-crosswalk-v1.edn"))
        {:keys [exit out err]} (shell/sh "bb" checker crosswalk)]
    (is (zero? exit) (str out err))
    (when (zero? exit)
      (let [report (edn/read-string out)]
        (is (true? (:revision-pins? report)))
        (is (true? (:valid? report)))))))

(deftest historical-branch-reachability
  (let [tmp (fs/create-temp-dir {:prefix "hazel-crosswalk-test-"})]
    (try
      (let [source (fs/create-dir (fs/path tmp "source"))
            clone (str (fs/path tmp "clone"))]
        (git! source "init" "--quiet" "--initial-branch=base")
        (git! source "config" "user.name" "Crosswalk Test")
        (git! source "config" "user.email" "crosswalk@example.invalid")
        (git! source "commit" "--quiet" "--allow-empty" "-m" "base")
        (git! tmp "clone" "--quiet" (str source) clone)
        (git! clone "config" "user.name" "Crosswalk Test")
        (git! clone "config" "user.email" "crosswalk@example.invalid")
        (let [head (git! clone "rev-parse" "HEAD")
              tree (git! clone "rev-parse" "HEAD^{tree}")
              pin (git! clone "commit-tree" tree "-p" head "-m" "historical pin")]
          (testing "an existing but unreferenced commit is rejected"
            (is (= "commit" (git! clone "cat-file" "-t" pin)))
            (is (false? (revision-available? clone pin))))
          (testing "the same commit is accepted once kept by a local branch, even off HEAD"
            (git! clone "branch" "keep" pin)
            (is (= head (git! clone "rev-parse" "HEAD")))
            (is (true? (revision-available? clone pin))))
          (testing "a remote-tracking branch is also sufficient"
            (git! clone "update-ref" "refs/remotes/origin/keep" pin)
            (git! clone "branch" "-D" "keep")
            (is (true? (revision-available? clone pin))))
          (testing "a nonexistent sha is rejected"
            (is (false? (revision-available? clone (apply str (repeat 40 "0"))))))))
      (finally
        (fs/delete-tree tmp)))))

(let [{:keys [fail error]} (run-tests)]
  (System/exit (if (zero? (+ fail error)) 0 1)))
