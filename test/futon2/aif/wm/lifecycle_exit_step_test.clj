(ns futon2.aif.wm.lifecycle-exit-step-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-exit-step :as step]))

;; All example names below are in the corresponding Lean Examples namespace.
(defn- span [start end]
  {:start-byte start :end-byte end})

;; LifecycleExitBid.lean:53–68, identifyBid, changedBid, mapBid.
(def pin {:path "example.md" :sha256 "example-hash"})
(def reading {:source pin :content-hash "example-hash" :receipt-hash "example-receipt"})
(def identify-bid
  {:reading reading :phase :IDENTIFY :bidder "author" :workers ["worker"]
   :construction "The index lists files. It lacks their exit verdicts."
   :claims [["what exists" (span 0 22)] ["what is missing" (span 23 52)]]})
(def changed-bid (assoc identify-bid :construction "The index lists files. It lacks their owners."))
(def map-bid
  (assoc identify-bid :phase :MAP
         :construction "The reader lists files. The index omits exit verdicts."
         :claims [["survey answer" (span 0 23)] ["ready versus missing" (span 24 54)]]))

;; LifecycleExitEvidence.lean:81–91,114–117,126–134.
(def identify-evidence
  {:criteria ["what exists" "what is missing"] :gap (:construction identify-bid)
   :existing (span 0 22) :missing (span 23 52) :scope (span 53 68)
   :benefit (span 69 92) :demos []})
(def verify-bid
  (assoc identify-bid :phase :VERIFY :construction "Constraint check"
         :claims [["constraints" (span 0 22)]]))
(def verify-evidence
  {:criteria ["constraints"] :gap nil :existing nil :missing nil
   :scope nil :benefit nil :demos []})
(def instantiate-bid
  (assoc identify-bid :phase :INSTANTIATE
         :construction "The index displays and filters exit verdicts."
         :claims [["display" (span 0 18)] ["filter" (span 19 45)]]))
(def instantiate-evidence
  (assoc verify-evidence :criteria ["display" "filter"]
         :demos [["display" (span 46 65)] ["filter" (span 66 92)]]))

(defn- row [scope typing]
  {:id "r" :reading reading :span (span 93 110) :resolver {:kind :agent :identity "author"}
   :typing typing :scope scope :needs nil :belief nil})

(def untyped (row :in-scope {:kind :untyped}))
(def filled (row :in-scope {:kind :filled :statement "Show exit verdicts"}))
(def typed (assoc-in filled [:typing :kind] :typed))

;; LifecycleExitOrder.lean:122–137, start and beforeDocument.
(def phases [:IDENTIFY :MAP :DERIVE :ARGUE :VERIFY :INSTANTIATE :DOCUMENT])
(def start (mapv #(vector % :not-started) phases))
(def with-head (into [[:HEAD :not-started]] start))
(def before-document (mapv #(vector % (if (= % :DOCUMENT) :not-started :met)) phases))
(def before-instantiate (assoc before-document 5 [:INSTANTIATE :not-started]))

(defn- judgment [kind bid judge]
  {:kind kind :bid bid :judge judge})

(defn- decide [bid kind judge]
  (step/decide-bid bid (judgment kind bid judge)))

(deftest order-examples
  (is (= phases (step/order false)))
  (is (= (into [:HEAD] phases) (step/order true)))
  (testing "LifecycleExitOrder.lean:127–128 with_head, without_head"
    (is (= :HEAD (step/first-open with-head)))
    (is (= :IDENTIFY (step/first-open start))))
  (testing "LifecycleExitOrder.lean:130–132 stays_open, identify_to_map"
    (is (= :HEAD (:first-open (step/update-exits with-head :HEAD :not-met))))
    (is (= :MAP (:first-open (step/update-exits start :IDENTIFY :met)))))
  (testing "LifecycleExitOrder.lean:137 complete"
    (is (= :DOCUMENT (step/first-open before-document)))
    (is (= {:exits (mapv #(vector % :met) phases) :first-open nil}
           (step/update-exits before-document :DOCUMENT :met))))
  (testing "LifecycleExitOrder.lean:140–147 later_unchanged, later_notMet, earlier_reopened"
    (doseq [v [:met :not-met]]
      (is (= (step/first-open start) (:first-open (step/update-exits start :MAP v)))))
    (is (= :IDENTIFY (:first-open (step/update-exits before-document :IDENTIFY :not-met))))))

(deftest outside-judge-examples
  (testing "LifecycleExitBid.lean:70–84 bidder_refused, worker_refused, empty_judge_refused"
    (doseq [judge ["author" "worker" ""]
            [bid kind] [[identify-bid :refuse] [identify-bid :take-map] [map-bid :accept]]]
      (is (= {:reasons [:judge-not-outside]} (decide bid kind judge))))
    (is (= {:reasons [:judge-not-outside :accept-at-identify]}
           (decide identify-bid :accept "author"))))
  (testing "LifecycleExitBid.lean:86 changed_bid_refused"
    (doseq [[bid kind changed] [[identify-bid :refuse changed-bid]
                                [identify-bid :take-map changed-bid]
                                [map-bid :accept (assoc map-bid :construction (:construction changed-bid))]]]
      (is (= {:reasons [:judgment-bid-differs]}
             (step/decide-bid bid (judgment kind changed "reader"))))))
  (testing "LifecycleExitBid.lean:92 plain_accept_refused"
    (is (= {:reasons [:accept-at-identify]} (decide identify-bid :accept "reader"))))
  (testing "LifecycleExitBid.lean:95–103 take_map_advances, refusal_stays_open"
    (doseq [[kind v phase] [[:take-map :met :MAP] [:refuse :not-met :IDENTIFY]]]
      (let [decision (decide identify-bid kind "reader")]
        (is (= {:verdict v} decision))
        (is (= phase (:first-open (step/update-exits start :IDENTIFY (:verdict decision))))))))
  (testing "LifecycleExitBid.lean:105 map_accepts"
    (is (= {:verdict :met} (decide map-bid :accept "reader")))
    (is (= {:reasons [:take-map-outside-identify]} (decide map-bid :take-map "reader")))))

(deftest evidence-examples
  (testing "LifecycleExitEvidence.lean:101 empty_gap_span"
    (is (= [:identify-missing]
           (step/meets? identify-bid (assoc identify-evidence :missing (span 23 23)) []))))
  (testing "LifecycleExitEvidence.lean:110 derive_untyped"
    (is (= [] (step/meets? (assoc identify-bid :phase :DERIVE) identify-evidence [untyped]))))
  (testing "LifecycleExitEvidence.lean:119–124 verify_untyped_refused, verify_set_aside, verify_typed"
    (is (= [:statement-missing] (step/meets? verify-bid verify-evidence [untyped])))
    (is (= [] (step/meets? verify-bid verify-evidence [(row {:set-aside "deferred"} {:kind :untyped})])))
    (is (= [] (step/meets? verify-bid verify-evidence
                           [(row :in-scope {:kind :typed :statement "Check constraints"})]))))
  (testing "LifecycleExitEvidence.lean:136–144 instantiate_met, missing_demo, typed_not_filled"
    (is (= [] (step/meets? instantiate-bid instantiate-evidence [filled])))
    (is (= [:demo-missing]
           (step/meets? instantiate-bid
                        (assoc instantiate-evidence :demos [["display" (span 46 65)]]) [filled])))
    (is (= [:instantiate-unfilled] (step/meets? instantiate-bid instantiate-evidence [typed])))))

;; LifecycleExitStep.lean:59–65 state, pin, advance.
(defn- state [phase rows]
  {:phase phase :reading reading :holes (mapv #(dissoc % :scope :needs :belief) rows)
   :claim-belief (constantly 0) :typing-belief (constantly 0)
   :threshold {:judge "review" :probability 3/4} :breadcrumbs []})

(defn- check-step [live state rows exits evidence bid decision]
  (let [result (step/exit-step live state rows false exits evidence bid decision)]
    (when (= :ok (:status result))
      (is (identical? rows (:rows result))))
    result))

(defn- attempt [rows exits evidence bid kind]
  (check-step pin (state (:phase bid) rows) rows exits evidence bid (judgment kind bid "reader")))

(defn- invalid [& reasons]
  {:status :refused :kind :invalid :reasons (vec reasons)})

(deftest exit-step-examples
  (testing "LifecycleExitStep.lean:67,75 identify_to_map, identify_with_untyped"
    (doseq [rows [[] [untyped]]]
      (is (= {:status :ok :kind :advanced :verdict :met :rows rows
              :exits (assoc start 0 [:IDENTIFY :met]) :first-open :MAP}
             (attempt rows start identify-evidence identify-bid :take-map)))))
  (testing "LifecycleExitStep.lean:120–127 instantiate_to_document"
    (is (= {:status :ok :kind :advanced :verdict :met :rows [filled]
            :exits before-document :first-open :DOCUMENT}
           (attempt [filled] before-instantiate instantiate-evidence instantiate-bid :accept))))
  (testing "LifecycleExitStep.lean:111 identify_refusal"
    (is (= {:status :ok :kind :not-met :verdict :not-met :rows []
            :exits (assoc start 0 [:IDENTIFY :not-met]) :first-open :IDENTIFY}
           (attempt [] start identify-evidence identify-bid :refuse))))
  (testing "LifecycleExitStep.lean:104 missing_benefit_refused"
    (is (= (invalid :identify-benefit)
           (attempt [] start (assoc identify-evidence :benefit nil) identify-bid :take-map))))
  (testing "LifecycleExitStep.lean:84 stale_refused"
    (is (= (invalid :stale-pin)
           (check-step (assoc pin :sha256 "changed") (state :IDENTIFY []) [] start
                       identify-evidence identify-bid (judgment :take-map identify-bid "reader")))))
  (testing "LifecycleExitStep.lean:91–99 wrong_phase_refused"
    (let [evidence (assoc identify-evidence :criteria ["survey answer" "ready versus missing"])]
      (is (= (invalid :not-first-open)
             (check-step pin (state :IDENTIFY []) [] start evidence map-bid
                         (judgment :accept map-bid "reader")))))))

(deftest invalid-table
  (let [decision (judgment :take-map identify-bid "reader")
        original (state :IDENTIFY [untyped])
        changed (assoc untyped :reading (assoc reading :receipt-hash "other"))
        duplicate [untyped untyped]]
    (doseq [[s rows] [[original []]
                      [(state :IDENTIFY duplicate) duplicate]
                      [(state :IDENTIFY [changed]) [changed]]
                      [original [(assoc untyped :needs ["absent"])]]
                      [original [(assoc untyped :belief -1/2)]]
                      [original [(assoc untyped :belief 3/2)]]
                      [original [(assoc untyped :belief 1/2)]]]]
      (is (= (invalid :table-invalid)
             (check-step pin s rows start identify-evidence identify-bid decision))))
    (let [rows [(assoc untyped :belief 1/2 :needs ["r"])]]
      (is (= :advanced (:kind (check-step pin (assoc original :claim-belief {"r" 1/2})
                                          rows start identify-evidence identify-bid decision)))))))

(deftest invalid-reading-and-order
  (let [s (state :IDENTIFY [])
        decision (judgment :take-map identify-bid "reader")]
    (is (= (invalid :reading-mismatch)
           (check-step pin (assoc-in s [:reading :receipt-hash] "different") [] start
                       identify-evidence identify-bid decision)))
    (let [bid (assoc-in identify-bid [:reading :content-hash] "changed")]
      (is (= (invalid :stale-pin)
             (check-step pin (assoc s :reading (:reading bid)) [] start
                         identify-evidence bid (judgment :take-map bid "reader")))))
    (is (= (invalid :stale-pin)
           (check-step (assoc pin :path "other.md") s [] start identify-evidence identify-bid decision)))
    (is (= (invalid :exit-order)
           (check-step pin s [] (pop start) identify-evidence identify-bid decision)))
    (is (= (invalid :invalid-verdict)
           (check-step pin s [] (assoc start 1 [:MAP :unknown]) identify-evidence identify-bid decision)))
    (is (= (invalid :not-first-open)
           (check-step pin s [] (mapv #(vector % :met) phases) identify-evidence identify-bid decision)))))

(deftest invalid-bid-and-judgment
  (doseq [[reason bid] [[:empty-bidder (assoc identify-bid :bidder "")]
                        [:empty-construction (assoc identify-bid :construction "")]
                        [:empty-claims (assoc identify-bid :claims [])]
                        [:uncited-claim (assoc-in identify-bid [:claims 0 0] "")]
                        [:uncited-claim (assoc-in identify-bid [:claims 0 1] (span 22 22))]]]
    (is (= (invalid reason) (attempt [] start identify-evidence bid :refuse))))
  (doseq [[reason decision] [[:judge-not-outside (judgment :take-map identify-bid "worker")]
                             [:judgment-bid-differs (judgment :refuse changed-bid "reader")]
                             [:accept-at-identify (judgment :accept identify-bid "reader")]
                             [:invalid-judgment (judgment :other identify-bid "reader")]]]
    (is (= (invalid reason)
           (check-step pin (state :IDENTIFY []) [] start identify-evidence identify-bid decision))))
  (is (= (invalid :take-map-outside-identify)
         (attempt [] (assoc start 0 [:IDENTIFY :met]) identify-evidence map-bid :take-map))))

(deftest invalid-evidence
  (doseq [[reason k value] [[:no-criteria :criteria []]
                            [:criterion-unclaimed :criteria ["unclaimed"]]
                            [:identify-gap :gap "another construction"]
                            [:identify-existing :existing nil]
                            [:identify-missing :missing nil]
                            [:identify-scope :scope nil]
                            [:identify-benefit :benefit nil]]]
    (is (= (invalid reason)
           (attempt [] start (assoc identify-evidence k value) identify-bid :take-map))))
  (doseq [phase [:VERIFY :DOCUMENT]]
    (let [exits (mapv #(vector % (if (= % phase) :not-started :met)) phases)]
      (is (= (invalid :statement-missing)
             (attempt [untyped] exits verify-evidence (assoc verify-bid :phase phase) :accept)))))
  (is (= (invalid :instantiate-unfilled)
         (attempt [typed] before-instantiate instantiate-evidence instantiate-bid :accept)))
  (is (= (invalid :demo-missing)
         (attempt [filled] before-instantiate
                  (assoc-in instantiate-evidence [:demos 0 1] (span 65 46)) instantiate-bid :accept)))
  (is (= (invalid :criterion-unclaimed :statement-missing :instantiate-unfilled :demo-missing)
         (attempt [untyped] before-instantiate
                  (assoc instantiate-evidence :criteria ["unclaimed"]) instantiate-bid :accept)))
  (is (= [:no-criteria :identify-gap :identify-existing :identify-missing :identify-scope :identify-benefit]
         (step/meets? identify-bid {} []))))

(deftest refusal-does-not-require-met-evidence
  (is (= :not-met (:kind (attempt [untyped] before-instantiate {} instantiate-bid :refuse))))
  (is (= (invalid :reading-mismatch :stale-pin :exit-order :not-first-open
                  :empty-bidder :empty-construction :empty-claims
                  :judgment-bid-differs :judge-not-outside)
         (check-step (assoc pin :sha256 "changed") (state :IDENTIFY []) [] (rest start) {}
                     (assoc identify-bid :reading (assoc reading :receipt-hash "other")
                            :bidder "" :construction "" :claims [])
                     (judgment :refuse identify-bid "worker")))))

(deftest cited-only-checks-span-order
  (is (= :advanced (:kind (attempt [] start (assoc identify-evidence :benefit (span 10000N 20000N))
                                   identify-bid :take-map)))))

(deftest first-open-overrides-state-phase
  (let [exits (assoc start 1 [:MAP :met])
        result (check-step pin (state :DOCUMENT []) [] exits identify-evidence
                           identify-bid (judgment :take-map identify-bid "reader"))]
    (is (= :advanced (:kind result)))
    (is (= :DERIVE (:first-open result)))
    (is (= (assoc exits 0 [:IDENTIFY :met]) (:exits result)))))
