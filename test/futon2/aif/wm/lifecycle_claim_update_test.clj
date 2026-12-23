(ns futon2.aif.wm.lifecycle-claim-update-test
  "BUILD-2: recompute the selected residual's lower belief from the exact
  handed D and in-use A/B of a retained two-step click, checking the record's
  claimed scalars against that recomputation.

  The A/B/D literals below are pinned independently from the Lean prepared
  correspondence witness
  (DarkTower/WarMachine/LifecycleClickRecordCheckD.lean, Examples.expected):
  state order [holds/probed, holds/not-probed, fails/probed, fails/not-probed],
  observations indexed by (Option ObservationValue) x CostBucket as
  none -> 0..3, passingWitness -> 4..7, recordedMismatch -> 8..11, and
  D = [4,769,4,259]/1036 with holds marginal 773/1036. The expected
  posteriors are hand-derived literals, not outputs of the subject kernel:
  the observed arm (identity B, observed cell [passing-witness medium] = 5)
  conditions to [9/10, 0, 1/10, 0]; the return arm (Lean B: every state
  except fails/not-probed collapses to holds/not-probed; cell [none low] = 0)
  conditions to [0, 777/1036, 0, 259/1036], matching the pinned Lean
  posterior."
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

;;; Independent pinned tables (see ns docstring).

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

(def ^:private return-B
  (mapv (fn [s]
          (mapv (fn [next] (if (= next (if (= s 3) 3 1)) 1 0)) (range 4)))
        (range 4)))

(def ^:private attempt-B
  (mapv (fn [s]
          (mapv (fn [next] (if (= next s) 1 0)) (range 4)))
        (range 4)))

;;; Fixtures on the approved BUILD-1 held-click shape. Model claims live in
;;; the retained :trial (per-step :A/:B, :d-handed, per-residual :claims
;;; aligned with :before :residuals); the BUILD-1 decoder retains :trial
;;; untouched and checks the boundary around it.

(def ^:private reading
  {:id "prepared/reading-verify"
   :sha256 "1111111111111111111111111111111111111111111111111111111111111111"})

(defn- prepared-trial [id run slot claims receipt-cell a-steps b-steps]
  {:horizon 1 :stop 1
   :receipts [{:click-id id :run-id run :slot slot :step 0 :tag :nothing}
              {:click-id id :run-id run :slot slot :step 1 :tag :said
               :cell receipt-cell}]
   :d-handed handed-d
   :A a-steps
   :B b-steps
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
                            [pinned-A pinned-A] [attempt-B attempt-B]))))

(def ^:private return-packet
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
                            [{:before 773/1036 :after 777/1036}
                             {:before 1/3 :after 1/3}]
                            [nil :low]
                            [pinned-A pinned-A] [return-B return-B]))))

(def ^:private attempt-reference
  {:d-handed handed-d :A pinned-A :B attempt-B
   :state-index holds-cells :residual-index 0 :slot 5})

(def ^:private return-reference
  {:d-handed handed-d :A pinned-A :B return-B
   :state-index holds-cells :residual-index 0 :slot 4})

(defn- decode [packet]
  (let [bytes (wire packet)]
    (record/decode-held-click
     bytes {:click-id (:click-id packet) :run-id (:run-id packet)
            :slot (:slot packet) :source-sha256 (sha256 bytes)})))

(deftest recomputes-observed-attempt-and-return-control
  (testing "observed attempt arm: identity B, cell [passing-witness medium] = observation 5"
    (let [{:keys [status value]} (decode attempt-packet)]
      (is (= :ok status) "BUILD-1 decoder accepts the fixture envelope")
      (let [result (recompute value attempt-reference)]
        (is (= :ok (:status result)))
        (is (= handed-d (:prior result)) "exact handed prior, cell by cell")
        (is (= [9/10 0 1/10 0] (:posterior result))
            "hand-derived literal posterior, not the kernel's own output")
        (is (= [773/1036 9/10] [(:before-marginal result) (:after-marginal result)]))
        (is (= 5 (:observation-index result)))
        (is (= (:posterior result)
               (belief/belief-under
                {:D handed-d :A pinned-A :B [attempt-B return-B]
                 :observations (vec (range 12))}
                [0 0] [{:kind :nothing} {:kind :said :value 5}] 1))
            "beliefUnder compatibility on the same two receipt tags"))))
  (testing "return control arm: .said [none cost] also conditions, unlike step-0 .nothing"
    (let [{:keys [status value]} (decode return-packet)]
      (is (= :ok status) "BUILD-1 decoder accepts the fixture envelope")
      (let [result (recompute value return-reference)]
        (is (= :ok (:status result)))
        (is (= handed-d (:prior result)))
        (is (= [0 777/1036 0 259/1036] (:posterior result))
            "the pinned Lean prepared-witness posterior")
        (is (= [773/1036 777/1036] [(:before-marginal result) (:after-marginal result)]))
        (is (= 0 (:observation-index result)))
        (is (= (:posterior result)
               (belief/belief-under
                {:D handed-d :A pinned-A :B [attempt-B return-B]
                 :observations (vec (range 12))}
                [1 1] [{:kind :nothing} {:kind :said :value 0}] 1))
            "beliefUnder compatibility on the same two receipt tags")))))

(defn- expect-refusal [reason packet reference]
  (let [{:keys [status value]} (decode packet)]
    (is (= :ok status) "mutant still decodes as a held click")
    (let [result (recompute value reference)]
      (is (= :refused (:status result)))
      (is (= reason (:reason result))))))

(deftest refuses-reconstructed-prior
  (testing "the claimed prior drops positive probed mass but keeps the holds total"
    (expect-refusal :reconstructed-prior
                    (assoc-in attempt-packet [:trial :d-handed]
                              [773/1036 0 4/1036 259/1036])
                    attempt-reference)))

(deftest refuses-wrong-before-marginal
  (testing "the claim reads only the holds/not-probed cell, not both holds cells"
    (expect-refusal :wrong-before-marginal
                    (assoc-in attempt-packet [:trial :claims 0 :before] 769/1036)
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
      (expect-refusal :wrong-A
                      attempt-packet
                      (assoc attempt-reference :A flipped-A)))))

(deftest refuses-wrong-B
  (testing "a normalized but distinct selected B row at one retained step"
    (expect-refusal :wrong-B
                    (assoc-in attempt-packet [:trial :B] [return-B attempt-B])
                    attempt-reference))
  (testing "a normalized but distinct adapter B against the pinned record B"
    (expect-refusal :wrong-B
                    attempt-packet
                    (assoc attempt-reference :B return-B))))

(deftest refuses-wrong-handed-d
  (testing "two cells of the holds group redistributed, normalization and marginal kept"
    (expect-refusal :wrong-handed-d
                    (assoc-in attempt-packet [:trial :d-handed]
                              [100/1036 673/1036 4/1036 259/1036])
                    attempt-reference)))

(deftest refuses-swapped-slot
  (testing "the neighboring slot's binding does not match this record"
    (expect-refusal :swapped-slot
                    attempt-packet
                    (assoc attempt-reference :slot 6)))
  (testing "the selected residual is not the referenced residual index"
    (expect-refusal :swapped-slot
                    attempt-packet
                    (assoc attempt-reference :residual-index 1))))

(deftest refuses-impossible-receipt
  (testing "a valid cell with zero evidence for the action prediction refuses;
            a fallback that returns D would pass normalization"
    (expect-refusal :impossible-receipt
                    (assoc-in attempt-packet [:trial :B] [return-B return-B])
                    (assoc attempt-reference :B return-B))))
