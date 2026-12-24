(ns futon2.aif.wm.lifecycle-answer-ledger
  "Offline fold of retained active-slot events into the request answer ledger.

  Round 2. Every active slot carries held UTF-8 bytes plus caller-authoritative
  site bindings {:click-id :run-id :slot :source-sha256}; the fold itself runs
  the accepted BUILD-1 decode-held-click against those independent expectations
  and uses the decoded value only at that run/site. Raw maps, nil, or scalars
  are not decoder authority. A run supplies a finite candidate→residual binding
  and an explicit numbering of legal candidate/truth outcomes; the answering
  site carries a separate typed :operator-receipt (request key, candidate,
  index) and :answer projection (same key, exact point), checked against that
  independent authority — never against a cell declared at issuance. A return
  issues a request key only; it does not predict a future reply or mint credit.
  Consume happens before issuance in the same slot; a key consumed anywhere in
  checked history — including an earlier slot of the same run — is a
  :duplicate-answer. No operator transport, upper learning, numeric carry, or
  live-field certification."
  (:require [futon2.aif.wm.lifecycle-click-record :as click]))

(def ^:private presence-fields [:answer :operator-receipt :credit :receipt :point])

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

(defn- valid-key? [k]
  (and (vector? k) (= 3 (count k))
       (integer? (nth k 0)) (integer? (nth k 1)) (string? (nth k 2))))

(defn- presence-shape
  "The keyword of the first present-but-malformed evidence field, else nil.
  Presence is `contains?`, never truthiness."
  [slot-event]
  (some (fn [f]
          (when (contains? slot-event f)
            (let [v (get slot-event f)]
              (case f
                :answer (when-not (and (kw-map? v)
                                       (valid-key? (:key v)) (vector? (:point v))) f)
                :operator-receipt (when-not (and (kw-map? v)
                                                 (valid-key? (:key v))
                                                 (string? (:candidate v))
                                                 (integer? (:index v))) f)
                :credit (when-not (number? v) f)
                :receipt (when-not (map? v) f)
                :point (when-not (vector? v) f)))))
        presence-fields))

(defn- decode-site
  "Checked ingestion: decode the held bytes against the independently expected
  site binding, at this run/site only."
  [run-index run-id slot slot-event]
  (let [{:keys [bytes expected]} slot-event]
    (cond
      (not (string? bytes))
      (refuse :missing-site-evidence run-index slot :bytes-not-held-utf8)

      (not (and (kw-map? expected)
                (string? (:click-id expected))
                (= run-id (:run-id expected))
                (= slot (:slot expected))
                (digest? (:source-sha256 expected))))
      (refuse :missing-site-evidence run-index slot :expected-site-binding)

      :else
      (let [r (click/decode-held-click bytes expected)]
        (if (= :ok (:status r))
          {:value (:value r)}
          (refuse :foreign-site-evidence run-index slot (:reason r)))))))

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
      (let [numbered (get numbering [(:candidate receipt) (:index receipt)] ::none)]
        (cond
          (= ::none numbered)
          (refuse :wrong-outside-point run-index slot :unnumbered-outcome)

          (not= numbered (:point answer))
          (refuse :wrong-outside-point run-index slot :point-mismatch)

          :else
          (-> state
              (update :pending disj k)
              (update :consumed conj k)))))))

(defn- fold-slot
  "Fold one slot event at its retained site. Returns updated state or refusal."
  [{:keys [run-index stop] :as ctx} state slot-event]
  (if-not (kw-map? slot-event)
    (refuse :malformed-slot run-index nil :slot-entry-not-map)
    (let [slot (:slot slot-event)]
      (cond
        (not (integer? slot))
        (refuse :malformed-slot run-index nil :slot-not-integer)

        (> slot stop)
        (if-let [bad (presence-shape slot-event)]
          (refuse :malformed-answer run-index slot bad)
          (if (some #(contains? slot-event %) presence-fields)
            (refuse :off-stop-answer run-index slot)
            (refuse :surplus-slot run-index slot)))

        :else
        (let [site (decode-site run-index (:run-id ctx) slot slot-event)]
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

(defn- candidate-map? [m]
  (and (map? m) (every? (fn [[k v]] (and (string? k) (string? v))) m)))

(defn- numbering-map? [m]
  (and (map? m)
       (every? (fn [[k v]]
                 (and (vector? k) (= 2 (count k))
                      (string? (nth k 0)) (integer? (nth k 1))
                      (vector? v)))
               m)))

(defn fold-answer-ledger
  "Fold retained active-slot events into the answer ledger.

  runs is a vector of {:run-index n :run-id id :stop s        ; s in {0,1}
                       :candidates {candidate -> residual-id}
                       :numbering {[candidate index] -> exact point}
                       :incoming-pending #{keys}
                       :slots [{:slot k :bytes utf8
                                :expected {:click-id .. :run-id id :slot k
                                           :source-sha256 ..}
                                :operator-receipt {:key [n k resid] :candidate c
                                                   :index i}   ; optional
                                :answer {:key [n k resid] :point cell} ; optional
                                :credit / :receipt / :point   ; absence evidence
                               } ..]}
  with exactly the active prefix of slots 0..stop. Returns
  {:status :ok :ledger [{:pending #{..} :consumed #{..}} per run]} or
  {:status :refused :reason .. :run .. :slot ..}."
  [runs]
  (if-not (and (vector? runs) (seq runs))
    (refuse :missing-runs nil nil)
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
            (let [{:keys [run-index run-id stop slots incoming-pending
                          candidates numbering]} run]
              (cond
                (not (and (integer? run-index) (= idx run-index)))
                (refuse :wrong-run-numbering run-index nil)

                (not (and (string? run-id) (seq run-id)))
                (refuse :missing-run-shape run-index nil :run-id)

                (not (#{0 1} stop))
                (refuse :bad-stop run-index nil)

                (not (set? incoming-pending))
                (refuse :missing-run-shape run-index nil :incoming-pending)

                (not (vector? slots))
                (refuse :missing-run-shape run-index nil :slots)

                (< (count slots) (inc stop))
                (refuse :missing-active-slot run-index (count slots))

                (not (candidate-map? candidates))
                (refuse :missing-run-shape run-index nil :candidates)

                (not (numbering-map? numbering))
                (refuse :missing-run-shape run-index nil :numbering)

                (not= incoming-pending (or prev-final #{}))
                (refuse :cleared-on-seam run-index nil)

                :else
                (let [ctx {:run-index run-index :run-id run-id :stop stop
                           :candidates candidates :numbering numbering}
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
                                         :consumed (:consumed result)}))))))))))))
