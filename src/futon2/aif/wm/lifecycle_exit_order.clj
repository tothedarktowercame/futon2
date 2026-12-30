(ns futon2.aif.wm.lifecycle-exit-order
  "LifecycleExitOrder. Read a mission's stage verdicts without inferring
   a verdict from prose. Only the reader interprets document syntax."
  (:require [clojure.string :as str]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]))

(def stages
  "LifecycleExitOrder.Stage, with HEAD preceding the seven phases."
  [:HEAD :IDENTIFY :MAP :DERIVE :ARGUE :VERIFY :INSTANTIATE :DOCUMENT])

(def verdicts
  "LifecycleExitOrder.Verdict."
  #{:not-started :not-met :met})

(defn order
  "LifecycleExitOrder.order and order_nodup."
  [with-head?]
  (if with-head? stages (subvec stages 1)))

(defn exits
  "LifecycleExitOrder.Exits. Complete the ordered list with notStarted
   at every stage lacking a verdict."
  [with-head? by-stage]
  (mapv (fn [stage] [stage (get by-stage stage :not-started)]) (order with-head?)))

(defn first-open
  "LifecycleExitOrder.firstOpen and firstOpen_cons. Skip only met stages."
  [exits]
  (some (fn [[stage verdict]] (when (not= :met verdict) stage)) exits))

(defn update-exits
  "LifecycleExitOrder.Update and update_cons. Replace only the named
   stage, then compute firstOpen on the resulting list."
  [exits phase verdict]
  (let [updated (mapv (fn [[stage :as entry]]
                        (if (= stage phase) [phase verdict] entry))
                      exits)]
    {:exits updated :first-open (first-open updated)}))

(def ^:private stage-pattern
  (str "(" (str/join "|" (map name stages)) ")"))

(def ^:private heading
  (re-pattern (str "^[\\t ]*##[\\t ]+(?:\\d+[.)]?[\\t ]+)?" stage-pattern "\\b")))

(def ^:private exit-prefix
  (re-pattern (str "^\\s*\\*\\*" stage-pattern " exit")))

(def ^:private verdict-line
  (re-pattern (str exit-prefix ": (Met|Not met|Not started)(?:\\s*\\([^()]*\\))?\\.\\*\\*"
                   "(?=$|[\\s:({\\[])")))

(defn- read-line-entry
  "Collect the literal verdict and its location, or retain an unrecognised
   exit line for the caller. A new level-two heading ends the previous one."
  [state index text]
  (if (re-find #"^[\t ]*##[\t ]+" text)
    (let [stage (some-> (re-find heading text) second keyword)]
      (cond-> (assoc state :heading stage)
        (= :HEAD stage) (assoc :head-heading? true)))
    (if-let [[_ name label] (re-find verdict-line text)]
      (let [stage (keyword name)
            verdict (case label "Met" :met "Not met" :not-met "Not started" :not-started)
            entry {:stage stage :verdict verdict :line (inc index) :text text}]
        (cond-> (update state :verdict-lines conj entry)
          (and (:heading state) (not= (:heading state) stage))
          (update :misplaced conj (assoc entry :heading (:heading state)))))
      (if (re-find exit-prefix text)
        (update state :verdict-lines-not-read conj {:line (inc index) :text text})
        state))))

(defn read-exits
  "Read LifecycleExitOrder.Exits from a mission. The file convention is
   provisional where Lean leaves withHead to the caller. See
   lifecycle-provisional-settings/settings :with-head. A verdict starts
   after optional indentation. One non-nested parenthesis may precede the
   full stop. The closing bold marker admits end of line, whitespace,
   colon, (, { or [. Report verdict lines not read and misplaced lines."
  [text]
  (let [scan (reduce-kv read-line-entry
                        {:head-heading? false :verdict-lines [] :misplaced [] :verdict-lines-not-read []}
                        (str/split-lines text))
        grouped (group-by :stage (:verdict-lines scan))
        diagnostics (assoc (dissoc scan :heading) :head-verdict? (contains? grouped :HEAD))
        with-head? (boolean (some diagnostics (get-in provisional/settings [:with-head :sources])))
        diagnostics (assoc diagnostics :with-head? with-head?)
        duplicates (vec (for [stage (order with-head?)
                              :let [entries (grouped stage)]
                              :when (> (count entries) 1)]
                          {:stage stage :lines (mapv :line entries)}))]
    (if (seq duplicates)
      (merge diagnostics {:status :refused :reason :duplicate-exit-verdict
                          :duplicates duplicates} (first duplicates))
      (assoc diagnostics :status :ok
             :exits (exits with-head? (into {} (map (juxt :stage :verdict) (:verdict-lines scan))))))))
