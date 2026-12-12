(ns futon2.aif.full-loop-runner-want-execution-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.want-cascade-acceptance :as acceptance]
            [futon2.aif.want-reading-policies :as reading-policies]))

(def cascade
  {:id "want/c1"
   :cascade-id "want/c1"
   :nodes [{:row 3 :pattern "p/one"}]})

(def score (acceptance/score cascade {}))

(def entry
  {:action (assoc cascade :cascade-digest "canonical" :target "M-test"
                 :precedence (reading-policies/precedence cascade "M-test" {}))
   :controller-score (:G score)
   :G-efe (:G score)
   :score-law {:scorer :futon2.aif.want-cascade-acceptance/score}
   :canonical-cascade {:digest "canonical"}})

(defn outer-selection []
  (let [base {:cascade-id "outer/c1"
              :cascade-digest "outer-digest"
              :chosen-class {:id "chosen"}
              :selection {:selected {:target "M-test"}}}]
    (assoc base :enactment
           {:mode :implementation
            :outer-cascade-id "outer/c1"
            :selection-sha (outer-select/enactment-selection-sha base)})))

(def precision-menu
  [{:cascade-id "want/c1" :habit 1.0 :f 0.0 :f-status :computed :score {:G (:G score)}}])

(def opts
  {:test-history {}
   :q6/predecessor {:status :absent :reason :no-earlier-started-run}
   :r20/makeup {:precision-iterations 1 :makeup/sha256 "fixture"}
   :want-execution-fn (fn [_ _] {:entry entry :policies precision-menu})})

(deftest outer-selection-runs-want-execution-once-without-the-judge
  (let [calls (atom 0)
        local-opts (assoc opts :want-execution-fn
                          (fn [_ _]
                            (swap! calls inc)
                            {:entry entry :policies precision-menu}))]
    ;; the input builders (b0-2..b0-4) read live sources; their own tests
    ;; cover them, so they are stubbed here
    ;; S6 piece 2: runtime/selection-judge, redefined here to throw if
    ;; called, is deleted; nothing can call it
    (with-redefs [runner/want-mission-inputs (fn [_ _] {})
                  runner/want-recruitment-inputs (fn [_] {})
                  runner/want-authoring-inputs (fn [_] {})]
      (let [result (runner/run-want-selection local-opts (outer-selection))
            selection (:selection result)]
        (is (= 1 @calls))
        (is (= entry (:entry result)))
        (is (= (assoc (outer-selection) :id (str "outer-selection/"
                                                 (get-in (outer-selection) [:enactment :selection-sha])))
               (dissoc selection :reading-precision-carry :beta :selection-order
                       :test-history-source :f-census)))
        ;; R14 B2b: no census is configured here, and the selection says so
        (is (= {:status :absent :reason :census-not-configured} (:f-census selection)))
        (is (= :r20-computed (get-in selection [:beta :status])))
        (is (number? (get-in selection [:beta :value])))
        (testing "the selection record names its menu, tie rule and test-history source"
          (is (= ["want/c1"] (get-in selection [:beta :menu :policy-ids])))
          (is (= runner/want-selection-tie-rule (:selection-order selection)))
          (is (= {:status :absent :reason :no-test-record-source :prior :beta-1-1}
                 (:test-history-source selection)))
          (is (= (get-in selection [:beta]) (get-in result [:judgement :decision :beta]))))))))

(deftest executed-cascade-must-be-the-bound-canonical-cascade
  (let [e (try (runner/validate-want-execution!
                entry {:status :cascade-ready :cascade-digest "other"})
               nil
               (catch clojure.lang.ExceptionInfo e e))]
    (is (= :want-execution/executed-not-canonical
           (:failure-kind (ex-data e))))))

(deftest the-check-reads-the-cascade-the-execution-says-it-ran
  ;; the open branch of execute-selected-cascade! reports the COMPILED digest
  ;; as :cascade-digest and the canonical one as :selected-cascade-digest
  (let [held {:status :cascade-enactment-open :cascade-digest "compiled"
              :selected-cascade-digest "canonical"}]
    (is (= held (runner/validate-want-execution! entry held)))
    (is (= :want-execution/executed-not-canonical
           (:failure-kind
            (ex-data (try (runner/validate-want-execution!
                           entry (assoc held :selected-cascade-digest "other"
                                        :cascade-digest "canonical"))
                          nil
                          (catch clojure.lang.ExceptionInfo e e))))))))

(deftest recorded-score-must-equal-the-lean-port
  (let [e (try (runner/validate-want-score! opts (assoc entry :controller-score 99.0))
               nil
               (catch clojure.lang.ExceptionInfo e e))]
    (is (= :want-execution/score-not-lean-port
           (:failure-kind (ex-data e))))))

(deftest a-precedence-changed-after-scoring-is-refused
  ;; the bad case for claude-27's constraint 1: the score still matches (it
  ;; reads only the nodes), and the canonical digest does not cover the
  ;; precedence, so only this check stands between a changed arrangement of
  ;; units and execution
  (is (= entry (runner/validate-want-score! opts entry)) "the producer's precedence passes")
  (doseq [[label changed]
          {"a unit added"
           (update-in entry [:action :precedence :co-apply :units] conj [9 "p/extra"])
           "a unit's chance raised"
           (assoc-in entry [:action :precedence :co-apply :patterns [3 "p/one"] :theta] 1)
           "no precedence at all"
           (update entry :action dissoc :precedence)}]
    (let [e (try (runner/validate-want-score! opts changed)
                 nil
                 (catch clojure.lang.ExceptionInfo e e))]
      (is (= :want-execution/precedence-not-scored (:failure-kind (ex-data e))) label))))

(deftest missing-f-records-typed-beta-absence
  (let [beta (:beta (runner/want-selection-precision
                     opts [{:cascade-id "want/c1" :habit 1.0 :score {:G (:G score)}}]))]
    (is (= :absent (:status beta)))
    (is (= :missing-f (:reason beta)))
    (is (= {:not-supplied 1} (:f-statuses beta)))
    (is (= ["want/c1"] (get-in beta [:menu :policy-ids])))))

;; ticket build 3b (claude-11's ruling): the close-time want accounting is
;; built for a mission close and for the seam-decorated ticket preparation
;; action only, never for any other T- target

(deftest the-accounting-gate-admits-only-mission-and-ticket-preparation-closes
  (let [gate @#'runner/mission-or-ticket-preparation-close?
        want ["T-x" "recomputable on every run"]
        prep {:target "T-x" :want [want]
              :ticket-readiness {:increment :preparation}
              :observation-locators {want {:class :C3}}}]
    (is (true? (gate prep)) "the seam-decorated preparation action")
    (is (true? (gate {:target "M-test" :want ["a"]})) "a mission close")
    (is (false? (gate (dissoc prep :ticket-readiness)))
        "a T- action the seam did not decorate")
    (is (false? (gate (assoc-in prep [:ticket-readiness :increment] :other)))
        "a T- action whose readiness row is not a preparation increment")
    (is (false? (gate (assoc prep :want [])))
        "a preparation action declaring no want")
    (is (false? (gate {:target "M-test" :want ["a"]
                       :type :repair-machine-failure}))
        "a machine repair is not a mission close")))
