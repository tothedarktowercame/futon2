(ns futon2.aif.wm.selection-naming-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click-test :as local]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-menu-test :as field-fixture]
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
    (let [ordinary (whole/decide input)
          named (naming/naming-choice input)
          wide (:decision named)]
      (is (= :ordinary (get-in ordinary [:run :mission-list])))
      (is (= :wide (get-in wide [:run :mission-list])))
      (is (= (update ordinary :run dissoc :mission-list)
             (update wide :run dissoc :mission-list)))
      (is (= {:naming? false :row nil} (dissoc named :decision))))))

(deftest awaiting-purpose
  (let [again (assoc saved/purpose-save :trail [saved/states-none saved/purpose-return
                                                     saved/states-none saved/purpose-return])
        input (assoc-in before [:saved "b"] again)]
    (is (= 1 (naming/awaiting input)))
    (is (= 0 (naming/awaiting (assoc-in input [:raw :roster 2] saved/changed-b))))
    (is (= 0 (naming/awaiting (assoc-in input [:raw :roster 2 :in-scope] false))))
    (is (= 0 (naming/awaiting (assoc-in input [:raw :roster 2 :delivered] true))))
    (is (= 0 (naming/awaiting later)))))

(deftest ordinary-skim-pool
  (let [input (-> fixture/input
                  (assoc-in [:raw :pub :candidates] ["a" "b"])
                  (assoc-in [:raw :pub :sources] [["a" fixture/pin] ["b" fixture/pin]])
                  (assoc-in [:raw :roster] [fixture/a fixture/b]))
        account (:account (run/dispose (:raw (whole/ready input))))
        choice (naming/naming-choice input)]
    (is (= fixture/a (get-in choice [:decision :row])))
    (is (false? (:naming? choice)))
    (is (= ["a"] (mapv :id (menu/candidates (menu/intake account)))))
    (is (= #{"a"} (skim/skim-pool input)))))

(deftest rank-example-different
  ;; WholeClickSkim.RankExample.different on the same publication and roster.
  (let [a (assoc fixture/a :rank nil :facts [:not-ready 0 1] :extra [false false true false])
        b (assoc fixture/b :rank 1 :kind [:single "y"] :link "y")
        c (assoc fixture/b :id "c" :rank 0)
        field (fn [rows]
                (assoc fixture/input :raw
                       (assoc fixture/raw :roster rows :pub
                              (assoc (:pub fixture/raw) :candidates (mapv :id rows)
                                     :sources (mapv (juxt :id :pin) rows)))))
        unbudgeted (field [a b c])
        budget (survivors/work (run/code (:account (run/dispose (:raw unbudgeted) :wide))))
        input (assoc-in unbudgeted [:raw :budget] budget)
        wide (naming/naming-choice input)
        ordinary-candidates (whole/decide input)]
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

(deftest mixed-unnamed-with-a-judged-list-and-no-fact
  (let [input (assoc before :conditions {"b" local/judged-list} :fact nil)
        {:keys [decision naming? row]} (naming/naming-choice input)]
    (is (= {:kind :work :row fixture/b}
           (select-keys decision [:kind :row :reason])))
    (is (true? naming?))
    (is (= fixture/b row))
    (is (= {"initial" #{"b"}} (get-in decision [:before :mission :want-of])))))

(deftest mixed-named-with-a-judged-list-and-no-fact-for-the-id
  (let [input (assoc fixture/input :conditions {"a" local/judged-list} :fact (constantly nil))
        {:keys [decision naming? row]} (naming/naming-choice input)]
    (is (= {:kind :work :row fixture/a}
           (select-keys decision [:kind :row :reason])))
    (is (false? naming?))
    (is (nil? row))
    (is (= {"initial" #{"a"}} (get-in decision [:before :mission :want-of])))))

(deftest mixed-handoff-keeps-the-callers-fact
  (let [called (atom [])
        input (assoc before :conditions {"b" local/judged-list}
                     :fact (fn [id] (swap! called conj id) "a caller-supplied fact"))
        {:keys [decision naming?]} (naming/naming-choice input)]
    (is (= ["b"] @called))
    (is (true? naming?))
    (is (= {"initial" #{"a caller-supplied fact"}}
           (get-in decision [:before :mission :want-of])))))

(deftest all-named-retains-the-missing-fact-refusal
  (let [input (-> before
                  (assoc :fact nil)
                  (assoc-in [:raw :roster 0 :kind] [:single "delivered"])
                  (assoc-in [:raw :roster 0 :link] "delivered")
                  (assoc-in [:raw :roster 2] saved/named-b))
        {:keys [decision naming? row]} (naming/naming-choice input)]
    (is (= {:kind :outside-lean :reason [:missing-fact "b"]}
           (select-keys decision [:kind :reason])))
    (is (false? naming?))
    (is (nil? row))))

(deftest benefit-required-example
  ;; SelectionBenefitRequired.Example.account and SelectionBenefitUnrealised.tag.
  (let [pub field-fixture/pub
        rows field-fixture/rs
        stated field-fixture/s
        ordinary (:account (menu/dispose pub rows stated))
        wide (:account (menu/dispose pub rows stated :wide))]
    (is (= [["a" :candidate] ["b" :no-benefit-stated] ["c" :candidate]
            ["d" :no-benefit-stated] ["e" :delivered]]
           (mapv (juxt (comp :id :row) :status) ordinary)))
    (is (= [2 1 0 0 0 2 0] (menu/counts ordinary)))
    (is (= 5 (menu/tally ordinary)))
    (is (= [[1 "a"] [2 "c"]]
           (mapv (fn [n] [n (:id (menu/at-target (menu/intake ordinary) n))]) [1 2])))
    (is (= [:candidate :candidate :candidate [:waiting "x"] :delivered] (mapv :status wide)))
    (is (= [3 1 0 0 1 0 0] (menu/counts wide)))))

(deftest alone-ordinary-selects-nothing
  ;; WholeClickUnnamed.Example.alone and SelectionBenefitRequired.revise.
  (let [input (assoc before :raw fixture/only-b)
        decision (whole/decide input)
        record (get-in decision [:run :record])]
    (is (= :no-mission (:kind decision)))
    (is (= :ordinary (get-in decision [:run :mission-list])))
    (is (= :no-benefit-stated (get-in record [:account 0 :status])))
    (is (= [] (:alternatives record)))
    (is (nil? (whole/lookup input 1)))))

(deftest alone-naming-selects-the-unnamed-mission
  (let [input (assoc before :raw fixture/only-b)
        {:keys [row naming? decision]} (naming/naming-choice input)]
    (is (= :wide (get-in decision [:run :mission-list])))
    (is (= 1 (:target decision)))
    (is (= fixture/b row))
    (is (true? naming?))))

(deftest lookup-uses-the-runs-list
  (let [unnamed (assoc fixture/b :id "a")
        named (assoc fixture/a :id "b")
        input (-> fixture/input
                  (assoc-in [:raw :pub :candidates] ["a" "b"])
                  (assoc-in [:raw :pub :sources] [["a" fixture/pin] ["b" fixture/pin]])
                  (assoc-in [:raw :roster] [unnamed named]))
        decision (whole/decide input)]
    (is (= 1 (:target decision)))
    (is (= named (:row decision) (whole/lookup input 1)))))

(deftest intended-list-is-checked
  ;; With one named row the calculations agree, so only the intentional list
  ;; distinction can reject the record. Check both directions.
  (let [raw (-> fixture/only-b (assoc :roster [saved/named-b]))
        ordinary (run/run raw)
        wide (run/run raw :wide)]
    (is (= (dissoc ordinary :mission-list) (dissoc wide :mission-list)))
    (is (:valid? (run/check raw ordinary)))
    (is (:valid? (run/check raw wide :wide)))
    (is (= :mission-list-mismatch (:reason (run/check raw wide))))
    (is (= #{:mission-list} (:failures (run/check raw ordinary :wide))))
    (is (= :mission-list-mismatch (:reason (run/check raw (dissoc ordinary :mission-list)))))))

(deftest malformed-save-precedes-malformed-preferences
  (let [input (assoc fixture/input :saved {"a" (assoc fixture/fresh :trail [[:fill]])}
                     :preferences {})
        decision (whole/decide input)]
    (is (= {:refusal [:malformed-fill "a" 0]} (:raw (whole/ready input))))
    (is (= [:layer-1 :reader [:malformed-fill "a" 0]] (:reason decision)))))

(deftest wider-stops-ordinary-still-chooses
  ;; WholeClickSkim.BudgetExample.widerStops and WholeClickUnnamed.Example.originalBudget.
  (let [input (assoc-in fixture/input [:raw :budget] 39)
        wide (naming/naming-choice input)
        ordinary (whole/decide input)
        raw (:raw (whole/ready input))]
    (is (false? (:naming? wide)))
    (is (= :no-mission (get-in wide [:decision :kind])))
    (is (= [:over-budget 120 39] (get-in wide [:decision :run :record :outcome :refusal])))
    (is (= fixture/a (:row ordinary)))
    (is (:valid? (run/check raw (:run ordinary))))
    (is (:valid? (run/check raw (get-in wide [:decision :run]) :wide)))))
