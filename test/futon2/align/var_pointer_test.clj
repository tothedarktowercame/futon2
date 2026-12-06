(ns futon2.align.var-pointer-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.align.var-pointer :as pointer])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(defn- fixture-root [source]
  (let [root (.toFile (Files/createTempDirectory "var-pointer" (make-array FileAttribute 0)))
        file (java.io.File. root "src/example/core.clj")]
    (.mkdirs (.getParentFile file))
    (spit file source)
    (.getPath root)))

(defn- resolve* [root var expected]
  (pointer/resolve-var {:repo-root root :ns "example.core" :var var :unit-sha256 expected}))

(deftest statuses-and-movement
  (let [unit "(defn target [x]\n  (+ x 1))"
        root (fixture-root (str "(ns example.core)\n\n" unit "\n"))
        first-result (resolve* root "target" nil)
        hash (:unit-sha256 first-result)]
    (is (= :ok (:status first-result)))
    (is (= 3 (:line first-result)))
    (is (= 4 (:end-line first-result)) "extent is the definition form only")
    (spit (java.io.File. root "src/example/core.clj") (str "(ns example.core)\n\n\n\n" unit "\n"))
    (let [moved (resolve* root "target" hash)]
      (is (= :ok (:status moved)))
      (is (= 5 (:line moved)))
      (is (= 6 (:end-line moved)))
      (is (= (:status first-result) (:status moved))))
    (spit (java.io.File. root "src/example/core.clj")
          "(ns example.core)\n(defn target [x]\n  (+ x 2))\n")
    (is (= :changed (:status (resolve* root "target" hash))))
    (let [missing (resolve* root "renamed" nil)]
      (is (= :missing (:status missing)))
      (is (nil? (:line missing)))
      (is (nil? (:end-line missing))))
    (spit (java.io.File. root "src/example/core.clj")
          (str "(ns example.core)\n" unit "\n" unit "\n"))
    (is (= :ambiguous (:status (resolve* root "target" nil))))))

(deftest normalization-and-supported-forms
  (let [plain (fixture-root "(ns example.core)\n(defonce target 1)\n")
        hash (:unit-sha256 (resolve* plain "target" nil))
        trailing (fixture-root "(ns example.core)\n(defonce target 1)   \n")
        changed (fixture-root "(ns example.core)\n(defonce target 2)\n")
        method (fixture-root "(ns example.core)\n(defmulti target identity)\n(defmethod target :x [_] 1)\n")]
    (is (= :ok (:status (resolve* trailing "target" hash))))
    (is (= :changed (:status (resolve* changed "target" hash))))
    (is (= :ok (:status (resolve* method "target" nil))) "defmethod is ignored")))

(deftest missing-namespace
  (is (= :missing (:status (resolve* (fixture-root "(ns example.core)\n") "none" nil))))
  (is (= :missing (:status (pointer/resolve-var {:repo-root (fixture-root "")
                                                 :ns "absent.ns" :var "x"})))))

(deftest character-literals-discards-and-aliased-keywords
  ;; claude-27 review: a hand-written delimiter scanner lost its place after a
  ;; character literal, so every later var read as :missing (on the real
  ;; runner file, `dispatch!`). Read with tools.reader instead.
  (let [root (fixture-root (str "(ns example.core)\n"
                                "(def open-paren \\()\n"
                                "(def quote-char \\\")\n"
                                "(def semi \\;)\n"
                                "#_(defn target [] :discarded)\n"
                                "(defn target [x]\n  (str x \\) \"a;b\" #\"\\(re\\)\" ::other/kw))\n"
                                "(def after 1)\n"))]
    (is (= [:ok :ok :ok :ok :ok]
           (mapv #(:status (resolve* root % nil))
                 ["open-paren" "quote-char" "semi" "target" "after"])))
    (is (= 6 (:line (resolve* root "target" nil))) "the discarded form is not a definition")))

(deftest unreadable-file-is-not-missing
  (let [root (fixture-root "(ns example.core)\n(defn target [x]\n  (+ x 1)\n")]
    (is (= :unreadable (:status (resolve* root "target" nil))))))
