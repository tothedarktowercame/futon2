(ns futon2.aif.want-mission-inputs-test
  "PC-R2' b0-2: the selected mission's inputs to after-selection come from
   named sources, and each missing source is a typed refusal. The mission text
   is read by the real mission-hole-wants/read-current-mission from a git
   HEAD, here a throwaway repository."
  (:require [clojure.java.io :as io]
            [clojure.java.shell :as sh]
            [clojure.set :as set]
            [clojure.string :as str]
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

(defn- refusal-data
  "The typed refusal's data. An operating condition (runner/
   want-operating-conditions) throws an :abstained ex-info carrying it
   under :want-refusal; every other refusal throws it directly."
  [d]
  (if (= :abstained (:outcome d))
    (set/rename-keys (:want-refusal d) {:kind :failure-kind})
    d))

(defn- refusal [opts sel]
  (try (runner/want-mission-inputs opts sel) nil
       (catch clojure.lang.ExceptionInfo e (:failure-kind (refusal-data (ex-data e))))))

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
    (is (= root (:code-root got)) "after-selection reads the want contract under the same root")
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

;; b0-2 review findings

(deftest an-uncommitted-mission-edit-is-named-as-such
  ;; the registry hashed the working tree; HEAD still has the old text
  (let [{:keys [root path]} (repo!)
        edited (str mission-text "- [ ] an uncommitted row\n")]
    (spit path edited)
    (is (= :want-execution/mission-file-uncommitted
           (refusal {:code-root root :library-commit-fn (constantly "c")}
                    (selection {:path path :sha256 (identity/sha256 edited)}))))))

(defn- want-refusal [opts sel]
  (try (runner/want-mission-inputs opts sel) nil
       (catch clojure.lang.ExceptionInfo e (:want-refusal (ex-data e)))))

(deftest both-mission-text-conditions-say-what-the-operator-does
  ;; claude-27, step-3 review: every operating condition carries
  ;; :operator-action, not only the dirty library
  (let [{:keys [root path]} (repo!)
        changed (want-refusal {:code-root root :library-commit-fn (constantly "c")}
                              (selection {:path path :sha256 (identity/sha256 "other text")}))]
    (is (= :want-execution/mission-text-changed-since-selection (:kind changed)))
    (is (str/includes? (:operator-action changed) "the next click selects again")))
  (let [{:keys [root path]} (repo!)
        edited (str mission-text "- [ ] an uncommitted row\n")
        _ (spit path edited)
        uncommitted (want-refusal {:code-root root :library-commit-fn (constantly "c")}
                                  (selection {:path path :sha256 (identity/sha256 edited)}))]
    (is (= :want-execution/mission-file-uncommitted (:kind uncommitted)))
    (is (str/includes? (:operator-action uncommitted) (str "Commit (or revert) the edit to " path)))))

(deftest a-library-with-uncommitted-changes-is-refused
  (let [{:keys [root path]} (repo!)
        lib (str root "/futon-x")]
    (spit (io/file lib "pattern.flexiarg") "uncommitted pattern\n")
    (let [d (try (runner/want-mission-inputs
                  {:code-root root :pattern-library-root lib}
                  (selection {:path path :sha256 (identity/sha256 mission-text)}))
                 nil
                 (catch clojure.lang.ExceptionInfo e (ex-data e)))]
      (is (= :abstained (:outcome d))
          "a dirty library is an operating condition: the click abstains")
      (is (not (contains? d :failure-kind)))
      (is (= :want-execution/library-tree-dirty (get-in d [:want-refusal :kind])))
      (is (= ["?? pattern.flexiarg"] (get-in d [:want-refusal :uncommitted])))
      (is (str/includes? (get-in d [:want-refusal :operator-action]) "Commit or revert")))))

(deftest a-clean-library-gives-its-head-commit
  (let [{:keys [root path]} (repo!)
        lib (str root "/futon-x")
        head (str/trim (:out (sh/sh "git" "-C" lib "rev-parse" "HEAD")))]
    (is (= head (:library-commit
                 (runner/want-mission-inputs
                  {:code-root root :pattern-library-root lib}
                  (selection {:path path :sha256 (identity/sha256 mission-text)})))))))
