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
    (spit (java.io.File. root "src/example/core.clj") (str "(ns example.core)\n\n\n\n" unit "\n"))
    (let [moved (resolve* root "target" hash)]
      (is (= :ok (:status moved)))
      (is (= 5 (:line moved))))
    (spit (java.io.File. root "src/example/core.clj")
          "(ns example.core)\n(defn target [x]\n  (+ x 2))\n")
    (is (= :changed (:status (resolve* root "target" hash))))
    (is (= :missing (:status (resolve* root "renamed" nil))))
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
