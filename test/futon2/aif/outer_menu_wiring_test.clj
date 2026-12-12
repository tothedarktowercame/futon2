(ns futon2.aif.outer-menu-wiring-test
  "Unstubbed constructor/selector and retained pending replay. No fixture
  constructor binding; all stores used by migration tests are temporary."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.outer-menu :as menu]
            [futon2.aif.outer-observation :as observation]
            [futon2.aif.outer-menu-test :as pins]
            [futon2.aif.selection-cascade :as score]
            [futon2.aif.outer-select :as select]
            [futon2.aif.outer-state :as state]))

(defn- makeup []
  (assoc (state/load-makeup pins/makeup-path)
         :task-selection-library-root pins/library-root))

(defn- fixture-r1
  "Constructed R1 for the selections below (2c7b1a672 made selection require
  an r1-of; futon3c is not on this classpath, so the test supplies one through
  the *r1-of* seam, outer_select.clj:428-443). Every item is :linked at
  q = 1: selection_r1_test/linked-q-one-gives-the-unlinked-g shows q = 1
  scores exactly the pre-R1 point mass, and :linked keeps every item
  admitted, so the selections pinned before the R1 read are unchanged."
  [_]
  {:status :linked :below 1 :benefits ["fixture-benefit"]
   :by-benefit [{:benefit "fixture-benefit" :below 1}]
   :log-hash "fixture" :calibration #{:fixture}})

(def placed {:status "open" :ways ["fixture"] :action "work"})
(defn- place-facts [obs]
  (update obs :facts #(update-vals % (fn [fact] (assoc fact :placement placed)))))
(def observation
  (place-facts
   {:focus "M-large" :relation (fn [_ target] (if (= "M-large" target) :focus :associated))
    :giraffe/pass-sha256 pins/pass-sha :giraffe/input-sha256 pins/input-sha
    :field [{:target "M-first" :reach 3/4} {:target "M-large" :reach 3/4}]
    :facts {"M-first" {:status :ready :cone 0 :unblocks 0 :rank 2}
            "M-large" {:status :ready :cone 3 :unblocks 3 :rank 1}}}))
(defn- kind [f]
  (try (f) nil (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))

(defn- base-cascades
  "The constructed menu cascades without the --chain-N variants e8b72f832
  (2026-11-13) appends for ready-gated cascades whose ordered field has two
  or more tasks."
  [cascades]
  (vec (remove #(str/includes? (name (:id %)) "--chain-") cascades)))

(deftest constructor-drives-selection-not-makeup-menu
  (binding [select/*r1-of* fixture-r1]
    (let [m (makeup) s (state/init-state m)
          r (select/select m s observation)
          poisoned (select/select (assoc m :cascades [{:id :poison :steps [:invalid]}]) s observation)
          construction (menu/construct pins/library-root m observation)]
      (is (= r poisoned))
      ;; Eight since e8b72f832 (chains) and futon3 0343e01 (:operator-focus,
      ;; 2026-11-24): the five executable base cascades plus a --chain-2
      ;; variant for each ready-gated cascade whose ordered field (two placed
      ;; facts here) reaches depth two -- only-what-can-start-now,
      ;; giraffe-order and serves-a-way. operator-focus and
      ;; find-out-before-building admit nothing on this field, so they chain
      ;; nothing.
      (is (= 8 (count (:cascades r))))
      (is (= [:operator-focus :only-what-can-start-now :find-out-before-building
              :giraffe-order :serves-a-way :only-what-can-start-now--chain-2
              :giraffe-order--chain-2 :serves-a-way--chain-2]
             (mapv :id (:cascades r))))
      ;; :policy-count on the selection's construction is the class count;
      ;; seven since find-out-before-building picks nothing on this all-ready
      ;; field and only the seven picked entries form classes.
      (is (= 7 (get-in r [:construction :policy-count])))
      (is (= (-> construction
                 (assoc :policy-count 7)
                 (update :enactment-modes into [[:only-what-can-start-now--chain-2 :implementation]
                                                [:giraffe-order--chain-2 :implementation]
                                                [:serves-a-way--chain-2 :implementation]]))
             (-> (:construction r) (update :cascades #(mapv (fn [c] (dissoc c :class)) %)))))
      ;; serves-a-way since 90c7273eb: every fixture fact is placed the same
      ;; way, so its placed gate ties giraffe-order and its extra serves-a-way
      ;; unit makes its class the lowest G.
      (is (= :serves-a-way (:cascade-id r)))
      (is (= "M-large" (get-in r [:selection :selected :target])))
      (is (= (mapv :digest (:cascades construction)) (mapv :digest (base-cascades (:cascades r)))))
      (is (= (mapv :units (:cascades construction)) (mapv :units (base-cascades (:cascades r)))))
      (is (= (mapv :edges (:cascades construction)) (mapv :edges (base-cascades (:cascades r)))))
      (is (not-any? #(= :what-others-wait-on-first (:id %)) (:cascades r))))))

(deftest pending-recovers-by-digest-or-retained-steps
  (binding [select/*r1-of* fixture-r1]
    (let [m (makeup) s (state/init-state m)
          r (select/select m s observation)
          ending {:ending-class :focused :observed-gain :several}
          expected (state/next-state m s r observation ending)
          reordered (update r :cascades #(vec (reverse %)))]
      (is (= expected (state/next-state (assoc m :cascades []) s reordered observation ending)))
      (is (= expected (state/next-state m s (dissoc r :cascade-digest) observation ending)))
      (is (= expected (state/next-state m s {:steps [:ready-gate :by-cone :by-unblocks]
                                           :selection (:selection r)} observation ending)))
      (is (= :pending-steps-unrecoverable
             (kind #(state/next-state m s (assoc r :cascade-digest (apply str (repeat 64 "0"))) observation ending))))
      (is (= :pending-steps-unrecoverable
             (kind #(state/next-state m s (dissoc r :cascade-digest :cascades) observation ending)))))))

(deftest no-menu-makeup-and-menu-only-migration
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory "l54d2-makeup" (make-array java.nio.file.attribute.FileAttribute 0)))
        ;; The fixture makeup lost its menu on 2026-11-01 (L5-4d-2 migration,
        ;; merged 13:35Z), so the pre-migration shape is rebuilt here from the
        ;; fixture kits plus a menu, and both shapes are loaded from files for
        ;; coherent shas.
        live (dissoc (state/load-makeup pins/makeup-path) :makeup/path :makeup/sha256)
        old-f (io/file dir "makeup-with-menu.edn")
        _ (spit old-f (pr-str (assoc live :cascades [{:id :menu-only :patterns ["only-what-can-start-now"] :steps [:ready-gate]}])))
        old (state/load-makeup old-f)
        f (io/file dir "makeup.edn")
        _ (spit f (pr-str live))
        new (state/load-makeup f)
        s (state/init-state old)
        migrated (:state (state/migrate-makeup-pin s old new))]
    (is (not (contains? new :cascades)))
    (is (= (dissoc s :makeup/sha256) (dissoc migrated :makeup/sha256)))
    (is (= (:makeup/sha256 new) (:makeup/sha256 migrated)))
    (is (= :makeup-migration-not-precision-only
           (kind #(state/migrate-makeup-pin s old (assoc new :omega-c 1/2)))))))

(deftest alias-and-duplicate-controls
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory "l54d2-mapping" (make-array java.nio.file.attribute.FileAttribute 0)))
        _ (doseq [f (.listFiles (io/file pins/library-root)) :when (.isFile f)]
            (io/copy f (io/file dir (.getName f))))
        f (io/file dir "executable-steps.edn")
        mapping (edn/read-string (slurp f))]
    ;; 5426935cb made :executable cascades require an :enactment-mode; give
    ;; the altered cascade one so the mapping passes the enactment check and
    ;; the refusal is the duplicate this deftest is named for.
    (spit f (pr-str (-> mapping
                        (assoc-in [:cascades 0 :status] :executable)
                        (assoc-in [:cascades 0 :enactment-mode] :implementation))))
    (is (= :duplicate-policy (kind #(menu/construct dir (makeup) observation))))
    (spit f (pr-str (assoc-in mapping [:cascades 0 :alias-of] :missing)))
    (is (= :outer-menu/alias-target-invalid (kind #(menu/load-library dir))))))

(deftest status-gate-is-the-recorded-interpreter-step
  (is (= [{:target "x"}]
         (score/apply-selection-step {"x" {:status :undetermined} "y" {:status :ready}}
                                     [{:target "x"} {:target "y"}]
                                     {:status-gate :undetermined}))))

(deftest retained-field-scores-discovery-without-graph-metrics
  (let [text (slurp pins/pass-rows-path)
        _ (when-not (= pins/pass-sha (identity/sha256 text))
            (throw (ex-info "Retained pass drift" {})))
        rows (edn/read-string text)
        m (makeup)
        obs (place-facts
             {:focus "WM" :relation (fn [_ _] :associated)
              :giraffe/pass-sha256 pins/pass-sha :giraffe/input-sha256 pins/input-sha
              :field (mapv #(hash-map :target (name (:id %)) :reach (:value (observation/task-reach %))) rows)
              :facts (into {} (map #(vector (name (:id %)) %) rows))})
        result (binding [select/*r1-of* fixture-r1]
                 (try (select/select m (state/init-state m) obs)
                      (catch clojure.lang.ExceptionInfo e
                        (is false (str "Unexpected refusal " (:kind (ex-data e))))
                        (:selection-evidence (ex-data e)))))
        discovery (first (filter #(= :find-out-before-building (:id %)) (:cascades result)))]
    ;; Ten classes since e8b72f832 (chain variants) and futon3 0343e01
    ;; (:operator-focus): the five base cascades plus depth-2/3 chains of
    ;; only-what-can-start-now, find-out-before-building, giraffe-order and
    ;; serves-a-way; the find-out chains share the discovery class.
    (is (= 10 (get-in result [:construction :policy-count]) (count (:classes result))))
    ;; Q9 build 3: the :related pick's G is 3 ln(61/6) - 1/4 = 6.707343
    ;; under the factorised seeds (was 3 ln(23/7) - 1/4 = 3.318752).
    (is (= 6707343 (:g-units (first (:classes result)))))
    (is (= [:only-what-can-start-now] (:members (first (:classes result)))))
    (is (= "M-pattern-retrieval-calibration" (get-in result [:selection :selected :target])))
    ;; STOPPED (class B ruling): the per-cascade :gain-source and :prediction
    ;; this deftest also pinned no longer exist -- c69a9df91 (2026-11-25,
    ;; step 2a) moved classes and stopping onto the shared prediction and
    ;; removed those keys from outer-select's cascade records. The discovery
    ;; cascade itself is still scored and pinned below; the deleted keys are
    ;; not restated.
    (is (number? (:G discovery)))
    (is (= "M-interim-director" (:pick discovery)))))

(deftest verified-graph-pin-and-missing-or-corrupt-evidence
  (is (= pins/input-sha (observation/verified-input-pin pins/pass-root)))
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory "l54d3-input" (make-array java.nio.file.attribute.FileAttribute 0)))
        manifest (io/file dir "manifest.edn") input (io/file dir "input.edn")]
    (is (= :giraffe-manifest-missing (:reason (observation/verified-input-pin dir))))
    (spit manifest (pr-str {:files [{:file "input.edn" :sha256 pins/input-sha}]}))
    (is (= :giraffe-input-missing (:reason (observation/verified-input-pin dir))))
    (spit input "corrupt")
    (is (= :giraffe-input-pin-mismatch (kind #(observation/verified-input-pin dir))))))

(deftest real-giraffe-field-selects-through-the-constructed-menu
  ;; Moved from outer-select-test on 2026-11-01 (claude-2, L5-4j review): that
  ;; namespace stubs the constructor from the makeup's :cascades, which the
  ;; makeup no longer carries (L5-4d-2), so the test read :empty-cascade-menu
  ;; there and had pinned the pre-L5-4d-3 refusal. Here the production
  ;; constructor runs over the retained 11-01 pass rows with constant
  ;; associated relations and the default reach, and the pin is what the
  ;; restored chain decides on that field.
  (let [text (slurp pins/pass-rows-path)
        expected pins/pass-sha]
    (is (= expected (identity/sha256 text)))
    (when (= expected (identity/sha256 text))
      (let [rows (edn/read-string text)
            makeup (makeup)
            st (state/init-state makeup)
            obs (place-facts
                 {:field (mapv #(hash-map :target (name (:id %)) :reach (:default-reach makeup)
                                            :reach-source :default-reach) rows)
                  :facts (into {} (map #(vector (name (:id %)) %) rows))
                  :focus "WM" :relation (fn [_ _] :associated)})
            r (binding [select/*r1-of* fixture-r1]
                (select/select makeup st obs))
            chosen (first (filter #(= (:chosen-class r) (:id %)) (:classes r)))]
        (is (nil? (:kind r)) "the real field decides; it does not refuse")
        (is (= 609 (count (:outer-score/admitted r))))
        ;; Ten classes since e8b72f832 (chains) and futon3 0343e01
        ;; (:operator-focus): the five base cascades, the discovery class
        ;; (find-out-before-building with its depth-2/3 chains), and the
        ;; depth-2/3 chains of the three ready-gated cascades.
        (is (= 10 (count (:classes r))))
        ;; serves-a-way--chain-3 since e8b72f832: under uniform fixture
        ;; placement the depth-3 chain of the placed cascade is the lowest-G
        ;; class.
        (is (= [:serves-a-way--chain-3] (:members chosen)))
        (is (= "M-pattern-retrieval-calibration" (get-in r [:selection :selected :target])))
        (is (< (:G chosen) (get-in r [:abstention :G])) "the chosen class is strictly below stopping")))))
