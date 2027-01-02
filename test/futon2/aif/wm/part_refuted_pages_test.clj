(ns futon2.aif.wm.part-refuted-pages-test
  "Pages after a part is found impossible as it is stated (LifecycleClick
   Refuted.Note, EntryOn.partRefuted, Refuted.recorded, SplitEntry.active at
   mathlib4 6c69a2b116). Every note here is made by the base's own functions:
   whole/click with a :with-reading reply, or lifecycle-part-refuted/retire."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.click-briefing :as brief]
            [futon2.aif.wm.click-ending :as ending]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-part-refuted :as refuted]
            [futon2.aif.wm.lifecycle-part-refuted-test :as parts]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-test :as example]
            [futon2.aif.wm.lifecycle-start-test :as start]
            [futon2.aif.wm.plan-steps :as plan-steps]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as scenario]))

(defn- following [input result]
  (let [trace (get-in result [:record :trace])]
    (assoc input :saved (:store result) :view (constantly (:view trace))
           :patterns (constantly (:patterns trace)))))

(defn- not-done [id statement]
  [:not-done {:row id :statement statement :worker "worker" :reason "cannot produce this part"
              :receipt "work-B" :assumptions []}])

(defn- four-clicks
  "PartRefutedClick.threeClicks and the click after it (V-LEAN-151)."
  []
  (let [input (#'scenario/split-input)
        normal @#'scenario/split-reply
        r1 (whole/click input normal)
        i2 (following input r1)
        r2 (whole/click i2 normal)
        i3 (following input r2)
        try-b [:attempt-fill "B"]
        response [:with-reading (not-done "B" (:statement example/b)) 0 (parts/impossible "B")]
        reply (fn [s v a] (if (= a try-b) response (normal s v a)))
        r3 (whole/click i3 reply)
        i4 (following i3 r3)
        r4 (whole/click i4 reply)]
    {:traces (mapv #(get-in % [:record :trace]) [r1 r2 r3 r4])
     :befores [nil (get (:saved i2) "a") (get (:saved i3) "a") (get (:saved i4) "a")]}))

(defn- ending-of [trace]
  {:kind (first (:ending trace)) :reasons (second (:ending trace)) :saved "a.edn"
   :moves (count (:moves trace))})

(defn- page-of [trace before]
  (ending/page (assoc (ending-of trace) :mission "a") before
               (mapv (fn [move] {:record move :saved? true}) (:moves trace))))

(defn- click-of [directory trace before]
  {:directory directory :decision {:kind :work :row {:id "a"} :before before}
   :ending (ending-of trace)
   :moves (vec (map-indexed (fn [i move] {:n (inc i) :record move :write {:status :written}})
                            (:moves trace)))
   :errors [] :old? false})

(defn- occurrences [text part]
  (count (re-seq (re-pattern (java.util.regex.Pattern/quote part)) text)))

(def ^:private third-note-text
  (str "judge found that the part \"B\" cannot be done as it is stated. Judge's note: proof (revision later).\n"
       "The division \"two facts\" of the hole \"initial\" ended. Its part names stay used.\n"
       "The hole \"initial\" came back without a statement.\n"
       "The part \"A\" stayed. Its result counts now.\n"
       "The part \"B\" left.\n"
       "This counts as one failed attempt."))

(deftest three-clicks-then-a-hand-back
  ;; PartRefutedClick.threeClicks, chances, returnedPart; the fourth click
  ;; only hands the mission back.
  (let [{:keys [traces befores]} (four-clicks)
        [_ second-trace third-trace fourth-trace] traces
        second-after (:last second-trace)
        [move] (:moves third-trace)
        after (:after move)
        note (second (peek (:trail after)))
        fill-a (some #(when (= :fill (first %)) %) (:trail second-after))
        [not-done-entry] (filterv #(= :not-done (first %)) (:trail after))
        third (page-of third-trace (get befores 2))
        fourth (page-of fourth-trace (get befores 3))]
    ;; The states after each click.
    (is (= [27/28 243/244] [(get fill-a 3) (get fill-a 4)]))
    (is (= [18/19 2/3] [(:prior (second not-done-entry)) (:posterior (second not-done-entry))]))
    (is (= [false] (mapv :ended (:splits second-after))))
    (is (= ["initial" "A"] (mapv #(get-in % [:hole :id]) (get-in after [:mission :rows]))))
    (is (= [81/122 243/244] (mapv :belief (get-in after [:mission :rows]))))
    (is (= [nil "initial" ["A"] ["B"] [0] ["A"]]
           ((juxt :reason :parent :stayed :removed :ended :credited) note)))
    (is (= [true] (mapv :ended (:splits after))))
    ;; The page tells the note, once, and no second failure.
    (is (= third-note-text (ending/entry-text (:before move) after (peek (:trail after)))))
    (is (str/includes? third (str "Belief that this work can be done: now 2/3.\n" third-note-text)))
    (is (= 1 (occurrences third "failed attempt")))
    (is (str/includes? (page-of second-trace (get befores 1)) "Chance of success: 27/28."))
    ;; The ended division is not restored on the page (endedRestored).
    (is (empty? (ending/split-results move)))
    (is (not (str/includes? third "open again")))
    (is (empty? (:moves fourth-trace)))
    (is (not (str/includes? fourth "judge found")))
    ;; plan-steps: no division left after the note; one before it.
    (is (false? (#'plan-steps/division-left? (:splits after))))
    (is (true? (#'plan-steps/division-left? (:splits second-after))))
    ;; The briefing.
    (let [briefing (brief/page {:clicks [(click-of "c3" third-trace (get befores 2))
                                         (click-of "c4" fourth-trace (get befores 3))]})]
      (is (str/includes? briefing "1 part found impossible as stated."))
      (is (not (str/includes? briefing "as impossible was refused")))
      ;; The refuted part and the hand-back are both clicks that got nowhere.
      (is (str/includes? briefing "\n2 clicks got nowhere."))
      (is (str/includes? briefing (str "c4 · a\nThe benefit is not in the record.\n"
                                       "You have not given a verdict. None is needed.\n"
                                       "This click made no move and tried no work. "
                                       "It only handed the mission back to you.")))
      (is (str/includes? briefing (str "worker reported “not done”. cannot produce this part\n"
                                       third-note-text))))))

(def ^:private refusal-words
  {:no-standing-split "no standing division was found at the place it named"
   :not-open "it named a part that was not an open part of that division"
   :not-independent "the judge was not named, was the author of the work, or did not use the agreed instrument"
   :not-mismatch "the reading did not say that the work failed to match the statement"
   :used-revision "the judge's note had no revision, or its revision had already been used for this hole"})

(deftest each-refusal-in-words-and-no-row-changed
  ;; LifecycleSplit.Refuted.refusal, badReading, PartRefutedClick.refusedReading.
  (let [before (:saved (split/split-row example/initial example/plan))
        reading (parts/impossible "B")
        cases [["B" 9 reading :no-standing-split]
               ["A" 0 reading :not-open]
               ["B" 0 (assoc reading :judge "") :not-independent]
               ["B" 0 (assoc reading :value :passing-witness) :not-mismatch]
               ["B" 0 (assoc reading :artifact-revision "commit") :used-revision]]]
    (doseq [[row index reading reason] cases]
      (let [{:keys [saved note]} (refuted/retire before row index reading)
            text (ending/entry-text before saved [:part-refuted note])]
        (is (= reason (:reason note)))
        (is (= before saved))
        (is (str/includes? text (str "The click refused this reading, because " (get refusal-words reason) ".")))
        (is (str/includes? text "\nNo row changed."))
        (is (not (str/includes? text "came back")))
        (is (not (str/includes? text "failed attempt")))))
    (is (str/starts-with? (ending/entry-text before before
                                             [:part-refuted (:note (refuted/retire before "B" 0 (assoc reading :judge "")))])
                          "An unnamed judge found"))))

(defn- part-return
  "PartReturn: A is divided into T (built) and U, then B, which needed A,
   into X and Y, which need T and U."
  []
  (let [split-part (fn [id goal share] (#'example/part id id goal share))
        split-as (fn [saved parent goal ps]
                   (:saved (split/split-row {:saved saved} (#'example/plan-for parent "Combine" goal ps))))
        text "Name required."
        conditions (assoc example/conditions :conditions
                          (mapv (fn [i] {:words (str (get (vec text) i)) :place [i (inc i)]
                                         :ticked false :fact i}) (range 5)))
        init (:saved (click/resume (first start/fixtures) 0 nil conditions))
        root (split/from-list (click/find-row init "initial") conditions)
        one (split-as init root #{0 1 2 3 4}
                      [(split-part "A" #{0 1} 3/4) (assoc (split-part "B" #{2 3 4} 2/3) :needs ["A"])])
        two (split-as one (click/find-row one "A") #{0 1}
                      [(#'example/built-part (split-part "T" #{0 1 4} 55/56)) (split-part "U" #{2 4} 54/55)])
        three (split-as two (click/find-row two "B") #{2 3 4}
                        [(split-part "X" #{2} 37/38) (split-part "Y" #{3 4} 36/37)])]
    three))

(deftest part-return-turns-the-need-on-u-to-a
  ;; PartReturn: after U is found impossible, X and Y, which needed T and
  ;; U, now need A. The note's :redirected is told old then new.
  (let [three (part-return)
        {:keys [saved note]} (refuted/retire three "U" 1 (parts/impossible "U"))
        page (ending/entry-text three saved [:part-refuted note])]
    (is (= [["X" ["T" "U"] ["A"]] ["Y" ["T" "U"] ["A"]]] (:redirected note)))
    (is (str/includes? page "\nThe hole \"X\" needed \"T\", \"U\". It now needs \"A\"."))
    (is (str/includes? page "\nThe hole \"Y\" needed \"T\", \"U\". It now needs \"A\"."))
    (is (str/includes? page "\nThe part \"T\" stayed. Its result counts now."))
    (is (str/includes? page "\nA division without a name, of the hole \"A\" ended."))))

(deftest a-part-that-stayed-and-does-not-count-yet
  ;; Refuted.recorded: :credited is creditedRows of the new table, so a part
  ;; can stay and not be credited. In PartReturn the click offers the work
  ;; for X while U is still open (LifecycleClick.actions); X passes. When Y
  ;; is found impossible, X stays, and it still needs U, which is open, so
  ;; its result does not count yet (creditOrWait).
  (let [three (part-return)
        offered (click/actions example/view three)
        passed (#'parts/pass three "X")
        {:keys [saved note]} (refuted/retire passed "Y" (refuted/standing-split passed "Y")
                                             (parts/impossible "Y"))
        page (ending/entry-text passed saved [:part-refuted note])]
    (is (some #{[:attempt-fill "X"]} offered))
    (is (= [nil "B" ["X"] ["Y"] ["T"]]
           ((juxt :reason :parent :stayed :removed :credited) note)))
    (is (str/includes? page "\nThe part \"X\" stayed. Its result does not count yet."))
    (is (not (str/includes? page "Its result counts now.")))))

(deftest nested-lower-division-ends-outer-stands
  ;; LifecyclePartRefuted Cases.nested.
  (let [ledger (split/split-row (split/split-row example/nested-start example/outer-plan)
                                example/inner-plan)
        before (:saved ledger)
        {:keys [saved note]} (refuted/retire before "Y" (refuted/standing-split before "Y")
                                             (parts/impossible "Y"))
        page (ending/entry-text before saved [:part-refuted note])]
    (is (= [1] (:ended note)))
    (is (= [false true] (mapv :ended (:splits saved))))
    (is (str/includes? page "\nA division without a name, of the hole \"A\" ended."))
    (is (= 1 (occurrences page " ended.")))
    (is (str/includes? page "\nThe hole \"A\" came back without a statement."))
    (is (true? (#'plan-steps/division-left? (:splits saved))))))

(deftest a-withdrawn-result-names-the-needs-it-lost
  ;; LifecyclePartRefuted Cases.Counterexample.withdrawn: C's result is
  ;; withdrawn; it stays, open again, and its needs turn to the parent.
  (let [before (#'parts/pass (#'parts/four-facts true) "C")
        {:keys [saved note]} (refuted/retire before "B" (refuted/standing-split before "B")
                                             (parts/impossible "B"))
        page (ending/entry-text before saved [:part-refuted note])]
    (is (= ["C"] (:reopened note)))
    (is (str/includes? page (str "\nThe result for the hole \"C\" was withdrawn. The needs it lost, "
                                 "with what is now missing: \"B\" (3). The hole stays, open again.")))
    (is (str/includes? page "\nThe hole \"C\" needed \"A\", \"B\". It now needs \"initial\"."))))

(deftest a-division-ended-earlier-is-not-restored-again
  ;; LifecyclePartRefuted Cases.Again: the hole is divided a second time
  ;; after its first division ended. When the second division completes,
  ;; only the standing division returns the hole (SplitEntry.active).
  (let [installed (:saved (split/split-row example/nested-start example/outer-plan))
        after (:saved (refuted/retire (#'parts/pass installed "B") "A"
                                      (refuted/standing-split (#'parts/pass installed "B") "A")
                                      (parts/impossible "A")))
        parent (assoc-in (click/find-row after "initial") [:hole :typing]
                         {:kind :typed :statement "Combination"})
        before (assoc-in after [:mission :rows 0] parent)
        x (assoc example/nested-x :share 29/40)
        y (assoc example/nested-y :share 18/29 :goal #{1 2})
        next (assoc (#'example/plan-for parent "Combination" #{0 1 2} [x y]) :name "second")
        new (:saved (split/split-row {:saved before} next))
        with-x (#'parts/pass new "X")
        with-y (#'parts/pass with-x "Y")
        results (ending/split-results {:action [:attempt-fill "Y"] :before with-x :after with-y})]
    (is (= [true false] (mapv :ended (:splits new))))
    (is (some? (click/find-row with-y "initial")))
    (is (= 1 (count results)))
    (is (str/starts-with? (first results) "The hole \"initial\""))))
