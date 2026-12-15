(ns futon2.aif.kinds.store-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.kinds.record-test :as fixture]
            [futon2.aif.kinds.store :as store]))

(deftest pure-close-is-cas-idempotent-and-carries-all-learned-state
  (let [initial (store/initial-state)
        committed (store/close-state initial (store/digest initial) fixture/good-record 1.0e-9)
        next (:state committed)
        duplicate (store/close-state next (store/digest next) fixture/good-record 1.0e-9)]
    (is (= :committed (:status committed)))
    (is (= fixture/count-after (get-in next [:current :counts])))
    (is (= fixture/transition-after (get-in next [:current :transitions])))
    (is (= (:next fixture/settled) (get-in next [:current :rates])))
    (is (= :duplicate (:status duplicate)))
    (is (= :store/cas-mismatch
           (:reason (store/close-state next "stale" fixture/good-record 1.0e-9))))))

(deftest invalid-record-never-reaches-the-store
  (let [state (store/initial-state)
        bad (assoc fixture/good-record :whole-counts {:invented true})]
    (is (= :store/record-invalid
           (:reason (store/close-state state (store/digest state) bad 1.0e-9))))))

(deftest file-close-is-atomic-and-crash-preserves-before-state
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory "wm-kinds-store" (make-array java.nio.file.attribute.FileAttribute 0)))
        path (str (java.io.File. dir "state.edn"))
        initial (store/write-initial! path)]
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"injected"
                          (binding [store/*before-atomic-move*
                                    (fn [_ _] (throw (ex-info "injected" {})))]
                            (store/close-file! path (store/digest initial)
                                               fixture/good-record 1.0e-9))))
    (is (= initial (store/read-state path)))
    (is (= :committed (:status (store/close-file! path (store/digest initial)
                                                   fixture/good-record 1.0e-9))))
    (is (= 1 (:revision (store/read-state path))))))
