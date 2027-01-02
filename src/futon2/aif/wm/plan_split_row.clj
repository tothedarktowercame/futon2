(ns futon2.aif.wm.plan-split-row
  "SituatedSplitRow at 761fc87acf. A question and a draft review are
   separate plan entries. A part's pass chance is conditional on its
   needs being done. A cause shared by two passes is counted twice.
   Installation for the forecast only changes a hypothetical table."
  (:require [clojure.set :as set]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.plan-typing-choice :as plan]))

(defn prob [b]
  (plan/pass (plan/bound b)))

(defn part-posterior [part]
  (click/update (:share part) :passing-witness))

(defn fill-chance
  "SituatedSplitRow.fillChance. A missing comparison names the part."
  [part current]
  {:pre [(map? part)]}
  (let [b (part-posterior part)
        win (click/wins current b)]
    (cond
      (= :unseparated-attempt (:refusal win)) {:refusal [:unseparated-attempt (:id part)]}
      (:refusal win) {:refusal [:part (:id part) (:refusal win)]}
      win (prob b)
      :else 0)))

(defn approval
  "SituatedSplitRow.approval. One adequacy forecast for the assembly and
   all statements, then one feasibility pass per part."
  [proposal]
  (reduce *' (:proposal-adequacy step/provisional) (map (comp prob :share) (:parts proposal))))

(defn parent [proposal]
  (get-in proposal [:parent :hole :id]))

(defn shares-match?
  "The forecast and the waiting draft use the same starting shares."
  [saved proposal]
  (split/shares-match? saved proposal))

(defn- flat-piece? [part]
  (and (empty? (:needs part)) (nil? (:built part))))

(defn- flat-part? [proposal]
  (and (empty? (get-in proposal [:parent :needs]))
       (every? flat-piece? (:parts proposal))))

(defn- repeated-part [parts]
  (let [n (count parts)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i seen #{}]
      (when (< i n)
        (let [id (:id (get parts i))]
          (if (contains? seen id) id (recur (inc' i) (conj seen id))))))))

(defn- part-rates [saved proposal]
  (let [parts (vec (:parts proposal))
        i 0]
    ^{:decreases (-' (count parts) i)}
    (loop [i i rates {}]
      (if (= i (count parts))
        rates
        (let [part (get parts i)]
          (if (:built part)
            (recur (inc' i) rates)
            (let [rate (fill-chance part (:current saved))]
              (if (:refusal rate)
                rate
                (recur (inc' i) (assoc rates (:id part) rate))))))))))

(defn- accepted [saved proposal rates p]
  {:pre [(map? proposal) (map? rates)]}
  (let [parts (vec (:parts proposal))
        i 0
        flat (flat-part? proposal)]
    ^{:decreases (-' (count parts) i)}
    (loop [i i units {}]
      (if (= i (count parts))
        (if flat
          (plan/mass units #{} nil {:scale p :law {}})
          (plan/mass-by saved (split/install saved proposal) units #{}
                        {:grants {} :scale p :law {}}))
        (let [part (get parts i)
              id (:id part)]
          (recur (inc' i) (if (:built part)
                            units
                            (assoc units i {:id id :kind :row :goal (:goal part)
                                            :rate (get rates id)}))))))))

(defn- positive-mass? [cell]
  (pos? (second cell)))

(defn- refused [saved attempts proposal p accepted supplied]
  (let [id (parent proposal)
        units (if (contains? attempts id)
                {0 {:id id :kind :row :rate (plan/rate saved id supplied)
                    :goal (get (get-in saved [:mission :want-of]) id #{})}}
                {})
        context {:grants {} :scale (-' 1 p) :law accepted}]
    (if (plan/free? saved)
      (plan/mass units #{} nil context)
      (plan/mass-by saved saved units #{} context))))

(defn- law [saved attempts proposal rates supplied]
  (let [p (approval proposal)]
    (into {} (filterv positive-mass?
                      (refused saved attempts proposal p (accepted saved proposal rates p) supplied)))))

(defn forecast
  "SituatedSplitRow.forecast. The distribution is over gains alone."
  [view saved proposal]
  (let [repeated (repeated-part (vec (:parts proposal)))
        ids (plan/attempts view saved)]
    (cond
      (:refusal ids) ids
      repeated {:refusal [:duplicate-part-id repeated]}
      :else (let [rates (part-rates saved proposal)]
              (if (:refusal rates) rates (law saved ids proposal rates nil))))))

(defn row-id [candidate]
  (if (string? candidate) candidate (parent candidate)))

(defn ready-entry? [saved candidate]
  (or (string? candidate) (shares-match? saved candidate)))

(defn- split-entry [saved candidate]
  {:pre [(map? saved) (or (string? candidate) (map? candidate))]}
  (let [id (row-id candidate)
        goals (get-in saved [:mission :want-of])
        entry {:row-id id :square {:then (get goals id #{})}}]
    (if (string? candidate)
      (assoc entry :kind :question)
      (-> entry
          (assoc :kind :split)
          (assoc :pattern (get-in candidate [:fit 0 :pattern]))
          (assoc :proposal candidate)))))

(defn- combine [starts gains]
  (reduce-kv (fn [result start p]
               (reduce-kv (fn [result gain r]
                            (update result (set/union start gain) (fnil + 0) (* p r)))
                          result gains))
             {} starts))

(defn- split-kind? [entry]
  (contains? #{:question :split} (:kind entry)))

(defn- selected [entries squares]
  (let [n (count entries)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i chosen []]
      (if (= i n)
        chosen
        (let [entry (get entries i)]
          (recur (inc' i) (if (and (contains? squares i) (split-kind? entry))
                            (conj chosen i)
                            chosen)))))))

(defn- simple? [saved entries chosen]
  (let [n (count chosen)
        i 0]
    (and (plan/free? saved)
         ^{:decreases (-' n i)}
         (loop [i i]
           (or (= i n)
               (let [entry (get entries (get chosen i))]
                 (and (or (= :question (:kind entry))
                          (flat-part? (:proposal entry)))
                      (recur (inc' i)))))))))

(defn- branch-table [saved entries chosen yes rates]
  (let [n (count chosen)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i table saved excluded #{} fresh {} grants {}]
      (if (= i n)
        {:table table :excluded excluded :fresh fresh :grants grants}
        (let [key (get chosen i)
              entry (get entries key)
              id (plan/owner entry)
              ok (contains? yes key)]
          (cond
            (= :question (:kind entry))
            (recur (inc' i) table (conj excluded id) fresh
                   (if ok (assoc grants id (plan/yields entries key)) grants))
            ok
            ;; With no feasibility reading, child keeps the part's share.
            ;; Credit reads the installed goal, fill and needs.
            (recur (inc' i) (split/install table (:proposal entry))
                   (conj excluded id) (into fresh (get rates key)) grants)
            :else (recur (inc' i) table excluded fresh grants)))))))

(defn- work-draws [saved attempts excluded fresh supplied]
  (let [ids (vec (into (set/difference attempts excluded) (keys fresh)))
        i 0]
    ^{:decreases (-' (count ids) i)}
    (loop [i i units {}]
      (if (= i (count ids))
        units
        (let [id (get ids i)
              rate (if (contains? fresh id) (get fresh id) (plan/rate saved id supplied))]
          (recur (inc' i) (assoc units i {:id id :kind :row :rate rate})))))))

(defn- ordinary-draws [saved entries ordinary units supplied]
  (let [indices (vec ordinary)
        i 0
        offset (count units)]
    ^{:decreases (-' (count indices) i)}
    (loop [i i units units]
      (if (= i (count indices))
        units
        (let [key (get indices i)
              entry (get entries key)]
          (recur (inc' i)
                 (assoc units (+' offset i) {:id (plan/owner entry) :kind :square
                                            :rate (plan/chance-of saved entry key supplied)
                                            :goal (plan/yields entries key)})))))))

(defn- joint [saved entries attempts data chosen ordinary start]
  (let [branches (plan/subsets chosen)
        approval (:approval data)
        i 0]
    ^{:decreases (-' (count branches) i)}
    (loop [i i result {}]
      (if (= i (count branches))
        (into {} (filterv positive-mass? result))
        (let [yes (get branches i)
              p (plan/weight approval yes)]
          (if (zero? p)
            (recur (inc' i) result)
            (let [branch (branch-table saved entries chosen yes (:rates data))
                  work (work-draws saved attempts (:excluded branch) (:fresh branch) (:chances data))
                  draws (ordinary-draws saved entries ordinary work (:chances data))
                  context {:grants (:grants branch) :scale p :law result}]
              (recur (inc' i) (plan/mass-by saved (:table branch) draws start context)))))))))

(defn- legacy-predict [saved entries attempts data partial start]
  (let [laws (:laws data)
        active (filterv #(contains? laws %) (:squares partial))
        remaining (reduce disj attempts (map #(plan/owner (entries %)) active))
        projected (cond-> (update partial :squares #(reduce disj % active))
                    (contains? laws (:last partial)) (assoc :last nil))
        ordinary (fn [facts] (plan/hand-over saved entries remaining plan/chance-of (:chances data) projected facts))]
    (if (or (empty? active) (not= :just-handed (:phase partial)))
      (ordinary start)
      (let [starts (reduce #(combine %1 (laws %2)) {start 1} active)]
        (reduce-kv (fn [result facts p]
                     (merge-with + result (update-vals (ordinary facts) #(* p %))))
                   {} starts)))))

(defn- retain-attempts [attempts entries squares]
  {:pre [(set? attempts) (vector? entries) (set? squares)]}
  (let [n (count entries)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i retained attempts]
      (if (= i n)
        retained
        (let [entry (get entries i)]
          (recur (inc' i)
                 (if (and (contains? squares i) (not (split-kind? entry)))
                   (disj retained (plan/owner entry))
                   retained)))))))

(defn- predict [saved entries attempts data partial start]
  (let [squares (:squares partial)
        chosen (selected entries squares)
        attempts (if (and (:displace? data) (= :just-handed (:phase partial)))
                   (retain-attempts attempts entries squares)
                   attempts)]
    (cond
      (or (empty? chosen) (not= :just-handed (:phase partial)))
      (plan/hand-over saved entries attempts plan/chance-of (:chances data) partial start)
      (simple? saved entries chosen) (legacy-predict saved entries attempts data partial start)
      :else (joint saved entries attempts
                   (assoc data :approval (select-keys (:approval data) chosen))
                   chosen (set/difference squares (set chosen)) start))))

(defn- prediction-data [saved entries ids supplied]
  (let [n (count entries)
        i 0
        free (plan/free? saved)]
    ^{:decreases (-' n i)}
    (loop [i i rates {} approvals {} laws {}]
      (if (= i n)
        {:rates rates :approval approvals :laws laws}
        (let [entry (get entries i)]
          (case (:kind entry)
            :question (let [q (if (nil? supplied) (plan/added)
                                  (get (get supplied :question) (plan/owner entry)))]
                        (recur (inc' i) rates
                               (assoc approvals i {:rate q})
                               (assoc laws i (plan/mix q #{} (plan/yields entries i)))))
            :split (let [proposal (:proposal entry)
                         part-rates (part-rates saved proposal)]
                     (if (:refusal part-rates)
                       part-rates
                       (recur (inc' i) (assoc rates i part-rates)
                              (assoc approvals i {:rate (approval proposal)})
                              (if (and free (flat-part? proposal))
                                (assoc laws i (law saved ids proposal part-rates supplied))
                                laws))))
            (recur (inc' i) rates approvals laws)))))))

(defn- repeated-draft-part [entries]
  (let [n (count entries)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (when (< i n)
        (let [entry (get entries i)
              repeated (when (= :split (:kind entry))
                         (repeated-part (vec (get-in entry [:proposal :parts]))))]
          (if repeated repeated (recur (inc' i))))))))

(defn- prediction-for [saved entries menu displace? supplied]
  (let [used (when (some? supplied) (plan/on-save saved entries supplied))
        ids (when-not (:refusal used) (plan/attempts-for saved menu used))
        repeated (repeated-draft-part entries)]
    (cond
      (:refusal used) used
      (:refusal ids) ids
      repeated {:refusal [:duplicate-part-id repeated]}
      :else
      (let [laws (prediction-data saved entries ids used)
            laws (if (:refusal laws) laws
                     (assoc (assoc laws :displace? displace?) :chances used))]
        (if (:refusal laws) laws (partial predict saved entries ids laws))))))

(defn- catalogue [saved base candidates]
  (into base (map #(split-entry saved %) (distinct candidates))))

(defn prediction
  "SituatedSplitRow.prediction. With displace? true, a selected ordinary
   entry replaces its owner's attempt in a just-handed plan."
  ([view saved proposals]
   {:pre [(map? view) (map? saved)]}
   (prediction view saved proposals false))
  ([view saved proposals displace?]
   {:pre [(map? view) (map? saved) (boolean? displace?)]}
   (prediction view saved proposals displace? nil))
  ([view saved proposals displace? supplied]
   {:pre [(boolean? displace?)]}
   (let [menu (click/actions view saved)]
     (if (:refusal menu)
       menu
       (let [base (plan/mission-entries view saved menu)]
         (if (:refusal base)
           base
           (prediction-for saved (catalogue saved base proposals) menu displace? supplied)))))))

(defn- ready-splits? [saved entries squares i]
  {:pre [(vector? entries) (integer? i) (<= 0 i) (<= i (count entries))]
   :decreases (-' (count entries) i)}
  (if (< i (count entries))
    (let [entry (nth entries i)]
      (if (and (contains? squares i) (= :split (:kind entry))
               (not (ready-entry? saved (:proposal entry))))
        false
        (recur saved entries squares (inc' i))))
    true))

(defn- part-id [part] (:id part))

(defn- depends-on? [a b]
  (contains? (set (get-in a [:parent :needs])) (parent b)))

(defn- compatible? [a b]
  (or (not= :split (:kind b))
      (let [a (:proposal a)
            b (:proposal b)
            names-a (set (mapv part-id (:parts a)))
            names-b (set (mapv part-id (:parts b)))]
        (and (empty? (set/intersection names-a names-b))
             (not (depends-on? a b))
             (not (depends-on? b a))))))

(defn- separate-reviews? [entries chosen]
  (let [n (count chosen)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (or (= i n)
          (let [entry (get entries (get chosen i))
                j (inc' i)]
            (and (or (not= :split (:kind entry))
                     ^{:decreases (-' n j)}
                     (loop [j j]
                       (or (= j n)
                           (and (compatible? entry (get entries (get chosen j)))
                                (recur (inc' j))))))
                 (recur (inc' i))))))))

(defn allowed
  "SituatedSplitRow.allowed. Selected reviews need matching shares,
   disjoint part names and no dependency between their parents."
  [saved entries eligibility squares joinings]
  {:pre [(map? saved) (vector? entries)]}
  (and (plan/good? saved entries eligibility squares joinings)
       (ready-splits? saved entries squares 0)
       (separate-reviews? entries (selected entries squares))))

(defn- part-facts [parts facts]
  (let [parts (vec parts)
        n (count parts)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i facts facts]
      (if (= i n)
        facts
        (recur (inc' i) (set/union facts (:goal (get parts i))))))))

(defn- proposal-facts [proposals]
  (let [proposals (vec proposals)
        n (count proposals)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i facts #{}]
      (if (= i n)
        facts
        (recur (inc' i) (part-facts (:parts (get proposals i)) facts))))))

(defn- split-trial-data [saved menu entries proposals displace? supplied]
  {:entries entries
   :facts (proposal-facts proposals)
   :review-law (get supplied :review)
   :prediction (prediction-for saved entries menu displace? supplied)
   :allowed (partial allowed saved)})

(defn prepared
  "The split trial inputs shared by scoring and replay. The caller may
   opt into displacing attempts owned by selected ordinary entries."
  ([view saved proposals horizon]
   {:pre [(map? view) (map? saved)]}
   (prepared view saved proposals horizon false))
  ([view saved proposals horizon displace?]
   {:pre [(map? view) (map? saved) (boolean? displace?)]}
   (prepared view saved proposals horizon displace? nil))
  ([view saved proposals horizon displace? supplied]
   {:pre [(map? view) (map? saved) (boolean? displace?)]}
   (let [options {:proposals proposals :displace? displace? :chances supplied}]
     (plan/trial-for
      view saved horizon
      (fn [menu base]
        (let [proposals (:proposals options)
              entries (catalogue saved base proposals)]
          (split-trial-data saved menu entries proposals (:displace? options) (:chances options))))))))

(defn- pattern-entry-present? [entries entry i]
  {:pre [(vector? entries) (integer? i) (<= 0 i) (<= i (count entries))]
   :decreases (-' (count entries) i)}
  (and (< i (count entries))
       (or (= entry (get entries i))
           (recur entries entry (inc' i)))))

(defn- context-entries [base admissible]
  (let [n (count base)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i entries [] eligibility []]
      (if (= i n)
        {:entries entries :eligibility eligibility}
        (let [entry (get base i)]
          (if (pattern-entry-present? entries entry 0)
            (recur (inc' i) entries eligibility)
            (recur (inc' i) (conj entries entry)
                   (conj eligibility (when-not (= :request (:kind entry))
                                      {:failed (if (contains? admissible i)
                                                 [] [:inadmissible])})))))))))

(defn prepared-context
  "SituatedRetyping.trial. Resolve the handed catalogue and index the
   caller's readings in that order. Attempts come from the save's actions."
  ([view saved context search]
   {:pre [(map? view) (map? saved) (map? context)]}
   (prepared-context view saved context search nil))
  ([view saved context search readings]
   {:pre [(map? view) (map? saved) (map? context)]}
   (if (:refusal context)
     context
     (let [menu (click/actions view saved)]
       (if (:refusal menu)
         menu
         (let [candidates (:candidates context)
               base (context-entries (:base context) (:admissible context))
               entries (catalogue saved (:entries base) candidates)
               chances (plan/chances-from-readings saved entries readings)]
           (if (:refusal chances)
             chances
             (let [extras (-' (count entries) (count (:entries base)))
                   eligibility (into (:eligibility base) (repeat extras nil))
                   data (assoc (split-trial-data saved menu entries candidates true chances)
                               :eligibility eligibility)
                   prediction (:prediction data)]
               (if (:refusal prediction)
                 prediction
                 (let [prepared (plan/trial-from view saved search (:menu context) data)]
                   (if (and (= :listing (:stage search)) (nil? (:refusal prepared)))
                     (let [listed (assoc prepared :attempt-menu menu)]
                       (if (nil? chances) listed (assoc listed :chances chances)))
                     prepared)))))))))))

(defn trial
  "SituatedSplitRow.trial at the initial reading."
  ([view saved proposals horizon]
   (trial view saved proposals horizon false))
  ([view saved proposals horizon displace?]
   (let [result (prepared view saved proposals horizon displace?)]
     (or (:model result) result))))

(defn choose-with-menu
  ([view saved candidates horizon]
   {:pre [(map? view) (map? saved)]}
   (choose-with-menu view saved candidates horizon false))
  ([view saved candidates horizon displace?]
   {:pre [(map? view) (map? saved) (boolean? displace?)]}
   (choose-with-menu view saved candidates horizon displace? nil))
  ([view saved candidates horizon displace? supplied]
   {:pre [(map? view) (map? saved) (boolean? displace?)]}
   (let [trial (prepared view saved candidates horizon displace? supplied)]
     {:menu (:menu trial) :plan (plan/choose-trial saved trial)})))

(defn choose
  ([view saved candidates horizon]
   (choose view saved candidates horizon false))
  ([view saved candidates horizon displace?]
   (:plan (choose-with-menu view saved candidates horizon displace?))))

(defn check
  ([view saved proposals horizon result]
   (check view saved proposals horizon false result))
  ([view saved proposals horizon displace? result]
   (plan/check-trial saved (prepared view saved proposals horizon displace?) result)))
