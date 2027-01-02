(ns futon2.aif.generic.likelihood-precision-carry-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.carry :as counts-carry]
            [futon2.aif.generic.likelihood-precision :as z]
            [futon2.aif.generic.likelihood-precision-carry :as carry]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.trial :as trial]))

(def uniform [[1/2 1/2]])
(def logs [[-693/1000 -693/1000]])
(def exact-mode {:mode :exact})
(def rounded-counts-only {:mode :rounded :grid-exponent 1 :round-rate false})
(def rounded-rate {:mode :rounded :grid-exponent 1 :round-rate true})

(defn bundle [r muted]
  {:initial {:Ak uniform :Az uniform :Ck [1/2 1/2]
             :zeta (if muted 0 (/ 1 r)) :rate0 r :muted muted}
   :precision {:zeta (if muted 0 (/ 1 r)) :rate r :floor 1/2 :rate1 4/3 :omega 1 :next r}})

(defn part [verdict]
  (:part (first (:errors verdict))))

(deftest lean-precision-seam-examples
  (let [first (bundle 4/3 false)
        next (bundle 3/2 false)
        initial (:initial first)
        p (:precision first)]
    ;; QKindsCarryExample.starts and reads.
    (is (:valid (carry/check-first initial p)))
    (is (= :first_rate (part (carry/check-first (assoc initial :rate0 1) p))))
    (doseq [o [0 1]]
      (let [{:keys [table receipt]} (z/point-input uniform logs {:kind :said :value o})]
        (is (:valid (z/check-input (merge initial table) receipt 0)))))
    ;; Precision projections of exactCarry, roundedCounts and roundedRate.
    (is (:valid (carry/check-follows first first exact-mode)))
    (is (:valid (carry/check-follows first first rounded-counts-only)))
    (is (:valid (carry/check-follows first next rounded-rate)))
    (is (= 4/3 (:rate0 (carry/carry-rate initial p exact-mode))))
    (is (= 4/3 (:rate0 (carry/carry-rate initial p rounded-counts-only))))
    (is (= 3/2 (:rate0 (carry/carry-rate initial p rounded-rate))))
    ;; QKindsCarryExample.roundedDiffers.
    (is (= :followed_rate (part (carry/check-follows first next exact-mode))))
    (is (= 1 (* 3/4 (max 1/2 (:rate p)))))
    (is (= 3/4 (:zeta p)))
    (is (= 2/3 (get-in next [:initial :zeta])))
    (is (< (get-in next [:initial :zeta]) (:zeta p)))
    ;; QKindsCarryExample.mixedRefused and settingsRefused.
    (is (:valid (carry/check-mode nil nil)))
    (is (:valid (carry/check-mode p p)))
    (is (:valid (carry/check-follows nil nil exact-mode)))
    (is (= :precision_mode (part (carry/check-follows first nil exact-mode))))
    (is (= :precision_mode (part (carry/check-follows nil first rounded-rate))))
    (doseq [[field value] [[:floor 1] [:omega 1/2] [:rate1 1]]]
      (is (= [{:part :precision_settings :field field}]
             (:errors (carry/check-follows first (assoc-in first [:precision field] value)
                                           exact-mode)))))
    (is (= [{:part :precision_settings :field :muted}]
           (:errors (carry/check-follows first (assoc-in first [:initial :muted] true) exact-mode))))
    ;; QKindsCarryExample.missingRefused.
    (is (= :received_needs_soft (part (z/check-input initial nil 0))))
    (is (= :received_needs_soft (part (z/check-input initial {:kind :said :value 0} 0))))))

(deftest muted-rates-stay-exact
  (let [first (bundle 4/3 true)
        rounded (assoc-in first [:initial :rate0] 3/2)]
    (is (= {:status :ok :rate0 4/3}
           (carry/carry-rate (:initial first) (:precision first) rounded-rate)))
    (is (:valid (carry/check-follows first first rounded-rate)))
    (is (= :followed_rate (part (carry/check-follows first rounded rounded-rate))))
    (is (= :muted_next (part (carry/carry-rate (:initial first)
                                              (assoc (:precision first) :next 3/2) rounded-rate))))))

(deftest flooring-the-saved-next-protects-the-rounded-prior
  ;; V-LEAN-158 probe. A tolerant proof can accept 19/20, whose grid
  ;; successor is still below the floor. Our producer saves the actual max.
  (let [initial {:Ak [[1]] :rate0 1 :muted false}
        settings {:floor 1 :rate1 1 :omega 1}
        p (assoc settings :zeta 1 :rate 1 :next 19/20)
        options {:delta 0 :delta-l 0 :exponent-bound 1 :epsilon 1/20 :n 4
                 :fuel 8 :bisect-fuel 8}
        cert {:temper {:logA [[0]] :w [[1]]} :Tz [[1]]}
        grid {:mode :rounded :grid-exponent 5 :round-rate true}
        left {:initial initial :precision p}
        right (assoc-in left [:initial :rate0] 31/32)
        generated (z/settle initial [[1]] [nil] settings options)]
    (is (:valid (z/check-precision initial [[1]] [nil] p cert options)))
    (is (:valid (carry/check-follows left right grid)))
    (is (< (get-in right [:initial :rate0]) 1))
    (is (= :next_below_floor (part (carry/carry-rate initial p grid))))
    (is (= :ok (:status generated)))
    (is (= 1 (get-in generated [:precision :next])))
    (is (= {:status :ok :rate0 1} (carry/carry-rate initial (:precision generated) grid)))))

(deftest malformed-rate-seam-options-are-named
  (let [first (bundle 4/3 false)]
    (doseq [[expected options] [[:carry_mode {:mode :whatever}]
                               [:grid_exponent (assoc rounded-rate :grid-exponent -1)]
                               [:round_rate (dissoc rounded-rate :round-rate)]]]
      (is (= expected (part (carry/check-follows first first options))))
      (is (= expected (part (carry/carry-rate (:initial first) (:precision first) options)))))))

(deftest standalone-combined-check-reuses-ordinary-run-replay
  (let [input {:states [:s] :observations [:o] :actions [:u] :horizon 1
               :A [[1]] :B [[[1]]] :C [[1] [1]] :D [1] :E {:policies [[0]] :weights [1]}
               :preference-extension :repeat-last :beta-prior 1 :delta-beta 1/8
               :record-options {:n 64 :fuel 8}
               :counts {:a [[1]] :c [1] :d [1] :e [1]}
               :rates {:eta-a 1 :eta-c 1 :eta-e 1 :omega-a 1 :omega-c 1 :omega-d 1 :omega-e 1}}
        rcv (model/received :soft {:K [[1]] :xi [1] :likelihood [1] :l [1]})
        state (reduce (fn [s _] (:state (trial/step 8 s rcv))) (trial/begin input) (range 2))
        record (:record (trial/finish state))
        kind {:Ak [[1]] :Az [[1]] :Ck [1] :zeta 1 :rate0 1 :muted false
              :rcvK true :vecK [1] :obsK 0}
        cert {:logA [[0]] :w [[1]]}
        bundle {:initial kind :tables [kind kind]
                :precision {:zeta 1 :rate 1 :floor 1/2 :rate1 1 :omega 1 :next 1}
                :counts {:aBefore [[1]] :aAfter [[3]] :cBefore [1] :cAfter [3]}
                :certificates {:flatten [cert cert] :precision {:temper cert :Tz [[1]]}}}
        options {:delta 0 :delta-l 0 :exponent-bound 1 :n 64 :epsilon 0}
        checked (carry/check-kinds record bundle options)]
    (is (:valid checked) (pr-str checked))
    (is (= :valid (get-in checked [:run-verdict :run])))
    (is (= :kind_bundle (part (carry/check-kinds record nil options))))
    (is (= :c_after (part (carry/check-kinds record (assoc-in bundle [:counts :cAfter 0] 4) options))))
    (let [bad (carry/check-kinds (assoc-in record [:step 0 :B 0 0 0] 0) bundle options)]
      (is (false? (:valid bad)))
      (is (= :invalid (get-in bad [:run-verdict :run]))))))

(deftest lean-carry-count-values-use-the-existing-engine-hand-over
  ;; QKindsCarryExample exactCarry, roundedCounts and roundedRate have
  ;; the same raw count transfers, independently of the precision flag.
  (let [input {:states [:s] :observations [:zero :one] :actions [:u] :horizon 1
               :B [[[1]]] :beta-prior 1 :delta-beta 1/8
               :record-options {:n 64 :fuel 8}
               :counts {:a [[1/3 1/3]] :c [1/3 1/3] :d [1] :e [1]}
               :rates {:eta-a 1 :eta-c 1 :eta-e 1 :omega-a 1 :omega-c 1 :omega-d 1/3 :omega-e 1/3}}
        stopped (reduce (fn [s o] (:state (trial/step 8 s (model/received :said o))))
                        (trial/begin input) [0 1])
        finished (trial/finish stopped)
        settings (assoc (select-keys input [:states :observations :actions :horizon :rates])
                        :policy-order [[0]] :epoch nil :stop-test nil)
        exact (counts-carry/successor-input finished settings)
        rounded (counts-carry/successor-input finished
                                              (assoc settings :carry {:mode :rounded :grid-exponent 1}))]
    (is (= :ok (:status exact) (:status rounded)))
    (is (= {:a [[4/3 4/3]] :c [4/3 4/3] :d [4/3] :e [4/3]} (get-in exact [:input :counts])))
    (is (= {:a [[3/2 3/2]] :c [3/2 3/2] :d [3/2] :e [3/2]} (get-in rounded [:input :counts])))))
