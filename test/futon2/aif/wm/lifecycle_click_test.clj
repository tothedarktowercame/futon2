(ns futon2.aif.wm.lifecycle-click-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.lifecycle-start-test :as fixture]))

(def typing [:type-hole "initial"])
(def fill [:attempt-fill "initial"])

(defn expected-state
  "LifecycleClick.state on the three LifecycleStart.Example inputs."
  [input link typing belief trail]
  {:mission {:entry {:id (:id input) :link link :needs [] :delivered false :in-scope true}
             :rows [{:hole {:id "initial" :place {:reading (:text input) :span [0 0]}
                            :resolver {:kind :agent :identity "agent"} :typing typing}
                     :scope :in-scope :needs [] :belief belief}]
             :stated #{} :want-of {"initial" #{:unit}}}
   :trail trail})

(def fresh (expected-state (first fixture/fixtures) [:single "x"] {:kind :untyped} 1/2 []))
(def typed (expected-state (first fixture/fixtures) [:single "x"]
                           {:kind :typed :statement "proposal"} 1/2 []))

(defn encloses? [{:keys [lo hi]} expected]
  (and (<= (double lo) expected (double hi)) (< (double (- hi lo)) 1e-10)))

(defn by-action [decision]
  (into {} (map (juxt :action identity)) (:actions decision)))

(deftest saved-and-actions
  ;; Saved, resume, actions, idle, prior, canFill, half and direct.
  (is (= {:saved fresh :source-changed? false} (click/resume (first fixture/fixtures) nil)))
  (is (= {:saved typed :source-changed? true}
         (click/resume (assoc-in (first fixture/fixtures) [:text :content-sha256] "updated") typed)))
  (is (= [typing :stop] (click/actions fresh)))
  (is (= [fill :stop] (click/actions typed)))
  (is (= 1/2 (click/prior fresh typing) (click/prior typed :stop)))
  (let [missing (assoc-in typed [:mission :rows 0 :belief] nil)]
    (is (= [fill :stop] (click/actions missing)))
    (is (= 1/2 (click/prior missing fill)))
    (is (= fill (:selected (click/choose missing)))))
  (is (= [0 0 0 1] (:D (click/direct -1))))
  (is (= [0 1 0 0] (:D (click/direct 2))))
  (is (= [1/2 0 1/2 0] (click/forecast fresh typing)))
  (is (= [0 1/2 0 1/2] (click/forecast fresh :stop))))

(deftest agrees
  ;; LifecycleClick.agrees and the empty-want counterexample in P-L23-3.
  (let [done (assoc-in typed [:mission :rows 0 :hole :typing :kind] :filled)
        empty-want (assoc-in fresh [:mission :want-of "initial"] #{})]
    (is (= [false #{} [:partial #{"initial"}]]
           [(click/delivered fresh) (click/finish fresh) (start/report (:mission fresh) #{})]))
    (is (= [true #{:unit} :delivered]
           [(click/delivered done) (click/finish done) (start/report (:mission done) #{:unit})]))
    (is (false? (click/delivered empty-want)))
    (is (= #{:unit} (click/finish empty-want)))
    (is (= :delivered (start/report (:mission empty-want) (click/finish empty-want))))
    (is (= :done (:selected (click/choose (assoc-in fresh [:mission :rows 0 :scope] :set-aside)))))
    (is (= :stop (:selected (click/choose (assoc-in fresh [:mission :rows 0 :hole :resolver]
                                                  {:kind :operator})))))))

(deftest mixed-priors
  ;; No Lean instance covers this menu. directG gives each action its own
  ;; direct value, using retryScore at 1/10 and LifecycleFirstStep.scores at 1/2.
  (let [other (assoc-in (get-in fresh [:mission :rows 0]) [:hole :id] "other")
        mixed (-> typed (assoc-in [:mission :rows 0 :belief] 1/10)
                  (update-in [:mission :rows] conj other)
                  (assoc-in [:mission :want-of "other"] #{:unit}))
        result (click/choose mixed)
        scores (by-action result)]
    (is (= [fill [:type-hole "other"] :stop] (click/actions mixed)))
    (is (= 1/10 (click/prior mixed fill)))
    (is (= [1/10 0 9/10 0] (click/forecast mixed fill)))
    (is (= [0 1/2 0 1/2] (:D (click/trial mixed))))
    (is (= (vec (repeat 4 [1/10 0 9/10 0])) (get-in (click/trial mixed) [:B 0])))
    (is (= :valid (get-in result [:certificate :run])))
    (is (= [:type-hole "other"] (:selected result)))
    (is (encloses? (:g (scores fill)) 2.312206702681984))
    (is (encloses? (:g (scores [:type-hole "other"])) 1.6468388133737677))
    (is (encloses? (:g (scores :stop)) 2.70805020110221))
    ;; minimum permits either equal leader. The build takes the earlier row.
    (let [tie (click/choose (assoc-in mixed [:mission :rows 0 :belief] 1/2))]
      (is (= fill (:selected tie)))
      (is (= #{fill [:type-hole "other"]} (:tied tie)))
      (is (= :build-row-order (:tie-order tie))))))

(deftest uncertified
  (with-redefs [step/run-trial (constantly {:refusal [:trial :invalid-certificate]})]
    (is (= {:saved fresh :build-error [:trial :invalid-certificate]} (click/choose fresh)))
    (is (= {:actions [] :selected :done}
           (click/choose (assoc-in typed [:mission :rows 0 :hole :typing :kind] :filled))))))
