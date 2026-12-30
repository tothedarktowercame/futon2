(ns futon2.aif.wm.mission-live-equivalence-test
  "Read-only live comparison. This namespace needs the live field, store,
   Giraffe run and state history. Reader failures fail the test.
   The per-alternative trial takes over two minutes, so the default test
   run leaves it out. Execute explicitly with
     clojure -M:test:test-slow -n futon2.aif.wm.mission-live-equivalence-test"
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.benefit-observations :as obs]
            [futon2.aif.wm.mission-classes :as lump]
            [futon2.aif.wm.mission-classes-test :as classes-test]
            [futon2.aif.wm.mission-expanded-record :as expanded-record]
            [futon2.aif.wm.mission-inputs :as inputs]
            [futon2.aif.wm.mission-record :as record]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.mission-survivors :as survivors]))

(defn- timed [name f]
  (let [start (System/nanoTime)
        value (f)]
    (prn name :seconds (/ (- (System/nanoTime) start) 1.0e9))
    (flush)
    value))

(defn- difference [a b]
  ;; Largest endpoint displacement, in exact rationals until display.
  (max (abs (- (:lo a) (:lo b))) (abs (- (:hi a) (:hi b)))))

(defn- compare-runs
  "SelectionLumped.lumpedDecision, lumpedMass and sameRun. Use the
   ruled unit 18 charge on both sides. Compare exact terms separately
   from the certified intervals."
  [expanded lumped tolerance]
  (let [fields [:outcome :refusal :alternative :indices :tied :used :eligible :pairs :receipt]
        left (:rows expanded)
        right (:rows lumped)
        pref (get-in lumped [:trial :step 0 :C 0])]
    (is (= (select-keys expanded fields) (select-keys lumped fields)))
    (is (= (count left) (count right) (count (:pairs expanded))))
    (is (= (get-in expanded [:trial :step 0 :C]) (get-in lumped [:trial :step 0 :C])))
    (doseq [result [expanded lumped]]
      (is (= :valid (get-in result [:certificate :run])))
      (is (= :valid (:run (engine/check-record (:trial result))))))
    (doseq [[x y] (map vector left right)]
      (is (= (:pair x) (:pair y)))
      (is (= (subvec (:mass-inputs x) 0 3) [(:law y) pref (:novelty y)]))
      (is (record/meets? (:g x) (:g y) tolerance))
      (is (record/meets? (:mass x) (:mass y) tolerance)))
    (doseq [key [:g :mass]]
      (prn :largest-endpoint-difference key
           (double (reduce max 0 (map #(difference (key %1) (key %2)) left right)))))))

(defn- full-edits
  "SelectionBoundedChoice.Full on the recorded menu and four alterations."
  [raw result]
  (let [rows (get-in result [:record :rows])
        full (timed :full #(expanded-record/full (:record result)))
        valid (run/check raw result)]
    (is (= {:full :passed} full))
    (is (:valid? valid))
    (is (= :passed (:full valid)))
    (is (<= 2 (count rows)))
    (doseq [edited [(pop rows) (conj rows (first rows))
                    (assoc-in rows [0 :steps] []) (assoc rows 0 (rows 1) 1 (rows 0))]]
      (let [verdict (run/check raw (assoc-in result [:record :rows] edited))]
        (is (false? (:valid? verdict)))
        (is (contains? (:failures verdict) :full))))))

(deftest live-equivalence
  (let [data (inputs/read-inputs! inputs/live-paths)
        raw (:inputs data)]
    (is (nil? (:refusal data)) (pr-str (:refusal data)))
    (when-not raw (throw (ex-info "Live inputs unavailable" data)))
    (let [result (run/run raw)
          account (get-in result [:record :account])
          menu (run/code account)
          decoded (obs/inputs-with-records raw (:records raw))
          budget (:budget raw)
          tolerance (get-in result [:record :outside-lean-record :precision :tolerance])
          ids (mapv #(get-in % [:row :id]) (filter #(= :candidate (:status %)) account))]
      (is (= :finished (:stage result)))
      (prn :pins (get-in raw [:pub :ref]) (get-in data [:giraffe :run-id]) (:slice-sha256 raw))
      (prn :profiles (count (:profiles menu)) :rows (count (:policies menu)))
      (full-edits raw result)
      (let [lumped (timed :class-run #(lump/run menu decoded budget))]
        (doseq [t [1/2 1 2]]
          (let [trial (if (= t 1) lumped (lump/run menu (assoc decoded :temperature t) budget))
                target (first (:alternative trial))]
            (prn :temperature t :winner (when target (nth ids (dec target))) :refusal (:refusal trial))
            (is (= :chosen (:outcome trial)))
            (is (= (:alternative lumped) (:alternative trial)))
            (classes-test/mass-order trial)))
        (let [expanded (timed :per-alternative #(survivors/live-run menu decoded budget))]
          (compare-runs expanded lumped tolerance))))))
