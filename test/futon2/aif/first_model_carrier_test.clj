(ns futon2.aif.first-model-carrier-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.first-model-carrier :as carrier]))

(defn- pin [digit path]
  {:path path :sha256 (apply str (repeat 64 digit))})

(def base
  {:ending {:status :ready
            :run-id "run-1"
            :ending-class :unrelated
            :record-pin (pin "1" "records/run-1.edn")
            :completion-pin (apply str (repeat 64 "2"))}
   :record-facts {:run/id "run-1"
                  :observed-gain :one
                  :failure {:absent :no-failure}}
   :lower {:schema/id :wm/lower-producer-receipt-v1
           :run/id "lower-run-1"
           :model-pin (pin "3" "models/lower.edn")
           :record-pin (pin "4" "records/lower.edn")
           :checker-receipt-pin (pin "5" "checks/lower.edn")
           :outcomes [:open :eased]
           :received? true
           :vector [1/4 3/4]}})

(deftest completed-run-becomes-four-kinds
  (let [{:keys [status observation]} (carrier/adapt base)]
    (is (= :ready status))
    (is (= carrier/kind-order (:kind-order observation)))
    (is (= {:completion :completed :station :no-jam
            :relevance :irrelevant :ready-gain :one}
           (:projection observation)))
    (is (= [1/4 3/4] (get-in observation [:kinds 0 :vector])))
    (is (= 1 (reduce + (get-in observation [:kinds 1 :vector]))))))

(deftest stopped-abstention-carries-station-and-report
  (let [input (-> base
                  (assoc-in [:ending :ending-class] :stop-the-line)
                  (assoc-in [:record-facts :observed-gain] :none)
                  (assoc-in [:record-facts :failure]
                            {:kind :abstained :stage :selection
                             :error "no addressable action"})
                  (assoc :incident-report-pin (pin "6" "reports/run-1.md")))
        result (carrier/adapt input)]
    (is (= :ready (:status result)))
    (is (= {:completion :stopped :station :selection
            :relevance :pending :ready-gain :none}
           (get-in result [:observation :projection])))
    (is (= :selection (get-in result [:observation :incident :runtime-stage])))))

(deftest boundary-falsifiers-refuse-by-name
  (let [abstained (-> base
                      (assoc-in [:ending :ending-class] :stop-the-line)
                      (assoc-in [:record-facts :failure]
                                {:kind :abstained :stage :selection}))
        cases
        [[:ending/not-verified (assoc-in base [:ending :status] :deferred)]
         [:record/run-identity (assoc-in base [:record-facts :run/id] "other")]
         [:lower/receipt-required (dissoc base :lower)]
         [:lower/pins (update base :lower dissoc :checker-receipt-pin)]
         [:lower/masked-nonzero (assoc-in base [:lower :received?] false)]
         [:ending/unmapped (assoc-in base [:ending :ending-class] :new-ending)]
         [:ending/failure-mismatch (assoc-in base [:ending :ending-class] :stop-the-line)]
         [:stage/unmapped (-> abstained
                              (assoc-in [:record-facts :failure :kind] :debugger/aborted)
                              (assoc-in [:record-facts :failure :stage] :new-stage))]
         [:incident/report-required abstained]
         [:ready-gain/unmapped (assoc-in base [:record-facts :observed-gain] :unknown)]]]
    (doseq [[reason input] cases]
      (testing (name reason)
        (is (= {:status :refused :reason reason}
               (select-keys (carrier/adapt input) [:status :reason])))))))
