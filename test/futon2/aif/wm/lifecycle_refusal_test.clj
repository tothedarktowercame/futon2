(ns futon2.aif.wm.lifecycle-refusal-test
  "Prepared failures. The Lean comparisons are total. Only the test
   substitutes an unseparated comparison for the certified one."
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-test :as parts]
            [futon2.aif.wm.lifecycle-split-move :as split-move]
            [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.plan-next-move :as next-move]
            [futon2.aif.wm.plan-typing-choice :as plan]))

(defn dependent-save []
  (let [row (click/find-row ex/typed "initial")
        other (assoc-in row [:hole :id] "other")
        earlier (assoc-in row [:hole :id] "earlier")
        last (assoc row :needs ["other" "earlier" "other"])]
    (-> ex/typed
        (assoc-in [:mission :rows] [earlier other last])
        (assoc-in [:mission :want-of] {"earlier" #{0} "other" #{1} "initial" #{:unit}})
        (assoc :trail [[:length-reached 4 false false [] false]]))))

(defn undecided [_ id]
  {:refusal [:unseparated-attempt id]})

(def old-writing
  [:written {:row "other" :text-hash "old" :patterns [(:pattern ex/alt)]}])
(def old (assoc ex/fitted :trail [old-writing (first (:trail ex/fitted))]))
(def missing {:refusal [:missing-pattern-writer 0]})

(defn public-results []
  ;; These are the six outer boundaries compared with C80, by value and print.
  (let [saved (dependent-save)]
    [(with-redefs [click/beats undecided]
       [(click/menu saved (constantly false) (constantly []))
        (click/actions ex/view saved)
        (click/answer-target saved 0)
        (click/answer saved 0 "yes" "receipt" true)
        (click/apply ex/view saved ex/fill ex/passing)
        (move/reasons saved)
        (move/decide-move ex/view saved [] 4)])
     [(click/menu old (constantly false) #(click/offer ex/view old %))
      (click/actions ex/view old)
      (click/apply ex/view old ex/fitting ex/fit-reply)
      (move/reasons old)
      (move/decide-move ex/view old [ex/p] 4)]]))

(deftest boundaries-and-first-refusal
  (let [saved (dependent-save)
        need (undecided saved "other")
        first-row (undecided saved "earlier")
        [dependent writer] (public-results)]
    (is (= [need need first-row first-row {:build-error (:refusal need) :saved saved}
            first-row need]
           dependent))
    (is (= [missing missing {:build-error (:refusal missing) :saved old} missing missing] writer))
    (with-redefs [click/beats (fn [s id] (if (= id "other") (undecided s id) true))]
      (is (= need (click/answer-target saved 0)))
      (is (= need (click/answer saved 0 "yes" "receipt" true))))
    (with-redefs [click/beats undecided]
      (let [row (click/find-row saved "initial")]
        (is (= need (click/assumed saved row)))
        (is (= need (click/waiting-needs saved row)))
        (is (= need (click/can-fill? saved row "initial")))
        (is (= need (move/why saved row)))
        (is (= need (click/worker-ready? ex/view saved row)))
        (is (= need (split/can-ask? ex/view saved row)))
        (is (= need (split/ask-now? ex/view saved row)))
        (is (= need (split/split-offers ex/view saved row)))
        (is (= need (next-move/extra ex/view saved)))
        (is (= [:plan (:refusal need)] (:refusal (next-move/choose ex/view saved 4))))
        (is (= need (:plan (next-move/decision-settings ex/view saved 4 false))))
        (is (= need (split/draft-batch? ex/view saved row [])))
        (is (= need (split/ask-reply ex/view saved "initial" [])))
        (is (= need (split-move/apply ex/view saved [:ask-split "initial"] ex/none-answer)))
        (is (false? (click/can-fill? saved row "unknown")))
        (is (= :wrong-row (get-in (click/apply ex/view saved [:attempt-fill "other"] ex/passing)
                                  [:trail 1 2])))))
    (let [original click/can-fill?]
      (with-redefs [click/can-fill? (fn [s r id] (if (= id "initial") need (original s r id)))]
        (is (= need (click/answer-target saved 0)))
        (is (= need (click/answer saved 0 "yes" "receipt" true)))))
    (with-redefs [next-move/extra (constantly need)]
      (is (= [:plan (:refusal need)] (:refusal (next-move/choose ex/view ex/fresh 4))))
      (is (= need (:plan (next-move/decision-settings ex/view ex/fresh 4 false)))))
    (let [calls (atom [])]
      (with-redefs [click/beats (fn [_ id] (swap! calls conj id) (undecided saved id))]
        (is (= need (click/actions ex/view saved)))
        (is (= ["other"] @calls))))))

(deftest assumptions-checked-before-equality
  ;; Isolate the last check: can-fill? reads its own comparison first.
  (let [saved (dependent-save)
        row (click/find-row saved "initial")
        refusal (undecided saved "other")
        failure {:build-error (:refusal refusal) :saved saved}]
    (with-redefs [click/assumed (constantly refusal)]
      (is (= failure (click/apply ex/view saved ex/fill ex/passing)))
      (is (= {:error (:refusal refusal) :saved saved}
             (move/step ex/view saved ex/fill ex/passing)))
      (is (= failure (click/apply ex/view saved ex/fill
                                  [:not-done {:row "initial" :statement "proposal" :worker "worker"
                                              :reason "why" :receipt "one" :assumptions []}])))
      (is (= :invalid-fill
             (get-in (click/apply ex/view saved ex/fill (assoc ex/passing 1 "wrong")) [:trail 1 2]))))
    (with-redefs [click/waiting-needs (constantly refusal)]
      (is (= refusal (click/can-fill? saved row "initial")))
      (is (= refusal (move/why saved row))))
    (with-redefs [click/can-fill? (constantly refusal)]
      (is (= refusal (move/why saved row)))
      (is (= failure (click/apply ex/view saved ex/fill ex/passing)))
      (is (= refusal (click/answer saved 0 "yes" "receipt" true)))
      (is (= refusal (click/actions ex/view saved))))))

(deftest old-writer-cannot-be-a-judgment
  (let [row (click/find-row old "initial")
        key (:pattern ex/p)
        hash (second key)
        alias (assoc-in ex/view [:library 0 :writer] "judge")]
    (is (= missing (click/written-by? old hash "judge")))
    (is (= missing (click/may-judge? ex/view old hash "judge")))
    (is (false? (click/may-judge? alias old hash "judge")))
    (is (= missing (click/fit-notes ex/view old row)))
    (is (= missing (click/fits-in-hand ex/view old row)))
    (is (= missing (click/in-hand-parts ex/view old row)))
    (is (= missing (click/full-note ex/view old row key)))
    (is (= missing (click/offer ex/view old row)))
    (is (= missing (click/may-split? ex/view old row)))
    (is (= missing (click/held-fit? ex/view old "initial" ex/p "proposal")))
    (is (= missing (click/record-fit ex/enlarged "initial" old [ex/alt "proposal" click/fit-yes])))
    (is (= missing (move/lacking-list? old row)))
    (is (= missing (move/why old row)))
    (is (= missing (plan/mission-entries ex/view old [ex/typing [:fit-row "other"] :stop])))
    (is (= {:error (:refusal missing)}
           (split/eligibility {:saved (assoc (:saved parts/initial) :trail [old-writing])} parts/plan)))
    (with-redefs [click/actions (constantly [ex/typing :stop])]
      (is (= missing (move/catalogue ex/view old [ex/p])))
      (is (= missing (plan/forecast ex/view old))))
    (with-redefs [click/save-error (constantly nil)]
      (is (= missing (click/apply ex/view old ex/typing ex/accept)))
      (is (= missing (click/apply ex/enlarged old ex/fitting [:fit [[ex/alt "proposal" click/fit-yes]]]))))))

(deftest no-draft-from-a-refusal
  ;; The ordinary save check catches old writers before eligibility.
  ;; Isolate the later reader with a refusal on the writer lookup only.
  (let [ledger parts/initial
        saved (:saved ledger)
        proposal (assoc parts/plan :name "draft")
        draft (split/draft proposal)
        view {:text (:text proposal) :text-hash "hash"
              :library [(ex/listing (:pattern (first (:fit proposal))))]}
        row (click/find-row saved "initial")
        pending (assoc saved :trail [[:proposals "initial" "hash" [draft]]])]
    (with-redefs [click/written-by? (constantly missing)
                  split/can-ask? (constantly true)]
      (is (= missing (split/eligibility ledger proposal)))
      (is (= missing (split/accepts? ledger proposal)))
      (is (= missing (split/split-row ledger proposal)))
      (is (= missing (split/draft-ok? view saved row draft)))
      (is (= missing (split/draft-batch? view saved row [draft])))
      (is (= missing (split/ask-reply view saved "initial" [draft])))
      (is (= missing (split-move/apply view saved [:ask-split "initial"] [:proposals [draft]])))
      (is (= missing (split/review-reply view pending "initial" "draft" proposal))))
    (with-redefs [split/can-ask? (constantly missing)]
      (is (= missing (split/review-reply view pending "initial" "draft" proposal))))))
