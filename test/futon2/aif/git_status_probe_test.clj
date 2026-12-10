(ns futon2.aif.git-status-probe-test
  "Rehearsal defect D6 (c8-first-clicks-rehearsal-report.md): the
  under-edit probe runs git status in every canonical checkout; it must not
  take optional locks (.git/index.lock) while other agents commit."
  (:require [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.outer-observation :as observation]))

(deftest status-command-takes-no-optional-locks
  (let [cmd (observation/git-status-command "/some/root")
        flag (.indexOf ^java.util.List cmd "--no-optional-locks")]
    (is (= "git" (first cmd)))
    (is (<= 0 flag) (pr-str cmd))
    (testing "it is a git option, so it precedes the status subcommand"
      (is (< flag (.indexOf ^java.util.List cmd "status")) (pr-str cmd)))
    (is (= ["--porcelain=v1" "-z" "--untracked-files=no"]
           (subvec cmd (inc (.indexOf ^java.util.List cmd "status")))))))

(deftest status-command-still-finds-a-tracked-edit
  ;; A wrongly placed flag makes git exit 129, which targets-under-edit reads
  ;; as "nothing under edit"; run the real command on a scratch repository.
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory
                      "c8-d6-repo" (make-array java.nio.file.attribute.FileAttribute 0)))
        f (io/file dir "tracked.txt")
        git (fn [& args] (apply shell/sh "git" "-C" (str dir) args))]
    (git "init" "-q")
    (spit f "one\n")
    (git "add" "tracked.txt")
    (git "-c" "user.name=t" "-c" "user.email=t@t" "-c" "core.hooksPath=/dev/null"
         "commit" "-q" "-m" "x")
    (spit f "two\n")
    (let [{:keys [exit]} (apply shell/sh (observation/git-status-command (str dir)))]
      (is (zero? exit)))
    (is (= #{"T-edited"}
           (#'observation/targets-under-edit
            {"T-edited" {:source {:path (str f)}}})))))
