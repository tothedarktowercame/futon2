(ns futon2.aif.serving-preference-test
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.preference-registry :as registry]
            [futon2.aif.wm.reading-family-decision-test :as rfd]
            [futon2.aif.wm.family-selection :as families]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.test-support.runner-fixture :as runner-fixture]))

(use-fixtures :once hermetic/with-hermetic-stores runner-fixture/with-hermetic-traces)

;; S6 piece 2: runtime-carrier-survives-the-real-tick-writer (the judge's
;; selection certificate on the run record, through production-defaults'
;; :judge-fn) and missing-registry-refuses-before-selection (the judge's
;; refusal) are deleted with the judge; their helper fixture-record with them.

(deftest corrupted-consumed-kernel-is-refused-at-decision-boundary
  (let [fx (#'rfd/fixture ["p/a" "p/c"])
        select families/select-over-families]
    (with-redefs [families/select-over-families
                  (fn [& args]
                    (update (apply select args) :ranked
                            #(mapv (fn [row] (assoc-in row [:class-emission :certificate :consumed-g :C :steps] [])) %)))]
      (let [result (#'rfd/decide fx [(get-in fx [:rows :current])] {"M-current" 1}
                               {:task {:id "M-current"} :factorized-preference (registry/load!)})]
        (is (= :computed-kernel-not-consumed
               (get-in result [:decision :refusals 0 :kind])) (pr-str result))))))

(deftest forged-terminal-never-falls-back
  (is (= :computed-kernel-not-consumed
         (try (registry/terminal-distribution! (assoc (registry/load!) :terminal-distribution nil))
              nil (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))))
