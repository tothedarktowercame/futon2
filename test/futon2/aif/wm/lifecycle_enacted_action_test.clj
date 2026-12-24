(ns futon2.aif.wm.lifecycle-enacted-action-test
  "WM-P3b: validate a selected generic step-0 action index against the
  actually selected/enacted lifecycle action of independently bound exact
  held bytes.

  The reference is caller-authoritative: a declared :action-order over the
  two supported slice actions (checked as a bijection), the selected
  :action-index, and the expected :site {:click-id :run-id :slot}. Neither
  a production order nor the held action is inferred from the supplied
  index; the mapping between slice actions and lifecycle tags follows
  DarkTower/WarMachine/LifecycleClickModel.lean selectedSliceAction
  (.attemptFill -> .attempt, .returnToOperator -> .returnToOperator), and
  the held bytes are decoded by the unchanged BUILD-1
  futon2.aif.wm.lifecycle-click-record/decode-held-click."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-click-record :as record])
  (:import [java.nio.charset StandardCharsets]
           [java.security MessageDigest]
           [java.util HexFormat]))

(defn- validate [decoded reference]
  ;; The red test commit must run assertions before the implementation exists.
  (if (io/resource "futon2/aif/wm/lifecycle_enacted_action.clj")
    ((requiring-resolve 'futon2.aif.wm.lifecycle-enacted-action/validate-selected-action)
     decoded reference)
    {:status :not-implemented}))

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

(defn- decode [packet]
  (let [bytes (wire packet)]
    (record/decode-held-click
     bytes {:click-id (:click-id packet) :run-id (:run-id packet)
            :slot (:slot packet) :source-sha256 (sha256 bytes)})))

(defn- site [packet]
  (select-keys packet [:click-id :run-id :slot]))

(def ^:private standard-order [:attempt :return-to-operator])
(def ^:private swapped-order [:return-to-operator :attempt])

(deftest binds-both-arms-under-both-orders
  (testing "attempt arm"
    (let [{:keys [status value]} (decode attempt-packet)]
      (is (= :ok status))
      (let [result (validate value {:action-order standard-order :action-index 0
                                    :site (site attempt-packet)})]
        (is (= :ok (:status result)))
        (is (= [0 :attempt-fill] [(:action-index result) (:action-tag result)]))
        (is (= (site attempt-packet) (:site result))))
      (let [result (validate value {:action-order swapped-order :action-index 1
                                    :site (site attempt-packet)})]
        (is (= :ok (:status result)))
        (is (= [1 :attempt-fill] [(:action-index result) (:action-tag result)])))))
  (testing "return arm"
    (let [{:keys [status value]} (decode return-packet)]
      (is (= :ok status))
      (let [result (validate value {:action-order standard-order :action-index 1
                                    :site (site return-packet)})]
        (is (= :ok (:status result)))
        (is (= [1 :return-to-operator] [(:action-index result) (:action-tag result)])))
      (let [result (validate value {:action-order swapped-order :action-index 0
                                    :site (site return-packet)})]
        (is (= :ok (:status result)))
        (is (= [0 :return-to-operator] [(:action-index result) (:action-tag result)]))))))

(defn- expect-refusal [reason decoded reference]
  (let [result (validate decoded reference)]
    (is (= :refused (:status result)))
    (is (= reason (:reason result)))))

(deftest refuses-wrong-but-valid-index
  (let [{:keys [status value]} (decode attempt-packet)]
    (is (= :ok status))
    (testing "index 1 is a valid index naming the other slice action"
      (expect-refusal :wrong-action-index value
                      {:action-order standard-order :action-index 1
                       :site (site attempt-packet)}))
    (testing "the swapped order does not rescue the same wrong index"
      (expect-refusal :wrong-action-index value
                      {:action-order swapped-order :action-index 0
                       :site (site attempt-packet)}))))

(deftest refuses-missing-or-nonexact-index
  (let [{:keys [status value]} (decode attempt-packet)]
    (is (= :ok status))
    (doseq [[label index] [["absent" nil]
                           ["string" "0"]
                           ["decimal" 0M]
                           ["double" 0.0]
                           ["out-of-range" 2]
                           ["negative" -1]]]
      (testing (str "index " label " gets no silent numeric/default action")
        (expect-refusal :missing-action-index value
                        {:action-order standard-order :action-index index
                         :site (site attempt-packet)})))))

(deftest refuses-unsupported-action-order
  (let [{:keys [status value]} (decode attempt-packet)]
    (is (= :ok status))
    (doseq [order [[:attempt :attempt]
                   [:attempt :unknown-action]
                   [:attempt]
                   [:attempt :return-to-operator :extra]
                   :attempt]]
      (testing (str "order " (pr-str order) " is not a bijection over the two slice actions")
        (expect-refusal :unsupported-action-order value
                        {:action-order order :action-index 0
                         :site (site attempt-packet)})))))

(deftest refuses-foreign-site-and-missing-binding
  (let [{:keys [status value]} (decode attempt-packet)]
    (is (= :ok status))
    (testing "the return click's site is foreign to the attempt bytes"
      (expect-refusal :foreign-site value
                      {:action-order standard-order :action-index 0
                       :site (site return-packet)}))
    (testing "a neighboring slot is foreign"
      (expect-refusal :foreign-site value
                      {:action-order standard-order :action-index 0
                       :site (assoc (site attempt-packet) :slot 6)}))
    (testing "missing or malformed binding"
      (expect-refusal :missing-site value
                      {:action-order standard-order :action-index 0})
      (expect-refusal :missing-site value
                      {:action-order standard-order :action-index 0
                       :site {:click-id "prepared/click-attempt"}}))))

(deftest refuses-incompatible-enacted-evidence
  (let [{:keys [status value]} (decode attempt-packet)]
    (is (= :ok status))
    (testing "enacted action tag differs from the selected tag"
      (expect-refusal :incompatible-enacted-evidence
                      (assoc-in value [:enacted-action :tag] :return-to-operator)
                      {:action-order standard-order :action-index 0
                       :site (site attempt-packet)}))
    (testing "enactment selected no longer matches the boundary action"
      (expect-refusal :incompatible-enacted-evidence
                      (assoc-in value [:enactment :selected :tag] :return-to-operator)
                      {:action-order standard-order :action-index 0
                       :site (site attempt-packet)}))
    (testing "selected action absent"
      (expect-refusal :incompatible-enacted-evidence
                      (dissoc value :selected-action)
                      {:action-order standard-order :action-index 0
                       :site (site attempt-packet)}))
    (testing "unsupported lifecycle tag"
      (expect-refusal :incompatible-enacted-evidence
                      (assoc-in value [:selected-action :tag] :verify)
                      {:action-order standard-order :action-index 0
                       :site (site attempt-packet)}))))

(deftest no-throw-on-hostile-input
  (let [{:keys [status value]} (decode attempt-packet)]
    (is (= :ok status))
    (doseq [result [(validate nil {:action-order standard-order :action-index 0
                                   :site (site attempt-packet)})
                    (validate value nil)
                    (validate value {:action-order nil :action-index nil :site nil})
                    (validate "not-a-map" "not-a-map")]]
      (is (= :refused (:status result)) (pr-str result)))))
