(ns futon2.aif.wm.saved-store-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as example])
  (:import [java.nio.file Files Path]
           [java.nio.file.attribute FileAttribute]))

(defn- with-directory [test-fn]
  (let [dir (Files/createTempDirectory "saved-store-" (make-array FileAttribute 0))]
    (try
      (test-fn dir)
      (finally
        (doseq [file (reverse (file-seq (.toFile dir)))]
          (Files/delete (.toPath file)))))))

(defn- write-text [^Path dir filename text]
  (spit (.toFile (.resolve dir filename)) text :encoding "UTF-8"))

(deftest two-clicks-resume-from-disk
  (with-directory
    (fn [dir]
      (let [first-read (store/read-store dir)]
        (is (= {} (:saved first-read)))
        (is (= example/fresh (:saved (lifecycle/resume example/x (get (:saved first-read) "a")))))
        (loop [memory {} disk (:saved first-read) verdicts [example/v1 example/v2]]
          (when-let [verdict (first verdicts)]
            (let [expected (whole/click (assoc example/input :saved memory) verdict)
                  actual (whole/click (assoc example/input :saved disk) verdict)]
              (is (= (:record expected) (:record actual)))
              (is (= (:store expected) (:store actual)))
              (doseq [[id saved] (:store actual)]
                (write-text dir (str id ".edn") (store/encode id saved)))
              (let [read-back (:saved (store/read-store dir))]
                (is (= (:store expected) read-back))
                (is (vector? (get-in read-back ["a" :trail])))
                (is (= (lifecycle/typing-belief (get memory "a" example/fresh) "initial")
                       (lifecycle/typing-belief (get disk "a" example/fresh) "initial")))
                (recur (:store expected) read-back (next verdicts))))))))))

(def ^:private id "M-象-cascade")

(def ^:private two-rows
  (let [row (first (get-in example/filled [:mission :rows]))
        pattern {:id "pattern" :hash "hash" :then #{"claim"} :span [0 3]}]
    (-> example/filled
        (assoc-in [:mission :entry :id] id)
        (assoc-in [:mission :rows] [(assoc row :needs nil)
                                    (assoc-in row [:hole :id] "other")])
        (assoc-in [:mission :want-of] {"initial" #{"claim"} "other" #{"a" "b"}})
        (assoc-in [:trail 0 1 :observation :pattern] ["pattern" "hash"])
        (update :trail conj
                [:rejected [:unknown-action "other"] [:typing {:text "象" :pattern pattern}]]
                [:unknown-entry {:extra '(a b) :index {[1 2] #{3/7}}}]))))

(deftest whole-value-and-collection-kinds
  (with-directory
    (fn [dir]
      (let [filename (str id ".edn")
            text (store/encode id two-rows)]
        (is (string? text))
        (is (= two-rows (store/decode filename text)))
        (write-text dir filename text)
        (let [saved (get-in (store/read-store dir) [:saved id])
              rows (get-in saved [:mission :rows])
              trail (:trail saved)]
          (is (= two-rows saved))
          (is (vector? rows))
          (is (nil? (:needs (first rows))))
          (is (vector? (:needs (second rows))))
          (is (every? set? (vals (get-in saved [:mission :want-of]))))
          (is (vector? trail))
          (is (every? vector? trail))
          (is (vector? (get-in trail [0 1 :observation :pattern])))
          (is (ratio? (get-in trail [1 3])))
          (is (= :unknown-action (get-in trail [2 1 0])))
          (is (= :unknown-entry (first (last trail))))
          (is (list? (get-in trail [3 1 :extra])))
          (is (vector? (first (keys (get-in trail [3 1 :index])))))
          (is (ratio? (first (get-in trail [3 1 :index [1 2]]))))
          (is (= (last trail) (first (rseq trail)))))))))

(deftest duplicate-hole-ids-are-kept
  (let [saved (assoc-in two-rows [:mission :rows 1 :hole :id] "initial")]
    (is (= saved (store/decode (str id ".edn") (store/encode id saved))))))

(deftest printer-settings-do-not-change-text
  (let [saved (assoc two-rows :extra (with-meta {:future/title "text"} {:note "hidden"}))
        ordinary (store/encode id saved)]
    (is (string? ordinary))
    (is (= ordinary
           (binding [*print-length* 1 *print-level* 1 *print-meta* true
                     *print-namespace-maps* true *print-dup* true *print-readably* false]
             (store/encode id saved))))))

(deftest encode-refuses-lossy-values
  (doseq [value [identity (seq [1 2]) (float 1.5) (str (char 0xd800))]]
    (is (= {:mission-id id :refusal :round-trip}
           (store/encode id (update two-rows :trail conj [:extra value])))))
  (is (= :entry-id (:refusal (store/encode "wrong" two-rows))))
  (is (= :trail (:refusal (store/encode id (update two-rows :trail seq))))))

(deftest filename-boundaries
  (doseq [bad [nil 1 "" ".hidden" "a/b" "a\\b" (str "a" (char 0))
               (str (apply str (repeat 83 "象")) "abc")]]
    (is (= {:mission-id bad :refusal :mission-id}
           (store/encode bad (assoc-in two-rows [:mission :entry :id] bad)))))
  (let [limit (str (apply str (repeat 83 "象")) "ab")]
    (is (string? (store/encode limit (assoc-in two-rows [:mission :entry :id] limit))))))

(deftest absent-directory-and-ignored-names
  (with-directory
    (fn [dir]
      (let [absent (.resolve dir "absent")]
        (is (= {:saved {} :ignored []} (store/read-store absent)))
        (is (not (.exists (.toFile absent)))))
      (doseq [name [".hidden.edn" ".temp" "notes.txt" "other" "old.EDN"]]
        (write-text dir name "broken"))
      (is (= {:saved {} :ignored ["notes.txt" "old.EDN" "other"]} (store/read-store dir))))))

(deftest unreadable-entry-is-a-failure
  (with-directory
    (fn [dir]
      (Files/createDirectory (.resolve dir "a.edn") (make-array FileAttribute 0))
      (is (= [{:file "a.edn" :refusal :read}] (:failures (store/read-store dir)))))))

(defn- envelope [saved]
  (pr-str {:form :wm/saved-mission-provisional-1 :mission-id "a" :saved saved}))

(deftest damaged-file-is-named-and-untouched
  (with-directory
    (fn [dir]
      (let [path (.resolve dir "a.edn")
            good (envelope example/fresh)]
        (doseq [[check data] [[:utf-8 (byte-array [(unchecked-byte 0xc3) 40])]
                              [:one-form ""]
                              [:one-form (str good " nil")]
                              [:edn "{:broken"]
                              [:edn "#unknown 1"]
                              [:envelope "[]"]
                              [:form (str/replace good "provisional-1" "provisional-2")]
                              [:mission-id (str/replace good ":mission-id \"a\"" ":mission-id \"a/b\"")]
                              [:filename (str/replace good ":mission-id \"a\"" ":mission-id \"b\"")]
                              [:entry-id (envelope (assoc-in example/fresh [:mission :entry :id] "b"))]
                              [:mission (envelope (assoc example/fresh :mission nil))]
                              [:rows (envelope (assoc-in example/fresh [:mission :rows] '()))]
                              [:trail (envelope (assoc example/fresh :trail '()))]]]
          (testing (name check)
            (if (string? data)
              (write-text dir "a.edn" data)
              (Files/write path data (make-array java.nio.file.OpenOption 0)))
            (let [before (vec (Files/readAllBytes path))
                  result (store/read-store dir)]
              (is (= [{:file "a.edn" :refusal check}] (:failures result)))
              (is (not (contains? result :saved)))
              (is (= before (vec (Files/readAllBytes path)))))))))))

(deftest all-failures-without-a-partial-store
  (with-directory
    (fn [dir]
      (write-text dir "a.edn" (store/encode "a" example/fresh))
      (write-text dir "b.edn" "[]")
      (write-text dir "c.edn" "nil nil")
      (write-text dir "notes" "ignored")
      (is (= {:refusal :saved-store :ignored ["notes"]
              :failures [{:file "b.edn" :refusal :envelope}
                         {:file "c.edn" :refusal :one-form}]}
             (store/read-store dir))))))
