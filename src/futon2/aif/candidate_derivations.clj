(ns futon2.aif.candidate-derivations
  "B4 slice 2b: the P₀ carrier. For every candidate the scorer received,
  emit [:decision :selection-certificate :candidate-derivations <id>] with
  the THEOREM-draft P₀ field list, TRUTHFULLY for today's candidates, which
  are constructed for a pinned live target. Keep the payload's interpretation
  and construction receipts. Every field with no truthful value today
  is a typed absence map, never nil and never a placeholder.

  Provenance verdicts come from futon2.aif.cascade-equivalence/admissible-
  provenance? and normalization sha256s from its normalize; transition rows
  are the Lean-bound manifest/cascade-kernel at s₀. Nothing here reads the
  substrate, fires clicks, or writes data/."
  (:require [futon2.aif.cascade-equivalence :as ce]
            [futon2.aif.cascade-model-manifest :as m]))

(def p0-fields
  "Every field P₀ requires per candidate entry, checked by the tests."
  [:source-kind :source-id :source-revision :source-content-sha256
   :discovered-at :interpretation :construction :review-publication
   :admission :acceptance :locators :scope :normalized-cascade-sha256
   :transition-rows])

(defn- refusal? [x] (and (map? x) (contains? x :status)))

(defn s0-of
  "The recorded initial state from the certificate's token-belief-stage:
  the point mass of :continuation-belief when it is one ({state 1}), else
  nil (a mixture has no single kernel row; the entry then carries the typed
  absence :initial-state-not-a-point-mass)."
  [token-belief-stage]
  (let [cb (:continuation-belief token-belief-stage)]
    (when (and (map? cb) (= 1 (count cb))
               (= 1 (val (first cb))))
      (key (first cb)))))

(defn- transition-rows
  "cascadeKernel of the precedence at s₀ (W₀ item 5: the runtime row equals
  the Lean row). Typed absence when s₀ is missing or not a point mass, or
  the typed refusal when the precedence has an uninterpreted pattern."
  [candidate s0]
  (if (nil? s0)
    {:status :missing :reason :initial-state-not-a-point-mass}
    (let [k (m/cascade-kernel (get-in candidate [:id :precedence]) s0)]
      (if (refusal? k) k k))))

(defn- entry
  "One candidate's P₀ entry, built from the candidate map itself (the shape
  at [:decision :selection-certificate :candidates], whose payload sits
  under :id, including its :construction-receipt)
  plus whatever the caller can truthfully supply."
  [candidate s0 opts]
  (let [id (get-in candidate [:id :id])
        target (get-in candidate [:id :target])
        target-source (or (get-in candidate [:id :target-source])
                          (get-in opts [:target-sources target])
                          {:status :missing :reason :live-target-source-not-carried})
        base {:source-kind :live-field
              :source-id id
              :source-revision (or (:revision target-source) (:sha target-source)
                                   {:status :missing :reason :live-target-revision-not-carried})
              :source-content-sha256 (or (:sha256 target-source)
                                         {:status :missing :reason :live-target-sha-not-carried})
              :candidate-payload-sha256 (ce/canonical-sha256 (:id candidate))
              ;; CERT-S v1 §3, corrected 2026-09-24: the payload is hashed
              ;; as read, plain canonical EDN — no symbol/string
              ;; normalisation, no special case (the record holds no
              ;; symbol-typed :target; that claim was withdrawn).
              :payload-canonicalisation
              {:form :cert-s-v1-canonical-edn
               :note "same candidate iff [:id :id] and :candidate-payload-sha256 agree"}
              :discovered-at {:status :missing
                              :reason :discovery-time-not-recorded}
              :interpretation (or (get-in candidate [:id :interpretation-receipt])
                                  {:status :missing :reason :interpretation-receipt-not-carried})
              :construction
              (or (get-in candidate [:id :construction-receipt])
                  {:status :missing :reason :construction-receipt-not-carried})
              :review-publication {:status :missing
                                   :reason :live-candidate-review-not-carried}
              :admission {:kind :live-field-construction :admitted-by :war-machine-judge}
              :acceptance {:status :missing
                           :reason :cascade-source-not-live-acceptance-authority}
              :locators (or (get-in candidate [:id :observation-locators])
                            {:status :missing :reason :locators-not-carried-on-candidate})
              :scope {:status :missing :reason :feasible-scope-not-declared}
              :normalized-cascade-sha256
              (let [n (ce/normalize candidate)]
                (if (:status n) n (:normalized-cascade-sha256 n)))
              :transition-rows (transition-rows candidate s0)}
        e (merge base (get-in opts [:authored id]))
        v (ce/admissible-provenance? e)
        admitted? (:admissible v)]
    (cond-> e
      :always (assoc :status (if admitted? :admitted :inadmissible))
      (not admitted?) (assoc :offending-path (:path v)
                             :offending-kind (:kind v)))))

(defn derivations
  "The P₀ carrier map keyed by the exact candidate id used in :candidates.
  CANDIDATES is the list at [:decision :selection-certificate :candidates].
  S0 is the initial token state (a set), typically (s0-of token-belief-stage).
  OPTS: {:target-sources {target {:revision :sha256 :path}}} supplies the
  pinned live mission head when the candidate did not carry it directly;
  {:authored {id fields}} lets the B4 authoring lane override fields
  with real chains — the merged entry is still judged by
  admissible-provenance?, never self-declared admitted. {:actions [action…]}
  (the selection's argmax actions) is checked against the candidate ids.

  Bijectivity (B4 condition 5): the key set must equal the candidates' id
  set and every action id must be one of them; otherwise the typed refusal
  {:status :refused :kind :candidate-id-mismatch …} — never a partial map."
  ([candidates s0] (derivations candidates s0 nil))
  ([candidates s0 opts]
   (let [cand-ids (mapv #(get-in % [:id :id]) candidates)]
     (if (or (some nil? cand-ids) (not (apply distinct? (vec cand-ids))))
       {:status :refused :kind :candidate-id-mismatch
        :reason :candidate-ids-absent-or-not-unique :ids cand-ids}
       (let [id-set (set cand-ids)
             action-ids (into #{} (keep #(get-in % [:id])) (:actions opts))]
         (if (not (every? id-set action-ids))
           {:status :refused :kind :candidate-id-mismatch
            :reason :action-id-not-in-candidates
            :unmatched (vec (sort (remove id-set action-ids)))}
           ;; CERT-S v1 §2 :candidate-payload-drift (correction 2026-09-24:
           ;; the exemplar's symbol/string claim was withdrawn — the refusal
           ;; stands on its own merits for any future drift): the same id
           ;; carrying differing canonical payload hashes across the
           ;; sections the carrier can see (:candidates and the :actions it
           ;; is passed). The whole carrier refuses, with the hashes per
           ;; section (BJ-1).
           (let [hashes (merge-with merge
                         (into {} (map (fn [c] [(get-in c [:id :id])
                                                {:candidates (ce/canonical-sha256 (:id c))}]))
                               candidates)
                         (into {} (map-indexed (fn [i a] [(get-in a [:id])
                                                          {(keyword (str "action-" i)) (ce/canonical-sha256 a)}]))
                               (vec (:actions opts))))]
             (if-let [drift (some (fn [[id sections]]
                                    (when (< 1 (count (distinct (vals sections))))
                                      {:id id :hashes sections}))
                                  hashes)]
               {:status :refused :kind :candidate-payload-drift
                :id (:id drift) :hashes (:hashes drift)}
               (into {} (map (fn [c] [(get-in c [:id :id]) (entry c s0 opts)]))
                     candidates)))))))))
