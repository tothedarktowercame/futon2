(ns futon2.aif.selection-refusal-record-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runner :as runner]))

(def missing-provider :outer-policy-evidence-provider-required)
(def source-pin {:path "fixtures/selection.edn" :sha256 (apply str (repeat 64 "a"))})

(deftest refusal-retention-is-bounded-and-reports-truncation
  (let [detail (#'runner/failure-detail
                {:refusals (vec (repeat 40 {:kind missing-provider}))})]
    (is (= 33 (count (:refusals detail))))
    (is (= {:omitted :entry-limit} (last (:refusals detail))))))

(deftest harm-declined-retains-the-complete-small-match
  (let [match {:rule :H2
               :declined-action {:operation :git-push :repo "/repo"
                                  :remote "origin" :ref "refs/heads/main"
                                  :force? true}
               :declined-action-digest (apply str (repeat 64 "a"))}
        failure (#'runner/run-record-failure
                 {:data {:failure-kind :harm-declined
                         :failure-stage :author-wait
                         :error "Author declined an approved harmful action"
                         :error-data {:outcome :harm-declined
                                      :harm-match match}}})]
    (is (= :harm-declined (:kind failure)))
    (is (= match (get-in failure [:detail :harm-match])))))

(deftest mission-refresh-failure-retains-bounded-diagnostic
  (let [stale (mapv (fn [n] {:id (str "M-" n) :large (apply str (repeat 1000 "x"))})
                    (range 8))
        refresh (#'runner/refresh-record
                 (fn []
                   (throw (ex-info "stale"
                                   {:kind :mission-substrate-freshness-unestablished
                                    :scanned 8 :errors [{:large "not retained"}]
                                    :stale stale}))))
        detail (#'runner/failure-detail {:error (:error refresh)})]
    (is (= 8 (get-in detail [:error :stale-count])))
    (is (= 1 (get-in detail [:error :error-count])))
    (is (= ["M-0" "M-1" "M-2" "M-3" "M-4"]
           (get-in detail [:error :stale-ids])))
    (is (not (contains? (get detail :error) :stale)))
    (is (not (contains? detail :omitted)))))

