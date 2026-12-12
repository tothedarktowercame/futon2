(ns futon2.aif.class-observation-scoring-test
  "PROOF-wm-works 1.3, handoff A (codex-20 corrections): the class
  observation model scores the reference input's real candidates through the
  real loaders, the real qualifier (replicated from war_machine.clj:6145)
  and the real bounded scorer rank-cascade-actions. No stubs."
  (:require [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [clojure.set :as set]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.cascade-observation-scoring :as cos]
            [futon2.aif.cascade-policy :as cpol]
            [futon2.aif.cascade-problems :as cp]
            [futon2.aif.cascade-sources :as cs]
            [futon2.aif.observation-model :as om]
            [futon2.aif.outcome-modalities :as fom]
            [futon2.aif.scoring-input-receipts :as ir]
            [futon2.aif.trace :as trace]
            [futon2.aif.focus-receipt :as focus]
            [futon2.aif.preference-audit :as preference-audit]))

(def t "T-repair-occ-444fb018cbbb656d09b8f4f67c063f1d51a1932a9b1c281d999c567cf22a2ade")
(def joe-c {:focused 55/100 :related 35/100 :unrelated 5/100 :stop-the-line 5/100})

(def joe-entry
  "Q9 build 3: joe-c as the factorised schedule entry the scorer reads,
  completion {completed 19/20 stopped 1/20 not-yet-evaluated 0} and
  relevance {focused 11/38 related 7/38 unrelated 1/38 not-observed 1/2}.
  Each ending's product is joe-c's mass halved, so a point-mass G is
  -ln joe-c(o) + ln 2."
  (fom/modality-entry joe-c))

(defn- reference-family []
  (let [sources (cs/with-context-fn (cs/load-declared))
        assembled (cp/assemble {:targets [t] :sources (assoc sources :horizon-steps 4)})
        problems (:problems assembled)
        qualification (fn [target token] [target token])
        joint-candidates
        (vec (mapcat (fn [problem]
                       (let [t2 (:target problem)
                             cp2 (:cascade-problem problem)
                             qual (partial qualification t2)
                             patterns (into {}
                                            (map (fn [[id {:keys [guard produces]}]]
                                                   [id (-> (cpol/token-interpretation
                                                            id {:guard {:needs (set (map qual (:needs guard)))
                                                                        :forbids (set (map qual (:forbids guard)))}
                                                                :produces (set (map qual produces))})
                                                           (assoc :target t2))]))
                                            (:interpretations cp2))]
                         (mapv (fn [{:keys [candidate-id precedence]}]
                                 {:kind :cascade-candidate :id candidate-id :target t2
                                  :precedence (mapv patterns precedence)})
                               (:constructed-candidates problem))))
                     problems))
        q0 (:value (ir/initial-belief problems))
        universe (reduce (fn [acc c]
                           (reduce (fn [a pattern]
                                     (reduce conj a (concat (:produces pattern)
                                                            (mapcat #(concat (:present %) (:absent %))
                                                                    (get-in pattern [:guard :clauses])))))
                                   acc (:precedence c)))
                         (reduce set/union
                                 (set (for [[f _v] (get-in (first problems) [:cascade-problem :facts])] [t f]))
                                 (keys q0))
                         joint-candidates)]
    {:problems problems :candidates joint-candidates :q0 q0 :universe universe}))

(defn- class-model [{:keys [universe acceptance horizon target-class]}]
  (let [not-yet :ending/not-yet-evaluated]
    {:schema :wm/observation-model-v1 :backend :exact-enumeration :kind :class-emission
     :universe universe :horizon horizon
     :class-universe [:focused :related :unrelated :stop-the-line not-yet]
     :acceptance acceptance
     :target-class (or target-class {t :focused})
     :class-preference (into {} (for [tau (range 1 (inc horizon))]
                                  [tau (if (= tau horizon) joe-entry fom/null-preference)]))
     :provenance {:status :synthetic :calibrated false
                  :source "PROOF-wm-works 1.3; Joe 2026-09-22 ruling (55/35/5/5; unmeasured -> stop-the-line)"}}))

(defn- rank [q0 candidates model horizon acceptance]
  (cos/rank-cascade-actions
   {:cascade-belief q0} candidates
   {:observation-model model
    :horizon-steps horizon
    :prediction-context {:occurrence-id "test-occ" :tau horizon
                         :class-free-energy {:policy-key :test-policy
                                             :window 0 :sources []}}
    :cascade-spec {:want acceptance :evidence #{} :zeroed #{}}}))

(defn- steps-of [entry]
  (get-in entry [:certificate :steps]))

(deftest empty-retained-history-closes-q7-f-path
  (let [target "history-target"
        accepted [target :accepted]
        step (cpol/token-interpretation
              :accepts {:guard {:needs #{} :forbids #{accepted}}
                        :produces #{accepted}})
        candidate {:kind :cascade-candidate :id :history-policy :target target
                   :precedence [(assoc step :target target)]}
        model (class-model {:universe #{accepted} :acceptance #{accepted}
                            :horizon 1 :target-class {target :focused}})
        ranked (rank {#{} 1} [candidate] model 1 #{accepted})
        entry (first ranked)
        f (get-in entry [:certificate :f])]
    (is (= :computed (:status f)))
    (is (= 0.0 (:value f)))
    (is (= [] (:history f)))
    (is (= 0 (:observation-count f))
        "the certificate records F was computed over zero observations")
    (is (zero? (count (filter #(and (map? %) (= :not-supplied (:status %)))
                              (tree-seq coll? seq entry)))))))

(deftest noncanonical-history-absence-remains-in-certificate
  (let [target "noncanonical-target"
        accepted [target :accepted]
        step (cpol/token-interpretation :accepts
               {:guard {:needs #{} :forbids #{accepted}} :produces #{accepted}})
        candidate {:kind :cascade-candidate :id "chain" :target target
                   :precedence [(assoc step :target target)]}
        model (class-model {:universe #{accepted} :acceptance #{accepted}
                            :horizon 1 :target-class {target :focused}})
        result (cos/rank-cascade-actions
                {:cascade-belief {#{} 1}} [candidate]
                {:observation-model model :horizon-steps 1
                 :prediction-context {:occurrence-id "noncanonical" :tau 1
                                      :class-free-energy
                                      {:policy-key-carrier
                                       {:status :policy-key-noncanonical
                                        :reason :policy-id-not-canonical-for-target}}}
                 :cascade-spec {:want #{accepted} :evidence #{} :zeroed #{}}})
        entry (first result)]
    (is (= :history-unavailable-noncanonical-policy-key
           (get-in entry [:inference :status])))
    (is (= :history-unavailable-noncanonical-policy-key
           (get-in entry [:certificate :f :status])))))

(deftest impossible-history-has-zero-posterior-treatment-and-reason
  (let [target "impossible-target"
        accepted [target :accepted]
        step (cpol/token-interpretation :accepts
               {:guard {:needs #{} :forbids #{accepted}} :produces #{accepted}})
        candidate {:kind :cascade-candidate :id :impossible :target target
                   :precedence [(assoc step :target target)]}
        model (class-model {:universe #{accepted} :acceptance #{accepted}
                            :horizon 1 :target-class {target :focused}})
        source {:path "run-impossible"
                :record {:run/id "run-impossible"
                         :terminal {:schema :wm/q6-terminal-v1
                                    :choice {:status :present
                                             :policy-key [:wm/reading-policy-v1 "T" "T/policy-1" {}]}}
                         :run-ending-classification {:class :related}}}
        result (cos/rank-cascade-actions
                {:cascade-belief {#{} 1}} [candidate]
                {:observation-model model :horizon-steps 1
                 :prediction-context {:occurrence-id "impossible" :tau 1
                                      :class-free-energy
                                      {:policy-key [:wm/reading-policy-v1 "T" "T/policy-1" {}]
                                                          :window 1 :sources [source]}}
                 :cascade-spec {:want #{accepted} :evidence #{} :zeroed #{}}})
        entry (get-in result [:candidates 0])]
    (is (= :observation-impossible-under-policy (get-in entry [:inference :status])))
    (is (= :observation-impossible-under-policy
           (get-in entry [:certificate :f :status])))
    (is (= :related (get-in entry [:certificate :f :failure :class])))))

(deftest scorer-separates-a-candidate-that-never-reaches-acceptance
  (let [target "stated-target"
        start [target :start]
        intermediate [target :intermediate]
        accepted [target :accepted]
        never-step (cpol/token-interpretation
                    :never-accepts
                    {:guard {:needs #{start} :forbids #{intermediate}}
                     :produces #{intermediate}})
        acceptance-step (cpol/token-interpretation
                         :accepts
                         {:guard {:needs #{start} :forbids #{accepted}}
                          :produces #{accepted}})
        candidates [{:kind :cascade-candidate :id :C1 :target target
                     :precedence [(assoc never-step :target target)]}
                    {:kind :cascade-candidate :id :C2 :target target
                     :precedence [(assoc acceptance-step :target target)]}]
        q0 {#{start} 1}
        universe #{start intermediate accepted}
        acceptance #{accepted}
        model (class-model {:universe universe :acceptance acceptance :horizon 4
                            :target-class {target :focused}})
        ranked (rank q0 candidates model 4 acceptance)
        by-id (into {} (map (juxt :cascade-id identity)) ranked)
        g1 (:controller-score (by-id :C1))
        g2 (:controller-score (by-id :C2))]
    ;; Q9 build 3: each point-mass G gains ln 2 (joe-entry halves every
    ;; ending's mass): stop-the-line ln 20 -> ln 40, focused ln(1/.55) ->
    ;; ln(40/11).
    (is (< (Math/abs (- g1 (Math/log 40))) 0.001) (str "G(C1)=" g1 " expected ln40"))
    (is (< (Math/abs (- g2 (Math/log (/ 40 11.0)))) 0.001)
        (str "G(C2)=" g2 " expected ln(40/11)"))
    (is (< g2 g1))
    (doseq [entry ranked
            step (steps-of entry)
            :when (< (:tau step) 4)]
      (is (zero? (:g step)) (str "intermediate tau " (:tau step) " g=" (:g step))))))

(deftest reference-input-both-candidates-reach-acceptance
  ;; Since 97e17e10f completed the ticket, the live reference facts let both
  ;; routes reach acceptance. RED-DIAG-3 and RED-FIX-4 established that this
  ;; is the current recorded episode rather than the older separation case.
  (let [{:keys [candidates q0 universe]} (reference-family)
        acceptance #{[t :restoration-accepted]}
        model (class-model {:universe universe :acceptance acceptance :horizon 4})
        ranked (rank q0 candidates model 4 acceptance)
        by-id (into {} (map (juxt :cascade-id identity)) ranked)
        g1 (:controller-score (by-id :C1))
        g2 (:controller-score (by-id :C2))]
    (is (vector? ranked) (pr-str (if (map? ranked) (dissoc ranked :candidates) ranked)))
    ;; Q9 build 3: ln(1/.55) -> ln(40/11) (the factorised entry's ln 2).
    (is (< (Math/abs (- g1 (Math/log (/ 40 11.0)))) 0.001)
        (str "G(C1)=" g1 " expected ln(40/11)"))
    (is (< (Math/abs (- g2 (Math/log (/ 40 11.0)))) 0.001) (str "G(C2)=" g2 " expected ln(40/11)"))
    (doseq [entry ranked]
      (is (= {:focused 1} (:prediction (last (steps-of entry))))))
    (doseq [entry ranked
            step (steps-of entry)
            :when (< (:tau step) 4)]
      (is (zero? (:g step)) (str "intermediate tau " (:tau step) " g=" (:g step))))))

(deftest two-step-never-accepted-is-one-ln20-not-two
  ;; A two-step rollout that never accepts: only the terminal step carries
  ;; risk (codex-20's probe showed 2*ln20 before the tau fix).
  (let [ta "A"
        step (cpol/token-interpretation :p {:guard {:needs #{[ta :s]} :forbids #{[ta :x]}}
                                          :produces #{[ta :x]}})
        q0 {#{[ta :s]} 1}
        candidates [{:kind :cascade-candidate :id :C1 :target ta
                     :precedence [(assoc step :id :p :target ta)]}]
        universe #{[ta :s] [ta :x] [ta :done]}
        model (class-model {:universe universe :acceptance #{[ta :done]} :horizon 2
                            :target-class {ta :focused}})
        ranked (rank q0 candidates model 2 #{[ta :done]})]
    (is (vector? ranked) (pr-str (if (map? ranked) (dissoc ranked :candidates) ranked)))
    ;; Q9 build 3: the stop-the-line cost is ln 40 (was ln 20), still once.
    (is (< (Math/abs (- (:controller-score (first ranked)) (Math/log 40))) 0.001)
        (str "G=" (:controller-score (first ranked)) " expected ln40 exactly once"))
    (is (every? zero? (map :g (butlast (steps-of (first ranked)))))
        "tau 1 is before T=2: its g must be exactly 0")))

(deftest accepted-before-t-scores-zero-before-t
  ;; A state that already holds the acceptance token before the horizon
  ;; still emits :ending/not-yet-evaluated at tau < T (codex-20: acceptance
  ;; checked first made G infinite before the fix).
  (let [ta "A"
        q0 {#{[ta :s] [ta :done]} 1}
        universe #{[ta :s] [ta :done]}
        model (class-model {:universe universe :acceptance #{[ta :done]} :horizon 3
                            :target-class {ta :focused}})
        score (om/query model {:op :score :belief q0 :tau 2 :target ta
                               :preference {:ending/not-yet-evaluated 1}})]
    (is (= :computed (:status score)) (pr-str (dissoc score :model)))
    (is (zero? (:g score)) (str "g=" (:g score)))
    (is (= {:ending/not-yet-evaluated 1} (:prediction score)))))

(deftest attributable-acceptance-is-the-candidates-own-target
  ;; A state holding ANOTHER target's accepted token is still stop-the-line
  ;; for THIS candidate; no averaging, deterministic emission.
  (let [ta "A" tb "B"
        state #{[ta :s] [tb :done]}
        universe #{[ta :s] [ta :done] [tb :done]}
        model (class-model {:universe universe :acceptance #{[ta :done] [tb :done]}
                            :horizon 1 :target-class {ta :focused tb :related}})
        score (om/query model {:op :score :belief {state 1} :tau 1 :target ta
                               :preference joe-c})]
    (is (= :computed (:status score)) (pr-str (dissoc score :model)))
    (is (= {:stop-the-line 1} (:prediction score))
        "other targets' acceptance never counts as this candidate's ending")))

(deftest two-targets-different-classes-and-the-swap
  ;; Two candidates on two targets whose accepted outcomes class differently;
  ;; E and F equal, so the maximum must follow the class preference, and
  ;; swapping the class assignments must swap the maximum.
  (let [ta "A" tb "B"
        mk (fn [target]
             (let [pat (cpol/token-interpretation :p {:guard {:needs #{[target :s]}
                                                              :forbids #{[target :done]}}
                                                    :produces #{[target :done]}})]
               {:kind :cascade-candidate :id :C1 :target target
                :precedence [(assoc pat :id :p :target target)]}))
        q0 {#{[ta :s] [tb :s]} 1}
        universe #{[ta :s] [ta :done] [tb :s] [tb :done]}
        acceptance #{[ta :done] [tb :done]}
        run (fn [target-class]
              (let [model (class-model {:universe universe :acceptance acceptance :horizon 1
                                        :target-class target-class})
                    ranked (rank q0 [(mk ta) (mk tb)] model 1 acceptance)]
                (is (vector? ranked) (pr-str (if (map? ranked) (dissoc ranked :candidates) ranked)))
                {:winner (get-in (first ranked) [:action :target])
                 :scores (mapv (juxt (fn [e] (get-in e [:action :target])) :controller-score) ranked)}))
        r1 (run {ta :focused tb :unrelated})]
    ;; focused beats unrelated by Joe's own numbers
    (is (= ta (:winner r1)))
    (let [[_a ga] (first (:scores r1)) [_b gb] (second (:scores r1))]
      ;; Q9 build 3: focused ln(1/.55) -> ln(40/11); the unrelated pin moves
      ;; ln 20 -> ln 40 (C(:unrelated) = 5/100 halved).
      (is (< (Math/abs (- ga (Math/log (/ 40 11.0)))) 0.001) (str "focused G=" ga))
      (is (< (Math/abs (- gb (Math/log 40))) 0.001) (str "unrelated G=" gb)))
    ;; ...and the swap flips it
    (let [r2 (run {ta :unrelated tb :focused})]
      (is (= tb (:winner r2))))))

(deftest unnormalised-class-preference-refuses
  ;; The acceptance token is in the universe, so the model itself validates
  ;; and the only defect is the preference total (codex-20 review of
  ;; 62fcfa1e: the earlier version failed on :invalid-class-acceptance and
  ;; one "bad" case summed to 1).
  (let [ta "A"
        model (class-model {:universe #{[ta :s] [ta :done]} :acceptance #{[ta :done]}
                            :horizon 1 :target-class {ta :focused}})
        joe {:focused 55/100 :related 35/100 :unrelated 5/100 :stop-the-line 5/100}
        score (fn [pref]
                (om/query (assoc-in model [:class-preference 1] pref)
                          {:op :score :belief {#{[ta :s]} 1} :tau 1 :target ta
                           :preference pref}))]
    ;; Q9 build 3: the schedule entry is {:completion c1 :relevance c2};
    ;; the normalised control is joe's factorised entry, the bad totals are
    ;; carried into each modality, and the flat map itself now refuses.
    (is (= :computed (:status (score (fom/modality-entry joe)))) "normalised control passes")
    (doseq [bad [{:completion {:completed 0 :stopped 0 :not-yet-evaluated 0}
                  :relevance (:relevance joe-entry)}
                 {:completion {:completed 1/4 :stopped 1/4 :not-yet-evaluated 0}
                  :relevance (:relevance joe-entry)}
                 {:completion (:completion joe-entry)
                  :relevance {:focused 1/4 :related 1/4 :unrelated 0 :not-observed 0}}
                 joe]]
      (let [r (try (score bad) (catch clojure.lang.ExceptionInfo e (ex-data e)))]
        (is (= :invalid-class-preference (:kind r))
            (pr-str (dissoc r :model)))))))

(deftest posterior-serialisation-keeps-both-targets-c1
  ;; handoff A(b): two targets both naming :C1 must serialise as two distinct
  ;; posterior entries -- neither overwrites the other.
  (let [a {:kind :cascade-candidate :id :C1 :target "A" :precedence []}
        b {:kind :cascade-candidate :id :C1 :target "B" :precedence []}
        serialise (fn [posterior]
                        (let [strip @#'trace/strip-decision]
                          (get-in (strip {:status :cascade-selection-posterior-implied
                                          :selection-law {:applied :cascade-selection-posterior
                                                          :posterior posterior}})
                                  [:selection-law :posterior])))
        out (serialise {a 0.6 b 0.4})]
    (is (= 2 (count out)) (pr-str out))
    (is (= 0.6 (get out "A/:C1")))
    (is (= 0.4 (get out "B/:C1")))
    ;; targetless candidates keep the bare id
    (is (= {":C1" 1.0} (serialise {{:kind :cascade-candidate :id :C1 :precedence []} 1.0})))))

;; PROOF-wm-works 1.3 handoff B: target class via the target relation; an
;; unknown focus is recorded, never silently :unrelated; class provenance.
(deftest swap-test-carries-class-provenance
  (let [ta "A" tb "B"
        mk (fn [target]
             (let [pat (cpol/token-interpretation :p {:guard {:needs #{[target :s]}
                                                              :forbids #{[target :done]}}
                                                    :produces #{[target :done]}})]
               {:kind :cascade-candidate :id :C1 :target target
                :precedence [(assoc pat :id :p :target target)]}))
        q0 {#{[ta :s] [tb :s]} 1}
        universe #{[ta :s] [ta :done] [tb :s] [tb :done]}
        acceptance #{[ta :done] [tb :done]}
        run (fn [target-class]
              (let [model (class-model {:universe universe :acceptance acceptance :horizon 1
                                        :target-class target-class})]
                [model (rank q0 [(mk ta) (mk tb)] model 1 acceptance)]))
        [m1 r1] (run {ta :focused tb :unrelated})
        [_m2 r2] (run {ta :unrelated tb :focused})]
    (is (= ta (get-in (first r1) [:action :target])))
    (is (= tb (get-in (first r2) [:action :target])) "the swap flips the maximum")
    ;; provenance: the class C and its ruling ride on the model and the spec
    (is (= :class-emission (:kind m1)))
    (is (= joe-entry (get-in m1 [:class-preference 1]))
        "Q9 build 3: the class C rides as joe-c's factorised entry")
    (is (re-find #"Joe 2026-09-22" (get-in m1 [:provenance :source])))))

;; PROOF-wm-works 1.3 handoff B build: the shared relation producer.
(deftest shared-relation-producer-classifies-both-paths-alike
  (let [inputs (focus/read-inputs)
        established (focus/discover inputs "2026-09-22T17:31:44Z" nil)
        retained (focus/discover inputs "2026-09-30T00:00:00Z"
                                  {:focus (:focus established) :as-of "2026-09-22T17:31:44Z"})
        findings (.toFile (java.nio.file.Files/createTempDirectory
                           "shared-relation-findings"
                           (make-array java.nio.file.attribute.FileAttribute 0)))
        ctx {:ticket-dir "holes/tickets"
             :findings-dir (.getPath findings)}]
    (spit (io/file findings (str (subs t 2) ".edn"))
          (pr-str {:repair/status :open :repair/id (subs t 2)
                   :machine-repo "/controlled/repo"
                   :target "M-aif-policy-conditioned-eig"}))
    ;; The canonical finding is still :open. Its repaired target is focused,
    ;; so the repair is adjacent (:associated), rather than pretending to be
    ;; focus itself, in BOTH focus contexts.
    (is (= :retained (:status retained)))
    (doseq [disc [established retained]]
      (let [c (focus/classify-target inputs disc (:as-of disc) t ctx)]
        (is (= :associated (:class c)) (pr-str c))
        ;; Restated (7d522857f "Derive repair tickets from repaired targets"):
        ;; the source kind :open-repair-obligation -> :repaired-target.
        (is (= :repaired-target (:kind (:derived-via c))))
        (is (= (subs t 2) (get-in c [:derived-via :repair-id])))
        (is (= :focus (get-in c [:derived-via :repaired-target-class])))))
    ;; an M- target reads its corpus row directly, no derivation
    (let [c (focus/classify-target inputs retained (:as-of retained)
                                   "M-aif-policy-conditioned-eig" ctx)]
      (is (= :focus (:class c)))
      (is (nil? (:derived-via c))))
    ;; retained focus reaches classification (the receipt side reads the
    ;; same statuses through the same function)
    (is (contains? #{:discovered :retained} (:status retained)))))

(deftest unknown-relation-gets-no-scalar-g
  (let [ta "T-no-parent-no-finding"
        ;; no ticket file, no finding record: relation unresolvable
        c (focus/classify-target (focus/read-inputs)
                                 (focus/discover (focus/read-inputs) "2026-09-30T00:00:00Z"
                                                 {:focus "WM" :as-of "2026-09-22T17:31:44Z"})
                                 "2026-09-30T00:00:00Z" ta
                                 {:ticket-dir "/nonexistent-tickets"
                                  :findings-dir "/nonexistent-findings"})]
    (is (= :unknown (:class c)) (pr-str c))
    ;; and the class model refuses the scalar with the possible costs
    (let [model (class-model {:universe #{[ta :s] [ta :done]} :acceptance #{[ta :done]}
                              :horizon 1 :target-class {ta :unknown}})
          r (om/query model {:op :score :belief {#{[ta :s] [ta :done]} 1} :tau 1 :target ta
                             :preference joe-c})]
      (is (not= :computed (:status r)))
      (is (= :class-unknown-no-scalar-g (:kind r)))
      ;; Restated by the Q9 close-out (observation_model possible-terminal-costs):
      ;; the costs are the model's own horizon entry (joe-entry), summed per
      ;; modality: -ln(19/20) - ln(11/38) = ln(40/11), ln(40/7), ln 40.
      (is (= {:focused (- (+ (Math/log (double 19/20)) (Math/log (double 11/38))))
              :related (- (+ (Math/log (double 19/20)) (Math/log (double 7/38))))
              :unrelated (- (+ (Math/log (double 19/20)) (Math/log (double 1/38))))}
             (:possible-costs r)))
      (is (every? (fn [[k v]] (< (abs (- v ({:focused (Math/log (/ 40.0 11)) :related (Math/log (/ 40.0 7))
                                             :unrelated (Math/log 40.0)} k)))
                                 1.0e-12))
                  (:possible-costs r))))))

;; codex-20 corrections 1-3 on 84f81cb4.
(deftest receipt-and-scorer-agree-through-real-receipt-construction
  (let [inputs (focus/read-inputs)
        ctx {:ticket-dir "holes/tickets"
             :findings-dir "data/wm-repair-obligations/findings"}
        established (focus/discover inputs "2026-09-22T17:31:44Z" nil)
        retained (focus/discover inputs "2026-09-30T00:00:00Z"
                                  {:focus (:focus established) :as-of "2026-09-22T17:31:44Z"})
        scorer-classification (focus/classify-target inputs retained "2026-09-30T00:00:00Z" t ctx)
        ;; a real decision certificate carrying the reference candidate
        decision {:selection-certificate
                  {:candidates [{:id {:kind :cascade-candidate :id :C2 :target t}}]}}
        receipt (focus/build decision inputs
                             {:as-of "2026-09-30T00:00:00Z"
                              :previous-focus {:focus (:focus established) :as-of "2026-09-22T17:31:44Z"}
                              :relation-context ctx
                              :classifications {t scorer-classification}})
        row (first (:candidates receipt))]
    (is (= (:class scorer-classification) (:class row))
        "the receipt's class equals the scorer's on the reference ticket")
    (is (= (:derived-via scorer-classification) (:derived-via row))
        "both carry the same derivation")))

(deftest parent-parser-accepts-both-formats-and-neither
  (let [tmp (.toFile (java.nio.file.Files/createTempDirectory "tickets"
                                                             (make-array java.nio.file.attribute.FileAttribute 0)))]
    (spit (io/file tmp "T-plain.md") "# T\n\nParent: M-plain-parent\n")
    (spit (io/file tmp "T-bold.md") "# T\n\n**Parent:** M-bold-parent\n")
    (spit (io/file tmp "T-none.md") "# T\n\nno parent line\n")
    (is (= "M-plain-parent" (focus/ticket-parent (io/file tmp "T-plain.md"))))
    (is (= "M-bold-parent" (focus/ticket-parent (io/file tmp "T-bold.md"))))
    (is (nil? (focus/ticket-parent (io/file tmp "T-none.md"))))))

(deftest parent-source-kind-is-recorded
  (let [inputs (focus/read-inputs)
        established (focus/discover inputs "2026-09-22T17:31:44Z" nil)
        retained (focus/discover inputs "2026-09-30T00:00:00Z"
                                  {:focus (:focus established) :as-of "2026-09-22T17:31:44Z"})
        findings-dir (.toFile (java.nio.file.Files/createTempDirectory
                               "class-scoring-findings"
                               (make-array java.nio.file.attribute.FileAttribute 0)))]
    ;; Supply the finding this assertion consumes. The live findings directory is
    ;; generated state and is deliberately absent from warrant worktrees.
    (spit (io/file findings-dir (str (subs t 2) ".edn"))
          (pr-str {:target "M-aif-policy-conditioned-eig"}))
    ;; Ticket plus a non-open historical finding: ticket Parent wins.
    ;; Restated (0b1eb9bd4 REPAIR-MOVE-1, Joe 2026-11-07): this ticket left
    ;; holes/tickets for records/repair, so holes/tickets no longer holds it
    ;; and the finding fallback answered. The ticket is supplied here with
    ;; its bytes unchanged (records/repair/MANIFEST.edn: moved by git mv).
    (let [ticket-dir (.toFile (java.nio.file.Files/createTempDirectory
                               "class-scoring-tickets"
                               (make-array java.nio.file.attribute.FileAttribute 0)))
          _ (io/copy (io/file "records/repair" (str t ".md"))
                     (io/file ticket-dir (str t ".md")))
          c (focus/classify-target inputs retained "2026-09-30T00:00:00Z" t
                                   {:ticket-dir (.getPath ticket-dir)
                                    :findings-dir (.getPath findings-dir)})]
      (is (= :ticket-parent (:kind (:derived-via c)))) (pr-str c))
    ;; findings-only: the finding fallback supplies the parent, kind says so
    (let [c (focus/classify-target inputs retained "2026-09-30T00:00:00Z" t
                                   {:ticket-dir "/nonexistent"
                                    :findings-dir (.getPath findings-dir)})]
      (is (= :finding-target (:kind (:derived-via c)))) (pr-str c))))

(deftest active-repair-precedes-ticket-parent-explicitly
  (let [inputs (focus/read-inputs)
        established (focus/discover inputs "2026-09-22T17:31:44Z" nil)
        retained (focus/discover inputs "2026-09-30T00:00:00Z"
                                  {:focus (:focus established) :as-of "2026-09-22T17:31:44Z"})
        root (.toFile (java.nio.file.Files/createTempDirectory
                       "relation-precedence" (make-array java.nio.file.attribute.FileAttribute 0)))
        tickets (doto (io/file root "tickets") .mkdirs)
        findings (doto (io/file root "findings") .mkdirs)
        repair-id (subs t 2)]
    (spit (io/file tickets (str t ".md"))
          "# simultaneous evidence\n\nParent: M-aif-policy-conditioned-eig\n")
    (spit (io/file findings (str repair-id ".edn"))
          (pr-str {:repair/status :open :repair/id repair-id
                   :machine-repo "/controlled/repo"
                   :target "M-aif-policy-conditioned-eig"}))
    ;; Restated: :open-repair-obligation -> :repaired-target (7d522857f);
    ;; :giraffe-graph inserted before :embedding-neighbour (a5733ad7c
    ;; "Derive focus relations through pinned Giraffe graph").
    (is (= [:direct-corpus :repaired-target :ticket-parent :finding-target
            :stated-relation :giraffe-graph :embedding-neighbour]
           focus/relation-source-precedence))
    (let [c (focus/classify-target inputs retained "2026-09-30T00:00:00Z" t
                                   {:ticket-dir (.getPath tickets)
                                    :findings-dir (.getPath findings)})]
      (is (= :associated (:class c)))
      (is (= :repaired-target (get-in c [:derived-via :kind])))
      (is (= repair-id (get-in c [:derived-via :repair-id]))))))

;; codex-20 corrections on bf6ee6f3: cwd-independence, replay-evidence, family stop.
(deftest relation-context-is-working-directory-independent
  ;; The ticket/finding directories must resolve from ANY working directory
  ;; (the serving JVM runs from futon3c). Spawn a clojure subprocess with a
  ;; different cwd and assert the reference ticket still classifies :focus.
  (let [f2-root (str (System/getProperty "user.home") "/code/futon2")
        script (io/file (System/getProperty "java.io.tmpdir") "class_observation_scoring_cwd_probe.clj")]
    (spit script
          "(require '[futon2.aif.focus-receipt :as focus])\n"
          )
    (spit script
          (str "(require '[futon2.aif.focus-receipt :as focus])\n"
               "(let [inputs (focus/read-inputs)\n"
               "      est (focus/discover inputs \"2026-09-22T17:31:44Z\" nil)\n"
               "      ret (focus/discover inputs \"2026-09-30T00:00:00Z\"\n"
               "                            {:focus (:focus est) :as-of \"2026-09-22T17:31:44Z\"})\n"
               "      root (str (System/getProperty \"user.home\") \"/code/futon2\")\n"
               "      c (focus/classify-target inputs ret \"2026-09-30T00:00:00Z\"\n"
               "                               \"T-repair-occ-444fb018cbbb656d09b8f4f67c063f1d51a1932a9b1c281d999c567cf22a2ade\"\n"
               "                               {:ticket-dir (str root \"/holes/tickets\")\n"
               "                                :findings-dir (str root \"/data/wm-repair-obligations/findings\")})]\n"
               "  (println :cwd (System/getProperty \"user.dir\"))\n"
               "  (println :class (:class c) :kind (get-in c [:derived-via :kind])))\n"))
    (let [f3c (str (System/getProperty "user.home") "/code/futon3c")
          ;; -Spath emits repo-RELATIVE entries; anchoring each to f2-root
          ;; lets the JVM run from futon3c on futon2's classpath.
          cp (->> (str/split (str/trim (:out (shell/sh "clojure" "-Spath" :dir f2-root))) #":")
                  (map #(if (.isAbsolute (io/file %)) % (str f2-root "/" %)))
                  (str/join ":"))
          _ (assert (seq cp) "classpath")
          out (shell/sh "java" "-cp" cp "clojure.main"
                                     (str (.getPath script))
                                     :dir f3c)
          lines (str/split-lines (:out out))]
      (is (zero? (:exit out)) (str (:err out)))
      (is (= f3c (first (keep #(second (re-matches #":cwd (.+)" %)) lines)))
          "the probe really ran from futon3c")
      ;; Restated (7d522857f): :open-repair-obligation -> :repaired-target.
      (is (some #(re-find #":class :associated :kind :repaired-target" %) lines)
          (str "from futon3c cwd the ticket still classifies: " (pr-str lines))))))

(deftest family-stops-when-any-acceptance-target-is-unresolved
  ;; Records today's behaviour (Joe is deciding on it; this does not endorse
  ;; it): one known (:focused) and one unresolved acceptance-reaching
  ;; candidate -> the whole family refuses; the known candidate is NOT
  ;; selected.
  (let [ta "A" tz "T-unresolvable"
        mk (fn [target]
             (let [pat (cpol/token-interpretation :p {:guard {:needs #{[target :s]}
                                                              :forbids #{[target :done]}}
                                                    :produces #{[target :done]}})]
               {:kind :cascade-candidate :id :C1 :target target
                :precedence [(assoc pat :id :p :target target)]}))
        q0 {#{[ta :s] [tz :s]} 1}
        universe #{[ta :s] [ta :done] [tz :s] [tz :done]}
        acceptance #{[ta :done] [tz :done]}
        model (class-model {:universe universe :acceptance acceptance :horizon 1
                            ;; the ticket target has no relation anywhere
                            :target-class {ta :focused tz :unknown}})
        ranked (rank q0 [(mk ta) (mk tz)] model 1 acceptance)]
    (is (map? ranked) "the family scorer refuses rather than ranking")
    (is (= :class-unknown-no-scalar-g (:kind ranked))
        "the family-level refusal names the unresolved target's no-scalar kind")
    (is (= tz (:target ranked)) "the refusal names the unresolved target")))


;; codex-20 correction 2 (revised): window semantics and production context.
(deftest decision-inside-a-window-discovers-from-it
  ;; 2026-09-21T12:00Z is INSIDE window 2 (from 2026-09-21T00:00,
  ;; valid-through 2026-09-22T17:31:44): the discovery at the decision time.
  (let [inputs (focus/read-inputs)
        r (focus/discover inputs "2026-09-21T12:00:00Z" nil)]
    (is (= :discovered (:status r)) (pr-str (select-keys r [:status :reason])))
    (is (= "WM" (:focus r)))))

(deftest production-focus-context-is-exercised
  ;; Exercise the production wiring shape (the covering/retention selection
  ;; war_machine.clj uses) rather than hand-built contexts: inside a window
  ;; -> discovered; after all windows -> retained with the original date.
  (let [inputs (focus/read-inputs)
        ctx (fn [decision-as-of]
              (let [di (java.time.Instant/parse decision-as-of)
                    cov (some (fn [w]
                                (when (and (not (.isAfter (java.time.Instant/parse (:from w)) di))
                                           (not (.isAfter di (java.time.Instant/parse (:valid-through w)))))
                                  (:valid-through w)))
                              (:windows inputs))
                    ended (for [w (:windows inputs)
                                :when (.isBefore (java.time.Instant/parse (:valid-through w)) di)]
                            (inst-ms (java.time.Instant/parse (:valid-through w))))
                    ret (when (seq ended)
                          (str (java.time.Instant/ofEpochMilli (reduce max ended))))
                    est (focus/discover inputs (or cov ret decision-as-of) nil)]
                (if (some? cov)
                  (focus/discover inputs decision-as-of nil)
                  (if (= :unknown (:status est))
                    (assoc est :as-of decision-as-of)
                    (focus/discover inputs decision-as-of
                                    {:focus (:focus est) :as-of ret})))))
        inside (ctx "2026-09-21T12:00:00Z")
        after (ctx "2099-01-01T00:00:00Z")]
    (is (= :discovered (:status inside)))
    (is (= "WM" (:focus inside)))
    (is (= :retained (:status after)))
    (is (= "WM" (:focus after)))
    (is (= "2026-09-22T17:31:44Z" (:retained-evidence-as-of after))
        "the original evidence date is kept")))

(deftest production-relation-context-resolves-from-futon3c
  ;; The PRODUCTION context expression (war_machine.clj:6311's shape:
  ;; mission-registry/default-code-root + "/futon2" + relative dirs), run in
  ;; a JVM whose working directory is futon3c. Reverting the production
  ;; paths to bare relatives would resolve them against futon3c and fail.
  (let [f2-root (str (System/getProperty "user.home") "/code/futon2")
        f3c (str (System/getProperty "user.home") "/code/futon3c")
        script (io/file (System/getProperty "java.io.tmpdir") "class_observation_scoring_prod_ctx_probe.clj")]
    (spit script
          (str "(require '[futon2.aif.focus-receipt :as focus]\n"
               "        '[futon2.aif.mission-registry :as registry])\n"
               "(let [root (str registry/default-code-root \"/futon2\")\n"
               "      inputs (focus/read-inputs)\n"
               "      est (focus/discover inputs \"2026-09-22T17:31:44Z\" nil)\n"
               "      ret (focus/discover inputs \"2099-01-01T00:00:00Z\"\n"
               "                            {:focus (:focus est) :as-of \"2026-09-22T17:31:44Z\"})\n"
               "      c (focus/classify-target inputs ret \"2099-01-01T00:00:00Z\"\n"
               "                               \"T-repair-occ-444fb018cbbb656d09b8f4f67c063f1d51a1932a9b1c281d999c567cf22a2ade\"\n"
               "                               {:ticket-dir (str root \"/holes/tickets\")\n"
               "                                :findings-dir (str root \"/data/wm-repair-obligations/findings\")})]\n"
               "  (println :cwd (System/getProperty \"user.dir\"))\n"
               "  (println :class (:class c) :kind (get-in c [:derived-via :kind])))\n"))
    (let [cp (->> (str/split (str/trim (:out (shell/sh "clojure" "-Spath" :dir f2-root))) #":")
                  (map #(if (.isAbsolute (io/file %)) % (str f2-root "/" %)))
                  (str/join ":"))
          out (shell/sh "java" "-cp" cp "clojure.main"
                                     (str (.getPath script))
                                     :dir f3c)
          lines (str/split-lines (:out out))]
      (is (zero? (:exit out)) (str (:err out)))
      (is (= f3c (first (keep #(second (re-matches #":cwd (.+)" %)) lines)))
          "the probe really ran from futon3c")
      ;; Restated (7d522857f): :open-repair-obligation -> :repaired-target.
      (is (some #(re-find #":class :associated :kind :repaired-target" %) lines)
          (str "the PRODUCTION context expression classifies from futon3c: " (pr-str lines))))))

;; claude-5 handoff: the class certificate says what was actually consumed.
(deftest class-decision-audit-records-the-class-preference
  (let [cert {:scoring {0 {:rates-provenance {:source :observation-model/query
                                              :model {:kind :class-emission
                                                      :horizon 4
                                                      :class-preference {4 joe-c}
                                                      :provenance {:status :synthetic
                                                                   :source "Joe 2026-09-22 ruling"}}}}}}
        d {:selection-certificate cert}
        audit (preference-audit/build d)]
    (is (= :recorded (:status audit)) (pr-str audit))
    (is (= :class-emission (:consumed-preference-kind audit)))
    (is (= joe-c (:class-preference audit)))
    (is (= 4 (:applied-at-step audit)))
    (is (preference-audit/valid? d audit) "the recorded audit round-trips")))

(deftest class-decision-with-differing-preferences-still-holds
  (let [cert {:scoring {0 {:rates-provenance {:source :observation-model/query
                                              :model {:kind :class-emission :horizon 4
                                                      :class-preference {4 joe-c}
                                                      :provenance {:source "t"}}}}
              1 {:rates-provenance {:source :observation-model/query
                                    :model {:kind :class-emission :horizon 4
                                            :class-preference {4 {:focused 1 :related 0 :unrelated 0 :stop-the-line 0}}
                                            :provenance {:source "t"}}}}}}
        audit (preference-audit/build {:selection-certificate cert})]
    (is (= :held (:status audit)) (pr-str audit))
    (is (= :class-preference-not-shared-or-unprovenanced (:reason audit))))
  ;; provenance missing
  (let [cert {:scoring {0 {:rates-provenance {:model {:kind :class-emission :horizon 4
                                                      :class-preference {4 joe-c}}}}}}
        audit (preference-audit/build {:selection-certificate cert})]
    (is (= :held (:status audit)) (pr-str audit))))

(defn- coapply-pattern [id token]
  {:id id :pattern-id id :theta 1/2 :produces #{token}
   :theta-record {:status :no-recorded-trials}
   :guard {:status :interpreted :clauses [{:present #{} :absent #{}}]}})

(defn- coapply-score [precedence]
  (let [patterns [(coapply-pattern :a [:fixture :a-done])
                  (coapply-pattern :b [:fixture :b-done])
                  (coapply-pattern :c [:fixture :c-done])]
        acceptance #{[:fixture :c-done]}
        model (class-model {:universe #{[:fixture :a-done]
                                        [:fixture :b-done]
                                        [:fixture :c-done]}
                            :acceptance acceptance :horizon 3
                            :target-class {:fixture :focused}})]
    (rank {#{} 1}
          [{:kind :cascade-candidate :id :fixture :target :fixture
            :precedence (if (= :vector precedence)
                          patterns
                          {:co-apply {:units [:a :b :c]
                                      :descent (:descent precedence)
                                      :patterns (when-not (:missing-patterns? precedence)
                                                  (into {} (map (juxt :id identity)) patterns))}})}]
          model 3 acceptance)))

(deftest bounded-scorer-accepts-co-application-carriers
  (let [independent (coapply-score {:descent []})
        vector-result (coapply-score :vector)
        chain-result (coapply-score {:descent [[:a :b] [:b :c]]})
        malformed (coapply-score {:descent [] :missing-patterns? true})]
    (is (vector? independent) (pr-str independent))
    (is (= :co-application-frontier-theta-v1
           (get-in independent [0 :certificate :node-evaluations 0 :model :semantics])))
    (is (= (get-in vector-result [0 :certificate :g-terms])
           (get-in chain-result [0 :certificate :g-terms]))
        "the list and co-application kernels agree under the full-chain condition")
    (is (= :invalid-bounded-candidates (:kind malformed)))))

;;; ---------------------------------------------------------------------------
;;; Learned A at the emission seam (E-kimi-task-580): a class-emission model
;;; carrying :a-counts composes its terminal emission with
;;; task-learning/emit-learned; before the horizon the emission is untouched.
;;; ---------------------------------------------------------------------------

(def ^:private replay-learned-a
  "The learned A counts of kimi-a-replay-pairs-report.md: initial-a (seed 1)
  advanced once per the 29 replayed terminal consumptions (η 1, ω 1)."
  {:stop-the-line {:focused 2 :related 1 :unrelated 11 :stop-the-line 10}
   :unrelated     {:focused 1 :related 1 :unrelated 5  :stop-the-line 6}
   :related       {:focused 1 :related 1 :unrelated 1  :stop-the-line 1}
   :focused       {:focused 1 :related 1 :unrelated 1  :stop-the-line 1}})

(deftest learned-a-terminal-emission-is-the-learned-column
  (testing "a horizon state reaching acceptance with target class :unrelated emits A(·|:unrelated)"
    (let [target "la-reached"
          accepted [target :accepted]
          model (assoc (class-model {:universe #{accepted} :acceptance #{accepted}
                                     :horizon 1 :target-class {target :unrelated}})
                       :a-counts replay-learned-a)
          answer (om/query model {:op :score :belief {#{accepted} 1}
                                  :tau 1 :target target})]
      (is (= :computed (:status answer)))
      (is (= {:focused 1/13 :related 1/13 :unrelated 5/13 :stop-the-line 6/13}
             (:prediction answer)))))
  (testing "a horizon state not reaching acceptance emits A(·|:stop-the-line)"
    (let [target "la-unreached"
          accepted [target :accepted]
          model (assoc (class-model {:universe #{accepted} :acceptance #{accepted}
                                     :horizon 1 :target-class {target :unrelated}})
                       :a-counts replay-learned-a)
          answer (om/query model {:op :score :belief {#{} 1}
                                  :tau 1 :target target})]
      (is (= :computed (:status answer)))
      (is (= {:focused 1/12 :related 1/24 :unrelated 11/24 :stop-the-line 5/12}
             (:prediction answer)))))
  (testing "without :a-counts the terminal emission stays the one-hot"
    (let [target "la-onehot"
          accepted [target :accepted]
          model (class-model {:universe #{accepted} :acceptance #{accepted}
                              :horizon 1 :target-class {target :unrelated}})
          answer (om/query model {:op :score :belief {#{accepted} 1}
                                  :tau 1 :target target})]
      (is (= {:unrelated 1} (:prediction answer))))))

(deftest learned-a-pre-horizon-emission-is-untouched
  (testing "before the horizon the emission stays {:ending/not-yet-evaluated 1} — the learned A is never consulted"
    (let [target "la-early"
          accepted [target :accepted]
          model (assoc (class-model {:universe #{accepted} :acceptance #{accepted}
                                     :horizon 2 :target-class {target :unrelated}})
                       :a-counts replay-learned-a)
          answer (om/query model {:op :score :belief {#{} 1/2 #{accepted} 1/2}
                                  :tau 1 :target target})]
      (is (= :computed (:status answer)))
      (is (= {:ending/not-yet-evaluated 1} (:prediction answer))))))

;;; ---------------------------------------------------------------------------
;;; R5 (E-kimi-task-582): :class-emission G = risk + ambiguity, ambiguity
;;; computed from the emission — Σ_s belief(s)·H[emission(s)].
;;; ---------------------------------------------------------------------------

(defn- shannon [distribution]
  (- (reduce + 0.0 (for [[_ p] distribution :when (pos? p)]
                     (* (double p) (Math/log (double p)))))))

(defn- modal-risk
  "Q9 build 3: the class risk is the SUM over the two modalities of
  D_KL[q_m || C_m], q_m the prediction's marginal and C_m joe-entry's."
  [q]
  (let [marginals (fom/marginals q)
        kl (fn [dist pref]
             (reduce + 0.0 (for [[o p] dist :when (pos? p)]
                             (* (double p) (Math/log (/ (double p) (double (get pref o))))))))]
    (+ (kl (:completion marginals) (:completion joe-entry))
       (kl (:relevance marginals) (:relevance joe-entry)))))

(deftest class-emission-ambiguity-is-computed-from-the-emission
  (let [target "amb-target"
        accepted [target :accepted]
        ;; A(·|:unrelated) and A(·|:stop-the-line) of the replay-learned A.
        col-unrelated {:focused 1/13 :related 1/13 :unrelated 5/13 :stop-the-line 6/13}
        col-stl {:focused 1/12 :related 1/24 :unrelated 11/24 :stop-the-line 5/12}]
    (testing "one-hot synthetic A: ambiguity is exactly 0.0 and G equals -ln C (point mass)"
      (let [model (class-model {:universe #{accepted} :acceptance #{accepted}
                                :horizon 1 :target-class {target :unrelated}})
            answer (om/query model {:op :score :belief {#{accepted} 1}
                                    :tau 1 :target target})]
        (is (= :computed (:status answer)))
        (is (= 0.0 (:ambiguity answer)))
        (is (< (Math/abs (- (double (:g answer))
                            (- (Math/log 0.025))))
               1e-12)
            "point mass on :unrelated: Q9 build 3 C1(completed) 19/20 * C2(unrelated) 1/38 = 5/200 (was 5/100)")))
    (testing "learned A, point-mass belief on a state emitting A(·|:unrelated): ambiguity = H[A(·|:unrelated)]"
      (let [model (assoc (class-model {:universe #{accepted} :acceptance #{accepted}
                                       :horizon 1 :target-class {target :unrelated}})
                         :a-counts replay-learned-a)
            answer (om/query model {:op :score :belief {#{accepted} 1}
                                    :tau 1 :target target})
            hand-h (shannon col-unrelated)
            hand-risk (modal-risk col-unrelated)]
        (is (= :computed (:status answer)))
        (is (> (:ambiguity answer) 0.0))
        (is (< (Math/abs (- (:ambiguity answer) hand-h)) 1e-12)
            "ambiguity = H[A(·|:unrelated)], hand-checked")
        (is (< (Math/abs (- (double (:g answer)) (+ hand-risk hand-h))) 1e-9)
            "G = risk + ambiguity")))
    (testing "mixed belief over two states with different columns: ambiguity is the q-weighted mean of the two entropies"
      (let [model (assoc (class-model {:universe #{accepted} :acceptance #{accepted}
                                       :horizon 1 :target-class {target :unrelated}})
                         :a-counts replay-learned-a)
            answer (om/query model {:op :score :belief {#{accepted} 1/4 #{} 3/4}
                                    :tau 1 :target target})
            hand-h (+ (* 0.25 (shannon col-unrelated))
                      (* 0.75 (shannon col-stl)))
            q-mixed (merge-with + (update-vals col-unrelated #(* 1/4 %))
                                (update-vals col-stl #(* 3/4 %)))
            hand-risk (modal-risk q-mixed)]
        (is (= :computed (:status answer)))
        (is (= q-mixed (:prediction answer)))
        (is (< (Math/abs (- (:ambiguity answer) hand-h)) 1e-12)
            "ambiguity = 1/4·H[A(·|:unrelated)] + 3/4·H[A(·|:stop-the-line)], hand-checked")
        (is (< (Math/abs (- (double (:g answer)) (+ hand-risk hand-h))) 1e-9)
            "G = risk + ambiguity")))
    (testing "pre-horizon emission {:ending/not-yet-evaluated 1} has H = 0: ambiguity 0.0 with the learned A present"
      (let [model (assoc (class-model {:universe #{accepted} :acceptance #{accepted}
                                       :horizon 2 :target-class {target :unrelated}})
                         :a-counts replay-learned-a)
            answer (om/query model {:op :score :belief {#{} 1/2 #{accepted} 1/2}
                                    :tau 1 :target target})]
        (is (= :computed (:status answer)))
        (is (= 0.0 (:ambiguity answer)))))))
