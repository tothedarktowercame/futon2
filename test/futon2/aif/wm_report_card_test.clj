(ns futon2.aif.wm-report-card-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.data-paths :as data-paths]
            [wm-report-card :as card]))

(def snap {:open-missions #{"M-x"} :open-excursions #{} :open-tickets #{}
           :patterns #{"p1" "p2"} :seats #{"author"} :pins {:test true}})

(def full-record
  {:run/id "fixture-full" :startedAt "2026-10-09T00:00:00Z"
   :world-at-selection {:open-tasks {:missions {:ids ["M-x"]}
                                     :excursions {:ids []} :tickets {:ids []}}
                        :enumerated-tasks {:ids ["M-x"]} :failures []
                        :selection-ended-at "2026-10-09T00:00:01Z"
                        :selection-input-digest "d" :seat-roster {:codex {:ids ["author"]}}}
   :participants {:roles {:author {:status :present :identity "author"}}}
   :registered-run/timing {:wall-clock-ms 12 :phase-timings-ms {:selection 5}
                           :debugger-stopped-ms 0 :debugger-dwell-receipts []}
   :registered-run/model-usage {:jobs [{:job-id "j" :role {:agent "author"}
                                        :total-tokens 9 :phase :author-dispatch}]}
   :decision {:chosen {:target "M-x" :id :c1 :precedence [:p1 :p2]}
              :selection-certificate
              {:candidates [{:id :c1 :target "M-x" :g 1.0 :g-terms {:risk 1 :ambiguity 1
                                                                     :expected-information-gain 1}
                             :precedence [:p1 :p2]
                             :observation-locators {["M-x" :done]
                                                    {:repo "futon2" :path "holes/M-x.md"}}}]
               :policies [{:id :c1}] :target-construction
               [{:target "M-x" :slice [:p1 :p2] :pool [:p1 :p2]
                 :slice-from-whole-library true :policy-count 2}]
               :library-pin {:size 2}}}
   :d-task-enactment {:ask "Build the recorded target."}
   :grounded-commit "abc1234"
   :run-output {:status :present :summary "Built it" :things-to-try ["run demo"]}
   :terminal-receipt {:outcome :changed :id "terminal"}})

(deftest full-card-has-five-ordered-sections-and-three-artifacts
  (let [root (.toFile (java.nio.file.Files/createTempDirectory
                       "wm-report-card" (make-array java.nio.file.attribute.FileAttribute 0)))
        record (io/file root "tick-run-record-fixture-full.edn")
        out (io/file root "out")
        preregs (io/file root "empty-preregs")]
    (.mkdirs preregs)
    (spit record (pr-str full-record))
    (let [paths (card/generate! (.getPath record) {:output-dir (.getPath out) :snap snap
                                                   :preregistration-root (.getPath preregs)})
          result (edn/read-string (slurp (:edn paths)))]
      (is (= [:verdict :run :cascade :outcome :example-text :preregistrations]
             (mapv :id (:sections result))))
      (is (every? #(.isFile (io/file %)) (vals paths)))
      (is (= 10 (count (get-in result [:sections 0 :rows]))))
      (is (= "M-x" (get-in result [:sections 2 :data :chosen-target])))
      (is (re-find #"Build the recorded target" (slurp (:html paths)))))))

(deftest failed-at-close-still-renders-visible-typed-absences
  (let [r {:run/id "failed" :startedAt "now"
           :failure {:kind :required-checkpoints-missing}
           :terminal-receipt {:kind :failure :failure-kind :required-checkpoints-missing}}
        result (card/build-card r "fixture.edn" snap)]
    (is (= :not-recomputable (get-in result [:sections 0 :rows 0 :status])))
    (is (= :absent (get-in result [:sections 2 :data :chosen-target :status])))
    (is (= :absent (get-in result [:sections 3 :data :run-output :status])))
    (is (re-find #"absent: chosen target absent" (card/markdown result)))))

(deftest card-displays-selected-want-collateral-and-learning-dimensions
  (let [record
        (-> full-record
            (assoc-in [:terminal-receipt :outcome] :grounded-progress)
            (assoc :cascade-feedback
                   {:mission-state
                    {:execution-outcomes
                     {:status :verified
                      :by-class {:reached [] :progressed [] :blocked []
                                 :untouched [["M-x" :want/a]]}}}
                    :artifact {:repo "repo" :commit "abc" :grounded? true}})
            (assoc :outer-task-selection
                   {:outer-learning {:schema :wm/outer-learning-certificate-v1
                                     :status :shadow-consumed
                                     :posterior-revision {:sha256 "posterior"}}}))
        result (card/build-card record "fixture.edn" snap)
        outcome (get-in result [:sections 3 :data])
        md (card/markdown result)]
    (is (= {:blocked 0 :progressed 0 :reached 0 :untouched 1}
           (get-in outcome [:selected-want-effects :counts])))
    (is (= 0 (get-in outcome [:collateral-progress :selected-want-effect])))
    (is (= :grounded-collateral-progress
           (get-in outcome [:effective-outcome :class])))
    (is (= :shadow-consumed (get-in outcome [:outer-learning :status])))
    (is (re-find #"selected-want-effects" md))
    (is (re-find #"outer-learning" md))))

(deftest card-reads-reviewed-output-and-observed-outer-learning-receipt
  (let [record (-> full-record
                   (assoc-in [:run-output :review]
                             {:reviewer-note "bounded reviewed progress"})
                   (assoc :outer-task-selection
                          {:observed-receipt
                           {:outer/learning
                            {:schema :wm/outer-learning-certificate-v1
                             :status :shadow-consumed
                             :source-digest "source-bound"}}}))
        result (card/build-card record "fixture.edn" snap)
        outcome (get-in result [:sections 3 :data])]
    (is (= "bounded reviewed progress"
           (get-in outcome [:review-verdict :reviewer-note])))
    (is (= :shadow-consumed (get-in outcome [:outer-learning :status])))
    (is (= "source-bound" (get-in outcome [:outer-learning :source-digest])))))

(deftest card-recovers-source-bound-action-after-selection-certificate-is-absent
  (let [action {:target "M-x"
                :mission-want-source {:repo "futon2" :path "holes/M-x.md"
                                      :sha256 "exact-source"}
                :observation-locators
                {["M-x" :hole/a] {:repo "futon2" :path "holes/M-x.md"}}
                :precedence {:co-apply {:units [["row-a" :pattern/a]
                                                ["row-b" :pattern/b]
                                                ["row-c" :pattern/a]]}}}
        record (-> full-record
                   (assoc :decision {:chosen {}})
                   (assoc-in [:run-ending-classification :close-projection
                              :occurrence :action/value] action))
        result (card/build-card record "fixture.edn" snap)
        cascade (get-in result [:sections 2 :data])]
    (is (= "M-x" (:chosen-target cascade)))
    (is (= "futon2/holes/M-x.md" (get-in cascade [:document :reference])))
    (is (= [:pattern/a :pattern/b] (mapv :pattern (:arrangement cascade))))))

(deftest public-html-removes-host-paths-and-secret-url-components
  (let [r (-> full-record
              (assoc :run/id "public")
              (assoc-in [:run-output :summary]
                        "/home/joe/code/futon2/x https://me:password@example.test/x?token=secret"))
        html (card/html (card/build-card r "/home/joe/code/futon2/data/run.edn" snap))]
    (is (not (re-find #"/home/joe" html)))
    (is (not (re-find #"password|token=secret" html)))
    (is (re-find #"futon2/data/run.edn" html))))

(deftest readable-card-separates-work-wall-and-summarizes-verdict-lists
  (let [r (assoc full-record :registered-run/timing
                 {:wall-clock-ms 30
                  :phase-timings-ms {:construction 6}
                  :phase-wall-timings-ms {:construction 21}
                  :debugger-dwell-receipts
                  [{:phase :construction :duration-ms 15 :restart-choice :continue}]})
        result (card/build-card r "fixture.edn" snap)
        md (card/markdown result)
        phase (first (get-in result [:sections 1 :data :phase-timeline]))]
    (is (= [6 21 15] ((juxt :work-ms :wall-ms :debugger-dwell-ms) phase)))
    (is (re-find #"Outcome:.*Lean:" md))
    (is (re-find #"\| :construction \| 6 \| 21 \| 15 \|" md))
    (is (= {:count 1 :sample ["M-x"] :omitted 0}
           (get-in result [:sections 0 :rows 0 :deciding-facts "openMissions"])))))

(deftest card-exposes-preregistration-counts-for-the-index
  (let [p {:id :wm/card-index
           :change {:commits ["abcdef1"]}
           :predictions [{:path [:run-id] :expect '= :value "fixture-full"}]
           :applies-when {:path [:headline :pass] :expect 'present}}
        r (assoc full-record :registered-run/chronology
                 {:source-revisions-before {"futon2" "head"}})
        result (card/build-card r "fixture.edn" snap
                 {:preregistrations [p]
                  :preregistration-options {:ancestor? (constantly true)}})]
    (is (= 1 (get-in result [:preregistrations :counts :confirmed])))
    (is (= :confirmed (get-in result [:preregistrations :entries 0 :status])))
    (is (= :preregistrations (get-in result [:sections 5 :id])))))

(deftest repository-paths-do-not-follow-the-serving-process-cwd
  (let [foreign (.toFile (java.nio.file.Files/createTempDirectory
                          "wm-foreign-cwd" (make-array java.nio.file.attribute.FileAttribute 0)))
        launch-root (io/file (System/getProperty "user.dir"))
        separator (System/getProperty "path.separator")
        classpath (->> (str/split (System/getProperty "java.class.path")
                                  (re-pattern (java.util.regex.Pattern/quote separator)))
                       (map #(let [f (io/file %)]
                               (.getCanonicalPath
                                (if (.isAbsolute f) f (io/file launch-root %)))))
                       (str/join separator))
        expression (str "(require 'futon2.data-paths) "
                        "(print (futon2.data-paths/resolve-repo-path "
                        "\"holes/labs/wm-contract/preregistrations\"))")
        result (shell/sh "java" "-cp" classpath "clojure.main" "-e" expression
                         :dir (.getPath foreign))]
    (is (= 0 (:exit result)) (:err result))
    (is (= (data-paths/repo-path "holes" "labs" "wm-contract" "preregistrations")
           (:out result)))
    (is (not (str/starts-with? (:out result) (.getPath foreign))))))
