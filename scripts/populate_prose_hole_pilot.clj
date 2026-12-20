(require '[cheshire.core :as json]
         '[clojure.edn :as edn]
         '[clojure.java.io :as io]
         '[futon2.aif.prose-hole-admission :as admission])

(def index-dir "/home/joe/storage/ppq-queues/prose-to-hole/index")
(def index-summary (json/parse-string (slurp (str index-dir "/index.json")) true))
(def index-digest (:sha256 index-summary))
(def census-path
  "data/wm-runs/selection-record-2026-12-20-wm-click-2f4500e3-b16c-4f5f-8acf-7d9a9f8a9fa8.edn")
(def ledger-path "data/wm-prose-hole-admissions/ledger.jsonl")
(def event-path "data/wm-prose-hole-admissions/pilot-events.jsonl")
(def receipt-path "data/wm-prose-hole-admissions/pilot-receipt-2026-12-20.edn")

(defn sha256-file [path]
  (with-open [in (io/input-stream path)]
    (let [md (java.security.MessageDigest/getInstance "SHA-256")
          buf (byte-array 65536)]
      (loop []
        (let [n (.read in buf)]
          (when (pos? n) (.update md buf 0 n) (recur))))
      (format "%064x" (BigInteger. 1 (.digest md))))))

(when-not (= index-digest (sha256-file (str index-dir "/index.jsonl")))
  (throw (ex-info "Index summary does not pin index.jsonl" {:kind :index-digest-mismatch})))

(def rows
  (->> (line-seq (io/reader (str index-dir "/index.jsonl")))
       (mapv #(json/parse-string % true))))
(def census (edn/read-string (slurp census-path)))
(def ranked (get-in census [:outer/selection :outer-field/admitted]))
(def rank-by-subject
  (into {} (map-indexed (fn [i id] [(str "mission:" id) (inc i)]) ranked)))
(def nominable?
  (fn [row]
    (and (= "advanceable" (:actionability row))
         (= "proposal-valid" (:verdict row))
         (:source_current row) (not (:superseded row))
         (empty? (:defaulted row))
         (seq (:next_operation row)) (seq (:completion_predicate row)))))
(def first-by-subject
  (->> rows (filter nominable?)
       (sort-by (juxt #(get rank-by-subject (:subject_id %) Long/MAX_VALUE)
                      :residual_key))
       (reduce (fn [m row] (if (contains? m (:subject_id row)) m
                               (assoc m (:subject_id row) row))) {})))
(def ranked-rows
  (->> first-by-subject vals
       (filter #(contains? rank-by-subject (:subject_id %)))
       (sort-by #(get rank-by-subject (:subject_id %)))))
(def selected
  ;; Seven highest-ranked nominable missions plus rank 20 as a lower control.
  (let [top (vec (take 7 ranked-rows))
        control (first (filter #(>= (get rank-by-subject (:subject_id %)) 20)
                               ranked-rows))]
    (conj top control)))

(when-not (and (= 8 (count selected))
               (>= (get rank-by-subject (:subject_id (last selected))) 20))
  (throw (ex-info "Pilot population or lower-ranked control is unavailable"
                  {:kind :pilot-census-insufficient})))

(def options {:ledger-path ledger-path :event-path event-path
              :author "wm-prose-hole-pilot-populator" :reviewer "codex-23"
              :checker-revision "futon3c/940fd845a+prose-to-hole-index"
              :index-digest index-digest :observed-at "2026-12-20T06:10:00Z"})

(def admissions
  (mapv
   (fn [row]
     (let [proposal (admission/read-proposal (:record row))
           residual (first (filter #(= (:residual_key %) (:residual_key row))
                                   (get-in proposal [:entry :residuals])))
           decision (admission/residual-decision proposal residual)]
       (when-not (and residual (= :admissible (:verdict decision))
                      (= (:receipt_digest row) (:receipt_digest proposal)))
         (throw (ex-info "Indexed residual failed independent admission review"
                         {:kind :pilot-review-failed :row row :decision decision})))
       (let [record (admission/admission-record proposal residual decision options)
             result (admission/append-admission! ledger-path record)]
         {:subject-id (:subject_id row)
          :census-rank (get rank-by-subject (:subject_id row))
          :control? (= row (last selected))
          :proposal-receipt (:receipt_digest row)
          :residual-key (:residual_key row)
          :admission-id (:admission-id record)
          :append-status (:status result)})))
   selected))

(def replay (admission/read-admission-ledger ledger-path))
(when-not (and (= :read (:status replay))
               (every? #(contains? (:decisions-by-subject replay) (:subject-id %)) admissions))
  (throw (ex-info "Pilot ledger did not replay" {:kind :pilot-replay-failed :replay replay})))

(def receipt
  {:schema :wm/prose-hole-admission-pilot-receipt-v1
   :index {:path (str index-dir "/index.jsonl") :sha256 index-digest}
   :census {:path census-path :sha256 (sha256-file census-path)
            :click-id (:click/id census)}
   :selection-rule {:top-ranked 7 :lower-ranked-control-min-rank 20}
   :author (:author options) :reviewer (:reviewer options)
   :admissions admissions
   :replay {:status (:status replay) :records (:records replay)
            :admitted-subjects (count (:decisions-by-subject replay))}})
(spit receipt-path (str (pr-str receipt) "\n"))
(prn receipt)
