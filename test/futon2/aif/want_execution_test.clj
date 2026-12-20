(ns futon2.aif.want-execution-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.mission-hole-wants :as mhw]
            [futon2.aif.occurrence-square-registry :as square-registry]
            [futon2.aif.row-id :as row-id]
            [futon2.aif.selected-mission-contract :as mission-contract]
            [futon2.aif.want-execution :as sut]
            [futon2.aif.want-reading-policies :as reading-policies]
            [futon2.aif.want-recruitment-reading :as recruitment]
            [futon2.aif.wm.executable-cascade :as executable]
            [futon2.aif.wm.selection-cascade-identity :as selection-identity]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.token-outcome :as token-outcome]
            [futon2.aif.cascade-revision :as cascade-revision]
            [futon2.aif.cascade-habit-store :as habit-store]
            [futon2.aif.cascade-habit-reinforcement :as habit-reinforcement])
  (:import [java.time Instant]))

(def mission-text "# M-test\n\n- [ ] serve this want\n")
(def target "M-test")
(def patterns ["test/one" "test/two"])

(defn- temp-dir [name]
  (.toFile (java.nio.file.Files/createTempDirectory
            name (make-array java.nio.file.attribute.FileAttribute 0))))

(defn- pattern-text [id]
  (str "@flexiarg " id "\n@title " id "\n! conclusion: test\n"
       "  + IF: the mission is open\n"
       "  + HOWEVER: evidence is incomplete\n"
       "  + THEN: test the regularity\n"
       "  + BECAUSE: testing resolves it\n"))

(defn- fixture []
  (let [root (temp-dir "want-execution-")
        library (io/file root "library")
        proposals (io/file root "proposals")
        mission (io/file root "M-test.md")
        script (io/file root "because_search.py")]
    (.mkdirs proposals)
    (spit mission mission-text)
    (spit script "# stub\n")
    (doseq [p patterns]
      (let [f (io/file library (str p ".flexiarg"))]
        (.mkdirs (.getParentFile f))
        (spit f (pattern-text p))))
    {:root root :library library :proposals proposals :mission mission :script script
     :readings (io/file root "readings") :squares (io/file root "squares")
     :manifests (io/file root "manifests")}))

(defn- record [served?]
  {:schema :wm/want-recruitment-v1 :target target
   :mission-sha256 (identity/sha256 (.getBytes mission-text "UTF-8"))
   :library-commit "fixture"
   :wants [{:row 3 :row-id (row-id/row-id target "- [ ] serve this want")
            :recruited
            (if served?
              (mapv (fn [p] {:pattern p :relation "explains-why-open"
                             :judgement "strong" :because "testing resolves it"
                             :why "open" :test "run it"}) patterns)
              [])}]})

(defn- manifest [served?]
  {:manifest {:record (record served?)
              :candidates {(row-id/row-id target "- [ ] serve this want") (mapv (fn [p] {:pattern p :pool "library"
                                            :because "testing resolves it"}) patterns)}}})

(defn- answer-fn
  ([] (answer-fn nil))
  ([before-answer]
   (fn [request]
     (when before-answer (before-answer))
     (let [{:keys [target analysis-digest occurrences]} request]
       {:schema "wm/occurrence-square-maps-v2" :target target
        :analysis_digest analysis-digest
        :entries
        (mapv (fn [{:keys [occurrence-id]}]
                {:occurrence_id occurrence-id
                 :I1 {:element "open mission" :source "mission row"}
                 :I2 {:element "incomplete evidence" :source "mission row"}
                 :G {:element "testing regularity" :source "pattern ground"}
                 :B {:element "resolved want" :source "pattern then"}})
              occurrences)}))))

(defn- opts [f]
  {:run-id "run-1" :mission-id target :mission-text mission-text
   :source-path (str (:mission f)) :library-commit "fixture"
   :library-root (:library f) :proposal-dirs [(:proposals f)]
   :manifest-dir (:manifests f) :proposals-dir (:proposals f)
   :target-reading-root (:readings f) :occurrence-square-root (:squares f)
   :search {:script (:script f) :library-root (:library f)
            :proposal-dirs [(:proposals f)]}
   :answer-fn (answer-fn) :author "test-author" :test-history {}
   :clock (constantly (Instant/parse "2026-12-05T12:00:01Z"))})

(def selection {:id "selection-1" :run-id "run-1"
                :completed-at "2026-12-05T12:00:00Z"})

(defn- run-pipeline [f served? & [overrides]]
  (with-redefs [recruitment/read-recruitment! (fn [_] (manifest served?))]
    (sut/after-selection (merge (opts f) overrides) selection)))

(deftest happy-path-builds-and-verifies-one-canonical-entry
  (let [f (fixture) result (run-pipeline f true) entry (:entry result)
        verification (selection-identity/verify-selected-identity
                      {:action (:action entry)} [entry])]
    (is (nil? (:refusal result)) (pr-str result))
    (is (= :certified (:status (executable/validate-cascade
                                (:canonical-cascade entry)))))
    (is (= :verified (:status verification)))
    (is (seq (:planning-entries result)))
    (is (every? #(re-matches #"[0-9a-f]{64}"
                             (get-in % [:canonical-cascade :digest]))
                (:planning-entries result)))
    (is (= (get-in entry [:canonical-cascade :digest])
           (get-in entry [:action :cascade-digest])))
    (is (re-matches #"[0-9a-f]{64}" (get-in entry [:reading-pin :excerpt-digest]))
        "entry uses the published whole-text reading pin")
    (is (= 2 (count (get-in entry [:canonical-cascade :structural :nodes]))))
    (is (= 1 (count (get-in entry [:canonical-cascade :structural
                                    :reading-order-edges])))
        "two patterns on one row have only one descriptive precedes join")
    (is (empty? (get-in entry [:canonical-cascade :structural :gluing])))))

(deftest the-entry-carries-the-mission-source-want-contract
  ;; PC-R2' (b1) route 2: construction's pre-author guard refuses a mission
  ;; action with no :want; the want path attaches the contract read from the
  ;; selected text itself
  (let [f (fixture) action (get-in (run-pipeline f true) [:entry :action])
        contract (mission-contract/source-contract nil target (str (:mission f)) mission-text)]
    (is (= 1 (count (:want contract))) "the fixture mission states one open want")
    (is (= (:want contract) (:want action)))
    (is (= (:observation-locators contract) (:observation-locators action)))
    (is (= action (mission-contract/require-before-author! action))
        "the guard admits the entry after-selection binds")))

(deftest head-excerpt-digest-is-reading-unavailable
  (let [f (fixture)
        original @#'sut/authoring-judgement
        bad (identity/sha256 (.getBytes "- [ ] serve this want" "UTF-8"))]
    (with-redefs-fn {#'recruitment/read-recruitment! (fn [_] (manifest true))
                     #'sut/authoring-judgement (fn [t _ a] (original t bad a))}
      #(is (= :occurrence-square-reading-unavailable
              (get-in (sut/after-selection (opts f) selection) [:refusal :kind]))))))

(deftest changed-pattern-after-reading-is-refused-before-entry
  (let [f (fixture) changed (io/file (:library f) "test/one.flexiarg")
        result (run-pipeline f true {:answer-fn (answer-fn #(spit changed
                                                                 (str (pattern-text "test/one") "\nchanged")))})]
    (is (= :occurrence-square-publication-invalid
           (get-in result [:refusal :kind])))
    ;; the registry's own refusal, wrapped by repair! then by after-selection
    (is (some #(= :pattern-bytes-pin-mismatch (:kind %))
              (get-in result [:refusal :detail :detail :defects]))
        (pr-str (:refusal result)))
    (is (nil? (:entry result)))))

(defn- counting-answer-fn [calls]
  (let [answer (answer-fn)]
    (fn [request] (swap! calls inc) (answer request))))

(defn- square-files [f]
  (vec (sort (map #(.getName %) (filter #(.isFile %) (file-seq (:squares f)))))))

(deftest a-pattern-edited-between-clicks-is-re-pinned-and-re-authored
  ;; OPTIONS-wm "a pattern edited between two want clicks", choice (a): the
  ;; second click republishes the reading over the current bytes (a new
  ;; analysis digest), contacts the author again and publishes a second
  ;; square record; nothing is refused
  (let [f (fixture) calls (atom 0)
        first-run (run-pipeline f true {:answer-fn (counting-answer-fn calls)})
        _ (is (some? (:entry first-run)) (pr-str (:refusal first-run)))
        _ (is (= 1 @calls))
        _ (spit (io/file (:library f) "test/one.flexiarg")
                (str (pattern-text "test/one") "x"))
        second-run (run-pipeline f true {:answer-fn (counting-answer-fn calls)})]
    (is (some? (:entry second-run)) (pr-str (:refusal second-run)))
    (is (= 2 @calls) "the author is contacted again")
    (is (= 2 (count (square-files f))))
    (is (not= (get-in first-run [:entry :reading-pin :analysis-digest])
              (get-in second-run [:entry :reading-pin :analysis-digest]))))
  ;; control: without an edit the second click still contacts the author,
  ;; and republishes the one record under the same analysis digest
  (let [f (fixture) calls (atom 0)
        first-run (run-pipeline f true {:answer-fn (counting-answer-fn calls)})
        second-run (run-pipeline f true {:answer-fn (counting-answer-fn calls)})]
    (is (some? (:entry second-run)) (pr-str (:refusal second-run)))
    (is (= 2 @calls))
    (is (= 1 (count (square-files f))))
    (is (= (get-in first-run [:entry :reading-pin :analysis-digest])
           (get-in second-run [:entry :reading-pin :analysis-digest])))))

(deftest a-pattern-changed-after-square-publish-is-refused-at-current
  ;; within one after-selection call: the bytes change after repair! has
  ;; published the square record and before registry/current reads it back;
  ;; current's validate-record refuses the pin and no entry is built
  (let [f (fixture) calls (atom 0)
        changed (io/file (:library f) "test/one.flexiarg")
        real-publish square-registry/publish!
        result (with-redefs [square-registry/publish!
                             (fn [& args]
                               (let [out (apply real-publish args)]
                                 (spit changed (str (pattern-text "test/one") "x"))
                                 out))]
                 (run-pipeline f true {:answer-fn (counting-answer-fn calls)}))]
    (is (= :occurrence-squares-invalid (get-in result [:refusal :kind]))
        (pr-str (:refusal result)))
    (is (some #(= :pattern-bytes-pin-mismatch (:kind %))
              (get-in result [:refusal :detail :defects])))
    (is (= 1 @calls))
    (is (nil? (:entry result)))))

(deftest recruitment-must-follow-selection
  (let [f (fixture)
        result (run-pipeline f true {:clock (constantly (Instant/parse
                                                        "2026-12-05T11:59:59Z"))})]
    (is (= :recruitment-before-selection (get-in result [:refusal :kind])))))

(deftest selection-must-belong-to-the-run
  (let [f (fixture)
        result (with-redefs [recruitment/read-recruitment! (fn [_] (manifest true))]
                 (sut/after-selection (opts f) (assoc selection :run-id "run-elsewhere")))]
    (is (= :selection-from-another-run (get-in result [:refusal :kind])))))

(deftest no-served-want-is-typed
  (let [f (fixture) result (run-pipeline f false)]
    (is (= :no-want-served (get-in result [:refusal :kind])))))

(deftest reader-handoff-failure-is-not-an-empty-want-reading
  (let [f (fixture)
        failed-reading
        {:status :ok
         :path "/probe/recruitment-reader-failed.edn"
         :sha256 "reader-failed-sha"
         :manifest
         {:schema :wm/want-recruitment-manifest-v1
          :record (assoc (record false) :wants [])
          :statements {:status :absent
                       :reason :reader-handoff-refused
                       :readings [{:job-id "reader-job"
                                   :status :absent
                                   :reason :reader-handoff-refused
                                   :raw-reply-sha256 "reply-sha"}]}
          :candidates {:status :absent :reason :no-statement}
          :judgement {:status :absent :reason :no-statement}
          :reader {:seat "猴-1" :job-ids ["reader-job"]
                   :prompt-sha256s {:statements "prompt-sha"}}}}
        result (with-redefs [recruitment/read-recruitment! (constantly failed-reading)]
                 (sut/after-selection (opts f) selection))]
    (is (= {:kind :want-recruitment-unavailable
            :stage :statements
            :reason :reader-handoff-refused}
           (:refusal result)))
    (is (not= :no-want-served (get-in result [:refusal :kind])))
    (is (= {:path "/probe/recruitment-reader-failed.edn"
            :sha256 "reader-failed-sha"}
           (get-in result [:recruitment :manifest])))))

(deftest a-want-without-a-row-id-is-refused-under-its-own-kind
  ;; item 21 slice 6a: want-reading-policies refuses :row-id-absent before
  ;; any cascade; after-selection passes it on under that kind, not folded
  ;; into :no-want-served
  (let [f (fixture)
        result (with-redefs [recruitment/read-recruitment!
                             (fn [_] (update-in (manifest true) [:manifest :record :wants 0]
                                                dissoc :row-id))]
                 (sut/after-selection (opts f) selection))]
    (is (= :row-id-absent (get-in result [:refusal :kind])))
    (is (= [3] (get-in result [:refusal :rows])))))

(deftest only-the-policys-rows-become-occurrences
  ;; The same pattern recruited on rows 3 and 5; a policy arranging row 3 only
  ;; must not pick up the row-5 occurrence.
  (let [published {:analysis
                   {:sentences
                    [{:id "M-x#r3" :fragments [{:start 0 :end 4
                                               :pattern_refs [{:id "test/one" :status "candidate"}]}]}
                     {:id "M-x#r5" :fragments [{:start 5 :end 9
                                               :pattern_refs [{:id "test/one" :status "candidate"}]}]}]}}
        squares {:entries {["test/one" 0] {:square :s3} ["test/one" 1] {:square :s5}}}
        nodes (#'sut/occurrence-nodes {:nodes [{:row 3 :row-id "M-x#r3" :pattern "test/one"}]} published squares)]
    (is (= [["test/one" 0]] (mapv :occurrence-id nodes)))
    (is (= [:s3] (mapv :blend-square nodes)))))

;; item 26 slice A: the hole id of each selected row rides beside the entry,
;; never in its action

(def ^:private two-row-text "# M-test\n\n- [ ] serve this want\n- [ ] serve that want\n")

(defn- two-row-manifest
  "Both rows recruit the same patterns, so they form one cascade; only the
  first row's want carries the hole id its checkbox has today."
  []
  (let [rows (mhw/checkbox-rows target two-row-text)
        [this that] rows
        want (fn [row]
               {:row (:line row) :text (:text row)
                :row-id (row-id/row-id target (:text row))
                :recruited (mapv (fn [p] {:pattern p :relation "explains-why-open"
                                          :judgement "strong" :because "testing resolves it"
                                          :why "open" :test "run it"}) patterns)})]
    {:rows rows
     :manifest
     {:manifest
      {:record {:schema :wm/want-recruitment-v1 :target target
                :mission-sha256 (identity/sha256 (.getBytes two-row-text "UTF-8"))
                :library-commit "fixture"
                :wants [(assoc (want this) :hole-id (:id this)) (want that)]}
       :candidates (into {} (for [row [this that]]
                              [(row-id/row-id target (:text row))
                               (mapv (fn [p] {:pattern p :pool "library"
                                              :because "testing resolves it"}) patterns)]))}}}))

(deftest want-holes-names-only-rows-whose-record-want-has-a-hole-id
  (let [{:keys [rows manifest]} (two-row-manifest)
        [this that] rows
        record (get-in manifest [:manifest :record])
        this-id (row-id/row-id target (:text this))
        that-id (row-id/row-id target (:text that))]
    (is (= {this-id (:id this)} (sut/want-holes record [this-id that-id]))
        "the row without :hole-id has no entry, and none is made up for it")
    (is (string? (:id this)) "stored as the record holds it, not as a token")
    (is (= {} (sut/want-holes record [])))))

(deftest a-selected-cascade-over-two-rows-carries-one-hole-id-beside-the-action
  (let [f (fixture)
        _ (spit (:mission f) two-row-text)
        {:keys [rows manifest]} (two-row-manifest)
        [this that] rows
        result (with-redefs [recruitment/read-recruitment! (fn [_] manifest)]
                 (sut/after-selection (assoc (opts f) :mission-text two-row-text) selection))
        action (get-in result [:entry :action])]
    (is (nil? (:refusal result)) (pr-str (:refusal result)))
    (is (= (sort [(row-id/row-id target (:text this)) (row-id/row-id target (:text that))])
           (:wants action))
        "the selected cascade holds both rows")
    (is (= {(row-id/row-id target (:text this)) (:id this)} (:want-holes result)))
    (is (not (contains? action :want-holes))
        "the action, whose digest the occurrence and the baseline keep, is unchanged")))

;; item 26 slice B: the close class from the selected rows' observation

(def ^:private three-row-text
  "# M-test\n\n- [ ] serve this want\n- [ ] serve that want\n- [ ] serve another want\n")

(defn- close-case
  "Three mission rows; each id and token is computed from the text. OBSERVED
  maps a row index to [before after] (nil drops the row from the receipt)."
  [observed]
  (let [rows (mhw/checkbox-rows target three-row-text)
        ids (mapv #(row-id/row-id target (:text %)) rows)
        holes (into {} (map (fn [r row] [r (:id row)]) ids rows))
        receipt {:status :admitted
                 :rows (vec (for [[i row] (map-indexed vector rows)
                                  :let [[b a] (get observed i [false false])]
                                  :when (contains? observed i)]
                              {:token [target (mhw/want-token row)]
                               :before {:observed b} :after {:observed a}}))}]
    {:rows rows :ids ids :holes holes :receipt receipt}))

(deftest want-close-grants-when-every-selected-row-went-false-to-true
  (let [{:keys [ids holes receipt]} (close-case {0 [false true] 1 [false true] 2 [false false]})
        out (sut/want-close-class [(ids 0) (ids 1)] holes receipt)]
    (is (= {:class :grounded-change :reason nil :rows [(ids 0) (ids 1)]} out))))

(deftest want-close-an-unselected-row-false-after-does-not-block
  (let [{:keys [ids holes receipt]} (close-case {0 [false true] 1 [false false] 2 [false false]})]
    (is (= :grounded-change (:class (sut/want-close-class [(ids 0)] holes receipt))))))

(deftest want-close-refused-projection-keeps-its-refusal
  (let [{:keys [ids holes]} (close-case {0 [false true]})
        refused {:status :refused :reason :before-authority-mismatch :details {:k 1}}]
    (is (= {:class :grounded-progress :reason :mission-observation-not-admitted
            :rows [(ids 0)]
            :refusal {:status :refused :reason :before-authority-mismatch :details {:k 1}}}
           (sut/want-close-class [(ids 0)] holes refused)))
    (is (= {:status :absent} (:refusal (sut/want-close-class [(ids 0)] holes nil))))))

(deftest want-close-a-selected-row-without-a-hole-id
  (let [{:keys [ids holes receipt]} (close-case {0 [false true] 1 [false true]})
        out (sut/want-close-class [(ids 0) (ids 1)] (dissoc holes (ids 1)) receipt)]
    (is (= [:grounded-progress :selected-row-without-hole-id [(ids 1)]]
           ((juxt :class :reason :rows) out))
        "the other row's true observation is not borrowed for it")))

(deftest want-close-a-hole-id-with-no-projection-row
  (let [{:keys [ids holes receipt]} (close-case {0 [false true]})
        out (sut/want-close-class [(ids 0) (ids 1)] holes receipt)]
    (is (= [:grounded-progress :selected-row-not-observed [(ids 1)]]
           ((juxt :class :reason :rows) out)))))

(deftest want-close-a-selected-row-true-before
  (let [{:keys [ids holes receipt]} (close-case {0 [true true] 1 [false true]})
        out (sut/want-close-class [(ids 0) (ids 1)] holes receipt)]
    (is (= [:grounded-progress :selected-row-true-before [(ids 0)]]
           ((juxt :class :reason :rows) out)))))

(deftest want-close-a-selected-row-false-after
  (let [{:keys [ids holes receipt]} (close-case {0 [false true] 1 [false false]})
        out (sut/want-close-class [(ids 0) (ids 1)] holes receipt)]
    (is (= [:grounded-progress :selected-row-not-true-after [(ids 1)]]
           ((juxt :class :reason :rows) out)))))

(deftest want-close-no-selected-rows-is-not-a-grant
  (let [{:keys [holes receipt]} (close-case {0 [false true]})]
    (is (= {:class :grounded-progress :reason :no-selected-rows :rows []}
           (sut/want-close-class [] holes receipt)))))

;; ticket preparation (claude-11's E-kimi-task-655 ruling, build-2 seam
;; 845b6da89): a row without a hole id whose want is declared at one locator
;; is credited by the mission-observation row naming that want at that
;; locator

(def ^:private prep-want [target "recomputable on every run"])
(def ^:private prep-locator
  {:class :C3 :check :C3 :path "holes/labs/wm-contract/x/p1.edn"
   :repo "futon2" :sha "abc123"})
(def ^:private prep-row-id (row-id/row-id target (pr-str prep-want)))
(def ^:private prep-lookup {prep-row-id {:want prep-want :locator prep-locator}})

(defn- prep-close-case
  "An admitted mission-observation receipt over ticket-preparation rows;
  each entry is {:want W :locator L :before B :after A}."
  [rows]
  {:status :admitted
   :rows (mapv (fn [{:keys [want locator before after]}]
                 {:token want
                  :before {:observed before :locator locator}
                  :after {:observed after}})
               rows)})

(deftest want-close-ticket-preparation-false-to-true-at-the-declared-locator
  (let [receipt (prep-close-case [{:want prep-want :locator prep-locator
                                   :before false :after true}])
        out (sut/want-close-class [prep-row-id] {} prep-lookup receipt)]
    (is (= {:class :grounded-change :reason nil :rows [prep-row-id]} out)
        "the declared want observed false -> true at its locator is credited")))

(deftest want-close-ticket-preparation-same-want-at-a-different-locator
  (let [other (assoc prep-locator :path "holes/labs/wm-contract/x/other.edn")
        receipt (prep-close-case [{:want prep-want :locator other
                                   :before false :after true}])
        out (sut/want-close-class [prep-row-id] {} prep-lookup receipt)]
    (is (= [:grounded-progress :selected-row-not-observed [prep-row-id]]
           ((juxt :class :reason :rows) out))
        "the same want token at another locator is not this claim")
    (let [two (prep-close-case [{:want prep-want :locator prep-locator
                                 :before false :after true}
                                {:want prep-want :locator prep-locator
                                 :before false :after true}])]
      (is (= [:grounded-progress :selected-row-not-observed [prep-row-id]]
             ((juxt :class :reason :rows)
              (sut/want-close-class [prep-row-id] {} prep-lookup two)))
          "two matching rows are not exactly one"))))

(deftest want-close-a-non-ticket-row-without-a-hole-id-is-unchanged
  (let [{:keys [ids holes receipt]} (close-case {0 [false true]})
        out (sut/want-close-class [(ids 0)] (dissoc holes (ids 0)) {} receipt)]
    (is (= [:grounded-progress :selected-row-without-hole-id [(ids 0)]]
           ((juxt :class :reason :rows) out)))))

(deftest want-close-ticket-preparation-row-true-before
  (let [receipt (prep-close-case [{:want prep-want :locator prep-locator
                                   :before true :after true}])
        out (sut/want-close-class [prep-row-id] {} prep-lookup receipt)]
    (is (= [:grounded-progress :selected-row-true-before [prep-row-id]]
           ((juxt :class :reason :rows) out)))))

;; B1 follow-up (OPTIONS-wm, "which record says a selected want was
;; reached", (ii)): a grant stands only when the close-time accounting
;; classes every selected row :reached

(defn- accounting
  "A :verified selected-want-outcome receipt over CLASSES, a row index ->
  classification map; each :want is the row's [target token]."
  [rows classes]
  {:schema :wm/selected-want-outcome-v1 :status :verified :target target
   :outcomes (vec (for [[i class] (sort classes)]
                    {:target target :want [target (mhw/want-token (rows i))]
                     :classification class}))})

(deftest want-accounting-grants-when-every-selected-row-is-reached
  (let [{:keys [rows ids holes receipt]} (close-case {0 [false true] 1 [false true]})
        close (sut/want-close-class [(ids 0) (ids 1)] holes receipt)
        out (sut/want-close-accounting close [(ids 0) (ids 1)] holes
                                       (accounting rows {0 :reached 1 :reached}))]
    (is (= :grounded-change (:class close)))
    (is (= close out) "the grant is returned unchanged")))

(deftest want-accounting-a-checkbox-only-row-is-progress
  (let [{:keys [rows ids holes receipt]} (close-case {0 [false true] 1 [false true]})
        close (sut/want-close-class [(ids 0) (ids 1)] holes receipt)
        out (sut/want-close-accounting close [(ids 0) (ids 1)] holes
                                       (accounting rows {0 :reached 1 :checkbox-only}))]
    (is (= {:class :grounded-progress :reason :selected-row-not-reached
            :rows [(ids 1)] :accounting {(ids 1) :checkbox-only}}
           out))))

(deftest want-accounting-a-selected-row-with-no-accounting-row-is-absent
  (let [{:keys [rows ids holes receipt]} (close-case {0 [false true] 1 [false true]})
        close (sut/want-close-class [(ids 0) (ids 1)] holes receipt)
        out (sut/want-close-accounting close [(ids 0) (ids 1)] holes
                                       (accounting rows {0 :reached}))]
    (is (= {:class :grounded-progress :reason :selected-row-not-reached
            :rows [(ids 1)] :accounting {(ids 1) :absent}}
           out))))

(deftest want-accounting-absent-or-unverified-is-not-a-grant
  (let [{:keys [ids holes receipt]} (close-case {0 [false true]})
        close (sut/want-close-class [(ids 0)] holes receipt)
        base {:class :grounded-progress :reason :accounting-not-available
              :rows [(ids 0)]}]
    (is (= (assoc base :missing {:status :absent :reason :absent})
           (sut/want-close-accounting close [(ids 0)] holes nil)))
    (is (= (assoc base :missing {:status :absent :reason :not-a-mission-close})
           (sut/want-close-accounting close [(ids 0)] holes
                                      {:absent :not-a-mission-close})))
    (is (= (assoc base :missing {:status :refused
                                 :reason :selected-want-census-mismatch})
           (sut/want-close-accounting close [(ids 0)] holes
                                      {:status :refused
                                       :reason :selected-want-census-mismatch})))
    (is (= (assoc base :missing {:status :absent :reason :absent})
           (sut/want-close-accounting close [(ids 0)] holes {:outcomes []}))
        "a map with no :status is not :verified; absence is written")))

(deftest want-accounting-an-unselected-untouched-want-does-not-block
  (let [{:keys [rows ids holes receipt]} (close-case {0 [false true] 2 [false false]})
        close (sut/want-close-class [(ids 0)] holes receipt)]
    (is (= close (sut/want-close-accounting
                  close [(ids 0)] holes
                  (accounting rows {0 :reached 2 :untouched}))))))

(deftest want-accounting-leaves-a-non-grant-unchanged
  (let [{:keys [rows ids holes receipt]} (close-case {0 [false true] 1 [false false]})
        close (sut/want-close-class [(ids 0) (ids 1)] holes receipt)]
    (is (= :selected-row-not-true-after (:reason close)))
    (is (= close (sut/want-close-accounting close [(ids 0) (ids 1)] holes nil)))
    (is (= close (sut/want-close-accounting
                  close [(ids 0) (ids 1)] holes
                  (accounting rows {0 :checkbox-only 1 :untouched}))))))

;; ticket build 3b (claude-11's ruling): the ticket preparation row's
;; accounting outcome is found by the same ticket-row lookup the close uses,
;; the outcome's :want at its measurement's :declared-locator

(defn- prep-accounting
  "A :verified selected-want-outcome receipt with one outcome for PREP-WANT,
  declared at LOCATOR and classed CLASS."
  [locator class]
  {:schema :wm/selected-want-outcome-v1 :status :verified :target target
   :outcomes [{:target target :want prep-want
               :after {:observed true
                       :measurement {:token prep-want
                                     :declared-locator locator}}
               :classification class}]})

(def ^:private prep-grant
  (sut/want-close-class [prep-row-id] {} prep-lookup
                        (prep-close-case [{:want prep-want :locator prep-locator
                                           :before false :after true}])))

(deftest want-accounting-ticket-row-reached-at-its-declared-locator
  (is (= :grounded-change (:class prep-grant)))
  (is (= prep-grant
         (sut/want-close-accounting prep-grant [prep-row-id] {} prep-lookup
                                    (prep-accounting prep-locator :reached)))
      "the reached ticket row keeps the close's grant"))

(deftest want-accounting-ticket-row-at-another-locator-is-not-reached
  (let [other (assoc prep-locator :path "holes/labs/wm-contract/x/other.edn")]
    (is (= {:class :grounded-progress :reason :selected-row-not-reached
            :rows [prep-row-id] :accounting {prep-row-id :absent}}
           (sut/want-close-accounting prep-grant [prep-row-id] {} prep-lookup
                                      (prep-accounting other :reached)))
        "the same want reached at another locator is not this claim")
    (is (= {:class :grounded-progress :reason :selected-row-not-reached
            :rows [prep-row-id] :accounting {prep-row-id :absent}}
           (sut/want-close-accounting prep-grant [prep-row-id] {} nil
                                      (prep-accounting prep-locator :reached)))
        "without the ticket lookup a row with no hole id has no accounting row")))

(deftest want-accounting-ticket-row-absent-accounting-is-typed
  (is (= {:class :grounded-progress :reason :accounting-not-available
          :rows [prep-row-id]
          :missing {:status :absent :reason :not-a-mission-close}}
         (sut/want-close-accounting prep-grant [prep-row-id] {} prep-lookup
                                    {:absent :not-a-mission-close})))
  (is (= {:class :grounded-progress :reason :accounting-not-available
          :rows [prep-row-id] :missing {:status :absent :reason :absent}}
         (sut/want-close-accounting prep-grant [prep-row-id] {} prep-lookup nil))))

;; item 19 (b''): the want click's predicted chance beside what was observed

(def ^:private score {:acceptance-chance 3/4 :chance 17/40})

(deftest want-outcome-grant-copies-the-score-and-the-row
  (let [{:keys [ids holes receipt]} (close-case {0 [false true] 1 [false false]})]
    (is (= {:predicted {:acceptance-chance 3/4 :chance 17/40}
            :requested-outcome :grounded-change
            :class :grounded-change
            :rows [{:row-id (ids 0) :hole-id (get holes (ids 0))
                    :before false :after true}]}
           (sut/want-outcome-record [(ids 0)] score holes receipt
                                    :grounded-change :grounded-change)))))

(deftest want-outcome-a-row-without-a-hole-id-is-absent
  (let [{:keys [ids holes receipt]} (close-case {0 [false true] 1 [false true]})
        out (sut/want-outcome-record [(ids 0) (ids 1)] score (dissoc holes (ids 1))
                                     receipt :grounded-change :grounded-progress)]
    (is (= {:row-id (ids 1) :hole-id :absent :before :absent :after :absent}
           (second (:rows out)))
        "the other row's observation is not borrowed for it")
    (is (= [false true] ((juxt :before :after) (first (:rows out)))))))

(deftest want-outcome-a-hole-with-no-projection-row-is-absent
  (let [{:keys [ids holes receipt]} (close-case {0 [false true]})
        out (sut/want-outcome-record [(ids 0) (ids 1)] score holes receipt
                                     :grounded-change :grounded-progress)]
    (is (= {:row-id (ids 1) :hole-id (get holes (ids 1)) :before :absent :after :absent}
           (second (:rows out))))))

(deftest want-outcome-a-refused-projection-leaves-every-row-absent
  (let [{:keys [ids holes]} (close-case {0 [false true]})
        refused {:status :refused :reason :before-authority-mismatch
                 :rows [{:token [target "x"] :before {:observed false} :after {:observed true}}]}]
    (doseq [receipt [refused nil]]
      (is (= [{:row-id (ids 0) :hole-id (get holes (ids 0)) :before :absent :after :absent}]
             (:rows (sut/want-outcome-record [(ids 0)] score holes receipt
                                             :review-rejected :review-rejected)))))))

(deftest want-outcome-without-a-score-the-prediction-is-absent
  (let [{:keys [ids holes receipt]} (close-case {0 [false true]})]
    (doseq [s [nil {} {:chance 17/40} {:acceptance-chance nil :chance 17/40}]]
      (is (= {:status :absent}
             (:predicted (sut/want-outcome-record [(ids 0)] s holes receipt
                                                  :build-failed :build-failed)))))
    (is (= {:acceptance-chance 3/4 :chance :absent}
           (:predicted (sut/want-outcome-record [(ids 0)] {:acceptance-chance 3/4}
                                                holes receipt :build-failed :build-failed))))
    (is (= {:acceptance-chance 3/4 :chance :absent}
           (:predicted (sut/want-outcome-record [(ids 0)]
                                                {:acceptance-chance 3/4 :chance nil}
                                                holes receipt :build-failed :build-failed))))))

(deftest want-outcome-keeps-wants-order-and-both-outcomes
  (let [{:keys [ids holes receipt]} (close-case {0 [false true] 2 [true false]})
        out (sut/want-outcome-record [(ids 2) (ids 0)] score holes receipt
                                     :grounded-change :grounded-progress)]
    (is (= [(ids 2) (ids 0)] (mapv :row-id (:rows out))))
    (is (= [[true false] [false true]] (mapv (juxt :before :after) (:rows out))))
    (is (= [:grounded-change :grounded-progress]
           ((juxt :requested-outcome :class) out)))))

;; ---------------------------------------------------------------------------
;; item 18: an exact tie at the minimum G binds nothing

(def ^:private tie-text
  "# M-test\n\n- [ ] serve this want\n- [ ] serve that want\n- [ ] serve the third want\n")

(defn- tie-manifest
  "One pattern per row, disjoint, so each row is its own single-pattern
  cascade: with equal histories their G is exactly equal."
  [row-patterns]
  (let [rows (take (count row-patterns) (mhw/checkbox-rows target tie-text))
        want (fn [row p]
               {:row (:line row) :text (:text row)
                :row-id (row-id/row-id target (:text row))
                :recruited [{:pattern p :relation "explains-why-open"
                             :judgement "strong" :because "testing resolves it"
                             :why "open" :test "run it"}]})]
    {:manifest
     {:record {:schema :wm/want-recruitment-v1 :target target
               :mission-sha256 (identity/sha256 (.getBytes tie-text "UTF-8"))
               :library-commit "fixture"
               :wants (mapv want rows row-patterns)}
      :candidates (into {} (map (fn [row p]
                                  [(row-id/row-id target (:text row))
                                   [{:pattern p :pool "library" :because "testing resolves it"}]])
                                rows row-patterns))}}))

(defn- marked
  "MANIFEST as read-recruitment! returns it after writing the file (:status
  :ok :path :sha256), with marker values for the reader block and both
  stages' raw replies, so a test can see which of them a result keeps."
  [manifest]
  (-> manifest
      (assoc :status :ok :path "/probe/recruitment-SHAPROBE.edn" :sha256 "SHAPROBE")
      (assoc-in [:manifest :reader]
                {:seat "seat-PROBE" :job-ids ["job-PROBE-1" "job-PROBE-2"]
                 :prompt-sha256s {:statements "psha-PROBE-1" :judgement "psha-PROBE-2"}})
      (assoc-in [:manifest :statements]
                {:kept [] :dropped []
                 :readings [{:job-id "job-PROBE-1" :raw-reply-sha256 "rawsha-PROBE-1"}]
                 :raw-reply "raw-PROBE-1 text" :raw-reply-sha256 "rawsha-PROBE-1"})
      (assoc-in [:manifest :judgement]
                {:raw-reply "raw-PROBE-2 text" :raw-reply-sha256 "rawsha-PROBE-2"})))

(def ^:private marked-recruitment
  {:manifest {:path "/probe/recruitment-SHAPROBE.edn" :sha256 "SHAPROBE"}
   :reader {:seat "seat-PROBE" :job-ids ["job-PROBE-1" "job-PROBE-2"]
            :prompt-sha256s {:statements "psha-PROBE-1" :judgement "psha-PROBE-2"}}
   :reply-sha256s {:statements [{:job-id "job-PROBE-1" :raw-reply-sha256 "rawsha-PROBE-1"}]
                   :judgement "rawsha-PROBE-2"}})

(defn- tie-run [row-patterns history & {:keys [wrap-policies answer-fn fixture-dir wrap-manifest]}]
  (let [f (or fixture-dir (fixture))
        _ (spit (:mission f) tie-text)
        _ (spit (io/file (:library f) "test/three.flexiarg") (pattern-text "test/three"))
        policies reading-policies/policies]
    (with-redefs [recruitment/read-recruitment! (fn [_] ((or wrap-manifest identity)
                                                         (tie-manifest row-patterns)))
                  reading-policies/policies (if wrap-policies
                                              (comp wrap-policies policies)
                                              policies)]
      (sut/after-selection (cond-> (assoc (opts f) :mission-text tie-text :test-history history
                                          :test-history-source {:status :absent
                                                                :reason :no-test-record-source})
                             answer-fn (assoc :answer-fn answer-fn))
                           selection))))

(def ^:private this-cascade "M-test#c-882df47f8b1c")
(def ^:private that-cascade "M-test#c-10e85b0ed01c")
(def ^:private third-cascade "M-test#c-4a473d229f06")
(def ^:private prior-G 0.9539728043259361)

(defn- tie-node
  "A node as reading-policies scores it from tie-manifest: the full node an
  untied entry's :action :nodes holds."
  [row-id row pattern]
  {:pool {:status :known :value "library"} :why "open" :judgement "strong"
   :row-id row-id :relation "explains-why-open" :because "testing resolves it"
   :test "run it" :row row :pattern pattern})

(def ^:private tied-two-refusal
  "The refusal for rows test/one (line 3) and test/two (line 4) at the prior."
  {:kind :want-tie-at-minimum
   :tied-cascade-ids [that-cascade this-cascade]
   :G prior-G
   :unrefused 2
   :target target
   :tied-cascades [{:cascade-id that-cascade
                    :nodes [(tie-node "M-test#bed85d980b2f" 4 "test/two")]}
                   {:cascade-id this-cascade
                    :nodes [(tie-node "M-test#48132f908621" 3 "test/one")]}]
   :test-history-source {:status :absent :reason :no-test-record-source}})

(deftest two-policies-at-exactly-equal-minimum-g-bind-nothing
  (let [result (tie-run ["test/one" "test/two"] {})]
    (is (= tied-two-refusal (:refusal result)))
    (is (= [that-cascade this-cascade] (mapv :cascade-id (:policies result)))
        "the scored policies ride beside the refusal")
    (is (= #{:refusal :policies :recruitment} (set (keys result))))
    (is (not (contains? result :entry)))))

(deftest the-tied-cascades-keep-every-node-with-a-row-id
  (let [result (tie-run ["test/one" "test/two" "test/three"] {"test/three" {:stood 0 :refuted 1}})
        tied (get-in result [:refusal :tied-cascades])]
    (is (= [that-cascade this-cascade] (mapv :cascade-id tied))
        "only the tied cascades, in :tied-cascade-ids order; the third is not one")
    (is (= (get-in result [:refusal :tied-cascade-ids]) (mapv :cascade-id tied)))
    (is (every? (fn [{:keys [nodes]}]
                  (and (seq nodes)
                       (every? #(and (string? (:row-id %))
                                     (every? (partial contains? %) [:pattern :because :test :row]))
                               nodes)))
                tied))
    (let [scored (into {} (map (juxt :cascade-id :nodes)) (:policies result))]
      (doseq [{:keys [cascade-id nodes]} tied]
        (is (= (get scored cascade-id) nodes)
            (str cascade-id ": the nodes are the scored policy's, whole"))))
    (is (= 3 (count (:policies result))))))

(deftest a-trial-that-separates-the-tied-binds-the-lower-g
  ;; the bound cascade sorts after the other by :cascade-id: the trial, not
  ;; the id order, decides
  (let [result (tie-run ["test/one" "test/two"] {"test/one" {:stood 1 :refuted 0}})]
    (is (nil? (:refusal result)) (pr-str (:refusal result)))
    (is (= this-cascade (get-in result [:entry :action :id])))
    (is (pos? (compare this-cascade that-cascade)))))

(deftest a-tie-above-a-unique-minimum-does-not-stop
  (let [result (tie-run ["test/one" "test/two" "test/three"] {"test/three" {:stood 1 :refuted 0}})
        gs (mapv #(get-in % [:score :G]) (:policies result))]
    (is (nil? (:refusal result)) (pr-str (:refusal result)))
    (is (= third-cascade (get-in result [:entry :action :id])))
    (is (= [prior-G prior-G] (subvec gs 1)) "the other two are tied, above the minimum")))

(deftest a-tie-at-the-minimum-below-a-third-policy-stops
  (let [result (tie-run ["test/one" "test/two" "test/three"] {"test/three" {:stood 0 :refuted 1}})]
    (is (= :want-tie-at-minimum (get-in result [:refusal :kind])))
    (is (= [that-cascade this-cascade] (get-in result [:refusal :tied-cascade-ids])))
    (is (= 3 (get-in result [:refusal :unrefused])))))

(deftest a-refused-policy-at-the-minimum-g-is-not-tied
  ;; the lower-id policy keeps its :G but is refused: the other binds
  (let [result (tie-run ["test/one" "test/two"] {}
                        :wrap-policies
                        (fn [r] (update r :policies
                                        (fn [ps] (mapv #(cond-> %
                                                          (= that-cascade (:cascade-id %))
                                                          (assoc-in [:score :refusal] :fixture-refused))
                                                       ps)))))]
    (is (nil? (:refusal result)) (pr-str (:refusal result)))
    (is (= this-cascade (get-in result [:entry :action :id])))))

(deftest a-single-unrefused-policy-binds
  (let [result (tie-run ["test/one"] {})]
    (is (nil? (:refusal result)) (pr-str (:refusal result)))
    (is (= this-cascade (get-in result [:entry :action :id])))))

(deftest a-tie-stops-before-publishing-and-authoring
  ;; item 18 follow-up: the tie is known from the first scoring, so the
  ;; author seat is never asked and no target reading is published
  (let [f (fixture)
        calls (atom 0)
        result (tie-run ["test/one" "test/two"] {}
                        :fixture-dir f
                        :answer-fn (fn [_] (swap! calls inc)
                                     (throw (ex-info "author called on a tied click" {}))))]
    (is (= tied-two-refusal (:refusal result)))
    (is (zero? @calls) "the author function was not called")
    (is (empty? (filter #(.isFile ^java.io.File %) (file-seq (:readings f))))
        "no target reading was published")
    (is (empty? (square-files f)) "no square was written")))

(deftest tie-at-minimum-is-exact
  (is (nil? (sut/tie-at-minimum [{:cascade-id "a" :score {:G 0.5}}
                                 {:cascade-id "b" :score {:G (Math/nextUp 0.5)}}]))
      "no margin: the next double up is not a tie")
  (is (nil? (sut/tie-at-minimum [{:cascade-id "a" :score {:G 0.5}}])))
  (is (nil? (sut/tie-at-minimum [])))
  (is (= {:tied-cascade-ids ["a" "c"] :G 0.25 :unrefused 4}
         (sut/tie-at-minimum [{:cascade-id "c" :score {:G 0.25}}
                              {:cascade-id "b" :score {:G 0.5}}
                              {:cascade-id "d" :score {:G 0.5}}
                              {:cascade-id "z" :score {:G 0.25 :refusal :x}}
                              {:cascade-id "a" :score {:G 0.25}}]))))

(deftest a-tied-result-leads-to-the-recruitment-manifest
  ;; item 15a: the tie refusal keeps where the reader exchange is, the
  ;; reply shas and job ids, and no reply text
  (let [result (tie-run ["test/one" "test/two"] {} :wrap-manifest marked)]
    (is (= :want-tie-at-minimum (get-in result [:refusal :kind])))
    (is (= marked-recruitment (:recruitment result)))
    (is (not (str/includes? (pr-str result) "raw-PROBE")) "no raw reply text")))

(deftest a-bound-entry-leads-to-the-recruitment-manifest
  (let [result (tie-run ["test/one" "test/two"] {"test/one" {:stood 1 :refuted 0}}
                        :wrap-manifest marked)]
    (is (some? (:entry result)) (pr-str (:refusal result)))
    (is (= marked-recruitment (:recruitment result)))))

(deftest a-refusal-after-reading-keeps-the-recruitment
  (let [f (fixture)
        result (with-redefs [recruitment/read-recruitment! (fn [_] (marked (manifest false)))]
                 (sut/after-selection (opts f) selection))]
    (is (= :no-want-served (get-in result [:refusal :kind])))
    (is (= marked-recruitment (:recruitment result)))))

(deftest a-recruitment-refusal-has-no-recruitment-key
  (let [f (fixture)
        returned (with-redefs [recruitment/read-recruitment!
                               (fn [_] {:refusal {:kind :reader-contact-missing}})]
                   (sut/after-selection (opts f) selection))
        thrown (with-redefs [recruitment/read-recruitment!
                             (fn [_] (throw (ex-info "dup" {:kind :duplicate-want-row-text
                                                            :target target :row-id "r" :lines [3 4]})))]
                 (sut/after-selection (opts f) selection))]
    (is (= {:refusal {:kind :reader-contact-missing}} returned))
    (is (= :duplicate-want-row-text (get-in thrown [:refusal :kind])))
    (is (not (contains? thrown :recruitment)))))

;; ---------------------------------------------------------------------------
;; Shot 3 (box S2, 2026-12-08): the want action says what it is. Each reader of
;; an action's :kind that a want click reaches has a branch naming
;; :want-cascade. Each test holds one branch on a real want entry (built by
;; after-selection above) and, as its bad case, the same entry with :kind
;; removed, which must take the reader's generic path.

(defn- want-entry []
  (let [result (run-pipeline (fixture) true)]
    (is (some? (:entry result)) (pr-str (:refusal result)))
    (:entry result)))

(defn- without-kind [entry] (update entry :action dissoc :kind))

(deftest the-want-action-names-its-kind
  (let [entry (want-entry)]
    (is (= :want-cascade (get-in entry [:action :kind])))
    (is (= (get-in entry [:canonical-cascade :digest])
           (get-in entry [:action :cascade-digest]))
        "the cascade digest is computed from the cascade, not the action map, so naming the kind leaves it unchanged")))

(deftest a-want-cascade-is-a-cascade-over-its-mission-by-name
  (let [entry (want-entry)
        cascade (get-in entry [:action :cascade-id])]
    (is (= target (#'runner/selected-target entry)))
    (is (= cascade (#'runner/selected-cascade entry)))
    (testing "bad case: the same entry with :kind removed"
     (is (= cascade (#'runner/selected-target (without-kind entry)))
         "with no kind, a :cascade-id beside a :target is not read as a cascade over it")
     (is (nil? (#'runner/selected-cascade (without-kind entry)))))))

(deftest freeze-prediction-refuses-a-want-cascade-by-name
  (let [entry (want-entry)
        named (token-outcome/freeze-prediction {:action (:action entry)})
        bare (token-outcome/freeze-prediction {:action (:action (without-kind entry))})]
    (is (= {:status :refused :reason :prediction-input-unavailable :action-kind :want-cascade}
           (select-keys named [:status :reason :action-kind])))
    (testing "bad case: the same entry with :kind removed"
     (is (= {:status :refused :reason :prediction-input-unavailable}
            (select-keys bare [:status :reason :action-kind]))
         "the generic gate gives the same refusal, without naming the kind"))))

(defn- revise [entry f]
  (cascade-revision/revise-from-blocker
   {:mission {:id target :path (str (:mission f))}
    :construction {:selected-action (:action entry)}
    :blocker (cascade-revision/blocker target :reviewer-verdict
                                       :review-request-changes {})
    :proposals-fn (fn [_] (throw (ex-info "the producer must not be asked" {})))}))

(deftest cascade-revision-refuses-a-want-cascade-as-bound
  (let [f (fixture)
        entry (with-redefs [recruitment/read-recruitment! (fn [_] (manifest true))]
                (:entry (sut/after-selection (opts f) selection)))]
    (is (= {:status :refused :kind :want-cascade-is-bound-not-provisional}
           (select-keys (revise entry f) [:status :kind])))
    (testing "bad case: the same entry with :kind removed"
     (is (= {:status :refused :kind :selected-action-not-provisional-cascade}
            (select-keys (revise (without-kind entry) f) [:status :kind]))))))

(deftest a-want-cascade-keeps-no-habit-and-its-selection-event-says-so
  (let [entry (want-entry)
        decision {:action (:action entry)}]
    (is (nil? (habit-store/policy-view (:action entry))) "no habit view, so no policy key")
    (is (= {:event :cascade-selected :target target
            :cascade-id (get-in entry [:action :cascade-id])
            :policy-key nil :reinforcement :none :reason :want-cascade-habit-not-kept}
           (habit-reinforcement/selection-event decision)))
    (testing "bad case: the same entry with :kind removed"
     (is (= :selection-is-not-outcome
            (:reason (habit-reinforcement/selection-event
                      {:action (:action (without-kind entry))})))
         "with no kind the event takes the generic branch")
     ;; policy-view returns nil for the bare action too (no branch matches);
     ;; the judge's kind instead sends it into the reading-policy branch
     (is (= {:reading-policy-key nil}
            (habit-store/policy-view (assoc (:action entry) :kind :cascade-candidate)))))))

(deftest a-want-cascade-is-not-built-by-the-lane-constructor
  (let [entry (want-entry)
        named (try (runner/construct-selected-action entry)
                   (catch clojure.lang.ExceptionInfo e (ex-data e)))
        bare (runner/construct-selected-action (without-kind entry))]
    (is (= {:outcome :construction-failed
            :failure-kind :want-cascade-is-constructed-from-its-compiled-digest
            :required-route :compiled-cascade-construction
            :target target}
           (select-keys named [:outcome :failure-kind :required-route :target])))
    (testing "bad case: the same entry with :kind removed"
     (is (= :selected-policy (:construction-kind bare))
         "with no kind the entry falls to :default and is built from lane patterns"))))
