(ns futon2.aif.wm.click-dispatch-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.click-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-click-test :as local]
            [futon2.aif.wm.lifecycle-naming :as naming]
            [futon2.aif.wm.lifecycle-skim-test :as skim-fixture]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.mission-survivors :as survivors]
            [futon2.aif.wm.saved-name :as name]
            [futon2.aif.wm.saved-name-test :as saved]
            [futon2.aif.wm.selection-naming :as names]
            [futon2.aif.wm.selection-naming-test :as naming-fixture]
            [futon2.aif.wm.selection-skim :as skim]
            [futon2.aif.wm.selection-skim-test :as field-fixture]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as fixture]))

(defn- snapshot [input]
  (let [raw (:raw input)
        ids (get-in raw [:pub :candidates])]
    (assoc input
           :text (into {} (map (fn [id] [id ((:text input) id)])) ids)
           :view (into {} (map (fn [id] [id ((:view input) id)])) ids)
           :fact (into {} (map (fn [id] [id ((:fact input) id)])) ids)
           :raw (-> raw
                    (assoc :relation (into {} (map (fn [id] [id ((:relation raw) id)])) ids)
                           :stated #{} :promised #{} :store {})
                    (dissoc :kernel)))))

(defn- quiet-reply []
  (assoc (skim-fixture/skim-reply "hash") :answer :cannot-tell))

(defn- named-request []
  (let [input (snapshot naming-fixture/before)]
    [input (dispatch/after-readings (dispatch/begin input))]))

(defn- finding []
  [:none-stated {:reading fixture/reading :proposer "author" :receipt "finding receipt"}])

(defn- work-record [input handoff]
  (let [ordinary (:ordinary handoff)
        done (whole/click (:input handoff) (constantly :nothing))]
    (when (= :work (:kind ordinary))
      (is (seq (get-in ordinary [:row :link]))))
    (dispatch/dispatch-record input handoff done)))

(deftest unnamed-winner-remains-in-wide-selection
  ;; WholeClickSkim.nameFirst and WholeClickNaming.naming on the filed row.
  (let [[_ request] (named-request)]
    (is (= :naming (:kind request)))
    (is (= "b" (:id request) (get-in request [:wide :row :id])))
    (is (= :wide (get-in request [:wide :run :mission-list])))))

(deftest saved-name-precedes-the-questions-and-work
  ;; WholeClickSkim.NamedExample.namedWork and onePerMission.
  (let [input (snapshot naming-fixture/later)
        begun (dispatch/begin input)
        read (dispatch/take-reading begun (quiet-reply))
        handoff (dispatch/after-readings read)
        record (work-record input handoff)
        final-save (get-in record [:store "b"])]
    (is (= saved/named-b (get-in begun [:input :raw :roster 2])))
    (is (= #{"b"} (:left begun)))
    (is (empty? (:left read)))
    (is (= ["b"] (mapv :id (:history read))))
    (is (= [:naming :skim] (mapv first (get-in read [:input :saved "b" :trail]))))
    (is (= "b" (get-in handoff [:ordinary :row :id]) (get-in record [:work :record :id])))
    (is (= :ordinary (get-in record [:work :record :run :mission-list])))
    (is (= saved/link (get-in final-save [:mission :entry :link])))
    (is (= [:skim (get-in read [:history 0 :note])] (get-in final-save [:trail 1])))
    (is (= {:valid? true :failures #{}} (dispatch/check-naming input record)))
    (is (contains? (:failures (dispatch/check-naming input [] nil record)) :replies))
    (is (contains? (:failures (dispatch/check-naming input [(assoc (quiet-reply) :words "other")] nil record))
                  :history))
    (is (contains? (:failures (dispatch/check-naming input (update-in record [:work :store "b" :trail] conj [:extra])))
                  :work))))

(deftest naming-is-the-entire-turn
  ;; WholeClickSkim.NamedExample.namingClick and onlyNaming,
  ;; WholeClickNaming.Turn.storeAt and otherStore.
  (let [[input request] (named-request)
        proposal [:propose saved/answer]
        record (with-redefs [whole/click (fn [& _] (throw (ex-info "Unexpected work seat" {})))]
                 (dispatch/dispatch-record input request proposal))
        turn (:turn record)]
    (is (= :naming (:kind request) (:kind record)))
    (is (= "b" (:id request) (:id turn)))
    (is (= saved/judged (:answer turn)))
    (is (= saved/saved-b (:last turn) (:closed turn) (get-in record [:store "b"])))
    (is (not (contains? request :ordinary)))
    (is (not (contains? record :work)))
    (is (= (:saved input) (dispatch/turn-store-at turn 0) (dispatch/checkpoint record 0)))
    (is (= (:store record) (dispatch/turn-store-at turn 4) (dispatch/checkpoint record 4)))
    (is (= (get-in input [:saved "a"]) (get-in record [:store "a"])))
    (is (= {:valid? true :failures #{}} (dispatch/check-naming input record)))
    (is (contains? (:failures (dispatch/check-naming input [] (finding) record)) :proposal))
    (is (contains? (:failures (dispatch/check-naming input (update-in record [:store "b" :trail] conj [:extra])))
                  :store))))

(deftest purpose-return-can-be-answered-and-other-work-continues
  ;; NamedExample.purposeReturn, anotherMission and operatorWork.
  (let [[input request] (named-request)
        record (dispatch/dispatch-record input request (finding))
        pending (get-in record [:store "b"])
        open-a (assoc (snapshot fixture/input) :saved {"b" pending})
        ready (dispatch/after-readings (assoc (dispatch/begin open-a) :left #{}))
        worked (work-record open-a ready)
        reopened (naming/answer-purpose fixture/b pending 1 saved/benefit "owner receipt")
        answered (assoc-in input [:saved "b"] reopened)
        after (dispatch/after-readings (assoc (dispatch/begin answered) :left #{}))]
    (is (= [saved/states-none saved/purpose-return] (:trail pending)))
    (is (= 1 (:awaiting-purpose record) (dispatch/waiting-count input record)))
    (is (= "a" (get-in worked [:work :record :id])))
    (is (= 1 (:awaiting-purpose worked)))
    (is (= pending (get-in worked [:store "b"])))
    (is (= saved/link (get-in reopened [:mission :entry :link])))
    (is (= "b" (get-in after [:ordinary :row :id])))
    (is (= :work (:kind after)))
    (is (= 0 (:awaiting-purpose (work-record answered after))))))

(deftest rejected-or-repeated-names-leave-the-purpose-answerable
  ;; NamedExample.stillAnswerable and otherQuestion. The second naming
  ;; turn has the re-selection premise, supplied by the existing request.
  (let [[input request] (named-request)
        bad (assoc saved/answer :benefit "other" :verdict :not-stated)
        denied (dispatch/dispatch-record input request [:propose bad])
        refused (get-in denied [:store "b"])
        another (dispatch/naming-turn (assoc request :before refused :store (:store denied))
                                      [:propose saved/answer])
        purpose (dispatch/dispatch-record input request (finding))
        available (get-in purpose [:store "b"])
        later (dispatch/naming-turn (assoc request :before available :store (:store purpose)) [:propose bad])
        repeated (dispatch/naming-turn (assoc request :before (:closed later) :store (dispatch/turn-store-at later 4))
                                       [:propose bad])
        answered (naming/answer-purpose fixture/b (:closed repeated) 1 saved/benefit "receipt")]
    (is (= [:naming :length-reached] (mapv first (:trail refused))))
    (is (= :not-stated (get-in denied [:turn :why])))
    (is (= saved/link (get-in another [:closed :mission :entry :link])))
    (is (= :repeat-name (:why repeated)))
    (is (nil? (:answer repeated)))
    (is (= 1 (name/open-purpose fixture/b (:closed repeated))))
    (is (= saved/link (get-in answered [:mission :entry :link])))
    (is (false? (lifecycle/begun? answered)))
    (is (nil? (name/open-purpose fixture/b answered)))))

(deftest budget-and-candidate-lists
  ;; BudgetExample.widerStops and RankExample.different. The latter is a
  ;; wide pick of a named mission, but no ordinary pick.
  (let [limited (assoc-in (snapshot fixture/input) [:raw :budget] 39)
        handoff (dispatch/after-readings (assoc (dispatch/begin limited) :left #{}))
        a (assoc fixture/a :rank nil :facts [:not-ready 0 1] :extra [false false true false])
        b (assoc fixture/b :rank 1 :kind [:single "y"] :link "y")
        c (assoc fixture/b :id "c" :rank 0)
        wide-input (-> (field-fixture/field [a b c])
                       (assoc-in [:raw :relation] (constantly :focus)))
        budget (survivors/work (run/code (:account (run/dispose (:raw wide-input) :wide))))
        mixed (assoc-in (snapshot wide-input) [:raw :budget] budget)
        other (dispatch/after-readings (assoc (dispatch/begin mixed) :left #{}))]
    (is (= [:over-budget 120 39] (get-in handoff [:wide :run :record :outcome :refusal])))
    (is (= "a" (get-in handoff [:ordinary :row :id])))
    (is (= :ordinary (get-in handoff [:ordinary :run :mission-list])))
    (is (= :wide (get-in handoff [:wide :run :mission-list])))
    (is (= "a" (get-in other [:wide :row :id])))
    (is (= :no-mission (get-in other [:ordinary :kind])))
    (is (= :no-mission (get-in (work-record mixed other) [:work :record :kind])))))

(deftest a-mixed-list-keeps-the-judged-list-for-ordinary-work
  ;; Prepared mixed field. The initial action is the same; the ordinary
  ;; save is started from the judged conditions rather than the fact.
  (let [input (assoc (snapshot fixture/input) :conditions {"a" local/judged-list})
        handoff (dispatch/after-readings (assoc (dispatch/begin input) :left #{}))
        record (work-record input handoff)]
    (is (= "a" (get-in handoff [:wide :row :id]) (get-in handoff [:ordinary :row :id])))
    (is (= [] (get-in handoff [:wide :before :trail])))
    (is (= [[:conditions local/judged-list]] (get-in handoff [:ordinary :before :trail])))
    (is (= :conditions (get-in record [:work :record :trace :moves 0 :before :trail 0 0])))
    (is (= local/fitting (get-in handoff [:ordinary :action])))))

(deftest tied-questions-clear-the-draw-for-both-decisions
  ;; Prepared exact price and rank tie. Both runs get the handoff's nil draw.
  (let [input (assoc-in (snapshot field-fixture/pair) [:raw :draw] 1/2)
        begun (dispatch/begin input)
        round (skim/skim-next (:input begun) (:left begun))
        handoff (dispatch/after-readings begun)]
    (is (= ["a" "b"] (mapv :id (:tie round) (:tie handoff))))
    (is (nil? (get-in handoff [:input :raw :draw])))
    (is (= [:draw] (get-in handoff [:ordinary :run :record :outcome :refusal])
           (get-in handoff [:wide :run :record :outcome :refusal])))))

(deftest refused-readings-use-the-id-and-malformed-ones-do-not-write
  ;; WholeClickSkim.bounded and onePerMission on prepared refusals.
  (let [input (snapshot (field-fixture/field [fixture/a]))
        begun (dispatch/begin input)
        rejected (dispatch/take-reading begun (assoc (quiet-reply) :text-hash "old"))
        note (get-in rejected [:history 0 :note])]
    (is (= {:refusal :malformed-skim-reply} (dispatch/take-reading begun {})))
    (is (= {} (get-in begun [:input :saved])))
    (is (= :wrong-hash (:refusal note)))
    (is (= [:skim note] (peek (get-in rejected [:input :saved "a" :trail]))))
    (is (= #{} (:left rejected)))
    (is (= {:refusal :no-open-question} (dispatch/take-reading rejected (quiet-reply))))
    (is (= :work (:kind (dispatch/after-readings rejected))))))

(deftest ordinary-work-uses-the-new-reading-and-the-old-fields
  ;; Prepared failed row that a yes restores. The score quoted with the
  ;; question is the failed row's score, while choice reads the new chance.
  (let [failed (lifecycle/apply local/view fixture/typed local/fill (fixture/misses nil nil local/fill))
        input (-> (field-fixture/field [fixture/a])
                  (assoc-in [:raw :relation] (constantly :focus))
                  (assoc-in [:saved "a"] (lifecycle/append-return failed fixture/reason true))
                  snapshot)
        begun (dispatch/begin input)
        fields (skim/skim-fields (:input begun) "a")
        yes (assoc (skim-fixture/skim-reply "hash") :row "initial"
                   :words "The checker can now be run on this passage.")
        read (dispatch/take-reading begun yes)
        handoff (dispatch/after-readings read)
        note (get-in read [:history 0 :note])]
    (is (= :no-mission (:kind (whole/decide input))))
    (is (= 2/11 (:before fields) (:before note)))
    (is (= 2/3 (get-in read [:history 0 :after])))
    (is (= fields (select-keys note (keys fields))))
    (is (= "a" (get-in handoff [:ordinary :row :id])))
    (is (= [:skim note] (peek (get-in handoff [:store "a" :trail]))))))

(deftest all-file-names-keep-the-ordinary-record
  ;; fileDispatch, unchangedDispatch and noWorkWithoutName, with skims spent.
  (let [input (-> (snapshot (field-fixture/field [fixture/a]))
                  (assoc-in [:saved "a"] (lifecycle/append-passive fixture/fresh
                                           (skim-fixture/note :cannot-tell nil nil))))
        handoff (dispatch/after-readings (dispatch/begin input))
        standalone (whole/click input (constantly :nothing))
        record (work-record input handoff)]
    (is (= [] (:history record)))
    (is (= standalone (:work record)))
    (is (= (pr-str standalone) (pr-str (:work record))))
    (is (seq (get-in handoff [:ordinary :row :link])))
    (is (:valid? (dispatch/check-naming input record)))))

(deftest waiting-count-is-given-the-file-roster
  ;; Observe the argument to the real awaiting rule while it reads the
  ;; new save. A handoff roster is not the file roster.
  (let [[input request] (named-request)
        roster (get-in input [:raw :roster])
        fake (assoc-in request [:input :raw :roster] [])
        observed (atom [])
        awaiting names/awaiting
        [finding named] (with-redefs [names/awaiting (fn [given]
                                                     (swap! observed conj (get-in given [:raw :roster]))
                                                     (awaiting given))]
                          [(dispatch/dispatch-record input fake (finding))
                           (dispatch/dispatch-record input fake [:propose saved/answer])])]
    (is (= [roster roster] @observed))
    (is (= 1 (:awaiting-purpose finding)))
    (is (= 0 (:awaiting-purpose named)))))

(deftest a-failed-decision-keeps-the-readings-and-ordinary-work
  ;; WholeClickNaming.naming: only a wide .work on an unnamed row names.
  ;; A wide error goes on to the ordinary click. Prepared inputs.
  (let [[input _] (named-request)
        stale (assoc-in input [:text "b" :content-sha256] "old")
        handoff (dispatch/after-readings (dispatch/begin stale))
        one (snapshot (field-fixture/field [fixture/a]))
        read (dispatch/take-reading (dispatch/begin one) (quiet-reply))
        lost (dispatch/after-readings (assoc-in read [:input :text "a" :content-sha256] "old"))
        wrong {:kind :outside-lean :lean-record? false :reason [:plan-refusal [:unseparated-attempt "initial"]]}]
    (is (= [:error [:stale-reading "b"]] ((juxt :kind :why) (:wide handoff))))
    (is (= :work (:kind handoff)))
    (is (= (whole/decide (:input handoff)) (:ordinary handoff)))
    ;; The ordinary choice fails after a question: its answer stays saved.
    (is (= [:work [:error [:stale-reading "a"]]] [(:kind lost) ((juxt :kind :why) (:ordinary lost))]))
    (is (= ["a"] (mapv :id (:history lost))))
    (is (= [:skim] (mapv first (get-in lost [:store "a" :trail]))))
    (let [record (dispatch/dispatch-record one lost (whole/click (:input lost) (constantly :nothing)))]
      (is (= :error (get-in record [:work :record :kind])))
      (is (= (:store lost) (:store record))))
    ;; No wide decision at all: stop, with the readings still in the result.
    (with-redefs [names/naming-choice (fn [_] {:decision wrong :naming? false :row nil})]
      (let [stopped (dispatch/after-readings read)]
        (is (= [:outside-lean (:reason wrong)] ((juxt :kind :reason) stopped)))
        (is (= (get-in read [:input :saved]) (:store stopped)))
        (is (= (:history read) (:history stopped)))
        (is (= stopped (dispatch/dispatch-record one stopped nil)))))))
