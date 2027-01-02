(ns futon2.aif.wm.reviewer-fault
  "LifecycleTrustChoice.FaultMenu at 7c29efa5d3."
  (:require [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.plan-next-move :as move]))

(def instructions-fault "the reviewer's instructions")

(defn- write-action? [action]
  {:pre []}
  (and (vector? action) (= :write-pattern (get action 0))))

(defn- attempt-action? [action]
  {:pre []}
  (and (vector? action) (= :attempt-fill (get action 0))))

(defn write-menu
  "Keep offered writes in click order, even alongside fits and typings."
  ([menu]
   {:pre [(or (vector? menu) (map? menu))]}
   (if (get menu :refusal) menu (filterv write-action? menu)))
  ([view saved]
   {:pre [(map? view) (map? saved)]}
   (write-menu (click/actions view saved))))

(defn- ending [menu leader]
  {:pre [(vector? menu)]}
  (let [write (first (write-menu menu))]
    (cond
      (attempt-action? leader) {:ending :attempt :row (get leader 1)}
      (some? write) {:ending :write :row (get write 1)}
      (some attempt-action? menu) {:ending :stop}
      :else {:ending :fault :name instructions-fault})))

(defn- marked-on [saved menu]
  {:pre [(map? saved) (or (vector? menu) (map? menu))]}
  (if (get menu :refusal)
    menu
    (let [decision (move/hand-over {:saved saved} menu)
          trial (get decision :hole)]
      (if (get decision :refusal)
        trial
        (let [tied (get trial :tied)
              hole (if (set? (get trial :selected))
                     (assoc trial :selected tied)
                     trial)]
          (assoc (assoc (ending menu (first tied)) :hole hole)
                 :reviewer-named true))))))

(defn- delivered? [saved]
  {:pre [(map? saved)]}
  (and (click/delivered saved) (nil? (click/save-error saved))))

(defn after-mark
  "7c29efa5d3 FaultMenu.afterMark. Delivery precedes today's hole trial."
  [view saved]
  {:pre [(map? view) (map? saved)]}
  (if (delivered? saved)
    {:ending :delivered}
    (marked-on saved (click/actions view saved))))

(defn compare-choice
  "7c29efa5d3 FaultMenu.compare. Delivery precedes the reviewer's mark."
  [view saved named? plan-choice]
  {:pre [(map? view) (map? saved)]}
  (cond
    (delivered? saved) (move/choose view saved (get plan-choice :horizon))
    (true? named?) (after-mark view saved)
    (false? named?) plan-choice
    :else {:refusal :invalid-named-flag}))

(defn named-at-allowance
  "7c29efa5d3 FaultMenu.namedAtAllowance. Use the exhausted decision's
   exit, including any learned readings already scored by its hole trial."
  [view saved decision]
  {:pre [(map? view) (map? saved)]}
  (let [left (get-in decision [:record :left])
        exit (get decision :move)
        kind (get exit :kind)
        action (get exit :action)]
    (cond
      (delivered? saved) (compare-choice view saved true (get exit :decision))
      (:refusal decision) decision
      (not (and (map? decision) (map? (:record decision)) (vector? left) (seq left)))
      {:refusal :allowance-not-exhausted}
      (not (step/checkable-record? (:hole decision)))
      {:refusal :invalid-allowance-exit}
      (and (= :act kind) (attempt-action? action) (= 2 (count action))
           (string? (get action 1)))
      (assoc decision :reviewer-named true)
      (and (= :returned kind) (vector? (get exit :reasons)))
      (let [writes (write-menu view saved)]
        (cond
          (:refusal writes) writes
          (seq writes) (assoc decision :reviewer-named true)
          :else (assoc (assoc (assoc (select-keys decision [:record :trial :hole])
                                     :ending :fault)
                              :name instructions-fault)
                       :reviewer-named true)))
      :else {:refusal :invalid-allowance-exit})))

(defn check
  "Replay 7c29efa5d3 FaultMenu.compare. For an open named mission, also
   verify the hole record against settings rebuilt from the save and view."
  [view saved named? plan-choice result]
  {:pre [(map? view) (map? saved)]}
  (cond
    (delivered? saved) (= result (compare-choice view saved named? plan-choice))
    (false? named?) (= result plan-choice)
    (true? named?)
    (let [menu (click/actions view saved)
          record (get-in result [:hole :trial])]
      (if (or (get menu :refusal) (not (step/checkable-record? record)))
        false
        (let [model (move/hole-model saved menu)
              settings (step/settings-for model)]
          (and (nil? (get settings :refusal))
               (= :valid (get (engine/check-record record settings) :run))
               (let [expected (marked-on saved menu)]
                 (and (nil? (:refusal expected)) (= result expected)))))))
    :else false))

(defn check-at-allowance
  "Replay 7c29efa5d3 FaultMenu.namedAtAllowance. The caller must check
   the decision itself with plan-fuel/check."
  [view saved decision result]
  {:pre [(map? view) (map? saved)]}
  (let [expected (named-at-allowance view saved decision)]
    (and (nil? (:refusal expected)) (= expected result))))
