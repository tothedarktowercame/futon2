(ns futon2.aif.wm.lifecycle-part-refuted-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as fixture]
            [futon2.aif.wm.lifecycle-part-refuted :as refuted]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-move :as move]
            [futon2.aif.wm.lifecycle-split-move-test :as division]
            [futon2.aif.wm.lifecycle-split-test :as example]
            [futon2.aif.wm.lifecycle-start-test :as start]))

(defn impossible [id]
  (assoc (dissoc fixture/mismatch :cost) :hole-id id :artifact-revision "later"))

(defn- row [id belief needs kind]
  (-> example/whole
      (assoc :belief belief :needs needs)
      (assoc-in [:hole :id] id)
      (assoc-in [:hole :typing] {:kind kind :statement id})))

(defn- observation [id value revision]
  (assoc fixture/pass :hole-id id :value value :artifact-revision revision))

(defn- pass [saved id]
  (let [row (click/find-row saved id)]
    (click/apply example/view saved [:attempt-fill id]
                 [:fill (get-in row [:hole :typing :statement])
                  (observation id :passing-witness "actual pass")
                  (click/assumed saved row) nil])))

(defn- ids [saved]
  (mapv #(get-in % [:hole :id]) (get-in saved [:mission :rows])))

(defn- retire [saved id]
  (refuted/retire saved id (refuted/standing-split saved id) (impossible id)))

(defn- four-facts [extra?]
  (let [parent (row "initial" 1/100 [] :typed)
        other (row "C" 1/2 ["initial"] :typed)
        a (assoc example/a :goal #{0 1 2})
        b (assoc example/b :goal #{3})
        wanted {"initial" #{0 1} "A" #{0 1 2} "B" #{3} "C" #{0 3}}
        proposal (#'example/plan-for parent "Combine" #{0 1} [a b])
        start (assoc (:saved example/initial) :mission
                     (assoc (get-in example/initial [:saved :mission])
                            :rows (if extra? [parent other] [parent])
                            :want-of wanted :stated (if extra? #{} #{2})))
        installed (:saved (split/split-row {:saved start} proposal))]
    (is (= [true] (mapv :accepted (:splits installed))))
    (pass installed "A")))

(deftest withdrawn-and-delivery
  ;; Cases.Counterexample.withdrawn and Cases.DeliveryOnly.deliveryOnly.
  (let [before (pass (four-facts true) "C")
        {:keys [saved note]} (retire before "B")
        old-c (click/find-row before "C")
        after-c (click/find-row saved "C")]
    (is (= ["B"] (get-in before [:trail 1 5])))
    (is (= ["initial" "A" "C"] (ids saved)))
    (is (= :untyped (get-in (click/find-row saved "initial") [:hole :typing :kind])))
    (is (= 9/20 (click/prior saved fixture/fill)))
    (is (= ["A"] (:stayed note) (:credited note)))
    (is (= ["B"] (:removed note)))
    (is (= ["C"] (:reopened note)))
    (is (= [[old-c [["B" #{3}]]]] (:withdrawn note)))
    (is (= (row "C" 1/2 ["initial"] :typed) after-c))
    (is (= [["C" ["A" "B"] ["initial"]]] (:redirected note)))
    (is (= [0] (:ended note)))
    (is (= [true] (mapv :ended (:splits saved))))
    (is (= (:trail before) (:trail saved)))
    (is (= (get-in before [:mission :want-of]) (get-in saved [:mission :want-of])))
    (is (not (click/delivered saved)))
    (let [shuffled (update-in before [:mission :rows] #(vec (reverse %)))
          repeated (:note (retire shuffled "B"))]
      (is (= (set (:removed note)) (set (:removed repeated))))
      (is (= (set (:withdrawn note)) (set (:withdrawn repeated))))))
  (let [{:keys [saved]} (retire (four-facts false) "B")]
    (is (= ["initial" "A"] (ids saved)))
    (is (= 9/20 (click/prior saved fixture/fill)))
    (is (click/delivered saved))))

(deftest ending-a-nested-division
  ;; Cases.nested. Both inner parts are open.
  (let [ledger (split/split-row (split/split-row example/nested-start example/outer-plan)
                                example/inner-plan)
        before (:saved ledger)
        {:keys [saved note]} (retire before "Y")]
    (is (nil? (:reason note)))
    (is (= "A" (:parent note)))
    (is (= ["A" "B"] (ids saved)))
    (is (= 243/266 (click/prior saved [:attempt-fill "A"])))
    (is (= [1] (:ended note)))
    (is (= [true false] (mapv click/active? (:splits saved))))
    (is (= saved (click/restore-completed saved)))))

(defn- supplied-split [parts stated]
  ;; Theorems about the withdrawal rule take a supplied table. These
  ;; tests supply the same rows, needs and goals directly.
  (let [parent (row "initial" 1/100 [] :typed)
        saved (:saved example/initial)
        proposal (assoc example/plan :parent parent :parts (mapv first parts))]
    (-> saved
        (assoc :splits [{:proposal proposal :original saved :accepted true :ended false
                         :posteriors (mapv :belief (map second parts))}])
        (assoc :mission (assoc (:mission saved) :rows (mapv second parts) :stated stated
                               :want-of (into {"initial" #{1 2}}
                                              (map (fn [[part _]] [(:id part) (:goal part)])) parts))))))

(defn- test-part
  ([id goal needs filled] (test-part id goal needs filled 1/2))
  ([id goal needs filled belief]
   [(assoc example/a :id id :goal goal :needs needs :statement id :built nil)
    (row id belief needs (if filled :filled :typed))]))

(deftest lemma-and-step
  ;; Cases.Lemma: a lemma, a step relying on it, or a step found impossible
  ;; after the lemma passed.
  (let [lemma (test-part "B" #{false} [] false)
        step (test-part "A" #{true} ["B"] false)
        before (assoc-in (supplied-split [lemma step] #{}) [:mission :want-of "initial"] #{true})
        assumed (pass before "A")
        earned (pass before "B")
        left (retire before "B")
        uncredited (retire assumed "B")
        right (retire earned "A")]
    (is (= ["B" "A"] (get-in left [:note :removed])))
    (is (= [["B" #{false}]] (get-in uncredited [:note :withdrawn 0 1])))
    (is (= #{} (click/finish (:saved uncredited))))
    (is (= ["B"] (get-in right [:note :stayed])))
    (is (= #{false} (click/finish (:saved right))))
    (is (= [fixture/fitting :stop] (click/actions fixture/view (:saved right))))))

(deftest inquiry-keeps-alternate-support
  ;; Cases.Inquiry.counter. The need on X can use B's goal, grounded
  ;; through U and the stated fact of A.
  (let [parts [(test-part "A" #{1} [] false) (test-part "X" #{2} [] false)
               (test-part "U" #{0 1} ["A"] true) (test-part "K" #{0} ["X"] true)
               (test-part "B" #{2 1} ["K"] true) (test-part "E" #{3} ["K"] true)
               (test-part "F" #{4} [] false)]
        before (supplied-split parts #{1})]
    (doseq [start [before (update-in before [:mission :rows] #(vec (reverse %)))]]
      (let [{:keys [note saved]} (retire start "F")]
        (is (= ["A" "X" "F"] (:removed note)))
        (is (= ["U" "K" "B" "E"] (:stayed note)))
        (is (empty? (:withdrawn note)))
        (is (= #{0 1 2 3} (click/finish saved)))))))

(deftest withdrawal-reaches-a-fixed-point
  (let [parts [(test-part "B" #{2} [] false) (test-part "A" #{1} [] true)
               (test-part "C" #{3} ["B"] true)
               (test-part "D" #{4} ["C"] true)]
        before (supplied-split parts #{})
        {:keys [note]} (retire before "B")]
    (is (= ["B" "C" "D"] (:removed note)))
    (is (= ["A"] (:stayed note)))
    (is (= [[["B" #{2}]] [["C" #{3}]]] (mapv second (:withdrawn note))))))

(deftest refused-readings-and-spent-revisions
  (let [before (:saved (split/split-row example/initial example/plan))
        reading (impossible "B")]
    (doseq [[row index reading expected] [["B" 9 (assoc reading :judge "") :no-standing-split]
                                          ["A" 0 (assoc reading :judge "") :not-open]
                                          ["B" 0 (assoc reading :judge "") :not-independent]
                                          ["B" 0 (assoc reading :value :passing-witness
                                                        :artifact-revision "") :not-mismatch]
                                          ["B" 0 (assoc reading :artifact-revision "") :used-revision]
                                          ["B" 0 (assoc reading :artifact-revision "commit") :used-revision]]]
      (let [{:keys [saved note]} (refuted/retire before row index reading)]
        (is (= before saved))
        (is (= [expected nil [] [] [] [] [] [] [] []]
               ((juxt :reason :parent :stayed :removed :withdrawn :ended :discharged
                      :redirected :reopened :credited) note)))))
    (let [refused (:note (refuted/retire before "B" 9 reading))
          used (update before :trail conj [:part-refuted refused])]
      (is (= :used-revision (get-in (retire used "B") [:note :reason]))))
    (let [twice (update before :splits into (:splits before))]
      (is (= [0 1] (get-in (retire twice "B") [:note :ended]))))))

(deftest returned-parent-can-be-divided-again
  ;; Cases.Again.reopens and secondTable, with the intervening statement supplied.
  (let [installed (:saved (split/split-row example/nested-start example/outer-plan))
        after (:saved (retire (pass installed "B") "A"))
        parent (assoc-in (click/find-row after "initial") [:hole :typing]
                         {:kind :typed :statement "Combination"})
        before (assoc-in after [:mission :rows 0] parent)
        x (assoc example/nested-x :share 29/40)
        y (assoc example/nested-y :share 18/29 :goal #{1 2})
        next (assoc (#'example/plan-for parent "Combination" #{0 1 2} [x y]) :name "second")
        new (:saved (split/split-row {:saved before} next))]
    (is (= ["initial" "B"] (ids after)))
    (is (= 9/20 (click/prior after fixture/fill)))
    (is (= [true true] (mapv :accepted (:splits new))))
    (is (= [false true] (mapv click/active? (:splits new))))
    (is (= ["X" "Y" "B"] (ids new)))))

(deftest ending-a-division-also-ends-standing-descendants
  (let [ledger (split/split-row (split/split-row example/nested-start example/outer-plan)
                                example/inner-plan)
        {:keys [saved note]} (retire (:saved ledger) "B")]
    (is (= [0 1] (:ended note)))
    (is (= [true true] (mapv :ended (:splits saved))))
    (is (= ["initial"] (ids saved)))
    (is (= ["A" "B" "X" "Y"] (:removed note)))))

(deftest discharges-and-before-split-assumptions
  (let [start (four-facts true)
        before (pass start "C")
        earlier (assoc-in before [:trail 1 5] ["initial"])
        kept (:saved (retire earlier "B"))
        c (assoc (row "C" 9/10 [] :filled) :needs [])
        supplied (-> start
                     (assoc-in [:mission :rows 2] c)
                     (assoc-in [:mission :rows 0 :hole :typing :kind] :typed)
                     (assoc :trail [[:part-refuted {:discharged [[c "P" #{4}]]}]])
                     (assoc-in [:mission :want-of "P"] #{4})
                     (assoc-in [:mission :want-of "C"] #{0 4}))
        result (retire supplied "B")]
    (is (= :filled (get-in (click/find-row kept "C") [:hole :typing :kind])))
    (is (= ["initial"] (:needs (click/find-row kept "C"))))
    (is (= [[c [["P" #{4}]]]] (get-in result [:note :withdrawn])))
    (is (= ["C"] (get-in result [:note :reopened])))))


(deftest a-list-cannot-hide-an-unmarked-split-history
  (let [saved (assoc (:saved example/initial) :trail [[:skim {}]]
                     :splits [{:accepted false}])]
    (is (= {:refusal [:split-ended 0]}
           (click/resume (first start/fixtures) true saved example/conditions)))))

(deftest unlevelled-reviews-survive-further-division-and-retirement
  ;; Prepared relabelling of the Cases.nested fixture, checking the
  ;; verifiers' reading for later steps rather than claiming a theorem.
  (let [nested (fn [review-form]
                 (let [outer (split/split-row example/nested-start (review-form example/outer-plan))
                       inner (split/split-row outer (review-form example/inner-plan))]
                   (:saved inner)))
        with-levels (nested identity)
        without-levels (nested division/unlevelled-review)
        x (retire with-levels "Y")
        y (retire without-levels "Y")]
    (is (= [true true] (mapv :accepted (:splits with-levels)) (mapv :accepted (:splits without-levels))))
    (is (= 2 (split/unlevelled-reviews without-levels)))
    (is (= (:mission with-levels) (:mission without-levels)))
    (is (= (:note x) (:note y)))
    (is (= (:mission (:saved x)) (:mission (:saved y))))
    (is (= 243/266 (click/prior (:saved x) [:attempt-fill "A"])
           (click/prior (:saved y) [:attempt-fill "A"])))))

(deftest checked-part-at-scored-prior
  ;; LifecycleClick.VerdictOn.withReading. Only the nested attempt reads it.
  (let [saved division/accepted
        view division/written-view
        row (click/find-row saved "A")
        action [:attempt-fill "A"]
        reply [:fill (get-in row [:hole :typing :statement])
               (observation "A" :recorded-mismatch "failed attempt")
               (click/assumed saved row) nil]
        reading (impossible "A")
        verdict [:with-reading reply 0 reading]
        beliefs {"A" 51/110}
        missed (click/apply view saved action reply beliefs)
        {state :saved note :note} (refuted/retire missed "A" 0 reading)
        result (move/apply view saved action verdict beliefs)]
    (is (= [51/110 17/194] (subvec (peek (:trail missed)) 3 5)))
    (fixture/same-written (assoc state :trail (conj (:trail missed) [:part-refuted note])) result)
    (fixture/same-written result (refuted/with-reading view saved action verdict beliefs))
    (fixture/same-written (move/apply view saved action verdict)
                          (move/apply view saved action verdict (fixture/today-attempt-beliefs saved)))
    (is (= {:build-error :invalid-fill-prior :saved saved}
           (move/apply view saved action verdict {"A" 11/10})))))
