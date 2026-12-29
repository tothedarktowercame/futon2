(ns futon2.aif.wm.lifecycle-hole-choice-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.transcendental :as trans]
            [futon2.aif.wm.lifecycle-hole-candidates :as candidates]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]))

(defn fixture [claims]
  (let [path (.getPath (io/file (io/resource "fixtures/wm-p1/M-mission-apparatus.md")))
        table (p1/read-hole-file path)
        pin {:reading (:reading table)
             :owner {:one "A1" :two "A2" :three "A3" :four "A4" :five "A5" :nine "A9"}}
        post (assoc-in table [:holes 0 :typing :kind] :filled)]
    (is (= "b995a10f9dcbf06a32f78ced897834408b437ac823b9912ca74611d7a230afc7"
           (get-in table [:reading :content-sha256])))
    ;; Lean Example.readings supplies these independently of the fixture text.
    {:pin pin
     :post (update post :holes
                   (fn [rows]
                     (mapv (fn [row]
                             (if (contains? claims (:id row))
                               (assoc row :belief (claims (:id row)))
                               row))
                           rows)))}))

(def readings {"A4" 3/4 "A9" 1/4})
(def habit {#{:four} 1 #{:nine} 1})
(def equal (assoc habit #{} 1))

(deftest model-laws-and-ownership
  (let [{:keys [post pin]} (fixture readings)
        model #(choice/model post pin habit %)
        four (model #{:four})
        nine (model #{:nine})
        returning (model #{})
        aliases (assoc pin :owner (constantly "A4"))]
    (is (= 12 (count (set (:observations provisional/settings)))))
    (is (= ["A4" "A9" nil] (mapv :hole [four nine returning])))
    (doseq [[m law] [[four {[:passing-witness :low] 3/4 [:recorded-mismatch :high] 1/4}]
                     [nine {[:passing-witness :low] 1/4 [:recorded-mismatch :high] 3/4}]
                     [returning {[nil :low] 1}]]]
      (is (= (mapv #(get law % 0) (:observations provisional/settings)) (:predicted m)))
      (is (= 1 (reduce + (:predicted m)))))
    (is (not= (:predicted four) (:predicted nine)))
    (is (= four (choice/model post aliases habit #{:nine})))
    (is (nil? (model #{:four :nine})))
    (is (nil? (model #{:one})))
    (is (nil? (choice/model post pin {#{:four} 0} #{:four})))
    (is (nil? (choice/risk (:fuel provisional/settings) (model #{:four :nine}))))
    (is (nil? (choice/weight (:fuel provisional/settings) (:beta provisional/settings) habit #{:four :nine} nil)))))

(defn- lean-g [q]
  (trans/add-interval
   (trans/scale-interval q (trans/ln-interval (:fuel provisional/settings) (/ q 4/15)))
   (trans/scale-interval (- 1 q) (trans/ln-interval (:fuel provisional/settings) (/ (- 1 q) 1/15)))))

(deftest risks-match-the-lean-formulas
  (let [{:keys [post pin]} (fixture readings)
        {:keys [models risks]} (choice/choice post pin equal)
        four (risks #{:four}) nine (risks #{:nine}) returning (risks #{})]
    (doseq [[unit expected] [[#{:four} (lean-g 3/4)]
                             [#{:nine} (lean-g 1/4)]
                             [#{} (trans/ln-interval (:fuel provisional/settings) 15)]]]
      (let [actual (risks unit)
            direct (choice/risk (:fuel provisional/settings) (models unit))]
        (is (= (select-keys direct [:lo :hi]) (select-keys actual [:lo :hi])))
        (is (<= (:lo actual) (:lo expected) (:hi expected) (:hi actual)))
        (is (< (- (:hi actual) (:lo actual)) 1/1000000000000000000))))
    (is (< (:hi four) (:lo nine) (:hi nine) (:lo returning)))
    (is (= (select-keys returning [:lo :hi])
           (select-keys (choice/risk (:fuel provisional/settings) (choice/attempt {:id "A4" :belief 0})) [:lo :hi])))
    (is (< (:hi (choice/risk (:fuel provisional/settings) (choice/attempt {:id "A4" :belief 1}))) (:lo returning)))))

(deftest preference-cell-changes-the-risk
  (let [{:keys [post pin]} (fixture readings)
        unit #{:four}
        before (get-in (choice/choice post pin equal) [:risks unit])]
    (with-redefs [provisional/settings (assoc-in provisional/settings [:preference 0] 1)]
      (let [result (choice/mission-step post pin equal)
            after (get-in result [:risks unit])
            direct (choice/risk (:fuel provisional/settings) (get-in result [:models unit]))]
        (is (< (:hi before) (:lo after)))
        (is (= (select-keys direct [:lo :hi]) (select-keys after [:lo :hi])))))))

(deftest choice-examples
  ;; G(1/4) - G(3/4) = log(2), so Lean's exp(difference) + 1 is exactly 3.
  (doseq [[label claims handed winner]
          [["chosen" readings equal #{:four}]
           ["swapped" {"A4" 1/4 "A9" 3/4} equal #{:nine}]
           ["biased" readings (assoc equal #{:nine} 3) #{:nine}]
           ["excluded" readings (assoc equal #{:nine} 0) #{:four}]
           ["return" readings {#{} 1} #{}]]]
    (testing label
      (let [{:keys [post pin]} (fixture claims)
            result (choice/choice post pin handed)]
        (is (= :selected (:status result)))
        (is (= winner (:unit result)))
        (is (= (if (empty? winner) :return :attempt) (:action result)))
        (is (= [1 1] (:beta-bracket result)))
        (when (zero? (get handed #{:nine} 1))
          (is (= {:lo 0 :hi 0} (get-in result [:masses #{:nine}])))
          (is (nil? (get-in result [:models #{:nine}]))))
        (when (= label "biased")
          (let [w #(choice/weight (:fuel provisional/settings) (:beta provisional/settings) handed % (get-in result [:risks %]))]
            (is (< (:hi (w #{:four})) (:lo (w #{:nine}))))))))))

(deftest tied-attempts-are-both-maximal
  (let [{:keys [post pin]} (fixture {"A4" 3/4 "A9" 3/4})
        result (choice/choice post pin equal)]
    (is (= :selected-tied (:status result)))
    (is (= :certified-equal-signatures (:witness result)))
    (is (= #{#{:four} #{:nine}} (set (:units result))))
    (is (< (get-in result [:masses #{} :hi]) (get-in result [:masses #{:four} :lo])))))

(deftest written-belief-is-the-only-claim
  (let [{:keys [post pin]} (fixture {})
        unit #{:four}
        model (choice/model post pin habit unit)
        absent (update-in post [:holes 3] dissoc :belief)
        refusal {:status :refused :reason :no-hole-belief :hole-id "A4"}]
    (is (= 1/2 (get-in post [:holes 3 :belief])))
    (is (= 1/2 (get (zipmap (:observations provisional/settings) (:predicted model)) [:passing-witness :low])))
    (is (= refusal (choice/model absent pin habit unit)))
    (is (= {unit refusal} (:refused (choice/choice absent pin equal))))
    (is (nil? (choice/risk (:fuel provisional/settings) refusal)))))

(deftest live-workable-rows-use-their-own-beliefs
  (doseq [mission ["apparatus" "bookkeeping"]
          :let [table (p1/read-hole-file
                       (str "/home/joe/code/futon0/holes/missions/M-mission-" mission ".md"))]
          :when (= :ok (:status table))
          row (:holes table)
          :when (candidates/workable? (:holes table) row)]
    (let [model (choice/attempt row)]
      (if (contains? row :belief)
        (is (= (:belief row) (get (zipmap (:observations provisional/settings) (:predicted model))
                                  [:passing-witness :low])))
        (is (= :no-hole-belief (:reason model)))))))
