(ns futon2.aif.want-reading-policies
  "One want-recruitment record turned into reading policies for its mission,
   each scored by the ruled acceptance reading.

   Pure: this joins `want-cascade/cascades` (recruitment -> cascades) with
   `want-cascade-acceptance/score` (acceptance per row, ruled 2026-12-04) and
   adds nothing of its own to the arithmetic. No reader call, nothing written,
   and nothing here is on the click path.

   Missing :test-history means {}. A cascade over the acceptance scorer's row
   limit is kept, its score is the scorer's typed refusal, and it is ordered
   after every scored policy."
  (:require [futon2.aif.want-cascade :as want-cascade]
            [futon2.aif.want-cascade-acceptance :as acceptance]))

(def schema :wm/want-reading-policies-v1)

(defn- policy
  [cascade test-history]
  {:cascade-id (:id cascade)
   :wants (:wants cascade)
   :nodes (:nodes cascade)
   :score (acceptance/score cascade test-history)})

(defn- sort-key
  "Refusals last (rank 1) ordered by :cascade-id; scored entries (rank 0) by
   the score's :G ascending, then :cascade-id."
  [{:keys [cascade-id score]}]
  (if (contains? score :refusal)
    [1 0 cascade-id]
    [0 (:G score) cascade-id]))

(defn- sort-policies
  [policies]
  (vec (sort-by sort-key policies)))

(defn policies
  "RECORD is a :wm/want-recruitment-v1 record, CANDIDATES the manifest's map of
   row to candidate entries, TEST-HISTORY pattern -> {:stood n :refuted m}
   (absent means {}). Returns one reading policy per cascade of
   `want-cascade/cascades`, ordered by the score's :G ascending then
   :cascade-id, refusals last; :unserved is carried through unchanged. With no
   cascades at all the result is a typed refusal :no-want-served with no
   :policies key."
  [{:keys [record candidates test-history]}]
  (let [envelope (want-cascade/cascades record candidates)
        history (or test-history {})
        base {:schema schema
              :target (:target envelope)
              :mission-sha256 (:mission-sha256 envelope)
              :library-commit (:library-commit envelope)
              :unserved (:unserved envelope)}]
    (if (empty? (:cascades envelope))
      (assoc base :refusal :no-want-served)
      (assoc base
             :policies (sort-policies
                        (mapv #(policy % history) (:cascades envelope)))))))
