(ns futon2.aif.wm.aligned-carrier-runtime-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runtime]
            [futon2.aif.wm.aligned-carrier :as carrier]))

(def digest-a (apply str (repeat 64 "a")))
(def digest-b (apply str (repeat 64 "b")))

(deftest live-observation-pins-produce-carrier-before-selection
  (let [pattern-file (java.io.File/createTempFile "wm-pattern-corpus-" ".json")]
    (try
      (spit pattern-file "{\"patterns\":[]}")
      (let [opts {:run-id "run-1" :click-id "click-1"
                  :pattern-graph-path (.getPath pattern-file)
                  :wm/aligned-authority
                  {:lean-revision "lean:abc" :hazel-engine-revision "hazel:def" :hazel-rooms-revision "hazel:def-rooms"}}
            produce (ns-resolve 'futon2.aif.full-loop-runtime
                                'produce-preselection-carrier!)
            result (produce opts {:giraffe/input-sha256 digest-a}
                            {:sha256 digest-b})]
        (is (:valid? (carrier/check result)))
        (is (= "run-1" (:run-id result)))
        (is (= "click-1" (:click-id result)))
        (doseq [[observation focus]
                [[{} {:sha256 digest-b}]
                 [{:giraffe/input-sha256 digest-a} {}]]]
          (let [failure (try (produce opts observation focus) nil
                             (catch clojure.lang.ExceptionInfo e e))]
            (is (= :wm-aligned-carrier/invalid (:kind (ex-data failure)))))))
      (finally (.delete pattern-file)))))

(deftest missing-pattern-corpus-is-a-typed-refusal
  (let [missing (java.io.File/createTempFile "wm-missing-pattern-corpus-" ".json")
        path (.getPath missing)
        _ (.delete missing)
        produce (ns-resolve 'futon2.aif.full-loop-runtime
                            'produce-preselection-carrier!)
        failure (try
                  (produce {:run-id "run-missing-pattern-corpus"
                            :pattern-graph-path path}
                           {:giraffe/input-sha256 digest-a}
                           {:sha256 digest-b})
                  nil
                  (catch Exception e e))]
    (is (= {:kind :pattern-graph-absent :path path}
           (ex-data failure)))))
