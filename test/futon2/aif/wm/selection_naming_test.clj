(ns futon2.aif.wm.selection-naming-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.mission-survivors :as survivors]
            [futon2.aif.wm.saved-name-test :as saved]
            [futon2.aif.wm.selection-naming :as naming]
            [futon2.aif.wm.selection-skim :as skim]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as fixture]))

;; WholeClickNaming.Example.before and first, after A's delivered save.
(def before (assoc fixture/input
                   :saved {"a" fixture/filled}
                   :view (fn [id]
                           (let [view ((:view fixture/input) id)]
                             (if (= "b" id) (assoc view :text saved/benefit-text) view)))))

(def later (assoc-in before [:saved "b"] saved/saved-b))

(deftest before-first
  (let [{:keys [decision naming? row]} (naming/naming-choice before)]
    (is (= before (naming/ready before)))
    (is (= :work (:kind decision)))
    (is (= 1 (:target decision)))
    (is (true? naming?))
    (is (= fixture/b row (:row decision)))))

(deftest saved-b-positive-second
  (let [{:keys [decision naming? row]} (naming/naming-choice later)
        read-input (naming/ready later)]
    (is (= (assoc-in later [:raw :roster 2] saved/named-b) read-input))
    (is (= read-input (naming/ready read-input)))
    (is (= :work (:kind decision)))
    (is (= saved/named-b (:row decision)))
    (is (= [:unrealised [saved/benefit]] (second (start/starting-hole (:start decision)))))
    (is (false? naming?))
    (is (nil? row))))

(deftest other-missions-save-does-not-change-the-roster
  (let [input (assoc-in before [:saved "b"] (assoc-in saved/saved-b [:mission :entry :id] "other"))]
    (is (= input (naming/ready input)))))

(deftest named-field
  (let [input (-> before
                  (assoc-in [:raw :roster 0 :kind] [:single "delivered"])
                  (assoc-in [:raw :roster 0 :link] "delivered")
                  (assoc-in [:raw :roster 2] saved/named-b))]
    (is (= input (naming/ready input)))
    (is (= {:decision (whole/decide input) :naming? false :row nil}
           (naming/naming-choice input)))))

(deftest awaiting-purpose
  (let [again (assoc saved/purpose-save :trail [saved/states-none saved/purpose-return
                                                     saved/states-none saved/purpose-return])
        input (assoc-in before [:saved "b"] again)]
    (is (= 1 (naming/awaiting input)))
    (is (= 0 (naming/awaiting (assoc-in input [:raw :roster 2] saved/changed-b))))
    (is (= 0 (naming/awaiting (assoc-in input [:raw :roster 2 :in-scope] false))))
    (is (= 0 (naming/awaiting (assoc-in input [:raw :roster 2 :delivered] true))))
    (is (= 0 (naming/awaiting later)))))

(deftest ordinary-and-skim-use-the-wider-field-on-main
  (let [input (-> fixture/input
                  (assoc-in [:raw :pub :candidates] ["a" "b"])
                  (assoc-in [:raw :pub :sources] [["a" fixture/pin] ["b" fixture/pin]])
                  (assoc-in [:raw :roster] [fixture/a fixture/b]))
        account (:account (run/dispose (:raw (whole/ready input))))
        choice (naming/naming-choice input)]
    (is (= fixture/a (get-in choice [:decision :row])))
    (is (false? (:naming? choice)))
    (is (= [[1 "a"] [2 "b"]]
           (mapv (fn [target] [target (:id (menu/at-target (menu/intake account) target))]) [1 2])))
    (is (= #{"a" "b"} (skim/skim-pool input)))))

(deftest rank-example-different
  ;; WholeClickSkim.RankExample.different. Removing C here projects the
  ;; ordinary candidate ledger. The published field itself is never changed.
  (let [a (assoc fixture/a :rank nil :facts [:not-ready 0 1] :extra [false false true false])
        b (assoc fixture/b :rank 1 :kind [:single "y"] :link "y")
        c (assoc fixture/b :id "c" :rank 0)
        field (fn [rows]
                (assoc fixture/input :raw
                       (assoc fixture/raw :roster rows :pub
                              (assoc (:pub fixture/raw) :candidates (mapv :id rows)
                                     :sources (mapv (juxt :id :pin) rows)))))
        wide-field (field [a b c])
        budget (survivors/work (run/code (:account (run/dispose (:raw wide-field)))))
        wide (naming/naming-choice (assoc-in wide-field [:raw :budget] budget))
        ordinary-candidates (whole/decide (assoc-in (field [a b]) [:raw :budget] budget))]
    (is (= a (get-in wide [:decision :row])))
    (is (false? (:naming? wide)))
    (is (= [[0 1] [1 3]] (mapv :pair (get-in wide [:decision :run :record :alternatives]))))
    (is (= :no-mission (:kind ordinary-candidates)))
    (is (= [[0 1] [1 2]] (mapv :pair (get-in ordinary-candidates [:run :record :alternatives]))))
    (is (= [:draw] (get-in ordinary-candidates [:run :record :outcome :refusal])))))

(deftest malformed-save-stops-selection
  (let [save (assoc-in saved/saved-b [:trail 0 1 :reviewed] false)
        refusal {:status :refused :reason :malformed-naming :id "b" :index 0}
        input (assoc-in before [:saved "b"] save)]
    (is (= refusal (naming/ready input)))
    (is (= refusal (naming/naming-choice input)))
    (is (= refusal (naming/awaiting input)))))

(deftest no-saved-link
  (let [input (assoc-in before [:saved "b"] (assoc saved/fresh-b :trail [saved/rejected]))]
    (is (= input (naming/ready input)))))
