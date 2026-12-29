(ns futon2.aif.wm.lifecycle-hole-dispatch-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-hole-candidates :as candidates]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as fixture]))

(defn fixture []
  (let [path (.getPath (io/file (io/resource "fixtures/wm-p1/M-mission-apparatus.md")))
        table (p1/read-hole-file path)
        pin {:reading (:reading table)
             :owner {:one "A1" :two "A2" :three "A3" :four "A4" :five "A5" :nine "A9"}}]
    (is (= :ok (:status table)))
    (is (= "b995a10f9dcbf06a32f78ced897834408b437ac823b9912ca74611d7a230afc7"
           (get-in table [:reading :content-sha256])))
    {:post (assoc-in table [:holes 0 :typing :kind] :filled)
     :pin pin}))

(def habit {#{:nine} 1})
(def both (assoc habit #{:four} 1))
(def nine-plan
  {:selected #{:nine} :unit #{:nine} :above "plan"
   :worker "claude-67" :judge "plan" :recipient [:worker "claude-67"]})
(def returning
  {:selected #{} :unit #{} :above "plan" :worker nil :judge nil :recipient :plan})
(def observation
  {:hole-id "A9" :author "claude-67" :judge "plan"
   :evidence {:tag :independent-replay :receipt "proof"} :value :passing-witness})

(deftest preferred-and-dispatchable
  (let [{:keys [post pin]} (fixture)
        from-plan (dispatch/dispatch post pin habit #{:nine} "plan" "reader")
        third-seat (dispatch/dispatch post pin habit #{:nine} "claude-67" "reader")]
    (is (= nine-plan from-plan))
    (is (dispatch/from-above? from-plan))
    (is (dispatch/dispatch-ok? post pin habit from-plan))
    (is (= (assoc nine-plan :above "claude-67" :judge "reader") third-seat))
    (is (dispatch/dispatch-ok? post pin habit third-seat))
    (is (not (dispatch/from-above? third-seat)))
    (doseq [record [from-plan third-seat]]
      (is (dispatch/assigned? post pin record))
      (is (not= (:worker record) (:judge record))))
    (is (= "reader" (:judge (dispatch/dispatch post pin habit #{:nine} "" "reader"))))
    (doseq [[above judge] [["" nil] ["" ""] ["claude-67" "claude-67"]]]
      (is (= {:status :refused :reason :no-independent-judge}
             (dispatch/dispatch post pin habit #{:nine} above judge))))))

(deftest invalid-assignments
  (let [{:keys [post pin]} (fixture)
        valid? #(dispatch/dispatch-ok? post pin habit %)]
    (is (not (valid? (assoc nine-plan :judge "claude-67"))) "self_refused")
    (is (not (valid? (assoc nine-plan :worker "other" :recipient [:worker "other"])))
        "wrong_worker")
    (is (not (valid? (assoc nine-plan :recipient :plan))))
    (is (not (valid? (assoc nine-plan :judge ""))))
    (is (not (valid? (assoc nine-plan :judge nil))))
    (is (not (valid? (assoc nine-plan :unit #{:four} :selected #{:four}))))
    (is (not (dispatch/dispatch-ok? post pin both (assoc nine-plan :unit #{:four})))
        "changed_unit, even when both units are candidates")
    (is (not (dispatch/dispatch-ok? post (assoc-in pin [:reading :content-sha256] "wrong")
                                    habit nine-plan)))))

(deftest reserved-refused
  (let [{:keys [post pin]} (fixture)
        ;; Lean Examples.reserved is typed and in scope, with an operator resolver.
        row (assoc (get-in post [:holes 4]) :id "r" :scope :in-scope
                   :typing {:kind :typed :statement "claim"})
        table (assoc post :holes [row])
        reservation (assoc pin :owner (constantly "r"))]
    (is (= {:kind :operator} (:resolver row)))
    (is (= #{#{}} (candidates/candidates table reservation habit)))
    (is (not (dispatch/dispatch-ok? table reservation habit nine-plan)))
    (is (= {:status :refused :reason :not-candidate}
           (dispatch/dispatch table reservation habit #{:nine} "plan")))))

(deftest return-only
  (let [{:keys [post pin]} (fixture)]
    (is (= returning (dispatch/dispatch post pin habit #{} "plan" "reader")))
    (is (dispatch/dispatch-ok? post pin habit returning))
    (is (not (dispatch/from-above? returning)))
    (doseq [bad [(assoc returning :worker "claude-67")
                 (assoc returning :judge "plan")
                 (assoc returning :recipient [:worker "claude-67"])]]
      (is (not (dispatch/dispatch-ok? post pin habit bad))))
    (is (dispatch/receipt-ok? returning nil))
    (is (not (dispatch/receipt-ok? returning observation)))))

(deftest receipt-matches-worker-and-independent-judge
  (is (dispatch/receipt-ok? nine-plan nil))
  (is (dispatch/receipt-ok? nine-plan observation))
  (is (dispatch/receipt-ok? nine-plan (assoc observation :evidence :external-judgment)))
  ;; ReceiptOK alone does not test the hole or require a passing value.
  (is (dispatch/receipt-ok? nine-plan (assoc observation :hole-id "A4" :value :recorded-mismatch)))
  ;; Isolate each predicate. The empty and self-judged records deliberately
  ;; violate DispatchOK so the other receipt predicates can all hold.
  (testing "nonempty unit"
    (is (not (dispatch/receipt-ok? (assoc nine-plan :unit #{}) observation))))
  (testing "worker is author"
    (is (not (dispatch/receipt-ok? nine-plan (assoc observation :author "other")))))
  (testing "assigned judge"
    (is (not (dispatch/receipt-ok? nine-plan (assoc observation :judge "reader")))))
  (testing "distinct seats"
    (is (not (dispatch/receipt-ok? (assoc nine-plan :judge "claude-67")
                                   (assoc observation :judge "claude-67")))))
  (testing "independent evidence"
    (is (not (dispatch/receipt-ok? nine-plan (assoc observation :evidence :author-assertion))))))

(deftest selection-must-be-single
  (let [{:keys [pin]} (fixture)
        table (choice/read-before "fixture.md" (fixture/post-text))
        pin (assoc pin :reading (:reading table))
        columns (:columns (choice/replay table nil))
        selected (choice/mission-step table pin habit columns)
        tied (choice/mission-step table pin both columns)
        refusal {:status :refused :reason :tied-selection}]
    (is (= :selected (:status selected)))
    (is (= nine-plan (dispatch/dispatch table pin habit selected "plan")))
    (is (= :selected (:status tied)))
    (is (= #{:four} (:unit (dispatch/dispatch table pin both tied "plan"))))
    (is (= refusal (dispatch/dispatch table pin both {:units (:tied tied)} "plan")
           (dispatch/dispatch table pin both (:tied tied) "plan")))))
