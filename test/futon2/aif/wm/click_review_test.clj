(ns futon2.aif.wm.click-review-test
  (:require [clojure.java.io :as io]
            [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.click-entry :as entry]
            [futon2.aif.wm.click-review :as review]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.saved-store-test :as disk]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as example])
  (:import [java.nio.file Files]))

(def yes {:verdict :accepted :words "Use this."})
(def no {:verdict :rejected :words "The check is incomplete."})
(def changed {:verdict :accepted :words "The missing check is now here."})

(defn- decision! [root click decision]
  (let [dir (io/file (str root) click)]
    (.mkdirs dir)
    (spit (io/file dir "decision.edn") (pr-str decision) :encoding "UTF-8")
    dir))

(defn- work! [root click mission]
  (decision! root click {:kind :work :row {:id mission} :patterns []}))

(defn- snapshot [root]
  (into {} (for [file (file-seq (io/file (str root)))]
             [file (when (.isFile file) (vec (Files/readAllBytes (.toPath file))))])))

(deftest two-clicks
  ;; BriefingAnswer.Example.twoClicks and replaced.
  (#'disk/with-directory
   (fn [root]
     (let [one (work! root "one" "a")
           two (work! root "two" "b")
           first-answer (assoc yes :click "one" :candidate "a")
           second-answer (assoc changed :click "two" :candidate "b")]
       (is (= {:status :written :review first-answer} (review/write! root "one" yes)))
       (is (= :written (:status (review/write! root "two" no))))
       (is (= (assoc no :click "two" :candidate "b") (review/read-review two)))
       (is (= {:status :written :review second-answer} (review/write! root "two" changed)))
       (is (= first-answer (review/read-review one)))
       (is (= second-answer (review/read-review two)))
       (is (= #{"decision.edn" "review.edn"} (set (.list two))))
       (is (= second-answer (edn/read-string (slurp (io/file two "review.edn")))))))))

(deftest same-mission
  ;; BriefingAnswer.Example.sameMission.
  (#'disk/with-directory
   (fn [root]
     (let [one (work! root "one" "a")
           two (work! root "two" "a")]
       (review/write! root "one" yes)
       (review/write! root "two" no)
       (is (= (assoc yes :click "one" :candidate "a") (review/read-review one)))
       (is (= (assoc no :click "two" :candidate "a") (review/read-review two)))
       (let [empty-words {:verdict :accepted :words ""}]
         (review/write! root "two" empty-words)
         (is (= (assoc empty-words :click "two" :candidate "a") (review/read-review two))))))))

(deftest unknown-click
  (#'disk/with-directory
   (fn [parent]
     (let [root (io/file (str parent) "clicks")]
       (work! parent "x" "a")
       (work! root "one" "a")
       (decision! root "old" {:kind :work :row {:id "a"}})
       (decision! root "empty" {:kind :no-mission})
       (decision! root "unnamed" {:kind :work :patterns []})
       (work! root "nested/two" "b")
       (let [before (snapshot parent)]
         (doseq [id ["missing" "empty" "old" "unnamed" "../x" "nested/two" "one\\x"
                     "." ".." "" nil (str (io/file root "one"))]]
           (is (= {:refusal :unknown-click :click id} (review/write! root id yes))))
         (is (= before (snapshot parent))))))))

(deftest absent-answer
  (#'disk/with-directory
   (fn [root]
     (let [one (work! root "one" "a")]
       (is (nil? (review/read-review one)))
       (doseq [id ["one" "missing"]]
         (let [before (snapshot root)]
           (is (= {:status :unchanged} (review/write! root id nil)))
           (is (= before (snapshot root)))))
       (review/write! root "one" yes)
       (let [before (snapshot root)]
         (is (= {:status :unchanged} (review/write! root "one" nil)))
         (is (= before (snapshot root))))))))

(deftest answer-and-read-back
  (#'disk/with-directory
   (fn [root]
     (let [one (work! root "one" "a")]
       (doseq [bad [{:verdict :maybe :words "x"} (dissoc yes :words)
                    (assoc yes :words nil) (assoc yes :candidate "b")]]
         (is (= {:refusal :invalid-answer} (review/write! root "one" bad))))
       (is (nil? (review/read-review one)))
       (with-redefs [entry/replace-text! (fn [_ _] nil)]
         (is (= {:refusal :review-read-back} (review/write! root "one" yes))))
       (let [a (assoc yes :words "字\n“Use this.”")]
         (binding [*print-length* 1 *print-level* 1 *print-readably* false]
           (is (= :written (:status (review/write! root "one" a)))))
         (is (= (assoc a :candidate "a" :click "one") (review/read-review one))))))))

(deftest mismatched-or-unreadable
  (#'disk/with-directory
   (fn [root]
     (let [one (work! root "one" "a")
           file (io/file one "review.edn")
           value (assoc yes :click "one" :candidate "a")]
       (doseq [[text reason] [[(pr-str (assoc value :click "two")) :wrong-click]
                              [(pr-str (assoc value :candidate "b")) :wrong-candidate]
                              [(pr-str (assoc value :extra 1)) :invalid-review]
                              [(pr-str (assoc value :verdict :other)) :invalid-review]
                              ["{broken" :unreadable-review]
                              [(str (pr-str value) " {}") :unreadable-review]]]
         (spit file text :encoding "UTF-8")
         (is (= {:refusal reason} (review/read-review one))))))))

(defn- choice [root]
  (let [saved (:saved (entry/read-saves (str root)))
        input (assoc example/input :saved saved)]
    {:saved saved :layer-one (run/run (:raw (whole/ready input)))
     :decision (whole/decide input)}))

(deftest unchanged
  ;; BriefingAnswer.unchanged. The two saves are read afresh around the write.
  (#'disk/with-directory
   (fn [root]
     (let [clicks (io/file (str root) "clicks")
           saved (io/file (str root) "saved")
           one (work! clicks "one" "a")
           two (work! clicks "two" "b")
           open-b (assoc-in example/fresh [:mission :entry :id] "b")]
       (.mkdirs saved)
       (spit (io/file saved "a.edn") (store/encode "a" example/filled []))
       (spit (io/file saved "b.edn") (store/encode "b" open-b []))
       (spit (io/file one "ending.edn") "{:kind :delivered}")
       (spit (io/file two "ending.edn") "{:kind :returned}")
       (review/write! clicks "one" yes)
       (let [before (snapshot root)
             previous (choice root)]
         (is (= #{"a" "b"} (set (keys (:saved previous)))))
         (is (= :finished (get-in previous [:layer-one :stage])))
         (is (= :written (:status (review/write! clicks "two" no))))
         (is (= before (dissoc (snapshot root) (io/file two "review.edn"))))
         (is (= previous (choice root))))))))
