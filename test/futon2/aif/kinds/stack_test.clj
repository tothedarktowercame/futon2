(ns futon2.aif.kinds.stack-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.kinds.stack :as stack]))

(def base
  {:schema/id :wm/kinds-stack-certificate-v1
   :tolerance 1.0e-12
   :linked-kind 0
   :link-table [[1 0] [0 1]]
   :previous-lower-after {:counts "lower-counts-a" :rate "lower-rate-a"}
   :lower {:valid? true :run-pin "lower-run-2" :stopped-estimate [1/4 3/4]
           :before-state {:counts "lower-counts-a" :rate "lower-rate-a"}
           :after-state {:counts "lower-counts-b" :rate "lower-rate-b"}}
   :upper {:valid? true :lower-run-pin "lower-run-2"
           :kind-vectors [[1/4 3/4] [0 1]]
           :outside-observations [nil [0 1]]}})

(def good (stack/seal base))

(deftest two-level-coupling-is-certified
  (let [checked (stack/check good)]
    (is (:valid? checked) (pr-str checked))
    (is (= [0.25 0.75] (:projected checked)))
    (is (every? true? (vals (:clauses checked))))))

(deftest two-valid-sides-do-not-substitute-for-a-valid-coupling
  (doseq [[label changed clause]
          [[:unrelated-estimate (assoc-in base [:upper :kind-vectors 0] [1 0]) :linked-vector]
           [:bad-lower (assoc-in base [:lower :valid?] false) :lower-valid]
           [:wrong-pin (assoc-in base [:upper :lower-run-pin] "other") :lower-pin]
           [:wrong-link (assoc base :link-table [[0 1] [1 0]]) :linked-vector]
           [:broken-carry (assoc base :previous-lower-after {:counts "other"}) :lower-carry]
           [:outside-copy (assoc-in base [:upper :kind-vectors 1] [1 0]) :outside-vectors]]]
    (testing label
      (let [checked (stack/check (stack/seal changed))]
        (is (false? (:valid? checked)))
        (is (false? (get-in checked [:clauses clause])))))))

(deftest tampered-certificate-is-refused
  (is (false? (get-in (stack/check (assoc-in good [:lower :run-pin] "tampered"))
                      [:clauses :certificate-pin]))))
