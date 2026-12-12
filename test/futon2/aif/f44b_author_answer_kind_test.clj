(ns futon2.aif.f44b-author-answer-kind-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.m2c-reviewer-decisions-test :as m2c]
            [futon2.aif.wm.cascade-patch-delivery :as patch-delivery]))

(def held-error
  {:kind :wm/open-cascade-execution-error
   :cascade-digest "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
   :holes [{:hole-id :f44b :owner :wm :question :operation}]
   :phase :compile
   :attempts []
   :resume-port {:retry (fn [_] {:outcome :not-called})}})

(deftest invalid-author-answer-does-not-contact-the-reviewer
  ;; F44a accepts prose around one unfenced object.  Two top-level objects are
  ;; still intentionally undecodable, so this is the author-side bad case.
  (let [reviewer-called? (atom false)
        handler (runtime/open-cascade-resume-handler
                 {:author "wm-author"
                  :reviewer "wm-reviewer"
                  :open-cascade-author-answer-fn
                  (fn [_]
                    {:state "done"
                     :job-id "author-job-f44b"
                     :result "Author report follows.\n{\"one\":1}\n{\"two\":2}"})
                  :open-cascade-reviewer-answer-fn
                  (fn [_]
                    (reset! reviewer-called? true)
                    {:state "done" :result "must not be called"})})
        result (handler held-error)]
    (is (= :error (:status result)))
    ;; Two completed malformed responses exhaust the single format correction.
    (is (= :author-response-unparseable (:kind result)))
    (is (= "wm-author" (:author result)))
    (is (= "author-job-f44b" (:author-job result)))
    (is (false? @reviewer-called?))))

;; The reviewer is contacted only for an author answer that names this
;; requisition (98eb56968), is delivered on the canonical HEAD (329b280ac)
;; and whose function answers every hole (416f2817d). The reviewer-side
;; deftests below therefore use the m2c live requisition and its verbatim
;; author reply (zai-2, job2583), with m2c's fixture canonical repository and
;; loader; the reviewer answers are this namespace's own.
(def reviewed-held-error
  (assoc (select-keys m2c/requisition [:cascade-digest :phase :holes])
         :kind :wm/open-cascade-execution-error
         :attempts []
         :resume-port {:retry (fn [_] {:outcome :not-called})}))

(defn- reviewer-side [reviewer-answer-fn]
  (let [{:keys [root resource-fn]} (m2c/canonical-fixture m2c/reviewed-source)
        check-delivery patch-delivery/check-delivery
        handler (runtime/open-cascade-resume-handler
                 {:author "zai-2"
                  :reviewer "wm-reviewer"
                  :open-cascade-author-answer-fn (fn [_] (m2c/envelope m2c/author-reply))
                  :open-cascade-reviewer-answer-fn reviewer-answer-fn
                  :open-cascade-patch-loader m2c/fixture-loader})]
    (with-redefs [patch-delivery/check-delivery
                  (fn [answer] (check-delivery root resource-fn answer))]
      (handler reviewed-held-error))))

(deftest author-answer-for-another-requisition-is-refused-before-review
  ;; The bad case for 98eb56968: the directly injected answer these
  ;; deftests used to supply names no requisition.
  (let [reviewer-called? (atom false)
        handler (runtime/open-cascade-resume-handler
                 {:author "wm-author"
                  :reviewer "wm-reviewer"
                  :open-cascade-author-answer-fn (fn [_] {:author :answer})
                  :open-cascade-reviewer-answer-fn
                  (fn [_] (reset! reviewer-called? true) nil)})
        result (handler held-error)]
    (is (= :answer-requisition-mismatch (:kind result)))
    (is (false? @reviewer-called?))))

(deftest invalid-reviewer-answer-retains-the-reviewer-identity
  (let [result (reviewer-side
                (fn [_]
                  {:state "done"
                   :job-id "reviewer-job-f44b"
                   :result "prose only"}))]
    (is (= :error (:status result)))
    (is (= :open-cascade-review-answer-invalid (:kind result)))
    (is (= "wm-reviewer" (:reviewer result)))
    (is (= "reviewer-job-f44b" (:reviewer-job result)))))

(deftest uncontacted-author-is-not-reported-as-a-direct-answer
  ;; designated-agent-answer-fn answers :state :not-contacted when the seat is
  ;; not invoke-ready; response-map decodes that to nil like a refused answer.
  ;; PROVIDER-FAIL-2: a contact that produced no answer is a failed CONTACT
  ;; (:open-cascade-author-contact-failed, job state as received), not an
  ;; unparseable answer -- the :author-job absence still names :not-contacted.
  (let [reviewer-called? (atom false)
        handler (runtime/open-cascade-resume-handler
                 {:author "wm-author"
                  :reviewer "wm-reviewer"
                  :open-cascade-author-answer-fn
                  (fn [_]
                    {:state :not-contacted
                     :reason :designated-author-unavailable
                     :author "wm-author"})
                  :open-cascade-reviewer-answer-fn
                  (fn [_]
                    (reset! reviewer-called? true)
                    {:state "done" :result "must not be called"})})
        result (handler held-error)]
    (is (= :open-cascade-author-contact-failed (:kind result)))
    (is (= :not-contacted (:job-state result)))
    (is (= {:status :absent
            :reason :not-contacted
            :contact-reason :designated-author-unavailable}
           (:author-job result)))
    (is (false? @reviewer-called?))))

(deftest directly-injected-reviewer-answer-that-does-not-decode-is-a-direct-absence
  (let [result (reviewer-side (fn [_] nil))]
    (is (= :open-cascade-review-answer-invalid (:kind result)))
    (is (= "wm-reviewer" (:reviewer result)))
    (is (= {:status :absent :reason :direct-answer} (:reviewer-job result)))))
