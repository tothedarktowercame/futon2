(ns futon2.aif.wm.split-requests
  "Pure questions and replies for LifecycleSplit.approved at 1a1bc4ca06.
   Lean does not specify how a question reaches a seat. Nothing is sent
   or applied here. LifecycleSplit.Valid and the rise test belong to the
   split checker, which also decides what to do with a negative answer."
  (:require [clojure.string :as str]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.seat-requests :as seats]))

(defn- part-text [{:keys [id statement goal resolver needs]}]
  (str "Part " id "\n"
       "Statement: " statement "\n"
       "Facts to deliver: " (str/join ", " (map pr-str goal)) "\n"
       "Who is to do it: " (if (= :operator (:kind resolver)) "the operator" (:identity resolver)) "\n"
       (when (seq needs) (str "Needs: " (str/join ", " needs) "\n"))))

(defn- question [{:keys [proposal to] :as request}]
  (str (seats/context request)
       "Read only. Change nothing except one new note of your own under /home/joe/storage/"
       to "/ explaining your judgment. A no is as good an answer as a yes.\n\n"
       "Assembly: " (:assembly proposal) "\n"
       ;; approved asks that the review name this pattern, so the judge is told it.
       (when-let [[id] (:pattern (first (:fit proposal)))]
         (str "The pattern this split was drafted from: " id
              ". Whether it fits is a separate question; do not judge it here.\n"))
       "If every part were done as stated, would the hole's present statement be met, "
       "in the way this text says?\n\n"
       (str/join "\n" (map part-text (:parts proposal))) "\n"
       "For each part, answer both questions in order.\n"
       seats/adequacy-question
       "Can this part be done as it is stated, now, with what exists? Look before you answer. "
       "If it needs other parts, take those as done.\n\n"
       seats/collected
       "Reply with exactly one fenced edn block containing one map with exactly these keys:\n"
       ":text-sha256 the hash of the mission bytes you read, a string\n"
       ":assembly :adequate or :inadequate\n"
       ":parts a vector in the order listed, one map per part with exactly these keys:\n"
       "  :id the part's id, a string\n"
       "  :adequacy :adequate or :inadequate\n"
       "  :can-be-done true or false\n"
       ":receipt the path of your note, a nonblank string"))

(defn split-review-request
  "Ask one independent seat about an unreviewed assembly and its parts."
  [mission-id benefits titles reading {:keys [parent proposer review parts] :as proposal} seat-id]
  (cond
    (not (and (seats/written? seat-id) (seats/written? proposer))) {:refusal :unnamed-seat}
    (= proposer seat-id) {:refusal :same-seat}
    (or (some? review) (some #(or (some? (:vote %)) (some? (:feasibility %))) parts))
    {:refusal :already-reviewed}
    :else
    (let [request (assoc (seats/row-context mission-id benefits titles reading parent)
                         :kind :split-review :to seat-id :proposal proposal)]
      (assoc request :prompt (question request)))))

(defn- part-error [part]
  (if-not (map? part)
    {:refusal :invalid-part}
    (or (seats/field-error part #{:id :adequacy :can-be-done})
        (cond
          (not (#{:adequate :inadequate} (:adequacy part))) {:refusal :invalid-adequacy}
          (not (boolean? (:can-be-done part))) {:refusal :invalid-can-be-done}))))

(defn- review-error [proposal {:keys [assembly parts receipt]}]
  (cond
    (not (#{:adequate :inadequate} assembly)) {:refusal :invalid-assembly}
    (not (seats/written? receipt)) {:refusal :blank-receipt}
    (not (vector? parts)) {:refusal :wrong-parts}
    :else
    (or (some part-error parts)
        (when (not= (mapv :id (:parts proposal)) (mapv :id parts))
          {:refusal :wrong-parts}))))

(defn- vote [evidence text pattern verdict]
  {:proposal text :pattern pattern :verdict verdict
   :evidence (assoc evidence :value (if (= :adequate verdict)
                                      :passing-witness :recorded-mismatch))})

(defn- reviewed-part [evidence part {:keys [adequacy can-be-done]}]
  (let [observation (assoc evidence :hole-id (:id part))]
    (assoc part
           :vote (vote observation (:statement part) nil adequacy)
           :feasibility (assoc observation :value (if can-be-done
                                                    :passing-witness :recorded-mismatch)))))

(defn reviewed-proposal
  "Return the proposal and exchange, or a named refusal. The measured
   cost level is supplied by the caller. A negative judgment is evidence."
  [request proposal reply cost]
  (let [{:keys [proposer parent fit parts]} proposal
        {:keys [report exchange refusal] :as checked}
        (seats/checked-report request (seats/read-reply request reply)
                              #{:text-sha256 :assembly :parts :receipt})]
    (cond
      (or (not= :split-review (:kind request)) (not= proposal (:proposal request)))
      {:refusal :wrong-request :exchange exchange}
      (= proposer (:agent-id exchange)) {:refusal :same-seat :exchange exchange}
      refusal checked
      (nil? cost) {:refusal :missing-cost :exchange exchange}
      (not (contains? (:cost step/provisional) cost)) {:refusal :invalid-cost :exchange exchange}
      :else
      (if-let [error (review-error proposal report)]
        (assoc error :exchange exchange)
        (let [evidence {:instrument (:instrument step/provisional)
                        :cost cost :author proposer :judge (:agent-id exchange)
                        :artifact-revision (:text-sha256 report)
                        :evidence [:external-judgment (:receipt report)]}
              review (vote (assoc evidence :hole-id (get-in parent [:hole :id]))
                           (:assembly proposal) (:pattern (first fit)) (:assembly report))]
          {:exchange exchange
           :proposal (assoc proposal :review review
                            :parts (mapv (partial reviewed-part evidence) parts (:parts report)))})))))
