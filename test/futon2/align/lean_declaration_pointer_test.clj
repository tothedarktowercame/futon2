(ns futon2.align.lean-declaration-pointer-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.align.lean-declaration-pointer :as pointer])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(defn- root [text]
  (let [root (.toFile (Files/createTempDirectory "lean-declaration"
                                                 (make-array FileAttribute 0)))
        file (java.io.File. root "Demo.lean")]
    (spit file text)
    (.getPath root)))

(defn- write! [root text]
  (spit (java.io.File. root "Demo.lean") text))

(defn- resolve* [root declaration expected]
  (pointer/resolve-declaration {:repo-root root :module "Demo"
                                :declaration declaration :unit-sha256 expected}))

(deftest doc-comment-extents-and-independent-declarations
  (let [before "namespace Demo\n\n/-- Target docs. -/\ntheorem target : True := by\n  trivial\n\ndef other := 1\n\nend Demo\n"
        root (root before)
        target (resolve* root "target" nil)
        hash (:unit-sha256 target)]
    (is (= :ok (:status target)))
    (is (= "Demo.target" (:full-name target)))
    (is (= [3 5] ((juxt :line :end-line) target))
        "the attached doc comment is part of the unit")
    (is (not (.contains (:source (first (filter #(= "target" (:declaration %))
                                                (pointer/declarations before))))
                       "def other")))
    (write! root (str/replace before "def other := 1" "def other := 99"))
    (is (= :ok (:status (resolve* root "target" hash)))
        "editing another declaration does not stale the pointer")
    (write! root (str/replace before "trivial" "exact True.intro"))
    (is (= :changed (:status (resolve* root "target" hash))))
    (is (= :missing (:status (resolve* root "absent" nil))))))

(deftest definition-stops-before-the-next-definition
  (let [text "namespace Demo\n\ndef first := 1\ndef second := 2\n\nend Demo\n"
        declarations (pointer/declarations text)
        first-declaration (first (filter #(= "first" (:declaration %)) declarations))]
    (is (= [3 3] ((juxt :line :end-line) first-declaration)))
    (is (= "def first := 1" (:source first-declaration)))))

(deftest short-name-ambiguity-and-full-name-disambiguation
  (let [root (root (str "namespace A\n"
                        "def same := 1\n"
                        "end A\n\n"
                        "namespace B\n"
                        "def same := 2\n"
                        "end B\n"))
        ambiguous (resolve* root "same" nil)
        exact (resolve* root "A.same" nil)]
    (is (= :ambiguous (:status ambiguous)))
    (is (= #{"A.same" "B.same"} (set (map :full-name (:matches ambiguous)))))
    (is (= :ok (:status exact)))
    (is (= "A.same" (:full-name exact)))))

(deftest next-declarations-doc-comment-is-not-part-of-the-unit
  (let [text (str "namespace A\n\nnoncomputable section\n\n"
                  "/-- first -/\ndef one : Nat :=\n  1\n\n"
                  "/-- second's comment -/\nnoncomputable def two : Nat :=\n  2\n\n"
                  "open Nat\n\nprivate theorem three : True := trivial\n\n"
                  "end\n\ndef four : Nat := 4\n\nend A\n")
        by-name (into {} (map (juxt :declaration identity)) (pointer/declarations text))]
    (is (= "/-- first -/\ndef one : Nat :=\n  1" (:source (by-name "one"))))
    (is (= "/-- second's comment -/\nnoncomputable def two : Nat :=\n  2"
           (:source (by-name "two"))))
    (is (= "private theorem three : True := trivial" (:source (by-name "three"))))
    (do
      (is (= "A.four" (:full-name (by-name "four")))))))
