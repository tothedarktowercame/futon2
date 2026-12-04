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
