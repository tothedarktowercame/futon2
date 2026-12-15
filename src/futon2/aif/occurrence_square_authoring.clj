(ns futon2.aif.occurrence-square-authoring
  "Pre-G authoring of situation maps for every occurrence in one retained
  target reading. The machine constructs, validates and publishes squares."
  (:require [cheshire.core :as json]
            [clojure.set :as set]
            [futon2.aif.answer-evidence :as answer-evidence]
            [futon2.aif.occurrence-index :as occurrence-index]
            [clojure.string :as str]
            [futon2.aif.handoff-contract :as handoff]
            [futon2.aif.occurrence-square-registry :as registry]
            [futon2.aif.target-reading-registry :as readings]
            [futon2.aif.three-halves-square :as square]))

(def schema :wm/occurrence-square-authoring-v1)

(defn- refs [reading]
  (vec
   (mapcat
    (fn [[fragment-index fragment]]
      (for [ref (:pattern_refs fragment)
            :when (= "candidate" (:status ref))]
        {:occurrence-id [(:id ref) fragment-index]
         :pattern (:id ref)
         :pattern-sha256 (:source_sha256 ref)
         :fragment (select-keys fragment [:start :end :text :intent :target
                                          :rationale :relations])}))
    (occurrence-index/indexed-fragments (:analysis reading)))))

(defn selected-need [judgement]
  (let [families (get-in judgement [:decision :selection-certificate
                                     :target-policy-field :families])
        refusal (first
                 (for [family families
                       failure (:failures family)
                       :when (= :occurrence-squares-not-authored (:kind failure))]
                   {:target (:target-id family)
                    :excerpt-digest (:excerpt-digest failure)
                    :analysis-digest (:analysis-digest failure)}))]
    refusal))

(defn prompt [{:keys [target analysis-digest occurrences format-correction]}]
  (let [wire-occurrences
        (mapv (fn [occurrence]
                {:occurrence_id (:occurrence-id occurrence)
                 :pattern (:pattern occurrence)
                 :pattern_sha256 (:pattern-sha256 occurrence)
                 :fragment (:fragment occurrence)
                 :pattern_parts (:pattern-parts occurrence)})
              occurrences)]
    (str "Author the four situation mappings for every cited pattern occurrence. "
       "G evaluates complete cascade policies; these mappings are upstream "
       "construction evidence, not atomic actions. For each occurrence return "
       "exactly I1, I2, G and B, each with a concise situation element and an "
       "evidence source explaining where that situation is observed. Do not "
       "invent offsets, hashes, theories, maps or policy identities; the machine "
       "constructs and validates those. Return exactly one entry for each "
       "occurrence listed in the request and no others; copy every "
       "occurrence_id from the list, never invent or duplicate one. "
       "Reply with exactly one JSON object: "
       "{schema:'wm/occurrence-square-maps-v2',target:'...',analysis_digest:'...',"
       "entries:[{occurrence_id:[pattern,fragmentIndex],I1:{element,source},"
       "I2:{element,source},G:{element,source},B:{element,source}}]}.\n\n"
       "Copy target and analysis_digest exactly from the request; they are binding "
       "receipts, not values to calculate.\n\n"
       (when format-correction
         ;; Held run 2026-11-06-73839343 (repair wm-click-loop-repair-fc798874):
         ;; the correction round re-dispatched with a byte-identical prompt, so
         ;; wm-author never saw the parser error and returned another answer
         ;; missing one closing brace. The sibling selected-target-reading seam
         ;; surfaces the parser error; this seam must too.
         (str "FORMAT CORRECTION (one round only): your preceding response did "
              "not parse as one JSON object. Parser error: "
              (:parser-error format-correction)
              ". Before replying, check that every '{' and '[' you "
              "open is closed, counting the entry object and "
              "each of I1, I2, G and B. Return exactly one valid JSON object "
              "of the shape above. This is the only format correction.\n\n"))
       (json/generate-string {:target target :analysis_digest analysis-digest
                              :occurrences wire-occurrences} {:pretty true}))))

(defn- keywordize-roles [maps]
  (into {} (map (fn [[k v]] [(keyword (name k)) v])) maps))

(defn- decode [raw]
  (handoff/response-json-object raw))

(defn repair!
  [{:keys [answer-fn author target-reading-root occurrence-square-root
           pattern-library-root pattern-resolver]} judgement]
  (when-let [{:keys [target excerpt-digest analysis-digest] :as need}
             (selected-need judgement)]
    (let [reading (readings/current-reading
                   (or target-reading-root readings/default-root)
                   target excerpt-digest)]
      (cond
        (not= :current-candidate (:status reading))
        {:schema schema :status :error :kind :occurrence-square-reading-unavailable
         :need need}

        (not (fn? answer-fn))
        {:schema schema :status :error :kind :designated-author-unavailable
         :author author :need need}

        :else
        (let [;; PATTERN-RESOLVER (pattern -> text or nil) replaces the library
              ;; resolver when given, e.g. one that also reads proposed patterns
              ;; (PC-C1f); the default is the library under PATTERN-LIBRARY-ROOT.
              resolver (or pattern-resolver
                           (registry/library-resolver
                            (or pattern-library-root (registry/default-library-root))))
              classified (mapv (fn [{:keys [pattern] :as occurrence}]
                                 (let [text (resolver pattern)
                                       parts (square/pattern-parts text)
                                       missing (vec (for [part ["IF" "HOWEVER" "BECAUSE" "THEN"]
                                                          :when (square/blank-part? (get parts part))]
                                                      (keyword part)))]
                                   (assoc occurrence :pattern-parts parts
                                          :pattern-source-available? (string? text)
                                          :missing-parts missing
                                          :void? (boolean (seq missing)))))
                               (refs reading))
              unavailable (vec (for [{:keys [occurrence-id pattern
                                              pattern-sha256
                                              pattern-source-available?]}
                                     classified
                                     :when (not pattern-source-available?)]
                                 {:occurrence-id occurrence-id
                                  :pattern pattern
                                  :expected-sha256 pattern-sha256}))]
          (if (seq unavailable)
            ;; A validated reading carries a source pin for every citation. If
            ;; that source is no longer resolvable, the apparatus is broken;
            ;; calling the author with an empty occurrence set misattributes
            ;; the failure to an agent and later produces void-pattern-citation.
            {:schema schema :status :error
             :kind :occurrence-pattern-source-unavailable
             :author-contacted false
             :target target :analysis-digest analysis-digest
             :unavailable unavailable}
            (let [occurrences (vec (remove :void? classified))
              voids (into {} (for [{:keys [occurrence-id pattern missing-parts]} classified
                                   :when (seq missing-parts)]
                               [occurrence-id {:occurrence-id occurrence-id
                                               :pattern pattern
                                               :missing-parts missing-parts
                                               :reason :pattern-part-missing}]))
              request {:schema :wm/occurrence-square-authoring-request-v1
                       :kind :occurrence-square-authoring :target target
                       :analysis-digest analysis-digest :occurrences occurrences
                       :author author}
              ;; One completed undecodable response gets one format correction,
              ;; mirroring the selected-target-reading seam (repair
              ;; wm-click-loop-repair-a3b1cff2, held run c89e0ead: one missing
              ;; brace in an otherwise complete square-maps answer became a
              ;; terminal refusal with no correction round).
              formatted (handoff/contact-with-format-correction
                         {:contact answer-fn :request request
                          :decode #(decode
                                    (if (and (map? %) (nil? (:state %))) %
                                      (handoff/response-payload %)))})
              exchange (handoff/exchange
                        {:contact (constantly (:response formatted))
                         :request request :decode decode})
              answer (:value exchange)
              entries (:entries answer)
              by-id (into {} (map (juxt (comp vec :occurrence_id) identity)) entries)
              expected (set (map :occurrence-id occurrences))]
          (cond
            (not= :validated (:status exchange))
            {:schema schema :status :error :kind :occurrence-square-answer-invalid
             :answer (select-keys exchange [:reason :job-id :state :message
                                            :terminal-code :terminal-message])
             :format-correction (:format-correction formatted)
             :answer-evidence
             (answer-evidence/retain
              {:raw (:raw-answer exchange)
               :agent author
               :job-id (:job-id exchange)
               :defect {:kind (:reason exchange)
                        :message (or (:message exchange)
                                     (:terminal-message exchange)
                                     (handoff/response-parse-error
                                      (:raw-answer exchange)))}})}

            (or (not= "wm/occurrence-square-maps-v2" (some-> (:schema answer) name))
                (not= target (:target answer))
                (not= analysis-digest (:analysis_digest answer))
                (not= expected (set (keys by-id))))
            (let [received (set (keys by-id))
                  missing (vec (sort (set/difference expected received)))
                  unexpected (vec (sort (set/difference received expected)))]
              ;; Held run 2026-11-07-ebaa2c4f (repair wm-click-loop-repair-88a04c65):
              ;; wm-author returned all 22 expected entries plus one invented
              ;; duplicate [pattern 22]; the exact-set check refused it, but
              ;; the refusal retained no answer evidence — the debugger page
              ;; showed only expected/received, and the raw answer had to be
              ;; recovered from Agency's live store to diagnose it. The
              ;; :answer-invalid branch already retains evidence; this branch
              ;; must too, with the offending ids named.
              {:schema schema :status :error :kind :occurrence-square-answer-unbound
               :expected expected :received received
               :missing missing :unexpected unexpected
               :answer-evidence
               (answer-evidence/retain
                {:raw (or (:raw-answer exchange) (:value exchange))
                 :agent author
                 :job-id (:job-id exchange)
                 :defect {:kind :occurrence-square-answer-unbound
                          :missing missing :unexpected unexpected}})})

            :else
            (let [built
                  (into {}
                        (for [{:keys [occurrence-id pattern pattern-sha256]} occurrences
                              :let [text (resolver pattern)
                                    path (str "futon3/library/" pattern ".flexiarg")
                                    maps (keywordize-roles
                                          (select-keys (get by-id occurrence-id)
                                                       [:I1 :I2 :G :B]))
                                    sq (square/build-from-situation-maps
                                        pattern text {:path path :sha256 pattern-sha256} maps)]]
                          [occurrence-id {:occurrence-id occurrence-id
                                          :pattern pattern
                                          :pattern-sha256 pattern-sha256
                                          :square sq}]))
                  bad (first (for [[oid entry] built
                                   :let [v (square/validate (:square entry))]
                                   :when (not= :valid (:status v))]
                               {:occurrence-id oid :validation v}))]
              (if bad
                {:schema schema :status :error :kind :occurrence-square-construction-invalid
                 :detail bad}
                (let [published
                      (registry/publish!
                       (or occurrence-square-root registry/default-root)
                       {:target-id target
                        :excerpt-digest (:excerpt-digest reading)
                        :analysis-digest analysis-digest
                        :author author :entries built :voids voids}
                       resolver)]
                  (if (= registry/schema (:schema published))
                    {:schema schema :status :published :published true
                     :target target :analysis-digest analysis-digest
                     :count (count built) :digest (:digest published)
                     :job-id (:job-id exchange)}
                    {:schema schema :status :error
                     :kind :occurrence-square-publication-invalid
                     :detail published}))))))))))))
