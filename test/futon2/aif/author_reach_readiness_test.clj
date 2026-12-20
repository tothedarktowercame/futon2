(ns futon2.aif.author-reach-readiness-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.author-reach-readiness :as sut])
  (:import (java.security MessageDigest)))

(defn- sha256 [s]
  (let [digest (.digest (MessageDigest/getInstance "SHA-256")
                        (.getBytes s "UTF-8"))]
    (apply str (map #(format "%02x" (bit-and 255 %)) digest))))

(deftest readiness-requires-the-complete-author-reach-boundary
  (let [file (java.io.File/createTempFile "author-reach" ".md")
        _ (spit file "mission")
        preview {:outer-selection
                 {:selection {:selected {:target "M-x"}}
                  :selected-source {:path (.getAbsolutePath file)
                                    :sha256 (sha256 "mission")}}
                 :construction
                 {:selected-action
                  {:target "M-x" :want [["M-x" "W-1"]]
                   :arrangement {:nodes [{:occurrence-id ["p/a" 0]}]}}}
                 :author-readiness {:available? true}}]
    (is (= :ready (:status (sut/assess preview))))
    (testing "no chosen source, cascade, wants, occurrence decision, or seat may pass"
      (doseq [broken [(assoc-in preview [:outer-selection :selected-source :sha256] "bad")
                      (assoc-in preview [:construction :selected-action :want] [])
                      (assoc-in preview [:construction :selected-action :arrangement :nodes] [])
                      (assoc-in preview [:author-readiness :available?] false)]]
        (is (= :refused (:status (sut/assess broken))))))))
