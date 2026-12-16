(ns futon2.aif.wm-surface-census-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm-surface-census :as census]))

(def pin (apply str (repeat 64 "a")))
(def complete
  {:schema/id census/schema
   :surfaces [{:surface/id :entry :kind :entrypoint :disposition :preserve
               :path "scripts/click.sh" :sha256 pin :reachability :direct}
              {:surface/id :selector :kind :var :disposition :build
               :path "src/selector.clj" :sha256 pin :reachability :transitive}
              {:surface/id :old-heal :kind :var :disposition :retract
               :path "src/old.clj" :reachability :unreachable}]
   :coverage {:status :complete :unknown-reachability false}})

(deftest complete-classified-surface-passes
  (let [result (census/check complete)]
    (is (:valid? result))
    (is (= 3 (get-in result [:counts :surfaces])))
    (is (= 2 (get-in result [:counts :reachable])))))

(deftest plausible-surplus-and-coverage-errors-refuse
  (doseq [[label bad clause]
          [[:unclassified (update complete :surfaces conj
                                  {:surface/id :hidden :kind :effect
                                   :path "hidden" :sha256 pin
                                   :reachability :transitive})
            :all-classified]
           [:duplicate (update complete :surfaces conj (first (:surfaces complete)))
            :unique-identities]
           [:dynamic-unknown (assoc-in complete [:surfaces 1 :reachability] :unknown)
            :reachability-decided]
           [:unpinned-reachable (dissoc (get-in complete [:surfaces 1]) :sha256)
            :reachable-sources-pinned]
           [:incomplete-coverage (assoc-in complete [:coverage :status] :incomplete)
            :coverage-complete]]]
    (testing (name label)
      (let [bad (if (= label :unpinned-reachable)
                  (assoc-in complete [:surfaces 1] bad)
                  bad)
            result (census/check bad)]
        (is (false? (:valid? result)))
        (is (false? (get-in result [:clauses clause])))))))
