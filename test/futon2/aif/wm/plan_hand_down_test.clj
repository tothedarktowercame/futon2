(ns futon2.aif.wm.plan-hand-down-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as fixture]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.plan-ascent :as ascent]
            [futon2.aif.wm.plan-habit-descent :as descent]
            [futon2.aif.wm.plan-hand-down :as hand]
            [futon2.aif.wm.plan-observation :as observation]))

(def table
  (assoc (choice/read-before "fixture.md" (fixture/example-text))
         :commit "0123456789abcdef0123456789abcdef01234567"))

(defn catalogue [table owners]
  (let [reading (:reading table)]
    {:status :ok :owners owners
     :pin {:commit (:commit table) :path (:path reading) :reading reading
           :sha256 (:content-sha256 reading) :owners owners}
     :squares (into {} (for [[id owner] owners]
                         [id {:owner owner :needs #{:ready} :yields #{owner}
                              :spoiled-by #{} :in-effect 1}]))}))

(def pair (catalogue table {"four" "A4" "nine" "A9"}))

(defn outcome [start ids]
  {:snapshot [start (assoc observation/partial-start :squares ids)]
   :fit nil :review nil})

(def ready (outcome #{:ready} #{"four" "nine"}))
(def blocked (outcome #{} #{"four" "nine"}))

(deftest example-hand-and-fixed-start-control
  ;; LifecycleHoleStartHand.lean:95–126. The Boolean link at true is a
  ;; supplied biased example. Exercise its point weights through the same
  ;; reindexing used for the uniform G17 link.
  (let [link (fn [x policy] (if (and x (= [#{"nine"}] policy)) 2 1))
        policies [[#{}] [#{"four"}] [#{"nine"}]]
        point {true 1 false 0}
        weights (into {} (for [p policies]
                           [p (reduce + (for [[x mass] point] (* (link x p) mass)))]))
        descended (descent/descend (:squares pair) weights {ready 1} 1)
        result (#'hand/install pair table descended)
        choice (choice/choice table (:pin result) (:handed result) (:columns (choice/replay table pair)))
        trial (:trial choice)
        q0 (get-in trial [:model :D])
        first-belief (first (:beliefs trial))
        fixed (assoc (vec (repeat 36 0)) 0 1)]
    (is (= {#{} 1 #{"four"} 1 #{"nine"} 2} (:handed result)))
    (is (= q0 first-belief))
    (is (= (get-in choice [:models #{} :predicted]) (ascent/cell-marginal (:model trial) q0)))
    (is (identical? q0 (get-in trial [:record :step 0 :D])))
    (is (identical? q0 (get-in trial [:record :step 0 :priorUnder 0])))
    (is (= (vec (mapcat #(if (empty? %)
                           (concat (repeat 8 1/92) (repeat 4 21/92))
                           (repeat 12 0))
                         (get-in trial [:model :actions])))
           q0))
    (is (not= fixed q0))))

(deftest uniform-mixed-mass-without-normalization
  (let [result (hand/hand-down pair table {ready 1/3 blocked 2/3} settings/settings)
        expected {#{} 1 #{"four"} 1/3 #{"nine"} 1/3}]
    (is (= 1 (:E1 settings/settings)))
    (is (= :ok (:status result)))
    (is (= expected (:handed result)))
    (is (= {:reading (:reading table) :owner (:owners pair)} (:pin result)))
    (is (= {[#{}] 1 [#{"four"}] 1/3 [#{"nine"}] 1/3}
           (get-in result [:descended :weights])))
    (is (= (update-vals expected #(* 2 %))
           (:handed (hand/hand-down pair table {ready 1/3 blocked 2/3}
                                    (assoc settings/settings :E1 2)))))))

(deftest step-preserves-the-own-prior
  (let [mass {ready 1}
        down (hand/hand-down pair table mass settings/settings)
        result (hand/step pair table mass settings/settings)
        active (:trial result)
        q0 (get-in active [:model :D])]
    (is (= {#{} 1 #{"four"} 1 #{"nine"} 1} (:handed result)))
    (is (= (choice/choice table (:pin down) (:handed down) (:columns (choice/replay table pair))) (dissoc result :handed)))
    (is (= (get-in result [:models #{} :predicted]) (ascent/cell-marginal (:model active) q0)))
    (is (identical? q0 (get-in active [:record :step 0 :D])))
    (is (= (:pin down) (:pin (::choice/source (meta result)))))))

(deftest return-only-and-claim-refusal
  (let [empty-cat (catalogue table {})
        returned (hand/step empty-cat table {(outcome #{} #{}) 1} settings/settings)
        text (str/replace-first (fixture/example-text)
                                #"(?s)(### Breadcrumb A4 — .*?)Belief: 3/4\n" "$1")
        no-claim (assoc (choice/read-before "fixture.md" text) :commit (:commit table))
        refused (hand/step (catalogue no-claim (:owners pair)) no-claim {ready 1} settings/settings)]
    (is (= [:selected :return #{}] ((juxt :status :action :unit) returned)))
    (is (= {#{} 1} (:handed returned)))
    (is (= :unmodelled-candidate (:reason refused)))
    (is (= :no-hole-belief (get-in refused [:refused #{"four"} :reason])))
    (is (= {#{} 1 #{"four"} 1 #{"nine"} 1} (:handed refused)))))

(deftest aliases-are-separate-candidates
  (let [aliases (catalogue table {"s1" "A4" "s2" "A4"})
        result (hand/step aliases table {(outcome #{:ready} #{"s1" "s2"}) 1}
                          settings/settings)]
    (is (= {#{} 1 #{"s1"} 1 #{"s2"} 1} (:handed result)))
    (is (= #{#{} #{"s1"} #{"s2"}} (set (keys (:models result)))))
    (is (= (get-in result [:models #{"s1"}]) (get-in result [:models #{"s2"}])))
    (is (= "A4" (get-in result [:models #{"s2"} :hole])))))

(deftest positive-mismatches-refuse-the-whole-turn
  (let [text (-> (fixture/example-text)
                 (str/replace-first #"(?s)(### Breadcrumb A4 — .*?Scope: )in scope" "$1set aside")
                 (str/replace-first #"(?s)(### Breadcrumb A9 — .*?Needs: )A1" "$1A2"))
        altered (assoc (choice/read-before "fixture.md" text) :commit (:commit table))
        cat (catalogue altered {"four" "A4" "nine" "A9" "one" "A1" "absent" "A99"})
        mass {(outcome #{:ready} (set (keys (:squares cat)))) 1}
        result (hand/step cat altered mass settings/settings)
        mismatches (into {} (map (juxt :fit-line identity)) (:mismatches result))]
    (is (= :handed-mismatch (:reason result)))
    (is (= 4 (count mismatches)))
    (doseq [[id failure] [["four" :scope] ["nine" :waiting] ["one" :typing] ["absent" :no-target]]]
      (let [entry (mismatches id)]
        (is (= #{:unit :weight :fit-line :row-state} (set (keys entry))))
        (is (= #{id} (:unit entry)))
        (is (= 1 (:weight entry)))
        (is (= failure (get-in entry [:row-state :failure])))))
    (is (= :filled (get-in mismatches ["one" :row-state :typing :kind])))
    (is (= :set-aside (get-in mismatches ["four" :row-state :scope])))
    (is (= :ok (:status (hand/hand-down cat altered {blocked 1} settings/settings))))))

(deftest refusals-and-empty-support
  (let [run #(hand/hand-down pair % {ready 1} settings/settings)
        changed (assoc-in table [:reading :content-sha256] "changed")
        wrong-owner (assoc-in pair [:squares "four" :owner] "A9")]
    (is (= :plan-pin-mismatch (:reason (run changed))))
    (is (= [:sha256] (:differs (run changed))))
    (is (= [:owners] (:differs (hand/hand-down (assoc pair :owners {}) table {ready 1}
                                               settings/settings))))
    (is (= :empty-handed (:reason (hand/hand-down pair table {ready 0} settings/settings))))
    (is (= :invalid-outcome-mass (:reason (hand/hand-down pair table {ready -1} settings/settings))))
    (is (= :invalid-horizon (:reason (hand/hand-down pair table {ready 1}
                                                       (assoc-in settings/settings [:plan :T1] 2)))))
    (is (= :owner-mismatch
           (get-in (hand/hand-down wrong-owner table {ready 1} settings/settings)
                   [:mismatches 0 :row-state :failure])))
    (is (= :handed-mismatch
           (:reason (#'hand/install pair table
                                    {:weights {[#{"four" "nine"}] 1} :support-empty? false}))))))
