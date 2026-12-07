;; Same inputs, same value: the observation envelope the judge builds on a click (R2).
;;
;;   clojure -M scripts/wm_alignment_r2_envelope.clj      exit 0 only if every case agrees
;;
;; Lean: DarkTower.WarMachine.EngineeringObservationEnvelope (mathlib4 darktower f6c8668430), an engineering
;; module. Each case below is one named theorem there; the expected value is that theorem's right-hand side,
;; written as the Clojure value (rationals as doubles, source path ["loop-health" "overall"] as keywords).
;; Clojure: futon2.aif.observation/observation-envelope, on the result of observe where the theorem's
;; docstring says so.
;; An observed value is kept only when it is a finite number in [0,1]; otherwise the entry is :invalid with a
;; reason and no :value (Lean: taggedValue_observed_in_unit_interval states the range in general). The Lean
;; keeps the refused value itself where the Clojure keeps its printed form under :raw; the cases compare :raw
;; with pr-str of that value.
;; What this does NOT show: anything about observe's fourteen projections beyond the one fixture, or the
;; other observation grains in RD-R2.
(require '[futon2.aif.observation :as o])
(def all {:loop-health {:overall 0.1} :support-attack {:support-coverage 0.2 :attack-coverage 0.3}
          :mission-triage {:health 0.4}
          :graph {:dynamics {:commit-percentages {:stack 0.5 :consulting 0.6 :portfolio 0.7 :mathematics 0.8}
                             :ticks [:a :b :c :d]}
                  :summary {:active-repos 2 :total-repos 4 :total-sorrys 3 :coupling-edges 2 :ticks-firing 2}}
          :frames {:depositing-signal 0.9} :annotation-graph {:health 1.0}})
(def path [[:loop-health :overall]])
(def source-absent {:variant :absent :reason :source-field-missing :paths path :coerced-to 0.0})
(def no-meta {:variant :absent :reason :status-metadata-missing})
(defn ch [e c] (get-in e [:channels c]))
(defn close? [a b] (if (and (number? a) (number? b)) (< (Math/abs (- (double a) (double b))) 1e-12) (= a b)))
(defn same? [lean clj]
  (cond (and (map? lean) (map? clj)) (and (= (set (keys lean)) (set (keys clj)))
                                          (every? #(same? (lean %) (clj %)) (keys lean)))
        (and (sequential? lean) (sequential? clj)) (and (= (count lean) (count clj)) (every? true? (map same? lean clj)))
        :else (close? lean clj)))
(def cases
  [{:case "allPresentNumeric"
    :lean [:futon2.aif/tagged-observation
           (mapv (fn [v] {:variant :observed :value v})
                 [1/10 1/5 3/10 2/5 1/2 3/5 7/10 4/5 1/2 3/10 1/3 1/2 9/10 1])]
    :clojure (let [e (o/observation-envelope (o/observe all))]
               [(:type e) (mapv #(ch e %) o/observation-channels)])}
   {:case "sourceFieldAbsent"
    :lean (assoc source-absent :value 0)
    :clojure (ch (o/observation-envelope (o/observe {:loop-health {}})) :loop-health)}
   {:case "observedNonNumeric"
    :lean {:variant :invalid :reason :not-a-number :raw (pr-str "bad")}
    :clojure (ch (o/observation-envelope (o/observe {:loop-health {:overall "bad"}})) :loop-health)}
   {:case "observedOutOfRange"
    :lean {:variant :invalid :reason :out-of-range :raw (pr-str 1.5)}
    :clojure (ch (o/observation-envelope (o/observe {:loop-health {:overall 1.5}})) :loop-health)}
   {:case "statusMetadataMissing"
    :lean [(assoc no-meta :value 7/10) (assoc no-meta :value 0)]
    :clojure (let [e (o/observation-envelope {:loop-health 0.7})] [(ch e :loop-health) (ch e :mission-health)])}
   {:case "observedNonFinite"
    :lean {:variant :invalid :reason :not-finite :raw (pr-str ##NaN)}
    :clojure (ch (o/observation-envelope (o/observe {:loop-health {:overall ##NaN}})) :loop-health)}
   {:case "observedRangeEnds"
    :lean [{:variant :observed :value 1} {:variant :observed :value 0}]
    :clojure [(ch (o/observation-envelope (o/observe {:loop-health {:overall 1}})) :loop-health)
              (ch (o/observation-envelope (o/observe {:loop-health {:overall 0}})) :loop-health)]}
   {:case "explicitNullWithoutCoercionIsKept"
    :lean (assoc no-meta :value nil)
    :clojure (ch (o/observation-envelope
                  (with-meta {:loop-health nil}
                    {:futon2.aif.observation/channel-statuses {:loop-health no-meta}})) :loop-health)}
   {:case "missingValueDefaultsZero"
    :lean (assoc no-meta :value 0)
    :clojure (ch (o/observation-envelope {}) :mission-health)}
   {:case "explicitNilSourceFieldAbsent"
    :lean (assoc source-absent :value 0)
    :clojure (ch (o/observation-envelope (o/observe {:loop-health {:overall nil}})) :loop-health)}])
(def checked (mapv #(assoc % :agree? (same? (:lean %) (:clojure %))) cases))
(doseq [{:keys [case agree? lean clojure]} checked]
  (println (format "%-30s %s" case (if agree? "agree" (str "DIFFER  lean " (pr-str lean) "  clojure " (pr-str clojure))))))
(println (str (count (filter :agree? checked)) " of " (count checked) " agree"))
(shutdown-agents)
(System/exit (if (every? :agree? checked) 0 1))
