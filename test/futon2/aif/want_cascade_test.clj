(ns futon2.aif.want-cascade-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.want-cascade :as cascade]))

(defn- entry [pattern relation judgement]
  {:pattern pattern :relation relation :judgement judgement
   :because (str pattern " because") :why "w" :test "t"})

(def ^:private record
  {:schema :wm/want-recruitment-v1 :target "M-x" :mission-sha256 "m" :library-commit "l"
   :wants [{:row 1 :row-id "M-x#r1" :recruited [(entry "a/one" "explains-why-open" "strong")
                               (entry "a/shared" "says-why-it-should-close" "moderate")]}
           {:row 2 :row-id "M-x#r2" :recruited [(entry "a/shared" "bears-against-the-plan" "strong")]}
           {:row 3 :row-id "M-x#r3" :recruited [(entry "b/alone" "says-why-it-should-close" "strong")]}
           {:row 4 :recruited [] :thin true :drafted {:id "m-x/drafted" :text "…"}}
           {:row 5 :recruited [] :thin false :drafted nil}]})

(def ^:private candidates
  ;; keyed by row-id since item 21 slice 3
  {"M-x#r1" [{:pattern "a/one" :pool "library"} {:pattern "a/shared" :pool "proposed"}]
   "M-x#r2" [{:pattern "a/shared" :pool "proposed"}]
   "M-x#r3" [{:pattern "b/alone"}]})

(deftest a-shared-regularity-pastes-two-wants-into-one-cascade
  (let [result (cascade/cascades record candidates)
        [joined alone] (:cascades result)]
    (is (= ["M-x#1+2" "M-x#3"] (mapv :id (:cascades result))))
    (is (= [1 2] (:wants joined)))
    (is (= [{:at {:want 1} :between ["a/one" "a/shared"]}
            {:at {:regularity "a/shared"} :between [1 2]}]
           (:joins joined)))
    (is (= [] (:joins alone)))
    (testing "a want with nothing recruited is not a cascade"
      (is (= [{:row 4 :thin true :drafted "m-x/drafted"} {:row 5 :thin false :drafted nil}]
             (:unserved result))))
    (testing "a pool the manifest did not record is absent, not a default"
      (is (= {:status :absent :reason :pool-not-recorded} (:pool (first (:nodes alone))))))
    (testing "scoring inputs are counts read off the nodes"
      (is (= {:id "M-x#1+2" :wants 2 :nodes 3 :explains 1 :doubts 1 :untested 3 :proposed 2 :pool-unknown 0}
             (cascade/scoring-inputs joined)))
      (is (= {:id "M-x#3" :wants 1 :nodes 1 :explains 1 :doubts 0 :untested 1 :proposed 0 :pool-unknown 1}
             (cascade/scoring-inputs alone))))))

(deftest without-a-shared-regularity-the-wants-stay-apart
  (let [apart (update record :wants (fn [wants] (assoc-in (vec wants) [1 :recruited 0 :pattern] "a/other")))]
    (is (= ["M-x#1" "M-x#2" "M-x#3"] (mapv :id (:cascades (cascade/cascades apart candidates)))))))
