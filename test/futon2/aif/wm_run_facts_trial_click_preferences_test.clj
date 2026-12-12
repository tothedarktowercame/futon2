(ns futon2.aif.wm-run-facts-trial-click-preferences-test
  "Requirements Q4 at click t of an R14 trial: the click-path Q4 producer,
  wm-run-facts trial-click-preferences (scripts/wm_run_facts.clj ~:1278),
  read through the public export entry the rehearsal uses,
  selection-facts-for-record. T comes from the record that opened the trial
  (through the selection-record index); click t scores epochs t..T, so every
  compared policy's horizon is T - t + 1, checked against each policy's
  recorded :summed-epochs, and only those epochs' rows are read.

  What the export carries, and so what is pinned: per policy its id,
  horizon, preference steps (range horizon), constant semantics, raw
  cumulative normalization and term FLAGS (Requirements.lean PolicyPreference
  .terms is a GTerms of Bools); the summed G itself is the writer's, exported
  only as cascadeComposition's exact g. So 'only epochs t..T are summed' is
  pinned through what the producer reads: an epoch before t whose terms or
  fired patterns would change the result if read must not change it.

  Every record here is CONSTRUCTED (hand-built trial-click selections and
  opening records); wm-run-facts-trial-horizon-test covers the horizon on
  records written by the current runner."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.selection-record :as selection-record]
            [wm-run-facts :as facts])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(def snap {:open-missions #{} :open-excursions #{} :open-tickets #{}
           :patterns #{} :seats #{} :pins {:test true}})

(def T 3)

(def preference-fields
  ["policyPreferences" "gTerms" "policiesWithRiskTerm"
   "policiesWithAmbiguityTerm" "policiesWithInformationTerm" "comparedPolicies"])

(defn- temp-dir []
  (.toFile (Files/createTempDirectory "wm-run-facts-click-pref" (make-array FileAttribute 0))))

(defn- open-trial!
  "CONSTRUCTED: the click-1 record opening trial RUN-ID, two classes of trial
  length T, written to DIR's selection-record index."
  [dir run-id]
  (let [class-row (fn [id] {:id id :G 1.0
                            :terms {:risk 0.5 :ambiguity 0.0 :novelty 0.5}
                            :prediction {:trajectory {:status :ok :trial-length T}}})]
    (selection-record/write-decision!
     dir {:run-id run-id :startedAt "2026-12-12T08:00:00Z"}
     {:classes [(class-row "class-a") (class-row "class-b")]}
     {:status :chosen})
    dir))

(defn- epoch-row [e action fired]
  {:epoch e :action action :G 0.25 :fired fired
   :terms {:risk 0.25 :ambiguity 0.125 :novelty 0.5}})

(defn- policy
  "CONSTRUCTED: one policy's :trial-g entry, summed over SUMMED, with rows
  for epochs 1..T; epoch 1 fires P1 and picks ACTION."
  [g summed action p1]
  {:status :scored :G g :summed-epochs summed
   :epochs [(epoch-row 1 action [p1])
            (epoch-row 2 :stop ["p/two"])
            (epoch-row 3 :stop [])]})

(defn- selection
  "CONSTRUCTED: click EPOCH of trial-1 over policies :beta and :alpha
  (keyword ids, given out of order), each summed over epochs EPOCH..T."
  [epoch]
  (let [summed (vec (range epoch (inc T)))]
    {:trial-click {:trial-id "trial-1" :epoch epoch}
     :trial-g {:beta (policy 1.5 summed :T-2 "p/b1")
               :alpha (policy 1.25 summed :T-1 "p/a1")}
     :selection {:selected {:target "M-next"}}
     :selected-relation :focus
     :outer/learning {:status :none}}))

(defn- export [sel dir]
  (:facts (facts/selection-facts-for-record
           {:outer/selection sel} (str (io/file dir "click-t.edn")) snap {})))

(defn- nr-reason [x] (get x "not-recomputable"))

(defn- pref [horizon]
  (fn [id]
    {"policy" id "horizon" horizon "preferenceSteps" (vec (range horizon))
     "gradedPreferenceSteps" [] "semantics" "constant" "normalization" "rawCumulative"
     "terms" {"risk" true "ambiguity" true "informationGain" true}}))

(deftest click-1-of-3-compares-every-policy-over-the-whole-trial
  (let [dir (open-trial! (temp-dir) "trial-1")
        f (export (selection 1) dir)]
    (is (= ["alpha" "beta"] (f "comparedPolicies")) "sorted ids")
    ;; t = 1, T = 3: horizon 3 - 1 + 1 = 3, steps 0, 1, 2
    (is (= [((pref 3) "alpha") ((pref 3) "beta")] (f "policyPreferences")))
    (is (= {"risk" true "ambiguity" true "informationGain" true} (f "gTerms")))
    (is (= [2 2 2] (mapv f ["policiesWithRiskTerm" "policiesWithAmbiguityTerm"
                             "policiesWithInformationTerm"])))
    (testing "composition: fired is the union over epochs 1..3, g the exact G"
      ;; 1.25 and 1.5 at the declared scale: numerator = G * scale exactly
      (is (= [{"cascade" ":alpha" "pick" "T-1" "fired" ["p/a1" "p/two"]
               "g" (facts/exact-g 1.25)}
              {"cascade" ":beta" "pick" "T-2" "fired" ["p/b1" "p/two"]
               "g" (facts/exact-g 1.5)}]
             (f "cascadeComposition")))
      (is (= (* 5/4 @#'facts/g-scale) (get-in (f "cascadeComposition") [0 "g" "numerator"]))))
    (testing "the private producer gives the same preference fields (unit)"
      (let [unit (#'facts/trial-click-preferences (selection 1) T)]
        (doseq [k preference-fields]
          (is (= (f k) (unit k)) k))))))

(deftest click-2-of-3-reads-only-epochs-2-and-3
  (let [dir (open-trial! (temp-dir) "trial-1")
        ;; epoch 1 is outside the sum at click 2: its row lacks :novelty (a
        ;; refusal if it were read) and fires p/a1 / p/b1 (in the union if it
        ;; were read)
        sel (update (selection 2) :trial-g update-vals
                    #(update-in % [:epochs 0 :terms] dissoc :novelty))
        f (export sel dir)]
    (is (= ["alpha" "beta"] (f "comparedPolicies")))
    ;; t = 2, T = 3: horizon 3 - 2 + 1 = 2, steps 0, 1
    (is (= [((pref 2) "alpha") ((pref 2) "beta")] (f "policyPreferences")))
    (is (= 2 (f "policiesWithInformationTerm")))
    (is (= [["p/two"] ["p/two"]] (mapv #(get % "fired") (f "cascadeComposition")))
        "epoch 1's fired patterns are not in the union")
    (is (= ["T-1" "T-2"] (mapv #(get % "pick") (f "cascadeComposition")))
        "pick stays the first pick (epoch 1's action)")))

(defn- refused-on-every-field? [f reason]
  (every? #(= reason (nr-reason (f %))) preference-fields))

(deftest each-refusal-is-named-on-every-preference-field
  (let [dir (open-trial! (temp-dir) "trial-1")]
    (testing "epoch outside the horizon: t = 0 and t = T + 1"
      (let [f (export (selection 0) dir)]
        (is (refused-on-every-field? f "trial-epoch-outside-horizon: epoch 0, T 3")))
      (let [f (export (assoc (selection 3) :trial-click {:trial-id "trial-1" :epoch 4}) dir)]
        (is (refused-on-every-field? f "trial-epoch-outside-horizon: epoch 4, T 3"))))
    (testing "no :trial-g"
      (is (refused-on-every-field? (export (dissoc (selection 2) :trial-g) dir)
                                   "trial-click record carries no :trial-g")))
    (testing "a policy whose :summed-epochs disagrees with t..T"
      (let [sel (assoc-in (selection 2) [:trial-g :beta :summed-epochs] [1 2 3])]
        (is (refused-on-every-field?
             (export sel dir)
             "summed-epochs-disagree: policy :beta sums [1 2 3], horizon T 3 at epoch 2 gives [2 3]"))))
    (testing "a policy missing :novelty at a summed epoch"
      (let [sel (update-in (selection 2) [:trial-g :beta :epochs 2 :terms] dissoc :novelty)]
        (is (refused-on-every-field?
             (export sel dir)
             "trial policy :beta lacks recorded terms at a summed epoch"))))))

(deftest composition-present-only-when-every-summed-row-records-fired
  (let [dir (open-trial! (temp-dir) "trial-1")]
    (is (vector? ((export (selection 2) dir) "cascadeComposition")))
    (testing "a summed row without :fired (a writer before Q12 piece 2): key absent"
      (let [sel (update-in (selection 2) [:trial-g :alpha :epochs 2] dissoc :fired)]
        (is (not (contains? (export sel dir) "cascadeComposition")))
        (is (= ["alpha" "beta"] ((export sel dir) "comparedPolicies"))
            "Q4 does not depend on the composition")))
    (testing "an epoch-1 row without :fired at click 2 is outside the sum: still present"
      (let [sel (update-in (selection 2) [:trial-g :alpha :epochs 0] dissoc :fired)]
        (is (vector? ((export sel dir) "cascadeComposition")))))))
