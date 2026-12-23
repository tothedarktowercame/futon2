(ns futon2.aif.wm.lifecycle-answer-ledger
  "Offline fold of retained active-slot events into the request answer ledger.

  (fold-answer-ledger runs) admits an outside answer at most once, only for
  the exact key [run-index slot-index residual-id] at which its request was
  issued by a BUILD-1 decoded operator return, only while that key is still
  pending, only against the declared numbered point recorded at issuance, and
  never in a slot that reads or resolves the same residual. Consume happens
  before any issuance in the same slot. The numbered outside value is part of
  checking the answer, not a separate producer. No operator transport, upper
  learning, numeric carry, or live-field certification.")

(defn- refuse
  ([reason run slot] (refuse reason run slot nil))
  ([reason run slot detail]
   (cond-> {:status :refused :reason reason :run run :slot slot}
     (some? detail) (assoc :detail detail))))

(defn- issued-residual
  "Residual id of the operator request issued by a BUILD-1 decoded return,
  if this slot's decoded click is an operator return."
  [decoded]
  (when (and (map? decoded)
             (= :operator-return (get-in decoded [:outcome :tag])))
    (get-in decoded [:selected-action :residual-id])))

(defn- read-residual
  "Residual observed or resolved by this slot's decoded click, if any."
  [decoded]
  (when (map? decoded)
    (let [{:keys [tag residual-id]} (:outcome decoded)]
      (when (#{:residual-observed :residual-resolved} tag)
        residual-id))))

(defn- valid-key? [k]
  (and (vector? k) (= 3 (count k))))

(defn- fold-slot
  "Fold one slot event. Returns updated state or a refusal map."
  [{:keys [run-index stop]} state {:keys [slot decoded answer point credit receipt]}]
  (let [active? (and (integer? slot) (<= 0 slot stop))
        own-residual (issued-residual decoded)
        own-key (when own-residual [run-index slot own-residual])]
    (cond
      (not active?)
      (if (or answer (some? credit) (some? receipt))
        (refuse :off-stop-answer run-index slot)
        (refuse :surplus-slot run-index slot))

      (and (nil? answer) (or (some? credit) (some? receipt)))
      (refuse :credit-without-answer run-index slot)

      :else
      (let [{:keys [pending consumed issued]} state
            [state' refusal]
            (if (nil? answer)
              [state nil]
              (let [k (:key answer)]
                (cond
                  (not (valid-key? k))
                  [nil (refuse :wrong-request run-index slot :malformed-key)]

                  (contains? consumed k)
                  [nil (refuse :duplicate-answer run-index slot)]

                  (not (contains? issued k))
                  [nil (refuse :wrong-request run-index slot
                               (if (= k own-key) :not-yet-pending :never-issued))]

                  (not (contains? pending k))
                  [nil (refuse :wrong-request run-index slot :not-pending)]

                  (= (read-residual decoded) (nth k 2))
                  [nil (refuse :same-residual-reading run-index slot)]

                  (or (not (vector? (:point answer)))
                      (not= (get issued k) (:point answer)))
                  [nil (refuse :wrong-outside-point run-index slot)]

                  :else
                  [{:pending (disj pending k)
                    :consumed (conj consumed k)
                    :issued issued}
                   nil])))]
        (cond
          refusal refusal

          own-key
          (if (vector? point)
            (-> state'
                (update :issued assoc own-key point)
                (update :pending conj own-key))
            (refuse :missing-declared-point run-index slot))

          :else state')))))

(defn fold-answer-ledger
  "Fold retained active-slot events into the answer ledger.

  runs is a vector of {:run-index n :stop s
                       :slots [{:slot k :decoded <BUILD-1 :value or nil>
                                :point <declared reply cell, on issuing slots>
                                :answer <optional {:key [run slot residual]
                                                   :point cell}>} ..]
                       :incoming-pending #{keys}}.
  Returns {:status :ok :ledger [{:pending #{..} :consumed #{..}} per run]}
  or {:status :refused :reason .. :run .. :slot ..}."
  [runs]
  (if-not (and (vector? runs) (seq runs))
    (refuse :missing-runs nil nil)
    (loop [idx 0
           prev-final nil
           issued {}
           consumed #{}
           ledger []]
      (if (= idx (count runs))
        {:status :ok :ledger ledger}
        (let [{:keys [run-index stop slots incoming-pending]} (nth runs idx)]
          (cond
            (not (and (integer? run-index) (= idx run-index)))
            (refuse :wrong-run-numbering run-index nil)

            (not (and (integer? stop) (not (neg? stop))
                      (set? incoming-pending) (vector? slots)))
            (refuse :missing-run-shape run-index nil)

            (not= incoming-pending (or prev-final #{}))
            (refuse :cleared-on-seam run-index nil)

            :else
            (let [ctx {:run-index run-index :stop stop}
                  result (loop [sidx 0
                                state {:pending incoming-pending
                                       :consumed consumed
                                       :issued issued}]
                           (if (= sidx (count slots))
                             state
                             (let [{:keys [slot] :as slot-event} (nth slots sidx)]
                               (if (not= slot sidx)
                                 (refuse :wrong-slot-numbering run-index slot)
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
                                     :consumed (:consumed result)}))))))))))
