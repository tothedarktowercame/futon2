(ns futon2.aif.selection-remaining-g-test
  "R14 piece 5c: selection-remaining-g/remaining-g, G at click t over epochs
  t..T from the belief conditioned on the endings observed at 1..t-1.

  Hand values. C at the horizon is {:focused 11/23 :related 7/23 :unrelated
  1/23 :stop-the-line 1/23 :ending/not-yet-evaluated 3/23} (E-kimi-task-592
  item 2: the null outcome sits at the intermediate preference). An epoch's G
  is -ln(sum_o q(o) C(o)) (the want term; one-hot A, so ambiguity is 0) minus
  the expected novelty of its enabled frontier units, 1/(a+b)/2 = 1/4 for one
  Beta(1,1) unit; a HELD epoch (item 1) fires nothing, so it earns no novelty
  and re-emits the carried belief under the last pick's model. T-1 is linked
  with :below 1/2, so D is a two-point mixture: with [T-1
  :benefit-below] T-1 emits its class (:related, relation :associated),
  without it :unrelated. T-2 is unlinked (point mass) and emits :focused once
  T-1 can begin."
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.selection-canonical-g :as sg]
            [futon2.aif.selection-remaining-g :as rg]))

(def facts {"T-1" {:status :ready} "T-2" {:status :ready}})
(def r1-of (fn [p] (if (= p "T-1") {:status :linked :below 1/2} {:status :unlinked})))

(def chain {:id :chain :patterns ["only-what-can-start-now"] :pick "T-1" :picks ["T-1" "T-2"]
            :relation-class :associated :relation-classes [:associated :focus]})
(def one (-> chain (dissoc :picks :relation-classes) (assoc :id :one)))
(def back {:id :back :patterns ["only-what-can-start-now"] :pick "T-1" :picks ["T-1" "T-2" "T-1"]
           :relation-class :associated :relation-classes [:associated :focus :associated]})

(defn- ln [x] (Math/log x))
(def nu 1/4)
(defn- close? [a b] (and (number? a) (< (Math/abs (- (double a) (double b))) 1e-12)))

(defn- policy [id actions] {:id id :cascade-id id :actions actions})
(defn- seen [k action cls] {:epoch k :action action :ending-class cls :F {}})

(deftest two-epoch-trial-hand-g
  (let [ctx (sg/scoring-context [chain one] facts sg/interpretations r1-of)
        trial {:T 2 :observed [(seen 1 "T-1" :related)]
               :policies [(policy :chain ["T-1" "T-2"])
                          (policy :one ["T-1" :stop])
                          {:id :stopping :cascade-id :stopping :actions [:stop :stop]}]}
        g (fn [t id] (get-in (rg/remaining-g ctx trial t) [:by-policy id]))
        ;; Q9 build 3: each term is -ln C1(completed) - ln C2(class) under
        ;; the factorised seeds; for a prediction certain to complete this
        ;; is -ln of the seeds' joint mass, focused 12/61, related 6/61,
        ;; unrelated 4/61, null 11/122 (were 11/23 7/23 1/23 3/23 flat).
        e1 (- (- (ln 5/61)) nu)           ; T-1 from D: q {:related 1/2 :unrelated 1/2} (was 4/23)
        ;; T-2 once T-1 can begin: q {:focused 1}. Its unit starts at
        ;; Beta(2,1), not Beta(1,1): only-what-can-start-now fired on the
        ;; chain's earlier pick T-1 (ca062096f, read on the epoch path since
        ;; claude-32 2026-12-12), and cascade-coapply-g/beta-novelty
        ;; (Lean PatternThetaNovelty.novelty_eq) is 1/(2+1)/2 = 1/6. Was
        ;; nu = 1/4 here: e2-chain rises by 1/12, and so does t = 1's sum.
        e2-chain (- (- (ln 12/61)) 1/6)  ; was 11/23
        held-one (- (ln 5/61))            ; :one's held epoch (was 4/23): T-1's model, the
                                          ; carried mixture, no novelty re-earned
        held-related (- (ln 6/61))        ; ...conditioned on :related: q {:related 1} (was 7/23)
        stop (- (ln 11/122))]             ; the empty action: q {:ending/not-yet-evaluated 1} (was 3/23)
    (testing "t = 1: the sum over epochs 1..T from D"
      (is (close? (+ e1 e2-chain) (:G (g 1 :chain))))
      (is (close? (+ e1 held-one) (:G (g 1 :one))))
      (is (close? (+ stop stop) (:G (g 1 :stopping))))
      (is (= [1 2] (:summed-epochs (g 1 :chain))))
      (is (not-any? :conditioning (:epochs (g 1 :chain))) "nothing observed at t = 1"))
    (testing "t = 2: epoch 2 only, after conditioning epoch 1 on :related"
      (is (close? e2-chain (:G (g 2 :chain))))
      (is (close? held-related (:G (g 2 :one))))
      (is (close? stop (:G (g 2 :stopping))))
      (is (= [2] (:summed-epochs (g 2 :chain))))
      (is (= {:status :conditioned :observed-class :related :evidence 1/2 :a-source :one-hot-synthetic}
             (:conditioning (first (:epochs (g 2 :chain)))))))
    (testing "a stop epoch is not conditioned, whatever was observed"
      (is (= {:status :not-conditioned :reason :empty-action}
             (:conditioning (first (:epochs (g 2 :stopping))))))
      (let [r (rg/remaining-g ctx (assoc trial :observed [(seen 1 :stop :stop-the-line)]) 2)]
        (is (= {:status :not-conditioned :reason :empty-action}
               (:conditioning (first (get-in r [:by-policy :stopping :epochs])))))))
    (testing "an observed entry with :term :none is not conditioned"
      (let [r (rg/remaining-g ctx (assoc trial :observed [{:epoch 1 :action :stop :term :none
                                                           :reason :empty-action-no-ending}]) 2)]
        (is (= {:status :not-conditioned :reason :no-terminal-ending
                :entry-reason :empty-action-no-ending}
               (:conditioning (first (get-in r [:by-policy :chain :epochs])))))))))

(deftest g-at-t3-depends-on-the-epoch-1-observation
  (let [ctx (sg/scoring-context [back] facts sg/interpretations r1-of)
        trial (fn [cls] {:T 3 :observed [(seen 1 "T-1" cls) (seen 2 "T-2" :focused)]
                         :policies [(policy :back ["T-1" "T-2" "T-1"])]})
        g3 (fn [cls] (get-in (rg/remaining-g ctx (trial cls) 3) [:by-policy :back]))]
    (testing "epoch 3 picks T-1 again; its [T-1 :can-begin] already holds, so no novelty"
      ;; Q9 build 3: 7/23 -> 6/61, 1/23 -> 4/61, 4/23 -> 5/61 (seeds joint).
      (is (close? (- (ln 6/61)) (:G (g3 :related)))
          ":related keeps only the states with [T-1 :benefit-below]")
      (is (close? (- (ln 4/61)) (:G (g3 :unrelated)))
          ":unrelated keeps only the states without it")
      (is (not (close? (:G (g3 :related)) (:G (g3 :unrelated))))))
    (testing "a missed prediction keeps the forward belief (SPM spm_log floor)"
      (let [r (g3 :focused)]
        (is (close? (- (ln 5/61)) (:G r)))
        (is (= :prediction-missed (get-in r [:epochs 0 :conditioning :status])))
        (is (= {:related 1/2 :unrelated 1/2} (get-in r [:epochs 2 :q])))))
    (testing "at t = 1 the observation is not read"
      (is (= (:G (get-in (rg/remaining-g ctx (trial :related) 1) [:by-policy :back]))
             (:G (get-in (rg/remaining-g ctx (trial :unrelated) 1) [:by-policy :back])))))))

(deftest remaining-g-at-t1-reproduces-score-epochs
  (testing "at t = 1 every epoch is score's own epoch: same q per epoch"
    (let [ctx (sg/scoring-context [chain one] facts sg/interpretations r1-of)
          out (sg/score [chain one] facts sg/interpretations r1-of 3)
          trial {:T 3 :observed []
                 :policies [(policy :chain ["T-1" "T-2" :stop]) (policy :one ["T-1" :stop :stop])
                            {:id :stopping :cascade-id :stopping :actions [:stop :stop :stop]}]}
          r (rg/remaining-g ctx trial 1)]
      (doseq [[id row] (assoc (:by-id out) :stopping (:stopping out))]
        (is (= (:ending-predictions row) (mapv :q (get-in r [:by-policy id :epochs])))))
      (testing "a single pick's epoch 1 is its scored row: the same G"
        (is (= (get-in out [:by-id :one :G-cascade])
               (get-in r [:by-policy :one :epochs 0 :G])))))))

(deftest remaining-g-refusals
  (let [ctx (sg/scoring-context [chain one] facts sg/interpretations r1-of)
        trial {:T 2 :observed [] :policies [(policy :chain ["T-1" "T-2"])]}
        kind (fn [f] (try (f) nil (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))]
    (is (= :epoch-invalid (kind #(rg/remaining-g ctx trial 0))))
    (is (= :epoch-invalid (kind #(rg/remaining-g ctx trial 3))))
    (is (= :observations-missing (kind #(rg/remaining-g ctx trial 2))))
    (is (= :observed-entry-invalid
           (kind #(rg/remaining-g ctx (assoc trial :observed [(seen 2 "T-1" :related)]) 2))))
    (is (= :trial-actions-mismatch
           (kind #(rg/remaining-g ctx (assoc trial :policies [(policy :chain ["T-2" "T-1"])]) 1))))
    (is (= :policy-not-in-context
           (kind #(rg/remaining-g ctx (assoc trial :policies [(policy :nope ["T-1" :stop])]) 1))))))
