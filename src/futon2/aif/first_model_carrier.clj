(ns futon2.aif.first-model-carrier
  "Pure adapter from a verified completed-run observation and checked lower
  estimate to the first aligned four-kind observation.  Completion and record
  hashing remain owned by outer-pending-observation; this namespace refuses
  missing evidence and never invents a default vector."
  (:require [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def schema :wm/kinds-observation-v1)
(def kind-order
  [:lower/eased-tension
   :task/completion-station
   :task/relevance
   :task/ready-gain])
(def completion-station-outcomes
  (vec (for [completion [:stopped :completed]
             station [:no-jam :setup :selection :authoring :review :revision :close]]
         [completion station])))
(def relevance-outcomes [:pending :irrelevant :relevant])
(def ready-gain-outcomes [:none :one :several])
(def completed-ending-classes #{:focused :related :unrelated})
(def relevant-ending-classes #{:focused :related})

(def stage->station
  {:initialization :setup
   :runner-source :setup
   :code-state :setup
   :agent-readiness :setup
   :substrate-preflight :setup
   :preference-refresh :setup
   :ticket-readiness-refresh :setup
   :selection-world :selection
   :selection :selection
   :ordinary-ingress :selection
   :selected-target-reading :selection
   :occurrence-square-authoring :authoring
   :construction :authoring
   :author-dispatch :authoring
   :author-wait :authoring
   :artifact-binding :authoring
   :build-resolution :authoring
   :reviewer-dispatch :review
   :reviewer-wait :review
   :review-evidence-correction-wait :review
   :cascade-resume :revision
   :cascade-revision-interpretation :revision
   :revision-wait :revision
   :revision-build :revision
   :grounding :close
   :standing-completion :close
   :delivery-qa :close
   :discovery-close :close
   :close :close})

(def ^:private sha256-pattern #"[0-9a-f]{64}")

(defn content-pin?
  "A compact content reference.  Byte verification belongs to the producer
  named by the receipt; this adapter checks that no unpinned reference crosses."
  [x]
  (and (map? x)
       (string? (:path x))
       (not-empty (:path x))
       (string? (:sha256 x))
       (boolean (re-matches sha256-pattern (:sha256 x)))))

(defn- finite-nonnegative? [x]
  (and (number? x) (Double/isFinite (double x)) (not (neg? x))))

(defn- point [outcomes value]
  (mapv #(if (= value %) 1 0) outcomes))

(defn- refusal [reason & [detail]]
  (merge {:status :refused :reason reason} detail))

(defn- failure-present? [failure]
  (and (map? failure) (not (contains? failure :absent))))

(defn adapt
  "Construct the first-model observation.

  Inputs are already-separated evidence boundaries:
  * :ending is the :ready result of outer-pending-observation/observe;
  * :record-facts are the small fields read from that same pinned record;
  * :lower is a checked lower stopped-estimate receipt; and
  * :incident-report-pin is required only for abstention.

  Returns {:status :ready :observation ...} or one typed refusal."
  [{:keys [ending record-facts lower incident-report-pin]}]
  (let [run-id (:run-id ending)
        ending-class (:ending-class ending)
        failure (:failure record-facts)
        stopped? (= :stop-the-line ending-class)
        failure? (failure-present? failure)
        abstained? (= :abstained (:kind failure))
        stage (:stage failure)
        station (when stopped? (stage->station stage))
        gain (:observed-gain record-facts)]
    (cond
      (not= :ready (:status ending))
      (refusal :ending/not-verified)

      (or (not (string? run-id))
          (not (content-pin? (:record-pin ending)))
          (not (string? (:completion-pin ending))))
      (refusal :ending/identity-or-pin)

      (not= run-id (:run/id record-facts))
      (refusal :record/run-identity)

      (not= :wm/lower-producer-receipt-v1 (:schema/id lower))
      (refusal :lower/receipt-required)

      (not (and (content-pin? (:model-pin lower))
                (content-pin? (:record-pin lower))
                (content-pin? (:checker-receipt-pin lower))))
      (refusal :lower/pins)

      (or (not (vector? (:outcomes lower)))
          (empty? (:outcomes lower))
          (not= (count (:outcomes lower)) (count (:vector lower)))
          (not-every? finite-nonnegative? (:vector lower)))
      (refusal :lower/vector)

      (and (false? (:received? lower))
           (some #(not= 0 %) (:vector lower)))
      (refusal :lower/masked-nonzero)

      (not (or (contains? completed-ending-classes ending-class) stopped?))
      (refusal :ending/unmapped {:ending-class ending-class})

      (and stopped? (not failure?))
      (refusal :ending/failure-mismatch)

      (and (not stopped?) failure?)
      (refusal :ending/failure-mismatch)

      (and stopped? (nil? stage))
      (refusal :stage/required)

      (and stopped? (nil? station))
      (refusal :stage/unmapped {:runtime-stage stage})

      (and abstained? (not (content-pin? incident-report-pin)))
      (refusal :incident/report-required)

      (not (contains? (set ready-gain-outcomes) gain))
      (refusal :ready-gain/unmapped {:observed-gain gain})

      :else
      (let [completion (if stopped? :stopped :completed)
            station (if stopped? station :no-jam)
            relevance (cond
                        stopped? :pending
                        (contains? relevant-ending-classes ending-class) :relevant
                        :else :irrelevant)]
        {:status :ready
         :observation
         {:schema schema
          :run/id run-id
          :kind-order kind-order
          :kinds
          [{:id :lower/eased-tension
            :outcomes (:outcomes lower)
            :received? (:received? lower)
            :vector (:vector lower)
            :source-pin (:record-pin lower)}
           {:id :task/completion-station
            :outcomes completion-station-outcomes
            :received? true
            :vector (point completion-station-outcomes [completion station])}
           {:id :task/relevance
            :outcomes relevance-outcomes
            :received? true
            :vector (point relevance-outcomes relevance)}
           {:id :task/ready-gain
            :outcomes ready-gain-outcomes
            :received? true
            :vector (point ready-gain-outcomes gain)}]
          :projection {:completion completion
                       :station station
                       :relevance relevance
                       :ready-gain gain}
          :record-pin (:record-pin ending)
          :incident (when stopped?
                      {:failure-kind (:kind failure)
                       :runtime-stage stage
                       :report-pin incident-report-pin})}}))))
