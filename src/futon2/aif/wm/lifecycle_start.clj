(ns futon2.aif.wm.lifecycle-start
  "LifecycleStart. A mission starts from its benefit key and file reading."
  (:require [clojure.set :as set]
            [futon2.aif.wm.mission-choice :as choice]))

(def provisional
  {:receipt {:source "Field publication reference, pending a live receipt"
             :lean "LifecycleStart.StartInput.text"}
   :belief {:value 1/2 :lean "LifecycleStart.row, start_prior_defined"}})

(defn start-input
  "LifecycleStart.StartInput and fromRow. Keep the link's given order."
  [id text benefits]
  (cond
    (= [:set []] benefits) {:refusal :empty-benefit-set}
    (not (or (= :none benefits)
             (and (vector? benefits) (= 2 (count benefits))
                  (case (first benefits)
                    :single (string? (second benefits))
                    :set (and (vector? (second benefits)) (every? string? (second benefits)))
                    false)))) {:refusal :invalid-benefits}
    :else {:id id :text text :benefits benefits}))

(defn row
  "LifecycleStart.row and start_can_work. The empty span cites no text."
  [{:keys [text]}]
  {:hole {:id "initial" :place {:reading text :span [0 0]}
          :resolver {:kind :agent :identity "agent"} :typing {:kind :untyped}}
   :scope :in-scope :needs [] :belief (get-in provisional [:belief :value])})

(defn start
  "LifecycleStart.start, SelectionMissionReading.key and start_not_delivered.
   The singleton Unit marker is wanted only by the initial hole."
  [{:keys [id benefits refusal] :as input}]
  (cond
    refusal input
    (= [:set []] benefits) {:refusal :empty-benefit-set}
    :else {:entry {:id id :link (choice/benefit-key benefits)
                   :needs [] :delivered false :in-scope true}
           :rows [(row input)] :stated #{} :want-of {"initial" #{:unit}}}))

(defn starting-hole
  "LifecycleStart.startingHole, named_nonempty and Example.purposes."
  [input]
  (let [state (start input)
        [kind names] (get-in state [:entry :link])]
    (if (:refusal state)
      state
      [(first (:rows state))
       (case kind
         nil :name-benefit
         :single [:unrealised [names]]
         :set [:unrealised names])])))

(defn report
  "LifecyclePlanBoundary.missing and report on a supplied finish set."
  [{:keys [rows want-of]} finish]
  (let [missing (into #{} (for [{:keys [scope hole]} rows
                                :let [id (:id hole)]
                                :when (and (= :in-scope scope)
                                           (not (set/subset? (get want-of id #{}) finish)))]
                            id))]
    (if (empty? missing) :delivered [:partial missing])))

(defn initial
  "LifecycleStart.initial, resume and start_total. A digest change is
   information beside the saved state. The saved reading stays intact."
  [saved input]
  (if saved
    (let [old (get-in saved [:rows 0 :hole :place :reading :content-sha256])
          new (get-in input [:text :content-sha256])]
      {:state saved :source-changed? (not= old new)})
    (let [state (start input)]
      (if (:refusal state) state {:state state :source-changed? false}))))
