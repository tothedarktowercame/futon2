(ns futon2.aif.wm.lifecycle-hole-choice-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.action :as action]
            [futon2.aif.generic.transcendental :as trans]
            [futon2.aif.wm.lifecycle-hole-candidates :as candidates]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-counts-test :as counts-test]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as examples]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]
            [futon2.aif.wm.lifecycle-write-back-test :as copies]))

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
    (doseq [[m law] [[four [4/23 3/46 1/92]]
                     [nine [3/46 4/23 1/92]]
                     [returning [1/92 1/92 21/92]]]]
      (is (= (mapcat #(repeat 4 %) law) (:predicted m)))
      (is (= 1 (reduce + (:predicted m)))))
    (is (not= (:predicted four) (:predicted nine)))
    (is (= four (choice/model post aliases habit #{:nine})))
    (is (nil? (model #{:four :nine})))
    (is (nil? (model #{:one})))
    (is (nil? (choice/model post pin {#{:four} 0} #{:four})))
    (is (nil? (choice/risk (:fuel provisional/settings) (model #{:four :nine}))))
    (is (nil? (choice/weight (:fuel provisional/settings) (:beta provisional/settings) habit #{:four :nine} nil)))))

(deftest risks-match-the-lean-formulas
  (let [{:keys [post pin]} (fixture readings)
        {:keys [models risks]} (choice/choice post pin equal)
        four (risks #{:four}) nine (risks #{:nine}) returning (risks #{})]
    (doseq [[unit terms] [[#{:four} [[4/23 15/23] [12/23 60/23] [6/23 45/46] [1/23 15/92]]]
                          [#{:nine} [[3/46 45/184] [9/46 45/46] [16/23 60/23] [1/23 15/92]]]
                          [#{} [[1/92 15/368] [7/92 15/92] [21/23 315/92]]]]]
      (let [expected (counts-test/log-sum terms)
            direct (choice/risk (:fuel provisional/settings) (models unit))]
        (is (<= (:lo direct) (:lo expected) (:hi expected) (:hi direct)))
        (is (= (select-keys direct [:lo :hi]) (select-keys (risks unit) [:lo :hi])))
        (is (< (- (:hi direct) (:lo direct)) 1/1000000000000000000))))
    (is (< (:hi four) (:lo nine) (:hi nine) (:lo returning)))
    (let [gap (trans/add-interval nine (trans/negate-interval four))
          expected (counts-test/log-sum [[5/46 4]])]
      (is (<= (:lo gap) (:lo expected) (:hi expected) (:hi gap))))))

(deftest attempt-and-return-read-the-settings-cost-mass
  (let [{:keys [post pin]} (fixture readings)
        mass {:low 1/2 :medium 1/4 :high 1/8 :over-budget 1/8}]
    (with-redefs [provisional/settings (assoc provisional/settings :cost-mass mass)]
      (let [models (:models (choice/choice post pin equal))]
        (is (= [31/92 4/23 17/184 17/184] (take 4 (:predicted (models #{:four})))))
        (is (= [41/92 21/92 11/92 11/92] (take-last 4 (:predicted (models #{})))))))))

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
  ;; The supplied weight of three exceeds exp(5/46 * log(4)).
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
        (is (not-any? #(contains? result %) [:tied :tie-rule]))
        (is (= winner (:unit result)))
        (is (= (if (empty? winner) :return :attempt) (:action result)))
        (is (= [1 1] (:beta-bracket result)))
        (when (zero? (get handed #{:nine} 1))
          (is (= {:lo 0 :hi 0} (get-in result [:masses #{:nine}])))
          (is (nil? (get-in result [:models #{:nine}]))))
        (when (= label "biased")
          (let [w #(choice/weight (:fuel provisional/settings) (:beta provisional/settings) handed % (get-in result [:risks %]))]
            (is (< (:hi (w #{:four})) (:lo (w #{:nine}))))))))))

(defn tied-text []
  (str/replace (examples/post-text) #"(?s)(### Breadcrumb A[49] — .*?Belief: )1/2" "$13/4"))

(defn swapped-text []
  (str/replace-first (tied-text)
                     #"(?s)(### Breadcrumb A4 — .*?)(### Breadcrumb A5 — .*?)(### Breadcrumb A9 — .*?)(?=### The first choice)"
                     "$3$2$1"))

(deftest tied-attempts-are-both-maximal
  (doseq [[text winner] [[(tied-text) #{:four}] [(swapped-text) #{:nine}]]]
    (copies/with-copy text
      (fn [path]
        (let [table (p1/read-hole-file path)
              result (choice/choice table (examples/pin-for path) equal)
              active (:trial result)
              units (get-in active [:model :actions])]
          (is (= :selected (:status result)))
          (is (= :attempt (:action result)))
          (is (= winner (:unit result) (:unit (::choice/source (meta result)))))
          (is (= :file-order (:tie-rule result)))
          (is (= :certified-equal-signatures (:witness result)))
          (is (= #{#{:four} #{:nine}} (set (:tied result))))
          (is (= (mapv units (get-in active [:action :actions])) (:tied result)))
          (is (= (zipmap units (:G active)) (:risks result)))
          (is (= (zipmap units (get-in active [:action :masses])) (:masses result)))
          (is (< (get-in result [:masses #{} :hi]) (get-in result [:masses #{:four} :lo]))))))))

(deftest attempt-precedes-return-only-on-a-certified-tie
  (let [{:keys [post pin]} (fixture readings)
        units [#{} #{:four}]
        handed (zipmap units [1 1])
        result (choice/choice post pin handed)
        certificate (action/select-action (vec (repeat 2 {:lo 1/2 :hi 1/2})))
        projected (#'choice/decision post (:models result) units certificate)]
    (is (= #{:four} (:unit result)))
    (is (not-any? #(contains? result %) [:tied :tie-rule]))
    (is (= :exact-equal-masses (:witness certificate)))
    (is (= #{:four} (:unit projected)))
    (is (= units (:tied projected)))
    (is (= :file-order (:tie-rule projected)))))

(deftest invalid-and-degenerate-beliefs-refuse-the-candidate
  (doseq [[q reason] [[0 :degenerate-hole-belief] [1 :degenerate-hole-belief]
                      [-1/4 :invalid-hole-belief] [5/4 :invalid-hole-belief]
                      [0.5 :invalid-hole-belief]]]
    (let [{:keys [post pin]} (fixture {"A4" q})
          refusal {:status :refused :reason reason :hole-id "A4"}]
      (is (= refusal (choice/model post pin habit #{:four})))
      (is (= {:status :refused :reason :unmodelled-candidate :refused {#{:four} refusal}}
             (choice/choice post pin habit))))))

(deftest written-belief-is-the-only-claim
  (let [{:keys [post pin]} (fixture {})
        unit #{:four}
        model (choice/model post pin habit unit)
        absent (update-in post [:holes 3] dissoc :belief)
        refusal {:status :refused :reason :no-hole-belief :hole-id "A4"}]
    (is (= 1/2 (get-in post [:holes 3 :belief])))
    (is (= (mapcat #(repeat 4 %) [11/92 11/92 1/92]) (:predicted model)))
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
      (cond
        (nil? (:belief row)) (is (= :no-hole-belief (:reason model)))
        (#{0 1} (:belief row)) (is (= :degenerate-hole-belief (:reason model)))
        :else
        (let [{:keys [start-strength start-floor cost-mass observations]} provisional/settings
              low (get (zipmap observations (:predicted model)) [:passing-witness :low])]
          (is (= (/ (+ (* start-strength (:belief row) (:low cost-mass)) start-floor)
                    (+ start-strength (* 12 start-floor)))
                 low)))))))
