(ns futon2.aif.outer-observation-test
  (:require [futon2.aif.outer-menu-fixture :as menu-fixture]
            [clojure.edn :as edn]
            [clojure.set :as set]
            [futon2.aif.policy-satisfaction :as satisfaction]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.outer-observation :as observation]
            [futon2.aif.focus-receipt :as focus]
            [futon2.aif.outer-select :as select]
            [futon2.aif.outer-select-test :as select-fixtures]
            [futon2.aif.outer-state :as state]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.selection-canonical-g :as sg]
            [futon2.aif.selection-world :as selection-world]
            [futon2.aif.task-completion-surface :as completion]
            [wm-run-facts :as run-facts]))

(clojure.test/use-fixtures :each menu-fixture/with-fixture-constructor)

(def makeup
  ;; The task choice's learned E reads :eta-e/:omega-e/:e-seed from the makeup
  ;; with no default (5bd42d917); supply the shared fixture rates.
  (merge select-fixtures/e-rates {:default-reach 1/2}))

(def fixture-authority
  {:loaded-missions
   {:missions (mapv (fn [id]
                      {:id id :path (str "/fixture/" id ".md")
                       :source {:path (str "/fixture/" id ".md") :sha256 "fixture-sha"}
                       :status-class :open :status-line "OPEN"})
                    ["M-ready" "M-cycle" "M-waiting"])}
   :loaded-tickets {:tickets []}
   :loaded-excursions {:excursions []}
   :ticket-targets []
   :excursion-targets []})

(defn temp-dir []
  (.toFile (java.nio.file.Files/createTempDirectory
            "outer-observation-test"
            (make-array java.nio.file.attribute.FileAttribute 0))))

(deftest named-later-item-comes-only-from-a-readable-counting-edge
  (let [pin {:path "/repo/Later.md" :sha256 "abc" :line 7
             :quote "Later needs Target"}
        edge {:kind :item :class :closure :from :Later :to :Target
              :reading-kind :depends-on :quote "Later needs Target"
              :evidence-pin pin}]
    (is (= {:status :present :item "Later"
            :edge {:kind :depends-on :quote "Later needs Target"
                   :source-pin pin}}
           (observation/named-later-item-evidence "Target" 2 [edge])))
    (is (= {:status :absent :reason :named-later-item-edge-absent
            :edge-count 0}
           (observation/named-later-item-evidence "Target" 2 [])))
    (is (= {:status :absent :reason :named-later-item-edge-unreadable
            :edge-count 1}
           (observation/named-later-item-evidence
            "Target" 2 [(dissoc edge :evidence-pin)])))
    ;; A cone read as 0 is an observation (nothing downstream waits on the
    ;; target), not an absence; it must not enable :named-later-item either.
    (is (= {:status :none-observed :reason :zero-cone :cone 0}
           (observation/named-later-item-evidence "Target" 0 [edge])))
    (is (= {:status :absent :reason :cone-unavailable}
           (observation/named-later-item-evidence "Target" nil [edge])))))

(deftest zero-cone-is-neither-a-token-nor-a-q7-absence
  (let [zero-cone-fact (observation/named-later-item-evidence "Target" 0 [])
        fact {:named-later-item zero-cone-fact}
        tokens (sg/fact-tokens "Target" fact)]
    (testing "a zero cone never enables the :named-later-item token"
      (is (not (contains? tokens ["Target" :named-later-item]))))
    (testing "the run-facts absence detector does not count a zero cone"
      (let [record {:decision {:chosen {:facts {"Target" fact}}}}
            paths (run-facts/absence-paths record)]
        (is (= [] paths))))
    (testing ":cone-unavailable stays a genuine absence (never obtained)"
      (is (= {:status :absent :reason :cone-unavailable}
             (observation/named-later-item-evidence "Target" nil [])))
      (let [fact {:named-later-item {:status :absent :reason :cone-unavailable}}
            record {:decision {:chosen {:facts {"Target" fact}}}}]
        (is (seq (run-facts/absence-paths record)))))))

(defn temp-git-source! []
  (let [root (temp-dir)
        source (io/file root "M-ready.md")]
    (spit source "# M-ready\n")
    (doseq [args [["init" "-q"]
                  ["config" "user.email" "outer-observation@example.test"]
                  ["config" "user.name" "Outer Observation Test"]
                  ["add" "M-ready.md"]
                  ["commit" "-qm" "fixture"]]]
      (let [{:keys [exit err]} (apply shell/sh "git" "-C" (.getPath root) args)]
        (is (zero? exit) err)))
    {:root root :source source}))

(defn authority-with-source [source]
  (assoc-in fixture-authority [:loaded-missions :missions 0]
            {:id "M-ready" :path (.getPath source)
             :source {:path (.getCanonicalPath source) :sha256 "fixture-sha"}
             :status-class :open :status-line "OPEN"}))

(declare fixture-run! actual-var)

(deftest giraffe-publication-is-the-complete-intake-field
  (let [published (-> fixture-authority
                      (assoc-in [:loaded-missions :missions 0 :status-class] :inactive)
                      (update-in [:loaded-missions :missions]
                                 conj {:id "M-open-but-unpublished"
                                       :path "/fixture/M-open-but-unpublished.md"
                                       :source {:path "/fixture/M-open-but-unpublished.md"
                                                :sha256 "fixture-sha"}
                                       :status-class :open :status-line "OPEN"}))
        result (binding [observation/*resolve-var* actual-var]
                 (observation/giraffe-field (fixture-run!) makeup published))
        admitted (set (map :target (:field result)))
        excluded (set (map :target (:outer-field/excluded result)))
        pass-ids #{"M-ready" "M-cycle" "M-waiting"}]
    (is (= pass-ids (into admitted excluded))
        "every published item is admitted or overtly excluded")
    (is (empty? (set/intersection admitted excluded)))
    (is (contains? (into admitted excluded) "M-ready")
        "registry-inactive does not silently remove a published item")
    (is (not (contains? (into admitted excluded) "M-open-but-unpublished"))
        "registry-open does not append an unpublished item")))

(deftest target-source-under-edit-is-a-typed-field-exclusion
  (let [{:keys [source]} (temp-git-source!)
        authority (authority-with-source source)
        clean (observation/giraffe-field (fixture-run!) makeup authority)]
    (is (contains? (set (map :target (:field clean))) "M-ready")
        "a clean tracked target remains admitted")
    (spit source "# M-ready\n\nworking copy edit\n")
    (let [field (observation/giraffe-field (fixture-run!) makeup authority)
          exclusion (first (filter #(= "M-ready" (:target %))
                                   (:outer-field/excluded field)))]
      (is (= :target-under-edit (:reason exclusion)))
      (is (= (.getCanonicalPath source) (:path exclusion)))
      (is (= (:path exclusion) (get-in exclusion [:evidence :path])))
      (is (not (contains? (set (map :target (:field field))) "M-ready"))))
    (let [{:keys [exit err]} (shell/sh "git" "-C" (.getPath (.getParentFile source))
                                       "add" (.getName source))]
      (is (zero? exit) err))
    (is (= :target-under-edit
           (->> (:outer-field/excluded
                 (observation/giraffe-field (fixture-run!) makeup authority))
                (filter #(= "M-ready" (:target %))) first :reason))
        "a staged edit is excluded too")))

(deftest registry-source-absent-from-publication-is-not-appended
  (let [{:keys [root]} (temp-git-source!)
        source (io/file root "M-new.md")
        _ (spit source "# M-new\n")
        authority (update-in fixture-authority [:loaded-missions :missions]
                             conj {:id "M-new" :path (.getPath source)
                                   :source {:path (.getCanonicalPath source)
                                            :sha256 "new-fixture-sha"}
                                   :status-class :open :status-line "OPEN"})
        field (observation/giraffe-field (fixture-run!) makeup authority)
        population (set (concat (map :target (:field field))
                                (map :target (:outer-field/excluded field))))]
    (is (not (contains? population "M-new")))))

(defonce ^:private giraffe-loader
  (doto (clojure.lang.DynamicClassLoader.
         (.getContextClassLoader (Thread/currentThread)))
    (.addURL (.toURL (.toURI (io/file "/home/joe/code/futon3c/src"))))))

(defn actual-var [symbol]
  ;; The production serving JVM already has this source root.  The isolated
  ;; test process adds it explicitly so these tests exercise Giraffe's own
  ;; verifier without making futon2 depend on futon3c.
  (with-bindings {clojure.lang.Compiler/LOADER giraffe-loader}
    (requiring-resolve symbol)))

(defn fixture-run! []
  (let [root (temp-dir)
        pass {:as-of "2026-10-28"
              :counts {:open 3 :ready 1 :ready-ignoring-externals 1}
              :order [{:id :M-ready :status :ready :rank 1 :reason :order/ready-by-unblocks
                       :unblocks 2 :cone 4 :source-order 0}
                      {:id :M-cycle :status :undetermined :unblocks 0 :cone 1}
                      {:id :M-waiting :status :not-ready :unblocks 0 :cone 0}]
              ;; Closed rows may exist in readiness, but never in :order.
              :readiness {:M-ready {:status :ready}
                          :M-cycle {:status :undetermined}
                          :M-waiting {:status :not-ready}
                          :M-closed {:status :done}}
              :cones {:M-ready [:a :b :c :d] :M-cycle [:x] :M-waiting []}
              :unblocks {:M-ready [:a :b] :M-cycle [] :M-waiting []}
              :cycles [] :anomalies []}
        write-run! (actual-var 'futon3c.giraffe.run/write-run!)
        result (write-run! {:root (.getPath root) :run-id "fixture-run"
                            :git-sha "fixture"
                            :adapter-result {:input {:as-of "2026-10-28"
                                                     :items [] :edges []}
                                             :rejected []}
                            :pass-output (update pass :order #(mapv (fn [row] (assoc row :dependency-reading {:record-pin {:sha256 (identity/sha256 (pr-str row))}})) %))})]
    (io/file (:dir result))))

(defn- with-run-reader [f]
  (binding [observation/*resolve-var*
            (fn [symbol]
              (case symbol
                futon3c.giraffe.run/verify-run (fn [_] {:ok? true})
                futon3c.giraffe.run-data/read-run-file (actual-var symbol)))]
    (f)))

(deftest giraffe-field-reads-indexed-and-legacy-pass-files
  (let [indexed (fixture-run!)
        read-run-file (actual-var 'futon3c.giraffe.run-data/read-run-file)
        logical-pass (read-run-file indexed "pass.edn")]
    (is (= 3 (count (:field (with-run-reader
                              #(observation/giraffe-field indexed makeup fixture-authority))))))
    (let [legacy (fixture-run!)]
      (spit (io/file legacy "pass.edn") (pr-str logical-pass))
      (is (= 3 (count (:field (with-run-reader
                                #(observation/giraffe-field legacy makeup fixture-authority)))))))
    (let [invalid (fixture-run!)]
      (spit (io/file invalid "pass.edn")
            (pr-str (assoc logical-pass :order [{:status :ready}])))
      (is (= :giraffe-pass-invalid
             (try
               (with-run-reader
                 #(observation/giraffe-field invalid makeup fixture-authority))
               :unexpected-success
               (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))))))

(defn requisition-fixture-run! []
  (let [root (temp-dir)
        rows (mapv (fn [id]
                     (let [row {:id (keyword id) :status :ready :rank 1
                                :unblocks 0 :cone 0}]
                       (assoc row :dependency-reading
                              {:record-pin {:sha256 (identity/sha256 (pr-str row))}})))
                   ["E-requisition-in-progress" "E-requisition-completed"
                    "E-requisition-other" "E-ordinary" "T-parent-only"])
        write-run! (actual-var 'futon3c.giraffe.run/write-run!)
        result (write-run! {:root (.getPath root) :run-id "requisition-fixture-run"
                            :git-sha "fixture"
                            :adapter-result {:input {:as-of "2026-11-04" :items [] :edges []}
                                             :rejected []}
                            :pass-output {:as-of "2026-11-04" :order rows}})]
    (io/file (:dir result))))

(deftest published-requisition-records-remain-in-the-outer-population
  (let [entry (fn [id path requisition]
                {:id id :path path :source {:path path :sha256 "fixture-sha"}
                 :status-class :open :requisition requisition})
        entries [(entry "E-requisition-in-progress" "/fixture/in-progress.md"
                        {:state :in-progress})
                 (entry "E-requisition-completed" "/fixture/completed.md"
                        {:state :completed})
                 (entry "E-requisition-other" "/fixture/other.md"
                        {:malformed "**Requisition:** queued"})
                 (entry "E-ordinary" "/fixture/ordinary.md"
                        {:absent :no-requisition})]
        ticket (assoc (entry "T-parent-only" "/fixture/ticket.md"
                             {:absent :no-requisition})
                      :status-class :live :parent "E-ordinary")
        authority {:loaded-missions {:missions []}
                   :loaded-tickets {:tickets [ticket]}
                   :loaded-excursions {:excursions entries}
                   :ticket-targets ["T-parent-only"]
                   :excursion-targets (mapv :id entries)}
        result (binding [observation/*resolve-var* actual-var]
                 (observation/giraffe-field
                  (requisition-fixture-run!) makeup authority))
        visible (concat (:field result) (:outer-field/excluded result))]
    (is (= ["E-requisition-in-progress" "E-requisition-completed"
            "E-requisition-other" "E-ordinary" "T-parent-only"]
           (mapv :target (:field result))))
    (is (empty? (:outer-field/excluded result)))
    (is (= 3 (count (filter #(re-find #"requisition" (:target %)) visible))))
    (is (= (set (map :target visible)) (set (keys (:facts result)))))))

(deftest verified-field-carries-open-facts
  (testing "closed items are excluded and Giraffe statuses remain distinct"
    (let [dir (fixture-run!)
          result (binding [observation/*resolve-var* actual-var]
                   (observation/giraffe-field dir makeup fixture-authority))]
      (is (= ["M-ready" "M-cycle" "M-waiting"] (mapv :target (:field result))))
      (is (= [3/4 1/2 1/4] (mapv :reach (:field result))))
      (is (= {:status :ready :unblocks 2 :cone 4 :rank 1 :reach-source :giraffe-status-readiness-prior-v1}
             (select-keys (get-in result [:facts "M-ready"]) [:status :unblocks :cone :rank :reach-source])))
      (is (= :undetermined (get-in result [:facts "M-cycle" :status])))
      (is (= :not-ready (get-in result [:facts "M-waiting" :status])))
      (is (nil? (get-in result [:facts "M-closed"])))
      (is (empty? (:outer-field/excluded result))))))

(deftest unverified-run-refuses
  (let [dir (fixture-run!)
        _ (spit (io/file dir "pass.edn") "{:tampered true}\n")
        error (binding [observation/*resolve-var* actual-var]
                (try (observation/giraffe-field dir makeup)
                     (catch clojure.lang.ExceptionInfo e e)))]
    (is (= :giraffe-run-unverified (:kind (ex-data error))))
    (is (some #(= "pass.edn" (:file %))
              (get-in (ex-data error) [:verification :mismatches])))))

(deftest unavailable-verifier-refuses
  (let [error (binding [observation/*resolve-var* (fn [_] nil)]
                (try (observation/giraffe-field (fixture-run!) makeup)
                     (catch clojure.lang.ExceptionInfo e e)))]
    (is (= :giraffe-verifier-unavailable (:kind (ex-data error))))))

(def fixture-authority-with-tickets
  "One ticket the fixture Giraffe field enumerated (T-in-field) and one that is
  open in the registry but absent from every pass row (T-minted-after-run) --
  the exact shape of run 4955b6e6's missing ticket."
  (-> fixture-authority
      (assoc :ticket-targets ["T-in-field"])
      (assoc-in [:loaded-tickets :tickets]
                [{:id "T-in-field" :path "/fixture/T-in-field.md"
                  :status-class :live :status-line "OPEN" :item-line nil}
                 {:id "T-minted-after-run" :path "/fixture/T-minted-after-run.md"
                  :status-class :live :status-line "OPEN" :item-line nil}])))

(deftest registry-open-ticket-absent-from-publication-is-not-appended
  (testing "a live ticket absent from the verified publication is not a field item"
    (let [pass {:as-of "2026-10-28"
                :counts {:open 4 :ready 1 :ready-ignoring-externals 1}
                :order [{:id :M-ready :status :ready :reason :order/ready-by-unblocks
                         :unblocks 2 :cone 4 :source-order 0}
                        {:id :M-cycle :status :undetermined :unblocks 0 :cone 1}
                        {:id :M-waiting :status :not-ready :unblocks 0 :cone 0}
                        {:id :T-in-field :status :undetermined :unblocks 0 :cone 1}]
                :readiness {:M-ready {:status :ready}
                            :M-cycle {:status :undetermined}
                            :M-waiting {:status :not-ready}
                            :T-in-field {:status :undetermined}}
                :cones {:M-ready [:a :b :c :d] :M-cycle [:x] :M-waiting [] :T-in-field [:t]}
                :unblocks {:M-ready [:a :b] :M-cycle [] :M-waiting [] :T-in-field []}
                :cycles [] :anomalies []}
          write-run! (actual-var 'futon3c.giraffe.run/write-run!)
          run-dir (io/file (:dir (write-run! {:root (.getPath (temp-dir))
                                              :run-id "fixture-run-tickets"
                                              :git-sha "fixture"
                                              :adapter-result
                                              {:input {:as-of "2026-10-28"
                                                       :items [] :edges []}
                                               :rejected []}
                                              :pass-output (update pass :order #(mapv (fn [row] (assoc row :dependency-reading {:record-pin {:sha256 (identity/sha256 (pr-str row))}})) %))})))
          result (binding [observation/*resolve-var* actual-var]
                   (observation/giraffe-field run-dir makeup fixture-authority-with-tickets))
          excluded (into {} (map (juxt :target identity))
                         (:outer-field/excluded result))]
      ;; The enumerated ticket behaves as before: in the field, admitted.
      (is (contains? (set (map :target (:field result))) "T-in-field"))
      (is (nil? (get excluded "T-in-field")))
      ;; The unseen open ticket is neither admitted nor excluded.
      (is (nil? (get excluded "T-minted-after-run")))
      (is (not (contains? (set (map :target (:field result)))
                          "T-minted-after-run")))
      (is (nil? (get-in result [:facts "T-minted-after-run"]))))))

(deftest registry-open-ticket-exclusion-reaches-selector-population
  (testing "the receiver's population (selection-world Q1) counts the ticket:
            open census N, enumerated N, missing 0"
    (let [outer-selection {:schema :wm/outer-task-selection-v1
                           :outer-field/admitted ["M-ready"]
                           :outer-field/excluded
                           [{:target "T-minted-after-run"
                             :reason :registry-open-not-in-giraffe-field
                             :status-line "OPEN"}]}
          world (selection-world/capture
                 {:controller-ranking []}
                 {"seat-1" {:type "zai"}}
                 nil
                 outer-selection
                 {:code-root "/nonexistent-hermetic"
                  :world-task-sets-fn (constantly
                                       {:missions ["M-ready"]
                                        :excursions []
                                        :tickets ["T-minted-after-run"]})
                  :world-pattern-manifest-fn (constantly {:file-count 0 :digest "x"})
                  :world-now-fn (constantly (java.time.Instant/parse
                                             "2026-10-31T00:00:00Z"))})
          q1 (:q1-diagnostic world)]
      (is (= 2 (:open-task-count q1)))
      (is (= 2 (:enumerated-task-count q1)))
      (is (= 0 (get-in q1 [:open-tasks-missing-from-outer-population :count])))
      (is (empty? (get-in q1 [:open-tasks-missing-from-outer-population :ids]))))))

(deftest unknown-relation-is-not-guessed
  (let [dir (fixture-run!)
        focus-inputs {:windows [] :relations [] :facet-edges []}
        result (binding [observation/*resolve-var* actual-var]
                 (observation/outer-observation
                  {:run-dir dir :makeup makeup :focus-inputs focus-inputs
                   :decision-as-of "2026-10-28T12:00:00Z"}))]
    (is (= :unknown ((:relation result) (:focus result) "M-unresolvable")))
    (is (= :unknown (get-in result [:focus/source :status])))))

(deftest real-giraffe-run-shape
  ;; Retained row: M-futonzero-prelim-practice is :ready at rank 43,
  ;; source-order 14, with dependency record pin 225b1fa5... and 0 reach.
  (let [dir (io/file "/home/joe/code/storage/giraffe/20261101T224600.983Z-6f02dbc0")]
    (is (.isDirectory dir) "the retained Giraffe evidence must be present")
    (let [result (binding [observation/*resolve-var* actual-var]
                   (observation/giraffe-field dir makeup))
          targets (set (map :target (:field result)))
          excluded (some #(when (= "M-repl-wins-over-cli" (:target %)) %)
                         (:outer-field/excluded result))]
      (is (nil? excluded) "inactive is outside the enumerated open set")
      (is (not (contains? targets "M-repl-wins-over-cli")))
      (is (nil? (get-in result [:facts "M-repl-wins-over-cli"])))
      (is (contains? targets "M-futonzero-prelim-practice"))
      (is (some? (get-in result [:facts "M-futonzero-prelim-practice"]))))))

(deftest retained-relation-is-the-scoring-receipt
  (let [calls (atom [])
        receipt {:class :associated :reason :fixture-declared-relation :evidence {:pin "retained"}}
        fact {:status :ready :cone 2 :unblocks 2 :rank 3 :reach-source :default-reach}
        field {:field [{:target "M-ready" :reach 1/2 :reach-source :default-reach}]
               :facts {"M-ready" fact}}
        obs (with-redefs [observation/giraffe-field (fn [& _] field)
                          focus/decision-focus (fn [& _] {:info {:focus "WM"}})
                          focus/classify-target (fn [& args] (swap! calls conj args) receipt)]
              (observation/outer-observation {:run-dir "unused" :makeup makeup :decision-as-of "fixed"}))
        counts {:c {:focused 55 :related 35 :unrelated 5 :stop-the-line 5 :not-yet-evaluated 0}
                :state-counts {:ready {:doable 3 :blocked 1}}
                :gain-counts {:none 1 :one 2 :several 3}}
        r (select/select (merge select-fixtures/e-rates
                                {:cascades [{:id :one :patterns ["only-what-can-start-now"]
                                             :steps [:ready-gate]}]}) counts obs)]
    (is (= 1 (count @calls)))
    (is (identical? receipt (get-in obs [:facts "M-ready" :relation :receipt])))
    (is (= :associated ((:relation obs) "WM" "M-ready")))
    (is (= :associated (get-in r [:cascades 0 :relation :class])))
    (is (= (identity/sha256 (pr-str receipt)) (get-in r [:cascades 0 :relation :receipt-digest])))
    (is (= 3 (get-in r [:cascades 0 :pick-facts :rank])))
    (is (= :default-reach (get-in r [:cascades 0 :reach :source])))
    (is (= 1 (count @calls)))))

;; Hermetic extract of the retained 11-01 Giraffe pass
;; 20261101T044121.422Z-730407c5. The live run was re-encoded by the recorded
;; 2026-11-18 CAS migration (its manifest.edn :migrated-cas names the original
;; pass.edn SHA256 a9ad27a8cb6fd0c808413ce639019b117aed746fbcb6b2945560cfc71423ff91),
;; so reading it live pinned the encoding, not the behaviour. The pass :order
;; and input :edges — the only pass/input content giraffe-field reads — were
;; extracted unchanged from the live run with Giraffe's own
;; futon3c.giraffe.run-data/read-run-file; the manifest fixture keeps the
;; original :run-id, :git-sha, :reading-drift and :migrated-cas, with :files
;; re-pinning the fixture input's own bytes. Nothing is read from ~/storage
;; or data/ at run time.
(def retained-pass-fixture-sha "7da3416c32e167e54fb8f586a301d1a89ee299e2e1c71db1b44c1e786c63ea5d")

(defn- retained-pass-fixture-dir []
  (let [dir (temp-dir)]
    (doseq [[resource file] {"outer-observation-pass-20261101T044121.edn" "pass.edn"
                             "outer-observation-input-20261101T044121.edn" "input.edn"
                             "outer-observation-manifest-20261101T044121.edn" "manifest.edn"}]
      (spit (io/file dir file)
            (slurp (io/resource (str "futon2/fixtures/" resource)))))
    dir))

(deftest retained-open-field-is-exact-and-policy-independent
  (let [population-text (slurp "holes/labs/wm-contract/witnesses/witnesses-open-tasks-2026-11-01.edn")
        ids (:ids (edn/read-string population-text))
        run-dir (retained-pass-fixture-dir)
        pass-text (slurp (io/file run-dir "pass.edn"))
        _ (is (= retained-pass-fixture-sha (identity/sha256 pass-text)))
        _ (is (= "e82f6381fa3e056fff332cdb510662469e353fb120cbb7120d1eb2b46f9333d9"
                 (identity/sha256 (pr-str (vec (sort (map str ids)))))))
        ;; Registry snapshot INPUT: exact pinned open IDs, with available source
        ;; declarations. No network registry or live policy store is consulted.
        entries (fn [prefix status]
                  (mapv #(hash-map :id % :status-class status
                                   :path (str "/snapshot/" % ".md")
                                   :source {:path (str "/snapshot/" % ".md")
                                            :sha256 "pinned-snapshot-sha"})
                        (filter #(.startsWith ^String % prefix) ids)))
        authority {:loaded-missions {:missions (entries "M-" :open)}
                   :loaded-excursions {:excursions (entries "E-" :open)}
                   :loaded-tickets {:tickets (entries "T-" :live)}
                   :ticket-targets (vec (filter #(.startsWith ^String % "T-") ids))
                   :excursion-targets (vec (filter #(.startsWith ^String % "E-") ids))}
        verifier (fn [symbol]
                   (case symbol
                     futon3c.giraffe.run/verify-run
                     (fn [dir]
                       {:ok? (= retained-pass-fixture-sha
                                (identity/sha256 (slurp (io/file dir "pass.edn"))))})
                     futon3c.giraffe.run-data/read-run-file
                     (actual-var symbol)))
        build (fn [reach]
                (binding [observation/*resolve-var* verifier]
                  (with-redefs [satisfaction/all-satisfied-exclusion
                                (fn [& _] (throw (ex-info "Policy lookup forbidden" {})))]
                    (observation/giraffe-field run-dir {:default-reach reach} authority))))
        a (build 0) b (build 999)
        field (:field-facts a) admitted (:admitted field) excluded (:excluded field)]
    (is (= a b) "makeup default reach is not read")
    (is (= 609 (count (:enumerated field))))
    (is (= 609 (count admitted)))
    (is (zero? (count excluded)))
    (is (= (set (:enumerated field))
           (set (concat (keys admitted) (map :target excluded)))))
    (is (every? #(observation/task-exclusion-reasons (:reason %)) excluded))
    (is (every? (comp seq :pin) excluded))
    (is (contains? admitted "M-futonzero-prelim-practice")
        "ac5bc477 excluded this open task for satisfied inner policies")
    (is (not (contains? (set (map :target excluded)) "E-kimi-task-187")))
    (is (every? (fn [[_ fact]] (and (:pin fact)
                                     (<= 0 (get-in fact [:reach :value]) 1)
                                     (= :prior (get-in fact [:reach :kind]))
                                     (= (:pin fact) (get-in fact [:reach :inputs :pin])))) admitted))
    (is (= 1/2 (get-in admitted ["M-interim-director" :reach :value])))
    (is (= retained-pass-fixture-sha (:giraffe/pass-sha256 field)))
    (is (true? (:default-reach-ignored a)))
    (let [;; Fixture copy of the committed data/wm-learning/outer-makeup.edn
          ;; (b13461d2e: a zero-arg load-makeup under :test reads an empty
          ;; scratch root; the hermetic ruling supplies a fixture explicitly).
          kit (state/load-makeup (io/file (io/resource "futon2/fixtures/outer-observation-makeup.edn")))
          ;; R1 comes from menu-fixture/with-fixture-constructor's bound
          ;; select/*r1-of* (all picks :linked at :below 1, the pre-E4 point
          ;; mass). The cascade states the only-what-can-start-now pattern:
          ;; under R14 H2's epoch-sum G a patternless cascade is the empty
          ;; policy, scores :inadmissible, and refuses the selection; with
          ;; its pattern the ready-only cascade reaches its pick's single
          ;; class and the selection abstains (SEL-Q2-2, Q2 floor 2), which
          ;; is what this test guards.
          selected (select/select (assoc kit :cascades [{:id :ready-only
                                                         :patterns ["only-what-can-start-now"]
                                                         :steps [:ready-gate :by-cone :by-unblocks]}])
                                  (state/init-state kit)
                                  (assoc a :focus "WM" :relation (fn [_ _] :associated)))]
      (is (= field (:field-facts selected)))
      (is (= 609 (count (:outer-score/admitted selected))))
      (is (= :giraffe-status-readiness-prior-v1 (get-in selected [:cascades 0 :reach :source])))
      (is (= 3/4 (get-in selected [:cascades 0 :reach :value])))
      ;; One cascade is one comparison class. SEL-Q2-2's floor-2 abstention
      ;; was deliberately revised (Joe 2026-11-13, Lean Q2 comparisonFloor 1;
      ;; outer-select-test's singleton-non-stopping-posterior test): one
      ;; class against stopping is now a choice. The guard that matters here
      ;; is unchanged: the reach still flows to the cascade's own pick and
      ;; the field flows through the selection untouched.
      (is (= :chosen (get-in selected [:outcome :status])))
      (is (= "M-pattern-retrieval-calibration"
             (get-in selected [:selection :selected :target]))))))

(deftest task-reach-is-a-pinned-prior-not-run-history
  (doseq [[status expected] [[:ready 3/4] [:undetermined 1/2] [:not-ready 1/4]]]
    (let [row {:status status :dependency-reading {:record-pin {:sha256 "row-pin"}}}
          reach (observation/task-reach row)]
      (is (= expected (:value reach)))
      (is (= reach (observation/task-reach (assoc row :prior-run :never-attempted :policy :ignored))))
      (is (= {:status status :pin "row-pin"} (:inputs reach)))))
  (is (= :status-unavailable (:reason (observation/task-reach {:status :unknown}))))
  (is (= :row-pin-unavailable (:reason (observation/task-reach {:status :ready})))))

(deftest partition-and-exclusion-contract-refuse-invalid-input
  (doseq [row [{:target "M-x" :reason :open :pin "p"}
               {:target "M-x" :reason :all-policies-already-satisfied :pin "p"}
               {:target "M-x" :reason :unread-new :pin nil}]]
    (is (thrown? clojure.lang.ExceptionInfo (observation/validate-exclusion! row))))
  (doseq [[admitted excluded] [[[] []] [["M-x" "M-x"] []]
                               [["M-x"] [{:target "M-x" :reason :unread-new :pin "p"}]]
                               [["M-extra"] []]]]
    (is (thrown? clojure.lang.ExceptionInfo
                 (observation/validate-field! ["M-x"] admitted excluded)))))

(deftest registry-status-is-not-a-source-exclusion-reason
  (let [authority (-> fixture-authority
                      (assoc-in [:loaded-missions :missions 0 :status-class] :active)
                      (assoc-in [:loaded-missions :missions 0 :path] nil)
                      (assoc-in [:loaded-missions :missions 0 :source] {:path nil :sha256 nil})
                      (assoc-in [:loaded-missions :missions 0 :mission/unselectable-reason]
                                :pathless-foreign-entity)
                      (assoc-in [:loaded-missions :missions 1 :status-class] :identify)
                      (assoc-in [:loaded-missions :missions 2 :status-class] :inactive))
        result (binding [observation/*resolve-var* actual-var]
                 (observation/giraffe-field (fixture-run!) makeup authority))
        exclusion (first (:outer-field/excluded result))]
    (is (= ["M-ready" "M-cycle" "M-waiting"] (:enumerated-open-tasks result)))
    (is (= #{"M-ready" "M-cycle" "M-waiting"}
           (set (concat (map :target (:field result))
                        (map :target (:outer-field/excluded result))))))
    (is (= "M-ready" (:target exclusion)))
    (is (= :target-source-path-absent (:reason exclusion)))))


(deftest retained-selector-roster-is-provenance-not-an-independent-census
  (let [authority (-> fixture-authority-with-tickets
                      (assoc :registry-source :substrate)
                      (update-in [:loaded-missions :missions] conj
                                 {:id "M-gated" :status-class :open :operator-gated? true}))
        field (binding [observation/*resolve-var* actual-var]
                (observation/giraffe-field (fixture-run!) makeup authority))
        roster (get-in field [:field-facts :open-tasks])
        groups (mapv roster [:missions :excursions :tickets])
        record {:outer/selection {:field-facts (:field-facts field)}}
        snap {:open-missions #{"M-gated"} :open-excursions #{} :open-tickets #{}}
        projected (run-facts/selection-facts-for-record record "pinned-record" snap {})
        old (run-facts/selection-facts-for-record
             (update-in record [:outer/selection :field-facts] dissoc :open-tasks)
             "pinned-record" snap {})]
    (is (= :giraffe-publication (:source roster)))
    (is (= (identity/sha256 (pr-str groups)) (:registry-pin roster)))
    (is (= (set (:enumerated-open-tasks field)) (set (mapcat identity groups))))
    (is (every? #(= % (vec (sort %))) groups))
    (is (not (some #{"M-gated"} (:missions roster))))
    (is (= ["M-gated"] (get-in projected [:facts "openMissions"])))
    (is (= [] (get-in projected [:facts "openTickets"])))
    (is (= (set (mapcat identity groups)) (set (get-in projected [:facts "enumeratedTasks"]))))
    (is (= (:pins snap) (get-in projected [:sources "openMissions"])))
    (is (= ["M-gated"] (get-in old [:facts "openMissions"])))
    (is (= (run-facts/facts-for-record record "pinned-record" snap)
           (run-facts/facts-for-record
            (update-in record [:outer/selection :field-facts] dissoc :open-tasks)
            "pinned-record" snap)))))

(defn completion-fixture-field [surfaces]
  (let [entries (mapv (fn [i]
                        {:id (str "M-completion-" i) :status-class :open :status-line "OPEN"
                         :path (str "/fixture/completion-" i ".md")
                         :source {:path (str "/fixture/completion-" i ".md")
                                  :sha256 "fixture-sha"}})
                      (range (count surfaces)))
        rows (mapv (fn [entry surface]
                     (let [row (cond-> {:id (keyword (:id entry)) :status :ready}
                                 surface (assoc :completion surface))]
                       (assoc row :dependency-reading
                              {:record-pin {:sha256 (identity/sha256 (pr-str row))}})))
                   entries surfaces)
        result ((actual-var 'futon3c.giraffe.run/write-run!)
                {:root (.getPath (temp-dir)) :run-id "completion-fixture"
                 :git-sha "fixture"
                 :adapter-result {:input {:as-of "2026-11-04" :items [] :edges []}
                                  :rejected []}
                 :pass-output {:as-of "2026-11-04" :order rows}})
        authority (assoc fixture-authority :loaded-missions {:missions entries})]
    (binding [observation/*resolve-var* actual-var]
      (observation/giraffe-field (:dir result) makeup authority))))

(deftest undefined-completion-v2-is-excluded-before-selection
  (let [undefined {:schema :wm/completion-surface-v2
                   :completion-class :completion-definition-not-found}
        defined {:schema :wm/completion-surface-v2 :completion-class :criteria-locators}
        result (completion-fixture-field [undefined defined])
        exclusion (first (:outer-field/excluded result))]
    (is (= ["M-completion-1"] (mapv :target (:field result))))
    (is (= 1 (count (:outer-field/excluded result))))
    (is (= "M-completion-0" (:target exclusion)))
    (is (= :completion-definition-not-found (:reason exclusion)))
    (is (= {:completion undefined :switch-mode :exclude
            :switch-sha256 (identity/sha256 (slurp (io/resource "wm/outer-admission.edn")))}
           (:evidence exclusion)))
    (is (= exclusion (observation/validate-exclusion! exclusion)))
    (is (observation/validate-field! (:enumerated-open-tasks result)
                                    (mapv :target (:field result))
                                    (:outer-field/excluded result)))))

(deftest acceptance-evidence-completion-is-not-excluded-as-undefined
  (let [text "# Apparatus failures

## Acceptance evidence

- A fixture run that ends `:incomplete` with a resume-protocol failure kind
  does not change the target's alpha; it appears on the interoceptive record.
- A fixture run that ends with a genuine task abstention or task failure
  still updates alpha as before.
- The before/after alpha for the three 10-18 targets, with the dataset
  digests.
"
        file (java.io.File/createTempFile "acceptance-evidence-" ".md")]
    (try
      (spit file text)
      (let [surface (completion/describe
                     {:id "T-outer-belief-separate-machine-failure"
                      :source {:path (.getPath file)
                               :sha256 (identity/sha256 text)}})
            result (completion-fixture-field [surface])]
        (is (= :completion-prose-needs-locators (:completion-class surface)))
        (is (= ["M-completion-0"] (mapv :target (:field result))))
        (is (empty? (:outer-field/excluded result))))
      (finally (io/delete-file file)))))

(deftest completion-derivation-mode-refuses-unbuilt
  (let [config (io/file (temp-dir) "outer-admission.edn")]
    (spit config (pr-str {:completion-undefined {:mode :admit-with-derivation}}))
    (binding [observation/*admission-config-path* config]
      (is (= :completion-derivation-not-built
             (try (completion-fixture-field [nil])
                  :unexpected-admission
                  (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))))))

(deftest missing-completion-remains-admitted
  (let [result (completion-fixture-field [nil])]
    (is (= ["M-completion-0"] (mapv :target (:field result))))
    (is (empty? (:outer-field/excluded result)))))

(deftest v1-completion-remains-admitted
  (let [result (completion-fixture-field
                [{:schema :wm/completion-surface-v1
                  :completion-class :completion-definition-not-found}])]
    (is (= ["M-completion-0"] (mapv :target (:field result))))
    (is (empty? (:outer-field/excluded result)))))
(deftest admitted-mission-shas-come-from-the-field-authority-snapshot
  (let [extra {:id "M-unread" :path "/fixture/M-unread.md"
               :source {:path "/fixture/M-unread.md" :sha256 "excluded-sha"}
               :status-class :open :status-line "OPEN"}
        authority (update-in fixture-authority [:loaded-missions :missions] conj extra)
        result (binding [observation/*resolve-var* actual-var]
                 (observation/giraffe-field (fixture-run!) makeup authority))]
    (is (= "fixture-sha"
           (get-in result [:mission-source-sha256-by-target "M-ready"])))
    (is (not (contains? (:mission-source-sha256-by-target result) "M-unread")))))
