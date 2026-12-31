(ns futon2.aif.wm.condition-requests
  "Ask for the quotations in LifecycleClick.QuotedCondition (b000c54228).
   The question, byte checks and reading of ticks are outside Lean. The
   answer has no judge or receipt and is not a JudgedList. Its facts are
   the words themselves, as agreed for the starting list."
  (:require [futon2.aif.wm.host-reads :as host]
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
      (or (seats/field-error entry #{:words :place})
          (when (map? place) (seats/field-error place #{:start-byte :end-byte}))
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

(defn- read-list [bytes entries]
  (loop [index 0 accepted [] words #{}]
    (if (= index (count entries))
      {:conditions (vec (sort-by :place accepted))}
      (let [condition (read-condition bytes (entries index))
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
        required (cond-> #{:text-sha256 :conditions} none? (conj :none))
        {:keys [report refusal exchange] :as checked} (seats/checked-report request response required)
        result (cond
                 refusal checked
                 (not (vector? entries)) {:refusal :invalid-conditions}
                 (and none? (not (seats/written? (:none report)))) {:refusal :blank-none}
                 :else (read-list (bytes-of (:text request)) entries))]
    (if (:refusal result)
      (assoc result :exchange exchange)
      (merge {:kind :conditions :lister (:agent-id exchange)
              :text-hash (:text-sha256 report) :exchange exchange}
             (select-keys report [:none]) result))))
