(ns futon2.aif.want-term-ports-agree-test
  "PC-C5: the two Clojure ports of Lean WantFreeEnergy.wantTerm agree.

  Port (1) is the reference port `futon2.aif.want-free-energy/want-term`
  (chance q w = sum_o q(o)*c(o) exact, wantTerm = -log chance).
  Port (2) is the inline want term of the shared scorer
  `futon2.aif.cascade-observation-scoring` (:want-term in
  certificate g-terms, the per-step terms computed by
  `futon2.aif.observation-model`'s want-chance when the
  :want-free-energy/v1 law is on).

  Port (2) is driven only through the shared scorer's public entry
  `rank-cascade-actions`, on the smallest candidate that yields each
  prediction (one pattern, horizon 1, belief {#{} 1}), exactly as
  cascade-coapply-g's score-one turns the law on. No private function is
  called with #'.

  Q9 build 3 (AUTH-q9-task-choice-factorized-c-2026-12-12): the scorer's
  schedule entry is the factorised {:completion c1 :relevance c2}
  (outcome-modalities/modality-entry of the terminal distribution), and its
  want term is the SUM over the two modalities of the reference port's
  want term on that modality's marginal prediction; its chance is the
  PRODUCT of the per-modality chances. So port (1) is applied per modality
  and summed; the flat sum_o q(o)*c(o) is no longer the scorer's chance.

  Agreement cases: a terminal point mass, and two two-outcome mixtures,
  all under the ruled terminal class preference, since H1 (e7cee6e29)
  counts 55/35/5/5/15 over 115:
  {:focused 11/23 :related 7/23 :unrelated 1/23 :stop-the-line 1/23
   :ending/not-yet-evaluated 3/23} (was 11/20 7/20 1/20 1/20 over 100).
  Lean's C for this is WantFreeEnergy.clickTerminalWant, restated to
  11/23 7/23 1/23 1/23 3/23 in mathlib4 e3cd06ad1d.

  The zero-preference case (an outcome with 0 preference mass carrying
  prediction mass) is a RECORDED DIFFERENCE, not a weakened agreement:
  port (2), driven through its public entry with the production flags
  cascade-coapply-g passes (:require-finite-risk? true), refuses the
  candidate (:inadmissible-risk) before any want term is ranked -- risk
  is computed in the same pass and is :infinite whenever a predicted
  outcome has 0 preference mass. Port (1) refuses the same case outright
  (:invalid-want-effect; hard wants are deferred). See
  `recorded-difference-zero-preference-outcome`."
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.cascade-observation-scoring :as scorer]
            [futon2.aif.cascade-policy :as policy]
            [futon2.aif.cascade-shape-g :as shape]
            [futon2.aif.outcome-modalities :as om]
            [futon2.aif.want-free-energy :as wfe]))

(def a ["T" :a])
(def c ["T" :c])

(defn pattern [id needs produces theta]
  (assoc (policy/token-interpretation id {:guard {:needs needs :forbids produces}
                                         :produces produces}) :theta theta))

(defn candidate [id patterns]
  {:kind :cascade-candidate :id id :target "T"
   :precedence {:co-apply {:units (vec (keys patterns)) :descent [] :patterns patterns}}})

(def terminal shape/terminal-class-preference)

(defn class-model
  "The genuine class observation channel; terminal distribution overridable."
  ([] (class-model terminal))
  ([terminal-distribution]
   (shape/class-emission-model "T" #{a c} #{c} 1 :focused
                               {:status :synthetic :source "PC-C5 want-term ports fixture"}
                               terminal-distribution)))

(defn want-opts
  "The options cascade-coapply-g/score-one passes to the shared scorer's
  public entry, minus its private bookkeeping: :want-free-energy/v1 on,
  prediction-only, raw-cumulative, no parameter information."
  [model]
  {:horizon-steps 1
   :observation-model model
   ::scorer/comparison-validated? true
   :g-normalization :raw-cumulative
   :parameter-information-mode :none
   :prediction-only? true
   :g-law :want-free-energy/v1})

(defn scored-entry
  "Run port (2) end to end: rank-cascade-actions on one theta-candidate
  under belief {#{} 1}; returns the single entry (throws on refusal map)."
  [theta terminal-distribution]
  (let [rs (scorer/rank-cascade-actions
            {:cascade-belief {#{} 1}}
            [(candidate :pc5 {:p (pattern :p #{} #{c} theta)})]
            (want-opts (class-model terminal-distribution)))]
    (is (vector? rs) (pr-str rs))
    (is (= 1 (count rs)) (pr-str rs))
    (first rs)))

(defn scorer-want
  "Port (2)'s want term: the :want-term of certificate g-terms (the
  horizon-sum of the per-step terms)."
  [theta terminal-distribution]
  (let [e (scored-entry theta terminal-distribution)
        total (get-in e [:certificate :g-terms :want-term])
        steps (get-in e [:certificate :steps])]
    (is (number? total) (pr-str e))
    (is (== total (reduce + 0.0 (map :want-term steps)))
        "g-terms :want-term is the sum of the per-step want terms")
    (is (= 1 (count steps)) "horizon 1: one terminal step")
    [total (first steps)]))

(defn agree-within-1e-12 [x y]
  (is (number? x) (pr-str x))
  (is (number? y) (pr-str y))
  (is (< (Math/abs (- (double x) (double y))) 1e-12)
      (str "ports disagree: want-free-energy/want-term " x
           " vs scorer :want-term " y)))

(defn agrees
  "PREDICTION is the flat terminal prediction; WANT-EFFECTS is
  {:completion w1 :relevance w2}, the factorised C restricted to the keys
  of each modality's marginal prediction (Q9 build 3)."
  [theta prediction want-effects]
  (let [[total step] (scorer-want theta terminal)
        entry (om/modality-entry terminal)
        marginals (om/marginals prediction)
        direct (+ (wfe/want-term (:completion marginals) (:completion want-effects))
                  (wfe/want-term (:relevance marginals) (:relevance want-effects)))]
    ;; the prediction the candidate actually produced, verbatim from the
    ;; scorer's own certificate
    (is (= prediction (:prediction step)) (pr-str step))
    (is (= want-effects
           {:completion (select-keys (:completion entry) (keys (:completion marginals)))
            :relevance (select-keys (:relevance entry) (keys (:relevance marginals)))})
        "the want effects are the scorer's factorised C, per modality")
    ;; port 1 per modality on that prediction's marginals, product of chances
    (is (= (*' (reduce + 0 (for [[o p] (:completion marginals)]
                             (*' p (get-in entry [:completion o] 0))))
               (reduce + 0 (for [[o p] (:relevance marginals)]
                             (*' p (get-in entry [:relevance o] 0)))))
           (:chance step))
        "the step's exact rational chance is prod_m sum_o q_m(o)*c_m(o)")
    (agree-within-1e-12 direct total)))

(deftest point-mass-agrees
  ;; theta 1: the rollout is certain to produce c, so the terminal class
  ;; prediction is the point mass {:focused 1}; port 1's want effect is
  ;; {:focused 11/23} (the same ruled C, keys exactly the prediction's;
  ;; H1: 55/115 = 11/23, was 11/20). wantTerm = -ln(11/23) = 0.73760.
  ;; Q9 build 3: the flat 11/23 projects to completion {completed 19/23}
  ;; and relevance {focused 11/38} (11/19 conditioned, halved by the
  ;; :not-observed row); chance 19/23 * 11/38 = 11/46 (was 11/23), want
  ;; term ln(46/11) = -ln(11/23) + ln 2.
  (agrees 1 {:focused 1} {:completion {:completed 19/23}
                          :relevance {:focused 11/38}})
  (is (= 11/46 (:chance (second (scorer-want 1 terminal))))))

(deftest two-outcome-mixture-agrees
  ;; theta 9/10: prediction {:focused 9/10 :stop-the-line 1/10} (the shape
  ;; of WantFreeEnergyWitness.chance_nine_in_ten); chance is exactly
  ;; 9/10*11/23 + 1/10*1/23 = 99/230 + 1/230 = 10/23 (H1; was 1/2 under
  ;; 11/20, 1/20).
  ;; Q9 build 3: per modality, completion {completed 9/10 stopped 1/10}
  ;; against {19/23 1/23} gives 86/115, relevance {focused 9/10
  ;; not-observed 1/10} against {11/38 1/2} gives 59/190; chance is the
  ;; product 2537/10925 (was 10/23).
  (agrees 9/10 {:focused 9/10 :stop-the-line 1/10}
          {:completion {:completed 19/23 :stopped 1/23}
           :relevance {:focused 11/38 :not-observed 1/2}})
  (is (= 2537/10925 (:chance (second (scorer-want 9/10 terminal))))))

(deftest second-two-outcome-mixture-agrees
  ;; theta 1/4: prediction {:focused 1/4 :stop-the-line 3/4}; chance
  ;; exactly 1/4*11/23 + 3/4*1/23 = 11/92 + 3/92 = 7/46 (H1; was 7/40
  ;; under 11/20, 1/20; WantFreeEnergyIndexed.alignment_terminal_mass
  ;; says 7/46 since mathlib4 e3cd06ad1d).
  ;; Q9 build 3: completion 1/4*19/23 + 3/4*1/23 = 11/46, relevance
  ;; 1/4*11/38 + 3/4*1/2 = 17/38; chance 187/1748 (was 7/46).
  (agrees 1/4 {:focused 1/4 :stop-the-line 3/4}
          {:completion {:completed 19/23 :stopped 1/23}
           :relevance {:focused 11/38 :not-observed 1/2}})
  (is (= 187/1748 (:chance (second (scorer-want 1/4 terminal))))))

(deftest recorded-difference-zero-preference-outcome
  ;; A terminal preference with 0 mass on :stop-the-line while the
  ;; prediction (theta 1/2) puts 1/2 mass there: the deferred hard-want
  ;; case. Neither port produces a number; they refuse DIFFERENTLY, and
  ;; both actual results are recorded here.
  ;;   port (2), public entry + production flags: refusal, kind
  ;;     :inadmissible-risk (risk is :infinite in the same pass; the
  ;;     want-chance itself would be 1/2*1 + 1/2*0 = 1/2, but no :want-term
  ;;     is emitted or ranked).
  ;;   port (1): want-effect refuses the 0-valued effect outright
  ;;     (:invalid-want-effect; hard wants are deferred, Joe 2026-11-25).
  (let [zero-pref {:focused 1 :related 0 :unrelated 0 :stop-the-line 0}
        result (scorer/rank-cascade-actions
                {:cascade-belief {#{} 1}}
                [(candidate :pc5 {:p (pattern :p #{} #{c} 1/2)})]
                (assoc (want-opts (class-model zero-pref))
                       :require-finite-risk? true))]
    (is (map? result) (pr-str result))
    (is (= :inadmissible-risk (:kind result)) (pr-str result))
    (is (not (contains? result :want-term)))
    (is (= :pc5 (:candidate result))
        "the refusal names the candidate, retained")
    (is (thrown-with-msg?
         clojure.lang.ExceptionInfo
         #"want effect values must be in \(0, 1\]"
         (wfe/want-term {:focused 1/2 :stop-the-line 1/2}
                        {:focused 1 :stop-the-line 0}))
        "port 1 refuses the hard want instead of producing a number")))
