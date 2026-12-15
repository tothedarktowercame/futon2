(ns futon2.aif.kinds.alignment-property-test
  (:require [clojure.test.check.clojure-test :refer [defspec]]
            [clojure.test.check.generators :as gen]
            [clojure.test.check.properties :as prop]
            [futon2.aif.kinds.record :as record]
            [futon2.aif.kinds.record-test :as fixture]))

(def required-key-gen
  (gen/elements (vec record/required-keys)))

(defspec every-required-field-really-is-required 100
  (prop/for-all [k required-key-gen]
    (try
      (false? (:valid? (record/check (dissoc fixture/good-record k) 1.0e-9)))
      (catch Throwable _ false))))

(defspec linked-vector-tampering-never-passes-or-crashes 100
  (prop/for-all [a (gen/choose 0 1000)
                 b (gen/choose 0 1000)]
    (let [v [(/ a 1000.0) (/ b 1000.0)]]
      (if (= v [0.25 0.75])
        true
        (try
          (false? (:valid? (record/check
                            (assoc-in fixture/good-record
                                      [:stack :upper :kind-vectors 0] v)
                            1.0e-9)))
          (catch Throwable _ false))))))
