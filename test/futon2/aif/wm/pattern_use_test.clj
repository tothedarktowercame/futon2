(ns futon2.aif.wm.pattern-use-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as fixture]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-test :as example]
            [futon2.aif.wm.lifecycle-start-test :as start]
            [futon2.aif.wm.pattern-use :as reader]))

(defn- typing [statement pattern]
  (fixture/expected-typing
   (first start/fixtures)
   (fixture/expected-observation statement :adequate pattern)
   9/10 {:kind :typed :statement statement}))

(defn- fill [row statement observation revision]
  [:fill statement (assoc observation :hole-id row :artifact-revision revision)
   1/2 (if (= :passing-witness (:value observation)) 9/10 1/10) []])

(defn- summary [saved]
  (mapv (fn [{:keys [use results]}] [(:pattern use) (mapv :result results)])
        (:uses (reader/uses saved))))

(defn- partial-plan [observation]
  (let [part (assoc example/a :built [(:statement example/a)
                                      (assoc observation :cost :low :hole-id "A" :author "worker"
                                             :artifact-revision "built")])]
    (assoc example/plan :parts [part example/b])))

(defn- parent-history [revision]
  (assoc (:saved example/initial) :trail
         [(typing "Show both facts" ["name" "name-v1"])
          (fill "initial" "Show both facts" fixture/mismatch revision)]))

(defn- keys-listed [saved]
  (mapv reader/work-key (reader/listed (reader/uses saved))))

(deftest fit-alone
  ;; Every original length is inside the current trail, as in fitAlone.
  (let [saved (:saved (split/split-row {:saved (parent-history "r1")}
                                   (partial-plan fixture/pass)))
        fitted [:fitted (click/note fixture/p "first" click/fit-yes) :fits]]
    (is (true? (get-in saved [:splits 0 :accepted])))
    (is (every? #(<= (count (get-in % [:original :trail])) (count (:trail saved)))
                (:splits saved)))
    (doseq [entry [fitted (conj fitted #{}) (conj fitted #{:unit})]]
      (let [extended (update saved :trail conj entry)]
        (is (= (reader/read-ledger saved) (reader/read-ledger extended)))
        (is (= (reader/uses saved) (reader/uses extended)))))))

(deftest retyped-open-and-no-source
  (let [first-use (typing "first" ["name" "name-v1"])
        second-use (typing "second" ["name-alt" "name-v2"])
        failure (fill "initial" "first" fixture/mismatch "r1")
        success (fill "initial" "second" fixture/pass "r2")
        history (assoc fixture/fresh :trail [first-use failure second-use success])
        report (reader/uses history)]
    (is (= [[["name" "name-v1"] [{:kind :fill :value :recorded-mismatch :revision "r1"}]]
            [["name-alt" "name-v2"] [{:kind :fill :value :passing-witness :revision "r2"}]]]
           (summary history)))
    (is (= [0 2] (mapv #(get-in % [:use :place]) (:uses report))))
    (is (= {:kind :typing :statement "first" :said :adequate :effective :adequate
            :receipt [:external-judgment "adequacy-review"]}
           (get-in report [:uses 0 :use :purpose])))
    (is (= [(first (:uses report))] (reader/for-pattern ["name" "name-v1"] history)))
    (is (= [] (reader/for-pattern ["name" "name-v2"] history)))
    (is (= :accepted-without-result
           (get-in (reader/uses (assoc history :trail [first-use])) [:uses 0 :status])))
    (is (= [{:row "initial" :statement "first"
             :result {:kind :fill :value :recorded-mismatch :revision "r1"}}]
           (:unlinked (reader/uses (assoc history :trail [failure])))))))

(deftest partial-pass-and-shared-revision
  (let [proposal (partial-plan fixture/pass)
        saved (:saved (split/split-row {:saved (parent-history "r1")} proposal))
        report (reader/uses saved)
        prior (parent-history "built")
        shared (assoc prior :splits [{:original prior :proposal proposal
                                      :accepted true :posteriors []}])]
    (is (true? (get-in saved [:splits 0 :accepted])))
    (is (= [[["name" "name-v1"] [{:kind :fill :value :recorded-mismatch :revision "r1"}]]
            [["split" "split-v1"] [{:kind :fill :value :passing-witness :revision "built"}]]]
           (summary saved)))
    (is (= [] (:unlinked report)))
    (is (= {:kind :split :name "" :accepted true :review :adequate
            :parts [["A" "Show true"] ["B" "Show false"]]}
           (get-in report [:uses 1 :use :purpose])))
    (is (= [0 0] (mapv #(get-in % [:use :place]) (:uses report))))
    (is (= [[:fill "initial" "Show both facts" "built"] [:fill "A" "Show true" "built"]] (keys-listed shared)))))

(deftest divided-and-refused
  (let [open (:saved (split/split-row example/initial example/plan))
        proposal (partial-plan fixture/mismatch)
        rejected (:saved (split/split-row example/initial proposal))]
    (is (= [[["split" "split-v1"] []]] (summary open)))
    (is (= :accepted-without-result (get-in (reader/uses open) [:uses 0 :status])))
    (is (= [false proposal] [(get-in rejected [:splits 0 :accepted])
                             (get-in rejected [:splits 0 :proposal])]))
    (is (= :recorded-mismatch (get-in rejected [:splits 0 :proposal :parts 0 :built 1 :value])))
    (is (= [:refused] (mapv :status (:uses (reader/uses rejected)))))
    (is (= [] (reader/listed (reader/uses rejected))))))

(deftest no-retroactive-source
  (let [prior (assoc (:saved example/initial) :trail
                     [(fill "A" "Show true" fixture/mismatch "r1")])
        saved (assoc prior :splits [{:original prior :proposal example/plan
                                     :accepted true :posteriors []}])
        report (reader/uses saved)]
    (is (= :accepted-without-result (get-in report [:uses 0 :status])))
    (is (= [[:fill "A" "Show true" "r1"]] (mapv reader/work-key (:unlinked report))))
    (is (nil? (get-in (reader/read-ledger saved) [:witnesses 0 :source])))))

(deftest inconsistent-supplied-histories
  (let [empty-save (:saved example/initial)
        old (fill "A" "Show true" fixture/mismatch "built")
        one (assoc empty-save :trail [old])
        future (assoc empty-save :splits [{:original one :proposal (partial-plan fixture/pass)
                                           :accepted true :posteriors []}])
        appended (assoc future :trail [old])
        wrong (assoc one :splits [{:original empty-save :proposal example/plan
                                   :accepted true :posteriors []}])]
    (is (= :passing-witness (get-in (reader/uses future) [:uses 0 :results 0 :result :value])))
    (is (= :recorded-mismatch (get-in (reader/uses appended) [:unlinked 0 :result :value])))
    (is (= :accepted-without-result (get-in (reader/uses appended) [:uses 0 :status])))
    (is (= [] (:unlinked (reader/uses wrong))))
    (is (= :recorded-mismatch (get-in (reader/uses wrong) [:uses 0 :results 0 :result :value])))))

(deftest first-key-and-latest-matching-installation
  (let [a (typing "first" ["name" "name-v1"])
        b (typing "first" ["name-alt" "name-v2"])
        c (typing "second" ["name-alt" "name-v2"])
        refused (assoc-in b [1 :observation :verdict] :inadequate)
        attempt (fill "initial" "first" fixture/mismatch "r1")
        changed (fill "initial" "second" fixture/pass "r1")
        report (assoc-in fixture/report [1 :statement] "first")
        later (assoc-in report [1 :statement] "second")
        trail [a b refused attempt attempt report c changed later
               [:rejected fixture/fill :reused-revision fixture/passing]]
        saved (assoc fixture/fresh :trail trail)
        result (reader/uses saved)]
    (is (= [:accepted-without-result :with-results :refused :with-results]
           (mapv :status (:uses result))))
    (is (= [:adequate :inadequate]
           ((juxt :said :effective) (get-in result [:uses 2 :use :purpose]))))
    ;; PatternUse.Work.key, Use.matches and owner assign the retyped fill.
    (is (= [[:fill "initial" "first" "r1"]
            [:report "initial" "worker" "worker receipt"]
            [:fill "initial" "second" "r1"]]
           (keys-listed saved)))
    (is (= [{:row "initial" :statement "second"
             :result {:kind :fill :value :passing-witness :revision "r1"}}]
           (get-in result [:uses 3 :results])))
    (is (= [:recorded-mismatch "worker"]
           [(get-in result [:uses 1 :results 0 :result :value])
            (get-in result [:uses 1 :results 1 :result :worker])]))
    (is (= [] (:unlinked result)))))

(deftest ties-absent-patterns-and-unlinked-first
  (let [prior (:saved example/initial)
        first-split {:original prior :proposal example/plan :accepted true :posteriors []}
        second-split (assoc first-split :proposal (assoc example/plan :fit nil :review nil))
        work (fill "A" "Show true" fixture/pass "r2")
        prior-work (fill "A" "Other statement" fixture/mismatch "r1")
        saved (assoc prior :splits [first-split second-split] :trail [prior-work work])
        report (reader/uses saved)]
    (is (= [0 1] (mapv #(get-in % [:use :place]) (:uses report))))
    (is (= [["split" "split-v1"] nil] (mapv #(get-in % [:use :pattern]) (:uses report))))
    (is (= [:accepted-without-result :with-results] (mapv :status (:uses report))))
    (is (= [[:fill "A" "Other statement" "r1"] [:fill "A" "Show true" "r2"]] (keys-listed saved)))
    (is (= 1 (count (:unlinked report))))
    (is (= [(first (:uses report))] (reader/for-pattern ["split" "split-v1"] saved)))))

(deftest first-unlinked-attempt-stays-unlinked
  (let [old (fill "initial" "first" fixture/mismatch "r1")
        later (fill "initial" "first" fixture/pass "r1")
        entry (typing "first" ["name" "name-v1"])
        saved (assoc fixture/fresh :trail [old entry later])
        report (reader/uses saved)]
    (is (= :accepted-without-result (get-in report [:uses 0 :status])))
    (is (= [:recorded-mismatch] (mapv #(get-in % [:result :value]) (:unlinked report))))
    (is (= [[:fill "initial" "first" "r1"]] (keys-listed saved)))))

(deftest report-key-and-final-fill
  (let [entry (typing "proposal" nil)
        first-report fixture/report
        other-worker (assoc-in first-report [1 :worker] "other")
        other-receipt (assoc-in first-report [1 :receipt] "second")
        final-fill (conj (fill "initial" "proposal" fixture/pass "r1")
                         {:original fixture/mismatch})
        saved (assoc fixture/fresh :trail [entry first-report other-worker other-receipt
                                           final-fill [:rejected fixture/fill :duplicate first-report]])
        report (reader/uses saved)]
    (is (nil? (get-in report [:uses 0 :use :pattern])))
    (is (= [[:report "initial" "worker" "worker receipt"]
            [:report "initial" "other" "worker receipt"]
            [:report "initial" "worker" "second"]
            [:fill "initial" "proposal" "r1"]]
           (keys-listed saved)))
    (is (= :passing-witness (get-in report [:uses 0 :results 3 :result :value])))
    (is (= [] (:unlinked report)))))

(defn- saved-keys [saved]
  (let [trail (for [[tag data observation] (:trail saved)
                    :when (#{:fill :not-done} tag)]
                (if (= :fill tag)
                  [:fill (:hole-id observation) data (:artifact-revision observation)]
                  [:report (:row data) (:worker data) (:receipt data)]))
        builds (for [division (:splits saved) :when (:accepted division)
                     part (get-in division [:proposal :parts])
                     :let [[statement observation] (:built part)]
                     :when observation]
                 [:fill (:hole-id observation) statement (:artifact-revision observation)])]
    (distinct (concat trail builds))))

(deftest exactly-once-on-click
  (let [fitted (:saved (click/click fixture/view fixture/fresh fixture/fit-reply))
        typed (:saved (click/click fixture/view fitted fixture/accept))
        filled (:saved (click/click fixture/view typed fixture/passing))
        reported (:saved (click/click fixture/view typed fixture/report))
        installed (split/split-row {:saved (parent-history "r1")} (partial-plan fixture/pass))
        completed (:saved (split/work example/view installed
                                      [:fill "Show false" (assoc fixture/pass :hole-id "B"
                                                                 :artifact-revision "fill") [] nil]))]
    (is (= [:fitted :typing :fill] (mapv first (:trail filled))))
    (is (= [:fitted :typing :not-done] (mapv first (:trail reported))))
    (is (= [[:fill "initial" "Show both facts" "r1"] [:fill "A" "Show true" "built"] [:fill "B" "Show false" "fill"]]
           (keys-listed completed)))
    (doseq [saved [filled reported completed]]
      (let [listed (keys-listed saved)]
        (is (= (frequencies (saved-keys saved)) (frequencies listed)))))))
