(ns futon2.aif.wm.lifecycle-hole-observation-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as fixture]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]
            [futon2.aif.wm.lifecycle-write-back-test :as copies]))

(defn with-dispatch [f]
  (copies/with-copy (fixture/post-text)
    (fn [path]
      (let [table (p1/read-hole-file path)
            pin (fixture/pin-for path)
            record (dispatch/dispatch table pin fixture/nine #{:nine} "plan")]
        (is (dispatch/dispatch-ok? table pin fixture/nine record))
        (f table pin (assoc record :handed fixture/nine))))))

(deftest all-cells-follow-k4-order
  (with-dispatch
    (fn [table pin record]
      (let [cells (:observations provisional/settings)]
        (is (= 12 (count (set cells))))
        (doseq [[i [value cost :as cell]] (map-indexed vector cells)]
          (is (= i (observation/cell-index cell)))
          (let [obs (assoc fixture/passing :value value :cost cost)
                result (observation/read-observation table pin record obs)]
            (if (nil? value)
              (is (= {:status :refused :reason :invalid-value} result))
              (is (= {:status :ok :observation obs :cell cell :index i} result)))))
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
          (is (= {:status :ok :observation obs :cell [:passing-witness :low] :index 0}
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
     [:invalid-cost record (assoc o :cost :unknown)]
     [:invalid-cost record (dissoc o :cost)]
     [:invalid-artifact-revision record (dissoc o :artifact-revision)]
     [:invalid-artifact-revision record (assoc o :artifact-revision "")]]))

(deftest refuses-each-invalid-observation
  (with-dispatch
    (fn [table pin record]
      (doseq [[reason d obs] (refusal-cases table pin record)]
        (testing (name reason)
          (is (= {:status :refused :reason reason}
                 (observation/read-observation table pin d obs)))))
      (is (= {:status :refused :reason :invalid-dispatch}
             (observation/read-observation table (assoc-in pin [:reading :content-sha256] "wrong")
                                           record fixture/passing))))))
