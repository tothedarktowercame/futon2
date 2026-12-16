(ns futon2.aif.wm.action-unit-roster-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.action-unit-roster :as sut]))

(def input
  {:selected-cascade-digest "selected-cascade"
   :compiled-cascade-digest "compiled-cascade"
   :occurrence-ids ["p/a" "p/b" "p/c"]
   :frontier [{:occurrence-id "p/a"} {:occurrence-id "p/b"}]
   :co-application-witness {:source-pin "sha256:witness"
                            :members ["p/a" "p/b"]}})

(deftest roster-names-noop-singletons-and-coapplication
  (let [roster (sut/produce input)
        members (set (map :members (:candidates roster)))]
    (is (= :wm/action-unit-roster-v1 (:schema roster)))
    (is (= #{[] ["p/a"] ["p/b"] ["p/a" "p/b"]} members))
    (is (re-matches #"sha256:[0-9a-f]{64}" (:roster-pin roster)))
    (is (= (first (filter #(= ["p/a" "p/b"] (:members %))
                         (:candidates roster)))
           (sut/require-generated!
            roster
            (first (filter #(= ["p/a" "p/b"] (:members %))
                           (:candidates roster))))))))

(deftest duplicate-full-frontier-collapses-for-singleton
  (let [roster (sut/produce (assoc input
                              :frontier [{:occurrence-id "p/a"}]
                              :co-application-witness
                              {:source-pin "sha256:single"
                               :members ["p/a"]}))]
    (is (= #{[] ["p/a"]} (set (map :members (:candidates roster)))))))

(deftest enabled-conflicting-frontier-is-not-implicitly-coherent
  (let [roster (sut/produce (dissoc input :co-application-witness))]
    (is (= #{[] ["p/a"] ["p/b"]}
           (set (map :members (:candidates roster)))))))

(deftest mismatched-coapplication-witness-refuses
  (let [failure (try
                  (sut/produce
                   (assoc input :co-application-witness
                          {:source-pin "sha256:witness" :members ["p/a"]}))
                  nil
                  (catch clojure.lang.ExceptionInfo e e))]
    (is (= :co-application-witness-invalid (:reason (ex-data failure))))))

(deftest outside-frontier-occurrence-refuses
  (let [failure (try
                  (sut/produce (assoc input :frontier [{:occurrence-id "p/x"}]))
                  nil
                  (catch clojure.lang.ExceptionInfo e e))]
    (is (= :frontier-outside-selected-cascade (:reason (ex-data failure))))))

(deftest forged-selected-unit-refuses
  (let [roster (sut/produce input)
        genuine (first (:candidates roster))]
    (doseq [forged [(assoc genuine :members ["p/x"])
                    (assoc genuine :unit-id "sha256:forged")]]
      (testing (pr-str forged)
        (let [failure (try (sut/require-generated! roster forged)
                           nil
                           (catch clojure.lang.ExceptionInfo e e))]
          (is (= :selected-unit-not-generated (:reason (ex-data failure)))))))))
