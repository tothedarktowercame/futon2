(ns futon2.aif.wm.lifecycle-hole-candidates
  "One-step units over a P1 table. The caller supplies the pinned reading,
  index ownership and handed weights. A missing unit has weight zero."
  (:require [futon2.aif.wm.lifecycle-hole-context :as context]))

(defn workable-failure
  "The first failed Workable clause in Lean order, or nil."
  [rows row]
  (let [{:keys [kind identity]} (:resolver row)]
    (cond
      (not= :in-scope (:scope row)) :scope
      (not= :typed (get-in row [:typing :kind])) :typing
      (context/waiting? rows row) :waiting
      (not= :agent kind) :resolver
      (not (and (string? identity) (seq identity))) :agent-name)))

(defn workable? [rows row]
  (nil? (workable-failure rows row)))

(defn target
  "Return the unique workable owner row or nil. P1 gives all rows the same
  table reading. Compare the entire reading, including any supplied receipt."
  [{:keys [reading holes]} pin index]
  (let [id ((:owner pin) index)
        matches (filter #(= id (:id %)) holes)]
    (when (and (some? reading)
               (= reading (:reading pin))
               (= 1 (count matches))
               (workable? holes (first matches)))
      (first matches))))

(defn- check-habit [handed]
  (doseq [[unit weight] handed]
    (when-not (and (number? weight) (<= 0 weight))
      (throw (ex-info "Handed weight must be non-negative"
                      {:reason :invalid-handed-weight :unit unit :weight weight})))))

(defn candidates
  "Return the empty unit and the positive singleton units with a target."
  [table pin handed]
  (check-habit handed)
  (into #{#{}}
        (keep (fn [[unit weight]]
                (when (and (pos? weight)
                           (= 1 (count unit))
                           (target table pin (first unit)))
                  unit)))
        handed))

(defn handed-mismatch? [table pin handed unit]
  (let [offered (candidates table pin handed)]
    (and (pos? (get handed unit 0))
         (not (contains? offered unit)))))
