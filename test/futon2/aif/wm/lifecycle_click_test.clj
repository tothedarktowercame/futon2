(ns futon2.aif.wm.lifecycle-click-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-first-fit-test :as example]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.lifecycle-start-test :as fixture]
            [futon2.aif.wm.selection-feasibility :as feasibility]))

(def fill [:attempt-fill "initial"])

(defn expected-state
  "LifecycleClick.state on the three LifecycleStart.Example inputs."
  [input link typing belief trail]
  {:mission {:entry {:id (:id input) :link link :needs [] :delivered false :in-scope true}
             :rows [{:hole {:id "initial" :place {:reading (:text input) :span [0 0]}
                            :resolver {:kind :agent :identity "agent"} :typing typing}
                     :scope :in-scope :needs [] :belief belief}]
             :stated #{} :want-of {"initial" #{:unit}}}
   :trail trail :splits []})

(def fresh (expected-state (first fixture/fixtures) [:single "x"] {:kind :untyped} 1/2 []))
(def typed (expected-state (first fixture/fixtures) [:single "x"]
                           {:kind :typed :statement "proposal"} 1/2 []))

(defn starting-score
  "SituatedNextMove.startingScore. The seed adds log(2)/42 to fixed G."
  [fixed]
  (+ fixed (/ (Math/log 2) 42)))

(defn encloses? [{:keys [lo hi]} expected]
  (and (<= (double lo) expected (double hi)) (< (double (- hi lo)) 1e-10)))

(defn by-action [decision]
  (into {} (map (juxt :action identity)) (:actions decision)))

(defn pattern [reading]
  {:pattern ["name" "name-v1"] :reading reading :row-id "initial"
   :square {:if #{} :however #{:unit} :because #{} :then #{:unit}}
   :cite {:unit {:start-byte 0 :end-byte 14}}
   :fitter "author" :judge "judge" :joint {:tension true :ground true :result true}})

(defn typing-verdict [reading statement verdict]
  [:typing (pattern reading) statement "adequacy-review" verdict #{} ""])

(def p (pattern (:text (first fixture/fixtures))))
(def alt (assoc p :pattern ["name-alt" "name-v2"]))
(def sample-parts {:if "work is open" :however "the name is missing"
                   :because "a name is needed" :then "name it"})
(defn listing [key] {:key key :parts sample-parts :writer nil})
(defn draft [pattern]
  {:pattern pattern :parts (assoc sample-parts :then "give the name in the record") :writer "writer"})
(def view {:text "Name required." :text-hash "hash" :library [(listing (:pattern p))]})
(def enlarged (update view :library #(into [(click/listing (draft alt))] %)))
(def fitting [:fit-row "initial"])
(def writing [:write-pattern "initial"])
(def typing [:type-hole "initial" ["name" "name-v1"]])
(def typing-alt [:type-hole "initial" ["name-alt" "name-v2"]])
(def negative-fit {:tension false :ground false :result false :words "" :said :does-not})
(def fit-reply [:fit [[p "proposal" click/fit-yes]]])
(def accept [:typing p "proposal" "adequacy-review" :adequate #{} ""])
(def decline (assoc accept 4 :inadequate))
(def retry (assoc accept 1 alt))
(def none-answer [:none-fits {:tension "no matching tension" :fitter "author" :text-hash "hash"}])
(def cited {:row "initial" :pattern ["name" "name-v1"] :text-hash "hash"})
(def note (assoc cited :judgment click/fit-yes :reading (:text (first fixture/fixtures)) :fitter "author" :judge "judge" :statement "proposal"
                 :then #{:unit} :spans {:if #{} :however #{[:unit 0 14]} :because #{}}))
(def fitted (assoc fresh :trail [[:fitted note :fits #{}]]))

(deftest saved-and-actions
  ;; Saved, resume, actions, idle, prior, canFill, half and direct.
  (is (= {:saved fresh} (click/resume (first fixture/fixtures) :unit nil)))
  (is (= {:saved typed}
         (click/resume (assoc-in (first fixture/fixtures) [:text :content-sha256] "updated") :other typed)))
  (is (= [fitting :stop] (click/actions view fresh)))
  (is (= [fill :stop] (click/actions view typed)))
  (is (= 1/2 (click/prior fresh typing) (click/prior typed :stop)))
  (let [missing (assoc-in typed [:mission :rows 0 :belief] nil)]
    (is (= [fill :stop] (click/actions view missing)))
    (is (= 1/2 (click/prior missing fill)))
    (is (= fill (:selected (click/choose view missing)))))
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
    (is (= [fitting :stop] (click/actions view empty-want)))
    (is (click/delivered (assoc-in fresh [:mission :rows] [])))
    (is (click/delivered (assoc-in fresh [:mission :rows 0 :scope] :set-aside)))
    (is (= #{} (click/finish empty-want)))
    (is (= :delivered (start/report (:mission empty-want) (click/finish empty-want))))
    (is (= :done (:selected (click/choose view (assoc-in fresh [:mission :rows 0 :scope] :set-aside)))))
    (is (= :stop (:selected (click/choose view (assoc-in fresh [:mission :rows 0 :hole :resolver]
                                                  {:kind :operator})))))))

(deftest mixed-priors
  ;; freshWins, directG. This menu gives each action its own
  ;; direct value, using retryScore at 1/10 and LifecycleFirstStep.scores at 1/2.
  (let [other (assoc-in (get-in fresh [:mission :rows 0]) [:hole :id] "other")
        mixed (-> typed (assoc-in [:mission :rows 0 :belief] 1/10)
                  (update-in [:mission :rows] conj other)
                  (assoc-in [:mission :want-of "other"] #{:unit}))
        result (click/choose view mixed)
        scores (by-action result)]
    (is (= [fill [:fit-row "other"] :stop] (click/actions view mixed)))
    (is (= 1/10 (click/prior mixed fill)))
    (is (= [1/10 0 9/10 0] (click/forecast mixed fill)))
    (is (= [0 1/2 0 1/2] (:D (click/trial view mixed))))
    (is (= (vec (repeat 4 [1/10 0 9/10 0])) (get-in (click/trial view mixed) [:B 0])))
    (is (= :valid (get-in result [:certificate :run])))
    (is (= [:fit-row "other"] (:selected result)))
    (is (encloses? (:g (scores fill)) (starting-score 2.975897570545463)))
    (is (encloses? (:g (scores [:fit-row "other"])) (starting-score 2.088722583458065)))
    (is (encloses? (:g (scores :stop)) (starting-score 2.803360380906535)))
    ;; minimum permits either equal leader. The build takes the earlier row.
    (let [tie (click/choose view (assoc-in mixed [:mission :rows 0 :belief] 1/2))]
      (is (= fill (:selected tie)))
      (is (= #{fill [:fit-row "other"]} (:tied tie)))
      (is (= :build-row-order (:tie-order tie))))))

(deftest uncertified
  (with-redefs [step/run-trial (constantly {:refusal [:trial :invalid-certificate]})]
    (is (= {:saved fresh :build-error [:trial :invalid-certificate]} (click/choose view fresh)))
    (is (= {:actions [] :selected :done}
           (click/choose view (assoc-in typed [:mission :rows 0 :hole :typing :kind] :filled))))))

;; LifecycleClick.evidence and proposal, with LifecycleTurn.Examples.obs.
(def pass
  {:hole-id "initial" :value :passing-witness
   :instrument {:modality "test" :revision "tool" :code-hash "code" :reliability 9/10}
   :artifact-revision "commit" :author "author" :judge "judge"
   :evidence [:independent-replay "proof"]})
(def mismatch (assoc pass :value :recorded-mismatch))
(defn expected-observation [statement verdict pattern]
  {:proposal statement :verdict verdict :pattern pattern
   :evidence {:hole-id "initial" :artifact-revision "hash"
              :value (if (= verdict :adequate) :passing-witness :recorded-mismatch)
              :instrument {:modality "test" :revision "tool" :code-hash "code" :reliability 9/10}
              :author "author" :judge "judge" :evidence [:external-judgment "adequacy-review"]}})

(def positive (expected-observation "proposal" :adequate ["name" "name-v1"]))
(def negative (expected-observation "proposal" :inadequate ["name" "name-v1"]))
(def passing [:fill "proposal" pass [] nil])
(def failing [:fill "proposal" mismatch [] nil])

(defn expected-typing
  "LifecycleClick.judge and typeClick, with literal posterior and typing."
  [input observation posterior typing]
  (let [hole {:id "initial" :place {:reading (:text input) :span [0 0]}
              :resolver {:kind :agent :identity "agent"} :typing {:kind :untyped}}]
    [:typing {:before hole :observation observation :prior-adequate 1/2
              :posterior-adequate posterior :threshold {:owner "joe" :value 4/5}
              :after (assoc hole :typing typing)} #{} (:verdict observation) #{} #{} ""]))

(defn assert-decision [decision selected action work-g work-mass stop-mass]
  (let [scores (by-action decision)]
    (is (= #{action :stop} (set (keys scores))))
    (is (= selected (:selected decision)))
    (is (= :valid (get-in decision [:certificate :run])))
    (is (encloses? (:g (scores action)) (starting-score work-g)))
    (is (encloses? (:g (scores :stop)) (starting-score 2.803360380906535)))
    (is (encloses? (:mass (scores action)) work-mass))
    (is (encloses? (:mass (scores :stop)) stop-mass))
    (is (= (:f (scores action)) (:f (scores :stop))))
    (is (< (Math/abs (- (double (:f (scores action))) (Math/log (/ 84.0 81)))) 1e-10))))

(deftest run-two
  ;; freshFitting, fittedOne, typedChoice, run_two, unnamed_run and resume_run.
  (doseq [[input link] (map vector fixture/fixtures [[:single "x"] [:set ["y" "z"]] nil])]
    (let [start (:saved (click/resume input :unit nil))
          pattern (pattern (:text input))
          reply [:fit [[pattern "proposal" click/fit-yes]]]
          proposal [:typing pattern "proposal" "adequacy-review" :adequate #{} ""]
          one (click/click view start reply)
          two (click/click view (:saved one) proposal)
          three (click/click view (:saved two) passing)
          crumb (expected-typing input positive 9/10 {:kind :typed :statement "proposal"})
          saved-note (assoc note :reading (:text input))
          trail [[:fitted saved-note :fits #{}] crumb]]
      (is (= (expected-state input link {:kind :untyped} 1/2 [[:fitted saved-note :fits #{}]]) (:saved one)))
      (is (= (expected-state input link {:kind :typed :statement "proposal"} 1/2 trail) (:saved two)))
      (is (= (expected-state input link {:kind :filled :statement "proposal"} 9/10
                             (conj trail [:fill "proposal" pass 1/2 9/10 [] nil])) (:saved three)))
      (is (= 9/10 (click/typing-belief (:saved two) "initial")))
      (is (= 1/2 (click/prior (:saved two) fill)))
      (is (= [false false true] (mapv #(click/delivered (:saved %)) [one two three])))
      (doseq [[before answer result action] [[start reply one fitting]
                                             [(:saved one) proposal two typing]
                                             [(:saved two) passing three fill]]]
        (assert-decision (:decision result) action action 2.088722583458065
                         0.6714251324423679 0.3285748675576321)
        (let [restored (edn/read-string (pr-str before))]
          (is (= before restored))
          (is (= result (click/click view restored answer)))
          (is (= {:valid? true :failures #{}} (click/check view restored answer result)))))
      (is (= (:saved three) (:saved (click/click view (:saved three) :nothing)))))))

(deftest supplied-fact-agreement
  ;; freshGoal, oneEligible, agreement, sameTrial and clickKeeps.
  (let [initial (click/fresh (first fixture/fixtures) :fact)
        pattern (assoc p :square {:if #{} :however #{:fact} :because #{} :then #{:fact}}
                         :cite {:fact {:start-byte 0 :end-byte 14}})
        first-click (click/click view initial [:fit [[pattern "proposal" click/fit-yes]]])
        second-click (click/click view (:saved first-click) (assoc accept 1 pattern))
        third-click (click/click view (:saved second-click) passing)
        states [initial (:saved first-click) (:saved second-click) (:saved third-click)]]
    (is (= {"initial" #{:fact}} (get-in initial [:mission :want-of])))
    (is (= (click/trial view fresh) (click/trial view initial)))
    (is (= (click/trial view fitted) (click/trial view (:saved first-click))))
    (is (= [typing fill] (mapv #(get-in % [:decision :selected]) [second-click third-click])))
    (is (= (assoc note :then #{:fact} :spans {:if #{} :however #{[:fact 0 14]} :because #{}})
           (get-in first-click [:saved :trail 0 1])))
    (is (= 9/10 (click/typing-belief (:saved second-click) "initial")))
    (is (= #{:fact} (click/finish (:saved third-click))))
    (is (click/delivered (:saved third-click)))
    (is (every? #(fit/distinct-goals? (:mission %)) states))))

(deftest same-write
  ;; sameWrite and clickPattern. The only possible fitted witness is the
  ;; one checked by the writer, including its separate citation corners.
  (let [row (get-in fresh [:mission :rows 0])
        result (:saved (click/click view fitted accept))
        written (fit/write (:mission fresh) []
                           [:typing {:text "Name required."
                                     :fit (assoc p :statement "proposal" :verdict :fits)
                                     :verdict :adequate :receipt "adequacy-review"}])]
    (is (= p (click/rebuild note row)))
    (is (= (:mission written) (:mission result)))
    (is (= (:breadcrumbs written) (click/judgments (:trail result))))
    (is (= [{:row "initial" :pattern ["name" "name-v1"] :text-hash "hash"
             :reading {:source {:path "a" :sha256 "hash"} :content-sha256 "hash" :receipt "receipt"}
             :fitter "author" :judge "judge" :statement "proposal" :then #{:unit}
             :judgment {:tension true :ground true :result true :words "" :said :fits}
             :spans {:if #{} :however #{[:unit 0 14]} :because #{}}}]
           (mapv second (:trail fitted))))))

(deftest offers-and-new-text
  ;; offers, newText, previous and unchanged.
  (let [row (get-in fresh [:mission :rows 0])
        requested (:saved (click/click view fresh none-answer))
        changed (assoc view :text "A new page" :text-hash "new")]
    (is (= [fitting :stop] (click/actions view fresh)))
    (is (= [writing :stop] (click/actions view requested)))
    (is (= [typing :stop] (click/actions view fitted)))
    (is (= [(:pattern p)] (click/fits-in-hand view fitted row)))
    (is (= [] (click/fits-in-hand (assoc view :library []) fitted row)))
    (doseq [s [requested fitted]]
      (is (= [fitting] (click/offer changed s row)))
      (is (= [fitting :stop] (click/actions changed s))))
    (is (= [fitting :stop] (click/actions (assoc view :library []) fresh)))
    (is (= [:none-fits {:row "initial" :text-hash "hash" :fitter "author" :tension "no matching tension"}]
           (peek (:trail requested))))
    ;; sameScore and fitScore.
    (is (= (mapv :g (:actions (click/choose view fresh)))
           (mapv :g (:actions (click/choose view fitted)))
           (mapv :g (:actions (click/choose view requested)))))))

(deftest written-fit
  ;; writtenFit, writes, nextFit and noRestoredFit.
  (let [requested (:saved (click/click view fresh none-answer))
        supply [:supply [(draft alt)]]
        written (:saved (click/click view requested supply))
        next-view (click/next view requested supply)
        reply [:fit [[alt "proposal" click/fit-yes]]]
        named (:saved (click/click next-view written reply))
        typed (:saved (click/click next-view named retry))]
    (is (= enlarged next-view))
    (is (= view (click/next view fresh supply)))
    (is (= [:written {:row "initial" :text-hash "hash" :patterns [[["name-alt" "name-v2"] "writer"]]}]
           (peek (:trail written))))
    (is (= [fitting writing fitting typing-alt fill]
           (mapv (fn [[v s]] (:selected (click/choose v s)))
                 [[view fresh] [view requested] [next-view written] [next-view named] [next-view typed]])))
    (is (empty? (click/answered "initial" "hash" written)))
    (is (not (click/needs-write? "initial" "hash" (:trail written))))
    (is (click/needs-write? "initial" "hash" (conj (:trail written) (peek (:trail requested)))))
    (is (click/delivered (:saved (click/click next-view typed passing))))
    (let [refused (click/apply view requested fitting [:fit [[p "proposal" negative-fit]]])]
      (is (= [] (click/additions view refused "initial" [(draft p)])))
      (is (= view (click/next view refused [:supply [(draft p)]]))))))

(deftest two-fits
  ;; twoFits, tiedTyping, afterInadequate, noRetyping and refusedTyping.
  (let [reply [:fit [[p "proposal" click/fit-yes] [alt "proposal" click/fit-yes]]]
        both (:saved (click/click enlarged fresh reply))
        decision (click/choose enlarged both)
        refused (:saved (click/click enlarged both decline))
        next (:saved (click/click enlarged refused retry))]
    (is (= [typing typing-alt :stop] (click/actions enlarged both)))
    (is (= #{typing typing-alt} (:tied decision)))
    (is (= :build-row-order (:tie-order decision)))
    (is (= typing (:selected decision)))
    (is (= (:g ((by-action decision) typing)) (:g ((by-action decision) typing-alt))))
    (is (= ["name-v1"] (click/refused "initial" "hash" refused)))
    (is (= 1/10 (click/typing-belief refused "initial")))
    (is (= [typing-alt :stop] (click/actions enlarged refused)))
    (is (= [:rejected typing :refused-before
            [:typing cited "proposal" "author" "judge" "adequacy-review" :adequate #{} ""]]
           (peek (:trail (click/apply enlarged refused typing accept)))))
    (is (= [fill :stop] (click/actions enlarged next)))
    (is (= 9/10 (click/typing-belief next "initial")))
    (is (= 1/2 (click/prior next fill)))))

(deftest answered-and-renamed
  ;; batchAnswered, refusedFitAgain, refusedName and answeredAfter.
  (let [renamed (assoc p :pattern ["renamed" "name-v1"])
        v (update view :library conj (listing (:pattern renamed)))
        reply [:fit [[p "proposal" negative-fit] [renamed "proposal" click/fit-yes]]]
        state (:saved (click/click v fresh reply))
        expected [:rejected fitting :refused-before [:unjudged (assoc cited :pattern ["renamed" "name-v1"]) "author"]]]
    (is (= [[:fitted (assoc note :judgment negative-fit) :does-not #{}] expected] (:trail state)))
    (is (false? (click/askable? v state "initial" renamed)))
    (is (= expected (peek (:trail (click/apply v state fitting [:fit [[renamed "proposal" click/fit-yes]]])))))
    (is (= [] (click/answered "other" "hash" state) (click/answered "initial" "new" state)))
    (doseq [action [fitting writing typing fill :stop :done]
            answer [fit-reply none-answer accept [:supply [(draft alt)]] passing :nothing]]
      (is (some #{"name-v1"} (click/answered "initial" "hash" (click/apply v state action answer)))))
    (is (= [[:fitted note :fits #{}] expected]
           (:trail (click/apply v fresh fitting [:fit [[p "proposal" click/fit-yes] [renamed "proposal" click/fit-yes]]]))))))

(deftest rejection-answers
  ;; apply, recordFit and describe. Each Answer is literal plain data.
  (let [unlisted (assoc view :library [])
        wrong (assoc p :row-id "other")
        bad-reading (assoc-in none-answer [1 :text-hash] "old")
        other-fill (assoc-in passing [2 :hole-id] "other")
        rendered [:typing cited "proposal" "author" "judge" "adequacy-review" :adequate #{} ""]
        unjudged [:unjudged cited "author"]]
    (doseq [[v s action answer reason expected]
            [[view fresh fitting accept :wrong-action rendered]
             [view fresh :stop fit-reply :wrong-action [:batch [[note :fits]]]]
             [view fresh fitting :nothing :wrong-action :nothing]
             [unlisted fresh fitting fit-reply :outside-library [:fit note :fits]]
             [view fitted writing [:supply [(draft p)]] :no-usable-pattern [:supply [cited]]]
             [view fresh fitting [:fit [[wrong "proposal" click/fit-yes]]] :wrong-row
              [:fit (assoc note :row "other") :fits]]
             [view typed fill other-fill :wrong-row other-fill]
             [view typed fill (assoc passing 1 "wrong") :invalid-fill (assoc passing 1 "wrong")]
             [view fitted fitting fit-reply :refused-before unjudged]
             [view fresh fitting bad-reading :invalid-reading bad-reading]
             [view fresh typing accept :no-fit-in-hand rendered]
             [view fresh fitting [:fit []] :empty-fit [:batch []]]]]
      (let [after (click/apply v s action answer)]
        (is (= (:mission s) (:mission after)))
        (is (= (conj (:trail s) [:rejected action reason expected]) (:trail after)))
        (is (= after (edn/read-string (pr-str after))))
        (is (not-any? #(and (map? %) (contains? % :square)) (tree-seq coll? seq (:trail after))))))
    (let [declined (click/apply unlisted fresh fitting fit-reply)]
      ;; listedAgain. The refusal was about the library, not the fit.
      (is (= [] (click/refused "initial" "hash" declined)))
      (is (click/askable? view declined "initial" p))
      (is (= [:fitted note :fits #{}] (peek (:trail (click/apply view declined fitting fit-reply))))))))

(deftest note-alias
  ;; sameFacts and noteAlias. Moving the only citation from HOWEVER to IF
  ;; changes the note and leaves the required HOWEVER empty.
  (let [changed (assoc p :square {:if #{:unit} :however #{} :because #{} :then #{:unit}})
        alternate (assoc accept 1 changed)
        rejected (click/apply view fitted typing alternate)]
    (is (not= note (click/note changed "proposal")))
    (is (= #{:however} (:failed (fit/eligibility (:mission fresh) (:text view) []
                                                (assoc changed :statement "proposal" :verdict :fits)))))
    (is (= {:if #{[:unit 0 14]} :however #{} :because #{}}
           (:spans (click/note changed "proposal"))))
    (is (= [:rejected typing :no-fit-in-hand
            [:typing cited "proposal" "author" "judge" "adequacy-review" :adequate #{} ""]]
           (peek (:trail rejected))))
    (is (= (:mission fitted) (:mission rejected)))
    (is (= [:type-hole "initial" ["name" "name-v1"]] (:selected (click/choose view rejected))))))

(deftest same-eligibility
  ;; sameEligibility assumes the same JointFit result. A changed receipt
  ;; leaves the content hash fixed and the fit eligible.
  (let [row (get-in fresh [:mission :rows 0])
        held (assoc-in fresh [:mission :stated] #{:unit})
        other (assoc-in fresh [:mission :rows 0 :hole :id] "other")
        new-reading (assoc-in fresh [:mission :rows 0 :hole :place :reading :receipt] "new receipt")
        bad-span (assoc-in p [:cite :unit :end-byte] 15)]
    (doseq [[saved pattern failures] [[fresh p #{}] [other p #{:listed}]
                                      [new-reading p #{}] [fresh bad-span #{:citation}]
                                      [held p #{:outstanding :goal-outstanding}]]]
      (let [current (get-in saved [:mission :rows 0])
            rebuilt (click/rebuild (click/note pattern "proposal") current)
            eligible (fn [value] (fit/eligibility (:mission saved) (:text view) []
                                                  (assoc value :statement "proposal" :verdict :fits)))]
        (is (= pattern rebuilt))
        (is (= (eligible pattern) (eligible rebuilt)))
        (is (= failures (:failed (eligible rebuilt))))))
    (let [changed (assoc new-reading :trail (:trail fitted))]
      (is (= (click/rebuild note row) (click/rebuild note (get-in changed [:mission :rows 0]))))
      (is (= [[:fitted note :fits #{}]] (:trail changed)))
      (is (= [(:pattern p)] (click/fits-in-hand view changed (get-in changed [:mission :rows 0]))))
      (is (= [typing :stop] (click/actions view changed))))))

(deftest separate-judges
  ;; separateJudges. The fit survives an EDN round trip before the second
  ;; click. Only the typing breadcrumb names the statement reviewer.
  (let [first-click (click/click view fresh fit-reply)
        saved (edn/read-string (pr-str (:saved first-click)))
        reviewer (assoc p :judge "reviewer")
        answer [:typing reviewer "proposal" "receipt" :adequate #{} ""]
        result (click/click view saved answer)
        observation (-> positive (assoc-in [:evidence :judge] "reviewer")
                        (assoc-in [:evidence :evidence] [:external-judgment "receipt"]))
        crumb (expected-typing (first fixture/fixtures) observation 9/10
                               {:kind :typed :statement "proposal"})]
    (is (= fitted saved))
    (is (click/held-fit? view saved "initial" reviewer "proposal"))
    (is (= typing (get-in result [:decision :selected])))
    (is (= [[:fitted note :fits #{}] crumb] (get-in result [:saved :trail])))
    (is (= "judge" (get-in result [:saved :trail 0 1 :judge])))
    (is (= "reviewer" (get-in result [:saved :trail 1 1 :observation :evidence :judge])))
    (is (= :typed (get-in result [:saved :mission :rows 0 :hole :typing :kind])))
    (is (:valid? (click/check view saved answer result)))))

(deftest typing-conditions
  ;; selfJudged, emptyJudge and predicateMatters. A key may be offered
  ;; while the supplied judgment or its square fails eligibility.
  (let [false-tension (assoc-in p [:joint :tension] false)]
    (is (= note (click/note false-tension "proposal")))
    (is (= #{:tension} (:failed (fit/eligibility (:mission fresh) (:text view) []
                                               (assoc false-tension :statement "proposal" :verdict :fits)))))
    (is (= [typing :stop] (click/actions view fitted)))
    (doseq [[pattern statement] [[(assoc p :judge "author") "proposal"]
                                 [(assoc p :judge "") "proposal"]
                                 [false-tension "proposal"]
                                 [(assoc p :fitter "another") "proposal"]
                                 [p "other statement"]
                                 [(assoc-in p [:reading :receipt] "different") "proposal"]
                                 [(assoc-in p [:cite :unit :end-byte] 13) "proposal"]]]
      (let [answer [:typing pattern statement "receipt" :adequate #{} ""]
            after (:saved (click/click view fitted answer))]
        (is (= (:mission fitted) (:mission after)))
        (is (= [[:fitted note :fits #{}]
                [:rejected typing :no-fit-in-hand
                 [:typing cited statement (:fitter pattern) (:judge pattern) "receipt" :adequate #{} ""]]]
               (:trail after)))))))

(deftest invalid-fit-judge
  ;; invalidJudge. A bad seat pair never consumes
  ;; the question, even for a negative judgment.
  (doseq [[fitter judge] [["author" "author"] ["author" ""] ["" "judge"]]
          verdict [:fits :does-not]]
    (let [bad (assoc p :fitter fitter :judge judge)
          judgment (if (= :fits verdict) click/fit-yes negative-fit)
          bad-note (assoc note :fitter fitter :judge judge :judgment judgment)
          answer [:fit [[bad "proposal" judgment]]]
          rejected (:saved (click/click view fresh answer))
          corrected (:saved (click/click view rejected fit-reply))
          typed (:saved (click/click view corrected accept))]
      (is (= [[:rejected fitting :invalid-fit-judge [:fit bad-note verdict]]] (:trail rejected)))
      (is (= [] (click/answered "initial" "hash" rejected) (click/refused "initial" "hash" rejected)))
      (is (click/askable? view rejected "initial" p))
      (is (= [:fitted note :fits #{}] (peek (:trail corrected))))
      (is (= :typed (get-in typed [:mission :rows 0 :hole :typing :kind])))
      (is (= :refused-before (get-in (click/apply view fitted fitting answer) [:trail 1 2])))
      (is (= :outside-library (get-in (click/apply (assoc view :library []) fresh fitting answer)
                                      [:trail 0 2])))
      (is (= :wrong-row (get-in (click/apply view fresh [:fit-row "other"] answer) [:trail 0 2]))))))

(deftest bad-note-in-trail
  ;; A pre-existing bad fit cannot authorize typing by a different judge.
  (doseq [judge ["author" ""]]
    (let [saved (assoc-in fitted [:trail 0 1 :judge] judge)
          reviewer (assoc p :judge "reviewer")
          result (click/apply view saved typing (assoc accept 1 reviewer))]
      (is (= [] (click/fits-in-hand view saved (get-in saved [:mission :rows 0]))))
      (is (= [fitting :stop] (click/actions view saved)))
      (is (not (click/held-fit? view saved "initial" reviewer "proposal")))
      (is (= (:mission saved) (:mission result)))
      (is (= [:rejected typing :no-fit-in-hand
              [:typing cited "proposal" "author" "reviewer" "adequacy-review" :adequate #{} ""]]
             (peek (:trail result)))))))

(deftest typing-words
  ;; applyTypingWith. The exact string belongs to the entry, outside the
  ;; breadcrumb passed to the first-fit reader.
  (let [words "  The evidence holds.\nÉpreuve.  "
        answer (assoc accept 6 words)
        result (click/apply view fitted typing answer)
        ordinary (click/apply view fitted typing accept)
        crumb (second (expected-typing (first fixture/fixtures) positive 9/10
                                       {:kind :typed :statement "proposal"}))]
    (is (= [:typing crumb #{} :adequate #{} #{} words] (peek (:trail result))))
    (is (= result (edn/read-string (pr-str result))))
    (is (= (:mission ordinary) (:mission result)))
    (is (= (click/judgments (:trail ordinary)) (click/judgments (:trail result))))
    (is (= (click/typing-belief ordinary "initial") (click/typing-belief result "initial")))
    (is (= (click/actions view ordinary) (click/actions view result)))
    (is (= (click/choose view ordinary) (click/choose view result)))
    (is (= (split/mentioned (pop (peek (:trail result)))) (split/mentioned (peek (:trail result)))))))

(deftest invalid-carriers
  (doseq [answer [[:typing {}] [:typing p "q" "receipt" :unknown #{} ""]
                  (pop accept) (assoc accept 6 nil) (assoc accept 6 :reason)
                  (assoc accept 5 nil) (assoc accept 5 [:unit])
                  (assoc accept 5 {:unit true}) (conj accept false)
                  [:fit [[(assoc p :statement "extra") "q" click/fit-yes]]]
                  [:fit [[(assoc-in p [:square :then] #{identity}) "q" click/fit-yes]]]
                  [:fit [[p "q" :unknown]]] [:none-fits {:tension "t"}]
                  [:supply [(draft (dissoc p :joint))]] [:fill "q" {}]]]
    (is (= {:error :invalid-verdict :saved fitted} (click/click view fitted answer)))
    (is (= {:error :invalid-verdict :saved fitted} (click/apply view fitted typing answer)))))

(deftest fill-review-carrier
  ;; LifecycleClick.FillReview. Validation of the answer comes after its shape.
  (let [d {:fault :statement :judge "judge" :receipt "second receipt" :words ""}
        review {:diagnosis d :rebuttal ["" nil]}]
    (is (click/verdict? failing))
    (is (click/verdict? (assoc failing 4 review)))
    (is (click/verdict? (assoc failing 4 {:diagnosis nil :rebuttal nil})))
    (is (= {:error :invalid-verdict :saved typed}
           (click/apply view typed fill (pop failing))))
    (doseq [bad [(pop failing) (conj failing nil)
                 (assoc failing 4 {}) (assoc failing 4 (dissoc review :diagnosis))
                 (assoc failing 4 (assoc review :extra true))
                 (assoc failing 4 (assoc review :rebuttal ["words"]))
                 (assoc failing 4 (assoc review :rebuttal [nil pass]))
                 (assoc failing 4 (assoc review :rebuttal ["words" {}]))
                 (assoc failing 4 (assoc-in review [:diagnosis :fault] :other))
                 (assoc failing 4 (assoc-in review [:diagnosis :words] nil))
                 (assoc failing 4 (assoc review :diagnosis (dissoc d :receipt)))
                 (assoc failing 4 (assoc-in review [:diagnosis :extra] "x"))]]
      (is (not (click/verdict? bad))))))

(deftest invalid-fill-reviews
  ;; LifecycleClick.validReview. A diagnosis requires a final mismatch.
  (let [d {:fault :statement :judge "judge" :receipt "second receipt" :words "wrong claim"}
        reviewed (assoc failing 4 {:diagnosis d :rebuttal nil})
        reversed (assoc failing 4 {:diagnosis nil :rebuttal ["Please check the replay." pass]})
        start (click/apply view fitted typing accept)
        bad-replies [(assoc passing 4 {:diagnosis nil :rebuttal nil})
                     (assoc reviewed 2 pass)
                     (assoc-in reversed [4 :rebuttal 1 :hole-id] "other")
                     (assoc-in reversed [4 :rebuttal 1 :artifact-revision] "other")
                     (assoc-in reversed [4 :rebuttal 1 :author] "other")
                     (assoc-in reversed [4 :rebuttal 1 :judge] "other")
                     (assoc-in reversed [4 :rebuttal 1 :evidence] :author-assertion)
                     (assoc-in reversed [4 :rebuttal 1 :instrument :revision] "other")
                     (assoc-in reversed [4 :diagnosis] d)
                     (assoc-in reversed [2 :evidence] :author-assertion)
                     (assoc-in reversed [2 :instrument :revision] "other")
                     (assoc-in reviewed [2 :judge] "author")]]
    (doseq [reply bad-replies]
      (let [after (click/apply view start fill reply)]
        (is (click/verdict? reply))
        (is (= (update start :trail conj [:rejected fill :invalid-fill reply]) after))
        (is (= 1/2 (click/prior after fill)))
        (is (= 9/10 (click/typing-belief after "initial")))
        (is (= (feasibility/readings start) (feasibility/readings after)))
        (is (= [fill :stop] (click/actions view after)))
        (is (= [] (click/worker-history after (get-in after [:mission :rows 0]))))))))

(deftest omitted-fill-diagnoses
  ;; LifecycleClick.suppliedReview and typingOnFault.
  (let [diagnosis {:fault :statement :judge "judge" :receipt "note" :words "wrong claim"}
        start (click/apply view fitted typing accept)
        ordinary (click/apply view start fill failing)]
    (doseq [[note reason] [[diagnosis nil]
                           [(assoc diagnosis :judge "other") :wrong-judge]
                           [(assoc diagnosis :judge "author") :wrong-judge]
                           [(assoc diagnosis :receipt "") :missing-receipt]
                           [(assoc diagnosis :judge "other" :receipt "") :wrong-judge]]
            rebuttal [nil ["Same result on replay." mismatch]]]
      (let [review {:diagnosis note :rebuttal rebuttal}
            after (click/apply view start fill (assoc failing 4 review))
            audit (get-in after [:trail 2 6])
            expected {:first mismatch
                      :review (assoc review :diagnosis (when-not reason note))
                      :text-hash "hash"
                      :typing-after (when-not reason 1/2)}
            expected (if reason (assoc expected :omitted [note reason]) expected)
            supplied (if-let [[original] (:omitted audit)]
                       (assoc (:review audit) :diagnosis original)
                       (:review audit))]
        (is (= (assoc-in ordinary [:trail 2 6] expected) after))
        (is (= (pr-str expected) (pr-str audit)))
        (is (= review supplied))
        (is (= (if reason 9/10 1/2) (click/typing-belief after "initial")))))
    ;; A valid first observation is independent. Exercise the defensive
    ;; branch with a made-up observation before that check.
    (is (= [diagnosis :judge-is-worker]
           (click/omitted-fault (assoc mismatch :author "judge")
                                {:diagnosis diagnosis :rebuttal nil})))))

(deftest review-without-second-verdict
  ;; argumentOnly and ordinaryAudit. A present review is recorded even if empty.
  (let [start (click/apply view fitted typing accept)
        ordinary (click/apply view start fill failing)]
    (doseq [review [{:rebuttal ["The replay used the wrong input." nil] :diagnosis nil}
                    {:rebuttal nil :diagnosis nil}]]
      (let [reply (assoc failing 4 review)
            after (click/apply view start fill reply)
            audit {:first mismatch :review review :text-hash "hash" :typing-after nil}]
        (is (= (assoc-in ordinary [:trail 2 6] audit) after))
        (is (= 9/10 (click/typing-belief after "initial")))
        (is (= 1/10 (click/prior after fill)))))
    (let [review {:rebuttal ["" pass] :diagnosis nil}
          reply (assoc failing 4 review)
          after (click/apply view start fill reply)]
      (is (click/delivered after))
      (is (= 9/10 (click/prior after fill)))
      (is (= review (get-in after [:trail 2 6 :review]))))))

(deftest repeat-with-review
  ;; repeatWithReview precedes the review check and keeps the original response.
  (let [saved (click/apply view typed fill failing)
        reply (assoc failing 4 {:rebuttal ["Try again" pass] :diagnosis nil})
        invalid (assoc-in reply [4 :rebuttal 1 :artifact-revision] "wrong")]
    (doseq [attempt [reply invalid]]
      (is (= (update saved :trail conj [:rejected fill :reused-revision attempt])
             (click/apply view saved fill attempt))))))

(deftest run-failed-fill
  ;; run_failed_fill, retryScore and retryOrder. At 1/10 the attempt's
  ;; G is .18 log(297/400) + .82 log(1353/50) - .9 log(.9) - .1 log(.1).
  (let [one (:saved (click/click view fitted accept))
        failed (:saved (click/click view one failing))
        repaired (assoc-in passing [2 :artifact-revision] "repaired")]
    (is (= (conj (:trail one) [:fill "proposal" mismatch 1/2 1/10 [] nil]) (:trail failed)))
    (is (= 1/10 (click/prior failed fill)))
    (assert-decision (click/choose view failed) :stop fill 2.975897570545463
                     0.4569723907031656 0.5430276092968345)
    (is (= failed (:saved (click/click view failed :nothing))))
    (is (= 1/2 (click/update 1/10 :passing-witness)))
    (is (= 1/2 (click/prior (click/apply view failed fill repaired) fill)))
    (is (click/delivered (click/apply view failed fill repaired)))
    (is (= (click/click view failed :nothing)
           (click/click view (edn/read-string (pr-str failed)) :nothing)))))

(deftest wrong-hole
  ;; wrong_hole. A passing answer for a different id does not fill the row.
  (let [reply (assoc-in passing [2 :hole-id] "other")
        result (:saved (click/click view typed reply))]
    (is (= (:mission typed) (:mission result)))
    (is (= [[:rejected fill :wrong-row reply]] (:trail result)))
    (is (= (click/click view result passing)
           (click/click view (edn/read-string (pr-str result)) passing)))
    (doseq [bad [(assoc pass :judge "author") (assoc pass :evidence :author-assertion)
                 (assoc-in pass [:instrument :revision] "another")]]
      (is (= [:rejected fill :invalid-fill [:fill "proposal" bad [] nil]]
             (peek (:trail (click/apply view typed fill [:fill "proposal" bad [] nil]))))))))

(deftest blocked-second
  ;; anotherGoal, collision, blockedSecond and sharedGoal.
  (let [other (assoc-in (get-in fresh [:mission :rows 0]) [:hole :id] "other")
        both (-> fresh (update-in [:mission :rows] conj other)
                 (assoc-in [:mission :want-of "other"] #{:unit}))
        blocked (assoc-in both [:mission :rows 0 :hole :typing] {:kind :filled :statement "checked"})]
    (doseq [s [both (assoc-in both [:mission :want-of "initial"] #{})]]
      (let [kept (:saved (click/click view s fit-reply))
            denied (click/apply view kept typing accept)]
        (is (= [[:fitted note :fits #{}]] (:trail kept)))
        (is (= [] (click/fits-in-hand view kept (get-in s [:mission :rows 0]))))
        (is (not (click/askable? view kept "initial" p)))
        (is (= (:mission s) (:mission denied)))
        (is (= [:rejected typing :no-fit-in-hand (click/describe accept)] (peek (:trail denied))))))
    (is (= [:stop] (click/actions view blocked)))
    (is (= :done (:selected (click/choose view blocked))))
    (is (= blocked (:saved (click/click view blocked accept))))
    (is (click/delivered blocked))))

(deftest retained-fit
  ;; acceptedFit and inHand_iff. A positive verdict is recorded even if
  ;; the supplied fit fails eligibility. Typing checks the actual witness.
  (let [invalid (assoc-in p [:joint :result] false)
        kept (click/record-fit view "initial" fresh [invalid "proposal" click/fit-yes])
        denied (click/apply view kept typing (assoc accept 1 invalid))]
    (is (= fitted kept))
    (is (= ["name-v1"] (click/answered "initial" "hash" kept)))
    (is (= [] (click/refused "initial" "hash" kept)))
    (is (= (:mission fresh) (:mission denied)))
    (is (= :no-fit-in-hand (get-in denied [:trail 1 2])))))

(deftest two-rows-retained-fit
  ;; TwoRows.firstSuppliesIf and goalChanged. IF is cited, not a held-fact
  ;; prerequisite. A collision of goals, in contrast, blocks the offer.
  (let [second-fit (dissoc example/second-pattern :statement :verdict)
        key ["other-press" "press-v1"]
        action [:type-hole "other" key]
        reply [:fit [[second-fit example/statement click/fit-yes]]]
        judgment [:typing second-fit example/statement example/receipt :adequate #{} ""]
        v {:text example/text :text-hash "hash"
           :library (mapv listing [["name" "name-v1"] ["press" "press-v1"] ["alt" "alt-v1"] key])}
        before {:mission (-> example/two (assoc-in [:want-of "other"] #{2})
                              (assoc-in [:rows 0 :hole :typing] {:kind :typed :statement "checked"}))
                :trail [] :splits []}
        a (click/apply v before [:fit-row "other"] reply)
        b (click/apply v a fill [:fill "checked" pass [] nil])
        typed (click/apply v b action judgment)]
    (is (= #{} (click/finish a)))
    (is (= #{0} (click/finish b)))
    (is (= [fill action :stop] (click/actions v a)))
    (is (= [action :stop] (click/actions v b)))
    (is (not (click/askable? v b "other" second-fit)))
    (is (= [(-> example/row (assoc :belief 9/10)
                (assoc-in [:hole :typing] {:kind :filled :statement "checked"}))
            (assoc-in example/other [:hole :typing] {:kind :typed :statement example/statement})]
           (get-in typed [:mission :rows])))
    (let [start {:mission (assoc-in example/two [:want-of "initial"] #{2}) :trail [] :splits []}
          first-fit (assoc p :square {:if #{} :however #{0} :because #{} :then #{0 2}}
                           :cite {0 {:start-byte 0 :end-byte 14}})
          saved (click/apply v start [:fit-row "other"] reply)
          both (click/apply v saved fitting [:fit [[first-fit "new goal" click/fit-yes]]])
          changed (click/apply v both typing [:typing first-fit "new goal" "review" :adequate #{} ""])]
      (is (= [:fitted] (mapv first (:trail saved))))
      (is (= [] (click/fits-in-hand v saved example/other)))
      (is (= [key] (click/fits-in-hand v changed example/other)))
      (is (= [fill [:fit-row "other"] :stop] (click/actions v changed)))
      (is (= {"initial" #{0 2} "other" #{1}} (get-in changed [:mission :want-of])))
      (is (not (click/askable? v changed "other" second-fit))))))

(deftest covered
  ;; Covered.ties and stuck. First row wins the ties in this build's order.
  (let [initial {:mission example/two :trail [] :splits []}
        pattern (-> example/pattern (dissoc :statement :verdict) (assoc-in [:square :then] #{0 1}))
        v {:text example/text :text-hash "hash" :library [(listing (:pattern pattern))]}
        reply [:fit [[pattern "Check both facts" click/fit-yes]]]
        proposal [:typing pattern "Check both facts" "review" :adequate #{} ""]
        one (click/click v initial reply)
        two (click/click v (:saved one) proposal)
        three (click/click v (:saved two) [:fill "Check both facts" pass [] nil])
        done (:saved three)
        other [:fit-row "other"]]
    (doseq [[result first-action] [[one fitting] [three fill]]]
      (let [decision (:decision result)
            scores (by-action decision)]
        (is (= #{first-action other} (:tied decision)))
        (is (= first-action (:selected decision)))
        (is (= (:g (scores first-action)) (:g (scores other))))
        (is (encloses? (:g (scores first-action)) (starting-score 2.088722583458065)))))
    (is (= [false false true] (mapv #(click/delivered (:saved %)) [one two three])))
    (is (= [:stop] (click/actions v done)))
    (is (= :done (:selected (click/choose v done))))
    (is (= example/other (get-in done [:mission :rows 1])))
    (is (click/settled? done example/other))
    (is (= #{0 1} (click/finish done)))
    (is (= done (:saved (click/click v done proposal))))
    (let [swapped (update-in initial [:mission :rows] reverse)
          rejected (:saved (click/click v swapped reply))]
      (is (= [:rejected other :wrong-row [:fit (click/note pattern "Check both facts") :fits]]
             (peek (:trail rejected)))))))

(deftest delivered-second
  ;; TwoRows.deliveredSecond and wrongRow, with the original first row filled.
  (let [before {:mission (-> example/two (assoc-in [:want-of "other"] #{2})
                              (assoc-in [:rows 0 :hole :typing] {:kind :filled :statement "checked"}))
                :trail [] :splits []}
        pattern (dissoc example/second-pattern :statement :verdict)
        v {:text example/text :text-hash "hash" :library [(listing (:pattern pattern))]}
        reply [:fit [[pattern example/statement click/fit-yes]]]
        one (:saved (click/click v before reply))
        two (:saved (click/click v one [:typing pattern example/statement example/receipt :adequate #{} ""]))
        three (:saved (click/click v two [:fill example/statement (assoc pass :hole-id "other") [] nil]))]
    (doseq [[state action] [[before [:fit-row "other"]] [two [:attempt-fill "other"]]]]
      (assert-decision (click/choose v state) action action 2.088722583458065
                       0.6714251324423679 0.3285748675576321))
    (is (= [[:fit-row "other"] :stop] (click/actions v before)))
    (is (= [[:type-hole "other" (:pattern pattern)] :stop] (click/actions v one)))
    (is (= [[:attempt-fill "other"] :stop] (click/actions v two)))
    (is (= [1 2 3] (mapv (comp count :trail) [one two three])))
    (is (= [#{} :adequate #{} #{} ""] (subvec (peek (:trail two)) 2)))
    (is (= 9/10 (click/prior three [:attempt-fill "other"])))
    (is (click/delivered three))
    (is (= #{0 2} (click/finish three)))))

(deftest decision-and-check
  (let [result (click/click view fitted accept)]
    (is (= {:valid? true :failures #{}} (click/check view fitted accept result)))
    (is (= #{:saved} (:failures (click/check view fitted accept
                                             (assoc-in result [:saved :mission :rows 0 :belief] 1/10)))))
    (is (= #{:decision} (:failures (click/check view fitted accept (assoc-in result [:decision :selected] :stop)))))
    (is (false? (:valid? (click/check (assoc view :library []) fitted accept result))))))

(deftest finish-and-report
  ;; finish and agrees. The first filled row supplies 0 and 1. Only 2
  ;; remains outstanding. Setting aside the other row does not supply 2.
  (let [done (assoc-in example/row [:hole :typing] {:kind :filled :statement "checked"})
        partial {:mission (assoc example/two :rows [done example/other]
                                 :want-of {"initial" #{0 1} "other" #{1 2}}) :trail [] :splits []}
        complete (assoc-in partial [:mission :rows 1 :hole :typing] {:kind :filled :statement "done"})
        aside (assoc-in partial [:mission :rows 1 :scope] :set-aside)]
    (doseq [[saved credited delivered report] [[partial #{0 1} false [:partial #{"other"}]]
                                             [complete #{0 1 2} true :delivered]
                                             [aside #{0 1} true :delivered]]]
      (is (= credited (click/finish saved)))
      (is (= delivered (click/delivered saved)))
      (is (= report (start/report (:mission saved) (click/finish saved)))))))

(deftest zero-score
  ;; zeroScore and zeroOrder. G = log(33/2) + .7 log(2).
  (let [saved (assoc-in typed [:mission :rows 0 :belief] 0)
        decision (click/choose view saved)
        scores (by-action decision)]
    (is (= [fill :stop] (click/actions view saved)))
    (is (= :stop (:selected decision)))
    (is (encloses? (:g (scores fill)) (starting-score 3.2885634072984966)))
    (is (encloses? (:g (scores :stop)) (starting-score 2.803360380906535)))))

(deftest held-sources
  ;; sources, agrees and noWork. Fact 0 is stated, 1 has two filled
  ;; witnesses, and 2 has both kinds. The set-aside row supplies nothing.
  (let [done (assoc-in example/row [:hole :typing] {:kind :filled :statement "checked"})
        second-done (assoc-in done [:hole :id] "second")
        aside (-> done (assoc :scope :set-aside) (assoc-in [:hole :id] "aside"))
        waiting (assoc-in example/other [:hole :typing] {:kind :typed :statement "proposal"})
        saved {:mission (assoc example/two :rows [done second-done aside waiting]
                              :stated #{0 2 :unused}
                              :want-of {"initial" #{1 2} "second" #{1}
                                        "aside" #{1 3} "other" #{0 1 2}})
               :trail [] :splits []}]
    (is (= #{0 1 2 :unused} (click/finish saved)))
    (is (= {0 :stated 1 ["initial" "second"] 2 :stated} (click/sources saved waiting)))
    (is (false? (click/settled? saved aside)))
    (is (nil? (click/sources saved aside)))
    (is (click/settled? saved waiting))
    (is (= :delivered (start/report (:mission saved) (click/finish saved))))
    (is (click/delivered saved))
    (is (= [:stop] (click/actions view saved)))
    (is (= :done (:selected (click/choose view saved))))
    (let [outstanding (assoc-in saved [:mission :want-of "other"] #{3})]
      (is (false? (click/delivered outstanding)))
      (is (= [[:attempt-fill "other"] :stop] (click/actions view outstanding))))
    ;; Stated facts alone settle both original rows without work.
    (let [stated {:mission (assoc example/two :stated #{0 1}) :trail [] :splits []}]
      (is (click/delivered stated))
      (is (= #{0 1} (click/finish stated)))
      (is (= [:stop] (click/actions view stated)))
      (is (= {:decision {:selected :done :actions []} :saved stated}
             (click/click view stated :nothing))))
    ;; apply still accepts an explicitly supplied action outside the menu.
    (let [covered (assoc-in typed [:mission :stated] #{:unit})]
      (is (= [:stop] (click/actions view covered)))
      (is (= :filled (get-in (click/apply view covered fill passing) [:mission :rows 0 :hole :typing :kind]))))))

(deftest previous-menu
  ;; previous, typeG and stopG. A set-aside row supplies no facts.
  ;; The other row remains available, with the original scores.
  (let [aside (assoc-in fresh [:mission :rows 0 :scope] :set-aside)
        aside-filled (assoc-in aside [:mission :rows 0 :hole :typing] {:kind :filled :statement "old"})
        still-open (-> aside-filled
                       (update-in [:mission :rows] conj example/other)
                       (assoc-in [:mission :want-of "other"] #{:unit}))]
    (doseq [s [aside aside-filled (assoc-in fresh [:mission :rows] [])]]
      (is (click/delivered s))
      (is (= [:stop] (click/actions view s)))
      (is (= :done (:selected (click/choose view s)))))
    (is (false? (click/delivered still-open)))
    (is (= [[:fit-row "other"] :stop] (click/actions view still-open)))
    (assert-decision (click/choose view still-open) [:fit-row "other"] [:fit-row "other"] 2.088722583458065
                     0.6714251324423679 0.3285748675576321)))

(deftest denied-and-cautious
  ;; FitReply.yes, cautious, denied, deniedThen and invalidSaved.
  (let [yes (assoc click/fit-yes :words "The passages support the proposal.")]
    (doseq [[reply effective] (concat (for [key [:tension :ground :result]]
                                       [(assoc yes key false) :does-not])
                                     (for [said [:does-not :could-not-say]]
                                       [(assoc yes :said said) said]))]
      (let [answer [:fit [[p "proposal" reply]]]
            saved (click/apply view fresh fitting answer)
            restored (edn/read-string (pr-str saved))
            after (click/apply view restored typing accept)]
        (is (= [effective true] (click/read-fit-reply reply)))
        (is (= [[:fitted (assoc note :judgment reply) effective #{}]] (:trail saved)))
        (is (= saved restored))
        (is (= ["name-v1"] (click/refused "initial" "hash" restored)
               (click/answered "initial" "hash" restored)))
        (is (not (click/askable? view restored "initial" p)))
        (is (= [] (click/fits-in-hand view restored (get-in fresh [:mission :rows 0]))))
        (is (not (click/held-fit? view restored "initial" p "proposal")))
        (is (= (:mission fresh) (:mission after)))
        (is (= :refused-before (get-in after [:trail 1 2])))
        (is (= fitting (:selected (click/choose view restored))))
        (is (= [:batch [[(assoc note :judgment reply) effective]]] (click/describe answer)))))
    (is (= [:fits false] (click/read-fit-reply yes)))
    (is (= [:does-not false] (click/read-fit-reply negative-fit)))
    (is (= [:could-not-say false] (click/read-fit-reply (assoc negative-fit :said :could-not-say))))))

(deftest words-work
  ;; A nonempty reason survives a save and the two subsequent moves.
  (let [reply (assoc click/fit-yes :words "The cited tension is explicit.\nThe result follows.")
        saved (click/apply view fresh fitting [:fit [[p "proposal" reply]]])
        restored (edn/read-string (pr-str saved))
        typed (click/apply view restored typing accept)
        filled (click/apply view typed fill passing)]
    (is (= saved restored))
    (is (= [[:fitted (assoc note :judgment reply) :fits #{}]] (:trail saved)))
    (is (= [typing :stop] (click/actions view restored)))
    (is (click/held-fit? view restored "initial" p "proposal"))
    (is (= [:fitted :typing :fill] (mapv first (:trail filled))))
    (is (= reply (get-in filled [:trail 0 1 :judgment])))
    (is (click/delivered filled))))

(deftest invalid-judge-and-batch
  ;; invalidJudge. The rejected reply is rendered, but never consumes the hash.
  (let [bad (assoc p :judge "author")
        reply (assoc click/fit-yes :ground false :words "No ground.")
        bad-note (assoc note :judgment reply :judge "author")
        saved (click/apply view fresh fitting [:fit [[bad "proposal" reply]
                                                    [p "proposal" click/fit-yes]]])]
    (is (= [[:rejected fitting :invalid-fit-judge [:fit bad-note :does-not]]
            [:fitted note :fits #{}]] (:trail saved)))
    (is (= [] (click/refused "initial" "hash" saved)))
    (is (= [typing :stop] (click/actions view saved)))
    (let [old (assoc fresh :trail [[:fitted bad-note :does-not]])]
      (is (= [] (click/refused "initial" "hash" old) (click/answered "initial" "hash" old)))
      (is (click/askable? view old "initial" p))
      (is (= [:fitted note :fits #{}] (peek (:trail (click/apply view old fitting fit-reply))))))))

(deftest stored-verdict-and-judgment
  ;; refused and answered. Either mismatch blocks this hash. A missing
  ;; judgment in an independent note is likewise never a positive reading.
  (doseq [entry [[:fitted (assoc note :judgment negative-fit) :fits]
                 [:fitted note :does-not]
                 [:fitted (dissoc note :judgment) :fits]]]
    (let [saved (assoc fresh :trail [entry])]
      (is (= ["name-v1"] (click/refused "initial" "hash" saved)))
      (is (= ["name-v1"] (click/answered "initial" "hash" saved)))
      (is (not (click/askable? view saved "initial" p)))
      (is (= [] (click/fits-in-hand view saved (get-in fresh [:mission :rows 0]))))
      (is (not (click/held-fit? view saved "initial" p "proposal")))
      (is (= :refused-before (get-in (click/apply view saved typing accept) [:trail 1 2]))))))

(deftest malformed-fit-replies
  ;; A malformed second reply refuses the whole batch before the first write.
  (doseq [bad [:fits :does-not :could-not-say nil
               (dissoc click/fit-yes :words)
               (assoc click/fit-yes :extra true)
               (assoc click/fit-yes :words nil)
               (assoc click/fit-yes :said :unknown)
               (assoc click/fit-yes :tension 1)
               (assoc click/fit-yes :ground nil)
               (assoc click/fit-yes :result "yes")]]
    (let [answer [:fit [[p "proposal" click/fit-yes] [alt "proposal" bad]]]]
      (is (not (click/verdict? answer)))
      (is (= {:error :invalid-verdict :saved fitted} (click/apply enlarged fitted fitting answer)))
      (is (= {:error :invalid-verdict :saved fresh} (click/click enlarged fresh answer))))))

(defn- need-row [id needs]
  (-> (get-in typed [:mission :rows 0])
      (assoc :needs needs)
      (assoc-in [:hole :id] id)))

(defn- needs-start []
  (let [aside (-> (need-row "A5" [])
                  (assoc :scope :set-aside :belief nil)
                  (assoc-in [:hole :typing] {:kind :untyped}))]
    (assoc typed :mission (assoc (:mission typed)
                                 :rows [(need-row "A1" []) aside (need-row "A9" ["A1"])]
                                 :want-of {"A1" #{0} "A5" #{2} "A9" #{0 1}}))))

(deftest order-conflict-and-untyped-a1
  ;; NeedsExample.orderConflict, untypedA1. Only filling waits.
  (let [s (needs-start)
        a9 (get-in s [:mission :rows 2])
        reversed (update-in s [:mission :rows] (comp vec reverse))
        untyped (assoc-in s [:mission :rows 0 :hole :typing] {:kind :untyped})
        waiting (assoc-in reversed [:mission :rows 0 :hole :typing] {:kind :untyped})]
    (is (= ["A1"] (click/assumed s a9)))
    (is (= [[:attempt-fill "A1"] [:attempt-fill "A9"] :stop] (click/actions view s)))
    (is (= [] (click/assumed reversed a9)))
    (is (= [[:attempt-fill "A1"] :stop] (click/actions view reversed)))
    (is (= [[:fit-row "A1"] :stop] (click/actions view untyped)))
    (is (= [[:fit-row "A9"] [:attempt-fill "A1"] :stop] (click/actions view waiting)))
    (is (= ["A1" "A1"] (click/assumed s (assoc a9 :needs ["A1" "A1"]))))))

(deftest least-credit
  ;; supports, creditRule, creditedRows and filledIdle. A cycle needs
  ;; outside support. A credited row may release another on the next pass.
  (let [filled #(assoc-in (need-row %1 [%2]) [:hole :typing :kind] :filled)
        a (filled "A" "B")
        b (filled "B" "A")
        cycle (assoc typed :mission (assoc (:mission typed) :rows [a b]
                                           :want-of {"A" #{0} "B" #{1}}))
        released (assoc-in cycle [:mission :stated] #{0})]
    (is (= #{} (:credited (fit/credit (:mission cycle)))))
    (is (= #{} (click/finish cycle)))
    (is (false? (click/delivered cycle)))
    (is (= [:stop] (click/actions view cycle)))
    (is (= ["A"] (click/assumed cycle b)))
    (is (= #{a b} (:credited (fit/credit (:mission released)))))
    (is (= #{0 1} (click/finish released)))
    (is (click/delivered released))
    (is (= {0 :stated} (click/sources released a)))
    (is (= {1 ["B"]} (click/sources released b)))
    (doseq [id ["A" "missing"]]
      (let [s (assoc-in cycle [:mission :rows] [(filled "A" id)])]
        (is (= #{} (click/finish s)))
        (is (false? (click/delivered s)))))
    (let [s (-> cycle
                (assoc-in [:mission :rows 0 :needs] ["missing"])
                (assoc-in [:mission :stated] #{0}))]
      (is (click/settled? s (get-in s [:mission :rows 0])))
      (is (= #{b} (:credited (fit/credit (:mission s)))))
      (is (= {1 ["B"]} (click/sources s b))))))

(deftest without-needs
  ;; withoutNeeds, freeCredit, assumedEmpty. The existing run-two and
  ;; run-failed-fill fixtures pin the scores and decisions independently.
  (doseq [s [fresh typed fitted]]
    (is (= #{} (click/finish s)))
    (is (false? (click/delivered s)))
    (is (= [] (click/assumed s (get-in s [:mission :rows 0])))))
  (is (= [fitting :stop] (click/actions view fresh)))
  (is (= [typing :stop] (click/actions view fitted)))
  (is (= [fill :stop] (click/actions view typed))))

(defn- reply-for [id observation assumptions]
  [:fill "proposal" (assoc observation :hole-id id) assumptions nil])

(deftest needs-example
  ;; NeedsExample.rowsAfter, savedReading, overlapOpen and overlapDone.
  ;; The failed branch stops. The pending branch starts from the original
  ;; table and records A9 first. The final pass is a direct apply.
  (let [s (needs-start)
        a1 [:attempt-fill "A1"]
        a9 [:attempt-fill "A9"]
        failed (click/apply view s a1 (reply-for "A1" mismatch []))
        retry (click/apply view failed a1 (reply-for "A1" (assoc pass :artifact-revision "repaired") []))
        blocked-answer (reply-for "A9" pass ["A1"])
        pending (click/apply view s a9 blocked-answer)
        restored (edn/read-string (pr-str pending))
        done (click/apply view restored a1 (reply-for "A1" pass []))]
    (is (= 1/10 (click/prior failed a1)))
    ;; failedMenu, matchingAnswer, wrongAssumptions and offeredAgain.
    (is (= [a1 a9 :stop] (click/actions view s)))
    (is (= [] (click/assumed failed (get-in failed [:mission :rows 2]))))
    (is (= [a1 :stop] (click/actions view failed)))
    (is (= :stop (:selected (click/choose view failed))))
    (is (= (update failed :trail conj [:rejected a9 :invalid-fill blocked-answer])
           (click/apply view failed a9 blocked-answer)))
    (is (= [a9 :stop] (click/actions view retry)))
    (is (= a9 (:selected (click/choose view retry))))
    (is (= 1/2 (click/prior retry a1)))
    (is (= [a1 [:fit-row "A9"] :stop]
           (click/actions view (assoc-in failed [:mission :rows 2 :hole :typing] {:kind :untyped}))))
    (is (= ["A1"] (click/assumed s (get-in s [:mission :rows 2]))))
    (is (= 1/2 (click/prior pending a1)))
    (is (= [:fill "proposal" (assoc pass :hole-id "A9") 1/2 9/10 ["A1"] nil]
           (peek (:trail pending))))
    (is (= :filled (get-in pending [:mission :rows 2 :hole :typing :kind])))
    (is (= 9/10 (click/prior pending a9)))
    (is (= pending restored))
    (is (= #{} (click/finish restored)))
    (is (false? (click/delivered restored)))
    (is (= [a1 :stop] (click/actions view restored)))
    (is (= a1 (:selected (click/choose view restored))))
    (is (= 9/10 (click/prior done a1)))
    (is (= #{0 1} (click/finish done)))
    (is (click/delivered done))
    (is (= [:stop] (click/actions view done)))
    (is (= {0 ["A1" "A9"] 1 ["A9"]} (click/sources done (get-in done [:mission :rows 2]))))
    (is (= 2 (count (:trail done))))))

(deftest independent-source-releases-assumption
  ;; V-LEAN-91 section 3, open item 55. A5 supplies A1's fact. A1
  ;; remains typed, and the historical assumption stays on A9's entry.
  (let [s (-> (needs-start)
              (assoc-in [:mission :rows 1] (need-row "A5" []))
              (assoc-in [:mission :want-of] {"A1" #{0} "A5" #{0} "A9" #{1}}))
        pending (click/apply view s [:attempt-fill "A9"] (reply-for "A9" pass ["A1"]))
        done (click/apply view pending [:attempt-fill "A5"] (reply-for "A5" pass []))]
    (is (= #{} (click/finish pending)))
    (is (false? (click/delivered pending)))
    (is (= #{0 1} (click/finish done)))
    (is (click/delivered done))
    (is (= :typed (get-in done [:mission :rows 0 :hole :typing :kind])))
    (is (= {0 ["A5"]} (click/sources done (get-in done [:mission :rows 0]))))
    (is (= ["A1"] (get-in done [:trail 0 5])))))

(deftest wrong-assumptions
  ;; LifecycleClick.wrongAssumptions. The list is part of the answer.
  (let [s (-> (needs-start)
              (assoc-in [:mission :rows 1] (need-row "A5" []))
              (assoc-in [:mission :rows 2 :needs] ["A5" "A1" "A5"]))
        action [:attempt-fill "A9"]
        expected ["A5" "A1" "A5"]
        answer (reply-for "A9" mismatch expected)]
    (is (= expected (click/assumed s (get-in s [:mission :rows 2]))))
    (is (= [:fill "proposal" (assoc mismatch :hole-id "A9") 1/2 1/10 expected nil]
           (peek (:trail (click/apply view s action answer)))))
    (doseq [ids [[] ["A5" "A1"] ["A5" "A1" "A5" "A7"] ["A1" "A5" "A5"]
                 ["A5" "A1" "A5" "A5"]]]
      (let [v (reply-for "A9" pass ids)]
        (is (= (update s :trail conj [:rejected action :invalid-fill v])
               (click/apply view s action v)))))
    (doseq [v [(pop answer) (assoc answer 3 nil) (assoc answer 3 '("A1"))
               (assoc answer 3 [1])]]
      (is (= {:error :invalid-verdict :saved s} (click/apply view s action v))))
    (is (= (update typed :trail conj [:rejected fill :invalid-fill (assoc passing 3 ["A1"])])
           (click/apply view typed fill (assoc passing 3 ["A1"]))))))

(defn- pattern-on [fact]
  (assoc p :square {:if #{} :however #{fact} :because #{} :then #{fact}}
         :cite {fact {:start-byte 0 :end-byte 14}}))

(deftest narrow-typing
  ;; OmissionExample.narrowTyping, contradictionRead and applyTypingWith.
  ;; The comparison finds false whether or not the judge names it.
  (let [input (first fixture/fixtures)
        s (assoc-in (click/fresh input true) [:mission :want-of "initial"] #{true false})
        pattern (pattern-on true)
        first-click (:saved (click/click view s [:fit [[pattern "proposal" click/fit-yes]]]))
        saved-note (assoc note :then #{true} :spans {:if #{} :however #{[true 0 14]} :because #{}})
        words "  The second fact is missing.\nÉchec.  "
        crumb (second (expected-typing input negative 1/10 {:kind :untyped}))
        plain (click/apply view first-click typing (assoc decline 1 pattern))
        row (get-in s [:mission :rows 0])]
    (is (= [fitting :stop] (click/actions view first-click)))
    (is (= [:adequate false] (click/typing-read :adequate #{})))
    (is (= [:inadequate false] (click/typing-read :inadequate #{})))
    (is (= [:typing crumb #{} :inadequate #{false} #{true} ""] (peek (:trail plain))))
    (doseq [[said omitted disagreement] [[:inadequate #{false} false] [:adequate #{} true]
                                         [:adequate #{false} true]]]
      (let [v [:typing pattern "proposal" "adequacy-review" said omitted words]
            result (click/apply view first-click typing v)]
        (is (= [:inadequate disagreement] (click/typing-read said #{false})))
        (is (= [[:fitted saved-note :fits #{false}] [:typing crumb omitted said #{false} #{true} words]] (:trail result)))
        (is (= (:mission s) (:mission result) (:mission plain)))
        (is (= :untyped (get-in result [:mission :rows 0 :hole :typing :kind])))
        (is (= #{true false} (get-in result [:mission :want-of "initial"])))
        (is (= 1/2 (click/typing-belief first-click "initial") (click/prior result fill)))
        (is (= 1/10 (click/typing-belief result "initial") (click/typing-belief plain "initial")))
        (is (= result (edn/read-string (pr-str result))))
        ;; omittedAgrees and sameRefusal. Only the effective judgment
        ;; affects eligibility, the menu and the decision.
        (is (= [crumb] (click/judgments (:trail result)) (click/judgments (:trail plain))))
        (is (= [] (click/fits-in-hand view result row)))
        (is (= [fitting] (click/offer view result row) (click/offer view plain row)))
        (is (= [fitting :stop] (click/actions view result) (click/actions view plain)))
        (is (= (click/choose view plain) (click/choose view result)))
        (is (= ["name-v1"] (click/refused "initial" "hash" result)))))))

(deftest narrow-history
  ;; narrowAfterAdequate, narrowAfterRefusal and noSinglePart. These
  ;; entries are a supplied history, so a later judgment can reuse a key.
  (let [row (get-in fresh [:mission :rows 0])
        entry (fn [q key]
                [:typing (second (expected-typing (first fixture/fixtures)
                                                  (expected-observation q :inadequate key)
                                                  1/10 {:kind :untyped}))
                 #{false} :inadequate #{false} #{true} "reason"])
        a (entry "One" ["name" "name-v1"])
        b (entry "Two" ["other" "other-v1"])
        first-part ["One" {:row "initial" :name "name" :hash "name-v1" :text-hash "hash"} "judge" #{true}]
        second-part ["Two" {:row "initial" :name "other" :hash "other-v1" :text-hash "hash"} "judge" #{true}]
        adequate (expected-typing (first fixture/fixtures) positive 9/10 {:kind :typed :statement "proposal"})
        read-parts (fn [trail] (click/narrow view (assoc fresh :trail trail) row))]
    (is (= [] (read-parts [a adequate])))
    (is (= [second-part] (read-parts [a adequate b])))
    (is (= [first-part second-part] (read-parts [a b])))
    (is (= [first-part second-part] (read-parts [a (assoc-in adequate [1 :before :id] "other") b])))
    (is (= [first-part] (read-parts [(assoc a 2 #{} 3 :adequate)])))
    (is (= [first-part] (read-parts [(assoc a 4 #{})])))
    (doseq [ignored [(assoc-in a [1 :before :id] "other")
                     (assoc-in a [1 :observation :evidence :artifact-revision] "old")
                     (assoc-in a [1 :observation :pattern] nil)
                     (assoc a 2 #{true}) (assoc a 4 #{true})
                     (assoc a 5 #{}) (assoc a 2 #{} 4 #{})
                     (assoc a 2 #{true} 4 #{} 5 #{true})]]
      (is (= [] (read-parts [ignored]))))
    ;; A singleton history concerns the facts at judgment time, even
    ;; if a later change enlarged the current goal.
    (let [one (click/apply view fitted typing (assoc accept 5 #{:unit}))]
      (is (= [] (click/narrow view one row)))
      (is (= [] (click/narrow view (assoc-in one [:mission :want-of "initial"] #{:unit :extra}) row))))))

(deftest singleton-mismatch
  ;; WholeClickStartingFact.Example.Conditions.singletonMismatch.
  (let [s (click/fresh (first fixture/fixtures) false)
        pattern (pattern-on true)
        before (:saved (click/click view s [:fit [[pattern "Name" click/fit-yes]]]))
        result (click/apply view before typing [:typing pattern "Name" "review" :adequate #{} ""])]
    (is (= [fitting :stop] (click/actions view before)))
    (is (= (:mission s) (:mission result)))
    (is (= [#{} :adequate #{false} #{} ""] (subvec (peek (:trail result)) 2)))
    (is (= :inadequate (get-in result [:trail 1 1 :observation :verdict])))
    (is (= ["name-v1"] (click/refused "initial" "hash" result)))
    (is (= [fitting :stop] (click/actions view result)))))

(deftest extra-cases
  ;; OmissionExample.extraCases, typingFacts and holdsAfterTyping.
  (let [pattern (pattern-on 0)
        start (assoc-in fresh [:mission :want-of "initial"] #{0 1 2})
        held (-> start (assoc-in [:mission :want-of "initial"] #{0 1})
                 (assoc-in [:mission :stated] #{1}))
        fit #(click/apply view % fitting [:fit [[pattern "proposal" click/fit-yes]]])
        answer (assoc accept 1 pattern)
        refused (click/apply view (fit start) typing (assoc answer 5 #{1}))
        accepted (click/apply view (fit held) typing answer)]
    (is (= (:mission start) (:mission refused)))
    (is (= [#{1} :adequate #{1 2} #{0} ""] (subvec (peek (:trail refused)) 2)))
    (is (= #{1 2} (click/missing start "initial" pattern)))
    (is (= #{0} (click/part-facts start "initial" pattern #{1})))
    (is (= #{1} (click/finish held) (click/finish accepted)))
    (is (= #{0} (get-in accepted [:mission :want-of "initial"])))
    (is (= :typed (get-in accepted [:mission :rows 0 :hole :typing :kind])))
    (is (= [#{} :adequate #{} #{} ""] (subvec (peek (:trail accepted)) 2)))
    (is (= 9/10 (click/typing-belief accepted "initial")))
    ;; A partial statement can cover only a held fact. Its extra fact
    ;; makes THEN outstanding, but was never in the old goal.
    (let [pattern (assoc-in pattern [:square :then] #{0 2})
          start (assoc-in held [:mission :stated] #{0})
          before (click/apply view start fitting [:fit [[pattern "proposal" click/fit-yes]]])
          result (click/apply view before typing (assoc answer 1 pattern))]
      (is (= [#{} :adequate #{1} #{0} ""] (subvec (peek (:trail result)) 2)))
      (is (= #{0} (click/finish result)))
      (is (= (:mission start) (:mission result))))))

(deftest part-given-and-covers-read
  ;; partGiven, coversRead, acceptedCovers and oneValue.
  (let [s (assoc-in fresh [:mission :want-of "initial"] #{0 1})
        pattern (assoc-in (pattern-on 0) [:square :then] #{0 1 2})
        before (click/apply view s fitting [:fit [[pattern "proposal" click/fit-yes]]])]
    (doseq [omitted [#{} #{0}] said [:adequate :inadequate]]
      (let [result (click/apply view before typing [:typing pattern "proposal" "review" said omitted ""])
            [_ crumb named stated found covered] (peek (:trail result))]
        (is (= [omitted said #{} (if (seq omitted) #{1} #{})] [named stated found covered]))
        (is (= (first (click/typing-read said omitted)) (get-in crumb [:observation :verdict])))
        (is (every? #(and (contains? #{0 1} %) (contains? #{0 1 2} %)
                          (not (contains? omitted %))) covered))
        (when (= :adequate (get-in crumb [:observation :verdict]))
          (is (= #{0 1 2} (get-in result [:mission :want-of "initial"]))))))
    (is (= #{} (click/missing fresh "initial" p)))
    (is (= #{} (click/part-facts fresh "initial" p #{})))))

(deftest invalid-omission
  ;; invalidOmission. A well-formed set outside the present goal is
  ;; checked only after the chosen key has a held and eligible fit.
  (let [words "  Not enough.\nÉchec.  "
        v (assoc accept 5 #{:unit :outside} 6 words)
        rendered [:typing cited "proposal" "author" "judge" "adequacy-review" :adequate #{:unit :outside} words]
        refused (:saved (click/click view fitted decline))
        all (:saved (click/click view fitted (assoc accept 5 #{:unit})))]
    (is (click/verdict? v))
    (is (= rendered (click/describe v)))
    (is (= (split/mentioned [:rejected typing :refused-before [:unjudged cited "author"]])
           (split/mentioned [:rejected typing :refused-before rendered])))
    (doseq [[saved action reason answer] [[fitted typing :invalid-omission rendered]
                                           [fitted fitting :wrong-action rendered]
                                           [fresh typing :no-fit-in-hand rendered]
                                           [fitted typing-alt :no-fit-in-hand rendered]
                                           [refused typing :refused-before rendered]
                                           [fitted typing :no-fit-in-hand rendered]]]
      (let [v (if (and (= reason :no-fit-in-hand) (= saved fitted) (= action typing))
                (assoc-in v [1 :joint :ground] false)
                v)
            result (click/apply view saved action v)]
        (is (= (update saved :trail conj [:rejected action reason answer]) result))
        (is (= (click/typing-belief saved "initial") (click/typing-belief result "initial")))))
    (is (= (:mission fitted) (:mission all)))
    (is (= [:typing (second (expected-typing (first fixture/fixtures) negative 1/10 {:kind :untyped}))
            #{:unit} :adequate #{} #{} ""] (peek (:trail all))))
    (is (= 1/10 (click/typing-belief all "initial")))))

(deftest changed-goal
  ;; OmissionExample.changedGoal and goalStable. An omitted fact is
  ;; tested against the current goal, even when THEN does not name it.
  (let [short (pattern-on 0)
        long (-> short (assoc :pattern ["larger" "larger-v1"])
                 (assoc-in [:square :then] #{0 1 2}))
        v (assoc view :library (mapv listing [(:pattern short) (:pattern long)]))
        s (assoc-in (click/fresh (first fixture/fixtures) 0) [:mission :want-of "initial"] #{0 1})
        moves [[fitting [:fit [[short "short" click/fit-yes]]]]
               [typing [:typing short "short" "first" :inadequate #{1} ""]]
               [fitting [:fit [[long "long" click/fit-yes]]]]
               [[:type-hole "initial" (:pattern long)] [:typing long "long" "second" :adequate #{} ""]]]
        states (reductions (fn [state [action answer]] (click/apply v state action answer)) s moves)
        [a b c d] (rest states)]
    (is (= [#{0 1} #{0 1} #{0 1} #{0 1 2}]
           (mapv #(get-in % [:mission :want-of "initial"]) [a b c d])))
    (is (= {:kind :typed :statement "long"} (get-in d [:mission :rows 0 :hole :typing])))
    (is (= [[:fitted :fits] [:typing :inadequate] [:fitted :fits] [:typing :adequate]]
           (mapv (fn [[tag _ verdict fourth]] [tag (if (= tag :typing) fourth verdict)]) (:trail d))))
    (is (= [#{1} #{}] (mapv #(get-in d [:trail % 3]) [0 2])))
    (is (= [#{1} :inadequate #{1} #{0} ""] (subvec (peek (:trail b)) 2)))
    (is (= [#{} :adequate #{} #{} ""] (subvec (peek (:trail d)) 2)))
    (doseq [[before after] (partition 2 1 states)]
      (let [[kind crumb] (peek (:trail after))]
        (when-not (and (= :typing kind) (= :adequate (get-in crumb [:observation :verdict])))
          (is (= (get-in before [:mission :want-of]) (get-in after [:mission :want-of]))))))))

(deftest assume-when
  ;; assumeWhen, V-LEAN-95 answer 6. B's own need does not enter the
  ;; test for C. Filled B can be assumed although it is not credited.
  (let [a (assoc (need-row "A" []) :belief 1/10)
        b (assoc (need-row "B" ["A"]) :belief 1/10)
        c (need-row "C" ["B"])
        chain (assoc typed :mission (assoc (:mission typed) :rows [a b c]
                                          :want-of {"A" #{0} "B" #{1} "C" #{2}}))
        filled (assoc-in chain [:mission :rows 1 :hole :typing :kind] :filled)
        strong (assoc-in chain [:mission :rows 1 :belief] 1/2)
        open (assoc-in strong [:mission :rows 2 :belief] 1/10)]
    (is (= [] (click/assumed chain c)))
    (is (= [[:attempt-fill "A"] :stop] (click/actions view chain)))
    (is (= ["B"] (click/assumed filled c)))
    (is (= [[:attempt-fill "A"] [:attempt-fill "C"] :stop] (click/actions view filled)))
    (is (= #{} (click/finish filled)))
    (is (= ["B"] (click/assumed strong c)))
    (is (= ["B"] (click/assumed open (get-in open [:mission :rows 2]))))
    (is (= [[:attempt-fill "A"] [:attempt-fill "C"] :stop] (click/actions view strong)))
    (with-redefs [click/beats (fn [& _] (throw (ex-info "Unexpected comparison" {})))]
      (is (= ["B"] (click/assumed filled c)))
      (is (= [] (click/assumed typed (get-in typed [:mission :rows 0]))))
      (is (= [fill :stop] (click/actions view typed)))
      (is (= fill (:selected (click/choose view typed)))))))

(deftest comparison
  ;; winsHalf, sameTest and comparison. The exact and tied cases are
  ;; certified comparison fixtures, since no rational tie is known.
  (doseq [[b win] [[-1 false] [0 false] [1/10 false] [1627594/10000000 false]
                   [1627595/10000000 true] [1/2 true] [9/10 true] [1 true] [2 true]]]
    (is (= win (click/wins nil b)))
    (is (= win (click/beats (assoc-in typed [:mission :rows 0 :belief] b) "initial"))))
  (is (click/beats (update-in typed [:mission :rows 0] dissoc :belief) "initial"))
  (let [s (needs-start)
        decision {:actions [{:action :attempt :g {:lo 2 :hi 3}}
                            {:action :stop :g {:lo 2 :hi 3}}]}
        exact (update decision :actions #(mapv (fn [item] (assoc item :g {:lo 2 :hi 2})) %))
        refused [:unseparated-attempt "A1"]]
    ;; The real engine also refuses a rational inside the overlapping
    ;; enclosures. This is a test input, never a scoring threshold.
    (let [close (assoc-in s [:mission :rows 0 :belief] 1627594399255109/10000000000000000)]
      (is (= {:build-error refused :saved close} (click/choose view close))))
    (with-redefs [step/run-trial (constantly exact)]
      (is (false? (click/wins nil 1/2))))
    (with-redefs [step/run-trial (constantly (assoc decision :selected #{:attempt :stop}))]
      (is (false? (click/wins nil 1/2))))
    (with-redefs [step/run-trial (constantly decision)]
      (is (= {:refusal refused} (click/beats s "A1")))
      (is (= {:refusal refused} (click/actions view s)))
      (is (= {:build-error refused :saved s} (click/choose view s)))
      (is (= {:build-error refused :saved s}
             (click/apply view s [:attempt-fill "A9"] (reply-for "A9" pass ["A1"])))))
    (with-redefs [step/run-trial (constantly {:refusal [:trial :action-masses-overlap]})]
      (is (= {:build-error refused :saved s} (click/choose view s))))))

(defn- due [saved]
  (let [mission (:mission saved)]
    (into (click/finish saved)
          (mapcat #(get-in mission [:want-of (get-in % [:hole :id])])
                  (filter #(= :in-scope (:scope %)) (:rows mission))))))

(deftest preserves-due
  ;; dueIff, preservesDue, deliveredDue and goalStable. Use distinct
  ;; row ids, as in V-LEAN-101 section 5. Exercise each action against
  ;; each answer, including rejected combinations and the delivered end.
  (let [wide (assoc-in fresh [:mission :want-of "initial"] #{:unit :extra})
        short (click/apply view wide fitting fit-reply)
        held (assoc-in short [:mission :stated] #{:extra})
        accepted (click/apply view held typing accept)
        done (click/apply view accepted fill passing)
        two {:mission (assoc example/two :rows [(assoc-in example/row [:hole :typing]
                                                         {:kind :filled :statement "checked"})
                                                example/other])
             :trail [] :splits []}
        states [fresh fitted typed wide short held accepted done two]
        actions [fitting typing writing fill :stop :done]
        answers [fit-reply none-answer accept decline (assoc accept 5 #{:unit})
                 [:supply [(draft alt)]] passing failing :nothing]]
    (doseq [s states action actions answer answers]
      (let [after (click/apply view s action answer)
            [tag crumb] (peek (:trail after))]
        (is (every? (due after) (due s)))
        (when-not (and (= :typing tag) (= :adequate (get-in crumb [:observation :verdict])))
          (is (= (get-in s [:mission :want-of]) (get-in after [:mission :want-of]))))
        (when (click/delivered after)
          (is (every? (click/finish after) (due s))))))
    (is (click/delivered done))
    (is (= #{:unit :extra} (due wide) (click/finish done)))
    (is (= #{0 1} (due two)))
    (is (= #{0} (click/finish two)))))

;; WholeClickStartingFact.Example.Conditions.list. The Lean uses Fin 3
;; here, while the seat's live reader supplies the words as facts.
(def judged-list
  {:text-hash "hash" :lister "lister" :judge "reviewer" :receipt "list receipt"
   :conditions [{:words "Name required." :place [0 14] :ticked false :fact 0}
                {:words "Proof required." :place [15 30] :ticked false :fact 1}
                {:words "[x] Date recorded." :place [31 49] :ticked true :fact 2}]})

(def list-issues
  [[:wrong-text (assoc judged-list :text-hash "other")]
   [:unnamed-lister (assoc judged-list :lister "")]
   [:unnamed-judge (assoc judged-list :judge "")]
   [:same-seat (assoc judged-list :judge "lister")]
   [:duplicate-fact (assoc-in judged-list [:conditions 2 :fact] 0)]
   [:no-open-condition (update judged-list :conditions #(mapv (fn [q] (assoc q :ticked true)) %))]])

(deftest usable-and-read-list
  ;; JudgedList.enough, readList and resumeOpen.
  (let [input (first fixture/fixtures)
        s (:saved (click/resume input nil nil judged-list))]
    (is (nil? (click/list-issue judged-list "hash")))
    (is (= #{0 1} (click/goals judged-list)))
    (is (= {"initial" #{0 1}} (get-in s [:mission :want-of])))
    (is (= #{} (click/finish s)))
    (is (not (click/delivered s)))
    (is (= [[:conditions judged-list]] (:trail s)))
    (is (= s (edn/read-string (pr-str s))))
    (is (= s (:saved (click/resume input :unused nil judged-list))))
    (is (= typed (:saved (click/resume input nil typed judged-list))))
    (is (= typed (:saved (click/resume input nil typed {:malformed true}))))
    (is (= {:refusal [:missing-fact (:id input)]} (click/resume input nil nil nil)))
    ;; Judgments of words and spans belong to the seats.
    (is (nil? (click/list-issue (-> judged-list (assoc :receipt "")
                                   (assoc-in [:conditions 0 :words] "")
                                   (assoc-in [:conditions 0 :place] [999 1])
                                   (assoc-in [:conditions 1 :place] [999 1])) "hash")))))

(deftest single-list-and-empty-list
  (let [input (first fixture/fixtures)
        one (assoc-in judged-list [:conditions 1 :ticked] true)
        none (assoc-in one [:conditions 0 :ticked] true)
        saved (:saved (click/resume input nil nil one))]
    (is (nil? (click/list-issue one "hash")))
    (is (= #{"initial"} (set (keys (get-in saved [:mission :want-of])))))
    (is (= #{0} (get-in saved [:mission :want-of "initial"])))
    (is (= [[:conditions one]] (:trail saved)))
    (is (= :no-open-condition (click/list-issue none "hash")))
    (is (= fresh (:saved (click/resume input :unit nil none))))))

(deftest issue-order
  ;; Each issue alone and the pairs in JudgedList.issue. A duplicate
  ;; between an open condition and a tick is still a duplicate.
  (let [input (first fixture/fixtures)]
    (doseq [[reason judged] list-issues]
      (is (= reason (click/list-issue judged "hash")))
      (is (= fresh (:saved (click/resume input :unit nil judged)))))
    (doseq [[reason judged] [[:wrong-text (assoc judged-list :text-hash "other" :lister "")]
                             [:unnamed-lister (assoc judged-list :lister "" :judge "")]
                             [:unnamed-judge (assoc judged-list :judge "" :conditions [])]
                             [:same-seat (assoc judged-list :judge "lister" :conditions [])]
                             [:duplicate-fact (-> judged-list (assoc-in [:conditions 2 :fact] 0)
                                                  (assoc-in [:conditions 1 :ticked] true))]
                             [:no-open-condition (assoc judged-list :conditions [])]]]
      (is (= reason (click/list-issue judged "hash"))))
    (doseq [bad [false {} (dissoc judged-list :receipt) (assoc judged-list :extra true)
                 (assoc judged-list :conditions nil)
                 (update-in judged-list [:conditions 0] dissoc :fact)
                 (assoc-in judged-list [:conditions 1 :ticked] 1)
                 (assoc-in judged-list [:conditions 0 :place] [0])]]
      (is (= :invalid-conditions (click/list-issue bad "hash")))
      (is (= {:refusal :invalid-conditions} (click/resume input :unit nil bad))))))

(deftest readers
  ;; WholeClickStartingFact.readers. The narrow reader is outside
  ;; this packet. Compare the other five and the fit readers directly.
  (let [condition [:conditions judged-list]
        row (get-in fresh [:mission :rows 0])
        refused (:saved (click/click view fitted decline))
        requested (:saved (click/click view fresh none-answer))
        accepted (:saved (click/click view fitted accept))]
    (is (= [] (split/mentioned condition)))
    (doseq [s [fresh fitted refused requested accepted]]
      (let [t (update s :trail #(into [condition] %))]
        (is (= (click/judgments (:trail s)) (click/judgments (:trail t))))
        (is (= (click/typing-belief s "initial") (click/typing-belief t "initial")))
        (is (= (click/refused "initial" "hash" s) (click/refused "initial" "hash" t)))
        (is (= (click/needs-write? "initial" "hash" (:trail s))
               (click/needs-write? "initial" "hash" (:trail t))))
        (is (= (mapcat split/mentioned (:trail s)) (mapcat split/mentioned (:trail t))))
        (is (= (split/used {:saved s}) (split/used {:saved t})))
        (is (= (click/answered "initial" "hash" s) (click/answered "initial" "hash" t)))
        (is (= (click/askable? view s "initial" p) (click/askable? view t "initial" p)))
        (is (= (click/fits-in-hand view s row) (click/fits-in-hand view t row)))
        (is (= (click/held-fit? view s "initial" p "proposal")
               (click/held-fit? view t "initial" p "proposal")))
        (is (= (click/actions view s) (click/actions view t)))))))

(deftest return-readers
  ;; returnJudgments through returnHeld, returnPrefix and returnMentioned.
  ;; returnParent and returnNarrow: preserve the leading conditions and
  ;; the complete typing entries. Neither has a separate reader here.
  (let [reason [["initial" [:not-better]]]
        listed (:saved (click/resume (first fixture/fixtures) nil nil judged-list))
        declined (click/apply view fitted typing decline)
        requested (click/apply view fresh fitting none-answer)
        failed (click/apply view typed fill failing)]
    (doseq [s [listed fitted declined requested failed] held-result [false true]]
      (let [saved (click/append-return s reason held-result)
            entry [:returned reason held-result]
            row (get-in s [:mission :rows 0])]
        (is (= (conj (:trail s) entry) (:trail saved)))
        (is (= saved (edn/read-string (pr-str saved))))
        (is (= (:mission s) (:mission saved)))
        (is (= [] (split/mentioned entry)))
        (is (= (split/used {:saved s}) (split/used {:saved saved})))
        (is (= (click/judgments (:trail s)) (click/judgments (:trail saved))))
        (is (= (click/typing-belief s "initial") (click/typing-belief saved "initial")))
        (is (= (click/refused "initial" "hash" s) (click/refused "initial" "hash" saved)))
        (is (= (click/needs-write? "initial" "hash" (:trail s))
               (click/needs-write? "initial" "hash" (:trail saved))))
        (is (= (click/fits-in-hand view s row) (click/fits-in-hand view saved row)))
        (is (= (click/offer view s row) (click/offer view saved row)))
        (is (= (click/actions view s) (click/actions view saved)))
        (is (= (click/held-fit? view s "initial" p "proposal")
               (click/held-fit? view saved "initial" p "proposal")))))))

(def report
  [:not-done {:row "initial" :statement "proposal" :worker "worker"
              :reason "The checker could not start." :receipt "worker receipt" :assumptions []}])

(deftest not-done-carrier
  (is (click/verdict? report))
  (is (= report (click/describe report)))
  (is (click/verdict? (assoc-in report [1 :reason] "")))
  (doseq [bad (concat [[:not-done] (conj report :extra) (assoc report 1 nil)
                       (assoc-in report [1 :text-hash] "hash") (assoc-in report [1 :extra] "x") (assoc-in report [1 :assumptions] '())
                       (assoc-in report [1 :assumptions] [0])]
                      (for [k (keys (second report))] (update report 1 dissoc k))
                      (for [k (keys (second report))] (assoc-in report [1 k] 0)))]
    (is (not (click/verdict? bad)))
    (is (= {:error :invalid-verdict :saved typed} (click/apply view typed fill bad)))))

(deftest wrote-not-done
  ;; wroteNotDone, sameFailure, unanswered. Two distinct reports count twice.
  (let [after (click/apply view typed fill report)
        entry [:not-done (assoc (second report) :prior 1/2 :posterior 1/10 :text-hash "hash")]
        second-report (assoc-in report [1 :receipt] "second receipt")
        twice (click/apply view after fill second-report)]
    (is (= (assoc-in typed [:mission :rows 0 :belief] 1/10) (assoc after :trail [])))
    (is (= [entry] (:trail after)))
    (is (= (:mission (click/apply view typed fill failing)) (:mission after)))
    (is (= 1/82 (click/prior twice fill)))
    (is (= [entry [:not-done (assoc (second second-report) :prior 1/10 :posterior 1/82 :text-hash "hash")]]
           (click/worker-history twice (get-in twice [:mission :rows 0]))))
    (is (= [:rejected fill :wrong-action :nothing]
           (peek (:trail (click/apply view typed fill :nothing)))))
    (is (= typed (click/apply view typed :done report)))
    (is (= after (click/apply view (update-in typed [:mission :rows 0] dissoc :belief) fill report)))
    (is (= "" (get-in (click/apply view typed fill (assoc-in report [1 :reason] ""))
                      [:trail 0 1 :reason])))))

(deftest rejected-attempt-does-not-reserve-a-key
  ;; seenFill and seenReport ignore rejected entries, including bad assumptions.
  (doseq [[reply path reason] [[passing [3] :reused-revision]
                               [report [1 :assumptions] :reused-receipt]]]
    (let [wrong (assoc-in reply path ["missing"])
          rejected (click/apply view typed fill wrong)
          corrected (click/apply view rejected fill reply)
          repeated (click/apply view corrected fill reply)]
      (is (= [[:rejected fill :invalid-fill wrong]] (:trail rejected)))
      (is (= [:rejected (first reply)] (mapv first (:trail corrected))))
      (is (= (conj (:trail corrected) [:rejected fill reason reply]) (:trail repeated)))
      (is (= (:mission corrected) (:mission repeated)))
      (is (= (:splits corrected) (:splits repeated))))))

(deftest repeat-precedence
  ;; apply checks the named row, then the whole trail, before validity.
  (let [failed (click/apply view typed fill failing)
        reported (click/apply view typed fill report)
        changed (-> report (assoc-in [1 :statement] "other") (assoc-in [1 :reason] "different"))
        invalid (assoc passing 3 ["missing"])]
    (doseq [[saved reply reason] [[failed invalid :reused-revision]
                                  [reported changed :reused-receipt]
                                  [reported (assoc-in report [1 :assumptions] ["missing"]) :reused-receipt]]]
      (is (= (update saved :trail conj [:rejected fill reason reply])
             (click/apply view saved fill reply)))
      (let [wrong [:attempt-fill "other"]]
        (is (= (update saved :trail conj [:rejected wrong :wrong-row reply])
               (click/apply view saved wrong reply)))))))

(deftest distinct-attempt-keys
  ;; seenFill and seenReport distinguish rows. A report also distinguishes workers.
  (let [other (assoc-in (get-in typed [:mission :rows 0]) [:hole :id] "other")
        two (-> typed (update-in [:mission :rows] conj other)
                (assoc-in [:mission :want-of "other"] #{:other}))
        action [:attempt-fill "other"]]
    (doseq [[first-reply other-reply] [[failing (assoc-in failing [2 :hole-id] "other")]
                                       [report (assoc-in report [1 :row] "other")]]]
      (let [first-result (click/apply view two fill first-reply)
            second-result (click/apply view first-result action other-reply)]
        (is (= [(first first-reply) (first other-reply)] (mapv first (:trail second-result))))
        (is (= 1/10 (click/prior second-result action)))))
    (let [first-result (click/apply view typed fill report)]
      (doseq [distinct-report [(assoc-in report [1 :worker] "other")
                               (assoc-in report [1 :receipt] "other")]]
        (let [second-result (click/apply view first-result fill distinct-report)]
          (is (= [:not-done :not-done] (mapv first (:trail second-result))))
          (is (= 1/82 (click/prior second-result fill))))))))

(deftest rejected-not-done
  ;; rejectedNotDone. A direct fill still accepts a typed, already settled row.
  (let [settled (assoc-in typed [:mission :stated] #{:unit})
        waiting (assoc-in typed [:mission :rows 0 :needs] ["missing"])]
    (is (click/settled? settled (get-in settled [:mission :rows 0])))
    (is (= :fill (first (peek (:trail (click/apply view settled fill passing))))))
    (doseq [[saved action reply reason]
            [[typed [:attempt-fill "missing"] (assoc-in report [1 :row] "missing") :wrong-row]
             [typed fill (assoc-in report [1 :row] "other") :wrong-row]
             [typed fill (assoc-in report [1 :statement] "other") :invalid-fill]
             [fresh fill report :invalid-fill]
             [waiting fill report :invalid-fill]
             [settled fill report :invalid-fill]
             [typed fill (assoc-in report [1 :assumptions] ["A1"]) :invalid-fill]
             [typed fitting report :wrong-action] [typed typing report :wrong-action]
             [typed writing report :wrong-action] [typed :stop report :wrong-action]]]
      (is (= (update saved :trail conj [:rejected action reason reply])
             (click/apply view saved action reply))))))

(deftest report-assumptions
  (let [ids ["A1" "A2" "A1"]
        saved (-> (needs-start)
                  (assoc-in [:mission :rows 1] (need-row "A2" []))
                  (assoc-in [:mission :rows 2 :needs] ids)
                  (assoc-in [:mission :want-of "A2"] #{2}))
        action [:attempt-fill "A9"]
        reply (assoc-in report [1 :row] "A9")
        correct (assoc-in reply [1 :assumptions] ids)
        after (click/apply view saved action correct)]
    (is (= [[:not-done (assoc (second correct) :prior 1/2 :posterior 1/10 :text-hash "hash")]] (:trail after)))
    (is (= (click/finish saved) (click/finish after)))
    (doseq [wrong [["A1" "A2"] ["A2" "A1" "A1"] []]]
      (let [answer (assoc-in reply [1 :assumptions] wrong)]
        (is (= (update saved :trail conj [:rejected action :invalid-fill answer])
               (click/apply view saved action answer)))))
    (with-redefs [click/beats (constantly {:refusal [:unseparated-attempt "A1"]})]
      (is (= {:build-error [:unseparated-attempt "A1"] :saved saved}
             (click/apply view saved action correct))))))

(deftest worker-history
  ;; workerHistory and historyWithoutReports. Only the effective adequate
  ;; typing cuts the history, even when the words did not change.
  (let [row (get-in typed [:mission :rows 0])
        accepted (click/apply view (click/apply view fresh fitting fit-reply) typing accept)
        cutoff (peek (:trail accepted))
        refused (peek (:trail (click/apply view (click/apply view fresh fitting fit-reply) typing decline)))
        omitted (peek (:trail (click/apply view (click/apply view fresh fitting fit-reply)
                                          typing (assoc accept 5 #{:unit}))))
        entry (peek (:trail (click/apply view typed fill report)))
        failed (peek (:trail (click/apply view typed fill failing)))
        trail [entry failed cutoff entry refused
               (assoc-in entry [1 :row] "other") (assoc-in entry [1 :statement] "other")
               (assoc-in failed [2 :hole-id] "other") (assoc failed 1 "other")
               [:rejected fill :invalid-fill report] [:fill "proposal" pass 1/2 9/10 [] nil]
               (assoc-in cutoff [1 :before :id] "other") omitted failed [:returned [] false]]
        saved (assoc typed :trail trail)]
    (is (= :inadequate (get-in omitted [1 :observation :verdict])))
    (is (= :adequate (nth omitted 3)))
    (is (= [entry failed] (click/worker-history saved row)))
    (is (= [] (click/worker-history saved (get-in fresh [:mission :rows 0]))))
    (is (= [] (click/worker-history saved (assoc-in row [:hole :typing :kind] :filled))))
    (is (= [failed] (click/worker-history (update saved :trail #(filterv (fn [e] (not= :not-done (first e))) %)) row)))
    (is (= [] (click/worker-history (update saved :trail conj cutoff) row)))))

(deftest not-done-offers
  ;; notDoneFacts and notDoneOffers. Another row's fit offer stays intact.
  (let [other (assoc-in (need-row "other" []) [:hole :typing] {:kind :untyped})
        saved (-> typed (update-in [:mission :rows] conj other)
                  (assoc-in [:mission :want-of "other"] #{:other}))
        after (click/apply view saved fill report)]
    (is (= (click/finish saved) (click/finish after)))
    (is (= (click/delivered saved) (click/delivered after)))
    (is (= (get-in saved [:mission :want-of]) (get-in after [:mission :want-of])))
    (is (= other (get-in after [:mission :rows 1])))
    (is (= (click/offer view saved other) (click/offer view after other) [[:fit-row "other"]]))))

(def revised-input
  (assoc (first fixture/fixtures) :text {:source {:path "a" :sha256 "hash-2"}
                                         :content-sha256 "hash-2" :receipt "receipt-2"}))

(deftest seen-on-resume-and-after-answer
  ;; seenOnResume and seenAfterAnswer preserve both keys across a changed text.
  (let [failed (click/apply view typed fill failing)
        reported (click/apply view failed fill report)
        after (click/append-return reported [["initial" [:not-better]]] true)
        reset (click/answer after 2 "Ready" "operator" true)
        resumed (:saved (click/resume revised-input nil reset))]
    (is (= 1/2 (click/prior reset fill)))
    (doseq [saved [after reset resumed]]
      (is (click/seen-fill? saved "initial" "proposal" "commit"))
      (is (click/seen-report? saved "initial" "worker" "worker receipt"))
      (is (= [:rejected fill :reused-revision passing]
             (peek (:trail (click/apply view saved fill passing)))))
      (is (= [:rejected fill :reused-receipt report]
             (peek (:trail (click/apply view saved fill report))))))))

(deftest report-reading
  ;; wroteNotDone. A typed row retains its own reading on resumption.
  (let [new-view (assoc view :text-hash "hash-2")
        resumed (:saved (click/resume revised-input nil typed))
        saved (click/apply new-view resumed fill report)
        changed (assoc-in saved [:mission :rows 0 :hole :place :reading] (:text revised-input))
        old-entry (peek (:trail saved))]
    (is (= "hash" (get-in old-entry [1 :text-hash])))
    (is (= old-entry (peek (:trail (click/refresh revised-input changed)))))
    (is (= [:rejected fill :reused-receipt report]
           (peek (:trail (click/apply new-view changed fill report)))))
    (let [new-report (assoc-in report [1 :receipt] "new receipt")]
      (is (= "hash-2" (get-in (click/apply new-view changed fill new-report) [:trail 1 1 :text-hash]))))
    (is (= (split/mentioned old-entry) (split/mentioned (update old-entry 1 dissoc :text-hash))))))

(deftest reanchor-fields
  ;; reanchorMoved, reanchorHash, reanchorSame, reanchorTyped, reanchorChanged and reanchorFields.
  (let [row (-> (get-in fresh [:mission :rows 0])
                (assoc :scope :set-aside :needs ["A1"] :belief 1/10)
                (assoc-in [:hole :place :span] [3 9])
                (assoc-in [:hole :resolver] {:kind :operator}))
        new-place {:reading (:text revised-input) :span [0 0]}
        same-hash (assoc revised-input :text {:source {:path "b" :sha256 "hash"}
                                             :content-sha256 "hash" :receipt "other"})]
    (is (= (assoc-in row [:hole :place :reading] (:text same-hash))
           (click/reanchor same-hash row)))
    (is (= row (click/reanchor (assoc-in same-hash [:text :source :path] "a") row)))
    (is (= (assoc-in row [:hole :place] new-place) (click/reanchor revised-input row)))
    (let [changed (assoc-in revised-input [:text :source :path] "b")]
      (is (= (assoc-in row [:hole :place] {:reading (:text changed) :span [0 0]})
             (click/reanchor changed row))))
    (doseq [kind [:typed :filled]]
      (let [kept (assoc-in row [:hole :typing] {:kind kind :statement "old"})]
        (is (= kept (click/reanchor revised-input kept) (click/reanchor same-hash kept)))))
    ;; Cited at dc6ad3e244 compares hashes even when the receipt differs.
    (let [receipt (assoc-in (first fixture/fixtures) [:text :receipt] "new receipt")
          saved (click/refresh receipt fresh)
          other (assoc p :reading (:text receipt))
          fitted (click/apply view saved fitting [:fit [[other "proposal" click/fit-yes]]])]
      (is (= fresh saved))
      (is (= [:fitted (click/note other "proposal" click/fit-yes) :fits #{}] (peek (:trail fitted))))
      (is (= ["name-v1"] (click/answered "initial" "hash" fitted)))
      (is (= [(:pattern other)] (click/fits-in-hand view fitted (get-in saved [:mission :rows 0]))))
      (is (= :typing (get-in (click/apply view fitted typing (assoc accept 1 other)) [:trail 1 0]))))))

(deftest moved-positive-fit
  ;; WholeClick.Example.Changed.MovedFit.resumed, canType and worked.
  (let [moved (-> (first fixture/fixtures)
                  (assoc-in [:text :source :path] "elsewhere")
                  (assoc-in [:text :receipt] "new"))
        saved (:saved (click/resume moved nil fitted))
        row (get-in saved [:mission :rows 0])
        new-p (assoc p :reading (:text moved))
        typed-now (click/apply view saved typing accept)
        done (click/apply view typed-now fill passing)]
    (is (= (:trail fitted) (:trail saved)))
    (is (= (:reading p) (get-in saved [:trail 0 1 :reading])))
    (is (= (:text moved) (get-in row [:hole :place :reading])))
    (is (= ["name-v1"] (click/answered "initial" "hash" saved)))
    (is (= [] (click/refused "initial" "hash" saved)))
    (is (= [(:pattern p)] (click/fits-in-hand view saved row)))
    (is (= [typing :stop] (click/actions view saved)))
    (is (click/held-fit? view saved "initial" p "proposal"))
    (is (= row (click/eligible-row view saved p "proposal")
           (click/eligible-row view saved new-p "proposal")))
    (is (not (click/held-fit? view saved "initial" new-p "proposal")))
    (is (= :no-fit-in-hand
           (get-in (click/apply view saved typing (assoc accept 1 new-p)) [:trail 1 2])))
    (is (= [:fitted :typing :fill] (mapv first (:trail done))))
    (is (= 9/10 (get-in done [:mission :rows 0 :belief])))
    (is (click/delivered done))))

(deftest old-fit-excluded
  ;; LifecycleClick.oldFitExcluded and LifecycleFirstFit.Cited.
  (let [changed (-> (first fixture/fixtures)
                    (assoc-in [:text :source :sha256] "hash-2")
                    (assoc-in [:text :content-sha256] "hash-2"))
        saved (:saved (click/resume changed nil fitted))
        revised (assoc view :text "Name required!" :text-hash "hash-2")
        row (get-in saved [:mission :rows 0])
        held (fit/facts (:mission saved))
        cited (assoc p :verdict :fits)]
    (is (= #{:reading} (fit/cited-conditions (:mission saved) held (:text revised) row cited)))
    (is (empty? (click/fits-in-hand revised saved row)))
    (is (nil? (click/eligible-row revised saved p "proposal")))
    (is (= #{:row-id} (fit/cited-conditions (:mission saved) held (:text revised) row
                                           (assoc cited :reading (:text changed) :row-id "other"))))))

(deftest refresh-fields
  ;; refreshSame and refreshIdem. Use two different hashes so that
  ;; checking just the first row would miss the stale second one.
  (let [old (assoc-in (need-row "old" ["A1"]) [:hole :typing] {:kind :untyped})
        current (assoc-in old [:hole :place :reading] (:text revised-input))
        current (assoc-in current [:hole :id] "current")
        saved (-> fitted (assoc-in [:mission :rows] [current old])
                  (assoc-in [:mission :want-of] {"current" #{0} "old" #{1}}))
        expected (assoc-in saved [:mission :rows 1 :hole :place] {:reading (:text revised-input) :span [0 0]})
        refreshed (click/refresh revised-input saved)
        mixed (assoc-in saved [:mission :rows] [(need-row "old" []) current])]
    (is (= expected refreshed))
    (is (= refreshed (click/refresh revised-input refreshed)))
    (is (= mixed (click/refresh revised-input mixed)))
    (is (= {:saved expected} (click/resume revised-input nil saved {:malformed true})))
    (is (= {:saved expected} (click/resume revised-input :other saved judged-list)))
    (is (= (:trail saved) (:trail refreshed)))))

(deftest refresh-facts
  ;; refreshCredit, refreshFacts, refreshSettled, refreshDelivered, refreshMet,
  ;; refreshAssumed, refreshPrior and refreshAttempts.
  (let [filled (assoc-in (need-row "A" []) [:hole :typing :kind] :filled)
        typed (assoc (need-row "B" ["A"]) :belief 9/10)
        stale (assoc-in (need-row "C" ["A" "B" "B"]) [:hole :typing] {:kind :untyped})
        saved (-> fitted (assoc-in [:mission :rows] [filled typed stale])
                  (assoc-in [:mission :want-of] {"A" #{0} "B" #{1} "C" #{2}})
                  (assoc-in [:mission :stated] #{3}))
        result (click/refresh revised-input saved)
        rows #(get-in % [:mission :rows])
        attempts #(filterv (fn [action] (and (vector? action) (= :attempt-fill (first action))))
                           (click/actions view %))]
    (is (= [filled typed (click/reanchor revised-input stale)] (rows result)))
    (is (= #{0 3} (click/finish saved) (click/finish result)))
    (is (= false (click/delivered saved) (click/delivered result)))
    (is (= #{"A"} (:met (fit/credit (:mission saved))) (:met (fit/credit (:mission result)))))
    (is (= [[:attempt-fill "B"]] (attempts saved) (attempts result)))
    (is (= ["B" "B"] (click/assumed result (last (rows result)))))
    (doseq [[before after] (map vector (rows saved) (rows result))]
      (let [action [:attempt-fill (get-in before [:hole :id])]]
        (is (= (click/settled? saved before) (click/settled? result after)))
        (is (= (click/assumed saved before) (click/assumed result after)))
        (is (= (click/prior saved action) (click/prior result action)))))))

(deftest reset-refusal-and-question
  ;; resetRefusal, resetQuestion and oldFitExcluded. Revisit the old hash
  ;; as well. A refreshed row does not discard any answer.
  (let [new-view (assoc view :text-hash "hash-2")
        new-p (assoc p :reading (:text revised-input))
        ask [:fit [[new-p "proposal" click/fit-yes]]]
        answer (assoc accept 1 new-p)
        rejected (click/apply view fresh fitting [:fit [[p "proposal" negative-fit]]])
        none (click/apply view fresh fitting none-answer)
        inadequate (click/apply view fitted typing decline)]
    (doseq [old [rejected none inadequate fitted]]
      (let [revised (:saved (click/resume revised-input :different old))
            fitted-new (click/apply new-view revised fitting ask)
            typed-new (click/apply new-view fitted-new typing answer)]
        (is (= [] (click/answered "initial" "hash-2" revised)))
        (is (click/askable? new-view revised "initial" new-p))
        (is (= [fitting :stop] (click/actions new-view revised)))
        (is (= :no-fit-in-hand (get-in (peek (:trail (click/apply new-view revised typing accept))) [2])))
        (is (= [typing :stop] (click/actions new-view fitted-new)))
        (is (= :typed (get-in typed-new [:mission :rows 0 :hole :typing :kind])))
        (is (= old (click/refresh (first fixture/fixtures) revised)))))
    (is (= [writing :stop] (click/actions view none)))
    (is (= [typing :stop] (click/actions view fitted)))
    (doseq [old [rejected inadequate]]
      (is (= ["name-v1"] (click/refused "initial" "hash" old)))
      (is (not (click/askable? view old "initial" p))))))

(deftest prior-refusal
  ;; priorRefusal, refusedOnNewText and returnsToText.
  (let [x (first fixture/fixtures)
        old (click/apply view fitted typing decline)
        same (:saved (click/resume x nil old))
        resumed (:saved (click/resume revised-input nil old))
        new-view (assoc view :text-hash "hash-2")
        new-p (assoc p :reading (:text revised-input))
        saved-fit (click/apply new-view resumed fitting [:fit [[new-p "proposal" click/fit-yes]]])
        refused (click/apply new-view saved-fit typing (assoc decline 1 new-p))
        accepted (click/apply new-view saved-fit typing (assoc accept 1 new-p))
        ;; A supplied untyped save can have an adequate entry on an earlier text.
        untyped (assoc accepted :mission (:mission resumed))
        back (:saved (click/resume x nil untyped))
        again (:saved (click/resume revised-input nil back))
        old-yes (click/apply view fitted typing accept)
        old-open (assoc old-yes :mission (:mission fresh))]
    (is (= 1/10 (click/typing-belief old "initial") (click/typing-belief same "initial")))
    (is (= 1/2 (click/typing-belief resumed "initial") (click/prior resumed typing)))
    (is (= (:trail old) (:trail resumed)))
    (is (= 1/10 (click/typing-belief refused "initial")))
    (is (= 9/10 (click/typing-belief accepted "initial")))
    (is (= 1/10 (click/typing-belief back "initial")))
    (is (= 9/10 (click/typing-belief again "initial")))
    (is (= 9/10 (click/typing-belief (:saved (click/resume revised-input nil old-yes)) "initial")))
    (is (= 1/2 (click/typing-belief (:saved (click/resume revised-input nil old-open)) "initial")))
    (let [two-x (assoc back :trail [(peek (:trail old)) (peek (:trail old-yes))
                                   (peek (:trail refused))])]
      (is (= 9/10 (click/typing-belief two-x "initial"))))))

(deftest typing-order
  ;; typingOrder. An id may occur on more than one current hash.
  (let [old (click/apply view fitted typing decline)
        row (get-in old [:mission :rows 0])
        new-row (click/reanchor revised-input row)
        newer (expected-typing revised-input (assoc-in positive [:evidence :artifact-revision] "hash-2")
                               9/10 {:kind :typed :statement "proposal"})
        other (-> (expected-typing revised-input (assoc-in negative [:evidence :artifact-revision] "hash-2")
                                   1/10 {:kind :untyped})
                  (assoc-in [1 :before :id] "other")
                  (assoc-in [1 :after :id] "other")
                  (assoc-in [1 :observation :evidence :hole-id] "other"))
        other-row (assoc-in new-row [:hole :id] "other")
        saved (update old :trail conj newer other)]
    (doseq [rows [[row new-row other-row] [new-row other-row row] [other-row row new-row]]]
      (let [s (assoc-in saved [:mission :rows] rows)]
        (is (= 9/10 (click/typing-belief s "initial")))
        (is (= 1/10 (click/typing-belief s "other")))))
    (is (= 1/10 (click/typing-belief (assoc-in saved [:mission :rows] [row other-row]) "initial")))
    (is (= 1/2 (click/typing-belief (assoc-in saved [:mission :rows] [other-row]) "initial")))
    (is (= 1/2 (click/typing-belief saved "missing")))
    (is (= 1/2 (click/typing-belief (assoc-in saved [:mission :rows] []) "initial")))))

(deftest one-reading
  ;; oneReading. Compare with the row-only lookup when every typing
  ;; for the id belongs to a current reading.
  (let [old (click/apply view fitted typing decline)
        accepted (click/apply view fitted typing accept)
        passed (click/apply view accepted fill passing)
        declined (click/apply view fitted typing (assoc accept 5 #{:unit}))
        failed (click/apply view accepted fill failing)
        reported (click/apply view accepted fill report)
        refused (click/apply view old typing accept)
        extra (-> reported (update :trail conj [:conditions judged-list])
                  (click/append-return [["initial" [:not-better]]] true))]
    (doseq [s [fresh fitted old accepted passed declined failed reported refused extra]]
      (let [judgments (filter #(= "initial" (get-in % [:before :id])) (click/judgments (:trail s)))
            hash (get-in s [:mission :rows 0 :hole :place :reading :content-sha256])]
        (is (every? #(= hash (get-in % [:observation :evidence :artifact-revision])) judgments))
        (is (= (or (:posterior-adequate (last judgments)) 1/2)
               (click/typing-belief s "initial")))))
    (is (= 9/10 (click/typing-belief extra "initial")))
    (is (= 1/10 (click/typing-belief refused "initial")))))


(deftest answer-to-operator
  ;; Answer.operatorAnswer. The words belong to the row even though
  ;; an operator handoff never contributes a restored belief.
  (let [operator (assoc-in fresh [:mission :rows 0 :hole :resolver] {:kind :operator})
        returned (click/append-return operator [["initial" [:operator]]] false)
        no (click/answer returned 0 "Still blocked" "receipt" false)
        different (click/answer no 0 "Not yet" "receipt" false)
        another (click/answer different 0 "Still blocked" "other" false)
        yes (click/answer another 0 "Ready" "receipt" true)
        msg [:operator-answer 0 "Ready" "receipt" true []]
        row (get-in yes [:mission :rows 0])]
    (is (= (update returned :trail conj [:operator-answer 0 "Still blocked" "receipt" false []]) no))
    (is (= no (click/answer no 0 "Still blocked" "receipt" false)))
    (is (= (conj (:trail no) [:operator-answer 0 "Not yet" "receipt" false []]) (:trail different)))
    (is (= (conj (:trail different) [:operator-answer 0 "Still blocked" "other" false []]) (:trail another)))
    (is (= another (click/answer another 0 "Still blocked" "receipt" false)))
    (is (= (:mission returned) (:mission another)))
    (is (= (:mission fresh) (:mission yes)))
    (is (= (conj (:trail another) msg) (:trail yes)))
    (is (= [msg] (click/worker-history yes row)))
    (is (= [] (click/worker-history no (get-in no [:mission :rows 0]))))
    (is (= yes (click/answer yes 0 "Again" "other" true) (click/answer yes 0 "" "" false)))
    (is (= yes (click/answer yes 4 "Again" "other" true)))
    (is (= returned (click/answer returned 1 "" "" true) (click/answer returned -1 "" "" true)))
    (is (= [:operator-answer 0 "" "" true []] (peek (:trail (click/answer returned 0 "" "" true)))))
    (is (= yes (edn/read-string (pr-str yes))))))

(deftest failure-spells
  ;; beforeFailures and closesFailures. A report and a mismatch can
  ;; both start a spell. Passing and restoration are local to a row.
  (let [failed (:saved (click/click view typed failing))
        reported (click/apply view failed fill report)
        a (peek (:trail failed))
        b (peek (:trail reported))
        restored [:operator-answer 0 "Ready" "receipt" true ["initial"]]
        other (assoc restored 5 ["other"])
        passed (peek (:trail (click/apply view typed fill passing)))]
    (is (= 1/2 (click/before-failures "initial" [a b])))
    (is (= 1/10 (click/before-failures "initial" [b])))
    (is (= 1/2 (click/before-failures "initial" [a other b])
           (click/before-failures "initial" [a (assoc restored 5 []) b])
           (click/before-failures "initial" [a (assoc-in passed [2 :hole-id] "other") b])))
    (is (= 1/10 (click/before-failures "initial" [a restored b])
           (click/before-failures "initial" [a passed b])))
    (is (nil? (click/before-failures "initial" [a restored])))
    (is (nil? (click/before-failures "initial" [a passed])))
    (is (nil? (click/before-failures "other" [a b])))
    (is (= 0 (click/before-failures "initial" [(assoc a 3 0) b])))))

(deftest restore-rows
  ;; resetRow and restoredIds. The table order differs from the reasons.
  ;; The names can also occur in several reason pairs.
  (let [low (fn [id] (assoc (need-row id []) :belief 1/10))
        rows [(low "B") (low "A") (low "C") (low "D") (low "E") (low "F") (low "G")]
        rows (-> rows
                 (assoc-in [2 :hole :typing :kind] :filled)
                 (assoc-in [3 :belief] 1/2)
                 (assoc-in [4 :hole :resolver] {:kind :operator})
                 (assoc-in [6 :hole :resolver] {:kind :operator}))
        failures (mapv (fn [id] [:fill "proposal" (assoc mismatch :hole-id id) 1/2 1/10 [] nil])
                       ["A" "B" "C" "D" "E" "G"])
        reasons [["A" [:not-better]] ["B" [:not-better]] ["C" [:operator]]
                 ["D" [:not-better]] ["E" [:not-better]] ["F" [:not-better]]
                 ["G" [:not-better]] ["G" [:operator]]]
        saved (-> typed (assoc :trail failures) (assoc-in [:mission :rows] rows)
                  (click/append-return reasons true))
        result (click/answer saved 6 "Ready" "receipt" true)
        expected (-> rows (assoc-in [0 :belief] 1/2) (assoc-in [1 :belief] 1/2)
                     (assoc-in [6 :hole :resolver] {:kind :agent :identity "agent"}))]
    (is (= expected (get-in result [:mission :rows])))
    (is (= (conj (:trail saved) [:operator-answer 6 "Ready" "receipt" true ["B" "A"]])
           (:trail result)))
    (is (= (:splits saved) (:splits result)))
    (is (= (dissoc (:mission saved) :rows) (dissoc (:mission result) :rows)))
    (is (= (click/finish saved) (click/finish result)))
    (is (= (click/delivered saved) (click/delivered result)))
    (is (= [[:fill "proposal" (assoc mismatch :hole-id "G") 1/2 1/10 [] nil] (peek (:trail result))]
           (click/worker-history result (expected 6))))
    (is (= 1/2 (click/before-failures "G" (:trail result))))
    (is (nil? (click/before-failures "B" (:trail result))))
    (let [beats click/beats]
      (with-redefs [click/beats (fn [state id]
                                  (is (= saved state))
                                  (beats state id))]
        (is (= result (click/answer saved 6 "Ready" "receipt" true)))))
    (let [refusal {:refusal [:unseparated-attempt "A"]}]
      (with-redefs [click/beats (constantly refusal)]
        (is (= refusal (click/answer saved 6 "Ready" "receipt" true)))
        (is (= refusal (click/answer (click/apply view typed fill failing) 0 "" "" true)))))))

(deftest answer-targets
  ;; LifecycleClick.answerTarget and Checkpoint.noThenYes at c32ed1a744.
  (let [failed (click/apply view typed fill failing)
        returned (click/append-return failed [["initial" [:not-better]]] true)
        no (click/answer failed 0 "No" "" false)
        later (update returned :trail conj [:rejected fill :wrong-action :nothing])]
    (is (= [["initial" [:not-better]]] (click/answer-target failed 0)))
    (is (= [:operator-answer 0 "No" "" false []] (peek (:trail no))))
    (let [another (click/answer no 0 "Not yet" "r" false)
          yes (click/answer another 0 "Yes" "" true)
          belief #(get-in % [:mission :rows 0 :belief])]
      (is (= [1/10 1/10 1/10 1/2] (mapv belief [failed no another yes])))
      (is (= [:operator-answer 0 "Yes" "" true ["initial"]] (peek (:trail yes))))
      (is (= no (click/answer no 0 "No" "" false) (click/answer no 1 "Yes" "" true)))
      (is (= yes (click/answer yes 0 "Yes" "" true) (click/answer yes 0 "No" "r" false)))
      (is (nil? (click/answer-target yes 0)))
      (is (= later (click/answer later 0 "Yes" "" true))))
    (is (= later (click/answer later 1 "Yes" "" true)))
    (is (= returned (click/answer returned 0 "Yes" "" true)))
    (is (= fresh (click/answer fresh 0 "" "" true)))
    (is (= [] (click/answer-target fitted 0)))
    (is (= [:operator-answer 0 "" "" true []] (peek (:trail (click/answer fitted 0 "" "" true)))))))

(deftest passive-operator-answer
  ;; passiveJudgments through passiveHeld. A no adds just its entry.
  (let [listed (:saved (click/resume (first fixture/fixtures) nil nil judged-list))
        declined (click/apply view fitted typing decline)
        requested (click/apply view fresh fitting none-answer)
        failed (click/apply view typed fill failing)]
    (doseq [s [listed fitted declined requested failed]]
      (let [before (click/append-return s [["initial" [:not-better]]] true)
            after (click/answer before (dec (count (:trail before))) "No" "receipt" false)
            row (get-in s [:mission :rows 0])]
        (is (= (:trail before) (pop (:trail after))))
        (is (= [] (split/mentioned (peek (:trail after)))))
        (is (= (split/used {:saved before}) (split/used {:saved after})))
        (is (= (dissoc before :trail) (dissoc after :trail)))
        (is (= (click/finish before) (click/finish after)))
        (is (= (click/delivered before) (click/delivered after)))
        (is (= (click/judgments (:trail before)) (click/judgments (:trail after))))
        (is (= (click/typing-belief before "initial") (click/typing-belief after "initial")))
        (is (= (click/refused "initial" "hash" before) (click/refused "initial" "hash" after)))
        (is (= (click/answered "initial" "hash" before) (click/answered "initial" "hash" after)))
        (is (= (click/narrow view before row) (click/narrow view after row)))
        (is (= (click/needs-write? "initial" "hash" (:trail before))
               (click/needs-write? "initial" "hash" (:trail after))))
        (is (= (click/fits-in-hand view before row) (click/fits-in-hand view after row)))
        (is (= (click/offer view before row) (click/offer view after row)))
        (is (= (click/actions view before) (click/actions view after)))
        (is (= (click/choose view before) (click/choose view after)))
        (is (= (click/held-fit? view before "initial" p "proposal")
               (click/held-fit? view after "initial" p "proposal")))
        (is (= (split/split-offers view before row) (split/split-offers view after row)))
        (is (= (click/worker-history before row) (click/worker-history after row)))))))

(deftest negative-answers
  ;; noWriting, noDivision, stillClosed. A later request can affect
  ;; needsWrite without reopening a request that was already declined.
  (let [id "initial"
        no [:no-answer {:who "" :words ""}]
        pending (click/apply view fresh fitting none-answer)
        written (click/apply view pending writing no)
        divided (click/apply view pending [:ask-split id] no)]
    (is (click/verdict? no))
    (is (= no (click/describe no)))
    (doseq [[request result] [[:write written] [:split divided]]]
      (let [entry [:no-answer {:request request :row id :text-hash "hash" :who "" :words ""}]]
        (is (= (update pending :trail conj entry) result))
        (is (= [id] (split/mentioned entry)))
        (is (click/closed? result id "hash" request))
        (is (not (click/closed? result "other" "hash" request)))
        (is (not (click/closed? result id "new" request)))))
    (is (false? (click/needs-write? id "hash" (:trail written))))
    (is (click/needs-write? id "hash" (:trail divided)))
    (is (= [writing :stop] (click/actions view divided)))
    (is (= [:stop] (click/actions view written)))
    (is (= [fitting :stop] (click/actions (assoc view :text-hash "new") written)))
    (is (= [fitting :stop] (click/actions view (click/apply view fresh [:write-pattern "other"] no))))
    (is (= [:stop] (click/actions view (click/apply view written fitting none-answer))))
    (is (= [typing :stop] (click/actions view (click/apply view fitted writing no))))
    (doseq [action [fitting typing fill [:split-by id "draft"] :stop]]
      (is (= (update fresh :trail conj [:rejected action :wrong-action no])
             (click/apply view fresh action no))))
    (is (= fresh (click/apply view fresh :done no)))
    (doseq [bad [[:no-answer] [:no-answer {}] [:no-answer {:who "a" :words 1}]
                 [:no-answer {:who nil :words "no"}] [:no-answer {:who "a" :words "no" :row id}]
                 (conj no "extra")]]
      (is (= {:error :invalid-verdict :saved fresh} (click/apply view fresh writing bad))))))

(deftest copy-and-new
  ;; Example.copyAndNew, copyOnly, noCopy and different.
  (let [renamed (assoc p :pattern ["renamed" "other"])
        copy (assoc (draft renamed) :parts sample-parts)
        new (draft alt)
        mixed [:supply [copy new]]
        refusal [:rejected writing :copy [:supply [(click/citation renamed)]]]
        written [:written {:row "initial" :text-hash "hash" :patterns [[(:pattern alt) "writer"]]}]
        twice (update view :library conj (listing ["other" "old"]))
        duplicate (assoc new :pattern (assoc alt :pattern ["second" "v3"]))]
    (is (click/copied? view copy))
    (is (= [new] (click/additions view fresh "initial" [copy new])))
    (is (= [alt] (click/proposed view fresh writing mixed)))
    (is (= enlarged (click/next view fresh writing mixed)))
    (is (= [refusal written] (:trail (click/apply view fresh writing mixed))))
    (is (= [refusal] (:trail (click/apply twice fresh writing [:supply [copy]]))))
    (is (= view (click/next view fresh writing [:supply [copy]])))
    (is (= [:supply [(click/citation renamed) (click/citation alt)]] (click/describe mixed)))
    (is (= [new duplicate] (click/additions view fresh "initial" [new duplicate])))
    (is (= [(click/listing new) (click/listing duplicate) (first (:library view))]
           (:library (click/next view fresh writing [:supply [new duplicate]]))))
    (doseq [part (keys sample-parts)]
      (let [different (update-in copy [:parts part] str "!")]
        (is (not (click/copied? view different)))
        (is (click/usable? view fresh "initial" different))))
    (doseq [key (map :key (:library twice))]
      (let [named (assoc p :pattern key)]
        (is (click/askable? twice fresh "initial" named))
        (is (= [key] (click/fits-in-hand twice
                                        (click/apply twice fresh fitting [:fit [[named "proposal" click/fit-yes]]])
                                        (get-in fresh [:mission :rows 0]))))))
    (let [blank (assoc new :writer "")]
      (is (click/verdict? [:supply [blank]]))
      (is (not (click/usable? view fresh "initial" blank)))
      (is (= [[:rejected writing :no-usable-pattern [:supply [(click/citation alt)]]]]
             (:trail (click/apply view fresh writing [:supply [blank]])))))
    (doseq [bad [alt (dissoc new :writer) (assoc new :writer nil) (assoc new :extra 1)
                 (update new :parts dissoc :if) (assoc-in new [:parts :then] nil)
                 (assoc-in new [:parts :other] "")]]
      (is (= {:error :invalid-verdict :saved fresh} (click/apply view fresh writing [:supply [bad]]))))))

(deftest writer-later
  ;; writerRecorded, writerLater, refusedWriter and authorExcluded.
  (let [requested (click/apply view fresh fitting none-answer)
        saved (click/apply view requested writing [:supply [(draft alt)]])
        key (:pattern alt)
        hash (second key)
        judge (assoc alt :judge "writer")
        answer [:fit [[judge "proposal" click/fit-yes]]]
        denied [:rejected fitting :writer-judged [:fit (click/note judge "proposal" click/fit-yes) :fits]]
        bare (assoc-in enlarged [:library 0 :writer] nil)
        alias (assoc-in enlarged [:library 0 :key] ["another" hash])
        other (assoc-in enlarged [:library 0 :key] [(first key) "another"])
        resumed (:saved (click/resume (first fixture/fixtures) :unit saved))
        rejected (click/apply enlarged resumed fitting answer)
        good (click/apply enlarged rejected fitting [:fit [[alt "proposal" click/fit-yes]]])]
    (is (click/written-by? saved hash "writer"))
    (is (not (click/may-judge? view saved hash "writer")))
    (is (not (click/may-judge? alias fresh hash "writer")))
    (is (click/may-judge? other fresh hash "writer"))
    (is (click/may-judge? bare fresh hash "writer"))
    (is (= denied (peek (:trail rejected))
           (peek (:trail (click/apply bare saved fitting answer)))
           (peek (:trail (click/apply enlarged fresh fitting answer)))))
    (is (click/askable? enlarged rejected "initial" judge))
    (is (empty? (click/answered "initial" "hash" rejected)))
    (is (= :fitted (first (peek (:trail good)))))
    (is (= [typing-alt :stop] (click/actions enlarged good)))
    (is (click/held-fit? enlarged good "initial" alt "proposal"))
    (let [cross (-> saved (assoc-in [:trail 1 1 :row] "other")
                    (assoc-in [:trail 1 1 :text-hash] "old"))]
      (is (not (click/may-judge? bare cross hash "writer"))))
    (let [previous (click/apply bare fresh fitting answer)
          allowed (click/apply enlarged fresh fitting [:fit [[alt "proposal" click/fit-yes]]])]
      (is (= [typing-alt :stop] (click/actions bare previous)))
      (is (= [fitting :stop] (click/actions enlarged previous)))
      (is (= :no-fit-in-hand (get-in (click/apply enlarged previous typing-alt retry) [:trail 1 2])))
      (is (not (click/held-fit? enlarged previous "initial" alt "proposal")))
      (is (click/held-fit? enlarged allowed "initial" judge "proposal"))
      (is (= :refused-before (get-in (click/apply enlarged previous fitting answer) [:trail 1 2]))))
    (let [conflict (assoc judge :fitter "writer")]
      (is (= :invalid-fit-judge
             (get-in (click/apply enlarged fresh fitting [:fit [[conflict "proposal" click/fit-yes]]])
                     [:trail 0 2]))))))

(deftest missing-pattern-writer
  (let [old (update fresh :trail conj [:written {:row "initial" :text-hash "hash" :patterns [(:pattern alt)]}])
        reason [:missing-pattern-writer 0]]
    (is (= {:refusal reason} (click/resume (first fixture/fixtures) :unit old)))
    (is (= {:refusal reason} (click/actions view old)))
    (is (= {:build-error reason :saved old} (click/click view old fit-reply)))
    (is (= {:build-error reason :saved old} (click/apply view old fitting fit-reply)))))

(deftest saved-fit-comparison
  ;; freshMissing, fittedOne, acceptedFit and narrowComparison.
  (let [narrow (pattern-on true)
        other (assoc narrow :pattern (:pattern alt))
        state (assoc-in fresh [:mission :want-of "initial"] #{true false})
        held (-> state
                 (assoc-in [:mission :want-of "initial"] #{true false :held})
                 (assoc-in [:mission :stated] #{:held}))
        batch [:fit [[narrow "First" click/fit-yes] [other "Second" click/fit-yes]]]
        full (click/apply view fresh fitting fit-reply)]
    (is (= #{} (click/missing fresh "initial" p)))
    (is (= [[:fitted note :fits #{}]] (:trail full)))
    (is (= #{false} (click/missing state "initial" narrow)))
    (doseq [start [state held]]
      (let [result (click/apply enlarged start fitting batch)]
        (is (= (:mission start) (:mission result)))
        (is (= [[:fitted (click/note narrow "First") :fits #{false}]
                [:fitted (click/note other "Second") :fits #{false}]]
               (:trail result)))))
    (doseq [verdict [:does-not :could-not-say]]
      (let [judgment (assoc negative-fit :said verdict)
            result (click/apply view state fitting [:fit [[narrow "First" judgment]]])]
        (is (= [[:fitted (click/note narrow "First" judgment) verdict #{false}]] (:trail result)))
        (is (= ["name-v1"] (click/refused "initial" "hash" result)))
        (is (empty? (click/fits-in-hand view result (get-in state [:mission :rows 0]))))))
    ;; A seat cannot supply a comparison in the judgment or as a fourth field.
    (doseq [reply [[narrow "First" click/fit-yes #{}]
                   [narrow "First" (assoc click/fit-yes :comparison #{})]]]
      (is (= {:error :invalid-verdict :saved state} (click/apply view state fitting [:fit [reply]]))))))

(deftest rejected-fit-has-no-comparison
  (let [state (assoc-in fresh [:mission :want-of "initial"] #{true false})
        narrow (pattern-on true)
        writer (assoc-in view [:library 0 :writer] "judge")
        answer [:fit [[narrow "First" click/fit-yes]]]
        judged (click/apply view state fitting answer)]
    (doseq [[v pattern reason] [[(assoc view :library []) narrow :outside-library]
                                [view (assoc narrow :row-id "other") :wrong-row]
                                [view (assoc narrow :judge "author") :invalid-fit-judge]
                                [writer narrow :writer-judged]]]
      (is (= [[:rejected fitting reason [:fit (click/note pattern "First") :fits]]]
             (:trail (click/apply v state fitting [:fit [[pattern "First" click/fit-yes]]])))))
    (is (= [:rejected fitting :refused-before [:unjudged (click/citation narrow) "author"]]
           (peek (:trail (click/apply view judged fitting answer)))))))

(defn today-attempt-beliefs [saved]
  (into {} (for [row (get-in saved [:mission :rows])
                 :let [id (get-in row [:hole :id])]]
             [id (click/prior saved [:attempt-fill id])])))

(defn same-written [a b]
  (is (= a b))
  (is (= (pr-str a) (pr-str b))))

(deftest apply-at-todays-beliefs
  ;; LifecycleClick.applyAtToday, for the direct actions and their refusals.
  (doseq [[saved action reply]
          [[fresh fitting fit-reply] [fresh fitting none-answer] [fresh fitting [:fit []]]
           [fitted typing accept] [fitted typing decline]
           [fresh writing [:supply [(draft alt)]]]
           [fresh writing [:no-answer {:who "" :words ""}]]
           [fresh :stop :nothing] [fresh :done :nothing]
           [typed fill passing] [typed fill failing] [typed fill report]
           [typed fill [:fill]] [typed fill (assoc-in passing [2 :hole-id] "other")]]]
    (same-written (click/apply view saved action reply)
                  (click/apply view saved action reply (today-attempt-beliefs saved))))
  ;; A supplied but unusable map is irrelevant to a typing.
  (same-written (click/apply view fitted typing accept)
                (click/apply view fitted typing accept :unread)))

(deftest fill-at-scored-prior
  ;; LifecycleClick.fillAtPrior and reportAtPrior, with the prior in
  ;; WholeClickLearnedReadings.Example after a first miss.
  (doseq [[reply posterior] [[passing 459/518] [failing 17/194] [report 17/194]]]
    (let [result (click/apply view typed fill reply (array-map "other" 1/10 "initial" 51/110))
          entry (peek (:trail result))
          recorded (if (= :not-done (first entry))
                     ((juxt :prior :posterior) (second entry))
                     (subvec entry 3 5))]
      (is (= [51/110 posterior] recorded))
      (is (= posterior (:belief (click/find-row result "initial"))))))
  (doseq [prior [0 1] reply [passing failing report]]
    (let [result (click/apply view typed fill reply {"initial" prior})
          entry (peek (:trail result))]
      (is (= prior (:belief (click/find-row result "initial"))))
      (is (= [prior prior] (if (= :not-done (first entry))
                             ((juxt :prior :posterior) (second entry))
                             (subvec entry 3 5)))))))

(deftest unusable-fill-prior
  (doseq [reply [passing failing report]
          [beliefs reason] [[{"initial" -1/10} :invalid-fill-prior]
                            [{"initial" 11/10} :invalid-fill-prior]
                            [{"initial" 0.5} :invalid-fill-prior]
                            [{"initial" nil} :invalid-fill-prior]
                            [{} :missing-fill-prior]
                            [{"other" 51/110} :missing-fill-prior]
                            [:unread :invalid-fill-priors]]]
    (is (= {:build-error reason :saved typed}
           (click/apply view typed fill reply beliefs)))))

(deftest attempt-refusals-precede-the-prior
  (let [failed (click/apply view typed fill failing)
        settled (click/apply view typed fill passing)]
    (doseq [[saved reply] [[typed [:fill]]
                           [typed (assoc-in passing [2 :hole-id] "other")]
                           [typed (assoc-in passing [2 :judge] (:author pass))]
                           [failed passing] [settled report]]]
      (same-written (click/apply view saved fill reply)
                    (click/apply view saved fill reply {"initial" -1/10})))))
