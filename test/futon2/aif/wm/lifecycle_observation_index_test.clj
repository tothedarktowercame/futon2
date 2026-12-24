(ns futon2.aif.wm.lifecycle-observation-index-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.model :as model]
            [futon2.aif.wm.lifecycle-lower-model-input :as lower]
            [futon2.aif.wm.lifecycle-receipt-cell :as receipt]))

(defn- indexed [bytes expected binding]
  (if (io/resource "futon2/aif/wm/lifecycle_observation_index.clj")
    ((requiring-resolve 'futon2.aif.wm.lifecycle-observation-index/held-click-received)
     bytes expected binding)
    {:status :not-implemented}))

(def ^:private reading
  {:id "p3c/reading" :sha256 "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})

(defn- held [site residual action received outcome tokens]
  (let [reading-source {:reading-id (:id reading) :reading-sha256 (:sha256 reading)}
        before {:phase :verify :reading reading :residuals [residual] :fuel 29}
        attempt? (= :attempt-fill (:tag action))]
    (merge
     {:schema :wm.lifecycle/held-click-v1 :source reading-source :reading reading
      :before before :after (cond-> before attempt? (update :fuel - tokens))
      :selected-action action :enacted-action action
      :enactment {:selected action :enacted action :grounded-commit "p3c/revision"
                  :artifact-revision (when attempt? "p3c/revision")}
      :received received :outcome outcome :step-token-cost tokens
      :trial {:horizon 1 :stop 1
              :receipts [(assoc site :step 0 :tag :nothing)
                         (assoc site :step 1 :tag :said :cell [(:value received) (:cost received)])]}}
     site)))

(defn- attempt [site value bucket]
  (let [residual {:id "p3c/local" :resolver :local}
        action {:tag :attempt-fill :residual-id "p3c/local"}]
    (held site residual action
          {:tag :observed :residual-id "p3c/local" :value value :cost bucket
           :artifact-revision "p3c/revision" :author "p3c/author" :judge "p3c/judge"
           :instrument {:modality "replay" :revision "p3c/instrument"
                        :code-hash "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
                        :reliability 3/4}
           :evidence {:tag :independent-replay :receipt "p3c/replay"}}
          {:tag :residual-observed :residual-id "p3c/local"} 4)))

(defn- operator-return [site ground]
  (let [residual {:id "p3c/reserved" :resolver :operator}
        request {:question "Does the reserved witness establish the claim?"
                 :reading-sha256 (:sha256 reading) :cited-spans [[5 31]] :ground ground}
        action {:tag :return-to-operator :residual-id "p3c/reserved" :request request}]
    (held site residual action {:tag :nothing :cost :high}
          {:tag :operator-return :residual-id "p3c/reserved" :request request} 2)))

;; Independently frozen receipt expectations. Model scope is supplied separately below.
(def ^:private pass-a
  {:click-id " p3c/pass-a " :run-id "p3c/run-a" :slot 5 :source-sha256 "924734409eed8e7db011baeaa6a0294f991803eec87720f05f222d16788bb4e2"})
(def ^:private pass-b
  {:click-id "p3c/pass-b" :run-id "p3c/run-b" :slot 7 :source-sha256 "4c2eb24d00a692363c6495a0015f15d3e542655b858c7ba79fe933f762ee57ce"})
(def ^:private mismatch
  {:click-id "p3c/mismatch" :run-id "p3c/run-a" :slot 6 :source-sha256 "80b3af41a88a06e69f5d8d716e705230bfbe88d3921f926429d9566663a31871"})
(def ^:private returned
  {:click-id "p3c/return" :run-id "p3c/run-b" :slot 8 :source-sha256 "4686ded7df68a6a195920e3d1ae3440fa4b4873f60d7f185b9e195861ce2bfb2"})
(def ^:private malformed
  {:click-id "p3c/malformed" :run-id "p3c/run-b" :slot 9 :source-sha256 "b9f1b685a153cccd605b445cebf6e59c9b8eaf184a55b9ec8319a8706ea881c8"})

(def ^:private pass-a-bytes
  (pr-str (attempt (dissoc pass-a :source-sha256) :passing-witness :medium)))
(def ^:private pass-b-bytes
  (pr-str (attempt (dissoc pass-b :source-sha256) :passing-witness :medium)))
(def ^:private mismatch-bytes
  (pr-str (attempt (dissoc mismatch :source-sha256) :recorded-mismatch :over-budget)))
(def ^:private return-bytes
  (pr-str (operator-return (dissoc returned :source-sha256) {:tag :operator-reserved})))
(def ^:private malformed-bytes
  ;; The return request passes the enclosing identity checks, but BUILD-1's
  ;; destructuring of this odd nested seq throws (not a hash-mismatch refusal).
  (pr-str (operator-return (dissoc malformed :source-sha256) '(:tag :operator-reserved :orphan))))

(def ^:private order-a
  {:states [[:fails :not-probed] [:holds :probed] [:fails :probed] [:holds :not-probed]]
   :actions [:return-to-operator :attempt]
   :observations [[nil :high] [:recorded-mismatch :over-budget] [:passing-witness :medium]
                  [nil :low] [:recorded-mismatch :low] [:passing-witness :high]
                  [nil :medium] [:recorded-mismatch :medium] [:passing-witness :low]
                  [nil :over-budget] [:recorded-mismatch :high] [:passing-witness :over-budget]]})
(def ^:private order-b
  (assoc order-a :observations
         [[:recorded-mismatch :high] [:passing-witness :low] [nil :over-budget]
          [:recorded-mismatch :medium] [:passing-witness :high] [nil :high]
          [:recorded-mismatch :low] [:passing-witness :medium] [nil :medium]
          [:recorded-mismatch :over-budget] [:passing-witness :over-budget] [nil :low]]))

(def ^:private declaration
  {:counts {:instrument {:holds {:passing-witness 7 :recorded-mismatch 2}
                         :fails {:passing-witness 5 :recorded-mismatch 3}}
            :attempt-cost {:low 3 :medium 2 :high 1 :over-budget 4}
            :return-cost {:low 5 :medium 3 :high 1 :over-budget 2}
            :leak 1/5 :preference (zipmap (:observations order-a) (range 1 13))
            :d (zipmap (:states order-a) [11 2 9 6]) :e {[:attempt] 7 [:return-to-operator] 2}}
   :rates {:eta-a 1/7 :eta-c 2/7 :eta-e 3/7 :omega-a 4/7 :omega-c 5/7 :omega-d 6/7 :omega-e 1}
   :handed-prior 2/5 :beta-prior 3/2})

(defn- bound-model [offered expected-order site]
  {:declaration (assoc declaration :order offered)
   :authority {:site site :order expected-order :handed-prior 2/5}})

(deftest returns-the-stock-said-receipt-under-each-site-order
  (doseq [[bytes expected order model-site cell index]
          [[pass-a-bytes pass-a order-a
            {:click-id " p3c/pass-a " :run-id "p3c/run-a" :slot 5 :source-sha256 "924734409eed8e7db011baeaa6a0294f991803eec87720f05f222d16788bb4e2"}
            [:passing-witness :medium] 2]
           [pass-b-bytes pass-b order-b
            {:click-id "p3c/pass-b" :run-id "p3c/run-b" :slot 7 :source-sha256 "4c2eb24d00a692363c6495a0015f15d3e542655b858c7ba79fe933f762ee57ce"}
            [:passing-witness :medium] 7]
           [mismatch-bytes mismatch order-a
            {:click-id "p3c/mismatch" :run-id "p3c/run-a" :slot 6 :source-sha256 "80b3af41a88a06e69f5d8d716e705230bfbe88d3921f926429d9566663a31871"}
            [:recorded-mismatch :over-budget] 1]
           [return-bytes returned order-b
            {:click-id "p3c/return" :run-id "p3c/run-b" :slot 8 :source-sha256 "4686ded7df68a6a195920e3d1ae3440fa4b4873f60d7f185b9e195861ce2bfb2"}
            [nil :high] 5]]]
    (testing (str (:click-id expected))
      (let [b (bound-model order order model-site)
            stock-input (:input (lower/lower-model-input b))
            out (indexed bytes expected b)]
        (is (= cell (get (:observations stock-input) index)))
        (is (= {:status :ok :received {:kind :said :value index}} out))
        (is (true? (some-> (:received out) model/received?)))))))

(deftest refuses-model-order-substitution-and-missing-authority
  (let [b (bound-model order-a order-a pass-a)]
    (testing "a substituted order would move the literal cell from index 2 to 7"
      (let [changed (assoc-in b [:declaration :order] order-b)
            refusal (lower/lower-model-input changed)]
        (is (= :declaration-mismatch (:reason refusal)))
        (is (= refusal (indexed pass-a-bytes pass-a changed)))))
    (testing "missing P2 authority or a disagreeing handed prior passes through P2 refusal"
      (doseq [bad [(dissoc b :authority) (assoc-in b [:declaration :handed-prior] 4/5)]]
        (let [refusal (lower/lower-model-input bad)]
          (is (= :refused (:status refusal)))
          (is (= refusal (indexed pass-a-bytes pass-a bad))))))))

(deftest separately-bound-model-site-must-match-the-held-site
  (let [b (bound-model order-a order-a pass-a)]
    (doseq [site [pass-b (assoc pass-a :click-id "p3c/pass-a") (assoc pass-a :slot 6)
                  (assoc pass-a :run-id "p3c/run-b")
                  (assoc pass-a :source-sha256 (:source-sha256 pass-b))]]
      (let [result (indexed pass-a-bytes pass-a (assoc-in b [:authority :site] site))]
        (is (= {:status :refused :reason :model-site-mismatch
                :detail {:held-site pass-a :model-site site}} result))))
    (doseq [site [nil (dissoc pass-a :source-sha256)]]
      (is (= :missing-model-site
             (:reason (indexed pass-a-bytes pass-a (assoc-in b [:authority :site] site))))))))

(deftest retains-pinned-byte-and-site-refusals
  (doseq [[bytes expectation reason]
          [[(str pass-a-bytes " ") pass-a :foreign-source]
           [pass-b-bytes pass-a :foreign-source]
           [pass-a-bytes (assoc pass-a :slot 6) :foreign-slot]
           [pass-a-bytes (assoc pass-a :click-id "p3c/other") :foreign-source]
           [{:status :ok :observation-cell [:passing-witness :medium]} pass-a :missing-source]]]
    (let [original (receipt/held-click-observation-cell bytes expectation)]
      (is (= reason (:reason original)))
      (is (= original (indexed bytes expectation (bound-model order-a order-a pass-a)))))))

(deftest contains-a-genuine-nested-build-one-exception
  (is (thrown? IllegalArgumentException
               (receipt/held-click-observation-cell malformed-bytes malformed)))
  (let [result (indexed malformed-bytes malformed (bound-model order-b order-b malformed))]
    (is (= :refused (:status result)))
    (is (= :malformed-held-click (:reason result)))
    (is (= "java.lang.IllegalArgumentException" (get-in result [:detail :exception])))))
