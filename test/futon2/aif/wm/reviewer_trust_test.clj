(ns futon2.aif.wm.reviewer-trust-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.likelihood-precision :as engine]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.wm.reviewer-table :as table]
            [futon2.aif.wm.reviewer-table-test :as fixtures]
            [futon2.aif.wm.reviewer-trust :as trust]))

(def options {:delta 3/100 :delta-l 3/1000 :exponent-bound 1 :n 1024
              :fuel 12 :epsilon 1/5 :bisect-fuel 12})
(def pass (first (table/from-save fixtures/pass-save)))
(def fault (first (table/from-save fixtures/fault-save)))
(def after (delay (trust/carry trust/provisional table/seed (trust/initial trust/provisional)
                               [fault] options)))

(defn- point [p] {:lo p :hi p})
(defn- spans? [interval x]
  (and (number? (:lo interval)) (number? (:hi interval))
       (<= (:lo interval) x (:hi interval))))

(deftest at-one-today-at-zero-and-zero-posterior
  (let [c (fixtures/audit-counts)]
    (is (= [[9/10 1/10] [1/10 9/10]] (trust/reviewer table/seed)))
    (doseq [b [true false] a [true false]]
      (let [v (if a :adequate :inadequate)]
        (is (= v (trust/word a)))
        (is (= (point (table/law c b v)) (trust/tempered c 1 b a)))
        (is (= (point (if (= a b) 9/10 1/10)) (trust/tempered table/seed 1 b a)))
        (is (= (point 1/2) (trust/tempered c 0 b a)))
        (is (= (point 7/11) (trust/posterior c 0 7/11 a)))))
    (is (= {:none-due (point 1) :adequate (point 0) :inadequate (point 0)}
           (trust/verdict-law c 1 nil nil)))
    (is (= {:none-due (point 0) :adequate (point 1/5) :inadequate (point 4/5)}
           (trust/verdict-law c 1 0 [false])))))

(deftest raw-rate-one-seed-rate-and-agreement
  (is (= [0 1] (trust/observed fault)))
  (is (= [9/10 1/10] (trust/estimate fault)))
  (is (= [1/10 9/10] (trust/estimate pass)))
  (is (= (point 1/2) (trust/tempered table/seed 0 true true)))
  (let [h (trust/tempered table/seed 1/2 true true)]
    (is (spans? h 3/4))
    (is (< (- (:hi h) (:lo h)) 1/100000)))
  (let [found (trust/raw-rate table/seed 1 fault 1 options)
        law (:rate found)
        wanted (real/add-interval (point 1) (real/scale-interval 4/5 (real/ln-interval 16 9)))]
    (is (= :ok (:status found)))
    (is (<= (:lo law) (:lo wanted) (:hi wanted) (:hi law)))
    (is (= [[9/10 1/10] [1/10 9/10]] (get-in found [:certificate :Tz])))))

(deftest start-precision-first-pass-and-fresh-approval
  (let [s trust/provisional
        t (trust/initial s)
        result (trust/step s table/seed 1 pass options)]
    (is (= (point 1) (trust/precision s (:rate t))))
    (is (= :ok (:status result)))
    (is (= (point 1) (:zeta result) (:rate result)))
    (is (= (point 9/10) (trust/posterior table/seed 1 1/2 true)))
    (let [m (assoc s :muted true)]
      (is (= (point 0) (trust/precision m 2)))
      (is (= {:status :ok :rate (point 2) :certificates []}
             (trust/step m table/seed 2 fault options))))))

(deftest evidence-below-threshold-first-receipt-and-once
  (let [s trust/provisional
        t @after]
    (is (nil? (:status t)) (str (:status t) " " (:reason t)))
    (is (= [(table/receipt-id fault)] (:seen t)))
    (is (= t (trust/update s table/seed t fault options)))
    (is (= t (trust/update s table/seed t pass options)))
    (when (:rate t)
      (let [z (trust/precision s (:rate t))
            p (trust/posterior table/seed z 1/2 true)
            {:keys [initial smoothed tables options settlement]} (get-in t [:last-step :certificates 0])]
        (is (<= 0 (:lo z) (:hi z) 1/2))
        (is (pos? (:lo z)))
        (is (< (:hi p) 4/5))
        (is (= :ok (:status settlement)))
        (is (:valid (engine/check-precision initial smoothed tables (:precision settlement)
                                             (:certificate settlement) options)))))))

(deftest cannot-tell-and-interval-carry
  (let [s trust/provisional
        initial (trust/initial s)
        zero-fuel (assoc options :bisect-fuel 0)
        failed (trust/update s table/seed initial fault zero-fuel)]
    (is (= [:indeterminate :fuel] ((juxt :status :reason) failed)))
    (is (nil? (:seen failed)))
    (is (= failed (trust/carry s table/seed initial [fault] zero-fuel)))
    (let [isolated (trust/settled s table/seed {:lo 1 :hi 11/10} fault options)
          z (:zeta isolated)]
      (is (= :ok (:status isolated)))
      (is (= [1 11/10] (mapv #(get-in % [:initial :rate0]) (:certificates isolated))))
      (is (<= 0 (:lo z) (:hi z) 1/2)))))

(deftest first-choice-and-next-choice
  ;; Common reading cost cancels. Short risk decreases on the chance range.
  (let [z (trust/precision trust/provisional (:rate @after))
        a (trust/tempered table/seed z true true)
        q (real/add-interval (point 1/20) (real/scale-interval 2/5 a))
        whole (fixtures/risk 1/4 9)]
    (is (< (:hi (fixtures/risk 41/100 3)) (:lo whole)))
    (is (<= 1/4 (:lo q) (:hi q) 37/100))
    (is (< (:hi whole) (:lo (fixtures/risk (:hi q) 3))))))

(deftest malformed-receipts-tables-and-parameters
  (let [s trust/provisional
        c table/seed
        initial (trust/initial s)]
    (doseq [bad fixtures/bad-values]
      (is (= :table (:reason (trust/update s c bad fault options))))
      (is (= :receipt (:reason (trust/update s c initial bad options)))))
    (doseq [[out reason] [[(trust/word :adequate) :word]
                          [(trust/reviewer {}) :counts]
                          [(trust/tempered c "bad" true true) :precision]
                          [(trust/tempered c 1 :a true) :state]
                          [(trust/tempered c 1 true :a) :word]
                          [(trust/verdict-law c 1 4294967296N [true]) :state]
                          [(trust/posterior c 1 7/3 true) :prior]
                          [(trust/observed nil) :receipt]
                          [(trust/estimate {}) :receipt]
                          [(trust/raw-rate c 1 fault 1 false) :options]
                          [(trust/raw-rate c 0 fault 1 options) :rate]
                          [(trust/settled s c {:lo 2 :hi 1} fault options) :rate]
                          [(trust/step s c 1 fault false) :options]
                          [(trust/initial (assoc s :floor 0)) :settings]
                          [(trust/precision s {:lo 0 :hi 1}) :rate]
                          [(trust/update s c (assoc initial :seen [1]) fault options) :table]
                          [(trust/carry s c initial [fault {}] options) :receipts]]]
      (is (= :refused (:status out)))
      (is (= reason (:reason out))))))
