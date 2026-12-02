(ns futon2.aif.concern-record-test
  "Stop 1 of E-interpret-at-the-click, producer 3: the join, record-only."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [clojure.walk :as walk]
            [futon2.aif.area-focus :as area-focus]
            [futon2.aif.concern-record :as concern-record]
            [futon2.aif.mission-hole-wants :as mhw]))

(def ^:private manifest-fixture
  "test/resources/e-interpret-at-the-click/operator-focus-c042237f.edn")

(def ^:private manifest-sha256
  "c042237f045774bb8800457e24c901b7334a5524a2987e9fba56aadf85ee67bd")

(def ^:private mission-fixture
  "test/resources/e-interpret-at-the-click/M-typed-memories-at-405217622.md")

(def ^:private mission-sha256
  "13398bac747d23631c659e1e55695802032b08c40da6ee1c82d9897b2536f515")

(def ^:private sealed-concern
  (edn/read-string (slurp "holes/labs/E-interpret-at-the-click/stop-1a-concern-M-typed-memories.edn")))

(def ^:private manifest
  (edn/read-string (slurp manifest-fixture)))

(defn- sha256 [^String s]
  (let [d (java.security.MessageDigest/getInstance "SHA-256")]
    (apply str (map #(format "%02x" %) (.digest d (.getBytes s "UTF-8"))))))

(defn- corpus []
  (area-focus/load-corpus))

(defn- giraffe-entry []
  (let [row (first (:rests-on sealed-concern))
        read-from (:read-from row)]
    {:run (:giraffe-run read-from)
     :priority-sha256 (:sha256 read-from)
     :entry (:entry row)
     :focus-version (:focus-version row)}))

(defn- parts []
  (let [c (corpus)]
    {:target "M-typed-memories"
     :focus-manifest manifest
     :focus-manifest-pin {:path "data/wm-runs/operator-focus-c042237f045774bb8800457e24c901b7334a5524a2987e9fba56aadf85ee67bd.edn"
                          :sha256 manifest-sha256}
     :area-row (get (:rows c) "M-typed-memories")
     :relation (area-focus/classify-target (:rows c) (:sha256 c) manifest manifest-sha256
                                           "M-typed-memories")
     :giraffe-entry (giraffe-entry)
     :statement nil
     :checkbox-rows (mhw/checkbox-rows "M-typed-memories" (slurp mission-fixture))
     :source {:repo "futon3c" :path "holes/missions/M-typed-memories.md"
              :sha256 mission-sha256}}))

(deftest fixtures-are-the-real-things
  (is (= manifest-sha256 (sha256 (slurp manifest-fixture))))
  (is (= mission-sha256 (sha256 (slurp mission-fixture)))))

(deftest wants-equal-the-seal
  ;; The seal names wants by the mission's own labels (P0…P4) and gives the
  ;; criterion without the label. The machine's :id is content-addressed (a
  ;; label is not an identifier in general), so the seal's :id is compared
  ;; with the machine's :label, and the seal's :criterion with the machine's
  ;; :criterion less that label.
  (let [built (concern-record/build (parts))
        keys [:line :stated :line-sha256]
        strip (fn [w] (str/replace-first (:criterion w) (str (:label w) " ") ""))]
    (is (vector? (:wants built)))
    (is (= (mapv #(select-keys % keys) (:wants sealed-concern))
           (mapv #(select-keys % keys) (:wants built)))
        "lines, states and line hashes equal the sealed wants")
    (is (= (mapv :id (:wants sealed-concern)) (mapv :label (:wants built))))
    (is (= (mapv :criterion (:wants sealed-concern)) (mapv strip (:wants built)))
        "the seal's must-agree wording")
    (is (= 6 (count (distinct (map :id (:wants built))))))
    (is (every? #(contains? % :token) (filter #(= :open (:stated %)) (:wants built)))
        "only the open rows carry a want token")
    (is (not-any? #(contains? % :token) (filter #(= :ticked (:stated %)) (:wants built)))
        "a ticked row is never a want token")))

(deftest rows-that-start-with-the-same-word-keep-distinct-ids
  ;; Review addition (claude-27): the bad case for using the first word as
  ;; an identifier. Most missions do not number their criteria.
  (let [rows (mhw/checkbox-rows "M-x" "- [ ] Add the reader\n- [ ] Add the writer\n")
        wants (:wants (concern-record/build (assoc (parts) :checkbox-rows rows)))]
    (is (= ["Add" "Add"] (mapv :label wants)))
    (is (= 2 (count (distinct (map :id wants)))))
    (is (= ["Add the reader" "Add the writer"] (mapv :criterion wants)))))

(deftest the-thin-vote-reads-as-thin
  (let [vote (first (:rests-on (concern-record/build (parts))))]
    (is (= :operator-focus-vote (:kind vote)))
    (is (= {:path "data/wm-runs/operator-focus-c042237f045774bb8800457e24c901b7334a5524a2987e9fba56aadf85ee67bd.edn"
            :sha256 manifest-sha256}
           (:manifest vote)))
    (is (= [{:area "futonzero" :votes 1/2 :share 1N}] (:ranked vote)))
    (is (= 1/2 (:total-votes vote)))
    (is (= 10 (:possible-votes vote)))
    (is (= {:text-half 10 :clock-half 9
            :reasons {:text-half {:reader-handoff-refused 10}
                      :clock-half {:clock-target-unmapped 6 :clock-absent 3}}}
           (:abstentions vote)))
    (is (= {:area "memory" :cite "/home/joe/code/futon3c/holes/missions/M-typed-memories.md:10"}
           (:target-area vote)))
    (is (= :useful-elsewhere (:relation vote)))))

(deftest statement-slot-accepts-nil
  (is (= {:status :absent :reason :statement-not-read}
         (:statement (concern-record/build (parts))))))

(deftest giraffe-row-comes-from-the-entry
  (let [g (second (:rests-on (concern-record/build (parts))))]
    (is (= :giraffe-priority (:kind g)))
    (is (= "20261202T020302.602Z-ccbb06a1" (:run g)))
    (is (= "c85108a118066bfb310862cb9451fc348d8ab4c2ec860900ca0eb1129d516d85" (:priority-sha256 g)))
    (is (= (get (giraffe-entry) :entry) (:entry g)))
    (is (= (get (giraffe-entry) :focus-version) (:focus-version g)))))

(def ^:private slot-of
  {:focus-manifest (fn [r] (get-in r [:rests-on 0 :manifest]))
   :area-row (fn [r] (get-in r [:rests-on 0 :target-area]))
   :relation (fn [r] (get-in r [:rests-on 0 :relation]))
   :giraffe-entry (fn [r] (get-in r [:rests-on 1]))
   :statement (fn [r] (:statement r))
   :checkbox-rows (fn [r] (:wants r))
   :source (fn [r] (:source r))})

(deftest each-absent-part-is-a-typed-absence-in-its-slot
  (let [base (concern-record/build (parts))]
    (doseq [k (keys slot-of)]
      (let [built (concern-record/build (dissoc (parts) k))
            absent ((slot-of k) built)]
        (is (map? absent) (str k " slot stays present"))
        (is (= :absent (:status absent)) (str k " slot is a typed absence"))
        (is (:reason absent) (str k " absence carries a reason"))
        (doseq [other (remove #{k} (keys slot-of))]
          (is (= ((slot-of other) base) ((slot-of other) built))
              (str other " slot unchanged when " k " is absent")))))))

(deftest valid-rebuilds-identically-and-fails-on-any-field-change
  (let [p (parts) r (concern-record/build p)]
    (is (concern-record/valid? r p))
    (doseq [changed [(assoc-in r [:wants 0 :stated] :open)
                     (assoc-in r [:rests-on 0 :total-votes] 1)
                     (assoc-in r [:rests-on 0 :abstentions :clock-half] 0)
                     (assoc-in r [:rests-on 1 :run] "other-run")
                     (assoc r :target "M-other")
                     (assoc-in r [:statement :status] :present)
                     (assoc-in r [:source :sha256] "0000000000000000000000000000000000000000000000000000000000000000")
                     (assoc-in r [:wants 2 :line-sha256] "deadbeef")]]
      (is (not (concern-record/valid? changed p))))))

(deftest no-key-of-the-record-is-nil
  (let [nils (atom [])]
    (walk/postwalk (fn [x]
                     (when (map? x)
                       (doseq [[k v] x]
                         (when (nil? v) (swap! nils conj k))))
                     x)
                   (concern-record/build (parts)))
    (is (= [] @nils) "no nil-valued key anywhere in the record")))
