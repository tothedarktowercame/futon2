(ns futon2.aif.wm.lifecycle-claim-update-test
  "BUILD-2 (round 2): recompute the selected residual's lower belief from
  the exact handed D and in-use A/B of a retained two-step click, checking
  the record's claimed scalars against that recomputation.

  Projection contract (prepared gate, documented per requisition):
  - The retained :trial carries :d-handed (handed D) and :decision-prior
    (selected predecessor decision prior) as DISTINCT channels; each is
    compared independently to the caller-authoritative reference :d-handed.
  - The reference carries the ordered state mapping :state-index, which for
    this supported four-state shape must be exactly [0 1] (holds/probed,
    holds/not-probed in the pinned order); :A (4x12), a COMPLETE two-action
    :B (vector of two 4x4 tables), the finite H=1 mapped :policy (two
    entries), the mapped selected predecessor :action-index
    (attempt-fill -> 0, return-to-operator -> 1), the mapped successor
    :observation-index, :residual-index and :slot. The reference is an
    independent input; it is never inferred from retained cells.
  - The retained :trial mirrors those maps per retained step (:A/:B
    two-element vectors of the full tables), plus :policy, :action-index and
    :observation-index. Record/reference equality of these maps is checked
    before the kernel applies only (nth B action-index).
  - Every claim is an explicit map {:before q :after q} with q an exact
    rational in [0,1]; a missing key is a refusal, not nil equality.
  - A/B rows and both priors must be normalized nonnegative exact rationals
    of the supported dimensions; violations are typed refusals, never
    throws.

  A/B/D literals pinned from DarkTower/WarMachine/LifecycleClickRecordCheckD.lean
  Examples (inputD, expected.A, expected.B, posterior [0,777/1036,0,259/1036]);
  observations indexed none -> 0..3, passing-witness -> 4..7,
  recorded-mismatch -> 8..11. Expected posteriors are hand-derived literals,
  not kernel outputs: observed arm (identity B, obs 5) -> [9/10,0,1/10,0];
  Lean-parity return arm (obs 0, constant 1/4 likelihood) ->
  [0,777/1036,0,259/1036]; discriminating return arm (L(holds/notProbed,
  [nil low]) = 1/2 vs L(fails/notProbed) = 1/4, predicted odds 3:1) ->
  [0,6/7,0,1/7], which skipping the conditioning step cannot produce."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.wm.lifecycle-click-record :as record])
  (:import [java.nio.charset StandardCharsets]
           [java.security MessageDigest]
           [java.util HexFormat]))

(defn- recompute [decoded reference]
  ;; The red test commit must run assertions before the implementation exists.
  (if (io/resource "futon2/aif/wm/lifecycle_claim_update.clj")
    ((requiring-resolve 'futon2.aif.wm.lifecycle-claim-update/recompute-claim-belief)
     decoded reference)
    {:status :not-implemented}))

(defn- sha256 [^String bytes]
  (.formatHex (HexFormat/of)
              (.digest (MessageDigest/getInstance "SHA-256")
                       (.getBytes bytes StandardCharsets/UTF_8))))

(defn- wire [packet] (pr-str packet))

;;; Independent pinned tables.

(def ^:private handed-d [4/1036 769/1036 4/1036 259/1036])
(def ^:private holds-cells [0 1])

(def ^:private pinned-A
  (mapv (fn [s]
          (mapv (fn [o]
                  (if (or (= s 0) (= s 2))
                    (cond
                      (< o 4) 0
                      (or (and (= s 0) (< o 8))
                          (and (= s 2) (<= 8 o))) 9/40
                      :else 1/40)
                    (if (< o 4) 1/4 0)))
                (range 12)))
        (range 4)))

;; Discriminating return A: only the holds/notProbed row changes on its own
;; supported observations, so [nil low] has nonconstant likelihood 1/2 vs 1/4.
(def ^:private discriminating-A
  (assoc pinned-A 1 [1/2 1/6 1/6 1/6 0 0 0 0 0 0 0 0]))

(def ^:private return-B
  (mapv (fn [s]
          (mapv (fn [next] (if (= next (if (= s 3) 3 1)) 1 0)) (range 4)))
        (range 4)))

(def ^:private attempt-B
  (mapv (fn [s]
          (mapv (fn [next] (if (= next s) 1 0)) (range 4)))
        (range 4)))

(def ^:private full-B [attempt-B return-B])

;;; Fixtures on the approved BUILD-1 held-click shape. Model claims live in
;;; the retained :trial; the BUILD-1 decoder retains :trial untouched and
;;; checks the envelope around it.

(def ^:private reading
  {:id "prepared/reading-verify"
   :sha256 "1111111111111111111111111111111111111111111111111111111111111111"})

(defn- prepared-trial [id run slot claims receipt-cell a-matrix b-table
                       policy action-index observation-index]
  {:horizon 1 :stop 1
   :receipts [{:click-id id :run-id run :slot slot :step 0 :tag :nothing}
              {:click-id id :run-id run :slot slot :step 1 :tag :said
               :cell receipt-cell}]
   :d-handed handed-d
   :decision-prior handed-d
   :A [a-matrix a-matrix]
   :B [b-table b-table]
   :policy policy
   :action-index action-index
   :observation-index observation-index
   :claims claims})

(def ^:private attempt-action {:tag :attempt-fill :residual-id "prepared/local"})

(def ^:private attempt-packet
  (let [residuals [{:id "prepared/local" :resolver :local}
                    {:id "prepared/aux" :resolver :local}]
        before {:phase :verify :reading reading :residuals residuals :fuel 40}]
    (array-map
     :schema :wm.lifecycle/held-click-v1
     :click-id "prepared/click-attempt" :run-id "prepared/run-attempt" :slot 5
     :source {:reading-id (:id reading) :reading-sha256 (:sha256 reading)}
     :reading reading :before before :after (assoc before :fuel 37)
     :selected-action attempt-action :enacted-action attempt-action
     :enactment {:selected attempt-action :enacted attempt-action
                 :grounded-commit "prepared/rev-7"
                 :artifact-revision "prepared/rev-7"}
     :received {:tag :observed :residual-id "prepared/local"
                :value :passing-witness :cost :medium
                :artifact-revision "prepared/rev-7"
                :author "prepared/author" :judge "prepared/judge"
                :instrument {:modality "replay" :revision "prepared/instrument-r1"
                             :code-hash "2222222222222222222222222222222222222222222222222222222222222222"
                             :reliability 3/4}
                :evidence {:tag :independent-replay :receipt "prepared/replay-7"}}
     :outcome {:tag :residual-observed :residual-id "prepared/local"}
     :step-token-cost 3
     :trial (prepared-trial "prepared/click-attempt" "prepared/run-attempt" 5
                            [{:before 773/1036 :after 9/10}
                             {:before 1/2 :after 1/2}]
                            [:passing-witness :medium]
                            pinned-A full-B [0 0] 0 5))))

(defn- return-packet*
  "Return control on the BUILD-1 return envelope; a-matrix selects the
  Lean-parity or discriminating likelihood table, claim-after the hand-derived
  holds marginal of its posterior."
  [a-matrix claim-after]
  (let [residuals [{:id "prepared/reserved" :resolver :operator}
                    {:id "prepared/aux" :resolver :local}]
        request {:question "Does the held witness cover the reserved claim?"
                 :reading-sha256 (:sha256 reading)
                 :cited-spans [[0 8] [12 25]]
                 :ground {:tag :operator-reserved}}
        action {:tag :return-to-operator :residual-id "prepared/reserved"
                :request request}
        before {:phase :verify :reading reading :residuals residuals :fuel 40}]
    (array-map
     :schema :wm.lifecycle/held-click-v1
     :click-id "prepared/click-return" :run-id "prepared/run-return" :slot 4
     :source {:reading-id (:id reading) :reading-sha256 (:sha256 reading)}
     :reading reading :before before :after before
     :selected-action action :enacted-action action
     :enactment {:selected action :enacted action
                 :grounded-commit "prepared/rev-7" :artifact-revision nil}
     :received {:tag :nothing :cost :low}
     :outcome {:tag :operator-return :residual-id "prepared/reserved"
               :request request}
     :step-token-cost 2
     :trial (prepared-trial "prepared/click-return" "prepared/run-return" 4
                            [{:before 773/1036 :after claim-after}
                             {:before 1/3 :after 1/3}]
                            [nil :low]
                            a-matrix full-B [1 1] 1 0))))

(def ^:private return-packet (return-packet* pinned-A 777/1036))
(def ^:private discriminating-return-packet (return-packet* discriminating-A 6/7))

(def ^:private attempt-reference
  {:d-handed handed-d :state-index holds-cells
   :A pinned-A :B full-B :policy [0 0] :action-index 0 :observation-index 5
   :residual-index 0 :slot 5})

(def ^:private return-reference
  {:d-handed handed-d :state-index holds-cells
   :A pinned-A :B full-B :policy [1 1] :action-index 1 :observation-index 0
   :residual-index 0 :slot 4})

(def ^:private discriminating-return-reference
  (assoc return-reference :A discriminating-A))

(defn- decode [packet]
  (let [bytes (wire packet)]
    (record/decode-held-click
     bytes {:click-id (:click-id packet) :run-id (:run-id packet)
            :slot (:slot packet) :source-sha256 (sha256 bytes)})))

(defn- run-case [packet reference]
  (let [{:keys [status value] :as decoded} (decode packet)]
    (is (= :ok status) (str "fixture must decode as a held click: " (pr-str decoded)))
    (recompute value reference)))

;;; Positive arms

(deftest recomputes-observed-attempt
  (testing "observed attempt arm: identity B, cell [passing-witness medium] = observation 5"
    (let [result (run-case attempt-packet attempt-reference)]
      (is (= :ok (:status result)))
      (is (= handed-d (:prior result)) "exact handed prior, cell by cell")
      (is (= handed-d (:decision-prior result)) "decision prior is a distinct channel")
      (is (= [9/10 0 1/10 0] (:posterior result))
          "hand-derived literal posterior, not the kernel's own output")
      (is (= [773/1036 9/10] [(:before-marginal result) (:after-marginal result)]))
      (is (= 5 (:observation-index result)))
      (is (= (:posterior result)
             (belief/belief-under
              {:D handed-d :A pinned-A :B full-B :observations (vec (range 12))}
              [0 0] [{:kind :nothing} {:kind :said :value 5}] 1))
          "beliefUnder compatibility on the same two receipt tags"))))

(deftest recomputes-return-control-lean-parity
  (testing "pinned Lean return arm: .said [none cost] conditions (constant 1/4 likelihood)"
    (let [result (run-case return-packet return-reference)]
      (is (= :ok (:status result)))
      (is (= [0 777/1036 0 259/1036] (:posterior result))
          "the pinned Lean prepared-witness posterior")
      (is (= [773/1036 777/1036] [(:before-marginal result) (:after-marginal result)]))
      (is (= 0 (:observation-index result)))
      (is (= (:posterior result)
             (belief/belief-under
              {:D handed-d :A pinned-A :B full-B :observations (vec (range 12))}
              [1 1] [{:kind :nothing} {:kind :said :value 0}] 1))
          "beliefUnder compatibility"))))

(deftest recomputes-return-control-discriminating
  (testing "nonconstant [nil low] likelihood 1/2 vs 1/4: conditioning is observable"
    (let [result (run-case discriminating-return-packet discriminating-return-reference)]
      (is (= :ok (:status result)))
      (is (= [0 6/7 0 1/7] (:posterior result))
          "skipping the update would leave [0,777/1036,0,259/1036]")
      (is (= [773/1036 6/7] [(:before-marginal result) (:after-marginal result)]))
      (is (= (:posterior result)
             (belief/belief-under
              {:D handed-d :A discriminating-A :B full-B :observations (vec (range 12))}
              [1 1] [{:kind :nothing} {:kind :said :value 0}] 1))
          "beliefUnder compatibility"))))

;;; Refusal plants

(defn- expect-refusal [reason packet reference]
  (let [result (run-case packet reference)]
    (is (= :refused (:status result)))
    (is (= reason (:reason result)))))

(deftest refuses-reconstructed-prior
  (testing "same-holds-mass wrong DECISION PRIOR with untouched dHanded"
    (expect-refusal
     :reconstructed-prior
     (assoc-in attempt-packet [:trial :decision-prior] [100/1036 673/1036 4/1036 259/1036])
     attempt-reference))
  (testing "mass-dropping wrong decision prior is the same channel"
    (expect-refusal
     :reconstructed-prior
     (assoc-in attempt-packet [:trial :decision-prior] [773/1036 0 4/1036 259/1036])
     attempt-reference)))

(deftest refuses-wrong-handed-d
  (testing "wrong dHanded with the decision prior correct"
    (expect-refusal
     :wrong-handed-d
     (assoc-in attempt-packet [:trial :d-handed] [100/1036 673/1036 4/1036 259/1036])
     attempt-reference)))

(deftest refuses-wrong-before-marginal
  (testing "the claim reads only the holds/not-probed cell, not both holds cells"
    (expect-refusal :wrong-before-marginal
                    (assoc-in attempt-packet [:trial :claims 0 :before] 769/1036)
                    attempt-reference)))

(deftest refuses-wrong-after-marginal
  (testing "exact after-marginal plant: 7/8 against valid 9/10 arithmetic"
    (expect-refusal :wrong-after-marginal
                    (assoc-in attempt-packet [:trial :claims 0 :after] 7/8)
                    attempt-reference)))

(deftest refuses-changed-other-residual
  (testing "the nonselected residual's after scalar moved inside [0,1]"
    (expect-refusal :changed-other-residual
                    (assoc-in attempt-packet [:trial :claims 1 :after] 501/1000)
                    attempt-reference)))

(deftest refuses-wrong-A
  (let [flipped-A (mapv (fn [s]
                          (mapv (fn [o]
                                  (if (or (= s 0) (= s 2))
                                    (cond
                                      (< o 4) 0
                                      (or (and (= s 0) (<= 8 o))
                                          (and (= s 2) (< o 8))) 9/40
                                      :else 1/40)
                                    (if (< o 4) 1/4 0)))
                                (range 12)))
                        (range 4))]
    (testing "a normalized but distinct A at one retained step, receipt preserved"
      (expect-refusal :wrong-A
                      (assoc-in attempt-packet [:trial :A] [pinned-A flipped-A])
                      attempt-reference))
    (testing "a normalized but distinct adapter A against the pinned record A"
      (expect-refusal :wrong-A attempt-packet (assoc attempt-reference :A flipped-A)))))

(deftest refuses-wrong-B
  (testing "swapped action rows in one retained step's table"
    (expect-refusal :wrong-B
                    (assoc-in attempt-packet [:trial :B] [[return-B attempt-B] full-B])
                    attempt-reference))
  (testing "a normalized but distinct adapter B against the pinned record B"
    (expect-refusal :wrong-B
                    attempt-packet
                    (assoc attempt-reference :B [return-B attempt-B]))))

(deftest refuses-wrong-action
  (testing "retained selected action index wrong while everything else is valid"
    (expect-refusal :wrong-action
                    (assoc-in attempt-packet [:trial :action-index] 1)
                    attempt-reference))
  (testing "retained policy wrong while everything else is valid"
    (expect-refusal :wrong-action
                    (assoc-in attempt-packet [:trial :policy] [1 1])
                    attempt-reference))
  (testing "reference selected action disagrees with the BUILD-1 envelope tag"
    (expect-refusal :wrong-action attempt-packet (assoc attempt-reference :action-index 1)))
  (testing "wrong selected index is refused even with two co-supplied equal B arrays"
    (let [shared [return-B return-B]]
      (expect-refusal :wrong-action
                      (assoc-in attempt-packet [:trial :B] [shared shared])
                      (assoc attempt-reference :B shared :action-index 1)))))

(deftest refuses-wrong-observation
  (testing "retained mapped observation wrong while everything else is valid"
    (expect-refusal :wrong-observation
                    (assoc-in attempt-packet [:trial :observation-index] 6)
                    attempt-reference))
  (testing "reference mapped observation disagrees with the retained :said cell"
    (expect-refusal :wrong-observation
                    attempt-packet (assoc attempt-reference :observation-index 6))))

(deftest refuses-swapped-slot
  (testing "the neighboring slot's binding does not match this record"
    (expect-refusal :swapped-slot attempt-packet (assoc attempt-reference :slot 6)))
  (testing "the selected residual is not the referenced residual index,
            with the nonselected row given otherwise-correct values"
    (let [packet (-> attempt-packet
                     (assoc-in [:trial :claims 1] {:before 773/1036 :after 9/10})
                     (assoc-in [:trial :claims 0] {:before 1/2 :after 1/2}))]
      (expect-refusal :swapped-slot packet (assoc attempt-reference :residual-index 1)))))

(deftest refuses-impossible-receipt
  (testing "zero evidence for the action prediction refuses"
    (expect-refusal :impossible-receipt
                    (assoc-in attempt-packet [:trial :B] [[return-B return-B] [return-B return-B]])
                    (assoc attempt-reference :B [return-B return-B])))
  (testing "negative control: a D-fallback would ACCEPT, since the claimed after
            is exactly the handed D holds marginal"
    (expect-refusal :impossible-receipt
                    (-> attempt-packet
                        (assoc-in [:trial :B] [[return-B return-B] [return-B return-B]])
                        (assoc-in [:trial :claims 0 :after] 773/1036))
                    (assoc attempt-reference :B [return-B return-B]))))

(deftest refuses-unsupported-state-mapping
  (testing "duplicate holds index"
    (expect-refusal :unsupported-state-mapping
                    attempt-packet (assoc attempt-reference :state-index [0 0])))
  (testing "out-of-range holds index"
    (expect-refusal :unsupported-state-mapping
                    attempt-packet (assoc attempt-reference :state-index [0 4])))
  (testing "wrong pair of cells"
    (expect-refusal :unsupported-state-mapping
                    attempt-packet (assoc attempt-reference :state-index [0 2]))))

(deftest refuses-unsupported-claim-shape
  (testing "nonselected claim fields missing, residual identity preserved"
    (expect-refusal :unsupported-claim-shape
                    (assoc-in attempt-packet [:trial :claims 1] {})
                    attempt-reference))
  (testing "ragged retained A"
    (expect-refusal :unsupported-claim-shape
                    (assoc-in attempt-packet [:trial :A] [(assoc pinned-A 0 []) (assoc pinned-A 0 [])])
                    attempt-reference))
  (testing "nonstochastic retained B row"
    (let [bad-B (assoc attempt-B 0 [2 0 0 0])]
      (expect-refusal :unsupported-claim-shape
                      (assoc-in attempt-packet [:trial :B] [[bad-B return-B] [bad-B return-B]])
                      attempt-reference)))
  (testing "signed retained D"
    (expect-refusal :unsupported-claim-shape
                    (assoc-in attempt-packet [:trial :d-handed] [1/2 3/4 -1/4 0])
                    attempt-reference)))

(deftest refuses-unsupported-reference-shape
  (testing "ragged reference A"
    (expect-refusal :unsupported-reference-shape
                    attempt-packet (assoc attempt-reference :A (assoc pinned-A 0 []))))
  (testing "signed reference D"
    (expect-refusal :unsupported-reference-shape
                    attempt-packet (assoc attempt-reference :d-handed [1/2 3/4 -1/4 0])))
  (testing "nonstochastic reference B row"
    (expect-refusal :unsupported-reference-shape
                    attempt-packet (assoc attempt-reference :B [(assoc attempt-B 0 [2 0 0 0]) return-B]))))

(deftest refuses-inexact-numeric-domain-through-real-decode
  (testing "mixed BigDecimal/ratio A row reaches BUILD-2 via a successful BUILD-1 decode"
    (let [a (assoc pinned-A 0 [1/2 0M 1/6 1/6 1/6 0 0 0 0 0 0 0])
          {:keys [status value]} (decode (assoc-in attempt-packet [:trial :A] [a a]))]
      (is (= :ok status) "decoder passes the decimal row through unchanged")
      (is (= :unsupported-claim-shape
             (:reason (recompute value attempt-reference)))
          "typed refusal, not ArithmeticException on non-terminating expansion")))
  (testing "decimal retained decision prior is refused on its own channel"
    (let [prior [0M 1/3 0 2/3]
          {:keys [status value]} (decode (assoc-in attempt-packet [:trial :decision-prior] prior))]
      (is (= :ok status))
      (is (= :unsupported-claim-shape (:reason (recompute value attempt-reference))))))
  (testing "decimal retained dHanded is refused on its own channel"
    (let [prior [0M 1/3 0 2/3]
          {:keys [status value]} (decode (assoc-in attempt-packet [:trial :d-handed] prior))]
      (is (= :ok status))
      (is (= :unsupported-claim-shape (:reason (recompute value attempt-reference))))))
  (testing "decimal reference D and A rows are refused on the reference channel"
    (is (= :unsupported-reference-shape
           (:reason (run-case attempt-packet
                              (assoc attempt-reference :d-handed [0M 1/3 0 2/3])))))
    (is (= :unsupported-reference-shape
           (:reason (run-case attempt-packet
                              (assoc attempt-reference :A
                                     (assoc pinned-A 0 [1/2 0M 1/6 1/6 1/6 0 0 0 0 0 0 0])))))))
  (testing "legal exact integers and ratios still pass the same gate"
    (let [exact-A (assoc pinned-A 0 [0 0 0 0 1/4 1/4 1/4 1/4 0 0 0 0])
          result (run-case (-> attempt-packet
                               (assoc-in [:trial :A] [exact-A exact-A])
                               (assoc-in [:trial :claims 0 :after] 10/11))
                           (assoc attempt-reference :A exact-A))]
      (is (= :ok (:status result)))
      (is (= [10/11 0 1/11 0] (:posterior result))))))

(deftest discriminating-binding-controls
  (testing "action vs actual envelope: matching reference/retained index and policy,
            identical B alternatives, unchanged :attempt-fill envelope"
    (let [pin-b [attempt-B attempt-B]
          packet (-> attempt-packet
                     (assoc-in [:trial :B] [pin-b pin-b])
                     (assoc-in [:trial :policy] [1 1])
                     (assoc-in [:trial :action-index] 1))]
      (expect-refusal :wrong-action packet
                      (assoc attempt-reference :B pin-b :policy [1 1] :action-index 1))))
  (testing "policy vs action: mutually matching wrong policy, action 0 unchanged"
    (expect-refusal :wrong-action
                    (assoc-in attempt-packet [:trial :policy] [1 1])
                    (assoc attempt-reference :policy [1 1])))
  (testing "observation vs checked .said cell: both indices 6, equal likelihood columns"
    (expect-refusal :wrong-observation
                    (assoc-in attempt-packet [:trial :observation-index] 6)
                    (assoc attempt-reference :observation-index 6)))
  (testing "normalized step-0-only A change"
    (let [swapped-A (assoc pinned-A 0 (assoc (nth pinned-A 0) 4 1/40 8 9/40))]
      (expect-refusal :wrong-A
                      (assoc-in attempt-packet [:trial :A] [swapped-A pinned-A])
                      attempt-reference)))
  (testing "normalized step-1-only B change"
    (let [swapped-B [return-B attempt-B]]
      (expect-refusal :wrong-B
                      (assoc-in attempt-packet [:trial :B] [full-B swapped-B])
                      attempt-reference))))

(deftest real-neighboring-envelope-binds-its-own-slot
  (let [neighbor (-> attempt-packet
                     (assoc :slot 6)
                     (assoc-in [:trial :receipts 0 :slot] 6)
                     (assoc-in [:trial :receipts 1 :slot] 6))
        bytes (wire neighbor)
        base {:click-id (:click-id neighbor) :run-id (:run-id neighbor)
              :source-sha256 (sha256 bytes)}]
    (testing "the real adjacent envelope decodes under its own slot"
      (is (= :ok (:status (record/decode-held-click bytes (assoc base :slot 6))))))
    (testing "BUILD-1 rejects the old slot binding for those bytes"
      (is (= :foreign-slot (:reason (record/decode-held-click bytes (assoc base :slot 5))))))
    (testing "BUILD-2 refuses the neighbor against this reference slot"
      (is (= :swapped-slot
             (:reason (recompute (:value (record/decode-held-click bytes (assoc base :slot 6)))
                                 attempt-reference)))))))

(deftest no-throw-on-hostile-input
  (testing "typed refusals instead of exceptions"
    (doseq [result [(run-case attempt-packet (assoc attempt-reference :state-index [0 4]))
                    (run-case attempt-packet (assoc attempt-reference :A [[1]]))
                    (run-case (assoc-in attempt-packet [:trial :claims 1] {}) attempt-reference)
                    (recompute nil attempt-reference)
                    (recompute (get (decode attempt-packet) :value) nil)]]
      (is (= :refused (:status result)) (pr-str result)))))
