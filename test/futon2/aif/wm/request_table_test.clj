(ns futon2.aif.wm.request-table-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as click-ex]
            [futon2.aif.wm.plan-typing-choice :as plan]
            [futon2.aif.wm.lifecycle-first-fit-test :as fit-ex]
            [futon2.aif.wm.request-table :as request]))

(def rates {:eta 1 :omega 1})
;; The original positive Counts remain valid inputs (LifecycleRequestChoice.ofPositive).
(def seed-counts {:full 9 :part 1/2 :none-fits 1/2})
(def start-table {:counts seed-counts :seen {}})
(def wanted #{0 1 2})
(def ask #{0 1})
(def named #{2})
(def view {:text fit-ex/text :text-hash (:content-sha256 fit-ex/reading)
           :library [(click-ex/listing (:pattern fit-ex/alt))]})
(def mission
  {:mission (assoc fit-ex/two :want-of {"initial" named "other" ask})
   :trail [[:fitted (click/note fit-ex/alt "Separate jobs") :fits #{}]]})
(def named-entry {:row-id "initial" :square {:then named}})
(def request-entry {:kind :request :row-id "other" :square {:then ask}})
(def request-action [:fit-row "other"])
(def note (assoc click-ex/note :row "other" :then #{0}))
(defn fit [missed] [:fitted note :fits missed])
(def no-fit [:none-fits {:row "other" :text-hash "hash" :fitter "author" :tension "no fit"}])

(defn partials [n]
  (mapv (fn [i] {:id ["request" i] :answer :part}) (range n)))

(defn after [n]
  (request/carry rates start-table (partials n)))

(deftest settings-example
  (is (= {:full 1 :strength 10 :rates rates} (request/settings))))

(deftest seed-example
  (is (= {:full 10 :part 0 :none-fits 0} (request/seed))))

(deftest total-example
  ;; startLaw and history (including exact promotion at the Long boundary).
  (is (= 10 (request/total seed-counts)))
  (is (= (+' Long/MAX_VALUE 1)
         (request/total {:full Long/MAX_VALUE :part 1/2 :none-fits 1/2}))))

(deftest law-example
  ;; startLaw and readAfter.
  (is (= [9/10 1/20 1/20] (mapv #(request/law seed-counts %) [:full :part :none-fits])))
  (doseq [n (range 7)]
    (is (= (/ 9 (+ 10 n)) (request/law (:counts (after n)) :full)))))

(deftest add-example
  ;; forgetting, transition and totalAfter. Use eta independently of omega.
  (is (= {:full 9/2 :part 5/4 :none-fits 1/4}
         (request/add {:eta 1 :omega 1/2} seed-counts :part)))
  (is (= {:full 9/2 :part 1/4 :none-fits 5/2}
         (request/add {:eta 9/4 :omega 1/2} seed-counts :none-fits)))
  (is (= {:full 9/2 :part 1/4 :none-fits 1/4}
         (request/add {:eta 0 :omega 1/2} seed-counts :full)))
  (is (= [3/4 9/16 9/11]
         (mapv #(request/law (:counts %) :full)
               [(request/carry {:eta 1 :omega 1/2} start-table (partials 1))
                (request/carry {:eta 1 :omega 1/2} start-table (partials 2))
                (after 1)]))))

(deftest reading-example
  ;; comparison. First use the actual saved comparison on two owed facts.
  (let [p (assoc-in click-ex/p [:square :then] #{:unit})
        s (assoc-in click-ex/fresh [:mission :want-of "initial"] #{:unit :extra})
        next (click/apply click-ex/view s click-ex/fitting [:fit [[p "proposal" click/fit-yes]]])]
    (is (= #{:extra} (get-in next [:trail 0 3])))
    (is (= :part (request/reading "initial" #{:unit :extra} (get-in next [:trail 0])))))
  (is (= :full (request/reading "other" ask (fit #{}))))
  (is (= :full (request/reading "other" #{} (fit #{}))))
  (is (= :none-fits (request/reading "other" ask (fit ask))))
  (is (= :none-fits (request/reading "other" ask no-fit)))
  (is (= :none-fits (request/reading "other" ask [:fitted note :does-not nil])))
  (doseq [entry [(fit nil) [:fitted note :could-not-say ask]
                 [:fitted (assoc note :judge (:fitter note)) :fits #{}]
                 [:fitted (assoc note :judgment (assoc click/fit-yes :ground false)) :fits #{}]
                 [:none-fits {:row "initial"}] [:fitted (assoc note :row "initial") :does-not nil]
                 [:no-answer :fit "other"] [:returned] [:rejected] [:typing]]]
    (is (nil? (request/reading "other" ask entry)) (pr-str entry))))

(deftest batch-example
  ;; answers and batchOnce.
  (is (= :full (request/batch [:part nil :full :part])))
  (is (= :part (request/batch [nil :part :none-fits])))
  (is (= :none-fits (request/batch [:none-fits nil])))
  (is (nil? (request/batch [nil nil])))
  (is (nil? (request/batch []))))

(deftest reply-example
  ;; noSplit. The old full comparison is outside this move.
  (let [prior (assoc mission :trail [(fit #{})])
        later (update prior :trail into [(fit #{1}) no-fit])]
    (is (= :part (request/reply prior later request-action)))
    (is (= :none-fits (request/reply prior (update prior :trail conj no-fit) request-action)))
    (is (nil? (request/reply prior later [:ask-split "other"])))
    (is (nil? (request/reply prior prior request-action)))
    (is (nil? (request/reply prior later :stop)))
    ;; owed is wantOf \ finish before: with fact 0 stated, a fit missing
    ;; only fact 1 covers everything still owed (R-LT-1 F2).
    (let [credited (assoc-in prior [:mission :stated] #{0})]
      (is (= :none-fits (request/reply credited (update credited :trail conj (fit #{1})) request-action))))
    ;; An after-trail shorter than the before-trail reads as empty, as drop does (F3).
    (is (nil? (request/reply later prior request-action)))))

(deftest receipt-example
  (is (= {:id ["click" 0] :answer nil} (request/receipt ["click" 0] nil)))
  (is (= {:id ["click" 1] :answer :full} (request/receipt ["click" 1] :full))))

(deftest table-example
  (is (= {:counts seed-counts :seen {"other-click" #{2 4}}}
         (request/table seed-counts {"other-click" #{2 4}}))))

(deftest initial-example
  (is (= {:counts {:full 10 :part 0 :none-fits 0} :seen {}} (request/initial))))

(deftest update-example
  ;; silent and once. The first receipt wins even if a duplicate disagrees.
  (let [f {:id ["a" 0] :answer :full}
        p (assoc f :answer :part)
        silent (assoc f :answer nil)
        s (request/update-table {:eta 9 :omega 1/2} start-table silent)]
    (is (= seed-counts (:counts s)))
    (is (= {"a" #{0}} (:seen s)))
    (is (= s (request/update-table rates s f)))
    (doseq [[first-receipt second-receipt expected]
            [[f p {:full 10 :part 1/2 :none-fits 1/2}]
             [p f {:full 9 :part 3/2 :none-fits 1/2}]]]
      (let [t (request/update-table rates start-table first-receipt)]
        (is (= expected (:counts t)))
        (is (= t (request/update-table rates t first-receipt)))
        (is (= t (request/update-table rates t second-receipt)))))))

(deftest from-move-example
  (let [later (update mission :trail conj (fit #{1}))]
    (is (= {:id ["c" 2] :answer :part} (request/from-move ["c" 2] mission later request-action)))
    (is (= {:id ["c" 2] :answer nil} (request/from-move ["c" 2] mission later [:ask-split "other"])))))

(deftest carry-example
  ;; history and betweenClicks.
  (doseq [n (range 7)]
    (let [t (after n)]
      (is (= 9 (get-in t [:counts :full])))
      (is (= (+ 10 n) (request/total (:counts t))))
      (is (= (if (zero? n) {} {"request" (set (range n))}) (:seen t)))))
  (let [a {:id ["c1" 0] :answer :part}
        b {:id ["c2" 0] :answer :full}
        discount {:eta 2 :omega 1/2}
        first-run (request/carry discount start-table [a])]
    (is (= (request/carry discount start-table [a b a])
           (request/carry discount first-run [b a])))
    (is (= {:counts {:full 17/4 :part 9/8 :none-fits 1/8}
            :seen {"c1" #{0} "c2" #{0}}}
           (request/carry discount start-table [a b a])))))

(deftest request-chance-example
  ;; today and choices. Both row beliefs start at one half.
  (is (= (plan/request-chance mission "other") (request/request-chance mission "other" 1) 1/4))
  (is (= 0 (request/request-chance mission "other" 0)))
  (doseq [n (range 7)]
    (is (= (/ 9 (* 4 (+ 10 n)))
           (request/request-chance mission "other" (request/law (:counts (after n)) :full))))))

(deftest chance-of-example
  ;; unchangedFit.
  (doseq [n (range 7)]
    (let [counts (:counts (after n))]
      (is (= (plan/chance-of mission named-entry) (request/chance-of mission named-entry counts) 1/4))
      (is (= (/ 9 (* 4 (+ 10 n))) (request/chance-of mission request-entry counts))))))

(deftest prediction-example
  ;; offers and fromPlan: the actual plan fixture supplies both entries
  ;; and has no attempts. Evaluate the mass of each possible finish.
  (let [menu (click/actions view mission)
        entries (plan/mission-entries view mission menu)
        partial {:phase :just-handed :squares #{1}}]
    (is (= [[:type-hole "initial" ["press-alt" "press-v1"]] request-action :stop] menu))
    (is (= #{} (plan/attempts view mission)))
    (is (= [named ask] (mapv #(plan/yields entries %) [0 1])))
    (doseq [n (range 7)
            held [#{} #{2}]
            finish [#{} #{0} #{2} ask wanted]]
      (let [counts (:counts (after n))
            q (/ 9 (* 4 (+ 10 n)))
            expected (get (plan/mix q held ask) finish 0)]
        (is (= expected (request/prediction view mission entries counts partial held finish)))))
    (is (= 1 (request/prediction view mission entries seed-counts
                                 {:phase :building :squares #{1}} #{2} #{2})))
    (is (= 1 (request/prediction view mission entries seed-counts partial ask ask)))))

(defn risk [q grade]
  (real/add-interval
   (real/scale-interval (- 1 q) (real/ln-interval 12 (- 1 q)))
   (real/scale-interval q (real/ln-interval 12 (/ q grade)))))

(deftest certified-choice-example
  ;; before, fourth and later, for the seven observed histories.
  ;; The same additive base is omitted from both enclosing intervals.
  (let [fit-score (risk (request/chance-of mission named-entry seed-counts) 3)]
    (doseq [n (range 7)]
      (let [counts (:counts (after n))
            ask-score (risk (request/chance-of mission request-entry counts) 9)]
        (is (if (< n 4)
              (< (:hi ask-score) (:lo fit-score))
              (< (:hi fit-score) (:lo ask-score)))
            (str "After " n " partial replies"))))))

(deftest malformed-receipts-and-tables
  (let [item {:id ["c" 0] :answer :full}]
    (doseq [bad [nil [] #{} {} {:id ["c" 0]} {:answer :full}
                 (assoc item :id "c") (assoc item :id ["c"]) (assoc item :id ["c" 0 1])
                 (assoc item :id [false 0]) (assoc item :id ["c" -1])
                 (assoc item :id ["c" 1.0]) (assoc item :id ["c" 1/2])
                 (assoc item :answer :could-not-say) (assoc item :answer [:full])
                 (assoc item :extra true) (sorted-map 0 :id 1 :answer)]]
      (is (= :refused (:status (request/update-table rates start-table bad))) (pr-str bad))
      (is (= :refused (:status (request/carry rates start-table [item bad]))) (pr-str bad)))
    (doseq [bad [nil [] #{} {} {:counts seed-counts}
                 (assoc start-table :counts nil) (assoc start-table :counts {:full 0 :part 0 :none-fits 0})
                 (assoc-in start-table [:counts :full] -1/2) (assoc-in start-table [:counts :full] 9.0)
                 (assoc-in start-table [:counts :full] "9") (assoc-in start-table [:counts :extra] 6)
                 (assoc start-table :seen #{["c" 0]}) (assoc start-table :seen {"c" [0]})
                 (assoc start-table :seen {"c" #{-1}}) (assoc start-table :seen {"c" #{nil}})
                 (assoc start-table :seen {9 #{0}}) (sorted-map 0 seed-counts 1 {})]]
      (is (= :refused (:status (request/update-table rates bad item))) (pr-str bad))
      (is (= :refused (:status (request/carry rates bad []))) (pr-str bad)))
    (doseq [bad [nil {:eta -1 :omega 1} {:eta 1 :omega 0} {:eta 1 :omega 2}
                 {:eta 0.1 :omega 1} {:eta 1 :omega "1"}]]
      (is (= :invalid-request-rates (:reason (request/update-table bad start-table item)))))))

(deftest malformed-reads
  (is (= :invalid-request-boundary
         (:reason (request/reply (assoc-in mission [:mission :stated] 42) mission request-action))))
  (is (= :invalid-request-comparison (:reason (request/reading "other" ask (fit 1)))))
  (is (= :invalid-request-id (:reason (request/from-move ["c" -1] mission mission request-action))))
  (is (= :invalid-request-chance (:reason (request/request-chance mission "other" 0.5))))
  ;; A trail entry that is not a vector is refused by name, not thrown (R-LT-1 F1).
  (is (= :invalid-request-trail (:reason (request/request-chance (assoc mission :trail [42]) "other" 1))))
  (is (= :invalid-request-trail (:reason (request/chance-of (assoc mission :trail [42]) request-entry seed-counts))))
  (is (= :invalid-request-trail (:reason (request/chance-of (assoc mission :trail [(fit #{}) nil]) named-entry seed-counts))))
  (is (= :invalid-request-plan-entry
         (:reason (request/prediction view mission [request-entry] seed-counts
                                      {:phase :just-handed :squares #{9223372036854775808N}} #{} ask)))))

(deftest landed-start-and-ordered-partials
  ;; LifecycleRequestChoice.startCover, Example.history and Example.fourAndFive.
  ;; OrderedExample.near and changes use these same tables.
  (let [initial (request/initial)
        outcomes [:full :part :none-fits]]
    (is (= [1 0 0] (mapv #(request/law (:counts initial) %) outcomes)))
    (is (= 1/4 (request/chance-of mission request-entry (:counts initial))))
    (doseq [[n cover chance] [[4 5/7 5/28] [5 2/3 1/6]]]
      (let [result (request/carry rates initial (partials n))
            counts (:counts result)]
        (is (= {:full 10 :part n :none-fits 0} counts))
        (is (= (+ 10 n) (request/total counts)))
        (is (= {"request" (set (range n))} (:seen result)))
        (is (= cover (request/law counts :full)))
        (is (= chance (request/chance-of mission request-entry counts)))
        (is (= 1/4 (request/chance-of mission named-entry counts)))))))

(deftest exact-nonnegative-counts-need-positive-total
  ;; Counts, normalized, lawBounds and totalAfter.
  (doseq [[key counts] [[:full {:full 1/2 :part 0 :none-fits 0}]
                        [:part {:full 0 :part 1/2 :none-fits 0}]
                        [:none-fits {:full 0 :part 0 :none-fits 1/2}]]]
    (is (= 1/2 (request/total counts)))
    (is (= 1 (request/law counts key)))
    (is (= 1 (reduce + (map #(request/law counts %) [:full :part :none-fits]))))
    (is (= 5/4 (request/total (request/add {:omega 1/2 :eta 1} counts :part)))))
  (let [counts {:full 0 :part 3/2 :none-fits 0}]
    (is (= {:full 0 :part 3/4 :none-fits 0}
           (request/add {:omega 1/2 :eta 0} counts :none-fits)))
    (is (= 0 (request/chance-of mission request-entry counts))))
  (doseq [counts [{:full 0 :part 0 :none-fits 0}
                  {:full -1/2 :part 2 :none-fits 0}
                  {:full 2 :part -1/2 :none-fits 0}
                  {:full 2 :part 0 :none-fits -1/2}
                  {:full 2 :part 0.0 :none-fits 0}
                  {:full 2 :part 0 :none-fits 0M}
                  (sorted-map 0 2 1 0 2 0)]]
    (let [refused {:status :refused :reason :invalid-request-counts}]
      (is (= refused (request/total counts)))
      (is (= refused (request/law counts :full)))
      (is (= refused (request/add rates counts :part)))
      (is (= refused (request/table counts {}))))))

(deftest landed-table-round-trips-across-carry
  ;; LifecycleRequestChoice.betweenClicks, silentCounts and once.
  (let [seed (request/initial)
        first-four (partials 4)
        later [{:id ["request" 3] :answer :full}
               {:id ["later" 0] :answer nil} {:id ["request" 4] :answer :part}]
        carried (request/carry rates seed first-four)
        decoded (edn/read-string (pr-str carried))
        replay (request/carry rates decoded later)]
    (is (= carried decoded))
    (is (= replay (request/carry rates seed (into first-four later))))
    (is (= {:counts {:full 10 :part 5 :none-fits 0}
            :seen {"request" #{0 1 2 3 4} "later" #{0}}}
           replay))))
