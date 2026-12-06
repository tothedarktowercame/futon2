(ns futon2.align.tex-paragraph-pointer-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.align.tex-paragraph-pointer :as pointer])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(defn- fixture [text]
  (let [root (.toFile (Files/createTempDirectory "tex-paragraph" (make-array FileAttribute 0)))]
    (spit (java.io.File. root "catalog.tex") text)
    (.getPath root)))

(defn- resolve* [root title expected]
  (pointer/resolve-paragraph {:repo-root root :file "catalog.tex" :title title
                              :unit-sha256 expected}))

(deftest statuses-movement-and-change
  (let [paragraph "\\paragraph{Target (R1).} Body.\nMore body.\n"
        root (fixture (str paragraph "\\section{After}\n"))
        initial (resolve* root "Target" nil)
        hash (:unit-sha256 initial)]
    (is (= :ok (:status initial)))
    (is (= 1 (:line initial)))
    (is (= 2 (:end-line initial)))
    (is (= paragraph (:text initial)))
    (spit (java.io.File. root "catalog.tex") (str "preface\n\n" paragraph "\\section{After}\n"))
    (is (= {:status :ok :line 3 :end-line 4 :text paragraph}
           (select-keys (resolve* root "Target" hash)
                        [:status :line :end-line :text])))
    (spit (java.io.File. root "catalog.tex")
          "\\paragraph{Target (R1).} Changed body.\n\\section{After}\n")
    (is (= :changed (:status (resolve* root "Target" hash))))
    (is (= :missing (:status (resolve* root "Absent" nil))))
    (spit (java.io.File. root "catalog.tex") (str paragraph paragraph))
    (is (= :ambiguous (:status (resolve* root "Target" nil))))))

(deftest only-real-exact-titled-paragraphs-match
  (let [table (fixture "Target & R1 \\\\\nSome prose about Target.\n")
        prefix (fixture "\\paragraph{Belief State as Operational Hypotheses (R1).} Body\n")
        decorated (fixture (str "\\hypertarget{pat-r10}{}"
                                "\\paragraph{Scheduled Observer Entrypoint (R10, {the {No-Op}} Trap).\\apparatusmark{}} Body\n"))]
    (is (= :missing (:status (resolve* table "Target" nil))))
    (is (= :missing (:status (resolve* prefix "Belief State" nil))))
    (let [result (resolve* decorated "Scheduled Observer Entrypoint" nil)]
      (is (= :ok (:status result)))
      (is (= 1 (:line result))))))

(deftest missing-file
  (is (= {:status :missing :reason :no-file}
         (select-keys (pointer/resolve-paragraph {:repo-root (fixture "")
                                                  :file "none.tex" :title "Target"})
                      [:status :reason]))))

(deftest commented-out-heading-is-not-a-heading
  (let [live "\\paragraph{Target (R1).} Body.\n"
        both (fixture (str "% \\paragraph{Target (R1).} old draft\n" live))
        only (fixture "text % \\paragraph{Gone (R2).} removed\n")
        escaped (fixture "50\\% done \\paragraph{Kept (R3).} Body.\n")]
    (is (= {:status :ok :line 2} (select-keys (resolve* both "Target" nil) [:status :line])))
    (is (= {:status :missing :reason :no-heading}
           (select-keys (resolve* only "Gone" nil) [:status :reason])))
    (is (= :ok (:status (resolve* escaped "Kept" nil))))))
