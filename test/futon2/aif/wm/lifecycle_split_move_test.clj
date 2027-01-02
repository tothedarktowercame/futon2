(ns futon2.aif.wm.lifecycle-split-move-test
  (:require [clojure.edn :as edn]
            [clojure.set :as set]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as fixture]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-move :as move]
            [futon2.aif.wm.lifecycle-split-test :as ex]
            [futon2.aif.wm.plan-move :as plan]
            [futon2.aif.wm.selection-feasibility :as selection]
            [futon2.aif.wm.whole-click :as whole]))

;; LifecycleSplit.Example.Refusal, using the judged list and pattern
;; from the split tests. The citation points into the judge's words.
(def view fixture/view)
(def id "initial")
(def ask [:ask-split id])
(def review [:split-by id "two facts"])
(defn- row [saved] (get-in saved [:mission :rows 0]))
(defn- offers [v saved] (split/split-offers v saved (row saved)))

(defn- step [v before action reply]
  (let [{:keys [saved] :as result} (plan/step v before action reply)]
    (is (= (:trail before) (take (count (:trail before)) (:trail saved))))
    (is (= (:splits before) (take (count (:splits before)) (:splits saved))))
    (when-not (and (= :split-by (get action 0)) (= :review (get reply 0)))
      (is (= (:splits before) (:splits saved))))
    result))

(defn- rejected [v before action reply reason]
  (let [saved (:saved (step v before action reply))]
    (is (= (update before :trail conj [:rejected action reason reply]) saved))
    saved))

(def on-list (click/apply view ex/listed-start fixture/fitting
                          [:fit [[ex/narrow-pattern "One fact" click/fit-yes]]]))
(def refused-on-list
  (click/apply view on-list fixture/typing
               [:typing ex/narrow-pattern "One fact" "receipt" :inadequate #{false}
                "This omits the second fact."]))
(def answer
  (-> ex/plan
      (assoc :parent (split/from-list (row refused-on-list) ex/conditions)
             :text (:text view) :name "two facts" :source {true [:words 2]})
      (assoc-in [:fit 0 :cite true] {:start-byte 15 :end-byte 21})
      (assoc-in [:parts 0 :share] 3/4)
      (assoc-in [:parts 1 :share] 2/3)))
(def q (get-in answer [:fit 0]))
(def offered-draft (split/draft answer))
(def written-view (update view :library #(into [(click/listing (fixture/draft q))] %)))
(def proposals [:proposals [offered-draft]])
(def denied (move/apply view refused-on-list ask fixture/none-answer))
(def sent (move/apply view denied fixture/writing [:supply [(fixture/draft q)]]))
(def drafted (move/apply written-view sent ask proposals))
(def accepted (move/apply written-view drafted review [:review answer]))

(deftest moved-draft
  ;; WholeClick.SplitExample.MovedDraft.rows, same, onOffer, valid and reviewed.
  (let [old (row drafted)
        reading (get-in old [:hole :place :reading])
        moved (-> reading (assoc-in [:source :path] "elsewhere") (assoc :receipt "new"))
        resumed (:saved (click/resume {:text moved} nil drafted ex/conditions))
        current (row resumed)
        result (move/apply written-view resumed review [:review answer])]
    (is (= (assoc-in old [:hole :place :reading] moved) current))
    (is (= (select-keys drafted [:trail :splits]) (select-keys resumed [:trail :splits])))
    (is (= (get-in drafted [:mission :want-of]) (get-in resumed [:mission :want-of])))
    (is (= [offered-draft] (split/pending written-view resumed id)))
    (is (= reading (get-in offered-draft [:parent :hole :place :reading])
           (get-in offered-draft [:fit 0 :reading])))
    (is (split/can-ask? written-view resumed current))
    (is (split/accepts? {:saved resumed} answer))
    (is (= (:trail resumed) (:trail result)))
    (is (= [{:original resumed :proposal answer :accepted true :ended false :posteriors [27/28 18/19]}]
           (:splits result)))))

(deftest moved-draft-parent-conditions
  ;; LifecycleSplit.parentOn. Only the reading of an untyped row can move.
  (let [parent (:parent answer)
        moved (assoc-in (row drafted) [:hole :place :reading :source :path] "elsewhere")
        resumed (assoc-in drafted [:mission :rows 0] moved)]
    (is (split/parent-on? resumed moved parent))
    (doseq [[path value] [[[:hole :place :reading :content-sha256] "different"]
                          [[:hole :place :span] [1 2]]
                          [[:belief] 1/10]
                          [[:needs] ["other"]]
                          [[:hole :typing :statement] "other"]
                          [[:hole :resolver :identity] "other"]
                          [[:scope] :set-aside]]]
      (let [changed (assoc-in parent path value)]
        (is (not (split/parent-on? resumed moved changed)) (str path))
        (is (not (split/accepts? {:saved resumed} (assoc answer :parent changed))) (str path))))
    (is (split/parent-on? resumed parent parent))
    (is (not (split/parent-on? resumed parent
                               (assoc-in parent [:hole :place :reading :source :path] "elsewhere"))))))

(deftest draft-path
  ;; noEarlyAsk, refusalOnList, noFit, wrote, requestAgain, batch,
  ;; pendingDraft, validAnswer and installed.
  (is (= [] (offers view fixture/fresh) (offers view ex/listed-start)))
  (is (= [ask] (offers view on-list)))
  (is (= [ask] (offers view refused-on-list)))
  (is (= :return-to-operator (click/channel ask) (click/channel review)))
  (is (= [fixture/fitting :stop] (click/actions view refused-on-list)))
  (is (= ask (:action (plan/decide-move view refused-on-list [] 4))))
  (is (= {:saved denied :view view} (step view refused-on-list ask fixture/none-answer)))
  (is (= (update refused-on-list :trail conj [:none-fits (assoc (second fixture/none-answer) :row id)])
         denied))
  (is (= [fixture/writing] (click/offer view denied (row denied))))
  (is (= [] (offers view denied)))
  (is (= {:saved sent :view written-view} (step view denied fixture/writing [:supply [(fixture/draft q)]])))
  (is (= (update denied :trail conj [:written {:row id :text-hash "hash" :patterns [[(:pattern q) "writer"]]}])
         sent))
  (is (= [ask] (offers written-view sent)))
  (is (= #{:review :votes :feasibility} (:failed (split/eligibility {:saved sent} offered-draft))))
  (is (split/draft-batch? written-view sent (row sent) [offered-draft]))
  (is (= {:saved drafted :view written-view} (step written-view sent ask proposals)))
  (is (= (update sent :trail conj [:proposals id "hash" [offered-draft]]) drafted))
  (is (= [offered-draft] (split/pending written-view drafted id)))
  (is (= [review] (offers written-view drafted)))
  (is (not (split/ask-now? written-view drafted (row drafted))))
  (is (= offered-draft (split/draft (assoc answer :failures "reviewed"))))
  (is (split/accepts? {:saved drafted} answer))
  (is (= {:saved accepted :view written-view} (step written-view drafted review [:review answer])))
  (is (= (:saved (split/split-row {:saved drafted} answer)) accepted))
  (is (= (:trail drafted) (:trail accepted)))
  (is (= [{:original drafted :proposal answer :accepted true :ended false :posteriors [27/28 18/19]}]
         (:splits accepted)))
  (is (= ["A" "B"] (mapv #(get-in % [:hole :id]) (get-in accepted [:mission :rows]))))
  (is (= [] (split/pending written-view accepted id)))
  (is (split/reviewed-name? accepted id "two facts"))
  (is (not (split/reviewed-name? accepted "other" "two facts")))
  (doseq [saved [drafted accepted]]
    (is (= saved (edn/read-string (pr-str saved))))))

(deftest invalid-batches
  ;; A draft has no review, votes, feasibility or reviewer comments.
  (let [d offered-draft
        other (-> d (assoc-in [:parts 0 :id] "X") (assoc-in [:parts 1 :id] "Y"))
        closed (update sent :trail conj [:rejected review :no-draft [:review answer]])]
    (doseq [bad [(assoc d :review (:review answer))
                 (assoc-in d [:parts 0 :vote] (get-in answer [:parts 0 :vote]))
                 (assoc-in d [:parts 1 :feasibility] (get-in answer [:parts 1 :feasibility]))
                 (assoc d :failures "judged")
                 (assoc d :name "")
                 (assoc-in d [:parent :hole :id] "other")
                 (assoc d :text "older text")
                 (assoc d :assembly "")
                 (assoc d :fit nil :source {})]]
      (is (move/verdict? [:proposals [bad]]))
      (is (not (split/draft-ok? written-view sent (row sent) bad)))
      (is (= [ask] (offers written-view
                           (rejected written-view sent ask [:proposals [bad]] :invalid-drafts)))))
    (is (split/draft-ok? written-view sent (row sent)
                         (assoc-in d [:parts 0 :built]
                                   ["Show true" (assoc fixture/pass :cost :low :hole-id "A" :author "worker"
                                                       :artifact-revision "built")])))
    (rejected view sent ask proposals :invalid-drafts)
    (rejected written-view closed ask proposals :invalid-drafts)
    (rejected written-view sent ask [:proposals [d other]] :invalid-drafts)
    (rejected written-view sent ask [:proposals []] :invalid-drafts)
    (rejected written-view drafted ask proposals :invalid-drafts)
    (rejected written-view sent ask [:proposals [d (assoc d :name "second")]] :shared-part-ids)
    (rejected written-view sent ask [:proposals [(assoc-in d [:parts 1 :id] "A")]] :shared-part-ids)
    (let [second-draft (assoc other :name "second")
          batch [second-draft d]
          saved (:saved (step written-view sent ask [:proposals batch]))]
      (is (= batch (split/pending written-view saved id)))
      (is (= [[:split-by id "second"] review] (offers written-view saved))))))

(deftest rejected-reviews
  ;; refusedDraft. The action's name closes, even for an unjudged answer.
  (let [wrong [:review (assoc answer :assembly "different")]
        closed (rejected written-view drafted review wrong :wrong-draft)]
    (is (= [] (:splits closed)))
    (is (= [] (split/pending written-view closed id)))
    (is (= [ask] (offers written-view closed)))
    (is (split/reviewed-name? closed id "two facts"))
    (rejected written-view closed review [:review answer] :no-draft)
    (rejected written-view sent review wrong :no-draft)
    (rejected view drafted review wrong :wrong-draft)
    (rejected view drafted review [:review answer] :outside-library)
    (rejected (assoc written-view :text-hash "other") drafted review [:review answer] :no-draft)
    (let [missing (rejected written-view drafted review :nothing :wrong-action)]
      (is (= [review] (offers written-view missing))))))

(deftest refused-splits
  ;; An admitted draft can lose validity if the parent changes while
  ;; the prior stays fixed. At prior one the shares [1 1] cannot rise.
  (let [changed (assoc-in drafted [:mission :rows 0 :needs] ["missing"])
        certain (assoc-in sent [:mission :rows 0 :belief] 1)
        full (-> answer (assoc-in [:parent :belief] 1)
                 (assoc-in [:parts 0 :share] 1) (assoc-in [:parts 1 :share] 1))
        waiting (:saved (step written-view certain ask [:proposals [(split/draft full)]]))
        unapproved (assoc answer :review nil)]
    (is (= [review] (offers written-view waiting) (offers written-view changed)))
    (is (= 1 (split/before full) (split/after full)))
    (doseq [[before p reason] [[changed answer :invalid-split]
                              [changed unapproved :invalid-split]
                              [drafted unapproved :split-review]
                              [waiting full :no-rise]]]
      (let [reply [:review p]
            result (:saved (step written-view before review reply))
            expected (:saved (split/split-row {:saved before} p))]
        (is (= (update expected :trail conj [:rejected review reason reply]) result))
        (is (= (:mission before) (:mission result)))
        (is (= [false] (mapv :accepted (:splits result))))
        (is (= before (get-in result [:splits 0 :original])))
        (is (= [] (split/pending written-view result id)))
        (is (every? (set (split/used {:saved result})) ["A" "B"]))))))

(deftest stale-draft
  (let [changed (assoc-in drafted [:mission :rows 0 :belief] 1/10)
        back (assoc-in changed [:mission :rows 0 :belief] 1/2)
        new-view (assoc written-view :text-hash "new")]
    (is (= (:trail drafted) (:trail changed) (:trail back)))
    (is (= [] (split/pending written-view changed id) (split/pending new-view drafted id)))
    (is (= [ask] (offers written-view changed)))
    (is (= [review] (offers written-view back)))
    (is (= [] (offers new-view drafted)))
    (is (= [] (split/pending written-view drafted "other")))
    (is (= [id] (split/mentioned (peek (:trail drafted)))))
    (is (not-any? (set (split/used {:saved drafted})) ["A" "B"]))
    (is (not (split/shares-match? drafted (assoc offered-draft :parts []))))
    (is (not (split/shares-match? drafted (-> offered-draft
                                             (assoc-in [:parts 0 :share] 2)
                                             (assoc-in [:parts 1 :share] 1/4)))))))

(deftest wrong-actions-and-malformed
  (doseq [[action reply] [[ask [:review answer]] [review proposals]
                          [fixture/fitting proposals] [fixture/typing [:review answer]]
                          [ask fixture/accept] [review fixture/none-answer]
                          [:stop proposals] [ask :nothing]]]
    (let [result (step written-view sent action reply)]
      (is (= [:rejected action :wrong-action (click/describe reply)] (peek (:trail (:saved result)))))))
  (is (= sent (move/apply written-view sent :done proposals)))
  (doseq [data [(assoc (second fixture/none-answer) :text-hash "old")
                (assoc (second fixture/none-answer) :tension "")
                (assoc (second fixture/none-answer) :fitter "")]]
    (rejected view refused-on-list ask [:none-fits data] :invalid-reading))
  (rejected written-view drafted ask fixture/none-answer :invalid-reading)
  (rejected view ex/listed-start ask fixture/none-answer :invalid-reading)
  (doseq [reply [[:proposals nil] [:proposals (list offered-draft)] [:proposals [answer {}]]
                 [:review (dissoc answer :name)] [:review answer :extra] [:review] [:proposals]]]
    (is (not (move/verdict? reply)))
    (is (= {:error :invalid-verdict :saved drafted}
           (move/apply written-view drafted review reply)
           (plan/step written-view drafted review reply)))))

(deftest trail-readers
  (let [closed (rejected written-view drafted review [:review (assoc answer :assembly "other")] :wrong-draft)
        rejected-ask (rejected written-view sent ask [:proposals []] :invalid-drafts)
        entries [(peek (:trail drafted)) (peek (:trail closed)) (peek (:trail rejected-ask))]
        with-entries (update sent :trail into entries)]
    (is (= [[id] [id] [id]] (mapv split/mentioned entries)))
    (is (= (click/judgments (:trail sent)) (click/judgments (:trail with-entries))))
    (is (= (click/typing-belief sent id) (click/typing-belief with-entries id) 1/10))
    (is (= (click/narrow written-view sent (row sent)) (click/narrow written-view with-entries (row sent))))
    (is (= (click/needs-write? id "hash" (:trail sent)) (click/needs-write? id "hash" (:trail with-entries))))
    (is (= (click/refused id "hash" sent) (click/refused id "hash" with-entries)))
    (is (= (click/answered id "hash" sent) (click/answered id "hash" with-entries)))
    (is (= (click/actions written-view sent) (click/actions written-view with-entries)))
    (is (= (whole/pending sent) (whole/pending with-entries)))
    (is (= (selection/readings sent) (selection/readings with-entries) {:readings []}))
    (is (= (split/source-text sent (row sent) "" [:words 2])
           (split/source-text with-entries (row sent) "" [:words 2])))
    (let [work (click/apply view fixture/typed fixture/fill fixture/report)
          history (click/worker-history work (row work))]
      (is (= 1 (count history)))
      (is (= history (click/worker-history (update work :trail into entries) (row work)))))))

(deftest declined-division
  (let [no [:no-answer {:who "drafter" :words "no division follows"}]
        declined (:saved (step view refused-on-list ask no))
        entry (peek (:trail declined))]
    (is (= [:no-answer {:row id :request :split :text-hash "hash"
                        :who "drafter" :words "no division follows"}] entry))
    (is (= (update refused-on-list :trail conj entry) declined))
    (is (= [] (offers view declined)))
    (is (false? (split/ask-now? view declined (row declined))))
    (is (= [fixture/fitting :stop] (click/actions view declined)))
    (is (= [review] (offers written-view (move/apply written-view drafted ask no))))
    (is (= (click/judgments (:trail refused-on-list)) (click/judgments (:trail declined))))
    (is (= 1/10 (click/typing-belief refused-on-list id) (click/typing-belief declined id)))
    (is (= (click/refused id "hash" refused-on-list) (click/refused id "hash" declined)))
    (is (= (click/answered id "hash" refused-on-list) (click/answered id "hash" declined)))
    (is (= (click/narrow view refused-on-list (row refused-on-list))
           (click/narrow view declined (row declined))))
    (is (= (click/fits-in-hand view refused-on-list (row refused-on-list))
           (click/fits-in-hand view declined (row declined))))
    (is (= (click/finish refused-on-list) (click/finish declined)))
    (is (= (click/delivered refused-on-list) (click/delivered declined)))
    (is (= (selection/readings refused-on-list) (selection/readings declined) {:readings []}))
    (is (= (whole/pending refused-on-list) (whole/pending declined)))
    (is (= (click/worker-history declined (row declined)) []))
    (is (= (click/worker-history fixture/typed (row fixture/typed))
           (click/worker-history (update fixture/typed :trail conj entry) (row fixture/typed))))))

(deftest split-judge
  ;; splitJudge. A known writer is excluded even for another row and text.
  (let [judge (:judge q)
        key (:pattern q)
        listed (assoc-in written-view [:library 0 :writer] judge)
        record [:written {:row "other" :text-hash "old" :patterns [[["renamed" (second key)] judge]]}]
        authored (update sent :trail conj record)
        pending (update drafted :trail conj record)]
    (is (click/may-judge? written-view drafted (second key) judge))
    (is (not= (:fitter q) judge))
    (is (split/listed-split? written-view answer))
    (is (:accepted (peek (:splits accepted))))
    (is (not (split/listed-split? listed answer)))
    (is (= #{:writer-judged} (:fitted (split/eligibility {:saved authored} answer))))
    (rejected listed sent ask proposals :invalid-drafts)
    (rejected written-view authored ask proposals :invalid-drafts)
    (rejected listed drafted review [:review answer] :outside-library)
    (let [bad (move/apply written-view pending review [:review answer])]
      (is (= [:rejected review :invalid-split [:review answer]] (peek (:trail bad))))
      (is (false? (:accepted (peek (:splits bad))))))
    (let [bad (move/apply listed pending review [:review answer])]
      (is (= :outside-library (get-in bad [:trail (count (:trail pending)) 2])))
      (is (= (:splits pending) (:splits bad))))))

(deftest name-limit-reasons
  (let [start (ex/lemma-start #{0})
        missed (ex/lemma-miss start)
        inner (ex/lemma-inner missed)
        v (ex/lemma-view inner)
        draft (split/draft inner)
        request [:ask-split "L"]
        reply [:proposals [draft]]
        refused (move/apply v missed request reply)
        entry (peek (:trail refused))
        sibling (-> draft
                    (assoc :parent (click/find-row missed "T") :name "outside")
                    (assoc-in [:parts 0 :goal] #{1})
                    (assoc-in [:parts 1 :goal] #{0}))
        excess (-> draft
                   (assoc-in [:parts 0 :id] "U")
                   (assoc-in [:parts 1 :id] "V"))
        ancestor (assoc-in draft [:parts 1 :goal] #{0})
        shared (assoc-in offered-draft [:parts 0 :goal] #{true :new})
        repeated (assoc-in shared [:parts 1 :goal] #{false :new})
        invalid (split/ask-reply written-view sent id [repeated])]
    (is (= [:rejected request :too-many-names reply] entry))
    (is (= (update missed :trail conj entry) refused))
    (is (= #{1} (split/reserved-names refused)))
    (is (= 1 (split/over-limit-count refused)))
    (is (= [:too-many-names] (split/limit-words missed entry)))
    (is (= [:too-many-names :ancestor-goal]
           (split/limit-words missed [:rejected request :invalid-drafts [:proposals [ancestor]]])
           (split/limit-words missed [:rejected [:split-by "L" "inner"] :invalid-split
                                      [:review ancestor]])))
    (is (= [:ancestor-goal]
           (split/limit-words missed [:rejected request :too-many-names [:proposals [sibling]]])))
    (is (= [] (split/limit-words missed [:rejected request :too-many-names [:proposals []]])))
    (is (= :used-name (get (split/ask-reply v missed "T" [sibling]) 2)))
    (is (= :shared-part-ids (get (split/ask-reply v missed "L" [sibling draft]) 2)))
    (is (= :too-many-names (get (split/ask-reply v missed "L" [sibling excess]) 2)))
    (is (= 3 (split/over-limit-count
              (update refused :trail conj [:rejected request :too-many-names [:proposals [sibling excess]]]
                      [:rejected [:split-by "L" "inner"] :too-many-names [:review inner]]))))
    (is (= [:rejected ask :invalid-drafts [:proposals [repeated]]] invalid))
    (let [checks (split/eligibility {:saved sent} repeated)]
      (is (= #{:names} (set/difference (:failed checks) (:approval checks)))))
    (is (= #{} (split/reserved-names (update sent :trail conj invalid))))
    (is (split/draft-ok? written-view (update sent :trail conj invalid) (row sent) shared))))

(deftest refused-split-spends-no-name
  (let [start (ex/lemma-start #{0})
        p (ex/lemma-outer start)
        rejected (split/split-row start (assoc p :review nil))
        saved (:saved rejected)
        another (-> p
                    (assoc-in [:parts 0 :goal] #{2})
                    (assoc-in [:parts 0 :id] "New")
                    (assoc-in [:parts 0 :vote :evidence :hole-id] "New")
                    (assoc-in [:parts 0 :feasibility :hole-id] "New")
                    (assoc-in [:parts 1 :needs] ["New"])
                    (assoc-in [:parts 1 :id] "Proof")
                    (assoc-in [:parts 1 :vote :evidence :hole-id] "Proof")
                    (assoc-in [:parts 1 :feasibility :hole-id] "Proof"))]
    (is (false? (:accepted (peek (:splits saved)))))
    (is (= #{} (split/reserved-names saved)))
    (is (= #{2} (split/new-names saved another)))
    (is (split/accepts? rejected another))
    (is (= #{2} (split/reserved-names (:saved (split/split-row rejected another)))))))


(defn unlevelled-review [proposal]
  (-> proposal
      (update-in [:review :evidence] dissoc :cost)
      (update :parts #(mapv (fn [part]
                              (cond-> part
                                (:vote part) (update-in [:vote :evidence] dissoc :cost)
                                (:feasibility part) (update :feasibility dissoc :cost))) %))))

(deftest split-review-cost-forms
  ;; Prepared replies exercise the C72 carrier, independently of the Learner.
  (let [built ["Show true" (assoc fixture/pass :cost :low :hole-id "A"
                                  :author "worker" :artifact-revision "built")]
        complete (assoc-in answer [:parts 0 :built] built)
        bare (unlevelled-review answer)]
    (is (move/verdict? [:review complete]))
    (is (move/verdict? [:review (update-in complete [:parts 0 :built 1] dissoc :cost)]))
    (is (= :unlevelled (split/review-level-form (assoc-in bare [:parts 0 :built] built))))
    (is (= :levelled (split/review-level-form (update-in complete [:parts 0 :built 1] dissoc :cost))))
    (doseq [path [[:review :evidence]
                  [:parts 0 :vote :evidence]
                  [:parts 0 :feasibility]
                  [:parts 0 :built 1]]
            level [nil :unknown-level]]
      (let [bad (assoc-in complete (conj path :cost) level)]
        (is (not (move/verdict? [:review bad])))
        (is (= {:error :invalid-split-cost-level :saved drafted}
               (move/apply written-view drafted review [:review bad])))))
    (doseq [mixed [(update-in answer [:review :evidence] dissoc :cost)
                   (assoc-in bare [:parts 0 :feasibility :cost] :low)]]
      (let [reply [:review mixed]
            result (move/apply written-view drafted review reply)]
        (is (not (move/verdict? reply)))
        (is (= {:error :mixed-split-cost-levels :saved drafted}
               result (plan/step written-view drafted review reply)))))
    (let [bare-with-nil (assoc-in bare [:review :evidence :cost] nil)]
      (is (not (move/verdict? [:review bare-with-nil])))
      (is (= {:error :invalid-split-cost-level :saved drafted}
             (move/apply written-view drafted review [:review bare-with-nil]))))
    (let [failed (assoc-in bare [:parts 0 :feasibility :value] :recorded-mismatch)
          refused (move/apply written-view drafted review [:review failed])
          early (move/apply written-view drafted review [:review (assoc bare :assembly "other")])
          empty-review (move/apply written-view drafted review [:review (split/draft bare)])]
      (is (= [false] (mapv :accepted (:splits refused)) (mapv :accepted (:splits empty-review))))
      (is (= 1 (split/unlevelled-reviews refused) (split/unlevelled-reviews early)
             (split/unlevelled-reviews empty-review)))
      (is (= :wrong-draft (get-in early [:trail (count (:trail drafted)) 2]))))))

(deftest split-level-does-not-change-acceptance
  ;; LifecycleFillCostLabel.acceptance and afterSplit for feasibility
  ;; and built readings. The additional vote and review cases are prepared.
  (let [bare (unlevelled-review answer)
        result (move/apply written-view drafted review [:review bare])
        scores (fn [s] (select-keys (click/choose written-view s) [:actions :selected]))]
    (is (= 243/266 (split/after answer) (split/after bare)))
    (is (true? (get-in result [:splits 0 :accepted])))
    (is (= accepted (assoc-in result [:splits 0 :proposal] answer)))
    (is (= (click/actions written-view accepted) (click/actions written-view result)))
    (is (= (scores accepted) (scores result)))
    (is (= 1 (split/unlevelled-reviews result)))
    (is (= 0 (split/unlevelled-reviews accepted) (split/unlevelled-reviews drafted)))
    (doseq [[i posterior] [[0 9/38] [1 27/154]]]
      (let [p (assoc-in answer [:parts i :feasibility :value] :recorded-mismatch)
            q (unlevelled-review p)
            full (move/apply written-view drafted review [:review p])
            empty (move/apply written-view drafted review [:review q])]
        (is (= posterior (split/after p) (split/after q)))
        (is (= [false] (mapv :accepted (:splits full)) (mapv :accepted (:splits empty))))
        (is (= (:mission drafted) (:mission full) (:mission empty)))
        (is (= [:rejected review :split-review [:review p]] (peek (:trail full))))
        (is (= [:rejected review :split-review [:review q]] (peek (:trail empty))))
        (is (= 1 (split/unlevelled-reviews empty)))))))

(deftest levelled-and-unlevelled-parts-restore-the-same-parent
  ;; Prepared follow-up using the two-part Lean example. The comparison
  ;; exercises the verifiers' reading beyond the immediate next step.
  (let [finish (fn [s]
                 (reduce (fn [state id]
                           (let [row (click/find-row state id)
                                 evidence (assoc fixture/pass :hole-id id :artifact-revision "later")
                                 answer [:fill (get-in row [:hole :typing :statement])
                                         evidence (click/assumed state row) nil]]
                             (move/apply written-view state [:attempt-fill id] answer)))
                         s ["A" "B"]))
        bare (move/apply written-view drafted review [:review (unlevelled-review answer)])
        x (finish accepted)
        y (finish bare)]
    (is (click/delivered x))
    (is (click/delivered y))
    (is (= (:mission x) (:mission y)))
    (is (= (click/prior x fixture/fill) (click/prior y fixture/fill)))
    (is (= (:trail x) (:trail y)))))

(deftest built-level-still-belongs-to-the-draft
  ;; LifecycleFillCostLabel.wrongDraft. Both built readings are prepared.
  (let [built ["Show true" (assoc fixture/pass :cost :low :hole-id "A"
                                  :author "worker" :artifact-revision "built")]
        levelled (assoc-in answer [:parts 0 :built] built)
        bare (update-in levelled [:parts 0 :built 1] dissoc :cost)]
    (doseq [[p q] [[levelled bare] [bare levelled]]]
      (let [before (assoc-in drafted [:trail (dec (count (:trail drafted))) 3 0] (split/draft p))]
        (is (= (update before :trail conj [:rejected review :wrong-draft [:review q]])
               (move/apply written-view before review [:review q])))))))

(deftest split-moves-at-todays-beliefs
  (doseq [[v saved action reply]
          [[view refused-on-list ask fixture/none-answer]
           [view denied fixture/writing [:supply [(fixture/draft q)]]]
           [written-view sent ask proposals]
           [written-view drafted review [:review answer]]
           [written-view drafted review [:review (assoc answer :review nil)]]
           [view fixture/typed fixture/fill fixture/report]]]
    (fixture/same-written (move/apply v saved action reply)
                          (move/apply v saved action reply (fixture/today-attempt-beliefs saved)))))

(defn- passing-part [saved id]
  (let [row (click/find-row saved id)]
    [:fill (get-in row [:hole :typing :statement])
     (assoc fixture/pass :hole-id id :artifact-revision "later")
     (click/assumed saved row) nil]))

(deftest scored-prior-before-restoration
  ;; LifecycleClick.fillAtPrior, exercised through the existing two-part split.
  (let [a (move/apply written-view accepted [:attempt-fill "A"] (passing-part accepted "A") {"A" 51/110})
        b (move/apply written-view a [:attempt-fill "B"] (passing-part a "B") {"B" 51/110})
        prior-on-row (update-in a [:mission :rows]
                                (fn [rows] (mapv #(if (= "B" (get-in % [:hole :id]))
                                                    (assoc % :belief 51/110)
                                                    %) rows)))]
    (is (= [51/110 459/518] (subvec (peek (:trail a)) 3 5)))
    (is (= 459/518 (:belief (click/find-row a "A"))))
    (is (= [51/110 459/518] (subvec (peek (:trail b)) 3 5)))
    (is (click/delivered b))
    (is (= :filled (get-in (click/find-row b "initial") [:hole :typing :kind])))
    (fixture/same-written (move/apply written-view prior-on-row [:attempt-fill "B"] (passing-part a "B"))
                          b)))
