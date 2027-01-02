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

(defn- step [id number after status]
  {:number number :record {:receipt {:id id :kind :attempt-fill :mark [:whole :high]}
                           :id "a" :after after}
   :write (when status {:status status})})

(defn- click [time name moves wait]
  {:time time :name name :moves moves :wait wait})

(deftest only-two-proofs-of-a-save
  (let [seed (cost/initial-costs)
        save {:mission {:entry {:id "a"}} :trail []}
        recorded (step "recorded" 1 {} :written)
        missing (step "missing" 2 {} nil)
        crash (step "crash" 3 (assoc save :current {:costs (:counts seed)}) nil)
        refused (step "refused" 4 save :refused)
        clicks [(click 1 "one" [missing recorded crash refused] nil)]
        outcome (costs/carry seed {"a" save} clicks)]
    (is (= ["missing" "refused"] (:not-carried outcome)))
    (is (= (high (high seed "recorded") "crash") (:costs outcome)))
    (is (= :missing (:reason (costs/carry nil {"a" save} clicks))))
    (is (= {:costs seed :not-carried ["missing"]}
           (costs/carry nil {"a" save} [(click 1 "one" [missing] nil)])))))

(deftest same-id-counts-by-its-first-receipt
  (let [seed (cost/initial-costs)
        first (step "once" 1 {} :written)
        later (assoc-in first [:record :receipt :mark] [:unknown []])
        history [(click 2 "later" [later] nil) (click 1 "first" [first] nil)]
        once (:costs (costs/carry seed {} history))
        twice (:costs (costs/carry once {} history))]
    (is (= (high seed "once") once twice))
    (is (= 0 (:unknown twice)))))

(defn- journal! [root name n record status]
  (let [dir (io/file (str root) "clicks" name)
        wait? (= n :wait)
        folder (if wait? dir (io/file dir "moves" (str n)))]
    (.mkdirs folder)
    (spit (io/file folder (if wait? "wait.edn" "record.edn")) (pr-str record))
    (when status
      (spit (io/file folder (if wait? "return.edn" "write.edn")) (pr-str {:status status})))))

(deftest timestamps-and-moves-are-ordered-as-numbers
  (#'disk/with-directory
    (fn [root]
      (let [earlier "2027-01-01T10:00:00Z"
            later "2027-01-01T10:00:00.5Z"
            seed (cost/initial-costs)
            observations [[later 1 "later"] [earlier :wait "wait"] [earlier 10 "ten"] [earlier 2 "two"]]]
        (doseq [[name n id] observations]
          (journal! root name n (:record (step id n {} nil)) nil))
        (is (= ["two" "ten" "wait" "later"] (:not-carried (costs/start! root {}))))
        (is (= {:missing true} (costs/read-costs root)))
        (is (= seed (:costs (costs/start! root {}))))))))

(deftest two-crashes-and-repeated-recovery
  (#'disk/with-directory
    (fn [root]
      (let [seed (cost/initial-costs)
            save {:mission {:entry {:id "a"}} :trail []}
            file (table-file root)
            one "2027-01-01T10:00:00Z"
            two "2027-01-01T10:00:01Z"
            three "2027-01-01T10:00:02Z"]
        (costs/write-costs! root nil seed)
        (journal! root one 1 (:record (step "one" 1 {} nil)) :written)
        (journal! root two 1 (:record (step "two" 1 {} nil)) nil)
        (journal! root three 1 (:record (step "three" 1 save nil)) nil)
        (let [saved {"a" save}
              expected (high (high seed "one") "three")
              result (costs/start! root saved)
              before (file-bytes file)]
          (is (= ["two"] (:not-carried result)))
          (is (= expected (:costs result) (:value (costs/read-costs root))))
          (is (= result (costs/start! root saved)))
          (is (= before (file-bytes file))))))))
