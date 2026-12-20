(require '[cheshire.core :as json]
         '[clojure.edn :as edn]
         '[clojure.java.io :as io]
         '[clojure.string :as str])

(def queue-root "/home/joe/storage/ppq-queues/admission-review/items")
(def pilot-path "data/wm-prose-hole-admissions/pilot-receipt-2026-12-20.edn")
(def admission-path "data/wm-prose-hole-admissions/ledger.jsonl")
(def review-ledger "data/wm-prose-hole-admissions/review-ledger.jsonl")
(def receipt-path "data/wm-prose-hole-admissions/pilot-independent-review-receipt.edn")

(defn sha256 [x]
  (let [md (java.security.MessageDigest/getInstance "SHA-256")]
    (.update md (.getBytes (str x) "UTF-8"))
    (format "%064x" (BigInteger. 1 (.digest md)))))

(defn sha256-file [file]
  (with-open [in (io/input-stream file)]
    (let [md (java.security.MessageDigest/getInstance "SHA-256")
          buf (byte-array 65536)]
      (loop []
        (let [n (.read in buf)]
          (when (pos? n) (.update md buf 0 n) (recur))))
      (format "%064x" (BigInteger. 1 (.digest md))))))

(defn read-json-lines [path]
  (->> (line-seq (io/reader path)) (remove str/blank?)
       (mapv #(json/parse-string % true))))

(def pilot (edn/read-string (slurp pilot-path)))
(def admissions (read-json-lines admission-path))
(def pilot-admissions
  (let [listed (:admissions pilot)
        landscape (first (filter #(= "mission:M-landscape-positioning"
                                     (:subject-id %)) admissions))]
    (when-not landscape
      (throw (ex-info "Landscape pilot admission missing" {})))
    (conj (vec listed)
          (select-keys landscape [:subject-id :proposal-receipt :residual-key
                                  :admission-id]))))

(def queue-items
  (for [dir (.listFiles (io/file queue-root))
        :let [residuals (io/file dir "residuals.jsonl")
              review (io/file dir "review.jsonl")
              reviewer (io/file dir "reviewer.json")]
        :when (and (.isFile residuals) (.isFile review) (.isFile reviewer))]
    {:dir dir :residuals (read-json-lines residuals)
     :reviews (read-json-lines review)
     :reviewer (json/parse-string (slurp reviewer) true)}))

(defn review-for [{:keys [proposal-receipt residual-key subject-id admission-id]}]
  (let [item (first (filter
                     (fn [{:keys [residuals]}]
                       (some #(and (= proposal-receipt (:receipt_digest %))
                                   (= residual-key (:residual_key %))) residuals))
                     queue-items))
        review (first (filter #(and (= proposal-receipt (:receipt_digest %))
                                    (= residual-key (:residual_key %)))
                              (:reviews item)))
        reviewer (:reviewer item)]
    (when-not (and item review reviewer
                   (= (:review_sha256 reviewer)
                      (sha256-file (io/file (:dir item) "review.jsonl")))
                   (= "admit" (:disposition review))
                   (every? true? (vals (:checks review))))
      (throw (ex-info "Pilot admission did not pass independent review"
                      {:subject subject-id :review review})))
    (let [body {:schema "wm/prose-hole-admission-review/1"
                :admission-id admission-id
                :proposal-receipt proposal-receipt
                :residual-key residual-key
                :subject-id subject-id
                :disposition (:disposition review)
                :reason (:reason review)
                :checks (:checks review)
                :reviewer reviewer
                :authority-correction
                {:declared-author "wm-prose-hole-pilot-populator"
                 :effective-author "codex-23"
                 :reason "the populator was code authored and invoked by codex-23"}}]
      (assoc body :review-id (sha256 (json/generate-string body))))))

(def records (mapv review-for pilot-admissions))
(def prior (if (.isFile (io/file review-ledger)) (read-json-lines review-ledger) []))
(doseq [record records]
  (let [same (filter #(= (:admission-id record) (:admission-id %)) prior)]
    (when (and (seq same) (not= record (first same)))
      (throw (ex-info "Conflicting review for immutable admission"
                      {:admission-id (:admission-id record)})))))
(let [prior-ids (set (map :admission-id prior))
      new (remove #(contains? prior-ids (:admission-id %)) records)]
  (when (seq new)
    (io/make-parents review-ledger)
    (with-open [w (io/writer review-ledger :append true)]
      (doseq [record new]
        (.write w (str (json/generate-string record) "\n"))))))

(def replay (read-json-lines review-ledger))
(when-not (every? (set (map :admission-id replay)) (map :admission-id records))
  (throw (ex-info "Independent-review ledger replay incomplete" {})))
(def receipt
  {:schema :wm/prose-hole-pilot-independent-review-receipt-v1
   :pilot-receipt pilot-path
   :historical-admissions-rewritten? false
   :effective-author "codex-23"
   :review-count (count records)
   :admission-ids (mapv :admission-id records)
   :review-ids (mapv :review-id records)
   :all-admitted? (every? #(= "admit" (:disposition %)) records)})
(spit receipt-path (str (pr-str receipt) "\n"))
(prn receipt)
