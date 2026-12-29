(ns futon2.aif.wm.lifecycle-exit-step
  "Pure D3 check on a supplied reading. Stages use lifecycle-exits keywords.
  An exit, claim or demo is a pair. A row is a hole (id, reading, span,
  resolver, typing) with scope, optional needs and optional belief.
  State holes omit those three row fields. No file or status edit."
  (:require [futon2.aif.lifecycle-exits :as lifecycle]))

(defn order [with-head?]
  (if with-head? lifecycle/phases (subvec lifecycle/phases 1)))

(defn first-open [exits]
  (first (first (drop-while #(= :met (second %)) exits))))

(defn update-exits [exits phase verdict]
  (let [updated (mapv (fn [[stage :as entry]]
                        (if (= stage phase) [phase verdict] entry))
                      exits)]
    {:exits updated :first-open (first-open updated)}))

(defn- named? [s]
  (and (string? s) (not= "" s)))

(defn decide-bid
  "LifecycleExitBid.DecideBid. The judgment carries :kind, :bid and :judge.
  Return a verdict or all failed judgment clauses."
  [{:keys [phase bidder workers] :as bid} {:keys [kind judge] :as judgment}]
  (let [reasons (cond-> []
                  (not= bid (:bid judgment)) (conj :judgment-bid-differs)
                  (or (not (named? judge)) (= judge bidder)
                      (some #{judge} workers)) (conj :judge-not-outside)
                  (and (= kind :take-map) (not= phase :IDENTIFY))
                  (conj :take-map-outside-identify)
                  (and (= kind :accept) (= phase :IDENTIFY))
                  (conj :accept-at-identify)
                  (not (#{:refuse :accept :take-map} kind))
                  (conj :invalid-judgment))]
    (if (seq reasons)
      {:reasons reasons}
      {:verdict (if (= :refuse kind) :not-met :met)})))

(defn- cited? [{:keys [start-byte end-byte]}]
  (and (integer? start-byte) (integer? end-byte) (<= 0 start-byte) (< start-byte end-byte)))

(defn- covered? [criteria pairs valid?]
  (let [names (into #{} (comp (filter valid?) (map first)) pairs)]
    (every? #(contains? names %) criteria)))

(defn meets?
  "LifecycleExitEvidence.Meets. Return the failed clauses in declaration
  order, empty on success. ExitStep checks the claim spans separately."
  [{:keys [phase claims construction]} {:keys [criteria demos] :as evidence} rows]
  (let [in-scope (filter #(= :in-scope (:scope %)) rows)
        identify? (= phase :IDENTIFY)
        instantiate? (= phase :INSTANTIATE)]
    (cond-> []
      (empty? criteria) (conj :no-criteria)
      (not (covered? criteria claims (constantly true))) (conj :criterion-unclaimed)
      (and (#{:VERIFY :INSTANTIATE :DOCUMENT} phase)
           (some #(= :untyped (get-in % [:typing :kind])) in-scope))
      (conj :statement-missing)
      (and identify? (not= construction (:gap evidence))) (conj :identify-gap)
      (and identify? (not (cited? (:existing evidence)))) (conj :identify-existing)
      (and identify? (not (cited? (:missing evidence)))) (conj :identify-missing)
      (and identify? (not (cited? (:scope evidence)))) (conj :identify-scope)
      (and identify? (not (cited? (:benefit evidence)))) (conj :identify-benefit)
      (and instantiate? (some #(not= :filled (get-in % [:typing :kind])) in-scope))
      (conj :instantiate-unfilled)
      (and instantiate? (not (covered? criteria demos #(cited? (second %)))))
      (conj :demo-missing))))

(defn- table-ok?
  "LifecycleHoleRows.TableOK. P1 checks a file, while this compares its
  supplied rows against the state's ordered holes, reading and claim beliefs."
  [{:keys [holes reading claim-belief]} rows]
  (let [ids (set (map :id holes))]
    (and (sequential? rows)
         (= holes (mapv #(dissoc % :scope :needs :belief) rows))
         (= (count holes) (count ids))
         (every? (fn [{:keys [id needs belief typing] :as row}]
                   (and (= reading (:reading row))
                        (case (:kind typing)
                          :untyped true
                          (:typed :filled) (string? (:statement typing))
                          false)
                        (every? #(contains? ids %) needs)
                        (or (nil? belief)
                            (and (rational? belief) (<= 0 belief 1)
                                 (ifn? claim-belief) (= belief (claim-belief id))))))
                 rows))))

(defn exit-step
  "LifecycleExitStep.ExitStep. Return the same rows and updated exits for
  either lawful verdict. Only Met needs Meets. A failed premise is invalid."
  [live state rows with-head? exits evidence bid judgment]
  (let [{:keys [reading phase bidder construction claims]} bid
        {:keys [verdict reasons]} (decide-bid bid judgment)
        failures (cond-> []
                   (not (table-ok? state rows)) (conj :table-invalid)
                   (not= reading (:reading state)) (conj :reading-mismatch)
                   (or (not (string? (:sha256 live)))
                       (not= live (:source reading))
                       (not= (:sha256 live) (:content-hash reading))) (conj :stale-pin)
                   (not= (order with-head?) (mapv first exits)) (conj :exit-order)
                   (not (every? #(#{:not-started :not-met :met} (second %)) exits))
                   (conj :invalid-verdict)
                   (or (nil? phase) (not= phase (first-open exits))) (conj :not-first-open)
                   (not (named? bidder)) (conj :empty-bidder)
                   (not (named? construction)) (conj :empty-construction)
                   (empty? claims) (conj :empty-claims)
                   (not (every? (fn [[name span]] (and (named? name) (cited? span))) claims))
                   (conj :uncited-claim)
                   (seq reasons) (into reasons)
                   (= :met verdict) (into (meets? bid evidence rows)))]
    (if (seq failures)
      {:status :refused :kind :invalid :reasons failures}
      (assoc (update-exits exits phase verdict)
             :status :ok :kind (if (= :met verdict) :advanced :not-met)
             :verdict verdict :rows rows))))
