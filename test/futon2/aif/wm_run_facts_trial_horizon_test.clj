(ns futon2.aif.wm-run-facts-trial-horizon-test
  "P4 (claude-11, 2026-12-10): one horizon rule for both clicks of an R14
  trial. Click 1 reads each class's own recorded trial length; click t reads
  T from the record that opened its trial, found through the selection-record
  index, and scores the remaining T - t + 1 epochs, checked against the
  record's :summed-epochs. A missing horizon is a typed absence, never 1.
  Click t's pick reach and pick relation come from its own :field-facts and
  :selected-relation-receipt."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [clojure.edn :as edn]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.selection-record :as selection-record]
            [futon2.aif.trial-click-record-test :as tcr]
            [futon2.aif.trial-click-t-test :as tct]
            [wm-run-facts :as facts])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(def snap {:open-missions #{} :open-excursions #{} :open-tickets #{}
           :patterns #{} :seats #{} :pins {:test true}})

(def terms {:risk 0.5 :ambiguity 0.0 :novelty 1/2 :want-term 0.7
            :combination :want-term-plus-ambiguity-minus-information-gain})

(defn- class-row [id T]
  (cond-> {:id id :G 1.0 :terms terms :prediction {:trajectory {:status :ok}}}
    T (assoc-in [:prediction :trajectory :trial-length] T)))

(defn- temp-dir []
  (.toFile (Files/createTempDirectory "wm-run-facts-trial" (make-array FileAttribute 0))))

(defn- open-trial!
  "Write the click-1 record that opens trial RUN-ID, with classes of trial
  length T, into DIR's selection-record index."
  [dir run-id T]
  (selection-record/write-decision!
   dir {:run-id run-id :startedAt "2026-12-10T08:00:00Z"}
   {:classes [(class-row "class-a" T) (class-row "class-b" T)]}
   {:status :chosen}))

(defn- policy-g [summed]
  {:status :scored :G 1.0 :summed-epochs summed
   :epochs (mapv #(hash-map :epoch % :action :stop :G 0.5 :terms terms) [1 2 3])})

(def receipt {:relation :focus :sha256 "receipt-bytes"})
(def reach-fact {:value 3/4 :source :giraffe-status-readiness-prior-v1
                 :inputs {:pin "pin"}})

(defn- click-t-selection [trial-id t summed]
  {:trial-click {:trial-id trial-id :epoch t}
   :trial-g {:chain-2--for-B06 (policy-g summed) :stopping (policy-g summed)}
   :selection {:selected {:target "M-next" :reach 3/4}}
   :selected-relation :focus
   :selected-relation-receipt receipt
   :field-facts {:admitted {"M-next" {:reach reach-fact}}}
   :outer/learning {:status :none}})

(defn- export [selection dir]
  (:facts (facts/selection-facts-for-record
           {:outer/selection selection} (str (io/file dir "click-t.edn")) snap {})))

(defn- nr-reason [x] (get x "not-recomputable"))

(deftest click-1-horizon-is-each-class-own-trial-length
  (let [f (:facts (facts/selection-facts-for-record
                   {:outer/selection {:construction {} :classes [(class-row "a" 3) (class-row "b" 3)]}}
                   "fixture" snap {}))]
    (is (= [3 3] (mapv #(get % "horizon") (f "policyPreferences"))))
    ;; every epoch's G carries the pragmatic term against the same C
    (is (= [[0 1 2] [0 1 2]] (mapv #(get % "preferenceSteps") (f "policyPreferences"))))
    (is (= #{"constant"} (set (map #(get % "semantics") (f "policyPreferences")))))))

(deftest click-1-class-without-trial-length-refuses-typed
  (let [f (:facts (facts/selection-facts-for-record
                   {:outer/selection {:construction {} :classes [(class-row "a" 3) (class-row "b" nil)]}}
                   "fixture" snap {}))]
    (doseq [k ["policyPreferences" "gTerms" "policiesWithRiskTerm"]]
      (is (str/starts-with? (str (nr-reason (f k))) "trial-horizon-absent: selection class b")))))

(deftest click-t-horizon-is-the-remaining-trial
  (let [dir (temp-dir)]
    (open-trial! dir "trial-1" 3)
    (let [f (export (click-t-selection "trial-1" 2 [2 3]) dir)]
      (is (= ["chain-2--for-B06" "stopping"] (f "comparedPolicies")))
      ;; T = 3 from the opening record, t = 2: horizon 3 - 2 + 1 = 2
      (is (= [2 2] (mapv #(get % "horizon") (f "policyPreferences"))))
      (is (= [[0 1] [0 1]] (mapv #(get % "preferenceSteps") (f "policyPreferences"))))
      (is (= 2 (f "policiesWithInformationTerm"))))))

(deftest click-t-whose-trial-id-finds-no-opening-record-refuses-typed
  (let [dir (temp-dir)]
    (open-trial! dir "trial-1" 3)
    (let [f (export (click-t-selection "trial-other" 2 [2 3]) dir)]
      (doseq [k ["policyPreferences" "comparedPolicies" "gTerms"]]
        (is (= "trial-opening-record-not-found: trial-other" (nr-reason (f k))))))
    (testing "no index at all"
      (is (= "trial-opening-index-missing"
             (nr-reason ((export (click-t-selection "trial-1" 2 [2 3]) (temp-dir)) "policyPreferences")))))))

(deftest click-t-opening-record-without-trial-length-refuses-typed
  (let [dir (temp-dir)]
    (open-trial! dir "trial-1" nil)
    (is (str/starts-with? (str (nr-reason ((export (click-t-selection "trial-1" 2 [2 3]) dir)
                                           "policyPreferences")))
                          "trial-horizon-absent"))))

(deftest click-t-summed-epochs-must-match-the-trial-horizon
  (let [dir (temp-dir)]
    (open-trial! dir "trial-1" 3)
    (is (str/starts-with? (str (nr-reason ((export (click-t-selection "trial-1" 2 [2]) dir)
                                           "policyPreferences")))
                          "summed-epochs-disagree"))))

(deftest click-t-pick-reach-and-relation-come-from-the-record
  (let [dir (temp-dir)
        _ (open-trial! dir "trial-1" 3)
        path (fn [s] ((export s dir) "selectionPath"))
        s (click-t-selection "trial-1" 2 [2 3])]
    (is (string? (get-in (path s) ["pickRelation" "observed"])))
    (is (string? (get-in (path s) ["pickReach" "observed"])))
    (is (= "absent" (get (path (assoc s :selected-relation-receipt
                                      {:status :absent :reason :receipt-unavailable}))
                         "pickRelation")))
    ;; no :field-facts at click t: absent, never the makeup default
    (is (= "absent" (get (path (dissoc s :field-facts)) "pickReach")))))

(deftest p4-on-records-written-by-the-current-writer
  ;; two clicks through run-ordinary-opportunity! on trial-click-record-test's
  ;; construction (D2 piece 1 observation: field facts and relation receipts);
  ;; the click-2 selection record is read back from the runner's own record
  ;; dir and index, as the exporter reads a live click
  (menu-fixture/with-fixture-constructor
    (fn []
      (let [e (@#'tct/env)
            o (@#'tcr/obs)
            sel (@#'tct/fixture-selection o)
            _ (@#'tct/click! e {:obs o :select-fn (constantly sel)})
            _ (@#'tct/click! e {:obs o :ending (@#'tct/ready :related)})
            dir (:records e)
            records (for [f (.listFiles dir)
                          :let [n (.getName f)]
                          :when (re-matches #"selection-record-.*\.edn" n)
                          :when (not (re-find #"\.(completion|requirements)\.edn$" n))]
                      [f (edn/read-string {:default tagged-literal} (slurp f))])
            [f2 r2] (first (filter #(get-in (second %) [:outer/selection :trial-click]) records))
            [_ r1] (first (filter #(get-in (second %) [:outer/selection :classes]) records))
            T (get-in r1 [:outer/selection :classes 0 :prediction :trajectory :trial-length])
            t (get-in r2 [:outer/selection :trial-click :epoch])
            fx (:facts (facts/selection-facts-for-record r2 (.getPath f2) snap {}))]
        (println "P4 current-writer click 2:" {:T T :t t
                                               :horizons (set (map #(get % "horizon") (fx "policyPreferences")))
                                               :path (select-keys (fx "selectionPath") ["pickReach" "pickRelation"])})
        (is (pos-int? T) "click 1 record carries the trial length")
        (is (= 2 t))
        (is (= #{(- T t -1)} (set (map #(get % "horizon") (fx "policyPreferences")))))
        (is (string? (get-in fx ["selectionPath" "pickRelation" "observed"])))
        (is (string? (get-in fx ["selectionPath" "pickReach" "observed"])))))))
