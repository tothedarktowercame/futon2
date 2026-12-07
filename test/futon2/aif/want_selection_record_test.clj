(ns futon2.aif.want-selection-record-test
  "PC-R2' b0-1: the runner hands the REAL want-execution/after-selection the
   outer selection (not its enactment pin), carrying the run id and the time
   the outer choice was made, so after-selection's own selection checks run."
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.want-recruitment-reading :as recruitment]))

(defn- outer-selection [run-id completed-at]
  (let [base {:cascade-id "outer/c1"
              :cascade-digest "outer-digest"
              :chosen-class {:id "chosen"}
              :selection {:selected {:target "M-test"}}}]
    (assoc base
           :run-id run-id
           :completed-at completed-at
           :enactment {:mode :implementation
                       :outer-cascade-id "outer/c1"
                       :selection-sha (outer-select/enactment-selection-sha base)})))

(def made-at "2026-12-07T18:00:00Z")

(defn- failure-kind [opts selection]
  (try (runner/run-want-selection opts selection) nil
       (catch clojure.lang.ExceptionInfo e (:failure-kind (ex-data e)))))

(deftest a-selection-from-another-run-is-refused
  (is (= :want-execution/selection-from-another-run
         (failure-kind {:run-id "run-B"} (outer-selection "run-A" made-at)))))

(deftest recruitment-may-not-start-before-the-outer-choice
  (is (= :want-execution/recruitment-before-selection
         (failure-kind {:run-id "run-A"
                        :clock (constantly (java.time.Instant/parse "2026-12-07T17:59:59Z"))}
                       (outer-selection "run-A" made-at)))))

(deftest a-selection-without-its-completion-time-is-refused
  (is (= :want-execution/recruitment-before-selection
         (failure-kind {:run-id "run-A"} (outer-selection "run-A" nil)))))

(deftest a-current-selection-passes-both-checks-and-reaches-recruitment
  ;; Only the recruitment step (downstream of the checks under test) is
  ;; replaced, to observe what after-selection handed it.
  (let [seen (atom nil)]
    (with-redefs [recruitment/read-recruitment!
                  (fn [ropts] (reset! seen ropts) (throw (ex-info "stop" {::stop true})))]
      (let [e (try (runner/run-want-selection
                    {:run-id "run-A" :mission-id "M-test" :mission-text "text"
                     :search {:script "scripts/because_search.py" :library-root "test"}
                     :clock (constantly (java.time.Instant/parse "2026-12-07T18:00:01Z"))}
                    (outer-selection "run-A" made-at))
                   nil
                   (catch clojure.lang.ExceptionInfo e e))]
        (is (::stop (ex-data e)))
        (is (= (str "outer-selection/"
                    (outer-select/enactment-selection-sha (outer-selection "run-A" made-at)))
               (:selection-record-id @seen)))))))

(deftest an-altered-outer-choice-is-refused-before-want-execution
  (is (= :outer-selection/enactment-pin-invalid
         (try (runner/run-want-selection
               {:run-id "run-A"}
               (assoc-in (outer-selection "run-A" made-at) [:selection :selected :target] "M-other"))
              nil
              (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))))
