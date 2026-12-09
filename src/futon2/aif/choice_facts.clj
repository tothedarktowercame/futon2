(ns futon2.aif.choice-facts
  "The facts of one choice, read the same way whichever kind of choice made it
  (shot 5, box S1, part 1).

  A click's decision is made either by the judge's law (the decision carries
  :selection-law and :selection-certificate) or by the want selection after
  the outer selection (run-want-selection: :selection-boundary
  :outer-selection, and the scored menu under `scored-menu-key`). Readers
  that want the candidates of the choice and their score terms call `facts`
  instead of reading the judge's certificate keys, which a want decision does
  not have.

  Each kind keeps its own names. A want policy's terms are the want score
  law's (:want-term, :acceptance-chance, ...); the judge's are the census
  terms (:A :C :D :E :F :Q). Nothing is renamed into the other's vocabulary,
  and :score-law says which one a candidate's :terms are in.

  The want selection computes no posterior over cascades and no chosen-action
  mass. Its :posterior is a named :not-applicable, never a number."
  (:require [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def schema :wm/choice-facts-v1)

(def scored-menu-key
  "Where run-want-selection keeps every scored policy of the want menu on the
  want decision. Its own key: not :selection-law, not :selection-certificate."
  :want-selection/scored-menu)

(def want-class-preference-not-kept
  "The reason a want choice's class-preference evidence is refused, in the
  loop-node receipt (CTAU-CLASS) and the R20 certificate (class-preference
  row) alike (shot 5, S1 parts 3c, 3d): want-cascade-acceptance/score weights
  the accepted and not-accepted outcomes by the terminal class preference,
  and the want decision does not keep the preference it used."
  :want-class-preference-not-kept)

(def want-selection-keeps-no-focus-receipt
  "The reason a want choice has no focus receipt, in the R20 certificate's
  strategic-focus row and the run-ending classification's focus source
  alike (shot 5, S1 parts 3d, 3e): neither the want decision nor the outer
  selection beside it keeps a previous focus, a current focus or a
  per-target focus relation."
  :want-selection-keeps-no-focus-receipt)

(def want-selection-keeps-no-prospective-carry
  "The reason a want choice's D-task dispatch has no prospective carry
  (shot 5, S1 part 3f). The judge's carry is the token-belief stage's
  [:selection-certificate :token-belief-stage :prospective-carry]: the
  selection occurrence id and the [target token] universe the next
  selection's token belief starts from. The want selection builds no token
  belief stage, so it has no such occurrence or universe to carry."
  :want-selection-keeps-no-prospective-carry)

(def want-selection-reads-no-target-policy-field
  "The reason a want click's run record has no selection frontier (shot 5,
  S1 part 3f2). The judge's frontier is the target policy field it read:
  every eligible target and which of them it assessed. The want selection
  chooses among cascades for the one target the outer selection gave it; it
  reads no target policy field, and its outer selection keeps only the
  selected target, not the admitted ones."
  :want-selection-reads-no-target-policy-field)

(def want-repeat-rule-reads-outer-repeat-inputs
  "The reason a want run's Q6 terminal has no selection-input digest (shot 5,
  S1 part 3i). The judge's digest is the q6 carrier's, over the scored
  reading-policy family its selector consumed, and the next run's Q6 compares
  it. The want selection computes no such digest; a want run's repeat rule is
  the runner's outer repeat comparison (outer-refusal-history), which compares
  the target, the selection-input digest at selection, the outer selection's
  identities and the run's artifact digests, not this carrier."
  :want-repeat-rule-reads-outer-repeat-inputs)

(defn- absent [choice reason]
  {:schema schema :status :absent :choice choice :reason reason})

(defn- judge-candidate-target
  "The same reading of a certificate candidate's target that
  selection-world/live-enumerated-targets used before this namespace."
  [candidate]
  (or (:target candidate)
      (get-in candidate [:policy :target])
      (get-in candidate [:f-prefix :policy :target])
      (get-in candidate [:action :target])))

(defn- judge-facts [decision chosen]
  (let [law (:selection-law decision)
        certificate (:selection-certificate decision)
        census (get-in certificate [:g-term-decomposition :policies])
        terms-of (fn [i candidate]
                   (let [policy (when (and (vector? census) (< i (count census)))
                                  (nth census i))]
                     (if (and policy (= (:id policy) (:id candidate)))
                       (:terms policy)
                       {:status :absent :reason :not-in-g-term-decomposition})))]
    {:schema schema
     :status :present
     :choice :judge-law
     :chosen chosen
     :rule (select-keys law [:applied :law :representative-rule])
     :score-law {:law (get-in certificate [:law-applied :law])
                 :terms :wm/g-term-decomposition-v1}
     :candidates (vec (map-indexed
                       (fn [i candidate]
                         {:id (:id candidate)
                          :target (judge-candidate-target candidate)
                          :G (:g candidate)
                          :terms (terms-of i candidate)})
                       (:candidates certificate)))
     :posterior (if (map? (:posterior law))
                  {:status :present :value (:posterior law)}
                  {:status :absent :reason :judge-law-recorded-no-posterior})}))

(defn- refused? [policy] (contains? (:score policy) :refusal))

(defn- in-rule-order?
  "Whether the kept menu is in the order the want rule states
  (want-selection-tie-rule: :G ascending, then :cascade-id ascending,
  refusals last). after-selection sorts it so (want-reading-policies
  sort-key); this only checks, so a rank is a position in that order."
  [policies]
  (let [key-of (fn [p] (if (refused? p)
                         [1 0.0 (str (:cascade-id p))]
                         [0 (double (get-in p [:score :G])) (str (:cascade-id p))]))]
    (and (every? #(or (refused? %) (number? (get-in % [:score :G]))) policies)
         (every? (fn [[a b]] (not (pos? (compare (key-of a) (key-of b)))))
                 (partition 2 1 policies)))))

(defn- want-facts [decision]
  (let [menu (get decision scored-menu-key)]
    (cond
      (not (and (map? menu) (seq (:policies menu))))
      (absent :want-selection :want-selection-scored-policies-not-kept)

      (not (in-rule-order? (:policies menu)))
      (absent :want-selection :want-menu-not-in-rule-order)

      :else
      {:schema schema
       :status :present
       :choice :want-selection
       :chosen (get-in decision [:action :id])
       ;; which selector made the choice: run-want-selection's boundary
       ;; (part 2c), so a record can say it without the live decision
       :route (:selection-boundary decision)
       :rule (:rule menu)
       :score-law (:score-law menu)
       ;; :rank is the position in the rule's order (1 = bound), part 2a
       :candidates (vec (map-indexed
                         (fn [i {:keys [cascade-id score]}]
                           {:id cascade-id
                            :target (:target menu)
                            :rank (inc i)
                            :G (:G score)
                            :terms (dissoc score :G :cascade-id)})
                         (:policies menu)))
       :posterior {:status :not-applicable
                   :reason :want-selection-computes-no-posterior}})))

(defn want-decision?
  "A decision made by run-want-selection. :selection-boundary :outer-selection
  is written there and nowhere else."
  [decision]
  (and (map? decision) (= :outer-selection (:selection-boundary decision))))

(defn- judge-certificate?
  "A selection certificate the judge wrote. A certificate holding only the
  loop-node receipt is not one: loop-node-exercise/require-complete! made
  it on a held want decision before shot 5 S1 part 3a, and on any decision
  that had none."
  [certificate]
  (and (map? certificate)
       (not= #{:loop-node-exercise} (set (keys certificate)))))

(defn judge-decision? [decision]
  (and (map? decision)
       (or (map? (:selection-law decision))
           (judge-certificate? (:selection-certificate decision)))))

(defn facts
  "The facts of the choice DECISION records, in one shape for both kinds:
  :choice (:judge-law or :want-selection), :chosen (the chosen id), :rule,
  :score-law, :candidates [{:id :target :G :terms}] with :terms in the score
  law's own names (a want candidate also carries :rank, its position in the
  rule's order; a want menu out of that order is a named absence), and :posterior (the judge's, or :not-applicable for a want
  choice) and, for a want choice, :route (the decision's :selection-boundary).
  A decision that is neither, or a want decision whose scored menu
  was not kept, is a named absence (:status :absent with :reason), never an
  empty candidate list."
  [decision]
  (cond
    (nil? decision) (absent nil :no-decision)
    (want-decision? decision) (want-facts decision)
    (judge-decision? decision) (judge-facts decision (get-in decision [:action :id]))
    :else (absent nil :decision-is-neither-judge-law-nor-want-selection)))

(defn- want-record?
  "A run record of a click the want selection decided, when the record
  itself can say so: the decomposition from-result wrote names the choice,
  or the record's :chosen carries the action's :kind :want-cascade (part
  2b), or the record retained what the want selection produced
  (:want-selection, since 2026-12-07). A record older than all three cannot
  be told from a record of no selection."
  [record]
  (let [decision (:decision record)
        retained (:want-selection record)]
    (or (= :want-selection (get-in decision [:g-term-decomposition :choice]))
        (= :want-cascade (get-in decision [:chosen :kind]))
        ;; the carrier says a want selection ran, not that it decided: a
        ;; record whose decision holds the judge's law is the judge's
        (and (map? retained) (not= :absent (:status retained))
             (contains? retained :selection-id)
             (not (judge-decision? decision))))))

(defn record-facts
  "The facts of the choice a persisted run RECORD holds, in `facts`' shape,
  for readers that have only the record (shot 5, S1 part 2c).

  A want record is read from the decomposition g-term-decomposition/
  from-result wrote at [:decision :g-term-decomposition] (the kept menu as
  :policies, with :rank and :target per policy, the rule, score law, route
  and the posterior's :not-applicable). A want record whose decomposition
  keeps no policies (one written before part 1, or a decision without its
  menu) is a named absence: the decomposition's own reason when it names
  the want choice, else :want-record-kept-no-menu. A judge record (a
  selection law or certificate on the decision) is `facts` of its decision,
  with the chosen id from the record's :chosen. Anything else is a named
  absence."
  [record]
  (let [decision (when (map? record) (:decision record))
        recorded (:g-term-decomposition decision)
        chosen-id (get-in decision [:chosen :id])]
    (cond
      (not (map? decision)) (absent nil :no-decision-on-record)

      (want-record? record)
      (if (and (= :want-selection (:choice recorded))
               (sequential? (:policies recorded)) (seq (:policies recorded)))
        {:schema schema
         :status :present
         :choice :want-selection
         :chosen (:chosen recorded)
         :route (:route recorded)
         :rule (:rule recorded)
         :score-law (:score-law recorded)
         :candidates (vec (:policies recorded))
         :posterior (:posterior recorded)}
        (absent :want-selection
                (if (= :want-selection (:choice recorded))
                  (or (:reason recorded) :want-record-kept-no-menu)
                  :want-record-kept-no-menu)))

      (judge-decision? decision) (judge-facts decision chosen-id)
      :else (absent nil :record-is-neither-judge-law-nor-want-selection))))
