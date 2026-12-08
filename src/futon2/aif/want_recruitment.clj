(ns futon2.aif.want-recruitment
  "Pure checking and record projection for abductive pattern recruitment.

  Parsed reader replies and pinned candidate text enter as values. This
  namespace performs no IO, dispatch, store access, or click-path work."
  (:require [clojure.set :as set]
            [clojure.string :as str]
            [futon2.aif.row-id :as row-id]
            [futon2.aif.three-halves-square :as square]))

(def ^:private relations
  #{"explains-why-open" "says-why-it-should-close" "bears-against-the-plan"})

(def ^:private judgements
  #{"strong" "moderate" "weak"})

(def ^:private required-draft-parts
  [["IF" :if] ["HOWEVER" :however] ["THEN" :then] ["BECAUSE" :because]])

(defn- normalise-space [value]
  (str/trim (str/replace (str value) #"\s+" " ")))

(defn- non-blank? [value]
  (not (str/blank? (str value))))

(defn- entry-reason
  [candidates entry]
  (let [pattern (:pattern entry)]
    (cond
      (not (contains? candidates pattern)) :pattern-not-candidate
      (not= (normalise-space (get candidates pattern))
            (normalise-space (:because entry))) :because-mismatch
      (not (contains? relations (:relation entry))) :relation-undeclared
      (not (non-blank? (:why entry))) :why-blank
      (not (non-blank? (:test entry))) :test-blank
      (not (contains? judgements (:judgement entry))) :judgement-undeclared)))

(defn- checked-draft
  [drafted]
  (let [text (:text drafted)
        parts (square/pattern-parts text)
        missing-parts (into []
                            (keep (fn [[part label]]
                                    (when (square/blank-part? (get parts part)) label)))
                            required-draft-parts)
        conclusion? (boolean (re-find #"(?mi)^!\s+conclusion:\s*.*$" (str text)))
        missing (cond-> missing-parts
                  (not conclusion?) (conj :conclusion))]
    (cond
      (not (map? drafted))
      {:status :refused :reason :draft-absent :missing [:draft]}

      (not (non-blank? (:id drafted)))
      {:status :refused :reason :draft-id-blank :missing [:id]}

      (not (non-blank? text))
      {:status :refused :reason :draft-text-blank
       :missing [:text :if :however :then :because :conclusion]}

      (seq missing)
      {:status :refused :reason :draft-incomplete :missing missing}

      :else drafted)))

(defn- check-want
  [candidates want]
  (let [{:keys [kept dropped]}
        (reduce (fn [result entry]
                  (if-let [why (entry-reason candidates entry)]
                    (update result :dropped conj {:entry entry :why why})
                    (update result :kept conj entry)))
                {:kept [] :dropped []}
                (:recruited want))
        thin? (true? (:thin want))
        thin-contradicted? (and thin? (some #(= "strong" (:judgement %)) kept))]
    {:row (:row want)
     :kept kept
     :dropped dropped
     :thin thin?
     :drafted (if thin? (checked-draft (:drafted want)) (:drafted want))
     :thin-contradicted thin-contradicted?}))

(defn check
  "Mechanically check one parsed recruitment REPLY.

  Only rows in :open-rows become checked wants. Candidate BECAUSE text is an
  equality witness after whitespace normalization; it is never paraphrased."
  [{:keys [open-rows candidates]} reply]
  (reduce (fn [result want]
            (cond
              (not (contains? open-rows (:row want)))
              (update result :dropped-wants conj {:want want :why :row-not-open})

              ;; A want with no `recruited` list is a malformed answer, not an
              ;; answer that recruits nothing (2026-12-03: a reader named the
              ;; list `kept` and its four regularities read as none).
              (not (sequential? (:recruited want)))
              (update result :dropped-wants conj {:want want :why :recruited-absent})

              :else
              (update result :wants conj (check-want candidates want))))
          {:wants [] :dropped-wants []}
          (:wants reply)))

(defn record
  "Project a checked recruitment into the record-only Stop 3 slot.

  ROW-TEXTS, when given, maps a row's line number to its text; each want then
  carries :text and :row-id, the name a later application event or closure
  observation uses for the same row (D15: a line number does not survive an
  edit above it, and manifests written before 2026-12-04 hold only that).

  HOLE-IDS, when given, maps a row's line number to its hole id (the :id of
  mission-hole-wants/checkbox-rows, \"<mission>#<12 hex>\"); each want then
  carries :hole-id, which close joins on as [target :hole/h…] (item 21, OPTIONS-wm.md
  \"what names a want row\" (a)). A want with no supplied hole id has no
  :hole-id key, and manifests written before this hold none."
  [{:keys [target reader library-commit mission-sha256 checked row-texts hole-ids]}]
  {:schema :wm/want-recruitment-v1
   :mode :record-only
   :target target
   :reader reader
   :library-commit library-commit
   :mission-sha256 mission-sha256
   :wants (mapv (fn [want]
                  (cond-> {:row (:row want)
                           :recruited (:kept want)
                           :thin (:thin want)
                           :drafted (:drafted want)
                           :dropped (count (:dropped want))}
                    (:thin-contradicted want) (assoc :thin-contradicted true)
                    (get row-texts (:row want))
                    (assoc :text (get row-texts (:row want))
                           :row-id (row-id/row-id target (get row-texts (:row want))))
                    (get hole-ids (:row want))
                    (assoc :hole-id (get hole-ids (:row want)))))
                (:wants checked))})

(defn- strong-patterns [want]
  (into #{}
        (comp (filter #(= "strong" (:judgement %))) (map :pattern))
        (:recruited want)))

(defn agrees-with-seal?
  "Compare a recruitment RECORD with the strong regularities in SEALED.

  Extra recruited regularities never hurt agreement. For a sealed thin row
  with no strong regularity, the record agrees when it is marked thin or
  itself recruits no strong regularity."
  [record sealed]
  (let [record-by-row (into {} (map (juxt :row identity)) (:wants record))
        by-want
        (mapv (fn [sealed-want]
                (let [row (:row sealed-want)
                      record-want (get record-by-row row)
                      sealed-strong (strong-patterns sealed-want)
                      recruited (into #{} (map :pattern) (:recruited record-want))
                      recruited-strong (strong-patterns record-want)
                      missing (set/difference sealed-strong recruited)
                      ;; a want the record does not mention never agrees
                      agrees? (and (some? record-want)
                                   (if (seq sealed-strong)
                                     (empty? missing)
                                     (or (true? (:thin record-want))
                                         (empty? recruited-strong))))]
                  {:row row
                   :sealed-strong sealed-strong
                   :recruited recruited
                   :missing missing
                   :agrees? agrees?}))
              (:wants sealed))]
    {:agrees? (every? :agrees? by-want)
     :by-want by-want}))

(defn seal-coverage
  "What a run was shown of a hand seal, apart from what it judged. A seal lists
  regularities one reader found by hand; a run can only recruit what the search
  put in front of it. Per sealed want: the sealed strong regularities, which of
  them were among the row's candidates (:shown), which were not (:not-shown),
  and which of the shown ones the run recruited. CANDIDATES is the manifest's
  map of row-id to candidate entries (item 21 slice 3).

  A seal names its rows by line, like a seat's reply, and is translated where
  it enters, against the record of the same read: the sealed line finds the
  record's want for that line (as agrees-with-seal? does), and the candidates
  are looked up by that want's :row-id. A sealed row the record has no want
  for gives {:row :sealed-strong :status :not-judged}: the run has no row for
  it, so it was neither shown nor hidden, and there is no :shown, :not-shown
  or :recruited-of-shown. A record want without :row-id (a record written
  before row-ids) gives {:row :sealed-strong :status :row-id-absent}."
  [candidates record sealed]
  (let [by-row (into {} (map (juxt :row identity)) (:wants record))]
    (mapv (fn [sealed-want]
            (let [row (:row sealed-want)
                  strong (strong-patterns sealed-want)
                  want (get by-row row)]
              (cond
                (nil? want)
                {:row row :sealed-strong strong :status :not-judged}

                (not (contains? want :row-id))
                {:row row :sealed-strong strong :status :row-id-absent}

                :else
                (let [listed (get candidates (:row-id want))
                      among (into #{} (map :pattern) (when (sequential? listed) listed))
                      shown (into #{} (filter among) strong)
                      recruited (into #{} (map :pattern) (:recruited want))]
                  {:row row
                   :sealed-strong strong
                   :shown shown
                   :not-shown (into #{} (remove among) strong)
                   :recruited-of-shown (into #{} (filter recruited) shown)}))))
          (:wants sealed))))
