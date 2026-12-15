(ns futon2.aif.kinds.qualification-evidence
  "Sealed evidence boundary for one prospective shadow click.  JVM artifacts
  carry the machine claim; compilation history and screen captures add a
  human-inspection claim without becoming prerequisites for replay."
  (:require [futon2.aif.action-identity :as identity]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def schema :wm/qualification-evidence-v1)
(def operator-event-types
  #{:authorize :stop :debugger-enter :repair :resume :terminate})
(def compilation-states #{:success :failure :killed})
(def capture-moments #{:before :after})

(defn evidence-ref? [x]
  (and (map? x)
       (= #{:path :sha256} (set (keys x)))
       (string? (:path x)) (not-empty (:path x))
       (string? (:sha256 x)) (not-empty (:sha256 x))))

(defn- operator-event? [x]
  (and (map? x)
       (= #{:seq :type :intent :at :turn-ref} (set (keys x)))
       (nat-int? (:seq x))
       (contains? operator-event-types (:type x))
       (keyword? (:intent x))
       (string? (:at x))
       (evidence-ref? (:turn-ref x))))

(defn- capture? [x]
  (and (map? x) (keyword? (:surface x))
       (contains? capture-moments (:moment x))
       (case (:status x)
         :captured (and (= #{:surface :moment :status :ref} (set (keys x)))
                        (evidence-ref? (:ref x)))
         :failed (and (= #{:surface :moment :status :reason} (set (keys x)))
                      (keyword? (:reason x)))
         false)))

(defn- compilation? [x]
  (and (map? x)
       (= #{:history/id :db-ref :command :started-at :ended-at :state
            :exit-code :git-commit}
          (set (keys x)))
       (every? #(and (string? (% x)) (not-empty (% x)))
               [:history/id :command :started-at :ended-at :git-commit])
       (evidence-ref? (:db-ref x))
       (contains? compilation-states (:state x))
       (case (:state x)
         :success (= 0 (:exit-code x))
         :failure (and (integer? (:exit-code x)) (not (zero? (:exit-code x))))
         :killed (nil? (:exit-code x))
         false)))

(defn seal [manifest]
  (assoc manifest :evidence-pin (identity/digest (dissoc manifest :evidence-pin))))

(defn check
  "Return separate machine and inspectability judgements.  A headless click can
  remain replayable machine evidence, but it cannot qualify the campaign."
  [manifest]
  (let [events (:operator-events manifest)
        artifacts (:artifacts manifest)
        machine
        {:schema (= schema (:schema/id manifest))
         :identity (every? #(and (string? (% manifest)) (not-empty (% manifest)))
                           [:run/id :click/id :model-pin :roster-pin])
         :artifacts (and (= #{:record :campaign-event :inspection-summary}
                            (set (keys artifacts)))
                         (every? evidence-ref? (vals artifacts)))
         :operator-events (and (vector? events)
                               (every? operator-event? events)
                               (= (mapv :seq events) (vec (range (count events)))))
         :sealed (= (:evidence-pin manifest)
                    (identity/digest (dissoc manifest :evidence-pin)))}
        inspection
        {:compilation-history (compilation? (:compilation manifest))
         :captures-accounted (and (vector? (:captures manifest))
                                  (seq (:captures manifest))
                                  (every? capture? (:captures manifest)))
         :visual-evidence (boolean (some #(= :captured (:status %))
                                         (:captures manifest)))}
        machine-valid? (every? true? (vals machine))
        inspectable? (every? true? (vals inspection))]
    {:machine-valid? machine-valid?
     :inspectable? inspectable?
     :qualification-valid? (and machine-valid? inspectable?)
     :clauses {:machine machine :inspection inspection}}))
