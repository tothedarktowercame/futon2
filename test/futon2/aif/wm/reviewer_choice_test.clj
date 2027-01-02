(ns futon2.aif.wm.reviewer-choice-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.closed-set-test :as closed-set]
            [futon2.aif.wm.plan-typing-choice :as plan]
            [futon2.aif.wm.reviewer-choice :as choice]
            [futon2.aif.wm.reviewer-table :as table]
            [futon2.aif.wm.reviewer-trust :as trust]
            [futon2.aif.wm.reviewer-trust-test :as fixture]))

(defn- point [p] {:lo p :hi p})

(deftest at-one-is-today-and-exact
  ;; LifecycleTrustChoice.effectiveOne, chanceToday and installToday.
  (let [one (point 1)]
    (is (= one (choice/effective one)))
    (is (= (point 9/10) (choice/agreement-at one)))
    (is (= (point 27/28) (choice/agreement-at (point 3/2))))
    (is (= (point 1/4) (choice/agreement (point -1/2))))
    (doseq [b [0 1/4 1/2 9/10 1]]
      (is (= (point (plan/chance 1 b 1/2)) (choice/chance one b))))
    (is (true? (choice/installs? one :adequate)))
    (is (false? (choice/installs? one :inadequate)))))

(deftest below-guard-is-the-exact-floor
  ;; LifecycleTrustChoice.Example.atGuard and guardChances,
  ;; LifecycleReviewerTrust.agreementHalf.
  (let [after (trust/precision trust/provisional (:rate @fixture/after))]
    (is (= (point 3/4) (choice/agreement (point 1/2))))
    (doseq [z [after (point 1/2) {:lo -1 :hi 1/2}]]
      (is (= (choice/guard-precision) (choice/effective z)))
      (is (= (point 4/5) (choice/agreement-at z)))
      (is (= (point 37/100) (choice/chance z 9/10)))
      (is (= (point 1/4) (choice/chance z 1/2)))
      (is (= (point 1/5) (choice/posterior z :inadequate))))))

(defn- odds-fourth [q]
  (let [odds (/ q (- 1 q))
        square (* odds odds)]
    (* square square)))

(deftest interval-encloses-without-dropping-the-floor
  ;; agreementMono and freshFloor. 9^(3/4) is the positive fourth root of 729.
  (let [straddles {:lo 1/2 :hi 3/4}
        above {:lo 3/4 :hi 4/5}
        crosses (choice/agreement-at straddles)
        between (choice/agreement-at above)]
    (is (= above (choice/effective above)))
    (is (= 3/4 (:hi (choice/effective straddles))))
    (is (= 4/5 (:lo crosses)))
    (doseq [box [crosses between (choice/agreement-at (point 3/4))]]
      (is (<= 4/5 (:lo box) (:hi box) 1))
      (is (<= (odds-fourth (:lo box)) 729 (odds-fourth (:hi box)))))
    (is (< (:lo between) (:hi between)))
    (is (<= (:lo crosses) (:lo between) (:hi crosses) (:hi between)))))

(deftest half-and-posteriors-use-the-complementary-channel
  ;; LifecycleTrustChoice.guardAccepts, freshPosterior and reviewLawReads.
  (doseq [z [(point 0) {:lo 0 :hi 3/4} {:lo 1/2 :hi 1} (point 1) {:lo 1 :hi 2}]
          :let [g (choice/agreement-at z)
                other {:lo (- 1 (:hi g)) :hi (- 1 (:lo g))}]]
    (is (= (point 1/2) (choice/approval z 1/2)))
    (is (= (point 1/4) (choice/chance z 1/2)))
    (is (= g (choice/posterior z :adequate)))
    (is (= other (choice/posterior z :inadequate)))
    (is (= {true {:adequate g :inadequate other}
            false {:adequate other :inadequate g}}
           (choice/review-law z)))
    (is (true? (choice/installs? z :adequate)))
    (is (false? (choice/installs? z :inadequate))))
  (with-redefs [choice/posterior (constantly {:lo 3/4 :hi 9/10})]
    (is (= {:status :refused :reason :install-threshold-straddled}
           (choice/installs? (point 1) :adequate)))))

(deftest fault-mark-uses-unguarded-trust
  ;; LifecycleTrustChoice.faultMark, and monotonicity on the unguarded law.
  (is (true? (choice/marked? (point 0))))
  (is (false? (choice/marked? (point 1/2))))
  (is (= {:status :refused :reason :fault-mark-straddled}
         (choice/marked? {:lo 0 :hi 1/2}))))

(deftest named-refusals
  (doseq [bad [nil {} {:lo 1 :hi 0} {:lo 0.5 :hi 1} (sorted-map 0 :bad)]]
    (let [expected {:status :refused :reason :invalid-trust}]
      (is (= expected (choice/effective bad) (choice/agreement bad)
             (choice/agreement-at bad) (choice/chance bad 1/2)
             (choice/posterior bad :adequate) (choice/review-law bad)
             (choice/installs? bad :adequate) (choice/marked? bad)))))
  (doseq [bad [-1/3 4/3 0.5 nil]]
    (is (= {:status :refused :reason :invalid-typing-belief}
           (choice/chance (point 1) bad))))
  (is (= {:status :refused :reason :invalid-verdict}
         (choice/installs? (point 1) :unknown))))

(deftest review-choice-stays-in-the-closed-set
  (let [scan (closed-set/audit '[futon2.aif.wm.reviewer-choice] nil)]
    (is (contains? (:namespaces scan) 'futon2.aif.wm.reviewer-choice))
    (is (empty? (:edges scan)) (pr-str (:edges scan)))
    (is (empty? (:errors scan)) (pr-str (:errors scan)))))

(defn- refuted [i]
  ;; LifecycleTrustChoice.Streak.refuted, with distinct judgment indexes.
  {:judgment {:id {:mission "constructed" :row "row" :pin "text"
                   :statement "statement" :place i} :judge "reviewer"
              :ticket "word" :word :adequate}
   :source [:reviewed] :later (inc i) :reader "other reviewer" :ticket "check"
   :result :recorded-mismatch})

(deftest seven-open-eight-named
  ;; LifecycleTrustChoice.Streak.sevenOpen and eightNamed. Use a tighter
  ;; certificate budget than the basic trust tests to resolve the mark.
  (let [settings trust/provisional
        options {:delta 3/8192 :delta-l 3/65536 :exponent-bound 1 :n 65536
                 :fuel 12 :epsilon 1/410 :bisect-fuel 24}
        start (System/nanoTime)]
    (loop [i 0 state (trust/initial settings)]
      (case i
        7 (is (false? (choice/marked? (trust/precision settings (:rate state)))))
        8 (is (true? (choice/marked? (trust/precision settings (:rate state)))))
        nil)
      (if (= i 8)
        (prn :eight-refutations-ms (quot (- (System/nanoTime) start) 1000000))
        (let [result (trust/update settings table/seed state (refuted i) options)]
          (is (nil? (:status result)) (pr-str (select-keys result [:status :reason :errors])))
          (when (nil? (:status result))
            (recur (inc i) result)))))))
