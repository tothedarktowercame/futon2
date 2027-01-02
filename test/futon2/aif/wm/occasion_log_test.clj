(ns futon2.aif.wm.occasion-log-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-retype :as retype]
            [futon2.aif.wm.lifecycle-retype-test :as replacement]
            [futon2.aif.wm.lifecycle-split-move-test :as division]
            [futon2.aif.wm.lifecycle-split-test :as split-example]
            [futon2.aif.wm.occasion-boundary :as ob]
            [futon2.aif.wm.occasion-boundary-test :as t]
            [futon2.aif.wm.occasion-log :as olog]
            [futon2.aif.wm.occasion-record :as oc]))

;; OccasionRecord.Example (mathlib4 5e0da7e317) through the recorder, on the
;; fixtures of occasion-boundary-test: WholeClick.Example.TwoFacts (initial,
;; m1, m2) and LifecycleStart.Example.single (seed, short-move, whole-move).

(def empty-state {:log [] :pending []})
(def week {:start 0 :end-exclusive 100 :cutoff 100})

(defn at [d click move] {:date d :place {:click click :move move :trail nil}})

(defn boundary [state view saved reading prefix coverage]
  (olog/at-boundary state view saved reading prefix "offered" coverage))

(defn moved [state view move reading]
  (:state (olog/after-move state view move reading)))

(defn closings [events]
  (filterv (fn [e] (= :closed (first e))) events))

;; ------------------------------------------------------------ TwoFacts

(def b0 (at 1 "two-facts" 0))
(def b1 (at 1 "two-facts" 1))
(def b2 (at 1 "two-facts" 2))

(defn two-facts [coverage]
  (let [r0 (boundary empty-state t/two-view t/initial b0 "c1/b0/" coverage)
        s1 (moved (:state r0) t/two-view t/m1 (t/result-at 0))
        r1 (boundary s1 t/two-view (:after t/m1) b1 "c1/b1/" coverage)
        s2 (moved (:state r1) t/two-view t/m2 (t/result-at 1))
        r2 (boundary s2 t/two-view (:after t/m2) b2 "c1/b2/" coverage)]
    {:r0 r0 :s1 s1 :r1 r1 :s2 s2 :r2 r2}))

(deftest two-facts-through-the-recorder
  (let [{:keys [r0 s1 r1 s2 r2]} (two-facts :unknown)
        other-read {:need t/other-need :at-result {:date 1 :place {:click "two-facts" :move 0 :trail 0}} :result :pass}
        first-read {:need t/first-need :at-result {:date 1 :place {:click "two-facts" :move 1 :trail 1}} :result :pass}]
    (testing "realDue and waitingNotOffered at the start"
      (is (= [[:opened {:id "c1/b0/0" :need t/other-need :at-boundary b0 :trigger "offered"}]] (:events r0)))
      (is (= [t/first-row] (:not-offered r0)))
      (is (= 1 (:not-offered-count r0)))
      (is (= [] (:open-not-due r0))))
    (testing "realPassing: the move's reads wait in :pending"
      (is (= [other-read] (:pending s1)))
      (is (= [first-read] (:pending s2))))
    (testing "other is credited at the second save, earlier than realClosed's atEnd"
      ;; OccasionRecord.witness at m1's end: other is no longer due and its
      ;; filled row is credited, so closeFrom gives a closing there.
      (is (= {:need t/other-need :result (:at-result other-read) :credit (:place b1)}
             (ob/witness t/two-view (:after t/m1) (:place b1) other-read)))
      (is (= [[:closed {:id "c1/b0/0" :date 1
                        :disposition [:done {:need t/other-need :result (:at-result other-read)
                                             :credit (:place b1)} :unknown]}]
              [:opened {:id "c1/b1/0" :need t/first-need :at-boundary b1 :trigger "offered"}]]
             (:events r1)))
      (is (= [] (get-in r1 [:state :pending]))))
    (testing "realClosed for first, at the last save; nothing is due there"
      (is (= [] (ob/due t/two-view (:after t/m2))))
      (is (= [[:closed {:id "c1/b1/0" :date 1
                        :disposition [:done {:need t/first-need :result (:at-result first-read)
                                             :credit (:place b2)} :unknown]}]]
             (:events r2)))
      ;; The same witness as realClosed's, credit aside: closeFrom takes the
      ;; credit place from the closing's reading.
      (is (= (dissoc (second (:disposition (ob/close-from "initial-work" t/two-view (:after t/m2) (t/result-at 1)
                                                          :unknown first-read))) :credit)
             (dissoc (second (:disposition (second (first (:events r2))))) :credit)))
      (is (= [] (:open-not-due r2))))
    (testing "counts: two needed, both closed; coverage is passed through"
      (is (= {:needed 2 :alone 0 :with-help 0 :still-open 0 :withdrawn-or-superseded 0 :help-unknown 2}
             (oc/counts (get-in r2 [:state :log]) week)))
      (is (= {:needed 2 :alone 2 :with-help 0 :still-open 0 :withdrawn-or-superseded 0 :help-unknown 0}
             (oc/counts (get-in (:r2 (two-facts :checked)) [:state :log]) week))))))

(deftest fit-typing-and-fill-close-in-order
  (let [view ex/view
        fit {:before ex/fresh :after (click/apply view ex/fresh ex/fitting ex/fit-reply)}
        typed {:before (:after fit) :after (click/apply view (:after fit) ex/typing ex/accept)}
        work {:before (:after typed) :after (click/apply view (:after typed) ex/fill ex/passing)}
        b0 (boundary empty-state view ex/fresh (at 1 "c" nil) "c/0/" :unknown)
        b1 (boundary (moved (:state b0) view fit (at 1 "c" 0)) view (:after fit)
                     (at 1 "c" 0) "c/1/" :unknown)
        b2 (boundary (moved (:state b1) view typed (at 1 "c" 1)) view (:after typed)
                     (at 1 "c" 1) "c/2/" :unknown)
        b3 (boundary (moved (:state b2) view work (at 1 "c" 2)) view (:after work)
                     (at 1 "c" 2) "c/3/" :unknown)
        log (get-in b3 [:state :log])
        outcomes (mapv second (closings log))]
    (is (click/delivered (:after work)))
    (is (= [:opened :closed :opened :closed :opened :closed] (mapv first log)))
    (is (= [:fit :typing :work] (mapv :kind (mapv :need (oc/openings log)))))
    (is (= ["c/0/0" "c/1/0" "c/2/0"] (mapv :id outcomes)))
    (is (= [0 1 2] (mapv #(get-in % [:disposition 1 :result :place :trail]) outcomes)))
    (is (= [nil nil {:click "c" :move 2 :trail nil}]
           (mapv #(get-in % [:disposition 1 :credit]) outcomes)))
    (is (= {:needed 3 :alone 0 :with-help 0 :still-open 0 :withdrawn-or-superseded 0 :help-unknown 3}
           (oc/counts log week)))))

;; ------------------------------------------------------------ a failed attempt and a retry

;; CONSTRUCTED from the TwoFacts fixture: the mission with the row other only.
(def single (-> t/initial
                (assoc-in [:mission :rows] [t/other-row])
                (assoc-in [:mission :want-of] {"other" #{false}})))
(def failed (t/step single t/two-view [:attempt-fill "other"]
                    [:fill "Show the other fact" (assoc ex/mismatch :hole-id "other") [] nil]))
(def retried (t/step (:after failed) t/two-view [:attempt-fill "other"]
                     [:fill "Show the other fact" (assoc ex/pass :hole-id "other" :artifact-revision "commit-2") [] nil]))

(deftest a-retry-in-a-later-click-counts-once
  (let [r0 (boundary empty-state t/two-view single (at 1 "c1" 0) "c1/b0/" :unknown)
        s1 (moved (:state r0) t/two-view failed {:date 1 :place {:click "c1" :move 0 :trail nil}})
        r1 (boundary s1 t/two-view (:after failed) (at 2 "c2" 0) "c2/b0/" :unknown)
        s2 (moved (:state r1) t/two-view retried {:date 2 :place {:click "c2" :move 0 :trail nil}})
        r2 (boundary s2 t/two-view (:after retried) (at 2 "c2" 1) "c2/b1/" :unknown)
        log (get-in r2 [:state :log])]
    (is (= [] (:pending s1)))
    (is (= [] (:events r1)))
    (is (= 1 (count (:pending s2))))
    (is (= 1 (count (oc/openings log))))
    (is (= 1 (count (closings log))))
    (is (= "c1/b0/0" (:id (second (first (closings log))))))
    (is (= 1 (:needed (oc/counts log week))))))

;; ------------------------------------------------------------ a pass now, credit later

;; CONSTRUCTED: TwoFacts with other listed first, so initial may be filled
;; assuming other (LifecycleClick.assumed); its fill passes but is credited
;; only once other is filled.
(def reordered (assoc-in t/initial [:mission :rows] [t/other-row t/first-row]))
(def first-early (t/step reordered t/two-view [:attempt-fill "initial"] [:fill t/q ex/pass ["other"] nil]))
(def other-late (t/step (:after first-early) t/two-view [:attempt-fill "other"]
                        [:fill "Show the other fact" (assoc ex/pass :hole-id "other") [] nil]))

(deftest a-pass-and-its-later-credit
  (let [r0 (boundary empty-state t/two-view reordered (at 1 "c" 0) "c/b0/" :unknown)
        first-id (some (fn [[_ o]] (when (= t/first-need (:need o)) (:id o))) (:events r0))
        s1 (moved (:state r0) t/two-view first-early {:date 1 :place {:click "c" :move 0 :trail nil}})
        r1 (boundary s1 t/two-view (:after first-early) (at 2 "c" 1) "c/b1/" :unknown)
        s2 (moved (:state r1) t/two-view other-late {:date 2 :place {:click "c" :move 1 :trail nil}})
        r2 (boundary s2 t/two-view (:after other-late) (at 3 "c" 2) "c/b2/" :unknown)
        closing (some (fn [[_ c]] (when (= first-id (:id c)) c)) (closings (:events r2)))]
    (is (= [t/other-need t/first-need] (mapv (comp :need second) (:events r0))))
    (is (= 1 (count (:pending s1))))
    (testing "nothing closed at the save after the pass; the pass stays pending"
      (is (= [] (closings (:events r1))))
      (is (= (:pending s1) (get-in r1 [:state :pending])))
      (is (= [first-id] (:open-not-due r1))))
    (testing "one closing after the credit, with the credit's place"
      (is (= 1 (count (filterv (fn [[_ c]] (= first-id (:id c))) (closings (get-in r2 [:state :log]))))))
      (is (= {:click "c" :move 2 :trail nil} (get-in closing [:disposition 1 :credit])))
      (is (= {:date 1 :place {:click "c" :move 0 :trail 0}} (get-in closing [:disposition 1 :result])))
      (is (= [] (get-in r2 [:state :pending]))))))

;; ------------------------------------------------------------ partial fit, then the whole fit

(deftest a-partial-fit-leaves-the-fit-open
  ;; partialThenFull (shortMove, wholeMove), through the recorder.
  (let [r0 (boundary empty-state t/short-view t/seed (t/dated 1) "f/b0/" :checked)
        s1 (moved (:state r0) t/short-view t/short-move (t/dated 2))
        r1 (boundary s1 t/whole-view (:after t/short-move) (t/dated 2) "f/b1/" :checked)
        s2 (moved (:state r1) t/whole-view t/whole-move (t/dated 3))
        r2 (boundary s2 t/whole-view (:after t/whole-move) (t/dated 3) "f/b2/" :checked)]
    (is (= [[:opened {:id "f/b0/0" :need t/fit-need :at-boundary (t/dated 1) :trigger "offered"}]] (:events r0)))
    (is (= [] (:events r1)))
    (is (= [[:closed (assoc (t/try-closing t/whole-view t/whole-move 3) :id "f/b0/0")]]
           (closings (:events r2))))
    ;; The typing offered after the full fit opens its own occasion.
    (is (= [(assoc t/fit-need :kind :typing)]
           (mapv (comp :need second) (filterv (fn [e] (= :opened (first e))) (:events r2)))))))

;; ------------------------------------------------------------ a statement written again

(deftest a-new-statement-is-a-new-need
  ;; The keeper's ruling: a changed version with no result is closed
  ;; before the replacement opens, even on the same date.
  (let [again (assoc-in single [:mission :rows 0 :hole :typing] {:kind :typed :statement "Show the other fact again"})
        r0 (boundary empty-state t/two-view single (at 1 "c" 0) "c/b0/" :unknown)
        r1 (boundary (:state r0) t/two-view again (at 1 "c" 1) "c/b1/" :unknown)]
    (is (= [[:closed {:id "c/b0/0" :date 1
                      :disposition [:superseded "The row's statement changed or was taken off."]}]
            [:opened {:id "c/b1/0" :need (ob/row-need again (get-in again [:mission :rows 0]) :work)
                      :at-boundary (at 1 "c" 1) :trigger "offered"}]]
           (:events r1)))
    (is (= [] (:open-not-due r1)))
    (is (= {:needed 2 :alone 0 :with-help 0 :still-open 1 :withdrawn-or-superseded 1 :help-unknown 0}
           (oc/counts (get-in r1 [:state :log]) week)))))

(deftest a-changed-text-supersedes-the-old-occasion
  (let [changed (assoc-in single [:mission :rows 0 :hole :place :reading :content-sha256] "new-hash")
        view (assoc t/two-view :text-hash "new-hash")
        opened (boundary empty-state t/two-view single (at 1 "a" nil) "a/0/" :unknown)
        next (boundary (:state opened) view changed (at 2 "b" nil) "b/0/" :unknown)]
    (is (= [:closed {:id "a/0/0" :date 2 :disposition [:superseded "The row's text changed."]}]
           (first (:events next))))
    (is (= [] (:open-not-due next)))))

(deftest an-unoffered-occasion-stays-if-its-version-is-the-same-or-its-row-left
  (let [opened (boundary empty-state t/two-view single (at 1 "a" nil) "a/0/" :unknown)
        delivered (:after retried)
        left (-> single
                 (assoc-in [:mission :rows] [])
                 (assoc-in [:mission :want-of] {}))]
    (doseq [saved [delivered left]]
      (let [next (boundary (:state opened) t/two-view saved (at 2 "b" nil) "b/0/" :unknown)]
        (is (= :ok (:status next)))
        (is (= ["a/0/0"] (:open-not-due next)))
        (is (= [] (:events next)))))))

(deftest a-result-keeps-its-occasion-open-through-a-version-change
  (let [opened (boundary empty-state t/two-view reordered (at 1 "a" nil) "a/0/" :unknown)
        state (moved (:state opened) t/two-view first-early (at 1 "a" 0))
        changed (update-in (:after first-early) [:mission :rows]
                           (fn [rows]
                             (mapv (fn [row]
                                     (if (= "initial" (get-in row [:hole :id]))
                                       (assoc-in row [:hole :typing :statement] "replacement")
                                       row))
                                   rows)))
        next (boundary state t/two-view changed (at 2 "b" nil) "b/0/" :unknown)]
    (is (= :ok (:status next)))
    (is (= (:pending state) (get-in next [:state :pending])))
    (is (= [] (closings (:events next))))
    (is (= ["a/0/1"] (:open-not-due next)))))

(deftest replacing-a-faulted-statement-ends-the-old-work-occasion
  (let [view replacement/view
        failed replacement/failed
        rewrite (:saved (retype/write view failed replacement/expected
                                      replacement/typing replacement/replacement))
        opened (boundary empty-state view failed (at 1 "a" nil) "a/0/" :unknown)
        state (moved (:state opened) view {:before failed :after rewrite} (at 1 "a" 0))
        result (boundary state view rewrite (at 1 "a" 0) "a/1/" :unknown)
        old-work (first (filterv #(= :work (get-in % [:need :kind]))
                                 (oc/openings (get-in opened [:state :log]))))
        new-work (first (filterv #(= :work (get-in % [:need :kind]))
                                 (oc/openings (:events result))))]
    (is (some? old-work))
    (is (= (:id old-work) (get-in result [:events 0 1 :id])))
    (is (= :superseded (get-in result [:events 0 1 :disposition 0])))
    (is (= replacement/new-statement (get-in new-work [:need :version 2])))
    (is (= [] (:pending state)))))

(deftest a-divided-hole-stays-listed
  (let [started (boundary empty-state division/view split-example/listed-start
                          (at 1 "a" nil) "a/0/" :unknown)
        state (moved (:state started) division/written-view
                     {:before division/drafted :after division/accepted} (at 1 "a" 0))
        result (boundary state division/written-view division/accepted (at 1 "a" 0) "a/1/" :unknown)]
    (is (true? (get-in division/accepted [:splits 0 :accepted])))
    (is (= ["a/0/0"] (:open-not-due result)))
    (is (= [] (closings (:events result))))))

;; ------------------------------------------------------------ one fill, two Needs (closeFrom's docstring)

(deftest one-fill-closes-one-need
  ;; CONSTRUCTED: two rows with the id "other" and different text hashes give
  ;; two work Needs, both due, and one fill is read for both. LifecycleClick
  ;; .writeFill replaces every row of that id with the filled row, so only one
  ;; version is credited after the move: one closing, and the other occasion
  ;; stays open and not due. No superseded closing is written.
  (let [row-b (assoc-in t/other-row [:hole :place :reading :content-sha256] "hash-b")
        dup (-> t/initial (assoc-in [:mission :rows] [t/other-row row-b]) (assoc-in [:mission :want-of] {}))
        mv (t/step dup t/two-view [:attempt-fill "other"]
                   [:fill "Show the other fact" (assoc ex/pass :hole-id "other") [] nil])
        r0 (boundary empty-state t/two-view dup (at 1 "d" 0) "d/b0/" :unknown)
        s1 (moved (:state r0) t/two-view mv {:date 1 :place {:click "d" :move 0 :trail nil}})
        r1 (boundary s1 t/two-view (:after mv) (at 2 "d" 1) "d/b1/" :unknown)]
    (is (= 2 (count (:events r0))))
    (is (= 2 (count (:pending s1))))
    (is (= 1 (count (set (mapv #(get-in % [:at-result :place]) (:pending s1))))))
    (is (= ["d/b0/0"] (mapv (comp :id second) (closings (:events r1)))))
    (is (= [:done :unknown] ((juxt first #(get % 2)) (get-in (first (closings (:events r1))) [1 :disposition]))))
    (is (= ["d/b0/1"] (:open-not-due r1)))
    (is (= [(second (:pending s1))] (get-in r1 [:state :pending])))))

;; ------------------------------------------------------------ refusals and the saved form

(deftest refusals-leave-the-state
  (let [r0 (boundary empty-state t/two-view t/initial b0 "c1/b0/" :unknown)
        again (boundary (:state r0) t/two-view (:after t/m1) b1 "c1/b0/" :unknown)]
    (is (= {:status :refused :reason :id-already-opened :id "c1/b0/0" :state (:state r0)} again)))
  ;; A split without its end mark: LifecycleClick.actions refuses the save.
  (let [r0 (boundary empty-state t/two-view t/initial b0 "c1/b0/" :unknown)
        broken (assoc (:after t/m1) :splits [{}])
        r (boundary (:state r0) t/two-view broken b1 "c1/b1/" :unknown)
        m (olog/after-move (:state r0) t/two-view {:before broken :after broken} b1)]
    (is (= {:status :refused :reason :menu :menu [:split-ended 0] :state (:state r0)} r))
    (is (= {:status :refused :reason :menu :menu [:split-ended 0] :state (:state r0)} m))))

(deftest the-log-reads-back-through-edn
  (let [log (get-in (:r2 (two-facts :unknown)) [:state :log])]
    (is (= {:status :ok :log log} (oc/read-log (edn/read-string (pr-str log)))))))

;; ------------------------------------------------------------ generated

(def saves
  [[t/two-view t/initial] [t/two-view (:after t/m1)] [t/two-view (:after t/m2)]
   [t/two-view single] [t/two-view (:after failed)] [t/two-view (:after retried)]
   [t/two-view reordered] [t/two-view (:after first-early)] [t/two-view (:after other-late)]
   [t/short-view t/seed] [t/whole-view (:after t/short-move)] [t/whole-view (:after t/whole-move)]])

(def moves
  [[t/two-view t/m1] [t/two-view t/m2] [t/two-view failed] [t/two-view retried]
   [t/two-view first-early] [t/two-view other-late] [t/short-view t/short-move] [t/whole-view t/whole-move]])

(defn- open-needs-distinct? [log cutoff]
  (let [needs (mapv :need (olog/open-occasions log cutoff))]
    (= (count needs) (count (set needs)))))

(defn- generated-step [rng n state]
  (if (< (.nextInt rng 3) 2)
    (let [[view saved] (get saves (.nextInt rng (count saves)))
          reading (at n "g" n)
          r (boundary state view saved reading (str "g" n "/") (if (.nextBoolean rng) :checked :unknown))
          log (get-in r [:state :log])
          twice (boundary (:state r) view saved reading (str "g" n "/again/") :unknown)
          ids (mapv :id (oc/openings log))]
      (is (= :ok (:status r)))
      (is (= (count ids) (count (set ids))) "no id opened twice")
      (is (open-needs-distinct? log n) "never two open occasions with one Need")
      (is (= [] (:events twice)) "a boundary given twice adds nothing")
      (is (= (oc/counts log week) (oc/counts (get-in twice [:state :log]) week)))
      (:state r))
    (let [[view move] (get moves (.nextInt rng (count moves)))]
      (moved state view move (at n "g" n)))))

(deftest generated-logs-keep-their-invariants
  ;; Seed 6801, 400 steps over the fixture saves and moves above.
  (let [rng (java.util.Random. 6801)
        log (:log (reduce (fn [state n] (generated-step rng n state)) empty-state (range 400)))]
    ;; The generated run is not vacuous: it opens and closes occasions.
    (is (< 10 (count (oc/openings log))))
    (is (< 5 (count (closings log))))))

(defn typing-opening [row]
  [:opened {:id row :need {:mission "mission" :scope [:row row] :kind :typing
                          :version [:text "text-1"]}
            :at-boundary (at 1 "example" nil) :trigger "fit can be typed"}])

(defn typing-closing [row date coverage]
  [:closed {:id row :date date
            :disposition [:done {:need (get-in (typing-opening row) [1 :need])
                                 :result (at date "example" nil) :credit nil} coverage]}])

(deftest recovered-operator-answers-follow-the-restored-rows-and-the-cursor
  (let [typing (typing-opening "two")
        fit (-> (typing-opening "fit-row") (assoc-in [1 :need :kind] :fit))
        work (-> (typing-opening "work-row")
                 (assoc-in [1 :need :kind] :work)
                 (assoc-in [1 :need :version] [:statement "text-1" "statement"]))
        ended (typing-opening "done")
        log [typing fit work ended (typing-closing "done" 1 :unknown)]
        state {:log log :pending []}
        trail [[:operator-answer 0 "Already read" "old" true ["two"]]
               [:operator-answer 0 "This is now possible" "operator-turn-2" true ["two" "done"]]
               [:operator-answer 0 "Wait" "wait" false []]
               [:operator-answer 0 "No recorded step" "other" true ["unrecorded"]]
               [:operator-answer 0 "Still possible" "operator-turn-3" true ["two"]]]
        help {:id "two" :need (get-in typing [1 :need]) :date 2 :receipt "operator-turn-2"
              :mark nil :use :unknown :predecessor nil}
        events [[:helped help] [:helped (assoc help :receipt "operator-turn-3")]]
        recovered (olog/after-operator-answers state trail 1 2)
        again (olog/after-operator-answers (:state recovered) trail (:trail recovered) 3)]
    (is (= {:status :ok :state {:log (into log events) :pending []}
            :trail 5 :events events} recovered))
    (is (= {:status :ok :state (:state recovered) :trail 5 :events []} again))
    (is (= :refused (:status (olog/after-operator-answers state trail 6 2))))
    (is (oc/relevant-help? (second typing) 3 help))
    (is (not (oc/relevant-help? (second typing) 1 help)))
    (is (not (oc/relevant-help? (second typing) 3 (assoc help :receipt ""))))
    (is (not (oc/relevant-help? (second fit) 3 help)))))

(deftest recorded-unknown-use-remains-unknown-when-the-step-is-done
  ;; OccasionRecord.Example.fourTyping, and the same log with an operator
  ;; answer whose use is unknown in place of the witnessed clarification.
  (let [opened (mapv typing-opening ["one" "two" "three" "four"])
        need (get-in (typing-opening "two") [1 :need])
        closings [(typing-closing "one" 3 :checked)
                  (typing-closing "two" 3 :checked)
                  (typing-closing "four" 4 :unknown)]
        recorded (into (conj opened [:helped {:id "two" :need need :date 2 :receipt "operator-turn-2"
                                              :mark :clarify :use [:used (:place (at 2 "example" nil))]
                                              :predecessor nil}])
                       closings)
        with-answer (olog/after-operator-answers
                     {:log opened :pending []}
                     [[:operator-answer 0 "This is now possible" "operator-turn-2" true ["two"]]] 0 2)
        unknown (into (get-in with-answer [:state :log]) closings)
        period {:start 1 :end-exclusive 8 :cutoff 7}]
    (is (= :ok (:status (oc/read-log recorded))))
    (is (= {:needed 4 :alone 1 :with-help 1 :still-open 1 :withdrawn-or-superseded 0
            :help-unknown 1} (oc/counts recorded period)))
    (is (= {:needed 4 :alone 1 :with-help 0 :still-open 1 :withdrawn-or-superseded 0
            :help-unknown 2} (oc/counts unknown period)))))

(deftest real-closed-work-with-an-unchecked-answer
  (let [before (get-in (two-facts :unknown) [:r0 :state])
        next (olog/after-operator-answers
              before [[:operator-answer 0 "The row is ready again" "work-answer" true ["other"]]] 0 1)
        s1 (moved (:state next) t/two-view t/m1 (t/result-at 0))
        r1 (boundary s1 t/two-view (:after t/m1) b1 "c1/b1/" :unknown)
        s2 (moved (:state r1) t/two-view t/m2 (t/result-at 1))
        r2 (boundary s2 t/two-view (:after t/m2) b2 "c1/b2/" :unknown)]
    (is (= 1 (count (:events next))))
    (is (= (get-in (two-facts :unknown) [:r2 :events]) (:events r2)))
    (is (= {:needed 2 :alone 0 :with-help 0 :still-open 0 :withdrawn-or-superseded 0
            :help-unknown 2} (oc/counts (get-in r2 [:state :log]) week)))))
