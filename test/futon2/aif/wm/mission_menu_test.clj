(ns futon2.aif.wm.mission-menu-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.mission-menu :as menu]))

;; SelectionMissionField.Example.pin, pub, row, a through e, rs and s.
(def pin {:path "file" :sha256 "hash"})
(def pub {:ref {:path "run" :sha256 "hash"}
          :candidates ["d" "c" "e" "a" "b"]
          :sources [["a" pin] ["b" pin] ["c" pin] ["d" pin] ["e" pin]]})
(def a {:id "a" :link "x" :needs [] :delivered false :in-scope true
        :pin pin :facts [:ready 0 0] :rank 2 :kind [:single "x"]
        :extra [false false false false] :reach 1})
(def b {:id "b" :link nil :needs [] :delivered false :in-scope true
        :pin pin :facts nil :rank nil :kind :none
        :extra [false false false false] :reach 1})
(def c {:id "c" :link nil :needs [] :delivered false :in-scope true
        :pin pin :facts [:ready 0 0] :rank 1 :kind [:set ["y" "z"]]
        :extra [false false false false] :reach 1})
(def d {:id "d" :link nil :needs ["x"] :delivered false :in-scope true
        :pin pin :facts [:ready 0 0] :rank 3 :kind :none
        :extra [false false false false] :reach 1})
(def e {:id "e" :link nil :needs [] :delivered true :in-scope true
        :pin pin :facts [:ready 0 0] :rank 4 :kind :none
        :extra [false false false false] :reach 1})
(def rs [d c e a b])
(def s (constantly false))
(def ledger [[a :candidate] [b :candidate] [c :candidate] [d [:waiting "x"]] [e :delivered]])

(deftest target-and-unit-id-promote
  ;; SelectionMissionField.target, atTarget and CascadeSpec.unitsAtAux.
  (is (= 9223372036854775808N (menu/target Long/MAX_VALUE)))
  (is (nil? (menu/at-target ledger Long/MIN_VALUE)))
  (is (= 9223372040037250500N (#'menu/pair 3037000500 0)))
  (is (= 9223372037000249998N (#'menu/pair 3037000499 3037000498)))
  (is (= 9223372033963249499N (#'menu/pair 3037000498 3037000499))))

(deftest published-field
  ;; SelectionMissionField.Example.disposed and reversed.
  (is (= {:ledger ledger} (menu/dispose-field pub rs s)))
  (is (= {:ledger ledger}
         (menu/dispose-field (update pub :candidates reverse) (reverse rs) s)))
  ;; SelectionMissionField.Example.values and picks.
  (is (= [{:target 1 :reach 1} {:target 2 :reach 1} {:target 3 :reach 1}]
         (menu/field ledger)))
  (is (= [a b c] (mapv #(menu/at-target ledger %) [1 2 3])))
  (is (= [2 nil 1] (mapv #(menu/rank ledger %) [1 2 3])))
  (is (= [2 5 1] (mapv #(menu/rank-key ledger %) [1 2 3])))
  (is (nil? (:facts b)))
  (is (= {:giraffe [:undetermined 0 0] :placed-work false :unmet-need false
          :named-later-item false :non-work-placement false}
         (menu/facts ledger 2)))
  (is (= ["x" nil nil] (mapv #(menu/link ledger %) [1 2 3])))
  (is (= [:set ["y" "z"]] (menu/kind ledger 3))))

(deftest published-controls
  ;; SelectionMissionField.Example.controls.
  (is (= {:refusal [:missing "b"]} (menu/dispose-field pub [d c e a] s)))
  (is (= {:refusal [:duplicate "a"]}
         (menu/dispose-field (assoc pub :candidates ["a" "a"]) [a] s)))
  (let [unpinned (assoc a :pin nil)]
    (is (= {:ledger [[unpinned :unpinned]]}
           (menu/dispose-field (assoc pub :candidates ["a"] :sources []) [unpinned] s))))
  ;; SelectionMissionField.check and dispose, remaining refusal constructors.
  (is (= {:refusal [:unexpected "b"]}
         (menu/menu (assoc pub :candidates ["a"]) [a b] s 0)))
  (is (= {:refusal [:pin "a"]} (menu/menu pub (assoc rs 3 (assoc a :pin nil)) s 0)))
  (is (= {:refusal [:duplicate "c"]} (menu/menu pub [d d c c] s 0))))

(defn pattern-sets [rows]
  (mapv #(set (map :pattern (:units %))) rows))

;; Controls for units 12 and 13 keep the original candidate field with
;; explicitly empty sets on b and d. The original :none rows now enter.
(def empty-b (assoc b :kind [:set []]))
(def empty-d (assoc d :kind [:set []]))
(def named-rs [empty-d c e a empty-b])

(deftest unnamed-dispositions
  ;; WholeClickUnnamed.entry, dispose and unnamedCandidate.
  (let [account (:account (menu/dispose pub rs s :wide))]
    (is (= [:candidate :candidate :candidate [:waiting "x"] :delivered] (mapv :status account)))
    (is (= [[] [] []] (mapv :remaining (map account [1 3 4]))))
    (is (= [3 1 0 0 1 0 0] (menu/counts account))))
  (doseq [[row status] [[(assoc b :in-scope false) :out-of-scope]
                        [(assoc b :pin nil) :unpinned]
                        [(assoc b :delivered true) :delivered]
                        [(assoc b :needs ["x"]) [:waiting "x"]]
                        [empty-b [:benefit-realised []]]]]
    (let [publication {:candidates ["b"] :sources [["b" (:pin row)]]}]
      (is (= [{:row row :status status :remaining []}]
             (:account (menu/dispose publication [row] s :wide)))))))

(deftest unnamed-need
  ;; WholeClickUnnamed.entry preserves SelectionMissionField.reason.
  (let [waiting (assoc b :needs ["x"])
        publication {:candidates ["a" "b"] :sources [["a" pin] ["b" pin]]}]
    (doseq [[supplier expected] [[a [:waiting "x"]] [(assoc a :delivered true) :candidate]]]
      (is (= {:row waiting :status expected :remaining []}
             (get-in (menu/dispose publication [waiting supplier] s :wide) [:account 1]))))))

(deftest benefit-required
  ;; SelectionBenefitRequired.Example.shape and cost on the empty-set control.
  (let [result (menu/menu pub named-rs s 42)]
    (is (= [{:row a :status :candidate :remaining ["x"]}
            {:row empty-b :status [:benefit-realised []] :remaining []}
            {:row c :status :candidate :remaining ["y" "z"]}
            {:row empty-d :status [:benefit-realised []] :remaining []}
            {:row e :status :delivered :remaining []}]
           (:account result)))
    ;; SelectionBenefitUnrealised.tag, SelectionBenefitRequired.Example.profilesNow.
    (is (= [2 1 0 0 0 0 2] (:counts result)))
    (is (= [{:target 1 :reach 1} {:target 2 :reach 1}] (:field result)))
    (is (= [[0 2] [1 0] [2 0] [3 0] [4 0]] (:supports result)))
    (is (= [[0] [0]] (:candidate-profiles result)))
    (is (= [[0]] (:profiles result)))
    ;; SelectionBenefitRequired.Example.shape, compiled, cost.
    (is (= [#{0}] (pattern-sets (:rows result))))
    (is (= [{:patterns [:only-what-can-start-now] :steps [:ready-gate]}] (:policies result)))
    (is (= 42 (:work result))))
  ;; SelectionBoundedChoice.Bounded.refusesOver.
  (is (= [:over-budget 42 41] (:refusal (menu/menu pub named-rs s 41)))))

;; SelectionBenefitUnrealised.Example.e, f, roster, pub'.
(def delivered-x (assoc e :link "x" :kind [:single "x"]))
(def f {:id "f" :link "x" :needs [] :delivered false :in-scope true
        :pin pin :facts [:ready 0 0] :rank 5 :kind [:single "x"]
        :extra [false false false false] :reach 1})
(def roster [d c delivered-x a b f])
(def pub-six {:ref (:ref pub)
              :candidates ["d" "c" "e" "a" "b" "f"]
              :sources [["a" pin] ["b" pin] ["c" pin] ["d" pin] ["e" pin] ["f" pin]]})

(def named-roster [empty-d c delivered-x a empty-b f])

(defn stated-x [benefit] (= "x" benefit))

(deftest unrealised-benefits
  ;; SelectionBenefitUnrealised.Example.profilesNow, shape and cost on named-roster.
  (let [result (menu/menu pub-six named-roster stated-x 24)]
    (is (= [{:row a :status [:benefit-realised ["x"]] :remaining []}
            {:row empty-b :status [:benefit-realised []] :remaining []}
            {:row c :status :candidate :remaining ["y" "z"]}
            {:row empty-d :status [:benefit-realised []] :remaining []}
            {:row delivered-x :status :delivered :remaining []}
            {:row f :status [:benefit-realised ["x"]] :remaining []}]
           (:account result)))
    (is (= [1 1 0 0 0 0 4] (:counts result)))
    (is (= [{:target 1 :reach 1}] (:field result)))
    (is (= [[0]] (:profiles result)))
    (is (= [#{0}] (pattern-sets (:rows result))))
    (is (= 24 (:work result))))
  ;; SelectionBoundedChoice.Bounded.refusesOver.
  ;; SelectionExplanation.Example.refused.
  (let [refused (menu/menu pub-six named-roster stated-x 23)]
    (is (= [:over-budget 24 23] (:refusal refused)))
    (is (= [1 1 0 0 0 0 4] (:counts refused)))
    (is (= ["a" "b" "c" "d" "e" "f"] (mapv (comp :id :row) (:account refused))))
    (is (= [[0 1] [1 0] [2 0] [3 0] [4 0]] (:supports refused)))
    (is (= [[0]] (:profiles refused)))
    (is (= [24 23] ((juxt :work :budget) refused)))
    (is (not-any? #(contains? refused %) [:rows :policies])))
  ;; SelectionBenefitUnrealised.Example.partialSet.
  (is (= {:row c :status :candidate :remaining ["z"]}
         (menu/entry #(= "y" %) roster [c :candidate]))))

(deftest shared-kind
  ;; SelectionBenefitUnrealised.Example.sharedKind and remaining_iff.
  (let [account (:account (menu/dispose pub-six roster s))]
    (is (= [{:row a :status :candidate :remaining ["x"]}
            {:row b :status :no-benefit-stated :remaining []}
            {:row c :status :candidate :remaining ["y" "z"]}
            {:row d :status :no-benefit-stated :remaining []}
            {:row delivered-x :status :delivered :remaining ["x"]}
            {:row f :status :candidate :remaining ["x"]}] account))
    (is (true? (menu/held? s roster "x")))))

(deftest delivery-preserves-peers
  ;; SelectionBenefitUnrealised.deliveryPreserves and deliveryKeepsCandidate.
  (let [peer-set (assoc c :kind [:set ["x" "y"]])
        waiting (assoc f :needs ["x"])]
    (doseq [supplier [a (assoc a :link nil :kind [:set ["x" "z"]])]
            peer [f peer-set]
            delivered [false true]]
      (let [rows [(assoc supplier :delivered delivered) peer]
            status (menu/field-reason s rows peer)]
        (is (= :candidate (:status (menu/entry s rows [peer status]))))))
    (doseq [[supplier expected] [[a [:waiting "x"]] [delivered-x :candidate]
                                 [(assoc delivered-x :link nil :kind [:set ["x" "z"]]) [:waiting "x"]]]]
      (let [rows [supplier waiting]
            status (menu/field-reason s rows waiting)]
        (is (= expected (:status (menu/entry s rows [waiting status]))))))))

(deftest one-disposition-per-id
  ;; SelectionBenefitUnrealised.total, SelectionMissionField.orderFree.
  (let [result (menu/menu pub-six named-roster stated-x 24)]
    (is (= 6 (menu/tally (:account result))))
    (is (= ["a" "b" "c" "d" "e" "f"] (mapv (comp :id :row) (:account result))))
    (is (= result (menu/menu (assoc pub-six :candidates ["f" "b" "a" "e" "d" "c"])
                             [a f empty-b empty-d delivered-x c] stated-x 24)))))

(deftest per-candidate-reading
  ;; SelectionCandidateReading.Example.candidates, distinct, shape, compiled, costs.
  (let [result (menu/build ledger 100)]
    ;; SelectionMissionField.Example.values and picks, in target order.
    (is (= [2 5 1] (:rank-keys result)))
    (is (= ["a" "b" "c"] (:mission-ids result)))
    (is (= [[:single "x"] :none [:set ["y" "z"]]] (:kinds result)))
    (is (= [[0] [3] [0]] (:candidate-profiles result)))
    (is (= [[0] [3]] (:profiles result)))
    (is (= [#{0} #{3}] (pattern-sets (:rows result))))
    (is (= [{:patterns [:only-what-can-start-now] :steps [:ready-gate]}
            {:patterns [:find-out-before-building] :steps [[:gate :undetermined] [:order :rank]]}]
           (:policies result)))
    (is (= 30 (:construction-work result)))
    (is (= 100 (:work result))))
  ;; SelectionCandidateReading.Example.control, controlRows.
  (let [placed {1 {:giraffe [:ready 0 0] :placed-work true :unmet-need false
                   :named-later-item false :non-work-placement false}}]
    (is (= [0 4] (menu/profile menu/code placed {:target 1 :reach 1})))
    (is (= [[0 4]] (menu/pieces menu/code [0 4])))
    (is (= [#{0} #{4} #{0 4}]
           (pattern-sets (menu/all-reading-cascades (menu/reading-of menu/code [0 4]))))))
  ;; SelectionBudget.Sound, SelectionCandidateReading.Example.costs.
  (is (menu/sound? menu/code))
  (is (= 2 (menu/longest menu/code))))

;; SelectionBoundedChoice.Five.possible, fieldAll and witness.
(def possible [[0] [1] [2] [3] [4] [0 1] [0 2] [0 4] [1 2] [1 3] [1 4] [2 4]
               [0 1 2] [0 1 4] [0 2 4] [1 2 4] [0 1 2 4]])
(def field-all (mapv #(hash-map :target % :reach 1) (range 17)))
(defn witness [target]
  (let [ids (set (nth possible target))]
    {:giraffe [(if (ids 3) :undetermined :ready) (if (ids 2) 1 0) (if (ids 1) 1 0)]
     :placed-work (contains? ids 4) :unmet-need (not (contains? ids 0))
     :named-later-item true :non-work-placement false}))

(deftest five-pattern-bound
  ;; SelectionBoundedChoice.Five.charges and sharp.
  (is (= 129 (reduce + (map #(menu/charge menu/code %) possible))))
  (let [per-candidate (mapv #(menu/profile menu/code witness %) field-all)]
    (is (= possible per-candidate))
    (is (= 24 (count (menu/rows menu/code (menu/profiles per-candidate)))))))

(deftest unmapped-unit
  ;; CascadeSpec.fixtureReading, SelectionPolicyConstruction.Example.partialCode,
  ;; lost and unmapped. The second alternative takes citation 1 in fragment 0.
  (let [partial-code {:order [0 2 1]
                      :pattern {0 :only-what-can-start-now 2 :only-what-can-start-now}
                      :steps {:only-what-can-start-now [:ready-gate]}}
        row (nth (menu/all-reading-cascades [[0 1] [2]]) 1)]
    (is (= {:refusal [:unmapped {:id 1 :pattern 1 :reading-provenance [0 1]}]}
           (menu/compile-policy partial-code row)))
    ;; CascadeSpec.Cascade.structuralIdentity on the same row.
    (is (= {:units #{[1 1] [2 2]} :precedes #{[1 2]} :overlap #{}}
           (menu/structural-identity row)))))

(deftest intake-and-rank-forms
  ;; SelectionBenefitUnrealised.tag, tally, intake and SelectionMissionField.lastRank.
  (let [statuses [:delivered [:waiting "x"] :candidate :out-of-scope
                  :unpinned :benefit-realised :no-benefit-stated]
        account (mapv (fn [status] {:row {:id (str status)} :status status}) statuses)]
    (is (= [1 4 0 2 3 6 5] (mapv menu/tag statuses)))
    (is (nil? (menu/tag :unknown-status)))
    (is (= (mapv (fn [{:keys [row status]}] [row status]) (take 5 account))
           (menu/intake account)))
    (is (= 7 (menu/tally account)))
    (is (= 0 (menu/tally [])))
    (is (= [] (menu/intake []))))
  (is (= 1 (menu/last-rank [])))
  (is (= 10 (menu/last-rank [[{:rank 2} :candidate]
                            [{} [:waiting "x"]]
                            [{:rank 9} :delivered]]))))
