(ns futon2.aif.wm-task-trial-wiring-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.full-loop-runtime :as runtime]))

(def carrier-base
  {:schema :wm/aligned-preselection-carrier-v1
   :run-id "run-1" :click-id "click-1"
   :authority {:lean-revision "lean-sha" :hazel-revision "hazel-sha"}
   :layer-types [:task-selection :cascade-construction :action-selection]
   :sources {:meta-field (str "sha256:" (apply str (repeat 64 "a")))
             :pattern-corpus (str "sha256:" (apply str (repeat 64 "b")))
             :operator-turns (str "sha256:" (apply str (repeat 64 "c")))}})

(def carrier
  (assoc carrier-base :carrier-digest (identity/digest carrier-base)))

(def posterior
  {:rule :da-costa-2020-eq-11
   :candidates [{:id :p-a :first-task "M-a"}
                {:id :p-b :first-task "M-b"}
                {:id :stopping :first-task :stop}]
   :beta 0.8
   :e-counts-effective {:p-a 2.0 :p-b 1.0 :stopping 1.0}
   :action {:task "M-a" :mass 0.7
            :masses {"M-a" 0.7 "M-b" 0.2 :stop 0.1}}})

(deftest live-task-trial-is-bound-to-the-preselection-carrier
  (let [receipt (runtime/produce-task-selection-trial!
                 "run-1" carrier {:policy-posterior posterior})]
    (is (= :task-selection (:role receipt)))
    (is (= "M-a" (:selected receipt)))
    (is (= (identity/digest
            {:source-pin (str "sha256:" (:carrier-digest carrier))
             :carrier-schema (:schema carrier)
             :run-id "run-1" :click-id "click-1"})
           (:witness-pin receipt)))))

(deftest a-different-run-or-altered-carrier-refuses
  (doseq [[run c] [["other-run" carrier]
                   ["run-1" (assoc carrier :carrier-digest (apply str (repeat 64 "0")))]]]
    (let [failure (try
                    (runtime/produce-task-selection-trial!
                     run c {:policy-posterior posterior})
                    nil
                    (catch clojure.lang.ExceptionInfo e e))]
      (is (= :wm-task-trial/carrier-mismatch (:kind (ex-data failure)))))))
