(ns futon2.aif.want-authoring-inputs-test
  "PC-R2' b0-4: square authoring's inputs to after-selection come from named
   sources (author seat from config, contact built by the runtime builder),
   and a missing one is refused before recruitment starts. The pass through
   the real repair! is in want-recruitment-inputs-test, after the replay."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.occurrence-square-registry :as square-registry]))

(defn- kind [opts]
  (try (runner/want-authoring-inputs opts) nil
       (catch clojure.lang.ExceptionInfo e (:failure-kind (ex-data e)))))

(deftest no-author-seat-is-refused
  (is (= :want-execution/author-seat-missing (kind {})))
  (is (= :want-execution/author-seat-missing (kind {:author ""}))))

(deftest an-author-without-a-contact-is-refused
  (is (= :want-execution/author-contact-missing (kind {:author "claude-2"}))))

(deftest the-runtime-builder-makes-the-contact
  (let [contact (fn [_] nil)
        seen (atom nil)
        out (runner/want-authoring-inputs
             {:author "claude-2"
              :want-square-author-builder (fn [opts] (reset! seen (:author opts)) contact)})]
    (is (= "claude-2" @seen))
    (is (identical? contact (:answer-fn out)))
    (is (= "claude-2" (:author out)))
    (is (= (str square-registry/default-root) (:occurrence-square-root out)))
    (is (.isAbsolute (io/file (:occurrence-square-root out))))))
