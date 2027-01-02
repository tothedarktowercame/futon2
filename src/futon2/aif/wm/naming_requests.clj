(ns futon2.aif.wm.naming-requests
  "Pure questions and reply readers for LifecycleClick.NamingProposal and
   WholeClickNaming.asked at d05413fffe. The turn decides whether a
   judgment is accepted. These functions only prepare the proposal and record."
  (:require [clojure.set :as set]
            [clojure.string :as str]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.saved-name :as saved-name]
            [futon2.aif.wm.seat-requests :as seats])
  (:import [java.nio.charset StandardCharsets]))

(defn- utf8 [^String text]
  (.getBytes text StandardCharsets/UTF_8))

(defn- written?
  "Lean Char.isWhitespace uses space, tab, carriage return and newline."
  [text]
  {:pre []}
  (if (string? text)
    (let [index 0]
      ^{:decreases (-' (count text) index)}
      (loop [index index]
        (cond
          (= index (count text)) false
          (contains? #{\space \tab \return \newline} (get text index)) (recur (inc' index))
          :else true)))
    false))

(defn- benefit-line [pair]
  (let [code (get pair 0)
        title (get pair 1)]
    (str code " — " (if (written? title) title "title unavailable"))))

(defn- mission-text [mission-id reading]
  (str "Mission " mission-id "\n"
       "Read " (get-in reading [:source :path]) "\n"
       "SHA-256 of the bytes: " (:content-sha256 reading) "\n\n"))

(defn- proposer-prompt [mission-id reading benefits barred]
  (str (mission-text mission-id reading)
       "Read the mission and say what benefit its own text states. Change nothing.\n"
       (if (seq benefits)
         (str "Listed benefits:\n" (str/join "\n" (mapv benefit-line benefits)) "\n\n")
         "There are no listed benefits.\n\n")
       (when (seq barred)
         (str "These names were judged not stated on this text. Do not give them again:\n"
              (str/join "\n" (mapv pr-str barred)) "\n\n"))
       "If the text states one of the listed benefits, give its code. "
       "Otherwise, if the text says in its own words what this mission is for, give those words. "
       "If it says neither, say so. That is as good an answer. "
       "Do not work out a benefit the text does not state.\n\n"
       "For a benefit, cite a nonempty passage from the mission, with UTF-8 byte offsets from zero "
       "(end excluded), and copy its words exactly. Reply with one fenced edn block containing one map:\n"
       "{:text-sha256 \"hash of the bytes you read\" :benefit \"code or words\" "
       ":place {:start-byte n :end-byte m} :words \"the passage\" :receipt \"path of your note\"}\n"
       "If the text states no benefit, reply with this map instead:\n"
       "{:text-sha256 \"hash of the bytes you read\" :none \"reason in your words\" "
       ":receipt \"path of your note\"}"))

(defn naming-request
  "Build a question for an unnamed row. Benefits are ordered [code title]
   pairs. Carry barred names from WholeClickNaming.refusedOn unchanged."
  [row text reading benefits saved seat]
  {:pre [(map? row) (map? reading) (vector? benefits) (or (nil? saved) (map? saved))]}
  (let [hash (:content-sha256 reading)
        id (:id row)]
    (cond
      (not= :none (:kind row)) {:refusal :named-row}
      (not (and (string? text) (= hash (host/sha256 (utf8 text))))) {:refusal :text-hash}
      (not (written? seat)) {:refusal :unnamed-seat}
      :else
      (let [barred (if saved (saved-name/refused-on saved hash) [])]
        (if (map? barred)
          barred
          {:kind :naming :to seat :mission-id id :text text :reading reading
           :benefits benefits :barred barred :prompt (proposer-prompt id reading benefits barred)})))))

(defn- key-details [report required]
  (let [present (set (keys report))
        unknown (set/difference present required)]
    (if (empty? unknown)
      {:reason :missing-key :keys (set/difference required present)}
      {:reason :unknown-key :keys unknown})))

(defn- first-listed [benefits benefit]
  (let [index 0]
    ^{:decreases (-' (count benefits) index)}
    (loop [index index]
      (when (< index (count benefits))
        (let [pair (get benefits index)]
          (if (= benefit (get pair 0)) pair (recur (inc' index))))))))

(defn- expected-hash? [request report]
  (= (get-in request [:reading :content-sha256]) (:text-sha256 report)))

(defn- blank-field [field]
  {:reason :blank-field :field field})

(defn- proposed-benefit [request report]
  (let [span (:place report)
        benefit (:benefit report)
        words (:words report)
        listed (first-listed (:benefits request) benefit)]
    (cond
      (not (written? benefit)) (blank-field :benefit)
      (not (written? words)) (blank-field :words)
      (not (and (map? span) (= (set (keys span)) #{:start-byte :end-byte})))
      {:reason :invalid-place}
      :else
      (let [quote (seats/passage (utf8 (:text request)) span)]
        (cond
          (nil? quote) {:reason :invalid-place}
          (not= words quote) {:reason :quote-not-at-place}
          (not (or (some? listed) (str/includes? quote benefit))) {:reason :unquoted-benefit}
          :else {:kind (if (contains? (set (:barred request)) benefit) :repeat-name :benefit)
                 :listed? (some? listed) :listing listed})))))

(defn- proposer-reply [request report]
  (let [none? (contains? report :none)]
    (cond
      (and none? (not (and (map? report) (= (set (keys report)) #{:text-sha256 :none :receipt}))))
      (key-details report #{:text-sha256 :none :receipt})

      (and (not none?)
           (not (and (map? report) (= (set (keys report)) #{:text-sha256 :benefit :place :words :receipt}))))
      (key-details report #{:text-sha256 :benefit :place :words :receipt})

      (not (expected-hash? request report)) {:reason :text-hash}
      (not (written? (:receipt report))) (blank-field :receipt)
      (not none?) (proposed-benefit request report)
      (not (written? (:none report))) (blank-field :none)
      :else {:kind :none-stated})))

(defn- envelope
  "A failed job or an absent answer is not an unusable reply (ruling 39).
   The exchange identifies the actual job; :seat identifies the seat asked."
  [request job]
  (let [transport (:refusal job)]
    (if transport
      (let [exchange (or (:exchange job) (select-keys job [:job-id :agent-id]))]
        {:refusal transport :seat (:to request) :exchange (assoc exchange :request request)})
      (let [{:keys [refusal report exchange]} (seats/read-reply request job)
            result {:report report :exchange exchange}]
        (cond
          (nil? job) (assoc (assoc result :refusal :no-reply) :seat (:to request))

          (contains? #{:job-not-done :wrong-seat :missing-key} refusal)
          (assoc (assoc result :refusal refusal) :seat (:to request))

          (nil? (:result job)) (assoc (assoc result :refusal :no-reply) :seat (:to request))
          refusal (assoc result :reason refusal)
          :else result)))))

(defn read-naming
  "Read the proposing job. Keep its exchange even when it cannot supply a proposal."
  [request job]
  {:pre [(map? request) (or (nil? job) (map? job))]}
  (let [reply (envelope request job)]
    (if (or (:refusal reply) (:reason reply))
      reply
      (merge reply (proposer-reply request (:report reply))))))

(defn- judge-prompt [request answer]
  (let [report (:report answer)]
    (str (mission-text (:mission-id request) (:reading request))
         "The proposer named "
         (if (:listed? answer)
           (str "this listed benefit: " (benefit-line (:listing answer)))
           (str "these words, not one of the listed benefits: " (pr-str (:benefit report))))
         ".\nThe cited passage, bytes " (get-in report [:place :start-byte])
         " to " (get-in report [:place :end-byte]) " (end excluded):\n"
         (:words report) "\n\n"
         "Does this mission's text state that this is what the mission is for?\n"
         "Read only. Change nothing. Reply with one fenced edn block containing one map:\n"
         "{:text-sha256 \"hash of the bytes you read\" :verdict :stated|:not-stated "
         ":words \"why\" :receipt \"path of your note\"}")))

(defn naming-judge-request
  "Only a usable, unbarred name goes to an independent judge."
  [request answer judge]
  {:pre [(map? request) (map? answer)]}
  (cond
    (:refusal answer) (select-keys answer [:refusal :seat])
    (:reason answer) (select-keys answer [:reason :keys :field])
    (not= :benefit (:kind answer)) {:refusal (:kind answer)}
    (not= request (get-in answer [:exchange :request])) {:refusal :wrong-request}
    (not (written? judge)) {:refusal :unnamed-seat}
    (= judge (get-in answer [:exchange :agent-id])) {:refusal :not-independent}
    :else {:kind :naming-judgment :to judge :reading (:reading request)
           :answer answer :prompt (judge-prompt request answer)}))

(defn- judge-reply [request report]
  (cond
    (not (and (map? report) (= (set (keys report)) #{:text-sha256 :verdict :words :receipt})))
    (key-details report #{:text-sha256 :verdict :words :receipt})

    (not (expected-hash? request report)) {:reason :text-hash}
    (not (contains? #{:stated :not-stated} (:verdict report))) {:reason :unknown-verdict}
    (not (written? (:words report))) (blank-field :words)
    (not (written? (:receipt report))) (blank-field :receipt)
    :else nil))

(defn read-naming-judgment
  "Read the judging job. Both verdicts go to the turn."
  [request job]
  {:pre [(map? request) (or (nil? job) (map? job))]}
  (let [reply (envelope request job)]
    (if (or (:refusal reply) (:reason reply))
      reply
      (merge reply (judge-reply request (:report reply))))))

(defn- naming-record [answer judgment]
  {:proposer (:exchange answer) :judge (:exchange judgment)
   :proposer-words (get-in answer [:report :words])
   :judge-words (get-in judgment [:report :words])
   :none (get-in answer [:report :none]) :listed? (:listed? answer)})

(defn- unusable [reply record]
  (merge {:proposal nil :record record} (select-keys reply [:reason :keys :field])))

(defn naming-proposal
  "Join the proposing reply with the judge's reply, or nil when no judging
   question was built. A transport refusal has no :proposal key."
  [answer judgment]
  {:pre [(map? answer) (or (nil? judgment) (map? judgment))]}
  (let [report (:report answer)
        review (:report judgment)
        reading (get-in answer [:exchange :request :reading])
        proposer (get-in answer [:exchange :agent-id])
        record (naming-record answer judgment)
        finding {:reading reading :proposer proposer :receipt (:receipt report)}]
    (cond
      (:refusal answer) (assoc (select-keys answer [:refusal :seat]) :record record)
      (:reason answer) (unusable answer record)
      (= :none-stated (:kind answer)) {:proposal [:none-stated finding] :record record}
      (= :repeat-name (:kind answer))
      {:proposal [:repeat-name (assoc (assoc finding :benefit (:benefit report)) :span (:place report))]
       :record record}
      (:refusal judgment) (assoc (select-keys judgment [:refusal :seat]) :record record)
      (nil? judgment) {:refusal :no-judgment :seat nil :record record}
      (not= answer (get-in judgment [:exchange :request :answer]))
      (unusable {:reason :wrong-request} record)
      (:reason judgment) (unusable judgment record)
      :else
      {:proposal [:propose {:benefit (:benefit report) :passage {:reading reading :span (:place report)}
                            :proposer proposer :judge (get-in judgment [:exchange :agent-id])
                            :receipt (:receipt review) :verdict (:verdict review)}]
       :record record})))
