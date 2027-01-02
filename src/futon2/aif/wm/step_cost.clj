(ns futon2.aif.wm.step-cost
  "Pure accounting for seat exchanges. Agency supplies cumulative usage.
   The caller decodes timestamps to exact, comparable integers."
  (:require [clojure.string :as str]))

(defn cost-level [tokens low medium]
  (when (some? tokens)
    (cond
      (<= tokens low) :low
      (<= tokens medium) :medium
      :else :high)))

(defn- natural? [n]
  (and (integer? n) (<= 0 n) (<= n 9223372036854775807)))

(defn- uncached [usage]
  (-' (:input_tokens usage) (:cached_input_tokens usage)))

(defn- total [usage]
  (when (and (natural? (:input_tokens usage))
             (natural? (:cached_input_tokens usage))
             (natural? (:output_tokens usage))
             (<= (:cached_input_tokens usage) (:input_tokens usage)))
    (+' (uncached usage) (:output_tokens usage))))

(defn- decreased? [now then]
  (or (< (:input_tokens now) (:input_tokens then))
      (< (:cached_input_tokens now) (:cached_input_tokens then))
      (< (:output_tokens now) (:output_tokens then))
      (< (uncached now) (uncached then))))

(defn- difference [job previous]
  (let [now (:usage job)
        then (:usage previous)
        current (total now)
        prior (total then)
        evidence {:job-id (:job-id job) :previous-job-id (:job-id previous)
                  :usage now :previous-usage then :total current :previous-total prior}]
    (cond
      (nil? then) (assoc evidence :unknown :earlier-no-usage)
      (not= "codex" (:source then)) (assoc evidence :unknown :earlier-source)
      (or (nil? current) (nil? prior)) (assoc evidence :unknown :invalid-usage)
      (or (< current prior) (decreased? now then)) (assoc evidence :unknown :total-decreased)
      :else (assoc evidence :tokens (-' current prior)))))

(defn- before? [a b]
  (and (some? a) (some? b) (< a b)))

(defn- same-session? [job other]
  (and (not= (:job-id job) (:job-id other))
       (if (str/blank? (:session-id other))
         (= (:agent-id job) (:agent-id other))
         (= (:session-id job) (:session-id other)))))

(defn- overlaps? [job previous other]
  (let [start (:start job) at (:start other)]
    (and (some? at) (not (before? (:finish job) at))
         (or (not (before? at start)) (not (before? (:finish previous) at))
             (some? (:finish other)))
         (not (before? (:finish other) start)))))

(defn- intervenes? [job previous other]
  (and (not= (:job-id previous) (:job-id other))
       (or (before? (:start other) (:start job))
           (and (nil? (:start other)) (not (before? (:finish job) (:created other)))))
       (not (before? (:finish other) (:finish previous)))))

(defn- finish-time [job]
  (:finish job))

(defn token-cost
  "Use the immediately preceding job, including jobs with no usage and
   jobs on the same seat without a session. A nil window failed to read."
  [job jobs]
  (let [{:keys [job-id session-id usage start finish]} job
        others (filterv (fn [other] (same-session? job other)) jobs)
        earlier (filterv (fn [other] (before? (:finish other) start)) others)
        previous (last (sort-by finish-time earlier))
        missing {:job-id job-id}]
    (cond
      (nil? usage) (assoc missing :unknown :no-usage)
      (or (not (string? session-id)) (str/blank? session-id)) (assoc missing :unknown :no-session)
      (not= "codex" (:source usage)) (assoc missing :unknown :unsupported-source)
      (nil? jobs) (assoc missing :unknown :list-unread)
      (or (nil? start) (nil? finish) (before? finish start)) (assoc missing :unknown :missing-times)
      (some (fn [other] (overlaps? job previous other)) others) (assoc missing :unknown :overlap)
      (nil? previous) (assoc missing :unknown :no-earlier-job)
      (some (fn [other] (intervenes? job previous other)) others) (assoc missing :unknown :intervening-job)
      :else (difference job previous))))

(defn single-cost [role cost]
  (let [tokens (:tokens cost)]
    (if (some? tokens)
      {role tokens :instrument 0 :tokens tokens}
      {:unknown #{role} :instrument 0})))

(defn step-cost [author judge]
  (let [a (:tokens author) j (:tokens judge)]
    (cond
      (nil? a) (if (nil? j) {:instrument 0 :unknown #{:author :judge}}
                   {:instrument 0 :judge j :unknown #{:author}})
      (nil? j) {:instrument 0 :author a :unknown #{:judge}}
      :else {:instrument 0 :author a :judge j :tokens (+' a j)})))

(defn fit-step-cost
  "Preserve the exchange record's zero-based positions for missing judges."
  [author judges]
  (let [i 0]
    ^{:decreases (-' (count judges) i)}
    (loop [i i total 0 missing #{}]
      (if (= i (count judges))
        (if (empty? missing)
          (step-cost author {:tokens total})
          (let [a (:tokens author)]
            (if (nil? a)
              {:instrument 0 :unknown (conj missing :author)}
              {:instrument 0 :author a :unknown missing})))
        (let [tokens (:tokens (get judges i))]
          (if (nil? tokens)
            (recur (inc' i) total (conj missing [:judge i]))
            (recur (inc' i) (+' total tokens) missing)))))))

(defn first-split-cost [record]
  (let [draft (get-in record [:draft :cost :tokens])
        judge (get-in record [:judge :cost :tokens])]
    (if (contains? record :judge)
      (cond
        (nil? draft) (if (nil? judge) {:instrument 0 :unknown #{:draft :judge}}
                         {:instrument 0 :judge judge :unknown #{:draft}})
        (nil? judge) {:instrument 0 :draft draft :unknown #{:judge}}
        :else {:instrument 0 :draft draft :judge judge :tokens (+' draft judge)})
      (if (contains? record :draft)
        (single-cost :draft (:cost (:draft record)))
        {:instrument 0 :tokens 0}))))

(defn- add-round-cost [summary round number role]
  (let [cost (:cost (get round role))
        key [number role]]
    (cond
      (some? (:tokens cost)) (assoc summary :known (assoc (:known summary) key (:tokens cost)))
      (some? (:unknown cost)) (assoc summary :unknown (assoc (:unknown summary) key (:unknown cost)))
      :else summary)))

(defn conditions-cost
  "Conditions keep the existing one-based round and role keys in the record."
  [rounds]
  (let [i 0]
    ^{:decreases (-' (count rounds) i)}
    (loop [i i summary {:known {} :unknown {}}]
      (if (= i (count rounds))
        (if (seq (:unknown summary)) summary
            {:tokens (reduce +' 0 (vals (:known summary)))})
        (let [round (get rounds i)
              number (inc' i)
              listed (add-round-cost summary round number :lister)]
          (recur number (add-round-cost listed round number :judge)))))))
