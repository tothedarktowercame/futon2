(ns futon2.aif.want-mission-inputs-test
  "PC-R2' b0-2: the selected mission's inputs to after-selection come from
   named sources, and each missing source is a typed refusal. The mission text
   is read by the real mission-hole-wants/read-current-mission from a git
   HEAD, here a throwaway repository."
  (:require [clojure.java.io :as io]
            [clojure.java.shell :as sh]
            [clojure.test :refer [deftest is]]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.want-execution :as want-execution]))

(def mission-text "# M-test\n\n- [ ] the want\n")

(defn- repo!
  "A code root holding repo `futon-x` whose HEAD has holes/missions/M-test.md."
  []
  (let [root (.toFile (java.nio.file.Files/createTempDirectory
                       "want-inputs" (make-array java.nio.file.attribute.FileAttribute 0)))
        repo (io/file root "futon-x")
        f (io/file repo "holes/missions/M-test.md")]
    (io/make-parents f)
    (spit f mission-text)
    (doseq [args [["init" "-q"] ["add" "."]
                  ["-c" "user.name=t" "-c" "user.email=t@t" "commit" "-q" "-m" "m"]]]
      (apply sh/sh "git" "-C" (str repo) args))
    {:root (str root) :path (str f)}))

(defn- selection [source]
  {:id "outer-selection/x"
   :selection {:selected {:target "M-test"}}
   :selected-source source})

(defn- refusal [opts sel]
  (try (runner/want-mission-inputs opts sel) nil
       (catch clojure.lang.ExceptionInfo e (:failure-kind (ex-data e)))))

(deftest inputs-come-from-the-selected-registry-file-and-library
  (let [{:keys [root path]} (repo!)
        got (runner/want-mission-inputs
             {:code-root root :pattern-library-root root
              :library-commit-fn (fn [lib] (when (= root lib) "abc123"))}
             (selection {:path path :sha256 (identity/sha256 mission-text)}))]
    (is (= "M-test" (:mission-id got)))
    (is (= mission-text (:mission-text got)))
    (is (= path (:source-path got)))
    (is (= root (:library-root got)))
    (is (= "abc123" (:library-commit got)))
    (is (string? (:target-reading-root got)))
    (is (.isAbsolute (io/file (:target-reading-root got))))))

(deftest text-that-is-not-the-selected-text-is-refused
  (let [{:keys [root path]} (repo!)]
    (is (= :want-execution/mission-text-changed-since-selection
           (refusal {:code-root root :library-commit-fn (constantly "c")}
                    (selection {:path path :sha256 (identity/sha256 "other text")}))))))

(deftest an-unreadable-mission-is-refused
  (let [{:keys [root]} (repo!)]
    (is (= :want-execution/mission-text-unavailable
           (refusal {:code-root root :library-commit-fn (constantly "c")}
                    (selection {:path (str root "/futon-x/holes/missions/M-none.md")
                                :sha256 "x"}))))))

(deftest a-selection-without-its-source-is-refused
  (is (= :want-execution/selected-source-absent
         (refusal {} (selection nil)))))

(deftest a-selection-without-a-target-is-refused
  (is (= :want-execution/selected-target-absent
         (refusal {} {:id "x" :selected-source {:path "p" :sha256 "s"}}))))

(deftest a-library-with-no-commit-is-refused
  (let [{:keys [root path]} (repo!)]
    (is (= :want-execution/library-commit-unavailable
           (refusal {:code-root root :pattern-library-root "/nonexistent-library"}
                    (selection {:path path :sha256 (identity/sha256 mission-text)}))))))

(deftest after-selection-refuses-a-missing-mission-text
  (is (= :mission-text-missing
         (get-in (want-execution/after-selection {:run-id "r"} {:run-id "r"})
                 [:refusal :kind]))))
