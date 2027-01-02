(ns futon2.aif.wm.plan-split-row-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-first-fit-test :as first-fit]
            [futon2.aif.wm.lifecycle-retype-test :as retype]
            [futon2.aif.wm.lifecycle-split :as lifecycle-split]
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
                        (assoc-in [:parts 0 :id] "X")
                        (assoc-in [:parts 1 :id] "Y")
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

(defn- typed [id needs kind]
  (-> row
      (assoc :needs needs :belief 1/2)
      (assoc-in [:hole :id] id)
      (assoc-in [:hole :typing] {:kind kind :statement id})))

(defn- table [rows goals]
  (-> start-save
      (assoc :trail [] :splits [])
      (assoc-in [:mission :rows] rows)
      (assoc-in [:mission :want-of] goals)))

(defn- piece [part id goal share needs]
  (assoc part :id id :goal goal :share share :needs needs))

(defn- chain [parent]
  (assoc named :parent parent
         :parts [(piece (get-in named [:parts 0]) "X" #{true} 3/4 [])
                 (piece (get-in named [:parts 1]) "Y" #{false} 2/3 ["X"])]))

(defn- live-law [saved candidates squares start]
  (let [menu (click/actions view saved)
        entries (#'split/catalogue saved (plan/mission-entries view saved menu) candidates)
        indices (keep-indexed (fn [i entry] (when (contains? squares (:proposal entry)) i)) entries)]
    ((split/prediction view saved candidates) (apply build indices) start)))

(defn- conditional [proposal save others]
  (let [start #{:start}
        law (live-law save [proposal] #{proposal} start)
        p (split/approval proposal)]
    (is (= 1 (reduce + (vals law))))
    (is (every? #(contains? % :start) (keys law)))
    (doseq [[facts expected] others]
      (is (= (* p expected) (get law (conj facts :start) 0))))))

(deftest credit-requires-each-link
  ;; SituatedNeedsForecast.Example: two and three links (Lean theorems).
  (let [parent (typed "initial" [] :untyped)
        saved (table [parent] {"initial" #{true false 2}})
        two (chain parent)
        three (update two :parts conj (piece (get-in named [:parts 0]) "Z" #{2} 1/2 ["Y"]))]
    (conditional two saved [[#{false} 0] [#{true false} 9943/13300]])
    (conditional three saved [[#{2} 0] [#{true false 2} 407663/665000]])))

(deftest parent-and-built-dependencies
  ;; V-LEAN-137 section 3, conditioned on an approval.
  (let [p (typed "P" [] :typed)
        parent (assoc (typed "initial" ["P"] :typed) :belief 1/100)
        saved (table [p parent] {"P" #{:p} "initial" #{true false}})
        draft (chain parent)
        held (assoc-in saved [:mission :rows 0 :hole :typing :kind] :filled)
        built-x (assoc-in draft [:parts 0 :built] ["X" (assoc ex/pass :hole-id "X")])
        built-y (assoc-in draft [:parts 1 :built] ["Y" (assoc ex/pass :hole-id "Y")])]
    (conditional draft saved [[#{:p true} 1647/26600] [#{:p true false} 9943/26600]
                              [#{true false} 0]])
    (conditional draft held [[#{true false} 9943/13300] [#{false} 0]])
    (conditional built-x held [[#{true false} 163/190] [#{true} 27/190]])
    (conditional built-y held [[#{true false} 61/70] [#{false} 0]])
    (is (= (- 1 (* (split/approval built-y) 61/70))
           (get (live-law held [built-y] #{built-y} #{}) #{})))))

(deftest joint-fills-release-other-work
  ;; V-LEAN-143 section 3 and verifier calculation: a filled outside
  ;; row is released, including where its need is met by a held goal.
  (let [parent (typed "initial" [] :untyped)
        outside (typed "O" ["initial"] :filled)
        saved (table [parent outside] {"initial" #{true false} "O" #{:outside}})
        draft (chain parent)
        held (assoc-in saved [:mission :stated] #{true})]
    (conditional draft saved [[#{true false :outside} 9943/13300] [#{true false} 0]])
    (conditional draft held [[#{false :outside} 163/190] [#{true} 0]])))

(deftest shared-review-constraints
  ;; SituatedNextMove.SharedName, including the installation order witness.
  (let [a (typed "initial" ["other"] :untyped)
        b (typed "other" [] :untyped)
        saved (table [a b] {"initial" #{true false} "other" #{2 3}})
        p (chain a)
        q (-> (chain b) (assoc-in [:parts 0 :id] "Z")
              (assoc-in [:parts 0 :goal] #{2})
              (assoc-in [:parts 1 :id] "W")
              (assoc-in [:parts 1 :goal] #{3})
              (assoc-in [:parts 1 :needs] ["Z"]))
        shared (assoc-in q [:parts 1 :id] "X")
        a-free (assoc a :needs [])
        free-save (assoc-in saved [:mission :rows 0] a-free)
        free-plan (assoc p :parent a-free)
        allowed (fn [s proposals indices]
                  (let [entries (#'split/catalogue s [] proposals)]
                    (split/allowed s entries [] indices #{})))]
    (is (not= (-> saved (lifecycle-split/install p) (lifecycle-split/install q))
              (-> saved (lifecycle-split/install q) (lifecycle-split/install p))))
    (is (allowed free-save [free-plan q] #{0 1}))
    (doseq [[s proposals] [[saved [p q]] [saved [q p]]
                           [free-save [free-plan shared]] [free-save [shared free-plan]]]]
      (is (allowed s proposals #{0}))
      (is (allowed s proposals #{1}))
      (is (not (allowed s proposals #{0 1}))))
    (let [bad (assoc-in q [:parts 1 :id] "Z")]
      (is (= {:refusal [:duplicate-part-id "Z"]} (split/prediction view saved [bad])))
      (is (= {:refusal [:duplicate-part-id "Z"]} (split/trial view saved [bad] 2)))
      (with-redefs [split/fill-chance (constantly {:refusal :attempted-forecast})]
        (is (= {:refusal [:duplicate-part-id "Z"]} (split/prediction view saved [p bad])))))))

(deftest joint-keeps-the-refused-review-attempt
  ;; Made-up branch with a live parent and a distinct question row.
  (let [parent (typed "initial" [] :typed)
        other (typed "Q" [] :typed)
        saved (table [parent other] {"initial" #{true false} "Q" #{:q}})
        draft (chain parent)
        proposals [draft "Q"]
        law (live-law saved proposals #{draft} #{})
        p (split/approval draft)
        menu (click/actions view saved)
        entries (#'split/catalogue saved (plan/mission-entries view saved menu) proposals)
        joint-q ((split/prediction view saved proposals) (apply build (range (- (count entries) 2) (count entries))) #{})
        q-mass (fn [dist] (reduce + (for [[facts mass] dist :when (contains? facts :q)] mass)))]
    (is (= (/ (+ (/ (- 1 p) 2) (* p 9943/13300)) 2)
           (get law #{true false})))
    (is (= 1/2 (q-mass law)))
    (is (= 1/4 (q-mass joint-q)))
    (is (= 1 (reduce + (vals joint-q))))))

(deftest certificates-replay-the-dependent-table
  (let [parent (typed "initial" [] :untyped)
        outside (typed "O" ["initial"] :filled)
        saved (table [parent outside] {"initial" #{true false} "O" #{:outside}})
        draft (chain parent)
        flat (assoc-in draft [:parts 1 :needs] [])
        chosen (split/choose view saved [draft] 4)
        wrong (split/choose view saved [flat] 4)
        model (split/prepared view saved [draft] 4)
        wrong-record (assoc chosen :record (:record wrong))
        today (plan/today saved (plan/mission-entries view saved (click/actions view saved)))
        supplied (plan/choose-trial saved (split/prepared view saved [draft] 4 false today))]
    (is (= chosen supplied))
    (is (= (pr-str chosen) (pr-str supplied)))
    (is (= :valid (get-in chosen [:certificate :run])))
    (is (split/check view saved [draft] 4 chosen))
    (is (plan/check-trial saved model chosen))
    (is (some #(and (= #{1} (get-in % [:partial :squares]))
                    (contains? (:finish %) :outside))
              (get-in model [:model :states])))
    (is (= :valid (get-in wrong [:certificate :run])))
    (is (false? (split/check view saved [draft] 4 wrong-record)))
    (is (false? (plan/check-trial saved model wrong-record)))))

(deftest shared-work-has-one-draw
  ;; Made-up two-review case. One P pass releases both branches'
  ;; requirements, so its probability appears once in the product.
  (let [p (typed "P" [] :typed)
        a (typed "initial" ["P"] :untyped)
        b (typed "other" ["P"] :untyped)
        saved (table [p a b] {"P" #{:p} "initial" #{true false} "other" #{2 3}})
        one (chain a)
        two (-> (chain b) (assoc-in [:parts 0 :id] "Z")
                (assoc-in [:parts 0 :goal] #{2})
                (assoc-in [:parts 1 :id] "W")
                (assoc-in [:parts 1 :goal] #{3})
                (assoc-in [:parts 1 :needs] ["Z"]))
        law (live-law saved [one two] #{one two} #{})]
    (is (= 1 (reduce + (vals law))))
    (is (= (* 1/2 133/600 133/600 9943/13300 9943/13300)
           (get law #{:p true false 2 3})))))

(deftest built-parts-are-not-drawn
  (let [parent (typed "initial" [] :untyped)
        saved (table [parent] {"initial" #{true false}})
        draft (assoc-in (chain parent) [:parts 0 :built] ["X" (assoc ex/pass :hole-id "X")])
        original split/fill-chance
        draws (atom [])]
    (with-redefs [split/fill-chance (fn [part current]
                                    (swap! draws conj (:id part))
                                    (original part current))]
      (let [law (live-law saved [draft] #{draft} #{})]
        (is (= ["Y"] @draws))
        (is (= (* 133/600 163/190) (get law #{true false})))))))

(deftest flat-draft-can-release-an-outside-need
  (let [parent (typed "initial" [] :untyped)
        outside (typed "O" ["initial"] :filled)
        saved (table [parent outside] {"initial" #{true false} "O" #{:outside}})
        draft (assoc-in (chain parent) [:parts 1 :needs] [])]
    (conditional draft saved [[#{false} 1467/13300]
                              [#{true false :outside} 9943/13300]
                              [#{true false} 0]])))

(defn- replacement-fit [id goal]
  {:kind :fit :row-id id :square {:then goal}})

(defn- typed-request [id goal]
  {:kind :request :row-id id :square {:then goal}})

(defn- probability-of [law fact]
  (reduce + (for [[facts mass] law :when (contains? facts fact)] mass)))

(defn- preserves-mass-and-start [law start]
  (is (= 1 (reduce + (vals law))))
  (is (every? #(every? (fn [fact] (contains? % fact)) start) (keys law))))

(deftest replacement-after-statement-fault
  ;; LifecycleRetype.forecast, twiceOpen and Forecast.single. The saves
  ;; are made by apply. Only the future catalogue is supplied here.
  (let [once (retype/failed-on :statement)
        twice (click/apply retype/view once ex/fill
                           (retype/failure retype/old "second work" :statement))
        entry (assoc ex/alt :kind :fit :statement retype/new-statement :verdict :fits)]
    (with-redefs [plan/mission-entries (constantly [entry])]
      (doseq [[saved belief q] [[once 1/2 1/4] [twice 1/10 9/100]]]
        (is (= :typed (get-in (retype/row saved) [:hole :typing :kind])))
        (is (= belief (click/typing-belief saved retype/id)))
        (is (= #{} (plan/attempts retype/view saved)))
        (is (= q (plan/chance-of saved entry)))
        (let [prediction (split/prediction retype/view saved [] true)
              law (prediction (build 0) #{:start})]
          (is (= {#{:start} (- 1 q) #{:start :unit} q} law))
          (preserves-mass-and-start law #{:start}))))))

(deftest replacement-displaces-only-selected-attempts
  ;; Made-up catalogue. Today the menu still offers the typed attempts,
  ;; and never offers these two ordinary entries.
  (let [a (typed "initial" [] :typed)
        b (typed "other" [] :typed)
        q (assoc-in (typed "question" [] :typed) [:hole :resolver] {:kind :operator})
        saved (table [a b q] {"initial" #{:a} "other" #{:b} "question" #{:q}})
        start #{:start}
        entries [(replacement-fit "initial" #{:a}) (typed-request "other" #{:b})]]
    (is (= #{"initial" "other"} (plan/attempts view saved)))
    (with-redefs [plan/mission-entries (constantly entries)]
      (doseq [[proposals partial] [[[] (build 0)] [["question"] (build 0 2)]]]
        (let [on (split/prediction view saved proposals true)
              off (split/prediction view saved proposals false)
              default (split/prediction view saved proposals)
              a-only (on partial start)
              old-double (off partial start)
              untouched (on handed start)
              other-request (on (build 1) start)]
          (is (= old-double (default partial start)))
          (is (= 1/4 (probability-of a-only :a)))
          (is (= 5/8 (probability-of old-double :a)))
          (is (= 1/2 (probability-of a-only :b) (probability-of old-double :b)))
          (is (= untouched (off handed start)))
          (is (= 1/2 (probability-of untouched :a) (probability-of untouched :b)))
          (is (= 1/2 (probability-of other-request :a)))
          (is (= 1/4 (probability-of other-request :b)))
          (is (= {start 1} (on (assoc partial :phase :building) start)))
          (doseq [law [a-only old-double untouched other-request]]
            (preserves-mass-and-start law start)))))))

(deftest joint-replacement-and-declined-review
  ;; Made up. O has filled on the assumption that the first row will
  ;; supply :a. A separate review needs joint because Y requires X.
  (let [a (typed "initial" [] :typed)
        outside (typed "outside" ["initial"] :filled)
        parent (typed "parent" [] :typed)
        saved (table [a outside parent] {"initial" #{:a} "outside" #{:o}
                                         "parent" #{true false}})
        draft (chain parent)
        entries [(replacement-fit "initial" #{:a}) (typed-request "parent" #{true false})]
        start #{:start}
        q (split/approval draft)
        both-from-parent (+ (* (- 1 q) 1/2) (* q 9943/13300))]
    (is (= #{"initial" "parent"} (plan/attempts view saved)))
    (is (not (plan/free? saved)))
    (with-redefs [plan/mission-entries (constantly entries)]
      (let [on (split/prediction view saved [draft] true)
            off (split/prediction view saved [draft] false)
            joint-on (on (build 0 2) start)
            joint-off (off (build 0 2) start)
            review-alone (on (build 2) start)]
        (is (= 1/4 (probability-of joint-on :a) (probability-of joint-on :o)))
        (is (= 5/8 (probability-of joint-off :a) (probability-of joint-off :o)))
        (is (= review-alone (off (build 2) start)))
        (is (= both-from-parent
               (reduce + (for [[facts mass] review-alone
                               :when (and (contains? facts true) (contains? facts false))]
                           mass))))
        (is (not (split/allowed saved (#'split/catalogue saved entries [draft]) [] #{1 2} #{})))
        (doseq [law [joint-on joint-off review-alone]]
          (preserves-mass-and-start law start))))))

(deftest check-rebuilds-with-the-displacement-setting
  ;; Made up. Only the forecast option changes between two real trials.
  (let [saved (table [(typed "initial" [] :typed)] {"initial" #{:a}})
        entries [(typed-request "initial" #{:a})]]
    (with-redefs [plan/mission-entries (constantly entries)]
      (let [off (split/choose view saved [] 4)
            on (split/choose view saved [] 4 true)
            model (split/trial view saved [] 4 true)
            prepared (split/prepared view saved [] 4 true)
            settings (plan/settings-for model)
            rejected (engine/check-record (:record off) settings)]
        (is (= model (:model prepared)))
        (is (= :valid (:run (engine/check-record (:record off)))))
        (is (= :valid (:run (engine/check-record (:record on) settings))))
        (is (not= :valid (:run rejected)))
        (is (split/check view saved [] 4 off))
        (is (split/check view saved [] 4 true on))
        (is (false? (split/check view saved [] 4 true off)))))))

(deftest displacement-off-is-the-default
  (doseq [[saved proposals partial]
          [[start-save [named] (build 1)]
           [after-refusal [named] (build 1)]
           [(table [(typed "initial" [] :untyped)] {"initial" #{true false}})
            [(chain (typed "initial" [] :untyped))] (build 1)]]]
    (is (= ((split/prediction view saved proposals) partial #{})
           ((split/prediction view saved proposals false) partial #{})))
    (is (= (split/choose view saved proposals 4)
           (split/choose view saved proposals 4 false)))))


(deftest supplied-declined-and-joint-draws
  ;; Made-up comparisons. Only ordinary fill beliefs move.
  (let [initial (typed "initial" [] :typed)
        other (typed "Q" [] :typed)
        saved (table [initial other] {"initial" #{true false} "Q" #{:q}})
        flat (assoc-in (chain initial) [:parts 1 :needs] [])
        draft (chain initial)
        menu (click/actions view saved)
        entries (plan/mission-entries view saved menu)
        today (plan/today saved entries)
        base (split/prediction view saved [flat] false today)
        changed (split/prediction view saved [flat] false (assoc-in today [:fill "initial"] 3/4))
        a (base (build 0) #{})
        b (changed (build 0) #{})
        joint #(let [predict (split/prediction view saved [draft] false %)]
                 (predict (build 0) #{}))
        c (joint today)
        d (joint (assoc-in today [:fill "Q"] 3/4))
        q-mass (fn [law] (reduce + (for [[finish p] law :when (contains? finish :q)] p)))
        parent-mass (fn [law] (+ (law #{true false}) (law #{true false :q})))]
    (is (= (* (- 1 (split/approval flat)) 1/5)
           (- (parent-mass b) (parent-mass a))))
    (is (= [1/2 7/10] (mapv q-mass [c d])))
    (is (= [1 1 1 1] (mapv #(reduce + (vals %)) [a b c d])))))

(deftest supplied-entry-kinds-use-separate-chances
  (let [saved (assoc control/saved :mission first-fit/two)
        v control/view
        menu (click/actions v saved)
        entries (plan/mission-entries v saved menu)
        today (plan/today saved entries)
        supplied (-> today (assoc :typing [1/3])
                     (assoc-in [:request "initial"] 1/10)
                     (assoc-in [:request "other"] 2/3))
        predict (split/prediction v saved [] false supplied)]
    (is (= [nil :request] (mapv :kind entries)))
    (is (= {#{} 2/3 #{0 1} 1/3} (predict (build 0) #{})))
    (is (= {#{} 1/3 #{1} 2/3} (predict (build 1) #{})))))

(deftest split-trial-reads-review-law-alone
  (let [saved start-save
        menu (click/actions view saved)
        today (plan/today saved (plan/mission-entries view saved menu))
        given (assoc today :review {true 7/10 false 1/10})
        model (fn [ch] (:model (split/prepared view saved [named] 3 false ch)))
        base (model today)
        learned (model given)
        old-forecast (split/prediction view saved [named] false today)
        new-forecast (split/prediction view saved [named] false given)]
    (is (= (dissoc base :A) (dissoc learned :A)))
    (is (not= (:A base) (:A learned)))
    (doseq [i [0 1]]
      (is (= (old-forecast (build i) #{}) (new-forecast (build i) #{}))))
    (is (= 1/4 ((new-forecast (build 0) #{}) #{true false})))))
