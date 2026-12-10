(ns futon2.aif.want-score-refusals-test
  "cascade-scoring piece 2: one test per refusal of the want scorer. The page
  says: where the click gives a want cascade a score it is the Lean's score
  (WantCascadeAcceptance.wantScore, acceptanceChance_eq_inclusion_exclusion);
  the click refuses on four inputs: over 20 rows (:too-many-rows,
  want-cascade-acceptance/score) and three in want-reading-policies/policies
  (:candidates-keyed-by-line, :row-id-absent, :no-want-served); above 20 rows
  the click gives no score. Each test is built from the bad input."
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.choice-facts :as choice-facts]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.want-after-selection-click-test :as click-test]
            [futon2.aif.want-cascade-acceptance :as acceptance]
            [futon2.aif.want-execution :as want-execution]
            [futon2.aif.want-reading-policies :as reading-policies]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.test-support.runner-fixture :as fixture]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)

(defn- rows [n prefix] (mapv #(str prefix "#r" %) (range n)))

(defn- apart
  "A cascade of N rows, one distinct untested pattern per row."
  [n]
  {:id (str "M#c-" n) :nodes (mapv (fn [r] {:row-id r :pattern (str "p/" r)}) (rows n "M"))})

(deftest t1-21-rows-is-refused-with-no-score
  (let [s (acceptance/score (apart 21) {})]
    (is (= 20 acceptance/max-rows))
    (is (= {:cascade-id "M#c-21" :refusal :too-many-rows :rows 21} s))
    (is (not (contains? s :G)))
    (is (not (contains? s :acceptance-chance)))))

(deftest t2-20-rows-is-scored-by-the-lean-formula
  ;; the limit itself: 2^20 subsets, about 5 s on zone (PRINTED in step 0)
  (let [s (acceptance/score (apart 20) {})
        q (:acceptance-chance s)]
    (is (= 20 (:rows s)))
    (is (not (contains? s :refusal)))
    (is (ratio? q) "exact, not a double")
    (is (= (/ 1 1048576) q) "(1/2)^20: theta 1/2 per untested pattern, every row must stand")
    (is (= 5 (:novelty s)) "20 patterns at the prior (1,1), 1/4 each")
    ;; Lean wantScore_value (WantCascadeAcceptance.lean:222) at preferences
    ;; focused 55/100, stop-the-line 5/100 gave G = -log(1/20 + q/2) - novelty.
    ;; H1 (e7cee6e29) puts C over 115: focused 11/23, stop-the-line 1/23, so
    ;; chance = 1/23 + q (11/23 - 1/23) = 1/23 + 10q/23 and
    ;; G = -log(1/23 + 10q/23) - novelty = 3.13549 - 5 = -1.86452 at
    ;; q = 2^-20 (was -2.00428). Lean wantScore_value still states 1/20 + q/2
    ;; until it is restated. want-score-flip-test compares G only by < and
    ;; has no tolerance; the Clojure takes the log of the same exact
    ;; rational, so the equality is exact.
    (is (= (- (- (Math/log (double (+ 1/23 (* 10/23 q))))) 5.0) (:G s)))))

(defn- rec [p] {:pattern p :relation "explains-why-open" :judgement "strong"
                :because "b" :why "w" :test "t"})

(def r21 (rows 21 "M-x"))
(def r2 (rows 2 "M-x2"))

(def record
  "Two cascades: 21 rows sharing p/shared21 (one connected piece), 2 rows
  sharing p/shared2."
  {:schema :wm/want-recruitment-v1 :target "M-x" :mission-sha256 "s" :library-commit "f"
   :wants (vec (concat (map-indexed (fn [i r] {:row (+ 10 i) :row-id r :recruited [(rec "p/shared21")]}) r21)
                       (map-indexed (fn [i r] {:row (+ 50 i) :row-id r :recruited [(rec "p/shared2")]}) r2)))})

(def candidates
  (merge (zipmap r21 (repeat [{:pattern "p/shared21" :pool "library"}]))
         (zipmap r2 (repeat [{:pattern "p/shared2" :pool "library"}]))))

(def header {:schema reading-policies/schema :target "M-x" :mission-sha256 "s" :library-commit "f"})

(deftest t3a-candidates-keyed-by-line
  (let [out (reading-policies/policies {:record record :candidates (assoc candidates 3 [])})]
    (is (= (assoc header :refusal :candidates-keyed-by-line :lines [3]) out))
    (is (not (contains? out :policies)))))

(deftest t3b-row-id-absent
  (let [out (reading-policies/policies
             {:record (update record :wants conj {:row 99 :recruited [(rec "p/z")]})
              :candidates candidates})]
    (is (= (assoc header :refusal :row-id-absent :rows [99]) out))
    (is (not (contains? out :policies)))))

(deftest t3c-no-want-served
  (let [out (reading-policies/policies
             {:record (assoc record :wants [{:row 1 :row-id "M-x#q" :recruited []}])
              :candidates {}})]
    (is (= (assoc header :refusal :no-want-served
                  :unserved [{:row 1 :row-id "M-x#q" :thin false :drafted nil}])
           out))
    (is (not (contains? out :policies)))))

(deftest t4a-a-21-row-cascade-stays-on-the-menu-refused-and-last
  (let [out (reading-policies/policies {:record record :candidates candidates})
        [first-p second-p :as ps] (:policies out)]
    (is (= 2 (count ps)))
    (is (= 2 (count (:wants first-p))))
    (is (number? (get-in first-p [:score :G])))
    (is (= 21 (count (:wants second-p))))
    (is (= {:cascade-id (:cascade-id second-p) :refusal :too-many-rows :rows 21} (:score second-p))
        "kept, its score the scorer's refusal, ordered after the scored policy")
    (is (nil? (want-execution/tie-at-minimum ps)) "a refused policy is never one of the tied")))

;; --- the real after-selection ---------------------------------------------------

(use-fixtures
 :each
 (fn [f]
   (debugger/detach!)
   (try
     (binding [runner/*wm-status-reporting?* false]
       (with-redefs [tripwire/observe! (fn [& _])
                     runner/refuse-on-runner-source-drift! (fn [] nil)]
         (f)))
     (finally (debugger/detach!)))))

(def ^:private click! @#'click-test/click!)
(def ^:private canonical @#'click-test/canonical)
(defn- ready [entry] {:status :cascade-ready :cascade-digest (canonical entry)})

(def wide (rows 21 "M-test-wide"))

(defn- with-wide
  "The fixture's recruitment record plus 21 rows sharing one pattern; the real
  policies is called on it. Publishing and authoring read the fixture's
  record unchanged."
  [real]
  (fn [{:keys [record candidates] :as m}]
    (real (assoc m
                 :record (update record :wants into
                                 (map-indexed (fn [i r] {:row (+ 100 i) :row-id r
                                                         :recruited [(rec "test/wide")]})
                                              wide))
                 :candidates (merge candidates
                                    (zipmap wide (repeat [{:pattern "test/wide" :pool "library"}])))))))

(deftest t4b-the-click-chooses-the-scored-cascade-and-keeps-the-refused-one
  (let [real reading-policies/policies
        plain (click! "score-refusals-plain" ready)
        c (with-redefs [reading-policies/policies (with-wide real)]
            (click! "score-refusals-wide" ready))
        after (get-in c [:record :want-selection :after-selection])
        chosen (get-in after [:entry :action :cascade-id])
        ;; the run record's after-selection keeps the menu's ids (:policy-ids);
        ;; the decision keeps every policy's id and score under the scored menu
        ids (:policy-ids after)
        menu (get-in c [:result :checkpoints :selection :judgment :controller-decision
                        choice-facts/scored-menu-key :policies])
        wide-p (first (filter #(= :too-many-rows (get-in % [:score :refusal])) menu))]
    (println "t4b after-selection status ->" (pr-str (:status after)) "chosen ->" chosen)
    (println "t4b record :policy-ids ->" (pr-str ids))
    (println "t4b decision scored menu ->" (pr-str (mapv #(update % :score select-keys [:G :refusal :rows]) menu)))
    (is (= :entry (:status after)))
    (is (= (get-in plain [:record :want-selection :after-selection :entry :action :cascade-id]) chosen)
        "the same cascade is chosen as without the wide one")
    (is (= 2 (count menu)))
    (is (some? wide-p) "the 21-row cascade is in the kept menu, with its refusal")
    (is (= {:cascade-id (:cascade-id wide-p) :refusal :too-many-rows :rows 21} (:score wide-p)))
    (is (not= (:cascade-id wide-p) chosen))
    (is (= (:cascade-id wide-p) (:cascade-id (last menu))) "ordered last")
    (is (= (mapv :cascade-id menu) ids) "the record names both, in the menu's order")))
