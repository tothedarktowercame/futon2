(ns futon2.aif.enactment-habit
  "E, the cascade habit prior, counted from Clause C enactment records
   (PROOF-2a hole H-E; counting rule: holes/labs/wm-contract/proof2/packets/
   H-E-D.md §3, futon2 69bfd1ab).

   One enactment record adds at most one count, to its candidate's policy key,
   and only when the W_c verdict passes. Attempts are trials of their
   pattern's theta (clause 5), not of E. The W_c verdict is input data: the
   vector of failure strings futon3c's exemplar proof2a_check.clj `check-c`
   returns, empty meaning pass. This namespace neither re-implements W_c nor
   reads G_c. Under X_c(d), once the checker reads G_c, its verdict on
   click-001 becomes a fail (the grain attempt names an :artifact check, not a
   G_c pass); the fold needs no change for that.

   Pure: no file, store or data/ access."
  (:require [futon2.aif.cascade-prior :as prior]
            [futon2.aif.load-identity :as load-identity]
            [futon2.aif.policy-prefix-admission :as prefix-admission]))

(load-identity/register! *ns* *file*)

(def basis :wm/enactment-habit-v1)

(defn- refused [reason detail]
  {:status :refused :reason reason :detail detail})

(defn- replay-precedences [replay candidate]
  (->> (:replays replay)
       (filter #(= candidate (:candidate %)))
       (mapcat :constructed)
       (keep :precedence)
       distinct
       vec))

(defn policy-key-for
  "The cascade-prior policy key of the enactment's candidate, joined by
   candidate id: :mission from the click's candidate derivation :target,
   :shown from the constructor replay's :precedence, :semilattice {}.

   Typed absences stay absences (H-E-D §1): the :target slot names an instance
   when the target is below the mission (A1, taken as the live seam's
   policy-view takes it); the click carries no precedence (A2, read from the
   replay); no reader maps the click's containment and co-application edges
   to :semilattice (A3, {} as policy-view defaults). A missing slot refuses
   with a typed reason; no field is proposed."
  [enactment click replay]
  (let [candidate (:candidate enactment)
        derivation (get-in click [:decision :selection-certificate
                                  :candidate-derivations candidate])
        precedences (replay-precedences replay candidate)
        action (get-in click [:decision :action])
        reading? (and (map? (:precedence action)) (= candidate (:id action)))
        recorded-key (get-in click [:selection-event :policy-key])
        recorded-reading? (and (vector? recorded-key)
                               (= :wm/reading-policy-v1 (first recorded-key))
                               (= candidate (nth recorded-key 2 nil)))]
    (cond
      (nil? candidate) (refused :enactment-names-no-candidate {})
      ;; A reading policy's history identity is its own structural key, the
      ;; one prefix admission, the history census and selection read.
      reading?
      (or (prefix-admission/reading-policy-key action)
          (refused :reading-policy-key-refused {:candidate candidate}))
      recorded-reading?
      recorded-key
      (nil? derivation) (refused :candidate-not-in-click {:candidate candidate})
      (nil? (:target derivation)) (refused :target-absent {:candidate candidate})
      (not= 1 (count precedences))
      (refused :precedence-absent {:candidate candidate
                                   :distinct-precedences (count precedences)})
      :else
      (or (prior/policy-key {:mission (:target derivation)
                             :shown (first precedences)
                             :semilattice {}})
          (refused :no-policy-identity {:candidate candidate})))))

(defn- reading-key? [key]
  (and (vector? key) (= :wm/reading-policy-v1 (first key))))

(defn- key->view [[_ mission shown semilattice :as key]]
  (if (reading-key? key)
    {:reading-policy-key key}
    {:mission mission :shown shown :semilattice semilattice}))

(defn- key-patterns
  "The patterns a policy KEY names: a reading key's arrangement nodes, an
  interpreted key's shown precedence."
  [key]
  (if (reading-key? key)
    (set (map second (get-in key [3 :nodes])))
    (set (nth key 2))))

(defn- wc-pass? [wc-verdict]
  (and (vector? wc-verdict) (empty? wc-verdict)))

(defn counts?
  "Lean Proof2.EnactmentHabit.Record.counts (mathlib4 bc5bb5bf7d; Joe,
   2026-11-30): operator rejection counts nothing; operator acceptance counts
   whatever the checker said; with no operator answer, only a W_c pass
   together with an independently logged use counts. OPERATOR-ANSWER is
   :accepted, :rejected, or anything else for no answer (a typed absence
   included); USE-LOGGED counts only when it is exactly true."
  [wc-verdict operator-answer use-logged]
  (case operator-answer
    :rejected false
    :accepted true
    (and (wc-pass? wc-verdict) (true? use-logged))))

(defn increment
  "One enactment record -> one increment receipt (H-E-D §3 table, revised to
   the Lean rule `counts?`). `identity` is policy-key-for's result;
   `wc-verdict` is check-c's vector of failure strings; REVIEW is
   {:operator-answer :use-logged} (absent means no answer and no logged use).
   An attempt at a pattern outside the candidate refuses; otherwise :delta is
   1 exactly when `counts?` holds. A W_c pass alone, with no operator answer
   and no logged use, counts 0 (until 2026-12-07 it counted 1). The verdict's
   failures or typed absence, the answer and the use flag ride on the receipt."
  ([enactment identity wc-verdict] (increment enactment identity wc-verdict nil))
  ([enactment identity wc-verdict {:keys [operator-answer use-logged]}]
  (let [record-id [(:click enactment) (:candidate enactment)]
        attempts (:attempts enactment)
        in-candidate (when (vector? identity) (key-patterns identity))
        outside (when in-candidate
                  (vec (distinct (remove in-candidate (map :pattern attempts)))))]
    (cond
      (not (vector? identity)) identity
      (seq outside)
      (assoc (refused :attempt-outside-candidate {:record-id record-id})
             :outside outside)
      :else
      (cond-> {:record-id record-id
               :delta (if (counts? wc-verdict operator-answer use-logged) 1 0)
               :review {:operator-answer (if (#{:accepted :rejected} operator-answer)
                                           operator-answer :none)
                        :use-logged (true? use-logged)}
               :policy-key identity
               :attempts (count attempts)
               :deviations (mapv :kind (get-in enactment [:conformance :deviations]))
               :basis basis}
        ;; a map verdict is check-c's typed non-verdict (e.g. {:status
        ;; :join-unverifiable}, futon3c 4bc95005): counted 0, its status kept;
        ;; anything else is no verdict at all
        (not (vector? wc-verdict)) (assoc :wc-verdict (if (and (map? wc-verdict) (keyword? (:status wc-verdict)))
                                                         (select-keys wc-verdict [:status])
                                                         {:status :absent}))
        (and (vector? wc-verdict) (seq wc-verdict)) (assoc :wc-failures wc-verdict))))))

(defn fold
  "Apply increment receipts to a cascade-prior state. A :delta 1 receipt
   counts once per :record-id; a later one with the same id is listed under
   :duplicates and not counted. :delta 0 and refused receipts count nothing.
   Counted records are kept under :enactment-records (record-id -> receipt)."
  [state receipts]
  (reduce
   (fn [st {:keys [record-id delta policy-key] :as receipt}]
     (cond
       (not= 1 delta) st
       (contains? (:enactment-records st) record-id)
       (update st :duplicates (fnil conj [])
               {:record-id record-id
                :duplicate-of (get-in st [:enactment-records record-id])})
       :else
       (-> (prior/observe-policy st (key->view policy-key))
           (assoc-in [:enactment-records record-id] receipt))))
   (prior/coerce-state state)
   receipts))

(defn masses
  "E over a menu of policy keys, by cascade-prior/habit-masses."
  [state keys]
  (prior/habit-masses state (mapv key->view keys)))
