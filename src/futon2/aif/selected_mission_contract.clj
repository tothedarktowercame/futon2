(ns futon2.aif.selected-mission-contract
  "The source-derived mission contract carried from selection to observation."
  (:require [clojure.string :as str]
            [futon2.aif.cascade-want-projection :as cascade-wants]
            [futon2.aif.mission-hole-wants :as wants]
            [futon2.aif.load-identity :as identity]))

(identity/register! *ns* *file*)

(defn mission? [action]
  (and (str/starts-with? (str (:target action)) "M-")
       (not= :repair-machine-failure (:type action))))

(defn excursion?
  "EXCURSION-TARGET-FALSIFIER-AND-REVISION (run 2026-11-01-ac5bc477, Joe
  2026-11-01): an excursion with no wants in the standard format still has
  wants, to be determined on the fly from what the machine read at selection.
  `mission?` keeps its M- meaning for the measurement paths that key on it;
  excursion targets get their own predicate and their own refusal reason."
  [action]
  (and (str/starts-with? (str (:target action)) "E-")
       (not= :repair-machine-failure (:type action))))

(defn ticket? [action]
  (and (str/starts-with? (str (:target action)) "T-")
       (not= :repair-machine-failure (:type action))))

(defn want-contract-target?
  "True for registry work targets whose selected action can carry a
  source-derived want contract before any author contact."
  [action]
  (or (mission? action) (excursion? action) (ticket? action)))

(defn source-contract
  "Use the existing mission source reader, including its token and locator
  semantics, for missions, excursions and tickets. TEXT is the source
  snapshot, never an invented want fixture. For an excursion whose source
  yields no want the refused derivation shape is returned rather than nil, so
  the pre-author guard can name why and selection can learn the target states
  no purpose. A ticket with no source want falls back to its selected cascade."
  [code-root target path text]
  (when (want-contract-target? {:target target})
    (let [entry {:id target :path path :text text :status-class :live}
          source (if (ticket? {:target target})
                   (wants/ticket-source code-root entry)
                   (wants/mission-source code-root entry))]
      (if (seq (:want source))
        {:want (vec (:want source))
         :observation-locators (into {} (map (fn [[token locator]]
                                               [[target token] locator])) (:locators source))
         :mission-want-source (:source source)}
        (when (excursion? {:target target})
          {:want []
           :excursion-want-derivation
           {:status :empty
            :reason :no-checkable-closure-form-in-source
            :source-path path}})))))

(defn attach [action contract]
  (let [action (if (and (want-contract-target? action) contract)
                 (merge action
                        (select-keys contract
                                     [:want :observation-locators
                                      :mission-want-source
                                      :excursion-want-derivation]))
                 action)]
    ;; Ticket source declarations are stronger when present. Otherwise attach
    ;; the selected cascade outputs here, before the occurrence is minted.
    ;; construct-selected-action retains the same idempotent projection as a
    ;; backstop for callers that enter below the selection seam.
    (if (ticket? action) (cascade-wants/attach action) action)))

(defn require-before-author! [action]
  (when (and (mission? action) (empty? (:want action)))
    (throw (ex-info "Selected mission has no source-derived want contract"
                    {:outcome :refused :failure-kind :selected-want-contract-missing
                     :failure-stage :pre-author :target (:target action)})))
  (when (and (excursion? action) (empty? (:want action)))
    ;; It does not run on regardless: a typed stop BEFORE any author contact,
    ;; with the derivation result, feeding back why the target was selected
    ;; at all when its own text states no checkable purpose.
    (throw (ex-info "Selected excursion has no derivable want contract"
                    {:outcome :refused
                     :failure-kind :excursion-want-derivation-empty
                     :failure-stage :pre-author
                     :target (:target action)
                     :derivation (:excursion-want-derivation action)
                     :selection-feedback
                     (str "Selection: excursion " (:target action)
                          " states no checkable want in its own source; it "
                          "should not be selected until it states one.")})))
  action)

(defn acceptance-readiness
  "Record which selected wants have a source-pinned mechanical acceptance
  declaration. A declaration for one token never licenses a different
  selected want; the selection may proceed when at least one is covered."
  ([action acceptance]
   (acceptance-readiness action acceptance true))
  ([action acceptance cascade-source-declared?]
  (let [selected-wants (vec (:want action))
        acceptances (cond (map? acceptance) [acceptance]
                          (vector? acceptance) acceptance
                          (sequential? acceptance) (vec acceptance)
                          :else [])
        by-token (into {}
                       (keep (fn [a]
                               (when (and (map? (:locator a))
                                          (string? (get-in a [:provenance :source-file]))
                                          (string? (get-in a [:provenance :source-sha256])))
                                 [(:token a) a])))
                       acceptances)
        rows (mapv (fn [want]
                     (let [token (if (vector? want) (last want) want)
                           declaration (get by-token token)
                           covered? (some? declaration)]
                       {:want want
                        :status (cond covered? :present
                                      cascade-source-declared? :absent
                                      :else :not-declared-in-cascade-sources)
                        :acceptance declaration}))
                   selected-wants)]
    {:schema :wm/selected-want-acceptance-readiness-v1
     :target (:target action)
     :status (cond
               (not cascade-source-declared?) :not-declared-in-cascade-sources
               (and (seq selected-wants)
                    (some #(= :present (:status %)) rows)) :ready
               :else :refused)
     :by-want rows})))

(defn require-acceptance-before-author!
  ([action acceptance]
   (require-acceptance-before-author! action acceptance true))
  ([action acceptance cascade-source-declared?]
  (let [receipt (acceptance-readiness action acceptance cascade-source-declared?)]
    (when (and (want-contract-target? action)
               (= :refused (:status receipt)))
      (throw (ex-info "Selected wants have no source-pinned mechanical acceptance declaration"
                      {:outcome :refused
                       :failure-kind :target-has-no-mechanical-acceptance-declaration
                       :failure-stage :pre-author
                       :target (:target action)
                       :acceptance-readiness receipt})))
    receipt)))
