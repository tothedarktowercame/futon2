(ns futon2.aif.wm.fit-question-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as fixture]
            [futon2.aif.wm.lifecycle-retype :as retype]
            [futon2.aif.wm.lifecycle-retype-test :as replacement]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.selection-feasibility :as feasibility]))

(def id "initial")
(def third-pattern (assoc fixture/p :pattern ["third" "third-v1"]))
(def renamed (assoc fixture/p :pattern ["renamed" "name-v1"]))
(def view (update fixture/enlarged :library conj (fixture/listing (:pattern third-pattern))))
(def open-question {:unjudged (mapv :key (:library view)) :fault nil})
(def action fixture/fitting)
(def negative [:fit [[fixture/p "proposal" fixture/negative-fit]]])

(defn apply-and-remember [reading before reply]
  (let [after (click/apply reading before action reply)]
    (retype/remember reading before action reply after)))

(deftest stamp-before-the-answer
  ;; unjudgedKeys and notFinished.
  (let [fresh fixture/fresh
        answered (apply-and-remember view fresh negative)
        entry (peek (:trail answered))
        larger (update view :library into [(fixture/listing (:pattern renamed))
                                            (fixture/listing (:pattern third-pattern))])]
    (is (= open-question (retype/asked view fresh id)))
    (is (= open-question (get-in entry [1 :asked])))
    (is (= {:unjudged [(:pattern fixture/alt) (:pattern third-pattern)] :fault nil}
           (retype/asked larger answered id)))
    (is (false? (retype/closed-question? view answered id)))
    (is (false? (retype/closed-question? view
                                          (assoc-in answered [:trail 0 1 :asked]
                                                    (retype/asked view answered id)) id)))))

(deftest closing-only-the-same-question
  ;; onNoneFits, noGuess, repeated and changedQuestion.
  (let [fresh fixture/fresh
        unstamped (click/apply view fresh action fixture/none-answer)
        stamped (apply-and-remember view fresh fixture/none-answer)
        again (apply-and-remember view stamped fixture/none-answer)
        reordered (update view :library (comp vec reverse))
        more (update view :library conj (fixture/listing ["new" "new-v1"]))
        new-text (assoc view :text-hash "new bytes")
        answered (apply-and-remember view fresh negative)
        repeated (apply-and-remember view answered negative)
        entry (peek (:trail repeated))
        empty-view (assoc view :library [])
        empty-unknown (click/apply empty-view fresh action fixture/none-answer)]
    (is (false? (retype/closed-question? view unstamped id)))
    (is (false? (retype/closed-question? empty-view empty-unknown id)))
    (is (= [open-question open-question] (mapv #(get-in % [1 :asked]) (:trail again))))
    (is (= (:trail stamped) (pop (:trail again))))
    (is (retype/closed-question? view again id))
    (is (retype/same-question? open-question (retype/asked reordered fresh id)))
    (is (retype/closed-question? reordered stamped id))
    (is (false? (retype/closed-question? more stamped id)))
    (is (false? (retype/closed-question? new-text stamped id)))
    (is (= [:rejected action :refused-before
            [:unjudged fixture/cited "author" (retype/asked view answered id)]] entry))
    (is (retype/closed-question? view repeated id))
    (is (false? (retype/closed-question? view (update-in repeated [:trail 1 3] pop) id)))
    (is (= unstamped (retype/remember view fresh [:ask-split id] fixture/none-answer unstamped)))))

(deftest fault-epoch-and-exhaustion
  (let [fresh fixture/fresh
        empty-view (assoc view :library [])
        one fixture/view
        rejected (apply-and-remember one fresh negative)
        failed replacement/failed
        before (apply-and-remember view replacement/typed fixture/none-answer)
        after (click/apply view before fixture/fill (replacement/failure "proposal" "commit" :statement))
        twice (click/apply view failed fixture/fill (replacement/failure "proposal" "second work" :statement))
        already-judged (assoc view :library (:library fixture/enlarged))]
    (is (false? (retype/closed-question? empty-view fresh id)))
    (is (retype/closed-question? one rejected id))
    (is (= [] (:unjudged (retype/asked already-judged failed id))))
    (is (false? (retype/closed-question? already-judged failed id)))
    (is (retype/closed-question? view before id))
    (is (false? (retype/closed-question? view after id)))
    (is (= 3 (:fault (retype/asked view failed id))))
    (is (= 4 (:fault (retype/asked view twice id))))
    (is (nil? (:fault (retype/asked (assoc view :text-hash "new bytes") twice id))))))

(deftest no-stamp-for-unsound-or-positive-batch
  ;; onMechanical. Checks concern the original view and save, even for repeats.
  (let [fresh fixture/fresh
        valid (first (second negative))
        omitted (assoc fixture/alt :pattern ["unlisted" "unlisted-v1"])
        dependent (assoc fixture/alt :judge "author")
        author-view (assoc-in view [:library 0 :writer] "judge")]
    (doseq [[reading end]
            [[view [fixture/alt "positive" click/fit-yes]]
             [view [omitted "outside" fixture/negative-fit]]
             [view [dependent "not independent" fixture/negative-fit]]
             [author-view [fixture/alt "writer" fixture/negative-fit]]]]
      (let [verdict [:fit [valid end]]
            after (click/apply reading fresh action verdict)]
        (is (= after (retype/remember reading fresh action verdict after)))
        (is (not (contains? (get-in after [:trail 0 1]) :asked)))))))

(deftest stamped-readers-and-nil
  (let [base (apply-and-remember view fixture/fresh negative)
        repeat (apply-and-remember view base negative)
        none-fits (apply-and-remember view base fixture/none-answer)
        unstamped (click/apply view fixture/fresh action negative)
        positive (click/apply view base action [:fit [[fixture/alt "alternative" click/fit-yes]]])]
    (is (nil? (click/save-error positive)))
    (is (click/held-fit? view positive id fixture/alt "alternative"))
    (is (= [(:pattern fixture/alt)] (click/fits-in-hand view positive (click/find-row positive id))))
    (is (= (click/answered id "hash" unstamped) (click/answered id "hash" base)))
    (is (= (click/actions view unstamped) (click/actions view base)))
    (is (click/needs-write? id "hash" (:trail none-fits)))
    (doseq [saved [base repeat none-fits]]
      (is (nil? (feasibility/observation (peek (:trail saved)))))
      (is (= ["initial" "initial"] (split/mentioned (peek (:trail repeat))))))
    (doseq [[saved path index] [[base [:trail 0 1 :asked] 0]
                               [repeat [:trail 1 3 3] 1]
                               [none-fits [:trail 1 1 :asked] 1]]]
      (let [bad (assoc-in saved path nil)
            error [:invalid-fit-question index]]
        (is (= error (click/save-error bad)))
        (is (= {:refusal error} (retype/asked view bad id)))
        (is (= {:refusal error} (retype/closed-question? view bad id)))
        (is (= {:refusal error} (retype/remember view base action fixture/none-answer bad)))))))
