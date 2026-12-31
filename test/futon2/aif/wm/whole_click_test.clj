(ns futon2.aif.wm.whole-click-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.benefit-observations :as observations]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.whole-click :as whole]))

;; WholeClick.Example.raw, account, input3 and x.
(def pin {:path "file" :sha256 "hash"})
(def a {:id "a" :link "x" :needs [] :delivered false :in-scope true
        :pin pin :facts [:ready 0 0] :rank 2 :kind [:single "x"]
        :extra [false false false false] :reach 1})
(def b {:id "b" :link nil :needs [] :delivered false :in-scope true
        :pin pin :facts nil :rank nil :kind :none
        :extra [false false false false] :reach 1})
(def e {:id "e" :link nil :needs [] :delivered true :in-scope true
        :pin pin :facts [:ready 0 0] :rank 4 :kind :none
        :extra [false false false false] :reach 1})
(def raw
  {:pub {:ref {:path "run" :sha256 "hash"} :candidates ["e" "a" "b"]
         :sources [["a" pin] ["b" pin] ["e" pin]]}
   :roster [e a b] :stated (constantly false) :records [] :slice ["slice" 1] :unread-count 7
   :store (constantly nil) :promised (constantly false) :kernel observations/pending-reading
   :focus 1 :relation (fn [_ _] :focus) :preference [11/23 7/23 1/23 1/23 3/23]
   :temperature 1 :draw nil :budget 39})
(def reading {:source pin :content-sha256 "hash" :receipt "receipt"})
(def input {:raw raw :text (constantly reading) :saved {}})
(def x {:id "a" :text reading :benefits [:single "x"]})
(def fresh
  {:mission {:entry {:id "a" :link [:single "x"] :needs [] :delivered false :in-scope true}
             :rows [{:hole {:id "initial" :place {:reading reading :span [0 0]}
                            :resolver {:kind :agent :identity "agent"} :typing {:kind :untyped}}
                     :scope :in-scope :needs [] :belief 1/2}]
             :stated #{} :want-of {"initial" #{:unit}}}
   :trail []})

(defn encloses? [{:keys [lo hi]} expected]
  (and (<= (double lo) expected (double hi)) (< (double (- hi lo)) 1e-10)))

(deftest fixture-decision
  ;; disposed3, profile3, shape, pairs3, cost3, score3, result3, found3,
  ;; handoff, chosen_is_layer1 and no_benefit_today.
  (let [read-ids (atom [])
        result (whole/decide (assoc input :text #(do (swap! read-ids conj %) reading)))
        record (get-in result [:run :record])]
    (is (= ["a"] @read-ids))
    (is (= {:kind :work :target 1 :row a :start x :before fresh :action [:type-hole "initial"]}
           (select-keys result [:kind :target :row :start :before :action])))
    (is (= :valid (get-in result [:decision :certificate :run])))
    (is (= a (whole/lookup input 1)))
    (is (nil? (whole/lookup input 2)))
    (is (= [{:row a :status :candidate :remaining ["x"]}
            {:row b :status :no-benefit-stated :remaining []}
            {:row e :status :delivered :remaining []}] (:account record)))
    (is (= [1 1 0 0 0 1 0] (:counts record)))
    (is (= [[[0] [1]]] (:profiles record)))
    (is (= [[:only-what-can-start-now]] (mapv :patterns (:rows record))))
    (is (= [[0 1]] (mapv :pair (:alternatives record))))
    (is (= [24 15 39] ((juxt :original :added :budget) record)))
    (is (= [:prior 3/5] (get-in record [:alternatives 0 :reading])))
    (is (encloses? (get-in record [:alternatives 0 :g]) 0.7737453852408709))
    (is (encloses? (:stop-g record) 2.03688192726104))
    (is (= {:outcome :chosen :receipt [39 39] :alternative [1 [0]] :indices #{0}
            :tied #{[1 [0]]} :used nil} (:outcome record)))
    (is (= 1 (run/selected (:run result))))))

(deftest ordered-failures
  ;; WholeClick.decide. Missing target is unreachable through a consistent run.
  (let [bad (assoc reading :content-sha256 "stale")
        empty-set (assoc a :kind [:set []])
        unpinned (assoc a :pin nil)
        wrong {"a" (assoc-in fresh [:mission :entry :id] "b")}
        result (run/run raw)]
    (is (= {:kind :error :run result :why [:missing-target 2]}
           (whole/decision-for-target input result 2)))
    (doseq [[row text store failure]
            [[empty-set reading {} :empty-set]
             [unpinned reading {} :missing-pin]
             [a bad {} :stale-reading]
             [a (assoc-in reading [:source :path] "elsewhere") {} :stale-reading]
             [a reading wrong :wrong-saved-id]
             [(assoc empty-set :pin nil) bad wrong :empty-set]
             [unpinned bad wrong :missing-pin]
             [a bad wrong :stale-reading]]]
      (is (= {:kind :error :why [failure "a"]} (whole/row-to-start row text store))))
    (is (= {:kind :error :run result :why [:wrong-saved-id "a"]}
           (whole/decide (assoc input :saved wrong))))
    (is (= {:kind :error :run result :why [:stale-reading "a"]}
           (whole/decide (assoc input :text (constantly bad)))))
    (is (= :work (:kind (whole/row-to-start a (assoc reading :receipt "other") {}))))))
