(ns futon2.aif.policy-satisfaction-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.data-paths :as data-paths]
            [futon2.aif.interpretation-evidence :as evidence]
            [futon2.aif.outer-observation :as outer-observation]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.placement-adapter :as placement-adapter]
            [futon2.aif.policy-authoring-resolution :as resolution]
            [futon2.aif.policy-satisfaction :as sut]
            [futon2.aif.wm.authored.req-f0ba279a :as authored]))

(def mission "M-futonzero-prelim-practice")
(def policy-id "M-futonzero-prelim-practice/policy-87eb5c880a0b9ab8e194")
(def mission-sha "e1b01eb3e0c1cef716174978e63a6b9ac100e968032bb59adbdf31929d805cf0")
(def grounded {:repo "/home/joe/code/futon0"
               :sha "cfb1408629826c6d825e2ddc06aad84ee5ac6108"})
(def checks (vec (sort-by pr-str (map :completion-check (vals authored/clauses)))))
(def authoring-resolution (resolution/for-policy policy-id))
(def construction
  {:mission mission :selected-cascade policy-id
   :cascade {:operational-plan
             {:steps (mapv (fn [check] {:clause {:completion-check check}}) checks)}
             :selected-action {:authoring-resolution authoring-resolution}}})
(def selection-judgment
  {:ranked-candidates [{:target mission :cascade-id policy-id
                        :action {:authoring-resolution authoring-resolution}}]})
(def qualified
  {:run/id "attempt-002"
   :failure {:kind :already-satisfied :stage :author-wait
             :detail {:failure-kind :already-satisfied :failure-stage :author-wait
                      :outcome :already-satisfied :grounded-commit grounded}}
   :run-output {:outcome :already-satisfied}})
(def field {:families [{:status :computed :target-id mission
                        :policies [{:policy-id policy-id :cascade {:nodes []}
                                    :authoring-resolution authoring-resolution}
                                   {:policy-id (str mission "/policy-other") :cascade {:nodes []}}]
                        :failures [] :failure-count 0}]})

(deftest producer-qualified-close-excludes-exact-next-policy
  (let [root (.toFile (java.nio.file.Files/createTempDirectory
                       "wm-policy-satisfaction" (make-array java.nio.file.attribute.FileAttribute 0)))
        retained (sut/retain! root {:run-record qualified :construction construction
                                    :selection-judgment selection-judgment
                                    :mission-source-sha256 mission-sha})
        next-field (sut/exclude-satisfied field root {mission mission-sha})
        family (first (:families next-field))]
    (is (= policy-id (:policy-id retained)))
    (is (= checks (:completion-checks retained)))
    (is (= grounded (:grounded-commit retained)))
    (is (= :all-policies-already-satisfied
           (:reason (sut/all-satisfied-exclusion root mission mission-sha))))
    (is (.isAbsolute (io/file sut/default-root)))
    (is (= (get-in retained [:record-pin :sha256])
           (evidence/sha256
            (java.nio.file.Files/readAllBytes
             (.toPath (io/file (get-in retained [:record-pin :path])))))))
    (is (= [(str mission "/policy-other")] (mapv :policy-id (:policies family))))
    (is (= :policy-already-satisfied (-> family :failures last :kind)))
    (is (get-in family [:failures 0 :record-pin :sha256]))
    (testing "mission byte change invalidates the evidence"
      (is (= 2 (count (get-in (sut/exclude-satisfied field root {mission "changed"})
                              [:families 0 :policies])))))
    (is (nil? (sut/all-satisfied-exclusion root mission "changed")))
    (testing "authored check-set change invalidates the evidence"
      (let [changed (assoc-in field [:families 0 :policies 0 :authoring-resolution]
                              (assoc authoring-resolution :completion-checks []))]
        (is (= 2 (count (get-in (sut/exclude-satisfied changed root {mission mission-sha})
                                [:families 0 :policies]))))))
    (testing "an unqualified close writes nothing"
      (is (nil? (sut/retain! root {:run-record (assoc-in qualified [:failure :stage] :build)
                                   :construction construction
                                   :selection-judgment selection-judgment
                                   :mission-source-sha256 mission-sha}))))))

(deftest excluding-the-only-policy-is-typed
  (let [root (.toFile (java.nio.file.Files/createTempDirectory
                       "wm-policy-satisfaction" (make-array java.nio.file.attribute.FileAttribute 0)))
        one (assoc-in field [:families 0 :policies]
                      [{:policy-id policy-id :cascade {:nodes []}
                        :authoring-resolution authoring-resolution}])]
    (sut/retain! root {:run-record qualified :construction construction
                       :selection-judgment selection-judgment
                       :mission-source-sha256 mission-sha})
    (let [family (get-in (sut/exclude-satisfied one root {mission mission-sha}) [:families 0])]
      (is (= :failed (:status family)))
      (is (empty? (:policies family)))
      (is (= :policy-already-satisfied (-> family :failures last :kind))))))

(defn- with-committed-makeup
  "Since bb58b21b7 the makeup is read from the data root, which under
  -Dfuton2.data-root.test=true is a fresh empty directory. Copy the committed
  makeup (data/wm-learning/outer-makeup.edn) to the test root's makeup path
  (claude-8's guard: never outside this JVM's fresh test root)."
  [f]
  (let [target (io/file outer-state/default-makeup-path)]
    (when-not (and data-paths/test-mode?
                   (.startsWith (.getCanonicalPath target)
                                (.getCanonicalPath (io/file data-paths/test-data-root))))
      (throw (ex-info "makeup fixture outside the test data root"
                      {:path (str target)})))
    (io/make-parents target)
    (io/copy (io/file "data/wm-learning/outer-makeup.edn") target)
    (try (f) (finally (.delete target)))))

(use-fixtures :once with-committed-makeup)

(defonce ^:private giraffe-loader
  (doto (clojure.lang.DynamicClassLoader.
         (.getContextClassLoader (Thread/currentThread)))
    (.addURL (.toURL (.toURI (io/file "/home/joe/code/futon3c/src"))))))

(defn- actual-var [symbol]
  (with-bindings {clojure.lang.Compiler/LOADER giraffe-loader}
    (requiring-resolve symbol)))

;; The outer field is built from checked-in fixtures, not the live registry,
;; placements or Giraffe run:
;; - giraffe-rows.edn: the 11-01 Giraffe run's (20261101T224600.983Z-6f02dbc0)
;;   pass :order rows and input :edges for two targets, snapshotted
;;   2026-12-12. futon3c's own write-run! writes them as a run in a temp dir,
;;   and giraffe-field reads that run through futon3c's verifier and reader,
;;   as outer-observation-test's fixture-run! does.
;; - fixture-authority (constructed): the registry holds the two targets open,
;;   plus M-fixture-unread-new, open with no pass row, so the field has one
;;   typed task exclusion (:unread-new) for the exclusion-reason check to read.
;;   Source paths point at no checkout, so no live edit can change the field.
;; - the two rows' mission headers: 30-line snapshots (fixture-run! below).
;; - placements: the typed absence (no pinned source), as the runtime retains
;;   it when no placement file is pinned.
(def unread-new "M-fixture-unread-new")

(def fixture-authority
  (let [row (fn [id] {:id id :path (str "/fixture/" id ".md")
                      :source {:path (str "/fixture/" id ".md") :sha256 "fixture-sha"}
                      :status-class :open :status-line "OPEN"})]
    {:loaded-missions {:missions (mapv row [mission unread-new])}
     :loaded-excursions {:excursions [(row "E-memory-whitepaper-v2-programme")]}
     :loaded-tickets {:tickets []}
     :ticket-targets []
     :excursion-targets ["E-memory-whitepaper-v2-programme"]}))

(defn- fixture-run! []
  (let [{:keys [order edges source]}
        (edn/read-string (slurp (io/resource "fixtures/policy-satisfaction/giraffe-rows.edn")))
        root (.toFile (java.nio.file.Files/createTempDirectory
                       "wm-policy-outer-run" (make-array java.nio.file.attribute.FileAttribute 0)))
        ;; select's why renderer reads the chosen pick's mission header
        ;; (outer-select/source-header); the rows' sources point at checked-in
        ;; snapshots of the first 30 lines (all the header parse reads),
        ;; copied 2026-12-12; the recorded sha256 pins are kept.
        order (mapv (fn [row]
                      (assoc-in row [:dependency-reading :source :path]
                                (.getPath (io/file (io/resource (str "fixtures/policy-satisfaction/sources/"
                                                                     (name (:id row)) ".head.md"))))))
                    order)
        ids (mapv :id order)
        write-run! (actual-var 'futon3c.giraffe.run/write-run!)
        result (write-run! {:root (.getPath root) :run-id "policy-satisfaction-fixture"
                            :git-sha "fixture"
                            :adapter-result {:input {:as-of (:as-of source) :items [] :edges edges}
                                             :rejected []}
                            :pass-output {:as-of (:as-of source)
                                          :counts {:open (count ids) :ready (count ids)
                                                   :ready-ignoring-externals (count ids)}
                                          :order order
                                          :readiness (zipmap ids (map #(select-keys % [:status]) order))
                                          :cones (zipmap ids (repeat []))
                                          :unblocks (zipmap ids (repeat []))
                                          :cycles [] :anomalies []}})]
    (io/file (:dir result))))

;; The R1 below is CONSTRUCTED for this test; it is not a recorded item-r1
;; answer. It links only the satisfied mission, to one benefit at below 1/2,
;; and leaves E-memory-whitepaper-v2-programme unlinked, so the scored field
;; is the mission alone: select chooses the mission exactly when the
;; qualified close has not removed it from the outer field.
(def r1-benefit "B-constructed")

(defn- constructed-r1 [pick]
  (if (= mission pick)
    {:status :linked :below 1/2 :benefits [r1-benefit]
     :by-benefit [{:benefit r1-benefit :below 1/2}]}
    {:status :unlinked :why {:reason :constructed-r1-links-the-satisfied-mission-only}}))

(deftest qualified-close-does-not-exclude-target-from-outer-field
  ;; Since 1cbe9f55b (2026-11-01) the outer field is the registry-open task
  ;; population and its exclusions are task-level evidence gaps only
  ;; (`outer-observation/task-exclusion-reasons`): "registry statuses and
  ;; inner-policy satisfaction are not exclusions". The producer above still
  ;; reports the qualified close; the field does not consume it. Before that
  ;; commit this test pinned the opposite (the close removed the target).
  (let [root (.toFile (java.nio.file.Files/createTempDirectory
                       "wm-policy-outer" (make-array java.nio.file.attribute.FileAttribute 0)))
        run-dir (fixture-run!)
        makeup (outer-state/load-makeup)
        state (outer-state/init-state makeup)]
    (with-redefs [sut/default-root (.getAbsolutePath root)]
      (sut/retain! root {:run-record qualified :construction construction
                         :selection-judgment selection-judgment
                         :mission-source-sha256 mission-sha})
      (let [outer (binding [outer-observation/*resolve-var* actual-var]
                    (outer-observation/giraffe-field run-dir makeup fixture-authority))
            exclusion (some #(when (= mission (:target %)) %)
                            (:outer-field/excluded outer))
            ;; the runtime attaches placements between the field and the
            ;; selector (full_loop_runtime.clj); so does this test
            placed-outer (placement-adapter/annotate
                          outer {:status :absent :rows {} :source {} :reason :no-pinned-source})
            ;; a refusal is kept as data so the field assertions still report
            result (binding [outer-select/*r1-of* constructed-r1]
                     (try (outer-select/select
                           makeup state
                           (assoc placed-outer :focus "M-wm-outer-selection"
                                  :relation (fn [_ _] :focus)))
                          (catch clojure.lang.ExceptionInfo e
                            {:refused (select-keys (ex-data e) [:kind :detail :reason])})))]
        (is (= :all-policies-already-satisfied
               (:reason (sut/all-satisfied-exclusion root mission mission-sha)))
            "the producer still reports the qualified close")
        (is (nil? exclusion) "satisfaction is not an outer exclusion (1cbe9f55b)")
        (is (= #{mission "E-memory-whitepaper-v2-programme"} (set (map :target (:field outer)))))
        (is (= [{:target unread-new :reason :unread-new}]
               (mapv #(select-keys % [:target :reason]) (:outer-field/excluded outer)))
            "the field's only exclusion is the fixture's task-level evidence gap")
        (is (every? outer-observation/task-exclusion-reasons
                    (map :reason (:outer-field/excluded outer))))
        (testing "the satisfied mission stays selectable"
          (is (nil? (:refused result)))
          (is (= [mission] (:outer-score/admitted result)))
          (is (= mission (get-in result [:selection :selected :target]))))))))
