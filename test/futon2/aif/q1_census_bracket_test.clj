(ns futon2.aif.q1-census-bracket-test
  "Q1 (enumeratedTasks = openTasks), claude-11 2026-12-10: the world census
  stays a read independent of the selector's (L5-8c), but is taken
  immediately before and after the selector's registry read
  (full-loop-runtime/observe-bracketed!). A registry that moves after the
  read leaves Q1 holding; one that moves during the read is read again once,
  then refused typed. A selector that drops a task still violates Q1.
  Hermetic: the census reads a fixture registry through :world-task-sets-fn,
  the observation is the trial-click-record-test fixture."
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-observation :as outer-observation]
            [futon2.aif.selection-world :as selection-world]
            [futon2.aif.trial-click-record-test :as tcr]
            [futon2.aif.trial-click-t-test :as tct]
            [wm-run-facts :as facts]))

(use-fixtures :each menu-fixture/with-fixture-constructor)

(def ^:private real-capture-census selection-world/capture-census)

(def snap {:open-missions #{} :open-excursions #{} :open-tickets #{}
           :patterns #{} :seats #{} :pins {:test true}})

(defn- registry-redefs
  "The census reads REGISTRY (an atom of ticket ids) through
  :world-task-sets-fn; the selector's read is OBSERVE (fn [] observation)."
  [registry observe]
  {#'selection-world/capture-census
   (fn [opts]
     (real-capture-census
      (assoc opts :world-task-sets-fn
             (fn [_root] {:missions [] :excursions [] :tickets (vec @registry)}))))
   #'outer-observation/outer-observation (fn [_] (observe))})

(defn- click-1-record [e]
  (first (for [f (.listFiles (:records e))
               :let [n (.getName f)]
               :when (re-matches #"selection-record-.*\.edn" n)
               :when (not (re-find #"\.(completion|requirements)\.edn$" n))
               :when (not= "selection-record-index.edn" n)
               :let [r (edn/read-string {:default tagged-literal} (slurp f))]
               :when (:outer/selection r)]
           [r (.getPath f)])))

(defn- q1
  "Requirements.lean Q1 on the exported facts: enumeratedTasks = openTasks."
  [[record path]]
  (let [f (:facts (facts/selection-facts-for-record record path snap {}))
        enumerated (f "enumeratedTasks")
        open (concat (f "openMissions") (f "openExcursions") (f "openTickets"))]
    {:enumerated (set enumerated) :open (set open)
     :holds (and (sequential? enumerated) (= (set enumerated) (set open)))}))

(defn- click [registry observe select-fn]
  (let [e (@#'tct/env)
        r (@#'tct/click! e {:obs (observe) :select-fn select-fn
                            :redefs (registry-redefs registry observe)})]
    {:e e :result r}))

(defn- drop-task [obs t]
  (-> obs
      (update-in [:field-facts :open-tasks] (partial filterv #(not= t %)))
      (update-in [:field-facts :enumerated] (partial filterv #(not= t %)))
      (update-in [:field-facts :admitted] dissoc t)
      (update :field (partial filterv #(not= t (:target %))))
      (update :facts dissoc t)))

(deftest a-registry-moves-after-the-read-q1-holds
  (let [registry (atom #{"T-10" "T-08"})
        o (@#'tcr/obs)
        sel (@#'tct/fixture-selection o)
        ;; a task opens while select runs, after the selector's read
        select-fn (fn [& _] (swap! registry conj "T-new") sel)
        {:keys [e]} (click registry (constantly o) select-fn)
        out (q1 (click-1-record e))]
    (println "Q1 bracket A:" (pr-str out))
    (is (= #{"T-10" "T-08"} (:open out)) "the census is the registry the selector read")
    (is (:holds out))))

(deftest b-registry-moves-during-both-reads-refused
  (let [registry (atom #{"T-10" "T-08"})
        o (@#'tcr/obs)
        reads (atom 0)
        observe (fn [] (swap! reads inc) (swap! registry conj (str "T-moving-" @reads)) o)
        {:keys [e result]} (click registry observe (constantly (@#'tct/fixture-selection o)))
        [record] (click-1-record e)]
    (println "Q1 bracket B:" (pr-str (select-keys result [:absent :reason :details])))
    ;; one read for the harness's :obs, then the bracketed read and its one retry
    (is (= 3 @reads) "the observation is read again once, not in a loop")
    (is (= :registry-moved-during-observation (:reason result)))
    (is (= [{:tickets {:opened ["T-moving-2"] :closed []}}
            {:tickets {:opened ["T-moving-3"] :closed []}}]
           (get-in result [:details :moves])))
    (is (= :registry-moved-during-observation (get-in record [:selection-outcome :kind])))))

(deftest b-prime-registry-moves-during-the-first-read-only-retry-succeeds
  ;; T-gone closes during the first bracketed read; the retry reads a
  ;; registry that holds still, and the selector's roster is that registry
  (let [registry (atom #{"T-10" "T-08" "T-gone"})
        o (@#'tcr/obs)
        reads (atom 0)
        observe (fn []
                  (swap! reads inc)
                  (when (= 2 @reads) (swap! registry disj "T-gone"))
                  o)
        {:keys [e result]} (click registry observe (constantly (@#'tct/fixture-selection o)))
        out (q1 (click-1-record e))]
    (println "Q1 bracket B':" (pr-str out))
    (is (= 3 @reads))
    (is (not= :registry-moved-during-observation (:reason result)))
    (is (= #{"T-10" "T-08"} (:open out)))
    (is (:holds out))))

(deftest c-selector-drops-a-task-q1-still-violated
  (let [registry (atom #{"T-10" "T-08"})
        o (drop-task (@#'tcr/obs) "T-08")
        {:keys [e]} (click registry (constantly o) (constantly (@#'tct/fixture-selection o)))
        out (q1 (click-1-record e))]
    (println "Q1 bracket C:" (pr-str out))
    (is (= #{"T-10" "T-08"} (:open out)) "the census is independent of the selector's roster")
    (is (not (:holds out)))))
