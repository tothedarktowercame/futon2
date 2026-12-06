(ns futon2.align.arxana-edge-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.align.arxana-edge :as edge]
            [futon2.align.checklist :as checklist])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(defn- temp-root []
  (.getPath (.toFile (Files/createTempDirectory "arxana-edge" (make-array FileAttribute 0)))))

(defn- fixture []
  (let [root (temp-root)
        futon (str root "/futon2")
        lean (str root "/mathlib4")
        paper (str root "/p4ng")
        hazel (str root "/hazel")]
    (doseq [path [(str futon "/src/demo") lean paper hazel]]
      (.mkdirs (java.io.File. path)))
    (spit (str futon "/src/demo/core.clj") "(ns demo.core)\n(defn act [] :ok)\n")
    (spit (str lean "/A.lean") "def a := 1\n")
    (spit (str lean "/B.lean") "def b := 2\n")
    (spit (str paper "/catalog.tex") "\\paragraph{Fixture (R1).} Body.\n")
    (spit (str hazel "/fixture-room.hz") "room fixture\n")
    {:roots {"futon2" futon "mathlib4" lean "p4ng" paper "hazel" hazel}
     :lean-file (str lean "/A.lean")
     :row {:id :wm-r/R1
           :catalogue [{:repo "p4ng" :file "catalog.tex" :title "Fixture"}]
           :lean [{:repo "mathlib4" :module "A" :read-against-click {:verdict :matches}}
                  {:repo "mathlib4" :module "B" :read-against-click {:verdict :matches}}]
           :clojure [{:repo "futon2" :ns "demo.core" :var "act"
                      :reached-from-click {:verdict :reached}}]
           :hazel [{:room "fixture-room"}]
           :arxana []
           :required [:catalogue :lean :clojure :hazel :arxana]}}))

(defn- checked-fixture []
  (let [{:keys [roots row] :as f} (fixture)]
    (assoc f :checked (checklist/check-row roots row))))

(defn- freeze-hashes [checked]
  (reduce (fn [row end]
            (assoc row end
                   (mapv (fn [{:keys [pointer unit-sha256]}]
                           (assoc pointer :unit-sha256 unit-sha256))
                         (get-in checked [:states end :results]))))
          (select-keys checked [:id :required :arxana])
          edge/named-unit-ends))

(deftest digest-covers-all-named-unit-hashes-and-not-order
  (let [{:keys [checked]} (checked-fixture)
        digest (edge/row-digest checked)]
    (is (= digest
           (edge/row-digest
            (update-in checked [:states :lean :results] #(vec (reverse %))))))
    (doseq [end edge/named-unit-ends]
      (testing (name end)
        (is (not= digest
                  (edge/row-digest
                   (assoc-in checked [:states end :results 0 :unit-sha256] "changed"))))))))

(deftest lean-declaration-is-part-of-the-pointer-key-and-digest
  (is (= {:module "A" :declaration "a"}
         (edge/pointer-key :lean {:module "A" :declaration "a"})))
  (let [{:keys [checked]} (checked-fixture)
        with-declaration (assoc-in checked [:states :lean :results 0 :pointer :declaration] "a")]
    (is (not= (edge/row-digest checked) (edge/row-digest with-declaration)))))

(deftest stale-lean-refuses-without-a-partial-manifest
  (let [{:keys [checked]} (checked-fixture)
        stale (-> checked
                  (assoc-in [:states :lean :state] :stale)
                  (assoc-in [:states :lean :bad] [{:status :changed}]))
        result (edge/row->manifest stale {:checklist-commit "abc"})]
    (is (= :refused (:status result)))
    (is (= [:lean] (mapv :end (:ends result))))
    (is (nil? (:manifest result)))))

(deftest manifest-edge-round-trip-and-source-change
  (let [{:keys [roots checked lean-file]} (checked-fixture)
        frozen (freeze-hashes checked)
        checked-frozen (checklist/check-row roots frozen)
        result (edge/row->manifest checked-frozen {:checklist-commit "abc"})
        edge-map (first (get-in result [:manifest :hyperedges]))
        pointer {:edge (:hx/id edge-map)
                 :row-digest (get-in edge-map [:hx/props :row-digest])}
        aligned (assoc frozen :arxana [pointer])]
    (is (= :ok (:status result)))
    (is (true? (:done? (checklist/check-row roots aligned))))
    (spit lean-file "def a := 99\n")
    (let [changed (checklist/check-row roots aligned)]
      (is (= :stale (get-in changed [:states :lean :state])))
      (is (= :stale (get-in changed [:states :arxana :state])))
      (is (= :stale (get-in changed [:states :arxana :bad 0 :status])))
      (is (false? (:done? changed))))))

(deftest function-no-click-reaches-refuses
  (let [{:keys [roots row]} (fixture)
        unreached (assoc-in row [:clojure 0 :reached-from-click :verdict] :not-reached)
        checked (checklist/check-row roots unreached)
        result (edge/row->manifest checked {:checklist-commit "abc"})]
    (is (= :refused (:status result)))
    (is (= [:clojure] (mapv :end (:ends result))))
    (is (= :not-on-click-path (-> result :ends first :bad first :status)))
    (is (nil? (edge/row-digest checked)))))

(deftest empty-end-is-allowed-only-when-not-required
  (let [{:keys [roots row]} (fixture)
        no-hazel (assoc row :hazel [])
        optional (assoc no-hazel :required [:catalogue :lean :clojure :arxana])
        refused (edge/row->manifest (checklist/check-row roots no-hazel) {:checklist-commit "abc"})
        built (edge/row->manifest (checklist/check-row roots optional) {:checklist-commit "abc"})
        nothing (edge/row->manifest
                 (checklist/check-row roots {:id :wm-r/R0 :required [:arxana]})
                 {:checklist-commit "abc"})]
    (is (= :refused (:status refused)))
    (is (= [:hazel] (mapv :end (:ends refused))))
    (is (= :ok (:status built)))
    (is (= {:row 1 :catalogue 1 :lean 2 :clojure 1}
           (frequencies (map :role (get-in built [:manifest :hyperedges 0 :hx/ends])))))
    (is (= :refused (:status nothing)))))

(deftest unpinned-source-change-makes-the-edge-stale
  ;; The row's pointers carry no hashes, so the Lean end still reads present
  ;; after the file changes. The edge was built from the old content.
  (let [{:keys [roots row lean-file]} (fixture)
        checked (checklist/check-row roots row)
        edge-map (-> (edge/row->manifest checked {:checklist-commit "abc"})
                     :manifest :hyperedges first)
        aligned (assoc row :arxana [{:edge (:hx/id edge-map)
                                     :row-digest (get-in edge-map [:hx/props :row-digest])}])]
    (is (true? (:done? (checklist/check-row roots aligned))))
    (spit lean-file "def a := 99\n")
    (let [changed (checklist/check-row roots aligned)]
      (is (= :present (get-in changed [:states :lean :state])))
      (is (= :stale (get-in changed [:states :arxana :state])))
      (is (false? (:done? changed))))))
