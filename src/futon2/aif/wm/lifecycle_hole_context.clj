(ns futon2.aif.wm.lifecycle-hole-context
  "LifecycleHoleContext predicates over the rows returned by lifecycle-hole-table.")

(defn filled? [row]
  (and (= :in-scope (:scope row))
       (= :filled (get-in row [:typing :kind]))))

(defn names?
  "LifecycleHoleContext.Names. The row's needs name id."
  [row id]
  (let [pending (seq (:needs row))]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) false
        (= id (first pending)) true
        :else (recur (next pending))))))

(defn- unfilled-row-named?
  "LifecycleHoleContext.WaitingOn, second clause: a row with id is not Filled."
  [rows id]
  (let [pending (seq rows)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) false
        (and (= id (:id (first pending))) (not (filled? (first pending)))) true
        :else (recur (next pending))))))

(defn waiting-on?
  "LifecycleHoleContext.WaitingOn. The row names id and a listed row with
   that id is not Filled."
  [rows row id]
  (and (names? row id)
       (unfilled-row-named? rows id)))

(defn waiting?
  "LifecycleHoleContext.Waiting. The row waits on one of its needs."
  [rows row]
  (let [pending (seq (:needs row))]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) false
        (waiting-on? rows row (first pending)) true
        :else (recur (next pending))))))
