(ns futon2.aif.want-selection-record-test
  "PC-R2' b0-1: the runner hands the REAL want-execution/after-selection the
   outer selection (not its enactment pin), carrying the run id and the time
   the outer choice was made, so after-selection's own selection checks run."
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.want-recruitment-reading :as recruitment]))

(defn- outer-selection [run-id completed-at]
  (let [base {:cascade-id "outer/c1"
              :cascade-digest "outer-digest"
              :chosen-class {:id "chosen"}
              :selection {:selected {:target "M-test"}}}]
    (assoc base
           :selected-source {:path "/code/futon2/holes/missions/M-test.md"
                             :sha256 (identity/sha256 "text")}
           :run-id run-id
           :completed-at completed-at
           :enactment {:mode :implementation
                       :outer-cascade-id "outer/c1"
                       :selection-sha (outer-select/enactment-selection-sha base)})))

(def made-at "2026-12-07T18:00:00Z")

(def inputs
  "Mission and library sources replaced by recorded values (b0-2 tests the
   real ones)."
  {:read-mission-fn (fn [_ _] {:text "text"})
   :library-commit-fn (constantly "fixture-commit")
   ;; b0-3 recruitment inputs (want_recruitment_inputs_test tests the real ones)
   :recruitment {:reader-contact (fn [_] {:state :not-contacted})}
   ;; b0-4 authoring inputs (want_authoring_inputs_test tests the real ones)
   :author "fixture-author"
   :occurrence-square-answer-fn (fn [_] {:state :not-contacted})
   :manifest-dir (str (java.nio.file.Files/createTempDirectory
                       "sel-manifests" (make-array java.nio.file.attribute.FileAttribute 0)))
   :proposals-dir (str (java.nio.file.Files/createTempDirectory
                        "sel-proposals" (make-array java.nio.file.attribute.FileAttribute 0)))})

(defn- failure-kind [opts selection]
  (try (runner/run-want-selection opts selection) nil
       (catch clojure.lang.ExceptionInfo e (:failure-kind (ex-data e)))))

(deftest a-selection-from-another-run-is-refused
  (is (= :want-execution/selection-from-another-run
         (failure-kind (merge inputs {:run-id "run-B"}) (outer-selection "run-A" made-at)))))

(deftest a-missing-run-id-on-either-side-is-refused
  ;; nil = nil passed the not= check before (b0-1 review)
  (doseq [[opts sel] [[inputs (outer-selection nil made-at)]
                      [(assoc inputs :run-id "run-A") (outer-selection nil made-at)]
                      [inputs (outer-selection "run-A" made-at)]]]
    (is (= :want-execution/run-id-missing (failure-kind opts sel)))))

(deftest recruitment-may-not-start-before-the-outer-choice
  (is (= :want-execution/recruitment-before-selection
         (failure-kind (assoc inputs :run-id "run-A"
                        :clock (constantly (java.time.Instant/parse "2026-12-07T17:59:59Z")))
                       (outer-selection "run-A" made-at)))))

(deftest a-selection-without-its-completion-time-is-refused
  (is (= :want-execution/recruitment-before-selection
         (failure-kind (assoc inputs :run-id "run-A") (outer-selection "run-A" nil)))))

(deftest a-current-selection-passes-both-checks-and-reaches-recruitment
  ;; Only the recruitment step (downstream of the checks under test) is
  ;; replaced, to observe what after-selection handed it.
  (let [seen (atom nil)]
    (with-redefs [recruitment/read-recruitment!
                  (fn [ropts] (reset! seen ropts) (throw (ex-info "stop" {::stop true})))]
      (let [e (try (runner/run-want-selection
                    (merge
                    {:run-id "run-A"
                     :clock (constantly (java.time.Instant/parse "2026-12-07T18:00:01Z"))}
                    inputs)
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
               (assoc inputs :run-id "run-A")
               (assoc-in (outer-selection "run-A" made-at) [:selection :selected :target] "M-other"))
              nil
              (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))))
