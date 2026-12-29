(ns futon2.aif.wm.plan-squares
  "Read one plan catalogue from a pinned P1 table and its UTF-8 bytes."
  (:require [clojure.set :as set]
            [clojure.string :as str]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.wm.lifecycle-hole-fit-lines :as fit]
            [futon2.aif.wm.lifecycle-hole-lines :as lines]
            [futon2.aif.wm.plan-preference :as preference])
  (:import [java.nio.charset StandardCharsets]
           [java.util Arrays]))

(defn- fact [^bytes bytes [start end]]
  {:sha256 (identity/sha256 (Arrays/copyOfRange bytes (int start) (int end)))
   :length (- end start)})

(defn- project-square
  "FixedSupport.Fixed: an omitted input must be held, and the THEN must
  remain in V. Check the original citations before projecting the needs."
  [line facts held resolve yield settings]
  (let [citations (fit/citations line)
        missing (some (fn [{:keys [span]}]
                        (let [input (resolve span)]
                          (when-not (or (contains? facts input) (contains? held input))
                            span)))
                      citations)
        owner (:hole-id line)]
    (cond
      (not (contains? facts yield))
      {:status :refused :reason :yield-outside-V :line (:line line) :owner owner}
      missing
      {:status :refused :reason :held-outside-V-missing :line (:line line) :span missing}
      :else
      {:needs (into #{} (keep #(facts (resolve (:span %)))) citations)
       :yields #{(facts yield)} :spoiled-by #{} :in-effect (:in-effect settings)
       :owner owner})))

(defn- classify [table bytes fits raw-lines facts held resolve settings]
  (let [rows (into {} (map (juxt :id identity)) (:holes table))]
    (mapv (fn [line]
            (let [status (fit/fit-status table bytes fits line)
                  number (:line line)]
              (if (= :fit (:status status))
                (let [raw (get raw-lines (dec number))
                      id (identity/sha256 (.getBytes ^String raw StandardCharsets/UTF_8))
                      yield (fit/statement-span bytes (rows (:hole-id line)))
                      square (project-square line facts held resolve yield settings)]
                  (if (= :refused (:status square))
                    square
                    {:line number :id id :square square}))
                {:line number :status (:reason status)})))
          fits)))

(defn- catalogue-result [pin facts held entries]
  (let [accepted (filterv :square entries)
        order (mapv :id accepted)
        positions (zipmap order (range))
        ;; K52 takes keys in iteration order, including beyond array-map size.
        ordered (sorted-map-by #(compare [(positions %1) %1] [(positions %2) %2]))
        squares (into ordered (map (juxt :id :square)) accepted)
        rejected (filterv :status entries)
        domain (set (vals facts))
        owners (update-vals squares :owner)]
    (if (not= (count order) (count squares))
      (let [counts (frequencies order)]
        {:status :refused :reason :duplicate-fit-id :pin pin
         :lines (mapv :line (filter #(> (counts (:id %)) 1) accepted))})
      (do
        (assert (= (count entries) (+ (count squares) (count rejected))))
        (assert (every? #(set/subset? (:yields %) domain) (vals squares)))
        {:status :ok :pin (assoc pin :owners owners) :facts domain
         :sigma0 (into #{} (keep facts) held)
         :squares squares :order order :owners owners
         :not-squares rejected}))))

(defn catalogue
  "Project the complete K23 Fit list under K25's current context. Fact
  identity is SHA-256 and UTF-8 byte length of the Statement payload.
  Square identity is SHA-256 of the physical Fit line without its newline.
  Supply the current commit on the P1 table as :commit when known. A Fit
  line's historical pin is independent of this reading. No git access.

  SituatedFixedBuildHabit.ownPair and SituatedFixedScores.normalizedComparison
  require fixed omitted inputs, retained wants and matched trial settings.
  Scores on this catalogue belong to the reduced model."
  [table ^bytes bytes fits settings]
  (let [wanted (preference/wanted-set table bytes)
        sha (identity/sha256 bytes)
        reading (:reading table)
        pin {:commit (:commit table) :path (:path reading) :sha256 sha :reading reading}]
    (cond
      (= :refused (:status wanted)) wanted
      (= :refused (:status fits)) fits
      (not= sha (get-in table [:reading :content-sha256]))
      {:status :refused :reason :pin-mismatch}
      :else
      (let [text (String. bytes StandardCharsets/UTF_8)
            parsed (lines/read-lines table text)]
        (cond
          (= :refused (:status parsed)) parsed
          (not= (filterv #(= :fit (:kind %)) parsed) fits)
          {:status :refused :reason :fit-list-mismatch}
          :else
          (let [facts (into {} (map #(vector % (fact bytes %))) wanted)
                resolve (memoize #(fit/resolve-span bytes %))
                held (:holds (fit/context-of (:holes table) bytes fits resolve))
                entries (classify table bytes fits (str/split-lines text)
                                  facts held resolve settings)
                refusals (filterv #(= :refused (:status %)) entries)]
            (assert (= (mapv :line fits) (mapv :line entries)))
            (assert (every? #(not= (contains? % :square) (contains? % :status)) entries))
            (if (seq refusals)
              (assoc (first refusals) :refusals refusals :pin pin)
              (catalogue-result pin facts held entries))))))))
