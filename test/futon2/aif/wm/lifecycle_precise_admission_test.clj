(ns futon2.aif.wm.lifecycle-precise-admission-test
  "A08a: independent precise-record admission seam.

  The genuine fixture is the pinned counts-finished record prepared by
  futon2.aif.generic.run-record-test at this pin; the generic precise-record
  test suite independently shows check-run-precise returns :valid true on
  it. Mutations target the record's precision witness and the caller-bound
  controls; malformed controls and malformed records must refuse, not
  throw."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.precise-record :as precise]
            [futon2.aif.generic.run-record-test :as fixture]))

;; Resolution seam: while the implementation namespace does not exist (red
;; stage) every test fails on an explicit unexpected value rather than an
;; unreadable namespace or zero tests.
(def ^:private admit
  (when (io/resource "futon2/aif/wm/lifecycle_precise_admission.clj")
    (requiring-resolve 'futon2.aif.wm.lifecycle-precise-admission/admit-precise-record)))

(defn- admit-record [record controls]
  (if admit
    (admit record controls)
    {:status :missing-implementation}))

(def ^:private genuine-record
  (delay (:record @fixture/counts-finished)))

(defn- bound-controls [record]
  {:delta (:delta record) :delta-l (:delta-l record)
   :n (:n record) :delta-beta (:delta-beta record)})

(deftest genuine-record-is-admitted-with-its-recorded-controls
  (let [record @genuine-record
        result (admit-record record (bound-controls record))]
    (is (= :admitted (:status result))
        (pr-str (select-keys result [:status :reason :detail])))
    (when (= :admitted (:status result))
      (is (identical? record (:record result))
          "the admitted record is the caller's record, unchanged")
      (is (true? (:valid (:verdict result))))
      (is (map? (:run-check (:verdict result)))
          "the verdict retains the checker's evidence, not an echoed flag"))))

(deftest falsified-precision-witness-is-refused-with-evidence
  (let [record @genuine-record
        walk-index (first (keep-indexed (fn [index step]
                                          (when (contains? step :up) index))
                                        (:step record)))
        _ (is (some? walk-index) "fixture must contain a walk-witness step")
        mutated (update-in record [:step walk-index :up] not)
        result (admit-record mutated (bound-controls record))]
    (is (= :refused (:status result)))
    (is (= :precise-check-failed (:reason result)))
    (is (false? (:valid (:verdict (:detail result)))))
    (is (seq (:errors (:verdict (:detail result))))
        "the refusal carries the checker's error evidence")))

(deftest mismatched-bound-controls-are-refused-before-checking
  (let [record @genuine-record]
    (doseq [[key wrong] [[:delta (* 2 (:delta record))]
                         [:delta-l (* 2 (:delta-l record))]
                         [:n (inc (:n record))]
                         [:delta-beta (* 2 (:delta-beta record))]]]
      (let [result (admit-record record (assoc (bound-controls record) key wrong))]
        (is (= {:status :refused :reason :control-mismatch}
               (select-keys result [:status :reason]))
            (str key))
        (is (= key (get-in result [:detail :part])))))))

(deftest missing-recorded-controls-are-refused
  (let [record @genuine-record
        result (admit-record (dissoc record :delta-beta) (bound-controls record))]
    (is (= :refused (:status result)))
    (is (= :control-mismatch (:reason result)))
    (is (= {:part :delta-beta :problem :not-recorded} (:detail result)))))

(deftest malformed-controls-are-refused-not-thrown
  (let [record @genuine-record]
    (doseq [controls [{:delta 0.5 :delta-l (:delta-l record)
                       :n (:n record) :delta-beta (:delta-beta record)}
                      {:delta (:delta record) :delta-l "wide"
                       :n (:n record) :delta-beta (:delta-beta record)}
                      {:delta (:delta record) :delta-l (:delta-l record)
                       :n nil :delta-beta (:delta-beta record)}
                      {:delta (:delta record) :delta-l (:delta-l record)
                       :n (:n record)}
                      nil]]
      (let [result (admit-record record controls)]
        (is (= :refused (:status result)) (pr-str controls))
        (is (= :malformed-controls (:reason result)) (pr-str controls))))))

(deftest malformed-record-is-refused-not-thrown
  (doseq [record [nil "not-a-record" [:vector]]]
    (let [result (admit-record record {:delta 1/64 :delta-l 1/64 :n 64
                                       :delta-beta 1/16})]
      (is (= :refused (:status result)))
      (is (= :malformed-record (:reason result)))))
  (let [result (admit-record {:step [{:up :not-a-boolean}]}
                             {:delta 1/64 :delta-l 1/64 :n 64
                              :delta-beta 1/16})]
    (is (= :refused (:status result)))
    (is (contains? #{:control-mismatch :checker-threw :precise-check-failed}
                   (:reason result))
        "a structurally map-shaped but non-record input refuses, not throws")))

(deftest negative-delta-beta-fails-in-the-checker-not-by-substitution
  (let [record @genuine-record
        controls (assoc (bound-controls record) :delta-beta -1)
        result (admit-record (assoc record :delta-beta -1) controls)]
    (is (= :refused (:status result)))
    (is (= :precise-check-failed (:reason result)))
    (is (some (fn [error] (= :delta_beta_nonneg (:part error)))
              (:errors (:verdict (:detail result))))
        "the negative δβ is the checker's verdict, not a seam default")))

(defn- map-with-failing-lookup [entries]
  ;; Populate a genuine keyword-keyed sorted map, then arm its comparator.
  ;; A key-type scan alone cannot rule this map out.
  (let [armed? (volatile! false)
        cmp (fn [a b]
              (if @armed?
                (throw (ex-info "comparison unavailable" {}))
                (compare a b)))
        m (into (sorted-map-by cmp) entries)]
    (vreset! armed? true)
    m))

(deftest unsafe-map-lookups-refuse-before-checker
  (let [record @genuine-record
        controls (bound-controls record)
        invocations (atom 0)]
    (with-redefs [precise/check-run-precise (fn [_ _ _ _ _]
                                            (swap! invocations inc)
                                            {:valid true})]
      (doseq [[label malformed-record malformed-controls reason part]
              [[:numeric-controls record (sorted-map 0 :value) :malformed-controls :controls]
               [:string-controls record (sorted-map "delta" 1) :malformed-controls :controls]
               [:comparator-controls record (map-with-failing-lookup controls) :malformed-controls :controls]
               [:numeric-record (sorted-map 0 :value) controls :malformed-record :record]
               [:string-record (sorted-map "delta" 1) controls :malformed-record :record]
               [:comparator-record (map-with-failing-lookup record) controls :malformed-record :record]]]
        (testing (name label)
          (is (= [:refused reason part :lookup-failed]
                 (let [{:keys [status reason detail]} (admit-record malformed-record malformed-controls)]
                   [status reason (:part detail) (:problem detail)])))))
      (is (zero? @invocations) "no input-lookup refusal reaches the checker"))))

(deftest valid-sorted-inputs-reach-the-real-checker-unchanged
  (let [record (into (sorted-map) @genuine-record)
        ;; Independent exact pins for this prepared counts-finished fixture.
        controls (sorted-map :delta 1180008941946211/7036874417766400
                             :delta-l 47200342077659/1125899906842624
                             :n 64 :delta-beta 1/8)
        bound (mapv controls [:delta :delta-l :n :delta-beta])
        real-check precise/check-run-precise
        expected-verdict (apply real-check record bound)
        calls (atom [])
        result (with-redefs [precise/check-run-precise
                             (fn [r d dl n db]
                               (let [verdict (real-check r d dl n db)]
                                 (swap! calls conj {:record r :controls [d dl n db] :verdict verdict})
                                 verdict))]
                 (admit-record record controls))
        call (first @calls)]
    (is (true? (:valid expected-verdict)))
    (is (= :admitted (:status result)))
    (is (= 1 (count @calls)))
    (is (identical? record (:record call)))
    (is (and (= 4 (count (:controls call)))
             (every? true? (map identical? bound (:controls call)))))
    (is (identical? record (:record result)))
    (is (true? (= expected-verdict (:verdict result))))
    (is (identical? (:verdict call) (:verdict result)))))

(deftest checker-refusal-is-distinct-from-input-lookup-refusal
  (let [record @genuine-record
        controls (bound-controls record)
        ;; Keeps outer field correspondence but causes the real checker to
        ;; throw when inspecting the step collection.
        result (admit-record (assoc record :step 7 :valid true) controls)]
    (is (= :refused (:status result)))
    (is (= :checker-threw (:reason result)))
    ;; The checker's own precondition (steps are a vector) now stops first,
    ;; where `count` of a number used to throw.
    (is (= "java.lang.AssertionError" (get-in result [:detail :exception])))
    (is (string? (get-in result [:detail :message])))))
