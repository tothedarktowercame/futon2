(ns futon2.aif.wm.lifecycle-hole-context
  "LifecycleHoleContext predicates over the rows returned by lifecycle-hole-table.")

(defn filled? [row]
  (and (= :in-scope (:scope row))
       (= :filled (get-in row [:typing :kind]))))

(defn names? [row id]
  (boolean (some #(= id %) (:needs row))))

(defn waiting-on? [rows row id]
  (and (names? row id)
       (boolean (some #(and (= id (:id %)) (not (filled? %))) rows))))

(defn waiting? [rows row]
  (boolean (some #(waiting-on? rows row %) (:needs row))))
