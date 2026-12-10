(ns futon2.report.preference-schedule-decision-test
  "CTAU-REC-I: record the consumed token and class schedules, without scoring changes."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.cascade-model-manifest :as manifest]
            [futon2.aif.cascade-shape-g :as shape-g]
            [futon2.aif.live-c :as live-c]
            [futon2.aif.locator-fixtures :as locfix]
            [futon2.aif.policy-prefix-admission :as prefix-admission]
            [futon2.report.cascade-decision-test :as fixture]
            [futon2.aif.wm.cascade-decision :as wm-cd]
            [futon2.aif.reading-policy-preference :as pref]
            [futon2.test-support.reading-route :as route]))

(defn- assembled [declaration]
  (let [target (or (:target declaration) fixture/tick-1-target)
        sources (into {}
                      (map (fn [[k v]]
                             [k (if (and (map? v) (contains? v fixture/tick-1-target))
                                  (-> v
                                      (dissoc fixture/tick-1-target)
                                      (assoc target (get v fixture/tick-1-target)))
                                  v)]))
                      fixture/tick-1-sources)
        sources (cond-> (assoc sources :horizon-steps 2)
                  declaration
                  (assoc :preference-schedules {target (live-c/preference-schedule declaration)}
                         :preference-scales {target (live-c/preference-scales declaration)}))]
    (#'fixture/assemble*
     {:targets [target] :sources (locfix/locate-all sources)})))

(defn- declared-source []
  (edn/read-string
   (slurp (io/resource "wm/cascade-sources/M-f11-find-production-successor.edn"))))

(defn- problem [assembled]
  (assoc (get-in assembled [:problems 0 :cascade-problem])
         :target (get-in assembled [:problems 0 :target])))

(defn- admitted-history
  "One explicit policy-grain prefix step for every constructed menu policy."
  [assembled]
  {:steps
   (mapv (fn [i {:keys [target candidate-id precedence]}]
           (let [policy-key (prefix-admission/candidate-key
                             {:id candidate-id
                              :target target
                              :precedence precedence})]
             {:step {:status :present
                     :policy-key policy-key
                     :occurrence {:flight "preference-schedule-fixture"
                                  :click (str "run-" i)}
                     :s-prev {:value {#{} 1}}
                     :q {#{} 1}
                     :f 0.0}
              :path "preference-schedule-decision-test"
              :sha256 "fixture"}))
         (range)
         (mapcat (fn [{:keys [target constructed-candidates]}]
                   (conj (mapv #(assoc % :target target) constructed-candidates)
                         {:candidate-id :C0 :target target :precedence []}))
                 (:problems assembled)))
   :read []
   :unread []})

(defn- lane [assembled]
  (wm-cd/cascade-lane
   (problem assembled)
   {:conditioning-steps (admitted-history assembled)}))

(defn- placement-matches-consumption?
  "Compare the record's claimed family with real preference-member at every tau.
   This uses nonzero utility and T=2, so terminal and every-step differ."
  [record spec universe horizon]
  (let [claimed (assoc spec :c-schedule
                       {:placement {:value (:placement record)}
                        :elsewhere {:value :uniform-over-non-ruled-zero}})]
    (every? (fn [tau]
              (= (manifest/preference-member spec universe horizon tau)
                 (manifest/preference-member claimed universe horizon tau)))
            (range 1 (inc horizon)))))

;; The named terminal C is cascade-shape-g/terminal-class-preference, read
;; here directly (R19 piece 5 removed the 55/35/5/5 copy that this test used
;; to read). Its value, restated by hand from the counts in its docstring:
;; counts 55/35/5/5 for the four endings plus 15 for the null outcome, total
;; 115, so 55/115 = 11/23, 35/115 = 7/23, 5/115 = 1/23 (twice) and
;; 15/115 = 3/23; the sum is 23/23 = 1.
;;
;; This test's definition: the closing endings are the three relation classes
;; (a completed reading of the target), and the non-closing ending is
;; :stop-the-line. The null :ending/not-yet-evaluated is neither. It is not an
;; ending: class-emission-model emits it at every step before the horizon,
;; meaning "no terminal class observed yet", so it is not a completion and not
;; a refusal to complete. It therefore enters no closing/non-closing pair; it
;; is counted only in the normalization, and the key-set check below makes
;; sure every class of C is accounted for as closing, non-closing or null.
;;
;; The pairs, from the values: focused 11/23 > 1/23 and related 7/23 > 1/23
;; are strict; unrelated 1/23 = 1/23 is not. Renormalizing by 115 instead of
;; 100 keeps the four endings' ratios, so the Q9 tie is unchanged.
(deftest q9-characterization-the-declared-c-has-one-nonstrict-completion-pair
  (let [c shape-g/terminal-class-preference
        closing [:focused :related :unrelated]
        non-closing :stop-the-line
        null :ending/not-yet-evaluated
        pairs (mapv (fn [ending]
                      {:ending ending
                       :strict? (> (get c ending) (get c non-closing))})
                    closing)]
    (is (= {:focused 11/23 :related 7/23 :unrelated 1/23 :stop-the-line 1/23
            null 3/23}
           c)
        "the named C, restated by hand")
    (is (= (set (keys c)) (conj (set closing) non-closing null))
        "every class of C is closing, non-closing or the null")
    (is (= 1 (reduce + (vals c))) "C is normalized")
    (is (= 3 (count pairs)))
    (is (= 2 (count (filter :strict? pairs))))
    (is (= [{:ending :unrelated :strict? false}]
           (vec (remove :strict? pairs))))))

(deftest token-placement-and-scales-are-the-consumed-values
  (doseq [[declaration placement source]
          [[(declared-source) :terminal [:declared (:target (declared-source))]]
           [nil :every-step :defaulted]]]
    (testing (str source)
      (let [a (assembled declaration)
            lane (lane a)
            spec (get-in (meta (:ranked lane)) [:cascade-scoring :spec])
            record (get-in lane [:decision :preference-schedule])
            universe (get-in (meta (:ranked lane)) [:cascade-scoring :universe])]
        (is (nil? (:stopped-at lane)) (pr-str (:refusal lane)))
        (is (= {:schema :wm/preference-schedule-v1 :family :token
                :placement placement :source source :weights-ruling :none-found
                :lam (:lam spec) :mu (:mu spec)} record))
        (is (placement-matches-consumption? record spec universe 2))
        (is (not (placement-matches-consumption?
                  (assoc record :placement (if (= placement :terminal) :every-step :terminal))
                  spec universe 2))
            "BAD CASE: a contradictory placement fails against the real member")))))

(deftest missing-schedule-does-not-introduce-a-scorer-default
  (let [a (assembled nil)
        p (update (problem a) :cascade-spec dissoc :c-schedule)
        lane (wm-cd/cascade-lane
              p {:conditioning-steps (admitted-history a)})
        spec (get-in (meta (:ranked lane)) [:cascade-scoring :spec])
        record (get-in lane [:decision :preference-schedule])]
    (is (not (contains? spec :c-schedule)))
    (is (= [:every-step :defaulted] ((juxt :placement :source) record)))
    (is (placement-matches-consumption? record spec (set (:want spec)) 2))))

(deftest scales-come-from-scored-spec-not-default-definitions
  (let [a (assembled nil)
        p (update (problem a) :cascade-spec assoc :lam 7/3 :mu 2/5)
        lane (wm-cd/cascade-lane
              p {:conditioning-steps (admitted-history a)})]
    (is (= [7/3 2/5]
           ((juxt :lam :mu) (get-in lane [:decision :preference-schedule]))))))

(deftest joint-record-carries-class-and-retains-lane-token-receipt
  ;; Migrated 2026-10-15 (Q5 route ledger). Retired: the class preference
  ;; schedule on the joint decision and the lane's token schedule (codex-68
  ;; ruling: shape-policy C is the decision C). The joint record now
  ;; carries the certified C of every compared policy and live C's role.
  (route/with-empty-learning-ledger
   (fn []
     (let [r (route/decide (route/fixture))
           cert (get-in r [:decision :selection-certificate])]
       (is (= (count (:candidates cert)) (count (:preference-receipts cert))))
       (is (every? #(= :certified (:status %)) (:preference-receipts cert)))
       (is (= pref/receipt-schema (get-in cert [:preference :certified-by])))
       (is (= :observation-only (get-in cert [:preference :live-c])))
       (is (nil? (get-in r [:decision :preference-schedule]))
           "no class schedule is recorded as the decision's C")))))

(deftest writes-do-not-change-scores
  (doseq [declaration [(declared-source) nil]]
    (let [a (assembled declaration)
          p (problem a)
          opts {:conditioning-steps (admitted-history a)}
          with-write (wm-cd/cascade-lane p opts)
          without-write (with-redefs [wm-cd/token-preference-schedule (constantly nil)]
                          (wm-cd/cascade-lane p opts))]
      (is (some? (get-in with-write [:decision :preference-schedule])))
      (is (nil? (get-in without-write [:decision :preference-schedule])))
      (is (= (pr-str (:ranked with-write)) (pr-str (:ranked without-write))))
      (is (= (pr-str (dissoc (:decision with-write) :preference-schedule))
             (pr-str (dissoc (:decision without-write) :preference-schedule))))))
  ;; Migrated 2026-10-15 (Q5 route ledger): on the reading-family decision
  ;; the recorded preference (the certified receipts) is a record, not an
  ;; input: replacing what is recorded leaves the score unchanged.
  (route/with-empty-learning-ledger
   (fn []
     (let [fx (route/fixture)
           with-record (:decision (route/decide fx))
           certify pref/certify
           without-record (with-redefs [pref/certify (fn [r] (select-keys (certify r) [:status]))]
                            (:decision (route/decide fx)))
           score #(pr-str (select-keys % [:action :softmax-weights :selection-law]))]
       (is (seq (get-in with-record [:selection-certificate :preference-receipts 0 :preference])))
       (is (nil? (get-in without-record [:selection-certificate :preference-receipts 0 :preference])))
       (is (= (score with-record) (score without-record)))))))

(deftest missing-policy-history-refuses-at-r14
  (let [lane (wm-cd/cascade-lane (problem (assembled nil)))]
    (is (= :R14 (:stopped-at lane)))
    (is (= :free-energy-not-supplied
           (get-in lane [:refusal :data :refusal :kind])))
    (is (seq (get-in lane [:refusal :data :refusal :detail :candidate-ids])))))
