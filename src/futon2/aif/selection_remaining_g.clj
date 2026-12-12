(ns futon2.aif.selection-remaining-g
  "R14 piece 5c: G at click t of a trial, over the epochs still to come.

  SPM spm_MDP_VB_X.m:804-880 conditions each policy's state belief on every
  outcome observed so far (the likelihood qL of an observed epoch j <= t,
  :832-835) and rolls it forward under that policy's own transitions B_pi
  (:845-846); G at t then sums over the epochs j = t..S (:900-925, `for j =
  t:S`). Here, for every pinned policy of TRIAL:

  - epochs 1..t-1 are replayed with selection-canonical-g/epoch-step from D,
    and each epoch's predicted belief is conditioned on the ending observed
    for it (observation-model/condition-on-class) before the next epoch
    starts from it. A missed prediction (every state gives the observed class
    probability 0) keeps the forward belief, :prediction-missed (SPM's
    spm_log floor, :1279-1282 and :866);
  - an epoch whose own action is the empty action (:stop) is not conditioned:
    nothing is observed for it. After a pick the empty epoch is the HELD
    epoch (E-kimi-task-592 item 1): the last pick's own model and target,
    as score's pad runs it. From D (the stopping policy) the empty action's
    emission is the null outcome :ending/not-yet-evaluated (E-kimi-task-592
    item 2; the terminal C gives it the intermediate preference 3/23), and
    conditioning refuses it (:ending-not-terminal, the named guard);
  - an observed entry with :term :none (no terminal ending was read) is not
    conditioned either;
  - G = the sum of the epoch Gs (each epoch row's :G-cascade) over t..T. At
    t = 1 nothing has been observed and G is the sum over 1..T from D.

  The model is the click-1 scoring context (CTX, selection-canonical-g/
  scoring-context), fixed for the trial as SPM fixes A and B within a trial.
  Callers: outer-select/select at t = 1 (R14 H2: the click-1 G of every
  policy and of the abstention is this sum) and the trial click t > 1
  (full-loop-runtime, piece 5g). Pure."
  (:require [futon2.aif.observation-model :as om]
            [futon2.aif.selection-canonical-g :as sg]
            [futon2.aif.task-policy-free-energy :as policy-f]))

(def ^:private stop-action :stop)

(defn- refuse! [kind data]
  (throw (ex-info (str "remaining-g refused: " (name kind))
                  (merge {:status :refused :kind kind} data))))

(defn- picks-of
  "The ordered picks of a scoring-context entry (as selection-canonical-g)."
  [{:keys [pick picks]}]
  (vec (remove #(or (nil? %) (= :no-pick %)) (or picks [pick]))))

(defn- context-id
  "The scoring-context entry a trial policy is scored as: stopping is the
  context's own stopping entry, every other policy its :cascade-id."
  [ctx {:keys [id cascade-id]}]
  (if (= policy-f/stopping-id id) (:stop-id ctx) cascade-id))

(defn- epoch-action
  "The epoch-step action for epoch K of a policy with N picks, as score runs
  it: the policy's own entry while K <= max(1, N), the held empty action
  after (E-kimi-task-592 item 1: HELD is the last real epoch's {:model
  :target}, as score's pad runs it)."
  [ctx-id n k held]
  (if (<= k (max 1 n))
    {:policy ctx-id :epoch k}
    (cond-> {:policy :stop :epoch k}
      held (assoc :held held))))

(defn- condition
  "[belief record] after observing ENTRY for STEP, whose own action is
  ACTION."
  [step action entry]
  (let [b (:belief-after step)]
    (cond
      (= stop-action action)
      [b {:status :not-conditioned :reason :empty-action}]

      (= :none (:term entry))
      [b {:status :not-conditioned :reason :no-terminal-ending
          :entry-reason (:reason entry)}]

      (nil? b)
      [nil {:status :not-conditioned :reason :epoch-not-scored}]

      :else
      (let [r (om/condition-on-class (:model step) b (:target step) (:ending-class entry))]
        [(:posterior r)
         (select-keys r [:status :observed-class :evidence :a-source :log-floor])]))))

(defn- policy-remaining-g [ctx T t observed policy]
  (let [cid (context-id ctx policy)
        entry (get-in ctx [:entry-by-id cid])
        _ (when-not entry
            (refuse! :policy-not-in-context {:policy (:id policy) :context-id cid}))
        picks (picks-of entry)
        actions (:actions policy)
        _ (when-not (and (vector? actions) (= T (count actions))
                         (= picks (vec (take-while #(not= stop-action %) actions)))
                         (every? #(= stop-action %) (drop (count picks) actions)))
            (refuse! :trial-actions-mismatch {:policy (:id policy) :actions actions :picks picks}))
        epochs
        (loop [k 1 b (:belief ctx) held nil acc []]
          (if (> k T)
            acc
            (let [step (sg/epoch-step ctx b (epoch-action cid (count picks) k held))
                  action (nth actions (dec k))
                  [b' rec] (if (< k t)
                             (condition step action (nth observed (dec k)))
                             [(:belief-after step) nil])
                  held' (if (and (:model step) (:target step))
                          {:model (:model step) :target (:target step)}
                          held)]
              (recur (inc k) b' held'
                     (conj acc (cond-> {:epoch k :action action :q (:q step) :G (:G step)
                                        ;; Q12 at click t: the patterns that
                                        ;; fire in the step that produced :G.
                                        :fired (sg/units->patterns (some-> (:fired-units step) deref))}
                                 (:terms step) (assoc :terms (:terms step))
                                 rec (assoc :conditioning rec)))))))
        summed (filterv #(<= t (:epoch %)) epochs)
        missing (vec (keep #(when-not (number? (:G %)) (:epoch %)) summed))]
    (cond-> {:epochs epochs :summed-epochs (mapv :epoch summed)}
      (empty? missing) (assoc :status :scored :G (reduce + 0 (map :G summed)))
      (seq missing) (assoc :status :g-absent :g-absent-epochs missing))))

(defn remaining-g
  "R14 piece 5c: {:t t :T T :law ... :by-policy {policy-id result}} for
  every policy of TRIAL at click T-NOW (see the ns doc). TRIAL needs :T,
  :policies (each {:id :cascade-id :actions}, :actions padded with :stop to
  T, as task-trial/open-trial pins them) and :observed (task-policy-free-
  energy/trial-epoch-term entries; the first T-NOW - 1 are used). A policy
  result is {:status :scored :G g :epochs [...] :summed-epochs [t..T]}, or
  :status :g-absent with :g-absent-epochs when an epoch in t..T has no
  scored G. Each epoch is {:epoch k :action a :q q :G g :fired f}, where f
  is what fires in the step that produced :G: selection-canonical-g/
  units->patterns of the epoch step's :fired-units, the units whose guards
  hold from that epoch's belief (fired-units' rule), not the candidate's
  :units (Q12 compares G with what produced it). A chain pick fires only
  when its guard [previous-pick :can-begin] holds, so a find-out-before-
  building chain's later picks fire []; a stop or held epoch fires [], and
  so does an epoch that was not scored. Plus :terms
  (the epoch's {:want-term :risk :ambiguity :novelty :combination}, as
  selection-canonical-g/epoch-step reports them) when it was scored and
  :conditioning for k < t. Refuses (ex-info, typed) :epoch-invalid,
  :observations-missing, :observed-entry-invalid, :policy-not-in-context
  and :trial-actions-mismatch; epoch-step and condition-on-class refusals
  propagate."
  [ctx trial t-now]
  (let [{:keys [T policies observed]} trial]
    (when-not (and (pos-int? T) (int? t-now) (<= 1 t-now T))
      (refuse! :epoch-invalid {:t t-now :T T}))
    (when-not (and (vector? observed) (<= (dec t-now) (count observed)))
      (refuse! :observations-missing {:t t-now :observed (count observed)}))
    (doseq [k (range 1 t-now)]
      (when-not (= k (:epoch (nth observed (dec k))))
        (refuse! :observed-entry-invalid {:epoch k :entry (nth observed (dec k))})))
    {:t t-now :T T
     :law :epoch-sum-from-conditioned-belief
     :by-policy (into {} (map (fn [p] [(:id p) (policy-remaining-g ctx T t-now observed p)]))
                      policies)}))
