(ns futon2.aif.wm.lifecycle-hole-observation-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as fixture]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]
            [futon2.aif.wm.lifecycle-write-back-test :as copies]))

(defn with-dispatch [f]
  (copies/with-copy (fixture/post-text)
    (fn [path]
      (let [table (choice/read-before path (fixture/post-text))
            pin (fixture/pin-for path)
            record (dispatch/dispatch table pin fixture/nine #{:nine} "plan")]
        (is (dispatch/dispatch-ok? table pin fixture/nine record))
        (f table pin (assoc record :handed fixture/nine))))))

(def boundaries
  [[0 :low] [50000 :low] [50001 :medium] [200000 :medium]
   [200001 :high] [1000000 :high] [1000001 :over-budget]])

(deftest token-boundaries-and-split-total
  (doseq [[total expected] boundaries]
    (testing (str total)
      (is (= expected (observation/cost-class {:author total :judge 0 :instrument 0})))))
  (is (= :low (observation/cost-class {:author 30000 :judge 15000 :instrument 5000})))
  (is (= :medium (observation/cost-class {:author 30000 :judge 15001 :instrument 5000})))
  (is (= :high (observation/cost-class {:author 100000 :judge 100000 :instrument 1})))
  (is (= :over-budget (observation/cost-class {:author Long/MAX_VALUE :judge 1 :instrument 0}))))

(deftest thresholds-come-from-k4
  (with-dispatch
    (fn [table pin record]
      (let [read-cost #(observation/read-observation table pin record fixture/passing)]
        (is (= [:passing-witness :low] (:cell (read-cost))))
        (with-redefs [provisional/settings (update-in provisional/settings [:cost-thresholds :low] dec)]
          (is (= :medium (observation/cost-class (:tokens fixture/passing))))
          (is (= [:passing-witness :medium] (:cell (read-cost))))
          (is (= 1 (:index (read-cost)))))))))

(deftest all-cells-follow-k4-order
  (with-dispatch
    (fn [table pin record]
      (let [cells (:observations provisional/settings)]
        (is (= 12 (count (set cells))))
        (doseq [[i [value cost :as cell]] (map-indexed vector cells)]
          (is (= i (observation/cell-index cell)))
          (let [tokens (fixture/tokens-by-cost cost)
                obs (assoc fixture/passing :value value :tokens tokens)
                result (observation/read-observation table pin record obs)]
            (if (nil? value)
              (is (= {:status :refused :reason :invalid-value} result))
              (is (= {:status :ok :observation obs :tokens tokens :cell cell :index i} result)))))
        (with-redefs [provisional/settings (update provisional/settings :observations
                                                  #(vec (reverse %)))]
          (is (= 11 (:index (observation/read-observation table pin record fixture/passing)))))))))

(deftest independent-evidence-and-exact-reliability
  (with-dispatch
    (fn [table pin record]
      (doseq [tag [:independent-replay :external-judgment]
              p [500001/1000000 1]]
        (let [obs (-> fixture/passing
                      (assoc-in [:instrument :reliability] p)
                      (assoc-in [:evidence :tag] tag))]
          (is (= {:status :ok :observation obs :tokens (:tokens obs)
                  :cell [:passing-witness :low] :index 0}
                 (observation/read-observation table pin record obs))))))))

(defn refusal-cases [table pin record]
  (let [o fixture/passing
        returning (dispatch/dispatch table pin fixture/only-return #{} "plan")]
    [[:invalid-observation record "Record: prose"]
     [:no-handed-habit (dissoc record :handed) o]
     [:invalid-dispatch (assoc record :selected #{:four}) o]
     [:invalid-dispatch (assoc record :handed {#{:four} 1}) o]
     [:invalid-dispatch (assoc record :recipient :plan) o]
     [:return-has-no-observation (assoc returning :handed fixture/only-return) o]
     [:wrong-hole record (assoc o :hole-id "A4")]
     [:wrong-author record (assoc o :author "other")]
     [:wrong-judge record (assoc o :judge "reader")]
     [:self-judgment record (assoc o :judge (:author o))]
     [:invalid-evidence record (assoc o :evidence :independent-replay)]
     [:invalid-evidence record (assoc o :evidence {:tag :independent-replay :receipt ""})]
     [:invalid-evidence record (assoc o :evidence {:tag :external-judgment :receipt " "})]
     [:invalid-evidence record (assoc o :evidence {:tag :author-assertion :receipt "proof"})]
     [:invalid-instrument record (dissoc o :instrument)]
     [:invalid-modality record (assoc-in o [:instrument :modality] "")]
     [:invalid-instrument-revision record (assoc-in o [:instrument :revision] "")]
     [:invalid-code-hash record (assoc-in o [:instrument :code-hash] "")]
     [:invalid-reliability record (assoc-in o [:instrument :reliability] 1/2)]
     [:invalid-reliability record (assoc-in o [:instrument :reliability] 5/4)]
     [:invalid-reliability record (assoc-in o [:instrument :reliability] 0.9)]
     [:invalid-value record (assoc o :value :unknown)]
     [:invalid-tokens record (dissoc o :tokens)]
     [:invalid-tokens record (assoc o :tokens nil)]
     [:invalid-tokens record (assoc o :tokens [1 2 3])]
     [:invalid-tokens record (update o :tokens dissoc :judge)]
     [:invalid-tokens record (assoc-in o [:tokens :instrument] -1)]
     [:invalid-tokens record (assoc-in o [:tokens :author] 1.0)]
     [:invalid-tokens record (assoc-in o [:tokens :judge] "10")]
     [:invalid-tokens record (assoc-in o [:tokens :other] 0)]
     [:supplied-cost record (assoc o :cost :low)]
     [:supplied-cost record (assoc o :cost :high)]
     [:supplied-cost record (assoc (dissoc o :tokens) :cost :low)]
     [:supplied-cost record (assoc o :cost nil)]
     [:invalid-artifact-revision record (dissoc o :artifact-revision)]
     [:invalid-artifact-revision record (assoc o :artifact-revision "")]]))

(deftest refuses-each-invalid-observation
  (with-dispatch
    (fn [table pin record]
      (doseq [[reason d obs] (refusal-cases table pin record)]
        (testing (name reason)
          (when (= :invalid-tokens reason)
            (is (nil? (observation/cost-class (:tokens obs)))))
          (is (= {:status :refused :reason reason}
                 (observation/read-observation table pin d obs)))))
      (is (= {:status :refused :reason :invalid-dispatch}
             (observation/read-observation table (assoc-in pin [:reading :content-sha256] "wrong")
                                           record fixture/passing))))))
