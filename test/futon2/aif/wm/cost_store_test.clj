(ns futon2.aif.wm.cost-store-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.cost-store :as costs]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.saved-store-test :as disk])
  (:import [java.nio.file Files]))

(defn- table-file [root]
  (io/file (str root) "costs.edn"))

(defn- file-bytes [file]
  (vec (Files/readAllBytes (.toPath file))))

(defn- high [table id]
  (cost/update-costs table {:id id :kind :attempt-fill :mark [:whole :high]}))

(deftest machine-table-round-trips-exactly
  (#'disk/with-directory
    (fn [root]
      (let [seed (cost/initial-costs)
            file (table-file root)
            changed (high seed "one")]
        (is (= {:missing true} (costs/read-costs root)))
        (is (= :written (:status (costs/write-costs! root nil seed))))
        (is (= {:value seed} (costs/read-costs root)))
        (is (.isFile (io/file (str root) "saved" ".saved-store.lock")))
        (is (= :written (:status (costs/write-costs! root seed changed))))
        (is (= {:value changed} (costs/read-costs root)))
        (let [before (file-bytes file)]
          (is (= :unchanged (:status (costs/write-costs! root changed changed))))
          (is (= :stale (:refusal (costs/write-costs! root seed seed))))
          (is (= :read-back (:refusal (costs/write-costs! root changed (assoc changed :unknown (int 1))))))
          (is (= :invalid-cost-table (:refusal (costs/write-costs! root changed (dissoc changed :seen)))))
          (is (= before (file-bytes file)))
          (is (= #{"costs.edn" "saved"} (#'disk/names-in root))))))))

(deftest unreadable-or-invalid-tables-are-never-replaced
  (#'disk/with-directory
    (fn [root]
      (let [file (table-file root)
            seed (cost/initial-costs)]
        (doseq [[text reason] [["{" :edn] ["{} {}" :one-form] ["nil" :invalid-cost-table]
                               [(pr-str (assoc seed :partial -1)) :invalid-cost-table]]]
          (spit file text)
          (is (= reason (:refusal (costs/read-costs root))))
          (is (= reason (:refusal (costs/write-costs! root nil seed))))
          (is (= text (slurp file))))))))

(deftest the-check-is-supplied-by-the-table
  (#'disk/with-directory
    (fn [root]
      (let [check (fn [x] (when-not (and (map? x) (= #{:weight} (set (keys x))))
                            {:reason :wrong-form}))
            book {:weight 2/3}
            file (io/file (str root) "book.edn")]
        (is (= :wrong-form (:refusal (store/write-checked! root "book.edn" nil {} check))))
        (is (= :written (:status (store/write-checked! root "book.edn" nil book check))))
        (is (= {:value book} (store/read-checked file check)))
        (is (= :invalid-cost-table (:refusal (store/read-checked file cost/table-error))))))))
