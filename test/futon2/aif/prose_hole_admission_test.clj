(ns futon2.aif.prose-hole-admission-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.action-proposer :as action-proposer]
            [futon2.aif.mission-registry :as registry]
            [futon2.aif.prose-hole-admission :as sut]))

(def identify-sample
  "/home/joe/storage/ppq-queues/prose-to-hole/items/g1532bcb7/v2/record-1.json")

(defn proposal [residual]
  {:schema "prose-to-hole/2" :standing "proposed"
   :receipt_digest "receipt-1" :subject_id "mission:M-example"
   :checker {:verdict "proposal-valid"} :adapter {:seat "hazel-seat"}
   :source {:path "M-example.md" :sha256 "abc"}
   :entry {:residuals [residual]}})

(def admission-opts
  {:author "wm-author" :reviewer "wm-reviewer"
   :admitted-at "2026-12-20T00:00:00Z"
   :checker-revision "test" :index-digest "index-digest-1"})

(deftest identify-backfill-is-held-not-selected
  (let [decisions (sut/identify-decisions (sut/read-proposal identify-sample))]
    (is (= 6 (count decisions)))
    (is (every? #(= :held (:verdict %)) decisions))
    (is (every? #(= :fresh-residual-judgment
                    (get-in % [:rearm :condition])) decisions))
    (is (not-any? :task decisions))))

(deftest identify-preparation-and-advanceability-are-distinct
  (testing "want clarification becomes a preparation task, not mission work"
    (let [r {:id "W" :residual_key "rk" :lineage_id "line"
             :question "What outcome is wanted?" :resolver "operator"
             :actionability "required-operator"}
          d (sut/residual-decision (proposal r) r)]
      (is (= :preparation (:verdict d)))
      (is (= :identify/clarify-want (get-in d [:task :kind])))))
  (testing "advanceability needs an operation and postcondition"
    (let [r {:id "A" :residual_key "rk" :lineage_id "line" :question "q"
             :actionability "advanceable"}
          d (sut/residual-decision (proposal r) r)]
      (is (= :refused (:verdict d)))
      (is (= #{:next-operation :completion-predicate} (set (:missing d)))))))

(deftest ledger-is-immutable-idempotent-and-independently-reviewed
  (let [r {:id "A" :residual_key "rk" :lineage_id "line" :question "q"
           :actionability "advanceable" :next_operation "do-x"
           :completion_predicate "x-is-observed"}
        p (proposal r)
        d (sut/residual-decision p r)
        record (sut/admission-record p r d admission-opts)
        path (.getPath (java.io.File/createTempFile "wm-admissions" ".jsonl"))]
    (is (= :appended (:status (sut/append-admission! path record))))
    (is (= :already-recorded (:status (sut/append-admission! path record))))
    (is (= :already-recorded
           (:status (sut/append-admission!
                     path (assoc record :admitted-at "2026-12-21T00:00:00Z"
                                        :admission-id "retry-id")))))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"already has a decision"
                          (sut/append-admission! path
                                                 (assoc record :verdict :refused
                                                               :admission-id "different"))))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"independent"
                          (sut/admission-record p r d
                                                (assoc admission-opts
                                                       :author "same" :reviewer "same"))))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"independent"
                          (sut/admission-record p r d
                                                (assoc admission-opts
                                                       :reviewer "hazel-seat"))))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"index digest"
                          (sut/admission-record p r d
                                                (dissoc admission-opts :index-digest))))))

(deftest proposal-receipt-digest-is-required
  (let [r {:id "A" :residual_key "rk" :lineage_id "line" :question "q"
           :actionability "advanceable" :next_operation "do-x"
           :completion_predicate "x-is-observed"}
        p (dissoc (proposal r) :receipt_digest)
        d (sut/residual-decision p r)]
    (is (= [:missing-receipt-digest] (sut/proposal-errors p)))
    (is (= :refused (:verdict d)))
    (is (= :invalid-proposal (:reason d)))
    (is (= [:missing-receipt-digest] (:errors d)))))

(deftest identify-gate-removes-original-mission-and-surfaces-preparation
  (let [mission {:id "M-example" :path "/tmp/M-example.md" :title "Example"
                 :status-class :identify :source {:sha256 "abc"}}
        held {:verdict :held :reason :defaulted-judgment
              :rearm {:condition :fresh-residual-judgment}}
        prep {:verdict :preparation
              :task {:kind :identify/clarify-want :question "What is wanted?"}}
        decisions {"mission:M-example" [held prep]}
        census (registry/open-mission-census {:missions [mission]} decisions)]
    (is (empty? (:open census)) "original mission is not selectable")
    (is (= :identify-preparation-not-admitted
           (get-in census [:exclusions 0 :reason])))
    (is (= [{:kind :identify/clarify-want :question "What is wanted?"
             :subject-id "mission:M-example"}]
           (:preparation-tasks census)))
    (is (= [mission]
           (registry/open-missions {:missions [mission]} {}))
        "no proposal decision means the existing census is unchanged")))

(deftest exactly-one-admission-carries-the-reviewed-operation-into-selection
  (let [mission {:id "M-example" :path "/tmp/M-example.md" :title "Example"
                 :status-class :identify :source {:sha256 "abc"}}
        admitted {:verdict :admissible :subject-id "mission:M-example"
                  :proposal-key ["receipt" "residual"]
                  :operation "do-the-reviewed-thing"
                  :completion-predicate "reviewed-result-exists"}
        census (registry/open-mission-census
                {:missions [mission]} {"mission:M-example" [admitted]})
        [candidate] (action-proposer/propose
                     registry/mission-enumerator-proposer
                     {:missions (:open census)})]
    (is (= {:proposal-key ["receipt" "residual"]
            :operation "do-the-reviewed-thing"
            :completion-predicate "reviewed-result-exists"}
           (:prose-hole/admission candidate)))
    (is (= :advance-mission (:type candidate)))
    (is (= "M-example" (:target candidate)))
    (is (= ["mission:M-example" "residual"]
           (:prose-hole/candidate-key candidate)))
    (is (= "M-example" (:prose-hole/parent-mission candidate)))))

(deftest known-proposal-without-admission-is-excluded-before-scoring
  (let [mission {:id "M-example" :path "/tmp/M-example.md" :title "Example"
                 :status-class :identify :source {:sha256 "abc"}}
        no-receipt (registry/open-mission-census
                    {:missions [mission]} {"mission:M-example" []})
        admitted {:verdict :admissible :proposal-key ["receipt" "residual"]
                  :operation "map-counterparts"
                  :completion-predicate "every-entry-decided"}
        with-receipt (registry/open-mission-census
                      {:missions [mission]}
                      {"mission:M-example" [admitted]})
        [candidate] (action-proposer/propose
                     registry/mission-enumerator-proposer
                     {:missions (:open with-receipt)})]
    (is (empty? (:open no-receipt)))
    (is (= :identify-preparation-not-admitted
           (get-in no-receipt [:exclusions 0 :reason])))
    (is (= "map-counterparts"
           (get-in candidate [:prose-hole/admission :operation])))
    (is (= ["receipt" "residual"]
           (get-in candidate [:prose-hole/admission :proposal-key])))))

(deftest two-admitted-holes-produce-two-parented-action-candidates
  (let [mission {:id "M-example" :path "/tmp/M-example.md"
                 :title "Example" :status-class :identify
                 :source {:sha256 "abc"}}
        admitted {:verdict :admissible :subject-id "mission:M-example"
                  :proposal-key ["receipt" "one"]
                  :operation "one" :completion-predicate "one-done"}
        census (registry/open-mission-census
                {:missions [mission]}
                {"mission:M-example"
                 [admitted (assoc admitted
                                  :proposal-key ["receipt" "two"]
                                  :operation "two"
                                  :completion-predicate "two-done")]})
        candidates (vec (action-proposer/propose
                         registry/mission-enumerator-proposer
                         {:missions (:open census)}))]
    (is (= [mission] (mapv #(dissoc % :prose-hole/decisions) (:open census))))
    (is (empty? (:exclusions census)))
    (is (= 2 (count candidates)))
    (is (= #{["mission:M-example" "one"]
             ["mission:M-example" "two"]}
           (set (map :prose-hole/candidate-key candidates))))
    (is (= #{"M-example"} (set (map :target candidates))))
    (is (= #{"M-example"} (set (map :prose-hole/parent-mission candidates))))
    (is (= #{"one" "two"}
           (set (map #(get-in % [:prose-hole/admission :operation])
                     candidates))))
    (is (= 2 (count (set candidates)))
        "construction/G receives two distinct action values to score")))

(deftest ledger-replay-drives-default-mission-census-and-detects-damage
  (let [r {:id "W" :residual_key "rk" :lineage_id "line"
           :question "What is wanted?" :resolver "operator"
           :actionability "required-operator"}
        p (proposal r)
        d (sut/residual-decision p r)
        record (sut/admission-record p r d admission-opts)
        path (.getPath (java.io.File/createTempFile "wm-admissions-replay" ".jsonl"))
        mission {:id "M-example" :path "/tmp/M-example.md" :status-class :identify
                 :source {:sha256 "abc"}}]
    (sut/append-admission! path record)
    (let [replay (sut/read-admission-ledger path)]
      (is (= :read (:status replay)))
      (is (= :preparation
             (get-in replay [:decisions-by-subject "mission:M-example" 0 :verdict])))
      (with-redefs [sut/read-admission-ledger (fn [] replay)]
        (is (empty? (:open (registry/open-mission-census {:missions [mission]}))))
        (is (= :identify/clarify-want
               (get-in (registry/open-mission-census {:missions [mission]})
                       [:preparation-tasks 0 :kind])))))
    (spit path (str (slurp path) "{}\n"))
    (is (= :refused (:status (sut/read-admission-ledger path))))))

(deftest population-persists-warrants-and-refusals
  (let [r {:id "A" :residual_key "rk" :lineage_id "line" :question "q"
           :actionability "advanceable" :next_operation "do-x"
           :completion_predicate "x-is-observed"}
        p (proposal r)
        ledger (.getPath (java.io.File/createTempFile "wm-pop-ledger" ".jsonl"))
        events (.getPath (java.io.File/createTempFile "wm-pop-events" ".jsonl"))
        opts {:ledger-path ledger :event-path events :author "author"
              :reviewer "reviewer" :observed-at "2026-12-20T00:00:00Z"
              :checker-revision "test" :index-digest "index-digest-1"}]
    (is (= [:appended] (mapv :outcome (sut/populate-proposal! p opts))))
    (is (= [:already-recorded]
           (mapv :outcome (sut/populate-proposal! p opts))))
    (is (= [:refused]
           (mapv :outcome
                 (sut/populate-proposal! p (assoc opts :author "same"
                                                       :reviewer "same")))))
    (is (= 3 (count (str/split-lines (slurp events)))))))
