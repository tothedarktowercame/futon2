(ns futon2.aif.replay-progress
  "Switchable, compact progress and replay index for WM build clicks.

  This is not a second run authority.  It points at authoritative retained
  artifacts and records their digests; it never copies model transcripts or
  checkpoint bodies.  Omitting :replay-recording? (or setting it false)
  performs no write."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.interpretation-evidence :as evidence]))

(def schema :wm/replay-progress-v1)

(def phase-milestones
  {:opportunity :observed
   :selection :task-selected
   :cascade-execution :cascade-constructed
   :construction :action-constructed
   :dispatch :enacted
   :build :work-returned
   :adjudication :learned
   :close :trial-closed
   :certificate :certificate-generated})

(def milestone-order
  [:observed :task-selected :predecessor-valid :cascade-constructed
   :action-constructed :enacted :work-returned :learned :trial-closed
   :certificate-generated])

(defn enabled? [opts] (true? (:replay-recording? opts)))

(defn progress-file [opts]
  (io/file (or (:replay-recording-root opts)
               (io/file (or (:run-record-dir opts) "data/wm-runs") "replay"))
           (str "replay-progress-" (:run-id opts) ".edn")))

(defn read-events [opts]
  (let [f (progress-file opts)]
    (if-not (.isFile f) []
      (mapv edn/read-string (remove str/blank? (str/split-lines (slurp f)))))))

(defn record!
  "Append one digest-chained compact event when replay recording is enabled.
  PAYLOAD should contain identities, paths and digests, not artifact bodies."
  [opts payload]
  (when (enabled? opts)
    (when-not (seq (str (:run-id opts)))
      (throw (ex-info "Replay recording requires run identity"
                      {:kind :wm/replay-run-id-absent})))
    (let [f (progress-file opts)]
      (locking (.intern (.getCanonicalPath f))
        (let [events (read-events opts)
              previous (some-> events last :sha256)
              base {:schema schema
                    :run/id (:run-id opts)
                    :sequence (count events)
                    :previous-sha256 previous
                    :payload payload}
              event (assoc base :sha256 (evidence/value-digest base))]
          (io/make-parents f)
          (spit f (str (pr-str event) "\n") :append true)
          {:path (.getCanonicalPath f)
           :sequence (:sequence event)
           :sha256 (:sha256 event)})))))

(defn phase-event! [opts record]
  (record! opts
           (cond-> {:kind :phase
                    :phase (:phase record)
                    :transition (:transition record)
                    :at (:at record)}
             (and (= :end (:transition record))
                  (contains? phase-milestones (:phase record)))
             (assoc :milestone (get phase-milestones (:phase record)))
             (:failure-kind record) (assoc :failure-kind (:failure-kind record)))))

(defn checkpoint-event! [opts checkpoint cell]
  (record! opts {:kind :checkpoint
                 :checkpoint checkpoint
                 :milestone (get {:selection :task-selected
                                  :construction :action-constructed
                                  :dispatch :enacted
                                  :build :work-returned
                                  :adjudication :learned}
                                 checkpoint)
                 :cell-sha256 (evidence/value-digest cell)}))

(defn artifact-event! [opts milestone artifact]
  (record! opts {:kind :replay-artifact
                 :milestone milestone
                 :artifact artifact}))

