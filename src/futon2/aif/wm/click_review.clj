(ns futon2.aif.wm.click-review
  "BriefingAnswer.write and read (20dd32b07b). A review belongs to one
   click's chosen enactment. It does not answer a returned mission."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.wm.click-entry :as entry])
  (:import [java.io PushbackReader StringReader]
           [java.nio.charset StandardCharsets]
           [java.nio.file Files]))

(defn old-work? [decision]
  {:pre [(or (nil? decision) (map? decision))]}
  (and (= :work (:kind decision)) (not (contains? decision :patterns))))

(defn- candidate [decision]
  (let [id (get-in decision [:row :id])]
    (when (and (= :work (:kind decision)) (not (old-work? decision))
               (string? id) (not= "" id))
      id)))

(defn- click-name? [id]
  (and (string? id) (not= id "") (not= id ".") (not= id "..")
       (not (str/includes? id "/")) (not (str/includes? id "\\"))
       (not (str/includes? id "\u0000"))))

(defn- answer-fields? [value]
  (and (or (= :accepted (:verdict value)) (= :rejected (:verdict value)))
       (string? (:words value))))

(defn- answer? [answer]
  (and (map? answer) (= 2 (count answer)) (answer-fields? answer)))

(defn- checked-review [click mission value]
  (cond
    (not (and (map? value) (= 4 (count value)) (answer-fields? value)))
    {:refusal :invalid-review}
    (not= click (:click value)) {:refusal :wrong-click}
    (not= mission (:candidate value)) {:refusal :wrong-candidate}
    :else value))

(defn- read-map [file]
  (let [path (.toPath file)]
    (cond
      (Files/isSymbolicLink path) {:refusal :unreadable-review}
      (not (.exists file)) nil
      (not (.isFile file)) {:refusal :unreadable-review}
      :else
      (let [text (Files/readString path StandardCharsets/UTF_8)
            opts {:eof ::end}]
        (with-open [r (PushbackReader. (StringReader. text))]
          (let [value (edn/read opts r)]
            (if (and (map? value) (= ::end (edn/read opts r)))
              value
              {:refusal :unreadable-review})))))))

(defn- read-decision [dir]
  (try
    (when (and (.isDirectory dir) (not (Files/isSymbolicLink (.toPath dir))))
      (read-map (io/file dir "decision.edn")))
    (catch Exception _ nil)))

(defn read-review
  "Read one click directory. Nil means there is no answer. The briefing
   passes the decision it has just read so both views use the same record."
  ([directory]
   {:pre [(some? directory)]}
   (let [dir (io/file (str directory))]
     (read-review dir (read-decision dir))))
  ([directory decision]
   {:pre [(some? directory) (or (nil? decision) (map? decision))]}
   (let [dir (io/file (str directory))
         click (.getName dir)
         mission (candidate decision)]
     (if-not mission
       {:refusal :unknown-click :click click}
       (try
         (let [value (read-map (io/file dir "review.edn"))]
           (cond
             (nil? value) nil
             (= {:refusal :unreadable-review} value) value
             :else (checked-review click mission value)))
         (catch Exception _ {:refusal :unreadable-review}))))))

(defn- publish! [dir decision answer]
  (let [value (assoc answer :click (.getName dir) :candidate (candidate decision))
        file (io/file dir "review.edn")]
    (try
      (let [text (binding [*print-level* nil *print-length* nil *print-meta* false
                           *print-dup* false *print-readably* true *print-namespace-maps* false]
                   (pr-str value))]
        (entry/replace-text! file text)
        (if (= value (read-review dir decision))
          {:status :written :review value}
          {:refusal :review-read-back}))
      (catch Exception _ {:refusal :review-write}))))

(defn write!
  "Record the operator's own answer. The root is the directory containing
   the click directories directly (the run's clicks directory). This function
   cannot identify its caller. An agent answering on the operator's behalf
   does not give an EnactmentHabit.OperatorAnswer. Nil changes nothing."
  [root click answer]
  {:pre [(or (nil? answer) (some? root))]}
  (if (nil? answer)
    {:status :unchanged}
    (let [dir (when (click-name? click) (io/file (str root) click))
          decision (when dir (read-decision dir))]
      (cond
        (not (candidate decision)) {:refusal :unknown-click :click click}
        (not (answer? answer)) {:refusal :invalid-answer}
        :else (publish! dir decision answer)))))
