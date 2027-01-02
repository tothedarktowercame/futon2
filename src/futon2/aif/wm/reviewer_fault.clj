(ns futon2.aif.wm.reviewer-fault
  "LifecycleTrustChoice.FaultMenu at ddf64c9314."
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
          (assoc (ending menu (first tied)) :hole hole))))))

(defn after-mark
  "Use today's hole trial and check writes against the full click menu."
  [view saved]
  {:pre [(map? view) (map? saved)]}
  (marked-on saved (click/actions view saved)))

(defn compare-choice
  "Retain the plan choice until the reviewer is named."
  [view saved named? plan-choice]
  {:pre [(map? view) (map? saved)]}
  (cond
    (true? named?) (after-mark view saved)
    (false? named?) plan-choice
    :else {:refusal :invalid-named-flag}))

(defn check
  "Replay a named ending and check its hole record against the caller's
   save and view. An unmarked choice is the supplied plan choice."
  [view saved named? plan-choice result]
  {:pre [(map? view) (map? saved)]}
  (cond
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
               (= result (marked-on saved menu))))))
    :else false))
