(ns futon2.aif.wm.lifecycle-answer-ledger-test
  "BUILD-5 offline tests: fold typed answers exactly once in retained history."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]])
  (:import [java.nio.charset StandardCharsets]
           [java.security MessageDigest]
           [java.util HexFormat]))

(defn- fold-answer-ledger [runs]
  ;; Red-stage seam: assertions must run before the implementation exists.
  (if (io/resource "futon2/aif/wm/lifecycle_answer_ledger.clj")
    ((requiring-resolve 'futon2.aif.wm.lifecycle-answer-ledger/fold-answer-ledger) runs)
    {:status :implementation-missing}))

(defn- decode-held-click [bytes expected]
  ((requiring-resolve 'futon2.aif.wm.lifecycle-click-record/decode-held-click) bytes expected))

(defn- sha256 [^String bytes]
  (.formatHex (HexFormat/of)
              (.digest (MessageDigest/getInstance "SHA-256")
                       (.getBytes bytes StandardCharsets/UTF_8))))

(defn- wire [packet] (pr-str packet))

(def ^:private reading
  {:id "build5/reading-verify"
   :sha256 "1111111111111111111111111111111111111111111111111111111111111111"})

(def ^:private code-hash
  "2222222222222222222222222222222222222222222222222222222222222222")

(defn- packet [id run-id slot residual action received outcome after-fuel artifact]
  (let [before {:phase :verify :reading reading :residuals [residual] :fuel 40}
        key {:click-id id :run-id run-id :slot slot}]
    (array-map
     :schema :wm.lifecycle/held-click-v1
     :click-id id :run-id run-id :slot slot
     :source {:reading-id (:id reading) :reading-sha256 (:sha256 reading)}
     :reading reading :before before :after (assoc before :fuel after-fuel)
     :selected-action action :enacted-action action
     :enactment {:selected action :enacted action :grounded-commit "build5/rev-1"
                 :artifact-revision artifact}
     :received received :outcome outcome
     :step-token-cost (if artifact 3 2)
     :trial {:horizon 1 :stop 1
             :receipts [(assoc key :step 0 :tag :nothing)
                        (assoc key :step 1 :tag :said
                               :cell [(:value received) (:cost received)])]})))

(defn- return-packet [id run-id slot residual-id]
  (let [residual {:id residual-id :resolver :operator}
        request {:question (str "Outside value for " residual-id "?")
                 :reading-sha256 (:sha256 reading)
                 :cited-spans [[0 8] [12 25]]
                 :ground {:tag :operator-reserved}}
        action {:tag :return-to-operator :residual-id residual-id :request request}]
    (packet id run-id slot residual action
            {:tag :nothing :cost :low}
            {:tag :operator-return :residual-id residual-id :request request}
            40 nil)))

(defn- local-return-packet [id run-id slot residual-id]
  (let [residual {:id residual-id :resolver :local}
        request {:question (str "Outside value for " residual-id "?")
                 :reading-sha256 (:sha256 reading)
                 :cited-spans [[0 8]]
                 :ground {:tag :local-steps-insufficient
                          :considered [{:residual-id residual-id
                                        :action "build5/try-1"
                                        :insufficient-reason "build5/why-1"}]}}
        action {:tag :return-to-operator :residual-id residual-id :request request}]
    (packet id run-id slot residual action
            {:tag :nothing :cost :low}
            {:tag :operator-return :residual-id residual-id :request request}
            40 nil)))

(defn- attempt-packet [id run-id slot residual-id outcome-tag]
  (let [residual {:id residual-id :resolver :local}
        action {:tag :attempt-fill :residual-id residual-id}]
    (packet id run-id slot residual action
            {:tag :observed :residual-id residual-id :value :passing-witness :cost :medium
             :artifact-revision "build5/rev-1" :author "build5/author" :judge "build5/judge"
             :instrument {:modality "replay" :revision "build5/instrument-r1"
                          :code-hash code-hash :reliability 3/4}
             :evidence {:tag :independent-replay :receipt "build5/replay-1"}}
            {:tag outcome-tag :residual-id residual-id}
            37 "build5/rev-1")))

(defn- decoded [packet id run-id slot]
  (let [bytes (wire packet)
        expected {:click-id id :run-id run-id :slot slot
                  :source-sha256 (sha256 bytes)}
        {:keys [status value]} (decode-held-click bytes expected)]
    (when-not (= :ok status)
      (throw (ex-info "prepared fixture must decode" {:status status})))
    value))

;; --- Fixture: declared reply numbering (literal expected vectors) ---

(def ^:private resid-a "build5/residual-a")
(def ^:private resid-b "build5/residual-b")
(def ^:private point-a [:outside/a 0])
(def ^:private point-b [:outside/b 1])
(def ^:private k0 [0 0 resid-a])
(def ^:private k1 [0 1 resid-a])
(def ^:private k2 [1 1 resid-b])

(defn- fixture-runs []
  [{:run-index 0 :stop 1 :incoming-pending #{}
    :slots [{:slot 0 :point point-a
             :decoded (decoded (return-packet "build5/click-r0s0" "build5/run-0" 0 resid-a)
                               "build5/click-r0s0" "build5/run-0" 0)}
            {:slot 1 :point point-a
             :decoded (decoded (return-packet "build5/click-r0s1" "build5/run-0" 1 resid-a)
                               "build5/click-r0s1" "build5/run-0" 1)}]}
   {:run-index 1 :stop 1 :incoming-pending #{k0 k1}
    :slots [{:slot 0 :answer {:key k0 :point point-a}
             :decoded (decoded (attempt-packet "build5/click-r1s0" "build5/run-1" 0 resid-b
                                               :residual-observed)
                               "build5/click-r1s0" "build5/run-1" 0)}
            {:slot 1 :point point-b
             :decoded (decoded (local-return-packet "build5/click-r1s1" "build5/run-1" 1 resid-b)
                               "build5/click-r1s1" "build5/run-1" 1)}]}
   {:run-index 2 :stop 1 :incoming-pending #{k1 k2}
    :slots [{:slot 0 :answer {:key k1 :point point-a}
             :decoded (decoded (attempt-packet "build5/click-r2s0" "build5/run-2" 0 resid-b
                                               :residual-observed)
                               "build5/click-r2s0" "build5/run-2" 0)}
            {:slot 1 :answer {:key k2 :point point-b} :decoded nil}]}])

(defn- expect-refusal [reason runs expected-loc]
  (let [result (fold-answer-ledger runs)]
    (is (= (assoc expected-loc :status :refused :reason reason)
           (select-keys result [:status :reason :run :slot]))
        (str "expected refusal " reason))))

(deftest folds-three-run-history-to-empty-ledger
  (testing "the two answers about residual a carry equal payload at distinct keys"
    (is (not= k0 k1))
    (is (= [resid-a resid-a] [(nth k0 2) (nth k1 2)]))
    (is (= [0 1] [(nth k0 1) (nth k1 1)])))
  (let [result (fold-answer-ledger (fixture-runs))]
    (is (= :ok (:status result)))
    (is (= 3 (count (:ledger result))))
    (is (= [#{k0 k1} #{k1 k2} #{}] (mapv :pending (:ledger result)))
        "after answering k0 exactly k1 survives; final is empty")
    (is (= [#{} #{k0} #{k0 k1 k2}] (mapv :consumed (:ledger result))))))

(deftest refuses-wrong-request
  (testing "a same-residual key never issued, with a correctly numbered reply"
    (expect-refusal :wrong-request
                    (assoc-in (fixture-runs) [1 :slots 0 :answer]
                              {:key [0 9 resid-a] :point point-a})
                    {:run 1 :slot 0}))
  (testing "a residual mismatch against real coordinates exercises residual matching"
    (expect-refusal :wrong-request
                    (assoc-in (fixture-runs) [1 :slots 0 :answer]
                              {:key [0 0 resid-b] :point point-a})
                    {:run 1 :slot 0})))

(deftest refuses-same-residual-reading
  (doseq [outcome-tag [:residual-observed :residual-resolved]]
    (testing (str "answering k2 while reading residual b as " outcome-tag)
      (let [runs (assoc-in (fixture-runs) [2 :slots 1 :decoded]
                           (decoded (attempt-packet "build5/click-r2s1" "build5/run-2" 1
                                                    resid-b outcome-tag)
                                    "build5/click-r2s1" "build5/run-2" 1))]
        (expect-refusal :same-residual-reading runs {:run 2 :slot 1})))))

(deftest refuses-duplicate-answer
  (testing "replay of the consumed k0 with equal payload while k1 is still pending"
    (expect-refusal :duplicate-answer
                    (assoc-in (fixture-runs) [2 :slots 0 :answer] {:key k0 :point point-a})
                    {:run 2 :slot 0}))
  (testing "an answer to the key issued in its own slot is not yet pending"
    (let [runs (assoc-in (fixture-runs) [1 :slots 1 :answer] {:key k2 :point point-b})
          result (fold-answer-ledger runs)]
      (is (= {:status :refused :reason :wrong-request :run 1 :slot 1 :detail :not-yet-pending}
             (select-keys result [:status :reason :run :slot :detail]))))))

(deftest refuses-cleared-on-seam
  (let [runs (-> (fixture-runs)
                 (assoc-in [1 :incoming-pending] #{})
                 (assoc-in [1 :slots 0]
                           {:slot 0
                            :decoded (decoded (attempt-packet "build5/click-r1s0" "build5/run-1"
                                                              0 resid-b :residual-observed)
                                              "build5/click-r1s0" "build5/run-1" 0)}))]
    (expect-refusal :cleared-on-seam runs {:run 1 :slot nil})))

(deftest refuses-off-stop-answer
  (let [run0 {:run-index 0 :stop 0 :incoming-pending #{}
              :slots [{:slot 0 :point point-a
                       :decoded (decoded (return-packet "build5/click-s0" "build5/run-s" 0 resid-a)
                                         "build5/click-s0" "build5/run-s" 0)}
                      {:slot 1 :decoded nil :answer {:key k0 :point point-a}}]}]
    (expect-refusal :off-stop-answer [run0] {:run 0 :slot 1}))
  (testing "a surplus slot past stop carrying no answer"
    (let [run0 {:run-index 0 :stop 0 :incoming-pending #{}
                :slots [{:slot 0 :point point-a
                         :decoded (decoded (return-packet "build5/click-s0" "build5/run-s"
                                                          0 resid-a)
                                           "build5/click-s0" "build5/run-s" 0)}
                        {:slot 1 :decoded nil}]}]
      (expect-refusal :surplus-slot [run0] {:run 0 :slot 1}))))

(deftest refuses-credit-without-answer
  (testing "literal projected credit in an active answer-absent slot"
    (expect-refusal :credit-without-answer
                    (assoc-in (fixture-runs) [1 :slots 1 :credit] 1)
                    {:run 1 :slot 1}))
  (testing "a fabricated projected receipt without an answer"
    (expect-refusal :credit-without-answer
                    (assoc-in (fixture-runs) [1 :slots 1 :receipt] {:point point-b})
                    {:run 1 :slot 1})))

(deftest refuses-wrong-outside-point
  (testing "swap the point to a different numbered cell"
    (expect-refusal :wrong-outside-point
                    (assoc-in (fixture-runs) [1 :slots 0 :answer :point] point-b)
                    {:run 1 :slot 0}))
  (testing "replace the point by a mixture"
    (expect-refusal :wrong-outside-point
                    (assoc-in (fixture-runs) [1 :slots 0 :answer :point] [:mix point-a point-b])
                    {:run 1 :slot 0})))
