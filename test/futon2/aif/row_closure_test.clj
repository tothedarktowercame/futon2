(ns futon2.aif.row-closure-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.row-closure :as sut]))

(defn- temp-dir []
  (.toFile (java.nio.file.Files/createTempDirectory
            "row-closure-test-"
            (make-array java.nio.file.attribute.FileAttribute 0))))

(defn- sh!
  [dir & args]
  (let [result (apply shell/sh (concat args [:dir (str dir)]))]
    (is (zero? (:exit result)) (:err result))
    result))

(deftest closure-transitions
  (testing "a tick is matched after moving ten lines"
    (let [padding (apply str (repeat 10 "new line\n"))
          result (sut/closures "title\n- [ ] ship the closure record\n"
                               (str padding "- [X] ship the closure record\n"))]
      (is (= [{:row-text "- [X] ship the closure record"
               :line-before 2 :line-after 11}]
             (:closures result)))
      (is (empty? (:ambiguous result)))))
  (testing "reworded, already ticked, unchanged open, and reopened rows do not close"
    (is (empty? (:closures (sut/closures "- [ ] old words\n" "- [x] new words\n"))))
    (is (empty? (:closures (sut/closures "" "- [x] newly added\n"))))
    (is (empty? (:closures (sut/closures "- [ ] still open\n" "- [ ] still open\n"))))
    (is (empty? (:closures (sut/closures "- [x] reopened\n" "- [ ] reopened\n")))))
  (testing "duplicate normalized text is ambiguous"
    (let [result (sut/closures "- [ ] same\n* [ ] same\n" "- [x] same\n")]
      (is (empty? (:closures result)))
      (is (= [{:normal-text "same" :lines-before [1 2] :lines-after [1]}]
             (:ambiguous result))))))

(deftest observation-contract
  (let [input {:mission "M-test" :row-text "- [x] done"
               :commit "0123456789abcdef0123456789abcdef01234567"
               :repo "/repo" :path "holes/M-test.md"
               :observed-by "seat-1" :at "2026-12-04T00:00:00Z"}
        result (sut/observation input)]
    (is (= :wm/row-closure-observation-v1 (:schema result)))
    (is (= "M-test#4841a481a6a6" (:row-id result)))
    (is (= input (select-keys result (keys input)))))
  (let [error (try (sut/observation {:commit "main"}) nil
                   (catch clojure.lang.ExceptionInfo e e))]
    (is (= :commit-not-a-sha (:refusal (ex-data error))))))

(deftest observe-commit-reads-history-without-checkout
  (let [repo (temp-dir)
        path "holes/M-test.md"
        file (io/file repo path)]
    (sh! repo "git" "init" "-q")
    (sh! repo "git" "config" "user.email" "test@example.invalid")
    (sh! repo "git" "config" "user.name" "Test")
    (.mkdirs (.getParentFile file))
    (spit file "# Acceptance\n- [ ] historical row\n")
    (sh! repo "git" "add" path)
    (sh! repo "git" "commit" "-qm" "open")
    (spit file "# Acceptance\nextra\n- [x] historical row\n")
    (sh! repo "git" "commit" "-qam" "close")
    (let [commit (str/trim (:out (sh! repo "git" "rev-parse" "HEAD")))
          result (sut/observe-commit repo path commit "M-test" "test" "now")]
      (is (= 1 (count result)))
      (is (= "- [x] historical row" (:row-text (first result))))
      (is (= commit (:commit (first result)))))
    (is (empty? (sut/observe-commit repo "holes/new.md"
                                    (str/trim (:out (sh! repo "git" "rev-parse" "HEAD")))
                                    "M-test" "test" "now")))))

(deftest record-is-first-writing-stands
  (let [dir (temp-dir)
        base {:schema :wm/row-closure-observation-v1 :mission "M" :at "first"}
        first-file (sut/record! dir base)
        second-file (sut/record! dir (assoc base :at "second"))]
    (is (= first-file second-file))
    (is (= base (edn/read-string (slurp first-file))))
    (is (= 1 (count (.listFiles dir))))))
