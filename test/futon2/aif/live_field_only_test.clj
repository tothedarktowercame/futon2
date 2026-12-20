(ns futon2.aif.live-field-only-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]))

(deftest click-and-preview-have-no-prepared-target-directory
  (testing "the production construction seam cannot enumerate a hand-authored target list"
    (let [source (slurp "scripts/futon2/report/war_machine.clj")
          prepared-dir (io/file "resources/wm/cascade-sources")]
      (is (not (str/includes? source "cascade-sources/load-declared")))
      (is (empty? (filter #(and (.isFile %) (str/ends-with? (.getName %) ".edn"))
                          (file-seq prepared-dir)))))))

