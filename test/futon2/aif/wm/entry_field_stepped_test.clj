(ns futon2.aif.wm.entry-field-stepped-test
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.aif.wm.entry-field :as field]
            [futon2.aif.wm.entry-field-stepped :as stepped]))

(def ^:private reading
  {:status :ok :entries [{:id "M-one" :tag :admitted}]
   :selectable #{"M-one"} :counts {:admitted 1 :selectable 1}})

(use-fixtures :each
  (fn [run]
    (try
      (run)
      (finally
        (debugger/detach!)
        (doseq [bp (debugger/armed-breakpoints)]
          (debugger/clear-breakpoint! bp))
        (is (empty? (debugger/stopped)))))))

(deftest only-run-and-ledger
  (is (= '([run-id ledger]) (:arglists (meta #'stepped/field-step))))
  (is (= [:after :field] stepped/breakpoint)))

(deftest detached-and-wrong-name
  (let [calls (atom 0)
        ledger (debugger/new-dwell-ledger "field")]
    (with-redefs [field/read-field! (fn [] (swap! calls inc) reading)
                  debugger/await-restart! (fn [& _] {:action :abort})]
      (debugger/arm-breakpoint! [:after :field])
      (is (identical? reading (stepped/field-step "field" ledger)))
      (is (= 1 @calls))
      (debugger/clear-breakpoint! [:after :field])
      (debugger/attach!)
      (debugger/arm-breakpoint! [:after :dispatch])
      (is (identical? reading (stepped/field-step "field" ledger)))
      (is (= 2 @calls))
      (is (empty? (:receipts @ledger))))))

(defn- wait-for-stop [run-id worker]
  (loop [remaining 1000]
    (let [stop (first (filter #(= run-id (:run-id %)) (debugger/stopped)))]
      (cond
        stop stop
        (realized? worker) (throw (ex-info "Worker ended before stop" {:run-id run-id}))
        (zero? remaining) (throw (ex-info "Timed out waiting for stop" {:run-id run-id}))
        :else (do (Thread/sleep 5) (recur (dec remaining)))))))

(defn- stopped-step [value restart]
  (let [run-id (str (random-uuid))
        ledger (debugger/new-dwell-ledger run-id)
        calls (atom 0)]
    (debugger/attach!)
    (debugger/arm-breakpoint! [:after :field])
    (with-redefs [field/read-field! (fn [] (swap! calls inc) value)]
      (let [worker (future (stepped/field-step run-id ledger))]
        (try
          (let [stop (wait-for-stop run-id worker)
                held (debugger/stop-value run-id)]
            (is (= :field (:phase stop)))
            (is (= :wm/phase-breakpoint (get-in stop [:condition :kind])))
            (is (identical? value held))
            (is (= 1 @calls))
            (stepped/continue! run-id restart)
            (let [result (deref worker 5000 ::timeout)]
              (is (= 1 @calls))
              (is (= [{:phase :field :restart-choice restart}]
                     (mapv #(select-keys % [:phase :restart-choice]) (:receipts @ledger))))
              (is (empty? (:errors @ledger)))
              (is (empty? (debugger/stopped)))
              (if (= :abort restart)
                (is (= {:status :aborted :reason :operator-abort :run-id run-id} result))
                (is (identical? held result)))))
          (finally
            (when (some #(= run-id (:run-id %)) (debugger/stopped))
              (try (stepped/continue! run-id :abort)
                   (catch clojure.lang.ExceptionInfo _ nil)))
            (when-not (realized? worker)
              (deref worker 5000 ::timeout))))))))

(deftest retained-reading-and-refusal
  (stopped-step reading :continue)
  (stopped-step {:status :refused :reason :links-unread} :continue))

(deftest operator-abort
  (stopped-step reading :abort))

(deftest invalid-restarts-never-reach-debugger
  (let [delivered (atom [])]
    (with-redefs [debugger/continue! (fn [_ restart] (swap! delivered conj restart))]
      (doseq [restart [:retry [:use-value {:status :ok}] [:value :other] :value]]
        (is (= :field/invalid-restart
               (try (stepped/continue! "field" restart)
                    (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))))
      (is (empty? @delivered)))))
