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
            [futon2.aif.selection-record :as selection-record]
            [futon2.test-support.retained-trial :as trial]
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

(deftest p4-reads-the-opening-horizon-and-epoch-two-pick
  (let [[record path] (trial/read-epoch 2)
        trial-id (get-in record [:outer/selection :trial-click :trial-id])
        opening (facts/trial-opening-record (.getParentFile (io/file path)) trial-id)
        f (:facts (facts/selection-facts-for-record record path snap {}))
        preferences (f "policyPreferences")]
    (is (= {:T 3} (facts/trial-horizon (:record opening))))
    (is (= 19 (count preferences)))
    (is (= #{2} (set (map #(get % "horizon") preferences))))
    (is (= "28fd065e1250fe16f3fb3a2b5ab80ed98d1abcc3510851acb234ca145da448de"
           (get-in f ["selectionPath" "pickReach" "observed"])))
    (is (= "3c3f7aa053a60d9527a30bc551665250d6a5ab332c74667ff61ff4fdd8c1634d"
           (get-in f ["selectionPath" "pickRelation" "observed"])))))

(defn- q12-holds?
  "Requirements.lean Q12, selection branch: a non-empty composition, and two
  rows with one pick and different fired patterns have different G."
  [rows]
  (and (vector? rows) (seq rows)
       (every? (fn [[a b]] (or (not= (a "pick") (b "pick"))
                               (= (a "fired") (b "fired"))
                               (not= (a "g") (b "g"))))
               (for [a rows b rows] [a b]))))

(deftest q12-reads-the-remaining-epochs-of-the-retained-trial
  (let [[record path] (trial/read-epoch 2)
        tg (get-in record [:outer/selection :trial-g])
        export-facts (fn [r] (:facts (facts/selection-facts-for-record r path snap {})))
        rows (get (export-facts record) "cascadeComposition")
        by (into {} (map (juxt #(get % "cascade") identity)) rows)]
    (testing "one row per policy, with its first pick and the union for epochs 2 and 3"
      (is (= 19 (count rows)))
      (is (= (set (map str (keys tg))) (set (keys by))))
      (is (= ["M-stack-stereolithography" "M-stack-stereolithography" "stop"]
             (mapv #(get-in by [% "pick"]) [":giraffe-order" ":giraffe-order--chain-2" ":stopping"])))
      (is (= [] (get-in by [":giraffe-order" "fired"])))
      (is (= ["only-what-can-start-now" "prepare-the-ground" "what-others-wait-on-first"]
             (get-in by [":giraffe-order--chain-2" "fired"])))
      (is (= [] (get-in by [":stopping" "fired"])))
      (doseq [[policy v] tg]
        (is (= (facts/exact-g (:G v)) (get-in by [(str policy) "g"])))))
    (testing "Q12 holds on the export"
      (is (q12-holds? rows)))
    (testing "a policy without an exact G makes the whole composition not recomputable"
      (let [r (assoc-in record [:outer/selection :trial-g :giraffe-order :G] nil)]
        (is (= "trial policy without an exact G at click t" (nr-reason (get (export-facts r) "cascadeComposition"))))))
    (testing "missing fired evidence leaves Q12 unverifiable"
      (let [r (update-in record [:outer/selection :trial-g] update-vals
                         (fn [v] (update v :epochs (partial mapv #(dissoc % :fired)))))]
        (is (not (contains? (export-facts r) "cascadeComposition")))))))
