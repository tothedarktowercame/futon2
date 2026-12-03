(ns futon2.aif.concern-graph
  "Pure checking and concern-record projection for one reader concern graph.

  This namespace reads no files and is not called by the click path. Callers
  supply already parsed JSON values, pinned mission text, and (for comparison)
  an already built concern record."
  (:require [clojure.string :as str]))

(defn- normalise-space [s]
  (str/trim (str/replace (str s) #"\s+" " ")))

(defn- quoted-at-lines?
  [lines cite quote]
  (and (vector? cite)
       (= 2 (count cite))
       (every? integer? cite)
       (let [[first-line last-line] cite]
         (and (<= 1 first-line last-line (count lines))
              (seq (normalise-space quote))
              (str/includes?
               (normalise-space (str/join "\n" (subvec lines (dec first-line) last-line)))
               (normalise-space quote))))))

(defn- checklist-row?
  [lines object]
  (when-let [[_ row] (re-matches #"row:(\d+)" (str object))]
    (let [n (parse-long row)]
      (and (<= 1 n (count lines))
           (boolean (re-find #"^[-*]\s+\[[ xX]\]\s+\S" (nth lines (dec n))))))))

(defn- admitted-mints
  [pack-token-ids mint-link-types lines mints]
  (into {}
        (keep (fn [mint]
                (let [links (filterv #(and (contains? mint-link-types (:type %))
                                           (contains? pack-token-ids (:to %)))
                                     (:links mint))]
                  (when (and (seq (:id mint))
                             (seq (:name mint))
                             (quoted-at-lines? lines (:cite mint) (:quote mint))
                             (seq links))
                    [(:id mint) {:name (:name mint) :links links}]))))
        mints))

(defn check
  "Check one mission GRAPH against PACK and its pinned MISSION-TEXT.

  Returns statements in source order under :kept. Rejected statements retain
  their original value under :statement and carry one keyword :why. Limits are
  structural and therefore count declared statements in source order, even if
  an earlier statement is otherwise malformed. Kept mint statements also carry
  private projection metadata used by `statement-part`."
  [pack mission-text graph]
  (let [lines (vec (str/split-lines (str mission-text)))
        token-ids (into #{} (map :id) (:tokens pack))
        types (set (:statement-types pack))
        limits (:statement-limits pack)
        link-types (set (:mint-link-types pack))
        mints (admitted-mints token-ids link-types lines (:mints graph))]
    (dissoc
     (reduce
      (fn [{:keys [counts] :as result} statement]
       (let [type (:type statement)
             declared? (contains? types type)
             seen (if declared? (inc (get counts type 0)) 0)
             limit (or (get limits type) (get limits (keyword type)) 0)
             over-limit? (and declared? (> seen limit))
             object (:object statement)
             why (cond
                   (not declared?) :type-undeclared
                   over-limit? :over-limit
                   (= "wants" type)
                   (cond
                     (not (checklist-row? lines object)) :not-a-checklist-row
                     (not (quoted-at-lines? lines (:cite statement) (:quote statement)))
                     :quote-not-at-lines)
                   (not (or (contains? token-ids object) (contains? mints object)))
                   :object-unknown
                   (not (quoted-at-lines? lines (:cite statement) (:quote statement)))
                   :quote-not-at-lines)]
         (cond-> (if why
                   (update result :dropped conj {:statement statement :why why})
                   (update result :kept conj
                           (cond-> statement
                             (contains? mints object)
                             (assoc ::mint (get mints object)))))
           declared? (assoc-in [:counts type] seen))))
      {:kept [] :dropped [] :counts {}}
      (:statements graph))
     :counts)))

(defn- projected-statement
  [statement]
  (cond-> {:token (:object statement)
           :cite (:cite statement)
           :quote (:quote statement)}
    (::mint statement) (merge (::mint statement))))

(defn statement-part
  "Project a checked reader graph into the :wm/concern-statement-v1 slot."
  [{:keys [reader pack-sha256 mission-sha256 checked]}]
  (let [by-type (group-by :type (:kept checked))
        serves (first (get by-type "serves"))]
    {:schema :wm/concern-statement-v1
     :reader reader
     :pack-sha256 pack-sha256
     :mission-sha256 mission-sha256
     :serves (if serves
               (projected-statement serves)
               {:status :absent :reason :no-serves-statement})
     :also-serves (mapv projected-statement (get by-type "also-serves" []))
     :lacks (mapv projected-statement (get by-type "lacks" []))
     :dropped (count (:dropped checked))}))

(defn- sealed-statements
  [sealed-graph type]
  (let [graph (if (:statements sealed-graph)
                sealed-graph
                (first (vals (:graphs sealed-graph))))]
    (filter #(= type (:type %)) (:statements graph))))

(defn- row-number
  [object]
  (some->> (re-matches #"row:(\d+)" (str object)) second parse-long))

(defn agrees-with-seal?
  "Compare serves (the seal's card among the record's primary or secondary
  cards) and open checklist rows with SEALED-GRAPH.

  Lacks is returned side by side for inspection but never affects :agrees?."
  [record sealed-graph]
  (let [record-serves (get-in record [:statement :serves :token])
        record-also (into #{} (keep :token) (get-in record [:statement :also-serves]))
        record-cards (cond-> record-also record-serves (conj record-serves))
        sealed-serves (:object (first (sealed-statements sealed-graph "serves")))
        record-wants (into #{} (comp (filter #(= :open (:stated %))) (map :line)) (:wants record))
        sealed-wants (into #{} (keep (comp row-number :object))
                           (sealed-statements sealed-graph "wants"))
        ;; Joe, 2026-12-02: the seal's card must be among the record's primary
        ;; or secondary cards; which of them is primary is recorded, not required.
        ;; An absent serves on either side is never agreement.
        serves-agrees? (and (some? record-serves) (some? sealed-serves)
                            (contains? record-cards sealed-serves))
        wants-agrees? (= record-wants sealed-wants)]
    {:agrees? (and serves-agrees? wants-agrees?)
     :serves {:record record-serves :also (vec (sort record-also)) :sealed sealed-serves
              :agrees? serves-agrees?
              :sealed-is-primary? (and (some? record-serves) (= record-serves sealed-serves))}
     :wants {:record record-wants :sealed sealed-wants :agrees? wants-agrees?}
     :lacks {:record (get-in record [:statement :lacks])
             :sealed (mapv :object (sealed-statements sealed-graph "lacks"))}}))
