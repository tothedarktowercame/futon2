(ns futon2.aif.wm.lifecycle-click-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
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

;; LifecycleClick.evidence and proposal, with LifecycleTurn.Examples.obs.
(def pass
  {:hole-id "initial" :value :passing-witness :cost :low
   :instrument {:modality "test" :revision "tool" :code-hash "code" :reliability 9/10}
   :artifact-revision "commit" :author "author" :judge "judge"
   :evidence [:independent-replay "proof"]})
(def mismatch (assoc pass :value :recorded-mismatch))
(def accept [:typing {:proposal "proposal" :verdict :adequate :evidence pass}])
(def decline [:typing {:proposal "proposal" :verdict :inadequate :evidence mismatch}])
(def passing [:fill "proposal" pass])
(def failing [:fill "proposal" mismatch])

(defn expected-typing
  "LifecycleClick.judge and typeClick, with literal posterior and typing."
  [input observation posterior typing]
  (let [hole {:id "initial" :place {:reading (:text input) :span [0 0]}
              :resolver {:kind :agent :identity "agent"} :typing {:kind :untyped}}]
    [:typing {:before hole :observation observation :prior-adequate 1/2
              :posterior-adequate posterior :threshold {:owner "joe" :value 4/5}
              :after (assoc hole :typing typing)}]))

(defn assert-decision [decision action work-g work-mass stop-mass]
  (let [scores (by-action decision)]
    (is (= #{action :stop} (set (keys scores))))
    (is (= action (:selected decision)))
    (is (= :valid (get-in decision [:certificate :run])))
    (is (encloses? (:g (scores action)) work-g))
    (is (encloses? (:g (scores :stop)) 2.70805020110221))
    (is (encloses? (:mass (scores action)) work-mass))
    (is (encloses? (:mass (scores :stop)) stop-mass))
    (is (= 0 (:f (scores action)) (:f (scores :stop))))))

(deftest run-two
  ;; run_two, unnamed_run, typingChoice, fillChoice, Wins and two.
  ;; The decimals evaluate typeG and stopG, then normalize exp(-G).
  (doseq [[input link] (map vector fixture/fixtures [[:single "x"] [:set ["y" "z"]] nil])]
    (let [before (:saved (click/resume input nil))
          one (click/click before accept)
          two (click/click (:saved one) passing)
          statement {:kind :typed :statement "proposal"}
          crumb (expected-typing input (second accept) 9/10 statement)]
      (is (= (expected-state input link {:kind :untyped} 1/2 []) before))
      (is (= (expected-state input link statement 1/2 [crumb]) (:saved one)))
      (is (= (expected-state input link {:kind :filled :statement "proposal"} 9/10
                             [crumb [:fill "proposal" pass 1/2 9/10]]) (:saved two)))
      (is (= 1/2 (click/typing-belief before "initial")))
      (is (= 9/10 (click/typing-belief (:saved one) "initial")
             (click/typing-belief (:saved two) "initial")))
      (is (= [false true] (mapv (comp click/delivered :saved) [one two])))
      (assert-decision (:decision one) typing 1.6468388133737677 0.7429219750045885 0.2570780249954116)
      (assert-decision (:decision two) fill 1.6468388133737677 0.7429219750045885 0.2570780249954116)
      (is (= {:valid? true :failures #{}} (click/check before accept one)
             (click/check (:saved one) passing two))))))

(deftest run-rejected
  ;; run_rejected. A valid inadequate typing is a typing entry.
  (let [a (:saved (click/click fresh decline))
        b (:saved (click/click a accept))
        c (:saved (click/click b passing))
        input (first fixture/fixtures)
        negative (expected-typing input (second decline) 1/10 {:kind :untyped})
        positive (expected-typing input (second accept) 9/10 {:kind :typed :statement "proposal"})]
    (is (= (assoc fresh :trail [negative]) a))
    (is (= 1/10 (click/typing-belief a "initial")))
    (is (= 9/10 (click/typing-belief b "initial")))
    (is (= 1/2 (click/typing-belief c "other")))
    (is (= typing (:selected (click/choose a))))
    (is (= [negative positive [:fill "proposal" pass 1/2 9/10]] (:trail c)))
    (is (click/delivered c))))

(deftest mismatch-keeps-typing
  ;; fillClick, recordedMismatch. Only the scalar changes.
  (is (= (expected-state (first fixture/fixtures) [:single "x"]
                         {:kind :typed :statement "proposal"} 1/10
                         [[:fill "proposal" mismatch 1/2 1/10]])
         (click/apply typed fill failing))))

(deftest run-failed-fill
  ;; run_failed_fill, retryScore and retryOrder. Evaluate
  ;; .18 log(27/40) + .82 log(123/10) - .9 log(.9) - .1 log(.1).
  (let [one (:saved (click/click fresh accept))
        failed (:saved (click/click one failing))
        crumb (expected-typing (first fixture/fixtures) (second accept) 9/10
                               {:kind :typed :statement "proposal"})]
    (is (= (expected-state (first fixture/fixtures) [:single "x"] {:kind :typed :statement "proposal"}
                           1/10 [crumb [:fill "proposal" mismatch 1/2 1/10]]) failed))
    (assert-decision (click/choose failed) fill 2.312206702681984 0.5976886075747936 0.40231139242520647)
    (is (= 1/82 (get-in (click/click failed failing) [:saved :mission :rows 0 :belief])))
    (is (= 1/2 (click/update 1/10 :passing-witness)))
    (is (= 9/10 (get-in (click/click (assoc-in one [:mission :rows 0 :belief] nil) passing)
                         [:saved :mission :rows 0 :belief])))
    (is (= 1/10 (click/update 1/2 :recorded-mismatch)))
    (is (= 9/10 (click/update 1/2 :passing-witness)))
    ;; A passing witness fills even below the typing threshold.
    (let [after (:saved (click/click failed passing))]
      (is (= 1/2 (get-in after [:mission :rows 0 :belief])))
      (is (click/delivered after)))))

(deftest wrong-hole-and-invalid-receipts
  ;; wrong_hole and the rejection branch of apply.
  (let [one (:saved (click/click fresh accept))
        changes [[:judge "author"] [:evidence :author-assertion]
                 [:instrument (assoc (:instrument pass) :revision "other")]
                 [:instrument (assoc (:instrument pass) :reliability 1)]
                 [:hole-id "other"]]]
    (doseq [[key value] changes]
      (let [bad-type (assoc-in accept [1 :evidence key] value)
            bad-fill (assoc-in passing [2 key] value)]
        (is (= (assoc fresh :trail [[:rejected typing bad-type]])
               (:saved (click/click fresh bad-type))))
        (is (= (update-in one [:trail] conj [:rejected fill bad-fill])
               (:saved (click/click one bad-fill))))))
    (doseq [[before action verdict] [[fresh typing (assoc-in accept [1 :evidence :value] :recorded-mismatch)]
                                     [fresh typing (assoc-in decline [1 :evidence :value] :passing-witness)]
                                     [fresh typing passing] [fresh typing :nothing]
                                     [one fill [:fill "other" pass]] [one fill accept] [one fill :nothing]
                                     [one typing accept] [fresh fill passing]
                                     [fresh [:type-hole "other"] accept] [one [:attempt-fill "other"] passing]
                                     [fresh :stop accept]]]
      (is (= (update-in before [:trail] conj [:rejected action verdict])
             (click/apply before action verdict))))
    (doseq [[before action verdict] [[fresh typing accept] [one fill passing]]
            [path value] [[[:scope] :set-aside] [[:hole :resolver] {:kind :operator}]]]
      (let [unavailable (assoc-in before (into [:mission :rows 0] path) value)]
        (is (= (update-in unavailable [:trail] conj [:rejected action verdict])
               (click/apply unavailable action verdict)))))
    (doseq [bad [nil [] :empty [:typing {}] [:fill "proposal"] [:fill "proposal" (dissoc pass :judge)]
                 (update-in accept [1 :evidence] dissoc :instrument)
                 (assoc-in accept [1 :verdict] :unknown) (assoc-in passing [2 :value] :unknown)]]
      (is (= {:error :invalid-verdict :saved one} (click/click one bad) (click/apply one fill bad))))))

(deftest done-stays
  ;; done_stays, delivered and apply on stop with nothing.
  (let [complete (:saved (click/click typed passing))
        aside (assoc-in fresh [:mission :rows 0 :scope] :set-aside)
        operator (assoc-in fresh [:mission :rows 0 :hole :resolver] {:kind :operator})]
    (doseq [verdict [accept passing :nothing]]
      (is (= {:decision {:selected :done :actions []} :saved complete}
             (click/click complete verdict))))
    (is (= {:decision {:selected :done :actions []} :saved aside} (click/click aside :nothing)))
    (is (= :stop (get-in (click/click operator :nothing) [:decision :selected])))
    (is (= operator (:saved (click/click operator :nothing))))
    (is (= typing (:selected (click/choose (assoc-in fresh [:mission :entry :delivered] true)))))))

(deftest resume-run
  ;; resume_run, also replay a failed fill and a rejected receipt.
  (let [input (first fixture/fixtures)
        one (:saved (click/click fresh accept))]
    (doseq [before [one (:saved (click/click one failing))
                    (:saved (click/click one [:fill "wrong" pass]))]]
      (let [saved (edn/read-string (pr-str before))
            resumed (click/resume input saved)]
        (is (= before saved (:saved resumed)))
        (is (= (click/click before passing) (click/click (:saved resumed) passing)))))))

(deftest decision-and-check
  ;; click = apply s (choose s) v. The receipt is absent from the trial.
  (let [result (click/click fresh accept)
        choose click/choose
        seen (atom [])]
    (with-redefs [click/choose (fn [saved] (swap! seen conj saved) (choose saved))]
      (click/click fresh accept)
      (click/click fresh :nothing))
    (is (= [fresh fresh] @seen))
    (is (= (:decision result) (:decision (click/click fresh decline))
           (:decision (click/click fresh :nothing))))
    (is (= {:valid? false :failures #{:saved}}
           (click/check fresh accept (assoc-in result [:saved :mission :rows 0 :belief] 1/10))))
    (is (= {:valid? false :failures #{:decision}}
           (click/check fresh accept (update-in result [:decision :actions 0 :g :lo] inc))))
    (is (false? (:valid? (click/check fresh decline result))))
    (with-redefs [step/run-trial (constantly {:refusal [:trial :invalid-certificate]})]
      (is (= {:build-error [:trial :invalid-certificate] :saved fresh} (click/click fresh accept))))))
