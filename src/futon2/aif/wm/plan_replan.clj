(ns futon2.aif.wm.plan-replan
  "SituatedReplan and SituatedRetyping.resolve at 761fc87acf."
  (:require [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.plan-fuel :as fuel]
            [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.plan-next-move :as next-move]
            [futon2.aif.wm.plan-retype :as retype]))

(defn- valid-fuel? [fuel]
  {:pre []}
  (and (integer? fuel) (<= 0 fuel)))

(defn- ordered-winners [offered winners]
  {:pre [(vector? offered) (vector? winners)]}
  (let [n (count offered) i 0]
    ^{:decreases (-' n i)}
    (loop [i i result []]
      (if (= i n)
        result
        (let [action (get offered i)]
          (recur (inc' i)
                 (if (and (click/includes-key? winners action 0)
                          (not (click/includes-key? result action 0)))
                   (conj result action)
                   result)))))))

(defn- ties [ordered]
  {:pre [(vector? ordered)]}
  (if (< 1 (count ordered)) ordered []))

(defn- hand-over-move [view saved plan-ties]
  {:pre [(map? view) (map? saved) (vector? plan-ties)]}
  (let [ordinary (click/actions view saved)
        choice (if (:refusal ordinary) ordinary (next-move/hand-over {:saved saved} ordinary))
        action (:selected choice)
        hole (:hole choice)]
    (cond
      (:refusal choice) choice
      (= :stop action)
      (let [reasons (move/reasons saved)]
        (if (:refusal reasons)
          reasons
          {:move {:kind :returned :reasons reasons} :hole (:trial hole)}))
      (nil? action) {:refusal :hole-winner-not-offered}
      :else
      (let [winners (:tied hole)]
        {:move {:kind :act :action action :plan-ties plan-ties
                :hole-ties (ties (ordered-winners winners winners))}
         :hole (:trial hole)}))))

(defn- pick [view saved menu record]
  {:pre [(map? view) (map? saved) (vector? menu) (map? record)]}
  (let [winners (ordered-winners (conj menu :hand-over) (:leaders record))
        plan-ties (ties winners)
        choice (first winners)]
    (if (vector? choice)
      {:move {:kind :act :action choice :plan-ties plan-ties :hole-ties []}}
      (hand-over-move view saved plan-ties))))

(defn- before-search [view saved patterns]
  {:pre [(map? view) (map? saved)]}
  (if (and (click/delivered saved) (nil? (click/save-error saved)))
    {:move {:kind :held-already}}
    (let [context (retype/context view saved patterns)
          missing (:missing-pattern context)]
      (cond
        (:refusal context) context
        missing {:move {:kind :missing-pattern :row (first missing) :key (get missing 1)}}
        :else {:context context}))))

(defn- finish-search [view saved context search]
  {:pre [(map? view) (map? saved) (map? context) (map? search)]}
  (cond
    (:refusal search) search
    (not (:complete? search)) (assoc search :path :retype)
    :else (let [picked (pick view saved (:menu context) (:record search))]
            (if (:refusal picked)
              picked
              (into (assoc search :path :retype) picked)))))

(defn- resolve-special [view saved patterns horizon allowance]
  {:pre [(map? view) (map? saved)]}
  (let [prepared (before-search view saved patterns)]
    (cond
      (:refusal prepared) prepared
      (:move prepared) (assoc prepared :path :retype)
      :else (let [context (:context prepared)]
              (finish-search view saved context (fuel/search view saved context horizon allowance))))))

(defn decide
  "SituatedReplan.decideMove. The caller supplies a finite fuel allowance.
   The ordinary decision stays intact. The special path retains its search
   and carries :path :retype even when delivery or a missing key ends it."
  [view saved patterns horizon allowance]
  {:pre [(map? view) (map? saved)]}
  (if (not (valid-fuel? allowance))
    {:refusal :invalid-plan-fuel}
    (let [special (retype/special? view saved)]
      (cond
        (:refusal special) special
        special (resolve-special view saved patterns horizon allowance)
        :else (fuel/decide view saved patterns horizon allowance)))))

(defn- recorded-search [decision]
  {:pre [(map? decision)]}
  (if (:complete? decision)
    (select-keys decision [:record :scored :complete?])
    (select-keys decision [:record :scored :complete? :move :hole :trial])))

(defn- intended-hole-valid? [view saved record]
  {:pre [(map? view) (map? saved)]}
  (let [ordinary (click/actions view saved)
        model (if (:refusal ordinary) ordinary (next-move/hole-model saved ordinary))
        settings (when-not (:refusal model) (step/settings-for model))]
    (and (step/checkable-record? record) (map? settings) (nil? (:refusal settings))
         (= :valid (:run (engine/check-record record settings))))))

(defn- check-special [view saved patterns horizon allowance decision]
  {:pre [(map? view) (map? saved) (map? decision)]}
  (let [prepared (before-search view saved patterns)]
    (cond
      (:refusal prepared) false
      (:move prepared) (= (assoc prepared :path :retype) decision)
      :else
      (let [context (:context prepared)
            expected (finish-search view saved context (fuel/search view saved context horizon allowance))]
        (and (nil? (:refusal expected))
             (= expected decision)
             (fuel/check-search view saved context horizon allowance (recorded-search decision))
             (or (not (:complete? decision))
                 (not (contains? decision :hole))
                 (intended-hole-valid? view saved (:hole decision))))))))

(defn check
  "Recompute the decision and independently verify each engine record
   against settings rebuilt from the context or the saved hole."
  [view saved patterns horizon allowance decision]
  {:pre [(map? view) (map? saved) (map? decision)]}
  (and (valid-fuel? allowance)
       (nil? (:refusal decision))
       (let [special (retype/special? view saved)]
         (cond
           (:refusal special) false
           special (and (= :retype (:path decision))
                        (check-special view saved patterns horizon allowance decision))
           (contains? decision :path) false
           :else (fuel/check view saved patterns horizon allowance decision)))))
