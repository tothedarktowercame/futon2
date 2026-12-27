(ns futon2.aif.wm.lifecycle-click-record-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]])
  (:import [java.nio.charset StandardCharsets]
           [java.security MessageDigest]
           [java.util HexFormat]))

(defn- decode [bytes expected]
  ;; The red test commit must run assertions before the implementation exists.
  (if (io/resource "futon2/aif/wm/lifecycle_click_record.clj")
    ((requiring-resolve 'futon2.aif.wm.lifecycle-click-record/decode-held-click) bytes expected)
    {:status :decoder-not-implemented}))

(defn- sha256 [^String bytes]
  (.formatHex (HexFormat/of)
              (.digest (MessageDigest/getInstance "SHA-256")
                       (.getBytes bytes StandardCharsets/UTF_8))))

(defn- wire [packet] (pr-str packet))

(def ^:private reading
  {:id "prepared/reading-verify"
   :sha256 "1111111111111111111111111111111111111111111111111111111111111111"})

(defn- prepared [id run slot residual action received outcome after-fuel artifact]
  (let [before {:phase :verify :reading reading :residuals [residual] :fuel 40}
        key {:click-id id :run-id run :slot slot}]
    (array-map
     :schema :wm.lifecycle/held-click-v1
     :click-id id :run-id run :slot slot
     :source {:reading-id (:id reading) :reading-sha256 (:sha256 reading)}
     :reading reading :before before :after (assoc before :fuel after-fuel)
     :selected-action action :enacted-action action
     :enactment {:selected action :enacted action :grounded-commit "prepared/rev-7"
                 :artifact-revision artifact}
     :received received :outcome outcome
     :step-token-cost (if artifact 3 2)
     :trial {:horizon 1 :stop 1
             :receipts [(assoc key :step 0 :tag :nothing)
                        (assoc key :step 1 :tag :said :cell [(:value received) (:cost received)])]})))

(def ^:private return-packet
  (let [residual {:id "prepared/reserved" :resolver :operator}
        request {:question "Does the held witness cover the reserved claim?"
                 :reading-sha256 (:sha256 reading)
                 :cited-spans [[0 8] [12 25]]
                 :ground {:tag :operator-reserved}}
        action {:tag :return-to-operator :residual-id (:id residual) :request request}]
    (prepared "prepared/click-return" "prepared/run-return" 4 residual action
              {:tag :nothing :cost :low}
              {:tag :operator-return :residual-id (:id residual) :request request}
              40 nil)))

(def ^:private attempt-packet
  (let [residual {:id "prepared/local" :resolver :local}
        action {:tag :attempt-fill :residual-id (:id residual)}]
    (prepared "prepared/click-attempt" "prepared/run-attempt" 5 residual action
              {:tag :observed :residual-id "prepared/local" :value :passing-witness :cost :medium
               :artifact-revision "prepared/rev-7" :author "prepared/author" :judge "prepared/judge"
               :instrument {:modality "replay" :revision "prepared/instrument-r1"
                            :code-hash "2222222222222222222222222222222222222222222222222222222222222222"
                            :reliability 3/4}
               :evidence {:tag :independent-replay :receipt "prepared/replay-7"}}
              {:tag :residual-observed :residual-id "prepared/local"}
              37 "prepared/rev-7")))

(def ^:private return-expected
  {:click-id "prepared/click-return" :run-id "prepared/run-return" :slot 4
   :source-sha256 "3ecd7d09d9b475dd0a3bb2737913c539693aede8236df4e5cc8d70bbab397aa8"})

(def ^:private attempt-expected
  {:click-id "prepared/click-attempt" :run-id "prepared/run-attempt" :slot 5
   :source-sha256 "712005a013cded1aaa477096fd80e57a3fd80f3e3193ab60bf81282fe65b759a"})

(defn- expect-refusal [reason bytes expected]
  (is (= {:status :refused :reason reason}
         (select-keys (decode bytes expected) [:status :reason]))
      (str "Expected held boundary refusal " reason)))

(defn- expect-rehashed-refusal [reason packet expected]
  (let [bytes (wire packet)]
    (expect-refusal reason bytes (assoc expected :source-sha256 (sha256 bytes)))))

(defn- rehashed-result [packet expected]
  (let [bytes (wire packet)]
    (decode bytes (assoc expected :source-sha256 (sha256 bytes)))))

(defn- expect-rehashed-problem [reason problem packet]
  (let [bytes (wire packet)
        digest (sha256 bytes)]
    (is (= {:status :refused :reason reason
            :detail {:problem problem :source-sha256 digest}}
           (decode bytes (assoc attempt-expected :source-sha256 digest)))
        (str "Expected held boundary problem " problem))))

(deftest prepared-reserved-return-and-observed-attempt
  (testing "independent exact byte pins"
    (is (= (:source-sha256 return-expected) (sha256 (wire return-packet))))
    (is (= (:source-sha256 attempt-expected) (sha256 (wire attempt-packet)))))
  (testing "the reserved VERIFY return ends with a real none/cost cell and no answer"
    (let [{:keys [status schema value]} (decode (wire return-packet) return-expected)]
      (is (= [:ok :wm.lifecycle/held-click-v1] [status schema]))
      (is (= return-expected (select-keys value [:click-id :run-id :source-sha256 :slot])))
      (is (= {:reading-id "prepared/reading-verify"
              :reading-sha256 "1111111111111111111111111111111111111111111111111111111111111111"}
             (:source value)))
      (is (= [:verify :verify 40 40 :operator-return :nothing :return-to-operator :return-to-operator
              "prepared/reserved" :operator-reserved]
             [(get-in value [:before :phase]) (get-in value [:after :phase])
              (get-in value [:before :fuel]) (get-in value [:after :fuel])
              (get-in value [:outcome :tag]) (get-in value [:received :tag])
              (get-in value [:selected-action :tag]) (get-in value [:enacted-action :tag])
              (get-in value [:selected-action :residual-id])
              (get-in value [:outcome :request :ground :tag])]))
      (is (= [1 1 [:nothing :said] [nil :low] [0 1] [4 4]]
             [(get-in value [:trial :horizon]) (get-in value [:trial :stop])
              (mapv :tag (get-in value [:trial :receipts])) (get-in value [:trial :receipts 1 :cell])
              (mapv :step (get-in value [:trial :receipts]))
              (mapv :slot (get-in value [:trial :receipts]))]))
      (is (not (contains? (get-in value [:trial :receipts 0]) :cell)))
      (is (not (contains? (:outcome value) :answer)))))
  (testing "the observed attempt binds the retained observation and its provenance"
    (let [{:keys [status schema value]} (decode (wire attempt-packet) attempt-expected)]
      (is (= [:ok :wm.lifecycle/held-click-v1] [status schema]))
      (is (= attempt-expected (select-keys value [:click-id :run-id :source-sha256 :slot])))
      (is (= [:residual-observed :observed :attempt-fill :attempt-fill "prepared/local"
              "prepared/rev-7" "prepared/rev-7" "prepared/judge" :independent-replay "prepared/replay-7"]
             [(get-in value [:outcome :tag]) (get-in value [:received :tag])
              (get-in value [:selected-action :tag]) (get-in value [:enacted-action :tag])
              (get-in value [:enacted-action :residual-id])
              (get-in value [:enactment :grounded-commit]) (get-in value [:received :artifact-revision])
              (get-in value [:received :judge]) (get-in value [:received :evidence :tag])
              (get-in value [:received :evidence :receipt])]))
      (is (= [1 [:nothing :said] [:passing-witness :medium] [5 5]
              ["prepared/click-attempt" "prepared/click-attempt"]]
             [(get-in value [:trial :stop]) (mapv :tag (get-in value [:trial :receipts]))
              (get-in value [:trial :receipts 1 :cell]) (mapv :slot (get-in value [:trial :receipts]))
              (mapv :click-id (get-in value [:trial :receipts]))])))))

(deftest refuses-missing-source
  (let [bytes (wire (dissoc attempt-packet :source))
        expected (assoc attempt-expected :source-sha256 "ce9447950aefb9d02f18774c25f04705349ede0e716c27ad6ffd15cefce668a7")]
    (is (= (:source-sha256 expected) (sha256 bytes)))
    (expect-refusal :missing-source bytes expected)))

(deftest refuses-foreign-source
  (testing "a valid digest of different bytes is not the caller's digest"
    (expect-refusal :foreign-source (wire attempt-packet)
                    (assoc attempt-expected :source-sha256 (:source-sha256 return-expected))))
  (testing "a recomputed outer digest doesn't fix a foreign reading attachment"
    (expect-rehashed-refusal :foreign-source (assoc-in attempt-packet [:source :reading-id] "prepared/foreign")
                             attempt-expected)))

(deftest refuses-missing-slot
  (expect-rehashed-refusal :missing-slot (update-in attempt-packet [:trial :receipts] pop) attempt-expected))

(deftest refuses-foreign-slot
  (testing "transplant the receipt of an otherwise valid click with the same actual cell"
    (let [receipt (assoc (get-in attempt-packet [:trial :receipts 1])
                         :click-id "prepared/other-click" :run-id "prepared/other-run" :slot 6)]
      (expect-rehashed-refusal :foreign-slot (assoc-in attempt-packet [:trial :receipts 1] receipt)
                               attempt-expected)))
  (testing "the caller's slot is independent of the envelope's own matching identities"
    (expect-refusal :foreign-slot (wire attempt-packet) (assoc attempt-expected :slot 6))))

(deftest refuses-step-zero-observation
  (let [receipt (assoc (get-in attempt-packet [:trial :receipts 0]) :tag :said :cell [:passing-witness :medium])]
    (expect-rehashed-refusal :step-zero-observation (assoc-in attempt-packet [:trial :receipts 0] receipt)
                             attempt-expected)))

(deftest refuses-local-attempt-of-operator-reserved-residual
  (expect-rehashed-refusal
   :operator-reserved-attempt
   (reduce #(assoc-in %1 [%2 :residuals 0 :resolver] :operator) attempt-packet [:before :after])
   attempt-expected))

(deftest token-exhaustion-is-not-a-lifecycle-outcome
  (let [result (rehashed-result
                (assoc return-packet :outcome {:tag :fuel-exhausted-on-tokens})
                return-expected)]
    (is (= [:refused :absent-lifecycle-evidence :boundary-identities-or-state]
           [(:status result) (:reason result) (get-in result [:detail :problem])]))
    (is (not= :exhausted-no-trial (:reason result))
        "removed token exhaustion has no dedicated lifecycle refusal")))

(deftest historical-token-exhaustion-is-not-a-lifecycle-outcome
  (let [result (rehashed-result
                (assoc return-packet :outcome {:tag :fuel-exhausted})
                return-expected)]
    (is (= [:refused :absent-lifecycle-evidence :boundary-identities-or-state]
           [(:status result) (:reason result) (get-in result [:detail :problem])]))
    (is (not= :exhausted-no-trial (:reason result))
        "the historical tag must not recover its removed token refusal")))

(deftest refuses-unknown-schema
  (expect-rehashed-refusal :unknown-schema (assoc attempt-packet :schema :wm.lifecycle/held-click-v2)
                           attempt-expected))

(deftest token-balance-is-not-a-lifecycle-condition
  (testing "an otherwise valid observation does not debit a token balance"
    (is (= :ok (:status (rehashed-result (assoc-in attempt-packet [:after :fuel] 38)
                                         attempt-expected)))))
  (testing "the removed balance may be absent from both states"
    (doseq [[packet expected] [[attempt-packet attempt-expected]
                               [return-packet return-expected]]]
      (is (= :ok (:status (rehashed-result (-> packet
                                               (update :before dissoc :fuel)
                                               (update :after dissoc :fuel))
                                            expected))))))
  (testing "an operator return does not preserve a retired token balance"
    (is (= :ok (:status (rehashed-result (assoc-in return-packet [:after :fuel] 39)
                                         return-expected))))))

(deftest refuses-illegal-phase-move
  (expect-rehashed-problem :absent-lifecycle-evidence :boundary-identities-or-state
                           (-> attempt-packet
                               (assoc-in [:before :phase] :identify)
                               (assoc-in [:after :phase] :verify))))

(deftest refuses-noninformative-instrument
  (doseq [reliability [1/2 1/4]]
    (testing (str "reliability " reliability)
      (expect-rehashed-problem :absent-lifecycle-evidence :observed-attempt
                               (assoc-in attempt-packet [:received :instrument :reliability]
                                         reliability)))))

(deftest refuses-foreign-before-reading
  (expect-rehashed-problem :foreign-source :reading-or-run-binding
                           (assoc-in attempt-packet [:before :reading :id] "prepared/foreign-reading")))

(deftest refuses-receipt-after-one-step-stop
  (let [extra (assoc (get-in attempt-packet [:trial :receipts 1]) :step 2)]
    (expect-rehashed-problem :foreign-slot :retained-receipts
                             (update-in attempt-packet [:trial :receipts] conj extra))))

(deftest refuses-inconsistent-lifecycle-evidence
  (testing "prepared malformed v1 forms only; the actual legacy export is an offline control"
    (doseq [packet [(assoc-in attempt-packet [:received :judge] "prepared/author")
                    (assoc-in attempt-packet [:enactment :artifact-revision] "prepared/foreign-revision")
                    (assoc-in return-packet [:outcome :answer] {:value :passing-witness})
                    (assoc-in attempt-packet [:trial :receipts 1 :cell] [:recorded-mismatch :medium])]]
      (expect-rehashed-refusal :absent-lifecycle-evidence packet
                               (if (= (:click-id packet) (:click-id return-expected))
                                 return-expected attempt-expected))))
  (testing "the first valid EDN form cannot hide trailing forms"
    (let [bytes (str (wire attempt-packet) "\n{}")]
      (expect-refusal :absent-lifecycle-evidence bytes
                      (assoc attempt-expected :source-sha256 (sha256 bytes))))))

(defn- check-binding [reason problem result]
  (is (= [:refused reason problem]
         [(:status result) (:reason result) (get-in result [:detail :problem])])))

(deftest caller-and-reading-bindings-refuse-at-the-right-boundary
  (doseq [path [[:source :reading-id] [:source :reading-sha256] [:reading :id]
                [:reading :sha256] [:before :reading :id] [:before :reading :sha256]
                [:click-id] [:run-id]]]
    (testing (str "malformed envelope binding " path)
      (check-binding :missing-source :reading-or-run-binding
                     (rehashed-result (assoc-in attempt-packet path "") attempt-expected))))
  (doseq [k [:click-id :run-id]]
    (testing (str "malformed vs. foreign caller " k)
      (check-binding :missing-source :reading-or-run-binding
                     (rehashed-result attempt-packet (assoc attempt-expected k "")))
      (check-binding :foreign-source :reading-or-run-binding
                     (rehashed-result attempt-packet (assoc attempt-expected k "prepared/alien")))))
  (check-binding :foreign-source :reading-or-run-binding
                 (rehashed-result (assoc-in attempt-packet [:source :reading-sha256]
                                            (apply str (repeat 64 \f)))
                                  attempt-expected))
  (check-binding :missing-slot :click-slot-binding
                 (rehashed-result (assoc attempt-packet :slot -1) attempt-expected))
  (check-binding :missing-slot :click-slot-binding
                 (rehashed-result attempt-packet (assoc attempt-expected :slot -1))))

(deftest byte-and-envelope-refusals-are-distinct
  (let [bad-utf8 (str (wire attempt-packet) " ;" (char 0xD800))]
    (testing "encoder replacement must not turn a non-UTF-8 string into valid source bytes"
      (check-binding :missing-source :expected-source-bytes
                     (decode bad-utf8 (assoc attempt-expected :source-sha256 (sha256 bad-utf8))))))
  (testing "caller shape and digest format precede comparing digests"
    (doseq [[bytes expected] [[nil attempt-expected]
                              [(wire attempt-packet) (java.util.HashMap. attempt-expected)]
                              [(wire attempt-packet) (assoc attempt-expected :source-sha256 "bad")]]]
      (check-binding :missing-source :expected-source-bytes (decode bytes expected))))
  (doseq [[bytes problem] [["{" :invalid-edn] ["" :not-one-edn-form]
                           ["(:legacy)" :no-typed-envelope]
                           [(wire (dissoc attempt-packet :schema)) :no-typed-envelope]]]
    (testing (name problem)
      (check-binding :absent-lifecycle-evidence problem
                     (decode bytes (assoc attempt-expected :source-sha256 (sha256 bytes)))))))

(deftest initial-and-final-receipt-constraints-are-independent
  (doseq [[path value reason problem]
          [[[:trial :receipts] (apply list (get-in attempt-packet [:trial :receipts]))
            :missing-slot :retained-receipts]
           [[:trial :receipts 0] nil :missing-slot :retained-receipts]
           [[:trial :receipts 0 :click-id] "prepared/alien" :foreign-slot :retained-receipts]
           [[:trial :receipts 1 :step] 2 :foreign-slot :retained-receipts]
           [[:trial :receipts 0 :tag] :said :step-zero-observation :initial-receipt]
           [[:trial :receipts 0 :cell] nil :step-zero-observation :initial-receipt]
           [[:trial :receipts 0 :value] nil :step-zero-observation :initial-receipt]
           [[:trial :horizon] 2 :absent-lifecycle-evidence :one-step-receipt-contract]
           [[:trial :stop] 0 :absent-lifecycle-evidence :one-step-receipt-contract]
           [[:trial :receipts 0 :tag] :unknown :absent-lifecycle-evidence :one-step-receipt-contract]
           [[:trial :receipts 1 :tag] :nothing :absent-lifecycle-evidence :one-step-receipt-contract]
           [[:trial :receipts 1 :cell] '(:passing-witness :medium)
            :absent-lifecycle-evidence :one-step-receipt-contract]]]
    (testing (str path " = " (pr-str value))
      (check-binding reason problem (rehashed-result (assoc-in attempt-packet path value) attempt-expected)))))

(deftest observed-attempt-requires-typed-observation-and-positive-measured-cost
  (doseq [[path value]
          [[[:received :tag] :nothing]
           [[:received :residual-id] "prepared/alien"]
           [[:received :value] :unrecognized]
           [[:received :author] ""]
           [[:received :judge] ""]
           [[:received :evidence :tag] :author-assertion]
           [[:received :evidence :receipt] ""]
           [[:received :instrument :modality] ""]
           [[:received :instrument :revision] ""]
           [[:received :instrument :code-hash] "not-a-digest"]
           [[:received :instrument :reliability] 0.75]
           [[:received :instrument :reliability] 5/4]
           [[:outcome :tag] :unrecognized]]]
    (testing (str path " = " (pr-str value))
      (let [packet (assoc-in attempt-packet path value)
            ;; Keep the retained observation consistent when changing its value.
            packet (assoc-in packet [:trial :receipts 1 :cell] [(get-in packet [:received :value]) :medium])]
        (check-binding :absent-lifecycle-evidence :observed-attempt (rehashed-result packet attempt-expected)))))
  (check-binding :absent-lifecycle-evidence :observed-attempt
                 (rehashed-result (-> attempt-packet (assoc :step-token-cost 0) (assoc-in [:after :fuel] 40))
                                  attempt-expected)))

(defn- with-action [packet action]
  (-> packet (assoc :selected-action action :enacted-action action)
      (assoc-in [:enactment :selected] action) (assoc-in [:enactment :enacted] action)))

(deftest boundary-inventory-identity-and-measured-cost-are-checked
  (let [residual (first (get-in attempt-packet [:before :residuals]))]
    (doseq [[label packet]
            [["unknown phase cannot stay itself" (-> attempt-packet (assoc-in [:before :phase] :unknown)
                                                     (assoc-in [:after :phase] :unknown))]
             ["different enacted action" (assoc-in attempt-packet [:enacted-action :tag] :return-to-operator)]
             ["blank common revision" (-> attempt-packet (assoc-in [:received :artifact-revision] "")
                                           (assoc-in [:enactment :artifact-revision] "")
                                           (assoc-in [:enactment :grounded-commit] ""))]
             ["duplicate residual" (update-in attempt-packet [:before :residuals] conj residual)]
             ["malformed residual" (update-in attempt-packet [:before :residuals] conj :not-a-residual)]
             ["unnamed residual" (update-in attempt-packet [:before :residuals] conj (assoc residual :id ""))]
             ["invalid resolver" (assoc-in attempt-packet [:before :residuals 0 :resolver] :unknown)]
             ["nonvector residual inventory" (assoc-in attempt-packet [:after :residuals] (list residual))]
             ["missing selected residual" (-> attempt-packet (assoc-in [:before :residuals] [])
                                               (update :received dissoc :residual-id))]
             ["invalid token estimate" (assoc return-packet :step-token-cost -1)]
             ["invalid cost" (-> attempt-packet (assoc-in [:received :cost] :unknown)
                                  (assoc-in [:trial :receipts 1 :cell 1] :unknown))]
             ["outcome of a different residual" (assoc-in attempt-packet [:outcome :residual-id] "prepared/alien")]
             ["malformed received" (-> return-packet (assoc :received :not-a-map)
                                       (assoc-in [:trial :receipts 1 :cell] [nil nil]))]]]
      (testing label
        (check-binding :absent-lifecycle-evidence :boundary-identities-or-state
                       (rehashed-result packet (if (= (:click-id packet) (:click-id return-packet))
                                                 return-expected attempt-expected))))))
  (doseq [[packet expected] [[return-packet return-expected] [attempt-packet attempt-expected]]]
    (check-binding :absent-lifecycle-evidence :unsupported-lifecycle-action
                   (rehashed-result (with-action packet (assoc (:selected-action packet) :tag :unrecognized))
                                    expected))))

(defn- with-return-request [packet request]
  (-> packet (with-action (assoc (:selected-action packet) :request request))
      (assoc-in [:outcome :request] request)))

(deftest operator-return-does-not-enact-or-observe-an-artifact
  (doseq [[path value]
          [[[:enactment :artifact-revision] "prepared/rev-7"]
           [[:outcome :tag] :residual-observed]
           [[:outcome :request :question] "Changed after selecting the action?"]
           [[:received :tag] :observed]
           [[:after :phase] :derive]
           [[:after :residuals] []]]]
    (testing (str path)
      (check-binding :absent-lifecycle-evidence :operator-return
                     (rehashed-result (assoc-in return-packet path value) return-expected)))))

(deftest operator-return-ground-and-citations-are-checked-with-matching-requests
  (let [request (get-in return-packet [:outcome :request])
        id (get-in return-packet [:outcome :residual-id])
        considered [{:residual-id id :action "Run the held replay" :insufficient-reason "No receipt"}]
        local-packet (reduce #(assoc-in %1 [%2 :residuals 0 :resolver] :local) return-packet [:before :after])
        local-request (assoc request :ground {:tag :local-steps-insufficient :considered considered})]
    (testing "a structurally valid local-insufficiency return makes no EFE claim"
      (is (= :ok (:status (rehashed-result (with-return-request local-packet local-request) return-expected)))))
    (testing "reserved ground cannot stand in for local insufficiency"
      (check-binding :absent-lifecycle-evidence :operator-return (rehashed-result local-packet return-expected)))
    (testing "an untyped request cannot carry a return ground"
      (check-binding :absent-lifecycle-evidence :operator-return
                     (rehashed-result (with-return-request return-packet :not-a-request) return-expected)))
    (doseq [[path value]
            [[[:answer] nil]
             [[:question] ""]
             [[:reading-sha256] (apply str (repeat 64 \f))]
             [[:cited-spans] '([0 8] [12 25])]
             [[:cited-spans] []]
             [[:cited-spans 0] '(0 8)]
             [[:cited-spans 0] [0 4 8]]
             [[:cited-spans 0] [-1 8]]
             [[:cited-spans 0] [8 8]]
             [[:ground :tag] :unrecognized]]]
      (testing (str path " = " (pr-str value))
        (check-binding :absent-lifecycle-evidence :operator-return
                       (rehashed-result (with-return-request return-packet (assoc-in request path value))
                                        return-expected))))
    (doseq [[path value] [[[:ground :considered] (apply list considered)]
                          [[:ground :considered] []]
                          [[:ground :considered 0 :residual-id] "prepared/alien"]
                          [[:ground :considered 0 :action] ""]
                          [[:ground :considered 0 :insufficient-reason] ""]]]
      (testing (str path " = " (pr-str value))
        (check-binding :absent-lifecycle-evidence :operator-return
                       (rehashed-result (with-return-request local-packet (assoc-in local-request path value))
                                        return-expected))))
    (testing "a different reserved residual is not a match"
      (let [packet (-> return-packet
                       (assoc-in [:before :residuals 0 :id] "prepared/other")
                       (assoc-in [:after :residuals 0 :id] "prepared/other"))]
        (check-binding :absent-lifecycle-evidence :boundary-identities-or-state
                       (rehashed-result packet return-expected))))))
