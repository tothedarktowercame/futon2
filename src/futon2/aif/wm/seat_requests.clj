(ns futon2.aif.wm.seat-requests
  "Pure requests and replies for LifecycleClick.Verdict.typing. The click
   has one fact at Lean 78df9e091f. IF, HOWEVER and BECAUSE cannot cite
   different passages there until the finite-fact unit is verified.
   The seat supplies the judgments. LifecycleFirstFit checks the verdict
   and decides eligibility."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [futon2.aif.wm.pattern-catalogue :as catalogue])
  (:import [java.io PushbackReader StringReader]
           [java.nio ByteBuffer]
           [java.nio.charset CharacterCodingException StandardCharsets]))

(defn- context [{:keys [mission-id reading row-id typing]}]
  (str "Mission " mission-id "\n"
       "Read " (get-in reading [:source :path]) "\n"
       "SHA-256 of the bytes: " (:content-sha256 reading) "\n"
       "Hole " row-id ": " (name (:kind typing))
       (when-let [statement (:statement typing)] (str " — " statement)) "\n"))

(defn fit-request
  "Keep the text and catalogue for the verdict, outside the prompt."
  [mission-id text reading row catalogue refused-ids seat-id]
  (let [request {:kind :fit :to seat-id :mission-id mission-id :text text
                 :reading reading :row-id (get-in row [:hole :id])
                 :typing (get-in row [:hole :typing])
                 :catalogue catalogue :refused-ids refused-ids}]
    (assoc request :prompt
           (str (context request)
                "Pattern library: " catalogue/default-library-root "\n"
                "Already refused for this question: "
                (if (seq refused-ids) (str/join ", " (sort refused-ids)) "none") "\n"
                "Read only. Change nothing except your own note.\n"
                "Choose one pattern for this hole. State what its THEN would build here.\n"
                "Reply with exactly one fenced edn block containing one map. "
                "Give :text-sha256 (hash of the bytes you read), :pattern-id (library ID), "
                ":square, :cite and :statement (the proposed THEN, a string).\n"
                "In :square give :if, :however, :because and :then as sets of facts. "
                "This click has one fact. Use the same EDN value for it throughout. For every input fact in "
                "IF, HOWEVER or BECAUSE, give one :cite map entry keyed by that fact, "
                "with :start-byte and :end-byte in the mission's UTF-8 bytes "
                "(zero-based, end exclusive). Cite only inputs, once per fact.\n"
                "If none fits, report only :text-sha256 and :none-fits, "
                "a string explaining the tension."))))

(defn- read-one [text]
  (let [eof (Object.)
        opts {:eof eof}]
    (with-open [reader (PushbackReader. (StringReader. text))]
      (let [value (edn/read opts reader)]
        (when (and (map? value) (identical? eof (edn/read opts reader)))
          {:report value})))))

(defn- block [text]
  (let [starts (re-matcher #"(?m)^[ \t]*(\x60{3,}|~{3,})[ \t]*edn[ \t]*\r?$" text)]
    (if-not (.find starts)
      {:refusal :no-block}
      (let [fence (.group starts 1)
            offset (.end starts)]
        (if (.find starts)
          {:refusal :multiple-blocks}
          (let [close (re-pattern (str "(?m)^[ \t]*" fence "[ \t]*\r?$"))
                end (re-matcher close text)]
            (try
              (or (when (.find end offset)
                    (read-one (subs text offset (.start end))))
                  {:refusal :unreadable})
              (catch Exception _ {:refusal :unreadable}))))))))

(defn- field-error [report required]
  (or (some (fn [key] (when-not (contains? required key)
                        {:refusal :unknown-key :key key}))
            (keys report))
      (some (fn [key] (when-not (contains? report key)
                        {:refusal :missing-key :key key}))
            required)))

(defn- read-reply [request {:keys [job-id agent-id state result]}]
  (let [exchange {:request request :reply result :job-id job-id :agent-id agent-id}
        response (cond
                   (not (#{"done" :done} state)) {:refusal :job-not-done}
                   (not= agent-id (:to request)) {:refusal :wrong-seat}
                   (nil? job-id) {:refusal :missing-key :key :job-id}
                   (not (string? result)) {:refusal :unreadable}
                   :else (block result))]
    (assoc response :exchange exchange)))

(defn- checked-report [request response required]
  (let [report (:report response)]
    (if (:refusal response)
      response
      (merge response
             (or (field-error report required)
                 (when (not= (:text-sha256 report) (get-in request [:reading :content-sha256]))
                   {:refusal :text-hash}))))))

(defn- pattern-for [request id]
  (some #(when (= id (:id %)) %) (get-in request [:catalogue :patterns])))

(defn read-fit
  "Keep the complete exchange. A report of no fit is a distinct outcome."
  [request reply]
  (let [response (read-reply request reply)
        none? (contains? (:report response) :none-fits)
        required (if none? #{:text-sha256 :none-fits}
                     #{:text-sha256 :pattern-id :square :cite :statement})
        {:keys [report refusal] :as checked} (checked-report request response required)]
    (cond
      refusal checked
      none? (if (and (string? (:none-fits report)) (not (str/blank? (:none-fits report))))
              (assoc checked :kind :none-fits :none-fits (:none-fits report))
              (assoc checked :refusal :unreadable))
      (not (map? (:cite report))) (assoc checked :refusal :unreadable)
      :else
      (if-let [pattern (pattern-for request (:pattern-id report))]
        (assoc checked :kind :fit :pattern [(:id pattern) (:hash pattern)])
        (assoc checked :refusal :unknown-pattern)))))

(defn- passage [^bytes bytes {:keys [start-byte end-byte]}]
  (let [unreadable "span does not name readable text"]
    (if (and (integer? start-byte) (integer? end-byte)
             (<= 0 start-byte) (< start-byte end-byte) (<= end-byte (alength bytes)))
      (try
        (str (.decode (.newDecoder StandardCharsets/UTF_8)
                      (ByteBuffer/wrap bytes start-byte (- end-byte start-byte))))
        (catch CharacterCodingException _ unreadable))
      unreadable)))

(defn- citations [^String text cite]
  (let [bytes (.getBytes text StandardCharsets/UTF_8)]
    (str/join "\n" (for [[fact span] cite]
                     (str (pr-str fact) " " (pr-str span) ": " (passage bytes span))))))

(defn judge-request
  "Ask a different seat to judge the fit and the proposed statement."
  [request fit seat-id]
  (cond
    (= seat-id (get-in fit [:exchange :agent-id])) {:refusal :same-seat}
    (not= :fit (:kind fit)) {:refusal :no-fit}
    (not= request (get-in fit [:exchange :request])) {:refusal :wrong-request}
    :else
    (let [{:keys [pattern-id square cite statement]} (:report fit)
          pattern (pattern-for request pattern-id)]
      (if-not pattern
        {:refusal :unknown-pattern}
        (assoc (select-keys request [:mission-id :reading :row-id :typing])
               :kind :judge :to seat-id :pattern (:pattern fit) :proposal (:report fit)
               :prompt
               (str (context request)
                    "Read only. Change nothing except your own note. "
                    "Write your reasons there and give its path as :receipt.\n"
                    "Pattern " pattern-id "\n"
                    "IF: " (:if pattern) "\nHOWEVER: " (:however pattern)
                    "\nBECAUSE: " (:because pattern) "\nTHEN: " (:then pattern)
                    "\nFitted sets: " (pr-str square)
                    "\nCited passages (UTF-8 byte offsets, end exclusive):\n"
                    (citations (:text request) cite)
                    "\nProposed statement: " statement "\n"
                    "Answer both questions whatever your first answer is. Does the pattern fit? "
                    "Is the statement adequate for this hole?\n"
                    "For :joint, give three booleans. :tension — do IF and HOWEVER conflict here? "
                    ":ground — does BECAUSE explain that tension? "
                    ":result — does THEN follow here from those three parts?\n"
                    "Reply with exactly one fenced edn block containing one map. "
                    "Give :text-sha256 (hash of the bytes you read), "
                    ":verdict (:fits, :does-not or :could-not-say), :joint "
                    "(a map with :tension, :ground and :result), "
                    ":adequacy (:adequate or :inadequate) and :receipt (your note path)."))))))

(defn read-judgment
  "Require both answers and all three joint judgments, even for a non-fit."
  [request reply]
  (let [response (read-reply request reply)
        checked (checked-report request response #{:text-sha256 :verdict :joint :adequacy :receipt})
        joint (get-in checked [:report :joint])]
    (cond
      (:refusal checked) checked
      (not (map? joint)) (assoc checked :refusal :unreadable)
      :else (if-let [error (field-error joint #{:tension :ground :result})]
              (merge checked error)
              (assoc checked :kind :judgment)))))

(defn typing-verdict
  "Combine the accepted read-fit and read-judgment results. Preserve both
   exchanges beside the verdict, where the citations and fit remain visible."
  [fit judgment]
  (let [f (:exchange fit)
        j (:exchange judgment)
        request (:request f)
        report (:report judgment)
        record {:fit f :judge j}]
    (cond
      (:refusal fit) fit
      (:refusal judgment) judgment
      (not= :fit (:kind fit)) {:refusal :no-fit}
      (not= :judgment (:kind judgment)) {:refusal :no-judgment}
      (= (:agent-id f) (:agent-id j)) {:refusal :same-seat}
      (not= (:report fit) (get-in j [:request :proposal])) {:refusal :wrong-request}
      (not= (:pattern fit) (get-in j [:request :pattern])) {:refusal :wrong-request}
      (not= (:reading request) (get-in j [:request :reading])) {:refusal :wrong-request}
      (not= (:row-id request) (get-in j [:request :row-id])) {:refusal :wrong-request}
      :else
      {:record record
       :verdict [:typing {:text (:text request)
                          :fit (merge (select-keys (:report fit) [:square :cite :statement])
                                      (select-keys report [:verdict :joint])
                                      {:pattern (:pattern fit) :reading (:reading request)
                                       :row-id (:row-id request)
                                       :fitter (:agent-id f) :judge (:agent-id j)})
                          :verdict (:adequacy report) :receipt (:receipt report)}]})))
