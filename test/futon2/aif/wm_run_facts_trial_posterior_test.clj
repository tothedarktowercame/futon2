(ns futon2.aif.wm-run-facts-trial-posterior-test
  "P3 (claude-11 requisition, Joe 2026-12-12): the click-t run-facts export
  projects the task choice's posterior under ChoiceRule.policyPosterior.
  F :infinite (ruled out by the observation, task_epoch_choice.clj) exports as
  \"infinite\" and renders Lean `none` with mass exactly 0; a finite F is an
  exact rational at g-scale; every policy (stopping included) carries ln E,
  mass and an action; stopping's G is abstentionG, task policies' policyG.
  A policy missing a term makes the posterior fields not recomputable, never
  F 0 or pi 0. The generated Lean witness is run through `lake env lean`
  from /home/joe/code/mathlib4 and Q11 shown to hold."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.trial-click-record-test :as tcr]
            [futon2.aif.trial-click-t-test :as tct]
            [wm-check-run-facts :as check]
            [wm-run-facts :as facts])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(def snap {:open-missions #{} :open-excursions #{} :open-tickets #{}
           :patterns #{} :seats #{} :pins {:test true}})

(defn- two-click-record
  "Two clicks through run-ordinary-opportunity! on trial-click-record-test's
  construction (the harness of trial_click_t_test); the click-2 selection
  record and its path, read back from the runner's own record dir."
  []
  (let [e (@#'tct/env)
        o (@#'tcr/obs)
        sel (@#'tct/fixture-selection o)
        _ (@#'tct/click! e {:obs o :select-fn (constantly sel)})
        _ (@#'tct/click! e {:obs o :ending (@#'tct/ready :related)})]
    (first (for [f (.listFiles (:records e))
                 :let [n (.getName f)]
                 :when (re-matches #"selection-record-.*\.edn" n)
                 :when (not (re-find #"\.(completion|requirements)\.edn$" n))
                 :let [r (edn/read-string {:default tagged-literal} (slurp f))]
                 :when (get-in r [:outer/selection :trial-click])]
             [r (.getPath f)]))))

(defn- export [record path]
  (:facts (facts/selection-facts-for-record record path snap {})))

(defn- nr-reason [x] (get x "not-recomputable"))

(defn- row [rows k] (first (filter #(= k (get % "policy")) rows)))

;;; --- the export of the harness click-2 record --------------------------------

(deftest click-2-posterior-is-exported-from-the-record
  (menu-fixture/with-fixture-constructor
    (fn []
      (let [[r2 path] (two-click-record)
            terms (get-in r2 [:outer/selection :trial-choice :terms])
            gamma (get-in r2 [:outer/selection :trial-choice :gamma])
            f (export r2 path)]
        (is (seq terms) "the harness click-2 record carries a :trial-choice")
        (is (= "policyPosterior" (f "choiceRule")))
        (is (= "stopping" (f "stoppingId")))
        (is (= (facts/exact-g gamma) (f "gamma")))
        (testing "every policy of :terms appears in each posterior list"
          (doseq [k ["policyF" "policyLnE" "policyPosterior" "policyAction"]]
            (is (= (set (map (comp name key) terms))
                   (set (map #(get % "policy") (f k)))))))
        (testing "hand-check: a ruled-out policy and a finite one"
          (let [by-name (into {} (map (fn [[k v]] [(name k) v]) terms))
                ruled (first (filter #(= :infinite (:F (val %))) by-name))
                finite (first (remove #(= :infinite (:F (val %))) by-name))]
            (is (some? ruled) "harness click 2 has a ruled-out policy")
            (is (some? finite) "harness click 2 has a finite policy")
            (let [[nm v] ruled]
              (is (= "infinite" (get (row (f "policyF") nm) "F")))
              (is (= 0 (get-in (row (f "policyPosterior") nm) ["pi" "numerator"]))
                  "ruled out: mass exactly 0")
              (is (= (facts/exact-g (:ln-E v)) (get (row (f "policyLnE") nm) "lnE"))))
            (let [[nm v] finite]
              (is (= (facts/exact-g (:F v)) (get (row (f "policyF") nm) "F")))
              (is (pos? (get-in (row (f "policyPosterior") nm) ["pi" "numerator"]))
                  "finite: positive mass at the declared scale")
              (is (= (facts/exact-g (:pi v)) (get (row (f "policyPosterior") nm) "pi"))))))
        (testing "G: task policies in policyG, stopping's in abstentionG"
          (let [task-ids (remove #(= :stopping %) (map key terms))]
            (is (= (set (map name task-ids))
                   (set (map #(get % "policy") (f "policyG")))))
            (doseq [k task-ids]
              (is (= (facts/exact-g (:G (get terms k)))
                     (get (row (f "policyG") (name k)) "g"))))
            (is (= (facts/exact-g (:G (:stopping terms))) (f "abstentionG")))))
        (testing "actions: :stop -> \"stop\", a task -> its name"
          (doseq [[k v] terms]
            (is (= (if (= :stop (:epoch-action v)) "stop" (name (:epoch-action v)))
                   (get (row (f "policyAction") (name k)) "action")))))
        (testing "currentChoice is the chosen action"
          (let [action (get-in r2 [:outer/selection :trial-choice :action])]
            (if (= :stop action)
              (is (= "stop-epoch" (f "currentChoice")))
              (let [best (apply max-key (comp :pi val)
                                   (filter #(= (name action) (name (:epoch-action (val %)))) terms))]
                (is (= {"target" (name action) "cascade" (name (key best))}
                       (f "currentChoice")))))))))))

;;; --- absence is never a value -------------------------------------------------

(deftest a-chosen-task-whose-policies-lack-pi-is-not-recomputable
  ;; claude-8 found (red fix 8 item 6): with :pi stripped from the recorded
  ;; terms, trial-click-choice threw an NPE instead of a typed absence.
  (menu-fixture/with-fixture-constructor
    (fn []
      (let [[r2 path] (two-click-record)
            terms (get-in r2 [:outer/selection :trial-choice :terms])
            task (some #(when (not= :stop (:epoch-action (val %))) (:epoch-action (val %))) terms)
            r (-> r2
                  (assoc-in [:outer/selection :trial-choice :action] task)
                  (update-in [:outer/selection :trial-choice :terms]
                             #(update-vals % (fn [v] (dissoc v :pi)))))
            f (export r path)]
        (is (some? task) "harness click 2 has a task policy")
        (is (str/includes? (str (nr-reason (f "currentChoice"))) "lacks a recorded :pi"))))))


(defn- nr-posterior [f]
  (select-keys f ["choiceRule" "stoppingId" "policyF" "policyLnE" "gamma"
                  "policyPosterior" "policyAction" "policyG" "abstentionG"]))

(deftest a-policy-missing-a-term-makes-the-posterior-not-recomputable
  (menu-fixture/with-fixture-constructor
    (fn []
      (let [[r2 path] (two-click-record)
            policy (-> r2 (get-in [:outer/selection :trial-choice :terms]) keys first)
            f (export (update-in r2 [:outer/selection :trial-choice :terms policy] dissoc :ln-E) path)]
        (doseq [[k v] (nr-posterior f)]
          (is (nr-reason v) k)
          (is (str/includes? (nr-reason v) "lacks a recorded term"))))
      (testing "no gamma"
        (let [[r2 path] (two-click-record)
              f (export (update-in r2 [:outer/selection :trial-choice] dissoc :gamma) path)]
          (is (= "trial-choice carries no finite :gamma" (nr-reason (f "policyF"))))))
      (testing "no :trial-choice at all"
        (let [[r2 path] (two-click-record)
              f (export (update-in r2 [:outer/selection] dissoc :trial-choice) path)]
          (is (= "trial-click record carries no :trial-choice" (nr-reason (f "policyF")))))))))

(deftest plants-are-refused-not-misread
  (menu-fixture/with-fixture-constructor
    (fn []
      (let [[r2 path] (two-click-record)
            ruled (first (filter #(= :infinite (:F (val %)))
                                 (get-in r2 [:outer/selection :trial-choice :terms])))]
        (is (some? ruled))
        (testing "plant: :infinite exported as a large finite F"
          (let [r (assoc-in r2 [:outer/selection :trial-choice :terms (key ruled) :F] 1.0e12)
                f (export r path)]
            ;; a finite F with mass 0 contradicts the ruling-out; the exporter
            ;; must not emit it (Lean would refuse the record)
            (is (str/includes? (nr-reason (f "policyF")) "mass is not positive"))))
        (testing "plant: a ruled-out mass exported as a small positive number"
          (let [r (assoc-in r2 [:outer/selection :trial-choice :terms (key ruled) :pi] 0.001)
                f (export r path)]
            (is (str/includes? (nr-reason (f "policyF")) "carries positive mass"))))
        (testing "plant: a missing ln E exported as 0"
          (let [r (update-in r2 [:outer/selection :trial-choice :terms (key ruled)] dissoc :ln-E)
                f (export r path)]
            (is (str/includes? (nr-reason (f "policyLnE")) "lacks a recorded term"))))))))

;;; --- the rendered Lean ---------------------------------------------------------

(def ^:private mathlib-dir "/home/joe/code/mathlib4")

(defn- q-term [x] (format "(%s / %s)" (x "numerator") (x "denominator")))

(defn- posterior-lean
  "A Lean witness of the exported posterior: selectionRun over the exported
  task policies (so comparisonRecorded holds of the exported Gs), with every
  posterior carrier from the export. MUTATIONS map: keyword -> fn of facts,
  applied before rendering (the plants)."
  [f mutations]
  (let [f (reduce (fn [f [_ mutate]] (mutate f)) f mutations)
        task-ids (map #(get % "policy") (f "policyG"))
        decision (f "currentChoice")
        decision-lean (if (= "stop-epoch" decision)
                        ".stopEpoch"
                        (format "(.pick %d %d)" (check/id (decision "target"))
                                (check/id (decision "cascade"))))]
    (str "import DarkTower.WarMachine.Requirements\n"
         "set_option maxRecDepth 100000\nset_option maxHeartbeats 5000000\n"
         "open DarkTower.WarMachine.Requirements\n"
         "def p3Reading : ReadingAuthority := { sourcePin := 1, contentHash := 2, receiptHash := 3 }\n"
         "def p3TC : TargetConstruction := { selectionConstruction with reading := p3Reading, policies := {"
         (str/join ", " (map check/id task-ids)) "} }\n"
         "def p3Exported : RunFacts :=\n"
         "  { selectionRun p3TC [" (str/join ", " (map check/id task-ids)) "] with\n"
         "    currentReadingAuthority := p3Reading\n"
         "    selectedLiveSourceHash := 2\n"
         "    enumeratedTasks := {" (str/join ", " (map check/id (f "enumeratedTasks"))) "}\n"
         "    policyG := [" (str/join ", " (for [r (f "policyG")]
                                             (format "(%d, %s)" (check/id (r "policy")) (q-term (r "g"))))) "]\n"
         "    abstentionG := " (q-term (f "abstentionG")) "\n"
         "    choiceRule := .policyPosterior\n"
         "    stoppingId := " (check/id (f "stoppingId")) "\n"
         "    policyF := [" (str/join ", " (for [r (f "policyF")]
                                             (format "(%d, %s)" (check/id (r "policy"))
                                                     (if (= "infinite" (r "F"))
                                                       "none" (str "some " (q-term (r "F"))))))) "]\n"
         "    policyLnE := [" (str/join ", " (for [r (f "policyLnE")]
                                               (format "(%d, %s)" (check/id (r "policy")) (q-term (r "lnE"))))) "]\n"
         "    gamma := " (q-term (f "gamma")) "\n"
         "    policyPosterior := [" (str/join ", " (for [r (f "policyPosterior")]
                                                     (format "(%d, %s)" (check/id (r "policy")) (q-term (r "pi"))))) "]\n"
         "    policyAction := [" (str/join ", " (for [r (f "policyAction")]
                                                  (format "(%d, %s)" (check/id (r "policy"))
                                                          (let [a (r "action")]
                                                            (if (= "stop" a) "none"
                                                                (format "some %d" (check/id a))))))) "]\n"
         "    currentDecision := " decision-lean " }\n")))

(defn- run-lean
  "lake env lean on SOURCE, from the mathlib4 checkout. Exit code and stderr."
  [source theorem]
  (let [file (io/file (.toFile (Files/createTempDirectory "p3-lean" (make-array FileAttribute 0)))
                      "p3_exported.lean")]
    (spit file (str source theorem "\n"))
    (let [p (.start (doto (ProcessBuilder. ["lake" "env" "lean" (.getPath file)])
                      (.directory (io/file mathlib-dir))
                      (.redirectErrorStream true)))
          out (slurp (.getInputStream p))
          exit (.waitFor p)]
      {:exit exit :out out :path (.getPath file) :source (slurp file)})))

(deftest q11-holds-of-the-exported-posterior
  (menu-fixture/with-fixture-constructor
    (fn []
      (let [[r2 path] (two-click-record)
            f (export r2 path)
            source (posterior-lean f {})
            result (run-lean source "theorem p3_exported_Q11 : Q11 p3Exported = true := by native_decide")]
        (println "rendered Lean for the harness click-2 posterior:\n" source)
        (is (= 0 (:exit result)) (str (:out result) " (" (:path result) ")")))
      (testing "Lean plant: a ruled-out policy rendered with positive mass"
        (let [[r2 path] (two-click-record)
              f (export r2 path)
              ruled (first (filter #(= "infinite" (get % "F")) (f "policyF")))
              _ (is (some? ruled))
              mutate (fn [fx] (update fx "policyPosterior"
                                      (partial mapv #(if (= (get % "policy") (get ruled "policy"))
                                                       (assoc-in % ["pi" "numerator"] 1) %))))
              result (run-lean (posterior-lean f {:mass mutate})
                               "theorem p3_plant_refused : Q11 p3Exported = false := by native_decide")]
          (is (= 0 (:exit result)) (str (:out result)))))
      (testing "Lean plant: a ruled-out F rendered as a large finite value"
        (let [[r2 path] (two-click-record)
              f (export r2 path)
              ruled (first (filter #(= "infinite" (get % "F")) (f "policyF")))
              mutate (fn [fx] (update fx "policyF"
                                      (partial mapv #(if (= (get % "policy") (get ruled "policy"))
                                                       (assoc % "F" {"numerator" 1000000000000 "denominator" 1000000})
                                                       %))))
              result (run-lean (posterior-lean f {:f mutate})
                               "theorem p3_plant_refused : Q11 p3Exported = false := by native_decide")]
          (is (= 0 (:exit result)) (str (:out result))))))))
