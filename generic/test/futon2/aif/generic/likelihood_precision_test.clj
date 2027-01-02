(ns futon2.aif.generic.likelihood-precision-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.likelihood-precision :as z]
            [futon2.aif.generic.transcendental :as real]))

(def uniform [[1/2 1/2] [1/2 1/2]])
(def uniform-logs [[-6931/10000 -6931/10000] [-6931/10000 -6931/10000]])
(def flatten-options {:delta 1/10 :delta-l 1/200 :exponent-bound 2 :n 256 :epsilon 1/2})
(def flatten-case {:Ak uniform :Az uniform :Ck [1/2 1/2] :zeta 2 :rate0 1/2
                   :muted false :rcvK true :vecK [1 0] :obsK 0})
(def flatten-cert {:logA uniform-logs :w [[1/4 1/4] [1/4 1/4]]})
(def flatten-step {:A uniform :C [[1/2 1/2]] :obs 0})

(defn first-part [result]
  (:part (first (:errors result))))

(deftest lean-tempering-and-flattening-projections
  ;; QTemperedExample.check_tempered_value and check_flattens_value,
  ;; specialized by keeping each kind alone, with its own whole table.
  (is (:valid (z/check-tempered uniform 2 flatten-cert uniform flatten-options)))
  (is (:valid (z/check-flattened flatten-case flatten-cert flatten-step flatten-options)))
  (let [muted (assoc flatten-case :muted true :zeta 0 :rate0 1)
        cert {:logA uniform-logs :w [[1 1] [1 1]]}]
    (is (:valid (z/check-tempered uniform 0 cert uniform flatten-options)))
    (is (:valid (z/check-flattened muted cert flatten-step flatten-options)))
    ;; QTemperedExample.check_wrongMuted_value and check_wrongMuted_precision.
    (is (= :prior_zeta (first-part (z/check-flattened (assoc muted :zeta 1) (assoc cert :w uniform)
                                                    flatten-step flatten-options)))))
  ;; QTemperedExample.check_wrongAz_value and check_wrongAz_stored.
  (let [bad [[3/4 1/4] [3/4 1/4]]]
    (is (= :Az_normalization (first-part (z/check-tempered uniform 2 flatten-cert bad flatten-options))))
    (is (= :Az_normalization (first-part (z/check-flattened (assoc flatten-case :Az bad)
                                                           flatten-cert flatten-step flatten-options))))))

(def precision-options {:delta 1/8 :delta-l 1/100 :exponent-bound 2 :n 256 :epsilon 1/2})
(def precision-case {:Ak [[1/4 3/4] [1/4 3/4]] :rate0 10197/8000 :muted false})
(def precision-record {:zeta 1 :rate 1 :floor 1/4 :rate1 10197/8000 :omega 1 :next 1})
(def precision-cert {:temper {:logA [[-13862/10000 -2877/10000] [-13862/10000 -2877/10000]]
                              :w [[1/4 3/4] [1/4 3/4]]}
                     :Tz [[1/4 3/4] [1/4 3/4]]})
(def smoothed [[1/2 1/2]])
(def received [{:rcvK true :vecK [0 1]}])

(deftest lean-precision-projections
  ;; QPrecisionExample.check_precision_value and its three faulty values.
  (is (:valid (z/check-precision precision-case smoothed received
                                precision-record precision-cert precision-options)))
  (is (= 1 (:rate (z/raw-rate precision-case smoothed received precision-cert 0 0))))
  (doseq [[part field bad] [[:rate_eq :rate 46591/40000]
                            [:rate_eq :rate 10197/8000]
                            [:next_eq :next 0]]]
    (is (= part (first-part (z/check-precision precision-case smoothed received
                                               (assoc precision-record field bad)
                                               precision-cert precision-options)))))
  (let [initial {:Ak (:Ak precision-case) :muted true :rate0 1}
        muted (assoc precision-record :zeta 0 :rate -17)
        cert (assoc precision-cert :Tz uniform
                    :temper (assoc (:temper precision-cert) :w [[1 1] [1 1]]))]
    ;; A muted qrate is ignored. The exact next rate is still checked.
    (is (:valid (z/check-precision initial smoothed [nil] muted cert precision-options)))
    (is (= :muted_next (first-part (z/check-precision initial smoothed received
                                                     (assoc muted :next 9/10) cert precision-options))))
    (is (= :muted_zeta (first-part (z/check-precision initial smoothed received
                                                     (assoc muted :zeta 1) precision-cert precision-options))))))

(deftest temper-and-precision-clause-faults
  (doseq [[part options expo Ak cert Az]
          [[:delta_nonneg (assoc flatten-options :delta -1) 2 uniform flatten-cert uniform]
           [:delta_l_nonneg (assoc flatten-options :delta-l -1) 2 uniform flatten-cert uniform]
           [:exponent_bound_nonneg (assoc flatten-options :exponent-bound -1) 2 uniform flatten-cert uniform]
           [:exponent_bound flatten-options 3 uniform flatten-cert uniform]
           [:n (assoc flatten-options :n 0) 2 uniform flatten-cert uniform]
           [:n (assoc flatten-options :n 2147483648) 2 uniform flatten-cert uniform]
           [:Ak_pos flatten-options 2 (assoc-in uniform [0 1] 0) flatten-cert uniform]
           [:logA flatten-options 2 uniform (assoc-in flatten-cert [:logA 0 0] 0) uniform]
           [:log-weight flatten-options 2 uniform (assoc-in flatten-cert [:w 0 0] 1) uniform]
           [:Az_unit flatten-options 2 uniform flatten-cert (assoc-in uniform [0 1] -1/4)]
           [:Az_shape flatten-options 2 uniform flatten-cert [[1/2 1/2]]]]]
    (is (= part (first-part (z/check-tempered Ak expo cert Az options)))))
  (doseq [[part record options cert]
          [[:epsilon_nonneg precision-record (assoc precision-options :epsilon -1) precision-cert]
           [:delta_le_epsilon precision-record (assoc precision-options :epsilon 1/16) precision-cert]
           [:delta_le_one precision-record (assoc precision-options :epsilon 2 :delta 2) precision-cert]
           [:temper_budget precision-record (assoc precision-options :delta 1/10) precision-cert]
           [:floor_pos (assoc precision-record :floor 0) precision-options precision-cert]
           [:omega_unit (assoc precision-record :omega 3/2) precision-options precision-cert]
           [:rate1_pos (assoc precision-record :rate1 0) precision-options precision-cert]
           [:settled_eq (assoc precision-record :zeta 0 :rate 5803/8000 :next 5803/8000) precision-options
            (assoc precision-cert :Tz uniform :temper (assoc (:temper precision-cert) :w [[1 1] [1 1]]))]]]
    (is (= part (first-part (z/check-precision precision-case smoothed received record cert options))))))

(deftest lean-single-kind-receipts
  (doseq [o [0 1]]
    (is (= {:tagged [0 o] :whole [o] :whole-inverse o} (z/one-indices o 2)))
    (let [{:keys [table receipt]} (z/point-input uniform uniform-logs {:kind :said :value o})]
      (is (:valid (z/check-input table receipt 0)))
      (is (:valid (z/check-vectors table 2)))
      (is (= (assoc [0 0] o 1) (:xi receipt) (:l receipt) (:vecK table)))
      (is (= [1/2 1/2] (:likelihood receipt)))
      (is (= :input_kernel (first-part (z/check-input table (assoc-in receipt [:K 0 0] 3/4) 0))))
      (is (= :input_xi (first-part (z/check-input table (assoc receipt :xi [0 0]) 0))))
      (is (= :input_whole_vector (first-part (z/check-input table (assoc receipt :l [0 0]) 0))))
      (is (= :vecK_unreceived (first-part (z/check-vectors (assoc table :rcvK false) 2))))
      (is (= :vecK_nonneg (first-part (z/check-vectors (assoc table :vecK [-1 1]) 2))))
      (is (= :received_needs_soft (first-part (z/check-input table nil 0))))
      (is (= :received_needs_soft (first-part (z/check-input table {:kind :said :value o} 0))))
      (is (= :could-not-say (first-part (z/check-input table {:kind :could-not-say} 0))))))
  (is (= :could-not-say (first-part (z/point-input uniform uniform-logs {:kind :could-not-say}))))
  ;; A general soft vector need not agree with the whole vector.
  (is (:valid (z/check-input {:Az uniform :vecK [1/2 1/2] :obsK 0}
                            {:kind :soft :K uniform :xi [1/2 1/2] :l [1 0]
                             :logK uniform-logs :likelihood [1/2 1/2]} 0))))

(def settle-options {:delta 3/250 :delta-l 1/1000 :exponent-bound 2 :n 4096
                     :fuel 12 :epsilon 1/16 :bisect-fuel 12})
(def settle-settings {:floor 1/2 :rate1 1 :omega 1})

(defn- logs-and-radius [Ak]
  (let [intervals (mapv (fn [row] (mapv #(real/ln-interval 20 %) row)) Ak)
        logs (mapv (fn [row] (mapv #(/ (+ (:lo %) (:hi %)) 2) row)) intervals)
        radius (apply max (map #(/ (- (:hi %) (:lo %)) 2) (mapcat identity intervals)))]
    [logs radius]))

(deftest worked-scalar-step-and-settlement
  (let [Ak [[3/4 1/4] [1/4 3/4]]
        tables [{:rcvK true :vecK [1 0]}]
        [logs radius] (logs-and-radius Ak)
        initial {:Ak Ak :rate0 1 :muted false}]
    ;; D-EN-zeta section 8 supplies these exact Tz values at one and two.
    (doseq [[Tz lo hi] [[Ak 78452719/100000000 78452721/100000000]
                        [[[9/10 1/10] [1/10 9/10]] 69471223/100000000 69471226/100000000]]]
      (let [result (z/rate-terms smoothed tables {:Tz Tz :temper {:logA logs}} 0 radius)
            rate (+ 1 (:increment result))
            slack (:slack result)]
        (is (<= lo (/ 1 (+ rate slack)) (/ 1 (- rate slack)) hi))))
    (let [result (z/settle initial smoothed tables settle-settings settle-options)]
      (is (= :ok (:status result)) (pr-str result))
      (is (< (get-in result [:precision :zeta]) 1))
      (is (:valid (z/check-precision initial smoothed tables (:precision result)
                                      (:certificate result) settle-options))))
    (let [one (z/temper-table Ak 1 settle-options)
          zero (z/temper-table Ak 0 settle-options)]
      (is (= :ok (:status one) (:status zero)))
      (is (= Ak (:Az one)))
      (is (= uniform (:Az zero))))
    (is (= {:status :indeterminate :reason :fuel :bracket [0 2]}
           (z/settle initial smoothed tables settle-settings (assoc settle-options :bisect-fuel 0))))
    (is (= :temper-certificate
           (:reason (z/settle initial smoothed tables settle-settings (assoc settle-options :n 1)))))))

(deftest constructed-reading-raises-or-lowers-trust
  (let [Ak [[3/4 1/4]]
        initial {:Ak Ak :rate0 1 :muted false}]
    (doseq [[reading agrees?] [[[1 0] true] [[0 1] false]]]
      (let [tables [{:rcvK true :vecK reading}]
            result (z/settle initial [[1]] tables settle-settings settle-options)
            p (:precision result)]
        (is (= :ok (:status result)) (pr-str result))
        (is (= agrees? (> (:zeta p) 1)))
        (is (not= 1 (:zeta p)))
        (is (:valid (z/check-precision initial [[1]] tables p (:certificate result) settle-options)))))
    (let [muted (assoc initial :muted true)
          result (z/settle muted nil nil settle-settings (assoc settle-options :bisect-fuel 0))]
      (is (= :ok (:status result)))
      (is (= [0 1] ((juxt :zeta :next) (:precision result)))))))

(deftest lean-kind-counts-projections
  ;; QKindsExample.check_counts_value and check_wrongCounts_value.
  ;; The same d/e data are used for each single-kind projection.
  (let [initial {:Ak [[1/2 1/2]] :Ck [1/2 1/2]}
        record {:step [{:D [1] :E [{:value 1}] :posterior [1]}] :stop 0
                :smoothed [[1]] :dBefore [1] :dAfter [2] :eBefore [1] :eAfter [2]
                :etaA 1 :etaC 1 :etaE 1 :omegaA 1 :omegaC 1 :omegaD 1 :omegaE 1}
        none [{:rcvK false :vecK [0 0]}]
        point [{:rcvK true :vecK [1 0]}]
        counts {:aBefore [[1 1]] :aAfter [[1 1]] :cBefore [1 1] :cAfter [1 1]}
        learned (assoc counts :aAfter [[2 1]] :cAfter [2 1])]
    (is (:valid (z/check-kind-counts record initial none counts 0)))
    (is (:valid (z/check-kind-counts record initial point learned 0)))
    (is (= :a_after (first-part (z/check-kind-counts record initial none
                                                     (assoc counts :aAfter [[2 1]]) 0))))
    (doseq [[part r k c delta]
            [[:delta_nonneg record initial counts -1]
             [:stop (assoc record :stop 4294967297) initial counts 0]
             [:aBefore_pos record initial (assoc counts :aBefore [[0 1]]) 0]
             [:aAfter_pos record initial (assoc counts :aAfter [[0 1]]) 0]
             [:cBefore_pos record initial (assoc counts :cBefore [0 1]) 0]
             [:cAfter_pos record initial (assoc counts :cAfter [0 1]) 0]
             [:dBefore_pos (assoc record :dBefore [0]) initial counts 0]
             [:eBefore_nonneg (assoc record :eBefore [-1]) initial counts 0]
             [:eta_nonneg (assoc record :etaA -1) initial counts 0]
             [:omega_unit (assoc record :omegaC 0) initial counts 0]
             [:model_Ak record (assoc initial :Ak [[1/4 3/4]]) counts 0]
             [:model_Ck record (assoc initial :Ck [1/4 3/4]) counts 0]
             [:model_D (assoc-in record [:step 0 :D] [0]) initial counts 0]
             [:model_E (assoc-in record [:step 0 :E 0 :value] 2) initial counts 0]
             [:c_after record initial (assoc counts :cAfter [2 1]) 0]
             [:d_after (assoc record :dAfter [1]) initial counts 0]
             [:e_after (assoc record :eAfter [1]) initial counts 0]]]
      (is (= part (first-part (z/check-kind-counts r k none c delta)))))))

(deftest flattened-and-trial-side-clauses
  (doseq [[part table step opts]
          [[:Ck_distribution (assoc flatten-case :Ck [1 0]) flatten-step flatten-options]
           [:prior_zeta (assoc flatten-case :rate0 1) flatten-step flatten-options]
           [:flatten_A flatten-case (assoc flatten-step :A [[3/4 1/4] [1/2 1/2]]) flatten-options]
           [:flatten_C flatten-case (assoc flatten-step :C [[1/2 1/2] [3/4 1/4]]) flatten-options]
           [:flatten_obs flatten-case (assoc flatten-step :obs 1) flatten-options]]]
    (is (= part (first-part (z/check-flattened table flatten-cert step opts)))))
  (let [base {:Ak [[1]] :Az [[1]] :zeta 1 :rate0 1 :muted false :Ck [1]}
        {:keys [table receipt]} (z/point-input [[1]] [[0]] {:kind :said :value 0})
        full (merge base table)
        record {:step [{:A [[1]] :C [[1]] :obs 0}] :rcv [receipt] :smoothed [[1]] :stop 0}
        cert {:logA [[0]] :w [[1]]}
        certificates {:flatten [cert] :precision {:temper cert :Tz [[1]]}}
        p {:zeta 1 :floor 1/2 :rate0 1 :rate1 1 :rate 1 :next 1 :omega 1}
        opts {:delta 0 :delta-l 0 :exponent-bound 1 :n 4 :epsilon 0}]
    (is (:valid (z/check-trial-kinds record base [full] p certificates opts)))
    (doseq [[part r ks o]
            [[:kind_budget record [full] (assoc opts :delta 1/10 :epsilon 1/4)]
             [:kind_step_iff record [nil] opts]
             [:kind_steps_shape record [] opts]
             [:kind_same record [(assoc full :rate0 2)] opts]
             [:kind_mask record [(assoc full :rcvK false :vecK [0])] opts]
             [:received_needs_soft (assoc record :rcv [nil]) [full] opts]
             [:could-not-say (assoc record :rcv [{:kind :could-not-say}]) [full] opts]]]
      (is (= part (first-part (z/check-trial-kinds r base ks p certificates o)))))
    (let [quiet (assoc full :rcvK false :vecK [0])]
      (is (:valid (z/check-trial-kinds (assoc record :rcv [{:kind :nothing}])
                                      base [quiet] p certificates opts))))))

(deftest raw-rate-uses-only-received-vectors-and-stored-masses
  (let [delta 1/8 dl 1/100
        base (z/raw-rate precision-case smoothed received precision-cert delta dl)
        ignored {:rcvK false :vecK [1 0]}]
    (is (= base (z/raw-rate precision-case [[1/2 1/2] [1 0] [0 1] nil]
                            [(first received) ignored nil (first received)]
                            precision-cert delta dl)))
    (let [negative (z/raw-rate precision-case [[-1/2 -1/2]] received precision-cert delta dl)]
      (is (= (:slack base) (:slack negative)))
      (is (= 0 (+ (:increment base) (:increment negative)))))))

(deftest tempered-construction-and-rate-input-guards
  (let [Ak [[3/4 1/4]]
        options {:delta 1/5 :delta-l 1/40 :exponent-bound 2 :n 256 :fuel 10}
        result (z/temper-table Ak 2 options)
        on (z/temper-table Ak 1 options)
        off (z/temper-table Ak 0 options)]
    (is (= :ok (:status result) (:status on) (:status off)))
    (is (<= 89/100 (get-in result [:Az 0 0]) 91/100))
    (is (= Ak (:Az on)))
    (is (= [[1/2 1/2]] (:Az off)))
    (is (= :Ak_distribution (first-part (z/temper-table [[1/2 1/4]] 1 options))))
    (is (= :fuel (first-part (z/temper-table Ak 1 (assoc options :fuel -1))))))
  (is (= :smoothed (first-part (z/check-precision precision-case [1] received precision-record
                                                 precision-cert precision-options))))
  (is (= :vecK (first-part (z/check-precision precision-case smoothed [{:rcvK true :vecK [1]}]
                                             precision-record precision-cert precision-options))))
  (is (= :rate_shape (first-part (z/check-precision precision-case [] received
                                                   precision-record precision-cert precision-options))))
  (is (= :Ck_distribution
         (first-part (z/check-flattened (assoc flatten-case :Ck [1/4 1/4]) flatten-cert
                                      flatten-step flatten-options)))))

(deftest lean-kind-clause-refusals-projected-to-one-kind
  (let [active {:Az [[1/10 9/10] [1/10 9/10]] :rcvK true :vecK [0 1] :obsK 0}
        muted {:Az uniform :rcvK false :vecK [1 0] :obsK 0}]
    ;; QKindsClauseExample.input_wrong_kernel_value.
    (is (= :input_kernel (first-part (z/check-input active {:kind :soft :K uniform
                                                            :xi [0 1] :l [0 0]} 1/8))))
    ;; QKindsClauseExample.vectors_unreceived_nonzero_value.
    (is (= :vecK_unreceived (first-part (z/check-vectors muted 2))))
    ;; QKindsClauseExample.input_wrong_whole_vector_value.
    (is (= :input_whole_vector (first-part (z/check-input (assoc active :vecK [1 0])
                                                          {:kind :soft :K (:Az active)
                                                           :xi [1 0] :l [0 0]} 1/8))))))

(deftest outcome-index-is-checked-even-when-it-is-not-a-point
  (doseq [[mask v] [[true [1 0]] [true [1/2 1/2]] [false [0 0]]]
          outcome [nil 0.0 1/2 -1 2 4294967297]]
    (let [table (assoc flatten-case :rcvK mask :vecK v :obsK outcome)
          expected {:part :obsK :recorded outcome :outcomes 2}]
      (is (= [expected] (:errors (z/check-vectors table 2))))
      (is (= [expected] (:errors (z/check-flattened table flatten-cert flatten-step flatten-options))))
      (is (= [expected] (:errors (z/check-input table {:kind :soft} 0))))
      (is (= [expected] (:errors (z/one-indices outcome 2)))))))

(deftest flattened-check-requires-the-known-c-horizon
  (let [short (assoc flatten-step :policy [[0]])]
    (is (= [{:part :flatten_C :shape true :expected-rows 2 :recorded-rows 1}]
           (:errors (z/check-flattened flatten-case flatten-cert short flatten-options))))
    (is (:valid (z/check-flattened flatten-case flatten-cert (assoc short :C [[1/2 1/2] [1/2 1/2]])
                                   flatten-options)))))

(deftest public-arithmetic-refuses-malformed-saved-arguments
  (let [bad-cert (assoc-in precision-cert [:temper :logA 0] [0])
        point (z/point-input uniform uniform-logs {:kind :said :value 0})
        table (:table point)
        receipt (:receipt point)]
    (doseq [[part result]
            [[:temper_shape (z/check-tempered uniform 2 nil uniform flatten-options)]
             [:Ak_shape (z/temper-table {:row [1]} 1 settle-options)]
             [:rate_shape (z/rate-terms {} received precision-cert 0 0)]
             [:precision_certificate_shape (z/rate-terms smoothed received nil 0 0)]
             [:logA_shape (z/rate-terms smoothed received bad-cert 0 0)]
             [:rcvK (z/rate-terms smoothed [9] precision-cert 0 0)]
             [:vecK (z/rate-terms smoothed [{:rcvK false :vecK nil}] precision-cert 0 0)]
             [:kind_table_shape (z/raw-rate [] smoothed received precision-cert 0 0)]
             [:rate0 (z/raw-rate {:rate0 1.0} smoothed received precision-cert 0 0)]
             [:precision_shape (z/next-rate precision-case nil)]
             [:precision_setting_shape (z/next-rate precision-case (assoc precision-record :omega 1.0))]
             [:rate_shape (z/check-precision precision-case nil received
                                             precision-record precision-cert precision-options)]
             [:precision_certificate_shape (z/check-precision precision-case smoothed received
                                                              precision-record [] precision-options)]
             [:precision_shape (z/settle precision-case smoothed received nil settle-options)]
             [:point_reading (z/point-input uniform uniform-logs 1)]
             [:kind_table_shape (z/check-vectors nil 2)]
             [:kind_table_shape (z/check-input 7 receipt 0)]
             [:input_logK_shape (z/check-input table (assoc receipt :logK {}) 0)]
             [:input_likelihood_shape (z/check-input table (assoc receipt :likelihood [1/2]) 0)]
             [:step_shape (z/check-flattened flatten-case flatten-cert [] flatten-options)]
             [:policy_shape (z/check-flattened flatten-case flatten-cert
                                                (assoc flatten-step :policy [7]) flatten-options)]
             [:record_shape (z/check-trial-kinds nil {} nil {} nil precision-options)]
             [:kind_certificates_shape (z/check-trial-kinds {} {} [] {} [] precision-options)]
             [:kind_counts_shape (z/check-kind-counts {} {} [] nil 0)]]]
      (is (= part (first-part result))))))

(deftest kind-counts-forget-d-before-adding-the-first-smoothed-mass
  (let [initial {:Ak [[1]] :Ck [1]}
        counts {:aBefore [[1]] :aAfter [[1]] :cBefore [1] :cAfter [1]}
        record {:step [{:D [1] :E [{:value 1}] :posterior [1]}] :stop 0
                :smoothed [[1]] :dBefore [1] :dAfter [3/2] :eBefore [1] :eAfter [1]
                :etaA 0 :etaC 0 :etaE 0 :omegaA 1 :omegaC 1 :omegaD 1/2 :omegaE 1}]
    (is (:valid (z/check-kind-counts record initial [nil] counts 0)))
    (is (= :d_after (first-part (z/check-kind-counts (assoc record :omegaD 1) initial [nil] counts 0))))
    (is (= :dHanded_shape (first-part (z/check-kind-counts (assoc record :dHanded 1.0) initial [nil]
                                                         counts 0))))))

(deftest muted-settlement-replays-with-an-omitted-trace
  (let [initial {:Ak [[1]] :rate0 1 :muted true}
        result (z/settle initial nil nil settle-settings settle-options)
        precision (:precision result)
        certificate (:certificate result)]
    (is (= :ok (:status result)))
    (is (:valid (z/check-precision initial nil nil precision certificate settle-options)))
    (doseq [[kind masses tables] [[(assoc initial :muted false) nil nil]
                                 [initial nil []]
                                 [initial [] nil]]]
      (let [settled (z/settle kind masses tables settle-settings settle-options)
            replay (z/check-precision kind masses tables precision certificate settle-options)]
        (is (= :refused (:status settled)))
        (is (= :rate_shape (first-part settled)))
        (is (= :rate_shape (first-part replay)))))))
