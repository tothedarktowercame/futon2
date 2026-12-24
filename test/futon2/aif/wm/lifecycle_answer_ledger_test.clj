(ns futon2.aif.wm.lifecycle-answer-ledger-test
  "BUILD-5 round 3 tests: separate history authority and injective outcomeNumbering."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]])
  (:import [java.nio.charset StandardCharsets]
           [java.security MessageDigest]
           [java.util HexFormat]))

(defn- fold-answer-ledger [arg]
  ;; Red-stage seam: assertions must run before the round-3 implementation exists.
  (if (io/resource "futon2/aif/wm/lifecycle_answer_ledger.clj")
    ((requiring-resolve 'futon2.aif.wm.lifecycle-answer-ledger/fold-answer-ledger) arg)
    {:status :implementation-missing}))

(defn- sha256 [^String bytes]
  (.formatHex (HexFormat/of)
              (.digest (MessageDigest/getInstance "SHA-256")
                       (.getBytes bytes StandardCharsets/UTF_8))))

(defn- wire [packet] (pr-str packet))

(def ^:private reading
  {:id "build5r3/reading-verify"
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
     :enactment {:selected action :enacted action :grounded-commit "build5r3/rev-1"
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
                                        :action "build5r3/try-1"
                                        :insufficient-reason "build5r3/why-1"}]}}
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
             :artifact-revision "build5r3/rev-1" :author "build5r3/author" :judge "build5r3/judge"
             :instrument {:modality "replay" :revision "build5r3/instrument-r1"
                          :code-hash code-hash :reliability 3/4}
             :evidence {:tag :independent-replay :receipt "build5r3/replay-1"}}
            {:tag outcome-tag :residual-id residual-id}
            37 "build5r3/rev-1")))

;; --- Fixture: separate manifest authority + runs carrying only slot bytes ---

(def ^:private resid-a "build5r3/residual-a")
(def ^:private resid-b "build5r3/residual-b")
(def ^:private resid-c "build5r3/residual-c")
(def ^:private k0 [0 0 resid-a])
(def ^:private k1 [0 1 resid-a])
(def ^:private k2 [1 1 resid-b])

;; Canonical exact point encoding: the nonneg integer slot assigned by the
;; authority's injective outcomeNumbering [candidate,truth] -> 0..2m-1.
(def ^:private candidates {"A" resid-a "B" resid-b})
(def ^:private numbering {["A" :holds] 0 ["A" :fails] 1 ["B" :holds] 2 ["B" :fails] 3})

(defn- site-pair
  "Returns {:expected .. :bytes ..} — the manifest pins the expected tuple
  separately; the run slot carries only the held bytes."
  [packet id run-id slot]
  (let [bytes (wire packet)]
    {:expected {:click-id id :run-id run-id :slot slot :source-sha256 (sha256 bytes)}
     :bytes bytes}))

(def ^:private run-ids ["build5r3/run-0" "build5r3/run-1" "build5r3/run-2"])

(defn- click-id [run slot] (str "build5r3/click-" run "-" slot))

(defn- build-history []
  (let [mk (fn [run-idx slot packet]
             (site-pair packet (click-id run-idx slot) (nth run-ids run-idx) slot))
        r0s0 (mk 0 0 (return-packet (click-id 0 0) (nth run-ids 0) 0 resid-a))
        r0s1 (mk 0 1 (return-packet (click-id 0 1) (nth run-ids 0) 1 resid-a))
        r1s0 (mk 1 0 (attempt-packet (click-id 1 0) (nth run-ids 1) 0 resid-b :residual-observed))
        r1s1 (mk 1 1 (local-return-packet (click-id 1 1) (nth run-ids 1) 1 resid-b))
        r2s0 (mk 2 0 (attempt-packet (click-id 2 0) (nth run-ids 2) 0 resid-b :residual-observed))
        r2s1 (mk 2 1 (attempt-packet (click-id 2 1) (nth run-ids 2) 1 resid-c :residual-resolved))]
    {:manifest
     {0 {:run-id (nth run-ids 0) :candidates candidates :numbering numbering
         :sites [(:expected r0s0) (:expected r0s1)]}
      1 {:run-id (nth run-ids 1) :candidates candidates :numbering numbering
         :sites [(:expected r1s0) (:expected r1s1)]}
      2 {:run-id (nth run-ids 2) :candidates candidates :numbering numbering
         :sites [(:expected r2s0) (:expected r2s1)]}}
     :runs
     [{:run-index 0 :run-id (nth run-ids 0) :stop 1 :incoming-pending #{}
       :slots [{:slot 0 :bytes (:bytes r0s0)}
               {:slot 1 :bytes (:bytes r0s1)}]}
      {:run-index 1 :run-id (nth run-ids 1) :stop 1 :incoming-pending #{k0 k1}
       :slots [{:slot 0 :bytes (:bytes r1s0)
                :operator-receipt {:key k0 :candidate "A" :truth :holds}
                :answer {:key k0 :point 0}}
               {:slot 1 :bytes (:bytes r1s1)}]}
      {:run-index 2 :run-id (nth run-ids 2) :stop 1 :incoming-pending #{k1 k2}
       :slots [{:slot 0 :bytes (:bytes r2s0)
                :operator-receipt {:key k1 :candidate "A" :truth :holds}
                :answer {:key k1 :point 0}}
               {:slot 1 :bytes (:bytes r2s1)
                :operator-receipt {:key k2 :candidate "B" :truth :fails}
                :answer {:key k2 :point 3}}]}]}))

(defn- fixture-arg []
  (let [{:keys [manifest runs]} (build-history)]
    {:history-authority manifest :runs runs}))

(defn- expect-refusal
  ([reason arg expected-loc] (expect-refusal reason arg expected-loc nil))
  ([reason arg expected-loc detail]
   (let [result (fold-answer-ledger arg)]
     (is (= (cond-> (assoc expected-loc :status :refused :reason reason)
              (some? detail) (assoc :detail detail))
            (select-keys result [:status :reason :run :slot :detail]))
         (str "expected refusal " reason)))))

(deftest folds-three-run-history-to-empty-ledger
  (testing "the two answers about residual a carry equal payload at distinct keys"
    (is (not= k0 k1))
    (is (= [resid-a resid-a] [(nth k0 2) (nth k1 2)])))
  (testing "the complete two-truth fixture uses both truths at exact slots"
    (is (= 0 (get numbering ["A" :holds])))
    (is (= 3 (get numbering ["B" :fails]))))
  (testing "final answer reads a genuine different residual"
    (is (= resid-b (nth k2 2)))
    (is (not= resid-c (nth k2 2))))
  (let [result (fold-answer-ledger (fixture-arg))]
    (is (= :ok (:status result)))
    (is (= 3 (count (:ledger result))))
    (is (= [#{k0 k1} #{k1 k2} #{}] (mapv :pending (:ledger result)))
        "exact requested keys consumed; after k0 exactly k1 survives; final empty")
    (is (= [#{} #{k0} #{k0 k1 k2}] (mapv :consumed (:ledger result))))))

(deftest refuses-reused-run-identity
  (let [arg (-> (fixture-arg)
                (assoc-in [:runs 1 :run-id] (nth run-ids 0))
                (assoc-in [:history-authority 1 :run-id] (nth run-ids 0))
                (assoc-in [:history-authority 1 :sites 0 :run-id] (nth run-ids 0))
                (assoc-in [:history-authority 1 :sites 1 :run-id] (nth run-ids 0)))]
    (expect-refusal :reused-run-identity arg {:run 1 :slot nil})))

(deftest refuses-replayed-history-site
  (testing "mint-only complete-run reuse with true inherited pending"
    (let [{:keys [manifest runs]} (build-history)
          run-id "build5r3/run-1x"
          s0 (site-pair (return-packet (click-id 0 0) run-id 0 resid-a)
                        (click-id 0 0) run-id 0)
          s1 (site-pair (return-packet (click-id 0 1) run-id 1 resid-a)
                        (click-id 0 1) run-id 1)
          ;; Intrinsically valid tuples under a fresh run identity, reusing
          ;; only run 0's retained click identities.
          fresh {:run-index 1 :run-id run-id :stop 1 :incoming-pending #{k0 k1}
                 :slots [{:slot 0 :bytes (:bytes s0)}
                         {:slot 1 :bytes (:bytes s1)}]}
          arg {:history-authority
               (assoc manifest 1 {:run-id run-id
                                  :candidates candidates :numbering numbering
                                  :sites [(:expected s0) (:expected s1)]})
               :runs (assoc runs 1 fresh)}]
      (expect-refusal :replayed-history-site arg {:run 1 :slot 0})))
  (testing "consume-then-mint complete-run reuse with true inherited pending"
    (let [{:keys [manifest runs]} (build-history)
          run-id "build5r3/run-2x"
          s0 (site-pair (attempt-packet (click-id 1 0) run-id 0 resid-b :residual-observed)
                        (click-id 1 0) run-id 0)
          s1 (site-pair (local-return-packet (click-id 1 1) run-id 1 resid-b)
                        (click-id 1 1) run-id 1)
          replay {:run-index 2 :run-id run-id :stop 1 :incoming-pending #{k1 k2}
                  :slots [{:slot 0 :bytes (:bytes s0)
                           :operator-receipt {:key k0 :candidate "A" :truth :holds}
                           :answer {:key k0 :point 0}}
                          {:slot 1 :bytes (:bytes s1)}]}
          arg {:history-authority
               (assoc manifest 2 {:run-id run-id
                                  :candidates candidates :numbering numbering
                                  :sites [(:expected s0) (:expected s1)]})
               :runs (assoc runs 2 replay)}]
      (expect-refusal :replayed-history-site arg {:run 2 :slot 0})))
  (testing "a duplicate manifest row verbatim"
    (let [arg (assoc-in (fixture-arg) [:history-authority 1]
                        (get (:history-authority (fixture-arg)) 0))]
      (expect-refusal :reused-run-identity arg {:run 1 :slot nil}))))

(deftest refuses-history-run-disagreement
  (testing "run identity disagreeing with the pinned per-index authority"
    (let [arg (assoc-in (fixture-arg) [:runs 1 :run-id] "build5r3/run-9")]
      (expect-refusal :foreign-history-run arg {:run 1 :slot nil})))
  (testing "a history gap in the authority keys"
    (let [arg (update (fixture-arg) :history-authority dissoc 1)]
      (expect-refusal :missing-authority arg {:run nil :slot nil} :history-indices))))

(deftest refuses-forged-run-authority
  (testing "run-local numbering"
    (expect-refusal :forged-run-authority
                    (assoc-in (fixture-arg) [:runs 1 :numbering] numbering)
                    {:run 1 :slot nil} :numbering))
  (testing "run-local candidate binding"
    (expect-refusal :forged-run-authority
                    (assoc-in (fixture-arg) [:runs 1 :candidates] candidates)
                    {:run 1 :slot nil} :candidates))
  (testing "slot-local expected tuple bypassing the manifest"
    (expect-refusal :forged-run-authority
                    (assoc-in (fixture-arg) [:runs 0 :slots 0 :expected]
                              (get-in (fixture-arg) [:history-authority 0 :sites 0]))
                    {:run 0 :slot 0} :expected)))

(deftest refuses-foreign-site-evidence
  (testing "a genuine slot-1 return presented as slot-0 bytes"
    (let [arg (assoc-in (fixture-arg) [:runs 0 :slots 0 :bytes]
                        (wire (return-packet (click-id 0 1) (nth run-ids 0) 1 resid-a)))]
      (expect-refusal :foreign-site-evidence arg {:run 0 :slot 0} :foreign-source)))
  (testing "a genuine run-0 return presented at a run-1 site"
    (let [arg (assoc-in (fixture-arg) [:runs 1 :slots 1 :bytes]
                        (wire (return-packet (click-id 0 1) (nth run-ids 0) 1 resid-a)))]
      (expect-refusal :foreign-site-evidence arg {:run 1 :slot 1} :foreign-source))))

(deftest refuses-raw-or-absent-site-evidence
  (doseq [[label bad] [["lookalike map" {:outcome {:tag :operator-return}
                                         :selected-action {:residual-id 99}}]
                       ["nil" nil]
                       ["scalar" 1]]]
    (testing (str "bytes as " label)
      (expect-refusal :missing-site-evidence
                      (assoc-in (fixture-arg) [:runs 0 :slots 0 :bytes] bad)
                      {:run 0 :slot 0} :bytes-not-held-utf8))))

(deftest refuses-invalid-truth-and-numbering
  (testing "invalid truth value in the receipt"
    (expect-refusal :malformed-answer
                    (assoc-in (fixture-arg) [:runs 1 :slots 0 :operator-receipt :truth] :maybe)
                    {:run 1 :slot 0} :operator-receipt))
  (testing "valid opposite truth with the old projected number"
    (let [arg (assoc-in (fixture-arg) [:runs 1 :slots 0 :operator-receipt :truth] :fails)]
      (expect-refusal :wrong-outside-point arg {:run 1 :slot 0} :point-mismatch)))
  (testing "negative coordinate in the authority numbering"
    (expect-refusal :missing-authority
                    (assoc-in (fixture-arg) [:history-authority 1 :numbering ["A" :holds]] -1)
                    {:run 1 :slot nil} :numbering))
  (testing "out-of-bounds coordinate 99"
    (expect-refusal :missing-authority
                    (assoc-in (fixture-arg) [:history-authority 1 :numbering ["A" :holds]] 99)
                    {:run 1 :slot nil} :numbering))
  (testing "duplicate alias: two rows map to the same slot"
    (expect-refusal :missing-authority
                    (assoc-in (fixture-arg) [:history-authority 1 :numbering ["A" :fails]] 0)
                    {:run 1 :slot nil} :numbering))
  (testing "missing truth row leaves a hole"
    (expect-refusal :missing-authority
                    (update-in (fixture-arg) [:history-authority 1 :numbering]
                               dissoc ["A" :fails])
                    {:run 1 :slot nil} :numbering)))

(deftest refuses-wrong-candidate
  (testing "correct key, wrong candidate, with an agreeing projection"
    (let [arg (-> (fixture-arg)
                  (assoc-in [:runs 1 :slots 0 :operator-receipt]
                            {:key k0 :candidate "B" :truth :holds})
                  (assoc-in [:runs 1 :slots 0 :answer] {:key k0 :point 2}))]
      (expect-refusal :wrong-candidate arg {:run 1 :slot 0}))))

(deftest refuses-unpaired-answer-evidence
  (testing "a bare projected point with no operator receipt"
    (expect-refusal :unpaired-answer-evidence
                    (update-in (fixture-arg) [:runs 1 :slots 0] dissoc :operator-receipt)
                    {:run 1 :slot 0} :answer-without-receipt))
  (testing "a bare operator receipt with no answer projection"
    (expect-refusal :unpaired-answer-evidence
                    (update-in (fixture-arg) [:runs 1 :slots 0] dissoc :answer)
                    {:run 1 :slot 0} :receipt-without-answer))
  (testing "paired projections disagreeing on the request key"
    (expect-refusal :unpaired-answer-evidence
                    (assoc-in (fixture-arg) [:runs 1 :slots 0 :operator-receipt :key] k1)
                    {:run 1 :slot 0} :key-mismatch)))

(deftest refuses-credit-without-answer
  (testing "literal projected credit in an active answer-absent slot"
    (expect-refusal :credit-without-answer
                    (assoc-in (fixture-arg) [:runs 1 :slots 1 :credit] 0)
                    {:run 1 :slot 1}))
  (testing "a fabricated projected receipt without an answer pair"
    (expect-refusal :credit-without-answer
                    (assoc-in (fixture-arg) [:runs 1 :slots 1 :receipt] {:point 3})
                    {:run 1 :slot 1}))
  (testing "a bare projected point without an answer pair"
    (expect-refusal :credit-without-answer
                    (assoc-in (fixture-arg) [:runs 1 :slots 1 :point] 3)
                    {:run 1 :slot 1})))

(deftest refuses-wrong-request
  (testing "a same-residual key never issued, with a correctly numbered reply"
    (let [arg (-> (fixture-arg)
                  (assoc-in [:runs 1 :slots 0 :operator-receipt :key] [0 9 resid-a])
                  (assoc-in [:runs 1 :slots 0 :answer :key] [0 9 resid-a]))]
      (expect-refusal :wrong-request arg {:run 1 :slot 0} :never-issued)))
  (testing "a residual mismatch against real coordinates exercises residual matching"
    (let [arg (-> (fixture-arg)
                  (assoc-in [:runs 1 :slots 0 :operator-receipt :key] [0 0 resid-b])
                  (assoc-in [:runs 1 :slots 0 :answer :key] [0 0 resid-b]))]
      (expect-refusal :wrong-request arg {:run 1 :slot 0} :never-issued))))

(deftest refuses-same-residual-reading
  (doseq [outcome-tag [:residual-observed :residual-resolved]]
    (testing (str "answering k2 while reading residual b as " outcome-tag)
      (let [bytes (wire (attempt-packet (click-id 2 1) (nth run-ids 2) 1
                                        resid-b outcome-tag))
            arg (-> (fixture-arg)
                    (assoc-in [:runs 2 :slots 1 :bytes] bytes)
                    ;; Re-pin the authority site to the same-residual bytes, as
                    ;; the owner of the data would, isolating the reading
                    ;; exclusion from the foreign-site SHA refusal.
                    (assoc-in [:history-authority 2 :sites 1 :source-sha256]
                              (sha256 bytes)))]
        (expect-refusal :same-residual-reading arg {:run 2 :slot 1})))))

(deftest refuses-duplicate-answer
  (testing "replay of the consumed k0 with equal payload while k1 is still pending"
    (let [arg (-> (fixture-arg)
                  (assoc-in [:runs 2 :slots 0 :operator-receipt] {:key k0 :candidate "A" :truth :holds})
                  (assoc-in [:runs 2 :slots 0 :answer] {:key k0 :point 0}))]
      (expect-refusal :duplicate-answer arg {:run 2 :slot 0})))
  (testing "repeated consumption later in the same run is a duplicate"
    (let [arg (-> (fixture-arg)
                  (assoc-in [:runs 1 :slots 1 :operator-receipt] {:key k0 :candidate "A" :truth :holds})
                  (assoc-in [:runs 1 :slots 1 :answer] {:key k0 :point 0}))]
      (expect-refusal :duplicate-answer arg {:run 1 :slot 1})))
  (testing "an answer to the key issued in its own slot is not yet pending"
    (let [arg (-> (fixture-arg)
                  (assoc-in [:runs 1 :slots 1 :operator-receipt] {:key k2 :candidate "B" :truth :fails})
                  (assoc-in [:runs 1 :slots 1 :answer] {:key k2 :point 3}))]
      (expect-refusal :wrong-request arg {:run 1 :slot 1} :not-yet-pending))))

(deftest refuses-cleared-on-seam
  (testing "a nonempty head at run 0"
    (expect-refusal :cleared-on-seam
                    (assoc-in (fixture-arg) [:runs 0 :incoming-pending] #{[0 1 resid-a]})
                    {:run 0 :slot nil}))
  (testing "an inherited pending ledger cleared at the successor seam"
    (let [arg (-> (fixture-arg)
                  (assoc-in [:runs 1 :incoming-pending] #{})
                  (update-in [:runs 1 :slots 0] dissoc :operator-receipt :answer))]
      (expect-refusal :cleared-on-seam arg {:run 1 :slot nil}))))

(deftest refuses-bad-stop-and-incomplete-history
  (testing "stop outside 0..1"
    (expect-refusal :bad-stop
                    (assoc-in (fixture-arg) [:runs 0 :stop] 2)
                    {:run 0 :slot nil}))
  (testing "stop 1 with only the slot-0 entry"
    (expect-refusal :missing-active-slot
                    (update-in (fixture-arg) [:runs 0 :slots] subvec 0 1)
                    {:run 0 :slot 1}))
  (testing "stop 0 with no slot entries"
    (expect-refusal :missing-active-slot
                    (-> (fixture-arg) (assoc-in [:runs 0 :stop] 0) (assoc-in [:runs 0 :slots] []))
                    {:run 0 :slot 0})))

(deftest refuses-off-stop-answer
  (let [extra {:slot 2
               :operator-receipt {:key k1 :candidate "A" :truth :holds}
               :answer {:key k1 :point 0}}]
    (expect-refusal :off-stop-answer
                    (update-in (fixture-arg) [:runs 0 :slots] conj extra)
                    {:run 0 :slot 2}))
  (testing "a surplus slot past stop carrying no evidence"
    (expect-refusal :surplus-slot
                    (update-in (fixture-arg) [:runs 0 :slots] conj {:slot 2})
                    {:run 0 :slot 2}))
  (testing "an off-stop slot carrying only literal credit classifies as off-stop"
    (expect-refusal :off-stop-answer
                    (update-in (fixture-arg) [:runs 0 :slots] conj {:slot 2 :credit 0})
                    {:run 0 :slot 2}))
  (testing "a malformed presence value is not read as absence"
    (expect-refusal :malformed-answer
                    (update-in (fixture-arg) [:runs 0 :slots] conj {:slot 2 :answer false})
                    {:run 0 :slot 2} :answer)))

(deftest refuses-malformed-domain
  (testing "a run that is an alternating key/value list"
    (expect-refusal :malformed-run
                    (assoc (fixture-arg) :runs (assoc (:runs (fixture-arg)) 0 '(:run-index 0)))
                    {:run nil :slot nil}))
  (testing "a slot that is a list, not a map"
    (expect-refusal :malformed-slot
                    (assoc-in (fixture-arg) [:runs 0 :slots 0] '(:slot 0))
                    {:run 0 :slot nil} :slot-entry-not-map))
  (testing "hostile comparator maps refuse instead of throwing"
    (is (= {:status :refused :reason :malformed-run :run nil :slot nil}
           (select-keys (fold-answer-ledger
                         (assoc (fixture-arg) :runs
                                (assoc (:runs (fixture-arg)) 0 (sorted-map 0 :x))))
                        [:status :reason :run :slot])))
    (is (= {:status :refused :reason :malformed-slot :run 0 :slot nil :detail :slot-entry-not-map}
           (select-keys (fold-answer-ledger (assoc-in (fixture-arg) [:runs 0 :slots 0]
                                                      (sorted-map 0 :x)))
                        [:status :reason :run :slot :detail])))))

(deftest refuses-wrong-numbering-and-shape
  (testing "an integer run number that is not the actual index"
    (expect-refusal :wrong-run-numbering
                    (assoc-in (fixture-arg) [:runs 1 :run-index] 2)
                    {:run 2 :slot nil}))
  (testing "reversed typed slots inside the active prefix"
    (let [arg (update-in (fixture-arg) [:runs 0 :slots] (fn [[s0 s1]] [s1 s0]))]
      (expect-refusal :wrong-slot-numbering arg {:run 0 :slot 1})))
  (testing "a vector in place of the pending set"
    (expect-refusal :missing-run-shape
                    (assoc-in (fixture-arg) [:runs 0 :incoming-pending] [])
                    {:run 0 :slot nil} :incoming-pending))
  (testing "a short malformed answer key"
    (let [arg (-> (fixture-arg)
                  (assoc-in [:runs 1 :slots 0 :operator-receipt :key] [0 0])
                  (assoc-in [:runs 1 :slots 0 :answer :key] [0 0]))]
      (expect-refusal :malformed-answer arg {:run 1 :slot 0} :answer))))

(deftest refuses-malformed-authority-preflight
  (testing "empty run identity lands at its row with :run-id"
    (expect-refusal :missing-authority
                    (assoc-in (fixture-arg) [:history-authority 1 :run-id] "")
                    {:run 1 :slot nil} :run-id))
  (testing "scalar :sites plus a later duplicate click lands at the malformed row"
    (let [arg (-> (fixture-arg)
                  (assoc-in [:history-authority 0 :sites] 7)
                  (assoc-in [:history-authority 2 :sites 0]
                            (get-in (fixture-arg) [:history-authority 1 :sites 0])))]
      (expect-refusal :missing-authority arg {:run 0 :slot nil} :sites)))
  (testing "a numeric-key sorted top envelope refuses before destructuring"
    (is (= {:status :refused :reason :missing-runs :run nil :slot nil}
           (select-keys (fold-answer-ledger (sorted-map 0 :x))
                        [:status :reason :run :slot]))))
  (testing "a keyword-keyed sorted manifest row is an ordinary data map"
    (let [row (get (:history-authority (fixture-arg)) 1)
          sorted-row (into (sorted-map) row)
          arg (assoc-in (fixture-arg) [:history-authority 1] sorted-row)]
      (is (= :ok (:status (fold-answer-ledger arg))))))
  (testing "a numeric-key sorted manifest row is malformed, not an exception"
    (expect-refusal :missing-authority
                    (assoc-in (fixture-arg) [:history-authority 1] (sorted-map 0 :x))
                    {:run 1 :slot nil} :manifest-row))
  (testing "a numeric-key sorted nested site is malformed, not an exception"
    (expect-refusal :missing-authority
                    (assoc-in (fixture-arg) [:history-authority 1 :sites 0]
                              (sorted-map 0 :x))
                    {:run 1 :slot nil} :sites))
  (testing "a keyword-keyed sorted nested site is an ordinary data map"
    (let [site (get-in (fixture-arg) [:history-authority 1 :sites 0])
          arg (assoc-in (fixture-arg) [:history-authority 1 :sites 0]
                        (into (sorted-map) site))]
      (is (= :ok (:status (fold-answer-ledger arg)))))))

(deftest refuses-same-row-replayed-site
  (testing "duplicate click identity within one manifest row lands at run/slot"
    (let [arg (assoc-in (fixture-arg) [:history-authority 0 :sites 1 :click-id]
                        (get-in (fixture-arg) [:history-authority 0 :sites 0 :click-id]))]
      (expect-refusal :replayed-history-site arg {:run 0 :slot 1}))))

(deftest refuses-malformed-site-tuple-before-replay
  (testing "both click identities absent is malformed at the first row, not a replay of nil"
    (let [arg (-> (fixture-arg)
                  (update-in [:history-authority 0 :sites 0] dissoc :click-id)
                  (update-in [:history-authority 0 :sites 1] dissoc :click-id))]
      (expect-refusal :missing-authority arg {:run 0 :slot nil} :sites)))
  (testing "an earlier malformed digest plus a later real duplicate diagnoses the tuple"
    (let [arg (-> (fixture-arg)
                  (assoc-in [:history-authority 0 :sites 0 :source-sha256] "not-a-digest")
                  (assoc-in [:history-authority 1 :sites 0]
                            (get-in (fixture-arg) [:history-authority 0 :sites 1])))]
      (expect-refusal :missing-authority arg {:run 0 :slot nil} :sites)))
  (testing "a wrong site position is malformed at its own row"
    (let [arg (assoc-in (fixture-arg) [:history-authority 1 :sites 0 :slot] 1)]
      (expect-refusal :missing-authority arg {:run 1 :slot nil} :sites)))
  (testing "an empty click identity is malformed"
    (expect-refusal :missing-authority
                    (assoc-in (fixture-arg) [:history-authority 0 :sites 0 :click-id] "")
                    {:run 0 :slot nil} :sites)))

(deftest refuses-blank-identity
  (testing "duplicated whitespace click IDs are malformed, not a replay"
    (doseq [blank [" " "\t"]]
      (let [arg (-> (fixture-arg)
                    (assoc-in [:history-authority 0 :sites 0 :click-id] blank)
                    (assoc-in [:history-authority 0 :sites 1 :click-id] blank))]
        (expect-refusal :missing-authority arg {:run 0 :slot nil} :sites))))
  (testing "duplicated whitespace run IDs with agreeing site IDs are malformed"
    (doseq [blank [" " "\t"]]
      (let [arg (-> (fixture-arg)
                    (assoc-in [:runs 0 :run-id] blank)
                    (assoc-in [:history-authority 0 :run-id] blank)
                    (assoc-in [:history-authority 0 :sites 0 :run-id] blank)
                    (assoc-in [:history-authority 0 :sites 1 :run-id] blank)
                    (assoc-in [:runs 1 :run-id] blank)
                    (assoc-in [:history-authority 1 :run-id] blank)
                    (assoc-in [:history-authority 1 :sites 0 :run-id] blank)
                    (assoc-in [:history-authority 1 :sites 1 :run-id] blank))]
        (expect-refusal :missing-authority arg {:run 0 :slot nil} :run-id)))))
