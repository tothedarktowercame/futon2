(ns futon2.aif.wm.plan-ascent
  "Read a checked lower cell as a point message over plan finishes."
  (:require [clojure.set :as set]
            [futon2.aif.wm.lifecycle-hole-lines :as lines]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]
            [futon2.aif.wm.plan-squares :as squares])
  (:import [java.nio.charset StandardCharsets]))

(defn- refusal [reason]
  {:status :refused :reason reason})

(defn- positive-columns? [{:keys [B actions states observations]}]
  ;; Each action repeats its own forecast block over all source states.
  ;; The other blocks are structural zeros under learnTrial.
  (let [n (count states)
        width (count observations)]
    (and (pos? width) (seq actions) (= (count actions) (count B))
         (= n (* width (count actions)))
         (every? (fn [[i matrix]]
                   (let [start (* i width)]
                     (and (= n (count matrix))
                          (every? #(and (= n (count %))
                                        (every? (fn [x] (and (number? x) (pos? x)))
                                                (subvec % start (+ start width))))
                                  matrix))))
                 (map-indexed vector B)))))

(defn cell-marginal
  "LifecycleHoleCellNoveltyAscent.joint, cellMarginal and up.
  Sum the unit-major estimate over units, retaining K4 cell order."
  [{:keys [states observations]} estimate]
  (when (and (seq observations) (seq states) (vector? estimate)
             (= (count states) (count estimate))
             (every? #(and (number? %) (not (neg? %))) estimate))
    (apply mapv + (partition (count observations) estimate))))

(defn- point? [estimate cell index n]
  (cond
    (vector? estimate) (= estimate (assoc (vec (repeat n 0)) index 1))
    (map? estimate) (and (= 1 (get estimate cell))
                         (every? (fn [[key mass]]
                                   (or (= key cell) (and (number? mass) (zero? mass))))
                                 estimate))
    :else false))

(defn- after-catalogue [{:keys [bytes reading] :as table}]
  ;; P1 alone loses the cited passages. Re-read the supplied committed bytes
  ;; so a resolving citation can hold a want even when its row is still typed.
  (if-not (bytes? bytes)
    (refusal :missing-after-bytes)
    (let [text (String. ^bytes bytes StandardCharsets/UTF_8)
          parsed (p1/read-hole-table {:path (:path reading) :text text})]
      (if-not (= parsed (select-keys table [:status :reading :holes]))
        (refusal :after-reading-mismatch)
        (let [entries (lines/read-lines parsed text)
              fits (if (vector? entries) (filterv #(= :fit (:kind %)) entries) entries)]
          (squares/catalogue parsed bytes fits provisional/settings))))))

(defn- destination [catalogue unit cell]
  (let [start (:sigma0 catalogue)]
    (if (= :passing-witness (first cell))
      (set/union start (get-in catalogue [:squares (first unit) :yields]))
      start)))

(defn ascend
  "LifecycleHoleAscent.pointUp, seenUp, returnedUp and noVerdictUp.
  Supply the pinned K53 catalogue, the K15 before table, and the committed
  after table with its UTF-8 :bytes. Use K15 :decision, :checked, :enacted,
  :up and :finish. LifecycleHoleCellNoveltyAscent.cellMarginal gives the
  checked point after the support and turn-zero checks. An optional cell
  :estimate and the recorded joint estimate's marginal must agree with it."
  [catalogue before-table after-table {:keys [decision checked enacted up finish] :as lower}]
  (let [trial (:trial decision)
        model (:model trial)
        {:keys [cell index]} checked
        square (get-in catalogue [:squares (first enacted)])
        owner (get-in catalogue [:owners (first enacted)])
        estimate (cell-marginal model (get-in finish [:step 1 :stateEstimate]))
        n (count (:observations model))]
    (cond
      (= :refused (:status catalogue)) catalogue
      (= :refused (:status lower)) lower
      (= :refused (:status finish)) finish
      (not (positive-columns? model)) (refusal :nonpositive-forecast)
      (not (some #(and (number? %) (pos? %)) (get-in model [:E :weights])))
      (refusal :no-positive-habit)
      (not= {:kind :nothing} (first (:observations trial)) (first (:rcv finish)))
      (refusal :turn-zero-not-nothing)
      (not= (:reading before-table) (get-in catalogue [:pin :reading])
            (get-in (::observation/source (meta checked)) [:table :reading]))
      (refusal :plan-pin-mismatch)
      (not= (get-in before-table [:reading :path]) (get-in after-table [:reading :path]))
      (refusal :after-reading-mismatch)
      (not (and (observation/checked? checked)
                (= {:kind :said :value index} (get-in finish [:rcv 1]))
                (= cell (get-in model [:observations index]))
                (= enacted (:unit decision))))
      (refusal :unchecked-cell)
      (or (not (point? estimate cell index n))
          (and (contains? lower :estimate) (not (point? (:estimate lower) cell index n))))
      (refusal :non-point-estimate)
      (not (if (= #{} enacted)
             (= up {:kind :returned})
             (and (= 1 (count enacted)) (some? owner)
                  (= owner (:owner square) (get-in decision [:models enacted :hole]))
                  (= 1 (count (:yields square)))
                  (set/subset? (:yields square) (:facts catalogue))
                  (if (first cell)
                    (= up {:kind :verdict :hole-id owner :value (first cell)})
                    (= up {:kind :no-verdict :hole owner :cost (second cell)})))))
      (refusal :invalid-ascent)
      :else
      (let [expected (destination catalogue enacted cell)
            after (after-catalogue after-table)]
        (cond
          (= :refused (:status after)) after
          (not= expected (:sigma0 after))
          {:status :refused :reason :finish-mismatch :expected expected :held (:sigma0 after)}
          :else
          {:status :ok :finish expected :message {:kind :point :finish expected}
           :checks {:positive-forecasts true :positive-habit true :turn-zero-nothing true
                    :point-cell cell :held-after true}})))))

(defn next-finishes
  "Return the K52 :finishes vector in lower-run order, starting at zero.
  Never prepend a default start or skip a refused ascent."
  [plan-trial ascents]
  (let [domain (set (map :finish (get-in plan-trial [:model :states])))]
    (reduce (fn [finishes {:keys [status finish message] :as ascent}]
              (cond
                (= :refused status) (reduced ascent)
                (not (and (= :ok status) (= message {:kind :point :finish finish})
                          (contains? domain finish)))
                (reduced (refusal :invalid-finish))
                :else (conj finishes finish)))
            [] ascents)))
