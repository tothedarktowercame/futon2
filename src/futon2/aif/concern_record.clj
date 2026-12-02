(ns futon2.aif.concern-record
  "Stop 1 of E-interpret-at-the-click, producer 3: the join.

  Assembles a concern record from parts that already exist separately --
  the operator-focus vote manifest, the target's task-area row and its
  classification, a Giraffe priority entry, the statement (not produced
  yet; the slot accepts nil) and the checklist rows. Record-only: the
  record is attached beside the focus receipt later; it changes no score
  and no selection, and nothing in the click path calls `build`.

  Every part is passed in; `build` reads no file, store, clock or model.
  An absent part is a typed absence in its own slot -- a map with
  :status :absent and a :reason -- never a missing key and never a
  default, so a thin vote or a missing area row reads as exactly that."
  (:require [clojure.string :as str]
            [futon2.aif.mission-hole-wants :as mhw]))

(defn- half-abstentions
  "Count and per-reason tally of abstaining halves of one kind among the
   selected seats of a focus manifest."
  [manifest half-key]
  (let [abstaining (keep (fn [seat]
                           (let [half (get seat half-key)]
                             (when (= :abstained (:status half)) half)))
                         (:seat-votes manifest))]
    {:count (count abstaining)
     :reasons (frequencies (map :reason abstaining))}))

(defn- vote-row
  "The rests-on row for the operator-focus vote. A thin vote reads as thin:
   total against possible, and abstentions by half and reason."
  [{:keys [focus-manifest focus-manifest-pin area-row relation]}]
  (cond-> {:kind :operator-focus-vote}
    (seq focus-manifest)
    (assoc :manifest (if (seq focus-manifest-pin)
                       (select-keys focus-manifest-pin [:path :sha256])
                       {:status :absent :reason :no-focus-manifest-pin})
           :as-of (:as-of focus-manifest)
           :ranked (get-in focus-manifest [:result :ranked])
           :total-votes (get-in focus-manifest [:result :total-votes])
           :possible-votes (or (:K focus-manifest)
                               (count (:seat-votes focus-manifest)))
           :abstentions (let [text (half-abstentions focus-manifest :text-half)
                              clock (half-abstentions focus-manifest :clock-half)]
                          {:text-half (:count text)
                           :clock-half (:count clock)
                           :reasons {:text-half (:reasons text)
                                     :clock-half (:reasons clock)}}))
    (empty? focus-manifest)
    (assoc :manifest {:status :absent :reason :no-focus-manifest})
    (seq area-row) (assoc :target-area (select-keys area-row [:area :cite]))
    (empty? area-row) (assoc :target-area {:status :absent :reason :no-area-row})
    relation (assoc :relation (or (:class relation) relation))
    (nil? relation) (assoc :relation {:status :absent :reason :no-classification})))

(defn- giraffe-row
  [{:keys [giraffe-entry]}]
  (if (seq giraffe-entry)
    {:kind :giraffe-priority
     :run (:run giraffe-entry)
     :priority-sha256 (:priority-sha256 giraffe-entry)
     :entry (:entry giraffe-entry)
     :focus-version (:focus-version giraffe-entry)}
    {:kind :giraffe-priority
     :status :absent :reason :no-giraffe-entry}))

(defn- label
  "The first word after the checkbox, kept only as a reading aid (\"P0\",
   \"P1b\" in a mission that numbers its criteria). It is NOT an identifier:
   in most missions it is an ordinary word and several rows share it."
  [row]
  (second (re-find #"^[-*]\s+\[[xX\s]\]\s+(\S+)" (str (:text row)))))

(defn- want-row
  "One checklist row in the concern record's want shape. :id is the row's
   content-addressed id from checkbox-rows, so two rows never share one;
   :label is the line's first word (see `label`). :criterion is the line
   after its checkbox marker, without a trailing \"(evidence: …)\" clause,
   which goes to :stated-evidence. Only an :open row carries a :token -- a
   ticked row is a stated observation of completion and must never become a
   want token. The locator comes from the source contract, not from this
   pure join."
  [row]
  (let [body (str/trim (str/replace (str (:text row)) #"^[-*]\s+\[[xX\s]\]\s+" ""))
        evidence (re-find #"\(evidence:.*\)\s*$" body)
        criterion (str/trim (str/replace body #"\(evidence:.*\)\s*$" ""))
        lbl (label row)]
    (cond-> {:id (str (:id row))
             :line (:line row)
             :stated (:stated row)
             :line-sha256 (:line-sha256 row)}
      lbl (assoc :label lbl)
      (seq criterion) (assoc :criterion criterion)
      evidence (assoc :stated-evidence evidence)
      (= :open (:stated row)) (assoc :token (mhw/want-token row)))))

(defn build
  "Assemble a :wm/concern-v1 record from PARTS. Pure: no file, store, clock
   or model access. PARTS:

     :target             the mission id (string)
     :focus-manifest     the operator-focus manifest map, or absent
     :focus-manifest-pin {:path … :sha256 …}
     :area-row           the task-area corpus row, or absent
     :relation           the classification receipt, or absent
     :giraffe-entry      {:run … :priority-sha256 … :entry … :focus-version …}
     :statement          the statement map, or nil (not produced yet)
     :checkbox-rows      rows from mission-hole-wants/checkbox-rows
     :source             {:repo … :path … :sha256 …}

   An absent part is a typed absence in its slot; nothing is nil-valued."
  [{:keys [target focus-manifest focus-manifest-pin area-row relation
           giraffe-entry statement checkbox-rows source]}]
  {:schema :wm/concern-v1
   :mode :record-only
   :target target
   :rests-on [(vote-row {:focus-manifest focus-manifest
                         :focus-manifest-pin focus-manifest-pin
                         :area-row area-row
                         :relation relation})
              (giraffe-row {:giraffe-entry giraffe-entry})]
   :statement (if (seq statement)
                statement
                {:status :absent :reason :statement-not-read})
   :wants (if (seq checkbox-rows)
            (mapv want-row checkbox-rows)
            {:status :absent :reason :no-checkbox-rows})
   :source (if (seq source)
             source
             {:status :absent :reason :no-source})})

(defn valid?
  "True iff RECORD is exactly what `build` assembles from PARTS. A reader
   that built the record from parts can rebuild it identically."
  [record parts]
  (= record (build parts)))
