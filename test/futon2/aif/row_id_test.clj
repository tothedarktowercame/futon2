(ns futon2.aif.row-id-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.row-id :as sut]))

(deftest the-id-survives-a-tick-and-a-move
  (let [open "- [ ] Composition map complete and reviewed (§1.1)."
        ticked "  - [x]  Composition map complete   and reviewed (§1.1)."]
    (is (= "Composition map complete and reviewed (§1.1)." (sut/normal-text open)))
    (is (= (sut/row-id "M-a" open) (sut/row-id "M-a" ticked)))
    (is (re-matches #"M-a#[0-9a-f]{12}" (sut/row-id "M-a" open)))))

(deftest another-mission-or-another-row-is-another-id
  (is (not= (sut/row-id "M-a" "- [ ] one") (sut/row-id "M-b" "- [ ] one")))
  (is (not= (sut/row-id "M-a" "- [ ] one") (sut/row-id "M-a" "- [ ] two")))
  ;; a checkbox inside the text is part of the text
  (is (not= (sut/row-id "M-a" "- [ ] tick [x] here") (sut/row-id "M-a" "- [ ] tick here"))))

(deftest a-cascade-id-is-a-hash-of-its-sorted-row-ids
  (let [id (sut/cascade-id "M-a" ["M-a#bbb" "M-a#aaa"])]
    (is (re-matches #"M-a#c-[0-9a-f]{12}" id))
    (is (= id (sut/cascade-id "M-a" ["M-a#aaa" "M-a#bbb"])))
    (is (not= id (sut/cascade-id "M-a" ["M-a#aaa" "M-a#ccc"])))
    (is (not= "M-a#aaa" (sut/cascade-id "M-a" ["M-a#aaa"])))))

(deftest a-cascade-id-without-row-ids-is-refused
  (doseq [bad [[] nil ["M-a#aaa" nil] ["M-a#aaa" 3]]]
    (let [data (try (sut/cascade-id "M-a" bad) nil
                    (catch clojure.lang.ExceptionInfo e (ex-data e)))]
      (is (= :cascade-row-id-absent (:kind data)) (pr-str bad)))))
