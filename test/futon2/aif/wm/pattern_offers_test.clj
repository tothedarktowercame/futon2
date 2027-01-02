(ns futon2.aif.wm.pattern-offers-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as fixture]
            [futon2.aif.wm.lifecycle-first-fit-test :as fit]
            [futon2.aif.wm.lifecycle-part-refuted :as refuted]
            [futon2.aif.wm.lifecycle-part-refuted-test :as part]
            [futon2.aif.wm.lifecycle-retype :as retype]
            [futon2.aif.wm.lifecycle-retype-test :as typing]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-test :as division]
            [futon2.aif.wm.lifecycle-start-test :as start]
            [futon2.aif.wm.pattern-offers :as offers]))

;; PatternOffers.Example at e47b2b3dc8.
(def keys-in-order [["yes" "yes-v1"] ["no" "no-v1"] ["unread" "unread-v1"]])
(def library (assoc fixture/view :text fit/text :library (mapv fixture/listing keys-in-order)))
(def action [:fit-row "other"])
(def mixed {:mission (assoc fit/two :want-of {"initial" #{2} "other" #{1}})
            :trail [[:fitted (click/note fit/alt "Separate jobs") :fits #{}]]
            :splits []})
(def expected {:click "click" :move 0 :mission "a" :row "other" :text-hash "hash"
               :in-use nil :offered keys-in-order :judged [] :not-judged keys-in-order :answer nil})
(def second-fit (dissoc fit/second-pattern :statement :verdict))
(def answered
  (click/apply library mixed action
               [:fit [[(assoc second-fit :pattern (get keys-in-order 0)) "Separate jobs" click/fit-yes]
                      [(assoc second-fit :pattern (get keys-in-order 1)) "Separate jobs" fixture/negative-fit]]]))

(deftest two-judgments-and-no-judgments
  (is (= (assoc expected
                :judged [{:place 1 :pattern ["yes" "yes-v1"] :judge "reader"
                          :said :fits :verdict :fits :words "" :coverage :nothing}
                         {:place 2 :pattern ["no" "no-v1"] :judge "reader"
                          :said :does-not :verdict :does-not :words "" :coverage :nothing}]
                :not-judged [["unread" "unread-v1"]])
         (offers/from-move "click" 0 library mixed answered action)))
  (is (= expected (offers/from-move "click" 0 library mixed
                                   (click/apply library mixed action :nothing) action))))

(deftest entry-at-is-the-whole-trail-index
  (let [record (offers/from-move "click" 0 library mixed answered action)]
    (is (= [1 2] (mapv :place (:judged record))))
    (doseq [{:keys [place pattern verdict]} (:judged record)]
      (let [entry (get-in answered [:trail place])]
        (is (= :fitted (first entry)))
        (is (= pattern (get-in entry [1 :pattern])))
        (is (= verdict (get entry 2)))))))

(deftest offer-keys-use-the-before-row-and-text
  (let [key ["renamed" "unread-v1"]
        yes (get-in answered [:trail 1])
        before (assoc mixed :trail [(assoc-in yes [1 :pattern] key)
                                    (assoc-in yes [1 :row] "initial")
                                    (assoc-in (get-in answered [:trail 2]) [1 :text-hash] "old")])]
    (is (= [["yes" "yes-v1"] ["no" "no-v1"]]
           (:offered (offers/from-move "click" 3 library before before action))))
    (is (= keys-in-order (:offered (offers/from-move "click" 0 library mixed answered action))))))

(deftest whole-answer-and-other-moves
  (let [whole (assoc-in fixture/none-answer [1 :tension] "The whole request has no match.")
        wrong-row (assoc-in whole [1 :row] "initial")
        wrong-text (assoc-in whole [1 :text-hash] "old")
        after (-> mixed (update :trail conj wrong-row (assoc-in wrong-text [1 :row] "other"))
                  (as-> saved (click/apply library saved action whole)))
        result (offers/from-move "click" 0 library mixed after action)]
    (is (= (assoc expected :answer {:fitter "author" :tension "The whole request has no match."}) result))
    (doseq [move [[:ask-split "other"] [:attempt-fill "other"] [:type-hole "other" (first keys-in-order)]]]
      (is (nil? (offers/from-move "click" 0 library mixed after move))))))

(defn- in-use [saved row]
  (:in-use (offers/from-move "click" 0 library saved saved [:fit-row row])))

(deftest returned-parent-retained-part-and-inadequate-retyping
  (let [divided (:saved (split/split-row division/nested-start division/outer-plan))
        before (#'part/pass divided "B")
        returned (:saved (refuted/retire before "A" 0 (part/impossible "A")))
        inadequate (:saved (retype/write typing/view typing/failed typing/expected
                                         typing/typing (assoc typing/replacement 4 :inadequate)))]
    (is (= :untyped (get-in (click/find-row returned "initial") [:hole :typing :kind])))
    (is (= :filled (get-in (click/find-row returned "B") [:hole :typing :kind])))
    (is (nil? (in-use returned "initial")))
    (is (= ["split" "split-v1"] (in-use returned "B")))
    (is (= :untyped (get-in (click/find-row inadequate "initial") [:hole :typing :kind])))
    (is (nil? (in-use inadequate "initial")))))

(defn- typing-entry [statement pattern]
  (fixture/expected-typing (first start/fixtures)
                           (fixture/expected-observation statement :adequate pattern)
                           9/10 {:kind :typed :statement statement}))

(deftest current-installation-compares-the-statement
  (let [recorded (typing-entry "proposal" ["current" "v1"])
        later (typing-entry "different statement" ["other" "v2"])
        saved (assoc fixture/typed :trail [recorded later])
        without-key (update saved :trail conj (typing-entry "proposal" nil))]
    (is (= ["current" "v1"] (in-use saved "initial")))
    (is (nil? (in-use without-key "initial")))))

(deftest said-verdict-and-coverage-use-the-saved-judgment-and-before-owe
  (let [before (assoc-in mixed [:mission :want-of "other"] #{1 2})
        note (get-in answered [:trail 1 1])
        disagreed (assoc note :judgment (assoc click/fit-yes :tension false :words "Only one corner."))
        uncertain (assoc note :judgment (assoc click/fit-yes :said :could-not-say :words "Unsure."))
        after (-> before
                  (assoc-in [:mission :want-of "other"] #{1})
                  (update :trail conj [:fitted note :fits #{}]
                          [:fitted note :fits #{1}]
                          [:fitted note :fits #{1 2}]
                          [:fitted note :fits]
                          [:fitted disagreed :does-not #{}]
                          [:fitted uncertain :could-not-say #{}]))
        result (offers/from-move "click" 0 library before after action)
        judged (:judged result)]
    (is (= [:full :part :nothing nil :nothing nil] (mapv :coverage judged)))
    (is (= {:place 5 :pattern ["yes" "yes-v1"] :judge "reader" :said :fits
            :verdict :does-not :words "Only one corner." :coverage :nothing}
           (get judged 4)))
    (is (= [:could-not-say :could-not-say "Unsure."]
           ((juxt :said :verdict :words) (get judged 5))))))

(deftest malformed-representations-refuse-by-name
  (is (= :invalid-fit-place (:reason (offers/from-move "click" -1 library mixed mixed action))))
  (is (= :invalid-fit-view (:reason (offers/from-move "click" 0 (assoc library :library [1]) mixed mixed action))))
  (is (= :invalid-fit-before (:reason (offers/from-move "click" 0 library (assoc mixed :trail [1]) mixed action))))
  (is (= :invalid-fit-after (:reason (offers/from-move "click" 0 library mixed (assoc mixed :trail [1]) action))))
  (is (= {:status :refused :reason :invalid-fit-judgment :place 1}
         (offers/from-move "click" 0 library mixed (assoc-in answered [:trail 1 3] 1) action)))
  (is (= {:status :refused :reason :invalid-none-fits :place 1}
         (offers/from-move "click" 0 library mixed (update mixed :trail conj [:none-fits nil]) action))))

(deftest restored-status-keeps-the-offered-order
  (let [record (offers/from-move "click" 1 library mixed mixed action)
        ordered (assoc record :offered [["z" "1"] ["a" "2"] ["m" "3"]]
                              :judged [{:pattern ["a" "2"] :place 0 :judge "reader"
                                        :said :fits :verdict :fits :words "" :coverage :full}])
        compact (dissoc ordered :not-judged)]
    (is (= (assoc ordered :not-judged [["z" "1"] ["m" "3"]])
           (offers/restore compact)))
    (is (= :invalid-offers-record (:reason (offers/restore (assoc compact :offered 1)))))
    (is (= {:status :refused :reason :probe :place 3}
           (offers/restore {:status :refused :reason :probe :place 3})))))
