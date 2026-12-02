(ns futon2.aif.mission-checkbox-rows-test
  "Stop 1 of E-interpret-at-the-click: a mission's checklist as rows with
   their states, ticked and unticked, matching the sealed concern record."
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.mission-hole-wants :as mhw]))

(def ^:private mission-fixture
  "test/resources/e-interpret-at-the-click/M-typed-memories-at-405217622.md")

(def ^:private sealed-path
  "holes/labs/E-interpret-at-the-click/stop-1a-concern-M-typed-memories.edn")

(def ^:private mission-sha256
  "13398bac747d23631c659e1e55695802032b08c40da6ee1c82d9897b2536f515")

(def ^:private sealed-concern
  (edn/read-string (slurp sealed-path)))

(defn- sha256 [^String s]
  (let [d (java.security.MessageDigest/getInstance "SHA-256")]
    (apply str (map #(format "%02x" %) (.digest d (.getBytes s "UTF-8"))))))

(defn- mission-text []
  (slurp mission-fixture))

(deftest fixture-is-the-mission-at-405217622
  (is (.startsWith (sha256 (mission-text)) "13398bac747d2363"))
  (is (= mission-sha256 (sha256 (mission-text)))))

(deftest six-rows-with-states-in-document-order
  (let [rows (mhw/checkbox-rows "M-typed-memories" (mission-text))]
    (is (= 6 (count rows)))
    (is (= [84 85 86 87 88 89] (mapv :line rows)))
    (is (= [:ticked :ticked :open :ticked :open :open] (mapv :stated rows)))))

(deftest each-line-sha256-matches-the-sealed-concern
  (let [rows (mhw/checkbox-rows "M-typed-memories" (mission-text))
        sealed (mapv #(select-keys % [:line :line-sha256]) (:wants sealed-concern))]
    (is (= sealed (mapv #(select-keys % [:line :line-sha256]) rows)))
    (is (= (mapv :line-sha256 sealed) (mapv :line-sha256 rows)))))

(deftest open-row-ids-equal-current-checkboxes-ids
  (let [text (mission-text)
        rows (filterv #(= :open (:stated %)) (mhw/checkbox-rows "M-typed-memories" text))
        holes (mhw/current-checkboxes "M-typed-memories" text)]
    (is (= (mapv :id holes) (mapv :id rows)))
    (is (= 3 (count rows)))))

(deftest a-ticked-row-is-reported-but-yields-no-want
  (let [text "- [x] done thing\n- [ ] open thing\n"
        rows (mhw/checkbox-rows "M-typed-memories" text)
        boxes (mhw/current-checkboxes "M-typed-memories" text)]
    (is (= 2 (count rows)))
    (is (= :ticked (:stated (first rows))))
    (is (= "done thing" (subs (:text (first rows)) 6)))
    (is (= 1 (count boxes)))
    (is (some #(= (:text %) "- [ ] open thing") boxes))))

(deftest no-checkboxes-yields-no-rows
  (is (= [] (mhw/checkbox-rows "M-typed-memories" "# A mission\n\nSome prose, no boxes.\n"))))
