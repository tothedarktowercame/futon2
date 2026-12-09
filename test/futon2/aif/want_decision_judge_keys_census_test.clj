(ns futon2.aif.want-decision-judge-keys-census-test
  "Shot 5, box S1, part 3b: who reads the judge's keys, :selection-law and
  :selection-certificate, of a want decision during a want click.

  The decision run-want-selection returns is wrapped in a map that records
  the function reading either key (the proxy of
  want-cascade-kind-readers-test). Three clicks run: one policy, two
  policies, and a held cascade execution. The readers seen must equal
  `readers` below exactly, both ways, with the keys each reads and the
  clicks that reach it: a reader not listed fails, and a listed reader that
  no longer reads fails, so a packet that branches a reader on
  choice-facts/want-decision? before the read updates the list.

  Each entry is marked:
  - :names-the-want-case: it reads the absent key, then answers a want
    click by name (the value is quoted in a comment);
  - :carrier: it copies whatever is there;
  - :reads-nil: it finds nil and writes a nil, a refusal naming a judge-side
    loss, or falls through. :packet names the part 3 packet that will change
    it. The number of :reads-nil entries may only go down. Part 3 ended at
    zero (part 3i): no listed reader finds nil on a want decision.

  The proxy sees the decision in memory only. Readers of the saved record
  get a fresh map; `record-readers` wraps a record's :decision the same way
  for a given function, for the record readers later packets move."
  (:require [clojure.set :as set]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.choice-facts :as choice-facts]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.previous-run :as previous-run]
            [futon2.aif.run-narrative :as narrative]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.want-after-selection-click-test :as click-test]
            [futon2.aif.want-cascade-acceptance :as acceptance]
            [futon2.aif.want-execution :as want-execution]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.aif.wm.terminal-receipt :as terminal-receipt]
            [futon2.test-support.runner-fixture :as fixture]
            [wm-report-card]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)

(use-fixtures
 :each
 (fn [f]
   (debugger/detach!)
   (try
     (binding [runner/*wm-status-reporting?* false]
       (with-redefs [tripwire/observe! (fn [& _])
                     runner/refuse-on-runner-source-drift! (fn [] nil)]
         (f)))
     (finally (debugger/detach!)))))

;; ---------------------------------------------------------------------------
;; The list

(def all-clicks #{:one :two :held})
(def ready-clicks #{:one :two})

(def readers
  {;; --- :names-the-want-case
   ;; reads [:selection-certificate …] before its want branch, then refuses
   ;; by name: {:status :refused :reason :prediction-input-unavailable
   ;;           :action-kind :want-cascade} (want_execution_test)
   "futon2.aif.token-outcome/freeze-prediction"
   {:keys #{:selection-certificate} :clicks ready-clicks :mark :names-the-want-case}
   ;; close-core's fallback reads [:controller-decision :selection-law
   ;; :enacted-steps] when the action has none (a want action has none);
   ;; enacted-step-pattern then answers by name: :enacted-step
   ;; {:status :absent :source :want-cascade
   ;;  :reason :want-cascade-asks-every-compiled-step :units …}
   "futon2.aif.full-loop-runner/run-opportunity-core!/close-core!"
   {:keys #{:selection-law} :clicks ready-clicks :mark :names-the-want-case}

   ;; --- :carrier
   ;; select-keys of the retained decision into the record's :decision
   "futon2.aif.full-loop-runner/persist-run-record!"
   {:keys #{:selection-law :selection-certificate} :clicks all-clicks :mark :carrier}
   ;; the trace's persisted decision
   "futon2.aif.trace/strip-decision"
   {:keys #{:selection-law} :clicks ready-clicks :mark :carrier}

   ;; --- :reads-nil
   ;; T2 (d-predecessor-task-authority/context) left the list in part 3f:
   ;; context answers a want decision before reading the judge's keys
   ;; T6 (full-loop-runner/retained-reading-frontiers) left the list in part
   ;; 3f2: a want checkpoint decision is answered before the certificate paths
   ;; T9 (full-loop-runner/terminal-run-ending-classification) left the list
   ;; in part 3e: run-ending-focus-input answers a want decision first
   ;; previous-run/terminal and previous-run/typed-outcome left the list in
   ;; part 3i: both answer a want decision before reading [:selection-certificate
   ;; :q6]; the terminal names why it has no input digest
   })
;; the four apparatus-certificates readers (class-preference-row,
;; consumed-target-classes, precision-row, strategic-focus-row) left the list in
;; part 3d: receipt takes the want rows before any reading of the judge's keys
;; loop-node-exercise/receipt left the list in part 3c: it takes its want
;; branch before reading either key

;; The number of :reads-nil entries. Part 3 ends here, at zero (part 3i): a
;; new reader that finds nil on a want decision is a regression.
(def reads-nil-ceiling 0)

;; ---------------------------------------------------------------------------
;; The census

(def ^:private watched #{:selection-law :selection-certificate})
(def ^:private this-ns "futon2.aif.want-decision-judge-keys-census-test")

(defn- frame-fn
  "The futon function (or wm-* script function, e.g. wm-report-card) a stack
  frame belongs to, or nil. Anonymous-fn and
  reify suffixes are dropped, and the gensym suffix of a named local fn
  (close-core!--45895) is stripped, since it moves with every edit above
  it in its file."
  [^StackTraceElement frame]
  (let [c (.getClassName frame)]
    (when (re-find #"^futon[0-9a-z]*\.|^wm_[a-z_]+\$" c)
      (-> c
          (str/replace #"\$fn__\d+.*|\$reify__\d+.*|\$proxy.*" "")
          (str/replace "$" "/")
          (str/replace "_QMARK_" "?")
          (str/replace "_BANG_" "!")
          (str/replace "_" "-")
          (str/replace #"--\d+" "")))))

(defn- census-frame? [f]
  (or (str/starts-with? f (str this-ns "/recording"))
      (str/starts-with? f (str this-ns "/reader"))
      (str/starts-with? f (str this-ns ".proxy"))))

(defn- reader []
  (->> (.getStackTrace (Throwable.))
       (keep frame-fn)
       (remove census-frame?)
       first))

(defn- recording
  "M wrapped so that every read of a watched key calls (NOTE reader key)."
  [m note]
  (letfn [(seen [k] (when (watched k) (note (reader) k)))
          (wrap [m]
            (proxy [clojure.lang.APersistentMap clojure.lang.IObj] []
              (valAt ([k] (seen k) (get m k)) ([k nf] (seen k) (get m k nf)))
              (entryAt [k] (seen k) (find m k))
              (containsKey [k] (seen k) (contains? m k))
              (assoc [k v] (wrap (assoc m k v)))
              (assocEx [k v] (wrap (assoc m k v)))
              (without [k] (wrap (dissoc m k)))
              (iterator [] (.iterator ^java.lang.Iterable m))
              (count [] (count m))
              (seq [] (seq m))
              (empty [] {})
              (meta [] (meta m))
              (withMeta [md] (wrap (with-meta m md)))))]
    (wrap m)))

(def ^:private click! @#'click-test/click!)
(def ^:private canonical @#'click-test/canonical)
(defn- ready [entry] {:status :cascade-ready :cascade-digest (canonical entry)})
(defn- held [entry]
  {:status :cascade-enactment-open :kind :wm/open-cascade-execution-error
   :cascade-digest (canonical entry) :open-cascade true :repairable true})

(defn- with-second-policy [opts selection]
  (let [result (want-execution/after-selection opts selection)
        p (first (:policies result))
        variant {:id (str (:cascade-id p) "-one-node")
                 :wants (:wants p) :nodes [(first (:nodes p))]}]
    (update result :policies conj {:cascade-id (:id variant) :wants (:wants p)
                                   :nodes (:nodes variant)
                                   :score (acceptance/score variant {})})))

(def ^:private click-specs
  [[:one ready nil]
   [:two ready {:want-execution-fn with-second-policy}]
   [:held held nil]])

(defn- run-census
  "Run SPECS ([label execution extra]) with the want decision wrapped.
  Returns {:observed {reader {:keys #{…} :clicks #{…}}} :records {label record}}."
  [specs]
  (let [seen (atom {})
        label (atom nil)
        records (atom {})
        run-want-selection runner/run-want-selection
        note (fn [r k] (swap! seen update r
                              (fn [e] (-> (or e {:keys #{} :clicks #{}})
                                          (update :keys conj k)
                                          (update :clicks conj @label)))))]
    (with-redefs [runner/run-want-selection
                  (fn [& args]
                    (let [r (apply run-want-selection args)]
                      (if (map? (get-in r [:judgement :decision]))
                        (update-in r [:judgement :decision] recording note)
                        r)))]
      (doseq [[l execution extra] specs]
        (reset! label l)
        (let [c (click! (str "census-" (name l)) execution extra)]
          (swap! records assoc l (:record c)))))
    {:observed @seen :records @records}))

(defn mismatch
  "How OBSERVED differs from the LISTED readers: :unlisted readers, listed
  readers :not-reading, and readers whose keys or clicks :changed."
  [observed listed]
  (let [o (set (keys observed)) l (set (keys listed))]
    {:unlisted (into (sorted-map) (select-keys observed (set/difference o l)))
     :not-reading (vec (sort (set/difference l o)))
     :changed (into (sorted-map)
                    (for [r (set/intersection o l)
                          :let [want (select-keys (listed r) [:keys :clicks])]
                          :when (not= want (observed r))]
                      [r {:listed want :observed (observed r)}]))}))

(defn mismatch-message [m]
  (str "want-decision judge-key census: "
       (when (seq (:unlisted m))
         (str "not listed (look at it, then list it): " (pr-str (:unlisted m)) "; "))
       (when (seq (:not-reading m))
         (str "listed but no longer reads (update the list): " (pr-str (:not-reading m)) "; "))
       (when (seq (:changed m))
         (str "keys or clicks changed: " (pr-str (:changed m))))))

(defn- clean? [m]
  (and (empty? (:unlisted m)) (empty? (:not-reading m)) (empty? (:changed m))))

(def ^:private census (delay (run-census click-specs)))

(deftest the-readers-of-the-judges-keys-on-a-want-click-are-the-listed-ones
  (let [{:keys [observed]} @census
        m (mismatch observed readers)]
    (println "census readers ->" (pr-str (into (sorted-map) observed)))
    (is (clean? m) (mismatch-message m))
    (is (not (contains? observed "futon2.aif.wm.loop-node-exercise/require-complete!"))
        "since part 3a require-complete! reads no key of the judge's on a want decision")
    (is (not (contains? observed "futon2.aif.wm.loop-node-exercise/receipt"))
        "since part 3c receipt reads no key of the judge's on a want decision")
    (is (not-any? #(str/starts-with? % "futon2.aif.wm.apparatus-certificates/") (keys observed))
        "since part 3d no apparatus-certificates row reads a key of the judge's on a want decision")))

(def ^:private focus-input @#'runner/run-ending-focus-input)

(deftest the-run-ending-focus-source-on-the-three-clicks
  ;; part 3e: the classification the record keeps. :class and :missing as
  ;; printed before the change; :input-sha256 recomputed from the receipt's
  ;; own parts with no focus receipt, so the absence is not in the digest
  (let [{:keys [records]} @census]
    (doseq [l [:one :two :held]]
      (testing (str l)
        (let [r (get-in records [l :run-ending-classification])]
          (println "run ending" l "->" (pr-str (select-keys r [:class :missing :input-sha256]))
                   (pr-str (get-in r [:sources :focus-receipt])))
          (is (= {:status :not-applicable :reason :want-selection-keeps-no-focus-receipt}
                 (get-in r [:sources :focus-receipt])))
          (is (= [:recorded :stop-the-line nil] ((juxt :status :class :missing) r)))
          (is (= (identity/digest
                  {:close-projection (:close-projection r)
                   :identity (:identity r)
                   :route-attestation-sha256 (get-in r [:sources :route-attestation :sha256])
                   :focus-receipt-sha256 nil
                   :outer-selection-sha256 (get-in r [:sources :outer-selection :sha256])})
                 (:input-sha256 r))))))))

(deftest the-q6-terminal-on-the-three-clicks
  ;; part 3i: the sealed terminal names the want case. :choice and :outcome
  ;; as printed before the change; :input-digest stays nil
  (let [{:keys [records]} @census]
    (doseq [[l outcome] [[:one {:status :present :outcome :invalid :raw :incomplete}]
                         [:two {:status :present :outcome :invalid :raw :incomplete}]
                         [:held {:status :present :outcome :refused
                                 :kind :wm/open-cascade-execution-error}]]]
      (testing (str l)
        (let [t (get-in records [l :q6 :terminal])]
          (println "q6 terminal" l "->"
                   (pr-str (select-keys t [:input-digest :input-digest-absence :focus :choice :outcome])))
          (is (previous-run/intact? t))
          (is (nil? (:input-digest t)))
          (is (= {:status :not-applicable :reason :want-repeat-rule-reads-outer-repeat-inputs}
                 (:input-digest-absence t)))
          (is (= {:status :not-applicable :reason :want-selection-keeps-no-focus-receipt}
                 (:focus t)))
          (is (= {:status :foreign :reason :not-a-reading-policy-identity :target "M-test"}
                 (:choice t)))
          (is (= outcome (:outcome t)))
          (is (not (contains? t :q6-refusal))))))))

(deftest the-reading-frontiers-on-the-three-clicks
  ;; part 3f2: no preparation frontier and no field on the outer selection on
  ;; any click (printed before the change), so the selection frontier is the
  ;; named not-applicable; the preparation backlog is unchanged
  (let [{:keys [records]} @census]
    (doseq [l [:one :two :held]]
      (testing (str l)
        (let [r (get-in records [l :reading-frontiers])]
          (println "reading frontiers" l "->" (pr-str r))
          (is (= {:selection-frontier
                  {:status :not-applicable
                   :reason :want-selection-reads-no-target-policy-field}
                  :preparation-backlog
                  {:status :not-applicable :reason :want-execution-completed}}
                 r)))))))

(deftest the-d-task-enactment-on-the-ready-clicks
  ;; part 3f: the D task's context names the want case, and complete! still
  ;; runs no measurement; the held click reaches no D task (nil, as printed
  ;; before the change)
  (let [{:keys [records]} @census
        receipt {:schema :wm/prospective-carry-receipt-v1
                 :status :not-applicable
                 :reason :want-selection-keeps-no-prospective-carry}]
    (doseq [l [:one :two]]
      (testing (str l)
        (let [d (get-in records [l :d-task-enactment])]
          (println "d-task" l "->" (pr-str (select-keys d [:status :kind :prospective-carry])))
          (is (= {:status :unavailable :kind :prospective-carry-not-applicable
                  :prospective-carry receipt}
                 (select-keys d [:status :kind :prospective-carry])))
          (is (not (contains? d :source))))))
    (is (nil? (get-in records [:held :d-task-enactment])))))

(deftest the-shared-focus-input-of-both-classifier-callers
  ;; terminal-run-ending-classification and the cohort-close
  ;; retain-run-ending! call both build the focus part here; no census click
  ;; reaches cohort close
  (let [want {:selection-boundary :outer-selection :action {:id "M-w#a"}}
        receipt {:schema :wm/focus-receipt-v1 :candidates []}
        judge {:selection-certificate {:focus-receipt receipt}}
        seen (atom {})
        note (fn [r k] (swap! seen update r (fnil conj #{}) k))]
    (is (= {:focus-receipt-absence {:status :not-applicable
                                    :reason choice-facts/want-selection-keeps-no-focus-receipt}}
           (focus-input (recording want note))))
    (is (= {} @seen) "a want decision's judge keys are not read")
    (is (= {:focus-receipt receipt} (focus-input judge)))
    (is (= {:focus-receipt nil} (focus-input {})))
    (is (= {:focus-receipt nil} (focus-input nil)))
    (is (contains? (focus-input (merge judge want)) :focus-receipt-absence)
        "a want decision with a stray certificate is still the want case")))

(deftest the-r20-decision-rows-on-the-three-clicks
  ;; part 3d: the rows the record keeps under :apparatus-certificates
  (let [{:keys [records]} @census]
    (doseq [l [:one :two :held]]
      (testing (str l)
        (let [rows (into {} (for [r (get-in records [l :apparatus-certificates :rows])
                                  :when (#{:precision :class-preference :strategic-focus} (:node r))]
                              [(:node r) r]))
              n (if (= :two l) 2 1)]
          (println "r20 rows" l "->" (pr-str (update-vals rows (juxt :verdict :reason :missing))))
          ;; re-pointed (R8 piece 5b): beta is now computed on every click
          ;; (F is not read at the choice); the row is still not recorded,
          ;; now because the want decision keeps no prior/posterior
          (is (= {:node :precision :verdict :not-recorded :missing [:beta-prior :prior :posterior]
                  :reason :want-precision-distributions-not-kept}
                 (dissoc (:precision rows) :checked)))
          (is (= [:beta] (get-in rows [:precision :checked :source])))
          (is (= {:value 1.25 :status :r20-computed
                  :habit runner/want-uniform-habit
                  :f-term {:status :not-applicable :reason :f-common-at-choice
                           :lean "DarkTower.WarMachine.WantFCommon/precisionTerm_eq_zero"}}
                 (dissoc (get-in rows [:precision :checked :carry]) :menu)))
          (is (= n (count (get-in rows [:precision :checked :carry :menu :policy-ids]))))
          (is (= {:node :class-preference :verdict :not-recorded :missing [:class-preference]
                  :reason :want-class-preference-not-kept}
                 (dissoc (:class-preference rows) :checked)))
          (is (= [:want-selection/scored-menu :score-law]
                 (get-in rows [:class-preference :checked :source])))
          (is (= :futon2.aif.want-cascade-acceptance/score
                 (get-in rows [:class-preference :checked :score-law :scorer])))
          (is (= {:node :strategic-focus :verdict :not-recorded
                  :missing [:previous-focus :focus :scored-class]
                  :reason :want-selection-keeps-no-focus-receipt}
                 (:strategic-focus rows)))
          (is (false? (get-in records [l :apparatus-certificates :certified?]))))))))

(deftest the-want-receipt-on-the-three-clicks
  ;; part 3c: the receipt the record keeps beside its decision (part 3a)
  (let [{:keys [records]} @census
        r6 {:one {:node :R6 :status :bypassed :because :singleton-admissible-candidate
                  :evidence {:candidate-count 1 :policy-count 1 :choice :want-selection
                             :candidate {:id "M-test#c-882df47f8b1c" :target "M-test"}}}
            :two {:node :R6 :status :present
                  :evidence {:candidate-count 2 :policy-count 2 :choice :want-selection}}}
        r6 (assoc r6 :held (:one r6))
        rest-of {:R13 {:node :R13 :status :not-applicable
                       :reason :want-policy-is-one-co-application-no-horizon}
                 ;; re-pointed (R8 piece 5b): beta is computed on every click
                 :R14 {:node :R14 :status :present
                       :evidence {:beta 1.25 :beta-status :r20-computed
                                  :habit :uniform :choice :want-selection}}
                 :CTAU-CLASS {:node :CTAU-CLASS :status :refused
                              :reason :want-class-preference-not-kept}}]
    (doseq [l [:one :two :held]]
      (testing (str l)
        (let [r (:loop-node-exercise (records l))]
          (println "want receipt" l "->" (pr-str (select-keys r [:status :counts])))
          (is (= (assoc rest-of :R6 (r6 l))
                 (update-in (:by-node r) [:R14 :evidence] dissoc :menu-sha256)))
          (is (= (some #(when (= :precision (:node %))
                          (get-in % [:checked :carry :menu :menu-sha256]))
                       (get-in records [l :apparatus-certificates :rows]))
                 (get-in r [:by-node :R14 :evidence :menu-sha256]))
              "R14 names the beta's own menu")
          (is (re-matches #"[0-9a-f]{64}" (str (get-in r [:by-node :R14 :evidence :menu-sha256]))))
          (is (= (if (= :two l)
                   {:present 2 :bypassed 0 :refused 1 :not-applicable 1}
                   {:present 1 :bypassed 1 :refused 1 :not-applicable 1})
                 (:counts r)))
          (is (= :incomplete (:status r)))
          (is (nil? (get-in records [l :decision :selection-certificate]))))))))

(deftest no-reader-of-nil-is-added
  (let [n (count (filter #(= :reads-nil (:mark %)) (vals readers)))]
    (is (<= n reads-nil-ceiling)
        (str n " :reads-nil readers; the ceiling is " reads-nil-ceiling
             " and may only go down"))
    (is (every? :packet (filter #(= :reads-nil (:mark %)) (vals readers)))
        "every :reads-nil reader names the packet that will change it")
    (is (every? #{:names-the-want-case :carrier :reads-nil} (map :mark (vals readers))))))

;; ---------------------------------------------------------------------------
;; Bad cases

(defn injected-reader
  "Bad case 1: a read of :selection-law put on the click path."
  [decision]
  (:selection-law decision))

(deftest bad-case-an-unlisted-reader-fails-the-census
  (let [chosen-summary runner/chosen-summary
        {:keys [observed]}
        (with-redefs [runner/chosen-summary (fn [d] (injected-reader d) (chosen-summary d))]
          (run-census [[:one ready nil]]))
        listed-for-one (into {} (for [[r e] readers :when (contains? (:clicks e) :one)]
                                  [r (assoc e :clicks #{:one})]))
        m (mismatch observed listed-for-one)]
    (println "bad case 1 ->" (mismatch-message m))
    (is (= [(str this-ns "/injected-reader")] (keys (:unlisted m))))
    (is (empty? (:not-reading m)))))

(deftest bad-case-a-reader-removed-from-the-list-fails-the-census
  (let [{:keys [observed]} @census
        r "futon2.aif.full-loop-runner/persist-run-record!"
        m (mismatch observed (dissoc readers r))]
    (println "bad case 2 ->" (mismatch-message m))
    (is (= [r] (keys (:unlisted m))))))

(deftest bad-case-a-listed-reader-that-does-not-read-fails-the-census
  (let [{:keys [observed]} @census
        r "futon2.aif.choice-facts/facts"
        m (mismatch observed (assoc readers r {:keys #{:selection-law} :clicks all-clicks
                                               :mark :carrier}))]
    (println "bad case 3 ->" (mismatch-message m))
    (is (= [r] (:not-reading m)))))

;; ---------------------------------------------------------------------------
;; Record side

(defn record-readers
  "The readers of :selection-law or :selection-certificate of RECORD's
  :decision while (F record) runs: {reader #{keys}}. For later packets'
  record readers, which the click census cannot see."
  [record f]
  (let [seen (atom {})
        note (fn [r k] (swap! seen update r (fnil conj #{}) k))]
    (f (update record :decision recording note))
    @seen))

(defn reads-old-candidates
  "A record reader that reads the judge's certificate."
  [record]
  (get-in record [:decision :selection-certificate :candidates]))

(def ^:private why-it-won (comp :why-it-won @#'wm-report-card/cascade-section))

(def record-reads
  "What the record readers parts 2a-2c moved read of the judge's keys on a
  want record (the one- and two-policy click records). Each reads before
  taking its want branch; none of the nils reaches its want answer."
  {;; reads none
   :record-facts {}
   ;; selected-g-decomposition reads [:decision :selection-certificate
   ;; :scoring] and enacted-action reads [:selection-certificate :candidates]
   ;; then [:selection-law :per-policy-argmax]: all nil, bound to `selected`,
   ;; `scoring` and `matches`, which the want branch (taken on record-facts)
   ;; does not use
   :terminal-g-row {"futon2.aif.cascade-selection/enacted-action"
                    #{:selection-law :selection-certificate}
                    "futon2.aif.wm.terminal-receipt/selected-g-decomposition"
                    #{:selection-certificate}}
   ;; want-facts first asks choice-facts/facts of the record's :decision (no
   ;; :selection-boundary on a record), whose judge-decision? finds both nil;
   ;; facts is then a named absence and want-facts falls to record-facts
   :narrative-candidate-rows {"futon2.aif.choice-facts/judge-decision?"
                              #{:selection-law :selection-certificate}}
   ;; cascade-section binds cert nil (candidates [], selected nil) before
   ;; :why-it-won takes its want branch; the nil `selected` is what
   ;; :document reads (the check's misfiled report-card :document)
   :report-card-why-it-won {"wm-report-card/cascade-section" #{:selection-certificate}}})

(deftest record-readers-moved-in-parts-2a-to-2c
  (let [{:keys [records]} @census]
    (doseq [l [:one :two]]
      (testing (str l)
        (let [record (records l)
              seen (into (sorted-map)
                         (for [[n f] [[:record-facts choice-facts/record-facts]
                                      [:terminal-g-row terminal-receipt/selected-g-decomposition]
                                      [:narrative-candidate-rows
                                       #(narrative/candidate-rows {:record % :record-path "r"})]
                                      [:report-card-why-it-won why-it-won]
                                      [:reads-old-candidates reads-old-candidates]]]
                           [n (record-readers record f)]))]
          (println "record side" l "->" (pr-str seen))
          (is (= :want-selection (:choice (choice-facts/record-facts record))))
          (is (= {(str this-ns "/reads-old-candidates") #{:selection-certificate}}
                 (:reads-old-candidates seen))
              "the helper sees a reader of the old keys")
          (is (= {} (:record-facts seen)) "record-facts reads no key of the judge's on a want record")
          (is (= record-reads (dissoc seen :reads-old-candidates))))))))
