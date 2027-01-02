(ns futon2.aif.wm.skim-requests
  "Pure seat requests for WholeClickSkim.request (f80f00d402) and
   LifecycleClick.SkimReply (27417f110c). WholeClick.skimRefusal and
   skimChecked decide what to save, including refused readings."
  (:require [clojure.string :as str]
            [futon2.aif.wm.click-ending :as ending]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.seat-requests :as seats])
  (:import [java.nio.charset StandardCharsets]))

(def question
  "is there an open, useful part of this mission that can be started now without a person?")

(defn- bytes-of [^String text]
  (.getBytes text StandardCharsets/UTF_8))

;; WholeClick.workFailure also counts a return and a length ending, so the
;; mission's latest failure can be one of those. Name what the save holds.
(defn- failure-text [[index [tag data :as entry]]]
  (str "Entry " index ". "
       (case tag
         (:not-done :fill) (seats/work-failure-text entry)
         :returned (str "A click ended without an attempt. The operator was told:\n"
                        (ending/return-text data))
         :length-reached (str "A click reached its planned length of "
                              (ending/counted data "move") " without a result.")
         (str "The save holds no reason for this failure (" (pr-str tag) ")."))
       "\n"))

(defn- row-failure-text [[id citation]]
  (str "Row " id ". " (failure-text citation)))

(defn- context [mission-id reading failure rows]
  (str "Mission " mission-id "\n"
       "Read " (get-in reading [:source :path]) "\n"
       "SHA-256 of the bytes: " (:content-sha256 reading) "\n"
       question "\n"
       (when failure (str "Latest work failure:\n" (failure-text failure)))
       (when (seq rows)
         (str "Active row failures:\n" (str/join (mapv row-failure-text rows))))))

(defn skim-request
  "Use nil for saved-row-ids before work begins. Otherwise supply all row
   ids from the save, including those without an active failure. The shorter
   arity is for a first reading or for a save containing only the cited rows."
  ([mission-id text reading reader failure rows]
   {:pre [(string? mission-id) (map? reading) (vector? rows)]}
   (skim-request mission-id text reading reader failure rows
                 (when (seq rows) (mapv first rows))))
  ([mission-id text reading reader failure rows saved-row-ids]
   {:pre [(string? mission-id) (map? reading) (vector? rows)
          (or (nil? saved-row-ids) (vector? saved-row-ids))]}
   (cond
     (not (and (string? text) (= (:content-sha256 reading) (host/sha256 (bytes-of text)))))
     {:refusal :text-hash}
     (not (seats/written? reader)) {:refusal :unnamed-seat}
     :else
     (let [ids (or saved-row-ids ["initial"])
           shared (context mission-id reading failure rows)]
       {:kind :skim :to reader :mission-id mission-id :text text :reading reading
        :failure failure :rows rows :row-ids ids :context shared
        :prompt
        (str shared
             "Read only. Change nothing. Skim the title, the status, what is owed and what is open. "
             "Do not study the whole file.\n"
             "Rows you may name: " (str/join ", " ids) ".\n"
             "If you say yes, name the row the passage belongs to. "
             "If that row failed before, say against the reason above why the part can be started now.\n"
             "Cite a nonempty passage for every answer, including no and cannot tell. "
             "Give its UTF-8 byte offsets from zero, end exclusive, and quote the exact bytes as text.\n"
             "Reply with one fenced edn block containing exactly this map:\n"
             "{:text-hash \"hash of the bytes you read\" :answer :yes|:no|:cannot-tell "
             ":place {:start-byte n :end-byte m} :quote \"the passage\" "
             ":row \"row id\" or nil :words \"your explanation\"}")}))))

(defn- place-error [place]
  (if (map? place)
    (or (when-not (= (set (keys place)) #{:start-byte :end-byte})
          (seats/key-reason place #{:start-byte :end-byte}))
        (when-not (and (integer? (:start-byte place)) (integer? (:end-byte place))
                       (<= 0 (:start-byte place)) (<= 0 (:end-byte place)))
          {:refusal :invalid-place}))
    {:refusal :invalid-place}))

(defn- quote-error [request report]
  (let [bytes (bytes-of (:text request))
        place (:place report)]
    ;; A reader with another hash read other bytes, so the quotation cannot be
    ;; compared with these: WholeClick.skimRefusal saves it as wrongHash. An
    ;; empty or outside span is skimRefusal's too.
    (when (and (= (:text-hash report) (:content-sha256 (:reading request)))
               (< (:start-byte place) (:end-byte place))
               (<= (:end-byte place) (alength bytes))
               (not= (:quote report) (seats/passage bytes place)))
      {:refusal :quote-not-at-place})))

(defn- row-known? [ids id]
  (or (nil? id) (contains? (set ids) id)))

(defn- reader-error [request report]
  (let [place (:place report)]
    (or (when-not (and (map? report)
                       (= (set (keys report)) #{:text-hash :answer :place :quote :row :words}))
          (seats/key-reason report #{:text-hash :answer :place :quote :row :words}))
        (cond
          (not (contains? #{:yes :no :cannot-tell} (:answer report))) {:refusal :unknown-answer}
          (not (and (string? (:text-hash report)) (string? (:words report))
                    (string? (:quote report)))) {:refusal :invalid-reply}
          (not (row-known? (:row-ids request) (:row report))) {:refusal :unknown-row}
          :else (or (place-error place) (quote-error request report))))))

(defn read-skim [request job]
  {:pre [(map? request) (map? job)]}
  (let [response (seats/read-reply request job)]
    (if (:refusal response)
      response
      (merge response (reader-error request (:report response))))))

(defn- answer-text [report]
  (str "Reader's answer:\n"
       ":text-hash " (:text-hash report) "\n"
       ":answer " (:answer report) "\n"
       ":place " (:start-byte (:place report)) " to " (:end-byte (:place report)) "\n"
       ":quote " (:quote report) "\n"
       ":row " (or (:row report) "nil") "\n"
       ":words " (:words report) "\n"))

(defn skim-judge-request [request answer judge]
  {:pre [(map? request) (map? answer)]}
  (cond
    (:refusal answer) answer
    (not (seats/written? judge)) {:refusal :unnamed-seat}
    (= judge (:agent-id (:exchange answer))) {:refusal :not-independent}
    :else
    {:kind :skim-judgment :to judge :reading (:reading request) :answer answer
     :prompt (str (:context request) (answer-text (:report answer))
                  "Does the cited passage support this answer? "
                  "After a failure, do the words answer the saved reason?\n"
                  "Reply with one fenced edn block containing exactly this map:\n"
                  "{:text-hash \"hash of the bytes you read\" "
                  ":verdict :supported|:not-supported :words \"your explanation\" "
                  ":receipt \"path of your note\"}")}))

(defn- judgment-error [report]
  (or (when-not (and (map? report) (= (set (keys report)) #{:text-hash :verdict :words :receipt}))
        (seats/key-reason report #{:text-hash :verdict :words :receipt}))
      (cond
        (not (contains? #{:supported :not-supported} (:verdict report))) {:refusal :unknown-verdict}
        (not (and (string? (:text-hash report)) (string? (:words report))
                  (string? (:receipt report)))) {:refusal :invalid-judgment}
        :else nil)))

(defn read-skim-judgment [request job]
  {:pre [(map? request) (map? job)]}
  (let [response (seats/read-reply request job)]
    (if (:refusal response)
      response
      (merge response (judgment-error (:report response))))))

;; The frame chooses cannot-tell for a disagreement (ruling 35(a)).
;; This is the frame's choice of a Lean reply, not a statement of the Lean.
(defn skim-reply [answer judgment]
  {:pre [(map? answer) (map? judgment)]}
  (cond
    (:refusal answer) answer
    (:refusal judgment) judgment
    :else
    (let [report (:report answer)
          review (:report judgment)
          disagreed (= :not-supported (:verdict review))
          expected (:content-sha256 (:reading (:request (:exchange answer))))]
      {:text-hash (if (= expected (:text-hash report)) (:text-hash review) (:text-hash report))
       :answer (if disagreed :cannot-tell (:answer report))
       :passage (:place report)
       :reader (:agent-id (:exchange answer))
       :judge (:agent-id (:exchange judgment))
       :receipt (:receipt review)
       :row (:row report)
       :words (:words report)
       :disagreed (when disagreed {:answer (:answer report) :judge-words (:words review)})})))
