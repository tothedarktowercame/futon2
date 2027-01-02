(ns futon2.aif.wm.lifecycle-skim-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-skim :as skim]
            [futon2.aif.wm.lifecycle-click-test :as local]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-test :as parts]
            [futon2.aif.wm.lifecycle-split-move-test :as division]
            [futon2.aif.wm.lifecycle-start-test :as start]
            [futon2.aif.wm.selection-feasibility :as feasibility]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as w]
            [futon2.aif.wm.selection-feasibility-test :as ex]))

(def question (skim/question-key "a" "hash"))
(defn note [answer failure refusal]
  [:skim {:key question :failure failure :refusal refusal :reply {:answer answer}}])

(deftest lastFailureSkim
  (is (= ["a" [:only-what-can-start-now
               "is there an open, useful part of this mission that can be started now without a person?"]
          "hash"] question))
  (is (nil? (skim/last-failure {:trail [(note :no nil nil)]})))
  (is (= 1 (skim/last-failure
            {:trail [ex/passed [:returned [] false] [:operator-answer 1 "yes" "r" true []]
                     (note :no 1 nil)]})))
  (is (= 2 (skim/last-failure {:trail [ex/failed ex/passed ex/report]}))))

(deftest failureOfRow
  (let [again (assoc ex/failed 3 1/10)
        other (assoc-in ex/report [1 :row] "B")
        trail [ex/failed (note :no 0 nil) again other]]
    (is (= 1/2 (click/before-failures "initial" trail)))
    (is (= 2 (skim/row-failure {:trail trail} "initial")))
    (is (= 3 (skim/row-failure {:trail trail} "B")))
    (is (nil? (skim/row-failure {:trail (conj trail ex/passed)} "initial")))
    (is (nil? (skim/row-failure
               {:trail (conj trail [:operator-answer 3 "yes" "r" true ["initial"]])} "initial")))
    (is (= 2 (skim/row-failure
              {:trail (conj trail [:operator-answer 3 "yes" "r" true ["B"]])} "initial")))))

(deftest spent-noThird-changedQuestion
  (let [first-read (note :cannot-tell nil nil)
        after {:trail [first-read ex/failed]}
        both {:trail [first-read ex/failed (note :yes 1 nil) ex/report]}]
    (is (skim/can-read? {:trail [(note :no nil :wrong-hash)]} question))
    (is (not (skim/can-read? {:trail [first-read]} question)))
    (is (skim/can-read? after question))
    (is (skim/consumed? both question false))
    (is (skim/consumed? both question true))
    (is (not (skim/can-read? both question)))
    (is (skim/can-read? both (skim/question-key "a" "other")))))

(def layer-one {:before 2/3 :if-yes {:lo 1/10 :hi 1/9} :if-no {:lo 1/2 :hi 2/3}
                :price {:lo 1/40 :hi 1/30} :tied [["a" 1]] :rank 1})

(defn skim-reply [hash]
  {:answer :yes :text-hash hash :passage {:start-byte 0 :end-byte 4}
   :reader "reader" :judge "judge" :receipt "receipt" :row nil
   :words "" :disagreed nil})

(defn saved-yes [id hash]
  [:skim (assoc layer-one :key (skim/question-key id hash) :failure nil :refusal nil
                :raised nil :reply (skim-reply hash))])

(deftest before-start
  ;; WholeClick.beforeStart and LifecycleClick.begun at 27417f110c.
  (let [input (first start/fixtures)
        fresh (click/fresh input :unit)
        with-one (skim/save-reading fresh local/view (skim-reply "hash") layer-one)
        with-two (skim/save-reading with-one local/view (skim-reply "hash") layer-one)
        with-answer (click/append-passive with-one [:operator-answer 0 "No" "r" false []])
        judged local/judged-list
        listed (:saved (click/resume input nil nil judged))]
    (is (false? (click/begun? nil)))
    (is (true? (click/begun? fresh)))
    (doseq [saved [with-one with-two with-answer]]
      (let [started (:saved (click/resume input nil saved judged))]
        (is (false? (click/begun? saved)))
        (is (= (:mission fresh) (:mission saved)))
        (is (= (:mission listed) (:mission started)))
        (is (= (conj (:trail saved) [:conditions judged]) (:trail started)))
        (is (true? (click/begun? started)))
        (is (= {:saved saved}
               (click/resume input nil saved)
               (click/resume input nil saved (assoc judged :text-hash "old"))
               (click/resume input nil saved {})))
        (is (= {:saved started} (click/resume input nil started parts/conditions)))))
    (let [with-list (assoc w/input :conditions {"a" judged} :saved {"a" with-one})]
      (is (nil? (whole/start-issue with-list "a")))
      (is (= (conj (:trail with-one) [:conditions judged])
             (get-in (whole/decide with-list) [:before :trail])))
      (is (= :already-saved (whole/start-issue (assoc with-list :saved {"a" fresh}) "a"))))))

(deftest skim-list-source
  ;; LifecycleSplit.conditionSource. Prefer the actual index over zero.
  (let [entry (saved-yes "a" "hash")
        saved (update division/sent :trail #(into [entry] %))
        row (click/find-row saved "initial")
        cite #(split/source-text saved row "Name required." [:condition % 0])
        proposal (-> division/answer
                     (assoc :source {true [:condition 1 0]})
                     (assoc-in [:fit 0 :cite true] {:start-byte 0 :end-byte 4}))
        reply (fn [p] (split/ask-reply division/written-view saved "initial" [(split/draft p)]))]
    (is (= parts/conditions (split/parent-statement saved row)))
    (is (= "Name" (cite 1)))
    (is (nil? (cite 0)))
    (is (= :proposals (first (reply proposal))))
    (is (= :rejected (first (reply (assoc proposal :source {true [:condition 0 0]})))))
    (let [intervening (update division/sent :trail #(into [entry [:rejected local/fill :wrong-action :nothing]] %))]
      (is (nil? (split/parent-statement intervening row)))
      (is (nil? (split/source-text intervening row "Name required." [:condition 2 0]))))))

(deftest skim-in-worker-history-and-answer-suffix
  ;; SelectionFeasibilityClicks.Answer.recovered and LifecycleClick.mayAnswer.
  (let [failed (click/apply local/view w/typed local/fill (w/misses nil nil local/fill))
        entry (saved-yes "a" "hash")
        explained (assoc (get entry 1) :failure 2 :raised [2 1/10 1/2])
        raised [:skim (assoc explained :reply
                             (assoc (:reply explained) :row "initial"
                                    :words "The checker can now be run on this passage."))]
        other (assoc-in raised [1 :reply :row] "other")
        prior (click/append-return failed [["initial" [:not-better]]] true)
        quiet (click/append-passive prior entry)
        answered (click/answer quiet 3 "Yes" "ticket" true)
        saved (-> failed
                  (assoc-in [:mission :rows 0 :belief] 1/2)
                  (update :trail into [entry raised other]))
        row (click/find-row saved "initial")
        again (click/apply local/view saved local/fill
                           (assoc-in (w/misses nil nil local/fill) [2 :artifact-revision] "next"))]
    (is (= [(get-in failed [:trail 2]) raised] (click/worker-history saved row)))
    (is (= 1/2 (click/prior saved local/fill)))
    (is (= 1/10 (click/prior again local/fill)))
    (is (= (:trail quiet) (pop (:trail answered))))
    (is (= [:operator-answer 3 "Yes" "ticket" true ["initial"]] (peek (:trail answered))))
    (is (= 1/2 (click/prior answered local/fill)))
    (is (nil? (click/answer-target quiet 4)))
    (is (= quiet (click/answer quiet 4 "Wrong target" "ticket" true)))
    (is (= [["initial" [:not-better]]]
           (click/answer-target (click/append-passive failed entry) 2)))))

(defn- decision-without-save [decision]
  (-> decision (update :decision dissoc :saved) (update-in [:decision :plan] dissoc :saved)))

(deftest quiet-skim
  ;; WholeClick.quietSkim. The decision also echoes its save for replay.
  (doseq [[saved supply] [[w/fresh []] [w/fitted [(w/pattern-for "a")]] [w/typed []]]]
    (let [entry (saved-yes "a" "hash")
          next (click/append-passive saved entry)
          trail (:trail saved)]
      (is (= (:mission saved) (:mission next)))
      (is (= (click/actions local/view saved) (click/actions local/view next)))
      (is (= (decision-without-save (whole/plan saved local/view supply))
             (decision-without-save (whole/plan next local/view supply))))
      (is (= (click/delivered saved) (click/delivered next)))
      (is (= (click/before-failures "initial" trail) (click/before-failures "initial" (:trail next))))
      (is (= (click/previous-bare? trail) (click/previous-bare? (:trail next))))
      (is (= (click/judgments trail) (click/judgments (:trail next))))
      (is (= [] (split/mentioned entry)))
      (is (= {:value :passing-witness :kind :skim} (feasibility/observation entry))))))

(deftest saved-skim-raises-failed-row
  ;; SelectionFeasibilityClicks.Answer.recovered at 27417f110c.
  (let [failed (click/apply local/view w/typed local/fill (w/misses nil nil local/fill))
        reply (assoc (skim-reply "hash") :row "initial"
                     :words "The checker can now be run on this passage.")
        supplied (assoc layer-one :key [] :failure 99 :refusal :wrong-hash :raised [99 0 1])
        save (skim/save-reading failed local/view reply supplied)
        entry (peek (:trail save))
        note (second entry)
        again (click/apply local/view save local/fill
                           (assoc-in (w/misses nil nil local/fill) [2 :artifact-revision] "second"))]
    (is (= (:trail failed) (pop (:trail save))))
    (is (= (merge layer-one {:key question :failure 2 :refusal nil :reply reply
                            :raised [2 1/10 1/2]})
           note))
    (is (= 1/2 (click/prior save local/fill)))
    (is (= [(peek (:trail failed)) entry] (click/worker-history save (click/find-row save "initial"))))
    (is (= 1/10 (click/prior again local/fill)))
    (is (= {:kind :skim :value :passing-witness} (feasibility/observation entry)))
    (let [row-b (assoc-in (click/find-row failed "initial") [:hole :id] "B")
          second-failure (assoc-in (peek (:trail failed)) [2 :hole-id] "B")
          pair (-> failed
                   (update-in [:mission :rows] conj row-b)
                   (update :trail conj second-failure))
          saved (skim/save-reading pair local/view reply layer-one)]
      (is (= [3 [2 1/10 1/2]]
             ((juxt :failure :raised) (second (peek (:trail saved))))))
      (is (= 1/10 (:belief (click/find-row saved "B")))))
    (let [second-failure (assoc (peek (:trail failed)) 3 1/10 4 1/82)
          two (-> failed (update :trail conj second-failure) (assoc-in [:mission :rows 0 :belief] 1/82))
          saved (skim/save-reading two local/view reply layer-one)]
      (is (= [3 1/82 1/10] (get-in saved [:trail 4 1 :raised]))))))

(deftest explain-failed-row
  ;; WholeClick.failureExplanation even where advanceRow is none.
  (let [failed (click/apply local/view w/typed local/fill (w/misses nil nil local/fill))
        states [failed
                (assoc-in failed [:mission :rows 0 :hole :resolver] {:kind :operator})
                (assoc-in failed [:mission :rows 0 :scope] :set-aside)
                (assoc-in failed [:mission :rows 0 :hole :typing :kind] :filled)]
        reply (assoc (skim-reply "hash") :row "initial" :words " \t\r\n")]
    (doseq [start states]
      (let [save (skim/save-reading start local/view reply layer-one)
            entry (peek (:trail save))
            note (second entry)]
        (is (= [:missing-explanation nil] ((juxt :refusal :raised) note)))
        (is (= (:mission start) (:mission save)))
        (is (= (click/actions local/view start) (click/actions local/view save)))
        (is (nil? (feasibility/observation entry)))))
    (doseq [start (rest states)]
      (let [saved (skim/save-reading start local/view (assoc reply :words "Ready now") layer-one)]
        (is (= (:mission start) (:mission saved)))
        (is (= [nil nil] ((juxt :refusal :raised) (second (peek (:trail saved))))))))
    (doseq [r [(assoc reply :answer :no) (assoc reply :answer :cannot-tell :words "Uncertain") (assoc reply :row "other")]]
      (let [saved (skim/save-reading failed local/view r layer-one)]
        (is (= [nil nil] ((juxt :refusal :raised) (second (peek (:trail saved))))))))
    ;; These are whitespace to Character.isWhitespace, outside Lean's four.
    (doseq [words ["\u000B" "\f" "\u2003"]]
      (is (= [2 1/10 1/2]
             (get-in (skim/save-reading failed local/view (assoc reply :words words) layer-one)
                     [:trail 3 1 :raised]))))))

(deftest skim-refusals-and-question-periods
  (let [reply (skim-reply "hash")
        write #(skim/save-reading %1 local/view %2 layer-one)
        note #(second (peek (:trail %)))
        refused (write w/fresh (assoc reply :text-hash "old" :passage {:start-byte 0 :end-byte 100}
                                       :reader "" :receipt ""))
        outside (write w/fresh (assoc reply :passage {:start-byte 0 :end-byte 100} :reader "" :receipt ""))
        single-seat (write w/fresh (assoc reply :judge (:reader reply) :receipt ""))
        missing (write w/fresh (assoc reply :receipt ""))
        first-ok (write refused (assoc reply :answer :cannot-tell))
        failed (update first-ok :trail conj ex/failed)
        second-ok (write failed (assoc reply :answer :no))
        later (update second-ok :trail conj ex/report)
        old-yes (write later (assoc reply :row "initial"))]
    (is (= [:wrong-hash :outside-text :not-independent :missing-receipt nil nil :already-read]
           (mapv (comp :refusal note) [refused outside single-seat missing first-ok second-ok old-yes])))
    (is (= [nil 2 4] (mapv (comp :failure note) [first-ok second-ok old-yes])))
    (is (= 2 (skim/last-failure second-ok)))
    (is (nil? (:refusal (note (skim/save-reading later (assoc local/view :text-hash "changed")
                                                (assoc reply :text-hash "changed") layer-one)))))
    (is (nil? (:refusal (note (write w/fresh (assoc reply :receipt " "))))))))

(deftest skim-reply-carrier-and-disagreement
  (let [reply (skim-reply "hash")
        bare (assoc reply :answer :cannot-tell)
        disagree {:answer :yes :judge-words "I found no supporting passage."}
        write #(skim/save-reading w/fresh local/view % layer-one)
        state (write bare)
        marked (write (assoc bare :disagreed disagree))]
    (is (= state (assoc-in marked [:trail 0 1 :reply :disagreed] nil)))
    (is (not (skim/can-read? marked question)))
    (doseq [malformed [(dissoc reply :disagreed) (assoc reply :extra true)
                       (assoc reply :disagreed disagree)
                       (assoc bare :answer :no :disagreed disagree)
                       (assoc bare :disagreed (assoc disagree :extra true))
                       (assoc bare :disagreed {:answer :yes})
                       (assoc reply :passage {:start-byte -1 :end-byte 4})
                       (assoc reply :passage {:start-byte 1/2 :end-byte 4})
                       (assoc reply :receipt nil)]]
      (is (= {:refusal :malformed-skim-reply} (write malformed))))))

(deftest utf8-span-bounds
  ;; Raw byte bounds, not UTF-16 counts or code-point boundaries.
  (doseq [text ["a" "é" "€" "😀" "aé€😀\n" "\u007F\u0080\u07FF\u0800\uD7FF\uE000\uFFFF"
                "\uD800" "\uDC00" "\uD800A" "é😀😀€"]]
    (let [n (alength (.getBytes ^String text java.nio.charset.StandardCharsets/UTF_8))
          reply (skim-reply "hash")
          refusal (fn [start end]
                    (get-in (skim/save-reading w/fresh (assoc local/view :text text)
                                               (assoc reply :passage {:start-byte start :end-byte end})
                                               layer-one)
                            [:trail 0 1 :refusal]))]
      (is (= n (#'skim/utf8-size text)) (pr-str text))
      (is (nil? (refusal (dec n) n)))
      (is (= :outside-text (refusal 0 (inc n))))
      (is (= :outside-text (refusal n n))))))

(deftest cost-counts-stay-outside-the-skim-save
  (let [with-counts (assoc w/fresh :current {:costs {:attempt-fill {:low 1}} :learned nil})
        reply (skim-reply "hash")]
    (is (= (skim/save-reading w/fresh local/view reply layer-one)
           (skim/save-reading with-counts local/view reply layer-one)))))
