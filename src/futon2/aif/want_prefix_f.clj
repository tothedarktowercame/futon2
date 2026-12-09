(ns futon2.aif.want-prefix-f
  "R8 piece 5, first half: the free energy F of the steps a want cascade has
  had, from its observed steps (`want-step-record/steps`) and the want
  reader's error rates (`want-reader-rates/rates`), or a typed absence. Pure;
  called by nothing yet.

  One step is one reader verdict about one pattern on one click. Its F is
  -log of the verdict's chance, `verdictChance θ fn fp o` of the Lean
  `DarkTower.WarMachine.WantStep` (darktower d4ae2a058e):
    stood   (o = true):  (1 - fn) θ + fp (1 - θ)
    refuted (o = false): fn θ + (1 - fp) (1 - θ)
  and theorem `wantStep_F` proves F = -log(verdictChance) for ONE step, under
  0 <= θ, fn, fp <= 1 and 0 < verdictChance.

  Where it is used. Not at the want choice: every candidate is scored before
  any of the click's observations, so F is common to them all and cancels
  (Lean `DarkTower.WarMachine.WantFCommon`, darktower f6a8929e09). Off the
  click, for R9 and R17: one F over all the verdicts the machine has had, the
  sum of each verdict's -log chance (R8 piece 5c). NOT PROVED: that this F is
  the sum of the single-verdict F of `wantStep_F`; the Lean for more than one
  verdict is owed by claude-11. `prefix-f` takes the sum on that reading.

  θ for a step is the want scorer's own chance that the pattern stands, from
  the counts the scorer read on that click: (stood + 1) / (stood + refuted + 2).
  `want-cascade-acceptance` computes it inline in `score` from the private
  `counts-of`, so no public function can be called; the same arithmetic is
  written here and the tests pin it against the scorer's acceptance chance of
  a one-node cascade, which equals θ."
  (:require [futon2.aif.want-step-record :as step-record]))

(def schema :wm/want-prefix-f-v1)

(defn- theta
  "The scorer's θ from a step's COUNTS {:stood n :refuted m}."
  [{:keys [stood refuted]}]
  (/ (inc stood) (+ stood refuted 2)))

(defn- verdict-chance
  "Lean `verdictChance θ fn fp o`, exact. VERDICT :stood is o = true."
  [th fneg fpos verdict]
  (if (= :stood verdict)
    (+ (* (- 1 fneg) th) (* fpos (- 1 th)))
    (+ (* fneg th) (* (- 1 fpos) (- 1 th)))))

(defn- step-name [s] [(:run-id s) (:row-id s) (:pattern s)])

(defn- count? [x] (and (integer? x) (not (neg? x))))

(defn- rate? [x] (and (rational? x) (<= 0 x 1)))

(defn- step-ok? [s]
  (and (map? s)
       (count? (get-in s [:counts :stood]))
       (count? (get-in s [:counts :refuted]))
       (contains? #{:stood :refuted} (:verdict s))))

(defn- refused [reason cause]
  {:schema schema :status :refused :reason reason :cause cause})

(defn prefix-f
  "F of the observed steps of one want cascade.

  STEPS-RESULT is what `want-step-record/steps` returns, RATES-RESULT what
  `want-reader-rates/rates` returns. Checks, in this order; nothing throws:
  - STEPS-RESULT not a :complete or :incomplete steps result of schema
    :wm/want-step-record-v1 (a refusal, or anything else):
    {:status :refused :reason :steps-refused :cause STEPS-RESULT}
  - RATES-RESULT not :measured or :unmeasured, or measured with a rate that is
    not a rational in [0, 1]: {:status :refused :reason :rates-refused :cause ..}
  - complete with zero steps: {:status :not-applicable :reason :no-history}
  - :incomplete: {:status :not-supplied :reason :steps-incomplete
    :without-observation n :whys {why count}}
  - rates :unmeasured: {:status :not-supplied :reason :reader-rates-unmeasured
    :rates-reason kw}
  - a step that is not well formed (counts not natural numbers, verdict not
    :stood or :refuted): {:status :refused :reason :step-malformed :step name}
  - a step whose verdict chance is 0: {:status :not-supplied
    :reason :verdict-had-zero-chance :step [run-id row-id pattern]}
  Otherwise {:status :supplied :F sum :steps n :policy-key :per-step
  [{:run-id :row-id :pattern :theta :chance :F}] :rates {:false-neg :false-pos}
  :census-digest}. θ and chance are exact rationals; F is a double, the sum of
  -log(chance) over the steps in the order STEPS-RESULT gives them (the sum is
  the unproved reading named in the namespace docstring). No result other than
  :supplied has an :F key."
  [steps-result rates-result]
  (let [base {:schema schema :policy-key (:policy-key steps-result)}
        steps (:steps steps-result)]
    (cond
      (not (and (map? steps-result)
                (= step-record/schema (:schema steps-result))
                (contains? #{:complete :incomplete} (:status steps-result))
                (sequential? steps)))
      (refused :steps-refused steps-result)

      (not (and (map? rates-result)
                (case (:status rates-result)
                  :measured (and (rate? (:false-neg rates-result))
                                 (rate? (:false-pos rates-result)))
                  :unmeasured true
                  false)))
      (refused :rates-refused rates-result)

      (and (= :complete (:status steps-result)) (empty? steps))
      (assoc base :status :not-applicable :reason :no-history)

      (= :incomplete (:status steps-result))
      (let [without (:without-observation steps-result)]
        (assoc base :status :not-supplied :reason :steps-incomplete
               :without-observation (count without)
               :whys (frequencies (map :why without))))

      (= :unmeasured (:status rates-result))
      (assoc base :status :not-supplied :reason :reader-rates-unmeasured
             :rates-reason (:reason rates-result))

      :else
      (let [{fneg :false-neg fpos :false-pos} rates-result]
        (if-let [bad (first (remove step-ok? steps))]
          (assoc base :status :refused :reason :step-malformed
                 :step (if (map? bad) (step-name bad) bad))
          (let [per-step (mapv (fn [s]
                                 (let [th (theta (:counts s))
                                       chance (verdict-chance th fneg fpos (:verdict s))]
                                   {:run-id (:run-id s) :row-id (:row-id s) :pattern (:pattern s)
                                    :theta th :chance chance
                                    :F (when (pos? chance) (- (Math/log (double chance))))}))
                               steps)]
            (if-let [zero (first (remove #(pos? (:chance %)) per-step))]
              (assoc base :status :not-supplied :reason :verdict-had-zero-chance
                     :step (step-name zero))
              (assoc base :status :supplied
                     :F (reduce + (map :F per-step))
                     :steps (count per-step)
                     :per-step per-step
                     :rates {:false-neg fneg :false-pos fpos}
                     :census-digest (:census-digest steps-result)))))))))
