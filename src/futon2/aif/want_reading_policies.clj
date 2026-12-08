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
            [futon2.aif.want-cascade-acceptance :as acceptance]
            [futon2.aif.want-cascade-scoring :as scoring]))

(def schema :wm/want-reading-policies-v1)

(defn precedence
  "The co-application precedence of CASCADE for TARGET, as its producer
  `want-cascade-scoring/candidate` builds it from the nodes and the unit
  counts of TEST-HISTORY. The menu row carries this value, after-selection
  binds it into the entry's action with the rest of the row, and the runner
  rebuilds it here and refuses an action whose precedence differs
  (PC-R2' (b1), claude-27's route ruling, constraint 1). The canonical
  cascade digest does not cover it: the digest is over the arrangement."
  [cascade target test-history]
  (let [cascade (assoc cascade :target target)
        counts (scoring/pattern-counts [cascade] (or test-history {}))]
    (:precedence (scoring/candidate cascade (get counts (:id cascade))))))

(defn- policy
  [cascade target test-history]
  {:cascade-id (:id cascade)
   :wants (:wants cascade)
   :nodes (:nodes cascade)
   :precedence (precedence cascade target test-history)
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
   row-id to candidate entries (a manifest keyed by line, written before item 21
   slice 3, is refused :candidates-keyed-by-line; a record want with no string
   :row-id is refused :row-id-absent, with those wants' lines under :rows, before
   any cascade is built, since a cascade names its rows by row-id and never
   falls back to the line), TEST-HISTORY pattern -> {:stood n :refuted m}
   (absent means {}). Returns one reading policy per cascade of
   `want-cascade/cascades`, ordered by the score's :G ascending then
   :cascade-id, refusals last; :unserved is carried through unchanged. With no
   cascades at all the result is a typed refusal :no-want-served with no
   :policies key."
  [{:keys [record candidates test-history]}]
  (if (and (map? candidates) (some integer? (keys candidates)))
    ;; a manifest written before item 21 slice 3 keys candidates by line; read
    ;; by row-id it would find no pool for any node and say :pool-not-recorded,
    ;; which is false, so it is refused by name instead
    {:schema schema
     :target (:target record)
     :mission-sha256 (:mission-sha256 record)
     :library-commit (:library-commit record)
     :refusal :candidates-keyed-by-line
     :lines (vec (sort (filter integer? (keys candidates))))}
  (if-let [rows (seq (keep #(when-not (string? (:row-id %)) (:row %)) (:wants record)))]
    {:schema schema
     :target (:target record)
     :mission-sha256 (:mission-sha256 record)
     :library-commit (:library-commit record)
     :refusal :row-id-absent
     :rows (vec rows)}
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
                        (mapv #(policy % (:target envelope) history)
                              (:cascades envelope)))))))))
