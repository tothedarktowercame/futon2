(ns futon2.aif.wm.lifecycle-hole-context-lean-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-hole-context :as context]))

;; The context predicates read only these fields of the apparatus rows.
;; LifecycleHoleRows.Apparatus.reading at 6c69a2b116, futon0 704dfd72.
(def apparatus
  [{:id "A1" :scope :in-scope :typing {:kind :typed} :needs []}
   {:id "A2" :scope :in-scope :typing {:kind :untyped} :needs ["A1"]}
   {:id "A3" :scope :in-scope :typing {:kind :untyped} :needs ["A2"]}
   {:id "A4" :scope :in-scope :typing {:kind :typed} :needs ["A1"]}
   {:id "A5" :scope :set-aside :typing {:kind :untyped} :needs []}
   {:id "A6" :scope :in-scope :typing {:kind :untyped} :needs ["A2" "A3"]}
   {:id "A7" :scope :in-scope :typing {:kind :untyped} :needs ["A9"]}
   {:id "A8" :scope :set-aside :typing {:kind :untyped} :needs ["A7"]}
   {:id "A9" :scope :in-scope :typing {:kind :typed} :needs ["A1"]}])

(deftest apparatus-before-and-after-filling-a1
  ;; 6c69a2b116 LifecycleHoleContextTable.named, named_after, start, after,
  ;; cycle_refused and LifecycleHoleContext.Example.before, after.
  (let [after (assoc-in apparatus [0 :typing :kind] :filled)
        three [(first apparatus) (get apparatus 4) (last apparatus)]
        updated (assoc three 0 (first after))
        cycle [(assoc (first apparatus) :needs ["A9"]) (last apparatus)]]
    (is (not-any? context/filled? apparatus))
    (is (= ["A1"] (mapv :id (filter context/filled? after))))
    (doseq [row apparatus target apparatus]
      (let [id (:id target)
            named (boolean (some #{id} (:needs row)))]
        (is (= named (context/names? row id) (context/waiting-on? apparatus row id)))
        (is (= (and named (not= "A1" id)) (context/waiting-on? after row id)))))
    (doseq [row apparatus :when (= :in-scope (:scope row))]
      (is (= (= "A1" (:id row)) (not (context/waiting? apparatus row))))
      (is (= (contains? #{"A1" "A2" "A4" "A9"} (:id row))
             (not (context/waiting? after row)))))
    (is (context/waiting-on? three (last three) "A1"))
    (is (not (context/waiting? updated (last updated))))
    (doseq [row cycle]
      (is (context/waiting? cycle row))
      (is (not (context/filled? row))))))

(deftest absent-empty-and-set-aside
  ;; 6c69a2b116 LifecycleHoleContext.Names, Filled, WaitingOn, waits_while_aside.
  (let [a {:id "A" :scope :in-scope :typing {:kind :untyped} :needs nil}
        b {:id "B" :scope :set-aside :typing {:kind :filled} :needs []}
        c {:id "C" :scope :in-scope :typing {:kind :untyped} :needs ["B"]}]
    (is (not (context/filled? b)))
    (is (not (context/names? a "B")))
    (is (not (context/names? b "B")))
    (is (context/names? c "B"))
    (is (not (context/waiting-on? [c] c "B")))
    (is (context/waiting-on? [a b c] c "B"))
    (is (context/waiting? [a b c] c))))
