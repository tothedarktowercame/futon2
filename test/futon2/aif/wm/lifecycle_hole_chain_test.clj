(ns futon2.aif.wm.lifecycle-hole-chain-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.wm.lifecycle-claim-belief :as claim]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-choice-test :as choice-fixture]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-hole-enaction :as enaction]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as fixture]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-hole-step :as step]
            [futon2.aif.wm.lifecycle-write-back :as write]
            [futon2.aif.wm.lifecycle-write-back-test :as copies])
  (:import [java.nio.file Files]))

(defn- live-hashes []
  (into (sorted-map)
        (for [file (.listFiles copies/live-dir)
              :when (and (.isFile file) (str/ends-with? (.getName file) ".md"))]
          [(.getName file) (identity/sha256 (Files/readAllBytes (.toPath file)))])))

(use-fixtures :once
  (fn [run]
    (let [before (live-hashes)]
      (is (seq before))
      (try (run)
           (finally (is (= before (live-hashes))))))))

(defn with-inputs [habit f]
  (copies/with-copy (fixture/post-text)
    (fn [path]
      (let [before (enaction/snapshot path)
            pin (fixture/pin-for path)
            decision (choice/mission-step before pin habit)
            record (dispatch/dispatch before pin habit decision "plan")]
        (f path before pin decision record)))))

(defn run-chain [habit seen]
  (with-inputs habit
    (fn [path before pin decision record]
      (let [text (slurp path)
            writer write/write-fill!
            reader observation/read-observation
            return-reader observation/read-return
            finish step/observe-and-finish
            posterior claim/claim-posterior
            unchanged claim/claim-unchanged
            writes (atom 0)
            first-check (atom nil)
            step-input (atom nil)
            claim-input (atom nil)
            result (with-redefs [write/write-fill! (fn [& args]
                                                     (swap! writes inc)
                                                     (apply writer args))
                                 observation/read-observation (fn [& args]
                                                                (let [r (apply reader args)]
                                                                  (compare-and-set! first-check nil r)
                                                                  r))
                                 observation/read-return (fn [& args]
                                                           (let [r (apply return-reader args)]
                                                             (compare-and-set! first-check nil r)
                                                             r))
                                 step/observe-and-finish (fn [d checked]
                                                           (reset! step-input [d checked])
                                                           (finish d checked))
                                 claim/claim-unchanged (fn [priors checked]
                                                         (reset! claim-input [priors checked])
                                                         (unchanged priors checked))
                                 claim/claim-posterior (fn [q checked]
                                                         (reset! claim-input [q checked])
                                                         (posterior q checked))]
                     (enaction/continue-chain! before pin habit decision record seen copies/stamped))
            after (slurp path)]
        (is (identical? before (:snapshot result)))
        (is (identical? decision (:decision result)))
        (is (identical? (:trial decision) (get-in result [:choice :trial])))
        (is (identical? record (:dispatch result)))
        (is (identical? @first-check (:checked result)))
        (is (identical? decision (first @step-input)))
        (is (identical? (:checked result) (second @step-input)))
        (is (= (enaction/snapshot path) (:after result)))
        (is (enaction/enaction-ok? result))
        (is (= (if (:value seen) 1/2 {"A1" 1/2 "A4" 1/2 "A9" 1/2}) (first @claim-input)))
        (is (identical? (:checked result) (second @claim-input)))
        (if (= :passing-witness (:value seen))
          (do (is (= 1 @writes))
              (is (= :ok (get-in result [:write :status])))
              (is (= 1 (count (re-seq #"(?m)^Record: 2026-12-29T15:00Z" after))))
              (is (str/includes? after "### Breadcrumb A9 — filled —"))
              (is (= (re-seq #"(?m)^Belief:.*" text) (re-seq #"(?m)^Belief:.*" after))))
          (do (is (zero? @writes))
              (is (nil? (:write result)))
              (is (= text after))))
        result))))

(deftest observed-chain-uses-one-decision-and-one-receipt
  (doseq [[seen index posterior] [[fixture/passing 0 9/10] [fixture/mismatch 6 1/10]]]
    (let [result (run-chain fixture/nine seen)]
      (is (= {:kind :verdict :hole-id "A9" :value (:value seen)} (:up result)))
      (is (= index (get-in result [:checked :index]) (get-in result [:finish :rcv 1 :value])))
      (is (= (assoc (vec (repeat 12 0)) index 1) (get-in result [:finish :step 1 :stateEstimate])))
      (is (= {:status :ok :hole-id "A9" :prior 1/2 :posterior posterior} (:claim result))))))

(defn tied-chain [text]
  (copies/with-copy text
    (fn [path]
      (let [before (enaction/snapshot path)
            pin (fixture/pin-for path)
            habit choice-fixture/equal
            decision (choice/mission-step before pin habit)
            record (dispatch/dispatch before pin habit decision "plan")
            seen (assoc fixture/passing :hole-id (get-in decision [:models (:unit decision) :hole]))
            result (enaction/continue-chain! before pin habit decision record seen copies/stamped)]
        (is (identical? decision (:decision result)))
        (is (= (:unit decision) (:unit record) (:enacted result)))
        (is (= :ok (get-in result [:write :status])))
        (is (= 1 (get-in result [:finish :step 1 :stateEstimate 0])))
        (is (= {:status :ok :prior 3/4 :posterior 27/28 :hole-id (:hole-id seen)}
               (:claim result)))
        (is (= (get-in decision [:trial :action])
               (get-in result [:finish :step 0 :engine-action])))
        result))))

(deftest file-order-is-independent-of-the-engine-action-projection
  (let [original (tied-chain (choice-fixture/tied-text))
        swapped (tied-chain (choice-fixture/swapped-text))
        actions (get-in swapped [:decision :trial :model :actions])
        first-step (get-in swapped [:finish :step 0])]
    (is (= #{:four} (:enacted original)))
    (is (= #{:nine} (:enacted swapped)))
    (is (= #{:four} (get actions (:action first-step))))
    (is (= (:action first-step) (first (get-in first-step [:engine-action :actions]))))
    (is (= #{#{:four} #{:nine}} (set (map actions (get-in first-step [:engine-action :actions])))))
    (is (= (select-keys (:decision original) [:masses :risks])
           (select-keys (:decision swapped) [:masses :risks])))))

(deftest return-and-medium-cost
  (doseq [[total index] [[0 8] [60000 9] [2000000 11]]]
    (let [receipt (assoc-in fixture/return-receipt [:tokens :author] total)
          returned (run-chain fixture/only-return receipt)
          priors {"A1" 1/2 "A4" 1/2 "A9" 1/2}]
      (is (= {:kind :returned} (:up returned)))
      (is (nil? (:seen returned)))
      (is (= #{} (:enacted returned)))
      (is (= receipt (get-in returned [:checked :receipt])))
      (is (= index (get-in returned [:finish :rcv 1 :value])))
      (is (= 1 (get-in returned [:finish :step 1 :stateEstimate index])))
      (is (= {:status :ok :prior priors :posterior priors} (:claim returned)))
      (is (= (:before returned) (:after returned)))))
  (let [medium (run-chain fixture/nine (assoc fixture/passing :tokens (:medium fixture/tokens-by-cost)))]
    (is (= #{:nine} (:enacted medium)))
    (is (= 1 (get-in medium [:finish :rcv 1 :value])))
    (is (= [0 1 0 0 0 0 0 0 0 0 0 0] (get-in medium [:finish :step 1 :stateEstimate])))
    (is (= 9/10 (get-in medium [:claim :posterior])))
    (is (= :filled (get-in medium [:after :holes 8 :typing :kind])))))

(deftest stale-inputs-stop-before-the-writer
  (with-inputs fixture/nine
    (fn [path before pin decision record]
      (let [different-pin (update pin :owner dissoc :two)
            different-table (update-in before [:holes 0 :name] str " changed")
            stale [(choice/mission-step before different-pin fixture/nine)
                   (choice/mission-step different-table pin fixture/nine)
                   (assoc decision :trial (:trial (choice/mission-step before pin fixture/nine)))
                   (assoc-in decision [:models #{:nine} :hole] "A4")]
            bytes (slurp path)]
        (with-redefs [write/write-fill! (fn [& _] (throw (ex-info "Unexpected write" {})))]
          (doseq [old stale]
            (let [result (enaction/continue-chain! before pin fixture/nine old record
                                                   fixture/passing copies/stamped)]
              (is (= :stale-decision (:reason result)))
              (is (nil? (:write result)))
              (is (= bytes (slurp path))))))))))

(deftest enact-delegates-and-does-not-retry-a-committed-fill
  (with-inputs fixture/nine
    (fn [path _ pin _ _]
      (let [continue enaction/continue-chain!
            calls (atom 0)
            result (with-redefs [enaction/continue-chain! (fn [& args]
                                                            (swap! calls inc)
                                                            (apply continue args))]
                     (enaction/enact! path pin fixture/nine "plan" fixture/passing copies/stamped))
            filled (slurp path)
            retry (enaction/continue-chain! (:snapshot result) pin fixture/nine
                                            (:decision result) (:dispatch result)
                                            fixture/passing copies/stamped)]
        (is (= 1 @calls))
        (is (= 9/10 (get-in result [:claim :posterior])))
        (is (= :file-changed (:reason retry)))
        (is (= filled (slurp path)))))))
