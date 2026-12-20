(ns futon2.aif.wm-planning-trial-wiring-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runner :as runner]))

(def task-trial
  {:schema :wm/finite-layer-trial-v1
   :role :task-selection
   :trial-id "run-1"
   :selected "M-a"})

(def policies
  [{:cascade-id "c-a" :f-status :not-applicable :score {:G 0.1}}
   {:cascade-id "c-b" :f-status :not-applicable :score {:G 0.7}}])

(def entries
  [{:policy-id "c-a" :canonical-cascade {:digest "digest-a"}}
   {:policy-id "c-b" :canonical-cascade {:digest "digest-b"}}])

(def precision {:beta {:value 0.8 :status :r20-computed}})

(deftest canonical-want-menu-produces-fitted-cascade-trial
  (let [receipt (runner/produce-want-planning-trial!
                 "run-1" task-trial policies entries precision)]
    (is (= :cascade-construction (:role receipt)))
    (is (= ["digest-a" "digest-b"] (:candidate-ids receipt)))
    (is (= "digest-a" (:selected receipt)))
    (is (> (get-in receipt [:posterior "digest-a"])
           (get-in receipt [:posterior "digest-b"])))))

(deftest missing-task-trial-refuses
  (let [failure (try
                  (runner/produce-want-planning-trial!
                   "run-1" nil policies entries precision)
                  nil
                  (catch clojure.lang.ExceptionInfo e e))]
    (is (= :wm-planning-trial/task-trial-absent
           (:kind (ex-data failure))))))

(deftest runner-option-carrier-preserves-task-trial
  ;; The runtime carries the same receipt both inside :outer/selection and at
  ;; the runner boundary.  Reading projection may replace the former; the
  ;; latter must remain a valid, non-reconstructed source for planning.
  (is (= task-trial
         (runner/task-trial-for-planning
          {:wm/task-selection-trial task-trial}
          {:selection {:selected {:target "M-a"}}})))
  (is (= task-trial
         (runner/task-trial-for-planning
          {:wm/task-selection-trial (assoc task-trial :trial-id "older")}
          {:wm/task-selection-trial task-trial}))))

(deftest selected-entry-must-be-the-trial-winner
  (let [failure (try
                  (runner/produce-want-planning-trial!
                   "run-1" task-trial
                   (-> policies
                       (assoc-in [0 :score :G] 0.9)
                       (assoc-in [1 :score :G] 0.1))
                   entries precision)
                  nil
                  (catch clojure.lang.ExceptionInfo e e))]
    (is (= :wm-planning-trial/selected-entry-mismatch
           (:kind (ex-data failure))))))
