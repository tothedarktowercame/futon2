(ns futon2.aif.outer-menu-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.outer-menu :as menu]
            [futon2.aif.selection-cascade :as score]
            [futon2.aif.outer-observation :as observation]
            [futon2.aif.outer-state :as state])
  (:import [java.nio.file Files]))

(def library-root
  (or (System/getenv "L54D_LIBRARY_ROOT")
      "/home/joe/code/futon3/library/task-selection"))
;; The live Giraffe pass 20261101T044121.422Z-730407c5 was re-encoded to CAS on
;; 2026-11-18 (its manifest.edn :migrated-cas records the original shas), so the
;; rows these tests read are extracted once into checked-in fixtures instead of
;; reading live storage (the way ed5c1b97f did for outer-selection-wiring-test).
;; giraffe-pass-20261101-rows.edn: the pass's 609 :order rows with CAS
;; object-refs recursively resolved, extracted from pass
;; 20261101T044121.422Z-730407c5 (original sha256
;; a9ad27a8cb6fd0c808413ce639019b117aed746fbcb6b2945560cfc71423ff91).
;; giraffe-pass-20261101/input.edn + manifest.edn: the re-encoded input index
;; and the manifest row that pins it (original sha256
;; 730407c514e2fd21905da2b533d92e046a454372c919fbd89089fc953ebf1667).
(def pass-root (.getPath (io/resource "futon2/fixtures/giraffe-pass-20261101")))
(def pass-rows-path (.getPath (io/resource "futon2/fixtures/giraffe-pass-20261101-rows.edn")))
(def pass-sha "ebe650c1ad88a79a5da65b7b37876dc0d8ced8a7c5109ca87ece82895a8a9179")
(def input-sha "58ccabac1b8a4e54754774bc26c1c66b567eb55e876877b779ee8ebbeb292030")
;; The zero-arg state/load-makeup reads a scratch path under the hermetic test
;; root (b13461d2e); supply the fixture makeup explicitly (a copy of the
;; committed data/wm-learning/outer-makeup.edn, sha256
;; 426eb4f45be779e55b5d6aca6077743f66da702ee943250be2cea37cfb19af2c).
(def makeup-path (.getPath (io/resource "futon2/fixtures/outer-menu-makeup.edn")))
(defn- read-bytes [f] (Files/readAllBytes (.toPath (io/file f))))
(defn- makeup [] (state/load-makeup makeup-path))
(defn- construct []
  (menu/construct library-root (makeup) {:giraffe/pass-sha256 pass-sha
                                       :giraffe/input-sha256 input-sha}))
(defn- refusal [f]
  (try (f) nil (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))
(defn- temp-library []
  (let [dir (.toFile (Files/createTempDirectory "l54d-library" (make-array java.nio.file.attribute.FileAttribute 0)))]
    (doseq [f (.listFiles (io/file library-root)) :when (.isFile f)]
      (io/copy f (io/file dir (.getName f))))
    dir))
(defn- alter-mapping! [dir f]
  (let [path (io/file dir "executable-steps.edn")]
    (spit path (pr-str (f (edn/read-string (slurp path)))))))

(deftest real-library-partition-and-witness-digest
  (is (= pass-sha (identity/sha256 (read-bytes pass-rows-path))))
  (is (= input-sha (identity/sha256 (read-bytes (io/file pass-root "input.edn")))))
  (let [c (construct) lib (:library c) retrieval (:retrieval c)
        witness (edn/read-string (slurp "holes/labs/wm-contract/witnesses/outer-selection-conformant-2026-11-01.edn"))
        w (first (:cascades witness))
        giraffe (first (filter #(= :giraffe-order (:id %)) (:cascades c)))
        all (concat (:included retrieval) (map :pattern (:excluded retrieval)))]
    ;; Five since futon3 0343e01 (2026-11-24): :operator-focus joined the
    ;; executable cascades.
    (is (= 5 (:policy-count c)))
    (is (= 20 (:count lib) (count all) (count (set all))))
    (is (some #(= :serves-a-way (:id %)) (:cascades c)))
    (is (= (set (keys (:patterns lib))) (set all)))
    (is (= (:slice c) (:pool c) (:included retrieval)))
    (is (every? :reason (:excluded retrieval)))
    (doseq [cascade (:cascades c) u (:units cascade)]
      (is (= (:sha256 u)
             (identity/sha256 (read-bytes (io/file library-root (.getName (io/file (:pattern u)))))))))
    (is (= (:digest giraffe) (menu/cascade-digest w)))
    (is (= (:units w) (:units giraffe)))
    (is (= (:edges w) (:edges giraffe)))
    (is (= pass-sha (:reading c)))
    (is (= input-sha (:graph c)))
    (is (= (:kernel c) (identity/sha256 (.getBytes (pr-str (score/kernel-parameters (makeup))) "UTF-8"))))
    (is (= c (construct)))))

(deftest mapping-must-bind-readme-and-safe-executable-steps
  (doseq [[alter reason]
          [[#(assoc % :readme-sha256 (apply str (repeat 64 "0"))) :outer-menu/mapping-invalid]
           [#(update-in % [:cascades 1] dissoc :enactment-mode)
            :outer-menu/enactment-mode-unmapped]
           [#(assoc-in % [:cascades 1 :steps] [{:status-gate :undetermined} :by-cone])
            :outer-menu/unavailable-metric-order]
           [#(assoc-in % [:cascades 1 :steps] [:by-unblocks :ready-gate])
            :outer-menu/unavailable-metric-order]
           [#(assoc-in % [:cascades 1 :steps] [:placed-gate :by-cone])
            :outer-menu/unavailable-metric-order]
           [#(assoc-in % [:cascades 1 :patterns] ["not-in-library"])
            :outer-menu/pattern-outside-manifest]
           [#(assoc-in % [:cascades 1 :steps] [{:gate "not-code"}]) :outer-menu/invalid-steps]]]
    (let [dir (temp-library)]
      (alter-mapping! dir alter)
      (is (= reason (refusal #(menu/load-library dir)))))))

(deftest composite-pin-binds-mapping-and-readme
  (let [dir (temp-library)
        before (:library (menu/load-library dir))]
    (alter-mapping! dir #(assoc % :version 2))
    (let [after (:library (menu/load-library dir))]
      (is (= (:manifest-sha before) (:manifest-sha after)))
      (is (not= (:sha256 before) (:sha256 after)))
      (is (not= (:mapping-sha before) (:mapping-sha after))))))

(deftest missing-pins-remain-absence
  (let [c (menu/construct library-root {} {})]
    (is (= {:status :absent :reason :giraffe-input-pin-unavailable} (:graph c)))
    (is (= {:status :absent :reason :giraffe-pass-pin-unavailable} (:reading c)))
    (is (= {:status :absent :reason :kernel-parameters-unretained} (:kernel c)))))

(deftest kernel-carrier-describes-consumed-constants
  ;; Step 2b: the outer-model/score-model halves of this test are deleted
  ;; with outer-score; what remains is the kernel carrier itself.
  (let [m (makeup)
        carrier (score/kernel-parameters m)]
    (with-redefs [score/kernel-definition (assoc score/kernel-definition :novelty-coefficient 0.0)]
      (is (not= carrier (score/kernel-parameters m))))
    (let [changed (assoc-in m [:gain-kit :one] 20)]
      (is (not= (score/kernel-parameters m) (score/kernel-parameters changed))))
    (with-redefs [score/kernel-definition (assoc-in score/kernel-definition [:readiness-reach-prior :ready] 2/3)]
      (is (= 2/3 (:value (observation/task-reach {:status :ready :dependency-reading {:record-pin {:sha256 pass-sha}}})))))))
