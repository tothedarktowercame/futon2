(ns futon2.aif.wm.qualified-build-state-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.qualified-build-state :as sut]))

(def claims
  [{:schema sut/claim-schema
    :build-state/id "established" :build-state/value 3
    :build-state/classification :established
    :build-state/basis {:status :present :source "checks.edn" :revision "abc123"}}
   {:schema sut/claim-schema
    :build-state/id "stale" :build-state/value 2
    :build-state/classification :stale
    :build-state/basis {:status :present :source "checks.edn" :revision "abc123"
                        :stale/by 2 :stale/unit :commits}}
   {:schema sut/claim-schema
    :build-state/id "unknown" :build-state/value 0
    :build-state/classification :declared-unestablishable
    :build-state/basis {:status :absent :source "lane record"
                        :reason :producer-not-implemented}}])

(def ledger {:schema sut/ledger-schema :occasion/id "run-1" :claims claims})

(deftest complete-qualified-ledger-renders-numbers-and-bases
  (is (= ledger (sut/validate-ledger ledger)))
  (let [text (sut/render ledger)]
    (is (.contains text "3 [established]"))
    (is (.contains text "2 [stale]"))
    (is (.contains text "stale by 2 commits"))
    (is (.contains text "0 [declared-unestablishable]"))
    (is (.contains text "absent because producer-not-implemented"))))

(deftest unestablishable-claim-without-absence-basis-is-refused
  ;; Exact bad case named by the guard: lack of evidence cannot become a
  ;; guessed success or an unexplained unknown.
  (let [bad (assoc (last claims) :build-state/basis {:status :absent})
        result (sut/validate-claim bad)]
    (is (= :unestablishable-missing-absence-basis (:kind result)))
    (is (= bad (:entry result)))))

(deftest all-three-assessment-dimensions-are-required
  (let [result (sut/validate-ledger (update ledger :claims pop))]
    (is (= :classification-incomplete (:kind result)))
    (is (= [:declared-unestablishable] (:missing result)))))
