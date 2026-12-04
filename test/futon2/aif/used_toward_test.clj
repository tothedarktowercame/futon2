(ns futon2.aif.used-toward-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.used-toward :as sut])
  (:import (java.nio.file Files)
           (java.nio.file.attribute FileAttribute)))

(defn- application
  [row pattern outcome at]
  {:schema :wm/pattern-application-v1
   :mission "M-test" :row-id row :pattern pattern
   :manifest-sha "manifest" :outcome outcome
   :witness (str "witness-" pattern) :at at})

(defn- closure
  [row commit at]
  {:schema :wm/row-closure-observation-v1
   :mission "M-test" :row-id row :commit commit :at at})

(def early "2026-12-04T00:00:00Z")
(def late "2026-12-04T02:00:00Z")

(deftest qualifying-links
  (let [closed (closure "row-a" "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa" late)
        applied (application "row-a" "pattern/a" :applied early)
        adapted (application "row-a" "pattern/b" :adapted "2026-12-04T01:00:00+01:00")
        result (sut/join [applied adapted] [closed])]
    (is (= 2 (count (:links result))) "two patterns on one row make two links")
    (is (= #{:applied :adapted} (set (map :outcome (:links result)))))
    (is (= #{{:pattern "pattern/a" :links [(first (:links result))]}
             {:pattern "pattern/b" :links [(second (:links result))]}}
           (set (sut/promotable result))))
    (is (= ["pattern/a" "pattern/b"] (mapv :pattern (sut/promotable result))))))

(deftest exclusions-and-row-identity
  (testing "outcomes and chronology are explicit exclusions"
    (let [closed (closure "row-a" "a" late)
          records [(application "row-a" "rejected" :rejected early)
                   (application "row-a" "obvious" :obvious early)
                   (application "row-a" "late" :applied "2026-12-04T03:00:00Z")]
          result (sut/join records [closed])]
      (is (= [:outcome :outcome :after-closure] (mapv :why (:not-counted result))))
      (is (= [closed] (:closures-without-application result)))))
  (testing "another row in the same mission does not match"
    (let [app (application "row-b" "pattern/a" :applied early)
          closed (closure "row-a" "a" late)
          result (sut/join [app] [closed])]
      (is (= [app] (:applications-without-closure result)))
      (is (= [closed] (:closures-without-application result))))))

(deftest unmatched-and-unreadable
  (let [orphan-app (application "row-app" "pattern/a" :applied early)
        orphan-closure (closure "row-closure" "a" late)
        bad-app (application "row-bad-app" "pattern/b" :applied "Tuesday")
        bad-closure (closure "row-bad-closure" "b" "eventually")
        result (sut/join [orphan-app bad-app] [orphan-closure bad-closure])]
    (is (= [orphan-app] (:applications-without-closure result)))
    (is (= [orphan-closure] (:closures-without-application result)))
    (is (= 2 (count (:not-counted result))))
    (is (every? #(= :at-unreadable (:why %)) (:not-counted result)))))

(deftest mixed-inputs-are-partitioned
  (let [linked-app (application "linked" "pattern/a" :applied early)
        outcome-app (application "linked" "pattern/no" :obvious early)
        late-app (application "linked" "pattern/late" :adapted "2026-12-05T00:00:00Z")
        orphan-app (application "orphan-app" "pattern/orphan" :applied early)
        linked-closure (closure "linked" "a" late)
        orphan-closure (closure "orphan-closure" "b" late)
        bad-closure (closure "bad" "c" "unreadable")
        applications [linked-app outcome-app late-app orphan-app]
        closures [linked-closure orphan-closure bad-closure]
        result (sut/join applications closures)
        linked-applications (set (map #(select-keys % [:row-id :pattern :outcome :at])
                                      (:links result)))
        linked-closures (set (map #(select-keys % [:row-id :commit :at])
                                  (for [link (:links result)]
                                    {:row-id (:row-id link)
                                     :commit (:closure-commit link)
                                     :at (:closure-at link)})))
        accounted-applications (+ (count linked-applications)
                                  (count (:applications-without-closure result))
                                  (count (filter :pattern (:not-counted result))))
        accounted-closures (+ (count linked-closures)
                              (count (:closures-without-application result))
                              (count (filter :commit (:not-counted result))))]
    (is (= (count applications) accounted-applications))
    (is (= (count closures) accounted-closures))))

(deftest closure-directory-reader
  (let [dir (.toFile (Files/createTempDirectory "used-toward-test-"
                                                 (make-array FileAttribute 0)))]
    (try
      (spit (io/file dir "row-closure-late.edn")
            (pr-str (closure "late" "b" "2026-12-04T02:00:00+01:00")))
      (spit (io/file dir "row-closure-early.edn")
            (pr-str (closure "early" "a" "2026-12-04T00:30:00Z")))
      (spit (io/file dir "not-a-closure.edn") "{:at \"no\"}")
      (is (= ["early" "late"]
             (mapv :row-id (sut/closure-observations dir))))
      (finally
        (doseq [file (reverse (file-seq dir))]
          (io/delete-file file true))))))

(deftest the-commit-date-decides-not-the-observation-date
  ;; a row closed on the 1st and observed on the 9th; an application on the 5th
  ;; came after the closure and must not link
  (let [application {:mission "M-a" :row-id "M-a#aaaaaaaaaaaa" :pattern "p/one"
                     :outcome :applied :witness "w" :at "2026-12-05T00:00:00Z"}
        closure {:mission "M-a" :row-id "M-a#aaaaaaaaaaaa" :commit (apply str (repeat 40 "a"))
                 :committed-at "2026-12-01T10:00:00+01:00" :at "2026-12-09T00:00:00Z"}
        late (sut/join [application] [closure])
        early (sut/join [(assoc application :at "2026-11-30T00:00:00Z")] [closure])]
    (is (empty? (:links late)))
    (is (= [:after-closure] (mapv :why (:not-counted late))))
    (is (= ["2026-12-01T10:00:00+01:00"] (mapv :closure-at (:links early))))))
