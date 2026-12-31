(ns futon2.aif.wm.lifecycle-entry-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.entry-choice :as choice]
            [futon2.aif.wm.entry-field :as field]
            [futon2.aif.wm.lifecycle-entry :as entry]
            [futon2.aif.wm.mission-inputs :as inputs]
            [futon2.aif.wm.mission-run-record :as run]))

(def sha (apply str (repeat 64 "a")))
(def source {:path "b" :sha256 sha})
(def graph
  {:status :ok :targets #{"y" "z"}
   :builds [{:item "b" :capability "z" :sha256 sha}
            {:item "b" :capability "y" :sha256 sha}]
   :of {"z" [sha] "y" [sha]}})

(deftest several-benefits
  ;; LifecycleStart.fromRow, several_benefits_kept and Example.purposes.
  (let [field (field/field-reading {:missions [{:id "b" :status-class :open :source source}]
                                    :stored [] :graph graph})
        data (inputs/assemble "root" field (inputs/giraffe-inputs [] []))
        raw (assoc (:inputs data) :records [] :slice ["slice" 0] :unread-count 0)
        result (run/run raw)
        decision (entry/diagnose result field)
        edges [{:benefit "z" :builds sha :of sha} {:benefit "y" :builds sha :of sha}]]
    (is (= {:status :ok} (choice/choice-ok? field {:mission "b" :mission-sha sha
                                                  :benefit-pins edges :field-run field})))
    (is (= "b" (:mission decision)))
    (is (= [:set ["y" "z"]] (get-in decision [:input :benefits])
           (get-in decision [:state :entry :link])))
    (is (= [:unrealised ["y" "z"]] (:goal decision)))
    (is (= source (get-in decision [:input :text :source])))
    (is (= sha (get-in decision [:input :text :content-sha256])))
    (is (= (get-in raw [:pub :ref]) (get-in decision [:input :text :receipt])))
    (is (= [:type-hole "initial"] (:selected decision)))
    (is (= :valid (get-in decision [:layer-1-certificate :run]) (get-in decision [:certificate :run])))
    (is (= {:refusal :other-field-read} (entry/from-choice result (assoc field :entries []))))
    (is (= {:refusal :benefit-link-mismatch}
           (entry/from-choice result (update-in field [:links "b" :edges] pop))))
    (is (= {:refusal :missing-edge-pins}
           (entry/from-choice result (assoc-in field [:links "b" :edges 1 :of] nil))))
    (is (= {:stage :finished :ending [:over-budget 39 0]}
           (entry/diagnose (run/run (assoc raw :budget 0)) field)))))

(deftest no-handoff
  ;; SelectionRunRecord.selected is empty outside a finished choice.
  (doseq [[result ending] [[{:stage :publication :why [:duplicate "a"]} [:duplicate "a"]]
                           [{:stage :decoder :why [:conflict "x"]} [:conflict "x"]]
                           [{:stage :stop :why [:inadmissible-risk]} [:inadmissible-risk]]
                           [{:stage :finished :record {:outcome {:outcome :abstain}}} :abstain]
                           [{:stage :finished :record {:outcome {:outcome :stop}}} :stop]]]
    (is (= {:stage (:stage result) :ending ending} (entry/diagnose result {})))))
