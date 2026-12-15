(ns futon2.aif.kinds.store
  "Atomic compare-and-swap persistence for checked kinds trials."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.kinds.record :as record]
            [futon2.aif.load-identity :as load-identity])
  (:import [java.nio.channels FileChannel]
           [java.nio.file Files StandardCopyOption StandardOpenOption]))

(load-identity/register! *ns* *file*)

(def schema :wm/kinds-store-v1)
(def ^:dynamic *before-atomic-move* (fn [_ _] nil))

(defn initial-state []
  {:schema/id schema :revision 0 :closed-trials {} :current nil})

(defn digest [state] (identity/digest state))

(defn- refusal [state reason & [detail]]
  {:status :refused :reason reason :detail detail :state state})

(defn close-state
  "Pure CAS transition. CHECKED-RECORD must pass the complete clause tree."
  [state expected-digest checked-record epsilon]
  (let [run-id (:run/id checked-record)
        prior (get-in state [:closed-trials run-id])
        checked (record/check checked-record epsilon)
        record-digest (identity/digest checked-record)]
    (cond
      (not= schema (:schema/id state)) (refusal state :store/schema)
      (not= expected-digest (digest state)) (refusal state :store/cas-mismatch)
      (not (:valid? checked)) (refusal state :store/record-invalid (:clauses checked))
      (and prior (= record-digest (:record-digest prior)))
      {:status :duplicate :state state :receipt (:receipt prior)}
      prior (refusal state :store/changed-duplicate)
      :else
      (let [receipt {:schema/id :wm/atomic-trial-close-v1 :run/id run-id
                     :before-state-digest expected-digest
                     :record-digest record-digest
                     :next-counts-digest (identity/digest (:count-learning checked-record))
                     :next-transition-digest (identity/digest (:transition checked-record))
                     :next-rate-digest (identity/digest (get-in checked-record [:precision :next]))}
            entry {:record-digest record-digest :receipt receipt}
            next (-> state
                     (assoc-in [:closed-trials run-id] entry)
                     (assoc :current {:counts (:count-learning checked-record)
                                      :transitions (:transition checked-record)
                                      :rates (get-in checked-record [:precision :next])})
                     (update :revision inc))]
        {:status :committed :state next
         :receipt (assoc receipt :after-state-digest (digest next))}))))

(defn read-state [path]
  (edn/read-string (slurp (io/file path))))

(defn write-initial! [path]
  (spit (io/file path) (str (pr-str (initial-state)) "\n"))
  (initial-state))

(defn close-file!
  "Serialize writers with a sibling lock file, apply the pure CAS transition,
  and atomically replace the state.  A failed hook or move leaves the old file."
  [path expected-digest checked-record epsilon]
  (let [target (io/file path)
        lock-file (io/file (str path ".lock"))]
    (with-open [channel (FileChannel/open (.toPath lock-file)
                                          (into-array StandardOpenOption
                                                      [StandardOpenOption/CREATE
                                                       StandardOpenOption/WRITE]))
                _lock (.lock channel)]
      (let [current (read-state target)
            result (close-state current expected-digest checked-record epsilon)]
        (if (not= :committed (:status result))
          result
          (let [temp (io/file (.getParentFile target)
                              (str "." (.getName target) "." (random-uuid) ".tmp"))]
            (spit temp (str (pr-str (:state result)) "\n"))
            (*before-atomic-move* temp target)
            (Files/move (.toPath temp) (.toPath target)
                        (into-array StandardCopyOption
                                    [StandardCopyOption/ATOMIC_MOVE
                                     StandardCopyOption/REPLACE_EXISTING]))
            result))))))
