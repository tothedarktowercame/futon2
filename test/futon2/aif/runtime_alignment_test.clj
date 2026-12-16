(ns futon2.aif.runtime-alignment-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.runtime-alignment :as alignment]))

(def good
  {:run-id "run-1" :click-id "click-1" :self-heal-enabled? false
   :aligned-hook {:invoked? true :status :ready}
   :incident-hook {:installed? true :status :not-required}})

(deftest wanted-switchboard-is-aligned
  (is (= :aligned (:status (alignment/assess good))))
  (is (every? true? (vals (:clauses (alignment/assess good))))))

(deftest each-unwanted-or-missing-behaviour-refuses
  (doseq [bad [(assoc good :self-heal-enabled? true)
               (assoc-in good [:aligned-hook :invoked?] false)
               (assoc-in good [:aligned-hook :status] :input-absent)
               (assoc-in good [:incident-hook :installed?] false)]]
    (is (= :refused (:status (alignment/assess bad))))))
