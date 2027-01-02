(ns futon2.aif.wm.pattern-use
  "Read one SavedOn as in PatternUse.lean at 874f74f81d.
   PatternOffers uses the same installation owner. The click does not consult it.
   A result records work, without choosing a learning signal or changing a belief.")

(defn- typing [mission place entry]
  (let [crumb (get entry 1)
        observation (:observation crumb)]
    {:mission mission :row (get-in crumb [:before :id])
     :pattern (:pattern observation) :place place
     :purpose {:kind :typing :statement (:proposal observation)
               :said (get entry 3) :effective (:verdict observation)
               :receipt (get-in observation [:evidence :evidence])}}))

(defn- part-pair [part]
  [(:id part) (:statement part)])

(defn- division [mission place split]
  (let [proposal (:proposal split)]
    {:mission mission :row (get-in proposal [:parent :hole :id])
     :pattern (get-in proposal [:fit 0 :pattern]) :place place
     :purpose {:kind :split :name (:name proposal) :accepted (:accepted split)
               :review (get-in proposal [:review :verdict])
               :parts (mapv part-pair (:parts proposal))}}))

(defn- fill [statement observation]
  {:row (:hole-id observation) :statement statement
   :result {:kind :fill :value (:value observation)
            :revision (:artifact-revision observation)}})

(defn- step [mission place entry]
  (case (first entry)
    :typing [{:use (typing mission place entry)}]
    :fill [{:work (fill (get entry 1) (get entry 2))}]
    :not-done (let [report (get entry 1)]
                [{:work {:row (:row report) :statement (:statement report)
                         :result {:kind :not-done :worker (:worker report)
                                  :receipt (:receipt report)}}}])
    []))

(defn- split-step [mission place split]
  (let [start [{:use (division mission place split)}]
        parts (if (:accepted split) (get-in split [:proposal :parts]) [])
        i 0]
    ^{:decreases (- (count parts) i)}
    (loop [i i out start]
      (if (= i (count parts))
        out
        (let [built (:built (get parts i))]
          (recur (inc' i)
                 (if built
                   (conj out {:work (fill (first built) (second built))})
                   out)))))))

(defn- divisions [mission length splits]
  ;; Group by the next trail position, retaining split ledger order within it.
  (let [i 0]
    ^{:decreases (- (count splits) i)}
    (loop [i i groups {}]
      (if (= i (count splits))
        groups
        (let [split (get splits i)
              position (min length (count (get-in split [:original :trail])))
              prior (get groups position [])]
          (recur (inc' i) (assoc groups position
                                 (into prior (split-step mission i split)))))))))

(defn events
  "Interleave divisions and trail entries. An original supplies only a position."
  [saved]
  {:pre [(map? saved) (vector? (:trail saved)) (vector? (get saved :splits []))]}
  (let [mission (get-in saved [:mission :entry :id])
        trail (:trail saved)
        groups (divisions mission (count trail) (get saved :splits []))
        i 0]
    ^{:decreases (- (count trail) i)}
    (loop [i i out []]
      (let [here (into out (get groups i []))]
        (if (= i (count trail))
          here
          (recur (inc' i) (into here (step mission i (get trail i)))))))))

(defn work-key
  "PatternUse.Work.key at mathlib4 761fc87acf. A fill names its row,
   statement and work revision. A report names its row, worker and receipt."
  [work]
  {:pre [(map? work)]}
  (let [result (:result work)]
    (if (= :fill (:kind result))
      [:fill (:row work) (:statement work) (:revision result)]
      [:report (:row work) (:worker result) (:receipt result)])))

(defn- includes-value? [values value]
  (let [i 0]
    ^{:decreases (- (count values) i)}
    (loop [i i]
      (cond
        (= i (count values)) false
        (= value (get values i)) true
        :else (recur (inc' i))))))

(defn- accepted? [use]
  (let [purpose (:purpose use)]
    (if (= :typing (:kind purpose))
      (= :adequate (:effective purpose))
      (:accepted purpose))))

(defn- matches? [use work]
  (let [purpose (:purpose use)]
    (and (accepted? use)
         (if (= :typing (:kind purpose))
           (and (= (:row use) (:row work))
                (= (:statement purpose) (:statement work)))
           (includes-value? (:parts purpose) [(:row work) (:statement work)])))))

(defn owner
  "The latest accepted installation matching the work's row and statement."
  [prior work]
  {:pre [(vector? prior) (map? work)]}
  (let [remaining (count prior)]
    ^{:decreases remaining}
    (loop [remaining remaining]
      (if (zero? remaining)
        nil
        (let [i (dec remaining)
              use (get prior i)]
          (if (matches? use work) use (recur i)))))))

(defn read-ledger
  "Return the uses and first witnesses, each with its source use or nil."
  [saved]
  {:pre [(map? saved)]}
  (let [stream (events saved)
        i 0]
    ^{:decreases (- (count stream) i)}
    (loop [i i prior [] seen [] witnesses []]
      (if (= i (count stream))
        {:uses prior :witnesses witnesses}
        (let [event (get stream i)
              work (:work event)]
          (if work
            (let [k (work-key work)]
              (if (includes-value? seen k)
                (recur (inc' i) prior seen witnesses)
                (recur (inc' i) prior (conj seen k)
                       (conj witnesses {:work work :source (owner prior work)}))))
            (recur (inc' i) (conj prior (:use event)) seen witnesses)))))))

(defn- results [ledger source]
  (let [witnesses (:witnesses ledger)
        i 0]
    ^{:decreases (- (count witnesses) i)}
    (loop [i i out []]
      (if (= i (count witnesses))
        out
        (let [witness (get witnesses i)]
          (recur (inc' i) (if (= source (:source witness))
                            (conj out (:work witness))
                            out)))))))

(defn- status [ledger use]
  (let [work (results ledger use)]
    {:use use :results work
     :status (cond
               (seq work) :with-results
               (accepted? use) :accepted-without-result
               :else :refused)}))

(defn uses
  "Report uses and unlinked work. An accepted use without results says nothing about whether work is open."
  [saved]
  {:pre [(map? saved)]}
  (let [ledger (read-ledger saved)
        entries (:uses ledger)
        i 0]
    ^{:decreases (- (count entries) i)}
    (loop [i i out []]
      (if (= i (count entries))
        {:uses out :unlinked (results ledger nil)}
        (recur (inc' i) (conj out (status ledger (get entries i))))))))

(defn listed
  "All counted work, unlinked first and then grouped by use."
  [report]
  {:pre [(map? report) (vector? (:uses report)) (vector? (:unlinked report))]}
  (let [entries (:uses report)
        i 0]
    ^{:decreases (- (count entries) i)}
    (loop [i i out (:unlinked report)]
      (if (= i (count entries))
        out
        (recur (inc' i) (into out (:results (get entries i))))))))

(defn for-pattern
  "Select use and status records by the exact [id hash] pair."
  [pattern saved]
  {:pre [(vector? pattern) (= 2 (count pattern)) (map? saved)]}
  (let [entries (:uses (uses saved))
        i 0]
    ^{:decreases (- (count entries) i)}
    (loop [i i out []]
      (if (= i (count entries))
        out
        (let [entry (get entries i)]
          (recur (inc' i) (if (= pattern (get-in entry [:use :pattern]))
                            (conj out entry)
                            out)))))))
