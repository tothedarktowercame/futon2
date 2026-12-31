(ns futon2.aif.wm.plan-typing-choice-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.efe :as efe]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-first-fit-test :as fixture]
            [futon2.aif.wm.plan-typing-choice :as choice]))

;; SituatedTypingChoice.Example.trial, wanted and LifecycleFirstFit.Example.two.
(def input {:mission fixture/two :text fixture/text :trail [] :catalogue fixture/catalogue
            :wanted #{0 1} :prior choice/settled :reader choice/reader})
(def single (assoc input :catalogue [fixture/pattern]))
(def hand [[:hand-over] [:hand-over]])
(defn add [i] [[:add-square i] [:hand-over]])

(defn- encloses? [{:keys [lo hi]} expected]
  (and (<= (double lo) expected (double hi)) (< (double (- hi lo)) 1e-9)))

(defn- by-plan [result]
  (into {} (map (juxt :plan identity)) (:plans result)))

(deftest scores
  ;; Example.price, scores, strict, handAllowed and exampleWins.
  ;; 2 log 46080 and log 23040 - .9 log .9 - .1 log .1 + log 46080.
  ;; The masses are the authors' calculation, not Lean theorems.
  (let [result (choice/choose input)
        plans (by-plan result)
        allowed (filter :allowable? (:plans result))]
    (is (= [232 41 16] [(:states result) (:outcomes result) (count plans)]))
    (is (= 1/46080 (:price result)))
    (is (= 41/46080 (:retained-mass result)))
    (is (= #{hand (add 0) (add 1) (add 2)} (set (map :plan allowed))))
    (is (= #{[:add-square 0] [:add-square 1] [:add-square 2]} (:selected result)))
    (is (encloses? (:full-g (plans hand)) 21.476268590739547))
    (is (encloses? (:mass (plans hand)) 0.18744829589619033))
    (doseq [i (range 3)]
      (let [typing (plans (add i))]
        (is (encloses? (:full-g typing) 21.10820438357105))
        (is (encloses? (:mass typing) 0.2708505680346032))
        (is (= (:full-g (plans (add 0))) (:full-g typing)))
        (is (< (get-in typing [:full-g :hi]) (get-in plans [hand :full-g :lo])))))
    (is (every? #(= {:lo 0 :hi 0} (:mass %)) (remove :allowable? (:plans result))))
    (is (= :valid (get-in result [:certificate :run])))
    (is (= 0 (get-in result [:record :stop])))
    (is (= :selected-tied (get-in result [:record :step 0 :engine-action :status])))))

(deftest one-pattern
  ;; Example.strict for the uniform fit prior. Author-calculated masses.
  (doseq [[prior states] [[choice/settled 12] [choice/uniform 24]]]
    (let [result (choice/choose (assoc single :prior prior))
          plans (by-plan result)]
      (is (= states (:states result)))
      (is (= [:add-square 0] (:selected result)))
      (is (encloses? (:mass (plans (add 0))) 0.5909911399551355))
      (is (encloses? (:mass (plans hand)) 0.40900886004486453))
      (is (< (get-in plans [(add 0) :full-g :hi]) (get-in plans [hand :full-g :lo])))
      (is (= :valid (get-in result [:certificate :run]))))))

(deftest kept-preference
  ;; ClosedTrialScores.hard. The kept preference is canonical, with
  ;; the same value at every outcome of the retained alphabet.
  (let [model (choice/model single)]
    (is (= 7/5760 (:retained-mass model)))
    (is (= (vec (repeat 7 1/7)) (first (:C model))))
    (is (= 1 (reduce + (first (:C model)))))))

(deftest product-and-restriction
  ;; channelValues, likelihood, preference and ClosedTrialScores.hard.
  ;; A one-fact case has 2 starts, 12 partials, 4 x 4 verdicts, 3 adequacy
  ;; values. Half the starts double their weight. Seven outcomes survive.
  (let [entry (assoc fixture/pattern :square {:if #{} :however #{0} :because #{} :then #{0}}
                     :cite {0 {:start-byte 0 :end-byte 11}})
        case (assoc single :mission (assoc fixture/mission :want-of {"initial" #{0}})
                    :wanted #{0} :catalogue [entry])
        full (choice/model case :full)
        kept (choice/model case)
        shift (real/scale-interval 2 (real/ln-interval 12 1728/7))]
    (is (= [1152 7] (mapv (comp count :observations) [full kept])))
    (is (= 7/1728 (:retained-mass kept)))
    (is (= (vec (repeat 7 1/7)) (first (:C kept))))
    (is (= #{1/1728 1/864} (set (first (:C full)))))
    (is (= #{[1] [1/10 9/10]} (set (map #(vec (sort (filter pos? %))) (:A kept)))))
    (doseq [policy (get-in kept [:E :policies])]
      (let [g-full (efe/horizon-efe 12 full policy 0)
            g-kept (efe/horizon-efe 12 kept policy 0)
            shifted (real/add-interval g-kept shift)]
        (is (<= (:lo shifted) (:hi g-full)))
        (is (<= (:lo g-full) (:hi shifted)))
        (is (< (double (- (:hi shifted) (:lo shifted))) 1e-9))))))

(deftest good-and-masked
  ;; LifecycleFirstFit.good, noPair, allowable and handAllowed. Indices
  ;; 0 and 2 have different rows but the same THEN. Indices 0 and 1
  ;; have the same row. Partial overlap alone is permitted.
  (let [eligible (get (choice/model input) :eligibility)
        overlap (assoc-in fixture/catalogue [2 :square :then] #{1 2})]
    (is (false? (choice/good? fixture/catalogue eligible #{0 2} #{})))
    (is (false? (choice/good? fixture/catalogue eligible #{0 1} #{})))
    (is (choice/good? overlap eligible #{0 2} #{})))
  (doseq [case [(assoc single :mission fixture/typed-two)
                (assoc single :trail [fixture/refused])]]
    (let [result (choice/choose case)]
      (is (= [:hand-over] (:selected result)))
      (is (= [hand] (mapv :plan (filter :allowable? (:plans result)))))
      (is (= {:lo 1 :hi 1} (:mass ((by-plan result) hand))))
      (is (= :valid (get-in result [:certificate :run]))))))

(deftest certificate
  (let [result (choice/choose single)
        record (:record result)]
    (is (choice/check single result))
    (is (= :valid (:run (engine/check-record record))))
    (doseq [edited [(update-in record [:step 0 :G 1] inc)
                    (assoc-in record [:step 0 :C 0 0] 1)]]
      (is (not= :valid (:run (engine/check-record edited))))
      (is (false? (choice/check single (assoc result :record edited)))))))
