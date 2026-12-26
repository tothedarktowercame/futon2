(ns futon2.aif.wm.lifecycle-enacted-action-test
  "WM-P3b checked public raw boundary and independently declared action order."
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-click-record :as record]
            [futon2.aif.wm.lifecycle-enacted-action :as action])
  (:import [java.nio.charset StandardCharsets]
           [java.security MessageDigest]
           [java.util HexFormat]))

(defn- validate [bytes offered expected]
  ;; The previous implementation only exports the two-argument post-decode seam.
  ;; A missing checked arity must make the red assertions fail, not abort them.
  (try
    (action/validate-selected-action bytes offered expected)
    (catch clojure.lang.ArityException _ {:status :no-checked-entry})))

(defn- sha256 [^String bytes]
  (.formatHex (HexFormat/of)
              (.digest (MessageDigest/getInstance "SHA-256")
                       (.getBytes bytes StandardCharsets/UTF_8))))

(defn- wire [packet] (pr-str packet))

(def ^:private reading
  {:id "prepared/reading-verify"
   :sha256 "1111111111111111111111111111111111111111111111111111111111111111"})

(def ^:private attempt-packet
  (let [residual {:id "prepared/local" :resolver :local}
        action {:tag :attempt-fill :residual-id "prepared/local"}
        before {:phase :verify :reading reading :residuals [residual] :fuel 40}]
    (array-map
     :schema :wm.lifecycle/held-click-v1
     :click-id "prepared/click-attempt" :run-id "prepared/run-attempt" :slot 5
     :source {:reading-id (:id reading) :reading-sha256 (:sha256 reading)}
     :reading reading :before before :after (assoc before :fuel 37)
     :selected-action action :enacted-action action
     :enactment {:selected action :enacted action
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
     :trial {:horizon 1 :stop 1
             :receipts [{:click-id "prepared/click-attempt" :run-id "prepared/run-attempt"
                         :slot 5 :step 0 :tag :nothing}
                        {:click-id "prepared/click-attempt" :run-id "prepared/run-attempt"
                         :slot 5 :step 1 :tag :said :cell [:passing-witness :medium]}]})))

(def ^:private return-packet
  (let [residual {:id "prepared/reserved" :resolver :operator}
        request {:question "Does the held witness cover the reserved claim?"
                 :reading-sha256 (:sha256 reading)
                 :cited-spans [[0 8] [12 25]]
                 :ground {:tag :operator-reserved}}
        action {:tag :return-to-operator :residual-id "prepared/reserved"
                :request request}
        before {:phase :verify :reading reading :residuals [residual] :fuel 40}]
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
     :trial {:horizon 1 :stop 1
             :receipts [{:click-id "prepared/click-return" :run-id "prepared/run-return"
                         :slot 4 :step 0 :tag :nothing}
                        {:click-id "prepared/click-return" :run-id "prepared/run-return"
                         :slot 4 :step 1 :tag :said :cell [nil :low]}]})))

(def ^:private standard-order [:attempt :return-to-operator])
(def ^:private swapped-order [:return-to-operator :attempt])

;; Literal held bytes from the failing boundary case.  Neither the receipt nor
;; its expected digest/site is derived through production code.
(def ^:private malformed-held-bytes
  "{:schema :wm.lifecycle/held-click-v1, :click-id \"prepared/click-return\", :run-id \"prepared/run-return\", :slot 4, :source {:reading-id \"prepared/reading-verify\", :reading-sha256 \"1111111111111111111111111111111111111111111111111111111111111111\"}, :reading {:id \"prepared/reading-verify\", :sha256 \"1111111111111111111111111111111111111111111111111111111111111111\"}, :before {:phase :verify, :reading {:id \"prepared/reading-verify\", :sha256 \"1111111111111111111111111111111111111111111111111111111111111111\"}, :residuals [{:id \"prepared/reserved\", :resolver :operator}], :fuel 40}, :after {:phase :verify, :reading {:id \"prepared/reading-verify\", :sha256 \"1111111111111111111111111111111111111111111111111111111111111111\"}, :residuals [{:id \"prepared/reserved\", :resolver :operator}], :fuel 40}, :selected-action {:tag :return-to-operator, :residual-id \"prepared/reserved\", :request {:question \"Does the held witness cover the reserved claim?\", :reading-sha256 \"1111111111111111111111111111111111111111111111111111111111111111\", :cited-spans [[0 8] [12 25]], :ground (:tag :operator-reserved :stray)}}, :enacted-action {:tag :return-to-operator, :residual-id \"prepared/reserved\", :request {:question \"Does the held witness cover the reserved claim?\", :reading-sha256 \"1111111111111111111111111111111111111111111111111111111111111111\", :cited-spans [[0 8] [12 25]], :ground (:tag :operator-reserved :stray)}}, :enactment {:selected {:tag :return-to-operator, :residual-id \"prepared/reserved\", :request {:question \"Does the held witness cover the reserved claim?\", :reading-sha256 \"1111111111111111111111111111111111111111111111111111111111111111\", :cited-spans [[0 8] [12 25]], :ground (:tag :operator-reserved :stray)}}, :enacted {:tag :return-to-operator, :residual-id \"prepared/reserved\", :request {:question \"Does the held witness cover the reserved claim?\", :reading-sha256 \"1111111111111111111111111111111111111111111111111111111111111111\", :cited-spans [[0 8] [12 25]], :ground (:tag :operator-reserved :stray)}}, :grounded-commit \"prepared/rev-7\", :artifact-revision nil}, :received {:tag :nothing, :cost :low}, :outcome {:tag :operator-return, :residual-id \"prepared/reserved\", :request {:question \"Does the held witness cover the reserved claim?\", :reading-sha256 \"1111111111111111111111111111111111111111111111111111111111111111\", :cited-spans [[0 8] [12 25]], :ground (:tag :operator-reserved :stray)}}, :step-token-cost 2, :trial {:horizon 1, :stop 1, :receipts [{:click-id \"prepared/click-return\", :run-id \"prepared/run-return\", :slot 4, :step 0, :tag :nothing} {:click-id \"prepared/click-return\", :run-id \"prepared/run-return\", :slot 4, :step 1, :tag :said, :cell [nil :low]}]}}")

(def ^:private malformed-held-reference
  {:click-id "prepared/click-return"
   :run-id "prepared/run-return"
   :slot 4
   :source-sha256 "c996e4547c7e690076f56f1a159df7eb931f30c53a9ef189459fe0676e5a385f"
   :action-order standard-order})

;; Prepared pins are independent inputs, never computed from the offer by validate.
(def ^:private attempt-reference
  {:click-id "prepared/click-attempt" :run-id "prepared/run-attempt" :slot 5
   :source-sha256 "712005a013cded1aaa477096fd80e57a3fd80f3e3193ab60bf81282fe65b759a"
   :action-order standard-order})
(def ^:private return-reference
  {:click-id "prepared/click-return" :run-id "prepared/run-return" :slot 4
   :source-sha256 "3ecd7d09d9b475dd0a3bb2737913c539693aede8236df4e5cc8d70bbab397aa8"
   :action-order standard-order})

(defn- site [reference]
  (select-keys reference [:click-id :run-id :slot]))

(defn- lift-to-site [packet binding]
  (-> (merge packet binding)
      (update-in [:trial :receipts] #(mapv (fn [r] (merge r binding)) %))))

(defn- offer [order index]
  {:action-order order :action-index index})

(defn- expect-refusal [reason bytes offered expected]
  (let [result (validate bytes offered expected)]
    (is (= :refused (:status result)))
    (is (= reason (:reason result)))))

(deftest checks-both-arms-under-both-independently-declared-orders
  (doseq [[packet binding tag standard-index] [[attempt-packet attempt-reference :attempt-fill 0]
                                               [return-packet return-reference :return-to-operator 1]]
          [order index] [[standard-order standard-index] [swapped-order (- 1 standard-index)]]]
    (let [bytes (wire packet)
          expected (assoc binding :action-order order)]
      (testing (str tag " under independently declared " order)
        (is (= :ok (:status (record/decode-held-click bytes expected))))
        (is (= {:status :ok :action-index index :action-tag tag :site (site binding)}
               (validate bytes (offer order index) expected)))
        (expect-refusal :wrong-action-index bytes (offer order (- 1 index)) expected)))))

(deftest binding-refuses-a-same-site-byte-replacement-and-map-lookalikes
  (let [bytes (wire attempt-packet)
        offered (offer standard-order 0)
        other-bytes (wire (lift-to-site return-packet (site attempt-reference)))
        decoded (:value (record/decode-held-click bytes attempt-reference))]
    (testing "the replacement is a real return capture at the same site under its own digest"
      (let [other-ref (assoc attempt-reference :source-sha256 (sha256 other-bytes))]
        (is (= :ok (:status (record/decode-held-click other-bytes other-ref))))
        (is (= :return-to-operator
               (:action-tag (validate other-bytes (offer standard-order 1) other-ref))))))
    (testing "neither alternative bytes nor a digest sent with the offer can move fixed authority"
      (doseq [replacement [(str bytes " ") other-bytes
                           (wire (assoc-in attempt-packet [:enactment :enacted :residual-id] "other"))]]
        (let [result (record/decode-held-click replacement attempt-reference)]
          (is (= [:foreign-source :source-digest] [(:reason result) (get-in result [:detail :problem])]))
          (is (= result (validate replacement (assoc offered :source-sha256 (sha256 replacement))
                                  attempt-reference))))))
    (testing "even a legitimately decoded record cannot stand in for the held bytes"
      (doseq [lookalike [decoded {:status :ok :value decoded}
                         (assoc (select-keys decoded [:selected-action :enacted-action :enactment])
                                :source-sha256 (:source-sha256 attempt-reference))
                         (assoc-in decoded [:enacted-action :residual-id] "other")
                         (sorted-map 1 :not-bytes) nil]]
        (expect-refusal :missing-source lookalike offered attempt-reference)))))

(deftest independent-order-cannot-be-substituted
  (doseq [[packet expected right-index] [[attempt-packet attempt-reference 0]
                                         [return-packet return-reference 1]]]
    (let [bytes (wire packet)]
      (testing "order-only and coherent index-plus-order changes fail under unchanged authority"
        (doseq [offered [(offer swapped-order right-index)
                         (offer swapped-order (- 1 right-index))
                         (offer swapped-order nil)]]
          (expect-refusal :foreign-action-order bytes offered expected)))
      (testing "a malformed or absent order on either side is never inferred"
        (doseq [bad-order [nil [:attempt :attempt] [:attempt :unknown-action]
                           [:attempt] [:attempt :return-to-operator :extra]
                           '(:attempt :return-to-operator)]]
          (expect-refusal :unsupported-action-order bytes (offer bad-order right-index) expected)
          (expect-refusal :unsupported-expected-action-order bytes (offer standard-order right-index)
                          (assoc expected :action-order bad-order)))))))

(deftest preserves-the-decoder-refusal-without-falling-through
  (let [bytes (wire attempt-packet)]
    (doseq [[offer expected reason] [[(offer standard-order 0) (assoc attempt-reference :click-id "different") :foreign-source]
                                     [(offer standard-order 0) (assoc attempt-reference :run-id "different") :foreign-source]
                                     [(offer standard-order 0) (assoc attempt-reference :slot 6) :foreign-slot]
                                     [(offer standard-order 0) (dissoc attempt-reference :slot) :missing-slot]
                                     [(offer standard-order 0) (assoc attempt-reference :slot 5M) :missing-slot]
                                     [(offer standard-order 0) (assoc attempt-reference :click-id " ") :missing-source]
                                     [(offer standard-order 0) (assoc attempt-reference :run-id "\t") :missing-source]
                                     [(offer standard-order 0) (dissoc attempt-reference :source-sha256) :missing-source]
                                     [(offer swapped-order 1) (assoc attempt-reference :slot 6) :foreign-slot]]]
      (let [result (record/decode-held-click bytes expected)]
        (is (= reason (:reason result)))
        (is (= result (validate bytes offer expected)))))
    (testing "a matching digest is still not a decoded lifecycle boundary by itself"
      (doseq [[invalid reason] [[(assoc-in attempt-packet [:enactment :enacted :residual-id] "other") :absent-lifecycle-evidence]
                                [(assoc attempt-packet :schema :other) :unknown-schema]
                                [(dissoc attempt-packet :schema) :absent-lifecycle-evidence]]]
        (let [bad-bytes (wire invalid)
              expected (assoc attempt-reference :source-sha256 (sha256 bad-bytes))
              result (record/decode-held-click bad-bytes expected)]
          (is (= reason (:reason result)))
          (is (= result (validate bad-bytes (offer standard-order 0) expected))))))))

(deftest malformed-held-ground-is-a-typed-reader-refusal
  (is (= "c996e4547c7e690076f56f1a159df7eb931f30c53a9ef189459fe0676e5a385f"
         (sha256 malformed-held-bytes)))
  (is (= {:click-id "prepared/click-return" :run-id "prepared/run-return" :slot 4}
         (site malformed-held-reference)))
  (is (= {:status :refused
          :reason :malformed-held-click
          :detail {:problem :decoder-exception}}
         (validate malformed-held-bytes (offer standard-order 1) malformed-held-reference))))

(deftest exact-integer-indices-and-slots-and-nonblank-id-domain
  (let [bytes (wire attempt-packet)]
    (doseq [index [nil "0" 0M 0.0 false -1 2 9223372036854775808N]]
      (expect-refusal :missing-action-index bytes (offer standard-order index) attempt-reference))
    (let [result (validate bytes (offer standard-order 0N) (assoc attempt-reference :slot 5N))]
      (is (= :ok (:status result)))
      (is (instance? clojure.lang.BigInt (:action-index result)))))
  (let [binding {:click-id " prepared/click-attempt " :run-id "prepared/run-attempt\t"
                 :slot 9223372036854775808N}
        bytes (wire (lift-to-site attempt-packet binding))
        expected (assoc binding :source-sha256 "07204727260c7f74be18a8aee143cd7ffc30fbd75ceb071155ca92192dfe350d"
                        :action-order standard-order)]
    (is (= :ok (:status (record/decode-held-click bytes expected))))
    (is (= {:status :ok :site binding :action-index 0 :action-tag :attempt-fill}
           (validate bytes (offer standard-order 0) expected)))
    (expect-refusal :foreign-source bytes (offer standard-order 0)
                    (assoc expected :click-id "prepared/click-attempt"))))

(deftest malformed-map-shapes-return-typed-refusals
  (let [bytes (wire attempt-packet)
        offered (offer standard-order 0)]
    (doseq [malformed [nil (sorted-map 1 :x) (sorted-map "malformed" 0)
                       '(:action-order [:attempt :return-to-operator] :action-index 0)
                       [[:action-order standard-order] [:action-index 0]]]]
      (expect-refusal :malformed-action-offer bytes malformed attempt-reference)
      (expect-refusal :malformed-expected-binding bytes offered malformed))
    (testing "valid keyword maps need not be hash maps"
      (is (= :ok (:status (validate bytes (into (sorted-map) offered)
                                     (into (sorted-map) attempt-reference))))))))
