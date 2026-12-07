(ns futon2.aif.full-loop-runner-want-execution-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.want-cascade-acceptance :as acceptance]))

(def cascade
  {:id "want/c1"
   :cascade-id "want/c1"
   :nodes [{:row 3 :pattern "p/one"}]})

(def score (acceptance/score cascade {}))

(def entry
  {:action (assoc cascade :cascade-digest "canonical")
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
  [{:cascade-id "want/c1" :habit 1.0 :f 0.0 :score {:G (:G score)}}])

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
    (with-redefs [runtime/selection-judge
                  (fn [& _] (throw (ex-info "old judge called" {})))]
      (let [result (runner/run-want-selection local-opts (outer-selection))]
        (is (= 1 @calls))
        (is (= entry (:entry result)))
        (is (= (outer-selection)
               (dissoc (:selection result) :reading-precision-carry :beta)))
        (is (= :r20-computed (get-in result [:selection :beta :status])))
        (is (number? (get-in result [:selection :beta :value])))))))

(deftest executed-cascade-must-be-the-bound-canonical-cascade
  (let [e (try (runner/validate-want-execution!
                entry {:status :cascade-ready :cascade-digest "other"})
               nil
               (catch clojure.lang.ExceptionInfo e e))]
    (is (= :want-execution/executed-not-canonical
           (:failure-kind (ex-data e))))))

(deftest recorded-score-must-equal-the-lean-port
  (let [e (try (runner/validate-want-score! opts (assoc entry :controller-score 99.0))
               nil
               (catch clojure.lang.ExceptionInfo e e))]
    (is (= :want-execution/score-not-lean-port
           (:failure-kind (ex-data e))))))

(deftest missing-f-records-typed-beta-absence
  (is (= {:beta {:status :absent :reason :missing-f}}
         (runner/want-selection-precision
          opts [{:cascade-id "want/c1" :habit 1.0 :score {:G (:G score)}}]))))
