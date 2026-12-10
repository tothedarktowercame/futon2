(ns futon2.aif.abstention-g-absent-test
  "D9: stopping's G absent (or not a number) refuses typed
  (:abstention-g-absent) in policy-posterior-choice, never an NPE from
  (double nil) and never a default G."
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.task-choice-eq11-test :as eq11]))

(defn- choice [g]
  (outer-select/policy-posterior-choice eq11/two-chains-and-a-single g eq11/all-enactable
                                        eq11/e-makeup eq11/uniform-learned-e))

(defn- thrown [f]
  (try (f) nil (catch Throwable t t)))

(def not-a-g
  "Stopping G values that are not numbers: absent (nil) first."
  [nil :absent "3.0"])

(deftest absent-or-non-number-abstention-g-refuses-typed
  (doseq [g not-a-g]
    (testing (pr-str g)
      (let [t (thrown #(choice g))]
        (is (instance? clojure.lang.ExceptionInfo t) (str "got " (class t)))
        (is (= :abstention-g-absent (:kind (ex-data t))))
        (is (= g (:abstention-g (ex-data t))))
        (is (= [:single :c--chain-2 :c--chain-3] (:candidate-ids (ex-data t))))))))

(deftest a-number-still-chooses
  (let [r (choice 3)]
    (is (= "T-b" (get-in r [:action :task])))
    (is (= 3.0 (get-in r [:terms (-> r :candidates last :id) :G])))))

(deftest the-serving-refusal-names-the-kind
  ;; select wraps any ExceptionInfo from policy-posterior-choice as
  ;; :policy-posterior-refused with the ex-data under :detail
  ;; (outer_select.clj, the policy-posterior try); the runtime's
  ;; outer-selection-refusal keeps that kind as :reason and the detail.
  ;; (:outcome :outer-selection-refused arrives with D5, not yet on main.)
  (let [inner (thrown #(choice (first not-a-g)))
        outer (ex-info "Outer selection refused"
                       {:kind :policy-posterior-refused :detail (ex-data inner)})
        r (#'runtime/outer-selection-refusal outer)]
    (is (= :policy-posterior-refused (:reason r)))
    (is (= :abstention-g-absent (get-in r [:details :detail :kind])))))
