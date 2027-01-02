(ns futon2.aif.wm.plan-split-row-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-split-test :as example]
            [futon2.aif.wm.plan-observation :as obs]
            [futon2.aif.wm.plan-split-row :as split]
            [futon2.aif.wm.plan-typing-choice :as plan]
            [futon2.aif.wm.plan-typing-choice-test :as control]))

;; SituatedSplitRow.Example.named, other, narrow, startSave and afterRefusal.
;; The latter is a supplied trail, with no preceding narrow fit (V-LEAN-84, 8).
(def row (get-in ex/fresh [:mission :rows 0]))
(defn proposal [x y]
  (assoc example/plan :parent row :review nil
         :parts (mapv #(assoc %1 :share %2 :vote nil :feasibility nil)
                      [example/a example/b] [x y])))

(def named (proposal 3/4 2/3))
(def other (assoc (get-in named [:fit 0]) :pattern ["whole" "whole-v1"]))
(def view {:text "Both" :text-hash "hash" :library [(ex/listing (:pattern other))]})
(def start-save
  {:mission (assoc (get-in example/initial [:saved :mission]) :rows [row])
   :trail [[:fitted (click/note other "Both") :fits]]})
(def after-refusal
  (let [observation (ex/expected-observation "One" :inadequate ["narrow" "narrow-v1"])
        crumb (assoc (second (ex/expected-typing {:text (get-in row [:hole :place :reading])}
                                                 observation 1/10 {:kind :untyped}))
                     :before (:hole row) :after (:hole row))]
    (update start-save :trail #(into [[:typing crumb #{} :inadequate #{} #{} ""]] %))))
(def outcomes [#{} #{true} #{false} #{true false}])
(def masses [46943/60000 549/20000 489/20000 9943/60000])
(def handed (obs/step [:hand-over] obs/partial-start))
(defn build [& indices] (assoc handed :squares (set indices)))

(deftest example-masses
  ;; Example.shares, noParent, twoPasses, typing and masses.
  (is (= 133/600 (split/approval named)))
  (is (= [27/28 18/19] (mapv split/part-posterior (:parts named))))
  (is (= [61/70 163/190] (mapv #(split/fill-chance % nil) (:parts named))))
  (is (every? #(click/wins nil %) (map split/part-posterior (:parts named))))
  (doseq [[s q] [[start-save 1/4] [after-refusal 9/100]]]
    (is (split/shares-match? s named))
    (is (= #{} (plan/attempts view s)))
    (is (= [[:type-hole "initial" (:pattern other)] :stop] (click/actions view s)))
    (is (= q (plan/chance-of s other)))
    (is (= (zipmap outcomes masses) (split/forecast view s named)))
    (is (= (zipmap outcomes masses) ((split/prediction view s [named]) (build 1) #{}))))
  ;; The other two rows are V-LEAN-84's calculations, at c = 1/2.
  (doseq [[b p values] [[1/4 (proposal 1/2 1/2) [17581/20000 369/20000 369/20000 1681/20000]]
                        [1/10 (proposal 11/20 2/11) [206311/220000 81/4000 1539/220000 1539/44000]]]]
    (let [s (assoc-in start-save [:mission :rows 0 :belief] b)
          law (split/forecast view s p)]
      (is (split/shares-match? s p))
      (is (= (zipmap outcomes values) law))
      (is (= 1 (reduce + (vals law))))
      (is (every? #(<= 0 %) (vals law))))))

(deftest replaces-and-below
  ;; replaces. A typed parent would pass with probability 1/2. Its
  ;; attempt occurs only on refusal, not again after the split's draw.
  (let [typed (assoc-in start-save [:mission :rows 0 :hole :typing] {:kind :typed :statement "Both"})
        gain (split/forecast view typed named)
        predict (split/prediction view typed [named])
        no (/ (- 1 133/600) 2)
        expected {#{} (+ no (- (first masses) (- 1 133/600)))
                  #{true} 549/20000 #{false} 489/20000 #{true false} (+ no 9943/60000)}
        zero (proposal 0 0)
        low (assoc-in typed [:mission :rows 0 :belief] 0)]
    (is (= #{"initial"} (plan/attempts view typed)))
    (is (= expected gain (predict (build 0) #{})))
    (is (= {#{} 1/2 #{true false} 1/2} (predict handed #{})))
    (is (= {#{true} 1} (predict (assoc (build 0) :phase :building) #{true})))
    (is (= {#{true} 1} (predict (assoc (build 0) :phase :done) #{true})))
    (is (= {#{true} (+ (gain #{}) (gain #{true}))
            #{true false} (+ (gain #{false}) (gain #{true false}))}
           (predict (build 0) #{true})))
    ;; below and V-LEAN-84 answer 5. The same zero parts without
    ;; sharesMatch leave a winning parent only on the refusal branch.
    (is (= [0 0] (mapv #(split/fill-chance % nil) (:parts zero))))
    (is (split/shares-match? low zero))
    (is (= {#{} 1} (split/forecast view low zero)))
    (is (= {#{} 201/400 #{true false} 199/400} (split/forecast view typed zero)))
    (is (false? (split/shares-match? typed zero)))
    (is (= [1] (get-in (split/trial view typed [zero] 2) [:E :weights])))))

(deftest comparison-refusal
  (let [error {:refusal [:unseparated-attempt "A"]}]
    (with-redefs [click/wins (constantly {:refusal :unseparated-attempt})]
      (is (= error (split/fill-chance (first (:parts named)) nil)))
      (is (= error (split/forecast view start-save named)))
      (is (= error (split/choose view start-save [named] 4))))))

(deftest no-proposals
  ;; noProposals and unchanged. The two trials agree even after a refusal.
  (doseq [s [start-save (assoc start-save :trail []) after-refusal]
          :let [normal (plan/forecast view s)
                extended (split/prediction view s [])]
          phase [:building :just-handed :done]
          indices [#{} #{0}]
          start outcomes
          :let [d (assoc handed :phase phase :squares indices)]]
    (is (= (normal d start) (extended d start))))
  (is (= {#{} 91/100 #{true false} 9/100}
         ((split/prediction view after-refusal []) (build 0) #{})))
  (let [ordinary (plan/choose-mission view after-refusal 4)
        extended (split/choose view after-refusal [] 4)]
    (is (= :valid (get-in ordinary [:certificate :run])))
    (is (= (plan/mission-model view after-refusal 4)
           (split/trial view after-refusal [] 4)))
    (is (= ordinary extended))
    (is (split/check view after-refusal [] 4 extended))))

(deftest proposal-adequacy
  ;; Defaults.proposalAdequacy and approval: change the single forecast,
  ;; leaving the ordinary typing prior and the feasibility product alone.
  (let [defaults step/provisional]
    (is (= 1/2 (:proposal-adequacy defaults)))
    (with-redefs [step/provisional (assoc defaults :proposal-adequacy 1/8)]
      (is (= 133/2400 (split/approval named)))
      (is (= 1/4 (plan/chance-of start-save other))))
    (with-redefs [step/provisional (assoc defaults :adequacy 1/8)]
      (is (= 133/600 (split/approval named))))))

(deftest overlapping-gains
  ;; Two independent proposals share true. Only the union is credited.
  (let [second-row (assoc-in row [:hole :id] "other")
        s (-> start-save (assoc :trail [])
              (update-in [:mission :rows] conj second-row)
              (assoc-in [:mission :want-of "other"] #{true :extra}))
        second-plan (-> named (assoc :parent second-row)
                        (assoc-in [:parts 1 :goal] #{:extra}))
        predict (split/prediction view s [named second-plan])
        law (predict (build 2 3) #{})
        a (+ 549/20000 9943/60000)
        b (+ 549/20000 9943/60000)
        on-true (reduce + (for [[facts mass] law :when (contains? facts true)] mass))]
    (is (= 1 (reduce + (vals law))))
    (is (= (- 1 (* (- 1 a) (- 1 b))) on-true))
    (is (= #{true false :extra} (reduce into #{} (keys law))))
    (is (= (predict (build 2 3) #{}) (predict (build 3 2) #{})))))

(defn- plan-at [& entries]
  (into (mapv #(vector :add-square %) entries) (repeat (- 4 (count entries)) [:hand-over])))

(defn- rounded? [interval expected]
  (< (Math/abs (- expected (double (:lo interval)))) 0.0000005))

(defn- gain [law]
  ;; P-L23-22. The two finish readings each contribute H(m) plus
  ;; expected held fact count times log 3. Shared terms cancel.
  (reduce + (for [[facts p] law]
              (* (double p) (- (* (count facts) (Math/log 3)) (Math/log (double p)))))))

(deftest scores-and-options
  ;; Example.options, hand and supported. Scores and masses are calculated
  ;; independently in V-LEAN-84, not theorems.
  (doseq [[s q g weights selected] [[start-save 1/4 38.317888 [0.036497 0.487147 0.476357] 0]
                                    [after-refusal 9/100 39.540594 [0.055611 0.218551 0.725838] 1]]]
    (let [result (split/choose view s [named] 4)
          plans (into {} (map (juxt :plan identity)) (:plans result))
          [return fit proposal] (map plans [(plan-at) (plan-at 0) (plan-at 1)])
          delta (- (double (get-in fit [:full-g :lo])) (double (get-in proposal [:full-g :lo])))
          expected (* 2 (- (gain (zipmap outcomes masses)) (gain {#{} (- 1 q) #{true false} q})))]
      (is (= [:add-square selected] (:selected result)))
      (is (= 3 (count plans)))
      (is (= 78 (:left-out result)))
      (is (= #{(plan-at) (plan-at 0) (plan-at 1)}
             (set (map :plan (filter :allowable? (:plans result))))))
      (is (= [:fit :split] (mapv :kind (:entries result))))
      (is (= ["split" "split-v1"] (get-in result [:entries 1 :pattern])))
      (is (= "initial" (get-in result [:entries 1 :row])))
      (is (= :valid (get-in result [:certificate :run])))
      (doseq [[entry score mass] (map vector [return fit proposal] [40.909235 g 38.340287] weights)]
        (is (rounded? (:full-g entry) score))
        (is (rounded? (:mass entry) mass)))
      (is (< (Math/abs (- expected delta)) 1e-9))
      (is (split/check view s [named] 4 result))
      (is (false? (split/check view s [(assoc named :assembly "Edited")] 4 result))))))

(deftest request-after-refusal
  ;; finishOrder. No positive fit is in hand. Compare the request and
  ;; the split from their distributions rather than rounded G values.
  (let [s (update after-refusal :trail pop)
        result (split/choose view s [named] 4)
        scores (into {} (map (juxt :plan :full-g)) (:plans result))
        gap (- (double (:lo (scores (plan-at 0)))) (double (:lo (scores (plan-at 1)))))
        expected (* 2 (- (gain (zipmap outcomes masses)) (gain {#{} 91/100 #{true false} 9/100})))]
    (is (= [:request :split] (mapv :kind (:entries result))))
    (is (= [:add-square 1] (:selected result)))
    (is (< (Math/abs (- expected gap)) 1e-9))
    (is (< (Math/abs (- gap 1.200308)) 0.0000005))))

(deftest proposal-metadata
  (let [other-plan (assoc named :name "Draft" :blueprints ["One" "Two"] :failures "A concern.")
        a (split/choose view start-save [named] 3)
        b (split/choose view start-save [other-plan] 3)]
    (is (= :valid (get-in a [:certificate :run]) (get-in b [:certificate :run])))
    (is (= (:plans a) (:plans b)))
    (is (= (:selected a) (:selected b)))
    (is (= other-plan (get-in b [:entries 1 :proposal])))))

(deftest proposal-order
  ;; proposalOrder uses a set of proposals. Two for one parent may
  ;; never appear together, even with different shares and part goals.
  (let [other-plan (assoc named :assembly "Alternative")
        model (split/trial view start-save [named named other-plan] 2)]
    (is (= model (split/trial view start-save [named other-plan] 2)))
    (is (= 4 (count (:plans model))))
    (is (= 12 (get-in model [:E :left-out])))
    (is (= 4 (reduce + (get-in model [:E :weights]))))
    (is (not (split/shares-match? start-save (assoc named :parts []))))
    (is (not (split/shares-match? start-save (proposal 2 1/4))))
    ;; The saved belief is compared unclamped. 2 is not the product 1.
    (is (not (split/shares-match? (assoc-in start-save [:mission :rows 0 :belief] 2)
                                  (proposal 1 1))))
    (is (not (split/shares-match? start-save (proposal -1 -1/2))))))

(deftest full-and-small
  ;; SituatedSmallState.agrees, trialCases. The test alone constructs
  ;; the full hidden assignment using the same entries and prediction.
  (let [s after-refusal
        entries (#'split/catalogue s (plan/mission-entries view s (click/actions view s)) [named])
        q (split/prediction view s [named])
        input {:text (:text view) :catalogue entries :mission (:mission s)
               :trail (click/judgments (:trail s)) :wanted (plan/wanted s)
               :reader plan/reader :prior plan/uniform :allowed (partial split/allowed s)}
        full (#'plan/build-model input :kept 4 (constantly {:prediction q}) #'plan/full-state)
        small (split/trial view s [named] 4)]
    (#'control/compare-models full small)
    (control/compare-support
     (#'plan/build-model input :kept 4 (constantly {:prediction q}) #'control/old-small)
     small)
    (is (= (:selected (#'plan/decide full)) (:selected (split/choose view s [named] 4))))))

(deftest restarted-typing-chance
  ;; SituatedSplitRow.typingChance. Both ordinary entries read this
  ;; row's current typing belief in the split trial.
  (let [revised (:saved (click/resume ex/revised-input nil after-refusal))]
    (doseq [entry [other {:kind :request :row-id "initial"}]]
      (is (= 9/100 (plan/chance-of after-refusal entry)))
      (is (= 1/4 (plan/chance-of revised entry))))))


(deftest replaces-only-its-own-row
  ;; remaining and replaces. A second typed row still contributes
  ;; its own independent attempt at rate 1/2.
  (let [typed (assoc-in start-save [:mission :rows 0 :hole :typing] {:kind :typed :statement "Both"})
        other (assoc-in (get-in typed [:mission :rows 0]) [:hole :id] "other")
        saved (-> typed (update-in [:mission :rows] conj other)
                  (assoc-in [:mission :want-of "other"] #{:other}))
        law (split/forecast view saved named)
        predict (split/prediction view saved [named])
        expected (into {} (mapcat (fn [[facts p]]
                                    [[facts (/ p 2)] [(conj facts :other) (/ p 2)]]) law))]
    (is (= #{"initial" "other"} (plan/attempts view saved)))
    (is (= expected (predict (build 0) #{})))
    (is (= {#{} 1/4 #{true false} 1/4 #{:other} 1/4 #{true false :other} 1/4}
           (predict handed #{})))
    (is (split/ready-entry? saved "initial"))
    (is (split/ready-entry? saved named))
    (is (not (split/ready-entry? saved (proposal 0 0))))))
