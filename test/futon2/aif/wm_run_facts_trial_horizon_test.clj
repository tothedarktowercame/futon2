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

;;; --- Q12 at click t (writer piece 2, claude-11 2026-12-10) ------------------

(defn- with-undetermined
  "trial-click-record-test's observation plus two :undetermined tasks, T-12
  and T-14, so the chain-makeup's :discover cascade (find-out-before-building:
  consumes :undetermined, produces :design-decided, never :can-begin) gets a
  single pick and a two-pick chain beside :start's."
  [o]
  (let [extra [["T-12" 5] ["T-14" 7]]
        ids (mapv first extra)
        receipt (fn [t] {:class :associated :reader "fixture-reader" :target t
                         :evidence (str "why " t " serves M-focus")})]
    (-> o
        (update :field into (map (fn [t] {:target t :reach 1/2 :reach-source :default-reach}) ids))
        (update :facts into (map (fn [[t rank]] [t {:status :undetermined :unblocks 0 :cone 0 :rank rank
                                                    :relation {:receipt (receipt t)}}])
                                 extra))
        (update :field-facts
                (fn [ff]
                  (-> ff
                      (update :open-tasks into ids)
                      (update :enumerated into ids)
                      (update :admitted into
                              (map (fn [t] [t {:status :undetermined :pin (str "p-" t)
                                               :reach {:value 1/2 :source :default-reach
                                                       :inputs {:pin (str "p-" t)}}}])
                                   ids))))))))

(defn- two-click-record
  "Two clicks through run-ordinary-opportunity! on trial-click-record-test's
  construction (O, default its observation); the click-2 selection record
  and its path, read back from the runner's own record dir."
  [& [o]]
  (let [e (@#'tct/env)
        o (or o (@#'tcr/obs))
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

(defn- q12-holds?
  "Requirements.lean Q12, selection branch: a non-empty composition, and two
  rows with one pick and different fired patterns have different G."
  [rows]
  (and (vector? rows) (seq rows)
       (every? (fn [[a b]] (or (not= (a "pick") (b "pick"))
                               (= (a "fired") (b "fired"))
                               (not= (a "g") (b "g"))))
               (for [a rows b rows] [a b]))))

(deftest q12-fired-at-click-2-from-the-current-writer
  ;; The fixture's chain-makeup: :start fires only-what-can-start-now, picks
  ;; T-08 then T-10 on :start--chain-2; :discover fires
  ;; find-out-before-building, picks T-12 then T-14 on :discover--chain-2.
  ;; :fired is what fires in the step that produced :G (claude-11's
  ;; correction, 2026-12-12). Pick k >= 2 of a chain carries the guard
  ;; [pick k-1 :can-begin] (selection-canonical-g/epoch-candidate).
  ;; only-what-can-start-now produces [T-08 :can-begin] at epoch 1, so
  ;; :start--chain-2's epoch 2 fires; find-out-before-building produces
  ;; [T-12 :design-decided], never :can-begin, so :discover--chain-2's
  ;; epoch 2 fires nothing: its future is :discover's (a held epoch), and
  ;; equal G with equal fired is no Q12 violation. Stop and held epochs
  ;; fire [].
  (menu-fixture/with-fixture-constructor
    (fn []
      (let [[r2 path] (two-click-record (with-undetermined (@#'tcr/obs)))
            tg (get-in r2 [:outer/selection :trial-g])
            fired-at (fn [policy k] (:fired (first (filter #(= k (:epoch %)) (get-in tg [policy :epochs])))))
            export (fn [r] (:facts (facts/selection-facts-for-record r path snap {})))
            rows ((export r2) "cascadeComposition")
            by (into {} (map (juxt #(get % "cascade") identity)) rows)]
        (println "Q12 click-2 cascadeComposition:" (pr-str rows))
        (testing "epoch rows: a pick epoch fires the cascade's patterns, a stop epoch []"
          (is (= ["only-what-can-start-now"] (fired-at :start--chain-2 2)))
          (is (= [] (fired-at :start--chain-2 3)))
          (is (= [] (fired-at :start 2)))
          (is (= [] (fired-at :start 3)))
          (is (= ["find-out-before-building"] (fired-at :discover--chain-2 1)))
          (is (= [] (fired-at :discover--chain-2 2))
              "T-14's guard [T-12 :can-begin] never holds: its units do not fire")
          (is (= [] (fired-at :discover--chain-2 3)))
          (is (= [] (fired-at :discover 2)))
          (is (= [] (fired-at :stopping 2)))
          (is (= [] (fired-at :stopping 3))))
        (testing "exporter rows: union over t..T, pick is the first pick, g is G at t"
          (is (= #{":start" ":start--chain-2" ":discover" ":discover--chain-2" ":stopping"}
                 (set (keys by))))
          (is (= [] (get-in by [":start" "fired"])))
          (is (= [] (get-in by [":discover--chain-2" "fired"])))
          (is (= (get-in by [":discover" "fired"]) (get-in by [":discover--chain-2" "fired"]))
              "the chain whose later pick never fires exports the single pick's fired")
          (is (= ["T-12" "T-12"] (mapv #(get-in by [% "pick"]) [":discover" ":discover--chain-2"])))
          (is (= ["only-what-can-start-now"] (get-in by [":start--chain-2" "fired"])))
          (is (= [] (get-in by [":stopping" "fired"])))
          (is (= ["T-08" "T-08" "stop"] (mapv #(get-in by [% "pick"]) [":start" ":start--chain-2" ":stopping"])))
          (doseq [[policy v] tg]
            (is (= (facts/exact-g (:G v)) (get-in by [(str policy) "g"])))))
        (testing "Q12 holds on the export"
          (is (q12-holds? rows)))
        (testing "a policy without an exact G makes the whole composition not recomputable"
          (let [r (assoc-in r2 [:outer/selection :trial-g :start] {:status :g-absent :g-absent-epochs [2]
                                                                    :summed-epochs [2 3]
                                                                    :epochs (get-in tg [:start :epochs])})]
            (is (= "trial policy without an exact G at click t"
                   (nr-reason ((export r) "cascadeComposition"))))))
        (testing "a record from a writer before piece 2 carries no composition: Q12 unverifiable"
          (let [r (update-in r2 [:outer/selection :trial-g] update-vals
                             (fn [v] (update v :epochs (partial mapv #(dissoc % :fired)))))]
            (is (not (contains? (export r) "cascadeComposition")))))))))
