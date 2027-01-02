(ns futon2.aif.wm.reviewer-record-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.closed-set-test :as closed-set]
            [futon2.aif.wm.reviewer-choice :as choice]
            [futon2.aif.wm.reviewer-record :as record]
            [futon2.aif.wm.reviewer-table :as table]
            [futon2.aif.wm.reviewer-trust :as trust])
  (:import (java.nio.charset StandardCharsets)))

(def version {:reviewer "reviewer" :instructions-hash "old"})
(def other-version (assoc version :instructions-hash "new"))

(def options {:delta 3/8192 :delta-l 3/65536 :exponent-bound 1 :n 65536
              :fuel 12 :epsilon 1/410 :bisect-fuel 24})

(defn receipt
  ([i] (receipt i :passing-witness))
  ([i outcome]
   ;; LifecycleTrustChoice.Streak.refuted when outcome is recordedMismatch.
   {:judgment {:id {:mission "constructed" :row "row" :pin "text"
                    :statement "statement" :place i} :judge "reviewer"
               :ticket "word" :word :adequate}
    :source [:reviewed] :later (inc i) :reader "other reviewer" :ticket "check"
    :result outcome}))

(defn audit-call [a] {:kind :audit :receipt a})
(defn check-call [v a] {:kind :trust :version v :receipt a})
(defn key-at [i] (table/receipt-id (receipt i)))

(deftest starts-valid-and-constructed-overlap
  ;; LifecycleTrustChoice.startsValid and constructedOverlap.
  (let [r (receipt 0)
        empty (record/start-learning [])
        reserved (record/start-learning [(key-at 0)])
        audited (record/accepted-audit reserved r)
        checked (record/record-check empty version r options)]
    (is (= true (record/valid? empty) (record/valid? reserved)
           (record/valid? audited) (record/valid? checked)))
    (is (= (table/initial) (:audit empty)))
    (is (= (record/initial) (record/trust-for (:book empty) version)))
    (is (= {:status :refused :record checked :reason :used-for-trust}
           (record/accepted-audit checked r)))
    (is (= {:status :refused :record audited :reason :used-for-audit}
           (record/record-check audited version r options)))
    (is (= {:status :refused :record reserved :reason :scheduled-for-audit}
           (record/record-check reserved version r options)))
    (is (identical? audited (record/accepted-audit audited r)))
    (is (identical? checked (record/record-check checked other-version r options)))))

(deftest audit-and-trust-stay-apart-across-batches
  ;; LifecycleTrustChoice.auditPreserves, checkPreserves, usedApart,
  ;; learnAllRetains and usedApartAcross.
  (let [start (record/start-learning [(key-at 0) (key-at 2)])
        later [(check-call other-version (receipt 0))
               (check-call version (receipt 2))
               (audit-call (receipt 1))
               (audit-call (receipt 2))
               (check-call other-version (receipt 3))
               (audit-call (receipt 4))
               (check-call version (receipt 5))]
        earlier [(audit-call (receipt 0)) (check-call version (receipt 1))]
        first-batch (record/learn-all start earlier options)
        second-batch (record/learn-all (:record first-batch) later options)
        all (record/learn-all start (into earlier later) options)
        before (:record first-batch)
        after (:record second-batch)
        audit-before (set (get-in before [:audit :seen]))
        audit-after (set (get-in after [:audit :seen]))
        trust-before (set (:trust-seen before))
        trust-after (set (:trust-seen after))]
    (is (= after (:record all)))
    (is (= true (record/valid? before) (record/valid? after)))
    (is (= [{:index 0 :reason :used-for-audit} {:index 1 :reason :scheduled-for-audit}
            {:index 2 :reason :used-for-trust} {:index 5 :reason :outside-audit-schedule}]
           (:refusals second-batch)))
    (is (= [(key-at 0) (key-at 2)] (get-in after [:audit :seen])))
    (is (= [(key-at 1) (key-at 3) (key-at 5)] (:trust-seen after)))
    (is (every? audit-after audit-before))
    (is (every? trust-after trust-before))
    (is (not-any? audit-before trust-after))
    (is (not-any? audit-after trust-before))
    (is (not-any? audit-after trust-after))
    (is (= [version other-version] (mapv :version (:book after))))
    (is (= [(receipt 3)] (:receipts (record/trust-for (:book after) other-version))))
    (is (= [(receipt 1) (receipt 5)] (:receipts (record/trust-for (:book after) version))))
    (is (true? (record/valid? (-> after
                                 (update :scheduled #(vec (reverse %)))
                                 (update :trust-seen #(vec (reverse %)))
                                 (update-in [:audit :seen] #(vec (reverse %)))))))))

(deftest audit-frozen-before-the-schedule
  ;; LifecycleTrustChoice.frozenBeforeAudit. Trust use still takes
  ;; precedence if the same receipt is later submitted to the audit.
  (let [start (record/start-learning [])
        result (record/learn-all start [(audit-call (receipt 0))
                                        (check-call version (receipt 1))
                                        (audit-call (receipt 2))
                                        (audit-call (receipt 1))]
                                 options)]
    (is (= (table/initial) (:audit (:record result))))
    (is (= [{:index 0 :reason :outside-audit-schedule}
            {:index 2 :reason :outside-audit-schedule}
            {:index 3 :reason :used-for-trust}]
           (:refusals result)))))

(defn- utf8-size [record]
  (alength (.getBytes (pr-str record) StandardCharsets/UTF_8)))

(deftest seven-open-eight-named-once
  ;; LifecycleTrustChoice.Streak.sevenOpen, eightNamed, namedStep,
  ;; newInstructions, otherVersionUnchanged and refusesFresh.
  (let [started (System/nanoTime)
        states
        (reduce (fn [history i]
                  (let [next (record/record-check (peek history) version
                                                  (receipt i :recorded-mismatch) options)]
                    (if (:status next)
                      (reduced (conj history next))
                      (conj history next))))
                [(record/start-learning [])] (range 8))]
    (is (= 9 (count states)))
    (is (every? #(true? (record/valid? %)) states))
    (let [seven (get states 7) eight (get states 8)
          open (record/trust-for (:book seven) version)
          named (record/trust-for (:book eight) version)
          fresh (record/trust-for (:book eight) other-version)]
      (is (false? (:named open)))
      (is (true? (:named named)))
      (is (= (mapv #(receipt % :recorded-mismatch) (range 8)) (:receipts named)))
      (is (= (mapv key-at (range 8)) (:trust-seen eight)))
      (is (= (record/initial) fresh))
      (is (= {:lo 1 :hi 1} (record/learned fresh)))
      (is (true? (record/installs? fresh :adequate)))
      (is (false? (record/installs? named :adequate)))
      (is (false? (record/installs? named :inadequate)))
      (is (identical? eight (record/record-check eight version
                                               (receipt 8 :recorded-mismatch) options)))
      (let [without (update-in eight [:book 0 :trust :table] dissoc :last-step)]
        (is (< (utf8-size without) (utf8-size eight)))
        (prn :learning-record-utf8 (utf8-size eight) :without-last-step (utf8-size without)
             :eight-checks-ms (quot (- (System/nanoTime) started) 1000000))))))

(deftest mark-reads-the-new-table-and-keeps-that-receipt
  ;; Fast boundary test, independent of the actual Streak above.
  (let [start (record/start-learning [])
        r (receipt 6 :recorded-mismatch)
        key (table/receipt-id r)
        updates (atom 0)]
    (with-redefs [trust/update (fn [& _]
                                (swap! updates inc)
                                {:rate {:lo 10 :hi 10} :seen [key]})]
      (let [after (record/record-check start version r options)
            named (record/trust-for (:book after) version)]
        (is (true? (:named named)))
        (is (= [r] (:receipts named)))
        (is (= [key] (:trust-seen after)))
        (is (identical? after (record/record-check after version (receipt 7) options)))
        (is (= 1 @updates))))))

(deftest computation-refusal-stops-the-fold
  (let [start (record/start-learning [(key-at 0) (key-at 2)])
        weaker (assoc options :n 32768 :epsilon 1/230)
        fault (receipt 1 :recorded-mismatch)
        prefix (record/accepted-audit start (receipt 0))
        result (record/learn-all start [(audit-call (receipt 0))
                                        (check-call version fault)
                                        (audit-call (receipt 2))]
                                 weaker)]
    (is (= {:status :refused :reason :trust-indeterminate :detail :temper-certificate
            :record prefix :index 1 :refusals []}
           result))
    (is (identical? prefix (:record (record/record-check prefix version fault weaker))))
    (with-redefs [trust/update (constantly {:rate {:lo 8 :hi 10} :seen [(key-at 1)]})]
      (let [straddled (record/record-check prefix version fault options)]
        (is (= :fault-mark-straddled (:reason straddled)))
        (is (identical? prefix (:record straddled)))))))

(deftest malformed-saved-records-are-refused-by-name
  (let [s (record/start-learning [(key-at 0)])
        with-audit (record/accepted-audit s (receipt 0))
        with-trust (record/record-check with-audit version (receipt 1) options)
        entry (get-in with-trust [:book 0])]
    (doseq [[value reason]
            [[(assoc s :scheduled [(key-at 0) (key-at 0)]) :duplicate-scheduled-key]
             [(update-in with-audit [:audit :seen] conj (key-at 0)) :duplicate-audit-key]
             [(update with-trust :trust-seen conj (key-at 1)) :duplicate-trust-seen-key]
             [(update-in with-trust [:book 0 :trust :table :seen] conj (key-at 1))
              :duplicate-trust-table-key]
             [(update-in with-trust [:book 0 :trust :receipts] conj (receipt 1))
              :duplicate-receipt-key]
             [(update with-trust :book conj entry) :duplicate-reviewer-version]
             [(update with-trust :book conj (assoc entry :version other-version))
              :duplicate-key-across-versions]
             [(assoc-in with-trust [:book 0 :trust :receipts] [(receipt 3)]) :receipt-not-in-table]
             [(assoc with-trust :trust-seen []) :trust-key-not-seen]
             [(update with-trust :scheduled conj (key-at 1)) :scheduled-trust-key]
             [(assoc with-audit :scheduled []) :audit-key-not-scheduled]]]
      (is (= {:status :refused :reason reason} (record/valid? value))))))

(deftest reviewer-record-stays-in-the-closed-set
  (let [scan (closed-set/audit '[futon2.aif.wm.reviewer-record] nil)]
    (is (contains? (:namespaces scan) 'futon2.aif.wm.reviewer-record))
    (is (empty? (:edges scan)) (pr-str (:edges scan)))
    (is (empty? (:errors scan)) (pr-str (:errors scan)))))

(deftest saved-review-pair
  ;; LifecycleTrustChoice.missingReviewer, differentSeats and otherVersionUnchanged.
  (let [start (record/start-learning [])
        a (receipt 0)
        other-seat (assoc version :reviewer "second reviewer")
        b (assoc-in (receipt 1) [:judgment :judge] (:reviewer other-seat))
        first-only (record/learn-saved-review start version a options)
        first-trust (record/trust-for (:book first-only) version)
        both (record/learn-saved-review first-only other-seat b options)]
    (is (nil? (record/saved-review-call nil a)))
    (is (identical? start (record/learn-saved-review start nil a options)))
    (is (identical? both (record/learn-saved-review both nil :unread nil)))
    (is (= (check-call version a) (record/saved-review-call version a)))
    (is (true? (record/valid? both)))
    (is (= [version other-seat] (mapv :version (:book both))))
    (is (identical? first-trust (record/trust-for (:book both) version)))
    (is (= [b] (:receipts (record/trust-for (:book both) other-seat))))
    (doseq [bad [false {} (dissoc version :reviewer)
                 (assoc version :instructions-hash 0) (assoc version :extra true)]]
      (is (= {:status :refused :reason :invalid-reviewer-version}
             (record/saved-review-call bad a)))
      (let [result (record/learn-saved-review start bad a options)]
        (is (= :invalid-reviewer-version (:reason result)))
        (is (identical? start (:record result)))))
    (let [scheduled (record/start-learning [(key-at 0)])]
      (is (identical? scheduled (record/learn-saved-review scheduled version a options))))))

(deftest third-confirmation
  ;; LifecycleTrustChoice.Streak.recovery and thirdConfirmation. A tighter
  ;; rate certificate lets the third confirmation certify one thousandth.
  (let [settings (assoc options :n 210000 :epsilon 1/1800 :delta 1/9600
                        :delta-l 1/76800 :fuel 8)
        started (System/nanoTime)]
    (loop [i 0 s (record/start-learning [])]
      (if (= i 4)
        (prn :recovery-ms (quot (- (System/nanoTime) started) 1000000))
        (let [entry (receipt i (if (zero? i) :recorded-mismatch :passing-witness))
              after (record/learn-saved-review s version entry settings)]
          (is (nil? (:status after)) (pr-str (select-keys after [:status :reason :detail])))
          (when-not (:status after)
            (let [learned (record/trust-for (:book after) version)]
              (is (= (inc i) (count (:receipts learned))))
              (is (= (if (= i 3) 805/1000 800/1000)
                     (choice/read-agreement (record/learned learned))))
              (recur (inc i) after))))))))
