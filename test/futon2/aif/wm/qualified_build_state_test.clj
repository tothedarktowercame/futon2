(ns futon2.aif.wm.qualified-build-state-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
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

(def real-observation-path
  "holes/missions/M-run-produces-its-own-brief/run-build-observations.edn")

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

(deftest real-run-observations-produce-and-persist-the-qualified-ledger
  (let [output (java.io.File/createTempFile "qualified-build-state" ".edn")]
    (try
      (let [receipt (sut/produce-ledger! real-observation-path (.getPath output))
            produced (edn/read-string (slurp output))]
        (is (= :written (:status receipt)))
        (is (= 3 (:claim-count receipt)))
        (is (= :futon2.aif.wm.qualified-build-state
               (get-in produced [:production/source :producer])))
        (is (= 64 (count (get-in produced [:production/source :sha256]))))
        (is (= [:established :stale :declared-unestablishable]
               (mapv :build-state/classification (:claims produced))))
        (is (= "4c3a7d537718170594e0b553c59d53626bb26273"
               (get-in produced [:claims 0 :build-state/basis :revision])))
        (is (= :producer-not-implemented
               (get-in produced [:claims 2 :build-state/basis :reason]))))
      (finally (.delete output)))))

(deftest unavailable-observation-without-reason-never-produces-a-ledger
  (let [input (edn/read-string (slurp real-observation-path))
        bad (update-in input [:observations 2] dissoc :observation/reason)
        result (sut/derive-ledger bad)]
    (is (= :invalid-run-observations (:kind result)))
    (is (= :not-observable-missing-reason
           (get-in result [:observation-errors 0 :kind])))))
