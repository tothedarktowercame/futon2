(ns futon2.aif.wm.lifecycle-start-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-start :as start]))

;; LifecycleStart.Example.text, single, several and unnamed.
(def fixtures
  [{:id "a" :text {:source {:path "a" :sha256 "hash"} :content-sha256 "hash" :receipt "receipt"}
    :benefits [:single "x"]}
   {:id "b" :text {:source {:path "b" :sha256 "hash"} :content-sha256 "hash" :receipt "receipt"}
    :benefits [:set ["y" "z"]]}
   {:id "c" :text {:source {:path "c" :sha256 "hash"} :content-sha256 "hash" :receipt "receipt"}
    :benefits :none}])

(deftest fresh-and-saved
  ;; Example.fixture, purposes, several_benefits_kept, no_benefit_first_step,
  ;; start_not_delivered, start_can_work, start_total and resume.
  (doseq [[input link goal] (map vector fixtures [[:single "x"] [:set ["y" "z"]] nil]
                                 [[:unrealised ["x"]] [:unrealised ["y" "z"]] :name-benefit])]
    (let [row {:hole {:id "initial" :place {:reading (:text input) :span [0 0]}
                      :resolver {:kind :agent :identity "agent"} :typing {:kind :untyped}}
               :scope :in-scope :needs [] :belief 1/2}
          state {:entry {:id (:id input) :link link :needs [] :delivered false :in-scope true}
                 :rows [row] :stated #{} :want-of {"initial" #{:unit}}}
          saved (edn/read-string (pr-str state))]
      (is (= input (start/start-input (:id input) (:text input) (:benefits input))))
      (is (= row (start/row input)))
      (is (= state (start/start input)))
      (is (= [row goal] (start/starting-hole input)))
      (is (= [:partial #{"initial"}] (start/report state #{})))
      (is (= :delivered (start/report state #{:unit})))
      (is (= {:state state :source-changed? false} (start/initial nil input)
             (start/initial saved input)))
      (is (= {:state state :source-changed? true}
             (start/initial saved (assoc-in input [:text :content-sha256] "changed")))))))

(deftest nonempty
  ;; StartInput.nonempty and named_nonempty.
  (is (= {:refusal :empty-benefit-set} (start/start-input "b" {} [:set []])))
  (is (= {:refusal :empty-benefit-set} (start/initial nil (assoc (second fixtures) :benefits [:set []]))))
  (is (= [:unrealised ["z" "y"]] (second (start/starting-hole
                                            (assoc (second fixtures) :benefits [:set ["z" "y"]]))))))
