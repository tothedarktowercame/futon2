(ns futon2.aif.wm.reviewer-choice-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.transcendental :as real]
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
    (is (= 9/10 (choice/read-agreement one)))
    (is (= 9/10 (choice/approval one 1)))
    (is (= 9/10 (choice/posterior one :adequate)))
    (is (= 1/10 (choice/posterior one :inadequate)))
    (is (nil? (choice/review-law one)))
    (is (= (point 27/28) (choice/agreement-at (point 3/2))))
    (is (= (point 1/4) (choice/agreement (point -1/2))))
    (doseq [b [0 1/4 1/2 9/10 1]]
      (is (= (plan/chance 1 b 1/2) (choice/chance one b))))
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
      (is (= 37/100 (choice/chance z 9/10)))
      (is (= 1/4 (choice/chance z 1/2)))
      (is (= 1/5 (choice/posterior z :inadequate))))))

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
  (doseq [z [(point 0) {:lo 0 :hi 3/4} {:lo 1/2 :hi 1} (point 1) {:lo 1 :hi 2}]]
    (is (= 1/2 (choice/approval z 1/2)))
    (is (= 1/4 (choice/chance z 1/2))))
  (doseq [[z g] [[(point 0) 4/5] [{:lo 0 :hi 1/2} 4/5]
                 [(point 3/4) 838/1000] [(point 1) 9/10]]]
    (is (= g (choice/read-agreement z) (choice/posterior z :adequate)))
    (is (= (- 1 g) (choice/posterior z :inadequate)))
    (is (= (when-not (= z (point 1)) {true g false (- 1 g)})
           (choice/review-law z)))
    (is (true? (choice/installs? z :adequate)))
    (is (false? (choice/installs? z :inadequate))))
  (with-redefs [choice/read-agreement (fn [_] (throw (ex-info "unexpected reading" {})))]
    (is (= 1/2 (choice/approval {:lo 0 :hi 1} 1/2)))
    (is (= 1/4 (choice/chance {:lo 0 :hi 1} 1/2)))))

(defn- trust-at [q]
  ;; LifecycleTrustChoice.ReadingExamples.trustAt.
  (let [{l :lo u :hi} (real/ln-interval 48 (/ q (- 1 q)))
        {a :lo b :hi} (real/ln-interval 48 9)]
    {:lo (/ l b) :hi (/ u a)}))

(deftest near-guard-and-mark
  ;; LifecycleTrustChoice.nearGuard, nearMark and readAgreementAtGuard.
  (is (= 4/5 (choice/read-agreement (choice/guard-precision))))
  (is (= 4/5 (choice/read-agreement (trust-at 7999/10000))))
  (is (= 801/1000 (choice/read-agreement (trust-at 8011/10000))))
  (doseq [[q marked] [[5599/10000 true] [5605/10000 false]]]
    (let [z (trust-at q)]
      (is (= marked (choice/marked? z)))
      (is (= 4/5 (choice/read-agreement z))))))

(deftest refines-evaluation-before-refusing
  ;; The default endpoint evaluation crosses the grid line, but the
  ;; input trust is narrow enough for a tighter numerical evaluation.
  (let [z (trust-at (+ 805/1000 1/1000000000000000000))
        bounds (choice/agreement-at z)]
    (is (< (:lo bounds) 805/1000 (:hi bounds)))
    (is (= 805/1000 (choice/read-agreement z)))))

(deftest ambiguous-reading-passes-through
  (let [z {:lo (:lo (trust-at 8049/10000)) :hi (:hi (trust-at 8051/10000))}
        result (choice/read-agreement z)
        bounds (:bounds result)]
    (is (= :refused (:status result)))
    (is (= :reading-straddled (:reason result)))
    (is (and (map? bounds) (< (:lo bounds) 805/1000 (:hi bounds))))
    (is (= result (choice/approval z 9/10) (choice/chance z 9/10)
           (choice/review-law z) (choice/posterior z :adequate)
           (choice/posterior z :inadequate) (choice/installs? z :adequate)))
    (is (= 1/2 (choice/approval z 1/2)))
    (is (= 1/4 (choice/chance z 1/2))))
  (let [result (choice/read-agreement {:lo -1/3 :hi 3/4})]
    (is (= :reading-straddled (:reason result)))
    (is (= 4/5 (get-in result [:bounds :lo])))))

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
             (choice/agreement-at bad) (choice/read-agreement bad) (choice/chance bad 1/2)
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
