(ns futon2.aif.wm.occasion-boundary-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-start :as ls]
            [futon2.aif.wm.lifecycle-start-test :as start]
            [futon2.aif.wm.occasion-boundary :as ob]
            [futon2.aif.wm.occasion-record :as oc]
            [futon2.aif.wm.whole-click :as whole]))

;; OccasionRecord.Example.FitExamples and RealClick at mathlib4 5e0da7e317,
;; on the Clojure fixtures that already stand for LifecycleStart.Example.single
;; (lifecycle-click-test) and WholeClick.Example.TwoFacts (whole-click-test).

(defn dated [d] {:date d :place {:click "example" :move nil :trail nil}})

(defn step
  "WholeClick.step with a decision that names only its action."
  [saved view action verdict]
  (:move (whole/step saved view {:action action} verdict)))

;; ------------------------------------------------------------ FitExamples

(def seed (assoc-in ex/fresh [:mission :want-of "initial"] #{true false}))   ; OmissionExample.startTwo
(def short-fit (assoc ex/p :square {:if #{} :however #{true} :because #{} :then #{true}}
                      :cite {true {:start-byte 0 :end-byte 14}}))
(def whole-fit (assoc short-fit :pattern ["whole" "whole-v1"]
                      :square {:if #{} :however #{true} :because #{} :then #{true false}}))
(def short-view ex/view)                                                      ; oneView
(def whole-view (assoc ex/view :library [(ex/listing ["name" "name-v1"]) (ex/listing ["whole" "whole-v1"])]))
(def short-move (step seed short-view [:fit-row "initial"] [:fit [[short-fit "only true" click/fit-yes]]]))
(def whole-move (step (:after short-move) whole-view [:fit-row "initial"] [:fit [[whole-fit "both facts" click/fit-yes]]]))
(def fit-need (ob/row-need seed (get-in seed [:mission :rows 0]) :fit))

(defn try-closing [view move d]
  (let [read (first (ob/reads view move (dated d) fit-need))]
    (if (nil? read) nil (ob/close-from "fit" view (:after move) (dated d) :checked read))))

(deftest single-row-menus
  ;; shortSaved, wholeSaved, singleRowMenus
  (is (= 1 (count (:trail (:after short-move)))))
  (is (= 2 (count (:trail (:after whole-move)))))
  (is (= {:mission "a" :scope [:row "initial"] :kind :fit :version [:text "hash"]} fit-need))
  (is (= [fit-need] (ob/due short-view seed)))
  (is (= [fit-need] (ob/due whole-view (:after short-move))))
  (is (not (some #{fit-need} (ob/due whole-view (:after whole-move)))))
  ;; After the full fit the row's typing is offered and due; the key that
  ;; does not cover what the row owes gives no witness (typingKeys).
  (let [typing-need (assoc fit-need :kind :typing)
        other (assoc-in (get-in seed [:mission :rows 0]) [:hole :id] "other")
        two (-> (:after whole-move)
                (assoc-in [:mission :rows 1] other)
                (assoc-in [:mission :want-of "other"] #{:other}))]
    (is (= [typing-need] (ob/due whole-view (:after whole-move))))
    (is (= [[:type-hole "initial" ["whole" "whole-v1"]] [:fit-row "other"] :stop] (click/actions whole-view two)))
    (is (= [typing-need (assoc fit-need :scope [:row "other"])] (ob/due whole-view two)))
    (is (nil? (ob/witness whole-view (:after whole-move) (:place (dated 3))
                          {:need fit-need :at-result (dated 3) :result [:fit ["name" "name-v1"]]})))
    (is (some? (ob/witness whole-view (:after whole-move) (:place (dated 3))
                           {:need fit-need :at-result (dated 3) :result [:fit ["whole" "whole-v1"]]})))))

(deftest partial-then-full
  ;; partialThenFull, with the reads it is built from.
  (is (= [{:need fit-need :at-result {:date 2 :place {:click "example" :move nil :trail 0}}
           :result [:fit ["name" "name-v1"]]}]
         (ob/reads short-view short-move (dated 2) fit-need)))
  (is (= [{:need fit-need :at-result {:date 3 :place {:click "example" :move nil :trail 1}}
           :result [:fit ["whole" "whole-v1"]]}]
         (ob/reads whole-view whole-move (dated 3) fit-need)))
  (is (nil? (try-closing short-view short-move 2)))
  (is (some? (try-closing whole-view whole-move 3)))
  (is (= {:id "fit" :date 3
          :disposition [:done {:need fit-need :result {:date 3 :place {:click "example" :move nil :trail 1}}
                               :credit nil} :checked]}
         (try-closing whole-view whole-move 3)))
  ;; V-LEAN-172 point 2: one open, nothing settled, then one settled, once.
  (let [opened [[:opened {:id "fit" :need fit-need :at-boundary (dated 1) :trigger "offered"}]]
        week {:start 1 :end-exclusive 8 :cutoff 7}]
    (is (= {:needed 1 :alone 0 :with-help 0 :still-open 1 :withdrawn-or-superseded 0 :help-unknown 0}
           (oc/counts opened week)))
    (is (= {:needed 1 :alone 1 :with-help 0 :still-open 0 :withdrawn-or-superseded 0 :help-unknown 0}
           (oc/counts (conj opened [:closed (try-closing whole-view whole-move 3)]
                            [:closed (try-closing whole-view whole-move 3)]) week)))))

(def closed-write
  (assoc seed :trail [[:no-answer {:who "writer" :words "cannot supply" :request :write
                                   :row "initial" :text-hash "hash"}]]))
(def operator-row (-> (get-in seed [:mission :rows 0])
                      (assoc-in [:hole :typing] {:kind :typed :statement "both facts"})
                      (assoc-in [:hole :resolver] {:kind :operator})))
(def reserved (assoc-in seed [:mission :rows] [operator-row]))

(deftest closed-write-not-offered
  ;; closedWriteNotOffered
  (is (= [(get-in seed [:mission :rows 0])] (ob/not-offered short-view closed-write)))
  (is (= 1 (ob/not-offered-count short-view closed-write)))
  (is (= [] (ob/due short-view closed-write))))

(deftest operator-not-offered
  ;; operatorNotOffered
  (is (= [operator-row] (ob/not-offered short-view reserved)))
  (is (= 1 (ob/not-offered-count short-view reserved))))

;; ------------------------------------------------------------ RealClick

(def q "The checker rejects empty names and accepts x")
(def x (first start/fixtures))
(def two-view (assoc ex/view :library []))
(def first-row (-> (ls/row x)
                   (assoc-in [:hole :typing] {:kind :typed :statement q})
                   (assoc :needs ["other"])))
(def other-row (-> (ls/row x)
                   (assoc-in [:hole :id] "other")
                   (assoc-in [:hole :typing] {:kind :typed :statement "Show the other fact"})))
(def initial (-> (click/fresh x true)
                 (assoc-in [:mission :rows] [first-row other-row])
                 (assoc-in [:mission :want-of] {"initial" #{true} "other" #{false}})))
(def m1 (step initial two-view [:attempt-fill "other"]
              [:fill "Show the other fact" (assoc ex/pass :hole-id "other") [] nil]))
(def m2 (step (:after m1) two-view [:attempt-fill "initial"] [:fill q ex/pass [] nil]))
(def other-need (ob/row-need initial other-row :work))
(def first-need (ob/row-need initial first-row :work))
(defn result-at [move] {:date 1 :place {:click "two-facts" :move move :trail nil}})

(deftest first-menu
  ;; firstMenu, firstDue, waitingNotOffered
  (is (= [[:attempt-fill "other"] :stop] (click/actions two-view initial)))
  (is (= {:mission "a" :scope [:row "other"] :kind :work :version [:statement "hash" "Show the other fact"]}
         other-need))
  (is (= [other-need] (ob/due two-view initial)))
  (is (= [first-row] (ob/not-offered two-view initial)))
  (is (= 1 (ob/not-offered-count two-view initial))))

(deftest real-due
  ;; secondDue, realDue (the two moves of WholeClick.Example.TwoFacts.whole)
  (is (= [first-need] (ob/due two-view (:after m1))))
  (is (= [[other-need] [first-need]] [(ob/before-move two-view m1) (ob/before-move two-view m2)])))

(deftest real-passing
  ;; realPassing
  (is (= [{:need other-need :at-result {:date 1 :place {:click "two-facts" :move 0 :trail 0}} :result :pass}]
         (ob/reads two-view m1 (result-at 0) other-need)))
  (is (= [{:need first-need :at-result {:date 1 :place {:click "two-facts" :move 1 :trail 1}} :result :pass}]
         (ob/reads two-view m2 (result-at 1) first-need)))
  ;; A Need not due before the move reads nothing, even where an entry would pass.
  (is (= [] (ob/reads two-view m1 (result-at 0) first-need)))
  (is (= [] (ob/reads two-view {:before initial :after (:after m2)} (result-at 1) first-need)))
  (is (= 1 (count (ob/reads two-view {:before initial :after (:after m2)} (result-at 1) other-need)))))

(deftest real-closed
  ;; realClosed
  (let [at-end (result-at 1)
        other (ob/close-from "other-work" two-view (:after m2) at-end :unknown
                             (first (ob/reads two-view m1 (result-at 0) other-need)))
        mine (ob/close-from "initial-work" two-view (:after m2) at-end :unknown
                            (first (ob/reads two-view m2 (result-at 1) first-need)))]
    (is (some? other))
    (is (some? mine))
    (is (= [:done {:need other-need :result {:date 1 :place {:click "two-facts" :move 0 :trail 0}}
                   :credit (:place at-end)} :unknown]
           (:disposition other)))
    (is (= [] (ob/due two-view (:after m2))))
    ;; Still due at m1's end, so no witness there.
    (is (nil? (ob/close-from "initial-work" two-view (:after m1) at-end :unknown
                             {:need first-need :at-result (result-at 1) :result :pass})))
    ;; A passing result on a row that is not credited gives no witness.
    (is (= [first-row] (ob/not-offered two-view initial)))
    (is (nil? (ob/witness two-view initial (:place at-end) {:need first-need :at-result at-end :result :pass})))
    ;; A typing witness needs the row typed with that very statement.
    (let [k (ob/row-need initial other-row :typing)]
      (is (some? (ob/witness two-view initial (:place at-end) {:need k :at-result at-end :result [:typing "Show the other fact"]})))
      (is (nil? (ob/witness two-view initial (:place at-end) {:need k :at-result at-end :result [:typing "another"]}))))
    ;; Another mission's Need has no witness.
    (is (nil? (ob/witness two-view (:after m2) (:place at-end)
                          {:need (assoc other-need :mission "b") :at-result at-end :result :pass})))))

(deftest boundary-openings
  ;; Item 5: notOffered is returned beside the events; the events alone do not give it back.
  (let [result (ob/boundary-openings two-view initial (result-at 0) "offered" ["w-other"])]
    (is (= {:status :ok
            :events [[:opened {:id "w-other" :need other-need :at-boundary (result-at 0) :trigger "offered"}]]
            :not-offered [first-row] :not-offered-count 1}
           result))
    (is (= :ok (:status (oc/read-log (:events result))))))
  (is (= {:status :refused :reason :ids-do-not-match-due :due 1 :ids 0}
         (ob/boundary-openings two-view initial (result-at 0) "offered" [])))
  ;; CONSTRUCTED end to end on the two-facts click: open at each boundary,
  ;; close from the last save with unknown coverage.
  (let [open1 (:events (ob/boundary-openings two-view initial (result-at 0) "offered" ["w-other"]))
        open2 (:events (ob/boundary-openings two-view (:after m1) (result-at 1) "offered" ["w-initial"]))
        close (fn [id m k at]
                [:closed (ob/close-from id two-view (:after m2) (result-at 1) :unknown
                                        (first (ob/reads two-view m (result-at at) k)))])
        log (-> open1 (into open2)
                (conj (close "w-other" m1 other-need 0) (close "w-initial" m2 first-need 1)))]
    (is (= {:needed 2 :alone 0 :with-help 0 :still-open 0 :withdrawn-or-superseded 0 :help-unknown 2}
           (oc/counts log {:start 0 :end-exclusive 2 :cutoff 1})))))

;; ------------------------------------------------------------ accepted

(deftest accepted-entries
  (let [note (assoc ex/note :pattern ["name" "name-v1"])
        text-need {:mission "a" :scope [:row "initial"] :kind :fit :version [:text "hash"]}
        crumb {:before (get-in ex/fresh [:mission :rows 0 :hole])
               :observation {:verdict :adequate :proposal "proposal"}
               :after (assoc (get-in ex/fresh [:mission :rows 0 :hole]) :typing {:kind :typed :statement "proposal"})}
        typing-need (assoc text-need :kind :typing)
        work-need {:mission "a" :scope [:row "initial"] :kind :work :version [:statement "hash" "proposal"]}]
    (is (= [:fit ["name" "name-v1"]] (ob/accepted [:fitted note :fits #{}] text-need)))
    (is (= [:typing "proposal"] (ob/accepted [:typing crumb #{} :adequate #{} #{} ""] typing-need)))
    (is (= :pass (ob/accepted [:fill "proposal" ex/pass 1/2 9/10 [] nil] work-need)))
    (testing "refusedEntry, unansweredEntry, negativeFit, fitDidNotPass, inadequateTyping, workFailed, workReported, returnedEntry"
      (doseq [[entry k] [[[:rejected [:fit-row "initial"] :wrong-row nil] text-need]
                         [[:no-answer {:who "w" :words "x" :request :write :row "initial" :text-hash "hash"}] text-need]
                         [[:none-fits {:tension "t" :fitter "f" :text-hash "hash" :row "initial"}] text-need]
                         [[:fitted note :does-not #{}] text-need]
                         [[:fitted note :could-not-say #{}] text-need]
                         [[:typing (assoc-in crumb [:observation :verdict] :inadequate) #{} :inadequate #{} #{} ""] typing-need]
                         [[:fill "proposal" ex/mismatch 1/2 1/10 [] nil] work-need]
                         [[:not-done {:statement "proposal" :row "initial"}] work-need]
                         [[:returned {} false] work-need]]]
        (is (nil? (ob/accepted entry k)) (pr-str (first entry)))))
    ;; The target decides: wrong row, wrong text, wrong kind, wrong statement.
    (is (nil? (ob/accepted [:fitted note :fits #{}] (assoc text-need :scope [:row "other"]))))
    (is (nil? (ob/accepted [:fitted note :fits #{}] (assoc text-need :version [:text "other"]))))
    (is (nil? (ob/accepted [:fitted (assoc note :judge "author") :fits #{}] text-need)))
    (is (nil? (ob/accepted [:fitted note :fits #{}] typing-need)))
    (is (nil? (ob/accepted [:typing (assoc-in crumb [:before :typing] {:kind :typed :statement "p"}) #{} :adequate #{} #{} ""]
                           typing-need)))
    (is (nil? (ob/accepted [:fill "other" ex/pass 1/2 9/10 [] nil] work-need)))
    (is (nil? (ob/accepted [:fill "proposal" (assoc ex/pass :hole-id "other") 1/2 9/10 [] nil] work-need)))))

(deftest versions
  (is (= [:text "hash"] (ob/version (get-in ex/fresh [:mission :rows 0]) :work)))
  (is (= [:statement "hash" q] (ob/version first-row :work)))
  (is (= [:text "hash"] (ob/version first-row :typing)))
  (is (= [:statement "hash" "done"]
         (ob/version (assoc-in first-row [:hole :typing] {:kind :filled :statement "done"}) :work)))
  (is (= [fit-need] (ob/due-row short-view seed (get-in seed [:mission :rows 0])))))

;; ------------------------------------------------------------ from review R-OC-2 (claude-47)

(deftest still-due-with-duplicate-ids
  ;; witness: a Need still due has no witness. With unique ids the other
  ;; conditions already exclude it; two rows with the id "other" (A filled and
  ;; credited, B typed with the same statement, no goals) give the same work
  ;; Need, due through B and credited through A (R-OC-2 section 4, m3).
  (let [row-a (assoc-in other-row [:hole :typing] {:kind :filled :statement "Show the other fact"})
        dup (-> initial (assoc-in [:mission :rows] [row-a other-row]) (assoc-in [:mission :want-of] {}))
        k (ob/row-need dup other-row :work)
        at {:date 2 :place {:click "c" :move nil :trail nil}}
        read {:need k :at-result at :result :pass}]
    (is (= k (ob/row-need dup row-a :work)))
    (is (= [[:attempt-fill "other"] :stop] (click/actions two-view dup)))
    (is (= [k k] (ob/due two-view dup)))
    (is (nil? (ob/witness two-view dup (:place at) read)))
    ;; Without B the same read has a witness, credited here.
    (is (= {:need k :result at :credit (:place at)}
           (ob/witness two-view (assoc-in dup [:mission :rows] [row-a]) (:place at) read)))))

(deftest fit-witness-needs-the-same-need
  ;; witness, fit: rowNeed s r .fit = read.need. A fit read for an older
  ;; text version has no witness (R-OC-2, m4).
  (let [at (dated 3)
        read {:need fit-need :at-result at :result [:fit ["whole" "whole-v1"]]}]
    (is (some? (ob/witness whole-view (:after whole-move) (:place at) read)))
    (is (nil? (ob/witness whole-view (:after whole-move) (:place at)
                          (assoc-in read [:need :version] [:text "older"]))))))
