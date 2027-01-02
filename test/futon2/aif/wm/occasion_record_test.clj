(ns futon2.aif.wm.occasion-record-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.occasion-record :as oc]))

;; OccasionRecord.Example at mathlib4 5e0da7e317. Every number below is the
;; Lean's; a difference is a finding, never an edit.

(defn counts-of
  "The Lean's anonymous constructor order for Counts."
  [needed alone with-help still-open withdrawn unknown]
  {:needed needed :alone alone :with-help with-help :still-open still-open
   :withdrawn-or-superseded withdrawn :help-unknown unknown})

(defn typing [row] {:mission "mission" :scope [:row row] :kind :typing :version [:text "text-1"]})
(defn dated [d] {:date d :place {:click "example" :move nil :trail nil}})
(defn open-at [row] [:opened {:id row :need (typing row) :at-boundary (dated 1) :trigger "fit can be typed"}])
(defn done-at [row d coverage]
  [:closed {:id row :date d :disposition [:done {:need (typing row) :result (dated d) :credit nil} coverage]}])
(def clarification
  [:helped {:id "two" :need (typing "two") :date 2 :receipt "operator-turn-2" :mark :clarify
            :use [:used (:place (dated 2))] :predecessor nil}])

(def week {:start 1 :end-exclusive 8 :cutoff 7})
(def four [(open-at "one") (open-at "two") (open-at "three") (open-at "four") clarification
           (done-at "one" 3 :checked) (done-at "two" 3 :checked) (done-at "four" 4 :unknown)])
(def next-cut (assoc week :cutoff 10))
(def later (conj four (done-at "three" 9 :checked)))
(def three-alone [(open-at "one") (open-at "two") (open-at "three") (open-at "four")
                  (done-at "one" 3 :checked) (done-at "two" 3 :checked) (done-at "four" 4 :checked)])

(deftest four-typing
  ;; fourTyping
  (is (= (counts-of 4 1 1 1 0 1) (oc/counts four week)))
  (is (= 1/4 (oc/rate (oc/counts four week))))
  (is (= 2/4 (oc/possible-rate (oc/counts four week)))))

(deftest later-cutoff
  ;; laterCutoff
  (is (= (counts-of 4 1 1 1 0 1) (oc/counts later week)))
  (is (= (counts-of 4 2 1 0 0 1) (oc/counts later next-cut)))
  (is (= 2/4 (oc/rate (oc/counts later next-cut))))
  (is (= 3/4 (oc/possible-rate (oc/counts later next-cut)))))

(defn successful [c] (+ (:alone c) (:with-help c) (:help-unknown c)))

(deftest comparison
  ;; comparison
  (is (= 3 (successful (oc/counts four week))))
  (is (= 3 (successful (oc/counts three-alone week))))
  (is (= (counts-of 4 3 0 1 0 0) (oc/counts three-alone week)))
  (is (= 3/4 (oc/rate (oc/counts three-alone week)))))

(def replayed (into four [(open-at "two") clarification (done-at "two" 3 :checked)]))

(deftest retries-count-once
  ;; retriesCountOnce
  (is (= (oc/counts four week) (oc/counts replayed week))))

(defn help-at [row d mark use]
  [:helped {:id "one" :need (typing row) :date d :receipt "receipt" :mark mark :use use :predecessor nil}])

(deftest help-examples
  ;; helpExamples
  (is (= (counts-of 1 1 0 0 0 0)
         (oc/counts [(open-at "one") (help-at "two" 2 :clarify [:used (:place (dated 2))])
                     (help-at "one" 2 :explain :unused) (done-at "one" 3 :checked)
                     (help-at "one" 3 nil [:used (:place (dated 3))])] week)))
  (is (= (counts-of 1 0 1 0 0 0)
         (oc/counts [(open-at "one") (help-at "one" 2 nil [:used (:place (dated 2))])
                     (done-at "one" 3 :checked)] week)))
  (is (= (counts-of 1 1 0 0 0 0)
         (oc/counts [(open-at "one") (help-at "one" 5 nil [:used (:place (dated 5))])
                     (done-at "one" 3 :checked)] week))))

(defn chain-need [k]
  (if (= :work k)
    {:mission "mission" :scope [:row "one"] :kind :work :version [:statement "text-1" "the statement"]}
    {:mission "mission" :scope [:row "one"] :kind k :version [:text "text-1"]}))
(defn chain-open [id k d] [:opened {:id id :need (chain-need k) :at-boundary (dated d) :trigger "offered"}])
(defn chain-close [id k d]
  [:closed {:id id :date d :disposition [:done {:need (chain-need k) :result (dated d)
                                                :credit (if (= :work k) (:place (dated d)) nil)}
                                         :checked]}])
(def fit-help
  [:helped {:id "F" :need (chain-need :fit) :date 1 :receipt "operator-turn" :mark :clarify
            :use [:used (:place (dated 2))] :predecessor nil}])
(def fit-and-type [(chain-open "F" :fit 1) (chain-close "F" :fit 2) (chain-open "T" :typing 3) (chain-close "T" :typing 4)])
(def helped-fit-and-type [(chain-open "F" :fit 1) fit-help (chain-close "F" :fit 2)
                          (chain-open "T" :typing 3) (chain-close "T" :typing 4)])

(deftest skip-helped-fit
  ;; skipHelpedFit
  (is (= (counts-of 2 0 1 0 0 1) (oc/counts helped-fit-and-type week)))
  (is (= (counts-of 2 0 0 1 0 1) (oc/counts (oc/skipped helped-fit-and-type "F") week))))

(deftest skip-independent-fit
  ;; skipIndependentFit (the Lean's name; the words shown are outcome-words)
  (is (= (counts-of 2 2 0 0 0 0) (oc/counts fit-and-type week)))
  (is (= (counts-of 2 0 0 1 0 1) (oc/counts (oc/skipped fit-and-type "F") week))))

(defn linked-fit
  ([id k use] (linked-fit id k use 1))
  ([id k use d] [:helped {:id id :need (chain-need k) :date d :receipt "" :mark nil :use use :predecessor "F"}]))

(defn chain-with-links [typing-check work-check]
  (-> [(chain-open "F" :fit 1) fit-help (chain-close "F" :fit 2) (chain-open "T" :typing 3)]
      (into typing-check)
      (into [(chain-close "T" :typing 4) (chain-open "W" :work 5)])
      (into work-check)
      (conj (chain-close "W" :work 6))))

(deftest carry-fit-help
  ;; carryFitHelp
  (is (= (counts-of 3 0 1 0 0 2) (oc/counts (chain-with-links [] []) week)))
  (is (= (counts-of 3 0 3 0 0 0)
         (oc/counts (chain-with-links [(linked-fit "T" :typing [:used (:place (dated 4))])]
                                      [(linked-fit "W" :work [:used (:place (dated 6))])]) week)))
  (is (= (counts-of 3 2 1 0 0 0)
         (oc/counts (chain-with-links [(linked-fit "T" :typing :unused)]
                                      [(linked-fit "W" :work :unused)]) week))))

(deftest withdrawn-before-typing
  ;; withdrawnBeforeTyping
  (is (= (counts-of 2 1 0 0 1 0)
         (oc/counts [(chain-open "F" :fit 1) [:closed {:id "F" :date 2 :disposition [:withdrawn "ended"]}]
                     (chain-open "T" :typing 3) (chain-close "T" :typing 4)] week)))
  (is (= (counts-of 2 0 0 0 1 1)
         (oc/counts [(chain-open "F" :fit 1) fit-help [:closed {:id "F" :date 2 :disposition [:withdrawn "ended"]}]
                     (chain-open "T" :typing 3) (chain-close "T" :typing 4)] week))))

;; ------------------------------------------------------------ constructed

(deftest five-endings-constructed
  ;; CONSTRUCTED, not from the Lean (item 117 condition (b)). Five steps on
  ;; five rows, so nothing carries between them; each ending occurs once.
  (let [log [(open-at "a") (open-at "b") (open-at "c") (open-at "d") (open-at "e")
             (help-at "b" 2 nil [:used (:place (dated 2))])
             (done-at "a" 3 :checked)
             (done-at "b" 3 :checked)
             [:closed {:id "d" :date 4 :disposition [:withdrawn "no longer wanted"]}]
             (done-at "e" 5 :unknown)]
        ;; help-at writes id "one": give b's help its own id.
        log (assoc-in log [5 1 :id] "b")
        c (oc/counts log week)]
    (is (= [:alone :with-help :still-open :withdrawn-or-superseded :help-unknown]
           (mapv #(oc/status log week %) ["a" "b" "c" "d" "e"])))
    ;; By hand: five needed; one of each ending.
    (is (= (counts-of 5 1 1 1 1 1) c))
    ;; rate = alone / needed = 1/5; possible = (alone + unknown) / needed = 2/5.
    (is (= 1/5 (oc/rate c)))
    (is (= 2/5 (oc/possible-rate c)))
    (is (= (:needed c) (+ (:alone c) (:with-help c) (:still-open c)
                          (:withdrawn-or-superseded c) (:help-unknown c))))))

(deftest no-need
  ;; noNeed
  (let [c (oc/counts [] week)]
    (is (= (counts-of 0 0 0 0 0 0) c))
    (is (nil? (oc/rate c)))
    (is (nil? (oc/possible-rate c)))))

;; ------------------------------------------------------------ skipCannotRaise

(def ids ["A" "B" "C"])

(defn- pick [^java.util.Random r xs] (nth xs (.nextInt r (count xs))))

(defn- random-event [^java.util.Random r]
  (let [id (pick r ids)
        ;; Each id keeps one kind, so closings usually match their opening.
        k (get {"A" :fit "B" :typing "C" :work} id)
        d (.nextInt r 10)
        need (chain-need k)]
    (case (.nextInt r 5)
      ;; Openings early, closings late, so many closings apply.
      0 [:opened {:id id :need need :at-boundary (dated (quot d 3)) :trigger "offered"}]
      1 [:closed {:id id :date (+ 4 (quot d 2)) :disposition [:done {:need need :result (dated (+ 4 (quot d 2)))
                                                                     :credit (pick r [nil (:place (dated d)) (:place (dated d))])}
                                                              (pick r [:checked :checked :unknown])]}]
      2 [:closed {:id id :date d :disposition [(pick r [:withdrawn :superseded]) "reason"]}]
      3 [:helped {:id id :need need :date d :receipt (pick r ["" "receipt"]) :mark nil
                  :use (pick r [:unknown :unused [:used (:place (dated d))]])
                  :predecessor (pick r [nil nil (pick r ids)])}]
      [:opened {:id id :need need :at-boundary (dated d) :trigger "offered"}])))

(defn generated-logs [seed n]
  (let [r (java.util.Random. seed)]
    (vec (repeatedly n (fn [] (vec (repeatedly (+ 2 (.nextInt r 9)) #(random-event r))))))))

(deftest skip-cannot-raise
  ;; skipCannotRaise, skipAlone, sameCohort, totals on 200 generated logs, seed 117.
  (let [logs (generated-logs 117 200)
        period {:start 0 :end-exclusive 10 :cutoff 9}
        checked (atom 0)]
    (doseq [log logs id ids]
      (let [before (oc/counts log period)
            after (oc/counts (oc/skipped log id) period)]
        (is (= (oc/cohort log period) (oc/cohort (oc/skipped log id) period)))
        (is (<= (:alone after) (:alone before)))
        (is (= (:needed before) (+ (:alone before) (:with-help before) (:still-open before)
                                   (:withdrawn-or-superseded before) (:help-unknown before))))
        (when (and (oc/rate before) (oc/rate after))
          (swap! checked inc)
          (is (<= (oc/rate after) (oc/rate before))))))
    ;; The generator must reach the case: many rate pairs and some alone outcomes.
    (is (< 300 @checked))
    (is (< 20 (count (filter #(pos? (:alone (oc/counts % period))) logs))))))

;; ------------------------------------------------------------ verifier's table

(def w-close (chain-close "W" :work 6))

(deftest verifier-table
  ;; V-LEAN-172 REPORT-b section 3, the five checks on the same row.
  (testing "assisted F, T names F as used, W has no links"
    (let [log (chain-with-links [(linked-fit "T" :typing [:used (:place (dated 4))])] [])]
      (is (= [:with-help :with-help :help-unknown] (mapv #(oc/status log week %) ["F" "T" "W"])))
      ;; T's own outcome, not carried, is the Lean's alone.
      (is (= :alone (oc/outcome log 7 (oc/first-opening log "T"))))))
  (testing "W names F as both used and unused, in either order"
    (doseq [links [[(linked-fit "W" :work [:used (:place (dated 5))]) (linked-fit "W" :work :unused)]
                   [(linked-fit "W" :work :unused) (linked-fit "W" :work [:used (:place (dated 5))])]]]
      (is (= :with-help (oc/status (chain-with-links [(linked-fit "T" :typing :unused)] links) week "W")))))
  (testing "a used link dated after W closes, or appended after the closing, is ignored"
    (let [t-unused [(linked-fit "T" :typing :unused)]
          late (chain-with-links t-unused [(linked-fit "W" :work [:used (:place (dated 7))] 7)])
          after (conj (chain-with-links t-unused []) (linked-fit "W" :work [:used (:place (dated 5))] 5))
          unused (chain-with-links t-unused [(linked-fit "W" :work :unused)])]
      (is (= :help-unknown (oc/status late week "W")))
      (is (= :help-unknown (oc/status after week "W")))
      (is (= :alone (oc/status unused week "W")))))
  (testing "F and T open on the same date: opening order decides"
    (let [f-first [(chain-open "F" :fit 1) (chain-open "T" :typing 1) fit-help
                   (chain-close "F" :fit 2) (chain-close "T" :typing 3)]
          t-first [(chain-open "T" :typing 1) (chain-open "F" :fit 1) fit-help
                   (chain-close "F" :fit 2) (chain-close "T" :typing 3)]]
      (is (= :help-unknown (oc/status f-first week "T")))
      (is (= :alone (oc/status t-first week "T")))))
  (testing "F opened twice with the same id: the first opening owns it"
    (let [helped-first [(chain-open "F" :fit 1) fit-help (chain-close "F" :fit 2) (chain-open "F" :fit 3)
                        (chain-open "T" :typing 4) (chain-close "T" :typing 5)]
          checked-first [(chain-open "F" :fit 1) (chain-close "F" :fit 2) (chain-open "F" :fit 3)
                         [:helped {:id "F" :need (chain-need :fit) :date 3 :receipt "operator-turn"
                                   :mark nil :use [:used (:place (dated 3))] :predecessor nil}]
                         (chain-open "T" :typing 4) (chain-close "T" :typing 5)]]
      (is (= [:with-help :help-unknown] (mapv #(oc/status helped-first week %) ["F" "T"])))
      (is (= [:alone :alone] (mapv #(oc/status checked-first week %) ["F" "T"])))
      (is (= 2 (:needed (oc/counts checked-first week)))))))

;; ------------------------------------------------------------ from review R-OC-2 (claude-47)

(deftest help-dated-before-the-opening
  ;; relevantHelp: o.atBoundary.date <= h.date. Help written after the
  ;; opening but dated before it is not this occasion's help (R-OC-2 h1, m1).
  (let [opened-late [(chain-open "F" :fit 2) fit-help (chain-close "F" :fit 3)]]
    (is (= 1 (get-in fit-help [1 :date])))
    (is (= (counts-of 1 1 0 0 0 0) (oc/counts opened-late week))))
  ;; Dated on the closing day it counts; dated after the closing it does not.
  (let [on-day (assoc-in fit-help [1 :date] 3)
        after (assoc-in fit-help [1 :date] 4)]
    (is (= (counts-of 1 0 1 0 0 0) (oc/counts [(chain-open "F" :fit 1) on-day (chain-close "F" :fit 3)] week)))
    (is (= (counts-of 1 1 0 0 0 0) (oc/counts [(chain-open "F" :fit 1) after (chain-close "F" :fit 3)] week)))))

(deftest predecessor-closed-after-in-the-list
  ;; preClosing of T stops at T's closing. F's closing, dated 3 but written
  ;; after T's (dated 4), is not read: F is open there and does not clear
  ;; (R-OC-2 predecessor-closing-written-after, m2).
  (let [log [(chain-open "F" :fit 1) (chain-open "T" :typing 2)
             (chain-close "T" :typing 4) (chain-close "F" :fit 3)]]
    (is (= :alone (oc/status log week "F")))
    (is (= :help-unknown (oc/status log week "T")))
    (is (= (counts-of 2 1 0 0 0 1) (oc/counts log week)))))

;; ------------------------------------------------------------ single functions

(deftest parts
  (let [o (second (chain-open "W" :work 5))
        c (second (chain-close "W" :work 6))
        log (chain-with-links [] [])]
    ;; workNeedsCredit
    (is (true? (oc/can-close? o 7 c)))
    (is (false? (oc/can-close? o 7 (assoc-in c [:disposition 1 :credit] nil))))
    (is (false? (oc/can-close? o 5 c)))
    (is (true? (oc/can-close? o 7 {:id "W" :date 6 :disposition [:withdrawn "x"]})))
    (is (false? (oc/can-close? o 7 {:id "W" :date 4 :disposition [:withdrawn "x"]})))
    ;; otherNeedHelp, laterHelp
    (let [h (second (linked-fit "W" :work :unused))
          direct (assoc h :predecessor nil :receipt "r" :date 5)]
      (is (true? (oc/relevant-help? o 6 direct)))
      (is (false? (oc/relevant-help? o 6 h)))
      (is (false? (oc/relevant-help? o 6 (assoc direct :need (chain-need :fit)))))
      (is (false? (oc/relevant-help? o 4 direct)))
      (is (false? (oc/relevant-help? o 6 (assoc direct :receipt "")))))
    ;; markDoesNotMakeUse, unmarkedUse
    (is (false? (oc/used? {:mark :clarify :use :unused})))
    (is (true? (oc/used? {:mark nil :use [:used (:place (dated 1))]})))
    (is (true? (oc/untested? {:use :unknown})))
    (is (false? (oc/untested? {:use :unused})))
    (is (= 3 (count (oc/openings log))))
    (is (= 5 (get-in (oc/first-opening log "W") [:at-boundary :date])))
    (is (nil? (oc/first-opening log "X")))
    (is (= [w-close] (oc/after-opening "W" log)))
    (is (= [] (oc/after-opening "X" log)))
    (is (= 5 (count (oc/pre-opening log o))))
    (is (= (subvec log 0 5) (oc/pre-closing log o 7)))
    (is (= (subvec log 0 3) (oc/pre-closing log (second (chain-open "T" :typing 3)) 7)))
    (is (= c (oc/first-close log o 7)))
    (is (nil? (oc/first-close log o 5)))
    (is (= ["F" "T"] (mapv :id (oc/predecessors log o))))
    (is (= [] (oc/predecessors log (second (chain-open "F" :fit 1)))))
    (is (= [] (oc/predecessors log (assoc-in o [:need :scope] [:row "two"]))))
    (is (= [] (oc/predecessors log (assoc-in o [:need :scope] [:other "one"]))))
    (is (= 1 (count (oc/help-events log))))
    (is (oc/same-row? (chain-need :fit) (chain-need :work)))
    (is (not (oc/same-row? (chain-need :fit) (assoc (chain-need :fit) :mission "other"))))
    (is (oc/in-period? week (second (open-at "x"))))
    (is (not (oc/in-period? {:start 2 :end-exclusive 8 :cutoff 7} (second (open-at "x")))))
    (is (not (oc/in-period? {:start 0 :end-exclusive 1 :cutoff 7} (second (open-at "x")))))
    (is (not (oc/in-period? {:start 0 :end-exclusive 8 :cutoff 0} (second (open-at "x")))))
    (is (= ["F" "T" "W"] (oc/cohort log week)))
    (is (= ["F"] (oc/cohort log {:start 1 :end-exclusive 2 :cutoff 7})))
    (is (= (dec (count log)) (count (oc/skipped log "W"))))
    (is (= log (oc/skipped log "X")))
    (is (= :still-open (oc/status log week "X")))
    (is (= 2 (oc/outcome-count log week :help-unknown)))
    (is (= 1 (oc/outcome-count log week :with-help)))
    ;; finish: the first applicable closing wins; a later withdrawal does not undo it.
    (is (= :alone (oc/finish o 7 [] [w-close [:closed {:id "W" :date 6 :disposition [:withdrawn "x"]}]])))
    (is (= :withdrawn-or-superseded
           (oc/finish o 7 [] [[:closed {:id "W" :date 6 :disposition [:withdrawn "x"]}] w-close])))
    (is (= :with-help (oc/finish o 7 [] [[:helped {:id "W" :need (chain-need :work) :date 5 :receipt "r"
                                                 :mark nil :use [:used (:place (dated 5))] :predecessor nil}] w-close])))
    (is (= :still-open (oc/finish o 7 [] [])))
    ;; outcome reads only what follows the opening: help written before it is not read.
    (is (= :alone (oc/outcome [(help-at "one" 1 nil [:used (:place (dated 1))]) (open-at "one")
                               (done-at "one" 3 :checked)] 7 (second (open-at "one")))))
    (is (= :help-unknown (oc/closed-outcome o [] (assoc-in c [:disposition 2] :unknown))))
    (is (= :help-unknown (oc/closed-outcome o [{:id "W" :need (chain-need :work) :date 5 :receipt "r"
                                                :use :unknown :predecessor nil}] c)))
    (is (= :alone (oc/closed-outcome o [{:id "W" :need (chain-need :work) :date 5 :receipt "r"
                                         :use :unused :predecessor nil}] c)))
    ;; withPredecessorsAlone, case by case
    (doseq [own [:alone :with-help :still-open :withdrawn-or-superseded :help-unknown]
            used [false true] clear [false true]]
      (is (= (= :alone (oc/with-predecessors own used clear))
             (and (= :alone own) (not used) clear))))
    (is (= :with-help (oc/with-predecessors :help-unknown true false)))
    (is (= :still-open (oc/with-predecessors :still-open true true)))
    (is (= :help-unknown (oc/with-predecessors :alone false false)))
    (let [f (second (chain-open "F" :fit 1))
          hs (oc/help-events log)]
      (is (= [] (oc/linked hs o 6 f)))
      (is (= 1 (count (oc/linked [(second (linked-fit "W" :work :unused))] o 6 f))))
      (is (= [] (oc/linked [(second (linked-fit "W" :work :unused 7))] o 6 f)))
      (is (= [] (oc/linked [(assoc (second (linked-fit "W" :work :unused)) :predecessor "T")] o 6 f)))
      (is (false? (oc/clears? log hs o 6 f)))
      (is (true? (oc/clears? log [(second (linked-fit "W" :work :unused))] o 6 f)))
      (is (true? (oc/clears? fit-and-type [] o 6 f))))
    (is (= :with-help (oc/carried-outcome log 7 (second (chain-open "F" :fit 1)))))
    (is (= :help-unknown (oc/carried-outcome log 7 o)))
    (is (= :still-open (oc/carried-outcome log 5 o)))
    (is (= 1/3 (oc/rate (counts-of 3 1 0 1 0 1))))
    (is (= 2/3 (oc/possible-rate (counts-of 3 1 0 1 0 1))))))

(deftest clears-withdrawn
  ;; clears, the withdrawn branch: clear unless used or unresolved help is on the record.
  (let [f (second (chain-open "F" :fit 1))
        t (second (chain-open "T" :typing 3))
        withdrawn [(chain-open "F" :fit 1) [:closed {:id "F" :date 2 :disposition [:withdrawn "ended"]}]]
        unresolved {:id "F" :need (chain-need :fit) :date 1 :receipt "" :mark nil :use :unknown :predecessor "E"}]
    (is (true? (oc/clears? withdrawn [] t 4 f)))
    (is (false? (oc/clears? withdrawn [(second fit-help)] t 4 f)))
    (is (false? (oc/clears? withdrawn [unresolved] t 4 f)))
    (is (true? (oc/clears? withdrawn [(assoc unresolved :use :unused)] t 4 f)))
    (is (true? (oc/clears? withdrawn [(assoc unresolved :date 5)] t 4 f)))))

;; ------------------------------------------------------------ words

(deftest words
  ;; Ruling on item 117: "no recorded help on this step", never "independent",
  ;; never "alone" in a label.
  (is (= "no recorded help on this step" (oc/outcome-words :alone)))
  (doseq [k [:alone :with-help :still-open :withdrawn-or-superseded :help-unknown]]
    (let [w (oc/outcome-words k)]
      (is (string? w))
      (is (not (str/includes? (str/lower-case w) "independ")))
      (is (not (str/includes? (str/lower-case w) "alone")))))
  (is (= :refused (:status (oc/outcome-words :other)))))

;; ------------------------------------------------------------ saved form

(def good-open (second (open-at "one")))
(def good-close (second (done-at "one" 3 :checked)))
(def good-help (second (help-at "one" 2 :clarify [:used (:place (dated 2))])))

(deftest reads-saved-form
  (is (= {:status :ok :log four} (oc/read-log four)))
  (is (= {:status :ok :log (chain-with-links [] [])} (oc/read-log (chain-with-links [] []))))
  ;; Absent optional fields read as none, absent coverage as unknown; extra keys drop.
  (let [bare-place {:click "example"}
        saved [[:opened (assoc good-open :at-boundary {:date 1 :place bare-place} :note "x")]
               [:helped (dissoc good-help :predecessor :mark)]
               [:closed {:id "one" :date 3 :disposition [:done {:need (typing "one") :result {:date 3 :place bare-place}}]}]]
        {:keys [status log]} (oc/read-log saved)]
    (is (= :ok status))
    (is (= good-open (assoc (get-in log [0 1]) :at-boundary (dated 1))))
    (is (nil? (get-in log [1 1 :predecessor])))
    (is (= :unknown (get-in log [2 1 :disposition 2])))
    (is (nil? (get-in log [2 1 :disposition 1 :credit])))))

(def malformed
  [[nil [:event]]
   ["opened" [:event]]
   [[:opened] [:event]]
   [[:opened good-open :extra] [:event]]
   [[:shut good-close] [:event :tag]]
   [{:opened good-open} [:event]]
   [[:opened nil] [:opened]]
   [[:opened (assoc good-open :id 7)] [:opened :id]]
   [[:opened (dissoc good-open :trigger)] [:opened :trigger]]
   [[:opened (assoc good-open :need "typing")] [:opened :need]]
   [[:opened (assoc-in good-open [:need :mission] :m)] [:opened :need :mission]]
   [[:opened (assoc-in good-open [:need :scope] [:row])] [:opened :need :scope]]
   [[:opened (assoc-in good-open [:need :scope] [:column "a"])] [:opened :need :scope]]
   [[:opened (assoc-in good-open [:need :kind] :proof)] [:opened :need :kind]]
   [[:opened (assoc-in good-open [:need :kind] [:other 3])] [:opened :need :kind]]
   [[:opened (assoc-in good-open [:need :version] [:statement "h"])] [:opened :need :version]]
   [[:opened (assoc-in good-open [:need :version] "text-1")] [:opened :need :version]]
   [[:opened (assoc-in good-open [:at-boundary :date] -1)] [:opened :at-boundary :date]]
   [[:opened (assoc-in good-open [:at-boundary :date] 1.5)] [:opened :at-boundary :date]]
   [[:opened (assoc-in good-open [:at-boundary :date] 3/2)] [:opened :at-boundary :date]]
   [[:opened (assoc-in good-open [:at-boundary :place] nil)] [:opened :at-boundary :place]]
   [[:opened (assoc-in good-open [:at-boundary :place :move] "1")] [:opened :at-boundary :place :move]]
   [[:opened (assoc-in good-open [:at-boundary :place :trail] -2)] [:opened :at-boundary :place :trail]]
   [[:closed (assoc good-close :date nil)] [:closed :date]]
   [[:closed (assoc good-close :disposition [:finished "x"])] [:closed :disposition :tag]]
   [[:closed (assoc good-close :disposition [:withdrawn 4])] [:closed :disposition :reason]]
   [[:closed (assoc good-close :disposition [:superseded])] [:closed :disposition :reason]]
   [[:closed (assoc good-close :disposition [:withdrawn "a" "b"])] [:closed :disposition :size]]
   [[:opened (into (sorted-map) {"id" "A"})] [:opened]]
   [[:opened (assoc good-open :need (sorted-map 1 2))] [:opened :need]]
   [[:closed (assoc-in good-close [:disposition 1 :credit] (sorted-map "click" "c"))] [:closed :disposition :witness :credit]]
   [[:closed (assoc-in good-close [:disposition 2] :maybe)] [:closed :disposition :coverage]]
   [[:closed (assoc good-close :disposition (conj (:disposition good-close) :more))] [:closed :disposition :size]]
   [[:closed (assoc-in good-close [:disposition 1 :credit] {:move 1})] [:closed :disposition :witness :credit]]
   [[:closed (assoc-in good-close [:disposition 1 :result] nil)] [:closed :disposition :witness :result]]
   [[:closed (assoc-in good-close [:disposition 1 :need :scope] nil)] [:closed :disposition :witness :need :scope]]
   [[:helped (assoc good-help :receipt nil)] [:helped :receipt]]
   [[:helped (assoc good-help :mark :approve)] [:helped :mark]]
   [[:helped (assoc good-help :use :used)] [:helped :use]]
   [[:helped (assoc good-help :use [:used nil])] [:helped :use :evidence]]
   [[:helped (assoc good-help :predecessor :F)] [:helped :predecessor]]
   [[:helped (assoc good-help :date "2")] [:helped :date]]])

(deftest refuses-malformed
  (is (<= 30 (count malformed)))
  (doseq [[event field] malformed]
    (let [result (oc/read-log [(open-at "zero") event])]
      (is (= {:status :refused :reason :malformed-event :index 1 :field field} result)
          (pr-str event))))
  (is (= :malformed-log (:reason (oc/read-log '()))))
  (is (= :malformed-log (:reason (oc/read-log nil))))
  (is (= :malformed-log (:reason (oc/read-log {:log []})))))
