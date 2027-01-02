(ns futon2.aif.wm.lifecycle-retype-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as fixture]
            [futon2.aif.wm.lifecycle-part-refuted :as refuted]
            [futon2.aif.wm.lifecycle-part-refuted-test :as retired]
            [futon2.aif.wm.lifecycle-retype :as retype]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-test :as division]
            [futon2.aif.wm.plan-move :as move]))

(def id "initial")
(def old "proposal")
(def new-statement (str old "!"))
(def view fixture/enlarged)
(def supply [fixture/p fixture/alt])
(def typing fixture/typing-alt)
(def replacement [:typing fixture/alt new-statement "replacement" :adequate #{} ""])
(def expected {:row id :old old :position 3 :fit (:pattern fixture/alt) :statement new-statement})

(defn row [saved] (click/find-row saved id))

(defn failure [statement revision fault]
  [:fill statement (assoc fixture/mismatch :artifact-revision revision) []
   {:diagnosis {:fault fault :judge "judge" :receipt (str "diagnosis " revision)
                :words "The finding."}
    :rebuttal nil}])

(defn before-failure [patterns]
  (let [fitted (click/apply view fixture/fresh fixture/fitting [:fit patterns])]
    (click/apply view fitted fixture/typing fixture/accept)))

(def both [[fixture/p old click/fit-yes] [fixture/alt new-statement click/fit-yes]])
(def typed (before-failure both))

(defn failed-on [fault]
  (click/apply view typed fixture/fill (failure old "commit" fault)))

(def failed (failed-on :statement))

(deftest finding-and-candidates
  ;; Example.beliefs, openHere, approved, alternativeReady and workFault.
  (let [r (row failed)
        withdrawn (retype/withdraw failed id)
        work (failed-on :work)]
    (is (= 9/10 (click/typing-belief typed id) (click/typing-belief withdrawn id)
           (click/typing-belief work id)))
    (is (= 1/2 (click/typing-belief failed id)))
    (is (= 1/10 (click/prior failed fixture/fill)))
    (is (= (assoc-in failed [:mission :rows 0 :hole :typing] {:kind :untyped}) withdrawn))
    (is (= 3 (retype/finding view failed r)))
    (is (true? (retype/open-fault? view failed r)))
    (is (= [[fixture/alt new-statement]] (retype/candidates view failed r supply)))
    (is (retype/candidate? view failed r fixture/alt new-statement))
    (is (not-any? #{fixture/fitting} (click/actions view failed)))
    (is (nil? (retype/finding view work (row work))))
    (is (= [] (retype/candidates view work (row work) supply)))
    (is (= [] (retype/candidates view failed r [fixture/p])))
    (let [one (click/apply view (before-failure (second fixture/fit-reply)) fixture/fill
                           (failure old "commit" :statement))]
      (is (= [] (retype/candidates view one (row one) supply))))))

(deftest omitted-diagnosis-does-not-open-a-finding
  ;; SelectionFeasibilityClicks.unusableNote, with the alternate fit in hand.
  (let [reply (assoc-in (failure old "commit" :statement) [4 :diagnosis :receipt] "")
        saved (click/apply view typed fixture/fill reply)]
    (is (= [:fill old (get reply 2) 1/2 1/10 []
            {:first (get reply 2) :review {:diagnosis nil :rebuttal nil}
             :text-hash "hash" :typing-after nil
             :omitted [(get-in reply [4 :diagnosis]) :missing-receipt]}]
           (peek (:trail saved))))
    (is (= 9/10 (click/typing-belief saved id)))
    (is (= 1/10 (click/prior saved fixture/fill)))
    (is (click/seen-fill? saved id old "commit"))
    (is (nil? (retype/finding view saved (row saved))))
    (is (not (split/can-ask? view saved (row saved))))
    (is (= 1/2 (click/typing-belief failed id)))
    (is (= 3 (retype/finding view failed (row failed))))))

(deftest latest-on-the-row
  (let [fill-entry (peek (:trail failed))
        typing-entry (peek (:trail typed))]
    (doseq [entry [[:not-done {:row id :statement old}]
                   [:operator-answer 3 "retry" "receipt" true []]
                   [:rejected fixture/fill :invalid-fill fixture/failing]
                   (assoc-in fill-entry [2 :hole-id] "other")]]
      (let [saved (update failed :trail conj entry)]
        (is (= 3 (retype/finding view saved (row saved))))))
    (doseq [entry [typing-entry (assoc fill-entry 6 nil)
                   (assoc-in fill-entry [2 :value] :passing-witness)
                   (assoc fill-entry 1 new-statement)
                   (assoc-in fill-entry [6 :text-hash] "different")]]
      (let [saved (update failed :trail conj entry)]
        (is (nil? (retype/finding view saved (row saved))))))
    (let [twice (click/apply view failed fixture/fill (failure old "second work" :statement))]
      (is (= 4 (retype/finding view twice (row twice))))
      (is (= 1/10 (click/typing-belief twice id))))))

(deftest open-row-guards
  (doseq [saved [(assoc-in failed [:mission :rows 0 :scope] :set-aside)
                 (assoc-in failed [:mission :rows 0 :hole :resolver] {:kind :operator})
                 (assoc-in failed [:mission :rows 0 :hole :typing :kind] :filled)
                 (assoc-in failed [:mission :rows 0 :hole :place :reading :content-sha256] "old bytes")
                 (assoc-in failed [:mission :stated] #{:unit})
                 (update-in failed [:mission :rows] conj (assoc (row failed) :belief 1/2))]]
    (is (false? (retype/open-fault? view saved (row saved)))))
  (is (false? (retype/open-fault? view (assoc-in failed [:mission :rows] []) (row failed)))))

(deftest withdrawn-only-on-choice
  ;; WholeClickRetype.withdrawalsKnown and directWrite.
  (is (= [expected] (retype/withdrawals view failed supply)))
  (is (= expected (retype/withdrawal view failed supply typing)))
  (is (nil? (retype/withdrawal view failed supply fixture/typing)))
  (is (nil? (retype/withdrawal view failed supply fixture/fill)))
  (is (= :by-convention (retype/by-convention expected [typing [:ask-split id]])))
  (is (nil? (retype/by-convention expected [typing [:ask-split "other"]])))
  (is (nil? (retype/by-convention nil [[:ask-split id]])))
  (is (= (move/step view failed typing replacement)
         (retype/write view failed nil typing replacement)))
  (doseq [[verdict expected-kind belief typing-belief]
          [[:adequate :typed 1/2 9/10] [:inadequate :untyped 1/10 1/10]]]
    (let [saved (:saved (retype/write view failed expected typing (assoc replacement 4 verdict)))
          actual (row saved)]
      (is (= expected-kind (get-in actual [:hole :typing :kind])))
      (is (= (when (= :typed expected-kind) new-statement) (get-in actual [:hole :typing :statement])))
      (is (= belief (:belief actual)))
      (is (= typing-belief (click/typing-belief saved id)))
      (is (nil? (retype/finding view saved actual)))
      (is (= [] (click/worker-history saved actual)))
      (is (= (:trail failed) (pop (:trail saved))))
      (is (= :typing (first (peek (:trail saved)))))
      (is (= (:splits failed) (:splits saved)))))
  (let [saved (:saved (retype/write view failed expected typing replacement))
        completed (click/apply view saved fixture/fill [:fill new-statement fixture/pass [] nil])]
    (is (click/seen-fill? saved id old "commit"))
    (is (not (click/seen-fill? saved id new-statement "commit")))
    (is (= 9/10 (click/prior completed fixture/fill)))
    (is (click/delivered completed))))

(deftest barred-statements
  (let [renamed (assoc fixture/alt :pattern ["renamed" "renamed-v1"])
        names (conj supply renamed)
        scope (update view :library conj (fixture/listing (:pattern renamed)))
        copied (click/apply scope failed fixture/fitting [:fit [[renamed old click/fit-yes]]])
        next (:saved (retype/write view failed expected typing replacement))
        again (click/apply view next fixture/fill (failure new-statement "second work" :statement))]
    (is (click/held-fit? scope copied id renamed old))
    (is (retype/barred? scope copied id old))
    (is (false? (retype/usable? scope copied (row copied) renamed old)))
    (is (= [expected] (retype/withdrawals scope copied names)))
    (is (retype/candidate? view again (row again) fixture/p old))
    (is (retype/barred? view again id old))
    (is (false? (retype/usable? view again (row again) fixture/p old)))
    (is (= [] (retype/withdrawals view again supply)))
    (is (false? (retype/barred? (assoc view :text-hash "new bytes") again id old)))))

(deftest covering-typing
  ;; NarrowCase. Fit and fill are real writes. Prepare the typed two-fact row.
  (let [start (-> division/listed-start
                  (assoc-in [:mission :rows 0 :hole :typing] {:kind :typed :statement old}))
        pattern division/narrow-pattern
        reading fixture/view
        fitted (click/apply reading start fixture/fitting [:fit [[pattern new-statement click/fit-yes]]])
        saved (click/apply reading fitted fixture/fill (failure old "commit" :statement))
        action [:type-hole id (:pattern pattern)]
        w (assoc expected :position (dec (count (:trail saved))) :fit (:pattern pattern))
        reply (assoc replacement 1 pattern)
        after (:saved (retype/write reading saved w action reply))]
    (is (click/held-fit? reading saved id pattern new-statement))
    (is (retype/open-fault? reading saved (row saved)))
    (is (false? (retype/candidate? reading saved (row saved) pattern new-statement)))
    (is (= [] (retype/candidates reading saved (row saved) [pattern])))
    (is (= :untyped (get-in (row after) [:hole :typing :kind])))
    (is (= ["name-v1"] (vec (click/refused id (:text-hash reading) after))))))

(deftest invalid-replacement-answers
  (let [wrong (assoc replacement 2 "different")
        rejected (:saved (retype/write view failed expected typing wrong))
        unmatched (:saved (retype/write view failed expected typing :nothing))
        old-note (update failed :trail conj [:written {:patterns [["old" "old-hash"]]}])
        bad-trail (assoc failed :trail :cannot-read)]
    (is (= :untyped (get-in (row rejected) [:hole :typing :kind])))
    (is (= [:rejected typing :no-fit-in-hand (click/describe wrong)] (peek (:trail rejected))))
    (is (= :untyped (get-in (row unmatched) [:hole :typing :kind])))
    (is (= [:rejected typing :wrong-action :nothing] (peek (:trail unmatched))))
    (is (= {:error :invalid-verdict :saved failed}
           (retype/write view failed expected typing (pop replacement))))
    (is (= {:error :invalid-trail :saved bad-trail}
           (retype/write view bad-trail expected typing replacement)))
    (is (= {:refusal [:missing-pattern-writer 4]}
           (retype/withdrawals view old-note supply)))
    (is (= {:error [:missing-pattern-writer 4] :saved old-note}
           (retype/write view old-note expected typing replacement)))))

(deftest reopened-parent
  ;; Reopened.again builds on direct retirement, before a caller adds its note.
  (let [installed (:saved (split/split-row division/nested-start division/outer-plan))
        passed (click/apply division/view installed [:attempt-fill "B"]
                            [:fill "B" (assoc fixture/pass :hole-id "B" :artifact-revision "first B") [] nil])
        returned (:saved (refuted/retire passed "A" 0 (retired/impossible "A")))
        pattern (assoc fixture/p :square {:if #{} :however #{0} :because #{} :then #{0 1 2}}
                       :cite {0 {:start-byte 0 :end-byte 4}})
        alternative (assoc pattern :pattern ["next" "next-v1"])
        pin {:text "Both" :text-hash "hash"
             :library [(fixture/listing (:pattern pattern)) (fixture/listing (:pattern alternative))]}
        fitted (click/apply pin returned fixture/fitting
                           [:fit [[pattern "Combination" click/fit-yes]
                                  [alternative "Another combination" click/fit-yes]]])
        started (click/apply pin fitted fixture/typing
                            [:typing pattern "Combination" "new" :adequate #{} ""])
        failed (click/apply pin started fixture/fill (failure "Combination" "parent work" :statement))]
    (is (= [true] (mapv :ended (:splits returned))))
    (is (= #{2} (click/finish failed)))
    (is (= 1/12 (click/prior failed fixture/fill)))
    (is (= 4 (retype/finding pin failed (row failed))))
    (is (= [[alternative "Another combination"]]
           (retype/candidates pin failed (row failed) [pattern alternative])))))

(deftest supplied-order
  (let [another (assoc fixture/alt :pattern ["another" "another-v1"])
        scope (update view :library conj (fixture/listing (:pattern another)))
        saved (click/apply scope failed fixture/fitting [:fit [[another "Different" click/fit-yes]]])]
    (is (= [[another "Different"] [fixture/alt new-statement]]
           (retype/candidates scope saved (row saved) [another fixture/alt])))))

(deftest named-reader-refusals
  (let [refusal {:refusal :unreadable-typing-trail}]
    (with-redefs [click/full-note (constantly refusal)]
      (is (= refusal (retype/candidates view failed (row failed) supply)))
      (is (= refusal (retype/withdrawals view failed supply))))
    (with-redefs [click/held-fit? (constantly refusal)]
      (is (= refusal (retype/withdrawals view failed supply)))
      (is (= {:error :unreadable-typing-trail :saved failed}
             (retype/write view failed expected typing replacement))))))

(deftest write-at-scored-prior
  (let [result (retype/write view typed nil fixture/fill fixture/passing {"initial" 51/110})]
    (is (= [51/110 459/518] (subvec (peek (get-in result [:saved :trail])) 3 5)))
    (is (= 459/518 (:belief (click/find-row (:saved result) "initial"))))
    (is (= view (:view result))))
  (is (= {:error :invalid-fill-prior :saved typed}
         (retype/write view typed nil fixture/fill fixture/passing {"initial" -1/10})))
  (fixture/same-written (retype/write view typed nil fixture/fill fixture/passing)
                        (retype/write view typed nil fixture/fill fixture/passing
                                      (fixture/today-attempt-beliefs typed)))
  (fixture/same-written (retype/write view failed expected typing replacement)
                        (retype/write view failed expected typing replacement :unread)))
