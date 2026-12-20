(ns futon2.aif.preclick-author-reach-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-select :as outer-select])
  (:import [java.time Instant]))

(def selection
  {:cascade-id "c"
   :cascade-digest "d"
   :chosen-class :implement
   :selection {:selected {:target "M-ready"}}})

(deftest preview-and-click-share-the-real-selector-var
  (let [seen (atom nil)]
    (with-redefs [outer-select/select
                  (fn [makeup state observation]
                    (reset! seen [makeup state observation])
                    selection)]
      (is (= selection
             (runtime/select-outer-action {:m 1} {:s 2} {:o 3})))
      (is (= [{:m 1} {:s 2} {:o 3}] @seen)))))

(deftest preview-divergence-refuses-before-recruitment
  (let [good {:schema :wm/preclick-author-reach-preview-v2
              :status :ready
              :target "M-ready"
              :selected-action-digest
              (outer-select/enactment-selection-sha selection)
              :expires-at (str (.plusSeconds (Instant/now) 120))}]
    (is (= good (runner/validate-author-reach-preview! good selection)))
    (testing "a stale action digest is a typed refusal"
      (let [failure (try
                      (runner/validate-author-reach-preview!
                       (assoc good :selected-action-digest "wrong") selection)
                      nil
                      (catch clojure.lang.ExceptionInfo e e))]
        (is (some? failure))
        (is (= :want-execution/preclick-author-reach-diverged
               (:failure-kind (ex-data failure))))))))
