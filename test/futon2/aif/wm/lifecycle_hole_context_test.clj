(ns futon2.aif.wm.lifecycle-hole-context-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-hole-context :as context]
            [futon2.aif.wm.lifecycle-hole-table :as table]))

(defn- edges [rows predicate]
  (set (for [row rows target rows
             :when (predicate row (:id target))]
         [(:id row) (:id target)])))

(defn- check-waiting [rows expected]
  (is (= expected (edges rows #(context/waiting-on? rows %1 %2))))
  (is (= (set (map first expected))
         (set (map :id (filter #(context/waiting? rows %) rows))))))

(deftest apparatus-before-and-after-filling-a1
  ;; LifecycleHoleRows.Apparatus.reading, futon0 704dfd72.
  (let [file (io/file (io/resource "fixtures/wm-p1/M-mission-apparatus.md"))
        {:keys [status reading holes]} (table/read-hole-file (.getPath file))
        named #{["A2" "A1"] ["A3" "A2"] ["A4" "A1"] ["A6" "A2"]
                ["A6" "A3"] ["A7" "A9"] ["A8" "A7"] ["A9" "A1"]}
        after (update-in holes [0 :typing] assoc :kind :filled)]
    (is (= :ok status))
    (is (= "b995a10f9dcbf06a32f78ced897834408b437ac823b9912ca74611d7a230afc7"
           (:content-sha256 reading)))
    (is (= ["A1" "A2" "A3" "A4" "A5" "A6" "A7" "A8" "A9"] (mapv :id holes)))
    (is (= [[] ["A1"] ["A2"] ["A1"] [] ["A2" "A3"] ["A9"] ["A7"] ["A1"]]
           (mapv :needs holes)))
    (is (= named (edges holes context/names?)))
    (is (not-any? context/filled? holes))
    (is (= ["A1"] (mapv :id (filter context/filled? after))))
    (testing "named and start, including the set-aside A8"
      (check-waiting holes named))
    (testing "named_after and after"
      (check-waiting after (set (remove #(= "A1" (second %)) named))))
    (testing "Example.before and Example.after use the three-row subset"
      (let [three (mapv holes [0 4 8])
            updated (mapv after [0 4 8])]
        (check-waiting three #{["A9" "A1"]})
        (check-waiting updated #{})))
    (testing "cycle_ok admits a cycle and cycle_refused says both rows wait"
      (let [cycle [(assoc (first holes) :needs ["A9"]) (last holes)]]
        (check-waiting cycle #{["A1" "A9"] ["A9" "A1"]})))))

(deftest absent-empty-and-set-aside
  (let [text (str "## Breadcrumbs\n"
                  "### Breadcrumb A — untyped — absent\nResolver: agent reader\nScope: in scope\n"
                  "### Breadcrumb B — filled — aside\nResolver: operator\nScope: set aside\n"
                  "Statement: done\nNeeds: none\n"
                  "### Breadcrumb C — untyped — dependent\nResolver: agent reader\nScope: in scope\n"
                  "Needs: B\n")
        {:keys [status holes]} (table/read-hole-table {:path "unit" :text text})
        [a b c] holes]
    (is (= :ok status))
    (is (nil? (:needs a)))
    (is (= [] (:needs b)))
    (is (not (context/filled? b)))
    (is (not (context/names? a "B")))
    (is (not (context/names? b "B")))
    (is (context/names? c "B"))
    (is (not (context/waiting-on? [c] c "B")))
    (check-waiting holes #{["C" "B"]})))

(deftest live-rows-have-the-context-shape
  (doseq [name ["M-mission-apparatus.md" "M-mission-bookkeeping.md"]
          :let [path (io/file (System/getProperty "user.home") "code" "futon0" "holes" "missions" name)
                {:keys [status holes]} (table/read-hole-file (str path))]]
    (is (= :ok status))
    (is (vector? holes))
    (doseq [row holes]
      (is (contains? row :needs))
      (is (or (nil? (:needs row)) (and (vector? (:needs row)) (every? string? (:needs row)))))
      (is (boolean? (context/filled? row)))
      (is (boolean? (context/waiting? holes row)))
      (doseq [id (:needs row)]
        (is (boolean? (context/names? row id)))
        (is (boolean? (context/waiting-on? holes row id)))))))
