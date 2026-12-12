(ns futon2.aif.reading-format-reselect-test
  (:require [clojure.test :refer [deftest is testing use-fixtures]]
            [clojure.java.io :as io]
            [clojure.edn :as edn]
            [futon2.data-paths :as data-paths]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.selected-target-reading :as reading]
            [futon2.aif.selected-target-reading-test :as existing]
            [futon2.aif.target-reading-registry :as registry]
            [futon2.test-support.runner-fixture :as fixture]
            [futon2.aif.hermetic-repair-fixture :as hermetic]))

(defn- with-committed-makeup
  "Since bb58b21b7 the makeup is read from the data root, which under
  -Dfuton2.data-root.test=true is a fresh empty directory, so load-makeup
  refuses :makeup-unavailable. Copy the committed makeup
  (data/wm-learning/outer-makeup.edn) to the test root's makeup path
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

(use-fixtures :once fixture/with-hermetic-traces hermetic/with-hermetic-stores
  with-committed-makeup)
(def raw (slurp (io/resource "fixtures/reading-format-reselect/response.txt")))
(def real-response {:state "done" :job-id "invoke-1793315962107-7916-14ee8762" :result raw})

(deftest retained-response-receives-one-format-correction-and-publishes
  (let [work (#'existing/temp-dir "reading-format-")
        source (io/file work "M-selected.md")
        _ (spit source "# M-selected\n\n## HEAD\nOPEN work.\n")
        excerpt (registry/excerpt-digest source)
        contacts (atom [])
        result (reading/repair!
                {:run-id "format" :author "wm-author" :request-root (str work)
                 :target-reading-root (str (io/file work "readings"))
                 :answer-fn (fn [request]
                              (swap! contacts conj request)
                              (if (= 1 (count @contacts)) real-response
                                  {:analysis (#'existing/analysis-for (:request request))}))}
                (#'existing/judgement "M-selected" (str source) excerpt))]
    (is (= 2 (count @contacts)))
    (is (= :published (:status result)))
    (is (re-find #"No JSON object was found" (reading/prompt (second @contacts))))
    (is (= 1 (get-in result [:format-correction :limit])))
    (is (re-find #"Unrecognized token 'Good'" (get-in @contacts [1 :format-correction :parser-error])))))

;; The R1 below is CONSTRUCTED for this test; it is not a recorded item-r1
;; answer. The frozen field (fixtures/reading-format-reselect/outer.edn,
;; 2026-10-31) predates R1 (2c7b1a672, 2026-11-25), so select would refuse
;; :r1-unavailable without one. Exactly two targets are linked, to one
;; benefit at below 1/2; every other target is unlinked and leaves the field
;; as :no-benefit-path (outer-select benefit-partition). The two are chosen
;; from the fixture's recorded facts and relation classes so that each is
;; the pick of some menu cascade:
;;   first     M-pattern-retrieval-calibration  :associated :ready unblocks 2
;;   replace   M-aif-policy-conditioned-eig     :focus      :ready unblocks 1
;; With only these two in the field, :operator-focus (:focus-gate) picks the
;; :focus one, the replacement; every other ready cascade picks the
;; :associated one (:by-unblocks puts unblocks 2 first, and :ready-gate alone
;; keeps field order, where it comes first). The first choice is therefore
;; the associated target (the least G is its serves-a-way chain, printed
;; below), and once a reading refusal forbids it the only policy whose pick
;; is not forbidden is :operator-focus's, so the replacement is the focus
;; target by construction.
(def r1-first "M-pattern-retrieval-calibration")
(def r1-replacement "M-aif-policy-conditioned-eig")
(def r1-benefit "B-constructed")

(defn- constructed-r1 [pick]
  (if (contains? #{r1-first r1-replacement} pick)
    {:status :linked :below 1/2 :benefits [r1-benefit]
     :by-benefit [{:benefit r1-benefit :below 1/2}]}
    {:status :unlinked :why {:reason :constructed-r1-links-two-targets}}))

(defn- header-snapshot
  "select's why renderer reads the chosen pick's mission header
  (outer-select/source-header). The two linked targets' sources point at
  checked-in snapshots of the first 30 lines (all the header parse reads),
  copied 2026-12-12 from futon3 and futon2 holes/missions; the recorded
  sha256 pins are kept, so the why reports the snapshot as :drifted."
  [observation]
  (reduce (fn [o t]
            (assoc-in o [:facts t :dependency-reading :source :path]
                      (.getPath (io/file (io/resource (str "fixtures/reading-format-reselect/sources/"
                                                           t ".head.md"))))))
          observation
          [r1-first r1-replacement]))

(defn- frozen-observation []
  (let [{:keys [observation state relation-classes]}
        (edn/read-string (slurp (io/resource "fixtures/reading-format-reselect/outer.edn")))]
    {:state state
     :observation (-> observation
                      header-snapshot
                      (assoc :relation (fn [_ t] (get relation-classes t)))
                      (update :facts #(update-vals % (fn [fact]
                                                      (assoc fact :placement
                                                             {:status "open" :ways ["fixture"] :action "work"})))))}))

(deftest frozen-field-replacement-updates-all-selection-carriers
  (binding [outer-select/*r1-of* constructed-r1]
    (let [{:keys [observation state]} (frozen-observation)
          makeup (outer-state/load-makeup)
          first-choice (outer-select/select makeup state observation)
          selection-state (atom {:task {:id r1-first} :outer/selection first-choice})
          persisted (atom [])
          decisions (atom [])
          opts {:reading-reselection/state selection-state}
          port (runtime/reading-reselection-port makeup state observation first-choice
                                                 selection-state #(swap! persisted conj %)
                                                 (fn [retained decision cause]
                                                   (swap! decisions conj [retained decision cause])
                                                   {:ref (count @decisions)}))
          refusal {:target r1-first :kind :selected-target-reading-unavailable
                   :detail {:reader-job-ids ["7916" "correction"]}}
          replacement (port refusal)
          retained (:outer/selection @selection-state)
          target (get-in retained [:selection :selected :target])]
      (println "frozen first" (get-in first-choice [:selection :selected :target])
               "G" (mapv (juxt :pick :G :members) (:classes first-choice)))
      (println "frozen replacement" target (:prediction retained))
      (testing "the constructed R1 gives the expected targets"
        (is (= #{r1-first r1-replacement}
               (set (:outer-score/admitted first-choice)))
            "only the two linked targets stay in the scored field")
        (is (= r1-first (get-in first-choice [:selection :selected :target])))
        (is (= r1-replacement target)))
      (testing "every selection carrier names the replacement"
        ;; 1. the port's return value
        (is (= target (:target replacement)))
        (is (= retained (:selection replacement)))
        ;; 2. the click's task, in the selection state
        (is (= target (get-in @selection-state [:task :id])))
        ;; 3. the retained :outer/selection is the reselection's own result
        (is (= target (get-in retained [:selection :selected :target])))
        ;; 4. the persisted pending selection
        (is (= [retained] @persisted))
        ;; 5. the selection-record decision and its ref in the state
        (is (= 1 (count @decisions)))
        (is (= [retained {:status :chosen :class (:chosen-class retained) :pick target}]
               (subvec (first @decisions) 0 2)))
        (is (= {:ref 1} (:selection-record @selection-state)))
        ;; 6. the options the rest of the click reads
        (is (= target (get-in (reading/current-options opts) [:task :id])))
        (is (= retained (:outer/selection (reading/current-options opts)))))
      (testing "the refusal is retained as a forbidden pick, not a field exclusion (77181cf1d)"
        (is (= [{:target r1-first :reason :selected-target-reading-unavailable}]
               (mapv #(select-keys % [:target :reason]) (:forbidden retained))))
        (is (= refusal (:receipt (first (:forbidden retained)))))
        (is (not-any? #(= r1-first (:target %)) (:outer-field/excluded retained)))
        (is (= {:limit 1 :used 1 :previous-selection first-choice :refusals [refusal]}
               (:reading-reselection retained))))
      (testing "the port is click-local: one reselection"
        (is (nil? (port refusal)))
        (is (= 1 (count @persisted)))
        (is (= 1 (count @decisions)))))))
