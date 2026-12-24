(ns futon2.aif.wm.lifecycle-answer-ledger
  "Offline fold of retained active-slot events into the request answer ledger.

  Round 3. One argument {:history-authority manifest :runs runs}. The manifest
  is a separately obtained, caller-trusted, immutable history manifest keyed by
  contiguous numeric history indices; each entry pins the run identity, the
  finite candidate->residual binding, the complete injective outcomeNumbering
  [candidate,:holds/:fails] -> exact integer slot (image precisely 0..2m-1),
  and the per-slot expected click/run/slot/SHA — separately from the runs'
  actual slot bytes. No trusted numbering, site, or identity data is sourced
  from the runs. Reused run identity or replayed retained click/site across
  history indices is refused before any fold. Each active slot's held UTF-8
  bytes are decoded with the accepted BUILD-1 decode-held-click against the
  manifest's independent expected tuple, at that history index and site only.
  The canonical exact point encoding is the authority's nonneg integer slot.
  The answering site carries a typed :operator-receipt {:key :candidate :truth}
  and a separate :answer projection {:key :point}; the expected point is
  derived from the independent table and compared with the projection. A
  return issues a request key only. Consume happens before issuance in the
  same slot; a key consumed anywhere in checked history — including an earlier
  slot of the same run — is a :duplicate-answer. This checks what the receipt
  says, not whether the operator's claim about the world is correct. No
  operator transport, upper learning, numeric carry, or live-field
  certification."
  (:require [clojure.string :as str]
            [futon2.aif.wm.lifecycle-click-record :as click]))

(def ^:private presence-fields [:answer :operator-receipt :credit :receipt :point])
(def ^:private run-authority-fields [:candidates :numbering])
(def ^:private truths #{:holds :fails})

(defn- refuse
  ([reason run slot] (refuse reason run slot nil))
  ([reason run slot detail]
   (cond-> {:status :refused :reason reason :run run :slot slot}
     (some? detail) (assoc :detail detail))))

(defn- kw-map?
  "An ordinary data map with keyword keys; checked before any keyword lookup
  so hostile comparators cannot throw inside destructuring."
  [x]
  (and (map? x) (every? keyword? (keys x))))

(defn- digest? [x]
  (and (string? x) (boolean (re-matches #"[0-9a-f]{64}" x))))

(defn- named?
  "Exactly the accepted BUILD-1 identifier rule: a nonblank string. No
  trimming or normalization."
  [x]
  (and (string? x) (not (str/blank? x))))

(defn- valid-key? [k]
  (and (vector? k) (= 3 (count k))
       (integer? (nth k 0)) (integer? (nth k 1)) (string? (nth k 2))))

(defn- presence-shape
  "The keyword of the first present-but-malformed evidence field, else nil.
  Presence is `contains?`, never truthiness. The exact point is the
  authority's nonneg integer slot."
  [slot-event]
  (some (fn [f]
          (when (contains? slot-event f)
            (let [v (get slot-event f)]
              (case f
                :answer (when-not (and (kw-map? v)
                                       (valid-key? (:key v))
                                       (integer? (:point v))
                                       (not (neg? (:point v)))) f)
                :operator-receipt (when-not (and (kw-map? v)
                                                 (valid-key? (:key v))
                                                 (string? (:candidate v))
                                                 (truths (:truth v))) f)
                :credit (when-not (number? v) f)
                :receipt (when-not (map? v) f)
                :point (when-not (and (integer? v) (not (neg? v))) f)))))
        presence-fields))

;; --- Manifest authority validation ---

(defn- candidate-map? [m]
  (and (map? m) (seq m)
       (every? (fn [[k v]] (and (string? k) (string? v))) m)))

(defn- numbering-map?
  "Complete injective outcomeNumbering: keys exactly candidates x {:holds,
  :fails}, image precisely 0..2m-1. Set/range comparisons only — no
  iteration-order guessing."
  [m candidates]
  (and (map? m)
       (let [cs (set (keys candidates))
             want-keys (set (for [c cs t truths] [c t]))
             vals-set (set (vals m))
             n (* 2 (count cs))]
         (and (= want-keys (set (keys m)))
              (= n (count m))
              (= vals-set (set (range n)))
              (every? (fn [[k v]]
                        (and (vector? k) (= 2 (count k)) (integer? v)))
                      m)))))

(defn- expected-site? [e run-id slot]
  (and (kw-map? e)
       (named? (:click-id e))
       (= run-id (:run-id e))
       (= slot (:slot e))
       (digest? (:source-sha256 e))))

(defn- row-shape-error
  "Detail keyword of the first shape problem in manifest row e, else nil.
  Checked before any keyword lookup on untrusted data."
  [e]
  (cond
    (not (kw-map? e)) :manifest-row
    (not (named? (:run-id e))) :run-id
    (not (candidate-map? (:candidates e))) :candidates
    (not (numbering-map? (:numbering e) (:candidates e))) :numbering
    (not (vector? (:sites e))) :sites
    ;; Intrinsic expected-tuple validation (same validator as the run loop,
    ;; identical domain) completes here, before any uniqueness scan: a
    ;; nonempty click identity, agreement with the row's run identity and the
    ;; site's own position, and a digest-shaped SHA.
    (not (every? (fn [[k s]] (expected-site? s (:run-id e) k))
                 (map-indexed vector (:sites e)))) :sites
    :else nil))

(defn- reused-run-id-refusal
  "First index introducing a duplicate run identity, over validated rows."
  [rows]
  (loop [i 0 seen #{}]
    (when (< i (count rows))
      (let [rid (:run-id (nth rows i))]
        (if (contains? seen rid)
          (refuse :reused-run-identity i nil)
          (recur (inc i) (conj seen rid)))))))

(defn- replayed-site-refusal
  "First run/slot introducing a duplicate click identity across the whole
  manifest — including duplicates within a single row — over validated rows."
  [rows]
  (loop [i 0 seen #{}]
    (when (< i (count rows))
      (let [sites (:sites (nth rows i))
            step (loop [k 0 seen seen]
                   (if (= k (count sites))
                     seen
                     (let [cid (:click-id (nth sites k))]
                       (if (contains? seen cid)
                         (refuse :replayed-history-site i k)
                         (recur (inc k) (conj seen cid))))))]
        (if (:status step)
          step
          (recur (inc i) step))))))

(defn- validate-authority
  "Preflight the manifest: one pass finishing domain/shape checking per row
  (with the offending row's index and detail) before any uniqueness scan, so
  malformed rows never reach a keyword lookup or sequence walk. Returns nil
  or a refusal."
  [manifest n]
  (cond
    (not (map? manifest))
    (refuse :missing-authority nil nil :history-indices)

    (not= (set (keys manifest)) (set (range n)))
    (refuse :missing-authority nil nil :history-indices)

    :else
    (let [rows (mapv #(get manifest %) (range n))]
      (if-let [bad (first (keep-indexed
                           (fn [i e]
                             (when-let [d (row-shape-error e)] [i d]))
                           rows))]
        (refuse :missing-authority (first bad) nil (second bad))
        (or (reused-run-id-refusal rows)
            (replayed-site-refusal rows))))))

(defn- decode-site
  "Checked ingestion: decode the held bytes against the manifest's independent
  expected tuple, at this history index and site only."
  [run-index slot bytes expected]
  (cond
    (not (string? bytes))
    (refuse :missing-site-evidence run-index slot :bytes-not-held-utf8)

    :else
    (let [r (click/decode-held-click bytes expected)]
      (if (= :ok (:status r))
        {:value (:value r)}
        (refuse :foreign-site-evidence run-index slot (:reason r))))))

(defn- issued-residual
  "Residual id of the operator request issued by a decoded return, if any."
  [decoded]
  (when (and (= :operator-return (get-in decoded [:outcome :tag]))
             (string? (get-in decoded [:selected-action :residual-id])))
    (get-in decoded [:selected-action :residual-id])))

(defn- read-residual
  "Residual observed or resolved by this slot's decoded click, if any."
  [decoded]
  (let [{:keys [tag residual-id]} (:outcome decoded)]
    (when (#{:residual-observed :residual-resolved} tag)
      residual-id)))

(defn- fold-answer
  "Check a paired operator-receipt/answer against the independent authority.
  Returns updated state or a refusal."
  [{:keys [run-index candidates numbering]} state dec-val own-key slot answer receipt]
  (let [k (:key answer)]
    (cond
      (not= k (:key receipt))
      (refuse :unpaired-answer-evidence run-index slot :key-mismatch)

      (contains? (:consumed state) k)
      (refuse :duplicate-answer run-index slot)

      (not (contains? (:issued state) k))
      (refuse :wrong-request run-index slot
              (if (= k own-key) :not-yet-pending :never-issued))

      (not (contains? (:pending state) k))
      (refuse :wrong-request run-index slot :not-pending)

      (= (read-residual dec-val) (nth k 2))
      (refuse :same-residual-reading run-index slot)

      (not= (get candidates (:candidate receipt)) (nth k 2))
      (refuse :wrong-candidate run-index slot)

      :else
      (let [numbered (get numbering [(:candidate receipt) (:truth receipt)] ::none)]
        (if (= numbered (:point answer))
          (-> state
              (update :pending disj k)
              (update :consumed conj k))
          (refuse :wrong-outside-point run-index slot
                  (if (= ::none numbered) :unnumbered-outcome :point-mismatch)))))))

(defn- fold-slot
  "Fold one slot event at its retained site. Returns updated state or refusal."
  [{:keys [run-index stop] :as ctx} state slot-event]
  (if-not (kw-map? slot-event)
    (refuse :malformed-slot run-index nil :slot-entry-not-map)
    (let [slot (:slot slot-event)]
      (cond
        (not (integer? slot))
        (refuse :malformed-slot run-index nil :slot-not-integer)

        (contains? slot-event :expected)
        (refuse :forged-run-authority run-index slot :expected)

        (> slot stop)
        (if-let [bad (presence-shape slot-event)]
          (refuse :malformed-answer run-index slot bad)
          (if (some #(contains? slot-event %) presence-fields)
            (refuse :off-stop-answer run-index slot)
            (refuse :surplus-slot run-index slot)))

        :else
        (let [site (decode-site run-index slot (:bytes slot-event)
                                (nth (:sites ctx) slot))]
          (if (:status site)
            site
            (let [dec-val (:value site)
                  own-residual (issued-residual dec-val)
                  own-key (when own-residual [run-index slot own-residual])
                  bad (presence-shape slot-event)
                  answer? (contains? slot-event :answer)
                  receipt? (contains? slot-event :operator-receipt)
                  bare (some #(contains? slot-event %) [:credit :receipt :point])]
              (cond
                bad
                (refuse :malformed-answer run-index slot bad)

                (and bare (not (and answer? receipt?)))
                (refuse :credit-without-answer run-index slot)

                (not= answer? receipt?)
                (refuse :unpaired-answer-evidence run-index slot
                        (if answer? :answer-without-receipt :receipt-without-answer))

                :else
                (let [step (if answer?
                             (fold-answer ctx state dec-val own-key slot
                                          (:answer slot-event)
                                          (:operator-receipt slot-event))
                             state)]
                  (if (:status step)
                    step
                    (if own-key
                      (-> step
                          (update :pending conj own-key)
                          (update :issued conj own-key))
                      step)))))))))))

(defn fold-answer-ledger
  "Fold retained active-slot events into the answer ledger.

  {:history-authority {i {:run-id id
                          :candidates {candidate -> residual-id}
                          :numbering {[candidate truth] -> exact integer slot}
                          :sites [{:click-id .. :run-id id :slot k
                                   :source-sha256 ..} ..]}}
   :runs [{:run-index i :run-id id :stop s (s in {0,1})
           :incoming-pending #{keys}
           :slots [{:slot k :bytes utf8
                    :operator-receipt {:key [i k resid] :candidate c :truth t}
                    :answer {:key .. :point exact-integer}
                    :credit / :receipt / :point   ; absence evidence
                   } ..]} ..]}
  Returns {:status :ok :ledger [{:pending #{..} :consumed #{..}} per run]} or
  {:status :refused :reason .. :run .. :slot ..}."
  [arg]
  (if-not (and (kw-map? arg) (vector? (:runs arg)) (seq (:runs arg)))
    (refuse :missing-runs nil nil)
    (let [runs (:runs arg)
          history-authority (:history-authority arg)]
      (or (validate-authority history-authority (count runs))
        (loop [idx 0
               prev-final nil
               issued #{}
               consumed #{}
               ledger []]
          (if (= idx (count runs))
            {:status :ok :ledger ledger}
            (let [run (nth runs idx)]
              (if-not (kw-map? run)
                (refuse :malformed-run nil nil)
                (let [{:keys [run-index run-id stop slots incoming-pending]} run
                      entry (get history-authority idx)]
                  (cond
                    (some #(contains? run %) run-authority-fields)
                    (refuse :forged-run-authority run-index nil
                            (some #(when (contains? run %) %)
                                  run-authority-fields))

                    (not (and (integer? run-index) (= idx run-index)))
                    (refuse :wrong-run-numbering run-index nil)

                    (not= run-id (:run-id entry))
                    (refuse :foreign-history-run run-index nil)

                    (not (#{0 1} stop))
                    (refuse :bad-stop run-index nil)

                    (not (set? incoming-pending))
                    (refuse :missing-run-shape run-index nil :incoming-pending)

                    (not (vector? slots))
                    (refuse :missing-run-shape run-index nil :slots)

                    (< (count slots) (inc stop))
                    (refuse :missing-active-slot run-index (count slots))

                    (not (and (vector? (:sites entry))
                              (= (inc stop) (count (:sites entry)))
                              (every? true?
                                      (map (fn [e k] (expected-site? e run-id k))
                                           (:sites entry) (range)))))
                    (refuse :missing-authority run-index nil :sites)

                    (not= incoming-pending (or prev-final #{}))
                    (refuse :cleared-on-seam run-index nil)

                    :else
                    (let [ctx {:run-index run-index :run-id run-id :stop stop
                               :candidates (:candidates entry)
                               :numbering (:numbering entry)
                               :sites (:sites entry)}
                          result (loop [sidx 0
                                        state {:pending incoming-pending
                                               :consumed consumed
                                               :issued issued}]
                                   (if (= sidx (count slots))
                                     state
                                     (let [slot-event (nth slots sidx)]
                                       (if (and (kw-map? slot-event)
                                                (integer? (:slot slot-event))
                                                (<= (:slot slot-event) stop)
                                                (not= sidx (:slot slot-event)))
                                         (refuse :wrong-slot-numbering run-index
                                                 (:slot slot-event))
                                         (let [out (fold-slot ctx state slot-event)]
                                           (if (:status out)
                                             out
                                             (recur (inc sidx) out)))))))]
                      (if (:status result)
                        result
                        (recur (inc idx)
                               (:pending result)
                               (:issued result)
                               (:consumed result)
                               (conj ledger {:pending (:pending result)
                                             :consumed (:consumed result)}))))))))))))))
