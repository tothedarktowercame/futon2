(ns futon2.aif.wm.lifecycle-answer-ledger-test
  "BUILD-5 round 2 tests: checked site ingestion and independent numbering."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]])
  (:import [java.nio.charset StandardCharsets]
           [java.security MessageDigest]
           [java.util HexFormat]))

(defn- fold-answer-ledger [runs]
  ;; Red-stage seam: assertions must run before the round-2 implementation exists.
  (if (io/resource "futon2/aif/wm/lifecycle_answer_ledger.clj")
    ((requiring-resolve 'futon2.aif.wm.lifecycle-answer-ledger/fold-answer-ledger) runs)
    {:status :implementation-missing}))

(defn- sha256 [^String bytes]
  (.formatHex (HexFormat/of)
              (.digest (MessageDigest/getInstance "SHA-256")
                       (.getBytes bytes StandardCharsets/UTF_8))))

(defn- wire [packet] (pr-str packet))

(def ^:private reading
  {:id "build5r2/reading-verify"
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
     :enactment {:selected action :enacted action :grounded-commit "build5r2/rev-1"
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
                                        :action "build5r2/try-1"
                                        :insufficient-reason "build5r2/why-1"}]}}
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
             :artifact-revision "build5r2/rev-1" :author "build5r2/author" :judge "build5r2/judge"
             :instrument {:modality "replay" :revision "build5r2/instrument-r1"
                          :code-hash code-hash :reliability 3/4}
             :evidence {:tag :independent-replay :receipt "build5r2/replay-1"}}
            {:tag outcome-tag :residual-id residual-id}
            37 "build5r2/rev-1")))

(defn- site
  "Caller-authoritative site binding: held UTF-8 bytes plus independently
  expected click-id/run-id/slot/SHA."
  [packet id run-id slot]
  (let [bytes (wire packet)]
    {:bytes bytes
     :expected {:click-id id :run-id run-id :slot slot
                :source-sha256 (sha256 bytes)}}))

;; --- Fixture: candidate/residual binding and independent numbering ---

(def ^:private resid-a "build5r2/residual-a")
(def ^:private resid-b "build5r2/residual-b")
(def ^:private resid-c "build5r2/residual-c")
(def ^:private point-a [:outside/a 0])
(def ^:private point-b [:outside/b 1])
(def ^:private k0 [0 0 resid-a])
(def ^:private k1 [0 1 resid-a])
(def ^:private k2 [1 1 resid-b])

(def ^:private candidates {"A" resid-a "B" resid-b})
(def ^:private numbering {["A" 0] point-a ["B" 1] point-b})

(defn- return-site [id run-id slot resid]
  (site (return-packet id run-id slot resid) id run-id slot))

(defn- local-return-site [id run-id slot resid]
  (site (local-return-packet id run-id slot resid) id run-id slot))

(defn- read-site [id run-id slot resid outcome-tag]
  (site (attempt-packet id run-id slot resid outcome-tag) id run-id slot))

(defn- fixture-runs []
  [{:run-index 0 :run-id "build5r2/run-0" :stop 1
    :candidates candidates :numbering numbering :incoming-pending #{}
    :slots [(assoc (return-site "build5r2/click-0-0" "build5r2/run-0" 0 resid-a) :slot 0)
            (assoc (return-site "build5r2/click-0-1" "build5r2/run-0" 1 resid-a) :slot 1)]}
   {:run-index 1 :run-id "build5r2/run-1" :stop 1
    :candidates candidates :numbering numbering :incoming-pending #{k0 k1}
    :slots [(assoc (read-site "build5r2/click-1-0" "build5r2/run-1" 0 resid-b :residual-observed)
                   :slot 0
                   :operator-receipt {:key k0 :candidate "A" :index 0}
                   :answer {:key k0 :point point-a})
            (assoc (local-return-site "build5r2/click-1-1" "build5r2/run-1" 1 resid-b) :slot 1)]}
   {:run-index 2 :run-id "build5r2/run-2" :stop 1
    :candidates candidates :numbering numbering :incoming-pending #{k1 k2}
    :slots [(assoc (read-site "build5r2/click-2-0" "build5r2/run-2" 0 resid-b :residual-observed)
                   :slot 0
                   :operator-receipt {:key k1 :candidate "A" :index 0}
                   :answer {:key k1 :point point-a})
            (assoc (read-site "build5r2/click-2-1" "build5r2/run-2" 1 resid-c :residual-resolved)
                   :slot 1
                   :operator-receipt {:key k2 :candidate "B" :index 1}
                   :answer {:key k2 :point point-b})]}])

(defn- expect-refusal
  ([reason runs expected-loc] (expect-refusal reason runs expected-loc nil))
  ([reason runs expected-loc detail]
   (let [result (fold-answer-ledger runs)]
     (is (= (cond-> (assoc expected-loc :status :refused :reason reason)
              (some? detail) (assoc :detail detail))
            (select-keys result [:status :reason :run :slot :detail]))
         (str "expected refusal " reason)))))

(deftest folds-three-run-history-to-empty-ledger
  (testing "the two answers about residual a carry equal payload at distinct keys"
    (is (not= k0 k1))
    (is (= [resid-a resid-a] [(nth k0 2) (nth k1 2)])))
  (testing "final answer site carries genuine different-residual decoded evidence"
    ;; The run-2 slot-1 site decodes a real :residual-resolved click reading
    ;; resid-c while answering k2 about resid-b (fold success proves the decode).
    (is (= resid-b (nth k2 2)))
    (is (not= resid-c (nth k2 2))))
  (let [result (fold-answer-ledger (fixture-runs))]
    (is (= :ok (:status result)))
    (is (= 3 (count (:ledger result))))
    (is (= [#{k0 k1} #{k1 k2} #{}] (mapv :pending (:ledger result)))
        "after answering k0 exactly k1 survives; final is empty")
    (is (= [#{} #{k0} #{k0 k1 k2}] (mapv :consumed (:ledger result))))))

(deftest refuses-foreign-site-evidence
  (testing "a genuine slot-1 return presented at the slot-0 site"
    (let [runs (assoc-in (fixture-runs) [0 :slots 0 :bytes]
                         (wire (return-packet "build5r2/click-0-1" "build5r2/run-0" 1 resid-a)))]
      (expect-refusal :foreign-site-evidence runs {:run 0 :slot 0} :foreign-source)))
  (testing "a genuine run-0 return presented at a run-1 site"
    (let [runs (assoc-in (fixture-runs) [1 :slots 1 :bytes]
                         (wire (return-packet "build5r2/click-0-1" "build5r2/run-0" 1 resid-a)))]
      (expect-refusal :foreign-site-evidence runs {:run 1 :slot 1} :foreign-source)))
  (testing "reuse of the slot-0 decoded bytes at both sites"
    (let [runs (assoc-in (fixture-runs) [0 :slots 1 :bytes]
                         (wire (return-packet "build5r2/click-0-0" "build5r2/run-0" 0 resid-a)))]
      (expect-refusal :foreign-site-evidence runs {:run 0 :slot 1} :foreign-source)))
  (testing "expected binding disagreeing with the site's own run-id"
    (let [runs (assoc-in (fixture-runs) [0 :slots 0 :expected :run-id] "build5r2/run-9")]
      (expect-refusal :missing-site-evidence runs {:run 0 :slot 0} :expected-site-binding))))

(deftest refuses-raw-or-absent-site-evidence
  (testing "a raw lookalike map in place of held bytes"
    (let [runs (assoc-in (fixture-runs) [0 :slots 0 :bytes]
                         {:outcome {:tag :operator-return}
                          :selected-action {:residual-id 99}})]
      (expect-refusal :missing-site-evidence runs {:run 0 :slot 0} :bytes-not-held-utf8)))
  (testing "nil bytes"
    (let [runs (assoc-in (fixture-runs) [0 :slots 0 :bytes] nil)]
      (expect-refusal :missing-site-evidence runs {:run 0 :slot 0} :bytes-not-held-utf8)))
  (testing "scalar bytes"
    (let [runs (assoc-in (fixture-runs) [0 :slots 0 :bytes] 1)]
      (expect-refusal :missing-site-evidence runs {:run 0 :slot 0} :bytes-not-held-utf8))))

(deftest refuses-wrong-candidate
  (testing "correct key, candidate bound to a different residual"
    (let [runs (-> (fixture-runs)
                   (assoc-in [1 :slots 0 :operator-receipt]
                             {:key k0 :candidate "B" :index 1})
                   (assoc-in [1 :slots 0 :answer] {:key k0 :point point-b}))]
      (expect-refusal :wrong-candidate runs {:run 1 :slot 0}))))

(deftest refuses-wrong-numbered-index
  (testing "correct candidate and truth, wrong numbered index"
    (let [runs (assoc-in (fixture-runs) [1 :slots 0 :operator-receipt]
                         {:key k0 :candidate "A" :index 99})]
      (expect-refusal :wrong-outside-point runs {:run 1 :slot 0} :unnumbered-outcome)))
  (testing "numbered outcome whose exact point the projection does not carry"
    (let [runs (assoc-in (fixture-runs) [1 :slots 0 :answer :point] [:outside/a 99])]
      (expect-refusal :wrong-outside-point runs {:run 1 :slot 0} :point-mismatch)))
  (testing "independently numbered valid control survives"
    (is (= :ok (:status (fold-answer-ledger (fixture-runs)))))))

(deftest refuses-unpaired-answer-evidence
  (testing "a bare projected point with no operator receipt"
    (let [runs (update-in (fixture-runs) [1 :slots 0] dissoc :operator-receipt)]
      (expect-refusal :unpaired-answer-evidence runs {:run 1 :slot 0} :answer-without-receipt)))
  (testing "a bare operator receipt with no answer projection"
    (let [runs (update-in (fixture-runs) [1 :slots 0] dissoc :answer)]
      (expect-refusal :unpaired-answer-evidence runs {:run 1 :slot 0} :receipt-without-answer)))
  (testing "paired projections disagreeing on the request key"
    (let [runs (assoc-in (fixture-runs) [1 :slots 0 :operator-receipt :key] k1)]
      (expect-refusal :unpaired-answer-evidence runs {:run 1 :slot 0} :key-mismatch))))

(deftest refuses-credit-without-answer
  (testing "literal projected credit in an active answer-absent slot"
    (expect-refusal :credit-without-answer
                    (assoc-in (fixture-runs) [1 :slots 1 :credit] 0)
                    {:run 1 :slot 1}))
  (testing "a fabricated projected receipt without an answer pair"
    (expect-refusal :credit-without-answer
                    (assoc-in (fixture-runs) [1 :slots 1 :receipt] {:point point-b})
                    {:run 1 :slot 1}))
  (testing "a bare projected point without an answer pair"
    (expect-refusal :credit-without-answer
                    (assoc-in (fixture-runs) [1 :slots 1 :point] point-b)
                    {:run 1 :slot 1})))

(deftest refuses-wrong-request
  (testing "a same-residual key never issued, with a correctly numbered reply"
    (let [runs (-> (fixture-runs)
                   (assoc-in [1 :slots 0 :operator-receipt :key] [0 9 resid-a])
                   (assoc-in [1 :slots 0 :answer :key] [0 9 resid-a]))]
      (expect-refusal :wrong-request runs {:run 1 :slot 0} :never-issued)))
  (testing "a residual mismatch against real coordinates exercises residual matching"
    (let [runs (-> (fixture-runs)
                   (assoc-in [1 :slots 0 :operator-receipt :key] [0 0 resid-b])
                   (assoc-in [1 :slots 0 :answer :key] [0 0 resid-b]))]
      (expect-refusal :wrong-request runs {:run 1 :slot 0} :never-issued))))

(deftest refuses-same-residual-reading
  (doseq [outcome-tag [:residual-observed :residual-resolved]]
    (testing (str "answering k2 while reading residual b as " outcome-tag)
      (let [runs (assoc-in (fixture-runs) [2 :slots 1]
                           (assoc (read-site "build5r2/click-2-1" "build5r2/run-2" 1
                                             resid-b outcome-tag)
                                  :slot 1
                                  :operator-receipt {:key k2 :candidate "B" :index 1}
                                  :answer {:key k2 :point point-b}))]
        (expect-refusal :same-residual-reading runs {:run 2 :slot 1})))))

(deftest refuses-duplicate-answer
  (testing "replay of the consumed k0 with equal payload while k1 is still pending"
    (let [runs (-> (fixture-runs)
                   (assoc-in [2 :slots 0 :operator-receipt] {:key k0 :candidate "A" :index 0})
                   (assoc-in [2 :slots 0 :answer] {:key k0 :point point-a}))]
      (expect-refusal :duplicate-answer runs {:run 2 :slot 0})))
  (testing "repeated consumption later in the same run is a duplicate"
    (let [runs (-> (fixture-runs)
                   (assoc-in [1 :slots 1 :operator-receipt] {:key k0 :candidate "A" :index 0})
                   (assoc-in [1 :slots 1 :answer] {:key k0 :point point-a}))]
      (expect-refusal :duplicate-answer runs {:run 1 :slot 1})))
  (testing "an answer to the key issued in its own slot is not yet pending"
    (let [runs (-> (fixture-runs)
                   (assoc-in [1 :slots 1 :operator-receipt] {:key k2 :candidate "B" :index 1})
                   (assoc-in [1 :slots 1 :answer] {:key k2 :point point-b}))]
      (expect-refusal :wrong-request runs {:run 1 :slot 1} :not-yet-pending))))

(deftest refuses-cleared-on-seam
  (testing "a nonempty head at run 0"
    (expect-refusal :cleared-on-seam
                    (assoc-in (fixture-runs) [0 :incoming-pending] #{[0 1 resid-a]})
                    {:run 0 :slot nil}))
  (testing "an inherited pending ledger cleared at the successor seam"
    (let [runs (-> (fixture-runs)
                   (assoc-in [1 :incoming-pending] #{})
                   (assoc-in [1 :slots 0]
                             (assoc (read-site "build5r2/click-1-0" "build5r2/run-1" 0
                                               resid-b :residual-observed)
                                    :slot 0)))]
      (expect-refusal :cleared-on-seam runs {:run 1 :slot nil}))))

(deftest refuses-bad-stop-and-incomplete-history
  (testing "stop outside 0..1"
    (expect-refusal :bad-stop
                    (assoc-in (fixture-runs) [0 :stop] 2)
                    {:run 0 :slot nil}))
  (testing "stop 1 with only the slot-0 entry"
    (let [runs (update-in (fixture-runs) [0 :slots] subvec 0 1)]
      (expect-refusal :missing-active-slot runs {:run 0 :slot 1})))
  (testing "stop 0 with no slot entries"
    (let [runs (-> (fixture-runs) (assoc-in [0 :stop] 0) (assoc-in [0 :slots] []))]
      (expect-refusal :missing-active-slot runs {:run 0 :slot 0}))))

(deftest refuses-off-stop-answer
  (let [extra {:slot 2
               :operator-receipt {:key k1 :candidate "A" :index 0}
               :answer {:key k1 :point point-a}}]
    (expect-refusal :off-stop-answer
                    (update-in (fixture-runs) [0 :slots] conj extra)
                    {:run 0 :slot 2}))
  (testing "a surplus slot past stop carrying no evidence"
    (expect-refusal :surplus-slot
                    (update-in (fixture-runs) [0 :slots] conj {:slot 2})
                    {:run 0 :slot 2}))
  (testing "an off-stop slot carrying only literal credit classifies as off-stop"
    (expect-refusal :off-stop-answer
                    (update-in (fixture-runs) [0 :slots] conj {:slot 2 :credit 0})
                    {:run 0 :slot 2}))
  (testing "a malformed presence value is not read as absence"
    (expect-refusal :malformed-answer
                    (update-in (fixture-runs) [0 :slots] conj {:slot 2 :answer false})
                    {:run 0 :slot 2} :answer)))

(deftest refuses-malformed-domain
  (testing "a run that is an alternating key/value list"
    (expect-refusal :malformed-run
                    (assoc (fixture-runs) 0 '(:run-index 0 :stop 1))
                    {:run nil :slot nil}))
  (testing "a slot that is a list, not a map"
    (expect-refusal :malformed-slot
                    (assoc-in (fixture-runs) [0 :slots 0] '(:slot 0))
                    {:run 0 :slot nil} :slot-entry-not-map))
  (testing "hostile comparator maps refuse instead of throwing"
    (is (= {:status :refused :reason :malformed-run :run nil :slot nil}
           (select-keys (fold-answer-ledger [(sorted-map 0 :x)]) [:status :reason :run :slot])))
    (is (= {:status :refused :reason :malformed-slot :run 0 :slot nil :detail :slot-entry-not-map}
           (select-keys (fold-answer-ledger (assoc-in (fixture-runs) [0 :slots 0]
                                                      (sorted-map 0 :x)))
                        [:status :reason :run :slot :detail])))))

(deftest refuses-wrong-numbering-and-shape
  (testing "an integer run number that is not the actual index"
    (expect-refusal :wrong-run-numbering
                    (assoc-in (fixture-runs) [1 :run-index] 2)
                    {:run 2 :slot nil}))
  (testing "reversed typed slots inside the active prefix"
    (let [runs (update-in (fixture-runs) [0 :slots]
                          (fn [[s0 s1]] [s1 s0]))]
      (expect-refusal :wrong-slot-numbering runs {:run 0 :slot 1})))
  (testing "a vector in place of the pending set"
    (expect-refusal :missing-run-shape
                    (assoc-in (fixture-runs) [0 :incoming-pending] [])
                    {:run 0 :slot nil} :incoming-pending))
  (testing "a short malformed answer key"
    (let [runs (-> (fixture-runs)
                   (assoc-in [1 :slots 0 :operator-receipt :key] [0 0])
                   (assoc-in [1 :slots 0 :answer :key] [0 0]))]
      (expect-refusal :malformed-answer runs {:run 1 :slot 0} :answer))))
