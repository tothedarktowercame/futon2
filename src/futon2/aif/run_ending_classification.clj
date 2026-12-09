(ns futon2.aif.run-ending-classification
  "Pure, record-only classification of an attempt's ending."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.close-retention :as retention]
            [futon2.aif.focus-receipt :as focus-receipt]
            [futon2.aif.load-identity :as load-identity]
            [futon2.aif.stop-line :as stop-line]))

(load-identity/register! *ns* *file*)

(def resource "wm/run-ending-classification-v1.edn")
(defn declaration [] (edn/read-string (slurp (io/resource resource))))
(defn- refuse! [kind & [detail]]
  (throw (ex-info "Run-ending classification refused"
                  (merge {:run-ending-classification/refusal kind} detail))))

(defn- validate-declaration! [d]
  (when-not (and (= {:schema :wm/run-ending-classification-declaration-v1
                     :kernel/id :wm/run-ending-classification-kernel-v1
                     :mode :record-only}
                    (select-keys d [:schema :kernel/id :mode]))
                 (= #{:outcome :grounded? :grounded-commit :artifact-only? :failure-kind :occurrence
                      :route-attestation :route-attestation-ref}
                    (set (:close-judgment-keys d))))
    (refuse! :unsupported-version))
  d)

(defn projection [judgment d]
  (select-keys judgment (:close-judgment-keys (validate-declaration! d))))

(defn projection-digest [judgment d]
  (identity/digest (projection judgment d)))

(defn- validate-digest! [expected value kind]
  (when (and expected (not= expected (identity/digest value)))
    (refuse! :digest-drift {:source kind :expected expected
                            :actual (identity/digest value)})))

(defn- close-judgment [close]
  (if (= :closed (:checkpoint/type close))
    (get-in close [:payload :judgment])
    close))

(defn- identity-data [close occurrence]
  (let [event? (= :closed (:checkpoint/type close))
        event-id (when event? {:cohort/id (:cohort/id close) :attempt/id (:attempt/id close)})]
    (when occurrence (retention/validate-occurrence occurrence))
    (when (and event-id occurrence
               ;; Occurrences record the cohort as (str keyword), e.g.
               ;; ":wm-contract-machinery-69-v1"; accept that and the bare name.
               (or (not (contains? #{(name (:cohort/id close)) (str (:cohort/id close))}
                                   (:cohort/id occurrence)))
                   (not= (:attempt/id close) (:attempt/id occurrence))))
      (refuse! :identity-mismatch))
    {:close event-id
     :occurrence (when occurrence
                   (select-keys occurrence [:schema :run/id :cohort/id :attempt/id
                                            :transition/id :action/id :action/value-sha256]))}))

(defn- qualifying-increments [route]
  (filterv #(and (= :matched (:status %))
                 (= :increment (get-in % [:criterion :kind]))
                 (not= :may-not (:valence %))
                 (= :present (get-in % [:attestation :status])))
           (:increments route)))

(defn- focus-receipt-absence
  "The caller's named absence of a focus receipt (shot 5, S1 part 3e): a map
  {:status :not-applicable :reason <keyword>}, written as :sources
  :focus-receipt in place of the generic absence. Anything else supplied
  under the key, or an absence beside a focus receipt, is refused: such a
  caller is wrong about what it has."
  [focus-receipt absence]
  (when (some? absence)
    (when focus-receipt
      (refuse! :focus-receipt-and-absence-both-supplied))
    (when-not (and (map? absence)
                   (= :not-applicable (:status absence))
                   (keyword? (:reason absence)))
      (refuse! :malformed-focus-receipt-absence {:focus-receipt-absence absence}))
    (select-keys absence [:status :reason])))

(defn- classify* [{:keys [close occurrence route-attestation focus-receipt outer-selection
                           expected-digests declaration] :as input}]
  (let [d (validate-declaration! (or declaration (futon2.aif.run-ending-classification/declaration)))
        judgment (close-judgment close)
        _ (when-not (map? judgment) (refuse! :malformed-close))
        _ (when (some #(= :wm/run-ending-classification-receipt-v1
                           (reduce-kv (fn [_ k v]
                                        (when (= :schema k) (reduced v)))
                                      nil %))
                      (filter map? (tree-seq coll? seq (projection judgment d))))
            (refuse! :self-reference))
        missing-close (filterv #(not (contains? judgment %)) (:required-close-keys d))
        route (or route-attestation (:route-attestation judgment))
        occurrence (or occurrence (:occurrence judgment))
        _ (validate-digest! (:close-projection expected-digests) (projection judgment d) :close-projection)
        _ (when route
            (when-not (= (get-in d [:receipt-schemas :route-attestation]) (:schema route))
              (refuse! :unsupported-version {:source :route-attestation}))
            (validate-digest! (:route-attestation expected-digests) route :route-attestation))
        _ (when focus-receipt
            (when-not (= (get-in d [:receipt-schemas :focus-receipt]) (:schema focus-receipt))
              (refuse! :unsupported-version {:source :focus-receipt}))
            (validate-digest! (:focus-receipt expected-digests) focus-receipt :focus-receipt))
        focus-absence (focus-receipt-absence focus-receipt (:focus-receipt-absence input))
        ids (identity-data close occurrence)
        increments (qualifying-increments route)
        qualified-already-satisfied?
        (stop-line/producer-qualified-already-satisfied? judgment)
        typed-failure? (and (false? (:grounded? judgment))
                            (false? (:artifact-only? judgment))
                            (keyword? (:failure-kind judgment)))
        _ (when (> (count increments) 1) (refuse! :duplicate-attestations))
        _ (when (and (seq increments) typed-failure?) (refuse! :increment-failure-contradiction))
        increment (first increments)
        target (get-in increment [:criterion :target])
        occurrence-target (get-in occurrence [:action/value :target])
        outer-target (get-in outer-selection [:selection :selected :target])
        outer-relation (when (= occurrence-target outer-target)
                         (:selected-relation outer-selection))
        outer-ending (get focus-receipt/scorer-class outer-relation)
        grounded-success? (and (true? (:grounded? judgment))
                               (false? (:artifact-only? judgment)))
        facet-rows (filterv #(and (= target (:target %))
                                  (contains? (:facet-map d) (:class %)))
                            (:candidates focus-receipt))
        ;; Several candidates can share the attested target (one per cascade
        ;; action); that is one relation. Only disagreeing classes are ambiguous.
        _ (when (> (count (distinct (map :class facet-rows))) 1) (refuse! :ambiguous-facet-rows))
        facet (:class (first facet-rows))
        class (cond
                (seq missing-close) :unknown
                (and qualified-already-satisfied? outer-ending) outer-ending
                qualified-already-satisfied? :unknown
                typed-failure? :stop-the-line
                (and grounded-success? outer-ending) outer-ending
                (and increment facet) (get-in d [:facet-map facet])
                increment :unknown
                :else :unknown)
        missing (when (= :unknown class)
                  (vec (concat
                        (map #(vector :close-key %) missing-close)
                        (when (and qualified-already-satisfied? (nil? outer-ending))
                          [:outer-selection-relation])
                        (when (and grounded-success? (nil? outer-ending))
                          [:outer-selection-relation])
                        (when (and (empty? missing-close) (nil? increment)
                                   (not typed-failure?) (not qualified-already-satisfied?)
                                   (not grounded-success?))
                          [:attested-increment])
                        (when (and increment (nil? facet)) [:commit-facets-v1-relation]))))]
    {:schema :wm/run-ending-classification-receipt-v1
     :kernel/id (:kernel/id d) :mode :record-only :status :recorded
     :class class :missing missing
     :failure-kind (when (= class :stop-the-line) (:failure-kind judgment))
     :identity ids
     :close-projection (projection judgment d)
     :close-projection-sha256 (projection-digest judgment d)
     :sources {:route-attestation
               (if route {:status :present :schema (:schema route)
                          :sha256 (identity/digest route)
                          :verification (:verification route)}
                   {:status :absent :reason :route-attestation-unavailable})
               :focus-receipt
               (cond
                 focus-receipt {:status :present :schema (:schema focus-receipt)
                                :sha256 (identity/digest focus-receipt)}
                 focus-absence focus-absence
                 :else {:status :absent :reason :focus-receipt-unavailable})
               :outer-selection
               (if outer-selection
                 {:status :present :sha256 (identity/digest outer-selection)
                  :target outer-target :relation outer-relation}
                 {:status :absent :reason :outer-selection-unavailable})}
     :attestation (when increment increment)
     :facet (cond
              (and increment facet) (first facet-rows)
              outer-ending {:target outer-target :class outer-relation
                            :ending-class outer-ending})
     :input-sha256 (identity/digest
                    {:close-projection (projection judgment d)
                     :identity ids
                     :route-attestation-sha256 (some-> route identity/digest)
                     :focus-receipt-sha256 (some-> focus-receipt identity/digest)
                     :outer-selection-sha256 (some-> outer-selection identity/digest)})}))

(defn classify [input]
  (try (classify* input)
       (catch clojure.lang.ExceptionInfo e
         {:schema :wm/run-ending-classification-receipt-v1
          :kernel/id :wm/run-ending-classification-kernel-v1
          :mode :record-only :status :refused
          :kind (or (:run-ending-classification/refusal (ex-data e))
                    :malformed-close)
          :detail (dissoc (ex-data e) :run-ending-classification/refusal)})))

(defn verify-close [close receipt]
  (let [d (declaration)
        judgment (close-judgment close)]
    (and (= :recorded (:status receipt))
         (map? judgment)
         (not (contains? (projection judgment d) :run-ending-classification))
         (= (:close-projection receipt) (projection judgment d))
         (= (:close-projection-sha256 receipt) (projection-digest judgment d)))))
