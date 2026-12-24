(ns futon2.aif.wm.lifecycle-receipt-cell-test
  "WM-P3a: step-1 semantic observation cell projected from a genuine BUILD-1
  held click, bound to independently expected click/site bytes. Symbolic only:
  the retained cost bucket is declared input, never metered or inferred here."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]])
  (:import [java.nio.charset StandardCharsets]
           [java.security MessageDigest]
           [java.util HexFormat]))

(defn- project [bytes expected]
  ;; The red test commit must run assertions before the implementation exists.
  (if (io/resource "futon2/aif/wm/lifecycle_receipt_cell.clj")
    ((requiring-resolve 'futon2.aif.wm.lifecycle-receipt-cell/held-click-observation-cell)
     bytes expected)
    {:status :cell-projection-not-implemented}))

(defn- sha256 [^String bytes]
  (.formatHex (HexFormat/of)
              (.digest (MessageDigest/getInstance "SHA-256")
                       (.getBytes bytes StandardCharsets/UTF_8))))

(defn- wire [packet] (pr-str packet))

(def ^:private reading
  {:id "p3a/reading-verify"
   :sha256 "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})

(defn- prepared [id run slot residual action received outcome after-fuel artifact]
  (let [before {:phase :verify :reading reading :residuals [residual] :fuel 40}
        key {:click-id id :run-id run :slot slot}]
    (array-map
     :schema :wm.lifecycle/held-click-v1
     :click-id id :run-id run :slot slot
     :source {:reading-id (:id reading) :reading-sha256 (:sha256 reading)}
     :reading reading :before before :after (assoc before :fuel after-fuel)
     :selected-action action :enacted-action action
     :enactment {:selected action :enacted action :grounded-commit "p3a/rev-9"
                 :artifact-revision artifact}
     :received received :outcome outcome
     :step-token-cost (if artifact 3 2)
     :trial {:horizon 1 :stop 1
             :receipts [(assoc key :step 0 :tag :nothing)
                        (assoc key :step 1 :tag :said :cell [(:value received) (:cost received)])]})))

(defn- attempt-packet [click-id slot value cost]
  (let [residual {:id (str click-id "-residual") :resolver :local}
        action {:tag :attempt-fill :residual-id (:id residual)}]
    (prepared click-id "p3a/run-attempt" slot residual action
              {:tag :observed :residual-id (:id residual) :value value :cost cost
               :artifact-revision "p3a/rev-9" :author "p3a/author" :judge "p3a/judge"
               :instrument {:modality "replay" :revision "p3a/instrument-r2"
                            :code-hash "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
                            :reliability 4/5}
               :evidence {:tag :independent-replay :receipt (str click-id "-replay")}}
              {:tag :residual-observed :residual-id (:id residual)}
              37 "p3a/rev-9")))

(def ^:private pass-packet (attempt-packet "p3a/click-attempt-pass" 5 :passing-witness :medium))
(def ^:private mismatch-packet (attempt-packet "p3a/click-attempt-mismatch" 7 :recorded-mismatch :high))

(def ^:private return-packet
  (let [residual {:id "p3a/reserved" :resolver :operator}
        request {:question "Does the held witness cover the reserved claim?"
                 :reading-sha256 (:sha256 reading)
                 :cited-spans [[0 8] [12 25]]
                 :ground {:tag :operator-reserved}}
        action {:tag :return-to-operator :residual-id (:id residual) :request request}]
    (prepared "p3a/click-return" "p3a/run-return" 4 residual action
              {:tag :nothing :cost :high}
              {:tag :operator-return :residual-id (:id residual) :request request}
              40 nil)))

;; Independent byte pins: computed once from the wire bytes above, then frozen.
(def ^:private pass-expected
  {:click-id "p3a/click-attempt-pass" :run-id "p3a/run-attempt" :slot 5
   :source-sha256 "d5043d5b2df7a67a58d84a1d08a03ba10935cbd537d88c0e716ffcb3db914dde"})

(def ^:private mismatch-expected
  {:click-id "p3a/click-attempt-mismatch" :run-id "p3a/run-attempt" :slot 7
   :source-sha256 "a4eb73e64b2b15883baa3054264d7e083382aed76c1eacb655f791c7c6d057d5"})

(def ^:private return-expected
  {:click-id "p3a/click-return" :run-id "p3a/run-return" :slot 4
   :source-sha256 "bec96b845d8ada4a9a80777680dbc8419a2d8ea1e6969a558435be83d9997d2e"})

(defn- expect-refusal [reason bytes expected]
  (let [result (project bytes expected)]
    (is (= :refused (:status result))
        (str "Expected typed refusal " reason ", got " (:status result)))
    (is (= reason (:reason result))
        (str "Expected refusal reason " reason ", got " (:reason result)))))

(defn- expect-rehashed-refusal [reason packet expected]
  (let [bytes (wire packet)]
    (expect-refusal reason bytes (assoc expected :source-sha256 (sha256 bytes)))))

(deftest independent-byte-pins-hold
  (is (= (:source-sha256 pass-expected) (sha256 (wire pass-packet))))
  (is (= (:source-sha256 mismatch-expected) (sha256 (wire mismatch-packet))))
  (is (= (:source-sha256 return-expected) (sha256 (wire return-packet)))))

(deftest observed-attempt-yields-literal-value-cost-cell
  (testing "passing witness at medium bucket"
    (let [{:keys [status observation-cell] :as result}
          (project (wire pass-packet) pass-expected)]
      (is (= :ok status))
      (is (= [:passing-witness :medium] observation-cell))
      (is (= pass-expected (select-keys result [:click-id :run-id :slot :source-sha256])))))
  (testing "recorded mismatch at high bucket: no default or zero substitution"
    (let [{:keys [status observation-cell]} (project (wire mismatch-packet) mismatch-expected)]
      (is (= :ok status))
      (is (= [:recorded-mismatch :high] observation-cell)))))

(deftest verified-return-yields-nil-cost-step-one-cell
  (let [packet return-packet
        {:keys [status observation-cell] :as result} (project (wire packet) return-expected)]
    (testing "the step-1 cell is [nil cost-bucket] with the declared nontrivial bucket"
      (is (= :ok status))
      (is (= [nil :high] observation-cell))
      (is (= return-expected (select-keys result [:click-id :run-id :slot :source-sha256]))))
    (testing "the step-0 receipt is a :nothing event with no cell, not this cell"
      (let [receipts (get-in packet [:trial :receipts])]
        (is (= :nothing (:tag (nth receipts 0))))
        (is (not (contains? (nth receipts 0) :cell)))
        (is (= :said (:tag (nth receipts 1))))
        (is (= [nil :high] (:cell (nth receipts 1))))))))

(deftest step-zero-absence-is-not-a-step-one-no-reading-cell
  (testing "a missing step-1 receipt refuses; it never yields [nil cost]"
    (expect-rehashed-refusal :missing-slot (update-in return-packet [:trial :receipts] pop)
                             return-expected))
  (testing "a step-0 receipt carrying an observation refuses as a step-0 observation"
    (let [receipt (assoc (get-in return-packet [:trial :receipts 0])
                         :tag :said :cell [nil :high])]
      (expect-rehashed-refusal :step-zero-observation
                               (assoc-in return-packet [:trial :receipts 0] receipt)
                               return-expected))))

(deftest refuses-wrong-site-and-wrong-bytes
  (testing "foreign bytes under this site's digest"
    (expect-refusal :foreign-source (wire pass-packet)
                    (assoc pass-expected :source-sha256 (:source-sha256 return-expected))))
  (testing "the caller's slot is independent of the envelope's own identities"
    (expect-refusal :foreign-slot (wire pass-packet) (assoc pass-expected :slot 6)))
  (testing "the caller's click identity is independent"
    (expect-refusal :foreign-source (wire pass-packet)
                    (assoc pass-expected :click-id "p3a/other-click"))))

(deftest refuses-malformed-or-missing-receipt-and-cost
  (testing "received without its declared cost bucket"
    (expect-rehashed-refusal :absent-lifecycle-evidence
                             (update pass-packet :received dissoc :cost)
                             pass-expected))
  (testing "a receipt cell that substitutes a cheaper bucket than declared"
    (expect-rehashed-refusal :absent-lifecycle-evidence
                             (assoc-in pass-packet [:trial :receipts 1 :cell] [:passing-witness :low])
                             pass-expected)))

(deftest refuses-unsupported-exhausted-evidence
  (expect-rehashed-refusal
   :exhausted-no-trial
   (-> return-packet (dissoc :trial) (assoc :outcome {:tag :fuel-exhausted})
       (assoc-in [:before :fuel] 1) (assoc-in [:after :fuel] 1))
   return-expected))

(deftest cell-is-derived-not-defaulted
  (testing "each supported verdict keeps its own literal bucket"
    (is (= [:passing-witness :medium]
           (:observation-cell (project (wire pass-packet) pass-expected))))
    (is (= [:recorded-mismatch :high]
           (:observation-cell (project (wire mismatch-packet) mismatch-expected))))
    (is (= [nil :high]
           (:observation-cell (project (wire return-packet) return-expected))))))
