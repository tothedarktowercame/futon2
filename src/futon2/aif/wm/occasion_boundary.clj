(ns futon2.aif.wm.occasion-boundary
  "DarkTower.WarMachine.OccasionRecord, section Boundary (mathlib4
   5e0da7e317): what was due at a saved boundary, and what a move settled.
   Offers come from LifecycleClick.actions (futon2.aif.wm.lifecycle-click),
   read from the save and the view before and apart from any choice. The
   caller supplies occasion ids, dates and places, and links credit to the
   attempt that earned it. Nothing here writes, chooses or reads a choice.

   A Checked is {:need Need :at-result Reading :result R}, R one of
   [:fit [name hash]] | [:typing statement] | :pass. Need, Reading, Place,
   Witness and Closing are the forms of futon2.aif.wm.occasion-record."
  (:require [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-fit :as fit]))

(defn version
  "OccasionRecord.version. Work on a typed or filled row is versioned by
   its statement as well as the row's text."
  [row k]
  {:pre [(map? row)]}
  (let [hash (get-in row [:hole :place :reading :content-sha256])
        typing (get-in row [:hole :typing])]
    (if (and (= :work k) (or (= :typed (get typing :kind)) (= :filled (get typing :kind))))
      [:statement hash (get typing :statement)]
      [:text hash])))

(defn row-need
  "OccasionRecord.rowNeed."
  [saved row k]
  {:pre [(map? saved) (map? row)]}
  {:mission (get-in saved [:mission :entry :id]) :scope [:row (get-in row [:hole :id])]
   :kind k :version (version row k)})

(defn- member? [xs x i]
  {:pre [(vector? xs) (integer? i) (<= 0 i) (<= i (count xs))]
   :decreases (-' (count xs) i)}
  (if (< i (count xs))
    (if (= x (get xs i)) true (recur xs x (inc' i)))
    false))

(defn- typing-offer? [a id]
  (and (vector? a) (= 3 (count a)) (= :type-hole (get a 0)) (= id (get a 1))))

(defn- offers-typing? [menu id i]
  {:pre [(vector? menu) (integer? i) (<= 0 i) (<= i (count menu))]
   :decreases (-' (count menu) i)}
  (if (< i (count menu))
    (if (typing-offer? (get menu i) id) true (recur menu id (inc' i)))
    false))

(defn- menu-of
  "LifecycleClick.actions on the save and view, or its refusal as a value."
  [view saved]
  (let [menu (click/actions view saved)]
    (if (map? menu) {:status :refused :reason :menu :menu (get menu :refusal)} menu)))

(defn- due-in [menu saved row]
  (let [id (get-in row [:hole :id])]
    (into (into (if (member? menu [:fit-row id] 0) [(row-need saved row :fit)] [])
                (if (offers-typing? menu id 0) [(row-need saved row :typing)] []))
          (if (member? menu [:attempt-fill id] 0) [(row-need saved row :work)] []))))

(defn due-row
  "OccasionRecord.dueRow. The three measured offers for one row: fit,
   typing (any key) and the attempt at work."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row)]}
  (let [menu (menu-of view saved)]
    (if (map? menu) menu (due-in menu saved row))))

(defn- due-from [menu saved rows i out]
  {:pre [(vector? rows) (integer? i) (<= 0 i) (<= i (count rows))]
   :decreases (-' (count rows) i)}
  (if (< i (count rows))
    (recur menu saved rows (inc' i) (into out (due-in menu saved (get rows i))))
    out))

(defn due
  "OccasionRecord.due. Row order, then fit, typing, work within a row."
  [view saved]
  {:pre [(map? view) (map? saved)]}
  (let [menu (menu-of view saved)]
    (if (map? menu) menu (due-from menu saved (vec (get-in saved [:mission :rows])) 0 []))))

(defn- unoffered-from [menu saved rows i out]
  {:pre [(vector? rows) (integer? i) (<= 0 i) (<= i (count rows))]
   :decreases (-' (count rows) i)}
  (if (< i (count rows))
    (let [row (get rows i)]
      (if (and (not (empty? (click/owed saved row))) (empty? (due-in menu saved row)))
        (recur menu saved rows (inc' i) (conj out row))
        (recur menu saved rows (inc' i) out)))
    out))

(defn not-offered
  "OccasionRecord.notOffered. Rows that still owe facts and have none of
   the three measured offers. The events alone do not give this back."
  [view saved]
  {:pre [(map? view) (map? saved)]}
  (let [menu (menu-of view saved)]
    (if (map? menu) menu (unoffered-from menu saved (vec (get-in saved [:mission :rows])) 0 []))))

(defn not-offered-count
  "OccasionRecord.notOfferedCount."
  [view saved]
  {:pre [(map? view) (map? saved)]}
  (let [rows (not-offered view saved)]
    (if (map? rows) rows (count rows))))

(defn- opening-for [due at-boundary trigger ids i out]
  {:pre [(vector? due) (vector? ids) (= (count due) (count ids))
         (integer? i) (<= 0 i) (<= i (count due))]
   :decreases (-' (count due) i)}
  (if (< i (count due))
    (recur due at-boundary trigger ids (inc' i)
           (conj out [:opened {:id (get ids i) :need (get due i) :at-boundary at-boundary :trigger trigger}]))
    out))

(defn- openings-beside [due rows at-boundary trigger ids]
  (if (= (count due) (count ids))
    {:status :ok :events (opening-for due at-boundary trigger ids 0 [])
     :not-offered rows :not-offered-count (count rows)}
    {:status :refused :reason :ids-do-not-match-due :due (count due) :ids (count ids)}))

(defn boundary-openings
  "OccasionRecord.Opening for each Need of OccasionRecord.due, in due
   order, with notOffered and notOfferedCount returned beside the events
   (the Lean: report these beside the observed opening count). The caller
   gives one id per due Need and keeps an id stable while its step stays due."
  [view saved at-boundary trigger ids]
  {:pre [(map? view) (map? saved) (vector? ids)]}
  (let [menu (menu-of view saved)]
    (if (map? menu)
      menu
      (openings-beside (due-from menu saved (vec (get-in saved [:mission :rows])) 0 [])
                       (unoffered-from menu saved (vec (get-in saved [:mission :rows])) 0 [])
                       at-boundary trigger ids))))

(defn before-move
  "OccasionRecord.beforeMove."
  [view move]
  {:pre [(map? view) (map? move)]}
  (due view (get move :before)))

;; ---------------------------------------------------------------- results

(defn- row-text [k]
  (and (= :row (get (get k :scope) 0)) (= :text (get (get k :version) 0))))

(defn- fit-result [entry k]
  (let [f (get entry 1)]
    (if (and (= :fits (get entry 2))
             (= (get f :row) (get (get k :scope) 1))
             (= (get f :text-hash) (get (get k :version) 1))
             (click/positive? f))
      [:fit (get f :pattern)]
      nil)))

(defn- typing-result [entry k]
  (let [b (get entry 1)
        proposal (get-in b [:observation :proposal])]
    (if (and (= (get-in b [:before :id]) (get (get k :scope) 1))
             (= (get-in b [:before :place :reading :content-sha256]) (get (get k :version) 1))
             (= :untyped (get-in b [:before :typing :kind]))
             (= :adequate (get-in b [:observation :verdict]))
             (= {:kind :typed :statement proposal} (get-in b [:after :typing])))
      [:typing proposal]
      nil)))

(defn- work-result [entry k]
  (let [v (get entry 2)]
    (if (and (= (get entry 1) (get (get k :version) 2))
             (= (get v :hole-id) (get (get k :scope) 1))
             (= :passing-witness (get v :value)))
      :pass
      nil)))

(defn accepted
  "OccasionRecord.accepted. An accepted trail entry for its target: a
   positive fit on the row's text, an adequate typing of the untyped row,
   or a passing fill of the statement. Anything else gives nil."
  [entry k]
  {:pre [(vector? entry) (map? k)]}
  (let [tag (get entry 0)
        kind (get k :kind)]
    (cond
      (and (= :fitted tag) (= :fit kind) (row-text k)) (fit-result entry k)
      (and (= :typing tag) (= :typing kind) (row-text k)) (typing-result entry k)
      (and (= :fill tag) (= :work kind) (= :row (get (get k :scope) 0))
           (= :statement (get (get k :version) 0))) (work-result entry k)
      :else nil)))

(defn- at-trail [at-result i]
  (assoc at-result :place (assoc (get at-result :place) :trail (+' 0 i))))

(defn- reads-from [after k at-result i out]
  {:pre [(vector? after) (integer? i) (<= 0 i) (<= i (count after))]
   :decreases (-' (count after) i)}
  (if (< i (count after))
    (let [result (accepted (get after i) k)]
      (if (nil? result)
        (recur after k at-result (inc' i) out)
        (recur after k at-result (inc' i) (conj out {:need k :at-result (at-trail at-result i) :result result}))))
    out))

(defn reads
  "OccasionRecord.reads. Only entries the move added are read, and only for
   a Need due before the move; each result carries its trail index."
  [view move at-result k]
  {:pre [(map? view) (map? move) (map? at-result) (map? k)]}
  (let [due-before (before-move view move)
        after (vec (get-in move [:after :trail]))]
    (cond
      (map? due-before) due-before
      (not (member? due-before k 0)) []
      :else (reads-from after k at-result (min (count (get-in move [:before :trail])) (count after)) []))))

;; ---------------------------------------------------------------- witnesses

(defn- covering-keys [view saved row ks i out]
  {:pre [(vector? ks) (integer? i) (<= 0 i) (<= i (count ks))]
   :decreases (-' (count ks) i)}
  (if (< i (count ks))
    (recur view saved row ks (inc' i)
           (if (some? (click/full-note view saved row (get ks i))) (conj out (get ks i)) out))
    out))

(defn- typing-keys
  "LifecycleClick.typingKeys, from the public fitsInHand and the covering
   note (claude-78's file has no public typingKeys)."
  [view saved row]
  (let [ks (click/fits-in-hand view saved row)]
    (if (map? ks)
      {:status :refused :reason :fits-in-hand :refusal (get ks :refusal)}
      (covering-keys view saved row ks 0 []))))

(defn- fit-covered [view saved rows need key i]
  {:pre [(vector? rows) (integer? i) (<= 0 i) (<= i (count rows))]
   :decreases (-' (count rows) i)}
  (if (< i (count rows))
    (let [row (get rows i)
          ks (if (and (= (get-in row [:hole :id]) (get (get need :scope) 1))
                        (= need (row-need saved row :fit)))
                 (typing-keys view saved row)
                 [])]
      (cond
        (map? ks) ks
        (member? ks key 0) true
        :else (recur view saved rows need key (inc' i))))
    false))

(defn- typed-row [saved rows need statement i]
  {:pre [(vector? rows) (integer? i) (<= 0 i) (<= i (count rows))]
   :decreases (-' (count rows) i)}
  (if (< i (count rows))
    (let [row (get rows i)]
      (if (and (= (get-in row [:hole :id]) (get (get need :scope) 1))
               (= need (row-need saved row :typing))
               (= {:kind :typed :statement statement} (get-in row [:hole :typing])))
        true
        (recur saved rows need statement (inc' i))))
    false))

(defn- credited-row [saved credited rows need i]
  {:pre [(vector? rows) (integer? i) (<= 0 i) (<= i (count rows))]
   :decreases (-' (count rows) i)}
  (if (< i (count rows))
    (if (and (contains? credited (get rows i)) (= need (row-need saved (get rows i) :work)))
      true
      (recur saved credited rows need (inc' i)))
    false))

(defn- witness-of [found read credit]
  (cond
    (map? found) found
    found {:need (get read :need) :result (get read :at-result) :credit credit}
    :else nil))

(defn- witness-for [view saved at-credit read]
  (let [need (get read :need)
        result (get read :result)
        rows (vec (get-in saved [:mission :rows]))]
    (cond
      (not= :row (get (get need :scope) 0)) nil
      (and (vector? result) (= :fit (get result 0)))
      (witness-of (fit-covered view saved rows need (get result 1) 0) read nil)
      (and (vector? result) (= :typing (get result 0)))
      (witness-of (typed-row saved rows need (get result 1) 0) read nil)
      (= :pass result)
      (witness-of (credited-row saved (get (fit/credit (get saved :mission)) :credited) rows need 0)
                  read at-credit)
      :else nil)))

(defn witness
  "OccasionRecord.witness. Nothing when the Need belongs to another mission
   or is still due here. A fit needs its key among the row's typing keys;
   a typing needs the row typed with that statement; a pass needs the row
   credited, and takes its credit place from this boundary."
  [view saved at-credit read]
  {:pre [(map? view) (map? saved) (map? read)]}
  (let [due-now (due view saved)
        need (get read :need)]
    (cond
      (map? due-now) due-now
      (not= (get need :mission) (get-in saved [:mission :entry :id])) nil
      (member? due-now need 0) nil
      :else (witness-for view saved at-credit read))))

(defn close-from
  "OccasionRecord.closeFrom. The caller supplies the id and the closing's
   reading; when one fill settles two occasions, the caller closes the
   second as superseded."
  [id view saved at-closing coverage read]
  {:pre [(string? id) (map? at-closing) (or (= :unknown coverage) (= :checked coverage))]}
  (let [w (witness view saved (get at-closing :place) read)]
    (cond
      (nil? w) nil
      (contains? w :status) w
      :else {:id id :date (get at-closing :date) :disposition [:done w coverage]})))
