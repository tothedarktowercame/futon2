(ns futon2.aif.selection-canonical-g-test
  "Selection G over cascades (Joe, 2026-11-13; Lean SelectionGOverCascades).
  The field is the Lucy ladder case that abstained :insufficient-comparison:
  tickets 08 and 09 ready with equal Giraffe facts, 09 alone placed under a way."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.selection-canonical-g :as sg]))

(def facts
  {"T-08" {:status "ready" :unblocks 0 :cone 0 :prerequisites []
           :placement {:status "open" :action "work" :ways []}}
   "T-09" {:status "ready" :unblocks 0 :cone 0 :prerequisites []
           :placement {:status "open" :action "work" :ways ["one-queryable-self-account"]}}})

(defn- g [entries id] (get-in (sg/score entries facts) [:by-id id :G-cascade]))

(def only ["only-what-can-start-now"])
(def giraffe ["only-what-can-start-now" "prepare-the-ground" "what-others-wait-on-first"])
(def serves ["only-what-can-start-now" "serves-a-way" "what-others-wait-on-first"])
(def operator-focus ["only-what-can-start-now" "the-operator-asked"])

(deftest focused-pick-has-lower-canonical-g-than-an-identical-unrelated-pick
  (let [same-facts {"T-focus" (facts "T-08")
                    "T-elsewhere" (facts "T-08")}
        entries [{:id :operator-focus :patterns operator-focus :pick "T-focus"
                  :relation-class :focus}
                 {:id :ordinary :patterns only :pick "T-elsewhere"
                  :relation-class :useful-elsewhere}]
        result (sg/score entries same-facts)
        focus-row (get-in result [:by-id :operator-focus])
        other-row (get-in result [:by-id :ordinary])]
    (is (nil? (:refusal result)))
    (is (= ["only-what-can-start-now" "the-operator-asked"]
           (get-in result [:fired :operator-focus])))
    (is (< (:G-cascade focus-row) (:G-cascade other-row)))
    ;; Q9 build 3: risk is the sum of the two modality costs against the
    ;; factorised seeds entry, -ln C1(completed) - ln C2(class):
    ;; focused -ln(44/61) - ln(3/11) = ln(61/12) (was -ln 11/23),
    ;; unrelated -ln(44/61) - ln(1/11) = ln(61/4) (was -ln 1/23).
    (is (< (Math/abs (- (Math/log (/ 61.0 12.0))
                        (get-in focus-row [:certificate :g-terms :risk])))
           1e-12))
    (is (< (Math/abs (- (Math/log (/ 61.0 4.0))
                        (get-in other-row [:certificate :g-terms :risk])))
           1e-12))))

(deftest empty-focus-cascade-does-not-change-another-cascades-g
  (let [ordinary {:id :ordinary :patterns only :pick "T-08"
                  :relation-class :useful-elsewhere}
        baseline (sg/score [ordinary] facts)
        with-empty (sg/score [ordinary {:id :operator-focus
                                        :patterns operator-focus
                                        :pick nil}]
                             facts)]
    (is (= (get-in baseline [:by-id :ordinary :G-cascade])
           (get-in with-empty [:by-id :ordinary :G-cascade])))
    (is (= (get-in with-empty [:stopping :G-cascade])
           (get-in with-empty [:by-id :operator-focus :G-cascade])))))

(deftest named-later-item-makes-prepare-the-ground-a-distinct-policy
  (let [groundwork {:status :present :item "T-later"
                    :edge {:kind :depends-on :quote "later needs this"
                           :source-pin {:path "/repo/later.md" :sha256 "abc"
                                        :line 4 :quote "later needs this"}}}
        fs {"T-pick" {:status :ready :cone 2 :unblocks 1 :prerequisites []
                       :named-later-item groundwork}}
        entries [{:id :operator-focus :patterns operator-focus :pick "T-pick"
                  :relation-class :focus}
                 {:id :giraffe-order :patterns giraffe :pick "T-pick"
                  :relation-class :focus}]
        result (sg/score entries fs)]
    (is (contains? (sg/fact-tokens "T-pick" (fs "T-pick") :focus)
                   ["T-pick" :named-later-item]))
    (is (= ["only-what-can-start-now" "prepare-the-ground"
            "what-others-wait-on-first"]
           (get-in result [:fired :giraffe-order])))
    (is (not= (get-in result [:by-id :operator-focus :G-cascade])
              (get-in result [:by-id :giraffe-order :G-cascade])))
    (is (= groundwork (get-in result [:named-later-items "T-pick"])))))

(deftest cone-alone-does-not-invent-a-named-later-item
  (let [fact {:status :ready :cone 3 :unblocks 0 :prerequisites []
              :named-later-item {:status :absent
                                 :reason :named-later-item-edge-absent}}
        result (sg/score [{:id :giraffe-order :patterns giraffe :pick "T-pick"
                           :relation-class :focus}]
                         {"T-pick" fact})]
    (is (not (contains? (sg/fact-tokens "T-pick" fact :focus)
                        ["T-pick" :named-later-item])))
    (is (= ["only-what-can-start-now"]
           (get-in result [:fired :giraffe-order])))
    (is (= :named-later-item-edge-absent
           (get-in result [:named-later-items "T-pick" :reason])))))

(deftest same-pick-same-patterns-same-g
  (let [es [{:id :a :patterns only :pick "T-08" :relation-class :useful-elsewhere}
            {:id :b :patterns only :pick "T-08" :relation-class :useful-elsewhere}]]
    (is (number? (g es :a)))
    (is (= (g es :a) (g es :b)))))

(deftest same-pick-different-firing-patterns-different-g
  (testing "Joe's ruling: G is over the cascade, not its pick. The pick-only
            scorer (outer-score) gives these two one G by construction."
    (let [es [{:id :plain :patterns only :pick "T-09" :relation-class :useful-elsewhere}
              {:id :way :patterns serves :pick "T-09" :relation-class :useful-elsewhere}]]
      (is (number? (g es :plain)))
      (is (not= (g es :plain) (g es :way)))
      (is (< (g es :way) (g es :plain))
          "serves-a-way fires on T-09's placement: one more pattern's novelty"))))

(deftest ladder-field-orders-classes-against-the-null-fallback
  ;; E-kimi-task-592 item 2: stopping now observes the null outcome at the
  ;; intermediate preference 3/23 (Smith 2022 :514), so it is the fallback
  ;; that beats a pick whose ending is unrelated -- no longer the worst row.
  ;; Q9 build 3 moved the order: under the factorised seeds null costs
  ;; ln(122/11) = 2.4061 and unrelated ln(61/4) = 2.7246, a gap of
  ;; ln(11/8) = 0.3185 (was ln 3 = 1.0986 between ln(23/3) and ln 23).
  ;; Stopping still beats the unrelated pick with one pattern's novelty
  ;; (0.25, G 2.4746) but no longer the one with two (0.5, G 2.2246).
  (let [es [{:id :only-what-can-start-now :patterns only :pick "T-08" :relation-class :useful-elsewhere}
            {:id :find-out-before-building :patterns ["find-out-before-building"] :pick :no-pick}
            {:id :giraffe-order :patterns giraffe :pick "T-08" :relation-class :useful-elsewhere}
            {:id :serves-a-way :patterns serves :pick "T-09" :relation-class :useful-elsewhere}]
        r (sg/score es facts)
        G #(get-in r [:by-id % :G-cascade])
        stop (get-in r [:stopping :G-cascade])]
    (is (nil? (:refusal r)))
    (testing "patterns that cannot fire on the pick add nothing"
      (is (= (G :only-what-can-start-now) (G :giraffe-order))))
    (is (< (G :serves-a-way) stop (G :only-what-can-start-now))
        "build 3: holding beats an unrelated pick with 0.25 novelty, not one with 0.5")
    (is (= stop (G :find-out-before-building)) "no pick scores as stopping")))

(deftest patternless-cascade-with-a-pick-ends-stop-the-line
  ;; E-kimi-task-592 item 2: a patternless cascade NOMINATES a pick; it never
  ;; reaches its acceptance, so its ending is :stop-the-line (risk -ln 1/23,
  ;; no novelty). Only the pickless stopping policy emits the null outcome.
  ;; Q9 build 3: stop-the-line costs -ln C1(stopped) - ln C2(not-observed)
  ;; = -ln(6/61) - ln(1/2) = ln(61/3) (was -ln 1/23); null ln(122/11).
  (let [es [{:id :empty :patterns [] :pick "T-08" :relation-class :useful-elsewhere}]
        r (sg/score es facts)]
    (is (< (get-in r [:stopping :G-cascade]) (get-in r [:by-id :empty :G-cascade]))
        "stopping (null outcome, -ln 3/23) is preferred to a nominated pick
         that never begins (stop-the-line, -ln 1/23)")
    (is (< (Math/abs (- (Math/log (/ 61.0 3.0)) (get-in r [:by-id :empty :G-cascade])))
           1e-12))))

(deftest uninterpreted-pattern-refuses
  (is (thrown-with-msg? clojure.lang.ExceptionInfo #"no interpretation"
                        (sg/score [{:id :x :patterns ["take-the-cheap-win"] :pick "T-08"
                                    :relation-class :useful-elsewhere}] facts))))

(deftest fired-patterns-are-recorded-for-requirements-q12
  (let [es [{:id :only-what-can-start-now :patterns only :pick "T-08" :relation-class :useful-elsewhere}
            {:id :giraffe-order :patterns giraffe :pick "T-08" :relation-class :useful-elsewhere}
            {:id :serves-a-way :patterns serves :pick "T-09" :relation-class :useful-elsewhere}]
        fired (:fired (sg/score es facts))]
    (is (= ["only-what-can-start-now"] (fired :only-what-can-start-now)))
    (is (= ["only-what-can-start-now"] (fired :giraffe-order))
        "no cone, no unblocks on T-08: prepare-the-ground and what-others-wait-on-first cannot fire")
    (is (= ["only-what-can-start-now" "serves-a-way"] (fired :serves-a-way)))
    (is (= [] (fired :futon2.aif.selection-canonical-g/stopping)))))

(deftest predicted-parameters-are-per-pattern-for-requirements-q11
  (let [es [{:id :only-what-can-start-now :patterns only :pick "T-08" :relation-class :useful-elsewhere}
            {:id :serves-a-way :patterns serves :pick "T-09" :relation-class :useful-elsewhere}]
        fired (:fired (sg/score es facts))
        p #(sg/predicted-parameters (fired %))]
    (testing "the Lucy 08/09 pair: one outcome class, different parameters"
      (is (= {"only-what-can-start-now" [2 1]} (p :only-what-can-start-now)))
      (is (= {"only-what-can-start-now" [2 1] "serves-a-way" [2 1]} (p :serves-a-way))))
    (testing "the click-12 facade: different picks, same patterns, same posterior"
      (is (= (sg/predicted-parameters ["only-what-can-start-now"])
             (p :only-what-can-start-now))))
    (is (= {} (sg/predicted-parameters [])) "the empty policy predicts no change")))

;; Lucy 2026-11-13, clicks 2-3: with ladder 09 closed the field was 08 and 10,
;; every pick-making cascade picked 08 and one class was compared.  A chain
;; (Joe: "it might select 8 first b/c it anticipates selecting 10 next") is a
;; second policy with the same first pick.
(def facts-08-10
  {"T-08" {:status "ready" :unblocks 0 :cone 0 :prerequisites [] :rank 1
           :placement {:status "open" :action "work" :ways []}}
   "T-10" {:status "ready" :unblocks 0 :cone 0 :prerequisites [] :rank 3
           :placement {:status "open" :action "work" :ways []}}})

(deftest chain-anticipating-the-next-pick-is-a-distinct-lower-g-policy
  (let [es [{:id :alone :patterns only :pick "T-08" :relation-class :useful-elsewhere}
            {:id :chain :patterns only :pick "T-08" :picks ["T-08" "T-10"]
             :relation-class :useful-elsewhere}]
        r (sg/score es facts-08-10)
        G #(get-in r [:by-id % :G-cascade])]
    (is (nil? (:refusal r)))
    ;; E-kimi-task-592 item 2: stopping is the null fallback; both picks end
    ;; :unrelated here. Q9 build 3: null ln(122/11) = 2.4061 now sits
    ;; between the chain (ln(61/4) less its novelty, 2.3079) and the lone
    ;; pick (2.4746); before, ln(23/3) beat both.
    (is (< (G :chain) (get-in r [:stopping :G-cascade]) (G :alone))
        "novelty-only ranking: the chain's second pick fires one more unit")
    (is (= [["only-what-can-start-now" "T-08"] ["only-what-can-start-now" "T-10"]]
           (get-in r [:fired-units :chain])))
    (is (= {"only-what-can-start-now" [3 1]}
           (sg/predicted-parameters (map first (get-in r [:fired-units :chain])))))
    (is (= {"only-what-can-start-now" [2 1]}
           (sg/predicted-parameters (map first (get-in r [:fired-units :alone])))))))

(deftest chain-later-pick-waits-for-the-earlier-pick
  (testing "find-out-before-building never produces can-begin, so a chain under it
            fires only on its first pick"
    (let [facts {"T-a" {:status "undetermined" :unblocks 0 :cone 0 :prerequisites []}
                 "T-b" {:status "undetermined" :unblocks 0 :cone 0 :prerequisites []}}
          r (sg/score [{:id :c :patterns ["find-out-before-building"] :pick "T-a"
                        :picks ["T-a" "T-b"] :relation-class :useful-elsewhere}] facts)]
      (is (= [["find-out-before-building" "T-a"]] (get-in r [:fired-units :c]))))))

(deftest a-repeated-pattern-is-less-novel-than-a-second-pattern
  ;; Lucy 2026-11-13, wm-click-3e072695 (field 09 and 10): serves-a-way on 09
  ;; and the chain 09 then 10 under only-what-can-start-now each fired two
  ;; units at Beta(1,1) and tied at the minimum.  Parameters are per pattern,
  ;; so the chain's second only-what-can-start-now starts from Beta(2,1).
  (let [facts {"T-09" {:status "ready" :unblocks 0 :cone 0 :prerequisites [] :rank 2
                       :placement {:status "open" :action "work" :ways ["one-queryable-self-account"]}}
               "T-10" {:status "ready" :unblocks 0 :cone 0 :prerequisites [] :rank 3
                       :placement {:status "open" :action "work" :ways []}}}
        es [{:id :way :patterns serves :pick "T-09" :relation-class :useful-elsewhere}
            {:id :chain :patterns only :pick "T-09" :picks ["T-09" "T-10"]
             :relation-class :useful-elsewhere}
            {:id :alone :patterns only :pick "T-09" :relation-class :useful-elsewhere}]
        r (sg/score es facts)
        G #(get-in r [:by-id % :G-cascade])]
    (is (nil? (:refusal r)))
    (is (= 2 (count (get-in r [:fired-units :way]))) (= 2 (count (get-in r [:fired-units :chain]))))
    (is (< (G :way) (G :chain) (G :alone))
        "two patterns once each < one pattern twice < one pattern once")))

;; --- E-kimi-task-592 item 1: the held epoch after a pick -------------------
;;
;; The 12-04 click (wm-click-bd2442a8) is the fixture the design report
;; (kimi-held-emission-design-report.md) printed on. A padded epoch after a
;; pick runs the inert stop candidate with :target overridden to the last
;; pick, under the last real epoch's own emission model, from the carried
;; belief -- the SPM held state (B identity, spm_MDP_VB_X.m:520-523). The
;; pick's units never re-fire, so the 0.5 novelty is not re-earned.

(def selection-record-12-04
  "The 12-04 selection run record (click bd2442a8), as other wm-runs fixtures
  in this test tree are pinned by absolute path."
  "/home/joe/code/futon2/data/wm-runs/selection-record-2026-12-04-wm-click-bd2442a8-4ab3-4d0a-a482-4e3b5b2072a6.edn")

(defn- record-12-04-args
  "entries/facts/r1-of reconstructed from the 12-04 selection record, the same
  reconstruction outer-select performs (relation-class per pick, r1 per pick)."
  []
  (let [r (with-open [rd (java.io.PushbackReader. (io/reader selection-record-12-04))]
            (edn/read {:default (fn [_ v] v)} rd))
        s (:outer/selection r)
        admitted (get-in s [:field-facts :admitted])
        rel-of (fn [p fallback] (or (get-in admitted [p :relation :receipt :class]) fallback))
        entries (mapv (fn [c]
                        (let [rel (get-in c [:relation :class])
                              picks (get-in c [:chain :picks])]
                          (cond-> {:id (:id c) :patterns (:patterns c) :pick (:pick c) :relation-class rel}
                            picks (assoc :picks picks
                                         :relation-classes (into [rel] (map #(rel-of % rel) (rest picks)))))))
                      (:cascades s))
        all-picks (distinct (mapcat #(or (:picks %) [(:pick %)]) entries))
        facts (into {} (map (fn [p] [p (assoc (get admitted p)
                                              :named-later-item (get-in s [:named-later-items p]))]))
                        all-picks)
        r1-of (fn [p] (select-keys (get (:r1 s) p) [:status :below]))]
    {:entries entries :facts facts :r1-of r1-of}))

(deftest held-epoch-after-a-pick-emits-under-the-last-picks-model
  (let [{:keys [entries facts r1-of]} (record-12-04-args)
        ctx (sg/scoring-context entries facts sg/interpretations r1-of)
        e1 (sg/epoch-step ctx (:belief ctx) {:policy :operator-focus :epoch 1})
        e2 (sg/epoch-step ctx (:belief-after e1)
                          {:policy :stop :epoch 2
                           :held {:model (:model e1) :target (:target e1)}})
        e3 (sg/epoch-step ctx (:belief-after e2)
                          {:policy :stop :epoch 3
                           :held {:model (:model e1) :target (:target e1)}})
        q-focused {:focused 87/91 :unrelated 4/91}]
    (testing "the held epoch's q equals the last real epoch's q exactly"
      (is (= q-focused (:q e1)))
      (is (= q-focused (:q e2)) "a build keeping the :no-pick target would print {:stop-the-line 1}")
      (is (= q-focused (:q e3))))
    (testing "the held epoch reports the pick's own model and target"
      (is (= (:model e1) (:model e2) (:model e3)))
      (is (= (:target e1) (:target e2) (:target e3))))
    (testing "the pick's units are not re-applied (the inert unit only)"
      (is (= (:units e2) (:units e3)))
      (is (= 1 (count (:units e2)))))
    (testing "G of a held epoch is the real epoch's risk without the 0.5 novelty"
      ;; Printed on the fixture: G(held) = G(epoch 1) + 0.5 exactly (the 0.5
      ;; novelty is not re-earned), tolerance 1e-9 against double arithmetic.
      ;; With the null-outcome entry in the terminal C (E-kimi-task-592 item
      ;; 2), every risk moves by -ln(1-x) = ln(115/100): 0.6386 -> 0.7784.
      ;; Q9 build 3: the want term is the sum over the two modalities,
      ;; -ln(44/61) [completion, q {completed 1}] - ln(87/91*3/11 +
      ;; 4/91*1/11) = -ln(265/1001) [relevance], = ln(61061/11660) = 1.6557
      ;; (was -ln(961/2093) = 0.7784).
      (is (< (Math/abs (- (:G e2) (+ (:G e1) 0.5))) 1e-9)
          "a build re-applying the pick's units would re-earn the 0.5 novelty and print (:G e1)")
      (is (< (Math/abs (- (:G e2) (Math/log (/ 61061.0 11660.0)))) 1e-9))
      (is (< (Math/abs (- (:G e3) (:G e2))) 1e-9)))))

(deftest score-pads-with-the-held-epoch-after-a-pick
  (let [{:keys [entries facts r1-of]} (record-12-04-args)
        r (sg/score entries facts sg/interpretations r1-of 3)
        row (get-in r [:by-id :operator-focus])]
    (is (nil? (:refusal r)))
    (is (= 3 (count (:ending-predictions row))))
    (is (= [{:focused 87/91 :unrelated 4/91}
            {:focused 87/91 :unrelated 4/91}
            {:focused 87/91 :unrelated 4/91}]
           (:ending-predictions row))
        "epoch 1's q held through the padded epochs 2-3, not {:stop-the-line 1}")))

;; --- E-kimi-task-592 item 2: the stopping policy observes the null outcome ---
;;
;; The stopping policy from D holds the start state forever; its emission at
;; every epoch, the horizon included, is {:ending/not-yet-evaluated 1} (Smith
;; 2022 :514, the 'null' starting outcome), not the machine-side
;; :stop-the-line failure class, which keeps its meaning for picks that reach
;; no acceptance.

(deftest stopping-observes-the-null-outcome-at-every-epoch
  (let [{:keys [entries facts r1-of]} (record-12-04-args)
        ctx (sg/scoring-context entries facts sg/interpretations r1-of)
        e1 (sg/epoch-step ctx (:belief ctx) {:policy :stop :epoch 1})
        e2 (sg/epoch-step ctx (:belief-after e1) {:policy :stop :epoch 2})
        e3 (sg/epoch-step ctx (:belief-after e2) {:policy :stop :epoch 3})]
    (is (= {:ending/not-yet-evaluated 1} (:q e1) (:q e2) (:q e3))
        "q = {:ending/not-yet-evaluated 1} at every epoch, the horizon included")
    (testing "G_stop per epoch = ln(122/11) exactly (tolerance 1e-9)"
      ;; With the null preference at 0 instead of 3/23 (the planted bug), the
      ;; risk is -ln 0 = ##Inf and every assertion here fails.
      ;; Q9 build 3: every epoch emits both modalities, so the null epoch
      ;; pays -ln C1(not-yet-evaluated) - ln C2(not-observed) =
      ;; -ln(11/61) - ln(1/2) = ln(122/11) (was ln(23/3), one flat term).
      (doseq [e [e1 e2 e3]]
        (is (< (Math/abs (- (:G e) (Math/log (/ 122.0 11.0)))) 1e-9))))
    (testing "on the 12-04 menu the stopping row is not the G minimum"
      (let [r (sg/score entries facts sg/interpretations r1-of 3)
            stop-g (get-in r [:stopping :G-cascade])
            min-g (reduce min (map :G-cascade (vals (:by-id r))))]
        (is (number? stop-g))
        (is (> stop-g min-g))))))

