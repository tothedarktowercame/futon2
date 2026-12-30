(ns futon2.aif.run-ending-failure-close-classification-test
  "Read retained run-ending classifications on completed fixture records."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-runner-test :as fixture]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.outer-pending-observation :as pending]
            [futon2.aif.outer-refusal-index :as durable]))

(use-fixtures :once (fn [f] (f)))

(defn- isolated [f]
  ;; The test alias can preload the canonical runner while discovering its
  ;; large fixture namespace. Reload the worktree source BEFORE entering the
  ;; hermetic fixtures: reloading inside with-hermetic-traces re-defs the
  ;; default roots and would point the run-record writer back at production
  ;; (an earlier revision of this test did exactly that).
  (require 'futon2.aif.full-loop-runner :reload)
  (hermetic/with-hermetic-stores #(fixture/with-hermetic-traces f)))

(defn retained-ending
  "Read a content-verified completed fixture with RECEIPT republished."
  [receipt]
  ;; Reuses the outer-consumption fixture's real record/stream/index shape;
  ;; only the classification receipt is replaced and its pin re-published.
  (let [source (.getParentFile (io/file (io/resource "fixtures/outer-consumption/README.md")))
           ;; resolved from a FILE resource: a directory resource enters the
           ;; Test Registry closure as an entry it cannot hash and the warrant
           ;; dies on it (zai-16, 2026-09-17; cascade_sources/load-declared)
        root (.toFile (java.nio.file.Files/createTempDirectory
                       "classification-producer-reader-"
                       (make-array java.nio.file.attribute.FileAttribute 0)))]
    (doseq [file (file-seq source) :when (.isFile file)
            :let [_ (io/resource (str "fixtures/outer-consumption/"
                                      (.relativize (.toPath source) (.toPath file))))]]
      (let [target (io/file root (str (.relativize (.toPath source)
                                                   (.toPath file))))]
        (io/make-parents target) (io/copy file target)))
    (let [record-file (io/file root (str "tick-run-record-"
                                         "2026-10-29-f74df9cc-c27b-420b-91ec-7a32db708c41"
                                         ".edn"))
          index (io/file root "reading-policy-class-history-index.ednl")
          receipt (merge {:schema :wm/run-ending-classification-receipt-v1
                          :kernel/id :wm/run-ending-classification-kernel-v1
                          :mode :record-only :status :recorded
                          :missing [] :identity {:occurrence nil}}
                         receipt)]
      (spit record-file
            (pr-str (assoc (edn/read-string (slurp record-file))
                           :run-ending-classification receipt)))
      (spit index
            (str (pr-str (assoc (edn/read-string (slurp index))
                                :record-sha256
                                (#'durable/sha256-file record-file)))
                 "\n"))
      (pending/observe
       root "2026-10-29-f74df9cc-c27b-420b-91ec-7a32db708c41"))))

(defn nonterminal-ending []
  (retained-ending {:class :unknown :failure-kind :dispatch-failed}))

(defn typed-failure-ending []
  (retained-ending {:class :stop-the-line :failure-kind :dispatch-failed
                    :facet {:target "M-selected" :class :focus
                            :ending-class :focused}}))

(deftest retained-unclassified-receipt-defers-learning
  (isolated
   (fn []
     ;; A genuinely non-terminal producer class remains deferred under ENDING-2.
     (let [ending (nonterminal-ending)]
       (is (= :deferred (:status ending)))
       (is (= :terminal-ending-class-absent (:reason ending)))
       (is (not (contains? ending :ending-class)))
       (is (= :terminal-ending-class-unavailable
              (get-in ending [:classification-absence :reason])))
       (is (= :unknown
              (get-in ending [:classification-absence :recorded-class])))
       (is (= true (get-in ending [:classification-absence :completed])))))))

(deftest retained-typed-failure-is-a-ready-stop-the-line-ending
  (isolated
   (fn []
     (let [ending (typed-failure-ending)]
       (is (= :ready (:status ending)))
       (is (= :stop-the-line (:ending-class ending)))
       (is (not (contains? ending :classification-absence)))))))
