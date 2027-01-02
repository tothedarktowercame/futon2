(ns futon2.aif.generic.support-learning-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.support-learning :as support]
            [futon2.aif.generic.transition-counts :as transitions]
            [futon2.aif.generic.trial :as trial]))

(defn- row [allowed counts law]
  {:allowed allowed :count counts :law law})

(def ^:private one (row [true false] [1 0] [1 0]))
(def ^:private both (row [true true] [1 1] [1/2 1/2]))
(def ^:private unit (row [true] [1] [1]))
(def ^:private rates {:a 1 :b 1 :d 1})

(defn- work-trial [input replies]
  (loop [state (trial/begin input) replies (seq replies)]
    (cond
      (not= :ok (:status state)) state
      (or (nil? replies) (not= :active (:phase state))) (trial/finish state)
      :else
      (let [outcome (first replies)
            result (trial/step 8 state (if (nil? outcome)
                                         (model/received :nothing)
                                         (model/received :said outcome)))]
        (if (= :ok (:status result))
          (recur (:state result) (next replies))
          result)))))

(defn- transition-statistic [record actions states]
  (let [stop (:stop record)
        steps (:step record)
        terminal (get steps stop)
        policies (:policy terminal)
        weights (:posterior terminal)
        data {:stop stop :policies policies :weights weights
              :paths (mapv #(transitions/smoothed-path steps stop % states)
                           (range (count policies)))}]
    (mapv (fn [u]
            (mapv (fn [s] (mapv #(transitions/transition-count data u s %) (range states)))
                  (range states)))
          (range actions))))

(def ^:private example-input
  {:states [0 1] :observations [0] :actions [0] :horizon 1
   :A [[1] [1]] :B [[[1 0] [1/2 1/2]]] :D [1/2 1/2]
   :C [[1] [1]] :preference-extension :repeat-last
   :E {:policies [[0]] :weights [1]} :beta-prior 1 :delta-beta 1/8
   :record-options {:n 4096 :fuel 8}})

(deftest law
  ;; Example.law
  (is (= [[1 0] [1/2 1/2]] (mapv support/law [one both])))
  (is (= (:D example-input) (support/law both)))
  (is (= [1] (support/law unit)))
  (is (= :ok (:status (support/valid both))))
  (is (= :law (:reason (support/valid (assoc both :law [1 0])))))
  (is (= :law (:reason (support/valid (assoc one :law [1.0 0]))))))

(deftest first-exact-and-first-run
  ;; Example.marginals, product, first_exact, raw, next, first_run and refusal.
  (let [run (work-trial example-input [0 0])
        record (:record run)]
    (is (= :valid (get-in run [:verdict :run])) (pr-str (select-keys run [:status :reason])))
    (when record
      (is (= [[1/2 1/2] [3/4 1/4]] (:smoothed record)))
      (let [raw-b (transition-statistic record 1 2)
            raw {:a [[5/4] [3/4]] :b raw-b :d (first (:smoothed record))}
            result (support/learn-forgetting {:a [unit unit] :b [[one both]] :d both}
                                             raw 1 rates)]
        (is (= [[[3/8 1/8] [3/8 1/8]]] raw-b))
        (is (= raw (:raw result)))
        (is (= {:a [0 0] :b [[1/8 0]] :d 0} (:dropped result)))
        (is (= 7/8 (-' (reduce +' 0 (mapcat identity (first raw-b)))
                       (get-in result [:dropped :b 0 0]))))
        (is (= [[(row [true false] [11/8 0] [1 0])
                 (row [true true] [11/8 9/8] [11/20 9/20])]]
               (get-in result [:after :b])))
        (is (= [[9/4] [7/4]] (mapv :count (get-in result [:after :a]))))
        (is (= [3/2 3/2] (get-in result [:after :d :count])))
        (is (not (zero? (get-in raw-b [0 0 1]))))
        (is (= [1/2 1/2] (support/law both)))))))

(deftest three-runs-laws-and-seams
  ;; Example.three_runs, laws, seams; QRow.refused.
  (let [second-rows [(row [true true] [11/8 9/8] [11/20 9/20])
                     (row [true true] [11/8 17/8] [11/28 17/28])
                     (row [true true] [19/8 17/8] [19/36 17/36])]
        fixed (row [true false] [11/8 0] [1 0])]
    (doseq [[prior after raw cell]
            (map vector (cons both second-rows) second-rows [[3/8 1/8] [0 1] [1 0]]
                 [[one [3/8 1/8]] [fixed [0 0]] [fixed [0 0]]])]
      (is (= {:status :ok :valid true} (support/check prior after 1 raw)))
      (is (= {:status :ok :valid true} (support/check (first cell) fixed 1 (second cell))))
      (is (= after (support/update-row prior 1 raw)))
      (is (= (:law after) (support/law after)))
      (is (= {:status :ok} (support/follows after after))))
    (is (= :ok (:status (support/follows fixed fixed))))
    (is (= :changed-support (:reason (support/follows fixed both))))
    (is (= :count-seam (:reason (support/follows fixed one))))
    (is (= {:status :refused :reason :count :side :starting :index 1}
           (support/follows fixed (assoc-in fixed [:count 1] 11/8))))
    (is (= :count-update (:reason (support/valid-step both both 1 [1 0]))))
    (is (= {:status :refused :reason :law :side :after :valid false}
           (support/check both (assoc both :count [2 2] :law [1 0]) 1 [1 1])))
    (is (false? (:valid (support/check both both 1 [1 0]))))))

(deftest review-and-single-update
  ;; Example.review; Row.single_update, novelty_nonneg and novelty_off.
  (let [typed (row [false true true] [0 1 3] [0 1/4 3/4])
        after (row [false true true] [0 2 3] [0 2/5 3/5])
        untyped (row [true false false] [1 0 0] [1 0 0])
        untyped-next (row [true false false] [2 0 0] [1 0 0])]
    (is (:valid (support/check typed after 1 [0 1 0])))
    (is (:valid (support/check untyped untyped-next 1 [1 0 0])))
    (is (= [0 2/5 3/5] (support/law after)))
    (is (= [1 0 0] (support/law untyped-next)))
    (is (= {:allowed [true false false] :count [5/2 0 0] :law [1 0 0]}
           (support/update-row untyped 1/2 [2 8 9])))
    (is (= [0 3/8 1/24] (mapv #(support/novelty typed %) (range 3))))
    (is (= 0 (support/novelty untyped 0)))
    (is (= 0 (support/cell false 1 0 8)))
    (is (= 5/2 (support/cell true 1/2 1 2)))
    (is (= (inc' Long/MAX_VALUE) (support/cell true 1 Long/MAX_VALUE 1)))
    (is (= 17 (support/dropped untyped [2 8 9])))))

(def ^:private certificate-options
  {:delta 1/100 :delta-l 1/800 :n 4096 :fuel 12 :exponent-bound 2})

(deftest temper-and-powered
  ;; Row.temper_support, temper_one, temper_dense.
  (let [r (row [true false true] [3 0 1] [3/4 0 1/4])]
    (is (= [1/2 0 1/2] (:law (support/temper r 0 certificate-options))))
    (is (= [1 0 1] (:weights (support/powered r 0 certificate-options))))
    (is (= [3/4 0 1/4] (:law (support/temper r 1 certificate-options))))
    (is (= [0 2] (:indices (support/powered r 1 certificate-options))))
    (let [result (support/temper r 2 certificate-options)
          weight (:weights (support/powered r 2 certificate-options))]
      (is (= :ok (:status result)) (pr-str (dissoc result :certificate)))
      (is (= 0 (get weight 1) (get (:law result) 1)))
      (is (<= 89/100 (get (:law result) 0) 91/100))
      (is (<= 55/100 (get weight 0) 57/100)))
    (is (= [1 0] (:law (support/temper one 0 certificate-options))))))

(defn- likelihood-statistic [record]
  (mapv (fn [s]
          (mapv (fn [o]
                  (reduce +' 0 (map-indexed (fn [t reply]
                                              (if (= o (:value reply))
                                                (get-in record [:smoothed t s])
                                                0))
                                            (:rcv record))))
                [0 1]))
        [0 1]))

(deftest dense-update-agrees-with-ten-worked-trials
  ;; Tables.dense_update and dense_trial, using the engine's own finished counts.
  (doseq [i (range 10)]
    (testing (str "counted trial " i)
      (let [eta (/ (inc i) 10)
            horizon (inc (mod i 2))
            counts {:a [[(+ i 2) 1] [2 3]] :b [[[2 1] [1 (+ i 2)]]] :d [1 2]}
            omega {:a 1/2 :b 3/4 :d 2/3}
            input (-> example-input
                      (dissoc :A :B :D :C :E)
                      (assoc :observations [0 1] :horizon horizon
                             :counts (assoc counts :c [2 3] :e [1])
                             :rates {:eta-a eta :eta-b eta :eta-c 1 :eta-e 1
                                     :omega-a (:a omega) :omega-b (:b omega) :omega-d (:d omega)
                                     :omega-c 1 :omega-e 1}))
            input (if (zero? (mod i 4))
                    (assoc input :stop-test {:statistic :estimate-uncertainty :bound 1}) input)
            run (work-trial input (take (inc horizon) (if (even? i) [0 nil 1] [1 0 nil])))
            record (:record run)
            dense (support/dense counts)]
        (is (= :valid (get-in run [:verdict :run])) (pr-str (select-keys run [:status :reason])))
        (when record
          (let [raw {:a (likelihood-statistic record) :b (transition-statistic record 1 2)
                     :d (first (:smoothed record))}
                result (support/learn-forgetting dense raw eta omega)
                current {:a (get-in record [:wholeCounts :aAfter])
                         :b (get-in run [:transitions :bAfter]) :d (:dAfter record)}]
            (is (= (support/dense current) (:after result)))
            (is (= {:a [0 0] :b [[0 0]] :d 0} (:dropped result)))
            (is (= (get-in record [:step 0 :A]) (mapv :law (:a dense))))
            (is (= (get-in record [:step 0 :B]) (mapv #(mapv :law %) (:b dense))))
            (is (= (get-in record [:step 0 :D]) (get-in dense [:d :law])))))))))

(deftest balance-on-generated-rows
  ;; Row.balance and keeps, varying retention as well as support.
  (let [rng (java.util.Random. 177107)]
    (dotimes [_ 200]
      (let [width (inc (.nextInt rng 12))
            allowed (into [true] (repeatedly (dec width) #(.nextBoolean rng)))
            counts (mapv #(if % (/ (inc (.nextInt rng 300)) 7) 0) allowed)
            total (reduce +' 0 counts)
            r (row allowed counts (mapv #(/ % total) counts))
            raw (vec (repeatedly width #(/ (.nextInt rng 100) 11)))
            omega (/ (inc (.nextInt rng 10)) 10)
            after (support/update-row r omega raw)]
        (is (= (+' (*' omega total) (reduce +' 0 raw))
               (+' (reduce +' 0 (:count after)) (support/dropped r raw))))
        (is (= allowed (mapv pos? (:count after))))
        (is (= 1 (reduce +' 0 (:law after))))
        (is (:valid (support/check r after omega raw)))))))

(deftest malformed-carriers-return-reasons
  (doseq [[reason result]
          [[:row (support/valid nil)]
           [:row (support/law '(1 2 3))]
           [:row (support/novelty (sorted-map 0 :bad) 0)]
           [:support (support/valid (assoc one :allowed 2))]
           [:support (support/valid (assoc one :allowed [true nil]))]
           [:empty-support (support/valid (row [false false] [0 0] [0 0]))]
           [:count-width (support/valid (assoc one :count '(1 0)))]
           [:count-width (support/valid (assoc one :count [1]))]
           [:count (support/valid (assoc one :count [1.0 0]))]
           [:count (support/valid (assoc one :count [-1 0]))]
           [:count (support/valid (assoc one :count [0 0]))]
           [:count (support/valid (assoc one :count [1 1]))]
           [:law (support/valid (dissoc one :law))]
           [:law (support/valid (assoc one :law '(1 0)))]
           [:law (support/valid (assoc one :law [1]))]
           [:omega (support/update-row one 0 [0 0])]
           [:omega (support/update-row one 2 [0 0])]
           [:omega (support/update-row one 1.0 [0 0])]
           [:increment (support/update-row one 1 [0 -1])]
           [:increment (support/dropped one [0 nil])]
           [:increment-width (support/dropped one [0])]
           [:support (support/cell :true 1 1 0)]
           [:count (support/cell false 1 1 0)]
           [:index (support/novelty one -1)]
           [:index (support/novelty one 2)]
           [:options (support/temper one 0 nil)]
           [:tables (support/dense {:a [[1]] :b []})]
           [:table-shape (support/dense {:a [] :b [] :d [1]})]
           [:dense-counts (support/dense {:a [[0]] :b [] :d [1]})]
           [:matrix-shape (support/dense {:a [[1]] :b [[]] :d [1]})]
           [:raw (support/learn-forgetting {:a [unit] :b [] :d unit} nil 1 rates)]
           [:eta (support/learn-forgetting {:a [unit] :b [] :d unit} {:a [[0]] :b [] :d [1]} -1 rates)]
           [:forget-rates (support/learn-forgetting {:a [unit] :b [] :d unit}
                                                    {:a [[0]] :b [] :d [1]} 1 {})]
           [:omega (support/learn-forgetting {:a [unit] :b [] :d unit}
                                             {:a [[0]] :b [] :d [1]} 1 (assoc rates :b 0))]
           [:tensor-shape (support/learn-forgetting {:a [unit] :b [] :d unit}
                                                    {:a [[0]] :b [[[]]] :d [1]} 1 rates)]]]
    (is (= [:refused reason] ((juxt :status :reason) result)))))

(deftest dense-embedding-and-scaled-loss
  (is (= {:a [both both] :b [[both both]] :d both}
         (support/dense {:a [[1 1] [1 1]] :b [[[1 1] [1 1]]] :d [1 1]})))
  (let [raw {:a [[1 2] [1 2]] :b [[[1 2] [1 2]]] :d [1 2]}
        result (support/learn-forgetting {:a [one both] :b [[both one]] :d one}
                                         raw 1/2 {:a 1/2 :b 1/3 :d 1/4})]
    (is (= raw (:raw result)))
    (is (= {:a [1 0] :b [[0 1]] :d 2} (:dropped result)))
    (is (= [[1 0] [1 3/2]] (mapv :count (get-in result [:after :a]))))
    (is (= [[5/6 4/3] [5/6 0]] (mapv :count (get-in result [:after :b 0]))))
    (is (= [5/4 0] (get-in result [:after :d :count])))))
