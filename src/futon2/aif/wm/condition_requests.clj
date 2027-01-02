(ns futon2.aif.wm.condition-requests
  "Ask for the quotations in LifecycleClick.QuotedCondition (b000c54228).
   The question, byte checks and reading of ticks are outside Lean. The
   answer has no judge or receipt and is not a JudgedList. Its facts are
   the words themselves, as agreed for the starting list."
  (:require [clojure.string :as str]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.seat-requests :as seats])
  (:import [java.nio.charset StandardCharsets]))

(defn- bytes-of [^String text]
  (.getBytes text StandardCharsets/UTF_8))

(defn conditions-request [mission-id benefits titles text reading seat-id]
  (cond
    (not (and (string? text) (= (:content-sha256 reading) (host/sha256 (bytes-of text)))))
    {:refusal :text-hash}
    (not (seats/written? seat-id)) {:refusal :unnamed-seat}
    :else
    (let [request (assoc (seats/row-context mission-id benefits titles reading)
                         :kind :conditions :to seat-id :text text)]
      (assoc request :prompt
             (str (seats/mission-context request)
                  "Read only. Change nothing.\n\n"
                  "List what must be so for this mission to be complete, as its own file says it. "
                  "Start from the checkboxes of its acceptance list, ticked and unticked. "
                  "A box that ends one phase or stage only is not a condition of the whole mission. "
                  "Add another passage only if it states a condition that could still fail with every box satisfied. "
                  "If the file has no such boxes, use the completion criteria it states in other words. "
                  "Quote; do not reword, join or split what the file says. "
                  "Do not list a step, a suggestion or a question. Do not list the same condition twice. "
                  "A different seat will judge the list for anything left out and anything counted twice.\n\n"
                  seats/collected
                  "Reply with exactly one fenced edn block containing one map. "
                  "Give :text-sha256, the hash of the bytes you read, as a string, and :conditions, "
                  "a vector of maps with exactly these keys:\n"
                  ":words the passage as it stands in the file, a string. "
                  "For a box, start at its list marker, such as \"-\", and include the brackets.\n"
                  ":place {:start-byte n :end-byte m}, counting UTF-8 bytes from zero, "
                  "end exclusive. Cut the bytes to check them.\n"
                  "If the file states no condition, give :conditions [] and one more key, "
                  ":none, a nonblank string giving the reason in words. Otherwise omit :none.")))))

(def ^:private box-line #"(?m)^[ \t]*(?:[-*+]|\d+[.)])[ \t]+\[([ xX])\]")

(defn- ticked? [words]
  (let [marker (re-matcher box-line words)]
    (boolean (and (.lookingAt marker) (#{"x" "X"} (.group marker 1))))))

(defn- line-before
  "What stands on the passage's first line before the passage."
  [^bytes bytes start]
  (let [line-start (loop [i start]
                     (if (or (zero? i) (= 10 (aget bytes (dec i)))) i (recur (dec i))))]
    (String. bytes (int line-start) (int (- start line-start)) StandardCharsets/UTF_8)))

(defn- excerpt [^String text]
  (subs text 0 (.offsetByCodePoints text 0 (min 200 (.codePointCount text 0 (.length text))))))

(defn- condition-at [words {:keys [start-byte end-byte]}]
  {:words words :fact words :place [start-byte end-byte] :ticked (ticked? words)})

(defn- read-condition [bytes entry]
  (if-not (map? entry)
    {:refusal :invalid-condition}
    (let [{:keys [words place]} entry
          actual (when (map? place) (seats/passage bytes place))]
      (or (when-not (= (set (keys entry)) #{:words :place})
            (seats/key-reason entry #{:words :place}))
          (when (and (map? place) (not (= (set (keys place)) #{:start-byte :end-byte})))
            (seats/key-reason place #{:start-byte :end-byte}))
          (cond
            (nil? actual) {:refusal :unreadable-place}
            (not (string? words)) {:refusal :invalid-words}
            (not= words actual) {:refusal :words-not-at-place :actual (excerpt actual)}
            :else
            ;; A box cut off its passage, or standing after other words,
            ;; would make a ticked condition read as open.
            (case (count (re-seq box-line (str (line-before bytes (:start-byte place)) words)))
              0 (condition-at words place)
              1 (if (.lookingAt (re-matcher box-line words))
                  (condition-at words place)
                  {:refusal :box-not-at-start})
              {:refusal :several-boxes}))))))

(defn- overlaps? [[start end] [other-start other-end]]
  (and (< start other-end) (< other-start end)))

(defn- read-list [bytes entries read-entry]
  (loop [index 0 accepted [] words #{}]
    (if (= index (count entries))
      {:conditions (vec (sort-by :place accepted))}
      (let [condition (read-entry bytes (entries index))
            error (cond
                    (:refusal condition) condition
                    (contains? words (:words condition)) {:refusal :repeated-words}
                    (some #(overlaps? (:place condition) (:place %)) accepted)
                    {:refusal :overlapping-places})]
        (if error
          (assoc error :index index)
          (recur (inc index) (conj accepted condition) (conj words (:words condition))))))))

(defn read-conditions
  "Check the first bad entry in reply order, using zero-based indices.
   Return valid quotations in file order. The judge decides coverage."
  [request reply]
  (let [response (seats/read-reply request reply)
        entries (get-in response [:report :conditions])
        none? (and (vector? entries) (empty? entries))
        {:keys [report exchange]} response
        checked (cond
                  (:refusal response) response
                  (not (and (map? report)
                            (if none?
                              (= (set (keys report)) #{:text-sha256 :conditions :none})
                              (= (set (keys report)) #{:text-sha256 :conditions}))))
                  (merge response (seats/key-reason report (if none? #{:text-sha256 :conditions :none}
                                                               #{:text-sha256 :conditions})))
                  (not= (:text-sha256 report) (get-in request [:reading :content-sha256]))
                  (assoc response :refusal :text-hash)
                  :else response)
        refusal (:refusal checked)
        result (cond
                 refusal checked
                 (not (vector? entries)) {:refusal :invalid-conditions}
                 (and none? (not (seats/written? (:none report)))) {:refusal :blank-none}
                 :else (read-list (bytes-of (:text request)) entries read-condition))]
    (if (:refusal result)
      (assoc result :exchange exchange)
      (merge {:kind :conditions :lister (:agent-id exchange)
              :text-hash (:text-sha256 report) :exchange exchange}
             (select-keys report [:none]) result))))

(defn- passages-text [{:keys [conditions none]}]
  (if (empty? conditions)
    (str "The lister found no conditions. In the lister's words:\n" none "\n\n")
    (str "Another seat read the file and quoted these passages as what must be so "
         "for this mission to be complete. Judge its list.\n\n"
         (apply str
                (map-indexed (fn [i {:keys [words ticked]}]
                               (str "Passage " (inc i) ", "
                                    (if ticked "marked done in the file" "not marked done")
                                    ":\n" words "\n\n"))
                             conditions))
         "The list should hold what must be so for this mission to be complete, as its own file says it, each thing once.\n"
         "Strike a passage if it repeats another one: a single check would settle both. Say which. "
         "If either could still fail when the other holds, keep both.\n"
         "Strike a passage if it is not a condition of the whole mission: a step, a suggestion, "
         "a question, the end of one phase only, or a rule about a later change that doing nothing would satisfy.\n"
         "A mark in the file is what the file says. Do not judge whether the work was done, "
         "and do not strike a passage because it is marked.\n\n")))

(defn- judgment-prompt [{:keys [listing to] :as request}]
  (str (seats/mission-context request)
       (passages-text listing)
       (if (seq (:conditions listing)) "Then read" "Read")
       " the file for anything the list leaves out: a condition that could still fail "
       "with everything kept here satisfied. Quote it. Do not name a passage that only says "
       "how to check something already listed.\n\n"
       "Read only. Change nothing except one new note of your own under "
       "/home/joe/storage/" to "/, holding your reasons.\n\n"
       seats/collected
       "Reply with exactly one fenced edn block containing one map with exactly these keys:\n"
       ":text-sha256 the hash of the mission bytes you read, a string\n"
       (if (seq (:conditions listing))
         (str ":strikes a vector, [] if none. For each strike give exactly "
              "{:number n :why :repeat :same-as m :reason \"…\"} or "
              "{:number n :why :not-a-condition :reason \"…\"}. Use the passage numbers above. "
              "For a repeat, m must be another passage you kept.\n")
         ":strikes []\n")
       ":left-out a vector, [] if none. For each omission give exactly "
       "{:words \"the passage as it stands in the file\" :place {:start-byte n :end-byte m} :reason \"…\"}. "
       "Count UTF-8 bytes from zero, end exclusive. Cut the bytes to check them. "
       "For a box, start at its list marker and include the brackets. Each reason must be a nonblank string.\n"
       ":receipt the path of your note, a nonblank string"))

(defn- listing-subject [listing]
  (select-keys listing [:text-hash :lister :conditions :none]))

(defn conditions-judge-request
  "Ask a second seat to review the lister's quotations. The question,
   strikes and omissions are outside Lean under claude-67's provisional
   ruling on item 25, 2026-12-31 21:24 UTC. Nothing is sent here."
  [mission-id benefits titles text reading listing seat-id]
  (cond
    (:refusal listing) listing
    (not (and (string? text) (= (:content-sha256 reading) (:text-hash listing)
                                (host/sha256 (bytes-of text))))) {:refusal :text-hash}
    (not (seats/written? seat-id)) {:refusal :unnamed-seat}
    (= seat-id (:lister listing)) {:refusal :same-seat}
    :else
    (let [request (assoc (seats/row-context mission-id benefits titles reading)
                         :kind :conditions-judge :to seat-id :text text
                         :listing (listing-subject listing))]
      (assoc request :prompt (judgment-prompt request)))))

(defn- listed-number? [conditions n]
  (and (integer? n) (<= 1 n (count conditions))))

(defn- strike-error [conditions {:keys [number why same-as reason] :as strike}]
  (let [repeat? (= :repeat why)]
    (cond
      (not (map? strike)) {:refusal :invalid-strike}
      (not (contains? strike :why)) {:refusal :missing-key :keys #{:why}}
      (not (#{:repeat :not-a-condition} why)) {:refusal :unknown-why}
      :else
      (or (when-not (if repeat?
                      (= (set (keys strike)) #{:number :why :reason :same-as})
                      (= (set (keys strike)) #{:number :why :reason}))
            (seats/key-reason strike (if repeat? #{:number :why :reason :same-as}
                                         #{:number :why :reason})))
          (when-not (listed-number? conditions number) {:refusal :strike-number :number number})
          (when (and repeat? (not (listed-number? conditions same-as)))
            {:refusal :strike-number :number same-as})
          (when (and repeat? (= number same-as)) {:refusal :self-repeat :number number})
          (when-not (seats/written? reason) {:refusal :blank-reason})))))

(defn- read-strikes [conditions strikes]
  (if-not (vector? strikes)
    {:refusal :invalid-strikes}
    (let [numbers (set (map :number strikes))]
      (loop [remaining strikes seen #{} struck []]
        (if (seq remaining)
          (let [strike (first remaining)
                {:keys [number same-as]} strike
                error (or (strike-error conditions strike)
                          (when (seen number) {:refusal :repeated-strike :number number})
                          (when (numbers same-as) {:refusal :struck-target :number same-as}))]
            (if error
              (assoc error :index (count struck))
              (let [entry (assoc (dissoc strike :number) :condition (conditions (dec number)))]
                (recur (next remaining) (conj seen number)
                       (conj struck (cond-> entry
                                      same-as (assoc :same-as (:words (conditions (dec same-as))))))))))
          {:struck struck
           :kept (into [] (keep-indexed (fn [i condition] (when-not (seen (inc i)) condition)))
                       conditions)})))))

(defn- read-omission [listed bytes entry]
  (if-not (map? entry)
    {:refusal :invalid-condition}
    (let [condition (read-condition bytes (dissoc entry :reason))]
      (cond
        (:refusal condition) condition
        (not (contains? entry :reason)) {:refusal :missing-key :keys #{:reason}}
        (not (seats/written? (:reason entry))) {:refusal :blank-reason}
        (contains? listed (:place condition)) {:refusal :already-listed}
        :else (assoc condition :reason (:reason entry))))))

(defn- read-omissions [text conditions entries]
  (if-not (vector? entries)
    {:refusal :invalid-left-out}
    (read-list (bytes-of text) entries (partial read-omission (set (map :place conditions))))))

(defn read-conditions-judgment
  "Build LifecycleClick.JudgedList at b000c54228 only when nothing was
   left out. JudgedList.issue decides sufficiency. The question, strikes
   and omissions follow claude-67's provisional item 25 ruling of
   2026-12-31 21:24 UTC, outside Lean. Keep the job exchange on every reply."
  [{:keys [listing text] :as request} reply]
  (let [response (seats/read-reply request reply)
        report (:report response)
        exchange (:exchange response)
        checked (cond
                  (:refusal response) response
                  (not (and (map? report)
                            (= (set (keys report)) #{:text-sha256 :strikes :left-out :receipt})))
                  (merge response (seats/key-reason report #{:text-sha256 :strikes :left-out :receipt}))
                  (not= (:text-sha256 report) (get-in request [:reading :content-sha256]))
                  (assoc response :refusal :text-hash)
                  :else response)
        refusal (:refusal checked)
        {:keys [receipt strikes left-out]} report
        {:keys [conditions lister text-hash]} listing
        judge (:agent-id exchange)
        result (cond
                 refusal checked
                 (not (seats/written? receipt)) {:refusal :blank-receipt}
                 :else
                 (let [{:keys [kept struck] :as review} (read-strikes conditions strikes)
                       omissions (when-not (:refusal review) (read-omissions text conditions left-out))]
                   (cond
                     (:refusal review) review
                     (:refusal omissions) omissions
                     (seq (:conditions omissions))
                     {:kind :left-out :left-out (:conditions omissions) :struck struck
                      :judge judge :receipt receipt}
                     :else
                     {:kind :judged-list :struck struck
                      :list {:text-hash text-hash :lister lister :judge judge
                             :receipt receipt :conditions kept}})))]
    (assoc result :exchange exchange)))

(defn- return-text [{:keys [conditions none]} {:keys [struck left-out]}]
  (str "A different seat judged your list. Here is the list as you gave it:\n"
       (if (seq conditions)
         (apply str (map-indexed (fn [i condition] (str "Passage " (inc i) ":\n" (:words condition) "\n"))
                                 conditions))
         (str "You gave an empty list. Your reason:\n" none "\n"))
       "\nWhat the judge struck and why:\n"
       (if (seq struck)
         (apply str
                (for [{:keys [condition why same-as reason]} struck]
                  (str (:words condition) "\n"
                       (case why
                         :repeat (str "Repeats:\n" same-as "\n")
                         :not-a-condition "Not a condition of the whole mission.\n")
                       "The judge's reason:\n" reason "\n")))
         "Nothing.\n")
       "\nWhat the judge says is left out:\n"
       (apply str (for [{:keys [words reason]} left-out]
                    (str words "\nThe judge's reason:\n" reason "\n")))
       "\nGive the whole list again, not only the changes. Follow the file where you disagree with the judge.\n\n"))

(defn conditions-again-request
  "Return a named omission to the original lister under claude-67's
   provisional item 25 ruling, 2026-12-31 21:24 UTC. This question is
   outside Lean. The answer still goes through read-conditions."
  [request listing judgment]
  (let [sent (get-in listing [:exchange :request])
        judged (get-in judgment [:exchange :request])
        context (seats/mission-context request)
        hash (get-in request [:reading :content-sha256])]
    (cond
      (not (and (= :left-out (:kind judgment)) (seq (:left-out judgment)))) {:refusal :not-left-out}
      (not= (:to request) (:lister listing) (get-in judged [:listing :lister]))
      {:refusal :wrong-lister}
      (not (and (string? (:text request)) (string? (:text judged))
                (= hash (:text-hash listing) (get-in judged [:reading :content-sha256])
                   (get-in judged [:listing :text-hash]) (host/sha256 (bytes-of (:text request)))
                   (host/sha256 (bytes-of (:text judged))))))
      {:refusal :text-hash}
      (not= (:listing judged) (listing-subject listing)) {:refusal :wrong-listing}
      ;; A later round has its own prompt. Compare the sent mission and
      ;; seat, then insert just this judgment into the first question.
      (or (not= (dissoc sent :text :prompt) (dissoc request :text :prompt))
          (not= (:mission-id request) (:mission-id judged))
          (not (str/starts-with? (:prompt request) context))) {:refusal :wrong-request}
      :else
      (assoc request :prompt (str context (return-text listing judgment)
                                  (subs (:prompt request) (count context)))))))
