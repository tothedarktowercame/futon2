(ns futon2.aif.task-trial
  "R14 piece 2: the trial carrier, `:outer/trial` in the outer state.

  A trial is T click epochs (SPM spm_MDP_VB_X: T outcomes, T-1 actions, o_1
  observed before action 1). T is outer-select/max-chain-depth, passed in by
  the caller; it is never the longest chain of the pinned set, since a trial
  needs at least two actions for F to differ between policies (claude-11,
  R14 piece 1/2 packets, 2026-12-10).

  The policy set is pinned at click 1 from the selection that enacted a
  task: one policy per scored benefit entry of the selection's
  :policy-posterior (the grain task-policy-free-energy keys F by), plus
  stopping. Each policy keeps
    :actions  the picks recorded at click 1, padded with :stop to T (never
              chain ids: a chain id is recomputed from the current field
              every click and may name different picks later);
    :q        the entry's :ending-predictions, already padded to T by the
              scorer (piece 1);
    :G :ln-E :pi :pi-0  click 1's terms from :policy-posterior (piece 0).
  The click-1 precision (beta prior, beta, gamma) is kept beside them.
  :observed starts empty: F at epoch 1 is the common term recorded by
  piece 0 (:f-source :trial-epoch-1-common); nothing is written for it here.
  Policies are never removed from a trial by what is enacted later.

  Pure functions. outer-state validates the key on read and write."
  (:require [futon2.aif.task-policy-free-energy :as policy-f]))

(def trial-schema :wm/outer-trial-v1)

(def stop-action
  "The empty action (outer-select/stop-action)."
  :stop)

(defn- refusal [kind data]
  (merge {:status :refused :kind kind} data))

(defn- pick? [a]
  (and (string? a) (seq a)))

(defn- action? [a]
  (or (= stop-action a) (pick? a)))

(defn- policy-refusal [T {:keys [id actions q] :as policy}]
  (cond
    (not (map? policy)) (refusal :trial-policy-not-a-map {:policy policy})
    (not (vector? actions)) (refusal :trial-actions-not-a-vector {:policy id})
    (not= T (count actions)) (refusal :trial-actions-length {:policy id :T T :count (count actions)})
    (some (complement action?) actions)
    (refusal :trial-unknown-action {:policy id :actions (vec (remove action? actions))})
    ;; padding only: once a policy stops it takes no further pick
    (some pick? (drop-while pick? actions))
    (refusal :trial-action-after-stop {:policy id :actions actions})
    (not (vector? q)) (refusal :trial-q-not-a-vector {:policy id})
    (not= T (count q)) (refusal :trial-q-length {:policy id :T T :count (count q)})
    (some (complement map?) q) (refusal :trial-q-not-a-map {:policy id})
    (not (number? (:G policy))) (refusal :trial-g-absent {:policy id})))

(defn- f-value? [x]
  (or (= :infinite x) (and (number? x) (not (neg? x)))))

(defn- observed-refusal
  "An :observed entry (R14 piece 3, policy-f/trial-epoch-term) is the K-th
  epoch and either carries F for every policy (a number or :infinite) or
  says it added no term (:term :none)."
  [ids k entry]
  (cond
    (not (map? entry)) (refusal :trial-observed-entry-invalid {:epoch k})
    (not= k (:epoch entry)) (refusal :trial-observed-entry-invalid {:epoch k :entry-epoch (:epoch entry)})
    (= :none (:term entry)) (when (contains? entry :F)
                              (refusal :trial-observed-entry-invalid {:epoch k :reason :term-none-with-F}))
    (not (and (map? (:F entry)) (= ids (set (keys (:F entry))))
              (every? f-value? (vals (:F entry)))))
    (refusal :trial-observed-entry-invalid {:epoch k :reason :F-not-per-policy})))

(defn trial-refusal
  "Nil when TRIAL is a well-formed :outer/trial, else a typed refusal
  {:status :refused :kind k ...}. EXPECTED-T, when given, must equal the
  trial's :T (:trial-length-mismatch)."
  ([trial] (trial-refusal trial nil))
  ([trial expected-T]
   (let [{:keys [T policies opened-by observed epoch]} trial]
     (cond
       (not (map? trial)) (refusal :trial-not-a-map {})
       (not= trial-schema (:schema trial)) (refusal :trial-schema {:schema (:schema trial)})
       (not (pos-int? T)) (refusal :trial-length-invalid {:T T})
       (and (some? expected-T) (not= expected-T T))
       (refusal :trial-length-mismatch {:T T :expected expected-T})
       (not (and (map? opened-by) (pick? (:run-id opened-by))
                 (pick? (:selection-sha opened-by))))
       (refusal :trial-pin-missing {:opened-by opened-by})
       (not (vector? observed)) (refusal :trial-observed-not-a-vector {})
       ;; R14 piece 3: one :observed entry per enacted action epoch, so
       ;; :epoch is (count :observed) + 1, and T + 1 once all T are recorded
       (not (and (int? epoch) (<= 1 epoch (inc T)) (= epoch (inc (count observed)))))
       (refusal :trial-epoch-invalid {:epoch epoch :T T :observed (count observed)})
       (not (and (vector? policies) (seq policies))) (refusal :trial-policies-absent {})
       (not (apply distinct? (map :id policies)))
       (refusal :trial-policy-id-collision {:ids (mapv :id policies)})
       :else
       (or (some #(policy-refusal T %) policies)
           (some identity (map #(observed-refusal (set (map :id policies)) %1 %2)
                               (range 1 (inc (count observed))) observed))
           (let [stops (filter #(= policy-f/stopping-id (:id %)) policies)]
             (when-not (and (= 1 (count stops))
                            (every? #(= stop-action %) (:actions (first stops))))
               (refusal :trial-stopping-absent {}))))))))

(defn valid-trial?
  ([trial] (nil? (trial-refusal trial)))
  ([trial expected-T] (nil? (trial-refusal trial expected-T))))

(defn- refuse! [r]
  (throw (ex-info (str "Outer trial refused: " (name (:kind r))) r)))

(defn- picks-of-cascade [c]
  (vec (remove #(or (nil? %) (= :no-pick %))
               (or (get-in c [:chain :picks]) [(:pick c)]))))

(defn- pad [T xs]
  (vec (take T (concat xs (repeat stop-action)))))

(defn open-trial
  "The :outer/trial value pinned by SELECTION (the retained outer selection
  of click 1), or nil when the selection enacted no task (an abstained
  click opens no trial). OPTS: {:T trial length (required) :run-id the
  click's run id (required)}. Refuses (ex-info, typed) when the selection
  carries no :policy-posterior, a policy's entry or cascade is missing, its
  first recorded pick is not the posterior's first task, or the result is
  not a valid trial."
  [selection {:keys [T run-id]}]
  (when-let [target (get-in selection [:selection :selected :target])]
    (let [pp (:policy-posterior selection)
          _ (when-not (map? pp) (refuse! (refusal :trial-policy-posterior-absent {})))
          entry-by-id (into {} (map (juxt :entry-id identity)) (:benefit-entries selection))
          cascade-by-id (into {} (map (juxt :id identity)) (:cascades selection))
          policy
          (fn [{:keys [id first-task]}]
            (let [terms (get-in pp [:terms id])
                  base (select-keys terms [:G :ln-E :pi :pi-0])]
              (if (= policy-f/stopping-id id)
                (assoc base :id id :cascade-id policy-f/stopping-id
                       :actions (pad T [])
                       :q (get-in selection [:abstention :prediction :trajectory :ending-predictions]))
                (let [entry (or (entry-by-id id)
                                (refuse! (refusal :trial-entry-absent {:policy id})))
                      cascade (or (cascade-by-id (:cascade-id entry))
                                  (refuse! (refusal :trial-cascade-absent
                                                    {:policy id :cascade-id (:cascade-id entry)})))
                      picks (picks-of-cascade cascade)]
                  (when-not (= first-task (first picks))
                    (refuse! (refusal :trial-first-action-mismatch
                                      {:policy id :first-task first-task :picks picks})))
                  (assoc base :id id :cascade-id (:cascade-id entry) :benefit (:benefit entry)
                         :actions (pad T picks)
                         :q (:ending-predictions entry))))))
          trial {:schema trial-schema
                 :trial-id run-id
                 :T T
                 :epoch 1
                 :opened-by {:run-id run-id
                             :selection-id (:id selection)
                             :selection-sha (get-in selection [:enactment :selection-sha])
                             :chosen-task target}
                 :precision (select-keys pp [:beta-prior :beta :beta-source :gamma])
                 :f-source (:f-source pp)
                 :e-source (:e-source pp)
                 :policies (mapv policy (:candidates pp))
                 ;; entries that are not policies of this trial, as the
                 ;; posterior listed them (no pick: stopping itself; G not
                 ;; a number: not scored)
                 :same-as-stopping (vec (:same-as-stopping pp))
                 :unscored (vec (:unscored pp))
                 :observed []}]
      (when-let [r (trial-refusal trial T)] (refuse! r))
      trial)))
