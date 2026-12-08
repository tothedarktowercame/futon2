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

(defn- judge-facts [decision]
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
     :chosen (get-in decision [:action :id])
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

(defn judge-decision? [decision]
  (and (map? decision)
       (or (map? (:selection-law decision))
           (map? (:selection-certificate decision)))))

(defn facts
  "The facts of the choice DECISION records, in one shape for both kinds:
  :choice (:judge-law or :want-selection), :chosen (the chosen id), :rule,
  :score-law, :candidates [{:id :target :G :terms}] with :terms in the score
  law's own names (a want candidate also carries :rank, its position in the
  rule's order; a want menu out of that order is a named absence), and :posterior (the judge's, or :not-applicable for a want
  choice). A decision that is neither, or a want decision whose scored menu
  was not kept, is a named absence (:status :absent with :reason), never an
  empty candidate list."
  [decision]
  (cond
    (nil? decision) (absent nil :no-decision)
    (want-decision? decision) (want-facts decision)
    (judge-decision? decision) (judge-facts decision)
    :else (absent nil :decision-is-neither-judge-law-nor-want-selection)))
