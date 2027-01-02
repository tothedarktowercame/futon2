(ns futon2.aif.wm.cost-store-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.cost-store :as costs]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.learned-preferences :as preferences]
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
                           :id "a" :action [:attempt-fill "initial"] :after after}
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
        outcome (costs/carry seed (preferences/initial-book) {"a" save} clicks)]
    (is (= ["missing" "refused"] (:not-carried outcome)))
    (is (= (high (high seed "recorded") "crash") (:costs outcome)))
    (is (= :missing (:reason (costs/carry nil nil {"a" save} clicks))))
    (is (= {:costs seed :preferences (preferences/initial-book) :not-carried ["missing"]}
           (costs/carry nil nil {"a" save} [(click 1 "one" [missing] nil)])))))

(deftest same-id-counts-by-its-first-receipt
  (let [seed (cost/initial-costs)
        first (step "once" 1 {} :written)
        later (assoc-in first [:record :receipt :mark] [:unknown []])
        history [(click 2 "later" [later] nil) (click 1 "first" [first] nil)]
        once (:costs (costs/carry seed (preferences/initial-book) {} history))
        twice (:costs (costs/carry once (preferences/initial-book) {} history))]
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
        (is (= {:value seed} (costs/read-costs root)))
        (is (= (preferences/initial-book) (:value (costs/read-preferences root))))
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
        (costs/write-preferences! root nil (preferences/initial-book))
        (journal! root one 1 (:record (step "one" 1 {} nil)) :written)
        (journal! root two 1 (:record (step "two" 1 {} nil)) nil)
        (journal! root three 1 (:record (step "three" 1 save nil)) nil)
        (let [saved {"a" save}
              expected (high (high seed "one") "three")
              result (costs/start! root saved)
              before (file-bytes file)
              book-file (io/file (str root) "preferences.edn")
              book-before (file-bytes book-file)]
          (is (= ["two"] (:not-carried result)))
          (is (= expected (:costs result) (:value (costs/read-costs root))))
          (is (= result (costs/start! root saved)))
          (is (= before (file-bytes file)))
          (is (= book-before (file-bytes book-file))))))))

(deftest book-history-is-checked-against-the-counts
  (#'disk/with-directory
    (fn [root]
      (let [seed (preferences/initial-book)
            valid (preferences/close-click seed "first" :focused)
            file (io/file (str root) "preferences.edn")
            history (get-in valid [:upper :history])]
        (is (= :written (:status (costs/write-preferences! root nil valid))))
        (is (= {:value valid} (costs/read-preferences root)))
        (doseq [wrong [(update-in valid [:upper :counts :focused] inc')
                       (assoc-in valid [:upper :history] (into history history))
                       (assoc-in valid [:upper :seen] #{})
                       (assoc-in valid [:upper :history 0 :guarded] true)]]
          (spit file (pr-str wrong))
          (is (= :preference-history (:refusal (costs/read-preferences root))))
          (is (= :preference-history (:refusal (costs/write-preferences! root valid wrong))))
          (is (= (pr-str wrong) (slurp file))))))))

(deftest a-separate-close-is-carried-once
  (#'disk/with-directory
    (fn [root]
      (is (nil? (:refusal (costs/start! root {}))))
      (let [id "2027-01-01T10:00:00Z"
            dir (io/file (str root) "clicks" id)
            file (io/file (str root) "preferences.edn")]
        (.mkdirs dir)
        (spit (io/file dir "close.edn") (pr-str {:id id :class :focused :relation :focus}))
        (let [learned (preferences/close-click (preferences/initial-book) id :focused)
              result (costs/start! root {})
              bytes (file-bytes file)]
          (is (= learned (:preferences result)))
          (is (= result (costs/start! root {})))
          (is (= bytes (file-bytes file))))))))

(deftest a-durable-close-prevents-a-fresh-start
  (#'disk/with-directory
    (fn [root]
      (let [id "2027-01-01T10:00:00Z"
            dir (io/file (str root) "clicks" id)
            file (io/file dir "close.edn")
            content (pr-str {:id id :class nil :relation [:other 0]})]
        (.mkdirs dir)
        (spit file content)
        (is (= {:refusal :preferences :reason :missing} (costs/start! root {})))
        (is (= content (slurp file)))
        (is (= {:missing true} (costs/read-costs root) (costs/read-preferences root)))))))
