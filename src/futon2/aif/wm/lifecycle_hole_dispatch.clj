(ns futon2.aif.wm.lifecycle-hole-dispatch
  "Pure dispatch records for one selected K2 unit. K3 resolves certified ties.
  A raw sequence or :units input is refused as :tied-selection.
  FillByDispatch also requires LifecycleWriteBack.WriteFill and a matching
  passing observation. Those checks belong to write-back."
  (:require [futon2.aif.wm.lifecycle-hole-candidates :as candidates]))

(defn outside? [worker judge]
  (and (string? judge) (not= "" judge) (not= worker judge)))

(defn from-above? [{:keys [above judge]}]
  (and (some? judge) (= judge above)))

(defn- worker-seat [table pin unit]
  (when (= 1 (count unit))
    (let [row (candidates/target table pin (first unit))]
      (get-in row [:resolver :identity]))))

(defn assigned?
  "K2 Target already requires a named agent. The recipient carries that seat."
  [table pin {:keys [unit worker judge recipient]}]
  (let [seat (worker-seat table pin unit)]
    (and (some? seat)
         (= worker seat)
         (= recipient [:worker seat])
         (outside? worker judge))))

(defn dispatch-ok?
  "Check the selected unit, its candidacy and the return or assignment."
  [table pin handed {:keys [selected unit above worker judge recipient] :as record}]
  (and (some? handed)
       (string? above)
       (set? unit)
       (= unit selected)
       (contains? (candidates/candidates table pin handed) unit)
       (if (empty? unit)
         (and (nil? worker) (nil? judge) (= :plan recipient))
         (assigned? table pin record))))

(defn dispatch
  "Build a dispatch from a single unit or a K3 selection result. An empty
  above identity means no plan seat is available. Prefer an independent
  above seat, then the supplied judge. Use the single K3 unit even when
  the decision also carries :tied."
  ([table pin handed selected above]
   (dispatch table pin handed selected above nil))
  ([table pin handed selected above judge]
   (let [unit (if (map? selected) (:unit selected) selected)]
     (cond
       (or (and (map? selected) (contains? selected :units)) (sequential? selected))
       {:status :refused :reason :tied-selection}

       (nil? handed) {:status :refused :reason :no-handed-habit}
       (not (string? above)) {:status :refused :reason :invalid-above}
       (not (contains? (candidates/candidates table pin handed) unit))
       {:status :refused :reason :not-candidate}

       (empty? unit)
       {:selected unit :unit unit :above above :worker nil :judge nil :recipient :plan}

       :else
       (let [worker (worker-seat table pin unit)
             reviewer (if (outside? worker above) above judge)]
         (if (outside? worker reviewer)
           {:selected unit :unit unit :above above :worker worker
            :judge reviewer :recipient [:worker worker]}
           {:status :refused :reason :no-independent-judge}))))))

(defn receipt-ok?
  "Check an optional observation against the dispatch. Evidence may be a
  provenance keyword or a tagged receipt. Hole and value matching are
  conditions of FillByDispatch, beyond this check."
  [{:keys [unit worker judge]} observation]
  (or (nil? observation)
      (let [{:keys [author evidence]} observation
            tag (if (map? evidence) (:tag evidence) evidence)]
        (and (string? author)
             (string? (:judge observation))
             (not (empty? unit))
             (= worker author)
             (= judge (:judge observation))
             (not= author (:judge observation))
             (contains? #{:independent-replay :external-judgment} tag)))))
