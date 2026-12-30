(ns futon2.aif.wm.benefit-observations
  "SelectionBenefitObservations. Records are a supplied slice since the
   saved belief. The pure decoder and live join take records as data."
  (:require [cheshire.core :as json]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-record :as record])
  (:import [java.io BufferedReader StringReader]
           [java.nio.charset StandardCharsets]
           [java.nio.file Files]
           [java.time Instant]))

(def states
  "SelectionBenefitObservations.State, keyed by the JSON state name."
  {"started" :started "backlog" :backlog "not-in-run" :not-in-run "completed" :completed})

(defn unread-count
  "SelectionBenefitObservations.unreadCount for a supplied collection of other records."
  [other]
  (count other))

(defn event
  "SelectionBenefitObservations.Record and Event. A record carries :mission,
   :about, :at and :state. The event drops the list of benefits."
  [{:keys [mission at state]}]
  [mission at state])

(defn table
  "SelectionBenefitObservations.table, a set of events for one benefit."
  [records benefit]
  (into #{} (comp (filter (fn [r] (some #(= benefit %) (:about r)))) (map event)) records))

(defn ids
  "SelectionBenefitObservations.ids."
  [events]
  (set (map first events)))

(defn peak
  "SelectionBenefitObservations.peak. The supremum of an empty set of times is zero."
  [events mission]
  (reduce max 0 (for [[m at _] events :when (= m mission)] at)))

(defn bad
  "SelectionBenefitObservations.bad. Distinct states at any shared time
   conflict, even if a later record supersedes that time."
  [events]
  (let [by-time (group-by #(subvec % 0 2) events)]
    (set (for [[key entries] by-time :when (< 1 (count entries))] key))))

(defn check
  "SelectionBenefitObservations.check and Refusal. The first conflicting
   mission in Lean string order wins, then its first conflicting time."
  [events]
  (let [conflicts (bad events)]
    (if-let [mission (first (menu/sort-ids (map first conflicts)))]
      {:refusal [:conflict mission (apply min (for [[m at] conflicts :when (= mission m)] at))]}
      {:table events})))

(defn latest
  "SelectionBenefitObservations.latest checks just the named mission's events."
  [records benefit mission]
  (let [events (set (filter #(= mission (first %)) (table records benefit)))
        result (check events)]
    (if (:refusal result)
      result
      (let [at (peak events mission)]
        {:latest (some (fn [[_ t state]] (when (= at t) [t state])) events)}))))

(defn active
  "SelectionBenefitObservations.active on a checked table."
  [events]
  (set (for [mission (ids events)
             :when (contains? events [mission (peak events mission) :started])]
         mission)))

(defn sources
  "SelectionBenefitObservations.sources. Check the entire benefit table
   before selecting the latest starts."
  [records benefit]
  (let [result (check (table records benefit))]
    (if (:refusal result)
      result
      {:sources (vec (menu/sort-ids (active (:table result))))})))

(defn decode
  "SelectionBenefitObservations.decode, atMostOne and onlyTrue."
  [records benefit]
  (let [result (sources records benefit)]
    (if (:refusal result)
      result
      {:observations (mapv (constantly true) (:sources result))})))

(defn pending-reading
  "R1ThreeAxesWitness.pendingReading. Reliability is 3/4 for a pending
   report in the pending state and for its negation in every other state."
  [[availability _ _] report]
  (if (= report (= availability :pending)) 3/4 1/4))

(defn- observation-list
  "Pass the decoder's refusal intact to a single-link reading."
  [records benefit]
  (let [result (decode records benefit)]
    (or (:observations result) result)))

(defn read-with
  "SelectionBenefitObservations.readWith. SelectionMissionReading.readAt
   consults the supplied observations only for a single link."
  [records store promised kind]
  (choice/read-at {:store store :promised promised :kernel pending-reading
                   :observations (partial observation-list records)}
                  kind))

(defn inputs-with-records
  "SelectionBenefitObservations.readWith for the supplied state slice."
  [inputs records]
  (assoc inputs :kernel pending-reading :observations (partial observation-list records)))

(defn live-run
  "SelectionBenefitObservations.Example.chosen through SelectionLiveInputs.liveRun.
   Provisional join, confirmed 2026-12-30, with no Lean record yet. Input takes a total observation function.
   A conflict on a picked single link is a reading refusal and hence a
   missing score. :reading-refusals names the scored mission, its benefit,
   and the reporting mission and time in conflict, by row index.
   Other conflicts are reported without refusing the run.
   The supplied unread count and contributing missions stay outside Explanation."
  [inputs records unread]
  (let [result (record/live-run (inputs-with-records inputs records))
        field-ids (->> (get-in result [:record :account])
                       (filter #(= :candidate (:status %)))
                       (mapv #(get-in % [:row :id])))
        benefits (distinct (mapcat :about records))
        decoded (into {} (map (fn [b] [b (sources records b)]) benefits))
        conflicts (into {} (keep (fn [[b result]] (when-let [cause (:refusal result)]
                                                    [b cause]))) decoded)
        contributors (into {} (keep (fn [[b result]] (when-let [ids (:sources result)]
                                                       [b ids]))) decoded)
        refusals (into {} (for [{:keys [index pick link]} (get-in result [:record :rows])
                                :when (and (vector? link) (= :single (first link)))
                                :let [benefit (second link)
                                      cause (conflicts benefit)]
                                :when cause]
                            [index {:mission (nth field-ids (dec pick)) :benefit benefit
                                    :conflict cause}]))]
    (assoc result :outside-lean-record {:sources contributors :unread-count unread}
           :conflicts conflicts :reading-refusals refusals)))

(defn check-run
  "SelectionLiveInputs.checked with the same observation slice.
   The twelve-field checker receives only the P4 record."
  [inputs records explanation]
  (record/check (inputs-with-records inputs records) explanation))

;; File boundary. The decoder above has no file or store effects.

(defn- parse-object [line]
  (try
    (let [objects (json/parsed-seq (StringReader. line))]
      (when (and (map? (first objects)) (nil? (next objects)))
        (first objects)))
    (catch java.io.IOException _ nil)))

(defn- unprefix [prefix value]
  (when (and (string? value) (str/starts-with? value prefix))
    (let [id (subs value (count prefix))]
      (when-not (str/blank? id) id))))

(defn- epoch-millis [at]
  (cond
    (and (integer? at) (<= 0 at Long/MAX_VALUE)) at
    (string? at)
    (try
      (let [instant (Instant/parse at)
            millis (.toEpochMilli instant)]
        (when (and (not (neg? millis)) (= instant (Instant/ofEpochMilli millis)))
          millis))
      (catch java.time.format.DateTimeParseException _ nil)
      (catch ArithmeticException _ nil))))

(defn- parse-line [line number]
  (let [obj (parse-object line)
        mission (unprefix "item:" (get-in obj ["sentence" "subject"]))
        name (unprefix "state:" (get-in obj ["sentence" "object"]))
        about (get-in obj ["roles" "about"])
        benefits (when (vector? about) (mapv #(unprefix "benefit:" %) about))
        time (epoch-millis (get obj "at"))
        state (states name)]
    (cond
      (nil? obj) {:refusal [:invalid-json number]}
      (not= "item enters state" (get obj "type")) {:refusal [:invalid-field number :type]}
      (nil? mission) {:refusal [:invalid-field number :subject]}
      (nil? name) {:refusal [:invalid-field number :object]}
      (nil? state) {:refusal [:unknown-state number name]}
      (or (nil? benefits) (some nil? benefits)) {:refusal [:invalid-field number :about]}
      (nil? time) {:refusal [:invalid-field number :at]}
      :else {:mission mission :about benefits :at time :state state})))

(defn read-records
  "Read one JSON object per line. The digest and count describe the
   same bytes used for parsing. Refuse the first bad line by number."
  [path]
  (let [bytes (Files/readAllBytes (.toPath (io/file path)))
        lines (with-open [r (BufferedReader. (StringReader. (String. bytes StandardCharsets/UTF_8)))]
                (vec (line-seq r)))
        summary {:sha256 (host/sha256 bytes) :line-count (count lines)}]
    (loop [remaining (seq lines) records []]
      (if-let [line (first remaining)]
        (let [parsed (parse-line line (inc (count records)))]
          (if (:refusal parsed)
            (merge summary parsed)
            (recur (next remaining) (conj records parsed))))
        (assoc summary :records records)))))

(defn count-unread-lines
  "Count the companion file's lines without interpreting its contents."
  [path]
  (with-open [r (io/reader path :encoding "UTF-8")]
    (unread-count (line-seq r))))
