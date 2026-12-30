(ns futon2.aif.wm.plan-turn
  "One reached plan turn with one lower result and its point message."
  (:require [clojure.java.io :as io]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-enaction :as enaction]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]
            [futon2.aif.wm.lifecycle-write-back :as write]
            [futon2.aif.wm.plan-ascent :as ascent]
            [futon2.aif.wm.plan-prediction :as prediction]
            [futon2.aif.wm.plan-trial :as plan]))

(defn- check-pin [kept catalogue table current]
  (let [pinned (assoc current :owners (:owners catalogue))
        reading (assoc pinned :reading (:reading table))]
    (or (some (fn [check] (when (= :refused (:status check)) check))
              [(plan/pin-check (:pin kept) pinned)
               (plan/pin-check (:pin catalogue) pinned)
               (plan/pin-check (:pin catalogue) reading)])
        {:status :ok})))

(defn- ended [lower refusal]
  (if (= :ok (get-in lower [:write :status]))
    {:status :ended :reason (:reason refusal) :write (:write lower)
     :commit (:commit lower) :lower lower}
    refusal))

(defn- refused-stop [lower refusal]
  ;; K6 has already published the line. Retain the write and the certified
  ;; lower evidence, but withhold the updated columns, claim and message.
  (if (= :ok (get-in lower [:write :status]))
    (let [before (update-keys (get-in lower [:decision :columns]) first)
          retained (-> lower (dissoc :claim :up) (assoc :counts before))]
      (merge refusal (ended retained refusal)))
    refusal))

(defn- advance [kept pin lower finish]
  ;; K52 can supply a default at zero. Retain only messages actually read.
  (let [prefix (subvec (:finishes kept) 0 (:t kept))
        state (assoc kept :pin pin :finishes (conj prefix finish))
        result (plan/score-step state)
        advanced (:state result)
        outcome (cond
                  (:withheld result) (refused-stop lower result)
                  (not= :ok (:status result)) (ended lower result)
                  :else (merge {:status :ok :trial advanced :finish finish :lower lower :pin pin}
                               (select-keys result [:record :verdict :certificate])))]
    (if (and (#{:ok :ended} (:status outcome)) (> (:t advanced 0) (:t kept)))
      (assoc outcome :belief-before (plan/plan-belief kept)
                     :belief-after (plan/plan-belief advanced))
      outcome)))

(defn- after-write [kept catalogue before lower repo path]
  ;; K6 verified the exact edit against the pinned bytes before publication.
  ;; Compare its digest to HEAD again, allowing an intervening empty commit.
  (let [current (write/committed-reading repo path)
        reading (:reading current)
        bytes (get-in lower [:write :bytes])]
    (if-not (and (bytes? bytes)
                 (= reading (get-in lower [:write :table :reading])
                    (get-in lower [:after :reading]))
                 (= (identity/sha256 bytes) (:content-sha256 reading)))
      (ended lower {:reason :plan-pin-foreign-change})
      (let [after (assoc (:after lower) :bytes bytes)
            result (ascent/ascend catalogue before after lower)
            pin (assoc (:pin catalogue) :reading reading :commit (:commit current)
                       :sha256 (:content-sha256 reading))]
        (if (= :ok (:status result))
          (advance kept pin lower (:finish result))
          (ended lower result))))))

(defn- enact [kept catalogue before down inputs repo path]
  (let [{:keys [handed pin]} down
        {:keys [above judge receipt record-text at]} inputs
        selection (enaction/select-dispatch before pin handed (or above "plan") judge catalogue)]
    (if-let [record (:dispatch selection)]
      (let [lower (enaction/continue-chain! before pin handed (:decision selection) record
                                            receipt record-text (or at (write/utc-minute)) catalogue)]
        (if (= :refused (:status lower))
          (ended lower (select-keys lower [:status :reason]))
          (after-write kept catalogue before lower repo path)))
      selection)))

(defn joined-turn
  "Read K58's prediction at the next reached turn. A return-only habit at
  zero has no action step under claude-67's ruling. Its finish is the pinned
  start by LifecycleHoleAscent.returnUp. K59 requires a checked step-one cell
  and is used only after an enacted step. A published edit survives refusal."
  [kept catalogue before-table lower-inputs]
  (let [path (or (:path lower-inputs) (get-in before-table [:reading :path]))
        repo (when path (.getParentFile (.getAbsoluteFile (io/file path))))
        current (when path (write/committed-reading repo path))
        t (:t kept)]
    (cond
      (= :refused (:status kept)) kept
      (= :refused (:status catalogue)) catalogue
      (= :refused (:status before-table)) before-table
      (or (not= :active (:phase kept)) (not (nat-int? t)))
      {:status :refused :reason :not-reached}
      (or (>= t (get-in kept [:plan :plan-fuel])) (>= t (get-in kept [:model :horizon])))
      {:status :refused :reason :plan-fuel-exhausted}
      (< (count (:finishes kept)) t) {:status :refused :reason :missing-plan-evidence}
      :else
      (let [check (check-pin kept catalogue before-table current)]
        (if (= :refused (:status check))
          check
          (let [before-table (choice/with-before-text before-table (::write/text (meta current)))
                down (prediction/turn-hand-down catalogue before-table kept t provisional/settings)
                handed (:handed down)]
            (cond
              (= :refused (:status down)) down
              (and (zero? t) (every? zero? (vals (dissoc handed #{}))))
              (let [replay (choice/replay before-table catalogue)
                    decision (if (= :ok (:status replay))
                               (choice/choice before-table (:pin down) handed (:columns replay))
                               replay)]
                (if (= :selected (:status decision))
                  (advance kept (assoc (:pin catalogue) :commit (:commit current))
                           {:status :stopped-at-zero :written nil} (:sigma0 catalogue))
                  decision))
              :else (enact kept catalogue before-table down lower-inputs repo path))))))))
