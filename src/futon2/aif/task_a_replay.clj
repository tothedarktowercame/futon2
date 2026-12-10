(ns futon2.aif.task-a-replay
  "Replay the terminal consumptions of data/wm-learning/outer-state.edn into
  (predicted, observed) pairs for the learned A (futon2.aif.task-learning).

  The hidden state s at the time of choice is not stored in the 2026-11
  records (kimi-learned-a-discovery-report.md Q3), but each consumption's
  receipt pins its tick-run record (:record-pin {:path :sha256}), which pins
  its selection record (:selection-record {:path :sha256}), and the selection
  record carries the score inputs: :outer/selection :cascades (each with
  :pick :patterns :relation :class) and :field-facts :admitted (target ->
  fact map).  With theta = 1 the co-application transition is deterministic,
  so the enacted cascade's predicted horizon ending distribution q(ĉ) is
  recomputed by calling selection-canonical-g/score READ-ONLY on those
  inputs and reading the enacted cascade's :ending-predictions (the last
  epoch's prediction — observation-model/class-of-state applied to the
  predicted horizon belief under the CURRENT scorer).

  Every pin's sha256 is verified before the file is read; a mismatch, a
  missing input, or an unscored enacted cascade throws a typed refusal
  naming the run-id — no silent skip, no default class.

  SelectionR1 (E4): these clicks predate the linked-benefit belief and the
  records carry no r1 results, so r1-of is (constantly {:status :unlinked})
  — the pre-E4 point mass — and each result's :source states that.  A record
  that DOES carry r1 results (newer schema) supplies them instead.

  Pure and read-only: no store write, no JVM reload, no click."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [futon2.aif.selection-canonical-g :as selection-g]
            [futon2.aif.task-learning :as task-learning])
  (:import [java.security MessageDigest]))

(set! *warn-on-reflection* true)

;;; ---------------------------------------------------------------------------
;;; Pinned reads
;;; ---------------------------------------------------------------------------

(defn- sha256-file
  "The lowercase hex sha256 of the file at PATH."
  [^String path]
  (let [digest (MessageDigest/getInstance "SHA-256")]
    (with-open [in (io/input-stream (io/file path))]
      (let [buf (byte-array 65536)]
        (loop []
          (let [n (.read in buf)]
            (when (pos? n)
              (.update digest buf 0 n)
              (recur))))))
    (apply str (map #(format "%02x" %) (.digest digest)))))

(defn- read-pinned
  "Read the EDN file PIN points at after verifying its sha256.  A mismatch —
  the pinned file is not the file the receipt witnessed — refuses with
  {:kind :pin-sha256-mismatch}; a missing file with {:kind :pin-missing}.
  Both name the run-id and the pin."
  [run-id pin what]
  (let [^String path (:path pin)]
    (when-not (and path (.exists (io/file path)))
      (throw (ex-info (str what " pin names a file that does not exist")
                      {:kind :pin-missing :run-id run-id :what what :pin pin})))
    (let [actual (sha256-file path)]
      (when-not (= actual (:sha256 pin))
        (throw (ex-info (str what " pin's sha256 does not match the file on disk; refusing to replay from a record the receipt did not witness")
                        {:kind :pin-sha256-mismatch :run-id run-id :what what
                         :pin pin :actual-sha256 actual})))
      (edn/read-string (slurp path)))))

;;; ---------------------------------------------------------------------------
;;; Score-input reconstruction
;;; ---------------------------------------------------------------------------

(defn- entry-of-cascade
  "The score entry a selection-record cascade describes:
  {:id :patterns :pick :relation-class}, with a chain's :picks and
  :relation-classes when the record carries them."
  [cascade]
  (cond-> {:id (:id cascade)
           :patterns (:patterns cascade)
           :pick (:pick cascade)
           :relation-class (get-in cascade [:relation :class])}
    (:chain cascade)
    (assoc :picks (get-in cascade [:chain :picks])
           :relation-classes (get-in cascade [:chain :relation-classes]))))

(defn- picks-of-entry
  [{:keys [pick picks]}]
  (vec (remove #(or (nil? %) (= :no-pick %)) (or picks [pick]))))

(defn- r1-of-from-record
  "The SelectionR1 lookup the record supports.  The 2026-11 records carry no
  r1 results (they predate E4); then r1-of is the pre-E4 point mass and the
  returned :r1-source says so.  A record carrying :r1-results (pick ->
  item-r1 result) supplies them; a pick with no carried result is a
  refusal, never a default."
  [run-id sel]
  (if-let [results (:r1-results sel)]
    {:r1-of (fn [pick]
              (if (contains? results pick)
                (get results pick)
                (throw (ex-info "selection record carries r1 results but not for this pick"
                                {:kind :missing-r1-result :run-id run-id :pick pick}))))
     :r1-source :record}
    {:r1-of (constantly {:status :unlinked})
     :r1-source :absent-pre-e4-point-mass}))

(defn replay-one
  "Replay one terminal consumption RECEIPT (the value of an
  :outer/consumptions entry) into {:run-id :ending-class o :predicted q(ĉ)
  :source {...}}.  See the ns docstring for the chain and the refusal kinds."
  [receipt]
  (let [run-id (:run-id receipt)
        ending (:ending receipt)
        o (:ending-class ending)
        record-pin (:record-pin ending)]
    (when-not record-pin
      (throw (ex-info "terminal consumption carries no :record-pin; the predicted state is not recoverable"
                      {:kind :missing-record-pin :run-id run-id})))
    (let [tick-run (read-pinned run-id record-pin "tick-run record")
          sel-pin (:selection-record tick-run)]
      (when-not sel-pin
        (throw (ex-info "tick-run record carries no :selection-record pin"
                        {:kind :missing-selection-record-pin :run-id run-id})))
      (let [sr (read-pinned run-id sel-pin "selection record")
            sel (:outer/selection sr)
            cascades (:cascades sel)
            admitted (get-in sel [:field-facts :admitted])
            enacted-id (:cascade-id sel)]
        (when-not (and (sequential? cascades) (seq cascades))
          (throw (ex-info "selection record carries no cascades to replay"
                          {:kind :missing-cascades :run-id run-id})))
        (when-not (map? admitted)
          (throw (ex-info "selection record carries no :field-facts :admitted fact map"
                          {:kind :missing-field-facts :run-id run-id})))
        (let [entries (mapv entry-of-cascade cascades)
              picks (distinct (mapcat picks-of-entry entries))
              missing-facts (remove #(contains? admitted %) picks)]
          (when (seq missing-facts)
            (throw (ex-info "selection record's :field-facts :admitted has no fact for a menu pick"
                            {:kind :missing-pick-fact :run-id run-id
                             :picks (vec missing-facts)})))
          (when-not (some #(= enacted-id (:id %)) entries)
            (throw (ex-info "the enacted cascade id is not among the record's cascades"
                            {:kind :enacted-cascade-absent :run-id run-id
                             :cascade-id enacted-id})))
          (let [{:keys [r1-of r1-source]} (r1-of-from-record run-id sel)
                facts (into {} (map (fn [p] [p (get admitted p)])) picks)
                scored (selection-g/score entries facts selection-g/interpretations r1-of)
                row (get-in scored [:by-id enacted-id])]
            (when-not (= :scored (:status row))
              (throw (ex-info "the enacted cascade does not score under the current scorer"
                              {:kind :enacted-cascade-unscored :run-id run-id
                               :cascade-id enacted-id
                               :refusal (or (:refusal row) (:refusal scored))})))
            (let [q (last (:ending-predictions row))]
              (when-not (and (map? q) (seq q))
                (throw (ex-info "the enacted cascade has no horizon ending prediction"
                                {:kind :missing-ending-prediction :run-id run-id
                                 :cascade-id enacted-id})))
              {:run-id run-id
               :ending-class o
               :predicted q
               :source {:selection-record (:path sel-pin)
                        :sha256 (:sha256 sel-pin)
                        :r1 r1-source}})))))))

(def terminal-ending-classes
  "The receipt classes that count as terminal outcomes (the learned A's
  columns).  :not-yet-evaluated consumptions are not replayed."
  #{:focused :related :unrelated :stop-the-line})

(defn pinned-selection
  "The pinned selection map (:outer/selection of the pinned selection
  record) a consumption RECEIPT witnessed — the same pin chain replay-one
  walks (:ending :record-pin -> tick-run record -> :selection-record pin),
  without replaying the cascade.  Refuses with the same typed kinds:
  :missing-record-pin, :missing-selection-record-pin, :pin-missing,
  :pin-sha256-mismatch.  Read-only."
  [receipt]
  (let [run-id (:run-id receipt)
        record-pin (get-in receipt [:ending :record-pin])]
    (when-not record-pin
      (throw (ex-info "consumption carries no :record-pin; the pinned selection is not recoverable"
                      {:kind :missing-record-pin :run-id run-id})))
    (let [tick-run (read-pinned run-id record-pin "tick-run record")
          sel-pin (:selection-record tick-run)]
      (when-not sel-pin
        (throw (ex-info "tick-run record carries no :selection-record pin"
                        {:kind :missing-selection-record-pin :run-id run-id})))
      (:outer/selection (read-pinned run-id sel-pin "selection record")))))

(defn replay-pairs
  "Replay every terminal consumption in the outer-state file at
  OUTER-STATE-PATH: a vector ordered by the receipt's :click-count-before
  (the map's iteration order is not the click order), one entry per terminal
  consumption, of {:run-id :ending-class o :predicted q(ĉ) :source {...}}.
  Any pin mismatch or missing input throws; nothing is skipped silently."
  [outer-state-path]
  (let [os (edn/read-string (slurp outer-state-path))
        consumptions (:outer/consumptions os)]
    (when-not (map? consumptions)
      (throw (ex-info "outer-state carries no :outer/consumptions map"
                      {:kind :missing-consumptions :path outer-state-path})))
    (into []
          (comp (map val)
                (filter #(contains? terminal-ending-classes
                                    (get-in % [:ending :ending-class])))
                (map replay-one))
          (sort-by (fn [[_ receipt]] (get-in receipt [:click-count-before] 0))
                   consumptions))))

(defn pairs-for-a
  "The posterior-weighted pairs for task-learning/advance-a-trial from a
  REPLAY vector, against the CURRENT A-COUNTS.

  SPM learns a from o ⊗ X with X the state belief AFTER o
  (spm_MDP_VB_X.m:1120-1130): the replayed q(ĉ) is the belief BEFORE the
  ending was observed, so each ĉ is reweighted by the likelihood of the
  observed ending under the current A — w(ĉ) ∝ A(o|ĉ)·q(ĉ), normalised over
  ĉ — and each (ĉ, w) cell yields one pair.  A point-mass q(ĉ) gives weight
  1 as before (the posterior over one class is 1 whatever the likelihood).

  A replayed ĉ whose column has no counts throws task-learning's
  {:kind :unseen-state}; a zero total — the observed ending has no
  likelihood under any believed ĉ — throws {:kind :zero-posterior-mass}
  naming the run-id.  Weighting by the prior q(ĉ) instead is the planted
  bug: the posterior is what SPM's o ⊗ X update means."
  [a-counts replay]
  (into []
        (mapcat (fn [{:keys [run-id ending-class predicted]}]
                  (let [unnorm (into {}
                                     (map (fn [[c q]]
                                            [c (* q (get (task-learning/a-likelihood a-counts c)
                                                         ending-class 0))]))
                                     predicted)
                        total (reduce + 0 (vals unnorm))]
                    (when (zero? total)
                      (throw (ex-info "observed ending has no likelihood under any believed predicted class; the posterior is not normalisable"
                                      {:kind :zero-posterior-mass :run-id run-id
                                       :ending-class ending-class :predicted predicted})))
                    (map (fn [[c w]]
                           (let [posterior (/ w total)]
                             (cond-> {:predicted c :ending-class ending-class}
                               (not= 1 posterior) (assoc :weight posterior))))
                         unnorm))))
        replay))
