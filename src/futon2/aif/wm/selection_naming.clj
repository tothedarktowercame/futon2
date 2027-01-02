(ns futon2.aif.wm.selection-naming
  "WholeClickNaming at d05413fffe. Reads saved names and decides whether
   the handoff chooses a naming turn. No trail entries are written here."
  (:require [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.saved-name :as name]
            [futon2.aif.wm.whole-click :as whole]))

(defn- read-roster [roster saved]
  (let [index 0]
    ^{:decreases (-' (count roster) index)}
    (loop [index index rows []]
      (if (= (count roster) index)
        {:roster rows}
        (let [row (get roster index)
              id (:id row)
              result (name/read-row row (get saved id))]
          (if (= :refused (:status result))
            (assoc result :id id)
            (recur (inc' index) (conj rows (:row result)))))))))

(defn ready
  "WholeClickNaming.ready. Keep publication, draw and all other inputs.
   A malformed trail returns the mission id and zero-based place."
  [input]
  {:pre [(map? input)]}
  (let [raw (:raw input)
        roster (:roster raw)]
    (if (nil? roster)
      input
      (let [result (read-roster roster (:saved input))]
        (if (= :refused (:status result))
          result
          (assoc input :raw (assoc raw :roster (:roster result))))))))

(defn- all-named? [roster]
  (let [index 0]
    ^{:decreases (-' (count roster) index)}
    (loop [index index]
      (cond
        (= (count roster) index) true
        (= :none (:kind (get roster index))) false
        :else (recur (inc' index))))))

(defn- mixed-handoff
  "WholeClickUnnamed.hand uses a single fact rather than a judged list.
   Preserve caller facts and read one only when the chosen start needs it."
  [input]
  (let [supplied (:fact input)
        fact (if (ifn? supplied)
               (fn [id]
                 (let [value (supplied id)]
                   (if (nil? value) id value)))
               identity)]
    (assoc (dissoc input :conditions) :fact fact)))

(defn naming-choice
  "WholeClickNaming.decide and naming. Input is the final skim handoff.
   Ask whole/decide for the wide field and its corresponding lookup.
   WholeClickUnnamed.hand does not install a judged list on a mixed field.
   When :naming? is false, WholeClickSkim.dispatch decides the ordinary click
   independently of this decision, with the saved names read in."
  [input]
  {:pre [(map? input)]}
  (let [read-input (ready input)]
    (if (= :refused (:status read-input))
      read-input
      (let [handoff (if (all-named? (get-in read-input [:raw :roster]))
                      read-input
                      (mixed-handoff read-input))
            decision (whole/decide handoff :wide)
            row (:row decision)
            naming? (and (= :work (:kind decision)) (= :none (:kind row)))]
        {:decision decision :naming? naming? :row (when naming? row)}))))

(defn awaiting
  "WholeClickNaming.awaiting. Use the original roster and the click's updated saves."
  [input]
  {:pre [(map? input)]}
  (let [roster (get-in input [:raw :roster])
        saved (:saved input)
        index 0]
    ^{:decreases (-' (count roster) index)}
    (loop [index index total 0]
      (if (= (count roster) index)
        total
        (let [row (get roster index)
              id (:id row)
              save (get saved id)
              result (name/waiting? row save)]
          (if (= :refused (:status result))
            (assoc result :id id)
            (recur (inc' index)
                   (if (and result (:in-scope row) (not (:delivered row))
                            (not (lifecycle/delivered save)))
                     (inc' total)
                     total))))))))
