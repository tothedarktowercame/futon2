(ns futon2.aif.outer-menu-fixture
  "Small-menu scoring fixtures only. Production library construction is tested
  without this redefinition in outer-menu-test and outer-menu-wiring-test.
  E4: selections through this fixture read R1 from the bound
  outer-select/*r1-of*. Joe 2026-11-27 (admission by benefit path): the
  fixture's picks are LINKED, so they remain choosable; tests that exercise
  unlinked picks bind their own r1-of."
  (:require [futon2.aif.outer-menu :as menu]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.q2-construction :as q2]
            [futon2.aif.selection-canonical-g :as selection-g]))

(def fixture-mapping-mode
  "The enactment mode the fixture's stand-in mapping gives a cascade that
  states none. Production's mapping file states one per executable cascade
  and construct refuses a cascade without one (outer_menu.clj:71)."
  :implementation)

(defn with-fixture-constructor [f]
  (binding [outer-select/*r1-of* (constantly {:status :linked :below 1
                                              :benefits ["B-fixture"]
                                              :by-benefit [{:benefit "B-fixture" :below 1}]
                                              :log-hash "fixture"
                                              :calibration #{:placeholder}})]
    (with-redefs [menu/construct
                  (fn [root makeup _]
                    ;; As outer-menu/construct (outer_menu.clj:71, :143), every
                    ;; construction carries :enactment-modes and every cascade
                    ;; its :enactment-mode. construct reads the modes from the
                    ;; mapping file; this fixture has no mapping file, so it
                    ;; states its own: a cascade's own :enactment-mode, else
                    ;; fixture-mapping-mode. The makeup's :enactment-modes is
                    ;; applied last, exactly as given, so a test can still plant
                    ;; an unmapped or conflicting map for outer-select to refuse
                    ;; (outer-enactment-mode-never-defaults-or-merges-conflicts).
                    (let [library (q2/library-manifest root)
                          cascades (mapv (fn [c]
                                           (let [mode (get c :enactment-mode fixture-mapping-mode)]
                                             (when-not (contains? #{:discovery :implementation} mode)
                                               (throw (ex-info "Task-selection construction refused"
                                                               {:kind :outer-menu/enactment-mode-unmapped
                                                                :cascade (:id c)})))
                                             (assoc c :enactment-mode mode)))
                                         (:cascades makeup))]
                      {:library library
                       :cascades
                       (mapv (fn [c]
                               (let [units (mapv (fn [i p]
                                                   {:pattern (str "futon3/library/task-selection/" p ".flexiarg")
                                                    :sha256 (get-in library [:patterns p]) :index i})
                                                 (range) (:patterns c))
                                     c (assoc c :units units :edges nil :readme-cascade nil
                                                :lineage-status :absent)]
                                 (assoc c :digest (menu/cascade-digest c))))
                             cascades)
                       :enactment-modes (if (contains? makeup :enactment-modes)
                                          (:enactment-modes makeup)
                                          (into {} (map (juxt :id :enactment-mode)) cascades))}))]
      ;; The fixture library's synthetic pattern "test" needs an interpretation for
      ;; the canonical selection G (selection-canonical-g): read it like
      ;; only-what-can-start-now, so a ready pick can begin.
      (binding [selection-g/*extra-interpretations*
                {"test" {:consumes #{:ready} :forbids #{} :produces #{:can-begin}}}]
        (f)))))
